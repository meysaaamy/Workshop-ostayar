package com.workshop.ledger.domain

import java.math.BigInteger
import kotlin.math.abs

/**
 * Pure Derived Metrics, Cash Balance, Delta Windows, Flow Buckets, Person Totals,
 * and Multi-Project Aggregation for Stayar v2.
 * ZERO IEEE-754 floating-point types anywhere.
 */
object StayarDerived {

    data class CashBalanceResult(
        val balance: Long,
        val inflowReceipts: Long,
        val inflowMasterSettle: Long,
        val outflowSharedExp: Long,
        val outflowPay: Long,
        val outflowMasterShareShared: Long,
        val outflowMasterJobShared: Long,
        val outflowAdvance: Long,
        val outflowAssistance: Long
    )

    /**
     * Exact cash balance of the shared workshop fund from project start through asOfIso (inclusive).
     * Receipts use receivedDate (falling back to dateFrom); personal expenses paid by an existing Master
     * do not leave the workshop fund; peer transfers and bonus/penalty adjustments do not affect fund cash.
     */
    fun cashBalance(
        agg: ProjectAggregate,
        params: ParamsSnapshot = StayarEngine.makeParamsSnapshot(agg.project, agg.users),
        asOfIso: String = JalaliCalendar.todayGregIso()
    ): CashBalanceResult {
        var inflowReceipts = ExactMath.B0
        var inflowMasterSettle = ExactMath.B0
        var outflowSharedExp = ExactMath.B0
        var outflowPay = ExactMath.B0
        var outflowMasterShareShared = ExactMath.B0
        var outflowMasterJobShared = ExactMath.B0
        var outflowAdvance = ExactMath.B0
        var outflowAssistance = ExactMath.B0

        val users = params.users

        for (r in agg.receipts) {
            if (r.voidedAt != null || !r.active) continue
            if (r.amount !in 1L..ExactMath.MAX_MONEY) continue
            val recDate = r.receivedDate.ifBlank { r.dateFrom }
            if (!JalaliCalendar.isValidGregIso(recDate)) continue
            if (asOfIso.isNotBlank() && recDate > asOfIso) continue
            inflowReceipts = inflowReceipts.add(BigInteger.valueOf(r.amount))
        }

        for (e in agg.expenses) {
            if (e.voidedAt != null || !e.active) continue
            if (e.amount !in 1L..ExactMath.MAX_MONEY) continue
            if (!JalaliCalendar.isValidGregIso(e.date)) continue
            if (asOfIso.isNotBlank() && e.date > asOfIso) continue
            val payer = if (e.payerId != DomainConstants.SHARED) users[e.payerId] else null
            if (payer == null || payer.type != "master") {
                outflowSharedExp = outflowSharedExp.add(BigInteger.valueOf(e.amount))
            }
        }

        for (p in agg.payouts) {
            if (p.voidedAt != null || !p.active) continue
            if (p.amount !in 1L..ExactMath.MAX_MONEY) continue
            if (!JalaliCalendar.isValidGregIso(p.date)) continue
            if (asOfIso.isNotBlank() && p.date > asOfIso) continue
            val target = users[p.userId] ?: continue
            val payer = if (p.payerId != DomainConstants.SHARED && p.payerId != DomainConstants.FUND) users[p.payerId] else null
            val amt = BigInteger.valueOf(p.amount)
            if (target.type == "master") {
                when (p.payoutMode) {
                    "master_share" -> if (payer == null || payer.type != "master") {
                        outflowMasterShareShared = outflowMasterShareShared.add(amt)
                    }
                    "master_job" -> if (payer == null || payer.type != "master") {
                        outflowMasterJobShared = outflowMasterJobShared.add(amt)
                    }
                    // else legacy "staff" to master is ignored (Rule 8.6)
                }
            } else {
                if (payer == null || payer.type != "master") {
                    outflowPay = outflowPay.add(amt)
                }
            }
        }

        for (t in agg.transfers) {
            if (t.voidedAt != null || !t.active) continue
            if (t.amount !in 1L..ExactMath.MAX_MONEY) continue
            if (!JalaliCalendar.isValidGregIso(t.date)) continue
            if (asOfIso.isNotBlank() && t.date > asOfIso) continue
            if (t.kind == "advance") {
                val targetId = t.toId ?: t.fromId
                val target = targetId?.let { users[it] }
                if (target != null && target.type == "master") {
                    outflowAdvance = outflowAdvance.add(BigInteger.valueOf(t.amount))
                }
            }
        }

        for (adj in agg.adjustments) {
            if (adj.voidedAt != null || !adj.active) continue
            if (adj.amount !in 1L..ExactMath.MAX_MONEY) continue
            if (!JalaliCalendar.isValidGregIso(adj.date)) continue
            if (asOfIso.isNotBlank() && adj.date > asOfIso) continue
            val target = users[adj.userId] ?: continue
            val amt = BigInteger.valueOf(adj.amount)
            when (adj.kind) {
                "settle" -> if (target.type == "master") inflowMasterSettle = inflowMasterSettle.add(amt)
                "assistance" -> outflowAssistance = outflowAssistance.add(amt)
            }
        }

        val inflow = inflowReceipts.add(inflowMasterSettle)
        val outflow = outflowSharedExp
            .add(outflowPay)
            .add(outflowMasterShareShared)
            .add(outflowMasterJobShared)
            .add(outflowAdvance)
            .add(outflowAssistance)

        return CashBalanceResult(
            balance = inflow.subtract(outflow).toLong(),
            inflowReceipts = inflowReceipts.toLong(),
            inflowMasterSettle = inflowMasterSettle.toLong(),
            outflowSharedExp = outflowSharedExp.toLong(),
            outflowPay = outflowPay.toLong(),
            outflowMasterShareShared = outflowMasterShareShared.toLong(),
            outflowMasterJobShared = outflowMasterJobShared.toLong(),
            outflowAdvance = outflowAdvance.toLong(),
            outflowAssistance = outflowAssistance.toLong()
        )
    }

