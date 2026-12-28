package com.workshop.ledger.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.workshop.ledger.data.AppPrefsStore
import com.workshop.ledger.data.StayarRepository
import com.workshop.ledger.domain.AppPrefs
import com.workshop.ledger.domain.DomainAttendance
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainHoliday
import com.workshop.ledger.domain.DomainOperator
import com.workshop.ledger.domain.DomainPeriod
import com.workshop.ledger.domain.DomainSettlementPlan
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ParamsSnapshot
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.StayarDomainHelpers
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.domain.StayarHealthAndSettlement
import com.workshop.ledger.domain.TourState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

@Stable
class StayarViewModel(
    application: Application,
    private val repo: StayarRepository
) : AndroidViewModel(application) {

    constructor(application: Application) : this(application, StayarRepository(application))

    private val stateLock = Any()
    private val initialSnapshot = StayarUiState()
    private val _uiState = MutableStateFlow(initialSnapshot)
    val uiState: StateFlow<StayarUiState> = _uiState.asStateFlow()

    private val _dataState = MutableStateFlow(initialSnapshot.toDataState())
    val dataState: StateFlow<StayarDataState> = _dataState.asStateFlow()

    private val _navState = MutableStateFlow(initialSnapshot.toNavState())
    val navState: StateFlow<StayarNavState> = _navState.asStateFlow()

    private val _chromeState = MutableStateFlow(initialSnapshot.toChromeState())
    val chromeState: StateFlow<StayarChromeState> = _chromeState.asStateFlow()

    private val _tourState = MutableStateFlow(initialSnapshot.toTourUiState())
    val tourState: StateFlow<StayarTourUiState> = _tourState.asStateFlow()

    private val _toastState = MutableStateFlow(initialSnapshot.toast)
    val toastState: StateFlow<ToastBannerState?> = _toastState.asStateFlow()

    private val _saveState = MutableStateFlow(initialSnapshot.toSaveState())
    val saveState: StateFlow<StayarSaveState> = _saveState.asStateFlow()

    private val _attendanceDraftsState = MutableStateFlow(initialSnapshot.toAttendanceDraftState())
    val attendanceDraftsState: StateFlow<AttendanceDraftState> = _attendanceDraftsState.asStateFlow()

    private val _celebrateUserIdState = MutableStateFlow(initialSnapshot.celebrateUserId)
    val celebrateUserIdState: StateFlow<String?> = _celebrateUserIdState.asStateFlow()

    private val _healthReportV2State = MutableStateFlow<StayarHealthAndSettlement.HealthReportV2?>(null)
    val healthReportV2State: StateFlow<StayarHealthAndSettlement.HealthReportV2?> = _healthReportV2State.asStateFlow()

    private inline fun updateUiState(transform: (StayarUiState) -> StayarUiState) {
        synchronized(stateLock) {
            val prev = _uiState.value
            val next = transform(prev)
            if (next == prev) return
            _uiState.value = next
            val nextData = next.toDataState()
            if (nextData != _dataState.value) _dataState.value = nextData
            val nextNav = next.toNavState()
            if (nextNav != _navState.value) _navState.value = nextNav
            val nextChrome = next.toChromeState()
            if (nextChrome != _chromeState.value) _chromeState.value = nextChrome
            val nextTour = next.toTourUiState()
            if (nextTour != _tourState.value) _tourState.value = nextTour
            if (next.toast != _toastState.value) _toastState.value = next.toast
            val nextSave = next.toSaveState()
            if (nextSave != _saveState.value) _saveState.value = nextSave
            val nextDrafts = next.toAttendanceDraftState()
            if (nextDrafts != _attendanceDraftsState.value) _attendanceDraftsState.value = nextDrafts
            if (next.celebrateUserId != _celebrateUserIdState.value) _celebrateUserIdState.value = next.celebrateUserId
        }
    }

    private data class PendingAttendanceCheck(
        val projectId: String,
        val userId: String,
        val writeToken: Long,
        val baselineEntitled: Long,
        val auditId: String? = null
    )

    private data class HealthCheckRequest(
        val agg: ProjectAggregate,
        val params: ParamsSnapshot,
        val computed: StayarEngine.ComputeResult,
        val resolvedAtt: StayarEngine.ResolvedAttendance,
        val immediate: Boolean,
        val flushSeq: Long = 0L
    )

    private var aggregateJob: Job? = null
    private var saveStatusResetJob: Job? = null
    private var celebrateJob: Job? = null
    private var observedProjectId: String? = null
    private var draftProjectId: String? = null
    private var lastEntitledByUser: Map<String, Long> = emptyMap()
    private var lastComputedProjectId: String? = null
    private var lastComputedAuditIds: Set<String> = emptySet()
    private val pendingAttendanceLock = Any()
    private val pendingAttendanceChecks = LinkedHashMap<Pair<String, String>, PendingAttendanceCheck>()
    private var attendanceWriteSeq: Long = 0L
    private var lastBackgroundedAtMs: Long = 0L
    private var lastInteractionAtMs: Long = System.currentTimeMillis()
    private var lastSaveAction: (() -> Unit)? = null
    private val tourMutex = Mutex()
    // Main-confined tour lane: every step is committed to prefs before the UI publishes it.
    private var tourLaneEpoch: Long = 0L
    private var tourLaneRunning: Boolean = false
    private var pendingCoachTarget: Int? = null
    private val healthRequests = MutableStateFlow<HealthCheckRequest?>(null)
    private val healthFlushSeq = AtomicLong(0L)
    private var lastHealthProjectId: String? = null
    private val healthEvalLock = Any()
    private var lastEvaluatedAgg: ProjectAggregate? = null
    private var lastEvaluatedComputed: StayarEngine.ComputeResult? = null
    internal val healthCheckEvalCount = AtomicInteger(0)

    private data class TourVerificationPrefsKey(
        val hasMultipleRecentProjects: Boolean,
        val confidential: Boolean,
        val hasLastExport: Boolean
    )

    private fun AppPrefs.toTourVerificationKey(): TourVerificationPrefsKey = TourVerificationPrefsKey(
        hasMultipleRecentProjects = recentProjectIds.size > 1,
        confidential = confidential,
        hasLastExport = lastExport != null
    )

    private var lastTourAgg: ProjectAggregate? = null
    private var lastTourPrefsKey: TourVerificationPrefsKey? = null
    private var lastTourSignals: Set<String>? = null
    private var lastVerifiedTourSteps: Set<Int> = emptySet()
    internal val verifiedTourEvalCount = AtomicInteger(0)

    private fun computeVerifiedTourStepsCached(
        agg: ProjectAggregate?,
        prefs: AppPrefs,
        signals: Set<String>
    ): Set<Int> {
        if (agg == null) {
            lastTourAgg = null
            lastTourPrefsKey = null
            lastTourSignals = null
            lastVerifiedTourSteps = emptySet()
            return emptySet()
        }
        val key = prefs.toTourVerificationKey()
        if (lastTourAgg === agg && lastTourPrefsKey == key && lastTourSignals == signals) {
            return lastVerifiedTourSteps
        }
        verifiedTourEvalCount.incrementAndGet()
        val computed = DomainConstants.computeVerifiedTourSteps(agg, prefs, signals)
        lastTourAgg = agg
        lastTourPrefsKey = key
        lastTourSignals = signals
        lastVerifiedTourSteps = computed
        return computed
    }

    @Volatile
    private var snapshotsLoaded: Boolean = false
    private var snapshotsLoadJob: Job? = null

    fun ensureBackupSnapshotsLoaded() {
        if (snapshotsLoaded || snapshotsLoadJob?.isActive == true) return
        snapshotsLoadJob = viewModelScope.launch {
            val snaps = runCatching {
                withContext(Dispatchers.IO) { repo.listBackupSnapshots() }
            }.getOrNull() ?: return@launch
            snapshotsLoaded = true
            updateUiState { it.copy(snapshots = snaps) }
        }
    }

    @Volatile
    private var suppressNextAutoLock: Boolean = false

    init {
        startHealthCheckPipeline()
        initializeAndObserve()
    }

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private fun startHealthCheckPipeline() {
        viewModelScope.launch {
            healthRequests
                .filterNotNull()
                .distinctUntilChanged { old, new ->
                    old.agg == new.agg &&
                        old.computed == new.computed &&
                        old.immediate == new.immediate &&
                        old.flushSeq == new.flushSeq
                }
                .debounce { req -> if (req.immediate) 0L else 500L }
                .mapLatest { req ->
                    val alreadyFresh = synchronized(healthEvalLock) {
                        lastEvaluatedAgg == req.agg && lastEvaluatedComputed == req.computed
                    }
                    if (alreadyFresh) return@mapLatest null
                    healthCheckEvalCount.incrementAndGet()
                    val reportV2 = StayarHealthAndSettlement.sanityCheckV2(
                        agg = req.agg,
                        params = req.params,
                        computed = req.computed,
                        preResolved = req.resolvedAtt
                    )
                    Triple(req.agg, req.computed, reportV2)
                }
                .flowOn(Dispatchers.Default)
                .collect { result ->
                    if (result == null) return@collect
                    val (checkedAgg, checkedComputed, healthV2) = result
                    if (observedProjectId != null && checkedAgg.project.id != observedProjectId) return@collect
                    synchronized(healthEvalLock) {
                        lastEvaluatedAgg = checkedAgg
                        lastEvaluatedComputed = checkedComputed
                    }
                    _healthReportV2State.value = healthV2
                    updateUiState { state ->
                        if (state.activeAggregate?.project?.id != checkedAgg.project.id) {
                            state
                        } else {
                            state.copy(
                                healthBadgeCount = healthV2.badgeCount,
                                healthReport = healthV2.toSanityCheckReport(),
                                healthReportV2 = healthV2
                            )
                        }
                    }
                }
        }
    }

    fun ensureHealthReportFresh() {
        val req = healthRequests.value ?: return
        val alreadyFresh = synchronized(healthEvalLock) {
            lastEvaluatedAgg == req.agg && lastEvaluatedComputed == req.computed
        }
        if (alreadyFresh && _healthReportV2State.value != null) return
        healthRequests.value = req.copy(
            immediate = true,
            flushSeq = healthFlushSeq.incrementAndGet()
        )
    }

    private fun initializeAndObserve() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repo.ensureBootstrapped()
                val prjs = repo.listProjects()
                val prefs = repo.getAppPrefs()
                var activeId = prefs.activeProjectId
                if (prjs.none { it.id == activeId } && prjs.isNotEmpty()) {
                    activeId = prjs.first().id
                    repo.setActiveProjectId(activeId)
                }
                prjs to prefs
            }.let { (prjs, prefs) ->
                val activeId = prefs.activeProjectId?.takeIf { id -> prjs.any { it.id == id } }
                    ?: prjs.firstOrNull()?.id
                val lockEnabled = prefs.hasPin || prefs.biometricEnabled
                val activeProj = prjs.firstOrNull { it.id == activeId }
                val restoredCoachIdx = if (prefs.tourState.status == "in-progress" && activeProj?.isSandbox == true) {
                    (prefs.tourState.step - 1).coerceIn(0, DomainConstants.OB_STEPS.lastIndex)
                } else {
                    null
                }
                val restoredNav = if (restoredCoachIdx != null) {
                    NavKey.fromId(DomainConstants.OB_STEPS[restoredCoachIdx].targetNav)
                } else {
                    NavKey.fromId(prefs.activeNavId)
                }
                val showChooser = !prefs.onboardingCompleted &&
                    !prefs.preTourIntroSeen &&
                    prefs.tourState.status != "in-progress" &&
                    prefs.tourState.status != "done" &&
                    activeProj?.isSandbox != true &&
                    prjs.size == 1 &&
                    prjs.first().id == "prj_sample"
                updateUiState {
                    it.copy(
                        projects = prjs,
                        appPrefs = prefs,
                        privacyMode = prefs.confidential,
                        unlockedSession = !lockEnabled,
                        activeNav = restoredNav,
                        coachStepIndex = restoredCoachIdx,
                        showFirstLaunchChooser = showChooser
                    )
                }
                if (activeId != null) {
                    startObservingAggregate(activeId)
                } else {
                    updateUiState { it.copy(isLoading = false) }
                }
                if (restoredNav == NavKey.SETTINGS) {
                    ensureBackupSnapshotsLoaded()
                }
            }

            launch {
                repo.prefsFlow
                    .distinctUntilChanged()
                    .collectLatest { prefs ->
                        val lockEnabled = prefs.hasPin || prefs.biometricEnabled
                        updateUiState { state ->
                            val activeIsSandbox = state.activeAggregate?.project?.isSandbox == true
                            val nextShowChooser = !prefs.onboardingCompleted &&
                                !prefs.preTourIntroSeen &&
                                prefs.tourState.status != "in-progress" &&
                                prefs.tourState.status != "done" &&
                                state.coachStepIndex == null &&
                                !activeIsSandbox &&
                                state.projects.size == 1 &&
                                state.projects.first().id == "prj_sample"
                            state.copy(
                                appPrefs = prefs,
                                privacyMode = prefs.confidential,
                                unlockedSession = if (!lockEnabled) true else state.unlockedSession,
                                showFirstLaunchChooser = nextShowChooser,
                                verifiedTourSteps = computeVerifiedTourStepsCached(
                                    state.activeAggregate,
                                    prefs,
                                    state.tutorialSessionSignals
                                )
                            )
                        }
                        val targetId = prefs.activeProjectId
                        if (!targetId.isNullOrBlank() && targetId != observedProjectId) {
                            startObservingAggregate(targetId)
                        }
                    }
            }

            launch {
                repo.observeProjects().collectLatest { projects ->
                    updateUiState { it.copy(projects = projects) }
                    val curPrefsId = _uiState.value.appPrefs.activeProjectId
                    if (projects.isNotEmpty() && !curPrefsId.isNullOrBlank() && projects.none { it.id == curPrefsId }) {
                        // Atomic CAS after confirming project really gone; prefsFlow drives startObservingAggregate.
                        withContext(Dispatchers.IO) {
                            if (repo.listProjects().none { it.id == curPrefsId }) {
                                repo.compareAndSetActiveProjectId(curPrefsId, projects.first().id)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startObservingAggregate(projectId: String) {
        val switchingProject = observedProjectId != projectId
        observedProjectId = projectId
        if (switchingProject) {
            synchronized(pendingAttendanceLock) {
                lastEntitledByUser = emptyMap()
                lastComputedProjectId = null
                lastComputedAuditIds = emptySet()
                pendingAttendanceChecks.keys.removeAll { it.first != projectId }
            }
            lastHealthProjectId = null
            synchronized(healthEvalLock) {
                lastEvaluatedAgg = null
                lastEvaluatedComputed = null
            }
            healthRequests.value = null
            _healthReportV2State.value = null
        }
        if (draftProjectId != projectId) {
            draftProjectId = projectId
            updateUiState {
                it.copy(
                    attendanceDraftChanges = emptyMap(),
                    attendanceDraftNotes = emptyMap()
                )
            }
        }
        aggregateJob?.cancel()
        aggregateJob = viewModelScope.launch {
            var lastComputedAgg: ProjectAggregate? = null
            var lastComputedData: Triple<ParamsSnapshot, StayarEngine.ResolvedAttendance, StayarEngine.ComputeResult>? = null
            repo.observeProjectAggregate(projectId)
                .conflate()
                .catch { e ->
                    showToast(e.message ?: "خطا در بارگذاری داده‌های پروژه", isError = true)
                }
                .collect { agg ->
                    if (observedProjectId != projectId) return@collect
                    if (agg == null) {
                        lastComputedAgg = null
                        lastComputedData = null
                        synchronized(pendingAttendanceLock) {
                            lastEntitledByUser = emptyMap()
                            lastComputedProjectId = null
                            lastComputedAuditIds = emptySet()
                        }
                        lastHealthProjectId = null
                        synchronized(healthEvalLock) {
                            lastEvaluatedAgg = null
                            lastEvaluatedComputed = null
                        }
                        healthRequests.value = null
                        _healthReportV2State.value = null
                        updateUiState {
                            it.copy(
                                isLoading = false,
                                activeAggregate = null,
                                computeResult = null,
                                resolvedAttendance = null,
                                healthBadgeCount = 0,
                                healthReport = null,
                                healthReportV2 = null,
                                verifiedTourSteps = emptySet()
                            )
                        }
                        return@collect
                    }
                    val cached = lastComputedData
                    val prevAgg = lastComputedAgg
                    val computeInputsChanged = prevAgg == null || cached == null ||
                        prevAgg.project != agg.project || prevAgg.users != agg.users ||
                        prevAgg.wages != agg.wages || prevAgg.attendance != agg.attendance ||
                        prevAgg.categories != agg.categories || prevAgg.expenses != agg.expenses ||
                        prevAgg.receipts != agg.receipts || prevAgg.payouts != agg.payouts ||
                        prevAgg.transfers != agg.transfers || prevAgg.adjustments != agg.adjustments
                    val computedTriple: Triple<ParamsSnapshot, StayarEngine.ResolvedAttendance, StayarEngine.ComputeResult>? = if (computeInputsChanged) {
                        try {
                            withContext(Dispatchers.Default) {
                                val p = StayarEngine.makeParamsSnapshot(agg.project, agg.users)
                                val rAtt = StayarEngine.resolveAttendance(
                                    attendance = agg.attendance,
                                    personOrder = StayarEngine.personOrder(p),
                                    filterRange = false
                                )
                                val c = StayarEngine.computeV2(
                                    agg = agg,
                                    paramsSnapshot = p,
                                    preResolved = rAtt
                                )
                                Triple(p, rAtt, c)
                            }
                        } catch (ce: kotlin.coroutines.cancellation.CancellationException) {
                            throw ce
                        } catch (err: Exception) {
                            null
                        }
                    } else {
                        cached
                    }
                    if (computedTriple == null) {
                        showToast("خطا در پردازش محاسبات پروژه", isError = true)
                        return@collect
                    }
                    val (params, resolvedAtt, computed) = computedTriple
                    if (computeInputsChanged) {
                        lastComputedAgg = agg
                        lastComputedData = computedTriple
                    }
                    val nextEntitled = computed.staff.associate { it.user.id to it.entitled }
                    val aggAuditIds = agg.auditLog.mapTo(HashSet(agg.auditLog.size)) { it.id }
                    val celebrateTargets = mutableListOf<String>()
                    synchronized(pendingAttendanceLock) {
                        lastEntitledByUser = nextEntitled
                        lastComputedProjectId = agg.project.id
                        lastComputedAuditIds = aggAuditIds
                        val iter = pendingAttendanceChecks.entries.iterator()
                        while (iter.hasNext()) {
                            val (key, pending) = iter.next()
                            if (key.first != agg.project.id) {
                                iter.remove()
                                continue
                            }
                            val committedId = pending.auditId
                            if (committedId != null && committedId in aggAuditIds) {
                                iter.remove()
                                val newEntitled = nextEntitled[pending.userId] ?: 0L
                                if (newEntitled > pending.baselineEntitled) {
                                    celebrateTargets.add(pending.userId)
                                }
                            }
                        }
                    }
                    updateUiState { state ->
                        val verified = computeVerifiedTourStepsCached(
                            agg,
                            state.appPrefs,
                            state.tutorialSessionSignals
                        )
                        state.copy(
                            isLoading = false,
                            activeAggregate = agg,
                            computeResult = computed,
                            resolvedAttendance = resolvedAtt,
                            verifiedTourSteps = verified
                        )
                    }
                    val curNav = _uiState.value.activeNav
                    val isFirstForProject = lastHealthProjectId != agg.project.id
                    lastHealthProjectId = agg.project.id
                    healthRequests.value = HealthCheckRequest(
                        agg = agg,
                        params = params,
                        computed = computed,
                        resolvedAtt = resolvedAtt,
                        immediate = isFirstForProject || curNav == NavKey.HEALTH || curNav == NavKey.SETTLEMENT
                    )
                    if (celebrateTargets.isNotEmpty()) {
                        triggerAttendanceCelebration(celebrateTargets.last())
                    }
                }
        }
    }

    private fun triggerAttendanceCelebration(userId: String) {
        playChimeFeedback()
        updateUiState { it.copy(celebrateUserId = userId) }
        celebrateJob?.cancel()
        celebrateJob = viewModelScope.launch {
            delay(520L)
            updateUiState { state ->
                if (state.celebrateUserId == userId) state.copy(celebrateUserId = null) else state
            }
        }
    }

    private fun soundEnabled(): Boolean = _uiState.value.appPrefs.soundEnabled
    private fun soundVolume(): Int = _uiState.value.appPrefs.soundVolume
    private fun vibrateEnabled(): Boolean = _uiState.value.appPrefs.vibrateEnabled

    private fun playTickFeedback(ms: Long = 12L) {
        SensoryFeedback.playTick(soundEnabled(), soundVolume())
        SensoryFeedback.triggerVibrate(getApplication(), ms, vibrateEnabled())
    }

    private fun playErrorFeedback() {
        SensoryFeedback.playErrorTone(soundEnabled(), soundVolume())
        SensoryFeedback.triggerVibrate(getApplication(), 25L, vibrateEnabled())
    }

    private fun playChimeFeedback() {
        SensoryFeedback.playChime(soundEnabled(), soundVolume())
    }

    private fun updateSaveStatus(status: SaveStatus) {
        saveStatusResetJob?.cancel()
        updateUiState {
            it.copy(
                saveStatus = status,
                canRetryLastSave = if (status == SaveStatus.FAILED) lastSaveAction != null else false
            )
        }
        when (status) {
            SaveStatus.SAVING -> {
                saveStatusResetJob = viewModelScope.launch {
                    delay(StayarDomainHelpers.SAVE_TIMEOUT_MS)
                    updateUiState { cur ->
                        if (cur.saveStatus == SaveStatus.SAVING) {
                            cur.copy(
                                saveStatus = SaveStatus.FAILED,
                                canRetryLastSave = lastSaveAction != null
                            )
                        } else {
                            cur
                        }
                    }
                }
            }
            SaveStatus.SAVED -> {
                lastSaveAction = null
                saveStatusResetJob = viewModelScope.launch {
                    delay(2400L)
                    updateUiState { cur ->
                        if (cur.saveStatus == SaveStatus.SAVED) cur.copy(saveStatus = SaveStatus.IDLE) else cur
                    }
                }
            }
            SaveStatus.FAILED, SaveStatus.IDLE -> Unit
        }
    }

    fun retryLastSave() {
        val action = lastSaveAction
        if (action == null) {
            showToast("موردی برای تلاش مجدد وجود ندارد")
            return
        }
        action.invoke()
    }

    fun setHasUnsavedFormChanges(dirty: Boolean) {
        updateUiState { cur ->
            if (cur.hasUnsavedFormChanges == dirty) cur else cur.copy(hasUnsavedFormChanges = dirty)
        }
    }

    fun discardUnsavedFormChanges() {
        updateUiState { cur ->
            cur.copy(
                hasUnsavedFormChanges = false,
                formDiscardNonce = cur.formDiscardNonce + 1
            )
        }
    }

    fun showToast(message: String, isError: Boolean = false, undoAuditId: String? = null) {
        updateUiState {
            it.copy(
                toast = ToastBannerState(
                    id = System.currentTimeMillis(),
                    message = message,
                    isError = isError,
                    undoAuditId = undoAuditId
                )
            )
        }
    }

    fun clearToast() {
        updateUiState { it.copy(toast = null) }
    }

    fun navigateTo(nav: NavKey) {
        updateUiState { state ->
            if (state.activeNav == nav) return@updateUiState state
            val nextHistory = if (nav == NavKey.TODAY) emptyList() else (state.navHistory + state.activeNav).takeLast(12)
            state.copy(activeNav = nav, navHistory = nextHistory)
        }
        if (nav == NavKey.HEALTH || nav == NavKey.SETTLEMENT) {
            ensureHealthReportFresh()
        } else if (nav == NavKey.SETTINGS) {
            ensureBackupSnapshotsLoaded()
        }
        viewModelScope.launch(Dispatchers.IO) {
            repo.setActiveNavId(nav.routeId)
        }
    }

    fun navigateBack(): Boolean {
        val state = _uiState.value
        if (state.navHistory.isNotEmpty()) {
            val prev = state.navHistory.last()
            updateUiState {
                it.copy(activeNav = prev, navHistory = it.navHistory.dropLast(1))
            }
            if (prev == NavKey.HEALTH || prev == NavKey.SETTLEMENT) {
                ensureHealthReportFresh()
            } else if (prev == NavKey.SETTINGS) {
                ensureBackupSnapshotsLoaded()
            }
            return true
        }
        if (state.activeNav != NavKey.TODAY) {
            updateUiState { it.copy(activeNav = NavKey.TODAY, navHistory = emptyList()) }
            return true
        }
        return false
    }

    fun consumePendingPeerTransfer() {
        updateUiState { it.copy(pendingPeerTransfer = null) }
    }

    fun openExpensesFilteredByCategory(categoryId: String) {
        updateUiState { it.copy(pendingExpenseCategoryId = categoryId) }
        navigateTo(NavKey.EXPENSES)
    }

    fun consumePendingExpenseCategoryFilter() {
        updateUiState { it.copy(pendingExpenseCategoryId = null) }
    }

    fun openAttendanceOnDate(dateIso: String) {
        updateUiState { it.copy(pendingAttendanceDateIso = dateIso) }
        navigateTo(NavKey.ATTENDANCE)
    }

    fun consumePendingAttendanceDate() {
        updateUiState { it.copy(pendingAttendanceDateIso = null) }
    }

    fun prepareSettleToPeer(fromMasterId: String, amount: Long) {
        val r = _uiState.value.computeResult ?: return
        val otherMasters = r.masters.filter { it.user.id != fromMasterId }
        if (otherMasters.isEmpty()) {
            playErrorFeedback()
            showToast(DomainStrings.ERR_NO_PEER, isError = true)
            return
        }
        val bestPeer = otherMasters.maxBy { it.finalBalance }
        updateUiState {
            it.copy(
                pendingPeerTransfer = PeerTransferPrefill(
                    fromId = fromMasterId,
                    toId = bestPeer.user.id,
                    amount = amount,
                    description = DomainStrings.PEER_SETTLE_DESC
                )
            )
        }
        navigateTo(NavKey.PAYOUTS)
    }

    // === Security, Lockout & Recovery ===

    fun verifyPinWithLockout(pin: String, onResult: (AppPrefsStore.PinVerifyResult) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { repo.verifyPinWithLockout(pin) }
            if (res.success) {
                playTickFeedback(8L)
                lastBackgroundedAtMs = 0L
                lastInteractionAtMs = System.currentTimeMillis()
                updateUiState { it.copy(unlockedSession = true) }
            } else {
                playErrorFeedback()
            }
            onResult(res)
        }
    }

    fun verifyPinAndUnlock(pin: String, onFailed: () -> Unit) {
        verifyPinWithLockout(pin) { res ->
            if (!res.success) onFailed()
        }
    }

    fun resetPinWithRecoveryCode(recoveryCode: String, newPin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { repo.resetPinWithRecoveryCode(recoveryCode, newPin) }
            if (ok) {
                playChimeFeedback()
                lastBackgroundedAtMs = 0L
                lastInteractionAtMs = System.currentTimeMillis()
                updateUiState { it.copy(unlockedSession = true) }
                showToast(
                    if (newPin.isBlank()) "رمز قفل با کد بازیابی حذف شد" else "رمز قفل جدید ثبت شد"
                )
            } else {
                playErrorFeedback()
            }
            onResult(ok)
        }
    }

    fun clearPinRecoveryCodeBanner() {
        updateUiState { it.copy(pinSetRecoveryCode = null) }
    }

    fun unlockWithBiometricSuccess() {
        playTickFeedback(8L)
        lastBackgroundedAtMs = 0L
        lastInteractionAtMs = System.currentTimeMillis()
        updateUiState { it.copy(unlockedSession = true) }
    }

    fun lockSessionNow() {
        val prefs = _uiState.value.appPrefs
        if (prefs.hasPin || prefs.biometricEnabled) {
            playTickFeedback(8L)
            lastBackgroundedAtMs = 0L
            updateUiState { it.copy(unlockedSession = false) }
        }
    }

    fun suppressNextAutoLockForPicker() {
        suppressNextAutoLock = true
    }

    fun clearPickerSuppressionOnResume() {
        suppressNextAutoLock = false
        checkPinTimeoutLock()
    }

    fun onUserInteraction() {
        val prefs = _uiState.value.appPrefs
        val timeoutMin = prefs.pinAutoLockMinutes
        if ((prefs.hasPin || prefs.biometricEnabled) && _uiState.value.unlockedSession && timeoutMin > 0) {
            val elapsed = System.currentTimeMillis() - lastInteractionAtMs
            if (elapsed >= timeoutMin * 60_000L) {
                updateUiState { it.copy(unlockedSession = false) }
                return
            }
        }
        lastInteractionAtMs = System.currentTimeMillis()
    }

    private fun checkPinTimeoutLock() {
        val prefs = _uiState.value.appPrefs
        if (!(prefs.hasPin || prefs.biometricEnabled)) return
        val timeoutMin = prefs.pinAutoLockMinutes
        if (timeoutMin <= 0) {
            lastBackgroundedAtMs = 0L
            return
        }
        val timeoutMs = timeoutMin * 60_000L
        val now = System.currentTimeMillis()
        val bgElapsed = if (lastBackgroundedAtMs > 0L) now - lastBackgroundedAtMs else 0L
        val idleElapsed = now - lastInteractionAtMs
        lastBackgroundedAtMs = 0L
        if (bgElapsed >= timeoutMs || idleElapsed >= timeoutMs) {
            updateUiState { it.copy(unlockedSession = false) }
        }
    }

    fun onAppBackgrounded() {
        if (suppressNextAutoLock) {
            suppressNextAutoLock = false
            return
        }
        val prefs = _uiState.value.appPrefs
        if (prefs.hasPin || prefs.biometricEnabled) {
            if (prefs.pinAutoLockMinutes <= 0) {
                updateUiState { it.copy(unlockedSession = false) }
            } else {
                lastBackgroundedAtMs = System.currentTimeMillis()
            }
        }
    }

    fun setPinAutoLockMinutes(minutes: Int) {
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) { repo.setPinAutoLockMinutes(minutes) }
        }
    }

    // === Onboarding & Sandbox ===

    fun dismissFirstLaunchWithSample() {
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) {
                repo.setOnboardingState(completed = true, chapter = _uiState.value.appPrefs.onboardingChapter)
            }
            updateUiState { it.copy(showFirstLaunchChooser = false) }
            showToast("پروژه نمونه آماده بررسی است")
        }
    }

    fun createEmptyFirstLaunchProject() {
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) {
                repo.createNewProject(mode = "empty", name = "کارگاه من")
                repo.setOnboardingState(completed = true, chapter = _uiState.value.appPrefs.onboardingChapter)
            }
            updateUiState { it.copy(showFirstLaunchChooser = false) }
            showToast("پروژه خالی ساخته شد")
        }
    }

    fun enterSandboxTour(startIndex: Int = 0) {
        val returnNav = _uiState.value.activeNav
        val entryEpoch = tourLaneEpoch
        viewModelScope.launch {
            playTickFeedback(10L)
            updateSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val sandboxId = repo.enterSandboxTour()
                    if (!_uiState.value.appPrefs.onboardingCompleted) {
                        repo.setOnboardingState(completed = true, chapter = (startIndex + 1).coerceIn(1, 12))
                    } else if (!_uiState.value.appPrefs.preTourIntroSeen) {
                        repo.setPreTourIntroSeen(true)
                    }
                    sandboxId
                }
            }
            result.onSuccess { sandboxId ->
                updateSaveStatus(SaveStatus.SAVED)
                updateUiState {
                    it.copy(
                        sandboxReturnNav = returnNav,
                        showFirstLaunchChooser = false,
                        showSandboxCompletionDialog = false,
                        tutorialSessionSignals = if (startIndex == 0) emptySet() else it.tutorialSessionSignals
                    )
                }
                startObservingAggregate(sandboxId)
                if (entryEpoch == tourLaneEpoch) startCoachTour(startIndex)
            }.onFailure { err ->
                updateSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ورود به محیط آزمایشی", isError = true)
            }
        }
    }

    private var sandboxResetInProgress = false

    fun resetSandboxTour() {
        viewModelScope.launch {
            if (sandboxResetInProgress ||
                _uiState.value.activeAggregate?.project?.id != StayarRepository.SANDBOX_TOUR_PROJECT_ID
            ) return@launch

            sandboxResetInProgress = true
            val resetEpoch = tourLaneEpoch
            try {
                withContext(Dispatchers.IO) { repo.resetSandboxTourData() }
                if (resetEpoch != tourLaneEpoch) return@launch

                // Room invalidates the existing observer for the same project ID.
                updateUiState {
                    it.copy(
                        attendanceDraftChanges = emptyMap(),
                        attendanceDraftNotes = emptyMap()
                    )
                }
                showToast("داده‌های تمرینی به حالت اولیه برگشت")
            } catch (err: kotlin.coroutines.cancellation.CancellationException) {
                throw err
            } catch (err: Exception) {
                if (resetEpoch != tourLaneEpoch) return@launch
                showToast(err.message ?: "خطا در بازنشانی داده‌های تمرینی", isError = true)
                playErrorFeedback()
            } finally {
                sandboxResetInProgress = false
            }
        }
    }

    fun launchInteractiveTour(startIndex: Int = 0) {
        val curAgg = _uiState.value.activeAggregate
        if (curAgg?.project?.id == StayarRepository.SANDBOX_TOUR_PROJECT_ID) {
            if (!_uiState.value.appPrefs.preTourIntroSeen) {
                viewModelScope.launch {
                    withContext(Dispatchers.IO) { repo.setPreTourIntroSeen(true) }
                }
            }
            updateUiState { it.copy(showFirstLaunchChooser = false, showSandboxCompletionDialog = false) }
            startCoachTour(startIndex)
        } else {
            enterSandboxTour(startIndex = startIndex)
        }
    }

    fun dismissSandboxCompletionDialog() {
        updateUiState { it.copy(showSandboxCompletionDialog = false) }
    }

    fun exitSandboxTour() {
        val returnNav = _uiState.value.sandboxReturnNav ?: NavKey.TODAY
        pendingCoachTarget = null
        tourLaneEpoch++
        viewModelScope.launch {
            playTickFeedback(10L)
            updateSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) { repo.exitSandboxTour() }
            }
            result.onSuccess { targetId ->
                updateSaveStatus(SaveStatus.SAVED)
                updateUiState {
                    it.copy(
                        sandboxReturnNav = null,
                        coachStepIndex = null,
                        showSandboxCompletionDialog = false,
                        attendanceDraftChanges = emptyMap(),
                        attendanceDraftNotes = emptyMap()
                    )
                }
                startObservingAggregate(targetId)
                navigateTo(returnNav)
                showToast("از محیط آزمایشی خارج شدید و داده‌های واقعی بازگشتند")
            }.onFailure { err ->
                updateSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در خروج از محیط آزمایشی", isError = true)
            }
        }
    }

    fun switchProject(projectId: String, projectName: String) {
        recordTutorialSignal("project_switched")
        val targetIsSandbox = _uiState.value.projects.any { it.id == projectId && it.isSandbox } ||
            projectId == StayarRepository.SANDBOX_TOUR_PROJECT_ID
        pendingCoachTarget = null
        tourLaneEpoch++
        if (!targetIsSandbox) {
            updateUiState { it.copy(coachStepIndex = null) }
        }
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) { repo.setActiveProjectId(projectId) }
            startObservingAggregate(projectId)
            showToast("پروژه «$projectName» فعال شد")
        }
    }

    // === Theme, Accessibility, Sensory & Workspace Prefs ===

    fun cycleTheme() {
        val agg = _uiState.value.activeAggregate ?: return
        val curTheme = agg.project.theme.ifBlank { _uiState.value.appPrefs.theme }
        val next = when (curTheme) {
            "system" -> "light"
            "light" -> "dark"
            else -> "system"
        }
        setThemeMode(next)
    }

    fun setThemeMode(mode: String) {
        val agg = _uiState.value.activeAggregate ?: return
        val valid = if (mode in listOf("system", "light", "dark")) mode else "light"
        val label = when (valid) {
            "system" -> "سیستم"
            "light" -> "روشن"
            else -> "تاریک"
        }
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) {
                repo.updateProjectConfig(agg.project.id) { it.copy(theme = valid) }
                repo.setTheme(valid)
            }
            showToast("پوسته ظاهری: $label")
        }
    }

    fun setSunMode(mode: String, sensorAvailable: Boolean = true) {
        val valid = if (mode in listOf("off", "on", "auto")) mode else "off"
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) { repo.setSunMode(valid) }
            if (valid == "auto" && !sensorAvailable) {
                showToast(DomainStrings.SUN_NO_SENSOR, isError = true)
            } else {
                val msg = when (valid) {
                    "on" -> "حالت آفتاب روشن شد"
                    "auto" -> "حالت آفتاب خودکار فعال شد"
                    else -> "حالت آفتاب خاموش شد"
                }
                showToast(msg)
            }
        }
    }

    fun setOledMode(enabled: Boolean) {
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) { repo.setOledMode(enabled) }
        }
    }

    fun setTextScalePct(pct: Int) {
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) { repo.setTextScalePct(pct) }
        }
    }

    fun setGloveMode(enabled: Boolean) {
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) { repo.setGloveMode(enabled) }
        }
    }

    fun setReduceMotionOverride(override: Boolean?) {
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) { repo.setReduceMotionOverride(override) }
        }
    }

    fun setDensity(density: String) {
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) { repo.setDensity(density) }
        }
    }

    fun setSoundVolume(vol: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.setSoundVolume(vol) }
            SensoryFeedback.playTick(soundEnabled(), vol)
        }
    }

    fun togglePrivacyMode() {
        playTickFeedback(6L)
        val next = !_uiState.value.privacyMode
        updateUiState { it.copy(privacyMode = next) }
        if (next) recordTutorialSignal("toggled_confidential")
        viewModelScope.launch(Dispatchers.IO) {
            repo.setConfidential(next)
        }
        showToast(if (next) "حالت محرمانه فعال شد (مبالغ مخفی شدند)" else "نمایش مبالغ فعال شد")
    }

    fun setDashboardWindow(window: String) {
        val valid = if (window in listOf("week", "month", "period")) window else "period"
        playTickFeedback(6L)
        updateUiState { it.copy(dashboardWindow = valid) }
    }

    fun setAttendanceViewMode(mode: String) {
        val valid = if (mode == "matrix") "matrix" else "cards"
        val prev = _uiState.value.appPrefs.attendanceViewMode
        updateUiState { it.copy(appPrefs = it.appPrefs.copy(attendanceViewMode = valid)) }
        if (valid != prev) {
            recordTutorialSignal("switched_att_view")
        }
        viewModelScope.launch {
            playTickFeedback(6L)
            withContext(Dispatchers.IO) { repo.setAttendanceViewMode(valid) }
        }
    }

    fun setRailExpanded(expanded: Boolean) {
        viewModelScope.launch {
            playTickFeedback(6L)
            withContext(Dispatchers.IO) { repo.setRailExpanded(expanded) }
        }
    }

    fun setOperators(operators: List<DomainOperator>, activeOperatorId: String? = null) {
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) { repo.setOperators(operators, activeOperatorId) }
            showToast("فهرست شرکا (اپراتورها) ذخیره شد")
        }
    }

    fun setLastOperatorId(operatorId: String) {
        viewModelScope.launch {
            playTickFeedback(6L)
            withContext(Dispatchers.IO) { repo.setLastOperatorId(operatorId) }
        }
    }

    fun setCustomHolidays(holidays: List<DomainHoliday>) {
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) { repo.setCustomHolidays(holidays) }
            showToast("تقویم تعطیلات کارگاه به‌روزرسانی شد")
        }
    }

    fun setCalcDefaults(baseHalfHours: Int, overtimeFactor: String, absentPenalty: String, profitBasis: String) {
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) {
                repo.setCalcDefaults(baseHalfHours, overtimeFactor, absentPenalty, profitBasis)
            }
            showToast("مقادیر پیش‌فرض پروژه‌های جدید ذخیره شد")
        }
    }

    fun setPinnedMetricIds(ids: List<String>) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.setPinnedMetricIds(ids) }
        }
    }

    fun setProjectPlannedWorkDays(projectId: String, days: Int?) {
        if (projectId.isBlank()) return
        val cleanDays = days?.takeIf { it > 0 }?.coerceIn(1, 3650)
        updateUiState { state ->
            val updated = state.appPrefs.plannedWorkDaysByProject.toMutableMap()
            if (cleanDays == null) updated.remove(projectId) else updated[projectId] = cleanDays
            state.copy(appPrefs = state.appPrefs.copy(plannedWorkDaysByProject = updated))
        }
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) { repo.setProjectPlannedWorkDays(projectId, cleanDays) }
            showToast(
                if (cleanDays == null) "تعداد روزهای کاری پروژه پاک شد"
                else "تعداد کل روزهای کاری کار (${ExactMath.toFaDigits(cleanDays)} روز) ثبت شد"
            )
        }
    }

    fun setProjectLocked(locked: Boolean) {
        val agg = _uiState.value.activeAggregate ?: return
        viewModelScope.launch {
            playTickFeedback(8L)
            updateSaveStatus(SaveStatus.SAVING)
            withContext(Dispatchers.IO) {
                repo.updateProjectConfig(agg.project.id) { it.copy(locked = locked) }
            }
            updateSaveStatus(SaveStatus.SAVED)
            showToast(if (locked) "دوره مالی قفل شد" else "قفل دوره مالی باز شد")
        }
    }

    fun setProfitBasis(basis: String) {
        val agg = _uiState.value.activeAggregate ?: return
        val valid = if (basis == "commitment") "commitment" else "cash"
        viewModelScope.launch {
            playTickFeedback(8L)
            updateSaveStatus(SaveStatus.SAVING)
            withContext(Dispatchers.IO) {
                repo.updateProjectConfig(agg.project.id) { it.copy(profitBasis = valid) }
            }
            updateSaveStatus(SaveStatus.SAVED)
            showToast(
                if (valid == "commitment") "مبنای سود به تعهدی تغییر یافت"
                else "مبنای سود به نقدی تغییر یافت"
            )
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.setSoundEnabled(enabled) }
        }
    }

    fun setVibrateEnabled(enabled: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.setVibrateEnabled(enabled) }
        }
    }

    fun snoozeBackupNag() {
        viewModelScope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) {
                repo.setNagUntil(System.currentTimeMillis() + 24L * 3600L * 1000L)
            }
        }
    }

    fun createSampleProjectAndSwitch() {
        viewModelScope.launch {
            playTickFeedback(12L)
            val created = withContext(Dispatchers.IO) {
                repo.createNewProject(mode = "sample", name = null)
            }
            startObservingAggregate(created.id)
            showToast("پروژه نمونه بارگذاری شد")
        }
    }

    private fun checkUnlockedOrWarn(): Boolean {
        val agg = _uiState.value.activeAggregate ?: return false
        if (agg.project.locked) {
            playErrorFeedback()
            showToast(DomainConstants.PERIOD_LOCK_MSG, isError = true)
            return false
        }
        return true
    }

    // === Attendance ===

    fun setAttendanceEntry(
        dateIso: String,
        userId: String,
        kind: String,
        halfHours: Int = 16,
        successMsg: String,
        note: String? = null
    ) {
        val agg = _uiState.value.activeAggregate ?: return
        if (!checkUnlockedOrWarn()) return
        val projectId = agg.project.id
        lastSaveAction = { setAttendanceEntry(dateIso, userId, kind, halfHours, successMsg, note) }
        val key = projectId to userId
        val token = synchronized(pendingAttendanceLock) {
            val nextToken = ++attendanceWriteSeq
            val existing = pendingAttendanceChecks[key]
            val baseline = existing?.baselineEntitled ?: (lastEntitledByUser[userId] ?: 0L)
            pendingAttendanceChecks[key] = PendingAttendanceCheck(
                projectId = projectId,
                userId = userId,
                writeToken = nextToken,
                baselineEntitled = baseline,
                auditId = null
            )
            nextToken
        }
        viewModelScope.launch {
            playTickFeedback(12L)
            updateSaveStatus(SaveStatus.SAVING)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val auditId = repo.setAttendanceEntry(projectId, dateIso, userId, kind, halfHours, note = note)
                    synchronized(pendingAttendanceLock) {
                        val cur = pendingAttendanceChecks[key]
                        if (cur != null && cur.writeToken == token) {
                            pendingAttendanceChecks[key] = cur.copy(auditId = auditId)
                        }
                    }
                    auditId
                }
            }
            result.onSuccess { auditId ->
                updateSaveStatus(SaveStatus.SAVED)
                if (kind == "ABSENT") {
                    recordTutorialSignal("att_absent_recorded")
                } else if (kind == "HOURS" && halfHours > agg.project.baseHalfHours) {
                    recordTutorialSignal("att_overtime_recorded")
                }
                val alreadyProcessedCelebrate = synchronized(pendingAttendanceLock) {
                    val cur = pendingAttendanceChecks[key]
                    if (cur != null &&
                        cur.writeToken == token &&
                        lastComputedProjectId == projectId &&
                        auditId in lastComputedAuditIds
                    ) {
                        pendingAttendanceChecks.remove(key)
                        val newEntitled = lastEntitledByUser[userId] ?: 0L
                        newEntitled > cur.baselineEntitled
                    } else {
                        false
                    }
                }
                if (alreadyProcessedCelebrate) {
                    triggerAttendanceCelebration(userId)
                }
                showToast(successMsg, undoAuditId = auditId)
            }.onFailure { err ->
                synchronized(pendingAttendanceLock) {
                    val cur = pendingAttendanceChecks[key]
                    if (cur != null && cur.writeToken == token) {
                        pendingAttendanceChecks.remove(key)
                    }
                }
                updateSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت حضور", isError = true)
            }
        }
    }

    fun stageAttendanceDraft(
        dateIso: String,
        userId: String,
        kind: String,
        halfHours: Int,
        note: String? = null,
        saved: DomainAttendance?,
        baseHalfHours: Int
    ) {
        val key = dateIso to userId
        updateUiState { state ->
            val nextChanges = state.attendanceDraftChanges.toMutableMap()
            val nextNotes = state.attendanceDraftNotes.toMutableMap()
            if (kind == "CLEAR") {
                nextNotes.remove(key)
            } else if (note != null) {
                if (note.isBlank()) nextNotes.remove(key) else nextNotes[key] = note.trim()
            }
            if (kind == "CLEAR" && saved == null) {
                nextChanges.remove(key)
                nextNotes.remove(key)
            } else if (saved != null && saved.kind == kind && (kind != "HOURS" || saved.halfHours == halfHours) && note.isNullOrBlank()) {
                nextChanges.remove(key)
            } else {
                val resolvedHh = when (kind) {
                    "FULL" -> baseHalfHours
                    "HALF" -> baseHalfHours / 2
                    "ABSENT", "CLEAR" -> 0
                    else -> halfHours.coerceIn(1, 48)
                }
                nextChanges[key] = kind to resolvedHh
            }
            state.copy(attendanceDraftChanges = nextChanges, attendanceDraftNotes = nextNotes)
        }
    }

    fun clearAttendanceDrafts(dateFilter: String? = null) {
        updateUiState { state ->
            if (dateFilter == null) {
                state.copy(attendanceDraftChanges = emptyMap(), attendanceDraftNotes = emptyMap())
            } else {
                state.copy(
                    attendanceDraftChanges = state.attendanceDraftChanges.filterKeys { it.first != dateFilter },
                    attendanceDraftNotes = state.attendanceDraftNotes.filterKeys { it.first != dateFilter }
                )
            }
        }
    }

    fun commitAttendanceDrafts() {
        val state = _uiState.value
        val snapshot = state.attendanceDraftChanges
        if (snapshot.isEmpty()) return
        val noteSnap = state.attendanceDraftNotes
        val grouped = snapshot.entries.groupBy { it.key.first }
        val totalChanged = snapshot.size
        val agg = state.activeAggregate ?: return
        if (!checkUnlockedOrWarn()) return
        viewModelScope.launch {
            playTickFeedback(14L)
            updateSaveStatus(SaveStatus.SAVING)
            var lastAuditId: String? = null
            val res = runCatching {
                withContext(Dispatchers.IO) {
                    grouped.forEach { (dateIso, list) ->
                        val triples = list.map { (key, value) ->
                            Triple(key.second, value.first, value.second)
                        }
                        val dateNotes = list.mapNotNull { (key, _) ->
                            noteSnap[key]?.takeIf { it.isNotBlank() }?.let { key.second to it }
                        }.toMap()
                        lastAuditId = repo.applyBulkAttendanceEntries(agg.project.id, dateIso, triples, notes = dateNotes)
                    }
                }
            }
            res.onSuccess {
                updateSaveStatus(SaveStatus.SAVED)
                playChimeFeedback()
                if (snapshot.values.any { it.first == "ABSENT" }) {
                    recordTutorialSignal("att_absent_recorded")
                }
                if (snapshot.values.any { it.first == "HOURS" && it.second > agg.project.baseHalfHours }) {
                    recordTutorialSignal("att_overtime_recorded")
                }
                clearAttendanceDrafts()
                showToast("تغییرات حضور (${ExactMath.toFaDigits(totalChanged)} مورد) ذخیره شد", undoAuditId = lastAuditId)
            }.onFailure { err ->
                updateSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت تغییرات حضور", isError = true)
            }
        }
    }

    fun applyBulkAttendanceEntries(
        dateIso: String,
        entries: List<Triple<String, String, Int>>,
        successMsg: String,
        notes: Map<String, String> = emptyMap()
    ) {
        val agg = _uiState.value.activeAggregate ?: return
        if (!checkUnlockedOrWarn()) return
        if (entries.isEmpty()) return
        viewModelScope.launch {
            playTickFeedback(14L)
            updateSaveStatus(SaveStatus.SAVING)
            val res = runCatching {
                withContext(Dispatchers.IO) {
                    repo.applyBulkAttendanceEntries(agg.project.id, dateIso, entries, notes = notes)
                }
            }
            res.onSuccess { auditId ->
                updateSaveStatus(SaveStatus.SAVED)
                playChimeFeedback()
                recordTutorialSignal("bulk_present")
                clearAttendanceDrafts(dateIso)
                showToast(successMsg, undoAuditId = auditId)
            }.onFailure { err ->
                updateSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت حضور گروهی", isError = true)
            }
        }
    }

    fun markAllPresent(dateIso: String) {
        val agg = _uiState.value.activeAggregate ?: return
        if (!checkUnlockedOrWarn()) return
        viewModelScope.launch {
            playTickFeedback(15L)
            updateSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) { repo.markAllPresentForDateWithAudit(agg.project.id, dateIso) }
            }.onSuccess { (_, auditId) ->
                updateSaveStatus(SaveStatus.SAVED)
                playChimeFeedback()
                recordTutorialSignal("bulk_present")
                clearAttendanceDrafts(dateIso)
                showToast("حضور کامل برای همه افراد فعال ثبت شد", undoAuditId = auditId)
            }.onFailure { err ->
                updateSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت حضور گروهی", isError = true)
            }
        }
    }

    internal val ledgerOps = StayarLedgerOps(
        repo = repo,
        scope = viewModelScope,
        activeAggregateProvider = { _uiState.value.activeAggregate },
        checkUnlockedOrWarn = { checkUnlockedOrWarn() },
        onSaveStatus = { updateSaveStatus(it) },
        playTickFeedback = { playTickFeedback(it) },
        playErrorFeedback = { playErrorFeedback() },
        playChimeFeedback = { playChimeFeedback() },
        showToast = { msg, err, aid -> showToast(msg, isError = err, undoAuditId = aid) }
    )

    internal val backupOps = StayarBackupAndExportOps(
        app = getApplication(),
        repo = repo,
        scope = viewModelScope,
        activeAggregateProvider = { _uiState.value.activeAggregate },
        computeResultProvider = { _uiState.value.computeResult },
        updateSnapshots = { snaps ->
            snapshotsLoaded = true
            updateUiState { it.copy(snapshots = snaps) }
        },
        switchObservedProject = { nextId -> startObservingAggregate(nextId) },
        onSaveStatus = { updateSaveStatus(it) },
        onRecoveryCodeGenerated = { code -> updateUiState { it.copy(pinSetRecoveryCode = code) } },
        playTickFeedback = { playTickFeedback(it) },
        playErrorFeedback = { playErrorFeedback() },
        playChimeFeedback = { playChimeFeedback() },
        showToast = { msg, err, aid -> showToast(msg, isError = err, undoAuditId = aid) }
    )

    internal val phase5Ops = StayarPhase5Ops(
        repo = repo,
        scope = viewModelScope,
        activeAggregateProvider = { _uiState.value.activeAggregate },
        checkUnlockedOrWarn = { checkUnlockedOrWarn() },
        switchObservedProject = { nextId -> startObservingAggregate(nextId) },
        onSaveStatus = { updateSaveStatus(it) },
        playTickFeedback = { playTickFeedback(it) },
        playErrorFeedback = { playErrorFeedback() },
        playChimeFeedback = { playChimeFeedback() },
        showToast = { msg, err, aid -> showToast(msg, isError = err, undoAuditId = aid) }
    )

    fun settleNegativeMasterToFund(userId: String, amount: Long) = ledgerOps.settleNegativeMasterToFund(userId, amount)

    fun upsertExpense(
        id: String?,
        date: String,
        description: String,
        categoryId: String?,
        payerId: String,
        amountRaw: String,
        active: Boolean,
        attachmentUri: Uri?,
        onSaved: () -> Unit
    ) {
        lastSaveAction = { upsertExpense(id, date, description, categoryId, payerId, amountRaw, active, attachmentUri, onSaved) }
        ledgerOps.upsertExpense(id, date, description, categoryId, payerId, amountRaw, active, attachmentUri, onSaved)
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
        receivedDate: String = dateFrom
    ) {
        lastSaveAction = { upsertReceipt(id, dateFrom, dateTo, amountRaw, description, active, attachmentUri, onSaved, receivedDate) }
        ledgerOps.upsertReceipt(id, dateFrom, dateTo, amountRaw, description, active, attachmentUri, onSaved, receivedDate)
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
        lastSaveAction = {
            upsertPayout(
                id, date, userId, amountRaw, description, active, attachmentUri,
                payerId, payoutMode, onSaved, method, checkStatus, onSavedWithId
            )
        }
        ledgerOps.upsertPayout(
            id, date, userId, amountRaw, description, active, attachmentUri,
            payerId, payoutMode, onSaved, method, checkStatus, onSavedWithId
        )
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
        lastSaveAction = { upsertTransfer(id, date, kind, fromId, toId, amountRaw, description, active, onSaved) }
        ledgerOps.upsertTransfer(id, date, kind, fromId, toId, amountRaw, description, active, onSaved)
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
        lastSaveAction = { upsertAdjustment(id, date, userId, kind, amountRaw, description, active, onSaved) }
        ledgerOps.upsertAdjustment(id, date, userId, kind, amountRaw, description, active, onSaved)
    }

    fun upsertWage(
        id: String?,
        userId: String,
        rateRaw: String,
        effectiveDate: String,
        onSaved: () -> Unit
    ) {
        lastSaveAction = { upsertWage(id, userId, rateRaw, effectiveDate, onSaved) }
        ledgerOps.upsertWage(id, userId, rateRaw, effectiveDate, onSaved)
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
    ) = ledgerOps.upsertUser(id, name, role, type, workFactor, active, onSaved, phone, notes, defaultWage)

    fun upsertCategory(name: String, onSaved: () -> Unit) = ledgerOps.upsertCategory(name, null, 0, onSaved)
    fun upsertCategoryV2(id: String?, name: String, sortOrder: Int = 0, onSaved: () -> Unit = {}) =
        ledgerOps.upsertCategory(name, id, sortOrder, onSaved)

    fun softVoidEntity(entity: String, entityId: String, successMsg: String, enableUndo: Boolean = true) =
        ledgerOps.softVoidEntity(entity, entityId, successMsg, enableUndo)

    fun undoOrRestoreAudit(auditId: String, successMsg: String = "عملیات با موفقیت واگرد شد") {
        recordTutorialSignal("undo_performed")
        ledgerOps.undoOrRestoreAudit(auditId, successMsg)
    }

    fun restoreVoidedEntityDirect(entity: String, entityId: String) {
        recordTutorialSignal("undo_performed")
        ledgerOps.restoreVoidedEntityDirect(entity, entityId)
    }

    fun deleteUserCascade(userId: String, userName: String) = ledgerOps.deleteUserCascade(userId, userName)
    fun readAttachmentBytes(relativePath: String): ByteArray? = repo.readAttachmentBytes(relativePath)

    // Phase 4 & Stayar v2 Settings, Reports, Backup & App Lock API
    fun renameActiveProject(newName: String) = backupOps.renameActiveProject(newName)
    fun setBaseHalfHours(baseHalfHours: Int) = backupOps.setBaseHalfHours(baseHalfHours)
    fun setOvertimeFactor(raw: String) = backupOps.setOvertimeFactor(raw)
    fun setAbsentPenalty(raw: String) = backupOps.setAbsentPenalty(raw)
    fun setReportRange(fromIso: String, toIso: String) = backupOps.setReportRange(fromIso, toIso)
    fun setEnableAttachments(enabled: Boolean) = backupOps.setEnableAttachments(enabled)
    fun setPin(pin: String, onComplete: () -> Unit = {}) = backupOps.setPin(pin, onComplete)
    fun clearPin(onComplete: () -> Unit = {}) = backupOps.clearPin(onComplete)
    fun setBiometricEnabled(enabled: Boolean) = backupOps.setBiometricEnabled(enabled)
    fun createImmediateAutoSnapshot() = backupOps.createImmediateAutoSnapshot()
    fun restoreLocalSnapshot(snapshotId: String) = backupOps.restoreLocalSnapshot(snapshotId)
    fun configureSafAutoBackup(treeUriString: String?, cadence: String) = backupOps.configureSafAutoBackup(treeUriString, cadence)
    fun runSafAutoBackupNow() = backupOps.runSafAutoBackupNow()
    suspend fun getStorageStats(): StayarRepository.StorageStats =
        withContext(Dispatchers.IO) { repo.getStorageStats() }

    fun cleanOrphanAttachments(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            playTickFeedback(10L)
            val removed = withContext(Dispatchers.IO) { repo.cleanOrphanAttachments() }
            if (removed > 0) {
                playChimeFeedback()
                showToast("${com.workshop.ledger.domain.ExactMath.toFaDigits(removed)} فایل پیوست بدون ارجاع پاکسازی شد")
            } else {
                showToast("فایل پیوست اضافه‌ای برای پاکسازی یافت نشد")
            }
            onDone(removed)
        }
    }

    suspend fun getRevertConflicts(auditId: String): List<com.workshop.ledger.domain.DomainAuditEntry> {
        val pid = _uiState.value.activeAggregate?.project?.id ?: return emptyList()
        return withContext(Dispatchers.IO) { repo.getRevertConflicts(pid, auditId) }
    }

    suspend fun getProjectDeleteImpact(projectId: String): StayarDomainHelpers.EntityDeleteImpact? {
        return withContext(Dispatchers.IO) {
            repo.getProjectAggregate(projectId)?.let { StayarDomainHelpers.computeProjectDeleteImpact(it) }
        }
    }

    // Phase 5 & Stayar v2 Settlement, Health, Projects & Interactive Guide API
    fun commitSettlementWizard(
        profitBasis: String,
        rangeFrom: String,
        rangeTo: String,
        negChoices: Map<String, String>,
        previewR: StayarEngine.ComputeResult,
        lockPeriod: Boolean,
        onCommitted: () -> Unit = { navigateTo(NavKey.DASHBOARD) }
    ) = phase5Ops.commitSettlementWizard(profitBasis, rangeFrom, rangeTo, negChoices, previewR, lockPeriod, onCommitted)

    fun createOrUpdatePeriod(id: String?, rangeFrom: String, rangeTo: String, onDone: (DomainPeriod) -> Unit = {}) =
        phase5Ops.createOrUpdatePeriod(id, rangeFrom, rangeTo, onDone)

    fun createSettlementPlan(periodId: String, method: String, onCreated: (StayarHealthAndSettlement.PlannedSettlement) -> Unit = {}) =
        phase5Ops.createSettlementPlan(periodId, method, onCreated)

    fun toggleSettlementEdge(planId: String, edgeId: String, settled: Boolean, onUpdated: (DomainSettlementPlan) -> Unit = {}) =
        phase5Ops.toggleSettlementEdge(planId, edgeId, settled, onUpdated)

    fun lockPeriod(periodId: String, confirmationText: String, onLocked: () -> Unit = {}) =
        phase5Ops.lockPeriod(periodId, confirmationText, onLocked)

    fun unlockPeriod(periodId: String, confirmationText: String, onUnlocked: () -> Unit = {}) =
        phase5Ops.unlockPeriod(periodId, confirmationText, onUnlocked)

    fun cleanOrphansInProject() {
        recordTutorialSignal("health_checked")
        phase5Ops.cleanOrphansInProject()
    }

    fun applyHealthCleanup(issueKeys: List<String>, h13Mode: String = "void") {
        recordTutorialSignal("health_checked")
        phase5Ops.applyHealthCleanup(issueKeys, h13Mode)
    }
    fun createProject(mode: String, name: String? = null, onCreated: () -> Unit = {}) = phase5Ops.createProject(mode, name, onCreated)
    fun renameProjectById(projectId: String, newName: String, onRenamed: () -> Unit = {}) = phase5Ops.renameProjectById(projectId, newName, onRenamed)
    fun updateProjectMetadata(
        projectId: String,
        name: String,
        employer: String?,
        status: String,
        colorKey: Int,
        baseHalfHours: Int,
        onDone: () -> Unit = {}
    ) = phase5Ops.updateProjectMetadata(projectId, name, employer, status, colorKey, baseHalfHours, onDone)

    fun cloneProjectStructure(sourceProjectId: String, newName: String) = phase5Ops.cloneProjectStructure(sourceProjectId, newName)
    fun graduateSandbox(sandboxProjectId: String, realName: String) = phase5Ops.graduateSandbox(sandboxProjectId, realName)
    fun deleteProjectById(projectId: String, projectName: String) = phase5Ops.deleteProjectById(projectId, projectName)

    // === 12-Step Interactive Coach Tour & Practice Missions ===

    fun recordTutorialSignal(signal: String) {
        if (signal.isBlank()) return
        updateUiState { state ->
            if (signal in state.tutorialSessionSignals) state
            else {
                val nextSignals = state.tutorialSessionSignals + signal
                state.copy(
                    tutorialSessionSignals = nextSignals,
                    verifiedTourSteps = computeVerifiedTourStepsCached(
                        state.activeAggregate,
                        state.appPrefs,
                        nextSignals
                    )
                )
            }
        }
    }

    fun startCoachTour(startIndex: Int = 0) {
        val steps = DomainConstants.OB_STEPS
        val idx = startIndex.coerceIn(0, steps.lastIndex)
        playTickFeedback(10L)
        enqueueCoachTarget(idx)
    }

    /**
     * Admits an absolute coach step on the Main thread. The lane persists the new tour state first and
     * only then publishes coachStepIndex/activeNav, so process death right after the UI shows a step
     * still restores that exact step. Rapid next/prev calls queue behind the in-flight commit and the
     * newest target wins; invalidations (dismiss/exit/switch) bump [tourLaneEpoch] to drop stale work.
     */
    private fun enqueueCoachTarget(targetIdx: Int) {
        val steps = DomainConstants.OB_STEPS
        val clamped = targetIdx.coerceIn(0, steps.lastIndex)
        pendingCoachTarget = clamped
        if (tourLaneRunning) return
        tourLaneRunning = true
        val epoch = tourLaneEpoch
        viewModelScope.launch {
            try {
                while (epoch == tourLaneEpoch) {
                    val want = pendingCoachTarget ?: break
                    val step = steps[want.coerceIn(0, steps.lastIndex)]
                    val committed = try {
                        withContext(Dispatchers.IO) {
                            tourMutex.withLock {
                                repo.updateTourState { cur ->
                                    cur.copy(
                                        status = "in-progress",
                                        step = step.step,
                                        missions = (cur.missions + step.step).distinct().sorted()
                                    )
                                }
                            }
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        if (epoch == tourLaneEpoch) pendingCoachTarget = null
                        showToast(t.message ?: "خطا در ذخیره وضعیت آموزش", isError = true)
                        break
                    }
                    if (epoch != tourLaneEpoch) break
                    if (pendingCoachTarget != want) continue
                    pendingCoachTarget = null
                    updateUiState { state ->
                        state.copy(
                            coachStepIndex = want,
                            showFirstLaunchChooser = false,
                            showSandboxCompletionDialog = false,
                            tourAltPathVisible = false,
                            tourNudgeMessage = null,
                            appPrefs = state.appPrefs.copy(
                                tourState = committed,
                                onboardingChapter = step.step
                            )
                        )
                    }
                    navigateTo(NavKey.fromId(step.targetNav))
                }
            } finally {
                tourLaneRunning = false
                if (epoch == tourLaneEpoch && pendingCoachTarget != null) {
                    val again = pendingCoachTarget!!
                    pendingCoachTarget = null
                    enqueueCoachTarget(again)
                }
            }
        }
    }

    fun nextCoachStep(celebrateCurrent: Boolean = false) {
        val cur = pendingCoachTarget ?: _uiState.value.coachStepIndex ?: return
        val steps = DomainConstants.OB_STEPS
        val next = cur + 1
        if (celebrateCurrent) {
            updateUiState {
                it.copy(
                    lastCelebratedStepIndex = cur,
                    celebratedAtMs = System.currentTimeMillis()
                )
            }
        }
        if (next >= steps.size) {
            // Finishing invalidates any queued step; its in-flight write holds tourMutex first, so the
            // "done" write launched below is ordered after it.
            pendingCoachTarget = null
            tourLaneEpoch++
            playChimeFeedback()
            val inSandbox = _uiState.value.activeAggregate?.project?.isSandbox == true
            updateUiState { state ->
                val doneTour = state.appPrefs.tourState.copy(
                    status = "done",
                    step = steps.size,
                    missions = (1..steps.size).toList()
                )
                state.copy(
                    coachStepIndex = null,
                    showSandboxCompletionDialog = inSandbox,
                    tourAltPathVisible = false,
                    tourNudgeMessage = null,
                    lastCelebratedStepIndex = cur,
                    celebratedAtMs = System.currentTimeMillis(),
                    appPrefs = state.appPrefs.copy(
                        tourState = doneTour,
                        onboardingCompleted = true,
                        onboardingChapter = steps.size
                    )
                )
            }
            viewModelScope.launch {
                tourMutex.withLock {
                    withContext(Dispatchers.IO) {
                        repo.updateTourState { curTour ->
                            curTour.copy(
                                status = "done",
                                step = steps.size,
                                missions = (1..steps.size).toList()
                            )
                        }
                    }
                }
            }
            showToast("تور راهنمای اوستاغلام با موفقیت به پایان رسید")
            return
        }
        startCoachTour(next)
    }

    fun skipCoachStep() {
        if (_uiState.value.coachStepIndex == null) return
        nextCoachStep(celebrateCurrent = false)
    }

    fun prevCoachStep() {
        val cur = pendingCoachTarget ?: _uiState.value.coachStepIndex ?: return
        if (cur > 0) startCoachTour(cur - 1)
    }

    fun dismissCoachTour(declinePermanently: Boolean = false) {
        playTickFeedback(6L)
        pendingCoachTarget = null
        tourLaneEpoch++
        updateUiState {
            it.copy(
                coachStepIndex = null,
                tourAltPathVisible = false,
                tourNudgeMessage = null
            )
        }
        if (declinePermanently) {
            viewModelScope.launch {
                tourMutex.withLock {
                    withContext(Dispatchers.IO) {
                        repo.updateTourState { it.copy(status = "declined") }
                    }
                }
            }
        }
    }

    fun toggleTourAltPath() {
        updateUiState { state -> state.copy(tourAltPathVisible = !state.tourAltPathVisible) }
    }

    fun triggerTourHintPulse(showAltPath: Boolean = true) {
        updateUiState { state ->
            state.copy(
                tourHintPulseNonce = state.tourHintPulseNonce + 1,
                tourAltPathVisible = state.tourAltPathVisible || showAltPath
            )
        }
    }

    fun showTourSoftNudge(message: String = "برای انجام این گام، روی بخش مشخص‌شده با کادر طلایی بزنید.") {
        if (_uiState.value.coachStepIndex == null) return
        updateUiState { state ->
            state.copy(
                tourNudgeMessage = message,
                tourNudgeId = System.currentTimeMillis(),
                tourHintPulseNonce = state.tourHintPulseNonce + 1
            )
        }
    }

    fun clearTourSoftNudge() {
        updateUiState { state ->
            if (state.tourNudgeMessage == null) state else state.copy(tourNudgeMessage = null)
        }
    }

    fun triggerUndoDemoChange() {
        val agg = _uiState.value.activeAggregate ?: return
        val activeUser = agg.users.firstOrNull { it.deletedAt == null && it.active } ?: return
        val todayIso = JalaliCalendar.todayGregIso()
        val existing = agg.attendance.firstOrNull {
            it.voidedAt == null && it.date == todayIso && it.userId == activeUser.id
        }
        val nextKind = if (existing?.kind == "FULL") "ABSENT" else "FULL"
        val nextHh = if (nextKind == "ABSENT") 0 else agg.project.baseHalfHours
        setAttendanceEntry(
            dateIso = todayIso,
            userId = activeUser.id,
            kind = nextKind,
            halfHours = nextHh,
            successMsg = "تغییر آزمایشی برای تمرین واگرد ثبت شد — اکنون «واگرد» را بزنید"
        )
    }

    fun toggleChecklistCollapsed() {
        playTickFeedback(6L)
        updateTourState { it.copy(checklistCollapsed = !it.checklistCollapsed) }
    }

    fun setChecklistDismissed(dismissed: Boolean) {
        playTickFeedback(6L)
        updateTourState { it.copy(checklistDismissed = dismissed) }
    }

    fun updateTourState(transform: (TourState) -> TourState) {
        viewModelScope.launch {
            tourMutex.withLock {
                withContext(Dispatchers.IO) { repo.updateTourState(transform) }
            }
        }
    }

    fun markTipSeen(tipId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.markTipSeen(tipId)
        }
    }

    fun openGuideChapter(stepNumber: Int, targetNav: NavKey? = null) {
        val clamped = stepNumber.coerceIn(1, DomainConstants.OB_STEPS.size)
        playTickFeedback(8L)
        val inSandbox = _uiState.value.activeAggregate?.project?.isSandbox == true
        if (inSandbox) {
            startCoachTour(clamped - 1)
        } else {
            markOnboardingChapter(clamped, targetNav)
        }
    }

    fun markOnboardingChapter(stepNumber: Int, targetNav: NavKey? = null) {
        val clamped = stepNumber.coerceIn(1, DomainConstants.OB_STEPS.size)
        playTickFeedback(8L)
        viewModelScope.launch {
            tourMutex.withLock {
                withContext(Dispatchers.IO) {
                    repo.updateTourState { curTour ->
                        curTour.copy(
                            status = if (curTour.status == "done") "done" else curTour.status,
                            step = clamped
                        )
                    }
                }
            }
        }
        if (targetNav != null) navigateTo(targetNav)
    }
}
