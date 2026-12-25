@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.tommer.pigeonmemory.ui

import android.app.Activity
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import coil.compose.AsyncImage
import coil.memory.MemoryCache
import coil.request.ImageRequest
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.data.MemoryListItem
import com.tommer.pigeonmemory.util.Prefs

private const val FILTER_ALL = "全部"
private const val FILTER_FAVORITES = "最愛"
private const val CATEGORY_UNCATEGORIZED = "待分類"

@Composable
private fun displayCategoryLabel(category: String): String = when (category) {
    FILTER_ALL -> stringResource(R.string.home_category_all)
    FILTER_FAVORITES -> stringResource(R.string.home_category_favorites)
    CATEGORY_UNCATEGORIZED -> stringResource(R.string.home_category_uncategorized)
    "其他" -> stringResource(R.string.home_category_other)
    "Other" -> stringResource(R.string.home_category_other)
    else -> category
}

@OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)
@Composable
fun HomeScreen(
    vm: MemoryViewModel,
    onOpenItem: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenArchive: () -> Unit,
    initialQuery: String? = null,
    onQueryConsumed: () -> Unit = {}
) {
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
            vm.category.value = FILTER_ALL
            vm.subcategory.value = FILTER_ALL
            vm.appFilter.value = FILTER_ALL
            onQueryConsumed()
        }
    }
    val filterCategories by vm.filterCategories.collectAsStateWithLifecycle()
    val sourceApps by vm.sourceApps.collectAsStateWithLifecycle()
    val pendingIds by vm.pendingIds.collectAsStateWithLifecycle()
    val showOriginalCleanupPrompt by vm.showOriginalCleanupPrompt.collectAsStateWithLifecycle()
    val ingestedOriginals = if (showOriginalCleanupPrompt) {
        vm.ingestedOriginals.collectAsStateWithLifecycle().value
    } else {
        emptyList()
    }
    val originalCount = remember(ingestedOriginals) {
        ingestedOriginals.distinctBy { it.uri }.size
    }
    val launchOriginalsCleanup = rememberOriginalsCleanupLauncher(vm)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, showOriginalCleanupPrompt) {
        if (!showOriginalCleanupPrompt) {
            onDispose { }
        } else {
            var hasPaused = false
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> hasPaused = true
                    Lifecycle.Event.ON_RESUME -> {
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
    }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val homeMessage by vm.homeMessage.collectAsStateWithLifecycle()
    LaunchedEffect(homeMessage) {
        homeMessage?.let {
            try {
                snackbarHostState.showSnackbar(it)
            } finally {
                if (vm.homeMessage.value == it) {
                    vm.consumeHomeMessage()
                }
            }
        }
    }
    LaunchedEffect(items.isNotEmpty()) {
        val prefs = Prefs(context)
        if (items.isNotEmpty() && !prefs.multiSelectHintShown) {
            prefs.multiSelectHintShown = true
            snackbarHostState.showSnackbar(context.getString(R.string.home_multiselect_hint))
        }
    }
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            CaptureCoordinator.captureManualImage(context, uri, showToast = true)
        }
    }

    // 分類數量：一律由未篩選清單計算，選擇分類不會令其他數字歸零
    val topCategories = remember(filterCategories, counts) {
        filterCategories
            .filter { it != FILTER_ALL && it != FILTER_FAVORITES }
            .sortedByDescending { counts[it] ?: 0 }
            .take(4)
    }
    val homeCategories = remember(topCategories, category, counts) {
        buildList {
            addAll(topCategories)
            if ((counts[CATEGORY_UNCATEGORIZED] ?: 0) > 0 && CATEGORY_UNCATEGORIZED !in this) {
                add(CATEGORY_UNCATEGORIZED)
            }
            if (category != FILTER_ALL && category != FILTER_FAVORITES && category !in this) {
                add(category)
            }
        }
    }
    val categoryRowState = rememberLazyListState()
    // 套用篩選後，主畫面分類列自動滾到選中分類（「最愛」固定喺第一位，其餘分類順延一位）。
    LaunchedEffect(category, homeCategories) {
        val index = when (category) {
            FILTER_ALL, FILTER_FAVORITES -> 0
            else -> homeCategories.indexOf(category).let { if (it >= 0) it + 1 else -1 }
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
    // 攔截時維持：退出多選 → 清除篩選 → 系統直接退出。
    val filtersActive = query.isNotBlank() || category != FILTER_ALL ||
        subcategory != FILTER_ALL || appFilter != FILTER_ALL
    BackHandler(
        enabled = selectionMode || filtersActive
    ) {
        when {
            selectionMode -> exitSelection()
            filtersActive -> {
                vm.query.value = ""
                vm.category.value = FILTER_ALL
                vm.subcategory.value = FILTER_ALL
                vm.appFilter.value = FILTER_ALL
                scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.home_filters_cleared)) }
            }
        }
    }

    if (showDeleteSelectedDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteSelectedDialog = false },
            title = { Text(pluralStringResource(R.plurals.common_delete_memories_title, selectedIds.size, selectedIds.size)) },
            text = { Text(stringResource(R.string.common_delete_irreversible)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteSelectedDialog = false
                    val ids = selectedIds.toList()
                    vm.deleteAll(ids)
                    exitSelection()
                    if (ids.isNotEmpty()) {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = context.resources.getQuantityString(
                                    R.plurals.common_deleted_items,
                                    ids.size,
                                    ids.size
                                ),
                                duration = SnackbarDuration.Short
                            )
                        }
                    }
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSelectedDialog = false }) { Text(stringResource(R.string.common_cancel)) }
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
        val sheetCategoryOptions = remember(filterCategories) {
            (listOf(FILTER_ALL, FILTER_FAVORITES) + filterCategories).distinct()
        }
        val sheetSubcategoryOptions = remember(stagedCategory, stagedSubcategories) {
            if (stagedCategory != FILTER_ALL && stagedCategory != FILTER_FAVORITES) {
                listOf(FILTER_ALL) + stagedSubcategories
            } else {
                listOf(FILTER_ALL)
            }
        }
        val sheetSourceOptions = remember(sourceApps) {
            listOf(FILTER_ALL) + sourceApps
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
                Text(stringResource(R.string.home_filter_title), style = MaterialTheme.typography.titleMedium)

                Text(
                    stringResource(R.string.home_filter_category),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    sheetCategoryOptions.forEach { c ->
                        val displayLabel = displayCategoryLabel(c)
                        SheetFilterChip(
                            selected = stagedCategory == c,
                            label = if (c == FILTER_ALL || c == FILTER_FAVORITES) {
                                displayLabel
                            } else {
                                "$displayLabel ${counts[c] ?: 0}"
                            },
                            onClick = {
                                stagedCategory = c
                                stagedSubcategory = FILTER_ALL
                            }
                        )
                    }
                }

                // 小分類區塊固定顯示；選定大分類後才加入該分類的小分類晶片。
                Text(
                    stringResource(R.string.home_filter_subcategory),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                // 預留兩行高度，切換大分類時面板高度唔跳。
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (stagedCategory != FILTER_ALL && stagedCategory != FILTER_FAVORITES &&
                        subcategoriesByCategory.isNotEmpty() && stagedSubcategories.isEmpty()
                    ) {
                        Text(
                            stringResource(R.string.home_filter_no_subcategories),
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
                            SheetFilterChip(
                                selected = stagedSubcategory == s,
                                label = if (s == FILTER_ALL) stringResource(R.string.home_filter_all_subcategories) else s,
                                onClick = { stagedSubcategory = s }
                            )
                        }
                    }
                }

                Text(
                    stringResource(R.string.home_filter_source),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (sourceApps.isEmpty()) {
                    Text(
                        stringResource(R.string.home_filter_no_sources),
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
                            SheetFilterChip(
                                selected = stagedAppFilter == app,
                                label = if (app == FILTER_ALL) {
                                    stringResource(R.string.home_filter_all_sources)
                                } else {
                                    displaySourceLabel(context, app)
                                },
                                onClick = { stagedAppFilter = app }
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
                            stagedCategory = FILTER_ALL
                            stagedSubcategory = FILTER_ALL
                            stagedAppFilter = FILTER_ALL
                            vm.category.value = FILTER_ALL
                            vm.subcategory.value = FILTER_ALL
                            vm.appFilter.value = FILTER_ALL
                            showFilterSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.home_clear_filters)) }
                    Button(
                        onClick = {
                            vm.category.value = stagedCategory
                            vm.subcategory.value = stagedSubcategory
                            vm.appFilter.value = stagedAppFilter
                            showFilterSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.common_done)) }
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
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.home_add_image))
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
                        title = {
                            Text(
                                stringResource(R.string.common_selected_count, selectedIds.size),
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = { exitSelection() }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.common_cancel_selection))
                            }
                        },
                        actions = {
                            val allPinned = selectedIds.isNotEmpty() &&
                                items.filter { it.id in selectedIds }.all { it.pinned }
                            TextButton(onClick = {
                                selectedIds = if (selectedIds.size == items.size) emptySet()
                                else items.map { it.id }.toSet()
                                if (selectedIds.isEmpty()) selectionMode = false
                            }) {
                                Text(
                                    stringResource(
                                        if (selectedIds.size == items.size && items.isNotEmpty()) {
                                            R.string.common_deselect_all
                                        } else {
                                            R.string.common_select_all
                                        }
                                    )
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val ids = selectedIds.toList()
                                    val targetPinned = !allPinned
                                    val originallyPinned = items
                                        .filter { it.id in selectedIds && it.pinned }
                                        .map { it.id }
                                        .toSet()
                                    vm.setPinnedAll(ids, targetPinned)
                                    exitSelection()
                                    scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val result = snackbarHostState.showSnackbar(
                                            message = context.resources.getQuantityString(
                                                if (targetPinned) {
                                                    R.plurals.home_added_favorites
                                                } else {
                                                    R.plurals.home_removed_favorites
                                                },
                                                ids.size,
                                                ids.size
                                            ),
                                            actionLabel = context.getString(R.string.common_undo),
                                            duration = SnackbarDuration.Short
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            // 復原：還原各項目原本的最愛狀態
                                            vm.setPinnedAll(ids.filter { it !in originallyPinned }, false)
                                            vm.setPinnedAll(ids.filter { it in originallyPinned }, true)
                                        }
                                    }
                                },
                                enabled = selectedIds.isNotEmpty()
                            ) {
                                Icon(
                                    if (allPinned) Icons.Outlined.StarBorder else Icons.Filled.Star,
                                    contentDescription = stringResource(
                                        if (allPinned) R.string.home_action_unfavorite else R.string.home_action_favorite
                                    )
                                )
                            }
                            IconButton(
                                onClick = {
                                    val ids = selectedIds.toList()
                                    val originallyArchived = items.filter { it.id in selectedIds && it.archived }.map { it.id }.toSet()
                                    vm.setArchivedAll(ids, true)
                                    exitSelection()
                                    scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val result = snackbarHostState.showSnackbar(
                                            message = context.resources.getQuantityString(
                                                R.plurals.home_archived_memories,
                                                ids.size,
                                                ids.size
                                            ),
                                            actionLabel = context.getString(R.string.common_undo),
                                            duration = SnackbarDuration.Short
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            // 復原：原本未封存的取消封存，原本已封存的維持封存
                                            vm.setArchivedAll(ids.filter { it !in originallyArchived }, false)
                                            vm.setArchivedAll(ids.filter { it in originallyArchived }, true)
                                        }
                                    }
                                },
                                enabled = selectedIds.isNotEmpty()
                            ) {
                                Icon(
                                    Icons.Outlined.Archive,
                                    contentDescription = stringResource(R.string.home_action_archive_selected)
                                )
                            }
                            IconButton(
                                onClick = { showDeleteSelectedDialog = true },
                                enabled = selectedIds.isNotEmpty()
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = stringResource(R.string.common_delete_selected),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    )
                } else {
                    TopAppBar(
                        title = { Text(stringResource(R.string.home_title)) },
                        actions = {
                            IconButton(onClick = onOpenArchive) {
                                Icon(Icons.Outlined.Archive, contentDescription = stringResource(R.string.archive_title))
                            }
                            IconButton(onClick = onOpenSettings) {
                                Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title))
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
                    label = { Text(stringResource(R.string.home_search_label)) },
                    placeholder = { Text(stringResource(R.string.home_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { vm.query.value = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.home_search_clear))
                            }
                        }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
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
                val filterApplied = category != FILTER_ALL ||
                    subcategory != FILTER_ALL || appFilter != FILTER_ALL
                FilledTonalIconButton(onClick = { showFilterSheet = true }) {
                    BadgedBox(
                        badge = { if (filterApplied) { Badge() } }
                    ) {
                        Icon(
                            Icons.Filled.FilterList,
                            contentDescription = stringResource(
                                if (filterApplied) R.string.home_filter_applied else R.string.home_filter_title
                            )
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
                item(key = "category_favorites") {
                    val selected = category == FILTER_FAVORITES
                    val cornerRadius by animateDpAsState(
                        targetValue = if (selected) 12.dp else 24.dp,
                        label = "favoriteChipRadius"
                    )
                    FilterChip(
                        selected = selected,
                        onClick = {
                            vm.category.value = if (category == FILTER_FAVORITES) FILTER_ALL else FILTER_FAVORITES
                            vm.subcategory.value = FILTER_ALL
                        },
                        label = { Text(stringResource(R.string.home_category_favorites)) },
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
                items(homeCategories, key = { "home_category_$it" }) { c ->
                    val selected = category == c
                    val displayLabel = displayCategoryLabel(c)
                    val cornerRadius by animateDpAsState(
                        targetValue = if (selected) 12.dp else 24.dp,
                        label = "categoryChipRadius"
                    )
                    FilterChip(
                        selected = selected,
                        onClick = {
                            vm.category.value = if (category == c) FILTER_ALL else c
                            vm.subcategory.value = FILTER_ALL
                        },
                        label = { Text("$displayLabel ${counts[c] ?: 0}") },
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
                        label = { Text(stringResource(R.string.home_category_more)) },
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
            }

            // 大分類已由上方列顯示；這裡只保留可個別移除的小分類與來源篩選。
            if (subcategory != FILTER_ALL || appFilter != FILTER_ALL) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    if (subcategory != FILTER_ALL) {
                        ActiveFilterChip(
                            label = stringResource(R.string.home_active_filter_subcategory, subcategory),
                            clearDescription = stringResource(R.string.home_clear_subcategory_filter),
                            onClear = { vm.subcategory.value = FILTER_ALL }
                        )
                    }

                    if (appFilter != FILTER_ALL) {
                        ActiveFilterChip(
                            label = stringResource(
                                R.string.home_active_filter_source,
                                displaySourceLabel(context, appFilter)
                            ),
                            clearDescription = stringResource(R.string.home_clear_source_filter),
                            onClear = { vm.appFilter.value = FILTER_ALL }
                        )
                    }
                }
            }


            val listState = rememberLazyListState()
            LaunchedEffect(listState.isScrollInProgress) {
                if (listState.isScrollInProgress) {
                    focusManager.clearFocus()
                }
            }
            val currentFilter = remember(category, subcategory, appFilter, query) {
                listOf(category, subcategory, appFilter, query)
            }
            var lastFilter by rememberSaveable(
                stateSaver = androidx.compose.runtime.saveable.listSaver<List<String>, String>(
                    save = { it },
                    restore = { it }
                )
            ) { mutableStateOf(currentFilter) }
            LaunchedEffect(currentFilter) {
                if (currentFilter != lastFilter) {
                    lastFilter = currentFilter
                    listState.scrollToItem(0)
                }
            }

            if (isLoading && items.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularWavyProgressIndicator()
                }
            } else if (items.isEmpty()) {
                if (pendingIds.isNotEmpty() && !selectionMode) {
                    PendingCapturesPromptCard(
                        count = pendingIds.size,
                        onAnalyzeAll = { vm.analyzePending(pendingIds) },
                        onDismiss = { vm.dismissPending(pendingIds) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                if (showOriginalCleanupPrompt && originalCount >= 5) {
                    OriginalCleanupPromptCard(
                        count = originalCount,
                        onCleanup = { launchOriginalsCleanup(ingestedOriginals) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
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
                        Text(
                            stringResource(
                                if (filtersActive) R.string.home_empty_filtered_title else R.string.home_empty_title
                            ),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(
                                if (filtersActive) R.string.home_empty_filtered_body else R.string.home_empty_body
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        if (filtersActive) {
                            Button(onClick = {
                                vm.query.value = ""
                                vm.category.value = FILTER_ALL
                                vm.subcategory.value = FILTER_ALL
                                vm.appFilter.value = FILTER_ALL
                            }) { Text(stringResource(R.string.home_clear_filters)) }
                        } else {
                            OutlinedButton(onClick = onOpenSettings) { Text(stringResource(R.string.home_go_to_settings)) }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 80.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    if (pendingIds.isNotEmpty() && !selectionMode) {
                        item(key = "pending_captures_prompt", contentType = "pending_prompt") {
                            PendingCapturesPromptCard(
                                count = pendingIds.size,
                                onAnalyzeAll = { vm.analyzePending(pendingIds) },
                                onDismiss = { vm.dismissPending(pendingIds) }
                            )
                        }
                    }
                    if (showOriginalCleanupPrompt && originalCount >= 5) {
                        item(key = "original_cleanup_prompt", contentType = "cleanup_prompt") {
                            OriginalCleanupPromptCard(
                                count = originalCount,
                                onCleanup = { launchOriginalsCleanup(ingestedOriginals) }
                            )
                        }
                    }
                    items(items, key = { it.id }, contentType = { "memory" }) { item ->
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
internal fun MemoryCard(
    item: MemoryListItem,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onLongClickLabel: String? = null,
    showArchivedBadge: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedLongClickLabel = onLongClickLabel ?: stringResource(R.string.home_card_select)
    val cardClickLabel = stringResource(
        when {
            !selectionMode -> R.string.home_card_open
            selected -> R.string.home_card_deselect
            else -> R.string.home_card_select
        }
    )
    val remainingActionCount = remember(item.id, item.actionItemsCsv) {
        item.remainingActionItemCount()
    }
    val trimmedSummary = remember(item.summary) {
        item.summary.trimStart().removePrefix("•").trimStart()
    }
    val source = remember(context, item.id, item.sourcePackage, item.sourceLabel) {
        displaySourceLabel(context, item)
    }


    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .combinedClickable(
                onClickLabel = cardClickLabel,
                onLongClickLabel = if (selectionMode) null else resolvedLongClickLabel,
                onClick = onClick,
                onLongClick = if (selectionMode) null else onLongClick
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
                            if (item.title == "待分析") {
                                stringResource(R.string.home_title_pending_analysis)
                            } else {
                                item.title
                            },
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
                                Icons.Filled.Star, contentDescription = stringResource(R.string.home_category_favorites),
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
                            stringResource(R.string.home_card_analyzing),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (item.summary.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            trimmedSummary,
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
                            stringResource(R.string.home_card_pending_ai),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val displayCategory = displayCategoryLabel(item.category)
                        Text(
                            if (item.subcategory.isNotBlank()) "$displayCategory · ${item.subcategory}" else displayCategory,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.archived && showArchivedBadge) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.archive_title),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .border(
                                        width = 0.75.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val secondaryInfoColor =
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        val timeText = formatTime(context, item.createdAt)
                        val metaText = when {
                            source.isNotBlank() && timeText.isNotBlank() -> "$source · $timeText"
                            source.isNotBlank() -> source
                            else -> timeText
                        }
                        if (source.isNotBlank()) {
                            Icon(
                                Icons.Filled.Language,
                                contentDescription = null,
                                tint = secondaryInfoColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            metaText,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            color = secondaryInfoColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (remainingActionCount > 0) {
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
                                        pluralStringResource(
                                            R.plurals.home_card_action_items,
                                            remainingActionCount,
                                            remainingActionCount
                                        ),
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
                    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
                    val placeholderPainter = remember(surfaceVariant) { ColorPainter(surfaceVariant) }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        placeholder = placeholderPainter,
                        error = placeholderPainter,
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
                val selectionStateDesc = stringResource(
                    if (selected) R.string.home_card_selected else R.string.home_card_not_selected
                )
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
                            stateDescription = selectionStateDesc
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

@Composable
private fun SheetFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit
) {
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 12.dp else 24.dp,
        label = "sheetFilterChipCorner"
    )
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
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

@Composable
private fun ActiveFilterChip(
    label: String,
    clearDescription: String,
    onClear: () -> Unit
) {
    FilterChip(
        selected = true,
        onClick = onClear,
        label = { Text(label) },
        trailingIcon = {
            Icon(
                Icons.Filled.Close,
                contentDescription = clearDescription,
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

private const val MAX_DELETE_REQUEST_URIS = 200

@Composable
internal fun rememberOriginalsCleanupLauncher(
    vm: MemoryViewModel
): (List<IngestedOriginal>) -> Unit {
    val context = LocalContext.current
    var pendingIds by rememberSaveable { mutableStateOf(longArrayOf()) }
    var pendingCount by rememberSaveable { mutableStateOf(0) }
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val ids = pendingIds.toList()
        val count = pendingCount
        pendingIds = longArrayOf()
        pendingCount = 0
        if (result.resultCode == Activity.RESULT_OK && ids.isNotEmpty()) {
            vm.onOriginalsDeleted(ids)
            Toast.makeText(
                context,
                context.resources.getQuantityString(R.plurals.home_originals_cleaned, count, count),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    return { originals ->
        if (originals.isNotEmpty()) {
            val batchUris = originals.map { it.uri }.distinct().take(MAX_DELETE_REQUEST_URIS)
            val batchUriSet = batchUris.toHashSet()
            val batchIds = originals.filter { it.uri in batchUriSet }.map { it.id }.toLongArray()
            try {
                val pendingIntent = MediaStore.createDeleteRequest(context.contentResolver, batchUris)
                pendingIds = batchIds
                pendingCount = batchUris.size
                deleteLauncher.launch(
                    IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                )
            } catch (_: Exception) {
                pendingIds = longArrayOf()
                pendingCount = 0
                vm.refreshIngestedOriginals()
                Toast.makeText(
                    context,
                    context.getString(R.string.home_originals_cleanup_failed),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}

@Composable
private fun PendingCapturesPromptCard(
    count: Int,
    onAnalyzeAll: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = pluralStringResource(R.plurals.home_pending_captures_prompt, count, count),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                ) {
                    Text(stringResource(R.string.home_pending_dismiss))
                }
                Button(onClick = onAnalyzeAll) {
                    Text(stringResource(R.string.home_pending_analyze_all))
                }
            }
        }
    }
}

@Composable
private fun OriginalCleanupPromptCard(
    count: Int,
    onCleanup: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Icon(
                Icons.Filled.PhotoLibrary,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = pluralStringResource(R.plurals.home_original_cleanup_prompt, count, count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = onCleanup) {
                Text(stringResource(R.string.home_cleanup_action))
            }
        }
    }
}
