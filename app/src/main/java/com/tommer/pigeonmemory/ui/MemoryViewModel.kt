package com.tommer.pigeonmemory.ui

import android.app.Application
import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.withContext
import com.tommer.pigeonmemory.analysis.CloudAnalyzer
import com.tommer.pigeonmemory.analysis.MediaPipeAnalyzer
import com.tommer.pigeonmemory.capture.AnalysisService
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.capture.LiveUpdateManager
import com.tommer.pigeonmemory.data.ActionItemCodec
import com.tommer.pigeonmemory.data.BackupException
import com.tommer.pigeonmemory.data.BackupManager
import com.tommer.pigeonmemory.data.MemoryItem
import com.tommer.pigeonmemory.data.MemoryListItem
import com.tommer.pigeonmemory.data.MemorySourceUri
import com.tommer.pigeonmemory.data.TagCodec
import com.tommer.pigeonmemory.util.AnalysisLog
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.localizedContext
import com.tommer.pigeonmemory.widget.MemoryWidgetProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class BackupOperation {
    EXPORTING,
    IMPORTING
}

data class IngestedOriginal(
    val id: Long,
    val uri: Uri
)

private data class VerifiedOriginalsCache(
    val refreshVersion: Int,
    val inputRows: Set<MemorySourceUri>,
    val validRows: Set<MemorySourceUri>,
    val result: List<IngestedOriginal>
)

private enum class MediaStoreCheck {
    EXISTS,
    MISSING,
    ERROR
}

private sealed interface BatchQueryResult {
    data class Found(val existingIds: Set<Long>) : BatchQueryResult
    object Missing : BatchQueryResult
    object Error : BatchQueryResult
}

private const val MEDIA_STORE_BATCH_SIZE = 500

