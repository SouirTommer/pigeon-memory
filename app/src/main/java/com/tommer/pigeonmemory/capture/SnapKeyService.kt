package com.tommer.pigeonmemory.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.tommer.pigeonmemory.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 監聽前台服務（銀行安全版）：
 * - 監聽原生 Snap Key 截圖（ScreenshotWatcher），自動入倉；
 * - 持有 MediaProjection session（用戶授權後），俾快捷磚／App 按鈕擷取。
 * 唔使用無障礙服務、唔讀 log。
 */
class SnapKeyService : Service() {

    private var watcher: ScreenshotWatcher? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val CHANNEL_ID = "snapkey_watch_min"
        private const val NOTIF_ID = 1001
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "projection_data"
        const val EXTRA_CAPTURE_AFTER = "capture_after"

        fun start(context: Context) {
            startInternal(context, null)
        }

        fun startWithProjection(context: Context, resultCode: Int, data: Intent, captureAfter: Boolean) {
            val intent = Intent(context, SnapKeyService::class.java).apply {
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_DATA, data)
                putExtra(EXTRA_CAPTURE_AFTER, captureAfter)
            }
            startInternal(context, intent)
        }

        private fun startInternal(context: Context, intent: Intent?) {
            val i = intent ?: Intent(context, SnapKeyService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(i)
            } else {
                context.startService(i)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SnapKeyService::class.java))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForegroundWithTypes(includeProjection = false)
        try {
            watcher = ScreenshotWatcher(applicationContext).apply { start() }
        } catch (e: Exception) {
            // 監聽啟動失敗唔好 crash，服務照行，等權限授予後重開監聽
        }
        // 自我修復：服務一起就清理卡住「分析中」嘅條目（用本地規則補完），
        // 用戶唔開 App 都唔會永遠卡住。失敗都唔影響服務。
        scope.launch {
            try {
                CaptureCoordinator.cleanupStale(applicationContext)
            } catch (e: Exception) {
                // best-effort：清唔到就算，下次開服務再試
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION") intent?.getParcelableExtra(EXTRA_DATA)
        }
        if (resultCode != 0 && data != null) {
            try {
                // 有授權 token 先升級做 mediaProjection 類型（Android 14+ 要求）
                startForegroundWithTypes(includeProjection = true)
                MediaProjectionCapture.init(applicationContext, resultCode, data)
                if (intent?.getBooleanExtra(EXTRA_CAPTURE_AFTER, false) == true) {
                    SnapKeyPressHandler.captureNow(applicationContext)
                }
            } catch (e: Exception) {
                // 擷取初始化失敗唔好 crash，監聽照行
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        watcher?.stop()
        watcher = null
        scope.cancel()
        MediaProjectionCapture.release()
        super.onDestroy()
    }

    private fun startForegroundWithTypes(includeProjection: Boolean) {
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            if (includeProjection) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            }
            startForeground(NOTIF_ID, notif, types)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        // 舊 channel 建立後重要性改唔到，所以用新 id，並刪走舊 channel
        nm?.deleteNotificationChannel("snapkey_watch")
        nm?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Snap Key 監聽", NotificationManager.IMPORTANCE_MIN)
        )
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("鴿子記憶倉監聽緊 Snap Key")
            .setContentText("Snap Key 截圖自動入倉，雙按開啟記憶倉")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setShowWhen(false)
            .build()
    }
}
