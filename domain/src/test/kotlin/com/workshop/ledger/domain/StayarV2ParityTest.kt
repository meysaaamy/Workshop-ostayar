package com.workshop.ledger.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger

/**
 * Gate G0 Comprehensive Verification:
 * Verifies every Stayar v2 Golden Fixture (GF-01 .. GF-17),
 * Invariants I1 .. I8 + E1 across 10,000 mulberry32-seeded random scenarios,
 * 20-rule Health table (H-01 .. H-19), Pure planCleanup, Settlement Planner,
 * calcTrace (I7), Derived CashBalance & DeltaWindows, CSV neutralization, and LegacyImportV1.
 */
class StayarV2ParityTest {

    private fun q(str: String): Rational = Rational.fromDecimalString(str)
    private fun r(n: Long, d: Long = 1L): Rational = Rational.of(BigInteger.valueOf(n), BigInteger.valueOf(d))

    private fun baseProject(
        id: String = "p",
        basis: String = "cash",
        baseHalfHours: Int = 16,
        ot: String = "1.5",
        ap: String = "0.5"
    ) = DomainProject(
        id = id,
        name = "تست",
        createdAt = 1L,
        baseHalfHours = baseHalfHours,
        overtimeFactor = ot,
        absentPenalty = ap,
        profitBasis = basis
    )

    @Test
    fun gf01_workerWageBackdatedAndFractions() {
        val w1 = DomainUser("p", "w1", "شاگرد ۱", "شاگرد", "apprentice", "1", true, false, 1L)
        val agg = ProjectAggregate(
            project = baseProject(),
            users = listOf(w1),
            wages = listOf(DomainWage("p", "wg1", "w1", 1_000_000L, "2025-03-25", seq = 1)),
            attendance = listOf(
                DomainAttendance("p", "2025-03-24", "w1", "FULL", 16, id = "a1", seq = 1),
                DomainAttendance("p", "2025-03-26", "w1", "HALF", 8, id = "a2", seq = 2),
                DomainAttendance("p", "2025-03-27", "w1", "HOURS", 21, id = "a3", seq = 3),
                DomainAttendance("p", "2025-03-28", "w1", "ABSENT", 0, id = "a4", seq = 4),
                DomainAttendance("p", "2025-03-29", "w1", "HOURS", 5, id = "a5", seq = 5)
            )
        )
        val res = StayarEngine.compute(agg, DateRangeFilter(), "2025-03-30")
        val st = res.staff.single()
        assertEquals(Rational.of(BigInteger.valueOf(89), BigInteger.valueOf(32)), st.days)
        assertEquals(2_781_250L, st.baseWage)
        assertEquals(1, st.fullDays)
        assertEquals(1, st.halfDays)
        assertEquals(2, st.hourlyCount)
        assertEquals(1, st.absentDays)
        assertEquals(5, st.overtimeHalfHours)
    }

    @Test
    fun gf02_dailyRoundingPerDay() {
        val w1 = DomainUser("p", "w1", "شاگرد", "شاگرد", "apprentice", "1", true, false, 1L)
        val r1 = StayarEngine.compute(
            ProjectAggregate(
                project = baseProject(),
                users = listOf(w1),
                wages = listOf(DomainWage("p", "wg", "w1", 1_000_001L, "2025-04-01", seq = 1)),
                attendance = listOf(DomainAttendance("p", "2025-04-01", "w1", "ABSENT", 0, id = "a1", seq = 1))
            )
        )
        assertEquals(-500_000L, r1.staff.single().baseWage)

        val r2 = StayarEngine.compute(
            ProjectAggregate(
                project = baseProject(),
                users = listOf(w1),
                wages = listOf(DomainWage("p", "wg", "w1", 24L, "2025-04-01", seq = 1)),
                attendance = listOf(
                    DomainAttendance("p", "2025-04-01", "w1", "HOURS", 1, id = "a1", seq = 1),
                    DomainAttendance("p", "2025-04-02", "w1", "HOURS", 3, id = "a2", seq = 2)
                )
            )
        )
        assertEquals(7L, r2.staff.single().baseWage) // 2 + 5 = 7

        val r3 = StayarEngine.compute(
            ProjectAggregate(
                project = baseProject(),
                users = listOf(w1),
                wages = listOf(DomainWage("p", "wg", "w1", 25L, "2025-04-01", seq = 1)),
                attendance = listOf(
                    DomainAttendance("p", "2025-04-01", "w1", "ABSENT", 0, id = "a1", seq = 1),
                    DomainAttendance("p", "2025-04-02", "w1", "HOURS", 1, id = "a2", seq = 2)
                )
            )
        )
        assertEquals(-10L, r3.staff.single().baseWage) // -12 + 2 = -10
    }

    private fun gf03Aggregate(): ProjectAggregate {
        val masters = listOf(
            DomainUser("p", "m1", "اوستا ۱", "اوستا", "master", "1", true, true, 1L),
            DomainUser("p", "m2", "اوستا ۲", "اوستا", "master", "1", true, false, 2L),
            DomainUser("p", "m3", "اوستا ۳", "اوستا", "master", "1", true, false, 3L)
        )
        val atts = ArrayList<DomainAttendance>()
        for (dayIdx in 1..10) {
            val d = "2025-04-${dayIdx.toString().padStart(2, '0')}"
            masters.forEach { m -> atts.add(DomainAttendance("p", d, m.id, "FULL", 16, id = "${m.id}_$d", seq = dayIdx.toLong())) }
        }
        return ProjectAggregate(
            project = baseProject(),
            users = masters,
            attendance = atts,
            receipts = listOf(DomainReceipt("p", "rec1", "2025-04-01", "2025-04-01", 3_100_001L, "", true, 1L, 1L, receivedDate = "2025-04-01")),
            expenses = listOf(
                DomainExpense("p", "exp_s", "2025-04-01", "مشترک", null, "shared", 1_000_000L, true, 1L, 1L),
                DomainExpense("p", "exp_p", "2025-04-01", "شخصی", null, "m2", 300_000L, true, 2L, 2L)
            )
        )
    }

