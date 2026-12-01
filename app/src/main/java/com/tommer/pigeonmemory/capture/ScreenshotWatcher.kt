package com.tommer.pigeonmemory.capture

import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import com.tommer.pigeonmemory.MainActivity
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.Prefs

/**
 * 截圖偵測（銀行安全版）：用戶用系統截圖（例如實體鍵），
 * 呢度監聽 MediaStore 新截圖，一出現就自動入倉（OCR 分析）。
 * 唔使用無障礙服務、唔使用 READ_LOGS。
 * 兩張截圖喺 2.5 秒內出現 = 雙按：開記憶倉，唔入第二張。
 */
class ScreenshotWatcher(private val context: Context) {

    private var observer: ContentObserver? = null
    private var thread: HandlerThread? = null

    fun start() {
        if (observer != null) return
        val prefs = Prefs(context)
        if (prefs.lastScreenshotId == 0L) {
            // 第一次啟動：記低現有最新 id，唔好將舊截圖全部入倉
            prefs.lastScreenshotId = latestScreenshotId()
        }
        thread = HandlerThread("pigeon-shot-watch").apply { start() }
        val handler = Handler(thread!!.looper)
        val obs = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                checkLatest()
            }
        }
        observer = obs
        context.contentResolver.registerContentObserver(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, obs
        )
    }

    fun stop() {
        observer?.let { context.contentResolver.unregisterContentObserver(it) }
        observer = null
        thread?.quitSafely()
        thread = null
    }

    fun latestScreenshotId(): Long {
        return try {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID),
                null, null, "${MediaStore.Images.Media._ID} DESC"
            )?.use { c -> if (c.moveToFirst()) c.getLong(0) else 0L } ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    /** 最新一張圖嘅 DATE_ADDED（秒），量度觸發延遲用；揾唔到回 0。 */
    fun latestScreenshotDateAddedSec(): Long {
        return try {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media.DATE_ADDED),
                null, null, "${MediaStore.Images.Media._ID} DESC"
            )?.use { c -> if (c.moveToFirst()) c.getLong(0) else 0L } ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    companion object {
        private val lock = Any()
    }

    fun checkLatest() {
        synchronized(lock) {
            AnalysisLog.log(context, "ScreenshotWatch", "checkLatest 被呼叫")
            val prefs = Prefs(context)
            try {
                val projection = arrayOf(
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.RELATIVE_PATH,
                    MediaStore.Images.Media.DATE_ADDED
                )
                context.contentResolver.query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    projection, null, null, "${MediaStore.Images.Media._ID} DESC"
                )?.use { c ->
                    if (!c.moveToFirst()) return
                    val id = c.getLong(0)
                    val path = c.getString(1) ?: ""
                    val dateAddedSec = c.getLong(2)
                    if (id <= prefs.lastScreenshotId) return
                    if (!path.contains("Screenshots", ignoreCase = true)) {
                        if (path.isBlank()) return
                        // 唔係截圖：記低 id 唔好重複檢查
                        prefs.lastScreenshotId = id
                        AnalysisLog.log(context, "ScreenshotWatch", "新圖非截圖，略過 #$id")
                        return
                    }
                    // 只處理啱啱影嘅截圖（10 分鐘內）：JobScheduler 觸發可以有延遲，唔好用 30 秒窗食咗張圖
                    val ageSec = System.currentTimeMillis() / 1000 - dateAddedSec
                    if (ageSec > 600) {
                        prefs.lastScreenshotId = id
                        AnalysisLog.log(context, "ScreenshotWatch", "截圖已過期（${ageSec} 秒），略過 #$id")
                        return
                    }
                    prefs.lastScreenshotId = id

                    // 雙按判斷：同上一張已入倉截圖嘅 DATE_ADDED 相差 4 秒內
                    // （系統存檔／MediaStore 寫入有延遲，唔用 handler 時間）
                    val isDoublePress = prefs.lastScreenshotDateAddedSec > 0L &&
                        dateAddedSec >= prefs.lastScreenshotDateAddedSec &&
                        dateAddedSec - prefs.lastScreenshotDateAddedSec <= 4L
                    if (isDoublePress) {
                        // 雙按：開記憶倉，唔入第二張
                        AnalysisLog.log(context, "ScreenshotWatch", "雙按，開記憶倉 #$id")
                        val intent = Intent(context, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        return
                    }
                    prefs.lastScreenshotDateAddedSec = dateAddedSec

                    val uri = Uri.withAppendedPath(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id.toString()
                    )
                    val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                        BitmapFactory.decodeStream(input)
                    }
                    // 用 UsageStats 揾截圖嗰刻嘅前景 App（需要「使用情況存取權」）
                    val pkg = ForegroundAppResolver.foregroundPackageAt(context, dateAddedSec * 1000)
                    if (bitmap != null) {
                        CaptureCoordinator.captureNow(context, bitmap, "", pkg, uri.toString())
                        AnalysisLog.log(context, "ScreenshotWatch", "新截圖入倉 #$id")
                    }
                }
            } catch (e: Exception) {
                // 權限未授予或查詢失敗：靜默等下一次變化
            }
        }
    }
}
