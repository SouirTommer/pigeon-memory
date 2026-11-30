package com.tommer.pigeonmemory.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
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
    val allCategories = usedCategories
    val context = LocalContext.current
    var noteText by remember { mutableStateOf("") }

    // 分類數量：由現有清單計（未篩選時即全量）
    val counts = remember(items) { items.groupingBy { it.category }.eachCount() }

    val captureNow: () -> Unit = {
        if (MediaProjectionCapture.isReady()) {
            SnapKeyPressHandler.captureNow(context.applicationContext)
        } else {
            (context as? MainActivity)?.requestProjection(captureAfter = true)
        }
    }

    Scaffold(
        bottomBar = {
            // Yore 式底部輸入條
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.weight(1f),
                        decorationBox = { innerTextField ->
                            Box {
                                if (noteText.isEmpty()) {
                                    Text(
                                        "隨手記一句…",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                    IconButton(
                        onClick = {
                            val text = noteText.trim()
                            if (text.isNotEmpty()) {
                                vm.saveText(text)
                                noteText = ""
                            }
                        },
                        enabled = noteText.isNotBlank()
                    ) {
                        Icon(Icons.Filled.Send, contentDescription = "存入")
                    }
                    FilledTonalIconButton(onClick = captureNow) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = "擷取")
                    }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "鴿子記憶倉",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "設定")
                    }
                }
            }

            // M3 搜尋欄：全圓角、surfaceContainerHigh 底色、無底線
            TextField(
                value = query,
                onValueChange = { vm.query.value = it },
                placeholder = { Text("搜尋記憶") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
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
                items(listOf("全部") + allCategories) { c ->
                    val selected = category == c
                    val count = if (c == "全部") items.size else (counts[c] ?: 0)
                    FilterChip(
                        selected = selected,
                        onClick = { vm.category.value = c },
                        label = { Text(if (c == "全部") c else "$c $count") },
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
                        Text("未有記憶", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "撳 Snap Key 截圖、撳下面相機掣擷取，\n或者直接打一句嘢存入記憶倉。",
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
                }
            }
        }
    }
}

