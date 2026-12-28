package com.workshop.ledger.domain

/**
 * Verbatim Persian UI, Validation, Health & Engine Strings for Stayar v2 (استایار).
 * ZERO EMOJIS. Kept centralized so domain & UI stay 100% consistent.
 */
object DomainStrings {
    const val PERIOD_LOCK_MSG = "این دوره قفل شده است؛ برای ویرایش ابتدا دوره را باز کنید"

    const val EXIT_HINT = "برای خروج دوباره بازگشت را بزنید"
    const val UPDATE_READY = "نسخه‌ی جدید با بار بعدی فعال می‌شود"
    const val READ_ONLY_TAB = "این برنامه در پنجره‌ی دیگری باز است؛ اینجا فقط می‌توانید ببینید."
    const val QUOTA_WARN = "حافظه‌ی دستگاه رو به پر شدن است؛ پشتیبان بگیرید و پیوست‌های غیرضروری را حذف کنید."
    const val IMG_TOO_BIG = "تصویر بسیار بزرگ است؛ تصویر کوچک‌تری انتخاب کنید"
    const val SUN_NO_SENSOR = "این دستگاه حسگر نور را در اختیار برنامه نمی‌گذارد؛ حالت آفتاب را دستی روشن کنید."
    const val PIN_SCOPE = "قفل فقط جلوی دیدن برنامه را می‌گیرد؛ برای محافظت از داده یک پشتیبان رمزنگاری‌شده بگیرید."
    const val BAD_BACKUP = "رمز اشتباه است یا فایل آسیب دیده است"
    const val PEER_SHORTFALL = "بخشی از بدهی بیش از مانده‌ی اوستاهای طلبکار است و باقی از طریق صندوق تسویه می‌شود"
    const val PERIOD_NOT_STARTED = "این دوره هنوز شروع نشده است"
    const val H13_DESC = "تبدیل‌شده از پرداختی"
    const val FUND_OUT_DESC = "تسویه از صندوق"
    const val NO_HOLIDAYS = "تعطیلات این سال ثبت نشده"
    const val PEER_SETTLE_DESC = "تسویه مانده منفی"
    const val FUND_IN_SETTLE_DESC = "تسویه نقدی مانده منفی"
    const val SANDBOX_BANNER = "شما در محیط آزمایشی هستید — تغییرات روی داده‌های واقعی اثر ندارد"
    const val PRINT_DAILY_SUMMARY_NOTE = "ریز روزانه در خروجی اکسل (CSV) موجود است"
    const val NON_MASTER_EXP_HINT = "این خرج از صندوق کارگاه حساب می‌شود و برای این فرد طلبی ثبت نمی‌شود."
    const val STALE_PLAN_BAR = "داده‌ها پس از ساخت برنامه تغییر کرده‌اند"

    // Validation messages [F]
    const val V_AMOUNT_RANGE = "مبلغ باید بین ۱ تا ۹۹۹٬۹۹۹٬۹۹۹٬۹۹۹ تومان باشد"
    const val V_WAGE_RATE_RANGE = "نرخ باید بین ۰ تا ۹۹۹٬۹۹۹٬۹۹۹٬۹۹۹ تومان باشد"
    const val V_ATT_HOURS_RANGE = "ساعت کارکرد باید بین ۰ تا ۲۴ باشد"
    const val V_DATE_ORDER = "تاریخ پایان نمی‌تواند قبل از تاریخ شروع باشد"
    const val V_REQUIRED = "این فیلد الزامی است"
    const val V_BAD_DATE = "تاریخ معتبر نیست (نمونه: ۱۴۰۴/۰۱/۲۴)"
    const val V_FUTURE_DATE = "تاریخ نمی‌تواند در آینده باشد"
    const val V_NO_PROJECT = "ابتدا یک پروژه انتخاب کنید"
    const val V_ADJ_REASON_REQUIRED = "ذکر دلیل تعدیل الزامی است"
    const val V_BAD_PHONE = "شماره تماس معتبر نیست"
    const val V_PERIOD_LOCKED = PERIOD_LOCK_MSG
    const val V_USER_NAME_TOO_LONG = "نام نمی‌تواند بیش از ۶۰ کاراکتر باشد"
    const val V_PROJECT_TITLE_TOO_LONG = "عنوان پروژه نمی‌تواند بیش از ۸۰ کاراکتر باشد"
    const val V_TEXT_TOO_LONG = "متن نمی‌تواند بیش از ۵۰۰ کاراکتر باشد"
    const val V_PARAM_BOUNDS = "مقدار ضریب خارج از بازه مجاز است"
    const val V_MAX_PROJECTS = "تعداد پروژه‌ها به سقف ۱۰۰ رسیده است"
    const val V_PERIOD_OVERLAP = "بازه دوره با دوره‌ی دیگری هم‌پوشانی دارد"
    const val V_SAME_PEER = "مبدأ و مقصد انتقال باید دو اوستای متفاوت باشند"
    const val V_MASTER_ONLY = "اوستا باید انتخاب شود"
    const val V_WORKER_ONLY = "پرداختی فقط برای شاگرد یا پرسنل سایر مجاز است"
    const val V_CHEQUE_STATUS = "وضعیت چک را انتخاب کنید"
    const val V_OVERFLOW = "نتیجه‌ی محاسبه از حد مجاز بزرگ‌تر است"

