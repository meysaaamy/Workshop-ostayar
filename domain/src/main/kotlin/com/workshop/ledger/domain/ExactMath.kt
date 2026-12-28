package com.workshop.ledger.domain

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/**
 * Pure Exact Financial & Decimal Math Engine for Stayar v2 (استایار).
 * STRICT RULE: Zero IEEE-754 Float/Double operations in any financial calculation path.
 */
object ExactMath {
    val B0: BigInteger = BigInteger.ZERO
    val B1: BigInteger = BigInteger.ONE
    val B2: BigInteger = BigInteger.valueOf(2L)
    val B8: BigInteger = BigInteger.valueOf(8L)
    val B10: BigInteger = BigInteger.TEN
    val B100: BigInteger = BigInteger.valueOf(100L)
    val B1000: BigInteger = BigInteger.valueOf(1000L)
    val BN1: BigInteger = BigInteger.valueOf(-1L)

    const val MAX_MONEY: Long = DomainConstants.MAX_MONEY
    val MAX_MONEY_BI: BigInteger = BigInteger.valueOf(MAX_MONEY)
    const val MAX_HOURS: Int = DomainConstants.MAX_HOURS
    const val BASE_HOURS: Int = 8

    private val FA_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun pow10BigInt(exp: Int): BigInteger {
        if (exp <= 0) return B1
        var res = B1
        repeat(exp) {
            res = res.multiply(B10)
        }
        return res
    }

