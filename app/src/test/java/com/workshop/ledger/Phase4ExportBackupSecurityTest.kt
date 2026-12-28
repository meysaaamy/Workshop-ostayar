package com.workshop.ledger

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.workshop.ledger.data.SafAutoBackupManager
import com.workshop.ledger.data.StayarRepository
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.DomainWage
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.export.PdfDocumentSession
import com.workshop.ledger.ui.export.StayarPdfRenderer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

private class TestBitmapA4Session : PdfDocumentSession {
    val pageSizes = mutableListOf<Pair<Int, Int>>()
    private var currentBmp: Bitmap? = null

    override fun beginPage(width: Int, height: Int, pageNumber: Int): Canvas {
        pageSizes.add(width to height)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        currentBmp = bmp
        return Canvas(bmp)
    }

    override fun endPage() {
        currentBmp?.recycle()
        currentBmp = null
    }

    override fun finishAndGetBytes(): ByteArray {
        val baos = ByteArrayOutputStream()
        currentBmp?.compress(Bitmap.CompressFormat.PNG, 90, baos)
        endPage()
        return baos.toByteArray()
    }

    override fun close() = endPage()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Phase4ExportBackupSecurityTest {

    private lateinit var app: Application
    private lateinit var cleanupRepo: () -> Unit
    private lateinit var repo: StayarRepository
    private lateinit var vm: StayarViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val sandboxDir = File(app.cacheDir, "phase4_test_${System.nanoTime()}")
        val pair = StayarRepository.createInMemoryForTesting(app, sandboxDir)
        repo = pair.first
        cleanupRepo = pair.second
        vm = StayarViewModel(application = app, repo = repo)
        awaitCondition("initial aggregate loaded") {
            !vm.uiState.value.isLoading && vm.uiState.value.activeAggregate != null
        }
    }

    @After
    fun tearDown() {
        cleanupRepo()
    }

