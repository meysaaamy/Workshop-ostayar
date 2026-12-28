package com.workshop.ledger.domain

import java.math.BigInteger
import kotlin.math.abs

/**
 * Pure Stayar v2 Unified 20-Rule Health Engine (H-01..H-19), Pure Cleanup Planner,
 * Basis Fingerprint & Settlement Planner (Fund / Peer P2P + Edge generation).
 * ZERO IEEE-754 floating-point types anywhere.
 */
object StayarHealthAndSettlement {

    data class HealthIssue(
        val issueKey: String,
        val ruleId: String,
        val title: String,
        val detail: String,
        val affectedTable: String,
        val recordIds: List<String>
    )

    data class HealthReportV2(
        val totalChecks: Int,
        val redCount: Int,
        val amberCount: Int,
        val greenCount: Int,
        val badgeCount: Int, // red + amber (U12)
        val hasBlockingErrors: Boolean,
        val rules: List<StayarEngine.HealthRuleResult>,
        val issues: List<HealthIssue>
    ) {
        fun toSanityCheckReport(): StayarEngine.SanityCheckReport = StayarEngine.SanityCheckReport(
            totalChecks = totalChecks,
            warnCount = amberCount,
            errorCount = redCount,
            infoCount = greenCount,
            rules = rules
        )
    }

