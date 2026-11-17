package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.Recurrence
import com.kokannadian.companion.actions.reminders.ReminderTime
import com.kokannadian.companion.actions.reminders.Repeat
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

/**
 * The typed `repeat` argument of set_reminder and edit_reminder. The model fills it from the chat, or the offline
 * IntentParser does from English phrases like "every day"; nothing here parses natural language. Shape ([SCHEMA]):
 *
 * `{"freq":"daily"|"weekdays"|"weekly"|"monthly", "interval":N, "days":["MON",...] (weekly only), "until":"YYYY-MM-DD",
 * "count":N}`. `interval` is optional (missing = 1): every Nth day / week / month, up to [Repeat.maxInterval]
 * (365 / 52 / 12); weekdays only take 1.
 *
 * For back-compat the bare strings "none" / "daily" / "weekly" (and "weekdays" / "monthly") are still accepted.
 * Every bad value is an [InvalidArgsException] with a short, friendly message.
 */
internal object RepeatArg {
    const val MAX_COUNT = 1000

    /** `until` at most this far after the first occurrence. */
    const val MAX_UNTIL_YEARS = 10L

    const val SCHEMA =
        """{"type":"object","description":"Optional: makes the reminder repeat. Omit for a one-time reminder.",""" +
            """"properties":{""" +
            """"freq":{"type":"string","enum":["daily","weekdays","weekly","monthly"],""" +
            """"description":"weekdays = Monday to Friday; monthly = same day each month (31st -> last day of shorter months)"},""" +
            """"interval":{"type":"integer","minimum":1,"maximum":365,""" +
            """"description":"Optional, default 1: every N days/weeks/months, e.g. 2 = every other day; """ +
            """max 365 daily, 52 weekly, 12 monthly; weekdays only 1"},""" +
            """"days":{"type":"array","items":{"type":"string","enum":["MON","TUE","WED","THU","FRI","SAT","SUN"]},""" +
            """"minItems":1,"uniqueItems":true,"description":"weekly only; default: the weekday of the first reminder"},""" +
            """"until":{"type":"string","format":"date","description":"Optional last date (inclusive), YYYY-MM-DD"},""" +
            """"count":{"type":"integer","minimum":1,"maximum":1000,""" +
            """"description":"Optional total number of reminders, including the first"}""" +
            """},"required":["freq"],"additionalProperties":false}"""

    private const val FREQ_HELP = "I can repeat reminders daily, on weekdays, weekly or monthly."

    /** @throws InvalidArgsException */
    fun parse(value: Any?): Repeat =
        when (value) {
            null, JSONObject.NULL -> Repeat.NONE
            is String -> {
                val s = value.trim()
                if (s.startsWith("{")) {
                    val o =
                        try {
                            JSONObject(s)
                        } catch (e: JSONException) {
                            throw InvalidArgsException("I couldn't understand how it should repeat.", "repeat is not a JSON object: $s")
                        }
                    parseObject(o)
                } else {
                    Repeat.fromWire(s) ?: throw InvalidArgsException(FREQ_HELP, "repeat must be none|daily|weekdays|weekly|monthly, got $s")
                }
            }
            is JSONObject -> parseObject(value)
            else -> throw InvalidArgsException("I couldn't understand how it should repeat.", "repeat must be an object, got $value")
        }

    private fun parseObject(o: JSONObject): Repeat {
        val freqRaw = o.opt("freq")
        if (freqRaw == null || freqRaw == JSONObject.NULL) {
            throw InvalidArgsException("How often should it repeat? $FREQ_HELP", "repeat.freq is required")
        }
        val freq =
            (freqRaw as? String)?.let { Freq.fromWire(it) }
                ?: throw InvalidArgsException(FREQ_HELP, "repeat.freq must be daily|weekdays|weekly|monthly, got $freqRaw")
        val days = parseDays(o.opt("days"), freq)
        val until =
            when (val u = o.opt("until")) {
                null, JSONObject.NULL -> null
                is String ->
                    try {
                        LocalDate.parse(u.trim().take(10))
                    } catch (e: DateTimeParseException) {
                        throw InvalidArgsException(
                            "I couldn't understand the end date. Use a date like 2026-12-31.",
                            "repeat.until is not an ISO date: $u",
                        )
                    }
                else -> throw InvalidArgsException(
                    "I couldn't understand the end date. Use a date like 2026-12-31.",
                    "repeat.until must be a string",
                )
            }
        val count =
            when (val c = o.opt("count")) {
                null, JSONObject.NULL -> null
                else -> {
                    val d =
                        when (c) {
                            is Number -> c.toDouble()
                            is String -> c.trim().toDoubleOrNull()
                            else -> null
                        }
                    if (d == null || d.isNaN() || d != Math.floor(d) || d < 1 || d > MAX_COUNT) {
                        throw InvalidArgsException(
                            "The number of times should be a whole number from 1 to $MAX_COUNT.",
                            "repeat.count must be an integer 1..$MAX_COUNT, got $c",
                        )
                    }
                    d.toInt()
                }
            }
        val interval = parseInterval(o.opt("interval"), freq)
        return Repeat(freq, days, until, count, interval)
    }

