package com.tommer.pigeonmemory.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "memory_items",
    indices = [
        Index(value = ["category"]),
        Index(value = ["subcategory"]),
        Index(value = ["createdAt"])
    ]
)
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
    /** 細分類（大分類之下嘅具體類型；空字串＝未分）。 */
    val subcategory: String = "",
    val tagsCsv: String = "",
    val entitiesJson: String = "{}",
    val actionItemsCsv: String = "",
    val status: String = "done", // pending | analyzing | done
    val analyzer: String = "none", // none | cloud | mediapipe
    val pinned: Boolean = false,
    /** 圖庫原圖嘅 MediaStore URI（分享入倉等冇原圖嘅情況係 null）。 */
    val sourceUri: String? = null,
    /** 用戶附註。 */
    val note: String = ""
) {
    fun tags(): List<String> = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    fun actionItems(): List<String> =
        actionItemsCsv.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
}
