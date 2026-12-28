package com.workshop.ledger

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import com.workshop.ledger.domain.AppPrefs
import com.workshop.ledger.ui.theme.StayarTheme
import com.workshop.ledger.ui.tour.PRE_TOUR_INTRO_SLIDES
import com.workshop.ledger.ui.tour.PreTourIntroCard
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PreTourIntroCardTest {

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
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun slidesAreThreeCleanPersianCardsWithDefaultUnseenPref() {
        assertEquals(3, PRE_TOUR_INTRO_SLIDES.size)
        assertFalse(AppPrefs().preTourIntroSeen)
        val asciiWordRegex = Regex("[A-Za-z]{3,}")
        PRE_TOUR_INTRO_SLIDES.forEach { slide ->
            assertTrue(slide.title.isNotBlank())
            assertTrue(slide.body.isNotBlank())
            assertFalse("Unexpected English text in title: ${slide.title}", asciiWordRegex.containsMatchIn(slide.title))
            assertFalse("Unexpected English text in body: ${slide.body}", asciiWordRegex.containsMatchIn(slide.body))
        }
    }

    @Test
    fun firstSlideShowsNextAndSkipWithoutForcingTwelveStepStart() {
        var skipped = 0
        var started = 0
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()

        activity.setContent {
            StayarTheme(reduceMotionOverride = true, textScalePct = 130) {
                Box(modifier = Modifier.width(360.dp)) {
                    PreTourIntroCard(
                        initialPage = 0,
                        onStartQuickTour = { started++ },
                        onSkip = { skipped++ }
                    )
                }
            }
        }
        drainMainLooper()

        val rootForTest = findRootForTest(activity.window.decorView)
        assertNotNull(rootForTest)
        val nodes = collectAllNodes(rootForTest!!.semanticsOwner.unmergedRootSemanticsNode)

        val nextNode = nodes.firstOrNull { it.config.getOrNull(SemanticsProperties.TestTag) == "pre_tour_next_btn" }
        val skipNode = nodes.firstOrNull { it.config.getOrNull(SemanticsProperties.TestTag) == "pre_tour_skip_btn" }
        val tourBtn = nodes.firstOrNull { it.config.getOrNull(SemanticsProperties.TestTag) == "first_launch_tour" }

        assertNotNull("Expected Next button on card 1", nextNode)
        assertNotNull("Expected Skip button on card 1", skipNode)
        assertNull("Final tour CTA should not show prematurely on card 1", tourBtn)

        skipNode!!.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke()
        drainMainLooper()
        assertEquals(1, skipped)
        assertEquals(0, started)

        controller.pause().stop().destroy()
    }

    @Test
    fun lastSlideExposesQuickTwoMinuteTourAndSelfStartChoices() {
        var skipped = 0
        var started = 0
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()

        activity.setContent {
            StayarTheme(reduceMotionOverride = true, textScalePct = 130) {
                Box(modifier = Modifier.width(360.dp)) {
                    PreTourIntroCard(
                        initialPage = 2,
                        onStartQuickTour = { started++ },
                        onSkip = { skipped++ }
                    )
                }
            }
        }
        drainMainLooper()

        val rootForTest = findRootForTest(activity.window.decorView)
        assertNotNull(rootForTest)
        val nodes = collectAllNodes(rootForTest!!.semanticsOwner.unmergedRootSemanticsNode)

        val tourNode = nodes.firstOrNull { it.config.getOrNull(SemanticsProperties.TestTag) == "first_launch_tour" }
        val selfStartNode = nodes.firstOrNull { it.config.getOrNull(SemanticsProperties.TestTag) == "first_launch_sample" }
        val skipNode = nodes.firstOrNull { it.config.getOrNull(SemanticsProperties.TestTag) == "pre_tour_skip_btn" }

        assertNotNull("Expected quick 2-minute tour button on card 3", tourNode)
        assertNotNull("Expected self-start button on card 3", selfStartNode)
        assertNotNull("Expected persistent Skip button on card 3", skipNode)

        val allTexts = nodes.mapNotNull { it.config.getOrNull(SemanticsProperties.Text) }.flatten().map { it.text }
        assertTrue(allTexts.any { it.contains("شروع آموزش ۲ دقیقه‌ای") })
        assertTrue(allTexts.any { it.contains("فعلاً خودم کار را شروع می‌کنم") })

        fun findClickable(node: SemanticsNode): SemanticsNode? {
            if (node.config.getOrNull(SemanticsActions.OnClick) != null) return node
            for (child in node.children) {
                val found = findClickable(child)
                if (found != null) return found
            }
            return null
        }

        val tourClickable = findClickable(tourNode!!)
        val selfStartClickable = findClickable(selfStartNode!!)
        assertNotNull("Expected clickable surface inside first_launch_tour", tourClickable)
        assertNotNull("Expected clickable surface inside first_launch_sample", selfStartClickable)

        tourClickable!!.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke()
        selfStartClickable!!.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke()
        drainMainLooper()

        assertEquals(1, started)
        assertEquals(1, skipped)

        controller.pause().stop().destroy()
    }
}
