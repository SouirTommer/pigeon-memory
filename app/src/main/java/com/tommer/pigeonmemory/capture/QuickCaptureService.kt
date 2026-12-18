package com.tommer.pigeonmemory.capture

import android.app.Activity
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.WindowManager
import android.widget.Toast
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.localizedContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.math.roundToInt

class QuickCaptureService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var captureJob: Job? = null
    private var mediaProjection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val stateLock = Any()
    private var latestStartId = 0
    private var foregroundStarted = false
    private var foregroundHandled = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val alreadyInProgress = synchronized(stateLock) {
            latestStartId = startId
            if (captureInProgress) {
                true
            } else {
                captureInProgress = true
                false
            }
        }
        if (alreadyInProgress) {
            AnalysisLog.log(this, TAG, "已有快速擷取進行中，忽略重複請求")
            return START_NOT_STICKY
        }

        try {
            startCaptureForeground()

            if (intent == null) throw IllegalArgumentException("缺少擷取授權資料")
            val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            val data = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(EXTRA_RESULT_DATA)
            }
            if (resultCode != Activity.RESULT_OK || data == null) {
                throw IllegalArgumentException("螢幕擷取授權無效")
            }

            val manager = getSystemService(MediaProjectionManager::class.java)
            val projection = manager.getMediaProjection(resultCode, data)
                ?: throw IllegalStateException("無法建立 MediaProjection")
            mediaProjection = projection

            val callback = object : MediaProjection.Callback() {
                override fun onStop() {
                    captureJob?.cancel()
                }
            }
            projectionCallback = callback
            projection.registerCallback(callback, mainHandler)

            val delayMs = Prefs(this).captureDelayMs
            captureJob = scope.launch {
                var handOffToAnalysis = false
                try {
                    delay(delayMs.toLong())
                    val captureTimestamp = System.currentTimeMillis()
                    val screenshot = captureOneFrame(projection)
                    val resolvedPackage = ForegroundAppResolver.foregroundPackageAt(
                        applicationContext,
                        captureTimestamp
                    )
                    val sourceLabel = if (resolvedPackage.isNotBlank()) {
                        try {
                            val pm = applicationContext.packageManager
                            pm.getApplicationLabel(pm.getApplicationInfo(resolvedPackage, 0))
                                .toString()
                                .ifBlank { resolvedPackage }
                        } catch (_: Exception) {
                            resolvedPackage
                        }
                    } else {
                        "快速擷取"
                    }
                    val app = applicationContext as PigeonApp
                    val itemId = try {
                        app.repository.insert(
                            MemoryItem(
                                sourcePackage = resolvedPackage,
                                sourceLabel = sourceLabel,
                                screenshotPath = screenshot.absolutePath,
                                rawText = "",
                                title = "待分析",
                                status = "pending",
                                analyzer = "none"
                            )
                        )
                    } catch (e: Exception) {
                        screenshot.delete()
                        throw e
                    }
                    CaptureCoordinator.markAnalysisStarted(itemId)
                    try {
                        try {
                            AnalysisService.start(applicationContext, itemId)
                            handOffToAnalysis = true
                        } catch (e: Exception) {
                            AnalysisLog.log(
                                this@QuickCaptureService, TAG,
                                "分析服務啟動失敗 #$itemId：${e.message ?: e.javaClass.simpleName}，改用背景協程分析"
                            )
                            CaptureCoordinator.startAnalyzePending(applicationContext, itemId)
                            handOffToAnalysis = true
                        }
                    } finally {
                        CaptureCoordinator.markAnalysisFinished(itemId)
                    }
                    AnalysisLog.log(this@QuickCaptureService, TAG, "快速擷取完成，開始分析 #$itemId")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    AnalysisLog.log(
                        this@QuickCaptureService, TAG,
                        "快速擷取失敗：${e.message ?: e.javaClass.simpleName}"
                    )
                    showCaptureFailedToast()
                } finally {
                    releaseProjection()
                    stopCaptureForeground(handOffToAnalysis)
                    val stopId = synchronized(stateLock) {
                        captureInProgress = false
                        latestStartId
                    }
                    stopSelf(stopId)
                }
            }
        } catch (_: CancellationException) {
            releaseProjection()
            stopCaptureForeground(handOffToAnalysis = false)
            val stopId = synchronized(stateLock) {
                captureInProgress = false
                latestStartId
            }
            stopSelf(stopId)
        } catch (e: Exception) {
            AnalysisLog.log(
                this, TAG,
                "快速擷取啟動失敗：${e.message ?: e.javaClass.simpleName}"
            )
            showCaptureFailedToast()
            releaseProjection()
            stopCaptureForeground(handOffToAnalysis = false)
            val stopId = synchronized(stateLock) {
                captureInProgress = false
                latestStartId
            }
            stopSelf(stopId)
        }
        return START_NOT_STICKY
    }

    private fun showCaptureFailedToast() {
        val appContext = applicationContext
        mainHandler.post {
            runCatching {
                Toast.makeText(
                    appContext,
                    localizedContext(appContext).getString(R.string.capture_quick_failed_retry),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onDestroy() {
        captureJob?.cancel()
        releaseProjection()
        stopCaptureForeground(handOffToAnalysis = false)
        synchronized(stateLock) {
            captureInProgress = false
        }
        super.onDestroy()
    }

    @Synchronized
    private fun startCaptureForeground() {
        val notification = LiveUpdateManager.buildCapturingNotification(this)
        startForeground(
            LiveUpdateManager.ANALYZING_NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        )
        foregroundStarted = true
        foregroundHandled = false
    }

    @Synchronized
    private fun stopCaptureForeground(handOffToAnalysis: Boolean) {
        if (!foregroundStarted || foregroundHandled) return
        foregroundHandled = true
        foregroundStarted = false
        val stopMode = if (handOffToAnalysis || LiveUpdateManager.currentAnalysisItemId() != null) {
            STOP_FOREGROUND_DETACH
        } else {
            STOP_FOREGROUND_REMOVE
        }
        try {
            stopForeground(stopMode)
        } catch (_: Exception) {
        }
    }

    private suspend fun captureOneFrame(projection: MediaProjection): File {
        val windowManager = getSystemService(WindowManager::class.java)
            ?: throw IllegalStateException("無法取得 WindowManager")
        val bounds = windowManager.maximumWindowMetrics.bounds
        val rawWidth = bounds.width()
        val rawHeight = bounds.height()
        if (rawWidth <= 0 || rawHeight <= 0) throw IllegalStateException("無效螢幕尺寸")
        val rawDensityDpi = resources.configuration.densityDpi

        val maxEdge = maxOf(rawWidth, rawHeight)
        val width: Int
        val height: Int
        val densityDpi: Int
        if (maxEdge > MAX_CAPTURE_EDGE) {
            val scale = MAX_CAPTURE_EDGE.toDouble() / maxEdge.toDouble()
            width = (rawWidth * scale).roundToInt().coerceIn(1, MAX_CAPTURE_EDGE)
            height = (rawHeight * scale).roundToInt().coerceIn(1, MAX_CAPTURE_EDGE)
            densityDpi = (rawDensityDpi * scale).roundToInt().coerceAtLeast(1)
        } else {
            width = rawWidth
            height = rawHeight
            densityDpi = rawDensityDpi
        }

        val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        virtualDisplay = projection.createVirtualDisplay(
            "QuickCapture",
            width,
            height,
            densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            null
        ) ?: throw IllegalStateException("無法建立 VirtualDisplay")

        val bitmap = acquireLatestImage(reader).use { image -> imageToBitmap(image) }
        try {
            return CaptureCoordinator.writeCaptureBitmap(this, bitmap, prefix = "quick")
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun acquireLatestImage(reader: ImageReader): Image = try {
        withTimeout(5_000L) {
            suspendCancellableCoroutine { cont ->
                val lock = Any()
                var finished = false

                fun tryAcquireAndResume() {
                    val image = synchronized(lock) {
                        if (finished || !cont.isActive) return
                        val acquired = try {
                            reader.acquireLatestImage()
                        } catch (_: IllegalStateException) {
                            null
                        } ?: return
                        finished = true
                        runCatching { reader.setOnImageAvailableListener(null, null) }
                        acquired
                    }
                    cont.resume(image) { _, value, _ ->
                        runCatching { value.close() }
                    }
                }

                cont.invokeOnCancellation {
                    synchronized(lock) {
                        finished = true
                        runCatching { reader.setOnImageAvailableListener(null, null) }
                    }
                }

                reader.setOnImageAvailableListener({ tryAcquireAndResume() }, mainHandler)
                // 註冊後立即檢查一次，避免影格已先到達而錯過回呼
                tryAcquireAndResume()
            }
        }
    } catch (e: TimeoutCancellationException) {
        throw IllegalStateException("等待螢幕畫面逾時", e)
    }

    private fun imageToBitmap(image: Image): Bitmap {
        val plane = image.planes[0]
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val padded = Bitmap.createBitmap(
            image.width + rowPadding / pixelStride,
            image.height,
            Bitmap.Config.ARGB_8888
        )
        try {
            padded.copyPixelsFromBuffer(plane.buffer)
        } catch (t: Throwable) {
            padded.recycle()
            throw t
        }
        if (rowPadding == 0) return padded

        return try {
            Bitmap.createBitmap(padded, 0, 0, image.width, image.height)
        } finally {
            padded.recycle()
        }
    }

    @Synchronized
    private fun releaseProjection() {
        try {
            virtualDisplay?.release()
        } catch (_: Exception) {
        }
        virtualDisplay = null

        try {
            imageReader?.close()
        } catch (_: Exception) {
        }
        imageReader = null

        val projection = mediaProjection
        val callback = projectionCallback
        mediaProjection = null
        projectionCallback = null
        if (projection != null) {
            if (callback != null) {
                try {
                    projection.unregisterCallback(callback)
                } catch (_: Exception) {
                }
            }
            try {
                projection.stop()
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        const val EXTRA_RESULT_CODE = "quick_capture_result_code"
        const val EXTRA_RESULT_DATA = "quick_capture_result_data"

        private const val TAG = "QuickCapture"
        private const val MAX_CAPTURE_EDGE = 2048

        @Volatile
        private var captureInProgress = false

        fun isCaptureInProgress(): Boolean = captureInProgress
    }
}