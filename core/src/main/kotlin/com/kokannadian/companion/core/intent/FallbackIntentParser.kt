package com.kokannadian.companion.core.intent

import com.kokannadian.companion.core.llm.ToolCall
import com.kokannadian.companion.core.tools.ToolNames
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Deterministic, offline fallback intent parser for natural-language action requests (M2, after
 * docs/qa/M2-TOOL-ACCURACY-2026-11-16.md: the on-device model made no tool call for most of them).
 *
 * Given the user's text and the supplied [clock] / [zone], [parse] returns ONE proposed [ToolCall] whose
 * `argsJson` uses the real CompanionTool schemas (docs/TOOLS.md), or null. It only proposes: a caller must still
 * send the call through ToolRegistry.dispatch, so the normal approval card is shown and nothing runs silently.
 *
 * Dates: today / tonight / tomorrow, "in N days" / "in N weeks" (today + N, up to 365 days), and weekday names
 * as defined on [weekdayDate] ("next friday" = Friday of the next Monday-to-Sunday week). Repeats: daily, weekdays,
 * weekly on named days, weekends (weekly SAT+SUN) and monthly on a day number ("on the 15th of every month"); with a
 * `repeat.interval`: "every other day" / "every second day" / "every N days" (daily, 2..365) and "every other week" /
 * "every N weeks" / "fortnightly" (weekly, 2..52) only together with named days ("every 2 weeks on monday",
 * "every other tuesday", "on fridays every other week").
 *
 * Covers set_reminder (incl. typed `repeat`), set_alarm, start_timer, add_calendar_event, create_note,
 * delete_note and open_app. It is deliberately conservative and returns null when:
 * - the text is a question ("what…", "do you…"), a narrative ("I set an alarm yesterday"), or a negated request
 *   ([CommandNegation]: "don't remind me", "stop reminding me", "never mind", and similar; "don't forget to
 *   remind me" and "remind me not to forget" still count as reminders);
 * - a required detail is missing or ambiguous (a one-off reminder on today's bare weekday name, a day but no clock
 *   time, "this weekend", "next week", a bare "on the 15th");
 * - the repeat can't be written in the set_reminder `repeat` schema or would be a guess: "every other week" with no
 *   day (which weekday?), "every second monday" (every other Monday, or the 2nd Monday of the month?), "biweekly"
 *   (twice a week or every two weeks?), "every couple of days", "every other month", "every month" with no day
 *   number, or a monthly day the first upcoming month doesn't have (see [firstOccurrence]). add_calendar_event has
 *   no recurrence at all;
 * - more than one tool would match.
 *
 * Robustness (feature/fallback-robustness): before matching, [prepare] normalises common chat spellings ("tmrw",
 * "tonite", "can u", "me 2", "@", "6.30pm", "five thirty", "half six", "7 o'clock", "around 3pm", "1930") and fixes
 * one-letter typos of the tool keywords ([fixKeywords]: same first letter, edit distance 1, or 2 for 8+ letters,
 * never for the common look-alike words in [KEYWORD_LOOKALIKES]). Slang cues cover delete_note ("nuke / scrub / wipe
 * the X note", "delete the note about X"), reminders ("shoot me a reminder", "hit me up", "text me", "jog my memory",
 * "make sure I …", "…, remind me"), alarms ("6am alarm", "I gotta be up at 6", "wake-up call") and open_app
 * ("bounce me over to X", "crack open X", "lemme check X"), plus "pencil in" for calendar events.
 *
 * A bare alarm hour with no am/pm, part-of-day or wake-up cue ("alarm for 7", "set an alarm at 6:30") is the next of
 * h:mm am / h:mm pm strictly after now (tomorrow's am if both have passed); set_alarm's card names the day. With a day
 * word, "alarm for 7 tomorrow" is 7 am and "alarm for 7 today" the am / pm still ahead today, kept only when the clock
 * app's next ring (hour + minute only) falls on that day; otherwise null.
 * Alarms and note deletes (feature/fallback-alarm-notes): clocks like "ten to 7", "twenty-five past six", "10 past 6",
 * "quarter to 5 am", "7 sharp" and "0600"; relative alarms ("wake me up in 8 hours", "an alarm 20 minutes from now"
 * = now + the duration); "set me an alarm", "alarm me", "get me up", "I need to be awake by", "morning / nap alarm".
 * delete_note also takes "toss out / junk / shred", "the note that starts with X", quoted titles, list notes
 * ("delete my shopping list"), "remove X from my notes", "the X note can go" and "I don't need the X note anymore,
 * delete it". A range such as "nine to five" or "from ten to six" is never read as a clock.
 *
 * open_app names: the built-in [APPS] list, plus [appLabels] (the phone's launcher app labels, e.g. from the Actions
 * AppCatalog; nothing new is queried here), matched exactly or within one typo when that picks a single app.
 *
 * Pure JVM, no Android or JSON dependencies, so :chat and :actions can both use it.
 */
class FallbackIntentParser(
    private val clock: Clock,
    private val zone: ZoneId = clock.zone,
    /** Launcher app labels for open_app matching; empty by default. Must be cheap: called once per [parse]. */
    private val appLabels: () -> Collection<String> = { emptyList() },
) {
    fun parse(text: String): ToolCall? {
        val t = prepare(text) ?: return null
        if (QUESTION_START.containsMatchIn(t)) return null
        if (CommandNegation.isDeclined(t)) return null
        val now = LocalDateTime.ofInstant(clock.instant(), zone).withSecond(0).withNano(0)
        val candidates =
            listOfNotNull(
                note(t),
                deleteNote(t),
                timer(t),
                alarm(t, now),
                reminder(t, now),
                calendar(t, now, asked = text.trimEnd().endsWith('?')),
                openApp(t),
            )
        return candidates.distinctBy { it.name }.singleOrNull()
    }

    // ---- preparation ------------------------------------------------------------------------------------------------

    private fun prepare(raw: String): String? {
        var t =
            raw
                .replace('\u2019', '\'')
                .replace('\u2018', '\'')
                .replace('\u201C', '"')
                .replace('\u201D', '"')
                .replace(Regex("\\s+"), " ")
                .trim()
        if (t.length !in 3..MAX_INPUT) return null
        t = t.trimEnd('.', '!', '?', ' ')
        for ((re, fix) in TYPOS) t = t.replace(re, fix)
        for ((re, fix) in NORMALIZE) t = t.replace(re, fix)
        t = normalizeClockWords(t)
        t = fixKeywords(t)
        t = t.replace(Regex("\\s+"), " ").trim()
        t = t.replaceFirst(INTERJECTION, "").trim()
        return t.ifEmpty { null }
    }

    /** "at five thirty" / "six forty-five am" → "at 5:30" / "6:45 am"; "at half six" → "at 6:30" (British). */
    private fun normalizeClockWords(s: String): String {
        var t =
            CLOCK_WORDS.replace(s) { m ->
                val lead = m.groupValues[1]
                val mer = m.groupValues[4]
                if (lead.isEmpty() && mer.isEmpty()) return@replace m.value
                val h = NUMBER_WORDS[m.groupValues[2].lowercase()] ?: return@replace m.value
                val min = MINUTE_WORDS[m.groupValues[3].lowercase().replace(Regex("[- ]+"), " ")] ?: return@replace m.value
                lead + h + ":" + min.toString().padStart(2, '0') + mer
            }
        t =
            HALF_HOUR_BRITISH.replace(t) { m ->
                val h = m.groupValues[2].toIntOrNull() ?: NUMBER_WORDS[m.groupValues[2].lowercase()]?.toInt()
                if (h == null || h !in 1..12) m.value else m.groupValues[1] + " " + h + ":30"
            }
        return t
    }

    /**
     * One-typo fixes for the tool keywords ("rmeind" → "remind", "dleete" → "delete", "calnedar" → "calendar"): a
     * word of 5+ letters with the keyword's first letter, at edit distance 1 (2 for keywords of 8+ letters), and
     * not a real word that merely looks close ([KEYWORD_LOOKALIKES]: "times", "remain", "deplete", …).
     */
    private fun fixKeywords(s: String): String =
        WORD5.replace(s) { m ->
            val w = m.value
            val lw = w.lowercase()
            if (lw in KEYWORD_LOOKALIKES || KEYWORDS.any { lw.startsWith(it) }) return@replace w
            val hits =
                KEYWORDS.filter { k ->
                    k[0] == lw[0] && osaDistance(lw, k) <= (if (k.length >= 8) 2 else 1)
                }
            hits.singleOrNull() ?: w
        }

    private fun narrative(s: String) = NARRATIVE.containsMatchIn(s)

    // ---- create_note ------------------------------------------------------------------------------------------------

    private fun note(t: String): ToolCall? {
        val req = stripPolite(t)
        for (re in NOTE_WITH_SEPARATOR) {
            val m = re.matchEntire(req) ?: continue
            if (narrative(req.substring(0, m.groups[1]!!.range.first))) return null
            return noteCall(m.groupValues[1], minWords = 2)
        }
        NOTE_ABOUT.matchEntire(req)?.let { m ->
            if (narrative(req.substring(0, m.groups[1]!!.range.first))) return null
            return noteCall(m.groupValues[1], minWords = 1)
        }
        NOTE_SAVE_THAT.matchEntire(req)?.let { m ->
            val body = m.groupValues[1]
            // "save that thought for later" is chat; "save that the wifi code is 1234" states a fact.
            if (!CLAUSE_VERB.containsMatchIn(body)) return null
            return noteCall(body, minWords = 3)
        }
        return null
    }

    private fun noteCall(
        rawBody: String,
        minWords: Int,
    ): ToolCall? {
        val body =
            rawBody
                .trim()
                .trim(',', ';', ':', '-', ' ')
                .replace(TRAILING_FILLER, "")
                .trim()
        if (body.length !in 1..5000 || words(body) < minWords || !body.any { it.isLetter() }) return null
        if (REMINDER_WORDS.containsMatchIn(body)) return null // "keep this: remind me at 6" is a reminder, not a note
        return call(ToolNames.CREATE_NOTE, "body" to body)
    }

    // ---- delete_note ------------------------------------------------------------------------------------------------

    private fun deleteNote(t: String): ToolCall? {
        val req = stripPolite(t)
        // "the note that says call the plumber" names the note; it isn't reported speech.
        if (narrative(req.replace(NOTE_THAT_SAYS, " "))) return null
        val subject =
            DELETE_NOTE_PATTERNS.firstNotNullOfOrNull { re -> re.matchEntire(req)?.groupValues?.get(1) } ?: return null
        val s =
            subject
                .trim()
                .replace(Regex("^(?:(?:the|my|a|an|that|this|old|saved)\\s+)+", RegexOption.IGNORE_CASE), "")
                .trim()
                .let {
                    QUOTED
                        .matchEntire(it)
                        ?.groupValues
                        ?.get(1)
                        ?.trim() ?: it
                }
        if (s.isEmpty() || words(s) > 4 || s.length > 200 || !s.any { it.isLetter() }) return null
        if (NOT_NOTE_SUBJECT.containsMatchIn(s)) return null
        // "delete the last note": a position, not words in the note; delete_note can only match text or an id.
        if (NOTE_POSITION_ONLY.matches(s)) return null
        return call(ToolNames.DELETE_NOTE, "text" to s)
    }

    // ---- start_timer ------------------------------------------------------------------------------------------------

    private fun timer(t: String): ToolCall? {
        val req = stripPolite(t).replace(TRAILING_FILLER, "").trim()
        if (narrative(req)) return null
        if (ALARM_AND_ANOTHER_TOOL.containsMatchIn(req)) return null // "a 10 minute timer and remind me …": two requests
        // "egg timer for 6 minutes", "set an oven timer for 40 minutes": the word before "timer" is its label.
        val leadLabel =
            TIMER_LEAD_LABEL
                .find(req)
                ?.groupValues
                ?.get(1)
                ?.lowercase()
                ?.takeIf { it !in TIMER_LABEL_STOP }
        val explicit = TIMER_CUE.containsMatchIn(req) && (TIMER_REQUEST_START.containsMatchIn(req) || leadLabel != null)
        val thenTell = TIMER_THEN_TELL.matchEntire(req)
        val timeVerb = TIMER_TIME_VERB.matchEntire(req) // "time 8 minutes"
        if (!explicit && thenTell == null && timeVerb == null) return null
        if (TIMER_NOT_START.containsMatchIn(req)) return null
        val durations = DURATION.findAll(req).toList()
        if (durations.size != 1) return null
        val seconds = durationSeconds(durations[0].value) ?: return null
        if (seconds !in 1..86_400) return null
        val label =
            TIMER_LABEL
                .find(req.removeRange(durations[0].range))
                ?.groupValues
                ?.get(1)
                ?.trim()
                ?.takeIf { it.isNotEmpty() && words(it) <= 3 && it.length <= 100 }
                ?: leadLabel
        return call(ToolNames.START_TIMER, "seconds" to seconds, "label" to label)
    }

    // ---- set_alarm --------------------------------------------------------------------------------------------------

    private fun alarm(
        t: String,
        now: LocalDateTime,
    ): ToolCall? {
        val req = stripPolite(t)
        if (narrative(req)) return null
        val cue = ALARM_WORD.containsMatchIn(req) || ALARM_GO_OFF.containsMatchIn(req) || WAKE_CUE.containsMatchIn(req)
        if (!cue || !ALARM_REQUEST_START.containsMatchIn(req)) return null
        if (ALARM_EDIT.containsMatchIn(req)) return null
        if (ALARM_AND_ANOTHER_TOOL.containsMatchIn(req)) return null // "alarm for 7 and remind me to pack": two requests
        if (WEEKDAY.containsMatchIn(req) || findRepeat(req) != null) return null
        if (IN_DAYS.containsMatchIn(req) || UNSUPPORTED_RELATIVE.containsMatchIn(req) || DATE_LEFTOVER.containsMatchIn(req)) return null
        val clocks = findClocks(req)
        // "wake me up in 8 hours", "an alarm 20 minutes from now": now + the duration, when no clock time is named.
        val relative = DURATION_IN.findAll(req).toList() + DURATION_FROM_NOW.findAll(req).toList()
        if (relative.isNotEmpty()) {
            if (clocks.isNotEmpty() || relative.size != 1 || RELATIVE_DAY.containsMatchIn(req)) return null
            val seconds = durationSeconds(relative[0].groupValues[1]) ?: return null
            if (seconds !in 60..86_400) return null
            val at = now.plusSeconds(seconds)
            return call(ToolNames.SET_ALARM, "hour" to at.hour, "minute" to at.minute)
        }
        if (clocks.size != 1) return null
        val c = clocks[0]
        val part =
            partOfDayIn(req) ?: if (WAKE_CUE.containsMatchIn(req) || MORNING_HINT.containsMatchIn(req)) PartOfDay.MORNING else null
        // A day word (feature/alarm-day-words). set_alarm is ACTION_SET_ALARM, hour + minute only: the clock app rings at
        // the NEXT h:mm. So "today" / "tonight" / "tomorrow" is kept only when that next ring falls on the day named;
        // otherwise null (e.g. at 6 am, "alarm for 7 tomorrow" would ring at 7 today). The card names the ring day.
        val days = RELATIVE_DAY.findAll(req).map { it.groupValues[1].lowercase() }.toSet()
        if (days.size > 1) return null
        val dayOffset = days.singleOrNull()?.let { if (it in TOMORROW_WORDS) 1 else 0 }
        val bare = c.fixed == null && c.meridiem == null && !c.twentyFour
        val nowT = now.toLocalTime()
        val time =
            when {
                // "alarm for 7 tomorrow": 7 am tomorrow; a bare 12 tomorrow (noon or midnight?) is left alone.
                bare && part == null && dayOffset == 1 -> if (c.hour == 12) return null else LocalTime.of(c.hour, c.minute)
                // "alarm for 7 today": whichever of 7 am / 7 pm today is still ahead (else null, below).
                else -> resolve(c, part, Mode.ALARM, now) ?: return null
            }
        val ringsTomorrow = !time.isAfter(nowT)
        if (dayOffset != null && ringsTomorrow != (dayOffset == 1)) return null
        return call(ToolNames.SET_ALARM, "hour" to time.hour, "minute" to time.minute)
    }

    // ---- set_reminder -----------------------------------------------------------------------------------------------

    private fun reminder(
        t: String,
        now: LocalDateTime,
    ): ToolCall? {
        if (narrative(t)) return null
        if (WAKE_CUE.containsMatchIn(t)) return null // "buzz me awake at 6", "make sure I'm up at 7": an alarm
        if (REMINDER_AND_ANOTHER_TOOL.containsMatchIn(t)) return null // "… and set an alarm for 6": two requests
        AND_OPEN_APP.find(t)?.let { m -> if (knownApp(m.groupValues[1]) != null) return null } // "… and open spotify"
        if (CLOCK_ALTERNATIVE.containsMatchIn(t)) return null // "at 5 or 6", "at 5 and 6": which one?
        var rest = expandDayAbbrevs(t).replace(WEEKLY_REMINDER_ON, "reminder weekly on ") // "a weekly reminder on tuesdays"
        // 1) "in 10 minutes", "in half an hour"
        val inMatches = DURATION_IN.findAll(rest).toList()
        if (inMatches.size > 1) return null
        var inMinutes: Long? = null
        inMatches.firstOrNull()?.let { m ->
            val secs = durationSeconds(m.groupValues[1]) ?: return null
            if (secs % 60 != 0L || secs < 60) return null
            inMinutes = secs / 60
            rest = cut(rest, m.range)
        }
        if (UNSUPPORTED_RELATIVE.containsMatchIn(rest)) return null
        // 2) repeat ("every morning", "weekdays", "every Monday", "once a week on sunday")
        val repeat = findRepeat(rest)
        if (repeat === RepeatHit.UNSUPPORTED) return null
        repeat?.let { rest = cut(rest, it.range) }
        // 2b) series limits: "for 5 days" (daily) / "for 3 weeks" (weekly on one day) -> count; "until friday" -> until
        var count: Int? = null
        var until: LocalDate? = null
        if (repeat != null) {
            REPEAT_COUNT.find(rest)?.let { m ->
                val n = (m.groupValues[1].toLongOrNull() ?: NUMBER_WORDS[m.groupValues[1].lowercase()])?.toInt() ?: return null
                val unitDays = m.groupValues[2].lowercase().startsWith("day")
                val fits =
                    repeat.interval == 1 &&
                        ((repeat.freq == "daily" && unitDays) || (repeat.freq == "weekly" && repeat.days.size == 1 && !unitDays))
                if (!fits || n !in 2..MAX_REPEAT_COUNT) return null
                count = n
                rest = cut(rest, m.range)
            }
            REPEAT_UNTIL.find(rest)?.let { m ->
                until = untilDate(m.groupValues[1], now.toLocalDate()) ?: return null
                rest = cut(rest, m.range)
            }
            if (REPEAT_LIMIT_LEFTOVER.containsMatchIn(rest)) return null // "until the end of the month", "for a while"
        }
        // 3) day ("tomorrow morning", "this friday", "tonight")
        val days = findDays(rest, now.toLocalDate())
        if (days.size > 1) return null
        val day = days.firstOrNull()
        day?.let { rest = cut(rest, it.range) }
        if (day != null && day.date == null) return null // e.g. "next sunday", "this monday" on a Wednesday
        if (DATE_LEFTOVER.containsMatchIn(rest)) return null // "next week", "on the 15th", "june 3": not resolved here
        // 4) clock ("at 6", "at 9pm", "8:30")
        val clocks = findClocks(rest)
        if (clocks.size > 1) return null
        val clockHit = clocks.firstOrNull()
        clockHit?.let { rest = cut(rest, it.range) }
        val part = repeat?.part ?: day?.part ?: partOfDayIn(rest)
        rest = cut(rest, PART_OF_DAY_PHRASE)

        // What and when
        val text = reminderText(rest) ?: return null
        if (REPEAT_LEFTOVER.containsMatchIn(text)) return null // a repeat we couldn't read ("every weeknight") is not a one-off
        if (inMinutes != null) {
            if (repeat != null || day != null || clockHit != null) return null
            if (inMinutes!! > 525_600) return null
            return call(ToolNames.SET_REMINDER, "text" to text, "in_minutes" to inMinutes)
        }
        if (clockHit == null) return null // a day with no time ("tomorrow") is ambiguous for a fallback
        if (repeat != null) {
            if (day != null) return null
            val time = resolve(clockHit, part, Mode.DAY, now) ?: return null
            val first = firstOccurrence(repeat, time, now) ?: return null
            val rep = linkedMapOf<String, Any?>("freq" to repeat.freq)
            if (repeat.interval > 1) rep["interval"] = repeat.interval
            if (repeat.days.isNotEmpty()) rep["days"] = repeat.days.map { it.name.take(3) }
            until?.let { u ->
                if (u.isBefore(first.toLocalDate())) return null
                rep["until"] = u.toString()
            }
            count?.let { rep["count"] = it }
            return call(ToolNames.SET_REMINDER, "text" to text, "at" to iso(first), "repeat" to rep)
        }
        val at = oneOff(day, clockHit, part, now) ?: return null
        return call(ToolNames.SET_REMINDER, "text" to text, "at" to iso(at))
    }

    private fun reminderText(rest: String): String? {
        val r = stripPolite(rest.trim().trim(',', ';', ':', '-', ' '))
        val m = REMINDER_CUE.find(r)
        if (m == null) {
            // "I need to call the bank at 2pm, remind me": the cue comes last.
            val sm = REMINDER_SUFFIX.matchEntire(r) ?: return null
            return reminderContent(sm.groupValues[1].replaceFirst(SUFFIX_LEAD, ""))
        }
        val cue = m.value.lowercase()
        var content = r.substring(m.range.last + 1).trim()
        if (cue.startsWith("tell me") && !content.startsWith("to ", ignoreCase = true)) return null
        if (cue.startsWith("check in") && !Regex("^(?:about|on|re)\\b", RegexOption.IGNORE_CASE).containsMatchIn(content)) {
            return null
        }
        if (cue.startsWith("let me know") && LET_ME_KNOW_CHAT.containsMatchIn(content)) return null
        if (cue.startsWith("make sure") && Regex("^(?:'m|am)\\b", RegexOption.IGNORE_CASE).containsMatchIn(content)) return null
        repeat(3) { content = content.replaceFirst(CONTENT_LEAD, "").trim() }
        return reminderContent(content)
    }

    private fun reminderContent(raw: String): String? {
        var content = raw.trim()
        content =
            content
                .replace(TRAILING_FILLER, "")
                .trim()
                .trim(',', ';', ':', '-', ' ')
                .replace(Regex("\\s+(?:at|on|for|by|in)$", RegexOption.IGNORE_CASE), "")
                .trim()
        if (content.length !in 2..500) return null
        val meaningful = content.split(' ').filter { it.lowercase() !in PRONOUNS && it.any(Char::isLetter) }
        if (meaningful.isEmpty()) return null
        if (CONTENT_REJECT.containsMatchIn(content)) return null
        return content
    }

    /** "every mon and wed" / "on sat" → full day names, so the repeat and day finders see them. */
    private fun expandDayAbbrevs(s: String): String =
        DAY_ABBREV_RUN.replace(s) { m ->
            DAY_ABBREV.replace(m.value) { a -> DAY_ABBREV_FULL.getValue(a.value.lowercase()) }
        }

    /** "until friday" → the next Friday after [today]; "until tomorrow" → tomorrow. Today's own weekday is ambiguous: null. */
    private fun untilDate(
        raw: String,
        today: LocalDate,
    ): LocalDate? {
        val w = raw.lowercase()
        if (w == "tomorrow") return today.plusDays(1)
        val dow = DayOfWeek.entries.firstOrNull { it.name.lowercase() == w } ?: return null
        if (dow == today.dayOfWeek) return null
        return today.with(
            java.time.temporal.TemporalAdjusters
                .next(dow),
        )
    }

    private fun oneOff(
        day: DayHit?,
        c: ClockHit,
        part: PartOfDay?,
        now: LocalDateTime,
    ): LocalDateTime? {
        val today = now.toLocalDate()
        val date = day?.date
        if (day != null && date == null) return null
        if (date == null) {
            val time = resolve(c, part, Mode.NEXT, now) ?: return null
            var at = LocalDateTime.of(today, time)
            if (!at.isAfter(now)) at = at.plusDays(1)
            return at
        }
        val time = resolve(c, part, if (date == today) Mode.NEXT else Mode.DAY, now) ?: return null
        val at = LocalDateTime.of(date, time)
        return at.takeIf { it.isAfter(now) }
    }

    private fun firstOccurrence(
        r: RepeatHit,
        time: LocalTime,
        now: LocalDateTime,
    ): LocalDateTime? {
        if (r.freq == "monthly") {
            // The tool anchors a monthly series on the first date's day of month (and clamps it in shorter months).
            // So the first date must really be that day: "the 31st" asked in November (no Nov 31) would either skip
            // November or anchor the series on the 30th, so it stays null. Same for "the 30th" once only February is left.
            val day = r.monthDay ?: return null
            var ym = java.time.YearMonth.from(now)
            repeat(2) {
                if (day > ym.lengthOfMonth()) return null
                val at = LocalDateTime.of(ym.atDay(day), time)
                if (at.isAfter(now)) return at
                ym = ym.plusMonths(1)
            }
            return null
        }
        for (i in 0..7) {
            val d = now.toLocalDate().plusDays(i.toLong())
            val fits =
                when (r.freq) {
                    "daily" -> true
                    "weekdays" -> d.dayOfWeek !in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
                    "weekly" -> d.dayOfWeek in r.days
                    else -> false
                }
            val at = LocalDateTime.of(d, time)
            if (fits && at.isAfter(now)) return at
        }
        return null
    }

    // ---- add_calendar_event -----------------------------------------------------------------------------------------

    private fun calendar(
        t: String,
        now: LocalDateTime,
        asked: Boolean = false,
    ): ToolCall? {
        if (narrative(t)) return null
        if (ALARM_AND_ANOTHER_TOOL.containsMatchIn(t)) return null // "… and remind me to call Kim": two requests
        var rest = t
        if (findRepeat(rest) != null || DURATION_IN.containsMatchIn(rest)) return null
        val range = TIME_RANGE.find(rest)
        range?.let { rest = cut(rest, it.range) }
        var durationSecs: Long? = null
        // "for an hour", "for 2 hours", "for half an hour": the event's length (end = start + it).
        EVENT_FOR_DURATION.find(rest)?.let { m ->
            if (range != null) return null
            durationSecs = durationSeconds(m.groupValues[1]) ?: return null
            rest = cut(rest, m.range)
        }
        val today = now.toLocalDate()
        // "on the 21st": this month if that day is still to come (or today), else next month; a day the month
        // doesn't have ("the 31st" in November) is left alone.
        val dayOfMonth = DAY_OF_MONTH.findAll(rest).toList()
        if (dayOfMonth.size > 1) return null
        val domDate =
            dayOfMonth.singleOrNull()?.let { m ->
                rest = cut(rest, m.range)
                dayOfMonthDate(m.groupValues[1].toInt(), today) ?: return null
            }
        val days = findDays(rest, today)
        val day: DayHit
        if (domDate != null) {
            if (days.isNotEmpty()) return null
            day = DayHit(IntRange.EMPTY, domDate, null)
        } else {
            if (days.size != 1) return null
            day = days[0]
            rest = cut(rest, day.range)
        }
        val date = day.date ?: return null
        if (DATE_LEFTOVER.containsMatchIn(rest)) return null
        val part = day.part ?: partOfDayIn(rest)
        val mode = if (date == today) Mode.NEXT else Mode.DAY
        val start: LocalTime
        var end: LocalTime? = null
        if (range != null) {
            if (findClocks(rest).isNotEmpty()) return null
            val a = clockOf(range.groupValues[1]) ?: return null
            val b = clockOf(range.groupValues[2]) ?: return null
            // "from 7 to 9pm": the end's am/pm also applies to a bare start.
            val startPart = part ?: b.meridiem?.let { if (it == 'p') PartOfDay.EVENING else PartOfDay.MORNING }
            start = resolve(a, startPart, mode, now) ?: return null
            end = resolve(b, part ?: startPart, mode, now) ?: return null
            if (!end.isAfter(start)) return null
        } else {
            val clocks = findClocks(rest)
            if (clocks.size != 1) return null
            rest = cut(rest, clocks[0].range)
            start = resolve(clocks[0], part, mode, now) ?: return null
        }
        rest = cut(rest, PART_OF_DAY_PHRASE)
        // Cutting "for thursday at 6pm" out of "... on my calendar for thursday at 6pm" leaves a dangling "for".
        val req =
            stripPolite(rest.trim().trim(',', ';', ':', '-', ' '))
                .replace(Regex("\\s+(?:for|at|on)$", RegexOption.IGNORE_CASE), "")
                .trim()
        var titleRaw: String? = null
        for (re in CALENDAR_PATTERNS) {
            val m = re.matchEntire(req) ?: continue
            titleRaw = m.groupValues[1]
            break
        }
        if (titleRaw == null) {
            CALENDAR_NEED_TIME.matchEntire(req)?.let { m ->
                if (durationSecs != null) return null
                durationSecs = durationSeconds(m.groupValues[1]) ?: return null
                titleRaw = m.groupValues[2]
            }
        }
        // No verb at all: "dentist thursday at 3", "meeting with Sam tomorrow 2pm". Only a short noun phrase that ends
        // in an event word, never a question or a sentence ("I'm free thursday at 3", "lunch tomorrow sounds good").
        if (titleRaw == null && !asked && isEventFragment(req)) titleRaw = req
        var title =
            (titleRaw ?: return null)
                .trim()
                .trim(',', ';', ':', '-', ' ')
                .replace(Regex("\\s+(?:in|for|at|on|to)$", RegexOption.IGNORE_CASE), "")
                .replace(Regex("^(?:a|an|the|my|our)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
        var location: String? = null
        LOCATION_SUFFIX.matchEntire(title)?.let { m ->
            title = m.groupValues[1].replace(Regex("^(?:a|an|the|my|our)\\s+", RegexOption.IGNORE_CASE), "").trim()
            location = m.groupValues[2].trim()
        }
        if (title.isEmpty() || title.length > 200 || words(title) > 8 || !title.any { it.isLetter() }) return null
        if (CONTENT_REJECT.containsMatchIn(title)) return null
        val startAt = LocalDateTime.of(date, start)
        if (!startAt.isAfter(now)) return null
        val endAt =
            when {
                end != null -> LocalDateTime.of(date, end)
                durationSecs != null -> startAt.plusSeconds(durationSecs!!)
                else -> null
            }
        return call(
            ToolNames.ADD_CALENDAR_EVENT,
            "title" to title,
            "start" to iso(startAt),
            "end" to endAt?.let(::iso),
            "location" to location,
        )
    }

    /** "dentist", "yoga class", "meeting with Sam": at most 3 words before an optional "with …", ending in an event word. */
    private fun isEventFragment(req: String): Boolean {
        val m = EVENT_FRAGMENT.matchEntire(req) ?: return false
        val ws = req.lowercase().split(Regex("[\\s,]+")).filter { it.isNotEmpty() }
        if (ws.any { it in FRAGMENT_STOP }) return false
        val head =
            m.groupValues[1]
                .lowercase()
                .replace(Regex("^(?:the|a|an|my|our)\\s+"), "")
                .split(Regex("\\s+"))
        return head.size in 1..3 && head.last() in EVENT_NOUNS
    }

    private fun dayOfMonthDate(
        n: Int,
        today: LocalDate,
    ): LocalDate? {
        if (n !in 1..31) return null
        val month = if (n >= today.dayOfMonth) today.withDayOfMonth(1) else today.withDayOfMonth(1).plusMonths(1)
        return if (n <= month.lengthOfMonth()) month.withDayOfMonth(n) else null
    }

    // ---- open_app ---------------------------------------------------------------------------------------------------

    private fun openApp(t: String): ToolCall? {
        val req = stripPolite(t).replace(TRAILING_FILLER, "").trim()
        if (narrative(req)) return null
        OPEN_HARD.matchEntire(req)?.let { m ->
            val raw = m.groupValues[1].trim()
            val saidApp = m.groupValues[2].isNotEmpty()
            knownApp(raw)?.let { return call(ToolNames.OPEN_APP, "app_name" to it) }
            // "open whats app": the trailing "app" is part of the name.
            if (saidApp) knownApp(raw.replace(" ", "") + "app")?.let { return call(ToolNames.OPEN_APP, "app_name" to it) }
            if (saidApp && raw.isNotEmpty() && words(raw) <= 3 && raw.length <= 100 && !NOT_APP.containsMatchIn(raw)) {
                return call(ToolNames.OPEN_APP, "app_name" to raw)
            }
            return null
        }
        for (re in OPEN_SOFT) {
            val m = re.matchEntire(req) ?: continue
            val name = knownApp(m.groupValues[1].trim().replace(Regex("\\s+app$", RegexOption.IGNORE_CASE), "")) ?: return null
            return call(ToolNames.OPEN_APP, "app_name" to name)
        }
        return null
    }

    private fun appKey(raw: String): String =
        raw
            .lowercase()
            .replace(Regex("^(?:the|my)\\s+"), "")
            .replace(Regex("\\s+app$"), "")
            .replace(Regex("[^a-z0-9 ]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun knownApp(raw: String): String? {
        val key = appKey(raw)
        if (key.isEmpty()) return null
        APPS[key]?.let { return it }
        val labels =
            try {
                appLabels()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .associateBy { appKey(it) }
                    .filterKeys { it.length >= 3 }
            } catch (e: RuntimeException) {
                emptyMap()
            }
        labels[key]?.let { return it }
        val compact = key.replace(" ", "")
        if (compact.length >= 5) {
            val names = APPS + labels
            val close =
                names.keys
                    .filter { it.length >= 5 && osaDistance(compact, it.replace(" ", "")) <= 1 }
                    .map { names.getValue(it) }
                    .toSet()
            if (close.size == 1) return close.first()
        }
        return null
    }

    // ---- time helpers -----------------------------------------------------------------------------------------------

    private enum class PartOfDay { MORNING, AFTERNOON, EVENING, NIGHT }

    private enum class Mode { ALARM, NEXT, DAY }

    private data class ClockHit(
        val hour: Int,
        val minute: Int,
        val meridiem: Char?,
        val twentyFour: Boolean,
        val fixed: LocalTime? = null,
        val range: IntRange = IntRange.EMPTY,
    )

    /** A day phrase; [date] null means it was recognised but is ambiguous (the caller then returns null). */
    private data class DayHit(
        val range: IntRange,
        val date: LocalDate?,
        val part: PartOfDay?,
    )

    private class RepeatHit(
        val range: IntRange,
        val freq: String,
        val days: List<DayOfWeek> = emptyList(),
        val part: PartOfDay? = null,
        val monthDay: Int? = null,
        val interval: Int = 1,
    ) {
        companion object {
            val UNSUPPORTED = RepeatHit(IntRange.EMPTY, "unsupported")
        }
    }

    private fun findClocks(s: String): List<ClockHit> {
        val hits = mutableListOf<ClockHit>()
        var masked = s
        for (re in listOf(CLOCK_QUARTER, CLOCK_AT, CLOCK_BARE)) {
            for (m in re.findAll(masked)) {
                val c = clockOf(m.groupValues[1]) ?: continue
                hits += c.copy(range = m.range)
                masked = masked.replaceRange(m.range, " ".repeat(m.value.length))
            }
        }
        return hits.sortedBy { it.range.first }
    }

    private fun clockOf(raw: String): ClockHit? {
        val t =
            raw
                .lowercase()
                .trim()
                .replace(".", "")
                .replace(Regex("^(?:at|@|for|by)\\s*"), "")
        when (t) {
            "noon", "midday" -> return ClockHit(12, 0, 'p', true, LocalTime.NOON)
            "midnight" -> return ClockHit(0, 0, 'a', true, LocalTime.MIDNIGHT)
        }
        Regex("^($MINUTE_WORDS_RE|\\d{1,2})(?:\\s+minutes?)?\\s+(past|after|to|til|till|before)\\s+(\\S+?)\\s*(am|pm|a m|p m)?$")
            .matchEntire(t)
            ?.let { m ->
                val raw = m.groupValues[1].replace('-', ' ')
                if (raw == "quarter" || raw == "half") return@let
                val mins = raw.toIntOrNull() ?: PAST_TO_MINUTES[raw] ?: return null
                if (mins !in 1..59) return null
                val h = hourOf(m.groupValues[3]) ?: return null
                if (h !in 1..12) return null
                val mer = m.groupValues[4].firstOrNull()
                val to = m.groupValues[2] in setOf("to", "til", "till", "before")
                // "ten to 7" yes; "nine to five" / "2 to 3" are ranges, not 4:51 / 2:58.
                if (to && (mins > 30 || (mins % 5 != 0 && !t.contains("minute")))) return null
                if (!to) return ClockHit(h, mins, mer, false)
                // "ten to 12 pm" is 11:50 am: the meridiem names the hour after, so only keep it below 12.
                return ClockHit(if (h == 1) 12 else h - 1, 60 - mins, if (h == 12) null else mer, false)
            }
        Regex("^(quarter|half)\\s+(past|after|to)\\s+(\\S+?)\\s*(am|pm|a m|p m)?$").matchEntire(t)?.let { m ->
            val mer = m.groupValues[4].firstOrNull()
            val h = hourOf(m.groupValues[3]) ?: return null
            if (h !in 1..12) return null
            return when {
                m.groupValues[1] == "half" && m.groupValues[2] != "to" -> ClockHit(h, 30, mer, false)
                m.groupValues[1] == "quarter" && m.groupValues[2] != "to" -> ClockHit(h, 15, mer, false)
                m.groupValues[1] == "quarter" -> ClockHit(if (h == 1) 12 else h - 1, 45, if (h == 12) null else mer, false)
                else -> null
            }
        }
        val m = Regex("^(\\d{1,2}|$HOUR_WORDS)(?::(\\d{2}))?\\s*(am|pm|a m|p m)?$").matchEntire(t) ?: return null
        val hRaw = m.groupValues[1]
        val h = hourOf(hRaw) ?: return null
        val min = m.groupValues[2].ifEmpty { "0" }.toInt()
        if (min > 59 || h > 23) return null
        val mer = m.groupValues[3].firstOrNull()
        if (mer != null && h !in 1..12) return null
        val twentyFour = mer == null && (h == 0 || h >= 13 || (hRaw.length == 2 && hRaw.startsWith("0")))
        return ClockHit(h, min, mer, twentyFour)
    }

    private fun hourOf(w: String): Int? = w.toIntOrNull() ?: NUMBER_WORDS[w]?.toInt()?.takeIf { it in 1..12 }

    private fun resolve(
        c: ClockHit,
        part: PartOfDay?,
        mode: Mode,
        now: LocalDateTime,
    ): LocalTime? {
        c.fixed?.let { return it }
        val h = c.hour
        val m = c.minute
        if (c.meridiem == 'a') return LocalTime.of(if (h == 12) 0 else h, m)
        if (c.meridiem == 'p') return LocalTime.of(if (h == 12) 12 else h + 12, m)
        if (c.twentyFour) return LocalTime.of(h, m)
        // A bare 1..12 hour.
        when (part) {
            PartOfDay.MORNING -> return if (h == 12) null else LocalTime.of(h, m)
            PartOfDay.AFTERNOON -> return LocalTime.of(if (h == 12) 12 else h + 12, m)
            PartOfDay.EVENING, PartOfDay.NIGHT -> return if (h == 12) null else LocalTime.of(h + 12, m)
            null -> Unit
        }
        return when (mode) {
            Mode.ALARM -> {
                // "alarm for 7" with no am/pm, part-of-day or wake-up cue (feature/alarm-no-ampm): the next h:mm am or
                // h:mm pm strictly after now; if both have passed today, tomorrow's am. The card shows "today"/"tomorrow".
                val am = LocalTime.of(if (h == 12) 0 else h, m)
                val pm = LocalTime.of(if (h == 12) 12 else h + 12, m)
                val nowT = now.toLocalTime()
                listOf(am, pm).filter { it.isAfter(nowT) }.minOrNull() ?: am
            }
            Mode.DAY ->
                if (h == 12) {
                    LocalTime.of(12, m)
                } else if (h <= 6) {
                    LocalTime.of(h + 12, m)
                } else {
                    LocalTime.of(h, m)
                }
            Mode.NEXT -> {
                // The next one of h am / h pm still ahead today.
                val am = LocalTime.of(if (h == 12) 0 else h, m)
                val pm = LocalTime.of(if (h == 12) 12 else h + 12, m)
                val nowT = now.toLocalTime()
                when {
                    h == 12 -> if (pm.isAfter(nowT)) pm else null
                    am.isAfter(nowT) -> am
                    pm.isAfter(nowT) -> pm
                    else -> am // both passed: tomorrow morning (oneOff rolls the date)
                }
            }
        }
    }

    private fun partOfDayIn(s: String): PartOfDay? {
        val found = PART_OF_DAY_WORD.findAll(s).map { partOf(it.groupValues[1]) }.toSet()
        return found.singleOrNull()
    }

    private fun partOf(w: String): PartOfDay? =
        when (w.lowercase()) {
            "morning" -> PartOfDay.MORNING
            "afternoon" -> PartOfDay.AFTERNOON
            "evening" -> PartOfDay.EVENING
            "night", "tonight" -> PartOfDay.NIGHT
            else -> null
        }

    private fun findDays(
        s: String,
        today: LocalDate,
    ): List<DayHit> {
        val hits = mutableListOf<DayHit>()
        for (m in RELATIVE_DAY.findAll(s)) {
            val w = m.groupValues[1].lowercase()
            val part = partOf(m.groupValues[2]) ?: if (w == "tonight") PartOfDay.NIGHT else null
            hits += DayHit(m.range, if (w == "today" || w == "tonight") today else today.plusDays(1), part)
        }
        for (m in WEEKDAY_PHRASE.findAll(s)) {
            val prefix = m.groupValues[1].lowercase().replace(Regex("\\s+"), " ")
            val dow = dayOf(m.groupValues[2]) ?: continue
            hits += DayHit(m.range, weekdayDate(prefix, dow, today), partOf(m.groupValues[3]))
        }
        for (m in IN_DAYS.findAll(s)) {
            val n = m.groupValues[1].lowercase().let { it.toLongOrNull() ?: NUMBER_WORDS[it] } ?: continue
            val days = if (m.groupValues[2].lowercase().startsWith("week")) n * 7 else n
            hits += DayHit(m.range, if (days in 1..365) today.plusDays(days) else null, partOf(m.groupValues[3]))
        }
        for (m in THIS_PART.findAll(s)) {
            hits += DayHit(m.range, today, partOf(m.groupValues[1]))
        }
        return hits
    }

    /**
     * The date a weekday phrase names, or null when it's ambiguous. Weeks are ISO-8601 weeks, Monday to Sunday
     * ([DayOfWeek] order, as java.time uses):
     * - bare "friday" / "on friday" / "this coming friday": the next one strictly after today; today's own name → null
     *   (today or a week from now?).
     * - "this friday": the one in the current Mon–Sun week, on or after today (today's name → today; the caller still
     *   needs the time to be ahead). A day already past this week ("this monday" on a Wednesday) → null.
     * - "next friday": the one in the NEXT Mon–Sun week, i.e. Monday of next week + (friday - monday). Said on Monday
     *   2026-11-16 that is Friday 2026-11-27, not 2026-11-20. Calendars that start the week on Sunday agree on this
     *   for every case except when today or the named day is a Sunday, so those return null.
     */
    private fun weekdayDate(
        prefix: String,
        dow: DayOfWeek,
        today: LocalDate,
    ): LocalDate? {
        val thisMonday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        return when (prefix) {
            "this" -> thisMonday.plusDays((dow.value - 1).toLong()).takeIf { !it.isBefore(today) }
            "next" ->
                if (today.dayOfWeek == DayOfWeek.SUNDAY || dow == DayOfWeek.SUNDAY) {
                    null
                } else {
                    thisMonday.plusDays(7L + dow.value - 1)
                }
            else ->
                if (dow == today.dayOfWeek) {
                    null
                } else {
                    today.with(
                        java.time.temporal.TemporalAdjusters
                            .next(dow),
                    )
                }
        }
    }

    private fun findRepeat(s: String): RepeatHit? {
        intervalRepeat(s)?.let { hit ->
            if (hit === RepeatHit.UNSUPPORTED) return hit
            // A second repeat phrase next to it ("every other day and every sunday") is a guess either way.
            if (findRepeat(s.replaceRange(hit.range, " ")) != null) return RepeatHit.UNSUPPORTED
            return hit
        }
        if (REPEAT_UNSUPPORTED.containsMatchIn(s)) return RepeatHit.UNSUPPORTED
        REPEAT_WEEKENDS.find(s)?.let { m ->
            return RepeatHit(m.range, "weekly", listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), partOf(m.groupValues[1]))
        }
        if (WEEKEND_ONE_OFF.containsMatchIn(s)) return RepeatHit.UNSUPPORTED // "this weekend": Saturday or Sunday?
        REPEAT_MONTHLY_DAY.find(s)?.let { m ->
            val raw =
                m.groupValues
                    .drop(1)
                    .firstOrNull { it.isNotEmpty() }
                    ?.lowercase() ?: return RepeatHit.UNSUPPORTED
            val day = if (raw == "first") 1 else raw.toIntOrNull() ?: return RepeatHit.UNSUPPORTED
            if (day !in 1..31) return RepeatHit.UNSUPPORTED
            return RepeatHit(m.range, "monthly", monthDay = day)
        }
        if (REPEAT_MONTHLY_BARE.containsMatchIn(s)) return RepeatHit.UNSUPPORTED // "every month at 9": which day?
        REPEAT_WEEKDAYS.find(s)?.let { return RepeatHit(it.range, "weekdays", part = partOf(it.groupValues[1])) }
        REPEAT_DAILY.find(s)?.let { m ->
            return RepeatHit(m.range, "daily", part = partOf(m.groupValues[1]))
        }
        REPEAT_WEEKLY_ON.find(s)?.let { m -> return weekly(m.range, m.groupValues[1], m.groupValues[2]) }
        REPEAT_EVERY_DAY_NAME.find(s)?.let { m -> return weekly(m.range, m.groupValues[1], m.groupValues[2]) }
        REPEAT_PLURAL_DAYS.find(s)?.let { m -> return weekly(m.range, m.groupValues[1], m.groupValues[2]) }
        if (REPEAT_WEEKLY_BARE.containsMatchIn(s)) return RepeatHit.UNSUPPORTED
        return null
    }

    /** "every other day", "every 3 days", "every 2 weeks on monday", "every other tuesday", "fortnightly on fridays". */
    private fun intervalRepeat(s: String): RepeatHit? {
        REPEAT_EVERY_N_DAYS.find(s)?.let { m ->
            val n = intervalOf(m.groupValues[1], plural = m.groupValues[2].endsWith("s")) ?: return RepeatHit.UNSUPPORTED
            if (n !in 2..MAX_DAY_INTERVAL) return RepeatHit.UNSUPPORTED
            return RepeatHit(m.range, "daily", part = partOf(m.groupValues[3]), interval = n)
        }
        REPEAT_EVERY_N_WEEKS_ON.find(s)?.let { m ->
            val n = intervalOf(m.groupValues[1], plural = m.groupValues[2].endsWith("s")) ?: return RepeatHit.UNSUPPORTED
            return weeklyInterval(m.range, n, m.groupValues[3], m.groupValues[4])
        }
        REPEAT_ON_DAYS_EVERY_N_WEEKS.find(s)?.let { m ->
            val n = intervalOf(m.groupValues[2], plural = m.groupValues[3].endsWith("s")) ?: return RepeatHit.UNSUPPORTED
            return weeklyInterval(m.range, n, m.groupValues[1], m.groupValues[4])
        }
        REPEAT_FORTNIGHTLY_ON.find(s)?.let { m -> return weeklyInterval(m.range, 2, m.groupValues[1], m.groupValues[2]) }
        REPEAT_EVERY_OTHER_DAY_NAME.find(s)?.let { m -> return weeklyInterval(m.range, 2, m.groupValues[1], m.groupValues[2]) }
        return null
    }

    private fun weeklyInterval(
        range: IntRange,
        n: Int,
        dayList: String,
        part: String,
    ): RepeatHit {
        if (n !in 2..MAX_WEEK_INTERVAL) return RepeatHit.UNSUPPORTED
        val w = weekly(range, dayList, part)
        return if (w === RepeatHit.UNSUPPORTED) w else RepeatHit(w.range, w.freq, w.days, w.part, interval = n)
    }

    /**
     * "other" / "second" / "2nd" / "third" / "3rd" with a singular unit ("every other day"), a number or number word
     * with a plural one ("every 3 days", "every two weeks"). Anything else (incl. "every 3 day") is null.
     */
    private fun intervalOf(
        raw: String,
        plural: Boolean,
    ): Int? {
        val w = raw.lowercase()
        val ordinal = mapOf("other" to 2, "second" to 2, "2nd" to 2, "third" to 3, "3rd" to 3)
        ordinal[w]?.let { return if (plural) null else it }
        if (!plural) return null
        val n = w.toLongOrNull() ?: NUMBER_WORDS[w]?.takeIf { w != "a" && w != "an" } ?: return null
        return n.takeIf { it in 1..1000 }?.toInt()
    }

    private fun weekly(
        range: IntRange,
        dayList: String,
        part: String,
    ): RepeatHit {
        val days =
            Regex(DAY_NAMES, RegexOption.IGNORE_CASE)
                .findAll(dayList)
                .mapNotNull { dayOf(it.value) }
                .distinct()
                .sorted()
                .toList()
        return if (days.isEmpty()) RepeatHit.UNSUPPORTED else RepeatHit(range, "weekly", days, partOf(part))
    }

    private fun durationSeconds(raw: String): Long? {
        val t = raw.lowercase().trim()
        if (Regex("^half\\s+an?\\s+hour$").matches(t)) return 1800
        if (Regex("^an?\\s+hour\\s+and\\s+a\\s+half$").matches(t)) return 5400
        if (Regex("^(?:a\\s+)?quarter\\s+of\\s+an\\s+hour$").matches(t)) return 900
        var total = 0L
        var lastUnit = 0L
        for (m in Regex("($NUMBER)\\s*-?\\s*($UNIT)").findAll(t)) {
            val n = m.groupValues[1].toLongOrNull() ?: NUMBER_WORDS[m.groupValues[1]] ?: return null
            lastUnit =
                when {
                    m.groupValues[2].startsWith("h") -> 3600L
                    m.groupValues[2].startsWith("m") -> 60L
                    else -> 1L
                }
            total += n * lastUnit
        }
        if (lastUnit == 0L) return null
        if (t.endsWith("and a half")) total += lastUnit / 2
        return total.takeIf { it > 0 }
    }

    private fun cut(
        s: String,
        r: IntRange,
    ) = (s.substring(0, r.first) + " " + s.substring(r.last + 1)).replace(Regex("\\s+"), " ").replace(" ,", ",").trim()

    private fun cut(
        s: String,
        re: Regex,
    ) = s
        .replace(re, " ")
        .replace(Regex("\\s+"), " ")
        .replace(" ,", ",")
        .trim()

    private fun stripPolite(s: String): String {
        var r = s.trim()
        repeat(2) { r = r.replaceFirst(POLITE, "").trim() }
        return r.trim(',', ' ')
    }

    private fun words(s: String) = s.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

    private fun iso(dt: LocalDateTime) = dt.format(ISO_MINUTES)

    private fun call(
        name: String,
        vararg args: Pair<String, Any?>,
    ): ToolCall {
        val map = linkedMapOf<String, Any?>()
        for ((k, v) in args) if (v != null) map[k] = v
        return ToolCall(name, json(map))
    }

    companion object {
        private const val MAX_INPUT = 240
        private val IC = setOf(RegexOption.IGNORE_CASE)

        private val DAY_BY_NAME: Map<String, DayOfWeek> = DayOfWeek.entries.associateBy { it.name }

        /**
         * A matched day name ("Friday", "FRIDAYS") → its day, or null for text that isn't one. A table, not
         * DayOfWeek.valueOf: IGNORE_CASE is Unicode-aware, so a Turkish dotted capital I ("FR\u0130DAY") matches the
         * regex but stays "FR\u0130DAY" in upper case, which valueOf threw on; it is now no day. Upper-cased with
         * Locale.ROOT as before, so the phone's language never changes the result (a dotless "fr\u0131day" is still FRIDAY).
         */
        internal fun dayOf(text: String): DayOfWeek? = DAY_BY_NAME[text.uppercase(Locale.ROOT).removeSuffix("S")]

        private val ISO_MINUTES: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

        private val NUMBER_WORDS =
            mapOf(
                "a" to 1L,
                "an" to 1L,
                "one" to 1L,
                "two" to 2L,
                "three" to 3L,
                "four" to 4L,
                "five" to 5L,
                "six" to 6L,
                "seven" to 7L,
                "eight" to 8L,
                "nine" to 9L,
                "ten" to 10L,
                "eleven" to 11L,
                "twelve" to 12L,
                "fifteen" to 15L,
                "twenty" to 20L,
                "thirty" to 30L,
                "forty" to 40L,
                "forty-five" to 45L,
                "fifty" to 50L,
                "sixty" to 60L,
                "ninety" to 90L,
            )
        private const val HOUR_WORDS = "one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve"
        private const val NUMBER =
            "\\d{1,5}|forty-five|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|" +
                "fifteen|twenty|thirty|forty|fifty|sixty|ninety|an|a"
        private const val UNIT = "hours?|hrs?|minutes?|mins?|seconds?|secs?"
        private const val ONE_DURATION = "(?:$NUMBER)\\s*-?\\s*(?:$UNIT)\\b"

        /** One duration expression: "10 minutes", "1 hour 15 minutes", "two and a half hours" is not supported. */
        private val DURATION =
            Regex(
                "\\b(?:half\\s+an?\\s+hour|an?\\s+hour\\s+and\\s+a\\s+half|(?:a\\s+)?quarter\\s+of\\s+an\\s+hour|" +
                    "$ONE_DURATION(?:\\s*(?:and\\s+|,\\s*)?$ONE_DURATION)*(?:\\s+and\\s+a\\s+half)?)",
                IC,
            )
        private val DURATION_IN = Regex("\\b(?:in|within)\\s+(${DURATION.pattern.removePrefix("\\b")})", IC)

        /** Months/years ahead, and vague counts ("a couple of days", "a week or two"): never guessed. */
        private val UNSUPPORTED_RELATIVE =
            Regex(
                "\\bin\\s+(?:(?:$NUMBER|\\d+)\\s+(?:months?|years?)|(?:a\\s+)?(?:couple|few|several)(?:\\s+of)?\\s+\\w+|" +
                    "(?:$NUMBER|\\d+)\\s+(?:days?|weeks?)\\s+or\\b)",
                IC,
            )

        /** "in 3 days", "in two weeks", "in a week": a date (today + N days); still needs a clock time. */
        private val IN_DAYS =
            Regex(
                "\\bin\\s+(\\d{1,3}|a|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve)\\s+(days?|weeks?)" +
                    "(?:'?\\s*time)?\\b(?!\\s+or\\b)(?:\\s+(morning|afternoon|evening|night))?",
                IC,
            )

        /** Date words this parser does not resolve; if any is left after the known phrases are cut, return null. */
        private val DATE_LEFTOVER =
            Regex(
                "\\b(?:(?:next|this|last|coming)\\s+(?:week|month|year)|weekend|\\d{1,2}(?:st|nd|rd|th)|" +
                    "january|february|april|june|july|august|september|october|november|december|(?:march|may)\\s+\\d|" +
                    "\\d{1,2}/\\d{1,2}|day\\s+after)\\b",
                IC,
            )

        private const val DAY_NAMES = "monday|tuesday|wednesday|thursday|friday|saturday|sunday"
        private const val DAY_NAMES_PLURAL = "mondays|tuesdays|wednesdays|thursdays|fridays|saturdays|sundays"

        /** Between listed days: "monday, wednesday and friday", "mon & wed", "monday wednesday friday". */
        private const val DAY_SEP = "(?:\\s*,\\s*(?:and\\s+)?|\\s+(?:and|&)\\s+|\\s*&\\s*|\\s+)"
        private const val PART = "morning|afternoon|evening|night"
        private val WEEKDAY = Regex("\\b(?:$DAY_NAMES|$DAY_NAMES_PLURAL)\\b", IC)
        private val RELATIVE_DAY = Regex("\\b(today|tonight|tomorrow|tmrw|tmr)\\b(?:\\s+($PART))?", IC)
        private val WEEKDAY_PHRASE =
            Regex("(?:\\b(on|this\\s+coming|this|coming|next)\\s+)?\\b($DAY_NAMES)\\b(?:\\s+($PART))?", IC)
        private val THIS_PART = Regex("\\bthis\\s+(morning|afternoon|evening)\\b", IC)
        private val PART_OF_DAY_WORD = Regex("\\b(morning|afternoon|evening|night|tonight)\\b", IC)
        private val PART_OF_DAY_PHRASE = Regex("\\b(?:in\\s+the\\s+(?:morning|afternoon|evening)|at\\s+night)\\b", IC)
        private val MORNING_HINT = Regex("\\b(?:start\\s+the\\s+day|get\\s+up|wake\\s+up|up\\s+and\\s+about)\\b", IC)

        private const val CLOCK_CORE =
            "(?:\\d{1,2}(?::\\d{2})?\\s*(?:a\\.?m\\.?|p\\.?m\\.?)?|(?:$HOUR_WORDS)(?:\\s*(?:a\\.?m\\.?|p\\.?m\\.?))?|noon|midday|midnight)"

        /** "ten to 7", "twenty-five past six", "10 past 6", "quarter to 5 am" (minutes past or before an hour). */
        private const val MINUTE_WORDS_RE =
            "quarter|half|five|ten|twenty[- ]five|twenty|twenty[- ]one|twenty[- ]two|twenty[- ]three|twenty[- ]four|" +
                "twenty[- ]six|twenty[- ]seven|twenty[- ]eight|twenty[- ]nine|eleven|twelve|thirteen|fourteen|fifteen|sixteen|" +
                "seventeen|eighteen|nineteen|one|two|three|four|six|seven|eight|nine"
        private val PAST_TO_MINUTES: Map<String, Int> =
            listOf(
                "one",
                "two",
                "three",
                "four",
                "five",
                "six",
                "seven",
                "eight",
                "nine",
                "ten",
                "eleven",
                "twelve",
                "thirteen",
                "fourteen",
                "fifteen",
                "sixteen",
                "seventeen",
                "eighteen",
                "nineteen",
                "twenty",
            ).mapIndexed { i, w -> w to i + 1 }.toMap() +
                listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine")
                    .mapIndexed { i, w -> "twenty $w" to 21 + i }
                    .toMap()
        private val CLOCK_QUARTER =
            Regex(
                "(?<!\\b(?:from|between)\\s)(?:\\b(?:at|by|for)\\s+)?\\b(?<!\\b(?:from|between)\\s)" +
                    "((?:$MINUTE_WORDS_RE|[1-5]?\\d)(?:\\s+minutes?)?\\s+(?:past|after|to|til|till|before)\\s+" +
                    "(?:\\d{1,2}|$HOUR_WORDS)(?:\\s*(?:a\\.?m\\.?|p\\.?m\\.?)(?!\\w))?)(?![\\w:])",
                IC,
            )
        private val CLOCK_AT =
            Regex(
                "(?:\\b(?:at|by|for)|@)\\s*($CLOCK_CORE)(?![\\w:])" +
                    "(?!\\s*(?:-\\s*)?(?:$UNIT|days?|weeks?|people|persons?|of\\b|and\\s+a\\s+half)\\b)",
                IC,
            )
        private val CLOCK_BARE =
            Regex(
                "(?<![\\w:])(\\d{1,2}:\\d{2}\\s*(?:a\\.?m\\.?|p\\.?m\\.?)?|\\d{1,2}\\s*(?:a\\.?m\\.?|p\\.?m\\.?)|noon|midnight)(?![\\w:])",
                IC,
            )
        private val TIME_RANGE =
            Regex(
                "\\b(?:from\\s+|between\\s+)?(\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)?)\\s*(?:to|until|till|-|and)\\s*" +
                    "(\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)?)\\b",
                IC,
            )

        /** Largest `repeat.interval` emitted (the tool allows 365 daily, 52 weekly). */
        private const val MAX_DAY_INTERVAL = 365
        private const val MAX_WEEK_INTERVAL = 52
        private const val INTERVAL_WORD = "other|second|2nd|third|3rd|\\d{1,4}|$HOUR_WORDS|fifteen|twenty|thirty"
        private const val DAY_LIST = "(?:$DAY_NAMES_PLURAL|$DAY_NAMES)(?:$DAY_SEP(?:$DAY_NAMES_PLURAL|$DAY_NAMES))*"
        private val REPEAT_EVERY_N_DAYS =
            Regex("\\b(?:every|each)\\s+($INTERVAL_WORD)\\s+(days?)\\b(?:\\s+($PART))?", IC)
        private val REPEAT_EVERY_N_WEEKS_ON =
            Regex("\\b(?:every|each)\\s+($INTERVAL_WORD)\\s+(weeks?)\\s+on\\s+($DAY_LIST)\\b(?:\\s+($PART))?", IC)
        private val REPEAT_ON_DAYS_EVERY_N_WEEKS =
            Regex("\\bon\\s+($DAY_LIST)\\s+(?:every|each)\\s+($INTERVAL_WORD)\\s+(weeks?)\\b(?:\\s+($PART))?", IC)
        private val REPEAT_FORTNIGHTLY_ON = Regex("\\bfortnightly\\s+on\\s+($DAY_LIST)\\b(?:\\s+($PART))?", IC)

        /** "every other monday"; not "every second monday" (could mean the 2nd Monday of the month). */
        private val REPEAT_EVERY_OTHER_DAY_NAME = Regex("\\bevery\\s+other\\s+($DAY_LIST)\\b(?:\\s+($PART))?", IC)

        private val REPEAT_UNSUPPORTED =
            Regex(
                "\\b(?:every\\s+(?:other|second|\\d+|two|three|hour|year|few|couple)|yearly|annually|" +
                    "fortnightly|bi-?weekly|hourly|every\\s+\\w+\\s+(?:days|weeks)|weeknights?|twice|times\\s+a|except|excluding|" +
                    "apart\\s+from|other\\s+than)\\b",
                IC,
            )
        private val REPEAT_WEEKDAYS =
            Regex(
                "\\b(?:(?:every|each|on)\\s+(?:weekdays?|work\\s*days?)|weekdays|workdays|" +
                    "(?:every\\s+day\\s+)?monday\\s+(?:to|through|thru|-)\\s+friday)\\b" +
                    "(?:\\s+($PART))?",
                IC,
            )
        private val REPEAT_DAILY =
            Regex("\\b(?:every|each)\\s+(?:single\\s+)?(day|$PART)\\b|\\bdaily\\b|\\bnightly\\b", IC)
        private val REPEAT_WEEKLY_ON =
            Regex(
                "\\b(?:once\\s+a\\s+week|weekly|(?:every|each)\\s+week)\\s+on\\s+" +
                    "((?:$DAY_NAMES_PLURAL|$DAY_NAMES)(?:$DAY_SEP(?:$DAY_NAMES_PLURAL|$DAY_NAMES))*)\\b" +
                    "(?:\\s+($PART))?",
                IC,
            )
        private val REPEAT_EVERY_DAY_NAME =
            Regex("\\b(?:every|each)\\s+((?:$DAY_NAMES)(?:$DAY_SEP(?:$DAY_NAMES))*)\\b(?:\\s+($PART))?", IC)
        private val REPEAT_PLURAL_DAYS =
            Regex(
                "\\b(?:on\\s+)?((?:$DAY_NAMES_PLURAL)(?:$DAY_SEP(?:$DAY_NAMES_PLURAL))*)\\b(?:\\s+($PART))?",
                IC,
            )
        private val REPEAT_WEEKLY_BARE = Regex("\\b(?:once\\s+a\\s+week|weekly|(?:every|each)\\s+week)\\b", IC)
        private val REPEAT_WEEKENDS =
            Regex("\\b(?:(?:every|each|on)\\s+weekends?|weekends)\\b(?:\\s+($PART))?", IC)
        private val WEEKEND_ONE_OFF = Regex("\\bweekend\\b", IC)
        private const val MONTH_DAY = "(?:(\\d{1,2})(?:st|nd|rd|th)|(first))"
        private val REPEAT_MONTHLY_DAY =
            Regex(
                "\\b(?:on\\s+)?the\\s+$MONTH_DAY\\s+(?:day\\s+)?(?:of\\s+)?(?:every|each|the)\\s+month\\b|" +
                    "\\b(?:every|each)\\s+month\\s+on\\s+the\\s+$MONTH_DAY\\b|" +
                    "\\bmonthly\\s+on\\s+the\\s+$MONTH_DAY\\b|" +
                    "\\bon\\s+the\\s+$MONTH_DAY\\s+(?:monthly|every\\s+month|each\\s+month)\\b",
                IC,
            )
        private val REPEAT_MONTHLY_BARE = Regex("\\b(?:monthly|every\\s+month|each\\s+month|of\\s+the\\s+month)\\b", IC)

        // ---- guards
        private val INTERJECTION =
            Regex("^(?:(?:hey|hi|ok|okay|so|um|umm|oh|yo|hmm|alright|right)\\b[,!]?\\s+)+(?:(?:babe|hun|love)\\b[,!]?\\s+)?", IC)
        private val QUESTION_START =
            Regex(
                "^(?:what|what's|whats|when|when's|where|why|how|who|which|whose|did|does|do|is|are|was|were|" +
                    "have\\s+you|has\\s+it|had|should|shall|am\\s+i|isn't|aren't|wasn't|if|what\\s+if|imagine|pretend|let's)\\b",
                IC,
            )

        // Negated requests and 'never mind' are handled by CommandNegation.isDeclined in parse().
        private val NARRATIVE =
            Regex(
                "\\b(?:yesterday|last\\s+(?:night|week|time|month|year)|ago|used\\s+to|was|were|did|didn't|had|went|" +
                    "forgot|slept|woke|earlier|already|told|said|says|spent)\\b",
                IC,
            )
        private val POLITE =
            Regex(
                "^(?:(?:and|also|just|so|then)\\s+)*(?:please\\s+|pls\\s+|kindly\\s+)?" +
                    "(?:(?:can|could|would|will)\\s+you\\s+(?:please\\s+|maybe\\s+|just\\s+)?)?(?:please\\s+|pls\\s+)?(?:just\\s+)?",
                IC,
            )
        private val TRAILING_FILLER =
            Regex(
                "(?:\\s*,?\\s*(?:please|pls|thanks|thank\\s+you|for\\s+me|when\\s+you\\s+can|when\\s+you\\s+get\\s+a\\s+chance|" +
                    "if\\s+you\\s+can|if\\s+you\\s+could|real\\s+quick|asap|would\\s+be\\s+(?:great|nice|awesome|perfect)|" +
                    "right\\s+now|now))+$",
                IC,
            )
        private val TYPOS =
            listOf(
                "remid|remnd|rmind|remimd|reimnd|remine" to "remind",
                "remmeber|remeber|rember|rememebr|remembr" to "remember",
                "alaram|alrm|alarn|alarem|allarm" to "alarm",
                "timmer|timr|tmer|timre" to "timer",
                "minuts|mintues|minits|minuets|minnutes|minuites" to "minutes",
                "secnds|seconsd|secodns" to "seconds",
                "calender|calandar|calander|calendr" to "calendar",
                "ntoes|noets|notse" to "notes",
                "ntoe|noet" to "note",
                "deelte|delte|delet|deleet|dlete" to "delete",
                "scub|scrb|srcub" to "scrub",
                "remvoe|remoev|rmeove|reomve|remvove" to "remove",
                "wkae|waek|wkea" to "wake",
                "sett" to "set",
                "evry|evrey|evey|everey|evrry" to "every",
                "remider|reminer|remnder|reminderr" to "reminder",
                "remind\\s+me\\s+too" to "remind me to",
                "dont\\s+let\\s+me\\s+forget" to "don't let me forget",
            ).map { (wrong, right) -> Regex("\\b(?:$wrong)\\b", IC) to right }

        /** Chat spellings → the forms the patterns below expect. Order matters (clock fixes after the day words). */
        private val NORMALIZE: List<Pair<Regex, String>> =
            listOf(
                "\\b(?:tomorow|tommorow|tommorrow|tomorrw|tomorro|2morrow|2moro|2morro|tmw|tomoz)\\b" to "tomorrow",
                "\\b(?:tonite|2nite|tonigt|tonght)\\b" to "tonight",
                "\\b2day\\b" to "today",
                "\\b(can|could|would|will)\\s+u\\b" to "$1 you",
                "\\b(?:plz|plse|pleez)\\b" to "please",
                "\\bme\\s+2\\s+(?=[a-z])" to "me to ",
                "\\babt\\b" to "about",
                "\\blemme\\b" to "let me",
                "\\b(?:i\\s+gotta|i've\\s+got\\s+to|i\\s+got\\s+to)\\b" to "i have to",
                "\\bwake-up\\b|\\bwakeup\\b" to "wake up",
                "^(?:gotta|got\\s+to|have\\s+to|need\\s+to)\\s+(?=(?:get|be|wake)\\s+up\\b)" to "i have to ",
                // "7 sharp" → "7"
                "\\b(\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)?|$HOUR_WORDS)\\s+sharp\\b" to "$1",
                // military "for 0600" / "by 0545" at the end of a request
                (
                    "\\b(for|by)\\s+([01]\\d|2[0-3])([0-5]\\d)(?:\\s+hours)?" +
                        "(?=\\s*(?:$|tomorrow\\b|tonight\\b|today\\b|please\\b|[,.!?]))"
                ) to "$1 $2:$3",
                // "7 o'clock" → "7"; "at around 5" / "around 3pm" → "at 5" / "at 3pm"; "5ish" → "5"
                "\\b(\\d{1,2}|$HOUR_WORDS)\\s*o'?\\s?clock\\b" to "$1",
                "\\b(at|for|by|@)\\s+(?:around|about|like|roughly|approximately|approx)\\s+(?=\\d|$HOUR_WORDS|noon)" to "$1 ",
                "(?<![\\w@])(?:around|roughly)\\s+(?=\\d{1,2}(?::\\d{2})?\\s*(?:am|pm|a\\.m|p\\.m)\\b)" to "at ",
                "\\b(\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)?)ish\\b" to "$1",
                // "6.30pm" / "at 6.30" → "6:30pm" / "at 6:30"; "6 30 pm" → "6:30 pm"; "630am" → "6:30am"
                "\\b(\\d{1,2})\\.([0-5]\\d)(?=\\s*(?:a\\.?m\\b|p\\.?m\\b|am\\b|pm\\b))" to "$1:$2",
                "\\b(at|for|by|@)\\s*(\\d{1,2})\\.([0-5]\\d)\\b" to "$1 $2:$3",
                "\\b(\\d{1,2})\\s+([0-5]\\d)\\s*(am|pm)\\b" to "$1:$2$3",
                "\\b(1[0-2]|[1-9])([0-5]\\d)\\s*(am|pm)\\b" to "$1:$2$3",
                // "reminder at 6pm: call the dentist" (a colon right after the time reads as "6pm:" otherwise)
                "\\b(\\d{1,2}(?::\\d{2})?\\s*(?:am|pm))\\s*:\\s+" to "$1, ",
                // 24-hour "at 1930" / "alarm 0630" (never a bare number elsewhere)
                "\\b(at|@|alarm)\\s+([01]\\d|2[0-3])([0-5]\\d)\\b(?!\\s*(?:am|pm|a\\.m|p\\.m|people|persons?|times?)\\b)" to "$1 $2:$3",
                // "1.5 hours" / "two and a half minutes" → "1 hours and a half" / "two minutes and a half" (DURATION's form)
                "\\b(\\d{1,2})\\.5\\s*(hours?|hrs?|minutes?|mins?)\\b" to "$1 $2 and a half",
                "\\b(\\d{1,2}|one|two|three|four|five|six|seven|eight|nine|ten)\\s+and\\s+a\\s+half\\s+(hours?|hrs?|minutes?|mins?)\\b" to
                    "$1 $2 and a half",
            ).map { (re, fix) -> Regex(re, IC) to fix } + compoundDurationNumbers()

        /** "forty five minutes" / "twenty-two secs" → "45 minutes" / "22 secs" (only before a unit, so clock words are untouched). */
        private fun compoundDurationNumbers(): List<Pair<Regex, String>> {
            val tens = listOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50)
            val ones = listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine")
            return tens.flatMap { (tw, tv) ->
                ones.mapIndexed { i, ow ->
                    Regex("\\b$tw[\\s-]+$ow(?=\\s*-?\\s*(?:$UNIT)\\b)", IC) to "${tv + i + 1}"
                }
            }
        }

        private val MINUTE_WORDS =
            mapOf("fifteen" to 15, "thirty" to 30, "forty five" to 45, "twenty" to 20, "forty" to 40, "fifty" to 50, "ten" to 10)

        /** "at five thirty", "for six forty-five am": an hour word then a minute word, after at/for/by or before am/pm. */
        private val CLOCK_WORDS =
            Regex(
                "(\\b(?:at|for|by|@)\\s+)?\\b($HOUR_WORDS)\\s+(fifteen|thirty|forty[- ]five|twenty|forty|fifty|ten)\\b" +
                    "(\\s*(?:a\\.?m\\.?|p\\.?m\\.?)(?!\\w))?",
                IC,
            )

        /** British "at half six" = 6:30 (not "half an hour", not "half past six"). */
        private val HALF_HOUR_BRITISH =
            Regex("\\b(at|for|by)\\s+half\\s+(\\d{1,2}|$HOUR_WORDS)\\b(?!\\s*(?:past|to|after|hours?|:))", IC)

        private val WORD5 = Regex("\\b[A-Za-z]{5,}\\b")

        /** Tool keywords [fixKeywords] may restore from a one-letter typo. */
        private val KEYWORDS = listOf("remind", "reminder", "remember", "alarm", "timer", "calendar", "delete", "schedule", "spotify")

        /** Real words within one edit of a keyword: never "fixed". */
        private val KEYWORD_LOOKALIKES =
            setOf(
                "times",
                "timed",
                "tamer",
                "tiler",
                "tiger",
                "timor",
                "tuner",
                "taker",
                "remain",
                "remains",
                "remand",
                "rewind",
                "rebind",
                "remainder",
                "remainders",
                "remembers",
                "deplete",
                "delate",
                "delete",
                "delft",
                "deletes",
                "alarms",
                "alamo",
                "alarum",
                "colander",
                "renumber",
                "schedules",
                "scheduled",
            )

        /** "I need to call the bank at 2pm, remind me": the cue comes last (group 1 = what to remind about). */
        private val REMINDER_SUFFIX =
            Regex(
                "^(.+?)\\s*[,;\\-]?\\s*(?:(?:so\\s+)?(?:can|could|would)\\s+you\\s+)?(?:please\\s+)?(?:remind|ping|nudge)\\s+me" +
                    "(?:\\s+(?:about|of)\\s+(?:it|that|this))?(?:\\s+please)?$",
                IC,
            )
        private val SUFFIX_LEAD =
            Regex("^(?:i\\s+(?:need|have|want|must|should)\\s+to|i\\s+must|need\\s+to|have\\s+to|got\\s+to)\\s+", IC)

        // ---- notes
        private const val SEP = "\\s*(?:[:,;]|\\s-|\\u2013|\\u2014)\\s*"
        private val NOTE_WITH_SEPARATOR =
            listOf(
                // "keep this for me, the plant food is under the sink", "keep this somewhere: Priya's birthday is in June"
                Regex(
                    "^(?:keep|save|store|hold\\s+onto|hang\\s+onto|note|jot|write|put)\\s+(?:this|that|it)" +
                        "(?:\\s+(?:down|for\\s+me|somewhere|safe|in\\s+(?:a|my)\\s+notes?|as\\s+a\\s+note))*$SEP(.+)$",
                    IC,
                ),
                // "I want this written down, the garden spade is in the shed"
                Regex(
                    "^(?:i\\s+want|i'd\\s+like|i\\s+would\\s+like|i\\s+need)\\s+(?:this|that|it)\\s+" +
                        "(?:written\\s+down|saved|noted(?:\\s+down)?|kept|jotted\\s+down)(?:\\s+(?:somewhere|for\\s+me))?$SEP(.+)$",
                    IC,
                ),
                // "jot down: ...", "note down - ..."
                Regex("^(?:jot|write|note)\\s+down$SEP(.+)$", IC),
            )
        private val NOTE_ABOUT =
            Regex(
                "^(?:make|take|create|add|write|jot|start)\\s+(?:a|an|me\\s+a|a\\s+quick|a\\s+new)?\\s*notes?\\s+" +
                    "(?:about|on|of|that\\s+says|saying)\\s+(.+)$",
                IC,
            )
        private val NOTE_SAVE_THAT = Regex("^(?:save|jot\\s+down|write\\s+down|note\\s+down)\\s+that\\s+(.+)$", IC)
        private val CLAUSE_VERB = Regex("\\b(?:is|are|'s|has|have|goes|go|needs|costs|lives|opens|closes|starts|ends)\\b|\\w's\\b", IC)
        private val REMINDER_WORDS = Regex("^(?:to\\s+)?remind\\s+me\\b", IC)

        // ---- delete_note
        private const val DELETE_VERB =
            "(?:delete|remove|drop|bin|trash|toss\\s+(?:out|away)|toss|ditch|scrap|erase|nuke|scrub|wipe|axe|zap|kill|purge|dump|" +
                "junk|shred|chuck|lose|get\\s+rid\\s+of|clear\\s+out|clear|throw\\s+(?:out|away)|chuck\\s+(?:out|away))"
        private const val NOTE_NOUN = "(?:note|memo|scribble|jotting)"
        private const val LIST_KIND =
            "shopping|grocery|groceries|to-?do|todo|packing|wish|reading|bucket|gift|christmas|guest|chores?|errands?"
        private val QUOTED = Regex("^[\"'“‘«]\\s*(.+?)\\s*[\"'”’»]$")
        private const val DELETE_TAIL =
            "(?:\\s+(?:from\\s+my\\s+notes|for\\s+me|now|please|pls|thanks|when\\s+you\\s+can|when\\s+you\\s+get\\s+a\\s+chance))*"
        private val DELETE_NOTE_PATTERNS =
            listOf(
                // "delete the note about groceries", "wipe my note on the book club", "trash the note called packing list"
                Regex(
                    "^$DELETE_VERB\\s+(?:(?:the|my|that|this|a)\\s+)?${NOTE_NOUN}s?\\s+" +
                        "(?:about|on|re|regarding|for|called|named|titled|labell?ed|that\\s+says|saying|" +
                        "(?:that\\s+)?(?:starts|begins)\\s+with|starting\\s+with|beginning\\s+with|with)\\s+(.+?)$DELETE_TAIL$",
                    IC,
                ),
                Regex("^$DELETE_VERB\\s+(?:the|my|that|this)\\s+(.+?)\\s+(?:$NOTE_NOUN|one)s?$DELETE_TAIL$", IC),
                // "delete my shopping list", "scrap the to-do list": a list kind people keep as a note
                Regex("^$DELETE_VERB\\s+(?:the|my|that|this)\\s+((?:$LIST_KIND)\\s+list)$DELETE_TAIL$", IC),
                // "remove holiday cards from my notes"
                Regex("^$DELETE_VERB\\s+(?:the\\s+|my\\s+)?(.+?)\\s+(?:from|out\\s+of)\\s+(?:my|the)\\s+notes?$", IC),
                // "the pizza order note can go", "the house rules note can be deleted"
                Regex(
                    "^(?:the|my|that|this)\\s+(.+?)\\s+$NOTE_NOUN\\s+can\\s+" +
                        "(?:go|be\\s+(?:deleted|removed|binned|trashed|scrapped|tossed))" +
                        "(?:\\s+now)?$",
                    IC,
                ),
                // "I don't need the study plan note anymore, delete it"
                Regex(
                    "^i\\s+(?:don't|do\\s+not|no\\s+longer)\\s+need\\s+(?:the|my|that|this)\\s+(.+?)\\s+$NOTE_NOUN" +
                        "(?:\\s+any\\s*more)?\\s*[,;.]?\\s*" +
                        "(?:so\\s+)?(?:(?:can|could|would)\\s+you\\s+|you\\s+can\\s+)?(?:please\\s+)?(?:just\\s+)?" +
                        "$DELETE_VERB\\s+(?:it|that)$DELETE_TAIL$",
                    IC,
                ),
                // "delete note: locker combo", "delete note recipe ideas"
                Regex("^$DELETE_VERB\\s+(?:(?:the|my)\\s+)?$NOTE_NOUN\\s*(?::|-|\\s)\\s*(.+?)$DELETE_TAIL$", IC),
                // "my old wifi note, nuke it"
                Regex(
                    "^(?:the|my|that|this)\\s+(.+?)\\s+$NOTE_NOUN\\s*[,;:\\-]\\s*(?:(?:can|could|would)\\s+you\\s+)?(?:please\\s+)?" +
                        "(?:just\\s+)?$DELETE_VERB\\s+(?:it|that)$DELETE_TAIL$",
                    IC,
                ),
                // "I'm done with the packing note, delete it"
                Regex(
                    "^(?:i'm|i\\s+am)\\s+(?:done|finished)\\s+with\\s+(?:the|my|that|this)\\s+(.+?)\\s+$NOTE_NOUN\\s*[,;.]?\\s*" +
                        "(?:so\\s+)?(?:(?:can|could|would)\\s+you\\s+|you\\s+can\\s+)?(?:please\\s+)?(?:just\\s+)?" +
                        "$DELETE_VERB\\s+(?:it|that)$DELETE_TAIL$",
                    IC,
                ),
                Regex(
                    "^(?:the|my|that|this)\\s+(.+?)\\s+$NOTE_NOUN\\s+(?:can\\s+go|can\\s+be\\s+(?:deleted|removed|binned|trashed)|" +
                        "isn't\\s+needed(?:\\s+any\\s*more)?|is\\s+no\\s+longer\\s+needed|has\\s+to\\s+go)$",
                    IC,
                ),
                Regex(
                    "^i\\s+(?:don't|do\\s+not|no\\s+longer)\\s+need\\s+(?:the|my|that|this)\\s+(.+?)\\s+$NOTE_NOUN(?:\\s+any\\s*more)?" +
                        "\\s*[,;.]?\\s*(?:(?:so\\s+)?(?:can|could|would)\\s+you\\s+)?(?:please\\s+)?(?:just\\s+)?" +
                        "$DELETE_VERB\\s+(?:it|that)$DELETE_TAIL$",
                    IC,
                ),
            )
        private val NOTE_THAT_SAYS = Regex("\\b$NOTE_NOUN\\s+(?:that\\s+says|saying)\\b", IC)
        private val TOMORROW_WORDS = setOf("tomorrow", "tmrw", "tmr")
        private val ALARM_AND_ANOTHER_TOOL =
            Regex("\\b(?:and|then)\\s+(?:also\\s+)?(?:remind|start|add|open|delete|make\\s+a\\s+note|note\\s+down)\\b", IC)
        private val NOTE_POSITION_ONLY =
            Regex("(?:(?:very|most)\\s+)?(?:last|latest|newest|recent|previous|first|oldest|next)(?:\\s+(?:one|notes?))?", IC)
        private val NOT_NOTE_SUBJECT =
            Regex("\\b(?:reminder|alarm|timer|event|app|photo|picture|email|message|text|chat|song|file|account|appointment)s?\\b", IC)

        // ---- timer
        private val TIMER_CUE = Regex("\\b(?:timer|countdown|count\\s*down|counting\\s+down|on\\s+the\\s+clock)\\b", IC)
        private val TIMER_REQUEST_START =
            Regex(
                "^(?:set|start|make|create|put|add|get|give|gimme|throw|pop|toss|run|begin|need|i\\s+need|i\\s+want|i'd\\s+like|" +
                    "timer|countdown|count\\s*down|a|an|half|\\d+|$HOUR_WORDS|fifteen|twenty|thirty|forty|fifty|sixty|ninety)\\b",
                IC,
            )
        private val TIMER_THEN_TELL =
            Regex(
                "^(${DURATION.pattern.removePrefix("\\b")})\\s*,?\\s*(?:and\\s+)?then\\s+(?:tell|let|ping|buzz|alert)\\s+me(?:\\s+know)?$",
                IC,
            )
        private val TIMER_NOT_START = Regex("\\b(?:cancel|stop|pause|reset|left|remaining|how\\s+long)\\b", IC)
        private val TIMER_LEAD_LABEL =
            Regex(
                "^(?:(?:set|start|make|get|put|run|throw|pop|gimme|give\\s+me)\\s+(?:on\\s+)?(?:a|an|the|my)\\s+)?" +
                    "(?:${DURATION.pattern.removePrefix("\\b")}\\s*-?\\s*)?([a-z]+)\\s+(?:timer|countdown)\\b",
                IC,
            )
        private val TIMER_LABEL_STOP =
            setOf(
                "timer",
                "countdown",
                "quick",
                "new",
                "short",
                "little",
                "another",
                "a",
                "an",
                "the",
                "my",
                "half",
                "minute",
                "minutes",
                "min",
                "mins",
                "second",
                "seconds",
                "sec",
                "secs",
                "hour",
                "hours",
                "hr",
                "hrs",
                "set",
                "start",
            )
        private val TIMER_TIME_VERB = Regex("^time\\s+(${DURATION.pattern.removePrefix("\\b")})$", IC)
        private val TIMER_LABEL = Regex("\\bfor\\s+(?:the|my|our)\\s+([a-z][a-z' ]{0,40}?)\\s*$", IC)

        // ---- alarm
        private val ALARM_WORD = Regex("\\balarm\\b", IC)
        private val DURATION_FROM_NOW = Regex("\\b(?:for\\s+)?(${DURATION.pattern.removePrefix("\\b")})\\s+from\\s+now\\b", IC)
        private val ALARM_GO_OFF = Regex("\\b(?:clock|phone|alarm)\\s+(?:to\\s+)?(?:go\\s+off|ring|buzz)\\b", IC)
        private val WAKE_CUE =
            Regex(
                "\\bwake\\s+me(?:\\s+up)?\\b|\\bget\\s+me\\s+up\\b|\\bmake\\s+sure\\s+(?:i'm|i\\s+am)\\s+(?:up|awake)\\b|" +
                    "\\bi\\s+(?:need|have|want)\\s+to\\s+(?:be\\s+up|get\\s+up|wake\\s+up)\\b|" +
                    "\\bbuzz\\s+me\\s+awake\\b|\\brouse\\s+me\\b|\\bwake\\s+up\\s+call\\b|" +
                    "\\bi\\s+(?:need|have|want)\\s+to\\s+be\\s+awake\\b|\\balarm\\s+me\\b",
                IC,
            )
        private val ALARM_REQUEST_START =
            Regex(
                "^(?:set|make|create|put|add|get|give|have|wake|alarm|an\\s+alarm|need|i\\s+need|i\\s+want|i'd\\s+like|" +
                    "i\\s+would\\s+like|i\\s+have\\s+to|make\\s+sure|buzz|rouse|stick|pop|throw|slap|ring|" +
                    "(?:a\\s+|my\\s+)?(?:morning|new|early|nap|wake\\s+up|quick)\\s+alarm|" +
                    "(?:\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)?|$HOUR_WORDS(?:\\s+(?:am|pm))?)(?=\\s+alarm\\b))\\b",
                IC,
            )
        private val ALARM_EDIT =
            Regex("\\b(?:cancel|delete|remove|stop|snooze|turn\\s+off|disable|change|move|edit|reset|silence|louder|quieter)\\b", IC)

        // ---- reminder
        private val REMINDER_CUE =
            Regex(
                "^(?:(?:set|make|add|create|put\\s+in|schedule)\\s+(?:me\\s+)?(?:a\\s+)?(?:quick\\s+)?reminder|" +
                    "(?:remind|ping|nudge|poke|buzz|alert|prompt)\\s+me|tell\\s+me|let\\s+me\\s+know|" +
                    "give\\s+me\\s+a\\s+(?:quick\\s+)?(?:heads[- ]?up|nudge|ping|poke|shout|reminder)|" +
                    "(?:i(?:'ll|\\s+will)?\\s+)?need\\s+a\\s+(?:quick\\s+)?(?:reminder|nudge|ping|poke|heads[- ]?up|shout)|" +
                    "(?:just\\s+)?(?:a\\s+)?(?:quick\\s+)?(?:heads[- ]?up|reminder|nudge)|check\\s+in|" +
                    "i\\s+(?:don't|do\\s+not)\\s+want\\s+to\\s+forget|don't\\s+let\\s+me\\s+forget|remember|" +
                    "(?:shoot|send|drop|throw|fire|flick)\\s+me\\s+(?:a\\s+)?(?:quick\\s+)?" +
                    "(?:reminder|ping|nudge|heads[- ]?up|text|message|line)|" +
                    "hit\\s+me\\s+up|holler\\s+at\\s+me|give\\s+me\\s+a\\s+(?:holler|buzz|bell)|(?:text|message)\\s+me|" +
                    "jog\\s+my\\s+memory|make\\s+sure\\s+(?:that\\s+)?i(?!'m|\\s+am\\b|'ve|\\s+have\\b)(?:\\s+(?:don't|do\\s+not)\\s+forget\\s+to)?)\\b",
                IC,
            )
        private val CONTENT_LEAD = Regex("^(?:[,;:\\-]\\s*)*(?:to|about|that|of|re|regarding|on|for\\s+me|for)\\b\\s*", IC)
        private val LET_ME_KNOW_CHAT =
            Regex("^(?:what|if|how|when|whether|why|who|which|your|you|anything|something|more)\\b", IC)
        private val CONTENT_REJECT =
            Regex(
                "\\b(?:you\\s+think|your\\s+day|a\\s+story|a\\s+joke)\\b|^(?:is|was|were|if|would|could)\\b|" +
                    "\\bif\\s+i\\s+(?:asked|ask|wanted|want|said)\\b",
                IC,
            )

        /** Two requests in one ("… and set an alarm for 6", "… then start a timer"): the fallback picks neither. */
        private val REMINDER_AND_ANOTHER_TOOL =
            Regex(
                "\\b(?:and|then)\\s+(?:also\\s+)?(?:set|start|add|create|make|put|delete|cancel)\\s+" +
                    "(?:me\\s+)?(?:an?\\s+|the\\s+|my\\s+)?" +
                    "(?:\\w+\\s+)?(?:alarm|timer|countdown|note|event|calendar)s?\\b",
                IC,
            )
        private val AND_OPEN_APP = Regex("\\b(?:and|then)\\s+(?:also\\s+)?(?:open|launch)\\s+(?:the\\s+|my\\s+)?([a-z][\\w ]{1,30})$", IC)
        private val CLOCK_ALTERNATIVE =
            Regex(
                "\\b(?:at|@)\\s*\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)?\\s*(?:or|and|&|/)\\s*" +
                    "(?:at\\s+)?\\d{1,2}(?::\\d{2})?(?!\\s*(?:$UNIT)\\b)\\b",
                IC,
            )
        private const val MAX_REPEAT_COUNT = 1000
        private val WEEKLY_REMINDER_ON = Regex("\\bweekly\\s+reminder\\s+on\\s+", IC)
        private val REPEAT_COUNT =
            Regex("\\bfor\\s+(?:the\\s+next\\s+)?(\\d{1,4}|$NUMBER)\\s+(days|weeks)\\b", IC)
        private val REPEAT_UNTIL = Regex("\\b(?:until|till|til)\\s+(tomorrow|$DAY_NAMES)\\b", IC)
        private val REPEAT_LIMIT_LEFTOVER =
            Regex(
                "\\b(?:until|till|til|for\\s+(?:the\\s+next\\s+)?(?:\\d+|$NUMBER|a\\s+few|a\\s+couple(?:\\s+of)?)\\s+" +
                    "(?:days?|weeks?|months?|years?|times)|for\\s+a\\s+while)\\b",
                IC,
            )
        private const val DAY_ABBR = "mon|tue|tues|wed|weds|thu|thur|thurs|fri|sat|sun"
        private val DAY_ABBREV = Regex("\\b(?:$DAY_ABBR)\\b", IC)
        private val DAY_ABBREV_RUN =
            Regex(
                "\\b(?:every|each|on)\\s+(?:$DAY_ABBR|$DAY_NAMES)(?:$DAY_SEP(?:$DAY_ABBR|$DAY_NAMES))*\\b(?=\\s|$|,)",
                IC,
            )
        private val DAY_ABBREV_FULL =
            mapOf(
                "mon" to "monday",
                "tue" to "tuesday",
                "tues" to "tuesday",
                "wed" to "wednesday",
                "weds" to "wednesday",
                "thu" to "thursday",
                "thur" to "thursday",
                "thurs" to "thursday",
                "fri" to "friday",
                "sat" to "saturday",
                "sun" to "sunday",
            )

        /** Repeat words left in the reminder text: a repeat we couldn't read, so not a one-off either. */
        private val REPEAT_LEFTOVER =
            Regex(
                "\\b(?:every|each)\\s+(?:\\w+\\s+)?(?:days?|weeks?|nights?|mornings?|evenings?|afternoons?|weeknights?|months?|" +
                    "work\\s*days?|$DAY_NAMES|$DAY_NAMES_PLURAL|$DAY_ABBR)\\b|\\b(?:daily|weekly|nightly|weeknights?|monthly)\\b",
                IC,
            )
        private val PRONOUNS = setOf("me", "you", "it", "that", "this", "him", "her", "them", "us", "something", "stuff")

        // ---- calendar
        private val CALENDAR_PATTERNS =
            listOf(
                // "add a calendar event called budget review"
                Regex(
                    "^(?:add|put|pop|stick|create|make|schedule|set\\s+up|book)\\s+(?:me\\s+)?(?:a\\s+|an\\s+)?(?:new\\s+)?" +
                        "(?:calendar\\s+)?" +
                        "(?:event|appointment|entry)(?:\\s*:\\s*|\\s+(?:called|named|titled|for|:)?\\s*)(.+)$",
                    IC,
                ),
                // "new event study group", "new appointment: dentist"
                Regex(
                    "^(?:new|another)\\s+(?:calendar\\s+)?(?:event|appointment|entry)(?:\\s*:\\s*|\\s+(?:called|named|titled|for)?\\s*)(.+)$",
                    IC,
                ),
                Regex("^(?:add|create|make)\\s+(?:a\\s+|an\\s+)?calendar\\s+(?:event\\s+)?(?:called|named|titled|for)\\s+(.+)$", IC),
                // "put lunch with Ana on my calendar"
                Regex("^(?:add|put|pop|stick|write|throw|slap|chuck)\\s+(.+?)\\s+(?:to|on|in|into)\\s+(?:my|the)\\s+calendar$", IC),
                // "pencil in lunch with Jo", "pencil me in for a haircut"
                Regex("^pencil\\s+(?:me\\s+)?(?:in\\s+)?(?:for\\s+)?(.+?)(?:\\s+in)?$", IC),
                // "slot lunch with Sam in", "slot in a dentist visit"
                Regex("^slot\\s+(?:in\\s+)?(.+?)(?:\\s+in)?(?:\\s+for)?$", IC),
                // "block out ... for the concert at the library"
                Regex("^block\\s+(?:out|off)\\s+(?:some\\s+)?(?:time\\s+)?(?:for\\s+)?(.+)$", IC),
                // "I've got coffee with Jordan, can you add that"
                Regex(
                    "^(?:i've\\s+got|i\\s+have|i\\s+got|i've)\\s+(.+?)\\s*,?\\s*(?:(?:so\\s+)?(?:can|could|would)\\s+you\\s+)?" +
                        "(?:please\\s+)?(?:add|put|pop|stick|save)\\s+(?:that|it|this)" +
                        "(?:\\s+(?:to|on|in|into)\\s+(?:my|the)\\s+calendar)?$",
                    IC,
                ),
                // "schedule a dentist visit"
                Regex("^schedule\\s+(?!a\\s+reminder|me\\b)(.+)$", IC),
                // "book a massage", "book the car service" (not travel or tables: those aren't calendar entries)
                Regex(
                    "^book\\s+(?:me\\s+)?(?:in\\s+)?(?:for\\s+)?" +
                        "(?!(?:(?:a|an|the|my)\\s+)?(?:flights?|tables?|rides?|uber|lyft|taxi|cab|hotel|rooms?|tickets?|trip)\\b)(.+)$",
                    IC,
                ),
                // "add dinner with Priya" (with a day and a time already found; never a list, cart, note or reminder)
                Regex("^add\\s+(?!.*\\b(?:list|cart|notes?|playlist|reminders?|alarms?|timers?|contacts?)\\b)(.+)$", IC),
            )
        private val EVENT_FOR_DURATION = Regex("\\bfor\\s+(${DURATION.pattern.removePrefix("\\b")})", IC)
        private val DAY_OF_MONTH = Regex("\\b(?:on\\s+)?the\\s+(\\d{1,2})(?:st|nd|rd|th)\\b(?!\\s+of\\b)", IC)
        private val EVENT_FRAGMENT = Regex("^([a-z][a-z'-]*(?:\\s+[a-z][a-z'-]*){0,3}?)(?:\\s+with\\s+[a-z][a-z' ]{0,40})?$", IC)
        private val FRAGMENT_STOP =
            setOf(
                "i",
                "i'm",
                "im",
                "we",
                "we're",
                "you",
                "you're",
                "he",
                "she",
                "they",
                "it",
                "it's",
                "is",
                "are",
                "am",
                "was",
                "be",
                "got",
                "sounds",
                "works",
                "ok",
                "okay",
                "good",
                "fine",
                "great",
                "maybe",
                "free",
                "busy",
                "can't",
                "cant",
                "see",
                "no",
                "not",
                "any",
                "anything",
                "probably",
                "might",
                "should",
            )
        private val EVENT_NOUNS =
            setOf(
                "appointment",
                "appt",
                "meeting",
                "lunch",
                "dinner",
                "breakfast",
                "brunch",
                "coffee",
                "call",
                "interview",
                "class",
                "lesson",
                "practice",
                "game",
                "party",
                "haircut",
                "dentist",
                "doctor",
                "checkup",
                "session",
                "standup",
                "sync",
                "review",
                "workout",
                "gym",
                "yoga",
                "therapy",
                "rehearsal",
                "recital",
                "concert",
                "shift",
                "conference",
                "presentation",
                "demo",
                "drinks",
                "playdate",
                "massage",
                "vet",
                "physio",
                "training",
                "meetup",
                "exam",
                "tutoring",
                "orientation",
                "webinar",
                "date",
            )
        private val CALENDAR_NEED_TIME =
            Regex(
                "^i\\s+(?:need|want|'d\\s+like)\\s+((?:an?|one|two|three|\\d)\\s+(?:hours?|minutes?|mins?)|half\\s+an\\s+hour|" +
                    "an?\\s+hour\\s+and\\s+a\\s+half)\\s+for\\s+(.+)$",
                IC,
            )
        private val LOCATION_SUFFIX = Regex("^(.+?)\\s+at\\s+((?:the\\s+)?[a-z][a-z' ]{1,60})$", IC)

        // ---- open_app
        private val OPEN_HARD =
            Regex(
                "^(?:open|launch|run|fire\\s+up|load|start|boot|crack\\s+open|kick\\s+open)\\s+(?:up\\s+)?(?:the\\s+|my\\s+)?(.+?)(\\s+app)?$",
                IC,
            )
        private val OPEN_SOFT =
            listOf(
                Regex("^(?:hop|jump|go|get|pop)\\s+(?:into|in\\s+to|onto|on|over\\s+to|to)\\s+(?:the\\s+|my\\s+)?(.+)$", IC),
                Regex("^switch\\s+(?:me\\s+)?(?:over\\s+)?(?:to|into)\\s+(?:the\\s+|my\\s+)?(.+)$", IC),
                Regex("^(?:bring|pull)\\s+up\\s+(?:the\\s+|my\\s+)?(.+)$", IC),
                Regex("^(?:bring|pull)\\s+(?:the\\s+|my\\s+)?(.+?)\\s+up$", IC),
                Regex(
                    "^(?:i\\s+)?(?:want|wanna|would\\s+like|'d\\s+like|need)\\s+to\\s+" +
                        "(?:look\\s+at|check|use|open|go\\s+to|get\\s+into|hop\\s+into)\\s+" +
                        "(?:the\\s+|my\\s+)?(.+)$",
                    IC,
                ),
                Regex("^take\\s+me\\s+(?:to|into)\\s+(?:the\\s+|my\\s+)?(.+)$", IC),
                // slang: "bounce me over to Slack", "zip over to instagram", "get me into whatsapp", "throw on youtube"
                Regex(
                    "^(?:bounce|zip|flip|head|swing|scoot|skip|nip|hop|jump|go|pop|send|get)\\s+(?:me\\s+)?(?:over\\s+|across\\s+)?" +
                        "(?:into|in\\s+to|onto|on|to)\\s+(?:the\\s+|my\\s+)?(.+)$",
                    IC,
                ),
                Regex("^(?:throw|put|stick)\\s+on\\s+(?:the\\s+|my\\s+)?(.+)$", IC),
                Regex("^let\\s+me\\s+(?:check|open|use|hop\\s+on|get\\s+on)\\s+(?:the\\s+|my\\s+)?(.+)$", IC),
                Regex("^show\\s+me\\s+(?:the\\s+|my\\s+)?(.+)$", IC),
            )
        private val NOT_APP = Regex("^(?:a|an|day|timer|alarm|reminder|countdown|note|it|that|this|over|again)\\b", IC)

        /** Common apps by name and frequent aliases. Unknown names still work with "open X app". */
        private val APPS: Map<String, String> =
            buildMap {
                fun app(
                    label: String,
                    vararg aliases: String,
                ) {
                    put(label.lowercase(), label)
                    aliases.forEach { put(it, label) }
                }
                app("Spotify")
                app("YouTube", "you tube")
                app("Gmail", "google mail", "g mail")
                app("Chrome", "google chrome", "chrome browser")
                app("Maps", "google maps", "map")
                app("Camera", "cam")
                app("WhatsApp", "whats app")
                app("Instagram", "insta")
                app("Netflix")
                app("Discord")
                app("Telegram")
                app("Keep", "google keep", "keep notes")
                app("Calculator")
                app("Photos", "google photos", "gallery")
                app("Messages", "texts")
                app("Contacts")
                app("Play Store", "google play", "play store")
                app("TikTok", "tik tok")
                app("Facebook")
                app("Snapchat", "snap")
                app("Reddit")
                app("Uber")
                app("Duolingo")
                app("Slack")
                app("Zoom")
                app("Outlook", "microsoft outlook")
                app("Teams", "microsoft teams")
                app("Signal")
                app("Messenger", "facebook messenger")
                app("LinkedIn", "linked in")
                app("Pinterest")
                app("Twitch")
                app("Waze")
                app("Lyft")
                app("DoorDash", "door dash")
                app("Venmo")
                app("PayPal", "pay pal")
                app("Amazon")
                app("Shazam")
                app("Pandora")
                app("Audible")
                app("Kindle")
                app("Drive", "google drive")
                app("Docs", "google docs")
                app("Sheets", "google sheets")
                app("Threads")
            }

        /** Optimal-string-alignment distance (Levenshtein plus adjacent swaps): "spoitfy" is 1 from "spotify". */
        internal fun osaDistance(
            a: String,
            b: String,
        ): Int {
            val d = Array(a.length + 1) { IntArray(b.length + 1) }
            for (i in 0..a.length) d[i][0] = i
            for (j in 0..b.length) d[0][j] = j
            for (i in 1..a.length) {
                for (j in 1..b.length) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
                    if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
                }
            }
            return d[a.length][b.length]
        }

        /** Minimal JSON writer for the args object (strings, numbers, string lists, nested objects). */
        internal fun json(v: Any?): String =
            when (v) {
                null -> "null"
                is String -> quote(v)
                is Number, is Boolean -> v.toString()
                is Map<*, *> -> v.entries.joinToString(",", "{", "}") { quote(it.key.toString()) + ":" + json(it.value) }
                is Iterable<*> -> v.joinToString(",", "[", "]") { json(it) }
                else -> quote(v.toString())
            }

        private fun quote(s: String): String {
            val sb = StringBuilder("\"")
            for (ch in s) {
                when {
                    ch == '"' -> sb.append("\\\"")
                    ch == '\\' -> sb.append("\\\\")
                    ch == '\n' -> sb.append("\\n")
                    ch == '\r' -> sb.append("\\r")
                    ch == '\t' -> sb.append("\\t")
                    ch < ' ' -> sb.append("\\u%04x".format(ch.code))
                    else -> sb.append(ch)
                }
            }
            return sb.append('"').toString()
        }
    }
}