    /**
     * Authoritative balance sign convention for UI PersonChip & PersonDetailSheet:
     * Master -> finalBalance; Worker -> debt.
     */
    fun personBalanceStatus(balance: Long): String = when {
        balance > 0L -> "بستانکار"
        balance < 0L -> "بدهکار"
        else -> "تسویه"
    }

    data class DeltaWindows(
        val current: DateRangeFilter,
        val previous: DateRangeFilter
    )

    /**
     * Week = Jalali Sat..Fri containing asOfIso vs previous Sat..Fri.
     * Month = Jalali month containing asOfIso vs previous Jalali month.
     * Period = periodRange (both ends non-blank) vs equal-length range immediately before.
     * Returns null if open-ended or invalid dates.
     */
    fun deltaWindows(
        kind: String, // "week" | "month" | "period"
        asOfIso: String = JalaliCalendar.todayGregIso(),
        periodRange: DateRangeFilter = DateRangeFilter()
    ): DeltaWindows? {
        return when (kind) {
            "week" -> {
                val parsed = JalaliCalendar.parseGregIso(asOfIso) ?: return null
                val weekday = ((parsed.jdn % 7) + 7 + 2) % 7
                val curStartJdn = parsed.jdn - weekday
                DeltaWindows(
                    current = DateRangeFilter(
                        JalaliCalendar.jdnToGregIso(curStartJdn),
                        JalaliCalendar.jdnToGregIso(curStartJdn + 6)
                    ),
                    previous = DateRangeFilter(
                        JalaliCalendar.jdnToGregIso(curStartJdn - 7),
                        JalaliCalendar.jdnToGregIso(curStartJdn - 1)
                    )
                )
            }
            "month" -> {
                val parsed = JalaliCalendar.parseGregIso(asOfIso) ?: return null
                val j = JalaliCalendar.d2j(parsed.jdn)
                val curDays = JalaliCalendar.jalaliMonthLength(j.jy, j.jm)
                val curStart = JalaliCalendar.jdnToGregIso(JalaliCalendar.j2d(j.jy, j.jm, 1))
                val curEnd = JalaliCalendar.jdnToGregIso(JalaliCalendar.j2d(j.jy, j.jm, curDays))
                val prevJy = if (j.jm == 1) j.jy - 1 else j.jy
                val prevJm = if (j.jm == 1) 12 else j.jm - 1
                val prevDays = JalaliCalendar.jalaliMonthLength(prevJy, prevJm)
                val prevStart = JalaliCalendar.jdnToGregIso(JalaliCalendar.j2d(prevJy, prevJm, 1))
                val prevEnd = JalaliCalendar.jdnToGregIso(JalaliCalendar.j2d(prevJy, prevJm, prevDays))
                DeltaWindows(
                    current = DateRangeFilter(curStart, curEnd),
                    previous = DateRangeFilter(prevStart, prevEnd)
                )
            }
            "period" -> {
                if (periodRange.from.isBlank() || periodRange.to.isBlank()) return null
                val fromParsed = JalaliCalendar.parseGregIso(periodRange.from) ?: return null
                val toParsed = JalaliCalendar.parseGregIso(periodRange.to) ?: return null
                val len = toParsed.jdn - fromParsed.jdn + 1
                if (len <= 0) return null
                val prevEndJdn = fromParsed.jdn - 1
                val prevStartJdn = prevEndJdn - (len - 1)
                DeltaWindows(
                    current = periodRange,
                    previous = DateRangeFilter(
                        JalaliCalendar.jdnToGregIso(prevStartJdn),
                        JalaliCalendar.jdnToGregIso(prevEndJdn)
                    )
                )
            }
            else -> null
        }
    }

