package com.tommer.pigeonmemory.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.analysis.LocalAnalyzer
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import com.tommer.pigeonmemory.analysis.NanoAnalyzer
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.util.OcrUtil
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.eventTimeOf
import com.tommer.pigeonmemory.util.parseEventTimeMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * 擷取流程（用戶 2026-11-30 定案）：唔好一律分析。
 * 截圖 -> 先存低畫面（status=pending，唔入主列表）-> 流體雲出「分析」掣 ->
 * 用戶撳分析就喺背景做 OCR + 分析入庫（唔開 App）；撳捨棄／劃走通知就刪走。
 * 背景 Nano 大機會俾 AICore 擋，會先用本地規則入庫，開 App 時 NanoUpgradeManager 自動升級。
 */
object CaptureCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun captureNow(
        context: Context,
        bitmap: Bitmap?,
        windowText: String,
        sourcePackage: String,
        sourceUri: String? = null
    ) {
        val app = context.applicationContext as PigeonApp
        scope.launch {
            try {
                val label = try {
                    val pm = context.packageManager
                    pm.getApplicationLabel(pm.getApplicationInfo(sourcePackage, 0)).toString()
                } catch (e: Exception) {
                    sourcePackage
                }

                var shotPath: String? = null
                if (bitmap != null) {
                    val dir = File(context.filesDir, "screenshots").apply { mkdirs() }
                    val file = File(dir, "shot_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    }
                    shotPath = file.absolutePath
                }

                // 只保留最新一則 pending：新擷取會丟棄所有未分析嘅舊擷取（DB row + 截圖檔）
                app.repository.allPending().forEach { old ->
                    old.screenshotPath?.let { File(it).delete() }
                    app.repository.delete(old)
                }

                val itemId = app.repository.insert(
                    MemoryItem(
                        sourcePackage = sourcePackage,
                        sourceLabel = label,
                        screenshotPath = shotPath,
                        rawText = windowText,
                        title = "待分析",
                        status = "pending",
                        analyzer = "none",
                        sourceUri = sourceUri
                    )
                )
                LiveUpdateManager.showPending(context, itemId, label)
                vibrate(context)
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "擷取失敗：${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun startAnalyzePending(context: Context, itemId: Long) {
        scope.launch { analyzePending(context, itemId) }
    }

    /** 用戶撳咗「分析」：OCR（需要時）-> 本機 AI -> 唔得先本地規則；Muse 橋接只係並行發通知，唔阻塞。 */
    suspend fun analyzePending(context: Context, itemId: Long) {
        val app = context.applicationContext as PigeonApp
        val item = app.repository.getById(itemId) ?: return
        if (item.status == "done") return
        try {
            app.repository.update(item.copy(status = "analyzing"))

            var ocrText = item.ocrText
            if (ocrText.isBlank() && item.rawText.length < 40 && item.screenshotPath != null) {
                LiveUpdateManager.showProgress(context, itemId, "辨識文字中", 35, "分析中")
                val bmp = BitmapFactory.decodeFile(item.screenshotPath)
                if (bmp != null) ocrText = OcrUtil.recognize(bmp)
            }

            LiveUpdateManager.showProgress(context, itemId, "本機 AI 分析中", 75, "分析中")
            // 分類完全動態：只餵實際用過嘅分類；一個都冇就交俾 AI 自己作
            val categories = app.repository.usedCategories()
            val nanoResult = NanoAnalyzer.analyze(item.rawText, ocrText, item.sourceLabel, categories)
            // Nano 背景被 AICore 擋時，MediaPipe 本地模型接手（可背景行）
            val mpResult = if (nanoResult == null && MediaPipeAnalyzer.isReady(context)) {
                LiveUpdateManager.showProgress(context, itemId, "本地模型分析中", 80, "分析中")
                MediaPipeAnalyzer.analyze(context, item.rawText, ocrText, item.sourceLabel, categories)
            } else null
            when {
                nanoResult != null -> {
                    applyResult(app, itemId, ocrText, nanoResult, "nano")
                    maybeShowDone(context, app, itemId, nanoResult.category)
                    maybeShowPickupCode(context, app, itemId)
                }
                mpResult != null -> {
                    applyResult(app, itemId, ocrText, mpResult, "mediapipe")
                    maybeShowDone(context, app, itemId, mpResult.category)
                    maybeShowPickupCode(context, app, itemId)
                }
                Prefs(context).analyzerMode == "muse" -> {
                    // 橋接唔阻塞：發完通知即刻用本地規則出結果，唔會卡住「分析中」。
                    // Muse 遲啲回覆時，MuseReplyReceiver 會按 id 覆寫升級（analyzer = muse）。
                    LiveUpdateManager.showProgress(context, itemId, "Muse 正在分析圖片", 70, "分析中")
                    val bridgeText = listOf(item.rawText, ocrText)
                        .filter { it.isNotBlank() }.joinToString("\n")
                    NotificationBridge.postForAnalysis(context, itemId, "截圖分析", bridgeText)
                    val result = LocalAnalyzer.analyze(item.rawText, ocrText, item.sourceLabel)
                    applyResult(app, itemId, ocrText, result, "local")
                    maybeShowDone(context, app, itemId, result.category)
                    maybeShowPickupCode(context, app, itemId)
                }
                else -> {
                    val result = LocalAnalyzer.analyze(item.rawText, ocrText, item.sourceLabel)
                    applyResult(app, itemId, ocrText, result, "local")
                    maybeShowDone(context, app, itemId, result.category)
                    maybeShowPickupCode(context, app, itemId)
                }
            }
        } catch (e: Exception) {
            // 分析出錯就用本地規則兜底，唔好卡住 analyzing
            try {
                val result = LocalAnalyzer.analyze(item.rawText, item.ocrText, item.sourceLabel)
                applyResult(app, itemId, item.ocrText, result, "local")
                maybeShowDone(context, app, itemId, result.category)
                maybeShowPickupCode(context, app, itemId)
            } catch (_: Exception) {
                LiveUpdateManager.finish(context, itemId)
            }
        }
    }

    /** 清理：超過 24 小時未撳分析嘅 pending 刪走；卡住 analyzing 超過 30 分鐘用本地規則補完。 */
    suspend fun cleanupStale(context: Context) {
        val app = context.applicationContext as PigeonApp
        val now = System.currentTimeMillis()
        app.repository.stalePending(now - 24 * 3600 * 1000L).forEach { item ->
            item.screenshotPath?.let { File(it).delete() }
            app.repository.delete(item)
            LiveUpdateManager.finish(context, item.id)
        }
        app.repository.staleAnalyzing(now - 30 * 60 * 1000L).forEach { item ->
            val result = LocalAnalyzer.analyze(item.rawText, item.ocrText, item.sourceLabel)
            applyResult(app, item.id, item.ocrText, result, "local")
        }
    }

    /**
     * 分析入庫後：如果 entities.codes 有值，而且文字係取餐／取件場景，
     * 就出常駐 Live Update 顯示個碼，直到用戶撳「完成」為止。
     * 由 analyzePending 同 NanoUpgradeManager 共用，所以係 internal。
     */
    /** 分析完成通知：有抽到行事曆活動時間就附「加入行事曆」掣，冇就普通完成通知。 */
    private suspend fun maybeShowDone(context: Context, app: PigeonApp, itemId: Long, category: String) {
        val item = app.repository.getById(itemId)
        val millis = item?.let { eventTimeOf(it.entitiesJson) }?.let { parseEventTimeMillis(it) }
        if (item != null && millis != null) {
            val location = try {
                org.json.JSONObject(item.entitiesJson).optJSONArray("places")?.optString(0)?.takeIf { it.isNotBlank() }
            } catch (e: Exception) { null }
            LiveUpdateManager.showDoneWithEvent(context, itemId, category, item.title, millis, location, item.summary)
        } else {
            LiveUpdateManager.showDone(context, itemId, category)
        }
    }

    internal suspend fun maybeShowPickupCode(context: Context, app: PigeonApp, itemId: Long) {
        try {
            val item = app.repository.getById(itemId) ?: return
            val codes = try {
                val arr = JSONObject(item.entitiesJson).optJSONArray("codes")
                if (arr == null) emptyList()
                else (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            } catch (e: Exception) {
                emptyList()
            }
            if (codes.isEmpty()) return
            val text = listOf(item.rawText, item.ocrText, item.title, item.summary).joinToString("\n")
            val kind = when {
                text.contains("取餐") -> "取餐號"
                text.contains("取件") -> "取件碼"
                else -> return
            }
            LiveUpdateManager.showPickupCode(context, itemId, codes.first(), kind, item.sourceLabel)
        } catch (e: Exception) { /* 出通知失敗唔影響分析流程 */ }
    }

    private suspend fun applyResult(
        app: PigeonApp, itemId: Long, ocrText: String,
        result: com.tommer.pigeonmemory.analysis.AnalysisResult, analyzer: String
    ) {
        val saved = app.repository.getById(itemId) ?: return
        app.repository.update(
            saved.copy(
                ocrText = ocrText,
                title = result.title,
                summary = result.summary,
                category = result.category,
                tagsCsv = result.tags.joinToString(","),
                entitiesJson = JSONObject(result.entities).toString(),
                actionItemsCsv = result.actionItems.joinToString("\n"),
                status = "done",
                analyzer = analyzer
            )
        )
    }

    fun saveText(context: Context, text: String, sourceLabel: String) {
        val app = context.applicationContext as PigeonApp
        scope.launch {
            val result = LocalAnalyzer.analyze(text, "", sourceLabel)
            app.repository.insert(
                MemoryItem(
                    sourceLabel = sourceLabel,
                    rawText = text,
                    title = result.title,
                    summary = result.summary,
                    category = result.category,
                    tagsCsv = result.tags.joinToString(","),
                    entitiesJson = JSONObject(result.entities).toString(),
                    actionItemsCsv = result.actionItems.joinToString("\n")
                )
            )
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "已存入鴿子記憶倉", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun vibrate(context: Context) {
        try {
            val v = context.getSystemService(Vibrator::class.java)
            v?.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: Exception) { /* ignore */ }
    }
}
