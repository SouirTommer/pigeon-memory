@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.tommer.pigeonmemory.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tommer.pigeonmemory.BuildConfig
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.analysis.AnalysisLanguage
import com.tommer.pigeonmemory.analysis.CloudAnalyzer
import com.tommer.pigeonmemory.analysis.CloudProvider
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import kotlinx.coroutines.launch
import com.tommer.pigeonmemory.capture.ForegroundAppResolver
import com.tommer.pigeonmemory.capture.LiveUpdateManager
import com.tommer.pigeonmemory.capture.ScreenshotJobService
import com.tommer.pigeonmemory.data.BackupManager
import com.tommer.pigeonmemory.util.APP_LANGUAGE_EN
import com.tommer.pigeonmemory.util.APP_LANGUAGE_ZH
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.localizedContext
import com.tommer.pigeonmemory.widget.MemoryWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    useDynamicColor: Boolean,
    onUseDynamicColorChange: (Boolean) -> Unit,
    accentColor: String,
    onAccentColorChange: (String) -> Unit,
    onOpenOnboarding: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var watch by remember { mutableStateOf(prefs.screenshotWatch) }
    var analysisLanguage by remember { mutableStateOf(prefs.analysisLanguage) }
    var appLanguage by remember { mutableStateOf(prefs.appLanguage) }
    var localModelUseGpu by remember { mutableStateOf(prefs.localModelUseGpu) }
    var cloudEnabled by remember { mutableStateOf(prefs.cloudEnabled) }
    var cloudProvider by remember { mutableStateOf(prefs.cloudProvider) }
    var cloudKey by remember { mutableStateOf(prefs.cloudKey(cloudProvider)) }
    var cloudModel by remember { mutableStateOf(prefs.cloudModel(cloudProvider)) }
    var cloudTesting by remember { mutableStateOf(false) }
    var cloudTestResult by remember { mutableStateOf<String?>(null) }
    var cloudTestJob by remember { mutableStateOf<Job?>(null) }
    var cloudTestGeneration by remember { mutableStateOf(0) }
    var pickupNotification by remember { mutableStateOf(prefs.pickupNotificationEnabled) }
    var autoAnalyze by remember { mutableStateOf(prefs.autoAnalyze) }
    var captureDelayMs by remember { mutableStateOf(prefs.captureDelayMs) }
    var autoDeleteOnPickup by remember { mutableStateOf(prefs.autoDeleteOnPickup) }
    var analysisLogEnabled by remember { mutableStateOf(prefs.analysisLogEnabled) }
    var showGuide by remember { mutableStateOf(false) }
    var showAnalysisLog by remember { mutableStateOf(false) }
    var showAccentDialog by remember { mutableStateOf(false) }
    var themeMenuExpanded by remember { mutableStateOf(false) }
    val currentAccent = AccentOptions.firstOrNull { it.key == accentColor }
        ?: AccentOptions.first()
    val themeModeOptions = listOf(
        "system" to stringResource(R.string.settings_theme_mode_system),
        "light" to stringResource(R.string.settings_theme_mode_light),
        "dark" to stringResource(R.string.settings_theme_mode_dark)
    )
    val currentThemeModeLabel = themeModeOptions.firstOrNull { it.first == themeMode }?.second
        ?: themeModeOptions.first().second
    val settingsScope = rememberCoroutineScope()
    val guideRotation by animateFloatAsState(
        targetValue = if (showGuide) 180f else 0f,
        label = "guideRotation"
    )

    val activity = remember(context) { context.findActivity() }
    val vmStoreOwner = (activity as? ViewModelStoreOwner)
        ?: checkNotNull(LocalViewModelStoreOwner.current)
    val vm: MemoryViewModel = viewModel(viewModelStoreOwner = vmStoreOwner)
    DisposableEffect(vm) {
        vm.attachSettingsOriginalsObserver()
        onDispose { vm.detachSettingsOriginalsObserver() }
    }
    val showOriginalCleanupPrompt by vm.showOriginalCleanupPrompt.collectAsStateWithLifecycle()
    val ingestedOriginals by vm.ingestedOriginals.collectAsStateWithLifecycle()
    val originalCount = remember(ingestedOriginals) {
        ingestedOriginals.distinctBy { it.uri }.size
    }
    val launchOriginalsCleanup = rememberOriginalsCleanupLauncher(vm)
    val backupOperation by vm.backupOperation.collectAsStateWithLifecycle()
    val backupBusy = backupOperation != null
    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            vm.exportBackup(uri)
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.importBackup(uri)
        }
    }
    val launchExportBackup: () -> Unit = {
        if (!backupBusy) {
            try {
                exportBackupLauncher.launch(BackupManager.suggestedBackupFilename())
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(
                    context,
                    context.getString(R.string.settings_error_no_file_manager),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    val launchImportBackup: () -> Unit = {
        if (!backupBusy) {
            try {
                importBackupLauncher.launch(
                    arrayOf(
                        "application/zip",
                        "application/x-zip-compressed",
                        "application/octet-stream"
                    )
                )
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(
                    context,
                    context.getString(R.string.settings_error_no_file_manager),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    var photoGranted by remember {
        mutableStateOf(hasPhotoPermission(context))
    }
    var partialPhotoGranted by remember {
        mutableStateOf(hasPartialPhotoPermission(context))
    }
    var notifGranted by remember {
        mutableStateOf(isNotificationPermissionGranted(context))
    }
    var photoHadRationale by remember { mutableStateOf(false) }
    var photoRequested by remember { mutableStateOf(false) }
    var notifHadRationale by remember { mutableStateOf(false) }
    var notifRequested by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        notifRequested = true
        notifGranted = isNotificationPermissionGranted(context)
        if (!notifGranted && !notifHadRationale && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(
                activity, Manifest.permission.POST_NOTIFICATIONS
            )
        ) {
            openAppSettings(context)
        }
    }
    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        photoRequested = true
        photoGranted = hasPhotoPermission(context)
        partialPhotoGranted = hasPartialPhotoPermission(context)
        if (!photoGranted && !partialPhotoGranted && !photoHadRationale && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(
                activity, photoPermissionName()
            )
        ) {
            openAppSettings(context)
        }
    }

    // 使用情況存取權與電池設定狀態：每次返回前景（ON_RESUME）重新檢查
    val lifecycleOwner = LocalLifecycleOwner.current
    var usageAccess by remember { mutableStateOf(ForegroundAppResolver.hasUsageAccess(context)) }
    var batteryUnrestricted by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    var delaySec by remember { mutableStateOf(prefs.lastTriggerDelaySec) }
    DisposableEffect(lifecycleOwner) {
        var hasPaused = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> hasPaused = true
                Lifecycle.Event.ON_RESUME -> {
                    usageAccess = ForegroundAppResolver.hasUsageAccess(context)
                    batteryUnrestricted = isIgnoringBatteryOptimizations(context)
                    photoGranted = hasPhotoPermission(context)
                    partialPhotoGranted = hasPartialPhotoPermission(context)
                    notifGranted = isNotificationPermissionGranted(context)
                    delaySec = prefs.lastTriggerDelaySec
                    if (hasPaused) {
                        hasPaused = false
                        vm.refreshIngestedOriginals()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showAnalysisLog) {
        AnalysisLogDialog(
            loggingEnabled = analysisLogEnabled,
            onDismiss = { showAnalysisLog = false }
        )
    }

    if (showAccentDialog) {
        AlertDialog(
            onDismissRequest = { showAccentDialog = false },
            title = { Text(stringResource(R.string.settings_accent_color)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    AccentOptions.chunked(4).forEach { rowOptions ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            rowOptions.forEach { option ->
                                val selected = option.key == currentAccent.key
                                val optionName = accentOptionLabel(option)
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            onAccentColorChange(option.key)
                                            onUseDynamicColorChange(false)
                                            showAccentDialog = false
                                        }
                                        .semantics(mergeDescendants = true) {
                                            contentDescription = optionName
                                            this.selected = option.key == currentAccent.key
                                            role = Role.Button
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .border(
                                                width = if (selected) 3.dp else 0.dp,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    Color.Transparent
                                                },
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .background(option.swatch, CircleShape)
                                        )
                                        if (selected) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = optionName,
                                                tint = if (option.key == "yellow" || option.key == "orange") {
                                                    Color(0xFF3B2F00)
                                                } else {
                                                    Color.White
                                                },
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAccentDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }

            // 擷取
            item {
                SettingsSection(stringResource(R.string.settings_section_capture)) {
                    ListItem(
                        headlineContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    stringResource(R.string.settings_quick_capture_delay),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(stringResource(R.string.settings_capture_delay_ms_value, captureDelayMs))
                            }
                        },
                        supportingContent = {
                            Slider(
                                value = captureDelayMs.toFloat(),
                                onValueChange = { value ->
                                    captureDelayMs = value.roundToInt()
                                },
                                onValueChangeFinished = {
                                    prefs.captureDelayMs = captureDelayMs
                                },
                                valueRange = 0f..1000f,
                                steps = 9
                            )
                        }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.settings_add_qs_tile)) },
                            supportingContent = {
                                Text(stringResource(R.string.settings_add_qs_tile_desc))
                            },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            modifier = Modifier.clickable { requestAddQuickCaptureTile(context) }
                        )
                    }
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_screenshot_watch),
                        supporting = stringResource(R.string.settings_screenshot_watch_desc),
                        checked = watch,
                        onCheckedChange = { v ->
                            val wasWatching = watch
                            watch = v
                            prefs.screenshotWatch = v
                            if (v) {
                                ScreenshotJobService.scheduleAsync(context, advanceWatermark = !wasWatching)
                                val hasPhoto = hasPhotoPermission(context)
                                val hasNotif = isNotificationPermissionGranted(context)
                                val missing = buildList {
                                    if (!hasPhoto) {
                                        add(
                                            context.getString(
                                                if (hasPartialPhotoPermission(context)) {
                                                    R.string.settings_perm_name_all_photos
                                                } else {
                                                    R.string.settings_perm_name_photos
                                                }
                                            )
                                        )
                                    }
                                    if (!hasNotif) {
                                        add(context.getString(R.string.settings_perm_name_notifications))
                                    }
                                }
                                if (missing.isNotEmpty()) {
                                    val missingText = if (missing.size == 2) {
                                        context.getString(R.string.settings_list_pair, missing[0], missing[1])
                                    } else {
                                        missing.first()
                                    }
                                    Toast.makeText(
                                        context,
                                        context.resources.getQuantityString(
                                            R.plurals.settings_screenshot_watch_missing_perms,
                                            missing.size,
                                            missingText
                                        ),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            } else {
                                ScreenshotJobService.cancel(context)
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_auto_analyze),
                        supporting = stringResource(R.string.settings_auto_analyze_desc),
                        checked = autoAnalyze,
                        onCheckedChange = { v ->
                            autoAnalyze = v
                            prefs.autoAnalyze = v
                        }
                    )
                    val canCleanOriginals = originalCount > 0
                    ListItem(
                        headlineContent = {
                            Text(
                                pluralStringResource(
                                    R.plurals.settings_clean_originals_title,
                                    originalCount,
                                    originalCount
                                ),
                                color = if (canCleanOriginals) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                }
                            )
                        },
                        supportingContent = {
                            Text(
                                stringResource(R.string.settings_clean_originals_desc),
                                color = if (canCleanOriginals) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                }
                            )
                        },
                        trailingContent = {
                            FilledTonalButton(
                                onClick = { launchOriginalsCleanup(ingestedOriginals) },
                                enabled = canCleanOriginals
                            ) {
                                Text(stringResource(R.string.settings_clean_action))
                            }
                        },
                        modifier = if (canCleanOriginals) {
                            Modifier.clickable { launchOriginalsCleanup(ingestedOriginals) }
                        } else {
                            Modifier
                        }
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_show_cleanup_prompt),
                        supporting = stringResource(R.string.settings_show_cleanup_prompt_desc),
                        checked = showOriginalCleanupPrompt,
                        onCheckedChange = { v ->
                            vm.setShowOriginalCleanupPrompt(v)
                        }
                    )
                }
            }

            // 分析
            item {
                SettingsSection(stringResource(R.string.settings_section_analysis)) {
                    SettingsSwitchRow(
                        icon = Icons.Filled.AutoAwesome,
                        title = stringResource(R.string.settings_cloud_ai_title, cloudProvider.displayName),
                        checked = cloudEnabled,
                        onCheckedChange = { v ->
                            cloudEnabled = v
                            prefs.cloudEnabled = v
                            if (!v) cloudTestResult = null
                        }
                    )
                    if (cloudEnabled) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            CloudProvider.entries.forEach { provider ->
                                FilterChip(
                                    selected = cloudProvider == provider,
                                    onClick = {
                                        cloudProvider = provider
                                        prefs.cloudProvider = provider
                                        cloudKey = prefs.cloudKey(provider)
                                        cloudModel = prefs.cloudModel(provider)
                                        cloudTestResult = null
                                        cloudTestJob?.cancel()
                                        cloudTestJob = null
                                        cloudTestGeneration++
                                        cloudTesting = false
                                    },
                                    label = { Text(provider.displayName) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = cloudKey,
                            onValueChange = {
                                cloudKey = it
                                prefs.setCloudKey(cloudProvider, it)
                                cloudTestResult = null
                                cloudTestJob?.cancel()
                                cloudTestJob = null
                                cloudTestGeneration++
                                cloudTesting = false
                            },
                            label = { Text(stringResource(R.string.settings_cloud_api_key_label, cloudProvider.displayName)) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        OutlinedTextField(
                            value = cloudModel,
                            onValueChange = {
                                cloudModel = it
                                prefs.setCloudModel(cloudProvider, it)
                                cloudTestResult = null
                                cloudTestJob?.cancel()
                                cloudTestJob = null
                                cloudTestGeneration++
                                cloudTesting = false
                            },
                            label = { Text(stringResource(R.string.settings_cloud_model_name)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    cloudTestJob?.cancel()
                                    val gen = ++cloudTestGeneration
                                    val targetProvider = cloudProvider
                                    val targetKey = cloudKey
                                    val targetModel = cloudModel
                                    cloudTestJob = settingsScope.launch {
                                        cloudTesting = true
                                        cloudTestResult = null
                                        try {
                                            val result = CloudAnalyzer.testConnection(
                                                targetProvider,
                                                targetKey,
                                                targetModel
                                            )
                                            if (gen == cloudTestGeneration &&
                                                cloudProvider == targetProvider &&
                                                cloudKey == targetKey &&
                                                cloudModel == targetModel
                                            ) {
                                                cloudTestResult = result
                                            }
                                        } finally {
                                            if (gen == cloudTestGeneration) cloudTesting = false
                                        }
                                    }
                                },
                                enabled = !cloudTesting && cloudKey.isNotBlank()
                            ) {
                                Text(
                                    stringResource(
                                        if (cloudTesting) R.string.settings_cloud_testing
                                        else R.string.settings_cloud_test_connection
                                    )
                                )
                            }
                        }
                        cloudTestResult?.let { result ->
                            Text(
                                result,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            stringResource(R.string.settings_cloud_privacy_note, cloudProvider.displayName),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(
                                start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp
                            )
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    val mpState by MediaPipeAnalyzer.downloadState.collectAsStateWithLifecycle()
                    var mpReady by remember { mutableStateOf(MediaPipeAnalyzer.isReady(context)) }
                    var modelSizeMb by remember { mutableStateOf(MediaPipeAnalyzer.modelSizeMb(context)) }
                    var deletingModel by remember { mutableStateOf(false) }
                    var showDeleteModelDialog by remember { mutableStateOf(false) }
                    LaunchedEffect(mpState) {
                        if (mpState !is MediaPipeAnalyzer.DownloadState.Downloading) {
                            val (ready, sizeMb) = withContext(Dispatchers.IO) {
                                MediaPipeAnalyzer.isReady(context) to MediaPipeAnalyzer.modelSizeMb(context)
                            }
                            mpReady = ready
                            modelSizeMb = sizeMb
                        }
                    }
                    if (showDeleteModelDialog) {
                        AlertDialog(
                            onDismissRequest = { showDeleteModelDialog = false },
                            title = {
                                Text(
                                    stringResource(
                                        if (mpReady) R.string.settings_delete_local_model_title
                                        else R.string.settings_delete_temp_download_title
                                    )
                                )
                            },
                            text = {
                                Text(
                                    stringResource(
                                        if (mpReady) R.string.settings_delete_local_model_confirm
                                        else R.string.settings_delete_temp_download_confirm,
                                        modelSizeMb
                                    )
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    showDeleteModelDialog = false
                                    deletingModel = true
                                    val appContext = context.applicationContext
                                    settingsScope.launch {
                                        val (deleted, ready, sizeMb) = withContext(Dispatchers.IO) {
                                            val ok = try {
                                                MediaPipeAnalyzer.deleteModel(appContext)
                                            } catch (_: Exception) {
                                                // 刪除過程發生例外仍重查檔案狀態
                                                true
                                            }
                                            Triple(
                                                ok,
                                                MediaPipeAnalyzer.isReady(appContext),
                                                MediaPipeAnalyzer.modelSizeMb(appContext)
                                            )
                                        }
                                        if (!deleted) {
                                            Toast.makeText(
                                                appContext,
                                                localizedContext(appContext).getString(R.string.settings_delete_model_busy),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        mpReady = ready
                                        modelSizeMb = sizeMb
                                        deletingModel = false
                                    }
                                }) { Text(stringResource(R.string.common_delete)) }
                            },
                            dismissButton = {
                                TextButton(onClick = { showDeleteModelDialog = false }) {
                                    Text(stringResource(R.string.common_cancel))
                                }
                            }
                        )
                    }
                    val mpStatus = when (val st = mpState) {
                        is MediaPipeAnalyzer.DownloadState.Downloading ->
                            stringResource(
                                R.string.settings_local_model_downloading,
                                st.percent,
                                st.downloadedMb,
                                st.totalMb
                            )
                        is MediaPipeAnalyzer.DownloadState.Error ->
                            stringResource(R.string.settings_local_model_download_failed, st.message)
                        else -> if (mpReady) stringResource(R.string.settings_local_model_ready)
                                else if (modelSizeMb > 0) stringResource(R.string.settings_local_model_incomplete, modelSizeMb)
                                else stringResource(R.string.settings_local_model_not_downloaded)
                    }
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.AutoAwesome) },
                        headlineContent = { Text(stringResource(R.string.settings_local_model_title)) },
                        supportingContent = { Text(mpStatus) }
                    )
                    val downloading = mpState as? MediaPipeAnalyzer.DownloadState.Downloading
                    if (downloading != null) {
                        LinearWavyProgressIndicator(
                            progress = { downloading.percent / 100f },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        if (downloading != null) {
                            OutlinedButton(
                                onClick = { MediaPipeAnalyzer.cancelDownload() }
                            ) { Text(stringResource(R.string.settings_cancel_download)) }
                        } else if (mpReady) {
                            OutlinedButton(
                                onClick = { showDeleteModelDialog = true },
                                enabled = !deletingModel
                            ) {
                                Text(
                                    stringResource(
                                        if (deletingModel) R.string.settings_deleting
                                        else R.string.settings_delete_model
                                    )
                                )
                            }
                        } else if (modelSizeMb > 0) {
                            OutlinedButton(
                                onClick = { showDeleteModelDialog = true },
                                enabled = !deletingModel
                            ) {
                                Text(
                                    stringResource(
                                        if (deletingModel) R.string.settings_deleting
                                        else R.string.settings_delete_temp_download
                                    )
                                )
                            }
                            FilledTonalButton(
                                onClick = { MediaPipeAnalyzer.startDownload(context) },
                                enabled = !deletingModel
                            ) { Text(stringResource(R.string.settings_resume_download)) }
                        } else {
                            FilledTonalButton(
                                onClick = { MediaPipeAnalyzer.startDownload(context) }
                            ) { Text(stringResource(R.string.settings_download_local_model)) }
                        }
                    }
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_local_model_gpu),
                        supporting = stringResource(R.string.settings_local_model_gpu_desc),
                        checked = localModelUseGpu,
                        onCheckedChange = { v ->
                            localModelUseGpu = v
                            prefs.localModelUseGpu = v
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.Language) },
                        headlineContent = { Text(stringResource(R.string.settings_analysis_language)) },
                        supportingContent = {
                            Text(stringResource(R.string.settings_analysis_language_desc))
                        }
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
                    ) {
                        AnalysisLanguage.entries.forEachIndexed { index, lang ->
                            SegmentedButton(
                                selected = analysisLanguage == lang,
                                onClick = {
                                    analysisLanguage = lang
                                    prefs.analysisLanguage = lang
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = AnalysisLanguage.entries.size
                                ),
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    val appLanguageOptions = listOf(
                        APP_LANGUAGE_ZH to stringResource(R.string.language_name_zh_tw),
                        APP_LANGUAGE_EN to stringResource(R.string.language_name_en)
                    )
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.Language) },
                        headlineContent = { Text(stringResource(R.string.settings_app_language)) },
                        supportingContent = {
                            Text(stringResource(R.string.settings_app_language_desc))
                        }
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
                    ) {
                        appLanguageOptions.forEachIndexed { index, (langCode, label) ->
                            SegmentedButton(
                                selected = appLanguage == langCode,
                                onClick = {
                                    if (appLanguage != langCode) {
                                        appLanguage = langCode
                                        prefs.appLanguage = langCode
                                        MemoryWidgetProvider.updateAll(context)
                                        activity?.recreate()
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = appLanguageOptions.size
                                ),
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            // 通知
            item {
                SettingsSection(stringResource(R.string.settings_section_notifications)) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_pickup_notification),
                        supporting = stringResource(R.string.settings_pickup_notification_desc),
                        checked = pickupNotification,
                        onCheckedChange = { v ->
                            pickupNotification = v
                            prefs.pickupNotificationEnabled = v
                            if (!v) {
                                LiveUpdateManager.dismissPickupCode(context)
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_auto_delete_pickup),
                        supporting = stringResource(R.string.settings_auto_delete_pickup_desc),
                        checked = autoDeleteOnPickup,
                        enabled = pickupNotification,
                        onCheckedChange = { v ->
                            autoDeleteOnPickup = v
                            prefs.autoDeleteOnPickup = v
                        }
                    )
                }
            }

            // 主題
            item {
                SettingsSection(stringResource(R.string.settings_section_theme)) {
                    SettingsRow(
                        icon = Icons.Filled.Palette,
                        title = stringResource(R.string.settings_accent_color),
                        supporting = stringResource(R.string.settings_accent_color_desc),
                        onClick = { showAccentDialog = true },
                        trailing = {
                            Box(
                                modifier = Modifier.size(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .border(
                                            2.dp,
                                            MaterialTheme.colorScheme.outline,
                                            CircleShape
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .background(currentAccent.swatch, CircleShape)
                                )
                            }
                        }
                    )
                    val dynamicColorSupported = Build.VERSION.SDK_INT >= 31
                    SettingsSwitchRow(
                        icon = Icons.Filled.Brush,
                        title = "Material You",
                        supporting = stringResource(
                            if (dynamicColorSupported) R.string.settings_material_you_desc
                            else R.string.settings_material_you_unsupported
                        ),
                        checked = dynamicColorSupported && useDynamicColor,
                        enabled = dynamicColorSupported,
                        onCheckedChange = onUseDynamicColorChange
                    )
                    SettingsRow(
                        icon = Icons.Filled.DarkMode,
                        title = stringResource(R.string.settings_theme_mode),
                        onClick = { themeMenuExpanded = true },
                        trailing = {
                            Box {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { themeMenuExpanded = true }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(
                                            horizontal = 12.dp,
                                            vertical = 8.dp
                                        )
                                    ) {
                                        Text(
                                            currentThemeModeLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            Icons.Filled.ArrowDropDown,
                                            contentDescription = stringResource(R.string.settings_select_theme_mode),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = themeMenuExpanded,
                                    onDismissRequest = { themeMenuExpanded = false }
                                ) {
                                    themeModeOptions.forEach { (key, label) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                themeMenuExpanded = false
                                                onThemeModeChange(key)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }

            // 權限
            item {
                SettingsSection(stringResource(R.string.settings_section_permissions)) {
                    SettingsRow(
                        icon = Icons.Filled.PhotoLibrary,
                        title = stringResource(R.string.settings_perm_photos),
                        supporting = when {
                            photoGranted -> stringResource(R.string.settings_perm_granted)
                            partialPhotoGranted -> stringResource(R.string.settings_perm_photos_partial)
                            else -> stringResource(R.string.settings_perm_photos_denied)
                        },
                        onClick = {
                            val perm = photoPermissionName()
                            val showRationale = activity != null &&
                                ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
                            if (photoGranted || partialPhotoGranted || (photoRequested && !showRationale)) {
                                openAppSettings(context)
                            } else {
                                photoHadRationale = showRationale
                                photoLauncher.launch(perm)
                            }
                        }
                    )
                    SettingsRow(
                        icon = Icons.Filled.Notifications,
                        title = stringResource(R.string.settings_perm_notifications),
                        supporting = stringResource(
                            if (notifGranted) R.string.settings_perm_granted
                            else R.string.settings_perm_notifications_denied
                        ),
                        onClick = {
                            val perm = Manifest.permission.POST_NOTIFICATIONS
                            val needsRuntimeRequest = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !isPermissionGranted(context, perm)
                            val showRationale = needsRuntimeRequest && activity != null &&
                                ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
                            if (notifGranted || !needsRuntimeRequest || (notifRequested && !showRationale)) {
                                openAppSettings(context)
                            } else {
                                notifHadRationale = showRationale
                                notifLauncher.launch(perm)
                            }
                        }
                    )
                    SettingsRow(
                        icon = Icons.Filled.BatteryChargingFull,
                        title = stringResource(R.string.settings_perm_battery),
                        supporting = stringResource(
                            if (batteryUnrestricted) R.string.settings_perm_battery_unrestricted
                            else R.string.settings_perm_battery_restricted
                        ),
                        onClick = {
                            val unrestricted = isIgnoringBatteryOptimizations(context)
                            batteryUnrestricted = unrestricted
                            if (unrestricted) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.settings_perm_battery_already_unrestricted),
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                if (!safeStartActivity(context, intent)) {
                                    openAppSettings(context)
                                }
                            }
                        }
                    )
                    SettingsRow(
                        icon = Icons.Filled.Language,
                        title = stringResource(R.string.settings_perm_usage_access),
                        supporting = stringResource(
                            if (usageAccess) R.string.settings_perm_granted
                            else R.string.settings_perm_not_granted
                        ),
                        onClick = {
                            openUsageAccessSettings(context)
                        }
                    )
                    if (delaySec >= 0) {
                        Text(
                            pluralStringResource(
                                R.plurals.settings_last_trigger_delay,
                                delaySec.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                                delaySec
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // 備份與還原
            item {
                SettingsSection(stringResource(R.string.settings_section_backup)) {
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.Backup) },
                        headlineContent = {
                            Text(
                                stringResource(R.string.settings_export_backup),
                                color = if (!backupBusy) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                }
                            )
                        },
                        supportingContent = {
                            Text(
                                stringResource(R.string.settings_export_backup_desc),
                                color = if (!backupBusy) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                }
                            )
                        },
                        trailingContent = {
                            FilledTonalButton(
                                onClick = launchExportBackup,
                                enabled = !backupBusy
                            ) {
                                Text(
                                    stringResource(
                                        if (backupOperation == BackupOperation.EXPORTING) R.string.settings_exporting
                                        else R.string.settings_export
                                    )
                                )
                            }
                        },
                        modifier = if (!backupBusy) {
                            Modifier.clickable(onClick = launchExportBackup)
                        } else {
                            Modifier
                        }
                    )
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.Restore) },
                        headlineContent = {
                            Text(
                                stringResource(R.string.settings_import_backup),
                                color = if (!backupBusy) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                }
                            )
                        },
                        supportingContent = {
                            Text(
                                stringResource(R.string.settings_import_backup_desc),
                                color = if (!backupBusy) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                }
                            )
                        },
                        trailingContent = {
                            OutlinedButton(
                                onClick = launchImportBackup,
                                enabled = !backupBusy
                            ) {
                                Text(
                                    stringResource(
                                        if (backupOperation == BackupOperation.IMPORTING) R.string.settings_importing
                                        else R.string.settings_import
                                    )
                                )
                            }
                        },
                        modifier = if (!backupBusy) {
                            Modifier.clickable(onClick = launchImportBackup)
                        } else {
                            Modifier
                        }
                    )
                    if (backupBusy) {
                        LinearWavyProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // 其他
            item {
                SettingsSection(stringResource(R.string.settings_section_other)) {
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Outlined.Info) },
                        headlineContent = { Text(stringResource(R.string.settings_guide_title)) },
                        supportingContent = { Text(stringResource(R.string.settings_guide_subtitle)) },
                        trailingContent = {
                            Icon(
                                Icons.Filled.ExpandMore,
                                contentDescription = stringResource(
                                    if (showGuide) R.string.settings_collapse
                                    else R.string.settings_expand
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.rotate(guideRotation)
                            )
                        },
                        modifier = Modifier.clickable { showGuide = !showGuide }
                    )
                    AnimatedVisibility(visible = showGuide) {
                        Column(
                            modifier = Modifier.padding(
                                start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GuideStep(1, stringResource(R.string.settings_guide_step_1))
                            GuideStep(2, stringResource(R.string.settings_guide_step_2))
                            GuideStep(3, stringResource(R.string.settings_guide_step_3))
                        }
                    }
                    SettingsSwitchRow(
                        icon = Icons.Outlined.Info,
                        title = stringResource(R.string.settings_analysis_log_enabled),
                        supporting = stringResource(R.string.settings_analysis_log_enabled_desc),
                        checked = analysisLogEnabled,
                        onCheckedChange = { v ->
                            analysisLogEnabled = v
                            prefs.analysisLogEnabled = v
                        }
                    )
                    SettingsRow(
                        icon = Icons.Outlined.Info,
                        title = stringResource(R.string.settings_analysis_log),
                        supporting = stringResource(
                            if (analysisLogEnabled) R.string.settings_analysis_log_desc_on
                            else R.string.settings_analysis_log_desc_off
                        ),
                        onClick = { showAnalysisLog = true }
                    )
                    SettingsRow(
                        icon = Icons.Outlined.Info,
                        title = stringResource(R.string.settings_rerun_onboarding),
                        supporting = stringResource(R.string.settings_rerun_onboarding_desc),
                        onClick = onOpenOnboarding
                    )
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.Lock) },
                        headlineContent = { Text(stringResource(R.string.settings_data_storage_title)) },
                        supportingContent = {
                            Text(stringResource(R.string.settings_data_storage_desc))
                        }
                    )
                    SettingsRow(
                        icon = Icons.Outlined.Info,
                        title = stringResource(
                            R.string.settings_version,
                            BuildConfig.VERSION_NAME,
                            BuildConfig.VERSION_CODE
                        )
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun accentOptionLabel(option: AccentOption): String = when (option.key) {
    "blue" -> stringResource(R.string.accent_blue)
    "teal" -> stringResource(R.string.accent_teal)
    "green" -> stringResource(R.string.accent_green)
    "purple" -> stringResource(R.string.accent_purple)
    "pink" -> stringResource(R.string.accent_pink)
    "orange" -> stringResource(R.string.accent_orange)
    "red" -> stringResource(R.string.accent_red)
    "yellow" -> stringResource(R.string.accent_yellow)
    else -> option.name
}

/** 「分析日誌」對話框：顯示 AnalysisLog 最近內容，可複製或清除。 */
@Composable
private fun AnalysisLogDialog(
    loggingEnabled: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var logText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableStateOf(0) }
    val scrollState = rememberScrollState()
    LaunchedEffect(reloadKey) {
        isLoading = true
        try {
            logText = withContext(Dispatchers.IO) { AnalysisLog.read(context) }
        } finally {
            isLoading = false
        }
    }
    LaunchedEffect(logText, scrollState.maxValue) {
        if (scrollState.maxValue != Int.MAX_VALUE) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }
    val hasLogContent = !isLoading && logText.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_analysis_log)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(
                        if (loggingEnabled) R.string.settings_analysis_log_hint_on
                        else R.string.settings_analysis_log_hint_off
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .verticalScroll(scrollState)
                            .padding(12.dp)
                    ) {
                        SelectionContainer {
                            Text(
                                when {
                                    isLoading -> stringResource(R.string.settings_analysis_log_loading)
                                    logText.isBlank() -> stringResource(R.string.settings_analysis_log_empty)
                                    else -> logText
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = hasLogContent,
                onClick = {
                    if (hasLogContent) {
                        copyToClipboard(
                            context,
                            clipboard,
                            logText,
                            context.getString(R.string.settings_analysis_log_copied)
                        )
                    }
                }
            ) { Text(stringResource(R.string.common_copy)) }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    enabled = hasLogContent,
                    onClick = {
                        if (!hasLogContent) return@TextButton
                        isLoading = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { AnalysisLog.clear(context) }
                            } finally {
                                reloadKey++
                            }
                        }
                    }
                ) { Text(stringResource(R.string.common_clear)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
            }
        }
    )
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) { content() }
        }
    }
}

@Composable
private fun TonalIcon(icon: ImageVector) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    supporting: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val supportingContent: (@Composable () -> Unit)? = if (supporting != null) {
        { Text(supporting) }
    } else null
    val trailingContent: (@Composable () -> Unit)? = trailing ?: if (onClick != null) {
        {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else null
    ListItem(
        leadingContent = { TonalIcon(icon) },
        headlineContent = { Text(title) },
        supportingContent = supportingContent,
        trailingContent = trailingContent,
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    supporting: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    ListItem(
        leadingContent = icon?.let { { TonalIcon(it) } },
        headlineContent = {
            Text(
                title,
                color = if (enabled) Color.Unspecified else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            )
        },
        supportingContent = supporting?.let {
            {
                Text(
                    it,
                    color = if (enabled) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                )
            }
        },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = null, enabled = enabled)
        },
        modifier = Modifier
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .semantics(mergeDescendants = true) { }
    )
}

@Composable
private fun GuideStep(number: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(20.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    "$number",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