    fun toEnDigits(input: String): String {
        // Fast path: pure ASCII/Latin input needs no conversion and no allocation.
        var needsConversion = false
        for (ch in input) {
            val code = ch.code
            if (code in 0x06F0..0x06F9 || code in 0x0660..0x0669) {
                needsConversion = true
                break
            }
        }
        if (!needsConversion) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val code = ch.code
            when {
                code in 0x06F0..0x06F9 -> sb.append((code - 0x06F0 + 48).toChar())
                code in 0x0660..0x0669 -> sb.append((code - 0x0660 + 48).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private val WS_RUN_REGEX = Regex("\\s+")
    private val NON_DIGIT_RUN_REGEX = Regex("[^0-9]+")
    private val TOMAN_SUFFIX_REGEX = Regex("(?:\\s*تومان)?$")
    private val MAGNITUDE_EXPR_REGEX = Regex("^([0-9.٫]+)\\s*(هزار|میلیون|میلیارد)$")
    private val PLAIN_UNSIGNED_DECIMAL_REGEX = Regex("^\\d+(?:\\.\\d+)?$")
    internal val DECIMAL_SEPARATORS_REGEX = Regex("[٬،,\\s]")
    internal val SIGNED_DECIMAL_REGEX = Regex("^([+-])?(\\d+)(?:\\.(\\d+))?$")

    /** Inserts [sep] every 3 digits from the right of an unsigned ASCII digit string. */
    private fun groupThousands(latinDigits: String, sep: Char): String {
        val len = latinDigits.length
        if (len <= 3) return latinDigits
        val firstGroup = len % 3
        val sb = StringBuilder(len + (len - 1) / 3)
        var i = 0
        if (firstGroup > 0) {
            sb.append(latinDigits, 0, firstGroup)
            i = firstGroup
            if (i < len) sb.append(sep)
        }
        while (i < len) {
            sb.append(latinDigits, i, i + 3)
            i += 3
            if (i < len) sb.append(sep)
        }
        return sb.toString()
    }

    fun toFaDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when {
                ch in '0'..'9' -> sb.append(FA_DIGITS[ch.code - 48])
                ch == '.' -> sb.append('٫')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toFaDigits(input: Int): String = toFaDigits(input.toString())
    fun toFaDigits(input: Long): String = toFaDigits(input.toString())
    fun toFaDigits(input: BigInteger): String = toFaDigits(input.toString())

    fun floorDivBigInt(p: BigInteger, q: BigInteger): BigInteger {
        require(q > B0) { "Denominator must be positive" }
        return if (p >= B0) {
            p.divide(q)
        } else {
            p.negate().add(q).subtract(B1).divide(q).negate()
        }
    }

    /**
     * Exact JS rJ semantics: floor(x + 0.5)
     * e.g., 2.5 -> 3, -2.5 -> -2, -2.51 -> -3
     */
    fun roundJs(x: Rational): BigInteger = x.roundJs()

    fun roundJsDiv(num: BigInteger, den: BigInteger): BigInteger = Rational.of(num, den).roundJs()

    fun roundJs(x: Long): Long = x

    fun toTomanOrNull(value: BigInteger): Long? {
        if (value < BigInteger.valueOf(Long.MIN_VALUE + 1L) || value > BigInteger.valueOf(Long.MAX_VALUE)) {
            return null
        }
        return value.toLong()
    }

    fun allocate(total: Long, weights: List<Rational>): List<Long> =
        allocateBigInt(BigInteger.valueOf(total), weights).map { it.toLong() }

    fun allocate(total: Rational, weights: List<Rational>): List<Long> =
        allocateBigInt(total.roundJs(), weights).map { it.toLong() }

    /**
     * Largest Remainder Allocation (§3):
     * Sum ALWAYS equals total when weights.isNotEmpty() and sum(positive weights) > 0.
     * Negative weights are treated as zero. Tie-breaking by smaller index.
     */
    fun allocateBigInt(total: BigInteger, weights: List<Rational>): List<BigInteger> {
        val n = weights.size
        if (n == 0) return emptyList()
        var s = Rational.ZERO
        for (w in weights) {
            if (w.isPositive()) {
                s += w
            }
        }
        if (s.isZero() || total == B0) {
            return List(n) { B0 }
        }

        val sign = if (total < B0) BN1 else B1
        val absTotal = if (total < B0) total.negate() else total
        val aRat = Rational.fromInt(absTotal)

        val floors = Array<BigInteger>(n) { B0 }
        data class RemItem(val idx: Int, val frac: Rational)

        val items = ArrayList<RemItem>(n)
        var sumFloors = B0

        for (i in 0 until n) {
            val w = if (weights[i].isPositive()) weights[i] else Rational.ZERO
            val raw = (aRat * w) / s
            val fl = raw.floor()
            floors[i] = fl
            sumFloors = sumFloors.add(fl)
            items.add(RemItem(i, raw - Rational.fromInt(fl)))
        }

        val rem = absTotal.subtract(sumFloors).toInt()
        items.sortWith { a, b ->
            val cmp = b.frac.compareTo(a.frac)
            if (cmp != 0) cmp else a.idx - b.idx
        }

        for (k in 0 until minOf(rem, n)) {
            val idx = items[k].idx
            floors[idx] = floors[idx].add(B1)
        }

        return floors.map { sign.multiply(it) }
    }

    data class ParsedMoney(
        val amount: Long,
        val clamped: Boolean,
        val hadDecimals: Boolean,
        val isEmpty: Boolean,
        val formattedLatin: String,
        val formattedFa: String,
        // Stayar v2 appended fields
        val valid: Boolean = true,
        val reason: String? = null // empty | negative | syntax | range | null
    )

    data class ParsedMoneyExpr(
        val amount: Long,
        val valid: Boolean,
        val rounded: Boolean,
        val reason: String?, // empty | negative | syntax | range | null
        val formattedFa: String = ""
    )

    /**
     * Legacy-compatible parseMoney(raw) used by golden/scenarios.json parseMoneyCases.
     */
    fun parseMoney(raw: String?): ParsedMoney {
        if (raw == null) {
            return ParsedMoney(0L, clamped = false, hadDecimals = false, isEmpty = true, "", "", valid = false, reason = "empty")
        }
        var s = toEnDigits(raw)
            .replace('٫', '.')
            .replace('٬', ',')
            .replace('،', ',')
            .replace(WS_RUN_REGEX, "")

        val isNegative = s.startsWith("-")
        var hadDecimals = false
        val dotIdx = s.indexOf('.')
        if (dotIdx != -1) {
            val afterDot = s.substring(dotIdx + 1)
            if (afterDot.any { it in '0'..'9' }) {
                hadDecimals = true
            }
            s = s.substring(0, dotIdx)
        }

        val digitsOnly = s.replace(NON_DIGIT_RUN_REGEX, "").trimStart('0')
        if (digitsOnly.isEmpty()) {
            val hasZero = s.any { it in '0'..'9' }
            return ParsedMoney(
                amount = 0L,
                clamped = false,
                hadDecimals = hadDecimals,
                isEmpty = !hasZero,
                formattedLatin = if (hasZero) "0" else "",
                formattedFa = if (hasZero) "۰" else "",
                valid = hasZero && !isNegative,
                reason = if (!hasZero) "empty" else if (isNegative) "negative" else null
            )
        }

        var v = BigInteger(digitsOnly)
        var clamped = false
        if (v > MAX_MONEY_BI) {
            v = MAX_MONEY_BI
            clamped = true
        }
        val signedBi = if (isNegative) v.negate() else v
        val signedLong = signedBi.toLong()
        return ParsedMoney(
            amount = signedLong,
            clamped = clamped,
            hadDecimals = hadDecimals,
            isEmpty = false,
            formattedLatin = formatThousandsLatin(signedLong),
            formattedFa = formatMoneyFa(signedLong, showPlus = false),
            valid = !isNegative && !clamped,
            reason = if (isNegative) "negative" else if (clamped) "range" else null
        )
    }

    private val STRIP_WS_REGEX = Regex("[\\s\\u00A0\\u200C\\u200D\\u200E\\u200F\\uFEFF]+")
    private val DOTTED_THOUSANDS_REGEX = Regex("^\\d{1,3}(\\.\\d{3})+$")

    /**
     * Stayar v2 §7 parseMoney(raw, mode = "strict" | "live").
     * Negative is always invalid ('negative').
     * Dotted thousands (1.250.000, 2.500, 0.500) parse as grouped integers.
     * > MAX_MONEY: strict => invalid 'range'; live => amount=MAX_MONEY, clamped=true, valid=false, reason='range'.
     */
    fun parseMoneyV2(raw: String?, mode: String = "strict"): ParsedMoney {
        val isLive = mode == "live"
        fun invalid(reason: String, amount: Long = 0L, clamped: Boolean = false, hadDecimals: Boolean = false, isEmpty: Boolean = false): ParsedMoney =
            ParsedMoney(
                amount = amount,
                clamped = clamped,
                hadDecimals = hadDecimals,
                isEmpty = isEmpty,
                formattedLatin = if (amount > 0L) formatThousandsLatin(amount) else "",
                formattedFa = if (amount > 0L) formatMoneyFa(amount) else "",
                valid = false,
                reason = reason
            )

        if (raw == null) return invalid("empty", isEmpty = true)

        var s = toEnDigits(raw)
            .replace(STRIP_WS_REGEX, "")
            .replace("تومان", "")

        if (s.isEmpty()) return invalid("empty", isEmpty = true)

        if (s.startsWith("-") || s.startsWith("−") || s.startsWith("–")) {
            return invalid("negative")
        }
        if (s.contains('-') || s.contains('−') || s.contains('–')) {
            if (!isLive) return invalid("syntax")
            s = s.replace("-", "").replace("−", "").replace("–", "")
        }

        // Remove Persian/Arabic/Latin comma thousands separators
        s = s.replace("٬", "").replace("،", "").replace(",", "")

        var hadDecimals = false
        val hasFaDecimal = s.contains('٫')
        val intPartRaw: String

        if (hasFaDecimal) {
            if (!isLive && s.contains('.')) return invalid("syntax")
            if (isLive) s = s.replace(".", "")
            val parts = s.split('٫')
            if (parts.size > 2 && !isLive) return invalid("syntax")
            val fracCandidate = parts.drop(1).joinToString("")
            if (!isLive && !fracCandidate.all { it in '0'..'9' }) return invalid("syntax")
            if (fracCandidate.any { it in '0'..'9' }) hadDecimals = true
            intPartRaw = parts[0]
        } else if (DOTTED_THOUSANDS_REGEX.matches(s)) {
            intPartRaw = s.replace(".", "")
        } else {
            val dotCount = s.count { it == '.' }
            if (dotCount > 1) {
                if (!isLive) return invalid("syntax")
                val firstDot = s.indexOf('.')
                val before = s.substring(0, firstDot)
                val after = s.substring(firstDot + 1).replace(".", "")
                if (after.any { it in '0'..'9' }) hadDecimals = true
                intPartRaw = before
            } else if (dotCount == 1) {
                val idx = s.indexOf('.')
                val after = s.substring(idx + 1)
                if (!isLive && !after.all { it in '0'..'9' }) return invalid("syntax")
                if (after.any { it in '0'..'9' }) hadDecimals = true
                intPartRaw = s.substring(0, idx)
            } else {
                intPartRaw = s
            }
        }

        val cleanedDigits: String
        if (!isLive) {
            if (intPartRaw.any { it !in '0'..'9' }) {
                return invalid("syntax", hadDecimals = hadDecimals)
            }
            cleanedDigits = intPartRaw
        } else {
            cleanedDigits = intPartRaw.filter { it in '0'..'9' }
        }

        if (cleanedDigits.isEmpty()) {
            return if (hadDecimals) {
                // e.g. ".5" -> integer 0
                ParsedMoney(0L, clamped = false, hadDecimals = true, isEmpty = false, formattedLatin = "0", formattedFa = "۰", valid = true, reason = null)
            } else {
                invalid("empty", isEmpty = true)
            }
        }

        val trimmedDigits = cleanedDigits.trimStart('0')
        if (trimmedDigits.isEmpty()) {
            return ParsedMoney(
                amount = 0L,
                clamped = false,
                hadDecimals = hadDecimals,
                isEmpty = false,
                formattedLatin = "0",
                formattedFa = "۰",
                valid = true,
                reason = null
            )
        }

        val bi = BigInteger(trimmedDigits)
        if (bi > MAX_MONEY_BI) {
            return if (isLive) {
                invalid("range", amount = MAX_MONEY, clamped = true, hadDecimals = hadDecimals)
            } else {
                invalid("range", amount = 0L, clamped = false, hadDecimals = hadDecimals)
            }
        }

        val v = bi.toLong()
        return ParsedMoney(
            amount = v,
            clamped = false,
            hadDecimals = hadDecimals,
            isEmpty = false,
            formattedLatin = formatThousandsLatin(v),
            formattedFa = formatMoneyFa(v, showPlus = false),
            valid = true,
            reason = null
        )
    }

    /**
     * Stayar v2 §7 parseMoneyExpr: supports ONE optional magnitude word (هزار / میلیون / میلیارد)
     * plus optional "تومان". Decimal point '.' or '٫' always acts as decimal when a magnitude word is present.
     */
    fun parseMoneyExpr(raw: String?): ParsedMoneyExpr {
        if (raw.isNullOrBlank()) {
            return ParsedMoneyExpr(0L, valid = false, rounded = false, reason = "empty")
        }
        val nrm = DomainStrings.normalizeFaText(raw)
            .replace("٬", "")
            .replace("،", "")
            .replace(",", "")
        if (nrm.isEmpty()) {
            return ParsedMoneyExpr(0L, valid = false, rounded = false, reason = "empty")
        }
        if (nrm.startsWith("-") || nrm.startsWith("−") || nrm.startsWith("–")) {
            return ParsedMoneyExpr(0L, valid = false, rounded = false, reason = "negative")
        }

        val strippedUnit = nrm.replace(TOMAN_SUFFIX_REGEX, "").trim()
        val hasMag = strippedUnit.contains("هزار") || strippedUnit.contains("میلیون") || strippedUnit.contains("میلیارد")
        if (!hasMag) {
            val plain = parseMoneyV2(raw, "strict")
            return ParsedMoneyExpr(
                amount = plain.amount,
                valid = plain.valid,
                rounded = plain.hadDecimals,
                reason = plain.reason,
                formattedFa = plain.formattedFa
            )
        }

        val match = MAGNITUDE_EXPR_REGEX.matchEntire(strippedUnit)
            ?: return ParsedMoneyExpr(0L, valid = false, rounded = false, reason = "syntax")

        val numStr = match.groupValues[1].replace('٫', '.')
        if (numStr.count { it == '.' } > 1 || !PLAIN_UNSIGNED_DECIMAL_REGEX.matches(numStr)) {
            return ParsedMoneyExpr(0L, valid = false, rounded = false, reason = "syntax")
        }

        val mult = when (match.groupValues[2]) {
            "هزار" -> 1_000L
            "میلیون" -> 1_000_000L
            "میلیارد" -> 1_000_000_000L
            else -> return ParsedMoneyExpr(0L, valid = false, rounded = false, reason = "syntax")
        }

        val qVal = Rational.fromDecimalString(numStr, Rational.ZERO).mulInt(mult)
        val rounded = qVal.den != B1
        val outBi = qVal.roundJs()
        if (outBi < B0) {
            return ParsedMoneyExpr(0L, valid = false, rounded = false, reason = "negative")
        }
        if (outBi > MAX_MONEY_BI) {
            return ParsedMoneyExpr(0L, valid = false, rounded = rounded, reason = "range")
        }
        val amt = outBi.toLong()
        return ParsedMoneyExpr(
            amount = amt,
            valid = true,
            rounded = rounded,
            reason = null,
            formattedFa = formatMoneyFa(amt)
        )
    }

    fun magLabel(amount: Long): String? {
        val absBi = BigInteger.valueOf(amount).abs()
        return when {
            absBi < B1000 -> null
            absBi < BigInteger.valueOf(1_000_000L) -> "هزار"
            absBi < BigInteger.valueOf(1_000_000_000L) -> "میلیون"
            else -> "میلیارد"
        }
    }

    /**
     * compactMoneyFa(n) for |n| >= 10,000,000 (§7):
     * Uses millions with 1 decimal via rJ and drops '٫۰'; switches to 'میلیارد' when rounded millions >= 1000.
     */
    fun formatCompactMoneyFa(amount: Long): String {
        val absBi = BigInteger.valueOf(amount).abs()
        if (absBi < BigInteger.valueOf(10_000_000L)) {
            return formatMoneyFa(amount)
        }
        val sign = if (amount < 0L) "−" else ""
        val millionTenths = roundJsDiv(absBi.multiply(B10), BigInteger.valueOf(1_000_000L))
        val (tenths, unit) = if (millionTenths >= BigInteger.valueOf(10_000L)) {
            roundJsDiv(absBi.multiply(B10), BigInteger.valueOf(1_000_000_000L)) to "میلیارد"
        } else {
            millionTenths to "میلیون"
        }
        val whole = tenths.divide(B10)
        val frac = tenths.mod(B10).toInt()
        val numText = if (frac == 0) {
            toFaDigits(whole)
        } else {
            "${toFaDigits(whole)}٫${toFaDigits(frac)}"
        }
        return "$sign$numText $unit"
    }

    fun formatThousandsLatin(amount: Long): String {
        val neg = amount < 0L
        val absStr = if (amount == Long.MIN_VALUE) {
            BigInteger.valueOf(amount).negate().toString()
        } else {
            java.lang.Long.toString(if (neg) -amount else amount)
        }
        val grouped = groupThousands(absStr, ',')
        return if (neg) "-$grouped" else grouped
    }

    fun formatMoneyFa(amount: Long, showPlus: Boolean = false): String {
        val neg = amount < 0L
        val absStr = if (amount == Long.MIN_VALUE) {
            BigInteger.valueOf(amount).negate().toString()
        } else {
            java.lang.Long.toString(if (neg) -amount else amount)
        }
        val fa = toFaDigits(groupThousands(absStr, '٬'))
        return when {
            neg -> "−$fa"
            showPlus && amount > 0L -> "+$fa"
            else -> fa
        }
    }

    fun formatMoneyFa(amount: BigInteger, showPlus: Boolean = false): String {
        val neg = amount < B0
        val absStr = (if (neg) amount.negate() else amount).toString()
        val fa = toFaDigits(groupThousands(absStr, '٬'))
        return when {
            neg -> "−$fa"
            showPlus && amount > B0 -> "+$fa"
            else -> fa
        }
    }

    private val FA_ONES = arrayOf(
        "", "یک", "دو", "سه", "چهار", "پنج", "شش", "هفت", "هشت", "نه",
        "ده", "یازده", "دوازده", "سیزده", "چهارده", "پانده".let { "پانزده" }, "شانزده", "هفده", "هجده", "نوزده"
    )
    private val FA_TENS = arrayOf(
        "", "", "بیست", "سی", "چهل", "پنجاه", "شصت", "هفتاد", "هشتاد", "نود"
    )
    private val FA_HUNDREDS = arrayOf(
        "", "صد", "دویست", "سیصد", "چهارصد", "پانصد", "ششصد", "هفتصد", "هشتصد", "نهصد"
    )
    private val FA_SCALES = arrayOf("", "هزار", "میلیون", "میلیارد", "تریلیون")

    private fun chunkToFaWords(n: Int): String {
        if (n == 0) return ""
        val parts = ArrayList<String>(3)
        val h = n / 100
        val rem = n % 100
        if (h > 0) parts.add(FA_HUNDREDS[h])
        if (rem > 0) {
            if (rem < 20) {
                parts.add(FA_ONES[rem])
            } else {
                val t = rem / 10
                val o = rem % 10
                parts.add(FA_TENS[t])
                if (o > 0) parts.add(FA_ONES[o])
            }
        }
        return parts.joinToString(" و ")
    }

    fun numToFaWord(amount: Long, withUnit: Boolean = true): String =
        numToFaWord(BigInteger.valueOf(amount), withUnit)

    /**
     * Stayar v2 §7 numToFaWord: returns "" when not in 0..MAX_MONEY.
     */
    fun numToFaWordV2(amount: Long): String {
        if (amount < 0L || amount > MAX_MONEY) return ""
        return numToFaWord(amount, withUnit = true)
    }

    fun numToFaWord(amount: BigInteger, withUnit: Boolean = true): String {
        if (amount == B0) {
            return if (withUnit) "صفر تومان" else "صفر"
        }
        val neg = amount < B0
        var abs = if (neg) amount.negate() else amount
        val chunks = ArrayDeque<String>()
        var scaleIdx = 0

        while (abs > B0 && scaleIdx < FA_SCALES.size) {
            val chunk = abs.mod(B1000).toInt()
            if (chunk > 0) {
                val words = chunkToFaWords(chunk)
                val scale = FA_SCALES[scaleIdx]
                chunks.addFirst(if (scale.isNotEmpty()) "$words $scale" else words)
            }
            abs = abs.divide(B1000)
            scaleIdx++
        }

        val core = chunks.joinToString(" و ")
        val signed = if (neg) "منفی $core" else core
        return if (withUnit) "$signed تومان" else signed
    }

    /**
     * Pure integer cyrb53 hash (change-detection fingerprint for settlement plans).
     * Zero IEEE-754 operations.
     */
    fun cyrb53(input: String, seed: Long = 0L): String {
        var h1 = (0xdeadbeefL xor seed) and 0xFFFFFFFFL
        var h2 = (0x41c6ce57L xor seed) and 0xFFFFFFFFL
        for (i in input.indices) {
            val ch = input[i].code.toLong()
            h1 = imul32(h1 xor ch, 2654435761L)
            h2 = imul32(h2 xor ch, 1597334677L)
        }
        h1 = imul32(h1 xor (h1 ushr 16), 2246822507L) xor imul32(h2 xor (h2 ushr 13), 3266489909L)
        h2 = imul32(h2 xor (h2 ushr 16), 2246822507L) xor imul32(h1 xor (h1 ushr 13), 3266489909L)
        val combined = ((h2 and 0x1FFFFFL) shl 32) or (h1 and 0xFFFFFFFFL)
        return combined.toString(16).padStart(14, '0')
    }

    private fun imul32(a: Long, b: Long): Long = ((a and 0xFFFFFFFFL) * (b and 0xFFFFFFFFL)) and 0xFFFFFFFFL
}

/**
 * Exact arbitrary-precision Rational number (num / den, den > 0) backed by BigInteger.
 * Interoperates cleanly with BigDecimal for non-monetary decimals while keeping
 * exact fractional representation (e.g. 1/3, 1.333) throughout calc pipelines.
 */
class Rational private constructor(
    val num: BigInteger,
    val den: BigInteger,
    @Suppress("UNUSED_PARAMETER") normalized: Boolean
) : Comparable<Rational> {

    companion object {
        val ZERO: Rational = Rational(ExactMath.B0, ExactMath.B1, true)
        val ONE: Rational = Rational(ExactMath.B1, ExactMath.B1, true)
        val HALF: Rational = Rational(ExactMath.B1, ExactMath.B2, true)

        fun of(num: BigInteger, den: BigInteger = ExactMath.B1): Rational {
            require(den != ExactMath.B0) { "Division by zero in Rational" }
            if (num == ExactMath.B0) return ZERO
            val sign = if (den < ExactMath.B0) ExactMath.BN1 else ExactMath.B1
            val n = num.multiply(sign)
            val d = den.multiply(sign)
            val g = n.abs().gcd(d.abs())
            return Rational(n.divide(g), d.divide(g), true)
        }

        fun fromInt(n: Int): Rational = of(BigInteger.valueOf(n.toLong()), ExactMath.B1)
        fun fromInt(n: Long): Rational = of(BigInteger.valueOf(n), ExactMath.B1)
        fun fromInt(n: BigInteger): Rational = of(n, ExactMath.B1)

        fun fromBigDecimal(bd: BigDecimal): Rational {
            val stripped = bd.stripTrailingZeros()
            return if (stripped.scale() <= 0) {
                of(stripped.toBigIntegerExact(), ExactMath.B1)
            } else {
                of(stripped.unscaledValue(), ExactMath.pow10BigInt(stripped.scale()))
            }
        }

        fun fromDecimalString(raw: String?, fallback: Rational = ZERO): Rational {
            if (raw == null) return fallback
            val cleaned = ExactMath.toEnDigits(raw)
                .replace('٫', '.')
                .replace(ExactMath.DECIMAL_SEPARATORS_REGEX, "")
                .trim()
            if (cleaned.isEmpty()) return fallback
            val match = ExactMath.SIGNED_DECIMAL_REGEX.matchEntire(cleaned) ?: return fallback
            val neg = if (match.groupValues[1] == "-") ExactMath.BN1 else ExactMath.B1
            val intPart = match.groupValues[2].ifEmpty { "0" }
            val fracPart = match.groupValues[3]
            val scale = ExactMath.pow10BigInt(fracPart.length)
            val combined = BigInteger(intPart + fracPart)
            return of(neg.multiply(combined), scale)
        }

        fun fromDecimalStringStrict(raw: String?, maxDecimals: Int = 12): Rational? {
            if (raw.isNullOrBlank()) return null
            val cleaned = ExactMath.toEnDigits(raw).replace('٫', '.').trim()
            // Allocation-free validation of ^(\d+)(?:\.(\d{1,maxDecimals}))?$ semantics.
            val len = cleaned.length
            if (len == 0) return null
            var dot = -1
            var i = 0
            while (i < len) {
                val c = cleaned[i]
                if (c == '.') {
                    if (dot >= 0) return null
                    dot = i
                } else if (c < '0' || c > '9') {
                    return null
                }
                i++
            }
            val intEnd = if (dot < 0) len else dot
            if (intEnd == 0) return null
            val fracLen = if (dot < 0) 0 else len - dot - 1
            if (dot >= 0 && (fracLen == 0 || fracLen > maxDecimals)) return null
            val intPart = cleaned.substring(0, intEnd)
            val fracPart = if (dot < 0) "" else cleaned.substring(dot + 1)
            val scale = ExactMath.pow10BigInt(fracLen)
            return of(BigInteger(intPart + fracPart), scale)
        }

        fun max(a: Rational, b: Rational): Rational = if (a >= b) a else b
        fun min(a: Rational, b: Rational): Rational = if (a <= b) a else b
    }

    fun isZero(): Boolean = num == ExactMath.B0
    fun isNegative(): Boolean = num < ExactMath.B0
    fun isPositive(): Boolean = num > ExactMath.B0

    operator fun unaryMinus(): Rational = of(num.negate(), den)
    fun abs(): Rational = if (num < ExactMath.B0) of(num.negate(), den) else this

    operator fun plus(other: Rational): Rational =
        of(num.multiply(other.den).add(other.num.multiply(den)), den.multiply(other.den))

    operator fun minus(other: Rational): Rational =
        of(num.multiply(other.den).subtract(other.num.multiply(den)), den.multiply(other.den))

    operator fun times(other: Rational): Rational =
        of(num.multiply(other.num), den.multiply(other.den))

    fun mulInt(k: BigInteger): Rational = of(num.multiply(k), den)
    fun mulInt(k: Long): Rational = of(num.multiply(BigInteger.valueOf(k)), den)

    operator fun div(other: Rational): Rational =
        of(num.multiply(other.den), den.multiply(other.num))

    fun divInt(k: BigInteger): Rational = of(num, den.multiply(k))
    fun divInt(k: Long): Rational = of(num, den.multiply(BigInteger.valueOf(k)))

    override fun compareTo(other: Rational): Int =
        num.multiply(other.den).compareTo(other.num.multiply(den))

    fun floor(): BigInteger = ExactMath.floorDivBigInt(num, den)

    fun roundJs(): BigInteger =
        ExactMath.floorDivBigInt(
            ExactMath.B2.multiply(num).add(den),
            ExactMath.B2.multiply(den)
        )

    fun toBigDecimal(scale: Int = 6): BigDecimal =
        BigDecimal(num).divide(BigDecimal(den), scale, RoundingMode.HALF_UP)

    fun toDecimalString(maxDecimals: Int = 2, trimTrailingZeros: Boolean = true): String {
        if (num == ExactMath.B0) return "0"
        val neg = num < ExactMath.B0
        val absNum = if (neg) num.negate() else num
        val scale = ExactMath.pow10BigInt(maxDecimals)
        val scaled = ExactMath.B2.multiply(absNum).multiply(scale).add(den)
            .divide(ExactMath.B2.multiply(den))
        if (maxDecimals <= 0) {
            return (if (neg && scaled > ExactMath.B0) "-" else "") + scaled.toString()
        }
        val intPart = scaled.divide(scale)
        var fracPart = scaled.mod(scale).toString().padStart(maxDecimals, '0')
        if (trimTrailingZeros) {
            fracPart = fracPart.trimEnd('0')
        }
        val signStr = if (neg && (intPart > ExactMath.B0 || fracPart.isNotEmpty())) "-" else ""
        return if (fracPart.isNotEmpty()) {
            "$signStr$intPart.$fracPart"
        } else {
            "$signStr$intPart"
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Rational) return false
        return num == other.num && den == other.den
    }

    override fun hashCode(): Int = 31 * num.hashCode() + den.hashCode()

    override fun toString(): String = if (den == ExactMath.B1) num.toString() else "$num/$den"
}
