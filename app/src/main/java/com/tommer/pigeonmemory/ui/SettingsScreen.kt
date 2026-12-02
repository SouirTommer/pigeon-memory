@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.tommer.pigeonmemory.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import kotlinx.coroutines.launch
import coil.compose.AsyncImage
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.size.Dimension
import coil.size.Precision
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.capture.ForegroundAppResolver
import com.tommer.pigeonmemory.capture.ScreenshotJobService
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.data.MemoryListItem
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.codesOf
import com.tommer.pigeonmemory.util.buildCalendarInsertIntent
import com.tommer.pigeonmemory.util.buildMapsIntent
import com.tommer.pigeonmemory.util.eventEndTimeOf
import com.tommer.pigeonmemory.util.eventTimeOf
import com.tommer.pigeonmemory.util.parseEventTimeMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun isPermissionGranted(context: Context, permission: String): Boolean =
    androidx.core.content.ContextCompat.checkSelfPermission(context, permission) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED

private fun isNotificationPermissionGranted(context: Context): Boolean =
    android.os.Build.VERSION.SDK_INT < 33 ||
        isPermissionGranted(context, Manifest.permission.POST_NOTIFICATIONS)

@OptIn(ExperimentalMaterial3Api::class)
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
    var removeOriginal by remember { mutableStateOf(prefs.removeOriginalAfterAnalyze) }
    var localModelUseGpu by remember { mutableStateOf(prefs.localModelUseGpu) }
    var cloudEnabled by remember { mutableStateOf(prefs.cloudEnabled) }
    var cloudKey by remember { mutableStateOf(prefs.cloudKey) }
    var cloudTesting by remember { mutableStateOf(false) }
    var cloudTestResult by remember { mutableStateOf<String?>(null) }
    var pickupNotification by remember { mutableStateOf(prefs.pickupNotificationEnabled) }
    var autoAnalyze by remember { mutableStateOf(prefs.autoAnalyze) }
    var captureDelayMs by remember { mutableStateOf(prefs.captureDelayMs) }
    var autoDeleteOnPickup by remember { mutableStateOf(prefs.autoDeleteOnPickup) }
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

    var photoGranted by remember {
        mutableStateOf(hasPhotoPermission(context))
    }
    var notifGranted by remember {
        mutableStateOf(isNotificationPermissionGranted(context))
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }
    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> photoGranted = granted }

    // 使用情況存取權狀態：每次返到前景（ON_RESUME）重新檢查
    val lifecycleOwner = LocalLifecycleOwner.current
    var usageAccess by remember { mutableStateOf(ForegroundAppResolver.hasUsageAccess(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                usageAccess = ForegroundAppResolver.hasUsageAccess(context)
                photoGranted = hasPhotoPermission(context)
                notifGranted = isNotificationPermissionGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showAnalysisLog) {
        AnalysisLogDialog(onDismiss = { showAnalysisLog = false })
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
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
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
                                    captureDelayMs = value.toInt()
                                    prefs.captureDelayMs = captureDelayMs
                                },
                                valueRange = 0f..1000f,
                                steps = 9
                            )
                        }
                    )
                    ListItem(
                        headlineContent = { Text("截圖監聽") },
                        supportingContent = { Text("有新截圖即擷取入倉並通知你是否分析（背景觸發，無需常駐通知）") },
                        trailingContent = {
                            Switch(checked = watch, onCheckedChange = null)
                        },
                        modifier = Modifier.toggleable(value = watch, role = Role.Switch) {
                            val v = !watch
                            watch = v
                            prefs.screenshotWatch = v
                            if (v) ScreenshotJobService.schedule(context) else ScreenshotJobService.cancel(context)
                        }.semantics(mergeDescendants = true) { }
                    )
                    ListItem(
                        headlineContent = { Text("擷取後自動分析") },
                        supportingContent = { Text("新截圖無需點按分析，可直接在背景分析並存入記憶倉") },
                        trailingContent = {
                            Switch(checked = autoAnalyze, onCheckedChange = null)
                        },
                        modifier = Modifier.toggleable(value = autoAnalyze, role = Role.Switch) {
                            val v = !autoAnalyze
                            autoAnalyze = v
                            prefs.autoAnalyze = v
                        }.semantics(mergeDescendants = true) { }
                    )
                    ListItem(
                        headlineContent = { Text("分析後移除圖庫原圖") },
                        supportingContent = { Text("分析完成後刪除圖庫原截圖，App 內副本會保留") },
                        trailingContent = {
                            Switch(checked = removeOriginal, onCheckedChange = null)
                        },
                        modifier = Modifier.toggleable(value = removeOriginal, role = Role.Switch) {
                            val v = !removeOriginal
                            removeOriginal = v
                            prefs.removeOriginalAfterAnalyze = v
                            if (v && android.os.Build.VERSION.SDK_INT >= 31 &&
                                !android.provider.MediaStore.canManageMedia(context)
                            ) {
                                safeStartActivity(
                                    context,
                                    Intent(
                                        Settings.ACTION_REQUEST_MANAGE_MEDIA,
                                        Uri.parse("package:" + context.packageName)
                                    )
                                )
                            }
                        }.semantics(mergeDescendants = true) { }
                    )
                }
            }

            // 分析
            item {
                SettingsSection("分析") {
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.AutoAwesome) },
                        headlineContent = { Text("雲端 AI 分析（OpenCode Go）") },
                        trailingContent = {
                            Switch(checked = cloudEnabled, onCheckedChange = null)
                        },
                        modifier = Modifier.toggleable(value = cloudEnabled, role = Role.Switch) {
                            val v = !cloudEnabled
                            cloudEnabled = v
                            prefs.cloudEnabled = v
                            if (!v) cloudTestResult = null
                        }.semantics(mergeDescendants = true) { }
                    )
                    if (cloudEnabled) {
                        OutlinedTextField(
                            value = cloudKey,
                            onValueChange = {
                                cloudKey = it
                                prefs.cloudKey = it
                                cloudTestResult = null
                            },
                            label = { Text("OpenCode Go API Key") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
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
                                    settingsScope.launch {
                                        cloudTesting = true
                                        cloudTestResult = null
                                        try {
                                            cloudTestResult = testCloudConnection(cloudKey.trim())
                                        } finally {
                                            cloudTesting = false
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
                            "截圖會上傳至 OpenCode Go 分析；Key 只儲存於本機",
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
                    val scope = rememberCoroutineScope()
                    LaunchedEffect(mpState) {
                        mpReady = MediaPipeAnalyzer.isReady(context)
                    }
                    val mpStatus = when (val st = mpState) {
                        is MediaPipeAnalyzer.DownloadState.Downloading ->
                            "下載中 ${st.percent}%（${st.downloadedMb}/${st.totalMb} MB）"
                        is MediaPipeAnalyzer.DownloadState.Error -> "下載失敗：${st.message}"
                        else -> if (mpReady) "已就緒（Gemma 4 E2B，可直接讀取截圖）"
                                else if (MediaPipeAnalyzer.modelSizeMb(context) > 0) "模型檔案不完整（${MediaPipeAnalyzer.modelSizeMb(context)} MB），請刪除後重新下載"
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
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (mpReady) {
                            OutlinedButton(onClick = {
                                MediaPipeAnalyzer.deleteModel(context)
                                mpReady = false
                            }) { Text("刪除模型") }
                        } else {
                            FilledTonalButton(
                                onClick = { scope.launch { MediaPipeAnalyzer.download(context) } },
                                enabled = mpState !is MediaPipeAnalyzer.DownloadState.Downloading
                            ) { Text("下載本地模型") }
                        }
                    }
                    ListItem(
                        headlineContent = { Text("本地模型 GPU 加速") },
                        supportingContent = { Text("開：分析速度較快，但期間手機可能出現延遲；關（預設）：使用 CPU，速度較慢但不影響操作") },
                        trailingContent = {
                            Switch(checked = localModelUseGpu, onCheckedChange = null)
                        },
                        modifier = Modifier.toggleable(value = localModelUseGpu, role = Role.Switch) {
                            val v = !localModelUseGpu
                            localModelUseGpu = v
                            prefs.localModelUseGpu = v
                        }.semantics(mergeDescendants = true) { }
                    )
                }
            }

            // 通知
            item {
                SettingsSection("通知") {
                    ListItem(
                        headlineContent = { Text("取餐號常駐通知") },
                        supportingContent = { Text("偵測到取餐號／取件碼時，以常駐通知顯示號碼") },
                        trailingContent = {
                            Switch(checked = pickupNotification, onCheckedChange = null)
                        },
                        modifier = Modifier.toggleable(value = pickupNotification, role = Role.Switch) {
                            val v = !pickupNotification
                            pickupNotification = v
                            prefs.pickupNotificationEnabled = v
                        }.semantics(mergeDescendants = true) { }
                    )
                    ListItem(
                        headlineContent = { Text("已取餐後自動刪除") },
                        supportingContent = { Text("點按「已取餐」後自動刪除該則記憶") },
                        trailingContent = {
                            Switch(checked = autoDeleteOnPickup, onCheckedChange = null)
                        },
                        modifier = Modifier.toggleable(value = autoDeleteOnPickup, role = Role.Switch) {
                            val v = !autoDeleteOnPickup
                            autoDeleteOnPickup = v
                            prefs.autoDeleteOnPickup = v
                        }.semantics(mergeDescendants = true) { }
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
                    SettingsRow(
                        icon = Icons.Filled.Brush,
                        title = "Material You",
                        supporting = "使用彩色介面",
                        onClick = { onUseDynamicColorChange(!useDynamicColor) },
                        trailing = {
                            Switch(
                                checked = useDynamicColor,
                                onCheckedChange = onUseDynamicColorChange
                            )
                        }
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
                        supporting = if (photoGranted) "已授權" else "未授權（監聽新截圖所需）",
                        onClick = {
                            if (photoGranted) {
                                safeStartActivity(
                                    context,
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            } else {
                                photoLauncher.launch(photoPermissionName())
                            }
                        }
                    )
                    SettingsRow(
                        icon = Icons.Filled.Notifications,
                        title = "允許通知",
                        supporting = if (notifGranted) "已授權" else "未授權（監聽服務所需）",
                        onClick = {
                            if (notifGranted) {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            } else {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                    SettingsRow(
                        icon = Icons.Filled.BatteryChargingFull,
                        title = "將電池設為不受限制",
                        supporting = "避免監聽服務被系統終止",
                        onClick = {
                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            safeStartActivity(context, intent)
                        }
                    )
                    SettingsRow(
                        icon = Icons.Filled.Language,
                        title = "使用情況存取權（記錄來源 App）",
                        supporting = if (usageAccess) "已授權" else "未授權",
                        onClick = {
                            safeStartActivity(context, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }
                    )
                    val delaySec = remember { prefs.lastTriggerDelaySec }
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
                            GuideStep(2, "允許讀取相片（監聽新截圖所需），連續拍攝兩張截圖即會開啟記憶倉。")
                            GuideStep(3, "使用快捷磚或於 App 內擷取時，系統會即時彈出授權提示，擷取完成後即結束共享。")
                        }
                    }
                    SettingsRow(
                        icon = Icons.Outlined.Info,
                        title = "分析日誌",
                        supporting = "查看背景分析的時間、進度與結果（最近 200 行）",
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
                                    "未開啟雲端 AI 時圖片不會離開裝置，開啟後截圖會上傳至 OpenCode Go 分析。" +
                                    "如系統設有內置記憶功能，可於應用程式管理停用，避免重複擷取。"
                            )
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/** 「分析日誌」對話框：顯示 AnalysisLog 最近內容，可複製或清除。 */
@Composable
private fun AnalysisLogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var logText by remember { mutableStateOf("載入中…") }
    var reloadKey by remember { mutableStateOf(0) }
    LaunchedEffect(reloadKey) {
        logText = withContext(Dispatchers.IO) { AnalysisLog.read(context) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("分析日誌") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "時間格式為本機時間（時:分:秒），最新一行在最下方。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        logText.ifBlank { "暫無分析日誌。" },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(logText))
                Toast.makeText(context, "已複製分析日誌", Toast.LENGTH_SHORT).show()
            }) { Text("複製") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = {
                    AnalysisLog.clear(context)
                    reloadKey++
                }) { Text("清除") }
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
                Icons.Filled.KeyboardArrowRight,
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
