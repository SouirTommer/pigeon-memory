package com.tommer.pigeonmemory.data

import com.tommer.pigeonmemory.analysis.AnalysisParser
import kotlinx.coroutines.flow.Flow

class MemoryRepository(private val dao: MemoryDao) {
    fun observeFiltered(
        category: String,
        subcategory: String,
        query: String,
        sourceLabel: String,
        pinnedOnly: Boolean = false
    ): Flow<List<MemoryListItem>> =
        dao.observeFiltered(category, subcategory, query, sourceLabel, pinnedOnly)

    /** 分類樹字串：最多 60 個分類名，名稱截至 40 字（兼容英文分類），避免 prompt 無限膨脹。 */
    suspend fun categoryTree(): String {
        val pairs = dao.usedCategoryPairs()
        if (pairs.isEmpty()) return ""
        var remainingNames = 60
        return pairs.groupBy { it.category }.entries.mapNotNull { (rawCat, list) ->
            if (remainingNames <= 0) return@mapNotNull null
            val cat = rawCat.take(AnalysisParser.MAX_CATEGORY_LENGTH_EN)
            remainingNames--
            val subs = list.map { it.subcategory.take(AnalysisParser.MAX_CATEGORY_LENGTH_EN) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(remainingNames)
            remainingNames -= subs.size
            if (subs.isEmpty()) cat else "$cat（細分類：${subs.joinToString("、")}）"
        }.joinToString("；")
    }

    suspend fun getById(id: Long): MemoryItem? = dao.getById(id)
    fun observeById(id: Long): Flow<MemoryItem?> = dao.observeById(id)
    suspend fun insert(item: MemoryItem): Long = dao.insert(item)
    suspend fun update(item: MemoryItem): Int = dao.update(item)
    suspend fun updatePinned(id: Long, pinned: Boolean) = dao.updatePinned(id, pinned)
    suspend fun updateCategory(itemId: Long, category: String, subcategory: String) =
        dao.updateCategory(itemId, category, subcategory)
    suspend fun updateNote(id: Long, note: String) = dao.updateNote(id, note)
    suspend fun updateTags(id: Long, tagsCsv: String) = dao.updateTags(id, tagsCsv)
    suspend fun updateActionItems(id: Long, actionItemsCsv: String) =
        dao.updateActionItems(id, actionItemsCsv)
    suspend fun updateStatus(id: Long, status: String) = dao.updateStatus(id, status)
    suspend fun updateAnalysisResult(
        id: Long,
        title: String,
        summary: String,
        category: String,
        subcategory: String,
        tagsCsv: String,
        entitiesJson: String,
        actionItemsCsv: String,
        ocrText: String,
        analyzer: String,
        status: String
    ): Int = dao.updateAnalysisResult(
        id, title, summary, category, subcategory, tagsCsv, entitiesJson,
        actionItemsCsv, ocrText, analyzer, status
    )
    suspend fun delete(item: MemoryItem) = dao.delete(item)
    suspend fun deleteByIds(ids: List<Long>) {
        if (ids.isEmpty()) return
        ids.chunked(IN_QUERY_CHUNK_SIZE).forEach { chunk -> dao.deleteByIds(chunk) }
    }

    suspend fun screenshotPathsByIds(ids: List<Long>): List<String> {
        if (ids.isEmpty()) return emptyList()
        return ids.chunked(IN_QUERY_CHUNK_SIZE).flatMap { chunk -> dao.screenshotPathsByIds(chunk) }
    }

    suspend fun countByScreenshotPath(path: String): Int = dao.countByScreenshotPath(path)

    suspend fun existingScreenshotPaths(paths: List<String>): Set<String> {
        if (paths.isEmpty()) return emptySet()
        return paths.chunked(IN_QUERY_CHUNK_SIZE)
            .flatMapTo(HashSet()) { chunk -> dao.existingScreenshotPaths(chunk) }
    }
    suspend fun allScreenshotPaths(): List<String> = dao.allScreenshotPaths()

    suspend fun setPinnedByIds(ids: List<Long>, pinned: Boolean) {
        if (ids.isEmpty()) return
        ids.chunked(IN_QUERY_CHUNK_SIZE).forEach { chunk -> dao.setPinnedByIds(chunk, pinned) }
    }
    suspend fun pendingBySourceLabel(sourceLabel: String): List<MemoryItem> =
        dao.getPendingBySourceLabel(sourceLabel)
    fun observePendingIds(): Flow<List<Long>> = dao.observePendingIds()
    suspend fun deletePendingByIds(ids: List<Long>) {
        if (ids.isEmpty()) return
        ids.chunked(IN_QUERY_CHUNK_SIZE).forEach { chunk -> dao.deletePendingByIds(chunk) }
    }
    suspend fun claimPendingForAnalysis(id: Long): Int = dao.claimPendingForAnalysis(id)
    suspend fun claimForReanalysis(id: Long): Int = dao.claimForReanalysis(id)
    suspend fun resetToPendingIfAnalyzing(id: Long): Int = dao.resetToPendingIfAnalyzing(id)
    suspend fun stalePending(cutoff: Long): List<MemoryItem> = dao.getStalePending(cutoff)
    suspend fun analyzing(): List<MemoryItem> = dao.getAnalyzing()
    suspend fun completeIfStillAnalyzing(
        id: Long,
        title: String,
        summary: String,
        category: String,
        subcategory: String,
        tagsCsv: String,
        entitiesJson: String,
        actionItemsCsv: String,
        ocrText: String,
        analyzer: String
    ): Int = dao.completeIfStillAnalyzing(
        id, title, summary, category, subcategory, tagsCsv, entitiesJson,
        actionItemsCsv, ocrText, analyzer
    )
    fun observeCategoryCounts(): Flow<List<CategoryCount>> = dao.observeCategoryCounts()
    fun observeCategoryPairs(): Flow<List<CategoryPair>> = dao.observeCategoryPairs()
    fun observeSourceLabels(): Flow<List<String>> = dao.observeSourceLabels()
    suspend fun setArchived(id: Long, archived: Boolean) = dao.setArchived(id, archived)
    suspend fun setArchivedByIds(ids: List<Long>, archived: Boolean) {
        if (ids.isEmpty()) return
        ids.chunked(IN_QUERY_CHUNK_SIZE).forEach { chunk -> dao.setArchivedByIds(chunk, archived) }
    }

    fun observeArchived(): Flow<List<MemoryListItem>> = dao.observeArchived()
    fun observeIngestedSourceUris(): Flow<List<MemorySourceUri>> = dao.observeIngestedSourceUris()
    suspend fun clearSourceUris(ids: List<Long>) {
        if (ids.isEmpty()) return
        ids.chunked(IN_QUERY_CHUNK_SIZE).forEach { chunk -> dao.clearSourceUris(chunk) }
    }

    suspend fun recentDoneForWidget(limit: Int = 5): List<WidgetMemoryItem> =
        dao.getRecentDone(limit)

    suspend fun getAllNonPending(): List<MemoryItem> = dao.getAllNonPending()
    suspend fun allExistingKeys(): List<ExistingMemoryKey> = dao.allExistingKeys()
    suspend fun insertIgnore(item: MemoryItem): Long = dao.insertIgnore(item)

    companion object {
        private const val IN_QUERY_CHUNK_SIZE = 500
    }
}
