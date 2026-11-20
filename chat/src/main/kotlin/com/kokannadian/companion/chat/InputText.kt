package com.kokannadian.companion.chat

/**
 * A message as the chat's checks see it. "Zalgo" text (one letter carrying thousands of combining marks, a common
 * copy-paste meme) made every `\b` in the safety and intent regexes walk back over the whole run (java.util.regex
 * Pattern.hasBaseCharacter), so one such message kept the main thread busy for minutes (an ANR). Runs of combining
 * marks are cut to [MAX_MARKS] per letter: every real script needs fewer (Vietnamese 2, Indic and Thai about 3), so
 * ordinary text, emoji (variation selectors, skin tones, flags, ZWJ sequences), RTL and accented text are unchanged.
 */
object InputText {
    const val MAX_MARKS = 4

    fun tame(text: String): String {
        var run = 0
        var cut = false
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val n = Character.charCount(cp)
            if (isMark(cp)) run++ else run = 0
            if (run <= MAX_MARKS) out.append(text, i, i + n) else cut = true
            i += n
        }
        return if (cut) out.toString() else text
    }

    private fun isMark(cp: Int): Boolean =
        when (Character.getType(cp).toByte()) {
            Character.NON_SPACING_MARK, Character.ENCLOSING_MARK, Character.COMBINING_SPACING_MARK -> true
            else -> false
        }
}
