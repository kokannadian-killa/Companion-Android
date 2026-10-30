package com.kokannadian.companion.actions.reminders

import android.Manifest
import android.app.Notification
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
        // A blocked "Reminders" channel would swallow the notification silently; report it as not shown so the reminder
        // is kept as missed (and retried on the next reschedule) instead of being deleted unseen.
        if (!permissions.canPostNotifications() || !permissions.notificationsEnabled() || !permissions.reminderChannelEnabled()) {
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS)
            if (granted != PackageManager.PERMISSION_GRANTED) return false
        }
        ensureChannel()
        val launch = app.packageManager.getLaunchIntentForPackage(app.packageName)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val contentIntent = launch?.let { PendingIntent.getActivity(app, reminder.id.hashCode(), it, flags) }
        val n = buildNotification(app, reminder, contentIntent)
        return try {
            NotificationManagerCompat.from(app).notify(NOTIFICATION_TAG, reminder.id.hashCode(), n)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    companion object {
        /**
         * The reminder notification. VISIBILITY_PRIVATE: on a secure lock screen only [publicVersion] shows, whose text
         * is just "Reminder", so the reminder's own words stay hidden until the phone is unlocked.
         */
        fun buildNotification(
            context: Context,
            reminder: Reminder,
            contentIntent: PendingIntent? = null,
        ): Notification {
            val title = context.getString(R.string.actions_reminder_title)
            val publicVersion =
                NotificationCompat
                    .Builder(context, CHANNEL_ID)
                    .setSmallIcon(NotificationIcons.SMALL)
                    .setContentTitle(title)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setWhen(reminder.triggerAtMillis)
                    .setShowWhen(true)
                    .build()
            return NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(NotificationIcons.SMALL)
                .apply { NotificationIcons.LARGE?.let { setLargeIcon(BitmapFactory.decodeResource(context.resources, it)) } }
                .setContentTitle(title)
                .setContentText(reminder.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(reminder.text))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
                .setWhen(reminder.triggerAtMillis)
                .setShowWhen(true)
                .setAutoCancel(true)
                .apply { contentIntent?.let { setContentIntent(it) } }
                .build()
        }

        const val CHANNEL_ID = "reminders"
        const val NOTIFICATION_TAG = "companion_reminder"
    }
}
