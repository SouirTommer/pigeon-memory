package com.tommer.pigeonmemory.capture

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle

import com.tommer.pigeonmemory.util.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream


/** 分享目標：喺其他 App 分享文字／圖片入倉。 */
class ShareReceiverActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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
            // 先複製到 App 私有 cache，finish() 後臨時 URI 授權失效都唔影響背景解碼。
            scope.launch {
                try {
                    val localFile = copySharedImage(stream)
                    CaptureCoordinator.captureManualImage(
                        applicationContext, Uri.fromFile(localFile)
                    )
                } catch (_: Exception) {
                    // 複製失敗就結束分享，唔好將已失效嘅 URI 交俾背景流程。
                } finally {
                    withContext(Dispatchers.Main) { finish() }
                }
            }
        } else {
            val combined = listOfNotNull(subject, text, stream?.toString())
                .joinToString("\n").trim()
            if (combined.isNotEmpty()) {
                CaptureCoordinator.saveText(this, combined, "分享")
            }
            finish()
        }
    }

    private fun copySharedImage(uri: Uri): File {
        val target = File.createTempFile("shared_image_", ".img", cacheDir)
        try {
            val input = contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Cannot open shared image")
            input.use { source ->
                FileOutputStream(target).use { output -> source.copyTo(output) }
            }
            return target
        } catch (t: Throwable) {
            target.delete()
            throw t
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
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
