package com.workshop.ledger.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.DomainCategory
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarCounterRoll
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.icons.StayarCheckbox
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalPrivacyMode
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarMotionEasing
import com.workshop.ledger.ui.tour.TourTargets
import com.workshop.ledger.ui.tour.tourTarget

@Composable
fun CrudHeaderCard(
    mode: NavKey,
    nonDeletedUsersCount: Int,
    showHistory: Boolean,
    onToggleHistory: () -> Unit,
    onCreateClick: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val (title, subtitle, ctaLabel) = when (mode) {
        NavKey.USERS -> Triple(
            "پرسنل",
            "${ExactMath.toFaDigits(nonDeletedUsersCount)} نفر در کارگاه — برای ویرایش روی هر فرد بزنید",
            "فرد جدید"
        )
        NavKey.WAGES -> Triple(
            "نرخ دستمزد",
            "تاریخچه و نرخ فعال هر شاگرد / پرسنل — با کلیک نرخ را تغییر دهید",
            "ثبت نرخ جدید"
        )
        NavKey.EXPENSES -> Triple(
            "مخارج",
            "هزینه‌های مشترک کارگاه و مخارج شخصی اوستاها — برای ویرایش روی هر ردیف بزنید",
            "ثبت خرج"
        )
        NavKey.RECEIPTS -> Triple(
            "دریافتی‌ها",
            "پرداختی‌های کارفرما و بازه‌ای — برای ویرایش روی هر ردیف بزنید",
            "ثبت دریافتی"
        )
        NavKey.PAYOUTS -> Triple(
            "پرداختی‌ها",
            "مساعده و تسویه پرسنل — برای ویرایش روی هر ردیف بزنید",
            "ثبت پرداختی"
        )
        NavKey.ADJUSTMENTS -> Triple(
            "تعدیلات",
            "پاداش، جریمه و تعدیلات با ذکر دلیل الزامی — برای ویرایش روی هر ردیف بزنید",
            "تعدیل جدید"
        )
        NavKey.TRANSFERS -> Triple(
            "انتقال‌ها",
            "برداشت اوستا از صندوق و انتقال نظیربه‌نظیر بین اوستاها — برای ویرایش روی هر ردیف بزنید",
            "انتقال جدید"
        )
        else -> Triple("دفتر کارگاه", "", "ثبت جدید")
    }

    StayarCard(
        modifier = Modifier
            .fillMaxWidth()
            .stayarStaggerAppear(key = "crud_hdr_${mode.name}", index = 0),
        showBlueprintCorner = false
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = c.bgElev2,
                border = BorderStroke(1.dp, c.border),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = StayarIcons.Layers,
                        contentDescription = null,
                        tint = c.text,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textDim,
                        lineHeight = 19.sp
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val historyTint by animateColorAsState(
                    targetValue = if (showHistory) c.accent else c.text,
                    animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                    label = "crud_hist_tint"
                )
                IconButton(
                    onClick = onToggleHistory,
                    modifier = Modifier
                        .size(a11y.minTouchTarget)
                        .testTag("crud_history_toggle")
                ) {
                    Icon(
                        imageVector = StayarIcons.History,
                        contentDescription = "تاریخچه تغییرات",
                        tint = historyTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                StayarGradientButton(
                    onClick = onCreateClick,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = a11y.minTouchTarget)
                        .let { mod ->
                            when (mode) {
                                NavKey.EXPENSES -> mod.tourTarget(TourTargets.QUICK_EXPENSE_ADD)
                                NavKey.PAYOUTS -> mod.tourTarget(TourTargets.QUICK_PAYOUT_ADD)
                                else -> mod
                            }
                        }
                        .testTag("crud_create_button")
                ) {
                    Icon(
                        imageVector = StayarIcons.Add,
                        contentDescription = null,
                        tint = c.primaryInk,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = ctaLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.primaryInk,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun CrudSearchAndFilterBar(
    mode: NavKey,
    search: String,
    onSearchChange: (String) -> Unit,
    categories: List<DomainCategory>,
    filterCategoryId: String?,
    onFilterCategoryChange: (String?) -> Unit,
    showVoided: Boolean,
    onShowVoidedChange: (Boolean) -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    var catMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = search,
            onValueChange = onSearchChange,
            placeholder = { Text("جستجو...", color = c.textMute) },
            leadingIcon = {
                Icon(
                    imageVector = StayarIcons.Search,
                    contentDescription = "جستجو",
                    tint = c.text,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = if (search.isNotBlank()) {
                {
                    IconButton(
                        onClick = { onSearchChange("") },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = StayarIcons.Close,
                            contentDescription = "پاک کردن جستجو",
                            tint = c.textDim,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.bgElev,
                unfocusedContainerColor = c.bgElev,
                focusedBorderColor = c.accent,
                unfocusedBorderColor = c.borderStrong
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("crud_search_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (mode == NavKey.EXPENSES) Arrangement.SpaceBetween else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (mode == NavKey.EXPENSES) {
                val selectedCatLabel = when (filterCategoryId) {
                    null -> "همه دسته‌ها"
                    "__none__" -> "بدون دسته"
                    else -> categories.firstOrNull { it.id == filterCategoryId }?.name ?: "همه دسته‌ها"
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Surface(
                        onClick = { catMenuExpanded = true },
                        shape = RoundedCornerShape(12.dp),
                        color = c.bgElev,
                        border = BorderStroke(1.dp, c.borderStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = a11y.minTouchTarget)
                            .testTag("expense_category_filter_row")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedCatLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = StayarIcons.ChevronDown,
                                contentDescription = "فیلتر دسته‌بندی",
                                tint = c.textDim,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = catMenuExpanded,
                        onDismissRequest = { catMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "همه دسته‌ها",
                                    fontWeight = if (filterCategoryId == null) FontWeight.Bold else FontWeight.Normal,
                                    color = if (filterCategoryId == null) c.accent else c.text
                                )
                            },
                            onClick = {
                                catMenuExpanded = false
                                onFilterCategoryChange(null)
                            },
                            modifier = Modifier.testTag("expense_filter_all")
                        )
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = cat.name,
                                        fontWeight = if (filterCategoryId == cat.id) FontWeight.Bold else FontWeight.Normal,
                                        color = if (filterCategoryId == cat.id) c.accent else c.text
                                    )
                                },
                                onClick = {
                                    catMenuExpanded = false
                                    onFilterCategoryChange(cat.id)
                                },
                                modifier = Modifier.testTag("expense_filter_${cat.id}")
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "بدون دسته",
                                    fontWeight = if (filterCategoryId == "__none__") FontWeight.Bold else FontWeight.Normal,
                                    color = if (filterCategoryId == "__none__") c.accent else c.text
                                )
                            },
                            onClick = {
                                catMenuExpanded = false
                                onFilterCategoryChange("__none__")
                            },
                            modifier = Modifier.testTag("expense_filter_none")
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clickable { onShowVoidedChange(!showVoided) }
                    .testTag("crud_show_voided_toggle")
            ) {
                StayarCheckbox(
                    checked = showVoided,
                    onCheckedChange = onShowVoidedChange,
                    contentDescription = "نمایش باطل‌شده‌ها"
                )
                Text(
                    text = "نمایش باطل‌شده‌ها",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = c.textDim
                )
            }
        }
    }
}

@Composable
fun CrudTotalsBanner(
    icon: ImageVector,
    label: String,
    rowCount: Int,
    totalAmount: Long,
    isCredit: Boolean,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val privacyMode = LocalPrivacyMode.current
    val amountColor: Color = if (isCredit) c.credit else c.debit
    val arrow = if (isCredit) "↑" else "↓"
    val formatted = if (privacyMode) "•••" else "$arrow ${ExactMath.formatMoneyFa(totalAmount)}"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = c.bgElev,
        border = BorderStroke(1.dp, c.border),
        modifier = Modifier
            .fillMaxWidth()
            .stayarStaggerAppear(key = "crud_totals_$label", index = 1)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = c.bgElev2,
                        border = BorderStroke(1.dp, c.border),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = c.text,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    StayarCounterRoll(value = rowCount) { cnt ->
                        Text(
                            text = "$label (${ExactMath.toFaDigits(cnt)} ردیف)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = c.textDim,
                            lineHeight = 20.sp
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (trailingActionLabel != null && onTrailingAction != null) {
                        Surface(
                            onClick = onTrailingAction,
                            shape = RoundedCornerShape(999.dp),
                            color = c.bgElev,
                            border = BorderStroke(1.dp, c.borderStrong),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("expense_manage_categories_btn")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = trailingActionLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = c.text
                                )
                            }
                        }
                    }
                    AnimatedContent(
                        targetState = formatted,
                        transitionSpec = {
                            if (a11y.reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                            else fadeIn(tween(180, easing = StayarMotionEasing)) togetherWith fadeOut(tween(130))
                        },
                        label = "crud_totals_amount"
                    ) { txt ->
                        Text(
                            text = txt,
                            style = NumericTextStyle.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = amountColor,
                            maxLines = 1
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(c.lineFinal)
            )
        }
    }
}
