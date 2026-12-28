package com.workshop.ledger.domain

import java.math.BigInteger

object DomainParity {

    data class GoldenTestCaseResult(
        val id: String,
        val category: String,
        val title: String,
        val passed: Boolean,
        val expected: String,
        val actual: String
    )

    data class GoldenParityReport(
        val total: Int,
        val passed: Int,
        val failed: Int,
        val cases: List<GoldenTestCaseResult>
    )

    data class Section8Decision(
        val code: String,
        val topic: String,
        val decision: String
    )

    data class ParityMatrixRow(
        val legacyGroup: String,
        val targetModule: String,
        val status: String,
        val notes: String
    )

    fun runLiveParitySuite(): GoldenParityReport {
        val cases = ArrayList<GoldenTestCaseResult>()
        fun check(id: String, category: String, title: String, expected: String, actual: String) {
            cases.add(
                GoldenTestCaseResult(
                    id = id,
                    category = category,
                    title = title,
                    passed = expected == actual,
                    expected = expected,
                    actual = actual
                )
            )
        }

        // 1. roundJs (floor(x + 0.5))
        check(
            "round_pos_half",
            "ریاضیات دقیق",
            "گرد کردن ۲٫۵ به ۳ (قاعده استاندارد JS)",
            "3",
            ExactMath.roundJs(Rational.fromDecimalString("2.5")).toString()
        )
        check(
            "round_neg_half",
            "ریاضیات دقیق",
            "گرد کردن منفی −۲٫۵ به −۲ (floor(x+0.5))",
            "-2",
            ExactMath.roundJs(Rational.fromDecimalString("-2.5")).toString()
        )
        check(
            "round_neg_more",
            "ریاضیات دقیق",
            "گرد کردن −۲٫۵۱ به −۳",
            "-3",
            ExactMath.roundJs(Rational.fromDecimalString("-2.51")).toString()
        )

        // 2. attFraction & dayFraction
        for (otStr in listOf("1", "1.25", "1.5", "2")) {
            val ot = Rational.fromDecimalString(otStr)
            val f05 = StayarEngine.attFraction("HOURS", 1, ot)
            check(
                "att_h05_ot_$otStr",
                "حضور و اضافه‌کار",
                "نیم ساعت کار با ضریب اضافه‌کار $otStr",
                "0.0625",
                f05?.toDecimalString(4) ?: "INVALID"
            )
            val f24 = StayarEngine.attFraction("HOURS", 48, ot)
            val expected24 = (Rational.ONE + (ot * Rational.fromInt(2))).toDecimalString(4)
            check(
                "att_h24_ot_$otStr",
                "حضور و اضافه‌کار",
                "۲۴ ساعت کار (سقف مجاز) با ضریب $otStr",
                expected24,
                f24?.toDecimalString(4) ?: "INVALID"
            )
        }
        check(
            "att_h24_5_invalid",
            "حضور و اضافه‌کار",
            "رد ساعت ۲۴٫۵ (بیش از سقف ۲۴ ساعت)",
            "INVALID",
            if (StayarEngine.attFraction("HOURS", 49, Rational.ONE) == null) "INVALID" else "VALID"
        )
        for (pen in listOf("0", "0.5", "1", "3")) {
            val pRat = Rational.fromDecimalString(pen)
            val df = StayarEngine.dayFraction("ABSENT", 0, Rational.ONE, pRat)
            check(
                "abs_pen_$pen",
                "جریمه غیبت",
                "کسر غیبت با ضریب $pen",
                (-pRat).toDecimalString(4),
                df?.toDecimalString(4) ?: "INVALID"
            )
        }

        // 3. Jalali leap boundaries & 50-year roundtrip
        check(
            "jal_leap_1399",
            "تقویم جلالی",
            "کبیسه بودن سال ۱۳۹۹ و تبدیل ۱۳۹۹/۱۲/۳۰ به 2021-03-20",
            "true|2021-03-20|1399/12/30",
            "${JalaliCalendar.isLeapJalaaliYear(1399)}|${JalaliCalendar.jalaliToGregIso("1399/12/30")}|${JalaliCalendar.gregIsoToJalaliLatin("2021-03-20")}"
        )
        check(
            "jal_leap_1403",
            "تقویم جلالی",
            "کبیسه بودن سال ۱۴۰۳ و تبدیل ۱۴۰۳/۱۲/۳۰ به 2025-03-20",
            "true|2025-03-20|1403/12/30",
            "${JalaliCalendar.isLeapJalaaliYear(1403)}|${JalaliCalendar.jalaliToGregIso("1403/12/30")}|${JalaliCalendar.gregIsoToJalaliLatin("2025-03-20")}"
        )
        check(
            "jal_common_1404",
            "تقویم جلالی",
            "عادی بودن سال ۱۴۰۴ (۲۹ اسفند -> 2026-03-20)",
            "false|2026-03-20|",
            "${JalaliCalendar.isLeapJalaaliYear(1404)}|${JalaliCalendar.jalaliToGregIso("1404/12/29")}|${JalaliCalendar.jalaliToGregIso("1404/12/30")}"
        )
        var jdnMismatch = 0
        val startJdn = JalaliCalendar.j2d(1370, 1, 1)
        val endJdn = JalaliCalendar.j2d(1420, 12, 29)
        var d = startJdn
        while (d <= endJdn) {
            val j = JalaliCalendar.d2j(d)
            val g = JalaliCalendar.d2g(d)
            if (JalaliCalendar.j2d(j.jy, j.jm, j.jd) != d || JalaliCalendar.g2d(g.gy, g.gm, g.gd) != d) {
                jdnMismatch++
            }
            d += 19
        }
        check(
            "jal_50yr_roundtrip",
            "تقویم جلالی",
            "تطابق دوسویه ۵۰ ساله جلالی و میلادی بدون خطا",
            "0",
            jdnMismatch.toString()
        )

        // 4. parseMoney & MAX_MONEY clamp
        val pm1 = ExactMath.parseMoney("۱۲٬۳۴۵٬۶۷۸٫۹۹ تومان")
        check(
            "parse_money_fa_dec",
            "مبالغ و سقف عددی",
            "پارس ارقام فارسی، حذف اعشار و گزارش پرچم اعشار",
            "12345678|true|false",
            "${pm1.amount}|${pm1.hadDecimals}|${pm1.clamped}"
        )
        val pmClamp = ExactMath.parseMoney("999999999999999")
        check(
            "parse_money_clamp",
            "مبالغ و سقف عددی",
            "اعمال سقف MAX_MONEY (۹۹۹٬۹۹۹٬۹۹۹٬۹۹۹ تومان)",
            "${ExactMath.MAX_MONEY}|true",
            "${pmClamp.amount}|${pmClamp.clamped}"
        )

        // 5. allocate Largest Remainder & Negative
        val allocTie = ExactMath.allocateBigInt(BigInteger.valueOf(100), listOf(Rational.ONE, Rational.ONE, Rational.ONE))
        check(
            "allocate_tie_break",
            "تسهیم بزرگ‌ترین باقی‌مانده",
            "تسهیم ۱۰۰ بین ۳ سهم مساوی (اولویت اندیس کوچک‌تر: ۳۴، ۳۳، ۳۳)",
            "34,33,33",
            allocTie.joinToString(",")
        )
        val allocNeg = ExactMath.allocateBigInt(BigInteger.valueOf(-100), listOf(Rational.ONE, Rational.ONE, Rational.ONE))
        val negSum = allocNeg.fold(ExactMath.B0) { acc, x -> acc.add(x) }
        check(
            "allocate_negative",
            "تسهیم بزرگ‌ترین باقی‌مانده",
            "تسهیم سود منفی −۱۰۰ با حفظ جمع دقیق (−۳۴، −۳۳، −۳۳)",
            "-34,-33,-33|-100",
            "${allocNeg.joinToString(",")}|$negSum"
        )

        // 6. receiptShare telescoping sum
        val partA = StayarEngine.receiptShare("2025-04-01", "2025-04-07", 1_000_003L, DateRangeFilter("2025-04-01", "2025-04-03"))
        val partB = StayarEngine.receiptShare("2025-04-01", "2025-04-07", 1_000_003L, DateRangeFilter("2025-04-04", "2025-04-07"))
        check(
            "receipt_telescoping",
            "تسهیم واریزی کارفرما",
            "برابری دقیق مجموع دو بازه متوالی با کل مبلغ واریزی (۱٬۰۰۰٬۰۰۳ تومان)",
            "1000003",
            (partA + partB).toString()
        )

        // 7. wageRateFor
        val sampleWages = listOf(
            DomainWage("p", "w1", "u", 1_000_000L, "2025-04-05"),
            DomainWage("p", "w2", "u", 1_400_000L, "2025-04-10")
        )
        check(
            "wage_pre_first_and_mid",
            "نرخ دستمزد پویا",
            "کارکرد قبل از اولین نرخ (قدیمی‌ترین نرخ) و تغییر نرخ در میانه دوره",
            "1000000|1000000|1400000",
            "${StayarEngine.wageRateFor(sampleWages, "2025-04-01")}|${StayarEngine.wageRateFor(sampleWages, "2025-04-07")}|${StayarEngine.wageRateFor(sampleWages, "2025-04-12")}"
        )

        // 8. Full compute() parity
        val testAgg = ProjectAggregate(
            project = DomainProject(
                id = "prj_test",
                name = "تست جامع",
                createdAt = 1L,
                overtimeFactor = "1.5",
                absentPenalty = "0.5",
                profitBasis = "cash"
            ),
            users = listOf(
                DomainUser("prj_test", "m1", "اوستا اول", "اوستا", "master", "2", true, true, 1L, null),
                DomainUser("prj_test", "m2", "اوستا دوم", "اوستا", "master", "1", true, false, 2L, null),
                DomainUser("prj_test", "s1", "شاگرد اول", "شاگرد", "apprentice", "1", true, false, 3L, null)
            ),
            wages = listOf(DomainWage("prj_test", "w1", "s1", 1_000_000L, "2025-05-01")),
            attendance = listOf(
                DomainAttendance("prj_test", "2025-05-01", "m1", "FULL", 16),
                DomainAttendance("prj_test", "2025-05-01", "m2", "FULL", 16),
                DomainAttendance("prj_test", "2025-05-01", "s1", "FULL", 16),
                DomainAttendance("prj_test", "2025-05-02", "s1", "FULL", 16)
            ),
            categories = listOf(DomainCategory("prj_test", "cat_1", "مصالح")),
            receipts = listOf(
                DomainReceipt("prj_test", "r1", "2025-05-01", "2025-05-02", 10_000_000L, "واریزی", true, 1L, 1L, null)
            ),
            expenses = listOf(
                DomainExpense("prj_test", "e_shared", "2025-05-01", "مشترک", "cat_1", "shared", 1_000_000L, true, 1L, 1L, null),
                DomainExpense("prj_test", "e_pers", "2025-05-01", "شخصی اوستا اول", "cat_1", "m1", 300_000L, true, 1L, 1L, null),
                DomainExpense("prj_test", "e_inactive", "2025-05-01", "غیرفعال", "cat_1", "shared", 9_999_999L, false, 1L, 1L, null)
            ),
            payouts = listOf(
                DomainPayout("prj_test", "p_s1", "2025-05-02", "s1", 500_000L, "علی‌الحساب شاگرد", true, 1L, 1L, null),
                DomainPayout("prj_test", "p_m1_err", "2025-05-02", "m1", 700_000L, "اشتباه به اوستا", true, 1L, 1L, null)
            )
        )
        val resCash = StayarEngine.compute(testAgg)
        check(
            "compute_cash_profit",
            "موتور محاسبه جامع",
            "محاسبه سود مبنای نقدی + نادیده‌گرفتن هزینه غیرفعال و ثبت خطای پرداختی اوستا",
            "8500000|1500000|true",
            "${resCash.profit}|${resCash.unpaidWages}|${resCash.errors.any { it.contains("پرداختی به اوستا") }}"
        )
        val resCommit = StayarEngine.compute(testAgg.copy(project = testAgg.project.copy(profitBasis = "commitment")))
        check(
            "compute_commitment_balances",
            "موتور محاسبه جامع",
            "مبنای تعهدی + بازپرداخت و سرشکن هزینه شخصی اوستا بین شرکا",
            "7000000|4766667|2233333",
            "${resCommit.profit}|${resCommit.masters[0].finalBalance}|${resCommit.masters[1].finalBalance}"
        )

        // 9. Legacy v1 Backup Migration
        val legacyJson = """
            {
              "projects": [
                {
                  "id": "legacy_1",
                  "name": "__sandbox__پروژه قدیمی",
                  "overtimeFactor": 1.25,
                  "users": [{"id": "u1", "name": "اوستا قدیم", "type": "master", "active": 1}],
                  "attendance": [{"date": "1403/12/30", "userId": "u1", "valueJson": "{\"hours\":9.5}"}],
                  "expenses": [{"id": "e1", "date": "1403/12/30", "amount": 125000.6, "description": "چسب", "active": 1}]
                }
              ]
            }
        """.trimIndent()
        val mig = StayarEngine.normalizeAndValidateBackupPayload(legacyJson)
        val mp = mig.projects.firstOrNull()
        check(
            "legacy_v1_migration",
            "مهاجرت داده نسخه قدیم",
            "تبدیل تاریخ جلالی ۱۴۰۳/۱۲/۳۰ به میلادی، valueJson به halfHours=19 و گرد کردن REAL با roundJs",
            "true|true|2025-03-20|HOURS|19|125001",
            "${mig.valid}|${mp?.project?.isSandbox}|${mp?.attendance?.firstOrNull()?.date}|${mp?.attendance?.firstOrNull()?.kind}|${mp?.attendance?.firstOrNull()?.halfHours}|${mp?.expenses?.firstOrNull()?.amount}"
        )

        val passedCount = cases.count { it.passed }
        return GoldenParityReport(
            total = cases.size,
            passed = passedCount,
            failed = cases.size - passedCount,
            cases = cases
        )
    }

