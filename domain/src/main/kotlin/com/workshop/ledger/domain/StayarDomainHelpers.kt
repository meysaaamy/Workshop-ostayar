package com.workshop.ledger.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.math.BigInteger

/**
 * Pure Stayar v2 Domain Helpers (§5.3, §5.15):
 * - Official Iranian Holidays (Solar + Lunar 1403–1406) & combined title rules
 * - Storage byte formatting & quota level (80% warn, 95% crit)
 * - Auto-Sun hysteresis state machine (8000 / 3000 lux, 5000 ms hold)
 * - Forgiving typed confirmation matcher
 * - Before/After Audit Diff & revert conflict detector
 * - Destructive impact preview counters
 *
 * STRICT RULE: Zero IEEE-754 numeric types anywhere in :domain.
 */
object StayarDomainHelpers {
    const val SAVE_TIMEOUT_MS: Long = 10_000L

    private val TYPED_CONFIRM_WS_REGEX = Regex("\\s+")

    fun typedConfirmOk(input: String, expectedWord: String): Boolean {
        val nIn = DomainStrings.normalizeFaText(input).replace(TYPED_CONFIRM_WS_REGEX, "")
        val nExp = DomainStrings.normalizeFaText(expectedWord).replace(TYPED_CONFIRM_WS_REGEX, "")
        return nExp.isNotEmpty() && nIn == nExp
    }

    // ==================== 1. Sun Mode Hysteresis (§5.15.1) ====================

    data class SunState(
        val active: Boolean = false,
        val candidateSinceMs: Long? = null,
        val candidateTarget: Boolean? = null
    )

    object SunHysteresis {
        const val ON_LUX: Long = 8000L
        const val OFF_LUX: Long = 3000L
        const val HOLD_MS: Long = 5000L

        fun sunStep(state: SunState, lux: Long, nowMs: Long): SunState {
            val target: Boolean? = when {
                !state.active && lux >= ON_LUX -> true
                state.active && lux < OFF_LUX -> false
                else -> null
            }
            if (target == null || target == state.active) {
                return state.copy(candidateSinceMs = null, candidateTarget = null)
            }
            if (state.candidateTarget != target || state.candidateSinceMs == null) {
                return state.copy(candidateTarget = target, candidateSinceMs = nowMs)
            }
            val elapsed = nowMs - state.candidateSinceMs
            return if (elapsed >= HOLD_MS) {
                SunState(active = target, candidateSinceMs = null, candidateTarget = null)
            } else {
                state
            }
        }
    }

    // ==================== 2. Storage & Quota Metrics (§5.15.2) ====================

    object StorageMetrics {
        const val QUOTA_WARN_PCT: Int = 80
        const val QUOTA_CRIT_PCT: Int = 95

        private val UNITS_FA = arrayOf("بایت", "کیلوبایت", "مگابایت", "گیگابایت")

        /**
         * Formats byte size with integer/Rational scaling (1024 base), upgrading unit
         * when rounded value hits 1024 to prevent displaying "۱۰۲۴ کیلوبایت".
         */
        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "۰ بایت"
            var unitIdx = 0
            var num = BigInteger.valueOf(bytes)
            var den = ExactMath.B1
            val step = BigInteger.valueOf(1024L)

            while (unitIdx < UNITS_FA.lastIndex) {
                val whole = num.divide(den)
                if (whole < step) break
                den = den.multiply(step)
                unitIdx++
            }

            if (unitIdx == 0) {
                return "${ExactMath.toFaDigits(num)} ${UNITS_FA[0]}"
            }

            // Round to 1 decimal place using roundJs; upgrade unit if >= 1024.0
            val tenths = Rational.of(num, den).mulInt(10L).roundJs()
            val upgradedThreshold = BigInteger.valueOf(10240L)
            val (finalTenths, finalUnitIdx) = if (tenths >= upgradedThreshold && unitIdx < UNITS_FA.lastIndex) {
                val nextDen = den.multiply(step)
                Rational.of(num, nextDen).mulInt(10L).roundJs() to (unitIdx + 1)
            } else {
                tenths to unitIdx
            }

