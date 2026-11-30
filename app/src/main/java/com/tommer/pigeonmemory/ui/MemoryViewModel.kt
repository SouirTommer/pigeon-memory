package com.tommer.pigeonmemory.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.analysis.LocalAnalyzer
import com.tommer.pigeonmemory.analysis.NanoAnalyzer
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.capture.LiveUpdateManager
import com.tommer.pigeonmemory.data.MemoryItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
    val appFilter = MutableStateFlow("全部")

    val items: StateFlow<List<MemoryItem>> =
        combine(category, query, appFilter) { c, q, a -> Triple(c, q, a) }
            .flatMapLatest { (c, q, a) -> repo.observeFiltered(c, q, a) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 現有分類 = 預設分類 + 資料庫入面用緊嘅（連 AI 動態生成嘅）。 */
    val categories: StateFlow<List<String>> =
        repo.observeCategories()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 用過嘅來源 App（唔包空字串）。 */
    val sourceApps: StateFlow<List<String>> =
        repo.observeSourceLabels()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun currentCategories(): List<String> =
        repo.usedCategories()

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

    fun updateCategory(item: MemoryItem, newCategory: String) = viewModelScope.launch {
        repo.update(item.copy(category = newCategory))
    }

    fun updateNote(item: MemoryItem, note: String) = viewModelScope.launch {
        repo.update(item.copy(note = note))
    }

    fun reanalyze(item: MemoryItem) = viewModelScope.launch {
        // 先標記分析中，詳情頁即刻有進度顯示，唔好撳完冇反應
        repo.update(item.copy(status = "analyzing"))
        val bmp = item.screenshotPath?.let { android.graphics.BitmapFactory.decodeFile(it) }
        val nano = (bmp?.let { NanoAnalyzer.analyzeImage(it, item.sourceLabel, currentCategories()) }
            ?: NanoAnalyzer.analyze(item.rawText, item.ocrText, item.sourceLabel, currentCategories()))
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
