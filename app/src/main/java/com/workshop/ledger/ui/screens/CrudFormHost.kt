package com.workshop.ledger.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.workshop.ledger.domain.DateRangeFilter
import com.workshop.ledger.domain.DomainCategory
import com.workshop.ledger.domain.DomainHoliday
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.Rational
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.StableList
import com.workshop.ledger.ui.StayarViewModel

/**
 * Immutable lookup snapshot passed to [CrudEditorHost] so typing inside editor sheets
 * never forces recomposition of the parent list or rebuilds unstable collection parameters.
 */
@Immutable
data class CrudFormLookups(
    val allUsers: StableList<DomainUser>,
    val masters: StableList<DomainUser>,
    val nonMasters: StableList<DomainUser>,
    val nonDeletedUsers: StableList<DomainUser>,
    val categories: StableList<DomainCategory>,
    val customHolidays: StableList<DomainHoliday>
)

/**
 * Immutable initial payload for opening any CRUD editor sheet.
 * Encoded strictly as flat strings via [CrudEditorSeedSaver] so active editors
 * survive configuration changes without leaking mutable form state to [CrudScreen].
 */
@Immutable
sealed class CrudEditorSeed {
    abstract val editId: String?

    @Immutable
    data class Expense(
        override val editId: String?,
        val date: String,
        val amount: String,
        val desc: String,
        val catId: String,
        val payerId: String,
        val active: Boolean
    ) : CrudEditorSeed()

    @Immutable
    data class Receipt(
        override val editId: String?,
        val dateFrom: String,
        val dateTo: String,
        val receivedDate: String,
        val amount: String,
        val desc: String,
        val active: Boolean
    ) : CrudEditorSeed()

    @Immutable
    data class Payout(
        override val editId: String?,
        val date: String,
        val userId: String,
        val payerId: String,
        val payoutMode: String,
        val payMethod: String,
        val checkStatus: String,
        val amount: String,
        val desc: String,
        val active: Boolean
    ) : CrudEditorSeed()

    @Immutable
    data class Transfer(
        override val editId: String?,
        val date: String,
        val kind: String,
        val fromId: String,
        val toId: String,
        val amount: String,
        val desc: String,
        val active: Boolean
    ) : CrudEditorSeed()

    @Immutable
    data class Adjustment(
        override val editId: String?,
        val date: String,
        val userId: String,
        val kind: String,
        val amount: String,
        val desc: String,
        val active: Boolean
    ) : CrudEditorSeed()

    @Immutable
    data class Wage(
        override val editId: String?,
        val userId: String,
        val amount: String,
        val date: String
    ) : CrudEditorSeed()

    @Immutable
    data class User(
        override val editId: String?,
        val name: String,
        val userType: String,
        val role: String,
        val workFactor: String,
        val defaultWage: String,
        val phone: String,
        val notes: String,
        val active: Boolean
    ) : CrudEditorSeed()
}

internal fun encodeCrudEditorSeed(seed: CrudEditorSeed?): List<String> = when (seed) {
    null -> emptyList()
    is CrudEditorSeed.Expense -> listOf(
        "expense",
        seed.editId.orEmpty(),
        seed.date,
        seed.amount,
        seed.desc,
        seed.catId,
        seed.payerId,
        seed.active.toString()
    )
    is CrudEditorSeed.Receipt -> listOf(
        "receipt",
        seed.editId.orEmpty(),
        seed.dateFrom,
        seed.dateTo,
        seed.receivedDate,
        seed.amount,
        seed.desc,
        seed.active.toString()
    )
    is CrudEditorSeed.Payout -> listOf(
        "payout",
        seed.editId.orEmpty(),
        seed.date,
        seed.userId,
        seed.payerId,
        seed.payoutMode,
        seed.payMethod,
        seed.checkStatus,
        seed.amount,
        seed.desc,
        seed.active.toString()
    )
    is CrudEditorSeed.Transfer -> listOf(
        "transfer",
        seed.editId.orEmpty(),
        seed.date,
        seed.kind,
        seed.fromId,
        seed.toId,
        seed.amount,
        seed.desc,
        seed.active.toString()
    )
    is CrudEditorSeed.Adjustment -> listOf(
        "adjustment",
        seed.editId.orEmpty(),
        seed.date,
        seed.userId,
        seed.kind,
        seed.amount,
        seed.desc,
        seed.active.toString()
    )
    is CrudEditorSeed.Wage -> listOf(
        "wage",
        seed.editId.orEmpty(),
        seed.userId,
        seed.amount,
        seed.date
    )
    is CrudEditorSeed.User -> listOf(
        "user",
        seed.editId.orEmpty(),
        seed.name,
        seed.userType,
        seed.role,
        seed.workFactor,
        seed.defaultWage,
        seed.phone,
        seed.notes,
        seed.active.toString()
    )
}

