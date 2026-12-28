package com.workshop.ledger.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.workshop.ledger.domain.DomainAdjustment
import com.workshop.ledger.domain.DomainAttachment
import com.workshop.ledger.domain.DomainAttendance
import com.workshop.ledger.domain.DomainAuditEntry
import com.workshop.ledger.domain.DomainCategory
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainExpense
import com.workshop.ledger.domain.DomainPayout
import com.workshop.ledger.domain.DomainPeriod
import com.workshop.ledger.domain.DomainProject
import com.workshop.ledger.domain.DomainReceipt
import com.workshop.ledger.domain.DomainSettlementEdge
import com.workshop.ledger.domain.DomainSettlementPlan
import com.workshop.ledger.domain.DomainTransfer
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.DomainWage
import com.workshop.ledger.domain.ParamsSnapshot
import com.workshop.ledger.domain.Rational
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Room TypeConverters for Gregorian ISO dates (TEXT YYYY-MM-DD) and exact BigDecimal (TEXT).
 */
class StayarTypeConverters {
    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? =
        value?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    @TypeConverter
    fun fromBigDecimal(value: BigDecimal?): String? =
        value?.stripTrailingZeros()?.toPlainString()

    @TypeConverter
    fun toBigDecimal(value: String?): BigDecimal? =
        value?.takeIf { it.isNotBlank() }?.let { runCatching { BigDecimal(it) }.getOrNull() }
}

private val entityJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

// 1. projects
@Entity(
    tableName = "projects",
    indices = [
        Index(value = ["createdAt"], name = "idx_projects_created_at")
    ]
)
data class ProjectEntity(
    @PrimaryKey val id: String,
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
    // v5 / Stayar v2 fields
    val baseHalfHours: Int = DomainConstants.DEFAULT_BASE_HALF_HOURS,
    val employer: String? = null,
    val status: String = "active",
    val colorKey: Int = 0,
    val seq: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String = "",
    val deletedAt: Long? = null
)

