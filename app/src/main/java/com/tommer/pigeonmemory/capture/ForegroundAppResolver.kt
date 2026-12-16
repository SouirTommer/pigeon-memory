package com.tommer.pigeonmemory.capture

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process

/**
 * 用 UsageStatsManager 揾擷取嗰一刻嘅前景 App（需要「使用情況存取權」，由用戶喺設定授權）。
 * 唔使用無障礙服務（銀行 App 會標記）。
 */
object ForegroundAppResolver {
    private const val SHORT_WINDOW_MS = 120_000L
    private const val LONG_WINDOW_MS = 2 * 60 * 60 * 1000L
    private const val FUTURE_MARGIN_MS = 2_000L
    private const val QUERY_END_MARGIN_MS = 10_000L
    private const val SYSTEM_UI_PACKAGE = "com.android.systemui"

    fun hasUsageAccess(context: Context): Boolean = try {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        ) == AppOpsManager.MODE_ALLOWED
    } catch (e: Exception) {
        false
    }

    /** 回傳 timestampMs 當下最可能的前景 App 套件名稱；找不到或未授權則回傳 ""。 */
    fun foregroundPackageAt(context: Context, timestampMs: Long): String {
        if (!hasUsageAccess(context)) return ""
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val ignoredPackages = setOf(context.packageName, SYSTEM_UI_PACKAGE)
            val endMs = timestampMs + QUERY_END_MARGIN_MS
            val maxEventTimeMs = timestampMs + FUTURE_MARGIN_MS
            val recent = findLatestPackage(
                usm = usm,
                startMs = (timestampMs - SHORT_WINDOW_MS).coerceAtLeast(0L),
                endMs = endMs,
                maxEventTimeMs = maxEventTimeMs,
                ignoredPackages = ignoredPackages
            )
            if (recent.isNotEmpty()) return recent
            findLatestPackage(
                usm = usm,
                startMs = (timestampMs - LONG_WINDOW_MS).coerceAtLeast(0L),
                endMs = endMs,
                maxEventTimeMs = maxEventTimeMs,
                ignoredPackages = ignoredPackages
            )
        } catch (e: Exception) {
            ""
        }
    }

    private fun findLatestPackage(
        usm: UsageStatsManager,
        startMs: Long,
        endMs: Long,
        maxEventTimeMs: Long,
        ignoredPackages: Set<String>
    ): String {
        val events = usm.queryEvents(startMs, endMs) ?: return ""
        val event = UsageEvents.Event()
        var lastPackage = ""
        var lastTimestamp = Long.MIN_VALUE
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED &&
                event.timeStamp <= maxEventTimeMs
            ) {
                val pkg = event.packageName
                if (!pkg.isNullOrBlank() && pkg !in ignoredPackages && event.timeStamp >= lastTimestamp) {
                    lastPackage = pkg
                    lastTimestamp = event.timeStamp
                }
            }
        }
        return lastPackage
    }
}
