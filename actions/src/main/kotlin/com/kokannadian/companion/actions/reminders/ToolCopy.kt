package com.kokannadian.companion.actions.reminders

import android.content.res.Resources
import com.kokannadian.companion.actions.R
import com.kokannadian.companion.core.tools.ApprovalRequest
import com.kokannadian.companion.core.tools.DisplayText
import com.kokannadian.companion.core.tools.ToolResult
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Typed, user-facing text of the reminder and note tools (cancel_reminder, edit_reminder, delete_note, list_reminders'
 * repeat rules, list_* load errors), next to the English text the model gets. A tool puts one of these in
 * [ToolResult.display] / [ToolResult.itemDisplay] / [ApprovalRequest.display]; [ToolCopy] writes it in the device
 * language (values / values-fr, `actions_tool_*`).
 *
 * The model never sees these: [ToolResult.message], [ToolResult.data] and [ApprovalRequest.summary] stay the tools'
 * English, byte for byte (ModelFacingTextGoldenTest). In English, [ToolCopy.render] writes exactly that English text
 * (ToolCopyTest's parity checks).
 */
sealed interface ToolText : DisplayText {
    /**
     * A reminder as the tools describe it (`"call mom" at 6:00 PM today`, `"pills" every day, next at 8:00 AM tomorrow`,
     * `, snoozed until …`), fixed at the moment of the call: [nowMillis] and [zoneId] decide "today" / "tomorrow".
     */
    data class Reminder(
        val text: String,
        val atMillis: Long,
        val rule: Rule?,
        val snoozeAtMillis: Long?,
        val nowMillis: Long,
        val zoneId: String,
    ) : ToolText

    /** A repeat rule (`every 2 weeks on Mon, Fri until Jun 1, 2027, 5 times in all`); [anchor] as for [ReminderTime.repeatLabel]. */
    data class Rule(
        val repeat: Repeat,
        val anchor: LocalDateTime?,
    ) : ToolText

    /** A line with no arguments. */
    data class Line(
        val line: Fixed,
    ) : ToolText

    enum class Fixed(
        internal val id: Int,
    ) {
        REMINDER_NOT_FOUND(R.string.actions_tool_reminder_not_found),
        REMINDER_NOT_FOUND_EDIT(R.string.actions_tool_reminder_not_found_edit),
        READ_REMINDERS_FAILED(R.string.actions_tool_read_reminders_failed),
        CANCEL_FAILED(R.string.actions_tool_cancel_failed),
        SKIP_FAILED(R.string.actions_tool_skip_failed),
        CHANGE_FAILED(R.string.actions_tool_change_failed),
        GENERIC_FAILED(R.string.actions_tool_generic_failed),
        WHICH_REMINDER_CANCEL(R.string.actions_tool_which_reminder_cancel),
        SKIP_OR_ALL(R.string.actions_tool_skip_or_all),
        BAD_TIME(R.string.actions_tool_bad_time),
        WHICH_REMINDER_CHANGE(R.string.actions_tool_which_reminder_change),
        WHAT_TO_CHANGE(R.string.actions_tool_what_to_change),
        TIME_OR_MINUTES(R.string.actions_tool_time_or_minutes),
        MINUTES_RANGE(R.string.actions_tool_minutes_range),
        MAX_YEAR(R.string.actions_tool_max_year),
        TIME_PASSED(R.string.actions_tool_time_passed),
        NOTE_NOT_FOUND(R.string.actions_tool_note_not_found),
        DELETE_NOTE_FAILED(R.string.actions_tool_delete_note_failed),
        WHICH_NOTE(R.string.actions_tool_which_note),
        READ_NOTES_FAILED(R.string.actions_tool_read_notes_failed),
        CANCEL_GENERIC_SUMMARY(R.string.actions_tool_summary_cancel_generic),
        CHANGE_GENERIC_SUMMARY(R.string.actions_tool_summary_change_generic),
        DELETE_NOTE_GENERIC_SUMMARY(R.string.actions_tool_summary_delete_note_generic),

        // ---- when the phone says no (feature/action-failure-paths; docs/TOOL-DENIALS.md) ----
        NOTIFICATIONS_PERMISSION(R.string.actions_tool_notifications_permission),
        NOTIFICATIONS_OFF(R.string.actions_tool_notifications_off),
        REMINDERS_CHANNEL_OFF(R.string.actions_tool_reminders_channel_off),
        REMINDERS_CHANNEL_STILL_OFF(R.string.actions_tool_reminders_channel_still_off),
        EXACT_ALARMS_ASK(R.string.actions_tool_exact_alarms_ask),
        SCHEDULE_FAILED(R.string.actions_tool_schedule_failed),
        NO_ALARM_APP(R.string.actions_tool_no_alarm_app),
        ALARM_NOT_ACCEPTED(R.string.actions_tool_alarm_not_accepted),
        NO_TIMER_APP(R.string.actions_tool_no_timer_app),
        TIMER_NOT_ACCEPTED(R.string.actions_tool_timer_not_accepted),
        NO_CALENDAR_APP(R.string.actions_tool_no_calendar_app),
        CALENDAR_DIDNT_OPEN(R.string.actions_tool_calendar_didnt_open),
        STORE_UNAVAILABLE(R.string.actions_tool_store_unavailable),
        SAVE_NOTE_FAILED(R.string.actions_tool_save_note_failed),
    }

    /**
     * open_app couldn't open [label] (the app's name as the tool says it): [NOT_INSTALLED] "Spotify isn't installed.",
     * [CANT_OPEN] no launch intent / no activity, [DIDNT_OPEN] the launch threw.
     */
    data class AppFailure(
        val kind: Kind,
        val label: String,
    ) : ToolText {
        enum class Kind { NOT_INSTALLED, CANT_OPEN, DIDNT_OPEN }
    }

    /**
     * set_reminder's success line: `Reminder set: "call mom" at 6:00 PM today[, every day].` plus, when the alarm is
     * inexact, the delay note naming [inexactAppName] (the launcher label). [rule] is null for a one-time reminder.
     */
    data class ReminderSet(
        val text: String,
        val atMillis: Long,
        val rule: Rule?,
        val nowMillis: Long,
        val zoneId: String,
        val inexactAppName: String?,
    ) : ToolText

    /** open_app matched several apps: "I found a few: A, B. Which one?" ([labels] as the tool lists them). */
    data class AppsMatch(
        val labels: List<String>,
    ) : ToolText

    // ---- results ----

    data class Cancelled(
        val reminder: Reminder,
    ) : ToolText

    data class SkippedLast(
        val reminder: Reminder,
    ) : ToolText

    data class SkippedNext(
        val next: Reminder,
    ) : ToolText

    data class Changed(
        val reminder: Reminder,
    ) : ToolText

    data class AlreadyIs(
        val reminder: Reminder,
    ) : ToolText

    data class RemindersMatch(
        val candidates: List<Reminder>,
    ) : ToolText

    /** [label] is the note's card label, already one line and shortened (quoteForCard without the quotes). */
    data class NoteDeleted(
        val label: String,
    ) : ToolText

    data class NotesMatch(
        val labels: List<String>,
    ) : ToolText

    // ---- approval-card summaries (they complete "Quick check: …?") ----

    data class SkipNextSummary(
        val reminder: Reminder,
    ) : ToolText

    data class CancelRepeatingSummary(
        val reminder: Reminder,
    ) : ToolText

    data class CancelSummary(
        val reminder: Reminder,
    ) : ToolText

    /** No match yet, only the words the call gave (one line, shortened). */
    data class CancelTextSummary(
        val text: String,
    ) : ToolText

    data class ChangeSummary(
        val old: Reminder,
        val new: Reminder,
    ) : ToolText

    data class DeleteNoteSummary(
        val label: String,
    ) : ToolText

    /**
     * set_alarm's card (feature/alarm-no-ampm): the time with its day, `set an alarm for 7:00 AM tomorrow`, so a wrong
     * am/pm guess is easy to catch. The day is when the phone's clock app will ring: [hour]:[minute] today if that is
     * still ahead of [nowMillis] in [zoneId], else tomorrow. [label] is already one line and shortened (no quotes).
     * Card only: the model keeps set_alarm's own summary, `set an alarm for 7:00 AM`.
     */
    data class AlarmSummary(
        val hour: Int,
        val minute: Int,
        val label: String?,
        val nowMillis: Long,
        val zoneId: String,
    ) : ToolText
}

/** Writes [ToolText] in the device language. English output equals the tools' own English text for the same call. */
object ToolCopy {
    private fun locale(res: Resources): Locale = res.configuration.locales[0] ?: Locale.US

    /** The text to show for a tool result: its [ToolResult.display] in the device language, else the tool's [ToolResult.message]. */
    fun result(
        res: Resources,
        r: ToolResult,
    ): String = r.display?.let { render(res, it) } ?: r.message

    /** What the approval card asks about: [ApprovalRequest.display] in the device language, else [ApprovalRequest.summary]. */
    fun summary(
        res: Resources,
        request: ApprovalRequest,
    ): String = request.display?.let { render(res, it) } ?: request.summary

    /** Screen text of the Reminders channel-off or still-off permission card, in the device language. */
    fun remindersChannelPrompt(
        res: Resources,
        stillOff: Boolean,
    ): String =
        res.getString(
            if (stillOff) R.string.actions_tool_reminders_channel_still_off else R.string.actions_tool_reminders_channel_off,
        )

    /** [d] in the device language; null for a [DisplayText] this module doesn't define (show the English text). */
    fun render(
        res: Resources,
        d: DisplayText,
    ): String? =
        when (d) {
            is ToolText -> text(res, d)
            else -> null
        }

    private fun text(
        res: Resources,
        t: ToolText,
    ): String =
        when (t) {
            is ToolText.Reminder -> reminder(res, t)
            is ToolText.Rule -> rule(res, t.repeat, t.anchor)
            is ToolText.Line -> res.getString(t.line.id)
            is ToolText.Cancelled -> res.getString(R.string.actions_tool_cancelled, reminder(res, t.reminder))
            is ToolText.SkippedLast -> res.getString(R.string.actions_tool_skipped_last, reminder(res, t.reminder))
            is ToolText.SkippedNext -> res.getString(R.string.actions_tool_skipped_next, reminder(res, t.next))
            is ToolText.Changed -> res.getString(R.string.actions_tool_changed, reminder(res, t.reminder))
            is ToolText.AlreadyIs -> res.getString(R.string.actions_tool_already_is, reminder(res, t.reminder))
            is ToolText.RemindersMatch ->
                res.getString(
                    R.string.actions_tool_reminders_match,
                    t.candidates.joinToString(res.getString(R.string.actions_tool_item_separator)) { reminder(res, it) },
                )
            is ToolText.NoteDeleted -> res.getString(R.string.actions_tool_note_deleted, quote(res, t.label))
            is ToolText.NotesMatch ->
                res.getString(
                    R.string.actions_tool_notes_match,
                    t.labels.joinToString(res.getString(R.string.actions_tool_item_separator)) { quote(res, it) },
                )
            is ToolText.SkipNextSummary -> res.getString(R.string.actions_tool_summary_skip_next, reminder(res, t.reminder))
            is ToolText.CancelRepeatingSummary -> res.getString(R.string.actions_tool_summary_cancel_repeating, reminder(res, t.reminder))
            is ToolText.CancelSummary -> res.getString(R.string.actions_tool_summary_cancel, reminder(res, t.reminder))
            is ToolText.CancelTextSummary -> res.getString(R.string.actions_tool_summary_cancel, quote(res, t.text))
            is ToolText.ChangeSummary ->
                res.getString(R.string.actions_tool_summary_change, reminder(res, t.old), reminder(res, t.new))
            is ToolText.DeleteNoteSummary -> res.getString(R.string.actions_tool_summary_delete_note, quote(res, t.label))
            is ToolText.AlarmSummary -> alarm(res, t)
            is ToolText.AppFailure ->
                res.getString(
                    when (t.kind) {
                        ToolText.AppFailure.Kind.NOT_INSTALLED -> R.string.actions_tool_app_not_installed
                        ToolText.AppFailure.Kind.CANT_OPEN -> R.string.actions_tool_app_cant_open
                        ToolText.AppFailure.Kind.DIDNT_OPEN -> R.string.actions_tool_app_didnt_open
                    },
                    t.label,
                )
            // The tool joins the labels with ", " in every language (they're app names, not prose).
            is ToolText.AppsMatch -> res.getString(R.string.actions_tool_apps_match, t.labels.joinToString())
            is ToolText.ReminderSet -> reminderSet(res, t)
        }

    private fun reminderSet(
        res: Resources,
        s: ToolText.ReminderSet,
    ): String {
        val zone = runCatching { ZoneId.of(s.zoneId) }.getOrDefault(ZoneId.systemDefault())
        val at = whenText(res, Instant.ofEpochMilli(s.atMillis), Instant.ofEpochMilli(s.nowMillis), zone)
        val rule = s.rule?.let { rule(res, it.repeat, it.anchor) }?.takeIf { it.isNotEmpty() }
        val base =
            if (rule == null) {
                res.getString(R.string.actions_tool_reminder_set, s.text, at)
            } else {
                res.getString(R.string.actions_tool_reminder_set_repeating, s.text, at, rule)
            }
        return s.inexactAppName?.let { base + " " + res.getString(R.string.actions_tool_reminder_set_inexact, it) } ?: base
    }

    private fun alarm(
        res: Resources,
        a: ToolText.AlarmSummary,
    ): String {
        val zone = runCatching { ZoneId.of(a.zoneId) }.getOrDefault(ZoneId.systemDefault())
        val now = Instant.ofEpochMilli(a.nowMillis)
        val today = now.atZone(zone)
        val todayAt = today.toLocalDate().atTime(a.hour, a.minute).atZone(zone)
        val at =
            if (todayAt.toInstant().isAfter(now)) {
                todayAt
            } else {
                today
                    .toLocalDate()
                    .plusDays(1)
                    .atTime(a.hour, a.minute)
                    .atZone(zone)
            }
        val time = whenText(res, at.toInstant(), now, zone)
        return a.label?.let { res.getString(R.string.actions_tool_summary_alarm_label, time, quote(res, it)) }
            ?: res.getString(R.string.actions_tool_summary_alarm, time)
    }

    private fun quote(
        res: Resources,
        s: String,
    ): String = res.getString(R.string.actions_tool_quote, s)

    private fun reminder(
        res: Resources,
        r: ToolText.Reminder,
    ): String {
        val zone = runCatching { ZoneId.of(r.zoneId) }.getOrDefault(ZoneId.systemDefault())
        val now = Instant.ofEpochMilli(r.nowMillis)
        val at = whenText(res, Instant.ofEpochMilli(r.atMillis), now, zone)
        val base =
            if (r.rule == null) {
                res.getString(R.string.actions_tool_reminder_one, r.text, at)
            } else {
                res.getString(R.string.actions_tool_reminder_repeating, r.text, rule(res, r.rule.repeat, r.rule.anchor), at)
            }
        val snooze = r.snoozeAtMillis ?: return base
        return res.getString(R.string.actions_tool_reminder_snoozed, base, whenText(res, Instant.ofEpochMilli(snooze), now, zone))
    }

    /** As [ReminderTime.describe]: "6:00 PM today", "6:00 PM tomorrow", "6:00 PM on Sun, Nov 1[, 2027]". */
    internal fun whenText(
        res: Resources,
        at: Instant,
        now: Instant,
        zone: ZoneId,
    ): String {
        val loc = locale(res)
        val z = at.atZone(zone)
        val time = DateTimeFormatter.ofPattern(res.getString(R.string.actions_tool_time_pattern), loc).format(z)
        val today = now.atZone(zone).toLocalDate()
        val day: LocalDate = z.toLocalDate()
        return when (day) {
            today -> res.getString(R.string.actions_tool_when_today, time)
            today.plusDays(1) -> res.getString(R.string.actions_tool_when_tomorrow, time)
            else -> {
                val pattern =
                    res.getString(
                        if (day.year ==
                            today.year
                        ) {
                            R.string.actions_tool_date_pattern
                        } else {
                            R.string.actions_tool_date_year_pattern
                        },
                    )
                res.getString(R.string.actions_tool_when_date, time, DateTimeFormatter.ofPattern(pattern, loc).format(z))
            }
        }
    }

    private val DAY_NAMES =
        mapOf(
            DayOfWeek.MONDAY to R.string.actions_edit_day_mon,
            DayOfWeek.TUESDAY to R.string.actions_edit_day_tue,
            DayOfWeek.WEDNESDAY to R.string.actions_edit_day_wed,
            DayOfWeek.THURSDAY to R.string.actions_edit_day_thu,
            DayOfWeek.FRIDAY to R.string.actions_edit_day_fri,
            DayOfWeek.SATURDAY to R.string.actions_edit_day_sat,
            DayOfWeek.SUNDAY to R.string.actions_edit_day_sun,
        )

    /** As [ReminderTime.repeatLabel]; "" for a one-time rule. */
    internal fun rule(
        res: Resources,
        repeat: Repeat,
        anchor: LocalDateTime?,
    ): String {
        val f = repeat.freq ?: return ""
        val n = repeat.interval
        val base =
            when (f) {
                Freq.DAILY -> every(res, n, R.string.actions_tool_rule_day, R.plurals.actions_tool_rule_days)
                Freq.WEEKDAYS -> res.getString(R.string.actions_tool_rule_weekdays)
                Freq.WEEKLY -> {
                    val every = every(res, n, R.string.actions_tool_rule_week, R.plurals.actions_tool_rule_weeks)
                    val days = repeat.days.ifEmpty { anchor?.let { setOf(it.dayOfWeek) } ?: emptySet() }
                    if (days.isEmpty()) {
                        every
                    } else {
                        val names =
                            Repeat.DAY_ORDER
                                .filter { it in days }
                                .joinToString(res.getString(R.string.actions_tool_day_separator)) { res.getString(DAY_NAMES.getValue(it)) }
                        res.getString(R.string.actions_tool_rule_on_days, every, names)
                    }
                }
                Freq.MONTHLY -> {
                    val every = every(res, n, R.string.actions_tool_rule_month, R.plurals.actions_tool_rule_months)
                    val d = anchor?.dayOfMonth
                    when {
                        d == null -> every
                        d > 28 -> res.getString(R.string.actions_tool_rule_on_day_or_last, every, ordinal(res, d))
                        else -> res.getString(R.string.actions_tool_rule_on_day, every, ordinal(res, d))
                    }
                }
            }
        val withUntil =
            repeat.until?.let {
                val date = DateTimeFormatter.ofPattern(res.getString(R.string.actions_tool_until_pattern), locale(res)).format(it)
                res.getString(R.string.actions_tool_rule_until, base, date)
            } ?: base
        return repeat.count?.let { res.getQuantityString(R.plurals.actions_tool_rule_count, it, withUntil, it) } ?: withUntil
    }

    /** Interval 1 keeps the plain word ("every day"); N > 1 is always numeric ("every 2 days"), as ReminderTime does. */
    private fun every(
        res: Resources,
        n: Int,
        single: Int,
        plural: Int,
    ): String = if (n > 1) res.getQuantityString(plural, n, n) else res.getString(single)

    private fun ordinal(
        res: Resources,
        n: Int,
    ): String =
        res.getString(
            when {
                n == 1 -> R.string.actions_tool_ordinal_first
                n % 100 in 11..13 -> R.string.actions_tool_ordinal_th
                n % 10 == 1 -> R.string.actions_tool_ordinal_st
                n % 10 == 2 -> R.string.actions_tool_ordinal_nd
                n % 10 == 3 -> R.string.actions_tool_ordinal_rd
                else -> R.string.actions_tool_ordinal_th
            },
            n,
        )
}
