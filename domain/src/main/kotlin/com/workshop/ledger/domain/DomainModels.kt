package com.workshop.ledger.domain

import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * Pure Domain Models, Constants, Exact Persian Strings & Validation Rules for Stayar v2 (استایار).
 * All monetary amounts are Long (in Toman); dates are Gregorian ISO YYYY-MM-DD;
 * non-monetary decimals are exact decimal strings converted to Rational.
 * ZERO IEEE-754 Float/Double anywhere in :domain.
 */
object DomainConstants {
    val ID_REGEX = Regex("^[A-Za-z0-9_.-]{1,64}$")
    const val SHARED: String = "shared"
    const val FUND: String = "fund"
    const val FORMULA_VERSION: Int = 2
    const val MAX_MONEY: Long = 999_999_999_999L
    const val MAX_HOURS: Int = 24
    const val MAX_HALF_HOURS: Int = 48
    const val DEFAULT_BASE_HALF_HOURS: Int = 16
    const val MAX_ERRORS: Int = 30
    const val MAX_PROJECTS: Int = 100
    const val BACKUP_FRESH_DAYS: Int = 7

    object ParamBounds {
        const val MIN_BASE_HALF_HOURS: Int = 8
        const val MAX_BASE_HALF_HOURS: Int = 24
        const val MIN_OVERTIME_FACTOR: String = "1"
        const val MAX_OVERTIME_FACTOR: String = "10"
        const val MIN_ABSENT_PENALTY: String = "0"
        const val MAX_ABSENT_PENALTY: String = "3"
        const val MIN_WORK_FACTOR: String = "0"
        const val MAX_WORK_FACTOR: String = "10"
    }

    val DEFAULT_CATEGORIES = listOf(
        "مصالح ساختمانی",
        "حمل‌ونقل",
        "ابزار و تجهیزات",
        "غذا و پذیرایی",
        "متفرقه"
    )

    const val PERIOD_LOCK_MSG = DomainStrings.PERIOD_LOCK_MSG

    const val BASIS_WARN =
        "هشدار مهم مبنای نقدی: در این حالت، دستمزد شاگردان فقط زمانی از سود قابل تقسیم کم می‌شود که واقعاً به آن‌ها پول پرداخت یا مساعده داده باشید. اگر شاگردان کار کرده‌اند اما هنوز تسویه نکرده‌اید، دستمزد پرداخت‌نشده آن‌ها هنوز داخل «مانده قابل تقسیم بین اوستاها» باقی مانده است؛ پیش از برداشت کامل سود، بخش «کل دستمزد استحقاقی» یا حالت «تعهدی — تسویه نهایی» را بررسی کنید."

    const val BASIS_INFO =
        "دستمزد از همان روز کار از سود کم می‌شود، حتی اگر هنوز پرداخت نشده. برای تسویه نهایی مناسب است."

    const val CASH_BASIS_DESC =
        "دستمزد شاگردان وقتی به آن‌ها پرداخت شود از سود کم می‌شود. برای کار روزمره مناسب است."

    val TYPE_ORDER: Map<String, Int> = mapOf(
        "master" to 0,
        "apprentice" to 1,
        "custom" to 2
    )

    data class OnboardingStep(
        val step: Int,
        val id: String,
        val title: String,
        val targetNav: String,
        val summary: String,
        val tip: String
    )

