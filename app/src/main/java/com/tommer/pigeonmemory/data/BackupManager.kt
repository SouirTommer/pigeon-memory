package com.tommer.pigeonmemory.data

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.room.withTransaction
import com.tommer.pigeonmemory.BuildConfig
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.util.AnalysisLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ExportResult(
    val itemCount: Int,
    val screenshotCount: Int
)

data class ImportResult(
    val importedCount: Int,
    val skippedCount: Int,
    val restoredScreenshotCount: Int
)

class BackupException(
    message: String,
    cause: Throwable? = null,
    @StringRes val messageRes: Int? = null,
    val formatArgs: List<Any> = emptyList()
) : IOException(message, cause) {
    fun userMessage(context: Context): String {
        val resId = messageRes ?: return message.orEmpty()
        return if (formatArgs.isEmpty()) {
            context.getString(resId)
        } else {
            context.getString(resId, *formatArgs.toTypedArray())
        }
    }
}

internal data class BackupMemoryEntry(
    val id: Long,
    val createdAt: Long,
    val sourcePackage: String,
    val sourceLabel: String,
    val screenshotFile: String?,
    val rawText: String,
    val ocrText: String,
    val title: String,
    val summary: String,
    val category: String,
    val subcategory: String,
    val tagsCsv: String,
    val entitiesJson: String,
    val actionItemsCsv: String,
    val status: String,
    val analyzer: String,
    val pinned: Boolean,
    val note: String,
    val archived: Boolean
)

internal data class StagedBackup(
    val entries: List<BackupMemoryEntry>,
    val stagedScreenshots: Map<String, File>
)

internal data class PlannedInsert(
    val entry: BackupMemoryEntry,
    val preferredId: Long
)

internal data class MergePlan(
    val toInsert: List<PlannedInsert>,
    val skippedCount: Int
)

/**
 * 本機備份與還原（ZIP）：
 * - 匯出：`memories.json`（所有非 pending 記憶）與 `screenshots/<filename>`（App 私有截圖副本）；
 *   不包含 API Key、偏好設定、日誌與本地模型檔。
 * - 匯入：先於快取目錄解壓並完整驗證（含 zip-slip 防護與容量上限），再於 Room 交易內合併寫入；
 *   已存在相同 ID 或相同 createdAt + title 的項目一律略過，絕不覆蓋既有資料。
 */
object BackupManager {
    private const val TAG = "Backup"
    const val FORMAT_ID = "pigeon-memory-backup"
    const val CURRENT_VERSION = 1
    const val MANIFEST_ENTRY = "memories.json"
    const val SCREENSHOTS_DIR_PREFIX = "screenshots/"
    private const val SCREENSHOTS_DIR_NAME = "screenshots"
    private const val STAGE_DIR_PREFIX = "backup_import_"

    internal const val MAX_ZIP_ENTRIES = 10_000
    internal const val MAX_JSON_BYTES = 20L * 1024 * 1024
    internal const val MAX_SINGLE_SCREENSHOT_BYTES = 25L * 1024 * 1024
    internal const val MAX_TOTAL_UNCOMPRESSED_BYTES = 1_500L * 1024 * 1024
    internal const val MAX_ITEM_COUNT = 50_000
    internal const val MAX_PRESERVED_ID = 0x0FFF_FFFFL

    private const val IO_BUFFER_SIZE = 8192
    private val ALLOWED_IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
    private val backupMutex = Mutex()

