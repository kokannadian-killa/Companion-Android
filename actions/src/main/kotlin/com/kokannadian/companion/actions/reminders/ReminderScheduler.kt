package com.kokannadian.companion.actions.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/** Registers/unregisters the OS wake-up for a reminder. */
interface ReminderScheduler {
    /** @return true if an exact alarm was used, false if it fell back to an inexact one. */
    fun schedule(reminder: Reminder, atMillis: Long = reminder.triggerAtMillis): Boolean
    fun cancel(id: String)
    fun canScheduleExact(): Boolean
}

/**
 * AlarmManager-backed scheduler.
 * - API < 31: exact alarms always allowed.
 * - API 31+: exact only if [AlarmManager.canScheduleExactAlarms] (SCHEDULE_EXACT_ALARM special access);
 *   otherwise [AlarmManager.setAndAllowWhileIdle] (inexact, still fires in Doze, may be minutes late).
 * WorkManager was not used as the fallback: it gives no better timing than an inexact alarm and adds a dependency.
 */
class AlarmReminderScheduler(private val context: Context) : ReminderScheduler {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    override fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    override fun schedule(reminder: Reminder, atMillis: Long): Boolean {
        val pi = pendingIntent(context, reminder.id, PendingIntent.FLAG_UPDATE_CURRENT)!!
        if (canScheduleExact()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
                return true
            } catch (_: SecurityException) {
                // Access revoked between the check and the call; fall through to inexact.
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        return false
    }

    override fun cancel(id: String) {
        pendingIntent(context, id, PendingIntent.FLAG_NO_CREATE)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    companion object {
        internal const val ACTION_FIRE = "com.kokannadian.companion.actions.REMINDER_FIRE"
        internal const val EXTRA_ID = "reminder_id"

        internal fun fireIntent(context: Context, id: String): Intent =
            Intent(context, ReminderReceiver::class.java)
                .setAction(ACTION_FIRE)
                // Unique data URI so each reminder gets its own PendingIntent.
                .setData(Uri.parse("companion-reminder://$id"))
                .putExtra(EXTRA_ID, id)

        internal fun pendingIntent(context: Context, id: String, flags: Int): PendingIntent? =
            PendingIntent.getBroadcast(context, id.hashCode(), fireIntent(context, id), flags or PendingIntent.FLAG_IMMUTABLE)

        /**
         * Intent for the app's UI to send the user to the "Alarms & reminders" special-access screen (API 31+).
         * Null below 31 where no grant is needed.
         */
        fun exactAlarmSettingsIntent(context: Context): Intent? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
            } else null
    }
}
