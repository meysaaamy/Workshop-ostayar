package com.workshop.ledger.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.workshop.ledger.ui.icons.StayarIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainPayout
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.Rational
import com.workshop.ledger.domain.StayarDerived
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarGradients
import java.math.BigInteger

fun roleStripeColor(userType: String, isSunMode: Boolean, fallbackText: Color): Color {
    if (isSunMode) return fallbackText
    return when (userType) {
        "master" -> Color(0xFFD97706)
        "apprentice" -> Color(0xFF0D9488)
        else -> Color(0xFF7C3AED)
    }
}

fun stayarPersonInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val first = parts.getOrNull(0)?.firstOrNull()?.toString().orEmpty()
    val second = parts.getOrNull(1)?.firstOrNull()?.toString().orEmpty()
    val combined = if (second.isNotEmpty()) "$first\u200c$second" else first
    return combined.ifEmpty { "ک" }
}

@Composable
fun StayarPersonAvatar(
    name: String,
    userType: String,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val roleColor = roleStripeColor(userType, c.isSunMode, c.text)
    val initials = remember(name) { stayarPersonInitials(name) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(StayarGradients.avatarBrush(c, userType))
            .border(
                width = 2.dp,
                color = if (c.isSunMode) c.borderStrong else roleColor,
                shape = CircleShape
            )
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = (size.value * 0.31f).coerceIn(11f, 15f).sp,
                fontWeight = FontWeight.Bold
            ),
            color = c.text,
            maxLines = 1
        )
    }
}

