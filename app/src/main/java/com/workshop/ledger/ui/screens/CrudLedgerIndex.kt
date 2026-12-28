package com.workshop.ledger.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.workshop.ledger.domain.DomainAdjustment
import com.workshop.ledger.domain.DomainAttachment
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainExpense
import com.workshop.ledger.domain.DomainPayout
import com.workshop.ledger.domain.DomainReceipt
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.DomainTransfer
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.DomainWage
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.NavKey

@Immutable
data class IndexedCrudRow<T>(
    val item: T,
    val searchBlob: String
)

@Immutable
data class WageWorkerItem(
    val user: DomainUser,
    val timelineWages: List<DomainWage>,
    val activeWage: DomainWage?
)

@Immutable
data class CrudLedgerListState(
    val mode: NavKey,
    val normalizedQuery: String,
    val attachmentsByOwner: Map<Pair<String, String>, DomainAttachment>,
    val expenses: List<DomainExpense> = emptyList(),
    val receipts: List<DomainReceipt> = emptyList(),
    val payouts: List<DomainPayout> = emptyList(),
    val transfers: List<DomainTransfer> = emptyList(),
    val adjustments: List<DomainAdjustment> = emptyList(),
    val wageWorkers: List<WageWorkerItem> = emptyList(),
    val users: List<DomainUser> = emptyList(),
    val balanceByUser: Map<String, Long> = emptyMap(),
    val firstActiveUserId: String? = null
)

object CrudLedgerIndex {
    fun buildSearchBlob(vararg fields: String?): String {
        val sb = StringBuilder()
        for (field in fields) {
            val normalized = DomainStrings.normalizeFaText(field)
            if (normalized.isNotEmpty()) {
                if (sb.isNotEmpty()) sb.append('\n')
                sb.append(normalized)
            }
        }
        return sb.toString()
    }

    fun indexAttachments(attachments: List<DomainAttachment>): Map<Pair<String, String>, DomainAttachment> =
        buildMap(attachments.size) {
            for (att in attachments) {
                val key = att.ownerType to att.ownerId
                if (key !in this) put(key, att)
            }
        }

    fun indexExpenses(
        expenses: List<DomainExpense>,
        userMap: Map<String, DomainUser>,
        catMap: Map<String, String>
    ): List<IndexedCrudRow<DomainExpense>> = expenses.map { e ->
        IndexedCrudRow(
            item = e,
            searchBlob = buildSearchBlob(
                e.description,
                e.categoryId?.let { catMap[it] },
                userMap[e.payerId]?.name,
                if (e.payerId == "shared") "صندوق کارگاه" else null
            )
        )
    }

    fun filterExpenses(
        indexed: List<IndexedCrudRow<DomainExpense>>,
        normalizedQuery: String,
        expenseCategoryFilter: String?,
        showVoided: Boolean
    ): List<DomainExpense> {
        val out = ArrayList<DomainExpense>(indexed.size)
        for (entry in indexed) {
            val e = entry.item
            if (!showVoided && e.voidedAt != null) continue
            val catMatches = when (expenseCategoryFilter) {
                null -> true
                "__none__" -> e.categoryId.isNullOrBlank()
                else -> e.categoryId == expenseCategoryFilter
            }
            if (!catMatches) continue
            if (normalizedQuery.isEmpty() || entry.searchBlob.contains(normalizedQuery)) {
                out.add(e)
            }
        }
        return out
    }

    fun indexReceipts(
        receipts: List<DomainReceipt>,
        employer: String?,
        projectName: String
    ): List<IndexedCrudRow<DomainReceipt>> = receipts.map { r ->
        IndexedCrudRow(
            item = r,
            searchBlob = buildSearchBlob(r.description, r.dateFrom, r.dateTo, employer, projectName)
        )
    }

