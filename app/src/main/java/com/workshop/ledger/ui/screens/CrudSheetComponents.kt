package com.workshop.ledger.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.DomainHoliday
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.ui.components.JalaliCalendarDialog
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.icons.StayarCheckbox
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun StayarModalSheetHeader(
    title: String,
    badgeIcon: ImageVector? = null,
    badgeBorderColor: Color? = null,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (badgeIcon != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = c.bgElev2,
                    border = BorderStroke(1.5.dp, badgeBorderColor ?: c.borderStrong),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = c.text,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = c.text
            )
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(a11y.minTouchTarget)
                .testTag("sheet_close_button")
        ) {
            Icon(
                imageVector = StayarIcons.Close,
                contentDescription = "بستن",
                tint = c.text,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun StayarSheetFooter(
    submitLabel: String,
    onCancel: () -> Unit,
    onSubmit: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onCancel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, c.borderStrong),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = a11y.minTouchTarget)
                .testTag("sheet_cancel_button")
        ) {
            Text(
                text = "انصراف",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = c.text
            )
        }
        StayarGradientButton(
            onClick = onSubmit,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = a11y.minTouchTarget)
                .testTag("crud_submit_button")
        ) {
            Text(
                text = submitLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = c.primaryInk,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StayarSheetFieldLabel(
    label: String,
    required: Boolean = false
) {
    val c = LocalStayarColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = c.text
        )
        if (required) {
            Text(
                text = "*",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = c.danger
            )
        }
    }
}

@Composable
fun StayarSheetTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    required: Boolean = false,
    maxLength: Int = 200,
    isLtr: Boolean = false,
    testTag: String = "sheet_text_field",
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StayarSheetFieldLabel(label = label, required = required)
        val fieldContent: @Composable () -> Unit = {
            OutlinedTextField(
                value = value,
                onValueChange = { if (it.length <= maxLength) onValueChange(it) },
                placeholder = if (placeholder.isNotBlank()) {
                    { Text(placeholder, color = c.textMute) }
                } else null,
                singleLine = true,
                textStyle = (if (isLtr) NumericTextStyle else MaterialTheme.typography.bodyLarge).copy(
                    color = c.text
                ),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = c.bgElev,
                    unfocusedContainerColor = c.bgElev,
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.borderStrong
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag(testTag)
            )
        }
        if (isLtr) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                fieldContent()
            }
        } else {
            fieldContent()
        }
    }
}

