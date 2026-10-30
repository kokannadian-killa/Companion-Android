package com.kokannadian.companion.chat.llm

/**
 * Incremental stop-string detection over a stream of text deltas.
 * Holds back any tail that could be the beginning of a stop string so it is never shown.
 */
class StopStringMatcher(
    private val stops: List<String>,
) {
    private val buffer = StringBuilder()
    var stopped = false
        private set

    /** Feed a delta; returns the text that is safe to emit now. */
    fun push(delta: String): String {
        if (stopped) return ""
        buffer.append(delta)
        val text = buffer.toString()
        val hit = stops.filter { it.isNotEmpty() }.mapNotNull { s -> text.indexOf(s).takeIf { it >= 0 } }.minOrNull()
        if (hit != null) {
            stopped = true
            buffer.clear()
            return text.substring(0, hit)
        }
        val hold = longestSuffixThatIsStopPrefix(text)
        val emit = text.substring(0, text.length - hold)
        buffer.delete(0, emit.length)
        return emit
    }

    /** Flush whatever is held back once generation ended without hitting a stop string. */
    fun flush(): String = if (stopped) "" else buffer.toString().also { buffer.clear() }

    private fun longestSuffixThatIsStopPrefix(text: String): Int {
        var best = 0
        for (s in stops) {
            val max = minOf(s.length - 1, text.length)
            for (len in max downTo 1) {
                if (len <= best) break
                if (text.regionMatches(text.length - len, s, 0, len)) {
                    best = len
                    break
                }
            }
        }
        return best
    }
}
