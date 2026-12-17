package com.tommer.pigeonmemory.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.data.MemoryListItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatTime(ms: Long): String {
    val diffMin = (System.currentTimeMillis() - ms) / 60_000
    return when {
        diffMin < 1 -> "剛剛"
        diffMin < 60 -> "${diffMin} 分鐘前"
        diffMin < 24 * 60 -> "${diffMin / 60} 小時前"
        diffMin < 48 * 60 -> "昨日"
        diffMin < 7 * 24 * 60 -> "${diffMin / (24 * 60)} 日前"
        else -> SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()).format(Date(ms))
    }
}

/** 來源顯示名：舊資料可能存咗 package 名，顯示時即時 resolve 成 app 名。 */
internal val appLabelCache = java.util.concurrent.ConcurrentHashMap<String, String>()

internal fun displaySourceLabel(context: Context, rawLabel: String): String {
    if (rawLabel.isBlank() || !rawLabel.contains(".")) return rawLabel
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
    if (label.isBlank() || !label.contains(".")) return label
    return displaySourceLabel(context, item.sourcePackage.ifBlank { label })
}

internal fun displaySourceLabel(context: Context, item: MemoryListItem): String {
    val label = item.sourceLabel
    if (label.isBlank() || !label.contains(".")) return label
    return displaySourceLabel(context, item.sourcePackage.ifBlank { label })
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

internal fun isNotificationPermissionGranted(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        isPermissionGranted(context, Manifest.permission.POST_NOTIFICATIONS)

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
            Toast.makeText(context, "無法開啟使用情況存取設定", Toast.LENGTH_SHORT).show()
        }
    }
}
