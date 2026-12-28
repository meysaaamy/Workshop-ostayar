package com.workshop.ledger.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.workshop.ledger.ui.icons.StayarIcons
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.workshop.ledger.domain.DomainHoliday
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.StayarDomainHelpers.OfficialHolidays
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle

@Composable
fun JalaliDateInput(
    value: String,
    onChange: (String) -> Unit,
    label: String? = null,
    required: Boolean = false,
    allowEmpty: Boolean = false,
    placeholder: String = "انتخاب تاریخ جلالی",
    testTag: String = "jalali_date_input",
    modifier: Modifier = Modifier,
    customHolidays: List<DomainHoliday> = emptyList(),
    showQuickChips: Boolean = true
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    var showDialog by remember { mutableStateOf(false) }

    val holidayDesc = remember(value, customHolidays) {
        if (value.isBlank()) null
        else {
            val (kind, detail) = OfficialHolidays.combinedHolidayInfo(value, customHolidays)
            when {
                detail.isNullOrBlank() || kind == "جمعه" -> JalaliCalendar.holidayTitle(
                    value,
                    customHolidays,
                    OfficialHolidays.lunarMapForIsoDate(value)
                )
                else -> "[$kind] $detail"
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (label != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = c.text
                    )
                    if (required) {
                        Text(
                            text = "*",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.danger
                        )
                    }
                }
                if (!holidayDesc.isNullOrBlank()) {
                    Text(
                        text = holidayDesc,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = c.debit
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { showDialog = true },
                shape = RoundedCornerShape(10.dp),
                color = c.bgElev2,
                border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = a11y.minTouchTarget)
                    .testTag(testTag)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (value.isNotBlank()) {
                            "${JalaliCalendar.formatJalaliDisplay(value)} — ${JalaliCalendar.formatJalaliVerbose(value)}"
                        } else {
                            placeholder
                        },
                        style = NumericTextStyle.copy(
                            fontSize = 14.sp,
                            fontWeight = if (value.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (value.isNotBlank()) c.text else c.textMute,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = StayarIcons.Calendar,
                        contentDescription = "انتخاب تاریخ شمسی",
                        tint = c.textDim,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (allowEmpty && value.isNotBlank()) {
                OutlinedButton(
                    onClick = { onChange("") },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
                    modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                ) {
                    Icon(
                        imageVector = StayarIcons.Close,
                        contentDescription = "پاک کردن تاریخ",
                        tint = c.text,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (showQuickChips) {
            val todayIso = remember { JalaliCalendar.todayGregIso() }
            val yesterdayIso = remember(todayIso) { JalaliCalendar.addDaysGregIso(todayIso, -1) }
            val monthStartIso = remember(todayIso) {
                val p = JalaliCalendar.parseGregIso(todayIso)
                if (p == null) todayIso else {
                    val j = JalaliCalendar.d2j(p.jdn)
                    JalaliCalendar.jdnToGregIso(JalaliCalendar.j2d(j.jy, j.jm, 1))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickDateChip("امروز", selected = value == todayIso) { onChange(todayIso) }
                QuickDateChip("دیروز", selected = value == yesterdayIso) { onChange(yesterdayIso) }
                QuickDateChip("اول ماه", selected = value == monthStartIso) { onChange(monthStartIso) }
            }
        }
    }

    if (showDialog) {
        JalaliCalendarDialog(
            initialValue = value,
            allowEmpty = allowEmpty,
            customHolidays = customHolidays,
            onDismiss = { showDialog = false },
            onSelect = { nextIso ->
                onChange(nextIso)
                showDialog = false
            }
        )
    }
}

@Composable
private fun QuickDateChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val c = LocalStayarColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) c.primaryBg else c.bgElev,
        border = BorderStroke(1.dp, if (selected) c.primaryBg else c.border),
        modifier = Modifier.heightIn(min = 36.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) c.primaryInk else c.textDim
            )
        }
    }
}

@Composable
internal fun JalaliCalendarDialog(
    initialValue: String,
    allowEmpty: Boolean,
    customHolidays: List<DomainHoliday>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val todayIso = remember { JalaliCalendar.todayGregIso() }
    val yesterdayIso = remember(todayIso) { JalaliCalendar.addDaysGregIso(todayIso, -1) }
    val anchorGreg = remember(initialValue, todayIso) {
        JalaliCalendar.parseGregIso(initialValue.ifBlank { todayIso })
            ?: JalaliCalendar.parseGregIso(todayIso)!!
    }
    val anchorJal = remember(anchorGreg) { JalaliCalendar.d2j(anchorGreg.jdn) }

    var viewJy by remember { mutableIntStateOf(anchorJal.jy) }
    var viewJm by remember { mutableIntStateOf(anchorJal.jm) }
    var manualText by remember {
        mutableStateOf(
            if (initialValue.isNotBlank()) JalaliCalendar.formatJalaliDisplay(initialValue) else ""
        )
    }
    var manualErr by remember { mutableStateOf("") }

    val lunarMap = remember(viewJy) {
        OfficialHolidays.lunarMapForJalaliYear(viewJy)
    }
    val monthGrid = remember(viewJy, viewJm, customHolidays, lunarMap) {
        JalaliCalendar.buildJalaliMonthCells(
            viewJy,
            viewJm,
            customHolidays = customHolidays,
            lunarHolidaysByIso = lunarMap
        )
    }

    val monthFirstOfView = remember(viewJy, viewJm) {
        JalaliCalendar.jdnToGregIso(JalaliCalendar.j2d(viewJy, viewJm, 1))
    }

    fun stepMonth(delta: Int) {
        var m = viewJm + delta
        var y = viewJy
        if (m > 12) {
            m = 1
            y += 1
        } else if (m < 1) {
            m = 12
            y -= 1
        }
        viewJy = y
        viewJm = m
    }

    fun applyManual() {
        if (manualText.isBlank()) {
            if (allowEmpty) {
                onSelect("")
            } else {
                manualErr = DomainStrings.V_BAD_DATE
            }
            return
        }
        val iso = JalaliCalendar.parseJalaliText(manualText)
        if (iso == null) {
            manualErr = DomainStrings.V_BAD_DATE
            return
        }
        onSelect(iso)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev,
            border = BorderStroke(a11y.cardBorderWidth, c.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionIconBadge(
                            icon = StayarIcons.Calendar,
                            contentDescription = "انتخاب تاریخ شمسی",
                            tone = SectionBadgeTone.GOLD,
                            size = 34.dp
                        )
                        Text(
                            text = "انتخاب تاریخ شمسی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.text
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = StayarIcons.Close,
                            contentDescription = "بستن تقویم",
                            tint = c.textDim
                        )
                    }
                }
                StayarDoubleRuleDivider()

                // Month & Year Stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StayarChipButton(
                        onClick = { stepMonth(-1) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = StayarIcons.ChevronRight,
                            contentDescription = "ماه قبل",
                            tint = c.text
                        )
                    }
                    Text(
                        text = "${JalaliCalendar.JALALI_MONTH_NAMES[viewJm - 1]} ${ExactMath.toFaDigits(viewJy)}",
                        style = NumericTextStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold),
                        color = c.text
                    )
                    StayarChipButton(
                        onClick = { stepMonth(1) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = StayarIcons.ChevronLeft,
                            contentDescription = "ماه بعد",
                            tint = c.text
                        )
                    }
                }

                // Weekday headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    JalaliCalendar.JALALI_WEEKDAYS_SHORT.forEachIndexed { idx, w ->
                        Text(
                            text = w,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (idx == 6) c.debit else c.textDim,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Calendar Cells Grid (6 rows max, 7 columns)
                val totalSlots = monthGrid.leadingBlanks + monthGrid.days.size
                val rows = (totalSlots + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (col in 0 until 7) {
                                val slot = r * 7 + col
                                val dayIdx = slot - monthGrid.leadingBlanks
                                if (dayIdx < 0 || dayIdx >= monthGrid.days.size) {
                                    Spacer(modifier = Modifier.weight(1f).heightIn(min = 42.dp))
                                } else {
                                    val cell = monthGrid.days[dayIdx]
                                    val isSelected = cell.iso == initialValue
                                    val isToday = cell.iso == todayIso
                                    val isHoliday = cell.isHoliday || cell.weekdayIdx == 6
                                    val cellBg = when {
                                        isSelected -> c.primaryBg
                                        isToday -> c.bgElev2
                                        else -> Color.Transparent
                                    }
                                    val cellFg = when {
                                        isSelected -> c.primaryInk
                                        isHoliday -> c.debit
                                        else -> c.text
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 42.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(cellBg)
                                            .then(
                                                if (isToday && !isSelected) {
                                                    Modifier.border(a11y.cardBorderWidth, c.primaryBg, RoundedCornerShape(8.dp))
                                                } else Modifier
                                            )
                                            .clickable { onSelect(cell.iso) }
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = ExactMath.toFaDigits(cell.jd),
                                                style = NumericTextStyle.copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = cellFg
                                            )
                                            if (cell.isHoliday && !cell.holidayTitle.isNullOrBlank() && cell.weekdayIdx != 6) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) c.primaryInk else c.debit)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Selected day holiday badge if any
                val selHolidayInfo = remember(initialValue, customHolidays) {
                    if (initialValue.isNotBlank()) OfficialHolidays.combinedHolidayInfo(initialValue, customHolidays)
                    else "" to null
                }
                if (!selHolidayInfo.second.isNullOrBlank()) {
                    Text(
                        text = if (selHolidayInfo.first.isNotEmpty() && selHolidayInfo.first != "جمعه") {
                            "مناسبت تاریخ انتخابی (${selHolidayInfo.first}): ${selHolidayInfo.second}"
                        } else {
                            "مناسبت تاریخ انتخابی: ${selHolidayInfo.second}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = c.debit
                    )
                }
                if (!OfficialHolidays.hasYearCoverage(viewJy)) {
                    Text(
                        text = "${DomainStrings.NO_HOLIDAYS} (${ExactMath.toFaDigits(viewJy)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMute
                    )
                }

                HorizontalDivider(color = c.border)

                // Direct manual Jalali entry
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = manualText,
                            onValueChange = {
                                manualText = it
                                manualErr = ""
                            },
                            placeholder = {
                                Text(
                                    text = "1404/01/20",
                                    style = NumericTextStyle.copy(fontSize = 13.sp),
                                    color = c.textMute,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            singleLine = true,
                            textStyle = NumericTextStyle.copy(
                                fontSize = 13.sp,
                                color = c.text,
                                textAlign = TextAlign.Center
                            ),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = c.bgElev2,
                                unfocusedContainerColor = c.bgElev2,
                                focusedBorderColor = c.accent,
                                unfocusedBorderColor = c.borderStrong
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    StayarChipButton(
                        onClick = { applyManual() },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                    ) {
                        Text("ثبت دستی", color = c.text, fontWeight = FontWeight.Bold)
                    }
                }

                if (manualErr.isNotEmpty()) {
                    Text(
                        text = manualErr,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = c.danger
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StayarGradientButton(
                        onClick = { onSelect(todayIso) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = a11y.minTouchTarget)
                    ) {
                        Text(
                            text = "امروز (${JalaliCalendar.formatJalaliDisplay(todayIso)})",
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                    StayarChipButton(
                        onClick = { onSelect(yesterdayIso) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                    ) {
                        Text("دیروز", color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                    StayarChipButton(
                        onClick = { onSelect(monthFirstOfView) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                    ) {
                        Text("اول ماه", color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }

                if (allowEmpty) {
                    StayarChipButton(
                        onClick = { onSelect("") },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = a11y.minTouchTarget)
                    ) {
                        Text("بدون محدودیت تاریخ", color = c.text, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
