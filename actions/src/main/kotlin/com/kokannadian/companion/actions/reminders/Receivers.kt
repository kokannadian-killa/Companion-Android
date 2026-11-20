package com.kokannadian.companion.actions.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kokannadian.companion.actions.ActionsGraph

/** The reminder alarm went off: post the notification (small file read + one notify(), fine on the receiver thread). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != AlarmReminderScheduler.ACTION_FIRE) return
        val id = intent.getStringExtra(AlarmReminderScheduler.EXTRA_ID) ?: return
        // Primary or safety-net alarm: the engine shows each occurrence once and cancels the other alarm. Runs with the
        // app closed, where any throw kills the process: a failure leaves the stored reminder for the next reschedule.
        runCatching { ActionsGraph.get(context).reminderEngine.onFired(id) }
    }
}

/**
 * The reminder notification's Snooze 10 min / Done buttons. Not exported; reached only through the FLAG_IMMUTABLE
 * PendingIntents on our own notification ([AndroidReminderNotifier.actionIntent]). These are the user's own taps, so
 * they need no approval card (docs/actions-spec.md, "Snooze and Done"). Snooze re-arms the same id 10 minutes out
 * (one-off; a repeating series is unchanged); Done dismisses and drops a pending snooze.
 */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val id = intent.getStringExtra(AlarmReminderScheduler.EXTRA_ID) ?: return
        val engine = runCatching { ActionsGraph.get(context).reminderEngine }.getOrNull() ?: return
        ReminderActions.handle(
            intent.action,
            id,
            intent.getStringExtra(AndroidReminderNotifier.EXTRA_TEXT).orEmpty(),
            engine,
            aiWritten = intent.getBooleanExtra(AndroidReminderNotifier.EXTRA_AI_WRITTEN, false),
        )
    }
}

/** Snooze / Done logic without android.content, unit-tested on the JVM. */
internal object ReminderActions {
    /** @return whether the action was handled. A failed re-arm leaves the previous state (engine rollback). */
    fun handle(
        action: String?,
        id: String,
        text: String,
        engine: ReminderEngine,
        aiWritten: Boolean = false,
    ): Boolean =
        when (action) {
            AndroidReminderNotifier.ACTION_SNOOZE -> runCatching { engine.snooze(id, text, aiWritten = aiWritten) }.isSuccess
            AndroidReminderNotifier.ACTION_DONE -> runCatching { engine.done(id) }.isSuccess
            else -> false
        }
}

/**
 * Re-registers reminders after reboot, app update, exact-alarm access change, a manual clock change (TIME_SET) or a
 * time-zone change. Not exported: these are protected system broadcasts, still delivered to it.
 */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        // Boot, update, clock and access changes reach us with the app closed: a throw here would crash in the
        // background. Nothing is lost on a failure; ActionsStartup re-arms everything on the next process start.
        runCatching {
            val g = ActionsGraph.get(context)
            RescheduleBroadcast.handle(intent.action, g.reminderEngine, g.exactAccess, g::ensureStarted)
        }
    }
}

/** Receiver logic without android.content, so it is unit-tested on the JVM. */
internal object RescheduleBroadcast {
    /** @return whether anything was rescheduled. */
    fun handle(
        action: String?,
        engine: ReminderEngine,
        watcher: ExactAccessWatcher,
        ensureStarted: () -> Unit = {
            watcher.check(reschedule = false)
            engine.rescheduleAll()
        },
    ): Boolean =
        when (action) {
            ACTION_BOOT_COMPLETED, ACTION_MY_PACKAGE_REPLACED -> {
                // AlarmManager forgets everything on reboot/update. This is a fresh process, so ActionsStartup is
                // doing the same re-arm; ensureStarted() runs it once per process whichever comes first.
                ensureStarted()
                true
            }
            ACTION_TIME_SET, ACTION_TIMEZONE_CHANGED -> {
                // RTC alarms follow the new clock by themselves, but repeating reminders keep their local time.
                engine.rescheduleAll()
                true
            }
            ACTION_EXACT_ALARM_PERMISSION_CHANGED -> {
                watcher.onAccessChangedBroadcast()
                true
            }
            else -> false
        }

    const val ACTION_BOOT_COMPLETED = "android.intent.action.BOOT_COMPLETED"
    const val ACTION_MY_PACKAGE_REPLACED = "android.intent.action.MY_PACKAGE_REPLACED"
    const val ACTION_TIME_SET = "android.intent.action.TIME_SET"
    const val ACTION_TIMEZONE_CHANGED = "android.intent.action.TIMEZONE_CHANGED"
}

/** AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED (API 31); literal so minSdk 26 lint stays clean. */
internal const val ACTION_EXACT_ALARM_PERMISSION_CHANGED = "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
