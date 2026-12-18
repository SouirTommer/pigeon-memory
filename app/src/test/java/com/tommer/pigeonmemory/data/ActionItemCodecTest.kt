package com.tommer.pigeonmemory.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionItemCodecTest {

    @Test
    fun parse_plainAndDoneItems_stripsPrefixAndIgnoresBlankLines() {
        val csv = "\n帶合約去開會\n☑ 繳電費\n  ☑   回覆郵件  \n☑\n   "
        val parsed = ActionItemCodec.parse(csv)
        assertEquals(
            listOf(
                ActionItem("帶合約去開會", done = false),
                ActionItem("繳電費", done = true),
                ActionItem("回覆郵件", done = true)
            ),
            parsed
        )
        assertEquals(1, ActionItemCodec.remainingCount(csv))
    }

    @Test
    fun toggleAt_flipsDoneStateAndRoundTripsCleanly() {
        val initial = "提前到站\n準備證件"
        assertEquals(2, ActionItemCodec.remainingCount(initial))

        val firstDone = ActionItemCodec.toggleAt(initial, 0)
        assertEquals("☑ 提前到站\n準備證件", firstDone)
        assertEquals(1, ActionItemCodec.remainingCount(firstDone))

        val allDone = ActionItemCodec.toggleAt(firstDone, 1)
        assertEquals("☑ 提前到站\n☑ 準備證件", allDone)
        assertEquals(0, ActionItemCodec.remainingCount(allDone))

        val uncheckFirst = ActionItemCodec.toggleAt(allDone, 0)
        assertEquals("提前到站\n☑ 準備證件", uncheckFirst)
        assertEquals(1, ActionItemCodec.remainingCount(uncheckFirst))

        val backToInitial = ActionItemCodec.toggleAt(uncheckFirst, 1)
        assertEquals(initial, backToInitial)
        assertEquals(2, ActionItemCodec.remainingCount(backToInitial))
    }

    @Test
    fun toggleAt_outOfBounds_returnsOriginal() {
        val csv = "帶合約"
        assertEquals(csv, ActionItemCodec.toggleAt(csv, -1))
        assertEquals(csv, ActionItemCodec.toggleAt(csv, 1))
    }

    @Test
    fun encodeFresh_resetsAndSanitizesAiItems() {
        val encoded = ActionItemCodec.encodeFresh(listOf("☑ 領取包裹", "  聯絡\n客服  ", ""))
        assertEquals("領取包裹\n聯絡 客服", encoded)
        val parsed = ActionItemCodec.parse(encoded)
        assertEquals(2, parsed.size)
        assertFalse(parsed[0].done)
        assertFalse(parsed[1].done)
    }

    @Test
    fun memoryItemAndListItem_helpersStripMarkersAndCountRemaining() {
        val csv = "☑ 買咖啡\n回電話"
        val item = MemoryItem(actionItemsCsv = csv, note = "下午三點前")
        assertEquals(listOf("買咖啡", "回電話"), item.actionItems())
        assertEquals(1, item.remainingActionItemCount())
        assertTrue(item.parsedActionItems()[0].done)
        assertFalse(item.parsedActionItems()[1].done)

        val listItem = MemoryListItem(actionItemsCsv = csv, note = "下午三點前")
        assertEquals(listOf("買咖啡", "回電話"), listItem.actionItems())
        assertEquals(1, listItem.remainingActionItemCount())
        assertEquals("下午三點前", listItem.toPreviewMemoryItem().note)
    }
}
