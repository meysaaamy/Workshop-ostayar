package com.workshop.ledger.ui

import androidx.compose.runtime.Immutable
import com.workshop.ledger.data.BackupSnapshotSummary
import com.workshop.ledger.domain.AppPrefs
import com.workshop.ledger.domain.DomainProject
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.domain.StayarHealthAndSettlement

enum class SaveStatus {
    IDLE,
    SAVING,
    SAVED,
    FAILED
}

/**
 * Immutable read-only List wrapper so Compose treats collection parameters as stable
 * without globally marking mutable-backed Kotlin Lists as stable.
 */
@Immutable
class StableList<out T>(items: List<T>) : List<T> {
    private val snapshot: List<T> = items.toList()
    override val size: Int get() = snapshot.size
    override fun isEmpty(): Boolean = snapshot.isEmpty()
    override fun contains(element: @UnsafeVariance T): Boolean = snapshot.contains(element)
    override fun iterator(): Iterator<T> = snapshot.iterator()
    override fun containsAll(elements: Collection<@UnsafeVariance T>): Boolean = snapshot.containsAll(elements)
    override fun get(index: Int): T = snapshot[index]
    override fun indexOf(element: @UnsafeVariance T): Int = snapshot.indexOf(element)
    override fun lastIndexOf(element: @UnsafeVariance T): Int = snapshot.lastIndexOf(element)
    override fun listIterator(): ListIterator<T> = snapshot.listIterator()
    override fun listIterator(index: Int): ListIterator<T> = snapshot.listIterator(index)
    override fun subList(fromIndex: Int, toIndex: Int): List<T> = snapshot.subList(fromIndex, toIndex)
    override fun equals(other: Any?): Boolean = (other as? List<*>)?.let { snapshot == it } ?: false
    override fun hashCode(): Int = snapshot.hashCode()
    override fun toString(): String = snapshot.toString()
}

@Immutable
class StableSet<out T>(items: Set<T>) : Set<T> {
    private val snapshot: Set<T> = items.toSet()
    override val size: Int get() = snapshot.size
    override fun isEmpty(): Boolean = snapshot.isEmpty()
    override fun contains(element: @UnsafeVariance T): Boolean = snapshot.contains(element)
    override fun iterator(): Iterator<T> = snapshot.iterator()
    override fun containsAll(elements: Collection<@UnsafeVariance T>): Boolean = snapshot.containsAll(elements)
    override fun equals(other: Any?): Boolean = (other as? Set<*>)?.let { snapshot == it } ?: false
    override fun hashCode(): Int = snapshot.hashCode()
    override fun toString(): String = snapshot.toString()
}

fun <T> List<T>.toStableList(): StableList<T> = (this as? StableList<T>) ?: StableList(this)
fun <T> Set<T>.toStableSet(): StableSet<T> = (this as? StableSet<T>) ?: StableSet(this)

@Immutable
data class ToastBannerState(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val isError: Boolean = false,
    val undoAuditId: String? = null
)

@Immutable
data class PeerTransferPrefill(
    val fromId: String,
    val toId: String,
    val amount: Long,
    val description: String
)

/** Domain project + aggregate + computed financial state slice (excludes heavy HealthReport). */
@Immutable
data class StayarDataState(
    val isLoading: Boolean = true,
    val projects: StableList<DomainProject> = StableList(emptyList()),
    val activeAggregate: ProjectAggregate? = null,
    val computeResult: StayarEngine.ComputeResult? = null,
    val resolvedAttendance: StayarEngine.ResolvedAttendance? = null,
    val snapshots: StableList<BackupSnapshotSummary> = StableList(emptyList())
)

/** Active navigation destination & backstack slice. */
@Immutable
data class StayarNavState(
    val activeNav: NavKey = NavKey.TODAY,
    val navHistory: StableList<NavKey> = StableList(emptyList())
)

/** Shell preferences, security lock, privacy toggle & cross-screen pending triggers. */
@Immutable
data class StayarChromeState(
    val appPrefs: AppPrefs = AppPrefs(),
    val unlockedSession: Boolean = false,
    val privacyMode: Boolean = false,
    val dashboardWindow: String = "period",
    val healthBadgeCount: Int = 0,
    val hasUnsavedFormChanges: Boolean = false,
    val formDiscardNonce: Int = 0,
    val pinSetRecoveryCode: String? = null,
    val pendingPeerTransfer: PeerTransferPrefill? = null,
    val pendingExpenseCategoryId: String? = null,
    val pendingAttendanceDateIso: String? = null
)

/** Save status indicator slice isolated from page bodies. */
@Immutable
data class StayarSaveState(
    val saveStatus: SaveStatus = SaveStatus.IDLE,
    val canRetryLastSave: Boolean = false
)

/** Attendance unsaved drafts slice isolated to AttendanceScreen. */
@Immutable
data class AttendanceDraftState(
    val changes: Map<Pair<String, String>, Pair<String, Int>> = emptyMap(),
    val notes: Map<Pair<String, String>, String> = emptyMap()
)

