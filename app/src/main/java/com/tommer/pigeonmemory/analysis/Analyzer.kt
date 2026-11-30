package com.tommer.pigeonmemory.analysis

import com.tommer.pigeonmemory.data.Categories

data class AnalysisResult(
    val title: String,
    val summary: String,
    val category: String,
    val tags: List<String>,
    val actionItems: List<String>,
    val entities: Map<String, List<String>>
)

/**
 * 分析器。
 * 主分析由 Muse 經通知橋接做（見 NotificationBridge）。
 * LocalAnalyzer：完全離線、規則式，只做 Muse 無回覆時嘅後備。
 */
object LocalAnalyzer {

    private val categoryKeywords: Map<String, List<String>> = mapOf(
        "行程活動" to listOf("預約", "活動", "會議", "展覽", "演出", "門票", "日期", "時間", "地點", "報名"),
        "賬單收據" to listOf("賬單", "收據", "金額", "付款", "到期", "HK$", "$", "總計", "發票", "繳費"),
        "購物" to listOf("購物", "訂單", "優惠", "折扣", "價格", "加入購物車", "送貨", "退貨"),
        "餐飲美食" to listOf("餐廳", "菜單", "美食", "訂座", "外賣", "咖啡", "食評", "推薦"),
        "旅行" to listOf("旅行", "航班", "酒店", "機票", "行程", "景點", "簽證", "機場"),
        "文章知識" to listOf("文章", "教學", "指南", "研究", "新聞", "知識", "筆記"),
        "工作" to listOf("工作", "項目", "會議紀要", "任務", "截止", "報告", "客戶"),
        "個人備忘" to listOf("備忘", "提醒", "記得", "待辦", "想法")
    )

    private val urlRegex = Regex("""https?://[^\s]+""")
    private val phoneRegex = Regex("""(\+?\d[\d\s\-]{7,}\d)""")
    private val dateRegex = Regex("""\d{4}[-/年]\d{1,2}[-/月]\d{1,2}日?|\d{1,2}月\d{1,2}日""")
    private val moneyRegex = Regex("""(HK\$|HKD|¥|US\$|\$)\s?\d[\d,]*(\.\d+)?""")

    fun analyze(rawText: String, ocrText: String, sourceLabel: String): AnalysisResult {
        val text = listOf(rawText, ocrText).filter { it.isNotBlank() }.joinToString("\n").trim()
        val lines = text.lines().map { it.trim() }.filter { it.length >= 2 }

        val title = lines.firstOrNull()?.take(40)
            ?: sourceLabel.ifBlank { "畫面擷取" }

        val summary = lines.take(4).joinToString(" ").take(180)
            .ifBlank { "已擷取畫面，暫時未有文字內容。" }

        val category = categoryKeywords.entries
            .maxByOrNull { (_, kws) -> kws.count { text.contains(it, ignoreCase = true) } }
            ?.takeIf { (_, kws) -> kws.any { text.contains(it, ignoreCase = true) } }
            ?.key ?: "其他"

        val tags = mutableListOf<String>()
        if (sourceLabel.isNotBlank()) tags += sourceLabel
        categoryKeywords[category]?.filter { text.contains(it, ignoreCase = true) }
            ?.take(3)?.let { tags += it }

        val entities = mapOf(
            "urls" to urlRegex.findAll(text).map { it.value }.distinct().take(5).toList(),
            "phones" to phoneRegex.findAll(text).map { it.value.trim() }.distinct().take(5).toList(),
            "dates" to dateRegex.findAll(text).map { it.value }.distinct().take(5).toList(),
            "amounts" to moneyRegex.findAll(text).map { it.value }.distinct().take(5).toList()
        ).filterValues { it.isNotEmpty() }

        val actions = mutableListOf<String>()
        entities["dates"]?.firstOrNull()?.let { actions += "留意日期：$it" }
        entities["amounts"]?.firstOrNull()?.let { actions += "涉及金額：$it" }
        if (text.contains("預約") || text.contains("訂座")) actions += "可能需要預約／訂座"
        if (text.contains("到期") || text.contains("繳費")) actions += "可能需要繳費"

        return AnalysisResult(
            title = title,
            summary = summary,
            category = if (category in Categories.ALL) category else "其他",
            tags = tags.distinct().take(6),
            actionItems = actions.distinct(),
            entities = entities
        )
    }
}
