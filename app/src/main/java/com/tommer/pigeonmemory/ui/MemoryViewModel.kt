package com.tommer.pigeonmemory.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.analysis.LocalAnalyzer
import com.tommer.pigeonmemory.analysis.NanoAnalyzer
import com.tommer.pigeonmemory.data.MemoryItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

@OptIn(ExperimentalCoroutinesApi::class)
class MemoryViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PigeonApp).repository

    val query = MutableStateFlow("")
    val category = MutableStateFlow("全部")

    val items: StateFlow<List<MemoryItem>> =
        combine(category, query) { c, q -> c to q }
            .flatMapLatest { (c, q) -> repo.observeFiltered(c, q) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun delete(item: MemoryItem) = viewModelScope.launch { repo.delete(item) }

    fun togglePin(item: MemoryItem) = viewModelScope.launch {
        repo.update(item.copy(pinned = !item.pinned))
    }

    fun updateCategory(item: MemoryItem, newCategory: String) = viewModelScope.launch {
        repo.update(item.copy(category = newCategory))
    }

    fun reanalyze(item: MemoryItem) = viewModelScope.launch {
        val nano = NanoAnalyzer.analyze(item.rawText, item.ocrText, item.sourceLabel)
        val result = nano ?: LocalAnalyzer.analyze(item.rawText, item.ocrText, item.sourceLabel)
        repo.update(
            item.copy(
                title = result.title,
                summary = result.summary,
                category = result.category,
                tagsCsv = result.tags.joinToString(","),
                entitiesJson = JSONObject(result.entities).toString(),
                actionItemsCsv = result.actionItems.joinToString("\n"),
                status = "done",
                analyzer = if (nano != null) "nano" else "local"
            )
        )
    }
}
