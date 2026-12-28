package com.workshop.ledger.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StayarDomainHelpersTest {

    @Test
    fun typedConfirmOk_normalizesArabicCharsZwnjAndWhitespace() {
        assertTrue(StayarDomainHelpers.typedConfirmOk("قفل", "قفل"))
        assertTrue(StayarDomainHelpers.typedConfirmOk("  قفل  ", "قفل"))
        assertTrue(StayarDomainHelpers.typedConfirmOk("باز‌کردن", "باز کردن"))
        assertTrue(StayarDomainHelpers.typedConfirmOk("پاك", "پاک"))
        assertTrue(StayarDomainHelpers.typedConfirmOk("ياسر", "یاسر"))
        assertFalse(StayarDomainHelpers.typedConfirmOk("حذف نکن", "حذف"))
        assertFalse(StayarDomainHelpers.typedConfirmOk("قفل", ""))
    }

    @Test
    fun sunHysteresis_enforces8000On3000OffAnd5000MsHold() {
        var s = StayarDomainHelpers.SunState()

        // Below 8000 does not trigger
        s = StayarDomainHelpers.SunHysteresis.sunStep(s, lux = 7999L, nowMs = 1_000L)
        assertFalse(s.active)
        assertNull(s.candidateSinceMs)

        // First sample >= 8000 starts hold timer
        s = StayarDomainHelpers.SunHysteresis.sunStep(s, lux = 8500L, nowMs = 2_000L)
        assertFalse(s.active)
        assertEquals(2_000L, s.candidateSinceMs)

        // 4999ms later still inactive
        s = StayarDomainHelpers.SunHysteresis.sunStep(s, lux = 9000L, nowMs = 6_999L)
        assertFalse(s.active)

        // Drop below 8000 resets candidate
        s = StayarDomainHelpers.SunHysteresis.sunStep(s, lux = 5000L, nowMs = 7_500L)
        assertFalse(s.active)
        assertNull(s.candidateSinceMs)

        // Re-start >= 8000 and hold full 5000ms -> turns ON
        s = StayarDomainHelpers.SunHysteresis.sunStep(s, lux = 8000L, nowMs = 10_000L)
        s = StayarDomainHelpers.SunHysteresis.sunStep(s, lux = 8000L, nowMs = 15_000L)
        assertTrue(s.active)

        // Deadband [3000..8000) stays ON
        s = StayarDomainHelpers.SunHysteresis.sunStep(s, lux = 3000L, nowMs = 20_000L)
        assertTrue(s.active)
        assertNull(s.candidateSinceMs)

        // Drop < 3000 and hold 5000ms -> turns OFF
        s = StayarDomainHelpers.SunHysteresis.sunStep(s, lux = 2999L, nowMs = 21_000L)
        assertTrue(s.active)
        s = StayarDomainHelpers.SunHysteresis.sunStep(s, lux = 1500L, nowMs = 25_999L)
        assertTrue(s.active)
        s = StayarDomainHelpers.SunHysteresis.sunStep(s, lux = 1500L, nowMs = 26_000L)
        assertFalse(s.active)
    }

    @Test
    fun storageMetrics_formatsUnitsUpgradesAt1024BoundaryAndClassifiesQuotas() {
        assertEquals("۰ بایت", StayarDomainHelpers.StorageMetrics.formatBytes(0L))
        assertEquals("۵۱۲ بایت", StayarDomainHelpers.StorageMetrics.formatBytes(512L))
        assertEquals("۱٫۵ کیلوبایت", StayarDomainHelpers.StorageMetrics.formatBytes(1536L))

        // 1024 * 1024 - 1 = 1048575 bytes = 1023.999 KB -> rounds to 1024.0 KB -> upgrades to 1 MB!
        assertEquals("۱ مگابایت", StayarDomainHelpers.StorageMetrics.formatBytes(1_048_575L))

        assertEquals(80, StayarDomainHelpers.StorageMetrics.usagePercent(80L, 100L))
        assertEquals("ok", StayarDomainHelpers.StorageMetrics.quotaLevel(79L, 100L))
        assertEquals("warn", StayarDomainHelpers.StorageMetrics.quotaLevel(80L, 100L))
        assertEquals("crit", StayarDomainHelpers.StorageMetrics.quotaLevel(95L, 100L))
    }

    @Test
    fun officialHolidays_covers1403to1405HandlesOverlapsAndDetectsUncoveredYears() {
        assertTrue(StayarDomainHelpers.OfficialHolidays.hasYearCoverage(1403))
        assertTrue(StayarDomainHelpers.OfficialHolidays.hasYearCoverage(1404))
        assertTrue(StayarDomainHelpers.OfficialHolidays.hasYearCoverage(1405))
        assertFalse(StayarDomainHelpers.OfficialHolidays.hasYearCoverage(1410))

        val y1404 = StayarDomainHelpers.OfficialHolidays.officialHolidaysForJalaliYear(1404)
        assertTrue(y1404.size > 20)

        // 1 Farvardin 1404 = 2025-03-21 (official solar Nowruz)
        val nowruzIso = JalaliCalendar.jdnToGregIso(JalaliCalendar.j2d(1404, 1, 1))
        val (officialBadge, officialTitle) = StayarDomainHelpers.OfficialHolidays.combinedHolidayInfo(nowruzIso)
        assertEquals("رسمی", officialBadge)
        assertNotNull(officialTitle)

        // Custom holiday overlapping an official holiday must yield "رسمی، دلخواه"
        val (overlapBadge, overlapTitle) = StayarDomainHelpers.OfficialHolidays.combinedHolidayInfo(
            nowruzIso,
            listOf(DomainHoliday(date = nowruzIso, title = "تعطیلی کارگاه"))
        )
        assertEquals("رسمی، دلخواه", overlapBadge)
        assertTrue(overlapTitle!!.contains("تعطیلی کارگاه"))

        // Custom-only holiday on non-Friday workday (1404/02/06 Saturday = 2025-04-26)
        val workdayIso = JalaliCalendar.jdnToGregIso(JalaliCalendar.j2d(1404, 2, 6))
        val (customBadge, customTitle) = StayarDomainHelpers.OfficialHolidays.combinedHolidayInfo(
            workdayIso,
            listOf(DomainHoliday(date = workdayIso, title = "بتن‌ریزی"))
        )
        assertEquals("دلخواه", customBadge)
        assertEquals("بتن‌ریزی", customTitle)
    }

    @Test
    fun diffSnapshotsAndRevertConflicts_detectChangesAndNewerCommits() {
        val users = mapOf("usr_1" to "علی رضایی")
        val cats = mapOf("cat_1" to "مصالح ساختمانی")
        val before = """{"amount":500000,"categoryId":"cat_1","userId":"usr_1","date":"2025-03-21","seq":1}"""
        val after = """{"amount":750000,"categoryId":"cat_1","userId":"usr_1","date":"2025-03-22","seq":2}"""

        val diffs = StayarDomainHelpers.diffSnapshots(before, after, users, cats)
        assertEquals(2, diffs.size)
        assertEquals("مبلغ", diffs[0].label)
        assertTrue(diffs[0].beforeValue.contains("۵۰۰٬۰۰۰"))
        assertTrue(diffs[0].afterValue.contains("۷۵۰٬۰۰۰"))
        assertEquals("تاریخ", diffs[1].label)

        val target = DomainAuditEntry("aud_1", "p", "expenses", "exp_1", "UPDATE", before, after, at = 1_000L)
        val newerSame = DomainAuditEntry("aud_2", "p", "expenses", "exp_1", "VOID", after, after, at = 2_000L)
        val newerOther = DomainAuditEntry("aud_3", "p", "expenses", "exp_2", "UPDATE", before, after, at = 3_000L)
        val olderSame = DomainAuditEntry("aud_0", "p", "expenses", "exp_1", "CREATE", null, before, at = 500L)

        val conflicts = StayarDomainHelpers.revertConflicts(target, listOf(olderSame, target, newerSame, newerOther))
        assertEquals(listOf(newerSame), conflicts)
    }

    @Test
    fun deleteImpactAndCategoryUsage_countOnlyActiveRecords() {
        val agg = ProjectAggregate(
            project = DomainProject("p", "تست", 1L),
            users = listOf(DomainUser("p", "u1", "کارگر ۱", type = "apprentice", createdAt = 1L)),
            wages = listOf(DomainWage("p", "w1", "u1", 1_000_000L, "2025-03-21")),
            attendance = listOf(
                DomainAttendance("p", "2025-03-21", "u1", "FULL", 16, id = "a1"),
                DomainAttendance("p", "2025-03-22", "u1", "FULL", 16, id = "a_void", voidedAt = 99L)
            ),
            expenses = listOf(
                DomainExpense("p", "e1", "2025-03-21", "سیمان", "cat_1", "u1", 200_000L, true, 1L, 1L),
                DomainExpense("p", "e2", "2025-03-21", "گچ", "cat_1", "shared", 100_000L, true, 1L, 1L, voidedAt = 50L)
            ),
            payouts = listOf(DomainPayout("p", "pay1", "2025-03-21", "u1", 300_000L, createdAt = 1L, updatedAt = 1L)),
            periods = listOf(DomainPeriod("per1", "p", "2025-03-21", "2025-03-30", status = "locked"))
        )

        val userImpact = StayarDomainHelpers.computeUserDeleteImpact(agg, "u1")
        assertEquals(4, userImpact.totalAffected)
        assertTrue(userImpact.details.any { it.contains("۱ ردیف حضور") })

        val projectImpact = StayarDomainHelpers.computeProjectDeleteImpact(agg)
        assertEquals(4, projectImpact.totalAffected)
        assertTrue(projectImpact.details.any { it.contains("۱ دوره قفل‌شده") })

        assertEquals(1, StayarDomainHelpers.computeCategoryUsageCount(agg, "cat_1"))
    }
}
