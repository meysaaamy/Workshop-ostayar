package com.workshop.ledger.domain

/**
 * Pure JVM CSV & Plain-Text Statement builders matching src/lib/exporters.ts bit-for-bit.
 * Prepend UTF-8 BOM (\uFEFF) and use raw numbers without thousand separators for CSVs.
 */
object DomainExporters {

    private fun csvCell(valAny: Any?): String {
        val raw = valAny?.toString() ?: ""
        // §7 CSV security: text cells starting with = + - @ \t or \r are prefixed with '
        val s = if (valAny !is Number && raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$raw"
        } else {
            raw
        }
        return if (s.any { it == '"' || it == ',' || it == '\n' || it == '\r' }) {
            "\"${s.replace("\"", "\"\"")}\""
        } else {
            s
        }
    }

    fun unescapeCsvCell(raw: String): String {
        if (raw.length >= 2 && raw[0] == '\'' && raw[1] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            return raw.substring(1)
        }
        return raw
    }

    private fun csvRow(vararg cells: Any?): String = cells.joinToString(",") { csvCell(it) }

    fun buildFinancialReportCsv(
        agg: ProjectAggregate,
        r: StayarEngine.ComputeResult,
        exportDateIso: String = JalaliCalendar.todayGregIso()
    ): String {
        val rangeStr = if (r.range.from.isNotBlank() || r.range.to.isNotBlank()) {
            val fromStr = if (r.range.from.isNotBlank()) JalaliCalendar.gregIsoToJalaliLatin(r.range.from) else "ابتدا"
            val toStr = if (r.range.to.isNotBlank()) JalaliCalendar.gregIsoToJalaliLatin(r.range.to) else "انتها"
            "$fromStr تا $toStr"
        } else {
            "کل دوره (باز)"
        }
        val basisLabel = if (r.profitBasis == "commitment") "تعهدی (تسویه نهایی)" else "نقدی"

        val lines = ArrayList<String>()
        lines.add(csvRow("گزارش جامع مالی — اوستاغلام"))
        lines.add(csvRow("پروژه", agg.project.name))
        lines.add(csvRow("بازه گزارش", rangeStr))
        lines.add(csvRow("مبنای سود", basisLabel))
        lines.add(csvRow("تاریخ خروجی", JalaliCalendar.gregIsoToJalaliLatin(exportDateIso)))
        lines.add("")

        lines.add(csvRow("شاخص‌های کلیدی", "مبلغ (تومان)"))
        lines.add(csvRow("مجموع واریزی کارفرما", r.totalReceipts))
        lines.add(csvRow("هزینه‌های مشترک", r.sharedExpenses))
        lines.add(csvRow("هزینه‌های شخصی اوستاها", r.personalExpTotal))
        lines.add(csvRow("کل دستمزد استحقاقی", r.totalWages))
        lines.add(csvRow("پرداختی‌های نقدی شاگردان", r.totalCashPayouts))
        if (r.masterJobPayouts > 0L) lines.add(csvRow("پرداختی از روی کار به اوستاها", r.masterJobPayouts))
        if (r.masterSharePayouts > 0L) lines.add(csvRow("پرداختی از روی سهم به اوستاها", r.masterSharePayouts))
        lines.add(csvRow("مساعده پرسنل", r.staffAssistance))
        lines.add(csvRow("پاداش اوستاها", r.masterBonus))
        lines.add(csvRow("جریمه اوستاها", r.masterPenalty))
        lines.add(csvRow("مانده قابل تقسیم بین اوستاها", r.profit))
        lines.add("")

        lines.add(csvRow("سهم اوستاها"))
        lines.add(
            csvRow(
                "نام", "کارکرد (روز)", "ضریب", "کارکرد نهایی", "درصد سهم",
                "سهم پایه", "بازپرداخت هزینه شخصی", "سهم هزینه شخصی",
                "انتقال داده‌شده", "انتقال گرفته‌شده", "پیش‌برداشت",
                "مساعده", "پاداش", "جریمه", "تسویه نقدی", "مانده نهایی"
            )
        )
        for (m in r.masters) {
            lines.add(
                csvRow(
                    m.user.name,
                    m.days.toDecimalString(2),
                    m.workFactor.toDecimalString(2),
                    m.workFinal.toDecimalString(2),
                    m.percent.toDecimalString(2),
                    m.share,
                    m.reimburse,
                    m.sharedPersonalExp,
                    m.given,
                    m.taken,
                    m.advance,
                    m.assistance,
                    m.bonus,
                    m.penalty,
                    m.settle,
                    m.finalBalance
                )
            )
        }
        lines.add("")

        lines.add(csvRow("تراز شاگردان و پرسنل سایر"))
        lines.add(
            csvRow(
                "نام", "نوع", "روز کامل", "روز نصفه", "ساعتی", "ساعت اضافه‌کار",
                "دستمزد پایه", "پاداش", "جریمه", "دستمزد استحقاقی",
                "پرداختی", "مساعده", "مانده"
            )
        )
        for (s in r.staff) {
            val typeFa = if (s.user.type == "apprentice") "شاگرد" else "پرسنل سایر"
            lines.add(
                csvRow(
                    s.user.name,
                    typeFa,
                    s.fullDays,
                    s.halfDays,
                    s.hourlyCount,
                    s.overtimeHours.toDecimalString(2),
                    s.baseWage,
                    s.bonus,
                    s.penalty,
                    s.entitled,
                    s.paid,
                    s.assistance,
                    s.debt
                )
            )
        }

        return "\uFEFF" + lines.joinToString("\r\n")
    }

    fun buildDetailedAuditCsv(agg: ProjectAggregate): String {
        val userMap = agg.users.associate { it.id to it.name }
        val catMap = agg.categories.associate { it.id to it.name }

        val lines = ArrayList<String>()
        lines.add(
            csvRow(
                "نوع رکورد", "شناسه", "تاریخ جلالی", "تاریخ میلادی",
                "شخص / پرداخت‌کننده", "گیرنده / دسته", "مبلغ یا مقدار",
                "وضعیت در محاسبات", "وضعیت ابطال", "شرح"
            )
        )

        for (r in agg.receipts) {
            lines.add(
                csvRow(
                    "واریزی کارفرما", r.id,
                    "${JalaliCalendar.gregIsoToJalaliLatin(r.dateFrom)}..${JalaliCalendar.gregIsoToJalaliLatin(r.dateTo)}",
                    "${r.dateFrom}..${r.dateTo}",
                    "کارفرما", "صندوق کارگاه", r.amount,
                    if (r.active) "فعال" else "غیرفعال",
                    if (r.voidedAt != null) "باطل‌شده" else "معتبر",
                    r.description
                )
            )
        }

        for (e in agg.expenses) {
            val payer = if (e.payerId == "shared") "صندوق مشترک کارگاه" else "شخصی: ${userMap[e.payerId] ?: e.payerId}"
            val cat = if (!e.categoryId.isNullOrBlank()) (catMap[e.categoryId] ?: "بدون دسته") else "بدون دسته"
            lines.add(
                csvRow(
                    "هزینه", e.id,
                    JalaliCalendar.gregIsoToJalaliLatin(e.date), e.date,
                    payer, cat, e.amount,
                    if (e.active) "فعال" else "غیرفعال",
                    if (e.voidedAt != null) "باطل‌شده" else "معتبر",
                    e.description
                )
            )
        }

        for (p in agg.payouts) {
            val payer = if (p.payerId == "shared") "صندوق مشترک کارگاه" else "اوستا: ${userMap[p.payerId] ?: p.payerId}"
            val typeLabel = when (p.payoutMode) {
                "master_share" -> "پرداختی اوستا (از روی سهم)"
                "master_job" -> "پرداختی اوستا (از روی کار)"
                else -> "پرداختی شاگرد"
            }
            lines.add(
                csvRow(
                    typeLabel, p.id,
                    JalaliCalendar.gregIsoToJalaliLatin(p.date), p.date,
                    payer, userMap[p.userId] ?: p.userId, p.amount,
                    if (p.active) "فعال" else "غیرفعال",
                    if (p.voidedAt != null) "باطل‌شده" else "معتبر",
                    p.description
                )
            )
        }

        for (t in agg.transfers) {
            lines.add(
                csvRow(
                    if (t.kind == "advance") "پیش‌برداشت اوستا" else "انتقال بین اوستاها",
                    t.id,
                    JalaliCalendar.gregIsoToJalaliLatin(t.date), t.date,
                    if (!t.fromId.isNullOrBlank()) (userMap[t.fromId] ?: t.fromId) else "صندوق کارگاه",
                    if (!t.toId.isNullOrBlank()) (userMap[t.toId] ?: t.toId) else "",
                    t.amount,
                    if (t.active) "فعال" else "غیرفعال",
                    if (t.voidedAt != null) "باطل‌شده" else "معتبر",
                    t.description
                )
            )
        }

        for (adj in agg.adjustments) {
            val kLabel = when (adj.kind) {
                "bonus" -> "پاداش"
                "penalty" -> "جریمه"
                "assistance" -> "مساعده"
                else -> "تسویه نقدی"
            }
            lines.add(
                csvRow(
                    "تعدیل ($kLabel)", adj.id,
                    JalaliCalendar.gregIsoToJalaliLatin(adj.date), adj.date,
                    userMap[adj.userId] ?: adj.userId, kLabel, adj.amount,
                    if (adj.active) "فعال" else "غیرفعال",
                    if (adj.voidedAt != null) "باطل‌شده" else "معتبر",
                    adj.description
                )
            )
        }

        return "\uFEFF" + lines.joinToString("\r\n")
    }

    /**
     * Stayar v2 §7 Statement CSV (individual person itemized full detail; never summarised).
     */
    fun buildStatementCsv(
        agg: ProjectAggregate,
        r: StayarEngine.ComputeResult,
        userId: String
    ): String {
        val lines = ArrayList<String>()
        lines.add(csvRow("نوع ردیف", "تاریخ", "شرح", "مقدار", "مبلغ علامت‌دار"))
        val params = StayarEngine.makeParamsSnapshot(agg.project, agg.users)
        val ot = Rational.fromDecimalStringStrict(params.overtimeFactor) ?: Rational.ONE
        val ap = Rational.fromDecimalStringStrict(params.absentPenalty) ?: Rational.HALF
        val b = params.baseHalfHours
        val isMaster = params.users[userId]?.type == "master"
        val userWages = agg.wages.filter { it.userId == userId && it.voidedAt == null }

        val atts = StayarEngine.resolveAttendance(agg.attendance, r.range, filterRange = true)
            .resolved.filter { it.userId == userId }.sortedBy { it.date }
        for (a in atts) {
            val qty = when (a.kind) {
                "FULL" -> "1 روز"
                "HALF" -> "0.5 روز"
                "ABSENT" -> "0 روز"
                else -> Rational.of(java.math.BigInteger.valueOf(a.halfHours.toLong()), ExactMath.B2).toDecimalString(1) + " ساعت"
            }
            val amt = if (isMaster) 0L else {
                val f = StayarEngine.dayFraction(a.kind, a.halfHours, ot, ap, b) ?: Rational.ZERO
                f.mulInt(StayarEngine.wageRateFor(userWages, a.date)).roundJs().toLong()
            }
            lines.add(csvRow("حضور", JalaliCalendar.gregIsoToJalaliLatin(a.date), a.note ?: a.kind, qty, amt))
        }

        for (p in agg.payouts.filter { it.voidedAt == null && it.active && it.userId == userId && StayarEngine.isDateInRange(it.date, r.range) }.sortedBy { it.date }) {
            lines.add(csvRow("پرداختی", JalaliCalendar.gregIsoToJalaliLatin(p.date), p.description.ifBlank { DomainStrings.PAY_METHOD_LABEL[p.method] ?: "نقد" }, "", -p.amount))
        }
        for (adj in agg.adjustments.filter { it.voidedAt == null && it.active && it.userId == userId && StayarEngine.isDateInRange(it.date, r.range) }.sortedBy { it.date }) {
            val signed = if (adj.kind == "bonus" || adj.kind == "settle") adj.amount else -adj.amount
            lines.add(csvRow("تعدیل", JalaliCalendar.gregIsoToJalaliLatin(adj.date), adj.description.ifBlank { DomainStrings.ADJ_KIND_LABEL[adj.kind] ?: adj.kind }, "", signed))
        }
        val finalBal = r.masters.find { it.user.id == userId }?.finalBalance
            ?: r.staff.find { it.user.id == userId }?.debt
            ?: 0L
        lines.add(csvRow("جمع", "", "مانده نهایی", "", finalBal))
        return "\uFEFF" + lines.joinToString("\r\n")
    }

    /**
     * Stayar v2 §7 Per-Module CSV Exporters (Latin digits, UTF-8 BOM, CRLF, formula-safe).
     */
    fun buildModuleCsv(agg: ProjectAggregate, module: String): String {
        val userMap = agg.users.associate { it.id to it.name }
        val catMap = agg.categories.associate { it.id to it.name }
        val lines = ArrayList<String>()
        when (module) {
            "users" -> {
                lines.add(csvRow("شناسه", "نام", "نقش", "ضریب کارکرد", "فعال", "تلفن", "توضیحات", "باطل"))
                for (u in agg.users) {
                    lines.add(csvRow(u.id, u.name, DomainStrings.USER_TYPE_LABEL[u.type] ?: u.type, u.workFactor, if (u.active) "بله" else "خیر", u.phone.orEmpty(), u.notes.orEmpty(), if (u.deletedAt != null) "بله" else "خیر"))
                }
            }
            "wages" -> {
                lines.add(csvRow("شناسه", "شناسه شخص", "نام", "تاریخ اجرا", "نرخ", "باطل"))
                for (w in agg.wages) {
                    lines.add(csvRow(w.id, w.userId, userMap[w.userId].orEmpty(), JalaliCalendar.gregIsoToJalaliLatin(w.effectiveDate), w.rate, if (w.voidedAt != null) "بله" else "خیر"))
                }
            }
            "attendance" -> {
                lines.add(csvRow("شناسه", "شناسه شخص", "نام", "تاریخ", "نوع", "ساعت", "توضیحات", "باطل"))
                for (a in agg.attendance) {
                    val typeFa = when (a.kind) {
                        "FULL" -> "حاضر"
                        "HALF" -> "نیم‌روز"
                        "ABSENT" -> "غایب"
                        else -> "ساعتی"
                    }
                    val hoursStr = if (a.kind == "HOURS") Rational.of(java.math.BigInteger.valueOf(a.halfHours.toLong()), ExactMath.B2).toDecimalString(1) else ""
                    lines.add(csvRow(a.id, a.userId, userMap[a.userId].orEmpty(), JalaliCalendar.gregIsoToJalaliLatin(a.date), typeFa, hoursStr, a.note.orEmpty(), if (a.voidedAt != null) "بله" else "خیر"))
                }
            }
            "expenses" -> {
                lines.add(csvRow("شناسه", "تاریخ", "مبلغ", "پرداخت‌کننده", "دسته", "توضیحات", "باطل"))
                for (e in agg.expenses) {
                    val payer = if (e.payerId == DomainConstants.SHARED) "مشترک" else e.payerId
                    lines.add(csvRow(e.id, JalaliCalendar.gregIsoToJalaliLatin(e.date), e.amount, payer, e.categoryId?.let { catMap[it] }.orEmpty(), e.description, if (e.voidedAt != null) "بله" else "خیر"))
                }
            }
            "receipts" -> {
                lines.add(csvRow("شناسه", "مبلغ", "از تاریخ", "تا تاریخ", "تاریخ دریافت", "توضیحات", "باطل"))
                for (r in agg.receipts) {
                    lines.add(csvRow(r.id, r.amount, JalaliCalendar.gregIsoToJalaliLatin(r.dateFrom), JalaliCalendar.gregIsoToJalaliLatin(r.dateTo), JalaliCalendar.gregIsoToJalaliLatin(r.receivedDate.ifBlank { r.dateFrom }), r.description, if (r.voidedAt != null) "بله" else "خیر"))
                }
            }
            "payouts" -> {
                lines.add(csvRow("شناسه", "شناسه شخص", "نام", "تاریخ", "مبلغ", "روش", "وضعیت چک", "توضیحات", "باطل"))
                for (p in agg.payouts) {
                    lines.add(csvRow(p.id, p.userId, userMap[p.userId].orEmpty(), JalaliCalendar.gregIsoToJalaliLatin(p.date), p.amount, DomainStrings.PAY_METHOD_LABEL[p.method] ?: "نقد", p.checkStatus?.let { DomainStrings.CHECK_STATUS_LABEL[it] }.orEmpty(), p.description, if (p.voidedAt != null) "بله" else "خیر"))
                }
            }
            "transfers" -> {
                lines.add(csvRow("شناسه", "نوع", "تاریخ", "مبلغ", "از", "به", "توضیحات", "باطل"))
                for (t in agg.transfers) {
                    lines.add(csvRow(t.id, DomainStrings.TRF_KIND_LABEL[t.kind] ?: t.kind, JalaliCalendar.gregIsoToJalaliLatin(t.date), t.amount, t.fromId?.let { userMap[it] } ?: "صندوق", t.toId?.let { userMap[it] }.orEmpty(), t.description, if (t.voidedAt != null) "بله" else "خیر"))
                }
            }
            "adjustments" -> {
                lines.add(csvRow("شناسه", "شناسه شخص", "نام", "تاریخ", "نوع", "مبلغ", "دلیل", "باطل"))
                for (adj in agg.adjustments) {
                    lines.add(csvRow(adj.id, adj.userId, userMap[adj.userId].orEmpty(), JalaliCalendar.gregIsoToJalaliLatin(adj.date), DomainStrings.ADJ_KIND_LABEL[adj.kind] ?: adj.kind, adj.amount, adj.description, if (adj.voidedAt != null) "بله" else "خیر"))
                }
            }
        }
        return "\uFEFF" + lines.joinToString("\r\n")
    }

    fun buildIndividualStatementText(
        agg: ProjectAggregate,
        r: StayarEngine.ComputeResult,
        userId: String
    ): String {
        val rangeFa = if (r.range.from.isNotBlank() || r.range.to.isNotBlank()) {
            "${JalaliCalendar.formatJalaliDisplay(r.range.from)} تا ${JalaliCalendar.formatJalaliDisplay(r.range.to)}"
        } else {
            "کل دوره"
        }

        val master = r.masters.find { it.user.id == userId }
        if (master != null) {
            return listOf(
                "صورت‌حساب فردی اوستا — اوستاغلام",
                "پروژه: ${agg.project.name}",
                "نام: ${master.user.name} (${master.user.role.ifBlank { "اوستا" }})",
                "بازه: $rangeFa",
                "────────────────────",
                "کارکرد کل: ${ExactMath.toFaDigits(master.days.toDecimalString(2))} روز (ضریب ${ExactMath.toFaDigits(master.workFactor.toDecimalString(2))})",
                "کارکرد نهایی: ${ExactMath.toFaDigits(master.workFinal.toDecimalString(2))} (${ExactMath.toFaDigits(master.percent.toDecimalString(1))}٪ از سود)",
                "سهم پایه از سود: ${ExactMath.formatMoneyFa(master.share)} تومان",
                "بازپرداخت هزینه شخصی: ${ExactMath.formatMoneyFa(master.reimburse)} تومان",
                "سهم از هزینه شخصی شرکا: −${ExactMath.formatMoneyFa(master.sharedPersonalExp)} تومان",
                "انتقال داده‌شده / گرفته‌شده: +${ExactMath.formatMoneyFa(master.given)} / −${ExactMath.formatMoneyFa(master.taken)} تومان",
                "پیش‌برداشت از صندوق: −${ExactMath.formatMoneyFa(master.advance)} تومان",
                "پاداش / جریمه / تسویه: +${ExactMath.formatMoneyFa(master.bonus + master.settle)} / −${ExactMath.formatMoneyFa(master.penalty + master.assistance)} تومان",
                "────────────────────",
                "مانده نهایی قابل دریافت: ${ExactMath.formatMoneyFa(master.finalBalance, showPlus = true)} تومان"
            ).joinToString("\n")
        }

        val st = r.staff.find { it.user.id == userId }
        if (st != null) {
            return listOf(
                "صورت‌حساب کارکرد و دستمزد — اوستاغلام",
                "پروژه: ${agg.project.name}",
                "نام: ${st.user.name} (${st.user.role.ifBlank { "شاگرد" }})",
                "بازه: $rangeFa",
                "────────────────────",
                "روز کامل: ${ExactMath.toFaDigits(st.fullDays)} | نصفه: ${ExactMath.toFaDigits(st.halfDays)} | غیبت: ${ExactMath.toFaDigits(st.absentDays)} | اضافه‌کار: ${ExactMath.toFaDigits(st.overtimeHours.toDecimalString(1))} ساعت",
                "جمع کارکرد معادل: ${ExactMath.toFaDigits(st.days.toDecimalString(2))} روز",
                "دستمزد پایه کارکرد: ${ExactMath.formatMoneyFa(st.baseWage)} تومان",
                "پاداش / جریمه: +${ExactMath.formatMoneyFa(st.bonus)} / −${ExactMath.formatMoneyFa(st.penalty)} تومان",
                "کل دستمزد استحقاقی: ${ExactMath.formatMoneyFa(st.entitled)} تومان",
                "مجموع پرداختی و مساعده: ${ExactMath.formatMoneyFa(st.totalPaid)} تومان",
                "────────────────────",
                "مانده حساب (طلب): ${ExactMath.formatMoneyFa(st.debt, showPlus = true)} تومان"
            ).joinToString("\n")
        }

        return ""
    }
}
