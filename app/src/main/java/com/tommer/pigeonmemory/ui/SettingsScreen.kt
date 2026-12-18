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
import com.tommer.pigeonmemory.analysis.AnalysisLanguage
import com.tommer.pigeonmemory.analysis.CloudAnalyzer
import com.tommer.pigeonmemory.analysis.CloudProvider
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import kotlinx.coroutines.launch
import com.tommer.pigeonmemory.capture.ForegroundAppResolver
import com.tommer.pigeonmemory.capture.LiveUpdateManager
import com.tommer.pigeonmemory.capture.ScreenshotJobService
import com.tommer.pigeonmemory.data.BackupManager
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.Prefs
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
        "system" to "跟隨系統",
        "light" to "淺色",
        "dark" to "深色"
    )
    val currentThemeModeLabel = themeModeOptions.firstOrNull { it.first == themeMode }?.second
        ?: "跟隨系統"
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
                Toast.makeText(context, "找不到可用的檔案管理工具", Toast.LENGTH_SHORT).show()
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
                Toast.makeText(context, "找不到可用的檔案管理工具", Toast.LENGTH_SHORT).show()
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
            title = { Text("強調色") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    AccentOptions.chunked(4).forEach { rowOptions ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            rowOptions.forEach { option ->
                                val selected = option.key == currentAccent.key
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
                                            contentDescription = option.name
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
                                                contentDescription = option.name,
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
                    Text("取消")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("設定", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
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
                SettingsSection("擷取") {
                    ListItem(
                        headlineContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("快速擷取延遲", modifier = Modifier.weight(1f))
                                Text("$captureDelayMs ms")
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
                            headlineContent = { Text("加入快速設定磚") },
                            supportingContent = {
                                Text("將「鴿子擷取」加入系統快速設定，隨時點按擷取並自動分析")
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
                        title = "截圖監聽",
                        supporting = "有新截圖即擷取入倉並通知你是否分析（背景觸發，無需常駐通知）",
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
                                        add(if (hasPartialPhotoPermission(context)) "讀取全部相片" else "讀取相片")
                                    }
                                    if (!hasNotif) add("通知")
                                }
                                if (missing.isNotEmpty()) {
                                    Toast.makeText(
                                        context,
                                        "已開啟，但尚未授予${missing.joinToString("與")}權限，監聽暫不會生效",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            } else {
                                ScreenshotJobService.cancel(context)
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = "擷取後自動分析",
                        supporting = "新截圖無需點按分析，可直接在背景分析並存入記憶倉",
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
                                "清理已入庫原圖（$originalCount 張）",
                                color = if (canCleanOriginals) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                }
                            )
                        },
                        supportingContent = {
                            Text(
                                "刪除圖庫中已入庫記憶的原截圖，App 內副本會保留",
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
                                Text("清理")
                            }
                        },
                        modifier = if (canCleanOriginals) {
                            Modifier.clickable { launchOriginalsCleanup(ingestedOriginals) }
                        } else {
                            Modifier
                        }
                    )
                    SettingsSwitchRow(
                        title = "首頁顯示原圖清理提示",
                        supporting = "首頁會提示清理仍在圖庫的已入庫原圖",
                        checked = showOriginalCleanupPrompt,
                        onCheckedChange = { v ->
                            vm.setShowOriginalCleanupPrompt(v)
                        }
                    )
                }
            }

            // 分析
            item {
                SettingsSection("分析") {
                    SettingsSwitchRow(
                        icon = Icons.Filled.AutoAwesome,
                        title = "雲端 AI 分析（${cloudProvider.displayName}）",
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
                            label = { Text("${cloudProvider.displayName} API Key") },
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
                            label = { Text("模型名稱") },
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
                                Text(if (cloudTesting) "測試中…" else "測試連線")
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
                            "截圖會上傳至 ${cloudProvider.displayName} 分析；Key 只儲存於本機",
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
                            title = { Text(if (mpReady) "刪除本地模型" else "刪除下載暫存") },
                            text = {
                                Text(
                                    if (mpReady) {
                                        "確定刪除本地模型（約 $modelSizeMb MB）？刪除後需重新下載才能離線分析。"
                                    } else {
                                        "確定刪除未完成的下載暫存（約 $modelSizeMb MB）？刪除後下次需重新下載。"
                                    }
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
                                                "模型使用中，無法刪除，請稍後再試",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        mpReady = ready
                                        modelSizeMb = sizeMb
                                        deletingModel = false
                                    }
                                }) { Text("刪除") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showDeleteModelDialog = false }) { Text("取消") }
                            }
                        )
                    }
                    val mpStatus = when (val st = mpState) {
                        is MediaPipeAnalyzer.DownloadState.Downloading ->
                            "下載中 ${st.percent}%（${st.downloadedMb}/${st.totalMb} MB）"
                        is MediaPipeAnalyzer.DownloadState.Error -> "下載失敗：${st.message}"
                        else -> if (mpReady) "已就緒（Gemma 4 E2B，可直接讀取截圖）"
                                else if (modelSizeMb > 0) "下載未完成（已下載 ${modelSizeMb} MB），可繼續下載或刪除暫存"
                                else "未下載（約 2.6GB，下載後背景分析無需等待開啟 App）"
                    }
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.AutoAwesome) },
                        headlineContent = { Text("本地模型") },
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
                            ) { Text("取消下載") }
                        } else if (mpReady) {
                            OutlinedButton(
                                onClick = { showDeleteModelDialog = true },
                                enabled = !deletingModel
                            ) { Text(if (deletingModel) "刪除中…" else "刪除模型") }
                        } else if (modelSizeMb > 0) {
                            OutlinedButton(
                                onClick = { showDeleteModelDialog = true },
                                enabled = !deletingModel
                            ) { Text(if (deletingModel) "刪除中…" else "刪除暫存") }
                            FilledTonalButton(
                                onClick = { MediaPipeAnalyzer.startDownload(context) },
                                enabled = !deletingModel
                            ) { Text("繼續下載") }
                        } else {
                            FilledTonalButton(
                                onClick = { MediaPipeAnalyzer.startDownload(context) }
                            ) { Text("下載本地模型") }
                        }
                    }
                    SettingsSwitchRow(
                        title = "本地模型 GPU 加速",
                        supporting = "開：分析速度較快，但期間手機可能出現延遲；關（預設）：使用 CPU，速度較慢但不影響操作",
                        checked = localModelUseGpu,
                        onCheckedChange = { v ->
                            localModelUseGpu = v
                            prefs.localModelUseGpu = v
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.Language) },
                        headlineContent = { Text("分析語言") },
                        supportingContent = {
                            Text("設定 AI 產生標題、摘要、標籤與分類的語言；既有分類不會自動轉換")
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
                }
            }

            // 通知
            item {
                SettingsSection("通知") {
                    SettingsSwitchRow(
                        title = "取餐號常駐通知",
                        supporting = "偵測到取餐號／取件碼時，以常駐通知顯示號碼",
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
                        title = "完成後自動刪除",
                        supporting = "點按「已完成」後自動刪除該則記憶",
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
                SettingsSection("主題") {
                    SettingsRow(
                        icon = Icons.Filled.Palette,
                        title = "強調色",
                        supporting = "選擇一個顏色主題",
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
                        supporting = if (dynamicColorSupported) "依系統桌布自動配色" else "此裝置的 Android 版本不支援動態配色",
                        checked = dynamicColorSupported && useDynamicColor,
                        enabled = dynamicColorSupported,
                        onCheckedChange = onUseDynamicColorChange
                    )
                    SettingsRow(
                        icon = Icons.Filled.DarkMode,
                        title = "主題模式",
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
                                            contentDescription = "選擇主題模式",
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
                SettingsSection("權限") {
                    SettingsRow(
                        icon = Icons.Filled.PhotoLibrary,
                        title = "允許讀取相片",
                        supporting = when {
                            photoGranted -> "已授權"
                            partialPhotoGranted -> "僅部分授權（請改選「一律全部允許」才能監聽新截圖）"
                            else -> "未授權（監聽新截圖所需）"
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
                        title = "允許通知",
                        supporting = if (notifGranted) "已授權" else "未授權（監聽服務所需）",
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
                        title = "將電池設為不受限制",
                        supporting = if (batteryUnrestricted) "已不受限制" else "尚未設定（避免監聽服務被系統終止）",
                        onClick = {
                            val unrestricted = isIgnoringBatteryOptimizations(context)
                            batteryUnrestricted = unrestricted
                            if (unrestricted) {
                                Toast.makeText(context, "已設定為不受限制", Toast.LENGTH_SHORT).show()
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
                        title = "使用情況存取權（記錄來源 App）",
                        supporting = if (usageAccess) "已授權" else "未授權",
                        onClick = {
                            openUsageAccessSettings(context)
                        }
                    )
                    if (delaySec >= 0) {
                        Text(
                            "上次截圖觸發延遲：$delaySec 秒",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // 備份與還原
            item {
                SettingsSection("備份與還原") {
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.Backup) },
                        headlineContent = {
                            Text(
                                "匯出備份",
                                color = if (!backupBusy) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                }
                            )
                        },
                        supportingContent = {
                            Text(
                                "將所有已建立的記憶與截圖打包為 ZIP 檔（不含 API Key、設定與本地模型）",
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
                                Text(if (backupOperation == BackupOperation.EXPORTING) "匯出中…" else "匯出")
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
                                "匯入備份",
                                color = if (!backupBusy) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                }
                            )
                        },
                        supportingContent = {
                            Text(
                                "從 ZIP 備份檔合併還原記憶；已存在的項目會自動略過，不會覆蓋現有資料",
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
                                Text(if (backupOperation == BackupOperation.IMPORTING) "匯入中…" else "匯入")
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
                SettingsSection("其他") {
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Outlined.Info) },
                        headlineContent = { Text("使用說明") },
                        supportingContent = { Text("完成權限與模型設定") },
                        trailingContent = {
                            Icon(
                                Icons.Filled.ExpandMore,
                                contentDescription = if (showGuide) "收起" else "展開",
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
                            GuideStep(1, "如裝置設有實體截圖鍵，請將其設為「截圖」；截圖便會自動存入記憶倉。")
                            GuideStep(2, "允許讀取相片（監聽新截圖所需）。")
                            GuideStep(3, "透過桌面「鴿子擷取」圖示或快速設定磚擷取時，系統會即時彈出授權提示，確認後擷取單張畫面並自動分析，擷取完成即結束。")
                        }
                    }
                    SettingsSwitchRow(
                        icon = Icons.Outlined.Info,
                        title = "記錄分析日誌",
                        supporting = "開啟後記錄背景分析的時間、進度與結果；關閉後不寫入日誌檔",
                        checked = analysisLogEnabled,
                        onCheckedChange = { v ->
                            analysisLogEnabled = v
                            prefs.analysisLogEnabled = v
                        }
                    )
                    SettingsRow(
                        icon = Icons.Outlined.Info,
                        title = "分析日誌",
                        supporting = if (analysisLogEnabled) {
                            "查看背景分析的時間、進度與結果（最近 200 行）"
                        } else {
                            "日誌記錄已關閉（點按可查看或清除既有日誌）"
                        },
                        onClick = { showAnalysisLog = true }
                    )
                    SettingsRow(
                        icon = Icons.Outlined.Info,
                        title = "重新執行設定引導",
                        supporting = "再次顯示權限與本地模型的設定步驟",
                        onClick = onOpenOnboarding
                    )
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.Lock) },
                        headlineContent = { Text("資料儲存與分析") },
                        supportingContent = {
                            Text(
                                "所有截圖儲存於你的裝置。分析會先用已啟用的雲端 AI，否則用本機模型，兩者都不可用時只存基本記錄；" +
                                    "未開啟雲端 AI 時圖片不會離開裝置，開啟後截圖會上傳至所選雲端供應商分析。" +
                                    "如系統設有內置記憶功能，可於應用程式管理停用，避免重複擷取。"
                            )
                        }
                    )
                    SettingsRow(
                        icon = Icons.Outlined.Info,
                        title = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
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
        title = { Text("分析日誌") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (loggingEnabled) {
                        "時間格式為本機時間（月-日 時:分:秒），最新一行在最下方。"
                    } else {
                        "日誌記錄已關閉，目前僅顯示既有內容。時間格式為本機時間（月-日 時:分:秒），最新一行在最下方。"
                    },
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
                                    isLoading -> "載入中…"
                                    logText.isBlank() -> "暫無分析日誌。"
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
                        copyToClipboard(context, clipboard, logText, "已複製分析日誌")
                    }
                }
            ) { Text("複製") }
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
                ) { Text("清除") }
                TextButton(onClick = onDismiss) { Text("關閉") }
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
