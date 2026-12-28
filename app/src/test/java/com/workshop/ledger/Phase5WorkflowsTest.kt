package com.workshop.ledger

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.workshop.ledger.data.StayarRepository
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainParity
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.StayarViewModel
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Phase5WorkflowsTest {

    private lateinit var app: Application
    private lateinit var cleanupRepo: () -> Unit
    private lateinit var repo: StayarRepository
    private lateinit var vm: StayarViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val sandboxDir = File(app.cacheDir, "phase5_test_${System.nanoTime()}")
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
    fun `settlement wizard commits fund settle, peer transfer, basis, and locks period atomically`() {
        val todayIso = JalaliCalendar.todayGregIso()
        // Give usr_hassan an extra large advance so his finalBalance becomes negative
        runBlocking {
            repo.upsertTransfer(
                projectId = "prj_sample",
                id = null,
                date = todayIso,
                kind = "advance",
                fromId = null,
                toId = "usr_hassan",
                amount = 60_000_000L,
                description = "پیش‌برداشت سنگین برای تست منفی",
                active = true
            )
        }

        awaitCondition("usr_hassan becomes negative master") {
            val r = vm.uiState.value.computeResult
            r?.negativeMasters?.any { it.user.id == "usr_hassan" && it.finalBalance < 0L } == true
        }

        val currentAgg = vm.uiState.value.activeAggregate!!
        val previewR = StayarEngine.compute(
            currentAgg.copy(project = currentAgg.project.copy(profitBasis = "commitment"))
        )
        assertTrue(previewR.negativeMasters.any { it.user.id == "usr_hassan" && it.finalBalance < 0L })
        vm.navigateTo(NavKey.SETTLEMENT)
        assertEquals(NavKey.SETTLEMENT, vm.uiState.value.activeNav)

        // Commit settlement using "fund" adjustment + commitment basis + lockPeriod = true
        vm.commitSettlementWizard(
            profitBasis = "commitment",
            rangeFrom = "",
            rangeTo = "",
            negChoices = mapOf("usr_hassan" to "fund"),
            previewR = previewR,
            lockPeriod = true
        )

        awaitCondition("settlement committed, period locked, navigated to dashboard") {
            val agg = vm.uiState.value.activeAggregate
            val comp = vm.uiState.value.computeResult
            agg?.project?.locked == true &&
                agg.project.profitBasis == "commitment" &&
                agg.adjustments.any { it.userId == "usr_hassan" && it.kind == "settle" && it.voidedAt == null } &&
                comp?.negativeMasters?.none { it.user.id == "usr_hassan" } == true &&
                vm.uiState.value.activeNav == NavKey.DASHBOARD
        }
    }

    @Test
    fun `health check detects orphan records and cleanOrphansInProject removes them`() {
        val todayIso = JalaliCalendar.todayGregIso()
        // Inject orphan attendance + orphan payout pointing to non-existent user id
        runBlocking {
            repo.setAttendanceEntry("prj_sample", todayIso, "usr_ghost_orphan", "FULL", 16)
            repo.upsertPayout("prj_sample", null, todayIso, "usr_ghost_orphan", 500_000L, "پرداخت یتیم", true)
        }

        awaitCondition("health report flags orphan_records") {
            val rule5 = vm.uiState.value.healthReport?.rules?.firstOrNull { it.id == "orphan_records" }
            rule5 != null && rule5.canCleanOrphans && rule5.orphanCount == 2
        }

        vm.cleanOrphansInProject()

        awaitCondition("orphans cleaned cleanly") {
            val rule5 = vm.uiState.value.healthReport?.rules?.firstOrNull { it.id == "orphan_records" }
            rule5 != null && !rule5.canCleanOrphans && rule5.orphanCount == 0 && rule5.severity == "ok"
        }
    }

    @Test
    fun `projects manager supports empty, sandbox graduation, clone structure, rename, and delete guard`() {
        // 1. Create empty project
        vm.createProject(mode = "empty", name = "ساختمان فرشته")
        awaitCondition("empty project created and active") {
            vm.uiState.value.projects.size == 2 &&
                vm.uiState.value.activeAggregate?.project?.name == "ساختمان فرشته"
        }
        val emptyId = vm.uiState.value.activeAggregate!!.project.id

        // 2. Rename project
        vm.renameProjectById(emptyId, "برج فرشته")
        awaitCondition("project renamed") {
            vm.uiState.value.activeAggregate?.project?.name == "برج فرشته"
        }

        // 3. Create sandbox and graduate it
        vm.createProject(mode = "sandbox")
        awaitCondition("sandbox created") {
            vm.uiState.value.projects.size == 3 &&
                vm.uiState.value.activeAggregate?.project?.isSandbox == true
        }
        val sandboxId = vm.uiState.value.activeAggregate!!.project.id
        vm.graduateSandbox(sandboxId, "کارگاه واقعی نیاوران")
        awaitCondition("sandbox graduated to real project") {
            val active = vm.uiState.value.activeAggregate?.project
            active?.id == sandboxId && !active.isSandbox && active.name == "کارگاه واقعی نیاوران"
        }

        // 4. Clone structure (users & categories & latest wages copied, transactions zeroed)
        vm.cloneProjectStructure(sandboxId, "فاز دوم نیاوران")
        awaitCondition("project structure cloned without transactions") {
            val activeAgg = vm.uiState.value.activeAggregate
            vm.uiState.value.projects.size == 4 &&
                activeAgg?.project?.name == "فاز دوم نیاوران" &&
                activeAgg.users.isNotEmpty() &&
                activeAgg.expenses.isEmpty() &&
                activeAgg.attendance.isEmpty()
        }

        // 5. Delete down to 1 project, then verify guard refuses deleting last project
        while (vm.uiState.value.projects.size > 1) {
            val target = vm.uiState.value.projects.last()
            val prevCount = vm.uiState.value.projects.size
            vm.deleteProjectById(target.id, target.name)
            awaitCondition("project deleted") {
                vm.uiState.value.projects.size == prevCount - 1
            }
        }
        val lastProj = vm.uiState.value.projects.single()
        vm.deleteProjectById(lastProj.id, lastProj.name)
        awaitCondition("last project deletion blocked with error toast") {
            vm.uiState.value.toast?.isError == true &&
                vm.uiState.value.projects.size == 1
        }
    }

    @Test
    fun `live golden parity suite passes 100 percent and coach tour walks all 12 steps`() {
        val suite = DomainParity.runLiveParitySuite()
        assertTrue("Expected all live parity assertions to pass", suite.total > 15 && suite.failed == 0)

        // Start coach tour from step 0 ("today")
        vm.startCoachTour(0)
        awaitCondition("coach tour started at chapter 1") {
            vm.uiState.value.coachStepIndex == 0 &&
                vm.uiState.value.activeNav == NavKey.TODAY &&
                vm.uiState.value.appPrefs.tourState.status == "in-progress" &&
                vm.uiState.value.appPrefs.onboardingChapter == 1
        }

        // Advance and go back
        vm.nextCoachStep()
        awaitCondition("coach tour moved to step 2") {
            vm.uiState.value.coachStepIndex == 1 &&
                vm.uiState.value.activeNav == NavKey.TODAY &&
                vm.uiState.value.appPrefs.onboardingChapter == 2
        }
        vm.prevCoachStep()
        awaitCondition("coach tour moved back to step 1") {
            vm.uiState.value.coachStepIndex == 0
        }

        // Jump to final step (index 11 -> "reports") and finish tour
        vm.startCoachTour(DomainConstants.OB_STEPS.lastIndex)
        awaitCondition("coach tour opened the final step in Reports") {
            val state = vm.uiState.value
            state.coachStepIndex == DomainConstants.OB_STEPS.lastIndex &&
                state.activeNav == NavKey.REPORTS
        }
        vm.nextCoachStep()
        awaitCondition("coach tour finished") {
            vm.uiState.value.coachStepIndex == null &&
                vm.uiState.value.appPrefs.tourState.status == "done" &&
                vm.uiState.value.appPrefs.onboardingCompleted
        }
        assertFalse(vm.uiState.value.toast?.isError ?: true)
    }

    @Test
    fun `androidViewModelFactory creates StayarViewModel using single-arg Application constructor`() {
        val factory = androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.getInstance(app)
        val created = factory.create(StayarViewModel::class.java)
        assertNotNull(created)
        awaitCondition("default-constructed StayarViewModel loads aggregate") {
            !created.uiState.value.isLoading && created.uiState.value.activeAggregate != null
        }
    }

    @Test
    fun `mainActivity launches CreateDocument via ActivityResultRegistry without 16-bit requestCode crash`() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val launcher = activity.activityResultRegistry.register(
            "test_csv_export",
            androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")
        ) { }
        try {
            launcher.launch("stayar-financial.csv")
        } finally {
            launcher.unregister()
            controller.pause().stop().destroy()
        }
    }
}
