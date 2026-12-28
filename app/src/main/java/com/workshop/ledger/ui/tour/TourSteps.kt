package com.workshop.ledger.ui.tour

import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.ui.NavKey

enum class TourTier {
    CORE,
    EXTENDED
}

data class TourStepSpec(
    val index: Int, // 0..11
    val stepNumber: Int, // 1..12
    val id: String,
    val title: String,
    val task: String,
    val navKey: NavKey,
    val targetKeys: List<String>,
    val hint: String,
    val altPath: String,
    val tier: TourTier
)

object TourTargets {
    const val OPEN_PROJECT = "tour_open_project"
    const val BULK_MARK_ALL = "tour_bulk_mark_all"
    const val ATT_ABSENT_OR_CUSTOM = "tour_att_absent_custom"
    const val TOAST_UNDO = "tour_toast_undo"
    const val QUICK_EXPENSE_ADD = "tour_quick_expense_add"
    const val QUICK_PAYOUT_ADD = "tour_quick_payout_add"
    const val OPEN_FAB = "tour_open_fab"
    const val OPEN_PERSON = "tour_open_person"
    const val TOGGLE_CONF = "tour_toggle_conf"
    const val ATT_VIEW_SWITCH = "tour_att_view"
    const val FIX_HEALTH = "tour_fix_health"
    const val SETTLE_ACTION = "tour_settle_action"
    const val REPORTS_LOCK_OR_PRINT = "tour_reports_lock_print"
}

object StayarTourCatalog {
    const val TOTAL_TOUR_STEPS = 12
    const val MOBILE_CORE_STEP_COUNT = 8
    const val TOUR_IDLE_HINT_MS = 8000L
    const val TOUR_NUDGE_DURATION_MS = 3600L
    const val TOUR_CELEBRATION_DELAY_MS = 2500L
    const val TOUR_CELEBRATION_DURATION_MS = 2600L

