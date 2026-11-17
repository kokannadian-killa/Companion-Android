package com.kokannadian.companion.actions.reminders

import android.content.res.Resources
import com.kokannadian.companion.actions.R

/**
 * Copy for the "every N days / weeks / months" control in the reminder edit dialog (Reminders & Notes). English and
 * French (values-fr, pending native review), read from resources like [AiWrittenCopy]. The number is always >= 1.
 */
object RepeatIntervalCopy {
    enum class Unit(
        internal val label: Int,
        internal val word: Int,
        internal val state: Int,
        internal val fewer: Int,
        internal val more: Int,
    ) {
        DAYS(
            R.string.actions_interval_label_days,
            R.plurals.actions_interval_unit_days,
            R.plurals.actions_interval_state_days,
            R.string.actions_interval_fewer_days,
            R.string.actions_interval_more_days,
        ),
        WEEKS(
            R.string.actions_interval_label_weeks,
            R.plurals.actions_interval_unit_weeks,
            R.plurals.actions_interval_state_weeks,
            R.string.actions_interval_fewer_weeks,
            R.string.actions_interval_more_weeks,
        ),
        MONTHS(
            R.string.actions_interval_label_months,
            R.plurals.actions_interval_unit_months,
            R.plurals.actions_interval_state_months,
            R.string.actions_interval_fewer_months,
            R.string.actions_interval_more_months,
        ),
    }

    /** null = this frequency has no interval (weekdays). */
    fun unitFor(freq: Freq): Unit? =
        when (freq) {
            Freq.DAILY -> Unit.DAYS
            Freq.WEEKLY -> Unit.WEEKS
            Freq.MONTHLY -> Unit.MONTHS
            Freq.WEEKDAYS -> null
        }

    /** The number field's label: "Every". */
    fun label(
        res: Resources,
        unit: Unit,
    ): String = res.getString(unit.label)

    /**
     * The label for the value [n] the field shows: [label], except for 1, where French "Tous les 1 jour" is not
     * idiomatic, so it reads "Intervalle [1] jour" (English stays "Every [1] day").
     */
    fun label(
        res: Resources,
        unit: Unit,
        n: Int,
    ): String = if (n == 1) res.getString(R.string.actions_interval_label_single) else label(res, unit)

    /** The unit after the number: "day" / "days". */
    fun unitWord(
        res: Resources,
        unit: Unit,
        n: Int,
    ): String = res.getQuantityString(unit.word, n)

    /** What a screen reader hears for the value: "Repeat every day", "Repeat every 2 weeks". */
    fun state(
        res: Resources,
        unit: Unit,
        n: Int,
    ): String = res.getQuantityString(unit.state, n, n)

    /** The − button: "Fewer weeks between reminders". */
    fun fewer(
        res: Resources,
        unit: Unit,
    ): String = res.getString(unit.fewer)

    /** The + button: "More weeks between reminders". */
    fun more(
        res: Resources,
        unit: Unit,
    ): String = res.getString(unit.more)

    /** Under the field when the number isn't allowed: "Use a whole number from 1 to 52." */
    fun outOfRange(
        res: Resources,
        max: Int,
    ): String = res.getString(R.string.actions_interval_error, max)
}