    /**
     * Unified 20-rule health table (H-01..H-19; H-07 split into H-07R red + H-07A amber).
     */
    fun sanityCheckV2(
        agg: ProjectAggregate,
        params: ParamsSnapshot = StayarEngine.makeParamsSnapshot(agg.project, agg.users),
        range: DateRangeFilter = DateRangeFilter(agg.project.rangeFrom, agg.project.rangeTo),
        todayIso: String = JalaliCalendar.todayGregIso(),
        missingAttachmentIds: Set<String> = emptySet(),
        computed: StayarEngine.ComputeResult? = null,
        preResolved: StayarEngine.ResolvedAttendance? = null
    ): HealthReportV2 {
        val resolvedAtt = preResolved?.takeIf { !it.isRangeFiltered }
            ?: StayarEngine.resolveAttendance(
                attendance = agg.attendance,
                range = range,
                personOrder = StayarEngine.personOrder(params),
                filterRange = false
            )
        val r = computed ?: StayarEngine.computeV2(
            agg = agg,
            overrideRange = range,
            paramsSnapshot = params,
            todayIsoOverride = todayIso,
            withTrace = false,
            preResolved = resolvedAtt
        )
        val allUsersById = agg.users.associateBy { it.id }
        val allCatsById = agg.categories.associateBy { it.id }
        val todayValid = JalaliCalendar.isValidGregIso(todayIso)
        val projRangeFrom = agg.project.rangeFrom
        val projRangeTo = agg.project.rangeTo
        fun userName(uid: String): String = allUsersById[uid]?.name ?: uid
        fun isValidAttKind(kind: String, halfHours: Int): Boolean = when (kind) {
            "FULL", "HALF", "ABSENT" -> true
            "HOURS" -> halfHours in 1..DomainConstants.MAX_HALF_HOURS
            else -> false
        }

        val rules = ArrayList<StayarEngine.HealthRuleResult>(20)
        val issues = ArrayList<HealthIssue>()

        fun addRule(
            ruleId: String,
            legacyId: String,
            number: Int,
            title: String,
            sevLevel: String, // "red" | "amber" | "green"
            targetNav: String,
            unit: String,
            fixMode: String,
            affectedTable: String,
            ruleIssues: List<HealthIssue>
        ) {
            val isTriggered = ruleIssues.isNotEmpty()
            val mappedSeverity = when {
                !isTriggered -> "ok"
                sevLevel == "red" -> "error"
                sevLevel == "amber" -> "warn"
                else -> "info"
            }
            val count = ruleIssues.size
            val msg = if (!isTriggered) "سالم است" else "${ExactMath.toFaDigits(count)} مورد شناسایی شد"
            val recIds = ruleIssues.flatMap { it.recordIds }.distinct()
            issues.addAll(ruleIssues)
            rules.add(
                StayarEngine.HealthRuleResult(
                    id = legacyId,
                    number = number,
                    title = title,
                    severity = mappedSeverity,
                    message = msg,
                    details = ruleIssues.take(8).map { it.detail },
                    targetNav = targetNav,
                    canCleanOrphans = fixMode == "auto" && isTriggered,
                    orphanCount = count,
                    code = ruleId,
                    unit = unit,
                    fixMode = fixMode,
                    affectedRecordIds = recIds,
                    affectedTable = affectedTable,
                    issueKey = if (isTriggered) "$ruleId:${recIds.joinToString(",")}" else ""
                )
            )
        }

        // Issue accumulators populated in a single pass per table
        val h02Issues = ArrayList<HealthIssue>()
        val h03Issues = ArrayList<HealthIssue>()
        val h04Issues = ArrayList<HealthIssue>()
        val h05AttIssues = ArrayList<HealthIssue>()
        val h05WageIssues = ArrayList<HealthIssue>()
        val h05PayoutIssues = ArrayList<HealthIssue>()
        val h05AdjIssues = ArrayList<HealthIssue>()
        val h05ExpIssues = ArrayList<HealthIssue>()
        val h05TrfIssues = ArrayList<HealthIssue>()
        val h06Issues = ArrayList<HealthIssue>()
        val h08TxIssues = ArrayList<HealthIssue>()
        val h08WageIssues = ArrayList<HealthIssue>()
        val h09Issues = ArrayList<HealthIssue>()
        val h10Issues = ArrayList<HealthIssue>()
        val h11Issues = ArrayList<HealthIssue>()
        val h12Issues = ArrayList<HealthIssue>()
        val h13Issues = ArrayList<HealthIssue>()
        val h14Issues = ArrayList<HealthIssue>()
        val h17Issues = ArrayList<HealthIssue>()
        val h18Issues = ArrayList<HealthIssue>()
        val minWageDateByUser = HashMap<String, String>()

        // Single pass: attendance (H-02, H-03, H-04, H-05, H-10, H-17, H-18)
        for (att in agg.attendance) {
            if (att.voidedAt != null) continue
            val validDate = JalaliCalendar.isValidGregIso(att.date)
            val userExists = allUsersById.containsKey(att.userId)
            fun ridNoSeq() = att.id.ifBlank { "${att.userId}|${att.date}" }
            fun ridWithSeq() = att.id.ifBlank { "${att.userId}|${att.date}|${att.seq}" }

            if (!isValidAttKind(att.kind, att.halfHours)) {
                val rid = ridWithSeq()
                h02Issues.add(
                    HealthIssue(
                        "H-02:$rid", "H-02", DomainStrings.H02_TITLE,
                        "${userName(att.userId)} (${JalaliCalendar.formatJalali(att.date)})", "attendance", listOf(rid)
                    )
                )
            }
            if (att.projectId.isBlank()) {
                val rid = ridNoSeq()
                h03Issues.add(HealthIssue("H-03:$rid", "H-03", DomainStrings.H03_TITLE, "حضور ${att.userId}", "attendance", listOf(rid)))
            }
            if (!validDate) {
                val rid = ridNoSeq()
                h04Issues.add(HealthIssue("H-04:$rid", "H-04", DomainStrings.H04_TITLE, "حضور ${att.userId}", "attendance", listOf(rid)))
            }
            if (!userExists) {
                val rid = ridNoSeq()
                h05AttIssues.add(HealthIssue("H-05:$rid", "H-05", DomainStrings.H05_TITLE, "حضور با شخص ناموجود (${att.userId})", "attendance", listOf(rid)))
            }
            if (todayValid && validDate && att.date > todayIso) {
                val rid = ridNoSeq()
                h10Issues.add(HealthIssue("H-10:$rid", "H-10", DomainStrings.H10_TITLE, "حضور ${JalaliCalendar.formatJalali(att.date)}", "attendance", listOf(rid)))
            }
            if (params.users[att.userId]?.active == false) {
                val rid = ridWithSeq()
                h17Issues.add(HealthIssue("H-17:$rid", "H-17", DomainStrings.H17_TITLE, "${userName(att.userId)} (${JalaliCalendar.formatJalali(att.date)})", "attendance", listOf(rid)))
            }
            if (validDate && ((projRangeFrom.isNotBlank() && att.date < projRangeFrom) || (projRangeTo.isNotBlank() && att.date > projRangeTo))) {
                val rid = ridWithSeq()
                h18Issues.add(HealthIssue("H-18:$rid", "H-18", DomainStrings.H18_TITLE, "${userName(att.userId)} (${JalaliCalendar.formatJalali(att.date)})", "attendance", listOf(rid)))
            }
        }

        // Single pass: wages (H-03, H-04, H-05, H-07 min effectiveDate, H-08)
        for (w in agg.wages) {
            if (w.voidedAt != null) continue
            val prevMinWage = minWageDateByUser[w.userId]
            if (prevMinWage == null || w.effectiveDate < prevMinWage) {
                minWageDateByUser[w.userId] = w.effectiveDate
            }
            if (w.projectId.isBlank()) {
                h03Issues.add(HealthIssue("H-03:${w.id}", "H-03", DomainStrings.H03_TITLE, "نرخ ${w.userId}", "wages", listOf(w.id)))
            }
            if (!JalaliCalendar.isValidGregIso(w.effectiveDate)) {
                h04Issues.add(HealthIssue("H-04:${w.id}", "H-04", DomainStrings.H04_TITLE, "نرخ ${w.userId}", "wages", listOf(w.id)))
            }
            if (!allUsersById.containsKey(w.userId)) {
                h05WageIssues.add(HealthIssue("H-05:${w.id}", "H-05", DomainStrings.H05_TITLE, "نرخ دستمزد با شخص ناموجود", "wages", listOf(w.id)))
            }
            if (w.rate !in 0L..ExactMath.MAX_MONEY) {
                h08WageIssues.add(HealthIssue("H-08:${w.id}", "H-08", DomainStrings.H08_TITLE, "نرخ ${w.id}", "wages", listOf(w.id)))
            }
        }

        // Single pass: expenses (H-03, H-04, H-05, H-06, H-08, H-10, H-11, H-14)
        for (e in agg.expenses) {
            if (e.voidedAt != null || !e.active) continue
            val validDate = JalaliCalendar.isValidGregIso(e.date)
            if (e.projectId.isBlank()) {
                h03Issues.add(HealthIssue("H-03:${e.id}", "H-03", DomainStrings.H03_TITLE, "خرج ${e.description}", "expenses", listOf(e.id)))
            }
            if (!validDate) {
                h04Issues.add(HealthIssue("H-04:${e.id}", "H-04", DomainStrings.H04_TITLE, "خرج ${e.description.ifBlank { e.id }}", "expenses", listOf(e.id)))
            }
            val badPayer = e.payerId != DomainConstants.SHARED && !allUsersById.containsKey(e.payerId)
            val catMissingOrDeleted = !e.categoryId.isNullOrBlank()
            val cat = if (catMissingOrDeleted) allCatsById[e.categoryId] else null
            val badCat = catMissingOrDeleted && cat == null
            if (badPayer || badCat) {
                h05ExpIssues.add(HealthIssue("H-05:${e.id}", "H-05", DomainStrings.H05_TITLE, "خرج با ارجاع ناموجود (${e.description.ifBlank { e.id }})", "expenses", listOf(e.id)))
            }
            if (e.categoryId.isNullOrBlank()) {
                h06Issues.add(HealthIssue("H-06:${e.id}", "H-06", DomainStrings.H06_TITLE, e.description.ifBlank { JalaliCalendar.formatJalali(e.date) }, "expenses", listOf(e.id)))
            }
            if (e.amount !in 1L..ExactMath.MAX_MONEY) {
                h08TxIssues.add(HealthIssue("H-08:${e.id}", "H-08", DomainStrings.H08_TITLE, "خرج ${e.id}", "expenses", listOf(e.id)))
            }
            if (todayValid && validDate && e.date > todayIso) {
                h10Issues.add(HealthIssue("H-10:${e.id}", "H-10", DomainStrings.H10_TITLE, "خرج ${JalaliCalendar.formatJalali(e.date)}", "expenses", listOf(e.id)))
            }
            if (cat?.deletedAt != null) {
                h11Issues.add(HealthIssue("H-11:${e.id}", "H-11", DomainStrings.H11_TITLE, e.description.ifBlank { e.id }, "expenses", listOf(e.id)))
            }
            if (!e.attachmentId.isNullOrBlank() && e.attachmentId in missingAttachmentIds) {
                h14Issues.add(HealthIssue("H-14:${e.id}", "H-14", DomainStrings.H14_TITLE, "پیوست هزینه ${e.description.ifBlank { e.id }}", "expenses", listOf(e.id)))
            }
        }

        // Single pass: receipts (H-03, H-04, H-08, H-10, H-14)
        for (rec in agg.receipts) {
            if (rec.voidedAt != null || !rec.active) continue
            val recDate = rec.receivedDate.ifBlank { rec.dateFrom }
            val recDateValid = JalaliCalendar.isValidGregIso(recDate)
            if (rec.projectId.isBlank()) {
                h03Issues.add(HealthIssue("H-03:${rec.id}", "H-03", DomainStrings.H03_TITLE, "دریافتی ${rec.description}", "receipts", listOf(rec.id)))
            }
            if (!JalaliCalendar.isValidGregIso(rec.dateFrom) || !JalaliCalendar.isValidGregIso(rec.dateTo) ||
                rec.dateFrom > rec.dateTo || !recDateValid
            ) {
                h04Issues.add(HealthIssue("H-04:${rec.id}", "H-04", DomainStrings.H04_TITLE, "دریافتی ${rec.description.ifBlank { rec.id }}", "receipts", listOf(rec.id)))
            }
            if (rec.amount !in 1L..ExactMath.MAX_MONEY) {
                h08TxIssues.add(HealthIssue("H-08:${rec.id}", "H-08", DomainStrings.H08_TITLE, "دریافتی ${rec.id}", "receipts", listOf(rec.id)))
            }
            if (todayValid && recDateValid && recDate > todayIso) {
                h10Issues.add(HealthIssue("H-10:${rec.id}", "H-10", DomainStrings.H10_TITLE, "دریافتی ${JalaliCalendar.formatJalali(recDate)}", "receipts", listOf(rec.id)))
            }
            if (!rec.attachmentId.isNullOrBlank() && rec.attachmentId in missingAttachmentIds) {
                h14Issues.add(HealthIssue("H-14:${rec.id}", "H-14", DomainStrings.H14_TITLE, "پیوست دریافتی ${rec.description.ifBlank { rec.id }}", "receipts", listOf(rec.id)))
            }
        }

        // Single pass: payouts (H-03, H-04, H-05, H-08, H-10, H-12, H-13, H-14)
        for (p in agg.payouts) {
            if (p.voidedAt != null || !p.active) continue
            val validDate = JalaliCalendar.isValidGregIso(p.date)
            if (p.projectId.isBlank()) {
                h03Issues.add(HealthIssue("H-03:${p.id}", "H-03", DomainStrings.H03_TITLE, "پرداختی ${p.userId}", "payouts", listOf(p.id)))
            }
            if (!validDate) {
                h04Issues.add(HealthIssue("H-04:${p.id}", "H-04", DomainStrings.H04_TITLE, "پرداختی ${p.id}", "payouts", listOf(p.id)))
            }
            val badUser = !allUsersById.containsKey(p.userId)
            val badPayer = p.payerId != DomainConstants.SHARED && p.payerId != DomainConstants.FUND && !allUsersById.containsKey(p.payerId)
            if (badUser || badPayer) {
                h05PayoutIssues.add(HealthIssue("H-05:${p.id}", "H-05", DomainStrings.H05_TITLE, "پرداختی با ارجاع ناموجود", "payouts", listOf(p.id)))
            }
            if (p.amount !in 1L..ExactMath.MAX_MONEY) {
                h08TxIssues.add(HealthIssue("H-08:${p.id}", "H-08", DomainStrings.H08_TITLE, "پرداختی ${p.id}", "payouts", listOf(p.id)))
            }
            if (todayValid && validDate && p.date > todayIso) {
                h10Issues.add(HealthIssue("H-10:${p.id}", "H-10", DomainStrings.H10_TITLE, "پرداختی ${JalaliCalendar.formatJalali(p.date)}", "payouts", listOf(p.id)))
            }
            if (p.method == "cheque" && (p.checkStatus == "pending" || p.checkStatus == "bounced")) {
                val statusLabel = DomainStrings.CHECK_STATUS_LABEL[p.checkStatus] ?: "در انتظار"
                h12Issues.add(HealthIssue("H-12:${p.id}", "H-12", DomainStrings.H12_TITLE, "${userName(p.userId)} — $statusLabel", "payouts", listOf(p.id)))
            }
            if (p.payoutMode == "staff" && params.users[p.userId]?.type == "master") {
                h13Issues.add(HealthIssue("H-13:${p.id}", "H-13", DomainStrings.H13_TITLE, "${userName(p.userId)} (${ExactMath.formatMoneyFa(p.amount)} تومان)", "payouts", listOf(p.id)))
            }
            if (!p.attachmentId.isNullOrBlank() && p.attachmentId in missingAttachmentIds) {
                h14Issues.add(HealthIssue("H-14:${p.id}", "H-14", DomainStrings.H14_TITLE, "پیوست پرداختی ${p.id}", "payouts", listOf(p.id)))
            }
        }

        // Single pass: transfers (H-03, H-04, H-05, H-08, H-10)
        for (t in agg.transfers) {
            if (t.voidedAt != null || !t.active) continue
            val validDate = JalaliCalendar.isValidGregIso(t.date)
            if (t.projectId.isBlank()) {
                h03Issues.add(HealthIssue("H-03:${t.id}", "H-03", DomainStrings.H03_TITLE, "انتقال ${t.description}", "transfers", listOf(t.id)))
            }
            if (!validDate) {
                h04Issues.add(HealthIssue("H-04:${t.id}", "H-04", DomainStrings.H04_TITLE, "انتقال ${t.id}", "transfers", listOf(t.id)))
            }
            val badFrom = !t.fromId.isNullOrBlank() && !allUsersById.containsKey(t.fromId)
            val badTo = !t.toId.isNullOrBlank() && !allUsersById.containsKey(t.toId)
            if (badFrom || badTo) {
                h05TrfIssues.add(HealthIssue("H-05:${t.id}", "H-05", DomainStrings.H05_TITLE, "انتقال با شخص ناموجود", "transfers", listOf(t.id)))
            }
            if (t.amount !in 1L..ExactMath.MAX_MONEY) {
                h08TxIssues.add(HealthIssue("H-08:${t.id}", "H-08", DomainStrings.H08_TITLE, "انتقال ${t.id}", "transfers", listOf(t.id)))
            }
            if (todayValid && validDate && t.date > todayIso) {
                h10Issues.add(HealthIssue("H-10:${t.id}", "H-10", DomainStrings.H10_TITLE, "انتقال ${JalaliCalendar.formatJalali(t.date)}", "transfers", listOf(t.id)))
            }
        }

        // Single pass: adjustments (H-03, H-04, H-05, H-08, H-09, H-10)
        for (a in agg.adjustments) {
            if (a.voidedAt != null || !a.active) continue
            val validDate = JalaliCalendar.isValidGregIso(a.date)
            if (a.projectId.isBlank()) {
                h03Issues.add(HealthIssue("H-03:${a.id}", "H-03", DomainStrings.H03_TITLE, "تعدیل ${a.userId}", "adjustments", listOf(a.id)))
            }
            if (!validDate) {
                h04Issues.add(HealthIssue("H-04:${a.id}", "H-04", DomainStrings.H04_TITLE, "تعدیل ${a.id}", "adjustments", listOf(a.id)))
            }
            if (!allUsersById.containsKey(a.userId)) {
                h05AdjIssues.add(HealthIssue("H-05:${a.id}", "H-05", DomainStrings.H05_TITLE, "تعدیل با شخص ناموجود", "adjustments", listOf(a.id)))
            }
            if (a.amount !in 1L..ExactMath.MAX_MONEY) {
                h08TxIssues.add(HealthIssue("H-08:${a.id}", "H-08", DomainStrings.H08_TITLE, "تعدیل ${a.id}", "adjustments", listOf(a.id)))
            }
            if (a.kind != "settle" && a.description.trim().isEmpty()) {
                val uName = allUsersById[a.userId]?.name ?: a.userId
                h09Issues.add(HealthIssue("H-09:${a.id}", "H-09", DomainStrings.H09_TITLE, "$uName (${JalaliCalendar.formatJalali(a.date)})", "adjustments", listOf(a.id)))
            }
            if (todayValid && validDate && a.date > todayIso) {
                h10Issues.add(HealthIssue("H-10:${a.id}", "H-10", DomainStrings.H10_TITLE, "تعدیل ${JalaliCalendar.formatJalali(a.date)}", "adjustments", listOf(a.id)))
            }
        }

        // H-01: Duplicate Att (red, group, auto) — reuses preResolved/single resolvedAtt
        val h01Issues = resolvedAtt.duplicateGroups.map { grp ->
            val uName = allUsersById[grp.last().userId]?.name ?: grp.last().userId
            val ids = grp.map { it.id.ifBlank { "${it.userId}|${it.date}|${it.seq}" } }
            HealthIssue(
                issueKey = "H-01:${ids.joinToString(",")}",
                ruleId = "H-01",
                title = DomainStrings.H01_TITLE,
                detail = "$uName — ${JalaliCalendar.formatJalali(grp.last().date)} (${ExactMath.toFaDigits(grp.size)} رکورد)",
                affectedTable = "attendance",
                recordIds = ids
            )
        }
        addRule("H-01", "duplicate_attendance", 1, DomainStrings.H01_TITLE, "red", "attendance", "group", "auto", "attendance", h01Issues)

        // H-02: Invalid hours/kind in Att (red, record, edit)
        addRule("H-02", "valid_attendance", 2, DomainStrings.H02_TITLE, "red", "attendance", "record", "edit", "attendance", h02Issues)

        // H-03: Missing projectId (red, record, auto)
        addRule("H-03", "missing_project_record", 3, DomainStrings.H03_TITLE, "red", "projects", "record", "auto", "mixed", h03Issues)

        // H-04: Invalid ISO date or inverted Rec dates (red, record, edit)
        addRule("H-04", "invalid_dates", 4, DomainStrings.H04_TITLE, "red", "receipts", "record", "edit", "mixed", h04Issues)

        // H-05: Missing user/category reference (amber, record, auto)
        val h05Issues = ArrayList<HealthIssue>(
            h05AttIssues.size + h05WageIssues.size + h05PayoutIssues.size +
                h05AdjIssues.size + h05ExpIssues.size + h05TrfIssues.size
        ).apply {
            addAll(h05AttIssues)
            addAll(h05WageIssues)
            addAll(h05PayoutIssues)
            addAll(h05AdjIssues)
            addAll(h05ExpIssues)
            addAll(h05TrfIssues)
        }
        addRule("H-05", "orphan_records", 5, DomainStrings.H05_TITLE, "amber", "health", "record", "auto", "mixed", h05Issues)

        // H-06: Expense without category (amber, record, edit)
        addRule("H-06", "uncategorized_expenses", 6, DomainStrings.H06_TITLE, "amber", "expenses", "record", "edit", "expenses", h06Issues)

        // H-07R & H-07A: Missing wage for W with attendance in scope (reuses resolvedAtt — zero list allocations)
        val minAttDateByUser = HashMap<String, String>()
        for (att in resolvedAtt.resolved) {
            if (StayarEngine.isDateInRange(att.date, range)) {
                val prev = minAttDateByUser[att.userId]
                if (prev == null || att.date < prev) {
                    minAttDateByUser[att.userId] = att.date
                }
            }
        }
        val h07RIssues = ArrayList<HealthIssue>()
        val h07AIssues = ArrayList<HealthIssue>()
        for ((uid, fUser) in params.users) {
            if (fUser.type == "master") continue
            val minAttDate = minAttDateByUser[uid] ?: continue
            val minWageDate = minWageDateByUser[uid]
            val uName = allUsersById[uid]?.name ?: fUser.name.ifBlank { uid }
            if (minWageDate == null) {
                h07RIssues.add(HealthIssue("H-07R:$uid", "H-07R", DomainStrings.H07_TITLE, "برای «$uName» هیچ نرخ دستمزدی ثبت نشده است", "wages", listOf(uid)))
            } else if (minWageDate > minAttDate) {
                h07AIssues.add(HealthIssue("H-07A:$uid", "H-07A", DomainStrings.H07_TITLE, "نخستین نرخ «$uName» از ${JalaliCalendar.formatJalali(minWageDate)} بعد از اولین حضور (${JalaliCalendar.formatJalali(minAttDate)}) است", "wages", listOf(uid)))
            }
        }
        addRule("H-07R", "staff_wage_exists", 7, DomainStrings.H07_TITLE, "red", "wages", "person", "edit", "wages", h07RIssues)
        addRule("H-07A", "staff_wage_backdated", 8, DomainStrings.H07_TITLE, "amber", "wages", "person", "edit", "wages", h07AIssues)

        // H-08: Invalid amounts (red, record, edit)
        val h08Issues = ArrayList<HealthIssue>(h08TxIssues.size + h08WageIssues.size).apply {
            addAll(h08TxIssues)
            addAll(h08WageIssues)
        }
        addRule("H-08", "valid_tx_amounts_dates", 9, DomainStrings.H08_TITLE, "red", "expenses", "record", "edit", "mixed", h08Issues)

        // H-09: Adjustment without reason (amber, record, edit)
        addRule("H-09", "adj_missing_reason", 10, DomainStrings.H09_TITLE, "amber", "adjustments", "record", "edit", "adjustments", h09Issues)

        // H-10: Future event dates (amber, record, edit)
        addRule("H-10", "future_dates", 11, DomainStrings.H10_TITLE, "amber", "today", "record", "edit", "mixed", h10Issues)

        // H-11: Soft-deleted category on Expense (green, record, edit)
        addRule("H-11", "deleted_category_expense", 12, DomainStrings.H11_TITLE, "green", "expenses", "record", "edit", "expenses", h11Issues)

        // H-12: Uncleared cheque Payout (green, record, view)
        addRule("H-12", "uncleared_cheques", 13, DomainStrings.H12_TITLE, "green", "payouts", "record", "view", "payouts", h12Issues)

        // H-13: Legacy staff-mode payout to a master (amber, record, auto: void | to-advance)
        addRule("H-13", "no_master_payout", 14, DomainStrings.H13_TITLE, "amber", "payouts", "record", "auto", "payouts", h13Issues)

        // H-14: Missing attachment blob (green, record, auto)
        addRule("H-14", "missing_attachments", 15, DomainStrings.H14_TITLE, "green", "health", "record", "auto", "mixed", h14Issues)

        // H-15: No active master in params.users (red, project, view)
        val activeMasterCount = params.users.values.count { it.type == "master" && it.active }
        val h15Issues = if (activeMasterCount == 0) {
            listOf(HealthIssue("H-15:${agg.project.id}", "H-15", DomainStrings.H15_TITLE, "هیچ اوستای فعالی تعریف نشده است", "users", listOf(agg.project.id)))
        } else emptyList()
        addRule("H-15", "active_master", 16, DomainStrings.H15_TITLE, "red", "users", "project", "view", "users", h15Issues)

        // H-16: Distributable profit without active master work (red, project, view)
        val h16Issues = if (r.totalWorkFinal.isZero() && r.profit != 0L) {
            listOf(HealthIssue("H-16:${agg.project.id}", "H-16", DomainStrings.H16_TITLE, DomainStrings.ERR_NO_WORK, "attendance", listOf(agg.project.id)))
        } else emptyList()
        addRule("H-16", "profit_without_master_work", 17, DomainStrings.H16_TITLE, "red", "attendance", "project", "view", "attendance", h16Issues)

        // H-17: Attendance for inactive user (amber, record, edit)
        addRule("H-17", "inactive_user_att", 18, DomainStrings.H17_TITLE, "amber", "users", "record", "edit", "attendance", h17Issues)

        // H-18: Attendance outside non-blank project dateFrom..dateTo (amber, record, edit)
        addRule("H-18", "att_outside_project_range", 19, DomainStrings.H18_TITLE, "amber", "attendance", "record", "edit", "attendance", h18Issues)

        // H-19: Staff overpayment (amber, person, view)
        val h19Issues = r.staff
            .filter { it.overpaid > 0L }
            .map { HealthIssue("H-19:${it.user.id}", "H-19", DomainStrings.H19_TITLE, "${it.user.name} (+${ExactMath.formatMoneyFa(it.overpaid)} تومان)", "payouts", listOf(it.user.id)) }
        addRule("H-19", "staff_overpayment", 20, DomainStrings.H19_TITLE, "amber", "payouts", "person", "view", "payouts", h19Issues)

        val redCount = rules.count { it.severity == "error" }
        val amberCount = rules.count { it.severity == "warn" }
        val greenCount = rules.count { it.severity == "info" }
        return HealthReportV2(
            totalChecks = rules.size,
            redCount = redCount,
            amberCount = amberCount,
            greenCount = greenCount,
            badgeCount = redCount + amberCount,
            hasBlockingErrors = redCount > 0,
            rules = rules,
            issues = issues
        )
    }