    data class PeriodDelta(
        val current: Long,
        val previous: Long,
        val pct: Long?
    )

    fun periodDelta(cur: Long, prev: Long): PeriodDelta {
        if (prev == 0L) return PeriodDelta(cur, prev, null)
        val num = BigInteger.valueOf(cur).subtract(BigInteger.valueOf(prev)).multiply(BigInteger.valueOf(100))
        val den = BigInteger.valueOf(abs(prev))
        val pct = ExactMath.roundJsDiv(num, den).toLong()
        return PeriodDelta(cur, prev, pct)
    }

    data class FlowBucket(
        val key: String,
        val label: String,
        val from: String,
        val to: String,
        val rec: Long,
        val exp: Long,
        val pay: Long,
        val personDays: Rational
    )

    /**
     * Groups active records in range into buckets by 'week' (Jalali Sat-Fri),
     * 'month' (Jalali YYYY/MM), or 'category'.
     * Receipts use receivedDate (matching cashflow chart semantics).
     */
    fun aggregateBuckets(
        agg: ProjectAggregate,
        params: ParamsSnapshot = StayarEngine.makeParamsSnapshot(agg.project, agg.users),
        range: DateRangeFilter = DateRangeFilter(agg.project.rangeFrom, agg.project.rangeTo),
        by: String = "week" // week | month | category
    ): List<FlowBucket> {
        val ot = Rational.fromDecimalStringStrict(params.overtimeFactor) ?: Rational.ONE
        val b = params.baseHalfHours.coerceIn(
            DomainConstants.ParamBounds.MIN_BASE_HALF_HOURS,
            DomainConstants.ParamBounds.MAX_BASE_HALF_HOURS
        )
        val resolvedAtt = StayarEngine.resolveAttendance(agg.attendance, range, filterRange = true)

        if (by == "category") {
            val catNames = agg.categories.associate { it.id to it.name }
            val totals = LinkedHashMap<String, BigInteger>()
            for (e in agg.expenses) {
                if (e.voidedAt != null || !e.active) continue
                if (e.amount !in 1L..ExactMath.MAX_MONEY) continue
                if (!JalaliCalendar.isValidGregIso(e.date)) continue
                if (!StayarEngine.isDateInRange(e.date, range)) continue
                val key = if (!e.categoryId.isNullOrBlank() && catNames.containsKey(e.categoryId)) e.categoryId else "__none__"
                totals[key] = (totals[key] ?: ExactMath.B0).add(BigInteger.valueOf(e.amount))
            }
            return totals.entries.map { (k, amt) ->
                FlowBucket(
                    key = k,
                    label = if (k == "__none__") "بدون دسته" else (catNames[k] ?: "بدون دسته"),
                    from = range.from,
                    to = range.to,
                    rec = 0L,
                    exp = amt.toLong(),
                    pay = 0L,
                    personDays = Rational.ZERO
                )
            }.sortedWith(compareByDescending<FlowBucket> { it.exp }.thenBy { it.label })
        }

        class MutableBucket(
            val key: String,
            val label: String,
            val from: String,
            val to: String,
            var rec: BigInteger = ExactMath.B0,
            var exp: BigInteger = ExactMath.B0,
            var pay: BigInteger = ExactMath.B0,
            var personDays: Rational = Rational.ZERO
        )

        val buckets = HashMap<Int, MutableBucket>()

        fun bucketForDate(dateIso: String): MutableBucket? {
            val parsed = JalaliCalendar.parseGregIso(dateIso) ?: return null
            if (by == "month") {
                val j = JalaliCalendar.d2j(parsed.jdn)
                val bucketId = j.jy * 16 + j.jm
                return buckets.getOrPut(bucketId) {
                    val key = "${j.jy}-${j.jm.toString().padStart(2, '0')}"
                    val mLen = JalaliCalendar.jalaliMonthLength(j.jy, j.jm)
                    val from = JalaliCalendar.jdnToGregIso(JalaliCalendar.j2d(j.jy, j.jm, 1))
                    val to = JalaliCalendar.jdnToGregIso(JalaliCalendar.j2d(j.jy, j.jm, mLen))
                    MutableBucket(key, "${JalaliCalendar.monthName(j.jm)} ${ExactMath.toFaDigits(j.jy)}", from, to)
                }
            } else {
                // Jalali week Sat..Fri
                val wd = ((parsed.jdn % 7) + 7 + 2) % 7
                val startJdn = parsed.jdn - wd
                return buckets.getOrPut(startJdn) {
                    val startIso = JalaliCalendar.jdnToGregIso(startJdn)
                    val endIso = JalaliCalendar.jdnToGregIso(startJdn + 6)
                    val sJal = JalaliCalendar.formatJalali(startIso, "short")
                    MutableBucket(startIso, "هفته $sJal", startIso, endIso)
                }
            }
        }

        for (r in agg.receipts) {
            if (r.voidedAt != null || !r.active) continue
            if (r.amount !in 1L..ExactMath.MAX_MONEY) continue
            val recDate = r.receivedDate.ifBlank { r.dateFrom }
            if (!StayarEngine.isDateInRange(recDate, range)) continue
            val bkt = bucketForDate(recDate) ?: continue
            bkt.rec = bkt.rec.add(BigInteger.valueOf(r.amount))
        }

        for (e in agg.expenses) {
            if (e.voidedAt != null || !e.active) continue
            if (e.amount !in 1L..ExactMath.MAX_MONEY) continue
            if (!StayarEngine.isDateInRange(e.date, range)) continue
            val bkt = bucketForDate(e.date) ?: continue
            bkt.exp = bkt.exp.add(BigInteger.valueOf(e.amount))
        }

        for (p in agg.payouts) {
            if (p.voidedAt != null || !p.active) continue
            if (p.amount !in 1L..ExactMath.MAX_MONEY) continue
            if (!StayarEngine.isDateInRange(p.date, range)) continue
            val target = params.users[p.userId] ?: continue
            if (target.type == "master" && p.payoutMode == "staff") continue
            val bkt = bucketForDate(p.date) ?: continue
            bkt.pay = bkt.pay.add(BigInteger.valueOf(p.amount))
        }

        for (adj in agg.adjustments) {
            if (adj.voidedAt != null || !adj.active) continue
            if (adj.amount !in 1L..ExactMath.MAX_MONEY) continue
            if (!StayarEngine.isDateInRange(adj.date, range)) continue
            if (adj.kind == "assistance") {
                val bkt = bucketForDate(adj.date) ?: continue
                bkt.pay = bkt.pay.add(BigInteger.valueOf(adj.amount))
            }
        }

        for (att in resolvedAtt.resolved) {
            if (!params.users.containsKey(att.userId)) continue
            val f = StayarEngine.attFraction(att.kind, att.halfHours, ot, b) ?: continue
            val bkt = bucketForDate(att.date) ?: continue
            bkt.personDays += f
        }

        return buckets.values
            .sortedBy { it.from }
            .map {
                FlowBucket(
                    key = it.key,
                    label = it.label,
                    from = it.from,
                    to = it.to,
                    rec = it.rec.toLong(),
                    exp = it.exp.toLong(),
                    pay = it.pay.toLong(),
                    personDays = it.personDays
                )
            }
    }

