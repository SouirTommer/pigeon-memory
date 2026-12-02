package com.tommer.pigeonmemory.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memory_items ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MemoryItem>>

    @Query(
        """
        SELECT id, createdAt, sourcePackage, sourceLabel, screenshotPath, title, summary, category, subcategory, tagsCsv, entitiesJson, actionItemsCsv, status, analyzer, pinned, sourceUri, note
        FROM memory_items
        WHERE status IN ('done', 'analyzing')
        AND (:category = '全部' OR category = :category)
        AND (:subcategory = '全部' OR subcategory = :subcategory)
        AND (:sourceLabel = '全部' OR sourceLabel = :sourceLabel)
        AND (:query = '' OR title LIKE '%' || :query || '%'
             OR summary LIKE '%' || :query || '%'
             OR rawText LIKE '%' || :query || '%'
             OR tagsCsv LIKE '%' || :query || '%'
             OR sourceLabel LIKE '%' || :query || '%'
             OR category LIKE '%' || :query || '%'
             OR subcategory LIKE '%' || :query || '%'
             OR actionItemsCsv LIKE '%' || :query || '%')
        ORDER BY createdAt DESC
        """
    )
    fun observeFiltered(
        category: String,
        subcategory: String,
        query: String,
        sourceLabel: String
    ): Flow<List<MemoryListItem>>

    @Query("SELECT * FROM memory_items WHERE id = :id")
    suspend fun getById(id: Long): MemoryItem?

    @Query("SELECT * FROM memory_items WHERE id = :id")
    fun observeById(id: Long): Flow<MemoryItem?>

    @Insert
    suspend fun insert(item: MemoryItem): Long

    @Update
    suspend fun update(item: MemoryItem): Int

    @Query("UPDATE memory_items SET pinned = :pinned WHERE id = :id")
    suspend fun updatePinned(id: Long, pinned: Boolean)

    @Query("UPDATE memory_items SET note = :note WHERE id = :id")
    suspend fun updateNote(id: Long, note: String)

    @Query("UPDATE memory_items SET category = :category, subcategory = :subcategory WHERE id = :itemId")
    suspend fun updateCategory(itemId: Long, category: String, subcategory: String)

    @Query("UPDATE memory_items SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query(
        """
        UPDATE memory_items SET
            title = :title,
            summary = :summary,
            category = :category,
            subcategory = :subcategory,
            tagsCsv = :tagsCsv,
            entitiesJson = :entitiesJson,
            actionItemsCsv = :actionItemsCsv,
            ocrText = :ocrText,
            analyzer = :analyzer,
            status = :status
        WHERE id = :id
        """
    )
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
    )

    @Delete
    suspend fun delete(item: MemoryItem)

    @Query("DELETE FROM memory_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("UPDATE memory_items SET pinned = :pinned WHERE id IN (:ids)")
    suspend fun setPinnedByIds(ids: List<Long>, pinned: Boolean)

    @Query("SELECT COUNT(*) FROM memory_items")
    suspend fun count(): Int

    @Query("SELECT * FROM memory_items WHERE status = 'pending'")
    suspend fun getAllPending(): List<MemoryItem>

    @Query("SELECT * FROM memory_items WHERE status = 'pending' AND sourceLabel = :sourceLabel")
    suspend fun getPendingBySourceLabel(sourceLabel: String): List<MemoryItem>

    /** 原子認領：只有仍然 pending 嘅項目可以先進入 analyzing。 */
    @Query("UPDATE memory_items SET status = 'analyzing' WHERE id = :id AND status = 'pending'")
    suspend fun claimPending(id: Long): Int

    @Query("SELECT * FROM memory_items WHERE status = 'pending' AND createdAt < :cutoff")
    suspend fun getStalePending(cutoff: Long): List<MemoryItem>

    @Query("SELECT * FROM memory_items WHERE status = 'analyzing' AND createdAt < :cutoff")
    suspend fun getStaleAnalyzing(cutoff: Long): List<MemoryItem>

    /** 原子補完 stale 分析；若正常分析已先完成，呢次更新會影響 0 列。 */
    @Query(
        """
        UPDATE memory_items SET
            title = :title,
            summary = :summary,
            category = :category,
            subcategory = :subcategory,
            tagsCsv = :tagsCsv,
            entitiesJson = :entitiesJson,
            actionItemsCsv = :actionItemsCsv,
            ocrText = :ocrText,
            analyzer = :analyzer,
            status = 'done'
        WHERE id = :id AND status = 'analyzing'
        """
    )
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
    ): Int

    /** 已用緊嘅分類（連 AI 動態生成嘅）：俾分析 prompt 同篩選 chip 用。 */
    @Query("SELECT DISTINCT category FROM memory_items WHERE status != 'pending' AND category != '待分類'")
    suspend fun usedCategories(): List<String>

    @Query("SELECT DISTINCT category FROM memory_items WHERE status != 'pending' AND category != '待分類'")
    fun observeCategories(): Flow<List<String>>

    /** 某大分類之下用過嘅細分類（俾篩選 chip 用）。 */
    @Query("SELECT DISTINCT subcategory FROM memory_items WHERE status != 'pending' AND category = :category AND subcategory != '' ORDER BY subcategory")
    fun observeSubcategories(category: String): Flow<List<String>>

    /** 分類樹（大分類＋各自細分類）：俾分析 prompt 用，AI 先揀現有、冇先開新。 */
    @Query("SELECT DISTINCT category, subcategory FROM memory_items WHERE status != 'pending' AND category != '待分類'")
    suspend fun usedCategoryPairs(): List<CategoryPair>

    @Query("SELECT category, COUNT(*) AS cnt FROM memory_items WHERE status != 'pending' GROUP BY category")
    fun observeCategoryCounts(): Flow<List<CategoryCount>>

    @Query("SELECT DISTINCT category, subcategory FROM memory_items WHERE status != 'pending' AND category != '待分類'")
    fun observeCategoryPairs(): Flow<List<CategoryPair>>

    /** 已入倉條目用過嘅來源 App（俾「按 App 篩選」chip 用）。 */
    @Query("SELECT DISTINCT sourceLabel FROM memory_items WHERE status != 'pending' AND sourceLabel != '' ORDER BY sourceLabel")
    fun observeSourceLabels(): Flow<List<String>>

    /** 已分析完成但圖庫原圖仲未刪到嘅條目（等授權 MANAGE_MEDIA 後清）。 */
    @Query("SELECT * FROM memory_items WHERE status = 'done' AND sourceUri IS NOT NULL AND sourceUri != ''")
    suspend fun getDoneWithSourceUri(): List<MemoryItem>
}

data class CategoryPair(val category: String, val subcategory: String)
data class CategoryCount(val category: String, val cnt: Int)
