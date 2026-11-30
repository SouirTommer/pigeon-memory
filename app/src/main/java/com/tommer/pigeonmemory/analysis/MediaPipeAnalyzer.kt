package com.tommer.pigeonmemory.analysis

import android.content.Context
import android.util.Log
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 本地 LLM 分析器（MediaPipe LLM Inference / tasks-genai）。
 * 用 Qwen2.5-1.5B-Instruct q8 .task，完全離線、可背景執行。
 */
object MediaPipeAnalyzer {

    const val MODEL_URL =
        "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.task"

    private const val MODEL_FILE_NAME = "qwen2.5-1.5b-instruct-q8.task"
    private const val TAG = "MediaPipeAnalyzer"

    sealed interface DownloadState {
        object Idle : DownloadState
        data class Downloading(val percent: Int, val downloadedMb: Long, val totalMb: Long) : DownloadState
        object Done : DownloadState
        data class Error(val message: String) : DownloadState
    }

    val downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)

    @Volatile
    private var llm: LlmInference? = null
    private val lock = Any()

    fun modelFile(context: Context): File = File(File(context.filesDir, "models"), MODEL_FILE_NAME)

    fun isReady(context: Context): Boolean {
        val f = modelFile(context)
        return f.exists() && f.length() > 100_000_000L
    }

    suspend fun download(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (downloadState.value is DownloadState.Downloading) return@withContext false

        val target = modelFile(context)
        val tmp = File(target.absolutePath + ".tmp")
        var conn: HttpURLConnection? = null
        try {
            target.parentFile?.mkdirs()
            downloadState.value = DownloadState.Downloading(0, 0, 0)

            conn = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 30_000
                readTimeout = 60_000
                requestMethod = "GET"
            }
            conn.connect()

            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")

            val total = conn.contentLengthLong
            val totalMb = if (total > 0) total / (1024L * 1024L) else 0L

            conn.inputStream.use { input ->
                FileOutputStream(tmp).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var downloaded = 0L
                    var lastReported = 0L
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded - lastReported >= 2L * 1024L * 1024L) {
                            lastReported = downloaded
                            val percent = if (total > 0) ((downloaded * 100L) / total).toInt() else 0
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

            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }

            downloadState.value = DownloadState.Done
            true
        } catch (e: Exception) {
            Log.e(TAG, "Model download failed", e)
            downloadState.value = DownloadState.Error(e.message ?: "下載失敗")
            runCatching { if (tmp.exists()) tmp.delete() }
            false
        } finally {
            conn?.disconnect()
        }
    }

    fun deleteModel(context: Context) {
        modelFile(context).delete()
        synchronized(lock) {
            llm?.close()
            llm = null
        }
        downloadState.value = DownloadState.Idle
    }

    private fun getOrCreate(context: Context): LlmInference = synchronized(lock) {
        llm ?: LlmInference.createFromOptions(
            context.applicationContext,
            LlmInference.LlmInferenceOptions.builder()
                .setModelPath(modelFile(context).absolutePath)
                .setMaxTokens(1024)
                .setTopK(40)
                .setTemperature(0.2f)
                .setRandomSeed(101)
                .build()
        ).also { llm = it }
    }

    suspend fun analyze(
        context: Context,
        rawText: String,
        ocrText: String,
        sourceLabel: String,
        categories: List<String> = emptyList()
    ): AnalysisResult? = withContext(Dispatchers.IO) {
        try {
            val text = listOf(rawText, ocrText)
                .filter { it.isNotBlank() }
                .joinToString("\n")
                .take(3000)
            if (text.isBlank()) return@withContext null
            if (!isReady(context)) return@withContext null

            val prompt = NanoAnalyzer.buildPrompt(text, sourceLabel, categories)
            val wrapped =
                "<|im_start|>system\n你係一個個人記憶整理助手，只輸出 JSON，唔好加任何解釋。<|im_end|>\n" +
                    "<|im_start|>user\n" + prompt + "<|im_end|>\n" +
                    "<|im_start|>assistant\n"

            val response = synchronized(lock) {
                getOrCreate(context).generateResponse(wrapped)
            }
            NanoAnalyzer.parse(response)
        } catch (e: Exception) {
            Log.e(TAG, "MediaPipe analyze failed", e)
            null
        }
    }
}
