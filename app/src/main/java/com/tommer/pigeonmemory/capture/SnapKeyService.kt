package com.tommer.pigeonmemory.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.tommer.pigeonmemory.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Snap Key 監聽：同 SnapKey Mapper 一樣，讀系統 log 入面 ColorOS 寫嘅
 * KEYCODE_ACTION_BUTTON_CLICK 行。需要 READ_LOGS 權限（一次性 adb 授予，免 root）。
 * 單按 = 擷取畫面入倉；連續兩按（600ms 內）= 開啟記憶倉主畫面。
 */
class SnapKeyService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastPressAt = 0L
    private var pendingSingle: kotlinx.coroutines.Job? = null

    companion object {
        private const val CHANNEL_ID = "snapkey_watch"
        private const val NOTIF_ID = 1001
        const val KEY_PATTERN = "KEYCODE_ACTION_BUTTON_CLICK"

        fun start(context: Context) {
            val intent = Intent(context, SnapKeyService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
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
        startForeground(NOTIF_ID, buildNotification())
        scope.launch { watchLogcat() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Snap Key 監聽", NotificationManager.IMPORTANCE_LOW)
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
            .setContentText("單按擷取入倉，雙按開啟記憶倉")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    private suspend fun watchLogcat() {
        while (true) {
            try {
                // -T 1：只讀新行，避免重播舊記錄
                val process = ProcessBuilder("logcat", "-T", "1", "-v", "brief")
                    .redirectErrorStream(true)
                    .start()
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        if (line?.contains(KEY_PATTERN) == true) onKeyPress()
                    }
                }
            } catch (e: Exception) {
                delay(2000)
            }
        }
    }

    private fun onKeyPress() {
        val now = System.currentTimeMillis()
        val isDouble = now - lastPressAt < 600
        lastPressAt = now
        if (isDouble) {
            pendingSingle?.cancel()
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } else {
            pendingSingle?.cancel()
            pendingSingle = scope.launch {
                delay(650)
                val service = CaptureAccessibilityService.instance
                if (service != null) {
                    service.captureScreen { bitmap, text, pkg ->
                        CaptureCoordinator.captureNow(applicationContext, bitmap, text, pkg)
                    }
                }
            }
        }
    }
}
