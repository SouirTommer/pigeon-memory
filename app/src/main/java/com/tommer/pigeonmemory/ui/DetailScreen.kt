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

/**
 * 詳情頁載入狀態：
 * - [Loading]：Flow 未有任何發射（仍在下載／查詢）。
 * - [Loaded]：Flow 已發射；item 為 null 代表此 id 不存在或已刪除。
 */
private sealed interface DetailItemState {
    object Loading : DetailItemState
    data class Loaded(val item: MemoryItem?) : DetailItemState
}

@OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)
@Composable
fun DetailScreen(itemId: Long, onBack: () -> Unit, onTagClick: (String) -> Unit = {}) {
    val vm: MemoryViewModel = viewModel()
    val context = LocalContext.current
    val initialItemState = remember(itemId) {
        val cached = vm.items.value.firstOrNull { it.id == itemId }?.toPreviewMemoryItem()
        if (cached != null) DetailItemState.Loaded(cached) else DetailItemState.Loading
    }
    val itemState by remember(itemId) {
        vm.observeItem(itemId).map { DetailItemState.Loaded(it) }
    }.collectAsStateWithLifecycle<DetailItemState>(initialValue = initialItemState)
    val item = (itemState as? DetailItemState.Loaded)?.item
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCategorySheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showFullImage by remember(itemId) { mutableStateOf(false) }

    var showOverflowMenu by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val isCollapsed by remember { derivedStateOf { scrollBehavior.state.collapsedFraction > 0.5f } }
    val current = item

    val detailPrefs = remember { Prefs(context) }
    val removeOriginalAfterAnalyze = remember { detailPrefs.removeOriginalAfterAnalyze }
    val shot = current?.screenshotPath

    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthPx = remember(configuration.screenWidthDp, density) {
        with(density) { configuration.screenWidthDp.dp.roundToPx() }.coerceAtLeast(1)
    }
    val shotImageRequest = remember(context, shot, screenWidthPx) {
        shot?.let { path ->
            ImageRequest.Builder(context)
                .data(File(path))
                .size(Dimension.Pixels(screenWidthPx), Dimension.Undefined)
                .precision(Precision.INEXACT)
                .placeholderMemoryCacheKey(MemoryCache.Key("thumb:$path"))
                .build()
        }
    }
    val shotMeta by produceState<Pair<Boolean, Float?>>(initialValue = (shot != null) to null, current?.id, shot) {
        value = if (shot == null) {
            false to null
        } else {
            withContext(Dispatchers.IO) {
                try {
                    val f = File(shot)
                    if (!f.exists()) {
                        false to null
                    } else {
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(shot, opts)
                        var w = opts.outWidth
                        var h = opts.outHeight
                        // 相簿相片可能有 EXIF 旋轉，Coil 解碼時會跟 EXIF 轉正，寬高要跟住交換
                        try {
                            val orientation = android.media.ExifInterface(shot)
                                .getAttributeInt(
                                    android.media.ExifInterface.TAG_ORIENTATION,
                                    android.media.ExifInterface.ORIENTATION_NORMAL
                                )
                            if (orientation == android.media.ExifInterface.ORIENTATION_ROTATE_90 ||
                                orientation == android.media.ExifInterface.ORIENTATION_ROTATE_270
                            ) {
                                val t = w; w = h; h = t
                            }
                        } catch (e: Exception) { /* 冇 EXIF 就照原尺寸 */ }
                        val ratio = if (w > 0 && h > 0) w.toFloat() / h.toFloat() else null
                        true to ratio
                    }
                } catch (e: Exception) {
                    false to null
                }
            }
        }
    }
    val shotExists = shotMeta.first
    val shotAspectRatio = shotMeta.second

    val parsedJson = remember(current?.id, current?.entitiesJson) {
        current?.entitiesJson?.let { raw ->
            try { JSONObject(raw) } catch (e: Exception) { null }
        }
    }
    val entities = remember(parsedJson) {
        if (parsedJson == null) emptyList() else parseEntities(parsedJson.toString())
    }
    val codes = remember(parsedJson) {
        if (parsedJson == null) {
            emptyList()
        } else {
            val arr = parsedJson.optJSONArray("codes")
            if (arr == null) emptyList()
            else (0 until arr.length())
                .mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
        }
    }
    val otherEntities = remember(entities) { entities.filter { it.first != "代碼" } }
    val detailActions = remember(current?.id, current?.actionItemsCsv) {
        current?.actionItems() ?: emptyList()
    }
    val detailTags = remember(current?.id, current?.tagsCsv, current?.category, current?.subcategory) {
        current?.let { it.tags().filter { t -> t != it.category && t != it.subcategory } } ?: emptyList()
    }
    val firstPlace = remember(parsedJson) {
        parsedJson?.optJSONArray("places")?.optString(0)?.takeIf { s -> s.isNotBlank() }
    }
    val eventTime = remember(parsedJson) {
        parsedJson?.optJSONArray("eventTime")?.optString(0)?.takeIf { it.isNotBlank() }
    }
    val eventMillis = remember(eventTime) { eventTime?.let { parseEventTimeMillis(it) } }
    val eventEndTime = remember(parsedJson) {
        parsedJson?.optJSONArray("eventEndTime")?.optString(0)?.takeIf { it.isNotBlank() }
    }
    val eventEndMillis = remember(eventEndTime) {
        eventEndTime?.let { parseEventTimeMillis(it) }
    }
    val eventAllDay = eventTime?.length == 10
    val dayOnlyFmt = remember { SimpleDateFormat("M月d日", Locale.CHINESE) }
    val dayTimeFmt = remember { SimpleDateFormat("M月d日 HH:mm", Locale.CHINESE) }
    val eventRangeText = remember(eventTime, eventEndTime) {
        fun formatEventValue(value: String): String? =
            parseEventTimeMillis(value)?.let { millis ->
                val fmt = if (value.length == 10) dayOnlyFmt else dayTimeFmt
                fmt.format(Date(millis))
            }
        val startText = eventTime?.let { formatEventValue(it) }
        val endText = eventEndTime?.let { formatEventValue(it) }
        if (startText == null) null
        else "活動時間：" + startText + (endText?.let { " – $it" } ?: "")
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            LargeTopAppBar(
                scrollBehavior = scrollBehavior,
                title = {
                    Column {
                        Text(
                            current?.title ?: "",
                            maxLines = if (isCollapsed) 1 else 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        current?.let { cur ->
                            val subtitle = remember(cur.id, cur.createdAt, cur.sourceLabel) {
                                listOf(
                                    displaySourceLabel(context, cur),
                                    formatTime(cur.createdAt)
                                ).filter { it.isNotBlank() }.joinToString(" · ")
                            }
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    current?.let { cur ->
                        IconButton(onClick = { vm.togglePin(cur) }) {
                            Icon(
                                if (cur.pinned) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = if (cur.pinned) "已加入最愛" else "加入最愛",
                                tint = if (cur.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { shareItem(scope, context, cur) }) {
                            Icon(Icons.Filled.Share, contentDescription = "分享")
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "更多選項")
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("重新分析") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Refresh, contentDescription = null)
                                    },
                                    enabled = cur.status != "analyzing",
                                    onClick = {
                                        showOverflowMenu = false
                                        vm.reanalyze(cur, silent = true)
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "刪除",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showDeleteDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (current == null) {
            if (itemState is DetailItemState.Loading) {
                Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularWavyProgressIndicator()
                }
            } else {
                Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("找不到此記憶", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = onBack) { Text("返回") }
                    }
                }
            }
            return@Scaffold
        }

        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text("刪除此則記憶？") },
                text = { Text("刪除後無法復原。") },
                confirmButton = {
                    TextButton(onClick = {
                        showDeleteDialog = false
                        val hadCodes = codesOf(current.entitiesJson).isNotEmpty()
                        vm.delete(current)
                        if (hadCodes) vm.showHomeMessage("已移除取餐號通知")
                        onBack()
                    }) {
                        Text("刪除")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text("取消")
                    }
                }
            )
        }

        if (current.status == "analyzing") {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularWavyProgressIndicator()
                    Text(
                        "AI 分析中…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@Scaffold
        }

        val summaryText = current.summary.trim()
        val summaryLines = remember(summaryText) {
            summaryText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        }
        val summaryStyle = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 14.5.sp,
            lineHeight = 23.sp,
            color = MaterialTheme.colorScheme.onSurface
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Full-aspect screenshot (rounded corners 28.dp, no crop, tap opens fullscreen viewer)
            if (shot != null && shotExists && shotImageRequest != null) {
                val imageSizeModifier = if (shotAspectRatio != null) {
                    Modifier.fillMaxWidth().aspectRatio(shotAspectRatio)
                } else {
                    Modifier.fillMaxWidth().wrapContentHeight()
                }
                AsyncImage(
                    model = shotImageRequest,
                    contentDescription = "截圖，點按以查看大圖",
                    contentScale = ContentScale.FillWidth,
                    modifier = imageSizeModifier
                        .clip(RoundedCornerShape(28.dp))
                        .clickable { showFullImage = true }
                )
            }

            if (shot != null && shotExists && removeOriginalAfterAnalyze) {
                OutlinedButton(
                    onClick = { saveScreenshotToGallery(scope, context, shot) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("存回圖庫")
                }
            }

            // 2. 「✨ 摘要」card (full summary bullets)
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "✨ 摘要",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (summaryLines.isNotEmpty()) {
                        SelectionContainer {
                            if (summaryLines.any { it.startsWith("•") }) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    summaryLines.forEach { line ->
                                        Row {
                                            Text(
                                                "•",
                                                style = summaryStyle,
                                                modifier = Modifier.padding(end = 8.dp)
                                            )
                                            Text(
                                                line.removePrefix("•").trim(),
                                                style = summaryStyle
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(summaryText, style = summaryStyle)
                            }
                        }
                    } else {
                        Text(
                            "尚無摘要",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 3. 「提取資訊」card (codes / entities / event time / action items + 加入行事曆 primary button)
            val hasExtractedCard = codes.isNotEmpty() ||
                otherEntities.isNotEmpty() ||
                eventMillis != null ||
                detailActions.isNotEmpty()
            if (hasExtractedCard) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "提取資訊",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (codes.isNotEmpty()) {
                            SelectionContainer {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    codes.forEach { code ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                code,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontFamily = FontFamily.Monospace,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(onClick = {
                                                clipboard.setText(AnnotatedString(code))
                                                Toast.makeText(context, "已複製：$code", Toast.LENGTH_SHORT).show()
                                            }) {
                                                Icon(
                                                    Icons.Filled.ContentCopy,
                                                    contentDescription = "複製代碼",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (codes.isNotEmpty() && otherEntities.isNotEmpty()) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                        otherEntities.forEach { (label, values) ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SelectionContainer {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.width(64.dp)
                                    )
                                }
                                if (label == "地點" || label == "電話" || label == "連結") {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        values.forEach { v ->
                                            Text(
                                                v,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        val intent = when (label) {
                                                            "地點" -> buildMapsIntent(v)
                                                            "電話" -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + v.filter { it.isDigit() || it == '+' }))
                                                            else -> Intent(Intent.ACTION_VIEW, Uri.parse(v))
                                                        }
                                                        safeStartActivity(context, intent) {
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar("找不到可處理此操作的 App")
                                                            }
                                                        }
                                                    }
                                            )
                                        }
                                    }
                                } else {
                                    SelectionContainer(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            values.joinToString("、"),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                        if (detailActions.isNotEmpty()) {
                            if (codes.isNotEmpty() || otherEntities.isNotEmpty()) {
                                HorizontalDivider(
                                    thickness = 0.75.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                            }
                            SelectionContainer {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    detailActions.forEach { action ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(action, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                        }
                        if (eventMillis != null) {
                            val extractedInfoShowsEventTime =
                                otherEntities.any { it.first == "活動時間" }
                            if (eventRangeText != null && !extractedInfoShowsEventTime) {
                                Text(
                                    eventRangeText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = {
                                    val started = safeStartActivity(
                                        context,
                                        buildCalendarInsertIntent(
                                            current.title, eventMillis, firstPlace, current.summary,
                                            endMillis = eventEndMillis, allDay = eventAllDay
                                        )
                                    ) {
                                        scope.launch { snackbarHostState.showSnackbar("找不到可開啟行事曆的 App") }
                                    }
                                    if (started) vm.markCalendarAdded(current.id)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("加入行事曆")
                            }
                        }
                    }
                }
            }

            // 4. Category dropdown/switching
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = false,
                    onClick = { showCategorySheet = true },
                    label = {
                        Text(
                            "分類：${current.category}" +
                                if (current.subcategory.isNotBlank()) " / ${current.subcategory}" else ""
                        )
                    },
                    trailingIcon = {
                        Icon(
                            Icons.Filled.ArrowDropDown,
                            contentDescription = "更改分類",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    shape = RoundedCornerShape(24.dp),
                    border = null,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        iconColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }

            // 5. Tags (borderless tonal chips)
            if (detailTags.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "標籤",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        detailTags.forEach { tag ->
                            SuggestionChip(
                                onClick = { onTagClick(tag) },
                                label = { Text(tag) },
                                border = null,
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    }
                }
            }

            // 6. Bottom AI hint text
            Text(
                "由 AI 產生，內容僅供參考 · 分析：${analyzerLabel(current.analyzer)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(24.dp))
        }

        if (showFullImage && shot != null && shotExists) {
            Dialog(
                onDismissRequest = { showFullImage = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                var scale by remember { mutableStateOf(1f) }
                var offsetX by remember { mutableStateOf(0f) }
                var offsetY by remember { mutableStateOf(0f) }
                var containerWidth by remember { mutableStateOf(0) }
                var containerHeight by remember { mutableStateOf(0) }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.92f))
                        .onSizeChanged {
                            containerWidth = it.width
                            containerHeight = it.height
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 5f)
                                if (scale > 1f) {
                                    val maxX = containerWidth * (scale - 1f) / 2f
                                    val maxY = containerHeight * (scale - 1f) / 2f
                                    offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                                    offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        }
                ) {
                    AsyncImage(
                        model = shotImageRequest,
                        contentDescription = "截圖大圖",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offsetX
                                translationY = offsetY
                            }
                            .clickable { showFullImage = false }
                    )
                    IconButton(
                        onClick = { showFullImage = false },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(16.dp)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "關閉大圖",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        if (showCategorySheet) {
            val usedCategories by vm.categories.collectAsStateWithLifecycle()
            var pickedCategory by remember { mutableStateOf(current.category) }
            val sheetSubs by remember(pickedCategory) { vm.subcategoriesFor(pickedCategory) }
                .collectAsStateWithLifecycle(initialValue = SubcategoryLoadState())
            fun applyCategory(cat: String, sub: String) {
                val prevCat = current.category
                val prevSub = current.subcategory
                vm.updateCategory(current.id, cat, sub)
                showCategorySheet = false
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = "已更新分類",
                        actionLabel = "復原",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        vm.updateCategory(current.id, prevCat, prevSub)
                    }
                }
            }
            ModalBottomSheet(onDismissRequest = { showCategorySheet = false }) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("更改分類", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items((usedCategories + current.category).distinct()) { c ->
                            val selected = pickedCategory == c
                            FilterChip(
                                selected = selected,
                                onClick = { pickedCategory = c },
                                label = { Text(c) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                } else null
                            )
                        }
                    }
                    Text(
                        "子分類",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            val selected = current.category == pickedCategory && current.subcategory.isBlank()
                            FilterChip(
                                selected = selected,
                                onClick = { applyCategory(pickedCategory, "") },
                                label = { Text("無子分類") },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                } else null
                            )
                        }
                        items(sheetSubs.values.distinct()) { s ->
                            val selected = current.category == pickedCategory && current.subcategory == s
                            FilterChip(
                                selected = selected,
                                onClick = { applyCategory(pickedCategory, s) },
                                label = { Text(s) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (icon != null) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

private fun analyzerLabel(analyzer: String): String = when (analyzer) {
    "cloud" -> "雲端 AI"
    "mediapipe" -> "本地模型"
    "none" -> "未分析"
    else -> analyzer
}

private fun parseEntities(json: String): List<Pair<String, List<String>>> {
    return try {
        val obj = JSONObject(json)
        val labels = mapOf(
            "codes" to "代碼", "dates" to "日期", "eventTime" to "活動時間", "places" to "地點", "people" to "人物", "phones" to "電話", "urls" to "連結"
        )
        labels.entries.mapNotNull { (key, label) ->
            val arr = obj.optJSONArray(key) ?: return@mapNotNull null
            if (arr.length() == 0) return@mapNotNull null
            label to (0 until arr.length()).map { arr.getString(it) }
        }
    } catch (e: Exception) {
        emptyList()
    }
}

private fun shareItem(scope: CoroutineScope, context: Context, item: MemoryItem) {
    val path = item.screenshotPath
    val file = if (path != null) File(path) else null
    scope.launch(Dispatchers.IO) {
        val exists = file?.exists() == true
        withContext(Dispatchers.Main) {
            if (file != null && exists) {
                // 分享截圖本身，唔係 OCR 文字
                val uri = try {
                    androidx.core.content.FileProvider.getUriForFile(
                        context, context.packageName + ".fileprovider", file
                    )
                } catch (e: IllegalArgumentException) {
                    android.util.Log.w("PigeonUI", "Cannot create share URI", e)
                    return@withContext
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = if (file.extension.equals("png", ignoreCase = true)) "image/png" else "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                safeStartActivity(context, Intent.createChooser(intent, "分享截圖"))
            } else {
                val text = buildString {
                    append(item.title).append("\n").append(item.summary)
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                safeStartActivity(context, Intent.createChooser(intent, "分享記憶"))
            }
        }
    }
}

/** 將 App 私有截圖副本存返去圖庫（Pictures/Screenshots）。 */
private fun saveScreenshotToGallery(
    scope: kotlinx.coroutines.CoroutineScope,
    context: Context,
    path: String
) {
    scope.launch {
        val success = withContext(Dispatchers.IO) {
            var pendingUri: Uri? = null
            try {
                val file = File(path)
                val isPng = file.extension.equals("png", ignoreCase = true)
                val extension = if (isPng) "png" else "jpg"
                val values = android.content.ContentValues().apply {
                    put(
                        android.provider.MediaStore.Images.Media.DISPLAY_NAME,
                        "pigeon_${System.currentTimeMillis()}.$extension"
                    )
                    put(
                        android.provider.MediaStore.Images.Media.MIME_TYPE,
                        if (isPng) "image/png" else "image/jpeg"
                    )
                    put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Screenshots")
                    put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values
                ) ?: throw java.io.IOException("Cannot create MediaStore entry")
                pendingUri = uri
                val output = context.contentResolver.openOutputStream(uri)
                    ?: throw java.io.IOException("Cannot open output stream")
                output.use { out ->
                    file.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                true
            } catch (e: Exception) {
                pendingUri?.let { uri ->
                    runCatching { context.contentResolver.delete(uri, null, null) }
                }
                false
            }
        }
        Toast.makeText(
            context,
            if (success) "已存回圖庫" else "存回失敗",
            Toast.LENGTH_SHORT
        ).show()
    }
}




/** 以目前輸入的 Key 發出最小請求；不記錄 Key 或請求內容。 */
private suspend fun testCloudConnection(apiKey: String): String = withContext(Dispatchers.IO) {
    var connection: java.net.HttpURLConnection? = null
    try {
        val requestBody = JSONObject()
            .put("model", "kimi-k3.1-pro")
            .put("reasoning_effort", "low")
            .put("max_tokens", 256)
            .put(
                "messages",
                org.json.JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", "ping")
                )
            )
            .toString()
            .toByteArray(Charsets.UTF_8)

        val conn = java.net.URL(
            "https://opencode.ai/zen/go/v1/chat/completions"
        ).openConnection() as java.net.HttpURLConnection
        connection = conn
        conn.requestMethod = "POST"
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.doOutput = true
        conn.setRequestProperty("Authorization", "Bearer $apiKey")
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("x-opencode-session", "ses_pigeonmemory")
        conn.setFixedLengthStreamingMode(requestBody.size)
        conn.outputStream.use { it.write(requestBody) }

        val code = conn.responseCode
        if (code == java.net.HttpURLConnection.HTTP_OK) {
            "連線成功"
        } else {
            val errorResponse = conn.errorStream
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()
            val safeErrorResponse = if (apiKey.isNotEmpty()) {
                errorResponse.replace(apiKey, "[已隱藏]")
            } else {
                errorResponse
            }
            val detail = safeErrorResponse.take(200).trim()
            if (detail.isEmpty()) "失敗：HTTP $code" else "失敗：HTTP $code：$detail"
        }
    } catch (e: Exception) {
        val detail = e.message?.trim()?.takeIf { it.isNotEmpty() }
            ?: e.javaClass.simpleName
        val safeDetail = if (apiKey.isNotEmpty()) {
            detail.replace(apiKey, "[已隱藏]")
        } else {
            detail
        }
        "失敗：$safeDetail"
    } finally {
        connection?.disconnect()
    }
}
