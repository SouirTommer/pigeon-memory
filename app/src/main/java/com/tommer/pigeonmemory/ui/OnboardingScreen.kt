@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.tommer.pigeonmemory.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import com.tommer.pigeonmemory.capture.ForegroundAppResolver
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

    BackHandler(enabled = step > STEP_WELCOME) {
        step -= 1
    }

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
    val activeDownloading = if (downloadCancelled) null else downloading
    val scrollState = rememberScrollState()
    LaunchedEffect(step) {
        scrollState.scrollTo(0)
    }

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
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(
                    16.dp,
                    Alignment.CenterVertically
                )
            ) {
                when (step) {
                    STEP_WELCOME -> WelcomeStep()
                    STEP_PHOTO -> RuntimePermissionStep(
                        icon = Icons.Filled.PhotoLibrary,
                        title = stringResource(R.string.onboarding_photo_title),
                        body = stringResource(R.string.onboarding_photo_body),
                        requestLabel = stringResource(R.string.onboarding_photo_request),
                        granted = photoGranted,
                        requested = photoRequested,
                        partial = photoPartial,
                        partialGuidance = stringResource(R.string.onboarding_photo_partial_guidance),
                        onRequest = { photoLauncher.launch(photoPermissionName()) },
                        onOpenSettings = { openAppSettings(context) }
                    )
                    STEP_NOTIFICATION -> RuntimePermissionStep(
                        icon = Icons.Filled.Notifications,
                        title = stringResource(R.string.onboarding_notification_title),
                        body = stringResource(R.string.onboarding_notification_body),
                        requestLabel = stringResource(R.string.onboarding_notification_request),
                        granted = notifGranted,
                        requested = notifRequested,
                        onRequest = {
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                                isPermissionGranted(context, Manifest.permission.POST_NOTIFICATIONS)
                            ) {
                                openAppSettings(context)
                            } else {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onOpenSettings = { openAppSettings(context) }
                    )
                    STEP_USAGE -> SystemSettingsStep(
                        icon = Icons.Filled.Language,
                        title = stringResource(R.string.onboarding_usage_title),
                        body = stringResource(R.string.onboarding_usage_body),
                        granted = usageGranted,
                        openLabel = stringResource(R.string.onboarding_usage_open),
                        onOpen = { openUsageAccessSettings(context) }
                    )
                    STEP_BATTERY -> SystemSettingsStep(
                        icon = Icons.Filled.BatteryChargingFull,
                        title = stringResource(R.string.onboarding_battery_title),
                        body = stringResource(R.string.onboarding_battery_body),
                        granted = batteryUnrestricted,
                        openLabel = stringResource(R.string.onboarding_battery_open),
                        grantedLabel = stringResource(R.string.onboarding_battery_granted),
                        deniedLabel = stringResource(R.string.onboarding_battery_denied),
                        grantedMessage = stringResource(R.string.onboarding_battery_granted_message),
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
                        downloading = activeDownloading,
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
                    TextButton(onClick = { step -= 1 }) { Text(stringResource(R.string.onboarding_action_previous)) }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                val isRequirementStep = step in STEP_PHOTO..STEP_MODEL
                val currentStepSatisfied = when (step) {
                    STEP_PHOTO -> photoGranted
                    STEP_NOTIFICATION -> notifGranted
                    STEP_USAGE -> usageGranted
                    STEP_BATTERY -> batteryUnrestricted
                    STEP_MODEL -> modelReady
                    else -> true
                }
                if (isRequirementStep && !currentStepSatisfied) {
                    val skipLabel = when {
                        step == STEP_MODEL && activeDownloading != null ->
                            stringResource(R.string.onboarding_action_continue_in_background)
                        step == STEP_MODEL ->
                            stringResource(R.string.onboarding_action_later)
                        else ->
                            stringResource(R.string.onboarding_action_skip)
                    }
                    TextButton(onClick = { step += 1 }) {
                        Text(skipLabel)
                    }
                } else {
                    Button(onClick = {
                        if (step == STEP_DONE) {
                            val prefs = Prefs(context)
                            if (!prefs.onboardingDone && hasPhotoPermission(context)) {
                                prefs.screenshotWatch = true
                                ScreenshotJobService.scheduleAsync(context)
                            }
                            onFinish()
                        } else {
                            step += 1
                        }
                    }) {
                        Text(
                            stringResource(
                                if (step == STEP_DONE) R.string.onboarding_action_get_started
                                else R.string.onboarding_action_next
                            )
                        )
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
    grantedLabel: String = stringResource(R.string.onboarding_status_granted),
    deniedLabel: String = stringResource(R.string.onboarding_status_denied)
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
        title = stringResource(R.string.onboarding_welcome_title),
        body = stringResource(R.string.onboarding_welcome_body)
    )
    Text(
        stringResource(R.string.onboarding_welcome_subtitle),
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
    partialLabel: String = stringResource(R.string.onboarding_status_partial),
    partialGuidance: String = ""
) {
    StepHeader(icon = icon, title = title, body = body)
    StatusText(
        granted = granted,
        deniedLabel = if (partial) partialLabel else stringResource(R.string.onboarding_status_denied)
    )
    if (granted) {
        Text(
            stringResource(R.string.onboarding_permission_granted_message),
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
            Text(stringResource(R.string.onboarding_open_app_settings))
        }
    } else {
        Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) {
            Text(requestLabel)
        }
        if (requested) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.onboarding_permission_permanently_denied),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.onboarding_open_app_settings))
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
    grantedLabel: String = stringResource(R.string.onboarding_status_granted),
    deniedLabel: String = stringResource(R.string.onboarding_status_denied),
    grantedMessage: String = stringResource(R.string.onboarding_permission_granted_message)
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
            stringResource(R.string.onboarding_return_auto_update),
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
        title = stringResource(R.string.onboarding_quick_capture_title),
        body = stringResource(R.string.onboarding_quick_capture_body)
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Button(
            onClick = { requestAddQuickCaptureTile(context) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.onboarding_add_qs_tile))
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
        title = stringResource(R.string.onboarding_model_download),
        body = stringResource(R.string.onboarding_model_body)
    )
    when {
        ready -> StatusText(true, grantedLabel = stringResource(R.string.onboarding_model_ready))
        downloading != null -> {
            Text(
                stringResource(
                    R.string.onboarding_model_downloading,
                    downloading.percent,
                    downloading.downloadedMb,
                    downloading.totalMb
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            LinearWavyProgressIndicator(
                progress = { downloading.percent / 100f },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                stringResource(R.string.onboarding_model_downloading_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = onCancelDownload, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.common_cancel))
            }
        }
        else -> {
            if (errorMessage != null) {
                Text(
                    stringResource(R.string.onboarding_model_download_failed, errorMessage),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Button(onClick = onDownload, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.onboarding_model_download))
            }
            OutlinedButton(onClick = onUseCloud, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.onboarding_model_use_cloud))
            }
            Text(
                stringResource(R.string.onboarding_model_cloud_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(R.string.onboarding_model_later_note),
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
        title = stringResource(R.string.onboarding_done_title),
        body = stringResource(R.string.onboarding_done_body)
    )
    HowToRow("1", stringResource(R.string.onboarding_done_step_1))
    HowToRow("2", stringResource(R.string.onboarding_done_step_2))
    HowToRow("3", stringResource(R.string.onboarding_done_step_3))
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
