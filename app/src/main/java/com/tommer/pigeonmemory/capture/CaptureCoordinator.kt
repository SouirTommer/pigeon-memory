package com.tommer.pigeonmemory.capture

import android.content.Context
import android.graphics.Bitmap
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.analysis.GeminiAnalyzer
import com.tommer.pigeonmemory.analysis.LocalAnalyzer
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.util.OcrUtil
import com.tommer.pigeonmemory.util.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * 統一擷取流程（跟原記憶倉一致）：
 * 截圖 -> 流體雲即時顯示 AI 分析進度 -> OCR -> 分析分類 -> 圖片連結果入庫 -> 流體雲顯示已存入分類。
 */
object CaptureCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun captureNow(context: Context, bitmap: Bitmap?, windowText: String, sourcePackage: String) {
        val app = context.applicationContext as PigeonApp
        scope.launch {
            var itemId = -1L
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

                // 先入庫一則「分析中」佔位，流體雲即時顯示 AI 分析進度
                itemId = app.repository.insert(
                    MemoryItem(
                        sourcePackage = sourcePackage,
                        sourceLabel = label,
                        screenshotPath = shotPath,
                        rawText = windowText,
                        title = "分析中…",
                        status = "analyzing"
                    )
                )
                LiveUpdateManager.showProgress(context, itemId, "AI 正在分析圖片", 15, "分析中")
                vibrate(context)

                val ocrText = if (bitmap != null && windowText.length < 40) {
                    LiveUpdateManager.showProgress(context, itemId, "辨識文字中", 45, "分析中")
                    OcrUtil.recognize(bitmap)
                } else ""

                LiveUpdateManager.showProgress(context, itemId, "分類整理中", 75, "分析中")
                val prefs = Prefs(context)
                val geminiResult = if (prefs.useGemini && prefs.geminiKey.isNotBlank()) {
                    GeminiAnalyzer.analyze(prefs.geminiKey, windowText, ocrText, label)
                } else null

                val result = geminiResult
                    ?: LocalAnalyzer.analyze(windowText, ocrText, label)

                val saved = app.repository.getById(itemId)
                if (saved != null) {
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
                            analyzer = if (geminiResult != null) "gemini" else "local"
                        )
                    )
                }
                if (prefs.museBridge) {
                    val bridgeText = listOf(windowText, ocrText)
                        .filter { it.isNotBlank() }.joinToString("\n")
                    NotificationBridge.postForAnalysis(context, itemId, result.title, bridgeText)
                    // 流體雲留住，等 Muse 深入分析完成先顯示已存入
                    LiveUpdateManager.showAnalyzing(context, itemId, result.title)
                } else {
                    LiveUpdateManager.showDone(context, itemId, result.category)
                }
            } catch (e: Exception) {
                if (itemId > 0) LiveUpdateManager.finish(context, itemId)
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "擷取失敗：${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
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
