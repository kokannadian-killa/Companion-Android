package com.kokannadian.companion.actions.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * AlarmManager-backed scheduler.
 * - API < 31: exact alarms are always allowed.
 * - API 31+: exact only with SCHEDULE_EXACT_ALARM special access ([AlarmManager.canScheduleExactAlarms]);
 *   otherwise [AlarmManager.setAndAllowWhileIdle] (inexact, still fires in Doze, may be a few minutes late).
 */
class AlarmReminderScheduler(
    context: Context,
) : ReminderScheduler {
    private val app = context.applicationContext
    private val alarmManager = app.getSystemService(AlarmManager::class.java)

    private fun canScheduleExact(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    override fun schedule(
        reminder: Reminder,
        atMillis: Long,
    ): Boolean {
        val pi = pendingIntent(app, reminder.id, PendingIntent.FLAG_UPDATE_CURRENT)!!
        if (canScheduleExact()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
                return true
            } catch (_: SecurityException) {
                // Access revoked between the check and the call: fall through to inexact.
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        return false
    }

    override fun cancel(id: String) {
        pendingIntent(app, id, PendingIntent.FLAG_NO_CREATE)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    companion object {
        internal const val ACTION_FIRE = "com.kokannadian.companion.actions.REMINDER_FIRE"
        internal const val EXTRA_ID = "reminder_id"

        private fun fireIntent(
            context: Context,
            id: String,
        ): Intent =
            Intent(context, ReminderReceiver::class.java)
                .setAction(ACTION_FIRE)
                .setData(Uri.parse("companion-reminder://$id")) // unique per reminder -> its own PendingIntent
                .putExtra(EXTRA_ID, id)

        private fun pendingIntent(
            context: Context,
            id: String,
            flags: Int,
        ): PendingIntent? =
            PendingIntent.getBroadcast(context, id.hashCode(), fireIntent(context, id), flags or PendingIntent.FLAG_IMMUTABLE)
    }
}
