package com.tommer.pigeonmemory.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.util.Log
import com.tommer.pigeonmemory.MainActivity
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.Prefs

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

    /** 分析進行中前景通知 ID（固定為 3000，與待分析提示及完成通知分開）。 */
    private const val NOTIF_ID = 3000

    /** 分析完成「已存入」獨立通知（非 Live Update，無進度條）。 */
    private const val NOTIF_ID_DONE = 3001

    /** 待分析提示專用通知 ID，與分析進度前景通知（3000）分開，避免互相覆蓋或誤刪。 */
    private const val NOTIF_ID_PENDING = 3002

    /** 待分析提示專用 channel：高重要性，通知會以 heads-up 橫幅彈出，「分析／取消」掣即刻見到。 */
    private const val PENDING_CHANNEL_ID = "pending_alert"

    /** 取餐碼／取件碼專用：常駐到用戶撳「完成」為止，同分析流程分開唔會互相覆蓋。 */
    private const val NOTIF_ID_CODE = 3100

    /** 通知 LargeIcon 最長邊上限（px），避免大圖超過 Android 1 MB Binder IPC 限制。 */
    private const val LARGE_ICON_MAX_PX = 256

    @Volatile private var analysisNotificationItemId: Long? = null
    @Volatile private var pendingNotificationItemId: Long? = null
    @Volatile private var doneNotificationItemId: Long? = null

    /** 目前取餐碼通知所屬記憶；刪除記憶時只移除此記憶擁有的通知。 */
    @Volatile
    var currentPickupItemId: Long? = null
        private set

    /**
     * 擷取完成、等用戶決定：用高重要性 channel 以 heads-up 橫幅顯示「分析」同「取消」掣。
     * 撳「分析」（或撳通知本身）喺背景做分析入庫，唔開 App；
     * 只有撳「取消」先會刪走呢則擷取（只刪 App 內部待分析副本，相簿原圖唔受影響）；
     * 提示唔會自動收起：會一直顯示到用戶撳「分析」或「取消」為止（或者被新擷取覆蓋／24 小時後清理）。
     */
    fun showPending(context: Context, itemId: Long, sourceLabel: String, imagePath: String? = null) {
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
            .setSmallIcon(R.drawable.ic_notification_dove)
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
        applyPromotedOnly(builder, "待分析")
        // 解碼失敗就照原樣出通知，唔好阻住「分析／取消」流程。
        if (!imagePath.isNullOrBlank()) {
            try {
                val thumbnail = decodeNotificationLargeIcon(imagePath)
                if (thumbnail != null) {
                    // BigPictureStyle 會取代 ProgressStyle，令通知失去 Live Update promotion；只用大圖示顯示縮圖。
                    builder.setLargeIcon(thumbnail)
                }
            } catch (e: Exception) {
                Log.w("LiveUpdate", "Pending thumbnail decode failed", e)
            }
        }
        pendingNotificationItemId = itemId
        try {
            val notification = builder.build()
            logPromotable(context, "pending", notification)
            nm.notify(NOTIF_ID_PENDING, notification)
        } catch (e: Exception) {
            logNotificationFailure(context, "顯示待分析通知", e)
        }
    }

    /** 以 maxDim = 256 解碼並縮放至最長邊 <= 256 px，回收中間 bitmap。 */
    private fun decodeNotificationLargeIcon(imagePath: String): Bitmap? {
        val decoded = com.tommer.pigeonmemory.util.decodeBitmapDownsampled(
            imagePath,
            LARGE_ICON_MAX_PX
        ) ?: return null
        val w = decoded.width
        val h = decoded.height
        val maxSide = maxOf(w, h)
        if (maxSide <= LARGE_ICON_MAX_PX) return decoded
        return try {
            val scale = LARGE_ICON_MAX_PX.toFloat() / maxSide
            val targetW = (w * scale).toInt().coerceAtLeast(1)
            val targetH = (h * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            if (scaled !== decoded) {
                decoded.recycle()
            }
            scaled
        } catch (_: OutOfMemoryError) {
            decoded.recycle()
            null
        } catch (e: Exception) {
            decoded.recycle()
            throw e
        }
    }

    /** 分析進行中：顯示階段文字；progress 參數只保留畀現有呼叫，實際係不確定進度。 */
    fun showProgress(context: Context, itemId: Long, stageText: String, progress: Int, shortText: String) {
        post(context, itemId, title = stageText, text = "", subText = "鴿子記憶倉", progress = progress,
            shortText = shortText, ongoing = true, indeterminate = true)
    }

    /** 分析完成：獨立通知（冇進度條）顯示已存入，撳「查看」入詳情頁；唔會自動收起，會一直顯示到用戶撳「查看」或者劃走為止。 */
    fun showDone(context: Context, itemId: Long, category: String, itemTitle: String) {
        val categoryLine = if (category == "待分類") "開啟 App 自動 AI 分析" else "分類：$category"
        post(context, itemId, title = "已存入鴿子記憶倉",
            text = itemTitle.ifBlank { categoryLine },
            subText = if (itemTitle.isBlank()) null else categoryLine, progress = 100,
            shortText = "已存入", ongoing = true, openDetail = true,
            notifId = NOTIF_ID_DONE, promotedOnly = true)
        // 只收起屬於本次完成項目的分析中通知；若待分析提示也屬於同一項目則一併收起，不影響其他項目。
        val nm = context.getSystemService(NotificationManager::class.java)
        val analysisOwner = analysisNotificationItemId
        if (analysisOwner == null || analysisOwner == itemId) {
            nm?.cancel(NOTIF_ID)
            analysisNotificationItemId = null
        }
        if (pendingNotificationItemId == itemId) {
            nm?.cancel(NOTIF_ID_PENDING)
            pendingNotificationItemId = null
        }
    }

    /**
     * 擷取到取餐碼／取件碼：常駐 promoted ongoing Live Update，膠囊直接顯示號碼。
     * 僅有一個「已取餐」按鈕；點按或滑除通知即可收起。
     * 回傳 true 表示已實際發出取餐／取件碼通知；回傳 false 表示未發出（例如設定關閉或通知失敗）。
     */
    fun showPickupCode(
        context: Context, itemId: Long, code: String,
        kindLabel: String, sourceLabel: String
    ): Boolean {
        if (!Prefs(context).pickupNotificationEnabled) {
            dismissPickupCode(context, itemId)
            return false
        }
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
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
        val dismissIntent = Intent(context, CaptureActionReceiver::class.java).apply {
            action = CaptureActionReceiver.ACTION_DISMISS_CODE_ONLY
            putExtra(CaptureActionReceiver.EXTRA_ITEM_ID, itemId)
        }
        val dismissPi = PendingIntent.getBroadcast(
            context, itemId.toInt() + 6_000_000, dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_dove)
            .setContentTitle("$kindLabel $code")
            .setContentText(
                if (sourceLabel.isNotBlank()) "$sourceLabel · 按「已取餐」收起"
                else "按「已取餐」收起"
            )
            .setContentIntent(openPi)
            .setDeleteIntent(dismissPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .addAction(
                Notification.Action.Builder(
                    null as android.graphics.drawable.Icon?,
                    "已取餐", donePi
                ).build()
            )
        applyPromotedOnly(builder, code)
        try {
            val notification = builder.build()
            logPromotable(context, "pickup", notification)
            nm.notify(NOTIF_ID_CODE, notification)
            currentPickupItemId = itemId
            Prefs(context).pickupNotificationItemId = itemId
        } catch (e: Exception) {
            logNotificationFailure(context, "顯示取件碼通知", e)
            return false
        }
        // 只收起屬於本次完成項目的分析中通知；若待分析提示也屬於同一項目則一併收起，不影響其他項目。
        val analysisOwner = analysisNotificationItemId
        if (analysisOwner == null || analysisOwner == itemId) {
            nm.cancel(NOTIF_ID)
            analysisNotificationItemId = null
        }
        if (pendingNotificationItemId == itemId) {
            nm.cancel(NOTIF_ID_PENDING)
            pendingNotificationItemId = null
        }
        return true
    }

    /** 收起取餐碼常駐通知，本身唔刪資料（刪記錄、撳「已取餐」之後、或者劃走通知只收起時都會行）。 */
    fun dismissPickupCode(context: Context) {
        currentPickupItemId = null
        Prefs(context).pickupNotificationItemId = -1L
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIF_ID_CODE)
    }

    /** 只收起屬於指定項目的取餐碼通知，避免舊流程誤刪新項目的碼卡。 */
    fun dismissPickupCode(context: Context, itemId: Long) {
        // Process 重啟後記憶體 cache 會清空，先還原持久化擁有者再判斷。
        val persistedOwner = Prefs(context).pickupNotificationItemId
        currentPickupItemId = persistedOwner.takeIf { it >= 0L }
        val owner = currentPickupItemId
        if (owner != null && owner != itemId) return
        dismissPickupCode(context)
    }

    /** 目前 id 3000 分析中通知所屬項目；null 表示無記錄擁有者。 */
    fun currentAnalysisItemId(): Long? = analysisNotificationItemId

    /** 清除與指定項目相符的 id 3000 擁有者記錄（供前景服務移除通知後同步狀態）。 */
    fun clearAnalysisNotificationOwner(itemId: Long) {
        val owner = analysisNotificationItemId
        if (owner == null || owner == itemId) {
            analysisNotificationItemId = null
        }
    }

    /** 前景服務 startForeground 使用的通知 ID：固定為 3000。 */
    const val ANALYZING_NOTIFICATION_ID = NOTIF_ID

    /** 前景服務用：建立「本機 AI 分析中」通知供 startForeground 使用（固定 id 3000）。 */
    fun buildAnalyzingNotification(context: Context, itemId: Long): Notification {
        if (itemId > 0L) {
            analysisNotificationItemId = itemId
            if (pendingNotificationItemId == itemId) {
                context.getSystemService(NotificationManager::class.java)?.cancel(NOTIF_ID_PENDING)
                pendingNotificationItemId = null
            }
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(PENDING_CHANNEL_ID, "待分析提示", NotificationManager.IMPORTANCE_HIGH)
        )
        val openIntent = PendingIntent.getActivity(
            context, itemId.toInt(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(context, PENDING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_dove)
            .setContentTitle("本機 AI 分析中")
            .setSubText("鴿子記憶倉")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
        applyLiveUpdateStyle(builder, 0, "分析中", indeterminate = true)
        return builder.build()
    }

    /** 只收起屬於此項目（或未記錄擁有者）的分析／完成通知；待分析提示僅在確屬同一項目時才收起。 */
    fun finish(context: Context, itemId: Long) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val analysisOwner = analysisNotificationItemId
        if (analysisOwner == null || analysisOwner == itemId) {
            nm.cancel(NOTIF_ID)
            analysisNotificationItemId = null
        }
        val doneOwner = doneNotificationItemId
        if (doneOwner == null || doneOwner == itemId) {
            nm.cancel(NOTIF_ID_DONE)
            doneNotificationItemId = null
        }
        if (pendingNotificationItemId == itemId) {
            nm.cancel(NOTIF_ID_PENDING)
            pendingNotificationItemId = null
        }
    }

    /** 收起「待分析」提示通知（3002）：只影響屬於指定項目的待分析通知，不影響分析進度與完成通知。 */
    fun dismissPending(context: Context, itemId: Long? = null) {
        val owner = pendingNotificationItemId
        if (itemId != null && owner != null && owner != itemId) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIF_ID_PENDING)
        pendingNotificationItemId = null
    }

    /** 收起「已存入」通知（3001）。 */
    fun dismissDone(context: Context, itemId: Long? = null) {
        val owner = doneNotificationItemId
        if (itemId != null && owner != null && owner != itemId) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIF_ID_DONE)
        doneNotificationItemId = null
    }

    private fun post(
        context: Context, itemId: Long, title: String, text: String,
        subText: String? = null,
        progress: Int, shortText: String, ongoing: Boolean, openDetail: Boolean = false,
        notifId: Int = NOTIF_ID, indeterminate: Boolean = false,
        promotedOnly: Boolean = false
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
            .setSmallIcon(R.drawable.ic_notification_dove)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setOnlyAlertOnce(true)
        if (subText != null) {
            builder.setSubText(subText)
        }
        if (openDetail) {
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
            builder.addAction(
                Notification.Action.Builder(
                    null as android.graphics.drawable.Icon?,
                    "查看", openIntent
                ).build()
            )
        }
        if (promotedOnly) applyPromotedOnly(builder, shortText)
        else applyLiveUpdateStyle(builder, progress, shortText, indeterminate = indeterminate)
        when (notifId) {
            NOTIF_ID -> {
                analysisNotificationItemId = itemId
                if (pendingNotificationItemId == itemId) {
                    nm.cancel(NOTIF_ID_PENDING)
                    pendingNotificationItemId = null
                }
            }
            NOTIF_ID_DONE -> doneNotificationItemId = itemId
        }
        try {
            val notification = builder.build()
            val label = when (notifId) {
                NOTIF_ID -> "analyzing"
                NOTIF_ID_DONE -> "done"
                else -> "notif_$notifId"
            }
            logPromotable(context, label, notification)
            nm.notify(notifId, notification)
        } catch (e: Exception) {
            logNotificationFailure(context, "顯示通知 $notifId", e)
        }
    }

    private fun logNotificationFailure(context: Context, action: String, error: Exception) {
        AnalysisLog.log(
            context, "LiveUpdate",
            "$action 失敗：${error.message ?: error.javaClass.simpleName}"
        )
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

    private fun applyLiveUpdateStyle(
        builder: Notification.Builder,
        progress: Int,
        shortText: String,
        indeterminate: Boolean = false
    ) {
        if (Build.VERSION.SDK_INT < 36) return
        try {
            val h = liveStyleHandles
                ?: throw IllegalStateException("Live Update reflection unavailable")
            val style = h.styleCtor.newInstance()

            val segments = listOf(h.segCtor.newInstance(100).also {
                h.setColor.invoke(it, h.segmentColor)
            })
            h.setProgressSegments.invoke(style, segments)
            if (indeterminate) {
                val setIndeterminate = setProgressIndeterminateMethod
                if (setIndeterminate != null) {
                    setIndeterminate.invoke(style, true)
                } else {
                    h.setProgress.invoke(style, 0)
                }
            } else {
                h.setProgress.invoke(style, progress)
            }
            h.setStyledByProgress.invoke(style, true)

            h.setStyle.invoke(builder, style)
            h.setRequestPromotedOngoing.invoke(builder, true)
            h.setShortCriticalText.invoke(builder, shortText)
        } catch (e: Exception) {
            Log.w("LiveUpdate", "applyLiveUpdateStyle failed", e)
        }
    }

    private fun applyPromotedOnly(builder: Notification.Builder, shortText: String) {
        if (Build.VERSION.SDK_INT < 36) return
        try {
            val h = liveStyleHandles
                ?: throw IllegalStateException("Live Update reflection unavailable")
            h.setRequestPromotedOngoing.invoke(builder, true)
            h.setShortCriticalText.invoke(builder, shortText)
        } catch (e: Exception) {
            Log.w("LiveUpdate", "applyPromotedOnly failed", e)
        }
    }

    /**
     * API 36 Live Update 資格驗證：記錄 hasPromotableCharacteristics()（通知本身是否合格）
     * 與 canPostPromotedNotifications()（用戶端是否允許 promotion）。只記錄，不影響通知送出。
     */
    private fun logPromotable(context: Context, label: String, notification: Notification) {
        if (Build.VERSION.SDK_INT < 36) return
        runCatching {
            val hasPromotable = Notification::class.java
                .getMethod("hasPromotableCharacteristics")
                .invoke(notification) as? Boolean
            val canPost = context.getSystemService(NotificationManager::class.java)?.let { nm ->
                NotificationManager::class.java
                    .getMethod("canPostPromotedNotifications")
                    .invoke(nm) as? Boolean
            }
            AnalysisLog.log(
                context, "LiveUpdate",
                "promotion 資格[$label]：hasPromotable=$hasPromotable，canPostPromoted=$canPost"
            )
        }
    }
}