    fun suggestedBackupFilename(nowMillis: Long = System.currentTimeMillis()): String {
        val date = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMillis))
        return "pigeon-memory-backup-$date.zip"
    }

    suspend fun exportToUri(
        context: Context,
        database: MemoryDatabase,
        targetUri: Uri
    ): ExportResult = withContext(Dispatchers.IO) {
        backupMutex.withLock {
            val appContext = context.applicationContext
            val items = database.dao().getAllNonPending()
            val screenshotsDirCanonical = File(appContext.filesDir, SCREENSHOTS_DIR_NAME).canonicalFile

            val usedZipNames = HashSet<String>()
            val canonicalPathToZipName = HashMap<String, String>()
            val filesToPack = mutableListOf<Pair<String, File>>()
            val screenshotFileByIndex = HashMap<Int, String>()

            items.forEachIndexed { index, item ->
                coroutineContext.ensureActive()
                val rawPath = item.screenshotPath
                if (rawPath.isNullOrBlank()) return@forEachIndexed
                val canonicalFile = runCatching { File(rawPath).canonicalFile }.getOrNull()
                    ?: return@forEachIndexed
                if (!isInsideDir(screenshotsDirCanonical, canonicalFile)) return@forEachIndexed
                if (!canonicalFile.isFile || !canonicalFile.canRead()) return@forEachIndexed

                val existingZipName = canonicalPathToZipName[canonicalFile.path]
                val zipName = if (existingZipName != null) {
                    existingZipName
                } else {
                    val allocated = allocateExportScreenshotName(
                        originalName = canonicalFile.name,
                        usedNames = usedZipNames,
                        fallbackStem = "shot_${item.id}"
                    )
                    canonicalPathToZipName[canonicalFile.path] = allocated
                    filesToPack += allocated to canonicalFile
                    allocated
                }
                screenshotFileByIndex[index] = zipName
            }

            val manifestJson = buildManifestJson(
                items = items,
                screenshotFileByItemIndex = screenshotFileByIndex,
                exportedAt = System.currentTimeMillis(),
                appVersion = BuildConfig.VERSION_NAME
            )
            val manifestBytes = manifestJson.toByteArray(StandardCharsets.UTF_8)

            var packedScreenshots = 0
            try {
                openOutputStreamForWrite(appContext, targetUri).use { rawOut ->
                    ZipOutputStream(BufferedOutputStream(rawOut, IO_BUFFER_SIZE)).use { zos ->
                        zos.setLevel(Deflater.DEFAULT_COMPRESSION)
                        zos.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                        zos.write(manifestBytes)
                        zos.closeEntry()

                        zos.setLevel(Deflater.NO_COMPRESSION)
                        val buffer = ByteArray(IO_BUFFER_SIZE)
                        for ((zipName, sourceFile) in filesToPack) {
                            coroutineContext.ensureActive()
                            val input = try {
                                sourceFile.inputStream()
                            } catch (_: FileNotFoundException) {
                                continue
                            }
                            input.use { stream ->
                                zos.putNextEntry(ZipEntry("$SCREENSHOTS_DIR_PREFIX$zipName"))
                                while (true) {
                                    coroutineContext.ensureActive()
                                    val read = stream.read(buffer)
                                    if (read < 0) break
                                    zos.write(buffer, 0, read)
                                }
                                zos.closeEntry()
                                packedScreenshots++
                            }
                        }
                        zos.finish()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                throw e
            } catch (e: SecurityException) {
                throw BackupException("無權限寫入所選檔案", e, R.string.backup_error_no_write_permission)
            } catch (e: IOException) {
                throw BackupException(
                    "寫入備份檔案失敗，請確認儲存空間是否足夠",
                    e,
                    R.string.backup_error_write_failed_storage
                )
            }

            AnalysisLog.log(
                appContext,
                TAG,
                "匯出備份完成：${items.size} 則記憶、$packedScreenshots 張截圖"
            )
            ExportResult(itemCount = items.size, screenshotCount = packedScreenshots)
        }
    }

    suspend fun importFromUri(
        context: Context,
        database: MemoryDatabase,
        sourceUri: Uri
    ): ImportResult = withContext(Dispatchers.IO) {
        val activeContext = coroutineContext
        backupMutex.withLock {
            val appContext = context.applicationContext
            cleanupStaleStageDirs(appContext.cacheDir)
            val stageRoot = File(appContext.cacheDir, "$STAGE_DIR_PREFIX${UUID.randomUUID()}")
            try {
                val staged = try {
                    val input = try {
                        appContext.contentResolver.openInputStream(sourceUri)
                    } catch (e: SecurityException) {
                        throw BackupException("無權限讀取所選檔案", e, R.string.backup_error_no_read_permission)
                    } catch (e: FileNotFoundException) {
                        throw BackupException("找不到所選備份檔案", e, R.string.backup_error_file_not_found)
                    } ?: throw BackupException("無法讀取所選檔案", messageRes = R.string.backup_error_cannot_read_file)

                    input.use { stream ->
                        extractAndValidateZip(
                            inputStream = stream,
                            stageRoot = stageRoot,
                            onCheckActive = { activeContext.ensureActive() }
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: BackupException) {
                    throw e
                } catch (e: IOException) {
                    throw BackupException(
                        "讀取備份檔案失敗，請確認檔案是否完整",
                        e,
                        R.string.backup_error_read_failed
                    )
                }

                val screenshotsDir = File(appContext.filesDir, SCREENSHOTS_DIR_NAME).apply { mkdirs() }
                val screenshotsDirCanonical = screenshotsDir.canonicalFile
                val createdScreenshotFiles = mutableListOf<File>()

                val result = try {
                    database.withTransaction {
                        val dao = database.dao()
                        val existingKeys = dao.allExistingKeys()
                        val plan = planMergeActions(staged.entries, existingKeys)

                        val restoredPathByBackupName = HashMap<String, String>()
                        var importedCount = 0
                        var restoredScreenshotCount = 0

                        for (planned in plan.toInsert) {
                            coroutineContext.ensureActive()
                            val entry = planned.entry

                            val restoredPath = entry.screenshotFile?.let { backupName ->
                                restoredPathByBackupName[backupName] ?: run {
                                    val stagedFile = staged.stagedScreenshots[backupName]
                                    if (stagedFile != null && stagedFile.isFile) {
                                        val dest = allocateImportScreenshotFile(
                                            screenshotsDirCanonical = screenshotsDirCanonical,
                                            requestedName = backupName
                                        )
                                        moveOrCopyFile(stagedFile, dest)
                                        createdScreenshotFiles += dest
                                        restoredScreenshotCount++
                                        restoredPathByBackupName[backupName] = dest.absolutePath
                                        dest.absolutePath
                                    } else {
                                        null
                                    }
                                }
                            }

                            // 不還原原裝置 MediaStore sourceUri，避免跨裝置對應到圖庫中無關相片。
                            // 還原後狀態一律設為 done，避免進入卡住的 analyzing 或隱藏的 pending。
                            val itemToInsert = MemoryItem(
                                id = planned.preferredId,
                                createdAt = entry.createdAt,
                                sourcePackage = entry.sourcePackage,
                                sourceLabel = entry.sourceLabel,
                                screenshotPath = restoredPath,
                                rawText = entry.rawText,
                                ocrText = entry.ocrText,
                                title = entry.title,
                                summary = entry.summary,
                                category = entry.category,
                                subcategory = entry.subcategory,
                                tagsCsv = entry.tagsCsv,
                                entitiesJson = entry.entitiesJson,
                                actionItemsCsv = entry.actionItemsCsv,
                                status = "done",
                                analyzer = entry.analyzer,
                                pinned = entry.pinned,
                                sourceUri = null,
                                note = entry.note,
                                archived = entry.archived
                            )

                            var insertedId = dao.insertIgnore(itemToInsert)
                            if (insertedId <= 0L && planned.preferredId != 0L) {
                                // 若原 ID 發生非預期衝突，改由 Room 自動指派新 ID，絕不覆蓋既有項目。
                                insertedId = dao.insertIgnore(itemToInsert.copy(id = 0L))
                            }
                            if (insertedId <= 0L) {
                                throw BackupException("寫入記憶資料失敗", messageRes = R.string.backup_error_insert_failed)
                            }
                            importedCount++
                        }

                        ImportResult(
                            importedCount = importedCount,
                            skippedCount = plan.skippedCount,
                            restoredScreenshotCount = restoredScreenshotCount
                        )
                    }
                } catch (t: Throwable) {
                    createdScreenshotFiles.forEach { file ->
                        runCatching { file.delete() }
                    }
                    throw t
                }

                AnalysisLog.log(
                    appContext,
                    TAG,
                    "匯入備份完成：匯入 ${result.importedCount} 則、略過 ${result.skippedCount} 則、還原 ${result.restoredScreenshotCount} 張截圖"
                )
                result
            } finally {
                runCatching { stageRoot.deleteRecursively() }
            }
        }
    }

    internal fun buildManifestJson(
        items: List<MemoryItem>,
        screenshotFileByItemIndex: Map<Int, String>,
        exportedAt: Long = System.currentTimeMillis(),
        appVersion: String = ""
    ): String {
        val itemsArray = JSONArray()
        items.forEachIndexed { index, item ->
            val screenshotFile = screenshotFileByItemIndex[index]
            itemsArray.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("createdAt", item.createdAt)
                    put("sourcePackage", item.sourcePackage)
                    put("sourceLabel", item.sourceLabel)
                    put("screenshotFile", screenshotFile ?: JSONObject.NULL)
                    put("rawText", item.rawText)
                    put("ocrText", item.ocrText)
                    put("title", item.title)
                    put("summary", item.summary)
                    put("category", item.category)
                    put("subcategory", item.subcategory)
                    put("tagsCsv", item.tagsCsv)
                    put("entitiesJson", item.entitiesJson)
                    put("actionItemsCsv", item.actionItemsCsv)
                    put("status", item.status)
                    put("analyzer", item.analyzer)
                    put("pinned", item.pinned)
                    put("note", item.note)
                    put("archived", item.archived)
                }
            )
        }
        val root = JSONObject().apply {
            put("format", FORMAT_ID)
            put("version", CURRENT_VERSION)
            put("exportedAt", exportedAt)
            if (appVersion.isNotEmpty()) {
                put("appVersion", appVersion)
            }
            put("itemCount", items.size)
            put("items", itemsArray)
        }
        return root.toString()
    }

    internal fun parseManifestJson(jsonText: String): List<BackupMemoryEntry> {
        val root = try {
            JSONObject(jsonText)
        } catch (e: JSONException) {
            throw BackupException("備份檔案格式不正確：JSON 解析失敗", e, R.string.backup_error_invalid_json)
        }

        val format = root.optStringStrict("format")
        if (format != FORMAT_ID) {
            throw BackupException("無效的備份檔案：格式不符", messageRes = R.string.backup_error_invalid_format)
        }

        val version = when (val rawVersion = root.opt("version")) {
            is Int -> rawVersion
            is Long -> if (rawVersion in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) rawVersion.toInt() else -1
            else -> -1
        }
        if (version <= 0) {
            throw BackupException("無效的備份檔案：缺少或無效的版本號", messageRes = R.string.backup_error_invalid_version)
        }
        if (version > CURRENT_VERSION) {
            throw BackupException(
                "不支援此備份版本（v$version），請先更新應用程式",
                messageRes = R.string.backup_error_unsupported_version,
                formatArgs = listOf(version)
            )
        }

        val itemsArray = root.optJSONArray("items")
            ?: throw BackupException("無效的備份檔案：缺少記憶清單", messageRes = R.string.backup_error_missing_items)
        if (itemsArray.length() > MAX_ITEM_COUNT) {
            throw BackupException("備份檔案項目過多，無法匯入", messageRes = R.string.backup_error_too_many_items)
        }

        val result = ArrayList<BackupMemoryEntry>(itemsArray.length())
        for (i in 0 until itemsArray.length()) {
            val obj = itemsArray.optJSONObject(i)
                ?: throw BackupException(
                    "備份資料損毀：第 ${i + 1} 筆記憶格式錯誤",
                    messageRes = R.string.backup_error_corrupt_item,
                    formatArgs = listOf(i + 1)
                )

            val rawId = obj.optLongStrict("id", 0L)
            val id = if (rawId > 0L) rawId else 0L
            val createdAt = obj.requireLongStrict("createdAt")
            if (createdAt < 0L) {
                throw BackupException(
                    "備份資料損毀：第 ${i + 1} 筆建立時間無效",
                    messageRes = R.string.backup_error_corrupt_created_at,
                    formatArgs = listOf(i + 1)
                )
            }

            val rawScreenshot = obj.optStringStrict("screenshotFile")?.takeIf { it.isNotBlank() }
            if (rawScreenshot != null && !isSafeSingleFilename(rawScreenshot)) {
                throw BackupException(
                    "備份檔案包含無效的截圖檔名",
                    messageRes = R.string.backup_error_invalid_screenshot_name
                )
            }

            val rawEntities = obj.optStringOrDefault("entitiesJson", "{}")
            val safeEntities = if (rawEntities.isBlank()) {
                "{}"
            } else {
                try {
                    JSONObject(rawEntities)
                    rawEntities
                } catch (_: JSONException) {
                    "{}"
                }
            }

            result += BackupMemoryEntry(
                id = id,
                createdAt = createdAt,
                sourcePackage = obj.optStringOrDefault("sourcePackage", ""),
                sourceLabel = obj.optStringOrDefault("sourceLabel", ""),
                screenshotFile = rawScreenshot,
                rawText = obj.optStringOrDefault("rawText", ""),
                ocrText = obj.optStringOrDefault("ocrText", ""),
                title = obj.optStringOrDefault("title", "未命名記憶"),
                summary = obj.optStringOrDefault("summary", ""),
                category = obj.optStringOrDefault("category", "其他"),
                subcategory = obj.optStringOrDefault("subcategory", ""),
                tagsCsv = obj.optStringOrDefault("tagsCsv", ""),
                entitiesJson = safeEntities,
                actionItemsCsv = obj.optStringOrDefault("actionItemsCsv", ""),
                status = obj.optStringOrDefault("status", "done"),
                analyzer = obj.optStringOrDefault("analyzer", "none"),
                pinned = obj.optBooleanStrict("pinned", false),
                note = obj.optStringOrDefault("note", ""),
                archived = obj.optBooleanStrict("archived", false)
            )
        }
        return result
    }

    internal fun extractAndValidateZip(
        inputStream: InputStream,
        stageRoot: File,
        maxEntries: Int = MAX_ZIP_ENTRIES,
        maxJsonBytes: Long = MAX_JSON_BYTES,
        maxSingleScreenshotBytes: Long = MAX_SINGLE_SCREENSHOT_BYTES,
        maxTotalBytes: Long = MAX_TOTAL_UNCOMPRESSED_BYTES,
        onCheckActive: () -> Unit = {}
    ): StagedBackup {
        if (!stageRoot.exists() && !stageRoot.mkdirs()) {
            throw BackupException("無法建立暫存目錄", messageRes = R.string.backup_error_create_temp_dir)
        }
        val stageRootCanonical = stageRoot.canonicalFile
        val stageScreenshotsDir = File(stageRootCanonical, SCREENSHOTS_DIR_NAME)
        if (!stageScreenshotsDir.exists() && !stageScreenshotsDir.mkdirs()) {
            throw BackupException(
                "無法建立截圖暫存目錄",
                messageRes = R.string.backup_error_create_screenshot_temp_dir
            )
        }
        val stageScreenshotsCanonical = stageScreenshotsDir.canonicalFile

        var manifestBytes: ByteArray? = null
        val stagedScreenshots = LinkedHashMap<String, File>()
        var entryCount = 0
        var totalBytes = 0L

        try {
            ZipInputStream(BufferedInputStream(inputStream, IO_BUFFER_SIZE)).use { zis ->
                while (true) {
                    onCheckActive()
                    val entry = zis.nextEntry ?: break
                    entryCount++
                    if (entryCount > maxEntries) {
                        throw BackupException(
                            "備份檔案項目過多，已中止匯入",
                            messageRes = R.string.backup_error_too_many_entries
                        )
                    }

                    val name = entry.name
                    validateZipEntryPath(stageRootCanonical, name)

                    if (entry.isDirectory) {
                        zis.closeEntry()
                        continue
                    }

                    when {
                        name == MANIFEST_ENTRY -> {
                            if (manifestBytes != null) {
                                throw BackupException(
                                    "備份檔案重複包含 memories.json",
                                    messageRes = R.string.backup_error_duplicate_manifest
                                )
                            }
                            if (entry.size > maxJsonBytes) {
                                throw BackupException(
                                    "備份資料檔過大，無法匯入",
                                    messageRes = R.string.backup_error_manifest_too_large
                                )
                            }
                            val baos = ByteArrayOutputStream()
                            val readBytes = copyBounded(
                                input = zis,
                                output = baos,
                                maxEntryBytes = maxJsonBytes,
                                totalBytesSoFar = totalBytes,
                                maxTotalBytes = maxTotalBytes,
                                onCheckActive = onCheckActive
                            )
                            totalBytes += readBytes
                            manifestBytes = baos.toByteArray()
                        }

                        name.startsWith(SCREENSHOTS_DIR_PREFIX) -> {
                            val filename = name.removePrefix(SCREENSHOTS_DIR_PREFIX)
                            if (!isSafeSingleFilename(filename)) {
                                throw BackupException(
                                    "備份檔案包含無效的截圖路徑",
                                    messageRes = R.string.backup_error_invalid_screenshot_path
                                )
                            }
                            if (filename in stagedScreenshots) {
                                throw BackupException(
                                    "備份檔案重複包含截圖：$filename",
                                    messageRes = R.string.backup_error_duplicate_screenshot,
                                    formatArgs = listOf(filename)
                                )
                            }
                            if (entry.size > maxSingleScreenshotBytes) {
                                throw BackupException(
                                    "備份截圖檔案過大，無法匯入",
                                    messageRes = R.string.backup_error_screenshot_too_large
                                )
                            }
                            val dest = File(stageScreenshotsCanonical, filename).canonicalFile
                            if (!isInsideDir(stageScreenshotsCanonical, dest)) {
                                throw BackupException(
                                    "備份檔案包含不安全路徑",
                                    messageRes = R.string.backup_error_unsafe_path
                                )
                            }
                            val readBytes = FileOutputStream(dest).use { out ->
                                copyBounded(
                                    input = zis,
                                    output = out,
                                    maxEntryBytes = maxSingleScreenshotBytes,
                                    totalBytesSoFar = totalBytes,
                                    maxTotalBytes = maxTotalBytes,
                                    onCheckActive = onCheckActive
                                )
                            }
                            totalBytes += readBytes
                            stagedScreenshots[filename] = dest
                        }
                    }

                    zis.closeEntry()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackupException) {
            throw e
        } catch (e: ZipException) {
            throw BackupException("備份檔案已損毀或非有效的 ZIP 檔案", e, R.string.backup_error_corrupt_zip)
        } catch (e: EOFException) {
            throw BackupException("備份檔案不完整，無法匯入", e, R.string.backup_error_incomplete_file)
        }

        val rawManifest = manifestBytes
            ?: throw BackupException(
                "無效的備份檔案：找不到 memories.json",
                messageRes = R.string.backup_error_missing_manifest
            )
        val jsonText = String(rawManifest, StandardCharsets.UTF_8)
        val parsedEntries = parseManifestJson(jsonText)
        return StagedBackup(entries = parsedEntries, stagedScreenshots = stagedScreenshots)
    }

    internal fun planMergeActions(
        entries: List<BackupMemoryEntry>,
        existingKeys: List<ExistingMemoryKey>
    ): MergePlan {
        val existingIds = existingKeys.mapTo(HashSet(existingKeys.size)) { it.id }
        val usedCreatedAtTitle = existingKeys.mapTo(HashSet(existingKeys.size)) {
            it.createdAt to it.title
        }
        val seenBackupIds = HashSet<Long>()
        val acceptedExplicitId = mutableListOf<PlannedInsert>()
        val acceptedAutoId = mutableListOf<PlannedInsert>()
        var skippedCount = 0

        for (entry in entries) {
            val idExists = entry.id > 0L && (entry.id in existingIds || entry.id in seenBackupIds)
            val contentKey = entry.createdAt to entry.title
            val duplicateContent = contentKey in usedCreatedAtTitle
            if (idExists || duplicateContent) {
                skippedCount++
                continue
            }
            if (entry.id > 0L) {
                seenBackupIds += entry.id
            }
            usedCreatedAtTitle += contentKey

            if (entry.id in 1L..MAX_PRESERVED_ID) {
                acceptedExplicitId += PlannedInsert(entry = entry, preferredId = entry.id)
            } else {
                acceptedAutoId += PlannedInsert(entry = entry, preferredId = 0L)
            }
        }

        // 先插入保留原 ID 的項目，再插入交由 Room 自動分配 ID 的項目，避免自動分配搶走後續項目的原 ID。
        return MergePlan(
            toInsert = acceptedExplicitId + acceptedAutoId,
            skippedCount = skippedCount
        )
    }

    internal fun isInsideDir(parentCanonical: File, targetCanonical: File): Boolean {
        val parentPath = parentCanonical.path
        val targetPath = targetCanonical.path
        val prefix = if (parentPath.endsWith(File.separator)) {
            parentPath
        } else {
            parentPath + File.separator
        }
        return targetPath.startsWith(prefix)
    }

    internal fun isSafeSingleFilename(name: String): Boolean {
        if (name.isEmpty() || name.length > 255) return false
        if (name == "." || name == "..") return false
        if (name.contains('/') || name.contains('\\') || name.contains('\u0000')) return false
        if (name.any { it.code < 0x20 }) return false
        return true
    }

    internal fun allocateExportScreenshotName(
        originalName: String,
        usedNames: MutableSet<String>,
        fallbackStem: String
    ): String {
        val safe = sanitizeFilename(originalName, fallbackStem)
        if (usedNames.add(safe)) return safe
        val dot = safe.lastIndexOf('.')
        val stem = if (dot > 0) safe.substring(0, dot) else safe
        val ext = if (dot > 0) safe.substring(dot) else ""
        var suffix = 2
        while (true) {
            val candidate = "${stem}_$suffix$ext"
            if (usedNames.add(candidate)) return candidate
            suffix++
        }
    }

    private fun sanitizeFilename(name: String, fallbackStem: String): String {
        val base = name.substringAfterLast('/').substringAfterLast('\\').trim()
        if (isSafeSingleFilename(base)) return base
        val ext = base.substringAfterLast('.', "").lowercase(Locale.US)
            .takeIf { it in ALLOWED_IMAGE_EXTENSIONS } ?: "jpg"
        return "$fallbackStem.$ext"
    }

    private fun allocateImportScreenshotFile(
        screenshotsDirCanonical: File,
        requestedName: String
    ): File {
        val baseName = sanitizeFilename(requestedName, "import_${UUID.randomUUID()}")
        val direct = File(screenshotsDirCanonical, baseName).canonicalFile
        if (isInsideDir(screenshotsDirCanonical, direct) && !direct.exists()) {
            return direct
        }
        val ext = baseName.substringAfterLast('.', "").lowercase(Locale.US)
            .takeIf { it in ALLOWED_IMAGE_EXTENSIONS } ?: "jpg"
        while (true) {
            val candidate = File(
                screenshotsDirCanonical,
                "import_${UUID.randomUUID()}.$ext"
            ).canonicalFile
            if (isInsideDir(screenshotsDirCanonical, candidate) && !candidate.exists()) {
                return candidate
            }
        }
    }

    private fun moveOrCopyFile(src: File, dst: File) {
        if (src.renameTo(dst)) return
        try {
            src.inputStream().use { input ->
                FileOutputStream(dst).use { output ->
                    input.copyTo(output, IO_BUFFER_SIZE)
                }
            }
        } catch (e: Exception) {
            runCatching { dst.delete() }
            throw e
        }
    }

    private fun validateZipEntryPath(stageRootCanonical: File, entryName: String) {
        if (entryName.isEmpty() ||
            entryName.startsWith("/") ||
            entryName.contains('\\') ||
            entryName.contains('\u0000')
        ) {
            throw BackupException("備份檔案包含不安全路徑", messageRes = R.string.backup_error_unsafe_path)
        }
        val segments = entryName.trimEnd('/').split('/')
        if (segments.any { it == ".." }) {
            throw BackupException("備份檔案包含不安全路徑", messageRes = R.string.backup_error_unsafe_path)
        }
        val resolved = File(stageRootCanonical, entryName).canonicalFile
        if (!isInsideDir(stageRootCanonical, resolved)) {
            throw BackupException("備份檔案包含不安全路徑", messageRes = R.string.backup_error_unsafe_path)
        }
    }

    private fun copyBounded(
        input: InputStream,
        output: OutputStream,
        maxEntryBytes: Long,
        totalBytesSoFar: Long,
        maxTotalBytes: Long,
        onCheckActive: () -> Unit
    ): Long {
        val buffer = ByteArray(IO_BUFFER_SIZE)
        var entryBytes = 0L
        while (true) {
            onCheckActive()
            val read = input.read(buffer)
            if (read < 0) break
            entryBytes += read
            if (entryBytes > maxEntryBytes) {
                throw BackupException(
                    "備份檔案內容過大，已中止匯入",
                    messageRes = R.string.backup_error_entry_too_large
                )
            }
            if (totalBytesSoFar + entryBytes > maxTotalBytes) {
                throw BackupException(
                    "備份檔案總容量超出上限，已中止匯入",
                    messageRes = R.string.backup_error_total_size_exceeded
                )
            }
            output.write(buffer, 0, read)
        }
        return entryBytes
    }

    private fun openOutputStreamForWrite(context: Context, uri: Uri): OutputStream {
        val resolver = context.contentResolver
        val stream = try {
            try {
                resolver.openOutputStream(uri, "wt")
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: UnsupportedOperationException) {
                null
            } ?: resolver.openOutputStream(uri)
        } catch (e: SecurityException) {
            throw BackupException("無權限寫入所選檔案", e, R.string.backup_error_no_write_permission)
        } catch (e: FileNotFoundException) {
            throw BackupException("找不到目標備份檔案", e, R.string.backup_error_target_not_found)
        }
        return stream ?: throw BackupException("無法寫入備份檔案", messageRes = R.string.backup_error_cannot_write_file)
    }

    private fun cleanupStaleStageDirs(cacheDir: File) {
        runCatching {
            cacheDir.listFiles()?.forEach { child ->
                if (child.isDirectory && child.name.startsWith(STAGE_DIR_PREFIX)) {
                    child.deleteRecursively()
                }
            }
        }
    }

    private fun JSONObject.optStringStrict(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val v = opt(key)
        return v as? String
            ?: throw BackupException(
                "備份資料格式錯誤：欄位 $key 應為文字",
                messageRes = R.string.backup_error_field_expected_string,
                formatArgs = listOf(key)
            )
    }

    private fun JSONObject.optStringOrDefault(key: String, default: String): String =
        optStringStrict(key) ?: default

    private fun JSONObject.optLongStrict(key: String, default: Long): Long {
        if (!has(key) || isNull(key)) return default
        return when (val v = opt(key)) {
            is Int -> v.toLong()
            is Long -> v
            else -> throw BackupException(
                "備份資料格式錯誤：欄位 $key 應為整數",
                messageRes = R.string.backup_error_field_expected_int,
                formatArgs = listOf(key)
            )
        }
    }

    private fun JSONObject.requireLongStrict(key: String): Long {
        if (!has(key) || isNull(key)) {
            throw BackupException(
                "備份資料格式錯誤：缺少欄位 $key",
                messageRes = R.string.backup_error_field_missing,
                formatArgs = listOf(key)
            )
        }
        return optLongStrict(key, 0L)
    }

    private fun JSONObject.optBooleanStrict(key: String, default: Boolean): Boolean {
        if (!has(key) || isNull(key)) return default
        return when (val v = opt(key)) {
            is Boolean -> v
            else -> throw BackupException(
                "備份資料格式錯誤：欄位 $key 應為布林值",
                messageRes = R.string.backup_error_field_expected_boolean,
                formatArgs = listOf(key)
            )
        }
    }
}
