package com.workshop.ledger.ui

import com.workshop.ledger.data.StayarRepository
import com.workshop.ledger.domain.DomainExporters
import com.workshop.ledger.domain.DomainPeriod
import com.workshop.ledger.domain.DomainSettlementPlan
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.StayarDerived
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.domain.StayarHealthAndSettlement
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class StayarPhase5Ops(
    private val repo: StayarRepository,
    private val scope: CoroutineScope,
    private val activeAggregateProvider: () -> ProjectAggregate?,
    private val checkUnlockedOrWarn: () -> Boolean,
    private val switchObservedProject: (String) -> Unit,
    private val onSaveStatus: (SaveStatus) -> Unit,
    private val playTickFeedback: (Long) -> Unit,
    private val playErrorFeedback: () -> Unit,
    private val playChimeFeedback: () -> Unit,
    private val showToast: (String, Boolean, String?) -> Unit
) {

    fun commitSettlementWizard(
        profitBasis: String,
        rangeFrom: String,
        rangeTo: String,
        negChoices: Map<String, String>,
        previewR: StayarEngine.ComputeResult,
        lockPeriod: Boolean,
        onCommitted: () -> Unit
    ) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return

        val f = rangeFrom.trim()
        val t = rangeTo.trim()
        if (f.isNotEmpty() && !JalaliCalendar.isValidGregIso(f)) {
            playErrorFeedback()
            showToast("تاریخ شروع بازه نامعتبر است", true, null)
            return
        }
        if (t.isNotEmpty() && !JalaliCalendar.isValidGregIso(t)) {
            playErrorFeedback()
            showToast("تاریخ پایان بازه نامعتبر است", true, null)
            return
        }
        if (f.isNotEmpty() && t.isNotEmpty() && f > t) {
            playErrorFeedback()
            showToast(DomainStrings.V_DATE_ORDER, true, null)
            return
        }

        val todayIso = JalaliCalendar.todayGregIso()
        val topPeerMaster = previewR.masters
            .filter { it.finalBalance > 0L }
            .maxByOrNull { it.finalBalance }

        val settleAdjustments = ArrayList<StayarRepository.SettlementActionSettle>()
        val peerTransfers = ArrayList<StayarRepository.SettlementActionPeer>()

        for (nm in previewR.negativeMasters) {
            val choice = negChoices[nm.user.id] ?: "none"
            val absAmt = -nm.finalBalance
            if (absAmt <= 0L) continue
            when (choice) {
                "fund" -> {
                    settleAdjustments.add(
                        StayarRepository.SettlementActionSettle(
                            userId = nm.user.id,
                            amount = absAmt,
                            date = todayIso
                        )
                    )
                }
                "peer" -> {
                    if (topPeerMaster == null || topPeerMaster.user.id == nm.user.id) {
                        playErrorFeedback()
                        showToast(DomainStrings.ERR_NO_PEER, true, null)
                        return
                    }
                    peerTransfers.add(
                        StayarRepository.SettlementActionPeer(
                            fromId = nm.user.id,
                            toId = topPeerMaster.user.id,
                            amount = absAmt,
                            date = todayIso
                        )
                    )
                }
            }
        }

        scope.launch {
            playTickFeedback(14L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.commitSettlementWizard(
                        projectId = agg.project.id,
                        profitBasis = profitBasis,
                        rangeFrom = f,
                        rangeTo = t,
                        settleAdjustments = settleAdjustments,
                        peerTransfers = peerTransfers,
                        lockPeriod = lockPeriod
                    )
                }
            }
            result.onSuccess {
                onSaveStatus(SaveStatus.SAVED)
                playChimeFeedback()
                showToast("تسویه دوره مالی با موفقیت در یک تراکنش ثبت شد", false, null)
                onCommitted()
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت تسویه دوره", true, null)
            }
        }
    }

    fun createOrUpdatePeriod(
        id: String?,
        rangeFrom: String,
        rangeTo: String,
        onDone: (DomainPeriod) -> Unit = {}
    ) {
        val agg = activeAggregateProvider() ?: return
        scope.launch {
            playTickFeedback(10L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.createOrUpdatePeriod(agg.project.id, id, rangeFrom, rangeTo)
                }
            }
            result.onSuccess { period ->
                onSaveStatus(SaveStatus.SAVED)
                showToast("دوره مالی ثبت شد", false, null)
                onDone(period)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت دوره مالی", true, null)
            }
        }
    }

    fun createSettlementPlan(
        periodId: String,
        method: String,
        onCreated: (StayarHealthAndSettlement.PlannedSettlement) -> Unit = {}
    ) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.createSettlementPlan(agg.project.id, periodId, method)
                }
            }
            result.onSuccess { planned ->
                onSaveStatus(SaveStatus.SAVED)
                playChimeFeedback()
                showToast("برنامه تسویه دوره آماده شد", false, null)
                onCreated(planned)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ساخت برنامه تسویه", true, null)
            }
        }
    }

    fun toggleSettlementEdge(
        planId: String,
        edgeId: String,
        settled: Boolean,
        onUpdated: (DomainSettlementPlan) -> Unit = {}
    ) {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.toggleSettlementEdge(agg.project.id, planId, edgeId, settled)
                }
            }
            result.onSuccess { updated ->
                onSaveStatus(SaveStatus.SAVED)
                if (settled) playChimeFeedback()
                showToast(
                    if (settled) "پرداخت ردیف تسویه ثبت شد" else "ردیف تسویه به حالت باز برگشت",
                    false,
                    null
                )
                onUpdated(updated)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در به‌روزرسانی ردیف تسویه", true, null)
            }
        }
    }

    fun lockPeriod(periodId: String, confirmationText: String, onLocked: () -> Unit = {}) {
        val agg = activeAggregateProvider() ?: return
        scope.launch {
            playTickFeedback(14L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.lockPeriod(agg.project.id, periodId, confirmationText)
                }
            }
            result.onSuccess {
                onSaveStatus(SaveStatus.SAVED)
                playChimeFeedback()
                showToast("دوره با موفقیت قفل شد و اسنپ‌شات ایمنی ثبت گردید", false, null)
                onLocked()
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در قفل کردن دوره", true, null)
            }
        }
    }

    fun unlockPeriod(periodId: String, confirmationText: String, onUnlocked: () -> Unit = {}) {
        val agg = activeAggregateProvider() ?: return
        scope.launch {
            playTickFeedback(14L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.unlockPeriod(agg.project.id, periodId, confirmationText)
                }
            }
            result.onSuccess {
                onSaveStatus(SaveStatus.SAVED)
                showToast("قفل دوره باز شد و اسنپ‌شات ایمنی ثبت گردید", false, null)
                onUnlocked()
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در باز کردن دوره", true, null)
            }
        }
    }

    suspend fun buildPreviewCsvBytes(
        previewAgg: ProjectAggregate,
        previewR: StayarEngine.ComputeResult
    ): Pair<String, ByteArray> = withContext(Dispatchers.IO) {
        val csv = DomainExporters.buildFinancialReportCsv(previewAgg, previewR)
        repo.recordExportTimestamp()
        "stayar-financial-${previewAgg.project.id}.csv" to csv.toByteArray(Charsets.UTF_8)
    }

    fun cleanOrphansInProject() {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.cleanOrphansInProject(agg.project.id)
                }
            }
            result.onSuccess { cleaned ->
                onSaveStatus(SaveStatus.SAVED)
                playChimeFeedback()
                showToast(
                    "پاکسازی رکوردهای یتیم با موفقیت انجام شد (${ExactMath.toFaDigits(cleaned)} مورد)",
                    false,
                    null
                )
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در پاکسازی رکوردهای یتیم", true, null)
            }
        }
    }

    fun applyHealthCleanup(issueKeys: List<String>, h13Mode: String = "void") {
        val agg = activeAggregateProvider() ?: return
        if (!checkUnlockedOrWarn()) return
        if (issueKeys.isEmpty()) return
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.applyHealthCleanup(agg.project.id, issueKeys, h13Mode)
                }
            }
            result.onSuccess { res ->
                onSaveStatus(SaveStatus.SAVED)
                playChimeFeedback()
                val msg = if (res.skipped.isEmpty()) {
                    "اصلاح خودکار انجام شد (${ExactMath.toFaDigits(res.appliedCount)} مورد)"
                } else {
                    "${ExactMath.toFaDigits(res.appliedCount)} مورد اصلاح شد؛ ${ExactMath.toFaDigits(res.skipped.size)} مورد نیازمند ویرایش دستی یا قفل‌شده"
                }
                showToast(msg, false, null)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در پاکسازی سلامت داده", true, null)
            }
        }
    }

    fun createProject(mode: String, name: String? = null, onCreated: () -> Unit = {}) {
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.createNewProject(mode = mode, name = name)
                }
            }
            result.onSuccess { created ->
                onSaveStatus(SaveStatus.SAVED)
                switchObservedProject(created.id)
                playChimeFeedback()
                val msg = when (mode) {
                    "sample" -> "پروژه نمونه با داده‌های واقعی ساخته شد"
                    "sandbox" -> "محیط تمرینی (آزمایشگاه امن) فعال شد"
                    else -> "پروژه جدید با اوستای اصلی و ۵ دسته پیش‌فرض ساخته شد"
                }
                showToast(msg, false, null)
                onCreated()
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ساخت پروژه جدید", true, null)
            }
        }
    }

    fun renameProjectById(projectId: String, newName: String, onRenamed: () -> Unit = {}) {
        val clean = newName.trim().take(80)
        if (clean.isEmpty()) {
            playErrorFeedback()
            showToast("نام پروژه نمی‌تواند خالی باشد", true, null)
            return
        }
        scope.launch {
            playTickFeedback(8L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.updateProjectConfig(projectId) { it.copy(name = clean) }
                }
            }
            result.onSuccess {
                onSaveStatus(SaveStatus.SAVED)
                showToast("نام پروژه تغییر یافت", false, null)
                onRenamed()
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در تغییر نام پروژه", true, null)
            }
        }
    }

    fun updateProjectMetadata(
        projectId: String,
        name: String,
        employer: String?,
        status: String,
        colorKey: Int,
        baseHalfHours: Int,
        onDone: () -> Unit = {}
    ) {
        val clean = name.trim().take(80)
        if (clean.isEmpty()) {
            playErrorFeedback()
            showToast(DomainStrings.V_REQUIRED, true, null)
            return
        }
        val cleanStatus = if (status == "archived") "archived" else "active"
        val cleanBase = baseHalfHours.coerceIn(8, 24)
        val cleanColor = colorKey.coerceIn(0, 7)
        scope.launch {
            playTickFeedback(10L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.updateProjectConfig(projectId) {
                        it.copy(
                            name = clean,
                            employer = employer?.trim()?.take(80)?.takeIf { e -> e.isNotEmpty() },
                            status = cleanStatus,
                            colorKey = cleanColor,
                            baseHalfHours = cleanBase
                        )
                    }
                }
            }
            result.onSuccess {
                onSaveStatus(SaveStatus.SAVED)
                showToast("مشخصات پروژه ذخیره شد", false, null)
                onDone()
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ذخیره مشخصات پروژه", true, null)
            }
        }
    }

    fun cloneProjectStructure(sourceProjectId: String, newName: String) {
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.cloneProjectStructure(sourceProjectId, newName)
                }
            }
            result.onSuccess { cloned ->
                onSaveStatus(SaveStatus.SAVED)
                switchObservedProject(cloned.id)
                playChimeFeedback()
                showToast("ساختار اوستاها، شاگردان و دسته‌ها در پروژه جدید تکثیر شد", false, null)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در تکثیر ساختار پروژه", true, null)
            }
        }
    }

    fun graduateSandbox(sandboxProjectId: String, realName: String) {
        scope.launch {
            playTickFeedback(12L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.graduateSandboxToRealProject(sandboxProjectId, realName)
                }
            }
            result.onSuccess {
                onSaveStatus(SaveStatus.SAVED)
                playChimeFeedback()
                showToast("پروژه آزمایشی به پروژه واقعی تبدیل شد", false, null)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در تبدیل پروژه آزمایشی", true, null)
            }
        }
    }

    fun deleteProjectById(projectId: String, projectName: String) {
        scope.launch {
            playTickFeedback(14L)
            onSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repo.deleteProjectById(projectId)
                }
            }
            result.onSuccess { nextActiveId ->
                onSaveStatus(SaveStatus.SAVED)
                switchObservedProject(nextActiveId)
                showToast("پروژه «$projectName» حذف شد", false, null)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در حذف پروژه", true, null)
            }
        }
    }

    suspend fun buildMultiProjectSummary(): StayarDerived.MultiProjectSummary {
        val activeAggs = withContext(Dispatchers.IO) {
            repo.getAllProjectAggregates()
                .filter { !it.project.isSandbox && it.project.deletedAt == null && it.project.status != "archived" }
        }
        return withContext(Dispatchers.Default) {
            val results = activeAggs.map { agg ->
                agg.project to StayarEngine.compute(agg)
            }
            StayarDerived.aggregateProjects(results)
        }
    }
}