    // 12-Step Interactive Coach Tour (§Tour)
    val OB_STEPS = listOf(
        OnboardingStep(
            1, "active_project", "پروژه فعال", "today",
            "منوی انتخاب پروژه در نوار بالای صفحه را باز کنید تا نحوه جابه‌جایی بین کارگاه‌ها را ببینید.",
            "در این تور در «پروژه‌ی آزمایشی» می‌مانیم؛ با تغییر پروژه به کارگاه واقعی، تور موقتاً بسته می‌شود."
        ),
        OnboardingStep(
            2, "bulk_present", "حاضر زدن همه", "today",
            "برای همه ۸ ساعت ثبت کنید؛ اول پیش‌نمایش را ببینید.",
            "پیش از اعمال نهایی، استثناهایی مثل غایب‌ها یا اضافه‌کاری‌ها در پیش‌نمایش دست‌نخورده نمایش داده می‌شوند."
        ),
        OnboardingStep(
            3, "absent_overtime", "غایب و اضافه‌کاری", "today",
            "یک نفر را غایب کنید و برای یک نفر ۱۰ ساعت ثبت کنید.",
            "با سگمنت یا لغزان ساعت کارکرد، ساعت اضافه و غیبت را دقیق ثبت کنید."
        ),
        OnboardingStep(
            4, "undo_toast", "واگرد", "today",
            "یک تغییر آزمایشی در حضور امروز بزنید و بلافاصله روی «واگرد» پایین صفحه بزنید.",
            "دکمه «واگرد» تا ۷ ثانیه پایین صفحه می‌ماند؛ از «تاریخچه تغییرات» هم می‌توانید رکورد را برگردانید (در صفحه‌کلید با Ctrl+Z)."
        ),
        OnboardingStep(
            5, "quick_expense", "ثبت سریع خرج", "expenses",
            "شرح دلخواه بنویسید، مبلغ ۴۵۰ را با کلید «۰۰۰» وارد کرده و هزینه را ثبت کنید.",
            "کلیدهای «۰۰۰» و «۰۰۰٬۰۰۰» روی صفحه‌کلید مبلغ، ورود ارقام کارگاهی را چندبرابر سریع‌تر می‌کنند."
        ),
        OnboardingStep(
            6, "payout_receipt_card", "پرداخت و کارت رسید", "payouts",
            "یک پرداختی دستمزد یا علی‌الحساب ثبت کنید و کارت رسید را ببینید.",
            "پس از ذخیره پرداختی، کارت رسید سیاه‌وسفید آماده اشتراک در واتساپ یا تلگرام ساخته می‌شود."
        ),
        OnboardingStep(
            7, "person_detail", "حساب هر نفر", "users",
            "روی نام یک نفر بزنید تا مانده حسابش را ببینید.",
            "در برگه جزئیات فرد، خلاصه حضور، پرداختی‌ها، تعدیلات و صورت‌حساب در دسترس است."
        ),
        OnboardingStep(
            8, "confidential_mode", "حالت محرمانه", "today",
            "آیکون چشم (حالت محرمانه) را در نوار بالای صفحه بزنید تا مبالغ مخفی شوند.",
            "وقتی حالت محرمانه روشن است همه مبالغ با «•••» نمایش داده می‌شوند؛ با نگه‌داشتن انگشت روی «•••» (یا چشم کنار مبلغ) موقتاً دیده می‌شود."
        ),
        OnboardingStep(
            9, "attendance_views", "دو نمای حضور", "attendance",
            "بین کارت‌ها و ماتریس جابه‌جا شوید؛ ویرایش‌ها از دست نمی‌روند.",
            "پیش‌نویس ویرایش‌های ذخیره‌نشده در هر دو نما مشترک است."
        ),
        OnboardingStep(
            10, "health_check", "سلامت داده", "health",
            "خطاها را پیدا و با یک لمس اصلاح کنید.",
            "موارد قرمز پیش از تسویه باید اصلاح شوند؛ موارد تکراری با یک لمس پاکسازی می‌شوند."
        ),
        OnboardingStep(
            11, "settlement_wizard", "تسویه", "settlement",
            "چهار گام تسویه را مرور کنید، در گام ۳ «ساخت برنامه تسویه دوره» را بزنید و یک ردیف را «تسویه شد» تیک بزنید.",
            "تیک زدن هر خط برنامه تسویه، سند واقعی آن را در دفاتر ثبت می‌کند."
        ),
        OnboardingStep(
            12, "lock_and_export", "قفل و خروجی", "reports",
            "دوره را قفل کنید و صورت‌حساب A4 را بگیرید.",
            "از کادر قفل دوره در بالای همین صفحه دوره را قفل کنید تا ضرایب محفوظ بمانند، سپس خروجی PDF A4 بگیرید."
        )
    )

    data class PracticeItem(
        val id: String,
        val title: String,
        val desc: String,
        val targetNav: String
    )

