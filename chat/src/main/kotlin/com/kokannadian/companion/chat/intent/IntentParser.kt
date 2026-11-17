package com.kokannadian.companion.chat.intent

import com.kokannadian.companion.chat.json.MiniJson
import com.kokannadian.companion.core.intent.CommandNegation
import com.kokannadian.companion.core.tools.ToolNames
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Result of deterministic intent parsing. */
sealed interface Intent {
    /** A complete tool call: [argsJson] matches the tool's schema in docs/TOOLS.md exactly. */
    data class Tool(
        val toolName: String,
        val argsJson: String,
        val args: Map<String, Any?>,
    ) : Intent

    /** Clearly a tool request, but a required detail is missing; ask the user. */
    data class NeedsDetail(
        val toolName: String,
        val missing: String,
    ) : Intent

    /** Not a recognised command: hand the text to the LLM path. */
    object Unrecognised : Intent
}

/**
 * Deterministic keyword intent parser for typed commands. Runs before the LLM so the common
 * actions work instantly, offline, and identically on every phone (and in JVM tests).
 *
 * Design: normalise -> strip polite prefixes ("hey", "please", "can you", "could you") ->
 * try each tool's anchored patterns in a fixed order (timer, alarm, reminder, calendar, note,
 * open app) -> extract times with [TimeExpressions] against an injected clock. Patterns are
 * anchored at the start of the (stripped) request so narrative text ("I set an alarm yesterday
 * and slept through it") is NOT treated as a command; anything unmatched falls through.
 *
 * [CommandNegation] runs after list/cancel matches: "don't remind me", "stop reminding me",
 * and "never mind" fall through. "don't forget to remind me" and "remind me not to forget"
 * stay reminder requests. "stop the X reminder" is still cancel_reminder.
 */
