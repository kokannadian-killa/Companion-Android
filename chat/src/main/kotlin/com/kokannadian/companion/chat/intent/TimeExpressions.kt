package com.kokannadian.companion.chat.intent

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Deterministic extraction of time phrases from typed text, relative to an injected "now"
 * (device-local, no zone math: tools take ISO-8601 local date-times per docs/TOOLS.md).
 *
 * Understands: "at 5pm", "5:30 pm", "17:30", "at 9", "noon", "midnight", "in 20 minutes",
 * "in an hour", "in half an hour", "in 2 hours 15 minutes", "today", "tonight", "tomorrow",
 * "tomorrow morning", "on friday", "next monday", and combinations ("tomorrow at 9").
 */
object TimeExpressions {

    data class Found(val dateTime: LocalDateTime, val remainder: String, val explicitDay: Boolean)

    private const val NUM_WORDS = "a|an|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|fifteen|twenty|thirty|forty|forty-five|fifty|sixty|ninety|half an?"
    private val unitRe = "(seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h)"

    /** "2 hours 15 minutes", "an hour", "half an hour", "90 seconds", "10m". Returns seconds or null. */
    fun parseDurationSeconds(text: String): Long? {
        val t = text.lowercase().trim()
        if (Regex("^half an? hour$").matches(t)) return 1800
        // (?<!\d): a number starts only where a digit run starts, so a long run of digits is scanned once, not once per digit.
        val part = Regex("(?<!\\d)(\\d+(?:\\.\\d+)?|$NUM_WORDS)\\s*-?\\s*$unitRe\\b")
        var total = 0.0
        var lastUnit = 0L
        for (m in part.findAll(t)) {
            val n = numberOf(m.groupValues[1]) ?: return null
            lastUnit = unitSeconds(m.groupValues[2])
            total += n * lastUnit
        }
        if (lastUnit == 0L) return null
        if (t.contains("and a half")) total += 0.5 * lastUnit
        return total.toLong().takeIf { it > 0 }
    }

    private fun unitSeconds(u: String): Long = when {
        u.startsWith("h") -> 3600
        u.startsWith("m") -> 60
        else -> 1
    }

    private fun numberOf(w: String): Double? = w.toDoubleOrNull() ?: when (w.trim()) {
        "a", "an", "one" -> 1.0; "two" -> 2.0; "three" -> 3.0; "four" -> 4.0; "five" -> 5.0; "six" -> 6.0
        "seven" -> 7.0; "eight" -> 8.0; "nine" -> 9.0; "ten" -> 10.0; "eleven" -> 11.0; "twelve" -> 12.0
        "fifteen" -> 15.0; "twenty" -> 20.0; "thirty" -> 30.0; "forty" -> 40.0; "forty-five" -> 45.0
        "fifty" -> 50.0; "sixty" -> 60.0; "ninety" -> 90.0
        else -> if (w.startsWith("half")) 0.5 else null
    }

    /** Clock time like "5pm", "5:30 pm", "17:30", "9", "noon". [assumeFutureFrom] picks am/pm for bare hours. */
    fun parseClock(text: String, assumeFutureFrom: LocalTime? = null): LocalTime? {
        val t = text.lowercase().trim().replace(".", "")
        when (t) { "noon", "midday" -> return LocalTime.NOON; "midnight" -> return LocalTime.MIDNIGHT }
        val m = clockRe.matchEntire(t) ?: return null
        var h = m.groupValues[1].toInt()
        val min = m.groupValues[2].takeIf { it.isNotEmpty() }?.toInt() ?: 0
        val ampm = m.groupValues[3]
        if (min > 59) return null
        when {
            ampm.startsWith("a") -> { if (h !in 1..12) return null; if (h == 12) h = 0 }
            ampm.startsWith("p") -> { if (h !in 1..12) return null; if (h != 12) h += 12 }
            else -> {
                if (h > 23) return null
                // Bare "5" / "5:30": 24h if >12 or zero-padded ("07:00"); otherwise the next upcoming of am/pm.
                val zeroPadded = m.groupValues[1].length == 2 && m.groupValues[1].startsWith("0")
                if (h in 1..11 && !zeroPadded && assumeFutureFrom != null) {
                    val am = LocalTime.of(h, min)
                    if (!am.isAfter(assumeFutureFrom)) {
                        val pm = LocalTime.of(h + 12, min)
                        if (pm.isAfter(assumeFutureFrom)) h += 12
                    }
                }
            }
        }
        return LocalTime.of(h, min)
    }

