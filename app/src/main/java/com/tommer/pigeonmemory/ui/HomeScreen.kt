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
    val counts by vm.categoryCounts.collectAsStateWithLifecycle()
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

    val idsWithCodes by produceState<Set<Long>>(initialValue = emptySet(), items) {
        value = withContext(Dispatchers.Default) {
            items.filter { codesOf(it.entitiesJson).isNotEmpty() }.map { it.id }.toSet()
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
                    val hadCodes = ids.any { it in idsWithCodes }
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
                        val cornerRadius by animateDpAsState(
                            targetValue = if (selected) 12.dp else 24.dp,
                            label = "filterCategoryChipCorner"
                        )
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
                            shape = RoundedCornerShape(cornerRadius),
                            border = null,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            val cornerRadius by animateDpAsState(
                                targetValue = if (selected) 12.dp else 24.dp,
                                label = "filterSubcategoryChipCorner"
                            )
                            FilterChip(
                                selected = selected,
                                onClick = { stagedSubcategory = s },
                                label = { Text(if (s == "全部") "全部小分類" else s) },
                                shape = RoundedCornerShape(cornerRadius),
                                border = null,
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            val cornerRadius by animateDpAsState(
                                targetValue = if (selected) 12.dp else 24.dp,
                                label = "filterSourceChipCorner"
                            )
                            FilterChip(
                                selected = selected,
                                onClick = { stagedAppFilter = app },
                                label = {
                                    Text(
                                        if (app == "全部") "全部來源"
                                        else displaySourceLabel(context, app)
                                    )
                                },
                                shape = RoundedCornerShape(cornerRadius),
                                border = null,
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    FilledTonalButton(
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
                val visibleItems = remember(items, visibleCount) { items.take(visibleCount) }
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
                    items(visibleItems, key = { it.id }, contentType = { "memory" }) { item ->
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
    item: MemoryListItem,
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
                    val imageRequest = remember(shotPath) {
                        ImageRequest.Builder(context)
                            .data(shotPath)
                            .size(256)
                            .memoryCacheKey(MemoryCache.Key("thumb:$shotPath"))
                            .allowRgb565(true)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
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
