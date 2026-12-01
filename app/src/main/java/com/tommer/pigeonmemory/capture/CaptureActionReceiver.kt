package com.tommer.pigeonmemory.capture

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.ContextCompat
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
