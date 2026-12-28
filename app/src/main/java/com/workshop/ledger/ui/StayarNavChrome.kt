package com.workshop.ledger.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.workshop.ledger.ui.icons.StayarIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.workshop.ledger.BuildConfig
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainOperator
import com.workshop.ledger.domain.DomainProject
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.MoneyInput
import com.workshop.ledger.ui.tour.PreTourIntroCard
import com.workshop.ledger.ui.tour.TourTargets
import com.workshop.ledger.ui.tour.tourTarget
import com.workshop.ledger.ui.components.QuickTileArtwork
import com.workshop.ledger.ui.components.QuickTileKind
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarCounterRoll
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarEmblem
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.WorkshopIllustKind
import com.workshop.ledger.ui.components.WorkshopIllustration
import com.workshop.ledger.ui.components.rememberStayarFloatOffsetDp
import com.workshop.ledger.ui.components.rememberStayarPulseAlpha
import com.workshop.ledger.ui.components.stayarPressScale
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarGradients
import com.workshop.ledger.ui.theme.StayarMotionEasing

@Composable
fun StayarBrandLogoBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        shadowElevation = 0.dp,
        modifier = modifier.size(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            StayarEmblem(size = 34.dp)
        }
    }
}

@Composable
fun StayarCompactTopBar(
    activeProject: DomainProject,
    privacyMode: Boolean,
    lastBackupAt: Long?,
    operators: List<DomainOperator>,
    activeOperatorId: String?,
    appLockEnabled: Boolean,
    saveStatus: SaveStatus,
    onBrandClick: () -> Unit,
    onOpenProjectSwitcher: () -> Unit,
    onSelectOperator: (String) -> Unit,
    onTogglePrivacy: () -> Unit,
    onOpenBackup: () -> Unit,
    onRequestUnlock: () -> Unit,
    onLockAppNow: () -> Unit,
    canRetrySave: Boolean = false,
    onRetrySave: () -> Unit = {},
    highlightProjectSwitcher: Boolean = false,
    highlightPrivacyToggle: Boolean = false,
    showBackupLabel: Boolean = false
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val touchSize = a11y.minTouchTarget.coerceAtLeast(48.dp)
    val isBackupFresh = remember(lastBackupAt) {
        lastBackupAt != null &&
            (System.currentTimeMillis() - lastBackupAt) <= DomainConstants.BACKUP_FRESH_DAYS * 24L * 3600L * 1000L
    }
    var overflowMenuOpen by remember { mutableStateOf(false) }
    val activeOperators = remember(operators) { operators.filter { it.active } }
    val activeOp = activeOperators.find { it.id == activeOperatorId } ?: activeOperators.firstOrNull()
    val hasAttentionBadge = activeProject.locked || !isBackupFresh

    val targetDotColor = when (saveStatus) {
        SaveStatus.SAVING -> c.accent
        SaveStatus.SAVED -> c.credit
        SaveStatus.FAILED -> c.debit
        SaveStatus.IDLE -> if (activeProject.isSandbox) c.warn else c.brandGold
    }
    val dotSemantics = when (saveStatus) {
        SaveStatus.SAVING -> DomainStrings.SAVE_SAVING
        SaveStatus.SAVED -> DomainStrings.SAVE_SAVED
        SaveStatus.FAILED -> DomainStrings.SAVE_FAILED
        SaveStatus.IDLE -> if (activeProject.isSandbox) "محیط آزمایشی" else "پروژه فعال"
    }
    val animatedDotColor by animateColorAsState(
        targetValue = targetDotColor,
        animationSpec = if (a11y.reduceMotion) snap() else tween(220, easing = StayarMotionEasing),
        label = "topbar_save_dot_color"
    )
    val dotPulseAlpha = rememberStayarPulseAlpha(
        enabled = saveStatus == SaveStatus.SAVING && !a11y.reduceMotion,
        minAlpha = 0.35f,
        maxAlpha = 1f,
        durationMs = 800
    )
    val dotScale by animateFloatAsState(
        targetValue = if (saveStatus == SaveStatus.SAVED) 1.22f else 1f,
        animationSpec = if (a11y.reduceMotion) snap() else spring(
            dampingRatio = 0.6f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "topbar_save_dot_scale"
    )

    Surface(
        color = c.bgElev,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StayarBrandLogoBox(onClick = onBrandClick)

                // Prioritized Project Switcher with integrated save-status dot
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Surface(
                        onClick = onOpenProjectSwitcher,
                        shape = RoundedCornerShape(10.dp),
                        color = if (highlightProjectSwitcher) c.accent.copy(alpha = 0.12f) else c.bg,
                        border = BorderStroke(
                            width = if (highlightProjectSwitcher || c.isSunMode) 2.dp else 1.dp,
                            color = if (highlightProjectSwitcher) c.accent else c.borderStrong
                        ),
                        modifier = Modifier
                            .widthIn(max = if (showBackupLabel) 320.dp else 260.dp)
                            .heightIn(min = touchSize.coerceAtMost(48.dp))
                            .tourTarget(TourTargets.OPEN_PROJECT)
                            .testTag("topbar_project_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .semantics { contentDescription = dotSemantics }
                                    .graphicsLayer {
                                        alpha = if (saveStatus == SaveStatus.SAVING) dotPulseAlpha else 1f
                                        scaleX = dotScale
                                        scaleY = dotScale
                                    }
                                    .clip(CircleShape)
                                    .background(animatedDotColor)
                            )
                            Text(
                                text = activeProject.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (activeProject.locked) {
                                Icon(
                                    imageVector = StayarIcons.LockFilled,
                                    contentDescription = "دوره مالی قفل است",
                                    tint = c.debitAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Icon(
                                imageVector = StayarIcons.ChevronDown,
                                contentDescription = "انتخاب پروژه",
                                tint = c.textDim,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Direct Action 1 (max 2 direct actions): Privacy Eye Toggle (Tour Step 7 target)
                val eyeHighlighted = privacyMode || highlightPrivacyToggle
                Surface(
                    onClick = onTogglePrivacy,
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        eyeHighlighted -> c.accent.copy(alpha = 0.14f)
                        c.isSunMode -> c.bgElev
                        else -> Color.Transparent
                    },
                    border = when {
                        highlightPrivacyToggle || c.isSunMode -> BorderStroke(2.dp, if (eyeHighlighted) c.accent else c.borderStrong)
                        privacyMode -> BorderStroke(1.dp, c.accent)
                        else -> null
                    },
                    modifier = Modifier
                        .size(touchSize)
                        .tourTarget(TourTargets.TOGGLE_CONF)
                        .testTag("topbar_privacy_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AnimatedContent(
                            targetState = privacyMode,
                            transitionSpec = {
                                StayarMotion.popEnter(a11y.reduceMotion) togetherWith StayarMotion.popExit(a11y.reduceMotion)
                            },
                            label = "privacy_eye_icon"
                        ) { isPriv ->
                            Icon(
                                imageVector = if (isPriv) StayarIcons.VisibilityOff else StayarIcons.Visibility,
                                contentDescription = if (isPriv) "نمایش مبالغ" else "حالت محرمانه",
                                tint = if (eyeHighlighted) c.accent else c.text,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                // Overflow Menu (⋯): Backup, Lock/Unlock Period, App Lock, and Active Operator
                Box {
                    val bkpColor = if (isBackupFresh) c.credit else c.warn
                    IconButton(
                        onClick = { overflowMenuOpen = true },
                        modifier = Modifier
                            .size(touchSize)
                            .testTag("topbar_more_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = StayarIcons.MoreHorizontal,
                                contentDescription = "گزینه‌های بیشتر",
                                tint = c.text,
                                modifier = Modifier.size(22.dp)
                            )
                            if (hasAttentionBadge) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 3.dp, y = (-3).dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (activeProject.locked) c.debitAccent else c.warn)
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = overflowMenuOpen,
                        onDismissRequest = { overflowMenuOpen = false },
                        containerColor = c.bgElev
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            // Save status summary item (read-only informational indicator)
                            if (saveStatus != SaveStatus.IDLE) {
                                val (statusText, statusTint) = when (saveStatus) {
                                    SaveStatus.SAVING -> DomainStrings.SAVE_SAVING to c.accent
                                    SaveStatus.SAVED -> DomainStrings.SAVE_SAVED to c.credit
                                    SaveStatus.FAILED -> DomainStrings.SAVE_FAILED to c.debit
                                    SaveStatus.IDLE -> "" to c.textDim
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = statusText,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = statusTint
                                        )
                                    },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(statusTint)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuOpen = false
                                        if (saveStatus == SaveStatus.FAILED && canRetrySave) {
                                            onRetrySave()
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = touchSize)
                                )
                                HorizontalDivider(color = c.border)
                            }

                            // Backup Freshness Action
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isBackupFresh) "پشتیبان‌گیری (به‌روز)" else "پشتیبان‌گیری (توصیه می‌شود)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = c.text
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = StayarIcons.Shield,
                                        contentDescription = null,
                                        tint = bkpColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                onClick = {
                                    overflowMenuOpen = false
                                    onOpenBackup()
                                },
                                modifier = Modifier
                                    .heightIn(min = touchSize)
                                    .testTag("topbar_backup_button")
                            )

                            // Period Unlock / App Lock Action
                            if (activeProject.locked) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "باز کردن قفل دوره مالی",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = c.debitAccent
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = StayarIcons.LockFilled,
                                            contentDescription = null,
                                            tint = c.debitAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuOpen = false
                                        onRequestUnlock()
                                    },
                                    modifier = Modifier
                                        .heightIn(min = touchSize)
                                        .testTag("topbar_lock_button")
                                )
                            } else if (appLockEnabled) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "قفل سریع برنامه",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = c.text
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = StayarIcons.Lock,
                                            contentDescription = null,
                                            tint = c.textDim,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuOpen = false
                                        onLockAppNow()
                                    },
                                    modifier = Modifier
                                        .heightIn(min = touchSize)
                                        .testTag("topbar_app_lock_button")
                                )
                            }

                            // Active Operator / Partner Switcher (when >1 operators configured)
                            if (activeOperators.size > 1 && activeOp != null) {
                                HorizontalDivider(color = c.border)
                                Text(
                                    text = "شریک فعال",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = c.textDim,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                                activeOperators.forEach { op ->
                                    val selected = op.id == activeOp.id
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (selected) "${op.name} (فعال)" else op.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                                color = if (selected) c.accent else c.text
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (selected) StayarIcons.CheckCircle else StayarIcons.Groups,
                                                contentDescription = null,
                                                tint = if (selected) c.accent else c.textDim,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        },
                                        onClick = {
                                            overflowMenuOpen = false
                                            onSelectOperator(op.id)
                                        },
                                        modifier = Modifier
                                            .heightIn(min = touchSize)
                                            .then(if (selected) Modifier.testTag("topbar_operator_chip") else Modifier)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Show full text banner only when save fails so user always has clear recovery action
            AnimatedVisibility(
                visible = saveStatus == SaveStatus.FAILED,
                enter = StayarMotion.sectionEnter(a11y.reduceMotion),
                exit = StayarMotion.sectionExit(a11y.reduceMotion)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (c.isSunMode) c.bgElev2 else c.debitTint)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = DomainStrings.SAVE_FAILED,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = c.debit
                    )
                    if (canRetrySave) {
                        TextButton(
                            onClick = onRetrySave,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier
                                .heightIn(min = touchSize)
                                .testTag("save_retry_button")
                        ) {
                            Text(
                                text = "تلاش مجدد",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.debit
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = c.border, thickness = a11y.cardBorderWidth)
        }
    }
}

@Composable
fun SandboxStickyBanner(
    onExitSandbox: () -> Unit,
    showResumeTour: Boolean = false,
    onResumeTour: (() -> Unit)? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    Surface(
        color = if (c.isSunMode) c.bgElev else c.sbxBg,
        border = BorderStroke(a11y.cardBorderWidth, c.warnBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (compact) "محیط آزمایشی (پروژه تمرینی)" else DomainStrings.SANDBOX_BANNER,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = c.warn,
                maxLines = if (compact) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (showResumeTour && onResumeTour != null) {
                OutlinedButton(
                    onClick = onResumeTour,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(a11y.cardBorderWidth, c.accent),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("sandbox_resume_tour_button")
                ) {
                    Text(
                        text = "ادامه تور",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.accent
                    )
                }
            }
            OutlinedButton(
                onClick = onExitSandbox,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(a11y.cardBorderWidth, c.warn),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .testTag("sandbox_exit_button")
            ) {
                Icon(
                    imageVector = StayarIcons.ExitToApp,
                    contentDescription = null,
                    tint = c.warn,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "خروج از آزمایشی",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.warn
                )
            }
        }
    }
}

@Composable
fun StayarSidebarRail(
    activeNav: NavKey,
    activeProject: DomainProject,
    expanded: Boolean,
    healthIssueCount: Int,
    soundEnabled: Boolean,
    lastBackupAt: Long?,
    onToggleExpanded: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenProjectSwitcher: () -> Unit,
    onNavigate: (NavKey) -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val isBackupFresh = lastBackupAt != null &&
        (System.currentTimeMillis() - lastBackupAt) <= DomainConstants.BACKUP_FRESH_DAYS * 24L * 3600L * 1000L

    val railWidth by animateDpAsState(
        targetValue = if (expanded) 252.dp else 78.dp,
        animationSpec = StayarMotion.gentleSpring(a11y.reduceMotion),
        label = "sidebar_rail_width"
    )
    Surface(
        color = c.bgElev,
        modifier = Modifier
            .width(railWidth)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (expanded) 12.dp else 8.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (expanded) Arrangement.SpaceBetween else Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (expanded) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StayarBrandLogoBox(onClick = { onNavigate(NavKey.TODAY) })
                        Column {
                            Text(
                                text = "اوستاغلام",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.accent
                            )
                            Text(
                                text = "دفتر حساب کارگاه",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onToggleExpanded,
                    modifier = Modifier.size(44.dp).testTag("rail_collapse_toggle")
                ) {
                    Icon(
                        imageVector = if (expanded) StayarIcons.MenuOpen else StayarIcons.Menu,
                        contentDescription = if (expanded) "جمع کردن منو" else "باز کردن منو",
                        tint = c.textDim
                    )
                }
            }

            if (expanded) {
                Surface(
                    onClick = onOpenProjectSwitcher,
                    shape = RoundedCornerShape(12.dp),
                    color = c.bgElev2,
                    border = BorderStroke(a11y.cardBorderWidth, c.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .tourTarget(TourTargets.OPEN_PROJECT)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (activeProject.isSandbox) c.warn else c.brandGold)
                            )
                            Text(
                                text = activeProject.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = StayarIcons.ArrowDropDown,
                            contentDescription = "تغییر پروژه",
                            tint = c.textDim,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = c.border)

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                STAYAR_RAIL_GROUPS.forEach { group ->
                    if (expanded) {
                        item(key = "grp_${group.title}") {
                            Text(
                                text = group.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.accent2,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    items(group.items, key = { it.first.routeId }) { (nav, label) ->
                        val active = activeNav == nav
                        val badge = if (nav == NavKey.HEALTH) healthIssueCount else 0
                        val itemBg = when {
                            !active -> Color.Transparent
                            c.isSunMode -> c.primaryBg
                            else -> c.bgElev2
                        }
                        val itemFg = when {
                            !active -> c.textDim
                            c.isSunMode -> c.primaryInk
                            else -> c.text
                        }
                        Surface(
                            onClick = { onNavigate(nav) },
                            shape = RoundedCornerShape(10.dp),
                            color = itemBg,
                            border = if (active) BorderStroke(if (c.isSunMode) 2.dp else 1.dp, c.borderStrong) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = a11y.minTouchTarget)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = if (expanded) Arrangement.spacedBy(10.dp) else Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = StayarIcons.forNav(nav, active),
                                    contentDescription = label,
                                    tint = itemFg,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (expanded) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = itemFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (badge > 0) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(c.debitAccent)
                                        ) {
                                            Text(
                                                text = ExactMath.toFaDigits(badge.coerceAtMost(99)),
                                                style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = c.border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (expanded) Arrangement.SpaceBetween else Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (soundEnabled) StayarIcons.VolumeOn else StayarIcons.VolumeOff,
                        contentDescription = if (soundEnabled) "قطع صدا" else "وصل صدا",
                        tint = if (soundEnabled) c.accent else c.textMute
                    )
                }
                if (expanded) {
                    StayarSubCard(
                        borderColor = if (isBackupFresh) c.credit else c.warn
                    ) {
                        Text(
                            text = if (isBackupFresh) "پشتیبان به‌روز" else "پشتیبان توصیه می‌شود",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isBackupFresh) c.credit else c.warn
                        )
                    }
                    Text(
                        text = "v${BuildConfig.VERSION_NAME.substringBeforeLast('.')}",
                        style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = c.textMute
                    )
                }
            }
        }
    }
}

@Composable
fun StayarBottomBar(
    activeNav: NavKey,
    moreSheetOpen: Boolean,
    pendingAttendanceCount: Int,
    healthIssueCount: Int,
    onSelectTab: (NavKey) -> Unit,
    onCenterAddClick: () -> Unit,
    onToggleMore: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val fabInteraction = remember { MutableInteractionSource() }
    val fabPressed by fabInteraction.collectIsPressedAsState()
    val hasFabLip = !c.isSunMode
    val fabLipHeight = if (hasFabLip) 2.dp else 0.dp
    val fabPressShift by animateDpAsState(
        targetValue = if (fabPressed && hasFabLip) fabLipHeight else 0.dp,
        animationSpec = if (a11y.reduceMotion) androidx.compose.animation.core.snap() else tween(100, easing = StayarMotionEasing),
        label = "bottom_fab_shift"
    )
    val fabShape = RoundedCornerShape(16.dp)
    val barHeight = if (a11y.gloveMode) 72.dp else 64.dp
    val fabOffsetY = if (a11y.gloveMode) (-6).dp else (-10).dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.bgElev)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
        ) {
            Surface(
                color = c.bgElev,
                border = null,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    HorizontalDivider(
                        color = c.border,
                        thickness = if (c.isSunMode) 2.dp else 1.dp,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val todayActive = activeNav == NavKey.TODAY && !moreSheetOpen
                        val attActive = activeNav == NavKey.ATTENDANCE && !moreSheetOpen
                        val dashActive = activeNav == NavKey.DASHBOARD && !moreSheetOpen
                        val moreActive = moreSheetOpen ||
                            (activeNav != NavKey.TODAY && activeNav != NavKey.ATTENDANCE && activeNav != NavKey.DASHBOARD)
                        BottomTabSlot(
                            label = "امروز",
                            icon = if (todayActive) StayarIcons.NavTodayActive else StayarIcons.NavToday,
                            active = todayActive,
                            badgeCount = 0,
                            badgeColor = c.debitAccent,
                            testTag = "bottom_tab_today",
                            onClick = { onSelectTab(NavKey.TODAY) },
                            modifier = Modifier.weight(1f)
                        )
                        BottomTabSlot(
                            label = "حضور",
                            icon = if (attActive) StayarIcons.NavAttendanceActive else StayarIcons.NavAttendance,
                            active = attActive,
                            badgeCount = pendingAttendanceCount,
                            badgeColor = c.debitAccent,
                            testTag = "bottom_tab_attendance",
                            onClick = { onSelectTab(NavKey.ATTENDANCE) },
                            modifier = Modifier.weight(1f)
                        )

                        // Reserved compact center slot for icon-only raised FAB (no long text label in Compact width)
                        Spacer(
                            modifier = Modifier
                                .width(68.dp)
                                .fillMaxHeight()
                        )

                        BottomTabSlot(
                            label = "داشبورد",
                            icon = if (dashActive) StayarIcons.NavDashboardActive else StayarIcons.NavDashboard,
                            active = dashActive,
                            badgeCount = 0,
                            badgeColor = c.accent,
                            testTag = "bottom_tab_dashboard",
                            onClick = { onSelectTab(NavKey.DASHBOARD) },
                            modifier = Modifier.weight(1f)
                        )
                        BottomTabSlot(
                            label = "بیشتر",
                            icon = if (moreActive) StayarIcons.NavMoreActive else StayarIcons.NavMore,
                            active = moreActive,
                            badgeCount = healthIssueCount,
                            badgeColor = c.debitAccent,
                            testTag = "bottom_tab_more",
                            onClick = onToggleMore,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Icon-only 56dp squircle FAB anchored cleanly in the center slot
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = fabOffsetY)
            ) {
                if (hasFabLip) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .offset(y = fabLipHeight)
                            .clip(fabShape)
                            .background(c.fabLip)
                    )
                }
                Surface(
                    onClick = onCenterAddClick,
                    interactionSource = fabInteraction,
                    shape = fabShape,
                    color = c.fabBg,
                    border = BorderStroke(2.dp, c.bgElev),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .size(56.dp)
                        .offset(y = fabPressShift)
                        .stayarPressScale(pressed = fabPressed, scaleDown = 0.92f)
                        .tourTarget(TourTargets.OPEN_FAB)
                        .semantics { contentDescription = "ثبت رکورد جدید" }
                        .testTag("speed_dial_fab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = StayarIcons.Add,
                            contentDescription = "ثبت رکورد جدید",
                            tint = c.fabInk,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomTabSlot(
    label: String,
    icon: ImageVector,
    active: Boolean,
    badgeCount: Int,
    badgeColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val iconScale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.92f
            active -> 1.04f
            else -> 1f
        },
        animationSpec = if (a11y.reduceMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "bottom_tab_icon_scale"
    )
    val indicatorFrac by animateFloatAsState(
        targetValue = if (active) 0.64f else 0f,
        animationSpec = tween(durationMillis = if (a11y.reduceMotion) 0 else 200, easing = StayarMotionEasing),
        label = "bottom_tab_indicator_f"
    )
    val tintColor by animateColorAsState(
        targetValue = if (active) c.text else c.textDim,
        animationSpec = tween(durationMillis = if (a11y.reduceMotion) 0 else 180),
        label = "bottom_tab_tint"
    )
    val tabDescription = if (badgeCount > 0) {
        "$label، ${ExactMath.toFaDigits(badgeCount.coerceAtMost(99))} مورد"
    } else {
        label
    }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        color = Color.Transparent,
        modifier = modifier
            .fillMaxHeight()
            .semantics { contentDescription = tabDescription }
            .testTag(testTag)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Bauhaus `.bb-item.is-active::before` crisp top indicator line flush with bar top
            if (indicatorFrac > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(indicatorFrac)
                        .height(2.dp)
                        .background(c.text)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
            ) {
                Box(
                    modifier = Modifier.size(width = 36.dp, height = 26.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tintColor,
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer(scaleX = iconScale, scaleY = iconScale)
                    )
                    androidx.compose.animation.AnimatedVisibility(
                        visible = badgeCount > 0,
                        enter = StayarMotion.popEnter(a11y.reduceMotion),
                        exit = StayarMotion.popExit(a11y.reduceMotion),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-4).dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 17.dp, minHeight = 17.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(badgeColor)
                                .padding(horizontal = 4.dp)
                        ) {
                            StayarCounterRoll(value = badgeCount.coerceAtMost(99)) { cntVal ->
                                Text(
                                    text = ExactMath.toFaDigits(cntVal),
                                    style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
                Text(
                    text = label,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = tintColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickActionsBottomSheet(
    agg: ProjectAggregate,
    vm: StayarViewModel,
    onNavigateFullForm: (NavKey) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val todayIso = remember { JalaliCalendar.todayGregIso() }

    val nonDeletedUsers = remember(agg.users) {
        agg.users
            .filter { it.deletedAt == null }
            .sortedWith(
                compareBy<com.workshop.ledger.domain.DomainUser> { DomainConstants.TYPE_ORDER[it.type] ?: 9 }
                    .thenBy { it.createdAt }
                    .thenBy { it.id }
            )
    }
    val masters = remember(nonDeletedUsers) { nonDeletedUsers.filter { it.type == "master" } }
    val nonMasters = remember(nonDeletedUsers) { nonDeletedUsers.filter { it.type != "master" } }
    val categories = remember(agg.categories) {
        agg.categories.filter { it.deletedAt == null }.sortedBy { it.sortOrder }
    }
    val userMap = remember(agg.users) { agg.users.associateBy { it.id } }

    var activeKind by remember { mutableStateOf(QuickTileKind.EXPENSE) }
    var amountRaw by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var selectedCatId by remember(categories) { mutableStateOf(categories.firstOrNull()?.id.orEmpty()) }
    var selectedPayerId by remember { mutableStateOf("shared") }
    var selectedUserId by remember(nonMasters, nonDeletedUsers) {
        mutableStateOf((nonMasters.firstOrNull() ?: nonDeletedUsers.firstOrNull())?.id.orEmpty())
    }
    var selectedMethod by remember { mutableStateOf("cash") }
    var selectedCheckStatus by remember { mutableStateOf("pending") }
    var receiptRangeKey by remember { mutableStateOf("today") } // today | month | period
    var formError by remember { mutableStateOf<String?>(null) }

    val (rDateFrom, rDateTo) = remember(receiptRangeKey, todayIso, agg.project.rangeFrom, agg.project.rangeTo) {
        when (receiptRangeKey) {
            "month" -> {
                val monthStart = JalaliCalendar.monthStartGregIso(todayIso)
                monthStart to todayIso
            }
            "period" -> {
                val from = agg.project.rangeFrom.ifBlank { todayIso }
                val to = agg.project.rangeTo.ifBlank { todayIso }.let { if (it < from) from else it }
                from to to
            }
            else -> todayIso to todayIso
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.bgElev
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionIconBadge(icon = StayarIcons.Add, tone = SectionBadgeTone.GOLD, size = 34.dp)
                    Text(
                        text = "ثبت سریع",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                }
                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    color = c.bgElev2,
                    border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, c.borderStrong),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(StayarIcons.Close, contentDescription = "بستن", tint = c.text, modifier = Modifier.size(18.dp))
                    }
                }
            }
            HorizontalDivider(color = c.border)

            // 3-Tile Architectural Selector (`.quick-tiles` from overlays_40423d5a.txt)
            val tiles = listOf(
                Triple(QuickTileKind.EXPENSE, "ثبت خرج", "quick_tile_expense"),
                Triple(QuickTileKind.RECEIPT, "ثبت دریافتی", "quick_tile_receipt"),
                Triple(QuickTileKind.PAYOUT, "ثبت پرداختی", "quick_tile_payout")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                tiles.forEach { (kind, label, tag) ->
                    val selected = activeKind == kind
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val hasLip = !c.isSunMode
                    val lipH = if (hasLip) 3.dp else 0.dp
                    val shift by animateDpAsState(
                        targetValue = if (pressed && hasLip) lipH else 0.dp,
                        animationSpec = if (a11y.reduceMotion) androidx.compose.animation.core.snap() else tween(95),
                        label = "quick_tile_shift"
                    )
                    val tileShape = RoundedCornerShape(16.dp)
                    val tileTint = when {
                        selected -> c.primaryInk
                        kind == QuickTileKind.EXPENSE -> c.debitAccent
                        kind == QuickTileKind.RECEIPT -> c.credit
                        else -> c.brandGold
                    }
                    val tileBg = if (selected) c.primaryBg else c.bgElev2
                    Box(
                        propagateMinConstraints = true,
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = lipH)
                    ) {
                        if (hasLip) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .offset(y = lipH)
                                    .clip(tileShape)
                                    .background(if (selected) c.primaryLip else c.keyLip)
                            )
                        }
                        Surface(
                            onClick = {
                                activeKind = kind
                                formError = null
                            },
                            interactionSource = interaction,
                            shape = tileShape,
                            color = tileBg,
                            border = BorderStroke(
                                width = if (c.isSunMode || selected) 2.dp else 1.dp,
                                color = if (selected) c.primaryBg else c.borderStrong
                            ),
                            modifier = Modifier
                                .offset(y = shift)
                                .heightIn(min = 84.dp)
                                .testTag(tag)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = selected,
                                    enter = StayarMotion.popEnter(a11y.reduceMotion),
                                    exit = StayarMotion.popExit(a11y.reduceMotion),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(c.primaryInk.copy(alpha = 0.22f))
                                    ) {
                                        Icon(
                                            imageVector = StayarIcons.Check,
                                            contentDescription = "انتخاب شده",
                                            tint = c.primaryInk,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    QuickTileArtwork(
                                        kind = kind,
                                        tint = tileTint,
                                        fillTint = tileBg,
                                        size = 34.dp
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (selected) c.primaryInk else c.text,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            MoneyInput(
                value = amountRaw,
                onChange = {
                    amountRaw = it
                    formError = null
                },
                label = "مبلغ",
                required = true,
                defaultKeypadOpen = true,
                errorText = formError,
                testTag = "quick_add_amount"
            )

            AnimatedContent(
                targetState = activeKind,
                transitionSpec = {
                    if (a11y.reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                    else (androidx.compose.animation.fadeIn(tween(200, easing = StayarMotionEasing)) +
                        androidx.compose.animation.expandVertically(StayarMotion.gentleSpring(false)))
                        .togetherWith(
                            androidx.compose.animation.fadeOut(tween(130))
                        )
                },
                label = "quick_add_kind_content"
            ) { currentKind ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (currentKind) {
                QuickTileKind.EXPENSE -> {
                    if (categories.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "دسته‌بندی خرج",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.textDim
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                categories.forEach { cat ->
                                    val isSel = selectedCatId == cat.id
                                    StayarChipButton(
                                        onClick = { selectedCatId = cat.id },
                                        selected = isSel
                                    ) {
                                        Text(
                                            text = cat.name,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (isSel) c.primaryInk else c.text
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "پرداخت‌کننده",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.textDim
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StayarChipButton(
                                onClick = { selectedPayerId = "shared" },
                                selected = selectedPayerId == "shared"
                            ) {
                                Text(
                                    text = "صندوق مشترک کارگاه",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedPayerId == "shared") c.primaryInk else c.text
                                )
                            }
                            masters.forEach { m ->
                                val isSel = selectedPayerId == m.id
                                StayarChipButton(
                                    onClick = { selectedPayerId = m.id },
                                    selected = isSel
                                ) {
                                    Text(
                                        text = "${m.name} (اوستا)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSel) c.primaryInk else c.text
                                    )
                                }
                            }
                        }
                    }
                }

                QuickTileKind.RECEIPT -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "بازه دوره دریافتی",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.textDim
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "today" to "امروز",
                                "month" to "ماه جاری",
                                "period" to "کل دوره پروژه"
                            ).forEach { (key, title) ->
                                val isSel = receiptRangeKey == key
                                StayarChipButton(
                                    onClick = { receiptRangeKey = key },
                                    selected = isSel
                                ) {
                                    Text(
                                        text = title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSel) c.primaryInk else c.text
                                    )
                                }
                            }
                        }
                        Text(
                            text = "بازه: ${JalaliCalendar.formatJalaliDisplay(rDateFrom)} تا ${JalaliCalendar.formatJalaliDisplay(rDateTo)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textDim
                        )
                    }
                }

                QuickTileKind.PAYOUT -> {
                    if (nonDeletedUsers.isEmpty()) {
                        Text(
                            text = "ابتدا در بخش پرسنل، حداقل یک عضو ثبت کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = c.warn
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "دریافت‌کننده",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.textDim
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                nonDeletedUsers.forEach { u ->
                                    val isSel = selectedUserId == u.id
                                    StayarChipButton(
                                        onClick = {
                                            selectedUserId = u.id
                                            if (u.type == "master" && selectedPayerId == u.id) {
                                                selectedPayerId = "shared"
                                            }
                                        },
                                        selected = isSel
                                    ) {
                                        Text(
                                            text = "${u.name} (${DomainStrings.USER_TYPE_LABEL[u.type] ?: "پرسنل"})",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSel) c.primaryInk else c.text
                                        )
                                    }
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "پرداخت‌کننده",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.textDim
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StayarChipButton(
                                    onClick = { selectedPayerId = "shared" },
                                    selected = selectedPayerId == "shared"
                                ) {
                                    Text(
                                        text = "صندوق مشترک کارگاه",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selectedPayerId == "shared") c.primaryInk else c.text
                                    )
                                }
                                masters.forEach { m ->
                                    val isSel = selectedPayerId == m.id
                                    StayarChipButton(
                                        onClick = { selectedPayerId = m.id },
                                        selected = isSel
                                    ) {
                                        Text(
                                            text = "${m.name} (اوستا)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSel) c.primaryInk else c.text
                                        )
                                    }
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "روش پرداخت",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.textDim
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "cash" to "نقد",
                                    "card" to "کارت‌به‌کارت",
                                    "transfer" to "حواله",
                                    "cheque" to "چک"
                                ).forEach { (mKey, mLabel) ->
                                    val isSel = selectedMethod == mKey
                                    StayarChipButton(
                                        onClick = { selectedMethod = mKey },
                                        selected = isSel
                                    ) {
                                        Text(
                                            text = mLabel,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSel) c.primaryInk else c.text
                                        )
                                    }
                                }
                            }
                            if (selectedMethod == "cheque") {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "pending" to "در انتظار وصول",
                                        "cleared" to "پاس شده",
                                        "bounced" to "برگشتی"
                                    ).forEach { (csKey, csLabel) ->
                                        val isSel = selectedCheckStatus == csKey
                                        StayarChipButton(
                                            onClick = { selectedCheckStatus = csKey },
                                            selected = isSel
                                        ) {
                                            Text(
                                                text = csLabel,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSel) c.primaryInk else c.text
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it; formError = null },
                label = { Text(if (activeKind == QuickTileKind.EXPENSE) "شرح هزینه" else "توضیحات (اختیاری)") },
                placeholder = {
                    Text(
                        text = when (activeKind) {
                            QuickTileKind.EXPENSE -> "مثلاً خرید سیمان یا کرایه بار"
                            QuickTileKind.RECEIPT -> "مثلاً قسط دوم کارفرما"
                            QuickTileKind.PAYOUT -> "مثلاً مساعده هفتگی"
                        },
                        color = c.textMute
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = c.bg,
                    unfocusedContainerColor = c.bg,
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.borderStrong
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_add_note")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StayarChipButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.8f)
                ) {
                    Text("انصراف", color = c.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                StayarGradientButton(
                    onClick = {
                        val parsed = ExactMath.parseMoneyV2(amountRaw, "strict")
                        if (!parsed.valid || parsed.isEmpty || parsed.amount <= 0L) {
                            formError = "لطفاً مبلغ معتبر (بیشتر از صفر) وارد کنید"
                            return@StayarGradientButton
                        }
                        when (activeKind) {
                            QuickTileKind.EXPENSE -> {
                                val resolvedDesc = note.trim().ifBlank {
                                    categories.firstOrNull { it.id == selectedCatId }?.name ?: "هزینه کارگاه"
                                }
                                vm.upsertExpense(
                                    id = null,
                                    date = todayIso,
                                    description = resolvedDesc,
                                    categoryId = selectedCatId.ifBlank { null },
                                    payerId = selectedPayerId.ifBlank { "shared" },
                                    amountRaw = parsed.amount.toString(),
                                    active = true,
                                    attachmentUri = null,
                                    onSaved = onDismiss
                                )
                            }
                            QuickTileKind.RECEIPT -> {
                                vm.upsertReceipt(
                                    id = null,
                                    dateFrom = rDateFrom,
                                    dateTo = rDateTo,
                                    amountRaw = parsed.amount.toString(),
                                    description = note.trim(),
                                    active = true,
                                    attachmentUri = null,
                                    onSaved = onDismiss,
                                    receivedDate = todayIso
                                )
                            }
                            QuickTileKind.PAYOUT -> {
                                val uid = selectedUserId
                                if (uid.isBlank()) {
                                    formError = "دریافت‌کننده را انتخاب کنید"
                                    return@StayarGradientButton
                                }
                                val isMaster = userMap[uid]?.type == "master"
                                val payer = if (isMaster && selectedPayerId == uid) "shared" else selectedPayerId.ifBlank { "shared" }
                                val modeStr = if (isMaster) "master_share" else "staff"
                                vm.upsertPayout(
                                    id = null,
                                    date = todayIso,
                                    userId = uid,
                                    amountRaw = parsed.amount.toString(),
                                    description = note.trim(),
                                    active = true,
                                    attachmentUri = null,
                                    payerId = payer,
                                    payoutMode = modeStr,
                                    onSaved = onDismiss,
                                    method = selectedMethod,
                                    checkStatus = if (selectedMethod == "cheque") selectedCheckStatus else null
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("quick_add_save_button")
                ) {
                    Text("ذخیره", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = c.primaryInk)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val targetNav = when (activeKind) {
                    QuickTileKind.EXPENSE -> NavKey.EXPENSES
                    QuickTileKind.RECEIPT -> NavKey.RECEIPTS
                    QuickTileKind.PAYOUT -> NavKey.PAYOUTS
                }
                StayarChipButton(
                    onClick = { onNavigateFullForm(targetNav) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_full_form_button")
                ) {
                    Text("ثبت با جزئیات کامل", color = c.text, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                }
                StayarChipButton(
                    onClick = { onNavigateFullForm(NavKey.TODAY) },
                    borderColor = c.accent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_today_attendance_button")
                ) {
                    Icon(StayarIcons.Calendar, contentDescription = null, tint = c.accent, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("ثبت حضور امروز", color = c.accent, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

private data class MoreTileSpec(
    val key: NavKey,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

private data class MoreCategorySpec(
    val title: String,
    val items: List<MoreTileSpec>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreSectionsBottomSheet(
    projectName: String,
    activeNav: NavKey,
    isSandboxActive: Boolean,
    healthIssueCount: Int,
    onSelect: (NavKey) -> Unit,
    onStartTour: () -> Unit,
    onToggleSandbox: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.bgElev
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = projectName,
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "همه بخش‌های اوستاغلام",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                }
                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    color = c.bgElev2,
                    border = BorderStroke(a11y.cardBorderWidth, c.border),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(StayarIcons.Close, contentDescription = "بستن", tint = c.text, modifier = Modifier.size(20.dp))
                    }
                }
            }

            HorizontalDivider(color = c.border)

            val categories = listOf(
                MoreCategorySpec(
                    title = "عملیات روزانه",
                    items = listOf(
                        MoreTileSpec(NavKey.TODAY, "امروز", StayarIcons.forNav(NavKey.TODAY, activeNav == NavKey.TODAY)),
                        MoreTileSpec(NavKey.DASHBOARD, "داشبورد", StayarIcons.forNav(NavKey.DASHBOARD, activeNav == NavKey.DASHBOARD)),
                        MoreTileSpec(NavKey.ATTENDANCE, "حضور و غیاب", StayarIcons.forNav(NavKey.ATTENDANCE, activeNav == NavKey.ATTENDANCE))
                    )
                ),
                MoreCategorySpec(
                    title = "دفاتر مالی و پرسنل",
                    items = listOf(
                        MoreTileSpec(NavKey.PROJECTS, "پروژه‌ها", StayarIcons.Folder),
                        MoreTileSpec(NavKey.USERS, "پرسنل", StayarIcons.Groups),
                        MoreTileSpec(NavKey.WAGES, "نرخ دستمزد", StayarIcons.Wages),
                        MoreTileSpec(NavKey.EXPENSES, "مخارج", StayarIcons.forNav(NavKey.EXPENSES, activeNav == NavKey.EXPENSES)),
                        MoreTileSpec(NavKey.RECEIPTS, "دریافتی‌ها", StayarIcons.Wallet),
                        MoreTileSpec(NavKey.PAYOUTS, "پرداختی‌ها", StayarIcons.Paid),
                        MoreTileSpec(NavKey.ADJUSTMENTS, "تعدیلات", StayarIcons.Bolt),
                        MoreTileSpec(NavKey.TRANSFERS, "انتقال‌ها", StayarIcons.TransferPillars)
                    )
                ),
                MoreCategorySpec(
                    title = "تسویه و گزارش",
                    items = listOf(
                        MoreTileSpec(NavKey.SETTLEMENT, "تسویه", StayarIcons.PieChart),
                        MoreTileSpec(NavKey.REPORTS, "چاپ و خروجی", StayarIcons.forNav(NavKey.REPORTS, activeNav == NavKey.REPORTS))
                    )
                ),
                MoreCategorySpec(
                    title = "سیستم",
                    items = listOf(
                        MoreTileSpec(NavKey.HEALTH, "سلامت داده", StayarIcons.Shield, badgeCount = healthIssueCount),
                        MoreTileSpec(NavKey.SETTINGS, "تنظیمات", StayarIcons.forNav(NavKey.SETTINGS, activeNav == NavKey.SETTINGS)),
                        MoreTileSpec(NavKey.GUIDE, "راهنما", StayarIcons.Help)
                    )
                )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                categories.forEach { category ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = category.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = c.brandGold
                        )
                        category.items.chunked(3).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                for (colIndex in 0 until 3) {
                                    val item = rowItems.getOrNull(colIndex)
                                    if (item == null) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    } else {
                                        MoreCategoryTileCard(
                                            item = item,
                                            selected = activeNav == item.key,
                                            onClick = { onSelect(item.key) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .stayarStaggerAppear(
                                                    key = item.key.routeId,
                                                    index = colIndex + rowItems.size
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StayarChipButton(
                    onClick = onToggleSandbox,
                    borderColor = if (isSandboxActive) c.warn else c.borderStrong,
                    contentColor = if (isSandboxActive) c.warn else c.text,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("more_toggle_sandbox_button")
                ) {
                    Text(
                        text = if (isSandboxActive) "خروج از محیط آزمایشی" else "ورود به محیط آزمایشی",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StayarGradientButton(
                    onClick = onStartTour,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("more_start_tour_button")
                ) {
                    Text(
                        text = "تور تعاملی ۱۲ گامی",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun MoreCategoryTileCard(
    item: MoreTileSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hasLip = !c.isSunMode
    val lipH = if (hasLip) 2.dp else 0.dp
    val shift by animateDpAsState(
        targetValue = if (pressed && hasLip) lipH else 0.dp,
        animationSpec = if (a11y.reduceMotion) androidx.compose.animation.core.snap() else tween(95),
        label = "more_tile_shift"
    )
    val shape = RoundedCornerShape(14.dp)
    Box(
        propagateMinConstraints = true,
        modifier = modifier.padding(bottom = lipH)
    ) {
        if (hasLip) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(y = lipH)
                    .clip(shape)
                    .background(if (selected) c.primaryLip else c.keyLip)
            )
        }
        Surface(
            onClick = onClick,
            interactionSource = interaction,
            shape = shape,
            color = if (selected) c.primaryBg else c.bgElev,
            border = BorderStroke(
                width = if (c.isSunMode) 2.dp else 1.dp,
                color = if (selected) c.primaryBg else c.borderStrong
            ),
            shadowElevation = 0.dp,
            modifier = Modifier
                .offset(y = shift)
                .stayarPressScale(pressed = pressed, scaleDown = 0.96f)
                .heightIn(min = 86.dp)
                .testTag("more_item_${item.key.routeId}")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (selected) c.primaryInk.copy(alpha = 0.14f) else c.bgElev2,
                        border = BorderStroke(1.dp, if (selected) c.primaryInk.copy(alpha = 0.25f) else c.border),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = if (selected) c.primaryInk else c.text,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) c.primaryInk else c.text,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (item.badgeCount > 0) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(c.debitAccent)
                    ) {
                        Text(
                            text = ExactMath.toFaDigits(item.badgeCount.coerceAtMost(99)),
                            style = NumericTextStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FirstLaunchChooserBanner(
    onStartSample: () -> Unit,
    onCreateEmpty: () -> Unit = {},
    onStartInteractiveTour: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    PreTourIntroCard(
        onStartQuickTour = { onStartInteractiveTour?.invoke() ?: onStartSample() },
        onSkip = onStartSample,
        modifier = modifier
    )
}

@Composable
fun ProjectSwitcherDialog(
    projects: List<DomainProject>,
    activeProjectId: String,
    recentProjectIds: List<String> = emptyList(),
    onSelect: (DomainProject) -> Unit,
    onManageProjects: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val ordered = remember(projects, recentProjectIds) {
        val rank = recentProjectIds.withIndex().associate { it.value to it.index }
        projects.sortedWith(
            compareBy<DomainProject> { rank[it.id] ?: Int.MAX_VALUE }
                .thenByDescending { it.updatedAt }
        )
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = c.bgElev,
            border = BorderStroke(a11y.cardBorderWidth, c.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("انتخاب سریع پروژه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = c.text)
                    IconButton(onClick = onDismiss) {
                        Icon(StayarIcons.Close, contentDescription = "بستن", tint = c.textDim)
                    }
                }
                HorizontalDivider(color = c.border)
                val activeIsSandbox = projects.any { it.id == activeProjectId && it.isSandbox }
                if (activeIsSandbox) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = c.warnTint,
                        border = BorderStroke(1.dp, c.warn.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "اکنون در محیط آزمایشی هستید؛ با انتخاب پروژه واقعی از تور آزمایشی خارج می‌شوید.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = c.warn,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ordered, key = { it.id }) { p ->
                        val active = p.id == activeProjectId
                        Surface(
                            onClick = { onSelect(p) },
                            shape = RoundedCornerShape(12.dp),
                            color = c.bgElev2,
                            border = BorderStroke(if (active || c.isSunMode) 2.dp else 1.dp, if (active) c.accent else c.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = a11y.minTouchTarget)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (p.isSandbox) c.warn else c.brandGold)
                                    )
                                    Column {
                                        Text(p.name, fontWeight = FontWeight.Bold, color = c.text)
                                        if (!p.employer.isNullOrBlank()) {
                                            Text(p.employer!!, style = MaterialTheme.typography.labelSmall, color = c.textDim)
                                        }
                                    }
                                }
                                if (active) {
                                    Text("فعال", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = c.accent)
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = onManageProjects,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
                    modifier = Modifier.fillMaxWidth().heightIn(min = a11y.minTouchTarget)
                ) {
                    Text("مدیریت کامل پروژه‌ها", color = c.text, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

data class PaletteCommandItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val navKey: NavKey? = null,
    val onRun: (() -> Unit)? = null
)

@Composable
fun CommandPaletteDialog(
    commands: List<PaletteCommandItem>,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    var query by remember { mutableStateOf("") }
    val normalizedQuery = remember(query) { DomainStrings.normalizeFaText(query) }
    val filtered = remember(commands, normalizedQuery) {
        if (normalizedQuery.isEmpty()) commands
        else commands.filter {
            DomainStrings.normalizeFaText("${it.title} ${it.subtitle}").contains(normalizedQuery)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = c.bgElev,
            border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("command_palette_dialog")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "پالت دستورها و جابه‌جایی سریع",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(StayarIcons.Close, contentDescription = "بستن", tint = c.textDim)
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("جستجو در بخش‌ها یا دستورها...") },
                    leadingIcon = { Icon(StayarIcons.Search, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("command_palette_search")
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                text = "دستوری مطابق جستجو یافت نشد",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textMute,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { cmd ->
                            Surface(
                                onClick = {
                                    onDismiss()
                                    cmd.onRun?.invoke()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = c.bgElev2,
                                border = BorderStroke(a11y.cardBorderWidth, c.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = a11y.minTouchTarget)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cmd.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = c.text
                                        )
                                        Text(
                                            text = cmd.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.textDim
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KeyboardShortcutsDialog(
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val rows = listOf(
        "Ctrl + K" to "باز کردن پالت دستورها و جابه‌جایی سریع",
        "Ctrl + Z" to "واگرد آخرین عملیات ثبت یا ابطال",
        "?" to "نمایش راهنمای کلیدهای میانبر",
        "Esc / بازگشت" to "بستن پنجره یا بازگشت به صفحه قبل"
    )
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = c.bgElev,
            border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .testTag("keyboard_shortcuts_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "کلیدهای میانبر صفحه‌کلید",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(StayarIcons.Close, contentDescription = "بستن", tint = c.textDim)
                    }
                }
                HorizontalDivider(color = c.border)
                rows.forEach { (shortcut, desc) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.text,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = c.bgElev2,
                            border = BorderStroke(1.dp, c.borderStrong)
                        ) {
                            Text(
                                text = shortcut,
                                style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = c.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = a11y.minTouchTarget)
                ) {
                    Text("بستن", color = c.text, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

