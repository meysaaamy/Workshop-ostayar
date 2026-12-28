package com.workshop.ledger.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.workshop.ledger.domain.AppPrefs
import com.workshop.ledger.domain.DateRangeFilter
import com.workshop.ledger.domain.DomainAdjustment
import com.workshop.ledger.domain.DomainAttachment
import com.workshop.ledger.domain.DomainAttendance
import com.workshop.ledger.domain.DomainAuditEntry
import com.workshop.ledger.domain.DomainCategory
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainExpense
import com.workshop.ledger.domain.DomainHoliday
import com.workshop.ledger.domain.DomainOperator
import com.workshop.ledger.domain.DomainPayout
import com.workshop.ledger.domain.DomainPeriod
import com.workshop.ledger.domain.DomainProject
import com.workshop.ledger.domain.DomainReceipt
import com.workshop.ledger.domain.DomainSettlementEdge
import com.workshop.ledger.domain.DomainSettlementPlan
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.DomainTransfer
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.DomainWage
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.Rational
import com.workshop.ledger.domain.StayarDomainHelpers
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.domain.StayarHealthAndSettlement
import com.workshop.ledger.domain.TourState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicLong

/**
 * Single source-of-truth repository orchestrating Room v5 (14 tables), DataStore prefs,
 * disk attachments, file-based backup snapshots, periods/settlement plans, and atomic financial transactions.
 * STRICT: Zero Float/Double in any financial path; zero financial logging in Logcat.
 */
