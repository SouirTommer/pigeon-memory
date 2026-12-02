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
            "Create fitting Chinese names: a top-level category (2-4 characters, sufficiently broad, e.g. 購物、餐飲、行程、賬單、工作、旅行、文章、備忘; not too narrow) and a subcategory (2-6 characters, a specific type under it)"
        } else {
            "Existing category tree: $categoryTree. Choose the best existing top-level category first; only if none fits, create a broad new one (2-4 Chinese characters). Choose an existing subcategory under it first; only if none fits, create one (2-6 Chinese characters); if unclear, use an empty string. Do not create categories unnecessarily. Output Chinese category/subcategory names"
        }
        val today = java.text.SimpleDateFormat("yyyy-MM-dd（EEEE）", java.util.Locale.CHINESE).format(java.util.Date())
        return """
        All output field values MUST be in Traditional Chinese (written Chinese): title, summary, category, subcategory, tags, actionItems, and entity values. Copy numbers, dates, and codes verbatim.
        You are a personal memory organizer. Today is $today. The user captured an image (source app: "$sourceLabel"); it may contain anything (notes, articles, chats, bills, offers, events, etc.). Read the image directly and create a structured memory. Use only visible content; never guess or fill gaps with common sense.
        Output only one JSON object, no explanation or markdown:
        {"title":"≤20 Chinese characters; state topic + key nouns","summary":"• Bulleted key points, max 4, one per line; first bullet: one sentence covering the whole item; copy numbers, amounts, dates, and codes verbatim; no promotional lines; empty string if none","category":"$categoryInstruction","subcategory":"Subcategory (2-6 Chinese characters; empty string if unclear)","eventTime":"yyyy-MM-dd HH:mm (for a booking/event/meeting, use its start time; for an all-day event, use yyyy-MM-dd. Otherwise, for an explicit reminder-worthy deadline such as expiry, cutoff, redemption/pickup period end, or payment due date, use the last deadline day as yyyy-MM-dd only. If both event time and deadline exist, prefer event time. Convert relative dates using today. If no explicit date, leave empty; never pad or invent)","eventEndTime":"yyyy-MM-dd HH:mm or yyyy-MM-dd (end time; empty if none; must be >= start)","tags":["2-4 keywords useful for future search"],"actionItems":["Only the user's own follow-up actions; usually empty"],"entities":{"dates":[],"places":[],"people":[],"phones":[],"codes":[]}}
        Hard rule: include only what is explicitly present in the image; better missing than invented; when unsure, omit.
        summary: when the content is mainly figures (prices, wattage, percentages, quantities, times), the key figures MUST be copied verbatim into the bullets instead of being described vaguely.
        actionItems: instructions written in manuals, ads, articles, or notices are NOT the user's follow-ups; only include actions the user personally must do later (redeem before a date, bring an item, pay, book, reply).
        dates: only follow-up-relevant dates (expiry/deadline/end dates); places: only physical addresses/venues (brands, app names, and cities do not count); UI text, buttons, and app features visible in the screenshot (e.g. Google Lens, scan/share buttons, app names) are never places; people: only explicit personal names; phones: only explicit phone numbers.
        codes: a code must be visibly printed and labeled as a code/number meant for the user to use; copy it verbatim; if the exact printed characters cannot be read with certainty, omit it; never invent, complete, or combine characters into a code; include numbers next to 「訂單號碼」「取餐號」「取件碼」 and preserve # (「訂單號碼：#803」→ ["#803"]); exclude long numbers used only for tracking.
        Example (format only; do not copy content): 「下星期三下晝3點喺灣仔會議室開會，記得帶合約」→ {"title":"灣仔會議下星期三3點","summary":"• 下星期三下午3點在灣仔會議室開會，記得帶合約","category":"工作","subcategory":"會議","eventTime":"2026-12-09 15:00","eventEndTime":"","tags":["灣仔","會議","合約"],"actionItems":["帶合約去開會"],"entities":{"dates":[],"places":["灣仔會議室"],"people":[],"phones":[],"codes":[]}}
        ${if (ocrText.isNotBlank()) "OCR text (use its wording for proper nouns, numbers, and codes):\n" + ocrText.take(1500) else ""}
        Reminder: all output field values MUST be in Traditional Chinese (written Chinese): title, summary, category, subcategory, tags, actionItems, and entity values. Copy numbers, dates, and codes verbatim.
        """.trimIndent()
    }

    internal fun buildPrompt(text: String, sourceLabel: String, categoryTree: String): String {
        val categoryInstruction = if (categoryTree.isBlank()) {
            "Create fitting Chinese names: a top-level category (2-4 characters, sufficiently broad, e.g. 購物、餐飲、行程、賬單、工作、旅行、文章、備忘; not too narrow) and a subcategory (2-6 characters, a specific type under it)"
        } else {
            "Existing category tree: $categoryTree. Choose the best existing top-level category first; only if none fits, create a broad new one (2-4 Chinese characters). Choose an existing subcategory under it first; only if none fits, create one (2-6 Chinese characters); if unclear, use an empty string. Do not create categories unnecessarily. Output Chinese category/subcategory names"
        }
        val today = java.text.SimpleDateFormat("yyyy-MM-dd（EEEE）", java.util.Locale.CHINESE).format(java.util.Date())
        return """
        All output field values MUST be in Traditional Chinese (written Chinese): title, summary, category, subcategory, tags, actionItems, and entity values. Copy numbers, dates, and codes verbatim.
        The user just captured a screen (source app: "$sourceLabel"). Analyze the captured text below; it may contain anything (notes, articles, chats, bills, offers, events, etc.). Output only one JSON object, no explanation or markdown:
        {"title":"≤20 Chinese characters; state topic + key nouns","summary":"• Bulleted key points, max 4, one per line; first bullet: one sentence covering the whole item; copy numbers, amounts, dates, and codes verbatim; no promotional lines; empty string if none","category":"$categoryInstruction","subcategory":"Subcategory (2-6 Chinese characters; empty string if unclear)","eventTime":"yyyy-MM-dd HH:mm (for a booking/event/meeting, use its start time; for an all-day event, use yyyy-MM-dd. Otherwise, for an explicit reminder-worthy deadline such as expiry, cutoff, redemption/pickup period end, or payment due date, use the last deadline day as yyyy-MM-dd only. If both event time and deadline exist, prefer event time. Convert relative dates using today. If no explicit date, leave empty; never pad or invent)","eventEndTime":"yyyy-MM-dd HH:mm or yyyy-MM-dd (end time; empty if none; must be >= start)","tags":["2-4 keywords useful for future search"],"actionItems":["Only the user's own follow-up actions; usually empty"],"entities":{"dates":[],"places":[],"people":[],"phones":[],"codes":[]}}
        Hard rule: include only what is explicitly present in the text; better missing than invented; when unsure, omit.
        summary: when the content is mainly figures (prices, wattage, percentages, quantities, times), the key figures MUST be copied verbatim into the bullets instead of being described vaguely.
        actionItems: instructions written in manuals, ads, articles, or notices are NOT the user's follow-ups; only include actions the user personally must do later (redeem before a date, bring an item, pay, book, reply).
        dates: only follow-up-relevant dates (expiry/deadline/end dates); places: only physical addresses/venues (brands, app names, and cities do not count); UI text, buttons, and app features visible in the screenshot (e.g. Google Lens, scan/share buttons, app names) are never places; people: only explicit personal names; phones: only explicit phone numbers.
        codes: a code must be visibly printed and labeled as a code/number meant for the user to use; copy it verbatim; if the exact printed characters cannot be read with certainty, omit it; never invent, complete, or combine characters into a code; include numbers next to 「訂單號碼」「取餐號」「取件碼」 and preserve # (「訂單號碼：#803」→ ["#803"]); exclude long numbers used only for tracking.
        Example (format only; do not copy content): 「下星期三下晝3點喺灣仔會議室開會，記得帶合約」→ {"title":"灣仔會議下星期三3點","summary":"• 下星期三下午3點在灣仔會議室開會，記得帶合約","category":"工作","subcategory":"會議","eventTime":"2026-12-09 15:00","eventEndTime":"","tags":["灣仔","會議","合約"],"actionItems":["帶合約去開會"],"entities":{"dates":[],"places":["灣仔會議室"],"people":[],"phones":[],"codes":[]}}
        Captured text:
        $text
        Reminder: all output field values MUST be in Traditional Chinese (written Chinese): title, summary, category, subcategory, tags, actionItems, and entity values. Copy numbers, dates, and codes verbatim.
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

    internal fun parse(raw: String, sourceText: String = ""): AnalysisResult? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return try {
            val obj = JSONObject(raw.substring(start, end + 1))
            fun JSONArray.toStrings(): List<String> =
                (0 until length()).map { getString(it) }
            val entObj = obj.optJSONObject("entities") ?: JSONObject()
            val entities = mutableMapOf<String, List<String>>()
            for (key in listOf("dates", "places", "people", "phones", "codes")) {
                val arr = entObj.optJSONArray(key) ?: continue
                var values = arr.toStrings()
                // 後備過濾：AI 亂填嘅嘢喺度截走，寧缺勿濫
                values = when (key) {
                    "dates" -> values.filter { v -> v.any { it.isDigit() } }
                    "people" -> values.filterNot { v -> Regex("""^[A-Z]{2,5}$""").matches(v.trim()) }
                    "codes" -> {
                        val trimmed = values.map { it.trim() }.filter { it.isNotBlank() }
                        if (sourceText.isBlank()) {
                            trimmed.distinct()
                        } else {
                            fun normalize(value: String): String = value.uppercase()
                                .filter { it in 'A'..'Z' || it in '0'..'9' || it in '\u4E00'..'\u9FFF' }
                            val normalizedSource = normalize(sourceText)
                            trimmed.filter { code ->
                                val normalizedCode = normalize(code)
                                normalizedCode.isNotEmpty() && normalizedSource.contains(normalizedCode)
                            }.distinct()
                        }
                    }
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
                            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                                .apply { isLenient = false }.parse(value)?.time
                        } catch (e: Exception) { null }
                        if (millis != null && millis >= now - 24 * 3600 * 1000L) millis else null
                    }
                    Regex("""\d{4}-\d{2}-\d{2}""").matches(value) -> {
                        val millis = try {
                            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                                .apply { isLenient = false }.parse(value)?.time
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
