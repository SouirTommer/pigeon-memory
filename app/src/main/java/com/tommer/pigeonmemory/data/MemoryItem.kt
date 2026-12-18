package com.tommer.pigeonmemory.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "memory_items",
    indices = [
        Index(value = ["category"]),
        Index(value = ["subcategory"]),
        Index(value = ["createdAt"]),
        Index(value = ["status", "createdAt"], name = "index_memory_items_status_createdAt"),
        Index(value = ["sourceLabel"], name = "index_memory_items_sourceLabel")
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
    val note: String = "",
    @ColumnInfo(defaultValue = "0")
    val archived: Boolean = false
) {
    fun tags(): List<String> = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    fun actionItems(): List<String> = ActionItemCodec.parse(actionItemsCsv).map { it.text }
    fun parsedActionItems(): List<ActionItem> = ActionItemCodec.parse(actionItemsCsv)
    fun remainingActionItemCount(): Int = ActionItemCodec.remainingCount(actionItemsCsv)
}

/**
 * 單筆行動事項及其完成狀態。
 */
data class ActionItem(
    val text: String,
    val done: Boolean = false
)

/**
 * 行動事項儲存編解碼（無需資料庫遷移）：
 * 直接沿用 `actionItemsCsv` 的逐行文字格式，未完成事項維持純文字，
 * 已完成事項加上 `☑ `（U+2611 + 空白）前綴。
 * - 與既有資料及 v1 備份完全相容；
 * - 不含 ASCII 字母（如 `[x]`），避免干擾關鍵字搜尋；
 * - AI 重新分析時以 [encodeFresh] 寫入純文字，完成狀態自然重置。
 */
object ActionItemCodec {
    private const val DONE_MARKER = "\u2611"
    private const val DONE_PREFIX = "$DONE_MARKER "

    fun parse(csv: String): List<ActionItem> =
        csv.split("\n").mapNotNull { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@mapNotNull null
            val isDone = trimmed.startsWith(DONE_MARKER)
            val text = if (isDone) {
                sanitizeText(trimmed.removePrefix(DONE_MARKER))
            } else {
                sanitizeText(trimmed)
            }
            if (text.isEmpty()) null else ActionItem(text = text, done = isDone)
        }

    fun encode(items: List<ActionItem>): String =
        items.mapNotNull { item ->
            val clean = sanitizeText(item.text)
            if (clean.isEmpty()) null
            else if (item.done) "$DONE_PREFIX$clean" else clean
        }.joinToString("\n")

    fun encodeFresh(items: List<String>): String =
        encode(items.map { ActionItem(text = it, done = false) })

    fun toggleAt(csv: String, index: Int): String {
        val list = parse(csv)
        if (index !in list.indices) return csv
        val updated = list.mapIndexed { i, item ->
            if (i == index) item.copy(done = !item.done) else item
        }
        return encode(updated)
    }

    fun remainingCount(csv: String): Int = parse(csv).count { !it.done }

    private fun sanitizeText(raw: String): String {
        var text = raw.replace('\r', ' ').replace('\n', ' ').trim()
        while (text.startsWith(DONE_MARKER)) {
            text = text.removePrefix(DONE_MARKER).trimStart()
        }
        return text
    }
}

data class MemoryListItem(
    val id: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val sourcePackage: String = "",
    val sourceLabel: String = "",
    val screenshotPath: String? = null,
    val title: String = "未命名記憶",
    val summary: String = "",
    val category: String = "其他",
    val subcategory: String = "",
    val tagsCsv: String = "",
    val entitiesJson: String = "{}",
    val actionItemsCsv: String = "",
    val status: String = "done",
    val analyzer: String = "none",
    val pinned: Boolean = false,
    val sourceUri: String? = null,
    val archived: Boolean = false,
    val note: String = ""
) {
    fun actionItems(): List<String> = ActionItemCodec.parse(actionItemsCsv).map { it.text }
    fun parsedActionItems(): List<ActionItem> = ActionItemCodec.parse(actionItemsCsv)
    fun remainingActionItemCount(): Int = ActionItemCodec.remainingCount(actionItemsCsv)

    fun toPreviewMemoryItem(): MemoryItem = MemoryItem(
        id = id,
        createdAt = createdAt,
        sourcePackage = sourcePackage,
        sourceLabel = sourceLabel,
        screenshotPath = screenshotPath,
        rawText = "",
        ocrText = "",
        title = title,
        summary = summary,
        category = category,
        subcategory = subcategory,
        tagsCsv = tagsCsv,
        entitiesJson = entitiesJson,
        actionItemsCsv = actionItemsCsv,
        status = status,
        analyzer = analyzer,
        pinned = pinned,
        sourceUri = sourceUri,
        note = note,
        archived = archived
    )
}
