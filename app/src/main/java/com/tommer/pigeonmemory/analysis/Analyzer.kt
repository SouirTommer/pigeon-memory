package com.tommer.pigeonmemory.analysis

import org.json.JSONArray
import org.json.JSONObject

data class AnalysisResult(
    val title: String,
    val summary: String,
    val category: String,
    val subcategory: String = "",
    val tags: List<String>,
    val actionItems: List<String>,
    val entities: Map<String, List<String>>
)

/** AI 全部失敗時的基本記錄：只保留標題，唔做任何抽取，等用戶之後重新分析。 */
fun bareFallbackResult(rawText: String, ocrText: String, sourceLabel: String): AnalysisResult {
    val title = (ocrText + "\n" + rawText).lines()
        .map { it.trim() }.firstOrNull { it.length >= 2 }?.take(40)
        ?: sourceLabel.ifBlank { "畫面擷取" }
    return AnalysisResult(
        title = title,
        summary = "",
        category = "待分類",
        subcategory = "",
        tags = emptyList(),
        actionItems = emptyList(),
        entities = emptyMap()
    )
}

/**
 * 解析本機 AI（MediaPipeAnalyzer / LiteRT-LM）回傳嘅 JSON，同埋組 prompt。
 * 唔再有任何 ML Kit GenAI／Gemini Nano 依賴。
 */
object AnalysisParser {

    internal fun buildImagePrompt(sourceLabel: String, categoryTree: String, ocrText: String = ""): String {
        val categoryInstruction = if (categoryTree.isBlank()) {
            "擬定一個貼切的大分類名稱（2-4字，要足夠寬泛，例如購物、餐飲、行程、賬單、工作、旅行、文章、備忘這類大方向，不要過於狹窄）和一個細分類名稱（2-6字，大分類之下的具體類型）"
        } else {
            "現有分類樹：$categoryTree。大分類必須先從現有大分類中選擇最合適的一個，全部不合適才擬定新大分類（2-4字，足夠寬泛）；細分類先從該大分類現有細分類中選擇，沒有合適的才擬定新細分類（2-6字）；看不出細分類就留空字串。不要隨意開新分類"
        }
        val today = java.text.SimpleDateFormat("yyyy-MM-dd（EEEE）", java.util.Locale.CHINESE).format(java.util.Date())
        return """
        你係一個個人記憶整理助手。今日係 $today。用戶截咗一張圖（來源 App 係「$sourceLabel」），內容可以係任何嘢（筆記、文章、對話、賬單、優惠、活動等），請直接閱讀圖片，整理成結構化記憶。只可以用圖片睇到嘅內容，唔准估、唔准用常識補完。
        用繁體中文回覆，只輸出一個 JSON 物件，唔好加解釋或 markdown：
        {"title":"20字內標題，寫明主題＋關鍵名詞","summary":"• 逐點列重點，最多4點，每點一行；第一點一句講完整件事；數字、金額、日期、代碼逐字照抄；不要抄宣傳句；冇重點就空字串","category":"$categoryInstruction","subcategory":"細分類（2-6字；看不出就空字串）","eventTime":"yyyy-MM-dd HH:mm（預約／活動／會議開始時間；全日活動寫 yyyy-MM-dd；相對日期按今日換算；冇明確日期就空，絕對不准充數）","eventEndTime":"yyyy-MM-dd HH:mm 或 yyyy-MM-dd（結束時間；冇就空；必須 >= 開始）","tags":["2-4個日後搵返用嘅關鍵字"],"actionItems":["只放用戶本人要跟進嘅動作；通常係空"],"entities":{"dates":[],"amounts":[],"places":[],"people":[],"phones":[],"codes":[]}}
        鐵律：只寫圖片明確有嘅嘢，寧缺勿濫，唔肯定就唔寫。
        dates 只放有跟進意義嘅日期（到期／截止／完結日）；amounts 要有貨幣符號，關係照原文；places 只放實體地址／場地（品牌、App 名、城市唔算）；people 只放明確人名；phones 只放明確電話。
        codes 只放明確標示嘅代碼，逐字照抄；「訂單號碼」「取餐號」「取件碼」旁邊嘅號碼要放入並保留 #（「訂單號碼：#803」→ ["#803"]），純追蹤用長編號唔放。
        範例（只學格式，唔好抄內容）：「下星期三下晝3點喺灣仔會議室開會，記得帶合約」→ {"title":"灣仔會議下星期三3點","summary":"• 下星期三下晝3點喺灣仔會議室開會，記得帶合約","category":"工作","subcategory":"會議","eventTime":"2026-12-09 15:00","eventEndTime":"","tags":["灣仔","會議","合約"],"actionItems":["帶合約去開會"],"entities":{"dates":[],"amounts":[],"places":["灣仔會議室"],"people":[],"phones":[],"codes":[]}}
        ${if (ocrText.isNotBlank()) "OCR 辨認文字（專有名詞、數字、代碼以這裡的字為準）：\n" + ocrText.take(1500) else ""}
        """.trimIndent()
    }

