package com.workshop.ledger

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.workshop.ledger.data.StayarRepository
import com.workshop.ledger.domain.TourState
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.StayarViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class StayarStartupAndPrefsTest {

    private lateinit var app: Application
    private lateinit var repo: StayarRepository
    private lateinit var cleanupRepo: () -> Unit
    private var vm: StayarViewModel? = null

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val sandboxDir = File(app.cacheDir, "p2_9_test_${System.nanoTime()}")
        val pair = StayarRepository.createInMemoryForTesting(app, sandboxDir)
        repo = pair.first
        cleanupRepo = pair.second
    }

    @After
    fun tearDown() {
        vm?.viewModelScopeCancelForTest()
        cleanupRepo()
    }

    @Test
    fun `bootstrap defers backup snapshot scan until Settings screen is opened`() = runBlocking {
        repo.ensureBootstrapped()
        repo.createBackupSnapshot("auto", "پشتیبان تستی راه‌اندازی")
        val existing = repo.listBackupSnapshots()
        assertTrue("expected seeded snapshot on disk", existing.isNotEmpty())

        val created = StayarViewModel(application = app, repo = repo)
        vm = created
        awaitCondition("initial aggregate loaded") {
            !created.uiState.value.isLoading && created.uiState.value.activeAggregate != null
        }

        assertEquals(NavKey.TODAY, created.uiState.value.activeNav)
        assertTrue("bootstrap should not eagerly scan snapshots for Today screen", created.uiState.value.snapshots.isEmpty())

        created.navigateTo(NavKey.SETTINGS)
        awaitCondition("snapshots loaded lazily when entering Settings") {
            created.uiState.value.snapshots.isNotEmpty()
        }
        assertEquals(existing.size, created.uiState.value.snapshots.size)
    }

    @Test
    fun `unrelated DataStore writes do not re-run computeVerifiedTourSteps while relevant writes do`() = runBlocking {
        val created = StayarViewModel(application = app, repo = repo)
        vm = created
        awaitCondition("initial aggregate loaded") {
            !created.uiState.value.isLoading && created.uiState.value.activeAggregate != null
        }
        drainMainLooper()

        val baselineEvals = created.verifiedTourEvalCount.get()
        assertTrue("initial verification should run at least once", baselineEvals >= 1)

        // Unrelated prefs updates: tour step, theme, sound, density, active nav
        repo.setTourState(TourState(status = "in-progress", step = 3))
        repo.setTheme("dark")
        repo.setSoundEnabled(false)
        repo.setDensity("L")
        repo.setActiveNavId(NavKey.ATTENDANCE.routeId)
        awaitCondition("unrelated prefs propagated to uiState") {
            val prefs = created.uiState.value.appPrefs
            prefs.tourState.step == 3 &&
                prefs.theme == "dark" &&
                !prefs.soundEnabled &&
                prefs.density == "L" &&
                prefs.activeNavId == NavKey.ATTENDANCE.routeId
        }
        drainMainLooper()

        assertEquals(
            "unrelated DataStore writes must not re-run computeVerifiedTourSteps",
            baselineEvals,
            created.verifiedTourEvalCount.get()
        )

        // Relevant pref change: confidential affects step 8 verification
        assertFalse(8 in created.uiState.value.verifiedTourSteps)
        repo.setConfidential(true)
        awaitCondition("confidential change recomputes verifiedTourSteps immediately") {
            created.uiState.value.appPrefs.confidential &&
                8 in created.uiState.value.verifiedTourSteps
        }
        assertEquals(baselineEvals + 1, created.verifiedTourEvalCount.get())

        // Relevant session signal change
        created.recordTutorialSignal("switched_att_view")
        awaitCondition("session signal recomputes verifiedTourSteps") {
            9 in created.uiState.value.verifiedTourSteps
        }
        assertEquals(baselineEvals + 2, created.verifiedTourEvalCount.get())
    }

    private fun StayarViewModel.viewModelScopeCancelForTest() {
        runCatching {
            val method = androidx.lifecycle.ViewModel::class.java.getDeclaredMethod("clear\$lifecycle_viewmodel_release")
            method.isAccessible = true
            method.invoke(this)
        }
    }

    private fun drainMainLooper() {
        repeat(5) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(15)
        }
    }

    private fun awaitCondition(label: String, timeoutMs: Long = 10_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            Thread.sleep(20)
        }
        assertTrue("Timed out waiting for: $label", predicate())
    }
}
