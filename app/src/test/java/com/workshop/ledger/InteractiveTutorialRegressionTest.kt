package com.workshop.ledger

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.workshop.ledger.data.StayarRepository
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.StayarViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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
class InteractiveTutorialRegressionTest {

    private lateinit var app: Application
    private lateinit var cleanupRepo: () -> Unit
    private lateinit var repo: StayarRepository
    private lateinit var vm: StayarViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val sandboxDir = File(app.cacheDir, "tutorial_reg_test_${System.nanoTime()}")
        val pair = StayarRepository.createInMemoryForTesting(app, sandboxDir)
        repo = pair.first
        cleanupRepo = pair.second
        vm = StayarViewModel(application = app, repo = repo)
        // Cold Robolectric/Room setup on Windows can outlast the per-action timeout.
        awaitCondition("initial aggregate loaded", timeoutMs = 30_000L) {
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
        val state = vm.uiState.value
        assertTrue(
            "Timed out waiting for: $label (project=${state.activeAggregate?.project?.id}, " +
                "step=${state.coachStepIndex}, toast=${state.toast?.message})",
            predicate()
        )
    }

    @Test
    fun `dismissing first launch chooser with sample keeps tourStatus never and hides chooser`() {
        assertTrue(vm.uiState.value.showFirstLaunchChooser)
        assertEquals("never", vm.uiState.value.appPrefs.tourState.status)

        vm.dismissFirstLaunchWithSample()
        awaitCondition("sample dismissed and onboardingCompleted persisted") {
            !vm.uiState.value.showFirstLaunchChooser &&
                vm.uiState.value.appPrefs.onboardingCompleted
        }
        assertEquals("never", vm.uiState.value.appPrefs.tourState.status)

        // Recreating VM must keep chooser hidden and tour unstarted
        val vmRecreated = StayarViewModel(application = app, repo = repo)
        awaitCondition("recreated VM loaded") { !vmRecreated.uiState.value.isLoading }
        assertFalse(vmRecreated.uiState.value.showFirstLaunchChooser)
        assertEquals("never", vmRecreated.uiState.value.appPrefs.tourState.status)
        assertNull(vmRecreated.uiState.value.coachStepIndex)
    }

    @Test
    fun `starting tour preserves onboardingCompleted and restores active step plus route after VM recreation`() {
        vm.dismissFirstLaunchWithSample()
        awaitCondition("first launch dismissed") { !vm.uiState.value.showFirstLaunchChooser }

        vm.launchInteractiveTour(4) // Step 5 -> EXPENSES
        awaitCondition("tour step 5 started in sandbox") {
            vm.uiState.value.coachStepIndex == 4 &&
                vm.uiState.value.activeNav == NavKey.EXPENSES &&
                vm.uiState.value.activeAggregate?.project?.id == StayarRepository.SANDBOX_TOUR_PROJECT_ID &&
                vm.uiState.value.appPrefs.tourState.status == "in-progress" &&
                vm.uiState.value.appPrefs.tourState.step == 5
        }
        assertTrue(vm.uiState.value.appPrefs.onboardingCompleted)
        assertFalse(vm.uiState.value.showFirstLaunchChooser)

        // Recreate VM (simulating process death) -> should restore step 5 & EXPENSES nav, no chooser
        val vmRecreated = StayarViewModel(application = app, repo = repo)
        awaitCondition("recreated VM restores in-progress tour step & nav") {
            !vmRecreated.uiState.value.isLoading &&
                vmRecreated.uiState.value.coachStepIndex == 4 &&
                vmRecreated.uiState.value.activeNav == NavKey.EXPENSES
        }
        assertFalse(vmRecreated.uiState.value.showFirstLaunchChooser)
    }

