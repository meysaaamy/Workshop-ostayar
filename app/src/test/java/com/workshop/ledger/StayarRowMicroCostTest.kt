package com.workshop.ledger

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.ui.components.stayarPressScale
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.theme.LocalPrivacyMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class TestTreeNode(val name: String = "root") {
    val children = mutableListOf<TestTreeNode>()
}

private class TestNodeApplier(root: TestTreeNode) : AbstractApplier<TestTreeNode>(root) {
    override fun insertTopDown(index: Int, instance: TestTreeNode) {
        current.children.add(index, instance)
    }

    override fun insertBottomUp(index: Int, instance: TestTreeNode) = Unit

    override fun remove(index: Int, count: Int) {
        current.children.remove(index, count)
    }

    override fun move(from: Int, to: Int, count: Int) {
        current.children.move(from, to, count)
    }

    override fun onClear() {
        root.children.clear()
    }
}

private object ImmediateTestClock : MonotonicFrameClock {
    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(System.nanoTime())
}

@Stable
private class TestRenderTracker {
    var nonMonetaryCount: Int = 0
    val renderedMoney = mutableListOf<String>()
}

@Composable
private fun PrivacyTestShell(
    privacyState: State<Boolean>,
    tracker: TestRenderTracker
) {
    CompositionLocalProvider(LocalPrivacyMode provides privacyState.value) {
        NonMonetaryTestCard(tracker = tracker)
        MonetaryTestCard(amount = 2_500_000L, tracker = tracker)
    }
}

@Composable
private fun NonMonetaryTestCard(tracker: TestRenderTracker) {
    SideEffect {
        tracker.nonMonetaryCount++
    }
}

@Composable
private fun MonetaryTestCard(amount: Long, tracker: TestRenderTracker) {
    val hidden = LocalPrivacyMode.current
    val formatted = remember(amount, hidden) {
        if (hidden) "•••" else ExactMath.formatMoneyFa(amount)
    }
    SideEffect {
        tracker.renderedMoney += formatted
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StayarRowMicroCostTest {

    @Test
    fun `stayarStaggerAppear skips items at index 5 or higher and when disabled`() {
        assertSame(Modifier, Modifier.stayarStaggerAppear(key = "row", index = 5, enabled = true))
        assertSame(Modifier, Modifier.stayarStaggerAppear(key = "row", index = 12, enabled = true))
        assertSame(Modifier, Modifier.stayarStaggerAppear(key = "row", index = 0, enabled = false))

        val fourthItemMod = Modifier.stayarStaggerAppear(key = "row", index = 4, slideYDp = 12.dp, enabled = true)
        assertNotSame(Modifier, fourthItemMod)
        assertEquals(
            fourthItemMod,
            Modifier.stayarStaggerAppear(key = "row", index = 4, slideYDp = 12.dp, enabled = true)
        )
    }

    @Test
    fun `stayarPressScale uses stable ModifierNodeElement without composed`() {
        val idleA = Modifier.stayarPressScale(pressed = false, scaleDown = 0.96f)
        val idleB = Modifier.stayarPressScale(pressed = false, scaleDown = 0.96f)
        val pressed = Modifier.stayarPressScale(pressed = true, scaleDown = 0.96f)

        assertNotSame(Modifier, idleA)
        assertEquals(idleA, idleB)
        assertEquals(false, idleA == pressed)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `toggling LocalPrivacyMode recomposes monetary readers without recomposing non-monetary cards`() =
        runTest {
            val context = coroutineContext + ImmediateTestClock
            val recomposer = Recomposer(context)
            val job = launch(context) {
                recomposer.runRecomposeAndApplyChanges()
            }
            val composition = Composition(TestNodeApplier(TestTreeNode()), recomposer)
            val privacyState = mutableStateOf(false)
            val tracker = TestRenderTracker()

            try {
                composition.setContent {
                    PrivacyTestShell(
                        privacyState = privacyState,
                        tracker = tracker
                    )
                }

                testScheduler.advanceUntilIdle()
                val baselineNonMonetary = tracker.nonMonetaryCount
                val baselineMoneyCount = tracker.renderedMoney.size
                assertEquals("۲٬۵۰۰٬۰۰۰", tracker.renderedMoney.last())

                // Toggle privacy ON -> only MonetaryTestCard should recompose
                Snapshot.withMutableSnapshot {
                    privacyState.value = true
                }
                testScheduler.advanceUntilIdle()
                assertEquals(baselineNonMonetary, tracker.nonMonetaryCount)
                assertEquals(baselineMoneyCount + 1, tracker.renderedMoney.size)
                assertEquals("•••", tracker.renderedMoney.last())

                // Toggle privacy OFF -> still zero extra recompositions on NonMonetaryTestCard
                Snapshot.withMutableSnapshot {
                    privacyState.value = false
                }
                testScheduler.advanceUntilIdle()
                assertEquals(baselineNonMonetary, tracker.nonMonetaryCount)
                assertEquals(baselineMoneyCount + 2, tracker.renderedMoney.size)
                assertEquals("۲٬۵۰۰٬۰۰۰", tracker.renderedMoney.last())
            } finally {
                composition.dispose()
                recomposer.cancel()
                job.cancel()
            }
        }
}
