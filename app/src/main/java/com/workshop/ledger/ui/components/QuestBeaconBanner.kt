package com.workshop.ledger.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarGradients
import com.workshop.ledger.ui.theme.StayarMotionEasing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestBeaconBanner(
    stepIndex: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    onSkipStep: (() -> Unit)? = null,
    isStepVerified: Boolean = false,
    onDeclinePermanently: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val steps = DomainConstants.OB_STEPS
    val step = steps.getOrNull(stepIndex) ?: return
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    var tipExpanded by remember(step.step) { mutableStateOf(false) }

    val pulseRadius: Float = if (a11y.reduceMotion) {
        0.92f
    } else {
        val pulseTransition = rememberInfiniteTransition(label = "quest_beacon_pulse")
        val animated by pulseTransition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "beacon_ring"
        )
        animated
    }

    val goldColor = if (c.isSunMode) c.text else c.brandGold

    StayarCard(
        showBlueprintCorner = true,
        cornerVariant = HeroCornerVariant.BLUEPRINT,
        startStripeColor = goldColor,
        borderColor = if (c.isSunMode) c.borderStrong else c.brandGold,
        backgroundBrush = StayarGradients.heroBannerBrush(c),
        modifier = modifier
            .fillMaxWidth()
            .testTag("quest_beacon_banner")
    ) {
        // 1. Header: ProgressRing + Step badge & title + Pulse Beacon + Close button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StayarProgressRing(
                progress = (stepIndex + 1).toFloat() / steps.size.toFloat(),
                size = 40.dp,
                strokeWidth = 3.5.dp,
                toneColor = goldColor,
                centerLabel = ExactMath.toFaDigits(step.step)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                FlowRow(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (c.isSunMode) c.bgElev2 else c.warnTint,
                        border = BorderStroke(1.dp, if (c.isSunMode) c.borderStrong else c.warnBorder)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Canvas(modifier = Modifier.size(10.dp)) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val maxR = size.minDimension / 2f
                                drawCircle(
                                    color = goldColor.copy(alpha = 0.35f),
                                    radius = maxR * pulseRadius,
                                    center = center,
                                    style = Stroke(width = 1.5.dp.toPx())
                                )
                                drawCircle(
                                    color = goldColor,
                                    radius = maxR * 0.48f,
                                    center = center
                                )
                            }
                            Text(
                                text = "گام ${ExactMath.toFaDigits(step.step)} از ۱۲",
                                style = NumericTextStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold),
                                color = goldColor
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = c.bgElev2,
                        border = BorderStroke(1.dp, c.border)
                    ) {
                        Text(
                            text = "آزمایشی",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.textDim,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isStepVerified) c.creditTint else c.bgElev2,
                        border = BorderStroke(1.dp, if (isStepVerified) c.creditBorder else c.borderStrong),
                        modifier = Modifier.testTag("quest_beacon_status")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            if (isStepVerified) {
                                Icon(
                                    imageVector = StayarIcons.Check,
                                    contentDescription = null,
                                    tint = c.credit,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                            }
                            Text(
                                text = if (isStepVerified) "انجام شد" else "در انتظار انجام",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isStepVerified) c.credit else c.textDim
                            )
                        }
                    }
                }

                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(a11y.minTouchTarget)
                    .testTag("quest_beacon_dismiss")
            ) {
                Icon(
                    imageVector = StayarIcons.Close,
                    contentDescription = "بستن موقت تور",
                    tint = c.textDim
                )
            }
        }

        // 2. 12-dot Bauhaus step strip (`tour-step-dots`)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { idx, _ ->
                val isCur = idx == stepIndex
                val isDone = idx < stepIndex || (isCur && isStepVerified)
                val dotW by animateDpAsState(
                    targetValue = if (isCur) 18.dp else 6.dp,
                    animationSpec = if (a11y.reduceMotion) snap() else tween(220, easing = StayarMotionEasing),
                    label = "tour_dot_w_$idx"
                )
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(dotW)
                        .clip(CircleShape)
                        .background(
                            when {
                                isCur -> goldColor
                                isDone -> c.credit
                                else -> c.borderStrong
                            }
                        )
                )
            }
        }

        // 3. Task summary & expandable dashed tip subcard
        Text(
            text = step.summary,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = c.text
        )

        if (step.tip.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { tipExpanded = !tipExpanded }
                    .padding(horizontal = 4.dp, vertical = 3.dp)
                    .testTag("quest_beacon_tip_toggle")
            ) {
                Text(
                    text = if (tipExpanded) "پنهان کردن نکته" else "نکته راهنما",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.accent
                )
                Icon(
                    imageVector = if (tipExpanded) StayarIcons.ArrowDropUp else StayarIcons.ArrowDropDown,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            AnimatedVisibility(visible = tipExpanded) {
                StayarSubCard(
                    isDashed = true,
                    borderColor = goldColor,
                    startStripeColor = goldColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = step.tip,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = c.textDim
                    )
                }
            }
        }

        // 4. Footer controls
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            if (onDeclinePermanently != null) {
                TextButton(
                    onClick = onDeclinePermanently,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier
                        .heightIn(min = a11y.minTouchTarget)
                        .testTag("quest_beacon_decline")
                ) {
                    Text(
                        text = "عدم نمایش مجدد",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.textMute
                    )
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                if (onSkipStep != null && stepIndex + 1 < steps.size && !isStepVerified) {
                    StayarChipButton(
                        onClick = onSkipStep,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("quest_beacon_skip")
                    ) {
                        Text("رد کردن", color = c.textDim, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                    }
                }

                if (stepIndex > 0) {
                    StayarChipButton(
                        onClick = onPrev,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("quest_beacon_prev")
                    ) {
                        Text("قبلی", color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                StayarGradientButton(
                    onClick = onNext,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("quest_beacon_next")
                ) {
                    Text(
                        text = if (stepIndex + 1 >= steps.size) "پایان تور" else "گام بعدی ←",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
