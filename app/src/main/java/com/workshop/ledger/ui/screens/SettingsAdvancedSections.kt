package com.workshop.ledger.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.workshop.ledger.domain.AppPrefs
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainHoliday
import com.workshop.ledger.domain.DomainOperator
import com.workshop.ledger.domain.DomainPeriod
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.JalaliDateInput
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarMotionEasing

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsAppearanceAndA11yCard(
    agg: ProjectAggregate,
    appPrefs: AppPrefs,
    vm: StayarViewModel
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val context = LocalContext.current
    val hasLightSensor = remember(context) {
        (context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)
            ?.getDefaultSensor(Sensor.TYPE_LIGHT) != null
    }
    val currentTheme = agg.project.theme.ifBlank { appPrefs.theme }

    StayarCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionIconBadge(
                icon = if (currentTheme == "dark") StayarIcons.DarkMode else StayarIcons.LightMode,
                tone = SectionBadgeTone.GOLD
            )
            Text("ظاهر، نور آفتاب و دسترسی‌پذیری", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = c.text, modifier = Modifier.weight(1f))
        }
        StayarDoubleRuleDivider()

        Text("تم برنامه", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("system" to "سیستم", "light" to "روشن", "dark" to "تاریک").forEach { (key, label) ->
                val selected = currentTheme == key
                val tintBg by animateColorAsState(
                    targetValue = if (selected) c.primaryBg else c.bgElev2,
                    animationSpec = if (a11y.reduceMotion) snap() else tween(200, easing = StayarMotionEasing),
                    label = "theme_btn_bg_$key"
                )
                StayarChipButton(
                    onClick = { vm.setThemeMode(key) },
                    containerColor = tintBg,
                    contentColor = if (selected) c.primaryInk else c.text,
                    borderColor = if (selected) c.primaryBg else c.borderStrong,
                    modifier = Modifier.weight(1f).testTag("settings_theme_$key")
                ) {
                    val themeIcon = when (key) {
                        "light" -> StayarIcons.LightMode
                        "dark" -> StayarIcons.DarkMode
                        else -> null
                    }
                    if (themeIcon != null) {
                        Icon(themeIcon, contentDescription = null, tint = if (selected) c.primaryInk else c.text, modifier = Modifier.size(16.dp))
                        androidx.compose.foundation.layout.Spacer(Modifier.width(4.dp))
                    }
                    Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
        StayarChipButton(
            onClick = { vm.cycleTheme() },
            modifier = Modifier.fillMaxWidth().testTag("settings_cycle_theme_button")
        ) {
            val label = when (currentTheme) {
                "light" -> "روشن"
                "dark" -> "تاریک"
                else -> "سیستم"
            }
            Text("پوسته ظاهری فعلی: $label (چرخش سریع)", color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("حالت مشکی خالص (OLED)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.text)
                Text("مناسب نمایشگرهای OLED در تم تاریک", style = MaterialTheme.typography.labelSmall, color = c.textDim)
            }
            Switch(checked = appPrefs.oledMode, onCheckedChange = { vm.setOledMode(it) }, modifier = Modifier.testTag("settings_oled_switch"))
        }

        Text("حالت آفتاب (خوانایی زیر نور مستقیم خورشید)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("off" to "خاموش", "on" to "روشن", "auto" to "خودکار").forEach { (key, label) ->
                val selected = appPrefs.sunMode == key
                val tintBg by animateColorAsState(
                    targetValue = if (selected) c.primaryBg else c.bgElev2,
                    animationSpec = if (a11y.reduceMotion) snap() else tween(200, easing = StayarMotionEasing),
                    label = "sun_btn_bg_$key"
                )
                StayarChipButton(
                    onClick = { vm.setSunMode(key, sensorAvailable = hasLightSensor) },
                    containerColor = tintBg,
                    contentColor = if (selected) c.primaryInk else c.text,
                    borderColor = if (selected) c.primaryBg else c.borderStrong,
                    modifier = Modifier.weight(1f).testTag("settings_sun_$key")
                ) {
                    Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        HorizontalDivider(color = c.border)

        Text("اندازه متن", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(100 to "۱۰۰٪ (عادی)", 115 to "۱۱۵٪ (درشت)", 130 to "۱۳۰٪ (بزرگ)").forEach { (pct, label) ->
                val selected = appPrefs.textScalePct == pct
                val tintBg by animateColorAsState(
                    targetValue = if (selected) c.primaryBg else c.bgElev2,
                    animationSpec = if (a11y.reduceMotion) snap() else tween(200, easing = StayarMotionEasing),
                    label = "scale_btn_bg_$pct"
                )
                StayarChipButton(
                    onClick = { vm.setTextScalePct(pct) },
                    containerColor = tintBg,
                    contentColor = if (selected) c.primaryInk else c.text,
                    borderColor = if (selected) c.primaryBg else c.borderStrong,
                    modifier = Modifier.weight(1f).testTag("settings_scale_$pct")
                ) {
                    Text(label, style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("حالت دستکش کارگاهی (دکمه‌های ۵۶dp)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.text)
                Text("بزرگ‌کردن نواحی لمس برای محیط کارگاهی", style = MaterialTheme.typography.labelSmall, color = c.textDim)
            }
            Switch(checked = appPrefs.gloveMode, onCheckedChange = { vm.setGloveMode(it) }, modifier = Modifier.testTag("settings_glove_switch"))
        }

        Text("تراکم کارت‌ها", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("S" to "فشرده (S)", "M" to "متعادل (M)", "L" to "باز (L)").forEach { (key, label) ->
                val selected = appPrefs.density == key
                val tintBg by animateColorAsState(
                    targetValue = if (selected) c.primaryBg else c.bgElev2,
                    animationSpec = if (a11y.reduceMotion) snap() else tween(200, easing = StayarMotionEasing),
                    label = "density_btn_bg_$key"
                )
                StayarChipButton(
                    onClick = { vm.setDensity(key) },
                    containerColor = tintBg,
                    contentColor = if (selected) c.primaryInk else c.text,
                    borderColor = if (selected) c.primaryBg else c.borderStrong,
                    modifier = Modifier.weight(1f).testTag("settings_density_$key")
                ) {
                    Text(label, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }

        StayarSubCard(
            startStripeColor = c.brandGold,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_appearance_preview")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "پیش‌نمایش زنده ظاهر و اندازه متن",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                    Text(
                        text = "مقیاس ${ExactMath.toFaDigits(appPrefs.textScalePct)}٪ • تراکم ${appPrefs.density}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textDim
                    )
                }
                Text(
                    text = "${ExactMath.formatMoneyFa(1_250_000L)} تومان",
                    style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                    color = c.accent
                )
            }
        }

        Text("کاهش انیمیشن و حرکت", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(null to "پیرو سیستم", true to "کاهش حرکت", false to "انیمیشن کامل").forEach { (value, label) ->
                val selected = appPrefs.reduceMotionOverride == value
                val tintBg by animateColorAsState(
                    targetValue = if (selected) c.primaryBg else c.bgElev2,
                    animationSpec = if (a11y.reduceMotion) snap() else tween(200, easing = StayarMotionEasing),
                    label = "motion_btn_bg_$label"
                )
                StayarChipButton(
                    onClick = { vm.setReduceMotionOverride(value) },
                    containerColor = tintBg,
                    contentColor = if (selected) c.primaryInk else c.text,
                    borderColor = if (selected) c.primaryBg else c.borderStrong,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(label, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }

        HorizontalDivider(color = c.border)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("جلوه‌های صوتی", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.text)
            Switch(checked = appPrefs.soundEnabled, onCheckedChange = { vm.setSoundEnabled(it) })
        }
        if (appPrefs.soundEnabled) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "صدای ملایم", 2 to "متوسط", 3 to "بلند").forEach { (vol, label) ->
                    val selected = appPrefs.soundVolume == vol
                    val tintBg by animateColorAsState(
                        targetValue = if (selected) c.primaryBg else c.bgElev2,
                        animationSpec = if (a11y.reduceMotion) snap() else tween(200, easing = StayarMotionEasing),
                        label = "vol_btn_bg_$vol"
                    )
                    StayarChipButton(
                        onClick = { vm.setSoundVolume(vol) },
                        containerColor = tintBg,
                        contentColor = if (selected) c.primaryInk else c.text,
                        borderColor = if (selected) c.primaryBg else c.borderStrong,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(label, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("لرزش لمسی", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.text)
            Switch(checked = appPrefs.vibrateEnabled, onCheckedChange = { vm.setVibrateEnabled(it) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsDefaultsOperatorsHolidaysCards(
    appPrefs: AppPrefs,
    vm: StayarViewModel
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current

    var defBaseHh by remember(appPrefs.defaultBaseHalfHours) { mutableIntStateOf(appPrefs.defaultBaseHalfHours) }
    var defOt by remember(appPrefs.defaultOvertimeFactor) { mutableStateOf(appPrefs.defaultOvertimeFactor) }
    var defAbs by remember(appPrefs.defaultAbsentPenalty) { mutableStateOf(appPrefs.defaultAbsentPenalty) }
    var defBasis by remember(appPrefs.defaultProfitBasis) { mutableStateOf(appPrefs.defaultProfitBasis) }

    var newOperatorName by remember { mutableStateOf("") }
    var newHolidayDate by remember { mutableStateOf(JalaliCalendar.todayGregIso()) }
    var newHolidayTitle by remember { mutableStateOf("") }

    // Card: Calc Defaults for new projects
    StayarCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionIconBadge(icon = StayarIcons.Settings, tone = SectionBadgeTone.DEFAULT)
            Column(modifier = Modifier.weight(1f)) {
                Text("مقادیر پیش‌فرض برای پروژه‌های جدید", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = c.text)
                Text("هنگام ساخت پروژه خالی جدید، ساعت پایه و ضرایب زیر به‌صورت خودکار اعمال می‌شوند.", style = MaterialTheme.typography.labelSmall, color = c.textDim)
            }
        }
        StayarDoubleRuleDivider()

        Text("ساعت پایه روزانه پیش‌فرض", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(12 to "۶ ساعت", 16 to "۸ ساعت", 18 to "۹ ساعت", 20 to "۱۰ ساعت").forEach { (hh, label) ->
                val selected = defBaseHh == hh
                StayarChipButton(
                    onClick = { defBaseHh = hh },
                    containerColor = if (selected) c.primaryBg else c.bgElev2,
                    contentColor = if (selected) c.primaryInk else c.text,
                    borderColor = if (selected) c.primaryBg else c.borderStrong
                ) {
                    Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = defOt,
                    onValueChange = { defOt = it },
                    label = { Text("ضریب اضافه‌کار") },
                    singleLine = true,
                    textStyle = NumericTextStyle.copy(fontSize = 13.sp, textAlign = TextAlign.Center),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = defAbs,
                    onValueChange = { defAbs = it },
                    label = { Text("کسر غیبت") },
                    singleLine = true,
                    textStyle = NumericTextStyle.copy(fontSize = 13.sp, textAlign = TextAlign.Center),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("cash" to "نقدی", "commitment" to "تعهدی").forEach { (k, label) ->
                val selected = defBasis == k
                StayarChipButton(
                    onClick = { defBasis = k },
                    containerColor = if (selected) c.primaryBg else c.bgElev2,
                    contentColor = if (selected) c.primaryInk else c.text,
                    borderColor = if (selected) c.primaryBg else c.borderStrong,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        StayarDoubleRuleDivider()
        StayarGradientButton(
            onClick = { vm.setCalcDefaults(defBaseHh, defOt, defAbs, defBasis) },
            modifier = Modifier.fillMaxWidth().testTag("settings_save_calc_defaults_button")
        ) {
            Text("ذخیره پیش‌فرض پروژه‌های جدید", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }

    // Card: Operators (شرکا)
    StayarCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionIconBadge(icon = StayarIcons.Groups, tone = SectionBadgeTone.CREDIT)
            Column(modifier = Modifier.weight(1f)) {
                Text("اپراتورها / شرکای ثبت‌کننده سند", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = c.text)
                Text("نام ثبت‌کننده در تاریخچه تغییرات و گزارش‌ها ذخیره می‌شود.", style = MaterialTheme.typography.labelSmall, color = c.textDim)
            }
        }
        StayarDoubleRuleDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newOperatorName,
                onValueChange = { newOperatorName = it },
                placeholder = { Text("نام شریک / اپراتور جدید...") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = c.bgElev2,
                    unfocusedContainerColor = c.bgElev2,
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.borderStrong
                ),
                modifier = Modifier.weight(1f).testTag("settings_operator_input")
            )
            StayarGradientButton(
                onClick = {
                    val clean = newOperatorName.trim().take(60)
                    if (clean.isEmpty()) {
                        vm.showToast(DomainStrings.V_REQUIRED, isError = true)
                    } else {
                        val op = DomainOperator(
                            id = DomainConstants.makeId("op"),
                            name = clean,
                            active = true,
                            createdAt = System.currentTimeMillis()
                        )
                        vm.setOperators(appPrefs.operators + op, activeOperatorId = op.id)
                        newOperatorName = ""
                    }
                },
                modifier = Modifier.testTag("settings_operator_add_button")
            ) {
                Icon(StayarIcons.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        if (appPrefs.operators.isNotEmpty()) {
            appPrefs.operators.forEach { op ->
                val isActiveOp = appPrefs.lastOperatorId == op.id
                StayarSubCard(
                    borderColor = if (isActiveOp) c.accent else c.border,
                    startStripeColor = if (isActiveOp) c.credit else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(op.name, fontWeight = FontWeight.Bold, color = c.text)
                            Text(
                                text = if (isActiveOp) "اپراتور فعال کنونی" else "برای فعال‌سازی کلیک کنید",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActiveOp) c.accent else c.textDim
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (!isActiveOp) {
                                StayarChipButton(
                                    onClick = { vm.setLastOperatorId(op.id) },
                                    contentColor = c.accent
                                ) {
                                    Text("انتخاب", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            IconButton(
                                onClick = {
                                    vm.setOperators(appPrefs.operators.filter { it.id != op.id })
                                },
                                modifier = Modifier.size(a11y.minTouchTarget)
                            ) {
                                Icon(StayarIcons.Delete, contentDescription = "حذف اپراتور", tint = c.danger)
                            }
                        }
                    }
                }
            }
        }
    }

    // Card: Custom Holidays
    StayarCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionIconBadge(icon = StayarIcons.Calendar, tone = SectionBadgeTone.GOLD)
            Text("تعطیلات رسمی و روزهای تعطیل کارگاه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = c.text, modifier = Modifier.weight(1f))
        }
        StayarDoubleRuleDivider()
        JalaliDateInput(
            label = "تاریخ تعطیل",
            allowEmpty = false,
            value = newHolidayDate,
            customHolidays = appPrefs.customHolidays,
            onChange = { newHolidayDate = it },
            testTag = "settings_holiday_date"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newHolidayTitle,
                onValueChange = { newHolidayTitle = it },
                placeholder = { Text("عنوان تعطیلی (مثلاً عید / بارندگی)...") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = c.bgElev2,
                    unfocusedContainerColor = c.bgElev2,
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.borderStrong
                ),
                modifier = Modifier.weight(1f).testTag("settings_holiday_title_input")
            )
            StayarGradientButton(
                onClick = {
                    val title = newHolidayTitle.trim().take(60)
                    if (!JalaliCalendar.isValidGregIso(newHolidayDate)) {
                        vm.showToast(DomainStrings.V_BAD_DATE, isError = true)
                    } else if (title.isEmpty()) {
                        vm.showToast(DomainStrings.V_REQUIRED, isError = true)
                    } else {
                        val next = (appPrefs.customHolidays.filter { it.date != newHolidayDate } +
                            DomainHoliday(newHolidayDate, title)).sortedBy { it.date }
                        vm.setCustomHolidays(next)
                        newHolidayTitle = ""
                    }
                },
                modifier = Modifier.testTag("settings_holiday_add_button")
            ) {
                Text("افزودن", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        if (appPrefs.customHolidays.isEmpty()) {
            Text(DomainStrings.NO_HOLIDAYS, style = MaterialTheme.typography.bodySmall, color = c.textDim)
        } else {
            appPrefs.customHolidays.forEach { h ->
                StayarSubCard(startStripeColor = c.brandGold, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(h.title, fontWeight = FontWeight.Bold, color = c.text)
                            Text(
                                text = JalaliCalendar.formatJalaliDisplay(h.date),
                                style = NumericTextStyle.copy(fontSize = 11.sp),
                                color = c.textDim
                            )
                        }
                        IconButton(
                            onClick = {
                                vm.setCustomHolidays(appPrefs.customHolidays.filter { it.date != h.date })
                            },
                            modifier = Modifier.size(a11y.minTouchTarget)
                        ) {
                            Icon(StayarIcons.Delete, contentDescription = "حذف تعطیلی", tint = c.danger)
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = c.border)
        var showOfficialHolidays by remember { mutableStateOf(false) }
        val currentJy = remember {
            val today = JalaliCalendar.todayGregIso()
            val g = JalaliCalendar.parseGregIso(today)
            if (g != null) JalaliCalendar.d2j(g.jdn).jy else 1405
        }
        val officialYearList = remember(currentJy) {
            com.workshop.ledger.domain.StayarDomainHelpers.OfficialHolidays.officialHolidaysForJalaliYear(currentJy)
        }
        StayarChipButton(
            onClick = { showOfficialHolidays = !showOfficialHolidays },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_official_holidays_toggle")
        ) {
            Text(
                text = if (showOfficialHolidays) {
                    "بستن فهرست تعطیلات رسمی سال ${ExactMath.toFaDigits(currentJy)}"
                } else {
                    "نمایش تعطیلات رسمی سال ${ExactMath.toFaDigits(currentJy)} (${ExactMath.toFaDigits(officialYearList.size)} مورد)"
                },
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = c.text
            )
        }
        if (showOfficialHolidays) {
            if (!com.workshop.ledger.domain.StayarDomainHelpers.OfficialHolidays.hasYearCoverage(currentJy)) {
                Text(
                    text = DomainStrings.NO_HOLIDAYS,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMute
                )
            }
            officialYearList.forEach { oh ->
                StayarSubCard(startStripeColor = c.debitAccent, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(oh.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = c.text, modifier = Modifier.weight(1f))
                        Text(
                            text = JalaliCalendar.formatJalaliDisplay(oh.date),
                            style = NumericTextStyle.copy(fontSize = 11.sp),
                            color = c.debit
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun UnlockPeriodTypedDialog(
    period: DomainPeriod,
    onCancel: () -> Unit,
    onConfirmUnlock: (String) -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    var phrase by remember { mutableStateOf("") }
    val fromFa = if (period.rangeFrom.isNotBlank()) JalaliCalendar.formatJalali(period.rangeFrom, "short") else "ابتدا"
    val toFa = if (period.rangeTo.isNotBlank()) JalaliCalendar.formatJalali(period.rangeTo, "short") else "امروز"

    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev,
            border = BorderStroke(2.dp, c.borderStrong),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionIconBadge(icon = StayarIcons.LockOpen, tone = SectionBadgeTone.GOLD)
                    Text("باز کردن قفل دوره ($fromFa تا $toFa)", fontWeight = FontWeight.ExtraBold, color = c.text, modifier = Modifier.weight(1f))
                }
                StayarDoubleRuleDivider()
                Text(
                    text = "برای باز کردن دوره قفل‌شده، عبارت دقیق «باز کردن» را تایپ کنید تا اسنپ‌شات ایمنی پیش از بازگشایی ثبت شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textDim
                )
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    placeholder = { Text("تایپ: باز کردن") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("settings_unlock_period_phrase_input")
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StayarChipButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("انصراف", color = c.text)
                    }
                    StayarGradientButton(
                        onClick = { onConfirmUnlock(phrase) },
                        enabled = phrase.trim() == "باز کردن",
                        modifier = Modifier.weight(1f).testTag("settings_unlock_period_confirm_button")
                    ) {
                        Text("باز کردن دوره", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
