package com.workshop.ledger.ui

import androidx.compose.ui.graphics.vector.ImageVector
import com.workshop.ledger.ui.icons.StayarIcons

enum class NavKey(
    val routeId: String,
    val title: String,
    val shortLabel: String,
    val icon: ImageVector
) {
    TODAY("today", "امروز — ثبت سریع کارگاه", "امروز", StayarIcons.NavToday),
    DASHBOARD("dashboard", "داشبورد مالی", "داشبورد", StayarIcons.NavDashboard),
    ATTENDANCE("attendance", "حضور و غیاب", "حضور", StayarIcons.NavAttendance),
    EXPENSES("expenses", "هزینه‌ها", "هزینه‌ها", StayarIcons.Expenses),
    RECEIPTS("receipts", "واریزی‌های کارفرما", "واریزی‌ها", StayarIcons.Wallet),
    PAYOUTS("payouts", "پرداختی‌ها", "پرداختی", StayarIcons.Paid),
    ADJUSTMENTS("adjustments", "پاداش، جریمه و مساعده", "تعدیلات", StayarIcons.Bolt),
    TRANSFERS("transfers_screen", "انتقال‌ها", "انتقال‌ها", StayarIcons.TransferPillars),
    WAGES("wages", "دستمزدها", "دستمزد", StayarIcons.Wages),
    USERS("users", "کاربران", "کاربران", StayarIcons.Groups),
    REPORTS("reports", "گزارش‌ها و خروجی", "گزارش‌ها", StayarIcons.Assessment),
    SETTLEMENT("settlement", "جادوگر تسویه دوره", "تسویه", StayarIcons.PieChart),
    HEALTH("health", "سنجش سلامت داده", "سلامت", StayarIcons.Shield),
    PROJECTS("projects", "پروژه‌ها", "پروژه‌ها", StayarIcons.Folder),
    GUIDE("guide", "راهنما و آموزش", "راهنما", StayarIcons.Help),
    SETTINGS("settings", "تنظیمات و پشتیبان", "تنظیمات", StayarIcons.Settings);

    companion object {
        fun fromId(id: String): NavKey = when (id) {
            "transfers" -> PAYOUTS
            else -> entries.firstOrNull { it.routeId == id } ?: TODAY
        }
    }
}

data class LegacyNavItem(
    val num: Int,
    val key: NavKey,
    val label: String,
    val dividerBefore: Boolean = false
)

val LEGACY_14_ITEMS = listOf(
    LegacyNavItem(1, NavKey.DASHBOARD, "داشبورد"),
    LegacyNavItem(2, NavKey.ATTENDANCE, "حضور و غیاب", dividerBefore = true),
    LegacyNavItem(3, NavKey.EXPENSES, "هزینه‌ها"),
    LegacyNavItem(4, NavKey.RECEIPTS, "واریزی‌های کارفرما"),
    LegacyNavItem(5, NavKey.PAYOUTS, "پرداختی‌ها"),
    LegacyNavItem(6, NavKey.ADJUSTMENTS, "پاداش، جریمه و مساعده"),
    LegacyNavItem(7, NavKey.WAGES, "دستمزدها"),
    LegacyNavItem(8, NavKey.USERS, "کاربران"),
    LegacyNavItem(9, NavKey.REPORTS, "گزارش‌ها و خروجی", dividerBefore = true),
    LegacyNavItem(10, NavKey.HEALTH, "سنجش سلامت داده"),
    LegacyNavItem(11, NavKey.PROJECTS, "پروژه‌ها", dividerBefore = true),
    LegacyNavItem(12, NavKey.GUIDE, "راهنما و آموزش"),
    LegacyNavItem(13, NavKey.SETTINGS, "تنظیمات و پشتیبان")
)

data class RailNavGroup(
    val title: String,
    val items: List<Pair<NavKey, String>>
)

val STAYAR_RAIL_GROUPS = listOf(
    RailNavGroup(
        title = "عملیات روزانه",
        items = listOf(
            NavKey.TODAY to "امروز",
            NavKey.DASHBOARD to "داشبورد",
            NavKey.ATTENDANCE to "حضور و غیاب"
        )
    ),
    RailNavGroup(
        title = "دفاتر مالی و پرسنل",
        items = listOf(
            NavKey.PROJECTS to "پروژه‌ها",
            NavKey.USERS to "پرسنل",
            NavKey.WAGES to "نرخ دستمزد",
            NavKey.EXPENSES to "مخارج",
            NavKey.RECEIPTS to "دریافتی‌ها",
            NavKey.PAYOUTS to "پرداختی‌ها",
            NavKey.ADJUSTMENTS to "تعدیلات",
            NavKey.TRANSFERS to "انتقال‌ها"
        )
    ),
    RailNavGroup(
        title = "تسویه و گزارش",
        items = listOf(
            NavKey.SETTLEMENT to "تسویه",
            NavKey.REPORTS to "چاپ و خروجی"
        )
    ),
    RailNavGroup(
        title = "سیستم",
        items = listOf(
            NavKey.HEALTH to "سلامت داده",
            NavKey.SETTINGS to "تنظیمات",
            NavKey.GUIDE to "راهنما و آموزش"
        )
    )
)