    @Test
    fun `finishing step 12 in sandbox triggers completion dialog and exitSandboxTour purges all sandboxes`() {
        val initialRealProjectId = vm.uiState.value.activeAggregate!!.project.id
        // Create an extra sandbox via Projects screen flow
        vm.createProject(mode = "sandbox")
        awaitCondition("extra sandbox project created") {
            vm.uiState.value.projects.any { it.isSandbox }
        }
        // Switch back to real project first
        vm.switchProject(initialRealProjectId, "پروژه نمونه")
        awaitCondition("switched back to real project") {
            vm.uiState.value.activeAggregate?.project?.id == initialRealProjectId
        }

        // Launch tour -> enters SANDBOX_TOUR_PROJECT_ID
        vm.launchInteractiveTour(DomainConstants.OB_STEPS.lastIndex)
        awaitCondition("step 12 active in tour sandbox") {
            vm.uiState.value.coachStepIndex == 11 &&
                vm.uiState.value.activeNav == NavKey.REPORTS &&
                vm.uiState.value.activeAggregate?.project?.id == StayarRepository.SANDBOX_TOUR_PROJECT_ID
        }

        // Complete step 12 -> shows sandbox completion dialog
        vm.nextCoachStep()
        awaitCondition("tour finished and sandbox completion dialog shown") {
            vm.uiState.value.coachStepIndex == null &&
                vm.uiState.value.appPrefs.tourState.status == "done" &&
                vm.uiState.value.showSandboxCompletionDialog
        }

        // Exit sandbox -> deletes BOTH prj_sandbox_tour and extra sandbox, returns to real project
        vm.dismissSandboxCompletionDialog()
        vm.exitSandboxTour()
        awaitCondition("all sandboxes cleaned and real project restored") {
            val state = vm.uiState.value
            state.activeAggregate?.project?.id == initialRealProjectId &&
                state.projects.none { it.isSandbox } &&
                !state.showSandboxCompletionDialog
        }
    }

    @Test
    fun `openGuideChapter in real project navigates without falsely marking tour done`() {
        vm.dismissFirstLaunchWithSample()
        awaitCondition("ready") { !vm.uiState.value.showFirstLaunchChooser }

        vm.openGuideChapter(5, NavKey.EXPENSES)
        awaitCondition("chapter 5 navigated") {
            vm.uiState.value.activeNav == NavKey.EXPENSES &&
                vm.uiState.value.appPrefs.tourState.step == 5
        }
        assertEquals("never", vm.uiState.value.appPrefs.tourState.status)
    }

    @Test
    fun `rapid consecutive coach steps remain serialized and land on exact final step`() {
        vm.startCoachTour(0)
        vm.nextCoachStep()
        vm.nextCoachStep()
        vm.nextCoachStep()
        vm.nextCoachStep() // Index 4 -> Step 5 -> EXPENSES
        awaitCondition("serialized coach tour landed at step 5") {
            vm.uiState.value.coachStepIndex == 4 &&
                vm.uiState.value.appPrefs.tourState.step == 5 &&
                vm.uiState.value.activeNav == NavKey.EXPENSES
        }
    }

