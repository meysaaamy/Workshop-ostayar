package com.workshop.ledger.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainPropertyAndCalendarTest {

    @Test
    fun allocateConservationPropertyAcross500DeterministicRuns() {
        var seed = 0x5EED1403L
        fun nextU32(): Long {
            seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
            return seed
        }
        repeat(500) { iter ->
            val sign = if (nextU32() % 3L == 0L) -1L else 1L
            val total = sign * ((nextU32() % ExactMath.MAX_MONEY) + 1L)
            val count = ((nextU32() % 8L) + 1L).toInt()
            val weights = (0 until count).map {
                val whole = nextU32() % 50L
                val frac = (nextU32() % 4L) * 25L
                Rational.fromDecimalString("$whole.${frac.toString().padStart(2, '0')}")
            }
            val result = ExactMath.allocate(total, weights)
            assertEquals(count, result.size)
            val weightSumPositive = weights.any { it.isPositive() }
            val sumOut = result.sum()
            if (weightSumPositive) {
                assertEquals("Conservation failed at iter=$iter", total, sumOut)
            } else {
                assertTrue(result.all { it == 0L })
            }
        }
    }

    @Test
    fun computeIsStrictlyDeterministic() {
        val sample = StayarEngine.buildSampleProjectAggregate(anchorDateIso = "2025-03-27", nowMillis = 1_700_000_000_000L)
        val first = StayarEngine.compute(sample, DateRangeFilter(), "2025-03-27")
        repeat(10) {
            val next = StayarEngine.compute(sample, DateRangeFilter(), "2025-03-27")
            assertEquals(first, next)
        }
    }

    @Test
    fun jalaliRoundTripAcross130YearsAndLeapBoundaries() {
        val startJdn = JalaliCalendar.j2d(1320, 1, 1)
        val endJdn = JalaliCalendar.j2d(1450, 12, 29)
        var d = startJdn
        var checked = 0
        while (d <= endJdn) {
            val j = JalaliCalendar.d2j(d)
            val g = JalaliCalendar.d2g(d)
            assertEquals("j2d round-trip failed at jdn=$d", d, JalaliCalendar.j2d(j.jy, j.jm, j.jd))
            assertEquals("g2d round-trip failed at jdn=$d", d, JalaliCalendar.g2d(g.gy, g.gm, g.gd))
            d += 1
            checked++
        }
        assertTrue(checked > 47_000)

        // Specific leap boundary assertions
        assertTrue(JalaliCalendar.isLeapJalaaliYear(1399))
        assertTrue(JalaliCalendar.isLeapJalaaliYear(1403))
        assertFalse(JalaliCalendar.isLeapJalaaliYear(1404))
        assertEquals("", JalaliCalendar.jalaliToGregIso("1404/12/30"))
        assertEquals("2025-03-20", JalaliCalendar.jalaliToGregIso("1403/12/30"))
        assertEquals("2021-03-20", JalaliCalendar.jalaliToGregIso("1399/12/30"))
    }

    @Test
    fun maxMoneyDoesNotOverflowInReceiptWageOrCompute() {
        val max = ExactMath.MAX_MONEY // 999,999,999,999L
        val share = StayarEngine.receiptShare("2025-04-01", "2025-04-30", max, DateRangeFilter("2025-04-01", "2025-04-15"))
        assertTrue(share in 1L..max)

        val agg = StayarEngine.buildEmptyProjectAggregate("prj_max", "تست سقف", nowMillis = 1_000L).let { base ->
            base.copy(
                users = base.users + listOf(
                    DomainUser("prj_max", "u_m2", "اوستا ۲", "اوستا", "master", "1.5", true, false, 2L, null),
                    DomainUser("prj_max", "u_s1", "شاگرد ۱", "شاگرد", "apprentice", "1", true, false, 3L, null)
                ),
                wages = listOf(DomainWage("prj_max", "w1", "u_s1", max, "2025-04-01")),
                attendance = listOf(
                    DomainAttendance("prj_max", "2025-04-01", "usr_main_master", "FULL", 16),
                    DomainAttendance("prj_max", "2025-04-01", "u_m2", "FULL", 16),
                    DomainAttendance("prj_max", "2025-04-01", "u_s1", "HOURS", 48)
                ),
                receipts = listOf(
                    DomainReceipt("prj_max", "r1", "2025-04-01", "2025-04-01", max, "واریزی ۱", true, 1L, 1L, null),
                    DomainReceipt("prj_max", "r2", "2025-04-01", "2025-04-01", max, "واریزی ۲", true, 2L, 2L, null)
                ),
                expenses = listOf(
                    DomainExpense("prj_max", "e1", "2025-04-01", "خرج ۱", "cat_1", "shared", 100_000_000_000L, true, 1L, 1L, null)
                )
            )
        }
        val res = StayarEngine.compute(agg, DateRangeFilter(), "2025-04-01")
        assertEquals(max * 2L, res.totalReceipts)
        assertTrue(res.profit > max)
        assertEquals(res.profit, res.masters.sumOf { it.share })
    }

    @Test
    fun exportersPrependUtf8BomAndExactHeaders() {
        val sample = StayarEngine.buildSampleProjectAggregate(anchorDateIso = "2025-03-27", nowMillis = 1_700_000_000_000L)
        val res = StayarEngine.compute(sample, DateRangeFilter(), "2025-03-27")

        val finCsv = DomainExporters.buildFinancialReportCsv(sample, res, "2025-03-27")
        assertTrue(finCsv.startsWith("\uFEFF"))
        assertTrue(finCsv.contains("گزارش جامع مالی — اوستاغلام"))
        assertTrue(finCsv.contains("نام,کارکرد (روز),ضریب,کارکرد نهایی,درصد سهم,سهم پایه,بازپرداخت هزینه شخصی,سهم هزینه شخصی,انتقال داده‌شده,انتقال گرفته‌شده,پیش‌برداشت,مساعده,پاداش,جریمه,تسویه نقدی,مانده نهایی"))
        assertTrue(finCsv.contains("نام,نوع,روز کامل,روز نصفه,ساعتی,ساعت اضافه‌کار,دستمزد پایه,پاداش,جریمه,دستمزد استحقاقی,پرداختی,مساعده,مانده"))

        val auditCsv = DomainExporters.buildDetailedAuditCsv(sample)
        assertTrue(auditCsv.startsWith("\uFEFF"))
        assertTrue(auditCsv.startsWith("\uFEFFنوع رکورد,شناسه,تاریخ جلالی,تاریخ میلادی,شخص / پرداخت‌کننده,گیرنده / دسته,مبلغ یا مقدار,وضعیت در محاسبات,وضعیت ابطال,شرح\r\n"))

        val stmt = DomainExporters.buildIndividualStatementText(sample, res, "usr_reza")
        assertTrue(stmt.contains("صورت‌حساب فردی اوستا — اوستاغلام"))
        assertTrue(stmt.contains("اوستا رضا کریمی"))
    }

    @Test
    fun masterPaidPayoutBalancesCashCommitmentAndHealthCheck() {
        val m1 = DomainUser("p1", "m1", "اوستا اول", "اوستا", "master", "1", true, true, 1L)
        val m2 = DomainUser("p1", "m2", "اوستا دوم", "اوستا", "master", "1", true, false, 2L)
        val s1 = DomainUser("p1", "s1", "شاگرد", "شاگرد", "apprentice", "1", true, false, 3L)
        val base = ProjectAggregate(
            project = DomainProject("p1", "تست پرداخت‌کننده", 1L, profitBasis = "cash"),
            users = listOf(m1, m2, s1),
            wages = listOf(DomainWage("p1", "w1", "s1", 2_000_000L, "2025-05-01")),
            attendance = listOf(
                DomainAttendance("p1", "2025-05-01", "m1", "FULL", 16),
                DomainAttendance("p1", "2025-05-01", "m2", "FULL", 16),
                DomainAttendance("p1", "2025-05-01", "s1", "FULL", 16)
            ),
            receipts = listOf(DomainReceipt("p1", "r1", "2025-05-01", "2025-05-01", 10_000_000L, "", true, 1L, 1L)),
            payouts = listOf(
                DomainPayout("p1", "pay1", "2025-05-01", "s1", payerId = "m1", amount = 2_000_000L, description = "پرداخت توسط اوستا اول", active = true, createdAt = 1L, updatedAt = 1L)
            )
        )

        val cashRes = StayarEngine.compute(base, DateRangeFilter(), "2025-05-01")
        assertEquals(8_000_000L, cashRes.profit)
        assertEquals(2_000_000L, cashRes.totalCashPayouts)
        assertEquals(10_000_000L, cashRes.liquiditySeries.last().net) // fund did not disburse cash
        val m1Cash = cashRes.masters.first { it.user.id == "m1" }
        val m2Cash = cashRes.masters.first { it.user.id == "m2" }
        assertEquals(4_000_000L, m1Cash.share)
        assertEquals(2_000_000L, m1Cash.reimburse)
        assertEquals(6_000_000L, m1Cash.finalBalance)
        assertEquals(4_000_000L, m2Cash.finalBalance)
        assertEquals(10_000_000L, cashRes.masters.sumOf { it.finalBalance })
        assertEquals(0L, cashRes.staff.single().debt)

        val commitRes = StayarEngine.compute(base.copy(project = base.project.copy(profitBasis = "commitment")), DateRangeFilter(), "2025-05-01")
        assertEquals(8_000_000L, commitRes.profit)
        assertEquals(6_000_000L, commitRes.masters.first { it.user.id == "m1" }.finalBalance)
        assertEquals(4_000_000L, commitRes.masters.first { it.user.id == "m2" }.finalBalance)

        // Orphaned payerId is flagged by sanityCheck
        val orphanAgg = base.copy(payouts = listOf(base.payouts.single().copy(payerId = "usr_missing")))
        val orphanRule = StayarEngine.sanityCheck(orphanAgg).rules.first { it.id == "orphan_records" }
        assertEquals(1, orphanRule.orphanCount)
    }

    @Test
    fun masterPayoutModesShareAndJobFromSharedAndOtherMaster() {
        val m1 = DomainUser("p2", "m1", "اوستا یک", "اوستا", "master", "1", true, true, 1L)
        val m2 = DomainUser("p2", "m2", "اوستا دو", "اوستا", "master", "1", true, false, 2L)
        val base = ProjectAggregate(
            project = DomainProject("p2", "تست پرداخت به اوستا", 1L, profitBasis = "cash"),
            users = listOf(m1, m2),
            attendance = listOf(
                DomainAttendance("p2", "2025-05-01", "m1", "FULL", 16),
                DomainAttendance("p2", "2025-05-01", "m2", "FULL", 16)
            ),
            receipts = listOf(DomainReceipt("p2", "r1", "2025-05-01", "2025-05-01", 10_000_000L, "", true, 1L, 1L)),
            payouts = emptyList()
        )

        // 1) master_share from shared fund: profit stays 10M, m1 balance drops 5M -> 3M, cashbox drops to 8M
        val shareSharedAgg = base.copy(
            payouts = listOf(
                DomainPayout("p2", "pay_1", "2025-05-01", "m1", 2_000_000L, "سهم از صندوق", true, 1L, 1L, null, payerId = "shared", payoutMode = "master_share")
            )
        )
        val r1 = StayarEngine.compute(shareSharedAgg, DateRangeFilter(), "2025-05-01")
        assertEquals(10_000_000L, r1.profit)
        assertEquals(8_000_000L, r1.liquiditySeries.last().net)
        assertEquals(3_000_000L, r1.masters.first { it.user.id == "m1" }.finalBalance)
        assertEquals(5_000_000L, r1.masters.first { it.user.id == "m2" }.finalBalance)
        assertEquals("ok", StayarEngine.sanityCheck(shareSharedAgg, r1).rules.first { it.id == "no_master_payout" }.severity)

        // 2) master_share from other master (m2): profit stays 10M, cashbox stays 10M, m1=3M, m2=7M
        val shareOtherAgg = base.copy(
            payouts = listOf(
                DomainPayout("p2", "pay_2", "2025-05-01", "m1", 2_000_000L, "سهم از اوستا دو", true, 1L, 1L, null, payerId = "m2", payoutMode = "master_share")
            )
        )
        val r2 = StayarEngine.compute(shareOtherAgg, DateRangeFilter(), "2025-05-01")
        assertEquals(10_000_000L, r2.profit)
        assertEquals(10_000_000L, r2.liquiditySeries.last().net)
        assertEquals(3_000_000L, r2.masters.first { it.user.id == "m1" }.finalBalance)
        assertEquals(7_000_000L, r2.masters.first { it.user.id == "m2" }.finalBalance)

        // 3) master_job from shared fund: profit drops to 8M, cashbox drops to 8M, m1=4M, m2=4M
        val jobSharedAgg = base.copy(
            payouts = listOf(
                DomainPayout("p2", "pay_3", "2025-05-01", "m1", 2_000_000L, "از کار صندوق", true, 1L, 1L, null, payerId = "shared", payoutMode = "master_job")
            )
        )
        val r3 = StayarEngine.compute(jobSharedAgg, DateRangeFilter(), "2025-05-01")
        assertEquals(8_000_000L, r3.profit)
        assertEquals(8_000_000L, r3.liquiditySeries.last().net)
        assertEquals(4_000_000L, r3.masters.first { it.user.id == "m1" }.finalBalance)
        assertEquals(4_000_000L, r3.masters.first { it.user.id == "m2" }.finalBalance)

        // 4) master_job from other master (m2): profit drops to 8M, cashbox stays 10M, m1=4M, m2=6M (4M share + 2M reimburse)
        val jobOtherAgg = base.copy(
            payouts = listOf(
                DomainPayout("p2", "pay_4", "2025-05-01", "m1", 2_000_000L, "از کار اوستا دو", true, 1L, 1L, null, payerId = "m2", payoutMode = "master_job")
            )
        )
        val r4 = StayarEngine.compute(jobOtherAgg, DateRangeFilter(), "2025-05-01")
        assertEquals(8_000_000L, r4.profit)
        assertEquals(10_000_000L, r4.liquiditySeries.last().net)
        assertEquals(4_000_000L, r4.masters.first { it.user.id == "m1" }.finalBalance)
        assertEquals(6_000_000L, r4.masters.first { it.user.id == "m2" }.finalBalance)
        assertEquals("ok", StayarEngine.sanityCheck(jobOtherAgg, r4).rules.first { it.id == "no_master_payout" }.severity)
    }
}
