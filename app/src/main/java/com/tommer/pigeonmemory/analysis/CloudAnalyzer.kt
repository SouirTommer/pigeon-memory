package com.tommer.pigeonmemory.analysis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.util.Base64
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.localizedContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import kotlin.math.roundToInt

/** 透過已設定的雲端供應商使用雲端模型分析截圖及 OCR 文字。 */
object CloudAnalyzer {
    private const val TAG = "CloudAnalyzer"
    private const val REASONING_EFFORT = "low"
    private const val SESSION_HEADER = "x-opencode-session"
    private const val SESSION_ID = "ses_pigeonmemory"
    private const val OPENROUTER_TITLE_HEADER = "X-Title"
    private const val OPENROUTER_TITLE_VALUE = "Pigeon Memory"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val TRANSIENT_RETRY_DELAY_MS = 3_000L
    private const val MAX_OUTER_ATTEMPTS = 2
    private const val MAX_IMAGE_DIM = 2048
    private const val JPEG_QUALITY = 80

    fun isReady(context: Context): Boolean {
        val prefs = Prefs(context)
        return prefs.cloudEnabled && prefs.cloudKey(prefs.cloudProvider).isNotBlank()
    }

    suspend fun analyze(
        context: Context,
        rawText: String,
        ocrText: String,
        sourceLabel: String,
        categoryTree: String,
        bitmap: Bitmap? = null,
        imagePath: String? = null,
        bitmapProvider: (() -> Bitmap?)? = null
    ): AnalysisResult? = withContext(Dispatchers.IO) {
        val prefs = Prefs(context)
        val provider = prefs.cloudProvider
        val apiKey = prefs.cloudKey(provider)
        val model = prefs.cloudModel(provider)
        try {
            if (!prefs.cloudEnabled || apiKey.isBlank()) {
                return@withContext null
            }

            val imageBase64 = imagePath?.let { tryEncodePassthroughJpeg(it) }
                ?: (bitmap ?: bitmapProvider?.invoke())?.let { encodeBitmap(it) }
            val hasImage = imageBase64 != null
            if (!hasImage && rawText.isBlank() && ocrText.isBlank()) {
                return@withContext null
            }

            val language = prefs.analysisLanguage
            AnalysisLog.log(
                context, TAG,
                "開始分析（${provider.displayName} / $model，語言：${language.id}，rawText：${rawText.length} 字，ocrText：${ocrText.length} 字）"
            )

            val prompt = if (hasImage) {
                AnalysisParser.buildImagePrompt(sourceLabel, categoryTree, ocrText, language)
            } else {
                val text = AnalysisParser.combineInputText(rawText, ocrText)
                AnalysisParser.buildPrompt(text, sourceLabel, categoryTree, language)
            }

            val contentParts = JSONArray()
            if (imageBase64 != null) {
                contentParts.put(
                    JSONObject()
                        .put("type", "image_url")
                        .put(
                            "image_url",
                            JSONObject().put("url", "data:image/jpeg;base64,$imageBase64")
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
                        .put("content", AnalysisParser.systemInstruction(language))
                )
                .put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", contentParts)
                )

            var useResponseFormat = provider != CloudProvider.OPENCODE
            var requestBody = buildRequestBody(
                messages = messages,
                maxTokens = 8192,
                provider = provider,
                model = model,
                includeResponseFormat = useResponseFormat
            )
            var responseCode = -1
            var responseBody = ""
            for (attempt in 1..MAX_OUTER_ATTEMPTS) {
                val attemptStartedAt = System.currentTimeMillis()
                try {
                    var (code, body) = postRequest(
                        provider = provider,
                        apiKey = apiKey,
                        requestBody = requestBody,
                        readTimeoutMs = 120_000
                    )
                    AnalysisLog.log(
                        context, TAG,
                        "HTTP $code，用時 ${System.currentTimeMillis() - attemptStartedAt} ms"
                    )

                    if (code == HttpURLConnection.HTTP_BAD_REQUEST &&
                        useResponseFormat &&
                        shouldRetryWithoutResponseFormat(body)
                    ) {
                        val errorDetail = extractErrorDetail(body, apiKey)
                        val detailSuffix = if (errorDetail.isNotEmpty()) "：$errorDetail" else ""
                        AnalysisLog.log(
                            context, TAG,
                            "HTTP 400$detailSuffix，改為不附 response_format 重試一次"
                        )
                        val retryStartedAt = System.currentTimeMillis()
                        useResponseFormat = false
                        requestBody = buildRequestBody(
                            messages = messages,
                            maxTokens = 8192,
                            provider = provider,
                            model = model,
                            includeResponseFormat = false
                        )
                        val retryResult = postRequest(
                            provider = provider,
                            apiKey = apiKey,
                            requestBody = requestBody,
                            readTimeoutMs = 120_000
                        )
                        code = retryResult.first
                        body = retryResult.second
                        AnalysisLog.log(
                            context, TAG,
                            "重試 HTTP $code，用時 ${System.currentTimeMillis() - retryStartedAt} ms"
                        )
                    }

                    responseCode = code
                    responseBody = body

                    if (attempt < MAX_OUTER_ATTEMPTS && isTransientHttpCode(code)) {
                        val errorDetail = extractErrorDetail(body, apiKey)
                        val detailSuffix = if (errorDetail.isNotEmpty()) "：$errorDetail" else ""
                        AnalysisLog.log(
                            context, TAG,
                            "雲端分析暫時失敗（HTTP $code$detailSuffix），3 秒後重試一次"
                        )
                        delay(TRANSIENT_RETRY_DELAY_MS)
                        continue
                    }
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    coroutineContext.ensureActive()
                    if (attempt < MAX_OUTER_ATTEMPTS) {
                        val rawMessage = e.message ?: e.javaClass.simpleName
                        val safeMessage = maskKey(rawMessage, apiKey)
                        AnalysisLog.log(
                            context, TAG,
                            "雲端分析暫時失敗（$safeMessage），3 秒後重試一次"
                        )
                        delay(TRANSIENT_RETRY_DELAY_MS)
                        continue
                    }
                    throw e
                }
            }

            if (responseCode != HttpURLConnection.HTTP_OK) {
                val errorDetail = extractErrorDetail(responseBody, apiKey)
                val detailSuffix = if (errorDetail.isNotEmpty()) "：$errorDetail" else ""
                AnalysisLog.log(context, TAG, "雲端分析失敗：HTTP $responseCode$detailSuffix")
                return@withContext null
            }

            val responseJson = JSONObject(responseBody)
            val choice = responseJson.optJSONArray("choices")?.optJSONObject(0)
            val content = extractMessageContent(choice?.optJSONObject("message"))
            val finishReason = choice?.optString("finish_reason").orEmpty()
            AnalysisLog.log(
                context, TAG,
                "回應完成：finish_reason=$finishReason，內容長度：${content.length}"
            )

            if (content.isBlank()) {
                AnalysisLog.log(context, TAG, "雲端分析失敗：回應內容為空")
                return@withContext null
            }
            AnalysisParser.parse(content, rawText + "\n" + ocrText, language)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val rawMessage = e.message ?: e.javaClass.simpleName
            val safeMessage = maskKey(rawMessage, apiKey)
            AnalysisLog.log(context, TAG, "雲端分析失敗：$safeMessage")
            null
        }
    }

    /** 以目前輸入的供應商、Key 與模型發出最小請求；不記錄 Key 或請求內容。 */
    suspend fun testConnection(
        provider: CloudProvider,
        apiKey: String,
        model: String,
        context: Context? = null
    ): String = withContext(Dispatchers.IO) {
        val localizedCtx = context?.let { localizedContext(it) }
        val redacted = localizedCtx?.getString(R.string.cloud_redacted_key) ?: "[已隱藏]"
        val key = apiKey.trim()
        val resolvedModel = model.trim().ifBlank { provider.defaultModel }
        try {
            val messages = JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put("content", "Reply with OK")
            )
            val requestBody = buildRequestBody(
                messages = messages,
                maxTokens = 128,
                provider = provider,
                model = resolvedModel,
                includeResponseFormat = false
            )
            val (code, body) = postRequest(
                provider = provider,
                apiKey = key,
                requestBody = requestBody,
                readTimeoutMs = 30_000
            )
            when (code) {
                HttpURLConnection.HTTP_OK -> {
                    val hasJsonError = try {
                        JSONObject(body).optJSONObject("error") != null
                    } catch (_: Exception) {
                        false
                    }
                    if (hasJsonError) {
                        val detail = extractErrorDetail(body, key, redacted)
                        if (detail.isEmpty()) {
                            localizedCtx?.getString(R.string.cloud_test_failed_server_error)
                                ?: "失敗：伺服器回傳錯誤"
                        } else {
                            localizedCtx?.getString(R.string.cloud_test_failed_detail, detail)
                                ?: "失敗：$detail"
                        }
                    } else {
                        localizedCtx?.getString(R.string.cloud_test_success) ?: "連線成功"
                    }
                }
                HttpURLConnection.HTTP_UNAUTHORIZED ->
                    localizedCtx?.getString(R.string.cloud_test_failed_invalid_key)
                        ?: "失敗：API Key 無效，請檢查後重試"
                HttpURLConnection.HTTP_FORBIDDEN ->
                    localizedCtx?.getString(R.string.cloud_test_failed_forbidden)
                        ?: "失敗：權限不足或地區限制（HTTP 403）"
                HttpURLConnection.HTTP_NOT_FOUND ->
                    localizedCtx?.getString(R.string.cloud_test_failed_model_not_found)
                        ?: "失敗：模型名稱不存在，請檢查模型名稱"
                429 ->
                    localizedCtx?.getString(R.string.cloud_test_failed_rate_limit)
                        ?: "失敗：額度或速率已達上限，請稍後再試"
                else -> {
                    val detail = extractErrorDetail(body, key, redacted)
                    if (detail.isEmpty()) {
                        localizedCtx?.getString(R.string.cloud_test_failed_http, code)
                            ?: "失敗：HTTP $code"
                    } else {
                        localizedCtx?.getString(R.string.cloud_test_failed_http_detail, code, detail)
                            ?: "失敗：HTTP $code：$detail"
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            localizedCtx?.getString(R.string.cloud_test_failed_timeout)
                ?: "失敗：連線逾時，請檢查網絡後重試"
        } catch (e: Exception) {
            val detail = e.message?.trim()?.takeIf { it.isNotEmpty() }
                ?: e.javaClass.simpleName
            val masked = maskKey(detail, key, redacted)
            localizedCtx?.getString(R.string.cloud_test_failed_detail, masked) ?: "失敗：$masked"
        }
    }

    private suspend fun postRequest(
        provider: CloudProvider,
        apiKey: String,
        requestBody: ByteArray,
        readTimeoutMs: Int
    ): Pair<Int, String> {
        coroutineContext.ensureActive()
        val connection = openRequestConnection(
            provider = provider,
            apiKey = apiKey,
            requestBodySize = requestBody.size,
            readTimeoutMs = readTimeoutMs
        )
        val cancelHandle = coroutineContext[Job]?.invokeOnCompletion { cause ->
            if (cause is CancellationException) {
                runCatching { connection.disconnect() }
            }
        }
        try {
            connection.outputStream.use { it.write(requestBody) }
            val responseCode = connection.responseCode
            val stream = if (responseCode == HttpURLConnection.HTTP_OK) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val body = stream
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()
            return responseCode to body
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            throw e
        } finally {
            cancelHandle?.dispose()
            runCatching { connection.disconnect() }
        }
    }

    private fun extractMessageContent(message: JSONObject?): String {
        if (message == null || message.isNull("content")) return ""
        return when (val content = message.opt("content")) {
            is String -> content
            is JSONArray -> buildString {
                for (i in 0 until content.length()) {
                    if (content.isNull(i)) continue
                    when (val part = content.opt(i)) {
                        is String -> append(part)
                        is JSONObject -> {
                            val type = if (part.isNull("type")) "" else part.optString("type")
                            if ((type.isEmpty() || type == "text") && !part.isNull("text")) {
                                val text = part.opt("text")
                                if (text is String) append(text)
                            }
                        }
                    }
                }
            }
            else -> ""
        }
    }

    private fun maskKey(text: String, key: String, redacted: String = "[已隱藏]"): String =
        if (key.isNotEmpty()) text.replace(key, redacted) else text

    private fun extractErrorDetail(
        responseBody: String,
        apiKey: String,
        redacted: String = "[已隱藏]"
    ): String {
        val extracted = try {
            val errorObj = JSONObject(responseBody).optJSONObject("error")
            if (errorObj != null && !errorObj.isNull("message")) {
                errorObj.optString("message").trim().takeIf { it.isNotEmpty() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
        return if (extracted != null) {
            maskKey(extracted, apiKey, redacted)
        } else {
            maskKey(responseBody, apiKey, redacted).take(200).trim()
        }
    }

    private fun isTransientHttpCode(code: Int): Boolean =
        code == 429 || code == 502 || code == 503 || code == 504

    private fun shouldRetryWithoutResponseFormat(responseBody: String): Boolean =
        responseBody.isBlank() ||
            responseBody.contains("response_format", ignoreCase = true) ||
            responseBody.contains("json_object", ignoreCase = true) ||
            responseBody.contains("unsupported", ignoreCase = true)

    private fun buildRequestBody(
        messages: JSONArray,
        maxTokens: Int,
        provider: CloudProvider,
        model: String,
        includeResponseFormat: Boolean
    ): ByteArray {
        val body = JSONObject()
            .put("model", model)
            .put(
                if (provider == CloudProvider.OPENAI) "max_completion_tokens" else "max_tokens",
                maxTokens
            )
            .put("messages", messages)
        if (provider == CloudProvider.OPENCODE) {
            body.put("reasoning_effort", REASONING_EFFORT)
        }
        if (includeResponseFormat) {
            body.put("response_format", JSONObject().put("type", "json_object"))
        }
        return body.toString().toByteArray(Charsets.UTF_8)
    }

    private fun openRequestConnection(
        provider: CloudProvider,
        apiKey: String,
        requestBodySize: Int,
        readTimeoutMs: Int
    ): HttpURLConnection =
        (URL("${provider.baseUrl}/chat/completions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = readTimeoutMs
            doOutput = true
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json")
            when (provider) {
                CloudProvider.OPENCODE -> setRequestProperty(SESSION_HEADER, SESSION_ID)
                CloudProvider.OPENROUTER -> setRequestProperty(OPENROUTER_TITLE_HEADER, OPENROUTER_TITLE_VALUE)
                else -> Unit
            }
            setFixedLengthStreamingMode(requestBodySize)
        }

    /**
     * 若截圖檔本身已是未超出 [MAX_IMAGE_DIM] 且無需 EXIF 方向校正的 JPEG，
     * 直接將檔案位元組編碼為 Base64，省去解碼與重新壓縮。
     */
    private fun tryEncodePassthroughJpeg(path: String): String? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.isFile || file.length() <= 0L) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (!bounds.outMimeType.equals("image/jpeg", ignoreCase = true) ||
            bounds.outWidth <= 0 ||
            bounds.outHeight <= 0
        ) {
            return null
        }
        if (maxOf(bounds.outWidth, bounds.outHeight) > MAX_IMAGE_DIM) {
            return null
        }
        val orientation = try {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Exception) {
            return null
        }
        if (orientation != ExifInterface.ORIENTATION_NORMAL &&
            orientation != ExifInterface.ORIENTATION_UNDEFINED
        ) {
            return null
        }
        return try {
            Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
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
