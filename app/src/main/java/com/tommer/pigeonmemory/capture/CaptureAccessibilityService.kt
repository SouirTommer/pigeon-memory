package com.tommer.pigeonmemory.capture

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.tommer.pigeonmemory.util.Prefs
import java.util.concurrent.Executors

/**
 * 擷取服務：用 AccessibilityService.takeScreenshot()（API 30+）靜默截圖，
 * 唔使 MediaProjection 彈窗；同時讀取畫面文字樹。
 * 需要用戶喺「設定 > 無障礙」手動開啟。
 */
class CaptureAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile var instance: CaptureAccessibilityService? = null
        @Volatile var foregroundPackage: String = ""

        /** Snap Key 嘅 scan code（BTN_TRIGGER_HAPPY32，getevent 實測）。 */
        const val SNAP_SCAN_CODE = 735
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        // 要求系統將實體按鍵事件先經呢度過濾，用嚟偵測 Snap Key
        val info = serviceInfo
        if (info != null) {
            info.flags = info.flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            serviceInfo = info
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (Prefs(this).debugKeys) {
            Toast.makeText(
                this,
                "keyCode=${event.keyCode} scanCode=${event.scanCode} action=${event.action}",
                Toast.LENGTH_SHORT
            ).show()
        }
        if (event.scanCode == SNAP_SCAN_CODE &&
            event.action == KeyEvent.ACTION_DOWN &&
            event.repeatCount == 0
        ) {
            SnapKeyPressHandler.onPress(this)
            return true
        }
        return false
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg.isNotEmpty() && pkg != packageName) foregroundPackage = pkg
    }

    override fun onInterrupt() { /* no-op */ }

    fun collectWindowText(): String {
        val root = rootInActiveWindow ?: return ""
        val sb = StringBuilder()
        collect(root, sb, depth = 0)
        return sb.toString().trim().take(12000)
    }

    private fun collect(node: AccessibilityNodeInfo?, sb: StringBuilder, depth: Int) {
        if (node == null || depth > 40 || sb.length > 12000) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        if (text.isNotEmpty()) sb.append(text).append('\n')
        else if (desc.isNotEmpty() && desc.length > 3) sb.append(desc).append('\n')
        for (i in 0 until node.childCount) collect(node.getChild(i), sb, depth + 1)
    }

    fun captureScreen(onResult: (Bitmap?, String, String) -> Unit) {
        val text = collectWindowText()
        val pkg = foregroundPackage
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            onResult(null, text, pkg)
            return
        }
        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            Executors.newSingleThreadExecutor(),
            object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    val bitmap = try {
                        Bitmap.wrapHardwareBuffer(screenshot.hardwareBuffer, screenshot.colorSpace)
                            ?.copy(Bitmap.Config.ARGB_8888, false)
                    } catch (e: Exception) {
                        null
                    }
                    onResult(bitmap, text, pkg)
                }

                override fun onFailure(errorCode: Int) {
                    onResult(null, text, pkg)
                }
            }
        )
    }
}
