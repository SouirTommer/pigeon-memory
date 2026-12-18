package com.tommer.pigeonmemory.util

import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.Log
import com.tommer.pigeonmemory.analysis.AnalysisLanguage
import com.tommer.pigeonmemory.analysis.CloudProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume

/** 解碼圖片並縮到最長邊 maxDim，避免全尺寸 bitmap 食記憶體。 */
fun decodeBitmapDownsampled(path: String, maxDim: Int = 1024): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(path, opts)
    } catch (_: OutOfMemoryError) {
        null
    }
}

/** 由 URI 解碼圖片並按最長邊降採樣，避免入口先建立全尺寸 bitmap。 */
fun decodeBitmapDownsampled(
    context: Context,
    uri: Uri,
    maxDim: Int = 2048,
    applyExif: Boolean = false
): Bitmap? {
    fun queryStatSize(): Long = runCatching {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
    }.getOrDefault(-1L)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val decoded = try {
        val boundsStream = context.contentResolver.openInputStream(uri)
        if (boundsStream == null) {
            AnalysisLog.log(context, "Decode", "解碼失敗：無法開啟串流，uri=$uri，size=${queryStatSize()}")
            return null
        }
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            AnalysisLog.log(
                context,
                "Decode",
                "解碼失敗：bounds 無效，uri=$uri，size=${queryStatSize()}，bounds=${bounds.outWidth}x${bounds.outHeight}，mime=${bounds.outMimeType}"
            )
            return null
        }
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decodeStream = context.contentResolver.openInputStream(uri)
        if (decodeStream == null) {
            AnalysisLog.log(context, "Decode", "解碼失敗：無法開啟串流，uri=$uri，size=${queryStatSize()}")
            return null
        }
        val result = decodeStream.use { BitmapFactory.decodeStream(it, null, opts) }
        if (result == null) {
            AnalysisLog.log(
                context,
                "Decode",
                "解碼失敗：decodeStream 回傳 null，uri=$uri，size=${queryStatSize()}，bounds=${bounds.outWidth}x${bounds.outHeight}，mime=${bounds.outMimeType}，sample=$sample"
            )
            return null
        }
        result
    } catch (e: OutOfMemoryError) {
        AnalysisLog.log(
            context,
            "Decode",
            "解碼失敗：${e.javaClass.name}：${e.message}，uri=$uri，size=${queryStatSize()}，bounds=${bounds.outWidth}x${bounds.outHeight}，mime=${bounds.outMimeType}"
        )
        return null
    } catch (e: Exception) {
        AnalysisLog.log(
            context,
            "Decode",
            "解碼失敗：${e.javaClass.name}：${e.message}，uri=$uri，size=${queryStatSize()}，bounds=${bounds.outWidth}x${bounds.outHeight}，mime=${bounds.outMimeType}"
        )
        return null
    }

    return if (applyExif) applyExifOrientation(context, uri, decoded) else decoded
}

