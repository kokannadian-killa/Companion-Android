package com.kokannadian.companion.actions.reminders

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** Registers/unregisters the OS wake-up for a reminder. */
interface ReminderScheduler {
    /** @return true if an exact alarm was used, false if it fell back to an inexact one. */
    fun schedule(
        reminder: Reminder,
        atMillis: Long = reminder.nextFireMillis,
    ): Boolean

    fun cancel(id: String)
}

interface ReminderNotifier {
    /**
     * @param missed it came due a while ago (phone off, alarm held back, or the last showing failed): the notification
     *   says "Missed reminder" and when it was due, once; the series then moves on.
     * @return false if the notification could not be posted (e.g. permission revoked since scheduling).
     */
    fun show(
        reminder: Reminder,
        missed: Boolean = false,
    ): Boolean

    /** Remove the reminder's notification, if it is showing (Snooze / Done taps). */
    fun dismiss(id: String) {}
}

/**
 * Store + scheduler + notifier glue shared by the tools, the receivers and app start-up, so the rules live in one place.
 *
 * Reliability rules (QA review of #21):
 * - Every reminder has two alarms (see [AlarmReminderScheduler]): the primary (exact when allowed) and an inexact
 *   safety net. Whichever fires first notifies; the other is cancelled or, if already in flight, finds the reminder
 *   gone/advanced and only re-arms. A reminder is shown at most once per occurrence.
 * - A notification that can't be shown does **not** delete the reminder: it's kept with `missed=true` and retried on
 *   the next [rescheduleAll] (app start, boot, time/zone change, exact-alarm grant).
 * - [rescheduleAll] is idempotent (same PendingIntents are replaced, never duplicated). Past-due reminders fire
 *   **once**, [OVERDUE_DELAY_MS] after it runs; a repeating one then moves to its next future occurrence (missed
 *   occurrences aren't replayed one by one: one "Missed reminder" notification, then the series continues).
 * - Repeating reminders keep their local wall-clock time across a time-zone change; one-shots keep their instant.
 * - Only the next occurrence (or a pending snooze) is ever armed, so a repeating reminder holds one alarm pair.
 * - Every change (add, [replace], [skipNext], [snooze]) is all or nothing: if the alarm can't be armed the previous
 *   state is restored (store and alarm), so there's never a saved reminder without its alarm or vice versa.
 */