    val PRACTICE_ITEMS = listOf(
        PracticeItem("att_today", "ثبت حضور امروز", "تمرین ثبت کارکرد کامل، نصفه و ساعتی برای اعضای کارگاه", "today"),
        PracticeItem("new_exp", "ثبت هزینه جدید", "تمرین ثبت خرید مصالح از صندوق مشترک یا جیب شخصی اوستا", "expenses"),
        PracticeItem("new_rec", "واریزی کارفرما", "تمرین ثبت علی‌الحساب کارفرما در یک بازه زمانی مشخص", "receipts"),
        PracticeItem("new_pay", "پرداخت به شاگرد", "تمرین ثبت پرداخت دستمزد هفتگی شاگرد و مشاهده مانده حساب", "payouts")
    )

    val CRUD_INTROS: Map<String, String> = mapOf(
        "expenses" to "هزینه‌های جاری کارگاه را ثبت کنید. اگر اوستایی از جیب خود خرج کرده، پرداخت‌کننده را نام او قرار دهید تا در تسویه لحاظ شود.",
        "receipts" to "مبالغ دریافتی از کارفرما را همراه با بازه زمانی و تاریخ دریافت وارد کنید تا سهم هر دوره مالی به دقت محاسبه گردد.",
        "payouts" to "پرداخت‌های انجام‌شده به شاگردها/پرسنل یا اوستاها (از روی سهم، از روی کل کار یا انتقال بین اوستاها) را با انتخاب روش و پرداخت‌کننده ثبت کنید.",
        "adjustments" to "پاداش، جریمه، مساعده و تسویه نقدی مانده منفی اوستاها در این صفحه مدیریت می‌شود.",
        "wages" to "نرخ دستمزد روزانه شاگردها و پرسنل سایر را به همراه تاریخ اعمال ثبت کنید.",
        "users" to "فهرست اوستاها (شرکای سود)، شاگردها و پرسنل سایر کارگاه را مدیریت کنید."
    )

    fun isValidEntityId(id: String?): Boolean = !id.isNullOrBlank() && ID_REGEX.matches(id)

    fun makeId(prefix: String): String {
        val ts = java.lang.Long.toString(System.currentTimeMillis(), 36)
        val rand = java.lang.Long.toString(abs(java.util.concurrent.ThreadLocalRandom.current().nextLong()), 36).take(6)
        return "${prefix}_${ts}_${rand}".take(64)
    }

    fun computeVerifiedTourSteps(
        agg: ProjectAggregate?,
        prefs: AppPrefs,
        sessionSignals: Set<String> = emptySet(),
        todayIso: String = JalaliCalendar.todayGregIso()
    ): Set<Int> {
        if (agg == null) return emptySet()
        val done = HashSet<Int>()
        if ("project_switcher_opened" in sessionSignals ||
            "project_switched" in sessionSignals ||
            prefs.recentProjectIds.size > 1 ||
            (!agg.project.isSandbox && agg.project.id != "prj_sample")
        ) {
            done.add(1)
        }
        val activeUsersCount = agg.users.count { it.deletedAt == null && it.active }
        if ("bulk_present" in sessionSignals ||
            agg.auditLog.any { it.entity == "attendance_bulk" } ||
            (activeUsersCount > 0 && agg.attendance.count { it.voidedAt == null && it.date == todayIso } >= activeUsersCount)
        ) {
            done.add(2)
        }
        val step3Done = if (agg.project.isSandbox) {
            ("att_absent_recorded" in sessionSignals && "att_overtime_recorded" in sessionSignals) ||
                (agg.attendance.any { it.voidedAt == null && it.date == todayIso && it.kind == "ABSENT" } &&
                    agg.attendance.any {
                        it.voidedAt == null && it.date == todayIso &&
                            it.kind == "HOURS" && it.halfHours > agg.project.baseHalfHours
                    })
        } else {
            agg.attendance.any { it.voidedAt == null && it.kind == "ABSENT" } &&
                agg.attendance.any { it.voidedAt == null && it.kind == "HOURS" && it.halfHours > agg.project.baseHalfHours }
        }
        if (step3Done) {
            done.add(3)
        }
        if ("undo_performed" in sessionSignals ||
            agg.auditLog.any { !it.revertedBy.isNullOrBlank() || it.action == "RESTORE" }
        ) {
            done.add(4)
        }
        val expenseOk = if (agg.project.isSandbox) {
            agg.auditLog.any { it.entity == "expense" && it.action == "CREATE" }
        } else {
            agg.expenses.any { it.voidedAt == null }
        }
        if (expenseOk) done.add(5)
        val payoutOk = if (agg.project.isSandbox) {
            agg.auditLog.any { it.entity == "payout" && it.action == "CREATE" } || "receipt_card_opened" in sessionSignals
        } else {
            agg.payouts.any { it.voidedAt == null }
        }
        if (payoutOk) done.add(6)
        if ("person_detail_opened" in sessionSignals) done.add(7)
        if ("toggled_confidential" in sessionSignals || prefs.confidential) done.add(8)
        if ("switched_att_view" in sessionSignals) done.add(9)
        if ("health_checked" in sessionSignals ||
            agg.auditLog.any { it.entity == "health_cleanup" || it.entity == "health_clean_orphans" }
        ) {
            done.add(10)
        }
        if (agg.plans.any { plan -> plan.edges.any { it.settledAt != null } }) {
            done.add(11)
        }
        val isLocked = agg.project.locked || agg.periods.any { it.status == "locked" }
        if (isLocked && ("exported_a4" in sessionSignals || prefs.lastExport != null)) {
            done.add(12)
        }
        return done
    }
}

