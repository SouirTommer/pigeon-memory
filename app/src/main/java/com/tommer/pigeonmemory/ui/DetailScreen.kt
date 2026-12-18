@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.tommer.pigeonmemory.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import coil.compose.AsyncImage
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.size.Dimension
import coil.size.Precision
import coil.size.Size
import com.tommer.pigeonmemory.analysis.AnalysisParser
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.data.TagCodec
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.buildCalendarInsertIntent
import com.tommer.pigeonmemory.util.buildMapsIntent
import com.tommer.pigeonmemory.util.extractUrls
import com.tommer.pigeonmemory.util.parseEventTimeMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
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
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)
@Composable
fun DetailScreen(
    itemId: Long,
    vm: MemoryViewModel,
    onBack: () -> Unit,
    onTagClick: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val initialItemState = remember(itemId) {
        val cached = (vm.items.value.firstOrNull { it.id == itemId }
            ?: vm.archivedItems.value.firstOrNull { it.id == itemId })
            ?.toPreviewMemoryItem()
        if (cached != null) DetailItemState.Loaded(cached) else DetailItemState.Loading
    }
    val itemState by remember(itemId) {
        vm.observeItem(itemId).map { DetailItemState.Loaded(it) }
    }.collectAsStateWithLifecycle<DetailItemState>(initialValue = initialItemState)
    val item = (itemState as? DetailItemState.Loaded)?.item
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun setItemArchived(targetId: Long, targetArchived: Boolean) {
        vm.setArchived(targetId, targetArchived)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = if (targetArchived) "已封存記憶" else "已取消封存",
                actionLabel = "復原",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                vm.setArchived(targetId, !targetArchived)
            }
        }
    }
    fun requestReanalyze(target: MemoryItem) {
        val queued = vm.reanalyze(target, silent = true)
        if (!queued) return
        scope.launch {
            if (vm.isAnalysisEngineReady()) {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("已排入 AI 分析")
            }
        }
    }
    fun removeTagWithUndo(targetId: Long, tag: String) {
        vm.removeTag(targetId, tag)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "已移除標籤「$tag」",
                actionLabel = "復原",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                vm.addTag(targetId, tag)
            }
        }
    }
    var showCategorySheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showNoteDialog by rememberSaveable(itemId) { mutableStateOf(false) }
    var noteDraft by rememberSaveable(itemId) { mutableStateOf("") }
    var showAddTagDialog by rememberSaveable(itemId) { mutableStateOf(false) }
    var tagDraft by rememberSaveable(itemId) { mutableStateOf("") }
    var deleting by remember(itemId) { mutableStateOf(false) }
    var showFullImage by remember(itemId) { mutableStateOf(false) }
    val activeAnalysisIds by CaptureCoordinator.activeAnalysisIds.collectAsStateWithLifecycle()
    val savingGalleryPaths by vm.savingGalleryPaths.collectAsStateWithLifecycle()

    var showOverflowMenu by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val isCollapsed by remember { derivedStateOf { scrollBehavior.state.collapsedFraction > 0.5f } }
    val current = item
    val isAnalyzing = current?.status == "analyzing"
    val isQueued = current != null && current.status == "done" && current.id in activeAnalysisIds

    val shot = current?.screenshotPath

    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthPx = remember(configuration.screenWidthDp, density) {
        with(density) { configuration.screenWidthDp.dp.roundToPx() }.coerceAtLeast(1)
    }
    val previewCacheKey = remember(shot, screenWidthPx) {
        shot?.let { MemoryCache.Key("detail:$it:$screenWidthPx") }
    }
    val shotImageRequest = remember(context, shot, screenWidthPx, previewCacheKey) {
        shot?.let { path ->
            ImageRequest.Builder(context)
                .data(File(path))
                .size(Dimension.Pixels(screenWidthPx), Dimension.Undefined)
                .precision(Precision.INEXACT)
                .memoryCacheKey(previewCacheKey)
                .placeholderMemoryCacheKey(MemoryCache.Key("thumb:$path"))
                .build()
        }
    }
    val fullShotImageRequest = remember(context, shot, previewCacheKey) {
        shot?.let { path ->
            ImageRequest.Builder(context)
                .data(File(path))
                .size(Size.ORIGINAL)
                .placeholderMemoryCacheKey(previewCacheKey)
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
    val detailActions = remember(current?.id, current?.actionItemsCsv) {
        current?.parsedActionItems() ?: emptyList()
    }
    val storedTags = remember(current?.id, current?.tagsCsv) {
        current?.tags() ?: emptyList()
    }
    val detailTags = remember(storedTags, current?.category, current?.subcategory) {
        current?.let { cur ->
            storedTags.filterNot { t ->
                t.equals(cur.category, ignoreCase = true) ||
                    (cur.subcategory.isNotBlank() && t.equals(cur.subcategory, ignoreCase = true))
            }
        } ?: emptyList()
    }
    val firstPlace = remember(parsedJson) {
        parsedJson?.optJSONArray("places")?.optString(0)?.takeIf { s -> s.isNotBlank() }
    }
    val rawEventTimes = remember(parsedJson) {
        val arr = parsedJson?.optJSONArray("eventTime")
        if (arr == null) emptyList()
        else (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
    }
    val eventTime = rawEventTimes.firstOrNull()
    val eventAllDay = eventTime?.trim()?.length == 10
    val eventMillis = remember(eventTime, eventAllDay) {
        eventTime?.let { parseEventTimeMillis(it, allDayUtc = eventAllDay) }
    }
    val eventEndTime = remember(parsedJson) {
        parsedJson?.optJSONArray("eventEndTime")?.optString(0)?.takeIf { it.isNotBlank() }
    }
    val eventEndMillis = remember(eventEndTime, eventAllDay, eventMillis) {
        eventEndTime?.let { raw ->
            val trimmed = raw.trim()
            if (eventAllDay) {
                if (trimmed.length != 10) return@let null
                val parsed = parseEventTimeMillis(trimmed, allDayUtc = true) ?: return@let null
                if (eventMillis != null && parsed >= eventMillis) parsed + 86_400_000L else null
            } else {
                val parsed = parseEventTimeMillis(trimmed) ?: return@let null
                val end = if (trimmed.length == 10) parsed + 86_400_000L - 1000L else parsed
                if (eventMillis != null && end >= eventMillis) end else null
            }
        }
    }
    val dayOnlyFmt = remember { SimpleDateFormat("M月d日", Locale.CHINESE) }
    val dayTimeFmt = remember { SimpleDateFormat("M月d日 HH:mm", Locale.CHINESE) }
    val yearDayOnlyFmt = remember { SimpleDateFormat("yyyy年M月d日", Locale.CHINESE) }
    val yearDayTimeFmt = remember { SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINESE) }
    val eventRangeText = remember(eventTime, eventEndTime, eventEndMillis) {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        fun formatEventValue(value: String): String? {
            val trimmed = value.trim()
            return parseEventTimeMillis(trimmed)?.let { millis ->
                val eventYear = Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.YEAR)
                val sameYear = eventYear == currentYear
                val isDateOnly = trimmed.length == 10
                val fmt = when {
                    sameYear && isDateOnly -> dayOnlyFmt
                    sameYear -> dayTimeFmt
                    isDateOnly -> yearDayOnlyFmt
                    else -> yearDayTimeFmt
                }
                fmt.format(Date(millis))
            }
        }
        val startText = eventTime?.let { formatEventValue(it) }
        val endText = if (eventEndMillis != null) eventEndTime?.let { formatEventValue(it) } else null
        if (startText == null) null
        else "活動時間：" + startText + (endText?.let { " – $it" } ?: "")
    }
    val otherEntities = remember(
        parsedJson,
        eventRangeText,
        rawEventTimes,
        current?.rawText,
        current?.ocrText
    ) {
        val parsed = if (parsedJson == null) emptyList() else parseEntities(parsedJson)
        val storedUrls = parsed.firstOrNull { it.first == "連結" }?.second.orEmpty()
        val scannedUrls = extractUrls("${current?.rawText.orEmpty()}\n${current?.ocrText.orEmpty()}")
        val mergedUrls = (storedUrls + scannedUrls).distinctBy { it.lowercase().trimEnd('/') }
        val withUrls = parsed.filterNot { it.first == "連結" }.let { base ->
            if (mergedUrls.isNotEmpty()) base + ("連結" to mergedUrls) else base
        }
        if (eventRangeText == null && rawEventTimes.isNotEmpty()) {
            withUrls + ("活動時間" to rawEventTimes)
        } else {
            withUrls
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            LargeTopAppBar(
                scrollBehavior = scrollBehavior,
                title = {
                    val topBarItem = if (deleting) null else current
                    Column {
                        Text(
                            topBarItem?.title ?: "",
                            maxLines = if (isCollapsed) 1 else 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        topBarItem?.let { cur ->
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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (!deleting) current?.let { cur ->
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
                                    enabled = cur.status != "analyzing" && cur.id !in activeAnalysisIds,
                                    onClick = {
                                        showOverflowMenu = false
                                        requestReanalyze(cur)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (cur.archived) "取消封存" else "封存") },
                                    leadingIcon = {
                                        Icon(
                                            if (cur.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        val targetArchived = !cur.archived
                                        showOverflowMenu = false
                                        setItemArchived(cur.id, targetArchived)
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
        if (deleting) {
            Box(Modifier.padding(padding).fillMaxSize())
            return@Scaffold
        }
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
                        if (deleting) return@TextButton
                        deleting = true
                        showDeleteDialog = false
                        vm.delete(current)
                        vm.showHomeMessage("已刪除記憶")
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

        if (showNoteDialog) {
            AlertDialog(
                onDismissRequest = { showNoteDialog = false },
                title = { Text("備註") },
                text = {
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        placeholder = { Text("新增備註") },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val prevNote = current.note
                        val cleaned = noteDraft.trim()
                        showNoteDialog = false
                        if (cleaned != prevNote) {
                            vm.updateNote(current.id, cleaned)
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val result = snackbarHostState.showSnackbar(
                                    message = if (cleaned.isEmpty()) "已清除備註" else "已儲存備註",
                                    actionLabel = if (cleaned.isEmpty() && prevNote.isNotEmpty()) "復原" else null,
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    vm.updateNote(current.id, prevNote)
                                }
                            }
                        }
                    }) {
                        Text("儲存")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showNoteDialog = false }) {
                        Text("取消")
                    }
                }
            )
        }

        if (showAddTagDialog) {
            val cleanedTag = TagCodec.sanitize(tagDraft)
            val isDuplicate = cleanedTag.isNotEmpty() && TagCodec.contains(current.tagsCsv, cleanedTag)
            val matchesCategory = cleanedTag.isNotEmpty() && (
                cleanedTag.equals(current.category, ignoreCase = true) ||
                    (current.subcategory.isNotBlank() && cleanedTag.equals(current.subcategory, ignoreCase = true))
                )
            val atLimit = storedTags.size >= TagCodec.MAX_TAGS
            val isTagValid = cleanedTag.isNotEmpty() && !isDuplicate && !matchesCategory && !atLimit
            fun submitNewTag() {
                if (!isTagValid) return
                vm.addTag(current.id, cleanedTag)
                showAddTagDialog = false
                tagDraft = ""
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = "已新增標籤「$cleanedTag」",
                        duration = SnackbarDuration.Short
                    )
                }
            }
            AlertDialog(
                onDismissRequest = { showAddTagDialog = false },
                title = { Text("新增標籤") },
                text = {
                    OutlinedTextField(
                        value = tagDraft,
                        onValueChange = { raw ->
                            tagDraft = raw
                                .replace(",", "")
                                .replace("\r", "")
                                .replace("\n", "")
                                .take(TagCodec.MAX_TAG_LENGTH)
                        },
                        label = { Text("標籤名稱") },
                        placeholder = { Text("輸入標籤") },
                        singleLine = true,
                        isError = isDuplicate || matchesCategory || atLimit,
                        supportingText = {
                            Text(
                                when {
                                    atLimit -> "標籤數量已達上限（${TagCodec.MAX_TAGS} 個）"
                                    isDuplicate -> "此標籤已存在"
                                    matchesCategory -> "此標籤與目前分類名稱相同"
                                    else -> "${cleanedTag.length}/${TagCodec.MAX_TAG_LENGTH}"
                                }
                            )
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitNewTag() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = isTagValid,
                        onClick = { submitNewTag() }
                    ) {
                        Text("確定")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddTagDialog = false }) {
                        Text("取消")
                    }
                }
            )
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
            if (isAnalyzing || isQueued) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            if (isAnalyzing) "AI 分析中…" else "已排隊，等待 AI 分析…",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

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

            if (shot != null && shotExists) {
                val savingToGallery = shot in savingGalleryPaths
                OutlinedButton(
                    onClick = { vm.saveScreenshotToGallery(shot) },
                    enabled = !savingToGallery,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (savingToGallery) "儲存中…" else "存回圖庫")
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "✨ 摘要",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (summaryText.isNotEmpty()) {
                            IconButton(onClick = {
                                copyToClipboard(context, clipboard, summaryText, "已複製摘要")
                            }) {
                                Icon(
                                    Icons.Filled.ContentCopy,
                                    contentDescription = "複製摘要",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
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
                    if (current.analyzer == "none" && !isAnalyzing) {
                        FilledTonalButton(
                            onClick = { requestReanalyze(current) },
                            enabled = current.id !in activeAnalysisIds,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("使用 AI 分析")
                        }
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
                                                copyToClipboard(context, clipboard, code, "已複製：$code")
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
                            val isActionable = label == "地點" || label == "電話" || label == "連結"
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SelectionContainer {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .width(64.dp)
                                            .then(
                                                if (isActionable) Modifier.padding(top = 14.dp) else Modifier
                                            )
                                    )
                                }
                                if (isActionable) {
                                    val actionClickLabel = when (label) {
                                        "地點" -> "開啟地圖"
                                        "電話" -> "撥打電話"
                                        else -> "開啟連結"
                                    }
                                    val actionIcon = when (label) {
                                        "地點" -> Icons.Filled.LocationOn
                                        "電話" -> Icons.Filled.Phone
                                        else -> Icons.AutoMirrored.Filled.OpenInNew
                                    }
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        values.forEach { v ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .combinedClickable(
                                                        onClickLabel = actionClickLabel,
                                                        onLongClickLabel = "複製$label",
                                                        onClick = {
                                                            val intent = when (label) {
                                                                "地點" -> buildMapsIntent(v)
                                                                "電話" -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + v.filter { it.isDigit() || it == '+' }))
                                                                else -> {
                                                                    val raw = v.trim()
                                                                    val normalized = when {
                                                                        raw.startsWith("www.", ignoreCase = true) -> "https://$raw"
                                                                        else -> raw
                                                                    }
                                                                    val uri = Uri.parse(normalized)
                                                                    val scheme = uri.scheme
                                                                    if (scheme.equals("http", ignoreCase = true) ||
                                                                        scheme.equals("https", ignoreCase = true)
                                                                    ) {
                                                                        Intent(Intent.ACTION_VIEW, uri.normalizeScheme())
                                                                    } else {
                                                                        null
                                                                    }
                                                                }
                                                            }
                                                            if (intent == null) {
                                                                scope.launch {
                                                                    snackbarHostState.showSnackbar("無法開啟此連結")
                                                                }
                                                            } else {
                                                                safeStartActivity(context, intent) {
                                                                    scope.launch {
                                                                        snackbarHostState.showSnackbar("找不到可處理此操作的 App")
                                                                    }
                                                                }
                                                            }
                                                        },
                                                        onLongClick = {
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            val displayValue = if (v.length > 40) v.take(40) + "…" else v
                                                            copyToClipboard(context, clipboard, v, "已複製：$displayValue")
                                                        }
                                                    )
                                                    .padding(horizontal = 4.dp, vertical = 10.dp)
                                            ) {
                                                Text(
                                                    v,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    textDecoration = TextDecoration.Underline,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Icon(
                                                    actionIcon,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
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
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                detailActions.forEachIndexed { index, action ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .toggleable(
                                                value = action.done,
                                                role = Role.Checkbox,
                                                onValueChange = {
                                                    vm.toggleActionItem(current.id, index)
                                                }
                                            )
                                            .padding(horizontal = 4.dp, vertical = 8.dp)
                                    ) {
                                        Checkbox(
                                            checked = action.done,
                                            onCheckedChange = null
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = action.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (action.done) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            textDecoration = if (action.done) {
                                                TextDecoration.LineThrough
                                            } else {
                                                TextDecoration.None
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                        if (eventMillis != null) {
                            if (eventRangeText != null) {
                                Text(
                                    eventRangeText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = {
                                    safeStartActivity(
                                        context,
                                        buildCalendarInsertIntent(
                                            current.title, eventMillis, firstPlace, current.summary,
                                            endMillis = eventEndMillis, allDay = eventAllDay
                                        )
                                    ) {
                                        scope.launch { snackbarHostState.showSnackbar("找不到可開啟行事曆的 App") }
                                    }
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

            // 4. 「備註」card (tap to edit in dialog; empty shows placeholder 「新增備註」)
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.extraLarge)
                    .clickable(
                        onClickLabel = if (current.note.isBlank()) "新增備註" else "編輯備註"
                    ) {
                        noteDraft = current.note
                        showNoteDialog = true
                    }
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "備註",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (current.note.isNotBlank()) {
                        Text(
                            current.note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            "新增備註",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            // 5. Category dropdown/switching (+ archived status)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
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
                if (current.archived) {
                    FilterChip(
                        selected = true,
                        onClick = { setItemArchived(current.id, false) },
                        label = { Text("已封存") },
                        trailingIcon = {
                            Icon(
                                Icons.Outlined.Unarchive,
                                contentDescription = "取消封存",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        shape = RoundedCornerShape(24.dp),
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedTrailingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }

            // 6. Tags (borderless tonal chips with × remove + 「＋」 add chip)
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
                        InputChip(
                            selected = false,
                            onClick = { onTagClick(tag) },
                            label = { Text(tag) },
                            trailingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .clickable(
                                            role = Role.Button,
                                            onClickLabel = "移除"
                                        ) {
                                            removeTagWithUndo(current.id, tag)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "移除標籤 $tag",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            },
                            border = null,
                            colors = InputChipDefaults.inputChipColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                trailingIconColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f)
                            )
                        )
                    }
                    SuggestionChip(
                        onClick = {
                            if (storedTags.size >= TagCodec.MAX_TAGS) {
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar("標籤數量已達上限（${TagCodec.MAX_TAGS} 個）")
                                }
                            } else {
                                tagDraft = ""
                                showAddTagDialog = true
                            }
                        },
                        label = {
                            Text(if (detailTags.isEmpty()) "＋ 新增標籤" else "＋")
                        },
                        border = null,
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.semantics {
                            contentDescription = "新增標籤"
                        }
                    )
                }
            }

            // 7. Bottom AI hint text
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
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    if (scale <= 1f) {
                                        showFullImage = false
                                    }
                                },
                                onDoubleTap = {
                                    if (scale > 1f) {
                                        scale = 1f
                                        offsetX = 0f
                                        offsetY = 0f
                                    } else {
                                        scale = 2.5f
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                }
                            )
                        }
                ) {
                    AsyncImage(
                        model = fullShotImageRequest,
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
            val subcategoriesByCategory by vm.subcategoriesByCategory.collectAsStateWithLifecycle()
            var pickedCategory by remember { mutableStateOf(current.category) }
            var pickedSubcategory by remember { mutableStateOf(current.subcategory) }
            var showNewCategoryDialog by remember { mutableStateOf(false) }
            var newCategoryName by remember { mutableStateOf("") }
            var showNewSubcategoryDialog by remember { mutableStateOf(false) }
            var newSubcategoryName by remember { mutableStateOf("") }
            val sheetSubs = subcategoriesByCategory[pickedCategory].orEmpty()
            val displayedSubs = remember(sheetSubs, pickedSubcategory) {
                (sheetSubs + pickedSubcategory).filter { it.isNotBlank() }.distinct()
            }
            fun applyCategory(cat: String, sub: String) {
                val prevCat = current.category
                val prevSub = current.subcategory
                vm.updateCategory(current.id, cat, sub)
                showCategorySheet = false
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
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
            val analysisLanguage = remember { Prefs(context).analysisLanguage }
            val maxCategoryLength = AnalysisParser.maxCategoryLength(analysisLanguage)
            if (showNewCategoryDialog) {
                val trimmedCategory = newCategoryName.trim().take(maxCategoryLength)
                val isReservedCategory = AnalysisParser.isReservedCategory(trimmedCategory, analysisLanguage)
                val isCategoryValid = trimmedCategory.isNotEmpty() && !isReservedCategory
                fun submitNewCategory() {
                    if (!isCategoryValid) return
                    if (pickedCategory != trimmedCategory) {
                        pickedCategory = trimmedCategory
                        pickedSubcategory = if (trimmedCategory == current.category) current.subcategory else ""
                    }
                    showNewCategoryDialog = false
                }
                AlertDialog(
                    onDismissRequest = { showNewCategoryDialog = false },
                    title = { Text("新增分類") },
                    text = {
                        OutlinedTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it.take(maxCategoryLength) },
                            label = { Text("分類名稱") },
                            singleLine = true,
                            isError = isReservedCategory,
                            supportingText = if (isReservedCategory) {
                                { Text("此名稱為系統保留，請使用其他名稱") }
                            } else null,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitNewCategory() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        TextButton(
                            enabled = isCategoryValid,
                            onClick = { submitNewCategory() }
                        ) {
                            Text("確定")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showNewCategoryDialog = false }) {
                            Text("取消")
                        }
                    }
                )
            }
            if (showNewSubcategoryDialog) {
                val trimmedSubcategory = newSubcategoryName.trim().take(maxCategoryLength)
                val isReservedSubcategory = AnalysisParser.isReservedSubcategory(trimmedSubcategory, analysisLanguage)
                val isSubcategoryValid = trimmedSubcategory.isNotEmpty() && !isReservedSubcategory
                fun submitNewSubcategory() {
                    if (!isSubcategoryValid) return
                    pickedSubcategory = trimmedSubcategory
                    showNewSubcategoryDialog = false
                }
                AlertDialog(
                    onDismissRequest = { showNewSubcategoryDialog = false },
                    title = { Text("新增子分類") },
                    text = {
                        OutlinedTextField(
                            value = newSubcategoryName,
                            onValueChange = { newSubcategoryName = it.take(maxCategoryLength) },
                            label = { Text("子分類名稱") },
                            singleLine = true,
                            isError = isReservedSubcategory,
                            supportingText = if (isReservedSubcategory) {
                                { Text("此名稱為系統保留，請使用其他名稱") }
                            } else null,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitNewSubcategory() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        TextButton(
                            enabled = isSubcategoryValid,
                            onClick = { submitNewSubcategory() }
                        ) {
                            Text("確定")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showNewSubcategoryDialog = false }) {
                            Text("取消")
                        }
                    }
                )
            }
            val categorySheetState = androidx.compose.material3.rememberModalBottomSheetState(
                skipPartiallyExpanded = true
            )
            ModalBottomSheet(
                onDismissRequest = { showCategorySheet = false },
                sheetState = categorySheetState
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("更改分類", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items((usedCategories + current.category + pickedCategory).distinct()) { c ->
                            val selected = pickedCategory == c
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (pickedCategory != c) {
                                        pickedCategory = c
                                        pickedSubcategory = if (c == current.category) current.subcategory else ""
                                    }
                                },
                                label = { Text(c) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                } else null
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    newCategoryName = ""
                                    showNewCategoryDialog = true
                                },
                                label = { Text("＋ 新增分類") }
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
                            val selected = pickedSubcategory.isBlank()
                            FilterChip(
                                selected = selected,
                                onClick = { pickedSubcategory = "" },
                                label = { Text("無子分類") },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                } else null
                            )
                        }
                        items(displayedSubs) { s ->
                            val selected = pickedSubcategory == s
                            FilterChip(
                                selected = selected,
                                onClick = { pickedSubcategory = s },
                                label = { Text(s) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                } else null
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    newSubcategoryName = ""
                                    showNewSubcategoryDialog = true
                                },
                                label = { Text("＋ 新增子分類") }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = {
                            if (pickedCategory == current.category && pickedSubcategory == current.subcategory) {
                                showCategorySheet = false
                            } else {
                                applyCategory(pickedCategory, pickedSubcategory)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("完成")
                    }
                }
            }
        }
    }
}

private fun analyzerLabel(analyzer: String): String = when (analyzer) {
    "cloud" -> "雲端 AI"
    "mediapipe" -> "本地模型"
    "none" -> "未分析"
    else -> analyzer
}

private fun parseEntities(obj: JSONObject): List<Pair<String, List<String>>> {
    val labels = mapOf(
        "dates" to "日期", "places" to "地點", "people" to "人物", "phones" to "電話", "urls" to "連結"
    )
    return labels.entries.mapNotNull { (key, label) ->
        val arr = obj.optJSONArray(key) ?: return@mapNotNull null
        val values = (0 until arr.length()).mapNotNull { i ->
            arr.optString(i).takeIf { it.isNotBlank() }
        }
        if (values.isEmpty()) null else label to values
    }
}

private fun shareItem(scope: CoroutineScope, context: Context, item: MemoryItem) {
    val path = item.screenshotPath
    val file = if (path != null) File(path) else null
    scope.launch {
        val exists = withContext(Dispatchers.IO) { file?.exists() == true }
        if (file != null && exists) {
            // 分享截圖本身，唔係 OCR 文字
            val uri = try {
                androidx.core.content.FileProvider.getUriForFile(
                    context, context.packageName + ".fileprovider", file
                )
            } catch (e: IllegalArgumentException) {
                android.util.Log.w("PigeonUI", "Cannot create share URI", e)
                return@launch
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = if (file.extension.equals("png", ignoreCase = true)) "image/png" else "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TITLE, item.title)
                clipData = ClipData.newUri(context.contentResolver, item.title, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            safeStartActivity(context, Intent.createChooser(intent, "分享截圖"))
        } else {
            val title = item.title.trim()
            val body = item.summary.trim().ifBlank { item.rawText.trim() }
            val text = when {
                title.isBlank() -> body
                body.isBlank() || body == title -> title
                else -> "$title\n$body"
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            safeStartActivity(context, Intent.createChooser(intent, "分享記憶"))
        }
    }
}