private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
    val orientation = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    } catch (_: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
            matrix.setRotate(180f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.setRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.setRotate(-90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
        else -> return bitmap
    }
    return try {
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        rotated
    } catch (_: OutOfMemoryError) {
        bitmap
    }
}

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("pigeon_prefs", Context.MODE_PRIVATE)

    var screenshotWatch: Boolean
        // fallback reads the pre-rename storage key so existing installs keep their setting
        get() = sp.getBoolean("screenshot_watch", sp.getBoolean("snap_" + "key_watch", false))
        set(v) = sp.edit().putBoolean("screenshot_watch", v).apply()


    var lastScreenshotId: Long
        get() = sp.getLong("last_screenshot_id", 0L)
        set(v) = sp.edit().putLong("last_screenshot_id", v).apply()

    /** 解碼失敗嘅截圖 id；配合重試次數，避免永久壞檔卡住水位。 */
    var failedScreenshotId: Long
        get() = sp.getLong("failed_screenshot_id", 0L)
        set(v) = sp.edit().putLong("failed_screenshot_id", v).apply()

    var failedScreenshotAttempts: Int
        get() = sp.getInt("failed_screenshot_attempts", 0)
        set(v) = sp.edit().putInt("failed_screenshot_attempts", v).apply()

    /** 上次截圖解碼失敗計次時間（毫秒），重試冷卻用。 */
    var lastFailedAtMs: Long
        get() = sp.getLong("last_failed_at_ms", 0L)
        set(v) = sp.edit().putLong("last_failed_at_ms", v).apply()

    /** 快速擷取前嘅延遲（毫秒）。 */
    var captureDelayMs: Int
        get() = sp.getInt("capture_delay_ms", 500).coerceIn(0, 1000)
        set(v) = sp.edit().putInt("capture_delay_ms", v.coerceIn(0, 1000)).apply()

    /** 上次截圖觸發延遲（秒）：截圖時間 → 監聽 job 執行時間，-1 = 未量度。 */
    var lastTriggerDelaySec: Long
        get() = sp.getLong("last_trigger_delay_sec", -1L)
        set(v) = sp.edit().putLong("last_trigger_delay_sec", v).apply()

    /** 是否於首頁顯示已入庫原圖的清理提示；預設關閉。 */
    var showOriginalCleanupPrompt: Boolean
        get() = sp.getBoolean("show_original_cleanup_prompt", false)
        set(v) = sp.edit().putBoolean("show_original_cleanup_prompt", v).apply()

    /** 本地模型用 GPU 加速（快但分析時手機可能 lag）；預設關＝用 CPU。 */
    var localModelUseGpu: Boolean
        get() = sp.getBoolean("local_model_use_gpu", false)
        set(v) = sp.edit().putBoolean("local_model_use_gpu", v).apply()

    /** 優先使用雲端 AI 分析；預設關。 */
    var cloudEnabled: Boolean
        get() = sp.getBoolean("cloud_enabled", false)
        set(v) = sp.edit().putBoolean("cloud_enabled", v).apply()

    var cloudProvider: CloudProvider
        get() = CloudProvider.fromId(sp.getString("cloud_provider", "opencode"))
        set(v) = sp.edit().putString("cloud_provider", v.id).apply()

    fun cloudKey(provider: CloudProvider): String {
        // 舊版單一 Key 遷移：只在 cloud_key_opencode 從未寫入時執行，
        // 避免日後用戶主動清空 OpenCode Go Key 後被舊值復活。
        if (provider == CloudProvider.OPENCODE && !sp.contains("cloud_key_opencode")) {
            val legacy = sp.getString("cloud_key", "") ?: ""
            if (legacy.isNotEmpty()) {
                sp.edit().putString("cloud_key_opencode", legacy).apply()
            }
        }
        return (sp.getString("cloud_key_${provider.id}", "") ?: "").trim()
    }

    fun setCloudKey(provider: CloudProvider, value: String) {
        sp.edit().putString("cloud_key_${provider.id}", value.trim()).apply()
    }

    fun cloudModel(provider: CloudProvider): String =
        (sp.getString("cloud_model_${provider.id}", "") ?: "").trim()
            .ifBlank { provider.defaultModel }

    fun setCloudModel(provider: CloudProvider, value: String) {
        sp.edit().putString("cloud_model_${provider.id}", value.trim()).apply()
    }

    /** 取餐號／取件碼常駐通知；預設開。 */
    var pickupNotificationEnabled: Boolean
        get() = sp.getBoolean("pickup_notification_enabled", true)
        set(v) = sp.edit().putBoolean("pickup_notification_enabled", v).apply()

    /** 取餐碼通知所屬記憶 id；-1 表示冇，供 process 重啟後清理孤兒通知。 */
    var pickupNotificationItemId: Long
        get() = sp.getLong("pickup_notification_item_id", -1L)
        set(v) = sp.edit().putLong("pickup_notification_item_id", v).apply()

    var autoAnalyze: Boolean
        get() = sp.getBoolean("auto_analyze", false)
        set(v) = sp.edit().putBoolean("auto_analyze", v).apply()

    var autoDeleteOnPickup: Boolean
        get() = sp.getBoolean("auto_delete_on_pickup", true)
        set(v) = sp.edit().putBoolean("auto_delete_on_pickup", v).apply()

    /** 是否已顯示長按多選提示；預設未顯示。 */
    var multiSelectHintShown: Boolean
        get() = sp.getBoolean("multi_select_hint_shown", false)
        set(v) = sp.edit().putBoolean("multi_select_hint_shown", v).apply()

    /** 是否已完成首次設定引導；預設未完成。 */
    var onboardingDone: Boolean
        get() = sp.getBoolean("onboarding_done", false)
        set(v) = sp.edit().putBoolean("onboarding_done", v).apply()

    /** 是否已於引導完成後主動請求過執行期權限；預設未請求。 */
    var runtimePermissionsPrompted: Boolean
        get() = sp.getBoolean("runtime_permissions_prompted", false)
        set(v) = sp.edit().putBoolean("runtime_permissions_prompted", v).apply()

    /** 主題模式：system（跟隨系統）、light（淺色）或 dark（深色）。 */
    var themeMode: String
        get() = sp.getString("theme_mode", "system") ?: "system"
        set(v) = sp.edit().putString("theme_mode", v).apply()

    /** 是否使用系統動態配色（Material You）；預設開啟。 */
    var useDynamicColor: Boolean
        get() = sp.getBoolean("use_dynamic_color", true)
        set(v) = sp.edit().putBoolean("use_dynamic_color", v).apply()

    /** 未使用動態配色時的強調色；預設為藍色。 */
    var accentColor: String
        get() = sp.getString("accent_color", "blue") ?: "blue"
        set(v) = sp.edit().putString("accent_color", v).apply()

    /** App 介面語言：zh（繁體中文，預設）或 en（English）；不跟隨系統語言。 */
    var appLanguage: String
        get() = normalizeAppLanguage(sp.getString("app_language", APP_LANGUAGE_ZH))
        set(v) = sp.edit().putString("app_language", normalizeAppLanguage(v)).apply()

    /** AI 分析輸出語言：zh-TW（繁體中文，預設）或 en（English）。 */
    var analysisLanguage: AnalysisLanguage
        get() = AnalysisLanguage.fromId(sp.getString("analysis_language", AnalysisLanguage.ZH_TW.id))
        set(v) = sp.edit().putString("analysis_language", v.id).apply()

    /** 是否記錄分析日誌；預設開啟，關閉後不再寫入日誌檔。 */
    var analysisLogEnabled: Boolean
        get() = sp.getBoolean("analysis_log_enabled", true)
        set(v) = sp.edit().putBoolean("analysis_log_enabled", v).apply()
}

