package com.kokannadian.companion.app.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** WCAG 2.1 contrast checks: every text-on-color pair in both schemes must reach AA (4.5:1). */
class ThemeContrastTest {
    private fun lin(c: Float): Double = if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    private fun lum(c: Color) = 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)

    private fun ratio(
        a: Color,
        b: Color,
    ): Double {
        val x = lum(a)
        val y = lum(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }

    private fun check(
        name: String,
        fg: Color,
        bg: Color,
        minimum: Double = 4.5,
    ) {
        val r = ratio(fg, bg)
        assertTrue("$name contrast %.2f < $minimum".format(r), r >= minimum)
    }

    @Test fun lightSchemeIsAccessible() =
        with(CompanionLightColors) {
            check("onPrimary/primary", onPrimary, primary)
            check("onPrimaryContainer/primaryContainer (her bubble)", onPrimaryContainer, primaryContainer)
            check("onSecondary/secondary", onSecondary, secondary)
            check("onSecondaryContainer/secondaryContainer (user bubble)", onSecondaryContainer, secondaryContainer)
            check("onTertiary/tertiary", onTertiary, tertiary)
            check("onTertiaryContainer/tertiaryContainer", onTertiaryContainer, tertiaryContainer)
            check("onBackground/background", onBackground, background)
            check("onSurfaceVariant/surfaceVariant", onSurfaceVariant, surfaceVariant)
            check("primary/background (buttons, links)", primary, background)
            check("outline/background (field borders)", outline, background, 3.0)
        }

    @Test fun darkSchemeIsAccessible() =
        with(CompanionDarkColors) {
            check("onPrimary/primary", onPrimary, primary)
            check("onPrimaryContainer/primaryContainer (her bubble)", onPrimaryContainer, primaryContainer)
            check("onSecondary/secondary", onSecondary, secondary)
            check("onSecondaryContainer/secondaryContainer (user bubble)", onSecondaryContainer, secondaryContainer)
            check("onTertiary/tertiary", onTertiary, tertiary)
            check("onTertiaryContainer/tertiaryContainer", onTertiaryContainer, tertiaryContainer)
            check("onBackground/background", onBackground, background)
            check("onSurfaceVariant/surfaceVariant", onSurfaceVariant, surfaceVariant)
            check("primary/background (buttons, links)", primary, background)
            check("outline/background (field borders)", outline, background, 3.0)
        }
}
