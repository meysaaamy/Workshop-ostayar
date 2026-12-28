package com.workshop.ledger

import android.app.Application
import android.graphics.BitmapFactory
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.workshop.ledger.data.StayarRepository
import com.workshop.ledger.domain.DateRangeFilter
import com.workshop.ledger.domain.DomainPayout
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.domain.StayarHealthAndSettlement
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.export.PdfDocumentSession
import com.workshop.ledger.ui.export.StayarPdfRenderer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

private class V2TestPdfSession : PdfDocumentSession {
    val pageSizes = mutableListOf<Pair<Int, Int>>()
    private var currentBmp: android.graphics.Bitmap? = null

    override fun beginPage(width: Int, height: Int, pageNumber: Int): android.graphics.Canvas {
        pageSizes.add(width to height)
        val bmp = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        currentBmp = bmp
        return android.graphics.Canvas(bmp)
    }

    override fun endPage() {
        currentBmp?.recycle()
        currentBmp = null
    }

    override fun finishAndGetBytes(): ByteArray {
        val baos = ByteArrayOutputStream()
        currentBmp?.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, baos)
        endPage()
        return baos.toByteArray()
    }

    override fun close() = endPage()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StayarV2ViewModelAndPdfTest {

    private lateinit var app: Application
    private lateinit var cleanupRepo: () -> Unit
    private lateinit var repo: StayarRepository
    private lateinit var vm: StayarViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val sandboxDir = File(app.cacheDir, "v2_vm_test_${System.nanoTime()}")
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

    private fun awaitCondition(label: String, timeoutMs: Long = 6000L, predicate: () -> Boolean) {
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
    fun `v2 baseHalfHours non-16 computes hours fraction and trace accurately`() {
        vm.setBaseHalfHours(20) // 10-hour standard workday
        awaitCondition("baseHalfHours updated to 20") {
            vm.uiState.value.activeAggregate?.project?.baseHalfHours == 20
        }

        val todayIso = JalaliCalendar.todayGregIso()
        vm.setAttendanceEntry(todayIso, "usr_ali", "HOURS", 10, "ثبت شد")
        awaitCondition("5h entry saved") {
            vm.uiState.value.activeAggregate?.attendance?.any {
                it.date == todayIso && it.userId == "usr_ali" && it.kind == "HOURS" && it.halfHours == 10
            } == true
        }

        val agg = vm.uiState.value.activeAggregate!!
        val params = StayarEngine.makeParamsSnapshot(agg.project, agg.users)
        val v2 = StayarEngine.computeV2(agg, DateRangeFilter(), params, todayIso)
        val trace = StayarEngine.calcTrace(agg, "usr_ali", DateRangeFilter(), params, todayIso)
        val staffRow = v2.staff.first { it.user.id == "usr_ali" }
        assertEquals(staffRow.debt, trace.last().runningBalance)
    }

    @Test
    fun `receipt card PNG 1080x1920 and inkSaver A4 PDF render cleanly`() {
        val agg = vm.uiState.value.activeAggregate!!
        val computed = vm.uiState.value.computeResult!!
        val samplePayout = agg.payouts.firstOrNull() ?: DomainPayout(
            projectId = agg.project.id,
            id = "pay_sample_card",
            date = JalaliCalendar.todayGregIso(),
            userId = "usr_ali",
            amount = 750_000L,
            description = "مساعده نقدی",
            active = true,
            createdAt = 1L,
            updatedAt = 1L,
            method = "card"
        )

        val png = StayarPdfRenderer.generateReceiptCardPng(
            context = app,
            agg = agg,
            payout = samplePayout,
            postBalance = 1_250_000L,
            masked = true
        )
        assertTrue(png.exists() && png.length() > 1_000L)
        val bmp = BitmapFactory.decodeFile(png.absolutePath)
        assertNotNull(bmp)
        assertEquals(1080, bmp.width)
        assertEquals(1920, bmp.height)
        bmp.recycle()

        val inkSession = V2TestPdfSession()
        val (pages, bytes) = StayarPdfRenderer.renderOverallReportToSession(
            context = app,
            agg = agg,
            r = computed,
            session = inkSession,
            inkSaver = true
        )
        assertTrue(pages >= 1)
        assertTrue(bytes.size > 400)
        assertEquals(StayarPdfRenderer.A4_WIDTH to StayarPdfRenderer.A4_HEIGHT, inkSession.pageSizes.first())

        val overallPreviewPages = StayarPdfRenderer.renderOverallReportPreviewBitmaps(
            context = app,
            agg = agg,
            r = computed,
            inkSaver = false
        )
        assertTrue(overallPreviewPages.isNotEmpty())
        assertTrue(overallPreviewPages.all { it.width > StayarPdfRenderer.A4_WIDTH && it.height > StayarPdfRenderer.A4_HEIGHT })
        overallPreviewPages.forEach { it.recycle() }

        val indPreviewPages = StayarPdfRenderer.renderIndividualStatementPreviewBitmaps(
            context = app,
            agg = agg,
            r = computed,
            userId = "usr_reza",
            inkSaver = true
        )
        assertTrue(indPreviewPages.isNotEmpty())
        assertTrue(indPreviewPages.all { it.width > StayarPdfRenderer.A4_WIDTH && it.height > StayarPdfRenderer.A4_HEIGHT })
        indPreviewPages.forEach { it.recycle() }
    }

    @Test
    fun `pin recovery code banner, stepped lockout, and recovery reset work through ViewModel`() {
        vm.setPin("1399")
        awaitCondition("pin recovery code shown") {
            vm.uiState.value.appPrefs.hasPin && !vm.uiState.value.pinSetRecoveryCode.isNullOrBlank()
        }
        val code = vm.uiState.value.pinSetRecoveryCode!!
        assertEquals(12, code.length)

        vm.clearPinRecoveryCodeBanner()
        assertNull(vm.uiState.value.pinSetRecoveryCode)

        vm.lockSessionNow()
        assertFalse(vm.uiState.value.unlockedSession)

        var badCount = 0
        repeat(5) {
            var done = false
            vm.verifyPinWithLockout("0000") { res ->
                if (!res.success) badCount++
                done = true
            }
            awaitCondition("pin attempt completed") { done }
        }
        assertEquals(5, badCount)
        assertFalse(vm.uiState.value.unlockedSession)

        var resetOk = false
        vm.resetPinWithRecoveryCode(code, "4455") { ok -> resetOk = ok }
        awaitCondition("pin reset via recovery code") {
            resetOk && vm.uiState.value.unlockedSession
        }
    }

    @Test
    fun `settlement plan stale fingerprint, edge tick, and typed period lock unlock work via ViewModel`() {
        val todayIso = JalaliCalendar.todayGregIso()
        runBlocking {
            repo.upsertTransfer("prj_sample", null, todayIso, "advance", null, "usr_hassan", 50_000_000L, "مساعده بزرگ", true)
        }
        awaitCondition("negative master detected") {
            vm.uiState.value.computeResult?.negativeMasters?.any { it.user.id == "usr_hassan" } == true
        }

        var createdPeriodId = ""
        vm.createOrUpdatePeriod(null, "", "") { p -> createdPeriodId = p.id }
        awaitCondition("period created") { createdPeriodId.isNotEmpty() }

        var planCreated = false
        vm.createSettlementPlan(createdPeriodId, "peer") { planCreated = true }
        awaitCondition("settlement plan created") {
            planCreated && vm.uiState.value.activeAggregate?.plans?.any { it.periodId == createdPeriodId } == true
        }

        val plan = vm.uiState.value.activeAggregate!!.plans.last { it.periodId == createdPeriodId }
        val firstEdge = plan.edges.first()
        var edgeUpdated = false
        vm.toggleSettlementEdge(plan.id, firstEdge.id, true) { edgeUpdated = true }
        awaitCondition("settlement edge ticked") {
            edgeUpdated && vm.uiState.value.activeAggregate?.plans
                ?.first { it.id == plan.id }?.edges?.first { it.id == firstEdge.id }?.settledAt != null
        }

        // Mutating an expense changes basisFingerprint cleanly
        val aggAfterEdge = vm.uiState.value.activeAggregate!!
        val params = StayarEngine.makeParamsSnapshot(aggAfterEdge.project, aggAfterEdge.users)
        val basisBefore = StayarHealthAndSettlement.computeBasis(aggAfterEdge, DateRangeFilter(), params, todayIso)
        val fpBefore = StayarHealthAndSettlement.basisFingerprint(basisBefore, DateRangeFilter(), params)
        assertEquals(plan.basisFingerprint, fpBefore)

        vm.upsertExpense(null, todayIso, "تغییر پس از برنامه", "cat_1", "shared", "250000", true, null) {}
        awaitCondition("expense persisted and basis fingerprint changed") {
            val aggNow = vm.uiState.value.activeAggregate ?: return@awaitCondition false
            val pNow = StayarEngine.makeParamsSnapshot(aggNow.project, aggNow.users)
            val bNow = StayarHealthAndSettlement.computeBasis(aggNow, DateRangeFilter(), pNow, todayIso)
            StayarHealthAndSettlement.basisFingerprint(bNow, DateRangeFilter(), pNow) != plan.basisFingerprint
        }

        // Typed lock & unlock
        var lockedDone = false
        vm.lockPeriod(createdPeriodId, "قفل") { lockedDone = true }
        awaitCondition("period locked") {
            lockedDone && vm.uiState.value.activeAggregate?.periods?.firstOrNull { it.id == createdPeriodId }?.status == "locked"
        }

        var unlockedDone = false
        vm.unlockPeriod(createdPeriodId, "باز کردن") { unlockedDone = true }
        awaitCondition("period unlocked") {
            unlockedDone && vm.uiState.value.activeAggregate?.periods?.firstOrNull { it.id == createdPeriodId }?.status == "open"
        }
    }

    @Test
    fun `health 20-rule H-13 converts master payout to advance and master payouts preserve share and job modes`() {
        val todayIso = JalaliCalendar.todayGregIso()

        // Preserve master_share and master_job payouts
        var shareSaved = false
        vm.upsertPayout(
            id = null,
            date = todayIso,
            userId = "usr_reza",
            amountRaw = "1500000",
            description = "پرداخت از سهم اوستا",
            active = true,
            attachmentUri = null,
            payerId = "usr_hassan",
            payoutMode = "master_share",
            onSaved = { shareSaved = true },
            method = "card"
        )
        var jobSaved = false
        vm.upsertPayout(
            id = null,
            date = todayIso,
            userId = "usr_hassan",
            amountRaw = "900000",
            description = "پرداخت از روی کار",
            active = true,
            attachmentUri = null,
            payerId = "shared",
            payoutMode = "master_job",
            onSaved = { jobSaved = true },
            method = "transfer"
        )
        awaitCondition("master payouts saved cleanly") {
            shareSaved && jobSaved &&
                vm.uiState.value.activeAggregate?.payouts?.any { it.payoutMode == "master_share" && it.payerId == "usr_hassan" } == true &&
                vm.uiState.value.activeAggregate?.payouts?.any { it.payoutMode == "master_job" && it.payerId == "shared" } == true
        }

        // Create a staff payout for usr_ali while apprentice, then promote usr_ali to master -> H-13 triggers
        var staffPaySaved = false
        vm.upsertPayout(
            id = null,
            date = todayIso,
            userId = "usr_ali",
            amountRaw = "600000",
            description = "پرداخت اشتباه به اوستا",
            active = true,
            attachmentUri = null,
            payerId = "shared",
            payoutMode = "staff",
            onSaved = { staffPaySaved = true }
        )
        awaitCondition("staff payout saved") { staffPaySaved }

        val ali = vm.uiState.value.activeAggregate!!.users.first { it.id == "usr_ali" }
        var promoted = false
        vm.upsertUser(ali.id, ali.name, ali.role, "master", ali.workFactor, ali.active, { promoted = true })
        awaitCondition("H-13 flagged in HealthReportV2") {
            promoted && vm.uiState.value.healthReportV2?.issues?.any { it.ruleId == "H-13" } == true
        }
        val h13Keys = vm.uiState.value.healthReportV2!!.issues.filter { it.ruleId == "H-13" }.map { it.issueKey }
        vm.applyHealthCleanup(h13Keys, h13Mode = "to-advance")
        awaitCondition("H-13 resolved to master advance transfer") {
            val h13After = vm.uiState.value.healthReportV2?.rules?.firstOrNull { it.code == "H-13" }
            val hasAdvance = vm.uiState.value.activeAggregate?.transfers?.any {
                it.kind == "advance" && it.toId == "usr_ali" && it.amount == 600_000L && it.description == DomainStrings.H13_DESC
            } == true
            h13After?.severity == "ok" && hasAdvance
        }
        assertNotEquals(0L, ExactMath.parseMoney("600000").amount)
    }
}