            val wholePart = finalTenths.divide(ExactMath.B10)
            val fracPart = finalTenths.mod(ExactMath.B10).toInt()
            val numStr = if (fracPart == 0) {
                ExactMath.toFaDigits(wholePart)
            } else {
                "${ExactMath.toFaDigits(wholePart)}٫${ExactMath.toFaDigits(fracPart)}"
            }
            return "$numStr ${UNITS_FA[finalUnitIdx]}"
        }

        fun usagePercent(usedBytes: Long, quotaBytes: Long): Int {
            if (quotaBytes <= 0L || usedBytes <= 0L) return 0
            val pct = Rational.of(BigInteger.valueOf(usedBytes), BigInteger.valueOf(quotaBytes))
                .mulInt(100L)
                .roundJs()
                .toLong()
            return pct.coerceIn(0L, 100L).toInt()
        }

        fun quotaLevel(usedBytes: Long, quotaBytes: Long): String {
            if (quotaBytes <= 0L) return "ok"
            val pct = Rational.of(BigInteger.valueOf(usedBytes), BigInteger.valueOf(quotaBytes))
                .mulInt(100L)
                .roundJs()
            return when {
                pct >= BigInteger.valueOf(QUOTA_CRIT_PCT.toLong()) -> "crit"
                pct >= BigInteger.valueOf(QUOTA_WARN_PCT.toLong()) -> "warn"
                else -> "ok"
            }
        }
    }

    // ==================== 3. Bundled Official Iranian Holidays (§5.15.4) ====================

    object OfficialHolidays {
        private data class LunarHolidaySeed(val jm: Int, val jd: Int, val title: String)

        private val LUNAR_SEEDS_BY_JALALI_YEAR: Map<Int, List<LunarHolidaySeed>> = mapOf(
            1403 to listOf(
                LunarHolidaySeed(1, 11, "شهادت حضرت علی (ع)"),
                LunarHolidaySeed(1, 22, "عید سعید فطر"),
                LunarHolidaySeed(1, 23, "تعطیل عید فطر"),
                LunarHolidaySeed(2, 15, "شهادت امام جعفر صادق (ع)"),
                LunarHolidaySeed(3, 28, "عید سعید قربان"),
                LunarHolidaySeed(4, 5, "عید سعید غدیر خم"),
                LunarHolidaySeed(4, 25, "تاسوعای حسینی"),
                LunarHolidaySeed(4, 26, "عاشورای حسینی"),
                LunarHolidaySeed(6, 4, "اربعین حسینی"),
                LunarHolidaySeed(6, 12, "رحلت پیامبر اکرم (ص) و شهادت امام حسن (ع)"),
                LunarHolidaySeed(6, 14, "شهادت امام رضا (ع)"),
                LunarHolidaySeed(6, 22, "شهادت امام حسن عسکری (ع)"),
                LunarHolidaySeed(6, 31, "میلاد پیامبر اکرم (ص) و امام جعفر صادق (ع)"),
                LunarHolidaySeed(9, 15, "شهادت حضرت فاطمه زهرا (س)"),
                LunarHolidaySeed(10, 25, "ولادت امام علی (ع)"),
                LunarHolidaySeed(11, 9, "مبعث پیامبر اکرم (ص)"),
                LunarHolidaySeed(11, 26, "ولادت حضرت مهدی (عج)")
            ),
            1404 to listOf(
                LunarHolidaySeed(1, 2, "شهادت حضرت علی (ع)"),
                LunarHolidaySeed(1, 11, "عید سعید فطر"),
                LunarHolidaySeed(1, 12, "تعطیل عید فطر"),
                LunarHolidaySeed(2, 4, "شهادت امام جعفر صادق (ع)"),
                LunarHolidaySeed(3, 16, "عید سعید قربان"),
                LunarHolidaySeed(3, 24, "عید سعید غدیر خم"),
                LunarHolidaySeed(4, 14, "تاسوعای حسینی"),
                LunarHolidaySeed(4, 15, "عاشورای حسینی"),
                LunarHolidaySeed(5, 23, "اربعین حسینی"),
                LunarHolidaySeed(5, 31, "رحلت پیامبر اکرم (ص) و شهادت امام حسن (ع)"),
                LunarHolidaySeed(6, 2, "شهادت امام رضا (ع)"),
                LunarHolidaySeed(6, 10, "شهادت امام حسن عسکری (ع)"),
                LunarHolidaySeed(6, 19, "میلاد پیامبر اکرم (ص) و امام جعفر صادق (ع)"),
                LunarHolidaySeed(9, 3, "شهادت حضرت فاطمه زهرا (س)"),
                LunarHolidaySeed(10, 13, "ولادت امام علی (ع)"),
                LunarHolidaySeed(10, 27, "مبعث پیامبر اکرم (ص)"),
                LunarHolidaySeed(11, 15, "ولادت حضرت مهدی (عج)"),
                LunarHolidaySeed(12, 20, "شهادت حضرت علی (ع)"),
                LunarHolidaySeed(12, 29, "عید سعید فطر")
            ),
            1405 to listOf(
                LunarHolidaySeed(1, 1, "تعطیل عید فطر"),
                LunarHolidaySeed(1, 24, "شهادت امام جعفر صادق (ع)"),
                LunarHolidaySeed(3, 6, "عید سعید قربان"),
                LunarHolidaySeed(3, 14, "عید سعید غدیر خم"),
                LunarHolidaySeed(4, 3, "تاسوعای حسینی"),
                LunarHolidaySeed(4, 4, "عاشورای حسینی"),
                LunarHolidaySeed(5, 13, "اربعین حسینی"),
                LunarHolidaySeed(5, 21, "رحلت پیامبر اکرم (ص) و شهادت امام حسن (ع)"),
                LunarHolidaySeed(5, 23, "شهادت امام رضا (ع)"),
                LunarHolidaySeed(6, 1, "شهادت امام حسن عسکری (ع)"),
                LunarHolidaySeed(6, 10, "میلاد پیامبر اکرم (ص) و امام جعفر صادق (ع)"),
                LunarHolidaySeed(8, 22, "شهادت حضرت فاطمه زهرا (س)"),
                LunarHolidaySeed(10, 2, "ولادت امام علی (ع)"),
                LunarHolidaySeed(10, 16, "مبعث پیامبر اکرم (ص)"),
                LunarHolidaySeed(11, 4, "ولادت حضرت مهدی (عج)"),
                LunarHolidaySeed(12, 9, "شهادت حضرت علی (ع)"),
                LunarHolidaySeed(12, 18, "عید سعید فطر"),
                LunarHolidaySeed(12, 19, "تعطیل عید فطر")
            )
        )

        fun hasYearCoverage(jy: Int): Boolean = LUNAR_SEEDS_BY_JALALI_YEAR.containsKey(jy)

        private val LUNAR_MAP_CACHE = java.util.concurrent.ConcurrentHashMap<Int, Map<String, String>>()

        fun lunarMapForJalaliYear(jy: Int): Map<String, String> {
            return LUNAR_MAP_CACHE.getOrPut(jy) {
                val seeds = LUNAR_SEEDS_BY_JALALI_YEAR[jy] ?: return@getOrPut emptyMap()
                val out = LinkedHashMap<String, String>(seeds.size)
                for (s in seeds) {
                    if (s.jd <= JalaliCalendar.jalaaliMonthLength(jy, s.jm)) {
                        val jdn = JalaliCalendar.j2d(jy, s.jm, s.jd)
                        val iso = JalaliCalendar.jdnToGregIso(jdn)
                        out[iso] = if (out.containsKey(iso)) "${out[iso]} / ${s.title}" else s.title
                    }
                }
                out
            }
        }

        fun lunarMapForIsoDate(iso: String): Map<String, String> {
            val g = JalaliCalendar.parseGregIso(iso) ?: return emptyMap()
            val j = JalaliCalendar.d2j(g.jdn)
            return lunarMapForJalaliYear(j.jy)
        }

        fun officialHolidaysForJalaliYear(jy: Int): List<DomainHoliday> {
            val byIso = LinkedHashMap<String, MutableList<String>>()
            for ((md, title) in JalaliCalendar.FIXED_SOLAR_HOLIDAYS) {
                if (md.second <= JalaliCalendar.jalaaliMonthLength(jy, md.first)) {
                    val iso = JalaliCalendar.jdnToGregIso(JalaliCalendar.j2d(jy, md.first, md.second))
                    byIso.getOrPut(iso) { ArrayList() }.add(title)
                }
            }
            for ((iso, title) in lunarMapForJalaliYear(jy)) {
                byIso.getOrPut(iso) { ArrayList() }.add(title)
            }
            return byIso.entries
                .sortedBy { it.key }
                .map { (iso, titles) -> DomainHoliday(date = iso, title = titles.distinct().joinToString(" / ")) }
        }

        /**
         * Returns combined holiday label for calendar tooltips / banners.
         * Spec rule: When both an official holiday and a custom holiday fall on the same date,
         * labels both with "رسمی، دلخواه".
         */
        fun combinedHolidayInfo(
            iso: String,
            customHolidays: List<DomainHoliday> = emptyList()
        ): Pair<String, String?> {
            val g = JalaliCalendar.parseGregIso(iso) ?: return "" to null
            val j = JalaliCalendar.d2j(g.jdn)
            val wd = ((g.jdn % 7) + 7 + 2) % 7
            val customTitle = customHolidays.firstOrNull { it.date == iso }?.title?.trim().orEmpty()
            val solar = JalaliCalendar.FIXED_SOLAR_HOLIDAYS[j.jm to j.jd]
            val lunar = lunarMapForJalaliYear(j.jy)[iso]
            val officialTitle = listOfNotNull(solar, lunar).distinct().joinToString(" / ")
            val isOfficial = officialTitle.isNotEmpty()
            val isCustom = customTitle.isNotEmpty()

            return when {
                isOfficial && isCustom -> "رسمی، دلخواه" to "$officialTitle — $customTitle"
                isOfficial -> "رسمی" to officialTitle
                isCustom -> "دلخواه" to customTitle
                wd == 6 -> "جمعه" to "جمعه"
                else -> "" to null
            }
        }
    }

    // ==================== 4. Audit Diff & Revert Conflicts (§5.3.2) ====================

    data class FieldDiff(
        val key: String,
        val label: String,
        val beforeValue: String,
        val afterValue: String
    )

    private val diffJson = Json { ignoreUnknownKeys = true }

    private val FIELD_LABELS_FA: Map<String, String> = mapOf(
        "name" to "نام",
        "role" to "نقش",
        "type" to "نوع",
        "workFactor" to "ضریب کارکرد",
        "overtimeFactor" to "ضریب اضافه‌کاری",
        "absentPenalty" to "جریمه غیبت",
        "profitBasis" to "مبنای سود",
        "baseHalfHours" to "ساعت روز کامل",
        "locked" to "وضعیت قفل",
        "active" to "وضعیت فعال",
        "date" to "تاریخ",
        "dateFrom" to "از تاریخ",
        "dateTo" to "تا تاریخ",
        "receivedDate" to "تاریخ دریافت",
        "effectiveDate" to "تاریخ اعمال",
        "amount" to "مبلغ",
        "rate" to "نرخ دستمزد",
        "description" to "شرح",
        "categoryId" to "دسته‌بندی",
        "payerId" to "پرداخت‌کننده",
        "userId" to "شخص",
        "fromId" to "از اوستا",
        "toId" to "به اوستا",
        "kind" to "نوع رکورد",
        "payoutMode" to "شیوه پرداخت",
        "method" to "روش پرداخت",
        "checkStatus" to "وضعیت چک",
        "halfHours" to "نیم‌ساعت کارکرد",
        "note" to "توضیح",
        "phone" to "تلفن",
        "voidedAt" to "تاریخ ابطال",
        "deletedAt" to "تاریخ حذف"
    )

    private val IGNORED_DIFF_KEYS = setOf("seq", "updatedAt", "createdAt", "createdBy", "voidedBy", "projectId")

    fun diffSnapshots(
        beforeJson: String?,
        afterJson: String?,
        usersById: Map<String, String> = emptyMap(),
        categoriesById: Map<String, String> = emptyMap()
    ): List<FieldDiff> {
        val beforeObj = beforeJson?.let { runCatching { diffJson.decodeFromString<JsonObject>(it) }.getOrNull() } ?: JsonObject(emptyMap())
        val afterObj = afterJson?.let { runCatching { diffJson.decodeFromString<JsonObject>(it) }.getOrNull() } ?: JsonObject(emptyMap())
        val allKeys = (beforeObj.keys + afterObj.keys)
            .filter { it !in IGNORED_DIFF_KEYS }
            .distinct()

        fun formatVal(key: String, raw: String?): String {
            if (raw.isNullOrBlank() || raw == "null") return "—"
            return when (key) {
                "amount", "rate", "defaultWage" -> {
                    val v = raw.toLongOrNull()
                    if (v != null) "${ExactMath.formatMoneyFa(v)} تومان" else ExactMath.toFaDigits(raw)
                }
                "date", "dateFrom", "dateTo", "receivedDate", "effectiveDate" -> {
                    if (JalaliCalendar.isValidGregIso(raw)) JalaliCalendar.formatJalali(raw) else ExactMath.toFaDigits(raw)
                }
                "userId", "fromId", "toId", "payerId" -> {
                    when (raw) {
                        DomainConstants.SHARED -> "صندوق مشترک"
                        DomainConstants.FUND -> "صندوق کارگاه"
                        else -> usersById[raw] ?: raw
                    }
                }
                "categoryId" -> categoriesById[raw] ?: raw
                "method" -> DomainStrings.PAY_METHOD_LABEL[raw] ?: raw
                "checkStatus" -> DomainStrings.CHECK_STATUS_LABEL[raw] ?: raw
                "type" -> DomainStrings.USER_TYPE_LABEL[raw] ?: raw
                "kind" -> when (raw) {
                    "FULL" -> "روز کامل"
                    "HALF" -> "نصفه"
                    "ABSENT" -> "غایب"
                    "HOURS" -> "ساعتی"
                    else -> DomainStrings.ADJ_KIND_LABEL[raw]
                        ?: DomainStrings.TRF_KIND_LABEL[raw]
                        ?: raw
                }
                "payoutMode" -> when (raw) {
                    "master_share" -> "از سهم اوستا"
                    "master_job" -> "از روی کار"
                    else -> "پرسنل"
                }
                "active", "locked" -> if (raw == "true") "بله" else "خیر"
                "halfHours" -> {
                    val hh = raw.toIntOrNull()
                    if (hh != null) "${ExactMath.toFaDigits(hh / 2)}${if (hh % 2 == 1) "٫۵" else ""} ساعت"
                    else ExactMath.toFaDigits(raw)
                }
                "voidedAt", "deletedAt" -> "دارد"
                else -> ExactMath.toFaDigits(raw)
            }
        }

        val diffs = ArrayList<FieldDiff>()
        for (k in allKeys) {
            val bRaw = beforeObj[k]?.jsonPrimitive?.content
            val aRaw = afterObj[k]?.jsonPrimitive?.content
            if (bRaw == aRaw) continue
            diffs.add(
                FieldDiff(
                    key = k,
                    label = FIELD_LABELS_FA[k] ?: k,
                    beforeValue = formatVal(k, bRaw),
                    afterValue = formatVal(k, aRaw)
                )
            )
        }
        return diffs
    }

    /**
     * Checks whether newer commits exist for the same entity after [target]'s timestamp/id.
     * Used to warn operators before reverting an older commit.
     */
    fun revertConflicts(
        target: DomainAuditEntry,
        allAuditEntries: List<DomainAuditEntry>
    ): List<DomainAuditEntry> = allAuditEntries.filter { other ->
        other.id != target.id &&
            other.projectId == target.projectId &&
            other.entity == target.entity &&
            other.entityId == target.entityId &&
            other.at > target.at
    }

    // ==================== 5. Destructive Impact Preview (§5.3.6) ====================

    data class EntityDeleteImpact(
        val totalAffected: Int,
        val details: List<String>
    )

    fun computeUserDeleteImpact(agg: ProjectAggregate, userId: String): EntityDeleteImpact {
        val attCount = agg.attendance.count { it.voidedAt == null && it.userId == userId }
        val wageCount = agg.wages.count { it.voidedAt == null && it.userId == userId }
        val expCount = agg.expenses.count { it.voidedAt == null && it.payerId == userId }
        val payCount = agg.payouts.count { it.voidedAt == null && (it.userId == userId || it.payerId == userId) }
        val trfCount = agg.transfers.count { it.voidedAt == null && (it.fromId == userId || it.toId == userId) }
        val adjCount = agg.adjustments.count { it.voidedAt == null && it.userId == userId }
        val total = attCount + wageCount + expCount + payCount + trfCount + adjCount
        val lines = buildList {
            if (attCount > 0) add("${ExactMath.toFaDigits(attCount)} ردیف حضور و غیاب")
            if (wageCount > 0) add("${ExactMath.toFaDigits(wageCount)} نرخ دستمزد")
            if (expCount > 0) add("${ExactMath.toFaDigits(expCount)} هزینه شخصی")
            if (payCount > 0) add("${ExactMath.toFaDigits(payCount)} پرداختی/دریافتی")
            if (trfCount > 0) add("${ExactMath.toFaDigits(trfCount)} انتقال/مساعده")
            if (adjCount > 0) add("${ExactMath.toFaDigits(adjCount)} تعدیل حساب")
        }
        return EntityDeleteImpact(totalAffected = total, details = lines)
    }

    fun computeProjectDeleteImpact(agg: ProjectAggregate): EntityDeleteImpact {
        val usersCount = agg.users.count { it.deletedAt == null }
        val attCount = agg.attendance.count { it.voidedAt == null }
        val expCount = agg.expenses.count { it.voidedAt == null }
        val recCount = agg.receipts.count { it.voidedAt == null }
        val payCount = agg.payouts.count { it.voidedAt == null }
        val lockedPeriods = agg.periods.count { it.status == "locked" }
        val total = usersCount + attCount + expCount + recCount + payCount
        val lines = buildList {
            if (usersCount > 0) add("${ExactMath.toFaDigits(usersCount)} پرسنل")
            if (attCount > 0) add("${ExactMath.toFaDigits(attCount)} حضور")
            if (expCount > 0) add("${ExactMath.toFaDigits(expCount)} هزینه")
            if (recCount > 0) add("${ExactMath.toFaDigits(recCount)} دریافتی")
            if (payCount > 0) add("${ExactMath.toFaDigits(payCount)} پرداختی")
            if (lockedPeriods > 0) add("${ExactMath.toFaDigits(lockedPeriods)} دوره قفل‌شده")
        }
        return EntityDeleteImpact(totalAffected = total, details = lines)
    }

    fun computeCategoryUsageCount(agg: ProjectAggregate, categoryId: String): Int =
        agg.expenses.count { it.voidedAt == null && it.categoryId == categoryId }
}
