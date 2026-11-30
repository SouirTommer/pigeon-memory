package com.tommer.pigeonmemory.capture

import android.content.Context
import android.content.Intent
import com.tommer.pigeonmemory.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Snap Key 撳掣處理（單按擷取／雙按開倉），俾兩條偵測路徑共用：
 * 1) 無障礙服務 onKeyEvent 攔截（主要，scan code 735）
 * 2) SnapKeyService 讀 logcat（後備）
 * 300ms 去抖避免同一吓撳掣俾兩條路徑重複觸發。
 */
object SnapKeyPressHandler {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastPressAt = 0L
    private var pendingSingle: Job? = null

    fun onPress(context: Context) {
        val now = System.currentTimeMillis()
        val gap = now - lastPressAt
        if (gap < 300) return // 同一吓撳掣嘅重複訊號
        val isDouble = gap < 600
        lastPressAt = now
        if (isDouble) {
            pendingSingle?.cancel()
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } else {
            pendingSingle?.cancel()
            pendingSingle = scope.launch {
                delay(650)
                val service = CaptureAccessibilityService.instance
                if (service != null) {
                    service.captureScreen { bitmap, text, pkg ->
                        CaptureCoordinator.captureNow(context.applicationContext, bitmap, text, pkg)
                    }
                }
            }
        }
    }
}
