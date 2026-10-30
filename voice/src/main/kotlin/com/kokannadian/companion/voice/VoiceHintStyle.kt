package com.kokannadian.companion.voice

import com.kokannadian.companion.core.companion.VoiceHints
import java.util.Locale

/**
 * How a companion's [VoiceHints] value shapes speech output (agreed with Persona & Chat; docs/VOICE.md "Voice hints").
 * [pitch] and [rate] multiply the user's own slider values; [gender] only steers the best-effort system voice choice.
 */
data class VoiceHintStyle(
    val pitch: Float = 1.0f,
    val rate: Float = 1.0f,
    val gender: Gender? = null,
) {
    enum class Gender { FEMALE, MALE }

    companion object {
        /** Null, blank or unknown hint: the plain default voice. */
        val DEFAULT = VoiceHintStyle()

        fun forHint(hint: String?): VoiceHintStyle =
            when (VoiceHints.resolve(hint)) {
                VoiceHints.FEMALE_BRIGHT -> VoiceHintStyle(pitch = 1.12f, gender = Gender.FEMALE) // Maya
                VoiceHints.FEMALE_WARM -> VoiceHintStyle(pitch = 0.95f, gender = Gender.FEMALE)
                VoiceHints.MALE_BRIGHT -> VoiceHintStyle(pitch = 1.0f, gender = Gender.MALE)
                VoiceHints.MALE_DEEP -> VoiceHintStyle(pitch = 0.8f, rate = 0.9f, gender = Gender.MALE)
                else -> DEFAULT
            }

        /**
         * Name fragments that mark a system voice's gender on common engines. Android's Voice API has no gender
         * field, so this is best-effort: Google's en-US voice codes, Samsung-style `f00`/`m00`, and plain words.
         */
        internal val FEMALE_MARKERS = listOf("female", "-sfg-", "-tpc-", "-tpf-", "-iob-", "-iog-", "f00", "f01")
        internal val MALE_MARKERS = listOf("-male", "_male", "#male", "-iol-", "-iom-", "-tpd-", "m00", "m01")

        /**
         * The settings actually sent to the speaker: the user's [settings] with [style] applied. Rate and pitch are
         * the user's values times the hint's (then clamped). A voice the user picked always wins; otherwise a voice
         * that looks like [style]'s gender in the device language, or null (engine default) if none does.
         */
        fun effectiveSettings(
            settings: VoiceSettings,
            style: VoiceHintStyle,
            voices: List<TtsVoice>,
            language: String = Locale.getDefault().language,
        ): VoiceSettings {
            if (style == DEFAULT) return settings
            return settings.copy(
                pitch = VoiceSettings.clampPitch(settings.pitch * style.pitch),
                speechRate = VoiceSettings.clampRate(settings.speechRate * style.rate),
                voiceName = settings.voiceName ?: pickVoice(style.gender, voices, language),
            )
        }

        /** Best-effort: the first installed voice in [language] whose name marks it as [gender]; null if none. */
        fun pickVoice(
            gender: Gender?,
            voices: List<TtsVoice>,
            language: String = Locale.getDefault().language,
        ): String? {
            gender ?: return null
            val markers = if (gender == Gender.FEMALE) FEMALE_MARKERS else MALE_MARKERS
            val other = if (gender == Gender.FEMALE) MALE_MARKERS else FEMALE_MARKERS
            return voices
                .asSequence()
                .filter { Locale.forLanguageTag(it.languageTag).language == language }
                .firstOrNull { v ->
                    val n = v.name.lowercase()
                    markers.any { it in n } && other.none { it in n }
                }?.name
        }
    }
}