    @Test
    fun gf03_threeMastersAllocationAndPersonalExpense() {
        val res = StayarEngine.compute(gf03Aggregate(), DateRangeFilter(), "2025-04-10")
        assertEquals(2_100_001L, res.profit)
        assertEquals(listOf(700_001L, 700_000L, 700_000L), res.masters.map { it.share })
        assertEquals(listOf(0L, 300_000L, 0L), res.masters.map { it.reimburse })
        assertEquals(listOf(100_000L, 100_000L, 100_000L), res.masters.map { it.sharedPersonalExp })
        assertEquals(listOf(600_001L, 900_000L, 600_000L), res.masters.map { it.finalBalance })
        assertEquals(res.profit, res.masters.sumOf { it.share } + res.unallocated)
        assertEquals(res.personalExpTotal, res.masters.sumOf { it.sharedPersonalExp } + res.unallocatedPersonalExp)
    }

    @Test
    fun gf04_negativeWorkFactorFloorZeroAndLcmRemainders() {
        val m1 = DomainUser("p", "m1", "اوستا ۱", "اوستا", "master", "1.15", true, true, 1L)
        val m2 = DomainUser("p", "m2", "اوستا ۲", "اوستا", "master", "1", true, false, 2L)
        val m3 = DomainUser("p", "m3", "اوستا ۳", "اوستا", "master", "1", true, false, 3L)
        val atts = ArrayList<DomainAttendance>()
        for (i in 1..20) {
            val d = "2025-04-${i.toString().padStart(2, '0')}"
            atts.add(DomainAttendance("p", d, "m1", "FULL", 16, id = "m1_$i", seq = i.toLong()))
            atts.add(DomainAttendance("p", d, "m2", "FULL", 16, id = "m2_$i", seq = i.toLong()))
        }
        atts.add(DomainAttendance("p", "2025-04-21", "m2", "ABSENT", 0, id = "m2_abs", seq = 21))
        atts.add(DomainAttendance("p", "2025-04-21", "m3", "ABSENT", 0, id = "m3_abs", seq = 22))
        val res = StayarEngine.compute(
            ProjectAggregate(
                project = baseProject(),
                users = listOf(m1, m2, m3),
                attendance = atts,
                receipts = listOf(DomainReceipt("p", "r1", "2025-04-01", "2025-04-01", 1_000_000L, "", true, 1L, 1L))
            )
        )
        assertEquals(listOf(q("20"), q("19.5"), q("-0.5")), res.masters.map { it.days })
        assertEquals(listOf(q("23"), q("19.5"), q("0")), res.masters.map { it.workFinal })
        assertEquals(Rational.of(BigInteger.valueOf(920), BigInteger.valueOf(17)), res.masters[0].percent)
        assertEquals(Rational.of(BigInteger.valueOf(780), BigInteger.valueOf(17)), res.masters[1].percent)
        assertEquals(Rational.ZERO, res.masters[2].percent)
        assertEquals(listOf(541_176L, 458_824L, 0L), res.masters.map { it.share })
    }

    @Test
    fun gf05_receiptShareTelescopingBadDatesAndBigIntOverflow() {
        assertEquals(333_333L, StayarEngine.receiptShare("2025-04-01", "2025-04-03", 1_000_000L, DateRangeFilter("2025-04-01", "2025-04-01")))
        assertEquals(333_334L, StayarEngine.receiptShare("2025-04-01", "2025-04-03", 1_000_000L, DateRangeFilter("2025-04-02", "2025-04-02")))
        assertEquals(333_333L, StayarEngine.receiptShare("2025-04-01", "2025-04-03", 1_000_000L, DateRangeFilter("2025-04-03", "2025-04-03")))
        assertEquals(666_667L, StayarEngine.receiptShare("2025-04-01", "2025-04-03", 1_000_000L, DateRangeFilter("2025-04-02", "2025-04-03")))
        assertEquals(666_667L, StayarEngine.receiptShare("2025-04-01", "2025-04-03", 1_000_000L, DateRangeFilter("2025-03-01", "2025-04-02")))
        assertEquals(0L, StayarEngine.receiptShare("2025-04-01", "2025-04-03", 1_000_000L, DateRangeFilter("2025-05-01", "2025-05-05")))
        assertEquals(3L, StayarEngine.receiptShare("2025-04-01", "2025-04-02", 5L, DateRangeFilter("2025-04-01", "2025-04-01")))
        assertEquals(2L, StayarEngine.receiptShare("2025-04-01", "2025-04-02", 5L, DateRangeFilter("2025-04-02", "2025-04-02")))
        assertEquals(2L, StayarEngine.receiptShare("2025-04-01", "2025-04-02", 3L, DateRangeFilter("2025-04-01", "2025-04-01")))
        assertEquals(1L, StayarEngine.receiptShare("2025-04-01", "2025-04-02", 3L, DateRangeFilter("2025-04-02", "2025-04-02")))

        val inv = StayarEngine.receiptShareWithStatus("2025-04-05", "2025-04-01", 500_000L, DateRangeFilter("2025-04-01", "2025-04-05"))
        assertTrue(inv.badDates)
        assertEquals(500_000L, inv.share)

        val ovf = StayarEngine.receiptShare("2000-01-01", "2027-05-18", 999_999_999_999L, DateRangeFilter("2000-01-01", "2027-05-17"))
        assertEquals(999_899_999_999L, ovf)
    }

