package com.tommer.pigeonmemory.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.util.Log
import com.tommer.pigeonmemory.MainActivity
import com.tommer.pigeonmemory.util.Prefs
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

    /** 待分析提示專用 channel：高重要性，通知會以 heads-up 橫幅彈出，「分析／取消」掣即刻見到。 */
    private const val PENDING_CHANNEL_ID = "pending_alert"

    /** 取餐碼／取件碼專用：常駐到用戶撳「完成」為止，同分析流程分開唔會互相覆蓋。 */
    private const val NOTIF_ID_CODE = 3100

    /**
     * 擷取完成、等用戶決定：用高重要性 channel 以 heads-up 橫幅顯示「分析」同「取消」掣。
     * 撳「分析」（或撳通知本身）喺背景做分析入庫，唔開 App；
     * 只有撳「取消」先會刪走呢則擷取（只刪 App 內部待分析副本，相簿原圖唔受影響）；
     * 提示唔會自動收起：會一直顯示到用戶撳「分析」或「取消」為止（或者被新擷取覆蓋／24 小時後清理）。
     */
    fun showPending(context: Context, itemId: Long, sourceLabel: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(PENDING_CHANNEL_ID, "待分析提示", NotificationManager.IMPORTANCE_HIGH)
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
        // 逾時專用：只收起通知，唔刪 pending 記錄
        val dismissIntent = Intent(context, CaptureActionReceiver::class.java).apply {
            action = CaptureActionReceiver.ACTION_DISMISS_PENDING
            putExtra(CaptureActionReceiver.EXTRA_ITEM_ID, itemId)
        }
        val dismissPi = PendingIntent.getBroadcast(
            context, itemId.toInt() + 8_000_000, dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(context, PENDING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("已擷取畫面")
            .setContentText(
                if (sourceLabel.isNotBlank()) "$sourceLabel · 點按「分析」加入記憶倉"
                else "點按「分析」加入記憶倉"
            )
            .setContentIntent(analyzePi)
            .setDeleteIntent(dismissPi)
            .setOngoing(true)
            .setAutoCancel(false)
            .addAction(
                Notification.Action.Builder(
                    null as android.graphics.drawable.Icon?,
                    "取消", discardPi
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    null as android.graphics.drawable.Icon?,
                    "分析", analyzePi
                ).build()
            )
        applyLiveUpdateStyle(builder, 0, "待分析")
        try {
            nm.notify(NOTIF_ID, builder.build())
        } catch (e: Exception) { /* 未授權通知權限就跳過 */ }
    }

    /** 分析進行中：以 Live Update 顯示階段文字同不確定進度（冇百分比）。 */
    fun showProgress(context: Context, itemId: Long, stageText: String, progress: Int, shortText: String) {
        post(context, itemId, title = stageText, text = "鴿子記憶倉", progress = progress,
            shortText = shortText, ongoing = true, indeterminate = true)
    }

    /** 分析完成：獨立通知（冇進度條）顯示已存入，撳「查看」入詳情頁；唔會自動收起，會一直顯示到用戶撳「查看」或者劃走為止。 */
    fun showDone(context: Context, itemId: Long, category: String) {
        post(context, itemId, title = "已存入鴿子記憶倉", text = if (category == "待分類") "開啟 App 自動 AI 分析" else "分類：$category", progress = 100,
            shortText = "已存入", ongoing = true, openDetail = true,
            notifId = NOTIF_ID_DONE, styled = true)
        // 收起分析中（3000）通知，避免兩張卡同時存在
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIF_ID)
    }

    /** 分析完成且偵測到行事曆活動：附「加入行事曆」掣；唔會自動收起，會一直顯示到用戶撳掣或者劃走為止。 */
    fun showDoneWithEvent(
        context: Context, itemId: Long, category: String,
        eventTitle: String, eventMillis: Long, eventLocation: String?, description: String,
        eventEndMillis: Long? = null, eventAllDay: Boolean = false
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
            buildCalendarInsertIntent(
                eventTitle, eventMillis, eventLocation, description,
                endMillis = eventEndMillis, allDay = eventAllDay
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val dismissDoneIntent = Intent(context, CaptureActionReceiver::class.java).apply {
            action = CaptureActionReceiver.ACTION_DISMISS_DONE
            putExtra(CaptureActionReceiver.EXTRA_ITEM_ID, itemId)
        }
        val dismissDonePi = PendingIntent.getBroadcast(
            context, itemId.toInt() + 9_000_000, dismissDoneIntent,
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
                    null as android.graphics.drawable.Icon?,
                    "查看", openPi
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    null as android.graphics.drawable.Icon?,
                    "加入行事曆", calendarPi
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    null as android.graphics.drawable.Icon?,
                    "關閉", dismissDonePi
                ).build()
            )
        applyLiveUpdateStyle(builder, 100, "已存入")
        try {
            nm.notify(NOTIF_ID_DONE, builder.build())
        } catch (e: Exception) { /* 未授權通知權限就跳過 */ }
        // 收起分析中（3000）通知，避免兩張卡同時存在
        nm.cancel(NOTIF_ID)
    }

    /**
     * 抽到取餐碼／取件碼：常駐 promoted ongoing Live Update，膠囊直接顯示個碼。
     * 得一個「已取餐」掣；撳佢或者劃走通知就收起。
     */
    fun showPickupCode(
        context: Context, itemId: Long, code: String,
        kindLabel: String, sourceLabel: String
    ) {
        if (!Prefs(context).pickupNotificationEnabled) {
            dismissPickupCode(context)
            return
        }
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "分析進度", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val openPi = PendingIntent.getActivity(
            context, itemId.toInt() + 3_000_000,
            Intent(context, MainActivity::class.java),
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
                if (sourceLabel.isNotBlank()) "$sourceLabel · 按「已取餐」收起"
                else "按「已取餐」收起"
            )
            .setContentIntent(openPi)
            .setDeleteIntent(donePi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .addAction(
                Notification.Action.Builder(
                    null as android.graphics.drawable.Icon?,
                    "已取餐", donePi
                ).build()
            )
        applyLiveUpdateStyle(builder, 100, code)
        try {
            nm.notify(NOTIF_ID_CODE, builder.build())
        } catch (e: Exception) { /* 未授權通知權限就跳過 */ }
    }

    /** 收起取餐碼常駐通知（刪記錄、撳「已取餐」、劃走通知都會行）。 */
    fun dismissPickupCode(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIF_ID_CODE)
    }

    /** 前景服務 startForeground 用嘅通知 id：同分析通知同一個（3000），唔會兩則並存。 */
    const val ANALYZING_NOTIFICATION_ID = NOTIF_ID

    /** 前景服務用：砌「本機 AI 分析中」通知俾 startForeground 用（同 id 3000）。 */
    fun buildAnalyzingNotification(context: Context, itemId: Long): Notification {
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(PENDING_CHANNEL_ID, "待分析提示", NotificationManager.IMPORTANCE_HIGH)
        )
        val openIntent = PendingIntent.getActivity(
            context, itemId.toInt(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(context, PENDING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("本機 AI 分析中")
            .setContentText("鴿子記憶倉")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
        applyLiveUpdateIndeterminateStyle(builder, "分析中")
        return builder.build()
    }

    /** 收起分析通知同「已存入」通知。 */
    fun finish(context: Context, itemId: Long) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIF_ID)
        nm.cancel(NOTIF_ID_DONE)
    }

    /** 逾時收起「待分析」通知：只 cancel 通知，唔郁 pending 記錄。 */
    fun dismissPending(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIF_ID)
    }

    /** 收起「已存入」通知（3001）。 */
    fun dismissDone(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIF_ID_DONE)
    }

    private fun post(
        context: Context, itemId: Long, title: String, text: String,
        progress: Int, shortText: String, ongoing: Boolean, openDetail: Boolean = false,
        notifId: Int = NOTIF_ID, styled: Boolean = true, indeterminate: Boolean = false
    ) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channelId = if (notifId == NOTIF_ID) PENDING_CHANNEL_ID else CHANNEL_ID
        val channelName = if (notifId == NOTIF_ID) "待分析提示" else "分析進度"
        val importance = if (notifId == NOTIF_ID) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
        nm.createNotificationChannel(NotificationChannel(channelId, channelName, importance))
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
        val builder = Notification.Builder(context, channelId)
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
                    null as android.graphics.drawable.Icon?,
                    "查看", openIntent
                ).build()
            )
            val dismissDoneIntent = Intent(context, CaptureActionReceiver::class.java).apply {
                action = CaptureActionReceiver.ACTION_DISMISS_DONE
                putExtra(CaptureActionReceiver.EXTRA_ITEM_ID, itemId)
            }
            val dismissDonePi = PendingIntent.getBroadcast(
                context, itemId.toInt() + 9_000_000, dismissDoneIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                Notification.Action.Builder(
                    null as android.graphics.drawable.Icon?,
                    "關閉", dismissDonePi
                ).build()
            )
        }
        if (styled) {
            if (indeterminate) applyLiveUpdateIndeterminateStyle(builder, shortText)
            else applyLiveUpdateStyle(builder, progress, shortText)
        }
        try {
            nm.notify(notifId, builder.build())
        } catch (e: Exception) { /* 未授權通知權限就跳過 */ }
    }

    /**
     * 反射 handle（ProgressStyle / Segment / Builder 方法）同 parseColor 結果只做一次。
     * 第一次用到先初始化；初始化失敗會 cache 做 null，之後每次呼叫都喺 try/catch 內靜靜咁失敗。
     */
    private class LiveStyleHandles(
        val styleCtor: java.lang.reflect.Constructor<*>,
        val segCtor: java.lang.reflect.Constructor<*>,
        val setColor: java.lang.reflect.Method,
        val setProgressSegments: java.lang.reflect.Method,
        val setProgress: java.lang.reflect.Method,
        val setStyledByProgress: java.lang.reflect.Method,
        val setStyle: java.lang.reflect.Method,
        val setRequestPromotedOngoing: java.lang.reflect.Method,
        val setShortCriticalText: java.lang.reflect.Method,
        val segmentColor: Int
    )

    private val liveStyleHandles: LiveStyleHandles? by lazy {
        runCatching { createLiveStyleHandles() }.getOrNull()
    }

    private val setProgressIndeterminateMethod: java.lang.reflect.Method? by lazy {
        runCatching {
            Class.forName("android.app.Notification\$ProgressStyle")
                .getMethod("setProgressIndeterminate", Boolean::class.javaPrimitiveType)
        }.getOrNull()
    }

    private fun createLiveStyleHandles(): LiveStyleHandles {
        val styleClass = Class.forName("android.app.Notification\$ProgressStyle")
        val segmentClass = Class.forName("android.app.Notification\$ProgressStyle\$Segment")
        val styleIface = Class.forName("android.app.Notification\$Style")
        val builderClass = Notification.Builder::class.java
        return LiveStyleHandles(
            styleCtor = styleClass.getDeclaredConstructor(),
            segCtor = segmentClass.getDeclaredConstructor(Int::class.javaPrimitiveType),
            setColor = segmentClass.getMethod("setColor", Int::class.javaPrimitiveType),
            setProgressSegments = styleClass.getMethod("setProgressSegments", List::class.java),
            setProgress = styleClass.getMethod("setProgress", Int::class.javaPrimitiveType),
            setStyledByProgress = styleClass.getMethod(
                "setStyledByProgress", Boolean::class.javaPrimitiveType
            ),
            setStyle = builderClass.getMethod("setStyle", styleIface),
            setRequestPromotedOngoing = builderClass.getMethod(
                "setRequestPromotedOngoing", Boolean::class.javaPrimitiveType
            ),
            setShortCriticalText = builderClass.getMethod("setShortCriticalText", String::class.java),
            segmentColor = Color.parseColor("#3F7CAC")
        )
    }

    private fun applyLiveUpdateStyle(builder: Notification.Builder, progress: Int, shortText: String) {
        if (Build.VERSION.SDK_INT < 36) return
        try {
            val h = liveStyleHandles
                ?: throw IllegalStateException("Live Update reflection unavailable")
            val style = h.styleCtor.newInstance()

            val segments = listOf(h.segCtor.newInstance(100).also {
                h.setColor.invoke(it, h.segmentColor)
            })
            h.setProgressSegments.invoke(style, segments)
            h.setProgress.invoke(style, progress)
            h.setStyledByProgress.invoke(style, true)

            h.setStyle.invoke(builder, style)
            h.setRequestPromotedOngoing.invoke(builder, true)
            h.setShortCriticalText.invoke(builder, shortText)
        } catch (e: Exception) {
            Log.w("LiveUpdate", "applyLiveUpdateStyle failed", e)
        }
    }

    private fun applyLiveUpdateIndeterminateStyle(builder: Notification.Builder, shortText: String) {
        if (Build.VERSION.SDK_INT < 36) return
        try {
            val h = liveStyleHandles
                ?: throw IllegalStateException("Live Update reflection unavailable")
            val style = h.styleCtor.newInstance()

            val segments = listOf(h.segCtor.newInstance(100).also {
                h.setColor.invoke(it, h.segmentColor)
            })
            h.setProgressSegments.invoke(style, segments)
            val setIndeterminate = setProgressIndeterminateMethod
            if (setIndeterminate != null) {
                setIndeterminate.invoke(style, true)
            } else {
                h.setProgress.invoke(style, 0)
            }
            h.setStyledByProgress.invoke(style, true)

            h.setStyle.invoke(builder, style)
            h.setRequestPromotedOngoing.invoke(builder, true)
            h.setShortCriticalText.invoke(builder, shortText)
        } catch (e: Exception) {
            Log.w("LiveUpdate", "applyLiveUpdateIndeterminateStyle failed", e)
        }
    }
}