    // Save state [F]
    const val SAVE_SAVING = "در حال ذخیره…"
    const val SAVE_SAVED = "ذخیره شد"
    const val SAVE_FAILED = "ذخیره نشد — دوباره تلاش کنید"

    // Unified 20-rule health table titles (§8)
    const val H01_TITLE = "حضور تکراری برای یک نفر در یک روز"
    const val H02_TITLE = "ساعت کارکرد خارج از بازه ۰ تا ۲۴"
    const val H03_TITLE = "رکورد بدون پروژه"
    const val H04_TITLE = "تاریخ نامعتبر در رکورد"
    const val H05_TITLE = "ارجاع به شخص یا دسته‌ی ناموجود"
    const val H06_TITLE = "خرج بدون دسته‌بندی"
    const val H07_TITLE = "نرخ دستمزد تعریف‌نشده برای فرد در پروژه"
    const val H08_TITLE = "مبلغ نامعتبر (صفر یا بیش از سقف)"
    const val H09_TITLE = "تعدیل بدون دلیل"
    const val H10_TITLE = "تاریخ در آینده"
    const val H11_TITLE = "دسته‌بندی حذف‌شده روی مخارج"
    const val H12_TITLE = "چک وصول‌نشده"
    const val H13_TITLE = "پرداختی ثبت‌شده به اوستا"
    const val H14_TITLE = "پیوست گم‌شده"
    const val H15_TITLE = "اوستای فعال وجود ندارد"
    const val H16_TITLE = "سود قابل تقسیم بدون کارکرد اوستاها"
    const val H17_TITLE = "حضور برای فرد غیرفعال"
    const val H18_TITLE = "حضور خارج از بازه تاریخ پروژه"
    const val H19_TITLE = "اضافه‌پرداخت به پرسنل"

    fun pinLocked(timeFa: String): String =
        "تلاش بیش از حد؛ $timeFa دیگر دوباره امتحان کنید"

    // Engine error strings (§5)
    fun errAttHours(name: String, dateIso: String): String =
        "مقدار ساعت حضور نامعتبر برای $name در تاریخ ${JalaliCalendar.formatJalali(dateIso, "short")}"

    fun errPayToMaster(name: String): String =
        "پرداختی به اوستا ثبت شده است ($name) و محاسبه نشد"

    const val ERR_NO_WORK = "مجموع کارکرد اوستاهای فعال صفر است؛ سود قابل تقسیم توزیع نشد"
    const val ERR_NO_PEER = "اوستای دیگری برای انتقال وجود ندارد"

    fun errDupAtt(name: String, dateIso: String): String =
        "حضور تکراری برای $name در تاریخ ${JalaliCalendar.formatJalali(dateIso, "short")}؛ آخرین مقدار محاسبه شد"

    const val ERR_REC_DATES = "بازه‌ی تاریخ دریافتی نامعتبر است؛ مبلغ کامل محاسبه شد"

