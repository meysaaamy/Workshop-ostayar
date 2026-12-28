package com.workshop.ledger.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.workshop.ledger.domain.DomainAttendance
import com.workshop.ledger.domain.DomainStrings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class StayarV2RepositoryAndLockTest {
    private lateinit var context: Context
    private lateinit var sandboxDir: File
    private lateinit var db: StayarDatabase
    private lateinit var prefsStore: AppPrefsStore
    private lateinit var repo: StayarRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        StayarDatabase.resetInstanceForTesting()
        sandboxDir = File(context.cacheDir, "test_v2_repo_${System.nanoTime()}").apply { mkdirs() }
        db = StayarDatabase.buildDatabase(context, inMemory = true, allowMainThread = true)
        prefsStore = AppPrefsStore.createForTestFile(File(sandboxDir, "prefs.preferences_pb"))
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
    fun `locked period footprint blocks edits inside locked dates while allowing outside dates and requires exact lock phrases`() = runBlocking {
        repo.ensureBootstrapped()
        val pid = "prj_sample"
        val period = repo.createOrUpdatePeriod(pid, "per_1", "2025-03-01", "2025-03-10")

        // Wrong confirmation phrase fails
        val wrongLock = runCatching { repo.lockPeriod(pid, period.id, "lock") }.exceptionOrNull()
        assertNotNull(wrongLock)

        // Exact "قفل" succeeds + writes safety snapshot + freezes ParamsSnapshot
        val locked = repo.lockPeriod(pid, period.id, "قفل")
        assertEquals("locked", locked.status)
        assertNotNull(locked.paramsSnapshot)
        assertTrue(repo.listBackupSnapshots().any { it.kind == "lock" })

        // Expense inside locked footprint is blocked with PERIOD_LOCK_MSG
        val errInside = runCatching {
            repo.upsertExpense(pid, null, "2025-03-05", "خرید قفل‌شده", "cat_1", "shared", "200000")
        }.exceptionOrNull()
        assertEquals(DomainStrings.PERIOD_LOCK_MSG, errInside?.message)

        // Expense outside locked footprint succeeds
        val (outId, _) = repo.upsertExpense(pid, null, "2025-03-15", "خرید خارج از دوره", "cat_1", "shared", "350000")
        // Moving that outside expense INTO locked footprint fails
        val errMoveInto = runCatching {
            repo.upsertExpense(pid, outId, "2025-03-06", "انتقال به دوره قفل", "cat_1", "shared", "350000")
        }.exceptionOrNull()
        assertEquals(DomainStrings.PERIOD_LOCK_MSG, errMoveInto?.message)

        // Exact "باز کردن" unlocks
        val wrongUnlock = runCatching { repo.unlockPeriod(pid, period.id, "unlock") }.exceptionOrNull()
        assertNotNull(wrongUnlock)
        val unlocked = repo.unlockPeriod(pid, period.id, "باز کردن")
        assertEquals("open", unlocked.status)
        assertTrue(repo.listBackupSnapshots().any { it.kind == "unlock" })

        // Now inside date works
        val (inId, _) = repo.upsertExpense(pid, null, "2025-03-05", "خرید آزادشده", "cat_1", "shared", "200000")
        assertEquals(200_000L, db.dao().getExpense(pid, inId)!!.amount)
    }

    @Test
    fun `idempotent settlement edge tick creates one record updates period to settled and untick restores open`() = runBlocking {
        repo.ensureBootstrapped()
        val pid = "prj_sample"
        val period = repo.createOrUpdatePeriod(pid, "per_settle", "", "")
        val planned = repo.createSettlementPlan(pid, period.id, method = "peer")
        assertTrue(planned.plan.edges.isNotEmpty())

        val firstEdge = planned.plan.edges.first()
        val afterFirstTick = repo.toggleSettlementEdge(pid, planned.plan.id, firstEdge.id, settled = true)
        val tickedEdge = afterFirstTick.edges.first { it.id == firstEdge.id }
        assertNotNull(tickedEdge.settledAt)
        val createdRecId = tickedEdge.recordId!!

        // Ticking again is idempotent (keeps same recordId, no duplicate row)
        val afterDupTick = repo.toggleSettlementEdge(pid, planned.plan.id, firstEdge.id, settled = true)
        assertEquals(createdRecId, afterDupTick.edges.first { it.id == firstEdge.id }.recordId)

        // Tick all remaining edges -> period automatically transitions to settled
        for (e in planned.plan.edges.drop(1)) {
            repo.toggleSettlementEdge(pid, planned.plan.id, e.id, settled = true)
        }
        assertEquals("settled", db.dao().getPeriod(pid, period.id)!!.status)

        // Untick first edge -> voids record and moves period back to open
        val afterUntick = repo.toggleSettlementEdge(pid, planned.plan.id, firstEdge.id, settled = false)
        assertNull(afterUntick.edges.first { it.id == firstEdge.id }.settledAt)
        assertEquals("open", db.dao().getPeriod(pid, period.id)!!.status)
    }

    @Test
    fun `sandbox tour isolates prj_sandbox_tour and exit restores previous active project`() = runBlocking {
        repo.ensureBootstrapped()
        val beforeActive = repo.getAppPrefs().activeProjectId
        assertEquals("prj_sample", beforeActive)

        val sandboxId = repo.enterSandboxTour()
        assertEquals(StayarRepository.SANDBOX_TOUR_PROJECT_ID, sandboxId)
        assertEquals(sandboxId, repo.getAppPrefs().activeProjectId)

        val sandboxAgg = repo.getProjectAggregate(sandboxId)!!
        assertTrue(sandboxAgg.project.isSandbox)
        // Confirm seeded H-01 duplicate exists and 1-tap cleanup resolves it neutrally
        val healthReport = com.workshop.ledger.domain.StayarHealthAndSettlement.sanityCheckV2(sandboxAgg)
        val h01Rule = healthReport.rules.first { it.code == "H-01" }
        assertEquals(1, h01Rule.orphanCount)

        val res = repo.applyHealthCleanup(sandboxId, listOf(h01Rule.issueKey))
        assertEquals(1, res.appliedCount)
        assertEquals("neutral", res.effect)

        val afterCleanupHealth = com.workshop.ledger.domain.StayarHealthAndSettlement.sanityCheckV2(repo.getProjectAggregate(sandboxId)!!)
        assertEquals(0, afterCleanupHealth.rules.first { it.code == "H-01" }.orphanCount)

        val exitedTo = repo.exitSandboxTour()
        assertEquals("prj_sample", exitedTo)
        assertEquals("prj_sample", repo.getAppPrefs().activeProjectId)
        assertNull(repo.getProjectAggregate(sandboxId))
    }

    @Test
    fun `pin pbkdf2 stepped lockout and recovery code reset work deterministically`() = runBlocking {
        val pinRes = repo.setPin("1404")!!
        assertEquals(12, pinRes.recoveryCode.length)
        assertTrue(repo.verifyPinWithLockout("1404", nowMillis = 1_000L).success)

        // 4 fails -> no lockout yet
        repeat(4) { i ->
            val r = repo.verifyPinWithLockout("0000", nowMillis = 2_000L + i)
            assertFalse(r.success)
            assertEquals(0L, r.lockedRemainingMs)
        }
        // 5th fail -> 30s lockout
        val fail5 = repo.verifyPinWithLockout("0000", nowMillis = 10_000L)
        assertEquals(5, fail5.failedCount)
        assertEquals(30_000L, fail5.lockedRemainingMs)

        // Attempt during lock fails immediately with remaining time even with correct PIN
        val duringLock = repo.verifyPinWithLockout("1404", nowMillis = 25_000L)
        assertFalse(duringLock.success)
        assertTrue(duringLock.lockedRemainingMs > 0L)

        // 6th fail after 30s -> 60s
        val fail6 = repo.verifyPinWithLockout("0000", nowMillis = 41_000L)
        assertEquals(60_000L, fail6.lockedRemainingMs)

        // Recovery code resets PIN cleanly
        assertFalse(repo.resetPinWithRecoveryCode("WRONG123", "9999"))
        assertTrue(repo.resetPinWithRecoveryCode(pinRes.recoveryCode, "2580"))
        assertTrue(repo.verifyPinWithLockout("2580", nowMillis = 200_000L).success)
    }

    @Test
    fun `payout validates cheque status preserves master_share and backup updates lastBackupAt with diff preview`() = runBlocking {
        repo.ensureBootstrapped()
        val pid = "prj_sample"

        // Cheque without status rejected
        val chequeErr = runCatching {
            repo.upsertPayout(pid, null, "2025-03-20", "usr_ali", 500_000L, "چک", true, method = "cheque", checkStatus = null)
        }.exceptionOrNull()
        assertEquals(DomainStrings.V_CHEQUE_STATUS, chequeErr?.message)

        // Cheque with pending status saved cleanly
        val (chequeId, _) = repo.upsertPayout(pid, null, "2025-03-20", "usr_ali", 500_000L, "چک", true, method = "cheque", checkStatus = "pending")
        assertEquals("cheque", db.dao().getPayout(pid, chequeId)!!.method)
        assertEquals("pending", db.dao().getPayout(pid, chequeId)!!.checkStatus)

        // Master payout (master_share from Hassan to Reza) preserved cleanly
        val (masterPayId, _) = repo.upsertPayout(
            pid, null, "2025-03-20", "usr_reza", 400_000L, "برداشت از سهم", true,
            payerId = "usr_hassan", payoutMode = "master_share", method = "card"
        )
        assertEquals("master_share", db.dao().getPayout(pid, masterPayId)!!.payoutMode)
        assertEquals("usr_hassan", db.dao().getPayout(pid, masterPayId)!!.payerId)

        // Backup updates lastBackupAt and builds diff preview
        val zip = repo.exportFullZipBytes()
        assertNotNull(repo.getAppPrefs().lastBackupAt)
        val dry = repo.dryRunBackup(zip, "full.zip")
        val diff = repo.buildBackupDiffPreview(dry.projects, mergeMode = true)
        assertEquals(1, diff.currentProjectCount)
        assertEquals(1, diff.incomingProjectCount)
    }

    @Test
    fun `pin upgrades legacy hash to v2 600k and persists auto-lock timeout`() = runBlocking {
        prefsStore.importLegacyJsonPrefs(
            mapOf("pinSha256" to "\"${AppPrefsStore.hashPinLegacy("4321")}\"")
        )
        assertTrue(prefsStore.getPrefs().hasPin)

        // Verifying legacy PIN auto-upgrades storage format to v2$600000$...
        assertTrue(prefsStore.verifyPinWithLockout("4321", nowMillis = 1_000L).success)
        assertTrue(prefsStore.verifyPinWithLockout("4321", nowMillis = 2_000L).success)

        // Setting pinAutoLockMinutes clamps invalid values to 0 and persists valid presets
        repo.setPinAutoLockMinutes(5)
        assertEquals(5, repo.getAppPrefs().pinAutoLockMinutes)
        repo.setPinAutoLockMinutes(99)
        assertEquals(0, repo.getAppPrefs().pinAutoLockMinutes)
    }

    @Test
    fun `storage stats detects and cleans orphan blobs and getRevertConflicts reports newer entity commits`() = runBlocking {
        repo.ensureBootstrapped()
        val pid = "prj_sample"

        // Create an orphan file directly under attachments/prj_sample/
        val orphanDir = File(sandboxDir, "attachments/$pid").apply { mkdirs() }
        val orphanFile = File(orphanDir, "orphan_blob.jpg").apply { writeBytes(ByteArray(2048) { 7 }) }
        assertTrue(orphanFile.exists())

        val beforeStats = repo.getStorageStats()
        assertEquals(1, beforeStats.orphanFileCount)
        assertTrue(beforeStats.orphanBytes >= 2048L)

        val cleaned = repo.cleanOrphanAttachments()
        assertEquals(1, cleaned)
        assertFalse(orphanFile.exists())

        val afterStats = repo.getStorageStats()
        assertEquals(0, afterStats.orphanFileCount)
        assertEquals(0L, afterStats.orphanBytes)

        // Create an expense, then update it -> CREATE audit entry has newer UPDATE conflict
        val (expId, _) = repo.upsertExpense(pid, null, "2025-03-21", "مصالح اولیه", "cat_1", "shared", "150000")
        repo.upsertExpense(pid, expId, "2025-03-21", "مصالح ویرایش‌شده", "cat_1", "shared", "250000")
        val history = db.dao().getAuditLog(pid).filter { it.entityId == expId }.sortedBy { it.at }
        assertTrue(history.size >= 2)
        val firstAuditId = history.first().id
        val conflicts = repo.getRevertConflicts(pid, firstAuditId)
        assertTrue(conflicts.isNotEmpty())
        assertEquals(history.last().id, conflicts.last().id)
    }
}
