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
import coil.compose.AsyncImage
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.capture.CaptureAccessibilityService
import com.tommer.pigeonmemory.capture.CaptureCoordinator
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
                val svc = CaptureAccessibilityService.instance
                if (svc != null) {
                    svc.captureScreen { b, t, p ->
                        CaptureCoordinator.captureNow(context.applicationContext, b, t, p)
                    }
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
    var useGemini by remember { mutableStateOf(prefs.useGemini) }
    var geminiKey by remember { mutableStateOf(prefs.geminiKey) }
    var museBridge by remember { mutableStateOf(prefs.museBridge) }
    var debugKeys by remember { mutableStateOf(prefs.debugKeys) }

    val notifLauncher = rememberLauncherForActivityResult(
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
                Text("1. 開啟無障礙擷取服務（截圖＋讀畫面文字）")
                TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text("去無障礙設定開啟「鴿子記憶倉擷取」") }
                Text("2. Snap Key 偵測主要靠無障礙按鍵攔截（唔使額外權限）。READ_LOGS 係後備方法，可選授予（一次性，經電腦或無線偵錯執行）：")
                Text(
                    "adb shell pm grant com.tommer.pigeonmemory android.permission.READ_LOGS",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("3. 將原生 Snap Key 設為「無動作」：設定 > Snap Key，避免同記憶倉重複觸發。")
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
                        Text("單按擷取入倉，雙按開啟記憶倉")
                    }
                    Switch(checked = watch, onCheckedChange = { v ->
                        watch = v
                        prefs.snapKeyWatch = v
                        if (v) SnapKeyService.start(context) else SnapKeyService.stop(context)
                    })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("按鍵偵測除錯", style = MaterialTheme.typography.titleMedium)
                        Text("撳任何實體掣都彈出 keyCode／scanCode，驗證 Snap Key 偵測用")
                    }
                    Switch(checked = debugKeys, onCheckedChange = { v ->
                        debugKeys = v
                        prefs.debugKeys = v
                    })
                }
            }
            item {
                Text("Muse 即時分析", style = MaterialTheme.typography.titleLarge)
                Text("擷取後發通知俾 Muse 分析，結果會自動寫返入呢則記憶。需要手機 Muse App 已配對並允許通知同步。")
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
                Text("AI 分析", style = MaterialTheme.typography.titleLarge)
                Text("預設用本地規則分析（離線、唔上傳）。開 Gemini 後會用 Pigeon 設計嘅 prompt 做更準嘅摘要同分類，擷取文字會傳去 Google。")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("使用 Gemini 分析")
                    Switch(checked = useGemini, onCheckedChange = { v ->
                        useGemini = v
                        prefs.useGemini = v
                    })
                }
                OutlinedTextField(
                    value = geminiKey,
                    onValueChange = { geminiKey = it; prefs.geminiKey = it },
                    label = { Text("Gemini API key（只存喺本機）") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Text("私隱", style = MaterialTheme.typography.titleLarge)
                Text("所有截圖同文字預設只存喺你部機。只有你主動開 Gemini 或分享出去，先會離開部機。停用原記憶倉：設定 > Snap Key 改走、再喺應用程式管理停用「AI 記憶倉」（com.oplus.aimemory）。")
            }
        }
    }
}
