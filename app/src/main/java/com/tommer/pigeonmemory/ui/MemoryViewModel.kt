package com.tommer.pigeonmemory.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.analysis.CloudAnalyzer
import com.tommer.pigeonmemory.analysis.LocalAnalyzer
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import com.tommer.pigeonmemory.util.decodeBitmapDownsampled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.withContext
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.capture.LiveUpdateManager
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.codesOf
import com.tommer.pigeonmemory.util.eventTimeOf
import com.tommer.pigeonmemory.util.parseEventTimeMillis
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

/** 行事曆待辦事項：記憶 + 已解析嘅活動時間（毫秒）。 */
data class PendingEvent(val item: MemoryItem, val millis: Long)

private data class MemoryFilter(
    val category: String,
    val subcategory: String,
    val query: String,
    val appFilter: String,
    val pickupOnly: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MemoryViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PigeonApp).repository

    val query = MutableStateFlow("")
    val category = MutableStateFlow("全部")
    val subcategory = MutableStateFlow("全部")
    val appFilter = MutableStateFlow("全部")
    val pickupOnly = MutableStateFlow(false)

    private val firstItemsEmitted = MutableStateFlow(false)

    /** 行事曆已加入記錄；改動時重新計算待辦清單。 */
    private val calendarAddedIds = MutableStateFlow(Prefs(app).calendarAddedIds)

    val items: StateFlow<List<MemoryItem>> =
        combine(category, subcategory, query.debounce(300), appFilter, pickupOnly) { c, s, q, a, p ->
            MemoryFilter(c, s, q, a, p)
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
                    if (f.pickupOnly) result = result.filter { codesOf(it.entitiesJson).isNotEmpty() }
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

    /** 未經篩選嘅全量清單，用於分類數量同待辦事項。 */
    val allItems: StateFlow<List<MemoryItem>> =
        repo.observeFiltered("全部", "全部", "", "全部")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 未加入行事曆、而活動時間未過嘅記憶，按時間排序；計算喺背景執行。 */
    val pendingEvents: StateFlow<List<PendingEvent>> =
        combine(allItems, calendarAddedIds) { list, added -> list to added }
            .map { (list, added) ->
                withContext(Dispatchers.Default) {
                    val startOfToday = java.util.Calendar.getInstance().apply {
                        set(java.util.Calendar.HOUR_OF_DAY, 0)
                        set(java.util.Calendar.MINUTE, 0)
                        set(java.util.Calendar.SECOND, 0)
                        set(java.util.Calendar.MILLISECOND, 0)
                    }.timeInMillis
                    list.mapNotNull { item ->
                        val millis = eventTimeOf(item.entitiesJson)?.let { parseEventTimeMillis(it) }
                        if (millis != null && millis >= startOfToday && item.id !in added) {
                            PendingEvent(item, millis)
                        } else null
                    }.sortedBy { it.millis }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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

    fun subcategoriesFor(category: String): Flow<List<String>> = repo.observeSubcategories(category)

    fun observeItem(id: Long): Flow<MemoryItem?> = repo.observeById(id)

    fun delete(item: MemoryItem) = viewModelScope.launch {
        // 刪走條目就順手收起對應嘅取餐碼常駐通知，唔好留住個死碼
        LiveUpdateManager.dismissPickupCode(getApplication())
        repo.delete(item)
    }

    /** 首頁底部輸入條：直接存入一句文字（由 CaptureCoordinator 用本地規則分析）。 */
    fun saveText(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        CaptureCoordinator.saveText(getApplication<Application>(), trimmed, "隨手記")
    }

    fun deleteAll(ids: List<Long>) = viewModelScope.launch {
        LiveUpdateManager.dismissPickupCode(getApplication())
        repo.deleteByIds(ids)
    }

    fun setPinnedAll(ids: List<Long>, pinned: Boolean) = viewModelScope.launch {
        repo.setPinnedByIds(ids, pinned)
    }

    fun togglePin(item: MemoryItem) = viewModelScope.launch {
        repo.update(item.copy(pinned = !item.pinned))
    }

    /** 加入行事曆後記錄，令首頁待辦清單即刻移除該項。 */
    fun markCalendarAdded(id: Long) {
        val prefs = Prefs(getApplication<Application>())
        prefs.calendarAddedIds = prefs.calendarAddedIds + id
        calendarAddedIds.value = prefs.calendarAddedIds
    }

    fun updateCategory(item: MemoryItem, newCategory: String) = viewModelScope.launch {
        repo.update(item.copy(category = newCategory, subcategory = ""))
    }

    fun updateSubcategory(item: MemoryItem, newSubcategory: String) = viewModelScope.launch {
        repo.update(item.copy(subcategory = newSubcategory))
    }

    fun updateNote(item: MemoryItem, note: String) = viewModelScope.launch {
        repo.update(item.copy(note = note))
    }

    fun reanalyze(item: MemoryItem) = viewModelScope.launch {
        // 先標記分析中，詳情頁即刻有進度顯示，唔好撳完冇反應
        repo.update(item.copy(status = "analyzing"))
        val bmp = item.screenshotPath?.let { path ->
            withContext(Dispatchers.IO) { decodeBitmapDownsampled(path, 4096) }
        }
        val context = getApplication<Application>()
        val cloud = if (CloudAnalyzer.isReady(context)) {
            LiveUpdateManager.showProgress(context, item.id, "雲端 AI 分析中", 0, "分析中")
            CloudAnalyzer.analyze(
                context, item.rawText, item.ocrText, item.sourceLabel, currentCategoryTree(), bmp
            )
        } else null
        // 雲端無結果先用本機模型（LiteRT-LM）；模型未下載／失敗先用本地規則
        val mp = if (cloud == null && MediaPipeAnalyzer.isReady(context)) {
            LiveUpdateManager.showProgress(context, item.id, "本機 AI 分析中", 0, "分析中")
            MediaPipeAnalyzer.analyze(
                context, item.rawText, item.ocrText, item.sourceLabel, currentCategoryTree(), bmp
            )
        } else null
        val result = cloud ?: mp ?: LocalAnalyzer.analyze(item.rawText, item.ocrText, item.sourceLabel)
        repo.update(
            item.copy(
                title = result.title,


                summary = result.summary,
                category = result.category,
                subcategory = result.subcategory,
                tagsCsv = result.tags.joinToString(","),
                entitiesJson = JSONObject(result.entities).toString(),
                actionItemsCsv = result.actionItems.joinToString("\n"),
                status = "done",
                analyzer = when {
                    cloud != null -> "cloud"
                    mp != null -> "mediapipe"
                    else -> "local"
                }
            )
        )
        LiveUpdateManager.finish(context, item.id)
    }
}
