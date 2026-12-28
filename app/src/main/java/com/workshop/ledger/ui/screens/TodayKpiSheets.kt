package com.workshop.ledger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.DateRangeFilter
import com.workshop.ledger.domain.DomainAttendance
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.Rational
import com.workshop.ledger.domain.StayarDerived
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.MoneyText
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarEmptyState
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarMultiSegmentRing
import com.workshop.ledger.ui.components.StayarPersonAvatar
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.WorkshopIllustKind
import com.workshop.ledger.ui.components.dashedBorder
import com.workshop.ledger.ui.components.inlineStartStripe
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalPrivacyMode
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import java.math.BigInteger
import kotlin.math.abs
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TodayCashboxSheet(
    agg: ProjectAggregate,
    todayIso: String,
    isLocked: Boolean,
    onNavigate: (NavKey) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val privacyMode = LocalPrivacyMode.current
    val cashRes = remember(agg, todayIso) {
        StayarDerived.cashBalance(agg, asOfIso = todayIso)
    }
    val userMap = remember(agg.users) { agg.users.associateBy { it.id } }

    val receiptCount = remember(agg.receipts, todayIso) {
        agg.receipts.count {
            it.voidedAt == null && it.active && it.amount > 0L &&
                it.receivedDate.ifBlank { it.dateFrom }.let { d -> JalaliCalendar.isValidGregIso(d) && d <= todayIso }
        }
    }
    val sharedExpenseCount = remember(agg.expenses, userMap, todayIso) {
        agg.expenses.count { e ->
            e.voidedAt == null && e.active && e.amount > 0L &&
                JalaliCalendar.isValidGregIso(e.date) && e.date <= todayIso &&
                (e.payerId == DomainConstants.SHARED || userMap[e.payerId]?.type != "master")
        }
    }
    val payoutCount = remember(agg.payouts, todayIso) {
        agg.payouts.count { p ->
            p.voidedAt == null && p.active && p.amount > 0L &&
                JalaliCalendar.isValidGregIso(p.date) && p.date <= todayIso
        }
    }
    val advanceCount = remember(agg.transfers, todayIso) {
        agg.transfers.count { t ->
            t.voidedAt == null && t.active && t.amount > 0L &&
                JalaliCalendar.isValidGregIso(t.date) && t.date <= todayIso && t.kind == "advance"
        }
    }
    val assistanceCount = remember(agg.adjustments, todayIso) {
        agg.adjustments.count { adj ->
            adj.voidedAt == null && adj.active && adj.amount > 0L &&
                JalaliCalendar.isValidGregIso(adj.date) && adj.date <= todayIso && adj.kind == "assistance"
        }
    }

    val totalIn = cashRes.inflowReceipts + cashRes.inflowMasterSettle
    val payoutsOutTotal = cashRes.outflowPay + cashRes.outflowMasterShareShared + cashRes.outflowMasterJobShared
    val advAssistTotal = cashRes.outflowAdvance + cashRes.outflowAssistance
    val totalOut = cashRes.outflowSharedExp + payoutsOutTotal + advAssistTotal
    val denom = (totalIn + totalOut).coerceAtLeast(1L)
    val inPct = if (totalIn == 0L && totalOut == 0L) 50 else ((totalIn * 100L) / denom).toInt().coerceIn(4, 96)
    val outPct = 100 - inPct
    val isNeg = cashRes.balance < 0L

    StayarBottomSheetFrame(
        icon = StayarIcons.Wallet,
        title = "جزئیات موجودی صندوق کارگاه",
        subtitle = "تا تاریخ ${JalaliCalendar.formatJalaliDisplay(todayIso)}",
        onDismiss = onDismiss,
        footer = {
            StayarChipButton(
                onClick = {
                    onDismiss()
                    onNavigate(NavKey.EXPENSES)
                },
                enabled = !isLocked,
                modifier = Modifier.weight(1f)
            ) {
                Icon(StayarIcons.ExpenseVoucher, contentDescription = null, tint = c.text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("ثبت خرج", fontWeight = FontWeight.Bold, color = c.text)
            }
            StayarGradientButton(
                onClick = {
                    onDismiss()
                    onNavigate(NavKey.RECEIPTS)
                },
                enabled = !isLocked,
                modifier = Modifier.weight(1f)
            ) {
                Icon(StayarIcons.ReceiptTray, contentDescription = null, tint = c.primaryInk, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("ثبت دریافتی", fontWeight = FontWeight.ExtraBold, color = c.primaryInk)
            }
        }
    ) {
        StayarCard(
            borderColor = c.border,
            startStripeColor = if (isNeg) c.debitAccent else c.creditBorder,
            showBlueprintCorner = true,
            cornerVariant = HeroCornerVariant.WALLET,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("today_cashbox_sheet_summary")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "موجودی فعلی صندوق",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    fontWeight = FontWeight.Medium,
                    color = c.textDim
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isNeg) c.debitTint else c.creditTint,
                    border = BorderStroke(1.dp, if (isNeg) c.debitAccent else c.creditBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isNeg) StayarIcons.TrendDown else StayarIcons.TrendUp,
                            contentDescription = null,
                            tint = if (isNeg) c.debit else c.credit,
                            modifier = Modifier.size(13.5.dp)
                        )
                        Text(
                            text = if (isNeg) "کسری صندوق" else "تراز مثبت",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = if (isNeg) c.debit else c.credit
                        )
                    }
                }
            }
            MoneyText(
                amount = abs(cashRes.balance),
                prefixText = if (isNeg) "↓" else "↑",
                signed = false,
                colored = false,
                colorOverride = if (isNeg) c.debit else c.credit,
                fontSize = 23.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = StayarIcons.CashIn,
                            contentDescription = null,
                            tint = c.credit,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "ورودی: ${if (privacyMode) "•••" else "${ExactMath.toFaDigits(inPct)}٪"}",
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = c.credit
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = StayarIcons.CashOut,
                            contentDescription = null,
                            tint = c.debit,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "خروجی: ${if (privacyMode) "•••" else "${ExactMath.toFaDigits(outPct)}٪"}",
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = c.debit
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.debitTint)
                        .border(1.dp, c.borderStrong, RoundedCornerShape(999.dp)),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(if (privacyMode) 0.5f else (inPct / 100f).coerceIn(0.04f, 0.96f))
                            .background(c.creditBorder)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CashboxBreakdownRow(
                icon = StayarIcons.CashIn,
                stripeColor = c.creditBorder,
                title = "دریافتی‌ها از کارفرما",
                subtitle = "${ExactMath.toFaDigits(receiptCount)} سند ثبت‌شده",
                amount = cashRes.inflowReceipts,
                isCredit = true
            )
            if (cashRes.inflowMasterSettle > 0L) {
                CashboxBreakdownRow(
                    icon = StayarIcons.SettlementScales,
                    stripeColor = c.creditBorder,
                    title = "تسویه نقدی مانده منفی",
                    subtitle = "واریز اوستا به صندوق",
                    amount = cashRes.inflowMasterSettle,
                    isCredit = true
                )
            }
            CashboxBreakdownRow(
                icon = StayarIcons.ExpenseVoucher,
                stripeColor = c.debitAccent,
                title = "مخارج مشترک کارگاه",
                subtitle = "${ExactMath.toFaDigits(sharedExpenseCount)} ردیف خرج از صندوق",
                amount = cashRes.outflowSharedExp,
                isCredit = false
            )
            CashboxBreakdownRow(
                icon = StayarIcons.PayoutSend,
                stripeColor = c.debitAccent,
                title = "پرداختی‌ها به پرسنل",
                subtitle = "${ExactMath.toFaDigits(payoutCount)} سند معتبر",
                amount = payoutsOutTotal,
                isCredit = false
            )
            CashboxBreakdownRow(
                icon = StayarIcons.TransferPillars,
                stripeColor = c.warnBorder,
                title = "مساعده اوستاها و کمک‌هزینه",
                subtitle = "${ExactMath.toFaDigits(advanceCount + assistanceCount)} مورد",
                amount = advAssistTotal,
                isCredit = false,
                wrapUnitBelow = advAssistTotal >= 10_000_000L
            )

            Spacer(Modifier.height(2.dp))
            StayarDoubleRuleDivider(color = c.lineFinal)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "مانده خالص صندوق",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                    fontWeight = FontWeight.Bold,
                    color = c.text
                )
                MoneyText(
                    amount = abs(cashRes.balance),
                    prefixText = if (isNeg) "↓" else "↑",
                    signed = false,
                    colored = false,
                    colorOverride = if (isNeg) c.debit else c.credit,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Triple(NavKey.RECEIPTS, "دفتر دریافتی‌ها", StayarIcons.ReceiptTray),
                Triple(NavKey.EXPENSES, "دفتر مخارج", StayarIcons.ExpenseVoucher),
                Triple(NavKey.PAYOUTS, "دفتر پرداختی‌ها", StayarIcons.PayoutSend)
            ).forEach { (nav, label, chipIcon) ->
                Surface(
                    onClick = {
                        onDismiss()
                        onNavigate(nav)
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = c.bgElev,
                    border = BorderStroke(if (c.isSunMode) 1.5.dp else 1.dp, c.borderStrong)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = chipIcon,
                            contentDescription = null,
                            tint = c.text,
                            modifier = Modifier.size(13.5.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = c.text
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TodayAttendanceSheet(
    agg: ProjectAggregate,
    todayIso: String,
    baseHalfHours: Int,
    isLocked: Boolean,
    onQuickPresent: (userId: String) -> Unit,
    onBulkMarkAll: () -> Unit,
    onNavigateFullAttendance: () -> Unit,
    onDismiss: () -> Unit,
    preResolved: StayarEngine.ResolvedAttendance? = null
) {
    val c = LocalStayarColors.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var unrecordedTopPx by remember { mutableIntStateOf(0) }

    val activeUsers = remember(agg.users) {
        agg.users
            .filter { it.deletedAt == null && it.active }
            .sortedWith(
                compareBy<DomainUser> { DomainConstants.TYPE_ORDER[it.type] ?: 9 }
                    .thenBy { it.createdAt }
                    .thenBy { it.id }
            )
    }
    val resolvedSource = preResolved?.takeIf { !it.isRangeFiltered }
    val attMap = remember(resolvedSource, agg.attendance, todayIso) {
        if (resolvedSource != null) {
            resolvedSource.resolved.filter { it.date == todayIso }.associateBy { it.userId }
        } else {
            StayarEngine.resolveAttendance(
                agg.attendance,
                DateRangeFilter(todayIso, todayIso),
                filterRange = true
            ).resolved.associateBy { it.userId }
        }
    }

    var normalPresent = 0
    var overtimeCount = 0
    var absentCount = 0
    val unrecorded = ArrayList<DomainUser>()
    val recorded = ArrayList<Pair<DomainUser, DomainAttendance>>()
    for (u in activeUsers) {
        val rec = attMap[u.id]
        if (rec == null) {
            unrecorded.add(u)
        } else {
            recorded.add(u to rec)
            when {
                rec.kind == "ABSENT" -> absentCount++
                rec.kind == "HOURS" && rec.halfHours > baseHalfHours -> overtimeCount++
                else -> normalPresent++
            }
        }
    }
    val totalPresent = normalPresent + overtimeCount
    val pct = if (activeUsers.isNotEmpty()) ((totalPresent * 100f) / activeUsers.size).let { kotlin.math.round(it).toInt() } else 0

    StayarBottomSheetFrame(
        icon = StayarIcons.Groups,
        title = "وضعیت حاضرین امروز",
        subtitle = "${JalaliCalendar.formatJalaliDisplay(todayIso)} · ${ExactMath.toFaDigits(activeUsers.size)} پرسنل فعال",
        scrollState = scrollState,
        onDismiss = onDismiss,
        footer = {
            if (unrecorded.isNotEmpty()) {
                StayarChipButton(
                    onClick = {
                        scope.launch {
                            scrollState.animateScrollTo(unrecordedTopPx)
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(StayarIcons.ArrowDownward, contentDescription = null, tint = c.text, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("پرش به ثبت‌نشده‌ها", fontWeight = FontWeight.Bold, color = c.text)
                }
                StayarGradientButton(
                    onClick = {
                        onDismiss()
                        onBulkMarkAll()
                    },
                    enabled = !isLocked,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(StayarIcons.Check, contentDescription = null, tint = c.primaryInk, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("حاضر زدن همه", fontWeight = FontWeight.ExtraBold, color = c.primaryInk)
                }
            } else {
                StayarChipButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("بستن", fontWeight = FontWeight.Bold, color = c.text)
                }
                StayarGradientButton(
                    onClick = {
                        onDismiss()
                        onNavigateFullAttendance()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("نمای کامل حضور و غیاب", fontWeight = FontWeight.ExtraBold, color = c.primaryInk)
                }
            }
        }
    ) {
        StayarCard(
            borderColor = c.border,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("today_attendance_sheet_ring")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StayarMultiSegmentRing(
                    segments = listOf(
                        normalPresent.toFloat() to c.creditBorder,
                        overtimeCount.toFloat() to c.brandGold,
                        absentCount.toFloat() to c.debitAccent,
                        unrecorded.size.toFloat() to c.textDim
                    ),
                    size = 96.dp,
                    strokeWidth = 9.dp,
                    centerVal = "${ExactMath.toFaDigits(pct)}٪",
                    centerSub = "حاضر"
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AttBreakdownPill(
                            icon = StayarIcons.Check,
                            label = "حاضر عادی",
                            count = normalPresent,
                            bg = c.creditTint,
                            border = c.creditBorder,
                            fg = c.credit,
                            countColor = c.credit,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        AttBreakdownPill(
                            icon = StayarIcons.TrendUp,
                            label = "اضافه‌کاری",
                            count = overtimeCount,
                            bg = c.warnTint,
                            border = c.warnBorder,
                            fg = c.warn,
                            countColor = c.warn,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AttBreakdownPill(
                            icon = StayarIcons.Close,
                            label = "غایب",
                            count = absentCount,
                            bg = c.debitTint,
                            border = c.debitAccent,
                            fg = c.debit,
                            countColor = c.debit,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        AttBreakdownPill(
                            icon = StayarIcons.AccessTime,
                            label = "ثبت‌نشده",
                            count = unrecorded.size,
                            bg = c.bg,
                            border = c.border,
                            fg = c.textDim,
                            countColor = c.text,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { unrecordedTopPx = it.positionInParent().y.toInt() },
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (unrecorded.isNotEmpty()) {
                Text(
                    text = "افراد ثبت‌نشده امروز (${ExactMath.toFaDigits(unrecorded.size)} نفر)",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                    fontWeight = FontWeight.Bold,
                    color = c.textDim
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    unrecorded.forEach { u ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.bg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .dashedBorder(1.dp, c.lineDraft, 12.dp, dashLength = 4.dp, gapLength = 3.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    StayarPersonAvatar(name = u.name, userType = u.type, size = 34.dp)
                                    Column {
                                        Text(
                                            text = u.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = c.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = shortRoleLabel(u),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                            color = c.textDim
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                StayarChipButton(
                                    onClick = { onQuickPresent(u.id) },
                                    enabled = !isLocked,
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("today_att_sheet_quick_${u.id}")
                                ) {
                                    Icon(StayarIcons.Check, contentDescription = null, tint = c.text, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("حاضر", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = c.text)
                                }
                            }
                        }
                    }
                }
            } else {
                StayarCard(
                    borderColor = c.creditBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(StayarIcons.CheckCircle, contentDescription = null, tint = c.credit, modifier = Modifier.size(28.dp))
                        Column {
                            Text(
                                text = "وضعیت همه پرسنل امروز ثبت شده است",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.credit
                            )
                            Text(
                                text = "می‌توانید از نمای ماتریس هفته کامل را بررسی کنید.",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim
                            )
                        }
                    }
                }
            }
        }

        if (recorded.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ثبت‌شده‌های امروز",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                    fontWeight = FontWeight.Bold,
                    color = c.textDim
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recorded.forEach { (u, att) ->
                        val isAbsent = att.kind == "ABSENT"
                        val isOvertime = att.kind == "HOURS" && att.halfHours > baseHalfHours
                        val tagBg = when {
                            isAbsent -> c.debitTint
                            isOvertime -> c.warnTint
                            else -> c.creditTint
                        }
                        val tagFg = when {
                            isAbsent -> c.debit
                            isOvertime -> c.warn
                            else -> c.credit
                        }
                        val tagBorder = when {
                            isAbsent -> c.debitAccent
                            isOvertime -> c.warnBorder
                            else -> c.creditBorder
                        }
                        val tagIcon = when {
                            isAbsent -> StayarIcons.Close
                            isOvertime -> StayarIcons.TrendUp
                            else -> StayarIcons.CheckCircle
                        }
                        val tagLabel = when (att.kind) {
                            "ABSENT" -> "غایب"
                            "FULL" -> {
                                val hStr = Rational.of(BigInteger.valueOf(baseHalfHours.toLong()), ExactMath.B2).toDecimalString(1)
                                "${ExactMath.toFaDigits(hStr)} ساعت"
                            }
                            "HALF" -> {
                                val hStr = Rational.of(BigInteger.valueOf(baseHalfHours.toLong()), BigInteger.valueOf(4)).toDecimalString(1)
                                "${ExactMath.toFaDigits(hStr)} ساعت"
                            }
                            else -> {
                                val hStr = Rational.of(BigInteger.valueOf(att.halfHours.toLong()), ExactMath.B2).toDecimalString(1)
                                "${ExactMath.toFaDigits(hStr)} ساعت"
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.bg,
                            border = BorderStroke(1.dp, c.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = c.text)) {
                                            append(u.name)
                                        }
                                        append(" ")
                                        withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = c.textDim, fontSize = 12.5.sp)) {
                                            append("(${shortRoleLabel(u)})")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = tagBg,
                                    border = BorderStroke(1.dp, tagBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = tagIcon,
                                            contentDescription = null,
                                            tint = tagFg,
                                            modifier = Modifier.size(13.5.dp)
                                        )
                                        Text(
                                            text = tagLabel,
                                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                            color = tagFg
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
fun TodayExpensesSheet(
    agg: ProjectAggregate,
    todayIso: String,
    isLocked: Boolean,
    onAddExpense: () -> Unit,
    onViewAllExpenses: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val userNames = remember(agg.users) { agg.users.associate { it.id to it.name } }
    val catNames = remember(agg.categories) { agg.categories.associate { it.id to it.name } }
    val todayRows = remember(agg.expenses, todayIso) {
        agg.expenses
            .filter { it.voidedAt == null && it.active && it.date == todayIso }
            .sortedByDescending { it.createdAt }
    }
    val total = remember(todayRows) { todayRows.sumOf { it.amount } }

    StayarBottomSheetFrame(
        icon = StayarIcons.ExpenseVoucher,
        title = "خرج‌های امروز",
        subtitle = "${JalaliCalendar.formatJalaliDisplay(todayIso)} · ${ExactMath.toFaDigits(todayRows.size)} مورد",
        onDismiss = onDismiss,
        footer = {
            StayarChipButton(
                onClick = {
                    onDismiss()
                    onViewAllExpenses()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("همه مخارج", fontWeight = FontWeight.Bold, color = c.text)
            }
            StayarGradientButton(
                onClick = {
                    onDismiss()
                    onAddExpense()
                },
                enabled = !isLocked,
                modifier = Modifier.weight(1f)
            ) {
                Icon(StayarIcons.Add, contentDescription = null, tint = c.primaryInk, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("ثبت خرج جدید", fontWeight = FontWeight.ExtraBold, color = c.primaryInk)
            }
        }
    ) {
        if (todayRows.isEmpty()) {
            StayarEmptyState(
                kind = WorkshopIllustKind.TROWEL,
                title = "امروز خرجی ثبت نشده است",
                hint = "برای ثبت هزینه مصالح، ابزار یا ایاب‌وذهاب روی دکمه زیر بزنید."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                todayRows.forEach { e ->
                    val catTitle = e.categoryId?.let { catNames[it] }?.takeIf { it.isNotBlank() } ?: "بدون دسته"
                    val payerLabel = if (e.payerId != DomainConstants.SHARED) {
                        "شخصی (${userNames[e.payerId] ?: "اوستا"})"
                    } else {
                        "صندوق کارگاه"
                    }
                    StayarSubCard(
                        startStripeColor = c.debitAccent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = c.bgElev2,
                                        border = BorderStroke(1.dp, c.border)
                                    ) {
                                        Text(
                                            text = catTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = c.text,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = payerLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textDim
                                    )
                                }
                                Text(
                                    text = e.description.ifBlank { "—" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = c.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.size(8.dp))
                            MoneyText(
                                amount = e.amount,
                                prefixText = "↓",
                                signed = false,
                                colored = false,
                                colorOverride = c.debit,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                StayarDoubleRuleDivider(color = c.lineFinal)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "جمع خرج‌های امروز",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = c.text
                    )
                    MoneyText(
                        amount = total,
                        prefixText = "↓",
                        signed = false,
                        colored = false,
                        colorOverride = c.debit,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StayarBottomSheetFrame(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    footer: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalStayarColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.bgElev,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Drag handle bar (`.sheet-handle-bar`)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.borderStrong)
                )
            }

            // Header (`.sheet-header`)
            SheetHeaderRow(
                icon = icon,
                title = title,
                subtitle = subtitle,
                onDismiss = onDismiss
            )
            HorizontalDivider(color = c.border)

            // Scrollable body (`.sheet-body`)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )

            // Sticky bottom footer (`.sheet-footer`)
            HorizontalDivider(color = c.border)
            Surface(
                color = c.bgElev,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = footer
                )
            }
        }
    }
}

@Composable
private fun SheetHeaderRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            SectionIconBadge(icon = icon, tone = SectionBadgeTone.DEFAULT, size = 28.dp)
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = NumericTextStyle.copy(fontSize = 12.sp),
                    color = c.textDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = StayarIcons.Close,
                contentDescription = "بستن",
                tint = c.text,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun CashboxBreakdownRow(
    icon: ImageVector,
    stripeColor: Color,
    title: String,
    subtitle: String,
    amount: Long,
    isCredit: Boolean,
    wrapUnitBelow: Boolean = false
) {
    val c = LocalStayarColors.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.bg,
        border = BorderStroke(1.dp, c.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .inlineStartStripe(3.dp, stripeColor, isRtl)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SectionIconBadge(icon = icon, tone = SectionBadgeTone.DEFAULT, size = 28.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            fontWeight = FontWeight.Bold,
                            color = c.text
                        )
                        Text(
                            text = subtitle,
                            style = NumericTextStyle.copy(fontSize = 11.5.sp),
                            color = c.textDim
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    MoneyText(
                        amount = amount,
                        prefixText = if (isCredit) "↑" else "↓",
                        signed = false,
                        colored = false,
                        wrapUnitBelow = wrapUnitBelow,
                        colorOverride = if (isCredit) c.credit else c.debit,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun AttBreakdownPill(
    icon: ImageVector,
    label: String,
    count: Int,
    bg: Color,
    border: Color,
    fg: Color,
    countColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    fontWeight = FontWeight.Bold,
                    color = fg,
                    maxLines = 2
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = ExactMath.toFaDigits(count),
                style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                color = countColor
            )
        }
    }
}

private fun shortRoleLabel(user: DomainUser): String = when (user.type) {
    "master" -> "اوستا"
    "apprentice" -> "شاگرد"
    else -> user.role.ifBlank { "سایر" }
}