@Serializable
data class DomainProject(
    val id: String,
    val name: String,
    val createdAt: Long,
    val isSandbox: Boolean = false,
    val rangeFrom: String = "",
    val rangeTo: String = "",
    val theme: String = "light",
    val overtimeFactor: String = "1",
    val absentPenalty: String = "0.5",
    val profitBasis: String = "cash",
    val locked: Boolean = false,
    val enableAttachments: Boolean = true,
    // Stayar v2 appended fields (preserving positional compatibility)
    val baseHalfHours: Int = DomainConstants.DEFAULT_BASE_HALF_HOURS,
    val employer: String? = null,
    val status: String = "active", // active | archived
    val colorKey: Int = 0, // 0..7
    val seq: Long = 0L,
    val updatedAt: Long = createdAt,
    val createdBy: String = "",
    val deletedAt: Long? = null
)

@Serializable
data class DomainUser(
    val projectId: String,
    val id: String,
    val name: String,
    val role: String = "",
    val type: String = "apprentice", // master | apprentice | custom
    val workFactor: String = "1",
    val active: Boolean = true,
    val main: Boolean = false,
    val createdAt: Long,
    val deletedAt: Long? = null,
    // Stayar v2 appended fields
    val phone: String? = null,
    val notes: String? = null,
    val defaultWage: Long? = null,
    val seq: Long = 0L,
    val updatedAt: Long = createdAt,
    val createdBy: String = ""
)

@Serializable
data class DomainWage(
    val projectId: String,
    val id: String,
    val userId: String,
    val rate: Long,
    val effectiveDate: String,
    // Stayar v2 appended fields
    val seq: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String = "",
    val voidedAt: Long? = null,
    val voidedBy: String? = null,
    val voidReason: String? = null
)

@Serializable
data class DomainAttendance(
    val projectId: String,
    val date: String,
    val userId: String,
    val kind: String, // FULL | HALF | ABSENT | HOURS
    val halfHours: Int, // hours * 2 (0.5h = 1 .. 24h = 48)
    // Stayar v2 appended fields
    val id: String = "",
    val note: String? = null,
    val seq: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String = "",
    val voidedAt: Long? = null,
    val voidedBy: String? = null,
    val voidReason: String? = null
)

@Serializable
data class DomainCategory(
    val projectId: String,
    val id: String,
    val name: String,
    // Stayar v2 appended fields
    val sortOrder: Int = 0,
    val seq: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String = "",
    val deletedAt: Long? = null
)

@Serializable
data class DomainExpense(
    val projectId: String,
    val id: String,
    val date: String,
    val description: String,
    val categoryId: String? = null,
    val payerId: String = "shared",
    val amount: Long,
    val active: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val voidedAt: Long? = null,
    // Stayar v2 appended fields
    val attachmentId: String? = null,
    val seq: Long = 0L,
    val createdBy: String = "",
    val voidedBy: String? = null,
    val voidReason: String? = null
)

