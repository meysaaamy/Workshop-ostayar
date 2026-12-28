package com.workshop.ledger

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.workshop.ledger.data.StayarRepository
import com.workshop.ledger.domain.DomainAttendance
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.screens.attBadgeText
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Phase3ViewModelAndUiLogicTest {

    private lateinit var app: Application
    private lateinit var cleanupRepo: () -> Unit
    private lateinit var repo: StayarRepository
    private lateinit var vm: StayarViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val sandboxDir = File(app.cacheDir, "phase3_vm_test_${System.nanoTime()}")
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
    fun `app resources and initial state match Stayar Persian identity`() {
        assertEquals("اوستاغلام", app.getString(R.string.app_name))
        val state = vm.uiState.value
        assertEquals("prj_sample", state.activeAggregate?.project?.id)
        assertTrue(state.unlockedSession)
        assertTrue(state.showFirstLaunchChooser)
        assertEquals("light", state.appPrefs.theme)
        assertEquals(130, state.appPrefs.textScalePct)
        assertEquals("M", state.appPrefs.density)
        assertNotNull(state.computeResult)
    }

    @Test
    fun `navigation history and first launch empty project creation work`() {
        vm.navigateTo(NavKey.EXPENSES)
        vm.navigateTo(NavKey.DASHBOARD)
        assertEquals(NavKey.DASHBOARD, vm.uiState.value.activeNav)
        assertTrue(vm.navigateBack())
        assertEquals(NavKey.EXPENSES, vm.uiState.value.activeNav)
        assertTrue(vm.navigateBack())
        assertEquals(NavKey.TODAY, vm.uiState.value.activeNav)
        assertFalse(vm.navigateBack())

        vm.createEmptyFirstLaunchProject()
        awaitCondition("empty project created and activated") {
            !vm.uiState.value.showFirstLaunchChooser &&
                vm.uiState.value.projects.size == 2 &&
                vm.uiState.value.activeAggregate?.project?.name == "کارگاه من"
        }
    }

    @Test
    fun `attendance 1-tap update, hourly entry, period lock guard, and undo restore work`() {
        val todayIso = JalaliCalendar.todayGregIso()
        vm.setAttendanceEntry(
            dateIso = todayIso,
            userId = "usr_ali",
            kind = "HOURS",
            halfHours = 19,
            successMsg = "ساعت کاری ثبت شد"
        )
        awaitCondition("hourly attendance stored") {
            vm.uiState.value.activeAggregate?.attendance?.any {
                it.date == todayIso && it.userId == "usr_ali" && it.kind == "HOURS" && it.halfHours == 19
            } == true
        }

        // Lock period and verify UI mutation is blocked with exact Persian message
        vm.setProjectLocked(true)
        awaitCondition("project locked") {
            vm.uiState.value.activeAggregate?.project?.locked == true
        }

        var savedCallbackCalled = false
        vm.upsertExpense(
            id = null,
            date = todayIso,
            description = "سیمان تست قفل",
            categoryId = "cat_1",
            payerId = "shared",
            amountRaw = "250000",
            active = true,
            attachmentUri = null
        ) { savedCallbackCalled = true }

        awaitCondition("lock error toast shown") {
            vm.uiState.value.toast?.isError == true &&
                vm.uiState.value.toast?.message == DomainConstants.PERIOD_LOCK_MSG
        }
        assertFalse(savedCallbackCalled)

        // Unlock and perform expense + soft-void + undo
        vm.setProjectLocked(false)
        awaitCondition("project unlocked") {
            vm.uiState.value.activeAggregate?.project?.locked == false
        }

        vm.upsertExpense(
            id = null,
            date = todayIso,
            description = "خرید مصالح فاز ۳",
            categoryId = "cat_1",
            payerId = "shared",
            amountRaw = "۱٬۵۰۰٬۰۰۰",
            active = true,
            attachmentUri = null
        ) { savedCallbackCalled = true }

        awaitCondition("expense persisted") {
            savedCallbackCalled &&
                vm.uiState.value.activeAggregate?.expenses?.any { it.description == "خرید مصالح فاز ۳" && it.voidedAt == null } == true
        }

        val added = vm.uiState.value.activeAggregate!!.expenses.first { it.description == "خرید مصالح فاز ۳" }
        vm.softVoidEntity("expense", added.id, "حذف شد", enableUndo = true)
        awaitCondition("expense soft voided with undo token") {
            val exp = vm.uiState.value.activeAggregate?.expenses?.firstOrNull { it.id == added.id }
            exp?.voidedAt != null && vm.uiState.value.toast?.undoAuditId != null
        }

        val voidAuditId = vm.uiState.value.toast!!.undoAuditId!!
        vm.undoOrRestoreAudit(voidAuditId)
        awaitCondition("expense restored via undo") {
            vm.uiState.value.activeAggregate?.expenses?.firstOrNull { it.id == added.id }?.voidedAt == null
        }
    }

    @Test
    fun `prepareSettleToPeer pre-fills highest-balance peer master and navigates to payouts`() {
        vm.prepareSettleToPeer(fromMasterId = "usr_hassan", amount = 750_000L)
        val state = vm.uiState.value
        assertEquals(NavKey.PAYOUTS, state.activeNav)
        assertEquals(NavKey.PAYOUTS, NavKey.fromId("transfers"))
        assertNotNull(state.pendingPeerTransfer)
        assertEquals("usr_hassan", state.pendingPeerTransfer?.fromId)
        assertEquals("usr_reza", state.pendingPeerTransfer?.toId)
        assertEquals(750_000L, state.pendingPeerTransfer?.amount)
    }

    @Test
    fun `UI badge, Jalali formatting, and money input parsing helpers remain exact`() {
        assertEquals("ثبت‌نشده", attBadgeText(null))
        assertEquals("کامل (۱)", attBadgeText(DomainAttendance("p", "2025-03-20", "u", "FULL", 16)))
        assertEquals("نصفه (۰٫۵)", attBadgeText(DomainAttendance("p", "2025-03-20", "u", "HALF", 8)))
        assertEquals("غایب (۰)", attBadgeText(DomainAttendance("p", "2025-03-20", "u", "ABSENT", 0)))
        assertEquals("۹٫۵ ساعت", attBadgeText(DomainAttendance("p", "2025-03-20", "u", "HOURS", 19)))

        val parsed = ExactMath.parseMoney("۲٬۵۰۰٬۰۰۰")
        assertEquals(2_500_000L, parsed.amount)
        assertEquals("۲٬۵۰۰٬۰۰۰", parsed.formattedFa)
        assertEquals("۱۴۰۴/۰۱/۰۱", JalaliCalendar.formatJalaliDisplay("2025-03-21"))
    }

    @Test
    fun `rapid multi-worker attendance entries preserve exact wages, undo toast, and celebration without race`() {
        val todayIso = JalaliCalendar.todayGregIso()
        val yesterdayIso = JalaliCalendar.addDaysGregIso(todayIso, -1)
        val initialCompute = vm.uiState.value.computeResult!!
        val aliBefore = initialCompute.staff.first { it.user.id == "usr_ali" }.entitled
        val mehdiBefore = initialCompute.staff.first { it.user.id == "usr_mehdi" }.entitled

        // Fire two attendance updates back-to-back across two workers:
        // usr_ali on yesterday shifts from HALF -> FULL (+675,000), usr_mehdi on today shifts from unset -> FULL (+950,000)
        vm.setAttendanceEntry(yesterdayIso, "usr_ali", "FULL", 16, "حاضر کامل علی")
        vm.setAttendanceEntry(todayIso, "usr_mehdi", "FULL", 16, "حاضر کامل مهدی")

        var sawCelebration = false
        awaitCondition("both rapid attendance entries computed accurately") {
            if (vm.celebrateUserIdState.value != null) sawCelebration = true
            val agg = vm.uiState.value.activeAggregate ?: return@awaitCondition false
            val comp = vm.uiState.value.computeResult ?: return@awaitCondition false
            val aliUpdated = agg.attendance.any { it.date == yesterdayIso && it.userId == "usr_ali" && it.kind == "FULL" && it.voidedAt == null }
            val mehdiUpdated = agg.attendance.any { it.date == todayIso && it.userId == "usr_mehdi" && it.kind == "FULL" && it.voidedAt == null }
            val aliNow = comp.staff.first { it.user.id == "usr_ali" }.entitled
            val mehdiNow = comp.staff.first { it.user.id == "usr_mehdi" }.entitled
            aliUpdated && mehdiUpdated && aliNow == aliBefore + 675_000L && mehdiNow == mehdiBefore + 950_000L
        }

        // Wait for Robolectric main looper delayed task (delay(520L)) to clear celebration pulse
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(600L, java.util.concurrent.TimeUnit.MILLISECONDS)
        awaitCondition("celebration pulse resets cleanly", timeoutMs = 2000L) {
            if (vm.celebrateUserIdState.value != null) sawCelebration = true
            vm.celebrateUserIdState.value == null
        }
        assertTrue("Expected attendance celebration pulse to fire on entitled increase", sawCelebration)
        assertNotNull(vm.toastState.value?.undoAuditId)

        // Exact parity with standalone engine computation
        val latestAgg = vm.uiState.value.activeAggregate!!
        val directCompute = com.workshop.ledger.domain.StayarEngine.compute(latestAgg)
        assertEquals(directCompute, vm.uiState.value.computeResult)

        // Recording ABSENT does not celebrate and sets tutorial signal
        vm.setAttendanceEntry(todayIso, "usr_mehdi", "ABSENT", 0, "غایب")
        awaitCondition("absent recorded and tutorial signal emitted") {
            val comp = vm.uiState.value.computeResult
            val mehdiAfterAbsent = comp?.staff?.first { it.user.id == "usr_mehdi" }?.entitled
            "att_absent_recorded" in vm.uiState.value.tutorialSessionSignals &&
                mehdiAfterAbsent != null &&
                mehdiAfterAbsent < mehdiBefore + 950_000L
        }
    }

    @Test
    fun `rapid consecutive mutations coalesce debounced health checks and health navigation flushes immediately`() {
        val todayIso = JalaliCalendar.todayGregIso()
        awaitCondition("initial health report computed on project load") {
            vm.healthReportV2State.value != null
        }
        val baselineEvals = vm.healthCheckEvalCount.get()

        // Fire 5 rapid attendance edits within <100ms while on Today screen
        val dates = (0..4).map { JalaliCalendar.addDaysGregIso(todayIso, -it) }
        dates.forEachIndexed { idx, d ->
            vm.setAttendanceEntry(d, "usr_mehdi", if (idx % 2 == 0) "FULL" else "HALF", if (idx % 2 == 0) 16 else 8, "ثبت سریع $idx")
        }

        // ComputeResult and activeAggregate update without waiting 500ms for health check
        awaitCondition("all 5 attendance records committed to activeAggregate") {
            val att = vm.dataState.value.activeAggregate?.attendance ?: return@awaitCondition false
            dates.all { d -> att.any { it.date == d && it.userId == "usr_mehdi" && it.voidedAt == null } }
        }

        // Wait past 500ms debounce and verify healthCheckEvalCount coalesced (< 5 evals) and chrome badge matches report
        awaitCondition("debounced health report settles for latest aggregate", timeoutMs = 4000L) {
            val latestAgg = vm.dataState.value.activeAggregate ?: return@awaitCondition false
            val report = vm.healthReportV2State.value ?: return@awaitCondition false
            val allStored = dates.all { d ->
                latestAgg.attendance.any { it.date == d && it.userId == "usr_mehdi" && it.voidedAt == null }
            }
            allStored &&
                vm.chromeState.value.healthBadgeCount == report.badgeCount &&
                vm.healthCheckEvalCount.get() > baselineEvals
        }
        val evalsDelta = vm.healthCheckEvalCount.get() - baselineEvals
        assertTrue("Expected 5 rapid edits to coalesce (<5 evals, got $evalsDelta)", evalsDelta in 1..2)

        // Now add an orphan attendance record (H-05) and immediately navigate to HealthScreen;
        // immediate navigation must flush without showing stale healthy rule 5
        kotlinx.coroutines.runBlocking {
            repo.setAttendanceEntry("prj_sample", todayIso, "usr_nonexistent_p03", "FULL", 16)
        }
        vm.navigateTo(NavKey.HEALTH)
        awaitCondition("navigating to HealthScreen flushes latest H-05 issue promptly", timeoutMs = 4000L) {
            val rule5 = vm.healthReportV2State.value?.rules?.firstOrNull { it.code == "H-05" }
            rule5 != null && rule5.orphanCount >= 1 && vm.chromeState.value.healthBadgeCount == vm.healthReportV2State.value?.badgeCount
        }
    }
}
