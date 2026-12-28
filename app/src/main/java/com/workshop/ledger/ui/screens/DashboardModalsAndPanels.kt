package com.workshop.ledger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.workshop.ledger.domain.DateRangeFilter
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.components.MoneyText
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.rememberStayarPulseAlpha
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.icons.StayarCheckbox
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalPrivacyMode
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import kotlin.math.abs

data class KpiDetailSpec(
    val title: String,
    val formula: String,
    val amount: Long,
    val rows: List<Pair<String, Long>>,
    val targetNav: NavKey? = null
)

@Composable
fun NegativeMastersAlertCard(
    negativeMasters: List<StayarEngine.MasterAccountResult>,
    onPayToFund: (StayarEngine.MasterAccountResult) -> Unit,
    onTransferToPeer: (userId: String, absAmount: Long) -> Unit
) {
    val c = LocalStayarColors.current
    val alertPulse = rememberStayarPulseAlpha(enabled = true, minAlpha = 0.55f, maxAlpha = 1f, durationMs = 1400)
    StayarCard(
        borderColor = c.danger,
        startStripeColor = c.danger,
        modifier = Modifier
            .fillMaxWidth()
            .stayarStaggerAppear(key = "neg_masters_${negativeMasters.size}", index = 0)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionIconBadge(
                icon = StayarIcons.Warning,
                contentDescription = "هشدار مانده منفی",
                tone = SectionBadgeTone.DEBIT,
                size = 34.dp,
                modifier = Modifier.graphicsLayer { alpha = alertPulse }
            )
            Text(
                text = "اوستاهای دارای مانده نهایی منفی (بدهکار به صندوق / شرکا)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = c.danger,
                modifier = Modifier.weight(1f)
            )
        }
        StayarDoubleRuleDivider()
        negativeMasters.forEach { nm ->
            StayarSubCard(
                startStripeColor = c.debitAccent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = nm.user.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = c.text
                    )
                    MoneyText(
                        amount = nm.finalBalance,
                        signed = true,
                        colored = true,
                        fontSize = 15.sp
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StayarGradientButton(
                        onClick = { onPayToFund(nm) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("پرداخت به صندوق", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    StayarChipButton(
                        onClick = { onTransferToPeer(nm.user.id, -nm.finalBalance) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("انتقال به همکار", fontSize = 12.sp, color = c.text, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun CashflowDayDrilldownDialog(
    dateIso: String,
    agg: ProjectAggregate,
    onDismiss: () -> Unit,
    onNavigateReceipts: () -> Unit,
    onNavigateExpenses: () -> Unit
) {
    val c = LocalStayarColors.current
    val dayReceipts = remember(agg.receipts, dateIso) {
        agg.receipts.filter {
            it.voidedAt == null && it.active && it.receivedDate.ifBlank { it.dateFrom } == dateIso
        }
    }
    val dayExpenses = remember(agg.expenses, dateIso) {
        agg.expenses.filter { it.voidedAt == null && it.active && it.date == dateIso }
    }
    val dayPayouts = remember(agg.payouts, dateIso) {
        agg.payouts.filter {
            it.voidedAt == null && it.date == dateIso && !(it.method == "cheque" && it.checkStatus == "bounced")
        }
    }
    val sumIn = remember(dayReceipts) { dayReceipts.sumOf { it.amount.coerceAtLeast(0L) } }
    val sumExp = remember(dayExpenses) { dayExpenses.sumOf { it.amount.coerceAtLeast(0L) } }
    val sumPay = remember(dayPayouts) { dayPayouts.sumOf { it.amount.coerceAtLeast(0L) } }
    val net = sumIn - sumExp - sumPay

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = c.bgElev,
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .testTag("cashflow_day_drilldown_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "جزئیات جریان نقدینگی — ${JalaliCalendar.formatJalaliDisplay(dateIso)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("cashflow_drilldown_close")
                    ) {
                        Icon(
                            imageVector = StayarIcons.Close,
                            contentDescription = "بستن",
                            tint = c.text,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DrilldownAmountRow(
                    label = "دریافتی از کارفرما (${ExactMath.toFaDigits(dayReceipts.size)} مورد)",
                    amount = sumIn,
                    prefix = "↑",
                    valueColor = c.credit
                )
                DrilldownAmountRow(
                    label = "مخارج ثبت‌شده (${ExactMath.toFaDigits(dayExpenses.size)} مورد)",
                    amount = sumExp,
                    prefix = "↓",
                    valueColor = c.debit
                )
                DrilldownAmountRow(
                    label = "پرداختی به پرسنل (${ExactMath.toFaDigits(dayPayouts.size)} مورد)",
                    amount = sumPay,
                    prefix = "↓",
                    valueColor = c.debit
                )

                StayarDoubleRuleDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "خالص نقدینگی روز",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                    MoneyText(
                        amount = abs(net),
                        prefixText = if (net < 0L) "↓" else "↑",
                        colorOverride = if (net < 0L) c.debit else c.credit,
                        withUnit = true,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onNavigateReceipts()
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, c.borderStrong.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = c.bgElev,
                            contentColor = c.text
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("cashflow_drilldown_receipts_btn")
                    ) {
                        Text(
                            text = "دریافتی‌ها",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = c.text
                        )
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onNavigateExpenses()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.primaryBg,
                            contentColor = c.primaryInk
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("cashflow_drilldown_expenses_btn")
                    ) {
                        Text(
                            text = "دفتر مخارج",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryExpenseDrilldownDialog(
    categoryName: String,
    agg: ProjectAggregate,
    range: DateRangeFilter,
    onDismiss: () -> Unit,
    onFilterInExpenses: (categoryId: String) -> Unit
) {
    val c = LocalStayarColors.current
    val catEntry = remember(agg.categories, categoryName) {
        agg.categories.firstOrNull { it.name == categoryName }
    }
    val catNameById = remember(agg.categories) { agg.categories.associate { it.id to it.name } }
    val catRows = remember(agg.expenses, categoryName, range) {
        agg.expenses.filter { e ->
            if (e.voidedAt != null || !e.active) return@filter false
            if (!StayarEngine.isDateInRange(e.date, range)) return@filter false
            val resolvedName = e.categoryId?.let { catNameById[it] } ?: "بدون دسته"
            resolvedName == categoryName || (categoryName == "سایر" && resolvedName == "بدون دسته")
        }.sortedByDescending { it.date }
    }
    val catSum = remember(catRows) { catRows.sumOf { it.amount.coerceAtLeast(0L) } }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = c.bgElev,
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "جزئیات مخارج دسته «$categoryName»",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = StayarIcons.Close,
                            contentDescription = "بستن",
                            tint = c.text,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (catRows.isEmpty()) {
                    Text(
                        text = "رکوردی برای این دسته‌بندی یافت نشد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textDim
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        catRows.take(6).forEach { e ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = c.bgElev,
                                border = BorderStroke(1.dp, c.borderStrong.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = e.description.ifBlank { categoryName },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = c.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = JalaliCalendar.formatJalaliDisplay(e.date),
                                            style = NumericTextStyle.copy(fontSize = 11.sp),
                                            color = c.textDim
                                        )
                                    }
                                    MoneyText(
                                        amount = e.amount,
                                        prefixText = "↓",
                                        colorOverride = c.debit,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                StayarDoubleRuleDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "جمع دسته (${ExactMath.toFaDigits(catRows.size)} ردیف)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                    MoneyText(
                        amount = catSum,
                        prefixText = "↓",
                        colorOverride = c.debit,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Button(
                    onClick = {
                        onDismiss()
                        onFilterInExpenses(catEntry?.id ?: "__none__")
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.primaryBg,
                        contentColor = c.primaryInk
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "فیلتر در دفتر مخارج",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ManDaysDrilldownDialog(
    dateIso: String,
    agg: ProjectAggregate,
    onDismiss: () -> Unit,
    onNavigateAttendance: (String) -> Unit
) {
    val c = LocalStayarColors.current
    val privacyMode = LocalPrivacyMode.current
    val users = remember(agg.users) {
        agg.users
            .filter { it.deletedAt == null }
            .sortedWith(
                compareBy<DomainUser> { DomainConstants.TYPE_ORDER[it.type] ?: 9 }
                    .thenBy { it.createdAt }
                    .thenBy { it.id }
            )
    }
    val attByUser = remember(agg.attendance, dateIso) {
        agg.attendance
            .filter { it.voidedAt == null && it.date == dateIso }
            .associateBy { it.userId }
    }
    val baseHh = agg.project.baseHalfHours

    fun formatAttShort(kind: String, halfHours: Int): String = when (kind) {
        "FULL" -> "${ExactMath.toFaDigits(baseHh / 2)} س عادی"
        "HALF" -> "نصف روز"
        "ABSENT" -> "غایب"
        "HOURS" -> {
            val hStr = ExactMath.toFaDigits((halfHours / 2.0).let {
                if (halfHours % 2 == 0) (halfHours / 2).toString() else String.format(java.util.Locale.US, "%.1f", it).replace('.', '٫')
            })
            val otHh = (halfHours - baseHh).coerceAtLeast(0)
            if (otHh > 0) {
                val otStr = ExactMath.toFaDigits((otHh / 2.0).let {
                    if (otHh % 2 == 0) (otHh / 2).toString() else String.format(java.util.Locale.US, "%.1f", it).replace('.', '٫')
                })
                "$hStr س ($otStr س اضافه)"
            } else {
                "$hStr ساعت"
            }
        }
        else -> "— ثبت‌نشده"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = c.bgElev,
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "جزئیات نفر-روز — ${JalaliCalendar.formatJalaliDisplay(dateIso)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = StayarIcons.Close,
                            contentDescription = "بستن",
                            tint = c.text,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    users.forEach { u ->
                        val rec = attByUser[u.id]
                        val roleLabel = when (u.type) {
                            "master" -> "اوستا"
                            "apprentice" -> "شاگرد"
                            else -> "سایر"
                        }
                        val statusLabel = when {
                            privacyMode -> "•••"
                            rec == null -> "— ثبت‌نشده"
                            else -> formatAttShort(rec.kind, rec.halfHours)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.bgElev,
                            border = BorderStroke(1.dp, c.borderStrong.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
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
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = u.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = c.text
                                    )
                                    Text(
                                        text = "($roleLabel)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textDim
                                    )
                                }
                                Text(
                                    text = statusLabel,
                                    style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                    color = if (rec?.kind == "ABSENT") c.debit else c.text
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        onDismiss()
                        onNavigateAttendance(dateIso)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.primaryBg,
                        contentColor = c.primaryInk
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "مشاهده حضور و غیاب این روز",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun DrilldownAmountRow(
    label: String,
    amount: Long,
    prefix: String,
    valueColor: androidx.compose.ui.graphics.Color
) {
    val c = LocalStayarColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.bgElev,
        border = BorderStroke(1.dp, c.borderStrong.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                fontWeight = FontWeight.Medium,
                color = c.text,
                modifier = Modifier.weight(1f)
            )
            MoneyText(
                amount = amount,
                prefixText = prefix,
                colorOverride = valueColor,
                withUnit = true,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun KpiDetailDialog(
    spec: KpiDetailSpec,
    onDismiss: () -> Unit,
    onNavigateToRecords: ((NavKey) -> Unit)? = null
) {
    val c = LocalStayarColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = c.bgElev,
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            icon = StayarIcons.PieChartPopout,
                            contentDescription = "جزئیات محاسبه شاخص",
                            tone = SectionBadgeTone.GOLD,
                            size = 34.dp
                        )
                        Text(
                            text = "جزئیات محاسبه شاخص",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.text
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = StayarIcons.Close,
                            contentDescription = "بستن",
                            tint = c.text,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                StayarDoubleRuleDivider()

                StayarSubCard(
                    startStripeColor = c.primaryBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = spec.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = c.text,
                            modifier = Modifier.weight(1f)
                        )
                        MoneyText(
                            amount = spec.amount,
                            signed = spec.amount < 0L,
                            colored = false,
                            withUnit = true,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "فرمول: ${spec.formula}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textDim
                    )
                }

                val nonZeroRows = spec.rows.filter { it.second != 0L }
                val absTotal = nonZeroRows.sumOf { abs(it.second).toDouble() }
                if (nonZeroRows.isNotEmpty() && absTotal > 0.0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.bgElev2),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        nonZeroRows.forEach { (_, value) ->
                            val frac = (abs(value).toDouble() / absTotal).toFloat().coerceAtLeast(0.04f)
                            Box(
                                modifier = Modifier
                                    .weight(frac)
                                    .height(10.dp)
                                    .background(if (value >= 0L) c.credit else c.debit)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    spec.rows.forEach { (label, value) ->
                        StayarSubCard(
                            startStripeColor = if (value >= 0L) c.credit else c.debit,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.text,
                                    modifier = Modifier.weight(1f)
                                )
                                MoneyText(
                                    amount = value,
                                    signed = true,
                                    colored = true,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                val target = spec.targetNav
                if (target != null && onNavigateToRecords != null) {
                    Button(
                        onClick = {
                            onDismiss()
                            onNavigateToRecords(target)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.primaryBg,
                            contentColor = c.primaryInk
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "رفتن به رکوردها",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PinnedMetricsDialog(
    options: List<Pair<String, String>>,
    pinnedIds: List<String>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val initial = if (pinnedIds.isEmpty()) options.map { it.first } else pinnedIds
    val selectedState = remember(pinnedIds) {
        androidx.compose.runtime.mutableStateOf(initial.toSet())
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = c.bgElev,
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            icon = StayarIcons.AssessmentActive,
                            contentDescription = "شخصی‌سازی کارت‌ها",
                            tone = SectionBadgeTone.GOLD,
                            size = 32.dp
                        )
                        Text(
                            text = "شخصی‌سازی کارت‌های داشبورد",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.text
                        )
                    }
                    StayarChipButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("بستن", color = c.textDim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                StayarDoubleRuleDivider()
                Text(
                    text = "شاخص‌هایی که می‌خواهید در صفحه داشبورد نمایش داده شوند را انتخاب کنید:",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textDim
                )

                options.forEach { (id, title) ->
                    val checked = id in selectedState.value
                    Surface(
                        onClick = {
                            val next = selectedState.value.toMutableSet()
                            if (checked && next.size > 1) next.remove(id) else next.add(id)
                            selectedState.value = next
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (checked) c.primaryBg.copy(alpha = 0.08f) else c.bgElev2,
                        border = BorderStroke(1.dp, if (checked) c.primaryBg else c.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StayarCheckbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    val next = selectedState.value.toMutableSet()
                                    if (!isChecked && next.size > 1) next.remove(id)
                                    else if (isChecked) next.add(id)
                                    selectedState.value = next
                                }
                            )
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = c.text
                            )
                        }
                    }
                }

                StayarGradientButton(
                    onClick = {
                        val ordered = options.map { it.first }.filter { it in selectedState.value }
                        onSave(ordered)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("ذخیره چیدمان", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