    data class PersonTotalRow(
        val userId: String,
        val hours: Rational,
        val personDays: Rational,
        val absentDays: Int,
        val overtimeHours: Rational
    )

    fun personTotals(
        agg: ProjectAggregate,
        params: ParamsSnapshot = StayarEngine.makeParamsSnapshot(agg.project, agg.users),
        range: DateRangeFilter = DateRangeFilter(agg.project.rangeFrom, agg.project.rangeTo)
    ): List<PersonTotalRow> {
        val ot = Rational.fromDecimalStringStrict(params.overtimeFactor) ?: Rational.ONE
        val b = params.baseHalfHours.coerceIn(
            DomainConstants.ParamBounds.MIN_BASE_HALF_HOURS,
            DomainConstants.ParamBounds.MAX_BASE_HALF_HOURS
        )
        val resolved = StayarEngine.resolveAttendance(agg.attendance, range, filterRange = true).resolved

        class Acc(
            var hours: Rational = Rational.ZERO,
            var personDays: Rational = Rational.ZERO,
            var absentDays: Int = 0,
            var overtimeHours: Rational = Rational.ZERO
        )

        val map = LinkedHashMap<String, Acc>()
        params.users.keys.forEach { uid -> map[uid] = Acc() }

        for (att in resolved) {
            val acc = map[att.userId] ?: continue
            val f = StayarEngine.attFraction(att.kind, att.halfHours, ot, b) ?: continue
            when (att.kind) {
                "FULL" -> acc.hours += Rational.of(BigInteger.valueOf(b.toLong()), ExactMath.B2)
                "HALF" -> acc.hours += Rational.of(BigInteger.valueOf(b.toLong()), BigInteger.valueOf(4))
                "ABSENT" -> acc.absentDays += 1
                "HOURS" -> {
                    acc.hours += Rational.of(BigInteger.valueOf(att.halfHours.toLong()), ExactMath.B2)
                    if (att.halfHours > b) {
                        acc.overtimeHours += Rational.of(BigInteger.valueOf((att.halfHours - b).toLong()), ExactMath.B2)
                    }
                }
            }
            acc.personDays += f
        }

        return map.entries.map { (uid, a) ->
            PersonTotalRow(
                userId = uid,
                hours = a.hours,
                personDays = a.personDays,
                absentDays = a.absentDays,
                overtimeHours = a.overtimeHours
            )
        }
    }

