package com.tommer.pigeonmemory.analysis

import android.content.Context
import android.util.Log
import com.google.mlkit.genai.common.FeatureStatus
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.decodeBitmapDownsampled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

/**
 * AICore 擋背景呼叫：擷取嗰刻 Nano 用唔到，先用本地規則出暫定結果；
 * App 返到前景（MainActivity.onResume）就喺度逐則用 Nano 補分析升級。
 * 已用 Nano 分析嘅條目唔會再郁。
 */
object NanoUpgradeManager {
    private const val TAG = "NanoUpgrade"
    private val running = AtomicBoolean(false)

    suspend fun upgradePending(context: Context, limit: Int = 10) {
        // 用戶揀咗只用本地模型就唔好用 Nano 升級佢哋嘅結果
        if (Prefs(context).analyzerEngine == "mediapipe") return
        if (!running.compareAndSet(false, true)) return
        try {
            if (NanoAnalyzer.status() != FeatureStatus.AVAILABLE) return
            val app = context.applicationContext as PigeonApp
            // App 開住就唔好留「待分析」：最多試 3 輪，隔 6 秒，全部升級完即停
            repeat(3) { round ->
                val pending = app.repository.pendingNanoUpgrade(limit)
                if (pending.isEmpty()) return
                // 分類完全動態：只餵實際用過嘅分類樹俾 Nano
                val categoryTree = app.repository.categoryTree()
                var failed = 0
                for (item in pending) {
                    val bmp = item.screenshotPath?.let { path ->
                        withContext(Dispatchers.IO) { decodeBitmapDownsampled(path) }
                    }
                    val result = (bmp?.let { NanoAnalyzer.analyzeImage(it, item.sourceLabel, categoryTree, item.ocrText) }
                        ?: NanoAnalyzer.analyze(item.rawText, item.ocrText, item.sourceLabel, categoryTree))
                    if (result == null) {
                        failed++
                        continue
                    }
                    app.repository.update(
                        item.copy(
                            title = result.title,
                            summary = result.summary,
                            category = result.category,
                            subcategory = result.subcategory,
                            tagsCsv = result.tags.joinToString(","),
                            entitiesJson = JSONObject(result.entities).toString(),
                            actionItemsCsv = result.actionItems.joinToString("\n"),
                            status = "done",
                            analyzer = "nano"
                        )
                    )
                    // Nano 補分析完可能先認得出取餐碼／取件碼：即刻補出常駐 Live Update
                    CaptureCoordinator.maybeShowPickupCode(context, app, item.id)
                    Log.i(TAG, "upgraded item ${item.id} with Nano")
                }
                if (failed == 0) return
                if (round < 2) kotlinx.coroutines.delay(6000)
            }
        } catch (e: Exception) {
            Log.e(TAG, "upgradePending failed", e)
        } finally {
            running.set(false)
        }
    }
}