@Composable
private fun MemoryCard(item: MemoryItem, onClick: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val codes = remember(item.entitiesJson) {
        parseEntities(item.entitiesJson).firstOrNull { it.first == "代碼" }?.second.orEmpty()
    }
    val actions = item.actionItems()

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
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
                            "待本機 AI 補分析",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            item.category,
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
                            item.sourceLabel,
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
                val shot = item.screenshotPath?.takeIf { File(it).exists() }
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
            if (codes.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                    ) {
                        Text(
                            codes.first(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(codes.first()))
                            Toast.makeText(context, "已複製", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(
                                Icons.Filled.ContentCopy,
                                contentDescription = "複製代碼",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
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
    var showCategoryPicker by remember { mutableStateOf(false) }
    LaunchedEffect(items) { items.firstOrNull { it.id == itemId }?.let { item = it } }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {},
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = onBack,
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    item?.let { current ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            FilledTonalIconButton(onClick = { vm.togglePin(current) }) {
                                Icon(
                                    if (current.pinned) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = "釘選"
                                )
                            }
                            FilledTonalIconButton(
                                onClick = { vm.reanalyze(current) },
                                enabled = current.status != "analyzing"
                            ) {
                                if (current.status == "analyzing") {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Filled.Refresh, contentDescription = "重新分析")
                                }
                            }
                            FilledTonalIconButton(onClick = { shareItem(context, current) }) {
                                Icon(Icons.Filled.Share, contentDescription = "分享")
                            }
                            FilledTonalIconButton(
                                onClick = { vm.delete(current); onBack() },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "刪除")
                            }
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
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AsyncImage(
                            model = File(shot),
                            contentDescription = null,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                        )
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(current.title, style = MaterialTheme.typography.headlineSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            SuggestionChip(onClick = {}, label = { Text(current.sourceLabel) })
                        }
                        item {
                            SuggestionChip(
                                onClick = {},
                                label = { Text(formatTime(current.createdAt)) }
                            )
                        }
                        item {
                            SuggestionChip(
                                onClick = {},
                                label = { Text("分析：${analyzerLabel(current.analyzer)}") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = showCategoryPicker,
                                onClick = { showCategoryPicker = !showCategoryPicker },
                                label = { Text(current.category) },
                                leadingIcon = if (current.category.isNotBlank()) {
                                    {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null
                            )
                        }
                    }
                    if (current.status == "analyzing") {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            if (showCategoryPicker) {
                item {
                    // 現有分類編輯 UI（結構保留）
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
                }
            }
            item {
                SectionCard(title = "摘要", icon = Icons.Filled.AutoAwesome) {
                    Text(
                        current.summary.ifBlank { "（無摘要）" },
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            if (codes.isNotEmpty() || otherEntities.isNotEmpty()) {
                item {
                    SectionCard(title = "提取資訊") {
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
            if (current.tags().isNotEmpty()) {
                item {
                    Column {
                        Text(
                            "標籤",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(current.tags()) { tag ->
                                SuggestionChip(onClick = {}, label = { Text(tag) })
                            }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "擷取文字") {
                    Text(
                        (current.rawText + "\n" + current.ocrText).trim().ifBlank { "（無文字）" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                        onClick = { shareToMuse(context, current) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("分享俾 Muse")
                    }
                }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var watch by remember { mutableStateOf(prefs.snapKeyWatch) }
    var museBridge by remember { mutableStateOf(prefs.museBridge) }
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

            // 擷取
            item {
                SettingsSection("擷取") {
                    SettingsRow(
                        icon = Icons.Filled.PhotoLibrary,
                        title = "允許讀取相片",
                        supporting = "監聽新截圖需要",
                        onClick = { photoLauncher.launch(Manifest.permission.READ_MEDIA_IMAGES) }
                    )
                    SettingsRow(
                        icon = Icons.Filled.Notifications,
                        title = "允許通知",
                        supporting = "監聽服務需要",
                        onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    )
                    SettingsRow(
                        icon = Icons.Filled.BatteryChargingFull,
                        title = "電池設為不受限制",
                        supporting = "避免監聽被系統殺掉",
                        onClick = {
                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            context.startActivity(intent)
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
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
                                GuideStep(1, "設定 > Snap Key，將原生 Snap Key 設為「截圖」，截圖會自動入倉。")
                                GuideStep(2, "允許讀取相片（監聽新截圖需要），雙按 Snap Key 開啟記憶倉。")
                                GuideStep(3, "快捷磚或 App 內擷取時，系統會即時彈出授權，擷取完即刻結束共享。")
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
                            FeatureStatus.AVAILABLE -> "可用：截圖會即時喺本機分析分類"
                            FeatureStatus.DOWNLOADABLE -> "支援但未下載模型"
                            FeatureStatus.DOWNLOADING -> "模型下載中"
                            else -> "不可用：會自動改用 Muse／本地規則"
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
            }

            // Muse 分析
            item {
                SettingsSection("Muse 分析") {
                    Text(
                        "本機 AI 不可用時先用：OCR 文字經靜音通知傳俾 Muse 分析，結果自動寫返入記憶並分類。需要手機 Muse App 已配對並允許通知同步。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)
                    )
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.Share) },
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

            // 私隱
            item {
                SettingsSection("私隱") {
                    ListItem(
                        leadingContent = { TonalIcon(Icons.Filled.Lock) },
                        headlineContent = { Text("資料只留喺部機") },
                        supportingContent = {
                            Text(
                                "所有截圖只存喺你部機，分析由本機 AI 做，圖片唔會離開部機；" +
                                    "只有本機 AI 不可用時，先會將 OCR 文字經通知傳俾 Muse。" +
                                    "停用原記憶倉：設定 > Snap Key 改走，再喺應用程式管理停用「AI 記憶倉」（com.oplus.aimemory）。"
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
