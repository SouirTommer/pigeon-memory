package com.tommer.pigeonmemory.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import com.tommer.pigeonmemory.analysis.NanoAnalyzer
import kotlinx.coroutines.launch
import coil.compose.AsyncImage
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.capture.ForegroundAppResolver
import com.tommer.pigeonmemory.capture.ScreenshotJobService
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.buildCalendarInsertIntent
import com.tommer.pigeonmemory.util.buildMapsIntent
import com.tommer.pigeonmemory.util.eventTimeOf
import com.tommer.pigeonmemory.util.parseEventTimeMillis
import kotlinx.coroutines.Dispatchers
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenItem: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    initialQuery: String? = null,
    onQueryConsumed: () -> Unit = {}
) {
    val vm: MemoryViewModel = viewModel()
    val items by vm.items.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val category by vm.category.collectAsStateWithLifecycle()
    val subcategory by vm.subcategory.collectAsStateWithLifecycle()
    val subcategories by vm.subcategories.collectAsStateWithLifecycle()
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

    // 分類數量：由現有清單計（未篩選時即全量）
    val counts = remember(items) { items.groupingBy { it.category }.eachCount() }

    // 長接多選模式
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showDeleteSelectedDialog by remember { mutableStateOf(false) }
    fun exitSelection() { selectionMode = false; selectedIds = emptySet() }

    // 返回鍵：多選中先退出多選 → 有篩選先清除篩選 → 雙撳先退出 App，避免誤觸返桌面
    var lastBackAt by remember { mutableStateOf(0L) }
    BackHandler {
        when {
            selectionMode -> exitSelection()
            query.isNotBlank() || category != "全部" || subcategory != "全部" || appFilter != "全部" -> {
                vm.query.value = ""
                vm.category.value = "全部"
                vm.subcategory.value = "全部"
                vm.appFilter.value = "全部"
            }
            System.currentTimeMillis() - lastBackAt < 2000 ->
                (context as? android.app.Activity)?.finish()
            else -> {
                lastBackAt = System.currentTimeMillis()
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
                    vm.deleteAll(selectedIds.toList())
                    exitSelection()
                }) { Text("刪除") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSelectedDialog = false }) { Text("取消") }
            }
        )
    }


    Scaffold(
        topBar = {
            if (selectionMode) {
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
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {

            // M3 搜尋欄：全圓角、surfaceContainerHigh 底色、無底線
            TextField(
                value = query,
                onValueChange = { vm.query.value = it },
                placeholder = { Text("搜尋記憶") },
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                items(listOf("全部", "最愛") + allCategories) { c ->
                    val selected = category == c
                    val count = when (c) {
                        "全部" -> items.size
                        "最愛" -> items.count { it.pinned }
                        else -> counts[c] ?: 0
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { vm.category.value = c; vm.subcategory.value = "全部" },
                        label = { Text(if (c == "全部") c else "$c $count") },
                        leadingIcon = when {
                            c == "最愛" -> {
                                { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            }
                            selected -> {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            }
                            else -> null
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            if (category != "全部" && subcategories.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    items(listOf("全部") + subcategories) { s ->
                        val selected = subcategory == s
                        FilterChip(
                            selected = selected,
                            onClick = { vm.subcategory.value = s },
                            label = { Text(if (s == "全部") "全部子分類" else s) },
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

            if (sourceApps.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    items(listOf("全部") + sourceApps) { app ->
                        val selected = appFilter == app
                        FilterChip(
                            selected = selected,
                            onClick = { vm.appFilter.value = app },
                            label = { Text(if (app == "全部") "全部 App" else displaySourceLabel(context, app)) },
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

            // 行事曆活動待辦事項：AI 抽到活動時間、未加入行事曆嘅記憶
            var addedIds by remember { mutableStateOf(Prefs(context).calendarAddedIds) }
            val startOfToday = remember {
                java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
                }.timeInMillis
            }
            val pendingEvents = remember(items, addedIds) {
                items.mapNotNull { item ->
                    val millis = eventTimeOf(item.entitiesJson)?.let { parseEventTimeMillis(it) }
                    if (millis != null && millis >= startOfToday && item.id !in addedIds) item to millis else null
                }.sortedBy { it.second }
            }
            if (pendingEvents.isNotEmpty()) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("行事曆活動待辦事項", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    pendingEvents.forEach { (item, millis) ->
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Box(
                                    Modifier.width(4.dp).height(40.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                    Text(
                                        "行事曆活動·" + java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.US).format(java.util.Date(millis)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(onClick = {
                                    val place = try {
                                        JSONObject(item.entitiesJson).optJSONArray("places")?.optString(0)?.takeIf { it.isNotBlank() }
                                    } catch (e: Exception) { null }
                                    context.startActivity(buildCalendarInsertIntent(item.title, millis, place, item.summary))
                                    val prefs = Prefs(context)
                                    prefs.calendarAddedIds = prefs.calendarAddedIds + item.id
                                    addedIds = addedIds + item.id
                                }) { Text("新增") }
                            }
                        }
                    }
                }
            }
            if (items.isEmpty()) {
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
                        val filtering = query.isNotBlank() || category != "全部" || subcategory != "全部" || appFilter != "全部"
                        Text(
                            if (filtering) "找不到符合的記憶" else "尚無記憶",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (filtering) "請嘗試更改搜尋字詞，或清除篩選條件。"
                            else "截圖（例如使用實體鍵），或開啟快捷磚擷取，即會自動存入記憶倉。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (filtering) {
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = {
                                vm.query.value = ""
                                vm.category.value = "全部"
                                vm.subcategory.value = "全部"
                                vm.appFilter.value = "全部"
                            }) { Text("清除篩選") }
                        }
                    }
                }
            } else {
                val listState = rememberLazyListState()
                LaunchedEffect(category, subcategory, appFilter, query) {
                    listState.scrollToItem(0)
                }
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        MemoryCard(
                            item,
                            modifier = Modifier.animateItem(),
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

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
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
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selectionMode) {
                            Icon(
                                if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.size(8.dp))
                        }
                        Text(
                            item.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.pinned) {
                            Spacer(Modifier.size(4.dp))
                            Icon(
                                Icons.Filled.Star, contentDescription = "已釘選",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (item.status == "analyzing") {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "AI 分析中…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (item.summary.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            item.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (item.status != "analyzing" && item.analyzer == "local") {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "待本機 AI 補充分析",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    val cardTags = remember(item.id, item.tagsCsv) { item.tags().take(2) }
                    if (cardTags.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            cardTags.joinToString("  ") { "#$it" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (item.subcategory.isNotBlank()) "${item.category} · ${item.subcategory}" else item.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                        Icon(
                            Icons.Filled.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            displaySourceLabel(context, item),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            formatTime(item.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        if (actions.isNotEmpty()) {
                            Icon(
                                Icons.Filled.Checklist,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                "${actions.size} 事項",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
                val shot = remember(item.id, item.screenshotPath) {
                    item.screenshotPath?.takeIf { File(it).exists() }
                }
                if (shot != null) {
                    Spacer(Modifier.size(12.dp))
                    AsyncImage(
                        model = File(shot),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(76.dp, 108.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(itemId: Long, onBack: () -> Unit, onTagClick: (String) -> Unit = {}) {
    val vm: MemoryViewModel = viewModel()
    val context = LocalContext.current
    val item by remember(itemId) { vm.observeItem(itemId) }.collectAsStateWithLifecycle(initialValue = null)
    val usedCategories by vm.categories.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    item?.let { current ->
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "刪除",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        val current = item
        if (current == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("載入中…", style = MaterialTheme.typography.bodyMedium)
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
                        vm.delete(current)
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
        val shot = current.screenshotPath
        val entities = parseEntities(current.entitiesJson)
        val codes = entities.firstOrNull { it.first == "代碼" }?.second.orEmpty()
        val otherEntities = entities.filter { it.first != "代碼" }

        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }
            if (shot != null && File(shot).exists()) {
                item {
                    var showFullImage by remember { mutableStateOf(false) }
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AsyncImage(
                            model = File(shot),
                            contentDescription = "截圖，點按以查看大圖",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { showFullImage = true }
                        )
                    }
                    if (showFullImage) {
                        Dialog(onDismissRequest = { showFullImage = false }) {
                            AsyncImage(
                                model = File(shot),
                                contentDescription = "截圖大圖",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showFullImage = false }
                            )
                        }
                    }
                }
            }
            if (shot != null && File(shot).exists() && Prefs(context).removeOriginalAfterAnalyze) {
                item {
                    OutlinedButton(
                        onClick = { saveScreenshotToGallery(context, shot) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("存回圖庫")
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        listOf(displaySourceLabel(context, current), formatTime(current.createdAt))
                            .filter { it.isNotBlank() }.joinToString("  "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val headerEventMillis = eventTimeOf(current.entitiesJson)?.let { parseEventTimeMillis(it) }
                        if (headerEventMillis != null) {
                            item {
                                SuggestionChip(
                                    onClick = {
                                        val place = try {
                                            JSONObject(current.entitiesJson).optJSONArray("places")?.optString(0)?.takeIf { it.isNotBlank() }
                                        } catch (e: Exception) { null }
                                        context.startActivity(buildCalendarInsertIntent(current.title, headerEventMillis, place, current.summary))
                                        val prefs = Prefs(context)
                                        prefs.calendarAddedIds = prefs.calendarAddedIds + current.id
                                    },
                                    label = { Text("行事曆活動") },
                                    icon = { Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                )
                            }
                        }
                        item {
                            SuggestionChip(
                                onClick = { vm.togglePin(current) },
                                label = { Text(if (current.pinned) "已加入最愛" else "加入最愛") },
                                icon = {
                                    Icon(
                                        if (current.pinned) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                        }
                        item {
                            FilterChip(
                                selected = showCategoryPicker,
                                onClick = { showCategoryPicker = !showCategoryPicker },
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
                    }
                    if (current.status == "analyzing") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                "AI 分析中…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (showCategoryPicker) {
                item {
                    // 現有分類編輯 UI（結構保留）
                    val detailSubs by remember(current.category) { vm.subcategoriesFor(current.category) }
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items((usedCategories + current.category).distinct()) { c ->
                                val selected = current.category == c
                                FilterChip(
                                    selected = selected,
                                    onClick = { vm.updateCategory(current, c) },
                                    label = { Text(c) },
                                    leadingIcon = if (selected) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                    } else null
                                )
                            }
                        }
                        val subOptions = (if (current.subcategory.isNotBlank()) listOf(current.subcategory) else emptyList()) + detailSubs
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = current.subcategory.isBlank(),
                                    onClick = { vm.updateSubcategory(current, "") },
                                    label = { Text("無子分類") },
                                    leadingIcon = if (current.subcategory.isBlank()) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                    } else null
                                )
                            }
                            items(subOptions.distinct()) { s ->
                                val selected = current.subcategory == s
                                FilterChip(
                                    selected = selected,
                                    onClick = { vm.updateSubcategory(current, s) },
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
            if (current.summary.isNotBlank()) {
            item {
                SectionCard(title = "摘要", icon = Icons.Filled.AutoAwesome) {
                    val summaryText = current.summary
                    val lines = summaryText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    SelectionContainer {
                        if (lines.any { it.startsWith("•") }) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                lines.forEach { line ->
                                    Row {
                                        Text("•", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(end = 8.dp))
                                        Text(line.removePrefix("•").trim(), style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        } else {
                            Text(summaryText, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            }
            if (codes.isNotEmpty() || otherEntities.isNotEmpty()) {
                item {
                    SectionCard(title = "提取資訊") {
                        SelectionContainer {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            // 代碼先行，等寬字體，一撳複製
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
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            otherEntities.forEach { (label, values) ->
                                Row(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(end = 12.dp)
                                    )
                                    if (label == "地點" || label == "電話" || label == "連結") {
                                        Column {
                                            values.forEach { v ->
                                                Text(
                                                    v,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.clickable {
                                                        val intent = when (label) {
                                                            "地點" -> buildMapsIntent(v)
                                                            "電話" -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + v.filter { it.isDigit() || it == '+' }))
                                                            else -> Intent(Intent.ACTION_VIEW, Uri.parse(v))
                                                        }
                                                        context.startActivity(intent)
                                                    }
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            values.joinToString("、"),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }
            val eventMillis = eventTimeOf(current.entitiesJson)?.let { parseEventTimeMillis(it) }
            if (eventMillis != null) {
                item {
                    FilledTonalButton(
                        onClick = {
                            val place = try {
                                JSONObject(current.entitiesJson).optJSONArray("places")?.optString(0)?.takeIf { it.isNotBlank() }
                            } catch (e: Exception) { null }
                            context.startActivity(buildCalendarInsertIntent(current.title, eventMillis, place, current.summary))
                            val prefs = Prefs(context)
                            prefs.calendarAddedIds = prefs.calendarAddedIds + current.id
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("加入行事曆")
                    }
                }
            }
            if (current.actionItems().isNotEmpty()) {
                item {
                    SectionCard(title = "跟進事項") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            current.actionItems().forEach { action ->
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
            }
            if (current.tags().filter { it != current.category && it != current.subcategory }.isNotEmpty()) {
                item {
                    Column {
                        Text(
                            "標籤",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(current.tags().filter { it != current.category && it != current.subcategory }) { tag ->
                                SuggestionChip(onClick = { onTagClick(tag) }, label = { Text(tag) })
                            }
                        }
                    }
                }
            }
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilledTonalButton(
                        onClick = { vm.reanalyze(current) },
                        enabled = current.status != "analyzing",
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("重新分析")
                    }
                    OutlinedButton(
                        onClick = { shareItem(context, current) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("分享")
                    }
                }
            }
            item {
                SectionCard(title = "附註") {
                    var noteText by remember(current.id) { mutableStateOf(current.note) }
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = {
                            noteText = it
                            vm.updateNote(current, it)
                        },
                        label = { Text("為該記憶新增附註") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                Text(
                    "由 AI 產生，內容僅供參考 · 分析：${analyzerLabel(current.analyzer)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item { Spacer(Modifier.height(24.dp)) }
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
    "nano" -> "本機 AI"
    "mediapipe" -> "本地模型"
    "muse" -> "Muse"
    "local" -> "本地規則"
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
            "codes" to "代碼", "dates" to "日期", "eventTime" to "活動時間", "amounts" to "金額", "places" to "地點", "people" to "人物", "phones" to "電話", "urls" to "連結"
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

private fun shareItem(context: Context, item: MemoryItem) {
    val path = item.screenshotPath
    val file = if (path != null) File(path) else null
    if (file != null && file.exists()) {
        // 分享截圖本身，唔係 OCR 文字
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context, context.packageName + ".fileprovider", file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享截圖"))
    } else {
        val text = buildString {
            append(item.title).append("\n").append(item.summary)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "分享記憶"))
    }
}

/** 將 App 私有截圖副本存返去圖庫（Pictures/Screenshots）。 */
private fun saveScreenshotToGallery(context: Context, path: String) {
    try {
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "pigeon_${System.currentTimeMillis()}.jpg")
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Screenshots")
            put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            Toast.makeText(context, "存回失敗", Toast.LENGTH_SHORT).show()
            return
        }
        context.contentResolver.openOutputStream(uri)?.use { out ->
            File(path).inputStream().use { input -> input.copyTo(out) }
        }
        values.clear()
        values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
        Toast.makeText(context, "已存回圖庫", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "存回失敗：${e.message}", Toast.LENGTH_SHORT).show()
    }
}




@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var watch by remember { mutableStateOf(prefs.screenshotWatch) }
    var removeOriginal by remember { mutableStateOf(prefs.removeOriginalAfterAnalyze) }
    var analyzerEngine by remember { mutableStateOf(prefs.analyzerEngine) }
    var localModelUseGpu by remember { mutableStateOf(prefs.localModelUseGpu) }
    var showGuide by remember { mutableStateOf(false) }
    val guideRotation by animateFloatAsState(
        targetValue = if (showGuide) 180f else 0f,
        label = "guideRotation"
    )

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    // 使用情況存取權狀態：每次返到前景（ON_RESUME）重新檢查
    val lifecycleOwner = LocalLifecycleOwner.current
    var usageAccess by remember { mutableStateOf(ForegroundAppResolver.hasUsageAccess(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                usageAccess = ForegroundAppResolver.hasUsageAccess(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
                    SettingsRow(
                        icon = Icons.Filled.PhotoLibrary,
                        title = "允許讀取相片",
                        supporting = "監聽新截圖所需",
                        onClick = { photoLauncher.launch(Manifest.permission.READ_MEDIA_IMAGES) }
                    )
                    SettingsRow(
                        icon = Icons.Filled.Notifications,
                        title = "允許通知",
                        supporting = "監聽服務所需",
                        onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    )
                    SettingsRow(
                        icon = Icons.Filled.BatteryChargingFull,
                        title = "將電池設為不受限制",
                        supporting = "避免監聽服務被系統終止",
                        onClick = {
                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            context.startActivity(intent)
                        }
                    )
                    val delaySec = Prefs(context).lastTriggerDelaySec
                    if (delaySec >= 0) {
                        Text(
                            "上次截圖觸發延遲：$delaySec 秒",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    SettingsRow(
                        icon = Icons.Filled.Language,
                        title = "使用情況存取權（按 App 分類）",
                        supporting = if (usageAccess) "已授權" else "未授權",
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ListItem(
                        headlineContent = { Text("截圖監聽") },
                        supportingContent = { Text("有新截圖即自動存入記憶倉（背景觸發，無需常駐通知），連續兩張截圖會開啟記憶倉") },
                        trailingContent = {
                            Switch(checked = watch, onCheckedChange = { v ->
                                watch = v
                                prefs.screenshotWatch = v
                                if (v) ScreenshotJobService.schedule(context) else ScreenshotJobService.cancel(context)
                            })
                        }
                    )
                    ListItem(
                        headlineContent = { Text("本地模型 GPU 加速") },
                        supportingContent = { Text("開：分析速度較快，但期間手機可能出現延遲；關（預設）：使用 CPU，速度較慢但不影響操作") },
                        trailingContent = {
                            Switch(checked = localModelUseGpu, onCheckedChange = { v ->
                                localModelUseGpu = v
                                prefs.localModelUseGpu = v
                            })
                        }
                    )
                    ListItem(
                        headlineContent = { Text("分析後移除圖庫原圖") },
                        supportingContent = { Text("分析完成後刪除圖庫原截圖，App 內副本會保留") },
                        trailingContent = {
                            Switch(checked = removeOriginal, onCheckedChange = { v ->
                                removeOriginal = v
                                prefs.removeOriginalAfterAnalyze = v
                                if (v && android.os.Build.VERSION.SDK_INT >= 31 &&
                                    !android.provider.MediaStore.canManageMedia(context)
                                ) {
                                    try {
                                        context.startActivity(
                                            Intent(
                                                Settings.ACTION_REQUEST_MANAGE_MEDIA,
                                                Uri.parse("package:" + context.packageName)
                                            )
                                        )
                                    } catch (e: Exception) { }
                                }
                            })
                        }
                    )
                }
            }

            // 使用說明（可展開）
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        ListItem(
                            leadingContent = { TonalIcon(Icons.Outlined.Info) },
                            headlineContent = { Text("使用說明") },
                            supportingContent = { Text("3 步完成設定") },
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
                    }
                }
            }

            // 本機 AI
            item {
                SettingsSection("本機 AI") {
                    var nanoStatus by remember { mutableStateOf("檢查中…") }
                    var nanoCode by remember { mutableStateOf(-1) }
                    val scope = rememberCoroutineScope()
                    LaunchedEffect(Unit) {
                        nanoCode = NanoAnalyzer.status()
                        nanoStatus = when (nanoCode) {
                            FeatureStatus.AVAILABLE -> "可用：截圖會即時於本機分析分類"
                            FeatureStatus.DOWNLOADABLE -> "支援但未下載模型"
                            FeatureStatus.DOWNLOADING -> "模型下載中"
                            else -> "不可用：會自動改用本地規則"
                        }
                    }
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.AutoAwesome) },
                        headlineContent = { Text("本機 AI（主分析）") },
                        supportingContent = { Text(nanoStatus) }
                    )
                    if (nanoCode == FeatureStatus.DOWNLOADABLE) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            FilledTonalButton(onClick = {
                                scope.launch {
                                    nanoStatus = "下載中…"
                                    try {
                                        NanoAnalyzer.download().collect { st ->
                                            when (st) {
                                                is DownloadStatus.DownloadProgress -> {
                                                    nanoStatus = "下載中（已下載 ${st.totalBytesDownloaded / 1048576} MB）"
                                                }
                                                is DownloadStatus.DownloadCompleted -> nanoStatus = "下載完成，檢查中…"
                                                is DownloadStatus.DownloadFailed -> nanoStatus = "下載失敗，請重試"
                                                else -> { /* DownloadStarted */ }
                                            }
                                        }
                                        nanoCode = NanoAnalyzer.status()
                                        nanoStatus = if (nanoCode == FeatureStatus.AVAILABLE) {
                                            "可用：截圖會即時於本機分析分類"
                                        } else "下載未完成，請重試"
                                    } catch (e: Exception) {
                                        nanoStatus = "下載失敗：${e.message}"
                                    }
                                }
                            }) { Text("下載本機 AI 模型") }
                        }
                    }
                }
            }

            // 分析引擎：用戶揀用邊個本地 AI 分析（本地模型可背景行）
            item {
                SettingsSection("分析引擎") {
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
                        headlineContent = { Text("自動（推薦）") },
                        supportingContent = { Text("擷取時使用本地模型即時分析；開啟 App 時再由本機 AI 提升結果") },
                        trailingContent = {
                            RadioButton(
                                selected = analyzerEngine == "auto",
                                onClick = { analyzerEngine = "auto"; prefs.analyzerEngine = "auto" }
                            )
                        }
                    )
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.AutoAwesome) },
                        headlineContent = { Text("只用本機 AI") },
                        supportingContent = { Text("擷取時僅輸出基本資料，開啟 App 後才由本機 AI 完整分析") },
                        trailingContent = {
                            RadioButton(
                                selected = analyzerEngine == "nano",
                                onClick = { analyzerEngine = "nano"; prefs.analyzerEngine = "nano" }
                            )
                        }
                    )
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.AutoAwesome) },
                        headlineContent = { Text("只用本地模型（Gemma 4）") },
                        supportingContent = { Text("完全離線、可背景分析；質素一般遜於本機 AI") },
                        trailingContent = {
                            RadioButton(
                                selected = analyzerEngine == "mediapipe",
                                onClick = { analyzerEngine = "mediapipe"; prefs.analyzerEngine = "mediapipe" }
                            )
                        }
                    )
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.AutoAwesome) },
                        headlineContent = { Text("本地模型") },
                        supportingContent = { Text(mpStatus) }
                    )
                    val downloading = mpState as? MediaPipeAnalyzer.DownloadState.Downloading
                    if (downloading != null) {
                        LinearProgressIndicator(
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
                }
            }

            // 私隱
            item {
                SettingsSection("私隱") {
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.Lock) },
                        headlineContent = { Text("資料只留在本機") },
                        supportingContent = {
                            Text(
                                "所有截圖只儲存於你的裝置，分析由本機 AI 進行，圖片不會離開裝置。" +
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
