package com.workshop.ledger.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.workshop.ledger.data.BackupSnapshotSummary
import com.workshop.ledger.domain.AppPrefs
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.ConfirmDialog
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SafBackupAndSnapshotsSection(
    appPrefs: AppPrefs,
    snapshots: List<BackupSnapshotSummary>,
    vm: StayarViewModel
) {
    val c = LocalStayarColors.current
    val context = LocalContext.current
    var confirmRestoreSnap by remember { mutableStateOf<BackupSnapshotSummary?>(null) }

    val pickSafTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        val nextCadence = if (appPrefs.safBackupCadence == "off") "daily" else appPrefs.safBackupCadence
        vm.configureSafAutoBackup(uri.toString(), nextCadence)
    }

    val safDisplayName = remember(appPrefs.safAutoBackupTreeUri) {
        val u = appPrefs.safAutoBackupTreeUri
        if (u.isNullOrBlank()) null
        else runCatching { DocumentFile.fromTreeUri(context, Uri.parse(u))?.name }.getOrNull() ?: "پوشه انتخاب‌شده"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionIconBadge(
            icon = StayarIcons.Folder,
            tone = if (safDisplayName != null) SectionBadgeTone.CREDIT else SectionBadgeTone.DEFAULT,
            size = 34.dp
        )
        Text(
            text = "پشتیبان خودکار دوره‌ای در پوشه انتخابی گوشی (SAF)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = c.text,
            modifier = Modifier.weight(1f)
        )
    }

    StayarSubCard(
        startStripeColor = if (safDisplayName != null) c.credit else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = if (safDisplayName != null) "پوشه فعلی: $safDisplayName" else "هنوز پوشه‌ای برای پشتیبان خودکار انتخاب نشده است.",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = c.text
        )
        if (appPrefs.lastSafAutoBackupAt != null) {
            Text(
                text = "آخرین پشتیبان خودکار: ${formatEpochJalali(appPrefs.lastSafAutoBackupAt!!)}",
                style = NumericTextStyle.copy(fontSize = 11.sp),
                color = c.textDim
            )
        }
        if (!appPrefs.lastSafAutoBackupError.isNullOrBlank()) {
            Text(
                text = "خطای اخیر: ${appPrefs.lastSafAutoBackupError}",
                style = MaterialTheme.typography.labelSmall,
                color = c.danger
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StayarChipButton(
                onClick = {
                    vm.suppressNextAutoLockForPicker()
                    runCatching { pickSafTreeLauncher.launch(null) }
                        .onFailure { vm.clearPickerSuppressionOnResume() }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("saf_pick_folder_button")
            ) {
                Icon(StayarIcons.Folder, contentDescription = null, tint = c.text, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("انتخاب پوشه پشتیبان خودکار", color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            StayarChipButton(
                onClick = { vm.runSafAutoBackupNow() },
                modifier = Modifier.testTag("saf_run_now_button")
            ) {
                Text("اجرای فوری", color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("off" to "غیرفعال", "daily" to "روزانه", "weekly" to "هفتگی").forEach { (cadKey, cadLabel) ->
                val selected = appPrefs.safBackupCadence == cadKey
                StayarChipButton(
                    onClick = { vm.configureSafAutoBackup(appPrefs.safAutoBackupTreeUri, cadKey) },
                    containerColor = if (selected) c.primaryBg else c.bgElev,
                    contentColor = if (selected) c.primaryInk else c.text,
                    borderColor = if (selected) c.primaryBg else c.borderStrong,
                    modifier = Modifier.testTag("saf_cadence_${cadKey}_button")
                ) {
                    Text(cadLabel, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
            text = "پشتیبان‌های خودکار (۳ نسخه آخر) و نسخه بازیابی اضطراری",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = c.text,
            modifier = Modifier.weight(1f)
        )
        StayarChipButton(
            onClick = { vm.createImmediateAutoSnapshot() },
            modifier = Modifier.testTag("snapshot_create_now_button")
        ) {
            Icon(StayarIcons.Refresh, contentDescription = null, tint = c.text, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("ثبت اسنپ‌شات فوری", color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
    }

    if (snapshots.isEmpty()) {
        Text(
            text = "هنوز اسنپ‌شات خودکاری ثبت نشده است.",
            style = MaterialTheme.typography.bodySmall,
            color = c.textDim
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            snapshots.forEach { sn ->
                StayarSubCard(
                    startStripeColor = c.brandGold,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sn.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = c.text)
                            Text(
                                text = "${formatEpochJalali(sn.createdAt)} • SHA-256: ${sn.sha256.take(10)}...",
                                style = NumericTextStyle.copy(fontSize = 11.sp),
                                color = c.textDim
                            )
                        }
                        StayarChipButton(
                            onClick = { confirmRestoreSnap = sn },
                            modifier = Modifier.testTag("snapshot_restore_${sn.id}")
                        ) {
                            Text("بازیابی این نسخه", color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    confirmRestoreSnap?.let { sn ->
        ConfirmDialog(
            title = "بازیابی اسنپ‌شات محلی",
            message = "آیا وضعیت برنامه به «${sn.label}» بازگردانده شود؟ پیش از بازیابی، نسخه اضطراری از وضعیت فعلی ذخیره خواهد شد.",
            confirmText = "بله، بازیابی شود",
            danger = true,
            onCancel = { confirmRestoreSnap = null },
            onConfirm = {
                confirmRestoreSnap = null
                vm.restoreLocalSnapshot(sn.id)
            }
        )
    }
}

private fun formatEpochJalali(epochMillis: Long): String {
    val iso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMillis))
    val time = ExactMath.toFaDigits(SimpleDateFormat("HH:mm", Locale.US).format(Date(epochMillis)))
    return "${JalaliCalendar.formatJalaliDisplay(iso)} ساعت $time"
}
