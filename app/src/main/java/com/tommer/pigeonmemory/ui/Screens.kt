package com.tommer.pigeonmemory.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.tommer.pigeonmemory.analysis.NanoAnalyzer
import kotlinx.coroutines.launch
import coil.compose.AsyncImage
import com.tommer.pigeonmemory.MainActivity
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.capture.MediaProjectionCapture
import com.tommer.pigeonmemory.capture.SnapKeyPressHandler
import com.tommer.pigeonmemory.capture.SnapKeyService
import com.tommer.pigeonmemory.data.Categories
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.util.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatTime(ms: Long): String =
    SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()).format(Date(ms))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onOpenItem: (Long) -> Unit, onOpenSettings: () -> Unit) {
    val vm: MemoryViewModel = viewModel()
    val items by vm.items.collectAsState()
    val query by vm.query.collectAsState()
    val category by vm.category.collectAsState()
    val usedCategories by vm.categories.collectAsState()
    val allCategories = (Categories.ALL + usedCategories).distinct()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("鴿子記憶倉", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "設定")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (MediaProjectionCapture.isReady()) {
                        SnapKeyPressHandler.captureNow(context.applicationContext)
                    } else {
                        (context as? MainActivity)?.requestProjection(captureAfter = true)
                    }
                },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("擷取") }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            // M3 搜尋欄：全圓角、surfaceContainerHigh 底色、無底線
            TextField(
                value = query,
                onValueChange = { vm.query.value = it },
                placeholder = { Text("搜尋記憶") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = CircleShape,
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
                items(listOf("全部") + allCategories) { c ->
                    val selected = category == c
                    FilterChip(
                        selected = selected,
                        onClick = { vm.category.value = c },
                        label = { Text(c) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        } else null
                    )
                }
            }

            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("未有記憶", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "撳 Snap Key 截圖，或撳右下角「擷取」\n存入第一個畫面。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        MemoryCard(item, onClick = { onOpenItem(item.id) })
                    }
                    item { Spacer(Modifier.height(88.dp)) }
                }
            }
        }
    }
}