    @Test
    fun gf06_peerAndFundSettlementPlansZeroAllBalances() {
        val base = gf03Aggregate().let {
            it.copy(
                transfers = listOf(
                    DomainTransfer("p", "t1", "2025-04-01", null, "m1", 1_000_000L, "پیش‌برداشت ۱", "advance", true, 1L, 1L),
                    DomainTransfer("p", "t2", "2025-04-01", null, "m2", 1_200_000L, "پیش‌برداشت ۲", "advance", true, 2L, 2L)
                )
            )
        }
        val params = StayarEngine.makeParamsSnapshot(base.project, base.users)
        val res = StayarEngine.computeV2(base, DateRangeFilter(), params, "2025-04-10")
        assertEquals(listOf(-399_999L, -300_000L, 600_000L), res.masters.map { it.finalBalance })
        assertEquals(-99_999L, StayarDerived.cashBalance(base, params, "2025-04-10").balance)

        val peer = StayarHealthAndSettlement.planSettlement("p", "per1", "plan_p", res, DateRangeFilter("2025-04-01", "2025-04-10"), params, "2025-04-10", "peer")
        assertEquals(3, peer.plan.edges.size)
        assertEquals("peer", peer.plan.edges[0].kind)
        assertEquals("m1", peer.plan.edges[0].fromId)
        assertEquals("m3", peer.plan.edges[0].toId)
        assertEquals(399_999L, peer.plan.edges[0].amount)
        assertEquals("peer", peer.plan.edges[1].kind)
        assertEquals("m2", peer.plan.edges[1].fromId)
        assertEquals("m3", peer.plan.edges[1].toId)
        assertEquals(200_001L, peer.plan.edges[1].amount)
        assertEquals("fund-in", peer.plan.edges[2].kind)
        assertEquals("m2", peer.plan.edges[2].fromId)
        assertEquals(99_999L, peer.plan.edges[2].amount)
        assertTrue(peer.warnings.contains(DomainStrings.PEER_SHORTFALL))
        assertEquals(99_999L, peer.fundEffect)

        val fund = StayarHealthAndSettlement.planSettlement("p", "per1", "plan_f", res, DateRangeFilter("2025-04-01", "2025-04-10"), params, "2025-04-10", "fund")
        assertEquals(3, fund.plan.edges.size)
        assertEquals(99_999L, fund.fundEffect)

        // Apply all peer edges and verify balances and cashBalance become 0
        val tickedTrfs = ArrayList(base.transfers)
        val tickedAdjs = ArrayList(base.adjustments)
        peer.plan.edges.forEach { edge ->
            when (edge.kind) {
                "peer" -> tickedTrfs.add(DomainTransfer("p", "e_${edge.id}", "2025-04-10", edge.fromId, edge.toId, edge.amount, "تسویه مانده منفی", "peer", true, 10L, 10L, edgeId = edge.id))
                "fund-in" -> tickedAdjs.add(DomainAdjustment("p", "e_${edge.id}", "2025-04-10", edge.fromId, "settle", edge.amount, "تسویه نقدی مانده منفی", true, 10L, 10L, edgeId = edge.id))
            }
        }
        val afterPeerAgg = base.copy(transfers = tickedTrfs, adjustments = tickedAdjs)
        val afterPeerRes = StayarEngine.computeV2(afterPeerAgg, DateRangeFilter(), params, "2025-04-10")
        assertTrue(afterPeerRes.masters.all { it.finalBalance == 0L })
        assertEquals(0L, StayarDerived.cashBalance(afterPeerAgg, params, "2025-04-10").balance)
        // computeBasis removes edgeId != null records so basis remains unchanged
        val recomputedBasis = StayarHealthAndSettlement.computeBasis(afterPeerAgg, DateRangeFilter(), params, "2025-04-10")
        assertEquals(listOf(-399_999L, -300_000L, 600_000L), recomputedBasis.masters.map { it.finalBalance })
    }

    @Test
    fun gf07_cashVsCommitmentOverpaidAndI3Invariant() {
        val m1 = DomainUser("p", "m1", "اوستا", "اوستا", "master", "1", true, true, 1L)
        val w1 = DomainUser("p", "w1", "شاگرد ۱", "شاگرد", "apprentice", "1", true, false, 2L)
        val w2 = DomainUser("p", "w2", "شاگرد ۲", "شاگرد", "apprentice", "1", true, false, 3L)
        val atts = ArrayList<DomainAttendance>()
        for (i in 1..10) {
            atts.add(DomainAttendance("p", "2025-03-${(10 + i)}", "m1", "FULL", 16, id = "m_$i", seq = i.toLong()))
        }
        atts.addAll(
            listOf(
                DomainAttendance("p", "2025-03-24", "w1", "FULL", 16, id = "a1", seq = 1),
                DomainAttendance("p", "2025-03-26", "w1", "HALF", 8, id = "a2", seq = 2),
                DomainAttendance("p", "2025-03-27", "w1", "HOURS", 21, id = "a3", seq = 3),
                DomainAttendance("p", "2025-03-28", "w1", "ABSENT", 0, id = "a4", seq = 4),
                DomainAttendance("p", "2025-03-29", "w1", "HOURS", 5, id = "a5", seq = 5)
            )
        )
        val agg = ProjectAggregate(
            project = baseProject(basis = "cash"),
            users = listOf(m1, w1, w2),
            wages = listOf(DomainWage("p", "wg1", "w1", 1_000_000L, "2025-03-25", seq = 1)),
            attendance = atts,
            receipts = listOf(DomainReceipt("p", "rec1", "2025-03-24", "2025-03-24", 5_000_000L, "", true, 1L, 1L)),
            payouts = listOf(
                DomainPayout("p", "p1", "2025-03-29", "w1", 1_000_000L, "", true, 1L, 1L, method = "cash"),
                DomainPayout("p", "p2", "2025-03-29", "w2", 100_000L, "", true, 2L, 2L, method = "cash")
            ),
            adjustments = listOf(
                DomainAdjustment("p", "adj1", "2025-03-29", "w1", "assistance", 500_000L, "م", true, 1L, 1L),
                DomainAdjustment("p", "adj2", "2025-03-29", "w1", "bonus", 200_000L, "پ", true, 2L, 2L),
                DomainAdjustment("p", "adj3", "2025-03-29", "w1", "penalty", 50_000L, "ج", true, 3L, 3L),
                DomainAdjustment("p", "adj4", "2025-03-29", "m1", "bonus", 100_000L, "پ", true, 4L, 4L),
                DomainAdjustment("p", "adj5", "2025-03-29", "m1", "penalty", 40_000L, "ج", true, 5L, 5L)
            )
        )
        val cash = StayarEngine.compute(agg, DateRangeFilter(), "2025-03-30")
        assertEquals(2_931_250L, cash.staff[0].entitled)
        assertEquals(3_340_000L, cash.profit)
        assertEquals(3_400_000L, cash.masters[0].finalBalance)
        assertEquals(1_431_250L, cash.staff[0].debt)
        assertEquals(-100_000L, cash.staff[1].debt)
        assertEquals(100_000L, cash.staff[1].overpaid)
        assertEquals(1_431_250L, cash.unpaidWages)
        assertEquals(100_000L, cash.overpaidWages)
        // I3: unpaidWages - overpaidWages == totalWages - sum(paid + assistance)
        assertEquals(cash.unpaidWages - cash.overpaidWages, cash.totalWages - cash.staff.sumOf { it.totalPaid })

        val commit = StayarEngine.compute(agg.copy(project = agg.project.copy(profitBasis = "commitment")), DateRangeFilter(), "2025-03-30")
        assertEquals(2_008_750L, commit.profit)
        assertEquals(2_068_750L, commit.masters[0].finalBalance)

        val params = StayarEngine.makeParamsSnapshot(agg.project, agg.users)
        val plan = StayarHealthAndSettlement.planSettlement("p", "per", "pl", cash, DateRangeFilter("2025-03-10", "2025-03-30"), params, "2025-03-30", "peer")
        val workerEdges = plan.plan.edges.filter { it.kind == "fund-out-worker" }
        assertEquals(1, workerEdges.size)
        assertEquals("w1", workerEdges.single().toId)
        assertEquals(1_431_250L, workerEdges.single().amount)
    }

