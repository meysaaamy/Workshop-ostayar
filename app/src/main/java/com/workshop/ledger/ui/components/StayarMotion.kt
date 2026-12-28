package com.workshop.ledger.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.StayarMotionEasing
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object StayarMotion {
    fun <T> bouncySpring(reduceMotion: Boolean): FiniteAnimationSpec<T> =
        if (reduceMotion) snap()
        else spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow)

    fun <T> gentleSpring(reduceMotion: Boolean): FiniteAnimationSpec<T> =
        if (reduceMotion) snap()
        else spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)

    fun <T> snappyTween(reduceMotion: Boolean, durationMs: Int = 200): FiniteAnimationSpec<T> =
        if (reduceMotion) snap()
        else tween(durationMillis = durationMs, easing = StayarMotionEasing)

    fun sectionEnter(reduceMotion: Boolean): EnterTransition =
        if (reduceMotion) EnterTransition.None
        else fadeIn(tween(220, easing = StayarMotionEasing)) +
            expandVertically(spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow))

    fun sectionExit(reduceMotion: Boolean): ExitTransition =
        if (reduceMotion) ExitTransition.None
        else fadeOut(tween(150, easing = StayarMotionEasing)) +
            shrinkVertically(tween(190, easing = StayarMotionEasing))

    fun popEnter(reduceMotion: Boolean): EnterTransition =
        if (reduceMotion) EnterTransition.None
        else fadeIn(tween(180, easing = StayarMotionEasing)) +
            scaleIn(
                initialScale = 0.86f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
            )

    fun popExit(reduceMotion: Boolean): ExitTransition =
        if (reduceMotion) ExitTransition.None
        else fadeOut(tween(130, easing = StayarMotionEasing)) +
            scaleOut(targetScale = 0.88f, animationSpec = tween(130))

    /**
     * RTL-aware directional horizontal slide + fade for switching dates or wizard steps.
     * [forward] == true shifts incoming content from the end (left in RTL) and outgoing to the start (right in RTL).
     */
    fun rtlDateSlideTransition(
        reduceMotion: Boolean,
        forward: Boolean
    ) = if (reduceMotion) {
        EnterTransition.None togetherWith ExitTransition.None
    } else {
        val sign = if (forward) -1 else 1
        (slideInHorizontally(tween(220, easing = StayarMotionEasing)) { w -> sign * (w / 5) } +
            fadeIn(tween(200, easing = StayarMotionEasing)))
            .togetherWith(
                slideOutHorizontally(tween(160, easing = StayarMotionEasing)) { w -> -sign * (w / 6) } +
                    fadeOut(tween(140, easing = StayarMotionEasing))
            )
    }
}

fun LazyItemScope.stayarAnimatedItem(reduceMotion: Boolean): Modifier =
    if (reduceMotion) Modifier
    else Modifier.animateItem(
        fadeInSpec = tween(durationMillis = 220, easing = StayarMotionEasing),
        placementSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        fadeOutSpec = tween(durationMillis = 160, easing = StayarMotionEasing)
    )

fun Modifier.stayarStaggerAppear(
    key: Any? = Unit,
    index: Int = 0,
    slideYDp: Dp = 14.dp,
    enabled: Boolean = true
): Modifier = if (!enabled || index >= 5) {
    this
} else {
    this then StayarStaggerAppearElement(
        key = key,
        index = index.coerceIn(0, 4),
        slideYDp = slideYDp
    )
}

fun Modifier.stayarPressScale(
    pressed: Boolean,
    scaleDown: Float = 0.96f
): Modifier = this then StayarPressScaleElement(
    pressed = pressed,
    scaleDown = scaleDown
)

private data class StayarStaggerAppearElement(
    val key: Any?,
    val index: Int,
    val slideYDp: Dp
) : ModifierNodeElement<StayarStaggerAppearNode>() {
    override fun create(): StayarStaggerAppearNode = StayarStaggerAppearNode(
        key = key,
        index = index,
        slideYDp = slideYDp
    )

    override fun update(node: StayarStaggerAppearNode) {
        node.updateParams(key = key, index = index, slideYDp = slideYDp)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "stayarStaggerAppear"
        properties["key"] = key
        properties["index"] = index
        properties["slideYDp"] = slideYDp
    }
}

private class StayarStaggerAppearNode(
    private var key: Any?,
    private var index: Int,
    private var slideYDp: Dp
) : Modifier.Node(), LayoutModifierNode, CompositionLocalConsumerModifierNode {
    private val progress = Animatable(0f)
    private var animJob: Job? = null
    private var useLayer: Boolean = false

    override fun onAttach() {
        restartAnimationIfAllowed()
    }

    override fun onDetach() {
        animJob?.cancel()
        animJob = null
    }

    fun updateParams(key: Any?, index: Int, slideYDp: Dp) {
        val keyChanged = this.key != key
        val slideChanged = this.slideYDp != slideYDp
        this.key = key
        this.index = index
        this.slideYDp = slideYDp
        if (keyChanged) {
            restartAnimationIfAllowed()
        } else if (slideChanged) {
            invalidatePlacement()
        }
    }

    private fun restartAnimationIfAllowed() {
        animJob?.cancel()
        val reduceMotion = currentValueOf(LocalStayarA11y).reduceMotion
        if (reduceMotion) {
            useLayer = false
            invalidatePlacement()
            animJob = coroutineScope.launch { progress.snapTo(1f) }
            return
        }
        useLayer = true
        animJob = coroutineScope.launch {
            progress.snapTo(0f)
            val staggerMs = index.coerceIn(0, 4) * 26L
            if (staggerMs > 0L) delay(staggerMs)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260, easing = StayarMotionEasing)
            )
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        val reduceMotion = currentValueOf(LocalStayarA11y).reduceMotion
        if (reduceMotion || !useLayer) {
            return layout(placeable.width, placeable.height) {
                placeable.place(0, 0)
            }
        }
        val slidePx = slideYDp.toPx()
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val p = progress.value.coerceIn(0f, 1f)
                val scale = 0.975f + 0.025f * p
                alpha = p
                translationY = (1f - p) * slidePx
                scaleX = scale
                scaleY = scale
            }
        }
    }
}

