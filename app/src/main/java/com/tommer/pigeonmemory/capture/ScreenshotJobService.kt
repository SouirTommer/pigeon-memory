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

        fun schedule(context: Context, force: Boolean = false) {
            if (!Prefs(context).screenshotWatch) return
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            if (!force && scheduler.getPendingJob(JOB_ID) != null) return
            // 第一次啟用監聽：記低現有最新 id，唔好將舊截圖全部入倉
            // （要喺排程時做，唔可以喺 job 執行時做，否則會食咗觸發嗰張截圖）
            try {
                val prefs = Prefs(context)
                if (prefs.lastScreenshotId == 0L) {
                    prefs.lastScreenshotId = ScreenshotWatcher(context).latestScreenshotId()
                }
            } catch (e: Exception) { /* 權限未授予就等下次 */ }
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

        fun cancel(context: Context) {
            context.getSystemService(JobScheduler::class.java)?.cancel(JOB_ID)
        }
    }

    override fun onStartJob(params: JobParameters): Boolean {
        if (!Prefs(applicationContext).screenshotWatch) return false
        stoppedBySystem = false
        activeJob?.cancel()
        activeJob = scope.launch {
            try {
                val watcher = ScreenshotWatcher(applicationContext)
                // 量度觸發延遲：截圖存檔時間 → 目前執行時間（系統批次喚醒會拉長）
                val shotSec = watcher.latestScreenshotDateAddedSec()
                if (shotSec > 0L) {
                    val delay = System.currentTimeMillis() / 1000 - shotSec
                    if (delay in 0..3600) Prefs(applicationContext).lastTriggerDelaySec = delay
                    AnalysisLog.log(applicationContext, "ScreenshotWatch", "監聽觸發，延遲 ${delay} 秒")
                } else {
                    AnalysisLog.log(applicationContext, "ScreenshotWatch", "監聽觸發")
                }
                watcher.checkLatest()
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