@Composable
fun StayarSheetDropdown(
    label: String,
    options: List<SelectOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    required: Boolean = false,
    testTag: String = "sheet_dropdown",
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.key == selectedKey }?.label ?: "انتخاب کنید..."

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StayarSheetFieldLabel(label = label, required = required)
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = { expanded = true },
                shape = RoundedCornerShape(12.dp),
                color = c.bgElev,
                border = BorderStroke(1.dp, c.borderStrong),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = a11y.minTouchTarget)
                    .testTag(testTag)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = StayarIcons.ChevronDown,
                        contentDescription = label,
                        tint = c.textDim,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { opt ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = opt.label,
                                fontWeight = if (opt.key == selectedKey) FontWeight.Bold else FontWeight.Normal,
                                color = if (opt.key == selectedKey) c.accent else c.text
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelect(opt.key)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StayarSheetDateStepper(
    label: String,
    dateIso: String,
    onDateChange: (String) -> Unit,
    customHolidays: List<DomainHoliday>,
    projectStartIso: String? = null,
    showStartProjectChip: Boolean = false,
    required: Boolean = true,
    testTag: String = "sheet_date_stepper"
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val todayIso = remember { JalaliCalendar.todayGregIso() }
    var showCalendar by remember { mutableStateOf(false) }

    val (relLabel, relColor) = when {
        dateIso == todayIso -> "امروز" to c.creditBorder
        dateIso > todayIso -> "آینده" to c.info
        else -> "گذشته" to c.brandGold
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StayarSheetFieldLabel(label = label, required = required)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = {
                    val base = dateIso.ifBlank { todayIso }
                    onDateChange(JalaliCalendar.addDaysGregIso(base, -1))
                },
                shape = RoundedCornerShape(12.dp),
                color = c.bgElev,
                border = BorderStroke(1.dp, c.borderStrong),
                modifier = Modifier.size(a11y.minTouchTarget)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = StayarIcons.ChevronRight,
                        contentDescription = "روز قبل",
                        tint = c.text,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Surface(
                onClick = { showCalendar = true },
                shape = RoundedCornerShape(12.dp),
                color = c.bgElev,
                border = BorderStroke(1.dp, c.borderStrong),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = a11y.minTouchTarget)
                    .testTag(testTag)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = StayarIcons.Calendar,
                        contentDescription = "انتخاب تاریخ",
                        tint = c.text,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = JalaliCalendar.formatJalaliDisplay(dateIso.ifBlank { todayIso }),
                        style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = c.text
                    )
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = c.bgElev,
                        border = BorderStroke(1.dp, relColor)
                    ) {
                        Text(
                            text = relLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = relColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Surface(
                onClick = {
                    val base = dateIso.ifBlank { todayIso }
                    onDateChange(JalaliCalendar.addDaysGregIso(base, 1))
                },
                shape = RoundedCornerShape(12.dp),
                color = c.bgElev,
                border = BorderStroke(1.dp, c.borderStrong),
                modifier = Modifier.size(a11y.minTouchTarget)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = StayarIcons.ChevronLeft,
                        contentDescription = "روز بعد",
                        tint = c.text,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SheetQuickDateChip("امروز", selected = dateIso == todayIso) {
                onDateChange(todayIso)
            }
            if (showStartProjectChip && !projectStartIso.isNullOrBlank()) {
                SheetQuickDateChip("شروع پروژه", selected = dateIso == projectStartIso) {
                    onDateChange(projectStartIso)
                }
            } else {
                val yesterdayIso = JalaliCalendar.addDaysGregIso(todayIso, -1)
                SheetQuickDateChip("دیروز", selected = dateIso == yesterdayIso) {
                    onDateChange(yesterdayIso)
                }
            }
            SheetQuickDateChip("−۷ روز", selected = false) {
                val base = dateIso.ifBlank { todayIso }
                onDateChange(JalaliCalendar.addDaysGregIso(base, -7))
            }
        }
    }

    if (showCalendar) {
        JalaliCalendarDialog(
            initialValue = dateIso.ifBlank { todayIso },
            allowEmpty = false,
            customHolidays = customHolidays,
            onDismiss = { showCalendar = false },
            onSelect = { nextIso ->
                onDateChange(nextIso)
                showCalendar = false
            }
        )
    }
}

@Composable
private fun SheetQuickDateChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val c = LocalStayarColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) c.primaryBg else c.bgElev,
        border = BorderStroke(1.dp, if (selected) c.primaryBg else c.borderStrong),
        modifier = Modifier.heightIn(min = 36.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) c.primaryInk else c.textDim
            )
        }
    }
}

