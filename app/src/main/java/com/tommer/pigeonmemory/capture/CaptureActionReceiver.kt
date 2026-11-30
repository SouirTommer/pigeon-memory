package com.tommer.pigeonmemory.capture

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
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
                        try { CaptureService.start(context) } catch (_: Exception) {}
                        CaptureCoordinator.analyzePending(context, itemId)
                    } finally {
                        // 分析完即刻收服務，前景通知唔會長駐
                        try { CaptureService.stop(context) } catch (_: Exception) {}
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
            ACTION_COPY_CODE -> {
                val code = intent.getStringExtra(EXTRA_CODE)
                if (!code.isNullOrBlank()) copyCode(context, code)
            }
            ACTION_DISMISS_CODE -> {
                LiveUpdateManager.dismissPickupCode(context)
            }
        }
    }

    /** 抄個碼落剪貼板，即刻喺主線程出 Toast 確認（唔使 goAsync）。 */
    private fun copyCode(context: Context, code: String) {
        try {
            val cm = context.getSystemService(ClipboardManager::class.java)
            cm?.setPrimaryClip(ClipData.newPlainText("code", code))
        } catch (_: Exception) { /* ignore */ }
        Handler(Looper.getMainLooper()).post {
            try {
                Toast.makeText(context.applicationContext, "已複製 $code", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) { /* ignore */ }
        }
    }

    companion object {
        const val ACTION_ANALYZE = "com.tommer.pigeonmemory.ANALYZE_PENDING_BG"
        const val ACTION_DISCARD = "com.tommer.pigeonmemory.DISCARD_PENDING"
        const val ACTION_COPY_CODE = "com.tommer.pigeonmemory.COPY_CODE"
        const val ACTION_DISMISS_CODE = "com.tommer.pigeonmemory.DISMISS_CODE"
        const val EXTRA_ITEM_ID = "item_id"
        const val EXTRA_CODE = "code"
    }
}
