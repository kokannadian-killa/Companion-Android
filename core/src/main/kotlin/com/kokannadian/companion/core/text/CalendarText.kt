package com.kokannadian.companion.core.text

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

/**
 * The one wording for add_calendar_event, shared by its approval-card summary and result line (:actions) and Maya's
 * card prompt (:chat), so all three say the same thing. The tool only opens the calendar app's "new event" screen
 * pre-filled; nothing is saved until the user taps Save there, so the copy says "open … filled in", never "add".
 *
 * Title, time and location are each optional and read naturally in any combination:
 * - `your calendar with "Dentist" filled in for 3:00 PM tomorrow at Riverside Clinic`
 * - `your calendar with "Dentist" filled in for 3:00 PM tomorrow`
 * - `your calendar with "Dentist" filled in at Riverside Clinic`
 * - `your calendar with a new event filled in`
 *
 * Title and location are made single-line and capped at [MAX_PART] characters (with "…"), like other card text. The cut
 * lands on a whole character (grapheme), so an emoji is never split. A title that comes already quoted isn't quoted twice.
 *
 * The date and time are written in the language of the copy around them ([copyLocale], the one place all three
 * surfaces read it from), not the phone's locale: this copy is English, so a fr-CA or ko-KR phone also gets
 * "3:00 PM on Mon, Nov 2". The clock follows the phone's 24-hour setting ([is24HourClock]): "15:00 on Mon, Nov 2".
 */
object CalendarText {
    const val MAX_PART = 60

    /**
     * The language the words in this object are written in. It travels with the copy: when a translated calendar copy
     * ships, it brings its own value and the date follows it, with no change to the three call sites.
     */
    const val COPY_LANGUAGE = "en"

    /**
     * The locale the card summary, Maya's prompt and the result line all format the date and time in: the shown copy's
     * ([COPY_LANGUAGE]), so the date never comes out in another language than the sentence it sits in.
     */
    fun copyLocale(): Locale = COPY_LOCALES[COPY_LANGUAGE] ?: Locale.forLanguageTag(COPY_LANGUAGE)

    /** English copy reads US-style dates ("Mon, Nov 2"). */
    private val COPY_LOCALES = mapOf("en" to Locale.US)

    /**
     * The phone's 24-hour setting (`DateFormat.is24HourFormat(context)`). :actions installs the real one when its graph
     * is created (`ActionsGraph.create`); tests set it and put it back. 12-hour until then.
     */
    @Volatile
    var is24HourClock: () -> Boolean = { false }

    /** Allow only opens the calendar with the event filled in; the user saves it there (matches [result]'s "Tap Save"). */
    const val PROMPT_END = "Tap Allow, then tap Save there to keep it."

    /** Approval card summary: `open your calendar with "Dentist" filled in for 3:00 PM tomorrow`. */
    fun summary(
        title: String?,
        whenText: String?,
        location: String?,
    ): String = "open " + details(title, whenText, location)

    /** Maya's Allow/Deny prompt: `Want me to open your calendar with … filled in …? Tap Allow, then tap Save there to keep it.` */
    fun prompt(
        title: String?,
        whenText: String?,
        location: String?,
    ): String = "Want me to open ${details(title, whenText, location)}? $PROMPT_END"

    /** The tool's result once the calendar app opened: `Opened your calendar with … filled in …. Tap Save to keep it.` */
    fun result(
        title: String?,
        whenText: String?,
        location: String?,
    ): String = "Opened ${details(title, whenText, location)}. Tap Save to keep it."

    /** The shared middle: `your calendar with "Dentist" filled in for 3:00 PM tomorrow at Riverside Clinic`. */
    fun details(
        title: String?,
        whenText: String?,
        location: String?,
    ): String =
        buildString {
            append("your calendar with ")
            append(clean(unquote(title), MAX_PART)?.let { "\"$it\"" } ?: "a new event")
            append(" filled in")
            clean(whenText, Int.MAX_VALUE)?.let { append(" for ").append(it) }
            clean(location, MAX_PART)?.let { append(" at ").append(it) }
        }

