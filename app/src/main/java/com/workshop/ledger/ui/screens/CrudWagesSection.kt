package com.workshop.ledger.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.DomainWage
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarEmptyState
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.StayarPersonAvatar
import com.workshop.ledger.ui.components.WorkshopIllustKind
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalPrivacyMode
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.crudWagesListItems(
    wageWorkers: List<WageWorkerItem>,
    projectName: String,
    query: String,
    normalizedQuery: String,
    staggerEnabled: Boolean,
    onAddWageForUser: (DomainUser) -> Unit,
    onEditWage: (DomainWage) -> Unit,
    onVoidWage: (DomainWage) -> Unit,
    onRestoreWage: (String) -> Unit,
    onClearSearch: () -> Unit
) {
    if (wageWorkers.isEmpty()) {
        item(key = "crud_empty_wages", contentType = "crud_empty") {
            if (normalizedQuery.isNotEmpty()) {
                CrudEmptySearchCard(query = query, onClear = onClearSearch)
            } else {
                StayarEmptyState(
                    kind = WorkshopIllustKind.RULER,
                    title = "نرخ دستمزدی ثبت نشده است",
                    hint = "نرخ روزانه شاگردان و تاریخ شروع اعمال آن را وارد کنید."
                )
            }
        }
        return
    }

    itemsIndexed(
        items = wageWorkers,
        key = { _, entry -> "wage_${entry.user.id}" },
        contentType = { _, _ -> "crud_wage_worker" }
    ) { idx, entry ->
        val c = LocalStayarColors.current
        val a11y = LocalStayarA11y.current
        val privacyMode = LocalPrivacyMode.current
        val todayIso = remember { JalaliCalendar.todayGregIso() }
        val u = entry.user
        val timelineWages = entry.timelineWages
        val activeWage = entry.activeWage

        val roleColor = if (u.type == "apprentice") c.roleApprentice else c.roleCustom
        val roleLabel = if (u.type == "apprentice") "شاگرد" else "سایر"
        val roleIcon = if (u.type == "apprentice") StayarIcons.Wrench else StayarIcons.BadgeCustom

        StayarCard(
            modifier = Modifier
                .fillMaxWidth()
                .stayarStaggerAppear(key = "wages_list", index = idx, enabled = staggerEnabled),
            startStripeColor = roleColor
        ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StayarPersonAvatar(
                            name = u.name,
                            userType = u.type,
                            size = 44.dp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = u.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.text
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = c.bgElev,
                                border = BorderStroke(1.dp, roleColor)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = roleIcon,
                                        contentDescription = null,
                                        tint = roleColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = roleLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = roleColor
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        onClick = { onAddWageForUser(u) },
                        shape = RoundedCornerShape(999.dp),
                        color = c.bgElev,
                        border = BorderStroke(1.dp, c.borderStrong),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("wage_add_for_${u.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = StayarIcons.Add,
                                contentDescription = null,
                                tint = c.text,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "تغییر نرخ",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.text
                            )
                        }
                    }
                }

                if (activeWage != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = c.creditTint,
                        border = BorderStroke(1.dp, c.creditBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = c.bgElev.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, c.creditBorder)
                            ) {
                                Text(
                                    text = "نرخ فعال فعلی",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = c.credit,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "از ${JalaliCalendar.formatJalaliDisplay(activeWage.effectiveDate)} · $projectName",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textDim
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (privacyMode) "•••" else ExactMath.formatMoneyFa(activeWage.rate),
                                    style = NumericTextStyle.copy(
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = c.text
                                )
                                Surface(
                                    onClick = { onEditWage(activeWage) },
                                    shape = RoundedCornerShape(999.dp),
                                    color = c.bgElev,
                                    border = BorderStroke(1.dp, c.borderStrong),
                                    modifier = Modifier.heightIn(min = 38.dp)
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
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.bgElev2,
                        border = BorderStroke(1.dp, c.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "نرخ فعال فعلی ثبت نشده است — با «تغییر نرخ» مقدار اولیه را ثبت کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textDim,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Text(
                    text = "خط زمانی تغییر نرخ (${ExactMath.toFaDigits(timelineWages.size)} ثبت)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = c.textDim
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    timelineWages.forEach { w ->
                        key(w.id) {
                            val isVoided = w.voidedAt != null
                            val isActive = !isVoided && w.id == activeWage?.id
                            val isFuture = !isVoided && w.effectiveDate > todayIso
                            val (statusText, statusColor) = when {
                                isVoided -> "باطل‌شده" to c.danger
                                isActive -> "فعال" to c.creditBorder
                                isFuture -> "آینده" to c.warn
                                else -> "قبلی" to c.borderStrong
                            }
                            val statusTextColor = when {
                                isVoided -> c.danger
                                isActive -> c.credit
                                isFuture -> c.warn
                                else -> c.textDim
                            }
                            val rowAlpha by animateFloatAsState(
                                targetValue = if (isVoided) 0.68f else 1f,
                                animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                                label = "wage_row_alpha_${w.id}"
                            )
                            val animDotColor by animateColorAsState(
                                targetValue = statusColor,
                                animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                                label = "wage_dot_color_${w.id}"
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                                    .graphicsLayer { alpha = rowAlpha },
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TimelineRailDot(
                                    dotColor = animDotColor,
                                    lineColor = c.borderStrong
                                )

                                Surface(
                                    onClick = { if (!isVoided) onEditWage(w) },
                                    enabled = !isVoided,
                                    shape = RoundedCornerShape(14.dp),
                                    color = c.bgElev,
                                    border = BorderStroke(1.dp, if (isActive) c.creditBorder else c.border),
                                    modifier = Modifier.weight(1f)
                                ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = JalaliCalendar.formatJalaliDisplay(w.effectiveDate),
                                            style = NumericTextStyle.copy(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = c.text,
                                            textDecoration = if (isVoided) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = c.bgElev,
                                            border = BorderStroke(1.dp, statusColor)
                                        ) {
                                            Text(
                                                text = statusText,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = statusTextColor,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = projectName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textDim
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (privacyMode) "•••" else ExactMath.formatMoneyFa(w.rate),
                                            style = NumericTextStyle.copy(
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = c.text,
                                            textDecoration = if (isVoided) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                        if (isVoided) {
                                            StayarChipButton(
                                                onClick = { onRestoreWage(w.id) },
                                                borderColor = c.accent,
                                                contentColor = c.accent,
                                                modifier = Modifier.testTag("crud_restore_${w.id}")
                                            ) {
                                                Icon(
                                                    imageVector = StayarIcons.Undo,
                                                    contentDescription = null,
                                                    tint = c.accent,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = "بازیابی",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = c.accent
                                                )
                                            }
                                        } else {
                                            var menuExpanded by remember { mutableStateOf(false) }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    onClick = { onEditWage(w) },
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = c.bgElev,
                                                    border = BorderStroke(1.dp, c.borderStrong),
                                                    modifier = Modifier
                                                        .heightIn(min = 38.dp)
                                                        .testTag("crud_edit_${w.id}")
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
                                                Box {
                                                    Surface(
                                                        onClick = { menuExpanded = true },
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
                                                    DropdownMenu(
                                                        expanded = menuExpanded,
                                                        onDismissRequest = { menuExpanded = false }
                                                    ) {
                                                        DropdownMenuItem(
                                                            text = { Text("ویرایش نرخ", color = c.text) },
                                                            leadingIcon = {
                                                                Icon(StayarIcons.Edit, contentDescription = null, tint = c.text, modifier = Modifier.size(18.dp))
                                                            },
                                                            onClick = {
                                                                menuExpanded = false
                                                                onEditWage(w)
                                                            }
                                                        )
                                                        DropdownMenuItem(
                                                            text = { Text("ابطال رکورد", color = c.danger) },
                                                            leadingIcon = {
                                                                Icon(StayarIcons.Ban, contentDescription = null, tint = c.danger, modifier = Modifier.size(18.dp))
                                                            },
                                                            onClick = {
                                                                menuExpanded = false
                                                                onVoidWage(w)
                                                            },
                                                            modifier = Modifier.testTag("crud_void_${w.id}")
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
                }
            }
        }
    }
}

@Composable
private fun TimelineRailDot(
    dotColor: Color,
    lineColor: Color
) {
    Box(
        modifier = Modifier
            .width(18.dp)
            .fillMaxHeight(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = size.width / 2f
            drawLine(
                color = lineColor,
                start = Offset(cx, 0f),
                end = Offset(cx, size.height),
                strokeWidth = 2.dp.toPx()
            )
            drawCircle(
                color = dotColor,
                radius = 4.5.dp.toPx(),
                center = Offset(cx, size.height / 2f)
            )
        }
    }
}
