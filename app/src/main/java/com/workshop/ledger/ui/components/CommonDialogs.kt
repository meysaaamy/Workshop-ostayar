package com.workshop.ledger.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.workshop.ledger.ui.icons.StayarIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.StayarGradients
import com.workshop.ledger.ui.theme.StayarMotionEasing
import com.workshop.ledger.ui.tour.TourTargets
import com.workshop.ledger.ui.tour.tourTarget

/**
 * Draws a crisp Bauhaus dashed border (used for draft/unrecorded items).
 */
fun Modifier.dashedBorder(
    strokeWidth: Dp,
    color: Color,
    cornerRadius: Dp = 16.dp,
    dashLength: Dp = 6.dp,
    gapLength: Dp = 4.dp
): Modifier = this.drawWithContent {
    drawContent()
    val strokePx = strokeWidth.toPx()
    val inset = strokePx / 2f
    val radiusPx = cornerRadius.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(
            width = (size.width - strokePx).coerceAtLeast(0f),
            height = (size.height - strokePx).coerceAtLeast(0f)
        ),
        cornerRadius = CornerRadius(radiusPx, radiusPx),
        style = Stroke(
            width = strokePx,
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(dashLength.toPx(), gapLength.toPx()),
                0f
            )
        )
    )
}

/**
 * Draws a crisp vertical role/accent stripe along the inline-start edge (right in RTL, left in LTR),
 * matching `.att-card` (`5px`) and `.kpi-brick--hero` (`4px`) from app.css.
 */
fun Modifier.inlineStartStripe(
    width: Dp,
    color: Color,
    isRtl: Boolean
): Modifier = this.drawWithContent {
    drawContent()
    val wPx = width.toPx()
    val left = if (isRtl) (size.width - wPx).coerceAtLeast(0f) else 0f
    drawRect(
        color = color,
        topLeft = Offset(left, 0f),
        size = Size(wPx, size.height)
    )
}

/**
 * Subtle CAD architectural corner accent for featured hero cards (`.hero-corner-svg` in app.css).
 */
@Composable
fun HeroBlueprintCornerDecoration(
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val strokeColor = if (c.isSunMode) Color.Black else c.borderStrong
    val alpha = when {
        c.isSunMode -> 0.12f
        c.isDark -> 0.16f
        else -> 0.22f
    }
    Canvas(modifier = modifier.size(width = 128.dp, height = 80.dp)) {
        val col = strokeColor.copy(alpha = alpha)
        val thin = 1.dp.toPx()
        val w = size.width
        val h = size.height
        // Outer architectural corner frame
        drawLine(col, Offset(w * 0.18f, 12.dp.toPx()), Offset(w - 10.dp.toPx(), 12.dp.toPx()), strokeWidth = thin)
        drawLine(col, Offset(w - 10.dp.toPx(), 12.dp.toPx()), Offset(w - 10.dp.toPx(), h * 0.86f), strokeWidth = thin)
        // Secondary offset parallel dimension line
        drawLine(col, Offset(w * 0.36f, 22.dp.toPx()), Offset(w - 20.dp.toPx(), 22.dp.toPx()), strokeWidth = thin * 0.8f)
        drawLine(col, Offset(w - 20.dp.toPx(), 22.dp.toPx()), Offset(w - 20.dp.toPx(), h * 0.72f), strokeWidth = thin * 0.8f)
        // Quarter arc & crosshair center
        drawArc(
            color = col,
            startAngle = 90f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(w - 58.dp.toPx(), 12.dp.toPx()),
            size = Size(48.dp.toPx(), 48.dp.toPx()),
            style = Stroke(width = thin)
        )
        drawCircle(col, radius = 3.dp.toPx(), center = Offset(w - 10.dp.toPx(), 12.dp.toPx()))
    }
}

/**
 * Fine architectural tick ruler strip along card bottom edge (`.blueprint-ruler-svg` in app.css).
 */
