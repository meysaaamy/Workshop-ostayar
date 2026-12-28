package com.workshop.ledger.domain

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Deterministic JVM performance harness for Stayar :domain hot paths.
 * Disabled by default; enabled only when env STAYAR_PERF=1.
 * Output: newline-delimited JSON at env STAYAR_PERF_OUT (optional, else stdout).
 */
class PerfBenchmarkTest {

    private fun enabled(): Boolean = System.getenv("STAYAR_PERF") == "1"

    private val anchor = "2026-12-23"

    private fun buildAggregate(total: Int): ProjectAggregate {
        val attCount = total * 50 / 100
        val expCount = total * 20 / 100
        val payoutCount = total * 15 / 100
        val receiptCount = total * 5 / 100
        val transferCount = total * 5 / 100
        val adjCount = total - attCount - expCount - payoutCount - receiptCount - transferCount
        val daysSpan = minOf(4200, maxOf(30, attCount / 4))
        val from = JalaliCalendar.addDaysGregIso(anchor, -(daysSpan + 2))
        val pid = "prj_bench_$total"

        val project = DomainProject(
            id = pid,
            name = "Perf Bench $total",
            createdAt = 1_700_000_000_000L,
            overtimeFactor = "1.25",
            absentPenalty = "0.5",
            profitBasis = "cash",
            baseHalfHours = 16,
            rangeFrom = from,
            rangeTo = anchor
        )
        val categories = DomainConstants.DEFAULT_CATEGORIES.mapIndexed { idx, cName ->
            DomainCategory(projectId = pid, id = "cat_${idx + 1}", name = cName, sortOrder = idx)
        }
        val users = listOf(
            DomainUser(pid, "usr_m1", "اوستا یک", "اوستا", "master", "1.2", true, true, 1000L),
            DomainUser(pid, "usr_m2", "اوستا دو", "اوستا", "master", "1", true, false, 2000L),
            DomainUser(pid, "usr_a1", "شاگرد یک", "شاگرد", "apprentice", "1", true, false, 3000L),
            DomainUser(pid, "usr_a2", "شاگرد دو", "کارگر", "apprentice", "1", true, false, 4000L)
        )
        val wages = buildList {
            for (k in 0 until 5) {
                add(DomainWage(pid, "wg_a1_$k", "usr_a1", 1_000_000L + k * 50_000L, JalaliCalendar.addDaysGregIso(from, k * (daysSpan / 5)), seq = k.toLong()))
                add(DomainWage(pid, "wg_a2_$k", "usr_a2", 900_000L + k * 40_000L, JalaliCalendar.addDaysGregIso(from, k * (daysSpan / 5)), seq = k.toLong()))
            }
        }
        val kinds = arrayOf("FULL", "HALF", "HOURS", "FULL", "ABSENT")
        val attendance = ArrayList<DomainAttendance>(attCount)
        for (i in 0 until attCount) {
            val dayOffset = (i / 4) % daysSpan
            val date = JalaliCalendar.addDaysGregIso(anchor, -dayOffset)
            val uid = if (i % 4 == 0) "usr_m1" else if (i % 4 == 1) "usr_m2" else if (i % 4 == 2) "usr_a1" else "usr_a2"
            val kind = kinds[(i / 4) % kinds.size]
            val hh = if (kind == "HOURS") 16 + (i % 4) * 2 else if (kind == "FULL") 16 else if (kind == "HALF") 8 else 0
            attendance.add(DomainAttendance(pid, date, uid, kind, hh, id = "att_$i", seq = i.toLong(), createdAt = i.toLong(), updatedAt = i.toLong()))
        }
        val expenses = ArrayList<DomainExpense>(expCount)
        val payers = arrayOf(DomainConstants.SHARED, "usr_m1", DomainConstants.SHARED, "usr_m2")
        for (i in 0 until expCount) {
            val date = JalaliCalendar.addDaysGregIso(anchor, -((i * 7) % daysSpan))
            expenses.add(
                DomainExpense(
                    projectId = pid, id = "exp_$i", date = date, description = "هزینه $i",
                    categoryId = "cat_${(i % 5) + 1}", payerId = payers[i % payers.size],
                    amount = 100_000L + (i % 40) * 37_500L, createdAt = i.toLong(), updatedAt = i.toLong(), seq = i.toLong()
                )
            )
        }
        val receipts = ArrayList<DomainReceipt>(receiptCount)
        for (i in 0 until receiptCount) {
            val dFrom = JalaliCalendar.addDaysGregIso(anchor, -((i * 11) % daysSpan))
            val dTo = JalaliCalendar.addDaysGregIso(dFrom, 3 + (i % 9))
            receipts.add(
                DomainReceipt(
                    projectId = pid, id = "rec_$i", dateFrom = dFrom, dateTo = dTo,
                    amount = 50_000_000L + (i % 100) * 1_250_000L, description = "دریافتی $i",
                    createdAt = i.toLong(), updatedAt = i.toLong(), seq = i.toLong()
                )
            )
        }
        val payouts = ArrayList<DomainPayout>(payoutCount)
        val userIds = arrayOf("usr_m1", "usr_m2", "usr_a1", "usr_a2")
        for (i in 0 until payoutCount) {
            val date = JalaliCalendar.addDaysGregIso(anchor, -((i * 5) % daysSpan))
            val uid = userIds[i % 3] // mostly staff, sometimes masters
            val isMaster = uid.startsWith("usr_m")
            val mode = if (!isMaster) "staff" else if (i % 2 == 0) "master_share" else "master_job"
            val payer = if (i % 3 == 0) "usr_m1" else if (i % 3 == 1) DomainConstants.SHARED else DomainConstants.FUND
            payouts.add(
                DomainPayout(
                    projectId = pid, id = "pay_$i", date = date, userId = uid,
                    amount = 1_000_000L + (i % 10) * 250_000L, description = "پرداخت $i",
                    createdAt = i.toLong(), updatedAt = i.toLong(), payerId = payer, payoutMode = mode, seq = i.toLong()
                )
            )
        }
        val transfers = ArrayList<DomainTransfer>(transferCount)
        for (i in 0 until transferCount) {
            val date = JalaliCalendar.addDaysGregIso(anchor, -((i * 13) % daysSpan))
            transfers.add(
                DomainTransfer(
                    projectId = pid, id = "tr_$i", date = date, fromId = "usr_m1", toId = "usr_m2",
                    amount = 500_000L + (i % 7) * 100_000L, kind = if (i % 3 == 0) "advance" else "peer",
                    createdAt = i.toLong(), updatedAt = i.toLong(), seq = i.toLong()
                )
            )
        }
        val adjustments = ArrayList<DomainAdjustment>(adjCount)
        val adjKinds = arrayOf("bonus", "penalty", "assistance", "settle")
        for (i in 0 until adjCount) {
            val date = JalaliCalendar.addDaysGregIso(anchor, -((i * 17) % daysSpan))
            adjustments.add(
                DomainAdjustment(
                    projectId = pid, id = "adj_$i", date = date, userId = userIds[i % 4],
                    kind = adjKinds[i % adjKinds.size], amount = 100_000L + (i % 9) * 50_000L,
                    description = "تعدیل $i", createdAt = i.toLong(), updatedAt = i.toLong(), seq = i.toLong()
                )
            )
        }
        val audit = (0 until 50).map { i ->
            DomainAuditEntry("aud_$i", pid, "expense", "exp_$i", "CREATE", at = 1_700_000_000_000L + i)
        }
        return ProjectAggregate(
            project = project, users = users, wages = wages, attendance = attendance, categories = categories,
            expenses = expenses, receipts = receipts, payouts = payouts, transfers = transfers, adjustments = adjustments,
            auditLog = audit
        )
    }