class ReminderEngine(
    val store: ReminderStore,
    val scheduler: ReminderScheduler,
    val notifier: ReminderNotifier,
    val clock: Clock,
    private val log: (String) -> Unit = {},
) {
    /**
     * Persist first (so a reboot can restore it), then schedule. All or nothing: if the alarm can't be registered the
     * reminder is removed again and the exception rethrown, so there's never a saved reminder without an alarm.
     * @return whether the alarm is exact.
     */
    @Synchronized
    fun add(reminder: Reminder): Boolean = replace(store.get(reminder.id), reminder)

    /**
     * Atomically replace [old] (null = none) with [new] (same id): save, then arm (the PendingIntents are replaced in
     * place, so the old alarm is gone the moment the new one is set). If saving or arming fails, [old] is saved and
     * armed again (or, with no [old], the reminder and any half-armed alarm are removed) and the exception rethrown.
     * @return whether the alarm is exact.
     */
    @Synchronized
    fun replace(
        old: Reminder?,
        new: Reminder,
    ): Boolean {
        require(old == null || old.id == new.id) { "replace must keep the id" }
        try {
            store.upsert(new)
            return scheduler.schedule(new)
        } catch (e: RuntimeException) {
            if (old == null) {
                runCatching { scheduler.cancel(new.id) } // a primary may already be armed
                runCatching { store.remove(new.id) }
            } else {
                runCatching { store.upsert(old) }
                runCatching { scheduler.schedule(old) }
                    .onFailure { log("reminder ${old.id}: couldn't re-arm the previous alarm; retried on the next reschedule") }
            }
            throw e
        }
    }

    /**
     * Remove from the store first, then the alarms. If the store write fails nothing changes (the reminder and its
     * alarms stay); if cancelling an alarm fails afterwards, the leftover alarm finds no reminder and cleans itself up in
     * [onFired]. Either way no reminder is left saved without an alarm.
     */
    @Synchronized
    fun cancel(id: String): Boolean {
        val removed = store.remove(id)
        try {
            scheduler.cancel(id) // both the primary and the safety-net alarm
        } catch (e: RuntimeException) {
            log("reminder $id: alarm cancel failed; the stray alarm is dropped when it fires")
        }
        return removed
    }

    /** The occurrence after [r]'s pending one that is later than [after], as an updated reminder; null = series over. */
    fun following(
        r: Reminder,
        after: Instant,
    ): Reminder? {
        if (!r.repeat.isRepeating) return null
        val zone = r.zone(clock.zone)
        val next =
            Recurrence.advance(r.occurrenceDate(zone), r.occurrence, r.repeat, r.anchorIn(zone), zone, after)
                ?: return null
        return r.copy(
            triggerAtMillis = next.at.toEpochMilli(),
            occurrence = next.index,
            anchor = r.anchorIn(zone),
            zoneId = zone.id,
        )
    }

    /** Result of [skipNext]. */
    sealed interface SkipResult {
        /** The series continues at [next]. */
        data class Skipped(
            val skipped: Reminder,
            val next: Reminder,
        ) : SkipResult

        /** Nothing came after the skipped one (one-time, or the last of its until / count): it was cancelled. */
        data class Ended(
            val skipped: Reminder,
        ) : SkipResult

        data object NotFound : SkipResult
    }

    /**
     * cancel_reminder scope "next": skip the pending occurrence (and any pending snooze), keep the series. A one-time
     * reminder, or the last of a series, is cancelled instead. Atomic like [replace].
     */
    @Synchronized
    fun skipNext(id: String): SkipResult {
        val r = store.get(id) ?: return SkipResult.NotFound
        val after = maxOf(clock.instant(), Instant.ofEpochMilli(r.triggerAtMillis))
        val next = following(r, after)?.copy(snoozeAtMillis = null, missed = false)
        if (next == null) {
            cancel(id)
            return SkipResult.Ended(r)
        }
        replace(r, next)
        return SkipResult.Skipped(r, next)
    }

    /**
     * The notification's Snooze button: show this reminder again in [minutes] minutes, same id. A one-time reminder
     * (already removed when it was shown) is saved again as a one-time reminder at that time; a repeating one keeps its
     * series and gets a one-off [Reminder.snoozeAtMillis]. [text] and [aiWritten] come from the notification, for the
     * one-time case, so a model-written reminder keeps its label after a snooze.
     */
    @Synchronized
    fun snooze(
        id: String,
        text: String,
        minutes: Long = SNOOZE_MINUTES,
        aiWritten: Boolean = false,
    ): Reminder? {
        notifier.dismiss(id)
        val at = clock.millis() + minutes * 60_000L
        val old = store.get(id)
        val new =
            when {
                old == null ->
                    if (text.isBlank()) {
                        return null
                    } else {
                        Reminder(id, text, at, Repeat.NONE, clock.millis(), clock.zone.id, aiWritten = aiWritten)
                    }
                !old.repeat.isRepeating -> old.copy(triggerAtMillis = at, missed = false)
                else -> old.copy(snoozeAtMillis = at)
            }
        replace(old, new)
        return new
    }

    /**
     * The notification's Done button: the user has seen it. Dismisses the notification and drops a pending snooze; a
     * repeating reminder keeps its next occurrence (already armed when this one fired), a one-time one is already gone.
     */
    @Synchronized
    fun done(id: String) {
        notifier.dismiss(id)
        val r = store.get(id) ?: return
        if (r.snoozeAtMillis != null) replace(r, r.copy(snoozeAtMillis = null))
    }

    /**
     * Called by either alarm (primary or safety net): show the notification, then arm the next occurrence (repeating)
     * or remove it. A repeating reminder that is late skips to its first future occurrence and is shown once as missed.
     */
    @Synchronized
    fun onFired(id: String) {
        val r = store.get(id)
        if (r == null) {
            cancelSafely(id) // cancelled, or the other alarm already handled it: drop any leftover alarm
            return
        }
        val now = clock.instant()
        val nowMs = now.toEpochMilli()
        // Early delivery, or the other alarm already handled this occurrence and moved it later: re-arm, don't notify.
        if (r.nextFireMillis > nowMs + EARLY_TOLERANCE_MS) {
            armSafely(r)
            return
        }
        val occurrenceDue = r.triggerAtMillis <= nowMs + EARLY_TOLERANCE_MS
        if (!occurrenceDue) {
            // Only the snooze of a repeating reminder is due: show it, keep the series as it is.
            val shown = showSafely(r, missed = false)
            if (!shown) log("reminder ${r.id}: snoozed notification couldn't be shown")
            val updated = r.copy(snoozeAtMillis = null)
            saveSafely(r.id) { store.upsert(updated) }
            armSafely(updated)
            return
        }
        val late = r.missed || nowMs - r.triggerAtMillis > MISSED_AFTER_MS
        val shown = showSafely(r, missed = late)
        if (!shown) log("reminder ${r.id}: notification couldn't be shown; kept as missed, retried on next reschedule")
        val next = following(r, now)
        when {
            next != null -> {
                val updated = next.copy(missed = !shown, snoozeAtMillis = null)
                saveSafely(r.id) { store.upsert(updated) }
                armSafely(updated) // replaces both alarms; armed even if the save failed, so the series goes on
            }
            shown -> {
                saveSafely(r.id) { store.remove(id) }
                cancelSafely(id) // the other alarm must not fire it again
            }
            else -> {
                saveSafely(r.id) { store.upsert(r.copy(missed = true, snoozeAtMillis = null)) }
                cancelSafely(id) // no retry loop; the next rescheduleAll() tries again
            }
        }
    }

    /**
     * [onFired]'s store write, in a BroadcastReceiver where a throw kills the process: a full or failing disk (an
     * IOException from the file write) must not crash it. The store keeps its previous state (the write is atomic), so
     * at worst the next [rescheduleAll] shows this occurrence once more as missed.
     */
    private inline fun saveSafely(
        id: String,
        write: () -> Unit,
    ) {
        try {
            write()
        } catch (e: Exception) {
            log("reminder $id: couldn't save after it fired (${e.javaClass.simpleName}); kept as before")
        }
    }

    private fun cancelSafely(id: String) {
        try {
            scheduler.cancel(id)
        } catch (e: RuntimeException) {
            log("reminder $id: alarm cancel failed; the stray alarm is dropped when it fires")
        }
    }

    /**
     * [onFired] runs in a BroadcastReceiver, where a throw kills the process: if AlarmManager refuses the re-arm
     * (SecurityException, the per-app alarm limit's IllegalStateException), log it and go on. The store already holds
     * the reminder's next state, so the next [rescheduleAll] (process start, boot, update, time change) arms it.
     */
    private fun armSafely(r: Reminder) {
        try {
            scheduler.schedule(r)
        } catch (e: RuntimeException) {
            log("reminder ${r.id}: couldn't re-arm after it fired (${e.javaClass.simpleName}); retried on the next reschedule")
        }
    }

    private fun showSafely(
        r: Reminder,
        missed: Boolean,
    ): Boolean =
        try {
            notifier.show(r, missed)
        } catch (e: RuntimeException) {
            false
        }

    /**
     * Re-register every stored reminder: process start, reboot, app update, exact-alarm access change, time or time-zone
     * change. Idempotent. Past-due (and missed) reminders fire once, [OVERDUE_DELAY_MS] from now; [onFired] then moves
     * a repeating one to its first future occurrence (no burst of missed ones).
     * @return how many reminders are armed.
     */
    @Synchronized
    fun rescheduleAll(): Int {
        val now = clock.millis()
        val zone = clock.zone
        val all = store.all()
        for (stored in all) {
            // One reminder that can't be re-armed (store write or AlarmManager refusal) must not stop the rest.
            try {
                val r = realignToZone(stored, now, zone)
                if (r != stored) store.upsert(r)
                scheduler.schedule(r, if (r.nextFireMillis <= now) now + OVERDUE_DELAY_MS else r.nextFireMillis)
            } catch (e: Exception) {
                // incl. an IOException from the store write (full disk): it runs in receivers
                log("reminder ${stored.id}: couldn't re-arm; retried on the next reschedule")
            }
        }
        return all.size
    }

    /**
     * A repeating reminder set in another zone moves to the same local time here (daily 8 AM stays 8 AM), and its
     * occurrence is recomputed under the rule. Legacy reminders without a zone adopt the current one.
     */
    private fun realignToZone(
        r: Reminder,
        nowMillis: Long,
        zone: ZoneId,
    ): Reminder {
        if (!r.repeat.isRepeating) return r
        val old = r.zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: return r.copy(zoneId = zone.id)
        if (old.normalized() == zone.normalized() || old.id == zone.id) return r
        val anchor = r.anchorIn(old)
        val date = r.occurrenceDate(old)
        val moved =
            r.copy(
                triggerAtMillis = Recurrence.instantOf(date, anchor.toLocalTime(), zone).toEpochMilli(),
                anchor = anchor,
                zoneId = zone.id,
            )
        val now = Instant.ofEpochMilli(nowMillis)
        // Already past at the new local time (e.g. 8 AM here has gone by): move on to the next one, as before.
        return if (moved.triggerAtMillis > nowMillis) moved else following(moved, now) ?: moved
    }

    companion object {
        const val EARLY_TOLERANCE_MS = 60_000L
        const val OVERDUE_DELAY_MS = 5_000L

        /** Snooze button length. */
        const val SNOOZE_MINUTES = 10L

        /**
         * Later than this and the occurrence is shown as "Missed reminder". Above the ~1 hour an inexact alarm may be
         * late on Android 12+, so a reminder without exact-alarm access isn't called missed for normal batching.
         */
        const val MISSED_AFTER_MS = 90 * 60_000L
    }
}
