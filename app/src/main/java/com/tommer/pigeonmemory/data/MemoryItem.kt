package com.tommer.pigeonmemory.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "memory_items")
data class MemoryItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val sourcePackage: String = "",
    val sourceLabel: String = "",
    val screenshotPath: String? = null,
    val rawText: String = "",
    val ocrText: String = "",
    val title: String = "未命名記憶",
    val summary: String = "",
    val category: String = "其他",
    val tagsCsv: String = "",
    val entitiesJson: String = "{}",
    val actionItemsCsv: String = "",
    val status: String = "done", // pending | done | failed
    val analyzer: String = "local", // local | nano | muse
    val pinned: Boolean = false,
    /** 圖庫原圖嘅 MediaStore URI（MediaProjection 擷取冇原圖，所以係 null）。 */
    val sourceUri: String? = null
) {
    fun tags(): List<String> = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    fun actionItems(): List<String> =
        actionItemsCsv.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
}

object Categories {
    val ALL = listOf(
        "行程活動", "賬單收據", "購物", "餐飲美食", "旅行", "文章知識", "工作", "個人備忘", "其他"
    )
}
