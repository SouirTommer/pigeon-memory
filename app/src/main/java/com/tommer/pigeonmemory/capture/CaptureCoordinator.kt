package com.tommer.pigeonmemory.capture

import android.content.Context
import android.graphics.Bitmap
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import androidx.room.withTransaction
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.analysis.AnalysisResult
import com.tommer.pigeonmemory.analysis.CloudAnalyzer
import com.tommer.pigeonmemory.analysis.bareFallbackResult
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import com.tommer.pigeonmemory.data.ActionItemCodec
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.data.TagCodec
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.OcrUtil
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.codesOf
import com.tommer.pigeonmemory.util.localizedContext
import com.tommer.pigeonmemory.widget.MemoryWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * 擷取流程（用戶 2026-11-30 定案）：唔好一律分析。
 * 截圖 -> 先存低畫面（status=pending，唔入主列表）-> Live Update 出「分析」掣 ->
 * 用戶撳分析就喺背景做 OCR + 分析入庫（唔開 App）；撳捨棄／劃走通知就刪走。
 * 分析用本機模型（MediaPipeAnalyzer / LiteRT-LM），唔得就只留基本記錄。
 */
object CaptureCoordinator {
    private const val TAG = "Capture"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val captureMutex = Mutex()
    // 以引用計數追蹤分析中與已排隊項目：多個入口同時標記同一 id 時，任一完成都不會誤清其他入口的標記。
    private val activeIdsLock = Any()
    private val analysisRefCounts = HashMap<Long, Int>()
    private val _activeAnalysisIds = MutableStateFlow<Set<Long>>(emptySet())
    val activeAnalysisIds: StateFlow<Set<Long>> = _activeAnalysisIds
    @Volatile
    private var orphanCleanupDone = false

    /** 標記項目正在本進程內排隊或分析中（含 ViewModel 手動重新分析），避免被連拍覆蓋或被 cleanupStale 誤判為中斷。 */
    fun markAnalysisStarted(id: Long) {
        synchronized(activeIdsLock) {
            val prev = analysisRefCounts[id] ?: 0
            analysisRefCounts[id] = prev + 1
            if (prev == 0) {
                _activeAnalysisIds.value = analysisRefCounts.keys.toSet()
            }
        }
    }

    /** 清除項目的分析中標記（引用計數歸零才真正移除）。 */
    fun markAnalysisFinished(id: Long) {
        synchronized(activeIdsLock) {
            val next = (analysisRefCounts[id] ?: 0) - 1
            if (next > 0) {
                analysisRefCounts[id] = next
            } else if (analysisRefCounts.remove(id) != null) {
                _activeAnalysisIds.value = analysisRefCounts.keys.toSet()
            }
        }
    }

    fun isAnalysisActive(id: Long): Boolean = synchronized(activeIdsLock) {
        (analysisRefCounts[id] ?: 0) > 0
    }

    /**
     * 擷取並寫入本機圖片與資料庫；完成後回傳 itemId，失敗回傳 null。
     * 分析本身仍為非同步，但呼叫端可等待此函式以確保檔案與資料列已安全入庫。
     */
    suspend fun captureNow(
        context: Context,
        bitmap: Bitmap?,
        windowText: String,
        sourcePackage: String,
        sourceUri: String? = null
    ): Long? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val app = appContext as PigeonApp
        try {
            val label = try {
                val pm = appContext.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(sourcePackage, 0)).toString()
            } catch (e: Exception) {
                sourcePackage
            }
            // 自動分析：設定已開啟，或偵測到為一鍵閃記（前景 App 為 aimemory）就直接分析，不顯示待分析提示
            val auto = Prefs(appContext).autoAnalyze || sourcePackage == "com.oplus.aimemory"

