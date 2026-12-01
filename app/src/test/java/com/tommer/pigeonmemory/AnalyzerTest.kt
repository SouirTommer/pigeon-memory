package com.tommer.pigeonmemory

import com.tommer.pigeonmemory.analysis.AnalysisParser
import com.tommer.pigeonmemory.analysis.LocalAnalyzer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AnalyzerTest {

    // ---------- LocalAnalyzer ----------

    @Test
    fun localAnalyzer_extractsPickupCode() {
        val result = LocalAnalyzer.analyze("KFC 訂單\n取餐號 C946", "", "KFC")
        assertEquals(listOf("C946"), result.entities["codes"])
        assertEquals("待分類", result.category)
        assertEquals("", result.summary)
        assertTrue(result.actionItems.isEmpty())
    }

    @Test
    fun localAnalyzer_extractsPromoCode() {
        val result = LocalAnalyzer.analyze("輸入優惠碼 BFCMAPAC30 即減", "", "")
        assertEquals(listOf("BFCMAPAC30"), result.entities["codes"])
    }

    @Test
    fun localAnalyzer_codeWithoutContextKeywordIsIgnored() {
        val result = LocalAnalyzer.analyze("ABC1234 你好世界", "", "")
        assertTrue(result.entities["codes"].orEmpty().isEmpty())
    }

    @Test
    fun localAnalyzer_yearIsNotACode() {
        val result = LocalAnalyzer.analyze("2026年優惠活動", "", "")
        assertTrue(result.entities["codes"].orEmpty().isEmpty())
    }

    @Test
    fun localAnalyzer_titleIsFirstLine() {
        val result = LocalAnalyzer.analyze("第一行標題\n第二行", "", "")
        assertEquals("第一行標題", result.title)
    }

    // ---------- AnalysisParser.parse ----------

    @Test
    fun nanoParse_fullValidJson() {
        val raw = """
        {"title":"7-11咖啡優惠","summary":"• 7-11咖啡買一送一","category":"購物","subcategory":"便利店","eventTime":"","tags":["7-11","咖啡","優惠"],"actionItems":["12月20日前用優惠碼"],"entities":{"dates":["12月20日"],"amounts":["HK$48"],"places":["旺角彌敦道100號"],"people":["陳大文"],"phones":["12345678"],"codes":["LUNCH10"]}}
        """.trimIndent()

        val result = AnalysisParser.parse(raw)
        assertTrue(result != null)
        val r = result!!
        assertEquals("7-11咖啡優惠", r.title)
        assertEquals("• 7-11咖啡買一送一", r.summary)
        assertEquals("購物", r.category)
        assertEquals("便利店", r.subcategory)
        assertEquals(listOf("7-11", "咖啡", "優惠"), r.tags)
        assertEquals(listOf("12月20日前用優惠碼"), r.actionItems)
        assertEquals(listOf("12月20日"), r.entities["dates"])
        assertEquals(listOf("HK$48"), r.entities["amounts"])
        assertEquals(listOf("旺角彌敦道100號"), r.entities["places"])
        assertEquals(listOf("陳大文"), r.entities["people"])
        assertEquals(listOf("12345678"), r.entities["phones"])
        assertEquals(listOf("LUNCH10"), r.entities["codes"])
        assertFalse(r.entities.containsKey("eventTime"))
    }

    @Test
    fun nanoParse_summaryArrayStringIsCleaned() {
        val raw = """
        {"title":"t","summary":"[\"標籤：優惠資訊\",\"標籤:HK$48\",\"標籤：第三點\",\"標籤：第四點\",\"標籤：第五點\"]","category":"購物","subcategory":"","tags":[],"actionItems":[],"entities":{}}
        """.trimIndent()

        val r = AnalysisParser.parse(raw)!!
        assertEquals("• 優惠資訊\n• HK$48\n• 第三點\n• 第四點", r.summary)
        assertEquals(4, r.summary.lines().size)
        assertFalse(r.summary.contains("標籤"))
    }

    @Test
    fun nanoParse_entityFilters() {
        val raw = """
        {"title":"t","summary":"","category":"購物","subcategory":"","tags":[],"actionItems":[],"entities":{"dates":["下星期","12月20日"],"amounts":["500分","HK$48"],"places":["MTR Mobile App","旺角彌敦道100號"],"people":["BF","陳大文"],"codes":["  LUNCH10  ","LUNCH10",""]}}
        """.trimIndent()

        val r = AnalysisParser.parse(raw)!!
        assertEquals(listOf("12月20日"), r.entities["dates"])
        assertEquals(listOf("HK$48"), r.entities["amounts"])
        assertEquals(listOf("旺角彌敦道100號"), r.entities["places"])
        assertEquals(listOf("陳大文"), r.entities["people"])
        assertEquals(listOf("LUNCH10"), r.entities["codes"])
    }

    @Test
    fun nanoParse_actionItemsFilteredAndDeduped() {
        val raw = """
        {"title":"t","summary":"","category":"購物","subcategory":"","tags":[],"actionItems":["follow我哋","2026年11月4日","12月20日前用優惠碼","12月20日前用優惠碼"],"entities":{}}
        """.trimIndent()

        val r = AnalysisParser.parse(raw)!!
        assertEquals(listOf("12月20日前用優惠碼"), r.actionItems)
    }

    @Test
    fun nanoParse_eventTimeMidnightIsDropped() {
        val r = AnalysisParser.parse(jsonWithEventTime("2030-01-01 00:00"))!!
        assertFalse(r.entities.containsKey("eventTime"))
    }

    @Test
    fun nanoParse_eventTimeInPastIsDropped() {
        val r = AnalysisParser.parse(jsonWithEventTime("2020-01-01 10:00"))!!
        assertFalse(r.entities.containsKey("eventTime"))
    }

    @Test
    fun nanoParse_futureEventTimeIsKept() {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, 7)
        cal.set(Calendar.HOUR_OF_DAY, 10)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val future = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(cal.time)

        val r = AnalysisParser.parse(jsonWithEventTime(future))!!
        assertEquals(listOf(future), r.entities["eventTime"])
    }

    @Test
    fun nanoParse_garbageReturnsNull() {
        assertNull(AnalysisParser.parse("not json at all"))
    }

    @Test
    fun nanoParse_tooLongCategoryBecomesOther() {
        val raw = """
        {"title":"t","summary":"","category":"呢個分類名實在太長超過十個字","subcategory":"","tags":[],"actionItems":[],"entities":{}}
        """.trimIndent()

        // sanity check: the test fixture really is longer than 10 chars
        assertTrue(JSONObject("""{"c":"呢個分類名實在太長超過十個字"}""").getString("c").length > 10)

        val r = AnalysisParser.parse(raw)!!
        assertEquals("其他", r.category)
    }

    private fun jsonWithEventTime(eventTime: String): String =
        """{"title":"t","summary":"","category":"購物","subcategory":"","eventTime":"$eventTime","tags":[],"actionItems":[],"entities":{}}"""
}

