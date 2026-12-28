package com.workshop.ledger.ui.tour

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal const val TOUR_TARGET_ACTIVE_STATE_DESCRIPTION = "هدف گام فعلی آموزش"

@Stable
class TourSpotlightRegistry(initialTourActive: Boolean = false) {
    private val boundsMap = mutableStateMapOf<String, Rect>()
    private val tokenMap = mutableMapOf<String, Any>()
    private val modalTokens = mutableSetOf<Any>()
    private var _isTourActive by mutableStateOf(initialTourActive)
    private var _activeTargetKeys by mutableStateOf<Set<String>>(emptySet())
    val isTourActive: Boolean
        get() = _isTourActive
    val activeTargetKeys: Set<String>
        get() = _activeTargetKeys
    var activeModalCount by mutableIntStateOf(0)
        private set
    var coachBounds: Rect? = null
        private set

    fun setTourActive(active: Boolean) {
        if (_isTourActive == active) return
        _isTourActive = active
        if (!active) {
            if (tokenMap.isNotEmpty()) tokenMap.clear()
            if (boundsMap.isNotEmpty()) boundsMap.clear()
            if (_activeTargetKeys.isNotEmpty()) _activeTargetKeys = emptySet()
            coachBounds = null
        }
    }

    fun setActiveTargetKeys(keys: Collection<String>) {
        val next = if (keys.isEmpty()) emptySet() else keys.toSet()
        if (_activeTargetKeys != next) {
            _activeTargetKeys = next
        }
    }

    fun isTargetActive(key: String): Boolean = _isTourActive && key in _activeTargetKeys

    fun pushModal(token: Any) {
        if (modalTokens.add(token)) {
            activeModalCount = modalTokens.size
        }
    }

    fun popModal(token: Any) {
        if (modalTokens.remove(token)) {
            activeModalCount = modalTokens.size
        }
    }

    fun updateTarget(key: String, token: Any, rect: Rect) {
        if (!isTourActive) return
        tokenMap[key] = token
        if (rect.width > 1f && rect.height > 1f) {
            val old = boundsMap[key]
            if (old != null &&
                abs(old.left - rect.left) < 1f &&
                abs(old.top - rect.top) < 1f &&
                abs(old.right - rect.right) < 1f &&
                abs(old.bottom - rect.bottom) < 1f
            ) {
                return
            }
            boundsMap[key] = rect
        } else if (boundsMap.containsKey(key)) {
            boundsMap.remove(key)
        }
    }

    fun unregisterTarget(key: String, token: Any) {
        if (tokenMap[key] === token) {
            tokenMap.remove(key)
            if (boundsMap.containsKey(key)) {
                boundsMap.remove(key)
            }
        }
    }

    fun updateCoachBounds(rect: Rect?) {
        coachBounds = rect
    }

    fun findVisibleTargetKey(keys: List<String>, containerSize: Size): String? {
        if (containerSize.width <= 0f || containerSize.height <= 0f) return null
        val visibleViewport = Rect(0f, 0f, containerSize.width, containerSize.height)
        for (k in keys) {
            val r = boundsMap[k] ?: continue
            if (r.width > 2f && r.height > 2f && r.overlaps(visibleViewport)) {
                return k
            }
        }
        return null
    }

    fun getTargetBounds(key: String): Rect? = boundsMap[key]

    fun findVisibleTarget(keys: List<String>, containerSize: Size): Rect? =
        findVisibleTargetKey(keys, containerSize)?.let { boundsMap[it] }

    fun snapshotTargets(): Map<String, Rect> = boundsMap.toMap()
}

val LocalTourSpotlightRegistry = compositionLocalOf<TourSpotlightRegistry?> { null }

@Composable
fun RegisterTourModalOverlay(active: Boolean = true) {
    val registry = LocalTourSpotlightRegistry.current ?: return
    if (!active) return
    val token = remember { Any() }
    DisposableEffect(registry, token) {
        registry.pushModal(token)
        onDispose { registry.popModal(token) }
    }
}

fun Modifier.tourTarget(key: String): Modifier = composed {
    val registry = LocalTourSpotlightRegistry.current
    if (registry == null || !registry.isTourActive) return@composed this
    val token = remember(key) { Any() }
    DisposableEffect(registry, key, token) {
        onDispose { registry.unregisterTarget(key, token) }
    }
    this
        .semantics {
            if (registry.isTargetActive(key)) {
                stateDescription = TOUR_TARGET_ACTIVE_STATE_DESCRIPTION
            }
        }
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                registry.updateTarget(key, token, coords.boundsInRoot())
            } else {
                registry.unregisterTarget(key, token)
            }
        }
}

