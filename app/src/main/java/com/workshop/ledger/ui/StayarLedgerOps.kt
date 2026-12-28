package com.workshop.ledger.ui

import android.net.Uri
import com.workshop.ledger.data.StayarRepository
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class StayarLedgerOps(
    private val repo: StayarRepository,
    private val scope: CoroutineScope,
    private val activeAggregateProvider: () -> ProjectAggregate?,
    private val checkUnlockedOrWarn: () -> Boolean,
    private val onSaveStatus: (SaveStatus) -> Unit,
    private val playTickFeedback: (Long) -> Unit,
    private val playErrorFeedback: () -> Unit,
    private val playChimeFeedback: () -> Unit,
    private val showToast: (String, Boolean, String?) -> Unit
) {

    fun settleNegativeMasterToFund(userId: String, amount: Long) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        if (amount <= 0L) return
        scope.launch {
            playTickFeedback(15L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    repo.upsertAdjustment(
                        projectId = agg.project.id,
                        id = null,
                        date = JalaliCalendar.todayGregIso(),
                        userId = userId,
                        kind = "settle",
                        amount = amount,
                        description = "تسویه نقدی مانده منفی",
                        active = true
                    )
                }
            }.onSuccess { (_, auditId) ->
                onSaveStatus(SaveStatus.SAVED)
                playChimeFeedback()
                showToast("پرداخت تسویه نقدی به صندوق ثبت شد", false, auditId)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت تسویه", true, null)
            }
        }
    }

    fun upsertExpense(
        id: String?,
        date: String,
        description: String,
        categoryId: String?,
        payerId: String,
        amountRaw: String,
        active: Boolean,
        attachmentUri: Uri?,
        onSaved: () -> Unit,
        onSavedWithId: ((String) -> Unit)? = null
    ) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    val (eid, auditId) = repo.upsertExpense(
                        projectId = agg.project.id,
                        id = id,
                        date = date,
                        description = description,
                        categoryId = categoryId,
                        payerId = payerId,
                        amountRaw = amountRaw,
                        active = active
                    )
                    if (attachmentUri != null && agg.project.enableAttachments) {
                        val att = repo.saveAttachmentFromUri(agg.project.id, "expense", eid, attachmentUri)
                        repo.upsertExpense(
                            projectId = agg.project.id,
                            id = eid,
                            date = date,
                            description = description,
                            categoryId = categoryId,
                            payerId = payerId,
                            amountRaw = amountRaw,
                            active = active,
                            attachmentId = att.id
                        )
                    }
                    eid to auditId
                }
            }.onSuccess { (eid, auditId) ->
                onSaveStatus(SaveStatus.SAVED)
                showToast(if (id != null) "ویرایش با موفقیت ذخیره شد" else "رکورد جدید ثبت شد", false, auditId)
                onSaved()
                onSavedWithId?.invoke(eid)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت هزینه", true, null)
            }
        }
    }

    fun upsertReceipt(
        id: String?,
        dateFrom: String,
        dateTo: String,
        amountRaw: String,
        description: String,
        active: Boolean,
        attachmentUri: Uri?,
        onSaved: () -> Unit,
        receivedDate: String = dateFrom,
        onSavedWithId: ((String) -> Unit)? = null
    ) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    val (rid, auditId) = repo.upsertReceipt(
                        projectId = agg.project.id,
                        id = id,
                        dateFrom = dateFrom,
                        dateTo = dateTo,
                        amountRaw = amountRaw,
                        description = description,
                        active = active,
                        receivedDate = receivedDate
                    )
                    if (attachmentUri != null && agg.project.enableAttachments) {
                        val att = repo.saveAttachmentFromUri(agg.project.id, "receipt", rid, attachmentUri)
                        repo.upsertReceipt(
                            projectId = agg.project.id,
                            id = rid,
                            dateFrom = dateFrom,
                            dateTo = dateTo,
                            amountRaw = amountRaw,
                            description = description,
                            active = active,
                            receivedDate = receivedDate,
                            attachmentId = att.id
                        )
                    }
                    rid to auditId
                }
            }.onSuccess { (rid, auditId) ->
                onSaveStatus(SaveStatus.SAVED)
                showToast(if (id != null) "ویرایش با موفقیت ذخیره شد" else "رکورد جدید ثبت شد", false, auditId)
                onSaved()
                onSavedWithId?.invoke(rid)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت واریزی", true, null)
            }
        }
    }

    fun upsertPayout(
        id: String?,
        date: String,
        userId: String,
        amountRaw: String,
        description: String,
        active: Boolean,
        attachmentUri: Uri?,
        payerId: String = "shared",
        payoutMode: String = "staff",
        onSaved: () -> Unit,
        method: String = "cash",
        checkStatus: String? = null,
        onSavedWithId: ((String) -> Unit)? = null
    ) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    val (pid, auditId) = repo.upsertPayout(
                        projectId = agg.project.id,
                        id = id,
                        date = date,
                        userId = userId,
                        amountRaw = amountRaw,
                        description = description,
                        active = active,
                        payerId = payerId,
                        payoutMode = payoutMode,
                        method = method,
                        checkStatus = checkStatus
                    )
                    if (attachmentUri != null && agg.project.enableAttachments) {
                        val att = repo.saveAttachmentFromUri(agg.project.id, "payout", pid, attachmentUri)
                        repo.upsertPayout(
                            projectId = agg.project.id,
                            id = pid,
                            date = date,
                            userId = userId,
                            amountRaw = amountRaw,
                            description = description,
                            active = active,
                            payerId = payerId,
                            payoutMode = payoutMode,
                            method = method,
                            checkStatus = checkStatus,
                            attachmentId = att.id
                        )
                    }
                    pid to auditId
                }
            }.onSuccess { (pid, auditId) ->
                onSaveStatus(SaveStatus.SAVED)
                showToast(if (id != null) "ویرایش با موفقیت ذخیره شد" else "رکورد جدید ثبت شد", false, auditId)
                onSaved()
                onSavedWithId?.invoke(pid)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت پرداختی", true, null)
            }
        }
    }

    fun upsertTransfer(
        id: String?,
        date: String,
        kind: String,
        fromId: String?,
        toId: String?,
        amountRaw: String,
        description: String,
        active: Boolean,
        onSaved: () -> Unit
    ) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    repo.upsertTransfer(
                        projectId = agg.project.id,
                        id = id,
                        date = date,
                        kind = kind,
                        fromId = fromId,
                        toId = toId,
                        amountRaw = amountRaw,
                        description = description,
                        active = active
                    )
                }
            }.onSuccess { (_, auditId) ->
                onSaveStatus(SaveStatus.SAVED)
                showToast(if (id != null) "ویرایش با موفقیت ذخیره شد" else "رکورد جدید ثبت شد", false, auditId)
                onSaved()
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت انتقال", true, null)
            }
        }
    }

    fun upsertAdjustment(
        id: String?,
        date: String,
        userId: String,
        kind: String,
        amountRaw: String,
        description: String,
        active: Boolean,
        onSaved: () -> Unit
    ) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    repo.upsertAdjustment(
                        projectId = agg.project.id,
                        id = id,
                        date = date,
                        userId = userId,
                        kind = kind,
                        amountRaw = amountRaw,
                        description = description,
                        active = active
                    )
                }
            }.onSuccess { (_, auditId) ->
                onSaveStatus(SaveStatus.SAVED)
                showToast(if (id != null) "ویرایش با موفقیت ذخیره شد" else "رکورد جدید ثبت شد", false, auditId)
                onSaved()
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت تعدیل", true, null)
            }
        }
    }

    fun upsertWage(
        id: String?,
        userId: String,
        rateRaw: String,
        effectiveDate: String,
        onSaved: () -> Unit
    ) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    repo.upsertWage(
                        projectId = agg.project.id,
                        id = id,
                        userId = userId,
                        rateRaw = rateRaw,
                        effectiveDate = effectiveDate
                    )
                }
            }.onSuccess { (_, auditId) ->
                onSaveStatus(SaveStatus.SAVED)
                showToast(if (id != null) "ویرایش با موفقیت ذخیره شد" else "رکورد جدید ثبت شد", false, auditId)
                onSaved()
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت نرخ دستمزد", true, null)
            }
        }
    }

    fun upsertUser(
        id: String?,
        name: String,
        role: String,
        type: String,
        workFactor: String,
        active: Boolean,
        onSaved: () -> Unit,
        phone: String? = null,
        notes: String? = null,
        defaultWage: Long? = null
    ) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    repo.upsertUser(
                        projectId = agg.project.id,
                        id = id,
                        name = name,
                        role = role,
                        type = type,
                        workFactor = workFactor,
                        active = active,
                        phone = phone,
                        notes = notes,
                        defaultWage = defaultWage
                    )
                }
            }.onSuccess { (_, auditId) ->
                onSaveStatus(SaveStatus.SAVED)
                showToast(if (id != null) "ویرایش با موفقیت ذخیره شد" else "رکورد جدید ثبت شد", false, auditId)
                onSaved()
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت کاربر", true, null)
            }
        }
    }

    fun upsertCategory(name: String, id: String? = null, sortOrder: Int = 0, onSaved: () -> Unit) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(10L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    repo.upsertCategory(agg.project.id, id, name, sortOrder)
                }
            }.onSuccess { (_, auditId) ->
                onSaveStatus(SaveStatus.SAVED)
                showToast(if (id != null) "دسته‌بندی ویرایش شد" else "دسته‌بندی جدید اضافه شد", false, auditId)
                onSaved()
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت دسته‌بندی", true, null)
            }
        }
    }

    fun softVoidEntity(entity: String, entityId: String, successMsg: String, enableUndo: Boolean = true) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    repo.softVoidEntity(agg.project.id, entity, entityId)
                }
            }.onSuccess { auditId ->
                onSaveStatus(SaveStatus.SAVED)
                showToast(successMsg, false, if (enableUndo) auditId else null)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در حذف رکورد", true, null)
            }
        }
    }

    fun undoOrRestoreAudit(auditId: String, successMsg: String = "عملیات با موفقیت واگرد شد") {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    repo.undoOrRestoreAudit(agg.project.id, auditId)
                }
            }.onSuccess {
                onSaveStatus(SaveStatus.SAVED)
                showToast(successMsg, false, null)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در بازگردانی رکورد", true, null)
            }
        }
    }

    fun restoreVoidedEntityDirect(entity: String, entityId: String, successMsg: String = "رکورد باطل‌شده بازیابی شد") {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    repo.restoreVoidedEntityDirect(agg.project.id, entity, entityId)
                }
            }.onSuccess {
                onSaveStatus(SaveStatus.SAVED)
                showToast(successMsg, false, null)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در بازیابی رکورد", true, null)
            }
        }
    }

    fun deleteUserCascade(userId: String, userName: String) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(15L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    repo.deleteUserCascade(agg.project.id, userId)
                }
            }.onSuccess {
                onSaveStatus(SaveStatus.SAVED)
                showToast("تمام سوابق «$userName» به طور کامل حذف شد", false, null)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در حذف کامل کاربر", true, null)
            }
        }
    }
}