internal fun decodeCrudEditorSeed(raw: List<String>): CrudEditorSeed? {
    val type = raw.firstOrNull() ?: return null
    fun optId(idx: Int): String? = raw.getOrNull(idx)?.takeIf { it.isNotEmpty() }
    fun str(idx: Int, fallback: String = ""): String = raw.getOrNull(idx) ?: fallback
    fun flag(idx: Int, fallback: Boolean = true): Boolean = raw.getOrNull(idx)?.toBooleanStrictOrNull() ?: fallback

    return when (type) {
        "expense" -> if (raw.size >= 8) CrudEditorSeed.Expense(
            editId = optId(1),
            date = str(2),
            amount = str(3),
            desc = str(4),
            catId = str(5),
            payerId = str(6, "shared"),
            active = flag(7, true)
        ) else null
        "receipt" -> if (raw.size >= 8) CrudEditorSeed.Receipt(
            editId = optId(1),
            dateFrom = str(2),
            dateTo = str(3),
            receivedDate = str(4),
            amount = str(5),
            desc = str(6),
            active = flag(7, true)
        ) else null
        "payout" -> if (raw.size >= 11) CrudEditorSeed.Payout(
            editId = optId(1),
            date = str(2),
            userId = str(3),
            payerId = str(4, "shared"),
            payoutMode = str(5, "staff"),
            payMethod = str(6, "cash"),
            checkStatus = str(7, "pending"),
            amount = str(8),
            desc = str(9),
            active = flag(10, true)
        ) else null
        "transfer" -> if (raw.size >= 9) CrudEditorSeed.Transfer(
            editId = optId(1),
            date = str(2),
            kind = str(3, "peer"),
            fromId = str(4),
            toId = str(5),
            amount = str(6),
            desc = str(7),
            active = flag(8, true)
        ) else null
        "adjustment" -> if (raw.size >= 8) CrudEditorSeed.Adjustment(
            editId = optId(1),
            date = str(2),
            userId = str(3),
            kind = str(4, "bonus"),
            amount = str(5),
            desc = str(6),
            active = flag(7, true)
        ) else null
        "wage" -> if (raw.size >= 5) CrudEditorSeed.Wage(
            editId = optId(1),
            userId = str(2),
            amount = str(3),
            date = str(4)
        ) else null
        "user" -> if (raw.size >= 10) CrudEditorSeed.User(
            editId = optId(1),
            name = str(2),
            userType = str(3, "apprentice"),
            role = str(4),
            workFactor = str(5, "1"),
            defaultWage = str(6),
            phone = str(7),
            notes = str(8),
            active = flag(9, true)
        ) else null
        else -> null
    }
}

val CrudEditorSeedSaver: Saver<CrudEditorSeed?, Any> = listSaver(
    save = { seed -> encodeCrudEditorSeed(seed) },
    restore = { list -> decodeCrudEditorSeed(list) }
)

/**
 * Isolated, skippable editor host holding all typing field state via `rememberSaveable`.
 * Recomposition caused by typing, dropdown changes, or validation errors stays strictly
 * inside this composable — the parent [CrudScreen] and its `LazyColumn` list do not recompose.
 */