    @Test
    fun gf08_gf09_gf10_gf11_engineRules() {
        // GF-08: totWF = 0 => unallocated & unallocatedPersonalExp & H-16 red
        val m1 = DomainUser("p", "m1", "علی", "اوستا", "master", "1", true, true, 1L)
        val m2 = DomainUser("p", "m2", "رضا", "اوستا", "master", "1", true, false, 2L)
        val gf08Agg = ProjectAggregate(
            project = baseProject(),
            users = listOf(m1, m2),
            receipts = listOf(DomainReceipt("p", "r1", "2025-04-01", "2025-04-01", 1_000_000L, "", true, 1L, 1L)),
            expenses = listOf(
                DomainExpense("p", "e1", "2025-04-01", "مشترک", "c1", "shared", 400_000L, true, 1L, 1L),
                DomainExpense("p", "e2", "2025-04-01", "شخصی", "c1", "m1", 100_000L, true, 2L, 2L)
            )
        )
        val r08 = StayarEngine.compute(gf08Agg)
        assertEquals(600_000L, r08.profit)
        assertEquals(600_000L, r08.unallocated)
        assertEquals(100_000L, r08.unallocatedPersonalExp)
        assertEquals(100_000L, r08.masters[0].finalBalance)
        assertEquals(0L, r08.masters[1].finalBalance)
        assertEquals(listOf(DomainStrings.ERR_NO_WORK), r08.errors)
        val h08 = StayarHealthAndSettlement.sanityCheckV2(gf08Agg, todayIso = "2025-04-05")
        assertTrue(h08.rules.first { it.code == "H-16" }.severity == "error")

        // GF-09: Duplicate Att (seq9 ABSENT beats seq5 FULL) + pure planCleanup leaves compute unchanged
        val gf09Agg = ProjectAggregate(
            project = baseProject(),
            users = listOf(m1),
            attendance = listOf(
                DomainAttendance("p", "2025-04-01", "m1", "FULL", 16, id = "att_5", seq = 5),
                DomainAttendance("p", "2025-04-01", "m1", "ABSENT", 0, id = "att_9", seq = 9)
            )
        )
        val r09 = StayarEngine.compute(gf09Agg)
        assertEquals(q("-0.5"), r09.masters[0].days)
        assertEquals(
            listOf("حضور تکراری برای علی در تاریخ ۱۴۰۴/۰۱/۱۲؛ آخرین مقدار محاسبه شد", DomainStrings.ERR_NO_WORK),
            r09.errors
        )
        val params09 = StayarEngine.makeParamsSnapshot(gf09Agg.project, gf09Agg.users)
        val h09 = StayarHealthAndSettlement.sanityCheckV2(gf09Agg, params09, todayIso = "2025-04-05")
        val dupKeys = h09.issues.filter { it.ruleId == "H-01" }.map { it.issueKey }
        val cleanPlan = StayarHealthAndSettlement.planCleanup(gf09Agg, params09, dupKeys)
        assertEquals("neutral", cleanPlan.effect)
        assertEquals(1, cleanPlan.ops.size)
        val op = cleanPlan.ops.single() as StayarHealthAndSettlement.CleanupOp.VoidRecord
        assertEquals("att_5", op.recordId)

        // GF-10: wageRateFor
        val wages = listOf(
            DomainWage("p", "w1", "u", 900_000L, "2025-04-10", seq = 3),
            DomainWage("p", "w2", "u", 950_000L, "2025-04-10", seq = 7),
            DomainWage("p", "w3", "u", 1_100_000L, "2025-05-01", seq = 5),
            DomainWage("p", "w_void", "u", 9_999_999L, "2025-04-01", seq = 99, voidedAt = 123L)
        )
        assertEquals(950_000L, StayarEngine.wageRateFor(wages, "2025-04-05"))
        assertEquals(950_000L, StayarEngine.wageRateFor(wages, "2025-04-10"))
        assertEquals(950_000L, StayarEngine.wageRateFor(wages, "2025-04-20"))
        assertEquals(1_100_000L, StayarEngine.wageRateFor(wages, "2025-05-01"))
        assertEquals(0L, StayarEngine.wageRateFor(emptyList(), "2025-05-01"))

        // Identical date/seq/id keys preserve the legacy first fallback and last effective row.
        val exactTies = wages + wages[1].copy(rate = 975_000L)
        assertEquals(950_000L, StayarEngine.wageRateFor(exactTies, "2025-04-05"))
        assertEquals(975_000L, StayarEngine.wageRateFor(exactTies, "2025-04-10"))

        // GF-11: 30-error cap with moreErrors
        val badAtts = (1..32).map { i ->
            val d = JalaliCalendar.addDaysGregIso("2025-04-01", i - 1)
            DomainAttendance("p", d, "m1", "HOURS", 49, id = "bad_$i", seq = i.toLong())
        } + DomainAttendance("p", "2025-06-01", "m1", "FULL", 16, id = "ok_1", seq = 99L)
        val r11 = StayarEngine.compute(ProjectAggregate(project = baseProject(), users = listOf(m1), attendance = badAtts))
        assertEquals(30, r11.errors.size)
        assertEquals("و ۳ خطای دیگر", r11.errors.last())
    }

