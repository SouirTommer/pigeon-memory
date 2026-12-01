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
        你係一個個人記憶整理助手。今日係 $today。用戶截咗一張圖（來源 App 係「$sourceLabel」），請直接閱讀圖片，整理成結構化記憶。只可以用圖片睇到嘅內容，唔准估、唔准用常識補完。
        用繁體中文回覆，只輸出一個 JSON 物件，唔好加解釋或 markdown：
        {"title":"20字內標題，寫明主題＋關鍵品牌／店名（例：「11月30日優惠：7-11咖啡買一送一」）；不要用「內容整理」「貼文整理」「資訊整理」這類空泛字眼","summary":"• 逐點列重點，每點一行、直接寫內容不要前綴；summary 是一個字串用換行分隔，不要 JSON 陣列；寫明邊間店／品牌做咩（什麼優惠、到幾時），有換領期／完結日／截止日要寫；最多4點，第一點一句講完整件事（邊個／邊間＋做咩＋最重要數字或期限）；只寫明確寫出嘅事實，數字、金額、日期、代碼逐字照抄，看不清寧可不寫；不要抄 follow／DM／留言／推廣網站等宣傳句；不要重複標題、不要逐句引用原文，要自己概括；專有名詞（產品、食物、品牌、人名）逐字照抄，不准改寫或猜近似字；冇值得記嘅重點就留空字串","category":"$categoryInstruction","subcategory":"細分類（2-6字；看不出就空字串）","eventTime":"yyyy-MM-dd HH:mm（預約／活動／會議嘅開始日期時間；只有日期冇時間嘅全日活動就寫 yyyy-MM-dd；相對日期如今日、聽日、下星期X 要按今日日期換算成實際日期；優惠期、推廣活動、航班日期不算；冇明確日期就空字串，絕對不准充數）","eventEndTime":"yyyy-MM-dd HH:mm 或 yyyy-MM-dd（活動結束日期時間；冇明確結束就空字串；結束必須等於或遲過開始）","tags":["2-4個日後搵返用嘅關鍵字（品牌、型號、產品、地點、活動、店名）；不要分類名稱或「優惠」「價格」「比較」這類泛詞；沒有就空陣列"],"actionItems":["只放用戶本人要跟進嘅動作（例：「12月6日前用優惠碼買甜筒」「期限前付款」「回覆訊息」）；淨係日期加名詞不算；follow／DM／留言這類宣傳句不算；通常係空，冇就空陣列"],"entities":{"dates":[],"amounts":[],"places":[],"people":[],"phones":[],"codes":[]}}
        摘要＝一眼睇返重點；entities＝之後㩒嚟用（複製代碼、打電話、去地點、跟進日期、記金額）；actionItems＝用戶自己要做嘅嘢。唔符合用途唔好硬塞。
        鐵律：只寫圖片明確有嘅嘢；actionItems 同每個 entities 陣列多數係空，冇就留 []，唔准估、唔准推斷、唔准用常識補完，寧缺勿濫。
        dates 只放有跟進意義、有數字嘅日期（活動／到期／截止／優惠完結日）；有範圍只放完結／截止嗰個，唔放開始日；貼文／發佈日期、「聽日」「下星期」等相對詞唔放。
        amounts 只放重點金額（優惠價、賬單、要俾嘅錢），要有貨幣符號（HK$100、$50、80蚊）；關係照原文（「滿HK$180減HK$30」唔可以寫成「減至HK$30」），摘要標題都唔准改。
        places 只放實體地址／分店／場地名；品牌、網站、App 名（iHerB、Threads、7-11）、城市、國家、航線起訖地（香港、首爾）唔算。people 只放明確人名（帳號名、品牌名、縮寫如 BF 唔算）；phones 只放明確電話號碼。摘要提到某店／平台唔等於 places 有嘢。
        codes 只放明確標示為代碼嘅字串（附近有「碼」「編號」「code」「coupon」「promo」），逐字照抄，唔改寫、唔合併、唔漏；「訂單號碼」「訂單編號」「取餐號」「取餐碼」「取件碼」「取件號」旁邊嘅號碼都要放入並保留 #（「訂單號碼：#803」→ ["#803"]），但純追蹤／付款用、冇取餐／取件指示嘅長訂單編號唔好放。
        自我檢查：entities 每個值都要係原文真係出現過嘅字，唔係就刪；摘要同標題每個數字同名詞都要同原文一致，唔肯定就唔寫。
        範例（只學格式，唔好抄內容）：「ABC茶餐廳平日午市套餐HK$48，憑碼 LUNCH10 再減HK$10，優惠至12月20日，地址：旺角彌敦道100號」→ {"title":"ABC茶餐廳午市套餐HK$48","summary":"• ABC茶餐廳平日午市套餐HK$48，用LUNCH10再減HK$10\n• 優惠至12月20日","category":"餐飲","subcategory":"茶餐廳","eventTime":"","eventEndTime":"","tags":["ABC茶餐廳","午市套餐"],"actionItems":["12月20日前用LUNCH10吃午市套餐"],"entities":{"dates":["12月20日"],"amounts":["HK$48","HK$10"],"places":["旺角彌敦道100號"],"people":[],"phones":[],"codes":["LUNCH10"]}}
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
        你係一個個人記憶整理助手。今日係 $today。用戶啱啱擷取咗一個畫面，來源 App 係「$sourceLabel」。請分析以下擷取文字，用繁體中文回覆，只輸出一個 JSON 物件，唔好加解釋或 markdown：
        {"title":"20字內標題，寫明主題＋關鍵品牌／店名（例：「11月30日優惠：7-11咖啡買一送一」）；不要用「內容整理」「貼文整理」「資訊整理」這類空泛字眼","summary":"• 逐點列重點，每點一行、直接寫內容不要前綴；summary 是一個字串用換行分隔，不要 JSON 陣列；寫明邊間店／品牌做咩（什麼優惠、到幾時），有換領期／完結日／截止日要寫；最多4點，第一點一句講完整件事（邊個／邊間＋做咩＋最重要數字或期限）；只寫文字明確寫出嘅事實，數字、金額、日期、代碼逐字照抄，看不清寧可不寫；不要抄 follow／DM／留言／推廣網站等宣傳句；不要重複標題、不要逐句引用原文，要自己概括；專有名詞（產品、食物、品牌、人名）逐字照抄，不准改寫或猜近似字；冇值得記嘅重點就留空字串","category":"$categoryInstruction","subcategory":"細分類（2-6字；看不出就空字串）","eventTime":"yyyy-MM-dd HH:mm（預約／活動／會議嘅開始日期時間；只有日期冇時間嘅全日活動就寫 yyyy-MM-dd；相對日期如今日、聽日、下星期X 要按今日日期換算成實際日期；優惠期、推廣活動、航班日期不算；冇明確日期就空字串，絕對不准充數）","eventEndTime":"yyyy-MM-dd HH:mm 或 yyyy-MM-dd（活動結束日期時間；冇明確結束就空字串；結束必須等於或遲過開始）","tags":["2-4個日後搵返用嘅關鍵字（品牌、型號、產品、地點、活動、店名）；不要分類名稱或「優惠」「價格」「比較」這類泛詞；沒有就空陣列"],"actionItems":["只放用戶本人要跟進嘅動作（例：「12月6日前用優惠碼買甜筒」「期限前付款」「回覆訊息」）；淨係日期加名詞不算；follow／DM／留言這類宣傳句不算；通常係空，冇就空陣列"],"entities":{"dates":[],"amounts":[],"places":[],"people":[],"phones":[],"codes":[]}}
        摘要＝一眼睇返重點；entities＝之後㩒嚟用（複製代碼、打電話、去地點、跟進日期、記金額）；actionItems＝用戶自己要做嘅嘢。唔符合用途唔好硬塞。
        鐵律：只寫擷取文字明確有嘅嘢；actionItems 同每個 entities 陣列多數係空，冇就留 []，唔准估、唔准推斷、唔准用常識補完，寧缺勿濫。
        dates 只放有跟進意義、有數字嘅日期（活動／到期／截止／優惠完結日）；有範圍只放完結／截止嗰個，唔放開始日；貼文／發佈日期、「聽日」「下星期」等相對詞唔放。
        amounts 只放重點金額（優惠價、賬單、要俾嘅錢），要有貨幣符號（HK$100、$50、80蚊）；關係照原文（「滿HK$180減HK$30」唔可以寫成「減至HK$30」），摘要標題都唔准改。
        places 只放實體地址／分店／場地名；品牌、網站、App 名（iHerB、Threads、7-11）、城市、國家、航線起訖地（香港、首爾）唔算。people 只放明確人名（帳號名、品牌名、縮寫如 BF 唔算）；phones 只放明確電話號碼。摘要提到某店／平台唔等於 places 有嘢。
        codes 只放明確標示為代碼嘅字串（附近有「碼」「編號」「code」「coupon」「promo」），逐字照抄，唔改寫、唔合併、唔漏；「訂單號碼」「訂單編號」「取餐號」「取餐碼」「取件碼」「取件號」旁邊嘅號碼都要放入並保留 #（「訂單號碼：#803」→ ["#803"]），但純追蹤／付款用、冇取餐／取件指示嘅長訂單編號唔好放。
        自我檢查：entities 每個值都要係原文真係出現過嘅字，唔係就刪；摘要同標題每個數字同名詞都要同原文一致，唔肯定就唔寫。
        範例（只學格式，唔好抄內容）：「ABC茶餐廳平日午市套餐HK$48，憑碼 LUNCH10 再減HK$10，優惠至12月20日，地址：旺角彌敦道100號」→ {"title":"ABC茶餐廳午市套餐HK$48","summary":"• ABC茶餐廳平日午市套餐HK$48，用LUNCH10再減HK$10\n• 優惠至12月20日","category":"餐飲","subcategory":"茶餐廳","eventTime":"","eventEndTime":"","tags":["ABC茶餐廳","午市套餐"],"actionItems":["12月20日前用LUNCH10吃午市套餐"],"entities":{"dates":["12月20日"],"amounts":["HK$48","HK$10"],"places":["旺角彌敦道100號"],"people":[],"phones":[],"codes":["LUNCH10"]}}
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