    /**
     * The event's start in words: "3:00 PM today", "9:00 AM tomorrow", "3:00 PM on Mon, Nov 2" (", 2027" another year);
     * "15:00 tomorrow" / "15:00 on Mon, Nov 2" with the 24-hour clock. English copy uses "h:mm a" or "HH:mm"; any other
     * copy language uses its own short time pattern.
     */
    fun describeWhen(
        start: LocalDateTime,
        today: LocalDate,
        locale: Locale = copyLocale(),
        is24Hour: Boolean = is24HourClock(),
    ): String {
        val time = start.format(DateTimeFormatter.ofPattern(timePattern(locale, is24Hour), locale)).replace(NARROW_SPACES, " ")
        val day = start.toLocalDate()
        return when (day) {
            today -> "$time today"
            today.plusDays(1) -> "$time tomorrow"
            else ->
                "$time on " +
                    day.format(DateTimeFormatter.ofPattern(if (day.year == today.year) "EEE, MMM d" else "EEE, MMM d, yyyy", locale))
        }
    }

    // Newer JDK/ICU data put a (narrow) no-break space before AM/PM or around "h"; card text uses plain spaces.
    private val NARROW_SPACES = Regex("[\u00A0\u202F]")

    private fun timePattern(
        locale: Locale,
        is24Hour: Boolean,
    ): String =
        when {
            locale.language == "en" -> if (is24Hour) "HH:mm" else "h:mm a"
            else -> DateTimeFormatterBuilder.getLocalizedDateTimePattern(null, FormatStyle.SHORT, IsoChronology.INSTANCE, locale)
        }

    private val QUOTE_PAIRS = listOf("\"" to "\"", "\u201C" to "\u201D", "\u00AB" to "\u00BB", "'" to "'", "\u2018" to "\u2019")

    /** `"Dentist"` / `“Dentist”` / `« Dentist »` → `Dentist`; inner double quotes become single ones, so the card never nests them. */
    private fun unquote(s: String?): String? {
        var t = s?.trim() ?: return null
        while (true) {
            val pair = QUOTE_PAIRS.firstOrNull { (o, c) -> t.length >= o.length + c.length && t.startsWith(o) && t.endsWith(c) } ?: break
            t = t.substring(pair.first.length, t.length - pair.second.length).trim()
        }
        return t.replace(Regex("[\"\u201C\u201D]"), "'")
    }

    private fun clean(
        s: String?,
        max: Int,
    ): String? {
        val one = s?.replace(Regex("\\s+"), " ")?.trim()
        if (one.isNullOrEmpty()) return null
        return if (one.length > max) cut(one, max - 1).trimEnd() + "…" else one
    }

    /**
     * The longest prefix of at most [max] chars that ends between whole characters: never inside a surrogate pair, and
     * never inside an emoji built from several code points (ZWJ sequences, skin tones, variation selectors, keycaps, tag
     * flags, regional-indicator flags) or before a combining mark. Done by hand so it's the same on every runtime
     * (the JDK 17 character BreakIterator splits flags and ZWJ sequences).
     */
    private fun cut(
        s: String,
        max: Int,
    ): String {
        if (s.length <= max) return s
        var end = max.coerceAtLeast(0)
        if (end > 0 && Character.isLowSurrogate(s[end]) && Character.isHighSurrogate(s[end - 1])) end--
        while (end > 0) {
            val after = s.codePointAt(end)
            val before = s.codePointBefore(end)
            val joined = isExtender(after) || before == ZWJ || (isRegional(before) && isRegional(after) && regionalRun(s, end) % 2 == 1)
            if (!joined) break
            end -= Character.charCount(before)
        }
        return s.substring(0, end)
    }

    private const val ZWJ = 0x200D

    private fun isRegional(cp: Int) = cp in 0x1F1E6..0x1F1FF

    /** How many regional indicators sit right before [end] (an odd count means [end] is in the middle of a flag). */
    private fun regionalRun(
        s: String,
        end: Int,
    ): Int {
        var n = 0
        var i = end
        while (i > 0 && isRegional(s.codePointBefore(i))) {
            n++
            i -= Character.charCount(s.codePointBefore(i))
        }
        return n
    }

    private fun isExtender(cp: Int): Boolean =
        cp == ZWJ ||
            cp in 0xFE00..0xFE0F ||
            cp in 0x1F3FB..0x1F3FF ||
            cp == 0x20E3 ||
            cp in 0xE0020..0xE007F ||
            Character.getType(cp).let {
                it == Character.NON_SPACING_MARK.toInt() ||
                    it == Character.ENCLOSING_MARK.toInt() ||
                    it == Character.COMBINING_SPACING_MARK.toInt()
            }
}
