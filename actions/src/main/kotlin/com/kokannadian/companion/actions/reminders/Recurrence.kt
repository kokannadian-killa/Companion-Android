package com.kokannadian.companion.actions.reminders

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** How often a reminder repeats. The wire names are the `repeat.freq` values of set_reminder / edit_reminder. */
enum class Freq(
    val wire: String,
) {
    DAILY("daily"),
    WEEKDAYS("weekdays"),
    WEEKLY("weekly"),
    MONTHLY("monthly"),
    ;

    companion object {
        fun fromWire(s: String?): Freq? = entries.firstOrNull { it.wire.equals(s?.trim(), ignoreCase = true) }
    }
}

/**
 * A reminder's repeat rule. [freq] null = one-time ([NONE]).
 *
 * - [days]: weekly only; empty = the weekday of the series' first reminder (the legacy "weekly").
 * - [until]: last local date (inclusive) an occurrence may fall on.
 * - [count]: total number of occurrences, including the first.
 * - [interval]: every Nth day / week / month (2 = "every other"), counted from the series' anchor (its first
 *   occurrence). 1 = every one (the default; older stored rules have no field). Always 1 for [Freq.WEEKDAYS].
 *   Limits: [maxInterval].
 *
 * The rule never holds natural language: the model or the offline IntentParser fills the typed `repeat` object from the chat.
 */
data class Repeat(
    val freq: Freq?,
    val days: Set<DayOfWeek> = emptySet(),
    val until: LocalDate? = null,
    val count: Int? = null,
    val interval: Int = 1,
) {
    val isRepeating: Boolean get() = freq != null

    /** The `repeat` object of the tool args / results; null for one-time reminders. */
    fun toJsonOrNull(): org.json.JSONObject? {
        val f = freq ?: return null
        return org.json.JSONObject().put("freq", f.wire).apply {
            if (f == Freq.WEEKLY && days.isNotEmpty()) {
                put("days", org.json.JSONArray(DAY_ORDER.filter { it in days }.map { DAY_WIRE.getValue(it) }))
            }
            if (interval > 1) put("interval", interval)
            until?.let { put("until", it.toString()) }
            count?.let { put("count", it) }
        }
    }

    companion object {
        val NONE = Repeat(null)
        val DAILY = Repeat(Freq.DAILY)
        val WEEKDAYS = Repeat(Freq.WEEKDAYS)
        val WEEKLY = Repeat(Freq.WEEKLY)
        val MONTHLY = Repeat(Freq.MONTHLY)

        val DAY_ORDER = DayOfWeek.entries.toList() // MON..SUN
        val DAY_WIRE: Map<DayOfWeek, String> = DAY_ORDER.associateWith { it.name.take(3) }

        /** Largest `interval` per frequency: a year of days, a year of weeks, a year of months; weekdays can't skip. */
        fun maxInterval(freq: Freq): Int =
            when (freq) {
                Freq.DAILY -> 365
                Freq.WEEKLY -> 52
                Freq.MONTHLY -> 12
                Freq.WEEKDAYS -> 1
            }

        /** Legacy string form ("none", "daily", "weekly", also "weekdays"/"monthly"). null/blank → NONE; unknown → null. */
        fun fromWire(s: String?): Repeat? {
            if (s.isNullOrBlank() || s.trim().equals("none", ignoreCase = true)) return NONE
            return Freq.fromWire(s)?.let { Repeat(it) }
        }
    }
}

/**
 * Recurrence math, pure java.time (no Android), in the reminder's zone.
 *
 * Every occurrence is a local date at the series' local time ([Reminder.anchor]), turned into an instant with
 * [ZonedDateTime.of]: in a DST gap (2:30 AM on spring-forward day) it moves forward by the gap (3:30 AM); in an overlap
 * (1:30 AM on fall-back day) it takes the earlier offset, so it fires once. Monthly keeps the anchor's day of month and
 * falls back to the last day of shorter months (31st → Feb 28/29 → Mar 31).
 *
 * [Repeat.interval] N > 1 keeps only every Nth period, counted from the anchor date, so the phase never drifts
 * (missed fires, reboots and zone changes recompute from the same anchor): daily = whole days since the anchor date;
 * weekly = whole Monday-to-Sunday (ISO) weeks since the anchor's week, then the rule's days inside an active week
 * ("every 2 weeks on Mon, Wed"); monthly = calendar months since the anchor's month.
 */
object Recurrence {
    /** Hard stop for loops (catching up years of missed dailies is ~1000s of steps). */
    private const val GUARD = 100_000

    fun instantOf(
        date: LocalDate,
        time: LocalTime,
        zone: ZoneId,
    ): Instant = ZonedDateTime.of(date, time, zone).toInstant()

