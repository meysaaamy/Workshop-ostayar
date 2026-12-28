package com.workshop.ledger.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.workshop.ledger.domain.DomainAttachment
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainStrings
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

/**
 * Disk-backed attachment storage under `filesDir/attachments/<projectId>/` with SHA-256 verification.
 * Enforces max 1600px dimension and <= 400KB JPEG output while recording width & height.
 * Never stores receipt images as SQLite BLOBs.
 */
class AttachmentStorage(private val filesDir: File) {
    constructor(context: Context) : this(context.applicationContext.filesDir)

    private val attachmentsRoot: File
        get() = File(filesDir, "attachments").apply { mkdirs() }

    private data class CompressedImage(
        val bytes: ByteArray,
        val width: Int,
        val height: Int
    )

    fun saveImageFromUri(
        context: Context,
        projectId: String,
        ownerType: String,
        ownerId: String,
        uri: Uri
    ): DomainAttachment {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("خطا در دسترسی به تصویر انتخاب‌شده")
        return saveImageBytes(projectId, ownerType, ownerId, rawBytes)
    }

    fun saveImageBytes(
        projectId: String,
        ownerType: String,
        ownerId: String,
        rawBytes: ByteArray
    ): DomainAttachment {
        val compressed = compressImageIfDecodable(rawBytes)
        val attId = DomainConstants.makeId("att")
        val relPath = "attachments/$projectId/$attId.jpg"
        val destFile = resolveSafeFile(relPath)
        destFile.parentFile?.mkdirs()
        destFile.writeBytes(compressed.bytes)

        return DomainAttachment(
            id = attId,
            projectId = projectId,
            ownerType = ownerType,
            ownerId = ownerId,
            relativePath = relPath,
            sha256 = sha256Hex(compressed.bytes),
            mime = "image/jpeg",
            size = compressed.bytes.size.toLong(),
            createdAt = System.currentTimeMillis(),
            width = compressed.width,
            height = compressed.height
        )
    }

    fun readBytes(relativePath: String): ByteArray? {
        val file = runCatching { resolveSafeFile(relativePath) }.getOrNull() ?: return null
        if (!file.exists() || !file.isFile) return null
        return file.readBytes()
    }

    fun deleteFile(relativePath: String) {
        runCatching { resolveSafeFile(relativePath).delete() }
    }

    fun deleteProjectDir(projectId: String) {
        val dir = runCatching { resolveSafeFile("attachments/$projectId") }.getOrNull() ?: return
        runCatching { dir.deleteRecursively() }
    }

    fun deleteAllAttachments() {
        runCatching { attachmentsRoot.deleteRecursively() }
        attachmentsRoot.mkdirs()
    }

