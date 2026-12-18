package com.tommer.pigeonmemory.capture

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.localizedContext

class QuickCaptureActivity : Activity() {
    private var activeRequestCode = REQUEST_CAPTURE - 1
    private var awaitingConsentLaunch = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (QuickCaptureService.isCaptureInProgress()) {
            AnalysisLog.log(applicationContext, TAG, "已有快速擷取進行中，略過授權視窗")
            finish()
            return
        }
        if (savedInstanceState != null) {
            activeRequestCode = savedInstanceState.getInt(STATE_ACTIVE_REQUEST_CODE, REQUEST_CAPTURE)
            return
        }
        launchCaptureFlow()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (QuickCaptureService.isCaptureInProgress()) {
            AnalysisLog.log(applicationContext, TAG, "已有快速擷取進行中，略過授權視窗")
            finish()
            return
        }
        if (awaitingConsentLaunch) return
        launchCaptureFlow()
    }

    override fun onPause() {
        super.onPause()
        awaitingConsentLaunch = false
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_ACTIVE_REQUEST_CODE, activeRequestCode)
    }

    private fun launchCaptureFlow() {
        if (isFinishing || isDestroyed) return
        val nextRequestCode = if (activeRequestCode in REQUEST_CAPTURE until MAX_REQUEST_CAPTURE) {
            activeRequestCode + 1
        } else {
            REQUEST_CAPTURE
        }
        activeRequestCode = nextRequestCode
        awaitingConsentLaunch = true
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            @Suppress("DEPRECATION")
            val captureIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
            } else {
                manager.createScreenCaptureIntent()
            }
            @Suppress("DEPRECATION")
            startActivityForResult(captureIntent, nextRequestCode)
        } catch (e: Exception) {
            awaitingConsentLaunch = false
            AnalysisLog.log(
                applicationContext, TAG,
                "快速擷取啟動失敗：${e.message ?: e.javaClass.simpleName}"
            )
            Toast.makeText(
                applicationContext,
                localizedContext(applicationContext).getString(R.string.capture_start_failed_retry),
                Toast.LENGTH_SHORT
            ).show()
            finish()
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != activeRequestCode) return
        awaitingConsentLaunch = false

        if (resultCode == RESULT_OK && data != null) {
            if (QuickCaptureService.isCaptureInProgress()) {
                AnalysisLog.log(applicationContext, TAG, "已有快速擷取進行中，略過重複啟動服務")
            } else {
                try {
                    val service = Intent(this, QuickCaptureService::class.java)
                        .putExtra(QuickCaptureService.EXTRA_RESULT_CODE, resultCode)
                        .putExtra(QuickCaptureService.EXTRA_RESULT_DATA, data)
                    ContextCompat.startForegroundService(this, service)
                } catch (e: Exception) {
                    AnalysisLog.log(
                        applicationContext, TAG,
                        "快速擷取服務啟動失敗：${e.message ?: e.javaClass.simpleName}"
                    )
                    Toast.makeText(
                        applicationContext,
                        localizedContext(applicationContext).getString(R.string.capture_start_failed_retry),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        finish()
    }

    companion object {
        private const val TAG = "QuickCapture"
        private const val REQUEST_CAPTURE = 1001
        private const val MAX_REQUEST_CAPTURE = 1999
        private const val STATE_ACTIVE_REQUEST_CODE = "active_request_code"
    }
}