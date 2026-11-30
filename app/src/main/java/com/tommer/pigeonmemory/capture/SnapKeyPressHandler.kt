package com.tommer.pigeonmemory.capture

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.tommer.pigeonmemory.MainActivity

/**
 * 即時擷取（MediaProjection）：快捷磚／App 內按鈕／CAPTURE intent 共用。
 * Snap Key 本身改行原生截圖＋ScreenshotWatcher，唔經呢度。
 */
object SnapKeyPressHandler {

    fun captureNow(context: Context) {
        if (MediaProjectionCapture.isReady()) {
            MediaProjectionCapture.capture { bitmap ->
                // 拎到畫面即刻結束共享，唔好長期 share screen
                MediaProjectionCapture.release()
                if (bitmap != null) {
                    val pkg = ForegroundAppResolver.foregroundPackageAt(
                        context.applicationContext,
                        System.currentTimeMillis()
                    )
                    CaptureCoordinator.captureNow(context.applicationContext, bitmap, "", pkg)
                } else {
                    toast(context, "擷取失敗：未有畫面幀，請再試一次")
                }
            }
        } else {
            toast(context, "請先喺鴿子記憶倉授權螢幕擷取")
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                action = "com.tommer.pigeonmemory.CAPTURE"
            }
            context.startActivity(intent)
        }
    }

    private fun toast(context: Context, text: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    }
}
