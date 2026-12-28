package com.workshop.ledger.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.DomainHoliday
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.ui.components.MoneyText
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.StayarMotionEasing

private fun buildPayerSelectOptions(
    masters: List<DomainUser>,
    userMap: Map<String, DomainUser>,
    selectedKey: String,
    masterPrefix: String = "اوستا: "
): List<SelectOption> {
    val base = ArrayList<SelectOption>(masters.size + 2)
    base.add(SelectOption("shared", "صندوق مشترک کارگاه"))
    masters.forEach { m -> base.add(SelectOption(m.id, "$masterPrefix${m.name}")) }
    if (selectedKey.isNotBlank() && selectedKey != "shared" && base.none { it.key == selectedKey }) {
        val fallbackName = userMap[selectedKey]?.name ?: selectedKey
        base.add(SelectOption(selectedKey, "$masterPrefix$fallbackName"))
    }
    return base
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseEditorSheet(
    agg: ProjectAggregate,
    masters: List<DomainUser>,
    userMap: Map<String, DomainUser>,
    customHolidays: List<DomainHoliday>,
    editId: String?,
    fDate: String,
    onFDateChange: (String) -> Unit,
    fAmount: String,
    onFAmountChange: (String) -> Unit,
    fDesc: String,
    onFDescChange: (String) -> Unit,
    fCatId: String,
    onFCatIdChange: (String) -> Unit,
    fPayerId: String,
    onFPayerIdChange: (String) -> Unit,
    fActive: Boolean,
    onFActiveChange: (Boolean) -> Unit,
    pendingPhotoUri: Uri?,
    onPickPhoto: () -> Unit,
    formErr: String,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    val c = LocalStayarColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val catOptions = remember(agg.categories) {
        listOf(SelectOption("", "بدون دسته")) + agg.categories.map { SelectOption(it.id, it.name) }
    }
    val payerOptions = remember(masters, userMap, fPayerId) {
        buildPayerSelectOptions(masters = masters, userMap = userMap, selectedKey = fPayerId)
    }
    val resolvedPayer = fPayerId.ifBlank { "shared" }
    val payerHint = when {
        resolvedPayer == "shared" -> "مبلغ این هزینه از موجودی صندوق مشترک کارگاه کسر می‌شود."
        userMap[resolvedPayer]?.type == "master" -> "هزینه شخصی از جیب «${userMap[resolvedPayer]?.name.orEmpty()}» ثبت شده و در تسویه به ایشان بازپرداخت می‌شود."
        else -> DomainStrings.NON_MASTER_EXP_HINT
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
                title = if (editId != null) "ویرایش خرج" else "ثبت خرج",
                badgeIcon = StayarIcons.ExpenseVoucher,
                badgeBorderColor = c.debitAccent,
                onDismiss = onDismiss
            )

            StayarSheetDateStepper(
                label = "تاریخ هزینه",
                dateIso = fDate,
                onDateChange = onFDateChange,
                customHolidays = customHolidays
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StayarSheetDropdown(
                    label = "دسته‌بندی",
                    options = catOptions,
                    selectedKey = fCatId,
                    onSelect = onFCatIdChange,
                    testTag = "expense_category_selector",
                    modifier = Modifier.weight(1f)
                )
                StayarSheetDropdown(
                    label = "پرداخت‌کننده",
                    options = payerOptions,
                    selectedKey = resolvedPayer,
                    onSelect = onFPayerIdChange,
                    testTag = "expense_payer_selector",
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = payerHint,
                style = MaterialTheme.typography.labelSmall,
                color = if (resolvedPayer != "shared" && userMap[resolvedPayer]?.type != "master") c.warn else c.textDim
            )

            StayarSheetAmountKeypad(
                value = fAmount,
                onValueChange = onFAmountChange,
                allowZero = false,
                testTag = "expense_amount_input"
            )

            StayarSheetTextField(
                label = "شرح هزینه (الزامی)",
                value = fDesc,
                onValueChange = onFDescChange,
                placeholder = "مثلاً خرید سیمان و گچ",
                required = true,
                maxLength = 200,
                testTag = "expense_desc_input"
            )

            if (agg.project.enableAttachments) {
                StayarSheetAttachmentRow(pendingPhotoUri = pendingPhotoUri, onPickPhoto = onPickPhoto)
            }

            StayarSheetActiveRow(
                label = "فعال در محاسبات",
                checked = fActive,
                onCheckedChange = onFActiveChange
            )

            AnimatedVisibility(visible = formErr.isNotBlank()) {
                Text(formErr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = c.danger)
            }

            StayarSheetFooter(
                submitLabel = if (editId != null) "ذخیره تغییرات" else "ثبت خرج",
                onCancel = onDismiss,
                onSubmit = onSubmit
            )

            Spacer(Modifier.size(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptEditorSheet(
    agg: ProjectAggregate,
    customHolidays: List<DomainHoliday>,
    editId: String?,
    fDate: String,
    onFDateChange: (String) -> Unit,
    fDateTo: String,
    onFDateToChange: (String) -> Unit,
    fReceivedDate: String,
    onFReceivedDateChange: (String) -> Unit,
    fAmount: String,
    onFAmountChange: (String) -> Unit,
    fDesc: String,
    onFDescChange: (String) -> Unit,
    fActive: Boolean,
    onFActiveChange: (Boolean) -> Unit,
    pendingPhotoUri: Uri?,
    onPickPhoto: () -> Unit,
    receiptPreviewShare: Long?,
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
                title = if (editId != null) "ویرایش دریافتی" else "ثبت دریافتی",
                badgeIcon = StayarIcons.ReceiptTray,
                badgeBorderColor = c.creditBorder,
                onDismiss = onDismiss
            )

            StayarSheetDateStepper(
                label = "تاریخ دریافت وجه",
                dateIso = fReceivedDate,
                onDateChange = onFReceivedDateChange,
                customHolidays = customHolidays
            )

            StayarSheetDateStepper(
                label = "از تاریخ (بابت دوره)",
                dateIso = fDate,
                onDateChange = onFDateChange,
                customHolidays = customHolidays
            )

            StayarSheetDateStepper(
                label = "تا تاریخ (بابت دوره)",
                dateIso = fDateTo,
                onDateChange = onFDateToChange,
                customHolidays = customHolidays
            )

            StayarSheetAmountKeypad(
                value = fAmount,
                onValueChange = onFAmountChange,
                allowZero = false,
                testTag = "receipt_amount_input"
            )

            if (receiptPreviewShare != null) {
                StayarSubCard(borderColor = c.creditBorder, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "سهم این دریافتی در بازه گزارش فعلی:",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.text
                        )
                        MoneyText(amount = receiptPreviewShare, fontSize = 14.sp)
                    }
                }
            }

            StayarSheetTextField(
                label = "شرح دریافتی (اختیاری)",
                value = fDesc,
                onValueChange = onFDescChange,
                placeholder = "مثلاً قسط اول کارفرما",
                maxLength = 200,
                testTag = "receipt_desc_input"
            )

            if (agg.project.enableAttachments) {
                StayarSheetAttachmentRow(pendingPhotoUri = pendingPhotoUri, onPickPhoto = onPickPhoto)
            }

            StayarSheetActiveRow(
                label = "فعال در محاسبات",
                checked = fActive,
                onCheckedChange = onFActiveChange
            )

            AnimatedVisibility(visible = formErr.isNotBlank()) {
                Text(formErr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = c.danger)
            }

            StayarSheetFooter(
                submitLabel = if (editId != null) "ذخیره تغییرات" else "ثبت دریافتی",
                onCancel = onDismiss,
                onSubmit = onSubmit
            )

            Spacer(Modifier.size(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PayoutEditorSheet(
    agg: ProjectAggregate,
    masters: List<DomainUser>,
    nonDeletedUsers: List<DomainUser>,
    userMap: Map<String, DomainUser>,
    customHolidays: List<DomainHoliday>,
    editId: String?,
    fDate: String,
    onFDateChange: (String) -> Unit,
    fUserId: String,
    onFUserIdChange: (String) -> Unit,
    fPayerId: String,
    onFPayerIdChange: (String) -> Unit,
    fPayoutMode: String,
    onFPayoutModeChange: (String) -> Unit,
    fPayMethod: String,
    onFPayMethodChange: (String) -> Unit,
    fCheckStatus: String,
    onFCheckStatusChange: (String) -> Unit,
    fAmount: String,
    onFAmountChange: (String) -> Unit,
    fDesc: String,
    onFDescChange: (String) -> Unit,
    fActive: Boolean,
    onFActiveChange: (Boolean) -> Unit,
    pendingPhotoUri: Uri?,
    onPickPhoto: () -> Unit,
    formErr: String,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val recipientOpts = remember(nonDeletedUsers) {
        nonDeletedUsers.map { u ->
            val roleTag = when (u.type) {
                "master" -> "اوستا"
                "apprentice" -> u.role.ifBlank { "شاگرد" }
                else -> u.role.ifBlank { "سایر" }
            }
            SelectOption(u.id, "${u.name} ($roleTag)")
        }
    }
    val selectedRecipient = userMap[fUserId]
    val isMasterRecipient = selectedRecipient?.type == "master"
    val payerPool = remember(isMasterRecipient, fUserId, masters) {
        if (isMasterRecipient) masters.filter { it.id != fUserId } else masters
    }
    val resolvedPayer = if (isMasterRecipient && fPayerId == fUserId) "shared" else fPayerId.ifBlank { "shared" }
    val payerOpts = remember(payerPool, userMap, resolvedPayer, isMasterRecipient) {
        buildPayerSelectOptions(
            masters = payerPool,
            userMap = userMap,
            selectedKey = resolvedPayer,
            masterPrefix = if (isMasterRecipient) "اوستای دیگر: " else "اوستا: "
        )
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
                title = if (editId != null) "ویرایش پرداختی" else "ثبت پرداختی",
                badgeIcon = StayarIcons.PayoutSend,
                badgeBorderColor = c.debitAccent,
                onDismiss = onDismiss
            )

            StayarSheetDateStepper(
                label = "تاریخ پرداخت",
                dateIso = fDate,
                onDateChange = onFDateChange,
                customHolidays = customHolidays
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StayarSheetDropdown(
                    label = "دریافت‌کننده",
                    options = recipientOpts,
                    selectedKey = fUserId,
                    onSelect = onFUserIdChange,
                    required = true,
                    testTag = "payout_recipient_selector",
                    modifier = Modifier.weight(1f)
                )
                StayarSheetDropdown(
                    label = "پرداخت‌کننده",
                    options = payerOpts,
                    selectedKey = resolvedPayer,
                    onSelect = onFPayerIdChange,
                    testTag = "payout_payer_selector",
                    modifier = Modifier.weight(1f)
                )
            }

            if (isMasterRecipient) {
                val activeMasterMode = if (fPayoutMode == "master_job") "master_job" else "master_share"
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StayarSheetFieldLabel(label = "نحوه کسر پرداختی اوستا", required = true)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "master_share" to "از روی سهم اوستا",
                            "master_job" to "از روی کل کار"
                        ).forEach { (key, label) ->
                            val sel = activeMasterMode == key
                            Surface(
                                onClick = { onFPayoutModeChange(key) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (sel) c.accent2 else c.bgElev2,
                                border = BorderStroke(1.dp, if (sel) c.accent2 else c.borderStrong),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = a11y.minTouchTarget)
                                    .testTag("payout_mode_$key")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (sel) c.onAccent else c.text
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StayarSheetFieldLabel(label = "روش پرداخت")
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DomainStrings.PAY_METHOD_LABEL.forEach { (key, label) ->
                        val sel = fPayMethod == key
                        val chipBg by animateColorAsState(
                            targetValue = if (sel) c.primaryBg else c.bgElev,
                            animationSpec = if (a11y.reduceMotion) snap() else tween(180, easing = StayarMotionEasing),
                            label = "sheet_pay_method_$key"
                        )
                        val icon = when (key) {
                            "card" -> StayarIcons.CardPay
                            "transfer" -> StayarIcons.BankTransfer
                            "cheque" -> StayarIcons.Cheque
                            else -> StayarIcons.Cash
                        }
                        Surface(
                            onClick = { onFPayMethodChange(key) },
                            shape = RoundedCornerShape(12.dp),
                            color = chipBg,
                            border = BorderStroke(1.dp, if (sel) c.primaryBg else c.borderStrong),
                            modifier = Modifier
                                .heightIn(min = a11y.minTouchTarget)
                                .testTag("payout_method_$key")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(icon, contentDescription = null, tint = if (sel) c.primaryInk else c.text, modifier = Modifier.size(16.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (sel) c.primaryInk else c.text
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = fPayMethod == "cheque",
                enter = if (a11y.reduceMotion) EnterTransition.None else expandVertically() + fadeIn(),
                exit = if (a11y.reduceMotion) ExitTransition.None else shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StayarSheetFieldLabel(label = "وضعیت چک", required = true)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DomainStrings.CHECK_STATUS_LABEL.forEach { (key, label) ->
                            val sel = fCheckStatus == key
                            Surface(
                                onClick = { onFCheckStatusChange(key) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (sel) c.accent2 else c.bgElev,
                                border = BorderStroke(1.dp, if (sel) c.accent2 else c.borderStrong),
                                modifier = Modifier
                                    .heightIn(min = a11y.minTouchTarget)
                                    .testTag("payout_check_status_$key")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (sel) c.onAccent else c.text
                                    )
                                }
                            }
                        }
                    }
                }
            }

            StayarSheetAmountKeypad(
                value = fAmount,
                onValueChange = onFAmountChange,
                allowZero = false,
                testTag = "payout_amount_input"
            )

            StayarSheetTextField(
                label = "شرح پرداختی (اختیاری)",
                value = fDesc,
                onValueChange = onFDescChange,
                placeholder = "مثلاً علی‌الحساب دستمزد یا مساعده هفتگی",
                maxLength = 200,
                testTag = "payout_desc_input"
            )

            if (agg.project.enableAttachments) {
                StayarSheetAttachmentRow(pendingPhotoUri = pendingPhotoUri, onPickPhoto = onPickPhoto)
            }

            StayarSheetActiveRow(
                label = "فعال در محاسبات",
                checked = fActive,
                onCheckedChange = onFActiveChange
            )

            AnimatedVisibility(visible = formErr.isNotBlank()) {
                Text(formErr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = c.danger)
            }

            StayarSheetFooter(
                submitLabel = if (editId != null) "ذخیره تغییرات" else "ثبت پرداختی",
                onCancel = onDismiss,
                onSubmit = onSubmit
            )

            Spacer(Modifier.size(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdjustmentEditorSheet(
    masters: List<DomainUser>,
    nonDeletedUsers: List<DomainUser>,
    customHolidays: List<DomainHoliday>,
    editId: String?,
    fDate: String,
    onFDateChange: (String) -> Unit,
    fUserId: String,
    onFUserIdChange: (String) -> Unit,
    fAdjKind: String,
    onFAdjKindChange: (String) -> Unit,
    fAmount: String,
    onFAmountChange: (String) -> Unit,
    fDesc: String,
    onFDescChange: (String) -> Unit,
    fActive: Boolean,
    onFActiveChange: (Boolean) -> Unit,
    formErr: String,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    val c = LocalStayarColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val adjKinds = remember {
        listOf(
            SelectOption("bonus", "افزایش طلب / بستانکار ↑"),
            SelectOption("penalty", "کاهش طلب / بدهکار ↓"),
            SelectOption("assistance", "کمک‌هزینه / مساعده"),
            SelectOption("settle", "تسویه نقدی (فقط اوستا)")
        )
    }
    val targetPool = remember(fAdjKind, masters, nonDeletedUsers) {
        (if (fAdjKind == "settle") masters else nonDeletedUsers).map {
            SelectOption(it.id, "${it.name} (${if (it.type == "master") "اوستا" else "شاگرد/سایر"})")
        }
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
                title = if (editId != null) "ویرایش تعدیل" else "تعدیل جدید",
                badgeIcon = StayarIcons.Adjustment,
                badgeBorderColor = c.accent,
                onDismiss = onDismiss
            )

            StayarSheetDateStepper(
                label = "تاریخ ثبت",
                dateIso = fDate,
                onDateChange = onFDateChange,
                customHolidays = customHolidays
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StayarSheetDropdown(
                    label = "نوع تعدیل",
                    options = adjKinds,
                    selectedKey = fAdjKind,
                    onSelect = onFAdjKindChange,
                    required = true,
                    modifier = Modifier.weight(1f)
                )
                StayarSheetDropdown(
                    label = "شخص",
                    options = targetPool,
                    selectedKey = fUserId,
                    onSelect = onFUserIdChange,
                    required = true,
                    modifier = Modifier.weight(1f)
                )
            }

            StayarSheetAmountKeypad(
                value = fAmount,
                onValueChange = onFAmountChange,
                allowZero = false,
                testTag = "adjustment_amount_input"
            )

            StayarSheetTextField(
                label = if (fAdjKind == "settle") "دلیل / شرح تعدیل (اختیاری)" else "دلیل / شرح تعدیل (الزامی)",
                value = fDesc,
                onValueChange = onFDescChange,
                placeholder = "علت پاداش، جریمه یا مساعده را بنویسید",
                required = fAdjKind != "settle",
                maxLength = 200,
                testTag = "adjustment_desc_input"
            )

            StayarSheetActiveRow(
                label = "فعال در محاسبات",
                checked = fActive,
                onCheckedChange = onFActiveChange
            )

            AnimatedVisibility(visible = formErr.isNotBlank()) {
                Text(formErr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = c.danger)
            }

            StayarSheetFooter(
                submitLabel = if (editId != null) "ذخیره تغییرات" else "ثبت تعدیل",
                onCancel = onDismiss,
                onSubmit = onSubmit
            )

            Spacer(Modifier.size(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferEditorSheet(
    masters: List<DomainUser>,
    customHolidays: List<DomainHoliday>,
    editId: String?,
    fDate: String,
    onFDateChange: (String) -> Unit,
    fTransferKind: String,
    onFTransferKindChange: (String) -> Unit,
    fTransferFromId: String,
    onFTransferFromIdChange: (String) -> Unit,
    fTransferToId: String,
    onFTransferToIdChange: (String) -> Unit,
    fAmount: String,
    onFAmountChange: (String) -> Unit,
    fDesc: String,
    onFDescChange: (String) -> Unit,
    fActive: Boolean,
    onFActiveChange: (Boolean) -> Unit,
    formErr: String,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val masterOpts = remember(masters) { masters.map { SelectOption(it.id, it.name) } }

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
                title = if (editId != null) "ویرایش انتقال" else "انتقال جدید",
                badgeIcon = StayarIcons.TransferPillars,
                badgeBorderColor = c.brandGold,
                onDismiss = onDismiss
            )

            StayarSheetDateStepper(
                label = "تاریخ انتقال / برداشت",
                dateIso = fDate,
                onDateChange = onFDateChange,
                customHolidays = customHolidays
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StayarSheetFieldLabel(label = "نوع عملیات اوستا")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "peer" to "انتقال نظیربه‌نظیر",
                        "advance" to "مساعده اوستا از صندوق"
                    ).forEach { (key, label) ->
                        val sel = fTransferKind == key
                        Surface(
                            onClick = { onFTransferKindChange(key) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (sel) c.primaryBg else c.bgElev2,
                            border = BorderStroke(1.dp, if (sel) c.primaryBg else c.borderStrong),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = a11y.minTouchTarget)
                                .testTag("transfer_kind_$key")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (sel) c.primaryInk else c.text
                                )
                            }
                        }
                    }
                }
            }

            if (fTransferKind != "advance") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StayarSheetDropdown(
                        label = "از حساب اوستا",
                        options = masterOpts,
                        selectedKey = fTransferFromId,
                        onSelect = onFTransferFromIdChange,
                        required = true,
                        testTag = "transfer_from_selector",
                        modifier = Modifier.weight(1f)
                    )
                    StayarSheetDropdown(
                        label = "به حساب اوستا",
                        options = masterOpts,
                        selectedKey = fTransferToId,
                        onSelect = onFTransferToIdChange,
                        required = true,
                        testTag = "transfer_to_selector",
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                StayarSheetDropdown(
                    label = "به حساب اوستا (دریافت‌کننده)",
                    options = masterOpts,
                    selectedKey = fTransferToId,
                    onSelect = onFTransferToIdChange,
                    required = true,
                    testTag = "transfer_to_selector"
                )
                Text(
                    text = "برداشت مستقیم از صندوق مشترک کارگاه به نام اوستای دریافت‌کننده ثبت می‌شود.",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textDim
                )
            }

            StayarSheetAmountKeypad(
                value = fAmount,
                onValueChange = onFAmountChange,
                allowZero = false,
                testTag = "transfer_amount_input"
            )

            StayarSheetTextField(
                label = "شرح (اختیاری)",
                value = fDesc,
                onValueChange = onFDescChange,
                placeholder = "مثلاً برداشت علی‌الحساب اوستا یا تسویه داخلی",
                maxLength = 200,
                testTag = "transfer_desc_input"
            )

            StayarSheetActiveRow(
                label = "فعال در محاسبات",
                checked = fActive,
                onCheckedChange = onFActiveChange
            )

            AnimatedVisibility(visible = formErr.isNotBlank()) {
                Text(formErr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = c.danger)
            }

            StayarSheetFooter(
                submitLabel = if (editId != null) "ذخیره تغییرات" else "ثبت انتقال",
                onCancel = onDismiss,
                onSubmit = onSubmit
            )

            Spacer(Modifier.size(8.dp))
        }
    }
}
