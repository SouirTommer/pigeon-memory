package com.tommer.pigeonmemory.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.analysis.CloudAnalyzer
import com.tommer.pigeonmemory.analysis.bareFallbackResult
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import com.tommer.pigeonmemory.util.decodeBitmapDownsampled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.withContext
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.capture.LiveUpdateManager
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.data.MemoryListItem
import com.tommer.pigeonmemory.util.Prefs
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
import org.json.JSONObject

private data class MemoryFilter(
    val category: String,
    val subcategory: String,
    val query: String,
    val appFilter: String
)

data class SubcategoryLoadState(
    val values: List<String> = emptyList(),
    val loaded: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MemoryViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PigeonApp).repository

    val query = MutableStateFlow("")
    val category = MutableStateFlow("全部")
    val subcategory = MutableStateFlow("全部")
    val appFilter = MutableStateFlow("全部")

    private val firstItemsEmitted = MutableStateFlow(false)

    private val reanalyzingIds = mutableSetOf<Long>()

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
                    f.query,
                    f.appFilter
                ).map { list ->
                    var result = list
                    if (f.category == "最愛") result = result.filter { it.pinned }
                    result
                }
            }
            .onStart { firstItemsEmitted.value = false }
            .onEach { firstItemsEmitted.value = true }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 首次載入中（Flow 未有任何發射）為 true；首頁顯示進度圈而非空狀態。 */
    val isLoading: StateFlow<Boolean> = firstItemsEmitted
        .map { !it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    /** 各大分類嘅記憶數量。 */
    val categoryCounts: StateFlow<Map<String, Int>> =
        repo.observeCategoryCounts()
            .map { rows -> rows.associate { it.category to it.cnt } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** 全部大分類→小分類對照（篩選面板切換分類唔使等查詢、唔會閃空狀態）。 */
    val subcategoriesByCategory: StateFlow<Map<String, List<String>>> =
        repo.observeCategoryPairs().map { pairs ->
            pairs.groupBy { it.category }
                .mapValues { (_, v) -> v.map { it.subcategory }.filter { it.isNotBlank() }.distinct() }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** 跟住大分類嘅細分類清單（大分類係「全部」時為空）。 */
    val subcategories: StateFlow<List<String>> =
        category.flatMapLatest { c ->
            if (c == "全部" || c == "最愛") kotlinx.coroutines.flow.flowOf(emptyList()) else repo.observeSubcategories(c)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 現有分類 = 預設分類 + 資料庫入面用緊嘅（連 AI 動態生成嘅）。 */
    val categories: StateFlow<List<String>> =
        repo.observeCategories()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 用過嘅來源 App（唔包空字串）。 */
    val sourceApps: StateFlow<List<String>> =
        repo.observeSourceLabels()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun currentCategoryTree(): String =
        repo.categoryTree()

    fun subcategoriesFor(category: String): Flow<SubcategoryLoadState> =
        repo.observeSubcategories(category)
            .map { SubcategoryLoadState(values = it, loaded = true) }
            .onStart { emit(SubcategoryLoadState()) }

    fun observeItem(id: Long): Flow<MemoryItem?> = repo.observeById(id)

    fun delete(item: MemoryItem) = viewModelScope.launch {
        val context = getApplication<Application>()
        val path = item.screenshotPath
        LiveUpdateManager.dismissPickupCode(context, item.id)
        repo.delete(item)
        withContext(Dispatchers.IO) {
            if (!path.isNullOrBlank() && repo.countByScreenshotPath(path) == 0) {
                runCatching { File(path).delete() }
            }
            val prefs = Prefs(context)
            val current = prefs.calendarAddedIds
            if (item.id in current) {
                prefs.calendarAddedIds = current - item.id
            }
        }
    }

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
            val prefs = Prefs(context)
            val current = prefs.calendarAddedIds
            val updated = current - ids.toSet()
            if (updated.size != current.size) {
                prefs.calendarAddedIds = updated
            }
        }
    }

    fun setPinnedAll(ids: List<Long>, pinned: Boolean) = viewModelScope.launch {
        repo.setPinnedByIds(ids, pinned)
    }

    fun togglePin(item: MemoryItem) = viewModelScope.launch {
        repo.updatePinned(item.id, !item.pinned)
    }

    fun markCalendarAdded(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = Prefs(getApplication<Application>())
            prefs.calendarAddedIds = prefs.calendarAddedIds + id
        }
    }

    fun updateCategory(itemId: Long, newCategory: String, newSubcategory: String) =
        viewModelScope.launch {
            repo.updateCategory(itemId, newCategory, newSubcategory)
        }

    fun reanalyze(item: MemoryItem, silent: Boolean = false) = viewModelScope.launch {
        if (!reanalyzingIds.add(item.id)) return@launch
        val context = getApplication<Application>()
        var bmp: android.graphics.Bitmap? = null
        var usedLocalEngine = false
        try {
            // 先標記分析中，詳情頁即刻有進度顯示，唔好撳完冇反應
            repo.updateStatus(item.id, "analyzing")
            CaptureCoordinator.markAnalysisStarted(item.id)
            bmp = item.screenshotPath?.let { path ->
                withContext(Dispatchers.IO) { decodeBitmapDownsampled(path, 2048) }
            }
            val cloud = if (CloudAnalyzer.isReady(context)) {
                if (!silent) {
                    LiveUpdateManager.showProgress(context, item.id, "雲端 AI 分析中", 0, "分析中")
                }
                CloudAnalyzer.analyze(
                    context, item.rawText, item.ocrText, item.sourceLabel, currentCategoryTree(), bmp
                )
            } else null
            // 雲端無結果先用本機模型（LiteRT-LM）；模型未下載／失敗就只留基本記錄
            val mp = if (cloud == null && MediaPipeAnalyzer.isReady(context)) {
                usedLocalEngine = true
                if (!silent) {
                    LiveUpdateManager.showProgress(context, item.id, "本機 AI 分析中", 0, "分析中")
                }
                MediaPipeAnalyzer.analyze(
                    context, item.rawText, item.ocrText, item.sourceLabel, currentCategoryTree(), bmp
                )
            } else null
            val result = cloud ?: mp ?: bareFallbackResult(item.rawText, item.ocrText, item.sourceLabel)
            repo.updateAnalysisResult(
                id = item.id,
                title = result.title,
                summary = result.summary,
                category = result.category,
                subcategory = result.subcategory,
                tagsCsv = result.tags.joinToString(","),
                entitiesJson = JSONObject(result.entities).toString(),
                actionItemsCsv = result.actionItems.joinToString("\n"),
                ocrText = item.ocrText,
                status = "done",
                analyzer = when {
                    cloud != null -> "cloud"
                    mp != null -> "mediapipe"
                    else -> "none"
                }
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            homeMessage.value = "重新分析失敗，請稍後再試"
        } finally {
            try {
                // 此 bitmap 由本次呼叫建立，兩個分析器完成後即可釋放。
                if (bmp?.isRecycled == false) bmp.recycle()
                if (usedLocalEngine) {
                    withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                        runCatching { MediaPipeAnalyzer.unloadEngine() }
                    }
                }
                withContext(kotlinx.coroutines.NonCancellable) {
                    repo.updateStatus(item.id, "done")
                }
            } finally {
                CaptureCoordinator.markAnalysisFinished(item.id)
                reanalyzingIds.remove(item.id)
                if (!silent) LiveUpdateManager.finish(context, item.id)
            }
        }
    }
}
