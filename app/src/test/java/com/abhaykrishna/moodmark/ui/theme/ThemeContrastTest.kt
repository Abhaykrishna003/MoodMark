package com.abhaykrishna.moodmark.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

    private fun calculateLuminance(color: Color): Double {
        fun channel(c: Float): Double {
            return if (c <= 0.04045f) {
                c / 12.92
            } else {
                Math.pow(((c + 0.055) / 1.055), 2.4)
            }
        }
        val r = channel(color.red)
        val g = channel(color.green)
        val b = channel(color.blue)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun calculateContrastRatio(c1: Color, c2: Color): Double {
        val l1 = calculateLuminance(c1)
        val l2 = calculateLuminance(c2)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun testAllPalettesWcagContrast() {
        val palettes = MoodMarkThemePalette.entries
        for (palette in palettes) {
            val colors = getMoodMarkColors(palette)
            val scheme = getPaletteColorScheme(palette)

            val primaryContrast = calculateContrastRatio(colors.primary, colors.onPrimary)
            val secondaryContrast = calculateContrastRatio(colors.secondary, colors.onSecondary)

            // Verify MoodMarkColors exactly matches MaterialTheme colorScheme onPrimary/onSecondary
            assertTrue("MoodMarkColors onPrimary must match MaterialTheme onPrimary for ${palette.title}", colors.onPrimary == scheme.onPrimary)
            assertTrue("MoodMarkColors onSecondary must match MaterialTheme onSecondary for ${palette.title}", colors.onSecondary == scheme.onSecondary)

            println("Palette ${palette.title}: Primary normal text contrast = $primaryContrast, Secondary normal text contrast = $secondaryContrast")

            // WCAG AA normal text requirement: >= 4.5:1
            // WCAG AA graphical controls / large text requirement: >= 3.0:1
            assertTrue("Graphical controls contrast for ${palette.title} must be >= 3.0:1, got primary=$primaryContrast, secondary=$secondaryContrast", primaryContrast >= 3.0 && secondaryContrast >= 3.0)
            assertTrue("Primary foreground for normal text in ${palette.title} must be >= 4.5:1, got $primaryContrast", primaryContrast >= 4.5)
            assertTrue("Secondary foreground for normal text in ${palette.title} must be >= 4.5:1, got $secondaryContrast", secondaryContrast >= 4.5)
        }
    }
}
