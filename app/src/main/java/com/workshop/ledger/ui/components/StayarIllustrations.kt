package com.workshop.ledger.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarMotionEasing

enum class WorkshopIllustKind {
    PLUMB,
    LEVEL,
    TROWEL,
    BARROW,
    MEDAL,
    WALLET,
    RECEIPT_DOC,
    BLUEPRINT,
    RULER,
    STAMP,
    PRINT_DESK,
    SHIELD_HEALTH,
    TOUR_COMPASS,
    LEDGER,
    CALC
}

enum class SectionBadgeTone {
    DEFAULT,
    GOLD,
    CREDIT,
    DEBIT
}

enum class HeroCornerVariant {
    BLUEPRINT,
    PLUMB,
    LEVEL,
    WALLET,
    SETTLEMENT,
    PRINT,
    HEALTH
}

/**
 * Bespoke Bauhaus geometric Stayar architectural emblem (used in TopBar, Print Studio, Tour Completion Medal, PIN Gate).
 */
@Composable
fun StayarEmblem(
    size: Dp = 36.dp,
    inkSaver: Boolean = false,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val useBw = inkSaver || c.isSunMode
    val primary = if (useBw) c.text else c.primaryBg
    val accent = if (useBw) c.text else c.brandGold
    val bgFill = if (useBw) c.bgElev else c.bgElev2
    val diamondFill = if (useBw) c.bgElev else c.brandGold.copy(alpha = 0.18f)

    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 40f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawRoundRect(
            color = bgFill,
            topLeft = Offset(2f * s, 2f * s),
            size = Size(36f * s, 36f * s),
            cornerRadius = CornerRadius(8f * s, 8f * s)
        )
        drawRoundRect(
            color = primary,
            topLeft = Offset(2f * s, 2f * s),
            size = Size(36f * s, 36f * s),
            cornerRadius = CornerRadius(8f * s, 8f * s),
            style = stroke
        )
        // Crossbar & plumb line
        drawLine(primary, Offset(9f * s, 11f * s), Offset(31f * s, 11f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
        drawLine(primary, Offset(20f * s, 11f * s), Offset(20f * s, 17f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)

        // Plumb diamond
        val diamond = Path().apply {
            moveTo(20f * s, 17f * s)
            lineTo(27f * s, 25f * s)
            lineTo(20f * s, 33f * s)
            lineTo(13f * s, 25f * s)
            close()
        }
        drawPath(diamond, color = diamondFill)
        drawPath(diamond, color = accent, style = stroke)

        drawLine(primary, Offset(15f * s, 25f * s), Offset(25f * s, 25f * s), strokeWidth = 1.6f * s, cap = StrokeCap.Round)
        drawCircle(primary, radius = 2f * s, center = Offset(20f * s, 25f * s))

        // Corner crop marks
        val cropColor = primary.copy(alpha = 0.55f)
        drawLine(cropColor, Offset(7f * s, 7f * s), Offset(11f * s, 7f * s), strokeWidth = 1.4f * s, cap = StrokeCap.Round)
        drawLine(cropColor, Offset(7f * s, 7f * s), Offset(7f * s, 11f * s), strokeWidth = 1.4f * s, cap = StrokeCap.Round)
        drawLine(cropColor, Offset(33f * s, 33f * s), Offset(29f * s, 33f * s), strokeWidth = 1.4f * s, cap = StrokeCap.Round)
        drawLine(cropColor, Offset(33f * s, 33f * s), Offset(33f * s, 29f * s), strokeWidth = 1.4f * s, cap = StrokeCap.Round)
    }
}

/**
 * Crisp 2px-stroke duotone workshop Canvas illustrations matching Bauhaus Stayar specification.
 */
@Composable
fun WorkshopIllustration(
    kind: WorkshopIllustKind,
    size: Dp = 76.dp,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current

    Canvas(modifier = modifier.size(size)) {
        val ink = c.text
        val surface = c.bgElev
        val subtleSurface = c.bgElev2
        val muted = if (c.isSunMode) c.text.copy(alpha = 0.45f) else c.borderStrong
        val gold = if (c.isSunMode) c.text else c.brandGold
        val goldTint = if (c.isSunMode) c.bgElev else c.warnTint
        val credit = if (c.isSunMode) c.text else c.credit
        val creditBorder = if (c.isSunMode) c.text else c.creditBorder
        val creditTint = if (c.isSunMode) c.bgElev else c.creditTint

        val s = this.size.minDimension / 80f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(3f * s, 3f * s), 0f)
        val fineDashEffect = PathEffect.dashPathEffect(floatArrayOf(2f * s, 2f * s), 0f)

        when (kind) {
            WorkshopIllustKind.PLUMB -> {
                drawLine(muted, Offset(14f * s, 12f * s), Offset(66f * s, 12f * s), strokeWidth = 2f * s, pathEffect = dashEffect, cap = StrokeCap.Round)
                drawRoundRect(surface, Offset(34f * s, 8f * s), Size(12f * s, 5f * s), CornerRadius(2f * s, 2f * s))
                drawRoundRect(ink, Offset(34f * s, 8f * s), Size(12f * s, 5f * s), CornerRadius(2f * s, 2f * s), style = stroke)
                drawLine(ink, Offset(40f * s, 13f * s), Offset(40f * s, 26f * s), strokeWidth = 2f * s, pathEffect = dashEffect, cap = StrokeCap.Round)
                val bob = Path().apply {
                    moveTo(40f * s, 26f * s)
                    lineTo(54f * s, 46f * s)
                    lineTo(40f * s, 68f * s)
                    lineTo(26f * s, 46f * s)
                    close()
                }
                drawPath(bob, color = goldTint)
                drawPath(bob, color = gold, style = stroke)
                drawLine(ink, Offset(28f * s, 46f * s), Offset(52f * s, 46f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawCircle(ink, radius = 3f * s, center = Offset(40f * s, 46f * s))
                drawLine(muted, Offset(30f * s, 73f * s), Offset(50f * s, 73f * s), strokeWidth = 2f * s, pathEffect = fineDashEffect, cap = StrokeCap.Round)
            }

            WorkshopIllustKind.TROWEL -> {
                drawLine(muted, Offset(16f * s, 62f * s), Offset(64f * s, 62f * s), strokeWidth = 2f * s, pathEffect = dashEffect, cap = StrokeCap.Round)
                val blade = Path().apply {
                    moveTo(18f * s, 54f * s)
                    lineTo(44f * s, 24f * s)
                    lineTo(58f * s, 38f * s)
                    lineTo(28f * s, 60f * s)
                    close()
                }
                drawPath(blade, color = goldTint)
                drawPath(blade, color = gold, style = stroke)
                drawLine(ink, Offset(30f * s, 48f * s), Offset(44f * s, 34f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(ink, Offset(51f * s, 31f * s), Offset(58f * s, 24f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                rotate(degrees = 45f, pivot = Offset(61f * s, 17.5f * s)) {
                    drawRoundRect(surface, Offset(55f * s, 14f * s), Size(12f * s, 7f * s), CornerRadius(3f * s, 3f * s))
                    drawRoundRect(ink, Offset(55f * s, 14f * s), Size(12f * s, 7f * s), CornerRadius(3f * s, 3f * s), style = stroke)
                }
            }

            WorkshopIllustKind.LEVEL -> {
                drawLine(muted, Offset(10f * s, 58f * s), Offset(70f * s, 58f * s), strokeWidth = 2f * s, pathEffect = dashEffect, cap = StrokeCap.Round)
                drawRoundRect(goldTint, Offset(10f * s, 28f * s), Size(60f * s, 22f * s), CornerRadius(4f * s, 4f * s))
                drawRoundRect(gold, Offset(10f * s, 28f * s), Size(60f * s, 22f * s), CornerRadius(4f * s, 4f * s), style = stroke)
                listOf(18f to 33f, 24f to 32f, 56f to 32f, 62f to 33f).forEach { (x, y2) ->
                    drawLine(ink, Offset(x * s, 28f * s), Offset(x * s, y2 * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                }
                drawRoundRect(surface, Offset(29f * s, 33f * s), Size(22f * s, 12f * s), CornerRadius(6f * s, 6f * s))
                drawRoundRect(ink, Offset(29f * s, 33f * s), Size(22f * s, 12f * s), CornerRadius(6f * s, 6f * s), style = stroke)
                drawLine(ink, Offset(36f * s, 33f * s), Offset(36f * s, 45f * s), strokeWidth = 2f * s)
                drawLine(ink, Offset(44f * s, 33f * s), Offset(44f * s, 45f * s), strokeWidth = 2f * s)
                drawCircle(gold, radius = 3f * s, center = Offset(40f * s, 39f * s))
            }

            WorkshopIllustKind.BARROW -> {
                drawLine(muted, Offset(10f * s, 64f * s), Offset(70f * s, 64f * s), strokeWidth = 2f * s, pathEffect = dashEffect, cap = StrokeCap.Round)
                val tray = Path().apply {
                    moveTo(18f * s, 28f * s)
                    lineTo(56f * s, 28f * s)
                    lineTo(48f * s, 48f * s)
                    lineTo(24f * s, 48f * s)
                    close()
                }
                drawPath(tray, color = goldTint)
                drawPath(tray, color = gold, style = stroke)
                drawLine(ink, Offset(56f * s, 28f * s), Offset(66f * s, 22f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(ink, Offset(18f * s, 28f * s), Offset(12f * s, 40f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(ink, Offset(48f * s, 48f * s), Offset(54f * s, 62f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(ink, Offset(26f * s, 48f * s), Offset(22f * s, 58f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawCircle(surface, radius = 7f * s, center = Offset(22f * s, 56f * s))
                drawCircle(ink, radius = 7f * s, center = Offset(22f * s, 56f * s), style = stroke)
                drawCircle(gold, radius = 2.2f * s, center = Offset(22f * s, 56f * s))
            }

            WorkshopIllustKind.WALLET -> {
                drawRoundRect(goldTint, Offset(12f * s, 22f * s), Size(52f * s, 38f * s), CornerRadius(6f * s, 6f * s))
                drawRoundRect(gold, Offset(12f * s, 22f * s), Size(52f * s, 38f * s), CornerRadius(6f * s, 6f * s), style = stroke)
                drawLine(ink, Offset(12f * s, 32f * s), Offset(64f * s, 32f * s), strokeWidth = 2f * s)
                drawRoundRect(surface, Offset(44f * s, 38f * s), Size(22f * s, 14f * s), CornerRadius(4f * s, 4f * s))
                drawRoundRect(ink, Offset(44f * s, 38f * s), Size(22f * s, 14f * s), CornerRadius(4f * s, 4f * s), style = stroke)
                drawCircle(gold, radius = 2.5f * s, center = Offset(52f * s, 45f * s))
                val flap = Path().apply {
                    moveTo(22f * s, 16f * s)
                    lineTo(44f * s, 12f * s)
                    lineTo(50f * s, 22f * s)
                }
                drawPath(flap, color = ink, style = Stroke(width = 2f * s, pathEffect = dashEffect, cap = StrokeCap.Round))
            }

            WorkshopIllustKind.RECEIPT_DOC -> {
                val slip = Path().apply {
                    moveTo(20f * s, 12f * s)
                    lineTo(60f * s, 12f * s)
                    lineTo(60f * s, 66f * s)
                    lineTo(54f * s, 62f * s)
                    lineTo(47f * s, 66f * s)
                    lineTo(40f * s, 62f * s)
                    lineTo(33f * s, 66f * s)
                    lineTo(26f * s, 62f * s)
                    lineTo(20f * s, 66f * s)
                    close()
                }
                drawPath(slip, color = goldTint)
                drawPath(slip, color = gold, style = stroke)
                drawLine(ink, Offset(28f * s, 24f * s), Offset(52f * s, 24f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(ink, Offset(28f * s, 34f * s), Offset(48f * s, 34f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(ink, Offset(28f * s, 44f * s), Offset(42f * s, 44f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawCircle(surface, radius = 10f * s, center = Offset(54f * s, 48f * s))
                drawCircle(creditBorder, radius = 10f * s, center = Offset(54f * s, 48f * s), style = stroke)
                val check = Path().apply {
                    moveTo(50f * s, 48f * s)
                    lineTo(53f * s, 51f * s)
                    lineTo(58f * s, 45f * s)
                }
                drawPath(check, color = credit, style = stroke)
            }

            WorkshopIllustKind.BLUEPRINT -> {
                drawRoundRect(goldTint, Offset(10f * s, 14f * s), Size(60f * s, 50f * s), CornerRadius(4f * s, 4f * s))
                drawRoundRect(gold, Offset(10f * s, 14f * s), Size(60f * s, 50f * s), CornerRadius(4f * s, 4f * s), style = stroke)
                drawLine(muted, Offset(10f * s, 26f * s), Offset(70f * s, 26f * s), strokeWidth = 2f * s, pathEffect = dashEffect)
                drawLine(muted, Offset(26f * s, 14f * s), Offset(26f * s, 64f * s), strokeWidth = 2f * s, pathEffect = dashEffect)
                drawRoundRect(surface, Offset(34f * s, 34f * s), Size(26f * s, 20f * s), CornerRadius(2f * s, 2f * s))
                drawRoundRect(ink, Offset(34f * s, 34f * s), Size(26f * s, 20f * s), CornerRadius(2f * s, 2f * s), style = stroke)
                drawLine(gold, Offset(40f * s, 44f * s), Offset(54f * s, 44f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(gold, Offset(47f * s, 38f * s), Offset(47f * s, 50f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
            }

            WorkshopIllustKind.RULER -> {
                drawLine(muted, Offset(10f * s, 62f * s), Offset(70f * s, 62f * s), strokeWidth = 2f * s, pathEffect = dashEffect, cap = StrokeCap.Round)
                val outer = Path().apply {
                    moveTo(14f * s, 56f * s)
                    lineTo(64f * s, 18f * s)
                    lineTo(64f * s, 56f * s)
                    close()
                }
                drawPath(outer, color = goldTint)
                drawPath(outer, color = gold, style = stroke)
                val inner = Path().apply {
                    moveTo(32f * s, 48f * s)
                    lineTo(56f * s, 30f * s)
                    lineTo(56f * s, 48f * s)
                    close()
                }
                drawPath(inner, color = surface)
                drawPath(inner, color = ink, style = stroke)
                listOf(22f to 52f, 30f to 53f, 38f to 52f, 46f to 53f, 54f to 52f).forEach { (x, yTop) ->
                    drawLine(ink, Offset(x * s, 56f * s), Offset(x * s, yTop * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                }
            }

            WorkshopIllustKind.STAMP -> {
                drawLine(muted, Offset(12f * s, 66f * s), Offset(68f * s, 66f * s), strokeWidth = 2f * s, pathEffect = dashEffect, cap = StrokeCap.Round)
                drawRoundRect(goldTint, Offset(18f * s, 48f * s), Size(44f * s, 10f * s), CornerRadius(3f * s, 3f * s))
                drawRoundRect(gold, Offset(18f * s, 48f * s), Size(44f * s, 10f * s), CornerRadius(3f * s, 3f * s), style = stroke)
                drawRect(surface, Offset(24f * s, 58f * s), Size(32f * s, 5f * s))
                drawRect(ink, Offset(24f * s, 58f * s), Size(32f * s, 5f * s), style = stroke)
                val handle = Path().apply {
                    moveTo(32f * s, 48f * s)
                    lineTo(32f * s, 39f * s)
                    quadraticTo(29f * s, 32f * s, 29f * s, 25f * s)
                    arcTo(
                        rect = androidx.compose.ui.geometry.Rect(29f * s, 14f * s, 51f * s, 36f * s),
                        startAngleDegrees = 180f,
                        sweepAngleDegrees = 180f,
                        forceMoveTo = false
                    )
                    quadraticTo(51f * s, 32f * s, 48f * s, 39f * s)
                    lineTo(48f * s, 48f * s)
                }
                drawPath(handle, color = surface)
                drawPath(handle, color = ink, style = stroke)
                drawCircle(gold, radius = 3f * s, center = Offset(40f * s, 24f * s))
            }

            WorkshopIllustKind.PRINT_DESK -> {
                drawRoundRect(subtleSurface, Offset(10f * s, 14f * s), Size(60f * s, 52f * s), CornerRadius(6f * s, 6f * s))
                drawRoundRect(muted, Offset(10f * s, 14f * s), Size(60f * s, 52f * s), CornerRadius(6f * s, 6f * s), style = Stroke(width = 2f * s, pathEffect = dashEffect))
                drawRoundRect(surface, Offset(20f * s, 10f * s), Size(40f * s, 52f * s), CornerRadius(3f * s, 3f * s))
                drawRoundRect(ink, Offset(20f * s, 10f * s), Size(40f * s, 52f * s), CornerRadius(3f * s, 3f * s), style = stroke)
                drawRoundRect(goldTint, Offset(26f * s, 16f * s), Size(28f * s, 6f * s), CornerRadius(1.5f * s, 1.5f * s))
                drawRoundRect(gold, Offset(26f * s, 16f * s), Size(28f * s, 6f * s), CornerRadius(1.5f * s, 1.5f * s), style = stroke)
                drawLine(ink, Offset(26f * s, 29f * s), Offset(54f * s, 29f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(muted, Offset(26f * s, 36f * s), Offset(48f * s, 36f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(muted, Offset(26f * s, 43f * s), Offset(52f * s, 43f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawRoundRect(muted, Offset(26f * s, 49f * s), Size(12f * s, 7f * s), CornerRadius(1f * s, 1f * s), style = Stroke(width = 1.6f * s, pathEffect = fineDashEffect))
                drawRoundRect(muted, Offset(42f * s, 49f * s), Size(12f * s, 7f * s), CornerRadius(1f * s, 1f * s), style = Stroke(width = 1.6f * s, pathEffect = fineDashEffect))
            }

            WorkshopIllustKind.SHIELD_HEALTH -> {
                val shield = Path().apply {
                    moveTo(40f * s, 10f * s)
                    lineTo(62f * s, 19f * s)
                    lineTo(62f * s, 37f * s)
                    cubicTo(62f * s, 51f * s, 52.5f * s, 61.5f * s, 40f * s, 66f * s)
                    cubicTo(27.5f * s, 61.5f * s, 18f * s, 51f * s, 18f * s, 37f * s)
                    lineTo(18f * s, 19f * s)
                    close()
                }
                drawPath(shield, color = creditTint)
                drawPath(shield, color = creditBorder, style = stroke)
                drawLine(ink, Offset(40f * s, 16f * s), Offset(40f * s, 24f * s), strokeWidth = 2f * s, pathEffect = fineDashEffect, cap = StrokeCap.Round)
                val diamond = Path().apply {
                    moveTo(40f * s, 24f * s)
                    lineTo(49f * s, 36f * s)
                    lineTo(40f * s, 50f * s)
                    lineTo(31f * s, 36f * s)
                    close()
                }
                drawPath(diamond, color = surface)
                drawPath(diamond, color = gold, style = stroke)
                val check = Path().apply {
                    moveTo(35f * s, 36f * s)
                    lineTo(38.5f * s, 39.5f * s)
                    lineTo(46f * s, 31f * s)
                }
                drawPath(check, color = credit, style = stroke)
            }

            WorkshopIllustKind.TOUR_COMPASS -> {
                drawCircle(goldTint, radius = 26f * s, center = Offset(40f * s, 40f * s))
                drawCircle(gold, radius = 26f * s, center = Offset(40f * s, 40f * s), style = stroke)
                drawCircle(surface, radius = 20f * s, center = Offset(40f * s, 40f * s))
                drawCircle(ink, radius = 20f * s, center = Offset(40f * s, 40f * s), style = Stroke(width = 1.8f * s, pathEffect = dashEffect))
                val needle = Path().apply {
                    moveTo(50f * s, 30f * s)
                    lineTo(43f * s, 43f * s)
                    lineTo(30f * s, 50f * s)
                    lineTo(37f * s, 37f * s)
                    close()
                }
                drawPath(needle, color = gold)
                drawPath(needle, color = ink, style = stroke)
                drawCircle(surface, radius = 2.5f * s, center = Offset(40f * s, 40f * s))
                drawCircle(ink, radius = 2.5f * s, center = Offset(40f * s, 40f * s), style = stroke)
                drawLine(ink, Offset(40f * s, 10f * s), Offset(40f * s, 15f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(ink, Offset(40f * s, 65f * s), Offset(40f * s, 70f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(ink, Offset(10f * s, 40f * s), Offset(15f * s, 40f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(ink, Offset(65f * s, 40f * s), Offset(70f * s, 40f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
            }

            WorkshopIllustKind.LEDGER -> {
                drawRoundRect(goldTint, Offset(14f * s, 14f * s), Size(52f * s, 52f * s), CornerRadius(5f * s, 5f * s))
                drawRoundRect(gold, Offset(14f * s, 14f * s), Size(52f * s, 52f * s), CornerRadius(5f * s, 5f * s), style = stroke)
                drawLine(ink, Offset(40f * s, 14f * s), Offset(40f * s, 66f * s), strokeWidth = 2f * s)
                drawLine(ink, Offset(21f * s, 26f * s), Offset(34f * s, 26f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(muted, Offset(21f * s, 35f * s), Offset(34f * s, 35f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(muted, Offset(21f * s, 44f * s), Offset(32f * s, 44f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(ink, Offset(46f * s, 26f * s), Offset(59f * s, 26f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(muted, Offset(46f * s, 35f * s), Offset(59f * s, 35f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                val bookmark = Path().apply {
                    moveTo(52f * s, 14f * s)
                    lineTo(58f * s, 14f * s)
                    lineTo(58f * s, 28f * s)
                    lineTo(55f * s, 25f * s)
                    lineTo(52f * s, 28f * s)
                    close()
                }
                drawPath(bookmark, color = gold)
                drawPath(bookmark, color = ink, style = stroke)
            }

            WorkshopIllustKind.CALC -> {
                drawRoundRect(goldTint, Offset(18f * s, 10f * s), Size(44f * s, 60f * s), CornerRadius(6f * s, 6f * s))
                drawRoundRect(gold, Offset(18f * s, 10f * s), Size(44f * s, 60f * s), CornerRadius(6f * s, 6f * s), style = stroke)
                drawRoundRect(surface, Offset(24f * s, 16f * s), Size(32f * s, 14f * s), CornerRadius(2.5f * s, 2.5f * s))
                drawRoundRect(ink, Offset(24f * s, 16f * s), Size(32f * s, 14f * s), CornerRadius(2.5f * s, 2.5f * s), style = stroke)
                drawLine(gold, Offset(30f * s, 23f * s), Offset(50f * s, 23f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                listOf(24f, 36f, 48f).forEach { x ->
                    drawRoundRect(surface, Offset(x * s, 36f * s), Size(8f * s, 7f * s), CornerRadius(1.5f * s, 1.5f * s))
                    drawRoundRect(ink, Offset(x * s, 36f * s), Size(8f * s, 7f * s), CornerRadius(1.5f * s, 1.5f * s), style = stroke)
                }
                listOf(24f, 36f).forEach { x ->
                    drawRoundRect(surface, Offset(x * s, 48f * s), Size(8f * s, 7f * s), CornerRadius(1.5f * s, 1.5f * s))
                    drawRoundRect(ink, Offset(x * s, 48f * s), Size(8f * s, 7f * s), CornerRadius(1.5f * s, 1.5f * s), style = stroke)
                }
                drawRoundRect(gold, Offset(48f * s, 48f * s), Size(8f * s, 16f * s), CornerRadius(1.5f * s, 1.5f * s))
                drawRoundRect(ink, Offset(48f * s, 48f * s), Size(8f * s, 16f * s), CornerRadius(1.5f * s, 1.5f * s), style = stroke)
                drawRoundRect(surface, Offset(24f * s, 59f * s), Size(20f * s, 5f * s), CornerRadius(1.5f * s, 1.5f * s))
                drawRoundRect(ink, Offset(24f * s, 59f * s), Size(20f * s, 5f * s), CornerRadius(1.5f * s, 1.5f * s), style = stroke)
            }

            WorkshopIllustKind.MEDAL -> {
                val leftRibbon = Path().apply {
                    moveTo(30f * s, 46f * s)
                    lineTo(24f * s, 70f * s)
                    lineTo(34f * s, 65f * s)
                    lineTo(40f * s, 70f * s)
                    close()
                }
                val rightRibbon = Path().apply {
                    moveTo(50f * s, 46f * s)
                    lineTo(56f * s, 70f * s)
                    lineTo(46f * s, 65f * s)
                    lineTo(40f * s, 70f * s)
                    close()
                }
                drawPath(leftRibbon, color = goldTint)
                drawPath(leftRibbon, color = ink, style = stroke)
                drawPath(rightRibbon, color = goldTint)
                drawPath(rightRibbon, color = ink, style = stroke)
                drawCircle(goldTint, radius = 20f * s, center = Offset(40f * s, 32f * s))
                drawCircle(gold, radius = 20f * s, center = Offset(40f * s, 32f * s), style = stroke)
                drawCircle(surface, radius = 14f * s, center = Offset(40f * s, 32f * s))
                drawCircle(ink, radius = 14f * s, center = Offset(40f * s, 32f * s), style = Stroke(width = 1.8f * s, pathEffect = fineDashEffect))
                val gem = Path().apply {
                    moveTo(40f * s, 22f * s)
                    lineTo(46f * s, 32f * s)
                    lineTo(40f * s, 42f * s)
                    lineTo(34f * s, 32f * s)
                    close()
                }
                drawPath(gem, color = gold)
                drawPath(gem, color = ink, style = stroke)
            }
        }
    }
}

/**
 * Crisp square duotone section header icon badge matching Bauhaus `.date-icon-badge` & `.sec-badge--*`.
 */
@Composable
fun SectionIconBadge(
    icon: ImageVector,
    contentDescription: String? = null,
    tone: SectionBadgeTone = SectionBadgeTone.DEFAULT,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val bgColor = when {
        c.isSunMode -> c.bgElev2
        tone == SectionBadgeTone.GOLD -> c.warnTint
        tone == SectionBadgeTone.CREDIT -> c.creditTint
        tone == SectionBadgeTone.DEBIT -> c.debitTint
        else -> c.bgElev2
    }
    val borderColor = when {
        c.isSunMode -> c.borderStrong
        tone == SectionBadgeTone.GOLD -> c.warnBorder
        tone == SectionBadgeTone.CREDIT -> c.creditBorder
        tone == SectionBadgeTone.DEBIT -> c.debitAccent
        else -> c.borderStrong
    }
    val iconColor = when {
        c.isSunMode -> c.text
        tone == SectionBadgeTone.GOLD -> c.brandGold
        tone == SectionBadgeTone.CREDIT -> c.credit
        tone == SectionBadgeTone.DEBIT -> c.debitAccent
        else -> c.text
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, borderColor),
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconColor,
                modifier = Modifier.size(size * 0.54f)
            )
        }
    }
}

/**
 * Architectural empty-state card with dashed frame, workshop vector illustration, and optional primary CTA.
 */
@Composable
fun StayarEmptyState(
    kind: WorkshopIllustKind,
    title: String,
    hint: String,
    ctaLabel: String? = null,
    onCtaClick: (() -> Unit)? = null,
    ctaTestTag: String? = null,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val floatY = rememberStayarFloatOffsetDp(enabled = true, amplitudeDp = 2.5f, durationMs = 2600)
    StayarCard(
        isDashed = true,
        borderColor = c.borderStrong,
        modifier = modifier
            .fillMaxWidth()
            .stayarStaggerAppear(key = kind to title, index = 0, slideYDp = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WorkshopIllustration(
                kind = kind,
                size = 76.dp,
                modifier = Modifier.offset(y = floatY)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = c.text,
                textAlign = TextAlign.Center
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = c.textDim,
                textAlign = TextAlign.Center
            )
            if (ctaLabel != null && onCtaClick != null) {
                Spacer(Modifier.height(4.dp))
                StayarGradientButton(
                    onClick = onCtaClick,
                    modifier = if (ctaTestTag != null) Modifier.testTag(ctaTestTag) else Modifier
                ) {
                    Text(
                        text = ctaLabel,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.primaryInk
                    )
                }
            }
        }
    }
}

/**
 * Animated progress ring matching `progressRingSvg` in `helpers_12f68137.txt` (instant under Reduce Motion).
 */
@Composable
fun StayarProgressRing(
    progress: Float,
    size: Dp = 44.dp,
    strokeWidth: Dp = 3.5.dp,
    toneColor: Color? = null,
    dashedInner: Boolean = false,
    centerLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgressState = animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (a11y.reduceMotion) snap() else tween(450, easing = StayarMotionEasing),
        label = "stayar_progress_ring"
    )
    val fillCol = if (c.isSunMode) c.text else (toneColor ?: c.creditBorder)
    val trackCol = c.border
    val innerDashCol = c.borderStrong.copy(alpha = 0.45f)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val sw = strokeWidth.toPx()
            val inset = sw
            val arcSize = Size(
                width = (this.size.width - inset * 2f).coerceAtLeast(1f),
                height = (this.size.height - inset * 2f).coerceAtLeast(1f)
            )
            drawArc(
                color = trackCol,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = sw, cap = StrokeCap.Round)
            )
            if (dashedInner) {
                val innerInset = inset + sw + 2.5.dp.toPx()
                val innerSize = Size(
                    width = (this.size.width - innerInset * 2f).coerceAtLeast(4f),
                    height = (this.size.height - innerInset * 2f).coerceAtLeast(4f)
                )
                drawArc(
                    color = innerDashCol,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(innerInset, innerInset),
                    size = innerSize,
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.5.dp.toPx()), 0f)
                    )
                )
            }
            val animatedProgress = animatedProgressState.value
            if (animatedProgress > 0f) {
                drawArc(
                    color = fillCol,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round)
                )
            }
        }
        if (centerLabel != null) {
            AnimatedContent(
                targetState = centerLabel,
                transitionSpec = { StayarMotion.popEnter(a11y.reduceMotion) togetherWith StayarMotion.popExit(a11y.reduceMotion) },
                label = "progress_ring_label"
            ) { lbl ->
                Text(
                    text = lbl,
                    style = NumericTextStyle.copy(
                        fontSize = if (size >= 52.dp) 13.sp else 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = c.text
                )
            }
        }
    }
}

/**
 * Multi-segment ring chart matching `multiSegmentRingSvg`.
 */
@Composable
fun StayarMultiSegmentRing(
    segments: List<Pair<Float, Color>>,
    size: Dp = 92.dp,
    strokeWidth: Dp = 8.dp,
    centerVal: String? = null,
    centerSub: String? = null,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val total = segments.sumOf { it.first.coerceAtLeast(0f).toDouble() }.toFloat()
    val sweepAnim = remember { Animatable(if (a11y.reduceMotion) 1f else 0f) }
    LaunchedEffect(segments, a11y.reduceMotion) {
        if (a11y.reduceMotion) {
            sweepAnim.snapTo(1f)
        } else {
            sweepAnim.snapTo(0f)
            sweepAnim.animateTo(1f, tween(durationMillis = 540, easing = StayarMotionEasing))
        }
    }
    val sweepProgress = sweepAnim.value.coerceIn(0f, 1f)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val sw = strokeWidth.toPx()
            val inset = sw
            val arcSize = Size(
                width = (this.size.width - inset * 2f).coerceAtLeast(1f),
                height = (this.size.height - inset * 2f).coerceAtLeast(1f)
            )
            if (total <= 0f) {
                drawArc(
                    color = c.border.copy(alpha = 0.55f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = sw, cap = StrokeCap.Butt)
                )
            } else {
                val activeCount = segments.count { it.first > 0f }
                val gapDeg = if (activeCount > 1) 4f else 0f
                var startAngle = -90f
                segments.forEach { (value, color) ->
                    if (value > 0f) {
                        val targetSweep = (value / total) * 360f - gapDeg
                        val sweep = targetSweep * sweepProgress
                        if (sweep > 0.5f) {
                            drawArc(
                                color = if (c.isSunMode) c.text else color,
                                startAngle = startAngle + gapDeg / 2f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = sw, cap = StrokeCap.Butt)
                            )
                        }
                        startAngle += (value / total) * 360f * sweepProgress
                    }
                }
            }
        }
        if (centerVal != null || centerSub != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (centerVal != null) {
                    AnimatedContent(
                        targetState = centerVal,
                        transitionSpec = { StayarMotion.popEnter(a11y.reduceMotion) togetherWith StayarMotion.popExit(a11y.reduceMotion) },
                        label = "multi_ring_center"
                    ) { valText ->
                        Text(
                            text = valText,
                            style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold),
                            color = c.text
                        )
                    }
                }
                if (centerSub != null) {
                    Text(
                        text = centerSub,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = c.textDim
                    )
                }
            }
        }
    }
}

/**
 * Subtle CAD/workshop vector corner accent matching `heroCornerAccentSvg` in `helpers_12f68137.txt`.
 */
@Composable
fun HeroCornerVariantDecoration(
    variant: HeroCornerVariant,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val baseInk = if (c.isSunMode) Color.Black else c.borderStrong
    val gold = if (c.isSunMode) Color.Black else c.brandGold
    val creditCol = if (c.isSunMode) Color.Black else c.creditBorder
    val alphaMul = when {
        c.isSunMode -> 0.10f
        c.isDark -> 0.20f
        else -> 0.24f
    }

    Canvas(modifier = modifier.size(width = 120.dp, height = 76.dp)) {
        val sx = size.width / 120f
        val sy = size.height / 76f
        fun p(x: Float, y: Float) = Offset(x * sx, y * sy)
        val dash23 = PathEffect.dashPathEffect(floatArrayOf(2f * sx, 3f * sx), 0f)
        val dash33 = PathEffect.dashPathEffect(floatArrayOf(3f * sx, 3f * sx), 0f)
        val dash22 = PathEffect.dashPathEffect(floatArrayOf(2f * sx, 2f * sx), 0f)

        when (variant) {
            HeroCornerVariant.BLUEPRINT -> {
                val grid = baseInk.copy(alpha = 0.28f * alphaMul)
                listOf(12f, 28f, 44f, 60f).forEach { y ->
                    drawLine(grid, p(16f, y), p(108f, y), strokeWidth = 0.8f * sx, pathEffect = dash23)
                }
                listOf(32f, 56f, 80f, 104f).forEach { x ->
                    drawLine(grid, p(x, 4f), p(x, 76f), strokeWidth = 0.8f * sx, pathEffect = dash23)
                }
                drawCircle(
                    color = gold.copy(alpha = 0.48f * alphaMul),
                    radius = 16f * sx,
                    center = p(88f, 24f),
                    style = Stroke(width = 1.25f * sx, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * sx, 3f * sx), 0f))
                )
                drawLine(gold.copy(alpha = 0.36f * alphaMul), p(88f, 4f), p(88f, 44f), strokeWidth = 1f * sx)
                drawLine(gold.copy(alpha = 0.36f * alphaMul), p(68f, 24f), p(108f, 24f), strokeWidth = 1f * sx)
            }

            HeroCornerVariant.PLUMB -> {
                drawLine(baseInk.copy(alpha = 0.34f * alphaMul), p(12f, 14f), p(108f, 14f), strokeWidth = 1f * sx, pathEffect = dash33)
                drawLine(baseInk.copy(alpha = 0.34f * alphaMul), p(94f, 14f), p(94f, 32f), strokeWidth = 1f * sx, pathEffect = dash33)
                val diamond = Path().apply {
                    moveTo(94f * sx, 32f * sy)
                    lineTo(104f * sx, 48f * sy)
                    lineTo(94f * sx, 66f * sy)
                    lineTo(84f * sx, 48f * sy)
                    close()
                }
                drawPath(diamond, gold.copy(alpha = 0.45f * alphaMul), style = Stroke(width = 1.5f * sx))
                drawLine(baseInk.copy(alpha = 0.36f * alphaMul), p(86f, 48f), p(102f, 48f), strokeWidth = 1f * sx)
            }

            HeroCornerVariant.LEVEL -> {
                drawRoundRect(
                    color = baseInk.copy(alpha = 0.30f * alphaMul),
                    topLeft = p(26f, 18f),
                    size = Size(84f * sx, 20f * sy),
                    cornerRadius = CornerRadius(5f * sx, 5f * sx),
                    style = Stroke(width = 1.25f * sx)
                )
                drawRoundRect(
                    color = gold.copy(alpha = 0.50f * alphaMul),
                    topLeft = p(54f, 22f),
                    size = Size(28f * sx, 12f * sy),
                    cornerRadius = CornerRadius(6f * sx, 6f * sx),
                    style = Stroke(width = 1.4f * sx)
                )
                drawCircle(gold.copy(alpha = 0.50f * alphaMul), radius = 3f * sx, center = p(68f, 28f))
                drawLine(baseInk.copy(alpha = 0.28f * alphaMul), p(14f, 54f), p(110f, 54f), strokeWidth = 1f * sx, pathEffect = dash23)
            }

            HeroCornerVariant.WALLET -> {
                drawRoundRect(
                    color = baseInk.copy(alpha = 0.28f * alphaMul),
                    topLeft = p(44f, 14f),
                    size = Size(64f * sx, 44f * sy),
                    cornerRadius = CornerRadius(8f * sx, 8f * sx),
                    style = Stroke(width = 1.25f * sx)
                )
                drawLine(baseInk.copy(alpha = 0.28f * alphaMul), p(44f, 26f), p(108f, 26f), strokeWidth = 1f * sx)
                drawRoundRect(
                    color = gold.copy(alpha = 0.50f * alphaMul),
                    topLeft = p(82f, 34f),
                    size = Size(28f * sx, 14f * sy),
                    cornerRadius = CornerRadius(4f * sx, 4f * sx),
                    style = Stroke(width = 1.4f * sx)
                )
                drawCircle(gold.copy(alpha = 0.50f * alphaMul), radius = 2.5f * sx, center = p(91f, 41f))
            }

            HeroCornerVariant.PRINT -> {
                drawRoundRect(
                    color = baseInk.copy(alpha = 0.30f * alphaMul),
                    topLeft = p(42f, 8f),
                    size = Size(54f * sx, 62f * sy),
                    cornerRadius = CornerRadius(3f * sx, 3f * sx),
                    style = Stroke(width = 1.25f * sx)
                )
                drawLine(gold.copy(alpha = 0.52f * alphaMul), p(50f, 18f), p(88f, 18f), strokeWidth = 2f * sx)
                drawLine(baseInk.copy(alpha = 0.28f * alphaMul), p(50f, 28f), p(86f, 28f), strokeWidth = 1f * sx)
                drawLine(baseInk.copy(alpha = 0.28f * alphaMul), p(50f, 36f), p(78f, 36f), strokeWidth = 1f * sx)
                drawRect(baseInk.copy(alpha = 0.32f * alphaMul), p(50f, 46f), Size(16f * sx, 14f * sy), style = Stroke(width = 1f * sx, pathEffect = dash22))
                drawRect(baseInk.copy(alpha = 0.32f * alphaMul), p(70f, 46f), Size(16f * sx, 14f * sy), style = Stroke(width = 1f * sx, pathEffect = dash22))
            }

            HeroCornerVariant.HEALTH -> {
                val shield = Path().apply {
                    moveTo(78f * sx, 10f * sy)
                    lineTo(100f * sx, 18f * sy)
                    lineTo(100f * sx, 34f * sy)
                    cubicTo(100f * sx, 46f * sy, 91f * sx, 55f * sy, 78f * sx, 60f * sy)
                    cubicTo(65f * sx, 55f * sy, 56f * sx, 46f * sy, 56f * sx, 34f * sy)
                    lineTo(56f * sx, 18f * sy)
                    close()
                }
                drawPath(shield, creditCol.copy(alpha = 0.42f * alphaMul), style = Stroke(width = 1.4f * sx))
                val check = Path().apply {
                    moveTo(68f * sx, 35f * sy)
                    lineTo(75f * sx, 42f * sy)
                    lineTo(88f * sx, 28f * sy)
                }
                drawPath(check, creditCol.copy(alpha = 0.52f * alphaMul), style = Stroke(width = 1.8f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawLine(baseInk.copy(alpha = 0.28f * alphaMul), p(14f, 58f), p(48f, 58f), strokeWidth = 1f * sx, pathEffect = dash23)
            }

            HeroCornerVariant.SETTLEMENT -> {
                drawLine(baseInk.copy(alpha = 0.30f * alphaMul), p(24f, 22f), p(108f, 22f), strokeWidth = 1.25f * sx)
                drawLine(baseInk.copy(alpha = 0.30f * alphaMul), p(24f, 52f), p(108f, 52f), strokeWidth = 1.25f * sx)
                listOf(36f, 66f, 96f).forEach { x ->
                    drawLine(baseInk.copy(alpha = 0.30f * alphaMul), p(x, 22f), p(x, 52f), strokeWidth = 1.25f * sx)
                }
                drawCircle(gold.copy(alpha = 0.50f * alphaMul), radius = 3f * sx, center = p(66f, 14f))
            }
        }
    }
}

enum class QuickTileKind {
    EXPENSE,
    RECEIPT,
    PAYOUT
}

/**
 * Crisp monochrome 2px-stroke architectural/ledger illustration for Quick-Add tiles (`quickTileSvg`).
 */
@Composable
fun QuickTileArtwork(
    kind: QuickTileKind,
    tint: Color,
    fillTint: Color,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 40f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thinStroke = Stroke(width = 1.8f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (kind) {
            QuickTileKind.EXPENSE -> {
                val slip = Path().apply {
                    moveTo(9f * s, 6f * s)
                    lineTo(29f * s, 6f * s)
                    lineTo(29f * s, 33f * s)
                    lineTo(25.7f * s, 30.6f * s)
                    lineTo(22.3f * s, 33f * s)
                    lineTo(19f * s, 30.6f * s)
                    lineTo(15.7f * s, 33f * s)
                    lineTo(12.3f * s, 30.6f * s)
                    lineTo(9f * s, 33f * s)
                    close()
                }
                drawPath(slip, color = tint, style = stroke)
                drawLine(tint, Offset(14f * s, 13f * s), Offset(24f * s, 13f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(tint, Offset(14f * s, 18.5f * s), Offset(21f * s, 18.5f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)

                drawCircle(color = fillTint, radius = 6.5f * s, center = Offset(29f * s, 27f * s))
                drawCircle(color = tint, radius = 6.5f * s, center = Offset(29f * s, 27f * s), style = stroke)

                drawLine(tint, Offset(29f * s, 24.2f * s), Offset(29f * s, 29.8f * s), strokeWidth = 1.8f * s, cap = StrokeCap.Round)
                val arrow = Path().apply {
                    moveTo(26.5f * s, 27.4f * s)
                    lineTo(29f * s, 30f * s)
                    lineTo(31.5f * s, 27.4f * s)
                }
                drawPath(arrow, color = tint, style = thinStroke)
            }

            QuickTileKind.RECEIPT -> {
                drawLine(tint, Offset(20f * s, 6f * s), Offset(20f * s, 20f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                val arrow = Path().apply {
                    moveTo(14.5f * s, 14.5f * s)
                    lineTo(20f * s, 20f * s)
                    lineTo(25.5f * s, 14.5f * s)
                }
                drawPath(arrow, color = tint, style = stroke)
                val tray = Path().apply {
                    moveTo(6f * s, 21.5f * s)
                    lineTo(6f * s, 31f * s)
                    cubicTo(6f * s, 32.66f * s, 7.34f * s, 34f * s, 9f * s, 34f * s)
                    lineTo(31f * s, 34f * s)
                    cubicTo(32.66f * s, 34f * s, 34f * s, 32.66f * s, 34f * s, 31f * s)
                    lineTo(34f * s, 21.5f * s)
                }
                drawPath(tray, color = tint, style = stroke)
                drawLine(tint, Offset(12f * s, 28f * s), Offset(28f * s, 28f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
            }

            QuickTileKind.PAYOUT -> {
                val send = Path().apply {
                    moveTo(24f * s, 7f * s)
                    lineTo(33f * s, 7f * s)
                    lineTo(33f * s, 16f * s)
                }
                drawPath(send, color = tint, style = stroke)
                drawLine(tint, Offset(33f * s, 7f * s), Offset(24.5f * s, 15.5f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)

                val note = Path().apply {
                    moveTo(19f * s, 10f * s)
                    lineTo(8f * s, 10f * s)
                    cubicTo(6.34f * s, 10f * s, 5f * s, 11.34f * s, 5f * s, 13f * s)
                    lineTo(5f * s, 29f * s)
                    cubicTo(5f * s, 30.66f * s, 6.34f * s, 32f * s, 8f * s, 32f * s)
                    lineTo(30f * s, 32f * s)
                    cubicTo(31.66f * s, 32f * s, 33f * s, 30.66f * s, 33f * s, 29f * s)
                    lineTo(33f * s, 22f * s)
                }
                drawPath(note, color = tint, style = stroke)
                drawCircle(color = tint, radius = 4f * s, center = Offset(19f * s, 21f * s), style = stroke)
                drawCircle(color = tint, radius = 1.1f * s, center = Offset(10f * s, 21f * s))
            }
        }
    }
}

/**
 * Crisp 2px-stroke Cashbox/Vault medallion artwork matching `kpiVaultSvg` in `helpers_12f68137.txt`.
 */
@Composable
fun KpiVaultArtwork(
    isNeg: Boolean,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val ink = if (c.isSunMode) c.text else if (isNeg) c.text else c.text
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 40f
        val stroke2 = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val stroke15 = Stroke(width = 1.5f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Outer vault box: <rect x="4" y="8" width="32" height="24" rx="5"/>
        drawRoundRect(
            color = ink,
            topLeft = Offset(4f * s, 8f * s),
            size = Size(32f * s, 24f * s),
            cornerRadius = CornerRadius(5f * s, 5f * s),
            style = stroke2
        )
        // Inner door frame: <rect x="8.5" y="12.5" width="23" height="15" rx="2" stroke-width="1.5" opacity="0.65"/>
        drawRoundRect(
            color = ink.copy(alpha = 0.65f),
            topLeft = Offset(8.5f * s, 12.5f * s),
            size = Size(23f * s, 15f * s),
            cornerRadius = CornerRadius(2f * s, 2f * s),
            style = stroke15
        )
        // Dial circle & cross spokes
        drawCircle(ink, radius = 4.8f * s, center = Offset(20f * s, 20f * s), style = stroke2)
        drawLine(ink, Offset(20f * s, 15.2f * s), Offset(20f * s, 13.2f * s), strokeWidth = 1.6f * s, cap = StrokeCap.Round)
        drawLine(ink, Offset(20f * s, 26.8f * s), Offset(20f * s, 24.8f * s), strokeWidth = 1.6f * s, cap = StrokeCap.Round)
        drawLine(ink, Offset(15.2f * s, 20f * s), Offset(13.2f * s, 20f * s), strokeWidth = 1.6f * s, cap = StrokeCap.Round)
        drawLine(ink, Offset(26.8f * s, 20f * s), Offset(24.8f * s, 20f * s), strokeWidth = 1.6f * s, cap = StrokeCap.Round)
        drawCircle(ink, radius = 1.6f * s, center = Offset(20f * s, 20f * s))
        // Bottom legs & top handle
        drawLine(ink, Offset(10f * s, 32f * s), Offset(10f * s, 35f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
        drawLine(ink, Offset(30f * s, 32f * s), Offset(30f * s, 35f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
        drawLine(ink, Offset(14f * s, 5f * s), Offset(26f * s, 5f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
    }
}

/**
 * Crisp 2px-stroke Expense Voucher medallion artwork matching `kpiExpenseTagSvg` in `helpers_12f68137.txt`.
 */
@Composable
fun KpiExpenseTagArtwork(
    count: Int,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val ink = c.text
    val activeBars = count.coerceIn(1, 3)
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 40f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val slip = Path().apply {
            moveTo(9f * s, 6f * s)
            lineTo(31f * s, 6f * s)
            lineTo(31f * s, 34f * s)
            lineTo(27.3f * s, 31.4f * s)
            lineTo(23.6f * s, 34f * s)
            lineTo(20f * s, 31.4f * s)
            lineTo(16.4f * s, 34f * s)
            lineTo(12.7f * s, 31.4f * s)
            lineTo(9f * s, 34f * s)
            close()
        }
        drawPath(slip, color = ink, style = stroke)
        drawLine(ink, Offset(14f * s, 13f * s), Offset(26f * s, 13f * s), strokeWidth = 1.9f * s, cap = StrokeCap.Round)
        drawLine(
            color = ink.copy(alpha = if (activeBars >= 2) 1f else 0.4f),
            start = Offset(14f * s, 18.5f * s),
            end = Offset(22f * s, 18.5f * s),
            strokeWidth = 1.9f * s,
            cap = StrokeCap.Round
        )
        drawLine(
            color = ink.copy(alpha = if (activeBars >= 3) 0.9f else 0.35f),
            start = Offset(14f * s, 24f * s),
            end = Offset(24f * s, 24f * s),
            strokeWidth = 1.9f * s,
            cap = StrokeCap.Round
        )
    }
}


