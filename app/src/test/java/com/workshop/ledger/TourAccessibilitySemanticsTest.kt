package com.workshop.ledger

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.theme.StayarTheme
import com.workshop.ledger.ui.tour.LocalTourSpotlightRegistry
import com.workshop.ledger.ui.tour.StayarTourCatalog
import com.workshop.ledger.ui.tour.StayarTourCoachOverlay
import com.workshop.ledger.ui.tour.TOUR_TARGET_ACTIVE_STATE_DESCRIPTION
import com.workshop.ledger.ui.tour.TourSpotlightRegistry
import com.workshop.ledger.ui.tour.tourTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TourAccessibilitySemanticsTest {

    private fun findRootForTest(view: View): RootForTest? {
        if (view is RootForTest) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findRootForTest(view.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    private fun collectAllNodes(root: SemanticsNode): List<SemanticsNode> {
        val out = mutableListOf<SemanticsNode>()
        fun walk(node: SemanticsNode) {
            out.add(node)
            node.children.forEach(::walk)
        }
        walk(root)
        return out
    }

    private fun drainMainLooper() {
        Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun registryTracksSingleActiveTargetKeyAndClearsOnDeactivation() {
        val registry = TourSpotlightRegistry(initialTourActive = true)
        registry.updateTarget("key_a", Any(), Rect(10f, 10f, 100f, 100f))
        registry.updateTarget("key_b", Any(), Rect(10f, 120f, 100f, 220f))

        val firstVisible = registry.findVisibleTargetKey(listOf("missing", "key_a", "key_b"), Size(400f, 800f))
        assertEquals("key_a", firstVisible)

        registry.setActiveTargetKeys(listOf(firstVisible!!))
        assertTrue(registry.isTargetActive("key_a"))
        assertFalse(registry.isTargetActive("key_b"))

        registry.setTourActive(false)
        assertFalse(registry.isTargetActive("key_a"))
        assertTrue(registry.activeTargetKeys.isEmpty())
    }

    @Test
    fun tourTargetSemanticsExposesStateDescriptionOnlyForActiveElement() {
        val registry = TourSpotlightRegistry(initialTourActive = true)
        registry.setActiveTargetKeys(listOf("key_a"))

        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()

        activity.setContent {
            CompositionLocalProvider(LocalTourSpotlightRegistry provides registry) {
                Column {
                    Box(modifier = Modifier.size(48.dp).tourTarget("key_a").testTag("target_a"))
                    Box(modifier = Modifier.size(48.dp).tourTarget("key_b").testTag("target_b"))
                }
            }
        }
        drainMainLooper()

        val rootForTest = findRootForTest(activity.window.decorView)
        assertNotNull("Expected Compose RootForTest", rootForTest)

        var nodes = collectAllNodes(rootForTest!!.semanticsOwner.unmergedRootSemanticsNode)
        var nodeA = nodes.first { it.config.getOrNull(SemanticsProperties.TestTag) == "target_a" }
        var nodeB = nodes.first { it.config.getOrNull(SemanticsProperties.TestTag) == "target_b" }

        assertEquals(TOUR_TARGET_ACTIVE_STATE_DESCRIPTION, nodeA.config.getOrNull(SemanticsProperties.StateDescription))
        assertNull(nodeB.config.getOrNull(SemanticsProperties.StateDescription))

        // Switch active target from key_a -> key_b
        registry.setActiveTargetKeys(listOf("key_b"))
        drainMainLooper()
        nodes = collectAllNodes(rootForTest.semanticsOwner.unmergedRootSemanticsNode)
        nodeA = nodes.first { it.config.getOrNull(SemanticsProperties.TestTag) == "target_a" }
        nodeB = nodes.first { it.config.getOrNull(SemanticsProperties.TestTag) == "target_b" }

        assertNull(nodeA.config.getOrNull(SemanticsProperties.StateDescription))
        assertEquals(TOUR_TARGET_ACTIVE_STATE_DESCRIPTION, nodeB.config.getOrNull(SemanticsProperties.StateDescription))

        // Clearing active target removes stateDescription from both
        registry.setActiveTargetKeys(emptyList())
        drainMainLooper()
        nodes = collectAllNodes(rootForTest.semanticsOwner.unmergedRootSemanticsNode)
        nodeA = nodes.first { it.config.getOrNull(SemanticsProperties.TestTag) == "target_a" }
        nodeB = nodes.first { it.config.getOrNull(SemanticsProperties.TestTag) == "target_b" }

        assertNull(nodeA.config.getOrNull(SemanticsProperties.StateDescription))
        assertNull(nodeB.config.getOrNull(SemanticsProperties.StateDescription))

        controller.pause().stop().destroy()
    }

    @Test
    fun coachCardAndRibbonUsePoliteLiveRegionWithoutAssertiveInterruptions() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        var overlayOpen by mutableStateOf(false)
        val step0 = StayarTourCatalog.getStep(0)!!

        activity.setContent {
            StayarTheme(reduceMotionOverride = true) {
                Box(modifier = Modifier.fillMaxSize()) {
                    StayarTourCoachOverlay(
                        stepIndex = 0,
                        activeNav = NavKey.TODAY,
                        verifiedSteps = emptySet(),
                        overlayOpen = overlayOpen,
                        hasUndoToast = false,
                        lastCelebratedStepIndex = null,
                        celebratedAtMs = 0L,
                        altPathVisible = false,
                        nudgeMessage = "روی هدف مشخص‌شده بزنید",
                        hintPulseNonce = 0,
                        targetRect = null,
                        containerSize = Size(400f, 800f),
                        isExpandedWidth = false,
                        topChromeHeightPx = 100f,
                        onPrev = {},
                        onNext = {},
                        onSkip = {},
                        onDismiss = {},
                        onDeclinePermanently = {},
                        onGotoStepScreen = {},
                        onTriggerUndoDemo = {},
                        onTriggerHintPulse = {},
                        onToggleAltPath = {},
                        onCoachBoundsChanged = {},
                        onCoachPlacedAtTopChanged = {}
                    )
                }
            }
        }
        drainMainLooper()

        val rootForTest = findRootForTest(activity.window.decorView)
        assertNotNull("Expected Compose RootForTest", rootForTest)

        // Expanded coach card checks
        val cardNodes = collectAllNodes(rootForTest!!.semanticsOwner.unmergedRootSemanticsNode)
        val politeCardNodes = cardNodes.filter { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite }
        val assertiveCardNodes = cardNodes.filter { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Assertive }

        assertTrue("Expected at least 3 polite liveRegion nodes on coach card (header, task, nudge)", politeCardNodes.size >= 3)
        assertTrue("Assertive liveRegion must never be used", assertiveCardNodes.isEmpty())

        val taskNode = cardNodes.firstOrNull { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == step0.task } == true
        }
        assertNotNull("Expected task text node", taskNode)
        assertEquals(LiveRegionMode.Polite, taskNode!!.config.getOrNull(SemanticsProperties.LiveRegion))

        val dismissDesc = cardNodes.mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription) }.flatten()
        assertTrue("Expected Persian close contentDescription", "پایان تور" in dismissDesc)

        // Switch to modal ribbon mode
        overlayOpen = true
        drainMainLooper()
        val ribbonNodes = collectAllNodes(rootForTest.semanticsOwner.unmergedRootSemanticsNode)
        val politeRibbonNodes = ribbonNodes.filter { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite }
        val assertiveRibbonNodes = ribbonNodes.filter { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Assertive }

        assertTrue("Expected polite liveRegion on ribbon step info", politeRibbonNodes.isNotEmpty())
        assertTrue("Assertive liveRegion must never be used in ribbon", assertiveRibbonNodes.isEmpty())

        val ribbonCloseDescs = ribbonNodes.mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription) }.flatten()
        assertTrue("Expected Persian close contentDescription in ribbon", "پایان تور" in ribbonCloseDescs)

        controller.pause().stop().destroy()
    }
}
