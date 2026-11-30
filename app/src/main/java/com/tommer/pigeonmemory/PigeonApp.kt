package com.tommer.pigeonmemory

import android.app.Application
import com.tommer.pigeonmemory.data.MemoryDatabase
import com.tommer.pigeonmemory.data.MemoryRepository

class PigeonApp : Application() {
    val database: MemoryDatabase by lazy { MemoryDatabase.build(this) }
    val repository: MemoryRepository by lazy { MemoryRepository(database.dao()) }
}
