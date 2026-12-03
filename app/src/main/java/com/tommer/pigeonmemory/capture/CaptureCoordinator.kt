package com.tommer.pigeonmemory.capture

import android.content.Context
import android.graphics.Bitmap
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.analysis.CloudAnalyzer
import com.tommer.pigeonmemory.analysis.bareFallbackResult
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.OcrUtil
import com.tommer.pigeonmemory.util.Prefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * 擷取流程（用戶 2026-11-30 定案）：唔好一律分析。
 * 截圖 -> 先存低畫面（status=pending，唔入主列表）-> Live Update 出「分析」掣 ->
 * 用戶撳分析就喺背景做 OCR + 分析入庫（唔開 App）；撳捨棄／劃走通知就刪走。
 * 分析用本機模型（MediaPipeAnalyzer / LiteRT-LM），唔得就只留基本記錄。
 */
object CaptureCoordinator {
    private const val TAG = "Capture"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val captureMutex = Mutex()
    // 用引用計數追蹤分析中項目：多個入口同時標記同一 id 時，任何一個完成都唔會誤清其他入口嘅標記。
    private val analysisRefCounts =
        java.util.concurrent.ConcurrentHashMap<Long, java.util.concurrent.atomic.AtomicInteger>()
    private val analysisStartedAt = java.util.concurrent.ConcurrentHashMap<Long, Long>()
    @Volatile
    private var orphanCleanupDone = false

    /** 標記項目正喺本進程內分析中（含 ViewModel 手動重新分析），避免被 cleanupStale 誤判為中斷。 */
    fun markAnalysisStarted(id: Long) {
        analysisRefCounts.computeIfAbsent(id) { java.util.concurrent.atomic.AtomicInteger(0) }
            .incrementAndGet()
        analysisStartedAt[id] = System.currentTimeMillis()
    }

    /** 清除項目的分析中標記（引用計數歸零先真正移除）。 */
    fun markAnalysisFinished(id: Long) {
        val remaining = analysisRefCounts[id]?.decrementAndGet() ?: 0
        if (remaining <= 0) {
            analysisRefCounts.remove(id)
            analysisStartedAt.remove(id)
        }
    }

    private fun isAnalysisActive(id: Long): Boolean = (analysisRefCounts[id]?.get() ?: 0) > 0

