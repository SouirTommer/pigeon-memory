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
import kotlin.math.sqrt

/** 透過 OpenCode Go 使用雲端模型分析截圖及 OCR 文字。 */
object CloudAnalyzer {
    private const val TAG = "CloudAnalyzer"
    private const val ENDPOINT = "https://opencode.ai/zen/go/v1/chat/completions"
    private const val MAX_IMAGE_PIXELS = 600_000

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
                .put("model", "deepseek-v4.1-flash")
                .put("stream", false)
                .put("max_tokens", 4096)
                .put("messages", messages)
                .toString()
                .toByteArray(Charsets.UTF_8)

            connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 60_000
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
            AnalysisLog.log(context, TAG, "HTTP $responseCode")

            val responseStream = if (responseCode == HttpURLConnection.HTTP_OK) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val response = responseStream?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            }.orEmpty()
            AnalysisLog.log(context, TAG, "回應長度：${response.length}")

            if (responseCode != HttpURLConnection.HTTP_OK) {
                AnalysisLog.log(context, TAG, "雲端分析失敗：HTTP $responseCode")
                return@withContext null
            }

            val content = JSONObject(response)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
            AnalysisLog.log(
                context, TAG,
                "回應內容（首 800 字）：${content.take(800)}"
            )
            AnalysisParser.parse(content)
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
        val scaled = scaleToMaxPixels(bitmap, MAX_IMAGE_PIXELS)
        return try {
            ByteArrayOutputStream().use { output ->
                if (!scaled.compress(Bitmap.CompressFormat.JPEG, 85, output)) {
                    throw IllegalStateException("JPEG 壓縮失敗")
                }
                Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
            }
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
    }

    private fun scaleToMaxPixels(bitmap: Bitmap, maxPixels: Int): Bitmap {
        val pixels = bitmap.width.toDouble() * bitmap.height.toDouble()
        if (pixels <= maxPixels.toDouble() || pixels <= 0.0) return bitmap
        val factor = sqrt(maxPixels.toDouble() / pixels)
        val width = (bitmap.width * factor).toInt().coerceAtLeast(1)
        val height = (bitmap.height * factor).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }
}