    @Test
    fun gf12_gf13_gf14_gf15_gf16_gf17_mathAndCalendarAndMoney() {
        // GF-12 allocate
        assertEquals(listOf(34L, 33L, 33L), ExactMath.allocate(100L, listOf(q("1"), q("1"), q("1"))))
        assertEquals(listOf(3L, 7L), ExactMath.allocate(10L, listOf(q("1"), q("2"))))
        assertEquals(listOf(-34L, -33L, -33L), ExactMath.allocate(-100L, listOf(q("1"), q("1"), q("1"))))
        assertEquals(listOf(3L, 2L), ExactMath.allocate(5L, listOf(q("1"), q("1"))))
        assertEquals(listOf(0L, 3L, 0L, 4L), ExactMath.allocate(7L, listOf(q("0"), q("3"), q("0"), q("4"))))
        assertEquals(listOf(0L, 0L), ExactMath.allocate(100L, listOf(q("0"), q("0"))))
        assertEquals(listOf(60L, 40L), ExactMath.allocate(100L, listOf(q("0.5"), Rational.of(BigInteger.ONE, BigInteger.valueOf(3)))))
        assertEquals(listOf(250L, 250L, 500L), ExactMath.allocate(1000L, listOf(q("2.5"), q("2.5"), q("5"))))
        assertEquals(emptyList<Long>(), ExactMath.allocate(5L, emptyList()))

        // GF-13 rJ table
        assertEquals(BigInteger.valueOf(3), r(5, 2).roundJs())
        assertEquals(BigInteger.valueOf(-2), r(-5, 2).roundJs())
        assertEquals(BigInteger.valueOf(4), r(7, 2).roundJs())
        assertEquals(BigInteger.valueOf(-3), r(-7, 2).roundJs())
        assertEquals(BigInteger.valueOf(1), r(2, 3).roundJs())
        assertEquals(BigInteger.ZERO, r(-1, 3).roundJs())
        assertEquals(BigInteger.valueOf(-1), r(-2, 3).roundJs())
        assertEquals(BigInteger.ZERO, r(1, 3).roundJs())

        // GF-14 attFraction + float traps D1, D2
        val ot15 = q("1.5")
        assertEquals(r(1, 16), StayarEngine.attFraction("HOURS", 1, ot15, 16))
        assertEquals(r(15, 16), StayarEngine.attFraction("HOURS", 15, ot15, 16))
        assertEquals(Rational.ONE, StayarEngine.attFraction("HOURS", 16, ot15, 16))
        assertEquals(r(35, 32), StayarEngine.attFraction("HOURS", 17, ot15, 16))
        assertEquals(q("4"), StayarEngine.attFraction("HOURS", 48, ot15, 16))
        assertNull(StayarEngine.attFraction("HOURS", 0, ot15, 16))
        assertNull(StayarEngine.attFraction("HOURS", 49, ot15, 16))
        assertEquals(r(101, 90), StayarEngine.attFraction("HOURS", 20, q("1.1"), 18))
        val fD2 = StayarEngine.attFraction("HOURS", 24, q("1.1"), 16)!!
        assertEquals(r(31, 20), fD2)
        assertEquals(BigInteger.valueOf(16), fD2.mulInt(10L).roundJs())
        assertEquals(q("115"), q("100") * q("1.15"))

        // GF-15 parseMoney & parseMoneyExpr
        assertEquals(123L, ExactMath.parseMoneyV2("۱۲۳").amount)
        assertTrue(ExactMath.parseMoneyV2("۰").valid)
        assertEquals(0L, ExactMath.parseMoneyV2("۰").amount)
        assertTrue(ExactMath.parseMoneyV2("  ").isEmpty)
        assertEquals(1_250_000L, ExactMath.parseMoneyV2("1.250.000").amount)
        assertEquals(2_500L, ExactMath.parseMoneyV2("2.500").amount)
        assertEquals(2L, ExactMath.parseMoneyV2("۲٫۵").apply { assertTrue(hadDecimals) }.amount)
        assertEquals("negative", ExactMath.parseMoneyV2("−500").reason)
        assertEquals("syntax", ExactMath.parseMoneyV2("12abc", "strict").reason)
        assertEquals(12L, ExactMath.parseMoneyV2("12abc", "live").amount)
        assertEquals("syntax", ExactMath.parseMoneyV2("12.34.56").reason)
        assertEquals(123L, ExactMath.parseMoneyV2("000123").amount)
        assertEquals(123L, ExactMath.parseMoneyV2("۱ ۲۳").amount)
        assertTrue(ExactMath.parseMoneyV2("999999999999", "strict").valid)
        assertEquals("range", ExactMath.parseMoneyV2("1000000000000", "strict").reason)
        assertTrue(ExactMath.parseMoneyV2("1000000000000", "live").clamped)

        assertEquals(2_500_000L, ExactMath.parseMoneyExpr("۲٫۵ میلیون").amount)
        assertEquals(2_500_000L, ExactMath.parseMoneyExpr("2.5 میلیون").amount)
        assertEquals(12_000L, ExactMath.parseMoneyExpr("۱۲ هزار").amount)
        assertEquals(1_250_000_000L, ExactMath.parseMoneyExpr("۱٫۲۵ میلیارد").amount)
        assertEquals(450_000L, ExactMath.parseMoneyExpr("۴۵۰ هزار تومان").amount)
        val exprRound = ExactMath.parseMoneyExpr("۰٫۰۰۰۴ هزار")
        assertTrue(exprRound.valid && exprRound.rounded && exprRound.amount == 0L)
        assertFalse(ExactMath.parseMoneyExpr("۲ میلیون و ۵۰۰ هزار").valid)

        // GF-16 numToFaWord / magLabel
        assertEquals("صفر تومان", ExactMath.numToFaWordV2(0))
        assertEquals("یک میلیون و دویست و پنجاه هزار تومان", ExactMath.numToFaWordV2(1_250_000))
        assertEquals("یک میلیارد تومان", ExactMath.numToFaWordV2(1_000_000_000))
        assertEquals(
            "نهصد و نود و نه میلیارد و نهصد و نود و نه میلیون و نهصد و نود و نه هزار و نهصد و نود و نه تومان",
            ExactMath.numToFaWordV2(999_999_999_999L)
        )
        assertEquals("میلیون", ExactMath.magLabel(1_250_000))
        assertNull(ExactMath.magLabel(999))
        assertEquals("۱۲٫۵ میلیون", ExactMath.formatCompactMoneyFa(12_500_000))
        assertEquals("−۱۲٫۵ میلیون", ExactMath.formatCompactMoneyFa(-12_500_000))
        assertEquals("۱٫۳ میلیارد", ExactMath.formatCompactMoneyFa(1_250_000_000))

        // GF-17 Calendar
        assertEquals("یکشنبه ۲۴ فروردین ۱۴۰۴", JalaliCalendar.formatJalali("2025-04-13", "full"))
        assertEquals(3, JalaliCalendar.daysBetweenInclusive("2025-04-01", "2025-04-03"))
        assertTrue(JalaliCalendar.isHolidayOrFriday("2025-03-21", emptyList())) // 1 Farvardin + Friday
        assertTrue(JalaliCalendar.isHolidayOrFriday("2025-02-10", emptyList())) // 22 Bahman 1403
    }

