package com.tommer.pigeonmemory.analysis

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.Prefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/** 透過 OpenCode Go 使用雲端模型分析截圖及 OCR 文字。 */
object CloudAnalyzer {
    private const val TAG = "CloudAnalyzer"
    private const val ENDPOINT = "https://opencode.ai/zen/go/v1/chat/completions"
    private const val MAX_IMAGE_DIM = 2048
    private const val JPEG_QUALITY = 80

    fun isReady(context: Context): Boolean {
        val prefs = Prefs(context)
        return prefs.cloudEnabled && prefs.cloudKey.isNotBlank()
    }

    suspend fun analyze(
        context: Context,
        rawText: String,
        ocrText: String,
        sourceLabel: String,
        categoryTree: String,
        bitmap: Bitmap?
    ): AnalysisResult? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            if (!isReady(context) ||
                (bitmap == null && rawText.isBlank() && ocrText.isBlank())
            ) {
                return@withContext null
            }

            val startedAt = System.currentTimeMillis()
            AnalysisLog.log(
                context, TAG,
                "開始分析（rawText：${rawText.length} 字，ocrText：${ocrText.length} 字）"
            )

            val prompt = if (bitmap != null) {
                AnalysisParser.buildImagePrompt(sourceLabel, categoryTree, ocrText)
            } else {
                val text = listOf(rawText, ocrText)
                    .filter { it.isNotBlank() }
                    .joinToString("\n")
                    .take(3000)
                AnalysisParser.buildPrompt(text, sourceLabel, categoryTree)
            }

            val contentParts = JSONArray()
            if (bitmap != null) {
                val base64 = encodeBitmap(bitmap)
                contentParts.put(
                    JSONObject()
                        .put("type", "image_url")
                        .put(
                            "image_url",
                            JSONObject().put("url", "data:image/jpeg;base64,$base64")
                        )
                )
            }
            contentParts.put(
                JSONObject()
                    .put("type", "text")
                    .put("text", prompt)
            )

            val messages = JSONArray()
                .put(
                    JSONObject()
                        .put("role", "system")
                        .put("content", "你是一個個人記憶整理助手，只輸出 JSON，不要加任何解釋。")
                )
                .put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", contentParts)
                )

            val requestBody = JSONObject()
                .put("model", "kimi-k3.1-pro")
                .put("reasoning_effort", "low")
                .put("max_tokens", 8192)
                .put("messages", messages)
                .toString()
                .toByteArray(Charsets.UTF_8)

            connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 120_000
                doOutput = true
                setRequestProperty(
                    "Authorization",
                    "Bearer ${Prefs(context).cloudKey.trim()}"
                )
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("x-opencode-session", "ses_pigeonmemory")
                setFixedLengthStreamingMode(requestBody.size)
            }

            connection.outputStream.use { it.write(requestBody) }

            val responseCode = connection.responseCode
            AnalysisLog.log(
                context, TAG,
                "HTTP $responseCode，用時 ${System.currentTimeMillis() - startedAt} ms"
            )

            if (responseCode != HttpURLConnection.HTTP_OK) {
                val errorResponse = connection.errorStream
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()
                AnalysisLog.log(context, TAG, "回應長度：${errorResponse.length}")
                AnalysisLog.log(context, TAG, "雲端分析失敗：HTTP $responseCode")
                return@withContext null
            }

            val responseBody = connection.inputStream
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            val responseJson = JSONObject(responseBody)
            val choice = responseJson.optJSONArray("choices")?.optJSONObject(0)
            val content = choice?.optJSONObject("message")?.optString("content").orEmpty()
            val finishReason = choice?.optString("finish_reason").orEmpty()
            AnalysisLog.log(
                context, TAG,
                "回應完成：finish_reason=$finishReason，內容長度：${content.length}"
            )

            if (content.isBlank()) {
                AnalysisLog.log(context, TAG, "雲端分析失敗：回應內容為空")
                return@withContext null
            }
            AnalysisParser.parse(content, rawText + "\n" + ocrText)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AnalysisLog.log(
                context, TAG,
                "雲端分析失敗：${e.message ?: e.javaClass.simpleName}"
            )
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun encodeBitmap(bitmap: Bitmap): String {
        val scaled = scaleToMaxDim(bitmap, MAX_IMAGE_DIM)
        return try {
            ByteArrayOutputStream().use { output ->
                if (!scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) {
                    throw IllegalStateException("JPEG 壓縮失敗")
                }
                Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
            }
        } finally {
            // 只回收今次新建的縮圖；入參 bitmap 由呼叫方擁有。
            if (scaled !== bitmap) scaled.recycle()
        }
    }

    private fun scaleToMaxDim(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = maxOf(w, h)
        if (longest <= maxDim) return bitmap
        val scale = maxDim.toDouble() / longest.toDouble()
        val newWidth = (w * scale).roundToInt().coerceIn(1, maxDim)
        val newHeight = (h * scale).roundToInt().coerceIn(1, maxDim)
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }
}
