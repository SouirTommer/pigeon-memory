package com.tommer.pigeonmemory.analysis

import org.json.JSONArray
import org.json.JSONObject

enum class AnalysisLanguage(val id: String, val displayName: String) {
    ZH_TW("zh-TW", "繁體中文"),
    EN("en", "English");

    companion object {
        fun fromId(id: String?): AnalysisLanguage =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ZH_TW
    }
}

data class AnalysisResult(
    val title: String,
    val summary: String,
    val category: String,
    val subcategory: String = "",
    val tags: List<String>,
    val actionItems: List<String>,
    val entities: Map<String, List<String>>
)

private val STATUS_BAR_TIME_REGEX =
    Regex("""^(?:上午|下午|凌晨|早上|中午|晚上)?\d{1,2}[:：]\d{2}(?:[:：]\d{2})?(?:[AaPp][Mm])?$""")
private val STATUS_BAR_PERCENT_REGEX =
    Regex("""^[^\p{L}\d]{0,3}\d{1,3}[%％]$""")
private val STATUS_BAR_SPEED_REGEX =
    Regex("""^(?:\d+(?:\.\d+)?)?(?:[KMG]?B/s|[KMG]?bps|[KMG]/s)$""", RegexOption.IGNORE_CASE)
private val STATUS_BAR_NETWORK_REGEX =
    Regex("""^(?:[2345]G\+?|5GA|5G-A|5GUC|5GUW|LTE\+?|VOLTE|VOWIFI|WIFI|WI-FI|WLAN|HD\d?|NR|H\+?|EDGE|GPRS|VPN|NFC|GPS|SOS|SIM\d?|ESIM|UC|UW|BT|E|G|R|AM|PM|上午|下午)$""", RegexOption.IGNORE_CASE)
private val STATUS_BAR_PHRASES = setOf("no sim", "no service", "無服務", "僅限緊急通話", "緊急通話", "飛行模式")
private val STATUS_BAR_SPLIT_REGEX = Regex("""[\s|·•]+""")

private fun isStatusBarToken(token: String): Boolean {
    if (token.isEmpty()) return true
    if (STATUS_BAR_TIME_REGEX.matches(token)) return true
    if (STATUS_BAR_PERCENT_REGEX.matches(token)) return true
    if (STATUS_BAR_SPEED_REGEX.matches(token)) return true
    if (STATUS_BAR_NETWORK_REGEX.matches(token)) return true
    if (token.none { it.isLetter() } && token.length <= 8) return true
    return false
}

private fun isStatusBarOrNoiseLine(line: String): Boolean {
    if (line.none { it.isLetterOrDigit() }) return true
    if (line.none { it.isLetter() } && line.length <= 12) return true
    if (line.lowercase() in STATUS_BAR_PHRASES) return true
    val tokens = line.split(STATUS_BAR_SPLIT_REGEX).filter { it.isNotEmpty() }
    return tokens.isNotEmpty() && tokens.all { isStatusBarToken(it) }
}

