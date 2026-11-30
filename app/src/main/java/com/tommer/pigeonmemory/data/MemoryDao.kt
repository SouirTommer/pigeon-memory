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
        WHERE (:category = '全部' OR category = :category)
        AND (:query = '' OR title LIKE '%' || :query || '%'
             OR summary LIKE '%' || :query || '%'
             OR rawText LIKE '%' || :query || '%'
             OR ocrText LIKE '%' || :query || '%'
             OR tagsCsv LIKE '%' || :query || '%'
             OR sourceLabel LIKE '%' || :query || '%'
             OR category LIKE '%' || :query || '%'
             OR actionItemsCsv LIKE '%' || :query || '%')
        ORDER BY pinned DESC, createdAt DESC
        """
    )
    fun observeFiltered(category: String, query: String): Flow<List<MemoryItem>>

    @Query("SELECT * FROM memory_items WHERE id = :id")
    suspend fun getById(id: Long): MemoryItem?

    @Insert
    suspend fun insert(item: MemoryItem): Long

    @Update
    suspend fun update(item: MemoryItem)

    @Delete
    suspend fun delete(item: MemoryItem)

    @Query("SELECT COUNT(*) FROM memory_items")
    suspend fun count(): Int
}