@Composable
fun BlueprintRulerStrip(
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val tickColor = (if (c.isSunMode) Color.Black else c.borderStrong).copy(alpha = if (c.isSunMode) 0.24f else 0.22f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(9.dp)
    ) {
        val step = 10.dp.toPx()
        val thin = 1.dp.toPx()
        var i = 0
        var x = step * 0.5f
        while (x < size.width - step * 0.5f) {
            val tickH = if (i % 5 == 0) size.height * 0.85f else size.height * 0.45f
            drawLine(
                color = tickColor,
                start = Offset(x, size.height),
                end = Offset(x, size.height - tickH),
                strokeWidth = thin
            )
            x += step
            i++
        }
    }
}

/**
 * Double horizontal rule matching Bauhaus `.final-total-row` (`3px double var(--line-final-color)`).
 */
@Composable
fun StayarDoubleRuleDivider(
    modifier: Modifier = Modifier,
    color: Color? = null
) {
    val c = LocalStayarColors.current
    val ruleColor = color ?: c.lineFinal
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ruleColor)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ruleColor)
        )
    }
}

@Composable
fun StayarCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    backgroundBrush: Brush? = null,
    isDashed: Boolean = false,
    startStripeColor: Color? = null,
    showBlueprintCorner: Boolean = false,
    cornerVariant: HeroCornerVariant = HeroCornerVariant.BLUEPRINT,
    showBlueprintRuler: Boolean = false,
    lipColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(16.dp)
    val resolvedBorderColor = borderColor ?: if (isDashed) c.lineDraft else c.border
    val stroke = remember(isDashed, a11y.cardBorderWidth, resolvedBorderColor) {
        if (isDashed) null else BorderStroke(a11y.cardBorderWidth, resolvedBorderColor)
    }
    val activeBrush = if (c.isSunMode) null else backgroundBrush

    @Composable
    fun CardBody(innerModifier: Modifier = Modifier) {
        Box(
            modifier = innerModifier
                .then(if (activeBrush != null) Modifier.background(activeBrush) else Modifier)
                .then(
                    if (isDashed) {
                        Modifier.dashedBorder(a11y.cardBorderWidth, resolvedBorderColor, 16.dp)
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (startStripeColor != null) {
                        Modifier.inlineStartStripe(if (c.isSunMode) 5.dp else 4.dp, startStripeColor, isRtl)
                    } else {
                        Modifier
                    }
                )
        ) {
            if (showBlueprintCorner) {
                HeroCornerVariantDecoration(
                    variant = cornerVariant,
                    modifier = Modifier.align(Alignment.TopEnd)
                )
            }
            if (showBlueprintRuler) {
                BlueprintRulerStrip(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 12.dp)
                )
            }
            Column(
                modifier = Modifier.padding(a11y.cardPadding),
                verticalArrangement = Arrangement.spacedBy(a11y.itemSpacing),
                content = content
            )
        }
    }

    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val hasLip = !c.isSunMode
        val lipHeight = if (hasLip) 2.dp else 0.dp
        val resolvedLipColor = lipColor ?: c.borderStrong
        val pressShift by animateDpAsState(
            targetValue = if (isPressed && hasLip) lipHeight else 0.dp,
            animationSpec = if (a11y.reduceMotion) snap() else tween(110, easing = StayarMotionEasing),
            label = "card_press_shift"
        )
        Box(
            propagateMinConstraints = true,
            modifier = modifier.padding(bottom = lipHeight)
        ) {
            if (hasLip) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset(y = lipHeight)
                        .clip(shape)
                        .background(resolvedLipColor)
                )
            }
            Surface(
                onClick = onClick,
                interactionSource = interactionSource,
                shape = shape,
                color = c.bgElev,
                border = stroke,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .offset(y = pressShift)
                    .stayarPressScale(pressed = isPressed, scaleDown = 0.988f)
            ) {
                CardBody()
            }
        }
    } else {
        Surface(
            shape = shape,
            color = c.bgElev,
            border = stroke,
            shadowElevation = 0.dp,
            modifier = modifier
        ) {
            CardBody()
        }
    }
}

