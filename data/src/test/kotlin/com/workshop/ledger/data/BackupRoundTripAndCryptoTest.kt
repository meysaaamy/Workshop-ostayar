package com.workshop.ledger.data

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.workshop.ledger.domain.DateRangeFilter
import com.workshop.ledger.domain.DomainAdjustment
import com.workshop.ledger.domain.DomainAttendance
import com.workshop.ledger.domain.DomainExpense
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.StayarEngine
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupRoundTripAndCryptoTest {
    private lateinit var context: Context
    private lateinit var sandboxDir: File
    private lateinit var db: StayarDatabase
    private lateinit var prefsStore: AppPrefsStore
    private lateinit var attachmentStorage: AttachmentStorage
    private lateinit var snapshotStore: BackupSnapshotStore
    private lateinit var repo: StayarRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        StayarDatabase.resetInstanceForTesting()
        sandboxDir = File(context.cacheDir, "test_bkp_${System.nanoTime()}").apply { mkdirs() }
        db = StayarDatabase.buildDatabase(context, inMemory = true, allowMainThread = true)
        prefsStore = AppPrefsStore.createForTestFile(File(sandboxDir, "prefs.preferences_pb"))
        attachmentStorage = AttachmentStorage(sandboxDir)
        snapshotStore = BackupSnapshotStore(sandboxDir)
        repo = StayarRepository(context, db, prefsStore, attachmentStorage, snapshotStore)
    }

    @After
    fun tearDown() {
        runCatching { db.close() }
        sandboxDir.deleteRecursively()
        StayarDatabase.resetInstanceForTesting()
    }

    private fun makeTinyJpeg(): ByteArray {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.rgb(31, 81, 64))
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
        bmp.recycle()
        return out.toByteArray()
    }

    @Test
    fun `lossless round-trip zip plain and aes256gcm preserves 1000 attendance voided inactive deletedAt and attachments`() = runBlocking {
        repo.ensureBootstrapped()

        // Create second project with 1,000 attendance rows, inactive/deletedAt users, voided expense, and attachment
        val p2 = repo.createNewProject("empty", "پروژه هزار ردیف")
        val (uApp, _) = repo.upsertUser(p2.id, "u_app_1", "شاگرد تست", "شاگرد", "apprentice", "1", true)
        val (uInact, _) = repo.upsertUser(p2.id, "u_inact", "کاربر غیرفعال", "کارگر", "apprentice", "1", false)
        val (uDel, _) = repo.upsertUser(p2.id, "u_del", "کاربر حذف‌شده", "کارگر", "apprentice", "1", true)
        repo.upsertWage(p2.id, "w_app_1", uApp, "1500000", "2024-01-01")

        // Insert 1,000 attendance rows directly as a realistic high-volume batch
        val bulkAtt = (0 until 1000).map { i ->
            val iso = JalaliCalendar.addDaysGregIso("2023-01-01", i)
            DomainAttendance(
                projectId = p2.id,
                date = iso,
                userId = uApp,
                kind = if (i % 5 == 0) "HOURS" else "FULL",
                halfHours = if (i % 5 == 0) 20 else 16
            ).toEntity()
        }
        db.dao().upsertAttendances(bulkAtt)
        db.dao().upsertAttendance(DomainAttendance(p2.id, "2024-05-01", uInact, "HALF", 8).toEntity())

        // Soft-delete uDel (deletedAt preserved)
        repo.softVoidEntity(p2.id, "user", uDel)

        // Add active + voided expenses + attachment
        val (expKeep, _) = repo.upsertExpense(p2.id, null, "2024-05-02", "خرید آهن", "cat_1", "shared", "12500000", true)
        val (expVoid, _) = repo.upsertExpense(p2.id, null, "2024-05-03", "هزینه باطل‌شده", "cat_1", "shared", "3300000", true)
        repo.softVoidEntity(p2.id, "expense", expVoid)
        val savedAtt = repo.saveAttachmentFromBytes(p2.id, "expense", expKeep, makeTinyJpeg())
        val originalAttBytes = repo.readAttachmentBytes(savedAtt.relativePath)!!

        val preSampleCompute = StayarEngine.compute(repo.getProjectAggregate("prj_sample")!!, DateRangeFilter())
        val preLargeCompute = StayarEngine.compute(repo.getProjectAggregate(p2.id)!!, DateRangeFilter())

        // 1. Export plain format=2 ZIP & encrypted AES-256-GCM ZIP
        val plainZip = repo.exportFullZipBytes(password = "")
        val encZip = repo.exportFullZipBytes(password = "Stayar#Secret1404")

        // Verify dryRun inspects encrypted ZIP cleanly
        val dry = repo.dryRunBackup(encZip, "stayar-backup.zip", "Stayar#Secret1404")
        assertTrue(dry.valid)
        assertTrue(dry.encrypted)
        assertTrue(dry.sha256Verified)
        assertEquals(2, dry.projects.size)

        // 2. Wipe database & attachments completely
        db.dao().deleteAllProjects()
        attachmentStorage.deleteAllAttachments()
        assertTrue(db.dao().getAllProjects().isEmpty())

        // 3. Restore encrypted ZIP
        repo.applyBackupRestore(encZip, "stayar-v2-full.zip", "Stayar#Secret1404", "replace_all")

        val restoredP2 = repo.getProjectAggregate(p2.id)!!
        assertEquals(1001, restoredP2.attendance.size)
        assertTrue(restoredP2.users.any { it.id == uDel && it.deletedAt != null })
        assertTrue(restoredP2.users.any { it.id == uInact && !it.active })
        assertTrue(restoredP2.expenses.any { it.id == expVoid && it.voidedAt != null })
        assertEquals(1, restoredP2.attachments.size)
        val restoredAttBytes = repo.readAttachmentBytes(savedAtt.relativePath)!!
        assertArrayEquals(originalAttBytes, restoredAttBytes)
        assertEquals(savedAtt.sha256, AttachmentStorage.sha256Hex(restoredAttBytes))

        val postSampleCompute = StayarEngine.compute(repo.getProjectAggregate("prj_sample")!!, DateRangeFilter())
        val postLargeCompute = StayarEngine.compute(restoredP2, DateRangeFilter())
        assertEquals(preSampleCompute.profit, postSampleCompute.profit)
        assertEquals(preLargeCompute.totalWages, postLargeCompute.totalWages)
        assertEquals(preLargeCompute.sharedExpenses, postLargeCompute.sharedExpenses)

        // 4. Plain ZIP also restores cleanly
        db.dao().deleteAllProjects()
        repo.applyBackupRestore(plainZip, "stayar-v2-plain.zip", "", "replace_all")
        assertEquals(1001, repo.getProjectAggregate(p2.id)!!.attendance.size)
    }

    @Test
    fun `legacy format-absent json import converts jalali float money valueJson and sandbox prefix`() = runBlocking {
        repo.ensureBootstrapped()
        val legacyJson = """
            {
              "projects": [
                {
                  "id": "prj_leg_1",
                  "name": "__sandbox__ پروژه تست وب ۱",
                  "createdAt": 1700000000000,
                  "settings": {
                    "overtimeFactor": "1.5",
                    "absentPenalty": "0.25",
                    "profitBasis": "commitment",
                    "rangeFrom": "1403/12/29",
                    "rangeTo": "1403/12/30"
                  },
                  "users": [
                    { "id": "u_m", "name": "اوستا قدیم", "type": "master", "workFactor": 1.25, "main": true },
                    { "id": "u_s", "name": "شاگرد قدیم", "type": "apprentice" }
                  ],
                  "wages": [
                    { "id": "w_1", "userId": "u_s", "rate": 1600000.5, "effectiveDate": "1403/12/29" }
                  ],
                  "attendance": [
                    { "date": "1403/12/30", "userId": "u_s", "valueJson": "{\"hours\":9.5}" }
                  ],
                  "expenses": [
                    { "id": "e_1", "date": "1403/12/30", "description": "کرایه", "payerId": "shared", "amount": 250000.5 }
                  ]
                }
              ]
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val dry = repo.dryRunBackup(legacyJson, "stayar-legacy.json")
        assertTrue(dry.valid)
        assertEquals(1, dry.format)
        assertFalse(dry.encrypted)

        repo.applyBackupRestore(legacyJson, "stayar-legacy.json", restoreMode = "replace_all")
        val restored = repo.getProjectAggregate("prj_leg_1")!!
        assertTrue(restored.project.isSandbox)
        assertEquals("پروژه تست وب ۱", restored.project.name)
        assertEquals("2025-03-19", restored.project.rangeFrom)
        assertEquals("2025-03-20", restored.project.rangeTo)
        assertEquals(1_600_001L, restored.wages.single().rate)
        assertEquals(250_001L, restored.expenses.single().amount)
        assertEquals("HOURS", restored.attendance.single().kind)
        assertEquals(19, restored.attendance.single().halfHours)
        assertEquals("2025-03-20", restored.attendance.single().date)
    }

    @Test
    fun `rejects wrong password tampered sha256 newer schemaVersion and preserves safety copy on replace`() = runBlocking {
        repo.ensureBootstrapped()
        val encZip = repo.exportFullZipBytes(password = "RightPass123")

        // Wrong password rejected
        val wrongPwdErr = runCatching {
            repo.applyBackupRestore(encZip, "enc.zip", "WrongPass", "replace_all")
        }.exceptionOrNull()
        assertNotNull(wrongPwdErr)

        // Tampered entry triggers SHA-256 rejection
        val plainZip = repo.exportFullZipBytes(password = "")
        val tamperedZip = tamperZipEntry(plainZip, "data.json") { orig ->
            String(orig, Charsets.UTF_8).replace("نیاوران", "تخریب‌شده").toByteArray(Charsets.UTF_8)
        }
        val shaErr = runCatching {
            repo.dryRunBackup(tamperedZip, "tampered.zip")
        }.exceptionOrNull()
        assertNotNull(shaErr)
        assertTrue(shaErr!!.message!!.contains("SHA-256"))

        // Newer schemaVersion rejected
        val futureJson = """{"format":2,"schemaVersion":99,"projects":[]}""".toByteArray(Charsets.UTF_8)
        val verErr = runCatching {
            repo.dryRunBackup(futureJson, "future.json")
        }.exceptionOrNull()
        assertNotNull(verErr)
        assertTrue(verErr!!.message!!.contains("۹۹") || verErr.message!!.contains("99"))

        // Mandatory safety copy is saved on replace_all and restores previous state
        val customPrj = repo.createNewProject("empty", "پروژه قبل از بازیابی")
        val importOnlySample = repo.exportProjectZipBytes("prj_sample")
        repo.applyBackupRestore(importOnlySample, "sample.zip", restoreMode = "replace_all")
        assertFalse(repo.listProjects().any { it.id == customPrj.id })

        val snaps = repo.listBackupSnapshots()
        val recov = snaps.first { it.kind == "recovery" }
        repo.restoreSnapshot(recov.id)
        assertTrue(repo.listProjects().any { it.id == customPrj.id })
    }

    @Test
    fun `auto snapshots deduplicate unchanged data and retain at most 3 auto snaps`() = runBlocking {
        repo.ensureBootstrapped()
        val s1 = repo.createBackupSnapshot("auto", "اول")
        val s1Dup = repo.createBackupSnapshot("auto", "تکراری")
        assertEquals(s1.id, s1Dup.id)

        repeat(4) { idx ->
            repo.upsertExpense("prj_sample", null, "2025-03-20", "خرید #$idx", "cat_1", "shared", "100000")
            repo.createBackupSnapshot("auto", "اسنپ #$idx")
        }
        val autoSnaps = repo.listBackupSnapshots(limit = 20).filter { it.kind == "auto" }
        assertEquals(3, autoSnaps.size)

        // Single-pass JSON + canonical SHA-256 must match buildJsonBackup byte-for-byte
        val all = repo.getAllProjectAggregates()
        val fixedNow = 1_750_000_000_123L
        val (fastJson, fastSha) = BackupManager.buildJsonBackupAndContentSha(all, fixedNow)
        assertEquals(BackupManager.buildJsonBackup(all, fixedNow), fastJson)
        assertEquals(
            AttachmentStorage.sha256Hex(BackupManager.buildJsonBackup(all, 0L).toByteArray(Charsets.UTF_8)),
            fastSha
        )
        val (emptyJson, emptySha) = BackupManager.buildJsonBackupAndContentSha(emptyList(), fixedNow)
        assertEquals(BackupManager.buildJsonBackup(emptyList(), fixedNow), emptyJson)
        assertEquals(
            AttachmentStorage.sha256Hex(BackupManager.buildJsonBackup(emptyList(), 0L).toByteArray(Charsets.UTF_8)),
            emptySha
        )
    }

    private fun tamperZipEntry(
        zipBytes: ByteArray,
        targetName: String,
        mutator: (ByteArray) -> ByteArray
    ): ByteArray {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                if (!e.isDirectory) entries[e.name] = zis.readBytes()
                zis.closeEntry()
                e = zis.nextEntry
            }
        }
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, data) in entries) {
                val outBytes = if (name == targetName) mutator(data) else data
                zos.putNextEntry(ZipEntry(name))
                zos.write(outBytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }
}
