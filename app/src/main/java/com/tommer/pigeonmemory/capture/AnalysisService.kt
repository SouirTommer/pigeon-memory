package com.tommer.pigeonmemory.capture

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.widget.MemoryWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 背景分析專用前景服務：
 * 本地模型（Gemma 4 CPU 推理）郁吓要幾分鐘，冇前景服務好易俾 LMK／背景政策中途殺 process。
 * 入嚟即刻 startForeground（沿用 LiveUpdateManager 嘅「分析中」通知，id 都係 3000），
 * 逐個 itemId 循序分析（多過一個 start 就排隊），一個 batch 做完就
 * MediaPipeAnalyzer.unloadEngine() 放走幾 GB RAM，最後 stopForeground(STOP_FOREGROUND_REMOVE)
 * 移除前景服務掛住嘅分析通知（「已存入」係另一個通知）＋ stopSelf。
 */
class AnalysisService : Service() {

    private data class AnalysisTask(
        val itemId: Long,
        val notify: Boolean,
        val allowDone: Boolean
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = ArrayDeque<AnalysisTask>()
    private var draining = false
    @Volatile
    private var currentItemId: Long = -1L
    private var latestStartId = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val itemId = intent?.getLongExtra(EXTRA_ITEM_ID, -1L) ?: -1L
        val notify = intent?.getBooleanExtra(EXTRA_NOTIFY, true) ?: true
        val allowDone = intent?.getBooleanExtra(EXTRA_ALLOW_DONE, false) ?: false
        val hadPendingStart = if (itemId > 0L) consumePendingStart(itemId) else false
        val activeItemId = synchronized(queue) {
            latestStartId = startId
            when {
                currentItemId > 0L -> currentItemId
                draining -> queue.firstOrNull()?.itemId ?: -1L
                else -> -1L
            }
        }

        // 一定要立刻 startForeground：系統 5 秒內看不到前景通知就會終止服務。
        // 若已有項目正在執行或排在佇列首位，前景通知與擁有者維持該項目，不被新排入項目覆蓋。
        val foregroundItemId = if (activeItemId > 0L) activeItemId else itemId
        try {
            startForeground(
                LiveUpdateManager.ANALYZING_NOTIFICATION_ID,
                LiveUpdateManager.buildAnalyzingNotification(this, foregroundItemId)
            )
        } catch (t: Throwable) {
            Log.e(TAG, "startForeground failed", t)
            if (activeItemId <= 0L && itemId > 0L) {
                LiveUpdateManager.clearAnalysisNotificationOwner(itemId)
            }
            if (hadPendingStart) {
                CaptureCoordinator.markAnalysisFinished(itemId)
            }
            val idle = synchronized(queue) { !draining && queue.isEmpty() }
            if (idle) stopSelf()
            return START_NOT_STICKY
        }

        if (itemId <= 0) {
            // 無需處理（例如重啟）就立刻結束，但不要干擾執行中的 batch
            val idle = synchronized(queue) { !draining && queue.isEmpty() }
            if (idle) finishUp(startId, -1L)
            return START_NOT_STICKY
        }

        if (itemId != foregroundItemId) {
            LiveUpdateManager.dismissPending(this, itemId)
        }

        var deduplicated = false
        val shouldDrain = synchronized(queue) {
            if (queue.none { it.itemId == itemId } && currentItemId != itemId) {
                if (!hadPendingStart) {
                    CaptureCoordinator.markAnalysisStarted(itemId)
                }
                queue.addLast(AnalysisTask(itemId, notify, allowDone))
                activeIds.add(itemId)
            } else {
                deduplicated = true
                if (hadPendingStart) {
                    CaptureCoordinator.markAnalysisFinished(itemId)
                }
            }
            if (draining || queue.isEmpty()) {
                false
            } else {
                draining = true
                true
            }
        }
        if (deduplicated) {
            AnalysisLog.log(this, TAG, "項目已在佇列或執行中，略過重複排入 #$itemId")
        }
        if (shouldDrain) drain()
        return START_NOT_STICKY
    }