    private fun parseInterval(
        v: Any?,
        freq: Freq,
    ): Int {
        if (v == null || v == JSONObject.NULL) return 1
        val d =
            when (v) {
                is Number -> v.toDouble()
                is String -> v.trim().toDoubleOrNull()
                else -> null
            }
        val max = Repeat.maxInterval(freq)
        if (d == null || d.isNaN() || d != Math.floor(d) || d < 1 || d > max) {
            val msg =
                if (freq == Freq.WEEKDAYS) {
                    "Weekday reminders can't skip weeks. Use a weekly repeat on chosen days with an interval instead."
                } else {
                    "How often should it repeat? Use a whole number from 1 to $max ${INTERVAL_UNITS.getValue(freq)}."
                }
            throw InvalidArgsException(msg, "repeat.interval must be an integer 1..$max for freq=${freq.wire}, got $v")
        }
        return d.toInt()
    }

    private val INTERVAL_UNITS = mapOf(Freq.DAILY to "days", Freq.WEEKLY to "weeks", Freq.MONTHLY to "months")

    private fun parseDays(
        v: Any?,
        freq: Freq,
    ): Set<DayOfWeek> {
        if (v == null || v == JSONObject.NULL) return emptySet()
        if (freq != Freq.WEEKLY) {
            throw InvalidArgsException("Days can only be picked for a weekly reminder.", "repeat.days is only for freq=weekly")
        }
        val arr =
            v as? JSONArray
                ?: throw InvalidArgsException("Which days should it repeat on?", "repeat.days must be an array, got $v")
        if (arr.length() == 0) throw InvalidArgsException("Which days should it repeat on?", "repeat.days is empty")
        val out = LinkedHashSet<DayOfWeek>()
        for (i in 0 until arr.length()) {
            val raw = arr.opt(i)
            val day =
                (raw as? String)?.trim()?.uppercase()?.let { s ->
                    DayOfWeek.entries.firstOrNull { s.length >= 3 && it.name.startsWith(s) }
                }
                    ?: throw InvalidArgsException(
                        "I didn't recognise the day \"$raw\". Use MON, TUE, WED, THU, FRI, SAT or SUN.",
                        "repeat.days[$i] is not a weekday: $raw",
                    )
            out += day
        }
        return out
    }

    /** The first occurrence and the series' anchor for a reminder asked for at [at]. */
    data class Plan(
        val triggerAt: Instant,
        val anchor: LocalDateTime?,
    )

    /**
     * The first occurrence on or after [at] that fits [rule], at [at]'s local time in [zone] ("weekdays" asked for on a
     * Saturday starts Monday; "weekly on MON, WED" asked for on a Tuesday starts Wednesday). One-time: [at] as is.
     * @throws InvalidArgsException if the rule ends before its first occurrence.
     */
    fun plan(
        at: Instant,
        rule: Repeat,
        zone: ZoneId,
    ): Plan {
        if (!rule.isRepeating) return Plan(at, null)
        val local = at.atZone(zone).toLocalDateTime()
        // The first matching day ignores the interval: that day becomes the anchor, so its week / month is period 0.
        val first =
            Recurrence.firstOnOrAfter(local.toLocalDate(), rule.copy(interval = 1), local.toLocalDate())
                ?: throw InvalidArgsException(FREQ_HELP, "no occurrence for $rule")
        val trigger = if (first == local.toLocalDate()) at else Recurrence.instantOf(first, local.toLocalTime(), zone)
        if (rule.until != null) {
            if (rule.until.isBefore(first)) {
                throw InvalidArgsException("The end date is before the first reminder.", "repeat.until ${rule.until} < first $first")
            }
            if (rule.until.isAfter(first.plusYears(MAX_UNTIL_YEARS))) {
                throw InvalidArgsException(
                    "The end date can be at most $MAX_UNTIL_YEARS years away.",
                    "repeat.until more than $MAX_UNTIL_YEARS years ahead",
                )
            }
        }
        return Plan(trigger, LocalDateTime.of(first, local.toLocalTime()))
    }

    /** "every day", "every week on Mon, Wed" ... for messages; "" for one-time. */
    fun label(
        rule: Repeat,
        anchor: LocalDateTime?,
    ): String = ReminderTime.repeatLabel(rule, anchor)
}
