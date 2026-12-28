package com.workshop.ledger.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.workshop.ledger.domain.DomainHoliday
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonnelEditorSheet(
    editId: String?,
    fName: String,
    onFNameChange: (String) -> Unit,
    fUserType: String,
    onFUserTypeChange: (String) -> Unit,
    fRole: String,
    onFRoleChange: (String) -> Unit,
    fWorkFactor: String,
    onFWorkFactorChange: (String) -> Unit,
    fDefaultWage: String,
    onFDefaultWageChange: (String) -> Unit,
    fPhone: String,
    onFPhoneChange: (String) -> Unit,
    fNotes: String,
    onFNotesChange: (String) -> Unit,
    fActive: Boolean,
    onFActiveChange: (Boolean) -> Unit,
    formErr: String,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    val c = LocalStayarColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.bgElev
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StayarModalSheetHeader(
                title = if (editId != null) "ویرایش مشخصات پرسنل" else "ثبت فرد جدید",
                badgeIcon = StayarIcons.UserEdit,
                badgeBorderColor = c.brandGold,
                onDismiss = onDismiss
            )

            StayarSheetTextField(
                label = "نام و نام خانوادگی (الزامی)",
                value = fName,
                onValueChange = onFNameChange,
                placeholder = "مثلاً علی رضایی",
                maxLength = 60,
                testTag = "user_name_input"
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StayarSheetFieldLabel(label = "نقش در کارگاه")
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = c.bgElev2,
                    border = BorderStroke(1.dp, c.borderStrong),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val segments = listOf(
                            Triple("master", "اوستا", StayarIcons.Helmet),
                            Triple("apprentice", "شاگرد", StayarIcons.Wrench),
                            Triple("custom", "سایر", StayarIcons.BadgeCustom)
                        )
                        segments.forEach { (key, label, icon) ->
                            val selected = fUserType == key
                            Surface(
                                onClick = { onFUserTypeChange(key) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) c.primaryBg else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("user_type_$key")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) c.primaryInk else c.text,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) c.primaryInk else c.text
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StayarSheetTextField(
                    label = "عنوان سمت (اختیاری)",
                    value = fRole,
                    onValueChange = onFRoleChange,
                    placeholder = if (fUserType == "master") "مثلاً اوستا" else "مثلاً کارگر ساده",
                    maxLength = 40,
                    testTag = "user_role_input",
                    modifier = Modifier.weight(1f)
                )

                if (fUserType == "master") {
                    StayarSheetTextField(
                        label = "ضریب کارکرد / سهم",
                        value = fWorkFactor,
                        onValueChange = onFWorkFactorChange,
                        placeholder = "1",
                        maxLength = 8,
                        isLtr = true,
                        testTag = "user_work_factor_input",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StayarSheetFieldLabel(label = "دستمزد پیش‌فرض (تومان)")
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = fDefaultWage,
                                onValueChange = { raw ->
                                    if (raw.length <= 16) onFDefaultWageChange(raw)
                                },
                                placeholder = { Text("مثلاً ۸۰۰۰۰۰", color = c.textMute) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = NumericTextStyle.copy(fontSize = 15.sp, color = c.text),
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
                                    .testTag("user_default_wage_input")
                            )
                        }
                        val parsedDef = remember(fDefaultWage) { ExactMath.parseMoneyV2(fDefaultWage, "live") }
                        if (fDefaultWage.isNotBlank() && !parsedDef.isEmpty) {
                            Text(
                                text = ExactMath.formatMoneyFa(parsedDef.amount),
                                style = NumericTextStyle.copy(fontSize = 11.sp),
                                color = c.textDim
                            )
                        }
                    }
                }
            }

            StayarSheetTextField(
                label = "شماره تماس (اختیاری)",
                value = fPhone,
                onValueChange = onFPhoneChange,
                placeholder = "09121234567",
                maxLength = 20,
                isLtr = true,
                testTag = "user_phone_input"
            )

            StayarSheetTextField(
                label = "یادداشت (اختیاری)",
                value = fNotes,
                onValueChange = onFNotesChange,
                placeholder = "توضیحات یا شماره کارت...",
                maxLength = 200,
                testTag = "user_notes_input"
            )

            StayarSheetActiveRow(
                label = "وضعیت فعالیت در کارگاه",
                checked = fActive,
                onCheckedChange = onFActiveChange
            )

            AnimatedVisibility(visible = formErr.isNotBlank()) {
                Text(
                    text = formErr,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = c.danger
                )
            }

            StayarSheetFooter(
                submitLabel = if (editId != null) "ذخیره تغییرات" else "ثبت فرد",
                onCancel = onDismiss,
                onSubmit = onSubmit
            )

            Spacer(Modifier.size(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WageEditorSheet(
    agg: ProjectAggregate,
    nonMasters: List<DomainUser>,
    userMap: Map<String, DomainUser>,
    customHolidays: List<DomainHoliday>,
    editId: String?,
    fUserId: String,
    onFUserIdChange: (String) -> Unit,
    fDate: String,
    onFDateChange: (String) -> Unit,
    fAmount: String,
    onFAmountChange: (String) -> Unit,
    formErr: String,
    onDismiss: () -> Unit,
    onValidateAndPrepare: () -> Boolean,
    onCommitSave: () -> Unit
) {
    val c = LocalStayarColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showImpactDialog by remember { mutableStateOf(false) }

    val projectStartIso = remember(agg) {
        (agg.attendance.map { it.date } + agg.wages.map { it.effectiveDate } + agg.project.rangeFrom)
            .filter { s -> s.isNotBlank() }
            .minOrNull()
    }

    val affectedRows = remember(agg.attendance, fUserId, fDate) {
        agg.attendance.filter {
            it.userId == fUserId && it.date >= fDate && it.kind != "CLEAR"
        }
    }

    val previousRate = remember(agg.wages, fUserId, editId, fDate) {
        agg.wages
            .filter { it.voidedAt == null && it.userId == fUserId && it.id != editId && it.effectiveDate <= fDate }
            .maxByOrNull { it.effectiveDate }
            ?.rate
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.bgElev
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StayarModalSheetHeader(
                title = if (editId != null) "ویرایش نرخ دستمزد" else "ثبت نرخ دستمزد جدید",
                onDismiss = onDismiss
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                val staffOpts = remember(nonMasters) { nonMasters.map { SelectOption(it.id, it.name) } }
                StayarSheetDropdown(
                    label = "پرسنل",
                    options = staffOpts,
                    selectedKey = fUserId,
                    onSelect = onFUserIdChange,
                    testTag = "wage_user_selector",
                    modifier = Modifier.weight(1f)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StayarSheetFieldLabel(label = "پروژه")
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.bgElev,
                        border = BorderStroke(1.dp, c.borderStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = agg.project.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = c.text,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            StayarSheetDateStepper(
                label = "تاریخ اعمال نرخ",
                dateIso = fDate,
                onDateChange = onFDateChange,
                customHolidays = customHolidays,
                projectStartIso = projectStartIso,
                showStartProjectChip = true,
                required = false,
                testTag = "wage_date_stepper"
            )

            val defWage = userMap[fUserId]?.defaultWage
            if (defWage != null && defWage >= 0L) {
                StayarChipButton(onClick = { onFAmountChange(defWage.toString()) }) {
                    Text(
                        text = "پرکردن از دستمزد پیش‌فرض (${ExactMath.formatMoneyFa(defWage)})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = c.accent
                    )
                }
            }

            StayarSheetAmountKeypad(
                value = fAmount,
                onValueChange = onFAmountChange,
                allowZero = true,
                testTag = "wage_amount_input"
            )

            AnimatedVisibility(visible = formErr.isNotBlank()) {
                Text(
                    text = formErr,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = c.danger
                )
            }

            StayarSheetFooter(
                submitLabel = "بررسی اثر و ذخیره",
                onCancel = onDismiss,
                onSubmit = {
                    if (onValidateAndPrepare()) {
                        if (affectedRows.isNotEmpty()) {
                            showImpactDialog = true
                        } else {
                            onCommitSave()
                        }
                    }
                }
            )

            Spacer(Modifier.size(8.dp))
        }
    }

    if (showImpactDialog) {
        val newRateAmt = ExactMath.parseMoneyV2(fAmount, "final").amount
        WageImpactPreviewDialog(
            workerName = userMap[fUserId]?.name.orEmpty(),
            effectiveDateIso = fDate,
            affectedDaysCount = affectedRows.size,
            previousRate = previousRate,
            newRate = newRateAmt,
            onCancel = { showImpactDialog = false },
            onConfirm = {
                showImpactDialog = false
                onCommitSave()
            }
        )
    }
}

@Composable
private fun WageImpactPreviewDialog(
    workerName: String,
    effectiveDateIso: String,
    affectedDaysCount: Int,
    previousRate: Long?,
    newRate: Long,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev,
            border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .testTag("wage_impact_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "بررسی اثر تغییر نرخ دستمزد",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text
                )
                HorizontalDivider(color = c.border)
                StayarSubCard(borderColor = c.brandGold, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "نرخ جدید برای «$workerName» از تاریخ ${JalaliCalendar.formatJalaliDisplay(effectiveDateIso)} اعمال می‌شود و روی ${ExactMath.toFaDigits(affectedDaysCount)} روز حضور ثبت‌شده از این تاریخ به بعد تأثیر می‌گذارد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.text
                        )
                        if (previousRate != null) {
                            Text(
                                text = "نرخ قبلی: ${ExactMath.formatMoneyFa(previousRate)}",
                                style = NumericTextStyle.copy(fontSize = 13.sp),
                                color = c.textDim
                            )
                        }
                        Text(
                            text = "نرخ جدید: ${ExactMath.formatMoneyFa(newRate)}",
                            style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            color = c.credit
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, c.borderStrong),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = a11y.minTouchTarget)
                    ) {
                        Text("بازگشت", color = c.text, fontWeight = FontWeight.Bold)
                    }
                    StayarGradientButton(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = a11y.minTouchTarget)
                            .testTag("wage_impact_confirm_button")
                    ) {
                        Text("تایید و ذخیره", color = c.primaryInk, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
