package com.kokannadian.companion.core.companion

/**
 * One selectable companion. Every companion is an adult (docs/PERSONAS.md); all share the same PG-13 safety layer.
 *
 * @property id stable key (prefs, reports, analytics-free logs). Never shown to the user, never changes.
 * @property defaultName shown until the user renames this companion (each companion keeps its own rename).
 * @property personaPrompt asset path of the system-prompt template under `:chat` assets (uses `{{companion_name}}`).
 * @property voiceHint a [VoiceHints] value for the Voice module. Unknown or blank = the default voice.
 * @property avatarSetId sprite set to draw. Falls back to Maya's set until Art ships it (see [CompanionRoster.avatarSetFor]).
 * @property vibe one-line description for the picker.
 * @property defaultStyle where this companion's style sliders start (research §7 "Energy"/"Voice" rows and the §6 tone
 *   notes); the user's per-companion changes override it.
 * @property hasOwnArt true only once this companion's own approved art ships (its sprite set in [AvatarSets.BUNDLED],
 *   overlay strips and picker face). A companion without its own art is never selectable ([CompanionRoster.selectable]):
 *   it would otherwise be drawn with Maya's face (copy audit #100). Defaults to false so a new definition is gated.
 */
data class CompanionProfile(
    val id: String,
    val defaultName: String,
    val personaPrompt: String,
    val voiceHint: String,
    val avatarSetId: String,
    val vibe: String,
    val defaultStyle: CompanionStyle = CompanionStyle(),
    val hasOwnArt: Boolean = false,
)

/**
 * Voice hints agreed with Voice. The Voice module maps a hint to a concrete voice. [resolve] returns null for an
 * unknown or blank hint, which means "use the default voice"; it never throws.
 */
object VoiceHints {
    const val FEMALE_BRIGHT = "female_bright"
    const val FEMALE_WARM = "female_warm"
    const val MALE_BRIGHT = "male_bright"
    const val MALE_DEEP = "male_deep"

    val ALL: Set<String> = setOf(FEMALE_BRIGHT, FEMALE_WARM, MALE_BRIGHT, MALE_DEEP)

    /** The known hint, or null = default voice. */
    fun resolve(hint: String?): String? = hint?.trim()?.lowercase()?.takeIf { it in ALL }
}

/** Avatar sprite sets bundled in `:avatar`. Art adds an id here when that set's sprites land. */
object AvatarSets {
    /** Maya's sprites (assets/sprites/). The fallback for every companion. */
    const val MAYA = "maya"

    val BUNDLED: Set<String> = setOf(MAYA)

    /**
     * The sprite set to draw for the companion with [companionId] (a [CompanionRoster] id, e.g. the saved selection):
     * that companion's own set if it is in [bundled], else Maya's. Unknown, blank or null ids also get Maya's set.
     */
    fun forCompanion(
        companionId: String?,
        bundled: Set<String> = BUNDLED,
    ): String = CompanionRoster.avatarSetFor(CompanionRoster.byId(companionId), bundled)
}