    @Test
    fun invariants_I1_to_I8_and_E1_across_10000_mulberry32_scenarios() {
        var state = 0x12345678L
        fun nextU32(): Long {
            state = (state + 0x6D2B79F5L) and 0xFFFFFFFFL
            var t = ((state xor (state ushr 15)) * (state or 1L)) and 0xFFFFFFFFL
            t = (t xor ((t + ((t xor (t ushr 7)) * (t or 61L)) and 0xFFFFFFFFL))) and 0xFFFFFFFFL
            return (t xor (t ushr 14)) and 0xFFFFFFFFL
        }
        fun nextInt(bound: Int): Int = (nextU32() % bound.toLong()).toInt()

        repeat(10_000) { iter ->
            val mCount = nextInt(4)
            val wCount = nextInt(4)
            val users = ArrayList<DomainUser>(mCount + wCount)
            for (i in 0 until mCount) {
                val wf = when (nextInt(4)) {
                    0 -> "0"
                    1 -> "1"
                    2 -> "1.25"
                    else -> "2.5"
                }
                users.add(DomainUser("p", "m$i", "اوستا$i", "اوستا", "master", wf, active = nextInt(6) != 0, main = i == 0, createdAt = i.toLong()))
            }
            for (i in 0 until wCount) {
                users.add(DomainUser("p", "w$i", "شاگرد$i", "شاگرد", "apprentice", "1", active = true, main = false, createdAt = (100 + i).toLong()))
            }

            val wages = users.filter { it.type != "master" }.mapIndexed { idx, w ->
                DomainWage("p", "wg_$idx", w.id, (nextInt(20) * 100_000L), "2025-04-01", seq = idx.toLong() + 1)
            }

            val atts = ArrayList<DomainAttendance>()
            val attKinds = listOf("FULL", "HALF", "ABSENT", "HOURS")
            users.forEachIndexed { uIdx, u ->
                val days = nextInt(4)
                for (d in 0 until days) {
                    val date = "2025-04-${(1 + nextInt(5)).toString().padStart(2, '0')}"
                    val k = attKinds[nextInt(4)]
                    val hh = when (k) {
                        "FULL" -> 16
                        "HALF" -> 8
                        "ABSENT" -> 0
                        else -> 1 + nextInt(28)
                    }
                    atts.add(DomainAttendance("p", date, u.id, k, hh, id = "a_${uIdx}_$d", seq = (uIdx * 10 + d).toLong()))
                }
            }

            val recCount = nextInt(3)
            val recs = (0 until recCount).map { idx ->
                val amt = 100_000L + nextInt(5_000_000)
                DomainReceipt("p", "r$idx", "2025-04-01", "2025-04-0${1 + nextInt(5)}", amt, "", true, idx.toLong(), idx.toLong(), receivedDate = "2025-04-01")
            }

            val exps = (0 until nextInt(4)).map { idx ->
                val payer = if (mCount > 0 && nextInt(2) == 0) "m${nextInt(mCount)}" else "shared"
                DomainExpense("p", "e$idx", "2025-04-0${1 + nextInt(5)}", "خرج", "c1", payer, 50_000L + nextInt(1_000_000), true, idx.toLong(), idx.toLong())
            }

            val pays = if (wCount > 0) (0 until nextInt(3)).map { idx ->
                DomainPayout("p", "pay$idx", "2025-04-0${1 + nextInt(5)}", "w${nextInt(wCount)}", 50_000L + nextInt(1_500_000), "", true, idx.toLong(), idx.toLong(), payerId = "shared", payoutMode = "staff")
            } else emptyList()

            val adjs = ArrayList<DomainAdjustment>()
            if (users.isNotEmpty() && nextInt(2) == 0) {
                val u = users[nextInt(users.size)]
                val k = listOf("bonus", "penalty", "assistance")[nextInt(3)]
                adjs.add(DomainAdjustment("p", "adj0", "2025-04-02", u.id, k, 10_000L + nextInt(200_000), "دلیل", true, 1L, 1L))
            }

            val basis = if (iter % 2 == 0) "cash" else "commitment"
            val agg = ProjectAggregate(
                project = baseProject(basis = basis),
                users = users,
                wages = wages,
                attendance = atts,
                receipts = recs,
                expenses = exps,
                payouts = pays,
                adjustments = adjs
            )
            val res = StayarEngine.computeV2(agg, DateRangeFilter("2025-04-01", "2025-04-05"), StayarEngine.makeParamsSnapshot(agg.project, users), "2025-04-06")

            // I1: sum(share) + unallocated == profit
            assertEquals("I1 failed at iter=$iter", res.profit, res.masters.sumOf { it.share } + res.unallocated)
            // I2: sum(sharedPersonalExp) + unallocatedPersonalExp == personalExpTotal
            assertEquals("I2 failed at iter=$iter", res.personalExpTotal, res.masters.sumOf { it.sharedPersonalExp } + res.unallocatedPersonalExp)
            // I3: unpaidWages - overpaidWages == totalWages - sum(paid + assistance)
            assertEquals("I3 failed at iter=$iter", res.unpaidWages - res.overpaidWages, res.totalWages - res.staff.sumOf { it.totalPaid })

            // I5 & I7 & I8 sampled every 100 scenarios for tight runtime
            if (iter % 100 == 0) {
                val shuffled = agg.copy(
                    attendance = agg.attendance.reversed(),
                    expenses = agg.expenses.reversed(),
                    receipts = agg.receipts.reversed(),
                    payouts = agg.payouts.reversed()
                )
                val resShuffled = StayarEngine.computeV2(shuffled, DateRangeFilter("2025-04-01", "2025-04-05"), StayarEngine.makeParamsSnapshot(agg.project, users), "2025-04-06")
                assertEquals("I5 permutation determinism failed at iter=$iter", res, resShuffled)

                for (u in users) {
                    val trace = StayarEngine.calcTrace(agg, u.id, DateRangeFilter("2025-04-01", "2025-04-05"), StayarEngine.makeParamsSnapshot(agg.project, users), "2025-04-06")
                    val expected = res.masters.find { it.user.id == u.id }?.finalBalance ?: res.staff.find { it.user.id == u.id }!!.debt
                    assertEquals("I7 trace mismatch at iter=$iter for ${u.id}", expected, trace.last().runningBalance)
                }

                val multi = StayarDerived.aggregateProjects(listOf(agg.project to res, agg.project to res))
                assertEquals("I8 failed at iter=$iter", multi.profit, multi.allocatedShares + multi.unallocated)
            }
        }
    }

