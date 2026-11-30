package com.tommer.pigeonmemory.util

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("pigeon_prefs", Context.MODE_PRIVATE)

    var snapKeyWatch: Boolean
        get() = sp.getBoolean("snap_key_watch", false)
        set(v) = sp.edit().putBoolean("snap_key_watch", v).apply()

    var useGemini: Boolean
        get() = sp.getBoolean("use_gemini", false)
        set(v) = sp.edit().putBoolean("use_gemini", v).apply()

    var geminiKey: String
        get() = sp.getString("gemini_key", "") ?: ""
        set(v) = sp.edit().putString("gemini_key", v).apply()

    var museBridge: Boolean
        get() = sp.getBoolean("muse_bridge", false)
        set(v) = sp.edit().putBoolean("muse_bridge", v).apply()

    /** 分析方式二選一："local"（本機 AI）或 "muse"。預設沿用舊 muse_bridge 設定。 */
    var analyzerMode: String
        get() = sp.getString("analyzer_mode", null)
            ?: if (sp.getBoolean("muse_bridge", false)) "muse" else "local"
        set(v) = sp.edit().putString("analyzer_mode", v).apply()

    var debugKeys: Boolean
        get() = sp.getBoolean("debug_keys", false)
        set(v) = sp.edit().putBoolean("debug_keys", v).apply()

    var lastScreenshotId: Long
        get() = sp.getLong("last_screenshot_id", 0L)
        set(v) = sp.edit().putLong("last_screenshot_id", v).apply()

    var lastScreenshotDateAddedSec: Long
        get() = sp.getLong("last_screenshot_date_added_sec", 0L)
        set(v) = sp.edit().putLong("last_screenshot_date_added_sec", v).apply()
}

object OcrUtil {
    suspend fun recognize(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(
            ChineseTextRecognizerOptions.Builder().build()
        )
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { cont.resume(it.text) }
            .addOnFailureListener { cont.resume("") }
    }
}
