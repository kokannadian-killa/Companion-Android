package com.kokannadian.companion.actions.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kokannadian.companion.actions.ActionsGraph

/** Fired by AlarmManager; posts the reminder notification. Not exported. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmReminderScheduler.ACTION_FIRE) return
        val id = intent.getStringExtra(AlarmReminderScheduler.EXTRA_ID) ?: return
        // Small file IO + one notify(): fine to run synchronously within the receiver's time budget.
        ActionsGraph.get(context).reminderEngine.onFired(id)
    }
}
