package com.workshop.ledger.data

import android.content.Context
import com.workshop.ledger.domain.DomainConstants
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class BackupSnapshotSummary(
    val id: String,
    val kind: String, // auto | recovery
    val label: String,
    val sha256: String,
    val createdAt: Long,
    val contentSha256: String? = null
)

/**
 * File-based snapshot store in `filesDir/backups/` per Spec Sec 2.3.
 * Keeps up to last 3 `auto` snapshots (deduplicated by SHA-256) plus `recovery` safety copies.
 */
class BackupSnapshotStore(private val filesDir: File) {
    constructor(context: Context) : this(context.applicationContext.filesDir)

    private val backupsDir: File
        get() = File(filesDir, "backups").apply { mkdirs() }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun createSnapshot(
        kind: String,
        label: String,
        stateJson: String,
        contentSha256: String? = null
    ): BackupSnapshotSummary {
        val stateBytes = stateJson.toByteArray(Charsets.UTF_8)
        val sha = sha256Hex(stateBytes)
        val effectiveContentSha = contentSha256 ?: sha
        val cleanKind = if (kind in setOf("auto", "recovery", "lock", "unlock", "manual")) kind else "auto"

        if (cleanKind == "auto") {
            val existingAuto = listSnapshots(limit = 50).filter { it.kind == "auto" }
            val latest = existingAuto.firstOrNull()
            if (latest != null && (latest.contentSha256 ?: latest.sha256) == effectiveContentSha) {
                return latest
            }
        }

        val prefix = when (cleanKind) {
            "recovery" -> "recov"
            "lock" -> "lock"
            "unlock" -> "unlock"
            "manual" -> "man"
            else -> "snap"
        }
        val id = DomainConstants.makeId(prefix)
        val now = System.currentTimeMillis()
        val meta = BackupSnapshotSummary(
            id = id,
            kind = cleanKind,
            label = label,
            sha256 = sha,
            createdAt = now,
            contentSha256 = effectiveContentSha
        )

        val dataFile = File(backupsDir, "$id.data.json")
        val dataTmp = File(backupsDir, "$id.data.json.tmp")
        dataTmp.writeBytes(stateBytes)
        if (!dataTmp.renameTo(dataFile)) {
            dataTmp.copyTo(dataFile, overwrite = true)
            dataTmp.delete()
        }

        val metaFile = File(backupsDir, "$id.meta.json")
        val metaTmp = File(backupsDir, "$id.meta.json.tmp")
        metaTmp.writeText(json.encodeToString(meta), Charsets.UTF_8)
        if (!metaTmp.renameTo(metaFile)) {
            metaTmp.copyTo(metaFile, overwrite = true)
            metaTmp.delete()
        }

        if (cleanKind == "auto") {
            val allAuto = listSnapshots(limit = 50).filter { it.kind == "auto" }
            for (i in 3 until allAuto.size) {
                deleteSnapshotFiles(allAuto[i].id)
            }
        } else {
            val allSafety = listSnapshots(limit = 50).filter { it.kind != "auto" }
            for (i in 8 until allSafety.size) {
                deleteSnapshotFiles(allSafety[i].id)
            }
        }

        return meta
    }

    fun listSnapshots(limit: Int = 10): List<BackupSnapshotSummary> {
        val dir = backupsDir
        val files = dir.listFiles { _, name -> name.endsWith(".meta.json") }.orEmpty()
        return files.mapNotNull { f ->
            runCatching { json.decodeFromString<BackupSnapshotSummary>(f.readText(Charsets.UTF_8)) }.getOrNull()
        }.sortedByDescending { it.createdAt }.take(limit)
    }

    fun readSnapshotPayload(snapshotId: String): String? {
        val safeId = snapshotId.replace(SAFE_ID_REGEX, "")
        val metaFile = File(backupsDir, "$safeId.meta.json")
        val dataFile = File(backupsDir, "$safeId.data.json")
        if (!metaFile.exists() || !dataFile.exists()) {
            return null
        }
        val meta = json.decodeFromString<BackupSnapshotSummary>(metaFile.readText(Charsets.UTF_8))
        val payloadBytes = dataFile.readBytes()
        val actualSha = sha256Hex(payloadBytes)
        if (actualSha != meta.sha256) {
            error("یکپارچگی فایل نسخه پشتیبان آسیب دیده است")
        }
        return String(payloadBytes, Charsets.UTF_8)
    }

    private fun deleteSnapshotFiles(id: String) {
        val safeId = id.replace(SAFE_ID_REGEX, "")
        runCatching { File(backupsDir, "$safeId.meta.json").delete() }
        runCatching { File(backupsDir, "$safeId.data.json").delete() }
    }

    private fun sha256Hex(bytes: ByteArray): String = AttachmentStorage.sha256Hex(bytes)

    companion object {
        private val SAFE_ID_REGEX = Regex("[^A-Za-z0-9_.-]")
    }
}
