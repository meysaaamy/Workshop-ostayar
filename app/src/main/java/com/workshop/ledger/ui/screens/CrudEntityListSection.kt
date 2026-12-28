package com.workshop.ledger.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.DomainAdjustment
import com.workshop.ledger.domain.DomainAttachment
import com.workshop.ledger.domain.DomainExpense
import com.workshop.ledger.domain.DomainPayout
import com.workshop.ledger.domain.DomainReceipt
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.DomainTransfer
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.DomainWage
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarEmptyState
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.StayarPersonAvatar
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.WorkshopIllustKind
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalPrivacyMode
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.tour.TourTargets
import com.workshop.ledger.ui.tour.tourTarget

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.crudEntityListItems(
    listState: CrudLedgerListState,
    agg: ProjectAggregate,
    query: String,
    userMap: Map<String, DomainUser>,
    catMap: Map<String, String>,
    expenseCategoryFilter: String? = null,
    staggerEnabled: Boolean = true,
    onEditExpense: (DomainExpense) -> Unit,
    onEditReceipt: (DomainReceipt) -> Unit,
    onEditPayout: (DomainPayout) -> Unit,
    onEditTransfer: (DomainTransfer) -> Unit,
    onEditAdjustment: (DomainAdjustment) -> Unit,
    onRestoreVoided: (entity: String, entityId: String) -> Unit,
    onPrintPayoutCard: (DomainPayout) -> Unit,
    onAddWageForUser: (DomainUser) -> Unit,
    onEditWage: (DomainWage) -> Unit,
    onEditUser: (DomainUser) -> Unit,
    onInspectUser: (DomainUser) -> Unit,
    onToggleUserActive: (DomainUser) -> Unit,
    onDeleteUserClick: (DomainUser) -> Unit,
    onViewAttachment: (DomainAttachment) -> Unit,
    vm: StayarViewModel,
    onClearSearch: () -> Unit = {}
) {
    val q = listState.normalizedQuery
    val attachmentsByOwner = listState.attachmentsByOwner

    when (listState.mode) {
        NavKey.EXPENSES -> {
            val rows = listState.expenses
            if (rows.isEmpty()) {
                item(key = "crud_empty_expenses", contentType = "crud_empty") {
                    if (q.isNotEmpty() || expenseCategoryFilter != null) {
                        CrudEmptySearchCard(query = query, onClear = onClearSearch)
                    } else {
                        StayarEmptyState(
                            kind = WorkshopIllustKind.BARROW,
                            title = "هنوز هزینه‌ای ثبت نشده است",
                            hint = "مخارج مصالح، ابزار یا حمل‌ونقل را با دکمه «ثبت خرج» ثبت کنید."
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = rows,
                    key = { _, e -> "exp_${e.id}" },
                    contentType = { _, _ -> "crud_expense" }
                ) { idx, e ->
                    val c = LocalStayarColors.current
                    val isVoided = e.voidedAt != null
                    val catName = e.categoryId?.let { catMap[it] } ?: "بدون دسته"
                    val payerLabel = if (e.payerId == "shared") {
                        "صندوق کارگاه"
                    } else {
                        "شخصی: ${userMap[e.payerId]?.name ?: e.payerId}"
                    }
                    val att = attachmentsByOwner["expense" to e.id]
                    CrudLedgerCard(
                        startStripeColor = if (isVoided) c.borderStrong else c.debitAccent,
                        isVoided = isVoided,
                        entityId = e.id,
                        amount = e.amount,
                        amountSign = AmountSign.DEBIT,
                        pills = buildList {
                            add(PillSpec(catName, StayarIcons.Trowel))
                            if (!e.active) add(PillSpec("غیرفعال", isWarn = true))
                            if (isVoided) add(PillSpec("باطل‌شده", isDanger = true))
                        },
                        metaLine = "${JalaliCalendar.formatJalaliDisplay(e.date)} · $payerLabel",
                        headline = e.description,
                        attachment = att,
                        onViewAttachment = onViewAttachment,
                        onEdit = if (isVoided) null else ({ onEditExpense(e) }),
                        onVoid = { vm.softVoidEntity("expense", e.id, "هزینه حذف شد (قابل واگرد)") },
                        onRestore = if (isVoided) ({ onRestoreVoided("expense", e.id) }) else null,
                        editMenuLabel = "ویرایش خرج",
                        staggerIndex = idx,
                        staggerKey = "exp_list",
                        staggerEnabled = staggerEnabled
                    )
                }
            }
        }

        NavKey.RECEIPTS -> {
            val rows = listState.receipts
            if (rows.isEmpty()) {
                item(key = "crud_empty_receipts", contentType = "crud_empty") {
                    if (q.isNotEmpty()) {
                        CrudEmptySearchCard(query = query, onClear = onClearSearch)
                    } else {
                        StayarEmptyState(
                            kind = WorkshopIllustKind.WALLET,
                            title = "هنوز دریافتی از کارفرما ثبت نشده است",
                            hint = "اقساط و دریافتی‌های کارفرما را با دکمه «ثبت دریافتی» ثبت کنید."
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = rows,
                    key = { _, r -> "rec_${r.id}" },
                    contentType = { _, _ -> "crud_receipt" }
                ) { idx, r ->
                    val c = LocalStayarColors.current
                    val isVoided = r.voidedAt != null
                    val att = attachmentsByOwner["receipt" to r.id]
                    val recDate = r.receivedDate.ifBlank { r.dateFrom }
                    val subtitle = listOfNotNull(
                        agg.project.employer?.takeIf { it.isNotBlank() },
                        agg.project.name,
                        "دریافت: ${JalaliCalendar.formatJalaliDisplay(recDate)} (بازه ${JalaliCalendar.formatJalaliDisplay(r.dateFrom)} تا ${JalaliCalendar.formatJalaliDisplay(r.dateTo)})"
                    ).joinToString(" · ")

                    CrudLedgerCard(
                        startStripeColor = if (isVoided) c.borderStrong else c.creditBorder,
                        isVoided = isVoided,
                        entityId = r.id,
                        amount = r.amount,
                        amountSign = AmountSign.CREDIT,
                        pills = buildList {
                            add(PillSpec("واریزی کارفرما", StayarIcons.BankTransfer))
                            if (!r.active) add(PillSpec("غیرفعال", isWarn = true))
                            if (isVoided) add(PillSpec("باطل‌شده", isDanger = true))
                        },
                        headline = r.description.ifBlank { "واریزی کارفرما" },
                        bottomLine = subtitle,
                        headlineFirst = false,
                        attachment = att,
                        onViewAttachment = onViewAttachment,
                        onEdit = if (isVoided) null else ({ onEditReceipt(r) }),
                        onVoid = { vm.softVoidEntity("receipt", r.id, "دریافتی باطل شد (قابل واگرد)") },
                        onRestore = if (isVoided) ({ onRestoreVoided("receipt", r.id) }) else null,
                        editMenuLabel = "ویرایش دریافتی",
                        staggerIndex = idx,
                        staggerKey = "rec_list",
                        staggerEnabled = staggerEnabled
                    )
                }
            }
        }

        NavKey.PAYOUTS -> {
            val rows = listState.payouts
            if (rows.isEmpty()) {
                item(key = "crud_empty_payouts", contentType = "crud_empty") {
                    if (q.isNotEmpty()) {
                        CrudEmptySearchCard(query = query, onClear = onClearSearch)
                    } else {
                        StayarEmptyState(
                            kind = WorkshopIllustKind.RECEIPT_DOC,
                            title = "هنوز پرداختی ثبت نشده است",
                            hint = "پرداختی و مساعده پرسنل را با دکمه «ثبت پرداختی» ثبت کنید."
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = rows,
                    key = { _, p -> "pay_${p.id}" },
                    contentType = { _, _ -> "crud_payout" }
                ) { idx, p ->
                    val c = LocalStayarColors.current
                    val isVoided = p.voidedAt != null
                    val att = attachmentsByOwner["payout" to p.id]
                    val payerLabel = if (p.payerId == "shared") {
                        "صندوق مشترک کارگاه"
                    } else {
                        userMap[p.payerId]?.name ?: p.payerId
                    }
                    val methodFa = DomainStrings.PAY_METHOD_LABEL[p.method] ?: "نقد"
                    val methodIcon = when (p.method) {
                        "card" -> StayarIcons.CardPay
                        "transfer" -> StayarIcons.BankTransfer
                        "cheque" -> StayarIcons.Cheque
                        else -> StayarIcons.Cash
                    }
                    val recipientName = userMap[p.userId]?.name ?: p.userId

                    CrudLedgerCard(
                        startStripeColor = if (isVoided) c.borderStrong else if (p.payoutMode == "master_share") c.brandGold else c.debitAccent,
                        isVoided = isVoided,
                        entityId = p.id,
                        amount = p.amount,
                        amountSign = AmountSign.DEBIT,
                        topTitle = recipientName,
                        pills = buildList {
                            add(PillSpec(methodFa, methodIcon))
                            if (p.method == "cheque" && !p.checkStatus.isNullOrBlank()) {
                                val stLabel = DomainStrings.CHECK_STATUS_LABEL[p.checkStatus] ?: p.checkStatus.orEmpty()
                                add(
                                    PillSpec(
                                        text = stLabel,
                                        borderColor = if (p.checkStatus == "cleared") c.creditBorder else c.warn,
                                        textColor = if (p.checkStatus == "cleared") c.credit else c.warn
                                    )
                                )
                            }
                            if (p.payoutMode == "master_share") add(PillSpec("از روی سهم اوستا"))
                            if (p.payoutMode == "master_job") add(PillSpec("از روی کل کار"))
                            if (!p.active) add(PillSpec("غیرفعال", isWarn = true))
                            if (isVoided) add(PillSpec("باطل‌شده", isDanger = true))
                        },
                        metaLine = "${JalaliCalendar.formatJalaliDisplay(p.date)} · پرداخت‌کننده: $payerLabel",
                        bottomLine = p.description.takeIf { it.isNotBlank() },
                        attachment = att,
                        onViewAttachment = onViewAttachment,
                        extraMenuAction = if (isVoided) null else ("کارت رسید موبایلی" to { onPrintPayoutCard(p) }),
                        onEdit = if (isVoided) null else ({ onEditPayout(p) }),
                        onVoid = { vm.softVoidEntity("payout", p.id, "پرداختی باطل شد (قابل واگرد)") },
                        onRestore = if (isVoided) ({ onRestoreVoided("payout", p.id) }) else null,
                        editMenuLabel = "ویرایش پرداختی",
                        staggerIndex = idx,
                        staggerKey = "pay_list",
                        staggerEnabled = staggerEnabled
                    )
                }
            }
        }

        NavKey.TRANSFERS -> {
            val transferRows = listState.transfers
            if (transferRows.isEmpty()) {
                item(key = "crud_empty_transfers", contentType = "crud_empty") {
                    if (q.isNotEmpty()) {
                        CrudEmptySearchCard(query = query, onClear = onClearSearch)
                    } else {
                        StayarEmptyState(
                            kind = WorkshopIllustKind.WALLET,
                            title = "هنوز انتقالی ثبت نشده است",
                            hint = "برداشت اوستا از صندوق یا انتقال بین دو اوستا را با دکمه «انتقال جدید» ثبت کنید."
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = transferRows,
                    key = { _, t -> "trf_${t.id}" },
                    contentType = { _, _ -> "crud_transfer" }
                ) { idx, t ->
                    val c = LocalStayarColors.current
                    val isVoided = t.voidedAt != null
                    val fromLabel = if (t.kind == "advance") "صندوق مشترک کارگاه" else userMap[t.fromId ?: ""]?.name.orEmpty()
                    val toLabel = userMap[t.toId ?: ""]?.name.orEmpty()
                    val title = "$fromLabel ← $toLabel"
                    val kindLabel = if (t.kind == "advance") "مساعده اوستا از صندوق" else "انتقال نظیربه‌نظیر بین اوستاها"

                    CrudLedgerCard(
                        startStripeColor = if (isVoided) c.borderStrong else c.brandGold,
                        isVoided = isVoided,
                        entityId = t.id,
                        amount = t.amount,
                        amountSign = AmountSign.NEUTRAL,
                        topTitle = title,
                        pills = buildList {
                            add(PillSpec(kindLabel, StayarIcons.TransferPillars))
                            if (!t.active) add(PillSpec("غیرفعال", isWarn = true))
                            if (isVoided) add(PillSpec("باطل‌شده", isDanger = true))
                        },
                        metaLine = JalaliCalendar.formatJalaliDisplay(t.date),
                        bottomLine = t.description.takeIf { it.isNotBlank() },
                        attachment = null,
                        onViewAttachment = onViewAttachment,
                        onEdit = if (isVoided) null else ({ onEditTransfer(t) }),
                        onVoid = { vm.softVoidEntity("transfer", t.id, "انتقال باطل شد (قابل واگرد)") },
                        onRestore = if (isVoided) ({ onRestoreVoided("transfer", t.id) }) else null,
                        editMenuLabel = "ویرایش انتقال",
                        staggerIndex = idx,
                        staggerKey = "trf_list",
                        staggerEnabled = staggerEnabled
                    )
                }
            }
        }

        NavKey.ADJUSTMENTS -> {
            val rows = listState.adjustments
            if (rows.isEmpty()) {
                item(key = "crud_empty_adjustments", contentType = "crud_empty") {
                    if (q.isNotEmpty()) {
                        CrudEmptySearchCard(query = query, onClear = onClearSearch)
                    } else {
                        StayarEmptyState(
                            kind = WorkshopIllustKind.LEVEL,
                            title = "هنوز تعدیلی ثبت نشده است",
                            hint = "پاداش، جریمه یا مساعده نقدی را با دکمه «تعدیل جدید» ثبت کنید."
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = rows,
                    key = { _, adj -> "adj_${adj.id}" },
                    contentType = { _, _ -> "crud_adjustment" }
                ) { idx, adj ->
                    val c = LocalStayarColors.current
                    val isVoided = adj.voidedAt != null
                    val isCredit = adj.kind == "bonus" || adj.kind == "settle"
                    val kindLabel = when (adj.kind) {
                        "bonus" -> "افزایش طلب / بستانکار ↑"
                        "penalty" -> "کاهش طلب / بدهکار ↓"
                        "assistance" -> "کمک‌هزینه / مساعده"
                        else -> "تسویه نقدی مانده منفی"
                    }
                    val missingReason = adj.kind != "settle" && adj.description.isBlank()
                    val reasonText = when {
                        adj.description.isNotBlank() -> adj.description
                        missingReason -> "بدون دلیل (خطای سلامت داده)"
                        else -> "تسویه نقدی مانده منفی"
                    }

                    CrudLedgerCard(
                        startStripeColor = if (isVoided) c.borderStrong else if (isCredit) c.creditBorder else c.debitAccent,
                        isVoided = isVoided,
                        entityId = adj.id,
                        amount = adj.amount,
                        amountSign = if (isCredit) AmountSign.CREDIT else AmountSign.DEBIT,
                        topTitle = userMap[adj.userId]?.name ?: adj.userId,
                        pills = buildList {
                            add(PillSpec(kindLabel, StayarIcons.Adjustment))
                            if (!adj.active) add(PillSpec("غیرفعال", isWarn = true))
                            if (isVoided) add(PillSpec("باطل‌شده", isDanger = true))
                        },
                        metaLine = JalaliCalendar.formatJalaliDisplay(adj.date),
                        bottomLine = reasonText,
                        bottomLineColor = if (missingReason) c.debit else c.text,
                        attachment = null,
                        onViewAttachment = onViewAttachment,
                        onEdit = if (isVoided) null else ({ onEditAdjustment(adj) }),
                        onVoid = { vm.softVoidEntity("adjustment", adj.id, "تعدیل باطل شد (قابل واگرد)") },
                        onRestore = if (isVoided) ({ onRestoreVoided("adjustment", adj.id) }) else null,
                        editMenuLabel = "ویرایش تعدیل",
                        staggerIndex = idx,
                        staggerKey = "adj_list",
                        staggerEnabled = staggerEnabled
                    )
                }
            }
        }

        NavKey.WAGES -> {
            crudWagesListItems(
                wageWorkers = listState.wageWorkers,
                projectName = agg.project.name,
                query = query,
                normalizedQuery = q,
                staggerEnabled = staggerEnabled,
                onAddWageForUser = onAddWageForUser,
                onEditWage = onEditWage,
                onVoidWage = { w -> vm.softVoidEntity("wage", w.id, "نرخ دستمزد باطل شد (قابل واگرد)") },
                onRestoreWage = { wId -> onRestoreVoided("wage", wId) },
                onClearSearch = onClearSearch
            )
        }

        NavKey.USERS -> {
            val rows = listState.users
            val balanceByUser = listState.balanceByUser
            val firstActiveUserId = listState.firstActiveUserId

            if (rows.isEmpty()) {
                item(key = "crud_empty_users", contentType = "crud_empty") {
                    if (q.isNotEmpty()) {
                        CrudEmptySearchCard(query = query, onClear = onClearSearch)
                    } else {
                        StayarEmptyState(
                            kind = WorkshopIllustKind.LEDGER,
                            title = "هنوز فردی در کارگاه ثبت نشده است",
                            hint = "اوستاها و شاگردان کارگاه را با دکمه «فرد جدید» اضافه کنید."
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = rows,
                    key = { _, u -> "usr_${u.id}" },
                    contentType = { _, _ -> "crud_user" }
                ) { idx, u ->
                    UserDirectoryCard(
                        user = u,
                        balance = balanceByUser[u.id] ?: 0L,
                        onEdit = { onEditUser(u) },
                        onInspect = { onInspectUser(u) },
                        onToggleActive = { onToggleUserActive(u) },
                        onDeleteClick = { onDeleteUserClick(u) },
                        onRestore = { onRestoreVoided("user", u.id) },
                        accountTourKey = if (u.id == firstActiveUserId) TourTargets.OPEN_PERSON else null,
                        staggerIndex = idx,
                        staggerKey = "usr_list",
                        staggerEnabled = staggerEnabled
                    )
                }
            }
        }

        else -> Unit
    }
}

private enum class AmountSign { CREDIT, DEBIT, NEUTRAL }

private data class PillSpec(
    val text: String,
    val icon: ImageVector? = null,
    val isWarn: Boolean = false,
    val isDanger: Boolean = false,
    val borderColor: Color? = null,
    val textColor: Color? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserDirectoryCard(
    user: DomainUser,
    balance: Long,
    onEdit: () -> Unit,
    onInspect: () -> Unit,
    onToggleActive: () -> Unit,
    onDeleteClick: () -> Unit,
    onRestore: () -> Unit,
    accountTourKey: String? = null,
    staggerIndex: Int = 0,
    staggerKey: Any? = Unit,
    staggerEnabled: Boolean = true
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val privacyMode = LocalPrivacyMode.current
    val isDeleted = user.deletedAt != null
    val cardAlpha by animateFloatAsState(
        targetValue = when {
            isDeleted -> 0.64f
            !user.active -> 0.85f
            else -> 1f
        },
        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
        label = "user_card_alpha_${user.id}"
    )
    val roleColor = when (user.type) {
        "master" -> c.roleMaster
        "apprentice" -> c.roleApprentice
        else -> c.roleCustom
    }
    val (roleLabel, roleIcon) = when (user.type) {
        "master" -> "اوستا" to StayarIcons.Helmet
        "apprentice" -> "شاگرد" to StayarIcons.Wrench
        else -> "سایر" to StayarIcons.BadgeCustom
    }

    StayarCard(
        startStripeColor = if (isDeleted) c.borderStrong else roleColor,
        onClick = if (isDeleted) null else onEdit,
        modifier = Modifier
            .fillMaxWidth()
            .stayarStaggerAppear(key = staggerKey, index = staggerIndex, enabled = staggerEnabled)
            .graphicsLayer { alpha = cardAlpha }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StayarPersonAvatar(
                    name = user.name,
                    userType = user.type,
                    size = 44.dp
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = user.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = c.text,
                        textDecoration = if (isDeleted) TextDecoration.LineThrough else TextDecoration.None
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = c.bgElev,
                            border = BorderStroke(1.dp, roleColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(roleIcon, contentDescription = null, tint = roleColor, modifier = Modifier.size(13.dp))
                                Text(
                                    text = roleLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = roleColor
                                )
                            }
                        }
                        if (!user.active) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = c.warnTint,
                                border = BorderStroke(1.dp, c.warn)
                            ) {
                                Text(
                                    text = "غیرفعال",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = c.warn,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (isDeleted) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = c.debitTint,
                                border = BorderStroke(1.dp, c.danger)
                            ) {
                                Text(
                                    text = "حذف‌شده",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = c.danger,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (user.type == "master") {
                        Text(
                            text = "ضریب: ${ExactMath.toFaDigits(user.workFactor)}",
                            style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Normal),
                            color = c.textDim
                        )
                    } else if (user.role.isNotBlank()) {
                        Text(
                            text = user.role,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textDim
                        )
                    }

                    if (!user.phone.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = StayarIcons.Phone,
                                contentDescription = null,
                                tint = c.textDim,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = ExactMath.toFaDigits(user.phone.orEmpty()),
                                style = NumericTextStyle.copy(fontSize = 12.5.sp),
                                color = c.textDim
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val balText = when {
                    privacyMode -> "•••"
                    balance >= 0L -> "↑ ${ExactMath.formatMoneyFa(balance)}"
                    else -> "↓ ${ExactMath.formatMoneyFa(-balance)}"
                }
                Text(
                    text = balText,
                    style = NumericTextStyle.copy(fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold),
                    color = if (balance >= 0L) c.credit else c.debit
                )

                if (isDeleted) {
                    StayarChipButton(
                        onClick = onRestore,
                        borderColor = c.accent,
                        contentColor = c.accent,
                        modifier = Modifier.testTag("crud_restore_${user.id}")
                    ) {
                        Icon(StayarIcons.Undo, contentDescription = null, tint = c.accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("بازیابی", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.accent)
                    }
                } else {
                    var menuOpen by remember { mutableStateOf(false) }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EditPillButton(onClick = onEdit, testTag = "crud_edit_${user.id}")

                        Surface(
                            onClick = onInspect,
                            shape = RoundedCornerShape(999.dp),
                            color = c.bgElev,
                            border = BorderStroke(1.dp, c.borderStrong),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .then(if (accountTourKey != null) Modifier.tourTarget(accountTourKey) else Modifier)
                                .testTag("user_account_${user.id}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "حساب",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = c.text
                                )
                            }
                        }

                        Box {
                            MoreSquareButton(onClick = { menuOpen = true })
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("ویرایش مشخصات", color = c.text) },
                                    leadingIcon = { Icon(StayarIcons.Edit, contentDescription = null, tint = c.text, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        menuOpen = false
                                        onEdit()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("مشاهده صورت‌حساب", color = c.text) },
                                    leadingIcon = { Icon(StayarIcons.Receipt, contentDescription = null, tint = c.text, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        menuOpen = false
                                        onInspect()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (user.active) "غیرفعال‌سازی" else "فعال‌سازی", color = c.text) },
                                    leadingIcon = { Icon(StayarIcons.CheckCircle, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        menuOpen = false
                                        onToggleActive()
                                    }
                                )
                                if (!user.main) {
                                    DropdownMenuItem(
                                        text = { Text("حذف کاربر", color = c.danger) },
                                        leadingIcon = { Icon(StayarIcons.Delete, contentDescription = null, tint = c.danger, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            menuOpen = false
                                            onDeleteClick()
                                        },
                                        modifier = Modifier.testTag("crud_void_${user.id}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CrudLedgerCard(
    startStripeColor: Color,
    isVoided: Boolean,
    entityId: String,
    amount: Long,
    amountSign: AmountSign,
    topTitle: String? = null,
    pills: List<PillSpec>,
    metaLine: String? = null,
    headline: String? = null,
    bottomLine: String? = null,
    bottomLineColor: Color? = null,
    headlineFirst: Boolean = false,
    attachment: DomainAttachment?,
    onViewAttachment: (DomainAttachment) -> Unit,
    extraMenuAction: Pair<String, () -> Unit>? = null,
    onEdit: (() -> Unit)?,
    onVoid: () -> Unit,
    onRestore: (() -> Unit)?,
    editMenuLabel: String,
    staggerIndex: Int = 0,
    staggerKey: Any? = Unit,
    staggerEnabled: Boolean = true
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val privacyMode = LocalPrivacyMode.current
    val cardAlpha by animateFloatAsState(
        targetValue = if (isVoided) 0.68f else 1f,
        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
        label = "ledger_card_alpha_$entityId"
    )

    StayarCard(
        startStripeColor = startStripeColor,
        onClick = onEdit,
        modifier = Modifier
            .fillMaxWidth()
            .stayarStaggerAppear(key = staggerKey, index = staggerIndex, enabled = staggerEnabled)
            .graphicsLayer { alpha = cardAlpha }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!topTitle.isNullOrBlank()) {
                    Text(
                        text = topTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = c.text,
                        textDecoration = if (isVoided) TextDecoration.LineThrough else TextDecoration.None
                    )
                }

                if (pills.isNotEmpty() || attachment != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        pills.forEach { p ->
                            val bg = when {
                                p.isDanger -> c.debitTint
                                p.isWarn -> c.warnTint
                                else -> c.bgElev
                            }
                            val borderCol = p.borderColor ?: when {
                                p.isDanger -> c.danger
                                p.isWarn -> c.warn
                                else -> c.borderStrong
                            }
                            val txtCol = p.textColor ?: when {
                                p.isDanger -> c.danger
                                p.isWarn -> c.warn
                                else -> c.text
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = bg,
                                border = BorderStroke(1.dp, borderCol)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (p.icon != null) {
                                        Icon(
                                            imageVector = p.icon,
                                            contentDescription = null,
                                            tint = txtCol,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = p.text,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = txtCol
                                    )
                                }
                            }
                        }

                        if (attachment != null) {
                            Surface(
                                onClick = { onViewAttachment(attachment) },
                                shape = RoundedCornerShape(999.dp),
                                color = c.bgElev,
                                border = BorderStroke(1.dp, c.borderStrong)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = StayarIcons.Paperclip,
                                        contentDescription = "مشاهده پیوست",
                                        tint = c.text,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = attachment.relativePath.substringAfterLast('/').ifBlank { "مشاهده پیوست" },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = c.text
                                    )
                                }
                            }
                        }
                    }
                }

                if (!metaLine.isNullOrBlank()) {
                    Text(
                        text = metaLine,
                        style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Normal),
                        color = c.textDim
                    )
                }

                if (!headline.isNullOrBlank() && headlineFirst) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = c.text,
                        textDecoration = if (isVoided) TextDecoration.LineThrough else TextDecoration.None
                    )
                }

                if (!headline.isNullOrBlank() && !headlineFirst) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = c.text,
                        textDecoration = if (isVoided) TextDecoration.LineThrough else TextDecoration.None
                    )
                }

                if (!bottomLine.isNullOrBlank()) {
                    Text(
                        text = bottomLine,
                        style = NumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Normal),
                        color = bottomLineColor ?: c.textDim,
                        lineHeight = 19.sp
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val (formatted, amountColor) = when {
                    privacyMode -> "•••" to c.text
                    amountSign == AmountSign.CREDIT -> "↑ ${ExactMath.formatMoneyFa(amount)}" to c.credit
                    amountSign == AmountSign.DEBIT -> "↓ ${ExactMath.formatMoneyFa(amount)}" to c.debit
                    else -> ExactMath.formatMoneyFa(amount) to c.text
                }
                Text(
                    text = formatted,
                    style = NumericTextStyle.copy(fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold),
                    color = amountColor,
                    textDecoration = if (isVoided) TextDecoration.LineThrough else TextDecoration.None
                )

                if (isVoided && onRestore != null) {
                    StayarChipButton(
                        onClick = onRestore,
                        borderColor = c.accent,
                        contentColor = c.accent,
                        modifier = Modifier.testTag("crud_restore_$entityId")
                    ) {
                        Icon(StayarIcons.Undo, contentDescription = null, tint = c.accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("بازیابی", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.accent)
                    }
                } else {
                    var menuOpen by remember { mutableStateOf(false) }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onEdit != null) {
                            EditPillButton(onClick = onEdit, testTag = "crud_edit_$entityId")
                        }
                        Box {
                            MoreSquareButton(onClick = { menuOpen = true })
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false }
                            ) {
                                if (onEdit != null) {
                                    DropdownMenuItem(
                                        text = { Text(editMenuLabel, color = c.text) },
                                        leadingIcon = { Icon(StayarIcons.Edit, contentDescription = null, tint = c.text, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            menuOpen = false
                                            onEdit()
                                        }
                                    )
                                }
                                if (extraMenuAction != null) {
                                    DropdownMenuItem(
                                        text = { Text(extraMenuAction.first, color = c.text) },
                                        leadingIcon = { Icon(StayarIcons.Receipt, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            menuOpen = false
                                            extraMenuAction.second()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("ابطال رکورد", color = c.danger) },
                                    leadingIcon = { Icon(StayarIcons.Ban, contentDescription = null, tint = c.danger, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        menuOpen = false
                                        onVoid()
                                    },
                                    modifier = Modifier.testTag("crud_void_$entityId")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditPillButton(
    onClick: () -> Unit,
    testTag: String
) {
    val c = LocalStayarColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = c.bgElev,
        border = BorderStroke(1.dp, c.borderStrong),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = StayarIcons.Edit,
                contentDescription = null,
                tint = c.text,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "ویرایش",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = c.text
            )
        }
    }
}

@Composable
private fun MoreSquareButton(
    onClick: () -> Unit
) {
    val c = LocalStayarColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = c.bgElev2,
        border = BorderStroke(1.dp, c.border),
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = StayarIcons.MoreHorizontal,
                contentDescription = "گزینه‌های بیشتر",
                tint = c.text,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun CrudEmptySearchCard(
    query: String,
    onClear: () -> Unit
) {
    val c = LocalStayarColors.current
    StayarSubCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "موردی مطابق «$query» یافت نشد",
                style = MaterialTheme.typography.bodySmall,
                color = c.textDim,
                modifier = Modifier.weight(1f)
            )
            StayarChipButton(
                onClick = onClear,
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Text("پاک کردن جستجو", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = c.accent)
            }
        }
    }
}
