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

    /** 回傳 timestampMs 嗰刻最可能嘅前景 App package，揾唔到／未授權就返 ""。 */
    fun foregroundPackageAt(context: Context, timestampMs: Long): String {
        if (!hasUsageAccess(context)) return ""
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val events = usm.queryEvents(timestampMs - 120_000L, timestampMs + 10_000L)
                ?: return ""
            val event = UsageEvents.Event()
            var lastPackage = ""
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED &&
                    event.timeStamp <= timestampMs + 2_000L
                ) {
                    lastPackage = event.packageName ?: ""
                }
            }
            lastPackage
        } catch (e: Exception) {
            ""
        }
    }
}
