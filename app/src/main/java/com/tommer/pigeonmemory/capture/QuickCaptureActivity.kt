package com.tommer.pigeonmemory.capture

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import com.tommer.pigeonmemory.util.AnalysisLog

class QuickCaptureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        val captureIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else {
            manager.createScreenCaptureIntent()
        }
        @Suppress("DEPRECATION")
        startActivityForResult(captureIntent, REQUEST_CAPTURE)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_CAPTURE) return

        if (resultCode == RESULT_OK && data != null) {
            try {
                val service = Intent(this, QuickCaptureService::class.java)
                    .putExtra(QuickCaptureService.EXTRA_RESULT_CODE, resultCode)
                    .putExtra(QuickCaptureService.EXTRA_RESULT_DATA, data)
                ContextCompat.startForegroundService(this, service)
            } catch (e: Exception) {
                AnalysisLog.log(
                    this, TAG,
                    "快速擷取服務啟動失敗：${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
        finish()
    }

    companion object {
        private const val TAG = "QuickCapture"
        private const val REQUEST_CAPTURE = 1001
    }
}