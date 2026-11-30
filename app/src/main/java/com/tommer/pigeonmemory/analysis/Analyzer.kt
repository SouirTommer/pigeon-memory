package com.tommer.pigeonmemory.analysis

import com.tommer.pigeonmemory.data.Categories
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class AnalysisResult(
    val title: String,
    val summary: String,
    val category: String,
    val tags: List<String>,
    val actionItems: List<String>,
    val entities: Map<String, List<String>>
)

/**
 * 分析器介面。
 * LocalAnalyzer：完全離線、規則式，即時可用，唔上傳任何資料。
 * GeminiAnalyzer：用戶自行喺設定填 Gemini API key 先會啟用，
 * 用 Pigeon（Muse）寫好嘅 prompt 同分類法做摘要／分類／抽取行動項。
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

object GeminiAnalyzer {

    // Pigeon（Muse）設計嘅分析 prompt：要求只回 JSON，方便 App 直接解析。
    private fun buildPrompt(text: String, sourceLabel: String): String = """
        你係一個個人記憶整理助手。用戶啱啱用手機擷取咗一個畫面，來源 App 係「$sourceLabel」。
        請分析以下擷取文字，用繁體中文回覆，只輸出一個 JSON 物件，唔好加任何解釋或 markdown：
        {"title":"一句短標題（20字內）","summary":"2-3句摘要，講清重點","category":"從以下揀一個：行程活動、賬單收據、購物、餐飲美食、旅行、文章知識、工作、個人備忘、其他","tags":["最多5個標籤"],"actionItems":["用戶可能要跟進嘅事項，無就空陣列"],"entities":{"dates":[],"amounts":[],"places":[],"people":[]}}
        擷取文字：
        $text
    """.trimIndent()

    suspend fun analyze(
        apiKey: String,
        rawText: String,
        ocrText: String,
        sourceLabel: String
    ): AnalysisResult? = withContext(Dispatchers.IO) {
        analyzeBlocking(apiKey, rawText, ocrText, sourceLabel)
    }

    private fun analyzeBlocking(
        apiKey: String,
        rawText: String,
        ocrText: String,
        sourceLabel: String
    ): AnalysisResult? {
        val text = listOf(rawText, ocrText).filter { it.isNotBlank() }
            .joinToString("\n").take(8000)
        if (text.isBlank() || apiKey.isBlank()) return null
        return try {
            val url = URL(
                "https://generativelanguage.googleapis.com/v1beta/models/" +
                    "gemini-2.0-flash:generateContent?key=$apiKey"
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
                connectTimeout = 15000
                readTimeout = 30000
            }
            val body = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().apply {
                        put("text", buildPrompt(text, sourceLabel))
                    }))
                }))
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.2)
                })
            }
            OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
            if (conn.responseCode != 200) return null
            val resp = conn.inputStream.bufferedReader().readText()
            val jsonText = JSONObject(resp)
                .getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts")
                .getJSONObject(0).getString("text")
            val obj = JSONObject(jsonText)
            fun JSONArray.toStrings(): List<String> =
                (0 until length()).map { getString(it) }
            val entObj = obj.optJSONObject("entities") ?: JSONObject()
            val entities = mutableMapOf<String, List<String>>()
            for (key in listOf("dates", "amounts", "places", "people")) {
                val arr = entObj.optJSONArray(key)
                if (arr != null && arr.length() > 0) entities[key] = arr.toStrings()
            }
            AnalysisResult(
                title = obj.optString("title", "未命名記憶"),
                summary = obj.optString("summary", ""),
                category = obj.optString("category", "其他")
                    .let { if (it in Categories.ALL) it else "其他" },
                tags = obj.optJSONArray("tags")?.toStrings() ?: emptyList(),
                actionItems = obj.optJSONArray("actionItems")?.toStrings() ?: emptyList(),
                entities = entities
            )
        } catch (e: Exception) {
            null
        }
    }
}
