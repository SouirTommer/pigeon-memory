package com.tommer.pigeonmemory.capture

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.Prefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 截圖偵測（銀行安全版）：用戶用系統截圖（例如實體鍵），
 * 呢度監聽 MediaStore 新截圖，一出現就自動入倉（OCR 分析）。
 * 唔使用無障礙服務、唔使用 READ_LOGS。
 */
class ScreenshotWatcher(private val context: Context) {

    fun latestScreenshotId(): Long {
        return try {
            val latestCompletedId = queryLatestCompletedId()
            val earliestPendingId = queryEarliestRecentPendingId()
            if (earliestPendingId != null && earliestPendingId > 0L) {
                minOf(latestCompletedId, earliestPendingId - 1L).coerceAtLeast(0L)
            } else {
                latestCompletedId
            }
        } catch (e: Exception) {
            0L
        }
    }

    private fun queryLatestCompletedId(): Long {
        val queryArgs = Bundle().apply {
            putStringArray(
                ContentResolver.QUERY_ARG_SORT_COLUMNS,
                arrayOf(MediaStore.Images.Media._ID)
            )
            putInt(
                ContentResolver.QUERY_ARG_SORT_DIRECTION,
                ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
            )
            putInt(ContentResolver.QUERY_ARG_LIMIT, 1)
        }
        return context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID),
            queryArgs,
            null
        )?.use { c -> if (c.moveToFirst()) c.getLong(0) else 0L } ?: 0L
    }

    /** 找出仍在寫入中（IS_PENDING != 0）且在新鮮度範圍內、可能為截圖的最小 _ID，避免初始水位跳過尚未完成的截圖。 */
    private fun queryEarliestRecentPendingId(): Long? {
        val cutoffSec = System.currentTimeMillis() / 1000 - FRESHNESS_CUTOFF_SEC
        val queryArgs = Bundle().apply {
            putString(
                ContentResolver.QUERY_ARG_SQL_SELECTION,
                "${MediaStore.Images.Media.IS_PENDING} != 0 AND ${MediaStore.Images.Media.DATE_ADDED} >= ?"
            )
            putStringArray(
                ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                arrayOf(cutoffSec.toString())
            )
            putStringArray(
                ContentResolver.QUERY_ARG_SORT_COLUMNS,
                arrayOf(MediaStore.Images.Media._ID)
            )
            putInt(
                ContentResolver.QUERY_ARG_SORT_DIRECTION,
                ContentResolver.QUERY_SORT_DIRECTION_ASCENDING
            )
            putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
        }
        return context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.RELATIVE_PATH,
                MediaStore.Images.Media.DISPLAY_NAME
            ),
            queryArgs,
            null
        )?.use { c ->
            var earliestId: Long? = null
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val path = c.getString(1) ?: ""
                val displayName = c.getString(2) ?: ""
                if (path.isNotBlank() && !isScreenshotEntry(path, displayName)) {
                    continue
                }
                earliestId = id
                break
            }
            earliestId
        }
    }

    companion object {
        private const val TAG = "ScreenshotWatch"
        private const val FRESHNESS_CUTOFF_SEC = 600L
        private val checkMutex = Mutex()
        private val recheckLock = Any()
        private val recheckScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        @Volatile
        private var recheckScheduled = false

        internal fun isScreenshotEntry(path: String, displayName: String): Boolean =
            path.contains("Screenshot", ignoreCase = true) ||
                path.contains("截圖") ||
                path.contains("截屏") ||
                displayName.startsWith("Screenshot", ignoreCase = true)
    }

    private fun scheduleDelayedRecheck() {
        val appContext = context.applicationContext
        val shouldSchedule = synchronized(recheckLock) {
            if (recheckScheduled) {
                false
            } else {
                recheckScheduled = true
                true
            }
        }
        if (!shouldSchedule) return
        recheckScope.launch {
            try {
                delay(5_000L)
            } finally {
                synchronized(recheckLock) { recheckScheduled = false }
            }
            if (!Prefs(appContext).screenshotWatch) return@launch
            ScreenshotWatcher(appContext).checkLatest()
        }
        AnalysisLog.log(appContext, "ScreenshotWatch", "已排程 5 秒後重檢")
    }

    private fun advanceWatermark(prefs: Prefs, id: Long) {
        if (id > prefs.lastScreenshotId) {
            prefs.lastScreenshotId = id
        }
    }

    suspend fun checkLatest(): Unit = withContext(Dispatchers.IO) {
        checkMutex.withLock {
            Log.d(TAG, "checkLatest 被呼叫")
            val prefs = Prefs(context)
            try {
                val projection = arrayOf(
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.RELATIVE_PATH,
                    MediaStore.Images.Media.DATE_ADDED,
                    MediaStore.Images.Media.SIZE,
                    MediaStore.Images.Media.DISPLAY_NAME,
                    MediaStore.Images.Media.IS_PENDING
                )
                val checkStartSec = System.currentTimeMillis() / 1000L
                val cutoffSec = checkStartSec - FRESHNESS_CUTOFF_SEC
                val queryArgs = Bundle().apply {
                    putString(
                        ContentResolver.QUERY_ARG_SQL_SELECTION,
                        "${MediaStore.Images.Media._ID} > ? AND ${MediaStore.Images.Media.DATE_ADDED} >= ?"
                    )
                    putStringArray(
                        ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                        arrayOf(prefs.lastScreenshotId.toString(), cutoffSec.toString())
                    )
                    putStringArray(
                        ContentResolver.QUERY_ARG_SORT_COLUMNS,
                        arrayOf(MediaStore.Images.Media._ID)
                    )
                    putInt(
                        ContentResolver.QUERY_ARG_SORT_DIRECTION,
                        ContentResolver.QUERY_SORT_DIRECTION_ASCENDING
                    )
                    putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
                }
                context.contentResolver.query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    queryArgs,
                    null
                )?.use { c ->
                    var pendingSkippedWatermark = 0L
                    var skippedNonScreenshotCount = 0
                    var lastSkippedId = 0L
                    var latestMatchedDateAddedSec = 0L
                    try {
                        // 逐張由舊到新處理；遇上仍在寫入中的截圖或未知路徑（IS_PENDING=1）、解碼失敗或入庫失敗就停在該張之前，不推前水位。
                        while (c.moveToNext()) {
                            val id = c.getLong(0)
                            val path = c.getString(1) ?: ""
                            val dateAddedSec = c.getLong(2)
                            val sizeBytes = c.getLong(3)
                            val displayName = c.getString(4) ?: ""
                            val isPending = c.getInt(5) != 0
                            val isScreenshot = isScreenshotEntry(path, displayName)
                            if (!isScreenshot && (!isPending || path.isNotBlank())) {
                                // 非截圖（包含已知非截圖路徑但尚在寫入中的圖片）：屬確定略過，於本輪結束時一次推前水位並記錄日誌。
                                pendingSkippedWatermark = id
                                skippedNonScreenshotCount++
                                lastSkippedId = id
                                continue
                            }
                            if (isPending) {
                                AnalysisLog.log(context, "ScreenshotWatch", "圖片尚在寫入中（IS_PENDING=1），稍後重試 #$id")
                                scheduleDelayedRecheck()
                                return@withContext
                            }
                            if (displayName.startsWith("pigeon_", ignoreCase = true)) {
                                advanceWatermark(prefs, id)
                                AnalysisLog.log(context, "ScreenshotWatch", "本 App 存回圖庫的圖片，略過 #$id")
                                continue
                            }
                            if (dateAddedSec > latestMatchedDateAddedSec) {
                                latestMatchedDateAddedSec = dateAddedSec
                            }

                            val uri = Uri.withAppendedPath(
                                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id.toString()
                            )
                            val bitmap = try {
                                com.tommer.pigeonmemory.util.decodeBitmapDownsampled(context, uri, 2048)
                            } catch (e: Exception) {
                                AnalysisLog.log(
                                    context,
                                    "ScreenshotWatch",
                                    "截圖解碼例外 #$id：${e.javaClass.name}：${e.message}，size=$sizeBytes"
                                )
                                null
                            }
                            if (bitmap == null) {
                                val nowMs = System.currentTimeMillis()
                                if (sizeBytes <= 0L && (nowMs / 1000L - dateAddedSec) <= 30L) {
                                    AnalysisLog.log(context, "ScreenshotWatch", "截圖檔案未就緒（size=0），稍後重試 #$id")
                                    scheduleDelayedRecheck()
                                    return@withContext
                                }
                                val isNewId = prefs.failedScreenshotId != id
                                if (isNewId) {
                                    prefs.lastFailedAtMs = 0L
                                } else if (nowMs - prefs.lastFailedAtMs < 5_000L) {
                                    AnalysisLog.log(context, "ScreenshotWatch", "截圖解碼失敗，冷卻中不計次 #$id")
                                    scheduleDelayedRecheck()
                                    return@withContext
                                }
                                val attempts = if (isNewId) 1 else prefs.failedScreenshotAttempts + 1
                                prefs.failedScreenshotId = id
                                prefs.failedScreenshotAttempts = attempts
                                prefs.lastFailedAtMs = nowMs
                                if (attempts >= 5) {
                                    // 永久壞檔不可永遠卡住後續截圖。
                                    advanceWatermark(prefs, id)
                                    prefs.failedScreenshotId = 0L
                                    prefs.failedScreenshotAttempts = 0
                                    prefs.lastFailedAtMs = 0L
                                    AnalysisLog.log(context, "ScreenshotWatch", "截圖解碼失敗 5 次，放棄 #$id")
                                    continue
                                }
                                AnalysisLog.log(context, "ScreenshotWatch", "截圖解碼失敗，稍後重試 #$id（$attempts/5）")
                                scheduleDelayedRecheck()
                                return@withContext
                            }

                            // 使用 UsageStats 找出截圖當下的前景 App（需要「使用情況存取權」）
                            val pkg = ForegroundAppResolver.foregroundPackageAt(context, dateAddedSec * 1000)
                            val itemId = CaptureCoordinator.captureNow(context, bitmap, "", pkg, uri.toString())
                            if (itemId == null) {
                                AnalysisLog.log(context, "ScreenshotWatch", "截圖寫入失敗，稍後重試 #$id")
                                scheduleDelayedRecheck()
                                return@withContext
                            }
                            advanceWatermark(prefs, id)
                            if (prefs.failedScreenshotId == id) {
                                prefs.failedScreenshotId = 0L
                                prefs.failedScreenshotAttempts = 0
                                prefs.lastFailedAtMs = 0L
                            }
                            AnalysisLog.log(context, "ScreenshotWatch", "新截圖入倉 #$id")
                        }
                    } finally {
                        if (skippedNonScreenshotCount > 0) {
                            advanceWatermark(prefs, pendingSkippedWatermark)
                            val skipMsg = if (skippedNonScreenshotCount == 1) {
                                "新圖非截圖，略過 #$lastSkippedId"
                            } else {
                                "略過 $skippedNonScreenshotCount 張非截圖（最後 #$lastSkippedId）"
                            }
                            AnalysisLog.log(context, "ScreenshotWatch", skipMsg)
                        }
                        if (latestMatchedDateAddedSec > 0L) {
                            val delay = checkStartSec - latestMatchedDateAddedSec
                            if (delay in 0..3600) {
                                prefs.lastTriggerDelaySec = delay
                            }
                            AnalysisLog.log(context, "ScreenshotWatch", "截圖觸發延遲 ${delay} 秒")
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 每次檢查只記一行，避免預期中的權限拒絕洗版。
                AnalysisLog.log(
                    context, "ScreenshotWatch",
                    "截圖查詢失敗（可能未授權）：${e.message ?: e.javaClass.simpleName}"
                )
            }
            Unit
        }
    }
}
