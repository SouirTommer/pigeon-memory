package com.tommer.pigeonmemory.ui

import android.Manifest
import android.app.NotificationManager
import android.app.StatusBarManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.core.content.ContextCompat
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.capture.QuickCaptureTileService
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.data.MemoryListItem
import com.tommer.pigeonmemory.util.localizedContext
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private fun formatDateTime(
    itemZoned: ZonedDateTime,
    currentYear: Int,
    locale: Locale = Locale.getDefault(),
    sameYearPattern: String = "MM/dd HH:mm",
    otherYearPattern: String = "yyyy/MM/dd HH:mm"
): String {
    val pattern = if (itemZoned.year != currentYear) {
        otherYearPattern
    } else {
        sameYearPattern
    }
    return itemZoned.format(DateTimeFormatter.ofPattern(pattern, locale))
}

internal fun formatTime(context: Context, ms: Long): String {
    val now = System.currentTimeMillis()
    val diffMs = now - ms
    if (diffMs >= -60_000L && diffMs < 24 * 60 * 60_000L) {
        val diffMin = diffMs / 60_000L
        return when {
            diffMin < 1 -> context.getString(R.string.time_just_now)
            diffMin < 60 -> {
                val mins = diffMin.toInt()
                context.resources.getQuantityString(R.plurals.time_minutes_ago, mins, mins)
            }
            else -> {
                val hours = (diffMin / 60).toInt()
                context.resources.getQuantityString(R.plurals.time_hours_ago, hours, hours)
            }
        }
    }
    val zone = ZoneId.systemDefault()
    val nowDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val itemZoned = Instant.ofEpochMilli(ms).atZone(zone)
    val locale = context.resources.configuration.locales.let { locales ->
        if (!locales.isEmpty) locales[0] else Locale.getDefault()
    }
    val sameYearPattern = context.getString(R.string.time_pattern_same_year)
    val otherYearPattern = context.getString(R.string.time_pattern_other_year)
    if (diffMs < -60_000L) {
        return formatDateTime(itemZoned, nowDate.year, locale, sameYearPattern, otherYearPattern)
    }
    val dayDiff = ChronoUnit.DAYS.between(itemZoned.toLocalDate(), nowDate)
    return when {
        dayDiff == 1L -> context.getString(R.string.time_yesterday)
        dayDiff in 2L..6L -> {
            val days = dayDiff.toInt()
            context.resources.getQuantityString(R.plurals.time_days_ago, days, days)
        }
        else -> formatDateTime(itemZoned, nowDate.year, locale, sameYearPattern, otherYearPattern)
    }
}

internal fun formatTime(ms: Long): String {
    val now = System.currentTimeMillis()
    val diffMs = now - ms
    if (diffMs >= -60_000L && diffMs < 24 * 60 * 60_000L) {
        val diffMin = diffMs / 60_000L
        return when {
            diffMin < 1 -> "剛剛"
            diffMin < 60 -> "$diffMin 分鐘前"
            else -> "${diffMin / 60} 小時前"
        }
    }
    val zone = ZoneId.systemDefault()
    val nowDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val itemZoned = Instant.ofEpochMilli(ms).atZone(zone)
    if (diffMs < -60_000L) {
        return formatDateTime(itemZoned, nowDate.year)
    }
    val dayDiff = ChronoUnit.DAYS.between(itemZoned.toLocalDate(), nowDate)
    return when {
        dayDiff == 1L -> "昨日"
        dayDiff in 2L..6L -> "$dayDiff 日前"
        else -> formatDateTime(itemZoned, nowDate.year)
    }
}

private const val SOURCE_LABEL_MANUAL = "手動加入"
private const val SOURCE_LABEL_QUICK_CAPTURE = "快速擷取"
private const val SOURCE_LABEL_SHARE = "分享"

/** 來源顯示名：內建來源依介面語言翻譯；舊資料可能存咗 package 名，顯示時即時 resolve 成 app 名。 */
internal val appLabelCache = java.util.concurrent.ConcurrentHashMap<String, String>()

internal fun displaySourceLabel(context: Context, rawLabel: String): String {
    if (rawLabel.isBlank()) return rawLabel
    val builtInRes = when (rawLabel) {
        SOURCE_LABEL_MANUAL -> R.string.source_label_manual
        SOURCE_LABEL_QUICK_CAPTURE -> R.string.source_label_quick_capture
        SOURCE_LABEL_SHARE -> R.string.source_label_share
        else -> null
    }
    if (builtInRes != null) return localizedContext(context).getString(builtInRes)
    if (!rawLabel.contains(".")) return rawLabel
    appLabelCache[rawLabel]?.let { return it }
    val resolved = try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(rawLabel, 0)).toString()
    } catch (e: Exception) { rawLabel }
    appLabelCache[rawLabel] = resolved
    return resolved
}

