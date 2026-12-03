package com.tommer.pigeonmemory.capture

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.Toast

import com.tommer.pigeonmemory.util.Prefs
import kotlinx.coroutines.CancellationException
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
                runCatching { contentResolver.getType(stream) }.getOrNull()?.startsWith("image/") == true
            )
        if (isImage) {
            // 先複製到 App 私有 cache，finish() 後臨時 URI 授權失效都唔影響背景解碼。
            val appContext = applicationContext
            scope.launch {
                try {
                    val localFile = copySharedImage(stream)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    runCatching { BitmapFactory.decodeFile(localFile.absolutePath, bounds) }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                        localFile.delete()
                        withContext(Dispatchers.Main) {
                            Toast.makeText(appContext, "無法讀取圖片", Toast.LENGTH_SHORT).show()
                        }
                        return@launch
                    }
                    CaptureCoordinator.captureManualImage(
                        appContext, Uri.fromFile(localFile)
                    )
                    withContext(Dispatchers.Main) {
                        Toast.makeText(appContext, "已加入記憶倉，正在分析", Toast.LENGTH_SHORT).show()
                    }
                } catch (_: ImageTooLargeException) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(appContext, "圖片過大，無法加入", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // 複製失敗就結束分享，唔好將已失效嘅 URI 交俾背景流程。
                    withContext(Dispatchers.Main) {
                        Toast.makeText(appContext, "無法讀取圖片", Toast.LENGTH_SHORT).show()
                    }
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
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var total = 0L
                    var read: Int
                    while (source.read(buffer).also { read = it } != -1) {
                        total += read
                        if (total > MAX_SHARED_IMAGE_BYTES) {
                            throw ImageTooLargeException()
                        }
                        output.write(buffer, 0, read)
                    }
                }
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

    private class ImageTooLargeException : Exception()

    companion object {
        private const val MAX_SHARED_IMAGE_BYTES = 30L * 1024L * 1024L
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
