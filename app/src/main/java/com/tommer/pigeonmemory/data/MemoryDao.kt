package com.tommer.pigeonmemory.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query(
        """
        SELECT id, createdAt, sourcePackage, sourceLabel, screenshotPath, title, summary, category, subcategory, tagsCsv, entitiesJson, actionItemsCsv, status, analyzer, pinned, sourceUri, archived, note
        FROM memory_items
        WHERE status IN ('done', 'analyzing')
        AND archived = 0
        AND (:pinnedOnly = 0 OR pinned = 1)
        AND (:category = '全部' OR category = :category)
        AND (:subcategory = '全部' OR subcategory = :subcategory)
        AND (:sourceLabel = '全部' OR sourceLabel = :sourceLabel)
        AND (:query = '' OR title LIKE '%' || :query || '%'
             OR summary LIKE '%' || :query || '%'
             OR rawText LIKE '%' || :query || '%'
             OR ocrText LIKE '%' || :query || '%'
             OR tagsCsv LIKE '%' || :query || '%'
             OR sourceLabel LIKE '%' || :query || '%'
             OR category LIKE '%' || :query || '%'
             OR subcategory LIKE '%' || :query || '%'
             OR actionItemsCsv LIKE '%' || :query || '%'
             OR note LIKE '%' || :query || '%')
        ORDER BY createdAt DESC
        """
    )
    fun observeFiltered(
        category: String,
        subcategory: String,
        query: String,
        sourceLabel: String,
        pinnedOnly: Boolean = false
    ): Flow<List<MemoryListItem>>

    @Query("SELECT * FROM memory_items WHERE id = :id")
    suspend fun getById(id: Long): MemoryItem?

    @Query("SELECT * FROM memory_items WHERE id = :id")
    fun observeById(id: Long): Flow<MemoryItem?>

    @Insert
    suspend fun insert(item: MemoryItem): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(item: MemoryItem): Long

    @Update
    suspend fun update(item: MemoryItem): Int

    @Query("UPDATE memory_items SET pinned = :pinned WHERE id = :id")
    suspend fun updatePinned(id: Long, pinned: Boolean)

    @Query("UPDATE memory_items SET category = :category, subcategory = :subcategory WHERE id = :itemId")
    suspend fun updateCategory(itemId: Long, category: String, subcategory: String)

    @Query("UPDATE memory_items SET note = :note WHERE id = :id")
    suspend fun updateNote(id: Long, note: String)

    @Query("UPDATE memory_items SET tagsCsv = :tagsCsv WHERE id = :id")
    suspend fun updateTags(id: Long, tagsCsv: String)

    @Query("UPDATE memory_items SET actionItemsCsv = :actionItemsCsv WHERE id = :id")
    suspend fun updateActionItems(id: Long, actionItemsCsv: String)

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
    ): Int

    @Delete
    suspend fun delete(item: MemoryItem)

    @Query("DELETE FROM memory_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT screenshotPath FROM memory_items WHERE id IN (:ids) AND screenshotPath IS NOT NULL")
    suspend fun screenshotPathsByIds(ids: List<Long>): List<String>

    @Query("SELECT COUNT(*) FROM memory_items WHERE screenshotPath = :path")
    suspend fun countByScreenshotPath(path: String): Int

    @Query("SELECT DISTINCT screenshotPath FROM memory_items WHERE screenshotPath IN (:paths)")
    suspend fun existingScreenshotPaths(paths: List<String>): List<String>

    @Query("SELECT screenshotPath FROM memory_items WHERE screenshotPath IS NOT NULL")
    suspend fun allScreenshotPaths(): List<String>

    @Query("UPDATE memory_items SET pinned = :pinned WHERE id IN (:ids)")
    suspend fun setPinnedByIds(ids: List<Long>, pinned: Boolean)

    @Query("SELECT * FROM memory_items WHERE status = 'pending' AND sourceLabel = :sourceLabel")
    suspend fun getPendingBySourceLabel(sourceLabel: String): List<MemoryItem>

    @Query("SELECT id FROM memory_items WHERE status = 'pending' ORDER BY createdAt ASC")
    fun observePendingIds(): Flow<List<Long>>

    @Query("DELETE FROM memory_items WHERE id IN (:ids) AND status = 'pending'")
    suspend fun deletePendingByIds(ids: List<Long>)

    /** 一般分析認領：只認領 pending。 */
    @Query("UPDATE memory_items SET status = 'analyzing' WHERE id = :id AND status = 'pending'")
    suspend fun claimPendingForAnalysis(id: Long): Int

    /** 手動重分析認領：pending 或 done 均可。 */
    @Query("UPDATE memory_items SET status = 'analyzing' WHERE id = :id AND status IN ('pending', 'done')")
    suspend fun claimForReanalysis(id: Long): Int

    /** 原子重設：將仍處於 analyzing 嘅卡住項目退回 pending 以便重新排隊。 */
    @Query("UPDATE memory_items SET status = 'pending' WHERE id = :id AND status = 'analyzing'")
    suspend fun resetToPendingIfAnalyzing(id: Long): Int

    @Query("SELECT * FROM memory_items WHERE status = 'pending' AND createdAt < :cutoff")
    suspend fun getStalePending(cutoff: Long): List<MemoryItem>

    @Query("SELECT * FROM memory_items WHERE status = 'analyzing'")
    suspend fun getAnalyzing(): List<MemoryItem>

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

    /** 分類樹（大分類＋各自細分類）：俾分析 prompt 用，AI 先揀現有、冇先開新。 */
    @Query(
        "SELECT category, subcategory FROM memory_items WHERE status != 'pending' AND category != '待分類' " +
            "GROUP BY category, subcategory ORDER BY COUNT(*) DESC, category ASC, subcategory ASC"
    )
    suspend fun usedCategoryPairs(): List<CategoryPair>

    @Query("SELECT category, COUNT(*) AS cnt FROM memory_items WHERE status != 'pending' AND archived = 0 GROUP BY category")
    fun observeCategoryCounts(): Flow<List<CategoryCount>>

    @Query("SELECT DISTINCT category, subcategory FROM memory_items WHERE status != 'pending' AND category != '待分類' AND archived = 0")
    fun observeCategoryPairs(): Flow<List<CategoryPair>>

    /** 已入倉條目用過嘅來源 App（俾「按 App 篩選」chip 用）。 */
    @Query("SELECT DISTINCT sourceLabel FROM memory_items WHERE status != 'pending' AND sourceLabel != '' AND archived = 0 ORDER BY sourceLabel")
    fun observeSourceLabels(): Flow<List<String>>

    @Query("UPDATE memory_items SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("UPDATE memory_items SET archived = :archived WHERE id IN (:ids)")
    suspend fun setArchivedByIds(ids: List<Long>, archived: Boolean)

    @Query(
        """
        SELECT id, createdAt, sourcePackage, sourceLabel, screenshotPath, title, summary, category, subcategory, tagsCsv, entitiesJson, actionItemsCsv, status, analyzer, pinned, sourceUri, archived, note
        FROM memory_items
        WHERE archived = 1 AND status IN ('done', 'analyzing')
        ORDER BY createdAt DESC
        """
    )
    fun observeArchived(): Flow<List<MemoryListItem>>

    @Query("SELECT id, sourceUri FROM memory_items WHERE status = 'done' AND sourceUri IS NOT NULL AND sourceUri != ''")
    fun observeIngestedSourceUris(): Flow<List<MemorySourceUri>>

    @Query("UPDATE memory_items SET sourceUri = NULL WHERE id IN (:ids)")
    suspend fun clearSourceUris(ids: List<Long>)

    @Query(
        """
        SELECT id, title, category, createdAt
        FROM memory_items
        WHERE status = 'done' AND archived = 0
        ORDER BY createdAt DESC
        LIMIT :limit
        """
    )
    suspend fun getRecentDone(limit: Int = 5): List<WidgetMemoryItem>

    @Query("SELECT * FROM memory_items WHERE status != 'pending' ORDER BY id ASC")
    suspend fun getAllNonPending(): List<MemoryItem>

    @Query("SELECT id, createdAt, title FROM memory_items")
    suspend fun allExistingKeys(): List<ExistingMemoryKey>

}

data class CategoryPair(val category: String, val subcategory: String)
data class CategoryCount(val category: String, val cnt: Int)
data class MemorySourceUri(val id: Long, val sourceUri: String)
data class ExistingMemoryKey(val id: Long, val createdAt: Long, val title: String)
data class WidgetMemoryItem(
    val id: Long,
    val title: String,
    val category: String,
    val createdAt: Long
)