    // ==================== Pure Cleanup Planner (§8) ====================

    sealed class CleanupOp {
        data class VoidRecord(val table: String, val recordId: String, val reason: String) : CleanupOp()
        data class ClearExpensePayer(val expenseId: String) : CleanupOp()
        data class ClearExpenseCategory(val expenseId: String) : CleanupOp()
        data class ClearAttachment(val table: String, val recordId: String) : CleanupOp()
        data class ConvertPayoutToAdvance(val payoutId: String, val newTransfer: DomainTransfer) : CleanupOp()
    }

    data class SkippedCleanup(
        val issueKey: String,
        val reason: String // "needs-edit" | "locked-period" | "not-found"
    )

    data class CleanupPlan(
        val ops: List<CleanupOp>,
        val skipped: List<SkippedCleanup>,
        val effect: String // "neutral" | "changes-balances"
    )

    private fun touchesLockedPeriod(dateIso: String, lockedRanges: List<DateRangeFilter>): Boolean {
        if (dateIso.isBlank() || lockedRanges.isEmpty()) return false
        return lockedRanges.any { lr ->
            (lr.from.isBlank() || dateIso >= lr.from) && (lr.to.isBlank() || dateIso <= lr.to)
        }
    }

    /**
     * Pure cleanup planner matching §8:
     * Only H-01, H-03, H-05 (except Trf), H-13, H-14 produce ops; all others report skipped('needs-edit').
     * Records touching a locked period are skipped ('locked-period').
     * Every auto-fix except H-13 to-advance leaves compute() unchanged ('neutral').
     */
    fun planCleanup(
        agg: ProjectAggregate,
        params: ParamsSnapshot,
        issueKeys: List<String>,
        h13Mode: String = "void", // "void" | "to-advance"
        lockedRanges: List<DateRangeFilter> = agg.periods
            .filter { it.status == "locked" }
            .map { DateRangeFilter(it.rangeFrom, it.rangeTo) },
        newId: (prefix: String) -> String = { DomainConstants.makeId(it) },
        preResolved: StayarEngine.ResolvedAttendance? = null
    ): CleanupPlan {
        val ops = ArrayList<CleanupOp>()
        val skipped = ArrayList<SkippedCleanup>()
        var changesBalances = false

        val allUsers = agg.users.associateBy { it.id }
        val allCats = agg.categories.associateBy { it.id }
        val dupAttMap = (preResolved?.takeIf { !it.isRangeFiltered }
            ?: StayarEngine.resolveAttendance(agg.attendance, DateRangeFilter(), filterRange = false))
            .duplicateGroups.associateBy { grp ->
                grp.map { it.id.ifBlank { "${it.userId}|${it.date}|${it.seq}" } }.joinToString(",")
            }

        for (rawKey in issueKeys.distinct()) {
            val sep = rawKey.indexOf(':')
            val ruleId = if (sep > 0) rawKey.substring(0, sep) else rawKey
            val payload = if (sep > 0) rawKey.substring(sep + 1) else ""

            when (ruleId) {
                "H-01" -> {
                    val grp = dupAttMap[payload]
                    if (grp == null || grp.size <= 1) {
                        skipped.add(SkippedCleanup(rawKey, "not-found"))
                        continue
                    }
                    if (touchesLockedPeriod(grp.last().date, lockedRanges)) {
                        skipped.add(SkippedCleanup(rawKey, "locked-period"))
                        continue
                    }
                    // Void all except highest seq (last element in sorted group)
                    for (att in grp.dropLast(1)) {
                        val rid = att.id.ifBlank { "${att.userId}|${att.date}|${att.seq}" }
                        ops.add(CleanupOp.VoidRecord("attendance", rid, "پاکسازی حضور تکراری (H-01)"))
                    }
                }
                "H-03" -> {
                    val rid = payload.trim()
                    val e = agg.expenses.find { it.id == rid }
                    if (e != null) {
                        if (touchesLockedPeriod(e.date, lockedRanges)) skipped.add(SkippedCleanup(rawKey, "locked-period"))
                        else ops.add(CleanupOp.VoidRecord("expenses", e.id, "پاکسازی رکورد بدون پروژه (H-03)"))
                        continue
                    }
                    val p = agg.payouts.find { it.id == rid }
                    if (p != null) {
                        if (touchesLockedPeriod(p.date, lockedRanges)) skipped.add(SkippedCleanup(rawKey, "locked-period"))
                        else ops.add(CleanupOp.VoidRecord("payouts", p.id, "پاکسازی رکورد بدون پروژه (H-03)"))
                        continue
                    }
                    skipped.add(SkippedCleanup(rawKey, "not-found"))
                }
                "H-05" -> {
                    val rid = payload.trim()
                    val att = agg.attendance.find { (it.id.ifBlank { "${it.userId}|${it.date}" }) == rid && it.voidedAt == null }
                    if (att != null) {
                        if (touchesLockedPeriod(att.date, lockedRanges)) skipped.add(SkippedCleanup(rawKey, "locked-period"))
                        else ops.add(CleanupOp.VoidRecord("attendance", rid, "پاکسازی رکورد یتیم (H-05)"))
                        continue
                    }
                    val wage = agg.wages.find { it.id == rid && it.voidedAt == null }
                    if (wage != null) {
                        if (touchesLockedPeriod(wage.effectiveDate, lockedRanges)) skipped.add(SkippedCleanup(rawKey, "locked-period"))
                        else ops.add(CleanupOp.VoidRecord("wages", wage.id, "پاکسازی نرخ یتیم (H-05)"))
                        continue
                    }
                    val pay = agg.payouts.find { it.id == rid && it.voidedAt == null }
                    if (pay != null) {
                        if (touchesLockedPeriod(pay.date, lockedRanges)) skipped.add(SkippedCleanup(rawKey, "locked-period"))
                        else ops.add(CleanupOp.VoidRecord("payouts", pay.id, "پاکسازی پرداختی یتیم (H-05)"))
                        continue
                    }
                    val adj = agg.adjustments.find { it.id == rid && it.voidedAt == null }
                    if (adj != null) {
                        if (touchesLockedPeriod(adj.date, lockedRanges)) skipped.add(SkippedCleanup(rawKey, "locked-period"))
                        else ops.add(CleanupOp.VoidRecord("adjustments", adj.id, "پاکسازی تعدیل یتیم (H-05)"))
                        continue
                    }
                    val exp = agg.expenses.find { it.id == rid && it.voidedAt == null }
                    if (exp != null) {
                        if (touchesLockedPeriod(exp.date, lockedRanges)) {
                            skipped.add(SkippedCleanup(rawKey, "locked-period"))
                            continue
                        }
                        if (exp.payerId != DomainConstants.SHARED && !allUsers.containsKey(exp.payerId)) {
                            ops.add(CleanupOp.ClearExpensePayer(exp.id))
                        }
                        if (!exp.categoryId.isNullOrBlank() && !allCats.containsKey(exp.categoryId)) {
                            ops.add(CleanupOp.ClearExpenseCategory(exp.id))
                        }
                        continue
                    }
                    val trf = agg.transfers.find { it.id == rid && it.voidedAt == null }
                    if (trf != null) {
                        skipped.add(SkippedCleanup(rawKey, "needs-edit"))
                        continue
                    }
                    skipped.add(SkippedCleanup(rawKey, "not-found"))
                }
                "H-13" -> {
                    val pay = agg.payouts.find { it.id == payload && it.voidedAt == null && it.active }
                    if (pay == null) {
                        skipped.add(SkippedCleanup(rawKey, "not-found"))
                        continue
                    }
                    if (touchesLockedPeriod(pay.date, lockedRanges)) {
                        skipped.add(SkippedCleanup(rawKey, "locked-period"))
                        continue
                    }
                    if (h13Mode == "to-advance") {
                        val trf = DomainTransfer(
                            projectId = pay.projectId,
                            id = newId("trf"),
                            date = pay.date,
                            fromId = null,
                            toId = pay.userId,
                            amount = pay.amount,
                            description = DomainStrings.H13_DESC,
                            kind = "advance",
                            active = true,
                            createdAt = pay.createdAt,
                            updatedAt = pay.updatedAt
                        )
                        ops.add(CleanupOp.ConvertPayoutToAdvance(pay.id, trf))
                        changesBalances = true
                    } else {
                        ops.add(CleanupOp.VoidRecord("payouts", pay.id, "ابطال پرداختی اشتباه به اوستا (H-13)"))
                    }
                }
                "H-14" -> {
                    val rid = payload.trim()
                    val exp = agg.expenses.find { it.id == rid }
                    if (exp != null) {
                        if (touchesLockedPeriod(exp.date, lockedRanges)) skipped.add(SkippedCleanup(rawKey, "locked-period"))
                        else ops.add(CleanupOp.ClearAttachment("expenses", exp.id))
                        continue
                    }
                    val rec = agg.receipts.find { it.id == rid }
                    if (rec != null) {
                        if (lockedRanges.any { StayarEngine.receiptShare(rec, it) > 0L }) skipped.add(SkippedCleanup(rawKey, "locked-period"))
                        else ops.add(CleanupOp.ClearAttachment("receipts", rec.id))
                        continue
                    }
                    val pay = agg.payouts.find { it.id == rid }
                    if (pay != null) {
                        if (touchesLockedPeriod(pay.date, lockedRanges)) skipped.add(SkippedCleanup(rawKey, "locked-period"))
                        else ops.add(CleanupOp.ClearAttachment("payouts", pay.id))
                        continue
                    }
                    skipped.add(SkippedCleanup(rawKey, "not-found"))
                }
                else -> {
                    skipped.add(SkippedCleanup(rawKey, "needs-edit"))
                }
            }
        }

        return CleanupPlan(
            ops = ops,
            skipped = skipped,
            effect = if (changesBalances) "changes-balances" else "neutral"
        )
    }

