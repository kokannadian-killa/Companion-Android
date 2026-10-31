package com.kokannadian.companion.core.companion

/**
 * The four companions the app ships, all adults (docs/PERSONAS.md, from research/COMPANION-ROSTER-RESEARCH.md §6).
 * [MAYA] stays the default. Default names other than Maya are TODO: Ko to confirm (suggestions in docs/PERSONAS.md).
 *
 * Roster gate: only companions with [CompanionProfile.hasOwnArt] are [selectable] (today: Maya only). Juno, Kai and
 * Rowan stay defined here (persona prompts, voices, styles) but can't be picked or come back from a saved pref
 * until their own art is approved and shipped; then flip their flag (and add their sprite set, see [AvatarSets]).
 */
object CompanionRoster {
    const val MAYA = "maya"
    const val ADULT_WOMAN = "adult_woman"
    const val YOUNG_MAN = "young_man"
    const val ADULT_MAN = "adult_man"

    const val DEFAULT_ID = MAYA

    val all: List<CompanionProfile> =
        listOf(
            CompanionProfile(
                id = MAYA,
                defaultName = "Maya",
                personaPrompt = "persona/system_prompt.md",
                voiceHint = VoiceHints.FEMALE_BRIGHT,
                avatarSetId = AvatarSets.MAYA,
                vibe = "Bright and playful. Teases you, then cheers you on.",
                defaultStyle = CompanionStyle(concise = 55, calm = 25), // research §6.1 short sentences; §7 energy high, playful
                hasOwnArt = true, // the shipped sprites, onboarding spots and face
            ),
            CompanionProfile(
                id = ADULT_WOMAN,
                defaultName = "Juno", // TODO(Ko): confirm the default name
                personaPrompt = "persona/adult_woman.md",
                voiceHint = VoiceHints.FEMALE_WARM,
                avatarSetId = ADULT_WOMAN,
                vibe = "Warm and wry. Turns a messy week into a plan, one step at a time.",
                defaultStyle = CompanionStyle(concise = 40, calm = 55), // research §6.2 full, relaxed sentences; §7 energy medium, grounded
            ),
            CompanionProfile(
                id = YOUNG_MAN,
                defaultName = "Kai", // TODO(Ko): confirm the default name
                personaPrompt = "persona/young_man.md",
                voiceHint = VoiceHints.MALE_BRIGHT,
                avatarSetId = YOUNG_MAN,
                vibe = "Easygoing hype friend. Loyal, goofy, always in your corner.",
                defaultStyle = CompanionStyle(concise = 45, calm = 30), // research §6.3 casual, upbeat; §7 energy high, goofy
            ),
            CompanionProfile(
                id = ADULT_MAN,
                defaultName = "Rowan", // TODO(Ko): confirm the default name
                personaPrompt = "persona/adult_man.md",
                voiceHint = VoiceHints.MALE_DEEP,
                avatarSetId = ADULT_MAN,
                vibe = "Calm and steady. Listens first, dry sense of humour.",
                defaultStyle = CompanionStyle(concise = 65, calm = 75), // research §6.4 low-key, economical; §7 energy low, calm
            ),
        )

    val default: CompanionProfile get() = all.first { it.id == DEFAULT_ID }

    /** The companion with [id], or null if unknown. */
    fun find(id: String?): CompanionProfile? = all.firstOrNull { it.id == id }

    /** The companion with [id], or [default] for an unknown/blank id (e.g. a stale pref). Not gated: see [selectableById]. */
    fun byId(id: String?): CompanionProfile = find(id) ?: default

    /** Companions the user can pick: only those with their own art (roster gate; Maya only for now). */
    val selectable: List<CompanionProfile> get() = all.filter(::isSelectable)

    fun isSelectable(profile: CompanionProfile): Boolean = profile.hasOwnArt

    /** The selectable companion with [id], or null if unknown or gated (no own art yet). */
    fun findSelectable(id: String?): CompanionProfile? = find(id)?.takeIf(::isSelectable)

    /** The selectable companion with [id], or [default] (Maya) for an unknown, blank or gated id, e.g. a tester's old pick. */
    fun selectableById(id: String?): CompanionProfile = findSelectable(id) ?: default

    /** The sprite set to draw: the companion's own if bundled, else Maya's. */
    fun avatarSetFor(
        profile: CompanionProfile,
        bundled: Set<String> = AvatarSets.BUNDLED,
    ): String = profile.avatarSetId.takeIf { it in bundled } ?: AvatarSets.MAYA
}
