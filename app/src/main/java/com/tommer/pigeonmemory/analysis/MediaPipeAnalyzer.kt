package com.tommer.pigeonmemory.analysis

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.localizedContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.timeout
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.seconds

/**
 * 本地多模態 LLM 分析器（LiteRT-LM + Gemma 4 E2B）。
 * 可以直接讀截圖（vision），完全離線、可背景執行。
 */
object MediaPipeAnalyzer {

    const val MODEL_URL =
        "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm"

    private const val MODEL_FILE_NAME = "gemma-4-E2B-it.litertlm"
    private const val MIN_MODEL_SIZE_BYTES = 2_400_000_000L
    private const val OLD_E4B_FILE_NAME = "gemma-4-E4B-it.litertlm"
    private const val OLD_MODEL_FILE_NAME = "qwen2.5-1.5b-instruct-q8.task"
    private const val TAG = "MediaPipeAnalyzer"
    private const val MAX_NUM_TOKENS = 3072
    private val LEGACY_CACHE_MARKERS = listOf("litert", "xnnpack")
    private const val MAX_IMAGE_PIXELS = 600_000L

    sealed interface DownloadState {
        object Idle : DownloadState
        data class Downloading(val percent: Int, val downloadedMb: Long, val totalMb: Long) : DownloadState
        object Done : DownloadState
        data class Error(val message: String) : DownloadState
    }