    @Test
    fun `markAllPresent and commitAttendanceDrafts support full atomic undo restore`() {
        val todayIso = JalaliCalendar.todayGregIso()
        // Pick a date outside sample seed (-40 days) so u0 can have HALF pre-seeded while u1 has no entry
        val seededDate = JalaliCalendar.addDaysGregIso(todayIso, -40)
        val users = vm.uiState.value.activeAggregate!!.users.filter { it.deletedAt == null && it.active }
        assertTrue(users.size >= 2)
        val u0 = users[0]
        val u1 = users[1]
        assertTrue(
            vm.uiState.value.activeAggregate!!.attendance.none { it.date == seededDate && it.voidedAt == null }
        )

        vm.setAttendanceEntry(seededDate, u0.id, "HALF", 8, "پیش‌فرض")
        awaitCondition("initial half day saved") {
            vm.uiState.value.activeAggregate?.attendance?.any {
                it.date == seededDate && it.userId == u0.id && it.kind == "HALF" && it.voidedAt == null
            } == true
        }

        // Now mark all present on seededDate
        vm.markAllPresent(seededDate)
        var bulkAuditId: String? = null
        awaitCondition("markAllPresent updated all active users and exposed undoAuditId") {
            val att = vm.uiState.value.activeAggregate?.attendance?.filter { it.date == seededDate && it.voidedAt == null } ?: emptyList()
            val toastAudit = vm.uiState.value.toast?.undoAuditId
            if (att.size >= users.size && att.all { it.kind == "FULL" } && toastAudit != null) {
                bulkAuditId = toastAudit
                true
            } else {
                false
            }
        }

        // Undo markAllPresent -> u0 reverts to HALF, u1 is voided
        vm.undoOrRestoreAudit(bulkAuditId!!)
        awaitCondition("markAllPresent cleanly undone") {
            val att = vm.uiState.value.activeAggregate?.attendance?.filter { it.date == seededDate && it.voidedAt == null } ?: emptyList()
            val u0Entry = att.firstOrNull { it.userId == u0.id }
            val u1Entry = att.firstOrNull { it.userId == u1.id }
            u0Entry?.kind == "HALF" && u1Entry == null
        }

        // Stage drafts, switch tabs (drafts persist), switch projects (drafts clear)
        vm.stageAttendanceDraft(seededDate, u1.id, "FULL", 16, saved = null, baseHalfHours = 16)
        assertEquals(1, vm.uiState.value.attendanceDraftChanges.size)
        vm.navigateTo(NavKey.EXPENSES)
        assertEquals(1, vm.uiState.value.attendanceDraftChanges.size)

        vm.commitAttendanceDrafts()
        var commitAuditId: String? = null
        awaitCondition("drafts committed with audit") {
            val toastAudit = vm.uiState.value.toast?.undoAuditId
            val savedU1 = vm.uiState.value.activeAggregate?.attendance?.any {
                it.date == seededDate && it.userId == u1.id && it.kind == "FULL" && it.voidedAt == null
            } == true
            if (savedU1 && toastAudit != null && vm.uiState.value.attendanceDraftChanges.isEmpty()) {
                commitAuditId = toastAudit
                true
            } else {
                false
            }
        }
        assertNotNull(commitAuditId)

        // Staging draft then switching project clears draft automatically
        vm.stageAttendanceDraft(seededDate, u0.id, "ABSENT", 0, saved = null, baseHalfHours = 16)
        assertEquals(1, vm.uiState.value.attendanceDraftChanges.size)
        vm.createProject(mode = "empty", name = "پروژه موقت")
        awaitCondition("project switch cleared stale drafts") {
            vm.uiState.value.attendanceDraftChanges.isEmpty()
        }
    }

    @Test
    fun `verifiedTourSteps reflects real domain and tutorial signals accurately`() {
        vm.createProject(mode = "empty", name = "کارگاه خالی")
        awaitCondition("empty project active") {
            vm.uiState.value.activeAggregate?.project?.name == "کارگاه خالی"
        }
        val emptyAgg = vm.uiState.value.activeAggregate!!
        val initialVerified = DomainConstants.computeVerifiedTourSteps(
            agg = emptyAgg,
            prefs = vm.uiState.value.appPrefs,
            sessionSignals = emptySet()
        )
        // Fresh empty project should not falsely verify steps 2, 3, 5, 6, 8, 9, 10, 11, 12
        assertFalse(2 in initialVerified)
        assertFalse(5 in initialVerified)
        assertFalse(6 in initialVerified)
        assertFalse(8 in initialVerified)
        assertFalse(12 in initialVerified)

        // Add expense & signal privacy + export -> steps 5, 8, 12 become verified
        val todayIso = JalaliCalendar.todayGregIso()
        vm.upsertExpense(null, todayIso, "تیرآهن", null, "shared", "2000000", true, null) {}
        vm.togglePrivacyMode()
        vm.recordTutorialSignal("exported_a4")
        vm.setProjectLocked(true)
        awaitCondition("steps 5, 8, 12 verified") {
            val v = vm.uiState.value.verifiedTourSteps
            5 in v && 8 in v && 12 in v
        }
    }