    val STEPS: List<TourStepSpec> = listOf(
        TourStepSpec(
            index = 0,
            stepNumber = 1,
            id = "active_project",
            title = "پروژه فعال",
            task = "پروژه‌ای را که امروز در آن کار می‌کنید انتخاب کنید.",
            navKey = NavKey.fromId(DomainConstants.OB_STEPS[0].targetNav),
            targetKeys = listOf(TourTargets.OPEN_PROJECT),
            hint = "دکمه نام پروژه در نوار بالا را لمس کنید و کارگاه‌های موجود را ببینید.",
            altPath = "مسیر جایگزین: از منوی «پروژه‌ها» نیز می‌توانید پروژه فعال را تغییر دهید.",
            tier = TourTier.CORE
        ),
        TourStepSpec(
            index = 1,
            stepNumber = 2,
            id = "bulk_present",
            title = "حاضر زدن همه",
            task = "برای همه ۸ ساعت ثبت کنید؛ اول پیش‌نمایش را ببینید.",
            navKey = NavKey.fromId(DomainConstants.OB_STEPS[1].targetNav),
            targetKeys = listOf(TourTargets.BULK_MARK_ALL),
            hint = "دکمه «حاضر زدن همه (۸ ساعت)» را بزنید و در پنجره پیش‌نمایش «اعمال» را تأیید کنید.",
            altPath = "مسیر جایگزین: می‌توانید با «کپی از دیروز» حضور روز قبل را بازخوانی کنید.",
            tier = TourTier.CORE
        ),
        TourStepSpec(
            index = 2,
            stepNumber = 3,
            id = "absent_overtime",
            title = "غایب و اضافه‌کاری",
            task = "یک نفر را غایب کنید و برای یک نفر ساعت دلخواه ثبت کنید.",
            navKey = NavKey.fromId(DomainConstants.OB_STEPS[2].targetNav),
            targetKeys = listOf(TourTargets.ATT_ABSENT_OR_CUSTOM),
            hint = "روی دکمه «غایب» یا «ساعت دلخواه» در کارت یکی از افراد بزنید.",
            altPath = "مسیر جایگزین: با کلیک روی «ساعت دلخواه»، از اسلایدر یا دکمه‌های −۰٫۵ و +۰٫۵ استفاده کنید.",
            tier = TourTier.CORE
        ),
        TourStepSpec(
            index = 3,
            stepNumber = 4,
            id = "undo_toast",
            title = "واگرد",
            task = "اشتباه شد؟ تا ۷ ثانیه با «واگرد» برگردانید.",
            navKey = NavKey.fromId(DomainConstants.OB_STEPS[3].targetNav),
            targetKeys = listOf(TourTargets.TOAST_UNDO),
            hint = "پس از هر تغییر، دکمه «واگرد» پایین صفحه را بزنید.",
            altPath = "مسیر جایگزین: با میان‌بر صفحه‌کلید Ctrl+Z یا بخش «تاریخچه تغییرات» آخرین تغییر را برگردانید.",
            tier = TourTier.CORE
        ),
        TourStepSpec(
            index = 4,
            stepNumber = 5,
            id = "quick_expense",
            title = "ثبت سریع خرج",
            task = "یک خرج ۴۵۰ هزار تومانی ثبت کنید؛ کلید «۰۰۰» را امتحان کنید.",
            navKey = NavKey.fromId(DomainConstants.OB_STEPS[4].targetNav),
            targetKeys = listOf(TourTargets.QUICK_EXPENSE_ADD, TourTargets.OPEN_FAB),
            hint = "دکمه «ثبت هزینه» یا دکمه «+ ثبت سریع» را بزنید، ۴۵۰ و کلید «۰۰۰» را وارد و ذخیره کنید.",
            altPath = "مسیر جایگزین: از دکمه نارنجی «+ ثبت سریع» در پایین صفحه هم می‌توانید خرج جدید ثبت کنید.",
            tier = TourTier.CORE
        ),
        TourStepSpec(
            index = 5,
            stepNumber = 6,
            id = "payout_receipt_card",
            title = "پرداخت و کارت رسید",
            task = "به یک نفر مساعده بدهید و کارت رسید را ببینید.",
            navKey = NavKey.fromId(DomainConstants.OB_STEPS[5].targetNav),
            targetKeys = listOf(TourTargets.QUICK_PAYOUT_ADD, TourTargets.OPEN_FAB),
            hint = "یک پرداختی ثبت کنید و کارت رسید یا برگه جزئیات فرد را باز کنید.",
            altPath = "مسیر جایگزین: از دکمه «+ ثبت سریع» تب پرداختی را باز کنید یا از حساب هر فرد رسید بسازید.",
            tier = TourTier.CORE
        ),
        TourStepSpec(
            index = 6,
            stepNumber = 7,
            id = "person_detail",
            title = "حساب هر نفر",
            task = "روی نام یا حساب یک نفر بزنید تا مانده حسابش را ببینید.",
            navKey = NavKey.fromId(DomainConstants.OB_STEPS[6].targetNav),
            targetKeys = listOf(TourTargets.OPEN_PERSON),
            hint = "دکمه «حساب» در کارت پرسنل یا نام فرد در صفحه امروز را لمس کنید.",
            altPath = "مسیر جایگزین: از صفحه «امروز» یا «حضور و غیاب» با لمس نام هر کارگر، برگه حسابش باز می‌شود.",
            tier = TourTier.CORE
        ),
        TourStepSpec(
            index = 7,
            stepNumber = 8,
            id = "confidential_mode",
            title = "حالت محرمانه",
            task = "مبالغ را از چشم دیگران پنهان کنید.",
            navKey = NavKey.fromId(DomainConstants.OB_STEPS[7].targetNav),
            targetKeys = listOf(TourTargets.TOGGLE_CONF),
            hint = "آیکون چشم در نوار بالا را لمس کنید تا تمام مبالغ «•••» شوند.",
            altPath = "مسیر جایگزین: از «تنظیمات ← دسترس‌پذیری» نیز می‌توانید حالت محرمانه را فعال کنید.",
            tier = TourTier.CORE
        ),
        TourStepSpec(
            index = 8,
            stepNumber = 9,
            id = "attendance_views",
            title = "دو نمای حضور",
            task = "بین کارت‌ها و ماتریس جابه‌جا شوید؛ ویرایش‌ها از دست نمی‌روند.",
            navKey = NavKey.fromId(DomainConstants.OB_STEPS[8].targetNav),
            targetKeys = listOf(TourTargets.ATT_VIEW_SWITCH),
            hint = "در صفحه «حضور و غیاب» روی «نمای ماتریس روز × فرد» بزنید.",
            altPath = "مسیر جایگزین: پیش‌نویس تغییرات ذخیره‌نشده بین هر دو نمای کارت و ماتریس حفظ می‌شوند.",
            tier = TourTier.EXTENDED
        ),
        TourStepSpec(
            index = 9,
            stepNumber = 10,
            id = "health_check",
            title = "سلامت داده",
            task = "خطاها را پیدا و با یک لمس اصلاح کنید.",
            navKey = NavKey.fromId(DomainConstants.OB_STEPS[9].targetNav),
            targetKeys = listOf(TourTargets.FIX_HEALTH),
            hint = "در صفحه «سلامت داده» دکمه «اصلاح خودکار همه موارد مجاز» یا دکمه اصلاح کنار خطا را لمس کنید.",
            altPath = "مسیر جایگزین: گام ۱ صفحه «تسویه» نیز همین خطاهای سلامت داده را نمایش می‌دهد.",
            tier = TourTier.EXTENDED
        ),
        TourStepSpec(
            index = 10,
            stepNumber = 11,
            id = "settlement_wizard",
            title = "تسویه",
            task = "چهار گام تسویه را مرور کنید و یک ردیف برنامه تسویه را تیک بزنید.",
            navKey = NavKey.fromId(DomainConstants.OB_STEPS[10].targetNav),
            targetKeys = listOf(TourTargets.SETTLE_ACTION),
            hint = "در صفحه «تسویه» تا گام ۳ پیش بروید، برنامه بسازید و تیک یکی از ردیف‌ها را بزنید.",
            altPath = "مسیر جایگزین: در گام سوم می‌توانید ردیف‌های پرداخت بین اوستاها را یکی‌یکی یا یکجا ثبت کنید.",
            tier = TourTier.EXTENDED
        ),
        TourStepSpec(
            index = 11,
            stepNumber = 12,
            id = "lock_and_export",
            title = "قفل و خروجی",
            task = "دوره را قفل کنید و صورت‌حساب PDF A4 را ببینید.",
            navKey = NavKey.fromId(DomainConstants.OB_STEPS[11].targetNav),
            targetKeys = listOf(TourTargets.REPORTS_LOCK_OR_PRINT),
            hint = "در صفحه «گزارش‌ها و چاپ» ابتدا «قفل دوره مالی» را بزنید و سپس خروجی PDF A4 بگیرید.",
            altPath = "مسیر جایگزین: علاوه بر PDF برداری، خروجی اکسل / CSV و تصویر صورت‌حساب نیز در همین صفحه است.",
            tier = TourTier.EXTENDED
        )
    )

    fun getStep(index: Int): TourStepSpec? = STEPS.getOrNull(index)
}
