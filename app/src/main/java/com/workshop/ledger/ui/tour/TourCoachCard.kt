package com.workshop.ledger.ui.tour

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.StayarProgressRing
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.stayarPressScale
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarGradients
import com.workshop.ledger.ui.theme.StayarMotionEasing
import kotlinx.coroutines.delay

internal val TOUR_COACH_COMPACT_BOTTOM_DP: Dp = 94.dp
internal val TOUR_COACH_EXPANDED_BOTTOM_DP: Dp = 20.dp
internal val TOAST_COMPACT_BOTTOM_DP: Dp = 104.dp
internal val TOAST_EXPANDED_BOTTOM_DP: Dp = 24.dp
internal val TOUR_TOAST_SAFE_GAP_DP: Dp = 8.dp

internal fun tourCoachBottomClearanceDp(isExpandedWidth: Boolean): Dp =
    if (isExpandedWidth) TOUR_COACH_EXPANDED_BOTTOM_DP else TOUR_COACH_COMPACT_BOTTOM_DP

/**
 * Computes the dynamic bottom padding for the root Toast/Undo Snackbar overlay.
 * Preserves the exact normal toast position when the tour is inactive or the coach card
 * is placed at the top / in modal ribbon mode, and otherwise floats the Snackbar cleanly
 * above the bottom-docked [TourCoachCard] with an 8dp safety gap.
 */