    private fun weeklyDays(
        rule: Repeat,
        anchorDate: LocalDate,
    ): Set<DayOfWeek> = rule.days.ifEmpty { setOf(anchorDate.dayOfWeek) }

    private fun monthlyDay(
        ym: YearMonth,
        anchorDay: Int,
    ): LocalDate = ym.atDay(minOf(anchorDay, ym.lengthOfMonth()))

    private fun weekStart(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Whether [date] lies in an active period of the rule's interval (always true for interval 1). */
    private fun inPhase(
        date: LocalDate,
        rule: Repeat,
        anchorDate: LocalDate,
    ): Boolean {
        val n = rule.interval.toLong()
        if (n <= 1) return true
        val periods =
            when (rule.freq) {
                Freq.DAILY -> ChronoUnit.DAYS.between(anchorDate, date)
                Freq.WEEKLY -> ChronoUnit.WEEKS.between(weekStart(anchorDate), weekStart(date))
                Freq.MONTHLY -> ChronoUnit.MONTHS.between(YearMonth.from(anchorDate), YearMonth.from(date))
                Freq.WEEKDAYS, null -> return true
            }
        return Math.floorMod(periods, n) == 0L
    }

    /** Whether [date] is one of the rule's dates (ignoring until/count). */
    fun matches(
        date: LocalDate,
        rule: Repeat,
        anchorDate: LocalDate,
    ): Boolean = inPhase(date, rule, anchorDate) && matchesBase(date, rule, anchorDate)

    private fun matchesBase(
        date: LocalDate,
        rule: Repeat,
        anchorDate: LocalDate,
    ): Boolean =
        when (rule.freq) {
            null -> date == anchorDate
            Freq.DAILY -> true
            Freq.WEEKDAYS -> date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
            Freq.WEEKLY -> date.dayOfWeek in weeklyDays(rule, anchorDate)
            Freq.MONTHLY -> date == monthlyDay(YearMonth.from(date), anchorDate.dayOfMonth)
        }

    /** First rule date strictly after [after]. */
    fun nextDate(
        after: LocalDate,
        rule: Repeat,
        anchorDate: LocalDate,
    ): LocalDate? {
        when (rule.freq) {
            null -> return null
            Freq.MONTHLY -> {
                var ym = YearMonth.from(after)
                repeat(2 + rule.interval.coerceAtLeast(1)) {
                    val d = monthlyDay(ym, anchorDate.dayOfMonth)
                    if (d.isAfter(after) && inPhase(d, rule, anchorDate)) return d
                    ym = ym.plusMonths(1)
                }
                return null
            }
            else -> {
                var d = after.plusDays(1)
                // Worst case: the last day of an active week to the first day of the next active one, 7(N-1)+1 days.
                repeat(7 * rule.interval.coerceAtLeast(1) + 1) {
                    if (matches(d, rule, anchorDate)) return d
                    d = d.plusDays(1)
                }
                return null
            }
        }
    }

    /** First rule date on or after [from] (for the first occurrence: "weekdays" asked for on a Saturday → Monday). */
    fun firstOnOrAfter(
        from: LocalDate,
        rule: Repeat,
        anchorDate: LocalDate,
    ): LocalDate? = if (matches(from, rule, anchorDate)) from else nextDate(from, rule, anchorDate)

    /** Whether occurrence number [index] (1-based) on [date] is still inside the rule's until / count. */
    fun withinEnd(
        date: LocalDate,
        index: Int,
        rule: Repeat,
    ): Boolean = (rule.until == null || !date.isAfter(rule.until)) && (rule.count == null || index <= rule.count)

    /** One step of a series: the occurrence after the one on [date] (index [index]), or null when the series is over. */
    data class Occurrence(
        val date: LocalDate,
        val index: Int,
        val at: Instant,
    )

    /**
     * The first occurrence after the one on [currentDate] (number [currentIndex]) whose instant is strictly after
     * [after]. Skipped (missed) occurrences still count toward `count`. null = the series has ended.
     */
    fun advance(
        currentDate: LocalDate,
        currentIndex: Int,
        rule: Repeat,
        anchor: LocalDateTime,
        zone: ZoneId,
        after: Instant,
    ): Occurrence? {
        if (!rule.isRepeating) return null
        var date = currentDate
        var index = currentIndex
        var guard = 0
        while (guard++ < GUARD) {
            date = nextDate(date, rule, anchor.toLocalDate()) ?: return null
            index++
            if (!withinEnd(date, index, rule)) return null
            val at = instantOf(date, anchor.toLocalTime(), zone)
            if (at.isAfter(after)) return Occurrence(date, index, at)
        }
        return null
    }
}