    fun filterReceipts(
        indexed: List<IndexedCrudRow<DomainReceipt>>,
        normalizedQuery: String,
        showVoided: Boolean
    ): List<DomainReceipt> {
        val out = ArrayList<DomainReceipt>(indexed.size)
        for (entry in indexed) {
            val r = entry.item
            if (!showVoided && r.voidedAt != null) continue
            if (normalizedQuery.isEmpty() || entry.searchBlob.contains(normalizedQuery)) {
                out.add(r)
            }
        }
        return out
    }

    fun indexPayouts(
        payouts: List<DomainPayout>,
        userMap: Map<String, DomainUser>
    ): List<IndexedCrudRow<DomainPayout>> = payouts.map { p ->
        val uname = userMap[p.userId]?.name.orEmpty()
        val payerName = if (p.payerId == "shared") "صندوق مشترک کارگاه" else userMap[p.payerId]?.name.orEmpty()
        val methodFa = DomainStrings.PAY_METHOD_LABEL[p.method].orEmpty()
        IndexedCrudRow(
            item = p,
            searchBlob = buildSearchBlob(p.description, uname, payerName, methodFa)
        )
    }

    fun filterPayouts(
        indexed: List<IndexedCrudRow<DomainPayout>>,
        normalizedQuery: String,
        showVoided: Boolean
    ): List<DomainPayout> {
        val out = ArrayList<DomainPayout>(indexed.size)
        for (entry in indexed) {
            val p = entry.item
            if (!showVoided && p.voidedAt != null) continue
            if (normalizedQuery.isEmpty() || entry.searchBlob.contains(normalizedQuery)) {
                out.add(p)
            }
        }
        return out
    }

    fun indexTransfers(
        transfers: List<DomainTransfer>,
        userMap: Map<String, DomainUser>
    ): List<IndexedCrudRow<DomainTransfer>> = transfers.map { t ->
        val kindLabel = if (t.kind == "advance") "مساعده اوستا از صندوق" else "انتقال نظیربه‌نظیر بین اوستاها"
        IndexedCrudRow(
            item = t,
            searchBlob = buildSearchBlob(
                t.description,
                userMap[t.fromId ?: ""]?.name,
                userMap[t.toId ?: ""]?.name,
                kindLabel
            )
        )
    }

    fun filterTransfers(
        indexed: List<IndexedCrudRow<DomainTransfer>>,
        normalizedQuery: String,
        showVoided: Boolean
    ): List<DomainTransfer> {
        val out = ArrayList<DomainTransfer>(indexed.size)
        for (entry in indexed) {
            val t = entry.item
            if (!showVoided && t.voidedAt != null) continue
            if (normalizedQuery.isEmpty() || entry.searchBlob.contains(normalizedQuery)) {
                out.add(t)
            }
        }
        return out
    }

    fun indexAdjustments(
        adjustments: List<DomainAdjustment>,
        userMap: Map<String, DomainUser>
    ): List<IndexedCrudRow<DomainAdjustment>> = adjustments.map { adj ->
        IndexedCrudRow(
            item = adj,
            searchBlob = buildSearchBlob(adj.description, userMap[adj.userId]?.name)
        )
    }

    fun filterAdjustments(
        indexed: List<IndexedCrudRow<DomainAdjustment>>,
        normalizedQuery: String,
        showVoided: Boolean
    ): List<DomainAdjustment> {
        val out = ArrayList<DomainAdjustment>(indexed.size)
        for (entry in indexed) {
            val adj = entry.item
            if (!showVoided && adj.voidedAt != null) continue
            if (normalizedQuery.isEmpty() || entry.searchBlob.contains(normalizedQuery)) {
                out.add(adj)
            }
        }
        return out
    }

    fun indexWageWorkers(
        nonMasters: List<DomainUser>,
        projectName: String
    ): List<IndexedCrudRow<DomainUser>> = nonMasters.map { u ->
        IndexedCrudRow(
            item = u,
            searchBlob = buildSearchBlob(u.name, u.role, projectName)
        )
    }

