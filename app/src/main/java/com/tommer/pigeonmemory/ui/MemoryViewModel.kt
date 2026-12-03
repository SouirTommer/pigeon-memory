package com.tommer.pigeonmemory.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tommer.pigeonmemory.PigeonApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.withContext
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.capture.LiveUpdateManager
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.data.MemoryListItem
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private data class MemoryFilter(
    val category: String,
    val subcategory: String,
    val query: String,
    val appFilter: String
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MemoryViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PigeonApp).repository

    val query = MutableStateFlow("")
    val category = MutableStateFlow("全部")
    val subcategory = MutableStateFlow("全部")
    val appFilter = MutableStateFlow("全部")

    private val _isLoading = MutableStateFlow(true)
    /** 首次載入中（Flow 未有任何發射）為 true；首頁顯示進度圈而非空狀態。 */
    val isLoading: StateFlow<Boolean> = _isLoading

    /** 由首頁 SnackbarHost 顯示，避免詳情頁返回後訊息隨 host 一併銷毀。 */
    val homeMessage = MutableStateFlow<String?>(null)

    fun showHomeMessage(message: String) {
        homeMessage.value = message
    }

    fun consumeHomeMessage() {
        homeMessage.value = null
    }

    val items: StateFlow<List<MemoryListItem>> =
        combine(
            category,
            subcategory,
            query.debounce { if (it.isBlank()) 0L else 300L },
            appFilter
        ) { c, s, q, a ->
            MemoryFilter(c, s, q, a)
        }
            .flatMapLatest { f ->
                repo.observeFiltered(
                    if (f.category == "最愛") "全部" else f.category,
                    f.subcategory,
                    f.query.trim(),
                    f.appFilter
                ).map { list ->
                    var result = list
                    if (f.category == "最愛") result = result.filter { it.pinned }
                    result
                }
            }
            .onStart { _isLoading.value = true }
            .onEach { _isLoading.value = false }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 各大分類嘅記憶數量。 */
    val categoryCounts: StateFlow<Map<String, Int>> =
        repo.observeCategoryCounts()
            .map { rows -> rows.associate { it.category to it.cnt } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** 全部大分類→小分類對照（篩選面板切換分類唔使等查詢、唔會閃空狀態）。 */
    val subcategoriesByCategory: StateFlow<Map<String, List<String>>> =
        repo.observeCategoryPairs().map { pairs ->
            pairs.groupBy { it.category }
                .mapValues { (_, v) ->
                    v.map { it.subcategory }.filter { it.isNotBlank() }.distinct().sorted()
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** 現有分類 = 預設分類 + 資料庫入面用緊嘅（連 AI 動態生成嘅）。 */
    val categories: StateFlow<List<String>> =
        repo.observeCategories()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 用過嘅來源 App（唔包空字串）。 */
    val sourceApps: StateFlow<List<String>> =
        repo.observeSourceLabels()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val archivedItems: StateFlow<List<MemoryListItem>> =
        repo.observeArchived()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun observeItem(id: Long): Flow<MemoryItem?> = repo.observeById(id)

    fun delete(item: MemoryItem) = deleteAll(listOf(item.id))

    fun deleteAll(ids: List<Long>) = viewModelScope.launch {
        if (ids.isEmpty()) return@launch
        val context = getApplication<Application>()
        val paths = repo.screenshotPathsByIds(ids).distinct()
        ids.forEach { id ->
            LiveUpdateManager.dismissPickupCode(context, id)
        }
        repo.deleteByIds(ids)
        withContext(Dispatchers.IO) {
            paths.forEach { path ->
                if (path.isNotBlank() && repo.countByScreenshotPath(path) == 0) {
                    runCatching { File(path).delete() }
                }
            }
        }
    }

    fun setPinnedAll(ids: List<Long>, pinned: Boolean) = viewModelScope.launch {
        repo.setPinnedByIds(ids, pinned)
    }

    fun setArchived(id: Long, archived: Boolean) = viewModelScope.launch {
        repo.setArchived(id, archived)
    }

    fun setArchivedAll(ids: List<Long>, archived: Boolean) = viewModelScope.launch {
        if (ids.isNotEmpty()) repo.setArchivedByIds(ids, archived)
    }

    fun togglePin(item: MemoryItem) = viewModelScope.launch {
        repo.updatePinned(item.id, !item.pinned)
    }

    fun updateCategory(itemId: Long, newCategory: String, newSubcategory: String) =
        viewModelScope.launch {
            repo.updateCategory(itemId, newCategory, newSubcategory)
        }

    fun reanalyze(item: MemoryItem, silent: Boolean = false) {
        CaptureCoordinator.enqueueReanalysis(getApplication<Application>(), item.id, notify = !silent)
    }
}
