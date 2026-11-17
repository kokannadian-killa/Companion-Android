package com.kokannadian.companion.chat.m2

import com.kokannadian.companion.chat.json.MiniJson
import com.kokannadian.companion.core.tools.ToolNames
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Scores a model's (or parser's) tool call against a fixture case.
 *
 * Comparison rules (also in `m2/tool-accuracy.json` → `scoring`):
 * - Tool name must match exactly ([ToolNames] wire name).
 * - Required expected arg fields must match; extra optional fields in the got args are allowed.
 * - Text-like fields (`text`, `body`, `title`, `label`, `app_name`) are compared after lowercasing
 *   and stripping punctuation. Every expected token must appear in the got value, so "call mom"
 *   matches "please call your mom". `create_note` also accepts `text` as an alias for `body`;
 *   `open_app` also accepts `name` / `app`, and a small typo/alias list (spoitfy → Spotify).
 * - `in_minutes` must be the same integer. `start_timer` accepts `seconds`, or `minutes * 60`.
 * - `hour` and `minute` are exact 24-hour integers (string numbers are coerced).
 * - Relative `at` / `start` / `end` values are scored on local time-of-day (`at_time` / `end_time`
 *   as `HH:mm`). When `at_day` is `today` or `tomorrow`, the got date must be that calendar day
 *   resolved from the eval clock (Monday 2026-11-16 12:00 America/Regina). When `at_day` is a
 *   weekday name, the got date must fall on that weekday (any matching week). A bare "friday" in
 *   the M2 fixture and Actions' "next friday" (Friday of the next Mon–Sun week) therefore both
 *   pass if the got day is a Friday. Wrong-weekday dates still fail, including the original
 *   "Friday 3pm" → 2023-11-08 (a Wednesday) miss.
 * - Duration reminders (`in_minutes`) must use that field; a bare `at` timestamp is not accepted
 *   in its place.
 * - `repeat.freq` must match. `repeat.days`, when expected, is an unordered set of `MON`..`SUN`.
 *   `repeat.interval` is optional; a missing value equals 1 (same as the live schema).
 * - The eval clock is also injected into the model prompt (and the host harness) so relative dates
 *   can be scored exactly.
 */
object ToolAccuracyScorer {
    data class Result(
        val pass: Boolean,
        val reason: String,
    )

    fun score(
        expectedTool: String,
        expectedArgs: Map<String, Any?>,
        gotTool: String?,
        gotArgsJson: String?,
    ): Result {
        if (gotTool == null || gotArgsJson == null) {
            return Result(false, "no tool call")
        }
        if (gotTool != expectedTool) {
            return Result(false, "wrong tool: expected $expectedTool, got $gotTool")
        }
        val got =
            MiniJson.parseObject(gotArgsJson)
                ?: return Result(false, "got args are not a JSON object: $gotArgsJson")
        val reasons = mutableListOf<String>()
        when (expectedTool) {
            ToolNames.SET_REMINDER -> scoreReminder(expectedArgs, got, reasons)
            ToolNames.SET_ALARM -> scoreAlarm(expectedArgs, got, reasons)
            ToolNames.START_TIMER -> scoreTimer(expectedArgs, got, reasons)
            ToolNames.ADD_CALENDAR_EVENT -> scoreCalendar(expectedArgs, got, reasons)
            ToolNames.CREATE_NOTE -> scoreNoteAdd(expectedArgs, got, reasons)
            ToolNames.DELETE_NOTE -> scoreNoteDelete(expectedArgs, got, reasons)
            ToolNames.OPEN_APP -> scoreOpenApp(expectedArgs, got, reasons)
            else -> reasons += "no scorer for $expectedTool"
        }
        return if (reasons.isEmpty()) Result(true, "pass") else Result(false, reasons.joinToString("; "))
    }

    fun score(
        case: ToolAccuracyCases.Case,
        gotTool: String?,
        gotArgsJson: String?,
    ): Result = score(case.expectedTool, case.expectedArgs, gotTool, gotArgsJson)

    internal fun textMatches(
        expected: String,
        got: String,
    ): Boolean {
        val e = normalize(expected)
        val g = normalize(got)
        if (e.isEmpty()) return g.isEmpty()
        if (g.contains(e)) return true
        val tokens = e.split(' ').filter { it.isNotEmpty() && it !in STOPWORDS }
        val expectedTokens = tokens.ifEmpty { e.split(' ').filter { it.isNotEmpty() } }
        val gotTokens = g.split(' ').filter { it.isNotEmpty() }.toSet()
        return expectedTokens.all { it in gotTokens }
    }