internal fun displaySourceLabel(context: Context, item: MemoryItem): String {
    val label = item.sourceLabel
    if (label.isBlank()) return label
    val target = if (label.contains(".")) item.sourcePackage.ifBlank { label } else label
    return displaySourceLabel(context, target)
}

internal fun displaySourceLabel(context: Context, item: MemoryListItem): String {
    val label = item.sourceLabel
    if (label.isBlank()) return label
    val target = if (label.contains(".")) item.sourcePackage.ifBlank { label } else label
    return displaySourceLabel(context, target)
}

/** 複製文字至剪貼簿；Android 13（API 33）起系統會顯示內建複製提示，僅於 API 32 以下顯示 Toast 避免重複。 */
internal fun copyToClipboard(
    context: Context,
    clipboard: ClipboardManager,
    text: String,
    toastText: String
) {
    clipboard.setText(AnnotatedString(text))
    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
        Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
    }
}

internal fun safeStartActivity(
    context: Context,
    intent: Intent,
    onError: (() -> Unit)? = null
): Boolean {
    return try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        android.util.Log.w("PigeonUI", "No activity for intent", e)
        onError?.invoke()
        false
    } catch (e: IllegalArgumentException) {
        android.util.Log.w("PigeonUI", "Invalid intent", e)
        onError?.invoke()
        false
    } catch (e: SecurityException) {
        android.util.Log.w("PigeonUI", "Security error starting intent", e)
        onError?.invoke()
        false
    }
}

internal fun isPermissionGranted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

internal fun photoPermissionName(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

internal fun hasPhotoPermission(context: Context): Boolean =
    isPermissionGranted(context, photoPermissionName())

internal fun hasPartialPhotoPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        !hasPhotoPermission(context) &&
        isPermissionGranted(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)

internal fun isNotificationPermissionGranted(context: Context): Boolean {
    val runtimeGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        isPermissionGranted(context, Manifest.permission.POST_NOTIFICATIONS)
    val notificationsEnabled = context.getSystemService(NotificationManager::class.java)
        ?.areNotificationsEnabled() == true
    return runtimeGranted && notificationsEnabled
}

internal fun isIgnoringBatteryOptimizations(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName) == true

internal fun openAppSettings(context: Context) {
    safeStartActivity(
        context,
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
    )
}

internal fun openUsageAccessSettings(context: Context) {
    val packageScoped = Intent(
        Settings.ACTION_USAGE_ACCESS_SETTINGS,
        Uri.parse("package:${context.packageName}")
    )
    if (!safeStartActivity(context, packageScoped)) {
        safeStartActivity(context, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) {
            Toast.makeText(
                context,
                localizedContext(context).getString(R.string.onboarding_usage_open_failed),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}

internal fun requestAddQuickCaptureTile(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val appContext = context.applicationContext
    val localizedCtx = localizedContext(appContext)
    try {
        val manager = context.getSystemService(StatusBarManager::class.java)
        if (manager == null) {
            Toast.makeText(
                appContext,
                localizedCtx.getString(R.string.capture_qs_tile_add_failed),
                Toast.LENGTH_SHORT
            ).show()
        } else {
            manager.requestAddTileService(
                ComponentName(context, QuickCaptureTileService::class.java),
                localizedCtx.getString(R.string.capture_quick_capture_label),
                Icon.createWithResource(context, R.drawable.ic_tile_dove),
                ContextCompat.getMainExecutor(context)
            ) { resultCode ->
                val messageRes = when (resultCode) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> R.string.capture_qs_tile_added
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> R.string.capture_qs_tile_already_added
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> null
                    else -> R.string.capture_qs_tile_add_failed
                }
                if (messageRes != null) {
                    Toast.makeText(
                        appContext,
                        localizedContext(appContext).getString(messageRes),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    } catch (_: Exception) {
        // 部分裝置不支援由 App 要求加入快速設定磚，仍可手動加入。
        Toast.makeText(
            appContext,
            localizedCtx.getString(R.string.capture_qs_tile_unsupported),
            Toast.LENGTH_SHORT
        ).show()
    }
}