    val SECTION_8_DECISIONS = listOf(
        Section8Decision("8.1", "کسر جریمه غیبت برای اوستا (absPenalty)", "مطابق کد فعلی (Cur Code Wins): ضریب غیبت از روزهای کارکرد همه کاربران از جمله اوستا کسر می‌شود و بر workFinal اثر می‌گذارد (سقف پایین workFinal برابر صفر است)."),
        Section8Decision("8.2", "نسخه‌گذاری انتشار (versionCode / versionName)", "ارتقای مستقیم روی نسخه قبلی با حفظ کامل داده‌های Room و DataStore انجام می‌شود."),
        Section8Decision("8.3", "رفتار دستمزد پرداخت‌نشده در مبنای نقدی", "در مبنای نقدی فقط پرداختی‌ها و مساعده‌های نقدی کسر می‌شوند و کادر هشدار کامل BASIS_WARN در تنظیمات و داشبورد نمایش داده می‌شود."),
        Section8Decision("8.4", "گرد کردن روزانه دستمزد شاگرد پیش از جمع", "دستمزد هر روز با roundJs(f * rate) گرد شده و سپس جمع زده می‌شود تا تطابق بیتی ۱۰۰٪ حفظ شود."),
        Section8Decision("8.5", "اثر پاداش/جریمه شاگرد در برابر اوستا روی سود", "پاداش/جریمه شاگرد روی دستمزد استحقاقی (entitled) اثر دارد (در تعهدی از سود کم می‌شود)؛ پاداش/جریمه اوستا در هر دو مبنا مستقیم روی سود کل اعمال می‌گردد."),
        Section8Decision("8.6", "ثبت پرداختی شاگرد برای اوستا", "در فرم رابط کاربری مسدود شده و در صورت وجود در داده قدیمی، با پیام خطای فارسی نادیده گرفته می‌شود."),
        Section8Decision("8.7", "کارکرد پیش از اولین تاریخ اعمال مزد", "در صورت نبود نرخ با تاریخ کوچک‌تر یا مساوی، قدیمی‌ترین نرخ ثبت‌شده همان شخص ملاک قرار می‌گیرد."),
        Section8Decision("8.8", "نقش پرچم User.main («اوستای اصلی»)", "نشانگر اوستای پیش‌فرض پروژه است و از حذف تصادفی بدون جایگزین جلوگیری می‌کند."),
        Section8Decision("8.9", "گرد کردن اعداد منفی با قاعده floor(x + 0.5)", "فرمول دقیق floor(x + 0.5) با حساب کسری BigInteger پیاده‌سازی شده است (−2.5 -> −2)."),
        Section8Decision("8.10", "انتخاب مقصد در تسویه به اوستا (settleToPeer)", "اوستای دارای بالاترین مانده نهایی مثبت به صورت خودکار در فرم انتقال همتابه‌همتا پیش‌فرض می‌شود.")
    )

