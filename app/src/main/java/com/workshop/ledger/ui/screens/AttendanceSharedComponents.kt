package com.workshop.ledger.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.workshop.ledger.ui.icons.StayarIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import com.workshop.ledger.domain.DomainAttendance
import com.workshop.ledger.ui.tour.tourTarget
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.Rational
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.KpiExpenseTagArtwork
import com.workshop.ledger.ui.components.KpiVaultArtwork
import com.workshop.ledger.ui.components.MoneyText
import com.workshop.ledger.ui.components.StayarAnimatedBar
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarCounterRoll
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.StayarPersonAvatar
import com.workshop.ledger.ui.components.StayarProgressRing
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.dashedBorder
import com.workshop.ledger.ui.components.roleStripeColor
import com.workshop.ledger.ui.components.stayarPressScale
import com.workshop.ledger.ui.theme.LocalPrivacyMode
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarGradients
import com.workshop.ledger.ui.theme.StayarMotionEasing
import java.math.BigInteger
import kotlin.math.abs
import kotlin.math.roundToInt

fun attBadgeText(att: DomainAttendance?): String {
    if (att == null) return "ثبت‌نشده"
    return when (att.kind) {
        "FULL" -> "کامل (۱)"
        "HALF" -> "نصفه (۰٫۵)"
        "ABSENT" -> "غایب (۰)"
        else -> {
            val h = Rational.of(BigInteger.valueOf(att.halfHours.toLong()), ExactMath.B2).toDecimalString(1)
            "${ExactMath.toFaDigits(h)} ساعت"
        }
    }
}

private data class KpiInfoSpec(
    val title: String,
    val liveDetail: String,
    val formulaNote: String,
    val actionLabel: String,
    val onOpenDetail: () -> Unit
)

