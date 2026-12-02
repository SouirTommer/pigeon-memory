package com.tommer.pigeonmemory.capture

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle

import com.tommer.pigeonmemory.util.Prefs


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
        val isImage = stream != null && (
            intent.type?.startsWith("image/") == true ||
                contentResolver.getType(stream)?.startsWith("image/") == true
            )
        if (isImage) {
            // 現有手動加圖路徑唔支援附帶文字；圖片＋文字時以圖片分析為準。
            CaptureCoordinator.captureManualImage(applicationContext, stream)
        } else {
            val combined = listOfNotNull(subject, text, stream?.toString())
                .joinToString("\n").trim()
            if (combined.isNotEmpty()) {
                CaptureCoordinator.saveText(this, combined, "分享")
            }
        }
        finish()
    }
}

/** 開機自動恢復截圖監聽（如果用戶開咗）。 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val restart = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (restart && Prefs(context).screenshotWatch) {
            ScreenshotJobService.schedule(context)
        }
    }
}
