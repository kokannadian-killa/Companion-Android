package com.kokannadian.companion.voice

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** Speech-output lifecycle, so the avatar can switch to `AvatarState.TALKING` while she speaks. */
sealed interface UtteranceEvent {
    val utteranceId: String

    data class Started(
        override val utteranceId: String,
    ) : UtteranceEvent

    /** [interrupted] is true when stop() or a barge-in cut it short, [failed] when the engine reported an error. */
    data class Done(
        override val utteranceId: String,
        val interrupted: Boolean = false,
        val failed: Boolean = false,
    ) : UtteranceEvent
}

/** Implemented by synthesizers that report utterance start/done. */
interface UtteranceEvents {
    val utteranceEvents: SharedFlow<UtteranceEvent>

    /** True from the first Started until the last pending utterance is Done. */
    val isSpeaking: StateFlow<Boolean>
}