    private val clockRe = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a m|p m|a|p)?")
    private const val CLOCK = "(?:\\d{1,2}(?::\\d{2})?\\s*(?:a\\.?m\\.?|p\\.?m\\.?)?|noon|midday|midnight)"
    private const val DAYS = "monday|tuesday|wednesday|thursday|friday|saturday|sunday|mon|tue|tues|wed|thu|thur|thurs|fri|sat|sun"

    private val relativeRe = Regex("\\bin\\s+((?:(?:\\d+(?:\\.\\d+)?|$NUM_WORDS)\\s*-?\\s*$unitRe\\b(?:\\s*(?:and\\s+)?)?)+(?:a half\\b)?|half an? hour)", RegexOption.IGNORE_CASE)
    private val dayRe = Regex("\\b(?:(today|tonight|tomorrow|tmrw|tmr)(?:\\s+(morning|afternoon|evening|night))?|(?:on\\s+|next\\s+|this\\s+)?($DAYS)\\b)", RegexOption.IGNORE_CASE)
    private val atClockRe = Regex("(?:\\bat|@|\\bby|\\bfor)\\s*($CLOCK)(?![\\w:])(?!\\s*(?:minutes?|mins?|seconds?|secs?|hours?|hrs?|days?|weeks?|people|persons?)\\b)", RegexOption.IGNORE_CASE)
    private val bareClockRe = Regex("(?<![\\w:])(\\d{1,2}:\\d{2}\\s*(?:a\\.?m\\.?|p\\.?m\\.?)?|\\d{1,2}\\s*(?:a\\.?m\\.?|p\\.?m\\.?)|noon|midnight)(?![\\w:])", RegexOption.IGNORE_CASE)

    /**
     * Find a point in time in [text]. Returns the resolved local date-time and the text with the
     * time phrase removed, or null if no time phrase is present.
     */
    fun find(text: String, now: LocalDateTime): Found? {
        relativeRe.find(text)?.let { m ->
            val secs = parseDurationSeconds(m.groupValues[1]) ?: return@let
            val at = now.plusSeconds(secs).let { if (secs >= 60) it.truncatedTo(ChronoUnit.MINUTES) else it.truncatedTo(ChronoUnit.SECONDS) }
            return Found(at, cut(text, m.range), explicitDay = false)
        }
        var rest = text
        var date: LocalDate? = null
        var partOfDay: String? = null
        dayRe.find(rest)?.let { m ->
            val word = m.groupValues[1].lowercase()
            partOfDay = m.groupValues[2].lowercase().ifEmpty { null }
            date = when {
                word == "today" -> now.toLocalDate()
                word == "tonight" -> { partOfDay = partOfDay ?: "night"; now.toLocalDate() }
                word.startsWith("t") && word != "today" && word != "tonight" -> now.toLocalDate().plusDays(1)
                else -> {
                    val dow = dayOf(m.groupValues[3].lowercase())
                    val isNext = m.value.lowercase().startsWith("next")
                    var d = now.toLocalDate().with(TemporalAdjusters.next(dow))
                    if (isNext && d.minusDays(7).isAfter(now.toLocalDate())) d = d.plusDays(7)
                    d
                }
            }
            rest = cut(rest, m.range)
        }
        val clockMatch = atClockRe.find(rest) ?: bareClockRe.find(rest)
        var time: LocalTime? = null
        if (clockMatch != null) {
            val raw = clockMatch.groupValues[1]
            val hint = when (partOfDay) {
                "afternoon", "evening", "night" -> LocalTime.of(11, 59)
                "morning" -> null
                else -> if (date == null || date == now.toLocalDate()) now.toLocalTime() else LocalTime.of(6, 59)
            }
            time = parseClock(raw, hint)
            if (time != null) rest = cut(rest, clockMatch.range)
        }
        if (date == null && time == null) return null
        if (time == null) time = when (partOfDay) {
            "morning" -> LocalTime.of(9, 0); "afternoon" -> LocalTime.of(15, 0)
            "evening" -> LocalTime.of(18, 0); "night" -> LocalTime.of(20, 0)
            else -> LocalTime.of(9, 0)
        }
        var dt = LocalDateTime.of(date ?: now.toLocalDate(), time)
        if (date == null && !dt.isAfter(now)) dt = dt.plusDays(1) // "at 5pm" when it's already 6pm -> tomorrow
        return Found(dt, rest, explicitDay = date != null)
    }

    private fun dayOf(w: String): DayOfWeek = when {
        w.startsWith("mon") -> DayOfWeek.MONDAY; w.startsWith("tue") -> DayOfWeek.TUESDAY
        w.startsWith("wed") -> DayOfWeek.WEDNESDAY; w.startsWith("thu") -> DayOfWeek.THURSDAY
        w.startsWith("fri") -> DayOfWeek.FRIDAY; w.startsWith("sat") -> DayOfWeek.SATURDAY
        else -> DayOfWeek.SUNDAY
    }

    private fun cut(s: String, r: IntRange) = (s.substring(0, r.first) + " " + s.substring(r.last + 1)).replace(Regex("\\s+"), " ").trim()
}
