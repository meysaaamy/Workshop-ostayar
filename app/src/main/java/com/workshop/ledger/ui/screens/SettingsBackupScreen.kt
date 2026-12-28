package com.workshop.ledger.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.biometric.BiometricManager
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.data.BackupSnapshotSummary
import com.workshop.ledger.domain.AppPrefs
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainPeriod
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.ui.StableList
import com.workshop.ledger.ui.StayarBiometricHelper
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.ConfirmDialog
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.JalaliDateInput
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.WorkshopIllustKind
import com.workshop.ledger.ui.components.WorkshopIllustration
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarGradients

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsBackupScreen(
    agg: ProjectAggregate,
    appPrefs: AppPrefs,
    snapshots: StableList<BackupSnapshotSummary>,
    vm: StayarViewModel,
    pinSetRecoveryCode: String? = null
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        vm.ensureBackupSnapshotsLoaded()
    }

    var renameInput by remember(agg.project.id, agg.project.name) { mutableStateOf(agg.project.name) }
    var customOt by remember(agg.project.id, agg.project.overtimeFactor) { mutableStateOf(agg.project.overtimeFactor) }
    var customAbs by remember(agg.project.id, agg.project.absentPenalty) { mutableStateOf(agg.project.absentPenalty) }
    var pinInput by remember { mutableStateOf("") }
    var showLockConfirm by remember { mutableStateOf(false) }
    var periodToUnlock by remember { mutableStateOf<DomainPeriod?>(null) }

    val lockedPeriods = remember(agg.periods) {
        agg.periods.filter { it.status == "locked" }
    }

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Project Name & Profit Basis
        item {
            StayarCard(
                showBlueprintCorner = true,
                cornerVariant = HeroCornerVariant.BLUEPRINT,
                showBlueprintRuler = true,
                backgroundBrush = StayarGradients.heroBannerBrush(c),
                startStripeColor = c.brandGold,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionIconBadge(
                        icon = StayarIcons.Settings,
                        tone = SectionBadgeTone.GOLD
                    )
                    Text("تنظیمات پروژه و مبنای محاسبه سود", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = c.text, modifier = Modifier.weight(1f))
                }
                StayarDoubleRuleDivider()

                Text("نام کارگاه / پروژه", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = renameInput,
                        onValueChange = { renameInput = it },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = c.bgElev2,
                            unfocusedContainerColor = c.bgElev2,
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.borderStrong
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_project_rename_input")
                    )
                    StayarChipButton(
                        onClick = { vm.renameActiveProject(renameInput) },
                        modifier = Modifier.testTag("settings_project_rename_button")
                    ) {
                        Text("ذخیره نام", color = c.text, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = c.border)

                Text("مبنای محاسبه سود قابل تقسیم", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isCash = agg.project.profitBasis != "commitment"
                    StayarChipButton(
                        onClick = { vm.setProfitBasis("cash") },
                        containerColor = if (isCash) c.primaryBg else c.bgElev2,
                        contentColor = if (isCash) c.primaryInk else c.text,
                        borderColor = if (isCash) c.primaryBg else c.borderStrong,
                        modifier = Modifier.weight(1f).testTag("settings_basis_cash")
                    ) {
                        Text("نقدی (پیش‌فرض)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    StayarChipButton(
                        onClick = { vm.setProfitBasis("commitment") },
                        containerColor = if (!isCash) c.primaryBg else c.bgElev2,
                        contentColor = if (!isCash) c.primaryInk else c.text,
                        borderColor = if (!isCash) c.primaryBg else c.borderStrong,
                        modifier = Modifier.weight(1f).testTag("settings_basis_commitment")
                    ) {
                        Text("تعهدی — تسویه نهایی", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                StayarSubCard(
                    borderColor = if (agg.project.profitBasis == "commitment") c.border else c.warn,
                    startStripeColor = if (agg.project.profitBasis == "commitment") c.info else c.warn,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (agg.project.profitBasis == "commitment") DomainConstants.BASIS_INFO else DomainConstants.BASIS_WARN,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textDim
                    )
                }
            }
        }

        // 2. BaseHours, Overtime, Absent Chips, Report Range & Period Lock
        item {
            StayarCard(
                showBlueprintCorner = true,
                cornerVariant = HeroCornerVariant.LEVEL,
                startStripeColor = if (agg.project.locked) c.danger else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionIconBadge(
                        icon = StayarIcons.Calendar,
                        tone = if (agg.project.locked) SectionBadgeTone.DEBIT else SectionBadgeTone.DEFAULT
                    )
                    Text("ساعت پایه، ضرایب حضور، بازه گزارش و قفل دوره", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = c.text, modifier = Modifier.weight(1f))
                }
                StayarDoubleRuleDivider()

                Text("ساعت پایه روز کامل (۴ تا ۱۲ ساعت)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(12 to "۶ ساعت", 14 to "۷ ساعت", 16 to "۸ ساعت", 18 to "۹ ساعت", 20 to "۱۰ ساعت", 24 to "۱۲ ساعت").forEach { (hh, label) ->
                        val selected = agg.project.baseHalfHours == hh
                        StayarChipButton(
                            onClick = { vm.setBaseHalfHours(hh) },
                            containerColor = if (selected) c.primaryBg else c.bgElev2,
                            contentColor = if (selected) c.primaryInk else c.text,
                            borderColor = if (selected) c.primaryBg else c.borderStrong,
                            modifier = Modifier.testTag("settings_base_hh_$hh")
                        ) {
                            Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                val baseHrsStr = ExactMath.toFaDigits(
                    if (agg.project.baseHalfHours % 2 == 0) "${agg.project.baseHalfHours / 2}"
                    else "${agg.project.baseHalfHours / 2}٫۵"
                )
                Text("ضریب اضافه‌کار (ساعات مازاد بر $baseHrsStr ساعت پایه)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("1" to "×۱", "1.25" to "×۱٫۲۵", "1.5" to "×۱٫۵", "2" to "×۲").forEach { (valStr, label) ->
                        val selected = agg.project.overtimeFactor == valStr
                        StayarChipButton(
                            onClick = {
                                customOt = valStr
                                vm.setOvertimeFactor(valStr)
                            },
                            containerColor = if (selected) c.primaryBg else c.bgElev2,
                            contentColor = if (selected) c.primaryInk else c.text,
                            borderColor = if (selected) c.primaryBg else c.borderStrong,
                            modifier = Modifier.testTag("settings_ot_chip_$valStr")
                        ) {
                            Text(label, style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = customOt,
                                onValueChange = { customOt = it },
                                singleLine = true,
                                textStyle = NumericTextStyle.copy(fontSize = 13.sp, color = c.text, textAlign = TextAlign.Center),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = c.bgElev2,
                                    unfocusedContainerColor = c.bgElev2,
                                    focusedBorderColor = c.accent,
                                    unfocusedBorderColor = c.borderStrong
                                ),
                                modifier = Modifier.width(88.dp).testTag("settings_custom_ot_input")
                            )
                        }
                        StayarChipButton(
                            onClick = { vm.setOvertimeFactor(customOt) }
                        ) {
                            Text("اعمال", color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                Text("ضریب کسر غیبت (۰ تا ۳ روز)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("0" to "بدون کسر", "0.25" to "۰٫۲۵", "0.5" to "۰٫۵", "1" to "۱").forEach { (valStr, label) ->
                        val selected = agg.project.absentPenalty == valStr
                        StayarChipButton(
                            onClick = {
                                customAbs = valStr
                                vm.setAbsentPenalty(valStr)
                            },
                            containerColor = if (selected) c.primaryBg else c.bgElev2,
                            contentColor = if (selected) c.primaryInk else c.text,
                            borderColor = if (selected) c.primaryBg else c.borderStrong,
                            modifier = Modifier.testTag("settings_abs_chip_$valStr")
                        ) {
                            Text(label, style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = customAbs,
                                onValueChange = { customAbs = it },
                                singleLine = true,
                                textStyle = NumericTextStyle.copy(fontSize = 13.sp, color = c.text, textAlign = TextAlign.Center),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = c.bgElev2,
                                    unfocusedContainerColor = c.bgElev2,
                                    focusedBorderColor = c.accent,
                                    unfocusedBorderColor = c.borderStrong
                                ),
                                modifier = Modifier.width(88.dp).testTag("settings_custom_abs_input")
                            )
                        }
                        StayarChipButton(
                            onClick = { vm.setAbsentPenalty(customAbs) }
                        ) {
                            Text("اعمال", color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                HorizontalDivider(color = c.border)

                JalaliDateInput(
                    value = agg.project.rangeFrom,
                    onChange = { newFrom -> vm.setReportRange(newFrom, agg.project.rangeTo) },
                    label = "بازه گزارش: از تاریخ (خالی = باز)",
                    allowEmpty = true,
                    customHolidays = appPrefs.customHolidays,
                    testTag = "settings_range_from_input"
                )
                JalaliDateInput(
                    value = agg.project.rangeTo,
                    onChange = { newTo -> vm.setReportRange(agg.project.rangeFrom, newTo) },
                    label = "بازه گزارش: تا تاریخ (خالی = باز)",
                    allowEmpty = true,
                    customHolidays = appPrefs.customHolidays,
                    testTag = "settings_range_to_input"
                )

                HorizontalDivider(color = c.border)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("قفل کل پروژه", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = c.text)
                        Text(
                            text = if (agg.project.locked) "پروژه قفل است؛ تمام ویرایش‌ها مسدود شده‌اند." else "پروژه باز است و امکان ثبت تغییرات وجود دارد.",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (agg.project.locked) c.danger else c.textDim
                        )
                    }
                    if (agg.project.locked) {
                        StayarGradientButton(
                            onClick = { showLockConfirm = true },
                            modifier = Modifier.testTag("settings_toggle_lock_button")
                        ) {
                            Text("باز کردن قفل", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    } else {
                        StayarGradientButton(
                            onClick = { showLockConfirm = true },
                            flatColor = c.danger,
                            contentColor = Color.White,
                            lipColor = c.debitAccent,
                            modifier = Modifier.testTag("settings_toggle_lock_button")
                        ) {
                            Text("قفل کردن پروژه", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                if (lockedPeriods.isNotEmpty()) {
                    HorizontalDivider(color = c.border)
                    Text("دوره‌های قفل‌شده (بازگشایی نیازمند تایپ «باز کردن»)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
                    lockedPeriods.forEach { lp ->
                        val fromFa = if (lp.rangeFrom.isNotBlank()) JalaliCalendar.formatJalali(lp.rangeFrom, "short") else "ابتدا"
                        val toFa = if (lp.rangeTo.isNotBlank()) JalaliCalendar.formatJalali(lp.rangeTo, "short") else "امروز"
                        StayarSubCard(
                            borderColor = c.danger,
                            startStripeColor = c.danger,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("$fromFa تا $toFa", fontWeight = FontWeight.Bold, color = c.text)
                                StayarChipButton(
                                    onClick = { periodToUnlock = lp },
                                    borderColor = c.danger,
                                    contentColor = c.danger,
                                    modifier = Modifier.testTag("settings_unlock_period_${lp.id}")
                                ) {
                                    Text("باز کردن دوره", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("دکمه عکس رسید در فرم‌ها", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.text)
                    Switch(checked = agg.project.enableAttachments, onCheckedChange = { vm.setEnableAttachments(it) })
                }
            }
        }

        // 3. Appearance, Sun Mode & Accessibility
        item {
            SettingsAppearanceAndA11yCard(agg = agg, appPrefs = appPrefs, vm = vm)
        }

        // 4. App Lock (PIN + One-Time Recovery Code + Biometric + Immediate Lock)
        item {
            StayarCard(
                startStripeColor = if (appPrefs.hasPin || appPrefs.biometricEnabled) c.brandGold else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionIconBadge(
                        icon = if (appPrefs.hasPin) StayarIcons.LockFilled else StayarIcons.Lock,
                        tone = if (appPrefs.hasPin) SectionBadgeTone.GOLD else SectionBadgeTone.DEFAULT
                    )
                    Text("قفل امنیتی برنامه (App Lock)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = c.text, modifier = Modifier.weight(1f))
                }
                StayarDoubleRuleDivider()

                if (!pinSetRecoveryCode.isNullOrBlank()) {
                    StayarSubCard(
                        borderColor = c.warn,
                        startStripeColor = c.warn,
                        modifier = Modifier.fillMaxWidth().testTag("settings_recovery_code_banner")
                    ) {
                        Text(
                            text = "کد بازیابی یک‌بارمصرف (در جای امن یادداشت کنید):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.warn
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = pinSetRecoveryCode,
                                style = NumericTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                                color = c.text
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StayarChipButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("کد بازیابی اوستاغلام", pinSetRecoveryCode))
                                    vm.showToast("کد بازیابی کپی شد")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(StayarIcons.ContentCopy, contentDescription = null, tint = c.text, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("کپی کد", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = c.text)
                            }
                            StayarGradientButton(
                                onClick = { vm.clearPinRecoveryCodeBanner() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("یادداشت کردم", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { pinInput = it },
                            placeholder = {
                                Text(if (appPrefs.hasPin) "رمز جدید یا خالی برای حذف" else "تعیین رمز عددی ورود...")
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = c.bgElev2,
                                unfocusedContainerColor = c.bgElev2,
                                focusedBorderColor = c.accent,
                                unfocusedBorderColor = c.borderStrong
                            ),
                            modifier = Modifier.weight(1f).testTag("settings_pin_input")
                        )
                    }
                    StayarGradientButton(
                        onClick = { vm.setPin(pinInput) { pinInput = "" } },
                        modifier = Modifier.testTag("settings_pin_save_button")
                    ) {
                        Text(if (pinInput.isNotBlank()) "ذخیره رمز" else "حذف قفل", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("بازگشایی با اثر انگشت / قفل دستگاه", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.text)
                        Text(
                            text = "از حسگر بیومتریک یا الگوی قفل گوشی برای باز کردن سریع استفاده می‌کند.",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textDim
                        )
                    }
                    Switch(
                        checked = appPrefs.biometricEnabled,
                        onCheckedChange = { enable ->
                            if (!enable) {
                                vm.setBiometricEnabled(false)
                            } else {
                                when (StayarBiometricHelper.checkCapability(context)) {
                                    BiometricManager.BIOMETRIC_SUCCESS -> vm.setBiometricEnabled(true)
                                    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                                        vm.showToast("ابتدا اثر انگشت یا قفل صفحه را در تنظیمات گوشی فعال کنید", isError = true)
                                    else ->
                                        vm.showToast("سخت‌افزار احراز هویت بیومتریک روی این دستگاه در دسترس نیست", isError = true)
                                }
                            }
                        },
                        modifier = Modifier.testTag("settings_biometric_switch")
                    )
                }

                if (appPrefs.hasPin || appPrefs.biometricEnabled) {
                    Text("زمان قفل خودکار پس از خروج یا بی‌عملی", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "فوری", 1 to "۱ دقیقه", 5 to "۵ دقیقه", 15 to "۱۵ دقیقه").forEach { (mins, label) ->
                            val selected = appPrefs.pinAutoLockMinutes == mins
                            StayarChipButton(
                                onClick = { vm.setPinAutoLockMinutes(mins) },
                                containerColor = if (selected) c.primaryBg else c.bgElev2,
                                contentColor = if (selected) c.primaryInk else c.text,
                                borderColor = if (selected) c.primaryBg else c.borderStrong,
                                modifier = Modifier.testTag("settings_autolock_$mins")
                            ) {
                                Text(label, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }

                    StayarChipButton(
                        onClick = { vm.lockSessionNow() },
                        borderColor = c.accent,
                        contentColor = c.accent,
                        modifier = Modifier.fillMaxWidth().testTag("settings_lock_now_button")
                    ) {
                        Icon(StayarIcons.LockFilled, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("قفل فوری برنامه", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                StayarSubCard(startStripeColor = c.info, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = DomainStrings.PIN_SCOPE,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textDim
                    )
                }
            }
        }

        // 5. Calc Defaults, Operators & Custom Holidays
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SettingsDefaultsOperatorsHolidaysCards(appPrefs = appPrefs, vm = vm)
            }
        }

        // 5b. Storage & Attachments Quota Monitor
        item {
            var refreshTick by remember { mutableIntStateOf(0) }
            var storageStats by remember(agg.project.id, agg.attachments.size, refreshTick) {
                mutableStateOf<com.workshop.ledger.data.StayarRepository.StorageStats?>(null)
            }
            LaunchedEffect(agg.project.id, agg.attachments.size, refreshTick) {
                storageStats = runCatching { vm.getStorageStats() }.getOrNull()
            }
            val st = storageStats
            val qLevel = st?.let {
                com.workshop.ledger.domain.StayarDomainHelpers.StorageMetrics.quotaLevel(it.totalBytes, it.quotaBytes)
            }
            val storageStripe = when (qLevel) {
                "crit" -> c.danger
                "warn" -> c.warn
                "ok" -> c.credit
                else -> null
            }
            StayarCard(
                startStripeColor = storageStripe,
                modifier = Modifier.fillMaxWidth().testTag("settings_storage_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionIconBadge(
                        icon = StayarIcons.Folder,
                        tone = when (qLevel) {
                            "crit" -> SectionBadgeTone.DEBIT
                            "warn" -> SectionBadgeTone.GOLD
                            else -> SectionBadgeTone.DEFAULT
                        }
                    )
                    Text("حافظه، پیوست‌ها و سهمیه فضا", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = c.text, modifier = Modifier.weight(1f))
                }
                StayarDoubleRuleDivider()
                if (st == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WorkshopIllustration(kind = WorkshopIllustKind.CALC, size = 40.dp)
                        Text("در حال بررسی وضعیت حافظه...", style = MaterialTheme.typography.bodySmall, color = c.textDim)
                    }
                } else {
                    val pct = com.workshop.ledger.domain.StayarDomainHelpers.StorageMetrics.usagePercent(st.totalBytes, st.quotaBytes)
                    val level = qLevel ?: "ok"
                    if (level == "warn" || level == "crit") {
                        StayarSubCard(
                            borderColor = if (level == "crit") c.danger else c.warn,
                            startStripeColor = if (level == "crit") c.danger else c.warn,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = DomainStrings.QUOTA_WARN,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (level == "crit") c.danger else c.warn
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("فضای مصرفی کل:", style = MaterialTheme.typography.bodySmall, color = c.textDim)
                        Text(
                            text = "${com.workshop.ledger.domain.StayarDomainHelpers.StorageMetrics.formatBytes(st.totalBytes)} (${ExactMath.toFaDigits(pct)}٪)",
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = if (level == "crit") c.danger else if (level == "warn") c.warn else c.text
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("پیوست‌های تصویر (${ExactMath.toFaDigits(st.attachmentCount)} فایل):", style = MaterialTheme.typography.bodySmall, color = c.textDim)
                        Text(
                            text = com.workshop.ledger.domain.StayarDomainHelpers.StorageMetrics.formatBytes(st.attachmentBytes),
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = c.text
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("فایل‌های یتیم (بدون ارجاع):", style = MaterialTheme.typography.bodySmall, color = c.textDim)
                        Text(
                            text = "${ExactMath.toFaDigits(st.orphanFileCount)} فایل (${com.workshop.ledger.domain.StayarDomainHelpers.StorageMetrics.formatBytes(st.orphanBytes)})",
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = if (st.orphanFileCount > 0) c.warn else c.textMute
                        )
                    }
                    if (st.orphanFileCount > 0) {
                        StayarChipButton(
                            onClick = {
                                vm.cleanOrphanAttachments { refreshTick++ }
                            },
                            borderColor = c.warn,
                            contentColor = c.warn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_clean_orphan_blobs_button")
                        ) {
                            Text("پاکسازی فایل‌های پیوست یتیم", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // 6. Backup & Restore Center
        item {
            BackupCenterSection(agg = agg, appPrefs = appPrefs, snapshots = snapshots, vm = vm)
        }
    }

    if (showLockConfirm) {
        val nextLock = !agg.project.locked
        ConfirmDialog(
            title = if (nextLock) "قفل کردن دوره مالی" else "باز کردن قفل دوره مالی",
            message = if (nextLock) {
                "پس از قفل کردن دوره، افزودن، ویرایش و حذف حضور، هزینه، واریزی و پرداختی مسدود می‌شود. ادامه می‌دهید؟"
            } else {
                "آیا می‌خواهید قفل دوره مالی باز شود تا امکان ثبت و ویرایش اطلاعات دوباره فعال گردد؟"
            },
            confirmText = if (nextLock) "بله، دوره قفل شود" else "بله، قفل باز شود",
            danger = nextLock,
            onCancel = { showLockConfirm = false },
            onConfirm = {
                showLockConfirm = false
                vm.setProjectLocked(nextLock)
            }
        )
    }

    periodToUnlock?.let { lp ->
        UnlockPeriodTypedDialog(
            period = lp,
            onCancel = { periodToUnlock = null },
            onConfirmUnlock = { phrase ->
                vm.unlockPeriod(lp.id, phrase) {
                    periodToUnlock = null
                }
            }
        )
    }
}
