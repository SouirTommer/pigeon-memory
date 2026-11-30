package com.tommer.pigeonmemory.data

import kotlinx.coroutines.flow.Flow

class MemoryRepository(private val dao: MemoryDao) {
    fun observeFiltered(category: String, query: String): Flow<List<MemoryItem>> =
        dao.observeFiltered(category, query)

    suspend fun getById(id: Long): MemoryItem? = dao.getById(id)
    suspend fun insert(item: MemoryItem): Long = dao.insert(item)
    suspend fun update(item: MemoryItem) = dao.update(item)
    suspend fun delete(item: MemoryItem) = dao.delete(item)
    suspend fun pendingNanoUpgrade(limit: Int): List<MemoryItem> = dao.getPendingNanoUpgrade(limit)
}
