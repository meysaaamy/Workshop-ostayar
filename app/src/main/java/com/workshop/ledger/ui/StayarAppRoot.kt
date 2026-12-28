package com.workshop.ledger.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workshop.ledger.data.StayarRepository
import com.workshop.ledger.domain.AppPrefs
import com.workshop.ledger.domain.DomainProject
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.components.AppToastSnackbar
import com.workshop.ledger.ui.components.ConfirmDialog
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.screens.AttendanceScreen
import com.workshop.ledger.ui.screens.CrudScreen
import com.workshop.ledger.ui.screens.DashboardScreen
import com.workshop.ledger.ui.screens.GuideScreen
import com.workshop.ledger.ui.screens.HealthScreen
import com.workshop.ledger.ui.screens.ProjectsScreen
import com.workshop.ledger.ui.screens.ReportsScreen
import com.workshop.ledger.ui.screens.SettingsBackupScreen
import com.workshop.ledger.ui.screens.SettlementWizardScreen
import com.workshop.ledger.ui.screens.TodayScreen
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.StayarGradients
import com.workshop.ledger.ui.theme.StayarMotionEasing
import com.workshop.ledger.ui.theme.StayarTheme
import com.workshop.ledger.ui.tour.LocalTourSpotlightRegistry
import com.workshop.ledger.ui.tour.StayarTourCatalog
import com.workshop.ledger.ui.tour.StayarTourCoachOverlay
import com.workshop.ledger.ui.tour.TourCompletionMedalDialog
import com.workshop.ledger.ui.tour.TourSpotlightOverlay
import com.workshop.ledger.ui.tour.TourSpotlightRegistry
import com.workshop.ledger.ui.tour.TourTargets
import com.workshop.ledger.ui.tour.computeToastBottomPaddingDp
import com.workshop.ledger.ui.tour.tourTarget
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlinx.coroutines.delay

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Stable
private class TourLayoutMetricsHolder {
    var rootSize by mutableStateOf(Size.Zero)
    var topChromeHeightPx by mutableFloatStateOf(0f)
    var bottomDockedCoachHeightPx by mutableIntStateOf(0)
}

