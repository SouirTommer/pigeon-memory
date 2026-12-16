package com.tommer.pigeonmemory

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.memory.MemoryCache
import com.tommer.pigeonmemory.data.MemoryDatabase
import com.tommer.pigeonmemory.data.MemoryRepository

class PigeonApp : Application(), ImageLoaderFactory {
    val database: MemoryDatabase by lazy { MemoryDatabase.build(this) }
    val repository: MemoryRepository by lazy { MemoryRepository(database.dao()) }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.12)
                    .build()
            }
            .diskCache(null)
            .respectCacheHeaders(false)
            .build()
}