private data class MemoryFilter(
    val category: String,
    val subcategory: String,
    val query: String,
    val appFilter: String
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MemoryViewModel(app: Application) : AndroidViewModel(app) {
    private val database = (app as PigeonApp).database
    private val repo = (app as PigeonApp).repository

    val query = MutableStateFlow("")
    val category = MutableStateFlow("全部")
    val subcategory = MutableStateFlow("全部")
    val appFilter = MutableStateFlow("全部")

    private val _isLoading = MutableStateFlow(true)
    /** 首次載入中（Flow 未有任何發射）為 true；首頁顯示進度圈而非空狀態。 */
    val isLoading: StateFlow<Boolean> = _isLoading

    /** 由首頁 SnackbarHost 顯示，避免詳情頁返回後訊息隨 host 一併銷毀。 */
    val homeMessage = MutableStateFlow<String?>(null)

    fun showHomeMessage(message: String) {
        homeMessage.value = message
    }

    fun consumeHomeMessage() {
        homeMessage.value = null
    }

    val items: StateFlow<List<MemoryListItem>> =
        combine(
            category,
            subcategory,
            query.debounce { if (it.isBlank()) 0L else 300L },
            appFilter
        ) { c, s, q, a ->
            MemoryFilter(c, s, q.trim(), a)
        }
            .distinctUntilChanged()
            .flatMapLatest { f ->
                val pinnedOnly = f.category == "最愛"
                repo.observeFiltered(
                    category = if (pinnedOnly) "全部" else f.category,
                    subcategory = f.subcategory,
                    query = f.query,
                    sourceLabel = f.appFilter,
                    pinnedOnly = pinnedOnly
                )
            }
            .onStart { _isLoading.value = true }
            .onEach { _isLoading.value = false }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 各大分類嘅記憶數量。 */
    val categoryCounts: StateFlow<Map<String, Int>> =
        repo.observeCategoryCounts()
            .map { rows -> rows.associate { it.category to it.cnt } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** 全部大分類→小分類對照（篩選面板切換分類唔使等查詢、唔會閃空狀態）。 */
    val subcategoriesByCategory: StateFlow<Map<String, List<String>>> =
        repo.observeCategoryPairs().map { pairs ->
            pairs.groupBy { it.category }
                .mapValues { (_, v) ->
                    v.map { it.subcategory }.filter { it.isNotBlank() }.distinct().sorted()
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** 首頁篩選用大分類（包含數量大於 0 的「待分類」）。 */
    val filterCategories: StateFlow<List<String>> =
        categoryCounts
            .map { counts -> counts.filterValues { it > 0 }.keys.toList() }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 現有分類（排除「待分類」，供詳情頁分類選擇器使用）。 */
    val categories: StateFlow<List<String>> =
        categoryCounts
            .map { counts -> counts.filterValues { it > 0 }.keys.filter { it != "待分類" } }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 用過嘅來源 App（唔包空字串）。 */
    val sourceApps: StateFlow<List<String>> =
        repo.observeSourceLabels()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 尚未排入分析的待分析截圖 ID（排除已在佇列或分析中的項目）。 */
    val pendingIds: StateFlow<List<Long>> =
        combine(
            repo.observePendingIds(),
            CaptureCoordinator.activeAnalysisIds
        ) { ids, activeIds ->
            ids.filterNot { it in activeIds || AnalysisService.isActive(it) }
        }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isArchiveLoading = MutableStateFlow(true)
    /** 封存列表首次載入中（Flow 未有任何發射）為 true；已封存頁顯示進度圈而非空狀態。 */
    val isArchiveLoading: StateFlow<Boolean> = _isArchiveLoading

    val archivedItems: StateFlow<List<MemoryListItem>> =
        repo.observeArchived()
            .onStart { _isArchiveLoading.value = true }
            .onEach { _isArchiveLoading.value = false }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _showOriginalCleanupPrompt = MutableStateFlow(Prefs(app).showOriginalCleanupPrompt)
    val showOriginalCleanupPrompt: StateFlow<Boolean> = _showOriginalCleanupPrompt

    fun setShowOriginalCleanupPrompt(enabled: Boolean) {
        Prefs(getApplication<Application>()).showOriginalCleanupPrompt = enabled
        _showOriginalCleanupPrompt.value = enabled
    }

    private val settingsOriginalsObserverCount = MutableStateFlow(0)

    fun attachSettingsOriginalsObserver() {
        settingsOriginalsObserverCount.update { it + 1 }
    }

    fun detachSettingsOriginalsObserver() {
        settingsOriginalsObserverCount.update { (it - 1).coerceAtLeast(0) }
    }

    private val originalsRefreshTrigger = MutableStateFlow(0)

    @Volatile
    private var verifiedOriginalsCache: VerifiedOriginalsCache? = null

    fun refreshIngestedOriginals() {
        if (!_showOriginalCleanupPrompt.value && settingsOriginalsObserverCount.value <= 0) return
        originalsRefreshTrigger.value += 1
    }

    /** 已入庫且仍存在於 MediaStore 的圖庫原圖清單。僅在開啟首頁原圖清理提示或設定頁顯示時查詢。 */
    val ingestedOriginals: StateFlow<List<IngestedOriginal>> =
        combine(_showOriginalCleanupPrompt, settingsOriginalsObserverCount) { promptEnabled, settingsCount ->
            promptEnabled || settingsCount > 0
        }
            .distinctUntilChanged()
            .flatMapLatest { enabled ->
                if (!enabled) {
                    verifiedOriginalsCache = null
                    flowOf(emptyList())
                } else {
                    combine(
                        repo.observeIngestedSourceUris().distinctUntilChanged(),
                        originalsRefreshTrigger
                    ) { rows, refreshVersion -> rows to refreshVersion }
                        .mapLatest { (rows, refreshVersion) ->
                            verifyIngestedOriginals(rows, refreshVersion)
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onOriginalsDeleted(ids: List<Long>) = viewModelScope.launch {
        if (ids.isNotEmpty()) {
            repo.clearSourceUris(ids)
        }
    }

    private suspend fun verifyIngestedOriginals(
        rows: List<MemorySourceUri>,
        refreshVersion: Int
    ): List<IngestedOriginal> {
        if (rows.isEmpty()) {
            verifiedOriginalsCache = null
            return emptyList()
        }
        val rowSet = rows.toSet()
        val cached = verifiedOriginalsCache
        if (cached != null &&
            cached.refreshVersion == refreshVersion &&
            (rowSet == cached.inputRows || rowSet == cached.validRows)
        ) {
            return cached.result
        }
        val context = getApplication<Application>()
        if (!hasPhotoPermission(context)) {
            verifiedOriginalsCache = null
            return emptyList()
        }
        return withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val parsedRows = ArrayList<Pair<MemorySourceUri, Uri?>>(rows.size)
            val batchedByCollection = LinkedHashMap<Uri, MutableMap<Long, MutableSet<String>>>()
            val fallbackUris = LinkedHashMap<String, Uri>()
            val checkCache = HashMap<String, MediaStoreCheck>()

            for (row in rows) {
                ensureActive()
                val uri = runCatching { Uri.parse(row.sourceUri) }.getOrNull()
                if (uri == null || !isDeletableMediaStoreUri(uri)) {
                    parsedRows += row to null
                    continue
                }
                parsedRows += row to uri
                val collectionAndId = extractCollectionAndId(uri)
                if (collectionAndId != null) {
                    val (collectionUri, mediaId) = collectionAndId
                    batchedByCollection
                        .getOrPut(collectionUri) { LinkedHashMap() }
                        .getOrPut(mediaId) { LinkedHashSet() }
                        .add(row.sourceUri)
                } else {
                    fallbackUris.putIfAbsent(row.sourceUri, uri)
                }
            }

            for ((collectionUri, idToRawUris) in batchedByCollection) {
                val ids = idToRawUris.keys.toList()
                for (chunk in ids.chunked(MEDIA_STORE_BATCH_SIZE)) {
                    ensureActive()
                    val chunkResult = queryMediaStoreBatch(resolver, collectionUri, chunk)
                    for (mediaId in chunk) {
                        val status = when (chunkResult) {
                            is BatchQueryResult.Found ->
                                if (mediaId in chunkResult.existingIds) MediaStoreCheck.EXISTS
                                else MediaStoreCheck.MISSING
                            BatchQueryResult.Missing -> MediaStoreCheck.MISSING
                            BatchQueryResult.Error -> MediaStoreCheck.ERROR
                        }
                        idToRawUris[mediaId]?.forEach { raw ->
                            checkCache[raw] = status
                        }
                    }
                }
            }

            for ((raw, uri) in fallbackUris) {
                ensureActive()
                checkCache[raw] = checkMediaStoreExists(resolver, uri)
            }

            val valid = mutableListOf<IngestedOriginal>()
            val validRows = HashSet<MemorySourceUri>(parsedRows.size)
            val staleIds = mutableListOf<Long>()
            for ((row, uri) in parsedRows) {
                if (uri == null) {
                    staleIds += row.id
                    continue
                }
                when (checkCache[row.sourceUri] ?: MediaStoreCheck.ERROR) {
                    MediaStoreCheck.EXISTS -> {
                        valid += IngestedOriginal(row.id, uri)
                        validRows += row
                    }
                    MediaStoreCheck.MISSING -> staleIds += row.id
                    MediaStoreCheck.ERROR -> Unit
                }
            }
            verifiedOriginalsCache = VerifiedOriginalsCache(
                refreshVersion = refreshVersion,
                inputRows = rowSet,
                validRows = validRows,
                result = valid.toList()
            )
            if (staleIds.isNotEmpty()) {
                staleIds.chunked(MEDIA_STORE_BATCH_SIZE).forEach { batch ->
                    repo.clearSourceUris(batch)
                }
            }
            valid
        }
    }

    private fun extractCollectionAndId(uri: Uri): Pair<Uri, Long>? {
        if (uri.query != null) return null
        val segments = uri.pathSegments
        if (segments.size < 2) return null
        val mediaId = segments.last().toLongOrNull() ?: return null
        val collectionUri = Uri.Builder()
            .scheme(uri.scheme)
            .authority(uri.authority)
            .apply {
                for (i in 0 until segments.size - 1) {
                    appendPath(segments[i])
                }
            }
            .build()
        return collectionUri to mediaId
    }

    private fun queryMediaStoreBatch(
        resolver: ContentResolver,
        collectionUri: Uri,
        ids: List<Long>
    ): BatchQueryResult {
        if (ids.isEmpty()) return BatchQueryResult.Found(emptySet())
        val placeholders = ids.joinToString(",") { "?" }
        val selection = "${MediaStore.MediaColumns._ID} IN ($placeholders)"
        val args = Array(ids.size) { ids[it].toString() }
        return try {
            val cursor = resolver.query(
                collectionUri,
                arrayOf(MediaStore.MediaColumns._ID),
                selection,
                args,
                null
            ) ?: return BatchQueryResult.Error
            val found = HashSet<Long>(ids.size)
            cursor.use { c ->
                while (c.moveToNext()) {
                    found += c.getLong(0)
                }
            }
            BatchQueryResult.Found(found)
        } catch (_: IllegalArgumentException) {
            BatchQueryResult.Error
        } catch (_: SecurityException) {
            BatchQueryResult.Error
        } catch (_: Exception) {
            BatchQueryResult.Error
        }
    }

    private fun isDeletableMediaStoreUri(uri: Uri): Boolean {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return false
        if (uri.authority != MediaStore.AUTHORITY) return false
        val firstSegment = uri.pathSegments.firstOrNull() ?: return false
        if (firstSegment.startsWith("picker", ignoreCase = true)) return false
        return true
    }

    private fun checkMediaStoreExists(resolver: ContentResolver, uri: Uri): MediaStoreCheck {
        return try {
            val exists = resolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns._ID),
                null,
                null,
                null
            )?.use { cursor -> cursor.moveToFirst() } == true
            if (exists) MediaStoreCheck.EXISTS else MediaStoreCheck.MISSING
        } catch (_: IllegalArgumentException) {
            MediaStoreCheck.MISSING
        } catch (_: SecurityException) {
            MediaStoreCheck.ERROR
        } catch (_: Exception) {
            MediaStoreCheck.ERROR
        }
    }

    fun observeItem(id: Long): Flow<MemoryItem?> = repo.observeById(id)

    fun delete(item: MemoryItem) = deleteAll(listOf(item.id))

    fun deleteAll(ids: List<Long>) = viewModelScope.launch {
        if (ids.isEmpty()) return@launch
        val context = getApplication<Application>()
        val paths = repo.screenshotPathsByIds(ids).filter { it.isNotBlank() }.distinct()
        val pickupOwner = Prefs(context).pickupNotificationItemId
        if (pickupOwner < 0L) {
            LiveUpdateManager.dismissPickupCode(context, ids.first())
        } else if (pickupOwner in ids) {
            LiveUpdateManager.dismissPickupCode(context, pickupOwner)
        }
        ids.forEach { id ->
            LiveUpdateManager.finish(context, id)
        }
        repo.deleteByIds(ids)
        runCatching { MemoryWidgetProvider.updateAll(context) }
        if (paths.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                val stillReferenced = repo.existingScreenshotPaths(paths)
                paths.forEach { path ->
                    if (path !in stillReferenced) {
                        runCatching { File(path).delete() }
                    }
                }
            }
        }
    }

    fun setPinnedAll(ids: List<Long>, pinned: Boolean) = viewModelScope.launch {
        if (ids.isEmpty()) return@launch
        repo.setPinnedByIds(ids, pinned)
    }

    fun setArchived(id: Long, archived: Boolean) = viewModelScope.launch {
        repo.setArchived(id, archived)
        runCatching { MemoryWidgetProvider.updateAll(getApplication()) }
    }

    fun setArchivedAll(ids: List<Long>, archived: Boolean) = viewModelScope.launch {
        if (ids.isNotEmpty()) {
            repo.setArchivedByIds(ids, archived)
            runCatching { MemoryWidgetProvider.updateAll(getApplication()) }
        }
    }

    fun togglePin(item: MemoryItem) = viewModelScope.launch {
        repo.updatePinned(item.id, !item.pinned)
    }

    fun updateCategory(itemId: Long, newCategory: String, newSubcategory: String) =
        viewModelScope.launch {
            repo.updateCategory(itemId, newCategory, newSubcategory)
            runCatching { MemoryWidgetProvider.updateAll(getApplication()) }
        }

    fun updateNote(itemId: Long, note: String) = viewModelScope.launch {
        repo.updateNote(itemId, note.trim())
    }

    private val tagsMutex = Mutex()

    fun addTag(itemId: Long, rawTag: String) = viewModelScope.launch {
        val clean = TagCodec.sanitize(rawTag)
        if (clean.isEmpty()) return@launch
        tagsMutex.withLock {
            database.withTransaction {
                val dao = database.dao()
                val current = dao.getById(itemId) ?: return@withTransaction
                val updatedCsv = TagCodec.add(current.tagsCsv, clean)
                if (updatedCsv != current.tagsCsv) {
                    dao.updateTags(itemId, updatedCsv)
                }
            }
        }
    }

    fun removeTag(itemId: Long, tag: String) = viewModelScope.launch {
        if (tag.isBlank()) return@launch
        tagsMutex.withLock {
            database.withTransaction {
                val dao = database.dao()
                val current = dao.getById(itemId) ?: return@withTransaction
                val updatedCsv = TagCodec.remove(current.tagsCsv, tag)
                if (updatedCsv != current.tagsCsv) {
                    dao.updateTags(itemId, updatedCsv)
                }
            }
        }
    }

    private val actionItemToggleMutex = Mutex()

    fun toggleActionItem(itemId: Long, index: Int) = viewModelScope.launch {
        actionItemToggleMutex.withLock {
            database.withTransaction {
                val dao = database.dao()
                val current = dao.getById(itemId) ?: return@withTransaction
                val updatedCsv = ActionItemCodec.toggleAt(current.actionItemsCsv, index)
                if (updatedCsv != current.actionItemsCsv) {
                    dao.updateActionItems(itemId, updatedCsv)
                }
            }
        }
    }

    fun analyzePending(ids: List<Long>) {
        if (ids.isEmpty()) return
        val context = getApplication<Application>()
        ids.forEach { id ->
            if (!CaptureCoordinator.isAnalysisActive(id) && !AnalysisService.isActive(id)) {
                CaptureCoordinator.enqueuePendingAnalysis(context, id)
            }
        }
    }

    fun dismissPending(ids: List<Long>) = viewModelScope.launch {
        if (ids.isEmpty()) return@launch
        val context = getApplication<Application>()
        withContext(Dispatchers.IO) {
            val deletable = ids.mapNotNull { id ->
                if (CaptureCoordinator.isAnalysisActive(id) || AnalysisService.isActive(id)) {
                    return@mapNotNull null
                }
                val item = repo.getById(id) ?: return@mapNotNull null
                if (item.status != "pending") return@mapNotNull null
                item
            }
            if (deletable.isEmpty()) return@withContext
            val deletableIds = deletable.map { it.id }
            val paths = deletable.mapNotNull { it.screenshotPath }.filter { it.isNotBlank() }.distinct()
            deletableIds.forEach { id ->
                LiveUpdateManager.dismissPending(context, id)
            }
            repo.deletePendingByIds(deletableIds)
            if (paths.isNotEmpty()) {
                val stillReferenced = repo.existingScreenshotPaths(paths)
                paths.forEach { path ->
                    if (path !in stillReferenced) {
                        runCatching { File(path).delete() }
                    }
                }
            }
        }
    }

    suspend fun isAnalysisEngineReady(): Boolean = withContext(Dispatchers.IO) {
        val context = getApplication<Application>()
        CloudAnalyzer.isReady(context) || MediaPipeAnalyzer.isReady(context)
    }

    fun reanalyze(item: MemoryItem, silent: Boolean = false): Boolean {
        val alreadyActive = CaptureCoordinator.isAnalysisActive(item.id) ||
            AnalysisService.isActive(item.id)
        if (alreadyActive) return false
        CaptureCoordinator.enqueueReanalysis(getApplication<Application>(), item.id, notify = !silent)
        return true
    }

    private val _savingGalleryPaths = MutableStateFlow<Set<String>>(emptySet())
    val savingGalleryPaths: StateFlow<Set<String>> = _savingGalleryPaths

    private val _backupOperation = MutableStateFlow<BackupOperation?>(null)
    val backupOperation: StateFlow<BackupOperation?> = _backupOperation

    /** 將非 pending 記憶與 App 私有截圖打包為 ZIP 寫入使用者透過 SAF 指定的檔案；於 viewModelScope 執行，離開設定頁不中斷。 */
    fun exportBackup(uri: Uri) {
        if (!_backupOperation.compareAndSet(null, BackupOperation.EXPORTING)) return
        val appContext = getApplication<Application>().applicationContext
        viewModelScope.launch {
            try {
                val result = BackupManager.exportToUri(appContext, database, uri)
                val localizedCtx = localizedContext(appContext)
                withContext(Dispatchers.Main.immediate) {
                    Toast.makeText(
                        appContext,
                        localizedCtx.resources.getQuantityString(
                            R.plurals.backup_export_success,
                            result.itemCount,
                            result.itemCount
                        ),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                AnalysisLog.log(appContext, "Backup", "匯出失敗：${e.message}")
                val localizedCtx = localizedContext(appContext)
                val toastMessage = e.userMessage(localizedCtx)
                    .ifBlank { localizedCtx.getString(R.string.backup_export_failed) }
                withContext(Dispatchers.Main.immediate) {
                    Toast.makeText(
                        appContext,
                        toastMessage,
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                AnalysisLog.log(appContext, "Backup", "匯出失敗：${e.message ?: e.javaClass.simpleName}")
                val localizedCtx = localizedContext(appContext)
                withContext(Dispatchers.Main.immediate) {
                    Toast.makeText(
                        appContext,
                        localizedCtx.getString(R.string.backup_export_failed_retry),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } finally {
                _backupOperation.value = null
            }
        }
    }

    /** 從使用者透過 SAF 選取的 ZIP 備份檔驗證並合併還原記憶與截圖；於 viewModelScope 執行，離開設定頁不中斷。 */
    fun importBackup(uri: Uri) {
        if (!_backupOperation.compareAndSet(null, BackupOperation.IMPORTING)) return
        val appContext = getApplication<Application>().applicationContext
        viewModelScope.launch {
            try {
                val result = BackupManager.importFromUri(appContext, database, uri)
                runCatching { MemoryWidgetProvider.updateAll(appContext) }
                val localizedCtx = localizedContext(appContext)
                withContext(Dispatchers.Main.immediate) {
                    Toast.makeText(
                        appContext,
                        localizedCtx.getString(
                            R.string.backup_import_success,
                            result.importedCount,
                            result.skippedCount
                        ),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                AnalysisLog.log(appContext, "Backup", "匯入失敗：${e.message}")
                val localizedCtx = localizedContext(appContext)
                val toastMessage = e.userMessage(localizedCtx)
                    .ifBlank { localizedCtx.getString(R.string.backup_import_invalid_format) }
                withContext(Dispatchers.Main.immediate) {
                    Toast.makeText(
                        appContext,
                        toastMessage,
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                AnalysisLog.log(appContext, "Backup", "匯入失敗：${e.message ?: e.javaClass.simpleName}")
                val localizedCtx = localizedContext(appContext)
                withContext(Dispatchers.Main.immediate) {
                    Toast.makeText(
                        appContext,
                        localizedCtx.getString(R.string.backup_import_failed_check_file),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } finally {
                _backupOperation.value = null
            }
        }
    }

    /** 將 App 私有截圖副本存回圖庫（Pictures/Screenshots）；於 viewModelScope 執行，返回上頁不中斷。 */
    fun saveScreenshotToGallery(path: String) {
        if (path.isBlank()) return
        var added = false
        _savingGalleryPaths.update { current ->
            if (path in current) {
                added = false
                current
            } else {
                added = true
                current + path
            }
        }
        if (!added) return
        val appContext = getApplication<Application>().applicationContext
        viewModelScope.launch {
            try {
                val success = withContext(Dispatchers.IO) {
                    var pendingUri: Uri? = null
                    try {
                        val file = File(path)
                        val isPng = file.extension.equals("png", ignoreCase = true)
                        val extension = if (isPng) "png" else "jpg"
                        val values = ContentValues().apply {
                            put(
                                MediaStore.Images.Media.DISPLAY_NAME,
                                "pigeon_${System.currentTimeMillis()}.$extension"
                            )
                            put(
                                MediaStore.Images.Media.MIME_TYPE,
                                if (isPng) "image/png" else "image/jpeg"
                            )
                            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Screenshots")
                            put(MediaStore.Images.Media.IS_PENDING, 1)
                        }
                        val uri = appContext.contentResolver.insert(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            values
                        ) ?: throw IOException("Cannot create MediaStore entry")
                        pendingUri = uri
                        val output = appContext.contentResolver.openOutputStream(uri)
                            ?: throw IOException("Cannot open output stream")
                        output.use { out ->
                            file.inputStream().use { input -> input.copyTo(out) }
                        }
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        appContext.contentResolver.update(uri, values, null, null)
                        pendingUri = null
                        true
                    } catch (e: CancellationException) {
                        pendingUri?.let { uri ->
                            withContext(NonCancellable) {
                                runCatching { appContext.contentResolver.delete(uri, null, null) }
                            }
                        }
                        throw e
                    } catch (e: Exception) {
                        pendingUri?.let { uri ->
                            runCatching { appContext.contentResolver.delete(uri, null, null) }
                        }
                        false
                    }
                }
                val localizedCtx = localizedContext(appContext)
                withContext(Dispatchers.Main.immediate) {
                    Toast.makeText(
                        appContext,
                        localizedCtx.getString(
                            if (success) R.string.detail_save_to_gallery_success
                            else R.string.detail_save_to_gallery_failed
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } finally {
                _savingGalleryPaths.update { it - path }
            }
        }
    }
}