    fun buildWageWorkerItems(
        indexedWorkers: List<IndexedCrudRow<DomainUser>>,
        wages: List<DomainWage>,
        normalizedQuery: String,
        showVoided: Boolean,
        todayIso: String
    ): List<WageWorkerItem> {
        val wagesByUser = HashMap<String, MutableList<DomainWage>>()
        for (w in wages) {
            wagesByUser.getOrPut(w.userId) { ArrayList() }.add(w)
        }
        val wageDescComparator = compareByDescending<DomainWage> { it.effectiveDate }.thenByDescending { it.createdAt }
        val activeComparator = compareBy<DomainWage> { it.effectiveDate }.thenBy { it.createdAt }

        val out = ArrayList<WageWorkerItem>(indexedWorkers.size)
        for (entry in indexedWorkers) {
            if (normalizedQuery.isNotEmpty() && !entry.searchBlob.contains(normalizedQuery)) continue
            val u = entry.item
            val allUserWages = wagesByUser[u.id]?.sortedWith(wageDescComparator).orEmpty()
            val timelineWages = if (showVoided) allUserWages else allUserWages.filter { it.voidedAt == null }
            val activeWage = allUserWages
                .filter { it.voidedAt == null && it.effectiveDate <= todayIso }
                .maxWithOrNull(activeComparator)
            out.add(WageWorkerItem(user = u, timelineWages = timelineWages, activeWage = activeWage))
        }
        return out
    }

    fun sortUsersPool(
        allUsers: List<DomainUser>,
        nonDeletedUsers: List<DomainUser>,
        showVoided: Boolean
    ): List<DomainUser> = if (showVoided) {
        allUsers.sortedWith(
            compareBy<DomainUser> { it.deletedAt != null }
                .thenBy { DomainConstants.TYPE_ORDER[it.type] ?: 9 }
                .thenBy { it.createdAt }
                .thenBy { it.id }
        )
    } else {
        nonDeletedUsers
    }

    fun indexUsers(users: List<DomainUser>): List<IndexedCrudRow<DomainUser>> = users.map { u ->
        IndexedCrudRow(
            item = u,
            searchBlob = buildSearchBlob(u.name, u.role, u.phone, u.notes)
        )
    }

    fun filterUsers(
        indexedUsers: List<IndexedCrudRow<DomainUser>>,
        normalizedQuery: String
    ): List<DomainUser> {
        if (normalizedQuery.isEmpty()) return indexedUsers.map { it.item }
        val out = ArrayList<DomainUser>(indexedUsers.size)
        for (entry in indexedUsers) {
            if (entry.searchBlob.contains(normalizedQuery)) out.add(entry.item)
        }
        return out
    }
}

