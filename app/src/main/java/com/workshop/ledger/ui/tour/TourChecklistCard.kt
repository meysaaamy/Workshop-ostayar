package com.workshop.ledger.ui.tour

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.TourState
import com.workshop.ledger.ui.components.StayarAnimatedBar
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarCounterRoll
import com.workshop.ledger.ui.components.StayarExpandableSection
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.StayarProgressRing
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle

@Composable
fun StayarTourChecklistCard(
    compactOnToday: Boolean,
    tourState: TourState,
    verifiedSteps: Set<Int>,
    onToggleCollapse: () -> Unit,
    onDismiss: (() -> Unit)?,
    onStartStep: (stepIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val doneCount = verifiedSteps.size.coerceIn(0, StayarTourCatalog.TOTAL_TOUR_STEPS)
    if (compactOnToday && (tourState.checklistDismissed || doneCount >= StayarTourCatalog.TOTAL_TOUR_STEPS)) {
        return
    }

    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val isCollapsed = tourState.checklistCollapsed
    val progress = doneCount.toFloat() / StayarTourCatalog.TOTAL_TOUR_STEPS.toFloat()
    val gold = if (c.isSunMode) c.text else c.brandGold
    val toneColor = if (doneCount >= StayarTourCatalog.TOTAL_TOUR_STEPS) c.credit else gold

    val visibleSteps = if (compactOnToday) {
        val pending = StayarTourCatalog.STEPS.filter { it.stepNumber !in verifiedSteps }
        val completed = StayarTourCatalog.STEPS.filter { it.stepNumber in verifiedSteps }
        (pending + completed).take(4)
    } else {
        StayarTourCatalog.STEPS
    }

    StayarCard(
        startStripeColor = toneColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (compactOnToday) "today_checklist_card" else "guide_checklist_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleCollapse)
                    .padding(vertical = 2.dp)
                    .testTag("checklist_toggle_btn")
            ) {
                StayarProgressRing(
                    progress = progress,
                    size = 42.dp,
                    strokeWidth = 4.dp,
                    toneColor = toneColor,
                    centerLabel = "${ExactMath.toFaDigits(doneCount)}/۱۲"
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "چک‌لیست مأموریت‌های یادگیری",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = c.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "با لمس هر مأموریت، مستقیم در محیط آزمایشی تمرین کنید",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = c.textDim,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onToggleCollapse,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("checklist_collapse_icon_btn")
            ) {
                Icon(
                    imageVector = if (isCollapsed) StayarIcons.ChevronDown else StayarIcons.ArrowDropUp,
                    contentDescription = if (isCollapsed) "باز کردن چک‌لیست" else "جمع کردن چک‌لیست",
                    tint = c.textDim,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (compactOnToday && onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("checklist_dismiss_btn")
                ) {
                    Icon(
                        imageVector = StayarIcons.Close,
                        contentDescription = "بستن چک‌لیست",
                        tint = c.textDim,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        StayarAnimatedBar(
            fraction = progress,
            fillColor = toneColor,
            trackColor = c.bgElev2,
            height = 6.dp,
            border = BorderStroke(0.8.dp, c.border)
        )

        StayarExpandableSection(visible = !isCollapsed) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                visibleSteps.forEachIndexed { rowIdx, step ->
                    val done = step.stepNumber in verifiedSteps
                    val rowBg by animateColorAsState(
                        targetValue = if (done) c.creditTint.copy(alpha = 0.45f) else c.bgElev2,
                        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                        label = "chk_row_bg_${step.index}"
                    )
                    val rowAlpha by animateFloatAsState(
                        targetValue = if (done) 0.88f else 1f,
                        animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                        label = "chk_row_alpha_${step.index}"
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = rowBg,
                        border = BorderStroke(1.dp, if (done) c.creditBorder else c.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .stayarStaggerAppear(key = "chk_${visibleSteps.size}_$compactOnToday", index = rowIdx)
                            .graphicsLayer { alpha = rowAlpha }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (done) c.credit else c.bgElev)
                            ) {
                                if (done) {
                                    Icon(
                                        imageVector = StayarIcons.Check,
                                        contentDescription = "تکمیل‌شده",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                } else {
                                    Text(
                                        text = ExactMath.toFaDigits(step.stepNumber),
                                        style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold),
                                        color = c.text
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = c.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!compactOnToday) {
                                    Text(
                                        text = step.task,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = c.textDim
                                    )
                                }
                            }

                            Surface(
                                onClick = { onStartStep(step.index) },
                                shape = RoundedCornerShape(999.dp),
                                color = if (done) c.bgElev else c.primaryBg,
                                border = BorderStroke(1.dp, if (done) c.borderStrong else c.primaryBg),
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .testTag("checklist_start_${step.stepNumber}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = if (done) "تکرار" else "انجام بده",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = if (done) c.text else c.primaryInk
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