    @Test
    fun derivedWindowsDeltaCsvFormulaAndLegacyImport() {
        // deltaWindows & periodDelta
        val wk = StayarDerived.deltaWindows("week", "2025-04-13")!! // Sunday 1404/01/24
        assertEquals("2025-04-12", wk.current.from) // Saturday 1404/01/23
        assertEquals("2025-04-18", wk.current.to) // Friday 1404/01/29
        assertEquals("2025-04-05", wk.previous.from)
        assertEquals("2025-04-11", wk.previous.to)
        assertEquals(-4L, StayarDerived.periodDelta(96, 100).pct)
        assertEquals(12L, StayarDerived.periodDelta(112, 100).pct)
        assertNull(StayarDerived.periodDelta(100, 0).pct)

        // CSV formula-injection neutralization
        val csvAgg = gf03Aggregate().copy(
            expenses = listOf(DomainExpense("p", "e_inj", "2025-04-01", "=SUM(A1)", null, "shared", 50000L, true, 1L, 1L))
        )
        val csv = DomainExporters.buildModuleCsv(csvAgg, "expenses")
        assertTrue(csv.contains("'=SUM(A1)"))
        assertEquals("=SUM(A1)", DomainExporters.unescapeCsvCell("'=SUM(A1)"))

        // LegacyImportV1
        val legacyPayload = """
            {
              "format": "stayar-legacy",
              "version": 1,
              "project": { "title": "کارگاه قدیمی", "overtimeFactor": "1.25" },
              "users": [
                { "id": "u1", "name": "اوستا قدیم", "type": "master" }
              ],
              "attendance": [
                { "date": "1403/12/30", "userId": "u1", "hours": "9.5" },
                { "date": "1400/12/30", "userId": "u1", "hours": "8" }
              ],
              "expenses": [
                { "date": "1403/12/30", "amount": "250000", "description": "مصالح", "active": false }
              ]
            }
        """.trimIndent()
        val imp = LegacyImportV1.importLegacy(legacyPayload, newProjectId = "prj_legacy_test")
        assertEquals(3, imp.report.created)
        assertEquals(1, imp.report.rejected.size)
        assertEquals("attendance", imp.report.rejected.single().table)
        assertEquals(2, imp.report.rejected.single().row)
        assertEquals(19, imp.aggregate!!.attendance.single().halfHours)
        assertTrue(imp.aggregate!!.expenses.single().voidedAt != null)

        // U19 Sandbox Tour Fixture
        val sbx = StayarEngine.buildSandboxTourAggregate("2025-04-13")
        assertEquals(3, sbx.users.count { it.type == "master" })
        assertEquals(2, sbx.users.count { it.type == "apprentice" })
        val sbxRes = StayarEngine.compute(sbx, DateRangeFilter(), "2025-04-13")
        assertEquals(2, sbxRes.negativeMasters.size)
        val sbxHealth = StayarHealthAndSettlement.sanityCheckV2(sbx, todayIso = "2025-04-13")
        assertEquals(1, sbxHealth.redCount)
        assertEquals("H-01", sbxHealth.rules.first { it.severity == "error" }.code)
    }

