package com.kokannadian.companion.actions.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kokannadian.companion.actions.R
import com.kokannadian.companion.actions.platform.DevicePermissions

/** Posts reminder notifications on the high-importance "reminders" channel; tapping opens the app. */
class AndroidReminderNotifier(
    context: Context,
    private val permissions: DevicePermissions,
) : ReminderNotifier {
    private val app = context.applicationContext

    fun ensureChannel() {
        val nm = app.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, app.getString(R.string.actions_reminder_channel_name), NotificationManager.IMPORTANCE_HIGH)
                .apply { description = app.getString(R.string.actions_reminder_channel_description) },
        )
    }

    override fun show(reminder: Reminder): Boolean {
        if (!permissions.canPostNotifications() || !permissions.notificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS)
            if (granted != PackageManager.PERMISSION_GRANTED) return false
        }
        ensureChannel()
        val launch = app.packageManager.getLaunchIntentForPackage(app.packageName)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val contentIntent = launch?.let { PendingIntent.getActivity(app, reminder.id.hashCode(), it, flags) }
        val n =
            NotificationCompat
                .Builder(app, CHANNEL_ID)
                .setSmallIcon(NotificationIcons.SMALL)
                .apply { NotificationIcons.LARGE?.let { setLargeIcon(BitmapFactory.decodeResource(app.resources, it)) } }
                .setContentTitle(app.getString(R.string.actions_reminder_title))
                .setContentText(reminder.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(reminder.text))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setWhen(reminder.triggerAtMillis)
                .setShowWhen(true)
                .setAutoCancel(true)
                .apply { contentIntent?.let { setContentIntent(it) } }
                .build()
        return try {
            NotificationManagerCompat.from(app).notify(NOTIFICATION_TAG, reminder.id.hashCode(), n)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    companion object {
        const val CHANNEL_ID = "reminders"
        const val NOTIFICATION_TAG = "companion_reminder"
    }
}
