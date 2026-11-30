package com.tommer.pigeonmemory.analysis

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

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

    /** 離線規則用嘅分類名（只係規則表本身嘅 key，唔會用嚟限制 AI 分類）。 */
    private val knownCategories = listOf(
        "行程活動", "賬單收據", "購物", "餐飲美食", "旅行", "文章知識", "工作", "個人備忘", "其他"
    )

    private val categoryKeywords: Map<String, List<String>> = mapOf(
        "行程活動" to listOf("預約", "活動", "會議", "展覽", "演出", "門票", "報名", "入場", "講座", "課程"),
        "賬單收據" to listOf("賬單", "收據", "金額", "付款", "到期", "HK$", "$", "總計", "發票", "繳費"),
        "購物" to listOf("購物", "訂單", "優惠", "優惠碼", "折扣", "買一送一", "促銷", "特價", "限時", "價格", "加入購物車", "送貨", "退貨"),
        "餐飲美食" to listOf("餐廳", "菜單", "美食", "訂座", "外賣", "咖啡", "食評", "推薦"),
        "旅行" to listOf("旅行", "航班", "酒店", "機票", "行程", "景點", "簽證", "機場"),
        "文章知識" to listOf("文章", "教學", "指南", "研究", "新聞", "知識", "筆記"),
        "工作" to listOf("工作", "項目", "會議紀要", "任務", "截止", "報告", "客戶"),
        "個人備忘" to listOf("備忘", "提醒", "記得", "待辦", "想法")
    )

    private val urlRegex = Regex("""https?://[^\s]+""")
    private val phoneRegex = Regex("""(\+?\d[\d\s\-]{7,}\d)""")
    private val dateRegex = Regex("""\d{4}[-/.年]\d{1,2}[-/.月]\d{1,2}日?|\d{1,2}月\d{1,2}日""")
    private val moneyRegex = Regex("""(HK\$|HKD|¥|US\$|\$)\s?\d[\d,]*(\.\d+)?""")
    // 優惠碼類代碼：英文字母加數字混合、5 位以上（如 OJG1970、WELCOME7）
    private val codeRegex = Regex("""(?i)(?<![A-Z0-9])(?=[A-Z0-9]*[A-Z])(?=[A-Z0-9]*\d)[A-Z0-9]{5,}(?![A-Z0-9])""")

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
            "amounts" to moneyRegex.findAll(text).map { it.value }.distinct().take(5).toList(),
            "codes" to codeRegex.findAll(text).map { it.value.uppercase() }.distinct().take(8).toList()
        ).filterValues { it.isNotEmpty() }

        val actions = mutableListOf<String>()
        entities["dates"]?.firstOrNull()?.let { actions += "留意日期：$it" }
        entities["amounts"]?.firstOrNull()?.let { actions += "涉及金額：$it" }
        if (text.contains("預約") || text.contains("訂座")) actions += "可能需要預約／訂座"
        if (text.contains("到期") || text.contains("繳費")) actions += "可能需要繳費"

        return AnalysisResult(
            title = title,
            summary = summary,
            category = if (category in knownCategories) category else "其他",
            tags = tags.distinct().take(6),
            actionItems = actions.distinct(),
            entities = entities
        )
    }
}

/**
 * 本機 AI 分析（Android AICore + Gemini Nano，經 ML Kit GenAI Prompt API）：
 * 完全喺裝置上運行，唔上傳、唔使 API key。Find X9 Pro 喺支援名單，
 * 但實際可用與否要 runtime checkStatus 先知；不可用／背景被擋就回 null，交返後備路徑。
 */
object NanoAnalyzer {

    private const val TAG = "NanoAnalyzer"

    suspend fun status(): Int = try {
        Generation.getClient().checkStatus()
    } catch (e: Exception) {
        FeatureStatus.UNAVAILABLE
    }

    fun download(): Flow<DownloadStatus> = Generation.getClient().download()

    suspend fun analyze(
        rawText: String, ocrText: String, sourceLabel: String,
        categories: List<String> = emptyList()
    ): AnalysisResult? {
        val text = listOf(rawText, ocrText).filter { it.isNotBlank() }
            .joinToString("\n").take(3000)
        if (text.isBlank()) return null
        return try {
            val model = Generation.getClient()
            val status = model.checkStatus()
            if (status != FeatureStatus.AVAILABLE) {
                android.util.Log.w(TAG, "Nano not available at analyze time, status=$status")
                return null
            }
            val response = model.generateContent(buildPrompt(text, sourceLabel, categories))
            val raw = response.candidates.firstOrNull()?.text ?: return null
            parse(raw)
        } catch (e: Exception) {
            // 背景被 AICore 擋、配額、模型未就緒等一律回 null 交後備；原因寫 log 方便排查
            android.util.Log.e(TAG, "Nano analyze failed", e)
            null
        }
    }

    private fun buildPrompt(text: String, sourceLabel: String, categories: List<String>): String {
        val categoryInstruction = if (categories.isEmpty()) {
            "睇內容作一個貼切嘅短分類名（4字內）"
        } else {
            "從現有分類揀最啱嘅一個：${categories.joinToString("、")}；全部都唔啱先作一個新分類名（4字內），唔好亂開新分類"
        }
        return """
        你係一個個人記憶整理助手。用戶啱啱用手機擷取咗一個畫面，來源 App 係「$sourceLabel」。
        請分析以下擷取文字，用繁體中文回覆，只輸出一個 JSON 物件，唔好加任何解釋或 markdown：
        {"title":"一句短標題（20字內）","summary":"2-4句摘要，列明具體項目（邊間店／平台、咩優惠或重點、幾時到期），唔好寫「多個優惠」呢類空泛字句","category":"$categoryInstruction","tags":["最多5個標籤"],"actionItems":["用戶可能要跟進嘅事項，無就空陣列"],"entities":{"dates":[],"amounts":[],"places":[],"people":[],"codes":[]}}
        codes 放優惠碼、兌換碼、取件碼、訂單編號等用戶可能要複製使用嘅代碼，逐個列出，唔好漏。
        擷取文字：
        $text
        """.trimIndent()
    }

    private fun parse(raw: String): AnalysisResult? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return try {
            val obj = JSONObject(raw.substring(start, end + 1))
            fun JSONArray.toStrings(): List<String> =
                (0 until length()).map { getString(it) }
            val entObj = obj.optJSONObject("entities") ?: JSONObject()
            val entities = mutableMapOf<String, List<String>>()
            for (key in listOf("dates", "amounts", "places", "people", "codes")) {
                val arr = entObj.optJSONArray(key)
                if (arr != null && arr.length() > 0) entities[key] = arr.toStrings()
            }
            // 分類動態生成：接受 AI 作嘅新分類名（短名先收），空白／過長就歸「其他」
            val rawCategory = obj.optString("category", "").trim()
            val category = if (rawCategory.length in 1..10) rawCategory else "其他"
            AnalysisResult(
                title = obj.optString("title", "未命名記憶"),
                summary = obj.optString("summary", ""),
                category = category,
                tags = obj.optJSONArray("tags")?.toStrings() ?: emptyList(),
                actionItems = obj.optJSONArray("actionItems")?.toStrings() ?: emptyList(),
                entities = entities
            )
        } catch (e: Exception) {
            null
        }
    }
}
