package com.tommer.pigeonmemory.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tommer.pigeonmemory.PigeonApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/** 處理「待分析」通知嘅捨棄動作：刪走 pending 條目連截圖檔。 */
class CaptureActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DISCARD) return
        val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1)
        if (itemId <= 0) return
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

    companion object {
        const val ACTION_DISCARD = "com.tommer.pigeonmemory.DISCARD_PENDING"
        const val EXTRA_ITEM_ID = "item_id"
    }
}
