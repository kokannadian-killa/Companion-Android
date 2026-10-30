package com.kokannadian.companion.actions.reminders

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kokannadian.companion.actions.ActionsGraph

/** The reminder alarm went off: post the notification (small file read + one notify(), fine on the receiver thread). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmReminderScheduler.ACTION_FIRE) return
        val id = intent.getStringExtra(AlarmReminderScheduler.EXTRA_ID) ?: return
        ActionsGraph.get(context).reminderEngine.onFired(id)
    }
}

/** Re-registers reminders after reboot, app update, or when exact-alarm access changes. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            -> ActionsGraph.get(context).reminderEngine.rescheduleAll()
        }
    }
}
