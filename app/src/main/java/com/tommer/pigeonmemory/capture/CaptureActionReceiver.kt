package com.tommer.pigeonmemory.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.util.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/** 處理「待分析」通知嘅掣：分析喺背景做（唔開 App）；捨棄就刪走 pending 條目連截圖檔。 */
class CaptureActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1)
        if (itemId <= 0) return
        when (intent.action) {
            ACTION_ANALYZE -> {
                // 只收起此待分析項目的提示通知，不影響其他分析中的通知。
                LiveUpdateManager.dismissPending(context, itemId)
                // 在啟動服務或退回背景協程前先同步標記，避免新截圖在此期間誤刪已點按分析的項目。
                CaptureCoordinator.markAnalysisStarted(itemId)
                try {
                    // 交由前景服務（dataSync）執行：CPU 推理期間系統不易中止進程；
                    // 服務會自行 startForeground、分析完成後 unloadEngine 再停止。
                    try {
                        AnalysisService.start(context, itemId)
                    } catch (e: Exception) {
                        // 無法啟動前景服務（例如受系統背景限制）時，改於背景協程執行。
                        CaptureCoordinator.startAnalyzePending(context, itemId)
                    }
                } finally {
                    CaptureCoordinator.markAnalysisFinished(itemId)
                }
            }
            ACTION_DISCARD -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        deleteItemWithScreenshot(context, itemId, onlyIfPending = true)
                        LiveUpdateManager.dismissPending(context, itemId)
                    } catch (e: Exception) {
                        /* 刪除失敗亦不可導致崩潰，finally 會呼叫 finish */
                    } finally {
                        pending.finish()
                    }
                }
            }
            ACTION_DISMISS_PENDING -> {
                // 逾時／滑除：只收起此待分析項目的提示通知，不刪除 pending 記錄。
                LiveUpdateManager.dismissPending(context, itemId)
            }
            ACTION_DISMISS_CODE -> {
                if (Prefs(context).autoDeleteOnPickup) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            deleteItemWithScreenshot(context, itemId)
                        } catch (e: Exception) {
                            /* 刪唔到都唔好 crash，通知照樣收起 */
                        } finally {
                            LiveUpdateManager.dismissPickupCode(context, itemId)
                            pending.finish()
                        }
                    }
                } else {
                    LiveUpdateManager.dismissPickupCode(context, itemId)
                }
            }
            ACTION_DISMISS_CODE_ONLY -> {
                // 劃走通知／清除全部：只收起通知，絕對唔刪任何資料
                LiveUpdateManager.dismissPickupCode(context, itemId)
            }
            ACTION_DISMISS_DONE -> { LiveUpdateManager.dismissDone(context, itemId) }
        }
    }

    private suspend fun deleteItemWithScreenshot(
        context: Context,
        itemId: Long,
        onlyIfPending: Boolean = false
    ) {
        val app = context.applicationContext as PigeonApp
        val item = app.repository.getById(itemId) ?: return
        if (onlyIfPending && (
                item.status != "pending" ||
                    CaptureCoordinator.isAnalysisActive(itemId) ||
                    AnalysisService.isActive(itemId)
                )
        ) return
        val path = item.screenshotPath
        app.repository.delete(item)
        if (!path.isNullOrBlank() && app.repository.countByScreenshotPath(path) == 0) {
            runCatching { File(path).delete() }
        }
    }

    companion object {
        const val ACTION_ANALYZE = "com.tommer.pigeonmemory.ANALYZE_PENDING_BG"
        const val ACTION_DISCARD = "com.tommer.pigeonmemory.DISCARD_PENDING"
        const val ACTION_DISMISS_PENDING = "com.tommer.pigeonmemory.DISMISS_PENDING"
        const val ACTION_DISMISS_CODE = "com.tommer.pigeonmemory.DISMISS_CODE"
        const val ACTION_DISMISS_CODE_ONLY = "com.tommer.pigeonmemory.DISMISS_CODE_ONLY"
        const val ACTION_DISMISS_DONE = "com.tommer.pigeonmemory.DISMISS_DONE"
        const val EXTRA_ITEM_ID = "item_id"
    }
}