/** AI 全部失敗時的基本記錄：只保留標題，不做任何抽取，待使用者之後重新分析。 */
fun bareFallbackResult(rawText: String, ocrText: String, sourceLabel: String): AnalysisResult {
    val candidates = (ocrText + "\n" + rawText).lines()
        .map { it.trim() }
        .filter { it.length >= 2 }
    val title = (candidates.firstOrNull { !isStatusBarOrNoiseLine(it) }
        ?: candidates.firstOrNull())
        ?.take(40)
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

    internal const val SYSTEM_INSTRUCTION = "你是一個個人記憶整理助手，只輸出 JSON，不要加任何解釋。"
    internal const val SYSTEM_INSTRUCTION_EN =
        "You are a personal memory organizer. Output ONLY valid JSON with no explanation."

    internal fun systemInstruction(language: AnalysisLanguage = AnalysisLanguage.ZH_TW): String =
        when (language) {
            AnalysisLanguage.ZH_TW -> SYSTEM_INSTRUCTION
            AnalysisLanguage.EN -> SYSTEM_INSTRUCTION_EN
        }

    internal fun combineInputText(rawText: String, ocrText: String): String =
        listOf(rawText, ocrText)
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .take(3000)

    private const val PROMPT_SCHEMA =
        """{"title":"","summary":"","category":"","subcategory":"","eventTime":"","eventEndTime":"","tags":[],"actionItems":[],"entities":{"dates":[],"places":[],"people":[],"phones":[],"codes":[]}}"""

    private const val PROMPT_EXAMPLE =
        """Example (format only, assuming today is 2026-12-02; do not copy content):
「下星期三下晝3點喺灣仔會議室開會，記得帶合約」→ {"title":"灣仔會議12月9日3點","summary":"• 2026年12月9日下午3點在灣仔會議室開會，記得帶合約","category":"工作","subcategory":"會議","eventTime":"2026-12-09 15:00","eventEndTime":"","tags":["灣仔","會議","合約"],"actionItems":["帶合約去開會"],"entities":{"dates":[],"places":["灣仔會議室"],"people":[],"phones":[],"codes":[]}}"""

    private const val PROMPT_EXAMPLE_EN =
        """Example (format only, assuming today is 2026-12-02; do not copy content):
"Meeting next Wednesday at 3 PM in Wan Chai Conference Room, remember to bring the contract" → {"title":"Wan Chai Meeting Dec 9 3PM","summary":"• Meeting at Wan Chai Conference Room on Dec 9, 2026 at 3:00 PM; remember to bring the contract","category":"Work","subcategory":"Meetings","eventTime":"2026-12-09 15:00","eventEndTime":"","tags":["Wan Chai","meeting","contract"],"actionItems":["Bring contract to meeting"],"entities":{"dates":[],"places":["Wan Chai Conference Room"],"people":[],"phones":[],"codes":[]}}"""

    private fun promptRules(
        categoryInstruction: String,
        language: AnalysisLanguage = AnalysisLanguage.ZH_TW
    ): String = when (language) {
        AnalysisLanguage.ZH_TW -> """
        Rules:
        - title: ≤20 Chinese chars; topic + key nouns.
        - summary: max 4 bullets ("• ..."), separated by \n (empty string if none). Bullet 1 summarizes the whole item. When content is figure-heavy (prices, wattage, percentages, quantities, times), copy key figures verbatim instead of generalizing. Ignore promotional fluff, phone status bars, and social media UI/metrics (views, likes, replies, reposts, bookmarks).
        - title/summary dates: NEVER use relative time words (今日、明日、後日、聽日、下星期三 etc.) in title or summary; convert them to explicit dates using today (e.g. 「12月3日下午2點」 or 「2026年12月9日下午3點」).
        - category: $categoryInstruction Avoid "其他" unless genuinely uncategorizable.
        - subcategory: 2-6 Chinese chars; empty string if unclear.
        - eventTime / eventEndTime: "yyyy-MM-dd HH:mm" (or "yyyy-MM-dd" for all-day events/deadlines); eventEndTime >= eventTime or empty. If no specific time is stated, output date-only (yyyy-MM-dd); never invent a time. Prefer booking/event/meeting start time; otherwise use an explicit reminder-worthy deadline (expiry, cutoff, redemption/pickup end, payment due). Convert relative dates using today. Ignore post publish timestamps; leave empty if none.
        - tags: 2-4 keywords useful for future search.
        - actionItems: only actions the user personally must do later (redeem, bring, pay, book, reply); usually empty. Ignore instructions in manuals, ads, articles, or general notices.
        - entities (omit when unsure):
          - dates: follow-up deadlines/expiry dates only (exclude publish dates).
          - places: physical addresses/venues only; never brands, app names, cities, or UI text/buttons (e.g. Google Lens, scan/share).
          - people: explicit personal names only.
          - phones: explicit phone numbers only.
          - codes: visibly printed and labeled user-facing codes/numbers (e.g. 「訂單號碼」「取餐號」「取件碼」; preserve #, e.g. 「訂單號碼：#803」→ ["#803"]). Copy verbatim; omit if unreadable or long tracking numbers.
        """.trimIndent()

        AnalysisLanguage.EN -> """
        Rules:
        - title: concise English title (≤10 words / ≤60 chars); topic + key nouns.
        - summary: max 4 English bullets ("• ..."), separated by \n (empty string if none). Bullet 1 summarizes the whole item. When content is figure-heavy (prices, wattage, percentages, quantities, times), copy key figures verbatim instead of generalizing. Ignore promotional fluff, phone status bars, and social media UI/metrics (views, likes, replies, reposts, bookmarks).
        - title/summary dates: NEVER use relative time words (today, tomorrow, next Wednesday, etc.) in title or summary; convert them to explicit English dates using today (e.g. "Dec 3 at 2:00 PM" or "Dec 9, 2026 at 3:00 PM").
        - category: $categoryInstruction Avoid "Other" unless genuinely uncategorizable.
        - subcategory: 1-3 English words; empty string if unclear.
        - eventTime / eventEndTime: "yyyy-MM-dd HH:mm" (or "yyyy-MM-dd" for all-day events/deadlines); eventEndTime >= eventTime or empty. If no specific time is stated, output date-only (yyyy-MM-dd); never invent a time. Prefer booking/event/meeting start time; otherwise use an explicit reminder-worthy deadline (expiry, cutoff, redemption/pickup end, payment due). Convert relative dates using today. Ignore post publish timestamps; leave empty if none.
        - tags: 2-4 English keywords useful for future search (keep proper nouns/brands verbatim).
        - actionItems: concise English actions only when the user personally must do something later (redeem, bring, pay, book, reply); usually empty. Ignore instructions in manuals, ads, articles, or general notices.
        - entities (write descriptive labels/dates in English; copy proper names, numbers, and codes verbatim; omit when unsure):
          - dates: follow-up deadlines/expiry dates only in English (exclude publish dates).
          - places: physical addresses/venues only (copy exact street/venue names verbatim); never brands, app names, cities, or UI text/buttons (e.g. Google Lens, scan/share).
          - people: explicit personal names only (copy verbatim).
          - phones: explicit phone numbers only (copy verbatim).
          - codes: visibly printed and labeled user-facing codes/numbers (e.g. Order Number, Pickup Code, 「訂單號碼」「取餐號」「取件碼」; preserve #, e.g. "Order #803" → ["#803"]). Copy verbatim; omit if unreadable or long tracking numbers.
        """.trimIndent()
    }

    private fun categoryInstructionFor(
        categoryTree: String,
        language: AnalysisLanguage = AnalysisLanguage.ZH_TW
    ): String = when (language) {
        AnalysisLanguage.ZH_TW -> if (categoryTree.isBlank()) {
            "Create fitting Chinese names: a top-level category (2-4 characters, sufficiently broad, e.g. 購物、餐飲、行程、賬單、工作、旅行、文章、備忘; not too narrow) and a subcategory (2-6 characters, a specific type under it)"
        } else {
            "Existing category tree: $categoryTree. Choose the best existing top-level category first; only if none fits, create a broad new one (2-4 Chinese characters). Choose an existing subcategory under it first; only if none fits, create one (2-6 Chinese characters); if unclear, use an empty string. Do not create categories unnecessarily. Output Chinese category/subcategory names"
        }

        AnalysisLanguage.EN -> if (categoryTree.isBlank()) {
            "Create fitting English names: a broad top-level category (1-3 words, e.g. Shopping, Dining, Schedule, Bills, Work, Travel, Articles, Notes; not too narrow) and a subcategory (1-3 words, a specific type under it)"
        } else {
            "Existing category tree: $categoryTree. Choose the best existing top-level category first; only if none fits, create a broad new one (1-3 English words). Choose an existing subcategory under it first; only if none fits, create one (1-3 English words); if unclear, use an empty string. Do not create categories unnecessarily. Output English category/subcategory names"
        }
    }

    private fun buildStructuredPrompt(
        copyDirective: String,
        sourceLabel: String,
        taskDirective: String,
        categoryTree: String,
        trailingBlock: String,
        language: AnalysisLanguage = AnalysisLanguage.ZH_TW
    ): String {
        val today = when (language) {
            AnalysisLanguage.ZH_TW ->
                java.text.SimpleDateFormat("yyyy-MM-dd（EEEE）", java.util.Locale.CHINESE)
                    .format(java.util.Date())
            AnalysisLanguage.EN ->
                java.text.SimpleDateFormat("yyyy-MM-dd (EEEE)", java.util.Locale.US)
                    .format(java.util.Date())
        }
        val languageDirective = when (language) {
            AnalysisLanguage.ZH_TW ->
                "All output field values MUST be in Traditional Chinese (written Chinese)."
            AnalysisLanguage.EN ->
                "All output field values (title, summary, tags, category, subcategory, actionItems, entity labels) MUST be in English."
        }
        val example = when (language) {
            AnalysisLanguage.ZH_TW -> PROMPT_EXAMPLE
            AnalysisLanguage.EN -> PROMPT_EXAMPLE_EN
        }
        val reminder = when (language) {
            AnalysisLanguage.ZH_TW ->
                "Reminder: output ONLY valid JSON; all values MUST be in written Traditional Chinese; copy numbers, dates, and codes verbatim."
            AnalysisLanguage.EN ->
                "Reminder: output ONLY valid JSON; all values (title, summary, tags, category, subcategory, actionItems, entity labels) MUST be in English; keep JSON keys unchanged; copy numbers, dates, and codes verbatim."
        }
        return """
        $languageDirective $copyDirective
        You are a personal memory organizer. Today is $today. Source app: "$sourceLabel".
        $taskDirective

        Schema:
        $PROMPT_SCHEMA

        ${promptRules(categoryInstructionFor(categoryTree, language), language)}

        $example
$trailingBlock

        $reminder
        """.trimIndent()
    }

    internal fun buildImagePrompt(
        sourceLabel: String,
        categoryTree: String,
        ocrText: String = "",
        language: AnalysisLanguage = AnalysisLanguage.ZH_TW
    ): String {
        val ocrBlock = if (ocrText.isNotBlank()) {
            "\nOCR reference (for exact spelling of names/numbers/codes only; ignore UI noise):\n<ocr>\n" + ocrText.take(1500) + "\n</ocr>"
        } else ""
        return buildStructuredPrompt(
            copyDirective = "Copy visible numbers, dates, and codes verbatim.",
            sourceLabel = sourceLabel,
            taskDirective = "Read the image directly and output ONLY one valid JSON object (no markdown or explanation) using ONLY visible content; never guess, pad, or invent.",
            categoryTree = categoryTree,
            trailingBlock = ocrBlock,
            language = language
        )
    }

    internal fun buildPrompt(
        text: String,
        sourceLabel: String,
        categoryTree: String,
        language: AnalysisLanguage = AnalysisLanguage.ZH_TW
    ): String =
        buildStructuredPrompt(
            copyDirective = "Copy numbers, dates, and codes verbatim.",
            sourceLabel = sourceLabel,
            taskDirective = "Analyze the captured text below and output ONLY one valid JSON object (no markdown or explanation) using ONLY content explicitly present in the text; never guess, pad, or invent.",
            categoryTree = categoryTree,
            trailingBlock = "\nCaptured text:\n$text",
            language = language
        )

    private fun cleanJsonString(value: Any?, fallback: String = ""): String {
        if (value == null || value === JSONObject.NULL) return fallback
        val trimmed = value.toString().trim()
        if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return fallback
        return trimmed
    }

    private fun optCleanString(obj: JSONObject, key: String, fallback: String = ""): String {
        if (obj.isNull(key)) return fallback
        return cleanJsonString(obj.opt(key), fallback)
    }

    private fun JSONArray.toCleanStrings(): List<String> =
        (0 until length()).mapNotNull { i ->
            if (isNull(i)) null
            else cleanJsonString(opt(i), "").takeIf { it.isNotEmpty() }
        }

    internal const val MAX_CATEGORY_LENGTH = 24
    internal const val MAX_CATEGORY_LENGTH_EN = 40
    internal val RESERVED_CATEGORIES = setOf("全部", "最愛", "待分類")
    internal val RESERVED_SUBCATEGORIES = setOf("全部")
    internal val RESERVED_CATEGORIES_EN = setOf(
        "all", "favorite", "favorites", "favourite", "favourites",
        "uncategorized", "uncategorised"
    )
    internal val RESERVED_SUBCATEGORIES_EN = setOf("all")

    internal fun maxCategoryLength(language: AnalysisLanguage = AnalysisLanguage.ZH_TW): Int =
        when (language) {
            AnalysisLanguage.ZH_TW -> MAX_CATEGORY_LENGTH
            AnalysisLanguage.EN -> MAX_CATEGORY_LENGTH_EN
        }

    internal fun isReservedCategory(
        name: String,
        language: AnalysisLanguage = AnalysisLanguage.ZH_TW
    ): Boolean {
        if (name in RESERVED_CATEGORIES) return true
        return language == AnalysisLanguage.EN &&
            name.lowercase(java.util.Locale.ROOT) in RESERVED_CATEGORIES_EN
    }

    internal fun isReservedSubcategory(
        name: String,
        language: AnalysisLanguage = AnalysisLanguage.ZH_TW
    ): Boolean {
        if (name in RESERVED_SUBCATEGORIES) return true
        return language == AnalysisLanguage.EN &&
            name.lowercase(java.util.Locale.ROOT) in RESERVED_SUBCATEGORIES_EN
    }

    private val LEADING_BULLET_REGEX = Regex("""^(?:[•·・][\s\u3000]*|[-*][\s\u3000]+)+""")
    private val FENCED_JSON_REGEX = Regex("""```json\s*([\s\S]*?)```""", RegexOption.IGNORE_CASE)
    private val PEOPLE_ACRONYM_REGEX = Regex("""^[A-Z]{2,5}$""")
    private val PLACE_APP_SUFFIX_REGEX = Regex("""(?i)app$""")
    private val EVENT_DATETIME_REGEX = Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}""")
    private val EVENT_DATE_REGEX = Regex("""\d{4}-\d{2}-\d{2}""")
    private val ACTION_DATE_ONLY_REGEX = Regex("""^\d{4}[-/年]\d{1,2}[-/月]\d{1,2}日?$""")
    private val ACTION_ISO_DATE_PREFIX_REGEX = Regex("""^\d{4}-\d{2}-\d{2}""")
    private val ACTION_DM_REGEX = Regex("""\bdm(?![a-z])""", RegexOption.IGNORE_CASE)
    private val ACTION_FOLLOW_REGEX = Regex("""\bfollow(?:ing)?(?![-\s]*up\b)(?![a-z])""", RegexOption.IGNORE_CASE)

    /** 清理 AI 回傳的 summary：有時會變成 JSON 陣列字串或帶「標籤：」前綴，統一成 • 逐行。 */
    private fun cleanSummary(obj: JSONObject): String {
        val arr = obj.optJSONArray("summary")
        var s = if (arr != null) {
            arr.toCleanStrings().joinToString("\n")
        } else {
            optCleanString(obj, "summary", "")
        }
        if (arr == null && s.startsWith("[")) {
            try {
                val parsed = JSONArray(s)
                s = parsed.toCleanStrings().joinToString("\n")
            } catch (e: Exception) {
                s = s.removePrefix("[").removeSuffix("]")
            }
        }
        return s.lines()
            .map { line ->
                line.trim()
                    .replace(LEADING_BULLET_REGEX, "")
                    .trim()
                    .removePrefix("標籤：").removePrefix("標籤:").trim()
                    .removeSurrounding("\"")
                    .trim()
                    .replace(LEADING_BULLET_REGEX, "")
                    .trim()
            }
            .filter { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            .take(4)
            .joinToString("\n") { "• $it" }
    }

    private fun extractJsonObject(raw: String): JSONObject? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        try {
            return JSONObject(raw.substring(start, end + 1))
        } catch (_: Exception) {
        }
        for (match in FENCED_JSON_REGEX.findAll(raw)) {
            val block = match.groupValues[1].trim()
            if (block.isEmpty()) continue
            try {
                return JSONObject(block)
            } catch (_: Exception) {
                scanBalancedJsonObject(block)?.let { return it }
            }
        }
        return scanBalancedJsonObject(raw)
    }

    private fun scanBalancedJsonObject(raw: String): JSONObject? {
        var i = 0
        val n = raw.length
        while (i < n) {
            val objStart = raw.indexOf('{', i)
            if (objStart < 0) return null
            var depth = 0
            var inString = false
            var escaped = false
            var j = objStart
            var matchedEnd = -1
            while (j < n) {
                val ch = raw[j]
                if (inString) {
                    if (escaped) {
                        escaped = false
                    } else if (ch == '\\') {
                        escaped = true
                    } else if (ch == '"') {
                        inString = false
                    }
                } else {
                    when (ch) {
                        '"' -> inString = true
                        '{' -> depth++
                        '}' -> {
                            depth--
                            if (depth == 0) {
                                matchedEnd = j
                                break
                            }
                        }
                    }
                }
                j++
            }
            if (matchedEnd > objStart) {
                val candidate = raw.substring(objStart, matchedEnd + 1)
                try {
                    return JSONObject(candidate)
                } catch (_: Exception) {
                    i = matchedEnd + 1
                }
            } else {
                return null
            }
        }
        return null
    }

    internal fun parse(
        raw: String,
        sourceText: String = "",
        language: AnalysisLanguage = AnalysisLanguage.ZH_TW
    ): AnalysisResult? {
        val obj = extractJsonObject(raw) ?: return null
        return try {
            val entObj = obj.optJSONObject("entities") ?: JSONObject()
            val entities = mutableMapOf<String, List<String>>()
            for (key in listOf("dates", "places", "people", "phones", "codes")) {
                val arr = entObj.optJSONArray(key) ?: continue
                var values = arr.toCleanStrings()
                // 後備過濾：AI 亂填嘅嘢喺度截走，寧缺勿濫
                values = when (key) {
                    "dates" -> values.filter { v -> v.any { it.isDigit() } }
                    "people" -> values.filterNot { v -> PEOPLE_ACRONYM_REGEX.matches(v.trim()) }
                    "phones" -> values.filter { v -> v.count { it.isDigit() } >= 3 }
                    "codes" -> {
                        val trimmed = values.map { it.trim() }.filter { it.isNotBlank() }
                        if (sourceText.isBlank()) {
                            trimmed
                        } else {
                            fun normalize(value: String): String = value.uppercase()
                                .filter { it in 'A'..'Z' || it in '0'..'9' || it in '\u4E00'..'\u9FFF' }
                            val normalizedSource = normalize(sourceText)
                            trimmed.filter { code ->
                                val normalizedCode = normalize(code)
                                normalizedCode.isNotEmpty() && normalizedSource.contains(normalizedCode)
                            }
                        }
                    }
                    "places" -> values.map { it.trim() }.filter { it.isNotBlank() && !PLACE_APP_SUFFIX_REGEX.containsMatchIn(it) }
                    else -> values
                }.distinct()
                if (values.isNotEmpty()) entities[key] = values
            }
            val eventTime = optCleanString(obj, "eventTime", "")

            /**
             * 回傳用於比較嘅 millis；全天／無具體時間嘅區分交由 prompt 以 yyyy-MM-dd 處理，
             * 程式端只擋格式唔啱／解析唔到嘅值（純日期結束會視為當日 23:59）。
             */
            fun eventValueMillis(value: String, dateOnlyEndOfDay: Boolean): Long? {
                return when {
                    EVENT_DATETIME_REGEX.matches(value) -> {
                        try {
                            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                                .apply { isLenient = false }.parse(value)?.time
                        } catch (e: Exception) { null }
                    }
                    EVENT_DATE_REGEX.matches(value) -> {
                        val millis = try {
                            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                                .apply { isLenient = false }.parse(value)?.time
                        } catch (e: Exception) { null }
                        if (millis != null) {
                            if (dateOnlyEndOfDay) millis + 24 * 3600 * 1000L - 1000L else millis
                        } else null
                    }
                    else -> null
                }
            }

            val eventStartMillis = eventValueMillis(eventTime, dateOnlyEndOfDay = false)
            if (eventStartMillis != null) {
                entities["eventTime"] = listOf(eventTime)
                val eventEndTime = optCleanString(obj, "eventEndTime", "")
                val eventEndMillis = eventValueMillis(eventEndTime, dateOnlyEndOfDay = true)
                if (eventEndMillis != null && eventEndMillis >= eventStartMillis) {
                    entities["eventEndTime"] = listOf(eventEndTime)
                }
            }
            // 分類動態生成：接受 AI 產生的新分類名稱（短名稱且非系統保留名稱才收），否則歸「其他」／Other
            val maxCategoryLen = maxCategoryLength(language)
            val fallbackCategory = if (language == AnalysisLanguage.EN) "Other" else "其他"
            val rawCategory = optCleanString(obj, "category", "")
            val category = if (
                rawCategory.length in 1..maxCategoryLen &&
                !isReservedCategory(rawCategory, language)
            ) {
                rawCategory
            } else {
                fallbackCategory
            }
            val rawSub = optCleanString(obj, "subcategory", "")
            val subcategory = if (
                rawSub.length in 1..maxCategoryLen &&
                !isReservedSubcategory(rawSub, language)
            ) {
                rawSub
            } else {
                ""
            }
            val tags = (obj.optJSONArray("tags")?.toCleanStrings() ?: emptyList())
                .filter { tag ->
                    val ignoreCase = language == AnalysisLanguage.EN
                    tag.isNotBlank() &&
                        !tag.equals(category, ignoreCase = ignoreCase) &&
                        !tag.equals(subcategory, ignoreCase = ignoreCase)
                }
                .distinctBy { tag ->
                    if (language == AnalysisLanguage.EN) tag.lowercase(java.util.Locale.ROOT) else tag
                }
                .take(4)
            val actionItems = (obj.optJSONArray("actionItems")?.toCleanStrings() ?: emptyList())
                .filterNot { v ->
                    ACTION_FOLLOW_REGEX.containsMatchIn(v) ||
                        ACTION_DM_REGEX.containsMatchIn(v) ||
                        v.contains("留言") || v.contains("關注") ||
                        ACTION_DATE_ONLY_REGEX.matches(v) ||
                        ACTION_ISO_DATE_PREFIX_REGEX.containsMatchIn(v)
                }
                .filter { it.isNotBlank() }
                .distinct()
            val fallbackTitle = if (language == AnalysisLanguage.EN) "Untitled Memory" else "未命名記憶"
            AnalysisResult(
                title = optCleanString(obj, "title", fallbackTitle),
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
