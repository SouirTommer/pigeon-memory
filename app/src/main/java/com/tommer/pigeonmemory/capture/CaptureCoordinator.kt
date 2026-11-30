package com.tommer.pigeonmemory.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.MediaStore
import android.widget.Toast
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.analysis.LocalAnalyzer
import com.tommer.pigeonmemory.analysis.NanoAnalyzer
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

    /** 用戶撳咗「分析」：OCR（需要時）-> 本機 AI -> 唔得先 Muse 橋接／本地規則。 */
    suspend fun analyzePending(context: Context, itemId: Long) {
        val app = context.applicationContext as PigeonApp
        val item = app.repository.getById(itemId) ?: return
        if (item.status == "done") return
        try {
            app.repository.update(item.copy(status = "analyzing"))

            // 撳咗「分析」= 用戶確認要入倉：即刻試刪圖庫原圖（私有副本仍然留住）。
            // 未授權 MANAGE_MEDIA 就留住 sourceUri，等 MainActivity 開 App 時批量彈窗清。
            removeGalleryOriginal(context, itemId)

            var ocrText = item.ocrText
            if (ocrText.isBlank() && item.rawText.length < 40 && item.screenshotPath != null) {
                LiveUpdateManager.showProgress(context, itemId, "辨識文字中", 35, "分析中")
                val bmp = BitmapFactory.decodeFile(item.screenshotPath)
                if (bmp != null) ocrText = OcrUtil.recognize(bmp)
            }

            LiveUpdateManager.showProgress(context, itemId, "本機 AI 分析中", 75, "分析中")
            val categories = (com.tommer.pigeonmemory.data.Categories.ALL +
                app.repository.usedCategories()).distinct()
            val nanoResult = NanoAnalyzer.analyze(item.rawText, ocrText, item.sourceLabel, categories)
            when {
                nanoResult != null -> {
                    applyResult(app, itemId, ocrText, nanoResult, "nano")
                    LiveUpdateManager.showDone(context, itemId, nanoResult.category)
                }
                Prefs(context).museBridge -> {
                    LiveUpdateManager.showProgress(context, itemId, "Muse 正在分析圖片", 70, "分析中")
                    val bridgeText = listOf(item.rawText, ocrText)
                        .filter { it.isNotBlank() }.joinToString("\n")
                    NotificationBridge.postForAnalysis(context, itemId, "截圖分析", bridgeText)
                    LiveUpdateManager.showAnalyzing(context, itemId, "截圖分析")
                    scheduleLocalFallback(context, itemId, item.rawText, ocrText, item.sourceLabel)
                }
                else -> {
                    val result = LocalAnalyzer.analyze(item.rawText, ocrText, item.sourceLabel)
                    applyResult(app, itemId, ocrText, result, "local")
                    LiveUpdateManager.showDone(context, itemId, result.category)
                }
            }
        } catch (e: Exception) {
            // 分析出錯就用本地規則兜底，唔好卡住 analyzing
            try {
                val result = LocalAnalyzer.analyze(item.rawText, item.ocrText, item.sourceLabel)
                applyResult(app, itemId, item.ocrText, result, "local")
                LiveUpdateManager.showDone(context, itemId, result.category)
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

    /** Muse 10 分鐘無回覆就用本地規則補上，避免條目永遠卡住「分析中」。 */
    private fun scheduleLocalFallback(
        context: Context, itemId: Long, windowText: String, ocrText: String, label: String
    ) {
        scope.launch {
            kotlinx.coroutines.delay(10 * 60 * 1000L)
            val app = context.applicationContext as PigeonApp
            val item = app.repository.getById(itemId) ?: return@launch
            if (item.status != "analyzing") return@launch
            val result = LocalAnalyzer.analyze(windowText, ocrText, label)
            applyResult(app, itemId, ocrText, result, "local")
            val nm = context.getSystemService(android.app.NotificationManager::class.java)
            nm?.cancel(2000 + (itemId % 1000).toInt())
            LiveUpdateManager.showDone(context, itemId, result.category)
        }
    }

    /**
     * 刪走圖庫原圖（app 私有副本照留）。
     * 只有 Android 12+ 而且已授權 MANAGE_MEDIA 先可以無彈窗直接刪；
     * 任何失敗都唔好影響分析，sourceUri 會留低俾 MainActivity 批量清理。
     */
    private fun removeGalleryOriginal(context: Context, itemId: Long) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        scope.launch {
            try {
                val app = context.applicationContext as PigeonApp
                val uriString = app.repository.getById(itemId)?.sourceUri ?: return@launch
                if (!MediaStore.canManageMedia(context)) return@launch
                val request = MediaStore.createDeleteRequest(
                    context.contentResolver, listOf(Uri.parse(uriString))
                )
                context.startIntentSender(request.intentSender, null, 0, 0, 0)
                app.repository.getById(itemId)?.let { saved ->
                    app.repository.update(saved.copy(sourceUri = null))
                }
            } catch (e: Exception) {
                // 刪唔到就算，唔影響分析；sourceUri 留返俾 MainActivity 批量清
            }
        }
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
