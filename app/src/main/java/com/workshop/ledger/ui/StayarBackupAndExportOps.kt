package com.workshop.ledger.ui

import android.app.Application
import android.graphics.Bitmap
import com.workshop.ledger.data.BackupManager
import com.workshop.ledger.data.BackupSnapshotSummary
import com.workshop.ledger.data.SafAutoBackupManager
import com.workshop.ledger.data.StayarRepository
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainExporters
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.Rational
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.export.StayarPdfRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal class StayarBackupAndExportOps(
    private val app: Application,
    private val repo: StayarRepository,
    private val scope: CoroutineScope,
    private val activeAggregateProvider: () -> ProjectAggregate?,
    private val computeResultProvider: () -> StayarEngine.ComputeResult?,
    private val updateSnapshots: (List<BackupSnapshotSummary>) -> Unit,
    private val switchObservedProject: (String) -> Unit,
    private val onSaveStatus: (SaveStatus) -> Unit,
    private val onRecoveryCodeGenerated: (String?) -> Unit,
    private val playTickFeedback: (Long) -> Unit,
    private val playErrorFeedback: () -> Unit,
    private val playChimeFeedback: () -> Unit,
    private val showToast: (String, Boolean, String?) -> Unit
) {
    private fun jalaliFilenameTag(): String =
        JalaliCalendar.gregIsoToJalaliLatin(JalaliCalendar.todayGregIso()).replace("/", "-")

    fun renameActiveProject(newName: String) {
        val agg = activeAggregateProvider() ?: return
        val clean = newName.trim().take(80)
        if (clean.isEmpty()) {
            playErrorFeedback()
            showToast("نام پروژه نمی‌تواند خالی باشد", true, null)
            return
        }
        scope.launch {
            playTickFeedback(8L)
            onSaveStatus(SaveStatus.SAVING)
            runCatching {
                withContext(Dispatchers.IO) {
                    repo.updateProjectConfig(agg.project.id) { it.copy(name = clean) }
                }
            }.onSuccess {
                onSaveStatus(SaveStatus.SAVED)
                showToast("نام پروژه تغییر یافت", false, null)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: "خطا در تغییر نام پروژه", true, null)
            }
        }
    }

    fun setBaseHalfHours(baseHalfHours: Int) {
        val agg = activeAggregateProvider() ?: return
        if (baseHalfHours !in DomainConstants.ParamBounds.MIN_BASE_HALF_HOURS..DomainConstants.ParamBounds.MAX_BASE_HALF_HOURS) {
            playErrorFeedback()
            showToast(DomainStrings.V_PARAM_BOUNDS, true, null)
            return
        }
        scope.launch {
            playTickFeedback(8L)
            onSaveStatus(SaveStatus.SAVING)
            withContext(Dispatchers.IO) {
                repo.updateProjectConfig(agg.project.id) { it.copy(baseHalfHours = baseHalfHours) }
            }
            onSaveStatus(SaveStatus.SAVED)
            showToast("ساعت پایه روزانه ذخیره شد", false, null)
        }
    }

    fun setOvertimeFactor(raw: String) {
        val agg = activeAggregateProvider() ?: return
        val parsed = runCatching { Rational.fromDecimalString(raw.trim(), Rational.ZERO) }.getOrNull()
        if (parsed == null || parsed < Rational.ONE || parsed > Rational.fromInt(10)) {
            playErrorFeedback()
            showToast("ضریب اضافه‌کار باید بین ۱ تا ۱۰ باشد", true, null)
            return
        }
        val cleanStr = parsed.toDecimalString(2)
        scope.launch {
            playTickFeedback(8L)
            onSaveStatus(SaveStatus.SAVING)
            withContext(Dispatchers.IO) {
                repo.updateProjectConfig(agg.project.id) { it.copy(overtimeFactor = cleanStr) }
            }
            onSaveStatus(SaveStatus.SAVED)
            showToast("ضریب اضافه‌کار ذخیره شد", false, null)
        }
    }

    fun setAbsentPenalty(raw: String) {
        val agg = activeAggregateProvider() ?: return
        val parsed = runCatching { Rational.fromDecimalString(raw.trim(), Rational.fromInt(-1)) }.getOrNull()
        if (parsed == null || parsed < Rational.ZERO || parsed > Rational.fromInt(3)) {
            playErrorFeedback()
            showToast("ضریب کسر غیبت باید بین ۰ تا ۳ باشد", true, null)
            return
        }
        val cleanStr = parsed.toDecimalString(2)
        scope.launch {
            playTickFeedback(8L)
            onSaveStatus(SaveStatus.SAVING)
            withContext(Dispatchers.IO) {
                repo.updateProjectConfig(agg.project.id) { it.copy(absentPenalty = cleanStr) }
            }
            onSaveStatus(SaveStatus.SAVED)
            showToast("ضریب کسر غیبت ذخیره شد", false, null)
        }
    }

    fun setReportRange(fromIso: String, toIso: String) {
        val agg = activeAggregateProvider() ?: return
        val f = fromIso.trim()
        val t = toIso.trim()
        if (f.isNotEmpty() && !JalaliCalendar.isValidGregIso(f)) {
            playErrorFeedback()
            showToast(DomainStrings.V_BAD_DATE, true, null)
            return
        }
        if (t.isNotEmpty() && !JalaliCalendar.isValidGregIso(t)) {
            playErrorFeedback()
            showToast(DomainStrings.V_BAD_DATE, true, null)
            return
        }
        if (f.isNotEmpty() && t.isNotEmpty() && f > t) {
            playErrorFeedback()
            showToast(DomainStrings.V_DATE_ORDER, true, null)
            return
        }
        scope.launch {
            playTickFeedback(8L)
            onSaveStatus(SaveStatus.SAVING)
            withContext(Dispatchers.IO) {
                repo.updateProjectConfig(agg.project.id) { it.copy(rangeFrom = f, rangeTo = t) }
            }
            onSaveStatus(SaveStatus.SAVED)
            showToast("بازه گزارش به‌روزرسانی شد", false, null)
        }
    }

    fun setEnableAttachments(enabled: Boolean) {
        val agg = activeAggregateProvider() ?: return
        scope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) {
                repo.updateProjectConfig(agg.project.id) { it.copy(enableAttachments = enabled) }
            }
        }
    }

    fun setPin(pin: String, onComplete: () -> Unit = {}) {
        val clean = pin.trim()
        scope.launch {
            playTickFeedback(10L)
            val res = withContext(Dispatchers.IO) { repo.setPin(clean) }
            onRecoveryCodeGenerated(res?.recoveryCode)
            showToast(
                if (clean.isNotEmpty()) "رمز قفل برنامه فعال شد (کد بازیابی را یادداشت کنید)"
                else "قفل عددی برنامه غیرفعال شد",
                false,
                null
            )
            onComplete()
        }
    }

    fun clearPin(onComplete: () -> Unit = {}) {
        scope.launch {
            playTickFeedback(10L)
            withContext(Dispatchers.IO) { repo.clearPin() }
            onRecoveryCodeGenerated(null)
            showToast("قفل عددی برنامه غیرفعال شد", false, null)
            onComplete()
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        scope.launch {
            playTickFeedback(8L)
            withContext(Dispatchers.IO) { repo.setBiometricEnabled(enabled) }
            showToast(
                if (enabled) "بازگشایی با اثر انگشت / قفل دستگاه فعال شد"
                else "بازگشایی بیومتریک غیرفعال شد",
                false,
                null
            )
        }
    }

    // === Exports (CSV, Vector A4 PDF, High-DPI PNG, RC Receipt Card) ===

    suspend fun buildFinancialReportCsvBytes(): Pair<String, ByteArray> = withContext(Dispatchers.IO) {
        val agg = activeAggregateProvider() ?: error("پروژه فعال یافت نشد")
        val r = computeResultProvider() ?: StayarEngine.compute(agg)
        val csv = DomainExporters.buildFinancialReportCsv(agg, r)
        repo.recordExportTimestamp()
        "stayar-financial-report-${agg.project.id}.csv" to csv.toByteArray(Charsets.UTF_8)
    }

    suspend fun buildDetailedAuditCsvBytes(): Pair<String, ByteArray> = withContext(Dispatchers.IO) {
        val agg = activeAggregateProvider() ?: error("پروژه فعال یافت نشد")
        val csv = DomainExporters.buildDetailedAuditCsv(agg)
        repo.recordExportTimestamp()
        "stayar-detailed-audit-${agg.project.id}.csv" to csv.toByteArray(Charsets.UTF_8)
    }

    suspend fun buildModuleCsvBytes(module: String): Pair<String, ByteArray> = withContext(Dispatchers.IO) {
        val agg = activeAggregateProvider() ?: error("پروژه فعال یافت نشد")
        val csv = DomainExporters.buildModuleCsv(agg, module)
        repo.recordExportTimestamp()
        "stayar-$module-${agg.project.id}-${jalaliFilenameTag()}.csv" to csv.toByteArray(Charsets.UTF_8)
    }

    suspend fun buildOverallReportPdfFile(inkSaver: Boolean = false): File = withContext(Dispatchers.IO) {
        val agg = activeAggregateProvider() ?: error("پروژه فعال یافت نشد")
        val r = computeResultProvider() ?: StayarEngine.compute(agg)
        val file = StayarPdfRenderer.generateOverallReportPdf(app, agg, r, inkSaver = inkSaver)
        repo.recordExportTimestamp()
        file
    }

    suspend fun buildIndividualStatementPdfFile(userId: String, inkSaver: Boolean = false): File = withContext(Dispatchers.IO) {
        val agg = activeAggregateProvider() ?: error("پروژه فعال یافت نشد")
        val r = computeResultProvider() ?: StayarEngine.compute(agg)
        val file = StayarPdfRenderer.generateIndividualStatementPdf(app, agg, r, userId, inkSaver = inkSaver)
        repo.recordExportTimestamp()
        file
    }

    suspend fun buildOverallReportPreviewPages(inkSaver: Boolean = false): List<Bitmap> = withContext(Dispatchers.IO) {
        val agg = activeAggregateProvider() ?: error("پروژه فعال یافت نشد")
        val r = computeResultProvider() ?: StayarEngine.compute(agg)
        StayarPdfRenderer.renderOverallReportPreviewBitmaps(app, agg, r, inkSaver = inkSaver)
    }

    suspend fun buildIndividualStatementPreviewPages(userId: String, inkSaver: Boolean = false): List<Bitmap> = withContext(Dispatchers.IO) {
        val agg = activeAggregateProvider() ?: error("پروژه فعال یافت نشد")
        val r = computeResultProvider() ?: StayarEngine.compute(agg)
        StayarPdfRenderer.renderIndividualStatementPreviewBitmaps(app, agg, r, userId, inkSaver = inkSaver)
    }

    suspend fun buildIndividualStatementPngFile(userId: String): File = withContext(Dispatchers.IO) {
        val agg = activeAggregateProvider() ?: error("پروژه فعال یافت نشد")
        val r = computeResultProvider() ?: StayarEngine.compute(agg)
        val file = StayarPdfRenderer.generateIndividualStatementPng(app, agg, r, userId)
        repo.recordExportTimestamp()
        file
    }

    suspend fun buildReceiptCardPngFile(payoutId: String, masked: Boolean = false): File = withContext(Dispatchers.IO) {
        val agg = activeAggregateProvider() ?: error("پروژه فعال یافت نشد")
        val r = computeResultProvider() ?: StayarEngine.compute(agg)
        val payout = agg.payouts.find { it.id == payoutId } ?: error("پرداختی مورد نظر یافت نشد")
        val postBal = r.masters.find { it.user.id == payout.userId }?.finalBalance
            ?: r.staff.find { it.user.id == payout.userId }?.debt
            ?: 0L
        val file = StayarPdfRenderer.generateReceiptCardPng(
            context = app,
            agg = agg,
            payout = payout,
            postBalance = postBal,
            masked = masked
        )
        repo.recordExportTimestamp()
        file
    }

    fun recordExportTimestampAsync() {
        scope.launch {
            withContext(Dispatchers.IO) { repo.recordExportTimestamp() }
        }
    }

    // === Backup / Restore / Snapshots / Diff Preview / SAF WorkManager ===

    suspend fun exportFullZipBytes(password: String): Pair<String, ByteArray> = withContext(Dispatchers.IO) {
        val bytes = repo.exportFullZipBytes(password)
        "stayar-backup-full-${jalaliFilenameTag()}.zip" to bytes
    }

    suspend fun exportProjectZipBytes(password: String): Pair<String, ByteArray> = withContext(Dispatchers.IO) {
        val agg = activeAggregateProvider() ?: error("پروژه فعال یافت نشد")
        val bytes = repo.exportProjectZipBytes(agg.project.id, password)
        "stayar-backup-${agg.project.id}-${jalaliFilenameTag()}.zip" to bytes
    }

    suspend fun exportFullJsonBytes(): Pair<String, ByteArray> = withContext(Dispatchers.IO) {
        val text = repo.exportFullJson()
        "stayar-backup-full-${jalaliFilenameTag()}.json" to text.toByteArray(Charsets.UTF_8)
    }

    suspend fun dryRunBackupBytes(
        bytes: ByteArray,
        fileName: String,
        password: String
    ): Result<BackupManager.ParsedBackupResult> = withContext(Dispatchers.IO) {
        runCatching { repo.dryRunBackup(bytes, fileName, password) }
    }

    suspend fun buildBackupDiffPreview(
        incomingProjects: List<ProjectAggregate>,
        mergeMode: Boolean
    ): BackupManager.BackupDiffPreview = withContext(Dispatchers.IO) {
        repo.buildBackupDiffPreview(incomingProjects, mergeMode)
    }

    fun applyBackupRestoreBytes(
        bytes: ByteArray,
        fileName: String,
        password: String,
        restoreMode: String,
        onFinished: (Boolean) -> Unit
    ) {
        scope.launch {
            playTickFeedback(14L)
            onSaveStatus(SaveStatus.SAVING)
            val outcome = runCatching {
                withContext(Dispatchers.IO) {
                    val res = repo.applyBackupRestore(bytes, fileName, password, restoreMode)
                    val snaps = repo.listBackupSnapshots()
                    res to snaps
                }
            }
            outcome.onSuccess { (res, snaps) ->
                onSaveStatus(SaveStatus.SAVED)
                updateSnapshots(snaps)
                switchObservedProject(res.activeProjectId)
                playChimeFeedback()
                showToast(
                    if (restoreMode == "replace_all") {
                        "بازیابی کامل انجام شد (نسخه ایمنی اضطراری نیز ذخیره گردید)"
                    } else {
                        "پروژه از فایل پشتیبان به فهرست پروژه‌ها اضافه شد"
                    },
                    false,
                    null
                )
                onFinished(true)
            }.onFailure { err ->
                onSaveStatus(SaveStatus.FAILED)
                playErrorFeedback()
                showToast(err.message ?: DomainStrings.BAD_BACKUP, true, null)
                onFinished(false)
            }
        }
    }

    fun createImmediateAutoSnapshot() {
        scope.launch {
            playTickFeedback(10L)
            val snaps = runCatching {
                withContext(Dispatchers.IO) {
                    repo.createBackupSnapshot("auto", "پشتیبان فوری دستی")
                    repo.listBackupSnapshots()
                }
            }
            snaps.onSuccess {
                updateSnapshots(it)
                showToast("اسنپ‌شات پشتیبان خودکار ثبت شد", false, null)
            }.onFailure { err ->
                playErrorFeedback()
                showToast(err.message ?: "خطا در ثبت اسنپ‌شات", true, null)
            }
        }
    }

    fun restoreLocalSnapshot(snapshotId: String) {
        scope.launch {
            playTickFeedback(14L)
            val outcome = runCatching {
                withContext(Dispatchers.IO) {
                    val res = repo.restoreSnapshot(snapshotId)
                    val snaps = repo.listBackupSnapshots()
                    res to snaps
                }
            }
            outcome.onSuccess { (res, snaps) ->
                updateSnapshots(snaps)
                switchObservedProject(res.activeProjectId)
                playChimeFeedback()
                showToast("وضعیت برنامه از اسنپ‌شات بازیابی شد", false, null)
            }.onFailure { err ->
                playErrorFeedback()
                showToast(err.message ?: "خطا در بازیابی اسنپ‌شات", true, null)
            }
        }
    }

    fun configureSafAutoBackup(treeUriString: String?, cadence: String) {
        scope.launch {
            playTickFeedback(8L)
            runCatching {
                withContext(Dispatchers.IO) {
                    repo.setSafBackupConfig(treeUriString, cadence)
                    SafAutoBackupManager.schedulePeriodic(app, cadence)
                }
            }.onSuccess {
                val msg = when {
                    treeUriString.isNullOrBlank() -> "پوشه پشتیبان خودکار پاک شد"
                    cadence == "daily" -> "پشتیبان‌گیری خودکار روزانه تنظیم شد"
                    cadence == "weekly" -> "پشتیبان‌گیری خودکار هفتگی تنظیم شد"
                    else -> "مسیر پوشه ذخیره شد (پشتیبان‌گیری خودکار غیرفعال)"
                }
                showToast(msg, false, null)
            }.onFailure { err ->
                playErrorFeedback()
                showToast(err.message ?: "خطا در تنظیم پشتیبان خودکار", true, null)
            }
        }
    }

    fun runSafAutoBackupNow() {
        scope.launch {
            playTickFeedback(12L)
            val outcome = withContext(Dispatchers.IO) {
                val res = SafAutoBackupManager.performBackup(app, repo)
                val snaps = repo.listBackupSnapshots()
                res to snaps
            }
            updateSnapshots(outcome.second)
            outcome.first.onSuccess { fileName ->
                playChimeFeedback()
                showToast("پشتیبان خودکار انجام شد: $fileName", false, null)
            }.onFailure { err ->
                playErrorFeedback()
                showToast(err.message ?: "خطا در پشتیبان خودکار SAF", true, null)
            }
        }
    }
}
