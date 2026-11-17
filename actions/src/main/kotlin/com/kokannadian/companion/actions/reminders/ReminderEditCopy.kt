package com.kokannadian.companion.actions.reminders

import android.content.res.Resources
import com.kokannadian.companion.actions.R

/**
 * Copy for the reminder edit dialog in Reminders & Notes (everything but the interval stepper, which is
 * [RepeatIntervalCopy]). English and French (values-fr, pending native review), read from resources like
 * [AiWrittenCopy]. Frequencies and days are keyed by their tool wire names ("weekly", "MON").
 */
object ReminderEditCopy {
    /** Frequency radio rows, in the order the dialog shows them: wire name → label. */
    private val FREQS: List<Pair<String, Int>> =
        listOf(
            "none" to R.string.actions_edit_freq_none,
            "daily" to R.string.actions_edit_freq_daily,
            "weekdays" to R.string.actions_edit_freq_weekdays,
            "weekly" to R.string.actions_edit_freq_weekly,
            "monthly" to R.string.actions_edit_freq_monthly,
        )

    /** Weekly day chips: wire name → (short chip label, full name for TalkBack). Monday first, like the tool. */
    private val DAYS: List<Triple<String, Int, Int>> =
        listOf(
            Triple("MON", R.string.actions_edit_day_mon, R.string.actions_edit_day_mon_full),
            Triple("TUE", R.string.actions_edit_day_tue, R.string.actions_edit_day_tue_full),
            Triple("WED", R.string.actions_edit_day_wed, R.string.actions_edit_day_wed_full),
            Triple("THU", R.string.actions_edit_day_thu, R.string.actions_edit_day_thu_full),
            Triple("FRI", R.string.actions_edit_day_fri, R.string.actions_edit_day_fri_full),
            Triple("SAT", R.string.actions_edit_day_sat, R.string.actions_edit_day_sat_full),
            Triple("SUN", R.string.actions_edit_day_sun, R.string.actions_edit_day_sun_full),
        )

    /** Frequency wire names in dialog order: none, daily, weekdays, weekly, monthly. */
    val freqWires: List<String> = FREQS.map { it.first }

    /** Day wire names in chip order: MON … SUN. */
    val dayWires: List<String> = DAYS.map { it.first }

    /** "Edit reminder". */
    fun title(res: Resources): String = res.getString(R.string.actions_edit_title)

    /** The text field's label: "Remind me to". */
    fun textLabel(res: Resources): String = res.getString(R.string.actions_edit_text_label)

    /** The next-time field's label: "Next time (YYYY-MM-DD HH:MM)". */
    fun timeLabel(res: Resources): String = res.getString(R.string.actions_edit_time_label)

    /** The frequency group's heading: "Repeat". */
    fun repeatHeading(res: Resources): String = res.getString(R.string.actions_edit_repeat_heading)

    /** A frequency row's label ("Every week"); null for an unknown wire name. */
    fun freqLabel(
        res: Resources,
        wire: String,
    ): String? = FREQS.firstOrNull { it.first == wire }?.let { res.getString(it.second) }

    /** The day chips' heading: "On these days". */
    fun daysHeading(res: Resources): String = res.getString(R.string.actions_edit_days_heading)

    /** A day chip's visible label ("Mon"); null for an unknown wire name. */
    fun dayShort(
        res: Resources,
        wire: String,
    ): String? = DAYS.firstOrNull { it.first == wire }?.let { res.getString(it.second) }

    /** What TalkBack says for a day chip ("Monday"); null for an unknown wire name. */
    fun dayFull(
        res: Resources,
        wire: String,
    ): String? = DAYS.firstOrNull { it.first == wire }?.let { res.getString(it.third) }

    /** Under the chips: "Leave days empty to use the weekday of the next time." */
    fun daysHint(res: Resources): String = res.getString(R.string.actions_edit_days_hint)

    /** A chip's or row's state for TalkBack: "Selected" / "Not selected". */
    fun selectedState(
        res: Resources,
        selected: Boolean,
    ): String = res.getString(if (selected) R.string.actions_edit_state_selected else R.string.actions_edit_state_not_selected)

    /** The end-date field's label: "Ends on (YYYY-MM-DD, optional)". */
    fun untilLabel(res: Resources): String = res.getString(R.string.actions_edit_until_label)

    /** The count field's label: "Number of times (optional)". */
    fun countLabel(res: Resources): String = res.getString(R.string.actions_edit_count_label)

    /** "Save". */
    fun save(res: Resources): String = res.getString(R.string.actions_edit_save)

    /** "Cancel". */
    fun cancel(res: Resources): String = res.getString(R.string.actions_edit_cancel)
}
