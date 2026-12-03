@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.tommer.pigeonmemory.ui

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon as AndroidIcon
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import com.tommer.pigeonmemory.capture.ForegroundAppResolver
import com.tommer.pigeonmemory.capture.QuickCaptureTileService
import com.tommer.pigeonmemory.capture.ScreenshotJobService
import com.tommer.pigeonmemory.util.Prefs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val ONBOARDING_TOTAL_STEPS = 8
private const val STEP_WELCOME = 0
private const val STEP_PHOTO = 1
private const val STEP_NOTIFICATION = 2
private const val STEP_USAGE = 3
private const val STEP_BATTERY = 4
private const val STEP_MODEL = 5
private const val STEP_QUICK_CAPTURE = 6
private const val STEP_DONE = 7

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(STEP_WELCOME) }

    var photoGranted by remember { mutableStateOf(hasPhotoPermission(context)) }
    var notifGranted by remember { mutableStateOf(hasNotificationPermission(context)) }
    var usageGranted by remember { mutableStateOf(ForegroundAppResolver.hasUsageAccess(context)) }
    var batteryUnrestricted by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    var photoRequested by remember { mutableStateOf(false) }
    var notifRequested by remember { mutableStateOf(false) }

    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        photoRequested = true
        photoGranted = hasPhotoPermission(context)
    }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        notifRequested = true
        notifGranted = hasNotificationPermission(context)
    }

    // 由系統設定返回時（ON_RESUME）重新檢查狀態，與設定頁做法一致
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                photoGranted = hasPhotoPermission(context)
                notifGranted = hasNotificationPermission(context)
                usageGranted = ForegroundAppResolver.hasUsageAccess(context)
                batteryUnrestricted = isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val downloadState by MediaPipeAnalyzer.downloadState.collectAsStateWithLifecycle()
    var modelReady by remember { mutableStateOf(MediaPipeAnalyzer.isReady(context)) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var downloadCancelled by remember { mutableStateOf(false) }
    LaunchedEffect(downloadState) { modelReady = MediaPipeAnalyzer.isReady(context) }
    val downloading = downloadState as? MediaPipeAnalyzer.DownloadState.Downloading

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp)) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(
                    16.dp,
                    Alignment.CenterVertically
                )
            ) {
                when (step) {
                    STEP_WELCOME -> WelcomeStep()
                    STEP_PHOTO -> PhotoPermissionStep(
                        granted = photoGranted,
                        requested = photoRequested,
                        onRequest = { photoLauncher.launch(photoPermissionName()) },
                        onOpenSettings = { openAppSettings(context) }
                    )
                    STEP_NOTIFICATION -> NotificationPermissionStep(
                        granted = notifGranted,
                        requested = notifRequested,
                        onRequest = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        onOpenSettings = { openAppSettings(context) }
                    )
                    STEP_USAGE -> UsageAccessStep(
                        granted = usageGranted,
                        onOpen = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                            }
                        }
                    )
                    STEP_BATTERY -> BatteryStep(
                        unrestricted = batteryUnrestricted,
                        onOpen = {
                            val opened = runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                        data = Uri.parse("package:" + context.packageName)
                                    }
                                )
                            }.isSuccess
                            if (!opened) openAppSettings(context)
                        }
                    )
                    STEP_MODEL -> ModelDownloadStep(
                        ready = modelReady,
                        downloading = if (downloadCancelled) null else downloading,
                        errorMessage = if (downloadCancelled) {
                            null
                        } else {
                            (downloadState as? MediaPipeAnalyzer.DownloadState.Error)?.message
                        },
                        onDownload = {
                            downloadCancelled = false
                            downloadJob = scope.launch {
                                runCatching { MediaPipeAnalyzer.download(context) }
                            }
                        },
                        onCancelDownload = {
                            downloadJob?.cancel()
                            downloadJob = null
                            downloadCancelled = true
                        },
                        onUseCloud = {
                            Prefs(context).cloudEnabled = true
                            step += 1
                        }
                    )
                    STEP_QUICK_CAPTURE -> QuickCaptureStep()
                    else -> DoneStep()
                }
            }

            Spacer(Modifier.height(24.dp))
            StepDots(step)
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step > STEP_WELCOME) {
                    TextButton(onClick = { step -= 1 }) { Text("上一步") }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (step in STEP_PHOTO..STEP_MODEL) {
                        TextButton(onClick = { step += 1 }) {
                            Text(if (step == STEP_MODEL) "稍後再說" else "跳過")
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        if (step == STEP_DONE) {
                            if (hasPhotoPermission(context)) {
                                Prefs(context).screenshotWatch = true
                                ScreenshotJobService.schedule(context)
                            }
                            onFinish()
                        } else {
                            step += 1
                        }
                    }) {
                        Text(if (step == STEP_DONE) "開始使用" else "下一步")
                    }
                }
            }
        }
    }
}