@Composable
fun StayarAppRoot(
    widthSizeClass: WindowWidthSizeClass,
    vm: StayarViewModel
) {
    val dataState by vm.dataState.collectAsStateWithLifecycle()
    val chromeState by vm.chromeState.collectAsStateWithLifecycle()
    val prefs = chromeState.appPrefs
    val themeMode = dataState.activeAggregate?.project?.theme?.ifBlank { prefs.theme } ?: prefs.theme

    val view = LocalView.current
    val lockEnabled = prefs.hasPin || prefs.biometricEnabled
    DisposableEffect(view, lockEnabled) {
        val window = view.context.findActivity()?.window
        if (window != null) {
            if (lockEnabled) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        onDispose { }
    }

    StayarTheme(
        themeMode = themeMode,
        privacyMode = chromeState.privacyMode,
        sunMode = prefs.sunMode,
        oledMode = prefs.oledMode,
        textScalePct = prefs.textScalePct,
        gloveMode = prefs.gloveMode,
        density = prefs.density,
        reduceMotionOverride = prefs.reduceMotionOverride
    ) {
        val c = LocalStayarColors.current

        var moreSheetOpen by remember { mutableStateOf(false) }
        var projectSheetOpen by remember { mutableStateOf(false) }
        var fabOpen by remember { mutableStateOf(false) }
        var confirmUnlockPeriod by remember { mutableStateOf(false) }
        var confirmExitSandbox by remember { mutableStateOf(false) }
        var commandPaletteOpen by remember { mutableStateOf(false) }
        var shortcutsDialogOpen by remember { mutableStateOf(false) }
        var pendingNavAfterDiscard by remember { mutableStateOf<NavKey?>(null) }
        var pendingBackDiscard by remember { mutableStateOf(false) }
        var backExitArmed by remember { mutableStateOf(false) }

        val requestNavigate = remember(vm) {
            { target: NavKey ->
                vm.onUserInteraction()
                val curChrome = vm.chromeState.value
                val curNav = vm.navState.value.activeNav
                if (curChrome.hasUnsavedFormChanges && target != curNav) {
                    pendingNavAfterDiscard = target
                } else {
                    vm.navigateTo(target)
                }
            }
        }

        LaunchedEffect(backExitArmed) {
            if (backExitArmed) {
                delay(2000L)
                backExitArmed = false
            }
        }

        BackHandler(enabled = true) {
            val curNav = vm.navState.value
            val curChrome = vm.chromeState.value
            when {
                pendingNavAfterDiscard != null -> pendingNavAfterDiscard = null
                pendingBackDiscard -> pendingBackDiscard = false
                shortcutsDialogOpen -> shortcutsDialogOpen = false
                commandPaletteOpen -> commandPaletteOpen = false
                fabOpen -> fabOpen = false
                confirmExitSandbox -> confirmExitSandbox = false
                confirmUnlockPeriod -> confirmUnlockPeriod = false
                projectSheetOpen -> projectSheetOpen = false
                moreSheetOpen -> moreSheetOpen = false
                curNav.activeNav != NavKey.TODAY || curNav.navHistory.isNotEmpty() -> {
                    backExitArmed = false
                    if (curChrome.hasUnsavedFormChanges) {
                        pendingBackDiscard = true
                    } else {
                        vm.navigateBack()
                    }
                }
                !backExitArmed -> {
                    backExitArmed = true
                    vm.showToast(DomainStrings.EXIT_HINT)
                }
                else -> {
                    view.context.findActivity()?.finish()
                }
            }
        }

        if (dataState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.bg),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = c.accent)
                    Text("در حال آماده‌سازی اوستاغلام...", color = c.text, fontWeight = FontWeight.Bold)
                }
            }
            return@StayarTheme
        }

        if (lockEnabled && !chromeState.unlockedSession) {
            PinGateScreen(
                vm = vm,
                hasPin = prefs.hasPin,
                biometricEnabled = prefs.biometricEnabled,
                initialLockedUntilMs = prefs.pinLockedUntilMs
            )
            return@StayarTheme
        }

        val agg = dataState.activeAggregate
        val computed = dataState.computeResult
        if (agg == null || computed == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.bg),
                contentAlignment = Alignment.Center
            ) {
                Text("پروژه فعال یافت نشد.", color = c.debit, fontWeight = FontWeight.Bold)
            }
            return@StayarTheme
        }

        val todayIso = remember { JalaliCalendar.todayGregIso() }
        val pendingTodayCount = remember(agg.users, agg.attendance, todayIso) {
            val activeIds = agg.users.filter { it.deletedAt == null && it.active }.map { it.id }.toSet()
            val markedIds = agg.attendance.filter { it.voidedAt == null && it.date == todayIso }.map { it.userId }.toSet()
            (activeIds - markedIds).size
        }
        val healthIssueCount = chromeState.healthBadgeCount

        val isExpanded = widthSizeClass != WindowWidthSizeClass.Compact
        val spotlightRegistry = remember { TourSpotlightRegistry() }
        val layoutMetrics = remember { TourLayoutMetricsHolder() }
        val lastInteractionAtMs = remember { AtomicLong(SystemClock.elapsedRealtime()) }

        val hasLocalModalOpen = moreSheetOpen ||
            projectSheetOpen ||
            fabOpen ||
            confirmUnlockPeriod ||
            confirmExitSandbox ||
            commandPaletteOpen ||
            shortcutsDialogOpen ||
            pendingNavAfterDiscard != null ||
            pendingBackDiscard
        val latestLocalModalOpen by rememberUpdatedState(hasLocalModalOpen)

        CompositionLocalProvider(LocalTourSpotlightRegistry provides spotlightRegistry) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.bg)
                    .onSizeChanged {
                        val next = it.toSize()
                        if (layoutMetrics.rootSize != next) {
                            layoutMetrics.rootSize = next
                        }
                    }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            var downPos: Offset? = null
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Final)
                                if (ev.type == PointerEventType.Press) {
                                    lastInteractionAtMs.set(SystemClock.elapsedRealtime())
                                    vm.onUserInteraction()
                                    downPos = ev.changes.firstOrNull()?.position
                                } else if (ev.type == PointerEventType.Release) {
                                    val upPos = ev.changes.firstOrNull()?.position
                                    val pressPos = downPos
                                    downPos = null
                                    val tourSnap = vm.tourState.value
                                    val stepIdx = tourSnap.coachStepIndex
                                    val overlayOpen = latestLocalModalOpen ||
                                        tourSnap.showSandboxCompletionDialog ||
                                        spotlightRegistry.activeModalCount > 0
                                    if (
                                        pressPos != null &&
                                        upPos != null &&
                                        (upPos - pressPos).getDistance() < 28f &&
                                        stepIdx != null &&
                                        !overlayOpen
                                    ) {
                                        val activeStepSpec = StayarTourCatalog.getStep(stepIdx)
                                        val activeTargetRect = activeStepSpec?.let {
                                            spotlightRegistry.findVisibleTarget(it.targetKeys, layoutMetrics.rootSize)
                                        }
                                        val coachRect = spotlightRegistry.coachBounds?.inflate(8f)
                                        val spotRect = activeTargetRect?.inflate(14f)
                                        val undoRect = spotlightRegistry.snapshotTargets()[TourTargets.TOAST_UNDO]?.inflate(12f)
                                        val hitCoach = coachRect?.contains(upPos) == true
                                        val hitTarget = spotRect?.contains(upPos) == true
                                        val hitUndo = undoRect?.contains(upPos) == true
                                        val onWrongScreen = activeStepSpec != null && vm.navState.value.activeNav != activeStepSpec.navKey
                                        if (!hitCoach && !hitTarget && !hitUndo && !onWrongScreen && activeTargetRect != null) {
                                            vm.showTourSoftNudge()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        lastInteractionAtMs.set(SystemClock.elapsedRealtime())
                        vm.onUserInteraction()
                        if (keyEvent.isCtrlPressed && keyEvent.key == Key.K) {
                            commandPaletteOpen = !commandPaletteOpen
                            return@onPreviewKeyEvent true
                        }
                        if (keyEvent.isCtrlPressed && keyEvent.key == Key.Z) {
                            val aid = vm.toastState.value?.undoAuditId
                            if (aid != null) {
                                vm.clearToast()
                                vm.undoOrRestoreAudit(aid)
                                return@onPreviewKeyEvent true
                            }
                        }
                        false
                    }
                    .onKeyEvent { keyEvent ->
                        if (keyEvent.type != KeyEventType.KeyDown) return@onKeyEvent false
                        val isQuestion = !keyEvent.isCtrlPressed && (
                            keyEvent.nativeKeyEvent.unicodeChar == '?'.code ||
                                (keyEvent.key == Key.Slash && keyEvent.isShiftPressed)
                            )
                        if (isQuestion) {
                            shortcutsDialogOpen = !shortcutsDialogOpen
                            true
                        } else {
                            false
                        }
                    }
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isExpanded) {
                        SidebarRailHost(
                            activeProject = agg.project,
                            prefs = prefs,
                            healthIssueCount = healthIssueCount,
                            vm = vm,
                            onOpenProjectSwitcher = {
                                vm.recordTutorialSignal("project_switcher_opened")
                                projectSheetOpen = true
                            },
                            onNavigate = requestNavigate
                        )
                        VerticalDivider(color = c.border)
                    }

                    Scaffold(
                        containerColor = c.bg,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        modifier = Modifier.weight(1f),
                        topBar = {
                            TopBarHost(
                                activeProject = agg.project,
                                prefs = prefs,
                                privacyMode = chromeState.privacyMode,
                                lockEnabled = lockEnabled,
                                isExpanded = isExpanded,
                                vm = vm,
                                onTopBarBottomChanged = { bottom ->
                                    if (abs(layoutMetrics.topChromeHeightPx - bottom) >= 1f) {
                                        layoutMetrics.topChromeHeightPx = bottom
                                    }
                                },
                                onNavigate = requestNavigate,
                                onOpenProjectSwitcher = {
                                    vm.recordTutorialSignal("project_switcher_opened")
                                    projectSheetOpen = true
                                },
                                onRequestUnlock = { confirmUnlockPeriod = true },
                                onExitSandbox = { confirmExitSandbox = true }
                            )
                        },
                        bottomBar = {
                            if (!isExpanded) {
                                BottomBarHost(
                                    moreSheetOpen = moreSheetOpen,
                                    pendingTodayCount = pendingTodayCount,
                                    healthIssueCount = healthIssueCount,
                                    vm = vm,
                                    onSelectTab = { nav ->
                                        moreSheetOpen = false
                                        requestNavigate(nav)
                                    },
                                    onCenterAddClick = { fabOpen = true },
                                    onToggleMore = { moreSheetOpen = !moreSheetOpen }
                                )
                            }
                        },
                        floatingActionButton = {
                            if (isExpanded) {
                                val fabShape = RoundedCornerShape(16.dp)
                                FloatingActionButton(
                                    onClick = { fabOpen = true },
                                    containerColor = Color.Transparent,
                                    contentColor = c.onAccent,
                                    shape = fabShape,
                                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                                    modifier = Modifier
                                        .then(if (c.isSunMode) Modifier else Modifier.shadow(6.dp, fabShape))
                                        .clip(fabShape)
                                        .background(StayarGradients.fabBrush(c))
                                        .tourTarget(TourTargets.OPEN_FAB)
                                        .testTag("speed_dial_fab")
                                ) {
                                    Icon(
                                        imageVector = StayarIcons.Add,
                                        contentDescription = "عملیات سریع"
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 1120.dp)
                                    .align(Alignment.CenterHorizontally)
                            ) {
                                MainContentHost(
                                    agg = agg,
                                    computed = computed,
                                    prefs = prefs,
                                    dashboardWindow = chromeState.dashboardWindow,
                                    pendingPeerTransfer = chromeState.pendingPeerTransfer,
                                    snapshots = dataState.snapshots,
                                    pinSetRecoveryCode = chromeState.pinSetRecoveryCode,
                                    projects = dataState.projects,
                                    isExpanded = isExpanded,
                                    vm = vm,
                                    onNavigate = requestNavigate,
                                    onRequestUnlock = { confirmUnlockPeriod = true }
                                )
                            }
                        }
                    }
                }

                // Interactive coach spotlight, floating card, 8s idle nudge timer & completion modal
                TourOverlayHost(
                    inSandbox = agg.project.isSandbox,
                    isExpanded = isExpanded,
                    hasLocalModalOpen = hasLocalModalOpen,
                    spotlightRegistry = spotlightRegistry,
                    layoutMetrics = layoutMetrics,
                    lastInteractionAtMs = lastInteractionAtMs,
                    vm = vm,
                    onNavigate = requestNavigate
                )

                // Toast & Undo ("واگرد") Snackbar Overlay — isolated from root/tabs and kept above tour overlays
                ToastOverlayHost(
                    vm = vm,
                    isExpanded = isExpanded,
                    layoutMetrics = layoutMetrics,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .zIndex(2f)
                )

                if (fabOpen) {
                    QuickActionsBottomSheet(
                        agg = agg,
                        vm = vm,
                        onNavigateFullForm = { target ->
                            fabOpen = false
                            requestNavigate(target)
                        },
                        onDismiss = { fabOpen = false }
                    )
                }

                if (moreSheetOpen) {
                    val navState by vm.navState.collectAsStateWithLifecycle()
                    MoreSectionsBottomSheet(
                        projectName = agg.project.name,
                        activeNav = navState.activeNav,
                        isSandboxActive = agg.project.isSandbox,
                        healthIssueCount = healthIssueCount,
                        onSelect = { nav ->
                            moreSheetOpen = false
                            requestNavigate(nav)
                        },
                        onStartTour = {
                            moreSheetOpen = false
                            vm.launchInteractiveTour(0)
                        },
                        onToggleSandbox = {
                            moreSheetOpen = false
                            if (agg.project.isSandbox) {
                                confirmExitSandbox = true
                            } else {
                                vm.enterSandboxTour()
                            }
                        },
                        onDismiss = { moreSheetOpen = false }
                    )
                }

                if (projectSheetOpen) {
                    ProjectSwitcherDialog(
                        projects = dataState.projects,
                        activeProjectId = agg.project.id,
                        recentProjectIds = prefs.recentProjectIds,
                        onSelect = { p ->
                            projectSheetOpen = false
                            vm.switchProject(p.id, p.name)
                        },
                        onManageProjects = {
                            projectSheetOpen = false
                            requestNavigate(NavKey.PROJECTS)
                        },
                        onDismiss = { projectSheetOpen = false }
                    )
                }

                if (confirmUnlockPeriod) {
                    ConfirmDialog(
                        title = "باز کردن قفل دوره مالی",
                        message = "آیا می‌خواهید قفل دوره مالی باز شود تا امکان ثبت و ویرایش اطلاعات دوباره فعال گردد؟",
                        confirmText = "بله، قفل باز شود",
                        onCancel = { confirmUnlockPeriod = false },
                        onConfirm = {
                            confirmUnlockPeriod = false
                            vm.setProjectLocked(false)
                        }
                    )
                }

                if (confirmExitSandbox) {
                    ConfirmDialog(
                        title = "خروج از محیط آزمایشی",
                        message = "با خروج از محیط آزمایشی، تمام تغییرات تمرینی حذف شده و به پروژه واقعی بازمی‌گردید.",
                        confirmText = "خروج و حذف داده‌های آزمایشی",
                        onCancel = { confirmExitSandbox = false },
                        onConfirm = {
                            confirmExitSandbox = false
                            vm.exitSandboxTour()
                        }
                    )
                }

                pendingNavAfterDiscard?.let { target ->
                    ConfirmDialog(
                        title = "تغییرات ذخیره‌نشده",
                        message = "در فرم فعلی تغییراتی وارد کرده‌اید که هنوز ذخیره نشده است. با خروج، این تغییرات از بین می‌روند.",
                        confirmText = "خروج بدون ذخیره",
                        cancelText = "ماندن در فرم",
                        danger = true,
                        onCancel = { pendingNavAfterDiscard = null },
                        onConfirm = {
                            pendingNavAfterDiscard = null
                            vm.discardUnsavedFormChanges()
                            vm.navigateTo(target)
                        }
                    )
                }

                if (pendingBackDiscard) {
                    ConfirmDialog(
                        title = "تغییرات ذخیره‌نشده",
                        message = "در فرم فعلی تغییرات ذخیره‌نشده وجود دارد. آیا مایل به خروج و نادیده‌گرفتن آن‌ها هستید؟",
                        confirmText = "خروج بدون ذخیره",
                        cancelText = "ماندن در فرم",
                        danger = true,
                        onCancel = { pendingBackDiscard = false },
                        onConfirm = {
                            pendingBackDiscard = false
                            vm.discardUnsavedFormChanges()
                            vm.navigateBack()
                        }
                    )
                }

                if (commandPaletteOpen) {
                    val navCommands = NavKey.entries.map { key ->
                        PaletteCommandItem(
                            id = "nav_${key.routeId}",
                            title = key.title,
                            subtitle = "رفتن به بخش ${key.shortLabel}",
                            navKey = key,
                            onRun = { requestNavigate(key) }
                        )
                    }
                    val actionCommands = buildList {
                        add(
                            PaletteCommandItem(
                                id = "act_privacy",
                                title = if (chromeState.privacyMode) "نمایش مبالغ (خروج از حالت محرمانه)" else "فعال‌سازی حالت محرمانه",
                                subtitle = "تغییر وضعیت نمایش مبالغ در کل برنامه",
                                onRun = { vm.togglePrivacyMode() }
                            )
                        )
                        add(
                            PaletteCommandItem(
                                id = "act_snapshot",
                                title = "ثبت اسنپ‌شات پشتیبان فوری",
                                subtitle = "ایجاد نسخه بازیابی محلی همین لحظه",
                                onRun = { vm.createImmediateAutoSnapshot() }
                            )
                        )
                        add(
                            PaletteCommandItem(
                                id = "act_shortcuts",
                                title = "راهنمای کلیدهای میانبر",
                                subtitle = "مشاهده فهرست میانبرهای صفحه‌کلید",
                                onRun = { shortcutsDialogOpen = true }
                            )
                        )
                        if (lockEnabled) {
                            add(
                                PaletteCommandItem(
                                    id = "act_lock",
                                    title = "قفل فوری برنامه",
                                    subtitle = "بازگشت به صفحه ورود رمز",
                                    onRun = { vm.lockSessionNow() }
                                )
                            )
                        }
                    }
                    CommandPaletteDialog(
                        commands = navCommands + actionCommands,
                        onDismiss = { commandPaletteOpen = false }
                    )
                }

                if (shortcutsDialogOpen) {
                    KeyboardShortcutsDialog(
                        onDismiss = { shortcutsDialogOpen = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarRailHost(
    activeProject: DomainProject,
    prefs: AppPrefs,
    healthIssueCount: Int,
    vm: StayarViewModel,
    onOpenProjectSwitcher: () -> Unit,
    onNavigate: (NavKey) -> Unit
) {
    val navState by vm.navState.collectAsStateWithLifecycle()
    StayarSidebarRail(
        activeNav = navState.activeNav,
        activeProject = activeProject,
        expanded = prefs.railExpanded,
        healthIssueCount = healthIssueCount,
        soundEnabled = prefs.soundEnabled,
        lastBackupAt = prefs.lastBackupAt ?: prefs.lastExport,
        onToggleExpanded = { vm.setRailExpanded(!prefs.railExpanded) },
        onToggleSound = { vm.setSoundEnabled(!prefs.soundEnabled) },
        onOpenProjectSwitcher = onOpenProjectSwitcher,
        onNavigate = onNavigate
    )
}

@Composable
private fun TopBarHost(
    activeProject: DomainProject,
    prefs: AppPrefs,
    privacyMode: Boolean,
    lockEnabled: Boolean,
    isExpanded: Boolean,
    vm: StayarViewModel,
    onTopBarBottomChanged: (Float) -> Unit,
    onNavigate: (NavKey) -> Unit,
    onOpenProjectSwitcher: () -> Unit,
    onRequestUnlock: () -> Unit,
    onExitSandbox: () -> Unit
) {
    val a11y = LocalStayarA11y.current
    val navState by vm.navState.collectAsStateWithLifecycle()
    val saveState by vm.saveState.collectAsStateWithLifecycle()
    val tourState by vm.tourState.collectAsStateWithLifecycle()
    val tourActive = LocalTourSpotlightRegistry.current?.isTourActive == true

    Column(
        modifier = if (tourActive) {
            Modifier.onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    onTopBarBottomChanged(coords.boundsInRoot().bottom)
                }
            }
        } else {
            Modifier
        }
    ) {
        StayarCompactTopBar(
            activeProject = activeProject,
            privacyMode = privacyMode,
            lastBackupAt = prefs.lastBackupAt ?: prefs.lastExport,
            operators = prefs.operators,
            activeOperatorId = prefs.lastOperatorId,
            appLockEnabled = lockEnabled,
            saveStatus = saveState.saveStatus,
            onBrandClick = {
                val nextNav = if (navState.activeNav == NavKey.TODAY) NavKey.DASHBOARD else NavKey.TODAY
                onNavigate(nextNav)
            },
            onOpenProjectSwitcher = onOpenProjectSwitcher,
            onSelectOperator = { vm.setLastOperatorId(it) },
            onTogglePrivacy = { vm.togglePrivacyMode() },
            onOpenBackup = { onNavigate(NavKey.SETTINGS) },
            onRequestUnlock = onRequestUnlock,
            onLockAppNow = { vm.lockSessionNow() },
            canRetrySave = saveState.canRetryLastSave,
            onRetrySave = { vm.retryLastSave() },
            highlightProjectSwitcher = tourState.coachStepIndex == 0,
            highlightPrivacyToggle = tourState.coachStepIndex == 7,
            showBackupLabel = isExpanded
        )
        AnimatedVisibility(
            visible = activeProject.isSandbox,
            enter = if (a11y.reduceMotion) EnterTransition.None else expandVertically() + fadeIn(),
            exit = if (a11y.reduceMotion) ExitTransition.None else shrinkVertically() + fadeOut()
        ) {
            SandboxStickyBanner(
                onExitSandbox = onExitSandbox,
                showResumeTour = activeProject.id == StayarRepository.SANDBOX_TOUR_PROJECT_ID && tourState.coachStepIndex == null,
                compact = tourState.coachStepIndex != null,
                onResumeTour = {
                    vm.launchInteractiveTour((prefs.tourState.step - 1).coerceIn(0, 11))
                }
            )
        }
    }
}

@Composable
private fun BottomBarHost(
    moreSheetOpen: Boolean,
    pendingTodayCount: Int,
    healthIssueCount: Int,
    vm: StayarViewModel,
    onSelectTab: (NavKey) -> Unit,
    onCenterAddClick: () -> Unit,
    onToggleMore: () -> Unit
) {
    val navState by vm.navState.collectAsStateWithLifecycle()
    StayarBottomBar(
        activeNav = navState.activeNav,
        moreSheetOpen = moreSheetOpen,
        pendingAttendanceCount = pendingTodayCount,
        healthIssueCount = healthIssueCount,
        onSelectTab = onSelectTab,
        onCenterAddClick = onCenterAddClick,
        onToggleMore = onToggleMore
    )
}

internal data class TabDestination(
    val projectId: String,
    val nav: NavKey
)

internal fun tabSaveableKey(projectId: String, nav: NavKey): String = "$projectId::${nav.routeId}"

@Composable
private fun MainContentHost(
    agg: ProjectAggregate,
    computed: StayarEngine.ComputeResult,
    prefs: AppPrefs,
    dashboardWindow: String,
    pendingPeerTransfer: PeerTransferPrefill?,
    snapshots: StableList<com.workshop.ledger.data.BackupSnapshotSummary>,
    pinSetRecoveryCode: String?,
    projects: StableList<DomainProject>,
    isExpanded: Boolean,
    vm: StayarViewModel,
    onNavigate: (NavKey) -> Unit,
    onRequestUnlock: () -> Unit
) {
    val a11y = LocalStayarA11y.current
    val navState by vm.navState.collectAsStateWithLifecycle()
    val dataState by vm.dataState.collectAsStateWithLifecycle()
    val saveableStateHolder = rememberSaveableStateHolder()
    val activeProjectId = agg.project.id
    val latestProjectId by rememberUpdatedState(activeProjectId)
    val latestReduceMotion by rememberUpdatedState(a11y.reduceMotion)
    var lastProjectId by remember { mutableStateOf(activeProjectId) }

    LaunchedEffect(activeProjectId) {
        val prevProjectId = lastProjectId
        if (prevProjectId != activeProjectId) {
            lastProjectId = activeProjectId
            if (!latestReduceMotion) {
                delay(350L)
            }
            if (latestProjectId != prevProjectId) {
                NavKey.entries.forEach { key ->
                    saveableStateHolder.removeState(tabSaveableKey(prevProjectId, key))
                }
            }
        }
    }

    val destination = TabDestination(projectId = activeProjectId, nav = navState.activeNav)

    AnimatedContent(
        targetState = destination,
        transitionSpec = {
            if (a11y.reduceMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else if (initialState.projectId != targetState.projectId) {
                fadeIn(tween(200, easing = StayarMotionEasing))
                    .togetherWith(fadeOut(tween(140, easing = StayarMotionEasing)))
            } else {
                fun primaryTabRank(nav: NavKey): Int? = when (nav) {
                    NavKey.TODAY -> 0
                    NavKey.ATTENDANCE -> 1
                    NavKey.DASHBOARD -> 2
                    else -> null
                }
                val fromRank = primaryTabRank(initialState.nav)
                val toRank = primaryTabRank(targetState.nav)
                if (fromRank != null && toRank != null && fromRank != toRank) {
                    val dirSign = if (toRank > fromRank) -1 else 1
                    (slideInHorizontally(tween(240, easing = StayarMotionEasing)) { dirSign * (it / 7) } +
                        fadeIn(tween(220, easing = StayarMotionEasing)))
                        .togetherWith(
                            slideOutHorizontally(tween(180, easing = StayarMotionEasing)) { -dirSign * (it / 8) } +
                                fadeOut(tween(150, easing = StayarMotionEasing))
                        )
                } else {
                    (fadeIn(tween(230, easing = StayarMotionEasing)) +
                        scaleIn(initialScale = 0.975f, animationSpec = tween(230, easing = StayarMotionEasing)) +
                        slideInVertically(tween(230, easing = StayarMotionEasing)) { it / 32 })
                        .togetherWith(
                            fadeOut(tween(150, easing = StayarMotionEasing)) +
                                scaleOut(targetScale = 0.985f, animationSpec = tween(150))
                        )
                }
            }
        },
        label = "stayar_main_nav_transition"
    ) { dest ->
        val currentNav = dest.nav
        saveableStateHolder.SaveableStateProvider(key = tabSaveableKey(dest.projectId, currentNav)) {
            when (currentNav) {
                NavKey.TODAY -> TodayScreen(
                    agg = agg,
                    R = computed,
                    isExpandedWidth = isExpanded,
                    onNavigate = onNavigate,
                    vm = vm,
                    preResolved = dataState.resolvedAttendance
                )
                NavKey.DASHBOARD -> DashboardScreen(
                    agg = agg,
                    R = computed,
                    appPrefs = prefs,
                    dashboardWindow = dashboardWindow,
                    isExpandedWidth = isExpanded,
                    onNavigate = onNavigate,
                    onRequestUnlock = onRequestUnlock,
                    vm = vm,
                    preResolved = dataState.resolvedAttendance
                )
                NavKey.ATTENDANCE -> AttendanceScreen(
                    agg = agg,
                    R = computed,
                    onNavigate = onNavigate,
                    vm = vm,
                    preResolved = dataState.resolvedAttendance
                )
                NavKey.EXPENSES,
                NavKey.RECEIPTS,
                NavKey.PAYOUTS,
                NavKey.ADJUSTMENTS,
                NavKey.TRANSFERS,
                NavKey.WAGES,
                NavKey.USERS -> CrudScreen(
                    mode = currentNav,
                    agg = agg,
                    R = computed,
                    pendingPeerTransfer = pendingPeerTransfer,
                    onNavigate = onNavigate,
                    vm = vm
                )
                NavKey.SETTINGS -> SettingsBackupScreen(
                    agg = agg,
                    appPrefs = prefs,
                    snapshots = snapshots,
                    pinSetRecoveryCode = pinSetRecoveryCode,
                    vm = vm
                )
                NavKey.REPORTS -> ReportsScreen(
                    agg = agg,
                    R = computed,
                    onRequestUnlock = onRequestUnlock,
                    vm = vm
                )
                NavKey.SETTLEMENT -> SettlementWizardScreen(
                    agg = agg,
                    onNavigate = onNavigate,
                    onRequestUnlock = onRequestUnlock,
                    vm = vm,
                    preResolved = dataState.resolvedAttendance
                )
                NavKey.HEALTH -> HealthScreen(
                    agg = agg,
                    R = computed,
                    onNavigate = onNavigate,
                    vm = vm
                )
                NavKey.PROJECTS -> ProjectsScreen(
                    projects = projects,
                    activeProjectId = agg.project.id,
                    vm = vm
                )
                NavKey.GUIDE -> GuideScreen(
                    appPrefs = prefs,
                    onNavigate = onNavigate,
                    vm = vm
                )
            }
        }
    }
}

@Composable
private fun ToastOverlayHost(
    vm: StayarViewModel,
    isExpanded: Boolean,
    layoutMetrics: TourLayoutMetricsHolder,
    modifier: Modifier = Modifier
) {
    val a11y = LocalStayarA11y.current
    val density = LocalDensity.current
    val toast by vm.toastState.collectAsStateWithLifecycle()

    LaunchedEffect(toast?.id) {
        if (toast != null) {
            delay(7000L)
            vm.clearToast()
        }
    }

    val bottomDockedCoachHeightDp = with(density) { layoutMetrics.bottomDockedCoachHeightPx.toDp() }
    val targetBottomPadding = computeToastBottomPaddingDp(
        isExpandedWidth = isExpanded,
        bottomDockedCoachHeightDp = bottomDockedCoachHeightDp
    )
    val animatedBottomPadding by animateDpAsState(
        targetValue = targetBottomPadding,
        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
        label = "toast_bottom_padding"
    )

    AnimatedVisibility(
        visible = toast != null,
        enter = if (a11y.reduceMotion) EnterTransition.None else fadeIn(tween(180)) + slideInVertically(tween(220, easing = StayarMotionEasing)) { it / 2 },
        exit = if (a11y.reduceMotion) ExitTransition.None else fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
        modifier = modifier
            .navigationBarsPadding()
            .imePadding()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = animatedBottomPadding
            )
    ) {
        toast?.let { activeToast ->
            AppToastSnackbar(
                message = activeToast.message,
                isError = activeToast.isError,
                undoAuditId = activeToast.undoAuditId,
                onUndo = { aid ->
                    vm.clearToast()
                    vm.undoOrRestoreAudit(aid)
                },
                onDismiss = { vm.clearToast() }
            )
        }
    }
}

@Composable
private fun BoxScope.TourOverlayHost(
    inSandbox: Boolean,
    isExpanded: Boolean,
    hasLocalModalOpen: Boolean,
    spotlightRegistry: TourSpotlightRegistry,
    layoutMetrics: TourLayoutMetricsHolder,
    lastInteractionAtMs: AtomicLong,
    vm: StayarViewModel,
    onNavigate: (NavKey) -> Unit
) {
    val tourState by vm.tourState.collectAsStateWithLifecycle()
    val activeStepIdx = tourState.coachStepIndex
    val isTourActive = activeStepIdx != null

    SideEffect {
        spotlightRegistry.setTourActive(isTourActive)
    }
    LaunchedEffect(isTourActive) {
        if (!isTourActive && layoutMetrics.bottomDockedCoachHeightPx != 0) {
            layoutMetrics.bottomDockedCoachHeightPx = 0
        }
    }
    DisposableEffect(spotlightRegistry, layoutMetrics) {
        onDispose {
            spotlightRegistry.setTourActive(false)
            layoutMetrics.bottomDockedCoachHeightPx = 0
        }
    }

    // Auto-clear soft nudge after `TOUR_NUDGE_DURATION_MS`
    LaunchedEffect(tourState.tourNudgeId) {
        if (tourState.tourNudgeMessage != null) {
            delay(StayarTourCatalog.TOUR_NUDGE_DURATION_MS)
            vm.clearTourSoftNudge()
        }
    }

    if (activeStepIdx != null) {
        val navState by vm.navState.collectAsStateWithLifecycle()
        val toast by vm.toastState.collectAsStateWithLifecycle()
        var coachPlacedAtTop by remember { mutableStateOf(false) }

        val overlayOpen = hasLocalModalOpen ||
            tourState.showSandboxCompletionDialog ||
            spotlightRegistry.activeModalCount > 0

        val activeStepSpec = remember(activeStepIdx) { StayarTourCatalog.getStep(activeStepIdx) }
        val activeTargetKey by remember(activeStepSpec, spotlightRegistry, layoutMetrics) {
            derivedStateOf {
                activeStepSpec?.let {
                    spotlightRegistry.findVisibleTargetKey(it.targetKeys, layoutMetrics.rootSize)
                }
            }
        }
        val activeTargetRect by remember(activeTargetKey, spotlightRegistry) {
            derivedStateOf {
                activeTargetKey?.let { spotlightRegistry.getTargetBounds(it) }
            }
        }
        LaunchedEffect(activeTargetKey, overlayOpen) {
            val activeKeys = if (!overlayOpen && activeTargetKey != null) listOf(activeTargetKey!!) else emptyList()
            spotlightRegistry.setActiveTargetKeys(activeKeys)
        }

        // 8-second idle hint timer (`TOUR_IDLE_HINT_MS`) using non-reactive AtomicLong timestamp
        LaunchedEffect(activeStepIdx, tourState.tourHintPulseNonce, overlayOpen) {
            if (overlayOpen) return@LaunchedEffect
            val startedAt = SystemClock.elapsedRealtime()
            while (true) {
                val lastActivity = maxOf(startedAt, lastInteractionAtMs.get())
                val remaining = StayarTourCatalog.TOUR_IDLE_HINT_MS - (SystemClock.elapsedRealtime() - lastActivity)
                if (remaining <= 0L) {
                    // Idle only pulses the target; the alternative path opens from the explicit hint button.
                    vm.triggerTourHintPulse(showAltPath = false)
                    break
                }
                delay(remaining.coerceAtLeast(100L).coerceAtMost(1_000L))
            }
        }

        TourSpotlightOverlay(
            visible = !overlayOpen,
            targetRect = activeTargetRect,
            coachRect = spotlightRegistry.coachBounds,
            coachPlacedAtTop = coachPlacedAtTop,
            hintPulseNonce = tourState.tourHintPulseNonce
        )

        StayarTourCoachOverlay(
            stepIndex = activeStepIdx,
            activeNav = navState.activeNav,
            verifiedSteps = tourState.verifiedTourSteps,
            overlayOpen = overlayOpen,
            hasUndoToast = toast?.undoAuditId != null,
            lastCelebratedStepIndex = tourState.lastCelebratedStepIndex,
            celebratedAtMs = tourState.celebratedAtMs,
            altPathVisible = tourState.tourAltPathVisible,
            nudgeMessage = tourState.tourNudgeMessage,
            hintPulseNonce = tourState.tourHintPulseNonce,
            targetRect = activeTargetRect,
            containerSize = layoutMetrics.rootSize,
            isExpandedWidth = isExpanded,
            topChromeHeightPx = layoutMetrics.topChromeHeightPx,
            onPrev = { vm.prevCoachStep() },
            onNext = { vm.nextCoachStep(celebrateCurrent = (activeStepIdx + 1) in tourState.verifiedTourSteps) },
            onSkip = { vm.skipCoachStep() },
            onDismiss = { vm.dismissCoachTour(declinePermanently = false) },
            onDeclinePermanently = { vm.dismissCoachTour(declinePermanently = true) },
            onGotoStepScreen = { nav -> onNavigate(nav) },
            onTriggerUndoDemo = { vm.triggerUndoDemoChange() },
            onTriggerHintPulse = { vm.triggerTourHintPulse(showAltPath = true) },
            onToggleAltPath = vm::toggleTourAltPath,
            onCoachBoundsChanged = { spotlightRegistry.updateCoachBounds(it) },
            onCoachPlacedAtTopChanged = { coachPlacedAtTop = it },
            isSandbox = inSandbox,
            onResetSandbox = { vm.resetSandboxTour() },
            onBottomDockHeightChanged = { h ->
                if (layoutMetrics.bottomDockedCoachHeightPx != h) {
                    layoutMetrics.bottomDockedCoachHeightPx = h
                }
            }
        )
    }

    if (tourState.showSandboxCompletionDialog) {
        TourCompletionMedalDialog(
            inSandbox = inSandbox,
            onStayInSandbox = { vm.dismissSandboxCompletionDialog() },
            onExitSandbox = {
                vm.dismissSandboxCompletionDialog()
                vm.exitSandboxTour()
            }
        )
    }
}
