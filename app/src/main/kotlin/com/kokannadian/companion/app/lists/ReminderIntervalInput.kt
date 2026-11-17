package com.kokannadian.companion.app.lists

import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.Repeat

/**
 * The edit dialog's "every N days / weeks / months" control, without Compose: limits, typing, the − / + steps and
 * what happens when the frequency changes. Limits are the tool's ([Repeat.maxInterval]): 1-365 days, 1-52 weeks,
 * 1-12 months. "Doesn't repeat" and "weekdays" have no interval (hidden; sent as 1).
 *
 * Changing the frequency keeps the number and clamps it to the new limit (every 30 days → every 30 weeks; every
 * 20 weeks → every 12 months); a field with no usable number becomes 1. The control is right next to the frequency
 * choices, so the result is visible before Save, and the card shows old → new before anything changes.
 */
object ReminderIntervalInput {
    /** Largest interval for [freq] (wire name), or null when it has none (none, weekdays). */
    fun maxFor(freq: String): Int? = Freq.fromWire(freq)?.let { Repeat.maxInterval(it) }?.takeIf { it > 1 }

    /** The typed value if it's a whole number in 1..[maxFor]; null if not (or the frequency has no interval). */
    fun parse(
        text: String,
        freq: String,
    ): Int? {
        val max = maxFor(freq) ?: return null
        return text.trim().toIntOrNull()?.takeIf { it in 1..max }
    }

    /** What the field keeps from a keystroke: digits only, at most 3. */
    fun sanitize(input: String): String = input.filter { it.isDigit() }.take(3)

    /** One − or + step, clamped to 1..max; an empty or bad field steps from 1. */
    fun step(
        text: String,
        delta: Int,
        freq: String,
    ): String {
        val max = maxFor(freq) ?: return text
        val n = text.trim().toIntOrNull()?.takeIf { it >= 1 } ?: 1
        return (n.coerceAtMost(max) + delta).coerceIn(1, max).toString()
    }

    /** The field after switching to [newFreq]: same number clamped to its limit, "1" if there's no usable number. */
    fun onFrequencyChange(
        text: String,
        newFreq: String,
    ): String {
        val max = maxFor(newFreq) ?: return text
        val n = text.trim().toIntOrNull()?.takeIf { it >= 1 } ?: return "1"
        return n.coerceAtMost(max).toString()
    }
}
