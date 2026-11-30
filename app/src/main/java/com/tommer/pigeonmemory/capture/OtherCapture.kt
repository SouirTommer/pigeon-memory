package com.tommer.pigeonmemory.capture

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.service.quicksettings.TileService
import com.tommer.pigeonmemory.util.Prefs

/** 快捷設定磚：撳一下即擷取，代替三指上滑。 */
class CaptureTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val service = CaptureAccessibilityService.instance
        if (service != null) {
            service.captureScreen { bitmap, text, pkg ->
                CaptureCoordinator.captureNow(applicationContext, bitmap, text, pkg)
            }
        }
    }
}

/** 分享目標：喺其他 App 分享文字／圖片入倉。 */
class ShareReceiverActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        val stream: Uri? = if (android.os.Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        val combined = listOfNotNull(subject, text, stream?.toString())
            .joinToString("\n").trim()
        if (combined.isNotEmpty()) {
            CaptureCoordinator.saveText(this, combined, "分享")
        }
        finish()
    }
}

/** 開機自動恢復 Snap Key 監聽（如果用戶開咗）。 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && Prefs(context).snapKeyWatch) {
            SnapKeyService.start(context)
        }
    }
}
