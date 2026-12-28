package com.workshop.ledger.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.Rational
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalPrivacyMode
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarColors
import com.workshop.ledger.ui.theme.StayarMotionEasing
import java.math.BigInteger
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class DonutMode(val key: String, val label: String) {
    CATEGORIES("categories", "دسته‌بندی مخارج"),
    SHARES("shares", "درصد سهم هر نفر")
}

private data class DailyChartPoint(
    val dateIso: String,
    val shortMd: String,
    val dayNumFa: String,
    val receipts: Long,
    val outflows: Long,
    val manDays: Rational,
    val manDaysTenths: Int,
    val manDaysLabelFa: String
)

private data class DonutSliceSpec(
    val id: String,
    val name: String,
    val user: DomainUser?,
    val rawValue: Long,
    val shortValue: String,
    val exactValue: String,
    val isMonetary: Boolean,
    val legendColor: Color,
    val patternIdx: Int,
    val permille: Int,
    val percentLabel: String
)

private fun resolveAnchorIso(agg: ProjectAggregate?, rangeTo: String): String = when {
    rangeTo.isNotBlank() && JalaliCalendar.isValidGregIso(rangeTo) -> rangeTo
    agg != null && agg.attendance.any { it.voidedAt == null } -> agg.attendance.filter { it.voidedAt == null }.maxOf { it.date }
    else -> JalaliCalendar.todayGregIso()
}

private fun buildDailyChartSeries(
    agg: ProjectAggregate?,
    rangeTo: String,
    dashboardWindow: String
): List<DailyChartPoint> {
    if (agg == null) return emptyList()
    val anchor = resolveAnchorIso(agg, rangeTo)
    val seriesDays = if (dashboardWindow == "period") 5 else 6
    val ot = Rational.fromDecimalString(agg.project.overtimeFactor.ifBlank { "1" }, Rational.ONE)
    val baseHh = agg.project.baseHalfHours

    val receiptsByDate = HashMap<String, Long>()
    agg.receipts.forEach { r ->
        if (r.voidedAt == null && r.active) {
            val d = r.receivedDate.ifBlank { r.dateFrom }
            receiptsByDate[d] = (receiptsByDate[d] ?: 0L) + r.amount.coerceAtLeast(0L)
        }
    }

    val outflowsByDate = HashMap<String, Long>()
    agg.expenses.forEach { e ->
        if (e.voidedAt == null && e.active) {
            outflowsByDate[e.date] = (outflowsByDate[e.date] ?: 0L) + e.amount.coerceAtLeast(0L)
        }
    }
    agg.payouts.forEach { p ->
        val bounced = p.method == "cheque" && p.checkStatus == "bounced"
        if (p.voidedAt == null && !bounced) {
            outflowsByDate[p.date] = (outflowsByDate[p.date] ?: 0L) + p.amount.coerceAtLeast(0L)
        }
    }

    val attByDate = agg.attendance.filter { it.voidedAt == null }.groupBy { it.date }
    val ten = BigInteger.valueOf(10L)

    return (seriesDays downTo 0).map { offset ->
        val dIso = JalaliCalendar.addDaysGregIso(anchor, -offset)
        val parsed = JalaliCalendar.parseGregIso(dIso)
        val jal = parsed?.let { JalaliCalendar.d2j(it.jdn) }
        val shortMd = if (jal != null) {
            "${ExactMath.toFaDigits(jal.jm)}/${ExactMath.toFaDigits(jal.jd)}"
        } else {
            JalaliCalendar.formatJalaliDisplay(dIso)
        }
        val dayNumFa = if (jal != null) ExactMath.toFaDigits(jal.jd) else ""

        var daySum = Rational.ZERO
        attByDate[dIso].orEmpty().forEach { att ->
            val f = StayarEngine.attFraction(att.kind, att.halfHours, ot, baseHh)
            if (f != null && f.isPositive()) {
                daySum += f
            }
        }
        val tenths = ExactMath.roundJsDiv(
            daySum.num.multiply(ten),
            daySum.den.coerceAtLeast(BigInteger.ONE)
        ).toInt().coerceAtLeast(0)
        val tenthsStr = ExactMath.toFaDigits(
            String.format(java.util.Locale.US, "%.1f", tenths / 10.0)
                .replace(".0", "")
                .replace('.', '٫')
        )

        DailyChartPoint(
            dateIso = dIso,
            shortMd = shortMd,
            dayNumFa = dayNumFa,
            receipts = receiptsByDate[dIso] ?: 0L,
            outflows = outflowsByDate[dIso] ?: 0L,
            manDays = daySum,
            manDaysTenths = tenths,
            manDaysLabelFa = tenthsStr
        )
    }
}

