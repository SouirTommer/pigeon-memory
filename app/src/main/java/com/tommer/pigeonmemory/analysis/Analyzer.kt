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
    val subcategory: String = "",
    val tags: List<String>,
    val actionItems: List<String>,
    val entities: Map<String, List<String>>
)

/**
 * 分析器。
 * 主分析由本機 AI（Nano）做。
 * LocalAnalyzer：完全離線、規則式，只做本機 AI 不可用時嘅後備。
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
    // 候選代碼 token：4-20 位英數；係咪真代碼要再過「上下文關鍵字」閘門先算
    private val codeTokenRegex = Regex("""(?i)(?<![A-Z0-9])[A-Z0-9]{4,20}(?![A-Z0-9])""")
    // # 開頭嘅短號碼（例如「訂單號碼：#803」／「取件碼：#1234」）：保留 #
    private val hashNumberRegex = Regex("""#\d{2,8}(?!\d)""")
    // # 號碼 pass 嘅上下文關鍵字（同一般 pass 分開，唔放寬一般情況）
    private val hashContextKeywords = listOf("取餐", "取件", "號碼", "編號", "碼")
    private val yearRegex = Regex("""(19|20)\d{2}""")

    // 代碼上下文關鍵字：token 前後 25 字內要有其中一個先當係代碼
    private val codeContextKeywords = listOf(
        "優惠碼", "兌換碼", "取件碼", "取餐碼", "取餐號", "取件號", "驗證碼", "訂單編號", "序號", "代碼", "編號",
        "coupon", "promo", "code"
    )
    private const val CODE_CONTEXT_WINDOW = 25

    /**
     * 只抽「真·代碼」：要有數字、要唔係年份、要唔係 URL／電話／日期／金額嘅一部分，
     * 而且前後 25 字內要出現代碼上下文關鍵字。抽唔到就係空陣列，唔會亂認。
     */
    private fun extractCodes(
        text: String,
        urls: List<String>,
        phones: List<String>,
        dates: List<String>,
        amounts: List<String>
    ): List<String> {
        val excluded = urls + phones + dates + amounts
        val out = linkedSetOf<String>()
        // # 開頭嘅短號碼（例如「訂單號碼：#803」）：保留 #，前後 25 字內要有取餐／取件／號碼／編號／碼
        for (m in hashNumberRegex.findAll(text)) {
            val token = m.value
            if (yearRegex.matches(token.removePrefix("#"))) continue
            if (excluded.any { it.contains(token, ignoreCase = true) }) continue
            val from = (m.range.first - CODE_CONTEXT_WINDOW).coerceAtLeast(0)
            val to = (m.range.last + 1 + CODE_CONTEXT_WINDOW).coerceAtMost(text.length)
            val window = text.substring(from, to).lowercase()
            if (hashContextKeywords.none { window.contains(it) }) continue
            out += token
            if (out.size >= 8) break
        }
        for (m in codeTokenRegex.findAll(text)) {
            val token = m.value
            val upper = token.uppercase()
            // 一定要含數字（純字母唔算）
            if (upper.none { it.isDigit() }) continue
            // 純數字前面有 # 就交俾上面 # 號碼 pass（保留 #）
            if (upper.all { it.isDigit() } && m.range.first > 0 &&
                (text[m.range.first - 1] == '#' || text[m.range.first - 1] == '＃')) continue
            // 年份（19xx／20xx）唔算代碼
            if (yearRegex.matches(upper)) continue
            // 唔可以係已偵測到嘅 URL／電話／日期／金額嘅一部分
            if (excluded.any { it.contains(token, ignoreCase = true) }) continue
            // 前後 25 字內要有代碼上下文關鍵字
            val from = (m.range.first - CODE_CONTEXT_WINDOW).coerceAtLeast(0)
            val to = (m.range.last + 1 + CODE_CONTEXT_WINDOW).coerceAtMost(text.length)
            val window = text.substring(from, to).lowercase()
            if (codeContextKeywords.none { window.contains(it.lowercase()) }) continue
            // 純數字：一般只收 4-8 位；取餐／取件場景放寬到 2-8 位
            val isPickupScene = window.contains("取餐") || window.contains("取件")
            if (upper.all { it.isDigit() } && upper.length !in 4..8 &&
                !(isPickupScene && upper.length in 2..8)) continue
            out += upper
            if (out.size >= 8) break
        }
        return out.toList()
    }

    fun analyze(rawText: String, ocrText: String, sourceLabel: String): AnalysisResult {
        val text = listOf(rawText, ocrText).filter { it.isNotBlank() }.joinToString("\n").trim()
        val lines = text.lines().map { it.trim() }.filter { it.length >= 2 }

        val title = lines.firstOrNull()?.take(40)
            ?: sourceLabel.ifBlank { "畫面擷取" }

        // 唔出暫定摘要：摘要交俾 AI（Nano 補分析）寫，本地只留標題同代碼
        val summary = ""

        // 分類交俾 AI（Nano 補分析時決定）；本地規則唔估分類，暫定用「待分類」
        val category = "待分類"

        val tags = mutableListOf<String>()
        if (sourceLabel.isNotBlank() && !sourceLabel.contains(".")) tags += sourceLabel

        val urls = urlRegex.findAll(text).map { it.value }.distinct().take(5).toList()
        val phones = phoneRegex.findAll(text).map { it.value.trim() }.distinct().take(5).toList()
        val dates = dateRegex.findAll(text).map { it.value }.distinct().take(5).toList()
        val amounts = moneyRegex.findAll(text).map { it.value }.distinct().take(5).toList()

        // 本地只抽代碼（俾取餐／取件常駐通知用）；其餘實體交俾 AI
        val entities = mapOf(
            "codes" to extractCodes(text, urls, phones, dates, amounts)
        ).filterValues { it.isNotEmpty() }

        val actions = mutableListOf<String>()

        return AnalysisResult(
            title = title,
            summary = summary,
            category = category,
            subcategory = "",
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
        categoryTree: String = ""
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
            val response = model.generateContent(buildPrompt(text, sourceLabel, categoryTree))
            val raw = response.candidates.firstOrNull()?.text ?: return null
            parse(raw)
        } catch (e: Exception) {
            // 背景被 AICore 擋、配額、模型未就緒等一律回 null 交後備；原因寫 log 方便排查
            android.util.Log.e(TAG, "Nano analyze failed", e)
            null
        }
    }

    /**
     * 直接俾圖 Nano 分析（唔經 OCR）：截圖縮到最長邊 1024 先送，避免超出模型限制。
     * 失敗／背景被擋回 null，交返文字版 analyze／本地規則。
     */
    suspend fun analyzeImage(
        bitmap: android.graphics.Bitmap, sourceLabel: String,
        categoryTree: String = "", ocrText: String = ""
    ): AnalysisResult? {
        return try {
            val model = Generation.getClient()
            val status = model.checkStatus()
            if (status != FeatureStatus.AVAILABLE) {
                android.util.Log.w(TAG, "Nano not available at analyzeImage time, status=$status")
                return null
            }
            val scaled = scaleDown(bitmap, 1024)
            val content = com.google.mlkit.genai.prompt.Content.Builder()
                .image(scaled)
                .text(buildImagePrompt(sourceLabel, categoryTree, ocrText))
                .build()
            val request = com.google.mlkit.genai.prompt.GenerateContentRequest.Builder(listOf(content)).build()
            val response = model.generateContent(request)
            val raw = response.candidates.firstOrNull()?.text ?: return null
            parse(raw)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Nano analyzeImage failed", e)
            null
        }
    }

    private fun scaleDown(bitmap: android.graphics.Bitmap, maxDim: Int): android.graphics.Bitmap {
        val w = bitmap.width; val h = bitmap.height
        val longest = maxOf(w, h)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest
        return android.graphics.Bitmap.createScaledBitmap(
            bitmap, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true
        )
    }

    internal fun buildImagePrompt(sourceLabel: String, categoryTree: String, ocrText: String = ""): String {
        val categoryInstruction = if (categoryTree.isBlank()) {
            "擬定一個貼切的大分類名稱（2-4字，要足夠寬泛，例如購物、餐飲、行程、賬單、工作、旅行、文章、備忘這類大方向，不要過於狹窄）和一個細分類名稱（2-6字，大分類之下的具體類型）"
        } else {
            "現有分類樹：$categoryTree。大分類必須先從現有大分類中選擇最合適的一個，全部不合適才擬定新大分類（2-4字，足夠寬泛）；細分類先從該大分類現有細分類中選擇，沒有合適的才擬定新細分類（2-6字）；看不出細分類就留空字串。不要隨意開新分類"
        }
        val today = java.text.SimpleDateFormat("yyyy-MM-dd（EEEE）", java.util.Locale.CHINESE).format(java.util.Date())
        return """
        你係一個個人記憶整理助手。今日係 $today。用戶截咗一張圖（來源 App 係「$sourceLabel」），請直接閱讀圖片內容，整理成結構化記憶。只可以根據圖片入面睇到嘅內容，唔准估、唔准用常識補完。
        用繁體中文回覆，只輸出一個 JSON 物件，唔好加任何解釋或 markdown：
        {"title":"一句短標題（20字內，要寫明主題和關鍵品牌／店名，例如「11月30日優惠：7-11咖啡買一送一」；不要用「內容整理」「貼文整理」「資訊整理」這類空泛字眼）","summary":"用 • 逐點列出對用戶日後有用的重點，每點一行，以「• 」開頭直接寫內容（不要加「標籤：」之類前綴；summary 是一個字串、用換行分隔，不要用 JSON 陣列）；每點要寫明哪間店／哪個品牌做什麼事（例如哪間店什麼優惠、到什麼時候），有換領期／完結日／截止日的要寫上，不要只寫日期或者分類名稱；最多4點；第一點要一句講完整件事（哪個／哪間＋做什麼＋最重要的數字或期限），之後的點才補充細節；只列圖片/文字明確寫出的事實；數字、金額、日期、代碼必須逐字照抄，看不清的寧可不寫也不准猜測；不要抄推廣口號（例如 follow、DM、留言、推廣網站這類要求人做的宣傳句不算重點）；不要重複標題已經講過的內容；不要用「內容包含」這類說法逐句引用原文，要用自己的字概括整件事；專有名詞（產品名、食物名、品牌名、人名）必須逐字照抄原文，不准改寫、不准猜測近似字；沒有值得記的重點就留空字串","category":"$categoryInstruction","subcategory":"細分類（2-6字；看不出就空字串）","eventTime":"yyyy-MM-dd HH:mm（只限圖片明確寫出的預約／活動／會議日期時間；優惠期、推廣活動、航班日期不算；沒有明確日期時間就空字串，絕對不准用今日日期充數）","tags":["2-4個用戶日後會用來搜尋的關鍵字（品牌、型號、產品名、地點名、活動名、店名）；不要用分類名稱，不要用「優惠」「價格」「比較」這類泛詞；沒有就空陣列"],"actionItems":["只放用戶本人要跟進的事項，每項要是一個用戶要做的動作（例如「12月6日前用優惠碼買甜筒」「期限前付款」「回覆訊息」）；只是日期加名詞不算跟進事項；貼文叫讀者 follow／DM／留言這類宣傳句不算跟進事項；沒有就空陣列"],"entities":{"dates":[],"amounts":[],"places":[],"people":[],"phones":[],"codes":[]}}
        諗下用戶之後會點用呢則記憶：摘要係俾佢一眼睇返重點；提取資訊（entities）係俾佢之後㩒嚟用嘅嘢（複製代碼、打電話、去地點、跟進日期、記住重點金額）；跟進事項係佢自己要做嘅嘢。唔符合呢啲用途嘅內容唔好硬塞入去，冇就留空。
        entities 鐵律：dates／amounts／places／people／phones／codes 只可以放圖片裡面明確寫出嚟嘅項目；圖片冇明確寫到就一定要留空陣列 []，絕對唔准估、唔准推斷、唔准用常識補完，寧缺勿濫。
        dates 只放對用戶有跟進意義嘅日期（活動日、到期日、截止日、優惠完結日），要有數字（例如 11月19日、2026-11-19）；有日期範圍就只放完結／截止嗰個，唔好放開始日；貼文日期、發佈日期唔算，唔好放；「聽日」「今日」「下星期」呢類相對詞唔好放。冇跟進意義嘅日期 → dates 留空。
        amounts 只放係內容重點嘅價格（例如優惠價、賬單金額、要俾嘅錢），要有貨幣符號（例如 HK$100、$50、80蚊）；唔好見到金額就放，冇重點金額 → amounts 留空。金額之間嘅關係要照原文意思（例如「滿HK$180減HK$30」唔好改寫成「減至HK$30」），摘要同標題都唔准改寫金額關係。
        places 只放實體地址、店舖分店或場地名；品牌名、網站名、App 名（例如 iHerB、Threads、7-11呢類連鎖品牌名本身）唔算 places；城市名、國家名、航線起訖地（例如香港、首爾）唔算 places。冇寫具體實體地點 → places 留空。
        people 只放明確寫出嘅人名；帳號名、品牌名、英文縮寫（例如 BF）唔算 people。phones 只放明確寫出嘅電話號碼。摘要提到某店／平台都唔等於 places 有嘢，一切以圖片本身為準。
        codes 只放圖片明確標示為代碼嘅字串（附近有「碼」「編號」「code」「coupon」「promo」等字眼），逐個照原文照抄，唔好改寫、唔好合併、唔好漏；冇明確標示就留空陣列。
        另外，如果號碼旁邊明確寫住「訂單號碼」「訂單編號」「取餐號」「取餐碼」「取件碼」「取件號」，都要放入 codes，逐字照抄並保留原有嘅 # 號（例如「訂單號碼：#803」→ codes:["#803"]）；但純粹用嚟追蹤／付款、冇取餐／取件指示嘅長訂單編號（例如十幾位英數訂單號）就唔好放。
        輸出前自我檢查：entities 入面每個值都必須係原文真係出現過嘅字；唔係原文出現過嘅就刪走。摘要同標題入面每個數字同每個名詞都要同原文一致；唔肯定就唔好寫。寧可留空都唔好作。
        範例（只學格式同判斷，唔好抄入面嘅內容）：內容「ABC茶餐廳週一至五午市套餐HK$48，憑碼 LUNCH10 再減HK$10，優惠至12月20日，地址：旺角彌敦道100號」→ 輸出 {"title":"ABC茶餐廳午市套餐HK$48","summary":"• ABC茶餐廳平日午市套餐HK$48，使用代碼LUNCH10再減HK$10\n• 優惠至12月20日","category":"餐飲","subcategory":"茶餐廳","eventTime":"","tags":["ABC茶餐廳","午市套餐"],"actionItems":["12月20日前用LUNCH10吃午市套餐"],"entities":{"dates":["12月20日"],"amounts":["HK$48","HK$10"],"places":["旺角彌敦道100號"],"people":[],"phones":[],"codes":["LUNCH10"]}}
        ${if (ocrText.isNotBlank()) "OCR 辨認文字（專有名詞、數字、代碼以這裡的字為準，不要用圖片猜測的字）：\n" + ocrText.take(3000) else ""}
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
        你係一個個人記憶整理助手。今日係 $today。用戶啱啱用手機擷取咗一個畫面，來源 App 係「$sourceLabel」。
        請分析以下擷取文字，用繁體中文回覆，只輸出一個 JSON 物件，唔好加任何解釋或 markdown：
        {"title":"一句短標題（20字內，要寫明主題和關鍵品牌／店名，例如「11月30日優惠：7-11咖啡買一送一」；不要用「內容整理」「貼文整理」「資訊整理」這類空泛字眼）","summary":"用 • 逐點列出對用戶日後有用的重點，每點一行，以「• 」開頭直接寫內容（不要加「標籤：」之類前綴；summary 是一個字串、用換行分隔，不要用 JSON 陣列）；每點要寫明哪間店／哪個品牌做什麼事（例如哪間店什麼優惠、到什麼時候），有換領期／完結日／截止日的要寫上，不要只寫日期或者分類名稱；最多4點；第一點要一句講完整件事（哪個／哪間＋做什麼＋最重要的數字或期限），之後的點才補充細節；只列圖片/文字明確寫出的事實；數字、金額、日期、代碼必須逐字照抄，看不清的寧可不寫也不准猜測；不要抄推廣口號（例如 follow、DM、留言、推廣網站這類要求人做的宣傳句不算重點）；不要重複標題已經講過的內容；不要用「內容包含」這類說法逐句引用原文，要用自己的字概括整件事；專有名詞（產品名、食物名、品牌名、人名）必須逐字照抄原文，不准改寫、不准猜測近似字；沒有值得記的重點就留空字串","category":"$categoryInstruction","subcategory":"細分類（2-6字；看不出就空字串）","eventTime":"yyyy-MM-dd HH:mm（只限文字明確寫出的預約／活動／會議日期時間；優惠期、推廣活動、航班日期不算；沒有明確日期時間就空字串，絕對不准用今日日期充數）","tags":["2-4個用戶日後會用來搜尋的關鍵字（品牌、型號、產品名、地點名、活動名、店名）；不要用分類名稱，不要用「優惠」「價格」「比較」這類泛詞；沒有就空陣列"],"actionItems":["只放用戶本人要跟進的事項，每項要是一個用戶要做的動作（例如「12月6日前用優惠碼買甜筒」「期限前付款」「回覆訊息」）；只是日期加名詞不算跟進事項；貼文叫讀者 follow／DM／留言這類宣傳句不算跟進事項；沒有就空陣列"],"entities":{"dates":[],"amounts":[],"places":[],"people":[],"phones":[],"codes":[]}}
        諗下用戶之後會點用呢則記憶：摘要係俾佢一眼睇返重點；提取資訊（entities）係俾佢之後㩒嚟用嘅嘢（複製代碼、打電話、去地點、跟進日期、記住重點金額）；跟進事項係佢自己要做嘅嘢。唔符合呢啲用途嘅內容唔好硬塞入去，冇就留空。
        entities 鐵律：dates／amounts／places／people／phones／codes 只可以放上面「擷取文字」裡面明確寫出嚟嘅項目；文字冇明確寫到就一定要留空陣列 []，絕對唔准估、唔准推斷、唔准用常識補完，寧缺勿濫。
        dates 只放對用戶有跟進意義嘅日期（活動日、到期日、截止日、優惠完結日），要有數字（例如 11月19日、2026-11-19）；有日期範圍就只放完結／截止嗰個，唔好放開始日；貼文日期、發佈日期唔算，唔好放；「聽日」「今日」「下星期」呢類相對詞唔好放。冇跟進意義嘅日期 → dates 留空。
        amounts 只放係內容重點嘅價格（例如優惠價、賬單金額、要俾嘅錢），要有貨幣符號（例如 HK$100、$50、80蚊）；唔好見到金額就放，冇重點金額 → amounts 留空。
        places 只放實體地址、店舖分店或場地名；品牌名、網站名、App 名（例如 iHerB、Threads、7-11呢類連鎖品牌名本身）唔算 places；城市名、國家名、航線起訖地（例如香港、首爾）唔算 places。冇寫具體實體地點 → places 留空。
        people 只放明確寫出嘅人名；帳號名、品牌名、英文縮寫（例如 BF）唔算 people。phones 只放明確寫出嘅電話號碼。摘要提到某店／平台都唔等於 places 有嘢，一切以擷取文字本身為準。
        codes 只放擷取文字明確標示為代碼嘅字串（附近有「碼」「編號」「code」「coupon」「promo」等字眼），逐個照原文照抄，唔好改寫、唔好合併、唔好漏；冇明確標示就留空陣列。
        另外，如果號碼旁邊明確寫住「訂單號碼」「訂單編號」「取餐號」「取餐碼」「取件碼」「取件號」，都要放入 codes，逐字照抄並保留原有嘅 # 號（例如「訂單號碼：#803」→ codes:["#803"]）；但純粹用嚟追蹤／付款、冇取餐／取件指示嘅長訂單編號（例如十幾位英數訂單號）就唔好放。
        輸出前自我檢查：entities 入面每個值都必須係原文真係出現過嘅字；唔係原文出現過嘅就刪走。摘要同標題入面每個數字同每個名詞都要同原文一致；唔肯定就唔好寫。寧可留空都唔好作。
        範例（只學格式同判斷，唔好抄入面嘅內容）：內容「ABC茶餐廳週一至五午市套餐HK$48，憑碼 LUNCH10 再減HK$10，優惠至12月20日，地址：旺角彌敦道100號」→ 輸出 {"title":"ABC茶餐廳午市套餐HK$48","summary":"• ABC茶餐廳平日午市套餐HK$48，使用代碼LUNCH10再減HK$10\n• 優惠至12月20日","category":"餐飲","subcategory":"茶餐廳","eventTime":"","tags":["ABC茶餐廳","午市套餐"],"actionItems":["12月20日前用LUNCH10吃午市套餐"],"entities":{"dates":["12月20日"],"amounts":["HK$48","HK$10"],"places":["旺角彌敦道100號"],"people":[],"phones":[],"codes":["LUNCH10"]}}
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
            if (Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}""").matches(eventTime) && !eventTime.endsWith(" 00:00")) {
                // 00:00 多數係 AI 用今日日期充數；過去日期都唔收
                val eventMillis = try {
                    java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).parse(eventTime)?.time
                } catch (e: Exception) { null }
                if (eventMillis != null && eventMillis >= System.currentTimeMillis() - 24 * 3600 * 1000L) {
                    entities["eventTime"] = listOf(eventTime)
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