    val LEGACY_DIVERGENCE_POINTS = listOf(
        Section8Decision("D1", "تبدیل اعشاری ضریب کارکرد", "به‌جای تبدیل ممیز شناور ضریب کارکرد، رشته دقیق اعشاری با نوع گویای Rational ارزیابی می‌شود."),
        Section8Decision("D2", "مرزهای نیم‌روز و اضافه‌کاری ساعتی", "کسرهای hh/b و (b+(hh-b)*ot)/b با کسر دقیق BigInteger بدون خطای ۰٫۵ حساب می‌شوند."),
        Section8Decision("D3", "محاسبه درصد سهم اوستا", "درصد سهم به صورت کسر دقیق و فقط هنگام نمایش گرد می‌شود تا جمع کل همواره سازگار بماند."),
        Section8Decision("D4", "رفع تساوی در الگوریتم تسهیم", "به‌جای مقایسه با آستانه 1e-12، باقی‌مانده‌های صحیح BigInteger مقایسه و اندیس کوچک‌تر برنده می‌شود."),
        Section8Decision("D5", "ساعت کارکرد با گام نیم‌ساعت", "حضور ساعتی مستقیماً به صورت نیم‌ساعت صحیح (halfHours) ذخیره و محاسبه می‌شود."),
        Section8Decision("D6", "تسهیم دریافتی فراتر از ۲^۵۳", "ضرب مبلغ در روزهای هم‌پوشان با BigInteger انجام می‌شود تا سرریز رخ ندهد."),
        Section8Decision("D7", "ترتیب اوستاها در تسهیم", "ترتیب اوستاها بر پایه sortKey قطعی (زمان ایجاد سپس شناسه) انجام می‌شود.")
    )