    /** 掃描卡住嘅 analyzing 項目交俾統一恢復入口處理（唔掃 pending：pending 係等用戶批准）。 */
    private suspend fun recoverStuckAnalyzing() {
        try {
            CaptureCoordinator.recoverStuckAnalyzing(this@AnalysisService)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "recoverStuckAnalyzing failed", t)
        }
    }

    /** 只得一條 worker：每次都將 queue 抽乾為止，避免兩條分析同時搶模型。 */
    private fun drain() {
        scope.launch {
            var lastItemId = -1L
            try {
                recoverStuckAnalyzing()
                while (true) {
                    val task = synchronized(queue) {
                        queue.removeFirstOrNull()?.also { currentItemId = it.itemId }
                    } ?: break
                    val (next, notify, allowDone) = task
                    lastItemId = next
                    if (LiveUpdateManager.currentAnalysisItemId() != next) {
                        try {
                            startForeground(
                                LiveUpdateManager.ANALYZING_NOTIFICATION_ID,
                                LiveUpdateManager.buildAnalyzingNotification(this@AnalysisService, next)
                            )
                        } catch (t: Throwable) {
                            Log.w(TAG, "startForeground($next) failed", t)
                        }
                    }
                    try {
                        CaptureCoordinator.analyzePending(
                            this@AnalysisService,
                            next,
                            notify = notify,
                            unloadAfter = false,
                            allowDone = allowDone
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        Log.w(TAG, "analyzePending($next) failed", t)
                    } finally {
                        LiveUpdateManager.clearAnalysisNotificationOwner(next)
                        synchronized(queue) {
                            currentItemId = -1L
                            activeIds.remove(next)
                        }
                        CaptureCoordinator.markAnalysisFinished(next)
                    }
                }
            } finally {
                // enqueue 與 draining 共用同一把鎖；先檢查佇列，僅於佇列為空進入閒置時才卸載模型。
                val idleStopId = synchronized(queue) {
                    if (queue.isEmpty()) {
                        draining = false
                        latestStartId
                    } else {
                        -1
                    }
                }
                if (idleStopId >= 0) {
                    // 背景分析完成並進入閒置後立即釋放本地模型，歸還記憶體（busy 時會自動跳過）
                    try {
                        MediaPipeAnalyzer.unloadEngine()
                    } catch (t: Throwable) {
                        Log.w(TAG, "unloadEngine failed", t)
                    }
                    // 停止前景服務前同步等待小工具更新完成，避免進程隨即遭凍結而漏更。
                    if (isActive) {
                        try {
                            MemoryWidgetProvider.updateAllNow(this@AnalysisService)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            Log.w(TAG, "Widget updateAllNow failed", t)
                        }
                    }
                    finishUp(idleStopId, lastItemId)
                } else {
                    drain()
                }
            }
        }
    }

    private fun finishUp(startId: Int, itemId: Long) {
        // 若期間有新 start，stopSelfResult 會回 false，舊 worker 不會終止新批次。
        if (!stopSelfResult(startId)) return
        try {
            // 若 3000 已改屬另一個分析中的項目，只脫離前景通知，不要移除它。
            val owner = LiveUpdateManager.currentAnalysisItemId()
            val stopMode = if (owner != null && owner != itemId) {
                STOP_FOREGROUND_DETACH
            } else {
                STOP_FOREGROUND_REMOVE
            }
            stopForeground(stopMode)
            if (stopMode == STOP_FOREGROUND_REMOVE) {
                LiveUpdateManager.clearAnalysisNotificationOwner(itemId)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "stopForeground failed", t)
        }
    }

    private fun cancelAndClearQueue() {
        val remaining = synchronized(queue) {
            val items = queue.toList()
            queue.clear()
            draining = false
            items.forEach { activeIds.remove(it.itemId) }
            items
        }
        remaining.forEach { CaptureCoordinator.markAnalysisFinished(it.itemId) }
        scope.cancel()
    }

    @RequiresApi(35)
    override fun onTimeout(startId: Int, fgsType: Int) {
        val activeItemId = currentItemId
        AnalysisLog.log(
            this,
            TAG,
            if (activeItemId > 0L) {
                "前景服務執行逾時（類型：$fgsType），暫停目前分析 #$activeItemId 並停止服務，待下次啟動時自動恢復"
            } else {
                "前景服務執行逾時（類型：$fgsType），停止服務並釋放資源"
            }
        )
        cancelAndClearQueue()
        try {
            MediaPipeAnalyzer.unloadEngine()
        } catch (t: Throwable) {
            Log.w(TAG, "unloadEngine failed", t)
        }
        stopSelf(startId)
    }

    override fun onDestroy() {
        cancelAndClearQueue()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AnalysisService"

        const val EXTRA_ITEM_ID = "itemId"
        const val EXTRA_NOTIFY = "notify"
        const val EXTRA_ALLOW_DONE = "allowDone"

        private val activeIds = java.util.concurrent.ConcurrentHashMap.newKeySet<Long>()
        private val pendingStartCounts = java.util.concurrent.ConcurrentHashMap<Long, Int>()

        fun isActive(itemId: Long): Boolean =
            activeIds.contains(itemId) || (pendingStartCounts[itemId] ?: 0) > 0

        private fun consumePendingStart(itemId: Long): Boolean {
            var consumed = false
            pendingStartCounts.compute(itemId) { _, count ->
                if (count != null && count > 0) {
                    consumed = true
                    if (count > 1) count - 1 else null
                } else {
                    null
                }
            }
            return consumed
        }

        /** 由 BroadcastReceiver 或協調器交棒給前景服務（需於 onReceive 內同步呼叫）。 */
        fun start(context: Context, itemId: Long, notify: Boolean = true, allowDone: Boolean = false) {
            if (itemId > 0L) {
                CaptureCoordinator.markAnalysisStarted(itemId)
                pendingStartCounts.compute(itemId) { _, count -> (count ?: 0) + 1 }
            }
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, AnalysisService::class.java).apply {
                        putExtra(EXTRA_ITEM_ID, itemId)
                        putExtra(EXTRA_NOTIFY, notify)
                        putExtra(EXTRA_ALLOW_DONE, allowDone)
                    }
                )
            } catch (t: Throwable) {
                if (itemId > 0L) {
                    consumePendingStart(itemId)
                    CaptureCoordinator.markAnalysisFinished(itemId)
                }
                throw t
            }
        }
    }
}