    @Test
    fun `full 12 step sandbox walkthrough verifies every single step accurately and isolates real projects`() {
        val realProjectId = vm.uiState.value.activeAggregate!!.project.id
        vm.launchInteractiveTour(0)
        awaitCondition("tour launched at step 1 in sandbox") {
            vm.uiState.value.coachStepIndex == 0 &&
                vm.uiState.value.activeAggregate?.project?.id == StayarRepository.SANDBOX_TOUR_PROJECT_ID
        }
        val initialAgg = vm.uiState.value.activeAggregate!!
        val todayIso = JalaliCalendar.todayGregIso()

        // Initially inside fresh sandbox: Step 3 MUST NOT be falsely verified yet!
        assertFalse(3 in vm.uiState.value.verifiedTourSteps)

        // Step 1: Opening project switcher completes Step 1 without forcing exit out of sandbox
        vm.recordTutorialSignal("project_switcher_opened")
        assertTrue(1 in vm.uiState.value.verifiedTourSteps)

        // Step 2: Bulk mark all present
        vm.nextCoachStep()
        awaitCondition("coach tour advanced to index 1") {
            vm.uiState.value.coachStepIndex == 1
        }
        val activeUsers = initialAgg.users.filter { it.deletedAt == null && it.active }
        assertTrue(activeUsers.size >= 2)
        vm.markAllPresent(todayIso)
        awaitCondition("step 2 verified and all active users recorded as present") {
            val state = vm.uiState.value
            val presentUserIds = state.activeAggregate?.attendance.orEmpty()
                .filter { it.date == todayIso && it.kind == "FULL" && it.voidedAt == null }
                .map { it.userId }.toSet()
            2 in state.verifiedTourSteps && activeUsers.all { it.id in presentUserIds }
        }

        // Step 3: Recording ONLY absent must NOT complete Step 3 until overtime is also recorded
        vm.nextCoachStep()
        awaitCondition("coach tour advanced to index 2") {
            vm.uiState.value.coachStepIndex == 2
        }
        val u0 = activeUsers[0]
        val u1 = activeUsers[1]
        vm.setAttendanceEntry(todayIso, u0.id, "ABSENT", 0, "غیبت")
        awaitCondition("absent recorded") {
            val state = vm.uiState.value
            state.toast?.message == "غیبت" && state.activeAggregate?.attendance?.any {
                it.date == todayIso && it.userId == u0.id && it.kind == "ABSENT" && it.voidedAt == null
            } == true
        }
        assertFalse(3 in vm.uiState.value.verifiedTourSteps)

        val overtimeMessage = "۱۰ ساعت"
        vm.setAttendanceEntry(todayIso, u1.id, "HOURS", 20, overtimeMessage)
        awaitCondition("step 3 verified after both absent and overtime, with overtime undo available") {
            val state = vm.uiState.value
            3 in state.verifiedTourSteps && state.toast?.message == overtimeMessage &&
                state.toast?.undoAuditId != null
        }
        val overtimeAuditId = requireNotNull(vm.uiState.value.toast?.undoAuditId)

        // Step 4: Undo toast on recent attendance edit
        vm.nextCoachStep()
        awaitCondition("coach tour advanced to index 3") {
            vm.uiState.value.coachStepIndex == 3
        }
        vm.undoOrRestoreAudit(overtimeAuditId)
        awaitCondition("step 4 verified after undo") {
            4 in vm.uiState.value.verifiedTourSteps
        }

        // Step 5: Quick expense
        vm.nextCoachStep()
        awaitCondition("coach tour advanced to index 4") {
            vm.uiState.value.coachStepIndex == 4
        }
        vm.upsertExpense(null, todayIso, "مصالح تمرینی", null, "shared", "450000", true, null) {}
        awaitCondition("step 5 verified after expense creation") {
            5 in vm.uiState.value.verifiedTourSteps
        }

        // Step 6: Payout & receipt card
        vm.nextCoachStep()
        awaitCondition("coach tour advanced to index 5") {
            vm.uiState.value.coachStepIndex == 5
        }
        val apprentice = initialAgg.users.first { it.type == "apprentice" }
        vm.upsertPayout(
            id = null,
            date = todayIso,
            userId = apprentice.id,
            amountRaw = "500000",
            description = "پرداخت تمرینی",
            active = true,
            attachmentUri = null,
            onSaved = {}
        )
        awaitCondition("step 6 verified after payout creation") {
            6 in vm.uiState.value.verifiedTourSteps
        }

        // Step 7: Person detail
        vm.nextCoachStep()
        awaitCondition("coach tour advanced to index 6") {
            vm.uiState.value.coachStepIndex == 6
        }
        vm.recordTutorialSignal("person_detail_opened")
        assertTrue(7 in vm.uiState.value.verifiedTourSteps)

        // Step 8: Privacy toggle
        vm.nextCoachStep()
        awaitCondition("coach tour advanced to index 7") {
            vm.uiState.value.coachStepIndex == 7
        }
        vm.togglePrivacyMode()
        assertTrue(8 in vm.uiState.value.verifiedTourSteps)

        // Step 9: Attendance view switch - clicking same mode must NOT verify; real toggle MUST verify
        vm.nextCoachStep()
        awaitCondition("coach tour advanced to index 8") {
            vm.uiState.value.coachStepIndex == 8
        }
        val initialView = vm.uiState.value.appPrefs.attendanceViewMode
        vm.setAttendanceViewMode(initialView)
        assertFalse(9 in vm.uiState.value.verifiedTourSteps)
        val alternateView = if (initialView == "matrix") "cards" else "matrix"
        vm.setAttendanceViewMode(alternateView)
        awaitCondition("step 9 verified after genuine attendance view switch") {
            9 in vm.uiState.value.verifiedTourSteps
        }

        // Step 10: Health check cleanup removes seeded H-01 duplicate error
        vm.nextCoachStep()
        awaitCondition("coach tour advanced to index 9") {
            vm.uiState.value.coachStepIndex == 9
        }
        val h01Keys = vm.uiState.value.healthReportV2!!.issues.filter { it.ruleId == "H-01" }.map { it.issueKey }
        assertTrue(h01Keys.isNotEmpty())
        vm.applyHealthCleanup(h01Keys)
        awaitCondition("step 10 verified and H-01 error resolved") {
            val s = vm.uiState.value
            10 in s.verifiedTourSteps && (s.healthReportV2?.redCount ?: 1) == 0
        }

        // Step 11: Settlement wizard period + plan + settle edge
        vm.nextCoachStep()
        awaitCondition("coach tour advanced to index 10") {
            vm.uiState.value.coachStepIndex == 10
        }
        var createdPlanId: String? = null
        var firstEdgeId: String? = null
        vm.createOrUpdatePeriod(null, "", "") { per ->
            vm.createSettlementPlan(per.id, "peer") { planned ->
                createdPlanId = planned.plan.id
                firstEdgeId = planned.plan.edges.firstOrNull()?.id
            }
        }
        awaitCondition("settlement plan created with edges") {
            createdPlanId != null && firstEdgeId != null
        }
        vm.toggleSettlementEdge(createdPlanId!!, firstEdgeId!!, true)
        awaitCondition("step 11 verified after settling edge") {
            11 in vm.uiState.value.verifiedTourSteps
        }

        // Step 12: Export A4 & lock period
        vm.nextCoachStep()
        awaitCondition("coach tour advanced to index 11") {
            vm.uiState.value.coachStepIndex == 11
        }
        vm.recordTutorialSignal("exported_a4")
        vm.setProjectLocked(true)
        awaitCondition("all 12 tutorial steps verified") {
            vm.uiState.value.verifiedTourSteps.containsAll((1..12).toSet())
        }

        // Switching out to real project clears coachStepIndex and VM relaunch does not resurrect banner on real project
        vm.switchProject(realProjectId, "پروژه نمونه")
        awaitCondition("switched to real project clears active coach banner") {
            vm.uiState.value.activeAggregate?.project?.id == realProjectId &&
                vm.uiState.value.coachStepIndex == null
        }
        val relaunched = StayarViewModel(application = app, repo = repo)
        awaitCondition("relaunched VM on real project keeps coachStepIndex null") {
            !relaunched.uiState.value.isLoading
        }
        assertNull(relaunched.uiState.value.coachStepIndex)
    }

