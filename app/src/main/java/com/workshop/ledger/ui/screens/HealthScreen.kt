package com.workshop.ledger.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.domain.StayarHealthAndSettlement
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarCounterRoll
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarEmptyState
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.WorkshopIllustKind
import com.workshop.ledger.ui.components.WorkshopIllustration
import com.workshop.ledger.ui.components.inlineStartStripe
import com.workshop.ledger.ui.components.rememberStayarFloatOffsetDp
import com.workshop.ledger.ui.components.stayarAnimatedItem
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarGradients
import com.workshop.ledger.ui.tour.RegisterTourModalOverlay
import com.workshop.ledger.ui.tour.StayarJitTip
import com.workshop.ledger.ui.tour.TourTargets
import com.workshop.ledger.ui.tour.tourTarget
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HealthScreen(
    agg: ProjectAggregate,
    R: StayarEngine.ComputeResult,
    onNavigate: (NavKey) -> Unit,
    vm: StayarViewModel
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reportV2State by vm.healthReportV2State.collectAsStateWithLifecycle()
    LaunchedEffect(agg, R) {
        vm.ensureHealthReportFresh()
    }
    val reportV2 = reportV2State
    if (reportV2 == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = c.accent)
        }
        return
    }
    var filterMode by rememberSaveable(agg.project.id) { mutableStateOf("all") }
    var h13DialogKeys by remember { mutableStateOf<List<String>?>(null) }

    val sortedRules = remember(reportV2.rules) {
        val rank = mapOf("error" to 0, "warn" to 1, "info" to 2, "ok" to 3)
        reportV2.rules.sortedWith(
            compareBy<StayarEngine.HealthRuleResult> { rank[it.severity] ?: 9 }.thenBy { it.number }
        )
    }

    val visibleRules = remember(sortedRules, filterMode) {
        when (filterMode) {
            "all" -> sortedRules
            "warn" -> sortedRules.filter { it.severity == "warn" || it.severity == "info" }
            else -> sortedRules.filter { it.severity == filterMode }
        }
    }

    val autoFixableRules = remember(reportV2.rules) {
        reportV2.rules.filter { it.canCleanOrphans && it.issueKey.isNotBlank() }
    }
    val hasAutoFixableH13 = remember(autoFixableRules) {
        autoFixableRules.any { it.code == "H-13" }
    }
    val firstManualRuleId = remember(visibleRules, autoFixableRules) {
        if (autoFixableRules.isNotEmpty()) null
        else visibleRules.firstOrNull { it.canCleanOrphans || (it.severity != "ok" && it.targetNav != "health") }?.id
    }

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 3 Clickable Filter Cards (errors-first summary)
        item(key = "health_filters") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    Triple("all", "کل بررسی‌ها", reportV2.totalChecks to c.primaryBg),
                    Triple("warn", "هشدار / اطلاع", (reportV2.amberCount + reportV2.greenCount) to c.brandGold),
                    Triple("error", "خطای بحرانی", reportV2.redCount to c.debitAccent)
                ).forEach { (key, title, countAndColor) ->
                    val (count, badgeColor) = countAndColor
                    val selected = filterMode == key
                    val cardBg by animateColorAsState(
                        targetValue = if (selected) c.bgElev2 else c.bgElev,
                        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                        label = "health_filter_bg_$key"
                    )
                    val cardBorder by animateColorAsState(
                        targetValue = if (selected) badgeColor else c.border,
                        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                        label = "health_filter_border_$key"
                    )
                    val borderW by animateDpAsState(
                        targetValue = if (selected) 2.dp else a11y.cardBorderWidth,
                        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                        label = "health_filter_bw_$key"
                    )
                    Surface(
                        onClick = { filterMode = key },
                        shape = RoundedCornerShape(16.dp),
                        color = cardBg,
                        border = BorderStroke(width = borderW, color = cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 84.dp)
                            .testTag("health_filter_$key")
                    ) {
                        Column(
                            modifier = Modifier
                                .inlineStartStripe(if (c.isSunMode) 5.dp else 4.dp, badgeColor, isRtl)
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.textDim
                            )
                            StayarCounterRoll(value = count) { cVal ->
                                Text(
                                    text = ExactMath.toFaDigits(cVal),
                                    style = NumericTextStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold),
                                    color = if (key == "all") c.text else badgeColor
                                )
                            }
                        }
                    }
                }
            }
        }

        // Batch 1-tap cleanup banner or Healthy Shield Banner
        if (autoFixableRules.isNotEmpty()) {
            item {
                StayarCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = c.brandGold,
                    startStripeColor = c.brandGold,
                    showBlueprintCorner = true,
                    cornerVariant = HeroCornerVariant.HEALTH,
                    backgroundBrush = StayarGradients.heroBannerBrush(c)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionIconBadge(
                            icon = StayarIcons.AutoFixHigh,
                            tone = SectionBadgeTone.GOLD,
                            size = 38.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${ExactMath.toFaDigits(autoFixableRules.size)} دسته خطای قابل اصلاح خودکار",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.text
                            )
                            Text(
                                text = "حذف ایمن رکوردهای تکراری/یتیم بدون تغییر در تعادل مالی دوره (به جز انتخاب تبدیل H-13).",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim
                            )
                        }
                    }
                    StayarGradientButton(
                        onClick = {
                            val keys = reportV2.issues
                                .filter { iss -> autoFixableRules.any { it.code == iss.ruleId } }
                                .map { it.issueKey }
                                .distinct()
                            if (hasAutoFixableH13) {
                                h13DialogKeys = keys
                            } else {
                                vm.applyHealthCleanup(keys, h13Mode = "void")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .tourTarget(TourTargets.FIX_HEALTH)
                            .testTag("health_auto_fix_all_button")
                    ) {
                        Icon(StayarIcons.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("اصلاح خودکار همه موارد مجاز", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        } else if (reportV2.redCount == 0) {
            item(key = "health_ok_banner") {
                val floatY = rememberStayarFloatOffsetDp(enabled = true, amplitudeDp = 2f, durationMs = 2400)
                StayarCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (firstManualRuleId == null) Modifier.tourTarget(TourTargets.FIX_HEALTH) else Modifier)
                        .then(stayarAnimatedItem(a11y.reduceMotion))
                        .stayarStaggerAppear(key = "health_ok_banner", index = 0),
                    borderColor = c.creditBorder,
                    startStripeColor = c.creditBorder,
                    showBlueprintCorner = true,
                    cornerVariant = HeroCornerVariant.HEALTH,
                    backgroundBrush = StayarGradients.heroBannerBrush(c)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WorkshopIllustration(
                            kind = WorkshopIllustKind.SHIELD_HEALTH,
                            size = 56.dp,
                            modifier = Modifier.offset(y = floatY)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "سلامت داده‌های کارگاه تأیید شد",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.credit
                            )
                            Text(
                                text = "هیچ خطای بحرانی یا ناسازگاری در دفاتر این پروژه وجود ندارد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textDim
                            )
                        }
                    }
                }
            }
        }

        item(key = "health_jit_tip") {
            val tourState by vm.tourState.collectAsStateWithLifecycle()
            val chromeState by vm.chromeState.collectAsStateWithLifecycle()
            StayarJitTip(
                tipId = "health_tip",
                text = "اصلاح خودکار فقط رکوردهای تکراری یا یتیم بدون اثر روی تراز را پاک‌سازی می‌کند و برای موارد خاص از شما تأیید می‌گیرد.",
                tourActive = tourState.isTourActive,
                seenTips = chromeState.appPrefs.seenTips,
                onDismiss = { vm.markTipSeen(it) }
            )
        }

        if (visibleRules.isEmpty()) {
            item(key = "health_empty_rules") {
                StayarEmptyState(
                    kind = WorkshopIllustKind.SHIELD_HEALTH,
                    title = "هیچ موردی در این فیلتر یافت نشد.",
                    hint = "برای مشاهده همه موارد بررسی سلامت، فیلتر «کل بررسی‌ها» را انتخاب کنید.",
                    modifier = stayarAnimatedItem(a11y.reduceMotion)
                )
            }
        }

        itemsIndexed(visibleRules, key = { _, rule -> "${rule.code}_${rule.id}" }) { idx, rule ->
            val sevColor = when (rule.severity) {
                "ok" -> c.creditBorder
                "info" -> c.info
                "warn" -> c.brandGold
                else -> c.debitAccent
            }
            val sevTextColor = when (rule.severity) {
                "ok" -> c.credit
                "info" -> c.info
                "warn" -> c.warn
                else -> c.debitAccent
            }
            val sevTone = when (rule.severity) {
                "ok" -> SectionBadgeTone.CREDIT
                "warn" -> SectionBadgeTone.GOLD
                "error" -> SectionBadgeTone.DEBIT
                else -> SectionBadgeTone.DEFAULT
            }
            val sevIcon = when (rule.severity) {
                "ok" -> StayarIcons.CheckCircle
                "info" -> StayarIcons.Info
                "warn" -> StayarIcons.Warning
                else -> StayarIcons.LottieAlert
            }
            val fixModeFa = when (rule.fixMode) {
                "auto" -> "اصلاح خودکار"
                "edit" -> "نیازمند ویرایش"
                else -> "بازبینی"
            }

            StayarCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(stayarAnimatedItem(a11y.reduceMotion))
                    .stayarStaggerAppear(key = "health_$filterMode", index = idx)
                    .testTag("health_rule_${rule.id}"),
                borderColor = if (rule.severity == "ok") null else sevColor,
                startStripeColor = sevColor
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionIconBadge(
                        icon = sevIcon,
                        contentDescription = rule.title,
                        tone = sevTone,
                        size = 36.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = c.bgElev2,
                                border = BorderStroke(1.dp, c.border)
                            ) {
                                Text(
                                    text = rule.code.ifBlank { ExactMath.toFaDigits(rule.number) },
                                    style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = c.textDim,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = rule.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.text
                            )
                        }
                        Text(
                            text = if (rule.severity == "ok") rule.message else "${rule.message} • $fixModeFa",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = sevTextColor
                        )
                    }
                }

                if (rule.details.isNotEmpty()) {
                    StayarSubCard(
                        modifier = Modifier.fillMaxWidth(),
                        startStripeColor = sevColor
                    ) {
                        rule.details.forEach { detail ->
                            Text(
                                text = "• $detail",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textDim
                            )
                        }
                    }
                }

                if (rule.canCleanOrphans || (rule.severity != "ok" && rule.targetNav != "health")) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (rule.canCleanOrphans) {
                            val ruleIssueKeys = reportV2.issues
                                .filter { it.ruleId == rule.code }
                                .map { it.issueKey }
                                .distinct()
                            val cleanTag = if (rule.id == "orphan_records") {
                                "health_clean_orphans_button"
                            } else {
                                "health_clean_${rule.code}"
                            }
                            StayarGradientButton(
                                onClick = {
                                    when {
                                        rule.code == "H-13" -> h13DialogKeys = ruleIssueKeys
                                        rule.id == "orphan_records" && ruleIssueKeys.isEmpty() -> vm.cleanOrphansInProject()
                                        else -> vm.applyHealthCleanup(ruleIssueKeys, h13Mode = "void")
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .then(if (rule.id == firstManualRuleId) Modifier.tourTarget(TourTargets.FIX_HEALTH) else Modifier)
                                    .testTag(cleanTag)
                            ) {
                                Text(
                                    text = "پاکسازی / اصلاح (${ExactMath.toFaDigits(rule.orphanCount)})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        if (rule.severity != "ok" && rule.targetNav != "health") {
                            StayarChipButton(
                                onClick = { onNavigate(NavKey.fromId(rule.targetNav)) },
                                modifier = Modifier
                                    .then(
                                        if (!rule.canCleanOrphans && rule.id == firstManualRuleId) {
                                            Modifier.tourTarget(TourTargets.FIX_HEALTH)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .testTag("health_jump_${rule.id}")
                            ) {
                                Text("مشاهده در بخش مربوطه", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    RegisterTourModalOverlay(active = h13DialogKeys != null)

    h13DialogKeys?.let { keysToClean ->
        Dialog(onDismissRequest = { h13DialogKeys = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = c.bgElev,
                border = BorderStroke(2.dp, c.borderStrong),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionIconBadge(icon = StayarIcons.Warning, tone = SectionBadgeTone.GOLD, size = 36.dp)
                        Text(
                            text = "نحوه اصلاح پرداختی ثبت‌شده به اوستا (H-13)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.text
                        )
                    }
                    Text(
                        text = "می‌توانید این رکوردها را به «مساعده اوستا» تبدیل کنید (تراز مالی تغییر می‌کند) یا آن‌ها را «ابطال» نمایید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textDim
                    )
                    StayarDoubleRuleDivider()
                    StayarGradientButton(
                        onClick = {
                            h13DialogKeys = null
                            vm.applyHealthCleanup(keysToClean, h13Mode = "to-advance")
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("health_h13_to_advance")
                    ) {
                        Text("تبدیل به مساعده اوستا", fontWeight = FontWeight.Bold)
                    }
                    StayarChipButton(
                        onClick = {
                            h13DialogKeys = null
                            vm.applyHealthCleanup(keysToClean, h13Mode = "void")
                        },
                        borderColor = c.danger,
                        contentColor = c.danger,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("health_h13_void")
                    ) {
                        Text("ابطال پرداختی اشتباه", fontWeight = FontWeight.Bold)
                    }
                    StayarChipButton(
                        onClick = { h13DialogKeys = null },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("انصراف", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