/** Interactive coach tour, checklist verification & spotlight hints slice. */
@Immutable
data class StayarTourUiState(
    val coachStepIndex: Int? = null,
    val showFirstLaunchChooser: Boolean = false,
    val sandboxReturnNav: NavKey? = null,
    val showSandboxCompletionDialog: Boolean = false,
    val verifiedTourSteps: StableSet<Int> = StableSet(emptySet()),
    val tutorialSessionSignals: StableSet<String> = StableSet(emptySet()),
    val lastCelebratedStepIndex: Int? = null,
    val celebratedAtMs: Long = 0L,
    val tourAltPathVisible: Boolean = false,
    val tourHintPulseNonce: Int = 0,
    val tourNudgeMessage: String? = null,
    val tourNudgeId: Long = 0L
) {
    val isTourActive: Boolean get() = coachStepIndex != null
}

/**
 * Full snapshot kept synchronized inside StayarViewModel for atomic transitions
 * and synchronous ViewModel test assertions. UI composables subscribe only to the
 * narrow slice StateFlows (`dataState`, `navState`, `chromeState`, `tourState`,
 * `toastState`, `saveState`, `attendanceDraftsState`, `celebrateUserIdState`).
 */
@Immutable
data class StayarUiState(
    val isLoading: Boolean = true,
    val projects: List<DomainProject> = emptyList(),
    val activeAggregate: ProjectAggregate? = null,
    val computeResult: StayarEngine.ComputeResult? = null,
    val resolvedAttendance: StayarEngine.ResolvedAttendance? = null,
    val healthReport: StayarEngine.SanityCheckReport? = null,
    val healthReportV2: StayarHealthAndSettlement.HealthReportV2? = null,
    val healthBadgeCount: Int = 0,
    val appPrefs: AppPrefs = AppPrefs(),
    val snapshots: List<BackupSnapshotSummary> = emptyList(),
    val activeNav: NavKey = NavKey.TODAY,
    val navHistory: List<NavKey> = emptyList(),
    val unlockedSession: Boolean = false,
    val toast: ToastBannerState? = null,
    val celebrateUserId: String? = null,
    val showFirstLaunchChooser: Boolean = false,
    val pendingPeerTransfer: PeerTransferPrefill? = null,
    val coachStepIndex: Int? = null,
    val privacyMode: Boolean = false,
    val dashboardWindow: String = "period",
    val saveStatus: SaveStatus = SaveStatus.IDLE,
    val pinSetRecoveryCode: String? = null,
    val sandboxReturnNav: NavKey? = null,
    val hasUnsavedFormChanges: Boolean = false,
    val formDiscardNonce: Int = 0,
    val canRetryLastSave: Boolean = false,
    val showSandboxCompletionDialog: Boolean = false,
    val attendanceDraftChanges: Map<Pair<String, String>, Pair<String, Int>> = emptyMap(),
    val attendanceDraftNotes: Map<Pair<String, String>, String> = emptyMap(),
    val verifiedTourSteps: Set<Int> = emptySet(),
    val tutorialSessionSignals: Set<String> = emptySet(),
    val pendingExpenseCategoryId: String? = null,
    val pendingAttendanceDateIso: String? = null,
    val lastCelebratedStepIndex: Int? = null,
    val celebratedAtMs: Long = 0L,
    val tourAltPathVisible: Boolean = false,
    val tourHintPulseNonce: Int = 0,
    val tourNudgeMessage: String? = null,
    val tourNudgeId: Long = 0L
) {
    fun toDataState(): StayarDataState = StayarDataState(
        isLoading = isLoading,
        projects = projects.toStableList(),
        activeAggregate = activeAggregate,
        computeResult = computeResult,
        resolvedAttendance = resolvedAttendance,
        snapshots = snapshots.toStableList()
    )

    fun toNavState(): StayarNavState = StayarNavState(
        activeNav = activeNav,
        navHistory = navHistory.toStableList()
    )

    fun toChromeState(): StayarChromeState = StayarChromeState(
        appPrefs = appPrefs,
        unlockedSession = unlockedSession,
        privacyMode = privacyMode,
        dashboardWindow = dashboardWindow,
        healthBadgeCount = healthBadgeCount,
        hasUnsavedFormChanges = hasUnsavedFormChanges,
        formDiscardNonce = formDiscardNonce,
        pinSetRecoveryCode = pinSetRecoveryCode,
        pendingPeerTransfer = pendingPeerTransfer,
        pendingExpenseCategoryId = pendingExpenseCategoryId,
        pendingAttendanceDateIso = pendingAttendanceDateIso
    )

    fun toSaveState(): StayarSaveState = StayarSaveState(
        saveStatus = saveStatus,
        canRetryLastSave = canRetryLastSave
    )

    fun toAttendanceDraftState(): AttendanceDraftState = AttendanceDraftState(
        changes = attendanceDraftChanges,
        notes = attendanceDraftNotes
    )

    fun toTourUiState(): StayarTourUiState = StayarTourUiState(
        coachStepIndex = coachStepIndex,
        showFirstLaunchChooser = showFirstLaunchChooser,
        sandboxReturnNav = sandboxReturnNav,
        showSandboxCompletionDialog = showSandboxCompletionDialog,
        verifiedTourSteps = verifiedTourSteps.toStableSet(),
        tutorialSessionSignals = tutorialSessionSignals.toStableSet(),
        lastCelebratedStepIndex = lastCelebratedStepIndex,
        celebratedAtMs = celebratedAtMs,
        tourAltPathVisible = tourAltPathVisible,
        tourHintPulseNonce = tourHintPulseNonce,
        tourNudgeMessage = tourNudgeMessage,
        tourNudgeId = tourNudgeId
    )
}
