@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.tommer.pigeonmemory.ui

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon as AndroidIcon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.foundation.layout.systemBarsPadding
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import com.tommer.pigeonmemory.capture.ForegroundAppResolver
import com.tommer.pigeonmemory.capture.QuickCaptureTileService
import com.tommer.pigeonmemory.capture.ScreenshotJobService
import com.tommer.pigeonmemory.util.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    var step by rememberSaveable { mutableStateOf(STEP_WELCOME) }

    var photoGranted by remember { mutableStateOf(hasPhotoPermission(context)) }
    var photoPartial by remember { mutableStateOf(hasPartialPhotoPermission(context)) }
    var notifGranted by remember { mutableStateOf(isNotificationPermissionGranted(context)) }
    var usageGranted by remember { mutableStateOf(ForegroundAppResolver.hasUsageAccess(context)) }
    var batteryUnrestricted by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    var photoRequested by remember { mutableStateOf(false) }
    var notifRequested by remember { mutableStateOf(false) }

    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        photoRequested = true
        photoGranted = hasPhotoPermission(context)
        photoPartial = hasPartialPhotoPermission(context)
    }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        notifRequested = true
        notifGranted = isNotificationPermissionGranted(context)
    }

    // 由系統設定返回時（ON_RESUME）重新檢查狀態，與設定頁做法一致
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                photoGranted = hasPhotoPermission(context)
                photoPartial = hasPartialPhotoPermission(context)
                notifGranted = isNotificationPermissionGranted(context)
                usageGranted = ForegroundAppResolver.hasUsageAccess(context)
                batteryUnrestricted = isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val downloadState by MediaPipeAnalyzer.downloadState.collectAsStateWithLifecycle()
    var modelReady by remember { mutableStateOf(MediaPipeAnalyzer.isReady(context)) }
    var downloadCancelled by remember { mutableStateOf(false) }
    LaunchedEffect(downloadState) {
        if (downloadState !is MediaPipeAnalyzer.DownloadState.Downloading) {
            modelReady = withContext(Dispatchers.IO) {
                MediaPipeAnalyzer.isReady(context)
            }
        }
    }
    val downloading = downloadState as? MediaPipeAnalyzer.DownloadState.Downloading

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp)
        ) {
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
                    STEP_PHOTO -> RuntimePermissionStep(
                        icon = Icons.Filled.PhotoLibrary,
                        title = "讀取相片權限",
                        body = "需要讀取截圖才能擷取。App 只會處理相簿中的截圖，其他相片不會被讀取。",
                        requestLabel = "允許讀取相片",
                        granted = photoGranted,
                        requested = photoRequested,
                        partial = photoPartial,
                        partialGuidance = "目前已授予部分相片存取權。截圖監聽需要完整相片權限才能讀取新產生的截圖，請前往應用程式設定改選「一律全部允許」。",
                        onRequest = { photoLauncher.launch(photoPermissionName()) },
                        onOpenSettings = { openAppSettings(context) }
                    )
                    STEP_NOTIFICATION -> RuntimePermissionStep(
                        icon = Icons.Filled.Notifications,
                        title = "通知權限",
                        body = "擷取後會透過通知詢問你是否要分析。若沒有通知，便無法即時提示你分析截圖。",
                        requestLabel = "允許通知",
                        granted = notifGranted,
                        requested = notifRequested,
                        onRequest = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        onOpenSettings = { openAppSettings(context) }
                    )
                    STEP_USAGE -> SystemSettingsStep(
                        icon = Icons.Filled.Language,
                        title = "使用情況存取權",
                        body = "用來標示截圖來自哪個 App（可選）。不授權也可正常使用，只是來源標示會留空。",
                        granted = usageGranted,
                        openLabel = "開啟使用情況存取設定",
                        onOpen = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                            }
                        }
                    )
                    STEP_BATTERY -> SystemSettingsStep(
                        icon = Icons.Filled.BatteryChargingFull,
                        title = "電池不受限制",
                        body = "背景擷取與分析需要持續執行。將電池用量設為「不受限制」，可避免系統延遲或終止背景工作。",
                        granted = batteryUnrestricted,
                        openLabel = "設定電池不受限制",
                        grantedLabel = "電池已不受限制",
                        deniedLabel = "尚未設為不受限制",
                        grantedMessage = "設定已完成，可以按「下一步」繼續。",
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
                            MediaPipeAnalyzer.startDownload(context)
                        },
                        onCancelDownload = {
                            MediaPipeAnalyzer.cancelDownload()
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
                            val prefs = Prefs(context)
                            if (!prefs.onboardingDone && hasPhotoPermission(context)) {
                                prefs.screenshotWatch = true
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
private fun RuntimePermissionStep(
    icon: ImageVector,
    title: String,
    body: String,
    requestLabel: String,
    granted: Boolean,
    requested: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    partial: Boolean = false,
    partialLabel: String = "僅部分授權",
    partialGuidance: String = ""
) {
    StepHeader(icon = icon, title = title, body = body)
    StatusText(
        granted = granted,
        deniedLabel = if (partial) partialLabel else "未授權"
    )
    if (granted) {
        Text(
            "權限已開啟，可以按「下一步」繼續。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else if (partial) {
        Text(
            partialGuidance,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
            Text("開啟應用程式設定")
        }
    } else {
        Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) {
            Text(requestLabel)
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
private fun SystemSettingsStep(
    icon: ImageVector,
    title: String,
    body: String,
    granted: Boolean,
    openLabel: String,
    onOpen: () -> Unit,
    grantedLabel: String = "已授權",
    deniedLabel: String = "未授權",
    grantedMessage: String = "權限已開啟，可以按「下一步」繼續。"
) {
    StepHeader(icon = icon, title = title, body = body)
    StatusText(
        granted,
        grantedLabel = grantedLabel,
        deniedLabel = deniedLabel
    )
    if (granted) {
        Text(
            grantedMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
            Text(openLabel)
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
                    if (manager == null) {
                        Toast.makeText(context, "加入快速設定磚失敗，請從系統快速設定手動加入", Toast.LENGTH_SHORT).show()
                    } else {
                        manager.requestAddTileService(
                            ComponentName(context, QuickCaptureTileService::class.java),
                            "鴿子擷取",
                            AndroidIcon.createWithResource(context, R.drawable.ic_tile_dove),
                            ContextCompat.getMainExecutor(context)
                        ) { resultCode ->
                            val message = when (resultCode) {
                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "已加入快速設定磚"
                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "快速設定磚已存在"
                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> null
                                else -> "加入快速設定磚失敗，請從系統快速設定手動加入"
                            }
                            if (message != null) {
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                } catch (_: Exception) {
                    // 部分裝置不支援由 App 要求加入快速設定磚，仍可手動加入。
                    Toast.makeText(context, "此裝置不支援自動加入，請從系統快速設定手動加入", Toast.LENGTH_SHORT).show()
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
                "此選項只會啟用雲端 AI，不代表設定已完成。截圖會上傳至你選擇的雲端供應商分析；請在「設定 → 分析」選擇供應商並填入 API Key 後才能使用。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "可以先按「稍後再說」，之後在設定頁下載。未下載模型且未設定雲端 AI 時，只會先存入標題，之後可重新分析。",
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
