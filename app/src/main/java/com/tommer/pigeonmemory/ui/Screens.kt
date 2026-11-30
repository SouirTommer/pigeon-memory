package com.tommer.pigeonmemory.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.tommer.pigeonmemory.analysis.NanoAnalyzer
import kotlinx.coroutines.launch
import coil.compose.AsyncImage
import com.tommer.pigeonmemory.MainActivity
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.capture.MediaProjectionCapture
import com.tommer.pigeonmemory.capture.SnapKeyPressHandler
import com.tommer.pigeonmemory.capture.SnapKeyService
import com.tommer.pigeonmemory.data.Categories
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.util.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    val context = LocalContext.current

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("鴿子記憶倉") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "設定")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                if (MediaProjectionCapture.isReady()) {
                    SnapKeyPressHandler.captureNow(context.applicationContext)
                } else {
                    (context as? MainActivity)?.requestProjection(captureAfter = true)
                }
            }) { Icon(Icons.Filled.Add, contentDescription = "擷取") }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { vm.query.value = it },
                placeholder = { Text("搜尋標題、摘要、標籤…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                items(listOf("全部") + Categories.ALL) { c ->
                    FilterChip(
                        selected = category == c,
                        onClick = { vm.category.value = c },
                        label = { Text(c) }
                    )
                }
            }

            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "未有記憶。\n撳 Snap Key 或右下角 + 擷取第一個畫面。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        MemoryCard(item, onClick = { onOpenItem(item.id) })
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }
}

@Composable
private fun MemoryCard(item: MemoryItem, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (item.screenshotPath != null && File(item.screenshotPath).exists()) {
                AsyncImage(
                    model = File(item.screenshotPath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(160.dp)
                )
                Spacer(Modifier.height(8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (item.pinned) Icon(Icons.Filled.Star, contentDescription = "已釘選")
            }
            if (item.summary.isNotBlank()) {
                Text(
                    item.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(onClick = {}, label = { Text(item.category) })
                Text(
                    "${item.sourceLabel} · ${formatTime(item.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.CenterVertically)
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
    // 重新分析後刷新
    val items by vm.items.collectAsState()
    LaunchedEffect(items) { items.firstOrNull { it.id == itemId }?.let { item = it } }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("記憶詳情") },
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
                        IconButton(onClick = { vm.reanalyze(current) }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "重新分析")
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
                Text("載入中…")
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                if (current.screenshotPath != null && File(current.screenshotPath).exists()) {
                    AsyncImage(
                        model = File(current.screenshotPath),
                        contentDescription = null,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                Text(current.title, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${current.sourceLabel} · ${formatTime(current.createdAt)} · 分析：${current.analyzer}",
                    style = MaterialTheme.typography.labelMedium
                )
            }
            item {
                Text("摘要", style = MaterialTheme.typography.titleMedium)
                Text(current.summary.ifBlank { "（無摘要）" })
            }
            if (current.actionItems().isNotEmpty()) {
                item {
                    Text("跟進事項", style = MaterialTheme.typography.titleMedium)
                    current.actionItems().forEach { Text("• $it") }
                }
            }
            item {
                Text("分類", style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Categories.ALL) { c ->
                        FilterChip(
                            selected = current.category == c,
                            onClick = { vm.updateCategory(current, c) },
                            label = { Text(c) }
                        )
                    }
                }
            }
            if (current.tags().isNotEmpty()) {
                item {
                    Text("標籤：${current.tags().joinToString("、")}")
                }
            }
            item {
                Text("擷取文字", style = MaterialTheme.typography.titleMedium)
                Text(
                    (current.rawText + "\n" + current.ocrText).trim().ifBlank { "（無文字）" },
                    style = MaterialTheme.typography.bodySmall
                )
            }
            item {
                TextButton(onClick = { shareToMuse(context, current) }) {
                    Text("分享俾 Muse 深入分析")
                }
            }
        }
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
                title = { Text("設定") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text("擷取權限", style = MaterialTheme.typography.titleLarge)
                Text("1. 將原生 Snap Key 設為「截圖」：設定 > Snap Key。撳掣影低嘅截圖會自動入倉，雙按開啟記憶倉。")
                TextButton(onClick = {
                    photoLauncher.launch(Manifest.permission.READ_MEDIA_IMAGES)
                }) { Text("2. 允許讀取相片（監聽新截圖需要）") }
                Text("3. 快捷磚同 App 內按鈕擷取時，系統會即時彈出授權，擷取完即刻結束共享，唔會長期 share screen。Snap Key 截圖入倉唔需要呢個授權。")
                TextButton(onClick = {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) { Text("允許通知（監聽服務需要）") }
                TextButton(onClick = {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(intent)
                }) { Text("電池設為不受限制（避免監聽被殺）") }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Snap Key 監聽", style = MaterialTheme.typography.titleMedium)
                        Text("原生 Snap Key 截圖後自動入倉，雙按開啟記憶倉")
                    }
                    Switch(checked = watch, onCheckedChange = { v ->
                        watch = v
                        prefs.snapKeyWatch = v
                        if (v) SnapKeyService.start(context) else SnapKeyService.stop(context)
                    })
                }
            }
            item {
                Text("本機 AI（主分析）", style = MaterialTheme.typography.titleLarge)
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
                Text(nanoStatus)
                if (nanoCode == FeatureStatus.DOWNLOADABLE) {
                    TextButton(onClick = {
                        scope.launch {
                            nanoStatus = "下載中…"
                            try {
                                NanoAnalyzer.download().collect { st ->
                                    when (st) {
                                        is DownloadStatus.DownloadProgress -> {
                                            val total = st.totalBytesToDownload
                                            nanoStatus = if (total > 0) {
                                                val pct = (st.bytesDownloaded * 100 / total).toInt()
                                                "下載中 $pct%（${st.bytesDownloaded / 1048576} / ${total / 1048576} MB）"
                                            } else {
                                                "下載中（已下載 ${st.bytesDownloaded / 1048576} MB）"
                                            }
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
            item {
                Text("Muse 分析（後備）", style = MaterialTheme.typography.titleLarge)
                Text("本機 AI 不可用時先用：OCR 文字經靜音通知傳俾 Muse 分析，結果自動寫返入記憶並分類。Muse 無回覆時會用本地規則補上。需要手機 Muse App 已配對並允許通知同步。")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("傳送俾 Muse 分析")
                    Switch(checked = museBridge, onCheckedChange = { v ->
                        museBridge = v
                        prefs.museBridge = v
                    })
                }
            }
            item {
                Text("私隱", style = MaterialTheme.typography.titleLarge)
                Text("所有截圖只存喺你部機。分析由 Muse 做：OCR 文字經通知傳俾 Muse，圖片唔會離開部機。停用原記憶倉：設定 > Snap Key 改走、再喺應用程式管理停用「AI 記憶倉」（com.oplus.aimemory）。")
            }
        }
    }
}