@Composable
fun TourSpotlightOverlay(
    visible: Boolean,
    targetRect: Rect?,
    coachRect: Rect?,
    coachPlacedAtTop: Boolean,
    hintPulseNonce: Int,
    modifier: Modifier = Modifier
) {
    if (!visible || targetRect == null) return
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val density = LocalDensity.current

    val gold = if (c.isSunMode) c.text else c.brandGold
    val padPx = with(density) { 6.dp.toPx() }
    val rawSpot = remember(targetRect, padPx) {
        Rect(
            left = (targetRect.left - padPx).coerceAtLeast(4f),
            top = (targetRect.top - padPx).coerceAtLeast(4f),
            right = targetRect.right + padPx,
            bottom = targetRect.bottom + padPx
        )
    }

    val animSpotState = animateRectAsState(
        targetValue = rawSpot,
        animationSpec = if (a11y.reduceMotion) snap() else spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tour_spot_rect"
    )

    val repulseProgress = remember { Animatable(0f) }
    LaunchedEffect(hintPulseNonce, a11y.reduceMotion) {
        if (hintPulseNonce > 0 && !a11y.reduceMotion) {
            repulseProgress.snapTo(0f)
            repulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 760)
            )
        } else {
            repulseProgress.snapTo(1f)
        }
    }

    val dashPhaseState: State<Float>
    val beaconPulseState: State<Float>
    if (a11y.reduceMotion) {
        dashPhaseState = remember { mutableFloatStateOf(0f) }
        beaconPulseState = remember { mutableFloatStateOf(0.85f) }
    } else {
        val infinite = rememberInfiniteTransition(label = "tour_spotlight_loop")
        dashPhaseState = infinite.animateFloat(
            initialValue = 28f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "tour_dash_phase"
        )
        beaconPulseState = infinite.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "tour_beacon_pulse"
        )
    }

    val scrimAlpha = if (c.isSunMode) 0.14f else if (c.isDark) 0.42f else 0.20f
    val scrimPath = remember { Path().apply { fillType = PathFillType.EvenOdd } }
    val bracketPath = remember { Path() }
    val arrowPath = remember { Path() }
    val headPath = remember { Path() }
    val dashIntervals = remember { floatArrayOf(14f, 10f) }

    // Non-blocking EvenOdd cutout + blueprint arrow Canvas (all animation states read strictly in draw phase)
    Canvas(modifier = modifier.fillMaxSize()) {
        val animSpot = animSpotState.value
        val dashPhase = dashPhaseState.value
        val beaconPulse = beaconPulseState.value
        val rp = repulseProgress.value

        val spotLeft = animSpot.left.coerceIn(4f, (size.width - 12f).coerceAtLeast(4f))
        val spotTop = animSpot.top.coerceIn(4f, (size.height - 12f).coerceAtLeast(4f))
        val spotRight = animSpot.right.coerceIn(spotLeft + 8f, size.width - 4f)
        val spotBottom = animSpot.bottom.coerceIn(spotTop + 8f, size.height - 4f)
        val spotW = spotRight - spotLeft
        val spotH = spotBottom - spotTop
        val cornerR = CornerRadius(14.dp.toPx(), 14.dp.toPx())

        // Soft ambient spotlight scrim with rounded EvenOdd cutout (no Offscreen GPU buffer)
        scrimPath.rewind()
        scrimPath.addRect(Rect(Offset.Zero, size))
        scrimPath.addRoundRect(
            RoundRect(
                left = spotLeft,
                top = spotTop,
                right = spotRight,
                bottom = spotBottom,
                cornerRadius = cornerR
            )
        )
        drawPath(path = scrimPath, color = Color.Black.copy(alpha = scrimAlpha))

        // Subtle gold outer halo + crisp frame
        drawRoundRect(
            color = gold.copy(alpha = 0.20f * beaconPulse),
            topLeft = Offset(spotLeft - 3.dp.toPx(), spotTop - 3.dp.toPx()),
            size = Size(spotW + 6.dp.toPx(), spotH + 6.dp.toPx()),
            cornerRadius = CornerRadius(17.dp.toPx(), 17.dp.toPx()),
            style = Stroke(width = 4.dp.toPx())
        )
        drawRoundRect(
            color = gold,
            topLeft = Offset(spotLeft, spotTop),
            size = Size(spotW, spotH),
            cornerRadius = cornerR,
            style = Stroke(width = 2.dp.toPx())
        )

        // Repulse expanding ring when hint button or 8s idle timer triggers
        if (rp in 0.01f..0.98f && !a11y.reduceMotion) {
            val expand = rp * 18.dp.toPx()
            drawRoundRect(
                color = gold.copy(alpha = (1f - rp) * 0.72f),
                topLeft = Offset(spotLeft - expand, spotTop - expand),
                size = Size(spotW + expand * 2f, spotH + expand * 2f),
                cornerRadius = CornerRadius(14.dp.toPx() + expand * 0.5f),
                style = Stroke(width = 2.5.dp.toPx())
            )
        }

        // 4 Architectural corner brackets (tour-beacon-corner)
        val bracketLen = 10.dp.toPx().coerceAtMost(minOf(spotW, spotH) * 0.35f)
        val bracketStyle = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val inset = 2.dp.toPx()
        val l = spotLeft - inset
        val r = spotRight + inset
        val t = spotTop - inset
        val b = spotBottom + inset

        fun drawCornerBracket(x0: Float, y0: Float, dx: Float, dy: Float) {
            bracketPath.rewind()
            bracketPath.moveTo(x0, y0 + dy * bracketLen)
            bracketPath.lineTo(x0, y0)
            bracketPath.lineTo(x0 + dx * bracketLen, y0)
            drawPath(path = bracketPath, color = gold, style = bracketStyle)
        }
        drawCornerBracket(l, t, 1f, 1f)
        drawCornerBracket(r, t, -1f, 1f)
        drawCornerBracket(l, b, 1f, -1f)
        drawCornerBracket(r, b, -1f, -1f)

        // Curved architectural blueprint leader arrow from coach card -> spotlight
        if (coachRect != null && coachRect.width > 0f && coachRect.height > 0f) {
            val startX = (coachRect.left + coachRect.width / 2f).coerceIn(24.dp.toPx(), size.width - 24.dp.toPx())
            val startY = if (coachPlacedAtTop) coachRect.bottom + 3.dp.toPx() else coachRect.top - 3.dp.toPx()
            val endX = (spotLeft + spotW / 2f).coerceIn(12.dp.toPx(), size.width - 12.dp.toPx())
            val endY = if (coachPlacedAtTop) spotTop - 6.dp.toPx() else spotBottom + 6.dp.toPx()
            val dist = hypot((endX - startX).toDouble(), (endY - startY).toDouble()).toFloat()
            val gapClearance = 14.dp.toPx()
            val hasVerticalGap = if (coachPlacedAtTop) endY > startY + gapClearance else startY > endY + gapClearance

            if (hasVerticalGap && dist > 24.dp.toPx() && dist < size.height * 0.88f) {
                val midY = (startY + endY) / 2f
                arrowPath.rewind()
                arrowPath.moveTo(startX, startY)
                arrowPath.cubicTo(
                    startX, midY,
                    endX, midY,
                    endX, endY
                )

                drawPath(
                    path = arrowPath,
                    color = gold,
                    style = Stroke(
                        width = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(dashIntervals, dashPhase)
                    )
                )

                // Start dot at coach card edge
                drawCircle(
                    color = c.bgElev,
                    radius = 5.5.dp.toPx(),
                    center = Offset(startX, startY)
                )
                drawCircle(
                    color = gold,
                    radius = 4.dp.toPx(),
                    center = Offset(startX, startY)
                )

                // Target beacon ring
                drawCircle(
                    color = gold.copy(alpha = 0.65f * beaconPulse),
                    radius = 9.dp.toPx() * beaconPulse,
                    center = Offset(endX, endY),
                    style = Stroke(width = 1.8.dp.toPx())
                )

                // Crisp arrowhead aligned to end tangent (approaching from (endX, midY) -> (endX, endY))
                val angle = atan2((endY - midY).toDouble(), 0.0)
                val headLen = 8.5.dp.toPx()
                val spread = 0.56
                headPath.rewind()
                headPath.moveTo(
                    endX - (headLen * cos(angle - spread)).toFloat(),
                    endY - (headLen * sin(angle - spread)).toFloat()
                )
                headPath.lineTo(endX, endY)
                headPath.lineTo(
                    endX - (headLen * cos(angle + spread)).toFloat(),
                    endY - (headLen * sin(angle + spread)).toFloat()
                )
                drawPath(
                    path = headPath,
                    color = gold,
                    style = Stroke(
                        width = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}
