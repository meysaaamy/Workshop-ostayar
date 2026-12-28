package com.workshop.ledger.data

import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.StayarEngine
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupManager {
    const val APP_VERSION_NAME = "3.0.0"
    const val APP_VERSION_CODE = 3
    const val SCHEMA_VERSION = 2

    private const val KDF_NAME = "PBKDF2-HMAC-SHA256-100000"
    private const val CIPHER_NAME = "AES-256-GCM"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    private val WHITESPACE_REGEX = Regex("\\s+")

    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Serializable
    data class EncryptedPayload(
        val saltHex: String,
        val ivHex: String,
        val tagHex: String,
        val ciphertextBase64: String
    )

    @Serializable
    data class BackupEnvelope(
        val format: Int = 2,
        val schemaVersion: Int = SCHEMA_VERSION,
        val createdAt: Long,
        val projects: List<ProjectAggregate>
    )

    @Serializable
    data class ManifestFileEntry(
        val path: String,
        val sha256: String
    )

    @Serializable
    data class BackupManifest(
        val format: Int = 2,
        val schemaVersion: Int = SCHEMA_VERSION,
        val appVersionName: String = APP_VERSION_NAME,
        val appVersionCode: Int = APP_VERSION_CODE,
        val createdAt: Long,
        val encrypted: Boolean,
        val kdf: String?,
        val cipher: String?,
        val projectIds: List<String>,
        val files: List<ManifestFileEntry>
    )

    data class DryRunProjectSummary(
        val id: String,
        val name: String,
        val usersCount: Int,
        val attendanceCount: Int,
        val txCount: Int,
        val periodsCount: Int = 0,
        val lockedPeriodsCount: Int = 0
    )

    data class BackupDiffPreview(
        val currentProjectCount: Int,
        val incomingProjectCount: Int,
        val currentTotalRecords: Int,
        val incomingTotalRecords: Int,
        val protectedLockedPeriodsCount: Int,
        val conflicts: List<String>
    )

    data class ParsedBackupResult(
        val format: Int,
        val schemaVersion: Int,
        val sha256Verified: Boolean,
        val encrypted: Boolean,
        val valid: Boolean,
        val errors: List<String>,
        val projects: List<ProjectAggregate>,
        val summary: List<DryRunProjectSummary>,
        val attachmentBytesByZipPath: Map<String, ByteArray>
    )

    private fun ByteArray.toHex(): String = AttachmentStorage.bytesToHex(this)

    private fun String.hexToBytes(): ByteArray {
        val clean = trim()
        require(clean.length % 2 == 0) { "طول رشته هگز نامعتبر است" }
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    fun encryptAes256Gcm(plaintext: String, password: String): EncryptedPayload {
        val rng = SecureRandom()
        val salt = ByteArray(16).also { rng.nextBytes(it) }
        val iv = ByteArray(12).also { rng.nextBytes(it) }
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        val secretKey = SecretKeySpec(keyBytes, "AES")

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val outWithTag = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val tagLen = GCM_TAG_BITS / 8
        val ciphertext = outWithTag.copyOfRange(0, outWithTag.size - tagLen)
        val tag = outWithTag.copyOfRange(outWithTag.size - tagLen, outWithTag.size)

        return EncryptedPayload(
            saltHex = salt.toHex(),
            ivHex = iv.toHex(),
            tagHex = tag.toHex(),
            ciphertextBase64 = Base64.getEncoder().encodeToString(ciphertext)
        )
    }

    fun decryptAes256Gcm(enc: EncryptedPayload, password: String): String {
        val salt = enc.saltHex.hexToBytes()
        val iv = enc.ivHex.hexToBytes()
        val tag = enc.tagHex.hexToBytes()
        val ciphertext = Base64.getDecoder().decode(enc.ciphertextBase64.replace(WHITESPACE_REGEX, ""))

        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        val secretKey = SecretKeySpec(keyBytes, "AES")

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val combined = ByteArray(ciphertext.size + tag.size)
        System.arraycopy(ciphertext, 0, combined, 0, ciphertext.size)
        System.arraycopy(tag, 0, combined, ciphertext.size, tag.size)
        val plain = cipher.doFinal(combined)
        return String(plain, Charsets.UTF_8)
    }

    fun buildJsonBackup(
        projects: List<ProjectAggregate>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val envelope = BackupEnvelope(
            format = 2,
            schemaVersion = SCHEMA_VERSION,
            createdAt = nowMillis,
            projects = projects
        )
        return json.encodeToString(envelope)
    }

    /** Serializes projects once and derives both the timestamped JSON envelope and the timestamp-free SHA-256. */
    fun buildJsonBackupAndContentSha(
        projects: List<ProjectAggregate>,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<String, String> {
        val projectsJson = json.encodeToString(projects)
        val stateJson = """{"format":2,"schemaVersion":$SCHEMA_VERSION,"createdAt":$nowMillis,"projects":$projectsJson}"""
        val md = java.security.MessageDigest.getInstance("SHA-256")
        md.update("""{"format":2,"schemaVersion":$SCHEMA_VERSION,"createdAt":0,"projects":""".toByteArray(Charsets.UTF_8))
        md.update(projectsJson.toByteArray(Charsets.UTF_8))
        md.update('}'.code.toByte())
        return stateJson to AttachmentStorage.bytesToHex(md.digest())
    }

    fun buildZipBackupBytes(
        projects: List<ProjectAggregate>,
        attachmentStorage: AttachmentStorage?,
        password: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): ByteArray {
        val dataPayload = buildJsonBackup(projects, nowMillis)
        val baos = ByteArrayOutputStream()
        val manifestFiles = ArrayList<ManifestFileEntry>()
        val writtenZipPaths = HashSet<String>()

        ZipOutputStream(baos).use { zos ->
            if (password.isNotEmpty()) {
                val enc = encryptAes256Gcm(dataPayload, password)
                val encBytes = json.encodeToString(enc).toByteArray(Charsets.UTF_8)
                zos.putNextEntry(ZipEntry("data.json.enc"))
                zos.write(encBytes)
                zos.closeEntry()
                manifestFiles.add(ManifestFileEntry("data.json.enc", AttachmentStorage.sha256Hex(encBytes)))
            } else {
                val dataBytes = dataPayload.toByteArray(Charsets.UTF_8)
                zos.putNextEntry(ZipEntry("data.json"))
                zos.write(dataBytes)
                zos.closeEntry()
                manifestFiles.add(ManifestFileEntry("data.json", AttachmentStorage.sha256Hex(dataBytes)))
            }

            if (attachmentStorage != null) {
                for (agg in projects) {
                    for (att in agg.attachments) {
                        val bytes = attachmentStorage.readBytes(att.relativePath) ?: continue
                        val zipRel = "attachments/${att.relativePath.removePrefix("attachments/")}"
                        if (!writtenZipPaths.add(zipRel)) continue
                        zos.putNextEntry(ZipEntry(zipRel))
                        zos.write(bytes)
                        zos.closeEntry()
                        manifestFiles.add(ManifestFileEntry(zipRel, AttachmentStorage.sha256Hex(bytes)))
                    }
                }
            }

            val manifest = BackupManifest(
                format = 2,
                schemaVersion = SCHEMA_VERSION,
                appVersionName = APP_VERSION_NAME,
                appVersionCode = APP_VERSION_CODE,
                createdAt = nowMillis,
                encrypted = password.isNotEmpty(),
                kdf = if (password.isNotEmpty()) KDF_NAME else null,
                cipher = if (password.isNotEmpty()) CIPHER_NAME else null,
                projectIds = projects.map { it.project.id },
                files = manifestFiles
            )
            val manifestBytes = json.encodeToString(manifest).toByteArray(Charsets.UTF_8)
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(manifestBytes)
            zos.closeEntry()
        }

        return baos.toByteArray()
    }

    fun parseAndValidateBackupBytes(
        bytes: ByteArray,
        fileName: String,
        password: String = ""
    ): ParsedBackupResult {
        val lowerName = fileName.lowercase()
        val isZip = lowerName.endsWith(".zip") ||
            lowerName.endsWith(".stayar") ||
            (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte())

        if (!isZip) {
            val rawText = String(bytes, Charsets.UTF_8)
            val rootObj = runCatching { Json.parseToJsonElement(rawText) as? JsonObject }.getOrNull()
            val schemaVer = rootObj?.get("schemaVersion")?.jsonPrimitive?.intOrNull ?: 1
            if (schemaVer > SCHEMA_VERSION) {
                throw IllegalArgumentException(
                    "نسخه ساختار فایل پشتیبان (${ExactMath.toFaDigits(schemaVer)}) جدیدتر از نسخه برنامه فعلی (${ExactMath.toFaDigits(SCHEMA_VERSION)}) است؛ ابتدا برنامه را به‌روزرسانی کنید."
                )
            }
            val valRes = StayarEngine.normalizeAndValidateBackupPayload(rawText)
            return ParsedBackupResult(
                format = rootObj?.get("format")?.jsonPrimitive?.intOrNull ?: 1,
                schemaVersion = schemaVer,
                sha256Verified = true,
                encrypted = false,
                valid = valRes.valid,
                errors = valRes.errors,
                projects = valRes.projects,
                summary = summarize(valRes.projects),
                attachmentBytesByZipPath = emptyMap()
            )
        }

        val entries = HashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name.removePrefix("/")] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val manifestBytes = entries["manifest.json"]
            ?: throw IllegalArgumentException("فایل manifest.json در آرشیو پشتیبان یافت نشد.")
        val manifestObj = runCatching {
            Json.parseToJsonElement(String(manifestBytes, Charsets.UTF_8)).jsonObject
        }.getOrElse {
            throw IllegalArgumentException("ساختار manifest.json نامعتبر است.")
        }

        val schemaVer = manifestObj["schemaVersion"]?.jsonPrimitive?.intOrNull ?: 2
        if (schemaVer > SCHEMA_VERSION) {
            throw IllegalArgumentException(
                "نسخه ساختار فایل پشتیبان (${ExactMath.toFaDigits(schemaVer)}) جدیدتر از نسخه برنامه فعلی (${ExactMath.toFaDigits(SCHEMA_VERSION)}) است؛ بازیابی مجاز نیست."
            )
        }

        val manifestFiles = manifestObj["files"] as? JsonArray ?: JsonArray(emptyList())
        for (el in manifestFiles) {
            val fObj = el.jsonObject
            val fPath = fObj["path"]?.jsonPrimitive?.content ?: continue
            val expectedSha = fObj["sha256"]?.jsonPrimitive?.content ?: ""
            val content = entries[fPath]
                ?: throw IllegalArgumentException("فایل «$fPath» در آرشیو مفقود است.")
            val actualSha = AttachmentStorage.sha256Hex(content)
            if (actualSha != expectedSha) {
                throw IllegalArgumentException(
                    "خطای یکپارچگی SHA-256 در فایل «$fPath»؛ فایل پشتیبان دستکاری یا ناقص شده است."
                )
            }
        }

        val isEncrypted = manifestObj["encrypted"]?.jsonPrimitive?.booleanOrNull == true ||
            manifestObj["encrypted"]?.jsonPrimitive?.content == "true"

        val dataJsonText = if (isEncrypted) {
            if (password.isBlank()) {
                throw IllegalArgumentException(
                    "این فایل پشتیبان با رمز AES-256 محافظت شده است؛ لطفاً رمز عبور را وارد کنید."
                )
            }
            val encBytes = entries["data.json.enc"]
                ?: throw IllegalArgumentException("فایل رمزنگاری‌شده data.json.enc یافت نشد.")
            try {
                val encPayload = json.decodeFromString<EncryptedPayload>(String(encBytes, Charsets.UTF_8))
                decryptAes256Gcm(encPayload, password)
            } catch (_: Exception) {
                throw IllegalArgumentException("رمز عبور پشتیبان نادرست است یا رمزگشایی ناموفق بود.")
            }
        } else {
            val dataBytes = entries["data.json"]
                ?: throw IllegalArgumentException("فایل data.json در آرشیو یافت نشد.")
            String(dataBytes, Charsets.UTF_8)
        }

        val valRes = StayarEngine.normalizeAndValidateBackupPayload(dataJsonText)
        val attEntries = entries.filterKeys { it.startsWith("attachments/") }

        // Verify DomainAttachment SHA-256 against ZIP payload bytes when present
        for (agg in valRes.projects) {
            for (att in agg.attachments) {
                val zipRel = "attachments/${att.relativePath.removePrefix("attachments/")}"
                val bytesInZip = attEntries[zipRel]
                if (bytesInZip != null && att.sha256.isNotBlank()) {
                    val actual = AttachmentStorage.sha256Hex(bytesInZip)
                    if (actual != att.sha256) {
                        throw IllegalArgumentException(
                            "خطای یکپارچگی SHA-256 در پیوست «$zipRel»."
                        )
                    }
                }
            }
        }

        return ParsedBackupResult(
            format = manifestObj["format"]?.jsonPrimitive?.intOrNull ?: 2,
            schemaVersion = schemaVer,
            sha256Verified = true,
            encrypted = isEncrypted,
            valid = valRes.valid,
            errors = valRes.errors,
            projects = valRes.projects,
            summary = summarize(valRes.projects),
            attachmentBytesByZipPath = attEntries
        )
    }

    private fun summarize(projects: List<ProjectAggregate>): List<DryRunProjectSummary> =
        projects.map { p ->
            DryRunProjectSummary(
                id = p.project.id,
                name = p.project.name,
                usersCount = p.users.size,
                attendanceCount = p.attendance.size,
                txCount = p.expenses.size + p.receipts.size + p.payouts.size + p.transfers.size + p.adjustments.size,
                periodsCount = p.periods.size,
                lockedPeriodsCount = p.periods.count { it.status == "locked" }
            )
        }

    fun buildDiffPreview(
        currentProjects: List<ProjectAggregate>,
        incomingProjects: List<ProjectAggregate>,
        mergeMode: Boolean
    ): BackupDiffPreview {
        fun recordCount(list: List<ProjectAggregate>): Int = list.sumOf { p ->
            p.users.size + p.wages.size + p.attendance.size + p.expenses.size +
                p.receipts.size + p.payouts.size + p.transfers.size + p.adjustments.size + p.periods.size
        }

        val conflicts = ArrayList<String>()
        var protectedLockedPeriodsCount = 0
        val currentById = currentProjects.associateBy { it.project.id }

        for (cur in currentProjects) {
            val lockedCount = cur.periods.count { it.status == "locked" } + if (cur.project.locked) 1 else 0
            protectedLockedPeriodsCount += lockedCount
            if (mergeMode) {
                val inc = currentById[cur.project.id]?.let { incomingProjects.find { p -> p.project.id == cur.project.id } }
                if (inc != null && lockedCount > 0) {
                    conflicts.add("پروژه «${cur.project.name}» دارای دوره قفل‌شده است؛ با شناسه جدید ادغام می‌شود تا دوره‌های قفل حفظ شوند.")
                }
            }
        }
        if (!mergeMode && protectedLockedPeriodsCount > 0) {
            conflicts.add("توجه: در حالت جایگزینی کامل، یک نسخه ایمنی اضطراری پیش از جایگزینی ساخته می‌شود.")
        }

        return BackupDiffPreview(
            currentProjectCount = currentProjects.size,
            incomingProjectCount = incomingProjects.size,
            currentTotalRecords = recordCount(currentProjects),
            incomingTotalRecords = recordCount(incomingProjects),
            protectedLockedPeriodsCount = protectedLockedPeriodsCount,
            conflicts = conflicts
        )
    }
}