    val downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)

    @Volatile
    private var engine: Engine? = null
    @Volatile
    private var engineUseGpu: Boolean? = null
    @Volatile
    private var enginePoisoned = false
    @Volatile
    private var activeConversation: com.google.ai.edge.litertlm.Conversation? = null
    @Volatile
    private var activeEngine: Engine? = null
    private val mutex = Mutex()
    private val downloadMutex = Mutex()
    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var downloadJob: Job? = null
    @Volatile
    private var activeConnection: HttpURLConnection? = null
    private val abandonedEngineLock = Any()
    private var abandonedEngineCloser: Thread? = null

    fun modelFile(context: Context): File = File(File(context.filesDir, "models"), MODEL_FILE_NAME)

    private fun tempModelFile(context: Context): File = File(modelFile(context).absolutePath + ".tmp")

    /** Dedicated subdir for LiteRT-LM compiled caches (keeps context.cacheDir root clean). */
    fun engineCacheDir(context: Context): File = File(context.cacheDir, "litertlm")

    private fun dirSizeBytes(dir: File): Long =
        runCatching { dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)

    private fun dirSizeMb(dir: File): Long = dirSizeBytes(dir) / (1024L * 1024L)

    /**
     * Delete the LiteRT-LM cache subdir recursively, plus any legacy compiled-cache files
     * that older builds wrote directly into context.cacheDir root (identified by name).
     */
    private fun clearEngineCache(context: Context) {
        runCatching {
            val dir = engineCacheDir(context)
            if (dir.exists()) {
                val mb = dirSizeMb(dir)
                dir.deleteRecursively()
                Log.d(TAG, "Engine cache cleared ($mb MB): ${dir.absolutePath}")
            }
        }.onFailure { Log.w(TAG, "Failed to clear engine cache dir", it) }

        // Legacy files in cacheDir root are only touched when identifiable by name.
        runCatching {
            context.cacheDir.listFiles()?.forEach { f ->
                if (f.isFile) {
                    val name = f.name.lowercase()
                    if (LEGACY_CACHE_MARKERS.any { name.contains(it) }) {
                        val kb = f.length() / 1024L
                        if (f.delete()) Log.d(TAG, "Deleted legacy cache file ${f.name} ($kb KB)")
                    }
                }
            }
        }.onFailure { Log.w(TAG, "Failed to clear legacy cache files", it) }
    }

    internal fun deleteLegacyModels(context: Context) {
        val modelsDir = File(context.filesDir, "models")
        listOf(OLD_MODEL_FILE_NAME, OLD_E4B_FILE_NAME).forEach { name ->
            runCatching { File(modelsDir, name).let { if (it.exists()) it.delete() } }
        }
    }

    fun isReady(context: Context): Boolean {
        val f = modelFile(context)
        return f.exists() && f.length() > MIN_MODEL_SIZE_BYTES
    }

    fun modelSizeMb(context: Context): Long {
        val f = modelFile(context)
        val tmp = tempModelFile(context)
        val totalBytes = (if (f.exists()) f.length() else 0L) +
            (if (tmp.exists()) tmp.length() else 0L)
        if (totalBytes <= 0L) return 0L
        return (totalBytes / (1024L * 1024L)).coerceAtLeast(1L)
    }

    /** 以 App 層級 Scope 啟動下載，離開畫面不中斷；已有下載進行中則略過。 */
    fun startDownload(context: Context) {
        if (downloadJob?.isActive == true) return
        val appCtx = context.applicationContext
        downloadJob = downloadScope.launch { download(appCtx) }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        val conn = activeConnection
        if (conn != null) {
            downloadScope.launch { runCatching { conn.disconnect() } }
        }
    }

    private class PermanentDownloadException(message: String) : IOException(message)
    private class StallWatchdogException(message: String) : Exception(message)

    private fun parseContentRangeTotal(header: String?): Long {
        if (header.isNullOrBlank()) return -1L
        val slash = header.lastIndexOf('/')
        if (slash < 0 || slash == header.lastIndex) return -1L
        return header.substring(slash + 1).trim().toLongOrNull() ?: -1L
    }

    suspend fun download(context: Context): Boolean {
        val appCtx = context.applicationContext
        return withContext(Dispatchers.IO) {
            downloadMutex.withLock {
                if (downloadState.value is DownloadState.Downloading) return@withLock false
                // 第二個呼叫會等鎖；首個下載成功後直接沿用成品。
                if (downloadState.value is DownloadState.Done && isReady(appCtx)) {
                    return@withLock true
                }

                val target = modelFile(appCtx)
                val tmp = tempModelFile(appCtx)
                var conn: HttpURLConnection? = null
                try {
                    target.parentFile?.mkdirs()
                    fun openConnection(rangeStart: Long): HttpURLConnection =
                        (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                            instanceFollowRedirects = true
                            connectTimeout = 30_000
                            readTimeout = 60_000
                            requestMethod = "GET"
                            if (rangeStart > 0L) {
                                setRequestProperty("Range", "bytes=$rangeStart-")
                            }
                        }

                    var existingBytes = if (tmp.exists() && tmp.length() > 0L) tmp.length() else 0L
                    val requiredBytes = MIN_MODEL_SIZE_BYTES + 512L * 1024L * 1024L
                    if (appCtx.filesDir.usableSpace + existingBytes < requiredBytes) {
                        throw IOException(
                            localizedContext(appCtx).getString(
                                R.string.model_download_error_low_storage,
                                requiredBytes / (1024L * 1024L)
                            )
                        )
                    }
                    downloadState.value = DownloadState.Downloading(0, 0, 0)

                    var activeConn = openConnection(existingBytes)
                    conn = activeConn
                    activeConnection = activeConn
                    currentCoroutineContext().ensureActive()
                    activeConn.connect()
                    currentCoroutineContext().ensureActive()

                    var code = activeConn.responseCode
                    if (code == 416 && existingBytes > 0L) {
                        Log.w(
                            TAG,
                            "HTTP 416 for Range bytes=$existingBytes-; deleting partial file and retrying without Range"
                        )
                        runCatching { activeConn.disconnect() }
                        conn = null
                        activeConnection = null
                        runCatching { if (tmp.exists()) tmp.delete() }
                        existingBytes = 0L

                        activeConn = openConnection(0L)
                        conn = activeConn
                        activeConnection = activeConn
                        currentCoroutineContext().ensureActive()
                        activeConn.connect()
                        currentCoroutineContext().ensureActive()
                        code = activeConn.responseCode
                    }
                    if (code in 400..499) throw PermanentDownloadException("HTTP $code")
                    if (code !in 200..299) throw IOException("HTTP $code")

                    val resuming = existingBytes > 0L && code == HttpURLConnection.HTTP_PARTIAL
                    if (!resuming && tmp.exists()) {
                        tmp.delete()
                    }
                    val startOffset = if (resuming) existingBytes else 0L
                    val contentLen = activeConn.contentLengthLong
                    val total = when {
                        resuming && contentLen > 0L -> startOffset + contentLen
                        resuming -> parseContentRangeTotal(activeConn.getHeaderField("Content-Range"))
                        else -> contentLen
                    }
                    val totalMb = if (total > 0L) total / (1024L * 1024L) else 0L
                    val initPercent = if (total > 0L) {
                        ((startOffset * 100L) / total).toInt().coerceIn(0, 100)
                    } else {
                        0
                    }
                    downloadState.value = DownloadState.Downloading(
                        percent = initPercent,
                        downloadedMb = startOffset / (1024L * 1024L),
                        totalMb = totalMb
                    )

                    activeConn.inputStream.use { input ->
                        FileOutputStream(tmp, resuming).use { output ->
                            val buffer = ByteArray(8 * 1024)
                            var downloaded = startOffset
                            var lastReported = startOffset
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                currentCoroutineContext().ensureActive()
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (downloaded - lastReported >= 2L * 1024L * 1024L) {
                                    lastReported = downloaded
                                    val percent = if (total > 0L) {
                                        ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                    } else {
                                        0
                                    }
                                    downloadState.value = DownloadState.Downloading(
                                        percent = percent,
                                        downloadedMb = downloaded / (1024L * 1024L),
                                        totalMb = totalMb
                                    )
                                }
                            }
                            output.flush()
                        }
                    }

                    currentCoroutineContext().ensureActive()
                    val expected = if (total > 0) total else MIN_MODEL_SIZE_BYTES
                    if (tmp.length() < expected) {
                        throw PermanentDownloadException(
                            localizedContext(appCtx).getString(
                                R.string.model_download_error_size_mismatch,
                                tmp.length(),
                                expected
                            )
                        )
                    }
                    if (target.exists()) target.delete()
                    if (!tmp.renameTo(target)) {
                        tmp.copyTo(target, overwrite = true)
                        tmp.delete()
                    }

                    // Clean up previous model files if they are still around.
                    deleteLegacyModels(appCtx)

                    // New model downloaded => stale compiled caches from the old E4B model are useless.
                    clearEngineCache(appCtx)

                    downloadState.value = DownloadState.Done
                    true
                } catch (e: CancellationException) {
                    runCatching { conn?.disconnect() }
                    runCatching { if (tmp.exists()) tmp.delete() }
                    downloadState.value = DownloadState.Idle
                    throw e
                } catch (e: PermanentDownloadException) {
                    Log.e(TAG, "Model download failed permanently", e)
                    downloadState.value = DownloadState.Error(
                        e.message ?: localizedContext(appCtx).getString(R.string.model_download_error_generic)
                    )
                    runCatching { if (tmp.exists()) tmp.delete() }
                    false
                } catch (e: IOException) {
                    if (!currentCoroutineContext().isActive) {
                        runCatching { if (tmp.exists()) tmp.delete() }
                        downloadState.value = DownloadState.Idle
                        currentCoroutineContext().ensureActive()
                    }
                    Log.e(TAG, "Model download failed (transient, keeping partial file)", e)
                    downloadState.value = DownloadState.Error(
                        e.message ?: localizedContext(appCtx).getString(R.string.model_download_error_generic)
                    )
                    false
                } catch (e: Exception) {
                    if (!currentCoroutineContext().isActive) {
                        runCatching { if (tmp.exists()) tmp.delete() }
                        downloadState.value = DownloadState.Idle
                        currentCoroutineContext().ensureActive()
                    }
                    Log.e(TAG, "Model download failed", e)
                    downloadState.value = DownloadState.Error(
                        e.message ?: localizedContext(appCtx).getString(R.string.model_download_error_generic)
                    )
                    runCatching { if (tmp.exists()) tmp.delete() }
                    false
                } finally {
                    activeConnection = null
                    runCatching { conn?.disconnect() }
                }
            }
        }
    }

    /** 原子地取走引擎參考（同時清 activeEngine），回傳待關閉實例；已被取走回傳 null，杜絕重複 close。 */
    private fun takeEngineForClose(): Engine? = synchronized(abandonedEngineLock) {
        val taken = engine ?: activeEngine
        engine = null
        activeEngine = null
        engineUseGpu = null
        taken
    }

    fun deleteModel(context: Context): Boolean {
        if (!mutex.tryLock()) {
            Log.w(TAG, "deleteModel: engine busy, aborting")
            return false
        }
        try {
            takeEngineForClose()?.let { runCatching { it.close() } }
            enginePoisoned = false
            engineUseGpu = null
        } finally {
            mutex.unlock()
        }
        runCatching { modelFile(context).let { if (it.exists()) it.delete() } }
        if (downloadMutex.tryLock()) {
            try {
                val downloadActive = downloadJob?.isActive == true ||
                    downloadState.value is DownloadState.Downloading
                if (!downloadActive) {
                    runCatching { tempModelFile(context).let { if (it.exists()) it.delete() } }
                    downloadState.value = DownloadState.Idle
                }
            } finally {
                downloadMutex.unlock()
            }
        }
        deleteLegacyModels(context)
        clearEngineCache(context)
        return true
    }

    /**
     * 背景分析完之後放走引擎，釋放幾 GB RAM（模型檔唔會刪，下次再 init）。
     * 用 tryLock：推理緊（例如 in-app 分析行緊）就跳過，唔會阻住人。
     */
    fun unloadEngine() {
        if (!mutex.tryLock()) {
            Log.w(TAG, "unloadEngine: engine busy, skipping")
            return
        }
        try {
            val poisoned = enginePoisoned
            // 先原子取走引擎參考，確保背景 close 期間不會重用或重複關閉。
            val closing = takeEngineForClose()
            enginePoisoned = false
            engineUseGpu = null
            if (closing != null) {
                if (poisoned) {
                    closeAbandonedEngineAsync(closing)
                    val closer = synchronized(abandonedEngineLock) { abandonedEngineCloser }
                    closer?.join(2_000L)
                    if (closer?.isAlive == true) {
                        Log.w(TAG, "Poisoned engine close timed out; abandoning native instance")
                    }
                } else {
                    runCatching { closing.close() }
                }
            }
            Log.d(TAG, "Engine unloaded")
        } catch (t: Throwable) {
            Log.w(TAG, "unloadEngine failed", t)
        } finally {
            mutex.unlock()
        }
    }

    private fun createEngine(modelPath: String, cacheDir: String, backend: Backend): Engine {
        val created = Engine(
            EngineConfig(
                modelPath = modelPath,
                backend = backend,
                visionBackend = Backend.CPU(),
                maxNumTokens = MAX_NUM_TOKENS,
                cacheDir = cacheDir
            )
        )
        activeEngine = created
        try {
            created.initialize()
        } catch (t: Throwable) {
            runCatching { created.close() }
            throw t
        }
        return created
    }

    /** 最多保留一個未被原生 close() 放完嘅引擎；上一個仲關緊就唔再製造新棄置實例。 */
    private fun waitForPreviousAbandonedEngine() {
        val previous = synchronized(abandonedEngineLock) { abandonedEngineCloser }
        if (previous != null && previous.isAlive) {
            Log.w(TAG, "Waiting for previous abandoned engine to close")
            previous.join(10_000L)
        }
        if (previous?.isAlive == true) {
            throw IOException("Previous abandoned engine is still closing")
        }
    }

    private fun closeAbandonedEngineAsync(abandoned: Engine) {
        val closer = Thread {
            try {
                abandoned.close()
            } catch (t: Throwable) {
                Log.w(TAG, "Abandoned engine close failed", t)
            } finally {
                synchronized(abandonedEngineLock) {
                    if (abandonedEngineCloser === Thread.currentThread()) {
                        abandonedEngineCloser = null
                    }
                }
            }
        }.apply {
            name = "MediaPipeAnalyzer-abandoned-close"
            isDaemon = true
        }
        synchronized(abandonedEngineLock) { abandonedEngineCloser = closer }
        closer.start()
    }

    /** Caller must hold [mutex]. A poisoned (previously hung) engine is closed off-thread. */
    private fun getOrCreateEngine(context: Context): Engine {
        val useGpu = Prefs(context).localModelUseGpu
        engine?.let {
            if (!enginePoisoned && engineUseGpu == useGpu) return it
        }
        if (enginePoisoned) {
            waitForPreviousAbandonedEngine()
            Log.w(TAG, "Abandoning hung engine instance")
            AnalysisLog.log(context, TAG, "放棄卡死的引擎實例，背景關閉後重新建立")
            val abandoned = takeEngineForClose()
            enginePoisoned = false
            engineUseGpu = null
            if (abandoned != null) closeAbandonedEngineAsync(abandoned)
        } else if (engine != null) {
            Log.d(TAG, "Backend preference changed (useGpu=$useGpu); recreating engine")
            AnalysisLog.log(
                context, TAG,
                "本機模型後端設定已變更，關閉現有引擎並以 ${if (useGpu) "GPU" else "CPU"} 重新建立"
            )
            val stale = takeEngineForClose()
            engineUseGpu = null
            stale?.let { runCatching { it.close() } }
        }
        val modelPath = modelFile(context).absolutePath
        val engineCache = engineCacheDir(context)
        runCatching { engineCache.mkdirs() }
        val cacheDir = engineCache.absolutePath
        Log.d(TAG, "Engine cache dir: $cacheDir (${dirSizeMb(engineCache)} MB)")
        AnalysisLog.log(context, TAG, "引擎快取目錄：${dirSizeMb(engineCache)} MB")
        var actualUseGpu = useGpu
        val created = try {
            Log.d(TAG, "Engine init: ${if (useGpu) "GPU" else "CPU"} backend")
            AnalysisLog.log(context, TAG, "引擎初始化：${if (useGpu) "GPU" else "CPU"}")
            createEngine(modelPath, cacheDir, if (useGpu) Backend.GPU() else Backend.CPU())
        } catch (e: Exception) {
            actualUseGpu = !useGpu
            Log.w(TAG, "主 backend 初始化失敗，改用另一個", e)
            AnalysisLog.log(
                context, TAG,
                "主要後端初始化失敗，改用 ${if (useGpu) "CPU" else "GPU"}：${e.message ?: e.javaClass.simpleName}"
            )
            createEngine(modelPath, cacheDir, if (useGpu) Backend.CPU() else Backend.GPU())
        }
        Log.d(TAG, "Engine init done")
        AnalysisLog.log(context, TAG, "引擎就緒")
        engine = created
        engineUseGpu = useGpu
        return created
    }

    suspend fun analyze(
        context: Context,
        rawText: String,
        ocrText: String,
        sourceLabel: String,
        categoryTree: String = "",
        bitmap: Bitmap? = null,
        onBitmapEncoded: (() -> Unit)? = null
    ): AnalysisResult? = withContext(Dispatchers.IO) {
        val watchdogRunning = java.util.concurrent.atomic.AtomicBoolean(true)
        val watchdogFired = java.util.concurrent.atomic.AtomicBoolean(false)
        val generationStarted = java.util.concurrent.atomic.AtomicBoolean(false)
        val lastProgressAt = java.util.concurrent.atomic.AtomicLong(
            android.os.SystemClock.elapsedRealtime()
        )

        fun signalProgress() {
            lastProgressAt.set(android.os.SystemClock.elapsedRealtime())
        }

        val watchdog = Thread {
            try {
                while (watchdogRunning.get()) {
                    try {
                        Thread.sleep(1_000L)
                    } catch (_: InterruptedException) {
                        if (!watchdogRunning.get()) break
                    }
                    if (!watchdogRunning.get()) break
                    if (android.os.SystemClock.elapsedRealtime() - lastProgressAt.get() < 90_000L) {
                        continue
                    }
                    if (!watchdogFired.compareAndSet(false, true)) break

                    enginePoisoned = true
                    runCatching {
                        Log.w(TAG, "Stall watchdog fired; aborting native analysis")
                    }
                    runCatching {
                        AnalysisLog.log(context, TAG, "看門狗：90 秒無進展，強制中止並標記引擎為卡死")
                    }

                    activeConversation?.let { conversation ->
                        runCatching {
                            Log.w(TAG, "Watchdog closing active conversation")
                        }
                        runCatching {
                            AnalysisLog.log(context, TAG, "看門狗：嘗試關閉對話以解除原生呼叫阻塞")
                        }
                        runCatching { conversation.close() }
                    }

                    val toClose = takeEngineForClose()
                    if (toClose != null) {
                        runCatching {
                            Log.w(TAG, "Watchdog closing active engine")
                        }
                        runCatching {
                            AnalysisLog.log(context, TAG, "看門狗：嘗試關閉引擎以解除原生呼叫阻塞")
                        }
                        runCatching { toClose.close() }
                    }
                    break
                }
            } catch (t: Throwable) {
                runCatching { Log.w(TAG, "Stall watchdog failed", t) }
            }
        }.apply {
            name = "MediaPipeAnalyzer-stall-watchdog"
            isDaemon = true
        }

        try {
            if (!isReady(context)) return@withContext null

            val language = Prefs(context).analysisLanguage
            val prompt: String
            val contents: Contents
            val hasImage = bitmap != null
            if (bitmap != null) {
                prompt = AnalysisParser.buildImagePrompt(sourceLabel, categoryTree, ocrText, language)
                val scaled = scaleToMaxPixels(bitmap, MAX_IMAGE_PIXELS)
                val bytes = try {
                    jpegBytes(scaled, 90)
                } finally {
                    // 只回收此次新建的縮圖；入參 bitmap 由呼叫者決定回收時機（可於 onBitmapEncoded 提前釋放）。
                    if (scaled !== bitmap) scaled.recycle()
                }
                onBitmapEncoded?.invoke()
                contents = Contents.of(
                    Content.ImageBytes(bytes),
                    Content.Text(prompt)
                )
            } else {
                val text = AnalysisParser.combineInputText(rawText, ocrText)
                if (text.isBlank()) return@withContext null
                prompt = AnalysisParser.buildPrompt(text, sourceLabel, categoryTree, language)
                contents = Contents.of(Content.Text(prompt))
            }

            val config = ConversationConfig(
                systemInstruction = Contents.of(AnalysisParser.systemInstruction(language)),
                samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 1.0)
            )

            Log.d(TAG, "Analyze start (bitmap=$hasImage, lang=${language.id})")
            val startedAt = System.currentTimeMillis()
            AnalysisLog.log(context, TAG, "開始分析（bitmap=$hasImage，語言：${language.id}）")
            val response = withTimeoutOrNull(300_000L) {
                Log.d(TAG, "Waiting for engine lock")
                val lockAcquired = withTimeoutOrNull(180_000L) { mutex.lock() } != null
                if (!lockAcquired) {
                    Log.w(TAG, "Engine busy, skipping local model")
                    AnalysisLog.log(context, TAG, "引擎忙碌（等候鎖逾時），跳過本機模型")
                    return@withTimeoutOrNull null
                }
                signalProgress()
                try {
                    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT)
                    activeEngine = engine
                    val eng = getOrCreateEngine(context)
                    activeEngine = eng
                    signalProgress()
                    Log.d(TAG, "Engine ready, creating conversation")
                    AnalysisLog.log(context, TAG, "引擎就緒，建立對話")
                    generationStarted.set(true)
                    watchdog.start()
                    eng.createConversation(config).use { conversation ->
                        activeConversation = conversation
                        signalProgress()
                        Log.d(TAG, "Conversation created, sending message")
                        val accumulated = StringBuilder()
                        var lastPercent = 0
                        var firstTokenLogged = false
                        // 60 秒冇新 chunk 就當卡死：timeout 會取消呢個 flow，繼而中止生成，回傳 null 交返基本記錄兜底
                        conversation.sendMessageAsync(contents)
                            .timeout(60.seconds)
                            .collect { chunk ->
                                if (watchdogFired.get()) {
                                    throw StallWatchdogException("Stall watchdog fired")
                                }
                                val text = chunk.contents.contents
                                    .filterIsInstance<Content.Text>()
                                    .joinToString("") { it.text }
                                if (text.isNotEmpty()) {
                                    if (!firstTokenLogged) {
                                        firstTokenLogged = true
                                        signalProgress()
                                        Log.d(TAG, "First token")
                                        AnalysisLog.log(
                                            context, TAG,
                                            "收到第一個 token（${(System.currentTimeMillis() - startedAt) / 1000} 秒）"
                                        )
                                    }
                                    accumulated.append(text)
                                    signalProgress()
                                    val percent = minOf(95, 15 + (accumulated.length * 80 / 800))
                                    if (percent - lastPercent >= 5) {
                                        lastPercent = percent
                                        val elapsed = (System.currentTimeMillis() - startedAt) / 1000
                                        val detail = "已生成 ${accumulated.length} 字 · ${elapsed} 秒"
                                        Log.d(TAG, "Progress $percent% len=${accumulated.length} elapsed=${elapsed}s")
                                        AnalysisLog.log(context, TAG, "進度 $percent% · $detail")
                                    }
                                }
                            }
                        Log.d(TAG, "sendMessageAsync finished")
                        AnalysisLog.log(context, TAG, "生成結束，共 ${accumulated.length} 字")
                        accumulated.toString()
                    }
                } finally {
                    activeConversation = null
                    activeEngine = null
                    mutex.unlock()
                }
            }
            if (response == null) {
                if (!generationStarted.get()) {
                    // 等唔到引擎鎖只代表忙碌；呢次從未使用引擎，唔可以將佢標記為卡死。
                    Log.w(TAG, "Engine busy, skipping local model without poisoning")
                    AnalysisLog.log(context, TAG, "引擎忙碌，跳過本機模型（引擎未被使用）")
                } else {
                    Log.w(TAG, "Local model generation timed out; poisoning engine")
                    AnalysisLog.log(context, TAG, "本機模型生成逾時，標記引擎為卡死")
                    enginePoisoned = true
                }
                return@withContext null
            }
            Log.d(TAG, "Analyze done")
            AnalysisLog.log(
                context, TAG,
                "分析完成：${response.length} 字，用時 ${(System.currentTimeMillis() - startedAt) / 1000} 秒"
            )

            Log.d(TAG, "Response chars=${response.length}")
            val parsed = AnalysisParser.parse(response, rawText + "\n" + ocrText, language)
            Log.d(TAG, "Parse result: ${parsed?.title ?: "null"}")
            parsed
        } catch (t: TimeoutCancellationException) {
            // 生成中途卡住（60 秒冇 chunk）：放棄呢個引擎實例，回傳 null 交返基本記錄兜底
            Log.w(TAG, "Generation stalled (no chunk for 60s); aborting and poisoning engine")
            AnalysisLog.log(context, TAG, "生成卡住（60 秒無新內容），中止並標記引擎為卡死")
            enginePoisoned = true
            null
        } catch (t: CancellationException) {
            if (generationStarted.get()) {
                enginePoisoned = true
                Log.w(TAG, "Analysis coroutine cancelled during generation; poisoning engine", t)
                AnalysisLog.log(context, TAG, "分析協程在生成期間被取消，標記引擎為卡死")
            }
            if (watchdogFired.get() && currentCoroutineContext().isActive) {
                Log.w(TAG, "Stall watchdog aborted generation via cancellation; falling back", t)
                AnalysisLog.log(context, TAG, "看門狗中止本機模型生成，改用基本記錄")
                null
            } else {
                throw t
            }
        } catch (t: Throwable) {
            if (t is StallWatchdogException && generationStarted.get()) {
                enginePoisoned = true
            }
            Log.e(TAG, "LiteRT-LM analyze failed", t)
            AnalysisLog.log(context, TAG, "本機模型分析失敗：${t.message ?: t.javaClass.simpleName}")
            null
        } finally {
            watchdogRunning.set(false)
            runCatching { watchdog.interrupt() }
        }
    }

    private fun scaleToMaxPixels(bitmap: Bitmap, maxPixels: Long): Bitmap {
        val w = bitmap.width.toLong()
        val h = bitmap.height.toLong()
        if (w * h <= maxPixels) return bitmap
        val factor = sqrt(maxPixels.toDouble() / (w.toDouble() * h.toDouble()))
        val newWidth = (w * factor).roundToInt().coerceAtLeast(1)
        val newHeight = (h * factor).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    private fun jpegBytes(bitmap: Bitmap, quality: Int): ByteArray {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        return stream.toByteArray()
    }
}