    @Test
    fun `checklist collapse and dismiss state persist across ViewModel recreation`() {
        vm.dismissFirstLaunchWithSample()
        awaitCondition("initial prefs ready") { !vm.uiState.value.showFirstLaunchChooser }

        assertFalse(vm.uiState.value.appPrefs.tourState.checklistCollapsed)
        assertFalse(vm.uiState.value.appPrefs.tourState.checklistDismissed)

        vm.toggleChecklistCollapsed()
        vm.setChecklistDismissed(true)
        awaitCondition("checklist collapsed and dismissed persisted") {
            vm.uiState.value.appPrefs.tourState.checklistCollapsed &&
                vm.uiState.value.appPrefs.tourState.checklistDismissed
        }

        val vmRecreated = StayarViewModel(application = app, repo = repo)
        awaitCondition("recreated VM loaded") { !vmRecreated.uiState.value.isLoading }
        assertTrue(vmRecreated.uiState.value.appPrefs.tourState.checklistCollapsed)
        assertTrue(vmRecreated.uiState.value.appPrefs.tourState.checklistDismissed)

        vmRecreated.setChecklistDismissed(false)
        awaitCondition("checklist re-enabled") {
            !vmRecreated.uiState.value.appPrefs.tourState.checklistDismissed
        }
    }