            var shotPath: String? = null
            val itemId = captureMutex.withLock {
                var shotFile: File? = null
                try {
                    if (bitmap != null) {
                        shotFile = try {
                            writeCaptureBitmap(appContext, bitmap)
                        } finally {
                            if (!bitmap.isRecycled) bitmap.recycle()
                        }
                        shotPath = shotFile.absolutePath
                    }
                    val insertedId = app.repository.insert(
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
                    if (auto) {
                        // 在釋放鎖前同步標記為活躍，避免交棒至分析服務前出現在待分析卡或被清理。
                        markAnalysisStarted(insertedId)
                    }
                    insertedId
                } catch (e: Exception) {
                    shotFile?.delete()
                    throw e
                }
            }
            if (auto) {
                try {
                    AnalysisService.start(appContext, itemId)
                } catch (e: Exception) {
                    // 擷取已經成功寫入；前景服務受背景限制阻擋時，保留手動分析入口。
                    AnalysisLog.log(
                        appContext, TAG,
                        "自動分析服務啟動失敗 #$itemId：${e.message ?: e.javaClass.simpleName}，改用待分析通知"
                    )
                    try {
                        LiveUpdateManager.showPending(appContext, itemId, label, imagePath = shotPath)
                    } catch (fallbackError: Exception) {
                        AnalysisLog.log(
                            appContext, TAG,
                            "待分析通知失敗 #$itemId：${fallbackError.message ?: fallbackError.javaClass.simpleName}"
                        )
                    }
                } finally {
                    // 交棒完成（已由 AnalysisService 接手，或啟動失敗退回待分析通知）：釋放預先持有的標記。
                    markAnalysisFinished(itemId)
                }
            } else {
                try {
                    LiveUpdateManager.showPending(appContext, itemId, label, imagePath = shotPath)
                } catch (e: Exception) {
                    AnalysisLog.log(
                        appContext, TAG,
                        "待分析通知失敗 #$itemId：${e.message ?: e.javaClass.simpleName}"
                    )
                }
            }
            vibrate(appContext)
            itemId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AnalysisLog.log(
                appContext, TAG,
                "擷取失敗：${e.message ?: e.javaClass.simpleName}"
            )
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    appContext,
                    localizedContext(appContext).getString(R.string.capture_failed_retry),
                    Toast.LENGTH_SHORT
                ).show()
            }
            null
        } finally {
            if (bitmap?.isRecycled == false) bitmap.recycle()
        }
    }

    /** 手動加圖：由相片選擇器選取圖片並直接分析，不顯示通知。 */
    fun captureManualImage(context: Context, uri: android.net.Uri, showToast: Boolean = false) {
        val appContext = context.applicationContext
        val app = appContext as PigeonApp
        scope.launch {
            try {
                val bitmap = com.tommer.pigeonmemory.util.decodeBitmapDownsampled(
                    appContext, uri, 2048, applyExif = true
                )
                if (bitmap == null) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            appContext,
                            localizedContext(appContext).getString(R.string.capture_image_read_failed),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    return@launch
                }
                val file = try {
                    writeCaptureBitmap(appContext, bitmap)
                } finally {
                    bitmap.recycle()
                }
                val itemId = try {
                    app.repository.insert(
                        MemoryItem(
                            sourcePackage = "",
                            sourceLabel = "手動加入",
                            screenshotPath = file.absolutePath,
                            rawText = "",
                            title = "待分析",
                            status = "pending",
                            analyzer = "none",
                            sourceUri = uri.toString()
                        )
                    )
                } catch (e: Exception) {
                    file.delete()
                    throw e
                }
                markAnalysisStarted(itemId)
                try {
                    var fallbackToInProcess = false
                    try {
                        AnalysisService.start(appContext, itemId, notify = false)
                    } catch (e: Exception) {
                        AnalysisLog.log(
                            appContext, TAG,
                            "分析服務啟動失敗 #$itemId：${e.message ?: e.javaClass.simpleName}，改用背景協程分析"
                        )
                        fallbackToInProcess = true
                    }
                    if (showToast) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                appContext,
                                localizedContext(appContext).getString(R.string.capture_added_analyzing),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    if (fallbackToInProcess) {
                        analyzePending(appContext, itemId, notify = false)
                    }
                } finally {
                    markAnalysisFinished(itemId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AnalysisLog.log(appContext, TAG, "手動加圖失敗：${e.message ?: e.javaClass.simpleName}")
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        appContext,
                        localizedContext(appContext).getString(R.string.capture_image_read_failed),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    fun startAnalyzePending(
        context: Context,
        itemId: Long,
        notify: Boolean = true,
        allowDone: Boolean = false
    ) {
        val appContext = context.applicationContext
        markAnalysisStarted(itemId)
        scope.launch {
            try {
                analyzePending(appContext, itemId, notify, allowDone = allowDone)
            } finally {
                markAnalysisFinished(itemId)
            }
        }
    }

    /** 排入待分析項目至前景分析服務（通知「分析」與首頁待分析卡共用）；服務啟動受阻時退回進程內協程分析。 */
    fun enqueuePendingAnalysis(context: Context, itemId: Long, notify: Boolean = true) {
        val appContext = context.applicationContext
        // 只收起此待分析項目的提示通知，不影響其他分析中的通知。
        LiveUpdateManager.dismissPending(appContext, itemId)
        // 在啟動服務或退回背景協程前先同步標記，避免新截圖在此期間誤刪已排入分析的項目。
        markAnalysisStarted(itemId)
        try {
            // 交由前景服務（dataSync）執行：CPU 推理期間系統不易中止進程；
            // 服務會自行 startForeground、分析完成後 unloadEngine 再停止。
            try {
                AnalysisService.start(appContext, itemId, notify)
            } catch (e: Exception) {
                AnalysisLog.log(
                    appContext, TAG,
                    "分析服務啟動失敗 #$itemId：${e.message ?: e.javaClass.simpleName}，改用背景協程分析"
                )
                // 無法啟動前景服務（例如受系統背景限制）時，改於背景協程執行。
                startAnalyzePending(appContext, itemId, notify)
            }
        } finally {
            markAnalysisFinished(itemId)
        }
    }

    /** 排入前景分析服務（用於手動重新分析及分享文字分析）；服務啟動受阻時退回進程內協程分析。 */
    fun enqueueReanalysis(context: Context, itemId: Long, notify: Boolean = true) {
        val appContext = context.applicationContext
        markAnalysisStarted(itemId)
        try {
            try {
                AnalysisService.start(appContext, itemId, notify, allowDone = true)
            } catch (e: Exception) {
                AnalysisLog.log(
                    appContext, TAG,
                    "分析服務啟動失敗 #$itemId：${e.message ?: e.javaClass.simpleName}，改用背景協程分析"
                )
                startAnalyzePending(appContext, itemId, notify, allowDone = true)
            }
        } finally {
            markAnalysisFinished(itemId)
        }
    }

    /**
     * 執行單筆分析（pending＝首次分析，done＝重新分析）：
     * OCR（需要時）-> 雲端／本機 AI -> 唔得就只留基本記錄。
     */
    suspend fun analyzePending(
        context: Context,
        itemId: Long,
        notify: Boolean = true,
        unloadAfter: Boolean = true,
        allowDone: Boolean = false
    ) {
        val appContext = context.applicationContext
        val app = appContext as PigeonApp
        val item = app.repository.getById(itemId) ?: return
        if (item.status == "analyzing") return
        val wasDone = item.status == "done"
        // DB 原子認領（pending 首次分析／done 重新分析），避免通知、服務同手動入口同時分析同一項目。
        // 先標記再認領：避免認領成功到標記之間嘅空窗被 cleanupStale 誤判為中斷。
        markAnalysisStarted(itemId)
        val claimed = try {
            if (allowDone) {
                app.repository.claimForReanalysis(itemId)
            } else {
                app.repository.claimPendingForAnalysis(itemId)
            }
        } catch (t: Throwable) {
            markAnalysisFinished(itemId)
            throw t
        }
        if (claimed != 1) {
            markAnalysisFinished(itemId)
            return
        }
        var ocrText = item.ocrText
        var bmp: Bitmap? = null
        var bmpDecoded = false
        fun ensureBitmap(): Bitmap? {
            if (!bmpDecoded || bmp?.isRecycled == true) {
                bmpDecoded = true
                bmp = null
                val path = item.screenshotPath
                if (!path.isNullOrBlank()) {
                    bmp = com.tommer.pigeonmemory.util.decodeBitmapDownsampled(path, 2048)
                }
            }
            return bmp
        }
        fun recycleBitmap() {
            val current = bmp
            bmp = null
            bmpDecoded = false
            if (current != null && !current.isRecycled) {
                current.recycle()
            }
        }
        // 兜底完成：首次分析用基本記錄；重新分析（原本 done）失敗時保留舊內容，唔好蓋走。
        suspend fun completeBareFallback() {
            if (wasDone) {
                app.repository.updateStatus(itemId, "done")
                AnalysisLog.log(appContext, TAG, "重新分析無結果 #$itemId，保留原有內容")
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        appContext,
                        localizedContext(appContext).getString(R.string.capture_reanalyze_failed_kept),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                if (notify) {
                    LiveUpdateManager.finish(appContext, itemId)
                } else {
                    LiveUpdateManager.dismissAnalyzing(appContext, itemId)
                }
            } else {
                val result = bareFallbackResult(item.rawText, ocrText, item.sourceLabel)
                completeAnalysis(appContext, app, itemId, ocrText, result, "none", notify)
            }
        }
        try {
            val cloudReady = CloudAnalyzer.isReady(appContext)
            val localReady = MediaPipeAnalyzer.isReady(appContext)
            if (wasDone && !cloudReady && !localReady) {
                app.repository.updateStatus(itemId, "done")
                LiveUpdateManager.dismissAnalyzing(appContext, itemId)
                AnalysisLog.log(appContext, TAG, "略過重新分析 #$itemId：尚未設定雲端 AI 或下載本地模型")
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        appContext,
                        localizedContext(appContext).getString(R.string.capture_reanalyze_no_engine),
                        Toast.LENGTH_LONG
                    ).show()
                }
                return
            }

            AnalysisLog.log(appContext, TAG, "開始分析 #$itemId（${item.title}，來源：${item.sourceLabel}）")

            if (ocrText.isBlank() && !item.screenshotPath.isNullOrBlank()) {
                val ocrBmp = ensureBitmap()
                if (ocrBmp != null) {
                    val localizedCtx = localizedContext(appContext)
                    LiveUpdateManager.showProgress(
                        appContext,
                        itemId,
                        localizedCtx.getString(R.string.notif_stage_ocr),
                        35,
                        localizedCtx.getString(R.string.notif_short_analyzing)
                    )
                    ocrText = OcrUtil.recognize(ocrBmp, appContext)
                }
            }

            // 分類完全動態：餵實際用過嘅分類樹；一個都冇就交俾 AI 自己作
            val categoryTree = app.repository.categoryTree()
            val cloudResult = if (cloudReady) {
                val localizedCtx = localizedContext(appContext)
                LiveUpdateManager.showProgress(
                    appContext,
                    itemId,
                    localizedCtx.getString(R.string.notif_stage_cloud_ai),
                    75,
                    localizedCtx.getString(R.string.notif_short_analyzing)
                )
                AnalysisLog.log(appContext, TAG, "使用雲端 AI 分析 #$itemId")
                CloudAnalyzer.analyze(
                    context = appContext,
                    rawText = item.rawText,
                    ocrText = ocrText,
                    sourceLabel = item.sourceLabel,
                    categoryTree = categoryTree,
                    imagePath = item.screenshotPath,
                    bitmapProvider = { ensureBitmap() }
                )
            } else {
                null
            }
            if (cloudResult != null) {
                completeAnalysis(appContext, app, itemId, ocrText, cloudResult, "cloud", notify)
            } else {
                if (cloudReady) {
                    AnalysisLog.log(appContext, TAG, "雲端 AI 無結果，改用本機模型 #$itemId")
                }
                // 只用本地模型（LiteRT-LM，可直接讀圖）；模型未下載／失敗就只留基本記錄
                val mpResult = if (MediaPipeAnalyzer.isReady(appContext)) {
                    val localizedCtx = localizedContext(appContext)
                    LiveUpdateManager.showProgress(
                        appContext,
                        itemId,
                        localizedCtx.getString(R.string.notif_stage_local_ai),
                        75,
                        localizedCtx.getString(R.string.notif_short_analyzing)
                    )
                    AnalysisLog.log(appContext, TAG, "使用本機模型分析 #$itemId")
                    val firstAttempt = MediaPipeAnalyzer.analyze(
                        appContext,
                        item.rawText,
                        ocrText,
                        item.sourceLabel,
                        categoryTree,
                        ensureBitmap(),
                        onBitmapEncoded = { recycleBitmap() }
                    )
                    if (firstAttempt != null) {
                        firstAttempt
                    } else {
                        currentCoroutineContext().ensureActive()
                        if (MediaPipeAnalyzer.isReady(appContext)) {
                            AnalysisLog.log(appContext, TAG, "本機模型無結果，重試一次 #$itemId")
                            MediaPipeAnalyzer.analyze(
                                appContext,
                                item.rawText,
                                ocrText,
                                item.sourceLabel,
                                categoryTree,
                                ensureBitmap(),
                                onBitmapEncoded = { recycleBitmap() }
                            )
                        } else {
                            null
                        }
                    }
                } else {
                    AnalysisLog.log(appContext, TAG, "本機模型未就緒，直接建立基本記錄 #$itemId")
                    null
                }
                if (mpResult != null) {
                    completeAnalysis(appContext, app, itemId, ocrText, mpResult, "mediapipe", notify)
                } else {
                    AnalysisLog.log(appContext, TAG, "本機模型無結果，改用基本記錄 #$itemId")
                    completeBareFallback()
                }
            }
        } catch (e: CancellationException) {
            // 被取消（例如前景服務停止）：收好通知之後照樣拋返出去
            throw e
        } catch (e: Exception) {
            // 分析出錯就只留基本記錄，唔好卡住 analyzing
            AnalysisLog.log(
                appContext, TAG,
                "分析出錯 #$itemId：${e.message ?: e.javaClass.simpleName}，改用基本記錄"
            )
            try {
                completeBareFallback()
            } catch (_: Exception) {
                LiveUpdateManager.finish(appContext, itemId)
            }
        } finally {
            recycleBitmap()
            markAnalysisFinished(itemId)
            // 任何離場路徑（包括取消）：只要未入庫（status 未變 "done"）就收起進度通知，避免孤兒通知
            withContext(NonCancellable) {
                // 手動加圖等非 Service 路徑亦要放走引擎；busy 時 unloadEngine 會自行跳過。
                if (unloadAfter) {
                    try {
                        MediaPipeAnalyzer.unloadEngine()
                    } catch (t: Throwable) {
                        AnalysisLog.log(appContext, TAG, "釋放本機引擎失敗：${t.message ?: t.javaClass.simpleName}")
                    }
                }
                try {
                    if (app.repository.getById(itemId)?.status != "done") {
                        LiveUpdateManager.finish(appContext, itemId)
                    }
                } catch (_: Exception) { /* 收通知失敗唔影響分析流程 */ }
            }
        }
    }

    /** 清理：超過 24 小時未撳分析嘅 pending 刪走；唔喺本進程運行中嘅 analyzing 即時恢復。 */
    suspend fun cleanupStale(context: Context) {
        val appContext = context.applicationContext
        val app = appContext as PigeonApp
        try {
            val now = System.currentTimeMillis()
            app.repository.stalePending(now - 24 * 3600 * 1000L).forEach { item ->
                if (isAnalysisActive(item.id) || AnalysisService.isActive(item.id)) return@forEach
                item.screenshotPath?.let { File(it).delete() }
                app.repository.delete(item)
                LiveUpdateManager.dismissPending(appContext, item.id)
            }
            recoverStuckAnalyzing(appContext)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 清理失敗（DB／分析器）唔可以經 lifecycleScope 無 handler 嘅 launch 拋出去 crash
            AnalysisLog.log(appContext, TAG, "cleanupStale 失敗：${e.message ?: e.javaClass.simpleName}")
        }
        if (!orphanCleanupDone) {
            orphanCleanupDone = true
            cleanupOrphanFiles(appContext)
        }
    }

    /**
     * 統一恢復入口：處理卡住的 analyzing 項目（cleanupStale 與 AnalysisService 共用，
     * 避免兩邊各自執行互相衝突）。只處理不在本進程運行中的項目；
     * 有分析痕跡就保留內容還原 done，截圖仍在或為純文字記憶就重新排隊，否則補基本記錄。
     */
    suspend fun recoverStuckAnalyzing(context: Context) {
        val appContext = context.applicationContext
        val app = appContext as PigeonApp
        app.repository.analyzing()
            .filterNot { isAnalysisActive(it.id) || AnalysisService.isActive(it.id) }
            .forEach { item ->
                // 首次分析未完成前的預設 category 為 "其他"，所以需先確認已有分析痕跡才直接還原 done。
                val hasExistingAnalysis = (item.title != "待分析" || item.analyzer != "none") &&
                    (item.summary.isNotBlank() || item.category != "待分類")
                if (hasExistingAnalysis) {
                    app.repository.updateStatus(item.id, "done")
                    LiveUpdateManager.finish(appContext, item.id)
                    AnalysisLog.log(appContext, TAG, "恢復中斷分析 #${item.id}：保留原有內容並還原 done")
                } else {
                    val shotFile = item.screenshotPath?.let { File(it) }
                    val canReanalyze = (shotFile != null && shotFile.isFile) ||
                        (item.screenshotPath == null && item.rawText.isNotBlank())
                    if (canReanalyze) {
                        // 預先標記避免退回 pending 後、服務接手前被新擷取或清理刪掉。
                        markAnalysisStarted(item.id)
                        try {
                            // 原子退回 pending：若期間已被其他入口處理（狀態已變），就不要重複排隊
                            if (app.repository.resetToPendingIfAnalyzing(item.id) != 1) return@forEach
                            try {
                                AnalysisService.start(appContext, item.id)
                                AnalysisLog.log(appContext, TAG, "恢復中斷分析 #${item.id}：重新排入分析服務")
                            } catch (e: Exception) {
                                val result = bareFallbackResult(item.rawText, item.ocrText, item.sourceLabel)
                                val mergedTags = TagCodec.mergeOnReanalysis(
                                    existingCsv = item.tagsCsv,
                                    newTags = result.tags,
                                    newCategory = result.category,
                                    newSubcategory = result.subcategory
                                )
                                app.repository.updateAnalysisResult(
                                    id = item.id,
                                    title = result.title,
                                    summary = result.summary,
                                    category = result.category,
                                    subcategory = result.subcategory,
                                    tagsCsv = mergedTags.joinToString(","),
                                    entitiesJson = JSONObject(result.entities).toString(),
                                    actionItemsCsv = ActionItemCodec.encodeFresh(result.actionItems),
                                    ocrText = item.ocrText,
                                    analyzer = "none",
                                    status = "done"
                                )
                                LiveUpdateManager.finish(appContext, item.id)
                                AnalysisLog.log(
                                    appContext, TAG,
                                    "恢復中斷分析 #${item.id}：服務啟動失敗（${e.message ?: e.javaClass.simpleName}），已補基本記錄"
                                )
                            }
                        } finally {
                            markAnalysisFinished(item.id)
                        }
                    } else {
                        val result = bareFallbackResult(item.rawText, item.ocrText, item.sourceLabel)
                        val mergedTags = TagCodec.mergeOnReanalysis(
                            existingCsv = item.tagsCsv,
                            newTags = result.tags,
                            newCategory = result.category,
                            newSubcategory = result.subcategory
                        )
                        val updated = app.repository.completeIfStillAnalyzing(
                            id = item.id,
                            title = result.title,
                            summary = result.summary,
                            category = result.category,
                            subcategory = result.subcategory,
                            tagsCsv = mergedTags.joinToString(","),
                            entitiesJson = JSONObject(result.entities).toString(),
                            actionItemsCsv = ActionItemCodec.encodeFresh(result.actionItems),
                            ocrText = item.ocrText,
                            analyzer = "none"
                        )
                        // 只有原子補完成功才收通知；正常分析已完成的項目不再覆寫。
                        if (updated == 1) {
                            LiveUpdateManager.finish(appContext, item.id)
                            val reason = if (item.screenshotPath != null) "截圖已遺失" else "無可分析內容"
                            AnalysisLog.log(appContext, TAG, "恢復中斷分析 #${item.id}：$reason，已補基本記錄")
                        }
                    }
                }
            }
    }

    /** 清理孤兒截圖檔、過期分享暫存檔及舊版模型檔（每個進程僅執行一次，失敗不拋出）。 */
    suspend fun cleanupOrphanFiles(context: Context): Unit = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val app = appContext as PigeonApp
        try {
            val now = System.currentTimeMillis()
            var deletedShots = 0
            var deletedCache = 0

            val shotsDir = File(appContext.filesDir, "screenshots")
            if (shotsDir.isDirectory) {
                val knownPaths = app.repository.allScreenshotPaths().toHashSet()
                val shotCutoff = now - 5 * 60 * 1000L
                shotsDir.listFiles()?.forEach { file ->
                    val modified = file.lastModified()
                    if (file.isFile &&
                        file.absolutePath !in knownPaths &&
                        modified > 0L &&
                        modified < shotCutoff &&
                        file.delete()
                    ) {
                        deletedShots++
                    }
                }
            }

            val cacheDir = appContext.cacheDir
            if (cacheDir.isDirectory) {
                val cacheCutoff = now - 3600 * 1000L
                cacheDir.listFiles()?.forEach { file ->
                    val modified = file.lastModified()
                    if (file.isFile &&
                        file.name.startsWith("shared_image_") &&
                        modified > 0L &&
                        modified < cacheCutoff &&
                        file.delete()
                    ) {
                        deletedCache++
                    }
                }
            }

            MediaPipeAnalyzer.deleteLegacyModels(appContext)

            if (deletedShots > 0 || deletedCache > 0) {
                AnalysisLog.log(
                    appContext, TAG,
                    "清理孤兒檔完成：截圖 $deletedShots 個、暫存 $deletedCache 個"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AnalysisLog.log(appContext, TAG, "cleanupOrphanFiles 失敗：${e.message ?: e.javaClass.simpleName}")
        }
    }

    private suspend fun completeAnalysis(
        context: Context,
        app: PigeonApp,
        itemId: Long,
        ocrText: String,
        result: AnalysisResult,
        analyzer: String,
        notify: Boolean
    ) {
        applyResult(app, itemId, ocrText, result, analyzer)
        AnalysisLog.log(
            context, TAG,
            "分析完成 #$itemId（${result.title}，分類：${result.category}，分析器：$analyzer）"
        )
        if (notify) {
            showCompletionNotification(context, app, itemId, result.category)
        } else {
            LiveUpdateManager.dismissAnalyzing(context, itemId)
        }
        runCatching { MemoryWidgetProvider.updateAll(context) }
    }

    /** 回傳 true = 已實際顯示取餐／取件碼通知。 */
    private fun maybeShowPickupCode(context: Context, item: MemoryItem): Boolean {
        val appContext = context.applicationContext
        if (!Prefs(appContext).pickupNotificationEnabled) {
            LiveUpdateManager.dismissPickupCode(appContext, item.id)
            return false
        }
        return try {
            val codes = codesOf(item.entitiesJson)
            if (codes.isEmpty()) return false
            val text = listOf(item.rawText, item.ocrText, item.title, item.summary).joinToString("\n")
            // 只認真正的取餐號／取件碼；普通訂單號碼（追蹤／付款用、無取餐指示）不顯示碼卡
            val mealLabel = listOf("取餐號", "取餐碼", "取餐編號").any { text.contains(it) }
            val pickupLabel = listOf("取件碼", "取件號", "取件編號").any { text.contains(it) }
            val counterHint = listOf("取餐櫃檯", "取餐處", "取餐口", "櫃檯領取", "到櫃檯領取")
                .any { text.contains(it) }
            fun isShortCode(code: String): Boolean {
                val trimmed = code.trim()
                return trimmed.length <= 7 && trimmed.any { it.isDigit() }
            }
            val explicitPickupLabel = mealLabel || pickupLabel
            val shortSceneHint = counterHint || text.contains("取件")
            val candidate = codes.firstOrNull { code ->
                explicitPickupLabel || (shortSceneHint && isShortCode(code))
            } ?: return false
            val kindRes = when {
                mealLabel || counterHint || text.contains("取餐") -> R.string.notif_pickup_kind_meal
                else -> R.string.notif_pickup_kind_package
            }
            val kind = localizedContext(appContext).getString(kindRes)
            LiveUpdateManager.showPickupCode(appContext, item.id, candidate, kind, item.sourceLabel)
        } catch (e: Exception) { false /* 顯示通知失敗不影響分析流程 */ }
    }

    /**
     * 分析完成後只出一張卡：有取餐／取件碼就出碼卡，「已存入」通知唔出（避免兩張卡疊住）；
     * 冇碼先出「已存入」（查看＋關閉）。
     */
    private suspend fun showCompletionNotification(
        context: Context, app: PigeonApp, itemId: Long, category: String
    ) {
        // 項目可能喺分析期間被新擷取或清理刪走，唔好為已不存在嘅列出了完成通知。
        val item = app.repository.getById(itemId) ?: return
        if (maybeShowPickupCode(context, item)) return
        LiveUpdateManager.showDone(context, itemId, category, item.title)
    }

    private suspend fun applyResult(
        app: PigeonApp, itemId: Long, ocrText: String,
        result: com.tommer.pigeonmemory.analysis.AnalysisResult, analyzer: String
    ) {
        app.database.withTransaction {
            val existingTagsCsv = app.repository.getById(itemId)?.tagsCsv.orEmpty()
            val mergedTags = TagCodec.mergeOnReanalysis(
                existingCsv = existingTagsCsv,
                newTags = result.tags,
                newCategory = result.category,
                newSubcategory = result.subcategory
            )
            app.repository.updateAnalysisResult(
                id = itemId,
                title = result.title,
                summary = result.summary,
                category = result.category,
                subcategory = result.subcategory,
                tagsCsv = mergedTags.joinToString(","),
                entitiesJson = JSONObject(result.entities).toString(),
                actionItemsCsv = ActionItemCodec.encodeFresh(result.actionItems),
                ocrText = ocrText,
                analyzer = analyzer,
                status = "done"
            )
        }
    }

    fun saveText(context: Context, text: String, sourceLabel: String) {
        val appContext = context.applicationContext
        val app = appContext as PigeonApp
        scope.launch {
            try {
                val itemId = app.repository.insert(
                    MemoryItem(
                        sourceLabel = sourceLabel,
                        rawText = text,
                        title = "待分析",
                        status = "pending",
                        analyzer = "none"
                    )
                )
                enqueueReanalysis(appContext, itemId)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        appContext,
                        localizedContext(appContext).getString(R.string.capture_added_analyzing),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 分析／入庫失敗不可傳至未捕獲例外處理器而導致崩潰
                AnalysisLog.log(appContext, TAG, "saveText 失敗：${e.message ?: e.javaClass.simpleName}")
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        appContext,
                        localizedContext(appContext).getString(R.string.capture_save_failed_retry),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    internal fun writeCaptureBitmap(context: Context, bitmap: Bitmap, prefix: String = "shot"): File {
        val dir = File(context.filesDir, "screenshots").apply { mkdirs() }
        val file = File(dir, "${prefix}_${UUID.randomUUID()}.jpg")
        try {
            FileOutputStream(file).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)) {
                    throw IllegalStateException("截圖編碼失敗")
                }
            }
            return file
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    private fun vibrate(context: Context) {
        try {
            val v = context.getSystemService(Vibrator::class.java)
            v?.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: Exception) { /* ignore */ }
    }
}
