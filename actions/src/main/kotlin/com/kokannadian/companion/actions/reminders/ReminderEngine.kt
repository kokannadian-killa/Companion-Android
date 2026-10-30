package com.kokannadian.companion.actions.reminders

import java.time.Clock
import java.time.Instant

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

/** Store + scheduler + notifier glue shared by the tool and the receivers, so the rules live in one place. */
class ReminderEngine(
    val store: ReminderStore,
    val scheduler: ReminderScheduler,
    val notifier: ReminderNotifier,
    val clock: Clock,
) {
    /** Persist first (so a reboot can restore it), then schedule. @return whether the alarm is exact. */
    fun add(reminder: Reminder): Boolean {
        store.upsert(reminder)
        return scheduler.schedule(reminder)
    }

    fun cancel(id: String): Boolean {
        scheduler.cancel(id)
        return store.remove(id)
    }

    /** Called by the alarm: show the notification, then advance (repeating) or remove it. */
    fun onFired(id: String) {
        val r = store.get(id) ?: return // cancelled meanwhile
        val now = clock.instant()
        // Early delivery of an alarm that has since moved later: re-arm instead of notifying.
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
     * After reboot / app update / exact-alarm access change: re-register every stored reminder.
     * Ones that came due while the phone was off fire [OVERDUE_DELAY_MS] from now, so nothing is silently lost.
     */
    fun rescheduleAll(): Int {
        val now = clock.millis()
        val all = store.all()
        for (r in all) scheduler.schedule(r, if (r.triggerAtMillis <= now) now + OVERDUE_DELAY_MS else r.triggerAtMillis)
        return all.size
    }

    companion object {
        const val EARLY_TOLERANCE_MS = 60_000L
        const val OVERDUE_DELAY_MS = 5_000L
    }
}