    private fun awaitCondition(label: String, timeoutMs: Long = 5000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            Thread.sleep(20L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Timed out waiting for: $label", predicate())
    }

    @Test
    fun `vector A4 PDF pagination and PNG exports and UTF-8 BOM CSVs produce valid output`() {
        val agg = vm.uiState.value.activeAggregate!!
        val computed = vm.uiState.value.computeResult!!

        // Standard overall report layout & A4 page bounds
        val stdSession = TestBitmapA4Session()
        val (stdPages, stdBytes) = StayarPdfRenderer.renderOverallReportToSession(app, agg, computed, stdSession)
        assertEquals(1, stdPages)
        assertTrue(stdBytes.size > 500)
        assertEquals(StayarPdfRenderer.A4_WIDTH to StayarPdfRenderer.A4_HEIGHT, stdSession.pageSizes.first())

        // Multi-page pagination check with 45 apprentices
        val extraUsers = (1..45).map { idx ->
            DomainUser(
                projectId = agg.project.id,
                id = "usr_extra_$idx",
                name = "کارگر نمونه شماره $idx کارگاه",
                role = "برشکار",
                type = "apprentice",
                workFactor = "1",
                active = true,
                createdAt = 1_700_000_000_000L
            )
        }
        val extraWages = extraUsers.mapIndexed { idx, u ->
            DomainWage(agg.project.id, "wg_extra_$idx", u.id, 1_100_000L, "2024-01-01")
        }
        val largeAgg = agg.copy(
            users = agg.users + extraUsers,
            wages = agg.wages + extraWages
        )
        val largeComputed = StayarEngine.compute(largeAgg)
        val multiSession = TestBitmapA4Session()
        val (multiPages, _) = StayarPdfRenderer.renderOverallReportToSession(app, largeAgg, largeComputed, multiSession)
        assertTrue("Expected multi-page A4 layout (>= 2 pages), got $multiPages", multiPages >= 2)
        assertTrue(multiSession.pageSizes.all { it == StayarPdfRenderer.A4_WIDTH to StayarPdfRenderer.A4_HEIGHT })

        // Individual statement layout & PNG export
        val indSession = TestBitmapA4Session()
        val (indPages, indBytes) = StayarPdfRenderer.renderIndividualStatementToSession(app, agg, computed, "usr_reza", indSession)
        assertEquals(1, indPages)
        assertTrue(indBytes.size > 300)

        val indPng = StayarPdfRenderer.generateIndividualStatementPng(app, agg, computed, "usr_reza")
        assertTrue(indPng.exists() && indPng.length() > 500)
        val pngHdr = indPng.readBytes().copyOfRange(0, 4)
        assertEquals(0x89.toByte(), pngHdr[0])
        assertEquals('P'.code.toByte(), pngHdr[1])
        assertEquals('N'.code.toByte(), pngHdr[2])
        assertEquals('G'.code.toByte(), pngHdr[3])

        // CSV UTF-8 BOM + Export timestamp update
        val (finName, finBytes) = runBlocking { vm.backupOps.buildFinancialReportCsvBytes() }
        assertTrue(finName.endsWith(".csv"))
        assertEquals(0xEF.toByte(), finBytes[0])
        assertEquals(0xBB.toByte(), finBytes[1])
        assertEquals(0xBF.toByte(), finBytes[2])
        val finText = String(finBytes, Charsets.UTF_8)
        assertTrue(finText.contains("گزارش جامع مالی"))

        val (_, audBytes) = runBlocking { vm.backupOps.buildDetailedAuditCsvBytes() }
        assertEquals(0xEF.toByte(), audBytes[0])
        assertEquals(0xBB.toByte(), audBytes[1])
        assertEquals(0xBF.toByte(), audBytes[2])

        awaitCondition("export timestamp recorded") {
            vm.uiState.value.appPrefs.lastExport != null
        }
    }

    @Test
    fun `encrypted backup export, dry-run validation, merge and replace_all restore work via ViewModel`() {
        val (zipName, encryptedZip) = runBlocking { vm.backupOps.exportFullZipBytes("St@yar99") }
        assertTrue(zipName.endsWith(".zip"))

        // Missing or wrong password fails dry-run cleanly
        val noPassRes = runBlocking { vm.backupOps.dryRunBackupBytes(encryptedZip, zipName, "") }
        assertTrue(noPassRes.isFailure)
        val wrongPassRes = runBlocking { vm.backupOps.dryRunBackupBytes(encryptedZip, zipName, "wrong") }
        assertTrue(wrongPassRes.isFailure)

        // Correct password passes dry-run with SHA-256 verification
        val okRes = runBlocking { vm.backupOps.dryRunBackupBytes(encryptedZip, zipName, "St@yar99") }
        assertTrue(okRes.isSuccess)
        val parsed = okRes.getOrThrow()
        assertTrue(parsed.valid && parsed.encrypted && parsed.sha256Verified)
        assertEquals(1, parsed.summary.size)

        // Merge as separate project
        var mergeFinished = false
        vm.backupOps.applyBackupRestoreBytes(encryptedZip, zipName, "St@yar99", "merge_project") { ok ->
            mergeFinished = ok
        }
        awaitCondition("merge_project finished") {
            mergeFinished && vm.uiState.value.projects.size == 2
        }

        // Replace all with automatic safety snapshot
        var replaceFinished = false
        vm.backupOps.applyBackupRestoreBytes(encryptedZip, zipName, "St@yar99", "replace_all") { ok ->
            replaceFinished = ok
        }
        awaitCondition("replace_all finished with safety copy") {
            replaceFinished &&
                vm.uiState.value.projects.size == 1 &&
                vm.uiState.value.snapshots.any { it.kind == "recovery" }
        }

        // Manual auto snapshot
        vm.createImmediateAutoSnapshot()
        awaitCondition("manual auto snapshot added") {
            vm.uiState.value.snapshots.any { it.kind == "auto" }
        }
    }

    @Test
    fun `settings mutations, app lock biometric and pin auto-lock, picker suppression, and SAF backup work`() {
        vm.renameActiveProject("کارگاه سه‌طبقه تجریش")
        vm.setOvertimeFactor("1.5")
        vm.setAbsentPenalty("0.5")
        vm.setReportRange("2025-01-01", "2025-12-29")
        vm.setEnableAttachments(false)

        awaitCondition("settings updated") {
            val p = vm.uiState.value.activeAggregate?.project
            p?.name == "کارگاه سه‌طبقه تجریش" &&
                p.overtimeFactor == "1.5" &&
                p.absentPenalty == "0.5" &&
                p.rangeFrom == "2025-01-01" &&
                p.rangeTo == "2025-12-29" &&
                !p.enableAttachments
        }

        // Invalid overtime factor rejected
        vm.setOvertimeFactor("0.5")
        awaitCondition("invalid overtime error toast") {
            vm.uiState.value.toast?.isError == true
        }
        assertEquals("1.5", vm.uiState.value.activeAggregate?.project?.overtimeFactor)

        // App Lock (PIN + Biometric) + picker auto-lock suppression
        vm.setPin("4321")
        vm.setBiometricEnabled(true)
        awaitCondition("pin and biometric saved") {
            vm.uiState.value.appPrefs.hasPin && vm.uiState.value.appPrefs.biometricEnabled
        }

        // Opening system picker does NOT lock app on onStop
        vm.suppressNextAutoLockForPicker()
        vm.onAppBackgrounded()
        assertTrue(vm.uiState.value.unlockedSession)

        // Returning to app and genuinely backgrounding DOES lock app
        vm.clearPickerSuppressionOnResume()
        vm.onAppBackgrounded()
        assertFalse(vm.uiState.value.unlockedSession)

        // Biometric unlock restores session
        vm.unlockWithBiometricSuccess()
        assertTrue(vm.uiState.value.unlockedSession)

        // Background again and unlock with PIN
        vm.onAppBackgrounded()
        assertFalse(vm.uiState.value.unlockedSession)
        var pinFailed = false
        vm.verifyPinAndUnlock("4321") { pinFailed = true }
        awaitCondition("unlocked with PIN") { vm.uiState.value.unlockedSession }
        assertFalse(pinFailed)

        // SAF backup configuration & immediate local snapshot backup run
        vm.configureSafAutoBackup(null, "daily")
        awaitCondition("saf cadence persisted") {
            vm.uiState.value.appPrefs.safBackupCadence == "daily"
        }
        val safOutcome = runBlocking { SafAutoBackupManager.performBackup(app, repo) }
        assertTrue(safOutcome.isSuccess)
        val updatedPrefs = runBlocking { repo.getAppPrefs() }
        assertNotNull(updatedPrefs.lastSafAutoBackupAt)
    }
}
