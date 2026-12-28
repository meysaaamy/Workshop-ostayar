package com.workshop.ledger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainHoliday
import com.workshop.ledger.domain.DomainPeriod
import com.workshop.ledger.domain.DomainSettlementPlan
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.JalaliDateInput
import com.workshop.ledger.ui.components.MoneyText
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.WorkshopIllustKind
import com.workshop.ledger.ui.components.WorkshopIllustration
import com.workshop.ledger.ui.icons.StayarCheckbox
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.tour.TourTargets
import com.workshop.ledger.ui.tour.tourTarget

@Composable
internal fun SettlementStep1Card(
    wizFrom: String,
    onWizFromChange: (String) -> Unit,
    wizTo: String,
    onWizToChange: (String) -> Unit,
    wizBasis: String,
    onWizBasisChange: (String) -> Unit,
    customHolidays: List<DomainHoliday>,
    health: StayarEngine.SanityCheckReport,
    selectedPeriod: DomainPeriod?,
    onSavePeriod: () -> Unit,
    onNavigate: (NavKey) -> Unit,
    onNext: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    StayarCard(
        modifier = Modifier.fillMaxWidth(),
        showBlueprintCorner = true,
        cornerVariant = HeroCornerVariant.BLUEPRINT
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionIconBadge(icon = StayarIcons.Calendar, tone = SectionBadgeTone.GOLD, size = 36.dp)
            Text(
                text = "گام ۱: انتخاب بازه زمانی، مبنای محاسبه سود و سنجش سلامت",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = c.text
            )
        }
        JalaliDateInput(
            label = "از تاریخ (خالی = ابتدای پروژه)",
            allowEmpty = true,
            value = wizFrom,
            customHolidays = customHolidays,
            onChange = onWizFromChange,
            testTag = "settlement_from_date"
        )
        JalaliDateInput(
            label = "تا تاریخ (خالی = انتهای پروژه)",
            allowEmpty = true,
            value = wizTo,
            customHolidays = customHolidays,
            onChange = onWizToChange,
            testTag = "settlement_to_date"
        )
        StayarChipButton(
            onClick = onSavePeriod,
            enabled = selectedPeriod?.status != "locked",
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settlement_save_period_button")
        ) {
            Text(
                text = if (selectedPeriod == null) "ثبت به عنوان دوره مالی جدید" else "ذخیره بازه دوره انتخابی",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
        HorizontalDivider(color = c.border)
        listOf(
            Triple("commitment", "تعهدی — تسویه نهایی (پیشنهادی تسویه)", DomainConstants.BASIS_INFO),
            Triple("cash", "نقدی (روزمره)", DomainConstants.CASH_BASIS_DESC)
        ).forEach { (basisKey, title, desc) ->
            val selected = wizBasis == basisKey
            Surface(
                onClick = { onWizBasisChange(basisKey) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) c.bgElev2 else c.bgElev,
                border = BorderStroke(if (selected) 2.dp else a11y.cardBorderWidth, if (selected) c.primaryBg else c.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settlement_basis_$basisKey")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = c.text, modifier = Modifier.weight(1f))
                        if (selected) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = c.primaryBg
                            ) {
                                Text(
                                    text = "انتخاب‌شده",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = c.primaryInk,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(desc, style = MaterialTheme.typography.bodySmall, color = c.textDim)
                }
            }
        }
        if (wizBasis == "cash") {
            StayarSubCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = c.warn,
                startStripeColor = c.brandGold
            ) {
                Text(
                    text = DomainConstants.BASIS_WARN,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.warn,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        StayarSubCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (health.errorCount == 0) c.creditBorder else c.debitAccent,
            startStripeColor = if (health.errorCount == 0) c.creditBorder else c.debitAccent
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionIconBadge(
                    icon = if (health.errorCount == 0) StayarIcons.Shield else StayarIcons.Warning,
                    tone = if (health.errorCount == 0) SectionBadgeTone.CREDIT else SectionBadgeTone.DEBIT,
                    size = 36.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "نتیجه سنجش سلامت: ${ExactMath.toFaDigits(health.errorCount)} خطا و ${ExactMath.toFaDigits(health.warnCount)} هشدار",
                        style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = c.text
                    )
                    Text(
                        text = "پیش از تسویه قطعی، بررسی هشدارها دقت حساب شرکا را تضمین می‌کند.",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textDim
                    )
                }
            }
            StayarChipButton(
                onClick = { onNavigate(NavKey.HEALTH) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("مشاهده جزئیات سلامت", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
        StayarGradientButton(
            onClick = onNext,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .tourTarget(TourTargets.SETTLE_ACTION)
                .testTag("settlement_next_step2")
        ) {
            Text("ادامه به گام ۲: پیش‌نمایش تراز", fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettlementPlanSectionCard(
    plan: DomainSettlementPlan?,
    planMethod: String,
    onSelectMethod: (String) -> Unit,
    usersById: Map<String, DomainUser>,
    isStale: Boolean,
    warnings: List<String>,
    periodLocked: Boolean,
    onBuildPlan: () -> Unit,
    onToggleEdge: (String, Boolean) -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    StayarCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isStale) c.warn else null,
        showBlueprintCorner = true,
        cornerVariant = HeroCornerVariant.SETTLEMENT
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionIconBadge(icon = StayarIcons.Swap, tone = SectionBadgeTone.GOLD, size = 36.dp)
            Text(
                text = "برنامه تسویه گام‌به‌گام دوره (بدهکار ← بستانکار / صندوق)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = c.text
            )
        }

        if (isStale && plan != null) {
            StayarSubCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = c.warn,
                startStripeColor = c.brandGold
            ) {
                Text(
                    text = DomainStrings.STALE_PLAN_BAR,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = c.warn
                )
                Button(
                    onClick = onBuildPlan,
                    enabled = !periodLocked,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.warn, contentColor = c.onAccent),
                    modifier = Modifier.fillMaxWidth().heightIn(min = a11y.minTouchTarget)
                ) {
                    Text("بازمحاسبه برنامه تسویه", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        warnings.forEach { w ->
            StayarSubCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = c.warn,
                startStripeColor = c.brandGold
            ) {
                Text(w, style = MaterialTheme.typography.labelMedium, color = c.warn, fontWeight = FontWeight.SemiBold)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "peer" to "انتقال مستقیم اوستاها (Peer)",
                "fund" to "تسویه از صندوق (Fund)"
            ).forEach { (key, label) ->
                val active = planMethod == key
                Surface(
                    onClick = { onSelectMethod(key) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) c.primaryBg else c.bgElev2,
                    border = BorderStroke(if (active) 2.dp else 1.dp, if (active) c.primaryBg else c.borderStrong),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = a11y.minTouchTarget)
                        .testTag("settlement_plan_method_$key")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) c.primaryInk else c.text,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        if (plan == null) {
            Text(
                text = "ابتدا روش تسویه را انتخاب کرده و «ساخت برنامه تسویه دوره» را بزنید، سپس ردیف‌های پرداخت‌شده را تیک بزنید.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textDim
            )
        }

        val hasEdges = plan != null && plan.edges.isNotEmpty()
        StayarGradientButton(
            onClick = onBuildPlan,
            enabled = !periodLocked,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (!hasEdges) Modifier.tourTarget(TourTargets.SETTLE_ACTION) else Modifier)
                .testTag("settlement_build_plan_button")
        ) {
            Text(
                text = if (plan == null) "ساخت برنامه تسویه دوره" else "بازساخت برنامه با روش انتخابی",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }

        if (plan != null) {
            StayarDoubleRuleDivider()
            if (plan.edges.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkshopIllustration(kind = WorkshopIllustKind.LEVEL, size = 48.dp)
                    Text(
                        text = "هیچ خط پرداختی در این برنامه وجود ندارد (همه حساب‌ها تراز هستند).",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.success,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                val settledCount = plan.edges.count { it.settledAt != null }
                val progressFrac = if (plan.edges.isNotEmpty()) settledCount.toFloat() / plan.edges.size.toFloat() else 0f

                // Bauhaus Vector Flow Map & Progress Bar
                StayarSubCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = c.borderStrong,
                    startStripeColor = c.brandGold
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "نقشه جریان تسویه (${ExactMath.toFaDigits(settledCount)} از ${ExactMath.toFaDigits(plan.edges.size)} ردیف)",
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold),
                            color = c.text
                        )
                        Text(
                            text = "${ExactMath.toFaDigits((progressFrac * 100f).toInt())}٪",
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold),
                            color = c.credit
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(c.bgElev)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFrac.coerceIn(0f, 1f))
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (c.isSunMode) c.text else c.creditBorder)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        plan.edges.forEach { edge ->
                            val settled = edge.settledAt != null
                            val fromLabel = if (edge.fromId == DomainConstants.FUND) "صندوق" else (usersById[edge.fromId]?.name ?: edge.fromId)
                            val toLabel = if (edge.toId == DomainConstants.FUND) "صندوق" else (usersById[edge.toId]?.name ?: edge.toId)
                            val nodeAlpha = if (settled) 0.48f else 1f
                            val strokeInk = c.text.copy(alpha = nodeAlpha)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = c.bgElev,
                                    border = BorderStroke(1.2.dp, strokeInk),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = fromLabel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = strokeInk,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1.1f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = ExactMath.formatMoneyFa(edge.amount),
                                        style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                                        color = if (settled) c.credit else c.text
                                    )
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(12.dp)
                                    ) {
                                        val midY = size.height / 2f
                                        val arrowSize = 4.5.dp.toPx()
                                        val dash = if (settled) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f) else null
                                        // RTL flow: starts on right (width), points left (0)
                                        drawLine(
                                            color = strokeInk,
                                            start = Offset(size.width - 2f, midY),
                                            end = Offset(arrowSize, midY),
                                            strokeWidth = 1.6.dp.toPx(),
                                            pathEffect = dash,
                                            cap = StrokeCap.Round
                                        )
                                        val head = Path().apply {
                                            moveTo(0f, midY)
                                            lineTo(arrowSize * 1.4f, midY - arrowSize * 0.85f)
                                            lineTo(arrowSize * 1.4f, midY + arrowSize * 0.85f)
                                            close()
                                        }
                                        drawPath(head, color = strokeInk)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = c.bgElev,
                                    border = BorderStroke(1.2.dp, strokeInk),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = toLabel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = strokeInk,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                val firstTargetEdgeId = plan.edges.firstOrNull { it.settledAt == null }?.id ?: plan.edges.firstOrNull()?.id
                plan.edges.forEach { edge ->
                    val settled = edge.settledAt != null
                    val fromLabel = if (edge.fromId == DomainConstants.FUND) "صندوق کارگاه" else (usersById[edge.fromId]?.name ?: edge.fromId)
                    val toLabel = if (edge.toId == DomainConstants.FUND) "صندوق کارگاه" else (usersById[edge.toId]?.name ?: edge.toId)
                    val kindFa = when (edge.kind) {
                        "peer" -> "انتقال بین اوستاها"
                        "fund-in" -> "واریز به صندوق"
                        "fund-out-master" -> "برداشت سهم اوستا"
                        "fund-out-worker" -> "پرداخت دستمزد"
                        else -> edge.kind
                    }
                    StayarSubCard(
                        borderColor = if (settled) c.success else c.border,
                        startStripeColor = if (settled) c.creditBorder else c.brandGold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (edge.id == firstTargetEdgeId) Modifier.tourTarget(TourTargets.SETTLE_ACTION) else Modifier)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StayarCheckbox(
                                checked = settled,
                                enabled = !periodLocked,
                                onCheckedChange = { checked -> onToggleEdge(edge.id, checked) },
                                contentDescription = "تأیید تسویه ردیف",
                                modifier = Modifier.testTag("settlement_edge_check_${edge.id}")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$fromLabel ← $toLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = c.text
                                )
                                Text(
                                    text = "$kindFa • ${if (settled) "تسویه شد" else "در انتظار پرداخت"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (settled) FontWeight.Bold else FontWeight.Normal,
                                    color = if (settled) c.success else c.textDim
                                )
                            }
                            MoneyText(
                                amount = edge.amount,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettlementNegativeMasterCard(
    nm: StayarEngine.MasterAccountResult,
    choice: String,
    topPeerMaster: StayarEngine.MasterAccountResult?,
    onSelectChoice: (String) -> Unit,
    onPeerUnavailableError: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    StayarCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = c.danger,
        startStripeColor = c.debitAccent
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(nm.user.name, fontWeight = FontWeight.ExtraBold, color = c.text)
            MoneyText(amount = nm.finalBalance, signed = true, colored = true, fontSize = 15.sp)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "none" to "بدون اقدام فعلی",
                "fund" to "پرداخت نقدی به صندوق",
                "peer" to "انتقال به ${topPeerMaster?.user?.name ?: "اوستای دیگر"}"
            ).forEach { (modeKey, label) ->
                val selected = choice == modeKey
                Surface(
                    onClick = {
                        if (modeKey == "peer" && (topPeerMaster == null || topPeerMaster.user.id == nm.user.id)) {
                            onPeerUnavailableError()
                        } else {
                            onSelectChoice(modeKey)
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) c.primaryBg else c.bgElev2,
                    border = BorderStroke(a11y.cardBorderWidth, if (selected) c.primaryBg else c.borderStrong),
                    modifier = Modifier
                        .heightIn(min = a11y.minTouchTarget)
                        .testTag("settlement_neg_${nm.user.id}_$modeKey")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) c.primaryInk else c.text
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettlementNoNegativeCard() {
    val c = LocalStayarColors.current
    StayarSubCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = c.success,
        startStripeColor = c.creditBorder
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WorkshopIllustration(kind = WorkshopIllustKind.LEVEL, size = 54.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("هیچ اوستایی دارای مانده نهایی منفی نیست!", fontWeight = FontWeight.ExtraBold, color = c.credit)
                Text(
                    text = "تراز همه اوستاها مثبت یا صفر است و نیازی به برگشت وجه به صندوق نیست.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textDim
                )
            }
        }
    }
}

@Composable
internal fun SettlementStep4Card(
    lockAfter: Boolean,
    onLockAfterChange: (Boolean) -> Unit,
    selectedPeriod: DomainPeriod?,
    onLockPeriodTyped: (String) -> Unit,
    onExportCsv: () -> Unit,
    onOpenReports: () -> Unit,
    onBack: () -> Unit,
    onCommit: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    var lockPhrase by remember(selectedPeriod?.id) { mutableStateOf("") }

    StayarCard(
        modifier = Modifier.fillMaxWidth(),
        showBlueprintCorner = true,
        cornerVariant = HeroCornerVariant.PRINT
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionIconBadge(icon = StayarIcons.LockFilled, tone = SectionBadgeTone.GOLD, size = 36.dp)
            Text(
                text = "گام ۴: خروجی‌های رسمی، قفل دوره و ثبت نهایی تسویه",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = c.text
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StayarChipButton(
                onClick = onExportCsv,
                modifier = Modifier.weight(1f)
            ) {
                Icon(StayarIcons.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("گزارش مالی CSV", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            StayarChipButton(
                onClick = onOpenReports,
                modifier = Modifier.weight(1f)
            ) {
                Icon(StayarIcons.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("صورت‌حساب A4", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        if (selectedPeriod != null && selectedPeriod.status != "locked") {
            StayarSubCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = c.warn,
                startStripeColor = c.brandGold
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(StayarIcons.LockFilled, contentDescription = null, tint = c.warn, modifier = Modifier.size(18.dp))
                    Text("قفل قطعی دوره انتخاب‌شده (با ثبت اسنپ‌شات ایمنی)", fontWeight = FontWeight.Bold, color = c.text)
                }
                Text(
                    text = "برای جلوگیری از قفل تصادفی، واژه دقیق «قفل» را بنویسید و تأیید کنید.",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textDim
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = lockPhrase,
                        onValueChange = { lockPhrase = it },
                        placeholder = { Text("تایپ: قفل") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = c.bgElev,
                            unfocusedContainerColor = c.bgElev,
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.borderStrong
                        ),
                        modifier = Modifier.weight(1f).testTag("settlement_typed_lock_input")
                    )
                    Button(
                        onClick = { onLockPeriodTyped(lockPhrase) },
                        enabled = lockPhrase.trim() == "قفل",
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = c.onAccent),
                        modifier = Modifier.heightIn(min = a11y.minTouchTarget).testTag("settlement_typed_lock_button")
                    ) {
                        Text("قفل دوره", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        StayarSubCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("قفل پروژه پس از ثبت اتمیک تسویه", fontWeight = FontWeight.Bold, color = c.text)
                    Text(
                        text = "از تغییر یا حذف تصادفی تراکنش‌ها جلوگیری می‌کند (هر زمان از تنظیمات قابل بازگشایی است).",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textDim
                    )
                }
                Switch(
                    checked = lockAfter,
                    onCheckedChange = onLockAfterChange,
                    modifier = Modifier.testTag("settlement_lock_switch")
                )
            }
        }

        StayarDoubleRuleDivider()

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StayarChipButton(
                onClick = onBack,
                modifier = Modifier.weight(1f)
            ) {
                Text("بازگشت", fontWeight = FontWeight.Bold)
            }
            StayarGradientButton(
                onClick = onCommit,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.6f).testTag("settlement_commit_button")
            ) {
                Icon(StayarIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("تأیید و ثبت اتمیک تسویه", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}