@Composable
fun StayarGradientButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(10.dp),
    brush: Brush? = null,
    flatColor: Color? = null,
    contentColor: Color? = null,
    lipColor: Color? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val isDefaultPrimary = brush == null && flatColor == null
    val resolvedFlat = flatColor ?: if (isDefaultPrimary) c.primaryBg else c.accent
    val resolvedFgBase = contentColor ?: if (isDefaultPrimary) c.primaryInk else c.onAccent
    val resolvedFg = if (enabled) resolvedFgBase else resolvedFgBase.copy(alpha = 0.72f)
    val resolvedBrush = when {
        c.isSunMode || !enabled -> SolidColor(if (enabled) resolvedFlat else resolvedFlat.copy(alpha = 0.45f))
        brush != null -> brush
        else -> StayarGradients.primaryCtaBrush(c, enabled = true)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val hasLip = !c.isSunMode && enabled
    val lipHeight = if (hasLip) 2.dp else 0.dp
    val resolvedLipColor = lipColor ?: if (isDefaultPrimary) c.primaryLip else c.keyLip
    val pressShift by animateDpAsState(
        targetValue = if (isPressed && hasLip) lipHeight else 0.dp,
        animationSpec = if (a11y.reduceMotion) snap() else tween(100, easing = StayarMotionEasing),
        label = "btn_press_shift"
    )
    val resolvedBorder = border ?: if (c.isSunMode) BorderStroke(2.dp, c.borderStrong) else null

    Box(
        propagateMinConstraints = true,
        modifier = modifier.padding(bottom = lipHeight)
    ) {
        if (hasLip) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(y = lipHeight)
                    .clip(shape)
                    .background(resolvedLipColor)
            )
        }
        Surface(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            shape = shape,
            color = Color.Transparent,
            border = resolvedBorder,
            shadowElevation = 0.dp,
            modifier = Modifier
                .offset(y = pressShift)
                .stayarPressScale(pressed = isPressed && enabled, scaleDown = 0.975f)
                .heightIn(min = a11y.minTouchTarget.coerceAtLeast(50.dp))
                .clip(shape)
                .background(resolvedBrush)
        ) {
            CompositionLocalProvider(LocalContentColor provides resolvedFg) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)) {
                    Row(
                        modifier = Modifier.padding(contentPadding),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        content = content
                    )
                }
            }
        }
    }
}

/**
 * Tactile key-lip chip button matching `.btn-chip` in app.css (white surface, strong border, 2dp key lip).
 */
@Composable
fun StayarChipButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    shape: Shape = RoundedCornerShape(10.dp),
    containerColor: Color? = null,
    borderColor: Color? = null,
    contentColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val hasLip = !c.isSunMode && enabled
    val lipHeight = if (hasLip) 2.dp else 0.dp
    val pressShift by animateDpAsState(
        targetValue = if (isPressed && hasLip) lipHeight else 0.dp,
        animationSpec = if (a11y.reduceMotion) snap() else tween(100, easing = StayarMotionEasing),
        label = "chip_press_shift"
    )
    val bg by animateColorAsState(
        targetValue = containerColor ?: if (selected) c.primaryBg else c.bgElev,
        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion, 170),
        label = "chip_bg"
    )
    val fg by animateColorAsState(
        targetValue = (contentColor ?: if (selected) c.primaryInk else c.text).let { if (enabled) it else it.copy(alpha = 0.45f) },
        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion, 170),
        label = "chip_fg"
    )
    val bColor by animateColorAsState(
        targetValue = (borderColor ?: if (selected) c.primaryBg else c.borderStrong).let { if (enabled) it else it.copy(alpha = 0.45f) },
        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion, 170),
        label = "chip_border"
    )

    Box(
        propagateMinConstraints = true,
        modifier = modifier.padding(bottom = lipHeight)
    ) {
        if (hasLip) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(y = lipHeight)
                    .clip(shape)
                    .background(c.keyLip)
            )
        }
        Surface(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            shape = shape,
            color = bg,
            border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, bColor),
            shadowElevation = 0.dp,
            modifier = Modifier
                .offset(y = pressShift)
                .stayarPressScale(pressed = isPressed && enabled, scaleDown = 0.965f)
                .heightIn(min = a11y.minTouchTarget.coerceAtLeast(48.dp))
        ) {
            CompositionLocalProvider(LocalContentColor provides fg) {
                ProvideTextStyle(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)) {
                    Row(
                        modifier = Modifier.padding(contentPadding),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        content = content
                    )
                }
            }
        }
    }
}