    fun countWorkedCalendarDays(
        agg: ProjectAggregate,
        range: DateRangeFilter = DateRangeFilter(agg.project.rangeFrom, agg.project.rangeTo)
    ): Int {
        val activeUserIds = agg.users.asSequence()
            .filter { it.deletedAt == null }
            .map { it.id }
            .toHashSet()
        val resolved = StayarEngine.resolveAttendance(agg.attendance, range, filterRange = true).resolved
        return resolved.asSequence()
            .filter { it.userId in activeUserIds }
            .filter { att ->
                when (att.kind) {
                    "FULL", "HALF" -> true
                    "HOURS" -> att.halfHours > 0
                    else -> false
                }
            }
            .map { it.date }
            .distinct()
            .count()
    }

    data class TodaySummary(
        val present: Int,
        val recorded: Int,
        val people: Int,
        val expToday: Long
    )

    fun todaySummary(
        agg: ProjectAggregate,
        params: ParamsSnapshot = StayarEngine.makeParamsSnapshot(agg.project, agg.users),
        todayIso: String = JalaliCalendar.todayGregIso(),
        preResolved: StayarEngine.ResolvedAttendance? = null
    ): TodaySummary {
        val activeUsers = params.users.filterValues { it.active }
        val resolvedSource = if (preResolved != null && !preResolved.isRangeFiltered) {
            preResolved.resolved
        } else {
            StayarEngine.resolveAttendance(
                agg.attendance,
                DateRangeFilter(todayIso, todayIso),
                filterRange = true
            ).resolved
        }
        var recorded = 0
        var present = 0
        for (att in resolvedSource) {
            if (att.date == todayIso && att.userId in activeUsers) {
                recorded++
                if (att.kind != "ABSENT") present++
            }
        }
        var expToday = ExactMath.B0
        for (e in agg.expenses) {
            if (e.voidedAt == null && e.active && e.date == todayIso && e.amount in 1L..ExactMath.MAX_MONEY) {
                expToday = expToday.add(BigInteger.valueOf(e.amount))
            }
        }
        return TodaySummary(
            present = present,
            recorded = recorded,
            people = activeUsers.size,
            expToday = expToday.toLong()
        )
    }

