package com.tommer.pigeonmemory.capture

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.provider.MediaStore
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.Prefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 用 JobScheduler content trigger 監聽 MediaStore 新截圖（無常駐通知）。
 * 系統喺 MediaStore 有變化時叫醒 App，檢查一次，再重新排程自己。
 */
class ScreenshotJobService : JobService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var activeJob: Job? = null
    @Volatile
    private var stoppedBySystem = false

    companion object {
        const val JOB_ID = 4001
        private val scheduleScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val scheduleLock = Any()
        private val scheduleMutex = Mutex()

        /** 於 IO 執行緒排程截圖監聽；[advanceWatermark] 為 true 時（如設定開關由關轉開）先推進水位至目前最新截圖。 */
        fun scheduleAsync(context: Context, advanceWatermark: Boolean = false) {
            val appContext = context.applicationContext
            scheduleScope.launch {
                scheduleMutex.withLock {
                    val prefs = Prefs(appContext)
                    if (!prefs.screenshotWatch) return@withLock
                    if (advanceWatermark) {
                        try {
                            val latest = ScreenshotWatcher(appContext).latestScreenshotId()
                            if (prefs.screenshotWatch && latest > prefs.lastScreenshotId) {
                                prefs.lastScreenshotId = latest
                            }
                        } catch (e: Exception) { /* 權限未授予則留待下次 */ }
                    }
                    schedule(appContext)
                }
            }
        }

        fun schedule(context: Context, force: Boolean = false) {
            val prefs = Prefs(context)
            if (!prefs.screenshotWatch) return
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            // 首次啟用監聽（或授予相片權限後首次補設水位）：先記錄目前最新 id，避免將舊截圖一併入倉
            // （須在待處理工作提前返回之前執行，不可留待工作觸發時才初始化，否則會略過觸發該張截圖）
            try {
                if (prefs.lastScreenshotId == 0L) {
                    val latest = ScreenshotWatcher(context).latestScreenshotId()
                    if (latest > 0L && prefs.lastScreenshotId == 0L) {
                        prefs.lastScreenshotId = latest
                    }
                }
            } catch (e: Exception) { /* 權限未授予則留待下次 */ }
            synchronized(scheduleLock) {
                if (!prefs.screenshotWatch) return
                if (!force && scheduler.getPendingJob(JOB_ID) != null) return
                val component = ComponentName(context, ScreenshotJobService::class.java)
                try {
                    val info = JobInfo.Builder(JOB_ID, component)
                        .addTriggerContentUri(
                            JobInfo.TriggerContentUri(
                                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                                JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                            )
                        )
                        .setTriggerContentUpdateDelay(600L)
                        .setTriggerContentMaxDelay(2500L)
                        .build()
                    val result = scheduler.schedule(info)
                    if (result != JobScheduler.RESULT_SUCCESS) {
                        AnalysisLog.log(context, "ScreenshotWatch", "截圖監聽排程失敗：result=$result")
                    }
                } catch (e: Exception) {
                    AnalysisLog.log(
                        context, "ScreenshotWatch",
                        "截圖監聽排程例外：${e.message ?: e.javaClass.simpleName}"
                    )
                }
            }
        }

        fun cancel(context: Context) {
            synchronized(scheduleLock) {
                context.getSystemService(JobScheduler::class.java)?.cancel(JOB_ID)
            }
        }
    }

    override fun onStartJob(params: JobParameters): Boolean {
        if (!Prefs(applicationContext).screenshotWatch) return false
        stoppedBySystem = false
        activeJob?.cancel()
        activeJob = scope.launch {
            try {
                AnalysisLog.log(applicationContext, "ScreenshotWatch", "監聽觸發")
                ScreenshotWatcher(applicationContext).checkLatest()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 查詢失敗／權限未授予：靜默等下一次觸發
            } finally {
                if (!stoppedBySystem) {
                    if (Prefs(applicationContext).screenshotWatch) {
                        // 執行中的 job 未完成前 getPendingJob 仍非 null，需 force 確保重新排程
                        schedule(applicationContext, force = true)
                    }
                    jobFinished(params, false)
                }
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        stoppedBySystem = true
        val job = activeJob
        activeJob = null
        val interrupted = job?.isActive == true
        job?.cancel()
        return interrupted && Prefs(applicationContext).screenshotWatch
    }

    override fun onDestroy() {
        activeJob = null
        scope.cancel()
        super.onDestroy()
    }
}
