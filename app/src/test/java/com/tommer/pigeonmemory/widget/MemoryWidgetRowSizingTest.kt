package com.tommer.pigeonmemory.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class MemoryWidgetRowSizingTest {

    @Test
    fun resolveWidgetRowCount_missingOrNonPositiveHeight_usesDefaultThree() {
        assertEquals(WIDGET_DEFAULT_ITEMS, resolveWidgetRowCount(0))
        assertEquals(WIDGET_DEFAULT_ITEMS, resolveWidgetRowCount(-1))
    }

    @Test
    fun resolveWidgetRowCount_compactHeight_showsTwoRows() {
        assertEquals(2, resolveWidgetRowCount(110))
        assertEquals(2, resolveWidgetRowCount(150))
        assertEquals(2, resolveWidgetRowCount(187))
    }

    @Test
    fun resolveWidgetRowCount_mediumAndTallHeights_scaleUpToFive() {
        assertEquals(3, resolveWidgetRowCount(188))
        assertEquals(3, resolveWidgetRowCount(231))
        assertEquals(4, resolveWidgetRowCount(232))
        assertEquals(4, resolveWidgetRowCount(275))
        assertEquals(5, resolveWidgetRowCount(276))
        assertEquals(5, resolveWidgetRowCount(420))
    }
}