private data class StayarPressScaleElement(
    val pressed: Boolean,
    val scaleDown: Float
) : ModifierNodeElement<StayarPressScaleNode>() {
    override fun create(): StayarPressScaleNode = StayarPressScaleNode(
        pressed = pressed,
        scaleDown = scaleDown
    )

    override fun update(node: StayarPressScaleNode) {
        node.updateParams(pressed = pressed, scaleDown = scaleDown)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "stayarPressScale"
        properties["pressed"] = pressed
        properties["scaleDown"] = scaleDown
    }
}

private class StayarPressScaleNode(
    private var pressed: Boolean,
    private var scaleDown: Float
) : Modifier.Node(), LayoutModifierNode, CompositionLocalConsumerModifierNode {
    private val scaleAnim = Animatable(1f)
    private var animJob: Job? = null

    override fun onAttach() {
        if (pressed) {
            syncAnimation()
        }
    }

    override fun onDetach() {
        animJob?.cancel()
        animJob = null
    }

    fun updateParams(pressed: Boolean, scaleDown: Float) {
        if (this.pressed == pressed && this.scaleDown == scaleDown) return
        this.pressed = pressed
        this.scaleDown = scaleDown
        syncAnimation()
    }

    private fun syncAnimation() {
        val reduceMotion = currentValueOf(LocalStayarA11y).reduceMotion
        if (reduceMotion) {
            animJob?.cancel()
            animJob = null
            invalidatePlacement()
            if (scaleAnim.value != 1f) {
                animJob = coroutineScope.launch { scaleAnim.snapTo(1f) }
            }
            return
        }
        val target = if (pressed) scaleDown else 1f
        if (scaleAnim.targetValue == target && (animJob?.isActive == true || scaleAnim.value == target)) {
            return
        }
        animJob?.cancel()
        animJob = coroutineScope.launch {
            scaleAnim.animateTo(
                targetValue = target,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
            )
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        val reduceMotion = currentValueOf(LocalStayarA11y).reduceMotion
        if (reduceMotion) {
            return layout(placeable.width, placeable.height) {
                placeable.place(0, 0)
            }
        }
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val s = scaleAnim.value
                if (s != 1f) {
                    scaleX = s
                    scaleY = s
                }
            }
        }
    }
}

@Composable
fun rememberStayarPulseAlpha(
    enabled: Boolean,
    minAlpha: Float = 0.42f,
    maxAlpha: Float = 1f,
    durationMs: Int = 1400
): Float {
    val a11y = LocalStayarA11y.current
    if (!enabled || a11y.reduceMotion) return maxAlpha
    val transition = rememberInfiniteTransition(label = "stayar_pulse_alpha")
    val alpha by transition.animateFloat(
        initialValue = maxAlpha,
        targetValue = minAlpha,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "stayar_pulse_alpha_val"
    )
    return alpha
}

@Composable
fun rememberStayarFloatOffsetDp(
    enabled: Boolean = true,
    amplitudeDp: Float = 2.5f,
    durationMs: Int = 2600
): Dp {
    val a11y = LocalStayarA11y.current
    if (!enabled || a11y.reduceMotion) return 0.dp
    val transition = rememberInfiniteTransition(label = "stayar_float_offset")
    val dy by transition.animateFloat(
        initialValue = -amplitudeDp,
        targetValue = amplitudeDp,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "stayar_float_dy"
    )
    return dy.dp
}

@Composable
fun StayarExpandableSection(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    val a11y = LocalStayarA11y.current
    AnimatedVisibility(
        visible = visible,
        enter = StayarMotion.sectionEnter(a11y.reduceMotion),
        exit = StayarMotion.sectionExit(a11y.reduceMotion),
        modifier = modifier,
        content = content
    )
}

@Composable
fun StayarAnimatedBar(
    fraction: Float,
    fillColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    cornerRadius: Dp = 999.dp,
    border: BorderStroke? = null,
    durationMs: Int = 440
) {
    val a11y = LocalStayarA11y.current
    val animFrac by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (a11y.reduceMotion) snap()
        else tween(durationMillis = durationMs, easing = StayarMotionEasing),
        label = "stayar_animated_bar"
    )
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(trackColor)
            .then(if (border != null) Modifier.border(border, shape) else Modifier),
        contentAlignment = Alignment.CenterStart
    ) {
        if (animFrac > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animFrac)
                    .clip(shape)
                    .background(fillColor)
            )
        }
    }
}

@Composable
fun StayarCounterRoll(
    value: Int,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit
) {
    val a11y = LocalStayarA11y.current
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            if (a11y.reduceMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val up = targetState >= initialState
                (slideInVertically(tween(200, easing = StayarMotionEasing)) { h -> if (up) h / 2 else -h / 2 } +
                    fadeIn(tween(180)))
                    .togetherWith(
                        slideOutVertically(tween(150)) { h -> if (up) -h / 2 else h / 2 } +
                            fadeOut(tween(130))
                    )
            }
        },
        modifier = modifier,
        label = "stayar_counter_roll"
    ) { target ->
        content(target)
    }
}
