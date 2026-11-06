package com.kokannadian.companion.voice

import com.kokannadian.companion.voice.piper.PiperVoiceCatalog

/**
 * One step of the debug-only "Play all companion voices" row ([VoiceController.auditionCompanions]).
 *
 * @property piperVoiceId the companion's own Piper voice when it is installed and speaking; null = the system voice
 * @property settings what the speaker got for this companion (hint pitch and rate applied)
 */
data class CompanionAudition(
    val companionId: String,
    val companionName: String,
    val piperVoiceId: String?,
    val settings: VoiceSettings,
) {
    /** e.g. "Kai (John)" or "Kai (system voice)". */
    val label: String
        get() {
            val voice = piperVoiceId?.let { id -> PiperVoiceCatalog.reviewed.firstOrNull { it.id == id }?.displayName ?: id }
            return "$companionName (${voice?.substringBefore(" (") ?: "system voice"})"
        }
}
