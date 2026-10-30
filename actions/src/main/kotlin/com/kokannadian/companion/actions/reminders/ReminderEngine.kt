package com.kokannadian.companion.actions.reminders

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** Registers/unregisters the OS wake-up for a reminder. */
interface ReminderScheduler {
    /** @return true if an exact alarm was used, false if it fell back to an inexact one. */
    fun schedule(
        reminder: Reminder,
        atMillis: Long = reminder.triggerAtMillis,
    ): Boolean

    fun cancel(id: String)
}

interface ReminderNotifier {
    /** @return false if the notification could not be posted (e.g. permission revoked since scheduling). */
    fun show(reminder: Reminder): Boolean
}

/**
 * Store + scheduler + notifier glue shared by the tool, the receivers and app start-up, so the rules live in one place.
 *
 * Reliability rules (QA review of #21):
 * - Every reminder has two alarms (see [AlarmReminderScheduler]): the primary (exact when allowed) and an inexact
 *   safety net. Whichever fires first notifies; the other is cancelled or, if already in flight, finds the reminder
 *   gone/advanced and only re-arms. A reminder is shown at most once per occurrence.
 * - A notification that can't be shown does **not** delete the reminder: it's kept with `missed=true` and retried on
 *   the next [rescheduleAll] (app start, boot, time/zone change, exact-alarm grant).
 * - [rescheduleAll] is idempotent (same PendingIntents are replaced, never duplicated). Past-due reminders fire
 *   **once**, [OVERDUE_DELAY_MS] after it runs; a repeating one then moves to its next future occurrence (missed
 *   occurrences aren't replayed one by one).
 * - Repeating reminders keep their local wall-clock time across a time-zone change; one-shots keep their instant.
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
    fun add(reminder: Reminder): Boolean {
        store.upsert(reminder)
        try {
            return scheduler.schedule(reminder)
        } catch (e: RuntimeException) {
            runCatching { scheduler.cancel(reminder.id) } // a primary may already be armed
            runCatching { store.remove(reminder.id) }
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

    /** Called by either alarm (primary or safety net): show the notification, then advance (repeating) or remove it. */
    @Synchronized
    fun onFired(id: String) {
        val r = store.get(id)
        if (r == null) {
            scheduler.cancel(id) // cancelled, or the other alarm already handled it: drop any leftover alarm
            return
        }
        val now = clock.instant()
        // Early delivery, or the other alarm already handled this occurrence and moved it later: re-arm, don't notify.
        if (r.triggerAtMillis > now.toEpochMilli() + EARLY_TOLERANCE_MS) {
            scheduler.schedule(r)
            return
        }
        val shown =
            try {
                notifier.show(r)
            } catch (e: RuntimeException) {
                false
            }
        if (!shown) log("reminder ${r.id}: notification couldn't be shown; kept as missed, retried on next reschedule")
        val next = ReminderTime.nextOccurrence(Instant.ofEpochMilli(r.triggerAtMillis), r.repeat, now, clock.zone)
        when {
            next != null -> {
                val updated = r.copy(triggerAtMillis = next.toEpochMilli(), missed = !shown)
                store.upsert(updated)
                scheduler.schedule(updated) // replaces both alarms
            }
            shown -> {
                store.remove(id)
                scheduler.cancel(id) // the other alarm must not fire it again
            }
            else -> {
                store.upsert(r.copy(missed = true))
                scheduler.cancel(id) // no retry loop; the next rescheduleAll() tries again
            }
        }
    }

    /**
     * Re-register every stored reminder: process start, reboot, app update, exact-alarm access change, time or time-zone
     * change. Idempotent. Past-due (and missed) reminders fire once, [OVERDUE_DELAY_MS] from now.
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
                scheduler.schedule(r, if (r.triggerAtMillis <= now) now + OVERDUE_DELAY_MS else r.triggerAtMillis)
            } catch (e: RuntimeException) {
                log("reminder ${stored.id}: couldn't re-arm; retried on the next reschedule")
            }
        }
        return all.size
    }

    /** A repeating reminder set in another zone moves to the same local time here (daily 8 AM stays 8 AM). */
    private fun realignToZone(
        r: Reminder,
        nowMillis: Long,
        zone: ZoneId,
    ): Reminder {
        if (r.repeat == Repeat.NONE) return r
        val old = r.zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: return r.copy(zoneId = zone.id)
        if (old.normalized() == zone.normalized() || old.id == zone.id) return r
        val local = Instant.ofEpochMilli(r.triggerAtMillis).atZone(old).toLocalDateTime()
        var at = local.atZone(zone).toInstant()
        val now = Instant.ofEpochMilli(nowMillis)
        if (!at.isAfter(now)) at = ReminderTime.nextOccurrence(at, r.repeat, now, zone) ?: at
        return r.copy(triggerAtMillis = at.toEpochMilli(), zoneId = zone.id)
    }

    companion object {
        const val EARLY_TOLERANCE_MS = 60_000L
        const val OVERDUE_DELAY_MS = 5_000L
    }
}