    internal fun buildPrompt(text: String, sourceLabel: String, categoryTree: String): String {
        val categoryInstruction = if (categoryTree.isBlank()) {
            "擬定一個貼切的大分類名稱（2-4字，要足夠寬泛，例如購物、餐飲、行程、賬單、工作、旅行、文章、備忘這類大方向，不要過於狹窄）和一個細分類名稱（2-6字，大分類之下的具體類型）"
        } else {
            "現有分類樹：$categoryTree。大分類必須先從現有大分類中選擇最合適的一個，全部不合適才擬定新大分類（2-4字，足夠寬泛）；細分類先從該大分類現有細分類中選擇，沒有合適的才擬定新細分類（2-6字）；看不出細分類就留空字串。不要隨意開新分類"
        }
        val today = java.text.SimpleDateFormat("yyyy-MM-dd（EEEE）", java.util.Locale.CHINESE).format(java.util.Date())
        return """
        用戶啱啱擷取咗一個畫面，來源 App 係「$sourceLabel」。請分析以下擷取文字，內容可以係任何嘢（筆記、文章、對話、賬單、優惠、活動等），用繁體中文回覆，只輸出一個 JSON 物件，唔好加解釋或 markdown：
        {"title":"20字內標題，寫明主題＋關鍵名詞","summary":"• 逐點列重點，最多4點，每點一行；第一點一句講完整件事；數字、金額、日期、代碼逐字照抄；不要抄宣傳句；冇重點就空字串","category":"$categoryInstruction","subcategory":"細分類（2-6字；看不出就空字串）","eventTime":"yyyy-MM-dd HH:mm（預約／活動／會議開始時間；全日活動寫 yyyy-MM-dd；相對日期按今日換算；冇明確日期就空，絕對不准充數）","eventEndTime":"yyyy-MM-dd HH:mm 或 yyyy-MM-dd（結束時間；冇就空；必須 >= 開始）","tags":["2-4個日後搵返用嘅關鍵字"],"actionItems":["只放用戶本人要跟進嘅動作；通常係空"],"entities":{"dates":[],"amounts":[],"places":[],"people":[],"phones":[],"codes":[]}}
        鐵律：只寫文字明確有嘅嘢，寧缺勿濫，唔肯定就唔寫。
        dates 只放有跟進意義嘅日期（到期／截止／完結日）；amounts 要有貨幣符號，關係照原文；places 只放實體地址／場地（品牌、App 名、城市唔算）；people 只放明確人名；phones 只放明確電話。
        codes 只放明確標示嘅代碼，逐字照抄；「訂單號碼」「取餐號」「取件碼」旁邊嘅號碼要放入並保留 #（「訂單號碼：#803」→ ["#803"]），純追蹤用長編號唔放。
        範例（只學格式，唔好抄內容）：「下星期三下晝3點喺灣仔會議室開會，記得帶合約」→ {"title":"灣仔會議下星期三3點","summary":"• 下星期三下晝3點喺灣仔會議室開會，記得帶合約","category":"工作","subcategory":"會議","eventTime":"2026-12-09 15:00","eventEndTime":"","tags":["灣仔","會議","合約"],"actionItems":["帶合約去開會"],"entities":{"dates":[],"amounts":[],"places":["灣仔會議室"],"people":[],"phones":[],"codes":[]}}
        擷取文字：
        $text
        """.trimIndent()
    }

    /** 清理 AI 回傳嘅 summary：有時會變成 JSON 陣列字串或帶「標籤：」前綴，統一成 • 逐行。 */
    private fun cleanSummary(obj: JSONObject): String {
        var s = obj.optString("summary", "")
        val arr = obj.optJSONArray("summary")
        if (arr != null) {
            s = (0 until arr.length()).joinToString("\n") { arr.optString(it) }
        } else if (s.trim().startsWith("[")) {
            try {
                val parsed = JSONArray(s.trim())
                s = (0 until parsed.length()).joinToString("\n") { parsed.optString(it) }
            } catch (e: Exception) {
                s = s.trim().removePrefix("[").removeSuffix("]")
            }
        }
        return s.lines()
            .map { line ->
                line.trim()
                    .removePrefix("•").trim()
                    .removePrefix("標籤：").removePrefix("標籤:").trim()
                    .removeSurrounding("\"")
            }
            .filter { it.isNotBlank() }
            .take(4)
            .joinToString("\n") { "• $it" }
    }