@Composable
fun CrudEditorHost(
    mode: NavKey,
    seed: CrudEditorSeed,
    agg: ProjectAggregate,
    lookups: CrudFormLookups,
    todayIso: String,
    range: DateRangeFilter,
    vm: StayarViewModel,
    onDismiss: () -> Unit,
    onPayoutCreated: (String) -> Unit
) {
    val userMap = remember(lookups.allUsers) { lookups.allUsers.associateBy { it.id } }

    var formErr by rememberSaveable(seed) { mutableStateOf("") }
    var pendingPhotoUri by rememberSaveable(seed) { mutableStateOf<Uri?>(null) }

    val initDate = when (seed) {
        is CrudEditorSeed.Expense -> seed.date
        is CrudEditorSeed.Receipt -> seed.dateFrom
        is CrudEditorSeed.Payout -> seed.date
        is CrudEditorSeed.Transfer -> seed.date
        is CrudEditorSeed.Adjustment -> seed.date
        is CrudEditorSeed.Wage -> seed.date
        is CrudEditorSeed.User -> todayIso
    }
    var fDate by rememberSaveable(seed) { mutableStateOf(initDate) }
    var fDateTo by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.Receipt)?.dateTo ?: todayIso)
    }
    var fReceivedDate by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.Receipt)?.receivedDate ?: todayIso)
    }
    var fAmount by rememberSaveable(seed) {
        mutableStateOf(
            when (seed) {
                is CrudEditorSeed.Expense -> seed.amount
                is CrudEditorSeed.Receipt -> seed.amount
                is CrudEditorSeed.Payout -> seed.amount
                is CrudEditorSeed.Transfer -> seed.amount
                is CrudEditorSeed.Adjustment -> seed.amount
                is CrudEditorSeed.Wage -> seed.amount
                is CrudEditorSeed.User -> ""
            }
        )
    }
    var fDesc by rememberSaveable(seed) {
        mutableStateOf(
            when (seed) {
                is CrudEditorSeed.Expense -> seed.desc
                is CrudEditorSeed.Receipt -> seed.desc
                is CrudEditorSeed.Payout -> seed.desc
                is CrudEditorSeed.Transfer -> seed.desc
                is CrudEditorSeed.Adjustment -> seed.desc
                is CrudEditorSeed.Wage -> ""
                is CrudEditorSeed.User -> ""
            }
        )
    }
    var fCatId by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.Expense)?.catId ?: lookups.categories.firstOrNull()?.id.orEmpty())
    }
    var fPayerId by rememberSaveable(seed) {
        mutableStateOf(
            when (seed) {
                is CrudEditorSeed.Expense -> seed.payerId
                is CrudEditorSeed.Payout -> seed.payerId
                else -> "shared"
            }
        )
    }
    var fUserId by rememberSaveable(seed) {
        mutableStateOf(
            when (seed) {
                is CrudEditorSeed.Payout -> seed.userId
                is CrudEditorSeed.Adjustment -> seed.userId
                is CrudEditorSeed.Wage -> seed.userId
                else -> lookups.nonDeletedUsers.firstOrNull()?.id.orEmpty()
            }
        )
    }
    var fTransferKind by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.Transfer)?.kind ?: "peer")
    }
    var fTransferFromId by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.Transfer)?.fromId ?: lookups.masters.firstOrNull()?.id.orEmpty())
    }
    var fTransferToId by rememberSaveable(seed) {
        mutableStateOf(
            (seed as? CrudEditorSeed.Transfer)?.toId
                ?: (lookups.masters.getOrNull(1) ?: lookups.masters.firstOrNull())?.id.orEmpty()
        )
    }
    var fPayoutMode by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.Payout)?.payoutMode ?: "staff")
    }
    var fPayMethod by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.Payout)?.payMethod ?: "cash")
    }
    var fCheckStatus by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.Payout)?.checkStatus ?: "pending")
    }
    var fAdjKind by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.Adjustment)?.kind ?: "bonus")
    }
    var fActive by rememberSaveable(seed) {
        mutableStateOf(
            when (seed) {
                is CrudEditorSeed.Expense -> seed.active
                is CrudEditorSeed.Receipt -> seed.active
                is CrudEditorSeed.Payout -> seed.active
                is CrudEditorSeed.Transfer -> seed.active
                is CrudEditorSeed.Adjustment -> seed.active
                is CrudEditorSeed.User -> seed.active
                is CrudEditorSeed.Wage -> true
            }
        )
    }
    var fName by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.User)?.name.orEmpty())
    }
    var fUserType by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.User)?.userType ?: "apprentice")
    }
    var fRole by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.User)?.role.orEmpty())
    }
    var fWorkFactor by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.User)?.workFactor ?: "1")
    }
    var fPhone by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.User)?.phone.orEmpty())
    }
    var fNotes by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.User)?.notes.orEmpty())
    }
    var fDefaultWage by rememberSaveable(seed) {
        mutableStateOf((seed as? CrudEditorSeed.User)?.defaultWage.orEmpty())
    }

    val isFormDirty by remember(seed) {
        derivedStateOf {
            seed.editId != null ||
                fAmount.isNotBlank() ||
                fDesc.isNotBlank() ||
                fName.isNotBlank() ||
                fRole.isNotBlank() ||
                fPhone.isNotBlank() ||
                fNotes.isNotBlank() ||
                fDefaultWage.isNotBlank() ||
                pendingPhotoUri != null
        }
    }

    LaunchedEffect(isFormDirty) {
        vm.setHasUnsavedFormChanges(isFormDirty)
    }
    DisposableEffect(Unit) {
        onDispose { vm.setHasUnsavedFormChanges(false) }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        pendingPhotoUri = uri
    }

    val onPickPhoto = remember(vm, photoPickerLauncher) {
        {
            vm.suppressNextAutoLockForPicker()
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    val receiptPreviewShare = remember(mode, fAmount, fDate, fDateTo, range) {
        if (mode == NavKey.RECEIPTS && fAmount.isNotBlank() && fDate.isNotBlank() && fDateTo.isNotBlank() && fDate <= fDateTo) {
            val parsedAmt = ExactMath.parseMoney(fAmount).amount
            if (parsedAmt > 0L) StayarEngine.receiptShare(fDate, fDateTo, parsedAmt, range) else null
        } else null
    }

    fun validateWageForm(): Boolean {
        formErr = ""
        val uid = fUserId.ifBlank { lookups.nonMasters.firstOrNull()?.id.orEmpty() }
        val parsedWage = ExactMath.parseMoneyV2(fAmount, "final")
        if (uid.isBlank() || fAmount.isBlank() || fDate.isBlank()) {
            formErr = "انتخاب شاگرد، نرخ روزانه و تاریخ اعمال الزامی است"
            return false
        }
        if (parsedWage.isEmpty || parsedWage.amount < 0L || parsedWage.amount > ExactMath.MAX_MONEY) {
            formErr = DomainStrings.V_WAGE_RATE_RANGE
            return false
        }
        return true
    }

    fun submitWageCommit() {
        val uid = fUserId.ifBlank { lookups.nonMasters.firstOrNull()?.id.orEmpty() }
        vm.upsertWage(seed.editId, uid, fAmount, fDate) {
            onDismiss()
        }
    }

    fun submitForm() {
        formErr = ""
        val editId = seed.editId
        when (mode) {
            NavKey.EXPENSES -> {
                if (fDate.isBlank() || fAmount.isBlank() || fDesc.trim().isEmpty()) {
                    formErr = "تاریخ، مبلغ و شرح هزینه الزامی است"
                    return
                }
                vm.upsertExpense(editId, fDate, fDesc.trim(), fCatId.ifBlank { null }, fPayerId.ifBlank { "shared" }, fAmount, fActive, pendingPhotoUri) {
                    onDismiss()
                }
            }
            NavKey.RECEIPTS -> {
                if (fDate.isBlank() || fDateTo.isBlank() || fAmount.isBlank()) {
                    formErr = "تاریخ شروع، تاریخ پایان و مبلغ الزامی است"
                    return
                }
                if (fDate > fDateTo) {
                    formErr = DomainStrings.V_DATE_ORDER
                    return
                }
                val resolvedRecDate = fReceivedDate.ifBlank { fDate }
                vm.upsertReceipt(editId, fDate, fDateTo, fAmount, fDesc.trim(), fActive, pendingPhotoUri, onSaved = {
                    onDismiss()
                }, receivedDate = resolvedRecDate)
            }
            NavKey.PAYOUTS -> {
                val uid = fUserId.ifBlank { (lookups.nonMasters.firstOrNull() ?: lookups.nonDeletedUsers.firstOrNull())?.id.orEmpty() }
                if (uid.isBlank() || fAmount.isBlank()) {
                    formErr = "دریافت‌کننده و مبلغ الزامی است"
                    return
                }
                if (fPayMethod == "cheque" && fCheckStatus !in listOf("pending", "cleared", "bounced")) {
                    formErr = DomainStrings.V_CHEQUE_STATUS
                    return
                }
                val recipientIsMaster = userMap[uid]?.type == "master"
                val payer = fPayerId.ifBlank { "shared" }
                if (recipientIsMaster && payer == uid) {
                    formErr = "پرداخت‌کننده باید صندوق مشترک کارگاه یا اوستای دیگری باشد"
                    return
                }
                val resolvedMode = if (recipientIsMaster) {
                    if (fPayoutMode == "master_job") "master_job" else "master_share"
                } else {
                    "staff"
                }
                val isNew = editId == null
                vm.upsertPayout(
                    id = editId,
                    date = fDate,
                    userId = uid,
                    amountRaw = fAmount,
                    description = fDesc.trim(),
                    active = fActive,
                    attachmentUri = pendingPhotoUri,
                    payerId = payer,
                    payoutMode = resolvedMode,
                    onSaved = {
                        onDismiss()
                    },
                    method = fPayMethod,
                    checkStatus = if (fPayMethod == "cheque") fCheckStatus else null,
                    onSavedWithId = { savedId ->
                        if (isNew) {
                            onPayoutCreated(savedId)
                        }
                    }
                )
            }
            NavKey.TRANSFERS -> {
                if (lookups.masters.isEmpty()) {
                    formErr = DomainStrings.V_MASTER_ONLY
                    return
                }
                val toMasterId = fTransferToId.ifBlank { lookups.masters.firstOrNull()?.id.orEmpty() }
                val fromMasterId = if (fTransferKind == "peer") fTransferFromId.ifBlank { lookups.masters.firstOrNull()?.id.orEmpty() } else null
                if (toMasterId.isBlank() || (fTransferKind == "peer" && fromMasterId.isNullOrBlank())) {
                    formErr = DomainStrings.V_MASTER_ONLY
                    return
                }
                if (fTransferKind == "peer" && fromMasterId == toMasterId) {
                    formErr = DomainStrings.V_SAME_PEER
                    return
                }
                if (fDate.isBlank() || fAmount.isBlank()) {
                    formErr = "تاریخ و مبلغ الزامی است"
                    return
                }
                vm.upsertTransfer(
                    id = editId,
                    date = fDate,
                    kind = fTransferKind,
                    fromId = fromMasterId,
                    toId = toMasterId,
                    amountRaw = fAmount,
                    description = fDesc.trim(),
                    active = fActive,
                    onSaved = {
                        onDismiss()
                    }
                )
            }
            NavKey.ADJUSTMENTS -> {
                val uid = fUserId.ifBlank { lookups.nonDeletedUsers.firstOrNull()?.id.orEmpty() }
                if (uid.isBlank()) {
                    formErr = "شخص را انتخاب کنید"
                    return
                }
                if (fAdjKind == "settle" && userMap[uid]?.type != "master") {
                    formErr = "تسویه نقدی فقط برای اوستا ثبت می‌شود"
                    return
                }
                if (fAmount.isBlank()) {
                    formErr = "مبلغ الزامی است"
                    return
                }
                if (fAdjKind != "settle" && fDesc.trim().isEmpty()) {
                    formErr = DomainStrings.V_ADJ_REASON_REQUIRED
                    return
                }
                vm.upsertAdjustment(editId, fDate, uid, fAdjKind, fAmount, fDesc.trim(), fActive) {
                    onDismiss()
                }
            }
            NavKey.WAGES -> {
                if (validateWageForm()) submitWageCommit()
            }
            NavKey.USERS -> {
                val cleanName = fName.trim()
                if (cleanName.isEmpty()) {
                    formErr = "نام کاربر الزامی است"
                    return
                }
                if (cleanName.length > 60) {
                    formErr = DomainStrings.V_USER_NAME_TOO_LONG
                    return
                }
                if (!DomainStrings.validatePhone(fPhone)) {
                    formErr = DomainStrings.V_BAD_PHONE
                    return
                }
                val wfRat = Rational.fromDecimalString(fWorkFactor.ifBlank { "1" }, Rational.ONE)
                if (fUserType == "master" && (wfRat.isNegative() || wfRat > Rational.fromInt(10))) {
                    formErr = "ضریب کارکرد اوستا باید بین ۰ تا ۱۰ باشد"
                    return
                }
                val wfStr = if (fUserType == "master") wfRat.toDecimalString(2) else "1"
                val parsedDefWage = if (fUserType != "master" && fDefaultWage.isNotBlank()) {
                    ExactMath.parseMoneyV2(fDefaultWage, "final").takeIf { !it.isEmpty && it.amount >= 0L }?.amount
                } else null
                vm.upsertUser(
                    id = editId,
                    name = cleanName,
                    role = fRole.trim(),
                    type = fUserType,
                    workFactor = wfStr,
                    active = fActive,
                    onSaved = {
                        onDismiss()
                    },
                    phone = fPhone.trim().ifBlank { null },
                    notes = fNotes.trim().ifBlank { null },
                    defaultWage = parsedDefWage
                )
            }
            else -> Unit
        }
    }

    val onFDateChange = remember { { v: String -> fDate = v } }
    val onFDateToChange = remember { { v: String -> fDateTo = v } }
    val onFReceivedDateChange = remember { { v: String -> fReceivedDate = v } }
    val onFAmountChange = remember { { v: String -> fAmount = v } }
    val onFDescChange = remember { { v: String -> fDesc = v } }
    val onFCatIdChange = remember { { v: String -> fCatId = v } }
    val onFPayerIdChange = remember { { v: String -> fPayerId = v } }
    val onFUserIdChange = remember { { v: String -> fUserId = v } }
    val onFTransferKindChange = remember { { v: String -> fTransferKind = v; formErr = "" } }
    val onFTransferFromIdChange = remember { { v: String -> fTransferFromId = v } }
    val onFTransferToIdChange = remember { { v: String -> fTransferToId = v } }
    val onFPayoutModeChange = remember { { v: String -> fPayoutMode = v } }
    val onFPayMethodChange = remember { { v: String -> fPayMethod = v } }
    val onFCheckStatusChange = remember { { v: String -> fCheckStatus = v } }
    val onFAdjKindChange = remember { { v: String -> fAdjKind = v } }
    val onFActiveChange = remember { { v: Boolean -> fActive = v } }
    val onFNameChange = remember { { v: String -> fName = v } }
    val onFUserTypeChange = remember { { v: String -> fUserType = v } }
    val onFRoleChange = remember { { v: String -> fRole = v } }
    val onFWorkFactorChange = remember { { v: String -> fWorkFactor = v } }
    val onFDefaultWageChange = remember { { v: String -> fDefaultWage = v } }
    val onFPhoneChange = remember { { v: String -> fPhone = v } }
    val onFNotesChange = remember { { v: String -> fNotes = v } }
    val onPayoutUserIdChange = remember(userMap) {
        { nextId: String ->
            fUserId = nextId
            val isMaster = userMap[nextId]?.type == "master"
            fPayoutMode = if (isMaster) {
                if (fPayoutMode == "master_job") "master_job" else "master_share"
            } else "staff"
            if (isMaster && fPayerId == nextId) fPayerId = "shared"
        }
    }

    when (mode) {
        NavKey.USERS -> PersonnelEditorSheet(
            editId = seed.editId,
            fName = fName,
            onFNameChange = onFNameChange,
            fUserType = fUserType,
            onFUserTypeChange = onFUserTypeChange,
            fRole = fRole,
            onFRoleChange = onFRoleChange,
            fWorkFactor = fWorkFactor,
            onFWorkFactorChange = onFWorkFactorChange,
            fDefaultWage = fDefaultWage,
            onFDefaultWageChange = onFDefaultWageChange,
            fPhone = fPhone,
            onFPhoneChange = onFPhoneChange,
            fNotes = fNotes,
            onFNotesChange = onFNotesChange,
            fActive = fActive,
            onFActiveChange = onFActiveChange,
            formErr = formErr,
            onDismiss = onDismiss,
            onSubmit = { submitForm() }
        )
        NavKey.WAGES -> WageEditorSheet(
            agg = agg,
            nonMasters = lookups.nonMasters,
            userMap = userMap,
            customHolidays = lookups.customHolidays,
            editId = seed.editId,
            fUserId = fUserId,
            onFUserIdChange = onFUserIdChange,
            fDate = fDate,
            onFDateChange = onFDateChange,
            fAmount = fAmount,
            onFAmountChange = onFAmountChange,
            formErr = formErr,
            onDismiss = onDismiss,
            onValidateAndPrepare = { validateWageForm() },
            onCommitSave = { submitWageCommit() }
        )
        NavKey.EXPENSES -> ExpenseEditorSheet(
            agg = agg,
            masters = lookups.masters,
            userMap = userMap,
            customHolidays = lookups.customHolidays,
            editId = seed.editId,
            fDate = fDate,
            onFDateChange = onFDateChange,
            fAmount = fAmount,
            onFAmountChange = onFAmountChange,
            fDesc = fDesc,
            onFDescChange = onFDescChange,
            fCatId = fCatId,
            onFCatIdChange = onFCatIdChange,
            fPayerId = fPayerId,
            onFPayerIdChange = onFPayerIdChange,
            fActive = fActive,
            onFActiveChange = onFActiveChange,
            pendingPhotoUri = pendingPhotoUri,
            onPickPhoto = onPickPhoto,
            formErr = formErr,
            onDismiss = onDismiss,
            onSubmit = { submitForm() }
        )
        NavKey.RECEIPTS -> ReceiptEditorSheet(
            agg = agg,
            customHolidays = lookups.customHolidays,
            editId = seed.editId,
            fDate = fDate,
            onFDateChange = onFDateChange,
            fDateTo = fDateTo,
            onFDateToChange = onFDateToChange,
            fReceivedDate = fReceivedDate,
            onFReceivedDateChange = onFReceivedDateChange,
            fAmount = fAmount,
            onFAmountChange = onFAmountChange,
            fDesc = fDesc,
            onFDescChange = onFDescChange,
            fActive = fActive,
            onFActiveChange = onFActiveChange,
            pendingPhotoUri = pendingPhotoUri,
            onPickPhoto = onPickPhoto,
            receiptPreviewShare = receiptPreviewShare,
            formErr = formErr,
            onDismiss = onDismiss,
            onSubmit = { submitForm() }
        )
        NavKey.PAYOUTS -> PayoutEditorSheet(
            agg = agg,
            masters = lookups.masters,
            nonDeletedUsers = lookups.nonDeletedUsers,
            userMap = userMap,
            customHolidays = lookups.customHolidays,
            editId = seed.editId,
            fDate = fDate,
            onFDateChange = onFDateChange,
            fUserId = fUserId,
            onFUserIdChange = onPayoutUserIdChange,
            fPayerId = fPayerId,
            onFPayerIdChange = onFPayerIdChange,
            fPayoutMode = fPayoutMode,
            onFPayoutModeChange = onFPayoutModeChange,
            fPayMethod = fPayMethod,
            onFPayMethodChange = onFPayMethodChange,
            fCheckStatus = fCheckStatus,
            onFCheckStatusChange = onFCheckStatusChange,
            fAmount = fAmount,
            onFAmountChange = onFAmountChange,
            fDesc = fDesc,
            onFDescChange = onFDescChange,
            fActive = fActive,
            onFActiveChange = onFActiveChange,
            pendingPhotoUri = pendingPhotoUri,
            onPickPhoto = onPickPhoto,
            formErr = formErr,
            onDismiss = onDismiss,
            onSubmit = { submitForm() }
        )
        NavKey.ADJUSTMENTS -> AdjustmentEditorSheet(
            masters = lookups.masters,
            nonDeletedUsers = lookups.nonDeletedUsers,
            customHolidays = lookups.customHolidays,
            editId = seed.editId,
            fDate = fDate,
            onFDateChange = onFDateChange,
            fUserId = fUserId,
            onFUserIdChange = onFUserIdChange,
            fAdjKind = fAdjKind,
            onFAdjKindChange = onFAdjKindChange,
            fAmount = fAmount,
            onFAmountChange = onFAmountChange,
            fDesc = fDesc,
            onFDescChange = onFDescChange,
            fActive = fActive,
            onFActiveChange = onFActiveChange,
            formErr = formErr,
            onDismiss = onDismiss,
            onSubmit = { submitForm() }
        )
        NavKey.TRANSFERS -> TransferEditorSheet(
            masters = lookups.masters,
            customHolidays = lookups.customHolidays,
            editId = seed.editId,
            fDate = fDate,
            onFDateChange = onFDateChange,
            fTransferKind = fTransferKind,
            onFTransferKindChange = onFTransferKindChange,
            fTransferFromId = fTransferFromId,
            onFTransferFromIdChange = onFTransferFromIdChange,
            fTransferToId = fTransferToId,
            onFTransferToIdChange = onFTransferToIdChange,
            fAmount = fAmount,
            onFAmountChange = onFAmountChange,
            fDesc = fDesc,
            onFDescChange = onFDescChange,
            fActive = fActive,
            onFActiveChange = onFActiveChange,
            formErr = formErr,
            onDismiss = onDismiss,
            onSubmit = { submitForm() }
        )
        else -> Unit
    }
}