@Composable
fun StayarSheetAmountKeypad(
    value: String,
    onValueChange: (String) -> Unit,
    allowZero: Boolean = false,
    testTag: String = "sheet_amount_input"
) {
    val c = LocalStayarColors.current
    var millionMode by remember { mutableStateOf(false) }
    var millionRaw by remember { mutableStateOf("") }

    val parsed = remember(value) { ExactMath.parseMoneyV2(value, "live") }
    val amount = if (value.isBlank() || parsed.isEmpty) 0L else parsed.amount

    fun syncMillionFromToman(toman: Long) {
        if (toman <= 0L) {
            millionRaw = ""
        } else {
            val bd = BigDecimal(toman).divide(BigDecimal(1_000_000L), 6, RoundingMode.DOWN)
                .stripTrailingZeros()
            millionRaw = bd.toPlainString()
        }
    }

    fun applyMillionString(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty() || clean == ".") {
            millionRaw = clean
            onValueChange("")
            return
        }
        val bd = clean.toBigDecimalOrNull() ?: return
        val toman = bd.multiply(BigDecimal(1_000_000L))
            .setScale(0, RoundingMode.FLOOR)
            .toLong()
            .coerceIn(0L, ExactMath.MAX_MONEY)
        millionRaw = clean
        onValueChange(if (toman == 0L && !allowZero) "" else toman.toString())
    }

    fun appendKey(token: String) {
        if (millionMode) {
            val next = when (token) {
                "." -> if (millionRaw.contains('.')) millionRaw else if (millionRaw.isEmpty()) "0." else "$millionRaw."
                "000", "000000" -> millionRaw + token
                else -> (if (millionRaw == "0") token else millionRaw + token)
            }
            if (next.length <= 12) applyMillionString(next)
        } else {
            val cur = if (amount > 0L) amount.toString() else ""
            val combined = (cur + token).trimStart('0').ifEmpty { if (allowZero) "0" else "" }
            if (combined.isEmpty()) {
                onValueChange("")
            } else {
                val nextAmt = ExactMath.parseMoneyV2(combined, "live").amount.coerceIn(0L, ExactMath.MAX_MONEY)
                onValueChange(nextAmt.toString())
            }
        }
    }

    fun addDelta(delta: Long) {
        val next = (amount + delta).coerceIn(0L, ExactMath.MAX_MONEY)
        onValueChange(next.toString())
        if (millionMode) syncMillionFromToman(next)
    }

    fun backspace() {
        if (millionMode) {
            if (millionRaw.isNotEmpty()) applyMillionString(millionRaw.dropLast(1))
        } else {
            val cur = if (amount > 0L) amount.toString() else if (allowZero && value == "0") "0" else ""
            if (cur.length <= 1) onValueChange("") else onValueChange(cur.dropLast(1))
        }
    }

    val displayMain = when {
        millionMode && millionRaw.isNotEmpty() -> ExactMath.toFaDigits(millionRaw.replace('.', '٫'))
        value.isBlank() || parsed.isEmpty -> ExactMath.toFaDigits("0")
        else -> ExactMath.formatMoneyFa(amount)
    }
    val wordsLine = when {
        value.isBlank() && amount == 0L -> "مبلغ را وارد کنید"
        amount == 0L && allowZero -> "صفر تومان"
        amount > 0L -> ExactMath.numToFaWord(amount, withUnit = true)
        else -> "مبلغ را وارد کنید"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev2,
            border = BorderStroke(1.dp, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = displayMain,
                        style = NumericTextStyle.copy(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = c.text,
                        maxLines = 1
                    )
                    Text(
                        text = wordsLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textDim
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (millionMode) "میلیون" else "تومان",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.textDim
                        )
                        IconButton(
                            onClick = {
                                millionRaw = ""
                                onValueChange("")
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = StayarIcons.Close,
                                contentDescription = "پاک کردن مبلغ",
                                tint = c.text,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            millionMode = !millionMode
                            if (millionMode) syncMillionFromToman(amount)
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = if (millionMode) c.primaryBg else c.bgElev,
                        border = BorderStroke(1.dp, if (millionMode) c.primaryBg else c.borderStrong),
                        modifier = Modifier.heightIn(min = 34.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (millionMode) "حالت تومان" else "میلیون تومان",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (millionMode) c.primaryInk else c.text
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickIncrementPill("+۱۰۰ هزار", Modifier.weight(1f)) { addDelta(100_000L) }
            QuickIncrementPill("+۲۵۰ هزار", Modifier.weight(1f)) { addDelta(250_000L) }
            QuickIncrementPill("+۵۰۰ هزار", Modifier.weight(1f)) { addDelta(500_000L) }
            Surface(
                onClick = { backspace() },
                shape = RoundedCornerShape(999.dp),
                color = c.bgElev,
                border = BorderStroke(1.dp, c.borderStrong),
                modifier = Modifier.heightIn(min = 38.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = StayarIcons.Backspace,
                        contentDescription = "حذف رقم",
                        tint = c.text,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "پاک",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = c.text
                    )
                }
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val rows = listOf(
                listOf("1" to "۱", "2" to "۲", "3" to "۳"),
                listOf("4" to "۴", "5" to "۵", "6" to "۶"),
                listOf("7" to "۷", "8" to "۸", "9" to "۹"),
                listOf(
                    "000" to "۰۰۰",
                    (if (millionMode) "." else "0") to (if (millionMode) "٫" else "۰"),
                    "000000" to "۰۰۰٬۰۰۰"
                )
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEachIndexed { rIdx, rowKeys ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowKeys.forEach { (tok, label) ->
                            val isSpecial = rIdx == 3 && (tok == "000" || tok == "000000")
                            Surface(
                                onClick = { appendKey(tok) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSpecial) c.bgElev2 else c.bgElev,
                                border = BorderStroke(1.dp, c.border),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = NumericTextStyle.copy(
                                            fontSize = if (isSpecial) 15.sp else 18.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = c.text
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

@Composable
private fun QuickIncrementPill(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = LocalStayarColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = c.bgElev,
        border = BorderStroke(1.dp, c.borderStrong),
        modifier = modifier.heightIn(min = 38.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)
        ) {
            Text(
                text = label,
                style = NumericTextStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                color = c.text,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StayarSheetActiveRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = LocalStayarColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.bgElev2,
        border = BorderStroke(1.dp, c.borderStrong),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = c.textDim
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                StayarCheckbox(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    contentDescription = label
                )
                Text(
                    text = if (checked) "فعال" else "غیرفعال",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = c.text
                )
            }
        }
    }
}

@Composable
fun StayarSheetAttachmentRow(
    pendingPhotoUri: Uri?,
    onPickPhoto: () -> Unit
) {
    val c = LocalStayarColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        StayarChipButton(onClick = onPickPhoto) {
            Icon(
                imageVector = StayarIcons.Camera,
                contentDescription = null,
                tint = c.accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (pendingPhotoUri != null) "عکس رسید انتخاب شد" else "افزودن عکس رسید",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = c.text
            )
        }
    }
}
