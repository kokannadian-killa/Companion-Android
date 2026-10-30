package com.kokannadian.companion.actions.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.net.toUri

/**
 * AlarmManager-backed scheduler. Each reminder gets **two** alarms at the same time:
 * - **primary** (`companion-reminder://<id>`): exact ([AlarmManager.setExactAndAllowWhileIdle]) when allowed
 *   (always below API 31; API 31+ only with "Alarms & reminders" / SCHEDULE_EXACT_ALARM), else inexact.
 * - **safety net** (`companion-reminder-backup://<id>`, its own request code): always inexact
 *   ([AlarmManager.setAndAllowWhileIdle]). Revoking exact-alarm access deletes every *exact* alarm and sends no
 *   broadcast; the inexact safety net survives, so a reminder is never left dead until the app happens to run.
 *   It is only armed when the primary is exact (an inexact primary already survives a revoke).
 *
 * Inexact alarms may be delivered up to about an hour late on Android 12+ (more in Doze). Dedupe is the engine's job
 * ([ReminderEngine.onFired]): the first alarm notifies and cancels the other. All PendingIntents are FLAG_IMMUTABLE
 * and replaced in place (FLAG_UPDATE_CURRENT), so re-scheduling never creates duplicates.
 */
class AlarmReminderScheduler(
    context: Context,
) : ReminderScheduler {
    private val app = context.applicationContext
    private val alarmManager = app.getSystemService(AlarmManager::class.java)

    private fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            try {
                alarmManager.canScheduleExactAlarms()
            } catch (_: RuntimeException) {
                false
            }

    /** Throws if AlarmManager refuses (e.g. the per-app alarm limit): [ReminderEngine.add] then rolls the reminder back. */
    override fun schedule(
        reminder: Reminder,
        atMillis: Long,
    ): Boolean {
        val primary = pendingIntent(app, reminder.id, backup = false, PendingIntent.FLAG_UPDATE_CURRENT)!!
        if (canScheduleExact()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, primary)
                val backup = pendingIntent(app, reminder.id, backup = true, PendingIntent.FLAG_UPDATE_CURRENT)!!
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, backup)
                return true
            } catch (_: SecurityException) {
                // Access revoked between the check and the call: fall through to inexact.
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, primary)
        cancelOne(reminder.id, backup = true) // an inexact primary needs no second inexact alarm
        return false
    }

    override fun cancel(id: String) {
        cancelOne(id, backup = false)
        cancelOne(id, backup = true)
    }

    private fun cancelOne(
        id: String,
        backup: Boolean,
    ) {
        pendingIntent(app, id, backup, PendingIntent.FLAG_NO_CREATE)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    companion object {
        internal const val ACTION_FIRE = "com.kokannadian.companion.actions.REMINDER_FIRE"
        internal const val EXTRA_ID = "reminder_id"
        internal const val EXTRA_BACKUP = "reminder_backup"
        internal const val SCHEME = "companion-reminder"
        internal const val BACKUP_SCHEME = "companion-reminder-backup"

        internal fun requestCode(
            id: String,
            backup: Boolean,
        ): Int = if (backup) ("backup:$id").hashCode() else id.hashCode()

        internal fun fireIntent(
            context: Context,
            id: String,
            backup: Boolean,
        ): Intent =
            Intent(context, ReminderReceiver::class.java)
                .setAction(ACTION_FIRE)
                // Unique data per reminder and per alarm kind -> each its own PendingIntent (filterEquals differs).
                .setData("${if (backup) BACKUP_SCHEME else SCHEME}://$id".toUri())
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_BACKUP, backup)

        private fun pendingIntent(
            context: Context,
            id: String,
            backup: Boolean,
            flags: Int,
        ): PendingIntent? =
            PendingIntent.getBroadcast(
                context,
                requestCode(id, backup),
                fireIntent(context, id, backup),
                flags or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
