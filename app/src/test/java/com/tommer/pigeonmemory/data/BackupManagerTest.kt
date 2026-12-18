package com.tommer.pigeonmemory.data

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Calendar
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupManagerTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    @Test
    fun suggestedBackupFilename_matchesExpectedPattern() {
        val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(2026, Calendar.DECEMBER, 18, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals(
            "pigeon-memory-backup-20261218.zip",
            BackupManager.suggestedBackupFilename(cal.timeInMillis)
        )
    }

    @Test
    fun manifestJson_roundTripPreservesAllFields() {
        val item1 = MemoryItem(
            id = 7L,
            createdAt = 1_700_000_000_000L,
            sourcePackage = "com.example.chat",
            sourceLabel = "Chat",
            screenshotPath = "/data/user/0/app/files/screenshots/shot_a.jpg",
            rawText = "原始文字",
            ocrText = "OCR 文字",
            title = "高鐵票",
            summary = "• 台北往左營",
            category = "交通",
            subcategory = "高鐵",
            tagsCsv = "車票,出差",
            entitiesJson = """{"codes":["A123"],"places":["台北車站"]}""",
            actionItemsCsv = "提前到站\n準備證件",
            status = "done",
            analyzer = "cloud",
            pinned = true,
            sourceUri = "content://media/external/images/media/999",
            note = "靠窗座位",
            archived = true
        )
        val item2 = MemoryItem(
            id = 12L,
            createdAt = 1_700_000_050_000L,
            title = "純文字筆記",
            status = "analyzing",
            pinned = false,
            archived = false
        )

        val json = BackupManager.buildManifestJson(
            items = listOf(item1, item2),
            screenshotFileByItemIndex = mapOf(0 to "shot_a.jpg"),
            exportedAt = 1_700_000_100_000L,
            appVersion = "1.4.21"
        )

        val root = JSONObject(json)
        assertEquals(BackupManager.FORMAT_ID, root.getString("format"))
        assertEquals(BackupManager.CURRENT_VERSION, root.getInt("version"))
        assertEquals(2, root.getInt("itemCount"))
        assertFalse(root.getJSONArray("items").getJSONObject(0).has("sourceUri"))

        val parsed = BackupManager.parseManifestJson(json)
        assertEquals(2, parsed.size)

        val p1 = parsed[0]
        assertEquals(7L, p1.id)
        assertEquals(1_700_000_000_000L, p1.createdAt)
        assertEquals("com.example.chat", p1.sourcePackage)
        assertEquals("Chat", p1.sourceLabel)
        assertEquals("shot_a.jpg", p1.screenshotFile)
        assertEquals("原始文字", p1.rawText)
        assertEquals("OCR 文字", p1.ocrText)
        assertEquals("高鐵票", p1.title)
        assertEquals("• 台北往左營", p1.summary)
        assertEquals("交通", p1.category)
        assertEquals("高鐵", p1.subcategory)
        assertEquals("車票,出差", p1.tagsCsv)
        assertEquals("""{"codes":["A123"],"places":["台北車站"]}""", p1.entitiesJson)
        assertEquals("提前到站\n準備證件", p1.actionItemsCsv)
        assertEquals("done", p1.status)
        assertEquals("cloud", p1.analyzer)
        assertTrue(p1.pinned)
        assertEquals("靠窗座位", p1.note)
        assertTrue(p1.archived)

        val p2 = parsed[1]
        assertEquals(12L, p2.id)
        assertNull(p2.screenshotFile)
        assertEquals("純文字筆記", p2.title)
        assertFalse(p2.pinned)
        assertFalse(p2.archived)
    }

    @Test
    fun parseManifestJson_rejectsInvalidFormatVersionAndFields() {
        assertThrowsBackupException {
            BackupManager.parseManifestJson("not json")
        }
        assertThrowsBackupException {
            BackupManager.parseManifestJson("""{"format":"other","version":1,"items":[]}""")
        }
        assertThrowsBackupException {
            BackupManager.parseManifestJson("""{"format":"pigeon-memory-backup","version":2,"items":[]}""")
        }
        assertThrowsBackupException {
            BackupManager.parseManifestJson("""{"format":"pigeon-memory-backup","version":0,"items":[]}""")
        }
        assertThrowsBackupException {
            BackupManager.parseManifestJson("""{"format":"pigeon-memory-backup","version":1,"items":[{"title":"no time"}]}""")
        }
        assertThrowsBackupException {
            BackupManager.parseManifestJson(
                """{"format":"pigeon-memory-backup","version":1,"items":[{"createdAt":100,"title":"bad shot","screenshotFile":"../evil.jpg"}]}"""
            )
        }
    }

    @Test
    fun extractAndValidateZip_restoresScreenshotsEvenWhenBeforeManifest() {
        val manifest = BackupManager.buildManifestJson(
            items = listOf(MemoryItem(id = 3L, createdAt = 1000L, title = "測試")),
            screenshotFileByItemIndex = mapOf(0 to "shot_3.jpg")
        )
        val imageBytes = byteArrayOf(1, 2, 3, 4, 5)
        val zipBytes = buildZip(
            "screenshots/shot_3.jpg" to imageBytes,
            "memories.json" to manifest.toByteArray(StandardCharsets.UTF_8)
        )

        val stage = tempFolder.newFolder("stage_ok")
        val staged = BackupManager.extractAndValidateZip(ByteArrayInputStream(zipBytes), stage)
        assertEquals(1, staged.entries.size)
        assertEquals("shot_3.jpg", staged.entries[0].screenshotFile)
        val file = staged.stagedScreenshots["shot_3.jpg"]
        assertTrue(file != null && file.isFile)
        assertArrayEquals(imageBytes, file!!.readBytes())
    }

    @Test
    fun extractAndValidateZip_blocksZipSlipAndMalformedInputs() {
        val validManifest = BackupManager.buildManifestJson(
            items = emptyList(),
            screenshotFileByItemIndex = emptyMap()
        ).toByteArray(StandardCharsets.UTF_8)

        // Non-ZIP content
        assertThrowsBackupException {
            BackupManager.extractAndValidateZip(
                ByteArrayInputStream("plain text".toByteArray()),
                tempFolder.newFolder("stage_nonzip")
            )
        }

        // ZIP missing memories.json
        assertThrowsBackupException {
            BackupManager.extractAndValidateZip(
                ByteArrayInputStream(buildZip("screenshots/a.jpg" to byteArrayOf(1, 2))),
                tempFolder.newFolder("stage_nomanifest")
            )
        }

        // Zip-slip traversal
        val badPaths = listOf(
            "../evil.jpg",
            "screenshots/../../evil.jpg",
            "screenshots/nested/a.jpg",
            "..\\evil.jpg",
            "/etc/passwd"
        )
        badPaths.forEachIndexed { idx, badPath ->
            val zip = buildZip(
                "memories.json" to validManifest,
                badPath to byteArrayOf(9, 9)
            )
            assertThrowsBackupException {
                BackupManager.extractAndValidateZip(
                    ByteArrayInputStream(zip),
                    tempFolder.newFolder("stage_bad_$idx")
                )
            }
        }

        // Size limit enforcement
        val oversizedZip = buildZip(
            "memories.json" to validManifest,
            "screenshots/big.jpg" to ByteArray(2048) { 7 }
        )
        assertThrowsBackupException {
            BackupManager.extractAndValidateZip(
                inputStream = ByteArrayInputStream(oversizedZip),
                stageRoot = tempFolder.newFolder("stage_oversize"),
                maxSingleScreenshotBytes = 1024L
            )
        }
    }

    @Test
    fun planMergeActions_skipsConflictsAndPreservesFreeOriginalIds() {
        val existing = listOf(
            ExistingMemoryKey(id = 1L, createdAt = 100L, title = "既有記憶"),
            ExistingMemoryKey(id = 5L, createdAt = 500L, title = "另一則")
        )
        val incoming = listOf(
            // 同 ID -> 略過
            entry(id = 1L, createdAt = 999L, title = "不同標題但撞 ID"),
            // 同 createdAt + title -> 略過
            entry(id = 2L, createdAt = 100L, title = "既有記憶"),
            // 無 ID -> 交由 Room 分配（排在保留原 ID 項目之後）
            entry(id = 0L, createdAt = 200L, title = "無原 ID"),
            // 原 ID 自由 -> 保留原 ID = 2
            entry(id = 2L, createdAt = 300L, title = "可保留原 ID"),
            // 備份內部重複 ID -> 略過
            entry(id = 2L, createdAt = 400L, title = "備份內重複 ID"),
            // 備份內部重複 createdAt + title -> 略過
            entry(id = 8L, createdAt = 300L, title = "可保留原 ID"),
            // 超大 ID -> 不保留，改由 Room 分配
            entry(id = BackupManager.MAX_PRESERVED_ID + 10L, createdAt = 600L, title = "超大 ID")
        )

        val plan = BackupManager.planMergeActions(incoming, existing)
        assertEquals(4, plan.skippedCount)
        assertEquals(3, plan.toInsert.size)

        // 先插入可保留原 ID 的項目，再插入需由 Room 自動分配 ID 的項目
        assertEquals(2L, plan.toInsert[0].preferredId)
        assertEquals("可保留原 ID", plan.toInsert[0].entry.title)
        assertEquals(0L, plan.toInsert[1].preferredId)
        assertEquals("無原 ID", plan.toInsert[1].entry.title)
        assertEquals(0L, plan.toInsert[2].preferredId)
        assertEquals("超大 ID", plan.toInsert[2].entry.title)
    }

    @Test
    fun isInsideDir_preventsSiblingPrefixBypass() {
        val root = tempFolder.newFolder("dir").canonicalFile
        val sibling = File(root.parentFile, "${root.name}2/evil.jpg").canonicalFile
        val child = File(root, "shot.jpg").canonicalFile

        assertTrue(BackupManager.isInsideDir(root, child))
        assertFalse(BackupManager.isInsideDir(root, root))
        assertFalse(BackupManager.isInsideDir(root, sibling))
    }

    @Test
    fun allocateExportScreenshotName_deduplicatesNames() {
        val used = HashSet<String>()
        assertEquals("shot.jpg", BackupManager.allocateExportScreenshotName("shot.jpg", used, "s1"))
        assertEquals("shot_2.jpg", BackupManager.allocateExportScreenshotName("shot.jpg", used, "s2"))
        assertEquals("shot_3.jpg", BackupManager.allocateExportScreenshotName("shot.jpg", used, "s3"))
    }

    private fun entry(id: Long, createdAt: Long, title: String) = BackupMemoryEntry(
        id = id,
        createdAt = createdAt,
        sourcePackage = "",
        sourceLabel = "",
        screenshotFile = null,
        rawText = "",
        ocrText = "",
        title = title,
        summary = "",
        category = "其他",
        subcategory = "",
        tagsCsv = "",
        entitiesJson = "{}",
        actionItemsCsv = "",
        status = "done",
        analyzer = "none",
        pinned = false,
        note = "",
        archived = false
    )

    private fun buildZip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun assertThrowsBackupException(block: () -> Unit) {
        try {
            block()
            fail("Expected BackupException to be thrown")
        } catch (_: BackupException) {
            // expected
        }
    }
}