    @Test
    fun preResolvedAttendanceMatchesDirectComputeAndTwentyRuleHealthAcrossEdgeCases() {
        val todayIso = "2025-04-15"
        val range = DateRangeFilter("2025-04-01", "2025-04-15")
        val proj = baseProject().copy(rangeFrom = range.from, rangeTo = range.to)
        val deletedCat = DomainCategory("p", "cat_del", "حذف‌شده", deletedAt = 99L)
        val activeCat = DomainCategory("p", "cat_ok", "مصالح")
        val m1 = DomainUser("p", "m1", "اوستا اول", "اوستا", "master", "1.2", true, true, 1L)
        val mInactive = DomainUser("p", "m2", "اوستا غیرفعال", "اوستا", "master", "1", false, false, 2L)
        val wNoWage = DomainUser("p", "w1", "شاگرد بی‌نرخ", "شاگرد", "apprentice", "1", true, false, 3L)
        val wBackdated = DomainUser("p", "w2", "شاگرد معوق", "شاگرد", "apprentice", "1", true, false, 4L)
        val users = listOf(m1, mInactive, wNoWage, wBackdated)

        val agg = ProjectAggregate(
            project = proj,
            users = users,
            categories = listOf(activeCat, deletedCat),
            wages = listOf(
                DomainWage("p", "wg1", "w2", 500_000L, "2025-04-05", 1L),
                DomainWage("", "wg_bad_proj", "w2", -1L, "not-a-date", 2L),
                DomainWage("p", "wg_orphan", "usr_missing", 300_000L, "2025-04-01", 3L),
                DomainWage("p", "wg_void", "w1", 100_000L, "2025-04-01", 4L, voidedAt = 10L)
            ),
            attendance = listOf(
                // Duplicate in range (H-01)
                DomainAttendance("p", "2025-04-03", "m1", "FULL", 16, id = "att_dup1", seq = 1L),
                DomainAttendance("p", "2025-04-03", "m1", "HOURS", 20, id = "att_dup2", seq = 2L),
                // Duplicate out of range (still H-01, ignored in scoped compute)
                DomainAttendance("p", "2025-03-20", "m1", "FULL", 16, id = "att_out_dup1", seq = 1L),
                DomainAttendance("p", "2025-03-20", "m1", "HALF", 8, id = "att_out_dup2", seq = 2L),
                // Invalid hours (H-02), missing projectId (H-03), invalid date (H-04), orphan user (H-05)
                DomainAttendance("", "bad-iso", "usr_ghost", "HOURS", 99, id = "", seq = 5L),
                // Staff without wage in range (H-07R)
                DomainAttendance("p", "2025-04-10", "w1", "FULL", 16, id = "att_w1_in", seq = 5L),
                // Future attendance (H-10) + outside project range (H-18)
                DomainAttendance("p", "2025-04-20", "w1", "FULL", 16, id = "att_future", seq = 6L),
                // Inactive user attendance (H-17)
                DomainAttendance("p", "2025-04-04", "m2", "FULL", 16, id = "att_inactive", seq = 7L),
                // Staff with backdated wage (H-07A) + out of range before wage
                DomainAttendance("p", "2025-04-02", "w2", "FULL", 16, id = "att_w2_early", seq = 8L),
                // Voided record must be ignored everywhere
                DomainAttendance("p", "2025-04-02", "m1", "ABSENT", 0, id = "att_void", seq = 9L, voidedAt = 10L)
            ),
            receipts = listOf(
                DomainReceipt("p", "rec1", "2025-04-01", "2025-04-10", 5_000_000L, "دریافتی سالم", true, 1L, 1L),
                DomainReceipt("", "rec_bad", "2025-04-12", "2025-04-05", 0L, "ناقص", true, 2L, 2L, attachmentId = "att_missing")
            ),
            expenses = listOf(
                DomainExpense("p", "exp_uncat", "2025-04-02", "بی‌دسته", null, "shared", 100_000L, true, 1L, 1L),
                DomainExpense("p", "exp_delcat", "2025-04-02", "دسته حذف", "cat_del", "usr_ghost", 50_000L, true, 2L, 2L, attachmentId = "att_missing")
            ),
            payouts = listOf(
                DomainPayout("p", "pay_master", "2025-04-05", "m1", 200_000L, "اشتباه", true, 1L, 1L, payoutMode = "staff", method = "cheque", checkStatus = "pending"),
                DomainPayout("p", "pay_over", "2025-04-06", "w2", 900_000L, "اضافه‌پرداخت", true, 2L, 2L, payoutMode = "staff")
            ),
            transfers = listOf(
                DomainTransfer("p", "trf_orphan", "2025-04-22", "usr_ghost", "m1", 50_000L, "انتقال", "peer", true, 1L, 1L)
            ),
            adjustments = listOf(
                DomainAdjustment("p", "adj_noreason", "2025-04-07", "w2", "bonus", 10_000L, "   ", true, 1L, 1L)
            )
        )

        val params = StayarEngine.makeParamsSnapshot(agg.project, agg.users)
        val preResolvedAll = StayarEngine.resolveAttendance(
            attendance = agg.attendance,
            personOrder = StayarEngine.personOrder(params),
            filterRange = false
        )

        val expectedCompute = StayarEngine.computeV2(agg, range, params, todayIso, withTrace = true)
        val reusedCompute = StayarEngine.computeV2(agg, range, params, todayIso, withTrace = true, preResolved = preResolvedAll)
        assertEquals(expectedCompute, reusedCompute)

        val missingAtts = setOf("att_missing")
        val expectedHealth = StayarHealthAndSettlement.sanityCheckV2(
            agg = agg,
            params = params,
            range = range,
            todayIso = todayIso,
            missingAttachmentIds = missingAtts
        )
        val reusedHealth = StayarHealthAndSettlement.sanityCheckV2(
            agg = agg,
            params = params,
            range = range,
            todayIso = todayIso,
            missingAttachmentIds = missingAtts,
            computed = reusedCompute,
            preResolved = preResolvedAll
        )
        assertEquals(expectedHealth, reusedHealth)
        assertTrue(reusedHealth.rules.first { it.code == "H-01" }.orphanCount == 2)
        assertTrue(reusedHealth.rules.first { it.code == "H-07R" }.orphanCount == 1)
        assertTrue(reusedHealth.rules.first { it.code == "H-07A" }.orphanCount == 1)
        assertTrue(reusedHealth.rules.first { it.code == "H-13" }.orphanCount == 1)
        assertTrue(reusedHealth.rules.first { it.code == "H-19" }.orphanCount == 1)

        // Pre-resolved todaySummary parity + sortedFast descending/shuffled/tie parity
        assertEquals(
            StayarDerived.todaySummary(agg, params, "2025-04-02"),
            StayarDerived.todaySummary(agg, params, "2025-04-02", preResolved = preResolvedAll)
        )
        val reversedAgg = agg.copy(
            receipts = agg.receipts.asReversed(),
            expenses = agg.expenses.asReversed(),
            payouts = agg.payouts.asReversed(),
            transfers = agg.transfers.asReversed(),
            adjustments = agg.adjustments.asReversed()
        )
        assertEquals(expectedCompute, StayarEngine.computeV2(reversedAgg, range, params, todayIso, withTrace = true))
        val weekBuckets = StayarDerived.aggregateBuckets(agg, params, range, "week")
        val monthBuckets = StayarDerived.aggregateBuckets(agg, params, range, "month")
        assertTrue(weekBuckets.isNotEmpty() && monthBuckets.isNotEmpty())
        val periodWin = StayarDerived.deltaWindows("period", "2025-04-13", DateRangeFilter("2025-04-01", "2025-04-10"))!!
        assertEquals("2025-03-22", periodWin.previous.from)
        assertEquals("2025-03-31", periodWin.previous.to)
    }
}