    // ==================== Settlement Planner & Basis (§6) ====================

    /**
     * Excludes edge-created settlement records (edgeId != null) so ticking/unticking
     * edges never invalidates the frozen SettlementPlan basis.
     */
    fun computeBasis(
        agg: ProjectAggregate,
        range: DateRangeFilter,
        params: ParamsSnapshot = StayarEngine.makeParamsSnapshot(agg.project, agg.users),
        todayIso: String = JalaliCalendar.todayGregIso()
    ): StayarEngine.ComputeResult {
        val cleaned = agg.copy(
            payouts = agg.payouts.filter { it.edgeId == null },
            transfers = agg.transfers.filter { it.edgeId == null },
            adjustments = agg.adjustments.filter { it.edgeId == null }
        )
        return StayarEngine.computeV2(cleaned, range, params, todayIso, withTrace = false)
    }

    fun basisFingerprint(
        basisResult: StayarEngine.ComputeResult,
        range: DateRangeFilter,
        params: ParamsSnapshot
    ): String {
        val parts = ArrayList<String>()
        parts.add("v2")
        parts.add(range.from)
        parts.add(range.to)
        parts.add(params.baseHalfHours.toString())
        parts.add(params.overtimeFactor)
        parts.add(params.absentPenalty)
        parts.add(params.profitBasis)
        for (m in basisResult.masters) {
            parts.add("${m.user.id}:${m.finalBalance}")
        }
        for (w in basisResult.staff) {
            parts.add("${w.user.id}:${w.debt}")
        }
        return ExactMath.cyrb53(parts.joinToString("|"))
    }