    fun errBadDate(kindFa: String): String =
        "تاریخ نامعتبر در رکورد $kindFa و محاسبه نشد"

    fun errMoneyInvalid(kindFa: String): String =
        "مبلغ رکورد $kindFa نامعتبر است و محاسبه نشد"

    fun errParam(paramNameFa: String): String =
        "مقدار $paramNameFa نامعتبر است؛ مقدار پیش‌فرض استفاده شد"

    const val ERR_OVERFLOW = "نتیجه‌ی محاسبه از حد مجاز بزرگ‌تر است"

    fun moreErrors(n: Int): String =
        "و ${ExactMath.toFaDigits(n)} خطای دیگر"

    val PAY_METHOD_LABEL: Map<String, String> = mapOf(
        "cash" to "نقد",
        "card" to "کارت‌به‌کارت",
        "transfer" to "حواله",
        "cheque" to "چک"
    )

    val USER_TYPE_LABEL: Map<String, String> = mapOf(
        "master" to "اوستا",
        "apprentice" to "شاگرد",
        "custom" to "سایر"
    )

    val PROJECT_STATUS_LABEL: Map<String, String> = mapOf(
        "active" to "فعال",
        "archived" to "بایگانی"
    )

    val PERIOD_STATUS_LABEL: Map<String, String> = mapOf(
        "open" to "باز",
        "settled" to "تسویه‌شده",
        "locked" to "قفل‌شده"
    )

    val TRF_KIND_LABEL: Map<String, String> = mapOf(
        "advance" to "مساعده اوستا",
        "peer" to "انتقال بین اوستاها"
    )

    val ADJ_KIND_LABEL: Map<String, String> = mapOf(
        "bonus" to "پاداش",
        "penalty" to "جریمه",
        "assistance" to "مساعده",
        "settle" to "تسویه"
    )

    val CHECK_STATUS_LABEL: Map<String, String> = mapOf(
        "pending" to "در انتظار وصول",
        "cleared" to "وصول شد",
        "bounced" to "برگشت خورد"
    )

    fun presentWithHoursLabel(baseHalfHours: Int): String {
        val hStr = if (baseHalfHours % 2 == 0) {
            ExactMath.toFaDigits(baseHalfHours / 2)
        } else {
            ExactMath.toFaDigits("${baseHalfHours / 2}.5")
        }
        return "حاضر ($hStr ساعت)"
    }

    /**
     * Nrm: Normalizes Persian text for search, name matching, phone & expression parsing.
     * Unifies ي->ی, ك->ک, Persian/Arabic digits->ASCII, strips ZWNJ/diacritics/directional marks.
     */
    fun normalizeFaText(input: String?): String {
        if (input.isNullOrBlank()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                'ي', 'ى', 'ئ' -> sb.append('ی')
                'ك' -> sb.append('ک')
                'ة' -> sb.append('ه')
                'أ', 'إ', 'آ' -> sb.append(if (ch == 'آ') 'آ' else 'ا')
                in '\u06F0'..'\u06F9' -> sb.append((ch.code - 0x06F0 + 48).toChar())
                in '\u0660'..'\u0669' -> sb.append((ch.code - 0x0660 + 48).toChar())
                '\u200C', '\u200D', '\u200E', '\u200F', '\uFEFF', '\u0640' -> Unit // ignore ZWNJ, dir marks, tatweel
                in '\u064B'..'\u065F', '\u0670' -> Unit // ignore Arabic diacritics
                '\u00A0' -> sb.append(' ')
                else -> sb.append(ch)
            }
        }
        return sb.toString().trim().replace(NORMALIZE_WS_REGEX, " ").lowercase()
    }

    private val NORMALIZE_WS_REGEX = Regex("\\s+")
    private val PHONE_STRIP_REGEX = Regex("[\\s\\-()+]")
    private val PHONE_SHAPE_REGEX = Regex("^0\\d{10}$")

    fun validatePhone(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return true
        val normalized = normalizeFaText(raw).replace(PHONE_STRIP_REGEX, "")
        return PHONE_SHAPE_REGEX.matches(normalized)
    }
}
