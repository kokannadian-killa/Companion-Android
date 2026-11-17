package com.kokannadian.companion.actions.reminders

import android.content.res.Resources
import com.kokannadian.companion.actions.R
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Copy for the Reminders & Notes screen (everything but the edit dialog, which is [ReminderEditCopy] and
 * [RepeatIntervalCopy]): headings, buttons and their TalkBack names, empty states, the Allow / Not now card, the
 * badges, the "when" line and the screen's own messages. English and French (values-fr, pending native review), read
 * from resources like [AiWrittenCopy].
 *
 * Not translated here, on purpose: what the tools write (a tool result line such as "Deleted your note …", the card's
 * request summary, list_reminders' `repeat_label`). Those are the tools' English, shared with the chat; the screen
 * shows them as [Message.Tool] / inside the copy below.
 */
object RemindersScreenCopy {
    /** The screen's own messages (edit validation, Not now). The view model hands these out, never English text. */
    enum class Msg(
        internal val id: Int,
        /** A plural resource: the first arg (an Int) picks the quantity. */
        internal val plural: Boolean = false,
    ) {
        /** "Use a date and time like 2026-10-30 08:00." */
        BAD_TIME(R.string.actions_screen_msg_bad_time),

        /** "Nothing to change." */
        NOTHING_TO_CHANGE(R.string.actions_screen_msg_nothing_to_change),

        /** "I can repeat reminders daily, on weekdays, weekly or monthly." */
        BAD_FREQ(R.string.actions_screen_msg_bad_freq),

        /** "I didn't recognise that day. Use Mon-Sun." */
        BAD_DAY(R.string.actions_screen_msg_bad_day),

        /** "I couldn't understand the end date. Use a date like 2026-12-31." */
        BAD_UNTIL(R.string.actions_screen_msg_bad_until),

        /** "The end date is before the first reminder." */
        UNTIL_BEFORE_FIRST(R.string.actions_screen_msg_until_before_first),

        /** arg: max years. "The end date can be at most 10 years away." */
        UNTIL_TOO_FAR(R.plurals.actions_screen_msg_until_too_far, plural = true),

        /** arg: max count. "The number of times should be a whole number from 1 to 1000." */
        BAD_COUNT(R.string.actions_screen_msg_bad_count),

        /** arg: max. "How often should it repeat? Use a whole number from 1 to 365 days." */
        BAD_INTERVAL_DAYS(R.plurals.actions_screen_msg_bad_interval_days, plural = true),

        /** arg: max. "… from 1 to 52 weeks." */
        BAD_INTERVAL_WEEKS(R.plurals.actions_screen_msg_bad_interval_weeks, plural = true),

        /** arg: max. "… from 1 to 12 months." */
        BAD_INTERVAL_MONTHS(R.plurals.actions_screen_msg_bad_interval_months, plural = true),

        /** After Not now: "Okay, nothing changed." */
        NOTHING_CHANGED(R.string.actions_screen_msg_nothing_changed),
    }

    /** The screen's result / error line: its own copy, or a tool's line shown as the tool wrote it. */
    sealed interface Message {
        data class Copy(
            val msg: Msg,
            val args: List<Any> = emptyList(),
        ) : Message

        /** A tool's line: [display] in the device language ([ToolCopy]) when the tool sent one, else its English [text]. */
        data class Tool(
            val text: String,
            val display: com.kokannadian.companion.core.tools.DisplayText? = null,
        ) : Message
    }

    /** The day part of a reminder's "when" line. */
    enum class Day { TODAY, TOMORROW, OTHER }

    /** A reminder's next time in the device zone, for [whenLabel]. */
    data class When(
        val day: Day,
        val at: LocalDateTime,
    )

    private fun locale(res: Resources): Locale = res.configuration.locales[0] ?: Locale.US

    fun message(
        res: Resources,
        m: Message,
    ): String =
        when (m) {
            is Message.Tool -> m.display?.let { ToolCopy.render(res, it) } ?: m.text
            is Message.Copy ->
                when {
                    m.msg.plural -> res.getQuantityString(m.msg.id, m.args.first() as Int, *m.args.toTypedArray())
                    m.args.isEmpty() -> res.getString(m.msg.id)
                    else -> res.getString(m.msg.id, *m.args.toTypedArray())
                }
        }

    /** "Today, 6:00 PM" / "Tomorrow, 8:00 AM" / "Fri, Oct 30, 9:15 AM"; then ", every day" when [repeat] isn't blank. */
    fun whenLabel(
        res: Resources,
        w: When,
        repeat: String = "",
    ): String {
        val loc = locale(res)
        val time = w.at.format(DateTimeFormatter.ofPattern(res.getString(R.string.actions_screen_time_pattern), loc))
        val day =
            when (w.day) {
                Day.TODAY -> res.getString(R.string.actions_screen_when_today, time)
                Day.TOMORROW -> res.getString(R.string.actions_screen_when_tomorrow, time)
                Day.OTHER ->
                    res.getString(
                        R.string.actions_screen_when_date,
                        w.at.format(DateTimeFormatter.ofPattern(res.getString(R.string.actions_screen_date_pattern), loc)),
                        time,
                    )
            }
        return if (repeat.isBlank()) day else res.getString(R.string.actions_screen_when_repeat, day, repeat)
    }

    /**
     * The repeat rule to show: list_reminders' `repeat_label` as the tool wrote it, or, when an older build sent only a
     * bare frequency name ("daily") or nothing, this screen's own phrase for [freq]. "" for a one-time reminder.
     */
    fun repeatPhrase(
        res: Resources,
        label: String,
        freq: String,
    ): String {
        val bare =
            when (label.ifBlank { freq }) {
                "daily" -> R.string.actions_screen_repeat_daily
                "weekdays" -> R.string.actions_screen_repeat_weekdays
                "weekly" -> R.string.actions_screen_repeat_weekly
                "monthly" -> R.string.actions_screen_repeat_monthly
                else -> null
            }
        return when {
            bare != null -> res.getString(bare)
            label.isBlank() || label == "none" -> ""
            else -> label
        }
    }

    /** Under the reminder: "Repeats every week on Mon, Fri". */
    fun repeats(
        res: Resources,
        phrase: String,
    ): String = res.getString(R.string.actions_screen_repeats, phrase)

    fun title(res: Resources): String = res.getString(R.string.actions_screen_title)

    fun refresh(res: Resources): String = res.getString(R.string.actions_screen_refresh)

    fun done(res: Resources): String = res.getString(R.string.actions_screen_done)

    /** TalkBack name for Refresh / Done (the visible word comes first). */
    fun refreshA11y(res: Resources): String = res.getString(R.string.actions_screen_refresh_a11y)

    fun doneA11y(res: Resources): String = res.getString(R.string.actions_screen_done_a11y)

    fun remindersHeading(res: Resources): String = res.getString(R.string.actions_screen_reminders_heading)

    fun remindersEmpty(res: Resources): String = res.getString(R.string.actions_screen_reminders_empty)

    fun notesHeading(res: Resources): String = res.getString(R.string.actions_screen_notes_heading)

    fun notesEmpty(res: Resources): String = res.getString(R.string.actions_screen_notes_empty)

    /** "Showing the 2,000 most recent notes. 10 older notes aren't shown." [cap] is grouped for the locale. */
    fun moreNotes(
        res: Resources,
        more: Int,
        cap: Int,
    ): String {
        require(more > 0) { "moreNotes is only for overflow" }
        return res.getQuantityString(
            R.plurals.actions_screen_more_notes,
            more,
            NumberFormat.getIntegerInstance(locale(res)).format(cap),
            more,
        )
    }

    /** The card: "Quick check: delete your note "x"?" ([summary] is the tool's request summary). */
    fun quickCheck(
        res: Resources,
        summary: String,
    ): String = res.getString(R.string.actions_screen_card_quick_check, summary)

    /** The expired card: "That request expired after 2 minutes, so I didn't …. Nothing changed." */
    fun expired(
        res: Resources,
        summary: String,
    ): String = res.getString(R.string.actions_screen_card_expired, summary)

    fun allow(res: Resources): String = res.getString(R.string.actions_screen_allow)

    fun notNow(res: Resources): String = res.getString(R.string.actions_screen_not_now)

    fun dismiss(res: Resources): String = res.getString(R.string.actions_screen_dismiss)

    /** Badges (not buttons): "Exact", "Inexact: may be up to about an hour late, …", "Missed: notifications were off". */
    fun exact(res: Resources): String = res.getString(R.string.actions_screen_badge_exact)

    fun inexact(res: Resources): String = res.getString(R.string.actions_screen_badge_inexact)

    fun missed(res: Resources): String = res.getString(R.string.actions_screen_badge_missed)

    fun edit(res: Resources): String = res.getString(R.string.actions_screen_edit)

    fun editA11y(
        res: Resources,
        text: String,
    ): String = res.getString(R.string.actions_screen_edit_a11y, text)

    fun skipNext(res: Resources): String = res.getString(R.string.actions_screen_skip_next)

    fun skipNextA11y(
        res: Resources,
        text: String,
    ): String = res.getString(R.string.actions_screen_skip_next_a11y, text)

    /** One-time reminder: "Cancel". */
    fun cancel(res: Resources): String = res.getString(R.string.actions_screen_cancel)

    fun cancelA11y(
        res: Resources,
        text: String,
    ): String = res.getString(R.string.actions_screen_cancel_a11y, text)

    /** Repeating reminder: "Delete all". */
    fun deleteAll(res: Resources): String = res.getString(R.string.actions_screen_delete_all)

    fun deleteAllA11y(
        res: Resources,
        text: String,
    ): String = res.getString(R.string.actions_screen_delete_all_a11y, text)

    fun deleteNote(res: Resources): String = res.getString(R.string.actions_screen_delete_note)

    fun deleteNoteA11y(
        res: Resources,
        title: String,
    ): String = res.getString(R.string.actions_screen_delete_note_a11y, title)
}