    private fun medianNs(warmup: Int, iters: Int, block: () -> Long): Pair<Double, Double> {
        var acc = 0L
        repeat(warmup) { acc += block() }
        val samples = LongArray(iters)
        for (i in 0 until iters) {
            val t0 = System.nanoTime()
            acc += block()
            samples[i] = System.nanoTime() - t0
        }
        samples.sort()
        sink += acc
        val median = samples[iters / 2].toDouble() / 1_000_000.0
        val min = samples[0].toDouble() / 1_000_000.0
        return median to min
    }

    private var sink: Long = 0L

    @Test
    fun runBenchmarks() {
        assumeTrue("STAYAR_PERF not set; skipping perf benchmark", enabled())
        val outPath = System.getenv("STAYAR_PERF_OUT") ?: ""
        val sb = StringBuilder()
        fun emit(name: String, size: Int, medianMs: Double, minMs: Double, iters: Int) {
            sb.append(
                String.format(
                    Locale.US,
                    "{\"case\":\"%s\",\"size\":%d,\"iters\":%d,\"medianMs\":%.4f,\"minMs\":%.4f}",
                    name, size, iters, medianMs, minMs
                )
            ).append('\n')
        }

        val sizes = intArrayOf(100, 1_000, 10_000, 50_000)
        for (n in sizes) {
            val agg = buildAggregate(n)
            val range = DateRangeFilter(agg.project.rangeFrom, agg.project.rangeTo)
            val params = StayarEngine.makeParamsSnapshot(agg.project, agg.users)
            val personOrder = StayarEngine.personOrder(params)
            val resolved = StayarEngine.resolveAttendance(
                attendance = agg.attendance,
                personOrder = personOrder,
                filterRange = false
            )
            val computed = StayarEngine.computeV2(agg = agg, paramsSnapshot = params, preResolved = resolved)

            var warm: Int
            var iters: Int
            when {
                n >= 50_000 -> { warm = 1; iters = 5 }
                n >= 10_000 -> { warm = 1; iters = 7 }
                n >= 1_000 -> { warm = 2; iters = 11 }
                else -> { warm = 3; iters = 21 }
            }
            if (n == 100) { warm = 5; iters = 51 }
            if (n == 1_000) { warm = 3; iters = 31 }

            fun case(name: String, block: () -> Long) {
                System.gc()
                val (med, min) = medianNs(warm, iters, block)
                emit(name, n, med, min, iters)
            }

            case("resolveAttendance") {
                StayarEngine.resolveAttendance(
                    attendance = agg.attendance,
                    personOrder = personOrder,
                    filterRange = false
                ).resolved.size.toLong()
            }
            case("computeV2_pipeline") {
                val p = StayarEngine.makeParamsSnapshot(agg.project, agg.users)
                val rAtt = StayarEngine.resolveAttendance(
                    attendance = agg.attendance,
                    personOrder = StayarEngine.personOrder(p),
                    filterRange = false
                )
                val c = StayarEngine.computeV2(agg = agg, paramsSnapshot = p, preResolved = rAtt)
                (c.profit xor c.totalReceipts xor c.totalWages)
            }
            case("computeV2_cachedInputs") {
                val c = StayarEngine.computeV2(agg = agg, paramsSnapshot = params, preResolved = resolved)
                (c.profit xor c.totalReceipts xor c.totalWages)
            }
            case("sanityCheckV2") {
                val h = StayarHealthAndSettlement.sanityCheckV2(
                    agg = agg, params = params, computed = computed, preResolved = resolved
                )
                (h.badgeCount.toLong() * 31 + h.issues.size)
            }
            case("cashBalance") {
                StayarDerived.cashBalance(agg, params, anchor).balance
            }
            case("aggregateBuckets_week") {
                StayarDerived.aggregateBuckets(agg, params, range, "week").size.toLong()
            }
            case("personTotals") {
                StayarDerived.personTotals(agg, params, range).size.toLong()
            }
            case("countWorkedCalendarDays") {
                StayarDerived.countWorkedCalendarDays(agg, range).toLong()
            }
            case("todaySummary") {
                StayarDerived.todaySummary(agg, params, anchor).recorded.toLong()
            }
            case("exportFinancialCsv") {
                DomainExporters.buildFinancialReportCsv(agg, computed, anchor).length.toLong()
            }
            case("exportDetailedAuditCsv") {
                DomainExporters.buildDetailedAuditCsv(agg).length.toLong()
            }
            case("exportModuleCsv_attendance") {
                DomainExporters.buildModuleCsv(agg, "attendance").length.toLong()
            }
            case("exportModuleCsv_expenses") {
                DomainExporters.buildModuleCsv(agg, "expenses").length.toLong()
            }
            case("exportModuleCsv_users") {
                DomainExporters.buildModuleCsv(agg, "users").length.toLong()
            }
        }

        // Micro benchmarks: fixed iteration counts.
        run {
            val mIters = 100_000
            val mWarm = 10_000
            val iso = "2026-12-23"
            val wages = listOf(
                DomainWage("p", "w1", "u", 1_000_000L, "2026-01-01", seq = 1),
                DomainWage("p", "w2", "u", 1_200_000L, "2026-06-01", seq = 2),
                DomainWage("p", "w3", "u", 1_350_000L, "2026-11-01", seq = 3)
            )
            var med: Double
            var mn: Double

            System.gc()
            val r1 = medianNs(mWarm, mIters) { if (JalaliCalendar.parseGregIso(iso) != null) 1L else 0L }; med = r1.first; mn = r1.second
            emit("micro_parseGregIso", mIters, med, mn, mIters)
            System.gc()
            val r2 = medianNs(mWarm, mIters) { if (JalaliCalendar.isValidGregIso(iso)) 1L else 0L }; med = r2.first; mn = r2.second
            emit("micro_isValidGregIso", mIters, med, mn, mIters)
            System.gc()
            val r3 = medianNs(mWarm, mIters) { JalaliCalendar.formatJalali(iso).length.toLong() }; med = r3.first; mn = r3.second
            emit("micro_formatJalali", mIters, med, mn, mIters)
            System.gc()
            val r4 = medianNs(mWarm, mIters) { ExactMath.formatMoneyFa(123_456_789L).length.toLong() }; med = r4.first; mn = r4.second
            emit("micro_formatMoneyFa", mIters, med, mn, mIters)
            System.gc()
            val r5 = medianNs(mWarm, mIters) { ExactMath.parseMoney("1,234,567").amount }; med = r5.first; mn = r5.second
            emit("micro_parseMoney", mIters, med, mn, mIters)
            System.gc()
            val r6 = medianNs(mWarm, mIters) { StayarEngine.wageRateFor(wages, "2026-12-20") }; med = r6.first; mn = r6.second
            emit("micro_wageRateFor", mIters, med, mn, mIters)
        }

        sb.append("{\"sink\":").append(sink).append("}\n")
        val text = sb.toString()
        if (outPath.isNotBlank()) {
            val f = File(outPath)
            f.parentFile?.mkdirs()
            f.appendText(text)
        }
        println(text)
        assertTrue(text.isNotEmpty())
    }
}