    data class MultiProjectSummary(
        val projectCount: Int,
        val mixedBasis: Boolean,
        val totalReceipts: Long,
        val sharedExpenses: Long,
        val personalExpTotal: Long,
        val totalWages: Long,
        val unpaidWages: Long,
        val overpaidWages: Long,
        val totalCashPayouts: Long,
        val staffAssistance: Long,
        val profit: Long,
        val allocatedShares: Long,
        val unallocated: Long,
        val unallocatedPersonalExp: Long,
        val manDaysTotal: Rational,
        val masterBalances: List<Pair<String, Long>>, // (projectName: userName, finalBalance)
        val workerDebts: List<Pair<String, Long>>, // (projectName: userName, debt)
        val errors: List<String>
    )

    /**
     * Pure sum across projects without cross-project netting or re-allocation (Invariant I8).
     */
    fun aggregateProjects(results: List<Pair<DomainProject, StayarEngine.ComputeResult>>): MultiProjectSummary {
        var totalReceipts = ExactMath.B0
        var sharedExpenses = ExactMath.B0
        var personalExpTotal = ExactMath.B0
        var totalWages = ExactMath.B0
        var unpaidWages = ExactMath.B0
        var overpaidWages = ExactMath.B0
        var totalCashPayouts = ExactMath.B0
        var staffAssistance = ExactMath.B0
        var profit = ExactMath.B0
        var allocatedShares = ExactMath.B0
        var unallocated = ExactMath.B0
        var unallocatedPersonalExp = ExactMath.B0
        var manDays = Rational.ZERO

        val bases = HashSet<String>()
        val masterBalances = ArrayList<Pair<String, Long>>()
        val workerDebts = ArrayList<Pair<String, Long>>()
        val rawErrors = ArrayList<String>()

        for ((proj, res) in results) {
            bases.add(res.profitBasis)
            totalReceipts = totalReceipts.add(BigInteger.valueOf(res.totalReceipts))
            sharedExpenses = sharedExpenses.add(BigInteger.valueOf(res.sharedExpenses))
            personalExpTotal = personalExpTotal.add(BigInteger.valueOf(res.personalExpTotal))
            totalWages = totalWages.add(BigInteger.valueOf(res.totalWages))
            unpaidWages = unpaidWages.add(BigInteger.valueOf(res.unpaidWages))
            overpaidWages = overpaidWages.add(BigInteger.valueOf(res.overpaidWages))
            totalCashPayouts = totalCashPayouts.add(BigInteger.valueOf(res.totalCashPayouts))
            staffAssistance = staffAssistance.add(BigInteger.valueOf(res.staffAssistance))
            profit = profit.add(BigInteger.valueOf(res.profit))
            unallocated = unallocated.add(BigInteger.valueOf(res.unallocated))
            unallocatedPersonalExp = unallocatedPersonalExp.add(BigInteger.valueOf(res.unallocatedPersonalExp))
            manDays += res.manDaysTotal

            for (m in res.masters) {
                allocatedShares = allocatedShares.add(BigInteger.valueOf(m.share))
                masterBalances.add("${proj.name} — ${m.user.name}" to m.finalBalance)
            }
            for (w in res.staff) {
                workerDebts.add("${proj.name} — ${w.user.name}" to w.debt)
            }
            for (err in res.errors) {
                rawErrors.add("${proj.name}: $err")
            }
        }

        val cappedErrors = if (rawErrors.size <= DomainConstants.MAX_ERRORS) {
            rawErrors
        } else {
            val extra = rawErrors.size - (DomainConstants.MAX_ERRORS - 1)
            rawErrors.take(DomainConstants.MAX_ERRORS - 1) + DomainStrings.moreErrors(extra)
        }

        return MultiProjectSummary(
            projectCount = results.size,
            mixedBasis = bases.size > 1,
            totalReceipts = totalReceipts.toLong(),
            sharedExpenses = sharedExpenses.toLong(),
            personalExpTotal = personalExpTotal.toLong(),
            totalWages = totalWages.toLong(),
            unpaidWages = unpaidWages.toLong(),
            overpaidWages = overpaidWages.toLong(),
            totalCashPayouts = totalCashPayouts.toLong(),
            staffAssistance = staffAssistance.toLong(),
            profit = profit.toLong(),
            allocatedShares = allocatedShares.toLong(),
            unallocated = unallocated.toLong(),
            unallocatedPersonalExp = unallocatedPersonalExp.toLong(),
            manDaysTotal = manDays,
            masterBalances = masterBalances,
            workerDebts = workerDebts,
            errors = cappedErrors
        )
    }
}
