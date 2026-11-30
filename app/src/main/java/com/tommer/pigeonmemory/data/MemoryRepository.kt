package com.tommer.pigeonmemory.data

import kotlinx.coroutines.flow.Flow

class MemoryRepository(private val dao: MemoryDao) {
    fun observeFiltered(category: String, query: String, sourceLabel: String): Flow<List<MemoryItem>> =
        dao.observeFiltered(category, query, sourceLabel)

    suspend fun getById(id: Long): MemoryItem? = dao.getById(id)
    fun observeById(id: Long): Flow<MemoryItem?> = dao.observeById(id)
    suspend fun insert(item: MemoryItem): Long = dao.insert(item)
    suspend fun update(item: MemoryItem) = dao.update(item)
    suspend fun delete(item: MemoryItem) = dao.delete(item)
    suspend fun deleteByIds(ids: List<Long>) = dao.deleteByIds(ids)
    suspend fun setPinnedByIds(ids: List<Long>, pinned: Boolean) = dao.setPinnedByIds(ids, pinned)
    suspend fun pendingNanoUpgrade(limit: Int): List<MemoryItem> = dao.getPendingNanoUpgrade(limit)
    suspend fun allPending(): List<MemoryItem> = dao.getAllPending()
    suspend fun stalePending(cutoff: Long): List<MemoryItem> = dao.getStalePending(cutoff)
    suspend fun staleAnalyzing(cutoff: Long): List<MemoryItem> = dao.getStaleAnalyzing(cutoff)
    suspend fun usedCategories(): List<String> = dao.usedCategories()
    fun observeCategories(): Flow<List<String>> = dao.observeCategories()
    fun observeSourceLabels(): Flow<List<String>> = dao.observeSourceLabels()
    suspend fun doneWithSourceUri(): List<MemoryItem> = dao.getDoneWithSourceUri()
}
