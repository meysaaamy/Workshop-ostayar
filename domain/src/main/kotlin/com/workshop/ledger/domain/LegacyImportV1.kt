package com.workshop.ledger.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import java.math.BigInteger

/**
 * Isolated Stayar v1 Legacy Backup Adapter (§7 LegacyImportV1).
 * Imports `{ format: 'stayar-legacy', version: 1, ... }` into a NEW ProjectAggregate,
 * converting Jalali dates, attendance hours -> halfHours via ExactMath.roundJs, and
 * listing rejected rows explicitly by table + row number without silently dropping errors.
 * ZERO IEEE-754 Float/Double anywhere.
 */
object LegacyImportV1 {

    data class RejectedRow(
        val table: String,
        val row: Int,
        val reason: String
    )

    data class ImportReport(
        val created: Int,
        val skipped: Int,
        val rejected: List<RejectedRow>
    )

    data class LegacyImportResult(
        val aggregate: ProjectAggregate?,
        val report: ImportReport
    )

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun JsonObject.str(key: String): String? {
        val el = this[key] as? JsonPrimitive ?: return null
        if (el is JsonNull) return null
        return el.content
    }

    private fun JsonObject.boolOr(key: String, default: Boolean): Boolean {
        val el = this[key] as? JsonPrimitive ?: return default
        el.booleanOrNull?.let { return it }
        return when (el.content.trim().lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> default
        }
    }

    private fun parseLegacyDate(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val t = ExactMath.toEnDigits(raw.trim())
        if (JalaliCalendar.isValidGregIso(t)) return t
        return JalaliCalendar.parseJalaliText(t)
    }

    private fun parseLegacyHoursHalf(el: JsonElement?): Pair<String, Int>? {
        val prim = el as? JsonPrimitive ?: return null
        if (prim is JsonNull) return null
        val norm = ExactMath.toEnDigits(prim.content.trim()).replace('٫', '.')
        val q = Rational.fromDecimalStringStrict(norm) ?: return null
        val hhBi = q.mulInt(2L).roundJs()
        if (hhBi < ExactMath.B0 || hhBi > BigInteger.valueOf(DomainConstants.MAX_HALF_HOURS.toLong())) return null
        val hh = hhBi.toInt()
        return if (hh == 0) "ABSENT" to 0 else "HOURS" to hh
    }

