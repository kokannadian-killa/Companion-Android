package com.kokannadian.companion.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.kokannadian.companion.core.companion.AvatarSets
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster

/**
 * One companion's colours: the light and dark Material schemes [CompanionTheme] uses while that companion is
 * selected (chat bubbles, header, onboarding, settings, the overlay toggle card all read the scheme roles).
 */
data class CompanionPalette(
    val companionId: String,
    val light: ColorScheme,
    val dark: ColorScheme,
) {
    fun scheme(dark: Boolean): ColorScheme = if (dark) this.dark else light
}

/**
 * Palette per companion, kept in :app (CompanionProfile in :core stays UI-free). Maya's is the shipped avatar palette
 * (Color.kt, unchanged). Juno, Kai and Rowan have PLACEHOLDER palettes until Art's art lands; every one passes the same
 * WCAG AA checks as Maya's (CompanionThemeTest). Gated companions (no own art, [CompanionRoster.isSelectable] false)
 * always get Maya's palette, like they get her sprites.
 */
object CompanionPalettes {
    val MAYA = CompanionPalette(CompanionRoster.MAYA, CompanionLightColors, CompanionDarkColors)

    /** PLACEHOLDER (Art to replace): warm terracotta with sage and plum accents. */
    val ADULT_WOMAN =
        CompanionPalette(
            CompanionRoster.ADULT_WOMAN,
            light =
                light(
                    primary = 0xFF8A4B1F,
                    primaryContainer = 0xFFFFDCC2,
                    onPrimaryContainer = 0xFF2E1500,
                    secondary = 0xFF4C6545,
                    secondaryContainer = 0xFFCEEBC3,
                    onSecondaryContainer = 0xFF0A2008,
                    tertiary = 0xFF6E4E7A,
                    tertiaryContainer = 0xFFF6D9FF,
                    onTertiaryContainer = 0xFF28092F,
                    background = 0xFFFFF8F3,
                    onBackground = 0xFF201A16,
                    surfaceVariant = 0xFFF2E0D5,
                    onSurfaceVariant = 0xFF52443B,
                    outline = 0xFF84746A,
                ),
            dark =
                dark(
                    primary = 0xFFFFB68A,
                    onPrimary = 0xFF502400,
                    primaryContainer = 0xFF6E3A10,
                    onPrimaryContainer = 0xFFFFDCC2,
                    secondary = 0xFFB2CFA9,
                    onSecondary = 0xFF1F361A,
                    secondaryContainer = 0xFF354D2F,
                    onSecondaryContainer = 0xFFCEEBC3,
                    tertiary = 0xFFDAB6E6,
                    onTertiary = 0xFF3E2149,
                    tertiaryContainer = 0xFF563860,
                    onTertiaryContainer = 0xFFF6D9FF,
                    background = 0xFF1A120D,
                    onBackground = 0xFFF0DFD6,
                    surfaceVariant = 0xFF52443B,
                    onSurfaceVariant = 0xFFD7C3B8,
                    outline = 0xFFA08D83,
                ),
        )

    /** PLACEHOLDER (Art to replace): bright sky blue with orange and periwinkle accents. */
    val YOUNG_MAN =
        CompanionPalette(
            CompanionRoster.YOUNG_MAN,
            light =
                light(
                    primary = 0xFF00629E,
                    primaryContainer = 0xFFCFE5FF,
                    onPrimaryContainer = 0xFF001D34,
                    secondary = 0xFF8B5000,
                    secondaryContainer = 0xFFFFDCBE,
                    onSecondaryContainer = 0xFF2C1600,
                    tertiary = 0xFF4C5D92,
                    tertiaryContainer = 0xFFDCE1FF,
                    onTertiaryContainer = 0xFF031849,
                    background = 0xFFF8FAFF,
                    onBackground = 0xFF191C20,
                    surfaceVariant = 0xFFDEE3EB,
                    onSurfaceVariant = 0xFF42474E,
                    outline = 0xFF72777F,
                ),
            dark =
                dark(
                    primary = 0xFF99CBFF,
                    onPrimary = 0xFF003355,
                    primaryContainer = 0xFF004A78,
                    onPrimaryContainer = 0xFFCFE5FF,
                    secondary = 0xFFFFB870,
                    onSecondary = 0xFF4A2800,
                    secondaryContainer = 0xFF693C00,
                    onSecondaryContainer = 0xFFFFDCBE,
                    tertiary = 0xFFB5C4FF,
                    onTertiary = 0xFF1C2D61,
                    tertiaryContainer = 0xFF344479,
                    onTertiaryContainer = 0xFFDCE1FF,
                    background = 0xFF101418,
                    onBackground = 0xFFE1E2E8,
                    surfaceVariant = 0xFF42474E,
                    onSurfaceVariant = 0xFFC2C7CF,
                    outline = 0xFF8C9199,
                ),
        )

