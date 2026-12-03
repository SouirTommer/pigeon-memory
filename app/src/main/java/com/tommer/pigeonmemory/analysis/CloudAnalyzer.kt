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
    private const val MODEL = "kimi-k3.1-pro"
    private const val REASONING_EFFORT = "low"
    private const val SESSION_HEADER = "x-opencode-session"
    private const val SESSION_ID = "ses_pigeonmemory"
    private const val CONNECT_TIMEOUT_MS = 15_000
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
                val text = AnalysisParser.combineInputText(rawText, ocrText)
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
                        .put("content", AnalysisParser.SYSTEM_INSTRUCTION)
                )
                .put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", contentParts)
                )

            val requestBody = buildRequestBody(messages, maxTokens = 8192)
            connection = openRequestConnection(
                apiKey = Prefs(context).cloudKey.trim(),
                requestBodySize = requestBody.size,
                readTimeoutMs = 120_000
            )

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

    /** 以目前輸入的 Key 發出最小請求；不記錄 Key 或請求內容。 */
    suspend fun testConnection(apiKey: String): String = withContext(Dispatchers.IO) {
        val key = apiKey.trim()
        var connection: HttpURLConnection? = null
        try {
            val messages = JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put("content", "ping")
            )
            val requestBody = buildRequestBody(messages, maxTokens = 256)
            connection = openRequestConnection(
                apiKey = key,
                requestBodySize = requestBody.size,
                readTimeoutMs = 30_000
            )
            connection.outputStream.use { it.write(requestBody) }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_OK) {
                "連線成功"
            } else {
                val errorResponse = connection.errorStream
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()
                val safeErrorResponse = if (key.isNotEmpty()) {
                    errorResponse.replace(key, "[已隱藏]")
                } else {
                    errorResponse
                }
                val detail = safeErrorResponse.take(200).trim()
                if (detail.isEmpty()) "失敗：HTTP $code" else "失敗：HTTP $code：$detail"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val detail = e.message?.trim()?.takeIf { it.isNotEmpty() }
                ?: e.javaClass.simpleName
            val safeDetail = if (key.isNotEmpty()) {
                detail.replace(key, "[已隱藏]")
            } else {
                detail
            }
            "失敗：$safeDetail"
        } finally {
            connection?.disconnect()
        }
    }

    private fun buildRequestBody(messages: JSONArray, maxTokens: Int): ByteArray =
        JSONObject()
            .put("model", MODEL)
            .put("reasoning_effort", REASONING_EFFORT)
            .put("max_tokens", maxTokens)
            .put("messages", messages)
            .toString()
            .toByteArray(Charsets.UTF_8)

    private fun openRequestConnection(
        apiKey: String,
        requestBodySize: Int,
        readTimeoutMs: Int
    ): HttpURLConnection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = readTimeoutMs
        doOutput = true
        setRequestProperty("Authorization", "Bearer $apiKey")
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty(SESSION_HEADER, SESSION_ID)
        setFixedLengthStreamingMode(requestBodySize)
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
