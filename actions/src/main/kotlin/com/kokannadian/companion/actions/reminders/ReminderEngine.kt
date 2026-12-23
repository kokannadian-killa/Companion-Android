package com.kokannadian.companion.actions.reminders

import java.time.Clock
import java.time.Instant

/**
 * Glue between the store, the OS scheduler and the notifier. Used by tools and receivers
 * so the scheduling rules live in one place.
 */
class ReminderEngine(
    val store: ReminderStore,
    val scheduler: ReminderScheduler,
    val notifier: ReminderNotifier,
    val clock: Clock,
) {
    /** Persist then schedule. @return whether the alarm is exact. */
    fun add(reminder: Reminder): Boolean {
        store.upsert(reminder)
        return scheduler.schedule(reminder)
    }

    fun cancel(id: String): Boolean {
        scheduler.cancel(id)
        return store.remove(id)
    }

    /** Called by the alarm. Shows the notification and advances or removes the reminder. */
    fun onFired(id: String) {
        val r = store.get(id) ?: return // cancelled meanwhile
        val now = clock.instant()
        // Stale/early delivery of an alarm that has since been moved later: re-arm instead of notifying.
        if (r.triggerAtMillis > now.toEpochMilli() + EARLY_TOLERANCE_MS) {
            scheduler.schedule(r)
            return
        }
        notifier.show(r)
        val next = ReminderTime.nextOccurrence(Instant.ofEpochMilli(r.triggerAtMillis), r.repeat, now, clock.zone)
        if (next == null) {
            store.remove(id)
        } else {
            val updated = r.copy(triggerAtMillis = next.toEpochMilli())
            store.upsert(updated)
            scheduler.schedule(updated)
        }
    }

    /**
     * After reboot / app update / exact-alarm grant change: re-register every stored reminder.
     * Overdue ones are fired shortly ([OVERDUE_DELAY_MS]) so nothing is silently lost.
     */
    fun rescheduleAll(): Int {
        val now = clock.millis()
        val all = store.all()
        for (r in all) {
            val at = if (r.triggerAtMillis <= now) now + OVERDUE_DELAY_MS else r.triggerAtMillis
            scheduler.schedule(r, at)
        }
        return all.size
    }

    companion object {
        const val EARLY_TOLERANCE_MS = 60_000L
        const val OVERDUE_DELAY_MS = 5_000L
    }
}
