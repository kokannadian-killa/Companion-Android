package com.kokannadian.companion.core.companion

/**
 * One companion's style sliders (Settings), saved per companion id (research §2, Derner et al. 2026: user-controllable
 * style rather than demographic rules; "chattier ↔ more to-the-point"). Both run 0..100 on an absolute scale; each
 * companion starts at its own [CompanionProfile.defaultStyle] (research §7 energy row), and 50 is balanced.
 *
 * Style changes only reply length and tone. It never relaxes the hard rules (PG-13, AI honesty, crisis handling,
 * no pressure to keep chatting), and "playful" means humour, never flirting (flirting is its own opt-in toggle).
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
                concise <= 20 -> "Be chatty: fuller replies (3-5 sentences), and share a little more of your own take."
                concise <= 40 -> "Lean chatty: 2-4 sentences, with a little more detail and warmth than usual."
                concise < 60 -> "Balanced: short, conversational replies (1-4 sentences)."
                concise < 80 -> "Lean concise: 1-2 sentences, straight to the point."
                else -> "Be concise: one short sentence where you can, and skip the small talk."
            }

    /** How playful to be, as one instruction for the system prompt. Playful is about humour only, never flirting. */
    val toneInstruction: String
        get() =
            when {
                calm <= 20 -> "Be extra playful: more jokes, banter and light teasing, always kind."
                calm <= 40 -> "Lean playful: a bit more humour and banter than usual."
                calm < 60 -> "Balanced: warm, with some light humour."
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
