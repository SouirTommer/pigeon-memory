package com.tommer.pigeonmemory.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Locale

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
    fun tags(): List<String> = TagCodec.parse(tagsCsv)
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

/**
 * 標籤儲存編解碼（沿用既有 `tagsCsv` 逗號分隔格式，無需資料庫遷移）：
 * - 正規化：移除逗號與換行、壓縮空白、限制單一標籤長度；
 * - 去重：不分大小寫保留首次出現的大小寫形式；
 * - 重新分析合併：保留新 AI 標籤並併入既有標籤（聯集去重、排除與新分類／子分類相同者、上限 [MAX_TAGS]）。
 */
object TagCodec {
    const val MAX_TAG_LENGTH = 24
    const val MAX_TAGS = 12
    private val WHITESPACE_REGEX = Regex("""\s+""")

    fun sanitize(raw: String): String =
        raw.replace(',', ' ')
            .replace('\r', ' ')
            .replace('\n', ' ')
            .trim()
            .replace(WHITESPACE_REGEX, " ")
            .take(MAX_TAG_LENGTH)
            .trim()

    fun parse(csv: String): List<String> = dedupe(csv.split(","))

    fun encode(tags: List<String>, maxCount: Int = MAX_TAGS): String =
        dedupe(tags).take(maxCount).joinToString(",")

    fun contains(csv: String, tag: String): Boolean {
        val target = sanitize(tag)
        if (target.isEmpty()) return false
        val key = target.lowercase(Locale.ROOT)
        return parse(csv).any { it.lowercase(Locale.ROOT) == key }
    }

    fun add(csv: String, rawTag: String, maxCount: Int = MAX_TAGS): String {
        val clean = sanitize(rawTag)
        if (clean.isEmpty()) return csv
        val existing = parse(csv)
        val key = clean.lowercase(Locale.ROOT)
        if (existing.any { it.lowercase(Locale.ROOT) == key }) return encode(existing, maxCount)
        if (existing.size >= maxCount) return encode(existing, maxCount)
        return encode(existing + clean, maxCount)
    }

    fun remove(csv: String, tag: String): String {
        val target = sanitize(tag)
        if (target.isEmpty()) return csv
        val key = target.lowercase(Locale.ROOT)
        return parse(csv)
            .filterNot { it.lowercase(Locale.ROOT) == key }
            .joinToString(",")
    }

    /**
     * 重新分析時合併新 AI 標籤與既有標籤：
     * 新標籤優先保留，再補回不重複的既有標籤（超過上限時優先保留較後加入的既有標籤，以保住自訂標籤）。
     */
    fun mergeOnReanalysis(
        existingCsv: String,
        newTags: List<String>,
        newCategory: String = "",
        newSubcategory: String = "",
        maxCount: Int = MAX_TAGS
    ): List<String> {
        fun matchesCategory(tag: String): Boolean =
            (newCategory.isNotBlank() && tag.equals(newCategory, ignoreCase = true)) ||
                (newSubcategory.isNotBlank() && tag.equals(newSubcategory, ignoreCase = true))

        val filteredNew = dedupe(newTags).filterNot(::matchesCategory).take(maxCount)
        val newKeys = filteredNew.mapTo(HashSet()) { it.lowercase(Locale.ROOT) }
        val carriedExisting = parse(existingCsv).filterNot { tag ->
            tag.lowercase(Locale.ROOT) in newKeys || matchesCategory(tag)
        }
        val remainingSlots = (maxCount - filteredNew.size).coerceAtLeast(0)
        return filteredNew + carriedExisting.takeLast(remainingSlots)
    }

    private fun dedupe(rawTags: Iterable<String>): List<String> {
        val seen = HashSet<String>()
        val result = mutableListOf<String>()
        for (raw in rawTags) {
            val clean = sanitize(raw)
            if (clean.isEmpty()) continue
            if (seen.add(clean.lowercase(Locale.ROOT))) {
                result += clean
            }
        }
        return result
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