internal fun computeToastBottomPaddingDp(
    isExpandedWidth: Boolean,
    bottomDockedCoachHeightDp: Dp
): Dp {
    val baseToastBottom = if (isExpandedWidth) TOAST_EXPANDED_BOTTOM_DP else TOAST_COMPACT_BOTTOM_DP
    if (bottomDockedCoachHeightDp <= 0.dp) return baseToastBottom
    val coachTop = tourCoachBottomClearanceDp(isExpandedWidth) + bottomDockedCoachHeightDp
    return maxOf(baseToastBottom, coachTop + TOUR_TOAST_SAFE_GAP_DP)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoxScope.StayarTourCoachOverlay(
    stepIndex: Int,
    activeNav: NavKey,
    verifiedSteps: Set<Int>,
    overlayOpen: Boolean,
    hasUndoToast: Boolean,
    lastCelebratedStepIndex: Int?,
    celebratedAtMs: Long,
    altPathVisible: Boolean,
    nudgeMessage: String?,
    hintPulseNonce: Int,
    targetRect: Rect?,
    containerSize: Size,
    isExpandedWidth: Boolean,
    topChromeHeightPx: Float,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    onDeclinePermanently: () -> Unit,
    onGotoStepScreen: (NavKey) -> Unit,
    onTriggerUndoDemo: () -> Unit,
    onTriggerHintPulse: () -> Unit,
    onToggleAltPath: () -> Unit,
    onCoachBoundsChanged: (Rect?) -> Unit,
    onCoachPlacedAtTopChanged: (Boolean) -> Unit,
    isSandbox: Boolean = false,
    onResetSandbox: () -> Unit = {},
    onBottomDockHeightChanged: (Int) -> Unit = {}
) {
    val step = StayarTourCatalog.getStep(stepIndex) ?: return
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val density = LocalDensity.current

    val gold = if (c.isSunMode) c.text else c.brandGold
    val isStepVerified = step.stepNumber in verifiedSteps
    var coachHeightPx by remember { mutableIntStateOf(0) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val accessibilityManager = context.getSystemService(
        android.content.Context.ACCESSIBILITY_SERVICE
    ) as? android.view.accessibility.AccessibilityManager
    var touchExplorationEnabled by remember(accessibilityManager) {
        mutableStateOf(accessibilityManager?.isTouchExplorationEnabled == true)
    }
    androidx.compose.runtime.DisposableEffect(accessibilityManager) {
        val listener = android.view.accessibility.AccessibilityManager.TouchExplorationStateChangeListener {
            touchExplorationEnabled = it
        }
        accessibilityManager?.addTouchExplorationStateChangeListener(listener)
        touchExplorationEnabled = accessibilityManager?.isTouchExplorationEnabled == true
        onDispose { accessibilityManager?.removeTouchExplorationStateChangeListener(listener) }
    }

    val initiallyVerifiedForStep = remember(stepIndex) { isStepVerified }
    var advanceRequested by remember(stepIndex) { mutableStateOf(false) }
    fun requestNext() {
        if (advanceRequested) return
        advanceRequested = true
        onNext()
    }

    LaunchedEffect(stepIndex, isStepVerified, overlayOpen, touchExplorationEnabled) {
        if (isStepVerified && !initiallyVerifiedForStep && !overlayOpen &&
            !touchExplorationEnabled && !advanceRequested
        ) {
            delay(StayarTourCatalog.TOUR_CELEBRATION_DELAY_MS)
            if (accessibilityManager?.isTouchExplorationEnabled != true) requestNext()
        }
    }

    // 8-second idle hint escalation + hint button glow
    var hintGlowing by remember { mutableStateOf(false) }
    LaunchedEffect(hintPulseNonce) {
        if (hintPulseNonce > 0 && !a11y.reduceMotion) {
            hintGlowing = true
            delay(1300L)
            hintGlowing = false
        } else {
            hintGlowing = false
        }
    }

    // Determine collision-free top vs bottom vertical placement matching spotlight.ts
    // Snackbar floats above the bottom-docked coach card via computeToastBottomPaddingDp,
    // so we avoid adding a competing toastExtra offset here.
    val bottomClearanceDp = remember(isExpandedWidth) {
        tourCoachBottomClearanceDp(isExpandedWidth)
    }
    val bottomClearancePx = with(density) { bottomClearanceDp.toPx() }
    val topSafePx = if (topChromeHeightPx > 0f) topChromeHeightPx + with(density) { 8.dp.toPx() } else with(density) { 96.dp.toPx() }

    val placeAtTop = remember(targetRect, containerSize, coachHeightPx, topSafePx, bottomClearancePx, overlayOpen) {
        if (overlayOpen) true
        else if (targetRect == null || containerSize.height <= 0f || coachHeightPx <= 0) false
        else {
            val spaceAbove = targetRect.top - topSafePx - 12f
            val spaceBelow = (containerSize.height - bottomClearancePx) - targetRect.bottom - 12f
            spaceAbove >= coachHeightPx && (spaceBelow < coachHeightPx || targetRect.center.y > containerSize.height * 0.48f)
        }
    }

    val isBottomDocked = !placeAtTop && !overlayOpen
    LaunchedEffect(placeAtTop, overlayOpen) {
        onCoachPlacedAtTopChanged(placeAtTop)
    }
    LaunchedEffect(isBottomDocked, coachHeightPx) {
        onBottomDockHeightChanged(if (isBottomDocked) coachHeightPx else 0)
    }
    DisposableEffect(Unit) {
        onDispose { onBottomDockHeightChanged(0) }
    }

    val topOffsetDp by animateDpAsState(
        targetValue = if (overlayOpen) 8.dp else with(density) { topSafePx.toDp() },
        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
        label = "tour_coach_top_pad"
    )

    val alignment = if (placeAtTop) Alignment.TopCenter else Alignment.BottomCenter
    val positionModifier = if (placeAtTop) {
        Modifier
            .align(alignment)
            .then(if (overlayOpen) Modifier.statusBarsPadding() else Modifier)
            .padding(top = topOffsetDp, start = 12.dp, end = 12.dp)
    } else {
        Modifier
            .align(alignment)
            .navigationBarsPadding()
            .padding(bottom = bottomClearanceDp, start = 12.dp, end = 12.dp)
    }

    AnimatedContent(
        targetState = overlayOpen,
        transitionSpec = {
            StayarMotion.popEnter(a11y.reduceMotion) togetherWith StayarMotion.popExit(a11y.reduceMotion)
        },
        modifier = positionModifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .onSizeChanged { coachHeightPx = it.height }
            .onGloballyPositioned { coords ->
                if (coords.isAttached && !overlayOpen) {
                    onCoachBoundsChanged(coords.boundsInRoot())
                } else {
                    onCoachBoundsChanged(null)
                }
            },
        label = "tour_coach_mode"
    ) { isRibbon ->
        if (isRibbon) {
            // Sleek non-blocking status ribbon when a modal/sheet is open (`tour-coach--ribbon`)
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = c.bgElev.copy(alpha = 0.97f),
                border = BorderStroke(1.5.dp, gold),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(999.dp))
                    .testTag("quest_beacon_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {
                                liveRegion = LiveRegionMode.Polite
                            }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (c.isSunMode) c.bgElev2 else c.warnTint,
                            border = BorderStroke(1.dp, if (c.isSunMode) c.borderStrong else c.warnBorder)
                        ) {
                            Text(
                                text = "گام ${ExactMath.toFaDigits(step.stepNumber)} از ۱۲",
                                style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold),
                                color = gold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = step.hint,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("quest_beacon_dismiss")
                    ) {
                        Icon(
                            imageVector = StayarIcons.Close,
                            contentDescription = "پایان تور",
                            tint = c.textDim,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        } else {
            val pulseRadiusState: State<Float> = if (a11y.reduceMotion) {
                remember { mutableFloatStateOf(0.92f) }
            } else {
                val pulseTransition = rememberInfiniteTransition(label = "quest_beacon_pulse")
                pulseTransition.animateFloat(
                    initialValue = 0.55f,
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1200),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "beacon_ring"
                )
            }

            val showRecentCelebration =
                (lastCelebratedStepIndex != null &&
                    lastCelebratedStepIndex != stepIndex &&
                    (System.currentTimeMillis() - celebratedAtMs) < StayarTourCatalog.TOUR_CELEBRATION_DURATION_MS) ||
                    (isStepVerified && !initiallyVerifiedForStep)

            val celebrationTitle = if (isStepVerified && !initiallyVerifiedForStep) {
                step.title
            } else {
                lastCelebratedStepIndex?.let { StayarTourCatalog.getStep(it)?.title }.orEmpty()
            }

            val needsUndoDemo = stepIndex == 3 && !hasUndoToast
            val wrongScreen = activeNav != step.navKey

            StayarCard(
                showBlueprintCorner = true,
                cornerVariant = HeroCornerVariant.BLUEPRINT,
                startStripeColor = gold,
                borderColor = gold,
                backgroundBrush = StayarGradients.heroBannerBrush(c),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(if (c.isSunMode) 2.dp else 14.dp, RoundedCornerShape(16.dp))
                    .testTag("quest_beacon_banner")
            ) {
                    // Animated celebration pill
                    AnimatedVisibility(
                        visible = showRecentCelebration && celebrationTitle.isNotBlank(),
                        enter = StayarMotion.popEnter(a11y.reduceMotion),
                        exit = StayarMotion.popExit(a11y.reduceMotion)
                    ) {
                        TourCelebrationPill(title = celebrationTitle)
                    }

                    // Header: ProgressRing + badges + title + Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        StayarProgressRing(
                            progress = step.stepNumber.toFloat() / StayarTourCatalog.TOTAL_TOUR_STEPS.toFloat(),
                            size = 38.dp,
                            strokeWidth = 3.5.dp,
                            toneColor = if (isStepVerified) c.credit else gold,
                            centerLabel = ExactMath.toFaDigits(step.stepNumber)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .semantics(mergeDescendants = true) {
                                    liveRegion = LiveRegionMode.Polite
                                },
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                itemVerticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (c.isSunMode) c.bgElev2 else c.warnTint,
                                    border = BorderStroke(1.dp, if (c.isSunMode) c.borderStrong else c.warnBorder)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Canvas(modifier = Modifier.size(9.dp)) {
                                            val ctr = Offset(size.width / 2f, size.height / 2f)
                                            val maxR = size.minDimension / 2f
                                            val pulseRadius = pulseRadiusState.value
                                            drawCircle(
                                                color = gold.copy(alpha = 0.35f),
                                                radius = maxR * pulseRadius,
                                                center = ctr,
                                                style = Stroke(width = 1.4.dp.toPx())
                                            )
                                            drawCircle(color = gold, radius = maxR * 0.48f, center = ctr)
                                        }
                                        Text(
                                            text = "گام ${ExactMath.toFaDigits(step.stepNumber)} از ۱۲",
                                            style = NumericTextStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold),
                                            color = gold
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = c.bgElev2,
                                    border = BorderStroke(1.dp, c.border)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = StayarIcons.Compass,
                                            contentDescription = null,
                                            tint = c.textDim,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = "آزمایشی",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = c.textDim
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isStepVerified) c.creditTint else c.bgElev2,
                                    border = BorderStroke(1.dp, if (isStepVerified) c.creditBorder else c.borderStrong),
                                    modifier = Modifier.testTag("quest_beacon_status")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        if (isStepVerified) {
                                            Icon(
                                                imageVector = StayarIcons.Check,
                                                contentDescription = null,
                                                tint = c.credit,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                        }
                                        Text(
                                            text = if (isStepVerified) "انجام شد" else "در انتظار انجام",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isStepVerified) c.credit else c.textDim
                                        )
                                    }
                                }
                            }

                            AnimatedContent(
                                targetState = step.title,
                                transitionSpec = {
                                    StayarMotion.popEnter(a11y.reduceMotion) togetherWith StayarMotion.popExit(a11y.reduceMotion)
                                },
                                label = "tour_title_anim"
                            ) { titleTxt ->
                                Text(
                                    text = titleTxt,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = c.text
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(a11y.minTouchTarget.coerceAtLeast(44.dp))
                                .testTag("quest_beacon_dismiss")
                        ) {
                            Icon(
                                imageVector = StayarIcons.Close,
                                contentDescription = "پایان تور",
                                tint = c.textDim
                            )
                        }
                    }

                    // 12-dot Bauhaus step progress strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StayarTourCatalog.STEPS.forEach { s ->
                            val isCur = s.index == stepIndex
                            val isDone = s.stepNumber in verifiedSteps
                            val dotW by animateDpAsState(
                                targetValue = if (isCur) 18.dp else 6.dp,
                                animationSpec = if (a11y.reduceMotion) snap() else tween(220, easing = StayarMotionEasing),
                                label = "tour_dot_w_${s.index}"
                            )
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .width(dotW)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isCur -> gold
                                            isDone -> c.credit
                                            else -> c.borderStrong
                                        }
                                    )
                            )
                        }
                    }

                    // Actionable Task + Compass Hint
                    Text(
                        text = step.task,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = c.text,
                        modifier = Modifier.semantics {
                            liveRegion = LiveRegionMode.Polite
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = StayarIcons.Explore,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(14.dp)
                        )
                        Text(
                            text = step.hint,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, lineHeight = 17.sp),
                            fontWeight = FontWeight.Medium,
                            color = c.textDim,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Alt path (triggered by 8s idle timer, hint button, or user toggle)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onToggleAltPath() }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("quest_beacon_tip_toggle")
                    ) {
                        Text(
                            text = if (altPathVisible) "پنهان کردن مسیر جایگزین" else "نمایش مسیر جایگزین",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = c.accent
                        )
                        Icon(
                            imageVector = if (altPathVisible) StayarIcons.ArrowDropUp else StayarIcons.ArrowDropDown,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = altPathVisible,
                        enter = StayarMotion.sectionEnter(a11y.reduceMotion),
                        exit = StayarMotion.sectionExit(a11y.reduceMotion)
                    ) {
                        StayarSubCard(
                            isDashed = true,
                            borderColor = gold,
                            startStripeColor = gold,
                            innerPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = StayarIcons.Blueprint,
                                    contentDescription = null,
                                    tint = gold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = step.altPath,
                                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 17.sp),
                                    fontWeight = FontWeight.Medium,
                                    color = c.textDim
                                )
                            }
                        }
                    }

                    // Non-blocking Soft Nudge banner (`#tour-nudge`, 3600ms)
                    AnimatedVisibility(
                        visible = !nudgeMessage.isNullOrBlank(),
                        enter = StayarMotion.popEnter(a11y.reduceMotion),
                        exit = StayarMotion.popExit(a11y.reduceMotion)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (c.isSunMode) c.bgElev2 else c.warnTint,
                            border = BorderStroke(1.dp, gold),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {
                                    liveRegion = LiveRegionMode.Polite
                                }
                                .testTag("tour_nudge_banner")
                        ) {
                            Text(
                                text = nudgeMessage.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = gold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Footer Actions
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        if (wrongScreen) {
                            StayarGradientButton(
                                onClick = { onGotoStepScreen(step.navKey) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                modifier = Modifier.testTag("tour_goto_screen")
                            ) {
                                Text("رفتن به این صفحه", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                            }
                        } else if (needsUndoDemo) {
                            StayarGradientButton(
                                onClick = onTriggerUndoDemo,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                modifier = Modifier.testTag("tour_trigger_undo_demo")
                            ) {
                                Icon(StayarIcons.Undo, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ایجاد تغییر برای تمرین واگرد", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                            }
                        } else {
                            StayarGradientButton(
                                onClick = { requestNext() },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("quest_beacon_next")
                            ) {
                                Text(
                                    text = if (stepIndex + 1 >= StayarTourCatalog.TOTAL_TOUR_STEPS) "پایان تور" else "گام بعدی ←",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        val hintBorderColor by animateColorAsState(
                            targetValue = if (hintGlowing) gold else c.borderStrong,
                            animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                            label = "tour_hint_btn_glow"
                        )
                        val hintInteraction = remember { MutableInteractionSource() }
                        val hintPressed by hintInteraction.collectIsPressedAsState()
                        Surface(
                            onClick = onTriggerHintPulse,
                            interactionSource = hintInteraction,
                            shape = RoundedCornerShape(999.dp),
                            color = if (hintGlowing) c.warnTint else c.bgElev2,
                            border = BorderStroke(if (hintGlowing) 1.5.dp else 1.dp, hintBorderColor),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .stayarPressScale(hintPressed, 0.96f)
                                .testTag("tour_hint_pulse")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = StayarIcons.Compass,
                                    contentDescription = null,
                                    tint = if (hintGlowing) gold else c.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text("راهنمایی", color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp)
                            }
                        }

                        Box {
                            var overflowExpanded by remember(stepIndex) { mutableStateOf(false) }
                            fun select(action: () -> Unit) {
                                overflowExpanded = false
                                action()
                            }

                            IconButton(
                                onClick = { overflowExpanded = true },
                                modifier = Modifier.size(48.dp).testTag("tour_overflow_btn")
                            ) {
                                Icon(
                                    painter = remember {
                                        object : androidx.compose.ui.graphics.painter.Painter() {
                                            override val intrinsicSize = Size(24f, 24f)

                                            override fun androidx.compose.ui.graphics.drawscope.DrawScope.onDraw() {
                                                for (x in 1..3) {
                                                    drawCircle(
                                                        color = androidx.compose.ui.graphics.Color.Black,
                                                        radius = size.minDimension / 16f,
                                                        center = androidx.compose.ui.geometry.Offset(size.width * x / 4f, size.height / 2f)
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    contentDescription = "گزینه‌های بیشتر",
                                    modifier = Modifier.size(24.dp),
                                    tint = c.text
                                )
                            }
                            androidx.compose.material3.DropdownMenu(
                                expanded = overflowExpanded,
                                onDismissRequest = { overflowExpanded = false }
                            ) {
                                if (stepIndex > 0) {
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text("گام قبلی") },
                                        onClick = { select(onPrev) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("quest_beacon_prev")
                                    )
                                }
                                if (stepIndex + 1 < StayarTourCatalog.TOTAL_TOUR_STEPS && !isStepVerified) {
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text("رد کردن این گام") },
                                        onClick = { select(onSkip) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("quest_beacon_skip")
                                    )
                                }
                                if (isSandbox) {
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text("شروع مجدد تمرین") },
                                        onClick = { select(onResetSandbox) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("tour_reset_sandbox")
                                    )
                                }
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text("عدم نمایش مجدد") },
                                    onClick = { select(onDeclinePermanently) },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("quest_beacon_decline")
                                )
                            }
                        }
                    }
                }
        }
    }
}

@Composable
private fun TourCelebrationPill(title: String) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val drawProg = remember(title) { Animatable(if (a11y.reduceMotion) 1f else 0f) }

    LaunchedEffect(title, a11y.reduceMotion) {
        if (a11y.reduceMotion) {
            drawProg.snapTo(1f)
        } else {
            drawProg.snapTo(0f)
            drawProg.animateTo(1f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
        }
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = c.creditTint,
        border = BorderStroke(1.dp, c.creditBorder),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            val creditColor = c.credit
            Spacer(
                modifier = Modifier
                    .size(16.dp)
                    .drawWithCache {
                        val checkPath = Path().apply {
                            moveTo(size.width * 0.2f, size.height * 0.54f)
                            lineTo(size.width * 0.42f, size.height * 0.76f)
                            lineTo(size.width * 0.82f, size.height * 0.26f)
                        }
                        val pm = PathMeasure().apply { setPath(checkPath, false) }
                        val totalLen = pm.length
                        val seg = Path()
                        val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        onDrawBehind {
                            seg.rewind()
                            pm.getSegment(0f, totalLen * drawProg.value, seg, true)
                            drawPath(path = seg, color = creditColor, style = stroke)
                        }
                    }
            )
            Text(
                text = "آفرین! گام «$title» انجام شد",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = c.credit
            )
        }
    }
}
