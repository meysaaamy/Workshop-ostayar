package com.workshop.ledger.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.data.BackupManager
import com.workshop.ledger.data.BackupSnapshotSummary
import com.workshop.ledger.domain.AppPrefs
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.ConfirmDialog
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.export.StayarExportShareHelper
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class DryRunPreviewState(
    val bytes: ByteArray,
    val fileName: String,
    val passwordUsed: String,
    val parsed: BackupManager.ParsedBackupResult
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupCenterSection(
    agg: ProjectAggregate,
    appPrefs: AppPrefs,
    snapshots: List<BackupSnapshotSummary>,
    vm: StayarViewModel
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var bkpPassword by remember { mutableStateOf("") }
    var restorePassword by remember { mutableStateOf("") }
    var dryRunPreview by remember { mutableStateOf<DryRunPreviewState?>(null) }
    var diffReplacePreview by remember { mutableStateOf<BackupManager.BackupDiffPreview?>(null) }
    var diffMergePreview by remember { mutableStateOf<BackupManager.BackupDiffPreview?>(null) }
    var confirmReplaceAll by remember { mutableStateOf(false) }

    LaunchedEffect(dryRunPreview) {
        val pv = dryRunPreview
        if (pv != null && pv.parsed.valid) {
            diffReplacePreview = runCatching {
                vm.backupOps.buildBackupDiffPreview(pv.parsed.projects, mergeMode = false)
            }.getOrNull()
            diffMergePreview = runCatching {
                vm.backupOps.buildBackupDiffPreview(pv.parsed.projects, mergeMode = true)
            }.getOrNull()
        } else {
            diffReplacePreview = null
            diffMergePreview = null
        }
    }

    var pendingBackupBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingBackupMsg by remember { mutableStateOf("") }
    var pendingBackupName by remember { mutableStateOf("stayar-backup") }
    var pendingBackupMime by remember { mutableStateOf("application/zip") }

    val saveZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val bytes = pendingBackupBytes
        val msg = pendingBackupMsg
        pendingBackupBytes = null
        if (uri != null && bytes != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) { StayarExportShareHelper.writeBytesToUri(context, uri, bytes) }
                }.onSuccess {
                    vm.showToast(msg)
                }.onFailure { err ->
                    vm.showToast(err.message ?: "خطا در ذخیره فایل پشتیبان", isError = true)
                }
            }
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val bytes = pendingBackupBytes
        val msg = pendingBackupMsg
        pendingBackupBytes = null
        if (uri != null && bytes != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) { StayarExportShareHelper.writeBytesToUri(context, uri, bytes) }
                }.onSuccess {
                    vm.showToast(msg)
                }.onFailure { err ->
                    vm.showToast(err.message ?: "خطا در ذخیره فایل JSON", isError = true)
                }
            }
        }
    }

    fun launchBackupSaveOrFallback(isZip: Boolean, fileName: String, bytes: ByteArray, msg: String) {
        pendingBackupBytes = bytes
        pendingBackupMsg = msg
        pendingBackupName = fileName
        pendingBackupMime = if (isZip) "application/zip" else "application/json"
        vm.suppressNextAutoLockForPicker()
        val launched = runCatching {
            if (isZip) saveZipLauncher.launch(fileName) else saveJsonLauncher.launch(fileName)
        }
        launched.onFailure {
            pendingBackupBytes = null
            scope.launch {
                val cached = withContext(Dispatchers.IO) {
                    StayarExportShareHelper.writeCacheFile(context, pendingBackupName, bytes)
                }
                StayarExportShareHelper.shareFile(context, cached, pendingBackupMime, msg)
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val readOutcome = runCatching {
                withContext(Dispatchers.IO) { StayarExportShareHelper.readBytesWithName(context, uri) }
            }
            readOutcome.onFailure { err ->
                vm.showToast(err.message ?: "خطا در خواندن فایل پشتیبان", isError = true)
            }.onSuccess { (name, bytes) ->
                val res = vm.backupOps.dryRunBackupBytes(bytes, name, restorePassword)
                res.onFailure { err ->
                    vm.showToast(err.message ?: "خطا در بررسی فایل پشتیبان", isError = true)
                }.onSuccess { parsed ->
                    dryRunPreview = DryRunPreviewState(bytes, name, restorePassword, parsed)
                }
            }
        }
    }

    StayarCard(
        showBlueprintCorner = true,
        cornerVariant = HeroCornerVariant.WALLET,
        startStripeColor = c.credit,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionIconBadge(icon = StayarIcons.Shield, tone = SectionBadgeTone.GOLD)
            Text(
                text = "پشتیبان‌گیری و بازیابی امن (ZIP نسخه ۲ با SHA-256 و AES-256-GCM)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = c.text,
                modifier = Modifier.weight(1f)
            )
        }
        Text(
            text = "توصیه ایمنی: همیشه یک نسخه از فایل پشتیبان را در حافظه خارج از دستگاه نگهداری کنید. در صورت تعیین رمز عبور، بازیابی بدون رمز غیرممکن خواهد بود.",
            style = MaterialTheme.typography.bodySmall,
            color = c.textDim
        )
        StayarDoubleRuleDivider()

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "رمز عبور اختیاری برای رمزنگاری پشتیبان (AES-256-GCM با PBKDF2):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = c.text
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = bkpPassword,
                    onValueChange = { bkpPassword = it },
                    placeholder = { Text("خالی = بدون رمزنگاری") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = c.bgElev2,
                        unfocusedContainerColor = c.bgElev2,
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.borderStrong
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_export_password_input")
                )
            }
            Text(
                text = "رمز عبور در برنامه ذخیره نمی‌شود؛ لطفاً آن را در جای امن یادداشت کنید.",
                style = MaterialTheme.typography.labelSmall,
                color = c.textMute
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StayarGradientButton(
                onClick = {
                    scope.launch {
                        runCatching { vm.backupOps.exportFullZipBytes(bkpPassword) }
                            .onSuccess { (fileName, bytes) ->
                                launchBackupSaveOrFallback(
                                    isZip = true,
                                    fileName = fileName,
                                    bytes = bytes,
                                    msg = "فایل پشتیبان کامل (ZIP v2) ذخیره شد"
                                )
                            }
                            .onFailure { vm.showToast(it.message ?: "خطا در تهیه پشتیبان", isError = true) }
                    }
                },
                modifier = Modifier.testTag("backup_export_full_zip_button")
            ) {
                Icon(StayarIcons.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("پشتیبان کامل همه پروژه‌ها (ZIP v2)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }

            StayarChipButton(
                onClick = {
                    scope.launch {
                        runCatching {
                            val (fileName, bytes) = vm.backupOps.exportFullZipBytes(bkpPassword)
                            withContext(Dispatchers.IO) { StayarExportShareHelper.writeCacheFile(context, fileName, bytes) }
                        }.onSuccess { cached ->
                            vm.suppressNextAutoLockForPicker()
                            StayarExportShareHelper.shareFile(context, cached, "application/zip", "ارسال فایل پشتیبان اوستاغلام")
                        }.onFailure { vm.showToast(it.message ?: "خطا در اشتراک پشتیبان", isError = true) }
                    }
                },
                modifier = Modifier.testTag("backup_share_full_zip_button")
            ) {
                Icon(StayarIcons.Share, contentDescription = "اشتراک پشتیبان کامل", tint = c.text, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("ارسال", color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }

            StayarChipButton(
                onClick = {
                    scope.launch {
                        runCatching { vm.backupOps.exportProjectZipBytes(bkpPassword) }
                            .onSuccess { (fileName, bytes) ->
                                launchBackupSaveOrFallback(
                                    isZip = true,
                                    fileName = fileName,
                                    bytes = bytes,
                                    msg = "فایل پشتیبان پروژه فعال ذخیره شد"
                                )
                            }
                            .onFailure { vm.showToast(it.message ?: "خطا در تهیه پشتیبان پروژه", isError = true) }
                    }
                },
                modifier = Modifier.testTag("backup_export_project_zip_button")
            ) {
                Icon(StayarIcons.Download, contentDescription = null, tint = c.text, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("پشتیبان پروژه فعال (ZIP v2)", color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }

            StayarChipButton(
                onClick = {
                    scope.launch {
                        runCatching { vm.backupOps.exportFullJsonBytes() }
                            .onSuccess { (fileName, bytes) ->
                                launchBackupSaveOrFallback(
                                    isZip = false,
                                    fileName = fileName,
                                    bytes = bytes,
                                    msg = "فایل JSON سازگار کلاسیک ذخیره شد"
                                )
                            }
                            .onFailure { vm.showToast(it.message ?: "خطا در تهیه خروجی JSON", isError = true) }
                    }
                },
                modifier = Modifier.testTag("backup_export_json_button")
            ) {
                Text("خروجی JSON سازگار کلاسیک", color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
        }

        StayarDoubleRuleDivider()

        Text(
            text = "بازیابی از فایل پشتیبان (ZIP نسخه ۲ یا JSON نسخه ۱)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = c.text
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OutlinedTextField(
                value = restorePassword,
                onValueChange = { restorePassword = it },
                placeholder = { Text("رمز فایل پشتیبان (در صورت رمزدار بودن)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = c.bgElev2,
                    unfocusedContainerColor = c.bgElev2,
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.borderStrong
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_restore_password_input")
            )
        }
        StayarChipButton(
            onClick = {
                vm.suppressNextAutoLockForPicker()
                runCatching { openBackupLauncher.launch(arrayOf("application/zip", "application/json", "*/*")) }
                    .onFailure { vm.showToast("بازکننده فایل در دسترس نیست", isError = true) }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("backup_pick_restore_file_button")
        ) {
            Icon(StayarIcons.UploadFile, contentDescription = null, tint = c.text, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("انتخاب فایل و بررسی پیش‌نمایش (Dry-Run & Diff)", color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }

        dryRunPreview?.let { preview ->
            StayarSubCard(
                borderColor = if (preview.parsed.valid) c.success else c.danger,
                startStripeColor = if (preview.parsed.valid) c.credit else c.danger,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_dry_run_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "پیش‌نمایش «${preview.fileName}»",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                    Text(
                        text = if (preview.parsed.valid) "تأیید SHA-256 و ساختار داده" else "دارای خطای اعتبارسنجی",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (preview.parsed.valid) c.success else c.danger
                    )
                }

                Text(
                    text = "فرمت نسخه ${ExactMath.toFaDigits(preview.parsed.format)} • ساختار ${ExactMath.toFaDigits(preview.parsed.schemaVersion)} • " +
                        if (preview.parsed.encrypted) "رمزنگاری‌شده" else "بدون رمزنگاری",
                    style = NumericTextStyle.copy(fontSize = 11.sp),
                    color = c.textDim
                )

                val diff = diffReplacePreview
                if (diff != null) {
                    HorizontalDivider(color = c.border)
                    Text(
                        text = "مقایسه تغییرات (Diff): فعلی ${ExactMath.toFaDigits(diff.currentProjectCount)} پروژه (${ExactMath.toFaDigits(diff.currentTotalRecords)} رکورد) ← ورودی ${ExactMath.toFaDigits(diff.incomingProjectCount)} پروژه (${ExactMath.toFaDigits(diff.incomingTotalRecords)} رکورد)",
                        style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = c.info
                    )
                    if (diff.protectedLockedPeriodsCount > 0) {
                        Text(
                            text = "دوره‌های قفل‌شده محافظت‌شده در سیستم فعلی: ${ExactMath.toFaDigits(diff.protectedLockedPeriodsCount)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.warn
                        )
                    }
                    diffMergePreview?.conflicts?.forEach { conflict ->
                        Text("• $conflict", style = MaterialTheme.typography.labelSmall, color = c.warn)
                    }
                }

                preview.parsed.summary.forEach { s ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(s.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = c.text)
                        Text(
                            text = "${ExactMath.toFaDigits(s.usersCount)} کاربر • ${ExactMath.toFaDigits(s.attendanceCount)} حضور • ${ExactMath.toFaDigits(s.txCount)} تراکنش",
                            style = NumericTextStyle.copy(fontSize = 11.sp),
                            color = c.textDim
                        )
                    }
                }

                if (preview.parsed.errors.isNotEmpty()) {
                    preview.parsed.errors.forEach { err ->
                        Text("• $err", style = MaterialTheme.typography.labelSmall, color = c.danger)
                    }
                }

                if (preview.parsed.valid) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StayarGradientButton(
                            onClick = { confirmReplaceAll = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_apply_replace_all_button")
                        ) {
                            Text("جایگزینی کامل (همراه با ذخیره کپی اضطراری قبلی)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StayarChipButton(
                                onClick = {
                                    vm.backupOps.applyBackupRestoreBytes(
                                        bytes = preview.bytes,
                                        fileName = preview.fileName,
                                        password = preview.passwordUsed,
                                        restoreMode = "merge_project"
                                    ) { ok -> if (ok) dryRunPreview = null }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_apply_merge_button")
                            ) {
                                Text("افزودن به عنوان پروژه جداگانه", color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            }
                            TextButton(
                                onClick = { dryRunPreview = null },
                                modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                            ) {
                                Text("انصراف", color = c.textDim)
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = c.border)

        SafBackupAndSnapshotsSection(
            appPrefs = appPrefs,
            snapshots = snapshots,
            vm = vm
        )
    }

    if (confirmReplaceAll && dryRunPreview != null) {
        val pv = dryRunPreview!!
        ConfirmDialog(
            title = "تأیید جایگزینی کامل داده‌ها",
            message = "پیش از جایگزینی کامل از فایل «${pv.fileName}»، یک کپی اضطراری از وضعیت فعلی برنامه به‌صورت خودکار ذخیره می‌شود. ادامه می‌دهید؟",
            confirmText = "بله، جایگزینی انجام شود",
            danger = true,
            onCancel = { confirmReplaceAll = false },
            onConfirm = {
                confirmReplaceAll = false
                vm.backupOps.applyBackupRestoreBytes(
                    bytes = pv.bytes,
                    fileName = pv.fileName,
                    password = pv.passwordUsed,
                    restoreMode = "replace_all"
                ) { ok -> if (ok) dryRunPreview = null }
            }
        )
    }
}
