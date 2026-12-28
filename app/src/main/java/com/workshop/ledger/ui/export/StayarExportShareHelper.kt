package com.workshop.ledger.ui.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File

/**
 * FileProvider sharing, PDF viewer intent, and SAF URI I/O helper.
 * Uses `cacheDir/exports/` declared in `res/xml/file_paths.xml` (`exports_cache`).
 */
object StayarExportShareHelper {

    fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun writeCacheFile(context: Context, fileName: String, bytes: ByteArray): File {
        val safeName = fileName.replace(Regex("[^A-Za-z0-9_.\\-]"), "_")
        val target = File(exportsDir(context), safeName)
        target.writeBytes(bytes)
        return target
    }

    fun getShareUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String
    ) {
        val uri = getShareUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            clipData = ClipData.newUri(context.contentResolver, file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun openPdfOrShare(context: Context, pdfFile: File) {
        val uri = getShareUri(context, pdfFile)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            clipData = ClipData.newUri(context.contentResolver, pdfFile.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val canOpen = runCatching {
            context.packageManager.queryIntentActivities(viewIntent, 0).isNotEmpty()
        }.getOrDefault(false)

        if (canOpen) {
            runCatching { context.startActivity(viewIntent) }
                .onFailure { shareFile(context, pdfFile, "application/pdf", "مشاهده یا ارسال فایل PDF") }
        } else {
            shareFile(context, pdfFile, "application/pdf", "مشاهده یا ارسال فایل PDF")
        }
    }

    fun sharePlainText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, title)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray) {
        context.contentResolver.openOutputStream(uri)?.use { os ->
            os.write(bytes)
            os.flush()
        } ?: error("خطا در نوشتن فایل در مسیر انتخاب‌شده")
    }

    fun readBytesWithName(context: Context, uri: Uri): Pair<String, ByteArray> {
        var displayName = "backup.zip"
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        displayName = c.getString(idx)?.takeIf { it.isNotBlank() } ?: displayName
                    }
                }
            }
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("امکان خواندن فایل انتخاب‌شده وجود ندارد")
        return displayName to bytes
    }
}