// 2. users
@Entity(
    tableName = "users",
    primaryKeys = ["projectId", "id"],
    indices = [
        Index(value = ["projectId"], name = "idx_users_project")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class UserEntity(
    val projectId: String,
    val id: String,
    val name: String,
    val role: String = "",
    val type: String = "apprentice",
    val workFactor: String = "1",
    val active: Boolean = true,
    val main: Boolean = false,
    val createdAt: Long,
    val deletedAt: Long? = null,
    // v5 / Stayar v2 fields
    val phone: String? = null,
    val notes: String? = null,
    val defaultWage: Long? = null,
    val seq: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String = ""
)

// 3. wages
@Entity(
    tableName = "wages",
    primaryKeys = ["projectId", "id"],
    indices = [
        Index(value = ["projectId", "userId", "effectiveDate"], name = "idx_wages_project_user_date")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class WageEntity(
    val projectId: String,
    val id: String,
    val userId: String,
    val rate: Long,
    val effectiveDate: String,
    // v5 / Stayar v2 fields
    val seq: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String = "",
    val voidedAt: Long? = null,
    val voidedBy: String? = null,
    val voidReason: String? = null
)

// 4. attendance (PK: projectId, id to support H-01 duplicate resolution & soft-void)
@Entity(
    tableName = "attendance",
    primaryKeys = ["projectId", "id"],
    indices = [
        Index(value = ["projectId", "date"], name = "idx_attendance_project_date"),
        Index(value = ["projectId", "userId", "date"], name = "idx_attendance_project_user_date")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class AttendanceEntity(
    val projectId: String,
    val id: String,
    val date: String,
    val userId: String,
    val kind: String,
    val halfHours: Int,
    // v5 / Stayar v2 fields
    val note: String? = null,
    val seq: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String = "",
    val voidedAt: Long? = null,
    val voidedBy: String? = null,
    val voidReason: String? = null
)

// 5. categories
@Entity(
    tableName = "categories",
    primaryKeys = ["projectId", "id"],
    indices = [
        Index(value = ["projectId"], name = "idx_categories_project"),
        Index(value = ["projectId", "sortOrder"], name = "idx_categories_project_sort")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class CategoryEntity(
    val projectId: String,
    val id: String,
    val name: String,
    // v5 / Stayar v2 fields
    val sortOrder: Int = 0,
    val seq: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String = "",
    val deletedAt: Long? = null
)

// 6. expenses
@Entity(
    tableName = "expenses",
    primaryKeys = ["projectId", "id"],
    indices = [
        Index(value = ["projectId", "date"], name = "idx_expenses_project_date"),
        Index(value = ["projectId", "date", "createdAt"], name = "idx_expenses_project_date_created")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ExpenseEntity(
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
    // v5 / Stayar v2 fields
    val attachmentId: String? = null,
    val seq: Long = 0L,
    val createdBy: String = "",
    val voidedBy: String? = null,
    val voidReason: String? = null
)

// 7. receipts (employer deposits)
@Entity(
    tableName = "receipts",
    primaryKeys = ["projectId", "id"],
    indices = [
        Index(value = ["projectId", "dateFrom"], name = "idx_receipts_project_date_from"),
        Index(value = ["projectId", "dateTo"], name = "idx_receipts_project_date_to"),
        Index(value = ["projectId", "dateFrom", "createdAt"], name = "idx_receipts_project_date_created")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ReceiptEntity(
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
    // v5 / Stayar v2 fields
    val receivedDate: String = "",
    val attachmentId: String? = null,
    val seq: Long = 0L,
    val createdBy: String = "",
    val voidedBy: String? = null,
    val voidReason: String? = null
)

// 8. payouts (staff + preserved master_share / master_job payouts + method/cheque status)
@Entity(
    tableName = "payouts",
    primaryKeys = ["projectId", "id"],
    indices = [
        Index(value = ["projectId", "date"], name = "idx_payouts_project_date"),
        Index(value = ["projectId", "userId", "date"], name = "idx_payouts_project_user_date"),
        Index(value = ["projectId", "date", "createdAt"], name = "idx_payouts_project_date_created")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class PayoutEntity(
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
    val payoutMode: String = "staff",
    // v5 / Stayar v2 fields
    val method: String = "cash",
    val checkStatus: String? = null,
    val attachmentId: String? = null,
    val edgeId: String? = null,
    val seq: Long = 0L,
    val createdBy: String = "",
    val voidedBy: String? = null,
    val voidReason: String? = null
)

// 9. transfers (peer between masters or advance from fund)
@Entity(
    tableName = "transfers",
    primaryKeys = ["projectId", "id"],
    indices = [
        Index(value = ["projectId", "date"], name = "idx_transfers_project_date"),
        Index(value = ["projectId", "date", "createdAt"], name = "idx_transfers_project_date_created")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class TransferEntity(
    val projectId: String,
    val id: String,
    val date: String,
    val fromId: String? = null,
    val toId: String? = null,
    val amount: Long,
    val description: String = "",
    val kind: String = "peer",
    val active: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val voidedAt: Long? = null,
    // v5 / Stayar v2 fields
    val edgeId: String? = null,
    val seq: Long = 0L,
    val createdBy: String = "",
    val voidedBy: String? = null,
    val voidReason: String? = null
)

// 10. adjustments (bonus | penalty | assistance | settle)
@Entity(
    tableName = "adjustments",
    primaryKeys = ["projectId", "id"],
    indices = [
        Index(value = ["projectId", "date"], name = "idx_adjustments_project_date"),
        Index(value = ["projectId", "userId", "date"], name = "idx_adjustments_project_user_date"),
        Index(value = ["projectId", "date", "createdAt"], name = "idx_adjustments_project_date_created")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class AdjustmentEntity(
    val projectId: String,
    val id: String,
    val date: String,
    val userId: String,
    val kind: String = "bonus",
    val amount: Long,
    val description: String = "",
    val active: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val voidedAt: Long? = null,
    // v5 / Stayar v2 fields
    val edgeId: String? = null,
    val seq: Long = 0L,
    val createdBy: String = "",
    val voidedBy: String? = null,
    val voidReason: String? = null
)

// 11. audit_log (append-only financial audit trail + Commit metadata)
@Entity(
    tableName = "audit_log",
    indices = [
        Index(value = ["projectId", "at"], name = "idx_audit_project_at")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val entity: String,
    val entityId: String,
    val action: String, // CREATE | UPDATE | VOID | RESTORE
    val beforeJson: String? = null,
    val afterJson: String? = null,
    val at: Long,
    // v5 / Stayar v2 Commit metadata
    val kind: String = "",
    val opId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val summaryJson: String? = null,
    val undoable: Boolean = true,
    val revertedBy: String? = null,
    val inverseJson: String? = null
)

// 12. attachments (metadata only; compressed files stored on disk, NEVER BLOBs)
@Entity(
    tableName = "attachments",
    indices = [
        Index(value = ["projectId", "ownerType", "ownerId"], name = "idx_attachments_owner")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val ownerType: String, // expense | receipt | payout
    val ownerId: String,
    val relativePath: String,
    val sha256: String,
    val mime: String,
    val size: Long,
    val createdAt: Long,
    // v5 / Stayar v2 dimensions
    val width: Int = 0,
    val height: Int = 0
)

// 13. periods (Stayar v2 period lifecycle & frozen ParamsSnapshot)
@Entity(
    tableName = "periods",
    primaryKeys = ["projectId", "id"],
    indices = [
        Index(value = ["projectId"], name = "idx_periods_project"),
        Index(value = ["projectId", "createdAt"], name = "idx_periods_project_created")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class PeriodEntity(
    val projectId: String,
    val id: String,
    val rangeFrom: String,
    val rangeTo: String,
    val status: String = "open", // open | settled | locked
    val paramsSnapshotJson: String? = null,
    val settledAt: Long? = null,
    val lockedAt: Long? = null,
    val lockedBy: String? = null,
    val seq: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String = ""
)

// 14. plans (Stayar v2 SettlementPlan with interactive edges)
@Entity(
    tableName = "plans",
    primaryKeys = ["projectId", "id"],
    indices = [
        Index(value = ["projectId", "periodId"], name = "idx_plans_project_period"),
        Index(value = ["projectId", "createdAt"], name = "idx_plans_project_created")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class SettlementPlanEntity(
    val projectId: String,
    val id: String,
    val periodId: String,
    val method: String = "peer", // fund | peer
    val paramsSnapshotJson: String = "{}",
    val basisFingerprint: String = "",
    val edgesJson: String = "[]",
    val supersededBy: String? = null,
    val seq: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String = ""
)

// === Exact Domain <-> Entity Mappers ===

fun ProjectEntity.toDomain(): DomainProject = DomainProject(
    id = id,
    name = name,
    createdAt = createdAt,
    isSandbox = isSandbox,
    rangeFrom = rangeFrom,
    rangeTo = rangeTo,
    theme = theme,
    overtimeFactor = overtimeFactor,
    absentPenalty = absentPenalty,
    profitBasis = profitBasis,
    locked = locked,
    enableAttachments = enableAttachments,
    baseHalfHours = baseHalfHours.coerceIn(
        DomainConstants.ParamBounds.MIN_BASE_HALF_HOURS,
        DomainConstants.ParamBounds.MAX_BASE_HALF_HOURS
    ),
    employer = employer,
    status = status,
    colorKey = colorKey,
    seq = seq,
    updatedAt = if (updatedAt > 0L) updatedAt else createdAt,
    createdBy = createdBy,
    deletedAt = deletedAt
)

fun DomainProject.toEntity(): ProjectEntity = ProjectEntity(
    id = id,
    name = name,
    createdAt = createdAt,
    isSandbox = isSandbox,
    rangeFrom = rangeFrom,
    rangeTo = rangeTo,
    theme = theme,
    overtimeFactor = Rational.fromDecimalString(overtimeFactor, Rational.ONE).toDecimalString(4),
    absentPenalty = Rational.fromDecimalString(absentPenalty, Rational.HALF).toDecimalString(4),
    profitBasis = profitBasis,
    locked = locked,
    enableAttachments = enableAttachments,
    baseHalfHours = baseHalfHours.coerceIn(
        DomainConstants.ParamBounds.MIN_BASE_HALF_HOURS,
        DomainConstants.ParamBounds.MAX_BASE_HALF_HOURS
    ),
    employer = employer,
    status = status,
    colorKey = colorKey,
    seq = seq,
    updatedAt = if (updatedAt > 0L) updatedAt else createdAt,
    createdBy = createdBy,
    deletedAt = deletedAt
)

fun UserEntity.toDomain(): DomainUser = DomainUser(
    projectId = projectId,
    id = id,
    name = name,
    role = role,
    type = type,
    workFactor = workFactor,
    active = active,
    main = main,
    createdAt = createdAt,
    deletedAt = deletedAt,
    phone = phone,
    notes = notes,
    defaultWage = defaultWage,
    seq = seq,
    updatedAt = if (updatedAt > 0L) updatedAt else createdAt,
    createdBy = createdBy
)

fun DomainUser.toEntity(): UserEntity = UserEntity(
    projectId = projectId,
    id = id,
    name = name,
    role = role,
    type = type,
    workFactor = Rational.fromDecimalString(workFactor, Rational.ONE).toDecimalString(4),
    active = active,
    main = main,
    createdAt = createdAt,
    deletedAt = deletedAt,
    phone = phone,
    notes = notes,
    defaultWage = defaultWage,
    seq = seq,
    updatedAt = if (updatedAt > 0L) updatedAt else createdAt,
    createdBy = createdBy
)

fun WageEntity.toDomain(): DomainWage = DomainWage(
    projectId = projectId,
    id = id,
    userId = userId,
    rate = rate,
    effectiveDate = effectiveDate,
    seq = seq,
    createdAt = createdAt,
    updatedAt = updatedAt,
    createdBy = createdBy,
    voidedAt = voidedAt,
    voidedBy = voidedBy,
    voidReason = voidReason
)

fun DomainWage.toEntity(): WageEntity = WageEntity(
    projectId = projectId,
    id = id,
    userId = userId,
    rate = rate,
    effectiveDate = effectiveDate,
    seq = seq,
    createdAt = createdAt,
    updatedAt = updatedAt,
    createdBy = createdBy,
    voidedAt = voidedAt,
    voidedBy = voidedBy,
    voidReason = voidReason
)

fun AttendanceEntity.toDomain(): DomainAttendance = DomainAttendance(
    projectId = projectId,
    date = date,
    userId = userId,
    kind = kind,
    halfHours = halfHours,
    id = id,
    note = note,
    seq = seq,
    createdAt = createdAt,
    updatedAt = updatedAt,
    createdBy = createdBy,
    voidedAt = voidedAt,
    voidedBy = voidedBy,
    voidReason = voidReason
)

private val SAFE_ATT_ID_REGEX = Regex("[^A-Za-z0-9_.-]")

fun DomainAttendance.toEntity(): AttendanceEntity {
    val stableId = id.ifBlank {
        "att_${date}_${userId}".replace(SAFE_ATT_ID_REGEX, "_").take(64)
    }
    return AttendanceEntity(
        projectId = projectId,
        id = stableId,
        date = date,
        userId = userId,
        kind = kind,
        halfHours = halfHours,
        note = note,
        seq = seq,
        createdAt = createdAt,
        updatedAt = updatedAt,
        createdBy = createdBy,
        voidedAt = voidedAt,
        voidedBy = voidedBy,
        voidReason = voidReason
    )
}

fun CategoryEntity.toDomain(): DomainCategory = DomainCategory(
    projectId = projectId,
    id = id,
    name = name,
    sortOrder = sortOrder,
    seq = seq,
    createdAt = createdAt,
    updatedAt = updatedAt,
    createdBy = createdBy,
    deletedAt = deletedAt
)

fun DomainCategory.toEntity(): CategoryEntity = CategoryEntity(
    projectId = projectId,
    id = id,
    name = name,
    sortOrder = sortOrder,
    seq = seq,
    createdAt = createdAt,
    updatedAt = updatedAt,
    createdBy = createdBy,
    deletedAt = deletedAt
)

fun ExpenseEntity.toDomain(): DomainExpense = DomainExpense(
    projectId = projectId,
    id = id,
    date = date,
    description = description,
    categoryId = categoryId,
    payerId = payerId,
    amount = amount,
    active = active,
    createdAt = createdAt,
    updatedAt = updatedAt,
    voidedAt = voidedAt,
    attachmentId = attachmentId,
    seq = seq,
    createdBy = createdBy,
    voidedBy = voidedBy,
    voidReason = voidReason
)

fun DomainExpense.toEntity(): ExpenseEntity = ExpenseEntity(
    projectId = projectId,
    id = id,
    date = date,
    description = description,
    categoryId = categoryId,
    payerId = payerId,
    amount = amount,
    active = active,
    createdAt = createdAt,
    updatedAt = updatedAt,
    voidedAt = voidedAt,
    attachmentId = attachmentId,
    seq = seq,
    createdBy = createdBy,
    voidedBy = voidedBy,
    voidReason = voidReason
)

fun ReceiptEntity.toDomain(): DomainReceipt = DomainReceipt(
    projectId = projectId,
    id = id,
    dateFrom = dateFrom,
    dateTo = dateTo,
    amount = amount,
    description = description,
    active = active,
    createdAt = createdAt,
    updatedAt = updatedAt,
    voidedAt = voidedAt,
    receivedDate = receivedDate.ifBlank { dateFrom },
    attachmentId = attachmentId,
    seq = seq,
    createdBy = createdBy,
    voidedBy = voidedBy,
    voidReason = voidReason
)

fun DomainReceipt.toEntity(): ReceiptEntity = ReceiptEntity(
    projectId = projectId,
    id = id,
    dateFrom = dateFrom,
    dateTo = dateTo,
    amount = amount,
    description = description,
    active = active,
    createdAt = createdAt,
    updatedAt = updatedAt,
    voidedAt = voidedAt,
    receivedDate = receivedDate.ifBlank { dateFrom },
    attachmentId = attachmentId,
    seq = seq,
    createdBy = createdBy,
    voidedBy = voidedBy,
    voidReason = voidReason
)

fun PayoutEntity.toDomain(): DomainPayout = DomainPayout(
    projectId = projectId,
    id = id,
    date = date,
    userId = userId,
    amount = amount,
    description = description,
    active = active,
    createdAt = createdAt,
    updatedAt = updatedAt,
    voidedAt = voidedAt,
    payerId = payerId,
    payoutMode = payoutMode,
    method = method.ifBlank { "cash" },
    checkStatus = checkStatus,
    attachmentId = attachmentId,
    edgeId = edgeId,
    seq = seq,
    createdBy = createdBy,
    voidedBy = voidedBy,
    voidReason = voidReason
)

fun DomainPayout.toEntity(): PayoutEntity = PayoutEntity(
    projectId = projectId,
    id = id,
    date = date,
    userId = userId,
    amount = amount,
    description = description,
    active = active,
    createdAt = createdAt,
    updatedAt = updatedAt,
    voidedAt = voidedAt,
    payerId = payerId,
    payoutMode = payoutMode,
    method = method.ifBlank { "cash" },
    checkStatus = checkStatus,
    attachmentId = attachmentId,
    edgeId = edgeId,
    seq = seq,
    createdBy = createdBy,
    voidedBy = voidedBy,
    voidReason = voidReason
)

fun TransferEntity.toDomain(): DomainTransfer = DomainTransfer(
    projectId = projectId,
    id = id,
    date = date,
    fromId = fromId,
    toId = toId,
    amount = amount,
    description = description,
    kind = kind,
    active = active,
    createdAt = createdAt,
    updatedAt = updatedAt,
    voidedAt = voidedAt,
    edgeId = edgeId,
    seq = seq,
    createdBy = createdBy,
    voidedBy = voidedBy,
    voidReason = voidReason
)

fun DomainTransfer.toEntity(): TransferEntity = TransferEntity(
    projectId = projectId,
    id = id,
    date = date,
    fromId = fromId,
    toId = toId,
    amount = amount,
    description = description,
    kind = kind,
    active = active,
    createdAt = createdAt,
    updatedAt = updatedAt,
    voidedAt = voidedAt,
    edgeId = edgeId,
    seq = seq,
    createdBy = createdBy,
    voidedBy = voidedBy,
    voidReason = voidReason
)

fun AdjustmentEntity.toDomain(): DomainAdjustment = DomainAdjustment(
    projectId = projectId,
    id = id,
    date = date,
    userId = userId,
    kind = kind,
    amount = amount,
    description = description,
    active = active,
    createdAt = createdAt,
    updatedAt = updatedAt,
    voidedAt = voidedAt,
    edgeId = edgeId,
    seq = seq,
    createdBy = createdBy,
    voidedBy = voidedBy,
    voidReason = voidReason
)

fun DomainAdjustment.toEntity(): AdjustmentEntity = AdjustmentEntity(
    projectId = projectId,
    id = id,
    date = date,
    userId = userId,
    kind = kind,
    amount = amount,
    description = description,
    active = active,
    createdAt = createdAt,
    updatedAt = updatedAt,
    voidedAt = voidedAt,
    edgeId = edgeId,
    seq = seq,
    createdBy = createdBy,
    voidedBy = voidedBy,
    voidReason = voidReason
)

fun AuditLogEntity.toDomain(): DomainAuditEntry = DomainAuditEntry(
    id = id,
    projectId = projectId,
    entity = entity,
    entityId = entityId,
    action = action,
    beforeJson = beforeJson,
    afterJson = afterJson,
    at = at,
    kind = kind,
    opId = opId,
    actorId = actorId,
    actorName = actorName,
    summaryJson = summaryJson,
    undoable = undoable,
    revertedBy = revertedBy,
    inverseJson = inverseJson
)

fun DomainAuditEntry.toEntity(): AuditLogEntity = AuditLogEntity(
    id = id,
    projectId = projectId,
    entity = entity,
    entityId = entityId,
    action = action,
    beforeJson = beforeJson,
    afterJson = afterJson,
    at = at,
    kind = kind,
    opId = opId,
    actorId = actorId,
    actorName = actorName,
    summaryJson = summaryJson,
    undoable = undoable,
    revertedBy = revertedBy,
    inverseJson = inverseJson
)

fun AttachmentEntity.toDomain(): DomainAttachment = DomainAttachment(
    id = id,
    projectId = projectId,
    ownerType = ownerType,
    ownerId = ownerId,
    relativePath = relativePath,
    sha256 = sha256,
    mime = mime,
    size = size,
    createdAt = createdAt,
    width = width,
    height = height
)

fun DomainAttachment.toEntity(): AttachmentEntity = AttachmentEntity(
    id = id,
    projectId = projectId,
    ownerType = ownerType,
    ownerId = ownerId,
    relativePath = relativePath,
    sha256 = sha256,
    mime = mime,
    size = size,
    createdAt = createdAt,
    width = width,
    height = height
)

fun PeriodEntity.toDomain(): DomainPeriod = DomainPeriod(
    id = id,
    projectId = projectId,
    rangeFrom = rangeFrom,
    rangeTo = rangeTo,
    status = status,
    paramsSnapshot = paramsSnapshotJson?.takeIf { it.isNotBlank() }?.let {
        runCatching { entityJson.decodeFromString<ParamsSnapshot>(it) }.getOrNull()
    },
    settledAt = settledAt,
    lockedAt = lockedAt,
    lockedBy = lockedBy,
    seq = seq,
    createdAt = createdAt,
    updatedAt = updatedAt,
    createdBy = createdBy
)

fun DomainPeriod.toEntity(): PeriodEntity = PeriodEntity(
    projectId = projectId,
    id = id,
    rangeFrom = rangeFrom,
    rangeTo = rangeTo,
    status = status,
    paramsSnapshotJson = paramsSnapshot?.let { entityJson.encodeToString(it) },
    settledAt = settledAt,
    lockedAt = lockedAt,
    lockedBy = lockedBy,
    seq = seq,
    createdAt = createdAt,
    updatedAt = updatedAt,
    createdBy = createdBy
)

fun SettlementPlanEntity.toDomain(): DomainSettlementPlan = DomainSettlementPlan(
    id = id,
    projectId = projectId,
    periodId = periodId,
    method = method,
    paramsSnapshot = runCatching {
        entityJson.decodeFromString<ParamsSnapshot>(paramsSnapshotJson)
    }.getOrElse { ParamsSnapshot() },
    basisFingerprint = basisFingerprint,
    edges = runCatching {
        entityJson.decodeFromString<List<DomainSettlementEdge>>(edgesJson)
    }.getOrElse { emptyList() },
    supersededBy = supersededBy,
    seq = seq,
    createdAt = createdAt,
    updatedAt = updatedAt,
    createdBy = createdBy
)

fun DomainSettlementPlan.toEntity(): SettlementPlanEntity = SettlementPlanEntity(
    projectId = projectId,
    id = id,
    periodId = periodId,
    method = method,
    paramsSnapshotJson = entityJson.encodeToString(paramsSnapshot),
    basisFingerprint = basisFingerprint,
    edgesJson = entityJson.encodeToString(edges),
    supersededBy = supersededBy,
    seq = seq,
    createdAt = createdAt,
    updatedAt = updatedAt,
    createdBy = createdBy
)