private fun buildAnnularWedgePath(
    cx: Float,
    cy: Float,
    innerR: Float,
    outerR: Float,
    startAngle: Float,
    sweep: Float
): Path {
    val outerRect = Rect(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
    val innerRect = Rect(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
    if (sweep >= 359.5f) {
        val outerOval = Path().apply { addOval(outerRect) }
        val innerOval = Path().apply { addOval(innerRect) }
        return Path().apply { op(outerOval, innerOval, PathOperation.Difference) }
    }
    return Path().apply {
        arcTo(outerRect, startAngle, sweep, forceMoveTo = true)
        arcTo(innerRect, startAngle + sweep, -sweep, forceMoveTo = false)
        close()
    }
}

private fun DrawScope.drawHatchedRectFill(
    bounds: Rect,
    bgColor: Color,
    stripeColor: Color,
    reverseAngle: Boolean,
    stepPx: Float,
    strokePx: Float
) {
    drawRect(color = bgColor, topLeft = bounds.topLeft, size = bounds.size)
    val w = bounds.width
    val h = bounds.height
    if (w <= 0f || h <= 0f) return
    val left = bounds.left
    val top = bounds.top
    val bottom = bounds.bottom
    var offset = -h - w
    val limit = w + h
    while (offset <= limit) {
        val start = if (reverseAngle) Offset(left + offset, top) else Offset(left + offset, bottom)
        val end = if (reverseAngle) Offset(left + offset + h, bottom) else Offset(left + offset + h, top)
        drawLine(color = stripeColor, start = start, end = end, strokeWidth = strokePx)
        offset += stepPx
    }
}

private fun DrawScope.drawDonutSlicePattern(
    patternIdx: Int,
    bounds: Rect,
    c: StayarColors,
    alphaMul: Float
) {
    val w = bounds.width
    val h = bounds.height
    if (w <= 0f || h <= 0f) return
    val left = bounds.left
    val top = bounds.top
    val right = bounds.right
    val bottom = bounds.bottom
    val step = 5.5.dp.toPx()

    when (patternIdx % 5) {
        0 -> {
            drawRect(color = c.text.copy(alpha = alphaMul), topLeft = bounds.topLeft, size = bounds.size)
        }
        1 -> {
            drawRect(color = c.warnTint.copy(alpha = alphaMul), topLeft = bounds.topLeft, size = bounds.size)
            val lineCol = (if (c.isSunMode) c.text else c.brandGold).copy(alpha = alphaMul)
            val strokePx = 2.4.dp.toPx()
            var offset = -h - w
            while (offset <= w + h) {
                drawLine(
                    color = lineCol,
                    start = Offset(left + offset, bottom),
                    end = Offset(left + offset + h, top),
                    strokeWidth = strokePx
                )
                offset += step
            }
        }
        2 -> {
            drawRect(color = c.bgElev2.copy(alpha = alphaMul), topLeft = bounds.topLeft, size = bounds.size)
            val dotCol = (if (c.isSunMode) c.text else c.roleApprentice).copy(alpha = alphaMul)
            val dotStep = 6.dp.toPx()
            val dotRadius = 1.65.dp.toPx()
            var row = 0
            var y = top + dotStep * 0.4f
            while (y <= bottom) {
                val shift = if (row % 2 == 1) dotStep * 0.5f else 0f
                var x = left + dotStep * 0.35f + shift
                while (x <= right) {
                    drawCircle(color = dotCol, radius = dotRadius, center = Offset(x, y))
                    x += dotStep
                }
                y += dotStep
                row++
            }
        }
        3 -> {
            drawRect(color = c.bgElev.copy(alpha = alphaMul), topLeft = bounds.topLeft, size = bounds.size)
            val lineCol = (if (c.isSunMode) c.text else c.roleCustom).copy(alpha = alphaMul)
            val strokePx = 2.1.dp.toPx()
            var offset = -h - w
            while (offset <= w + h) {
                drawLine(
                    color = lineCol,
                    start = Offset(left + offset, top),
                    end = Offset(left + offset + h, bottom),
                    strokeWidth = strokePx
                )
                offset += step
            }
        }
        else -> {
            drawRect(color = c.bgElev.copy(alpha = alphaMul), topLeft = bounds.topLeft, size = bounds.size)
            val lineCol = (if (c.isSunMode) c.text else c.textDim).copy(alpha = alphaMul)
            val strokePx = 1.6.dp.toPx()
            var y = top + step * 0.4f
            while (y <= bottom) {
                drawLine(color = lineCol, start = Offset(left, y), end = Offset(right, y), strokeWidth = strokePx)
                y += step
            }
        }
    }
}

private fun DrawScope.drawDiagonalGoldAreaHatch(
    bounds: Rect,
    lineColor: Color,
    stepPx: Float,
    strokePx: Float
) {
    val w = bounds.width
    val h = bounds.height
    if (w <= 0f || h <= 0f) return
    var offset = -h - w
    while (offset <= w + h) {
        drawLine(
            color = lineColor,
            start = Offset(bounds.left + offset, bounds.bottom),
            end = Offset(bounds.left + offset + h, bounds.top),
            strokeWidth = strokePx
        )
        offset += stepPx
    }
}

@Composable
private fun ChartTooltipBar(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val shape = RoundedCornerShape(8.dp)
    val borderCol by animateColorAsState(
        targetValue = if (active) c.borderStrong else c.lineDraft,
        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
        label = "chart_tooltip_border"
    )
    val txtCol by animateColorAsState(
        targetValue = if (active) c.text else c.textDim,
        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
        label = "chart_tooltip_text_col"
    )
    val mod = modifier
        .fillMaxWidth()
        .heightIn(min = 32.dp)
        .clip(shape)
        .background(c.bg)
        .then(
            if (active) {
                Modifier.border(1.dp, borderCol, shape)
            } else {
                Modifier.dashedBorder(1.dp, borderCol, cornerRadius = 8.dp, dashLength = 4.dp, gapLength = 3.dp)
            }
        )
        .padding(horizontal = 10.dp, vertical = 6.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = mod
    ) {
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                if (a11y.reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                else fadeIn(tween(150, easing = StayarMotionEasing)) togetherWith fadeOut(tween(110))
            },
            label = "chart_tooltip_text"
        ) { targetTxt ->
            Text(
                text = targetTxt,
                style = NumericTextStyle.copy(
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                ),
                color = txtCol,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun FinanceCharts(
    result: StayarEngine.ComputeResult,
    isExpandedWidth: Boolean,
    agg: ProjectAggregate? = null,
    dashboardWindow: String = "period",
    onInspectCashflow: (() -> Unit)? = null,
    onDrillCashflowDay: ((String) -> Unit)? = null,
    onDrillCategory: ((String) -> Unit)? = null,
    onDrillManDays: ((String) -> Unit)? = null,
    onInspectUser: ((DomainUser) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val series = remember(agg?.attendance, agg?.expenses, agg?.payouts, agg?.receipts, agg?.project, result.range.to, dashboardWindow) {
        buildDailyChartSeries(agg, result.range.to, dashboardWindow)
    }

    if (isExpandedWidth) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CashflowDailyBarsCard(
                series = series,
                fallbackResult = result,
                onDrillDay = onDrillCashflowDay,
                onFallbackInspect = onInspectCashflow,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                ExpenseAndSharesDonutCard(
                    result = result,
                    onDrillCategory = onDrillCategory,
                    onInspectUser = onInspectUser,
                    modifier = Modifier.weight(1f)
                )
                ManDaysTrendCard(
                    series = series,
                    onDrillDay = onDrillManDays,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CashflowDailyBarsCard(
                series = series,
                fallbackResult = result,
                onDrillDay = onDrillCashflowDay,
                onFallbackInspect = onInspectCashflow,
                modifier = Modifier.fillMaxWidth()
            )
            ExpenseAndSharesDonutCard(
                result = result,
                onDrillCategory = onDrillCategory,
                onInspectUser = onInspectUser,
                modifier = Modifier.fillMaxWidth()
            )
            ManDaysTrendCard(
                series = series,
                onDrillDay = onDrillManDays,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CashflowDailyBarsCard(
    series: List<DailyChartPoint>,
    fallbackResult: StayarEngine.ComputeResult,
    onDrillDay: ((String) -> Unit)?,
    onFallbackInspect: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val privacyMode = LocalPrivacyMode.current
    val textMeasurer = rememberTextMeasurer()

    val effectiveSeries = remember(series, fallbackResult) {
        if (series.isNotEmpty()) {
            series
        } else {
            listOf(
                DailyChartPoint(
                    dateIso = fallbackResult.range.to.ifBlank { JalaliCalendar.todayGregIso() },
                    shortMd = JalaliCalendar.formatJalaliDisplay(fallbackResult.range.to),
                    dayNumFa = "",
                    receipts = fallbackResult.totalReceipts,
                    outflows = fallbackResult.totalExpensesAll + fallbackResult.totalCashPayouts,
                    manDays = Rational.ZERO,
                    manDaysTenths = 0,
                    manDaysLabelFa = "۰"
                )
            )
        }
    }

    val maxFlow = remember(effectiveSeries) {
        effectiveSeries.maxOfOrNull { maxOf(it.receipts, it.outflows) }?.coerceAtLeast(1L) ?: 1L
    }
    val maxFlowBi = remember(maxFlow) { BigInteger.valueOf(maxFlow) }

    var activeIdx by remember(effectiveSeries) { mutableStateOf<Int?>(null) }
    val growthAnim = remember { Animatable(if (a11y.reduceMotion) 1f else 0f) }
    LaunchedEffect(effectiveSeries, a11y.reduceMotion) {
        if (a11y.reduceMotion) {
            growthAnim.snapTo(1f)
        } else {
            growthAnim.snapTo(0.15f)
            growthAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = StayarMotionEasing)
            )
        }
    }

    val activePoint = activeIdx?.let { effectiveSeries.getOrNull(it) }
    val tooltipText = if (activePoint != null) {
        val inTxt = if (privacyMode) "•••" else "${ExactMath.formatMoneyFa(activePoint.receipts)} تومان"
        val outTxt = if (privacyMode) "•••" else "${ExactMath.formatMoneyFa(activePoint.outflows)} تومان"
        "${JalaliCalendar.formatJalaliDisplay(activePoint.dateIso)} — دریافتی: $inTxt · خروجی: $outTxt"
    } else {
        "برای مشاهده جزئیات، هر ستون را لمس یا بکشید"
    }

    StayarCard(modifier = modifier) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionIconBadge(
                    icon = StayarIcons.BarChart,
                    contentDescription = null,
                    tone = SectionBadgeTone.DEFAULT,
                    size = 30.dp
                )
                Text(
                    text = "جریان نقدینگی (دریافتی در برابر خروجی)",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text
                )
            }
            Text(
                text = "هاشور ↑ ورودی · ↓ خروجی",
                style = MaterialTheme.typography.labelSmall,
                color = c.textDim,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        val valueTextStyle = NumericTextStyle.copy(
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            textDirection = TextDirection.Ltr
        )
        val dateTextStyle = NumericTextStyle.copy(
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            textDirection = TextDirection.Ltr
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(158.dp)
                .pointerInput(effectiveSeries) {
                    detectTapGestures { tap ->
                        val n = effectiveSeries.size.coerceAtLeast(1)
                        val padX = 12.dp.toPx()
                        val colStep = (size.width - 2f * padX) / n.toFloat()
                        val idx = ((tap.x - padX) / colStep).toInt().coerceIn(0, n - 1)
                        activeIdx = idx
                        val target = effectiveSeries[idx]
                        if (onDrillDay != null) {
                            onDrillDay(target.dateIso)
                        } else {
                            onFallbackInspect?.invoke()
                        }
                    }
                }
                .pointerInput(effectiveSeries) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val n = effectiveSeries.size.coerceAtLeast(1)
                        val padX = 12.dp.toPx()
                        val colStep = (size.width - 2f * padX) / n.toFloat()
                        val idx = ((change.position.x - padX) / colStep).toInt().coerceIn(0, n - 1)
                        activeIdx = idx
                    }
                }
        ) {
            val n = effectiveSeries.size
            if (n == 0) return@Canvas
            val padX = 12.dp.toPx()
            val topYBound = 16.dp.toPx()
            val baselineY = size.height - 26.dp.toPx()
            val maxBarH = (baselineY - topYBound).coerceAtLeast(24f)
            val usableW = (size.width - 2f * padX).coerceAtLeast(1f)
            val colW = usableW / n.toFloat()
            val pairGap = 2.dp.toPx()
            val barW = ((colW * 0.36f)).coerceIn(10.dp.toPx(), 16.dp.toPx())
            val radiusPx = 3.dp.toPx()
            val rev = growthAnim.value

            // 3 subtle horizontal dashed gridlines
            listOf(0.28f, 0.56f, 0.80f).forEach { frac ->
                val gy = topYBound + (baselineY - topYBound) * frac
                drawLine(
                    color = c.border,
                    start = Offset(padX, gy),
                    end = Offset(size.width - padX, gy),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
                )
            }

            // Active column highlight & crosshair
            activeIdx?.let { sIdx ->
                if (sIdx in effectiveSeries.indices) {
                    val colCenter = padX + colW * (sIdx + 0.5f)
                    val hiW = (barW * 2f + pairGap + 10.dp.toPx()).coerceAtMost(colW)
                    drawRoundRect(
                        color = c.accent.copy(alpha = 0.08f),
                        topLeft = Offset(colCenter - hiW / 2f, topYBound - 6.dp.toPx()),
                        size = Size(hiW, baselineY - topYBound + 6.dp.toPx()),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    drawLine(
                        color = c.borderStrong.copy(alpha = 0.45f),
                        start = Offset(colCenter, topYBound - 4.dp.toPx()),
                        end = Offset(colCenter, baselineY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
                    )
                }
            }

            // Baseline
            drawLine(
                color = c.borderStrong,
                start = Offset(padX, baselineY),
                end = Offset(size.width - padX, baselineY),
                strokeWidth = 1.25.dp.toPx()
            )

            val stubH = 3.5.dp.toPx()
            effectiveSeries.forEachIndexed { idx, pt ->
                val colCenter = padX + colW * (idx + 0.5f)
                val leftBarX = colCenter - pairGap / 2f - barW
                val rightBarX = colCenter + pairGap / 2f

                val inPermille = if (pt.receipts <= 0L) 0 else {
                    BigInteger.valueOf(pt.receipts).multiply(BigInteger.valueOf(1000L))
                        .divide(maxFlowBi).toInt().coerceIn(0, 1000)
                }
                val outPermille = if (pt.outflows <= 0L) 0 else {
                    BigInteger.valueOf(pt.outflows).multiply(BigInteger.valueOf(1000L))
                        .divide(maxFlowBi).toInt().coerceIn(0, 1000)
                }

                val inH = if (inPermille == 0) stubH else (maxBarH * (inPermille / 1000f) * rev).coerceAtLeast(stubH)
                val outH = if (outPermille == 0) stubH else (maxBarH * (outPermille / 1000f) * rev).coerceAtLeast(stubH)

                val inRect = Rect(leftBarX, baselineY - inH, leftBarX + barW, baselineY)
                val inPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = inRect,
                            topLeft = CornerRadius(radiusPx, radiusPx),
                            topRight = CornerRadius(radiusPx, radiusPx),
                            bottomLeft = CornerRadius(if (inPermille == 0) radiusPx else 0f, if (inPermille == 0) radiusPx else 0f),
                            bottomRight = CornerRadius(if (inPermille == 0) radiusPx else 0f, if (inPermille == 0) radiusPx else 0f)
                        )
                    )
                }
                clipPath(inPath) {
                    drawHatchedRectFill(
                        bounds = inRect,
                        bgColor = c.creditTint,
                        stripeColor = c.credit,
                        reverseAngle = false,
                        stepPx = 5.5.dp.toPx(),
                        strokePx = 1.7.dp.toPx()
                    )
                }
                drawPath(
                    path = inPath,
                    color = c.credit,
                    style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
                )

                val outRect = Rect(rightBarX, baselineY - outH, rightBarX + barW, baselineY)
                val outPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = outRect,
                            topLeft = CornerRadius(radiusPx, radiusPx),
                            topRight = CornerRadius(radiusPx, radiusPx),
                            bottomLeft = CornerRadius(if (outPermille == 0) radiusPx else 0f, if (outPermille == 0) radiusPx else 0f),
                            bottomRight = CornerRadius(if (outPermille == 0) radiusPx else 0f, if (outPermille == 0) radiusPx else 0f)
                        )
                    )
                }
                clipPath(outPath) {
                    drawHatchedRectFill(
                        bounds = outRect,
                        bgColor = c.debitTint,
                        stripeColor = c.debit,
                        reverseAngle = true,
                        stepPx = 5.5.dp.toPx(),
                        strokePx = 1.7.dp.toPx()
                    )
                }
                drawPath(
                    path = outPath,
                    color = c.debit,
                    style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
                )

                val minLabelH = 22.dp.toPx()
                if (inH >= minLabelH && pt.receipts > 0L) {
                    val lbl = if (privacyMode) "•••" else formatCompactMoneyFa(pt.receipts)
                    val measured = textMeasurer.measure(lbl, style = valueTextStyle.copy(color = c.credit))
                    val tx = (leftBarX + barW / 2f - measured.size.width / 2f)
                        .coerceIn(2f, (size.width - measured.size.width - 2f).coerceAtLeast(2f))
                    val ty = (baselineY - inH - measured.size.height - 2.dp.toPx()).coerceAtLeast(0f)
                    drawText(measured, topLeft = Offset(tx, ty))
                }
                if (outH >= minLabelH && pt.outflows > 0L) {
                    val lbl = if (privacyMode) "•••" else formatCompactMoneyFa(pt.outflows)
                    val measured = textMeasurer.measure(lbl, style = valueTextStyle.copy(color = c.debit))
                    val tx = (rightBarX + barW / 2f - measured.size.width / 2f)
                        .coerceIn(2f, (size.width - measured.size.width - 2f).coerceAtLeast(2f))
                    val ty = (baselineY - outH - measured.size.height - 2.dp.toPx()).coerceAtLeast(0f)
                    drawText(measured, topLeft = Offset(tx, ty))
                }

                val dateMeasured = textMeasurer.measure(pt.shortMd, style = dateTextStyle.copy(color = c.textDim))
                val dx = (colCenter - dateMeasured.size.width / 2f)
                    .coerceIn(2f, (size.width - dateMeasured.size.width - 2f).coerceAtLeast(2f))
                drawText(dateMeasured, topLeft = Offset(dx, baselineY + 6.dp.toPx()))
            }
        }

        ChartTooltipBar(
            text = tooltipText,
            active = activePoint != null
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseAndSharesDonutCard(
    result: StayarEngine.ComputeResult,
    onDrillCategory: ((String) -> Unit)?,
    onInspectUser: ((DomainUser) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val privacyMode = LocalPrivacyMode.current

    var mode by remember { mutableStateOf(DonutMode.CATEGORIES) }
    var selectedIdx by remember(mode) { mutableStateOf<Int?>(null) }

    val donutColors = remember(c) {
        listOf(c.text, c.brandGold, c.roleApprentice, c.roleCustom, c.textDim)
    }

    val (slices, defaultCenterVal, defaultCenterSub, hintDefault, emptyText) = remember(
        mode, result, c, privacyMode
    ) {
        if (mode == DonutMode.SHARES) {
            val totalPct = result.masters.sumOf {
                (it.percent.toDecimalString(2).toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            }
            val list = result.masters.mapIndexed { idx, m ->
                val pctVal = (m.percent.toDecimalString(2).toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                val permille = if (totalPct > 0.0) ((pctVal / totalPct) * 1000.0).roundToInt().coerceIn(0, 1000) else 0
                val pctRaw = m.percent.toDecimalString(1).let { s ->
                    if (s.contains('.')) s.trimEnd('0').trimEnd('.') else s
                }
                val pctFa = "${ExactMath.toFaDigits(pctRaw.ifEmpty { "0" })}٪"
                val shareShort = if (privacyMode) "•••" else formatCompactMoneyFa(m.share)
                val shareExact = if (privacyMode) "•••" else "${ExactMath.formatMoneyFa(m.share)} تومان"
                DonutSliceSpec(
                    id = m.user.id,
                    name = m.user.name,
                    user = m.user,
                    rawValue = m.share.coerceAtLeast(0L),
                    shortValue = shareShort,
                    exactValue = shareExact,
                    isMonetary = true,
                    legendColor = donutColors[idx % donutColors.size],
                    patternIdx = idx,
                    permille = permille,
                    percentLabel = if (privacyMode) "•••" else pctFa
                )
            }
            val centerPct = when {
                privacyMode -> "•••"
                totalPct > 0.0 -> "۱۰۰٪"
                else -> "۰٪"
            }
            DonutBuildState(
                slices = list,
                centerVal = centerPct,
                centerSub = "سهم کل",
                hintDefault = "برای مشاهده جزئیات حساب هر نفر، لمس کنید",
                emptyText = "کارکردی برای محاسبه درصد سهم ثبت نشده است."
            )
        } else {
            val cats = result.categoryTotals.filter { it.amount > 0L }
            val sum = cats.sumOf { it.amount }.coerceAtLeast(1L)
            val sumBi = BigInteger.valueOf(sum)
            val list = cats.mapIndexed { idx, cat ->
                val permille = BigInteger.valueOf(cat.amount)
                    .multiply(BigInteger.valueOf(1000L))
                    .divide(sumBi)
                    .toInt()
                    .coerceIn(0, 1000)
                val pct = ((cat.amount.toDouble() / sum.toDouble()) * 100.0).roundToInt()
                val shortAmt = if (privacyMode) "•••" else formatCompactMoneyFa(cat.amount)
                val exactAmt = if (privacyMode) "•••" else "${ExactMath.formatMoneyFa(cat.amount)} تومان"
                DonutSliceSpec(
                    id = cat.categoryId ?: "__none__",
                    name = cat.name,
                    user = null,
                    rawValue = cat.amount,
                    shortValue = shortAmt,
                    exactValue = exactAmt,
                    isMonetary = true,
                    legendColor = donutColors[idx % donutColors.size],
                    patternIdx = idx,
                    permille = permille,
                    percentLabel = "${ExactMath.toFaDigits(pct)}٪"
                )
            }
            val totalExp = cats.sumOf { it.amount }
            DonutBuildState(
                slices = list,
                centerVal = if (privacyMode) "•••" else formatCompactMoneyFa(totalExp),
                centerSub = "جمع مخارج",
                hintDefault = "برای مشاهده جزئیات و فیلتر هر دسته، لمس کنید",
                emptyText = "در این بازه هزینه‌ای ثبت نشده است."
            )
        }
    }

    val sweepProgress = remember { Animatable(if (a11y.reduceMotion) 1f else 0f) }
    LaunchedEffect(mode, slices, a11y.reduceMotion) {
        if (a11y.reduceMotion) {
            sweepProgress.snapTo(1f)
        } else {
            sweepProgress.snapTo(0.08f)
            sweepProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 560, easing = StayarMotionEasing)
            )
        }
    }
    val selectedPop = remember { Animatable(0f) }
    LaunchedEffect(selectedIdx, mode, a11y.reduceMotion) {
        if (a11y.reduceMotion || selectedIdx == null) {
            selectedPop.snapTo(0f)
        } else {
            selectedPop.snapTo(0f)
            selectedPop.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    val sliceRanges = remember(slices) {
        val list = ArrayList<Pair<Float, Float>>(slices.size)
        var cursor = 0f
        slices.forEach { s ->
            val sweep = (s.permille / 1000f) * 360f
            list.add(cursor to (cursor + sweep))
            cursor += sweep
        }
        list
    }

    fun triggerSliceAction(idx: Int, slice: DonutSliceSpec) {
        selectedIdx = idx
        if (mode == DonutMode.SHARES) {
            slice.user?.let { onInspectUser?.invoke(it) }
        } else {
            onDrillCategory?.invoke(slice.name)
        }
    }

    val activeSlice = selectedIdx?.let { slices.getOrNull(it) }

    StayarCard(modifier = modifier) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionIconBadge(
                    icon = StayarIcons.PieChartPopout,
                    contentDescription = null,
                    tone = SectionBadgeTone.GOLD,
                    size = 30.dp
                )
                Text(
                    text = if (mode == DonutMode.SHARES) "درصد سهم هر نفر" else "تفکیک مخارج",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = c.bgElev2,
                border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, c.borderStrong),
                modifier = Modifier.testTag("donut_mode_dropdown")
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    DonutMode.entries.forEach { m ->
                        val isSel = mode == m
                        val bg by animateColorAsState(
                            targetValue = if (isSel) c.primaryBg else Color.Transparent,
                            animationSpec = if (a11y.reduceMotion) snap() else tween(180),
                            label = "donut_tab_bg_${m.key}"
                        )
                        val fg by animateColorAsState(
                            targetValue = if (isSel) c.primaryInk else c.textDim,
                            animationSpec = if (a11y.reduceMotion) snap() else tween(180),
                            label = "donut_tab_fg_${m.key}"
                        )
                        Surface(
                            onClick = { mode = m },
                            shape = RoundedCornerShape(7.dp),
                            color = bg,
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .testTag("donut_mode_${m.key}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = m.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = fg
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(134.dp)
            ) {
                val hasTotal = slices.any { it.permille > 0 }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(slices, hasTotal) {
                            detectTapGestures { tap ->
                                if (slices.isEmpty() || !hasTotal) return@detectTapGestures
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val dist = hypot(tap.x - cx, tap.y - cy)
                                val outerR = minOf(size.width, size.height) / 2f
                                val innerR = outerR - 36.dp.toPx()
                                if (dist < innerR) {
                                    selectedIdx = null
                                    return@detectTapGestures
                                }
                                if (dist <= outerR + 8.dp.toPx()) {
                                    var deg = Math.toDegrees(atan2((tap.y - cy).toDouble(), (tap.x - cx).toDouble())).toFloat() + 90f
                                    if (deg < 0f) deg += 360f
                                    if (deg >= 360f) deg -= 360f
                                    val hitIdx = sliceRanges.indexOfFirst { (f, t) -> deg >= f && deg <= t }
                                    if (hitIdx >= 0) {
                                        triggerSliceAction(hitIdx, slices[hitIdx])
                                    }
                                }
                            }
                        }
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val strokePx = 19.dp.toPx()
                    val midR = (size.minDimension / 2f) - strokePx / 2f - 6.dp.toPx()
                    val innerR = (midR - strokePx / 2f).coerceAtLeast(8.dp.toPx())
                    val outerR = midR + strokePx / 2f
                    val guideR = (innerR - 4.5.dp.toPx()).coerceAtLeast(4.dp.toPx())

                    drawCircle(
                        color = c.border.copy(alpha = 0.5f),
                        radius = midR,
                        center = Offset(cx, cy),
                        style = Stroke(width = strokePx)
                    )
                    drawCircle(
                        color = c.borderStrong.copy(alpha = 0.45f),
                        radius = guideR,
                        center = Offset(cx, cy),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.5.dp.toPx(), 3.dp.toPx()))
                        )
                    )

                    if (hasTotal) {
                        val prog = sweepProgress.value
                        val popPx = 4.dp.toPx() * selectedPop.value
                        var startAngle = -90f
                        slices.forEachIndexed { idx, slice ->
                            val rawSweep = (slice.permille / 1000f) * 360f * prog
                            if (rawSweep > 0.5f) {
                                val isSelSlice = selectedIdx == idx
                                val alphaVal = if (selectedIdx != null && !isSelSlice) 0.4f else 1f
                                val sliceOuterR = if (isSelSlice) outerR + popPx else outerR
                                val wedge = buildAnnularWedgePath(
                                    cx = cx,
                                    cy = cy,
                                    innerR = innerR,
                                    outerR = sliceOuterR,
                                    startAngle = startAngle,
                                    sweep = rawSweep
                                )
                                clipPath(wedge) {
                                    drawDonutSlicePattern(
                                        patternIdx = slice.patternIdx,
                                        bounds = Rect(cx - sliceOuterR, cy - sliceOuterR, cx + sliceOuterR, cy + sliceOuterR),
                                        c = c,
                                        alphaMul = alphaVal
                                    )
                                }
                                startAngle += rawSweep
                            }
                        }
                    }
                }

                AnimatedContent(
                    targetState = activeSlice,
                    transitionSpec = {
                        if (a11y.reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                        else fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                    },
                    label = "donut_center"
                ) { sel ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = sel?.shortValue ?: defaultCenterVal,
                            style = NumericTextStyle.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textDirection = TextDirection.Ltr
                            ),
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = sel?.percentLabel ?: defaultCenterSub,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = c.textDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (slices.isEmpty()) {
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textDim,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    slices.forEachIndexed { idx, slice ->
                        val isSel = selectedIdx == idx
                        val rowBg by animateColorAsState(
                            targetValue = if (isSel) c.bgElev2 else Color.Transparent,
                            animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                            label = "donut_legend_bg_$idx"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(rowBg)
                                .clickable { triggerSliceAction(idx, slice) }
                                .padding(horizontal = 6.dp, vertical = 5.dp),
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
                                        .size(9.dp)
                                        .clip(RoundedCornerShape(2.5.dp))
                                        .background(slice.legendColor)
                                )
                                Text(
                                    text = slice.name,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = c.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = slice.percentLabel,
                                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                                    color = c.textDim
                                )
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = slice.shortValue,
                                        style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                        color = c.text
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val tipText = activeSlice?.let {
            if (mode == DonutMode.SHARES) "${it.name}: ${it.percentLabel} (${it.exactValue})"
            else "${it.name}: ${it.exactValue} (${it.percentLabel})"
        } ?: hintDefault
        ChartTooltipBar(
            text = tipText,
            active = activeSlice != null
        )
    }
}

private data class DonutBuildState(
    val slices: List<DonutSliceSpec>,
    val centerVal: String,
    val centerSub: String,
    val hintDefault: String,
    val emptyText: String
)

@Composable
private fun ManDaysTrendCard(
    series: List<DailyChartPoint>,
    onDrillDay: ((String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val privacyMode = LocalPrivacyMode.current
    val textMeasurer = rememberTextMeasurer()

    val maxTenths = remember(series) {
        (series.maxOfOrNull { it.manDaysTenths } ?: 10).coerceAtLeast(10)
    }

    var activeIdx by remember(series) { mutableStateOf<Int?>(null) }
    val lineReveal = remember { Animatable(if (a11y.reduceMotion) 1f else 0f) }
    LaunchedEffect(series, a11y.reduceMotion) {
        if (a11y.reduceMotion) {
            lineReveal.snapTo(1f)
        } else {
            lineReveal.snapTo(0.05f)
            lineReveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = StayarMotionEasing)
            )
        }
    }

    val activePoint = activeIdx?.let { series.getOrNull(it) }
    val tooltipText = if (activePoint != null) {
        val valTxt = if (privacyMode) "•••" else activePoint.manDaysLabelFa
        "${JalaliCalendar.formatJalaliDisplay(activePoint.dateIso)} — $valTxt نفر-روز (برای جزئیات حضور لمس کنید)"
    } else {
        "نقاط نمودار را برای مشاهده جزئیات لمس یا بکشید"
    }

    StayarCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionIconBadge(
                icon = StayarIcons.WageChart,
                contentDescription = null,
                tone = SectionBadgeTone.DEFAULT,
                size = 30.dp
            )
            Text(
                text = "روند نفر-روز کارگاه",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                fontWeight = FontWeight.ExtraBold,
                color = c.text
            )
        }

        val valueTextStyle = NumericTextStyle.copy(
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            textDirection = TextDirection.Ltr
        )
        val dayTextStyle = NumericTextStyle.copy(
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            textDirection = TextDirection.Ltr
        )

        if (series.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
            ) {
                Text(
                    text = "داده‌ای برای رسم روند نفر-روز وجود ندارد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textDim
                )
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .pointerInput(series) {
                        detectTapGestures { tap ->
                            val n = series.size
                            if (n == 0) return@detectTapGestures
                            val padX = 24.dp.toPx()
                            val usableW = (size.width - 2f * padX).coerceAtLeast(1f)
                            val ratio = ((tap.x - padX) / usableW).coerceIn(0f, 1f)
                            val idx = (ratio * (n - 1).coerceAtLeast(1)).roundToInt().coerceIn(0, n - 1)
                            activeIdx = idx
                            onDrillDay?.invoke(series[idx].dateIso)
                        }
                    }
                    .pointerInput(series) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val n = series.size
                            if (n == 0) return@detectHorizontalDragGestures
                            val padX = 24.dp.toPx()
                            val usableW = (size.width - 2f * padX).coerceAtLeast(1f)
                            val ratio = ((change.position.x - padX) / usableW).coerceIn(0f, 1f)
                            val idx = (ratio * (n - 1).coerceAtLeast(1)).roundToInt().coerceIn(0, n - 1)
                            activeIdx = idx
                        }
                    }
            ) {
                val n = series.size
                val padX = 24.dp.toPx()
                val topY = 26.dp.toPx()
                val baseLineY = size.height - 26.dp.toPx()
                val usableW = (size.width - 2f * padX).coerceAtLeast(1f)
                val usableH = (baseLineY - topY).coerceAtLeast(24f)
                val rev = lineReveal.value

                // 2 dashed horizontal gridlines + solid baseline
                listOf(0.28f, 0.64f).forEach { frac ->
                    val gy = topY + usableH * frac
                    drawLine(
                        color = c.border,
                        start = Offset(12.dp.toPx(), gy),
                        end = Offset(size.width - 12.dp.toPx(), gy),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
                    )
                }

                drawLine(
                    color = c.borderStrong,
                    start = Offset(12.dp.toPx(), baseLineY),
                    end = Offset(size.width - 12.dp.toPx(), baseLineY),
                    strokeWidth = 1.25.dp.toPx()
                )

                val coords = series.mapIndexed { idx, pt ->
                    val x = if (n == 1) size.width / 2f else padX + (usableW * idx) / (n - 1)
                    val ratio = (pt.manDaysTenths / maxTenths.toFloat()) * rev
                    val y = baseLineY - ratio * usableH
                    Offset(x, y)
                }

                if (coords.isNotEmpty()) {
                    val areaPath = Path().apply {
                        moveTo(coords.first().x, baseLineY)
                        coords.forEach { pos -> lineTo(pos.x, pos.y) }
                        lineTo(coords.last().x, baseLineY)
                        close()
                    }
                    clipPath(areaPath) {
                        drawDiagonalGoldAreaHatch(
                            bounds = Rect(0f, 0f, size.width, baseLineY),
                            lineColor = c.brandGold.copy(alpha = if (c.isDark) 0.42f else 0.35f),
                            stepPx = 6.dp.toPx(),
                            strokePx = 1.2.dp.toPx()
                        )
                    }
                }

                val linePath = Path()
                coords.forEachIndexed { idx, pos ->
                    if (idx == 0) linePath.moveTo(pos.x, pos.y) else linePath.lineTo(pos.x, pos.y)
                }
                drawPath(
                    path = linePath,
                    color = c.text,
                    style = Stroke(
                        width = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                activeIdx?.let { sIdx ->
                    coords.getOrNull(sIdx)?.let { selPos ->
                        drawLine(
                            color = c.borderStrong.copy(alpha = 0.5f),
                            start = Offset(selPos.x, 10.dp.toPx()),
                            end = Offset(selPos.x, baseLineY),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
                        )
                    }
                }

                coords.forEachIndexed { idx, center ->
                    val pt = series[idx]
                    val isSel = activeIdx == idx
                    if (isSel) {
                        drawCircle(
                            color = c.brandGold.copy(alpha = 0.28f),
                            radius = 10.5.dp.toPx(),
                            center = center
                        )
                    }
                    val dotRadius = if (isSel) 6.5.dp.toPx() else 5.2.dp.toPx()
                    drawCircle(
                        color = c.brandGold,
                        radius = dotRadius,
                        center = center
                    )
                    drawCircle(
                        color = c.text,
                        radius = dotRadius,
                        center = center,
                        style = Stroke(width = 1.7.dp.toPx())
                    )

                    val valStr = if (privacyMode) "•••" else pt.manDaysLabelFa
                    val valMeasured = textMeasurer.measure(valStr, style = valueTextStyle.copy(color = c.text))
                    val vx = (center.x - valMeasured.size.width / 2f)
                        .coerceIn(2f, (size.width - valMeasured.size.width - 2f).coerceAtLeast(2f))
                    val vy = (center.y - dotRadius - valMeasured.size.height - 3.dp.toPx()).coerceAtLeast(0f)
                    drawText(valMeasured, topLeft = Offset(vx, vy))

                    val dayMeasured = textMeasurer.measure(pt.dayNumFa, style = dayTextStyle.copy(color = c.textDim))
                    val dx = (center.x - dayMeasured.size.width / 2f)
                        .coerceIn(2f, (size.width - dayMeasured.size.width - 2f).coerceAtLeast(2f))
                    drawText(dayMeasured, topLeft = Offset(dx, baseLineY + 6.dp.toPx()))
                }
            }
        }

        ChartTooltipBar(
            text = tooltipText,
            active = activePoint != null
        )
    }
}