    @Test
    fun `hint pulse, soft nudge, celebration tracking, and undo demo work accurately`() {
        // Soft nudge should be ignored when no coach tour is active
        vm.showTourSoftNudge("پیام آزمایشی")
        assertNull(vm.uiState.value.tourNudgeMessage)

        vm.launchInteractiveTour(3) // Step 4 (Undo)
        awaitCondition("step 4 active in sandbox") {
            vm.uiState.value.coachStepIndex == 3 &&
                vm.uiState.value.activeAggregate?.project?.id == StayarRepository.SANDBOX_TOUR_PROJECT_ID
        }

        val initialNonce = vm.uiState.value.tourHintPulseNonce
        assertFalse(vm.uiState.value.tourAltPathVisible)
        vm.triggerTourHintPulse(showAltPath = true)
        assertEquals(initialNonce + 1, vm.uiState.value.tourHintPulseNonce)
        assertTrue(vm.uiState.value.tourAltPathVisible)
        vm.toggleTourAltPath()
        assertFalse(vm.uiState.value.tourAltPathVisible)
        vm.triggerTourHintPulse(showAltPath = false)
        assertFalse(vm.uiState.value.tourAltPathVisible)
        vm.triggerTourHintPulse(showAltPath = true)
        assertTrue(vm.uiState.value.tourAltPathVisible)

        vm.showTourSoftNudge("راهنمای غیرمسدودکننده")
        assertEquals("راهنمای غیرمسدودکننده", vm.uiState.value.tourNudgeMessage)
        vm.clearTourSoftNudge()
        assertNull(vm.uiState.value.tourNudgeMessage)

        // Trigger Undo demo on Step 4 -> exposes undoAuditId -> undoing verifies step 4
        vm.triggerUndoDemoChange()
        var demoAuditId: String? = null
        awaitCondition("undo demo generated toast with audit id") {
            val id = vm.uiState.value.toast?.undoAuditId
            if (id != null) {
                demoAuditId = id
                true
            } else {
                false
            }
        }
        vm.undoOrRestoreAudit(demoAuditId!!)
        awaitCondition("step 4 verified via undo demo") {
            4 in vm.uiState.value.verifiedTourSteps
        }

        // Advancing with celebrateCurrent = true records celebration metadata & resets altPathVisible
        vm.nextCoachStep(celebrateCurrent = true)
        awaitCondition("advanced to step 5 with celebration recorded") {
            vm.uiState.value.coachStepIndex == 4 &&
                vm.uiState.value.lastCelebratedStepIndex == 3 &&
                vm.uiState.value.celebratedAtMs > 0L &&
                !vm.uiState.value.tourAltPathVisible
        }

        // Skip advances without crashing
        vm.skipCoachStep()
        awaitCondition("skipped to step 6") {
            vm.uiState.value.coachStepIndex == 5
        }
    }

