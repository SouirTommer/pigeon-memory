package com.tommer.pigeonmemory.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.tommer.pigeonmemory.MainActivity

/**
 * Android 16 Live Updates（即時活動）支援：
 * ColorOS 16 流體雲完整接入原生 Live Updates API，跟 Google 規範發 promoted ongoing
 * 通知就會喺流體雲（Dynamic Island）顯示「AI 分析中」進度。
 * ProgressStyle / setRequestPromotedOngoing 係 API 36 先有，專案 compileSdk 35，
 * 所以用反射呼叫，API 36 以下自動退返普通通知，唔影響編譯。
 *
 * 流程（跟原記憶倉一致）：截圖 -> 流體雲即時顯示 AI 分析進度 -> 分析完顯示已存入分類。
 */
object LiveUpdateManager {
    private const val CHANNEL_ID = "live_analysis"
    private const val NOTIF_BASE = 3000

    private fun notifId(itemId: Long) = NOTIF_BASE + (itemId % 1000).toInt()

    /**
     * 擷取完成、等用戶決定：流體雲／通知顯示「分析」同「捨棄」掣。
     * 撳「分析」（或撳通知本身）開 App 做分析；撳「捨棄」或劃走通知就刪走呢則擷取。
     */
    fun showPending(context: Context, itemId: Long, sourceLabel: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "分析進度", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val analyzeIntent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_ANALYZE_PENDING
            putExtra(MainActivity.EXTRA_ITEM_ID, itemId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val analyzePi = PendingIntent.getActivity(
            context, itemId.toInt(), analyzeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val discardIntent = Intent(context, CaptureActionReceiver::class.java).apply {
            action = CaptureActionReceiver.ACTION_DISCARD
            putExtra(CaptureActionReceiver.EXTRA_ITEM_ID, itemId)
        }
        val discardPi = PendingIntent.getBroadcast(
            context, itemId.toInt() + 1_000_000, discardIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("已擷取畫面")
            .setContentText(
                if (sourceLabel.isNotBlank()) "$sourceLabel · 撳「分析」加入記憶倉"
                else "撳「分析」加入記憶倉"
            )
            .setContentIntent(analyzePi)
            .setDeleteIntent(discardPi)
            .setAutoCancel(true)
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(
                        context, android.R.drawable.ic_menu_search
                    ),
                    "分析", analyzePi
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(
                        context, android.R.drawable.ic_menu_close_clear_cancel
                    ),
                    "捨棄", discardPi
                ).build()
            )
        tryPromote(builder, "待分析")
        try {
            nm.notify(notifId(itemId), builder.build())
        } catch (e: SecurityException) { /* 未授權通知權限就跳過 */ }
    }

    private fun tryPromote(builder: Notification.Builder, shortText: String) {
        if (Build.VERSION.SDK_INT < 36) return
        try {
            builder.javaClass.getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                .invoke(builder, true)
            builder.javaClass.getMethod("setShortCriticalText", String::class.java)
                .invoke(builder, shortText)
        } catch (e: Exception) {
            // 反射失敗就當普通通知出，唔好 crash
        }
    }

    /** 分析進行中：流體雲顯示階段文字同進度。progress 0–100。 */
    fun showProgress(context: Context, itemId: Long, stageText: String, progress: Int, shortText: String) {
        post(context, itemId, title = stageText, text = "鴿子記憶倉", progress = progress,
            shortText = shortText, ongoing = true)
    }

    /** 等 Muse 分析期間顯示。 */
    fun showAnalyzing(context: Context, itemId: Long, title: String) {
        showProgress(context, itemId, "Muse 正在分析圖片", 85, "分析中")
    }

    /** 分析完成：流體雲顯示已存入分類，4 秒後自動收起。 */
    fun showDone(context: Context, itemId: Long, category: String) {
        post(context, itemId, title = "已存入鴿子記憶倉", text = "分類：$category", progress = 100,
            shortText = "已存入", ongoing = false)
        Handler(Looper.getMainLooper()).postDelayed({
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.cancel(notifId(itemId))
        }, 4000)
    }

    /** Muse 分析寫返完成後收起。 */
    fun finish(context: Context, itemId: Long) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(notifId(itemId))
    }

    private fun post(
        context: Context, itemId: Long, title: String, text: String,
        progress: Int, shortText: String, ongoing: Boolean
    ) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "分析進度", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val openIntent = PendingIntent.getActivity(
            context, itemId.toInt(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)
        applyLiveUpdateStyle(builder, progress, shortText)
        try {
            nm.notify(notifId(itemId), builder.build())
        } catch (e: SecurityException) { /* 未授權通知權限就跳過 */ }
    }

    private fun applyLiveUpdateStyle(builder: Notification.Builder, progress: Int, shortText: String) {
        if (Build.VERSION.SDK_INT < 36) return
        try {
            val styleClass = Class.forName("android.app.Notification\$ProgressStyle")
            val style = styleClass.getDeclaredConstructor().newInstance()

            val segmentClass = Class.forName("android.app.Notification\$ProgressStyle\$Segment")
            val segCtor = segmentClass.getDeclaredConstructor(Int::class.javaPrimitiveType)
            val setColor = segmentClass.getMethod("setColor", Int::class.javaPrimitiveType)
            val segments = (1..4).map {
                val seg = segCtor.newInstance(25)
                setColor.invoke(seg, Color.parseColor("#3F7CAC"))
                seg
            }
            styleClass.getMethod("setProgressSegments", List::class.java).invoke(style, segments)

            val pointClass = Class.forName("android.app.Notification\$ProgressStyle\$Point")
            val pointCtor = pointClass.getDeclaredConstructor(Int::class.javaPrimitiveType)
            val pointSetColor = pointClass.getMethod("setColor", Int::class.javaPrimitiveType)
            val points = listOf(25, 50, 75).map {
                val p = pointCtor.newInstance(it)
                pointSetColor.invoke(p, Color.parseColor("#3F7CAC"))
                p
            }
            styleClass.getMethod("setProgressPoints", List::class.java).invoke(style, points)
            styleClass.getMethod("setProgress", Int::class.javaPrimitiveType).invoke(style, progress)
            styleClass.getMethod("setStyledByProgress", Boolean::class.javaPrimitiveType)
                .invoke(style, true)

            val styleIface = Class.forName("android.app.Notification\$Style")
            builder.javaClass.getMethod("setStyle", styleIface).invoke(builder, style)
            builder.javaClass.getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                .invoke(builder, true)
            builder.javaClass.getMethod("setShortCriticalText", String::class.java)
                .invoke(builder, shortText)
        } catch (e: Exception) {
            // 反射失敗就當普通 ongoing 通知出，唔好 crash
        }
    }
}
