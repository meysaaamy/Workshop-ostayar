package com.workshop.ledger.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.workshop.ledger.domain.DomainConstants
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepositoryTransactionsAndAuditTest {
    private lateinit var context: Context
    private lateinit var sandboxDir: File
    private lateinit var db: StayarDatabase
    private lateinit var repo: StayarRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        StayarDatabase.resetInstanceForTesting()
        sandboxDir = File(context.cacheDir, "test_repo_${System.nanoTime()}").apply { mkdirs() }
        db = StayarDatabase.buildDatabase(context, inMemory = true, allowMainThread = true)
        val prefsStore = AppPrefsStore.createForTestFile(File(sandboxDir, "prefs.preferences_pb"))
        repo = StayarRepository(
            context = context,
            db = db,
            prefsStore = prefsStore,
            attachmentStorage = AttachmentStorage(sandboxDir),
            snapshotStore = BackupSnapshotStore(sandboxDir)
        )
    }

    @After
    fun tearDown() {
        runCatching { db.close() }
        sandboxDir.deleteRecursively()
        StayarDatabase.resetInstanceForTesting()
    }

    @Test
    fun `append-only soft void undo and edit restore preserve audit trail`() = runBlocking {
        repo.ensureBootstrapped()
        val pid = "prj_sample"

        // CREATE -> UNDO (soft-void) -> RESTORE
        val (expId, createAudId) = repo.upsertExpense(
            pid, null, "2025-03-20", "خرید سیمان", "cat_1", "shared", "۵٬۰۰۰٬۰۰۰"
        )
        assertNull(db.dao().getExpense(pid, expId)!!.voidedAt)

        repo.undoOrRestoreAudit(pid, createAudId)
        assertNotNull(db.dao().getExpense(pid, expId)!!.voidedAt)

        // Edit and undo UPDATE -> restores prior amount + writes RESTORE audit
        val (_, voidAudId) = expId to db.dao().getAuditLog(pid).first { it.entityId == expId && it.action == "VOID" }.id
        repo.undoOrRestoreAudit(pid, voidAudId)
        assertNull(db.dao().getExpense(pid, expId)!!.voidedAt)

        val (_, updateAudId) = repo.upsertExpense(
            pid, expId, "2025-03-20", "خرید سیمان ویرایش", "cat_1", "shared", "7500000"
        )
        assertEquals(7_500_000L, db.dao().getExpense(pid, expId)!!.amount)

        repo.undoOrRestoreAudit(pid, updateAudId)
        val restored = db.dao().getExpense(pid, expId)!!
        assertEquals(5_000_000L, restored.amount)
        assertEquals("خرید سیمان", restored.description)
    }

    @Test
    fun `period lock blocks all ledger and attendance mutations with exact message`() = runBlocking {
        repo.ensureBootstrapped()
        val pid = "prj_sample"
        repo.updateProjectConfig(pid) { it.copy(locked = true) }

        val err1 = runCatching {
            repo.upsertExpense(pid, null, "2025-03-20", "تست قفل", "cat_1", "shared", "100000")
        }.exceptionOrNull()
        assertEquals(DomainConstants.PERIOD_LOCK_MSG, err1?.message)

        val err2 = runCatching {
            repo.setAttendanceEntry(pid, "2025-03-20", "usr_reza", "FULL")
        }.exceptionOrNull()
        assertEquals(DomainConstants.PERIOD_LOCK_MSG, err2?.message)
    }

    @Test
    fun `domain validation guards master payout settle user main and cleanOrphans`() = runBlocking {
        repo.ensureBootstrapped()
        val pid = "prj_sample"

        // Block payout to master
        val errPayout = runCatching {
            repo.upsertPayout(pid, null, "2025-03-20", "usr_reza", "1000000", "تست")
        }.exceptionOrNull()
        assertEquals("ثبت پرداختی شاگرد برای اوستا مجاز نیست؛ از پیش‌برداشت یا انتقال استفاده کنید", errPayout?.message)

        // Block settle for non-master
        val errSettle = runCatching {
            repo.upsertAdjustment(pid, null, "2025-03-20", "usr_ali", "settle", "1000000", "تست")
        }.exceptionOrNull()
        assertEquals("تسویه نقدی فقط برای اوستا ثبت می‌شود", errSettle?.message)

        // Block deleting main master (both soft & cascade)
        val errMainSoft = runCatching { repo.softVoidEntity(pid, "user", "usr_reza") }.exceptionOrNull()
        assertTrue(errMainSoft!!.message!!.contains("اوستای اصلی"))
        val errMainHard = runCatching { repo.deleteUserCascade(pid, "usr_reza") }.exceptionOrNull()
        assertTrue(errMainHard!!.message!!.contains("اوستای اصلی"))

        // Orphan creation via soft-delete + cleanOrphans
        repo.softVoidEntity(pid, "user", "usr_ali")
        val cleaned = repo.cleanOrphansInProject(pid)
        assertTrue(cleaned > 0)
        assertTrue(db.dao().getAttendance(pid).none { it.userId == "usr_ali" && it.voidedAt == null })
        assertTrue(db.dao().getWages(pid).none { it.userId == "usr_ali" && it.voidedAt == null })

        // Settlement Wizard atomic commit + lock
        val created = repo.commitSettlementWizard(
            projectId = pid,
            profitBasis = "commitment",
            rangeFrom = "2025-01-01",
            rangeTo = "2025-03-20",
            settleAdjustments = listOf(StayarRepository.SettlementActionSettle("usr_hassan", 500_000L, "2025-03-20")),
            peerTransfers = emptyList(),
            lockPeriod = true
        )
        assertEquals(1, created.size)
        val p = repo.getProjectAggregate(pid)!!.project
        assertTrue(p.locked)
        assertEquals("commitment", p.profitBasis)
    }
}
