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
        ActionsGraph.get(context).reminderEngine.onFired(id)
    }
}

/** Re-registers reminders after reboot, app update, or when exact-alarm access changes. Not exported. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val g = ActionsGraph.get(context)
        RescheduleBroadcast.handle(intent.action, g.reminderEngine, g.exactAccess)
    }
}

/** Receiver logic without android.content, so it is unit-tested on the JVM. */
internal object RescheduleBroadcast {
    /** @return whether anything was rescheduled. */
    fun handle(
        action: String?,
        engine: ReminderEngine,
        watcher: ExactAccessWatcher,
    ): Boolean =
        when (action) {
            ACTION_BOOT_COMPLETED, ACTION_MY_PACKAGE_REPLACED -> {
                // AlarmManager forgets everything on reboot/update; re-arm (exact if allowed) and record access state.
                watcher.check()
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
}

/** AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED (API 31); literal so minSdk 26 lint stays clean. */
internal const val ACTION_EXACT_ALARM_PERMISSION_CHANGED = "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
