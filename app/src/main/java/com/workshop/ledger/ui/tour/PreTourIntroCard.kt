package com.workshop.ledger.ui.tour

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.WorkshopIllustKind
import com.workshop.ledger.ui.components.WorkshopIllustration
import com.workshop.ledger.ui.components.rememberStayarFloatOffsetDp
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import kotlinx.coroutines.launch

@Immutable
data class PreTourIntroSlide(
    val title: String,
    val body: String,
    val illustKind: WorkshopIllustKind
)

internal val PRE_TOUR_INTRO_SLIDES: List<PreTourIntroSlide> = listOf(
    PreTourIntroSlide(
        title = "ثبت حضور و کارکرد در چند ثانیه",
        body = "وضعیت کارگران را سریع ثبت کنید و هر اشتباه را تا ۷ ثانیه با یک دکمه برگردانید.",
        illustKind = WorkshopIllustKind.STAMP
    ),
    PreTourIntroSlide(
        title = "دفتر خرج و پرداخت دقیق و شفاف",
        body = "هزینه‌های کارگاه، مساعده‌ها و تسویه نهایی را با حساب دقیق تومان نگه دارید.",
        illustKind = WorkshopIllustKind.LEDGER
    ),
    PreTourIntroSlide(
        title = "محیط تمرین امن، بدون تغییر اطلاعات واقعی",
        body = "پیش از شروع کار اصلی، همه چیز را با خیال راحت روی یک کارگاه آزمایشی امتحان کنید.",
        illustKind = WorkshopIllustKind.TOUR_COMPASS
    )
)

/**
 * Calm, swipeable 3-card value-proposition intro shown before launching the interactive tour.
 * Supports RTL paging, Dark/Sun modes, 130% text scaling without clipping, and instant Skip on every card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreTourIntroCard(
    onStartQuickTour: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    initialPage: Int = 0
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val scope = rememberCoroutineScope()
    val slideCount = PRE_TOUR_INTRO_SLIDES.size
    val safeInitial = initialPage.coerceIn(0, slideCount - 1)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { slideCount })
    val accentBorder = if (c.isSunMode) c.text else c.brandGold
    val floatY = rememberStayarFloatOffsetDp(enabled = true, amplitudeDp = 2.0f, durationMs = 2400)
    val isLastPage = pagerState.currentPage == slideCount - 1

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = c.bgElev,
        border = BorderStroke(2.dp, accentBorder),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .stayarStaggerAppear(key = "first_launch_chooser", index = 0)
            .testTag("pre_tour_intro_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: welcome title + step counter badge + persistent Skip button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (c.isSunMode) c.bgElev2 else c.warnTint,
                    border = BorderStroke(1.dp, if (c.isSunMode) c.borderStrong else c.warnBorder)
                ) {
                    Text(
                        text = "${ExactMath.toFaDigits(pagerState.currentPage + 1)} از ${ExactMath.toFaDigits(slideCount)}",
                        style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold),
                        color = accentBorder,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = "به اوستاغلام خوش آمدید",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = c.text,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onSkip,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = a11y.minTouchTarget)
                        .testTag("pre_tour_skip_btn")
                ) {
                    Text(
                        text = "رد کردن",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = c.textDim
                    )
                }
            }

            // Swipeable 3-card value-proposition pager (wraps height cleanly at 130% text scale)
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pre_tour_pager")
            ) { pageIndex ->
                val slide = PRE_TOUR_INTRO_SLIDES[pageIndex]
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = c.bgElev2,
                    border = BorderStroke(a11y.cardBorderWidth, c.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pre_tour_slide_$pageIndex")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WorkshopIllustration(
                            kind = slide.illustKind,
                            size = 52.dp,
                            modifier = Modifier.offset(y = if (pageIndex == 2) floatY else 0.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = slide.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    lineHeight = 22.sp
                                ),
                                color = c.text
                            )
                            Text(
                                text = slide.body,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    lineHeight = 20.sp
                                ),
                                color = c.textDim
                            )
                        }
                    }
                }
            }

            // Progress dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(slideCount) { idx ->
                    val active = pagerState.currentPage == idx
                    val dotLabel = "کارت ${ExactMath.toFaDigits(idx + 1)} از ${ExactMath.toFaDigits(slideCount)}"
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(role = Role.Tab) {
                                scope.launch {
                                    if (a11y.reduceMotion) pagerState.scrollToPage(idx)
                                    else pagerState.animateScrollToPage(idx)
                                }
                            }
                            .semantics { contentDescription = dotLabel }
                            .testTag("pre_tour_dot_$idx")
                    ) {
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .width(if (active) 22.dp else 7.dp)
                                .clip(CircleShape)
                                .background(if (active) accentBorder else c.borderStrong)
                        )
                    }
                }
            }

            // Actions: slide navigation on cards 1-2, two clear choices on card 3
            if (isLastPage) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StayarGradientButton(
                        onClick = onStartQuickTour,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = a11y.minTouchTarget)
                            .testTag("first_launch_tour")
                    ) {
                        Icon(
                            imageVector = StayarIcons.Explore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "شروع آموزش ۲ دقیقه‌ای (۴ گام اول)",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                    StayarChipButton(
                        onClick = onSkip,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = a11y.minTouchTarget)
                            .testTag("first_launch_sample")
                    ) {
                        Text(
                            text = "فعلاً خودم کار را شروع می‌کنم",
                            color = c.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    if (pagerState.currentPage > 0) {
                        StayarChipButton(
                            onClick = {
                                scope.launch {
                                    val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                    if (a11y.reduceMotion) pagerState.scrollToPage(prev)
                                    else pagerState.animateScrollToPage(prev)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = a11y.minTouchTarget)
                                .testTag("pre_tour_prev_btn")
                        ) {
                            Text(
                                text = "قبلی",
                                color = c.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                    StayarGradientButton(
                        onClick = {
                            scope.launch {
                                val next = (pagerState.currentPage + 1).coerceAtMost(slideCount - 1)
                                if (a11y.reduceMotion) pagerState.scrollToPage(next)
                                else pagerState.animateScrollToPage(next)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = a11y.minTouchTarget)
                            .testTag("pre_tour_next_btn")
                    ) {
                        Text(
                            text = "بعدی",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dialog wrapper so returning users can replay the 3-card intro manually from the Guide screen.
 */
@Composable
fun PreTourIntroDialog(
    onStartQuickTour: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 16.dp)
        ) {
            PreTourIntroCard(
                onStartQuickTour = {
                    onDismiss()
                    onStartQuickTour()
                },
                onSkip = onDismiss
            )
        }
    }
}
