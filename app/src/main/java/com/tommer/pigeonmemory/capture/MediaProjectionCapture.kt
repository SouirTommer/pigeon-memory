package com.tommer.pigeonmemory.capture

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.util.DisplayMetrics
import android.view.WindowManager

/**
 * 螢幕擷取引擎（MediaProjection）：取代無障礙截圖，銀行 App 唔會將佢視為風險。
 * 用戶喺 App 內授權一次，之後由 CaptureService（前台服務）持有 session，
 * 快捷磚／App 內按鈕隨時可以拎最新一幀畫面。重開機或服務被殺後要重新授權。
 */
object MediaProjectionCapture {

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var handler: Handler? = null

    @Volatile private var latest: Bitmap? = null

    fun isReady(): Boolean = projection != null

    fun init(context: Context, resultCode: Int, data: Intent) {
        release()
        val mpm = context.getSystemService(MediaProjectionManager::class.java) ?: return
        val proj = mpm.getMediaProjection(resultCode, data) ?: return
        projection = proj

        val wm = context.getSystemService(WindowManager::class.java)
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm?.defaultDisplay?.getRealMetrics(metrics)
        val width = if (metrics.widthPixels > 0) metrics.widthPixels else 1080
        val height = if (metrics.heightPixels > 0) metrics.heightPixels else 2400
        val density = if (metrics.densityDpi > 0) metrics.densityDpi else 420

        thread = HandlerThread("pigeon-projection").apply { start() }
        handler = Handler(thread!!.looper)

        val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        reader.setOnImageAvailableListener({ r ->
            val image = try { r.acquireLatestImage() } catch (e: Exception) { null }
            if (image != null) {
                try {
                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val bmp = Bitmap.createBitmap(
                        width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888
                    )
                    bmp.copyPixelsFromBuffer(buffer)
                    latest = Bitmap.createBitmap(bmp, 0, 0, width, height)
                    if (bmp !== latest) bmp.recycle()
                } catch (e: Exception) {
                    // 忽略壞幀，等下一幀
                } finally {
                    image.close()
                }
            }
        }, handler)

        proj.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                release()
            }
        }, handler)

        virtualDisplay = proj.createVirtualDisplay(
            "pigeon-capture", width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface, null, handler
        )
    }

    /** 拎最新一幀（副本）；未授權或未有幀時回 null。 */
    fun capture(onResult: (Bitmap?) -> Unit) {
        val bmp = latest
        onResult(if (bmp != null && !bmp.isRecycled) bmp.copy(Bitmap.Config.ARGB_8888, false) else null)
    }

    fun release() {
        try { virtualDisplay?.release() } catch (e: Exception) { }
        try { imageReader?.close() } catch (e: Exception) { }
        try { projection?.stop() } catch (e: Exception) { }
        try { thread?.quitSafely() } catch (e: Exception) { }
        virtualDisplay = null
        imageReader = null
        projection = null
        thread = null
        handler = null
        latest = null
    }
}
