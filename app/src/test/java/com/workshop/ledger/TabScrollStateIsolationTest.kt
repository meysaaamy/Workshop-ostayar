package com.workshop.ledger

import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.TabDestination
import com.workshop.ledger.ui.tabSaveableKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabScrollStateIsolationTest {

    @Test
    fun tabSaveableKey_isolatesDifferentProjectsForSameRoute() {
        for (nav in NavKey.entries) {
            val k1 = tabSaveableKey("project_a", nav)
            val k2 = tabSaveableKey("project_b", nav)
            assertNotEquals("Keys must differ across projects for ${nav.routeId}", k1, k2)
            assertEquals("Key must be deterministic for same project & route", k1, tabSaveableKey("project_a", nav))
        }
    }

    @Test
    fun tabSaveableKey_isUniqueAcrossAllRoutesWithinSameProject() {
        val keys = NavKey.entries.map { tabSaveableKey("project_main", it) }
        assertEquals(NavKey.entries.size, keys.toSet().size)
        assertTrue(keys.all { it.startsWith("project_main::") })
    }

    @Test
    fun tabDestination_equalityTracksBothProjectAndRoute() {
        val d1 = TabDestination(projectId = "p1", nav = NavKey.EXPENSES)
        val d1Same = TabDestination(projectId = "p1", nav = NavKey.EXPENSES)
        val d2OtherTab = TabDestination(projectId = "p1", nav = NavKey.TODAY)
        val d3OtherProject = TabDestination(projectId = "p2", nav = NavKey.EXPENSES)

        assertEquals(d1, d1Same)
        assertNotEquals(d1, d2OtherTab)
        assertNotEquals(d1, d3OtherProject)
    }
}
