package com.workshop.ledger

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateObserver
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.workshop.ledger.ui.tour.TourSpotlightRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TourSpotlightRegistryTest {

    @Test
    fun `updateTarget ignores all updates when tour is inactive`() {
        val registry = TourSpotlightRegistry(initialTourActive = false)
        var snapshotCommits = 0
        val observer = Snapshot.registerApplyObserver { _, _ -> snapshotCommits++ }
        try {
            Snapshot.withMutableSnapshot {
                registry.updateTarget("fab", Any(), Rect(10f, 20f, 110f, 80f))
            }
            assertEquals(0, snapshotCommits)
            assertTrue(registry.snapshotTargets().isEmpty())
            assertNull(registry.findVisibleTarget(listOf("fab"), Size(400f, 800f)))
        } finally {
            observer.dispose()
        }
    }

    @Test
    fun `updateTarget filters sub-pixel deltas under 1px without snapshot writes`() {
        val registry = TourSpotlightRegistry(initialTourActive = true)
        val token = Any()
        val initialRect = Rect(20f, 40f, 220f, 120f)
        Snapshot.withMutableSnapshot {
            registry.updateTarget("kpi_card", token, initialRect)
        }

        var snapshotCommits = 0
        val observer = Snapshot.registerApplyObserver { _, _ -> snapshotCommits++ }
        try {
            // Sub-pixel jitter on all 4 edges (< 1f) must NOT trigger any Snapshot state write
            Snapshot.withMutableSnapshot {
                registry.updateTarget("kpi_card", token, Rect(20.9f, 39.2f, 220.4f, 119.3f))
            }
            assertEquals(0, snapshotCommits)
            assertEquals(initialRect, registry.snapshotTargets()["kpi_card"])

            // Movement >= 1f on any edge must commit a single Snapshot write
            val movedRect = Rect(20.9f, 41.0f, 220.4f, 121.0f)
            Snapshot.withMutableSnapshot {
                registry.updateTarget("kpi_card", token, movedRect)
            }
            assertEquals(1, snapshotCommits)
            assertEquals(movedRect, registry.snapshotTargets()["kpi_card"])
        } finally {
            observer.dispose()
        }
    }

    @Test
    fun `derivedStateOf suppresses invalidation when unrelated targets move`() {
        val registry = TourSpotlightRegistry(initialTourActive = true)
        val activeToken = Any()
        val otherToken = Any()
        val containerSize = Size(400f, 800f)

        val activeRect = Rect(16f, 100f, 300f, 180f)
        Snapshot.withMutableSnapshot {
            registry.updateTarget("active_step", activeToken, activeRect)
            registry.updateTarget("other_card", otherToken, Rect(16f, 240f, 300f, 320f))
        }

        val derivedRect = derivedStateOf {
            registry.findVisibleTarget(listOf("active_step"), containerSize)
        }

        var observerInvalidations = 0
        val stateObserver = SnapshotStateObserver { it() }
        stateObserver.start()
        try {
            var observedRect: Rect? = null
            stateObserver.observeReads(
                scope = "spotlight_scope",
                onValueChangedForScope = { observerInvalidations++ }
            ) {
                observedRect = derivedRect.value
            }
            assertEquals(activeRect, observedRect)

            // Moving an unrelated target must NOT invalidate observers of active derivedRect
            Snapshot.withMutableSnapshot {
                registry.updateTarget("other_card", otherToken, Rect(16f, 300f, 300f, 380f))
                registry.updateTarget("other_card_2", Any(), Rect(0f, 400f, 200f, 480f))
            }
            assertEquals(0, observerInvalidations)
            assertEquals(activeRect, derivedRect.value)

            // Moving the active target >= 1f MUST invalidate observer and update derivedRect
            val newActiveRect = Rect(16f, 115f, 300f, 195f)
            Snapshot.withMutableSnapshot {
                registry.updateTarget("active_step", activeToken, newActiveRect)
            }
            assertEquals(1, observerInvalidations)
            assertEquals(newActiveRect, derivedRect.value)
        } finally {
            stateObserver.stop()
            stateObserver.clear()
        }
    }

    @Test
    fun `unregisterTarget respects owning token and setTourActive false clears bounds cleanly`() {
        val registry = TourSpotlightRegistry(initialTourActive = true)
        val oldToken = Any()
        val newToken = Any()

        Snapshot.withMutableSnapshot {
            registry.updateTarget("btn", oldToken, Rect(10f, 10f, 100f, 60f))
            registry.updateTarget("btn", newToken, Rect(10f, 20f, 100f, 70f))
            registry.updateCoachBounds(Rect(0f, 500f, 300f, 700f))
        }

        // Stale token dispose must NOT remove the new token's target
        Snapshot.withMutableSnapshot {
            registry.unregisterTarget("btn", oldToken)
        }
        assertEquals(Rect(10f, 20f, 100f, 70f), registry.snapshotTargets()["btn"])

        // Disabling tour clears all state without leaving stale targets
        Snapshot.withMutableSnapshot {
            registry.setTourActive(false)
        }
        assertFalse(registry.isTourActive)
        assertTrue(registry.snapshotTargets().isEmpty())
        assertNull(registry.coachBounds)

        // Redundant unregister after tour deactivation should be a zero-write no-op
        var snapshotCommits = 0
        val observer = Snapshot.registerApplyObserver { _, _ -> snapshotCommits++ }
        try {
            Snapshot.withMutableSnapshot {
                registry.unregisterTarget("btn", newToken)
                registry.setTourActive(false)
            }
            assertEquals(0, snapshotCommits)
        } finally {
            observer.dispose()
        }
    }
}