@Serializable
data class DomainReceipt(
    val projectId: String,
    val id: String,
    val dateFrom: String,
    val dateTo: String,
    val amount: Long,
    val description: String = "",
    val active: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val voidedAt: Long? = null,
    // Stayar v2 appended fields
    val receivedDate: String = dateFrom,
    val attachmentId: String? = null,
    val seq: Long = 0L,
    val createdBy: String = "",
    val voidedBy: String? = null,
    val voidReason: String? = null
)

@Serializable
data class DomainPayout(
    val projectId: String,
    val id: String,
    val date: String,
    val userId: String,
    val amount: Long,
    val description: String = "",
    val active: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val voidedAt: Long? = null,
    val payerId: String = "shared",
    val payoutMode: String = "staff", // staff | master_share | master_job
    // Stayar v2 appended fields
    val method: String = "cash", // cash | card | transfer | cheque
    val checkStatus: String? = null, // pending | cleared | bounced (required iff cheque)
    val attachmentId: String? = null,
    val edgeId: String? = null,
    val seq: Long = 0L,
    val createdBy: String = "",
    val voidedBy: String? = null,
    val voidReason: String? = null
)

@Serializable
data class DomainTransfer(
    val projectId: String,
    val id: String,
    val date: String,
    val fromId: String? = null,
    val toId: String? = null,
    val amount: Long,
    val description: String = "",
    val kind: String = "peer", // peer | advance
    val active: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val voidedAt: Long? = null,
    // Stayar v2 appended fields
    val edgeId: String? = null,
    val seq: Long = 0L,
    val createdBy: String = "",
    val voidedBy: String? = null,
    val voidReason: String? = null
)

@Serializable
data class DomainAdjustment(
    val projectId: String,
    val id: String,
    val date: String,
    val userId: String,
    val kind: String = "bonus", // bonus | penalty | assistance | settle
    val amount: Long,
    val description: String = "",
    val active: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val voidedAt: Long? = null,
    // Stayar v2 appended fields
    val edgeId: String? = null,
    val seq: Long = 0L,
    val createdBy: String = "",
    val voidedBy: String? = null,
    val voidReason: String? = null
)

@Serializable
data class FrozenUser(
    val type: String, // master | apprentice | custom
    val workFactor: String = "1",
    val active: Boolean = true,
    val name: String = "",
    val createdAt: Long = 0L
)

@Serializable
data class ParamsSnapshot(
    val formulaVersion: Int = DomainConstants.FORMULA_VERSION,
    val baseHalfHours: Int = DomainConstants.DEFAULT_BASE_HALF_HOURS,
    val overtimeFactor: String = "1",
    val absentPenalty: String = "0.5",
    val profitBasis: String = "cash", // cash | commitment
    val users: Map<String, FrozenUser> = emptyMap()
)

@Serializable
data class DomainPeriod(
    val id: String,
    val projectId: String,
    val rangeFrom: String,
    val rangeTo: String,
    val status: String = "open", // open | settled | locked
    val paramsSnapshot: ParamsSnapshot? = null,
    val settledAt: Long? = null,
    val lockedAt: Long? = null,
    val lockedBy: String? = null,
    val seq: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String = ""
)

@Serializable
data class DomainSettlementEdge(
    val id: String, // "${planId}:${index}"
    val kind: String, // peer | fund-in | fund-out-master | fund-out-worker
    val fromId: String, // userId or "fund"
    val toId: String, // userId or "fund"
    val amount: Long,
    val recordTable: String, // transfers | adjustments | payouts
    val recordId: String? = null,
    val settledAt: Long? = null,
    val settledBy: String? = null
)

@Serializable
data class DomainSettlementPlan(
    val id: String,
    val projectId: String,
    val periodId: String,
    val method: String = "peer", // fund | peer
    val paramsSnapshot: ParamsSnapshot = ParamsSnapshot(),
    val basisFingerprint: String = "",
    val edges: List<DomainSettlementEdge> = emptyList(),
    val supersededBy: String? = null,
    val seq: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String = ""
)

@Serializable
data class DomainOperator(
    val id: String,
    val name: String,
    val active: Boolean = true,
    val createdAt: Long = 0L
)

@Serializable
data class DomainHoliday(
    val date: String, // Gregorian ISO YYYY-MM-DD
    val title: String
)

