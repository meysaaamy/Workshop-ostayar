package com.workshop.ledger.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp

object StayarGradients {
    fun heroCardBrush(c: StayarColors): Brush {
        if (c.isSunMode) return SolidColor(c.bgElev)
        return SolidColor(c.bgElev)
    }

    fun heroBannerBrush(c: StayarColors): Brush = heroCardBrush(c)

    fun primaryCtaBrush(c: StayarColors, enabled: Boolean = true): Brush {
        if (c.isSunMode || !enabled) {
            return SolidColor(if (enabled) c.primaryBg else c.primaryBg.copy(alpha = 0.45f))
        }
        return SolidColor(c.primaryBg)
    }

    fun dangerCtaBrush(c: StayarColors, enabled: Boolean = true): Brush {
        if (c.isSunMode || !enabled) {
            return SolidColor(if (enabled) c.danger else c.danger.copy(alpha = 0.45f))
        }
        return SolidColor(c.danger)
    }

    fun fabBrush(c: StayarColors): Brush = SolidColor(c.fabBg)

    fun beaconBrush(c: StayarColors): Brush {
        if (c.isSunMode) return SolidColor(c.primaryBg)
        return SolidColor(c.brandGold)
    }

    fun goldBadgeBrush(c: StayarColors): Brush = SolidColor(c.brandGold)

    fun pinBackdropBrush(c: StayarColors): Brush {
        if (c.isSunMode) return SolidColor(c.bg)
        return SolidColor(c.bg)
    }

    fun pinHaloBrush(c: StayarColors): Brush {
        if (c.isSunMode) return SolidColor(c.bgElev2)
        val inner = c.brandGold.copy(alpha = if (c.isDark) 0.18f else 0.12f)
        return Brush.radialGradient(
            colors = listOf(inner, Color.Transparent)
        )
    }

    fun missionProgressBrush(
        c: StayarColors,
        isComplete: Boolean,
        startX: Float,
        endX: Float
    ): Brush {
        if (c.isSunMode) {
            return SolidColor(c.text)
        }
        return SolidColor(if (isComplete) c.creditBorder else c.accent)
    }

    fun hourlyBaseBrush(
        c: StayarColors,
        baseBarColor: Color,
        isFull: Boolean,
        isHalf: Boolean,
        startX: Float,
        endX: Float
    ): Brush {
        if (c.isSunMode) return SolidColor(c.text)
        val color = when {
            isFull -> c.creditBorder
            isHalf -> c.accent
            else -> baseBarColor
        }
        return SolidColor(color)
    }

    fun hourlyOvertimeBrush(
        c: StayarColors,
        startX: Float,
        endX: Float
    ): Brush {
        if (c.isSunMode) return SolidColor(c.text)
        return SolidColor(c.warnBorder)
    }

    fun trendAreaBrush(
        color: Color,
        isDark: Boolean,
        isSunMode: Boolean,
        heightPx: Float
    ): Brush {
        if (isSunMode) return SolidColor(color.copy(alpha = 0.05f))
        val topAlpha = if (isDark) 0.20f else 0.14f
        return Brush.verticalGradient(
            colors = listOf(color.copy(alpha = topAlpha), color.copy(alpha = 0.01f)),
            startY = 0f,
            endY = heightPx.coerceAtLeast(1f)
        )
    }

    fun avatarBrush(c: StayarColors, userType: String): Brush = SolidColor(c.bgElev2)
}