    fun importLegacy(
        rawJson: String,
        newProjectId: String = DomainConstants.makeId("prj"),
        nowMillis: Long = 1_700_000_000_000L
    ): LegacyImportResult {
        val rejected = ArrayList<RejectedRow>()
        val root = try {
            jsonParser.parseToJsonElement(rawJson).jsonObject
        } catch (e: Exception) {
            return LegacyImportResult(
                null,
                ImportReport(0, 0, listOf(RejectedRow("root", 1, DomainStrings.BAD_BACKUP)))
            )
        }

        val format = root.str("format")
        val version = (root["version"] as? JsonPrimitive)?.intOrNull
        if (format != "stayar-legacy" || version != 1) {
            // Also support legacy single-project payloads wrapped in "projects"
            if (root["projects"] !is JsonArray) {
                return LegacyImportResult(
                    null,
                    ImportReport(0, 0, listOf(RejectedRow("root", 1, DomainStrings.BAD_BACKUP)))
                )
            }
        }

        val usedIds = HashSet<String>()
        var seqCounter = 1L
        fun claimId(rawId: String?, prefix: String): String {
            val clean = rawId?.trim().orEmpty()
            return if (DomainConstants.isValidEntityId(clean) && usedIds.add(clean)) {
                clean
            } else {
                var gen: String
                do {
                    gen = "${prefix}_${seqCounter++}"
                } while (!usedIds.add(gen))
                gen
            }
        }

        val projObj = (root["project"] as? JsonObject)
            ?: (root["projects"] as? JsonArray)?.firstOrNull()?.let { it as? JsonObject }

        val projTitle = (projObj?.str("title") ?: projObj?.str("name") ?: "پروژه واردشده").trim().take(80)
        val otFactor = projObj?.str("overtimeFactor")?.takeIf { Rational.fromDecimalStringStrict(it) != null } ?: "1"
        val apFactor = projObj?.str("absentPenalty")?.takeIf { Rational.fromDecimalStringStrict(it) != null } ?: "0.5"

        val project = DomainProject(
            id = newProjectId,
            name = projTitle.ifBlank { "پروژه واردشده" },
            createdAt = nowMillis,
            overtimeFactor = otFactor,
            absentPenalty = apFactor,
            profitBasis = if (projObj?.str("profitBasis") == "commitment") "commitment" else "cash"
        )

        var created = 0
        var skipped = 0

        val users = ArrayList<DomainUser>()
        val userArr = (root["users"] as? JsonArray) ?: (projObj?.get("users") as? JsonArray)
        userArr?.forEachIndexed { idx, el ->
            val obj = el as? JsonObject ?: run {
                rejected.add(RejectedRow("users", idx + 1, DomainStrings.V_REQUIRED))
                return@forEachIndexed
            }
            val name = obj.str("name")?.trim().orEmpty()
            if (name.isEmpty()) {
                rejected.add(RejectedRow("users", idx + 1, DomainStrings.V_REQUIRED))
                return@forEachIndexed
            }
            val uid = claimId(obj.str("id"), "usr")
            val type = obj.str("type").let { if (it in listOf("master", "apprentice", "custom")) it!! else "apprentice" }
            val wf = obj.str("workFactor")?.takeIf { Rational.fromDecimalStringStrict(it) != null } ?: "1"
            users.add(
                DomainUser(
                    projectId = newProjectId,
                    id = uid,
                    name = name.take(60),
                    role = obj.str("role").orEmpty(),
                    type = type,
                    workFactor = wf,
                    active = obj.boolOr("active", true),
                    main = obj.boolOr("main", false),
                    createdAt = nowMillis + idx,
                    seq = (idx + 1).toLong()
                )
            )
            created++
        }

        val categories = DomainConstants.DEFAULT_CATEGORIES.mapIndexed { idx, cName ->
            DomainCategory(projectId = newProjectId, id = "${newProjectId}_cat_${idx + 1}", name = cName, sortOrder = idx)
        }.toMutableList()

        val wages = ArrayList<DomainWage>()
        val wagesArr = (root["wages"] as? JsonArray) ?: (projObj?.get("wages") as? JsonArray)
        wagesArr?.forEachIndexed { idx, el ->
            val obj = el as? JsonObject ?: run {
                rejected.add(RejectedRow("wages", idx + 1, DomainStrings.V_REQUIRED))
                return@forEachIndexed
            }
            val effDate = parseLegacyDate(obj.str("effectiveDate") ?: obj.str("date"))
            if (effDate == null) {
                rejected.add(RejectedRow("wages", idx + 1, DomainStrings.V_BAD_DATE))
                return@forEachIndexed
            }
            val rateParsed = ExactMath.parseMoneyV2(obj.str("rate") ?: obj.str("amount") ?: "", mode = "strict")
            if (!rateParsed.valid) {
                rejected.add(RejectedRow("wages", idx + 1, DomainStrings.V_WAGE_RATE_RANGE))
                return@forEachIndexed
            }
            val voidedAt = if (!obj.boolOr("active", true)) nowMillis else null
            wages.add(
                DomainWage(
                    projectId = newProjectId,
                    id = claimId(obj.str("id"), "wg"),
                    userId = obj.str("userId").orEmpty(),
                    rate = rateParsed.amount,
                    effectiveDate = effDate,
                    seq = (idx + 1).toLong(),
                    voidedAt = voidedAt
                )
            )
            created++
        }

        val attendance = ArrayList<DomainAttendance>()
        val attArr = (root["attendance"] as? JsonArray) ?: (projObj?.get("attendance") as? JsonArray)
        attArr?.forEachIndexed { idx, el ->
            val obj = el as? JsonObject ?: run {
                rejected.add(RejectedRow("attendance", idx + 1, DomainStrings.V_REQUIRED))
                return@forEachIndexed
            }
            val dateIso = parseLegacyDate(obj.str("date"))
            if (dateIso == null) {
                rejected.add(RejectedRow("attendance", idx + 1, DomainStrings.V_BAD_DATE))
                return@forEachIndexed
            }
            val uid = obj.str("userId").orEmpty()
            if (uid.isBlank()) {
                rejected.add(RejectedRow("attendance", idx + 1, DomainStrings.V_REQUIRED))
                return@forEachIndexed
            }
            val kindRaw = obj.str("kind")
            val parsedPair: Pair<String, Int>? = when (kindRaw) {
                "FULL" -> "FULL" to DomainConstants.DEFAULT_BASE_HALF_HOURS
                "HALF" -> "HALF" to (DomainConstants.DEFAULT_BASE_HALF_HOURS / 2)
                "ABSENT" -> "ABSENT" to 0
                else -> parseLegacyHoursHalf(obj["hours"] ?: obj["halfHours"])
            }
            if (parsedPair == null) {
                rejected.add(RejectedRow("attendance", idx + 1, DomainStrings.V_ATT_HOURS_RANGE))
                return@forEachIndexed
            }
            val voidedAt = if (!obj.boolOr("active", true)) nowMillis else null
            attendance.add(
                DomainAttendance(
                    projectId = newProjectId,
                    date = dateIso,
                    userId = uid,
                    kind = parsedPair.first,
                    halfHours = parsedPair.second,
                    id = claimId(obj.str("id"), "att"),
                    note = obj.str("note"),
                    seq = (idx + 1).toLong(),
                    voidedAt = voidedAt
                )
            )
            created++
        }

        val expenses = ArrayList<DomainExpense>()
        val expArr = (root["expenses"] as? JsonArray) ?: (projObj?.get("expenses") as? JsonArray)
        expArr?.forEachIndexed { idx, el ->
            val obj = el as? JsonObject ?: run {
                rejected.add(RejectedRow("expenses", idx + 1, DomainStrings.V_REQUIRED))
                return@forEachIndexed
            }
            val dateIso = parseLegacyDate(obj.str("date"))
            if (dateIso == null) {
                rejected.add(RejectedRow("expenses", idx + 1, DomainStrings.V_BAD_DATE))
                return@forEachIndexed
            }
            val amtParsed = ExactMath.parseMoneyV2(obj.str("amount") ?: "", mode = "strict")
            if (!amtParsed.valid || amtParsed.amount <= 0L) {
                rejected.add(RejectedRow("expenses", idx + 1, DomainStrings.V_AMOUNT_RANGE))
                return@forEachIndexed
            }
            val voidedAt = if (!obj.boolOr("active", true)) nowMillis else null
            expenses.add(
                DomainExpense(
                    projectId = newProjectId,
                    id = claimId(obj.str("id"), "exp"),
                    date = dateIso,
                    description = obj.str("description").orEmpty().take(500),
                    categoryId = obj.str("categoryId"),
                    payerId = obj.str("payerId") ?: DomainConstants.SHARED,
                    amount = amtParsed.amount,
                    active = obj.boolOr("active", true),
                    createdAt = nowMillis + idx,
                    updatedAt = nowMillis + idx,
                    voidedAt = voidedAt,
                    seq = (idx + 1).toLong()
                )
            )
            created++
        }

        val receipts = ArrayList<DomainReceipt>()
        val recArr = (root["receipts"] as? JsonArray) ?: (projObj?.get("receipts") as? JsonArray)
        recArr?.forEachIndexed { idx, el ->
            val obj = el as? JsonObject ?: run {
                rejected.add(RejectedRow("receipts", idx + 1, DomainStrings.V_REQUIRED))
                return@forEachIndexed
            }
            val dFrom = parseLegacyDate(obj.str("dateFrom") ?: obj.str("date"))
            val dTo = parseLegacyDate(obj.str("dateTo") ?: obj.str("dateFrom") ?: obj.str("date"))
            if (dFrom == null || dTo == null || dTo < dFrom) {
                rejected.add(RejectedRow("receipts", idx + 1, DomainStrings.V_DATE_ORDER))
                return@forEachIndexed
            }
            val amtParsed = ExactMath.parseMoneyV2(obj.str("amount") ?: "", mode = "strict")
            if (!amtParsed.valid || amtParsed.amount <= 0L) {
                rejected.add(RejectedRow("receipts", idx + 1, DomainStrings.V_AMOUNT_RANGE))
                return@forEachIndexed
            }
            val recDate = parseLegacyDate(obj.str("receivedDate")) ?: dFrom
            val voidedAt = if (!obj.boolOr("active", true)) nowMillis else null
            receipts.add(
                DomainReceipt(
                    projectId = newProjectId,
                    id = claimId(obj.str("id"), "rec"),
                    dateFrom = dFrom,
                    dateTo = dTo,
                    amount = amtParsed.amount,
                    description = obj.str("note") ?: obj.str("description").orEmpty(),
                    active = obj.boolOr("active", true),
                    createdAt = nowMillis + idx,
                    updatedAt = nowMillis + idx,
                    voidedAt = voidedAt,
                    receivedDate = recDate,
                    seq = (idx + 1).toLong()
                )
            )
            created++
        }

        val payouts = ArrayList<DomainPayout>()
        val payArr = (root["payouts"] as? JsonArray) ?: (projObj?.get("payouts") as? JsonArray)
        payArr?.forEachIndexed { idx, el ->
            val obj = el as? JsonObject ?: run {
                rejected.add(RejectedRow("payouts", idx + 1, DomainStrings.V_REQUIRED))
                return@forEachIndexed
            }
            val dateIso = parseLegacyDate(obj.str("date"))
            if (dateIso == null) {
                rejected.add(RejectedRow("payouts", idx + 1, DomainStrings.V_BAD_DATE))
                return@forEachIndexed
            }
            val amtParsed = ExactMath.parseMoneyV2(obj.str("amount") ?: "", mode = "strict")
            if (!amtParsed.valid || amtParsed.amount <= 0L) {
                rejected.add(RejectedRow("payouts", idx + 1, DomainStrings.V_AMOUNT_RANGE))
                return@forEachIndexed
            }
            val method = obj.str("method").let { if (it in listOf("cash", "card", "transfer", "cheque")) it!! else "cash" }
            val voidedAt = if (!obj.boolOr("active", true)) nowMillis else null
            payouts.add(
                DomainPayout(
                    projectId = newProjectId,
                    id = claimId(obj.str("id"), "pay"),
                    date = dateIso,
                    userId = obj.str("userId").orEmpty(),
                    amount = amtParsed.amount,
                    description = obj.str("note") ?: obj.str("description").orEmpty(),
                    active = obj.boolOr("active", true),
                    createdAt = nowMillis + idx,
                    updatedAt = nowMillis + idx,
                    voidedAt = voidedAt,
                    payerId = obj.str("payerId") ?: DomainConstants.SHARED,
                    payoutMode = obj.str("payoutMode") ?: "staff",
                    method = method,
                    checkStatus = if (method == "cheque") (obj.str("checkStatus") ?: "pending") else null,
                    seq = (idx + 1).toLong()
                )
            )
            created++
        }

        val transfers = ArrayList<DomainTransfer>()
        val trfArr = (root["transfers"] as? JsonArray) ?: (projObj?.get("transfers") as? JsonArray)
        trfArr?.forEachIndexed { idx, el ->
            val obj = el as? JsonObject ?: run {
                rejected.add(RejectedRow("transfers", idx + 1, DomainStrings.V_REQUIRED))
                return@forEachIndexed
            }
            val dateIso = parseLegacyDate(obj.str("date"))
            if (dateIso == null) {
                rejected.add(RejectedRow("transfers", idx + 1, DomainStrings.V_BAD_DATE))
                return@forEachIndexed
            }
            val amtParsed = ExactMath.parseMoneyV2(obj.str("amount") ?: "", mode = "strict")
            if (!amtParsed.valid || amtParsed.amount <= 0L) {
                rejected.add(RejectedRow("transfers", idx + 1, DomainStrings.V_AMOUNT_RANGE))
                return@forEachIndexed
            }
            val kind = obj.str("kind").let { if (it in listOf("advance", "peer")) it!! else "peer" }
            val voidedAt = if (!obj.boolOr("active", true)) nowMillis else null
            transfers.add(
                DomainTransfer(
                    projectId = newProjectId,
                    id = claimId(obj.str("id"), "trf"),
                    date = dateIso,
                    fromId = obj.str("fromId"),
                    toId = obj.str("toId"),
                    amount = amtParsed.amount,
                    description = obj.str("description").orEmpty(),
                    kind = kind,
                    active = obj.boolOr("active", true),
                    createdAt = nowMillis + idx,
                    updatedAt = nowMillis + idx,
                    voidedAt = voidedAt,
                    seq = (idx + 1).toLong()
                )
            )
            created++
        }

        val adjustments = ArrayList<DomainAdjustment>()
        val adjArr = (root["adjustments"] as? JsonArray) ?: (projObj?.get("adjustments") as? JsonArray)
        adjArr?.forEachIndexed { idx, el ->
            val obj = el as? JsonObject ?: run {
                rejected.add(RejectedRow("adjustments", idx + 1, DomainStrings.V_REQUIRED))
                return@forEachIndexed
            }
            val dateIso = parseLegacyDate(obj.str("date"))
            if (dateIso == null) {
                rejected.add(RejectedRow("adjustments", idx + 1, DomainStrings.V_BAD_DATE))
                return@forEachIndexed
            }
            val amtParsed = ExactMath.parseMoneyV2(obj.str("amount") ?: "", mode = "strict")
            if (!amtParsed.valid || amtParsed.amount <= 0L) {
                rejected.add(RejectedRow("adjustments", idx + 1, DomainStrings.V_AMOUNT_RANGE))
                return@forEachIndexed
            }
            val kind = obj.str("kind").let { if (it in listOf("bonus", "penalty", "assistance", "settle")) it!! else "bonus" }
            val voidedAt = if (!obj.boolOr("active", true)) nowMillis else null
            adjustments.add(
                DomainAdjustment(
                    projectId = newProjectId,
                    id = claimId(obj.str("id"), "adj"),
                    date = dateIso,
                    userId = obj.str("userId").orEmpty(),
                    kind = kind,
                    amount = amtParsed.amount,
                    description = obj.str("description").orEmpty(),
                    active = obj.boolOr("active", true),
                    createdAt = nowMillis + idx,
                    updatedAt = nowMillis + idx,
                    voidedAt = voidedAt,
                    seq = (idx + 1).toLong()
                )
            )
            created++
        }

        val agg = ProjectAggregate(
            project = project,
            users = users,
            wages = wages,
            attendance = attendance,
            categories = categories,
            expenses = expenses,
            receipts = receipts,
            payouts = payouts,
            transfers = transfers,
            adjustments = adjustments,
            auditLog = listOf(
                DomainAuditEntry(
                    id = "aud_import_$newProjectId",
                    projectId = newProjectId,
                    entity = "project",
                    entityId = newProjectId,
                    action = "CREATE",
                    afterJson = """{"name":"${project.name}"}""",
                    at = nowMillis,
                    kind = "import",
                    opId = "import_$newProjectId",
                    actorId = "op_1",
                    actorName = "شریک ۱",
                    undoable = false
                )
            )
        )
        return LegacyImportResult(agg, ImportReport(created, skipped, rejected))
    }
}
