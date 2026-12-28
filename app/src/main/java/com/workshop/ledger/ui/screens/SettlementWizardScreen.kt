package com.workshop.ledger.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workshop.ledger.domain.DateRangeFilter
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.domain.StayarHealthAndSettlement
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.ConfirmDialog
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.MoneyText
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarAnimatedBar
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarCounterRoll
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.stayarAnimatedItem
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.export.StayarExportShareHelper
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarGradients
import com.workshop.ledger.ui.tour.RegisterTourModalOverlay
import com.workshop.ledger.ui.tour.StayarJitTip
import com.workshop.ledger.ui.tour.TourTargets
import com.workshop.ledger.ui.tour.tourTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettlementWizardScreen(
    agg: ProjectAggregate,
    onNavigate: (NavKey) -> Unit,
    onRequestUnlock: () -> Unit,
    vm: StayarViewModel,
    preResolved: StayarEngine.ResolvedAttendance? = null
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val chromeState by vm.chromeState.collectAsStateWithLifecycle()
    val customHolidays = chromeState.appPrefs.customHolidays

    var step by rememberSaveable(agg.project.id) { mutableIntStateOf(1) }
    var selectedPeriodId by rememberSaveable(agg.project.id) {
        mutableStateOf(agg.periods.firstOrNull()?.id)
    }
    LaunchedEffect(agg.periods) {
        if (selectedPeriodId == null && agg.periods.isNotEmpty()) {
            selectedPeriodId = agg.periods.first().id
        } else if (selectedPeriodId != null && agg.periods.none { it.id == selectedPeriodId }) {
            selectedPeriodId = agg.periods.firstOrNull()?.id
        }
    }
    val selectedPeriod = remember(agg.periods, selectedPeriodId) {
        agg.periods.find { it.id == selectedPeriodId }
    }

    var wizFrom by rememberSaveable(agg.project.id) { mutableStateOf(agg.project.rangeFrom) }
    var wizTo by rememberSaveable(agg.project.id) { mutableStateOf(agg.project.rangeTo) }
    var wizBasis by rememberSaveable(agg.project.id) {
        mutableStateOf(if (agg.project.profitBasis == "commitment") "commitment" else "cash")
    }
    var planMethod by rememberSaveable(agg.project.id) { mutableStateOf("peer") }
    var lockAfter by rememberSaveable(agg.project.id) { mutableStateOf(false) }
    var confirmCommitWithLock by remember { mutableStateOf(false) }
    var confirmUnlockSelectedPeriod by remember { mutableStateOf(false) }
    val negChoices = remember(agg.project.id) { mutableStateMapOf<String, String>() }

    val usersById = remember(agg.users) { agg.users.associateBy { it.id } }

    val previewAgg = remember(agg, wizFrom, wizTo, wizBasis) {
        agg.copy(
            project = agg.project.copy(
                rangeFrom = wizFrom,
                rangeTo = wizTo,
                profitBasis = wizBasis
            )
        )
    }
    val previewPreResolved = remember(previewAgg.attendance, previewAgg.users, previewAgg.project, preResolved) {
        if (preResolved != null && !preResolved.isRangeFiltered) {
            preResolved
        } else {
            val params = StayarEngine.makeParamsSnapshot(previewAgg.project, previewAgg.users)
            StayarEngine.resolveAttendance(
                attendance = previewAgg.attendance,
                personOrder = StayarEngine.personOrder(params),
                filterRange = false
            )
        }
    }
    val previewR = remember(previewAgg, wizFrom, wizTo, previewPreResolved) {
        StayarEngine.compute(
            agg = previewAgg,
            overrideRange = DateRangeFilter(wizFrom, wizTo),
            preResolved = previewPreResolved
        )
    }
    val health = remember(previewAgg, previewR, previewPreResolved) {
        StayarHealthAndSettlement.sanityCheckV2(
            agg = previewAgg,
            computed = previewR,
            preResolved = previewPreResolved
        ).toSanityCheckReport()
    }
    val topPeerMaster = remember(previewR.masters) {
        previewR.masters.filter { it.finalBalance > 0L }.maxByOrNull { it.finalBalance }
    }

    // Active v2 plan + stale check via computeBasis & basisFingerprint
    val activePlan = remember(agg.plans, selectedPeriodId) {
        val pid = selectedPeriodId
        agg.plans
            .filter { p -> (pid == null || p.periodId == pid) && p.supersededBy == null }
            .maxByOrNull { it.createdAt }
    }
    val liveFingerprint = remember(previewAgg, wizFrom, wizTo) {
        val range = DateRangeFilter(wizFrom, wizTo)
        val params = StayarEngine.makeParamsSnapshot(previewAgg.project, previewAgg.users)
        val basisRes = StayarHealthAndSettlement.computeBasis(previewAgg, range, params)
        StayarHealthAndSettlement.basisFingerprint(basisRes, range, params)
    }
    val isPlanStale = remember(activePlan, liveFingerprint) {
        activePlan != null && activePlan.basisFingerprint != liveFingerprint
    }
    val planWarnings = remember(previewAgg, wizFrom, wizTo, planMethod, activePlan) {
        val range = DateRangeFilter(wizFrom, wizTo)
        val params = StayarEngine.makeParamsSnapshot(previewAgg.project, previewAgg.users)
        val basisRes = StayarHealthAndSettlement.computeBasis(previewAgg, range, params)
        StayarHealthAndSettlement.planSettlement(
            projectId = previewAgg.project.id,
            periodId = selectedPeriodId ?: "default",
            planId = activePlan?.id ?: "preview",
            basisResult = basisRes,
            range = range,
            params = params,
            method = planMethod
        ).warnings
    }

    var pendingCsvBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingCsvName by remember { mutableStateOf("stayar-financial.csv") }
    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val bytes = pendingCsvBytes
        pendingCsvBytes = null
        if (uri != null && bytes != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) { StayarExportShareHelper.writeBytesToUri(context, uri, bytes) }
                }.onSuccess {
                    vm.showToast("فایل CSV گزارش جامع مالی ذخیره شد")
                }.onFailure { err ->
                    vm.showToast(err.message ?: "خطا در ذخیره فایل CSV", isError = true)
                }
            }
        }
    }

    val performCommit: () -> Unit = {
        vm.commitSettlementWizard(
            profitBasis = wizBasis,
            rangeFrom = wizFrom,
            rangeTo = wizTo,
            negChoices = negChoices.toMap(),
            previewR = previewR,
            lockPeriod = lockAfter
        )
    }

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Bauhaus Settlement Header Banner
        item {
            StayarCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundBrush = StayarGradients.heroBannerBrush(c),
                showBlueprintCorner = true,
                cornerVariant = HeroCornerVariant.SETTLEMENT,
                showBlueprintRuler = true
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionIconBadge(
                        icon = StayarIcons.Swap,
                        tone = SectionBadgeTone.GOLD,
                        size = 42.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تسویه دوره مالی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.text
                        )
                        Text(
                            text = agg.project.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textDim
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = c.bgElev2,
                        border = BorderStroke(1.dp, c.borderStrong)
                    ) {
                        StayarCounterRoll(value = step) { s ->
                            Text(
                                text = "گام ${ExactMath.toFaDigits(s)} از ۴",
                                style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold),
                                color = c.brandGold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        if (agg.project.locked || selectedPeriod?.status == "locked") {
            item {
                StayarCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = c.danger,
                    startStripeColor = c.danger
                ) {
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
                            SectionIconBadge(
                                icon = StayarIcons.LockFilled,
                                tone = SectionBadgeTone.DEBIT,
                                size = 36.dp
                            )
                            Text(
                                text = DomainConstants.PERIOD_LOCK_MSG,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = c.danger
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        StayarChipButton(
                            onClick = {
                                if (agg.project.locked) onRequestUnlock()
                                else if (selectedPeriod?.status == "locked") confirmUnlockSelectedPeriod = true
                            },
                            borderColor = c.danger,
                            contentColor = c.danger
                        ) {
                            Text("باز کردن قفل", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Period Chips Strip
        if (agg.periods.isNotEmpty()) {
            item {
                StayarCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionIconBadge(icon = StayarIcons.Calendar, tone = SectionBadgeTone.DEFAULT, size = 32.dp)
                        Text("دوره‌های مالی پروژه", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = c.text)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        agg.periods.forEach { p ->
                            val selected = p.id == selectedPeriodId
                            val label = buildString {
                                val f = if (p.rangeFrom.isNotBlank()) JalaliCalendar.formatJalali(p.rangeFrom, "short") else "ابتدا"
                                val t = if (p.rangeTo.isNotBlank()) JalaliCalendar.formatJalali(p.rangeTo, "short") else "امروز"
                                append("$f تا $t")
                                append(" (${DomainStrings.PERIOD_STATUS_LABEL[p.status] ?: p.status})")
                            }
                            Surface(
                                onClick = {
                                    selectedPeriodId = p.id
                                    wizFrom = p.rangeFrom
                                    wizTo = p.rangeTo
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) c.primaryBg else c.bgElev2,
                                border = BorderStroke(1.dp, if (selected) c.primaryBg else c.borderStrong),
                                modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                        color = if (selected) c.primaryInk else c.text
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Architectural Numbered Stepper Header
        item(key = "settlement_stepper") {
            StayarCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        1 to "بازه و سلامت",
                        2 to "پیش‌نمایش تراز",
                        3 to "تسویه منفی‌ها",
                        4 to "خروجی و ثبت"
                    ).forEach { (num, label) ->
                        val active = step == num
                        val done = step > num
                        val pillBg by animateColorAsState(
                            targetValue = when {
                                active -> c.primaryBg
                                done -> c.creditTint
                                else -> c.bgElev2
                            },
                            animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                            label = "wiz_step_bg_$num"
                        )
                        val pillBorder by animateColorAsState(
                            targetValue = when {
                                active -> c.primaryBg
                                done -> c.creditBorder
                                else -> c.border
                            },
                            animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                            label = "wiz_step_border_$num"
                        )
                        val pillText by animateColorAsState(
                            targetValue = when {
                                active -> c.primaryInk
                                done -> c.credit
                                else -> c.textDim
                            },
                            animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                            label = "wiz_step_txt_$num"
                        )
                        Surface(
                            onClick = { step = num },
                            shape = RoundedCornerShape(10.dp),
                            color = pillBg,
                            border = BorderStroke(
                                width = if (active || done) 1.5.dp else a11y.cardBorderWidth,
                                color = pillBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = a11y.minTouchTarget)
                                .testTag("settlement_step_$num")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            when {
                                                active -> c.primaryInk.copy(alpha = 0.16f)
                                                done -> c.credit
                                                else -> c.bgElev
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (done) {
                                        Icon(
                                            imageVector = StayarIcons.Check,
                                            contentDescription = null,
                                            tint = c.onAccent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    } else {
                                        Text(
                                            text = ExactMath.toFaDigits(num),
                                            style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold),
                                            color = if (active) c.primaryInk else c.text
                                        )
                                    }
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = pillText,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                StayarAnimatedBar(
                    fraction = (step.coerceIn(1, 4)) / 4f,
                    fillColor = c.brandGold,
                    trackColor = c.bgElev2,
                    height = 4.dp
                )
            }
        }

        item(key = "settlement_jit_tip") {
            val tourState by vm.tourState.collectAsStateWithLifecycle()
            StayarJitTip(
                tipId = "settlement_tip",
                text = "در گام ۳ می‌توانید برنامه پرداخت بین اوستاها را بسازید و هر ردیف پرداختی را پس از انجام تیک بزنید.",
                tourActive = tourState.isTourActive,
                seenTips = chromeState.appPrefs.seenTips,
                onDismiss = { vm.markTipSeen(it) }
            )
        }

        item(key = "settlement_step_content") {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    StayarMotion.rtlDateSlideTransition(
                        reduceMotion = a11y.reduceMotion,
                        forward = targetState >= initialState
                    )
                },
                label = "settlement_wizard_step"
            ) { currentStep ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (currentStep) {
                        1 -> SettlementStep1Card(
                            wizFrom = wizFrom,
                            onWizFromChange = { wizFrom = it },
                            wizTo = wizTo,
                            onWizToChange = { wizTo = it },
                            wizBasis = wizBasis,
                            onWizBasisChange = { wizBasis = it },
                            customHolidays = customHolidays,
                            health = health,
                            selectedPeriod = selectedPeriod,
                            onSavePeriod = {
                                vm.createOrUpdatePeriod(selectedPeriodId, wizFrom, wizTo) { saved ->
                                    selectedPeriodId = saved.id
                                }
                            },
                            onNavigate = onNavigate,
                            onNext = { step = 2 }
                        )

                        2 -> {
                            StayarCard(
                                modifier = Modifier.fillMaxWidth(),
                                showBlueprintCorner = true,
                                cornerVariant = HeroCornerVariant.SETTLEMENT
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SectionIconBadge(icon = StayarIcons.PieChart, tone = SectionBadgeTone.GOLD, size = 36.dp)
                                    Text(
                                        text = "گام ۲: پیش‌نمایش سهم اوستاها و طلب شاگردان",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = c.text
                                    )
                                }
                                StayarSubCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    startStripeColor = c.brandGold
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("مانده قابل تقسیم:", fontWeight = FontWeight.Bold, color = c.textDim)
                                        MoneyText(amount = previewR.profit, signed = true, colored = true, fontSize = 16.sp)
                                    }
                                }
                            }
                            Text(
                                text = "سهم و مانده نهایی اوستاها",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.text
                            )
                            previewR.masters.forEachIndexed { idx, m ->
                                StayarCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .stayarStaggerAppear(key = "wiz_s2_m_${m.user.id}", index = idx),
                                    startStripeColor = c.roleMaster
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(m.user.name, fontWeight = FontWeight.ExtraBold, color = c.text)
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = c.bgElev2,
                                                    border = BorderStroke(1.dp, c.roleMaster)
                                                ) {
                                                    Text(
                                                        text = "اوستا",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        fontWeight = FontWeight.Bold,
                                                        color = c.roleMaster,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "کارکرد نهایی: ${ExactMath.toFaDigits(m.workFinal.toDecimalString(2))} (${ExactMath.toFaDigits(m.percent.toDecimalString(1))}٪)",
                                                style = NumericTextStyle.copy(fontSize = 12.sp),
                                                color = c.textDim
                                            )
                                        }
                                        MoneyText(amount = m.finalBalance, signed = true, colored = true, fontSize = 15.sp)
                                    }
                                    StayarDoubleRuleDivider()
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("سهم پایه:", style = MaterialTheme.typography.labelSmall, color = c.textDim)
                                        MoneyText(amount = m.share, fontSize = 12.sp)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("بازپرداخت − سهم خرج شخصی:", style = MaterialTheme.typography.labelSmall, color = c.textDim)
                                        MoneyText(amount = m.reimburse - m.sharedPersonalExp, signed = true, fontSize = 12.sp)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("پیش‌برداشت / انتقال:", style = MaterialTheme.typography.labelSmall, color = c.textDim)
                                        MoneyText(amount = m.given - m.taken - m.advance, signed = true, fontSize = 12.sp)
                                    }
                                }
                            }
                            if (previewR.staff.isNotEmpty()) {
                                Text(
                                    text = "وضعیت دستمزد شاگردان و پرسنل سایر",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = c.text
                                )
                                previewR.staff.forEachIndexed { idx, s ->
                                    val roleStripe = if (s.user.type == "custom") c.roleCustom else c.roleApprentice
                                    StayarCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .stayarStaggerAppear(key = "wiz_s2_s_${s.user.id}", index = idx),
                                        startStripeColor = roleStripe
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(s.user.name, fontWeight = FontWeight.ExtraBold, color = c.text)
                                                Text(
                                                    text = "کارکرد: ${ExactMath.toFaDigits(s.days.toDecimalString(2))} روز",
                                                    style = NumericTextStyle.copy(fontSize = 12.sp),
                                                    color = c.textDim
                                                )
                                            }
                                            MoneyText(amount = s.debt, signed = true, colored = true, fontSize = 14.sp)
                                        }
                                        StayarDoubleRuleDivider()
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("استحقاقی / دریافتی:", style = MaterialTheme.typography.labelSmall, color = c.textDim)
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                MoneyText(amount = s.entitled, withUnit = false, fontSize = 12.sp)
                                                Text("/", style = MaterialTheme.typography.labelSmall, color = c.textDim)
                                                MoneyText(amount = s.totalPaid, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StayarChipButton(
                                    onClick = { step = 1 },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("بازگشت", fontWeight = FontWeight.Bold)
                                }
                                StayarGradientButton(
                                    onClick = { step = 3 },
                                    modifier = Modifier
                                        .weight(1.6f)
                                        .tourTarget(TourTargets.SETTLE_ACTION)
                                        .testTag("settlement_next_step3")
                                ) {
                                    Text("گام ۳: تسویه و برنامه پرداخت", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        3 -> {
                            SettlementPlanSectionCard(
                                plan = activePlan,
                                planMethod = planMethod,
                                onSelectMethod = { planMethod = it },
                                usersById = usersById,
                                isStale = isPlanStale,
                                warnings = planWarnings,
                                periodLocked = selectedPeriod?.status == "locked" || agg.project.locked,
                                onBuildPlan = {
                                    val pid = selectedPeriodId
                                    if (pid != null) {
                                        vm.createSettlementPlan(pid, planMethod)
                                    } else {
                                        vm.createOrUpdatePeriod(null, wizFrom, wizTo) { created ->
                                            selectedPeriodId = created.id
                                            vm.createSettlementPlan(created.id, planMethod)
                                        }
                                    }
                                },
                                onToggleEdge = { edgeId, settled ->
                                    activePlan?.let { pl -> vm.toggleSettlementEdge(pl.id, edgeId, settled) }
                                }
                            )

                            StayarCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SectionIconBadge(icon = StayarIcons.Swap, tone = SectionBadgeTone.GOLD, size = 34.dp)
                                    Text(
                                        text = "تعیین تکلیف سریع مانده‌های منفی اوستاها (در ثبت اتمیک گام ۴)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = c.text
                                    )
                                }
                                if (previewR.negativeMasters.isEmpty()) {
                                    SettlementNoNegativeCard()
                                }
                            }
                            previewR.negativeMasters.forEach { nm ->
                                SettlementNegativeMasterCard(
                                    nm = nm,
                                    choice = negChoices[nm.user.id] ?: "none",
                                    topPeerMaster = topPeerMaster,
                                    onSelectChoice = { negChoices[nm.user.id] = it },
                                    onPeerUnavailableError = { vm.showToast(DomainStrings.ERR_NO_PEER, isError = true) }
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StayarChipButton(
                                    onClick = { step = 2 },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("بازگشت", fontWeight = FontWeight.Bold)
                                }
                                StayarGradientButton(
                                    onClick = { step = 4 },
                                    modifier = Modifier.weight(1.6f).testTag("settlement_next_step4")
                                ) {
                                    Text("گام ۴: خروجی و ثبت نهایی", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        else -> SettlementStep4Card(
                            lockAfter = lockAfter,
                            onLockAfterChange = { lockAfter = it },
                            selectedPeriod = selectedPeriod,
                            onLockPeriodTyped = { phrase ->
                                selectedPeriod?.let { p -> vm.lockPeriod(p.id, phrase) }
                            },
                            onExportCsv = {
                                scope.launch {
                                    runCatching { vm.phase5Ops.buildPreviewCsvBytes(previewAgg, previewR) }
                                        .onSuccess { (fileName, bytes) ->
                                            pendingCsvBytes = bytes
                                            pendingCsvName = fileName
                                            vm.suppressNextAutoLockForPicker()
                                            runCatching { saveCsvLauncher.launch(fileName) }
                                                .onFailure {
                                                    pendingCsvBytes = null
                                                    val cached = withContext(Dispatchers.IO) {
                                                        StayarExportShareHelper.writeCacheFile(context, pendingCsvName, bytes)
                                                    }
                                                    StayarExportShareHelper.shareFile(context, cached, "text/csv", "ارسال گزارش مالی CSV")
                                                }
                                        }
                                        .onFailure { err ->
                                            vm.showToast(err.message ?: "خطا در تولید CSV", isError = true)
                                        }
                                }
                            },
                            onOpenReports = { onNavigate(NavKey.REPORTS) },
                            onBack = { step = 3 },
                            onCommit = {
                                if (lockAfter) {
                                    confirmCommitWithLock = true
                                } else {
                                    performCommit()
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    RegisterTourModalOverlay(active = confirmCommitWithLock || confirmUnlockSelectedPeriod)

    if (confirmCommitWithLock) {
        ConfirmDialog(
            title = "ثبت نهایی تسویه و قفل دوره مالی",
            message = "پس از ثبت اتمیک تسویه، دوره مالی قفل می‌شود تا اطلاعات تغییر نکند. ادامه می‌دهید؟",
            confirmText = "بله، تسویه و قفل شود",
            onCancel = { confirmCommitWithLock = false },
            onConfirm = {
                confirmCommitWithLock = false
                performCommit()
            }
        )
    }

    if (confirmUnlockSelectedPeriod && selectedPeriod != null) {
        ConfirmDialog(
            title = "باز کردن قفل دوره مالی",
            message = "قفل دوره انتخاب‌شده باز شود تا امکان تغییر یا ویرایش ردیف‌های تسویه دوباره فعال گردد؟",
            confirmText = "بله، دوره باز شود",
            onCancel = { confirmUnlockSelectedPeriod = false },
            onConfirm = {
                confirmUnlockSelectedPeriod = false
                vm.unlockPeriod(selectedPeriod.id, "باز کردن")
            }
        )
    }
}
