package com.workshop.ledger.ui.tour

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarEmblem
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.WorkshopIllustKind
import com.workshop.ledger.ui.components.WorkshopIllustration
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TourCompletionMedalDialog(
    inSandbox: Boolean,
    onStayInSandbox: () -> Unit,
    onExitSandbox: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val gold = if (c.isSunMode) c.text else c.brandGold

    val haloRotState: State<Float>
    val sparkleAlphaState: State<Float>
    if (a11y.reduceMotion) {
        haloRotState = remember { mutableFloatStateOf(0f) }
        sparkleAlphaState = remember { mutableFloatStateOf(1f) }
    } else {
        val infinite = rememberInfiniteTransition(label = "medal_celebration")
        haloRotState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "medal_halo_rot"
        )
        sparkleAlphaState = infinite.animateFloat(
            initialValue = 0.4f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100),
                repeatMode = RepeatMode.Reverse
            ),
            label = "medal_sparkle_alpha"
        )
    }

    Dialog(onDismissRequest = onStayInSandbox) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = c.bgElev,
            border = BorderStroke(2.dp, gold),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .stayarStaggerAppear(key = "tour_medal_dialog", index = 0, slideYDp = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(width = 152.dp, height = 114.dp)
                ) {
                    // Rotating sunburst halo (`medal-halo`)
                    Canvas(
                        modifier = Modifier
                            .size(104.dp)
                            .graphicsLayer { rotationZ = haloRotState.value }
                    ) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                listOf(
                                    gold.copy(alpha = 0.35f),
                                    Color.Transparent,
                                    gold.copy(alpha = 0.25f),
                                    Color.Transparent,
                                    gold.copy(alpha = 0.35f)
                                )
                            )
                        )
                        drawCircle(
                            color = gold.copy(alpha = 0.4f),
                            radius = size.minDimension / 2f - 2.dp.toPx(),
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(90.dp)
                            .clip(CircleShape)
                            .background(if (c.isSunMode) c.bgElev2 else c.warnTint)
                    )
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = sparkleAlphaState.value }
                    ) {
                        val s = size.minDimension / 114f
                        fun starPath(cx: Float, cy: Float, r: Float): Path = Path().apply {
                            moveTo(cx, cy - r)
                            lineTo(cx + r * 0.28f, cy - r * 0.28f)
                            lineTo(cx + r, cy)
                            lineTo(cx + r * 0.28f, cy + r * 0.28f)
                            lineTo(cx, cy + r)
                            lineTo(cx - r * 0.28f, cy + r * 0.28f)
                            lineTo(cx - r, cy)
                            lineTo(cx - r * 0.28f, cy - r * 0.28f)
                            close()
                        }
                        drawPath(starPath(20f * s, 22f * s, 8.5f * s), color = gold)
                        drawPath(starPath(130f * s, 20f * s, 7f * s), color = if (c.isSunMode) c.text else c.creditBorder)
                        drawCircle(gold, radius = 3.8f * s, center = Offset(126f * s, 88f * s))
                        drawCircle(c.primaryBg, radius = 3.2f * s, center = Offset(24f * s, 86f * s))
                    }
                    WorkshopIllustration(kind = WorkshopIllustKind.MEDAL, size = 88.dp)
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (c.isSunMode) c.bgElev2 else c.warnTint,
                    border = BorderStroke(1.dp, if (c.isSunMode) c.borderStrong else c.warnBorder)
                ) {
                    Text(
                        text = "۱۲ از ۱۲ مأموریت تکمیل شد",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = gold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = "مدال مهارت اوستاکار!",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "شما هر ۱۲ مأموریت عملی استایار را با موفقیت انجام دادید و آماده مدیریت حرفه‌ای دفتر کارگاه هستید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textDim,
                    textAlign = TextAlign.Center
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("حضور و ماتریس", "ثبت سریع مالی", "سلامت داده", "تسویه و چاپ A4").forEachIndexed { idx, skill ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = c.bgElev2,
                            border = BorderStroke(1.dp, c.borderStrong),
                            modifier = Modifier.stayarStaggerAppear(key = "medal_skill", index = idx)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = StayarIcons.Check,
                                    contentDescription = null,
                                    tint = c.credit,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = skill,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = c.text
                                )
                            }
                        }
                    }
                }

                StayarDoubleRuleDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StayarChipButton(
                        onClick = onStayInSandbox,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirm_dialog_cancel")
                    ) {
                        Text(
                            text = if (inSandbox) "تمرین بیشتر" else "بستن",
                            color = c.text,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp
                        )
                    }
                    if (inSandbox) {
                        StayarGradientButton(
                            onClick = onExitSandbox,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("confirm_dialog_ok")
                        ) {
                            StayarEmblem(size = 18.dp, inkSaver = true)
                            Spacer(Modifier.width(5.dp))
                            Text("خروج از حالت آزمایشی", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                        }
                    }
                }
            }
        }
    }
}