@Composable
private fun StepHeader(icon: ImageVector, title: String, body: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(72.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(36.dp)
            )
        }
    }
    Text(title, style = MaterialTheme.typography.headlineSmall)
    Text(
        body,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun StatusText(
    granted: Boolean,
    grantedLabel: String = "已授權",
    deniedLabel: String = "未授權"
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = CircleShape,
            color = if (granted) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (granted) Icons.Filled.Check else Icons.Outlined.Info,
                    contentDescription = null,
                    tint = if (granted) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            if (granted) grantedLabel else deniedLabel,
            style = MaterialTheme.typography.labelLarge,
            color = if (granted) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StepDots(current: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(ONBOARDING_TOTAL_STEPS) { index ->
            Box(
                modifier = Modifier
                    .size(width = if (index == current) 24.dp else 8.dp, height = 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (index == current) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    )
            )
        }
    }
}

@Composable
private fun WelcomeStep() {
    StepHeader(
        icon = Icons.Filled.AutoAwesome,
        title = "歡迎使用鴿子記憶倉",
        body = "截圖後自動整理成可搜尋的記憶。"
    )
    Text(
        "以下步驟會協助你完成首次設定，包括權限與本地 AI 模型，只需幾分鐘。",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun PhotoPermissionStep(
    granted: Boolean,
    requested: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit
) {
    StepHeader(
        icon = Icons.Filled.PhotoLibrary,
        title = "讀取相片權限",
        body = "需要讀取截圖才能擷取。App 只會處理相簿中的截圖，其他相片不會被讀取。"
    )
    StatusText(granted)
    if (granted) {
        Text(
            "權限已開啟，可以按「下一步」繼續。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) {
            Text("允許讀取相片")
        }
        if (requested) {
            Spacer(Modifier.height(8.dp))
            Text(
                "如系統不再顯示授權視窗，表示已被永久拒絕，請到系統設定手動開啟。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                Text("開啟應用程式設定")
            }
        }
    }
}

@Composable
private fun NotificationPermissionStep(
    granted: Boolean,
    requested: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit
) {
    StepHeader(
        icon = Icons.Filled.Notifications,
        title = "通知權限",
        body = "擷取後會透過通知詢問你是否要分析。若沒有通知，便無法即時提示你分析截圖。"
    )
    StatusText(granted)
    if (granted) {
        Text(
            "權限已開啟，可以按「下一步」繼續。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) {
            Text("允許通知")
        }
        if (requested) {
            Spacer(Modifier.height(8.dp))
            Text(
                "如系統不再顯示授權視窗，表示已被永久拒絕，請到系統設定手動開啟。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                Text("開啟應用程式設定")
            }
        }
    }
}

@Composable
private fun UsageAccessStep(granted: Boolean, onOpen: () -> Unit) {
    StepHeader(
        icon = Icons.Filled.Language,
        title = "使用情況存取權",
        body = "用來標示截圖來自哪個 App（可選）。不授權也可正常使用，只是來源標示會留空。"
    )
    StatusText(granted)
    if (granted) {
        Text(
            "權限已開啟，可以按「下一步」繼續。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
            Text("開啟使用情況存取設定")
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "授權後返回此頁，狀態會自動更新。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BatteryStep(unrestricted: Boolean, onOpen: () -> Unit) {
    StepHeader(
        icon = Icons.Filled.BatteryChargingFull,
        title = "電池不受限制",
        body = "背景擷取與分析需要持續執行。將電池用量設為「不受限制」，可避免系統延遲或終止背景工作。"
    )
    StatusText(
        unrestricted,
        grantedLabel = "電池已不受限制",
        deniedLabel = "尚未設為不受限制"
    )
    if (unrestricted) {
        Text(
            "設定已完成，可以按「下一步」繼續。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
            Text("設定電池不受限制")
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "授權後返回此頁，狀態會自動更新。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QuickCaptureStep() {
    val context = LocalContext.current
    StepHeader(
        icon = Icons.Filled.AutoAwesome,
        title = "快速擷取",
        body = "桌面上有「鴿子擷取」圖示，點一下即可擷取畫面並自動分析，無需再點按通知。你也可以將「鴿子擷取」加入快速設定磚，隨時從快捷設定擷取。"
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Button(
            onClick = {
                try {
                    val manager = context.getSystemService(StatusBarManager::class.java)
                    manager?.requestAddTileService(
                        ComponentName(context, QuickCaptureTileService::class.java),
                        "鴿子擷取",
                        AndroidIcon.createWithResource(context, android.R.drawable.ic_menu_camera),
                        ContextCompat.getMainExecutor(context)
                    ) { _ -> }
                } catch (_: Exception) {
                    // 部分裝置不支援由 App 要求加入快速設定磚，仍可手動加入。
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("加入快速設定磚")
        }
    }
}

@Composable
private fun ModelDownloadStep(
    ready: Boolean,
    downloading: MediaPipeAnalyzer.DownloadState.Downloading?,
    errorMessage: String?,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onUseCloud: () -> Unit
) {
    StepHeader(
        icon = Icons.Filled.AutoAwesome,
        title = "下載本地模型",
        body = "AI 分析在本機進行，需要下載 Gemma 4 E2B（約 2.6 GB，建議用 Wi-Fi）。圖片不會離開裝置。"
    )
    when {
        ready -> StatusText(true, grantedLabel = "模型已就緒")
        downloading != null -> {
            Text(
                "下載中 ${downloading.percent}%（${downloading.downloadedMb}/${downloading.totalMb} MB）",
                style = MaterialTheme.typography.bodyMedium
            )
            LinearWavyProgressIndicator(
                progress = { downloading.percent / 100f },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "下載期間請保持 App 在前景，完成後即可使用本機分析。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = onCancelDownload, modifier = Modifier.fillMaxWidth()) {
                Text("取消")
            }
        }
        else -> {
            if (errorMessage != null) {
                Text(
                    "下載失敗：$errorMessage",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Button(onClick = onDownload, modifier = Modifier.fillMaxWidth()) {
                Text("下載本地模型")
            }
            OutlinedButton(onClick = onUseCloud, modifier = Modifier.fillMaxWidth()) {
                Text("啟用雲端 AI（稍後設定 Key）")
            }
            Text(
                "此選項只會啟用雲端 AI，不代表設定已完成。截圖會上傳至 OpenCode Go 分析；請在「設定 → 分析」填入 API Key 後才能使用。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "可以先按「稍後再說」，之後在設定頁下載。未下載模型時只會提供基本整理。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DoneStep() {
    StepHeader(
        icon = Icons.Filled.Check,
        title = "設定完成",
        body = "之後每次截圖，都會經以下流程存入記憶倉。"
    )
    HowToRow("1", "截圖")
    HowToRow("2", "點通知的「分析」，或用快速擷取自動分析")
    HowToRow("3", "自動存入，可搜尋")
}

@Composable
private fun HowToRow(number: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    number,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

fun photoPermissionName(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

fun hasPhotoPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, photoPermissionName()) ==
        PackageManager.PERMISSION_GRANTED

private fun hasNotificationPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

private fun isIgnoringBatteryOptimizations(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName) == true

private fun openAppSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + context.packageName)
            )
        )
    }
}
