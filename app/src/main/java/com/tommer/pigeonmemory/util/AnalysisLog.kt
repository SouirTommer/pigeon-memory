package com.tommer.pigeonmemory.util

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 分析日誌：將背景分析嘅關鍵事件（開始、進度、完成、失敗）寫入
 * filesDir/logs/analysis.log，用家可以喺「設定 → 分析日誌」查閱。
 * 日誌檔上限約 200KB，超出時只保留最後 500 行。
 */
object AnalysisLog {
    private const val TAG = "AnalysisLog"
    private const val MAX_BYTES = 200_000L
    private const val KEEP_LINES = 500
    private const val DEFAULT_READ_LINES = 200

    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)
    private val lock = Any()

    fun logFile(context: Context): File = File(File(context.filesDir, "logs"), "analysis.log")

    /** 追加一行日誌；任何 IO 錯誤都靜靜吞掉，唔會影響分析流程。 */
    fun log(context: Context, tag: String, msg: String) {
        runCatching {
            val file = logFile(context)
            file.parentFile?.mkdirs()
            val stamp = synchronized(timeFormat) { timeFormat.format(Date()) }
            synchronized(lock) {
                file.appendText("$stamp [$tag] $msg\n")
                if (file.length() > MAX_BYTES) trim(file)
            }
        }.onFailure { Log.w(TAG, "寫入分析日誌失敗", it) }
    }

    /** 讀取最後 [maxLines] 行（最舊在前、最新在後）。 */
    fun read(context: Context, maxLines: Int = DEFAULT_READ_LINES): String = runCatching {
        synchronized(lock) {
            val file = logFile(context)
            if (!file.exists()) "" else file.readLines().takeLast(maxLines).joinToString("\n")
        }
    }.getOrDefault("")

    /** 清空日誌檔。 */
    fun clear(context: Context) {
        runCatching {
            synchronized(lock) {
                logFile(context).delete()
            }
        }
    }

    /** 呼叫者必須持有 [lock]。只保留最後 [KEEP_LINES] 行。 */
    private fun trim(file: File) {
        val kept = file.readLines().takeLast(KEEP_LINES)
        file.writeText(kept.joinToString("\n", postfix = "\n"))
    }
}