@Composable
fun StayarSubCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    isDashed: Boolean = false,
    startStripeColor: Color? = null,
    shapeRadius: Dp = 14.dp,
    innerPadding: PaddingValues? = null,
    verticalSpacing: Dp = 8.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(shapeRadius)
    val resolvedBorder = borderColor ?: if (isDashed) c.lineDraft else c.lineSaved
    val stroke = if (isDashed) null else BorderStroke(a11y.cardBorderWidth, resolvedBorder)
    val surfaceBg = if (startStripeColor != null || isDashed) c.bgElev else c.bgElev2
    val resolvedPadding = innerPadding ?: PaddingValues(
        start = if (startStripeColor != null) 14.dp else 12.dp,
        end = 12.dp,
        top = 12.dp,
        bottom = 12.dp
    )

    @Composable
    fun SubCardBody() {
        Box(
            modifier = Modifier
                .then(
                    if (isDashed) {
                        Modifier.dashedBorder(a11y.cardBorderWidth, resolvedBorder, shapeRadius)
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (startStripeColor != null) {
                        Modifier.inlineStartStripe(if (c.isSunMode) 6.dp else 5.dp, startStripeColor, isRtl)
                    } else {
                        Modifier
                    }
                )
        ) {
            Column(
                modifier = Modifier.padding(resolvedPadding),
                verticalArrangement = Arrangement.spacedBy(verticalSpacing),
                content = content
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = surfaceBg,
            border = stroke,
            modifier = modifier
        ) {
            SubCardBody()
        }
    } else {
        Surface(
            shape = shape,
            color = surfaceBg,
            border = stroke,
            modifier = modifier
        ) {
            SubCardBody()
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    danger: Boolean = false,
    cancelText: String = "انصراف",
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev,
            border = BorderStroke(2.dp, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .stayarStaggerAppear(key = title, index = 0, slideYDp = 12.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textDim
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
                        modifier = Modifier
                            .heightIn(min = a11y.minTouchTarget)
                            .testTag("confirm_dialog_cancel")
                    ) {
                        Text(cancelText, color = c.text, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (danger) c.danger else c.primaryBg,
                            contentColor = if (danger) Color.White else c.primaryInk
                        ),
                        modifier = Modifier
                            .heightIn(min = a11y.minTouchTarget)
                            .testTag("confirm_dialog_ok")
                    ) {
                        Text(confirmText, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AppToastSnackbar(
    message: String,
    isError: Boolean,
    undoAuditId: String?,
    onUndo: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val bg = if (isError) c.danger else c.primaryBg
    val fg = if (isError) Color.White else c.primaryInk

    Surface(
        onClick = onDismiss,
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(2.dp, if (isError) c.debitAccent else c.borderStrong),
        shadowElevation = 0.dp,
        modifier = modifier
            .widthIn(max = 480.dp)
            .testTag("toast_snackbar")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = fg,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!undoAuditId.isNullOrBlank()) {
                Button(
                    onClick = { onUndo(undoAuditId) },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.fabBg,
                        contentColor = c.fabInk
                    ),
                    modifier = Modifier
                        .heightIn(min = a11y.minTouchTarget)
                        .tourTarget(TourTargets.TOAST_UNDO)
                        .testTag("toast_undo_button")
                ) {
                    Icon(
                        imageVector = StayarIcons.Undo,
                        contentDescription = "واگرد",
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "واگرد",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }
    }
}
