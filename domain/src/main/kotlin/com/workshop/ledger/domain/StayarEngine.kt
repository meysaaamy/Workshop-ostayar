package com.workshop.ledger.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.math.BigInteger

/**
 * Pure Stayar v2 Calculation Engine & Legacy Backup Normalizer.
 * STRICT RULE: Zero IEEE-754 in any financial path (BigInteger & Rational only).
 * Preserves Stayar v2 §1–5 & Decision D01–D16 plus Master Payout modes (master_share / master_job).
 */
object StayarEngine {

    fun attFraction(
        kind: String,
        halfHours: Int,
        overtimeFactor: Rational,
        baseHalfHours: Int = DomainConstants.DEFAULT_BASE_HALF_HOURS
    ): Rational? {
        return when (kind) {
            "FULL" -> Rational.ONE
            "HALF" -> Rational.HALF // §3: independent of b
            "ABSENT" -> Rational.ZERO
            "HOURS" -> {
                if (halfHours !in 1..DomainConstants.MAX_HALF_HOURS) return null
                val bInt = baseHalfHours.coerceIn(
                    DomainConstants.ParamBounds.MIN_BASE_HALF_HOURS,
                    DomainConstants.ParamBounds.MAX_BASE_HALF_HOURS
                )
                val b = Rational.fromInt(bInt)
                val h = Rational.fromInt(halfHours)
                if (halfHours <= bInt) {
                    Rational.of(BigInteger.valueOf(halfHours.toLong()), BigInteger.valueOf(bInt.toLong()))
                } else {
                    val overtimePart = (h - b) * overtimeFactor
                    (b + overtimePart) / b
                }
            }
            else -> null
        }
    }

    fun dayFraction(
        kind: String,
        halfHours: Int,
        overtimeFactor: Rational,
        absentPenalty: Rational,
        baseHalfHours: Int = DomainConstants.DEFAULT_BASE_HALF_HOURS
    ): Rational? {
        if (kind == "ABSENT") {
            return -absentPenalty
        }
        return attFraction(kind, halfHours, overtimeFactor, baseHalfHours)
    }

    /**
     * §3 & GF-10 wageRateFor:
     * Ignores voided rows; among candidates effectiveDate <= dateIso picks latest effectiveDate
     * (tie: highest seq, then highest id); if none <= dateIso picks OLDEST effectiveDate
     * (tie: highest seq, then highest id) [rule 8.7].
     */
    private val WAGE_RATE_ORDER: Comparator<DomainWage> =
        compareBy<DomainWage> { it.effectiveDate }.thenBy { it.seq }.thenBy { it.id }

    private val RECEIPT_ORDER: Comparator<DomainReceipt> =
        compareBy<DomainReceipt> { it.createdAt }.thenBy { it.id }

    private val EXPENSE_ORDER: Comparator<DomainExpense> =
        compareBy<DomainExpense> { it.date }.thenBy { it.seq }.thenBy { it.id }

    private val PAYOUT_ORDER: Comparator<DomainPayout> =
        compareBy<DomainPayout> { it.date }.thenBy { it.seq }.thenBy { it.id }

    private val TRANSFER_ORDER: Comparator<DomainTransfer> =
        compareBy<DomainTransfer> { it.date }.thenBy { it.seq }.thenBy { it.id }

    private val ADJUSTMENT_ORDER: Comparator<DomainAdjustment> =
        compareBy<DomainAdjustment> { it.date }.thenBy { it.seq }.thenBy { it.id }

    // Preserves exact stable sortWith(cmp) order: returns `this` if already non-decreasing,
    // `asReversed()` only if strictly decreasing (no ties), else delegates to `sortedWith`.
    private fun <T> List<T>.sortedFast(cmp: Comparator<T>): List<T> {
        if (size <= 1) return this
        var asc = true
        var strictDesc = true
        for (i in 1 until size) {
            val c = cmp.compare(this[i - 1], this[i])
            if (c > 0) asc = false
            else strictDesc = false
            if (!asc && !strictDesc) return sortedWith(cmp)
        }
        return if (asc) this else asReversed()
    }

    fun wageRateFor(wages: List<DomainWage>, dateIso: String): Long {
        val active = ArrayList<DomainWage>(wages.size)
        for (w in wages) if (w.voidedAt == null) active.add(w)
        if (active.isEmpty()) return 0L
        active.sortWith(WAGE_RATE_ORDER)
        return wageRateForSorted(active, dateIso)
    }