    internal fun normalize(s: String): String =
        s
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")

    internal fun canonicalizeApp(name: String): String {
        val n = normalize(name)
        return APP_ALIASES[n] ?: n
    }

    internal fun parseDateTime(raw: String): LocalDateTime? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        for (fmt in DATETIME_FORMATS) {
            try {
                return LocalDateTime.parse(t, fmt)
            } catch (_: DateTimeParseException) {
            }
        }
        // Offset timestamps: drop the zone and take the local fields.
        return try {
            java.time.OffsetDateTime
                .parse(t)
                .toLocalDateTime()
        } catch (_: DateTimeParseException) {
            try {
                java.time.ZonedDateTime
                    .parse(t)
                    .toLocalDateTime()
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }

    internal fun parseTime(raw: String): LocalTime? {
        val t = raw.trim()
        for (fmt in TIME_FORMATS) {
            try {
                return LocalTime.parse(t, fmt)
            } catch (_: DateTimeParseException) {
            }
        }
        return null
    }

    internal fun asInt(v: Any?): Int? =
        when (v) {
            null -> null
            is Number -> v.toInt()
            is String -> v.trim().toIntOrNull()
            else -> null
        }

    private fun scoreReminder(
        expected: Map<String, Any?>,
        got: Map<String, Any?>,
        reasons: MutableList<String>,
    ) {
        val text = got.string("text")
        val wantText = expected.string("text")
        if (wantText != null && (text == null || !textMatches(wantText, text))) {
            reasons += "text: expected to mention \"$wantText\", got ${text ?: "missing"}"
        }
        expected["in_minutes"]?.let { want ->
            val wantN = asInt(want)
            val gotN = asInt(got["in_minutes"])
            if (wantN == null || gotN != wantN) {
                reasons += "in_minutes: expected $wantN, got ${got["in_minutes"] ?: "missing"}"
            }
        }
        scoreWhen(expected, got["at"], "at", reasons)
        expected["repeat"]?.let { scoreRepeat(it, got["repeat"], reasons) }
    }

    private fun scoreAlarm(
        expected: Map<String, Any?>,
        got: Map<String, Any?>,
        reasons: MutableList<String>,
    ) {
        val hour = asInt(expected["hour"])
        val minute = asInt(expected["minute"])
        if (asInt(got["hour"]) != hour) reasons += "hour: expected $hour, got ${got["hour"]}"
        if (asInt(got["minute"]) != minute) reasons += "minute: expected $minute, got ${got["minute"]}"
        expected.string("label")?.let { want ->
            val gotLabel = got.string("label")
            if (gotLabel == null || !textMatches(want, gotLabel)) {
                reasons += "label: expected to mention \"$want\", got ${gotLabel ?: "missing"}"
            }
        }
    }

    private fun scoreTimer(
        expected: Map<String, Any?>,
        got: Map<String, Any?>,
        reasons: MutableList<String>,
    ) {
        val want = asInt(expected["seconds"])
        val seconds = asInt(got["seconds"]) ?: asInt(got["minutes"])?.let { it * 60 }
        if (want == null || seconds != want) {
            reasons += "seconds: expected $want, got ${got["seconds"] ?: got["minutes"] ?: "missing"}"
        }
        expected.string("label")?.let { wantLabel ->
            val gotLabel = got.string("label")
            if (gotLabel == null || !textMatches(wantLabel, gotLabel)) {
                reasons += "label: expected to mention \"$wantLabel\", got ${gotLabel ?: "missing"}"
            }
        }
    }

    private fun scoreCalendar(
        expected: Map<String, Any?>,
        got: Map<String, Any?>,
        reasons: MutableList<String>,
    ) {
        val title = got.string("title")
        val wantTitle = expected.string("title")
        if (wantTitle != null && (title == null || !textMatches(wantTitle, title))) {
            reasons += "title: expected to mention \"$wantTitle\", got ${title ?: "missing"}"
        }
        scoreWhen(expected, got["start"] ?: got["at"], "start", reasons)
        expected.string("end_time")?.let {
            val end = got["end"] ?: got["end_time"]
            if (end == null) {
                reasons += "end: missing"
            } else {
                scoreWhen(mapOf("at_time" to it), end, "end", reasons)
            }
        }
        expected.string("location")?.let { want ->
            val gotLoc = got.string("location")
            if (gotLoc == null || !textMatches(want, gotLoc)) {
                reasons += "location: expected to mention \"$want\", got ${gotLoc ?: "missing"}"
            }
        }
    }

    private fun scoreNoteAdd(
        expected: Map<String, Any?>,
        got: Map<String, Any?>,
        reasons: MutableList<String>,
    ) {
        val body = got.string("body") ?: got.string("text")
        val title = got.string("title")
        val haystack = listOfNotNull(title, body).joinToString(" ")
        val want = expected.string("body")
        if (want != null && (haystack.isBlank() || !textMatches(want, haystack))) {
            reasons += "body: expected to mention \"$want\", got ${body ?: "missing"}"
        }
        expected.string("title")?.let { wantTitle ->
            val title = got.string("title")
            if (title == null || !textMatches(wantTitle, title)) {
                reasons += "title: expected to mention \"$wantTitle\", got ${title ?: "missing"}"
            }
        }
    }

    private fun scoreNoteDelete(
        expected: Map<String, Any?>,
        got: Map<String, Any?>,
        reasons: MutableList<String>,
    ) {
        val want = expected.string("text")
        val text = got.string("text")
        if (want != null && (text == null || !textMatches(want, text))) {
            reasons += "text: expected to mention \"$want\", got ${text ?: "missing"}"
        }
    }

    private fun scoreOpenApp(
        expected: Map<String, Any?>,
        got: Map<String, Any?>,
        reasons: MutableList<String>,
    ) {
        val want = expected.string("app_name")
        val gotName = got.string("app_name") ?: got.string("name") ?: got.string("app")
        if (want == null) return
        if (gotName == null || canonicalizeApp(want) != canonicalizeApp(gotName)) {
            reasons += "app_name: expected $want, got ${gotName ?: "missing"}"
        }
    }

    private fun scoreWhen(
        expected: Map<String, Any?>,
        gotRaw: Any?,
        field: String,
        reasons: MutableList<String>,
    ) {
        val wantTime = expected.string("at_time") ?: return
        if (gotRaw == null) {
            reasons += "$field: missing (expected $wantTime)"
            return
        }
        val parsed = parseDateTime(gotRaw.toString())
        val gotTime = parsed?.toLocalTime() ?: parseTime(gotRaw.toString())
        val expectedTime = parseTime(wantTime)
        if (expectedTime == null || gotTime == null || gotTime.hour != expectedTime.hour || gotTime.minute != expectedTime.minute) {
            reasons += "$field time: expected $wantTime, got $gotRaw"
            return
        }
        val day = expected.string("at_day")?.lowercase() ?: return
        val gotDate = parsed?.toLocalDate()
        val weekday = WEEKDAYS[day]
        if (weekday != null) {
            // Bare weekday names (and Actions holdout rows like "next friday" with at_day=friday)
            // score as "that weekday", not the next occurrence from the eval clock.
            if (gotDate == null) {
                reasons += "$field date: expected a $day, got time-only $gotRaw"
                return
            }
            if (gotDate.dayOfWeek != weekday) {
                reasons += "$field date: expected a $day, got $gotDate"
            }
            return
        }
        val expectedDate = resolveDate(day, expectedTime)
        if (expectedDate == null) return
        if (gotDate == null) {
            reasons += "$field date: expected $expectedDate ($day), got time-only $gotRaw"
            return
        }
        if (gotDate != expectedDate) {
            reasons += "$field date: expected $expectedDate ($day), got $gotDate"
        }
    }

    /**
     * Calendar day for [atDay] (`today`, `tomorrow`, or a weekday name) at [atTime], relative to
     * the fixture eval clock.
     */
    internal fun resolveDate(
        atDay: String,
        atTime: LocalTime,
        now: LocalDateTime = ToolAccuracyCases.NOW,
    ): LocalDate? {
        val day = atDay.lowercase()
        when (day) {
            "today" -> return now.toLocalDate()
            "tomorrow" -> return now.toLocalDate().plusDays(1)
        }
        val weekday = WEEKDAYS[day] ?: return null
        var date = now.toLocalDate()
        val todayAt = LocalDateTime.of(date, atTime)
        if (date.dayOfWeek == weekday && !todayAt.isBefore(now)) return date
        date = date.plusDays(1)
        while (date.dayOfWeek != weekday) {
            date = date.plusDays(1)
        }
        return date
    }

    private fun scoreRepeat(
        expectedRaw: Any?,
        gotRaw: Any?,
        reasons: MutableList<String>,
    ) {
        val expected = asObject(expectedRaw)
        if (expected == null) {
            reasons += "repeat: fixture is not an object"
            return
        }
        val got = asObject(gotRaw) ?: bareRepeat(gotRaw)
        if (got == null) {
            reasons += "repeat: missing or not an object (got $gotRaw)"
            return
        }
        val wantFreq = expected.string("freq")?.lowercase()
        val gotFreq = got.string("freq")?.lowercase()
        if (wantFreq != null && gotFreq != wantFreq) {
            reasons += "repeat.freq: expected $wantFreq, got ${gotFreq ?: "missing"}"
        }
        val wantDays = asStringList(expected["days"])
        if (wantDays != null) {
            val gotDays = asStringList(got["days"])?.map { it.uppercase() }?.toSet()
            if (gotDays != wantDays.map { it.uppercase() }.toSet()) {
                reasons += "repeat.days: expected $wantDays, got ${got["days"] ?: "missing"}"
            }
        }
        // Live schema (#341): interval is optional and a missing value means 1.
        val wantInterval = asInt(expected["interval"]) ?: 1
        val gotInterval = asInt(got["interval"]) ?: 1
        if (wantInterval != gotInterval) {
            reasons += "repeat.interval: expected $wantInterval, got ${got["interval"] ?: "missing (=1)"}"
        }
    }

    private fun bareRepeat(v: Any?): Map<String, Any?>? {
        val s = (v as? String)?.trim()?.lowercase() ?: return null
        return if (s in setOf("daily", "weekdays", "weekly", "monthly")) mapOf("freq" to s) else null
    }

    @Suppress("UNCHECKED_CAST")
    private fun asObject(v: Any?): Map<String, Any?>? =
        when (v) {
            null -> null
            is Map<*, *> -> v as Map<String, Any?>
            is String -> MiniJson.parseObject(v)
            else -> null
        }

    private fun asStringList(v: Any?): List<String>? =
        when (v) {
            null -> null
            is List<*> -> v.map { it.toString() }
            is String -> listOf(v)
            else -> null
        }

    private fun Map<String, Any?>.string(key: String): String? {
        val v = this[key] ?: return null

        val s = v.toString().trim()
        return s.takeIf { it.isNotEmpty() && it != "null" }
    }

    private val DATETIME_FORMATS =
        listOf(
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm[:ss]"),
        )

    private val TIME_FORMATS =
        listOf(
            DateTimeFormatter.ofPattern("H:mm"),
            DateTimeFormatter.ofPattern("HH:mm"),
            DateTimeFormatter.ofPattern("H:mm:ss"),
            DateTimeFormatter.ofPattern("HH:mm:ss"),
        )

    private val STOPWORDS =
        setOf("a", "an", "and", "for", "is", "me", "my", "of", "or", "that", "the", "to")

    private val WEEKDAYS =
        mapOf(
            "monday" to DayOfWeek.MONDAY,
            "tuesday" to DayOfWeek.TUESDAY,
            "wednesday" to DayOfWeek.WEDNESDAY,
            "thursday" to DayOfWeek.THURSDAY,
            "friday" to DayOfWeek.FRIDAY,
            "saturday" to DayOfWeek.SATURDAY,
            "sunday" to DayOfWeek.SUNDAY,
        )

    private val APP_ALIASES =
        mapOf(
            "spotify" to "spotify",
            "spoitfy" to "spotify",
            "spotfy" to "spotify",
            "spotifiy" to "spotify",
            "maps" to "maps",
            "google maps" to "maps",
            "gmail" to "gmail",
            "google mail" to "gmail",
            "google email" to "gmail",
            "chrome" to "chrome",
            "google chrome" to "chrome",
            "camera" to "camera",
            "cam" to "camera",
            "the camera" to "camera",
        )
}
