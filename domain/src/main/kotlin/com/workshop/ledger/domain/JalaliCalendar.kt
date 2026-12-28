package com.workshop.ledger.domain

import java.time.LocalDate
import java.time.ZoneId

/**
 * Pure Integer Jalali <-> Gregorian Calendar Engine (j2d, d2j, g2d, d2g, jalCal).
 * Matches Kazimierz M. Borkowski / Stayar v2 §7 across leap boundaries (1399, 1403, 30 Esfand).
 */
object JalaliCalendar {
    private val BREAKS = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210, 1635,
        2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
    )

    val JALALI_MONTH_NAMES = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    val JALALI_WEEKDAYS_SHORT = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

    val JALALI_WEEKDAYS_FULL = listOf(
        "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه"
    )

    // Fixed solar holidays (Decision D11 — rule-based solar dates, zero invented lunar dates)
    val FIXED_SOLAR_HOLIDAYS: Map<Pair<Int, Int>, String> = mapOf(
        (1 to 1) to "عید نوروز",
        (1 to 2) to "عید نوروز",
        (1 to 3) to "عید نوروز",
        (1 to 4) to "عید نوروز",
        (1 to 12) to "روز جمهوری اسلامی",
        (1 to 13) to "روز طبیعت",
        (3 to 14) to "رحلت امام خمینی",
        (3 to 15) to "قیام ۱۵ خرداد",
        (11 to 22) to "پیروزی انقلاب اسلامی",
        (12 to 29) to "ملی شدن صنعت نفت"
    )

    data class JalCalResult(val leap: Int, val gy: Int, val march: Int)
    data class JDate(val jy: Int, val jm: Int, val jd: Int)
    data class GDate(val gy: Int, val gm: Int, val gd: Int)
    data class ParsedGreg(val gy: Int, val gm: Int, val gd: Int, val jdn: Int)
    data class ParsedJal(val jy: Int, val jm: Int, val jd: Int, val jdn: Int)
    data class JalaliMonthDayCell(
        val jd: Int,
        val iso: String,
        val weekdayIdx: Int,
        val isHoliday: Boolean = false,
        val holidayTitle: String? = null
    )
    data class JalaliMonthGrid(val leadingBlanks: Int, val days: List<JalaliMonthDayCell>)

    private fun div(a: Int, b: Int): Int = a / b
    private fun mod(a: Int, b: Int): Int = a - (a / b) * b

    fun jalCal(jy: Int, withoutLeap: Boolean = false): JalCalResult {
        val bl = BREAKS.size
        val gy = jy + 621
        var leapJ = -14
        var jp = BREAKS[0]
        require(jy >= jp && jy < BREAKS[bl - 1]) { "Invalid Jalali year: $jy" }

        var jump = 0
        for (i in 1 until bl) {
            val jm = BREAKS[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ = leapJ + div(jump, 33) * 8 + div(mod(jump, 33), 4)
            jp = jm
        }
        var n = jy - jp
        leapJ = leapJ + div(n, 33) * 8 + div(mod(n, 33) + 3, 4)
        if (mod(jump, 33) == 4 && jump - n == 4) {
            leapJ += 1
        }
        val leapG = div(gy, 4) - div((div(gy, 100) + 1) * 3, 4) - 150
        val march = 20 + leapJ - leapG

        if (withoutLeap) return JalCalResult(0, gy, march)

        if (jump - n < 6) {
            n = n - jump + div(jump + 4, 33) * 33
        }
        var leap = mod(mod(n + 1, 33) - 1, 4)
        if (leap == -1) leap = 4
        return JalCalResult(leap, gy, march)
    }

    fun isLeapJalaaliYear(jy: Int): Boolean = jalCal(jy, false).leap == 0

    fun jalaaliMonthLength(jy: Int, jm: Int): Int = when {
        jm <= 6 -> 31
        jm <= 11 -> 30
        else -> if (isLeapJalaaliYear(jy)) 30 else 29
    }

    fun jalaliMonthLength(jy: Int, jm: Int): Int = jalaaliMonthLength(jy, jm)

    fun monthName(jm: Int): String = JALALI_MONTH_NAMES.getOrElse(jm - 1) { "" }

    fun jdnToGregIso(jdn: Int): String {
        val g = d2g(jdn)
        return "${pad4(g.gy)}-${pad2(g.gm)}-${pad2(g.gd)}"
    }

    fun g2d(gy: Int, gm: Int, gd: Int): Int {
        var d = div((gy + div(gm - 8, 6) + 100100) * 1461, 4) +
            div(153 * mod(gm + 9, 12) + 2, 5) +
            gd - 34840408
        d = d - div(div(gy + 100100 + div(gm - 8, 6), 100) * 3, 4) + 752
        return d
    }

    fun d2g(jdn: Int): GDate {
        var j = 4 * jdn + 139361631
        j = j + div(div(4 * jdn + 183187720, 146097) * 3, 4) * 4 - 3908
        val i = div(mod(j, 1461), 4) * 5 + 308
        val gd = div(mod(i, 153), 5) + 1
        val gm = mod(div(i, 153), 12) + 1
        val gy = div(j, 1461) - 100100 + div(8 - gm, 6)
        return GDate(gy, gm, gd)
    }

    fun j2d(jy: Int, jm: Int, jd: Int): Int {
        val r = jalCal(jy, true)
        return g2d(r.gy, 3, r.march) + (jm - 1) * 31 - div(jm, 7) * (jm - 7) + jd - 1
    }

    fun d2j(jdn: Int): JDate {
        val gy = d2g(jdn).gy
        var jy = gy - 621
        val r = jalCal(jy, false)
        val jdn1f = g2d(gy, 3, r.march)
        var k = jdn - jdn1f
        if (k >= 0) {
            if (k <= 185) {
                val jm = 1 + div(k, 31)
                val jd = mod(k, 31) + 1
                return JDate(jy, jm, jd)
            } else {
                k -= 186
            }
        } else {
            jy -= 1
            k += 179
            if (r.leap == 1) k += 1
        }
        val jm = 7 + div(k, 30)
        val jd = mod(k, 30) + 1
        return JDate(jy, jm, jd)
    }

    private fun pad2(n: Int): String = n.toString().padStart(2, '0')
    private fun pad4(n: Int): String = n.toString().padStart(4, '0')

    private fun parseAsciiDigits(s: String, start: Int, count: Int): Int {
        var v = 0
        var i = start
        val end = start + count
        while (i < end) {
            val d = s[i].code - 48
            if (d < 0 || d > 9) return -1
            v = v * 10 + d
            i++
        }
        return v
    }

    private fun validateGreg(gy: Int, gm: Int, gd: Int): ParsedGreg? {
        if (gy < 1900 || gy > 2200 || gm < 1 || gm > 12 || gd < 1 || gd > 31) return null
        val jdn = g2d(gy, gm, gd)
        val round = d2g(jdn)
        if (round.gy != gy || round.gm != gm || round.gd != gd) return null
        return ParsedGreg(gy, gm, gd, jdn)
    }

    fun parseGregIso(iso: String?): ParsedGreg? {
        if (iso.isNullOrBlank()) return null
        // Fast path: canonical ASCII "YYYY-MM-DD" — no Regex, no digit-conversion allocation.
        if (iso.length == 10 && iso[4] == '-' && iso[7] == '-') {
            val gy = parseAsciiDigits(iso, 0, 4)
            val gm = parseAsciiDigits(iso, 5, 2)
            val gd = parseAsciiDigits(iso, 8, 2)
            if (gy >= 0 && gm >= 0 && gd >= 0) return validateGreg(gy, gm, gd)
        }
        // Slow path: Persian/Arabic digits or surrounding whitespace.
        val s = ExactMath.toEnDigits(iso).trim()
        if (s.length != 10 || s[4] != '-' || s[7] != '-') return null
        val gy = parseAsciiDigits(s, 0, 4)
        val gm = parseAsciiDigits(s, 5, 2)
        val gd = parseAsciiDigits(s, 8, 2)
        if (gy < 0 || gm < 0 || gd < 0) return null
        return validateGreg(gy, gm, gd)
    }

    fun isValidGregIso(iso: String?): Boolean = parseGregIso(iso) != null

    private fun isJalaliSeparator(c: Char): Boolean = c == '/' || c == '-' || c == '.'

    fun parseJalaliString(jal: String?): ParsedJal? {
        if (jal.isNullOrBlank()) return null
        val trimmed = if (jal[0] > ' ' && jal[jal.length - 1] > ' ') jal else jal.trim()
        val s = ExactMath.toEnDigits(trimmed)
        val n = s.length
        if (n < 8) return null
        // ^(\d{4})[/\-."](\d{1,2})[/\-. "](\d{1,2})$ — manual scan, same accepted language.
        val jy = parseAsciiDigits(s, 0, 4)
        if (jy < 0) return null
        if (!isJalaliSeparator(s[4])) return null
        var p = 5
        var jm = 0
        var digits = 0
        while (p < n && !isJalaliSeparator(s[p])) {
            val d = s[p].code - 48
            if (d < 0 || d > 9 || digits >= 2) return null
            jm = jm * 10 + d
            digits++
            p++
        }
        if (digits == 0 || p >= n) return null
        p++
        var jd = 0
        digits = 0
        while (p < n) {
            val d = s[p].code - 48
            if (d < 0 || d > 9 || digits >= 2) return null
            jd = jd * 10 + d
            digits++
            p++
        }
        if (digits == 0) return null
        if (jy < 1300 || jy > 1550 || jm < 1 || jm > 12 || jd < 1) return null
        if (jd > jalaaliMonthLength(jy, jm)) return null
        val jdn = j2d(jy, jm, jd)
        return ParsedJal(jy, jm, jd, jdn)
    }

    /**
     * Stayar v2 §7 parseJalaliText:
     * accepts Persian/Arabic/Latin digits, separators '/', '-', '.', years 1300..1500, rejects invalid leap dates e.g. 1400/12/30.
     * Returns Gregorian ISO YYYY-MM-DD or null.
     */
    fun parseJalaliText(raw: String?): String? {
        val parsed = parseJalaliString(raw) ?: return null
        if (parsed.jy !in 1300..1500) return null
        val g = d2g(parsed.jdn)
        return "${pad4(g.gy)}-${pad2(g.gm)}-${pad2(g.gd)}"
    }

    fun normalizeToGregIso(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val en = ExactMath.toEnDigits(raw).trim()
        val asGreg = parseGregIso(en)
        if (asGreg != null && asGreg.gy >= 1950) {
            return "${pad4(asGreg.gy)}-${pad2(asGreg.gm)}-${pad2(asGreg.gd)}"
        }
        val asJal = parseJalaliString(en)
        if (asJal != null) {
            val g = d2g(asJal.jdn)
            return "${pad4(g.gy)}-${pad2(g.gm)}-${pad2(g.gd)}"
        }
        return ""
    }

    fun gregIsoToJalaliLatin(iso: String?): String {
        val g = parseGregIso(iso) ?: return ""
        val j = d2j(g.jdn)
        return "${pad4(j.jy)}/${pad2(j.jm)}/${pad2(j.jd)}"
    }

    /**
     * Computed Jalali weekday index in 0..6 (0=شنبه .. 6=جمعه).
     * Never hard-coded: (JDN + 2) mod 7.
     */
    fun jalaliWeekday(iso: String?): Int? {
        val g = parseGregIso(iso) ?: return null
        return ((g.jdn % 7) + 7 + 2) % 7
    }

    fun formatJalali(iso: String?, style: String = "short"): String =
        if (style == "full") formatJalaliVerbose(iso) else formatJalaliDisplay(iso)

    fun formatJalaliDisplay(iso: String?): String {
        if (iso.isNullOrBlank()) return "—"
        val lat = gregIsoToJalaliLatin(iso)
        return if (lat.isEmpty()) ExactMath.toFaDigits(iso) else ExactMath.toFaDigits(lat)
    }

    fun formatJalaliVerbose(iso: String?): String {
        if (iso.isNullOrBlank()) return "—"
        val g = parseGregIso(iso) ?: return ExactMath.toFaDigits(iso)
        val j = d2j(g.jdn)
        val wdIdx = ((g.jdn % 7) + 7 + 2) % 7
        val wd = JALALI_WEEKDAYS_FULL[wdIdx]
        val monthName = JALALI_MONTH_NAMES[j.jm - 1]
        return "$wd ${ExactMath.toFaDigits(j.jd)} $monthName ${ExactMath.toFaDigits(j.jy)}"
    }

    fun jalaliToGregIso(jal: String?): String {
        val parsed = parseJalaliString(jal) ?: return ""
        val g = d2g(parsed.jdn)
        return "${pad4(g.gy)}-${pad2(g.gm)}-${pad2(g.gd)}"
    }

    fun todayGregIso(zoneId: ZoneId = ZoneId.systemDefault()): String =
        LocalDate.now(zoneId).toString()

    fun addDaysGregIso(iso: String, deltaDays: Int): String {
        val g = parseGregIso(iso) ?: return iso
        val t = d2g(g.jdn + deltaDays)
        return "${pad4(t.gy)}-${pad2(t.gm)}-${pad2(t.gd)}"
    }

    fun monthStartGregIso(iso: String): String {
        val g = parseGregIso(iso) ?: return iso
        val j = d2j(g.jdn)
        return jdnToGregIso(j2d(j.jy, j.jm, 1))
    }

    fun diffDaysGregIso(aIso: String, bIso: String): Int? {
        val a = parseGregIso(aIso) ?: return null
        val b = parseGregIso(bIso) ?: return null
        return b.jdn - a.jdn
    }

    fun daysBetweenInclusive(fromIso: String, toIso: String): Int? {
        val diff = diffDaysGregIso(fromIso, toIso) ?: return null
        return if (diff < 0) null else diff + 1
    }

    fun holidayTitle(
        iso: String,
        customHolidays: List<DomainHoliday> = emptyList(),
        lunarHolidaysByIso: Map<String, String> = emptyMap()
    ): String? {
        val g = parseGregIso(iso) ?: return null
        val custom = customHolidays.firstOrNull { it.date == iso }?.title
        if (!custom.isNullOrBlank()) return custom
        val lunar = lunarHolidaysByIso[iso]
        if (!lunar.isNullOrBlank()) return lunar
        val j = d2j(g.jdn)
        val solar = FIXED_SOLAR_HOLIDAYS[j.jm to j.jd]
        if (solar != null) return solar
        val wd = ((g.jdn % 7) + 7 + 2) % 7
        return if (wd == 6) "جمعه" else null
    }

    fun isHolidayOrFriday(
        iso: String,
        customHolidays: List<DomainHoliday> = emptyList(),
        lunarHolidaysByIso: Map<String, String> = emptyMap()
    ): Boolean = holidayTitle(iso, customHolidays, lunarHolidaysByIso) != null

    fun buildJalaliMonthCells(
        jy: Int,
        jm: Int,
        customHolidays: List<DomainHoliday> = emptyList(),
        lunarHolidaysByIso: Map<String, String> = emptyMap()
    ): JalaliMonthGrid {
        val len = jalaaliMonthLength(jy, jm)
        val firstJdn = j2d(jy, jm, 1)
        val firstWd = ((firstJdn % 7) + 7 + 2) % 7
        val days = ArrayList<JalaliMonthDayCell>(len)
        for (d in 1..len) {
            val g = d2g(firstJdn + (d - 1))
            val iso = "${pad4(g.gy)}-${pad2(g.gm)}-${pad2(g.gd)}"
            val wd = (firstWd + d - 1) % 7
            val hTitle = holidayTitle(iso, customHolidays, lunarHolidaysByIso)
            days.add(
                JalaliMonthDayCell(
                    jd = d,
                    iso = iso,
                    weekdayIdx = wd,
                    isHoliday = hTitle != null,
                    holidayTitle = hTitle
                )
            )
        }
        return JalaliMonthGrid(leadingBlanks = firstWd, days = days)
    }
}
