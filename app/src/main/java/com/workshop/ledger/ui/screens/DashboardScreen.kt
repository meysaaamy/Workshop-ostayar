package com.workshop.ledger.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.AppPrefs
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainPayout
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.Rational
import com.workshop.ledger.domain.StayarDerived
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.ConfirmDialog
import com.workshop.ledger.ui.components.FinanceCharts
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.MoneyText
import com.workshop.ledger.ui.components.PersonDetailSheet
import com.workshop.ledger.ui.components.ReceiptCardPreviewDialog
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarAnimatedBar
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.StayarPersonAvatar
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.formatCompactMoneyFa
import com.workshop.ledger.ui.components.rememberStayarPulseAlpha
import com.workshop.ledger.ui.components.roleStripeColor
import com.workshop.ledger.ui.components.stayarAnimatedItem
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalPrivacyMode
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarMotionEasing
import com.workshop.ledger.ui.tour.RegisterTourModalOverlay
import com.workshop.ledger.ui.tour.StayarJitTip
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.abs

private fun formatRationalTrimmedFa(r: Rational, maxDecimals: Int = 2): String {
    val raw = r.toDecimalString(maxDecimals)
    val trimmed = if (raw.contains('.')) raw.trimEnd('0').trimEnd('.') else raw
    val nonEmpty = if (trimmed.isEmpty()) "0" else trimmed
    return ExactMath.toFaDigits(nonEmpty.replace('.', '٫'))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    agg: ProjectAggregate,
    R: StayarEngine.ComputeResult,
    appPrefs: AppPrefs,
    dashboardWindow: String = "period",
    isExpandedWidth: Boolean,
    onNavigate: (NavKey) -> Unit,
    onRequestUnlock: () -> Unit,
    vm: StayarViewModel,
    preResolved: StayarEngine.ResolvedAttendance? = null
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val privacyMode = LocalPrivacyMode.current

    var kpiDetail by remember { mutableStateOf<KpiDetailSpec?>(null) }
    var cashflowDrillDate by remember { mutableStateOf<String?>(null) }
    var categoryDrillName by remember { mutableStateOf<String?>(null) }
    var manDaysDrillDate by remember { mutableStateOf<String?>(null) }
    var confirmSettleMaster by remember { mutableStateOf<StayarEngine.MasterAccountResult?>(null) }
    var inspectUser by remember { mutableStateOf<DomainUser?>(null) }
    var receiptCardTarget by remember { mutableStateOf<DomainPayout?>(null) }

    val isProjectEmpty = remember(agg) {
        agg.attendance.none { it.voidedAt == null } &&
            agg.expenses.none { it.voidedAt == null } &&
            agg.receipts.none { it.voidedAt == null } &&
            agg.payouts.none { it.voidedAt == null }
    }

    val anchorIso = remember(agg, R.range) {
        when {
            R.range.to.isNotBlank() && JalaliCalendar.isValidGregIso(R.range.to) -> R.range.to
            else -> JalaliCalendar.todayGregIso()
        }
    }

    val deltaWins = remember(dashboardWindow, anchorIso, R.range) {
        StayarDerived.deltaWindows(dashboardWindow, anchorIso, R.range)
    }

    // Narrow compute keys: extras-only aggregate copies (audit/attachments/periods/plans) must not
    // re-run financial compute, and synchronous remember guarantees no stale window numbers are shown.
    val windowedR = remember(
        agg.project, agg.users, agg.wages, agg.attendance, agg.categories,
        agg.expenses, agg.receipts, agg.payouts, agg.transfers, agg.adjustments,
        R, dashboardWindow, deltaWins, preResolved
    ) {
        if (dashboardWindow == "period" || deltaWins == null) {
            R
        } else {
            StayarEngine.compute(agg = agg, overrideRange = deltaWins.current, preResolved = preResolved)
        }
    }

    val previousWindowR = remember(
        agg.project, agg.users, agg.wages, agg.attendance, agg.categories,
        agg.expenses, agg.receipts, agg.payouts, agg.transfers, agg.adjustments,
        dashboardWindow, deltaWins, preResolved
    ) {
        if (deltaWins == null) null
        else StayarEngine.compute(agg = agg, overrideRange = deltaWins.previous, preResolved = preResolved)
    }

    val effectiveFrom = remember(windowedR.range, R.range, agg.project.rangeFrom) {
        windowedR.range.from.ifBlank { R.range.from.ifBlank { agg.project.rangeFrom } }
    }

    val mastersShareTotal = remember(windowedR.masters) {
        windowedR.masters.sumOf { it.share }
    }

    val profitDeltaPct = remember(windowedR.profit, previousWindowR) {
        previousWindowR?.let {
            StayarDerived.periodDelta(windowedR.profit, it.profit).pct?.toInt()?.coerceIn(-999, 999)
        }
    }
    val workersDeltaPct = remember(windowedR.unpaidWages, previousWindowR) {
        previousWindowR?.let {
            StayarDerived.periodDelta(windowedR.unpaidWages, it.unpaidWages).pct?.toInt()?.coerceIn(-999, 999)
        }
    }
    val mastersDeltaPct = remember(mastersShareTotal, previousWindowR) {
        previousWindowR?.let { prev ->
            val prevMasters = prev.masters.sumOf { it.share }
            StayarDerived.periodDelta(mastersShareTotal, prevMasters).pct?.toInt()?.coerceIn(-999, 999)
        }
    }

    val showBackupNag = remember(appPrefs) {
        val now = System.currentTimeMillis()
        appPrefs.lastExport == null && appPrefs.lastBackupAt == null && (appPrefs.nagUntil == null || appPrefs.nagUntil!! < now)
    }

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Header Card ("داشبورد مالی پروژه" + Date Range + Week/Month/Period Tabs + Blueprint Decor)
        item {
            StayarCard(
                showBlueprintCorner = true,
                cornerVariant = HeroCornerVariant.BLUEPRINT,
                showBlueprintRuler = true,
                borderColor = c.border,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        SectionIconBadge(
                            icon = StayarIcons.Blueprint,
                            contentDescription = null,
                            tone = SectionBadgeTone.DEFAULT,
                            size = 42.dp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "داشبورد مالی پروژه",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.5.sp,
                                    lineHeight = 22.sp
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = c.text
                            )
                            val rangeSubText = if (effectiveFrom.isNotBlank()) {
                                "بازه ${JalaliCalendar.formatJalaliDisplay(effectiveFrom)} تا ${JalaliCalendar.formatJalaliDisplay(anchorIso)}"
                            } else {
                                "تا ${JalaliCalendar.formatJalaliDisplay(anchorIso)}"
                            }
                            AnimatedContent(
                                targetState = rangeSubText,
                                transitionSpec = {
                                    if (a11y.reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                                    else fadeIn(tween(190, easing = StayarMotionEasing)) togetherWith fadeOut(tween(140))
                                },
                                label = "dash_range_subtitle"
                            ) { txt ->
                                Text(
                                    text = txt,
                                    style = NumericTextStyle.copy(fontSize = 12.sp),
                                    fontWeight = FontWeight.Medium,
                                    color = c.textDim
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = c.bgElev2,
                        border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, c.borderStrong),
                        modifier = Modifier.testTag("dashboard_period_tabs")
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            listOf("week" to "هفته", "month" to "ماه", "period" to "دوره").forEach { (key, label) ->
                                val selected = dashboardWindow == key
                                val segBg by animateColorAsState(
                                    targetValue = if (selected) c.primaryBg else Color.Transparent,
                                    animationSpec = if (a11y.reduceMotion) snap() else tween(200, easing = StayarMotionEasing),
                                    label = "dash_win_bg_$key"
                                )
                                val segText by animateColorAsState(
                                    targetValue = if (selected) c.primaryInk else c.text,
                                    animationSpec = if (a11y.reduceMotion) snap() else tween(200, easing = StayarMotionEasing),
                                    label = "dash_win_txt_$key"
                                )
                                Surface(
                                    onClick = { vm.setDashboardWindow(key) },
                                    shape = RoundedCornerShape(7.dp),
                                    color = segBg,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .testTag("dash_period_$key")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = segText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Dismissible Dashed JIT Tip (auto-hides during active tour)
        item(key = "dash_jit_tip") {
            val tourState by vm.tourState.collectAsStateWithLifecycle()
            StayarJitTip(
                tipId = "dash_charts_tip",
                text = "روی هر کارت شاخص مالی یا نقاط نمودار بزنید تا جزئیات دقیق محاسبه نمایش داده شود.",
                tourActive = tourState.isTourActive,
                seenTips = appPrefs.seenTips,
                onDismiss = { vm.markTipSeen(it) },
                cardTestTag = "dash_jit_tip_card",
                dismissTestTag = "dash_jit_tip_dismiss"
            )
        }

        // Error Banner
        if (windowedR.errors.isNotEmpty()) {
            item(key = "dash_error_banner") {
                val errPulse = rememberStayarPulseAlpha(enabled = true, minAlpha = 0.45f, maxAlpha = 1f, durationMs = 1350)
                StayarCard(
                    borderColor = c.danger,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(stayarAnimatedItem(a11y.reduceMotion))
                        .stayarStaggerAppear(key = "dash_err_${windowedR.errors.size}", index = 0)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = StayarIcons.LottieAlert,
                            contentDescription = "هشدار محاسباتی",
                            tint = c.danger,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { alpha = errPulse }
                        )
                        Text(
                            text = buildString {
                                append(windowedR.errors.first())
                                if (windowedR.errors.size > 1) {
                                    append(" (و ${ExactMath.toFaDigits(windowedR.errors.size - 1)} مورد دیگر)")
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.text,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onNavigate(NavKey.HEALTH) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = Color.White),
                            modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                        ) {
                            Text("بررسی", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Period Lock Banner
        if (agg.project.locked) {
            item {
                StayarCard(borderColor = c.warn, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "دوره مالی این پروژه قفل شده است؛ ویرایش و حذف مسدود می‌باشد.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.text,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "باز کردن قفل",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.accent,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier
                                .clickable { onRequestUnlock() }
                                .padding(8.dp)
                        )
                    }
                }
            }
        }

        // Backup Nag Banner
        if (showBackupNag) {
            item {
                StayarSubCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "یادآوری پشتیبان: هنوز فایل پشتیبان خارج از برنامه ذخیره نکرده‌اید.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.text
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        OutlinedButton(
                            onClick = { vm.snoozeBackupNag() },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, c.borderStrong),
                            modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                        ) {
                            Text("بعداً", color = c.text)
                        }
                        Button(
                            onClick = { onNavigate(NavKey.SETTINGS) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                            modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                        ) {
                            Text("تهیه پشتیبان", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (isProjectEmpty) {
            item {
                StayarCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "پروژه هنوز داده‌ای ندارد",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.text
                        )
                        Text(
                            text = "برای شروع محاسبه سود کارگاه و دستمزد شاگردان، یکی از گزینه‌های زیر را انتخاب کنید:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textDim,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onNavigate(NavKey.ATTENDANCE) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = a11y.minTouchTarget)
                            ) {
                                Text("شروع حضور و غیاب", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            }
                            OutlinedButton(
                                onClick = { vm.createSampleProjectAndSwitch() },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, c.borderStrong),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = a11y.minTouchTarget)
                            ) {
                                Text("ساخت پروژه نمونه", color = c.text, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                            }
                        }
                        OutlinedButton(
                            onClick = { onNavigate(NavKey.GUIDE) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, c.borderStrong),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = a11y.minTouchTarget)
                        ) {
                            Text("آموزش گام‌به‌گام", color = c.text, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            val openProfitDetail = {
                kpiDetail = KpiDetailSpec(
                    title = "مانده قابل تقسیم (سود خالص)",
                    formula = if (windowedR.profitBasis == "commitment") {
                        "واریزی − هزینه مشترک − کل دستمزد استحقاقی − پاداش اوستا + جریمه اوستا"
                    } else {
                        "واریزی − هزینه مشترک − پرداختی‌های نقدی − مساعده پرسنل − پاداش اوستا + جریمه اوستا"
                    },
                    amount = windowedR.profit,
                    rows = buildList {
                        add("کل دریافتی‌های تسهیم‌شده" to windowedR.totalReceipts)
                        add("مخارج مشترک کارگاه" to -windowedR.sharedExpenses)
                        add(
                            (if (windowedR.profitBasis == "commitment") "کل دستمزد استحقاقی پرسنل" else "پرداختی‌های نقدی پرسنل") to
                                (if (windowedR.profitBasis == "commitment") -windowedR.totalWages else -(windowedR.totalCashPayouts + windowedR.staffAssistance))
                        )
                        if (windowedR.masterJobPayouts > 0L) {
                            add("پرداختی از روی کار به اوستاها" to -windowedR.masterJobPayouts)
                        }
                        add("تعدیلات اوستاها (پاداش/جریمه)" to (windowedR.masterPenalty - windowedR.masterBonus))
                    },
                    targetNav = NavKey.SETTLEMENT
                )
            }

            val openWorkersDetail = {
                kpiDetail = KpiDetailSpec(
                    title = "جزئیات بدهی به شاگردان و پرسنل",
                    formula = "دستمزد تعهدی پرسنل − پرداختی‌های انجام‌شده",
                    amount = windowedR.unpaidWages,
                    rows = buildList {
                        add("جمع دستمزد تعهدی پرسنل" to windowedR.totalWages)
                        add("پرداختی‌های انجام‌شده" to -(windowedR.totalCashPayouts + windowedR.staffAssistance))
                        windowedR.staff.forEach { s ->
                            add(s.user.name to s.debt)
                        }
                    },
                    targetNav = NavKey.PAYOUTS
                )
            }

            val openMastersDetail = {
                kpiDetail = KpiDetailSpec(
                    title = "جزئیات سهم اوستاها",
                    formula = "تخصیص دقیق مانده قابل تقسیم بر اساس وزن کارکرد اوستاها",
                    amount = mastersShareTotal,
                    rows = windowedR.masters.map { m ->
                        "${m.user.name} (سهم سود)" to m.share
                    },
                    targetNav = NavKey.USERS
                )
            }

            // 3. Negative Masters Alert Panel (when applicable)
            if (windowedR.negativeMasters.isNotEmpty()) {
                item {
                    NegativeMastersAlertCard(
                        negativeMasters = windowedR.negativeMasters,
                        onPayToFund = { confirmSettleMaster = it },
                        onTransferToPeer = { uid, absAmt -> vm.prepareSettleToPeer(uid, absAmt) }
                    )
                }
            }

            // 4. KPI Card 1 (Hero): "مانده قابل تقسیم (سود خالص)"
            item(key = "dash_hero_profit") {
                val profitNeg = windowedR.profit < 0L
                val totalExpShown = windowedR.sharedExpenses + windowedR.personalExpTotal
                val totalOutflow = totalExpShown + windowedR.totalCashPayouts
                val flowDenom = windowedR.totalReceipts + totalOutflow
                val receiptRatio = if (flowDenom <= 0L) 0.5f else {
                    (windowedR.totalReceipts.toFloat() / flowDenom.toFloat()).coerceIn(0.04f, 0.96f)
                }

                StayarCard(
                    onClick = openProfitDetail,
                    borderColor = c.border,
                    startStripeColor = if (profitNeg) c.debitAccent else c.creditBorder,
                    showBlueprintCorner = true,
                    cornerVariant = HeroCornerVariant.BLUEPRINT,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(stayarAnimatedItem(a11y.reduceMotion))
                        .stayarStaggerAppear(key = "dash_${agg.project.id}", index = 0)
                        .testTag("kpi_profit_card")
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
                            SectionIconBadge(
                                icon = StayarIcons.PlumbBob,
                                contentDescription = null,
                                tone = if (profitNeg) SectionBadgeTone.DEBIT else SectionBadgeTone.CREDIT,
                                size = 28.dp
                            )
                            Text(
                                text = "مانده قابل تقسیم (سود خالص)",
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                                fontWeight = FontWeight.Bold,
                                color = c.textDim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (profitDeltaPct != null) {
                                KpiDeltaBadge(percent = profitDeltaPct, positiveIsGood = true, privacyMode = privacyMode)
                            }
                            Icon(
                                imageVector = StayarIcons.ChevronLeft,
                                contentDescription = null,
                                tint = c.textMute,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    MoneyText(
                        amount = abs(windowedR.profit),
                        prefixText = if (profitNeg) "↓" else "↑",
                        colorOverride = if (profitNeg) c.debit else c.credit,
                        compact = true,
                        withUnit = true,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    // Ratio Bar (aligned to inline-start in RTL)
                    StayarAnimatedBar(
                        fraction = receiptRatio,
                        fillColor = c.creditBorder,
                        trackColor = c.debitTint,
                        height = 7.dp
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = c.creditTint,
                            border = BorderStroke(1.dp, c.creditBorder.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = StayarIcons.ReceiptTray,
                                    contentDescription = null,
                                    tint = c.credit,
                                    modifier = Modifier.size(14.dp)
                                )
                                val recTxt = if (privacyMode) "•••" else "${formatCompactMoneyFa(windowedR.totalReceipts)} تومان"
                                Text(
                                    text = "دریافتی: $recTxt",
                                    style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                    color = c.credit
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = c.debitTint,
                            border = BorderStroke(1.dp, c.debitAccent.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = StayarIcons.ExpenseVoucher,
                                    contentDescription = null,
                                    tint = c.debit,
                                    modifier = Modifier.size(14.dp)
                                )
                                val expTxt = if (privacyMode) "•••" else "${formatCompactMoneyFa(totalExpShown)} تومان"
                                Text(
                                    text = "مخارج: $expTxt",
                                    style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                    color = c.debit
                                )
                            }
                        }
                    }
                }
            }

            // 5. Secondary KPI Cards ("بدهی به پرسنل" & "سهم اوستاها")
            item(key = "dash_secondary_kpis") {
                val kpiModifier = Modifier
                    .then(stayarAnimatedItem(a11y.reduceMotion))
                    .stayarStaggerAppear(key = "dash_${agg.project.id}", index = 1)
                if (isExpandedWidth) {
                    Row(
                        modifier = kpiModifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WorkersDebtKpiCard(
                            unpaidWages = windowedR.unpaidWages,
                            totalWages = windowedR.totalWages,
                            deltaPct = workersDeltaPct,
                            privacyMode = privacyMode,
                            onClick = openWorkersDetail,
                            modifier = Modifier.weight(1f)
                        )
                        MastersShareKpiCard(
                            mastersShareTotal = mastersShareTotal,
                            activeMastersCount = windowedR.masters.size,
                            deltaPct = mastersDeltaPct,
                            privacyMode = privacyMode,
                            onClick = openMastersDetail,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(
                        modifier = kpiModifier,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WorkersDebtKpiCard(
                            unpaidWages = windowedR.unpaidWages,
                            totalWages = windowedR.totalWages,
                            deltaPct = workersDeltaPct,
                            privacyMode = privacyMode,
                            onClick = openWorkersDetail,
                            modifier = Modifier.fillMaxWidth()
                        )
                        MastersShareKpiCard(
                            mastersShareTotal = mastersShareTotal,
                            activeMastersCount = windowedR.masters.size,
                            deltaPct = mastersDeltaPct,
                            privacyMode = privacyMode,
                            onClick = openMastersDetail,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 6. Custom Interactive Patterned Charts
            item(key = "dash_charts") {
                FinanceCharts(
                    result = windowedR,
                    isExpandedWidth = isExpandedWidth,
                    agg = agg,
                    dashboardWindow = dashboardWindow,
                    onDrillCashflowDay = { iso -> cashflowDrillDate = iso },
                    onDrillCategory = { catName -> categoryDrillName = catName },
                    onDrillManDays = { iso -> manDaysDrillDate = iso },
                    onInspectUser = { u ->
                        vm.recordTutorialSignal("person_detail_opened")
                        inspectUser = u
                    },
                    modifier = Modifier
                        .then(stayarAnimatedItem(a11y.reduceMotion))
                        .stayarStaggerAppear(key = "dash_${agg.project.id}", index = 2)
                )
            }

            // 7. Worked Days Summary & Editable Total Project Working Days Card
            item {
                DashboardWorkedDaysCard(
                    agg = agg,
                    windowedRange = windowedR.range,
                    plannedWorkDays = appPrefs.plannedWorkDaysByProject[agg.project.id],
                    isLocked = agg.project.locked,
                    onSavePlannedDays = { days -> vm.setProjectPlannedWorkDays(agg.project.id, days) },
                    onInspectUser = { u ->
                        vm.recordTutorialSignal("person_detail_opened")
                        inspectUser = u
                    }
                )
            }

            // 8. Masters Balance Card ("تراز اوستاها (محاسبه دقیق موتور)")
            if (windowedR.masters.isNotEmpty()) {
                item(key = "dash_masters_balance") {
                    StayarCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(stayarAnimatedItem(a11y.reduceMotion))
                            .stayarStaggerAppear(key = "dash_${agg.project.id}", index = 4)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SectionIconBadge(
                                icon = StayarIcons.Helmet,
                                contentDescription = null,
                                tone = SectionBadgeTone.GOLD,
                                size = 30.dp
                            )
                            Text(
                                text = "تراز اوستاها (محاسبه دقیق موتور)",
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                                fontWeight = FontWeight.ExtraBold,
                                color = c.text
                            )
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            windowedR.masters.forEachIndexed { idx, m ->
                                val pctNum = (m.percent.toDecimalString(1).toFloatOrNull() ?: 0f).coerceIn(0f, 100f)
                                val barFrac = pctNum / 100f
                                val balNeg = m.finalBalance < 0L
                                Surface(
                                    onClick = {
                                        vm.recordTutorialSignal("person_detail_opened")
                                        inspectUser = m.user
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = a11y.minTouchTarget)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            StayarPersonAvatar(
                                                name = m.user.name,
                                                userType = "master",
                                                size = 30.dp
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = m.user.name,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                                        fontWeight = FontWeight.Bold,
                                                        color = c.text
                                                    )
                                                    val pctLabel = if (privacyMode) "•••" else "${formatRationalTrimmedFa(m.percent, 1)}٪"
                                                    Text(
                                                        text = "(${formatRationalTrimmedFa(m.days, 2)} روز · $pctLabel)",
                                                        style = NumericTextStyle.copy(fontSize = 12.sp),
                                                        color = c.textDim
                                                    )
                                                }
                                                StayarAnimatedBar(
                                                    fraction = barFrac,
                                                    fillColor = c.brandGold,
                                                    trackColor = c.bgElev2,
                                                    height = 5.dp
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        MoneyText(
                                            amount = abs(m.finalBalance),
                                            prefixText = if (balNeg) "↓" else "↑",
                                            colorOverride = if (balNeg) c.debit else c.credit,
                                            withUnit = true,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (idx < windowedR.masters.lastIndex) {
                                    HorizontalDivider(color = c.border.copy(alpha = 0.65f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    RegisterTourModalOverlay(
        active = kpiDetail != null ||
            cashflowDrillDate != null ||
            categoryDrillName != null ||
            manDaysDrillDate != null ||
            confirmSettleMaster != null ||
            inspectUser != null ||
            receiptCardTarget != null
    )

    kpiDetail?.let { spec ->
        KpiDetailDialog(
            spec = spec,
            onDismiss = { kpiDetail = null },
            onNavigateToRecords = { nav -> onNavigate(nav) }
        )
    }

    cashflowDrillDate?.let { dIso ->
        CashflowDayDrilldownDialog(
            dateIso = dIso,
            agg = agg,
            onDismiss = { cashflowDrillDate = null },
            onNavigateReceipts = { onNavigate(NavKey.RECEIPTS) },
            onNavigateExpenses = { onNavigate(NavKey.EXPENSES) }
        )
    }

    categoryDrillName?.let { catName ->
        CategoryExpenseDrilldownDialog(
            categoryName = catName,
            agg = agg,
            range = windowedR.range,
            onDismiss = { categoryDrillName = null },
            onFilterInExpenses = { catId -> vm.openExpensesFilteredByCategory(catId) }
        )
    }

    manDaysDrillDate?.let { dIso ->
        ManDaysDrilldownDialog(
            dateIso = dIso,
            agg = agg,
            onDismiss = { manDaysDrillDate = null },
            onNavigateAttendance = { iso -> vm.openAttendanceOnDate(iso) }
        )
    }

    confirmSettleMaster?.let { nm ->
        val amt = -nm.finalBalance
        ConfirmDialog(
            title = "پرداخت به صندوق",
            message = "آیا تسویه نقدی مانده منفی «${nm.user.name}» به مبلغ ${ExactMath.formatMoneyFa(amt)} تومان به صندوق ثبت شود؟",
            confirmText = "بله، ثبت تسویه نقدی",
            onCancel = { confirmSettleMaster = null },
            onConfirm = {
                confirmSettleMaster = null
                vm.settleNegativeMasterToFund(nm.user.id, amt)
            }
        )
    }

    inspectUser?.let { u ->
        PersonDetailSheet(
            user = u,
            agg = agg,
            result = windowedR,
            onDismiss = { inspectUser = null },
            onQuickPayout = {
                inspectUser = null
                onNavigate(NavKey.PAYOUTS)
            },
            onQuickAdvance = {
                inspectUser = null
                onNavigate(NavKey.PAYOUTS)
            },
            onPrintReceiptCard = { payout ->
                inspectUser = null
                vm.recordTutorialSignal("receipt_card_opened")
                receiptCardTarget = payout
            },
            onExportStatement = {
                inspectUser = null
                onNavigate(NavKey.REPORTS)
            }
        )
    }

    receiptCardTarget?.let { p ->
        ReceiptCardPreviewDialog(
            payout = p,
            agg = agg,
            result = windowedR,
            onDismiss = { receiptCardTarget = null }
        )
    }
}

@Composable
private fun WorkersDebtKpiCard(
    unpaidWages: Long,
    totalWages: Long,
    deltaPct: Int?,
    privacyMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    StayarCard(
        onClick = onClick,
        borderColor = c.border,
        modifier = modifier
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
                SectionIconBadge(
                    icon = StayarIcons.CrewUsers,
                    contentDescription = null,
                    tone = SectionBadgeTone.DEBIT,
                    size = 26.dp
                )
                Text(
                    text = "بدهی به پرسنل",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                    fontWeight = FontWeight.Bold,
                    color = c.textDim
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (deltaPct != null) {
                    KpiDeltaBadge(percent = deltaPct, positiveIsGood = false, privacyMode = privacyMode)
                }
                Icon(
                    imageVector = StayarIcons.ChevronLeft,
                    contentDescription = null,
                    tint = c.textMute,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        MoneyText(
            amount = abs(unpaidWages),
            prefixText = "↓",
            colorOverride = c.debit,
            compact = true,
            withUnit = true,
            fontSize = 19.sp,
            fontWeight = FontWeight.ExtraBold
        )
        val totalTxt = if (privacyMode) "•••" else "${formatCompactMoneyFa(totalWages)} تومان"
        Text(
            text = "دستمزد تعهدی: $totalTxt",
            style = NumericTextStyle.copy(fontSize = 12.sp),
            color = c.textDim
        )
    }
}

@Composable
private fun MastersShareKpiCard(
    mastersShareTotal: Long,
    activeMastersCount: Int,
    deltaPct: Int?,
    privacyMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val neg = mastersShareTotal < 0L
    StayarCard(
        onClick = onClick,
        borderColor = c.border,
        modifier = modifier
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
                SectionIconBadge(
                    icon = StayarIcons.Helmet,
                    contentDescription = null,
                    tone = SectionBadgeTone.GOLD,
                    size = 26.dp
                )
                Text(
                    text = "سهم اوستاها",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                    fontWeight = FontWeight.Bold,
                    color = c.textDim
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (deltaPct != null) {
                    KpiDeltaBadge(percent = deltaPct, positiveIsGood = true, privacyMode = privacyMode)
                }
                Icon(
                    imageVector = StayarIcons.ChevronLeft,
                    contentDescription = null,
                    tint = c.textMute,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        MoneyText(
            amount = abs(mastersShareTotal),
            prefixText = if (neg) "↓" else "↑",
            colorOverride = if (neg) c.debit else c.credit,
            compact = true,
            withUnit = true,
            fontSize = 19.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = "${ExactMath.toFaDigits(activeMastersCount)} اوستا فعال · لمس برای فرمول",
            style = NumericTextStyle.copy(fontSize = 12.sp),
            color = c.textDim
        )
    }
}

@Composable
private fun KpiDeltaBadge(
    percent: Int,
    positiveIsGood: Boolean,
    privacyMode: Boolean
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val isUp = percent >= 0
    val isGood = if (positiveIsGood) isUp else !isUp
    val tint by animateColorAsState(
        targetValue = if (isGood) c.credit else c.debit,
        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
        label = "delta_tint"
    )
    val bg by animateColorAsState(
        targetValue = if (isGood) c.creditTint else c.debitTint,
        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
        label = "delta_bg"
    )
    val border by animateColorAsState(
        targetValue = if (isGood) c.creditBorder else c.debitAccent,
        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
        label = "delta_border"
    )
    val sign = if (percent > 0) "+" else if (percent < 0) "−" else ""
    val txt = if (privacyMode) "••" else "$sign${ExactMath.toFaDigits(abs(percent))}٪"

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, border.copy(alpha = 0.55f))
    ) {
        AnimatedContent(
            targetState = Pair(isUp, txt),
            transitionSpec = {
                StayarMotion.popEnter(a11y.reduceMotion) togetherWith StayarMotion.popExit(a11y.reduceMotion)
            },
            label = "kpi_delta_badge"
        ) { (upState, badgeTxt) ->
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = if (upState) StayarIcons.TrendUp else StayarIcons.TrendDown,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = badgeTxt,
                    style = NumericTextStyle.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textDirection = TextDirection.Ltr
                    ),
                    color = tint
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DashboardWorkedDaysCard(
    agg: ProjectAggregate,
    windowedRange: com.workshop.ledger.domain.DateRangeFilter,
    plannedWorkDays: Int?,
    isLocked: Boolean,
    onSavePlannedDays: (Int?) -> Unit,
    onInspectUser: (DomainUser) -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val workedCalendarDays = remember(agg, windowedRange) {
        StayarDerived.countWorkedCalendarDays(agg, windowedRange)
    }
    val personRows = remember(agg, windowedRange) {
        val activeUsers = agg.users
            .filter { it.deletedAt == null }
            .sortedWith(
                compareBy<DomainUser> { DomainConstants.TYPE_ORDER[it.type] ?: 9 }
                    .thenBy { it.createdAt }
                    .thenBy { it.id }
            )
        val totals = StayarDerived.personTotals(agg, range = windowedRange).associateBy { it.userId }
        activeUsers.mapNotNull { u ->
            val t = totals[u.id] ?: return@mapNotNull null
            Triple(u, t.personDays, t.overtimeHours)
        }
    }
    val totalManDays = remember(personRows) {
        personRows.fold(Rational.ZERO) { acc, row -> acc + row.second }
    }
    val maxPersonDaysFloat = remember(personRows) {
        personRows.maxOfOrNull { it.second.toDecimalString(2).toFloatOrNull() ?: 0f }?.coerceAtLeast(1f) ?: 1f
    }
    var plannedInput by remember(agg.project.id, plannedWorkDays) {
        mutableStateOf(plannedWorkDays?.let { ExactMath.toFaDigits(it) }.orEmpty())
    }
    var highlightedUid by remember(agg.project.id) { mutableStateOf<String?>(null) }

    val progressRatio = if (plannedWorkDays != null && plannedWorkDays > 0) {
        (workedCalendarDays.toFloat() / plannedWorkDays.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }

    StayarCard(
        modifier = Modifier
            .fillMaxWidth()
            .stayarStaggerAppear(key = "dash_${agg.project.id}", index = 3)
            .testTag("dashboard_workdays_card")
    ) {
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
                    icon = StayarIcons.CalendarCheck,
                    contentDescription = null,
                    tone = SectionBadgeTone.DEFAULT,
                    size = 30.dp
                )
                Text(
                    text = "روزهای کارکرد و کل روزهای کاری کار",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = c.bgElev,
                border = BorderStroke(1.dp, c.borderStrong.copy(alpha = 0.45f))
            ) {
                Text(
                    text = "مجموع نفر-روز: ${formatRationalTrimmedFa(totalManDays, 2)}",
                    style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                    color = c.text,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Summary Gray Box
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = c.bgElev2,
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "روزهای کاری ثبت‌شده",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                        color = c.textDim
                    )
                    Text(
                        text = "${ExactMath.toFaDigits(workedCalendarDays)} روز",
                        style = NumericTextStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold),
                        color = c.text
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "تعداد کل روزهای کاری کار",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                        color = c.textDim
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = c.bgElev,
                            border = BorderStroke(1.dp, c.borderStrong.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .width(126.dp)
                                .heightIn(min = 42.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                if (plannedInput.isEmpty()) {
                                    Text(
                                        text = "مثلاً ۳۰",
                                        style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                        color = c.textMute,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                BasicTextField(
                                    value = plannedInput,
                                    onValueChange = { raw ->
                                        val en = ExactMath.toEnDigits(raw).filter { it.isDigit() }.take(4)
                                        plannedInput = if (en.isEmpty()) "" else ExactMath.toFaDigits(en)
                                    },
                                    enabled = !isLocked,
                                    singleLine = true,
                                    textStyle = NumericTextStyle.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.text,
                                        textAlign = TextAlign.Center
                                    ),
                                    cursorBrush = SolidColor(c.accent),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dashboard_planned_days_input")
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                val parsed = ExactMath.toEnDigits(plannedInput).toIntOrNull()
                                onSavePlannedDays(parsed)
                            },
                            enabled = !isLocked,
                            shape = RoundedCornerShape(999.dp),
                            color = c.bgElev,
                            border = BorderStroke(1.dp, c.borderStrong.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .testTag("dashboard_planned_days_save")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = StayarIcons.Check,
                                    contentDescription = null,
                                    tint = c.text,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "ثبت",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = c.text
                                )
                            }
                        }
                    }
                }
            }
        }

        if (progressRatio != null && plannedWorkDays != null) {
            val pct = (progressRatio * 100f).toInt().coerceIn(0, 100)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "پیشرفت روزهای کاری پروژه",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textDim
                    )
                    Text(
                        text = "${ExactMath.toFaDigits(workedCalendarDays)} از ${ExactMath.toFaDigits(plannedWorkDays)} روز (${ExactMath.toFaDigits(pct)}٪)",
                        style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold),
                        color = c.text
                    )
                }
                StayarAnimatedBar(
                    fraction = progressRatio,
                    fillColor = c.brandGold,
                    trackColor = c.bgElev2,
                    height = 6.dp
                )
            }
        }

        if (personRows.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                personRows.forEachIndexed { idx, (u, daysRat, otRat) ->
                    val daysFloat = daysRat.toDecimalString(2).toFloatOrNull() ?: 0f
                    val barFrac = (daysFloat / maxPersonDaysFloat).coerceIn(0f, 1f)
                    val roleColor = roleStripeColor(u.type, c.isSunMode, c.text)
                    val roleTitle = when (u.type) {
                        "master" -> "اوستا"
                        "apprentice" -> "شاگرد"
                        else -> "سایر"
                    }
                    val isHi = highlightedUid == u.id
                    val rowBg by animateColorAsState(
                        targetValue = if (isHi) c.bgElev2 else Color.Transparent,
                        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                        label = "dash_person_bg_${u.id}"
                    )

                    Surface(
                        onClick = {
                            highlightedUid = u.id
                            onInspectUser(u)
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = rowBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = a11y.minTouchTarget)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                StayarPersonAvatar(
                                    name = u.name,
                                    userType = u.type,
                                    size = 28.dp
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = u.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = c.text
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = c.bgElev,
                                            border = BorderStroke(1.dp, c.borderStrong.copy(alpha = 0.45f))
                                        ) {
                                            Text(
                                                text = roleTitle,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                                color = c.textDim,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                            )
                                        }
                                        if (otRat.isPositive()) {
                                            Text(
                                                text = "▲ ${formatRationalTrimmedFa(otRat, 1)} س اضافه‌کاری",
                                                style = NumericTextStyle.copy(fontSize = 11.sp),
                                                color = c.textDim
                                            )
                                        }
                                    }
                                    StayarAnimatedBar(
                                        fraction = barFrac,
                                        fillColor = roleColor,
                                        trackColor = c.bgElev2,
                                        height = 5.dp
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "${formatRationalTrimmedFa(daysRat, 2)} روز",
                                style = NumericTextStyle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                color = c.text
                            )
                        }
                    }
                    if (idx < personRows.lastIndex) {
                        HorizontalDivider(color = c.border.copy(alpha = 0.65f))
                    }
                }
            }
        }
    }
}