    fun totalDiskBytes(): Long {
        val root = attachmentsRoot
        if (!root.exists()) return 0L
        return root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun listOrphanBlobFiles(referencedRelativePaths: Set<String>): List<File> {
        val root = attachmentsRoot
        if (!root.exists()) return emptyList()
        val normalizedRefs = referencedRelativePaths
            .map { it.removePrefix("/").replace('\\', '/') }
            .toSet()
        val baseCanonical = filesDir.canonicalFile.path.trimEnd(File.separatorChar) + File.separator
        return root.walkTopDown()
            .filter { it.isFile }
            .filter { file ->
                val rel = file.canonicalFile.path
                    .removePrefix(baseCanonical)
                    .replace('\\', '/')
                rel !in normalizedRefs
            }
            .toList()
    }

    fun deleteOrphanBlobs(referencedRelativePaths: Set<String>): Int {
        var deleted = 0
        for (file in listOrphanBlobFiles(referencedRelativePaths)) {
            if (runCatching { file.delete() }.getOrDefault(false)) {
                deleted++
            }
        }
        return deleted
    }

    fun restoreFromZip(
        attachmentBytesByZipPath: Map<String, ByteArray>,
        expectedAttachments: List<DomainAttachment>
    ) {
        val expectedByRel = expectedAttachments.associateBy {
            "attachments/${it.relativePath.removePrefix("attachments/")}"
        }
        for ((zipPath, data) in attachmentBytesByZipPath) {
            val normalizedZipPath = zipPath.removePrefix("/").replace('\\', '/')
            if (!normalizedZipPath.startsWith("attachments/")) continue
            val expected = expectedByRel[normalizedZipPath]
            if (expected != null && expected.sha256.isNotBlank()) {
                val actualSha = sha256Hex(data)
                if (actualSha != expected.sha256) {
                    throw IllegalArgumentException(
                        "خطای یکپارچگی SHA-256 در پیوست «$normalizedZipPath»"
                    )
                }
            }
            val dest = resolveSafeFile(normalizedZipPath)
            dest.parentFile?.mkdirs()
            dest.writeBytes(data)
        }
    }

    fun copyForMergedProject(
        attachmentBytesByZipPath: Map<String, ByteArray>,
        originalAttachments: List<DomainAttachment>,
        newProjectId: String
    ): List<DomainAttachment> {
        val remapped = ArrayList<DomainAttachment>()
        for (att in originalAttachments) {
            val zipRel = "attachments/${att.relativePath.removePrefix("attachments/")}"
            val bytes = attachmentBytesByZipPath[zipRel] ?: readBytes(att.relativePath) ?: continue
            val newId = DomainConstants.makeId("att")
            val newRel = "attachments/$newProjectId/$newId.jpg"
            val dest = resolveSafeFile(newRel)
            dest.parentFile?.mkdirs()
            dest.writeBytes(bytes)
            remapped.add(
                att.copy(
                    id = newId,
                    projectId = newProjectId,
                    relativePath = newRel,
                    sha256 = sha256Hex(bytes),
                    size = bytes.size.toLong()
                )
            )
        }
        return remapped
    }

    private fun resolveSafeFile(relativePath: String): File {
        val clean = relativePath.removePrefix("/").replace('\\', '/')
        val rootCanonical = attachmentsRoot.canonicalFile
        val target = File(filesDir, clean).canonicalFile
        val rootPathWithSep = rootCanonical.path + File.separator
        require(target.path.startsWith(rootPathWithSep) || target == rootCanonical) {
            "مسیر فایل پیوست نامعتبر است"
        }
        return target
    }

    private fun compressImageIfDecodable(rawBytes: ByteArray): CompressedImage {
        val decoded = runCatching { BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) }.getOrNull()
            ?: error("تصویر قابل خواندن نیست")
        val w = decoded.width
        val h = decoded.height
        val scaled = if (w > MAX_DIM || h > MAX_DIM) {
            val (tw, th) = if (w >= h) {
                MAX_DIM to ((h.toLong() * MAX_DIM) / w.coerceAtLeast(1)).toInt().coerceAtLeast(1)
            } else {
                ((w.toLong() * MAX_DIM) / h.coerceAtLeast(1)).toInt().coerceAtLeast(1) to MAX_DIM
            }
            Bitmap.createScaledBitmap(decoded, tw, th, true)
        } else {
            decoded
        }
        val outW = scaled.width
        val outH = scaled.height
        var finalBytes: ByteArray? = null
        try {
            val qualities = intArrayOf(85, 74, 62, 50, 38)
            for (q in qualities) {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, q, out)
                val candidate = out.toByteArray()
                finalBytes = candidate
                if (candidate.size <= MAX_BYTES) break
            }
            val result = finalBytes ?: ByteArray(0)
            if (result.size > MAX_BYTES) {
                error(DomainStrings.IMG_TOO_BIG)
            }
            return CompressedImage(bytes = result, width = outW, height = outH)
        } finally {
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
        }
    }

    companion object {
        const val MAX_DIM = 1600
        const val MAX_BYTES = 400 * 1024

        private val HEX_CHARS = "0123456789abcdef".toCharArray()

        internal fun bytesToHex(bytes: ByteArray): String {
            val out = CharArray(bytes.size * 2)
            for (i in bytes.indices) {
                val v = bytes[i].toInt() and 0xFF
                out[i * 2] = HEX_CHARS[v ushr 4]
                out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
            }
            return String(out)
        }

        fun sha256Hex(bytes: ByteArray): String =
            bytesToHex(MessageDigest.getInstance("SHA-256").digest(bytes))
    }
}