@Composable
private fun KpiInfoIconButton(
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(a11y.minTouchTarget.coerceAtLeast(48.dp))
            .testTag(testTag)
    ) {
        Icon(
            imageVector = StayarIcons.Info,
            contentDescription = contentDescription,
            tint = c.textDim,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun TodayKpiCards(
    R: StayarEngine.ComputeResult,
    todayIso: String,
    expToday: Long = R.todayExpenses,
    onNavigate: (NavKey) -> Unit,
    rowScope: Boolean,
    cashBalance: Long = R.profit,
    cashInRatioPct: Int = 50,
    presentCount: Int? = null,
    totalActiveWorkers: Int? = null,
    unrecordedCount: Int? = null,
    todayExpCount: Int? = null,
    onOpenCashbox: (() -> Unit)? = null,
    onOpenAttendance: (() -> Unit)? = null,
    onOpenExpenses: (() -> Unit)? = null,
    onInfoDialogVisibleChanged: ((Boolean) -> Unit)? = null
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val privacyMode = LocalPrivacyMode.current
    val totalWorkers = totalActiveWorkers ?: 0
    val presentWorkers = presentCount ?: 0
    val unrecorded = unrecordedCount ?: (totalWorkers - presentWorkers).coerceAtLeast(0)
    val presentPct = if (totalWorkers > 0) ((presentWorkers * 100) / totalWorkers).coerceIn(0, 100) else 0
    val cashIsNeg = cashBalance < 0L
    val clampedRatio = if (privacyMode) 50 else cashInRatioPct.coerceIn(6, 94)
    val expCount = todayExpCount ?: 0

    var activeInfoSpec by remember { mutableStateOf<KpiInfoSpec?>(null) }

    fun openInfo(spec: KpiInfoSpec) {
        activeInfoSpec = spec
        onInfoDialogVisibleChanged?.invoke(true)
    }

    fun closeInfo() {
        activeInfoSpec = null
        onInfoDialogVisibleChanged?.invoke(false)
    }

    val cashboxAction = { onOpenCashbox?.invoke() ?: onNavigate(NavKey.DASHBOARD) }
    val attendanceAction = { onOpenAttendance?.invoke() ?: onNavigate(NavKey.ATTENDANCE) }
    val expensesAction = { onOpenExpenses?.invoke() ?: onNavigate(NavKey.EXPENSES) }

    val cashboxInfo = KpiInfoSpec(
        title = "موجودی صندوق کارگاه",
        liveDetail = if (privacyMode) {
            "حالت محرمانگی فعال است."
        } else {
            "نسبت ورودی به کل گردش نقدی: ${ExactMath.toFaDigits(cashInRatioPct.coerceIn(0, 100))}٪"
        },
        formulaNote = "مانده صندوق تا امروز = (دریافتی از کارفرما + تسویه نقدی مانده منفی) منهای (مخارج مشترک، پرداختی‌ها، مساعده و کمک‌هزینه). برای دیدن ریز اقلام، روی جزئیات بزنید.",
        actionLabel = "مشاهده جزئیات",
        onOpenDetail = cashboxAction
    )
    val attendanceInfo = KpiInfoSpec(
        title = "حاضرین امروز",
        liveDetail = if (unrecorded > 0) {
            "${ExactMath.toFaDigits(unrecorded)} نفر هنوز ثبت نشده‌اند (${ExactMath.toFaDigits(presentPct)}٪ حاضر)."
        } else if (totalWorkers > 0) {
            "حضور همه ${ExactMath.toFaDigits(totalWorkers)} پرسنل فعال ثبت شده است (${ExactMath.toFaDigits(presentPct)}٪ حاضر)."
        } else {
            "هنوز پرسنل فعالی در کارگاه تعریف نشده است."
        },
        formulaNote = "تعداد افرادی که در تاریخ انتخاب‌شده وضعیت حاضر یا اضافه‌کاری دارند، نسبت به کل پرسنل فعال کارگاه محاسبه می‌شود.",
        actionLabel = "مدیریت حضور",
        onOpenDetail = attendanceAction
    )
    val expensesInfo = KpiInfoSpec(
        title = "خرج‌های امروز",
        liveDetail = if (expCount > 0) {
            "${ExactMath.toFaDigits(expCount)} ردیف هزینه در امروز ثبت شده است."
        } else {
            "تا این لحظه خرجی برای امروز ثبت نشده است."
        },
        formulaNote = "جمع تمام هزینه‌های فعال و باطل‌نشده در تاریخ انتخاب‌شده (شامل مصالح، ابزار، حمل‌ونقل و سایر مخارج کارگاه).",
        actionLabel = "مشاهده خرج‌ها",
        onOpenDetail = expensesAction
    )

    @Composable
    fun CashboxKpiCard(cardModifier: Modifier) {
        StayarCard(
            onClick = cashboxAction,
            borderColor = c.border,
            lipColor = c.borderStrong,
            startStripeColor = if (cashIsNeg) c.debitAccent else c.creditBorder,
            showBlueprintCorner = true,
            cornerVariant = HeroCornerVariant.WALLET,
            showBlueprintRuler = false,
            modifier = cardModifier.testTag("today_kpi_cashbox")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = c.bgElev2,
                        border = BorderStroke(if (c.isSunMode) 1.5.dp else 1.dp, c.border),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = StayarIcons.Vault,
                                contentDescription = null,
                                tint = c.text,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "موجودی صندوق کارگاه",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = c.textDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                KpiInfoIconButton(
                    contentDescription = "راهنمای موجودی صندوق کارگاه",
                    testTag = "today_kpi_cashbox_info",
                    onClick = { openInfo(cashboxInfo) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MoneyText(
                        amount = abs(cashBalance),
                        prefixText = if (cashIsNeg) "↓" else "↑",
                        signed = false,
                        colorOverride = if (cashIsNeg) c.debit else c.credit,
                        compact = cashBalance >= 10_000_000L || cashBalance <= -10_000_000L,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    StayarAnimatedBar(
                        fraction = clampedRatio / 100f,
                        fillColor = if (c.isSunMode) c.text else c.creditBorder,
                        trackColor = c.debitTint,
                        height = 6.dp,
                        border = BorderStroke(0.8.dp, c.border)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = c.bgElev2,
                    border = BorderStroke(if (c.isSunMode) 1.5.dp else 1.dp, c.border),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        KpiVaultArtwork(isNeg = cashIsNeg, size = 36.dp)
                    }
                }
            }
        }
    }

    @Composable
    fun AttendanceKpiCard(cardModifier: Modifier, showInlineRing: Boolean) {
        StayarCard(
            onClick = attendanceAction,
            borderColor = c.border,
            lipColor = c.borderStrong,
            modifier = cardModifier.testTag("today_kpi_attendance")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "حاضرین امروز",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = c.textDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    KpiInfoIconButton(
                        contentDescription = "راهنمای حاضرین امروز",
                        testTag = "today_kpi_attendance_info",
                        onClick = { openInfo(attendanceInfo) }
                    )
                }
                if (showInlineRing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StayarCounterRoll(value = presentWorkers) { presVal ->
                            Text(
                                text = "${ExactMath.toFaDigits(presVal)} از ${ExactMath.toFaDigits(totalWorkers)}",
                                style = NumericTextStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold),
                                color = c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StayarProgressRing(
                            progress = presentPct / 100f,
                            size = 44.dp,
                            strokeWidth = 4.dp,
                            dashedInner = true,
                            centerLabel = "${ExactMath.toFaDigits(presentPct)}٪"
                        )
                    }
                } else {
                    StayarCounterRoll(value = presentWorkers) { presVal ->
                        Text(
                            text = "${ExactMath.toFaDigits(presVal)} از ${ExactMath.toFaDigits(totalWorkers)}",
                            style = NumericTextStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold),
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StayarAnimatedBar(
                        fraction = presentPct / 100f,
                        fillColor = if (c.isSunMode) c.text else c.creditBorder,
                        trackColor = c.bgElev2,
                        height = 5.dp,
                        border = BorderStroke(0.8.dp, c.border)
                    )
                }
            }
        }
    }

    @Composable
    fun ExpensesKpiCard(cardModifier: Modifier, showArtwork: Boolean) {
        StayarCard(
            onClick = expensesAction,
            borderColor = c.border,
            lipColor = c.borderStrong,
            modifier = cardModifier.testTag("today_kpi_expenses")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "خرج‌های امروز",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = c.textDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    KpiInfoIconButton(
                        contentDescription = "راهنمای خرج‌های امروز",
                        testTag = "today_kpi_expenses_info",
                        onClick = { openInfo(expensesInfo) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        MoneyText(
                            amount = expToday,
                            signed = false,
                            colored = expToday > 0L,
                            compact = expToday >= 10_000_000L,
                            wrapUnitBelow = expToday > 0L,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    if (showArtwork) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.bgElev2,
                            border = BorderStroke(if (c.isSunMode) 1.5.dp else 1.dp, c.border),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                KpiExpenseTagArtwork(count = expCount, size = 32.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val horizontalCardPadding = a11y.cardPadding * 2f
        val secondaryCardInnerWidth = if (rowScope) {
            (maxWidth - 24.dp) / 3f - horizontalCardPadding
        } else {
            (maxWidth - 8.dp) / 2f - horizontalCardPadding
        }
        val showInlineVisual = secondaryCardInnerWidth >= 190.dp

        if (rowScope) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CashboxKpiCard(Modifier.weight(1f).fillMaxHeight())
                AttendanceKpiCard(Modifier.weight(1f).fillMaxHeight(), showInlineRing = showInlineVisual)
                ExpensesKpiCard(Modifier.weight(1f).fillMaxHeight(), showArtwork = showInlineVisual)
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CashboxKpiCard(Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AttendanceKpiCard(Modifier.weight(1f).fillMaxHeight(), showInlineRing = showInlineVisual)
                    ExpensesKpiCard(Modifier.weight(1f).fillMaxHeight(), showArtwork = showInlineVisual)
                }
            }
        }
    }

    activeInfoSpec?.let { spec ->
        AlertDialog(
            onDismissRequest = ::closeInfo,
            containerColor = c.bgElev,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.testTag("kpi_info_dialog"),
            title = {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = c.bgElev2,
                        border = BorderStroke(if (c.isSunMode) 1.5.dp else 1.dp, c.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = spec.liveDetail,
                            style = NumericTextStyle.copy(fontSize = 13.5.sp, lineHeight = 20.sp),
                            fontWeight = FontWeight.Bold,
                            color = c.text,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                    Text(
                        text = spec.formulaNote,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 21.sp),
                        color = c.textDim
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        closeInfo()
                        spec.onOpenDetail()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    modifier = Modifier.heightIn(min = a11y.minTouchTarget.coerceAtLeast(48.dp))
                ) {
                    Text(spec.actionLabel, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = ::closeInfo,
                    modifier = Modifier.heightIn(min = a11y.minTouchTarget.coerceAtLeast(48.dp))
                ) {
                    Text("بستن", fontWeight = FontWeight.SemiBold, color = c.textDim)
                }
            }
        )
    }
}

@Composable
fun InlineHourlyAttendancePanel(
    initialHalfHours: Int,
    initialNote: String,
    overtimeFactor: Rational,
    absentPenalty: Rational,
    baseHalfHours: Int = DomainConstants.DEFAULT_BASE_HALF_HOURS,
    useDraftMode: Boolean = false,
    onSave: (halfHours: Int, note: String) -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val safeBase = baseHalfHours.coerceIn(
        DomainConstants.ParamBounds.MIN_BASE_HALF_HOURS,
        DomainConstants.ParamBounds.MAX_BASE_HALF_HOURS
    )
    var hh by remember(initialHalfHours) { mutableIntStateOf(initialHalfHours.coerceIn(0, 48)) }
    val noteText = remember(initialNote) { initialNote }
    var isDragging by remember { mutableStateOf(false) }

    val hoursRat = remember(hh) { Rational.of(BigInteger.valueOf(hh.toLong()), ExactMath.B2) }
    val kindForHh = if (hh == 0) "ABSENT" else "HOURS"
    val dayEq = remember(hh, overtimeFactor, absentPenalty, safeBase) {
        StayarEngine.dayFraction(kindForHh, hh, overtimeFactor, absentPenalty, safeBase) ?: Rational.ZERO
    }

    val halfMilestone = (safeBase / 2).coerceAtLeast(1)
    val otJumpMilestone = (safeBase + 4).coerceAtMost(48)
    val baseHoursStr = remember(safeBase) {
        Rational.of(BigInteger.valueOf(safeBase.toLong()), ExactMath.B2).toDecimalString(1)
    }
    val halfHoursStr = remember(halfMilestone) {
        Rational.of(BigInteger.valueOf(halfMilestone.toLong()), ExactMath.B2).toDecimalString(1)
    }
    val otJumpHoursStr = remember(otJumpMilestone) {
        Rational.of(BigInteger.valueOf(otJumpMilestone.toLong()), ExactMath.B2).toDecimalString(1)
    }

    val pillBg by animateColorAsState(
        targetValue = if (hh == 0) c.danger else c.primaryBg,
        animationSpec = if (a11y.reduceMotion) snap() else tween(180, easing = StayarMotionEasing),
        label = "hourly_pill_bg"
    )
    val pillFg = if (hh == 0 && !c.isSunMode) Color.White else c.primaryInk
    val thumbProgress by animateFloatAsState(
        targetValue = (hh / 48f).coerceIn(0f, 1f),
        animationSpec = if (a11y.reduceMotion || isDragging) snap() else spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessHigh
        ),
        label = "hourly_thumb_progress"
    )

    val bubbleText = buildString {
        append(ExactMath.toFaDigits(hoursRat.toDecimalString(1)))
        append(" ساعت")
        if (hh > safeBase) {
            append(" (اضافه‌کاری)")
        } else if (hh == 0) {
            append(" (غایب)")
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Row 1 (`.slider-head`): Dark hours bubble on Start (Right), -0.5 / +0.5 steppers on End (Left)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = pillBg,
                modifier = Modifier.heightIn(min = 40.dp)
            ) {
                AnimatedContent(
                    targetState = bubbleText,
                    transitionSpec = {
                        if (a11y.reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                        else fadeIn(tween(120)) togetherWith fadeOut(tween(90))
                    },
                    label = "hourly_value_text"
                ) { lbl ->
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = StayarIcons.AccessTime,
                            contentDescription = null,
                            tint = pillFg,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = lbl,
                            style = NumericTextStyle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                            color = pillFg,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val stepperLip = if (c.isSunMode) 0.dp else 2.dp
                val minusInteraction = remember { MutableInteractionSource() }
                val minusPressed by minusInteraction.collectIsPressedAsState()
                val minusShift by animateDpAsState(
                    targetValue = if (minusPressed && !c.isSunMode) stepperLip else 0.dp,
                    animationSpec = if (a11y.reduceMotion) snap() else tween(90, easing = StayarMotionEasing),
                    label = "minus_press"
                )
                Box(
                    modifier = Modifier
                        .padding(bottom = stepperLip)
                        .size(width = 52.dp, height = 46.dp)
                ) {
                    if (!c.isSunMode) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .offset(y = stepperLip)
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.keyLip)
                        )
                    }
                    Surface(
                        onClick = { hh = (hh - 1).coerceAtLeast(0) },
                        interactionSource = minusInteraction,
                        shape = RoundedCornerShape(10.dp),
                        color = c.keyBg,
                        border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, c.borderStrong),
                        modifier = Modifier
                            .size(width = 52.dp, height = 46.dp)
                            .offset(y = minusShift)
                            .testTag("hourly_step_minus")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "−۰٫۵",
                                style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                color = c.text,
                                maxLines = 1
                            )
                        }
                    }
                }

                val plusInteraction = remember { MutableInteractionSource() }
                val plusPressed by plusInteraction.collectIsPressedAsState()
                val plusShift by animateDpAsState(
                    targetValue = if (plusPressed && !c.isSunMode) stepperLip else 0.dp,
                    animationSpec = if (a11y.reduceMotion) snap() else tween(90, easing = StayarMotionEasing),
                    label = "plus_press"
                )
                Box(
                    modifier = Modifier
                        .padding(bottom = stepperLip)
                        .size(width = 52.dp, height = 46.dp)
                ) {
                    if (!c.isSunMode) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .offset(y = stepperLip)
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.keyLip)
                        )
                    }
                    Surface(
                        onClick = { hh = (hh + 1).coerceAtMost(48) },
                        interactionSource = plusInteraction,
                        shape = RoundedCornerShape(10.dp),
                        color = c.keyBg,
                        border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, c.borderStrong),
                        modifier = Modifier
                            .size(width = 52.dp, height = 46.dp)
                            .offset(y = plusShift)
                            .testTag("hourly_step_plus")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "+۰٫۵",
                                style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                color = c.text,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Row 2 (`.slider-track-wrap`): 16dp normal/hatched-OT track + 48dp bullseye ring thumb
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            val trackWidthPx = with(density) { maxWidth.toPx() }
            val padPx = with(density) { 25.dp.toPx() }

            fun xToHalfHours(xPx: Float): Int {
                val usable = (trackWidthPx - 2f * padPx).coerceAtLeast(1f)
                val frac = if (isRtl) {
                    (trackWidthPx - padPx - xPx) / usable
                } else {
                    (xPx - padPx) / usable
                }
                return (frac.coerceIn(0f, 1f) * 48f).roundToInt().coerceIn(0, 48)
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("hourly_picker_slider")
                    .pointerInput(isRtl, trackWidthPx) {
                        detectTapGestures { offset ->
                            hh = xToHalfHours(offset.x)
                        }
                    }
                    .pointerInput(isRtl, trackWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isDragging = true
                                hh = xToHalfHours(offset.x)
                            },
                            onDragEnd = { isDragging = false },
                            onDragCancel = { isDragging = false },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                hh = xToHalfHours(change.position.x)
                            }
                        )
                    }
            ) {
                val usable = (size.width - 2f * padPx).coerceAtLeast(1f)
                val cy = size.height / 2f
                val trackH = 16.dp.toPx()
                val trackTop = cy - trackH / 2f
                val trackLeft = 0f
                val trackW = size.width
                val trackCorner = CornerRadius(trackH / 2f, trackH / 2f)
                val thumbX = if (isRtl) {
                    (size.width - padPx) - thumbProgress * usable
                } else {
                    padPx + thumbProgress * usable
                }
                val baseFrac = (safeBase / 48f).coerceIn(0f, 1f)
                val baseBoundaryX = if (isRtl) {
                    (size.width - padPx) - baseFrac * usable
                } else {
                    padPx + baseFrac * usable
                }

                // Normal track background (`--surface`)
                drawRoundRect(
                    color = c.bgElev,
                    topLeft = Offset(trackLeft, trackTop),
                    size = Size(trackW, trackH),
                    cornerRadius = trackCorner
                )

                // Hatched overtime zone (`--ot-hatch`)
                val otLeft = if (isRtl) trackLeft else baseBoundaryX
                val otRight = if (isRtl) baseBoundaryX else trackLeft + trackW
                if (otRight > otLeft) {
                    val clipPath = androidx.compose.ui.graphics.Path().apply {
                        addRoundRect(
                            androidx.compose.ui.geometry.RoundRect(
                                left = trackLeft,
                                top = trackTop,
                                right = trackLeft + trackW,
                                bottom = trackTop + trackH,
                                cornerRadius = trackCorner
                            )
                        )
                    }
                    clipRect(
                        left = otLeft,
                        top = trackTop,
                        right = otRight,
                        bottom = trackTop + trackH
                    ) {
                        clipPath(clipPath) {
                            drawRect(
                                color = if (c.isDark) Color(0xFF78350F).copy(alpha = 0.28f)
                                else if (c.isSunMode) c.bgElev
                                else Color(0xFFFEF3C7).copy(alpha = 0.60f),
                                topLeft = Offset(otLeft, trackTop),
                                size = Size(otRight - otLeft, trackH)
                            )
                            val hatchStep = 9.dp.toPx()
                            val hatchStroke = 3.5.dp.toPx()
                            val hatchColor = if (c.isDark) Color(0xFFFBBF24).copy(alpha = 0.24f)
                            else if (c.isSunMode) c.borderStrong.copy(alpha = 0.35f)
                            else Color(0xFFB45309).copy(alpha = 0.16f)
                            var hx = otLeft - trackH
                            while (hx < otRight + trackH) {
                                drawLine(
                                    color = hatchColor,
                                    start = Offset(hx, trackTop),
                                    end = Offset(hx + trackH, trackTop + trackH),
                                    strokeWidth = hatchStroke
                                )
                                hx += hatchStep
                            }
                        }
                    }
                    drawLine(
                        color = c.warnBorder.copy(alpha = 0.65f),
                        start = Offset(baseBoundaryX, trackTop),
                        end = Offset(baseBoundaryX, trackTop + trackH),
                        strokeWidth = 2.dp.toPx()
                    )
                }

                // Track border (`1px solid var(--border-strong)`)
                drawRoundRect(
                    color = c.borderStrong,
                    topLeft = Offset(trackLeft, trackTop),
                    size = Size(trackW, trackH),
                    cornerRadius = trackCorner,
                    style = Stroke(width = if (c.isSunMode) 2.dp.toPx() else 1.dp.toPx())
                )

                // Large Bullseye Ring Thumb matching Chrome `--hours-range::-webkit-slider-thumb`
                val thumbR = if (isDragging) 25.dp.toPx() else 23.dp.toPx()
                if (!c.isSunMode) {
                    drawCircle(
                        color = c.primaryLip.copy(alpha = 0.22f),
                        radius = thumbR,
                        center = Offset(thumbX, cy + 2.dp.toPx())
                    )
                }
                drawCircle(
                    color = c.primaryBg,
                    radius = thumbR,
                    center = Offset(thumbX, cy)
                )
                drawCircle(
                    color = c.bgElev,
                    radius = thumbR - 2.dp.toPx(),
                    center = Offset(thumbX, cy)
                )
                drawCircle(
                    color = c.primaryBg,
                    radius = thumbR - 4.5.dp.toPx(),
                    center = Offset(thumbX, cy)
                )
                drawCircle(
                    color = c.bgElev,
                    radius = 9.dp.toPx(),
                    center = Offset(thumbX, cy)
                )
            }
        }

        // Row 3 (`.slider-ticks`): 4 quick preset chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                Triple(0, "۰ غایب", "hourly_milestone_absent"),
                Triple(halfMilestone, "${ExactMath.toFaDigits(halfHoursStr)} نیم‌روز", "hourly_milestone_half"),
                Triple(safeBase, "${ExactMath.toFaDigits(baseHoursStr)} روز کامل", "hourly_milestone_full"),
                Triple(otJumpMilestone, "${ExactMath.toFaDigits(otJumpHoursStr)} اضافه‌کاری", "hourly_milestone_overtime")
            ).forEach { (targetHh, label, tag) ->
                val isSelected = hh == targetHh
                Surface(
                    onClick = { hh = targetHh },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) c.bgElev2 else c.bgElev,
                    border = BorderStroke(
                        if (isSelected || c.isSunMode) 1.5.dp else 1.dp,
                        if (isSelected) c.primaryBg else c.borderStrong
                    ),
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .testTag(tag)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = label,
                            style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = c.text,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Row 4 (`.slider-footer`): Day equivalent + primary commit button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "معادل ${ExactMath.toFaDigits(dayEq.toDecimalString(2))} روز کاری",
                style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                color = c.textDim
            )
            Surface(
                onClick = { onSave(hh, noteText.trim()) },
                shape = RoundedCornerShape(10.dp),
                color = pillBg,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .testTag("hourly_picker_save")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = StayarIcons.Check,
                        contentDescription = null,
                        tint = pillFg,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (useDraftMode) "ثبت در پیش‌نویس" else "ثبت ساعت",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        fontWeight = FontWeight.Bold,
                        color = pillFg
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StayarAttendancePersonCard(
    user: DomainUser,
    cur: DomainAttendance?,
    effectiveDailyWage: Long,
    baseHalfHours: Int,
    baseHoursStr: String,
    halfHoursStr: String,
    absentPenaltyStr: String,
    overtimeRat: Rational,
    absentPenRat: Rational,
    isHourlyExpanded: Boolean,
    isCelebrating: Boolean = false,
    isDraft: Boolean = false,
    useDraftMode: Boolean = false,
    quickBtnMinHeight: Dp = 48.dp,
    cardTestTag: String? = null,
    presentBtnTestTag: String? = null,
    absentBtnTestTag: String? = null,
    customBtnTestTag: String? = null,
    personNameTourKey: String? = null,
    absentCustomTourKey: String? = null,
    onToggleHourly: (Boolean) -> Unit,
    onSelectPresent: () -> Unit,
    onSelectAbsent: () -> Unit,
    onSaveHourly: (halfHours: Int, note: String) -> Unit,
    onInspectUser: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val privacyMode = LocalPrivacyMode.current
    val roleColor = roleStripeColor(user.type, c.isSunMode, c.text)
    val roleLabel = when (user.type) {
        "master" -> "اوستا"
        "apprentice" -> "شاگرد"
        else -> "سایر"
    }
    val roleIcon = when (user.type) {
        "master" -> StayarIcons.Helmet
        "apprentice" -> StayarIcons.Wrench
        else -> StayarIcons.BadgeCustom
    }

    val scale by animateFloatAsState(
        targetValue = if (isCelebrating) 1.03f else 1f,
        animationSpec = tween(durationMillis = if (a11y.reduceMotion) 0 else 360, easing = StayarMotionEasing),
        label = "att_card_celebrate_scale"
    )
    val isUnrecorded = cur == null
    val isAbsent = cur?.kind == "ABSENT"
    val isOvertime = cur?.kind == "HOURS" && cur.halfHours > baseHalfHours
    val isPresentSeg = cur != null && (cur.kind == "FULL" || (cur.kind == "HOURS" && cur.halfHours == baseHalfHours))
    val isAbsentSeg = cur != null && cur.kind == "ABSENT"
    val isCustomSeg = isHourlyExpanded || (cur != null && (cur.kind == "HALF" || (cur.kind == "HOURS" && cur.halfHours != baseHalfHours)))

    val cardBorderColor by animateColorAsState(
        targetValue = when {
            isCelebrating -> c.brandGold
            isHourlyExpanded -> c.focusRing
            isDraft -> c.warnBorder
            isUnrecorded -> c.lineDraft
            else -> c.lineSaved
        },
        animationSpec = if (a11y.reduceMotion) snap() else tween(220, easing = StayarMotionEasing),
        label = "att_card_border"
    )

    StayarSubCard(
        borderColor = cardBorderColor,
        isDashed = (isUnrecorded || isDraft) && !isHourlyExpanded,
        startStripeColor = roleColor,
        shapeRadius = 16.dp,
        innerPadding = PaddingValues(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalSpacing = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = if (a11y.reduceMotion) snap() else spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .graphicsLayer(scaleX = scale, scaleY = scale)
            .then(if (cardTestTag != null) Modifier.testTag(cardTestTag) else Modifier)
    ) {
        // Top row: Person chip (avatar + name + role pill + daily wage) & Status tag
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .then(if (personNameTourKey != null) Modifier.tourTarget(personNameTourKey) else Modifier)
                    .clickable(onClick = onInspectUser)
                    .padding(vertical = 2.dp)
            ) {
                StayarPersonAvatar(
                    name = user.name,
                    userType = user.type,
                    size = 44.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = user.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.Bold,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = c.bgElev2,
                            border = BorderStroke(1.dp, roleColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = roleIcon,
                                    contentDescription = null,
                                    tint = roleColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = roleLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = c.text,
                                    maxLines = 1
                                )
                            }
                        }
                        if (user.type != "master" && effectiveDailyWage > 0L) {
                            val wageStr = if (privacyMode) {
                                "••• ت/روز"
                            } else {
                                "${ExactMath.formatMoneyFa(effectiveDailyWage)} ت/روز"
                            }
                            Text(
                                text = wageStr,
                                style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                color = c.textDim,
                                maxLines = 1
                            )
                        }
                        if (isDraft) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Transparent,
                                modifier = Modifier.dashedBorder(1.dp, c.warnBorder, 999.dp, dashLength = 4.dp, gapLength = 3.dp)
                            ) {
                                Text(
                                    text = "پیش‌نویس",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = c.warn,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val badgeBg by animateColorAsState(
                    targetValue = when {
                        isUnrecorded -> Color.Transparent
                        c.isSunMode -> c.primaryBg
                        isAbsent -> c.debitTint
                        isOvertime -> c.warnTint
                        else -> c.creditTint
                    },
                    animationSpec = if (a11y.reduceMotion) snap() else tween(200, easing = StayarMotionEasing),
                    label = "att_status_tag_bg"
                )
                val badgeFg = when {
                    isUnrecorded -> c.textDim
                    c.isSunMode -> c.primaryInk
                    isAbsent -> c.debit
                    isOvertime -> c.warn
                    else -> c.credit
                }
                val badgeBorderColor = when {
                    isUnrecorded -> c.lineDraft
                    c.isSunMode -> c.borderStrong
                    isAbsent -> c.debitAccent
                    isOvertime -> c.warnBorder
                    else -> c.creditBorder
                }
                val badgeIcon = when {
                    isUnrecorded -> StayarIcons.AccessTime
                    isAbsent -> StayarIcons.Close
                    isOvertime -> StayarIcons.TrendUp
                    else -> StayarIcons.CheckCircle
                }
                val badgeLabel = when {
                    isUnrecorded -> "ثبت‌نشده"
                    cur?.kind == "ABSENT" -> "غایب"
                    cur?.kind == "FULL" -> "${ExactMath.toFaDigits(baseHoursStr)} ساعت"
                    cur?.kind == "HALF" -> "${ExactMath.toFaDigits(halfHoursStr)} ساعت"
                    else -> {
                        val hh = cur?.halfHours ?: baseHalfHours
                        val hStr = Rational.of(BigInteger.valueOf(hh.toLong()), ExactMath.B2).toDecimalString(1)
                        "${ExactMath.toFaDigits(hStr)} ساعت"
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBg,
                    border = if (isUnrecorded) null else BorderStroke(1.dp, badgeBorderColor),
                    modifier = Modifier
                        .then(
                            if (isUnrecorded) {
                                Modifier.dashedBorder(1.dp, badgeBorderColor, 999.dp, dashLength = 4.dp, gapLength = 3.dp)
                            } else {
                                Modifier
                            }
                        )
                        .then(
                            if (!isHourlyExpanded && cur?.kind == "HOURS") {
                                Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onToggleHourly(true) }
                            } else {
                                Modifier
                            }
                        )
                ) {
                    AnimatedContent(
                        targetState = Triple(badgeIcon, badgeLabel, badgeFg),
                        transitionSpec = {
                            StayarMotion.popEnter(a11y.reduceMotion) togetherWith StayarMotion.popExit(a11y.reduceMotion)
                        },
                        label = "att_status_badge_content"
                    ) { (animIcon, animLabel, animFg) ->
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = animIcon,
                                contentDescription = null,
                                tint = animFg,
                                modifier = Modifier.size(13.5.dp)
                            )
                            Text(
                                text = animLabel,
                                style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                color = animFg,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 3-Segment Unified Control Bar (`.seg-3` from app.css)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (c.isSunMode) c.bgElev else c.bgElev2,
            border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, if (c.isSunMode) c.text else c.borderStrong),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp)
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SegOptionButton(
                    label = "حاضر",
                    subtitle = "(${ExactMath.toFaDigits(baseHoursStr)} ساعت)",
                    icon = StayarIcons.CheckCircle,
                    selected = isPresentSeg,
                    selectedBg = if (c.isSunMode) c.primaryBg else c.creditTint,
                    selectedFg = if (c.isSunMode) c.primaryInk else c.credit,
                    selectedBorder = if (c.isSunMode) c.borderStrong else c.creditBorder,
                    minHeight = quickBtnMinHeight,
                    testTag = presentBtnTestTag,
                    onClick = onSelectPresent,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    modifier = Modifier
                        .weight(2f)
                        .then(if (absentCustomTourKey != null) Modifier.tourTarget(absentCustomTourKey) else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SegOptionButton(
                        label = "غایب",
                        subtitle = "(۰ ساعت)",
                        icon = StayarIcons.Close,
                        selected = isAbsentSeg,
                        selectedBg = if (c.isSunMode) c.primaryBg else c.debitTint,
                        selectedFg = if (c.isSunMode) c.primaryInk else c.debit,
                        selectedBorder = if (c.isSunMode) c.borderStrong else c.debitAccent,
                        minHeight = quickBtnMinHeight,
                        testTag = absentBtnTestTag,
                        onClick = onSelectAbsent,
                        modifier = Modifier.weight(1f)
                    )
                    SegOptionButton(
                        label = "ساعت دلخواه",
                        subtitle = "اضافه‌کاری",
                        icon = StayarIcons.AccessTime,
                        selected = isCustomSeg,
                        selectedBg = if (c.isSunMode) c.primaryBg else c.warnTint,
                        selectedFg = if (c.isSunMode) c.primaryInk else c.warn,
                        selectedBorder = if (c.isSunMode) c.borderStrong else c.warnBorder,
                        minHeight = quickBtnMinHeight,
                        testTag = customBtnTestTag,
                        onClick = { onToggleHourly(!isHourlyExpanded) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isHourlyExpanded,
            enter = if (a11y.reduceMotion) EnterTransition.None else (
                fadeIn(tween(200, easing = StayarMotionEasing)) +
                    expandVertically(spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow))
                ),
            exit = if (a11y.reduceMotion) ExitTransition.None else (
                fadeOut(tween(150)) + shrinkVertically(tween(180, easing = StayarMotionEasing))
                )
        ) {
            val initHh = when (cur?.kind) {
                "HOURS" -> cur.halfHours
                "HALF" -> (baseHalfHours / 2).coerceAtLeast(1)
                "ABSENT" -> 0
                else -> baseHalfHours
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = c.bg,
                border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, c.borderStrong),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(12.dp)) {
                    InlineHourlyAttendancePanel(
                        initialHalfHours = initHh,
                        initialNote = cur?.note.orEmpty(),
                        overtimeFactor = overtimeRat,
                        absentPenalty = absentPenRat,
                        baseHalfHours = baseHalfHours,
                        useDraftMode = useDraftMode,
                        onSave = onSaveHourly
                    )
                }
            }
        }
    }
}

@Composable
private fun SegOptionButton(
    label: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    selectedBg: Color,
    selectedFg: Color,
    selectedBorder: Color,
    minHeight: Dp,
    testTag: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val bgColor by animateColorAsState(
        targetValue = if (selected) selectedBg else Color.Transparent,
        animationSpec = if (a11y.reduceMotion) snap() else tween(180, easing = StayarMotionEasing),
        label = "seg_btn_bg_$label"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) selectedFg else c.text,
        animationSpec = if (a11y.reduceMotion) snap() else tween(180, easing = StayarMotionEasing),
        label = "seg_btn_fg_$label"
    )
    val borderStroke = if (selected) {
        BorderStroke(if (c.isSunMode) 2.dp else 1.dp, selectedBorder)
    } else {
        null
    }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = borderStroke,
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = minHeight)
            .stayarPressScale(pressed = isPressed, scaleDown = 0.955f)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = fgColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = subtitle,
                style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                color = fgColor.copy(alpha = 0.9f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


