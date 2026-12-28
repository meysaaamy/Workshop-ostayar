package com.workshop.ledger.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.workshop.ledger.ui.icons.StayarIcons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.DomainHoliday
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.Rational
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.StayarPersonAvatar
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarMotionEasing
import java.math.BigInteger

@Composable
fun AttendanceMatrixCard(
    activeUsers: List<DomainUser>,
    matrixDates: List<String>,
    effectiveEntryFor: (dateIso: String, userId: String) -> Pair<String, Int>?,
    draftKeys: Set<Pair<String, String>>,
    customHolidays: List<DomainHoliday>,
    hourlyTarget: Triple<String, String, Pair<String, Int>>?,
    initialHourlyNote: String,
    overtimeFactor: Rational,
    absentPenalty: Rational,
    baseHalfHours: Int,
    onCycleCell: (dateIso: String, userId: String, userName: String) -> Unit,
    onOpenHourlyInline: (userId: String, userName: String, dateIso: String, initialHh: Int) -> Unit,
    onDismissHourlyInline: () -> Unit,
    onSaveHourlyInline: (userId: String, dateIso: String, halfHours: Int, note: String) -> Unit,
    onInspectUser: (DomainUser) -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    StayarCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = if (a11y.reduceMotion) snap() else spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionIconBadge(
                icon = StayarIcons.Calendar,
                contentDescription = "جدول حضور و غیاب",
                tone = SectionBadgeTone.GOLD,
                size = 34.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "جدول سریع حضور و غیاب",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text
                )
                Text(
                    text = "لمس خانه: چرخش (خالی ← حاضر ← نصفه ← غایب ← خالی) • تغییرات ابتدا به پیش‌نویس می‌روند",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textDim
                )
            }
        }
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MatrixLegendChip(label = "حاضر", color = c.accent)
            MatrixLegendChip(label = "نصفه", color = c.attHalf)
            MatrixLegendChip(label = "ساعتی", color = c.attHours)
            MatrixLegendChip(label = "غایب", color = c.danger)
            MatrixLegendChip(label = "پیش‌نویس", color = c.warn)
        }
        StayarDoubleRuleDivider()
        AnimatedVisibility(
            visible = hourlyTarget != null,
            enter = if (a11y.reduceMotion) EnterTransition.None else (fadeIn(tween(220)) + expandVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))),
            exit = if (a11y.reduceMotion) ExitTransition.None else (fadeOut(tween(150)) + shrinkVertically(tween(200)))
        ) {
            hourlyTarget?.let { (uid, uname, dateAndHh) ->
                StayarSubCard(
                    borderColor = c.accent.copy(alpha = 0.55f),
                    startStripeColor = c.accent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تنظیم ساعت دقیق — $uname",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.text
                            )
                            Text(
                                text = JalaliCalendar.formatJalaliVerbose(dateAndHh.first),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim
                            )
                        }
                        IconButton(
                            onClick = onDismissHourlyInline,
                            modifier = Modifier.size(a11y.minTouchTarget)
                        ) {
                            Icon(
                                imageVector = StayarIcons.Close,
                                contentDescription = "بستن تنظیم ساعت",
                                tint = c.textDim
                            )
                        }
                    }
                    InlineHourlyAttendancePanel(
                        initialHalfHours = dateAndHh.second,
                        initialNote = initialHourlyNote,
                        overtimeFactor = overtimeFactor,
                        absentPenalty = absentPenalty,
                        baseHalfHours = baseHalfHours,
                        useDraftMode = true,
                        onSave = { hh, note ->
                            onSaveHourlyInline(uid, dateAndHh.first, hh, note)
                        }
                    )
                }
            }
        }
        val hScroll = rememberScrollState()
        Column(modifier = Modifier.horizontalScroll(hScroll)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                Text(
                    text = "نام شخص",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = c.text,
                    modifier = Modifier.width(126.dp)
                )
                matrixDates.forEach { d ->
                    val jalShort = JalaliCalendar.formatJalaliDisplay(d).drop(5)
                    val isHol = JalaliCalendar.isHolidayOrFriday(d, customHolidays)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(96.dp)
                    ) {
                        Text(
                            text = jalShort,
                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = if (isHol) c.debit else c.text,
                            textAlign = TextAlign.Center
                        )
                        if (isHol) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(c.debit)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = c.borderStrong)

            activeUsers.forEach { u ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .width(126.dp)
                            .clickable { onInspectUser(u) }
                            .padding(end = 6.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        StayarPersonAvatar(
                            name = u.name,
                            userType = u.type,
                            size = 24.dp
                        )
                        Text(
                            text = u.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    matrixDates.forEach { d ->
                        val entry = effectiveEntryFor(d, u.id)
                        val kind = entry?.first
                        val hh = entry?.second ?: 0
                        val isDraft = (d to u.id) in draftKeys
                        val targetBg = when (kind) {
                            null, "CLEAR" -> c.bgElev2
                            "ABSENT" -> c.danger
                            "HALF" -> c.attHalf
                            "HOURS" -> c.attHours
                            else -> c.accent
                        }
                        val cellFg = when (kind) {
                            null, "CLEAR" -> c.textMute
                            "ABSENT" -> Color.White
                            "HALF" -> c.onAttHalf
                            "HOURS" -> c.onAttHours
                            else -> c.onAccent
                        }
                        val cellBg by animateColorAsState(
                            targetValue = targetBg,
                            animationSpec = if (a11y.reduceMotion) snap() else tween(200, easing = StayarMotionEasing),
                            label = "matrix_cell_bg"
                        )
                        val hasEntry = kind != null && kind != "CLEAR"
                        val cellScale by animateFloatAsState(
                            targetValue = if (hasEntry || a11y.reduceMotion) 1f else 0.95f,
                            animationSpec = if (a11y.reduceMotion) snap() else spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
                            label = "matrix_cell_scale"
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                            modifier = Modifier.width(96.dp)
                        ) {
                            Surface(
                                onClick = { onCycleCell(d, u.id, u.name) },
                                shape = RoundedCornerShape(8.dp),
                                color = cellBg,
                                border = BorderStroke(if (isDraft) 2.dp else 1.dp, if (isDraft) c.warn else c.borderStrong),
                                modifier = Modifier
                                    .size(a11y.minTouchTarget.coerceAtLeast(48.dp))
                                    .graphicsLayer(scaleX = cellScale, scaleY = cellScale)
                                    .testTag("matrix_cell_${u.id}_$d")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    AnimatedContent(
                                        targetState = kind to hh,
                                        transitionSpec = {
                                            StayarMotion.popEnter(a11y.reduceMotion) togetherWith StayarMotion.popExit(a11y.reduceMotion)
                                        },
                                        label = "matrix_cell_state"
                                    ) { (animKind, animHh) ->
                                        when (animKind) {
                                            "FULL" -> Icon(
                                                imageVector = StayarIcons.Check,
                                                contentDescription = "حاضر",
                                                tint = cellFg,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            "HALF" -> Text(
                                                text = "½",
                                                style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                                                color = cellFg
                                            )
                                            "ABSENT" -> Icon(
                                                imageVector = StayarIcons.Close,
                                                contentDescription = "غایب",
                                                tint = cellFg,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            "HOURS" -> {
                                                val hStr = Rational.of(BigInteger.valueOf(animHh.toLong()), ExactMath.B2).toDecimalString(1)
                                                Text(
                                                    text = "${ExactMath.toFaDigits(hStr)}س",
                                                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                                    color = cellFg
                                                )
                                            }
                                            else -> Text(
                                                text = "—",
                                                style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                                color = cellFg
                                            )
                                        }
                                    }
                                    if (isDraft) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(3.dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(c.warn)
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = {
                                    onOpenHourlyInline(
                                        u.id,
                                        u.name,
                                        d,
                                        if (kind == "HOURS") hh else baseHalfHours
                                    )
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(c.bgElev2, RoundedCornerShape(8.dp))
                            ) {
                                Icon(
                                    imageVector = StayarIcons.AccessTime,
                                    contentDescription = "تنظیم ساعت دقیق",
                                    tint = c.textDim,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = c.border)
            }
        }
    }
}

@Composable
private fun MatrixLegendChip(label: String, color: Color) {
    val c = LocalStayarColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .background(c.bgElev2, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = c.textDim
        )
    }
}