    /** PLACEHOLDER (Art to replace): calm forest green with slate and bronze accents. */
    val ADULT_MAN =
        CompanionPalette(
            CompanionRoster.ADULT_MAN,
            light =
                light(
                    primary = 0xFF3F6754,
                    primaryContainer = 0xFFC1ECD5,
                    onPrimaryContainer = 0xFF002114,
                    secondary = 0xFF4F5B71,
                    secondaryContainer = 0xFFD6E2F9,
                    onSecondaryContainer = 0xFF0B1A2B,
                    tertiary = 0xFF7A5833,
                    tertiaryContainer = 0xFFFFDDB9,
                    onTertiaryContainer = 0xFF2C1700,
                    background = 0xFFF7FAF6,
                    onBackground = 0xFF181D1A,
                    surfaceVariant = 0xFFDCE5DD,
                    onSurfaceVariant = 0xFF404943,
                    outline = 0xFF707973,
                ),
            dark =
                dark(
                    primary = 0xFFA6D0BA,
                    onPrimary = 0xFF0F3727,
                    primaryContainer = 0xFF274E3D,
                    onPrimaryContainer = 0xFFC1ECD5,
                    secondary = 0xFFBAC7DD,
                    onSecondary = 0xFF243042,
                    secondaryContainer = 0xFF3B4759,
                    onSecondaryContainer = 0xFFD6E2F9,
                    tertiary = 0xFFECBF91,
                    onTertiary = 0xFF452B09,
                    tertiaryContainer = 0xFF5F411E,
                    onTertiaryContainer = 0xFFFFDDB9,
                    background = 0xFF0F1512,
                    onBackground = 0xFFDFE4DF,
                    surfaceVariant = 0xFF404943,
                    onSurfaceVariant = 0xFFC0C9C1,
                    outline = 0xFF8A938C,
                ),
        )

    /** Every companion's own palette, keyed by roster id (one per [CompanionRoster.all] entry). */
    val byId: Map<String, CompanionPalette> = listOf(MAYA, ADULT_WOMAN, YOUNG_MAN, ADULT_MAN).associateBy { it.companionId }

    /**
     * The palette to draw [profile] with: its own once it can be selected ([canUse], default the roster gate: own art
     * shipped), else Maya's. Unknown ids get Maya's too. Tests pass `{ true }` to see the placeholder palettes.
     */
    fun forProfile(
        profile: CompanionProfile,
        canUse: (CompanionProfile) -> Boolean = CompanionRoster::isSelectable,
    ): CompanionPalette = profile.takeIf(canUse)?.let { byId[it.id] } ?: MAYA

    private fun light(
        primary: Long,
        primaryContainer: Long,
        onPrimaryContainer: Long,
        secondary: Long,
        secondaryContainer: Long,
        onSecondaryContainer: Long,
        tertiary: Long,
        tertiaryContainer: Long,
        onTertiaryContainer: Long,
        background: Long,
        onBackground: Long,
        surfaceVariant: Long,
        onSurfaceVariant: Long,
        outline: Long,
    ): ColorScheme =
        lightColorScheme(
            primary = Color(primary),
            onPrimary = Color.White,
            primaryContainer = Color(primaryContainer),
            onPrimaryContainer = Color(onPrimaryContainer),
            secondary = Color(secondary),
            onSecondary = Color.White,
            secondaryContainer = Color(secondaryContainer),
            onSecondaryContainer = Color(onSecondaryContainer),
            tertiary = Color(tertiary),
            onTertiary = Color.White,
            tertiaryContainer = Color(tertiaryContainer),
            onTertiaryContainer = Color(onTertiaryContainer),
            background = Color(background),
            onBackground = Color(onBackground),
            surface = Color(background),
            onSurface = Color(onBackground),
            surfaceVariant = Color(surfaceVariant),
            onSurfaceVariant = Color(onSurfaceVariant),
            outline = Color(outline),
        )

    private fun dark(
        primary: Long,
        onPrimary: Long,
        primaryContainer: Long,
        onPrimaryContainer: Long,
        secondary: Long,
        onSecondary: Long,
        secondaryContainer: Long,
        onSecondaryContainer: Long,
        tertiary: Long,
        onTertiary: Long,
        tertiaryContainer: Long,
        onTertiaryContainer: Long,
        background: Long,
        onBackground: Long,
        surfaceVariant: Long,
        onSurfaceVariant: Long,
        outline: Long,
    ): ColorScheme =
        darkColorScheme(
            primary = Color(primary),
            onPrimary = Color(onPrimary),
            primaryContainer = Color(primaryContainer),
            onPrimaryContainer = Color(onPrimaryContainer),
            secondary = Color(secondary),
            onSecondary = Color(onSecondary),
            secondaryContainer = Color(secondaryContainer),
            onSecondaryContainer = Color(onSecondaryContainer),
            tertiary = Color(tertiary),
            onTertiary = Color(onTertiary),
            tertiaryContainer = Color(tertiaryContainer),
            onTertiaryContainer = Color(onTertiaryContainer),
            background = Color(background),
            onBackground = Color(onBackground),
            surface = Color(background),
            onSurface = Color(onBackground),
            surfaceVariant = Color(surfaceVariant),
            onSurfaceVariant = Color(onSurfaceVariant),
            outline = Color(outline),
        )
}

/** What the selected companion looks like in the app's chrome, with the roster gate applied (gated = Maya's). */
object CompanionVisuals {
    /**
     * The sprite set to draw for [profile] in the chat and overlay headers: [CompanionRoster.avatarSetFor] of the
     * profile, or of Maya when it's gated ([canUse] false). A set that isn't bundled yet also falls back to Maya's.
     */
    fun avatarSet(
        profile: CompanionProfile,
        canUse: (CompanionProfile) -> Boolean = CompanionRoster::isSelectable,
        bundled: Set<String> = AvatarSets.BUNDLED,
    ): String = CompanionRoster.avatarSetFor(profile.takeIf(canUse) ?: CompanionRoster.default, bundled)
}