class StayarRepository(
    private val context: Context,
    private val db: StayarDatabase = StayarDatabase.getInstance(context),
    private val prefsStore: AppPrefsStore = AppPrefsStore.getInstance(context),
    private val attachmentStorage: AttachmentStorage = AttachmentStorage(context),
    private val snapshotStore: BackupSnapshotStore = BackupSnapshotStore(context)
) {
    private val dao = db.dao()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val configMutex = Mutex()
    private val monotonicSeq = AtomicLong(System.currentTimeMillis() * 100L)

    val prefsFlow: Flow<AppPrefs> = prefsStore.prefsFlow

    private fun nextSeq(prevSeq: Long = 0L): Long =
        monotonicSeq.updateAndGet { cur -> maxOf(cur + 1L, prevSeq + 1L) }

    fun observeProjects(): Flow<List<DomainProject>> =
        dao.observeAllProjects()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)

    // Reads all 14 tables inside one SQLite transaction on table invalidation so cross-table
    // snapshots are atomic (no torn reads) and unchanged snapshots are suppressed.
    // map (not mapLatest) before conflate prevents load starvation during rapid write bursts.
    fun observeProjectAggregate(projectId: String): Flow<ProjectAggregate?> =
        db.invalidationTracker.createFlow(*AGGREGATE_TABLES, emitInitialState = true)
            .map { db.withTransaction { getProjectAggregate(projectId) } }
            .conflate()
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)

    // === Bootstrap & Legacy Prefs Drain ===

    suspend fun drainMigratedLegacyPrefsIfPresent() {
        val pending = StayarDatabase.takePendingLegacyPrefs() ?: return
        prefsStore.importLegacyJsonPrefs(pending)
    }

    suspend fun ensureBootstrapped() {
        drainMigratedLegacyPrefsIfPresent()
        if (dao.getAnyProjectId() != null) return
        val sample = StayarEngine.buildSampleProjectAggregate(projectId = "prj_sample")
        db.withTransaction {
            if (dao.getAnyProjectId() != null) return@withTransaction
            insertProjectAggregateTx(sample)
        }
        prefsStore.setActiveProjectId(sample.project.id)
    }

    private suspend fun insertProjectAggregateTx(agg: ProjectAggregate) {
        val pid = agg.project.id
        dao.upsertProject(agg.project.toEntity())
        if (agg.users.isNotEmpty()) dao.upsertUsers(agg.users.map { it.copy(projectId = pid).toEntity() })
        if (agg.categories.isNotEmpty()) dao.upsertCategories(agg.categories.map { it.copy(projectId = pid).toEntity() })
        if (agg.wages.isNotEmpty()) dao.upsertWages(agg.wages.map { it.copy(projectId = pid).toEntity() })
        if (agg.attendance.isNotEmpty()) dao.upsertAttendances(agg.attendance.map { it.copy(projectId = pid).toEntity() })
        if (agg.expenses.isNotEmpty()) dao.upsertExpenses(agg.expenses.map { it.copy(projectId = pid).toEntity() })
        if (agg.receipts.isNotEmpty()) dao.upsertReceipts(agg.receipts.map { it.copy(projectId = pid).toEntity() })
        if (agg.payouts.isNotEmpty()) dao.upsertPayouts(agg.payouts.map { it.copy(projectId = pid).toEntity() })
        if (agg.transfers.isNotEmpty()) dao.upsertTransfers(agg.transfers.map { it.copy(projectId = pid).toEntity() })
        if (agg.adjustments.isNotEmpty()) dao.upsertAdjustments(agg.adjustments.map { it.copy(projectId = pid).toEntity() })
        if (agg.auditLog.isNotEmpty()) dao.insertAuditLogs(agg.auditLog.map { it.copy(projectId = pid).toEntity() })
        if (agg.attachments.isNotEmpty()) dao.upsertAttachments(agg.attachments.map { it.copy(projectId = pid).toEntity() })
        if (agg.periods.isNotEmpty()) dao.upsertPeriods(agg.periods.map { it.copy(projectId = pid).toEntity() })
        if (agg.plans.isNotEmpty()) dao.upsertPlans(agg.plans.map { it.copy(projectId = pid).toEntity() })
    }

    // === Preferences & Security ===

    suspend fun getAppPrefs(): AppPrefs {
        drainMigratedLegacyPrefsIfPresent()
        return prefsStore.getPrefs()
    }

    private suspend fun activeOperator(): Pair<String, String> {
        val p = prefsStore.getPrefs()
        val op = p.operators.find { it.id == p.lastOperatorId } ?: p.operators.firstOrNull()
        return (op?.id ?: "op_1") to (op?.name ?: "شریک ۱")
    }

    suspend fun setActiveProjectId(projectId: String) = prefsStore.setActiveProjectId(projectId)

    suspend fun compareAndSetActiveProjectId(expected: String, next: String): Boolean =
        prefsStore.compareAndSetActiveProjectId(expected, next)
    suspend fun setTheme(theme: String) = prefsStore.setTheme(theme)
    suspend fun setSunMode(mode: String) = prefsStore.setSunMode(mode)
    suspend fun setOledMode(enabled: Boolean) = prefsStore.setOledMode(enabled)
    suspend fun setTextScalePct(pct: Int) = prefsStore.setTextScalePct(pct)
    suspend fun setGloveMode(enabled: Boolean) = prefsStore.setGloveMode(enabled)
    suspend fun setReduceMotionOverride(override: Boolean?) = prefsStore.setReduceMotionOverride(override)
    suspend fun setDensity(density: String) = prefsStore.setDensity(density)
    suspend fun setSoundVolume(vol: Int) = prefsStore.setSoundVolume(vol)
    suspend fun setConfidential(enabled: Boolean) = prefsStore.setConfidential(enabled)
    suspend fun setSoundEnabled(enabled: Boolean) = prefsStore.setSoundEnabled(enabled)
    suspend fun setVibrateEnabled(enabled: Boolean) = prefsStore.setVibrateEnabled(enabled)
    suspend fun setOnboardingState(completed: Boolean, chapter: Int) = prefsStore.setOnboardingState(completed, chapter)
    suspend fun setPreTourIntroSeen(seen: Boolean) = prefsStore.setPreTourIntroSeen(seen)
    suspend fun setTourState(state: TourState) = prefsStore.setTourState(state)
    suspend fun updateTourState(transform: (TourState) -> TourState): TourState = prefsStore.updateTourState(transform)
    suspend fun markTipSeen(tipId: String) = prefsStore.markTipSeen(tipId)
    suspend fun setOperators(operators: List<DomainOperator>, activeOperatorId: String? = null) =
        prefsStore.setOperators(operators, activeOperatorId)
    suspend fun setLastOperatorId(operatorId: String) = prefsStore.setLastOperatorId(operatorId)
    suspend fun setCustomHolidays(holidays: List<DomainHoliday>) = prefsStore.setCustomHolidays(holidays)
    suspend fun setAttendanceViewMode(mode: String) = prefsStore.setAttendanceViewMode(mode)
    suspend fun setRailExpanded(expanded: Boolean) = prefsStore.setRailExpanded(expanded)
    suspend fun setActiveNavId(navId: String) = prefsStore.setActiveNavId(navId)
    suspend fun setCalcDefaults(baseHalfHours: Int, overtimeFactor: String, absentPenalty: String, profitBasis: String) =
        prefsStore.setCalcDefaults(baseHalfHours, overtimeFactor, absentPenalty, profitBasis)
    suspend fun setPinnedMetricIds(ids: List<String>) = prefsStore.setPinnedMetricIds(ids)
    suspend fun setProjectPlannedWorkDays(projectId: String, days: Int?) =
        prefsStore.setProjectPlannedWorkDays(projectId, days)
    suspend fun setAutoBackupIntervalMin(minutes: Int) = prefsStore.setAutoBackupIntervalMin(minutes)
    suspend fun setNagUntil(timestamp: Long?) = prefsStore.setNagUntil(timestamp)
    suspend fun setPin(pin: String): AppPrefsStore.PinSetResult? = prefsStore.setPin(pin)
    suspend fun clearPin() = prefsStore.clearPin()
    suspend fun verifyPin(pin: String): Boolean = prefsStore.verifyPin(pin)
    suspend fun verifyPinWithLockout(pin: String, nowMillis: Long = System.currentTimeMillis()): AppPrefsStore.PinVerifyResult =
        prefsStore.verifyPinWithLockout(pin, nowMillis)
    suspend fun resetPinWithRecoveryCode(recoveryCode: String, newPin: String): Boolean =
        prefsStore.resetPinWithRecoveryCode(recoveryCode, newPin)
    suspend fun setBiometricEnabled(enabled: Boolean) = prefsStore.setBiometricEnabled(enabled)
    suspend fun setPinAutoLockMinutes(minutes: Int) = prefsStore.setPinAutoLockMinutes(minutes)
    suspend fun setSafBackupConfig(treeUri: String?, cadence: String) = prefsStore.setSafBackupConfig(treeUri, cadence)
    suspend fun recordSafBackupResult(atMillis: Long, errorMsg: String?) = prefsStore.recordSafBackupResult(atMillis, errorMsg)
    suspend fun recordExportTimestamp() = prefsStore.setLastBackupAt(System.currentTimeMillis())

    // === Queries ===

    suspend fun listProjects(): List<DomainProject> {
        ensureBootstrapped()
        return dao.getAllProjects().map { it.toDomain() }
    }

    suspend fun getProjectAggregate(projectId: String): ProjectAggregate? {
        val p = dao.getProject(projectId) ?: return null
        val children = dao.loadAllProjectChildren(projectId)
        return ProjectAggregate(
            project = p.toDomain(),
            users = children.users.map { it.toDomain() },
            wages = children.wages.map { it.toDomain() },
            attendance = children.attendance.map { it.toDomain() },
            categories = children.categories.map { it.toDomain() },
            expenses = children.expenses.map { it.toDomain() },
            receipts = children.receipts.map { it.toDomain() },
            payouts = children.payouts.map { it.toDomain() },
            transfers = children.transfers.map { it.toDomain() },
            adjustments = children.adjustments.map { it.toDomain() },
            auditLog = children.auditLog.map { it.toDomain() },
            attachments = children.attachments.map { it.toDomain() },
            periods = children.periods.map { it.toDomain() },
            plans = children.plans.map { it.toDomain() }
        )
    }

    suspend fun getAllProjectAggregates(): List<ProjectAggregate> =
        listProjects().mapNotNull { getProjectAggregate(it.id) }

    // === Validation & Locked-Period Footprint Guards ===

    private suspend fun assertUnlockedTx(projectId: String) {
        val p = dao.getProject(projectId) ?: error("پروژه مورد نظر یافت نشد.")
        if (p.locked) error(DomainConstants.PERIOD_LOCK_MSG)
    }

    private suspend fun assertUnlockedForDatesTx(projectId: String, dates: List<String>) {
        assertUnlockedTx(projectId)
        val cleanDates = dates.filter { it.isNotBlank() }
        if (cleanDates.isEmpty()) return
        val lockedPeriods = dao.getPeriods(projectId).filter { it.status == "locked" }
        if (lockedPeriods.isEmpty()) return
        for (d in cleanDates) {
            val hits = lockedPeriods.any { lp ->
                (lp.rangeFrom.isBlank() || d >= lp.rangeFrom) &&
                    (lp.rangeTo.isBlank() || d <= lp.rangeTo)
            }
            if (hits) error(DomainConstants.PERIOD_LOCK_MSG)
        }
    }

    private suspend fun assertUnlockedForRangeTx(projectId: String, rangeFrom: String, rangeTo: String) {
        assertUnlockedTx(projectId)
        val lockedPeriods = dao.getPeriods(projectId).filter { it.status == "locked" }
        if (lockedPeriods.isEmpty()) return
        val overlaps = lockedPeriods.any { lp ->
            (lp.rangeFrom.isBlank() || rangeTo.isBlank() || lp.rangeFrom <= rangeTo) &&
                (lp.rangeTo.isBlank() || rangeFrom.isBlank() || lp.rangeTo >= rangeFrom)
        }
        if (overlaps) error(DomainConstants.PERIOD_LOCK_MSG)
    }

    private fun parsePositiveAmount(raw: String): Long {
        val parsed = ExactMath.parseMoney(raw)
        if (parsed.amount <= 0L) error(DomainStrings.V_AMOUNT_RANGE)
        return parsed.amount
    }

    private fun validatePositiveAmount(amount: Long): Long {
        if (amount <= 0L || amount > ExactMath.MAX_MONEY) error(DomainStrings.V_AMOUNT_RANGE)
        return amount
    }

    private suspend fun writeAuditTx(
        projectId: String,
        entity: String,
        entityId: String,
        action: String,
        beforeJson: String?,
        afterJson: String?,
        nowMillis: Long = System.currentTimeMillis(),
        kind: String = "mutation",
        opId: String = DomainConstants.makeId("op"),
        actor: Pair<String, String>? = null,
        undoable: Boolean = true,
        summaryJson: String? = null
    ): String {
        val id = DomainConstants.makeId("aud")
        val resolvedActor = actor ?: activeOperator()
        dao.insertAuditLog(
            AuditLogEntity(
                id = id,
                projectId = projectId,
                entity = entity,
                entityId = entityId,
                action = action,
                beforeJson = beforeJson,
                afterJson = afterJson,
                at = nowMillis,
                kind = kind,
                opId = opId,
                actorId = resolvedActor.first,
                actorName = resolvedActor.second,
                summaryJson = summaryJson,
                undoable = undoable
            )
        )
        return id
    }

    // === Project CRUD ===

    suspend fun createNewProject(mode: String, name: String? = null): DomainProject {
        val all = dao.getAllProjects()
        if (all.size >= DomainConstants.MAX_PROJECTS) {
            error(DomainStrings.V_MAX_PROJECTS)
        }
        val pid = DomainConstants.makeId("prj")
        val prefs = prefsStore.getPrefs()
        val actor = activeOperator()
        val baseAgg = when (mode) {
            "sample" -> StayarEngine.buildSampleProjectAggregate(
                projectId = pid,
                name = name?.takeIf { it.isNotBlank() } ?: "پروژه نمونه — بازسازی کارگاه",
                isSandbox = false
            )
            "sandbox" -> StayarEngine.buildSandboxTourAggregate(projectId = pid)
            else -> StayarEngine.buildEmptyProjectAggregate(
                projectId = pid,
                name = name?.takeIf { it.isNotBlank() } ?: "پروژه جدید",
                isSandbox = false
            )
        }
        val agg = if (mode == "empty" || mode == "sample") {
            baseAgg.copy(
                project = baseAgg.project.copy(
                    baseHalfHours = prefs.defaultBaseHalfHours,
                    overtimeFactor = prefs.defaultOvertimeFactor,
                    absentPenalty = prefs.defaultAbsentPenalty,
                    profitBasis = prefs.defaultProfitBasis,
                    createdBy = actor.first,
                    seq = nextSeq()
                )
            )
        } else baseAgg
        db.withTransaction {
            insertProjectAggregateTx(agg)
        }
        prefsStore.setActiveProjectId(pid)
        return agg.project
    }

    suspend fun cloneProjectStructure(sourceProjectId: String, newName: String): DomainProject {
        val src = getProjectAggregate(sourceProjectId) ?: error("پروژه مبدأ یافت نشد.")
        if (dao.getAllProjects().size >= DomainConstants.MAX_PROJECTS) {
            error(DomainStrings.V_MAX_PROJECTS)
        }
        val pid = DomainConstants.makeId("prj")
        val now = System.currentTimeMillis()
        val actor = activeOperator()

        val clonedUsers = src.users.filter { it.deletedAt == null }.map {
            it.copy(projectId = pid, createdAt = now, updatedAt = now, createdBy = actor.first, seq = nextSeq(), deletedAt = null)
        }
        val clonedCats = if (src.categories.any { it.deletedAt == null }) {
            src.categories.filter { it.deletedAt == null }.map { it.copy(projectId = pid, seq = nextSeq()) }
        } else {
            DomainConstants.DEFAULT_CATEGORIES.mapIndexed { idx, c ->
                DomainCategory(pid, "cat_${idx + 1}", c, sortOrder = idx, seq = nextSeq(), createdAt = now, updatedAt = now)
            }
        }
        val latestWageByUser = HashMap<String, DomainWage>()
        for (w in src.wages.filter { it.voidedAt == null }) {
            val prev = latestWageByUser[w.userId]
            if (prev == null || w.effectiveDate >= prev.effectiveDate) {
                latestWageByUser[w.userId] = w
            }
        }
        val clonedWages = latestWageByUser.values.mapIndexed { idx, w ->
            w.copy(projectId = pid, id = "wg_clone_${idx + 1}", seq = nextSeq(), createdAt = now, updatedAt = now, createdBy = actor.first, voidedAt = null)
        }

        val agg = ProjectAggregate(
            project = src.project.copy(
                id = pid,
                name = newName.trim().ifEmpty { "${src.project.name} (کپی ساختار)" }.take(80),
                createdAt = now,
                updatedAt = now,
                createdBy = actor.first,
                seq = nextSeq(),
                isSandbox = false,
                rangeFrom = "",
                rangeTo = "",
                locked = false
            ),
            users = clonedUsers,
            categories = clonedCats,
            wages = clonedWages,
            auditLog = listOf(
                DomainAuditEntry(
                    id = DomainConstants.makeId("aud"),
                    projectId = pid,
                    entity = "project",
                    entityId = pid,
                    action = "CREATE",
                    beforeJson = null,
                    afterJson = """{"clonedFrom":"$sourceProjectId"}""",
                    at = now,
                    kind = "mutation",
                    actorId = actor.first,
                    actorName = actor.second,
                    undoable = false
                )
            )
        )
        db.withTransaction {
            insertProjectAggregateTx(agg)
        }
        prefsStore.setActiveProjectId(pid)
        return agg.project
    }

    suspend fun graduateSandboxToRealProject(sandboxProjectId: String, realName: String): DomainProject =
        configMutex.withLock {
            db.withTransaction {
                val src = dao.getProject(sandboxProjectId)?.toDomain() ?: error("پروژه تمرینی یافت نشد.")
                val cleanName = realName.trim().ifEmpty { src.name.replace("(محیط تمرینی)", "").trim().ifEmpty { "پروژه کارگاهی" } }
                val updated = src.copy(name = cleanName.take(80), isSandbox = false, updatedAt = System.currentTimeMillis(), seq = nextSeq(src.seq))
                dao.upsertProject(updated.toEntity())
                updated
            }
        }

    suspend fun updateProjectConfig(projectId: String, transform: (DomainProject) -> DomainProject): DomainProject =
        configMutex.withLock {
            val actor = activeOperator()
            db.withTransaction {
                val cur = dao.getProject(projectId)?.toDomain() ?: error("پروژه مورد نظر یافت نشد.")
                val now = System.currentTimeMillis()
                val next = transform(cur).copy(updatedAt = now, seq = nextSeq(cur.seq))
                dao.upsertProject(next.toEntity())
                writeAuditTx(
                    projectId = projectId,
                    entity = "project",
                    entityId = projectId,
                    action = "UPDATE",
                    beforeJson = json.encodeToString(cur),
                    afterJson = json.encodeToString(next),
                    nowMillis = now,
                    actor = actor,
                    undoable = false
                )
                next
            }
        }

    suspend fun deleteProjectById(projectId: String): String {
        val projs = dao.getAllProjects()
        if (projs.size <= 1) error("حداقل یک پروژه باید در برنامه باقی بماند.")
        db.withTransaction {
            dao.deleteProject(projectId)
        }
        attachmentStorage.deleteProjectDir(projectId)
        val remaining = dao.getAllProjects()
        val nextId = remaining.first().id
        val curPrefs = prefsStore.getPrefs()
        if (curPrefs.activeProjectId == projectId) {
            prefsStore.setActiveProjectId(nextId)
        }
        return nextId
    }

    // === U19 Sandbox Tour Isolation ===

    suspend fun enterSandboxTour(): String {
        val curPrefs = prefsStore.getPrefs()
        val currentId = curPrefs.activeProjectId
        if (currentId != null && currentId != SANDBOX_TOUR_PROJECT_ID) {
            val curProj = dao.getProject(currentId)
            if (curProj != null && !curProj.isSandbox) {
                prefsStore.setPreSandboxProjectId(currentId)
            }
        }
        val sandboxAgg = StayarEngine.buildSandboxTourAggregate(projectId = SANDBOX_TOUR_PROJECT_ID)
        db.withTransaction {
            dao.deleteProject(SANDBOX_TOUR_PROJECT_ID)
            insertProjectAggregateTx(sandboxAgg)
        }
        prefsStore.setActiveProjectId(SANDBOX_TOUR_PROJECT_ID)
        return SANDBOX_TOUR_PROJECT_ID
    }

    suspend fun resetSandboxTourData(): String {
        require(prefsStore.getPrefs().activeProjectId == SANDBOX_TOUR_PROJECT_ID) {
            "بازنشانی داده‌ها فقط در محیط تمرینی ممکن است"
        }
        val sandboxAgg = StayarEngine.buildSandboxTourAggregate(projectId = SANDBOX_TOUR_PROJECT_ID)
        db.withTransaction {
            dao.deleteProject(SANDBOX_TOUR_PROJECT_ID)
            insertProjectAggregateTx(sandboxAgg)
        }
        attachmentStorage.deleteProjectDir(SANDBOX_TOUR_PROJECT_ID)
        return SANDBOX_TOUR_PROJECT_ID
    }

    suspend fun exitSandboxTour(): String {
        val savedId = prefsStore.getPreSandboxProjectId()
        val allBefore = dao.getAllProjects()
        val sandboxIds = (allBefore.filter { it.isSandbox }.map { it.id } + SANDBOX_TOUR_PROJECT_ID).distinct()
        db.withTransaction {
            sandboxIds.forEach { sid -> dao.deleteProject(sid) }
        }
        sandboxIds.forEach { sid -> attachmentStorage.deleteProjectDir(sid) }
        val all = dao.getAllProjects()
        val targetId = when {
            savedId != null && all.any { it.id == savedId } -> savedId
            all.any { !it.isSandbox } -> all.first { !it.isSandbox }.id
            all.isNotEmpty() -> all.first().id
            else -> {
                val sample = StayarEngine.buildSampleProjectAggregate(projectId = "prj_sample")
                db.withTransaction { insertProjectAggregateTx(sample) }
                sample.project.id
            }
        }
        prefsStore.setPreSandboxProjectId(null)
        prefsStore.setActiveProjectId(targetId)
        return targetId
    }

    // === Attendance ===

    suspend fun setAttendanceEntry(
        projectId: String,
        date: String,
        userId: String,
        kind: String,
        halfHours: Int = 16,
        note: String? = null
    ): String {
        val cleanDate = date.trim()
        require(JalaliCalendar.isValidGregIso(cleanDate)) { DomainStrings.V_BAD_DATE }
        require(DomainConstants.isValidEntityId(userId)) { "شناسه کاربر نامعتبر است" }
        val actor = activeOperator()

        return db.withTransaction {
            assertUnlockedForDatesTx(projectId, listOf(cleanDate))
            val now = System.currentTimeMillis()
            val activeEntries = dao.getActiveAttendanceEntries(projectId, cleanDate, userId)
            val before = activeEntries.maxByOrNull { it.seq }?.toDomain()

            if (kind == "CLEAR") {
                for (e in activeEntries) {
                    dao.setAttendanceVoided(projectId, e.id, now, now, actor.first)
                }
                return@withTransaction writeAuditTx(
                    projectId = projectId,
                    entity = "attendance",
                    entityId = before?.id ?: "$cleanDate|$userId",
                    action = "VOID",
                    beforeJson = before?.let { json.encodeToString(it) },
                    afterJson = """{"voidedAt":$now}""",
                    nowMillis = now,
                    actor = actor
                )
            }

            val proj = dao.getProject(projectId)
            val baseHalfHours = proj?.baseHalfHours ?: DomainConstants.DEFAULT_BASE_HALF_HOURS
            val validKind = if (kind in setOf("FULL", "HALF", "ABSENT", "HOURS")) kind else "FULL"
            val hh = when (validKind) {
                "FULL" -> baseHalfHours
                "HALF" -> baseHalfHours / 2
                "ABSENT" -> 0
                else -> halfHours.coerceIn(0, DomainConstants.MAX_HALF_HOURS)
            }
            val attId = before?.id?.takeIf { it.isNotBlank() } ?: DomainConstants.makeId("att")
            val after = DomainAttendance(
                projectId = projectId,
                date = cleanDate,
                userId = userId,
                kind = validKind,
                halfHours = hh,
                id = attId,
                note = note?.trim()?.take(200)?.takeIf { it.isNotEmpty() } ?: before?.note,
                seq = nextSeq(before?.seq ?: 0L),
                createdAt = before?.createdAt?.takeIf { it > 0L } ?: now,
                updatedAt = now,
                createdBy = before?.createdBy?.ifBlank { actor.first } ?: actor.first,
                voidedAt = null
            )
            dao.upsertAttendance(after.toEntity())
            writeAuditTx(
                projectId = projectId,
                entity = "attendance",
                entityId = attId,
                action = if (before != null) "UPDATE" else "CREATE",
                beforeJson = before?.let { json.encodeToString(it) },
                afterJson = json.encodeToString(after),
                nowMillis = now,
                actor = actor
            )
        }
    }

    @Serializable
    private data class BulkAttendanceUndoItem(
        val date: String,
        val userId: String,
        val before: DomainAttendance? = null,
        val createdId: String? = null
    )

    @Serializable
    private data class BulkAttendanceUndoPayload(
        val items: List<BulkAttendanceUndoItem>
    )

    suspend fun markAllPresentForDate(projectId: String, date: String): Int =
        markAllPresentForDateWithAudit(projectId, date).first

    suspend fun markAllPresentForDateWithAudit(projectId: String, date: String): Pair<Int, String> {
        val cleanDate = date.trim()
        require(JalaliCalendar.isValidGregIso(cleanDate)) { DomainStrings.V_BAD_DATE }
        val actor = activeOperator()

        return db.withTransaction {
            assertUnlockedForDatesTx(projectId, listOf(cleanDate))
            val now = System.currentTimeMillis()
            val proj = dao.getProject(projectId)
            val baseHalfHours = proj?.baseHalfHours ?: DomainConstants.DEFAULT_BASE_HALF_HOURS
            val targets = dao.getUsers(projectId).filter { it.active && it.deletedAt == null }
            val undoItems = ArrayList<BulkAttendanceUndoItem>(targets.size)
            for (u in targets) {
                val activeEntries = dao.getActiveAttendanceEntries(projectId, cleanDate, u.id)
                val existing = activeEntries.maxByOrNull { it.seq }?.toDomain()
                val attId = existing?.id?.takeIf { it.isNotBlank() } ?: DomainConstants.makeId("att")
                dao.upsertAttendance(
                    AttendanceEntity(
                        projectId = projectId,
                        id = attId,
                        date = cleanDate,
                        userId = u.id,
                        kind = "FULL",
                        halfHours = baseHalfHours,
                        note = existing?.note,
                        seq = nextSeq(existing?.seq ?: 0L),
                        createdAt = existing?.createdAt?.takeIf { it > 0L } ?: now,
                        updatedAt = now,
                        createdBy = existing?.createdBy?.ifBlank { actor.first } ?: actor.first,
                        voidedAt = null
                    )
                )
                undoItems.add(
                    BulkAttendanceUndoItem(
                        date = cleanDate,
                        userId = u.id,
                        before = existing,
                        createdId = if (existing == null) attId else null
                    )
                )
            }
            val auditId = writeAuditTx(
                projectId = projectId,
                entity = "attendance_bulk",
                entityId = cleanDate,
                action = "UPDATE",
                beforeJson = json.encodeToString(BulkAttendanceUndoPayload(undoItems)),
                afterJson = """{"date":"$cleanDate","count":${targets.size}}""",
                nowMillis = now,
                kind = "bulk",
                actor = actor,
                undoable = true
            )
            targets.size to auditId
        }
    }

    suspend fun applyBulkAttendanceEntries(
        projectId: String,
        date: String,
        entries: List<Triple<String, String, Int>>,
        notes: Map<String, String> = emptyMap()
    ): String {
        val cleanDate = date.trim()
        require(JalaliCalendar.isValidGregIso(cleanDate)) { DomainStrings.V_BAD_DATE }
        val actor = activeOperator()

        return db.withTransaction {
            assertUnlockedForDatesTx(projectId, listOf(cleanDate))
            val now = System.currentTimeMillis()
            val proj = dao.getProject(projectId)
            val baseHalfHours = proj?.baseHalfHours ?: DomainConstants.DEFAULT_BASE_HALF_HOURS
            val undoItems = ArrayList<BulkAttendanceUndoItem>(entries.size)

            for ((uid, kind, halfHours) in entries) {
                require(DomainConstants.isValidEntityId(uid)) { "شناسه کاربر نامعتبر است" }
                val activeEntries = dao.getActiveAttendanceEntries(projectId, cleanDate, uid)
                val before = activeEntries.maxByOrNull { it.seq }?.toDomain()
                if (kind == "CLEAR") {
                    for (e in activeEntries) {
                        dao.setAttendanceVoided(projectId, e.id, now, now, actor.first)
                    }
                    undoItems.add(
                        BulkAttendanceUndoItem(
                            date = cleanDate,
                            userId = uid,
                            before = before,
                            createdId = null
                        )
                    )
                } else {
                    val validKind = if (kind in setOf("FULL", "HALF", "ABSENT", "HOURS")) kind else "FULL"
                    val hh = when (validKind) {
                        "FULL" -> baseHalfHours
                        "HALF" -> baseHalfHours / 2
                        "ABSENT" -> 0
                        else -> halfHours.coerceIn(0, DomainConstants.MAX_HALF_HOURS)
                    }
                    val attId = before?.id?.takeIf { it.isNotBlank() } ?: DomainConstants.makeId("att")
                    val after = DomainAttendance(
                        projectId = projectId,
                        date = cleanDate,
                        userId = uid,
                        kind = validKind,
                        halfHours = hh,
                        id = attId,
                        note = notes[uid]?.trim()?.take(200)?.takeIf { it.isNotEmpty() } ?: before?.note,
                        seq = nextSeq(before?.seq ?: 0L),
                        createdAt = before?.createdAt?.takeIf { it > 0L } ?: now,
                        updatedAt = now,
                        createdBy = before?.createdBy?.ifBlank { actor.first } ?: actor.first,
                        voidedAt = null
                    )
                    dao.upsertAttendance(after.toEntity())
                    undoItems.add(
                        BulkAttendanceUndoItem(
                            date = cleanDate,
                            userId = uid,
                            before = before,
                            createdId = if (before == null) attId else null
                        )
                    )
                }
            }

            writeAuditTx(
                projectId = projectId,
                entity = "attendance_bulk",
                entityId = cleanDate,
                action = "UPDATE",
                beforeJson = json.encodeToString(BulkAttendanceUndoPayload(undoItems)),
                afterJson = """{"date":"$cleanDate","count":${entries.size}}""",
                nowMillis = now,
                kind = "bulk",
                actor = actor,
                undoable = true
            )
        }
    }

    // === Entities CRUD (with Stayar v2 fields + atomic audit_log + footprint lock checks) ===

    suspend fun upsertCategory(
        projectId: String,
        id: String?,
        name: String,
        sortOrder: Int = 0
    ): Pair<String, String> {
        val clean = name.trim()
        if (clean.isEmpty()) error(DomainStrings.V_REQUIRED)
        val cid = id?.trim()?.takeIf { it.isNotEmpty() } ?: DomainConstants.makeId("cat")
        require(DomainConstants.isValidEntityId(cid)) { "شناسه دسته‌بندی نامعتبر است" }
        val actor = activeOperator()

        return db.withTransaction {
            assertUnlockedTx(projectId)
            val now = System.currentTimeMillis()
            val prev = dao.getCategory(projectId, cid)?.toDomain()
            val after = DomainCategory(
                projectId = projectId,
                id = cid,
                name = clean.take(60),
                sortOrder = if (prev != null && sortOrder == 0) prev.sortOrder else sortOrder,
                seq = nextSeq(prev?.seq ?: 0L),
                createdAt = prev?.createdAt?.takeIf { it > 0L } ?: now,
                updatedAt = now,
                createdBy = prev?.createdBy?.ifBlank { actor.first } ?: actor.first,
                deletedAt = null
            )
            dao.upsertCategory(after.toEntity())
            val aud = writeAuditTx(
                projectId = projectId,
                entity = "category",
                entityId = cid,
                action = if (prev != null) "UPDATE" else "CREATE",
                beforeJson = prev?.let { json.encodeToString(it) },
                afterJson = json.encodeToString(after),
                nowMillis = now,
                actor = actor
            )
            cid to aud
        }
    }

    suspend fun upsertUser(
        projectId: String,
        id: String?,
        name: String,
        role: String,
        type: String,
        workFactor: String,
        active: Boolean,
        phone: String? = null,
        notes: String? = null,
        defaultWage: Long? = null
    ): Pair<String, String> {
        val clean = name.trim()
        if (clean.isEmpty()) error(DomainStrings.V_REQUIRED)
        if (clean.length > 60) error(DomainStrings.V_USER_NAME_TOO_LONG)
        val cleanPhone = phone?.trim()?.takeIf { it.isNotEmpty() }
        if (!DomainStrings.validatePhone(cleanPhone)) error(DomainStrings.V_BAD_PHONE)
        val validType = if (type in setOf("master", "apprentice", "custom")) type else "apprentice"
        val uid = id?.trim()?.takeIf { it.isNotEmpty() } ?: DomainConstants.makeId("usr")
        require(DomainConstants.isValidEntityId(uid)) { "شناسه کاربر نامعتبر است" }
        val actor = activeOperator()

        return db.withTransaction {
            assertUnlockedTx(projectId)
            val now = System.currentTimeMillis()
            val prev = dao.getUser(projectId, uid)?.toDomain()
            val wf = if (validType == "master") {
                val parsedWf = Rational.fromDecimalString(workFactor.ifBlank { "1" }, Rational.ONE)
                if (parsedWf < Rational.ZERO || parsedWf > Rational.fromInt(10)) {
                    error(DomainStrings.V_PARAM_BOUNDS)
                }
                parsedWf.toDecimalString(4)
            } else {
                "1"
            }
            val after = DomainUser(
                projectId = projectId,
                id = uid,
                name = clean.take(60),
                role = role.trim().take(40),
                type = validType,
                workFactor = wf,
                active = active,
                main = prev?.main ?: false,
                createdAt = prev?.createdAt ?: now,
                deletedAt = null,
                phone = cleanPhone ?: prev?.phone,
                notes = notes?.trim()?.take(500) ?: prev?.notes,
                defaultWage = defaultWage ?: prev?.defaultWage,
                seq = nextSeq(prev?.seq ?: 0L),
                updatedAt = now,
                createdBy = prev?.createdBy?.ifBlank { actor.first } ?: actor.first
            )
            dao.upsertUser(after.toEntity())
            val aud = writeAuditTx(
                projectId = projectId,
                entity = "user",
                entityId = uid,
                action = if (prev != null) "UPDATE" else "CREATE",
                beforeJson = prev?.let { json.encodeToString(it) },
                afterJson = json.encodeToString(after),
                nowMillis = now,
                actor = actor
            )
            uid to aud
        }
    }

    suspend fun upsertWage(
        projectId: String,
        id: String?,
        userId: String,
        rateRaw: String,
        effectiveDate: String
    ): Pair<String, String> = upsertWage(
        projectId = projectId,
        id = id,
        userId = userId,
        rate = parsePositiveAmount(rateRaw),
        effectiveDate = effectiveDate
    )

    suspend fun upsertWage(
        projectId: String,
        id: String?,
        userId: String,
        rate: Long,
        effectiveDate: String
    ): Pair<String, String> {
        val cleanUid = userId.trim()
        val cleanDate = effectiveDate.trim()
        if (cleanUid.isEmpty() || cleanDate.isEmpty()) {
            error("انتخاب پرسنل و تاریخ اعمال الزامی است")
        }
        require(JalaliCalendar.isValidGregIso(cleanDate)) { DomainStrings.V_BAD_DATE }
        val validRate = if (rate in 0L..ExactMath.MAX_MONEY) rate else error(DomainStrings.V_WAGE_RATE_RANGE)
        val wid = id?.trim()?.takeIf { it.isNotEmpty() } ?: DomainConstants.makeId("wag")
        require(DomainConstants.isValidEntityId(wid)) { "شناسه دستمزد نامعتبر است" }
        val actor = activeOperator()

        return db.withTransaction {
            val prev = dao.getWage(projectId, wid)?.toDomain()
            assertUnlockedForDatesTx(projectId, listOfNotNull(cleanDate, prev?.effectiveDate))
            val now = System.currentTimeMillis()
            val after = DomainWage(
                projectId = projectId,
                id = wid,
                userId = cleanUid,
                rate = validRate,
                effectiveDate = cleanDate,
                seq = nextSeq(prev?.seq ?: 0L),
                createdAt = prev?.createdAt?.takeIf { it > 0L } ?: now,
                updatedAt = now,
                createdBy = prev?.createdBy?.ifBlank { actor.first } ?: actor.first,
                voidedAt = null
            )
            dao.upsertWage(after.toEntity())
            val aud = writeAuditTx(
                projectId = projectId,
                entity = "wage",
                entityId = wid,
                action = if (prev != null) "UPDATE" else "CREATE",
                beforeJson = prev?.let { json.encodeToString(it) },
                afterJson = json.encodeToString(after),
                nowMillis = now,
                actor = actor
            )
            wid to aud
        }
    }

    suspend fun upsertExpense(
        projectId: String,
        id: String?,
        date: String,
        description: String,
        categoryId: String?,
        payerId: String,
        amountRaw: String,
        active: Boolean = true,
        attachmentId: String? = null
    ): Pair<String, String> = upsertExpense(
        projectId = projectId,
        id = id,
        date = date,
        description = description,
        categoryId = categoryId,
        payerId = payerId,
        amount = parsePositiveAmount(amountRaw),
        active = active,
        attachmentId = attachmentId
    )

    suspend fun upsertExpense(
        projectId: String,
        id: String?,
        date: String,
        description: String,
        categoryId: String?,
        payerId: String,
        amount: Long,
        active: Boolean,
        attachmentId: String? = null
    ): Pair<String, String> {
        val cleanDate = date.trim()
        val cleanDesc = description.trim()
        if (cleanDate.isEmpty() || cleanDesc.isEmpty()) {
            error("تاریخ و شرح هزینه الزامی است")
        }
        if (cleanDesc.length > 500) error(DomainStrings.V_TEXT_TOO_LONG)
        require(JalaliCalendar.isValidGregIso(cleanDate)) { DomainStrings.V_BAD_DATE }
        val validAmt = validatePositiveAmount(amount)
        val eid = id?.trim()?.takeIf { it.isNotEmpty() } ?: DomainConstants.makeId("exp")
        require(DomainConstants.isValidEntityId(eid)) { "شناسه هزینه نامعتبر است" }
        val actor = activeOperator()

        return db.withTransaction {
            val prev = dao.getExpense(projectId, eid)?.toDomain()
            assertUnlockedForDatesTx(projectId, listOfNotNull(cleanDate, prev?.date))
            val now = System.currentTimeMillis()
            val after = DomainExpense(
                projectId = projectId,
                id = eid,
                date = cleanDate,
                description = cleanDesc.take(500),
                categoryId = categoryId?.trim()?.takeIf { it.isNotEmpty() },
                payerId = payerId.trim().ifEmpty { "shared" },
                amount = validAmt,
                active = active,
                createdAt = prev?.createdAt ?: now,
                updatedAt = now,
                voidedAt = null,
                attachmentId = attachmentId ?: prev?.attachmentId,
                seq = nextSeq(prev?.seq ?: 0L),
                createdBy = prev?.createdBy?.ifBlank { actor.first } ?: actor.first
            )
            dao.upsertExpense(after.toEntity())
            val aud = writeAuditTx(
                projectId = projectId,
                entity = "expense",
                entityId = eid,
                action = if (prev != null) "UPDATE" else "CREATE",
                beforeJson = prev?.let { json.encodeToString(it) },
                afterJson = json.encodeToString(after),
                nowMillis = now,
                actor = actor
            )
            eid to aud
        }
    }

    suspend fun upsertReceipt(
        projectId: String,
        id: String?,
        dateFrom: String,
        dateTo: String,
        amountRaw: String,
        description: String,
        active: Boolean = true,
        receivedDate: String = dateFrom,
        attachmentId: String? = null
    ): Pair<String, String> = upsertReceipt(
        projectId = projectId,
        id = id,
        dateFrom = dateFrom,
        dateTo = dateTo,
        amount = parsePositiveAmount(amountRaw),
        description = description,
        active = active,
        receivedDate = receivedDate,
        attachmentId = attachmentId
    )

    suspend fun upsertReceipt(
        projectId: String,
        id: String?,
        dateFrom: String,
        dateTo: String,
        amount: Long,
        description: String,
        active: Boolean,
        receivedDate: String = dateFrom,
        attachmentId: String? = null
    ): Pair<String, String> {
        val df = dateFrom.trim()
        val dt = dateTo.trim()
        val recDt = receivedDate.trim().ifEmpty { df }
        if (df.isEmpty() || dt.isEmpty()) {
            error("تاریخ شروع و پایان الزامی است")
        }
        require(JalaliCalendar.isValidGregIso(df) && JalaliCalendar.isValidGregIso(dt) && JalaliCalendar.isValidGregIso(recDt)) {
            DomainStrings.V_BAD_DATE
        }
        if (df > dt) {
            error(DomainStrings.V_DATE_ORDER)
        }
        val validAmt = validatePositiveAmount(amount)
        val rid = id?.trim()?.takeIf { it.isNotEmpty() } ?: DomainConstants.makeId("rec")
        require(DomainConstants.isValidEntityId(rid)) { "شناسه واریزی نامعتبر است" }
        val actor = activeOperator()

        return db.withTransaction {
            val prev = dao.getReceipt(projectId, rid)?.toDomain()
            assertUnlockedForRangeTx(projectId, df, dt)
            if (prev != null) {
                assertUnlockedForRangeTx(projectId, prev.dateFrom, prev.dateTo)
            }
            val now = System.currentTimeMillis()
            val after = DomainReceipt(
                projectId = projectId,
                id = rid,
                dateFrom = df,
                dateTo = dt,
                amount = validAmt,
                description = description.trim().take(500),
                active = active,
                createdAt = prev?.createdAt ?: now,
                updatedAt = now,
                voidedAt = null,
                receivedDate = recDt,
                attachmentId = attachmentId ?: prev?.attachmentId,
                seq = nextSeq(prev?.seq ?: 0L),
                createdBy = prev?.createdBy?.ifBlank { actor.first } ?: actor.first
            )
            dao.upsertReceipt(after.toEntity())
            val aud = writeAuditTx(
                projectId = projectId,
                entity = "receipt",
                entityId = rid,
                action = if (prev != null) "UPDATE" else "CREATE",
                beforeJson = prev?.let { json.encodeToString(it) },
                afterJson = json.encodeToString(after),
                nowMillis = now,
                actor = actor
            )
            rid to aud
        }
    }

    suspend fun upsertPayout(
        projectId: String,
        id: String?,
        date: String,
        userId: String,
        amountRaw: String,
        description: String,
        active: Boolean = true,
        payerId: String = "shared",
        payoutMode: String = "staff",
        method: String = "cash",
        checkStatus: String? = null,
        attachmentId: String? = null
    ): Pair<String, String> = upsertPayout(
        projectId = projectId,
        id = id,
        date = date,
        userId = userId,
        amount = parsePositiveAmount(amountRaw),
        description = description,
        active = active,
        payerId = payerId,
        payoutMode = payoutMode,
        method = method,
        checkStatus = checkStatus,
        attachmentId = attachmentId
    )

    suspend fun upsertPayout(
        projectId: String,
        id: String?,
        date: String,
        userId: String,
        amount: Long,
        description: String,
        active: Boolean,
        payerId: String = "shared",
        payoutMode: String = "staff",
        method: String = "cash",
        checkStatus: String? = null,
        attachmentId: String? = null
    ): Pair<String, String> {
        val cleanDate = date.trim()
        val cleanUid = userId.trim()
        if (cleanDate.isEmpty() || cleanUid.isEmpty()) {
            error("دریافت‌کننده و تاریخ الزامی است")
        }
        require(JalaliCalendar.isValidGregIso(cleanDate)) { DomainStrings.V_BAD_DATE }
        val validAmt = validatePositiveAmount(amount)
        val pid = id?.trim()?.takeIf { it.isNotEmpty() } ?: DomainConstants.makeId("pay")
        require(DomainConstants.isValidEntityId(pid)) { "شناسه پرداختی نامعتبر است" }
        val cleanPayerId = payerId.trim().ifEmpty { "shared" }
        val cleanMode = payoutMode.trim().ifEmpty { "staff" }
        val cleanMethod = if (method in setOf("cash", "card", "transfer", "cheque")) method else "cash"
        val resolvedCheckStatus = if (cleanMethod == "cheque") {
            checkStatus?.takeIf { it in setOf("pending", "cleared", "bounced") }
                ?: error(DomainStrings.V_CHEQUE_STATUS)
        } else {
            null
        }
        val actor = activeOperator()

        return db.withTransaction {
            val prev = dao.getPayout(projectId, pid)?.toDomain()
            assertUnlockedForDatesTx(projectId, listOfNotNull(cleanDate, prev?.date))
            val u = dao.getUser(projectId, cleanUid)
            val resolvedMode: String
            if (u?.type == "master") {
                if (cleanMode == "staff") {
                    error("ثبت پرداختی شاگرد برای اوستا مجاز نیست؛ از پیش‌برداشت یا انتقال استفاده کنید")
                }
                if (cleanMode != "master_share" && cleanMode != "master_job") {
                    error("نوع پرداختی اوستا نامعتبر است")
                }
                if (cleanPayerId == cleanUid) {
                    error("پرداخت‌کننده باید صندوق مشترک کارگاه یا اوستای دیگری باشد")
                }
                resolvedMode = cleanMode
            } else {
                resolvedMode = "staff"
            }
            if (cleanPayerId != "shared") {
                val payerUser = dao.getUser(projectId, cleanPayerId)
                if (payerUser == null || payerUser.deletedAt != null || payerUser.type != "master") {
                    error("پرداخت‌کننده باید صندوق مشترک کارگاه یا یکی از اوستاها باشد")
                }
            }
            val now = System.currentTimeMillis()
            val after = DomainPayout(
                projectId = projectId,
                id = pid,
                date = cleanDate,
                userId = cleanUid,
                payerId = cleanPayerId,
                payoutMode = resolvedMode,
                amount = validAmt,
                description = description.trim().take(500),
                active = active,
                createdAt = prev?.createdAt ?: now,
                updatedAt = now,
                voidedAt = null,
                method = cleanMethod,
                checkStatus = resolvedCheckStatus,
                attachmentId = attachmentId ?: prev?.attachmentId,
                edgeId = prev?.edgeId,
                seq = nextSeq(prev?.seq ?: 0L),
                createdBy = prev?.createdBy?.ifBlank { actor.first } ?: actor.first
            )
            dao.upsertPayout(after.toEntity())
            val aud = writeAuditTx(
                projectId = projectId,
                entity = "payout",
                entityId = pid,
                action = if (prev != null) "UPDATE" else "CREATE",
                beforeJson = prev?.let { json.encodeToString(it) },
                afterJson = json.encodeToString(after),
                nowMillis = now,
                actor = actor
            )
            pid to aud
        }
    }

    suspend fun upsertTransfer(
        projectId: String,
        id: String?,
        date: String,
        kind: String,
        fromId: String?,
        toId: String?,
        amountRaw: String,
        description: String,
        active: Boolean = true
    ): Pair<String, String> = upsertTransfer(
        projectId = projectId,
        id = id,
        date = date,
        kind = kind,
        fromId = fromId,
        toId = toId,
        amount = parsePositiveAmount(amountRaw),
        description = description,
        active = active
    )

    suspend fun upsertTransfer(
        projectId: String,
        id: String?,
        date: String,
        kind: String,
        fromId: String?,
        toId: String?,
        amount: Long,
        description: String,
        active: Boolean
    ): Pair<String, String> {
        val cleanDate = date.trim()
        require(JalaliCalendar.isValidGregIso(cleanDate)) { DomainStrings.V_BAD_DATE }
        val validKind = if (kind == "advance") "advance" else "peer"
        val cleanTo = toId?.trim()?.takeIf { it.isNotEmpty() } ?: error(DomainStrings.V_MASTER_ONLY)
        val cleanFrom = if (validKind == "peer") fromId?.trim()?.takeIf { it.isNotEmpty() } else null
        if (validKind == "peer" && (cleanFrom == null || cleanFrom == cleanTo)) {
            error(DomainStrings.V_SAME_PEER)
        }
        val validAmt = validatePositiveAmount(amount)
        val tid = id?.trim()?.takeIf { it.isNotEmpty() } ?: DomainConstants.makeId("trf")
        require(DomainConstants.isValidEntityId(tid)) { "شناسه انتقال نامعتبر است" }
        val actor = activeOperator()

        return db.withTransaction {
            val prev = dao.getTransfer(projectId, tid)?.toDomain()
            assertUnlockedForDatesTx(projectId, listOfNotNull(cleanDate, prev?.date))
            val now = System.currentTimeMillis()
            val after = DomainTransfer(
                projectId = projectId,
                id = tid,
                date = cleanDate,
                fromId = cleanFrom,
                toId = cleanTo,
                amount = validAmt,
                description = description.trim().take(500),
                kind = validKind,
                active = active,
                createdAt = prev?.createdAt ?: now,
                updatedAt = now,
                voidedAt = null,
                edgeId = prev?.edgeId,
                seq = nextSeq(prev?.seq ?: 0L),
                createdBy = prev?.createdBy?.ifBlank { actor.first } ?: actor.first
            )
            dao.upsertTransfer(after.toEntity())
            val aud = writeAuditTx(
                projectId = projectId,
                entity = "transfer",
                entityId = tid,
                action = if (prev != null) "UPDATE" else "CREATE",
                beforeJson = prev?.let { json.encodeToString(it) },
                afterJson = json.encodeToString(after),
                nowMillis = now,
                actor = actor
            )
            tid to aud
        }
    }

    suspend fun upsertAdjustment(
        projectId: String,
        id: String?,
        date: String,
        userId: String,
        kind: String,
        amountRaw: String,
        description: String,
        active: Boolean = true
    ): Pair<String, String> = upsertAdjustment(
        projectId = projectId,
        id = id,
        date = date,
        userId = userId,
        kind = kind,
        amount = parsePositiveAmount(amountRaw),
        description = description,
        active = active
    )

    suspend fun upsertAdjustment(
        projectId: String,
        id: String?,
        date: String,
        userId: String,
        kind: String,
        amount: Long,
        description: String,
        active: Boolean
    ): Pair<String, String> {
        val cleanDate = date.trim()
        val cleanUid = userId.trim()
        if (cleanUid.isEmpty()) error("شخص را انتخاب کنید")
        require(JalaliCalendar.isValidGregIso(cleanDate)) { DomainStrings.V_BAD_DATE }
        val validKind = if (kind in setOf("bonus", "penalty", "assistance", "settle")) kind else "bonus"
        val validAmt = validatePositiveAmount(amount)
        val aid = id?.trim()?.takeIf { it.isNotEmpty() } ?: DomainConstants.makeId("adj")
        require(DomainConstants.isValidEntityId(aid)) { "شناسه تعدیل نامعتبر است" }
        val actor = activeOperator()

        return db.withTransaction {
            val prev = dao.getAdjustment(projectId, aid)?.toDomain()
            assertUnlockedForDatesTx(projectId, listOfNotNull(cleanDate, prev?.date))
            if (validKind == "settle") {
                val u = dao.getUser(projectId, cleanUid)
                if (u?.type != "master") error("تسویه نقدی فقط برای اوستا ثبت می‌شود")
            }
            val now = System.currentTimeMillis()
            val after = DomainAdjustment(
                projectId = projectId,
                id = aid,
                date = cleanDate,
                userId = cleanUid,
                kind = validKind,
                amount = validAmt,
                description = description.trim().take(500),
                active = active,
                createdAt = prev?.createdAt ?: now,
                updatedAt = now,
                voidedAt = null,
                edgeId = prev?.edgeId,
                seq = nextSeq(prev?.seq ?: 0L),
                createdBy = prev?.createdBy?.ifBlank { actor.first } ?: actor.first
            )
            dao.upsertAdjustment(after.toEntity())
            val aud = writeAuditTx(
                projectId = projectId,
                entity = "adjustment",
                entityId = aid,
                action = if (prev != null) "UPDATE" else "CREATE",
                beforeJson = prev?.let { json.encodeToString(it) },
                afterJson = json.encodeToString(after),
                nowMillis = now,
                actor = actor
            )
            aid to aud
        }
    }

    // === Append-Only Soft-Void & Undo / Restore ===

    suspend fun softVoidEntity(projectId: String, entity: String, id: String): String {
        val actor = activeOperator()
        return db.withTransaction {
            val now = System.currentTimeMillis()
            when (entity) {
                "expense" -> {
                    val prev = dao.getExpense(projectId, id)?.toDomain() ?: error("رکورد یافت نشد")
                    assertUnlockedForDatesTx(projectId, listOf(prev.date))
                    dao.setExpenseVoided(projectId, id, now, now, actor.first)
                    writeAuditTx(projectId, "expense", id, "VOID", json.encodeToString(prev), """{"voidedAt":$now}""", now, actor = actor)
                }
                "receipt" -> {
                    val prev = dao.getReceipt(projectId, id)?.toDomain() ?: error("رکورد یافت نشد")
                    assertUnlockedForRangeTx(projectId, prev.dateFrom, prev.dateTo)
                    dao.setReceiptVoided(projectId, id, now, now, actor.first)
                    writeAuditTx(projectId, "receipt", id, "VOID", json.encodeToString(prev), """{"voidedAt":$now}""", now, actor = actor)
                }
                "payout" -> {
                    val prev = dao.getPayout(projectId, id)?.toDomain() ?: error("رکورد یافت نشد")
                    assertUnlockedForDatesTx(projectId, listOf(prev.date))
                    dao.setPayoutVoided(projectId, id, now, now, actor.first)
                    writeAuditTx(projectId, "payout", id, "VOID", json.encodeToString(prev), """{"voidedAt":$now}""", now, actor = actor)
                }
                "transfer" -> {
                    val prev = dao.getTransfer(projectId, id)?.toDomain() ?: error("رکورد یافت نشد")
                    assertUnlockedForDatesTx(projectId, listOf(prev.date))
                    dao.setTransferVoided(projectId, id, now, now, actor.first)
                    writeAuditTx(projectId, "transfer", id, "VOID", json.encodeToString(prev), """{"voidedAt":$now}""", now, actor = actor)
                }
                "adjustment" -> {
                    val prev = dao.getAdjustment(projectId, id)?.toDomain() ?: error("رکورد یافت نشد")
                    assertUnlockedForDatesTx(projectId, listOf(prev.date))
                    dao.setAdjustmentVoided(projectId, id, now, now, actor.first)
                    writeAuditTx(projectId, "adjustment", id, "VOID", json.encodeToString(prev), """{"voidedAt":$now}""", now, actor = actor)
                }
                "wage" -> {
                    val prev = dao.getWage(projectId, id)?.toDomain() ?: error("رکورد یافت نشد")
                    assertUnlockedForDatesTx(projectId, listOf(prev.effectiveDate))
                    dao.setWageVoided(projectId, id, now, now, actor.first)
                    writeAuditTx(projectId, "wage", id, "VOID", json.encodeToString(prev), """{"voidedAt":$now}""", now, actor = actor)
                }
                "attendance" -> {
                    val prev = dao.getAttendanceById(projectId, id)?.toDomain() ?: error("رکورد حضور یافت نشد")
                    assertUnlockedForDatesTx(projectId, listOf(prev.date))
                    dao.setAttendanceVoided(projectId, id, now, now, actor.first)
                    writeAuditTx(projectId, "attendance", id, "VOID", json.encodeToString(prev), """{"voidedAt":$now}""", now, actor = actor)
                }
                "category" -> {
                    assertUnlockedTx(projectId)
                    val prev = dao.getCategory(projectId, id)?.toDomain()
                    dao.softDeleteCategory(projectId, id, now, now)
                    writeAuditTx(projectId, "category", id, "VOID", prev?.let { json.encodeToString(it) }, """{"deletedAt":$now}""", now, actor = actor)
                }
                "user" -> {
                    assertUnlockedTx(projectId)
                    val prev = dao.getUser(projectId, id)?.toDomain() ?: error("کاربر یافت نشد")
                    if (prev.main) error("اوستای اصلی پروژه قابل حذف نیست؛ می‌توانید نام او را ویرایش کنید")
                    dao.softDeleteUser(projectId, id, now, now)
                    writeAuditTx(projectId, "user", id, "VOID", json.encodeToString(prev), """{"deletedAt":$now}""", now, actor = actor)
                }
                else -> error("نوع رکورد نامعتبر")
            }
        }
    }

    suspend fun undoOrRestoreAudit(projectId: String, auditId: String) {
        val actor = activeOperator()
        db.withTransaction {
            assertUnlockedTx(projectId)
            val entry = dao.getAuditEntry(projectId, auditId) ?: error("ردیف تاریخچه یافت نشد")
            if (!entry.undoable) error("این عملیات قابل بازگردانی نیست")
            val now = System.currentTimeMillis()
            val before = entry.beforeJson
            var inverseAuditId: String? = null

            when (entry.entity) {
                "expense" -> {
                    val current = dao.getExpense(projectId, entry.entityId)?.toDomain()
                    val prev = before?.let { runCatching { json.decodeFromString<DomainExpense>(it) }.getOrNull() }
                    assertUnlockedForDatesTx(projectId, listOfNotNull(current?.date, prev?.date))
                    when (entry.action) {
                        "CREATE" -> {
                            dao.setExpenseVoided(projectId, entry.entityId, now, now, actor.first)
                            inverseAuditId = writeAuditTx(projectId, "expense", entry.entityId, "VOID", entry.afterJson, """{"voidedAt":$now}""", now, actor = actor)
                        }
                        "VOID" -> if (before != null) {
                            dao.setExpenseVoided(projectId, entry.entityId, null, now, null)
                            inverseAuditId = writeAuditTx(projectId, "expense", entry.entityId, "RESTORE", """{"voidedAt":${entry.at}}""", before, now, actor = actor)
                        }
                        "UPDATE" -> if (prev != null) {
                            val restored = prev.copy(updatedAt = now, voidedAt = null, seq = nextSeq(current?.seq ?: prev.seq))
                            dao.upsertExpense(restored.toEntity())
                            inverseAuditId = writeAuditTx(projectId, "expense", entry.entityId, "RESTORE", current?.let { json.encodeToString(it) }, json.encodeToString(restored), now, actor = actor)
                        }
                    }
                }
                "receipt" -> {
                    val current = dao.getReceipt(projectId, entry.entityId)?.toDomain()
                    val prev = before?.let { runCatching { json.decodeFromString<DomainReceipt>(it) }.getOrNull() }
                    if (current != null) assertUnlockedForRangeTx(projectId, current.dateFrom, current.dateTo)
                    if (prev != null) assertUnlockedForRangeTx(projectId, prev.dateFrom, prev.dateTo)
                    when (entry.action) {
                        "CREATE" -> {
                            dao.setReceiptVoided(projectId, entry.entityId, now, now, actor.first)
                            inverseAuditId = writeAuditTx(projectId, "receipt", entry.entityId, "VOID", entry.afterJson, """{"voidedAt":$now}""", now, actor = actor)
                        }
                        "VOID" -> if (before != null) {
                            dao.setReceiptVoided(projectId, entry.entityId, null, now, null)
                            inverseAuditId = writeAuditTx(projectId, "receipt", entry.entityId, "RESTORE", """{"voidedAt":${entry.at}}""", before, now, actor = actor)
                        }
                        "UPDATE" -> if (prev != null) {
                            val restored = prev.copy(updatedAt = now, voidedAt = null, seq = nextSeq(current?.seq ?: prev.seq))
                            dao.upsertReceipt(restored.toEntity())
                            inverseAuditId = writeAuditTx(projectId, "receipt", entry.entityId, "RESTORE", current?.let { json.encodeToString(it) }, json.encodeToString(restored), now, actor = actor)
                        }
                    }
                }
                "payout" -> {
                    val current = dao.getPayout(projectId, entry.entityId)?.toDomain()
                    val prev = before?.let { runCatching { json.decodeFromString<DomainPayout>(it) }.getOrNull() }
                    assertUnlockedForDatesTx(projectId, listOfNotNull(current?.date, prev?.date))
                    when (entry.action) {
                        "CREATE" -> {
                            dao.setPayoutVoided(projectId, entry.entityId, now, now, actor.first)
                            inverseAuditId = writeAuditTx(projectId, "payout", entry.entityId, "VOID", entry.afterJson, """{"voidedAt":$now}""", now, actor = actor)
                        }
                        "VOID" -> if (before != null) {
                            dao.setPayoutVoided(projectId, entry.entityId, null, now, null)
                            inverseAuditId = writeAuditTx(projectId, "payout", entry.entityId, "RESTORE", """{"voidedAt":${entry.at}}""", before, now, actor = actor)
                        }
                        "UPDATE" -> if (prev != null) {
                            val restored = prev.copy(updatedAt = now, voidedAt = null, seq = nextSeq(current?.seq ?: prev.seq))
                            dao.upsertPayout(restored.toEntity())
                            inverseAuditId = writeAuditTx(projectId, "payout", entry.entityId, "RESTORE", current?.let { json.encodeToString(it) }, json.encodeToString(restored), now, actor = actor)
                        }
                    }
                }
                "transfer" -> {
                    val current = dao.getTransfer(projectId, entry.entityId)?.toDomain()
                    val prev = before?.let { runCatching { json.decodeFromString<DomainTransfer>(it) }.getOrNull() }
                    assertUnlockedForDatesTx(projectId, listOfNotNull(current?.date, prev?.date))
                    when (entry.action) {
                        "CREATE" -> {
                            dao.setTransferVoided(projectId, entry.entityId, now, now, actor.first)
                            inverseAuditId = writeAuditTx(projectId, "transfer", entry.entityId, "VOID", entry.afterJson, """{"voidedAt":$now}""", now, actor = actor)
                        }
                        "VOID" -> if (before != null) {
                            dao.setTransferVoided(projectId, entry.entityId, null, now, null)
                            inverseAuditId = writeAuditTx(projectId, "transfer", entry.entityId, "RESTORE", """{"voidedAt":${entry.at}}""", before, now, actor = actor)
                        }
                        "UPDATE" -> if (prev != null) {
                            val restored = prev.copy(updatedAt = now, voidedAt = null, seq = nextSeq(current?.seq ?: prev.seq))
                            dao.upsertTransfer(restored.toEntity())
                            inverseAuditId = writeAuditTx(projectId, "transfer", entry.entityId, "RESTORE", current?.let { json.encodeToString(it) }, json.encodeToString(restored), now, actor = actor)
                        }
                    }
                }
                "adjustment" -> {
                    val current = dao.getAdjustment(projectId, entry.entityId)?.toDomain()
                    val prev = before?.let { runCatching { json.decodeFromString<DomainAdjustment>(it) }.getOrNull() }
                    assertUnlockedForDatesTx(projectId, listOfNotNull(current?.date, prev?.date))
                    when (entry.action) {
                        "CREATE" -> {
                            dao.setAdjustmentVoided(projectId, entry.entityId, now, now, actor.first)
                            inverseAuditId = writeAuditTx(projectId, "adjustment", entry.entityId, "VOID", entry.afterJson, """{"voidedAt":$now}""", now, actor = actor)
                        }
                        "VOID" -> if (before != null) {
                            dao.setAdjustmentVoided(projectId, entry.entityId, null, now, null)
                            inverseAuditId = writeAuditTx(projectId, "adjustment", entry.entityId, "RESTORE", """{"voidedAt":${entry.at}}""", before, now, actor = actor)
                        }
                        "UPDATE" -> if (prev != null) {
                            val restored = prev.copy(updatedAt = now, voidedAt = null, seq = nextSeq(current?.seq ?: prev.seq))
                            dao.upsertAdjustment(restored.toEntity())
                            inverseAuditId = writeAuditTx(projectId, "adjustment", entry.entityId, "RESTORE", current?.let { json.encodeToString(it) }, json.encodeToString(restored), now, actor = actor)
                        }
                    }
                }
                "wage" -> {
                    val current = dao.getWage(projectId, entry.entityId)?.toDomain()
                    val prev = before?.let { runCatching { json.decodeFromString<DomainWage>(it) }.getOrNull() }
                    assertUnlockedForDatesTx(projectId, listOfNotNull(current?.effectiveDate, prev?.effectiveDate))
                    when (entry.action) {
                        "CREATE" -> {
                            dao.setWageVoided(projectId, entry.entityId, now, now, actor.first)
                            inverseAuditId = writeAuditTx(projectId, "wage", entry.entityId, "VOID", current?.let { json.encodeToString(it) }, """{"voidedAt":$now}""", now, actor = actor)
                        }
                        "VOID" -> if (before != null) {
                            dao.setWageVoided(projectId, entry.entityId, null, now, null)
                            inverseAuditId = writeAuditTx(projectId, "wage", entry.entityId, "RESTORE", """{"voidedAt":${entry.at}}""", before, now, actor = actor)
                        }
                        "UPDATE" -> if (prev != null) {
                            val restored = prev.copy(updatedAt = now, voidedAt = null, seq = nextSeq(current?.seq ?: prev.seq))
                            dao.upsertWage(restored.toEntity())
                            inverseAuditId = writeAuditTx(projectId, "wage", entry.entityId, "RESTORE", current?.let { json.encodeToString(it) }, json.encodeToString(restored), now, actor = actor)
                        }
                    }
                }
                "category" -> {
                    if (entry.action == "VOID" && before != null) {
                        dao.softDeleteCategory(projectId, entry.entityId, null, now)
                        inverseAuditId = writeAuditTx(projectId, "category", entry.entityId, "RESTORE", null, before, now, actor = actor)
                    } else if (entry.action == "UPDATE" && before != null) {
                        val current = dao.getCategory(projectId, entry.entityId)?.toDomain()
                        val prev = json.decodeFromString<DomainCategory>(before).copy(updatedAt = now, deletedAt = null)
                        dao.upsertCategory(prev.toEntity())
                        inverseAuditId = writeAuditTx(projectId, "category", entry.entityId, "RESTORE", current?.let { json.encodeToString(it) }, json.encodeToString(prev), now, actor = actor)
                    }
                }
                "user" -> {
                    if (entry.action == "VOID" && before != null) {
                        dao.softDeleteUser(projectId, entry.entityId, null, now)
                        inverseAuditId = writeAuditTx(projectId, "user", entry.entityId, "RESTORE", null, before, now, actor = actor)
                    } else if (entry.action == "UPDATE" && before != null) {
                        val current = dao.getUser(projectId, entry.entityId)?.toDomain()
                        val prev = json.decodeFromString<DomainUser>(before).copy(updatedAt = now)
                        dao.upsertUser(prev.toEntity())
                        inverseAuditId = writeAuditTx(projectId, "user", entry.entityId, "RESTORE", current?.let { json.encodeToString(it) }, json.encodeToString(prev), now, actor = actor)
                    }
                }
                "attendance" -> {
                    val prev = before?.let { runCatching { json.decodeFromString<DomainAttendance>(it) }.getOrNull() }
                    val current = dao.getAttendanceById(projectId, entry.entityId)?.toDomain()
                    assertUnlockedForDatesTx(projectId, listOfNotNull(current?.date, prev?.date))
                    when (entry.action) {
                        "CREATE" -> {
                            if (current != null) {
                                dao.setAttendanceVoided(projectId, current.id, now, now, actor.first)
                            } else {
                                val parts = entry.entityId.split("|")
                                if (parts.size == 2) dao.deleteAttendanceEntry(projectId, parts[0], parts[1])
                            }
                            inverseAuditId = writeAuditTx(projectId, "attendance", entry.entityId, "VOID", entry.afterJson, """{"voidedAt":$now}""", now, actor = actor)
                        }
                        "VOID" -> if (prev != null) {
                            val restored = prev.copy(voidedAt = null, updatedAt = now, seq = nextSeq(prev.seq))
                            dao.upsertAttendance(restored.toEntity())
                            inverseAuditId = writeAuditTx(projectId, "attendance", entry.entityId, "RESTORE", """{"voidedAt":${entry.at}}""", json.encodeToString(restored), now, actor = actor)
                        }
                        "UPDATE" -> if (prev != null) {
                            val restored = prev.copy(voidedAt = null, updatedAt = now, seq = nextSeq(current?.seq ?: prev.seq))
                            dao.upsertAttendance(restored.toEntity())
                            inverseAuditId = writeAuditTx(projectId, "attendance", entry.entityId, "RESTORE", current?.let { json.encodeToString(it) }, json.encodeToString(restored), now, actor = actor)
                        }
                    }
                }
                "attendance_bulk" -> {
                    val payload = before?.let { runCatching { json.decodeFromString<BulkAttendanceUndoPayload>(it) }.getOrNull() }
                    if (payload != null && payload.items.isNotEmpty()) {
                        assertUnlockedForDatesTx(projectId, payload.items.map { it.date }.distinct())
                        for (item in payload.items) {
                            val currentActive = dao.getActiveAttendanceEntries(projectId, item.date, item.userId)
                            val maxSeq = currentActive.maxOfOrNull { it.seq } ?: 0L
                            val prev = item.before
                            if (prev != null) {
                                val restored = prev.copy(
                                    voidedAt = null,
                                    updatedAt = now,
                                    seq = nextSeq(maxOf(maxSeq, prev.seq))
                                )
                                dao.upsertAttendance(restored.toEntity())
                            } else {
                                if (!item.createdId.isNullOrBlank()) {
                                    dao.setAttendanceVoided(projectId, item.createdId, now, now, actor.first)
                                }
                                for (cur in currentActive) {
                                    if (cur.id != item.createdId && cur.id.isNotBlank()) {
                                        dao.setAttendanceVoided(projectId, cur.id, now, now, actor.first)
                                    } else if (cur.id.isBlank()) {
                                        dao.deleteAttendanceEntry(projectId, item.date, item.userId)
                                    }
                                }
                            }
                        }
                        inverseAuditId = writeAuditTx(
                            projectId = projectId,
                            entity = "attendance_bulk",
                            entityId = entry.entityId,
                            action = "RESTORE",
                            beforeJson = entry.afterJson,
                            afterJson = before,
                            nowMillis = now,
                            kind = "bulk",
                            actor = actor,
                            undoable = false
                        )
                    }
                }
            }

            if (inverseAuditId != null) {
                dao.markAuditReverted(projectId, auditId, inverseAuditId)
            }
        }
    }

    suspend fun restoreVoidedEntityDirect(projectId: String, entity: String, id: String) {
        val actor = activeOperator()
        db.withTransaction {
            val now = System.currentTimeMillis()
            when (entity) {
                "expense" -> {
                    val prev = dao.getExpense(projectId, id)?.toDomain() ?: error("رکورد یافت نشد")
                    assertUnlockedForDatesTx(projectId, listOf(prev.date))
                    dao.setExpenseVoided(projectId, id, null, now, null)
                    val restored = prev.copy(voidedAt = null, updatedAt = now)
                    writeAuditTx(projectId, "expense", id, "RESTORE", """{"voidedAt":${prev.voidedAt ?: now}}""", json.encodeToString(restored), now, actor = actor)
                }
                "receipt" -> {
                    val prev = dao.getReceipt(projectId, id)?.toDomain() ?: error("رکورد یافت نشد")
                    assertUnlockedForRangeTx(projectId, prev.dateFrom, prev.dateTo)
                    dao.setReceiptVoided(projectId, id, null, now, null)
                    val restored = prev.copy(voidedAt = null, updatedAt = now)
                    writeAuditTx(projectId, "receipt", id, "RESTORE", """{"voidedAt":${prev.voidedAt ?: now}}""", json.encodeToString(restored), now, actor = actor)
                }
                "payout" -> {
                    val prev = dao.getPayout(projectId, id)?.toDomain() ?: error("رکورد یافت نشد")
                    assertUnlockedForDatesTx(projectId, listOf(prev.date))
                    dao.setPayoutVoided(projectId, id, null, now, null)
                    val restored = prev.copy(voidedAt = null, updatedAt = now)
                    writeAuditTx(projectId, "payout", id, "RESTORE", """{"voidedAt":${prev.voidedAt ?: now}}""", json.encodeToString(restored), now, actor = actor)
                }
                "transfer" -> {
                    val prev = dao.getTransfer(projectId, id)?.toDomain() ?: error("رکورد یافت نشد")
                    assertUnlockedForDatesTx(projectId, listOf(prev.date))
                    dao.setTransferVoided(projectId, id, null, now, null)
                    val restored = prev.copy(voidedAt = null, updatedAt = now)
                    writeAuditTx(projectId, "transfer", id, "RESTORE", """{"voidedAt":${prev.voidedAt ?: now}}""", json.encodeToString(restored), now, actor = actor)
                }
                "adjustment" -> {
                    val prev = dao.getAdjustment(projectId, id)?.toDomain() ?: error("رکورد یافت نشد")
                    assertUnlockedForDatesTx(projectId, listOf(prev.date))
                    dao.setAdjustmentVoided(projectId, id, null, now, null)
                    val restored = prev.copy(voidedAt = null, updatedAt = now)
                    writeAuditTx(projectId, "adjustment", id, "RESTORE", """{"voidedAt":${prev.voidedAt ?: now}}""", json.encodeToString(restored), now, actor = actor)
                }
                else -> error("نوع رکورد نامعتبر")
            }
        }
    }

    suspend fun deleteUserCascade(projectId: String, userId: String) {
        val actor = activeOperator()
        db.withTransaction {
            assertUnlockedTx(projectId)
            val u = dao.getUser(projectId, userId)?.toDomain()
            if (u?.main == true) error("اوستای اصلی پروژه قابل حذف کامل نیست")
            val now = System.currentTimeMillis()
            dao.deleteAttendanceForUser(projectId, userId)
            dao.deleteWagesForUser(projectId, userId)
            dao.deletePayoutsForUser(projectId, userId)
            dao.deleteAdjustmentsForUser(projectId, userId)
            dao.deleteTransfersForUser(projectId, userId)
            dao.reassignExpensesPayerToShared(projectId, userId, now)
            dao.reassignPayoutsPayerToShared(projectId, userId, now)
            dao.hardDeleteUser(projectId, userId)
            writeAuditTx(
                projectId = projectId,
                entity = "user_cascade",
                entityId = userId,
                action = "VOID",
                beforeJson = u?.let { json.encodeToString(it) },
                afterJson = null,
                nowMillis = now,
                actor = actor,
                undoable = false
            )
        }
    }

    suspend fun cleanOrphansInProject(projectId: String): Int {
        val actor = activeOperator()
        return db.withTransaction {
            assertUnlockedTx(projectId)
            val validIds = dao.getUsers(projectId).filter { it.deletedAt == null }.map { it.id }.toSet()
            var cleaned = 0
            val now = System.currentTimeMillis()

            for (a in dao.getAttendance(projectId)) {
                if (a.voidedAt == null && !validIds.contains(a.userId)) {
                    if (a.id.isNotBlank()) {
                        dao.setAttendanceVoided(projectId, a.id, now, now, actor.first)
                    } else {
                        dao.upsertAttendance(
                            a.copy(
                                id = DomainConstants.makeId("att"),
                                voidedAt = now,
                                updatedAt = now,
                                voidedBy = actor.first
                            )
                        )
                    }
                    cleaned++
                }
            }
            for (w in dao.getWages(projectId)) {
                if (w.voidedAt == null && !validIds.contains(w.userId)) {
                    dao.setWageVoided(projectId, w.id, now, now, actor.first)
                    cleaned++
                }
            }
            for (p in dao.getPayouts(projectId)) {
                if (p.voidedAt == null) {
                    if (!validIds.contains(p.userId)) {
                        dao.setPayoutVoided(projectId, p.id, now, now, actor.first)
                        cleaned++
                    } else if (p.payerId != "shared" && !validIds.contains(p.payerId)) {
                        dao.upsertPayout(p.copy(payerId = "shared", updatedAt = now))
                        cleaned++
                    }
                }
            }
            for (adj in dao.getAdjustments(projectId)) {
                if (adj.voidedAt == null && !validIds.contains(adj.userId)) {
                    dao.setAdjustmentVoided(projectId, adj.id, now, now, actor.first)
                    cleaned++
                }
            }
            for (e in dao.getExpenses(projectId)) {
                if (e.voidedAt == null && e.payerId != "shared" && !validIds.contains(e.payerId)) {
                    dao.upsertExpense(e.copy(payerId = "shared", updatedAt = now))
                    cleaned++
                }
            }

            writeAuditTx(
                projectId = projectId,
                entity = "health_clean_orphans",
                entityId = projectId,
                action = "UPDATE",
                beforeJson = null,
                afterJson = """{"cleaned":$cleaned}""",
                nowMillis = now,
                kind = "cleanup",
                actor = actor,
                undoable = false
            )
            cleaned
        }
    }

    // === Stayar v2 Health Cleanup Planner Execution (§8) ===

    data class CleanupExecutionResult(
        val appliedCount: Int,
        val skipped: List<StayarHealthAndSettlement.SkippedCleanup>,
        val effect: String
    )

    suspend fun applyHealthCleanup(
        projectId: String,
        issueKeys: List<String>,
        h13Mode: String = "void"
    ): CleanupExecutionResult {
        val agg = getProjectAggregate(projectId) ?: error("پروژه مورد نظر یافت نشد")
        val params = StayarEngine.makeParamsSnapshot(agg.project, agg.users)
        val plan = StayarHealthAndSettlement.planCleanup(agg, params, issueKeys, h13Mode)
        val actor = activeOperator()

        db.withTransaction {
            assertUnlockedTx(projectId)
            val now = System.currentTimeMillis()
            for (op in plan.ops) {
                when (op) {
                    is StayarHealthAndSettlement.CleanupOp.VoidRecord -> {
                        when (op.table) {
                            "attendance" -> dao.setAttendanceVoided(projectId, op.recordId, now, now, actor.first)
                            "wages" -> dao.setWageVoided(projectId, op.recordId, now, now, actor.first)
                            "expenses" -> dao.setExpenseVoided(projectId, op.recordId, now, now, actor.first)
                            "payouts" -> dao.setPayoutVoided(projectId, op.recordId, now, now, actor.first)
                            "adjustments" -> dao.setAdjustmentVoided(projectId, op.recordId, now, now, actor.first)
                        }
                    }
                    is StayarHealthAndSettlement.CleanupOp.ClearExpensePayer -> {
                        val exp = dao.getExpense(projectId, op.expenseId)
                        if (exp != null) dao.upsertExpense(exp.copy(payerId = "shared", updatedAt = now, seq = nextSeq(exp.seq)))
                    }
                    is StayarHealthAndSettlement.CleanupOp.ClearExpenseCategory -> {
                        val exp = dao.getExpense(projectId, op.expenseId)
                        if (exp != null) dao.upsertExpense(exp.copy(categoryId = null, updatedAt = now, seq = nextSeq(exp.seq)))
                    }
                    is StayarHealthAndSettlement.CleanupOp.ClearAttachment -> {
                        when (op.table) {
                            "expenses" -> dao.getExpense(projectId, op.recordId)?.let {
                                dao.upsertExpense(it.copy(attachmentId = null, updatedAt = now, seq = nextSeq(it.seq)))
                            }
                            "receipts" -> dao.getReceipt(projectId, op.recordId)?.let {
                                dao.upsertReceipt(it.copy(attachmentId = null, updatedAt = now, seq = nextSeq(it.seq)))
                            }
                            "payouts" -> dao.getPayout(projectId, op.recordId)?.let {
                                dao.upsertPayout(it.copy(attachmentId = null, updatedAt = now, seq = nextSeq(it.seq)))
                            }
                        }
                    }
                    is StayarHealthAndSettlement.CleanupOp.ConvertPayoutToAdvance -> {
                        dao.setPayoutVoided(projectId, op.payoutId, now, now, actor.first)
                        dao.upsertTransfer(
                            op.newTransfer.copy(
                                createdAt = now,
                                updatedAt = now,
                                createdBy = actor.first,
                                seq = nextSeq()
                            ).toEntity()
                        )
                    }
                }
            }
            if (plan.ops.isNotEmpty()) {
                writeAuditTx(
                    projectId = projectId,
                    entity = "health_cleanup",
                    entityId = projectId,
                    action = "UPDATE",
                    beforeJson = null,
                    afterJson = """{"applied":${plan.ops.size},"skipped":${plan.skipped.size},"effect":"${plan.effect}"}""",
                    nowMillis = now,
                    kind = "cleanup",
                    actor = actor,
                    undoable = false
                )
            }
        }
        return CleanupExecutionResult(plan.ops.size, plan.skipped, plan.effect)
    }

    // === Stayar v2 Periods, Settlement Plans, Edge Toggle & Period Lock/Unlock (§6) ===

    suspend fun createOrUpdatePeriod(
        projectId: String,
        id: String?,
        rangeFrom: String,
        rangeTo: String
    ): DomainPeriod {
        val df = rangeFrom.trim()
        val dt = rangeTo.trim()
        if (df.isNotEmpty() && !JalaliCalendar.isValidGregIso(df)) error(DomainStrings.V_BAD_DATE)
        if (dt.isNotEmpty() && !JalaliCalendar.isValidGregIso(dt)) error(DomainStrings.V_BAD_DATE)
        if (df.isNotEmpty() && dt.isNotEmpty() && df > dt) error(DomainStrings.V_DATE_ORDER)
        val perId = id?.trim()?.takeIf { it.isNotEmpty() } ?: DomainConstants.makeId("per")
        val actor = activeOperator()

        return db.withTransaction {
            val existing = dao.getPeriods(projectId)
            val cur = existing.find { it.id == perId }?.toDomain()
            if (cur?.status == "locked") error(DomainStrings.PERIOD_LOCK_MSG)

            val overlaps = existing.any { other ->
                other.id != perId &&
                    (other.rangeFrom.isBlank() || dt.isBlank() || other.rangeFrom <= dt) &&
                    (other.rangeTo.isBlank() || df.isBlank() || other.rangeTo >= df)
            }
            if (overlaps) error(DomainStrings.V_PERIOD_OVERLAP)

            val now = System.currentTimeMillis()
            val domain = DomainPeriod(
                id = perId,
                projectId = projectId,
                rangeFrom = df,
                rangeTo = dt,
                status = cur?.status ?: "open",
                paramsSnapshot = cur?.paramsSnapshot,
                settledAt = cur?.settledAt,
                lockedAt = cur?.lockedAt,
                lockedBy = cur?.lockedBy,
                seq = nextSeq(cur?.seq ?: 0L),
                createdAt = cur?.createdAt?.takeIf { it > 0L } ?: now,
                updatedAt = now,
                createdBy = cur?.createdBy?.ifBlank { actor.first } ?: actor.first
            )
            dao.upsertPeriod(domain.toEntity())
            domain
        }
    }

    suspend fun createSettlementPlan(
        projectId: String,
        periodId: String,
        method: String = "peer",
        todayIso: String = JalaliCalendar.todayGregIso()
    ): StayarHealthAndSettlement.PlannedSettlement {
        val agg = getProjectAggregate(projectId) ?: error("پروژه یافت نشد")
        val period = agg.periods.find { it.id == periodId }
            ?: DomainPeriod(id = periodId, projectId = projectId, rangeFrom = agg.project.rangeFrom, rangeTo = agg.project.rangeTo)
        if (period.status == "locked") error(DomainStrings.PERIOD_LOCK_MSG)

        val range = DateRangeFilter(period.rangeFrom, period.rangeTo)
        val params = period.paramsSnapshot ?: StayarEngine.makeParamsSnapshot(agg.project, agg.users)
        val basis = StayarHealthAndSettlement.computeBasis(agg, range, params, todayIso)
        val planId = DomainConstants.makeId("pln")
        val planned = StayarHealthAndSettlement.planSettlement(
            projectId = projectId,
            periodId = periodId,
            planId = planId,
            basisResult = basis,
            range = range,
            params = params,
            todayIso = todayIso,
            method = method
        )
        val actor = activeOperator()
        val now = System.currentTimeMillis()
        val stampedPlan = planned.plan.copy(seq = nextSeq(), createdAt = now, updatedAt = now, createdBy = actor.first)

        db.withTransaction {
            if (dao.getPeriod(projectId, periodId) == null) {
                dao.upsertPeriod(period.copy(seq = nextSeq(), createdAt = now, updatedAt = now, createdBy = actor.first).toEntity())
            }
            dao.upsertPlan(stampedPlan.toEntity())
            dao.markOlderPlansSuperseded(projectId, periodId, stampedPlan.id, stampedPlan.id, now)
        }
        return planned.copy(plan = stampedPlan)
    }

    suspend fun toggleSettlementEdge(
        projectId: String,
        planId: String,
        edgeId: String,
        settled: Boolean,
        todayIso: String = JalaliCalendar.todayGregIso()
    ): DomainSettlementPlan {
        val actor = activeOperator()
        return db.withTransaction {
            assertUnlockedTx(projectId)
            val planEntity = dao.getPlan(projectId, planId) ?: error("برنامه تسویه یافت نشد")
            val plan = planEntity.toDomain()
            val period = dao.getPeriod(projectId, plan.periodId)?.toDomain()
            if (period?.status == "locked") error(DomainStrings.PERIOD_LOCK_MSG)

            val edgeIdx = plan.edges.indexOfFirst { it.id == edgeId }
            if (edgeIdx < 0) error("ردیف تسویه یافت نشد")
            val edge = plan.edges[edgeIdx]
            val now = System.currentTimeMillis()
            val range = DateRangeFilter(period?.rangeFrom.orEmpty(), period?.rangeTo.orEmpty())
            val recordDate = StayarHealthAndSettlement.edgeDate(range, todayIso)
            assertUnlockedForDatesTx(projectId, listOf(recordDate))

            val updatedEdge: DomainSettlementEdge
            if (settled) {
                // Idempotent check: already settled or active record with this edgeId exists
                if (edge.settledAt != null && edge.recordId != null) {
                    return@withTransaction plan
                }
                val existingActiveId = when (edge.recordTable) {
                    "transfers" -> dao.getTransfers(projectId).firstOrNull { it.edgeId == edgeId && it.voidedAt == null }?.id
                    "adjustments" -> dao.getAdjustments(projectId).firstOrNull { it.edgeId == edgeId && it.voidedAt == null }?.id
                    "payouts" -> dao.getPayouts(projectId).firstOrNull { it.edgeId == edgeId && it.voidedAt == null }?.id
                    else -> null
                }
                val recId: String
                if (existingActiveId != null) {
                    recId = existingActiveId
                } else {
                    when (edge.kind) {
                        "peer" -> {
                            recId = DomainConstants.makeId("trf")
                            val trf = DomainTransfer(
                                projectId = projectId,
                                id = recId,
                                date = recordDate,
                                fromId = edge.fromId,
                                toId = edge.toId,
                                amount = edge.amount,
                                description = DomainStrings.PEER_SETTLE_DESC,
                                kind = "peer",
                                active = true,
                                createdAt = now,
                                updatedAt = now,
                                edgeId = edgeId,
                                seq = nextSeq(),
                                createdBy = actor.first
                            )
                            dao.upsertTransfer(trf.toEntity())
                            writeAuditTx(projectId, "transfer", recId, "CREATE", null, json.encodeToString(trf), now, kind = "settle", actor = actor)
                        }
                        "fund-in" -> {
                            recId = DomainConstants.makeId("adj")
                            val adj = DomainAdjustment(
                                projectId = projectId,
                                id = recId,
                                date = recordDate,
                                userId = edge.fromId,
                                kind = "settle",
                                amount = edge.amount,
                                description = DomainStrings.FUND_IN_SETTLE_DESC,
                                active = true,
                                createdAt = now,
                                updatedAt = now,
                                edgeId = edgeId,
                                seq = nextSeq(),
                                createdBy = actor.first
                            )
                            dao.upsertAdjustment(adj.toEntity())
                            writeAuditTx(projectId, "adjustment", recId, "CREATE", null, json.encodeToString(adj), now, kind = "settle", actor = actor)
                        }
                        "fund-out-master" -> {
                            recId = DomainConstants.makeId("trf")
                            val trf = DomainTransfer(
                                projectId = projectId,
                                id = recId,
                                date = recordDate,
                                fromId = null,
                                toId = edge.toId,
                                amount = edge.amount,
                                description = DomainStrings.FUND_OUT_DESC,
                                kind = "advance",
                                active = true,
                                createdAt = now,
                                updatedAt = now,
                                edgeId = edgeId,
                                seq = nextSeq(),
                                createdBy = actor.first
                            )
                            dao.upsertTransfer(trf.toEntity())
                            writeAuditTx(projectId, "transfer", recId, "CREATE", null, json.encodeToString(trf), now, kind = "settle", actor = actor)
                        }
                        "fund-out-worker" -> {
                            recId = DomainConstants.makeId("pay")
                            val pay = DomainPayout(
                                projectId = projectId,
                                id = recId,
                                date = recordDate,
                                userId = edge.toId,
                                amount = edge.amount,
                                description = DomainStrings.FUND_OUT_DESC,
                                active = true,
                                createdAt = now,
                                updatedAt = now,
                                payerId = "shared",
                                payoutMode = "staff",
                                method = "cash",
                                edgeId = edgeId,
                                seq = nextSeq(),
                                createdBy = actor.first
                            )
                            dao.upsertPayout(pay.toEntity())
                            writeAuditTx(projectId, "payout", recId, "CREATE", null, json.encodeToString(pay), now, kind = "settle", actor = actor)
                        }
                        else -> error("نوع خط تسویه نامعتبر است")
                    }
                }
                updatedEdge = edge.copy(recordId = recId, settledAt = now, settledBy = actor.first)
            } else {
                // Untick: void matching recordId / edgeId
                when (edge.recordTable) {
                    "transfers" -> dao.getTransfers(projectId)
                        .filter { (it.id == edge.recordId || it.edgeId == edgeId) && it.voidedAt == null }
                        .forEach { t ->
                            dao.setTransferVoided(projectId, t.id, now, now, actor.first)
                            writeAuditTx(projectId, "transfer", t.id, "VOID", json.encodeToString(t.toDomain()), """{"voidedAt":$now}""", now, kind = "settle", actor = actor)
                        }
                    "adjustments" -> dao.getAdjustments(projectId)
                        .filter { (it.id == edge.recordId || it.edgeId == edgeId) && it.voidedAt == null }
                        .forEach { a ->
                            dao.setAdjustmentVoided(projectId, a.id, now, now, actor.first)
                            writeAuditTx(projectId, "adjustment", a.id, "VOID", json.encodeToString(a.toDomain()), """{"voidedAt":$now}""", now, kind = "settle", actor = actor)
                        }
                    "payouts" -> dao.getPayouts(projectId)
                        .filter { (it.id == edge.recordId || it.edgeId == edgeId) && it.voidedAt == null }
                        .forEach { p ->
                            dao.setPayoutVoided(projectId, p.id, now, now, actor.first)
                            writeAuditTx(projectId, "payout", p.id, "VOID", json.encodeToString(p.toDomain()), """{"voidedAt":$now}""", now, kind = "settle", actor = actor)
                        }
                }
                updatedEdge = edge.copy(recordId = null, settledAt = null, settledBy = null)
            }

            val nextEdges = plan.edges.toMutableList().apply { set(edgeIdx, updatedEdge) }
            val nextPlan = plan.copy(edges = nextEdges, updatedAt = now, seq = nextSeq(plan.seq))
            dao.upsertPlan(nextPlan.toEntity())

            if (period != null && period.status != "locked") {
                val allSettled = nextEdges.isNotEmpty() && nextEdges.all { it.settledAt != null }
                val nextPeriodStatus = if (allSettled) "settled" else "open"
                val nextSettledAt = if (allSettled) now else null
                if (period.status != nextPeriodStatus) {
                    dao.upsertPeriod(
                        period.copy(
                            status = nextPeriodStatus,
                            settledAt = nextSettledAt,
                            updatedAt = now,
                            seq = nextSeq(period.seq)
                        ).toEntity()
                    )
                }
            }
            nextPlan
        }
    }

    suspend fun lockPeriod(projectId: String, periodId: String, confirmationText: String): DomainPeriod {
        if (confirmationText.trim() != "قفل") {
            error("برای قفل کردن دوره، عبارت دقیق «قفل» را تایپ کنید")
        }
        createBackupSnapshot("lock", "پیش از قفل دوره")
        val actor = activeOperator()

        return db.withTransaction {
            val proj = dao.getProject(projectId)?.toDomain() ?: error("پروژه یافت نشد")
            val users = dao.getUsers(projectId).map { it.toDomain() }
            val cur = dao.getPeriod(projectId, periodId)?.toDomain()
                ?: DomainPeriod(id = periodId, projectId = projectId, rangeFrom = proj.rangeFrom, rangeTo = proj.rangeTo)
            if (cur.status == "locked") return@withTransaction cur

            val now = System.currentTimeMillis()
            val frozenParams = cur.paramsSnapshot ?: StayarEngine.makeParamsSnapshot(proj, users)
            val locked = cur.copy(
                status = "locked",
                paramsSnapshot = frozenParams,
                lockedAt = now,
                lockedBy = actor.second,
                updatedAt = now,
                createdAt = cur.createdAt.takeIf { it > 0L } ?: now,
                seq = nextSeq(cur.seq)
            )
            dao.upsertPeriod(locked.toEntity())
            writeAuditTx(
                projectId = projectId,
                entity = "period",
                entityId = periodId,
                action = "UPDATE",
                beforeJson = json.encodeToString(cur),
                afterJson = json.encodeToString(locked),
                nowMillis = now,
                kind = "lock",
                actor = actor,
                undoable = false
            )
            locked
        }
    }

    suspend fun unlockPeriod(projectId: String, periodId: String, confirmationText: String): DomainPeriod {
        if (confirmationText.trim() != "باز کردن") {
            error("برای باز کردن دوره، عبارت دقیق «باز کردن» را تایپ کنید")
        }
        createBackupSnapshot("unlock", "پیش از باز کردن دوره")
        val actor = activeOperator()

        return db.withTransaction {
            val cur = dao.getPeriod(projectId, periodId)?.toDomain() ?: error("دوره یافت نشد")
            val now = System.currentTimeMillis()
            val unlocked = cur.copy(
                status = "open",
                lockedAt = null,
                lockedBy = null,
                updatedAt = now,
                seq = nextSeq(cur.seq)
            )
            dao.upsertPeriod(unlocked.toEntity())
            writeAuditTx(
                projectId = projectId,
                entity = "period",
                entityId = periodId,
                action = "UPDATE",
                beforeJson = json.encodeToString(cur),
                afterJson = json.encodeToString(unlocked),
                nowMillis = now,
                kind = "unlock",
                actor = actor,
                undoable = false
            )
            unlocked
        }
    }

    // === 4-Step Atomic Settlement Wizard Commit (legacy compatible) ===

    data class SettlementActionSettle(val userId: String, val amount: Long, val date: String)
    data class SettlementActionPeer(val fromId: String, val toId: String, val amount: Long, val date: String)

    suspend fun commitSettlementWizard(
        projectId: String,
        profitBasis: String,
        rangeFrom: String,
        rangeTo: String,
        settleAdjustments: List<SettlementActionSettle>,
        peerTransfers: List<SettlementActionPeer>,
        lockPeriod: Boolean
    ): List<String> {
        val actor = activeOperator()
        return db.withTransaction {
            assertUnlockedTx(projectId)
            val cur = dao.getProject(projectId) ?: error("پروژه مورد نظر یافت نشد")
            val now = System.currentTimeMillis()
            val createdIds = ArrayList<String>()

            val validBasis = if (profitBasis == "commitment") "commitment" else "cash"
            dao.upsertProject(cur.copy(profitBasis = validBasis, rangeFrom = rangeFrom, rangeTo = rangeTo, updatedAt = now, seq = nextSeq(cur.seq)))

            for (sa in settleAdjustments) {
                val u = dao.getUser(projectId, sa.userId)
                if (u?.type != "master") error("تسویه نقدی فقط برای اوستا ثبت می‌شود")
                val amt = validatePositiveAmount(sa.amount)
                val id = DomainConstants.makeId("adj")
                val row = DomainAdjustment(
                    projectId = projectId,
                    id = id,
                    date = sa.date,
                    userId = sa.userId,
                    kind = "settle",
                    amount = amt,
                    description = DomainStrings.FUND_IN_SETTLE_DESC,
                    active = true,
                    createdAt = now,
                    updatedAt = now,
                    voidedAt = null,
                    seq = nextSeq(),
                    createdBy = actor.first
                )
                dao.upsertAdjustment(row.toEntity())
                createdIds.add("adjustment:$id")
                writeAuditTx(
                    projectId = projectId,
                    entity = "adjustment",
                    entityId = id,
                    action = "CREATE",
                    beforeJson = null,
                    afterJson = json.encodeToString(row),
                    nowMillis = now,
                    kind = "settle",
                    actor = actor
                )
            }

            for (pt in peerTransfers) {
                if (pt.fromId == pt.toId) error(DomainStrings.V_SAME_PEER)
                val amt = validatePositiveAmount(pt.amount)
                val id = DomainConstants.makeId("trf")
                val row = DomainTransfer(
                    projectId = projectId,
                    id = id,
                    date = pt.date,
                    fromId = pt.fromId,
                    toId = pt.toId,
                    amount = amt,
                    description = DomainStrings.PEER_SETTLE_DESC,
                    kind = "peer",
                    active = true,
                    createdAt = now,
                    updatedAt = now,
                    voidedAt = null,
                    seq = nextSeq(),
                    createdBy = actor.first
                )
                dao.upsertTransfer(row.toEntity())
                createdIds.add("transfer:$id")
                writeAuditTx(
                    projectId = projectId,
                    entity = "transfer",
                    entityId = id,
                    action = "CREATE",
                    beforeJson = null,
                    afterJson = json.encodeToString(row),
                    nowMillis = now,
                    kind = "settle",
                    actor = actor
                )
            }

            if (lockPeriod) {
                dao.upsertProject(cur.copy(profitBasis = validBasis, rangeFrom = rangeFrom, rangeTo = rangeTo, locked = true, updatedAt = now, seq = nextSeq(cur.seq)))
            }

            createdIds
        }
    }

    // === Attachments ===

    suspend fun saveAttachmentFromBytes(
        projectId: String,
        ownerType: String,
        ownerId: String,
        rawBytes: ByteArray
    ): DomainAttachment {
        val domainAtt = attachmentStorage.saveImageBytes(projectId, ownerType, ownerId, rawBytes)
        dao.upsertAttachment(domainAtt.toEntity())
        return domainAtt
    }

    suspend fun saveAttachmentFromUri(
        projectId: String,
        ownerType: String,
        ownerId: String,
        uri: Uri
    ): DomainAttachment {
        val domainAtt = attachmentStorage.saveImageFromUri(context, projectId, ownerType, ownerId, uri)
        dao.upsertAttachment(domainAtt.toEntity())
        return domainAtt
    }

    fun readAttachmentBytes(relativePath: String): ByteArray? =
        attachmentStorage.readBytes(relativePath)

    suspend fun deleteAttachment(projectId: String, attachmentId: String, relativePath: String) {
        dao.deleteAttachment(projectId, attachmentId)
        attachmentStorage.deleteFile(relativePath)
    }

    data class StorageStats(
        val dbBytes: Long,
        val attachmentBytes: Long,
        val totalBytes: Long,
        val quotaBytes: Long,
        val attachmentCount: Int,
        val orphanFileCount: Int,
        val orphanBytes: Long
    )

    suspend fun getStorageStats(): StorageStats {
        val projects = dao.getAllProjects()
        val referenced = LinkedHashSet<String>()
        var count = 0
        for (p in projects) {
            for (att in dao.getAttachments(p.id)) {
                referenced.add(att.relativePath)
                count++
            }
        }
        val dbFile = context.getDatabasePath("stayar_ledger.db")
        val walFile = java.io.File(dbFile.path + "-wal")
        val shmFile = java.io.File(dbFile.path + "-shm")
        val dbBytes = listOf(dbFile, walFile, shmFile)
            .filter { it.exists() }
            .sumOf { it.length() }
        val attBytes = attachmentStorage.totalDiskBytes()
        val orphanFiles = attachmentStorage.listOrphanBlobFiles(referenced)
        val orphanBytes = orphanFiles.sumOf { it.length() }
        val statFs = runCatching { android.os.StatFs(context.filesDir.path) }.getOrNull()
        val availablePlusUsed = statFs?.let { it.availableBytes + dbBytes + attBytes } ?: (512L * 1024L * 1024L)
        val quotaBytes = minOf(availablePlusUsed, 512L * 1024L * 1024L).coerceAtLeast(32L * 1024L * 1024L)
        return StorageStats(
            dbBytes = dbBytes,
            attachmentBytes = attBytes,
            totalBytes = dbBytes + attBytes,
            quotaBytes = quotaBytes,
            attachmentCount = count,
            orphanFileCount = orphanFiles.size,
            orphanBytes = orphanBytes
        )
    }

    suspend fun cleanOrphanAttachments(): Int {
        val projects = dao.getAllProjects()
        val referenced = projects.flatMap { dao.getAttachments(it.id) }.map { it.relativePath }.toSet()
        return attachmentStorage.deleteOrphanBlobs(referenced)
    }

    suspend fun getRevertConflicts(projectId: String, auditId: String): List<DomainAuditEntry> {
        val target = dao.getAuditEntry(projectId, auditId)?.toDomain() ?: return emptyList()
        val allEntries = dao.getAuditLog(projectId).map { it.toDomain() }
        return StayarDomainHelpers.revertConflicts(target, allEntries)
    }

    // === Snapshots & Backup / Restore (Format=2 ZIP, AES-256-GCM, Legacy JSON) ===

    suspend fun createBackupSnapshot(kind: String, label: String): BackupSnapshotSummary {
        val all = getAllProjectAggregates()
        val (stateJson, contentSha) = BackupManager.buildJsonBackupAndContentSha(all)
        return snapshotStore.createSnapshot(kind, label, stateJson, contentSha)
    }

    fun listBackupSnapshots(limit: Int = 10): List<BackupSnapshotSummary> =
        snapshotStore.listSnapshots(limit)

    suspend fun exportFullJson(): String {
        val all = getAllProjectAggregates()
        prefsStore.setLastBackupAt(System.currentTimeMillis())
        return BackupManager.buildJsonBackup(all)
    }

    suspend fun exportProjectJson(projectId: String): String {
        val agg = getProjectAggregate(projectId) ?: error("پروژه مورد نظر برای پشتیبان‌گیری یافت نشد")
        prefsStore.setLastBackupAt(System.currentTimeMillis())
        return BackupManager.buildJsonBackup(listOf(agg))
    }

    suspend fun exportFullZipBytes(password: String = ""): ByteArray {
        val all = getAllProjectAggregates()
        if (all.isEmpty()) error("هیچ پروژه‌ای برای پشتیبان‌گیری یافت نشد")
        prefsStore.setLastBackupAt(System.currentTimeMillis())
        return BackupManager.buildZipBackupBytes(all, attachmentStorage, password)
    }

    suspend fun exportProjectZipBytes(projectId: String, password: String = ""): ByteArray {
        val agg = getProjectAggregate(projectId) ?: error("پروژه مورد نظر برای پشتیبان‌گیری یافت نشد")
        prefsStore.setLastBackupAt(System.currentTimeMillis())
        return BackupManager.buildZipBackupBytes(listOf(agg), attachmentStorage, password)
    }

    fun dryRunBackup(bytes: ByteArray, fileName: String, password: String = ""): BackupManager.ParsedBackupResult =
        BackupManager.parseAndValidateBackupBytes(bytes, fileName, password)

    suspend fun buildBackupDiffPreview(
        incomingProjects: List<ProjectAggregate>,
        mergeMode: Boolean
    ): BackupManager.BackupDiffPreview {
        val current = getAllProjectAggregates()
        return BackupManager.buildDiffPreview(current, incomingProjects, mergeMode)
    }

    data class RestoreResult(
        val activeProjectId: String,
        val safetySnapshotId: String?,
        val importedProjectsCount: Int
    )

    suspend fun applyBackupRestore(
        bytes: ByteArray,
        fileName: String,
        password: String = "",
        restoreMode: String = "replace_all"
    ): RestoreResult {
        val parsed = BackupManager.parseAndValidateBackupBytes(bytes, fileName, password)
        if (!parsed.valid || parsed.projects.isEmpty()) {
            error(parsed.errors.joinToString(" ، ").ifEmpty { "فایل پشتیبان نامعتبر است" })
        }

        return if (restoreMode == "merge_project") {
            val activeId = mergeImportedProject(parsed.projects.first(), parsed.attachmentBytesByZipPath)
            RestoreResult(activeId, null, 1)
        } else {
            val safety = replaceWholeStateWithSafetyCopy(parsed.projects, parsed.attachmentBytesByZipPath)
            RestoreResult(safety.second, safety.first, parsed.projects.size)
        }
    }

    suspend fun restoreSnapshot(snapshotId: String): RestoreResult {
        val payload = snapshotStore.readSnapshotPayload(snapshotId)
            ?: error("نسخه پشتیبان یافت نشد")
        val valRes = StayarEngine.normalizeAndValidateBackupPayload(payload)
        if (!valRes.valid || valRes.projects.isEmpty()) {
            error(valRes.errors.joinToString(" | ").ifEmpty { "نسخه پشتیبان نامعتبر است" })
        }
        val safety = replaceWholeStateWithSafetyCopy(valRes.projects, emptyMap())
        return RestoreResult(safety.second, safety.first, valRes.projects.size)
    }

    /**
     * Replaces entire DB inside one transaction AFTER creating & verifying an emergency safety copy.
     * Returns Pair(safetySnapshotId, nextActiveProjectId).
     */
    suspend fun replaceWholeStateWithSafetyCopy(
        projectsToImport: List<ProjectAggregate>,
        attachmentBytesByZipPath: Map<String, ByteArray> = emptyMap()
    ): Pair<String, String> {
        require(projectsToImport.isNotEmpty()) { "فهرست پروژه‌های بازیابی خالی است" }

        // 1. Mandatory safety copy first — ABORT if creation or readback verification fails!
        val safety = runCatching {
            val existing = dao.getAllProjects().mapNotNull { getProjectAggregate(it.id) }
            val stateJson = BackupManager.buildJsonBackup(existing)
            val created = snapshotStore.createSnapshot("recovery", "نسخه اضطراری پیش از بازیابی کامل", stateJson)
            val verified = snapshotStore.readSnapshotPayload(created.id)
            if (verified.isNullOrEmpty()) error("نسخه اضطراری خالی است")
            created
        }.getOrElse {
            error("ساخت نسخه ایمنی اضطراری ناموفق بود؛ عملیات بازیابی متوقف شد.")
        }

        // 2. Replace Room state inside a single atomic transaction
        val nextActive = projectsToImport.first().project.id
        db.withTransaction {
            dao.deleteAllProjects()
            for (agg in projectsToImport) {
                insertProjectAggregateTx(agg)
            }
        }

        // 3. Sync disk attachments AFTER DB commit succeeds
        attachmentStorage.deleteAllAttachments()
        if (attachmentBytesByZipPath.isNotEmpty()) {
            val allAttachments = projectsToImport.flatMap { it.attachments }
            attachmentStorage.restoreFromZip(attachmentBytesByZipPath, allAttachments)
        }

        prefsStore.setActiveProjectId(nextActive)
        return safety.id to nextActive
    }

    suspend fun mergeImportedProject(
        project: ProjectAggregate,
        attachmentBytesByZipPath: Map<String, ByteArray> = emptyMap()
    ): String {
        if (dao.getAllProjects().size >= DomainConstants.MAX_PROJECTS) {
            error(DomainStrings.V_MAX_PROJECTS)
        }
        val newId = "${project.project.id}_${java.lang.Long.toString(System.currentTimeMillis(), 36)}".take(64)

        val remappedAttachments = ArrayList<DomainAttachment>()
        val remappedBytes = LinkedHashMap<String, ByteArray>()
        for (att in project.attachments) {
            val oldZipRel = "attachments/${att.relativePath.removePrefix("attachments/")}"
            val rawBytes = attachmentBytesByZipPath[oldZipRel] ?: continue
            val newAttId = DomainConstants.makeId("att")
            val newRel = "attachments/$newId/$newAttId.jpg"
            remappedBytes[newRel] = rawBytes
            remappedAttachments.add(
                att.copy(
                    id = newAttId,
                    projectId = newId,
                    relativePath = newRel,
                    sha256 = AttachmentStorage.sha256Hex(rawBytes),
                    size = rawBytes.size.toLong()
                )
            )
        }

        val remapped = project.copy(
            project = project.project.copy(
                id = newId,
                name = "${project.project.name} (بازیابی)".take(80)
            ),
            users = project.users.map { it.copy(projectId = newId) },
            categories = project.categories.map { it.copy(projectId = newId) },
            wages = project.wages.map { it.copy(projectId = newId) },
            attendance = project.attendance.map { it.copy(projectId = newId) },
            expenses = project.expenses.map { it.copy(projectId = newId) },
            receipts = project.receipts.map { it.copy(projectId = newId) },
            payouts = project.payouts.map { it.copy(projectId = newId) },
            transfers = project.transfers.map { it.copy(projectId = newId) },
            adjustments = project.adjustments.map { it.copy(projectId = newId) },
            auditLog = emptyList(),
            attachments = remappedAttachments,
            periods = project.periods.map { it.copy(projectId = newId) },
            plans = project.plans.map { it.copy(projectId = newId) }
        )

        db.withTransaction {
            insertProjectAggregateTx(remapped)
        }
        if (remappedBytes.isNotEmpty()) {
            attachmentStorage.restoreFromZip(remappedBytes, remappedAttachments)
        }
        prefsStore.setActiveProjectId(newId)
        return newId
    }

    companion object {
        const val SANDBOX_TOUR_PROJECT_ID = "prj_sandbox_tour"
        private val AGGREGATE_TABLES = arrayOf(
            "projects", "users", "wages", "attendance", "categories",
            "expenses", "receipts", "payouts", "transfers", "adjustments",
            "audit_log", "attachments", "periods", "plans"
        )

        fun createInMemoryForTesting(context: Context, sandboxDir: java.io.File): Pair<StayarRepository, () -> Unit> {
            StayarDatabase.resetInstanceForTesting()
            sandboxDir.mkdirs()
            val db = StayarDatabase.buildDatabase(context, inMemory = true, allowMainThread = true)
            val prefsStore = AppPrefsStore.createForTestFile(java.io.File(sandboxDir, "prefs.preferences_pb"))
            val repo = StayarRepository(
                context = context,
                db = db,
                prefsStore = prefsStore,
                attachmentStorage = AttachmentStorage(sandboxDir),
                snapshotStore = BackupSnapshotStore(sandboxDir)
            )
            val cleanup: () -> Unit = {
                runCatching { db.close() }
                sandboxDir.deleteRecursively()
                StayarDatabase.resetInstanceForTesting()
            }
            return repo to cleanup
        }
    }
}