    internal fun parse(raw: String): AnalysisResult? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return try {
            val obj = JSONObject(raw.substring(start, end + 1))
            fun JSONArray.toStrings(): List<String> =
                (0 until length()).map { getString(it) }
            val entObj = obj.optJSONObject("entities") ?: JSONObject()
            val entities = mutableMapOf<String, List<String>>()
            for (key in listOf("dates", "amounts", "places", "people", "phones", "codes")) {
                val arr = entObj.optJSONArray(key) ?: continue
                var values = arr.toStrings()
                // 後備過濾：AI 亂填嘅嘢喺度截走，寧缺勿濫
                values = when (key) {
                    "dates" -> values.filter { v -> v.any { it.isDigit() } }
                    "amounts" -> values.filter { v -> v.contains("$") || v.contains("¥") || v.contains("元") || v.contains("元") || v.contains("HKD") || v.contains("USD") }.distinct().take(6)
                    "people" -> values.filterNot { v -> Regex("""^[A-Z]{2,5}$""").matches(v.trim()) }
                    "codes" -> values.map { it.trim() }.filter { it.isNotBlank() }.distinct()
                    "places" -> values.map { it.trim() }.filter { it.isNotBlank() && !Regex("""(?i)app$""").containsMatchIn(it) }
                    else -> values
                }
                if (values.isNotEmpty()) entities[key] = values
            }
            val eventTime = obj.optString("eventTime", "").trim()
            val now = System.currentTimeMillis()
            val startOfToday = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis

            /** 回傳用於比較嘅 millis；純日期結束會視為當日 23:59。 */
            fun eventValueMillis(value: String, dateOnlyEndOfDay: Boolean): Long? {
                return when {
                    Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}""").matches(value) &&
                        !value.endsWith(" 00:00") -> {
                        // 00:00 多數係 AI 用今日日期充數；過去日期都唔收
                        val millis = try {
                            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).parse(value)?.time
                        } catch (e: Exception) { null }
                        if (millis != null && millis >= now - 24 * 3600 * 1000L) millis else null
                    }
                    Regex("""\d{4}-\d{2}-\d{2}""").matches(value) -> {
                        val millis = try {
                            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(value)?.time
                        } catch (e: Exception) { null }
                        if (millis != null && millis >= startOfToday) {
                            if (dateOnlyEndOfDay) millis + 24 * 3600 * 1000L - 1000L else millis
                        } else null
                    }
                    else -> null
                }
            }

            val eventStartMillis = eventValueMillis(eventTime, dateOnlyEndOfDay = false)
            if (eventStartMillis != null) {
                entities["eventTime"] = listOf(eventTime)
                val eventEndTime = obj.optString("eventEndTime", "").trim()
                val eventEndMillis = eventValueMillis(eventEndTime, dateOnlyEndOfDay = true)
                if (eventEndMillis != null && eventEndMillis >= eventStartMillis) {
                    entities["eventEndTime"] = listOf(eventEndTime)
                }
            }
            // 分類動態生成：接受 AI 作嘅新分類名（短名先收），空白／過長就歸「其他」
            val rawCategory = obj.optString("category", "").trim()
            val category = if (rawCategory.length in 1..10) rawCategory else "其他"
            val rawSub = obj.optString("subcategory", "").trim()
            val subcategory = if (rawSub.length in 1..10) rawSub else ""
            val tags = (obj.optJSONArray("tags")?.toStrings() ?: emptyList())
                .map { it.trim() }
                .filter { it.isNotBlank() && it != category && it != subcategory }
                .distinct()
                .take(4)
            val actionItems = (obj.optJSONArray("actionItems")?.toStrings() ?: emptyList())
                .map { it.trim() }
                .filterNot { v ->
                    val lower = v.lowercase()
                    lower.contains("follow") || lower.contains("dm") ||
                        v.contains("留言") || v.contains("關注") ||
                        Regex("""^\d{4}[-/年]\d{1,2}[-/月]\d{1,2}日?$""").matches(v) ||
                        Regex("""^\d{4}-\d{2}-\d{2}""").containsMatchIn(v)
                }
                .filter { it.isNotBlank() }
                .distinct()
            AnalysisResult(
                title = obj.optString("title", "未命名記憶"),
                summary = cleanSummary(obj),
                category = category,
                subcategory = subcategory,
                tags = tags,
                actionItems = actionItems,
                entities = entities
            )
        } catch (e: Exception) {
            null
        }
    }
}
