package com.kokannadian.companion.core.companion

/**
 * The user's style sliders (Settings), applied to whichever companion is active (research §2: user-controllable
 * style rather than demographic rules). Both run 0..100; 50 = the companion's natural style.
 *
 * @property concise 0 = chatty … 100 = concise.
 * @property calm 0 = playful … 100 = calm.
 */
data class CompanionStyle(
    val concise: Int = NEUTRAL,
    val calm: Int = NEUTRAL,
) {
    init {
        require(concise in RANGE && calm in RANGE) { "style out of range" }
    }

    /** How long replies should be, as one instruction for the system prompt. */
    val lengthInstruction: String
        get() =
            when {
                concise <= 20 -> "Be chatty: fuller replies (3-5 sentences), and share a little about your own day."
                concise <= 40 -> "Lean chatty: a little more detail and warmth than usual."
                concise < 60 -> "Balanced: short, conversational replies (1-4 sentences)."
                concise < 80 -> "Lean concise: 1-2 sentences, straight to the point."
                else -> "Be concise: one short sentence where you can, and skip the small talk."
            }

    /** How playful to be, as one instruction for the system prompt. */
    val toneInstruction: String
        get() =
            when {
                calm <= 20 -> "Be extra playful: more jokes and banter, always kind."
                calm <= 40 -> "Lean playful: a bit more humour than usual."
                calm < 60 -> "Your natural mix of warmth and humour."
                calm < 80 -> "Lean calm: gentle and low-key, fewer jokes."
                else -> "Be calm: soothing and steady, very few jokes, no exclamation marks."
            }

    companion object {
        const val NEUTRAL = 50
        val RANGE = 0..100

        /** Clamps stored or slider values into range. */
        fun of(
            concise: Int,
            calm: Int,
        ) = CompanionStyle(concise.coerceIn(RANGE), calm.coerceIn(RANGE))
    }
}
