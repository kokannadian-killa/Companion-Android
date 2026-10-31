package com.kokannadian.companion.voice

import com.kokannadian.companion.core.companion.VoiceHints

/**
 * Each companion's own downloadable Piper voice, picked by its [VoiceHints] value (docs/VOICE.md "Roster voices").
 * Every id here is a [com.kokannadian.companion.voice.piper.LicenseStatus.COMMERCIAL_OK] voice in
 * [com.kokannadian.companion.voice.piper.PiperVoiceCatalog] (public domain; LICENSE-NOTES.md has the sources).
 *
 * The Android system voice stays the default. A companion's Piper voice is used only when the user has chosen the
 * Piper engine, "Match my companion" is on ([VoiceSettings.piperFollowsCompanion]) and that voice is downloaded;
 * otherwise the system voice speaks with the hint's pitch, rate and gender ([VoiceHintStyle]). A Piper voice the
 * user picked themselves always wins.
 */
object RosterVoices {
    /** Maya, `female_bright`: LJ Speech, the brighter US female voice (median pitch ~190 Hz). */
    const val FEMALE_BRIGHT_VOICE = "en_US-ljspeech-high"

    /** Juno, `female_warm`: Kristin, the warm, lower US female voice (~157 Hz). */
    const val FEMALE_WARM_VOICE = "en_US-kristin-medium"

    /** Kai, `male_bright`: John, the lighter of the two public-domain US male voices (~117 Hz). */
    const val MALE_BRIGHT_VOICE = "en_US-john-medium"

    /** Rowan, `male_deep`: Norman, the deeper US male voice (~107 Hz). */
    const val MALE_DEEP_VOICE = "en_US-norman-medium"

    /** Hint -> Piper voice id, for every known hint. */
    val byHint: Map<String, String> =
        mapOf(
            VoiceHints.FEMALE_BRIGHT to FEMALE_BRIGHT_VOICE,
            VoiceHints.FEMALE_WARM to FEMALE_WARM_VOICE,
            VoiceHints.MALE_BRIGHT to MALE_BRIGHT_VOICE,
            VoiceHints.MALE_DEEP to MALE_DEEP_VOICE,
        )

    /** The companion's own Piper voice id for [hint], or null for a null, blank or unknown hint. */
    fun piperVoiceFor(hint: String?): String? = VoiceHints.resolve(hint)?.let(byHint::get)

    /**
     * The Piper voice the speaker should use, written into [VoiceSettings.piperVoiceId]:
     * - engine is SYSTEM, or the user picked a voice ("Match my companion" off): the user's [VoiceSettings] unchanged;
     * - no companion voice (no or unknown hint): the user's chosen Piper voice, as before roster voices;
     * - otherwise the companion's voice if it is in [installed], else null, so the router speaks with the system
     *   voice (shaped by the hint) rather than another character's Piper voice.
     */
    fun applyCompanionVoice(
        settings: VoiceSettings,
        companionVoice: String?,
        installed: Set<String>,
    ): VoiceSettings {
        if (settings.engine != TtsEngineChoice.PIPER || !settings.piperFollowsCompanion) return settings
        companionVoice ?: return settings
        return settings.copy(piperVoiceId = companionVoice.takeIf { it in installed })
    }
}
