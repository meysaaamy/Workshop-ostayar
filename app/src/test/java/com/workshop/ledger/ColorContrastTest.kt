package com.workshop.ledger

import androidx.compose.ui.graphics.Color
import com.workshop.ledger.ui.theme.DarkStayarPalette
import com.workshop.ledger.ui.theme.LightStayarPalette
import com.workshop.ledger.ui.theme.OledStayarPalette
import com.workshop.ledger.ui.theme.StayarColors
import com.workshop.ledger.ui.theme.SunStayarPalette
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorContrastTest {

    private fun linearize(channel: Float): Double {
        val c = channel.toDouble().coerceIn(0.0, 1.0)
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun compositeOver(foreground: Color, background: Color): Color {
        val a = foreground.alpha.coerceIn(0f, 1f)
        if (a >= 1f) return foreground
        val inv = 1f - a
        return Color(
            red = foreground.red * a + background.red * inv,
            green = foreground.green * a + background.green * inv,
            blue = foreground.blue * a + background.blue * inv,
            alpha = 1f
        )
    }

    private fun relativeLuminance(color: Color): Double {
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val effectiveFg = compositeOver(foreground, background)
        val l1 = relativeLuminance(effectiveFg)
        val l2 = relativeLuminance(background)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun assertContrastAtLeast(
        paletteName: String,
        pairName: String,
        foreground: Color,
        background: Color,
        minRatio: Double
    ) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            "$paletteName -> $pairName contrast ratio %.2f:1 is below %.1f:1".format(ratio, minRatio),
            ratio >= minRatio
        )
    }

    private fun verifyPalette(name: String, palette: StayarColors, minRatio: Double) {
        val surfaces = listOf(
            "bg" to palette.bg,
            "bgElev" to palette.bgElev,
            "bgElev2" to palette.bgElev2
        )

        // Core text hierarchy and semantic text/status inks across all base surfaces
        val inks = listOf(
            "text" to palette.text,
            "textDim" to palette.textDim,
            "textMute" to palette.textMute,
            "accent" to palette.accent,
            "accent2" to palette.accent2,
            "brandGold" to palette.brandGold,
            "success" to palette.success,
            "danger" to palette.danger,
            "debitAccent" to palette.debitAccent,
            "warn" to palette.warn,
            "info" to palette.info
        )

        for ((inkName, ink) in inks) {
            for ((surfName, surf) in surfaces) {
                assertContrastAtLeast(name, "$inkName/$surfName", ink, surf, minRatio)
            }
        }

        // Role badges on card and elevated surfaces
        val roles = listOf(
            "roleMaster" to palette.roleMaster,
            "roleApprentice" to palette.roleApprentice,
            "roleCustom" to palette.roleCustom
        )
        for ((roleName, roleColor) in roles) {
            assertContrastAtLeast(name, "$roleName/bgElev", roleColor, palette.bgElev, minRatio)
            assertContrastAtLeast(name, "$roleName/bgElev2", roleColor, palette.bgElev2, minRatio)
        }

        // Filled interactive surfaces and Material colorScheme error pair
        val onError = if (palette.isDark) palette.onAccent else Color.White
        assertContrastAtLeast(name, "onAccent/accent", palette.onAccent, palette.accent, minRatio)
        assertContrastAtLeast(name, "onAccent/accent2", palette.onAccent, palette.accent2, minRatio)
        assertContrastAtLeast(name, "onAttHalf/attHalf", palette.onAttHalf, palette.attHalf, minRatio)
        assertContrastAtLeast(name, "onAttHours/attHours", palette.onAttHours, palette.attHours, minRatio)
        assertContrastAtLeast(name, "primaryInk/primaryBg", palette.primaryInk, palette.primaryBg, minRatio)
        assertContrastAtLeast(name, "fabInk/fabBg", palette.fabInk, palette.fabBg, minRatio)
        assertContrastAtLeast(name, "onError/error", onError, palette.debitAccent, minRatio)

        // Semantic tinted pills composited over each base surface
        val tintPairs = listOf(
            Triple("credit", palette.credit, palette.creditTint),
            Triple("debit", palette.debit, palette.debitTint),
            Triple("warn", palette.warn, palette.warnTint)
        )
        for ((inkName, ink, tint) in tintPairs) {
            for ((surfName, surf) in surfaces) {
                val effectiveBg = compositeOver(tint, surf)
                assertContrastAtLeast(
                    name,
                    "$inkName/(${inkName}Tint on $surfName)",
                    ink,
                    effectiveBg,
                    minRatio
                )
            }
        }

        // Sandbox banner surface
        assertContrastAtLeast(name, "text/sbxBg", palette.text, palette.sbxBg, minRatio)
        assertContrastAtLeast(name, "warn/sbxBg", palette.warn, palette.sbxBg, minRatio)
    }

    @Test
    fun lightPalette_meetsWcagAaAndPreservesCreamBgAndHierarchy() {
        assertEquals(Color(0xFFF6F5F2), LightStayarPalette.bg)
        verifyPalette("Light", LightStayarPalette, 4.5)

        val textLum = relativeLuminance(LightStayarPalette.text)
        val dimLum = relativeLuminance(LightStayarPalette.textDim)
        val muteLum = relativeLuminance(LightStayarPalette.textMute)
        assertTrue("Light text hierarchy broken: text=$textLum dim=$dimLum mute=$muteLum", textLum < dimLum && dimLum < muteLum)
    }

    @Test
    fun darkPalette_meetsWcagAaAndPreservesHierarchy() {
        verifyPalette("Dark", DarkStayarPalette, 4.5)

        val textLum = relativeLuminance(DarkStayarPalette.text)
        val dimLum = relativeLuminance(DarkStayarPalette.textDim)
        val muteLum = relativeLuminance(DarkStayarPalette.textMute)
        assertTrue("Dark text hierarchy broken: text=$textLum dim=$dimLum mute=$muteLum", textLum > dimLum && dimLum > muteLum)
    }

    @Test
    fun oledPalette_meetsWcagAa() {
        assertEquals(Color(0xFF000000), OledStayarPalette.bg)
        verifyPalette("Oled", OledStayarPalette, 4.5)
    }

    @Test
    fun sunPalette_meetsWcagAaa() {
        verifyPalette("Sun", SunStayarPalette, 7.0)
    }
}
