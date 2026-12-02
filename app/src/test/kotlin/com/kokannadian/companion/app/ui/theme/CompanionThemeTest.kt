package com.kokannadian.companion.app.ui.theme

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import com.kokannadian.companion.app.overlay.OverlayToggleCard
import com.kokannadian.companion.core.companion.AvatarSets
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Character theme: every companion's colours, the roster-gate fallback to Maya's, live re-theming on a switch, and the
 * header art (CompanionVisuals.avatarSet) for each companion.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34, 35])
class CompanionThemeTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val ungated: (CompanionProfile) -> Boolean = { true }
    private val gated = CompanionRoster.all.filterNot { it.hasOwnArt }

    // ---- palettes ----

    @Test fun everyCompanionHasItsOwnPalette() {
        assertEquals(CompanionRoster.all.map { it.id }.toSet(), CompanionPalettes.byId.keys)
        CompanionRoster.all.forEach { assertEquals(it.id, CompanionPalettes.forProfile(it, ungated).companionId) }
        val primaries = CompanionPalettes.byId.values.flatMap { listOf(it.light.primary, it.dark.primary) }
        assertEquals("each palette's primaries are its own", primaries.size, primaries.toSet().size)
    }

    @Test fun mayasPaletteIsTheShippedOne() {
        assertSame(CompanionLightColors, CompanionPalettes.MAYA.light)
        assertSame(CompanionDarkColors, CompanionPalettes.MAYA.dark)
        assertSame(CompanionPalettes.MAYA, CompanionPalettes.forProfile(CompanionRoster.default))
    }

    @Test fun gatedCompanionsFallBackToMayasPalette() {
        assertTrue("today Juno, Kai and Rowan are gated", gated.isNotEmpty())
        gated.forEach { assertSame(it.id, CompanionPalettes.MAYA, CompanionPalettes.forProfile(it)) }
        val unknown = CompanionRoster.default.copy(id = "someone_new", hasOwnArt = true)
        assertSame(CompanionPalettes.MAYA, CompanionPalettes.forProfile(unknown, ungated))
    }

    @Test fun everyPaletteIsAccessibleInLightAndDark() {
        CompanionPalettes.byId.values.forEach { p ->
            listOf("light" to p.light, "dark" to p.dark).forEach { (mode, s) -> checkContrast("${p.companionId} $mode", s) }
        }
    }

    // ---- CompanionTheme, rendered ----

    @Test fun eachCompanionThemesTheTreeInLightAndDark() {
        for (dark in listOf(false, true)) {
            CompanionRoster.all.forEach { profile ->
                // As shipped (roster gate): gated companions draw with Maya's colours.
                assertEquals(CompanionPalettes.forProfile(profile).scheme(dark).primary, rendered(profile, dark).primary)
                // Past the gate (Art's art landed): its own palette.
                val own = CompanionPalettes.forProfile(profile, ungated)
                val scheme = rendered(profile, dark, own)
                assertEquals(own.scheme(dark).primary, scheme.primary)
                assertEquals(own.scheme(dark).primaryContainer, scheme.primaryContainer) // her bubble
                assertEquals(own.scheme(dark).secondaryContainer, scheme.secondaryContainer) // the user's bubble
                assertEquals(own.scheme(dark).background, scheme.background) // header / screens
            }
        }
        gated.forEach { assertEquals(CompanionLightColors.primary, rendered(it, dark = false).primary) }
    }

    @Test fun switchingCompanionReThemesLiveWithoutCrashing() {
        var current by mutableStateOf(CompanionRoster.default)
        var dark by mutableStateOf(false)
        val seen = mutableListOf<Color>()
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            CompanionTheme(darkTheme = dark, companion = current, palette = CompanionPalettes.forProfile(current, ungated)) {
                val primary = MaterialTheme.colorScheme.primary
                SideEffect { seen += primary }
                Surface { OverlayToggleCard(companionName = current.defaultName) }
            }
        }
        compose.waitForIdle()
        for (d in listOf(false, true)) {
            (CompanionRoster.all + CompanionRoster.all.reversed()).forEach { profile ->
                current = profile
                dark = d
                compose.waitForIdle()
                assertEquals(CompanionPalettes.forProfile(profile, ungated).scheme(d).primary, seen.last())
            }
        }
    }

    // ---- header art ----

    @Test fun headerArtIsTheSelectedCompanionsSetOrMayas() {
        CompanionRoster.all.forEach { profile ->
            assertEquals("${profile.id} (shipped gate + bundled sets)", AvatarSets.MAYA, CompanionVisuals.avatarSet(profile))
            assertEquals(CompanionRoster.avatarSetFor(profile), CompanionVisuals.avatarSet(profile, ungated))
            val withOwnSet = AvatarSets.BUNDLED + profile.avatarSetId
            assertEquals(profile.avatarSetId, CompanionVisuals.avatarSet(profile, ungated, withOwnSet))
        }
        // Gated: Maya's set even if its own were bundled.
        gated.forEach { assertEquals(AvatarSets.MAYA, CompanionVisuals.avatarSet(it, bundled = AvatarSets.BUNDLED + it.avatarSetId)) }
    }

    private fun rendered(
        profile: CompanionProfile,
        dark: Boolean,
        palette: CompanionPalette = CompanionPalettes.forProfile(profile),
    ): ColorScheme {
        var scheme: ColorScheme? = null
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            CompanionTheme(darkTheme = dark, companion = profile, palette = palette) {
                val s = MaterialTheme.colorScheme
                SideEffect { scheme = s }
            }
        }
        compose.waitForIdle()
        return scheme!!.also { assertNotEquals(Color.Unspecified, it.primary) }
    }

    // WCAG 2.1, as in ThemeContrastTest.
    private fun lin(c: Float): Double = if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    private fun lum(c: Color) = 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)

    private fun ratio(
        a: Color,
        b: Color,
    ): Double = (max(lum(a), lum(b)) + 0.05) / (min(lum(a), lum(b)) + 0.05)

    private fun checkContrast(
        name: String,
        s: ColorScheme,
    ) {
        val pairs =
            listOf(
                Triple("onPrimary/primary", s.onPrimary to s.primary, 4.5),
                Triple("onPrimaryContainer/primaryContainer", s.onPrimaryContainer to s.primaryContainer, 4.5),
                Triple("onSecondary/secondary", s.onSecondary to s.secondary, 4.5),
                Triple("onSecondaryContainer/secondaryContainer", s.onSecondaryContainer to s.secondaryContainer, 4.5),
                Triple("onTertiary/tertiary", s.onTertiary to s.tertiary, 4.5),
                Triple("onTertiaryContainer/tertiaryContainer", s.onTertiaryContainer to s.tertiaryContainer, 4.5),
                Triple("onBackground/background", s.onBackground to s.background, 4.5),
                Triple("onSurfaceVariant/surfaceVariant", s.onSurfaceVariant to s.surfaceVariant, 4.5),
                Triple("onSurface/surfaceVariant (overlay toggle card)", s.onSurface to s.surfaceVariant, 4.5),
                Triple("primary/background", s.primary to s.background, 4.5),
                Triple("outline/background", s.outline to s.background, 3.0),
            )
        pairs.forEach { (label, colors, minimum) ->
            val r = ratio(colors.first, colors.second)
            assertTrue("$name $label %.2f < $minimum".format(r), r >= minimum)
        }
    }
}