@Serializable
data class TourState(
    val status: String = "never", // never | declined | in-progress | done
    val step: Int = 1, // 1..12
    val missions: List<Int> = emptyList(),
    val checklistDismissed: Boolean = false,
    val checklistCollapsed: Boolean = false
)

@Serializable
data class DomainAuditEntry(
    val id: String,
    val projectId: String,
    val entity: String,
    val entityId: String,
    val action: String, // CREATE | UPDATE | VOID | RESTORE
    val beforeJson: String? = null,
    val afterJson: String? = null,
    val at: Long,
    // Stayar v2 Commit metadata
    val kind: String = "",
    val opId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val summaryJson: String? = null,
    val undoable: Boolean = true,
    val revertedBy: String? = null,
    val inverseJson: String? = null
)

@Serializable
data class DomainAttachment(
    val id: String,
    val projectId: String,
    val ownerType: String, // expense | receipt | payout
    val ownerId: String,
    val relativePath: String,
    val sha256: String,
    val mime: String,
    val size: Long,
    val createdAt: Long,
    val width: Int = 0,
    val height: Int = 0
)

@Serializable
data class ProjectAggregate(
    val project: DomainProject,
    val users: List<DomainUser> = emptyList(),
    val wages: List<DomainWage> = emptyList(),
    val attendance: List<DomainAttendance> = emptyList(),
    val categories: List<DomainCategory> = emptyList(),
    val expenses: List<DomainExpense> = emptyList(),
    val receipts: List<DomainReceipt> = emptyList(),
    val payouts: List<DomainPayout> = emptyList(),
    val transfers: List<DomainTransfer> = emptyList(),
    val adjustments: List<DomainAdjustment> = emptyList(),
    val auditLog: List<DomainAuditEntry> = emptyList(),
    val attachments: List<DomainAttachment> = emptyList(),
    // Stayar v2 appended lists
    val periods: List<DomainPeriod> = emptyList(),
    val plans: List<DomainSettlementPlan> = emptyList()
)

@Serializable
data class DateRangeFilter(
    val from: String = "",
    val to: String = ""
)

@Serializable
data class AppPrefs(
    val activeProjectId: String? = null,
    val theme: String = "light",
    val soundEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val onboardingChapter: Int = 1,
    val preTourIntroSeen: Boolean = false,
    val lastExport: Long? = null,
    val nagUntil: Long? = null,
    val autoBackupIntervalMin: Int = 15,
    val hasPin: Boolean = false,
    val biometricEnabled: Boolean = false,
    val safAutoBackupTreeUri: String? = null,
    val safBackupCadence: String = "off", // off | daily | weekly
    val lastSafAutoBackupAt: Long? = null,
    val lastSafAutoBackupError: String? = null,
    // Stayar v2 preferences
    val sunMode: String = "off", // off | on | auto
    val oledMode: Boolean = false,
    val textScalePct: Int = 130, // 100 | 115 | 130
    val gloveMode: Boolean = false,
    val reduceMotionOverride: Boolean? = null,
    val density: String = "M", // S | M | L
    val soundVolume: Int = 1, // 1 | 2 | 3
    val confidential: Boolean = false,
    val recentProjectIds: List<String> = emptyList(),
    val operators: List<DomainOperator> = emptyList(),
    val lastOperatorId: String? = null,
    val tourState: TourState = TourState(),
    val seenTips: List<String> = emptyList(),
    val lastBackupAt: Long? = null,
    val pinFailedCount: Int = 0,
    val pinLockedUntilMs: Long? = null,
    val customHolidays: List<DomainHoliday> = emptyList(),
    val attendanceViewMode: String = "cards", // cards | matrix
    val railExpanded: Boolean = true,
    val activeNavId: String = "today",
    val defaultBaseHalfHours: Int = DomainConstants.DEFAULT_BASE_HALF_HOURS,
    val defaultOvertimeFactor: String = "1",
    val defaultAbsentPenalty: String = "0.5",
    val defaultProfitBasis: String = "cash",
    val pinnedMetricIds: List<String> = emptyList(),
    val pinAutoLockMinutes: Int = 0, // 0=immediate on background, 1, 5, 15
    val plannedWorkDaysByProject: Map<String, Int> = emptyMap()
)
