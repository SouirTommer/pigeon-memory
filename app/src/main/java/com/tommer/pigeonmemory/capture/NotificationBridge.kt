package com.tommer.pigeonmemory.capture

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import androidx.core.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.data.Categories
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Muse 即時分析通道（通知橋接）：
 * App 擷取後發一則帶 RemoteInput 回覆嘅通知，內文係擷取文字。
 * Muse 經裝置通知同步讀到，分析完用 notifications.action reply 回覆 JSON，
 * App 收到回覆後更新該則記憶嘅標題／摘要／分類／標籤。
 * 回覆格式（Muse 側約定）：{"title":"...","summary":"...","category":"...","tags":["..."],"actionItems":["..."]}
 */
object NotificationBridge {
    const val CHANNEL_ID = "muse_bridge_v2"
    const val ACTION_REPLY = "com.tommer.pigeonmemory.MUSE_REPLY"
    const val KEY_REPLY = "muse_reply_text"
    const val EXTRA_ITEM_ID = "item_id"
    private const val NOTIF_BASE = 2000

    fun postForAnalysis(context: Context, itemId: Long, title: String, bodyText: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        // 橋接通知壓到最低：靜音、摺疊喺通知欄最底、無角標，分析完自動取消，唔污染通知欄
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Muse 分析", NotificationManager.IMPORTANCE_MIN).apply {
                setShowBadge(false)
            }
        )
        val remoteInput = RemoteInput.Builder(KEY_REPLY)
            .setLabel("Muse 分析結果")
            .build()
        val replyIntent = Intent(context, MuseReplyReceiver::class.java).apply {
            action = ACTION_REPLY
            putExtra(EXTRA_ITEM_ID, itemId)
        }
        val replyPending = PendingIntent.getBroadcast(
            context, itemId.toInt(), replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        val replyAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send, "回覆分析", replyPending
        ).addRemoteInput(remoteInput).build()

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("待 Muse 分析：$title")
            .setContentText(bodyText.take(120))
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText.take(4000)))
            .addAction(replyAction)
            .setAutoCancel(false)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        try {
            nm.notify(NOTIF_BASE + (itemId % 1000).toInt(), notification)
        } catch (e: SecurityException) { /* 未授權通知權限就跳過 */ }
    }
}

/** 接收 Muse 經通知回覆傳返嚟嘅分析 JSON，寫入資料庫。 */
class MuseReplyReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val itemId = intent.getLongExtra(NotificationBridge.EXTRA_ITEM_ID, -1L)
        val reply = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(NotificationBridge.KEY_REPLY)?.toString()
        if (itemId <= 0 || reply.isNullOrBlank()) return
        val app = context.applicationContext as PigeonApp
        scope.launch {
            val item = app.repository.getById(itemId) ?: return@launch
            try {
                val obj = JSONObject(reply)
                val tags = obj.optJSONArray("tags")?.let { arr ->
                    (0 until arr.length()).joinToString(",") { arr.getString(it) }
                } ?: item.tagsCsv
                val actions = obj.optJSONArray("actionItems")?.let { arr ->
                    (0 until arr.length()).joinToString("\n") { arr.getString(it) }
                } ?: item.actionItemsCsv
                val category = obj.optString("category", item.category)
                app.repository.update(
                    item.copy(
                        title = obj.optString("title", item.title),
                        summary = obj.optString("summary", item.summary),
                        category = if (category in Categories.ALL) category else item.category,
                        tagsCsv = tags,
                        actionItemsCsv = actions,
                        status = "done",
                        analyzer = "muse"
                    )
                )
            } catch (e: Exception) {
                // 回覆唔係 JSON 就當純摘要寫入
                app.repository.update(item.copy(summary = reply.take(500), status = "done", analyzer = "muse"))
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.cancel(2000 + (itemId % 1000).toInt())
            // 流體雲顯示 Muse 分析完成嘅最終分類
            val updated = app.repository.getById(itemId)
            if (updated != null) {
                LiveUpdateManager.showDone(context, itemId, updated.category)
            } else {
                LiveUpdateManager.finish(context, itemId)
            }
        }
    }
}
