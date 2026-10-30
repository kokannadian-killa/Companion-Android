package com.kokannadian.companion.core.text

/**
 * The one place timer lengths become words, shared by start_timer's card summary and result (:actions) and Maya's
 * lines (:chat), so every surface says the same thing.
 *
 * - [length]: the length as a noun ("10 minutes", "1 hour 30 minutes", "1 second").
 * - [adjective]: before "timer" it is a hyphenated **singular** unit ("10-minute", "90-second", "2-hour"), never
 *   "10 minutes timer".
 * - [aTimer]: "a 10-minute timer", "an 8-minute timer"; a length that needs several units and more than an hour
 *   ("1 hour 1 minute 1 second") reads "a timer for 1 hour 1 minute 1 second" instead.
 *
 * The Clock app draws the running timer's own notification; we only pass the user's label (EXTRA_MESSAGE).
 */
object TimerText {
    fun length(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        val parts =
            buildList {
                if (h > 0) add(unit(h, "hour"))
                if (m > 0) add(unit(m, "minute"))
                if (s > 0) add(unit(s, "second"))
            }
        return parts.joinToString(" ").ifEmpty { "0 seconds" }
    }

    /**
     * "N-hour" for whole hours, "N-minute" for whole minutes (90 minutes = "90-minute"), else "N-second" under an
     * hour ("90-second"); null for a mixed length of an hour or more, which has no natural single-unit form.
     */
    fun adjective(seconds: Long): String? =
        when {
            seconds <= 0 -> null
            seconds % 3600 == 0L -> "${seconds / 3600}-hour"
            seconds % 60 == 0L -> "${seconds / 60}-minute"
            seconds < 3600 -> "$seconds-second"
            else -> null
        }

    /** "a 10-minute timer", "an 11-minute timer", "a timer for 1 hour 1 minute 1 second". */
    fun aTimer(seconds: Long): String {
        val adj = adjective(seconds) ?: return "a timer for ${length(seconds)}"
        return "${article(adj.substringBefore('-'))} $adj timer"
    }

    private fun unit(
        n: Long,
        name: String,
    ) = "$n $name" + if (n == 1L) "" else "s"

    /** "an" when the number is said with a vowel sound first: 8, 11, 18, 80–89, 800–899, 8000…, 11 000…, 18 000… */
    private fun article(number: String): String {
        val an = number.startsWith("8") || (number.length % 3 == 2 && (number.startsWith("11") || number.startsWith("18")))
        return if (an) "an" else "a"
    }
}