    fun captureNow(
        context: Context,
        bitmap: Bitmap?,
        windowText: String,
        sourcePackage: String,
        sourceUri: String? = null
    ) {
        val appContext = context.applicationContext
        val app = appContext as PigeonApp
        scope.launch {
            try {
                val label = try {
                    val pm = appContext.packageManager
                    pm.getApplicationLabel(pm.getApplicationInfo(sourcePackage, 0)).toString()
                } catch (e: Exception) {
                    sourcePackage
                }

                var shotPath: String? = null
                val itemId = captureMutex.withLock {
                    var shotFile: File? = null
                    try {
                        if (bitmap != null) {
                            shotFile = try {
                                writeCaptureBitmap(appContext, bitmap)
                            } finally {
                                if (!bitmap.isRecycled) bitmap.recycle()
                            }
                            shotPath = shotFile.absolutePath
                        }
                        // 只取代同一來源、仍未開始分析嘅 pending；其他來源同 analyzing 項目保留。
                        app.repository.pendingBySourceLabel(label).forEach { old ->
                            old.screenshotPath?.let { File(it).delete() }
                            app.repository.delete(old)
                        }
                        app.repository.insert(
                            MemoryItem(
                                sourcePackage = sourcePackage,
                                sourceLabel = label,
                                screenshotPath = shotPath,
                                rawText = windowText,
                                title = "待分析",
                                status = "pending",
                                analyzer = "none",
                                sourceUri = sourceUri
                            )
                        )
                    } catch (e: Exception) {
                        shotFile?.delete()
                        throw e
                    }
                }
                // 自動分析：設定開咗，或者偵測到係一鍵閃記（前景 App 係 aimemory）就直接分析，唔出待分析提示
                val auto = Prefs(appContext).autoAnalyze || sourcePackage == "com.oplus.aimemory"
                if (auto) {
                    try {
                        AnalysisService.start(appContext, itemId)
                    } catch (e: Exception) {
                        // 擷取已經成功寫入；前景服務被背景限制擋下時，保留可手動分析嘅入口。
                        AnalysisLog.log(
                            appContext, TAG,
                            "自動分析服務啟動失敗 #$itemId：${e.message ?: e.javaClass.simpleName}，改用待分析通知"
                        )
                        try {
                            LiveUpdateManager.showPending(appContext, itemId, label, imagePath = shotPath)
                        } catch (fallbackError: Exception) {
                            AnalysisLog.log(
                                appContext, TAG,
                                "待分析通知失敗 #$itemId：${fallbackError.message ?: fallbackError.javaClass.simpleName}"
                            )
                        }
                    }
                } else {
                    LiveUpdateManager.showPending(appContext, itemId, label, imagePath = shotPath)
                }
                vibrate(appContext)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(appContext, "擷取失敗：${e.message}", Toast.LENGTH_SHORT).show()
                }
            } finally {
                if (bitmap?.isRecycled == false) bitmap.recycle()
            }
        }
    }

    /** 手動加圖：由相片選擇器揀圖，直接分析，唔出任何通知。 */
    fun captureManualImage(context: Context, uri: android.net.Uri) {
        val appContext = context.applicationContext
        val app = appContext as PigeonApp
        scope.launch {
            try {
                val bitmap = com.tommer.pigeonmemory.util.decodeBitmapDownsampled(
                    appContext, uri, 2048, applyExif = true
                ) ?: return@launch
                val file = try {
                    writeCaptureBitmap(appContext, bitmap)
                } finally {
                    bitmap.recycle()
                }
                val itemId = try {
                    app.repository.insert(
                        MemoryItem(
                            sourcePackage = "",
                            sourceLabel = "手動加入",
                            screenshotPath = file.absolutePath,
                            rawText = "",
                            title = "待分析",
                            status = "pending",
                            analyzer = "none",
                            sourceUri = uri.toString()
                        )
                    )
                } catch (e: Exception) {
                    file.delete()
                    throw e
                }
                analyzePending(appContext, itemId, notify = false)
            } catch (e: Exception) {
                AnalysisLog.log(appContext, TAG, "手動加圖失敗：${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun startAnalyzePending(context: Context, itemId: Long, notify: Boolean = true) {
        val appContext = context.applicationContext
        scope.launch { analyzePending(appContext, itemId, notify) }
    }

    /** 用戶撳咗「分析」：OCR（需要時）-> 本機 AI -> 唔得就只留基本記錄。 */
    suspend fun analyzePending(
        context: Context,
        itemId: Long,
        notify: Boolean = true,
        unloadAfter: Boolean = true
    ) {
        val appContext = context.applicationContext
        val app = appContext as PigeonApp
        val item = app.repository.getById(itemId) ?: return
        if (item.status != "pending") return
        // DB 原子認領，避免通知、服務同手動入口同時分析同一項目。
        // 先標記再認領：避免認領成功到標記之間嘅空窗被 cleanupStale 誤判為中斷。
        markAnalysisStarted(itemId)
        if (app.repository.claimPending(itemId) != 1) {
            markAnalysisFinished(itemId)
            return
        }
        var ocrText = item.ocrText
        var bmp: Bitmap? = null
        try {
            AnalysisLog.log(appContext, TAG, "開始分析 #$itemId（${item.title}，來源：${item.sourceLabel}）")

            if (item.screenshotPath != null) {
                bmp = com.tommer.pigeonmemory.util.decodeBitmapDownsampled(item.screenshotPath, 2048)
            }
            if (ocrText.isBlank() && item.rawText.length < 40 && bmp != null) {
                if (notify) {
                    LiveUpdateManager.showProgress(appContext, itemId, "辨識文字中", 35, "分析中")
                }
                ocrText = OcrUtil.recognize(bmp)
            }

            // 分類完全動態：餵實際用過嘅分類樹；一個都冇就交俾 AI 自己作
            val categoryTree = app.repository.categoryTree()
            val cloudReady = CloudAnalyzer.isReady(appContext)
            val cloudResult = if (cloudReady) {
                if (notify) {
                    LiveUpdateManager.showProgress(appContext, itemId, "雲端 AI 分析中", 75, "分析中")
                }
                AnalysisLog.log(appContext, TAG, "使用雲端 AI 分析 #$itemId")
                CloudAnalyzer.analyze(
                    appContext, item.rawText, ocrText, item.sourceLabel, categoryTree, bmp
                )
            } else {
                null
            }
            if (cloudResult != null) {
                applyResult(app, itemId, ocrText, cloudResult, "cloud")
                AnalysisLog.log(
                    appContext, TAG,
                    "分析完成 #$itemId（${cloudResult.title}，分類：${cloudResult.category}，分析器：cloud）"
                )
                if (notify) {
                    showCompletionNotification(appContext, app, itemId, cloudResult.category)
                }
            } else {
                if (cloudReady) {
                    AnalysisLog.log(appContext, TAG, "雲端 AI 無結果，改用本機模型 #$itemId")
                }
                if (notify) {
                    LiveUpdateManager.showProgress(appContext, itemId, "本機 AI 分析中", 75, "分析中")
                }
                // 只用本地模型（LiteRT-LM，可直接讀圖）；模型未下載／失敗就只留基本記錄
                val mpResult = if (MediaPipeAnalyzer.isReady(appContext)) {
                    AnalysisLog.log(appContext, TAG, "使用本機模型分析 #$itemId")
                    MediaPipeAnalyzer.analyze(
                        appContext, item.rawText, ocrText, item.sourceLabel, categoryTree, bmp
                    )
                } else {
                    AnalysisLog.log(appContext, TAG, "本機模型未就緒，直接建立基本記錄 #$itemId")
                    null
                }
                if (mpResult != null) {
                    applyResult(app, itemId, ocrText, mpResult, "mediapipe")
                    AnalysisLog.log(
                        appContext, TAG,
                        "分析完成 #$itemId（${mpResult.title}，分類：${mpResult.category}，分析器：mediapipe）"
                    )
                    if (notify) {
                        showCompletionNotification(appContext, app, itemId, mpResult.category)
                    }
                } else {
                    AnalysisLog.log(appContext, TAG, "本機模型無結果，改用基本記錄 #$itemId")
                    val result = bareFallbackResult(item.rawText, ocrText, item.sourceLabel)
                    applyResult(app, itemId, ocrText, result, "none")
                    AnalysisLog.log(
                        appContext, TAG,
                        "分析完成 #$itemId（${result.title}，分類：${result.category}，分析器：none）"
                    )
                    if (notify) {
                        showCompletionNotification(appContext, app, itemId, result.category)
                    }
                }
            }
        } catch (e: CancellationException) {
            // 被取消（例如前景服務停止）：收好通知之後照樣拋返出去
            throw e
        } catch (e: Exception) {
            // 分析出錯就只留基本記錄，唔好卡住 analyzing
            AnalysisLog.log(
                appContext, TAG,
                "分析出錯 #$itemId：${e.message ?: e.javaClass.simpleName}，改用基本記錄"
            )
            try {
                val result = bareFallbackResult(item.rawText, ocrText, item.sourceLabel)
                applyResult(app, itemId, ocrText, result, "none")
                AnalysisLog.log(
                    appContext, TAG,
                    "分析完成 #$itemId（${result.title}，分類：${result.category}，分析器：none）"
                )
                if (notify) {
                    showCompletionNotification(appContext, app, itemId, result.category)
                }
            } catch (_: Exception) {
                LiveUpdateManager.finish(appContext, itemId)
            }
        } finally {
            if (bmp?.isRecycled == false) bmp.recycle()
            markAnalysisFinished(itemId)
            // 任何離場路徑（包括取消）：只要未入庫（status 未變 "done"）就收起進度通知，避免孤兒通知
            withContext(NonCancellable) {
                // 手動加圖等非 Service 路徑亦要放走引擎；busy 時 unloadEngine 會自行跳過。
                if (unloadAfter) {
                    try {
                        MediaPipeAnalyzer.unloadEngine()
                    } catch (t: Throwable) {
                        AnalysisLog.log(appContext, TAG, "釋放本機引擎失敗：${t.message ?: t.javaClass.simpleName}")
                    }
                }
                try {
                    if (app.repository.getById(itemId)?.status != "done") {
                        LiveUpdateManager.finish(appContext, itemId)
                    }
                } catch (_: Exception) { /* 收通知失敗唔影響分析流程 */ }
            }
        }
    }

    /** 清理：超過 24 小時未撳分析嘅 pending 刪走；唔喺本進程運行中嘅 analyzing 即時恢復。 */
    suspend fun cleanupStale(context: Context) {
        val appContext = context.applicationContext
        val app = appContext as PigeonApp
        try {
            val now = System.currentTimeMillis()
            app.repository.stalePending(now - 24 * 3600 * 1000L).forEach { item ->
                item.screenshotPath?.let { File(it).delete() }
                app.repository.delete(item)
                LiveUpdateManager.finish(appContext, item.id)
            }
            app.repository.analyzing()
                .filterNot { isAnalysisActive(it.id) }
                .forEach { item ->
                    // 首次分析未完成前嘅預設 category 係 "其他"，所以要先確認已有分析痕跡先直接還原 done。
                    val hasExistingAnalysis = (item.title != "待分析" || item.analyzer != "none") &&
                        (item.summary.isNotBlank() || item.category != "待分類")
                    if (hasExistingAnalysis) {
                        app.repository.updateStatus(item.id, "done")
                        LiveUpdateManager.finish(appContext, item.id)
                        AnalysisLog.log(appContext, TAG, "恢復中斷分析 #${item.id}：保留原有內容並還原 done")
                    } else {
                        val shotFile = item.screenshotPath?.let { File(it) }
                        if (shotFile != null && shotFile.isFile) {
                            app.repository.updateStatus(item.id, "pending")
                            try {
                                AnalysisService.start(appContext, item.id)
                                AnalysisLog.log(appContext, TAG, "恢復中斷分析 #${item.id}：重新排入分析服務")
                            } catch (e: Exception) {
                                val result = bareFallbackResult(item.rawText, item.ocrText, item.sourceLabel)
                                app.repository.updateAnalysisResult(
                                    id = item.id,
                                    title = result.title,
                                    summary = result.summary,
                                    category = result.category,
                                    subcategory = result.subcategory,
                                    tagsCsv = result.tags.joinToString(","),
                                    entitiesJson = JSONObject(result.entities).toString(),
                                    actionItemsCsv = result.actionItems.joinToString("\n"),
                                    ocrText = item.ocrText,
                                    analyzer = "none",
                                    status = "done"
                                )
                                LiveUpdateManager.finish(appContext, item.id)
                                AnalysisLog.log(
                                    appContext, TAG,
                                    "恢復中斷分析 #${item.id}：服務啟動失敗（${e.message ?: e.javaClass.simpleName}），已補基本記錄"
                                )
                            }
                        } else {
                            val result = bareFallbackResult(item.rawText, item.ocrText, item.sourceLabel)
                            val updated = app.repository.completeIfStillAnalyzing(
                                id = item.id,
                                title = result.title,
                                summary = result.summary,
                                category = result.category,
                                subcategory = result.subcategory,
                                tagsCsv = result.tags.joinToString(","),
                                entitiesJson = JSONObject(result.entities).toString(),
                                actionItemsCsv = result.actionItems.joinToString("\n"),
                                ocrText = item.ocrText,
                                analyzer = "none"
                            )
                            // 只有原子補完成功先收通知；正常分析已完成的項目唔再覆寫。
                            if (updated == 1) {
                                LiveUpdateManager.finish(appContext, item.id)
                                AnalysisLog.log(appContext, TAG, "恢復中斷分析 #${item.id}：截圖已遺失，已補基本記錄")
                            }
                        }
                    }
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 清理失敗（DB／分析器）唔可以經 lifecycleScope 無 handler 嘅 launch 拋出去 crash
            AnalysisLog.log(appContext, TAG, "cleanupStale 失敗：${e.message ?: e.javaClass.simpleName}")
        }
        if (!orphanCleanupDone) {
            orphanCleanupDone = true
            cleanupOrphanFiles(appContext)
        }
    }

    /** 清理孤兒截圖檔同過期分享暫存檔（每個進程只跑一次，失敗唔拋出）。 */
    suspend fun cleanupOrphanFiles(context: Context) {
        val appContext = context.applicationContext
        val app = appContext as PigeonApp
        try {
            val now = System.currentTimeMillis()
            var deletedShots = 0
            var deletedCache = 0

            val shotsDir = File(appContext.filesDir, "screenshots")
            if (shotsDir.isDirectory) {
                val knownPaths = app.repository.allScreenshotPaths().toHashSet()
                val shotCutoff = now - 5 * 60 * 1000L
                shotsDir.listFiles()?.forEach { file ->
                    val modified = file.lastModified()
                    if (file.isFile &&
                        file.absolutePath !in knownPaths &&
                        modified > 0L &&
                        modified < shotCutoff &&
                        file.delete()
                    ) {
                        deletedShots++
                    }
                }
            }

            val cacheDir = appContext.cacheDir
            if (cacheDir.isDirectory) {
                val cacheCutoff = now - 3600 * 1000L
                cacheDir.listFiles()?.forEach { file ->
                    val modified = file.lastModified()
                    if (file.isFile &&
                        file.name.startsWith("shared_image_") &&
                        modified > 0L &&
                        modified < cacheCutoff &&
                        file.delete()
                    ) {
                        deletedCache++
                    }
                }
            }

            if (deletedShots > 0 || deletedCache > 0) {
                AnalysisLog.log(
                    appContext, TAG,
                    "清理孤兒檔完成：截圖 $deletedShots 個、暫存 $deletedCache 個"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AnalysisLog.log(appContext, TAG, "cleanupOrphanFiles 失敗：${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** 分析完成通知：一律用普通完成通知（查看＋關閉）。 */
    private fun maybeShowDone(context: Context, itemId: Long, category: String, itemTitle: String) {
        LiveUpdateManager.showDone(context, itemId, category, itemTitle)
    }

    /** 回傳 true = 已出取餐／取件碼卡。 */
    internal suspend fun maybeShowPickupCode(context: Context, app: PigeonApp, itemId: Long): Boolean {
        val appContext = context.applicationContext
        return try {
            val item = app.repository.getById(itemId) ?: return false
            val codes = try {
                val arr = JSONObject(item.entitiesJson).optJSONArray("codes")
                if (arr == null) emptyList()
                else (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            } catch (e: Exception) {
                emptyList()
            }
            if (codes.isEmpty()) return false
            val text = listOf(item.rawText, item.ocrText, item.title, item.summary).joinToString("\n")
            // 只認真正嘅取餐號／取件碼；普通訂單號碼（追蹤／付款用、冇取餐指示）唔出卡
            val mealLabel = listOf("取餐號", "取餐碼", "取餐編號").any { text.contains(it) }
            val pickupLabel = listOf("取件碼", "取件號", "取件編號").any { text.contains(it) }
            val counterHint = listOf("取餐櫃檯", "取餐處", "取餐口", "櫃檯領取", "到櫃檯領取")
                .any { text.contains(it) }
            fun isShortCode(code: String): Boolean {
                val trimmed = code.trim()
                return trimmed.length <= 7 && trimmed.any { it.isDigit() }
            }
            val explicitPickupLabel = mealLabel || pickupLabel
            val shortSceneHint = counterHint || text.contains("取件")
            val candidate = codes.firstOrNull { code ->
                explicitPickupLabel || (shortSceneHint && isShortCode(code))
            } ?: return false
            val kind = when {
                mealLabel || counterHint || text.contains("取餐") -> "取餐號"
                else -> "取件碼"
            }
            LiveUpdateManager.showPickupCode(appContext, itemId, candidate, kind, item.sourceLabel)
            true
        } catch (e: Exception) { false /* 出通知失敗唔影響分析流程 */ }
    }

    /**
     * 分析完成後只出一張卡：有取餐／取件碼就出碼卡，「已存入」通知唔出（避免兩張卡疊住）；
     * 冇碼先出「已存入」（查看＋關閉）。
     */
    private suspend fun showCompletionNotification(
        context: Context, app: PigeonApp, itemId: Long, category: String
    ) {
        // 項目可能喺分析期間被新擷取或清理刪走，唔好為已不存在嘅列出了完成通知。
        if (app.repository.getById(itemId) == null) return
        if (maybeShowPickupCode(context, app, itemId)) return
        val itemTitle = app.repository.getById(itemId)?.title ?: return
        maybeShowDone(context, itemId, category, itemTitle)
    }

    private suspend fun applyResult(
        app: PigeonApp, itemId: Long, ocrText: String,
        result: com.tommer.pigeonmemory.analysis.AnalysisResult, analyzer: String
    ) {
        val saved = app.repository.getById(itemId) ?: return
        val updated = app.repository.update(
            saved.copy(
                ocrText = ocrText,
                title = result.title,
                summary = result.summary,
                category = result.category,
                subcategory = result.subcategory,
                tagsCsv = result.tags.joinToString(","),
                entitiesJson = JSONObject(result.entities).toString(),
                actionItemsCsv = result.actionItems.joinToString("\n"),
                status = "done",
                analyzer = analyzer
            )
        )
        if (updated <= 0) return
        // 設定開咗就刪圖庫原圖（App 副本保留）；冇 MANAGE_MEDIA 授權就唔刪
        val uriStr = saved.sourceUri
        if (!uriStr.isNullOrBlank() && Prefs(app).removeOriginalAfterAnalyze && canManageMedia(app)) {
            try {
                app.contentResolver.delete(android.net.Uri.parse(uriStr), null, null)
                val done = app.repository.getById(itemId)
                if (done != null) app.repository.update(done.copy(sourceUri = null))
            } catch (e: Exception) { /* 刪唔到就留低，唔好影響分析結果 */ }
        }
    }

    fun saveText(context: Context, text: String, sourceLabel: String) {
        val appContext = context.applicationContext
        val app = appContext as PigeonApp
        scope.launch {
            try {
                val result = bareFallbackResult(text, "", sourceLabel)
                app.repository.insert(
                    MemoryItem(
                        sourceLabel = sourceLabel,
                        rawText = text,
                        title = result.title,
                        summary = result.summary,
                        category = result.category,
                        subcategory = result.subcategory,
                        tagsCsv = result.tags.joinToString(","),
                        entitiesJson = JSONObject(result.entities).toString(),
                        actionItemsCsv = result.actionItems.joinToString("\n")
                    )
                )
                withContext(Dispatchers.Main) {
                    Toast.makeText(appContext, "已存入鴿子記憶倉", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                // 分析／入庫失敗都唔可以俾佢傳到 uncaught-exception handler 度 crash
                AnalysisLog.log(appContext, TAG, "saveText 失敗：${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    private fun writeCaptureBitmap(context: Context, bitmap: Bitmap): File {
        val dir = File(context.filesDir, "screenshots").apply { mkdirs() }
        val file = File(dir, "shot_${UUID.randomUUID()}.jpg")
        try {
            FileOutputStream(file).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)) {
                    throw IllegalStateException("截圖編碼失敗")
                }
            }
            return file
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    private fun canManageMedia(context: Context): Boolean =
        android.os.Build.VERSION.SDK_INT >= 31 && android.provider.MediaStore.canManageMedia(context)

    private fun vibrate(context: Context) {
        try {
            val v = context.getSystemService(Vibrator::class.java)
            v?.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: Exception) { /* ignore */ }
    }
}
