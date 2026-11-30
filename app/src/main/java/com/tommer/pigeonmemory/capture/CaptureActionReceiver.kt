package com.tommer.pigeonmemory.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tommer.pigeonmemory.PigeonApp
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
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        // 確保前景服務行緊，分析期間唔好俾系統殺 process（失敗就照行，盡力而為）
                        try { SnapKeyService.start(context) } catch (_: Exception) {}
                        CaptureCoordinator.analyzePending(context, itemId)
                    } finally {
                        // 分析完即刻收服務，前景通知唔會長駐
                        try { SnapKeyService.stop(context) } catch (_: Exception) {}
                        pending.finish()
                    }
                }
            }
            ACTION_DISCARD -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as PigeonApp
                        val item = app.repository.getById(itemId)
                        if (item != null && item.status == "pending") {
                            item.screenshotPath?.let { File(it).delete() }
                            app.repository.delete(item)
                        }
                        LiveUpdateManager.finish(context, itemId)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_ANALYZE = "com.tommer.pigeonmemory.ANALYZE_PENDING_BG"
        const val ACTION_DISCARD = "com.tommer.pigeonmemory.DISCARD_PENDING"
        const val EXTRA_ITEM_ID = "item_id"
    }
}
