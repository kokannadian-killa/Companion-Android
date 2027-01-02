package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.chat.json.MiniJson
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.text.CalendarText
import com.kokannadian.companion.core.text.InexactReminderCopy
import com.kokannadian.companion.core.text.TimerText
import com.kokannadian.companion.core.time.IsoTime
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Scripted persona lines for tool outcomes: PG-13, warm, witty, playfully flirty at most, never
 * sexual, always an adult voice. Every line here is run through the safety layer in tests.
 *
 * Lines are chosen deterministically ([variant] picks one from a small pool) so tests are stable
 * but users still hear some variety. Flirting is OFF by default (opt-in in Settings): [flirty]=false uses the
 * plain, warm pool only, and the controller also forces it off while a Support verdict is active.
 * No line guilt-trips or plays on fear of missing out (CompanionPromptSafetyTest scans them).
 */
class PersonaLines(
    private val today: () -> LocalDate = { LocalDate.now() },
    private val locale: Locale = Locale.getDefault(),
    /** Offset / `Z` times from the tool args are shown as the wall-clock time here ([IsoTime.parseLocal]). */
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    // ---- success ------------------------------------------------------------------------------

    /**
     * The line shown after an ok [result]. Persona flavour never claims more than the result does: the pool is keyed by
     * the result's [ToolOutcome] (DONE vs OPENED_FOR_YOU), so the calendar, which only opens a pre-filled screen, says
     * "opened… ready for you to save", never "added"/"booked". Caveats the tool reports (an inexact reminder) are kept.
     * A tool with no persona pool, or a line that would claim completion for a result that isn't DONE, shows the tool's
     * own message instead ([ToolResult.message] is the source of truth).
     */
    fun success(
        toolName: String,
        argsJson: String,
        result: ToolResult,
        variant: Int = 0,
        flirty: Boolean = false,
        confirmedAdult: Boolean = false,
    ): String {
        if (!result.ok) return failure(toolName, result.message, variant) // callers only pass ok results; never "done" for a failure
        val outcome = ToolOutcome.of(toolName, result)
        val args = MiniJson.parseObject(argsJson).orEmpty()
        val pool = pool(toolName, outcome, args) ?: return result.message
        val line = pick(if (flirty && confirmedAdult) pool.second else pool.first, variant) + caveat(toolName, result)
        return if (overclaims(outcome, line, result.message, args)) result.message else line
    }

    companion object {
        /**
         * The card when notifications (or the Reminders channel) are switched off in Settings, at any API level. Its
         * button reads "Open settings" and opens this app's notification settings; nothing was saved. The card retries once
         * when the user comes back, but only inside the 2-minute approval window, so the line never promises to finish
         * later on its own (PersonaOverclaimTest).
         */
        const val NOTIFICATIONS_OFF_PROMPT =
            "Notifications are switched off for this app, so your reminder couldn't pop up and I haven't saved it. " +
                "Tap Open settings and turn them on. If you're back within two minutes of tapping Allow, I'll finish up then; " +
                "after that, just ask me again."

        /**
         * The card when only the Reminders channel is switched off (the app's notifications are on). Persona's wording;
         * SetReminderTool's message says the same. "Two minutes of tapping Allow" is the approval window the retry runs in.
         */
        const val REMINDERS_CHANNEL_OFF =
            "Reminder notifications are switched off, so I can't ping you. Tap Open settings and turn on Reminders. " +
                "If you're back within two minutes of tapping Allow, I'll set it then; after that, just ask me again."

        /**
         * Back from the app's notification settings with notifications on but the Reminders channel still off (the
         * "half fixed" re-check): nothing was set. Persona's wording. Mapped in #227: `ChatController.permissionAnswered`
         * shows it as the next card's prompt when the half-fixed re-dispatch (back from NOTIFICATION_SETTINGS, not granted,
         * channel step not yet asked) comes back needing CHANNEL_NOTIFICATION_SETTINGS.
         */
        const val REMINDERS_CHANNEL_STILL_OFF =
            "Notifications are on now, but Reminders are still switched off, so I haven't set it. " +
                "Tap Open settings and turn on Reminders."

        /**
         * The on-phone product name. Must stay identical to `R.string.app_name`
         * (`app/src/main/res/values/strings.xml`). Changing the store name is this one line
         * plus that resource.
         */
        const val APP_NAME = "Companion"

        /**
         * No Settings screen opened at all (error `settings_unavailable`): nothing was set and nothing will retry. Persona's
         * wording. Since #230 only `SettingsRoute.CHANNEL_NOTIFICATION_SETTINGS` (the Reminders channel) gets it
         * (`ChatController.settingsUnavailableLine`), so it never names Reminders for another setting.
         */
        const val SETTINGS_COULDNT_OPEN =
            "I couldn't open Settings on this phone, so I haven't set it. " +
                "You can turn on Reminders for $APP_NAME in your phone's Settings, then ask me again."

        /**
         * Like [SETTINGS_COULDNT_OPEN], for when it's the app's notifications that are off: no Settings screen opened, nothing
         * was set and nothing will retry. Persona's wording. Mapped in #227, routes per #230:
         * `ChatController.settingsUnavailableLine` says it for `SettingsRoute.APP_NOTIFICATION_SETTINGS` and
         * `SettingsRoute.POST_NOTIFICATIONS_DENIED`; only the Reminders channel route gets [SETTINGS_COULDNT_OPEN], and every
         * other route gets [SETTINGS_COULDNT_OPEN_GENERIC].
         */
        const val SETTINGS_COULDNT_OPEN_NOTIFICATIONS =
            "I couldn't open Settings on this phone, so I haven't set it. " +
                "You can turn on notifications for $APP_NAME in your phone's Settings, then ask me again."

        /**
         * Neutral fallback for a `settings_unavailable` route that is neither the app's notifications nor the Reminders
         * channel: no Settings page opened, nothing was done and nothing will retry. It names no setting, so it can't send
         * the user to the wrong switch. Persona's wording. Mapped in #230: `ChatController.settingsUnavailableLine` says it
         * for `SettingsRoute.EXACT_ALARMS`, `SettingsRoute.CALENDAR` and any card value no route lists (never the
         * Reminders line).
         */
        const val SETTINGS_COULDNT_OPEN_GENERIC =
            "I couldn't open that Settings page on this phone, so I haven't done it. " +
                "You can change it in your phone's Settings app, then ask me again."

        /**
         * Appended to a set_reminder success line when the reminder was scheduled inexact (exact alarms off, or the
         * tool message says so). The reminder is already set; this only warns about timing and how to turn Alarms &
         * reminders on later. It does not promise the reminder will then fire on time, and it does not promise a retry
         * (ChatController already re-dispatched once on "Not now"). Matches the tool's how-to in SetReminderTool, minus
         * "to make it on time". Restored after QA #262: set_reminder is not in RESULT_TEXT_TOOLS, so the tool's how-to
         * never reached chat until this caveat carried it.
         */
        const val INEXACT_REMINDER_CAVEAT =
            "Heads up: without the Alarms & reminders permission it " + InexactReminderCopy.DELAY + ". " +
                "You can turn it on for $APP_NAME in your phone's Settings anytime."

        /**
         * The persona [line] claims more than the tool's own [resultMessage] does (QA follow-up 6 to #126). Only a
         * [ToolOutcome.DONE] result may back completion wording; for any other outcome every completion claim in the
         * line ("added", "booked", "set", "is on your calendar"…) must also be claimed by the result message itself.
         * The user's own words (string [args], e.g. an event titled "Booked flight") are removed from both texts first,
         * so a title can't make a claim or excuse one. Before this, any claim word in the message excused every claim
         * in the line.
         */
        internal fun overclaims(
            outcome: ToolOutcome,
            line: String,
            resultMessage: String,
            args: Map<String, Any?> = emptyMap(),
        ): Boolean {
            if (outcome == ToolOutcome.DONE) return false
            val userWords =
                args.values
                    .filterIsInstance<String>()
                    .filter { it.isNotBlank() }
                    .sortedByDescending { it.length }
            val extra = claims(withoutUserWords(line, userWords)) - claims(withoutUserWords(resultMessage, userWords))
            return extra.isNotEmpty()
        }

        private fun withoutUserWords(
            text: String,
            userWords: List<String>,
        ): String = userWords.fold(text) { t, w -> t.replace(w, " ", ignoreCase = true) }

        /** The completion claims in [text], normalised ("it's on your calendar" = "is on your calendar"). */
        private fun claims(text: String): Set<String> =
            ToolOutcome.COMPLETION_CLAIM
                .findAll(text.replace('’', '\''))
                .map { it.value.lowercase().replace(Regex("^(?:is|it's) "), "") }
                .toSet()
    }

    /** (plain, flirty) lines written for exactly this [outcome]; null = no persona pool, show the tool's message. */
    private fun pool(
        toolName: String,
        outcome: ToolOutcome,
        a: Map<String, Any?>,
    ): Pair<List<String>, List<String>>? =
        when (outcome to toolName) {
            ToolOutcome.DONE to ToolNames.SET_REMINDER -> {
                val what = str(a["text"]) ?: "that"
                val at = when2(str(a["at"]))
                listOf(
                    "Done! I'll nudge you to $what $at.",
                    "Reminder set: $what, $at. Consider it handled.",
                ) to
                    listOf(
                        "Done! I'll nudge you to $what $at. See? I'm useful *and* charming.",
                        "Locked in: $what, $at. Consider yourself officially nudged.",
                    )
            }
            ToolOutcome.DONE to ToolNames.SET_ALARM -> {
                // The clock app rings, not the companion: no "I'll wake you" here.
                val t = clock(int(a["hour"]), int(a["minute"]))
                val lbl = str(a["label"])?.let { " for $it" } ?: ""
                listOf("Alarm set for $t$lbl.", "Your alarm's set for $t$lbl. Sleep well.") to
                    listOf("Alarm set for $t$lbl. Rise and shine when it rings.", "Done, $t$lbl. Try not to hit snooze.")
            }
            ToolOutcome.DONE to ToolNames.START_TIMER -> {
                // The clock app runs the timer and rings: the companion doesn't count or shout.
                val secs = long(a["seconds"]) ?: 0
                val d = duration(secs)
                val lbl = str(a["label"])?.let { " for $it" } ?: ""
                listOf("Timer's running: $d$lbl.", "Started ${TimerText.aTimer(secs)}$lbl.") to
                    listOf(
                        "$d on the clock$lbl. Go on, you've got this.",
                        "Timer started: $d$lbl. Your clock app will ring when it's time.",
                    )
            }
            ToolOutcome.OPENED_FOR_YOU to ToolNames.ADD_CALENDAR_EVENT -> {
                // ACTION_INSERT: the calendar app is open with the event filled in; nothing is saved until the user taps Save.
                // Same middle as the card and the tool's result (CalendarText.details): title, "for <when>", "at <location>".
                val d = calendarDetails(a)
                listOf(
                    "I opened $d. It's ready for you to save: tap Save to keep it.",
                    "There you go, I opened $d, ready for you to save. Tap Save to keep it.",
                ) to
                    listOf(
                        "I opened $d, ready for you to save. Tap Save and look at you, all organised.",
                        "I opened $d and it's ready for you to save. One tap on Save and it's yours.",
                    )
            }
            ToolOutcome.DONE to ToolNames.CREATE_NOTE -> {
                val what = str(a["title"])?.let { "\"$it\"" } ?: "that"
                listOf("Saved $what to your notes.", "Noted! It's in your notes.") to
                    listOf(
                        "Saved $what to your notes. I'll keep it handy for you.",
                        "Noted! I wrote it down so you don't have to remember everything. That's my job.",
                    )
            }
            ToolOutcome.OPENED_FOR_YOU to ToolNames.OPEN_APP -> {
                val app = str(a["app_name"]) ?: "it"
                listOf("Opening $app.", "Here's $app.") to listOf("Opening $app. Have fun.", "$app, coming right up.")
            }
            ToolOutcome.OPENED_FOR_YOU to ToolNames.GET_APP -> {
                val app = str(a["app_name"]) ?: "that app"
                val later = if (str(a["for_tool"]) != null) " Once it's installed, I'll offer to finish what you asked." else ""
                listOf("Here's $app in the Play Store.$later", "I opened the Play Store page for $app.$later") to
                    listOf("Here's $app in the Play Store.$later", "There's $app's Play Store page.$later")
            }
            else -> null
        }

    /** What the tool reports beyond its headline that the persona line would otherwise drop. */
    private fun caveat(
        toolName: String,
        r: ToolResult,
    ): String {
        if (toolName != ToolNames.SET_REMINDER) return ""
        val exact = r.data?.let { MiniJson.parseObject(it)?.get("exact") } as? Boolean
        val late = exact == false || r.message.contains("hour late")
        // Leading space: appended to the success pool line. See [INEXACT_REMINDER_CAVEAT].
        return if (late) " $INEXACT_REMINDER_CAVEAT" else ""
    }

    // ---- confirmation, failure, permission, missing details -----------------------------------

    /**
     * Maya asking for approval before a requiresConfirmation tool runs (the Allow/Deny card).
     * Always a question about the future: nothing here may say the action already happened.
     */
    fun confirmPrompt(
        toolName: String,
        argsJson: String,
        summary: String? = null,
    ): String {
        val a = MiniJson.parseObject(argsJson).orEmpty()
        return when (toolName) {
            ToolNames.SET_ALARM -> {
                val lbl = str(a["label"])?.let { " for $it" } ?: ""
                "Want me to set an alarm for ${clock(int(a["hour"]), int(a["minute"]))}$lbl? Tap Allow and I'll set it."
            }
            ToolNames.SET_REMINDER ->
                "Want me to remind you to ${str(a["text"]) ?: "do that"} ${when2(str(a["at"]))}? Tap Allow."
            ToolNames.START_TIMER -> {
                val lbl = str(a["label"])?.let { " for $it" } ?: ""
                "Want me to start ${TimerText.aTimer(long(a["seconds"]) ?: 0)}$lbl? Tap Allow."
            }
            // Same words, copy locale (CalendarText.copyLocale()) and 24-hour setting as the card summary and the tool's
            // result line; the calendar app shows the end time.
            ToolNames.ADD_CALENDAR_EVENT ->
                CalendarText.prompt(str(a["title"]), calendarWhen(a), str(a["location"]))
            ToolNames.CREATE_NOTE -> {
                val what = str(a["title"])?.let { "\"$it\"" } ?: "that"
                "Want me to save $what as a note? Tap Allow."
            }
            ToolNames.OPEN_APP -> "Want me to open ${str(a["app_name"]) ?: "that app"}? Tap Allow."
            ToolNames.GET_APP -> {
                val app = str(a["app_name"]) ?: "an app"
                if (str(a["for_tool"]) != null) {
                    "I need $app for that. Open its Play Store page? Tap Allow."
                } else {
                    "Want me to open the Play Store page for $app? Tap Allow."
                }
            }
            else -> "Want me to ${summary ?: "go ahead and " + describe(toolName, a)}? Tap Allow."
        }
    }

    /**
     * get_app's resume card: the app is installed now, so Maya offers to finish the original request. Always a fresh
     * question (a new card); nothing has run.
     */
    fun resumePrompt(
        appName: String,
        toolName: String,
        argsJson: String,
        summary: String? = null,
    ): String = "$appName is installed now. " + confirmPrompt(toolName, argsJson, summary)

    /** After Deny: light, no guilt, and clear that nothing changed. */
    fun cancelled(variant: Int = 0) =
        pick(listOf("No problem, I'll leave it as is.", "Okay, nothing changed. Just say if you want it later."), variant)

    /** The model tried a tool but the call was malformed / unknown, so nothing ran. Honest, in voice. */
    fun toolCallFailed(variant: Int = 0) =
        pick(
            listOf(
                "Hmm, that didn't work on my end, so nothing changed. Could you say it another way?",
                "Oops, I fumbled that one and nothing happened. Mind asking me again, a bit more plainly?",
            ),
            variant,
        )

    /** Replaces any draft that claims an action happened without an ok ToolResult behind it. */
    fun notDoneYet(variant: Int = 0) =
        pick(
            listOf(
                "I haven't actually done that yet. Want me to set it up? I'll ask you to tap Allow first.",
                "Nothing's been changed yet. Tell me exactly what you'd like and I'll check with you before I do it.",
            ),
            variant,
        )

    /** The approval card timed out (2 minutes): it counts as a no, nothing ran, and Maya offers to ask again. */
    fun approvalExpired(summary: String?) =
        "I didn't hear back in time, so I didn't ${summary ?: "do that"}. Want me to ask again? Just say yes."

    fun failure(
        toolName: String,
        message: String?,
        variant: Int = 0,
    ): String {
        val what =
            when (toolName) {
                ToolNames.SET_REMINDER -> "set that reminder"
                ToolNames.SET_ALARM -> "set that alarm"
                ToolNames.START_TIMER -> "start that timer"
                ToolNames.ADD_CALENDAR_EVENT -> "open your calendar with that event filled in"
                ToolNames.CREATE_NOTE -> "save that note"
                ToolNames.OPEN_APP -> "open that app"
                ToolNames.GET_APP -> "open the Play Store"
                else -> "do that"
            }
        val why = message?.takeIf { it.isNotBlank() && it.length < 140 }?.let { " (${it.trimEnd('.')})" } ?: ""
        return pick(
            listOf(
                "Hmm, I couldn't $what$why. Want to try again?",
                "That didn't work, I wasn't able to $what$why. Sorry! Shall we try once more?",
            ),
            variant,
        )
    }

    fun permissionPrompt(permission: String): String {
        if (permission == CompanionPermission.NOTIFICATION_SETTINGS) return NOTIFICATIONS_OFF_PROMPT
        if (permission == CompanionPermission.CHANNEL_NOTIFICATION_SETTINGS) return REMINDERS_CHANNEL_OFF
        val reason =
            when {
                permission.endsWith("POST_NOTIFICATIONS") -> "send you notifications, so I can actually remind you"
                permission.endsWith(
                    "SCHEDULE_EXACT_ALARM",
                ) ||
                    permission.endsWith("USE_EXACT_ALARM") -> "schedule exact alarms, so your reminder fires on time"
                permission.contains("CALENDAR") -> "access your calendar, so I can fill in that event"
                permission.endsWith("SET_ALARM") -> "set alarms and timers"
                else -> "use a permission (${permission.substringAfterLast('.')})"
            }
        return "I need your okay to $reason. Tap Allow on the next screen and I'll finish up."
    }

    fun permissionDenied() = "No worries, I won't do it without permission. You can change that in Settings anytime."

    fun askFor(
        toolName: String,
        missing: String,
    ): String =
        when (toolName to missing) {
            ToolNames.SET_REMINDER to "time" -> "Sure! When should I remind you?"
            ToolNames.SET_REMINDER to "text" -> "Happy to. What should I remind you about?"
            ToolNames.SET_ALARM to "time" -> "What time should I set the alarm for?"
            ToolNames.START_TIMER to "duration" -> "How long should the timer run?"
            ToolNames.ADD_CALENDAR_EVENT to "start" -> "When is it? Give me a day and time."
            ToolNames.ADD_CALENDAR_EVENT to "title" -> "What should I call the event?"
            ToolNames.CREATE_NOTE to "body" -> "What should the note say?"
            ToolNames.CANCEL_REMINDER to "text" -> "Sure. Which reminder should I cancel?"
            ToolNames.DELETE_NOTE to "text" -> "Sure. Which note should I delete?"
            else -> "Tell me a bit more and I'll sort it out."
        }

    /**
     * [askFor] when no chat model can understand a follow-up (K19: the model isn't ready, can't run here, or a build
     * without one): the same question, plus asking for the whole command in one message, with an example the offline
     * parser understands.
     */
    fun askForWhole(
        toolName: String,
        missing: String,
    ): String {
        val example = WHOLE_COMMAND_EXAMPLES[toolName]
        val how = example?.let { " Please send it all in one message, like \"$it\"." } ?: " Please send it all in one message."
        return askFor(toolName, missing) + how
    }

    /** The one-message examples [askForWhole] suggests, by tool (each must parse as a complete command; tested). */
    fun wholeCommandExamples(): Map<String, String> = WHOLE_COMMAND_EXAMPLES

    private val WHOLE_COMMAND_EXAMPLES =
        mapOf(
            ToolNames.SET_REMINDER to "remind me at 5 pm to call mum",
            ToolNames.SET_ALARM to "set an alarm for 7 am",
            ToolNames.START_TIMER to "set a timer for 10 minutes",
            ToolNames.ADD_CALENDAR_EVENT to "add dentist to my calendar tomorrow at 3 pm",
            ToolNames.CREATE_NOTE to "take a note: buy milk",
            ToolNames.CANCEL_REMINDER to "cancel the dentist reminder",
            ToolNames.DELETE_NOTE to "delete the groceries note",
        )

    // ---- formatting helpers ---------------------------------------------------------------------

    private fun describe(
        toolName: String,
        a: Map<String, Any?>,
    ) = when (toolName) {
        ToolNames.SET_REMINDER -> "set a reminder to ${str(a["text"])} ${when2(str(a["at"]))}"
        ToolNames.SET_ALARM -> "set an alarm for ${clock(int(a["hour"]), int(a["minute"]))}"
        ToolNames.START_TIMER -> "start ${TimerText.aTimer(long(a["seconds"]) ?: 0)}"
        ToolNames.CREATE_NOTE -> "save a note"
        ToolNames.OPEN_APP -> "open ${str(a["app_name"])}"
        ToolNames.GET_APP -> "open the Play Store page for ${str(a["app_name"])}"
        else -> "run ${toolName.replace('_', ' ')}"
    }

    private fun pick(
        pool: List<String>,
        variant: Int,
    ) = pool[Math.floorMod(variant, pool.size)]

    private fun str(v: Any?) = (v as? String)?.trim()?.takeIf { it.isNotEmpty() }

    private fun int(v: Any?) = (v as? Number)?.toInt()

    private fun long(v: Any?) = (v as? Number)?.toLong()

    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun clock(
        h: Int?,
        m: Int?,
    ): String =
        if (h == null) {
            "that time"
        } else {
            java.time.LocalTime
                .of(h.coerceIn(0, 23), (m ?: 0).coerceIn(0, 59))
                .format(timeFmt)
        }

    /** A tool time (local, offset, `Z`, `T` or space: [IsoTime.parse], the parser the tools use) as wall-clock time in [zone]. */
    private fun localTime(iso: String?): LocalDateTime? = iso?.let { IsoTime.parseLocal(it, zone) }

    /** add_calendar_event's start in [CalendarText.describeWhen] words ("3:00 PM tomorrow"), or null. */
    private fun calendarWhen(a: Map<String, Any?>): String? = localTime(str(a["start"]))?.let { CalendarText.describeWhen(it, today()) }

    /** `your calendar with "Dentist" filled in for 3:00 PM tomorrow at Main St` ([CalendarText.details]). */
    private fun calendarDetails(a: Map<String, Any?>): String = CalendarText.details(str(a["title"]), calendarWhen(a), str(a["location"]))

    /** "at 5:00 PM today", "at 9:00 AM tomorrow", "at 3:00 PM on Fri, Oct 30". */
    fun when2(iso: String?): String {
        val dt = localTime(iso) ?: return "at the time you asked"
        val t = dt.toLocalTime().format(timeFmt)
        val d = dt.toLocalDate()
        return when (d) {
            today() -> "at $t today"
            today().plusDays(1) -> "at $t tomorrow"
            else -> "at $t on " + d.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
        }
    }

    /** A timer length as a noun ("10 minutes"); before "timer" use [TimerText.aTimer] ("a 10-minute timer"). */
    fun duration(secs: Long): String = TimerText.length(secs)
}
