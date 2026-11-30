package com.tommer.pigeonmemory.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memory_items ORDER BY pinned DESC, createdAt DESC")
    fun observeAll(): Flow<List<MemoryItem>>

    @Query(
        """
        SELECT * FROM memory_items
        WHERE status != 'pending'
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
             OR actionItemsCsv LIKE '%' || :query || '%')
        ORDER BY pinned DESC, createdAt DESC
        """
    )
    fun observeFiltered(
        category: String,
        subcategory: String,
        query: String,
        sourceLabel: String
    ): Flow<List<MemoryItem>>

    @Query("SELECT * FROM memory_items WHERE id = :id")
    suspend fun getById(id: Long): MemoryItem?

    @Query("SELECT * FROM memory_items WHERE id = :id")
    fun observeById(id: Long): Flow<MemoryItem?>

    @Insert
    suspend fun insert(item: MemoryItem): Long

    @Update
    suspend fun update(item: MemoryItem)

    @Delete
    suspend fun delete(item: MemoryItem)

    @Query("DELETE FROM memory_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("UPDATE memory_items SET pinned = :pinned WHERE id IN (:ids)")
    suspend fun setPinnedByIds(ids: List<Long>, pinned: Boolean)

    @Query("SELECT COUNT(*) FROM memory_items")
    suspend fun count(): Int

    /** 待本機 AI 補分析：擷取嗰刻 Nano 被 AICore 背景限制擋住、只用本地規則出咗暫定結果嘅條目。 */
    @Query("SELECT * FROM memory_items WHERE analyzer IN ('local', 'mediapipe') AND status = 'done' ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getPendingNanoUpgrade(limit: Int): List<MemoryItem>

    @Query("SELECT * FROM memory_items WHERE status = 'pending'")
    suspend fun getAllPending(): List<MemoryItem>

    @Query("SELECT * FROM memory_items WHERE status = 'pending' AND createdAt < :cutoff")
    suspend fun getStalePending(cutoff: Long): List<MemoryItem>

    @Query("SELECT * FROM memory_items WHERE status = 'analyzing' AND createdAt < :cutoff")
    suspend fun getStaleAnalyzing(cutoff: Long): List<MemoryItem>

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

    /** 已入倉條目用過嘅來源 App（俾「按 App 篩選」chip 用）。 */
    @Query("SELECT DISTINCT sourceLabel FROM memory_items WHERE status != 'pending' AND sourceLabel != '' ORDER BY sourceLabel")
    fun observeSourceLabels(): Flow<List<String>>

    /** 已分析完成但圖庫原圖仲未刪到嘅條目（等授權 MANAGE_MEDIA 後清）。 */
    @Query("SELECT * FROM memory_items WHERE status = 'done' AND sourceUri IS NOT NULL AND sourceUri != ''")
    suspend fun getDoneWithSourceUri(): List<MemoryItem>
}

data class CategoryPair(val category: String, val subcategory: String)
