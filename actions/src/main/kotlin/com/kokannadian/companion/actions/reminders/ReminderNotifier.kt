package com.kokannadian.companion.actions.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kokannadian.companion.actions.R

/** Whether reminder notifications can be shown. */
interface NotificationAccess {
    enum class Status { GRANTED, NEEDS_RUNTIME_PERMISSION, DISABLED_BY_USER }
    fun status(): Status
}

class AndroidNotificationAccess(private val context: Context) : NotificationAccess {
    override fun status(): NotificationAccess.Status = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ->
            NotificationAccess.Status.NEEDS_RUNTIME_PERMISSION
        !NotificationManagerCompat.from(context).areNotificationsEnabled() -> NotificationAccess.Status.DISABLED_BY_USER
        else -> NotificationAccess.Status.GRANTED
    }
}

interface ReminderNotifier {
    /** @return false if the notification could not be posted (no permission). */
    fun show(reminder: Reminder): Boolean
}

class AndroidReminderNotifier(
    private val context: Context,
    private val access: NotificationAccess,
) : ReminderNotifier {

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.actions_reminder_channel_name), NotificationManager.IMPORTANCE_HIGH)
                .apply { description = context.getString(R.string.actions_reminder_channel_description) },
        )
    }

    @SuppressLint("MissingPermission") // checked via NotificationAccess
    override fun show(reminder: Reminder): Boolean {
        if (access.status() != NotificationAccess.Status.GRANTED) return false
        ensureChannel()
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentIntent = launch?.let {
            PendingIntent.getActivity(context, reminder.id.hashCode(), it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle(context.getString(R.string.actions_reminder_title))
            .setContentText(reminder.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reminder.message))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setWhen(reminder.triggerAtMillis)
            .setShowWhen(true)
            .setAutoCancel(true)
            .apply { contentIntent?.let { setContentIntent(it) } }
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_TAG, reminder.id.hashCode(), n)
        return true
    }

    companion object {
        const val CHANNEL_ID = "reminders"
        const val NOTIFICATION_TAG = "companion_reminder"
    }
}