/** 解析 "yyyy-MM-dd HH:mm" 或 "yyyy-MM-dd" 成 epoch millis；解析唔到回 null。
 *  allDayUtc 為 true 時，純日期（"yyyy-MM-dd"）以 UTC 午夜解析（供 CalendarContract 全日事件使用）。 */
fun parseEventTimeMillis(s: String, allDayUtc: Boolean = false): Long? {
    val value = s.trim()
    val timed = try {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).parse(value)?.time
    } catch (e: Exception) { null }
    if (timed != null) return timed
    return try {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            if (allDayUtc) timeZone = TimeZone.getTimeZone("UTC")
        }.parse(value)?.time
    } catch (e: Exception) { null }
}

/** 由 entitiesJson 攞 codes 陣列（取餐號／取件碼等）；冇就回空清單。 */
fun codesOf(entitiesJson: String): List<String> {
    return try {
        val arr = JSONObject(entitiesJson).optJSONArray("codes") ?: return emptyList()
        (0 until arr.length()).mapNotNull { i ->
            arr.optString(i).takeIf { it.isNotBlank() }
        }
    } catch (e: Exception) {
        emptyList()
    }
}

private val URL_REGEX = Regex(
    """(?:https?://|www\.)[A-Za-z0-9\-._~:/?#\[\]@!&'()*+,;=%]+""",
    RegexOption.IGNORE_CASE
)

