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
import android.util.Log
import com.tommer.pigeonmemory.MainActivity
import com.tommer.pigeonmemory.util.buildCalendarInsertIntent

/**
 * Android 16 Live Updates（即時活動）支援：
 * 跟 Google 規範發 promoted ongoing 通知，就會喺系統嘅 Live Update 介面顯示「AI 分析中」進度。
 * ProgressStyle / setRequestPromotedOngoing 係 API 36 先有，專案 compileSdk 35，
 * 所以用反射呼叫，API 36 以下自動退返普通通知，唔影響編譯。
 *
 * 流程：截圖 -> Live Update 即時顯示 AI 分析進度 -> 分析完顯示已存入分類。
 */
object LiveUpdateManager {
    private const val CHANNEL_ID = "live_analysis"

    /** 全 app 只有一則 Live Update：新擷取會覆蓋舊 pending，唔會堆疊。 */
    private const val NOTIF_ID = 3000

    /** 分析完成「已存入」獨立通知（唔係 Live Update，冇進度條）。 */
    private const val NOTIF_ID_DONE = 3001

    /** 取餐碼／取件碼專用：常駐到用戶撳「完成」為止，同分析流程分開唔會互相覆蓋。 */
    private const val NOTIF_ID_CODE = 3100

    /**
     * 擷取完成、等用戶決定：Live Update／通知顯示「分析」同「取消」掣。
     * 撳「分析」（或撳通知本身）喺背景做分析入庫，唔開 App；
     * 撳「取消」、劃走通知，或者 10 秒內冇撳任何掣就會自動取消，刪走呢則擷取
     * （只刪 App 內部待分析副本，相簿原圖唔受影響）。
     */
    fun showPending(context: Context, itemId: Long, sourceLabel: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "分析進度", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val analyzeIntent = Intent(context, CaptureActionReceiver::class.java).apply {
            action = CaptureActionReceiver.ACTION_ANALYZE
            putExtra(CaptureActionReceiver.EXTRA_ITEM_ID, itemId)
        }
        val analyzePi = PendingIntent.getBroadcast(
            context, itemId.toInt() + 2_000_000, analyzeIntent,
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
            .setOngoing(true)
            .setAutoCancel(false)
            .setTimeoutAfter(10_000)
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
                    "取消", discardPi
                ).build()
            )
        applyLiveUpdateStyle(builder, 0, "待分析")
        try {
            nm.notify(NOTIF_ID, builder.build())
        } catch (e: SecurityException) { /* 未授權通知權限就跳過 */ }
        // 10 秒內冇撳分析／取消就自動取消呢則擷取（receiver 只刪 status=pending，分析中／已完成唔受影響）
        Handler(Looper.getMainLooper()).postDelayed({
            try { discardPi.send() } catch (e: Exception) { /* ignore */ }
        }, 10_000)
    }

    /** 分析進行中：Live Update 顯示階段文字同進度。progress 0–100。 */
    fun showProgress(context: Context, itemId: Long, stageText: String, progress: Int, shortText: String) {
        post(context, itemId, title = stageText, text = "鴿子記憶倉", progress = progress,
            shortText = shortText, ongoing = true)
    }

    /** 分析完成：獨立 ongoing 通知（冇進度條）顯示已存入，撳「查看」入詳情頁；唔自動收起。 */
    fun showDone(context: Context, itemId: Long, category: String) {
        post(context, itemId, title = "已存入鴿子記憶倉", text = if (category == "待分類") "開 App 自動 AI 分析" else "分類：$category", progress = 100,
            shortText = "已存入", ongoing = true, openDetail = true,
            notifId = NOTIF_ID_DONE, styled = false)
        // 收起分析中（3000）通知，避免兩張卡同時存在
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIF_ID)
    }

    /** 分析完成且偵測到行事曆活動：附「加入行事曆」掣，唔自動收起，等用戶撳。 */
    fun showDoneWithEvent(
        context: Context, itemId: Long, category: String,
        eventTitle: String, eventMillis: Long, eventLocation: String?, description: String
    ) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "分析進度", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val openPi = PendingIntent.getActivity(
            context, itemId.toInt() + 6_000_000,
            Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_DETAIL
                putExtra(MainActivity.EXTRA_ITEM_ID, itemId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val calendarPi = PendingIntent.getActivity(
            context, itemId.toInt() + 7_000_000,
            buildCalendarInsertIntent(eventTitle, eventMillis, eventLocation, description),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("已存入鴿子記憶倉")
            .setContentText("分類：$category · 偵測到行事曆活動")
            .setContentIntent(openPi)
            .setOngoing(true)
            .setAutoCancel(false)
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(
                        context, android.R.drawable.ic_menu_search
                    ),
                    "查看", openPi
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(
                        context, android.R.drawable.ic_menu_my_calendar
                    ),
                    "加入行事曆", calendarPi
                ).build()
            )
        try {
            nm.notify(NOTIF_ID_DONE, builder.build())
        } catch (e: SecurityException) { /* 未授權通知權限就跳過 */ }
        // 收起分析中（3000）通知，避免兩張卡同時存在
        nm.cancel(NOTIF_ID)
    }

    /**
     * 抽到取餐碼／取件碼：常駐 promoted ongoing Live Update，膠囊直接顯示個碼。
     * 撳「複製」抄落剪貼板；撳「完成」或劃走通知就收起。
     */
    fun showPickupCode(
        context: Context, itemId: Long, code: String,
        kindLabel: String, sourceLabel: String
    ) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "分析進度", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val openPi = PendingIntent.getActivity(
            context, itemId.toInt() + 3_000_000,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val copyIntent = Intent(context, CaptureActionReceiver::class.java).apply {
            action = CaptureActionReceiver.ACTION_COPY_CODE
            putExtra(CaptureActionReceiver.EXTRA_ITEM_ID, itemId)
            putExtra(CaptureActionReceiver.EXTRA_CODE, code)
        }
        val copyPi = PendingIntent.getBroadcast(
            context, itemId.toInt() + 4_000_000, copyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val doneIntent = Intent(context, CaptureActionReceiver::class.java).apply {
            action = CaptureActionReceiver.ACTION_DISMISS_CODE
            putExtra(CaptureActionReceiver.EXTRA_ITEM_ID, itemId)
        }
        val donePi = PendingIntent.getBroadcast(
            context, itemId.toInt() + 5_000_000, doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("$kindLabel $code")
            .setContentText(
                if (sourceLabel.isNotBlank()) "$sourceLabel · 撳「完成」收起"
                else "撳「完成」收起"
            )
            .setContentIntent(openPi)
            .setDeleteIntent(donePi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(
                        context, android.R.drawable.ic_menu_edit
                    ),
                    "複製", copyPi
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(
                        context, android.R.drawable.ic_menu_close_clear_cancel
                    ),
                    "完成", donePi
                ).build()
            )
        applyLiveUpdateStyle(builder, 100, code)
        try {
            nm.notify(NOTIF_ID_CODE, builder.build())
        } catch (e: SecurityException) { /* 未授權通知權限就跳過 */ }
    }

    /** 收起取餐碼常駐通知（刪記錄、撳「完成」、劃走通知都會行）。 */
    fun dismissPickupCode(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIF_ID_CODE)
    }

    /** 前景服務 startForeground 用嘅通知 id：同分析通知同一個（3000），唔會兩則並存。 */
    const val ANALYZING_NOTIFICATION_ID = NOTIF_ID

    /** 前景服務用：砌「本機 AI 分析中」通知俾 startForeground 用（同 id 3000）。 */
    fun buildAnalyzingNotification(context: Context, itemId: Long): Notification {
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "分析進度", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val openIntent = PendingIntent.getActivity(
            context, itemId.toInt(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("本機 AI 分析中")
            .setContentText("鴿子記憶倉")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
        applyLiveUpdateStyle(builder, 75, "分析中")
        return builder.build()
    }

    /** 串流分析途中：用同一個 id（3000）更新 Live Update 進度，percent 0–100。 */
    fun updateAnalyzingProgress(context: Context, itemId: Long, percent: Int) {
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
            .setContentTitle("本機 AI 分析中")
            .setContentText("鴿子記憶倉")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
        applyLiveUpdateStyle(builder, percent, "分析中")
        try {
            nm.notify(NOTIF_ID, builder.build())
        } catch (e: SecurityException) { /* 未授權通知權限就跳過 */ }
    }

    /** 收起分析通知同「已存入」通知。 */
    fun finish(context: Context, itemId: Long) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIF_ID)
        nm.cancel(NOTIF_ID_DONE)
    }

    private fun post(
        context: Context, itemId: Long, title: String, text: String,
        progress: Int, shortText: String, ongoing: Boolean, openDetail: Boolean = false,
        notifId: Int = NOTIF_ID, styled: Boolean = true
    ) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "分析進度", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val openIntent = PendingIntent.getActivity(
            context, itemId.toInt(),
            Intent(context, MainActivity::class.java).apply {
                if (openDetail) {
                    action = MainActivity.ACTION_OPEN_DETAIL
                    putExtra(MainActivity.EXTRA_ITEM_ID, itemId)
                }
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setOnlyAlertOnce(true)
        if (openDetail) {
            builder.addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(
                        context, android.R.drawable.ic_menu_search
                    ),
                    "查看", openIntent
                ).build()
            )
        }
        if (styled) applyLiveUpdateStyle(builder, progress, shortText)
        try {
            nm.notify(notifId, builder.build())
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
            val segments = listOf(segCtor.newInstance(100).also {
                setColor.invoke(it, Color.parseColor("#3F7CAC"))
            })
            styleClass.getMethod("setProgressSegments", List::class.java).invoke(style, segments)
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
            Log.w("LiveUpdate", "applyLiveUpdateStyle failed", e)
        }
    }
}