    /**
     * Same contract as [wageRateFor] (§3 & GF-10, rule 8.7) over an already filtered and
     * [WAGE_RATE_ORDER]-sorted list. Binary search: the last entry with effectiveDate <= dateIso
     * (ties: highest seq, then highest id) is the winner; if none is effective yet, the oldest
     * effectiveDate wins with the same tie-break.
     */
    private fun wageRateForSorted(sortedActive: List<DomainWage>, dateIso: String): Long {
        val n = sortedActive.size
        if (n == 0) return 0L
        var lo = 0
        var hi = n
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (sortedActive[mid].effectiveDate <= dateIso) lo = mid + 1 else hi = mid
        }
        if (lo > 0) return sortedActive[lo - 1].rate
        val oldest = sortedActive[0].effectiveDate
        var lo2 = lo
        var hi2 = n
        while (lo2 < hi2) {
            val mid = (lo2 + hi2) ushr 1
            if (sortedActive[mid].effectiveDate <= oldest) lo2 = mid + 1 else hi2 = mid
        }
        val winner = sortedActive[lo2 - 1]
        var firstEqual = 0
        var end = lo2 - 1
        // The legacy fallback used maxWithOrNull, which selected the first exact tie.
        while (firstEqual < end) {
            val mid = (firstEqual + end) ushr 1
            if (WAGE_RATE_ORDER.compare(sortedActive[mid], winner) < 0) firstEqual = mid + 1 else end = mid
        }
        return sortedActive[firstEqual].rate
    }

    data class ReceiptShareResult(val share: Long, val badDates: Boolean)

    fun receiptShareWithStatus(
        dateFrom: String,
        dateTo: String,
        amount: Long,
        range: DateRangeFilter
    ): ReceiptShareResult {
        if (amount <= 0L) return ReceiptShareResult(0L, badDates = false)
        val amtBi = BigInteger.valueOf(amount)

        val dFrom = JalaliCalendar.parseGregIso(dateFrom)
        val dTo = JalaliCalendar.parseGregIso(dateTo)
        // CH17: check date validity BEFORE overlap
        if (dFrom == null || dTo == null || dTo.jdn < dFrom.jdn) {
            return ReceiptShareResult(amount, badDates = true)
        }

        val rFrom = if (range.from.isNotBlank()) JalaliCalendar.parseGregIso(range.from) else null
        val rTo = if (range.to.isNotBlank()) JalaliCalendar.parseGregIso(range.to) else null

        if ((rFrom != null && dTo.jdn < rFrom.jdn) || (rTo != null && dFrom.jdn > rTo.jdn)) {
            return ReceiptShareResult(0L, badDates = false)
        }

        val n = BigInteger.valueOf((dTo.jdn - dFrom.jdn + 1).toLong())
        if (n <= ExactMath.B1) {
            return ReceiptShareResult(amount, badDates = false)
        }
        val aJdn = if (rFrom != null && rFrom.jdn > dFrom.jdn) rFrom.jdn else dFrom.jdn
        val bJdn = if (rTo != null && rTo.jdn < dTo.jdn) rTo.jdn else dTo.jdn
        if (bJdn < aJdn) return ReceiptShareResult(0L, badDates = false)

        val k0 = BigInteger.valueOf((aJdn - dFrom.jdn).toLong())
        val k1 = BigInteger.valueOf((bJdn - dFrom.jdn + 1).toLong())

        if (k0 == ExactMath.B0 && k1 == n) {
            return ReceiptShareResult(amount, badDates = false)
        }

        val s1 = Rational.of(amtBi.multiply(k1), n).roundJs()
        val s0 = Rational.of(amtBi.multiply(k0), n).roundJs()
        return ReceiptShareResult(s1.subtract(s0).toLong(), badDates = false)
    }

    fun receiptShare(r: DomainReceipt, range: DateRangeFilter): Long =
        receiptShareWithStatus(r.dateFrom, r.dateTo, r.amount, range).share

    fun receiptShare(
        dateFrom: String,
        dateTo: String,
        amount: Long,
        range: DateRangeFilter
    ): Long = receiptShareWithStatus(dateFrom, dateTo, amount, range).share

    fun isDateInRange(dateIso: String, range: DateRangeFilter): Boolean {
        if (dateIso.isBlank()) return false
        if (range.from.isNotBlank() && dateIso < range.from) return false
        if (range.to.isNotBlank() && dateIso > range.to) return false
        return true
    }

    data class ResolvedAttendance(
        val resolved: List<DomainAttendance>,
        val duplicateGroups: List<List<DomainAttendance>>,
        val invalidDatesCount: Int,
        val isRangeFiltered: Boolean = false
    )

    fun personOrder(params: ParamsSnapshot): Map<String, Int> {
        val sortedIds = params.users.entries
            .sortedWith(
                compareBy<Map.Entry<String, FrozenUser>> { DomainConstants.TYPE_ORDER[it.value.type] ?: 9 }
                    .thenBy { it.value.createdAt }
                    .thenBy { it.key }
            )
            .map { it.key }
        val order = HashMap<String, Int>(sortedIds.size)
        sortedIds.forEachIndexed { idx, id -> order[id] = idx }
        return order
    }

    /**
     * §2 Rule 8.2: Deterministic duplicate resolution for active attendance records.
     * Highest seq (tie-breaker: id/kind/halfHours/index) wins for each (userId, date).
     */
    fun resolveAttendance(
        attendance: List<DomainAttendance>,
        range: DateRangeFilter = DateRangeFilter(),
        personOrder: Map<String, Int> = emptyMap(),
        filterRange: Boolean = false
    ): ResolvedAttendance {
        val active = attendance.mapIndexedNotNull { idx, att ->
            if (att.voidedAt != null) null else idx to att
        }

        var badDateCount = 0
        val validDated = ArrayList<Pair<Int, DomainAttendance>>(active.size)
        for (pair in active) {
            val att = pair.second
            if (!JalaliCalendar.isValidGregIso(att.date)) {
                badDateCount++
                continue
            }
            if (filterRange && !isDateInRange(att.date, range)) continue
            validDated.add(pair)
        }

        val sorted = validDated.sortedWith(
            compareBy<Pair<Int, DomainAttendance>> { it.second.date }
                .thenBy { personOrder[it.second.userId] ?: Int.MAX_VALUE }
                .thenBy { it.second.userId }
                .thenBy { it.second.seq }
                .thenBy { it.second.id }
                .thenBy { it.second.kind }
                .thenBy { it.second.halfHours }
                .thenBy { it.first }
        )

        val groups = LinkedHashMap<Pair<String, String>, MutableList<DomainAttendance>>()
        for ((_, att) in sorted) {
            groups.getOrPut(att.userId to att.date) { ArrayList(2) }.add(att)
        }

        val winners = ArrayList<DomainAttendance>(groups.size)
        val dupGroups = ArrayList<List<DomainAttendance>>()
        for (group in groups.values) {
            winners.add(group.last())
            if (group.size > 1) {
                dupGroups.add(group)
            }
        }
        return ResolvedAttendance(winners, dupGroups, badDateCount, isRangeFiltered = filterRange)
    }

    fun makeParamsSnapshot(
        project: DomainProject,
        users: List<DomainUser>,
        profitBasisOverride: String? = null
    ): ParamsSnapshot {
        val frozen = LinkedHashMap<String, FrozenUser>()
        users.filter { it.deletedAt == null }
            .sortedWith(
                compareBy<DomainUser> { DomainConstants.TYPE_ORDER[it.type] ?: 9 }
                    .thenBy { it.createdAt }
                    .thenBy { it.id }
            )
            .forEach { u ->
                frozen[u.id] = FrozenUser(
                    type = u.type,
                    workFactor = u.workFactor.ifBlank { "1" },
                    active = u.active,
                    name = u.name,
                    createdAt = u.createdAt
                )
            }
        val b = project.baseHalfHours.coerceIn(
            DomainConstants.ParamBounds.MIN_BASE_HALF_HOURS,
            DomainConstants.ParamBounds.MAX_BASE_HALF_HOURS
        )
        return ParamsSnapshot(
            formulaVersion = DomainConstants.FORMULA_VERSION,
            baseHalfHours = b,
            overtimeFactor = project.overtimeFactor.ifBlank { "1" },
            absentPenalty = project.absentPenalty.ifBlank { "0.5" },
            profitBasis = if ((profitBasisOverride ?: project.profitBasis) == "commitment") "commitment" else "cash",
            users = frozen
        )
    }

    data class MasterAccountResult(
        val user: DomainUser,
        val fullDays: Int,
        val halfDays: Int,
        val absentDays: Int,
        val hourlyCount: Int,
        val overtimeHours: Rational,
        val days: Rational,
        val workFactor: Rational,
        val workFinal: Rational,
        val percent: Rational,
        val share: Long,
        val reimburse: Long,
        val sharedPersonalExp: Long,
        val given: Long,
        val taken: Long,
        val advance: Long,
        val assistance: Long,
        val bonus: Long,
        val penalty: Long,
        val settle: Long,
        val finalBalance: Long,
        val overtimeHalfHours: Int = 0
    )

    data class StaffAccountResult(
        val user: DomainUser,
        val fullDays: Int,
        val halfDays: Int,
        val absentDays: Int,
        val hourlyCount: Int,
        val overtimeHours: Rational,
        val days: Rational,
        val baseWage: Long,
        val bonus: Long,
        val penalty: Long,
        val entitled: Long,
        val paid: Long,
        val assistance: Long,
        val totalPaid: Long,
        val debt: Long,
        val overpaid: Long = if (debt < 0L) -debt else 0L,
        val overtimeHalfHours: Int = 0
    )

    data class CategoryTotal(
        val categoryId: String?,
        val name: String,
        val amount: Long
    )

    data class LiquidityPoint(
        val date: String,
        val inflow: Long,
        val outflow: Long,
        val net: Long
    )

    data class TraceStep(
        val code: String,
        val label: String,
        val delta: Long,
        val runningBalance: Long,
        val detail: String = ""
    )

    data class TraceLine(
        val personId: String,
        val step: String,
        val label: String,
        val amount: Long,
        val sourceId: String? = null
    )

    data class ComputeResult(
        val range: DateRangeFilter,
        val profitBasis: String, // cash | commitment
        val totalReceipts: Long,
        val sharedExpenses: Long,
        val personalExpTotal: Long,
        val totalExpensesAll: Long,
        val totalWages: Long,
        val unpaidWages: Long,
        val totalCashPayouts: Long,
        val staffAssistance: Long,
        val masterBonus: Long,
        val masterPenalty: Long,
        val profit: Long,
        val unallocated: Long,
        val totalWorkFinal: Rational,
        val masters: List<MasterAccountResult>,
        val staff: List<StaffAccountResult>,
        val negativeMasters: List<MasterAccountResult>,
        val errors: List<String>,
        val categoryTotals: List<CategoryTotal>,
        val liquiditySeries: List<LiquidityPoint>,
        val todayExpenses: Long,
        val masterJobPayouts: Long = 0L,
        val masterSharePayouts: Long = 0L,
        val masterJobSharedPayouts: Long = 0L,
        val masterShareSharedPayouts: Long = 0L,
        // Stayar v2 appended fields
        val overpaidWages: Long = 0L,
        val unallocatedPersonalExp: Long = 0L,
        val manDaysTotal: Rational = Rational.ZERO,
        val formulaVersion: Int = DomainConstants.FORMULA_VERSION,
        val trace: List<TraceLine>? = null,
        val totalRawErrors: Int = errors.size
    )

    private class InternalUserAcc(val user: DomainUser) {
        var fullDays: Int = 0
        var halfDays: Int = 0
        var absentDays: Int = 0
        var hourlyCount: Int = 0
        var overtimeHalfHours: Int = 0
        var overtimeHours: Rational = Rational.ZERO
        var personDays: Rational = Rational.ZERO
        var days: Rational = Rational.ZERO
        var baseWage: BigInteger = ExactMath.B0
        var reimburse: BigInteger = ExactMath.B0
        var paid: BigInteger = ExactMath.B0
        var given: BigInteger = ExactMath.B0
        var taken: BigInteger = ExactMath.B0
        var advance: BigInteger = ExactMath.B0
        var bonus: BigInteger = ExactMath.B0
        var penalty: BigInteger = ExactMath.B0
        var assistance: BigInteger = ExactMath.B0
        var settle: BigInteger = ExactMath.B0
    }

    private fun finalizeErrors(rawErrors: List<String>): List<String> {
        if (rawErrors.size <= DomainConstants.MAX_ERRORS) return rawErrors
        val extra = rawErrors.size - (DomainConstants.MAX_ERRORS - 1)
        return rawErrors.take(DomainConstants.MAX_ERRORS - 1) + DomainStrings.moreErrors(extra)
    }

    private fun isSafeAmount(amount: Long): Boolean =
        amount in 1L..ExactMath.MAX_MONEY

    fun compute(
        agg: ProjectAggregate,
        overrideRange: DateRangeFilter? = null,
        todayIsoOverride: String? = null,
        preResolved: ResolvedAttendance? = null
    ): ComputeResult {
        val params = makeParamsSnapshot(agg.project, agg.users)
        return computeV2(
            agg = agg,
            overrideRange = overrideRange,
            paramsSnapshot = params,
            todayIsoOverride = todayIsoOverride,
            withTrace = false,
            preResolved = preResolved
        )
    }

    fun computeV2(
        agg: ProjectAggregate,
        overrideRange: DateRangeFilter? = null,
        paramsSnapshot: ParamsSnapshot = makeParamsSnapshot(agg.project, agg.users),
        todayIsoOverride: String? = null,
        withTrace: Boolean = false,
        preResolved: ResolvedAttendance? = null
    ): ComputeResult {
        val range = overrideRange ?: DateRangeFilter(
            from = agg.project.rangeFrom,
            to = agg.project.rangeTo
        )
        val todayIso = todayIsoOverride ?: JalaliCalendar.todayGregIso()
        val rawErrors = ArrayList<String>()
        val traceLines = if (withTrace) ArrayList<TraceLine>() else null
        val traceOn = traceLines != null

        fun addTrace(personId: String, step: String, label: String, amount: Long, sourceId: String? = null) {
            traceLines?.add(TraceLine(personId, step, label, amount, sourceId))
        }

        // Step 0: Validate range order
        if (range.from.isNotBlank() && range.to.isNotBlank() && range.from > range.to) {
            rawErrors.add(DomainStrings.V_DATE_ORDER)
            return ComputeResult(
                range = range,
                profitBasis = paramsSnapshot.profitBasis,
                totalReceipts = 0L,
                sharedExpenses = 0L,
                personalExpTotal = 0L,
                totalExpensesAll = 0L,
                totalWages = 0L,
                unpaidWages = 0L,
                totalCashPayouts = 0L,
                staffAssistance = 0L,
                masterBonus = 0L,
                masterPenalty = 0L,
                profit = 0L,
                unallocated = 0L,
                totalWorkFinal = Rational.ZERO,
                masters = emptyList(),
                staff = emptyList(),
                negativeMasters = emptyList(),
                errors = finalizeErrors(rawErrors),
                categoryTotals = emptyList(),
                liquiditySeries = emptyList(),
                todayExpenses = 0L,
                trace = traceLines,
                totalRawErrors = rawErrors.size
            )
        }

        // Validate calc params within bounds
        val b = if (paramsSnapshot.baseHalfHours in DomainConstants.ParamBounds.MIN_BASE_HALF_HOURS..DomainConstants.ParamBounds.MAX_BASE_HALF_HOURS) {
            paramsSnapshot.baseHalfHours
        } else {
            rawErrors.add(DomainStrings.errParam("ساعت پایه"))
            DomainConstants.DEFAULT_BASE_HALF_HOURS
        }

        val otParsed = Rational.fromDecimalStringStrict(paramsSnapshot.overtimeFactor)
        val ot = if (otParsed != null &&
            otParsed >= Rational.fromDecimalString(DomainConstants.ParamBounds.MIN_OVERTIME_FACTOR) &&
            otParsed <= Rational.fromDecimalString(DomainConstants.ParamBounds.MAX_OVERTIME_FACTOR)
        ) {
            otParsed
        } else {
            rawErrors.add(DomainStrings.errParam("ضریب اضافه‌کار"))
            Rational.ONE
        }

        val apParsed = Rational.fromDecimalStringStrict(paramsSnapshot.absentPenalty)
        val absPen = if (apParsed != null &&
            apParsed >= Rational.fromDecimalString(DomainConstants.ParamBounds.MIN_ABSENT_PENALTY) &&
            apParsed <= Rational.fromDecimalString(DomainConstants.ParamBounds.MAX_ABSENT_PENALTY)
        ) {
            apParsed
        } else {
            rawErrors.add(DomainStrings.errParam("ضریب جریمه غیبت"))
            Rational.HALF
        }

        val basis = if (paramsSnapshot.profitBasis == "commitment") "commitment" else "cash"

        // Step 1: Membership, type, workFactor, active come ONLY from paramsSnapshot.users
        val liveUsersById = agg.users.associateBy { it.id }
        val resolvedUsers = paramsSnapshot.users.entries.map { (id, frozen) ->
            val live = liveUsersById[id]
            if (live != null) {
                live.copy(
                    type = frozen.type,
                    workFactor = frozen.workFactor,
                    active = frozen.active
                )
            } else {
                DomainUser(
                    projectId = agg.project.id,
                    id = id,
                    name = frozen.name.ifBlank { id },
                    type = frozen.type,
                    workFactor = frozen.workFactor,
                    active = frozen.active,
                    createdAt = frozen.createdAt
                )
            }
        }.sortedWith(
            compareBy<DomainUser> { DomainConstants.TYPE_ORDER[it.type] ?: 9 }
                .thenBy { it.createdAt }
                .thenBy { it.id }
        )

        val personOrder = HashMap<String, Int>(resolvedUsers.size)
        val accMap = LinkedHashMap<String, InternalUserAcc>(resolvedUsers.size)
        resolvedUsers.forEachIndexed { idx, u ->
            personOrder[u.id] = idx
            accMap[u.id] = InternalUserAcc(u)
        }

        val wagesByUser = HashMap<String, MutableList<DomainWage>>()
        for (w in agg.wages) {
            if (w.voidedAt == null) wagesByUser.getOrPut(w.userId) { ArrayList() }.add(w)
        }
        for (list in wagesByUser.values) list.sortWith(WAGE_RATE_ORDER)

        // Step 3 (A): Attendance with Rule 8.2 duplicate resolution
        val resolvedAtt = preResolved ?: resolveAttendance(
            attendance = agg.attendance,
            range = range,
            personOrder = personOrder,
            filterRange = true
        )
        val needsRangeFilter = !resolvedAtt.isRangeFiltered && (range.from.isNotBlank() || range.to.isNotBlank())
        repeat(resolvedAtt.invalidDatesCount) {
            rawErrors.add(DomainStrings.errBadDate("حضور"))
        }
        for (dupGroup in resolvedAtt.duplicateGroups) {
            val sample = dupGroup.last()
            if (needsRangeFilter && !isDateInRange(sample.date, range)) continue
            val acc = accMap[sample.userId] ?: continue
            rawErrors.add(DomainStrings.errDupAtt(acc.user.name, sample.date))
        }

        var manDaysTotal = Rational.ZERO
        for (att in resolvedAtt.resolved) {
            if (needsRangeFilter && !isDateInRange(att.date, range)) continue
            val acc = accMap[att.userId] ?: continue
            val attFrac = attFraction(att.kind, att.halfHours, ot, b)
            val f = if (att.kind == "ABSENT") -absPen else attFrac
            if (f == null || attFrac == null) {
                rawErrors.add(DomainStrings.errAttHours(acc.user.name, att.date))
                continue
            }

            when (att.kind) {
                "FULL" -> acc.fullDays += 1
                "HALF" -> acc.halfDays += 1
                "ABSENT" -> acc.absentDays += 1
                "HOURS" -> {
                    acc.hourlyCount += 1
                    if (att.halfHours > b) {
                        val otHh = att.halfHours - b
                        acc.overtimeHalfHours += otHh
                        acc.overtimeHours += Rational.of(BigInteger.valueOf(otHh.toLong()), ExactMath.B2)
                    }
                }
            }

            acc.personDays += attFrac
            manDaysTotal += attFrac
            acc.days += f

            if (acc.user.type != "master") {
                val rate = wageRateForSorted(wagesByUser[acc.user.id].orEmpty(), att.date)
                val dailyWage = f.mulInt(rate).roundJs()
                acc.baseWage = acc.baseWage.add(dailyWage)
                if (traceOn) addTrace(acc.user.id, "baseWage", "کارکرد روز ${JalaliCalendar.formatJalali(att.date)}", dailyWage.toLong(), att.id.ifBlank { att.date })
            }
        }

        // Step 4 (B): Receipts, Expenses, Payouts (sorted deterministically for I5)
        var totalReceipts = ExactMath.B0
        var sharedExpenses = ExactMath.B0
        var personalExpTotal = ExactMath.B0
        var totalCashPayouts = ExactMath.B0
        var masterJobPayouts = ExactMath.B0
        var masterSharePayouts = ExactMath.B0
        var masterJobSharedPayouts = ExactMath.B0
        var masterShareSharedPayouts = ExactMath.B0
        var todayExpenses = ExactMath.B0

        class DailyFlow(var inflow: BigInteger = ExactMath.B0, var outflow: BigInteger = ExactMath.B0)
        val dailyFlow = HashMap<String, DailyFlow>()
        fun addFlow(date: String, inflow: BigInteger, outflow: BigInteger) {
            if (date.isBlank()) return
            val cur = dailyFlow.getOrPut(date) { DailyFlow() }
            cur.inflow = cur.inflow.add(inflow)
            cur.outflow = cur.outflow.add(outflow)
        }

        for (r in agg.receipts.sortedFast(RECEIPT_ORDER)) {
            if (r.voidedAt != null || !r.active) continue
            if (!isSafeAmount(r.amount)) {
                rawErrors.add(DomainStrings.errMoneyInvalid("دریافتی"))
                continue
            }
            val sr = receiptShareWithStatus(r.dateFrom, r.dateTo, r.amount, range)
            if (sr.badDates) {
                rawErrors.add(DomainStrings.ERR_REC_DATES)
            }
            if (sr.share > 0L) {
                val shareBi = BigInteger.valueOf(sr.share)
                totalReceipts = totalReceipts.add(shareBi)
                val flowDate = if (range.from.isNotBlank() && r.dateFrom < range.from) range.from else r.dateFrom
                addFlow(flowDate, shareBi, ExactMath.B0)
            }
        }

        val catNameById = agg.categories.sortedBy { it.sortOrder }.associate { it.id to it.name }
        val catTotalsMap = HashMap<String, BigInteger>()

        for (e in agg.expenses.sortedFast(EXPENSE_ORDER)) {
            if (e.voidedAt != null || !e.active) continue
            if (!JalaliCalendar.isValidGregIso(e.date)) {
                rawErrors.add(DomainStrings.errBadDate("خرج"))
                continue
            }
            if (!isSafeAmount(e.amount)) {
                rawErrors.add(DomainStrings.errMoneyInvalid("خرج"))
                continue
            }
            val amt = BigInteger.valueOf(e.amount)
            if (e.date == todayIso) {
                todayExpenses = todayExpenses.add(amt)
            }
            if (!isDateInRange(e.date, range)) continue

            val payerAcc = if (e.payerId != DomainConstants.SHARED) accMap[e.payerId] else null
            if (payerAcc != null && payerAcc.user.type == "master") {
                personalExpTotal = personalExpTotal.add(amt)
                payerAcc.reimburse = payerAcc.reimburse.add(amt)
                if (traceOn) addTrace(payerAcc.user.id, "reimburse", e.description.ifBlank { "هزینه شخصی" }, e.amount, e.id)
            } else {
                sharedExpenses = sharedExpenses.add(amt)
                addFlow(e.date, ExactMath.B0, amt)
            }

            val catKey = if (!e.categoryId.isNullOrBlank() && catNameById.containsKey(e.categoryId)) e.categoryId else "__none__"
            catTotalsMap[catKey] = (catTotalsMap[catKey] ?: ExactMath.B0).add(amt)
        }

        for (p in agg.payouts.sortedFast(PAYOUT_ORDER)) {
            if (p.voidedAt != null || !p.active) continue
            if (!JalaliCalendar.isValidGregIso(p.date)) {
                rawErrors.add(DomainStrings.errBadDate("پرداختی"))
                continue
            }
            if (!isSafeAmount(p.amount)) {
                rawErrors.add(DomainStrings.errMoneyInvalid("پرداختی"))
                continue
            }
            if (!isDateInRange(p.date, range)) continue
            val amt = BigInteger.valueOf(p.amount)
            val targetAcc = accMap[p.userId] ?: continue
            val payerAcc = if (p.payerId != DomainConstants.SHARED && p.payerId != DomainConstants.FUND) accMap[p.payerId] else null

            if (targetAcc.user.type == "master") {
                when (p.payoutMode) {
                    "master_share" -> {
                        masterSharePayouts = masterSharePayouts.add(amt)
                        if (payerAcc != null && payerAcc.user.type == "master") {
                            if (payerAcc.user.id != targetAcc.user.id) {
                                payerAcc.given = payerAcc.given.add(amt)
                                targetAcc.taken = targetAcc.taken.add(amt)
                                if (traceOn) addTrace(payerAcc.user.id, "given", "پرداخت سهم به ${targetAcc.user.name}", p.amount, p.id)
                                if (traceOn) addTrace(targetAcc.user.id, "taken", "دریافت سهم از ${payerAcc.user.name}", -p.amount, p.id)
                            }
                        } else {
                            targetAcc.advance = targetAcc.advance.add(amt)
                            masterShareSharedPayouts = masterShareSharedPayouts.add(amt)
                            addFlow(p.date, ExactMath.B0, amt)
                            if (traceOn) addTrace(targetAcc.user.id, "advance", "برداشت از روی سهم", -p.amount, p.id)
                        }
                    }
                    "master_job" -> {
                        masterJobPayouts = masterJobPayouts.add(amt)
                        if (payerAcc != null && payerAcc.user.type == "master") {
                            payerAcc.reimburse = payerAcc.reimburse.add(amt)
                            if (traceOn) addTrace(payerAcc.user.id, "reimburse", "پرداختی از روی کار به ${targetAcc.user.name}", p.amount, p.id)
                        } else {
                            masterJobSharedPayouts = masterJobSharedPayouts.add(amt)
                            addFlow(p.date, ExactMath.B0, amt)
                        }
                    }
                    else -> {
                        rawErrors.add(DomainStrings.errPayToMaster(targetAcc.user.name))
                    }
                }
            } else {
                totalCashPayouts = totalCashPayouts.add(amt)
                targetAcc.paid = targetAcc.paid.add(amt)
                if (traceOn) addTrace(targetAcc.user.id, "paid", p.description.ifBlank { "پرداخت دستمزد" }, -p.amount, p.id)
                if (payerAcc != null && payerAcc.user.type == "master") {
                    payerAcc.reimburse = payerAcc.reimburse.add(amt)
                    if (traceOn) addTrace(payerAcc.user.id, "reimburse", "پرداخت به ${targetAcc.user.name}", p.amount, p.id)
                } else {
                    addFlow(p.date, ExactMath.B0, amt)
                }
            }
        }

        // Step 5 (C): Transfers & Adjustments
        var masterBonus = ExactMath.B0
        var masterPenalty = ExactMath.B0
        var staffAssistance = ExactMath.B0

        for (t in agg.transfers.sortedFast(TRANSFER_ORDER)) {
            if (t.voidedAt != null || !t.active) continue
            if (!JalaliCalendar.isValidGregIso(t.date)) {
                rawErrors.add(DomainStrings.errBadDate("انتقال"))
                continue
            }
            if (!isSafeAmount(t.amount)) {
                rawErrors.add(DomainStrings.errMoneyInvalid("انتقال"))
                continue
            }
            if (!isDateInRange(t.date, range)) continue
            val amt = BigInteger.valueOf(t.amount)
            if (t.kind == "advance") {
                val targetAcc = (t.toId?.let { accMap[it] }) ?: (t.fromId?.let { accMap[it] })
                if (targetAcc != null && targetAcc.user.type == "master") {
                    targetAcc.advance = targetAcc.advance.add(amt)
                    addFlow(t.date, ExactMath.B0, amt)
                    if (traceOn) addTrace(targetAcc.user.id, "advance", t.description.ifBlank { "مساعده اوستا" }, -t.amount, t.id)
                }
            } else if (t.kind == "peer") {
                val fromAcc = t.fromId?.let { accMap[it] }
                val toAcc = t.toId?.let { accMap[it] }
                if (fromAcc != null && fromAcc.user.type == "master") {
                    fromAcc.given = fromAcc.given.add(amt)
                    if (traceOn) addTrace(fromAcc.user.id, "given", t.description.ifBlank { "انتقال به اوستا" }, t.amount, t.id)
                }
                if (toAcc != null && toAcc.user.type == "master") {
                    toAcc.taken = toAcc.taken.add(amt)
                    if (traceOn) addTrace(toAcc.user.id, "taken", t.description.ifBlank { "انتقال از اوستا" }, -t.amount, t.id)
                }
            }
        }

        for (adj in agg.adjustments.sortedFast(ADJUSTMENT_ORDER)) {
            if (adj.voidedAt != null || !adj.active) continue
            if (!JalaliCalendar.isValidGregIso(adj.date)) {
                rawErrors.add(DomainStrings.errBadDate("تعدیل"))
                continue
            }
            if (!isSafeAmount(adj.amount)) {
                rawErrors.add(DomainStrings.errMoneyInvalid("تعدیل"))
                continue
            }
            if (!isDateInRange(adj.date, range)) continue
            val amt = BigInteger.valueOf(adj.amount)
            val targetAcc = accMap[adj.userId] ?: continue

            when (adj.kind) {
                "bonus" -> {
                    targetAcc.bonus = targetAcc.bonus.add(amt)
                    if (targetAcc.user.type == "master") masterBonus = masterBonus.add(amt)
                    if (traceOn) addTrace(targetAcc.user.id, "bonus", adj.description.ifBlank { "پاداش" }, adj.amount, adj.id)
                }
                "penalty" -> {
                    targetAcc.penalty = targetAcc.penalty.add(amt)
                    if (targetAcc.user.type == "master") masterPenalty = masterPenalty.add(amt)
                    if (traceOn) addTrace(targetAcc.user.id, "penalty", adj.description.ifBlank { "جریمه" }, -adj.amount, adj.id)
                }
                "assistance" -> {
                    targetAcc.assistance = targetAcc.assistance.add(amt)
                    if (targetAcc.user.type != "master") staffAssistance = staffAssistance.add(amt)
                    addFlow(adj.date, ExactMath.B0, amt)
                    if (traceOn) addTrace(targetAcc.user.id, "assistance", adj.description.ifBlank { "مساعده" }, -adj.amount, adj.id)
                }
                "settle" -> {
                    if (targetAcc.user.type == "master") {
                        targetAcc.settle = targetAcc.settle.add(amt)
                        addFlow(adj.date, amt, ExactMath.B0)
                        if (traceOn) addTrace(targetAcc.user.id, "settle", adj.description.ifBlank { "تسویه نقدی" }, adj.amount, adj.id)
                    }
                }
            }
        }

        // Step 6 (F): Non-Master Totals (Rule 8.8 overpaid reported separately)
        var totalWages = ExactMath.B0
        var unpaidWages = ExactMath.B0
        var overpaidWages = ExactMath.B0
        val staffResults = ArrayList<StaffAccountResult>()

        for (acc in accMap.values) {
            if (acc.user.type == "master") continue
            val entitled = acc.baseWage.add(acc.bonus).subtract(acc.penalty)
            val totalPaid = acc.paid.add(acc.assistance)
            val debt = entitled.subtract(totalPaid)
            totalWages = totalWages.add(entitled)
            val overpaidBi = if (debt < ExactMath.B0) debt.negate() else ExactMath.B0
            if (debt > ExactMath.B0) {
                unpaidWages = unpaidWages.add(debt)
            } else if (debt < ExactMath.B0) {
                overpaidWages = overpaidWages.add(overpaidBi)
            }
            staffResults.add(
                StaffAccountResult(
                    user = acc.user,
                    fullDays = acc.fullDays,
                    halfDays = acc.halfDays,
                    absentDays = acc.absentDays,
                    hourlyCount = acc.hourlyCount,
                    overtimeHours = acc.overtimeHours,
                    days = acc.days,
                    baseWage = acc.baseWage.toLong(),
                    bonus = acc.bonus.toLong(),
                    penalty = acc.penalty.toLong(),
                    entitled = entitled.toLong(),
                    paid = acc.paid.toLong(),
                    assistance = acc.assistance.toLong(),
                    totalPaid = totalPaid.toLong(),
                    debt = debt.toLong(),
                    overpaid = overpaidBi.toLong(),
                    overtimeHalfHours = acc.overtimeHalfHours
                )
            )
        }

        // Step 7 (D): Distributable Profit (Rule 8.3)
        val profit = if (basis == "commitment") {
            totalReceipts
                .subtract(sharedExpenses)
                .subtract(totalWages)
                .subtract(masterJobPayouts)
                .subtract(masterBonus)
                .add(masterPenalty)
        } else {
            totalReceipts
                .subtract(sharedExpenses)
                .subtract(totalCashPayouts)
                .subtract(staffAssistance)
                .subtract(masterJobPayouts)
                .subtract(masterBonus)
                .add(masterPenalty)
        }

        // Step 8 (E): Masters Allocation + Rule 8.9 (unallocated & unallocatedPersonalExp)
        val masterAccs = accMap.values.filter { it.user.type == "master" }
        val workFactors = ArrayList<Rational>(masterAccs.size)
        val workFinals = ArrayList<Rational>(masterAccs.size)
        var totalWorkFinal = Rational.ZERO

        val wfMin = Rational.fromDecimalString(DomainConstants.ParamBounds.MIN_WORK_FACTOR)
        val wfMax = Rational.fromDecimalString(DomainConstants.ParamBounds.MAX_WORK_FACTOR)
        for (m in masterAccs) {
            val parsedWf = Rational.fromDecimalStringStrict(m.user.workFactor)
            val wf = if (parsedWf != null && parsedWf >= wfMin && parsedWf <= wfMax) {
                parsedWf
            } else {
                rawErrors.add(DomainStrings.errParam("ضریب کارکرد ${m.user.name}"))
                Rational.ONE
            }
            workFactors.add(wf)
            val wFinal = if (m.user.active) Rational.max(Rational.ZERO, m.days * wf) else Rational.ZERO
            workFinals.add(wFinal)
            totalWorkFinal += wFinal
        }

        var unallocated = ExactMath.B0
        var unallocatedPersonalExp = ExactMath.B0
        if (totalWorkFinal.isZero()) {
            unallocated = profit
            unallocatedPersonalExp = personalExpTotal
            if (profit != ExactMath.B0 || masterAccs.isNotEmpty()) {
                rawErrors.add(DomainStrings.ERR_NO_WORK)
            }
        }

        val shares = ExactMath.allocateBigInt(profit, workFinals)
        val sharedPersonalExps = ExactMath.allocateBigInt(personalExpTotal, workFinals)

        val masterResults = ArrayList<MasterAccountResult>(masterAccs.size)
        val hundred = Rational.fromInt(100)

        for (i in masterAccs.indices) {
            val m = masterAccs[i]
            val wf = workFactors[i]
            val wFinal = workFinals[i]
            val share = shares[i]
            val sharedPersonalExp = sharedPersonalExps[i]
            val percent = if (totalWorkFinal.isPositive()) (wFinal * hundred) / totalWorkFinal else Rational.ZERO

            val finalBalance = share
                .add(m.reimburse)
                .subtract(sharedPersonalExp)
                .add(m.given)
                .subtract(m.taken)
                .subtract(m.advance)
                .subtract(m.assistance)
                .add(m.bonus)
                .subtract(m.penalty)
                .add(m.settle)

            if (traceOn) addTrace(m.user.id, "share", "سهم از سود", share.toLong())
            if (sharedPersonalExp != ExactMath.B0) {
                if (traceOn) addTrace(m.user.id, "sharedPersonalExp", "سهم از مخارج شخصی شرکا", -sharedPersonalExp.toLong())
            }

            masterResults.add(
                MasterAccountResult(
                    user = m.user,
                    fullDays = m.fullDays,
                    halfDays = m.halfDays,
                    absentDays = m.absentDays,
                    hourlyCount = m.hourlyCount,
                    overtimeHours = m.overtimeHours,
                    days = m.days,
                    workFactor = wf,
                    workFinal = wFinal,
                    percent = percent,
                    share = share.toLong(),
                    reimburse = m.reimburse.toLong(),
                    sharedPersonalExp = sharedPersonalExp.toLong(),
                    given = m.given.toLong(),
                    taken = m.taken.toLong(),
                    advance = m.advance.toLong(),
                    assistance = m.assistance.toLong(),
                    bonus = m.bonus.toLong(),
                    penalty = m.penalty.toLong(),
                    settle = m.settle.toLong(),
                    finalBalance = finalBalance.toLong(),
                    overtimeHalfHours = m.overtimeHalfHours
                )
            )
        }

        // Step 9 (G): Negative Masters
        val negativeMasters = masterResults.filter { it.finalBalance < 0L }

        val categoryTotals = catTotalsMap.entries
            .map { (k, v) ->
                CategoryTotal(
                    categoryId = if (k == "__none__") null else k,
                    name = if (k == "__none__") "بدون دسته" else (catNameById[k] ?: "بدون دسته"),
                    amount = v.toLong()
                )
            }
            .sortedWith(compareByDescending<CategoryTotal> { it.amount }.thenBy { it.name })

        val sortedDates = dailyFlow.keys.sorted()
        var runningNet = ExactMath.B0
        val liquiditySeries = sortedDates.map { date ->
            val item = dailyFlow.getValue(date)
            runningNet = runningNet.add(item.inflow).subtract(item.outflow)
            LiquidityPoint(
                date = date,
                inflow = item.inflow.toLong(),
                outflow = item.outflow.toLong(),
                net = runningNet.toLong()
            )
        }

        return ComputeResult(
            range = range,
            profitBasis = basis,
            totalReceipts = totalReceipts.toLong(),
            sharedExpenses = sharedExpenses.toLong(),
            personalExpTotal = personalExpTotal.toLong(),
            totalExpensesAll = sharedExpenses.add(personalExpTotal).toLong(),
            totalWages = totalWages.toLong(),
            unpaidWages = unpaidWages.toLong(),
            totalCashPayouts = totalCashPayouts.toLong(),
            staffAssistance = staffAssistance.toLong(),
            masterBonus = masterBonus.toLong(),
            masterPenalty = masterPenalty.toLong(),
            profit = profit.toLong(),
            unallocated = unallocated.toLong(),
            totalWorkFinal = totalWorkFinal,
            masters = masterResults,
            staff = staffResults,
            negativeMasters = negativeMasters,
            errors = finalizeErrors(rawErrors),
            categoryTotals = categoryTotals,
            liquiditySeries = liquiditySeries,
            todayExpenses = todayExpenses.toLong(),
            masterJobPayouts = masterJobPayouts.toLong(),
            masterSharePayouts = masterSharePayouts.toLong(),
            masterJobSharedPayouts = masterJobSharedPayouts.toLong(),
            masterShareSharedPayouts = masterShareSharedPayouts.toLong(),
            overpaidWages = overpaidWages.toLong(),
            unallocatedPersonalExp = unallocatedPersonalExp.toLong(),
            manDaysTotal = manDaysTotal,
            formulaVersion = DomainConstants.FORMULA_VERSION,
            trace = traceLines,
            totalRawErrors = rawErrors.size
        )
    }

    /**
     * Ordered TraceStep breakdown for a single person (Invariant I7: last step equals finalBalance or debt).
     */
    fun calcTrace(
        agg: ProjectAggregate,
        personId: String,
        overrideRange: DateRangeFilter? = null,
        paramsSnapshot: ParamsSnapshot = makeParamsSnapshot(agg.project, agg.users),
        todayIsoOverride: String? = null
    ): List<TraceStep> {
        val r = computeV2(agg, overrideRange, paramsSnapshot, todayIsoOverride, withTrace = false)
        val master = r.masters.find { it.user.id == personId }
        if (master != null) {
            val steps = ArrayList<TraceStep>()
            var bal = 0L
            fun push(code: String, label: String, delta: Long, detail: String = "") {
                bal += delta
                steps.add(TraceStep(code, label, delta, bal, detail))
            }
            steps.add(
                TraceStep(
                    "days",
                    "کارکرد معادل (قاعده ۸٫۱ / ۸٫۲)",
                    0L,
                    0L,
                    "${ExactMath.toFaDigits(master.days.toDecimalString(2))} روز"
                )
            )
            steps.add(
                TraceStep(
                    "workFinal",
                    "کارکرد موزون با ضریب ${ExactMath.toFaDigits(master.workFactor.toDecimalString(2))}",
                    0L,
                    0L,
                    "${ExactMath.toFaDigits(master.workFinal.toDecimalString(2))} (${ExactMath.toFaDigits(master.percent.toDecimalString(1))}٪)"
                )
            )
            push("share", "سهم پایه از سود (${if (r.profitBasis == "commitment") "تعهدی" else "نقدی"})", master.share)
            push("reimburse", "بازپرداخت مخارج شخصی", master.reimburse)
            push("sharedPersonalExp", "کسر سهم از مخارج شخصی شرکا", -master.sharedPersonalExp)
            push("given", "انتقال داده‌شده به اوستاها", master.given)
            push("taken", "انتقال گرفته‌شده از اوستاها", -master.taken)
            push("advance", "پیش‌برداشت از صندوق", -master.advance)
            push("assistance", "مساعده نقدی", -master.assistance)
            push("bonus", "پاداش", master.bonus)
            push("penalty", "جریمه", -master.penalty)
            push("settle", "تسویه نقدی واریزی", master.settle)
            steps.add(TraceStep("finalBalance", "مانده نهایی", 0L, master.finalBalance))
            return steps
        }

        val st = r.staff.find { it.user.id == personId } ?: return emptyList()
        val steps = ArrayList<TraceStep>()
        var bal = 0L
        fun push(code: String, label: String, delta: Long, detail: String = "") {
            bal += delta
            steps.add(TraceStep(code, label, delta, bal, detail))
        }
        steps.add(
            TraceStep(
                "days",
                "جمع روزهای کارکرد",
                0L,
                0L,
                "${ExactMath.toFaDigits(st.days.toDecimalString(2))} روز"
            )
        )
        push("baseWage", "دستمزد پایه (گرد روزانه — قاعده ۸٫۴)", st.baseWage)
        push("bonus", "پاداش", st.bonus)
        push("penalty", "جریمه", -st.penalty)
        steps.add(TraceStep("entitled", "دستمزد استحقاقی", 0L, st.entitled))
        push("paid", "پرداختی نقدی/حواله", -st.paid)
        push("assistance", "مساعده", -st.assistance)
        steps.add(TraceStep("totalPaid", "جمع پرداخت‌شده", 0L, st.totalPaid))
        steps.add(TraceStep("debt", "مانده نهایی (بستانکار/بدهکار)", 0L, st.debt))
        return steps
    }

    data class HealthRuleResult(
        val id: String,
        val number: Int,
        val title: String,
        val severity: String, // ok | warn | error
        val message: String,
        val details: List<String>,
        val targetNav: String,
        val canCleanOrphans: Boolean = false,
        val orphanCount: Int = 0,
        // Stayar v2 unified table extensions
        val code: String = "",
        val unit: String = "record", // group | record | person | project
        val fixMode: String = "edit", // auto | edit | view
        val affectedRecordIds: List<String> = emptyList(),
        val affectedTable: String = "",
        val issueKey: String = ""
    )

    data class SanityCheckReport(
        val totalChecks: Int,
        val warnCount: Int,
        val errorCount: Int,
        val rules: List<HealthRuleResult>,
        val infoCount: Int = 0
    )

    /**
     * Legacy 10-rule signature preserved for golden/scenarios.json GoldenParityTest.
     * For full 20-rule v2 health checks, use StayarHealthAndSettlement.sanityCheckV2().
     */
    fun sanityCheck(agg: ProjectAggregate, computed: ComputeResult? = null): SanityCheckReport {
        val r = computed ?: compute(agg)
        val nonDeletedUsers = agg.users.filter { it.deletedAt == null }.associateBy { it.id }
        val rules = ArrayList<HealthRuleResult>(10)

        // 1. >= 1 active master
        val activeMasters = nonDeletedUsers.values.filter { it.type == "master" && it.active }
        rules.add(
            HealthRuleResult(
                id = "active_master",
                number = 1,
                title = "وجود حداقل یک اوستای فعال",
                severity = if (activeMasters.isNotEmpty()) "ok" else "error",
                message = if (activeMasters.isNotEmpty()) "سالم است" else "هیچ اوستای فعالی تعریف نشده است؛ سود کارگاه قابل توزیع نیست.",
                details = if (activeMasters.isNotEmpty()) listOf("${ExactMath.toFaDigits(activeMasters.size)} اوستای فعال در پروژه حضور دارد.") else emptyList(),
                targetNav = "users",
                code = "H-15"
            )
        )

        // 2. Wage rate exists for staff with attendance
        val usersWithWages = agg.wages.filter { it.voidedAt == null }.map { it.userId }.toSet()
        val staffMissingWage = LinkedHashSet<String>()
        for (att in agg.attendance) {
            if (att.voidedAt != null) continue
            val u = nonDeletedUsers[att.userId]
            if (u != null && u.type != "master" && u.id !in usersWithWages) {
                staffMissingWage.add(u.name)
            }
        }
        rules.add(
            HealthRuleResult(
                id = "staff_wage_exists",
                number = 2,
                title = "ثبت نرخ دستمزد برای شاگردان دارای کارکرد",
                severity = if (staffMissingWage.isEmpty()) "ok" else "error",
                message = if (staffMissingWage.isEmpty()) "سالم است" else "برای ${ExactMath.toFaDigits(staffMissingWage.size)} شاگرد/پرسنل دارای کارکرد، نرخ دستمزد ثبت نشده است.",
                details = staffMissingWage.map { "نرخ دستمزد روزانه برای «$it» تعریف نشده است." },
                targetNav = "wages",
                code = "H-07R"
            )
        )

        // 3. Valid attendance values & dates
        val invalidAttDetails = ArrayList<String>()
        for (att in agg.attendance) {
            if (att.voidedAt != null) continue
            val f = attFraction(att.kind, att.halfHours, Rational.ONE, agg.project.baseHalfHours)
            if (f == null || !JalaliCalendar.isValidGregIso(att.date)) {
                val uName = nonDeletedUsers[att.userId]?.name ?: att.userId
                invalidAttDetails.add("کارکرد نامعتبر برای «$uName» در تاریخ ${JalaliCalendar.formatJalaliDisplay(att.date)}")
            }
        }
        rules.add(
            HealthRuleResult(
                id = "valid_attendance",
                number = 3,
                title = "اعتبار مقادیر حضور و ساعات کارکرد",
                severity = if (invalidAttDetails.isEmpty()) "ok" else "error",
                message = if (invalidAttDetails.isEmpty()) "سالم است" else "${ExactMath.toFaDigits(invalidAttDetails.size)} رکورد حضور نامعتبر یافت شد.",
                details = invalidAttDetails.take(10),
                targetNav = "attendance",
                code = "H-02"
            )
        )

        // 4. Attendance for inactive users
        val inactiveUsersWithAtt = LinkedHashSet<String>()
        for (att in agg.attendance) {
            if (att.voidedAt != null) continue
            val u = nonDeletedUsers[att.userId]
            if (u != null && !u.active) inactiveUsersWithAtt.add(u.name)
        }
        rules.add(
            HealthRuleResult(
                id = "inactive_user_att",
                number = 4,
                title = "کارکرد برای کاربران غیرفعال",
                severity = if (inactiveUsersWithAtt.isEmpty()) "ok" else "warn",
                message = if (inactiveUsersWithAtt.isEmpty()) "سالم است" else "برای ${ExactMath.toFaDigits(inactiveUsersWithAtt.size)} کاربر غیرفعال سابقه حضور ثبت شده است.",
                details = inactiveUsersWithAtt.map { "سوابق قبلی «$it» همچنان در محاسبات لحاظ می‌شود." },
                targetNav = "users",
                code = "H-17"
            )
        )

        // 5. Orphan records across Att, Wage, Pay, Adj, Trf, Exp
        var orphanCount = 0
        for (att in agg.attendance) if (att.voidedAt == null && !nonDeletedUsers.containsKey(att.userId)) orphanCount++
        for (w in agg.wages) if (w.voidedAt == null && !nonDeletedUsers.containsKey(w.userId)) orphanCount++
        for (p in agg.payouts) {
            if (p.voidedAt == null &&
                (!nonDeletedUsers.containsKey(p.userId) ||
                    (p.payerId != DomainConstants.SHARED && p.payerId != DomainConstants.FUND && !nonDeletedUsers.containsKey(p.payerId)))
            ) {
                orphanCount++
            }
        }
        for (adj in agg.adjustments) if (adj.voidedAt == null && !nonDeletedUsers.containsKey(adj.userId)) orphanCount++
        for (trf in agg.transfers) {
            if (trf.voidedAt == null &&
                ((!trf.fromId.isNullOrBlank() && !nonDeletedUsers.containsKey(trf.fromId)) ||
                    (!trf.toId.isNullOrBlank() && !nonDeletedUsers.containsKey(trf.toId)))
            ) {
                orphanCount++
            }
        }
        for (exp in agg.expenses) {
            if (exp.voidedAt == null && exp.payerId != DomainConstants.SHARED && !nonDeletedUsers.containsKey(exp.payerId)) {
                orphanCount++
            }
        }
        rules.add(
            HealthRuleResult(
                id = "orphan_records",
                number = 5,
                title = "رکوردهای یتیم و بدون کاربر معتبر",
                severity = if (orphanCount == 0) "ok" else "warn",
                message = if (orphanCount == 0) "سالم است" else "${ExactMath.toFaDigits(orphanCount)} رکورد یتیم شناسایی شد.",
                details = if (orphanCount > 0) listOf("تعداد ${ExactMath.toFaDigits(orphanCount)} رکورد به کاربران حذف‌شده اشاره می‌کنند و با دکمه «پاکسازی» قابل اصلاح هستند.") else emptyList(),
                targetNav = "health",
                canCleanOrphans = orphanCount > 0,
                orphanCount = orphanCount,
                code = "H-05"
            )
        )

        // 6. Uncategorized expenses
        val validCatIds = agg.categories.filter { it.deletedAt == null }.map { it.id }.toSet()
        val uncatCount = agg.expenses.count { e ->
            e.voidedAt == null && e.active && (e.categoryId.isNullOrBlank() || e.categoryId !in validCatIds)
        }
        rules.add(
            HealthRuleResult(
                id = "uncategorized_expenses",
                number = 6,
                title = "دسته‌بندی هزینه‌ها",
                severity = if (uncatCount == 0) "ok" else "warn",
                message = if (uncatCount == 0) "سالم است" else "${ExactMath.toFaDigits(uncatCount)} هزینه بدون دسته‌بندی ثبت شده است.",
                details = if (uncatCount > 0) listOf("افزودن دسته به هزینه‌ها دقت نمودارها و گزارش جامع را بالا می‌برد.") else emptyList(),
                targetNav = "expenses",
                code = "H-06"
            )
        )

        // 7. Invalid amount/date in Exp/Rec/Pay
        val invalidTxDetails = ArrayList<String>()
        for (e in agg.expenses) {
            if (e.voidedAt != null) continue
            if (e.amount <= 0L || !JalaliCalendar.isValidGregIso(e.date)) {
                invalidTxDetails.add("هزینه نامعتبر: «${e.description.ifBlank { e.id }}»")
            }
        }
        for (rec in agg.receipts) {
            if (rec.voidedAt != null) continue
            if (rec.amount <= 0L || !JalaliCalendar.isValidGregIso(rec.dateFrom) || !JalaliCalendar.isValidGregIso(rec.dateTo) || rec.dateFrom > rec.dateTo) {
                invalidTxDetails.add("واریزی نامعتبر یا بازه معکوس: «${rec.description.ifBlank { rec.id }}»")
            }
        }
        for (p in agg.payouts) {
            if (p.voidedAt != null) continue
            if (p.amount <= 0L || !JalaliCalendar.isValidGregIso(p.date)) {
                invalidTxDetails.add("پرداختی نامعتبر: «${p.description.ifBlank { p.id }}»")
            }
        }
        rules.add(
            HealthRuleResult(
                id = "valid_tx_amounts_dates",
                number = 7,
                title = "اعتبار مبالغ و تاریخ‌های تراکنش‌ها",
                severity = if (invalidTxDetails.isEmpty()) "ok" else "error",
                message = if (invalidTxDetails.isEmpty()) "سالم است" else "${ExactMath.toFaDigits(invalidTxDetails.size)} تراکنش دارای مبلغ یا تاریخ نامعتبر است.",
                details = invalidTxDetails.take(10),
                targetNav = "expenses",
                code = "H-08"
            )
        )

        // 8. Staff overpayment
        val overpaid = r.staff.filter { it.debt < 0L }
        rules.add(
            HealthRuleResult(
                id = "staff_overpayment",
                number = 8,
                title = "کنترل اضافه‌پرداخت به شاگردان",
                severity = if (overpaid.isEmpty()) "ok" else "warn",
                message = if (overpaid.isEmpty()) "سالم است" else "${ExactMath.toFaDigits(overpaid.size)} نفر دریافتی بیش از دستمزد استحقاقی دارند.",
                details = overpaid.map { "«${it.user.name}» مبلغ بیشتری نسبت به کارکرد ثبت‌شده دریافت کرده است." },
                targetNav = "payouts",
                code = "H-19"
            )
        )

        // 9. Legacy invalid staff-mode payout to master
        val masterPayouts = agg.payouts.filter { p ->
            p.voidedAt == null && p.active && p.payoutMode == "staff" && nonDeletedUsers[p.userId]?.type == "master"
        }
        rules.add(
            HealthRuleResult(
                id = "no_master_payout",
                number = 9,
                title = "عدم ثبت پرداختی شاگرد برای اوستا",
                severity = if (masterPayouts.isEmpty()) "ok" else "error",
                message = if (masterPayouts.isEmpty()) "سالم است" else "${ExactMath.toFaDigits(masterPayouts.size)} پرداختی به نام اوستا ثبت شده و محاسبه نشد.",
                details = if (masterPayouts.isNotEmpty()) listOf("برای اوستا از بخش «پیش‌برداشت از صندوق» یا «انتقال بین اوستاها» استفاده کنید.") else emptyList(),
                targetNav = "payouts",
                code = "H-13"
            )
        )

        // 10. Negative master balance
        val negCount = r.negativeMasters.size
        rules.add(
            HealthRuleResult(
                id = "negative_master_balance",
                number = 10,
                title = "تراز نهایی اوستاها",
                severity = if (negCount == 0) "ok" else "warn",
                message = if (negCount == 0) "سالم است" else "${ExactMath.toFaDigits(negCount)} اوستا دارای مانده نهایی منفی هستند.",
                details = r.negativeMasters.map { "مانده نهایی «${it.user.name}» منفی است؛ از جادوگر تسویه اقدام کنید." },
                targetNav = "settlement",
                code = "H-NEG"
            )
        )

        return SanityCheckReport(
            totalChecks = rules.size,
            warnCount = rules.count { it.severity == "warn" },
            errorCount = rules.count { it.severity == "error" },
            rules = rules
        )
    }

    fun buildEmptyProjectAggregate(
        projectId: String,
        name: String,
        isSandbox: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): ProjectAggregate {
        val cleanName = name.trim().ifEmpty { "پروژه جدید" }
        return ProjectAggregate(
            project = DomainProject(
                id = projectId,
                name = cleanName,
                createdAt = nowMillis,
                isSandbox = isSandbox
            ),
            users = listOf(
                DomainUser(
                    projectId = projectId,
                    id = "usr_main_master",
                    name = "اوستای اصلی",
                    role = "اوستا",
                    type = "master",
                    workFactor = "1",
                    active = true,
                    main = true,
                    createdAt = nowMillis,
                    deletedAt = null
                )
            ),
            categories = DomainConstants.DEFAULT_CATEGORIES.mapIndexed { idx, cName ->
                DomainCategory(projectId = projectId, id = "cat_${idx + 1}", name = cName, sortOrder = idx)
            },
            auditLog = listOf(
                DomainAuditEntry(
                    id = "aud_init_$projectId",
                    projectId = projectId,
                    entity = "project",
                    entityId = projectId,
                    action = "CREATE",
                    beforeJson = null,
                    afterJson = """{"name":"${cleanName.replace("\"", "\\\"")}"}""",
                    at = nowMillis
                )
            )
        )
    }

    fun buildSampleProjectAggregate(
        projectId: String? = null,
        name: String? = null,
        isSandbox: Boolean = false,
        anchorDateIso: String = JalaliCalendar.todayGregIso(),
        nowMillis: Long = System.currentTimeMillis()
    ): ProjectAggregate {
        if (isSandbox && projectId == "prj_sandbox_tour") {
            return buildSandboxTourAggregate(anchorDateIso, nowMillis)
        }
        val pid = projectId ?: if (isSandbox) "prj_sandbox" else "prj_sample"
        val pName = name ?: if (isSandbox) "پروژه‌ی آزمایشی" else "پروژه نمونه — بازسازی ساختمان نیاوران"
        val d0 = JalaliCalendar.addDaysGregIso(anchorDateIso, -6)
        val d1 = JalaliCalendar.addDaysGregIso(anchorDateIso, -5)
        val d2 = JalaliCalendar.addDaysGregIso(anchorDateIso, -4)
        val d3 = JalaliCalendar.addDaysGregIso(anchorDateIso, -3)
        val d4 = JalaliCalendar.addDaysGregIso(anchorDateIso, -2)
        val d5 = JalaliCalendar.addDaysGregIso(anchorDateIso, -1)
        val d6 = anchorDateIso

        val project = DomainProject(
            id = pid,
            name = pName,
            createdAt = nowMillis,
            isSandbox = isSandbox,
            overtimeFactor = "1.25",
            absentPenalty = "0.5",
            profitBasis = "cash"
        )
        val categories = DomainConstants.DEFAULT_CATEGORIES.mapIndexed { idx, cName ->
            DomainCategory(projectId = pid, id = "cat_${idx + 1}", name = cName, sortOrder = idx)
        }
        val users = listOf(
            DomainUser(pid, "usr_reza", "اوستا رضا کریمی", "اوستا کاشی‌کار", "master", "1.2", true, true, nowMillis - 5000, null),
            DomainUser(pid, "usr_hassan", "اوستا حسن محمدی", "اوستا بنا", "master", "1", true, false, nowMillis - 4000, null),
            DomainUser(pid, "usr_ali", "علی رضایی", "شاگرد اول", "apprentice", "1", true, false, nowMillis - 3000, null),
            DomainUser(pid, "usr_mehdi", "مهدی حسینی", "کارگر ساده", "apprentice", "1", true, false, nowMillis - 2000, null)
        )
        val wages = listOf(
            DomainWage(pid, "wg_ali_1", "usr_ali", 1_200_000L, d0),
            DomainWage(pid, "wg_ali_2", "usr_ali", 1_350_000L, d4),
            DomainWage(pid, "wg_mehdi_1", "usr_mehdi", 950_000L, d0)
        )
        val attendance = listOf(
            DomainAttendance(pid, d0, "usr_reza", "FULL", 16),
            DomainAttendance(pid, d0, "usr_hassan", "FULL", 16),
            DomainAttendance(pid, d0, "usr_ali", "FULL", 16),
            DomainAttendance(pid, d0, "usr_mehdi", "FULL", 16),
            DomainAttendance(pid, d1, "usr_reza", "HOURS", 20),
            DomainAttendance(pid, d1, "usr_hassan", "FULL", 16),
            DomainAttendance(pid, d1, "usr_ali", "HOURS", 20),
            DomainAttendance(pid, d1, "usr_mehdi", "HALF", 8),
            DomainAttendance(pid, d2, "usr_reza", "FULL", 16),
            DomainAttendance(pid, d2, "usr_hassan", "HALF", 8),
            DomainAttendance(pid, d2, "usr_ali", "FULL", 16),
            DomainAttendance(pid, d2, "usr_mehdi", "ABSENT", 0),
            DomainAttendance(pid, d3, "usr_reza", "FULL", 16),
            DomainAttendance(pid, d3, "usr_hassan", "FULL", 16),
            DomainAttendance(pid, d3, "usr_ali", "FULL", 16),
            DomainAttendance(pid, d3, "usr_mehdi", "FULL", 16),
            DomainAttendance(pid, d4, "usr_reza", "HOURS", 22),
            DomainAttendance(pid, d4, "usr_hassan", "FULL", 16),
            DomainAttendance(pid, d4, "usr_ali", "FULL", 16),
            DomainAttendance(pid, d4, "usr_mehdi", "FULL", 16),
            DomainAttendance(pid, d5, "usr_reza", "FULL", 16),
            DomainAttendance(pid, d5, "usr_hassan", "FULL", 16),
            DomainAttendance(pid, d5, "usr_ali", "HALF", 8),
            DomainAttendance(pid, d5, "usr_mehdi", "FULL", 16),
            DomainAttendance(pid, d6, "usr_reza", "FULL", 16),
            DomainAttendance(pid, d6, "usr_ali", "FULL", 16)
        )
        val receipts = listOf(
            DomainReceipt(pid, "rec_1", d0, d3, 45_000_000L, "قسط اول علی‌الحساب کارفرما (جناب مهندس راد)", true, nowMillis - 3500, nowMillis - 3500, null),
            DomainReceipt(pid, "rec_2", d4, d6, 38_000_000L, "واریزی مرحله دوم بابت کاشی‌کاری و زیرسازی", true, nowMillis - 1500, nowMillis - 1500, null)
        )
        val expenses = listOf(
            DomainExpense(pid, "exp_1", d0, "خرید ۴۰ کیسه چسب کاشی و پودر بندکشی", "cat_1", "shared", 9_800_000L, true, nowMillis - 3400, nowMillis - 3400, null),
            DomainExpense(pid, "exp_2", d1, "کرایه وانت حمل مصالح و نخاله", "cat_2", "usr_reza", 2_400_000L, true, nowMillis - 3200, nowMillis - 3200, null),
            DomainExpense(pid, "exp_3", d3, "خرید صفحه فرز الماسه و تراز لیزری کمکی", "cat_3", "shared", 3_650_000L, true, nowMillis - 2500, nowMillis - 2500, null),
            DomainExpense(pid, "exp_4", d5, "صبحانه و ناهار کارگاه (هفتگی)", "cat_4", "usr_hassan", 1_950_000L, true, nowMillis - 1200, nowMillis - 1200, null)
        )
        val payouts = listOf(
            DomainPayout(pid, "pay_1", d3, "usr_ali", 4_500_000L, "پرداخت علی‌الحساب هفتگی علی", true, nowMillis - 2000, nowMillis - 2000, null),
            DomainPayout(pid, "pay_2", d4, "usr_mehdi", 3_000_000L, "کارت‌به‌کارت دستمزد مهدی", true, nowMillis - 1800, nowMillis - 1800, null)
        )
        val transfers = listOf(
            DomainTransfer(pid, "trf_1", d2, null, "usr_hassan", 8_000_000L, "پیش‌برداشت اوستا حسن از صندوق کارگاه", "advance", true, nowMillis - 2200, nowMillis - 2200, null)
        )
        val adjustments = listOf(
            DomainAdjustment(pid, "adj_1", d4, "usr_ali", "bonus", 500_000L, "پاداش دقت و سرعت در بندکشی", true, nowMillis - 1600, nowMillis - 1600, null),
            DomainAdjustment(pid, "adj_2", d2, "usr_mehdi", "assistance", 700_000L, "مساعده نقدی بین‌هفته‌ای", true, nowMillis - 2100, nowMillis - 2100, null)
        )

        return ProjectAggregate(
            project = project,
            users = users,
            wages = wages,
            attendance = attendance,
            categories = categories,
            expenses = expenses,
            receipts = receipts,
            payouts = payouts,
            transfers = transfers,
            adjustments = adjustments,
            auditLog = listOf(
                DomainAuditEntry(
                    id = "aud_init_$pid",
                    projectId = pid,
                    entity = "project",
                    entityId = pid,
                    action = "CREATE",
                    beforeJson = null,
                    afterJson = """{"name":"${pName.replace("\"", "\\\"")}"}""",
                    at = nowMillis - 5000
                )
            )
        )
    }

    /**
     * U19 Sandbox Tour Fixture:
     * Masters: «علی», «رضا», «حسن»; Apprentices: «محمد», «سعید»;
     * Project: «پروژه‌ی آزمایشی»;
     * 7 days of attendance ending yesterday (today is unrecorded);
     * 2 masters end negative after advances (GF-06 peer+fund settlement shape);
     * Exactly ONE seeded red duplicate-Attendance issue (H-01, 1-tap fix).
     */
    fun buildSandboxTourAggregate(
        anchorDateIso: String = JalaliCalendar.todayGregIso(),
        nowMillis: Long = System.currentTimeMillis(),
        projectId: String = "prj_sandbox_tour"
    ): ProjectAggregate {
        val d1 = JalaliCalendar.addDaysGregIso(anchorDateIso, -7)
        val d2 = JalaliCalendar.addDaysGregIso(anchorDateIso, -6)
        val d3 = JalaliCalendar.addDaysGregIso(anchorDateIso, -5)
        val d4 = JalaliCalendar.addDaysGregIso(anchorDateIso, -4)
        val d5 = JalaliCalendar.addDaysGregIso(anchorDateIso, -3)
        val d6 = JalaliCalendar.addDaysGregIso(anchorDateIso, -2)
        val d7 = JalaliCalendar.addDaysGregIso(anchorDateIso, -1) // today is anchorDateIso -> unrecorded

        val project = DomainProject(
            id = projectId,
            name = "پروژه‌ی آزمایشی",
            createdAt = nowMillis,
            isSandbox = true,
            overtimeFactor = "1.5",
            absentPenalty = "0.5",
            profitBasis = "cash",
            colorKey = 1
        )
        val categories = DomainConstants.DEFAULT_CATEGORIES.mapIndexed { idx, cName ->
            DomainCategory(projectId = projectId, id = "${projectId}_cat_${idx + 1}", name = cName, sortOrder = idx)
        }
        val users = listOf(
            DomainUser(projectId, "${projectId}_m_ali", "علی", "اوستا", "master", "1", true, true, nowMillis - 6000, defaultWage = null),
            DomainUser(projectId, "${projectId}_m_reza", "رضا", "اوستا", "master", "1", true, false, nowMillis - 5000, defaultWage = null),
            DomainUser(projectId, "${projectId}_m_hassan", "حسن", "اوستا", "master", "1", true, false, nowMillis - 4000, defaultWage = null),
            DomainUser(projectId, "${projectId}_w_mohammad", "محمد", "شاگرد", "apprentice", "1", true, false, nowMillis - 3000, defaultWage = 1_200_000L),
            DomainUser(projectId, "${projectId}_w_saeed", "سعید", "شاگرد", "apprentice", "1", true, false, nowMillis - 2000, defaultWage = 1_000_000L)
        )
        val wages = listOf(
            DomainWage(projectId, "${projectId}_wg_1", "${projectId}_w_mohammad", 1_200_000L, d1, seq = 1L),
            DomainWage(projectId, "${projectId}_wg_2", "${projectId}_w_saeed", 1_000_000L, d1, seq = 2L)
        )
        val attDays = listOf(d1, d2, d3, d4, d5, d6, d7)
        val attendance = ArrayList<DomainAttendance>()
        var seqCounter = 1L
        attDays.forEachIndexed { idx, day ->
            attendance.add(DomainAttendance(projectId, day, "${projectId}_m_ali", "FULL", 16, id = "${projectId}_att_${seqCounter}", seq = seqCounter++))
            attendance.add(DomainAttendance(projectId, day, "${projectId}_m_reza", if (idx == 3) "HOURS" else "FULL", if (idx == 3) 20 else 16, id = "${projectId}_att_${seqCounter}", seq = seqCounter++))
            attendance.add(DomainAttendance(projectId, day, "${projectId}_m_hassan", "FULL", 16, id = "${projectId}_att_${seqCounter}", seq = seqCounter++))
            attendance.add(DomainAttendance(projectId, day, "${projectId}_w_mohammad", if (idx == 4) "HALF" else "FULL", if (idx == 4) 8 else 16, id = "${projectId}_att_${seqCounter}", seq = seqCounter++))
            attendance.add(DomainAttendance(projectId, day, "${projectId}_w_saeed", if (idx == 2) "ABSENT" else "FULL", if (idx == 2) 0 else 16, id = "${projectId}_att_${seqCounter}", seq = seqCounter++))
        }
        // Seed exactly ONE H-01 duplicate attendance on d1 for Ali (older seq=0 vs winning seq=1)
        attendance.add(
            DomainAttendance(
                projectId = projectId,
                date = d1,
                userId = "${projectId}_m_ali",
                kind = "HALF",
                halfHours = 8,
                id = "${projectId}_att_dup_0",
                seq = 0L
            )
        )

        val receipts = listOf(
            DomainReceipt(projectId, "${projectId}_rec_1", d1, d7, 35_000_000L, "علی‌الحساب پروژه آزمایشی", true, nowMillis - 4000, nowMillis - 4000, receivedDate = d1, seq = 1L)
        )
        val expenses = listOf(
            DomainExpense(projectId, "${projectId}_exp_1", d1, "خرید مصالح کارگاه", "${projectId}_cat_1", "shared", 4_000_000L, true, nowMillis - 3500, nowMillis - 3500, seq = 1L),
            DomainExpense(projectId, "${projectId}_exp_2", d2, "کرایه حمل بار", "${projectId}_cat_2", "${projectId}_m_reza", 1_500_000L, true, nowMillis - 3400, nowMillis - 3400, seq = 2L)
        )
        val payouts = listOf(
            DomainPayout(projectId, "${projectId}_pay_1", d4, "${projectId}_w_mohammad", 3_000_000L, "پرداخت هفتگی محمد", true, nowMillis - 2500, nowMillis - 2500, payerId = "shared", payoutMode = "staff", method = "cash", seq = 1L),
            DomainPayout(projectId, "${projectId}_pay_2", d5, "${projectId}_w_saeed", 2_000_000L, "کارت‌به‌کارت سعید", true, nowMillis - 2400, nowMillis - 2400, payerId = "shared", payoutMode = "staff", method = "card", seq = 2L)
        )
        // Two masters (علی & رضا) receive large advances so they end negative (GF-06 shape), حسن stays positive
        val transfers = listOf(
            DomainTransfer(projectId, "${projectId}_trf_1", d3, null, "${projectId}_m_ali", 11_000_000L, "مساعده علی", "advance", true, nowMillis - 2300, nowMillis - 2300, seq = 1L),
            DomainTransfer(projectId, "${projectId}_trf_2", d4, null, "${projectId}_m_reza", 12_000_000L, "مساعده رضا", "advance", true, nowMillis - 2200, nowMillis - 2200, seq = 2L)
        )

        return ProjectAggregate(
            project = project,
            users = users,
            wages = wages,
            attendance = attendance,
            categories = categories,
            expenses = expenses,
            receipts = receipts,
            payouts = payouts,
            transfers = transfers,
            auditLog = listOf(
                DomainAuditEntry(
                    id = "aud_init_$projectId",
                    projectId = projectId,
                    entity = "project",
                    entityId = projectId,
                    action = "CREATE",
                    beforeJson = null,
                    afterJson = """{"name":"پروژه‌ی آزمایشی"}""",
                    at = nowMillis - 6000,
                    kind = "import",
                    opId = "init_$projectId",
                    actorId = "op_1",
                    actorName = "شریک ۱",
                    undoable = false
                )
            )
        )
    }

    data class BackupImportValidationResult(
        val valid: Boolean,
        val errors: List<String>,
        val projects: List<ProjectAggregate>
    )

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun JsonObject.str(key: String): String? {
        val el = this[key] ?: return null
        return if (el is JsonPrimitive && el !is kotlinx.serialization.json.JsonNull) el.content else null
    }

    private fun JsonObject.boolOr(key: String, default: Boolean): Boolean {
        val el = this[key] as? JsonPrimitive ?: return default
        el.booleanOrNull?.let { return it }
        return when (el.content.trim().lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> default
        }
    }

    private fun JsonObject.longOr(key: String, default: Long): Long {
        val el = this[key] as? JsonPrimitive ?: return default
        return el.longOrNull ?: default
    }

    private fun JsonObject.nullableLong(key: String): Long? {
        val el = this[key] as? JsonPrimitive ?: return null
        if (el is kotlinx.serialization.json.JsonNull) return null
        return el.longOrNull
    }

    private fun normalizeLegacyAmount(el: JsonElement?): Long {
        val prim = el as? JsonPrimitive ?: return 0L
        if (prim is kotlinx.serialization.json.JsonNull) return 0L
        val raw = prim.content
        val ratRounded = Rational.fromDecimalString(raw, Rational.ZERO).roundJs()
        val valBi = if (ratRounded != ExactMath.B0) ratRounded else BigInteger.valueOf(ExactMath.parseMoney(raw).amount)
        return valBi.min(ExactMath.MAX_MONEY_BI).max(ExactMath.B0).toLong()
    }

    private fun normalizeLegacyAttendance(pid: String, obj: JsonObject): DomainAttendance? {
        val date = JalaliCalendar.normalizeToGregIso(obj.str("date"))
        val userId = obj.str("userId")?.trim().orEmpty()
        if (date.isEmpty() || userId.isEmpty()) return null

        val kind = obj.str("kind")
        if (kind in listOf("FULL", "HALF", "ABSENT", "HOURS")) {
            val hh = obj.longOr("halfHours", 0L).toInt()
            return DomainAttendance(
                projectId = pid,
                date = date,
                userId = userId,
                kind = kind!!,
                halfHours = hh,
                id = obj.str("id").orEmpty(),
                note = obj.str("note"),
                seq = obj.longOr("seq", 0L)
            )
        }

        var valEl: JsonElement? = obj["value"] ?: obj["valueJson"]
        if (valEl is JsonPrimitive && valEl.isString) {
            val s = valEl.content.trim()
            if (s.startsWith("{")) {
                runCatching { valEl = jsonParser.parseToJsonElement(s) }
            }
        }
        val asPrim = valEl as? JsonPrimitive
        if (asPrim != null) {
            when (asPrim.content.trim()) {
                "1", "FULL" -> return DomainAttendance(pid, date, userId, "FULL", 16)
                "0.5", "HALF" -> return DomainAttendance(pid, date, userId, "HALF", 8)
                "0", "ABSENT" -> return DomainAttendance(pid, date, userId, "ABSENT", 0)
            }
        }
        if (valEl is JsonObject && valEl!!.jsonObject.containsKey("hours")) {
            val hStr = (valEl!!.jsonObject["hours"] as? JsonPrimitive)?.content ?: "8"
            val hRat = Rational.fromDecimalString(hStr, Rational.fromInt(8))
            val hh = hRat.mulInt(2L).roundJs().toInt()
            return DomainAttendance(pid, date, userId, "HOURS", hh)
        }
        return null
    }

    fun normalizeAndValidateBackupPayload(
        rawJson: String,
        nowMillis: Long = System.currentTimeMillis()
    ): BackupImportValidationResult {
        val rootEl = runCatching { jsonParser.parseToJsonElement(rawJson) }.getOrNull()
        val root = rootEl as? JsonObject ?: return BackupImportValidationResult(
            valid = false,
            errors = listOf("ساختار فایل پشتیبان نامعتبر است (JSON غیرمعتبر)."),
            projects = emptyList()
        )

        val rawProjects: List<JsonObject> = when {
            root["projects"] is JsonArray -> (root["projects"] as JsonArray).mapNotNull { it as? JsonObject }
            root["project"] is JsonObject -> listOf(root)
            root.str("id") != null && root["users"] is JsonArray -> listOf(root)
            else -> return BackupImportValidationResult(
                valid = false,
                errors = listOf("هیچ پروژه‌ای در فایل پشتیبان یافت نشد."),
                projects = emptyList()
            )
        }

        if (rawProjects.isEmpty() || rawProjects.size > DomainConstants.MAX_PROJECTS) {
            return BackupImportValidationResult(
                valid = false,
                errors = listOf("تعداد پروژه‌ها (${ExactMath.toFaDigits(rawProjects.size)}) خارج از محدوده مجاز (۱ تا ۱۰۰) است."),
                projects = emptyList()
            )
        }

        val errors = ArrayList<String>()
        val normalized = ArrayList<ProjectAggregate>(rawProjects.size)

        rawProjects.forEachIndexed { pIdx, item ->
            val pObj = (item["project"] as? JsonObject) ?: item
            val pid = (pObj.str("id") ?: "prj_imp_${pIdx + 1}").trim()
            if (!DomainConstants.isValidEntityId(pid)) {
                errors.add("پروژه #${ExactMath.toFaDigits(pIdx + 1)}: شناسه «$pid» نامعتبر است.")
                return@forEachIndexed
            }

            val nameRaw = (pObj.str("name") ?: pObj.str("title") ?: "پروژه بازیابی‌شده").trim()
            val legacySandbox = nameRaw.startsWith("__sandbox__")
            val cleanName = if (legacySandbox) {
                nameRaw.removePrefix("__sandbox__").trim().ifEmpty { "محیط تمرینی" }
            } else nameRaw

            val settings = (pObj["settings"] as? JsonObject) ?: pObj
            val project = DomainProject(
                id = pid,
                name = cleanName.take(80),
                createdAt = pObj.longOr("createdAt", nowMillis),
                isSandbox = pObj.boolOr("isSandbox", legacySandbox),
                rangeFrom = JalaliCalendar.normalizeToGregIso(settings.str("rangeFrom") ?: pObj.str("dateFrom")),
                rangeTo = JalaliCalendar.normalizeToGregIso(settings.str("rangeTo") ?: pObj.str("dateTo")),
                theme = settings.str("theme").let { if (it in listOf("system", "light", "dark")) it!! else "light" },
                overtimeFactor = Rational.fromDecimalString(settings.str("overtimeFactor") ?: "1", Rational.ONE).toDecimalString(4),
                absentPenalty = Rational.fromDecimalString(settings.str("absentPenalty") ?: "0.5", Rational.HALF).toDecimalString(4),
                profitBasis = if (settings.str("profitBasis") == "commitment") "commitment" else "cash",
                locked = settings.boolOr("locked", false),
                enableAttachments = settings.boolOr("enableAttachments", true),
                baseHalfHours = settings.longOr("baseHalfHours", 16L).toInt().coerceIn(8, 24),
                employer = pObj.str("employer"),
                status = if (pObj.str("status") == "archived") "archived" else "active",
                colorKey = pObj.longOr("colorKey", 0L).toInt().coerceIn(0, 7)
            )

            val rawUsers = (item["users"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val users = rawUsers.mapIndexed { uIdx, u ->
                val uid = (u.str("id") ?: "usr_${uIdx + 1}").trim()
                if (!DomainConstants.isValidEntityId(uid)) {
                    errors.add("پروژه «$cleanName» کاربر #${ExactMath.toFaDigits(uIdx + 1)}: شناسه نامعتبر.")
                }
                DomainUser(
                    projectId = pid,
                    id = uid,
                    name = (u.str("name") ?: "کاربر").take(60),
                    role = (u.str("role") ?: "").take(40),
                    type = u.str("type").let { if (it in listOf("master", "apprentice", "custom")) it!! else "apprentice" },
                    workFactor = Rational.fromDecimalString(u.str("workFactor") ?: "1", Rational.ONE).toDecimalString(4),
                    active = u.boolOr("active", true),
                    main = u.boolOr("main", false),
                    createdAt = u.longOr("createdAt", nowMillis),
                    deletedAt = u.nullableLong("deletedAt"),
                    phone = u.str("phone"),
                    notes = u.str("notes"),
                    defaultWage = u.nullableLong("defaultWage")
                )
            }

            val rawCats = (item["categories"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val categories = if (rawCats.isNotEmpty()) {
                rawCats.mapIndexed { cIdx, c ->
                    DomainCategory(
                        projectId = pid,
                        id = (c.str("id") ?: "cat_${cIdx + 1}").trim(),
                        name = (c.str("name") ?: "متفرقه").take(60),
                        sortOrder = c.longOr("sortOrder", cIdx.toLong()).toInt(),
                        deletedAt = c.nullableLong("deletedAt")
                    )
                }
            } else {
                DomainConstants.DEFAULT_CATEGORIES.mapIndexed { idx, cName ->
                    DomainCategory(pid, "cat_${idx + 1}", cName, sortOrder = idx)
                }
            }

            val rawWages = (item["wages"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val wages = rawWages.mapIndexed { wIdx, w ->
                val eff = JalaliCalendar.normalizeToGregIso(w.str("effectiveDate"))
                if (eff.isEmpty()) errors.add("پروژه «$cleanName» دستمزد #${ExactMath.toFaDigits(wIdx + 1)}: تاریخ نامعتبر.")
                DomainWage(
                    projectId = pid,
                    id = (w.str("id") ?: "wg_${wIdx + 1}").trim(),
                    userId = (w.str("userId") ?: "").trim(),
                    rate = normalizeLegacyAmount(w["rate"]),
                    effectiveDate = eff.ifEmpty { JalaliCalendar.todayGregIso() },
                    seq = w.longOr("seq", 0L),
                    voidedAt = w.nullableLong("voidedAt")
                )
            }

            val rawAtt = (item["attendance"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val attendance = ArrayList<DomainAttendance>(rawAtt.size)
            rawAtt.forEachIndexed { aIdx, a ->
                val norm = normalizeLegacyAttendance(pid, a)
                if (norm == null) {
                    errors.add("پروژه «$cleanName» حضور #${ExactMath.toFaDigits(aIdx + 1)}: مقدار یا تاریخ نامعتبر.")
                } else {
                    attendance.add(norm)
                }
            }

            val rawExp = (item["expenses"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val expenses = rawExp.mapIndexed { eIdx, e ->
                val dt = JalaliCalendar.normalizeToGregIso(e.str("date"))
                if (dt.isEmpty()) errors.add("پروژه «$cleanName» هزینه #${ExactMath.toFaDigits(eIdx + 1)}: تاریخ نامعتبر.")
                DomainExpense(
                    projectId = pid,
                    id = (e.str("id") ?: "exp_${eIdx + 1}").trim(),
                    date = dt.ifEmpty { JalaliCalendar.todayGregIso() },
                    description = (e.str("description") ?: "").take(500),
                    categoryId = e.str("categoryId")?.takeIf { it.isNotBlank() },
                    payerId = e.str("payerId") ?: "shared",
                    amount = normalizeLegacyAmount(e["amount"]),
                    active = e.boolOr("active", true),
                    createdAt = e.longOr("createdAt", nowMillis),
                    updatedAt = e.longOr("updatedAt", nowMillis),
                    voidedAt = e.nullableLong("voidedAt"),
                    attachmentId = e.str("attachmentId"),
                    seq = e.longOr("seq", 0L)
                )
            }

            val rawRec = (item["receipts"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val receipts = rawRec.mapIndexed { rIdx, r ->
                val df = JalaliCalendar.normalizeToGregIso(r.str("dateFrom") ?: r.str("date"))
                val dt = JalaliCalendar.normalizeToGregIso(r.str("dateTo") ?: r.str("dateFrom") ?: r.str("date"))
                val recDt = JalaliCalendar.normalizeToGregIso(r.str("receivedDate")).ifEmpty { df }
                if (df.isEmpty() || dt.isEmpty()) errors.add("پروژه «$cleanName» واریزی #${ExactMath.toFaDigits(rIdx + 1)}: تاریخ نامعتبر.")
                val today = JalaliCalendar.todayGregIso()
                DomainReceipt(
                    projectId = pid,
                    id = (r.str("id") ?: "rec_${rIdx + 1}").trim(),
                    dateFrom = df.ifEmpty { today },
                    dateTo = dt.ifEmpty { df.ifEmpty { today } },
                    amount = normalizeLegacyAmount(r["amount"]),
                    description = (r.str("description") ?: r.str("note") ?: "").take(500),
                    active = r.boolOr("active", true),
                    createdAt = r.longOr("createdAt", nowMillis),
                    updatedAt = r.longOr("updatedAt", nowMillis),
                    voidedAt = r.nullableLong("voidedAt"),
                    receivedDate = recDt.ifEmpty { df.ifEmpty { today } },
                    attachmentId = r.str("attachmentId"),
                    seq = r.longOr("seq", 0L)
                )
            }

            val rawPay = (item["payouts"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val payouts = rawPay.mapIndexed { payIdx, p ->
                val dt = JalaliCalendar.normalizeToGregIso(p.str("date"))
                if (dt.isEmpty()) errors.add("پروژه «$cleanName» پرداختی #${ExactMath.toFaDigits(payIdx + 1)}: تاریخ نامعتبر.")
                val method = p.str("method")?.takeIf { it in listOf("cash", "card", "transfer", "cheque") } ?: "cash"
                DomainPayout(
                    projectId = pid,
                    id = (p.str("id") ?: "pay_${payIdx + 1}").trim(),
                    date = dt.ifEmpty { JalaliCalendar.todayGregIso() },
                    userId = (p.str("userId") ?: "").trim(),
                    amount = normalizeLegacyAmount(p["amount"]),
                    description = (p.str("description") ?: p.str("note") ?: "").take(500),
                    active = p.boolOr("active", true),
                    createdAt = p.longOr("createdAt", nowMillis),
                    updatedAt = p.longOr("updatedAt", nowMillis),
                    voidedAt = p.nullableLong("voidedAt"),
                    payerId = p.str("payerId")?.ifBlank { "shared" } ?: "shared",
                    payoutMode = p.str("payoutMode")?.takeIf { it in listOf("staff", "master_share", "master_job") } ?: "staff",
                    method = method,
                    checkStatus = if (method == "cheque") (p.str("checkStatus")?.takeIf { it in listOf("pending", "cleared", "bounced") } ?: "pending") else null,
                    attachmentId = p.str("attachmentId"),
                    edgeId = p.str("edgeId"),
                    seq = p.longOr("seq", 0L)
                )
            }

            val rawTrf = (item["transfers"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val transfers = rawTrf.mapIndexed { tIdx, t ->
                val dt = JalaliCalendar.normalizeToGregIso(t.str("date"))
                DomainTransfer(
                    projectId = pid,
                    id = (t.str("id") ?: "trf_${tIdx + 1}").trim(),
                    date = dt.ifEmpty { JalaliCalendar.todayGregIso() },
                    fromId = t.str("fromId")?.takeIf { it.isNotBlank() },
                    toId = t.str("toId")?.takeIf { it.isNotBlank() },
                    amount = normalizeLegacyAmount(t["amount"]),
                    description = (t.str("description") ?: "").take(500),
                    kind = if (t.str("kind") == "advance") "advance" else "peer",
                    active = t.boolOr("active", true),
                    createdAt = t.longOr("createdAt", nowMillis),
                    updatedAt = t.longOr("updatedAt", nowMillis),
                    voidedAt = t.nullableLong("voidedAt"),
                    edgeId = t.str("edgeId"),
                    seq = t.longOr("seq", 0L)
                )
            }

            val rawAdj = (item["adjustments"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val adjustments = rawAdj.mapIndexed { aIdx, adj ->
                val dt = JalaliCalendar.normalizeToGregIso(adj.str("date"))
                val k = adj.str("kind") ?: "bonus"
                DomainAdjustment(
                    projectId = pid,
                    id = (adj.str("id") ?: "adj_${aIdx + 1}").trim(),
                    date = dt.ifEmpty { JalaliCalendar.todayGregIso() },
                    userId = (adj.str("userId") ?: "").trim(),
                    kind = if (k in listOf("bonus", "penalty", "assistance", "settle")) k else "bonus",
                    amount = normalizeLegacyAmount(adj["amount"]),
                    description = (adj.str("description") ?: "").take(500),
                    active = adj.boolOr("active", true),
                    createdAt = adj.longOr("createdAt", nowMillis),
                    updatedAt = adj.longOr("updatedAt", nowMillis),
                    voidedAt = adj.nullableLong("voidedAt"),
                    edgeId = adj.str("edgeId"),
                    seq = adj.longOr("seq", 0L)
                )
            }

            val rawAudit = (item["auditLog"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val auditLog = rawAudit.mapNotNull { a ->
                val id = a.str("id") ?: return@mapNotNull null
                DomainAuditEntry(
                    id = id,
                    projectId = a.str("projectId") ?: pid,
                    entity = a.str("entity") ?: "unknown",
                    entityId = a.str("entityId") ?: "",
                    action = a.str("action") ?: "CREATE",
                    beforeJson = a.str("beforeJson"),
                    afterJson = a.str("afterJson"),
                    at = a.longOr("at", nowMillis),
                    kind = a.str("kind").orEmpty(),
                    opId = a.str("opId").orEmpty(),
                    actorId = a.str("actorId").orEmpty(),
                    actorName = a.str("actorName").orEmpty()
                )
            }

            val rawAttachments = (item["attachments"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val attachments = rawAttachments.mapNotNull { att ->
                val id = att.str("id") ?: return@mapNotNull null
                DomainAttachment(
                    id = id,
                    projectId = att.str("projectId") ?: pid,
                    ownerType = att.str("ownerType") ?: "expense",
                    ownerId = att.str("ownerId") ?: "",
                    relativePath = att.str("relativePath") ?: "",
                    sha256 = att.str("sha256") ?: "",
                    mime = att.str("mime") ?: "image/jpeg",
                    size = att.longOr("size", 0L),
                    createdAt = att.longOr("createdAt", nowMillis),
                    width = att.longOr("width", 0L).toInt(),
                    height = att.longOr("height", 0L).toInt()
                )
            }

            val rawPeriods = (item["periods"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val periods = rawPeriods.mapNotNull { per ->
                val perId = per.str("id") ?: return@mapNotNull null
                val snap = (per["paramsSnapshot"] as? JsonObject)?.let {
                    runCatching { jsonParser.decodeFromString<ParamsSnapshot>(it.toString()) }.getOrNull()
                }
                DomainPeriod(
                    id = perId,
                    projectId = per.str("projectId") ?: pid,
                    rangeFrom = JalaliCalendar.normalizeToGregIso(per.str("rangeFrom")),
                    rangeTo = JalaliCalendar.normalizeToGregIso(per.str("rangeTo")),
                    status = per.str("status")?.takeIf { it in listOf("open", "settled", "locked") } ?: "open",
                    paramsSnapshot = snap,
                    settledAt = per.nullableLong("settledAt"),
                    lockedAt = per.nullableLong("lockedAt"),
                    lockedBy = per.str("lockedBy"),
                    seq = per.longOr("seq", 0L),
                    createdAt = per.longOr("createdAt", nowMillis),
                    updatedAt = per.longOr("updatedAt", nowMillis),
                    createdBy = per.str("createdBy").orEmpty()
                )
            }

            val rawPlans = (item["plans"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val plans = rawPlans.mapNotNull { pl ->
                val plId = pl.str("id") ?: return@mapNotNull null
                val snap = (pl["paramsSnapshot"] as? JsonObject)?.let {
                    runCatching { jsonParser.decodeFromString<ParamsSnapshot>(it.toString()) }.getOrNull()
                } ?: ParamsSnapshot()
                val edges = (pl["edges"] as? JsonArray)?.let {
                    runCatching { jsonParser.decodeFromString<List<DomainSettlementEdge>>(it.toString()) }.getOrElse { emptyList() }
                } ?: emptyList()
                DomainSettlementPlan(
                    id = plId,
                    projectId = pl.str("projectId") ?: pid,
                    periodId = pl.str("periodId") ?: "",
                    method = if (pl.str("method") == "fund") "fund" else "peer",
                    paramsSnapshot = snap,
                    basisFingerprint = pl.str("basisFingerprint").orEmpty(),
                    edges = edges,
                    supersededBy = pl.str("supersededBy"),
                    seq = pl.longOr("seq", 0L),
                    createdAt = pl.longOr("createdAt", nowMillis),
                    updatedAt = pl.longOr("updatedAt", nowMillis),
                    createdBy = pl.str("createdBy").orEmpty()
                )
            }

            normalized.add(
                ProjectAggregate(
                    project = project,
                    users = users,
                    wages = wages,
                    attendance = attendance,
                    categories = categories,
                    expenses = expenses,
                    receipts = receipts,
                    payouts = payouts,
                    transfers = transfers,
                    adjustments = adjustments,
                    auditLog = auditLog,
                    attachments = attachments,
                    periods = periods,
                    plans = plans
                )
            )
        }

        return BackupImportValidationResult(
            valid = errors.isEmpty() && normalized.isNotEmpty(),
            errors = errors,
            projects = normalized
        )
    }
}