class IntentParser(
    private val now: () -> LocalDateTime = { LocalDateTime.now() },
) {
    fun parse(input: String): Intent {
        val text = normalise(input)
        if (text.isEmpty()) return Intent.Unrecognised
        // Read/cancel requests are often phrased as questions ("what are my reminders?"), so check them first.
        val req = stripPolite(text.trimEnd('?', '!', '.', ' '))
        listOrCancel(req)?.let { return it }
        if (CommandNegation.isDeclined(req) || CommandNegation.isDeclined(text)) return Intent.Unrecognised
        if (text.endsWith("?") && isQuestionAbout(text)) return Intent.Unrecognised
        return timer(req) ?: alarm(req) ?: reminder(req) ?: calendar(req) ?: note(req) ?: openApp(req) ?: Intent.Unrecognised
    }

    // ---- normalisation -----------------------------------------------------------------------

    private fun normalise(s: String) =
        s
            .trim()
            .replace('\u2019', '\'')
            .replace('\u2018', '\'')
            .replace('\u201C', '"')
            .replace('\u201D', '"')
            .replace(Regex("\\s+"), " ")

    private val politeRe =
        Regex(
            "^(?:(?:hey|hi|ok|okay|so|um|oh|yo)\\b[,!]?\\s*)?(?:(?:companion|babe|hun)\\b[,!]?\\s*)?" +
                "(?:(?:please|pls|plz|kindly)\\s+)?(?:(?:can|could|would|will)\\s+you\\s+(?:please\\s+)?)?" +
                "(?:(?:please|pls|plz)\\s+)?(?:(?:i\\s+need\\s+you\\s+to|i\\s+want\\s+you\\s+to|go\\s+ahead\\s+and)\\s+)?",
            RegexOption.IGNORE_CASE,
        )

    private fun stripPolite(s: String) =
        s.replaceFirst(politeRe, "").replace(Regex("[,\\s]+(?:please|pls|thanks|thank you|thx)$", RegexOption.IGNORE_CASE), "").trim()

    /** "do you remember what time my alarm is?" etc: questions about the tool, not commands. */
    private fun isQuestionAbout(t: String) =
        Regex(
            "^(?:what|when|why|how|who|where|did|do|does|is|are|have|has|was|were)\\b",
            RegexOption.IGNORE_CASE,
        ).containsMatchIn(stripPolite(t))

    private fun cleanup(s: String) =
        s
            .trim()
            .trim(',', ';', ':', '-', '.', ' ')
            .replace(Regex("\\s+"), " ")
            .replace(Regex("^(?:that|to|about|for)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+(?:at|on|for|by|in)$", RegexOption.IGNORE_CASE), "")
            .trim()

    private val iso = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

    private fun isoOf(dt: LocalDateTime) = if (dt.second != 0) dt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) else dt.format(iso)

    private fun tool(
        name: String,
        vararg args: Pair<String, Any?>,
    ): Intent.Tool {
        val map = linkedMapOf(*args.filter { it.second != null }.toTypedArray())
        return Intent.Tool(name, MiniJson.write(map), map)
    }

    // ---- list_reminders / list_notes / cancel_reminder ---------------------------------------

    private val showVerb =
        "(?:what\\s+are|what're|whats|what's|what\\s+is|show|list|tell|read|check|see|view|get|give|pull\\s+up|go\\s+over)"

    private val listRemindersRes =
        listOf(
            // "what are my reminders", "show me my upcoming reminders", "list reminders", "my reminders"
            Regex(
                "^(?:$showVerb\\s+)?(?:me\\s+)?(?:all\\s+)?(?:of\\s+)?(?:my|the)?\\s*(?:upcoming|current|active|scheduled|pending)?\\s*" +
                    "reminders(?:\\s+(?:today|for today|this week|coming up|i have|i've got|i set|you set|set))?$",
                RegexOption.IGNORE_CASE,
            ),
            // "what reminders do I have", "do I have any reminders", "any reminders today"
            Regex(
                "^what\\s+reminders\\s+(?:do\\s+i\\s+have|have\\s+i\\s+got|are\\s+(?:set|there|coming\\s+up)).*$",
                RegexOption.IGNORE_CASE,
            ),
            Regex("^(?:do\\s+i\\s+have\\s+)?any\\s+reminders(?:\\s+.*)?$", RegexOption.IGNORE_CASE),
        )

    private val listNotesRes =
        listOf(
            // "show my notes", "what are my notes", "list my notes about groceries", "read me my notes"
            Regex(
                "^(?:$showVerb\\s+)?(?:me\\s+)?(?:all\\s+)?(?:of\\s+)?(?:my|the)?\\s*(?:saved\\s+)?notes" +
                    "(?:\\s+(?:about|on|with|containing|mentioning|for)\\s+(.+))?$",
                RegexOption.IGNORE_CASE,
            ),
            // "what notes do I have", "do I have any notes about rent"
            Regex(
                "^(?:what\\s+notes\\s+(?:do\\s+i\\s+have|have\\s+i\\s+(?:got|saved))|(?:do\\s+i\\s+have\\s+)?any\\s+notes)" +
                    "(?:\\s+(?:about|on|with|containing|mentioning|for)\\s+(.+))?$",
                RegexOption.IGNORE_CASE,
            ),
        )

    private val cancelVerb = "(?:cancel|delete|remove|clear|drop|scrap|turn\\s+off|get\\s+rid\\s+of)"

    private val cancelReminderRes =
        listOf(
            // "cancel the dentist reminder", "delete my call mom reminder"
            Regex("^$cancelVerb\\s+(?:the|my|that)\\s+(.+?)\\s+reminder$", RegexOption.IGNORE_CASE),
            // "cancel my reminder to call mom", "remove the reminder about the dentist"
            Regex("^$cancelVerb\\s+(?:the|my|that)\\s+reminder\\s+(?:to|about|for|of)\\s+(.+)$", RegexOption.IGNORE_CASE),
            // "cancel my reminder", "delete a reminder"
            Regex("^$cancelVerb\\s+(?:the|my|that|a|one|one\\s+of\\s+my)\\s+reminders?()$", RegexOption.IGNORE_CASE),
            // "stop the timesheet reminder", "stop my reminder to submit the timesheet"
            Regex("^stop\\s+(?:the|my|that)\\s+(.+?)\\s+reminder$", RegexOption.IGNORE_CASE),
            Regex("^stop\\s+(?:the|my|that)\\s+reminder\\s+(?:to|about|for|of)\\s+(.+)$", RegexOption.IGNORE_CASE),
        )

    // K6: delete one note by typing. Never "all": the plural forms only ask which one, and the tool binds the card to
    // exactly one note (several matches are listed back without a card).
    private val deleteNoteVerb = "(?:delete|remove|erase|trash|bin|scrap|get\\s+rid\\s+of|throw\\s+(?:away|out))"

    private val deleteNoteRes =
        listOf(
            // "delete my note about groceries", "remove the note called gift ideas", "delete note titled wifi"
            Regex(
                "^$deleteNoteVerb\\s+(?:the\\s+|my\\s+|that\\s+)?note\\s+" +
                    "(?:about|on|for|called|named|titled|with|that\\s+says|saying|that\\s+mentions|mentioning)\\s+(.+)$",
                RegexOption.IGNORE_CASE,
            ),
            // "delete the note "groceries"", "delete my note: groceries"
            Regex("^$deleteNoteVerb\\s+(?:the\\s+|my\\s+|that\\s+)?note\\s*(?::\\s*|\"|')(.+?)[\"']?$", RegexOption.IGNORE_CASE),
            // "delete the groceries note", "get rid of my wifi password note"
            Regex("^$deleteNoteVerb\\s+(?:the|my|that)\\s+(.+?)\\s+note$", RegexOption.IGNORE_CASE),
            // "delete a note", "remove one of my notes", "delete my notes": which one?
            Regex("^$deleteNoteVerb\\s+(?:the|my|that|a|one|one\\s+of\\s+my|one\\s+of\\s+the)\\s+notes?()$", RegexOption.IGNORE_CASE),
        )

    private fun deleteNote(req: String): Intent? {
        for (re in deleteNoteRes) {
            val m = re.matchEntire(req) ?: continue
            val text =
                cleanup(m.groupValues[1])
                    .replace(Regex("^(?:the|my)\\s+", RegexOption.IGNORE_CASE), "")
                    .trim('"', '\'', ' ')
            if (text.isEmpty()) return Intent.NeedsDetail(ToolNames.DELETE_NOTE, "text")
            return tool(ToolNames.DELETE_NOTE, "text" to text)
        }
        return null
    }

    private fun listOrCancel(req: String): Intent? {
        if (listRemindersRes.any { it.matches(req) }) return tool(ToolNames.LIST_REMINDERS)
        deleteNote(req)?.let { return it }
        for (re in listNotesRes) {
            val m = re.matchEntire(req) ?: continue
            val q =
                m.groupValues
                    .getOrNull(1)
                    ?.let(::cleanup)
                    ?.ifEmpty { null }
            return tool(ToolNames.LIST_NOTES, "query" to q)
        }
        for (re in cancelReminderRes) {
            val m = re.matchEntire(req) ?: continue
            val text = cleanup(m.groupValues[1]).replace(Regex("^(?:the|my)\\s+", RegexOption.IGNORE_CASE), "")
            if (text.isEmpty()) return Intent.NeedsDetail(ToolNames.CANCEL_REMINDER, "text")
            return tool(ToolNames.CANCEL_REMINDER, "text" to text)
        }
        return null
    }

    // ---- start_timer -------------------------------------------------------------------------

    private val timerRes =
        listOf(
            // "timer 10 minutes", "set a timer for 5 min", "start a timer for an hour and a half called pasta"
            Regex(
                "^(?:set|start|put on|make|create)?\\s*(?:a|an|the|me a)?\\s*timer\\s*(?:for|of|on)?\\s*(.+?)(?:\\s+(?:called|named|labell?ed|for the|for my)\\s+(.+))?$",
                RegexOption.IGNORE_CASE,
            ),
            // "10 minute timer", "start a 90 second timer for the eggs"
            Regex(
                "^(?:set|start|put on|make|create)?\\s*(?:a|an|me a)?\\s*(.+?)\\s+timer(?:\\s+(?:for|called|named)\\s+(?:the\\s+|my\\s+)?(.+))?$",
                RegexOption.IGNORE_CASE,
            ),
            // "count down 3 minutes", "countdown from 5 minutes"
            Regex("^count\\s*down\\s+(?:from\\s+)?(.+)$", RegexOption.IGNORE_CASE),
        )

    private fun timer(req: String): Intent? {
        // bare "timer" / "set a timer"
        if (Regex("^(?:set|start)?\\s*(?:a|an|the|me a)?\\s*timer$", RegexOption.IGNORE_CASE).matches(req)) {
            return Intent.NeedsDetail(ToolNames.START_TIMER, "duration")
        }
        val imperative = Regex("^(?:set|start|put on|make|create|timer)\\b", RegexOption.IGNORE_CASE).containsMatchIn(req)
        for (re in timerRes) {
            val m = re.matchEntire(req) ?: continue
            val dur = m.groupValues[1].trim()
            if (dur.isEmpty()) return Intent.NeedsDetail(ToolNames.START_TIMER, "duration")
            val secs =
                TimeExpressions.parseDurationSeconds(dur.replace(Regex("^(?:for|of)\\s+"), ""))
                    ?: return if (re === timerRes[0] && imperative) Intent.NeedsDetail(ToolNames.START_TIMER, "duration") else null
            val label =
                m.groupValues
                    .getOrNull(2)
                    ?.let(::cleanup)
                    ?.takeIf { it.isNotEmpty() }
            return tool(ToolNames.START_TIMER, "seconds" to secs, "label" to label)
        }
        return null
    }

    // ---- set_alarm ---------------------------------------------------------------------------

    private val alarmRe =
        Regex(
            "^(?:(?:set|make|create|add)\\s+(?:an?\\s+|my\\s+|the\\s+)?alarm|alarm|wake\\s+me(?:\\s+up)?|get\\s+me\\s+up)" +
                "\\s*(?:for|at|@|to)?\\s*(.*?)(?:\\s+(?:called|named|labell?ed|saying)\\s+(.+))?$",
            RegexOption.IGNORE_CASE,
        )

    private val leadingClockRe =
        Regex(
            "^(?:at\\s+)?(\\d{1,2}(?::\\d{2})?\\s*(?:a\\.?m\\.?|p\\.?m\\.?)?|noon|midnight)(?![\\w:])(.*)$",
            RegexOption.IGNORE_CASE,
        )

    private fun alarm(req: String): Intent? {
        val m = alarmRe.matchEntire(req) ?: return null
        if (hasIntervalPhrase(req)) return null // "every other day at 7am": alarms here don't repeat
        val explicit = !req.lowercase().startsWith("alarm")
        val whenText = m.groupValues[1].trim()
        if (whenText.isEmpty()) return if (explicit) Intent.NeedsDetail(ToolNames.SET_ALARM, "time") else null
        // Alarms are a time of day. A bare "7" means 07:00 and "17:30" means 17:30 (no am/pm guessing).
        val lead = leadingClockRe.matchEntire(whenText)
        val (time, rest) =
            if (lead != null) {
                (TimeExpressions.parseClock(lead.groupValues[1], null) ?: return Intent.NeedsDetail(ToolNames.SET_ALARM, "time")) to
                    lead.groupValues[2]
            } else {
                val found =
                    TimeExpressions.find(whenText, now())
                        ?: return if (explicit) Intent.NeedsDetail(ToolNames.SET_ALARM, "time") else null
                found.dateTime.toLocalTime() to found.remainder
            }
        val label = (m.groupValues[2].takeIf { it.isNotBlank() } ?: rest).let(::cleanup).takeIf { it.isNotEmpty() }
        return tool(ToolNames.SET_ALARM, "hour" to time.hour, "minute" to time.minute, "label" to label)
    }

    // ---- set_reminder ------------------------------------------------------------------------

    private val reminderRe =
        Regex(
            "^(?:remind\\s+me|set\\s+(?:a|an)?\\s*reminder|add\\s+(?:a\\s+)?reminder|create\\s+(?:a\\s+)?reminder|reminder|don't\\s+let\\s+me\\s+forget|make\\s+sure\\s+i\\s+(?:remember|don't\\s+forget))\\b\\s*(.*)$",
            RegexOption.IGNORE_CASE,
        )

    private fun reminder(req: String): Intent? {
        val m = reminderRe.matchEntire(req) ?: return null
        var body = m.groupValues[1].trim()
        // "remind me what we talked about" / "remind me who..." -> conversation, not a tool.
        if (Regex(
                "^(?:what|who|why|how|where|which|of\\s+(?:the|that|when))\\b",
                RegexOption.IGNORE_CASE,
            ).containsMatchIn(body)
        ) {
            return null
        }
        // \b: "fortnightly" must keep its "for".
        body = body.replace(Regex("^(?:(?:to|for|about|that)\\b|:)\\s*", RegexOption.IGNORE_CASE), "")
        val extracted = extractRepeat(body) ?: return null
        val found = TimeExpressions.find(extracted.body, now())
        val text =
            cleanup(found?.remainder ?: extracted.body).replace(
                Regex("^(?:to|that|about)\\s+", RegexOption.IGNORE_CASE),
                "",
            )
        if (text.isEmpty()) return Intent.NeedsDetail(ToolNames.SET_REMINDER, "text")
        if (found == null) return Intent.NeedsDetail(ToolNames.SET_REMINDER, "time")
        return tool(
            ToolNames.SET_REMINDER,
            "text" to text,
            "at" to isoOf(found.dateTime),
            "repeat" to extracted.repeat,
        )
    }

    /**
     * Typed `repeat` for set_reminder from English schedule phrases. Same object SetReminderTool /
     * RepeatArg accept (`{"freq":"daily"|"weekdays"|"weekly","interval"?,"days"?}`). Non-schedule uses of
     * "every" ("every time I…", "every now and then") are left alone.
     *
     * Intervals match FallbackIntentParser: "every other / second / 2nd / third / 3rd day", "every N days"
     * (2..365), "every other / N weeks on <days>", "on <days> every other week", "every other <weekday>",
     * "fortnightly on <days>" (2..52). Ambiguous ones make the whole reminder fall through (null), never a
     * one-off with the phrase left in its text: "every other week" / "every 2 weeks" with no day, "every second
     * monday" (or the 2nd Monday of the month?), "biweekly", "every couple of days", "every other month" (no
     * monthly intervals here), "every 1 day", "every 3 day", out of range, or two repeat phrases at once.
     */
    private data class ExtractedRepeat(
        val body: String,
        val repeat: Map<String, Any>?,
    )

    private data class RepeatHit(
        val start: Int,
        val endExclusive: Int,
        val rule: Map<String, Any>,
        /** For "every Monday", leave the weekday so TimeExpressions can pick the first date. */
        val leaveInBody: String? = null,
    )

    // Longer names first so "monday" wins over "mon".
    private val WEEKDAY_CANON =
        mapOf(
            "mondays" to "MON",
            "monday" to "MON",
            "mon" to "MON",
            "tuesdays" to "TUE",
            "tuesday" to "TUE",
            "tues" to "TUE",
            "tue" to "TUE",
            "wednesdays" to "WED",
            "wednesday" to "WED",
            "weds" to "WED",
            "wed" to "WED",
            "thursdays" to "THU",
            "thursday" to "THU",
            "thurs" to "THU",
            "thur" to "THU",
            "thu" to "THU",
            "fridays" to "FRI",
            "friday" to "FRI",
            "fri" to "FRI",
            "saturdays" to "SAT",
            "saturday" to "SAT",
            "sat" to "SAT",
            "sundays" to "SUN",
            "sunday" to "SUN",
            "sun" to "SUN",
        )

    private val weekdayAlt = WEEKDAY_CANON.keys.joinToString("|")

    private val everyWeekdaysRe = Regex("\\bevery\\s+weekdays?\\b", RegexOption.IGNORE_CASE)

    private val everyWeekdayNameRe = Regex("\\bevery\\s+($weekdayAlt)\\b", RegexOption.IGNORE_CASE)

    private val everyDayRe = Regex("\\b(?:every\\s+day|everyday|daily)\\b", RegexOption.IGNORE_CASE)

    private val everyWeekRe = Regex("\\b(?:every\\s+week|weekly)\\b", RegexOption.IGNORE_CASE)

    private val determinerWords =
        setOf("the", "a", "an", "my", "our", "your", "this", "that", "his", "her", "their")

    private fun precededByDeterminer(
        body: String,
        start: Int,
    ): Boolean {
        val before = body.substring(0, start).trimEnd()
        if (before.isEmpty()) return false
        val prev = before.substringAfterLast(' ').lowercase().trimEnd(',', '.', ':', ';', '-')
        return prev in determinerWords
    }

    /** null = an interval phrase this parser won't guess at: the reminder falls through. */
    private fun extractRepeat(body: String): ExtractedRepeat? {
        val interval = findIntervalRepeat(body)
        if (interval === AMBIGUOUS_INTERVAL) return null
        if (interval != null && findRepeat(body.replaceRange(interval.start, interval.endExclusive, " ")) != null) return null
        val hit = interval ?: findRepeat(body) ?: return ExtractedRepeat(body, null)
        val rewritten = body.replaceRange(hit.start, hit.endExclusive, hit.leaveInBody ?: "")
        val cleaned =
            rewritten
                .replace(Regex("\\s+,\\s*"), ", ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .trim(',', ' ', '-')
        return ExtractedRepeat(cleaned, hit.rule)
    }

    private fun findRepeat(body: String): RepeatHit? {
        val hits = mutableListOf<RepeatHit>()
        everyWeekdaysRe.find(body)?.let { m ->
            hits += RepeatHit(m.range.first, m.range.last + 1, mapOf("freq" to "weekdays"))
        }
        everyWeekdayNameRe.find(body)?.let { m ->
            val raw = m.groupValues[1]
            val canon = WEEKDAY_CANON[raw.lowercase()] ?: return@let
            hits +=
                RepeatHit(
                    m.range.first,
                    m.range.last + 1,
                    mapOf("freq" to "weekly", "days" to listOf(canon)),
                    leaveInBody = raw,
                )
        }
        everyDayRe.find(body)?.let { m ->
            val token = m.value.lowercase()
            // "the daily briefing" / "my everyday routine" are not a schedule.
            if ((token == "daily" || token == "everyday") && precededByDeterminer(body, m.range.first)) {
                return@let
            }
            hits += RepeatHit(m.range.first, m.range.last + 1, mapOf("freq" to "daily"))
        }
        everyWeekRe.find(body)?.let { m ->
            if (m.value.equals("weekly", ignoreCase = true) && precededByDeterminer(body, m.range.first)) {
                return@let
            }
            hits += RepeatHit(m.range.first, m.range.last + 1, mapOf("freq" to "weekly"))
        }
        return hits.minByOrNull { it.start }
    }

    private val AMBIGUOUS_INTERVAL = RepeatHit(-1, -1, emptyMap())

    /** Same limits as RepeatArg (daily 365, weekly 52). */
    private val MAX_DAY_INTERVAL = 365
    private val MAX_WEEK_INTERVAL = 52

    private val intervalWordAlt =
        "other|second|2nd|third|3rd|\\d{1,4}|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|fifteen|twenty|thirty"
    private val dayListAlt = "(?:$weekdayAlt)(?:\\s*(?:,|and|&)\\s*(?:$weekdayAlt))*"
    private val everyNDaysRe = Regex("\\b(?:every|each)\\s+($intervalWordAlt)\\s+(days?)\\b", RegexOption.IGNORE_CASE)
    private val everyNWeeksOnRe =
        Regex("\\b(?:every|each)\\s+($intervalWordAlt)\\s+(weeks?)\\s+on\\s+($dayListAlt)\\b", RegexOption.IGNORE_CASE)
    private val onDaysEveryNWeeksRe =
        Regex("\\bon\\s+($dayListAlt)\\s+(?:every|each)\\s+($intervalWordAlt)\\s+(weeks?)\\b", RegexOption.IGNORE_CASE)
    private val fortnightlyOnRe = Regex("\\bfortnightly\\s+on\\s+($dayListAlt)\\b", RegexOption.IGNORE_CASE)
    private val everyOtherDayNameRe = Regex("\\bevery\\s+other\\s+($dayListAlt)\\b", RegexOption.IGNORE_CASE)

    /** Interval-looking phrases left after the supported ones: never guessed. */
    private val intervalUnsupportedRe =
        Regex(
            "\\b(?:(?:every|each)\\s+(?:$intervalWordAlt|couple|few)\\b|bi-?weekly|fortnightly|bi-?monthly)",
            RegexOption.IGNORE_CASE,
        )

    private val numberWords =
        mapOf(
            "one" to 1,
            "two" to 2,
            "three" to 3,
            "four" to 4,
            "five" to 5,
            "six" to 6,
            "seven" to 7,
            "eight" to 8,
            "nine" to 9,
            "ten" to 10,
            "eleven" to 11,
            "twelve" to 12,
            "fifteen" to 15,
            "twenty" to 20,
            "thirty" to 30,
        )

    /** "other"/"second"/"2nd"/"third"/"3rd" with a singular unit, a number (word) with a plural one; else null. */
    private fun intervalOf(
        raw: String,
        unit: String,
    ): Int? {
        val w = raw.lowercase()
        val plural = unit.endsWith("s", ignoreCase = true)
        val ordinal = mapOf("other" to 2, "second" to 2, "2nd" to 2, "third" to 3, "3rd" to 3)
        ordinal[w]?.let { return if (plural) null else it }
        if (!plural) return null
        return w.toIntOrNull() ?: numberWords[w]
    }

    private fun daysOf(list: String): List<String> =
        Regex("\\b($weekdayAlt)\\b", RegexOption.IGNORE_CASE)
            .findAll(list)
            .mapNotNull { WEEKDAY_CANON[it.value.lowercase()] }
            .distinct()
            .sortedBy { DAY_ORDER.indexOf(it) }
            .toList()

    private val DAY_ORDER = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
    private val DAY_FULL =
        mapOf(
            "MON" to "monday",
            "TUE" to "tuesday",
            "WED" to "wednesday",
            "THU" to "thursday",
            "FRI" to "friday",
            "SAT" to "saturday",
            "SUN" to "sunday",
        )

    private fun weeklyIntervalHit(
        range: IntRange,
        n: Int?,
        dayList: String,
    ): RepeatHit {
        if (n == null || n !in 2..MAX_WEEK_INTERVAL) return AMBIGUOUS_INTERVAL
        val days = daysOf(dayList)
        if (days.isEmpty()) return AMBIGUOUS_INTERVAL
        return RepeatHit(
            range.first,
            range.last + 1,
            mapOf("freq" to "weekly", "interval" to n, "days" to days),
            // One day: leave it so TimeExpressions picks its first date. Several: the tool starts on the first match.
            leaveInBody = if (days.size == 1) DAY_FULL.getValue(days[0]) else null,
        )
    }

    /** A supported interval, [AMBIGUOUS_INTERVAL], or null when the text has no interval phrase at all. */
    private fun findIntervalRepeat(body: String): RepeatHit? {
        everyNDaysRe.find(body)?.let { m ->
            val n = intervalOf(m.groupValues[1], m.groupValues[2])
            if (n == null || n !in 2..MAX_DAY_INTERVAL) return AMBIGUOUS_INTERVAL
            return RepeatHit(m.range.first, m.range.last + 1, mapOf("freq" to "daily", "interval" to n))
        }
        everyNWeeksOnRe.find(body)?.let { m ->
            return weeklyIntervalHit(m.range, intervalOf(m.groupValues[1], m.groupValues[2]), m.groupValues[3])
        }
        onDaysEveryNWeeksRe.find(body)?.let { m ->
            return weeklyIntervalHit(m.range, intervalOf(m.groupValues[2], m.groupValues[3]), m.groupValues[1])
        }
        fortnightlyOnRe.find(body)?.let { m -> return weeklyIntervalHit(m.range, 2, m.groupValues[1]) }
        everyOtherDayNameRe.find(body)?.let { m -> return weeklyIntervalHit(m.range, 2, m.groupValues[1]) }
        if (intervalUnsupportedRe.containsMatchIn(body)) return AMBIGUOUS_INTERVAL
        return null
    }

    /** Whether [text] has an interval phrase at all (alarms and calendar events don't repeat: fall through). */
    private fun hasIntervalPhrase(text: String): Boolean = findIntervalRepeat(text) != null

    // ---- add_calendar_event ------------------------------------------------------------------

    private val calendarRes =
        listOf(
            // "add dentist to my calendar tomorrow at 3pm", "put lunch with Ana on my calendar at 12:30"
            Regex(
                "^(?:add|put|pop|stick)\\s+(.+?)\\s+(?:to|on|in|into)\\s+(?:my|the)\\s+(?:calendar|schedule|diary|agenda)\\b\\s*(.*)$",
                RegexOption.IGNORE_CASE,
            ),
            // "add an event: dentist friday at 3", "schedule a meeting with Sam on friday at 10"
            Regex(
                "^(?:add|create|make|new|schedule|set\\s+up)\\s+(?:a|an)?\\s*(?:calendar\\s+)?(event|appointment|meeting|call)\\s*(?:called|named|for|:)?\\s*(.+)$",
                RegexOption.IGNORE_CASE,
            ),
            // "schedule a meeting with Sam on friday at 10", "book dinner with Mia tomorrow at 7pm"
            Regex("^(?:schedule|book|calendar)\\s+(.+)$", RegexOption.IGNORE_CASE),
        )

    private fun calendar(req: String): Intent? {
        if (hasIntervalPhrase(req)) return null // add_calendar_event has no recurrence
        for ((i, re) in calendarRes.withIndex()) {
            val m = re.matchEntire(req) ?: continue
            val joined =
                when (i) {
                    0 -> m.groupValues[1] + " " + m.groupValues[2]
                    // "meeting with Sam ..." keeps the noun; "event: dentist ..." drops it
                    1 ->
                        if (m.groupValues[2].startsWith("with ", ignoreCase = true)) {
                            m.groupValues[1].replaceFirstChar { it.uppercase() } + " " +
                                m.groupValues[2]
                        } else {
                            m.groupValues[2]
                        }
                    else -> m.groupValues[1]
                }
            val n = now()
            // Optional "for 2 hours" / "for an hour" duration -> end
            var rest = joined
            var durSecs: Long? = null
            Regex(
                "\\bfor\\s+((?:\\d+|an?|one|two|three|half an?)\\s*(?:hours?|hrs?|minutes?|mins?)(?:\\s+and\\s+a\\s+half)?)\\b",
                RegexOption.IGNORE_CASE,
            ).find(rest)?.let { d ->
                durSecs = TimeExpressions.parseDurationSeconds(d.groupValues[1])
                rest = rest.removeRange(d.range)
            }
            // Optional location: "at the cafe" / "in room 4" when it doesn't look like a time
            var location: String? = null
            Regex(
                "\\b(?:at|in)\\s+((?:the\\s+)?[A-Za-z][\\w' ]*?)(?=\\s+(?:on|at|tomorrow|today|tonight|next|this|monday|tuesday|wednesday|thursday|friday|saturday|sunday|from|for)\\b|$)",
                RegexOption.IGNORE_CASE,
            ).findAll(rest)
                .firstOrNull { loc ->
                    val v = loc.groupValues[1].trim()
                    !Regex(
                        "^(?:noon|midnight|the\\s+(?:morning|afternoon|evening)|an?\\s|\\d)",
                        RegexOption.IGNORE_CASE,
                    ).containsMatchIn(v) &&
                        !Regex(
                            "^(?:half|one|two|three|four|five|six|seven|eight|nine|ten|twenty|thirty)\\b",
                            RegexOption.IGNORE_CASE,
                        ).containsMatchIn(v)
                }?.let { loc ->
                    location = loc.groupValues[1].trim()
                    rest = rest.removeRange(loc.range)
                }
            val found = TimeExpressions.find(rest, n)
            val title =
                cleanup(found?.remainder ?: rest)
                    .replace(Regex("^(?:a|an)\\s+(?=\\w+\\s+with\\b)", RegexOption.IGNORE_CASE), "")
            if (title.isEmpty()) return Intent.NeedsDetail(ToolNames.ADD_CALENDAR_EVENT, "title")
            if (found == null) return if (i == 2) null else Intent.NeedsDetail(ToolNames.ADD_CALENDAR_EVENT, "start")
            val end = durSecs?.let { found.dateTime.plusSeconds(it) }
            return tool(
                ToolNames.ADD_CALENDAR_EVENT,
                "title" to title,
                "start" to isoOf(found.dateTime),
                "end" to end?.let(::isoOf),
                "location" to location,
            )
        }
        return null
    }

    // ---- create_note -------------------------------------------------------------------------

    private val noteRes =
        listOf(
            // "note titled shopping: eggs, milk", "make a note called ideas: ..."
            Regex(
                "^(?:take|make|create|write|add|save|jot)?\\s*(?:a|an|me a)?\\s*note\\s+(?:titled|called|named)\\s+(.+?)\\s*[:\\-]\\s*(.+)$",
                RegexOption.IGNORE_CASE,
            ),
            // "take a note: buy milk", "note to self: ...", "make a note that the wifi password is on the router"
            Regex(
                "^(?:(?:take|make|create|write|add|save|jot)\\s+(?:down\\s+)?(?:a|an|me a)?\\s*(?:quick\\s+)?note|note\\s+to\\s+self|note\\s+down|note(?=\\s*(?:that\\b|:|-)))\\b\\s*(?:that|to\\s+self|saying|:|-)?\\s*(.+)$",
                RegexOption.IGNORE_CASE,
            ),
            // "write down that ...", "jot down ..."
            Regex("^(?:write|jot|put)\\s+(?:this\\s+)?down\\s*(?:that|:)?\\s*(.+)$", RegexOption.IGNORE_CASE),
        )

    private fun note(req: String): Intent? {
        noteRes[0].matchEntire(req)?.let { m ->
            return tool(
                ToolNames.CREATE_NOTE,
                "title" to cleanup(m.groupValues[1]).takeIf { it.isNotEmpty() },
                "body" to m.groupValues[2].trim(),
            )
        }
        for (re in noteRes.drop(1)) {
            val m = re.matchEntire(req) ?: continue
            val body =
                m.groupValues[1]
                    .trim()
                    .replace(Regex("^(?:to\\s+self\\s*:?|that|:)\\s*", RegexOption.IGNORE_CASE), "")
                    .trim()
            if (body.isEmpty()) return Intent.NeedsDetail(ToolNames.CREATE_NOTE, "body")
            return tool(ToolNames.CREATE_NOTE, "body" to body)
        }
        if (Regex("^(?:take|make|create)\\s+(?:a|an)\\s+note$", RegexOption.IGNORE_CASE).matches(req)) {
            return Intent.NeedsDetail(ToolNames.CREATE_NOTE, "body")
        }
        return null
    }

    // ---- open_app ----------------------------------------------------------------------------

    private val openRe =
        Regex(
            "^(?:open|launch|start|run|fire\\s+up|pull\\s+up|bring\\s+up)\\s+(?:up\\s+)?(?:the\\s+|my\\s+)?(?:app\\s+)?(.+?)(?:\\s+app)?(?:\\s+for\\s+me)?$",
            RegexOption.IGNORE_CASE,
        )

    /** Words after "open" that mean something other than an app ("open up to me", "open the door"). */
    private val notApps =
        setOf(
            "up",
            "to",
            "about",
            "your heart",
            "me",
            "my heart",
            "the door",
            "door",
            "the window",
            "window",
            "a window",
            "a conversation",
            "conversation",
            "it",
            "this",
            "that",
            "them",
            "him",
            "her",
            "a bottle",
            "a can",
            "a jar",
            "the box",
            "a box",
            "your mind",
            "my mind",
            "your eyes",
            "my eyes",
            "a tab",
            "an account",
            "a bank account",
            "a business",
            "a shop",
            "a store",
            "a restaurant",
            "a new chapter",
            "a timer",
            "an alarm",
            "a reminder",
            "a note",
            "over",
            "again",
            "with",
            "fresh",
            "a fight",
            "a discussion",
        )

    private fun openApp(req: String): Intent? {
        val m = openRe.matchEntire(req) ?: return null
        val name = m.groupValues[1].trim().trimEnd('.', '!')
        val lower = name.lowercase()
        if (lower in notApps || lower.startsWith("up ") || lower.startsWith("to ") || lower.startsWith("about ")) return null
        if (lower.startsWith("a ") || lower.startsWith("an ")) return null // apps aren't "a bath" / "an account"
        if (name.split(' ').size > 3) return null // "open the email from my boss about friday" is not an app name
        if (req.lowercase().startsWith("start") && Regex("^(?:a|an|the|my|to|over|again|with)\\b").containsMatchIn(lower)) return null
        return tool(ToolNames.OPEN_APP, "app_name" to name)
    }
}