@Composable
fun rememberCrudLedgerListState(
    mode: NavKey,
    agg: ProjectAggregate,
    R: StayarEngine.ComputeResult,
    query: String,
    userMap: Map<String, DomainUser>,
    catMap: Map<String, String>,
    nonDeletedUsers: List<DomainUser>,
    nonMasters: List<DomainUser>,
    expenseCategoryFilter: String?,
    showVoided: Boolean
): CrudLedgerListState {
    val normalizedQuery = remember(query) { DomainStrings.normalizeFaText(query) }
    val attachmentsByOwner = remember(agg.attachments) { CrudLedgerIndex.indexAttachments(agg.attachments) }

    return when (mode) {
        NavKey.EXPENSES -> {
            val indexed = remember(agg.expenses, userMap, catMap) {
                CrudLedgerIndex.indexExpenses(agg.expenses, userMap, catMap)
            }
            val visible = remember(indexed, normalizedQuery, expenseCategoryFilter, showVoided) {
                CrudLedgerIndex.filterExpenses(indexed, normalizedQuery, expenseCategoryFilter, showVoided)
            }
            CrudLedgerListState(
                mode = mode,
                normalizedQuery = normalizedQuery,
                attachmentsByOwner = attachmentsByOwner,
                expenses = visible
            )
        }

        NavKey.RECEIPTS -> {
            val indexed = remember(agg.receipts, agg.project.employer, agg.project.name) {
                CrudLedgerIndex.indexReceipts(agg.receipts, agg.project.employer, agg.project.name)
            }
            val visible = remember(indexed, normalizedQuery, showVoided) {
                CrudLedgerIndex.filterReceipts(indexed, normalizedQuery, showVoided)
            }
            CrudLedgerListState(
                mode = mode,
                normalizedQuery = normalizedQuery,
                attachmentsByOwner = attachmentsByOwner,
                receipts = visible
            )
        }

        NavKey.PAYOUTS -> {
            val indexed = remember(agg.payouts, userMap) {
                CrudLedgerIndex.indexPayouts(agg.payouts, userMap)
            }
            val visible = remember(indexed, normalizedQuery, showVoided) {
                CrudLedgerIndex.filterPayouts(indexed, normalizedQuery, showVoided)
            }
            CrudLedgerListState(
                mode = mode,
                normalizedQuery = normalizedQuery,
                attachmentsByOwner = attachmentsByOwner,
                payouts = visible
            )
        }

        NavKey.TRANSFERS -> {
            val indexed = remember(agg.transfers, userMap) {
                CrudLedgerIndex.indexTransfers(agg.transfers, userMap)
            }
            val visible = remember(indexed, normalizedQuery, showVoided) {
                CrudLedgerIndex.filterTransfers(indexed, normalizedQuery, showVoided)
            }
            CrudLedgerListState(
                mode = mode,
                normalizedQuery = normalizedQuery,
                attachmentsByOwner = attachmentsByOwner,
                transfers = visible
            )
        }

        NavKey.ADJUSTMENTS -> {
            val indexed = remember(agg.adjustments, userMap) {
                CrudLedgerIndex.indexAdjustments(agg.adjustments, userMap)
            }
            val visible = remember(indexed, normalizedQuery, showVoided) {
                CrudLedgerIndex.filterAdjustments(indexed, normalizedQuery, showVoided)
            }
            CrudLedgerListState(
                mode = mode,
                normalizedQuery = normalizedQuery,
                attachmentsByOwner = attachmentsByOwner,
                adjustments = visible
            )
        }

        NavKey.WAGES -> {
            val todayIso = remember { JalaliCalendar.todayGregIso() }
            val indexedWorkers = remember(nonMasters, agg.project.name) {
                CrudLedgerIndex.indexWageWorkers(nonMasters, agg.project.name)
            }
            val wageWorkers = remember(indexedWorkers, agg.wages, normalizedQuery, showVoided, todayIso) {
                CrudLedgerIndex.buildWageWorkerItems(
                    indexedWorkers = indexedWorkers,
                    wages = agg.wages,
                    normalizedQuery = normalizedQuery,
                    showVoided = showVoided,
                    todayIso = todayIso
                )
            }
            CrudLedgerListState(
                mode = mode,
                normalizedQuery = normalizedQuery,
                attachmentsByOwner = emptyMap(),
                wageWorkers = wageWorkers
            )
        }

        NavKey.USERS -> {
            val pool = remember(agg.users, nonDeletedUsers, showVoided) {
                CrudLedgerIndex.sortUsersPool(agg.users, nonDeletedUsers, showVoided)
            }
            val indexed = remember(pool) {
                CrudLedgerIndex.indexUsers(pool)
            }
            val visible = remember(indexed, normalizedQuery) {
                CrudLedgerIndex.filterUsers(indexed, normalizedQuery)
            }
            val balanceByUser = remember(R) {
                buildMap {
                    R.masters.forEach { put(it.user.id, it.finalBalance) }
                    R.staff.forEach { put(it.user.id, it.debt) }
                }
            }
            val firstActiveUserId = remember(visible) {
                visible.firstOrNull { it.deletedAt == null }?.id
            }
            CrudLedgerListState(
                mode = mode,
                normalizedQuery = normalizedQuery,
                attachmentsByOwner = emptyMap(),
                users = visible,
                balanceByUser = balanceByUser,
                firstActiveUserId = firstActiveUserId
            )
        }

        else -> CrudLedgerListState(
            mode = mode,
            normalizedQuery = normalizedQuery,
            attachmentsByOwner = emptyMap()
        )
    }
}
