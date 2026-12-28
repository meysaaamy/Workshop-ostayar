package com.workshop.ledger

import androidx.compose.ui.unit.dp
import com.workshop.ledger.ui.tour.TOAST_COMPACT_BOTTOM_DP
import com.workshop.ledger.ui.tour.TOAST_EXPANDED_BOTTOM_DP
import com.workshop.ledger.ui.tour.TOUR_COACH_COMPACT_BOTTOM_DP
import com.workshop.ledger.ui.tour.TOUR_COACH_EXPANDED_BOTTOM_DP
import com.workshop.ledger.ui.tour.TOUR_TOAST_SAFE_GAP_DP
import com.workshop.ledger.ui.tour.computeToastBottomPaddingDp
import com.workshop.ledger.ui.tour.tourCoachBottomClearanceDp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TourSnackbarClearanceTest {

    @Test
    fun inactiveOrTopDockedTourKeepsExactNormalToastPosition() {
        assertEquals(TOAST_COMPACT_BOTTOM_DP, computeToastBottomPaddingDp(isExpandedWidth = false, bottomDockedCoachHeightDp = 0.dp))
        assertEquals(TOAST_EXPANDED_BOTTOM_DP, computeToastBottomPaddingDp(isExpandedWidth = true, bottomDockedCoachHeightDp = 0.dp))
        assertEquals(TOAST_COMPACT_BOTTOM_DP, computeToastBottomPaddingDp(isExpandedWidth = false, bottomDockedCoachHeightDp = (-10).dp))
        assertEquals(TOAST_EXPANDED_BOTTOM_DP, computeToastBottomPaddingDp(isExpandedWidth = true, bottomDockedCoachHeightDp = (-10).dp))
    }

    @Test
    fun compactBottomDockedCoachMaintainsSafeGapAboveCoachTop() {
        val coachHeight = 220.dp
        val padding = computeToastBottomPaddingDp(isExpandedWidth = false, bottomDockedCoachHeightDp = coachHeight)
        val coachTop = tourCoachBottomClearanceDp(isExpandedWidth = false) + coachHeight
        assertEquals(TOUR_COACH_COMPACT_BOTTOM_DP + coachHeight + TOUR_TOAST_SAFE_GAP_DP, padding)
        assertTrue(padding - coachTop >= 8.dp)
    }

    @Test
    fun expandedBottomDockedCoachMaintainsSafeGapAboveCoachTop() {
        val coachHeight = 190.dp
        val padding = computeToastBottomPaddingDp(isExpandedWidth = true, bottomDockedCoachHeightDp = coachHeight)
        val coachTop = tourCoachBottomClearanceDp(isExpandedWidth = true) + coachHeight
        assertEquals(TOUR_COACH_EXPANDED_BOTTOM_DP + coachHeight + TOUR_TOAST_SAFE_GAP_DP, padding)
        assertTrue(padding - coachTop >= 8.dp)
    }

    @Test
    fun ultraShortCoachNeverLowersToastBelowBaseline() {
        // Compact: 94 + 1 + 8 = 103dp <= baseline 104dp -> keeps 104dp
        assertEquals(TOAST_COMPACT_BOTTOM_DP, computeToastBottomPaddingDp(isExpandedWidth = false, bottomDockedCoachHeightDp = 1.dp))
        // Expanded: 20 + 1 + 8 = 29dp > baseline 24dp -> preserves exact 8dp gap above coach top
        assertEquals(29.dp, computeToastBottomPaddingDp(isExpandedWidth = true, bottomDockedCoachHeightDp = 1.dp))
    }

    @Test
    fun expandingCoachCardPushesToastProportionallyHigher() {
        val collapsedPadding = computeToastBottomPaddingDp(isExpandedWidth = false, bottomDockedCoachHeightDp = 120.dp)
        val expandedPadding = computeToastBottomPaddingDp(isExpandedWidth = false, bottomDockedCoachHeightDp = 280.dp)
        assertEquals(160.dp, expandedPadding - collapsedPadding)
    }
}
