package com.workshop.ledger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workshop.ledger.domain.AppPrefs
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainParity
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarProgressRing
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.WorkshopIllustKind
import com.workshop.ledger.ui.components.WorkshopIllustration
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarGradients
import com.workshop.ledger.ui.tour.PreTourIntroDialog
import com.workshop.ledger.ui.tour.StayarTourChecklistCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuideScreen(
    appPrefs: AppPrefs,
    onNavigate: (NavKey) -> Unit,
    vm: StayarViewModel
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val tourState by vm.tourState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf("guide") }
    var showPreTourIntro by rememberSaveable { mutableStateOf(false) }
    val goldenSuite = remember { DomainParity.runLiveParitySuite() }
    val tour = appPrefs.tourState
    val verifiedSteps = tourState.verifiedTourSteps

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sub-navigation Tabs + Start Coach Tour + Mission Progress
        item {
            StayarCard(
                showBlueprintCorner = true,
                cornerVariant = HeroCornerVariant.BLUEPRINT,
                showBlueprintRuler = true,
                backgroundBrush = StayarGradients.heroBannerBrush(c),
                startStripeColor = c.brandGold,
                modifier = Modifier.fillMaxWidth()
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "guide" to "آموزش ۱۲ گامی",
                        "practice" to "تمرین با اوستا رضا و حسن",
                        "parity" to "تست طلایی و تطابق"
                    ).forEach { (key, title) ->
                        val active = tab == key
                        StayarChipButton(
                            onClick = { tab = key },
                            containerColor = if (active) c.primaryBg else c.bgElev2,
                            contentColor = if (active) c.primaryInk else c.text,
                            borderColor = if (active) c.primaryBg else c.borderStrong,
                            modifier = Modifier.testTag("guide_tab_$key")
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                StayarSubCard(
                    startStripeColor = if (verifiedSteps.size >= DomainConstants.OB_STEPS.size) c.credit else c.brandGold,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StayarProgressRing(
                            progress = verifiedSteps.size.toFloat() / DomainConstants.OB_STEPS.size.coerceAtLeast(1).toFloat(),
                            size = 46.dp,
                            strokeWidth = 4.dp,
                            toneColor = if (verifiedSteps.size >= DomainConstants.OB_STEPS.size) c.credit else c.brandGold,
                            centerLabel = "${ExactMath.toFaDigits(verifiedSteps.size)}/۱۲"
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "پیشرفت عملی: ${ExactMath.toFaDigits(verifiedSteps.size)} از ${ExactMath.toFaDigits(DomainConstants.OB_STEPS.size)} • مشاهده‌شده: ${ExactMath.toFaDigits(tour.missions.size)}",
                                style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                color = c.text
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("نمایش چک‌لیست در صفحه امروز", style = MaterialTheme.typography.labelSmall, color = c.textDim)
                                Switch(
                                    checked = !tour.checklistDismissed,
                                    onCheckedChange = { showOnToday ->
                                        vm.setChecklistDismissed(!showOnToday)
                                    }
                                )
                            }
                        }
                        WorkshopIllustration(kind = WorkshopIllustKind.TOUR_COMPASS, size = 48.dp)
                    }
                }

                StayarGradientButton(
                    onClick = { vm.launchInteractiveTour(0) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guide_start_tour_button")
                ) {
                    Icon(StayarIcons.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("شروع تور راهنمای روی صفحه", fontWeight = FontWeight.Bold)
                }

                StayarChipButton(
                    onClick = { showPreTourIntro = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = a11y.minTouchTarget)
                        .testTag("guide_replay_intro_button")
                ) {
                    Icon(StayarIcons.Explore, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مرور معرفی ۳ کارته", fontWeight = FontWeight.Bold, color = c.text)
                }
            }
        }

        when (tab) {
            "guide" -> {
                item(key = "guide_mission_checklist") {
                    StayarTourChecklistCard(
                        compactOnToday = false,
                        tourState = tour,
                        verifiedSteps = verifiedSteps,
                        onToggleCollapse = { vm.toggleChecklistCollapsed() },
                        onDismiss = null,
                        onStartStep = { stepIdx -> vm.launchInteractiveTour(stepIdx) }
                    )
                }
                items(DomainConstants.OB_STEPS, key = { it.id }) { s ->
                    val isVerified = s.step in verifiedSteps
                    val isVisited = s.step in tour.missions
                    val isCurrent = tour.status == "in-progress" && tour.step == s.step
                    StayarCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guide_step_${s.step}"),
                        borderColor = if (isCurrent) c.brandGold else null,
                        startStripeColor = when {
                            isVerified -> c.credit
                            isCurrent -> c.brandGold
                            else -> null
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isVerified) c.creditTint else if (isCurrent) c.primaryBg else c.bgElev2,
                                    border = BorderStroke(1.dp, if (isVerified) c.creditBorder else if (isCurrent) c.primaryBg else c.borderStrong),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                        if (isVerified) {
                                            Icon(StayarIcons.Check, contentDescription = "انجام‌شده", tint = c.credit, modifier = Modifier.size(16.dp))
                                        } else {
                                            Text(
                                                text = ExactMath.toFaDigits(s.step),
                                                style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold),
                                                color = if (isCurrent) c.primaryInk else c.text
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isVerified) c.primaryBg else c.bgElev2,
                                    border = BorderStroke(1.dp, if (isVerified) c.primaryBg else c.border)
                                ) {
                                    Text(
                                        text = "گام ${ExactMath.toFaDigits(s.step)} از ۱۲",
                                        style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold),
                                        color = if (isVerified) c.primaryInk else c.text,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                if (isVerified || isVisited) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isVerified) c.creditTint else c.bgElev2,
                                        border = BorderStroke(1.dp, if (isVerified) c.creditBorder else c.border)
                                    ) {
                                        Text(
                                            text = if (isVerified) "انجام شد" else "مشاهده‌شده",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isVerified) c.credit else c.textDim,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            StayarChipButton(
                                onClick = { vm.openGuideChapter(s.step, NavKey.fromId(s.targetNav)) },
                                contentColor = c.accent,
                                modifier = Modifier.testTag("guide_open_step_${s.step}")
                            ) {
                                Text("باز کردن بخش", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = c.text)
                        Text(s.summary, style = MaterialTheme.typography.bodySmall, color = c.textDim)
                        StayarSubCard(
                            isDashed = true,
                            startStripeColor = c.brandGold,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "نکته کارگاهی: ${s.tip}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = c.text
                            )
                        }
                    }
                }
            }

            "practice" -> {
                item {
                    StayarCard(
                        startStripeColor = c.roleMaster,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionIconBadge(icon = StayarIcons.Groups, tone = SectionBadgeTone.CREDIT)
                            Text("اوستا رضا (راهنمای ثبت روزانه)", fontWeight = FontWeight.ExtraBold, color = c.accent)
                        }
                        Text(
                            text = "«آخر هر روز کاری فقط ۳۰ ثانیه در صفحه امروز وقت بگذارید و حضور بچه‌ها و خرج‌های سر ساختمان را وارد کنید تا هیچ رسیدی فراموش نشود.»",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textDim
                        )
                    }
                }
                item {
                    StayarCard(
                        startStripeColor = c.brandGold,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionIconBadge(icon = StayarIcons.Swap, tone = SectionBadgeTone.GOLD)
                            Text("اوستا حسن (راهنمای تسویه و شرکا)", fontWeight = FontWeight.ExtraBold, color = c.accent2)
                        }
                        Text(
                            text = "«وقتی از جیب شخصی خرج می‌کنید حتماً پرداخت‌کننده را نام خودتان بزنید؛ اوستاغلام اول اصل پول شما را برمی‌گرداند و بعد خرج را به نسبت کارکرد سرشکن می‌کند.»",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textDim
                        )
                    }
                }
                items(DomainConstants.PRACTICE_ITEMS, key = { it.id }) { item ->
                    StayarCard(
                        startStripeColor = c.accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guide_practice_${item.id}"),
                        onClick = { onNavigate(NavKey.fromId(item.targetNav)) }
                    ) {
                        Text("${item.title} ←", fontWeight = FontWeight.ExtraBold, color = c.text)
                        Text(item.desc, style = MaterialTheme.typography.bodySmall, color = c.textDim)
                    }
                }
            }

            else -> {
                item {
                    StayarCard(
                        showBlueprintCorner = true,
                        cornerVariant = HeroCornerVariant.HEALTH,
                        startStripeColor = if (goldenSuite.failed == 0) c.credit else c.danger,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionIconBadge(
                                icon = StayarIcons.Shield,
                                tone = if (goldenSuite.failed == 0) SectionBadgeTone.CREDIT else SectionBadgeTone.DEBIT
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "گزارش زنده آزمون‌های طلایی (Golden Parity)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = c.text
                                )
                                Text(
                                    text = "اجرای بلادرنگ سناریوهای ریاضی دقیق، تقویم کبیسه و مهاجرت بدون Float/Double",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textDim
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (goldenSuite.failed == 0) c.success else c.danger
                            ) {
                                Text(
                                    text = "${ExactMath.toFaDigits(goldenSuite.passed)}/${ExactMath.toFaDigits(goldenSuite.total)}",
                                    style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        StayarDoubleRuleDivider()
                        goldenSuite.cases.forEach { tc ->
                            StayarSubCard(
                                startStripeColor = if (tc.passed) c.credit else c.danger,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tc.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(tc.actual, style = NumericTextStyle.copy(fontSize = 11.sp), color = c.textDim)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (tc.passed) c.success else c.danger
                                    ) {
                                        Text(
                                            text = if (tc.passed) "تطابق دقیق" else "خطا",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    StayarCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "ماتریس تطابق ویژگی‌ها و ارتقاهای معماری (بخش ۱۶)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.text
                        )
                        DomainParity.PARITY_MATRIX.forEach { row ->
                            StayarSubCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(row.legacyGroup, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text, modifier = Modifier.weight(1f))
                                    Surface(shape = RoundedCornerShape(999.dp), color = c.bgElev) {
                                        Text(row.status, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = c.accent, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                    }
                                }
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(row.targetModule, style = NumericTextStyle.copy(fontSize = 11.sp), color = c.accent)
                                }
                                Text(row.notes, style = MaterialTheme.typography.bodySmall, color = c.textDim)
                            }
                        }
                    }
                }

                item {
                    StayarCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "تصمیم‌نامه تناقض‌های کد و کامنت (بخش ۸)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.text
                        )
                        DomainParity.SECTION_8_DECISIONS.forEach { d ->
                            StayarSubCard(modifier = Modifier.fillMaxWidth()) {
                                Text("بند ${ExactMath.toFaDigits(d.code)}: ${d.topic}", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = c.text)
                                Text(d.decision, style = MaterialTheme.typography.bodySmall, color = c.textDim)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPreTourIntro) {
        PreTourIntroDialog(
            onStartQuickTour = { vm.launchInteractiveTour(0) },
            onDismiss = { showPreTourIntro = false }
        )
    }
}
