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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.rememberBottomSheetScaffoldState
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
import coil.request.ImageRequest
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.capture.ForegroundAppResolver
import com.tommer.pigeonmemory.capture.ScreenshotJobService
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.codesOf
import com.tommer.pigeonmemory.util.buildCalendarInsertIntent
import com.tommer.pigeonmemory.util.buildMapsIntent
import com.tommer.pigeonmemory.util.eventEndTimeOf
import com.tommer.pigeonmemory.util.eventTimeOf
import com.tommer.pigeonmemory.util.parseEventTimeMillis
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

private fun formatTime(ms: Long): String {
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
fun HomeScreen(
    onOpenItem: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    initialQuery: String? = null,
    onQueryConsumed: () -> Unit = {}
) {
    val vm: MemoryViewModel = viewModel()
    val items by vm.items.collectAsStateWithLifecycle()
    val allItems by vm.allItems.collectAsStateWithLifecycle()
    val isLoading by vm.isLoading.collectAsStateWithLifecycle()

    val query by vm.query.collectAsStateWithLifecycle()
    val category by vm.category.collectAsStateWithLifecycle()
    val subcategory by vm.subcategory.collectAsStateWithLifecycle()
    val appFilter by vm.appFilter.collectAsStateWithLifecycle()
    LaunchedEffect(initialQuery) {
        if (!initialQuery.isNullOrBlank()) {
            vm.query.value = initialQuery
            onQueryConsumed()
        }
    }
    val usedCategories by vm.categories.collectAsStateWithLifecycle()
    val sourceApps by vm.sourceApps.collectAsStateWithLifecycle()
    val allCategories = usedCategories
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val homeMessage by vm.homeMessage.collectAsStateWithLifecycle()
    LaunchedEffect(homeMessage) {
        homeMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.consumeHomeMessage()
        }
    }
    LaunchedEffect(items.isNotEmpty()) {
        val prefs = Prefs(context)
        if (items.isNotEmpty() && !prefs.multiSelectHintShown) {
            prefs.multiSelectHintShown = true
            snackbarHostState.showSnackbar("長按記憶可多選")
        }
    }
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            CaptureCoordinator.captureManualImage(context, uri)
        }
    }

    // 分類數量：一律由未篩選清單計算，揀咗分類都唔會令其他數字變 0
    val counts = remember(allItems) { allItems.groupingBy { it.category }.eachCount() }
    val topCategories = remember(allCategories, counts) {
        allCategories
            .filter { it != "全部" && it != "最愛" }
            .sortedByDescending { counts[it] ?: 0 }
            .take(4)
    }
    val homeCategories = remember(topCategories, category) {
        if (category != "全部" && category != "最愛" && category !in topCategories) {
            topCategories + category
        } else {
            topCategories
        }
    }
    val categoryRowState = rememberLazyListState()
    // 套用篩選後，主畫面分類列自動滾到選中分類。
    LaunchedEffect(category, homeCategories) {
        val index = when (category) {
            "全部" -> 0
            "最愛" -> homeCategories.size + 1
            else -> homeCategories.indexOf(category)
        }
        if (index >= 0) categoryRowState.animateScrollToItem(index)
    }

    // 「篩選」面板
    var showFilterSheet by remember { mutableStateOf(false) }

    // 長接多選模式
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedIds by rememberSaveable(
        stateSaver = androidx.compose.runtime.saveable.listSaver<Set<Long>, Long>(
            save = { it.toList() },
            restore = { it.toSet() }
        )
    ) { mutableStateOf<Set<Long>>(emptySet()) }
    var showDeleteSelectedDialog by remember { mutableStateOf(false) }
    fun exitSelection() { selectionMode = false; selectedIds = emptySet() }

    // 篩選或列表變更時只保留目前可見項目，避免操作隱藏或已刪除的記憶。
    LaunchedEffect(selectionMode, items, query, category, subcategory, appFilter) {
        if (selectionMode) {
            selectedIds = selectedIds.intersect(items.map { it.id }.toSet())
            if (selectedIds.isEmpty()) selectionMode = false
        }
    }

    // 返回鍵：只在需要攔截時啟用，讓系統於其他情況正常顯示預測返回手勢動畫。
    // 攔截時維持：退出多選 → 清除篩選 → 雙撳退出 App。
    var lastBackAt by remember { mutableStateOf(0L) }
    var backExitWindowOpen by remember { mutableStateOf(false) }
    LaunchedEffect(lastBackAt) {
        if (lastBackAt != 0L) {
            delay(2000)
            backExitWindowOpen = false
        }
    }
    val filtersActive = query.isNotBlank() || category != "全部" ||
        subcategory != "全部" || appFilter != "全部"
    BackHandler(
        enabled = selectionMode || filtersActive || backExitWindowOpen
    ) {
        when {
            selectionMode -> exitSelection()
            filtersActive -> {
                vm.query.value = ""
                vm.category.value = "全部"
                vm.subcategory.value = "全部"
                vm.appFilter.value = "全部"
                scope.launch { snackbarHostState.showSnackbar("已清除篩選") }
            }
            System.currentTimeMillis() - lastBackAt < 2000 -> {
                backExitWindowOpen = false
                (context as? android.app.Activity)?.finish()
            }
            else -> {
                lastBackAt = System.currentTimeMillis()
                backExitWindowOpen = true
                Toast.makeText(context, "再按一次返回鍵退出", Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (showDeleteSelectedDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteSelectedDialog = false },
            title = { Text("刪除 ${selectedIds.size} 則記憶？") },
            text = { Text("刪除後無法復原。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteSelectedDialog = false
                    val ids = selectedIds.toList()
                    val hadCodes = items.any { it.id in ids && codesOf(it.entitiesJson).isNotEmpty() }
                    vm.deleteAll(ids)
                    exitSelection()
                    if (hadCodes) {
                        scope.launch { snackbarHostState.showSnackbar("已移除取餐號通知") }
                    }
                }) { Text("刪除") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSelectedDialog = false }) { Text("取消") }
            }
        )
    }

    if (showFilterSheet) {
        // 面板內先保留暫存選項；只有「完成」或「清除篩選」會寫回 ViewModel。
        var stagedCategory by remember { mutableStateOf(category) }
        var stagedSubcategory by remember { mutableStateOf(subcategory) }
        var stagedAppFilter by remember { mutableStateOf(appFilter) }
        // 小分類由全量清單即時衍生，切換大分類即時讀取，唔經查詢、唔會閃空狀態。
        val subcategoriesByCategory by vm.subcategoriesByCategory.collectAsStateWithLifecycle()
        val stagedSubcategories = subcategoriesByCategory[stagedCategory].orEmpty()
        val sheetCategoryOptions = remember(allCategories) {
            listOf("全部") + allCategories
        }
        val sheetSubcategoryOptions = remember(stagedCategory, stagedSubcategories) {
            if (stagedCategory != "全部" && stagedCategory != "最愛") {
                listOf("全部") + stagedSubcategories
            } else {
                listOf("全部")
            }
        }
        val sheetSourceOptions = remember(sourceApps) {
            listOf("全部") + sourceApps
        }

        val filterSheetState = androidx.compose.material3.rememberModalBottomSheetState(
            skipPartiallyExpanded = true
        )
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = filterSheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("篩選", style = MaterialTheme.typography.titleMedium)

                Text(
                    "大分類",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    sheetCategoryOptions.forEach { c ->
                        val selected = stagedCategory == c
                        FilterChip(
                            selected = selected,
                            onClick = {
                                stagedCategory = c
                                stagedSubcategory = "全部"
                            },
                            label = {
                                Text(
                                    when (c) {
                                        "全部" -> "全部"
                                        else -> "$c ${counts[c] ?: 0}"
                                    }
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                // 小分類區塊固定顯示；選定大分類後才加入該分類的小分類晶片。
                Text(
                    "小分類",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                // 預留兩行高度，切換大分類時面板高度唔跳。
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (stagedCategory != "全部" && stagedCategory != "最愛" &&
                        subcategoriesByCategory.isNotEmpty() && stagedSubcategories.isEmpty()
                    ) {
                        Text(
                            "此大分類暫無小分類資料。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        sheetSubcategoryOptions.forEach { s ->
                            val selected = stagedSubcategory == s
                            FilterChip(
                                selected = selected,
                                onClick = { stagedSubcategory = s },
                                label = { Text(if (s == "全部") "全部小分類" else s) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }

                Text(
                    "來源",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (sourceApps.isEmpty()) {
                    Text(
                        "暫無來源 App 資料。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        sheetSourceOptions.forEach { app ->
                            val selected = stagedAppFilter == app
                            FilterChip(
                                selected = selected,
                                onClick = { stagedAppFilter = app },
                                label = {
                                    Text(
                                        if (app == "全部") "全部來源"
                                        else displaySourceLabel(context, app)
                                    )
                                },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            stagedCategory = "全部"
                            stagedSubcategory = "全部"
                            stagedAppFilter = "全部"
                            vm.category.value = "全部"
                            vm.subcategory.value = "全部"
                            vm.appFilter.value = "全部"
                            showFilterSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("清除篩選") }
                    Button(
                        onClick = {
                            vm.category.value = stagedCategory
                            vm.subcategory.value = stagedSubcategory
                            vm.appFilter.value = stagedAppFilter
                            showFilterSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("完成") }
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!selectionMode) {
                FloatingActionButton(onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }) {
                    Icon(Icons.Filled.Add, contentDescription = "手動加圖")
                }
            }
        },
        topBar = {
            // 兩者都是標準 TopAppBar，因此高度相同；AnimatedContent 只交換內容，
            // 不會令 Scaffold 下方內容在切換時上下跳動。
            AnimatedContent(
                targetState = selectionMode,
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
                transitionSpec = {
                    (
                        fadeIn(animationSpec = tween(220)) +
                            slideInVertically(
                                animationSpec = tween(220),
                                initialOffsetY = { height -> -height / 6 }
                            )
                        ).togetherWith(
                        fadeOut(animationSpec = tween(220)) +
                            slideOutVertically(
                                animationSpec = tween(220),
                                targetOffsetY = { height -> height / 6 }
                            )
                    )
                },
                contentKey = { it },
                label = "homeTopBar"
            ) { selecting ->
                if (selecting) {
                    TopAppBar(
                        title = { Text("已選 ${selectedIds.size} 項") },
                        navigationIcon = {
                            IconButton(onClick = { exitSelection() }) {
                                Icon(Icons.Filled.Close, contentDescription = "取消選取")
                            }
                        },
                        actions = {
                            val allPinned = selectedIds.isNotEmpty() &&
                                items.filter { it.id in selectedIds }.all { it.pinned }
                            TextButton(onClick = {
                                selectedIds = if (selectedIds.size == items.size) emptySet()
                                else items.map { it.id }.toSet()
                                if (selectedIds.isEmpty()) selectionMode = false
                            }) { Text(if (selectedIds.size == items.size && items.isNotEmpty()) "取消全選" else "全選") }
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    vm.setPinnedAll(selectedIds.toList(), !allPinned)
                                },
                                enabled = selectedIds.isNotEmpty()
                            ) {
                                Icon(
                                    if (allPinned) Icons.Outlined.StarBorder else Icons.Filled.Star,
                                    contentDescription = if (allPinned) "取消最愛" else "加入最愛"
                                )
                            }
                            IconButton(
                                onClick = { showDeleteSelectedDialog = true },
                                enabled = selectedIds.isNotEmpty()
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "刪除所選",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    )
                } else {
                    TopAppBar(
                        title = { Text("鴿子記憶倉") },
                        actions = {
                            IconButton(onClick = onOpenSettings) {
                                Icon(Icons.Filled.Settings, contentDescription = "設定")
                            }
                        }
                    )
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {

            // M3 搜尋欄 + 篩選按鈕（子分類／來源 App 於「篩選」面板內）
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                TextField(
                    value = query,
                    onValueChange = { vm.query.value = it },
                    label = { Text("搜尋記憶") },
                    placeholder = { Text("輸入關鍵字") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { vm.query.value = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "清除搜尋")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                val filterApplied = category != "全部" ||
                    subcategory != "全部" || appFilter != "全部"
                FilledTonalIconButton(onClick = { showFilterSheet = true }) {
                    BadgedBox(
                        badge = { if (filterApplied) { Badge() } }
                    ) {
                        Icon(
                            Icons.Filled.FilterList,
                            contentDescription = if (filterApplied) "篩選（已套用）" else "篩選"
                        )
                    }
                }
            }

            // 常用大分類維持單行橫向捲動；目前選取但不在前五名者亦會顯示。
            LazyRow(
                state = categoryRowState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                items(homeCategories, key = { "home_category_$it" }) { c ->
                    val selected = category == c
                    val cornerRadius by animateDpAsState(
                        targetValue = if (selected) 12.dp else 24.dp,
                        label = "categoryChipRadius"
                    )
                    FilterChip(
                        selected = selected,
                        onClick = {
                            vm.category.value = if (category == c) "全部" else c
                            vm.subcategory.value = "全部"
                        },
                        label = { Text("$c ${counts[c] ?: 0}") },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else null,
                        shape = RoundedCornerShape(cornerRadius),
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
                item(key = "category_more") {
                    FilterChip(
                        selected = false,
                        onClick = { showFilterSheet = true },
                        label = { Text("更多") },
                        trailingIcon = {
                            Icon(
                                Icons.Filled.ExpandMore,
                                contentDescription = null,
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
                item(key = "category_favorites") {
                    val selected = category == "最愛"
                    val cornerRadius by animateDpAsState(
                        targetValue = if (selected) 12.dp else 24.dp,
                        label = "favoriteChipRadius"
                    )
                    FilterChip(
                        selected = selected,
                        onClick = {
                            vm.category.value = if (category == "最愛") "全部" else "最愛"
                            vm.subcategory.value = "全部"
                        },
                        label = { Text("最愛") },
                        leadingIcon = {
                            Icon(
                                if (selected) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        shape = RoundedCornerShape(cornerRadius),
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }

            // 大分類已由上方列顯示；這裡只保留可個別移除的小分類與來源篩選。
            if (subcategory != "全部" || appFilter != "全部") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    if (subcategory != "全部") {
                        FilterChip(
                            selected = true,
                            onClick = { vm.subcategory.value = "全部" },
                            label = { Text("小分類：$subcategory") },
                            trailingIcon = {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "清除小分類篩選",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }

                    if (appFilter != "全部") {
                        FilterChip(
                            selected = true,
                            onClick = { vm.appFilter.value = "全部" },
                            label = { Text("來源：${displaySourceLabel(context, appFilter)}") },
                            trailingIcon = {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "清除來源篩選",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }


            if (isLoading && items.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularWavyProgressIndicator()
                }
            } else if (items.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.PhotoLibrary,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        val filtering = query.isNotBlank() || category != "全部" ||
                            subcategory != "全部" || appFilter != "全部"
                        Text(
                            if (filtering) "找不到符合的記憶" else "尚無記憶",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (filtering) "請嘗試更改搜尋字詞，或清除篩選條件。"
                            else "開啟截圖監聽可自動存入新截圖，也可點按右下角「＋」快速擷取圖片。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        if (filtering) {
                            Button(onClick = {
                                vm.query.value = ""
                                vm.category.value = "全部"
                                vm.subcategory.value = "全部"
                                vm.appFilter.value = "全部"
                            }) { Text("清除篩選") }
                            Spacer(Modifier.height(8.dp))
                        }
                        OutlinedButton(onClick = onOpenSettings) { Text("前往設定") }
                    }
                }
            } else {
                val listState = rememberLazyListState()
                var visibleCount by remember { mutableStateOf(10) }
                val visibleItems = items.take(visibleCount)
                LaunchedEffect(category, subcategory, appFilter, query) {
                    visibleCount = 10
                    listState.scrollToItem(0)
                }
                LaunchedEffect(listState, items.size) {
                    snapshotFlow {
                        val layoutInfo = listState.layoutInfo
                        val lastVisibleIndex =
                            layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                        layoutInfo.totalItemsCount > 0 &&
                            lastVisibleIndex >= layoutInfo.totalItemsCount - 3
                    }.collect { nearEnd ->
                        if (nearEnd && visibleCount < items.size) {
                            visibleCount = (visibleCount + 10).coerceAtMost(items.size)
                        }
                    }
                }
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 80.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    items(visibleItems, key = { it.id }) { item ->
                        MemoryCard(
                            item,
                            modifier = Modifier.animateItem(placementSpec = null),
                            selectionMode = selectionMode,
                            selected = item.id in selectedIds,
                            onClick = {
                                if (selectionMode) {
                                    selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                                    if (selectedIds.isEmpty()) selectionMode = false
                                } else {
                                    onOpenItem(item.id)
                                }
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectionMode = true
                                selectedIds = selectedIds + item.id
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)
@Composable
private fun MemoryCard(
    item: MemoryItem,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val actions = remember(item.id, item.actionItemsCsv) { item.actionItems() }


    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .combinedClickable(
                onClickLabel = "開啟記憶",
                onLongClickLabel = "選取",
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics(mergeDescendants = true) {
            if (selectionMode) {
                this.selected = selected
                role = Role.Checkbox
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
            Row {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            item.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.pinned) {
                            Spacer(Modifier.size(4.dp))
                            Icon(
                                Icons.Filled.Star, contentDescription = "最愛",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    if (item.status == "analyzing") {
                        Spacer(Modifier.height(8.dp))
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "AI 分析中…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (item.summary.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            item.summary.trimStart().removePrefix("•").trimStart(),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 13.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (item.status != "analyzing" && item.analyzer == "none") {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "待 AI 補充分析",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (item.subcategory.isNotBlank()) "${item.category} · ${item.subcategory}" else item.category,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(5.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val secondaryInfoColor =
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        Icon(
                            Icons.Filled.Language,
                            contentDescription = null,
                            tint = secondaryInfoColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "${displaySourceLabel(context, item)} · ${formatTime(item.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            color = secondaryInfoColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (actions.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = MaterialTheme.shapes.extraLarge,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Checklist,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        "${actions.size} 事項",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
                val shotPath = item.screenshotPath
                if (!shotPath.isNullOrBlank()) {
                    Spacer(Modifier.size(12.dp))
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(shotPath)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceVariant),
                        error = ColorPainter(MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier
                            .size(76.dp, 84.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .border(
                                width = 0.75.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                shape = MaterialTheme.shapes.medium
                            )
                    )
                }
            }
            }
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        .semantics {
                            stateDescription = if (selected) "已選取" else "未選取"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (selected) Icons.Filled.Check else Icons.Filled.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(if (selected) 16.dp else 20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)
@Composable
fun DetailScreen(itemId: Long, onBack: () -> Unit, onTagClick: (String) -> Unit = {}) {
    val vm: MemoryViewModel = viewModel()
    val context = LocalContext.current
    val itemState by remember(itemId) {
        vm.observeItem(itemId).map { DetailItemState.Loaded(it) }
    }.collectAsStateWithLifecycle<DetailItemState>(initialValue = DetailItemState.Loading)
    val item = (itemState as? DetailItemState.Loaded)?.item
    val usedCategories by vm.categories.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCategorySheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showFullImage by remember(itemId) { mutableStateOf(false) }

    // 附註：本地狀態為唯一真實來源，item.note 只在首次載入時同步一次，
    // 避免「本地改 → DB 改 → item.note 改 → 覆寫本地」的無限循環。
    var noteText by rememberSaveable(itemId) { mutableStateOf<String?>(null) }
    var lastSavedNote by remember(itemId) { mutableStateOf<String?>(null) }
    LaunchedEffect(item?.id, item?.note) {
        val loaded = (itemState as? DetailItemState.Loaded)?.item
        if (noteText == null && loaded != null) {
            noteText = loaded.note
            lastSavedNote = loaded.note
        }
    }
    // 停止輸入 800ms 後才寫入資料庫
    LaunchedEffect(noteText) {
        val text = noteText ?: return@LaunchedEffect
        if (text == lastSavedNote) return@LaunchedEffect
        delay(800)
        val target = (itemState as? DetailItemState.Loaded)?.item ?: return@LaunchedEffect
        vm.updateNote(target, text)
        lastSavedNote = text
    }
    // 離開頁面即補存未寫入的內容
    DisposableEffect(itemId) {
        onDispose {
            val text = noteText
            val target = (itemState as? DetailItemState.Loaded)?.item
            if (text != null && target != null && text != lastSavedNote) {
                vm.updateNote(target, text)
            }
        }
    }

    var showOverflowMenu by remember { mutableStateOf(false) }
    val scaffoldState = rememberBottomSheetScaffoldState()
    val current = item
    val peekHeight = if (current != null && current.status != "analyzing") 150.dp else 0.dp

    val detailPrefs = remember { Prefs(context) }
    val removeOriginalAfterAnalyze = remember { detailPrefs.removeOriginalAfterAnalyze }
    val shot = current?.screenshotPath
    val shotExists = remember(current?.id, shot) {
        shot?.let { File(it).exists() } == true
    }
    val entities = remember(current?.id, current?.entitiesJson) {
        current?.let { parseEntities(it.entitiesJson) } ?: emptyList()
    }
    val codes = remember(current?.id, current?.entitiesJson) {
        current?.let { codesOf(it.entitiesJson) } ?: emptyList()
    }
    val otherEntities = remember(entities) { entities.filter { it.first != "代碼" } }
    val detailActions = remember(current?.id, current?.actionItemsCsv) {
        current?.actionItems() ?: emptyList()
    }
    val detailTags = remember(current?.id, current?.tagsCsv, current?.category, current?.subcategory) {
        current?.let { it.tags().filter { t -> t != it.category && t != it.subcategory } } ?: emptyList()
    }
    val firstPlace = remember(current?.id, current?.entitiesJson) {
        current?.let {
            try {
                JSONObject(it.entitiesJson).optJSONArray("places")
                    ?.optString(0)?.takeIf { s -> s.isNotBlank() }
            } catch (e: Exception) { null }
        }
    }
    val eventTime = remember(current?.id, current?.entitiesJson) {
        current?.let { eventTimeOf(it.entitiesJson) }
    }
    val eventMillis = remember(eventTime) { eventTime?.let { parseEventTimeMillis(it) } }
    val eventEndTime = remember(current?.id, current?.entitiesJson) {
        current?.let { eventEndTimeOf(it.entitiesJson) }
    }
    val eventEndMillis = remember(eventEndTime) {
        eventEndTime?.let { parseEventTimeMillis(it) }
    }
    val eventAllDay = eventTime?.length == 10
    val eventRangeText = remember(eventTime, eventEndTime) {
        fun formatEventValue(value: String): String? =
            parseEventTimeMillis(value)?.let { millis ->
                val pattern = if (value.length == 10) "M月d日" else "M月d日 HH:mm"
                SimpleDateFormat(pattern, Locale.CHINESE).format(Date(millis))
            }
        val startText = eventTime?.let { formatEventValue(it) }
        val endText = eventEndTime?.let { formatEventValue(it) }
        if (startText == null) null
        else "活動時間：" + startText + (endText?.let { " – $it" } ?: "")
    }

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        sheetPeekHeight = peekHeight,
        sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        sheetContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        sheetDragHandle = { BottomSheetDefaults.DragHandle() },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            current?.title ?: "",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                        current?.let { cur ->
                            Text(
                                listOf(
                                    displaySourceLabel(context, cur),
                                    formatTime(cur.createdAt)
                                ).filter { it.isNotBlank() }.joinToString(" · "),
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
                        IconButton(onClick = { shareItem(context, cur) }) {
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
        },
        sheetContent = {
            if (current != null && current.status != "analyzing") {
                val summaryText = current.summary.trim()
                val summaryLines = remember(summaryText) {
                    summaryText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                }
                val summaryStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.5.sp,
                    lineHeight = 23.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val isExpanded = scaffoldState.bottomSheetState.targetValue == SheetValue.Expanded ||
                    scaffoldState.bottomSheetState.currentValue == SheetValue.Expanded

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .navigationBarsPadding()
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // ✨ 摘要 (Collapsed peek shows heading + first 2 lines; Expanded shows full bullets)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "✨ 摘要",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (summaryLines.isNotEmpty()) {
                            SelectionContainer {
                                if (!isExpanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        summaryLines.take(2).forEach { line ->
                                            Text(
                                                line.removePrefix("•").trim(),
                                                style = summaryStyle,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                } else if (summaryLines.any { it.startsWith("•") }) {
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

                    // Extracted-info card (codes / entities / event time / action items + 加入行事曆 primary button)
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

                    // Save screenshot back to gallery if configured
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

                    // Category switching row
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
                            }
                        )
                    }

                    // Tags FlowRow (borderless tonal chips)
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

                    // Note (附註) as borderless rounded filled field
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "附註",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextField(
                            value = noteText.orEmpty(),
                            onValueChange = { noteText = it },
                            placeholder = { Text("為該記憶新增附註") },
                            shape = MaterialTheme.shapes.extraLarge,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text(
                        "由 AI 產生，內容僅供參考 · 分析：${analyzerLabel(current.analyzer)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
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
            return@BottomSheetScaffold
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
            return@BottomSheetScaffold
        }

        // Main content: full aspect-ratio screenshot (vertically scrollable) or non-image header fallback
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = padding.calculateTopPadding(), bottom = peekHeight)
        ) {
            if (shot != null && shotExists) {
                AsyncImage(
                    model = File(shot),
                    contentDescription = "截圖，點按以查看大圖",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .clickable { showFullImage = true }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        current.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        listOf(
                            displaySourceLabel(context, current),
                            formatTime(current.createdAt)
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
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
                        model = File(shot),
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

/** 來源顯示名：舊資料可能存咗 package 名，顯示時即時 resolve 成 app 名。 */
private val appLabelCache = java.util.concurrent.ConcurrentHashMap<String, String>()

private fun displaySourceLabel(context: Context, rawLabel: String): String {
    if (rawLabel.isBlank() || !rawLabel.contains(".")) return rawLabel
    appLabelCache[rawLabel]?.let { return it }
    val resolved = try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(rawLabel, 0)).toString()
    } catch (e: Exception) { rawLabel }
    appLabelCache[rawLabel] = resolved
    return resolved
}

private fun displaySourceLabel(context: Context, item: MemoryItem): String {
    val label = item.sourceLabel
    if (label.isBlank() || !label.contains(".")) return label
    return displaySourceLabel(context, item.sourcePackage.ifBlank { label })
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

private fun safeStartActivity(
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

private fun shareItem(context: Context, item: MemoryItem) {
    val path = item.screenshotPath
    val file = if (path != null) File(path) else null
    if (file != null && file.exists()) {
        // 分享截圖本身，唔係 OCR 文字
        val uri = try {
            androidx.core.content.FileProvider.getUriForFile(
                context, context.packageName + ".fileprovider", file
            )
        } catch (e: IllegalArgumentException) {
            android.util.Log.w("PigeonUI", "Cannot create share URI", e)
            return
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
