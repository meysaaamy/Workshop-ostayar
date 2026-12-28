package com.workshop.ledger.data

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.workshop.ledger.domain.JalaliCalendar
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager + SAF DocumentTree Auto-Backup Manager.
 * Writes timestamped format=2 ZIP backups to the user-selected SAF folder,
 * rotates to keep at most MAX_SAF_FILES, and also updates local deduplicated snapshots.
 * Zero broad storage permissions; zero financial Logcat output.
 */
class StayarAutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val outcome = SafAutoBackupManager.performBackup(applicationContext)
        return if (outcome.isSuccess) Result.success() else Result.retry()
    }
}

object SafAutoBackupManager {
    private const val UNIQUE_WORK_NAME = "stayar_saf_autobackup"
    private const val FILE_PREFIX = "stayar-autobackup-"
    private const val MAX_SAF_FILES = 5

    fun schedulePeriodic(context: Context, cadence: String) {
        val wm = WorkManager.getInstance(context.applicationContext)
        when (cadence) {
            "daily" -> {
                val req = PeriodicWorkRequestBuilder<StayarAutoBackupWorker>(1, TimeUnit.DAYS)
                    .setInitialDelay(1, TimeUnit.DAYS)
                    .build()
                wm.enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
            }
            "weekly" -> {
                val req = PeriodicWorkRequestBuilder<StayarAutoBackupWorker>(7, TimeUnit.DAYS)
                    .setInitialDelay(7, TimeUnit.DAYS)
                    .build()
                wm.enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
            }
            else -> {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }
    }

    suspend fun performBackup(context: Context, repoOverride: StayarRepository? = null): kotlin.Result<String> {
        val appCtx = context.applicationContext
        val repo = repoOverride ?: StayarRepository(appCtx)
        val now = System.currentTimeMillis()
        return runCatching {
            repo.ensureBootstrapped()
            val prefs = repo.getAppPrefs()
            repo.createBackupSnapshot("auto", "پشتیبان خودکار دوره‌ای")

            val treeUriStr = prefs.safAutoBackupTreeUri
            if (treeUriStr.isNullOrBlank()) {
                repo.recordSafBackupResult(now, null)
                return@runCatching "اسنپ‌شات محلی ثبت شد"
            }

            val uri = Uri.parse(treeUriStr)
            val treeDir = DocumentFile.fromTreeUri(appCtx, uri)
                ?: error("دسترسی به پوشه انتخاب‌شده برقرار نیست")
            if (!treeDir.canWrite()) {
                error("پوشه انتخاب‌شده امکان نوشتن ندارد؛ مجدداً پوشه را انتخاب کنید")
            }

            val zipBytes = repo.exportFullZipBytes("")
            val jalaliTag = JalaliCalendar.gregIsoToJalaliLatin(JalaliCalendar.todayGregIso())
                .replace("/", "-")
            val fileName = "${FILE_PREFIX}${jalaliTag}-${now}.zip"
            val outDoc = treeDir.createFile("application/zip", fileName)
                ?: error("ساخت فایل پشتیبان در پوشه انتخابی ناموفق بود")

            appCtx.contentResolver.openOutputStream(outDoc.uri)?.use { os ->
                os.write(zipBytes)
                os.flush()
            } ?: error("خطا در نوشتن فایل داخل پوشه SAF")

            pruneOldSafBackups(treeDir)
            repo.recordSafBackupResult(now, null)
            fileName
        }.onFailure { err ->
            runCatching {
                repo.recordSafBackupResult(now, err.message ?: "خطای پشتیبان خودکار")
            }
        }
    }

    private fun pruneOldSafBackups(treeDir: DocumentFile) {
        val backups = treeDir.listFiles()
            .filter { file ->
                val n = file.name.orEmpty()
                file.isFile && n.startsWith(FILE_PREFIX) && n.endsWith(".zip")
            }
            .sortedByDescending { it.lastModified() }

        for (i in MAX_SAF_FILES until backups.size) {
            runCatching { backups[i].delete() }
        }
    }
}
