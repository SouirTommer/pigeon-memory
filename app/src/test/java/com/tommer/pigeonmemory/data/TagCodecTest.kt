package com.tommer.pigeonmemory.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagCodecTest {

    @Test
    fun sanitize_trimsCollapsesWhitespaceStripsCommasAndEnforcesLength() {
        assertEquals("咖啡 筆記", TagCodec.sanitize("  咖啡,\n  筆記  "))
        assertEquals("", TagCodec.sanitize("  , \n  "))
        val longTag = "a".repeat(TagCodec.MAX_TAG_LENGTH + 10)
        assertEquals(TagCodec.MAX_TAG_LENGTH, TagCodec.sanitize(longTag).length)
    }

    @Test
    fun parseAndAdd_deduplicatesCaseInsensitively() {
        val initial = "Kotlin, 會議 , kotlin,  "
        assertEquals(listOf("Kotlin", "會議"), TagCodec.parse(initial))
        assertTrue(TagCodec.contains(initial, "KOTLIN"))
        assertFalse(TagCodec.contains(initial, "Java"))

        assertEquals("Kotlin,會議", TagCodec.add(initial, "  kotlin "))
        assertEquals("Kotlin,會議,重要", TagCodec.add(initial, "  重要  "))
    }

    @Test
    fun add_respectsMaxTagsLimit() {
        val full = (1..TagCodec.MAX_TAGS).joinToString(",") { "tag$it" }
        assertEquals(full, TagCodec.add(full, "extra"))
    }

    @Test
    fun remove_removesCaseInsensitivelyAndPreservesOrder() {
        val csv = "Kotlin,會議,重要"
        assertEquals("Kotlin,重要", TagCodec.remove(csv, "會議"))
        assertEquals("會議,重要", TagCodec.remove(csv, "kotlin"))
        assertEquals("Kotlin,會議,重要", TagCodec.remove(csv, "不存在"))
    }

    @Test
    fun mergeOnReanalysis_preservesUserTagsDeduplicatesAndFiltersCategory() {
        val existing = "舊AI,Kotlin,自訂標籤"
        val merged = TagCodec.mergeOnReanalysis(
            existingCsv = existing,
            newTags = listOf("新AI", "kotlin", "工作"),
            newCategory = "工作",
            newSubcategory = "會議"
        )
        assertEquals(listOf("新AI", "kotlin", "舊AI", "自訂標籤"), merged)
    }

    @Test
    fun mergeOnReanalysis_capsTotalAndRetainsMostRecentExistingTags() {
        val existing = (1..10).joinToString(",") { "old$it" }
        val merged = TagCodec.mergeOnReanalysis(
            existingCsv = existing,
            newTags = listOf("new1", "new2", "new3", "new4"),
            maxCount = 12
        )
        assertEquals(12, merged.size)
        assertEquals(
            listOf("new1", "new2", "new3", "new4", "old3", "old4", "old5", "old6", "old7", "old8", "old9", "old10"),
            merged
        )
    }
}
