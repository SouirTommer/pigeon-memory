@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.tommer.pigeonmemory.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveScreen(
    vm: MemoryViewModel,
    onBack: () -> Unit,
    onOpenItem: (Long) -> Unit
) {
    val archivedItems by vm.archivedItems.collectAsStateWithLifecycle()
    val isArchiveLoading by vm.isArchiveLoading.collectAsStateWithLifecycle()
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

    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedIds by rememberSaveable(
        stateSaver = androidx.compose.runtime.saveable.listSaver<Set<Long>, Long>(
            save = { it.toList() },
            restore = { it.toSet() }
        )
    ) { mutableStateOf<Set<Long>>(emptySet()) }
    var showDeleteSelectedDialog by remember { mutableStateOf(false) }
    fun exitSelection() { selectionMode = false; selectedIds = emptySet() }

    LaunchedEffect(selectionMode, isArchiveLoading, archivedItems) {
        if (selectionMode && (!isArchiveLoading || archivedItems.isNotEmpty())) {
            selectedIds = selectedIds.intersect(archivedItems.map { it.id }.toSet())
            if (selectedIds.isEmpty()) selectionMode = false
        }
    }

    BackHandler(enabled = selectionMode) {
        exitSelection()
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
                    vm.deleteAll(ids)
                    exitSelection()
                    if (ids.isNotEmpty()) {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = "已刪除 ${ids.size} 項",
                                duration = SnackbarDuration.Short
                            )
                        }
                    }
                }) {
                    Text("刪除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSelectedDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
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
                label = "archiveTopBar"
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
                            TextButton(onClick = {
                                selectedIds = if (selectedIds.size == archivedItems.size) emptySet()
                                else archivedItems.map { it.id }.toSet()
                                if (selectedIds.isEmpty()) selectionMode = false
                            }) {
                                Text(
                                    if (selectedIds.size == archivedItems.size && archivedItems.isNotEmpty()) {
                                        "取消全選"
                                    } else {
                                        "全選"
                                    }
                                )
                            }
                            IconButton(
                                onClick = {
                                    val ids = selectedIds.toList()
                                    vm.setArchivedAll(ids, false)
                                    exitSelection()
                                    scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val result = snackbarHostState.showSnackbar(
                                            message = "已取消封存 ${ids.size} 則記憶",
                                            actionLabel = "復原",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            vm.setArchivedAll(ids, true)
                                        }
                                    }
                                },
                                enabled = selectedIds.isNotEmpty()
                            ) {
                                Icon(
                                    Icons.Outlined.Unarchive,
                                    contentDescription = "取消封存所選"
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
                        title = { Text("已封存") },
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                            }
                        }
                    )
                }
            }
        }
    ) { padding ->
        if (isArchiveLoading && archivedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularWavyProgressIndicator()
            }
        } else if (archivedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Outlined.Archive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "尚無已封存的記憶",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "封存的記憶會顯示在這裡，不會出現在首頁",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
            ) {
                items(archivedItems, key = { it.id }, contentType = { "memory" }) { item ->
                    MemoryCard(
                        item = item,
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
                        },
                        showArchivedBadge = false
                    )
                }
            }
        }
    }
}
