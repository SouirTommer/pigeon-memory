package com.tommer.pigeonmemory.util

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * 分析日誌：將背景分析的關鍵事件（開始、進度、完成、失敗）寫入
 * filesDir/logs/analysis.log，使用者可在「設定 → 分析日誌」查閱。
 * 日誌檔上限約 200KB，超出時只保留最後 500 行。
 * 所有檔案讀寫透過單一背景執行緒序列執行，避免阻塞主執行緒並保持寫入順序。
 */
object AnalysisLog {
    private const val TAG = "AnalysisLog"
    private const val MAX_BYTES = 200_000L
    private const val KEEP_LINES = 500
    private const val DEFAULT_READ_LINES = 200

    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)
    private val lock = Any()
    private val ioExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "pigeon-analysis-log").apply { isDaemon = true }
    }

    fun logFile(context: Context): File = File(File(context.filesDir, "logs"), "analysis.log")

    /** 追加一行日誌；關閉日誌記錄時不執行任何檔案 IO，任何 IO 錯誤均靜默處理。 */
    fun log(context: Context, tag: String, msg: String) {
        runCatching {
            val appContext = context.applicationContext ?: context
            if (!Prefs(appContext).analysisLogEnabled) return@runCatching
            val stamp = synchronized(timeFormat) { timeFormat.format(Date()) }
            ioExecutor.execute {
                runCatching {
                    if (!Prefs(appContext).analysisLogEnabled) return@runCatching
                    val file = logFile(appContext)
                    file.parentFile?.mkdirs()
                    synchronized(lock) {
                        file.appendText("$stamp [$tag] $msg\n")
                        if (file.length() > MAX_BYTES) trim(file)
                    }
                }.onFailure { Log.w(TAG, "寫入分析日誌失敗", it) }
            }
        }.onFailure { Log.w(TAG, "寫入分析日誌失敗", it) }
    }

    /** 讀取最後 [maxLines] 行（最舊在前、最新在後）。 */
    fun read(context: Context, maxLines: Int = DEFAULT_READ_LINES): String {
        val appContext = context.applicationContext ?: context
        return runCatching {
            ioExecutor.submit(Callable {
                runCatching {
                    synchronized(lock) {
                        val file = logFile(appContext)
                        if (!file.exists()) "" else file.readLines().takeLast(maxLines).joinToString("\n")
                    }
                }.getOrDefault("")
            }).get()
        }.getOrDefault("")
    }

    /** 清空日誌檔。 */
    fun clear(context: Context) {
        val appContext = context.applicationContext ?: context
        runCatching {
            ioExecutor.submit {
                runCatching {
                    synchronized(lock) {
                        logFile(appContext).delete()
                    }
                }.onFailure { Log.w(TAG, "清除分析日誌失敗", it) }
            }.get()
        }.onFailure { Log.w(TAG, "清除分析日誌失敗", it) }
    }

    /** 呼叫者必須持有 [lock]。只保留最後 [KEEP_LINES] 行。 */
    private fun trim(file: File) {
        val kept = file.readLines().takeLast(KEEP_LINES)
        file.writeText(kept.joinToString("\n", postfix = "\n"))
    }
}
