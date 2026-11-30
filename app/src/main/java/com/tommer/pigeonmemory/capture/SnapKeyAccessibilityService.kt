package com.tommer.pigeonmemory.capture

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.tommer.pigeonmemory.MainActivity

/**
 * 極簡無障礙服務：只過濾實體鍵事件，偵測 Snap Key（scanCode 735）。
 * 唔會讀取視窗內容、唔會截圖。
 */
class SnapKeyAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastPressAt = 0L

    private val singlePressRunnable = Runnable {
        SnapKeyPressHandler.captureNow(applicationContext)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo.flags = serviceInfo.flags or
            AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        Log.i(TAG, "service connected")
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        Log.i(
            TAG,
            "keyCode=${event.keyCode} scanCode=${event.scanCode} action=${event.action}"
        )
        if (event.action != KeyEvent.ACTION_DOWN) return false
        if (event.repeatCount > 0) return false
        if (event.scanCode != SNAP_KEY_SCAN_CODE) return false
        onSnapPress()
        return false
    }

    private fun onSnapPress() {
        vibrate()
        Toast.makeText(this, "Snap Key 偵測到 (scan 735)", Toast.LENGTH_SHORT).show()

        val now = SystemClock.uptimeMillis()
        if (now - lastPressAt in 1 until DOUBLE_PRESS_WINDOW_MS) {
            // 雙按：取消單按擷取，開啟 App
            lastPressAt = 0L
            handler.removeCallbacks(singlePressRunnable)
            openApp()
        } else {
            // 單按：等 700ms，冇第二下先擷取
            lastPressAt = now
            handler.removeCallbacks(singlePressRunnable)
            handler.postDelayed(singlePressRunnable, SINGLE_PRESS_DELAY_MS)
        }
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    private fun vibrate() {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                ?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return
        vibrator.vibrate(
            VibrationEffect.createOneShot(40L, VibrationEffect.DEFAULT_AMPLITUDE)
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 唔讀取任何視窗內容
    }

    override fun onInterrupt() {
        // no-op
    }

    override fun onDestroy() {
        handler.removeCallbacks(singlePressRunnable)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "SnapKeyA11y"
        private const val SNAP_KEY_SCAN_CODE = 735
        private const val DOUBLE_PRESS_WINDOW_MS = 700L
        private const val SINGLE_PRESS_DELAY_MS = 700L

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val component = ComponentName(context, SnapKeyAccessibilityService::class.java)
            val full = component.flattenToString()
            val short = component.flattenToShortString()
            return enabled.split(':').any {
                it.equals(full, ignoreCase = true) || it.equals(short, ignoreCase = true)
            }
        }
    }
}