@Composable
private fun MemoryCard(item: MemoryItem, onClick: () -> Unit) {
    ElevatedCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (item.screenshotPath != null && File(item.screenshotPath).exists()) {
                AsyncImage(
                    model = File(item.screenshotPath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(MaterialTheme.shapes.medium)
                )
                Spacer(Modifier.height(12.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (item.pinned) {
                    Icon(
                        Icons.Filled.Star, contentDescription = "已釘選",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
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
                    "待本機 AI 補分析",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SuggestionChip(onClick = {}, label = { Text(item.category) })
                Text(
                    "${item.sourceLabel} · ${formatTime(item.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(itemId: Long, onBack: () -> Unit) {
    val vm: MemoryViewModel = viewModel()
    val context = LocalContext.current
    var item by remember { mutableStateOf<MemoryItem?>(null) }

    LaunchedEffect(itemId) {
        item = withContext(Dispatchers.IO) {
            (context.applicationContext as PigeonApp).repository.getById(itemId)
        }
    }
    val items by vm.items.collectAsState()
    val usedCategories by vm.categories.collectAsState()
    val clipboard = LocalClipboardManager.current
    LaunchedEffect(items) { items.firstOrNull { it.id == itemId }?.let { item = it } }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("記憶詳情", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    item?.let { current ->
                        IconButton(onClick = { vm.togglePin(current) }) {
                            Icon(
                                if (current.pinned) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "釘選"
                            )
                        }
                        IconButton(
                            onClick = { vm.reanalyze(current) },
                            enabled = current.status != "analyzing"
                        ) {
                            if (current.status == "analyzing") {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = "重新分析")
                            }
                        }
                        IconButton(onClick = { shareItem(context, current) }) {
                            Icon(Icons.Filled.Share, contentDescription = "分享")
                        }
                        IconButton(onClick = { vm.delete(current); onBack() }) {
                            Icon(Icons.Filled.Delete, contentDescription = "刪除")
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
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }
            item {
                if (current.screenshotPath != null && File(current.screenshotPath).exists()) {
                    AsyncImage(
                        model = File(current.screenshotPath),
                        contentDescription = null,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                    )
                }
            }
            item {
                Text(current.title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${current.sourceLabel} · ${formatTime(current.createdAt)} · 分析：${analyzerLabel(current.analyzer)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (current.status == "analyzing") {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            item {
                SectionCard("摘要") {
                    Text(
                        current.summary.ifBlank { "（無摘要）" },
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            val entities = parseEntities(current.entitiesJson)
            if (entities.isNotEmpty()) {
                item {
                    SectionCard("提取資訊") {
                        entities.forEach { (label, values) ->
                            if (label == "代碼") {
                                // 優惠碼等代碼逐個列出，俾一撳複製
                                values.forEach { code ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(end = 12.dp)
                                        )
                                        Text(
                                            code,
                                            style = MaterialTheme.typography.bodyMedium,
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
                            } else {
                                Row(modifier = Modifier.padding(vertical = 2.dp)) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(end = 12.dp)
                                    )
                                    Text(values.joinToString("、"), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
            if (current.actionItems().isNotEmpty()) {
                item {
                    SectionCard("跟進事項") {
                        current.actionItems().forEach { action ->
                            Row(modifier = Modifier.padding(vertical = 2.dp)) {
                                Text("•  ", style = MaterialTheme.typography.bodyMedium)
                                Text(action, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            item {
                Text("分類", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items((Categories.ALL + usedCategories + current.category).distinct()) { c ->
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
            }
            if (current.tags().isNotEmpty()) {
                item {
                    Text("標籤", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(current.tags()) { tag ->
                            SuggestionChip(onClick = {}, label = { Text(tag) })
                        }
                    }
                }
            }
            item {
                SectionCard("擷取文字") {
                    Text(
                        (current.rawText + "\n" + current.ocrText).trim().ifBlank { "（無文字）" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                FilledTonalButton(
                    onClick = { shareToMuse(context, current) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("分享俾 Muse 深入分析") }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    OutlinedCard(
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

private fun analyzerLabel(analyzer: String): String = when (analyzer) {
    "nano" -> "本機 AI"
    "muse" -> "Muse"
    "local" -> "本地規則"
    else -> analyzer
}

private fun parseEntities(json: String): List<Pair<String, List<String>>> {
    return try {
        val obj = JSONObject(json)
        val labels = mapOf(
            "codes" to "代碼", "dates" to "日期", "amounts" to "金額", "places" to "地點", "people" to "人物"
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
    val text = buildString {
        append(item.title).append("\n").append(item.summary)
        append("\n\n").append(item.rawText)
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "分享記憶"))
}

private fun shareToMuse(context: Context, item: MemoryItem) {
    val text = buildString {
        append("幫我分析呢個記憶：\n標題：${item.title}\n摘要：${item.summary}\n分類：${item.category}\n\n擷取文字：\n${item.rawText}\n${item.ocrText}")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "分享俾 Muse"))
}

/** 媒體管理授權（MANAGE_MEDIA）：授權後撳「分析」即刻刪圖庫原圖，唔使等開 app 彈窗。 */
@Composable
fun MediaManageStatusRow() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(isMediaManageGranted(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = isMediaManageGranted(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (granted) "已授權：撳分析後會自動刪除圖庫原圖"
            else "未授權：圖庫原圖要等開 App 時彈窗確認先刪到",
            style = MaterialTheme.typography.bodySmall,
            color = if (granted) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@OutlinedButton
                try {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                    )
                } catch (e: Exception) {
                    Toast.makeText(context, "開唔到授權畫面：${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        ) {
            Text("授權媒體管理（分析後自動刪圖庫原圖）")
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Text(
                text = "需要 Android 12 或以上先可以用媒體管理授權",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun isMediaManageGranted(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && MediaStore.canManageMedia(context)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var watch by remember { mutableStateOf(prefs.snapKeyWatch) }
    var museBridge by remember { mutableStateOf(prefs.museBridge) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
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
            item {
                SettingsSection("擷取") {
                    Text(
                        "1. 將原生 Snap Key 設為「截圖」：設定 > Snap Key。撳掣影低嘅截圖會自動入倉，雙按開啟記憶倉。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TextButton(onClick = {
                        photoLauncher.launch(Manifest.permission.READ_MEDIA_IMAGES)
                    }) { Text("2. 允許讀取相片（監聽新截圖需要）") }
                    Text(
                        "3. 快捷磚同 App 內按鈕擷取時，系統會即時彈出授權，擷取完即刻結束共享，唔會長期 share screen。Snap Key 截圖入倉唔需要呢個授權。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TextButton(onClick = {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }) { Text("允許通知（監聽服務需要）") }
                    TextButton(onClick = {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    }) { Text("電池設為不受限制（避免監聽被殺）") }
                    MediaManageStatusRow()
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    ListItem(
                        headlineContent = { Text("Snap Key 監聽") },
                        supportingContent = { Text("原生 Snap Key 截圖後自動入倉，雙按開啟記憶倉") },
                        trailingContent = {
                            Switch(checked = watch, onCheckedChange = { v ->
                                watch = v
                                prefs.snapKeyWatch = v
                                if (v) SnapKeyService.start(context) else SnapKeyService.stop(context)
                            })
                        }
                    )
                }
            }
            item {
                SettingsSection("本機 AI（主分析）") {
                    var nanoStatus by remember { mutableStateOf("檢查中…") }
                    var nanoCode by remember { mutableStateOf(-1) }
                    val scope = rememberCoroutineScope()
                    LaunchedEffect(Unit) {
                        nanoCode = NanoAnalyzer.status()
                        nanoStatus = when (nanoCode) {
                            FeatureStatus.AVAILABLE -> "可用：截圖會即時喺本機分析分類"
                            FeatureStatus.DOWNLOADABLE -> "支援但未下載模型"
                            FeatureStatus.DOWNLOADING -> "模型下載中"
                            else -> "不可用：會自動改用 Muse／本地規則"
                        }
                    }
                    Text(nanoStatus, style = MaterialTheme.typography.bodyMedium)
                    if (nanoCode == FeatureStatus.DOWNLOADABLE) {
                        TextButton(onClick = {
                            scope.launch {
                                nanoStatus = "下載中…"
                                try {
                                    NanoAnalyzer.download().collect { st ->
                                        when (st) {
                                            is DownloadStatus.DownloadProgress -> {
                                                nanoStatus = "下載中（已下載 ${st.totalBytesDownloaded / 1048576} MB）"
                                            }
                                            is DownloadStatus.DownloadCompleted -> nanoStatus = "下載完成，檢查中…"
                                            is DownloadStatus.DownloadFailed -> nanoStatus = "下載失敗，請再試"
                                            else -> { /* DownloadStarted */ }
                                        }
                                    }
                                    nanoCode = NanoAnalyzer.status()
                                    nanoStatus = if (nanoCode == FeatureStatus.AVAILABLE) {
                                        "可用：截圖會即時喺本機分析分類"
                                    } else "下載未完成，請再試"
                                } catch (e: Exception) {
                                    nanoStatus = "下載失敗：${e.message}"
                                }
                            }
                        }) { Text("下載本機 AI 模型") }
                    }
                }
            }
            item {
                SettingsSection("Muse 分析（後備）") {
                    Text(
                        "本機 AI 不可用時先用：OCR 文字經靜音通知傳俾 Muse 分析，結果自動寫返入記憶並分類。Muse 無回覆時會用本地規則補上。需要手機 Muse App 已配對並允許通知同步。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    ListItem(
                        headlineContent = { Text("傳送俾 Muse 分析") },
                        trailingContent = {
                            Switch(checked = museBridge, onCheckedChange = { v ->
                                museBridge = v
                                prefs.museBridge = v
                            })
                        }
                    )
                }
            }
            item {
                SettingsSection("私隱") {
                    Text(
                        "所有截圖只存喺你部機。分析由本機 AI 做，圖片唔會離開部機；只有本機 AI 不可用時先會將 OCR 文字經通知傳俾 Muse。停用原記憶倉：設定 > Snap Key 改走、再喺應用程式管理停用「AI 記憶倉」（com.oplus.aimemory）。",
                        style = MaterialTheme.typography.bodyMedium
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
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) { content() }
        }
    }
}