    val PARITY_MATRIX = listOf(
        ParityMatrixRow("محاسبات مالی و تسهیم (compute, allocate, receiptShare)", ":domain ExactMath & StayarEngine", "بهبودیافته", "حذف کامل ممیز شناور؛ جایگزینی با Long و Rational کسری دقیق"),
        ParityMatrixRow("تقویم جلالی (jalCal, j2d, d2j, g2d, d2g)", ":domain JalaliCalendar", "کامل", "پیاده‌سازی تمام‌صحیح الگوریتم کبیسه ۳۳ ساله و ذخیره ISO میلادی"),
        ParityMatrixRow("پارس مبالغ و حروف فارسی (parseMoney, numToFaWord)", ":domain ExactMath & MoneyInput", "بهبودیافته", "پشتیبانی ارقام فارسی/عربی/لاتین، جداکننده هزارگان و عبارات فارسی"),
        ParityMatrixRow("گزارش نقدینگی، دلتا و تجمیع چندپروژه‌ای", ":domain StayarDerived", "کامل", "محاسبه cashBalance بر پایه تاریخ دریافت و بازه‌های هفته/ماه جلالی"),
        ParityMatrixRow("سلامت داده ۲۰گانه و برنامه‌ریز تسویه P2P", ":domain StayarHealthAndSettlement", "کامل", "قوانین یکپارچه H-01..H-19، پاکسازی خالص و نقشه تسویه همتابه‌همتا"),
        ParityMatrixRow("پایگاه داده ۱۲ جدول رابطه‌ای و تاریخچه ممیزی", ":data Room v5 & StayarRepository", "بهبودیافته", "قفل دوره‌های مالی، حذف نرم voidedAt و ثبت تراکنشی در audit_log"),
        ParityMatrixRow("صفحه شروع «امروز» و ناوبری ۵ زبانه + Rail", ":app StayarAppRoot & NavChrome", "بهبودیافته", "کارت‌های لمسی ۵۶dp ثبت سریع و دسترسی به هر ۱۵ بخش سیستم"),
        ParityMatrixRow("جادوگر ۴ مرحله‌ای «تسویه» و قفل دوره مالی", ":app SettlementWizardScreen", "بهبودیافته", "بررسی سلامت، پیش‌نمایش تراز، تسویه به صندوق/اوستا و ثبت اتمیک با edgeId"),
        ParityMatrixRow("گزارش برداری A4، صورت‌حساب فردی و CSV", ":app StayarPdfRenderer & ReportsScreen", "بهبودیافته", "تولید PDF برداری رسمی/کم‌جوهر و CSV با حفاظت فرمول اکسل"),
        ParityMatrixRow("پشتیبان رمزنگاری‌شده (AES-256-GCM) و گاوصندوق ۳ مرحله‌ای", ":data BackupManager & SafAutoBackup", "بهبودیافته", "پیش‌نمایش Diff ادغام/جایگزینی و حفاظت خودکار از دوره‌های قفل‌شده")
    )
}
