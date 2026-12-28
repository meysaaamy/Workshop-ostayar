package com.workshop.ledger.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

internal data class StayarSvgLayer(
    val d: String,
    val hasFill: Boolean = false,
    val fillAlpha: Float = 1f,
    val evenOdd: Boolean = false,
    val hasStroke: Boolean = true,
    val strokeWidth: Float = 1.8f
)

private val INK_BRUSH = SolidColor(Color.Black)

internal fun buildStayarSvgIcon(
    name: String,
    autoMirror: Boolean = false,
    vararg layers: StayarSvgLayer
): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    )
    layers.forEach { layer ->
        val nodes = PathParser().parsePathString(layer.d).toNodes()
        builder.addPath(
            pathData = nodes,
            pathFillType = if (layer.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
            fill = if (layer.hasFill) INK_BRUSH else null,
            fillAlpha = if (layer.hasFill) layer.fillAlpha else 1f,
            stroke = if (layer.hasStroke) INK_BRUSH else null,
            strokeAlpha = 1f,
            strokeLineWidth = if (layer.hasStroke) layer.strokeWidth else 0f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
    }
    return builder.build()
}
