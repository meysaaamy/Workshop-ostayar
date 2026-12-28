package com.workshop.ledger.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.workshop.ledger.domain.DomainAttachment
import com.workshop.ledger.domain.DomainAuditEntry
import com.workshop.ledger.domain.DomainCategory
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.StayarDomainHelpers
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.ConfirmDialog
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import kotlinx.coroutines.launch

data class SelectOption(val key: String, val label: String)

@Composable
fun StayarDropdownSelector(
    label: String,
    required: Boolean = false,
    options: List<SelectOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    testTag: String = "dropdown_selector",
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
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = c.text
            )
            if (required) {
                Text("*", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.danger)
            }
        }
        Box {
            Surface(
                onClick = { expanded = true },
                shape = RoundedCornerShape(10.dp),
                color = c.bgElev2,
                border = BorderStroke(1.dp, c.borderStrong),
                modifier = Modifier
                    .fillMaxWidth()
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
                        text = selectedLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = StayarIcons.ArrowDropDown,
                        contentDescription = label,
                        tint = c.textDim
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

@Composable
fun CategoryManagerDialog(
    categories: List<DomainCategory>,
    onAddCategory: (String) -> Unit,
    onRenameCategory: (DomainCategory, String) -> Unit,
    onDeleteCategory: (DomainCategory) -> Unit,
    onDismiss: () -> Unit,
    usageCountsById: Map<String, Int> = emptyMap()
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    var newName by remember { mutableStateOf("") }
    var editingCatId by remember { mutableStateOf<String?>(null) }
    var editingCatName by remember { mutableStateOf("") }
    var confirmDeleteCat by remember { mutableStateOf<DomainCategory?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev,
            border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionIconBadge(icon = StayarIcons.Folder, tone = SectionBadgeTone.GOLD, size = 34.dp)
                        Text("مدیریت دسته‌بندی هزینه‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = c.text)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(StayarIcons.Close, contentDescription = "بستن", tint = c.textDim)
                    }
                }
                HorizontalDivider(color = c.border)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("نام دسته جدید...", color = c.textMute) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = c.bgElev2,
                            unfocusedContainerColor = c.bgElev2,
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.borderStrong
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    StayarGradientButton(
                        onClick = {
                            val trimmed = newName.trim()
                            if (trimmed.isNotEmpty()) {
                                onAddCategory(trimmed)
                                newName = ""
                            }
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("افزودن", fontWeight = FontWeight.Bold, color = c.primaryInk)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories, key = { it.id }) { cat ->
                        val isEditing = editingCatId == cat.id
                        StayarSubCard(modifier = Modifier.fillMaxWidth()) {
                            if (isEditing) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = editingCatName,
                                        onValueChange = { editingCatName = it },
                                        singleLine = true,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            val clean = editingCatName.trim()
                                            if (clean.isNotEmpty()) {
                                                onRenameCategory(cat, clean)
                                            }
                                            editingCatId = null
                                        },
                                        modifier = Modifier.size(a11y.minTouchTarget)
                                    ) {
                                        Icon(StayarIcons.Check, contentDescription = "ذخیره نام دسته", tint = c.accent)
                                    }
                                    IconButton(
                                        onClick = { editingCatId = null },
                                        modifier = Modifier.size(a11y.minTouchTarget)
                                    ) {
                                        Icon(StayarIcons.Close, contentDescription = "لغو", tint = c.textDim)
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = c.text,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row {
                                        IconButton(
                                            onClick = {
                                                editingCatId = cat.id
                                                editingCatName = cat.name
                                            },
                                            modifier = Modifier.size(a11y.minTouchTarget)
                                        ) {
                                            Icon(StayarIcons.Edit, contentDescription = "تغییر نام دسته‌بندی", tint = c.textDim)
                                        }
                                        val usedCount = usageCountsById[cat.id] ?: 0
                                        IconButton(
                                            onClick = {
                                                if (usedCount > 0) confirmDeleteCat = cat
                                                else onDeleteCategory(cat)
                                            },
                                            modifier = Modifier.size(a11y.minTouchTarget)
                                        ) {
                                            Icon(StayarIcons.Delete, contentDescription = "حذف دسته‌بندی", tint = c.danger)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmDeleteCat?.let { targetCat ->
        val usedCount = usageCountsById[targetCat.id] ?: 0
        ConfirmDialog(
            title = "حذف دسته‌بندی «${targetCat.name}»",
            message = "این دسته‌بندی در ${ExactMath.toFaDigits(usedCount)} هزینه استفاده شده است. پس از حذف، آن هزینه‌ها به‌صورت «بدون دسته» نمایش داده می‌شوند. ادامه می‌دهید؟",
            confirmText = "بله، حذف شود",
            danger = true,
            onCancel = { confirmDeleteCat = null },
            onConfirm = {
                confirmDeleteCat = null
                onDeleteCategory(targetCat)
            }
        )
    }
}

@Composable
fun UserDeleteFlowDialog(
    userName: String,
    onSoftDelete: () -> Unit,
    onCascadeDelete: () -> Unit,
    onDismiss: () -> Unit,
    impact: StayarDomainHelpers.EntityDeleteImpact? = null
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    var cascadeConfirmStep by remember { mutableStateOf(false) }
    var cascadeTypedPhrase by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev,
            border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "حذف کاربر «$userName»",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text
                )
                if (!cascadeConfirmStep) {
                    Text(
                        text = "روش حذف را انتخاب کنید: «حذف نرم» کاربر را از فهرست پنهان می‌کند و قابل بازیابی است؛ اما «حذف کامل آبشاری» تمام سوابق حضور، دستمزد و پرداختی‌های او را برای همیشه پاک می‌کند.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textDim
                    )
                    if (impact != null && impact.totalAffected > 0) {
                        StayarSubCard(borderColor = c.warn, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "تأثیر حذف کامل: ${impact.details.joinToString(" • ")}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = c.warn
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onSoftDelete,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, c.borderStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = a11y.minTouchTarget)
                            .testTag("user_soft_delete_btn")
                    ) {
                        Text("حذف نرم (قابل واگرد)", color = c.text, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { cascadeConfirmStep = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = a11y.minTouchTarget)
                            .testTag("user_cascade_delete_step_btn")
                    ) {
                        Text("حذف کامل تمام سوابق (غیرقابل بازگشت)", fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .heightIn(min = a11y.minTouchTarget)
                    ) {
                        Text("انصراف", color = c.textDim, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text(
                        text = "این عملیات غیرقابل بازگشت است و تمام رکوردهای مرتبط با «$userName» برای همیشه پاک می‌شوند. برای تأیید عبارت «حذف» را بنویسید:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.danger,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = cascadeTypedPhrase,
                        onValueChange = { cascadeTypedPhrase = it },
                        placeholder = { Text("تایپ: حذف") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_cascade_confirm_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { cascadeConfirmStep = false },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = a11y.minTouchTarget)
                        ) {
                            Text("بازگشت", color = c.text)
                        }
                        Button(
                            onClick = onCascadeDelete,
                            enabled = StayarDomainHelpers.typedConfirmOk(cascadeTypedPhrase, "حذف"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = a11y.minTouchTarget)
                                .testTag("user_cascade_delete_confirm_btn")
                        ) {
                            Text("حذف قطعی", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AuditHistoryCard(
    entries: List<DomainAuditEntry>,
    onClose: () -> Unit,
    onRestore: (String) -> Unit,
    usersById: Map<String, String> = emptyMap(),
    categoriesById: Map<String, String> = emptyMap(),
    onCheckRevertConflicts: (suspend (String) -> List<DomainAuditEntry>)? = null
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val scope = rememberCoroutineScope()
    var inspectEntry by remember { mutableStateOf<DomainAuditEntry?>(null) }
    var conflictRestoreTarget by remember { mutableStateOf<Pair<DomainAuditEntry, List<DomainAuditEntry>>?>(null) }

    StayarCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                SectionIconBadge(icon = StayarIcons.History, tone = SectionBadgeTone.DEFAULT, size = 34.dp)
                Text(
                    text = "تاریخچه تغییرات و رکوردهای باطل‌شده",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = c.text
                )
            }
            TextButton(onClick = onClose) {
                Text("بستن", fontWeight = FontWeight.Bold, color = c.accent)
            }
        }
        HorizontalDivider(color = c.border)

        if (entries.isEmpty()) {
            Text(
                text = "هنوز تغییری در تاریخچه این بخش ثبت نشده است.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textDim,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.take(30).forEach { al ->
                    val actionLabel = when (al.action) {
                        "CREATE" -> "ایجاد"
                        "UPDATE" -> "ویرایش"
                        "VOID" -> "حذف نرم (ابطال)"
                        else -> "بازیابی"
                    }
                    val actionStripe = when (al.action) {
                        "VOID" -> c.debitAccent
                        "UPDATE" -> c.brandGold
                        else -> c.creditBorder
                    }
                    val actorDisplay = al.actorName.ifBlank { al.actorId }
                    val isReverted = !al.revertedBy.isNullOrBlank()
                    StayarSubCard(
                        onClick = { inspectEntry = al },
                        startStripeColor = actionStripe,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(actionLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = c.text)
                                    if (isReverted) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = c.bgElev2,
                                            border = BorderStroke(1.dp, c.border)
                                        ) {
                                            Text(
                                                text = "واگرد شده",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.textMute,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append("(${al.entityId})")
                                        if (actorDisplay.isNotBlank()) append(" • شریک: $actorDisplay")
                                    },
                                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                                    color = c.textDim
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { inspectEntry = al }) {
                                    Text("جزئیات", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.accent)
                                }
                                if (al.action == "VOID" && !isReverted) {
                                    OutlinedButton(
                                        onClick = {
                                            if (onCheckRevertConflicts != null) {
                                                scope.launch {
                                                    val conflicts = onCheckRevertConflicts(al.id)
                                                    if (conflicts.isNotEmpty()) {
                                                        conflictRestoreTarget = al to conflicts
                                                    } else {
                                                        onRestore(al.id)
                                                    }
                                                }
                                            } else {
                                                onRestore(al.id)
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, c.borderStrong),
                                        modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                                    ) {
                                        Icon(StayarIcons.Undo, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("بازیابی", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectEntry?.let { entry ->
        AuditDiffDialog(
            entry = entry,
            usersById = usersById,
            categoriesById = categoriesById,
            onDismiss = { inspectEntry = null }
        )
    }

    conflictRestoreTarget?.let { (entry, conflicts) ->
        ConfirmDialog(
            title = "تداخل احتمالی در بازیابی",
            message = "پس از این تغییر، ${ExactMath.toFaDigits(conflicts.size)} تغییر جدیدتر روی همین رکورد ثبت شده است. بازیابی ممکن است آن‌ها را بازنویسی کند. ادامه می‌دهید؟",
            confirmText = "بله، بازیابی انجام شود",
            danger = true,
            onCancel = { conflictRestoreTarget = null },
            onConfirm = {
                conflictRestoreTarget = null
                onRestore(entry.id)
            }
        )
    }
}

@Composable
private fun AuditDiffDialog(
    entry: DomainAuditEntry,
    usersById: Map<String, String>,
    categoriesById: Map<String, String>,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val diffs = remember(entry.id, usersById, categoriesById) {
        StayarDomainHelpers.diffSnapshots(
            beforeJson = entry.beforeJson,
            afterJson = entry.afterJson,
            usersById = usersById,
            categoriesById = categoriesById
        )
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev,
            border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("audit_diff_dialog")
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
                    Text(
                        text = "تفاوت قبل و بعد تغییر",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(StayarIcons.Close, contentDescription = "بستن", tint = c.textDim)
                    }
                }
                HorizontalDivider(color = c.border)
                if (diffs.isEmpty()) {
                    Text(
                        text = "اطلاعات مقایسه‌ای برای این رویداد موجود نیست.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textDim
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(diffs, key = { it.key }) { d ->
                            StayarSubCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(d.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.text)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("قبل: ${d.beforeValue}", style = MaterialTheme.typography.labelSmall, color = c.debit, modifier = Modifier.weight(1f))
                                        Text("بعد: ${d.afterValue}", style = MaterialTheme.typography.labelSmall, color = c.credit, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = a11y.minTouchTarget)
                ) {
                    Text("بستن", fontWeight = FontWeight.Bold, color = c.text)
                }
            }
        }
    }
}

@Composable
fun AttachmentPreviewDialog(
    attachment: DomainAttachment,
    vm: StayarViewModel,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val bitmap = remember(attachment.relativePath) {
        val bytes = vm.readAttachmentBytes(attachment.relativePath)
        bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev,
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("تصویر رسید ضمیمه‌شده", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = c.text)
                    IconButton(onClick = onDismiss) {
                        Icon(StayarIcons.Close, contentDescription = "بستن", tint = c.textDim)
                    }
                }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "تصویر رسید",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                    )
                } else {
                    Text("فایل تصویر یافت نشد.", color = c.danger)
                }
            }
        }
    }
}
