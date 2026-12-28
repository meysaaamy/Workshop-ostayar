package com.workshop.ledger.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StayarDao {
    // === Reactive Flows ===
    @Query("SELECT * FROM projects ORDER BY createdAt DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    fun observeProject(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM users WHERE projectId = :pid")
    fun observeUsers(pid: String): Flow<List<UserEntity>>

    @Query("SELECT * FROM wages WHERE projectId = :pid")
    fun observeWages(pid: String): Flow<List<WageEntity>>

    @Query("SELECT * FROM attendance WHERE projectId = :pid")
    fun observeAttendance(pid: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM categories WHERE projectId = :pid ORDER BY sortOrder ASC")
    fun observeCategories(pid: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM expenses WHERE projectId = :pid ORDER BY date DESC, createdAt DESC")
    fun observeExpenses(pid: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM receipts WHERE projectId = :pid ORDER BY dateFrom DESC, createdAt DESC")
    fun observeReceipts(pid: String): Flow<List<ReceiptEntity>>

    @Query("SELECT * FROM payouts WHERE projectId = :pid ORDER BY date DESC, createdAt DESC")
    fun observePayouts(pid: String): Flow<List<PayoutEntity>>

    @Query("SELECT * FROM transfers WHERE projectId = :pid ORDER BY date DESC, createdAt DESC")
    fun observeTransfers(pid: String): Flow<List<TransferEntity>>

    @Query("SELECT * FROM adjustments WHERE projectId = :pid ORDER BY date DESC, createdAt DESC")
    fun observeAdjustments(pid: String): Flow<List<AdjustmentEntity>>

    @Query("SELECT * FROM audit_log WHERE projectId = :pid ORDER BY at DESC LIMIT 300")
    fun observeAuditLog(pid: String): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM attachments WHERE projectId = :pid")
    fun observeAttachments(pid: String): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM periods WHERE projectId = :pid ORDER BY createdAt DESC")
    fun observePeriods(pid: String): Flow<List<PeriodEntity>>

    @Query("SELECT * FROM plans WHERE projectId = :pid ORDER BY createdAt DESC")
    fun observePlans(pid: String): Flow<List<SettlementPlanEntity>>

    // === Projects ===
    @Query("SELECT id FROM projects LIMIT 1")
    suspend fun getAnyProjectId(): String?

    @Query("SELECT * FROM projects ORDER BY createdAt DESC")
    suspend fun getAllProjects(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProject(id: String): ProjectEntity?

    @Upsert
    suspend fun upsertProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProject(id: String)

    @Query("DELETE FROM projects")
    suspend fun deleteAllProjects()

    // === Users ===
    @Query("SELECT * FROM users WHERE projectId = :pid")
    suspend fun getUsers(pid: String): List<UserEntity>

    @Query("SELECT * FROM users WHERE projectId = :pid AND id = :id LIMIT 1")
    suspend fun getUser(pid: String, id: String): UserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsers(users: List<UserEntity>)

    @Query("UPDATE users SET deletedAt = :deletedAt, updatedAt = :updatedAt WHERE projectId = :pid AND id = :id")
    suspend fun softDeleteUser(pid: String, id: String, deletedAt: Long?, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM users WHERE projectId = :pid AND id = :id")
    suspend fun hardDeleteUser(pid: String, id: String)

    // === Wages ===
    @Query("SELECT * FROM wages WHERE projectId = :pid")
    suspend fun getWages(pid: String): List<WageEntity>

    @Query("SELECT * FROM wages WHERE projectId = :pid AND id = :id LIMIT 1")
    suspend fun getWage(pid: String, id: String): WageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWage(wage: WageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWages(wages: List<WageEntity>)

    @Query("UPDATE wages SET voidedAt = :voidedAt, updatedAt = :updatedAt, voidedBy = :voidedBy WHERE projectId = :pid AND id = :id")
    suspend fun setWageVoided(pid: String, id: String, voidedAt: Long?, updatedAt: Long, voidedBy: String? = null)

    @Query("DELETE FROM wages WHERE projectId = :pid AND id = :id")
    suspend fun deleteWage(pid: String, id: String)

    @Query("DELETE FROM wages WHERE projectId = :pid AND userId = :uid")
    suspend fun deleteWagesForUser(pid: String, uid: String)

    // === Attendance ===
    @Query("SELECT * FROM attendance WHERE projectId = :pid")
    suspend fun getAttendance(pid: String): List<AttendanceEntity>

    @Query("SELECT * FROM attendance WHERE projectId = :pid AND id = :id LIMIT 1")
    suspend fun getAttendanceById(pid: String, id: String): AttendanceEntity?

    @Query("SELECT * FROM attendance WHERE projectId = :pid AND date = :date AND userId = :uid AND voidedAt IS NULL ORDER BY seq DESC LIMIT 1")
    suspend fun getAttendanceEntry(pid: String, date: String, uid: String): AttendanceEntity?

    @Query("SELECT * FROM attendance WHERE projectId = :pid AND date = :date AND userId = :uid AND voidedAt IS NULL")
    suspend fun getActiveAttendanceEntries(pid: String, date: String, uid: String): List<AttendanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(entry: AttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendances(entries: List<AttendanceEntity>)

    @Query("UPDATE attendance SET voidedAt = :voidedAt, updatedAt = :updatedAt, voidedBy = :voidedBy WHERE projectId = :pid AND id = :id")
    suspend fun setAttendanceVoided(pid: String, id: String, voidedAt: Long?, updatedAt: Long, voidedBy: String? = null)

    @Query("DELETE FROM attendance WHERE projectId = :pid AND date = :date AND userId = :uid")
    suspend fun deleteAttendanceEntry(pid: String, date: String, uid: String)

    @Query("DELETE FROM attendance WHERE projectId = :pid AND userId = :uid")
    suspend fun deleteAttendanceForUser(pid: String, uid: String)

    // === Categories ===
    @Query("SELECT * FROM categories WHERE projectId = :pid ORDER BY sortOrder ASC")
    suspend fun getCategories(pid: String): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE projectId = :pid AND id = :id LIMIT 1")
    suspend fun getCategory(pid: String, id: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategories(categories: List<CategoryEntity>)

    @Query("UPDATE categories SET deletedAt = :deletedAt, updatedAt = :updatedAt WHERE projectId = :pid AND id = :id")
    suspend fun softDeleteCategory(pid: String, id: String, deletedAt: Long?, updatedAt: Long)

    @Query("DELETE FROM categories WHERE projectId = :pid AND id = :id")
    suspend fun deleteCategory(pid: String, id: String)

    // === Expenses ===
    @Query("SELECT * FROM expenses WHERE projectId = :pid ORDER BY date DESC, createdAt DESC")
    suspend fun getExpenses(pid: String): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE projectId = :pid AND id = :id LIMIT 1")
    suspend fun getExpense(pid: String, id: String): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpenses(expenses: List<ExpenseEntity>)

    @Query("UPDATE expenses SET voidedAt = :voidedAt, updatedAt = :updatedAt, voidedBy = :voidedBy WHERE projectId = :pid AND id = :id")
    suspend fun setExpenseVoided(pid: String, id: String, voidedAt: Long?, updatedAt: Long, voidedBy: String? = null)

    @Query("UPDATE expenses SET categoryId = NULL WHERE projectId = :pid AND categoryId = :catId")
    suspend fun clearExpenseCategory(pid: String, catId: String)

    @Query("UPDATE expenses SET payerId = 'shared', updatedAt = :updatedAt WHERE projectId = :pid AND payerId = :uid")
    suspend fun reassignExpensesPayerToShared(pid: String, uid: String, updatedAt: Long)

    // === Receipts ===
    @Query("SELECT * FROM receipts WHERE projectId = :pid ORDER BY dateFrom DESC, createdAt DESC")
    suspend fun getReceipts(pid: String): List<ReceiptEntity>

    @Query("SELECT * FROM receipts WHERE projectId = :pid AND id = :id LIMIT 1")
    suspend fun getReceipt(pid: String, id: String): ReceiptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReceipt(receipt: ReceiptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReceipts(receipts: List<ReceiptEntity>)

    @Query("UPDATE receipts SET voidedAt = :voidedAt, updatedAt = :updatedAt, voidedBy = :voidedBy WHERE projectId = :pid AND id = :id")
    suspend fun setReceiptVoided(pid: String, id: String, voidedAt: Long?, updatedAt: Long, voidedBy: String? = null)

    // === Payouts ===
    @Query("SELECT * FROM payouts WHERE projectId = :pid ORDER BY date DESC, createdAt DESC")
    suspend fun getPayouts(pid: String): List<PayoutEntity>

    @Query("SELECT * FROM payouts WHERE projectId = :pid AND id = :id LIMIT 1")
    suspend fun getPayout(pid: String, id: String): PayoutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayout(payout: PayoutEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayouts(payouts: List<PayoutEntity>)

    @Query("UPDATE payouts SET voidedAt = :voidedAt, updatedAt = :updatedAt, voidedBy = :voidedBy WHERE projectId = :pid AND id = :id")
    suspend fun setPayoutVoided(pid: String, id: String, voidedAt: Long?, updatedAt: Long, voidedBy: String? = null)

    @Query("DELETE FROM payouts WHERE projectId = :pid AND userId = :uid")
    suspend fun deletePayoutsForUser(pid: String, uid: String)

    @Query("UPDATE payouts SET payerId = 'shared', updatedAt = :updatedAt WHERE projectId = :pid AND payerId = :uid")
    suspend fun reassignPayoutsPayerToShared(pid: String, uid: String, updatedAt: Long)

    // === Transfers ===
    @Query("SELECT * FROM transfers WHERE projectId = :pid ORDER BY date DESC, createdAt DESC")
    suspend fun getTransfers(pid: String): List<TransferEntity>

    @Query("SELECT * FROM transfers WHERE projectId = :pid AND id = :id LIMIT 1")
    suspend fun getTransfer(pid: String, id: String): TransferEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransfer(transfer: TransferEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransfers(transfers: List<TransferEntity>)

    @Query("UPDATE transfers SET voidedAt = :voidedAt, updatedAt = :updatedAt, voidedBy = :voidedBy WHERE projectId = :pid AND id = :id")
    suspend fun setTransferVoided(pid: String, id: String, voidedAt: Long?, updatedAt: Long, voidedBy: String? = null)

    @Query("DELETE FROM transfers WHERE projectId = :pid AND (fromId = :uid OR toId = :uid)")
    suspend fun deleteTransfersForUser(pid: String, uid: String)

    // === Adjustments ===
    @Query("SELECT * FROM adjustments WHERE projectId = :pid ORDER BY date DESC, createdAt DESC")
    suspend fun getAdjustments(pid: String): List<AdjustmentEntity>

    @Query("SELECT * FROM adjustments WHERE projectId = :pid AND id = :id LIMIT 1")
    suspend fun getAdjustment(pid: String, id: String): AdjustmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdjustment(adjustment: AdjustmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdjustments(adjustments: List<AdjustmentEntity>)

    @Query("UPDATE adjustments SET voidedAt = :voidedAt, updatedAt = :updatedAt, voidedBy = :voidedBy WHERE projectId = :pid AND id = :id")
    suspend fun setAdjustmentVoided(pid: String, id: String, voidedAt: Long?, updatedAt: Long, voidedBy: String? = null)

    @Query("DELETE FROM adjustments WHERE projectId = :pid AND userId = :uid")
    suspend fun deleteAdjustmentsForUser(pid: String, uid: String)

    // === Audit Log ===
    @Query("SELECT * FROM audit_log WHERE projectId = :pid ORDER BY at DESC LIMIT 300")
    suspend fun getAuditLog(pid: String): List<AuditLogEntity>

    @Query("SELECT * FROM audit_log WHERE projectId = :pid AND id = :id LIMIT 1")
    suspend fun getAuditEntry(pid: String, id: String): AuditLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(entry: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLogs(entries: List<AuditLogEntity>)

    @Query("UPDATE audit_log SET revertedBy = :revertedBy WHERE projectId = :pid AND id = :id")
    suspend fun markAuditReverted(pid: String, id: String, revertedBy: String)

    // === Attachments ===
    @Query("SELECT * FROM attachments WHERE projectId = :pid")
    suspend fun getAttachments(pid: String): List<AttachmentEntity>

    @Query("SELECT * FROM attachments WHERE projectId = :pid AND id = :id LIMIT 1")
    suspend fun getAttachment(pid: String, id: String): AttachmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttachment(attachment: AttachmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttachments(attachments: List<AttachmentEntity>)

    @Query("DELETE FROM attachments WHERE projectId = :pid AND id = :id")
    suspend fun deleteAttachment(pid: String, id: String)

    // === Periods ===
    @Query("SELECT * FROM periods WHERE projectId = :pid ORDER BY createdAt DESC")
    suspend fun getPeriods(pid: String): List<PeriodEntity>

    @Query("SELECT * FROM periods WHERE projectId = :pid AND id = :id LIMIT 1")
    suspend fun getPeriod(pid: String, id: String): PeriodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeriod(period: PeriodEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeriods(periods: List<PeriodEntity>)

    @Query("DELETE FROM periods WHERE projectId = :pid AND id = :id")
    suspend fun deletePeriod(pid: String, id: String)

    // === Settlement Plans ===
    @Query("SELECT * FROM plans WHERE projectId = :pid ORDER BY createdAt DESC")
    suspend fun getPlans(pid: String): List<SettlementPlanEntity>

    @Query("SELECT * FROM plans WHERE projectId = :pid AND id = :id LIMIT 1")
    suspend fun getPlan(pid: String, id: String): SettlementPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: SettlementPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlans(plans: List<SettlementPlanEntity>)

    @Query("UPDATE plans SET supersededBy = :supersededBy, updatedAt = :updatedAt WHERE projectId = :pid AND periodId = :periodId AND supersededBy IS NULL AND id != :keepPlanId")
    suspend fun markOlderPlansSuperseded(pid: String, periodId: String, keepPlanId: String, supersededBy: String, updatedAt: Long)

    @Transaction
    suspend fun loadAllProjectChildren(pid: String): ProjectChildrenSnapshot = ProjectChildrenSnapshot(
        users = getUsers(pid),
        wages = getWages(pid),
        attendance = getAttendance(pid),
        categories = getCategories(pid),
        expenses = getExpenses(pid),
        receipts = getReceipts(pid),
        payouts = getPayouts(pid),
        transfers = getTransfers(pid),
        adjustments = getAdjustments(pid),
        auditLog = getAuditLog(pid),
        attachments = getAttachments(pid),
        periods = getPeriods(pid),
        plans = getPlans(pid)
    )
}

data class ProjectChildrenSnapshot(
    val users: List<UserEntity>,
    val wages: List<WageEntity>,
    val attendance: List<AttendanceEntity>,
    val categories: List<CategoryEntity>,
    val expenses: List<ExpenseEntity>,
    val receipts: List<ReceiptEntity>,
    val payouts: List<PayoutEntity>,
    val transfers: List<TransferEntity>,
    val adjustments: List<AdjustmentEntity>,
    val auditLog: List<AuditLogEntity>,
    val attachments: List<AttachmentEntity>,
    val periods: List<PeriodEntity> = emptyList(),
    val plans: List<SettlementPlanEntity> = emptyList()
)
