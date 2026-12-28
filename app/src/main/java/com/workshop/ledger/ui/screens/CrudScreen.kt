package com.workshop.ledger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workshop.ledger.domain.DomainAttachment
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainPayout
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.StayarDomainHelpers
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.PeerTransferPrefill
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.PersonDetailSheet
import com.workshop.ledger.ui.components.ReceiptCardPreviewDialog
import com.workshop.ledger.ui.components.StayarEmptyState
import com.workshop.ledger.ui.components.StayarExpandableSection
import com.workshop.ledger.ui.components.WorkshopIllustKind
import com.workshop.ledger.ui.components.stayarAnimatedItem
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.toStableList
import com.workshop.ledger.ui.tour.RegisterTourModalOverlay

@Composable
fun CrudScreen(
    mode: NavKey,
    agg: ProjectAggregate,
    R: StayarEngine.ComputeResult,
    pendingPeerTransfer: PeerTransferPrefill?,
    onNavigate: (NavKey) -> Unit,
    vm: StayarViewModel
) {
    val a11y = LocalStayarA11y.current
    val chromeState by vm.chromeState.collectAsStateWithLifecycle()
    val customHolidays = chromeState.appPrefs.customHolidays
    val todayIso = remember { JalaliCalendar.todayGregIso() }

    val nonDeletedUsers = remember(agg.users) {
        agg.users
            .filter { it.deletedAt == null }
            .sortedWith(
                compareBy<DomainUser> { DomainConstants.TYPE_ORDER[it.type] ?: 9 }
                    .thenBy { it.createdAt }
                    .thenBy { it.id }
            )
    }
    val masters = remember(nonDeletedUsers) { nonDeletedUsers.filter { it.type == "master" } }
    val nonMasters = remember(nonDeletedUsers) { nonDeletedUsers.filter { it.type != "master" } }
    val userMap = remember(agg.users) { agg.users.associateBy { it.id } }
    val catMap = remember(agg.categories) { agg.categories.associate { it.id to it.name } }

    var search by rememberSaveable(mode.routeId, agg.project.id) { mutableStateOf("") }
    var filterCategoryId by rememberSaveable(mode.routeId, agg.project.id) { mutableStateOf<String?>(null) }
    var showVoided by rememberSaveable(mode.routeId, agg.project.id) { mutableStateOf(false) }
    var showHistory by rememberSaveable(mode.routeId, agg.project.id) { mutableStateOf(false) }
    var activeEditorSeed by rememberSaveable(mode.routeId, agg.project.id, stateSaver = CrudEditorSeedSaver) {
        mutableStateOf<CrudEditorSeed?>(null)
    }
    var seenDiscardNonce by rememberSaveable(mode.routeId, agg.project.id) {
        mutableIntStateOf(chromeState.formDiscardNonce)
    }
    var showCatModal by remember { mutableStateOf(false) }
    var deleteUserTarget by remember { mutableStateOf<DomainUser?>(null) }
    var previewAttachment by remember { mutableStateOf<DomainAttachment?>(null) }
    var inspectUser by remember { mutableStateOf<DomainUser?>(null) }
    var receiptCardTargetId by remember(mode) { mutableStateOf<String?>(null) }
    var receiptCardDirect by remember(mode) { mutableStateOf<DomainPayout?>(null) }

    val formLookups = remember(agg.users, nonDeletedUsers, masters, nonMasters, agg.categories, customHolidays) {
        CrudFormLookups(
            allUsers = agg.users.toStableList(),
            masters = masters.toStableList(),
            nonMasters = nonMasters.toStableList(),
            nonDeletedUsers = nonDeletedUsers.toStableList(),
            categories = agg.categories.toStableList(),
            customHolidays = customHolidays.toStableList()
        )
    }

    fun defaultUserIdForMode(): String = when (mode) {
        NavKey.WAGES -> nonMasters.firstOrNull()?.id.orEmpty()
        NavKey.PAYOUTS -> (nonMasters.firstOrNull() ?: nonDeletedUsers.firstOrNull())?.id.orEmpty()
        else -> nonDeletedUsers.firstOrNull()?.id.orEmpty()
    }

    fun openCreateEditor() {
        activeEditorSeed = when (mode) {
            NavKey.EXPENSES -> CrudEditorSeed.Expense(
                editId = null,
                date = todayIso,
                amount = "",
                desc = "",
                catId = agg.categories.firstOrNull()?.id.orEmpty(),
                payerId = "shared",
                active = true
            )
            NavKey.RECEIPTS -> CrudEditorSeed.Receipt(
                editId = null,
                dateFrom = todayIso,
                dateTo = todayIso,
                receivedDate = todayIso,
                amount = "",
                desc = "",
                active = true
            )
            NavKey.PAYOUTS -> {
                val uid = defaultUserIdForMode()
                CrudEditorSeed.Payout(
                    editId = null,
                    date = todayIso,
                    userId = uid,
                    payerId = "shared",
                    payoutMode = if (userMap[uid]?.type == "master") "master_share" else "staff",
                    payMethod = "cash",
                    checkStatus = "pending",
                    amount = "",
                    desc = "",
                    active = true
                )
            }
            NavKey.TRANSFERS -> CrudEditorSeed.Transfer(
                editId = null,
                date = todayIso,
                kind = "peer",
                fromId = masters.firstOrNull()?.id.orEmpty(),
                toId = (masters.getOrNull(1) ?: masters.firstOrNull())?.id.orEmpty(),
                amount = "",
                desc = "",
                active = true
            )
            NavKey.ADJUSTMENTS -> CrudEditorSeed.Adjustment(
                editId = null,
                date = todayIso,
                userId = defaultUserIdForMode(),
                kind = "bonus",
                amount = "",
                desc = "",
                active = true
            )
            NavKey.WAGES -> CrudEditorSeed.Wage(
                editId = null,
                userId = defaultUserIdForMode(),
                amount = "",
                date = todayIso
            )
            NavKey.USERS -> CrudEditorSeed.User(
                editId = null,
                name = "",
                userType = "apprentice",
                role = "",
                workFactor = "1",
                defaultWage = "",
                phone = "",
                notes = "",
                active = true
            )
            else -> null
        }
    }

    LaunchedEffect(chromeState.formDiscardNonce) {
        if (chromeState.formDiscardNonce != seenDiscardNonce) {
            seenDiscardNonce = chromeState.formDiscardNonce
            activeEditorSeed = null
        }
    }

    LaunchedEffect(mode, pendingPeerTransfer) {
        if (mode == NavKey.PAYOUTS && pendingPeerTransfer != null) {
            activeEditorSeed = CrudEditorSeed.Payout(
                editId = null,
                date = todayIso,
                userId = pendingPeerTransfer.toId,
                payerId = pendingPeerTransfer.fromId,
                payoutMode = "master_share",
                payMethod = "transfer",
                checkStatus = "pending",
                amount = pendingPeerTransfer.amount.toString(),
                desc = pendingPeerTransfer.description,
                active = true
            )
            vm.consumePendingPeerTransfer()
        }
    }

    LaunchedEffect(mode, chromeState.pendingExpenseCategoryId) {
        val pendingCat = chromeState.pendingExpenseCategoryId
        if (mode == NavKey.EXPENSES && pendingCat != null) {
            filterCategoryId = pendingCat
            vm.consumePendingExpenseCategoryFilter()
        }
    }

    val singularEntity = when (mode) {
        NavKey.EXPENSES -> "expense"
        NavKey.RECEIPTS -> "receipt"
        NavKey.PAYOUTS -> "payout"
        NavKey.TRANSFERS -> "transfer"
        NavKey.ADJUSTMENTS -> "adjustment"
        NavKey.WAGES -> "wage"
        NavKey.USERS -> "user"
        else -> ""
    }
    val entityAuditRows = remember(agg.auditLog, singularEntity) {
        agg.auditLog.filter { it.entity == singularEntity }
    }

    val activeReceiptPayout = remember(agg.payouts, receiptCardTargetId, receiptCardDirect) {
        receiptCardDirect ?: receiptCardTargetId?.let { tid -> agg.payouts.find { it.id == tid } }
    }
    LaunchedEffect(activeReceiptPayout?.id) {
        if (activeReceiptPayout != null) {
            vm.recordTutorialSignal("receipt_card_opened")
        }
    }

    val missingPrerequisites = (mode == NavKey.WAGES && nonMasters.isEmpty()) ||
        (mode == NavKey.PAYOUTS && nonDeletedUsers.isEmpty()) ||
        (mode == NavKey.TRANSFERS && masters.isEmpty())

    val listStateData = if (!missingPrerequisites) {
        rememberCrudLedgerListState(
            mode = mode,
            agg = agg,
            R = R,
            query = search,
            userMap = userMap,
            catMap = catMap,
            nonDeletedUsers = nonDeletedUsers,
            nonMasters = nonMasters,
            expenseCategoryFilter = filterCategoryId,
            showVoided = showVoided
        )
    } else null

    val listState = rememberLazyListState()
    var initialStaggerDone by rememberSaveable(mode.routeId, agg.project.id) { mutableStateOf(false) }
    LaunchedEffect(mode) {
        kotlinx.coroutines.delay(650L)
        initialStaggerDone = true
    }
    val staggerEnabled = !initialStaggerDone &&
        search.isEmpty() &&
        filterCategoryId == null &&
        listState.firstVisibleItemIndex == 0 &&
        !listState.isScrollInProgress

    val activeCountForBanner = remember(mode, agg.expenses, agg.receipts, agg.payouts) {
        when (mode) {
            NavKey.EXPENSES -> agg.expenses.count { it.voidedAt == null && it.active }
            NavKey.RECEIPTS -> agg.receipts.count { it.voidedAt == null && it.active }
            NavKey.PAYOUTS -> agg.payouts.count { it.voidedAt == null && it.active }
            else -> 0
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "crud_header_${mode.routeId}", contentType = "crud_header") {
            CrudHeaderCard(
                mode = mode,
                nonDeletedUsersCount = nonDeletedUsers.size,
                showHistory = showHistory,
                onToggleHistory = { showHistory = !showHistory },
                onCreateClick = { openCreateEditor() }
            )
        }

        item(key = "crud_audit_history", contentType = "crud_audit_history") {
            StayarExpandableSection(
                visible = showHistory,
                modifier = stayarAnimatedItem(a11y.reduceMotion)
            ) {
                AuditHistoryCard(
                    entries = entityAuditRows,
                    onClose = { showHistory = false },
                    onRestore = { auditId -> vm.undoOrRestoreAudit(auditId, "رکورد باطل‌شده بازیابی شد") },
                    usersById = userMap.mapValues { it.value.name },
                    categoriesById = catMap,
                    onCheckRevertConflicts = { aid -> vm.getRevertConflicts(aid) }
                )
            }
        }

        if (missingPrerequisites || listStateData == null) {
            item(key = "crud_missing_prereqs_${mode.routeId}", contentType = "crud_empty") {
                val (kind, title, hint) = when (mode) {
                    NavKey.WAGES -> Triple(
                        WorkshopIllustKind.LEDGER,
                        "ابتدا یک شاگرد یا پرسنل در بخش کاربران تعریف کنید",
                        "برای ثبت نرخ دستمزد، ابتدا شاگردان را در بخش پرسنل ثبت کنید."
                    )
                    NavKey.TRANSFERS -> Triple(
                        WorkshopIllustKind.WALLET,
                        "ابتدا حداقل یک اوستا تعریف کنید",
                        "برای ثبت برداشت از صندوق یا انتقال بین شرکا، ابتدا اوستاها را در بخش پرسنل ثبت کنید."
                    )
                    else -> Triple(
                        WorkshopIllustKind.WALLET,
                        "ابتدا یک اوستا، شاگرد یا پرسنل تعریف کنید",
                        "برای ثبت پرداختی، ابتدا اعضای کارگاه را در بخش پرسنل ثبت کنید."
                    )
                }
                StayarEmptyState(
                    kind = kind,
                    title = title,
                    hint = hint,
                    ctaLabel = "رفتن به بخش پرسنل",
                    onCtaClick = { onNavigate(NavKey.USERS) }
                )
            }
        } else {
            item(key = "crud_search_bar_${mode.routeId}", contentType = "crud_search_bar") {
                CrudSearchAndFilterBar(
                    mode = mode,
                    search = search,
                    onSearchChange = { search = it },
                    categories = agg.categories,
                    filterCategoryId = filterCategoryId,
                    onFilterCategoryChange = { filterCategoryId = it },
                    showVoided = showVoided,
                    onShowVoidedChange = { showVoided = it }
                )
            }

            when (mode) {
                NavKey.EXPENSES -> item(key = "crud_totals_expenses", contentType = "crud_totals") {
                    CrudTotalsBanner(
                        icon = StayarIcons.ExpenseVoucher,
                        label = "جمع مخارج فعال",
                        rowCount = activeCountForBanner,
                        totalAmount = R.totalExpensesAll,
                        isCredit = false,
                        trailingActionLabel = "مدیریت دسته‌بندی‌ها",
                        onTrailingAction = { showCatModal = true }
                    )
                }
                NavKey.RECEIPTS -> item(key = "crud_totals_receipts", contentType = "crud_totals") {
                    CrudTotalsBanner(
                        icon = StayarIcons.ReceiptTray,
                        label = "جمع دریافتی‌ها",
                        rowCount = activeCountForBanner,
                        totalAmount = R.totalReceipts,
                        isCredit = true
                    )
                }
                NavKey.PAYOUTS -> item(key = "crud_totals_payouts", contentType = "crud_totals") {
                    val totalPayouts = R.totalCashPayouts + R.masterJobPayouts + R.masterSharePayouts
                    CrudTotalsBanner(
                        icon = StayarIcons.PayoutSend,
                        label = "جمع پرداختی‌های معتبر",
                        rowCount = activeCountForBanner,
                        totalAmount = totalPayouts,
                        isCredit = false
                    )
                }
                else -> Unit
            }

            crudEntityListItems(
                listState = listStateData,
                agg = agg,
                query = search,
                userMap = userMap,
                catMap = catMap,
                expenseCategoryFilter = filterCategoryId,
                staggerEnabled = staggerEnabled,
                onEditExpense = { e ->
                    activeEditorSeed = CrudEditorSeed.Expense(
                        editId = e.id,
                        date = e.date,
                        amount = e.amount.toString(),
                        desc = e.description,
                        catId = e.categoryId.orEmpty(),
                        payerId = e.payerId,
                        active = e.active
                    )
                },
                onEditReceipt = { r ->
                    activeEditorSeed = CrudEditorSeed.Receipt(
                        editId = r.id,
                        dateFrom = r.dateFrom,
                        dateTo = r.dateTo,
                        receivedDate = r.receivedDate.ifBlank { r.dateFrom },
                        amount = r.amount.toString(),
                        desc = r.description,
                        active = r.active
                    )
                },
                onEditPayout = { p ->
                    val resolvedMode = if (userMap[p.userId]?.type == "master") {
                        p.payoutMode.takeIf { it == "master_job" } ?: "master_share"
                    } else "staff"
                    activeEditorSeed = CrudEditorSeed.Payout(
                        editId = p.id,
                        date = p.date,
                        userId = p.userId,
                        payerId = p.payerId,
                        payoutMode = resolvedMode,
                        payMethod = p.method,
                        checkStatus = p.checkStatus ?: "pending",
                        amount = p.amount.toString(),
                        desc = p.description,
                        active = p.active
                    )
                },
                onEditTransfer = { t ->
                    activeEditorSeed = CrudEditorSeed.Transfer(
                        editId = t.id,
                        date = t.date,
                        kind = if (t.kind == "advance") "advance" else "peer",
                        fromId = t.fromId ?: masters.firstOrNull()?.id.orEmpty(),
                        toId = t.toId ?: masters.firstOrNull()?.id.orEmpty(),
                        amount = t.amount.toString(),
                        desc = t.description,
                        active = t.active
                    )
                },
                onEditAdjustment = { adj ->
                    activeEditorSeed = CrudEditorSeed.Adjustment(
                        editId = adj.id,
                        date = adj.date,
                        userId = adj.userId,
                        kind = adj.kind,
                        amount = adj.amount.toString(),
                        desc = adj.description,
                        active = adj.active
                    )
                },
                onRestoreVoided = { entity, entityId ->
                    val voidAudit = agg.auditLog
                        .filter { it.entity == entity && it.entityId == entityId && it.action == "VOID" && it.revertedBy.isNullOrBlank() && it.undoable }
                        .maxByOrNull { it.at }
                    if (voidAudit != null) {
                        vm.undoOrRestoreAudit(voidAudit.id, "رکورد باطل‌شده بازیابی شد")
                    } else {
                        vm.restoreVoidedEntityDirect(entity, entityId)
                    }
                },
                onPrintPayoutCard = { p -> receiptCardDirect = p },
                onAddWageForUser = { u ->
                    activeEditorSeed = CrudEditorSeed.Wage(
                        editId = null,
                        userId = u.id,
                        amount = u.defaultWage?.takeIf { it >= 0L }?.toString().orEmpty(),
                        date = todayIso
                    )
                },
                onEditWage = { w ->
                    activeEditorSeed = CrudEditorSeed.Wage(
                        editId = w.id,
                        userId = w.userId,
                        amount = w.rate.toString(),
                        date = w.effectiveDate
                    )
                },
                onEditUser = { u ->
                    activeEditorSeed = CrudEditorSeed.User(
                        editId = u.id,
                        name = u.name,
                        userType = u.type,
                        role = u.role,
                        workFactor = u.workFactor,
                        defaultWage = u.defaultWage?.toString().orEmpty(),
                        phone = u.phone.orEmpty(),
                        notes = u.notes.orEmpty(),
                        active = u.active
                    )
                },
                onInspectUser = { u ->
                    vm.recordTutorialSignal("person_detail_opened")
                    inspectUser = u
                },
                onToggleUserActive = { u ->
                    vm.upsertUser(
                        id = u.id,
                        name = u.name,
                        role = u.role,
                        type = u.type,
                        workFactor = u.workFactor,
                        active = !u.active,
                        onSaved = {},
                        phone = u.phone,
                        notes = u.notes,
                        defaultWage = u.defaultWage
                    )
                },
                onDeleteUserClick = { u -> deleteUserTarget = u },
                onViewAttachment = { att -> previewAttachment = att },
                vm = vm,
                onClearSearch = { search = ""; filterCategoryId = null }
            )
        }
    }

    RegisterTourModalOverlay(
        active = activeEditorSeed != null ||
            showCatModal ||
            deleteUserTarget != null ||
            previewAttachment != null ||
            inspectUser != null ||
            activeReceiptPayout != null
    )

    activeEditorSeed?.let { seed ->
        val dismissEditor = remember { { activeEditorSeed = null } }
        val onPayoutCreated = remember { { savedId: String -> receiptCardTargetId = savedId } }
        CrudEditorHost(
            mode = mode,
            seed = seed,
            agg = agg,
            lookups = formLookups,
            todayIso = todayIso,
            range = R.range,
            vm = vm,
            onDismiss = dismissEditor,
            onPayoutCreated = onPayoutCreated
        )
    }

    if (showCatModal) {
        val catUsageMap = remember(agg.categories, agg.expenses) {
            agg.categories.associate { cat ->
                cat.id to StayarDomainHelpers.computeCategoryUsageCount(agg, cat.id)
            }
        }
        CategoryManagerDialog(
            categories = agg.categories,
            onAddCategory = { name -> vm.upsertCategory(name) {} },
            onRenameCategory = { cat, newName -> vm.upsertCategoryV2(cat.id, newName, cat.sortOrder) {} },
            onDeleteCategory = { cat -> vm.softVoidEntity("category", cat.id, "دسته «${cat.name}» حذف شد", enableUndo = false) },
            onDismiss = { showCatModal = false },
            usageCountsById = catUsageMap
        )
    }

    deleteUserTarget?.let { target ->
        val deleteImpact = remember(agg, target.id) {
            StayarDomainHelpers.computeUserDeleteImpact(agg, target.id)
        }
        UserDeleteFlowDialog(
            userName = target.name,
            onSoftDelete = {
                deleteUserTarget = null
                vm.softVoidEntity("user", target.id, "«${target.name}» به صورت نرم حذف شد", enableUndo = true)
            },
            onCascadeDelete = {
                deleteUserTarget = null
                vm.deleteUserCascade(target.id, target.name)
            },
            onDismiss = { deleteUserTarget = null },
            impact = deleteImpact
        )
    }

    previewAttachment?.let { att ->
        AttachmentPreviewDialog(attachment = att, vm = vm, onDismiss = { previewAttachment = null })
    }

    inspectUser?.let { u ->
        PersonDetailSheet(
            user = u,
            agg = agg,
            result = R,
            onDismiss = { inspectUser = null },
            onQuickPayout = {
                inspectUser = null
                onNavigate(NavKey.PAYOUTS)
            },
            onQuickAdvance = {
                inspectUser = null
                onNavigate(NavKey.TRANSFERS)
            },
            onPrintReceiptCard = { p ->
                inspectUser = null
                receiptCardDirect = p
            },
            onExportStatement = {
                inspectUser = null
                onNavigate(NavKey.REPORTS)
            }
        )
    }

    activeReceiptPayout?.let { payout ->
        ReceiptCardPreviewDialog(
            payout = payout,
            agg = agg,
            result = R,
            onDismiss = {
                receiptCardTargetId = null
                receiptCardDirect = null
            }
        )
    }
}