/**
 * 從文字抽取連結：僅辨識 https?:// 或 www. 開頭（不分大小寫）的 ASCII 合法網址字元，
 * 避免 OCR 將後續中文字或標點黏連；剔除尾隨標點，www. 補上 https://，
 * 將 http/https scheme 正規化為小寫，並以小寫加去尾端 / 作為去重鍵（最多 10 條）。
 */
fun extractUrls(text: String): List<String> {
    val seen = mutableSetOf<String>()
    return URL_REGEX.findAll(text)
        .map { it.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}') }
        .map {
            when {
                it.startsWith("www.", ignoreCase = true) -> "https://$it"
                it.startsWith("https://", ignoreCase = true) -> "https://" + it.substring(8)
                it.startsWith("http://", ignoreCase = true) -> "http://" + it.substring(7)
                else -> it
            }
        }
        .filter { it.length > 8 }
        .filter { seen.add(it.lowercase().trimEnd('/')) }
        .take(10)
        .toList()
}

/** 開日曆 App 預填新活動（用戶確認先入）。全日事件預設結束時間為下一日 UTC 午夜（exclusive end）；有時間事件預設長度 1 小時。 */
fun buildCalendarInsertIntent(
    title: String,
    beginMillis: Long,
    location: String?,
    description: String,
    endMillis: Long? = null,
    allDay: Boolean = false
): Intent {
    val resolvedEnd = endMillis ?: (beginMillis + if (allDay) 86_400_000L else 3600_000L)
    return Intent(Intent.ACTION_INSERT)
        .setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMillis)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, resolvedEnd)
        .putExtra(CalendarContract.Events.TITLE, title)
        .putExtra(CalendarContract.Events.EVENT_LOCATION, location ?: "")
        .putExtra(CalendarContract.Events.DESCRIPTION, description)
        .apply {
            if (allDay) putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
        }
}

/** 開 Google Maps 搜尋地址。 */
fun buildMapsIntent(place: String): Intent =
    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(place)))

object OcrUtil {
    private const val TAG = "OcrUtil"
    private val recognizeMutex = Mutex()
    private val recognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    suspend fun recognize(bitmap: Bitmap, context: Context? = null): String =
        recognizeMutex.withLock {
            suspendCancellableCoroutine { cont ->
                try {
                    recognizer.process(InputImage.fromBitmap(bitmap, 0))
                        .addOnSuccessListener {
                            if (cont.isActive) cont.resume(it.text)
                        }
                        .addOnFailureListener { e ->
                            Log.w(TAG, "文字辨識失敗", e)
                            if (context != null) {
                                AnalysisLog.log(
                                    context,
                                    "OCR",
                                    "文字辨識失敗：${e.message ?: e.javaClass.simpleName}"
                                )
                            }
                            if (cont.isActive) cont.resume("")
                        }
                        .addOnCanceledListener {
                            Log.w(TAG, "文字辨識已取消")
                            if (context != null) {
                                AnalysisLog.log(context, "OCR", "文字辨識已取消")
                            }
                            if (cont.isActive) cont.resume("")
                        }
                } catch (e: Exception) {
                    Log.w(TAG, "文字辨識失敗", e)
                    if (context != null) {
                        AnalysisLog.log(
                            context,
                            "OCR",
                            "文字辨識失敗：${e.message ?: e.javaClass.simpleName}"
                        )
                    }
                    if (cont.isActive) cont.resume("")
                }
            }
        }
}
