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
                // 交俾前景服務（dataSync）做：CPU 推理期間系統唔會殺 process；
                // 服務會自己 startForeground、分析完 unloadEngine 再停。
                try {
                    AnalysisService.start(context, itemId)
                } catch (e: Exception) {
                    // 開唔到前景服務（例如被系統限制）就照舊喺背景做，盡力而為
                    CaptureCoordinator.startAnalyzePending(context, itemId)
                }
            }
            ACTION_DISCARD -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as PigeonApp
                        val item = app.repository.getById(itemId)
                        if (item != null && item.status == "pending") {
                            val path = item.screenshotPath
                            app.repository.delete(item)
                            if (!path.isNullOrBlank() && app.repository.countByScreenshotPath(path) == 0) {
                                runCatching { File(path).delete() }
                            }
                        }
                        LiveUpdateManager.finish(context, itemId)
                    } catch (e: Exception) {
                        /* 刪唔到都唔好 crash，finally 會 finish */
                    } finally {
                        pending.finish()
                    }
                }
            }
            ACTION_DISMISS_PENDING -> {
                // 逾時：只收起通知，唔刪 pending 記錄（記錄之後由 24 小時清理／下次擷取覆蓋處理）
                LiveUpdateManager.dismissPending(context)
            }
            ACTION_DISMISS_CODE -> {
                if (Prefs(context).autoDeleteOnPickup) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val app = context.applicationContext as PigeonApp
                            val item = app.repository.getById(itemId)
                            if (item != null) {
                                val path = item.screenshotPath
                                app.repository.delete(item)
                                if (!path.isNullOrBlank() && app.repository.countByScreenshotPath(path) == 0) {
                                    runCatching { File(path).delete() }
                                }
                            }
                        } catch (e: Exception) {
                            /* 刪唔到都唔好 crash，通知照樣收起 */
                        } finally {
                            LiveUpdateManager.dismissPickupCode(context)
                            pending.finish()
                        }
                    }
                } else {
                    LiveUpdateManager.dismissPickupCode(context)
                }
            }
            ACTION_DISMISS_DONE -> { LiveUpdateManager.dismissDone(context) }
        }
    }

    companion object {
        const val ACTION_ANALYZE = "com.tommer.pigeonmemory.ANALYZE_PENDING_BG"
        const val ACTION_DISCARD = "com.tommer.pigeonmemory.DISCARD_PENDING"
        const val ACTION_DISMISS_PENDING = "com.tommer.pigeonmemory.DISMISS_PENDING"
        const val ACTION_DISMISS_CODE = "com.tommer.pigeonmemory.DISMISS_CODE"
        const val ACTION_DISMISS_DONE = "com.tommer.pigeonmemory.DISMISS_DONE"
        const val EXTRA_ITEM_ID = "item_id"
    }
}