@Composable
fun PersonChip(
    user: DomainUser,
    balance: Long? = null,
    subtitle: String? = null,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val typeLabel = DomainStrings.USER_TYPE_LABEL[user.type] ?: "پرسنل"
    val roleColor = roleStripeColor(user.type, c.isSunMode, c.text)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = when {
            selected && c.isSunMode -> c.primaryBg
            selected -> c.creditTint
            else -> c.bgElev
        },
        border = BorderStroke(
            width = if (c.isSunMode || selected) 2.dp else 1.dp,
            color = when {
                selected && c.isSunMode -> c.borderStrong
                selected -> c.creditBorder
                else -> c.borderStrong.copy(alpha = 0.45f)
            }
        ),
        modifier = modifier
            .heightIn(min = a11y.minTouchTarget)
            .testTag("person_chip_${user.id}")
    ) {
        val textPrimary = if (selected && c.isSunMode) c.primaryInk else c.text
        val textSecondary = if (selected && c.isSunMode) c.primaryInk else c.textDim
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StayarPersonAvatar(
                name = user.name,
                userType = user.type,
                size = 32.dp
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = user.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle ?: (user.role.ifBlank { typeLabel }),
                    style = MaterialTheme.typography.labelSmall,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (balance != null) {
                Column(horizontalAlignment = Alignment.End) {
                    MoneyText(
                        amount = balance,
                        signed = true,
                        colored = !(selected && c.isSunMode),
                        compact = balance >= 10_000_000L || balance <= -10_000_000L,
                        withUnit = false,
                        fontSize = 12.sp
                    )
                    Text(
                        text = StayarDerived.personBalanceStatus(balance),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = when {
                            selected && c.isSunMode -> c.primaryInk
                            balance > 0L -> c.credit
                            balance < 0L -> c.debit
                            else -> c.textMute
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonDetailSheet(
    user: DomainUser,
    agg: ProjectAggregate,
    result: StayarEngine.ComputeResult,
    onDismiss: () -> Unit,
    onQuickPayout: ((DomainUser) -> Unit)? = null,
    onQuickAdvance: ((DomainUser) -> Unit)? = null,
    onPrintReceiptCard: ((DomainPayout) -> Unit)? = null,
    onExportStatement: ((DomainUser) -> Unit)? = null
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var activeTab by remember { mutableIntStateOf(0) } // 0=حضور | 1=پرداختی‌ها | 2=تعدیلات
    var showTraceDialog by remember { mutableStateOf(false) }

    val masterRes = remember(result, user.id) { result.masters.find { it.user.id == user.id } }
    val staffRes = remember(result, user.id) { result.staff.find { it.user.id == user.id } }
    val balance = masterRes?.finalBalance ?: staffRes?.debt ?: 0L
    val statusLabel = StayarDerived.personBalanceStatus(balance)
    val stripeColor = roleStripeColor(user.type, c.isSunMode, c.text)
    val typeLabel = DomainStrings.USER_TYPE_LABEL[user.type] ?: "پرسنل"
    val userMap = remember(agg.users) { agg.users.associate { it.id to it.name } }

    val ot = remember(agg.project.overtimeFactor) {
        Rational.fromDecimalStringStrict(agg.project.overtimeFactor) ?: Rational.ONE
    }
    val absPen = remember(agg.project.absentPenalty) {
        Rational.fromDecimalStringStrict(agg.project.absentPenalty) ?: Rational.HALF
    }

    val resolvedAtt = remember(agg.attendance, result.range, user.id) {
        StayarEngine.resolveAttendance(agg.attendance.filter { it.userId == user.id }, result.range, filterRange = true)
            .resolved
            .sortedByDescending { it.date }
    }
    val personTotalsRow = remember(agg.attendance, agg.users, agg.project, result.range, user.id) {
        StayarDerived.personTotals(agg, range = result.range).find { it.userId == user.id }
    }
    val payouts = remember(agg.payouts, result.range, user.id) {
        agg.payouts
            .filter { it.voidedAt == null && it.active && it.userId == user.id && StayarEngine.isDateInRange(it.date, result.range) }
            .sortedByDescending { it.date }
    }
    val adjustments = remember(agg.adjustments, result.range, user.id) {
        agg.adjustments
            .filter { it.voidedAt == null && it.active && it.userId == user.id && StayarEngine.isDateInRange(it.date, result.range) }
            .sortedByDescending { it.date }
    }

    val currentRate = remember(agg.wages, user.id) {
        val today = JalaliCalendar.todayGregIso()
        StayarEngine.wageRateFor(agg.wages.filter { it.userId == user.id && it.voidedAt == null }, today)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.bgElev,
        modifier = Modifier.testTag("person_detail_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    StayarPersonAvatar(
                        name = user.name,
                        userType = user.type,
                        size = 44.dp
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = user.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.text
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = c.bgElev2,
                                border = BorderStroke(1.dp, c.border)
                            ) {
                                Text(
                                    text = user.role.ifBlank { typeLabel },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = c.textDim,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        val subInfo = if (user.type == "master") {
                            "ضریب کارکرد: ${ExactMath.toFaDigits(user.workFactor)} • وضعیت: ${if (user.active) "فعال" else "غیرفعال"}"
                        } else {
                            "نرخ روزانه: ${ExactMath.formatMoneyFa(currentRate)} تومان"
                        }
                        Text(
                            text = subInfo,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textDim
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!user.phone.isNullOrBlank()) {
                        IconButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${user.phone}"))
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.size(a11y.minTouchTarget)
                        ) {
                            Icon(
                                imageVector = StayarIcons.Phone,
                                contentDescription = "تماس با ${user.name}",
                                tint = c.accent
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(a11y.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = StayarIcons.Close,
                            contentDescription = "بستن",
                            tint = c.textDim
                        )
                    }
                }
            }

            if (!user.notes.isNullOrBlank()) {
                Text(
                    text = "یادداشت: ${user.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textDim
                )
            }

            // Balance summary box
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = when {
                    balance > 0L -> c.creditTint
                    balance < 0L -> c.debitTint
                    else -> c.bgElev2
                },
                border = BorderStroke(
                    a11y.cardBorderWidth,
                    when {
                        balance > 0L -> c.credit.copy(alpha = 0.45f)
                        balance < 0L -> c.debit.copy(alpha = 0.45f)
                        else -> c.border
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "وضعیت حساب ($statusLabel)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.text
                        )
                        val daysStr = (masterRes?.days ?: staffRes?.days ?: Rational.ZERO).toDecimalString(2)
                        Text(
                            text = "جمع کارکرد در دوره: ${ExactMath.toFaDigits(daysStr)} روز",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textDim
                        )
                    }
                    MoneyText(
                        amount = balance,
                        signed = true,
                        colored = true,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // 3 Tabs: حضور | پرداختی‌ها | تعدیلات (Bauhaus primaryBg/primaryInk active tab)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tabs = listOf(
                    "حضور (${ExactMath.toFaDigits(resolvedAtt.size)})",
                    "پرداختی‌ها (${ExactMath.toFaDigits(payouts.size)})",
                    "تعدیلات (${ExactMath.toFaDigits(adjustments.size)})"
                )
                tabs.forEachIndexed { idx, label ->
                    val selected = activeTab == idx
                    Surface(
                        onClick = { activeTab = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) c.primaryBg else c.bgElev2,
                        border = BorderStroke(if (selected || c.isSunMode) 1.5.dp else 1.dp, if (selected) c.primaryBg else c.borderStrong),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = a11y.minTouchTarget)
                            .testTag("person_detail_tab_$idx")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (selected) c.primaryInk else c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Tab Body
            when (activeTab) {
                0 -> {
                    if (personTotalsRow != null) {
                        StayarSubCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "مجموع ساعت: ${ExactMath.toFaDigits(personTotalsRow.hours.toDecimalString(1))} ساعت",
                                    style = NumericTextStyle.copy(fontSize = 12.sp),
                                    color = c.text
                                )
                                Text(
                                    text = "اضافه‌کار: ${ExactMath.toFaDigits(personTotalsRow.overtimeHours.toDecimalString(1))} • غیبت: ${ExactMath.toFaDigits(personTotalsRow.absentDays)}",
                                    style = NumericTextStyle.copy(fontSize = 12.sp),
                                    color = c.textDim
                                )
                            }
                        }
                    }
                    if (resolvedAtt.isEmpty()) {
                        Text(
                            text = "رکورد حضوری در این دوره ثبت نشده است.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMute
                        )
                    } else {
                        resolvedAtt.take(25).forEach { att ->
                            val frac = StayarEngine.dayFraction(att.kind, att.halfHours, ot, absPen, agg.project.baseHalfHours)
                                ?: Rational.ZERO
                            val kindFa = when (att.kind) {
                                "FULL" -> DomainStrings.presentWithHoursLabel(agg.project.baseHalfHours)
                                "HALF" -> "نیم‌روز"
                                "ABSENT" -> "غایب"
                                "HOURS" -> "${ExactMath.toFaDigits(Rational.of(BigInteger.valueOf(att.halfHours.toLong()), ExactMath.B2).toDecimalString(1))} ساعت"
                                else -> att.kind
                            }
                            StayarSubCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = JalaliCalendar.formatJalaliVerbose(att.date),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = c.text
                                        )
                                        if (!att.note.isNullOrBlank()) {
                                            Text(
                                                text = att.note.orEmpty(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.textDim
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = kindFa,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = when (att.kind) {
                                                "ABSENT" -> c.debit
                                                "HALF" -> c.attHalf
                                                "HOURS" -> c.attHours
                                                else -> c.accent
                                            }
                                        )
                                        Text(
                                            text = "${ExactMath.toFaDigits(frac.toDecimalString(2))} روز معادل",
                                            style = NumericTextStyle.copy(fontSize = 11.sp),
                                            color = c.textDim
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (payouts.isEmpty()) {
                        Text(
                            text = "پرداختی‌ای در این دوره ثبت نشده است.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMute
                        )
                    } else {
                        payouts.forEach { p ->
                            val payerName = if (p.payerId == DomainConstants.SHARED || p.payerId == DomainConstants.FUND) {
                                "صندوق مشترک کارگاه"
                            } else {
                                userMap[p.payerId] ?: "صندوق مشترک"
                            }
                            val methodFa = DomainStrings.PAY_METHOD_LABEL[p.method] ?: "نقد"
                            val modeFa = when (p.payoutMode) {
                                "master_share" -> "از روی سهم اوستا"
                                "master_job" -> "از روی کار اوستا"
                                else -> "پرداخت دستمزد"
                            }
                            StayarSubCard(
                                startStripeColor = if (p.payoutMode == "master_share") c.brandGold else c.debitAccent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${JalaliCalendar.formatJalaliDisplay(p.date)} • $modeFa",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = c.text
                                        )
                                        val checkStr = if (p.method == "cheque" && !p.checkStatus.isNullOrBlank()) {
                                            " (${DomainStrings.CHECK_STATUS_LABEL[p.checkStatus] ?: p.checkStatus})"
                                        } else ""
                                        Text(
                                            text = "از $payerName • $methodFa$checkStr" +
                                                if (p.description.isNotBlank()) " — ${p.description}" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.textDim
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        MoneyText(amount = p.amount, fontSize = 13.sp)
                                        if (onPrintReceiptCard != null) {
                                            StayarChipButton(
                                                onClick = { onPrintReceiptCard(p) },
                                                modifier = Modifier.padding(top = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = StayarIcons.Receipt,
                                                    contentDescription = "کارت رسید",
                                                    tint = c.accent,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("کارت رسید", fontSize = 11.sp, color = c.text, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (adjustments.isEmpty()) {
                        Text(
                            text = "تعدیلی در این دوره ثبت نشده است.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMute
                        )
                    } else {
                        adjustments.forEach { adj ->
                            val kFa = DomainStrings.ADJ_KIND_LABEL[adj.kind] ?: adj.kind
                            val signed = if (adj.kind == "penalty" || adj.kind == "assistance") -adj.amount else adj.amount
                            StayarSubCard(
                                startStripeColor = if (signed < 0L) c.debitAccent else c.creditBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "$kFa • ${JalaliCalendar.formatJalaliDisplay(adj.date)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = c.text
                                        )
                                        if (adj.description.isNotBlank()) {
                                            Text(
                                                text = adj.description,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.textDim
                                            )
                                        }
                                    }
                                    MoneyText(
                                        amount = signed,
                                        signed = true,
                                        colored = true,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            StayarDoubleRuleDivider()

            // Quick Actions Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (user.type == "master" && onQuickAdvance != null) {
                    StayarGradientButton(
                        onClick = { onQuickAdvance(user) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(StayarIcons.Wallet, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.primaryInk)
                        Spacer(Modifier.width(4.dp))
                        Text("ثبت پرداختی / انتقال", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.primaryInk)
                    }
                } else if (user.type != "master" && onQuickPayout != null) {
                    StayarGradientButton(
                        onClick = { onQuickPayout(user) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(StayarIcons.Wallet, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.primaryInk)
                        Spacer(Modifier.width(4.dp))
                        Text("ثبت پرداختی", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.primaryInk)
                    }
                }

                StayarChipButton(
                    onClick = { showTraceDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(StayarIcons.PieChart, contentDescription = null, tint = c.text, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("جزئیات محاسبه", fontSize = 12.sp, color = c.text, fontWeight = FontWeight.Bold)
                }

                if (onExportStatement != null) {
                    StayarChipButton(
                        onClick = { onExportStatement(user) }
                    ) {
                        Icon(StayarIcons.Description, contentDescription = "صورت‌حساب", tint = c.text, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showTraceDialog) {
        CalculationTraceDialog(
            user = user,
            agg = agg,
            range = result.range,
            onDismiss = { showTraceDialog = false }
        )
    }
}

@Composable
fun CalculationTraceDialog(
    user: DomainUser,
    agg: ProjectAggregate,
    range: com.workshop.ledger.domain.DateRangeFilter,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val tracedResult = remember(agg, range) {
        val params = StayarEngine.makeParamsSnapshot(agg.project, agg.users)
        StayarEngine.computeV2(agg, overrideRange = range, paramsSnapshot = params, withTrace = true)
    }
    val lines = remember(tracedResult, user.id) {
        tracedResult.trace.orEmpty().filter { it.personId == user.id }
    }
    val finalBalance = tracedResult.masters.find { it.user.id == user.id }?.finalBalance
        ?: tracedResult.staff.find { it.user.id == user.id }?.debt
        ?: 0L

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev,
            border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calc_trace_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        SectionIconBadge(icon = StayarIcons.PieChart, tone = SectionBadgeTone.GOLD, size = 34.dp)
                        Text(
                            text = "ریز محاسبه حساب ${user.name}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.text
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(StayarIcons.Close, contentDescription = "بستن", tint = c.textDim)
                    }
                }
                HorizontalDivider(color = c.border)

                if (lines.isEmpty()) {
                    Text(
                        text = "در این دوره ردیف محاسبه‌ای برای این فرد وجود ندارد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMute
                    )
                } else {
                    lines.forEach { line ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = line.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.text,
                                modifier = Modifier.weight(1f)
                            )
                            MoneyText(
                                amount = line.amount,
                                signed = true,
                                colored = true,
                                fontSize = 12.sp
                            )
                        }
                        HorizontalDivider(color = c.border)
                    }
                }

                StayarDoubleRuleDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "جمع نهایی (${StayarDerived.personBalanceStatus(finalBalance)})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                    MoneyText(
                        amount = finalBalance,
                        signed = true,
                        colored = true,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
fun ReceiptCardPreviewDialog(
    payout: DomainPayout,
    agg: ProjectAggregate,
    result: StayarEngine.ComputeResult,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val context = LocalContext.current
    var masked by remember { mutableStateOf(false) }

    val postBalance = remember(result, payout.userId) {
        result.masters.find { it.user.id == payout.userId }?.finalBalance
            ?: result.staff.find { it.user.id == payout.userId }?.debt
            ?: 0L
    }

    val previewPair = remember(agg, payout, postBalance, masked) {
        val file = com.workshop.ledger.ui.export.StayarPdfRenderer.generateReceiptCardPng(
            context = context,
            agg = agg,
            payout = payout,
            postBalance = postBalance,
            masked = masked
        )
        val bmp = android.graphics.BitmapFactory.decodeFile(file.absolutePath)
        file to bmp
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev,
            border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("receipt_card_preview_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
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
                        SectionIconBadge(icon = StayarIcons.Receipt, tone = SectionBadgeTone.GOLD, size = 34.dp)
                        Text(
                            text = "کارت رسید پرداخت",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.text
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(StayarIcons.Close, contentDescription = "بستن", tint = c.textDim)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "پوشاندن مبالغ و نام برای حفظ حریم",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.text
                    )
                    androidx.compose.material3.Switch(
                        checked = masked,
                        onCheckedChange = { masked = it }
                    )
                }

                previewPair.second?.let { bmp ->
                    val img = remember(bmp) { bmp.asImageBitmap() }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.5.dp, c.borderStrong),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        androidx.compose.foundation.Image(
                            bitmap = img,
                            contentDescription = "کارت رسید پرداخت",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 380.dp)
                                .padding(6.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StayarGradientButton(
                        onClick = {
                            com.workshop.ledger.ui.export.StayarExportShareHelper.shareFile(
                                context = context,
                                file = previewPair.first,
                                mimeType = "image/png",
                                chooserTitle = "اشتراک‌گذاری کارت رسید"
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("receipt_card_share_btn")
                    ) {
                        Icon(StayarIcons.Share, contentDescription = null, tint = c.primaryInk, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("اشتراک‌گذاری تصویر رسید", fontWeight = FontWeight.Bold, color = c.primaryInk)
                    }
                    StayarChipButton(
                        onClick = onDismiss
                    ) {
                        Text("بستن", color = c.text, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