    @Test
    fun `focused ui state slices isolate toast, attendance drafts, interaction and tour pulses`() {
        val initialData = vm.dataState.value
        val initialNav = vm.navState.value
        val initialChrome = vm.chromeState.value
        val initialTour = vm.tourState.value
        val initialSave = vm.saveState.value
        val initialDrafts = vm.attendanceDraftsState.value

        // onUserInteraction must remain non-reactive across all StateFlows
        vm.onUserInteraction()
        assertSame(initialData, vm.dataState.value)
        assertSame(initialNav, vm.navState.value)
        assertSame(initialChrome, vm.chromeState.value)
        assertSame(initialTour, vm.tourState.value)
        assertSame(initialSave, vm.saveState.value)
        assertSame(initialDrafts, vm.attendanceDraftsState.value)

        // Toast updates toastState without touching data/nav/chrome/tour/drafts
        vm.showToast("پیام ایزوله")
        assertEquals("پیام ایزوله", vm.toastState.value?.message)
        assertSame(initialData, vm.dataState.value)
        assertSame(initialNav, vm.navState.value)
        assertSame(initialChrome, vm.chromeState.value)
        assertSame(initialTour, vm.tourState.value)
        assertSame(initialSave, vm.saveState.value)
        assertSame(initialDrafts, vm.attendanceDraftsState.value)
        vm.clearToast()
        assertNull(vm.toastState.value)

        // Staging an attendance draft updates attendanceDraftsState only
        val firstUserId = initialData.activeAggregate?.users?.firstOrNull()?.id ?: "u_1"
        vm.stageAttendanceDraft(
            dateIso = "2026-03-21",
            userId = firstUserId,
            kind = "FULL",
            halfHours = 16,
            saved = null,
            baseHalfHours = 16
        )
        assertTrue(vm.attendanceDraftsState.value.changes.containsKey("2026-03-21" to firstUserId))
        assertSame(initialData, vm.dataState.value)
        assertSame(initialChrome, vm.chromeState.value)
        assertSame(initialTour, vm.tourState.value)

        // Launching tour & triggering hint pulse / soft nudge leaves data & chrome slices untouched after launch
        vm.launchInteractiveTour(1)
        awaitCondition("step 2 active") { vm.tourState.value.coachStepIndex == 1 }
        val dataInTour = vm.dataState.value
        val chromeInTour = vm.chromeState.value
        val navInTour = vm.navState.value
        val pulseBefore = vm.tourState.value.tourHintPulseNonce

        vm.triggerTourHintPulse(showAltPath = true)
        assertEquals(pulseBefore + 1, vm.tourState.value.tourHintPulseNonce)
        assertTrue(vm.tourState.value.tourAltPathVisible)
        assertSame(dataInTour, vm.dataState.value)
        assertSame(chromeInTour, vm.chromeState.value)
        assertSame(navInTour, vm.navState.value)

        vm.showTourSoftNudge("نکته تست ایزوله")
        assertEquals("نکته تست ایزوله", vm.tourState.value.tourNudgeMessage)
        assertSame(dataInTour, vm.dataState.value)
        assertSame(chromeInTour, vm.chromeState.value)
        assertSame(navInTour, vm.navState.value)
    }

    @Test
    fun `resetSandboxTour restores sandbox seed and keeps real project and tour position intact`() {
        val initialRealProjectId = vm.uiState.value.activeAggregate!!.project.id
        // Guard: the repository must refuse a reset while a real project is active.
        val rejected = runCatching { kotlinx.coroutines.runBlocking { repo.resetSandboxTourData() } }
        assertTrue("reset must be rejected outside the tour sandbox", rejected.isFailure)

        vm.launchInteractiveTour(4)
        awaitCondition("tour sandbox active at step 5") {
            vm.uiState.value.coachStepIndex == 4 &&
                vm.uiState.value.activeAggregate?.project?.id == StayarRepository.SANDBOX_TOUR_PROJECT_ID
        }
        val probeDate = "2031-05-10"
        val sandboxUser = vm.uiState.value.activeAggregate!!.users.first { it.deletedAt == null && it.active }
        vm.setAttendanceEntry(probeDate, sandboxUser.id, "ABSENT", 0, "غیبت آزمایشی")
        awaitCondition("sandbox attendance mutated") {
            vm.uiState.value.activeAggregate?.attendance?.any {
                it.date == probeDate && it.userId == sandboxUser.id && it.kind == "ABSENT" && it.voidedAt == null
            } == true
        }

        vm.resetSandboxTour()
        vm.resetSandboxTour() // repeat tap while reset is in flight must be ignored
        awaitCondition("sandbox data restored to seed while tour stays on step 5") {
            val agg = vm.uiState.value.activeAggregate
            agg?.project?.id == StayarRepository.SANDBOX_TOUR_PROJECT_ID &&
                agg.attendance.none {
                    it.date == probeDate && it.userId == sandboxUser.id && it.kind == "ABSENT" && it.voidedAt == null
                } &&
                vm.uiState.value.coachStepIndex == 4 &&
                vm.uiState.value.activeNav == NavKey.EXPENSES
        }
        assertTrue(
            "real project must remain untouched",
            vm.uiState.value.projects.any { it.id == initialRealProjectId && !it.isSandbox }
        )
    }
}