    fun edgeDate(range: DateRangeFilter, todayIso: String = JalaliCalendar.todayGregIso()): String {
        if (range.to.isNotBlank() && JalaliCalendar.isValidGregIso(range.to) && todayIso > range.to) {
            return range.to
        }
        return todayIso
    }

    data class PlannedSettlement(
        val plan: DomainSettlementPlan,
        val warnings: List<String>,
        val fundEffect: Long
    )

    /**
     * Pure Settlement Planner matching §6 & GF-06 / GF-07:
     * A) Debtors (M finalBalance < 0): fund => fund-in; peer => M→M desc by |bal| and cred desc, leftover => fund-in + warning
     * B) Remaining positive Masters => fund-out-master (FUND→M)
     * C) Non-master W with debt > 0 => fund-out-worker (FUND→W); debt < 0 => none (H-19)
     */
    fun planSettlement(
        projectId: String,
        periodId: String,
        planId: String,
        basisResult: StayarEngine.ComputeResult,
        range: DateRangeFilter,
        params: ParamsSnapshot,
        todayIso: String = JalaliCalendar.todayGregIso(),
        method: String = "peer" // "peer" | "fund"
    ): PlannedSettlement {
        if (range.from.isNotBlank() && JalaliCalendar.isValidGregIso(range.from) && range.from > todayIso) {
            return PlannedSettlement(
                plan = DomainSettlementPlan(
                    id = planId,
                    projectId = projectId,
                    periodId = periodId,
                    method = if (method == "fund") "fund" else "peer",
                    paramsSnapshot = params,
                    basisFingerprint = basisFingerprint(basisResult, range, params),
                    edges = emptyList()
                ),
                warnings = listOf(DomainStrings.PERIOD_NOT_STARTED),
                fundEffect = 0L
            )
        }

        val effMethod = if (method == "fund") "fund" else "peer"
        val edges = ArrayList<DomainSettlementEdge>()
        val warnings = LinkedHashSet<String>()
        var fundIn = ExactMath.B0
        var fundOut = ExactMath.B0
        var edgeIndex = 0

        fun addEdge(kind: String, fromId: String, toId: String, amount: Long, table: String) {
            if (amount <= 0L) return
            edges.add(
                DomainSettlementEdge(
                    id = "$planId:${edgeIndex++}",
                    kind = kind,
                    fromId = fromId,
                    toId = toId,
                    amount = amount,
                    recordTable = table
                )
            )
            when (kind) {
                "fund-in" -> fundIn = fundIn.add(BigInteger.valueOf(amount))
                "fund-out-master", "fund-out-worker" -> fundOut = fundOut.add(BigInteger.valueOf(amount))
            }
        }

        // Preserve canonical sortKey order index for tie-breaking
        val masterIndices = basisResult.masters.mapIndexed { idx, m -> m.user.id to idx }.toMap()
        val remainingCap = LinkedHashMap<String, Long>()
        for (m in basisResult.masters) {
            if (m.finalBalance > 0L) remainingCap[m.user.id] = m.finalBalance
        }

        val debtors = basisResult.masters.filter { it.finalBalance < 0L }

        if (effMethod == "fund") {
            for (d in debtors) {
                addEdge("fund-in", d.user.id, DomainConstants.FUND, -d.finalBalance, "adjustments")
            }
        } else {
            val sortedDebtors = debtors.sortedWith(
                compareByDescending<StayarEngine.MasterAccountResult> { -it.finalBalance }
                    .thenBy { masterIndices[it.user.id] ?: Int.MAX_VALUE }
            )
            val sortedCreditorIds = basisResult.masters
                .filter { it.finalBalance > 0L }
                .sortedWith(
                    compareByDescending<StayarEngine.MasterAccountResult> { it.finalBalance }
                        .thenBy { masterIndices[it.user.id] ?: Int.MAX_VALUE }
                )
                .map { it.user.id }

            for (debtor in sortedDebtors) {
                var rem = -debtor.finalBalance
                for (credId in sortedCreditorIds) {
                    if (rem <= 0L) break
                    val cap = remainingCap[credId] ?: 0L
                    if (cap <= 0L) continue
                    val transfer = minOf(rem, cap)
                    if (transfer > 0L) {
                        addEdge("peer", debtor.user.id, credId, transfer, "transfers")
                        remainingCap[credId] = cap - transfer
                        rem -= transfer
                    }
                }
                if (rem > 0L) {
                    addEdge("fund-in", debtor.user.id, DomainConstants.FUND, rem, "adjustments")
                    if (sortedCreditorIds.isEmpty()) {
                        warnings.add(DomainStrings.ERR_NO_PEER)
                    } else {
                        warnings.add(DomainStrings.PEER_SHORTFALL)
                    }
                }
            }
        }

        // B) Remaining positive masters -> fund-out-master
        for (m in basisResult.masters) {
            val rem = remainingCap[m.user.id] ?: 0L
            if (rem > 0L) {
                addEdge("fund-out-master", DomainConstants.FUND, m.user.id, rem, "transfers")
            }
        }

        // C) Workers with debt > 0 -> fund-out-worker
        for (w in basisResult.staff) {
            if (w.debt > 0L) {
                addEdge("fund-out-worker", DomainConstants.FUND, w.user.id, w.debt, "payouts")
            }
        }

        val plan = DomainSettlementPlan(
            id = planId,
            projectId = projectId,
            periodId = periodId,
            method = effMethod,
            paramsSnapshot = params,
            basisFingerprint = basisFingerprint(basisResult, range, params),
            edges = edges
        )
        return PlannedSettlement(
            plan = plan,
            warnings = warnings.toList(),
            fundEffect = fundIn.subtract(fundOut).toLong()
        )
    }
}
