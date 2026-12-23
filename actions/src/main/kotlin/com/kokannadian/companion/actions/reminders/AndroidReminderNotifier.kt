package com.kokannadian.companion.actions.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.kokannadian.companion.actions.R
import com.kokannadian.companion.actions.platform.DevicePermissions
import com.kokannadian.companion.core.permissions.CompanionPermission
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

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

    override fun dismiss(id: String) {
        NotificationManagerCompat.from(app).cancel(NOTIFICATION_TAG, id.hashCode())
    }

    override fun show(
        reminder: Reminder,
        missed: Boolean,
    ): Boolean {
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
        // The launcher entry is one activity-alias per companion and the user can switch which one is enabled; a
        // notification left in the shade must not point at an alias that later gets disabled, so it targets the
        // alias's real activity (always enabled) instead.
        val launch = app.packageManager.getLaunchIntentForPackage(app.packageName)?.let { stableLaunchIntent(app, it) }
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val contentIntent = launch?.let { PendingIntent.getActivity(app, reminder.id.hashCode(), it, flags) }
        val n = buildNotification(app, reminder, contentIntent, missed)
        return try {
            NotificationManagerCompat.from(app).notify(NOTIFICATION_TAG, reminder.id.hashCode(), n)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    companion object {
        /** [launch] aimed at its alias's target activity when it resolved to an activity-alias, else unchanged. */
        internal fun stableLaunchIntent(
            context: Context,
            launch: Intent,
        ): Intent {
            val alias = launch.component ?: return launch
            val target =
                try {
                    context.packageManager.getActivityInfo(alias, 0).targetActivity
                } catch (_: PackageManager.NameNotFoundException) {
                    null
                } catch (_: RuntimeException) {
                    null
                }
            return if (target.isNullOrEmpty()) launch else launch.setComponent(ComponentName(alias.packageName, target))
        }

        /**
         * The reminder notification. VISIBILITY_PRIVATE: on a secure lock screen only [publicVersion] shows, whose text
         * is just "Reminder", so the reminder's own words stay hidden until the phone is unlocked.
         */
        fun buildNotification(
            context: Context,
            reminder: Reminder,
            contentIntent: PendingIntent? = null,
            missed: Boolean = false,
        ): Notification {
            val title = context.getString(if (missed) R.string.actions_reminder_missed_title else R.string.actions_reminder_title)
            val text =
                if (missed) {
                    val due =
                        DateTimeFormatter
                            .ofLocalizedDateTime(FormatStyle.SHORT)
                            .withLocale(Locale.getDefault())
                            .format(Instant.ofEpochMilli(reminder.triggerAtMillis).atZone(ZoneId.systemDefault()))
                    context.getString(R.string.actions_reminder_missed_text, reminder.text, due)
                } else {
                    reminder.text
                }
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
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
                .setWhen(reminder.triggerAtMillis)
                .setShowWhen(true)
                .apply { aiWrittenSubText(context, reminder)?.let { setSubText(it) } }
                .setAutoCancel(true)
                .apply { contentIntent?.let { setContentIntent(it) } }
                // The user's own taps on our own notification: no approval card (docs/actions-spec.md, "Snooze and Done").
                .addAction(0, context.getString(R.string.actions_reminder_snooze), actionIntent(context, reminder, ACTION_SNOOZE))
                .addAction(0, context.getString(R.string.actions_reminder_done), actionIntent(context, reminder, ACTION_DONE))
                .build()
        }

        /**
         * Snooze / Done broadcast to the non-exported [ReminderActionReceiver]: explicit component, FLAG_IMMUTABLE, unique
         * data per reminder and action (so each is its own PendingIntent). The text rides along so Snooze can bring back
         * a one-time reminder that was removed when it was shown.
         */
        internal fun actionIntent(
            context: Context,
            reminder: Reminder,
            action: String,
        ): PendingIntent {
            val scheme = if (action == ACTION_SNOOZE) SNOOZE_SCHEME else DONE_SCHEME
            val intent =
                Intent(context, ReminderActionReceiver::class.java)
                    .setAction(action)
                    .setData("$scheme://${reminder.id}".toUri())
                    .putExtra(AlarmReminderScheduler.EXTRA_ID, reminder.id)
                    .putExtra(EXTRA_TEXT, reminder.text)
                    .putExtra(EXTRA_AI_WRITTEN, reminder.aiWritten)
            return PendingIntent.getBroadcast(
                context,
                ("$scheme:${reminder.id}").hashCode(),
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        internal const val ACTION_SNOOZE = "com.kokannadian.companion.actions.REMINDER_SNOOZE"
        internal const val ACTION_DONE = "com.kokannadian.companion.actions.REMINDER_DONE"
        internal const val EXTRA_TEXT = "reminder_text"
        internal const val EXTRA_AI_WRITTEN = "reminder_ai_written"

        /**
         * The active companion's display name, for the "%1${'$'}s · AI companion" subText. The notifier reads it itself
         * from [CompanionNameMirror] (the saved selection), because a reminder usually fires in a fresh process with
         * no ChatSession. Nothing saved = "" = the "AI companion" fallback; never the roster's default companion.
         */
        @Volatile
        var companionName: (Context) -> String = { CompanionNameMirror.read(it) }

        /** The subText for a model-written reminder (EU-AI-OUTPUT-MARKING-SPEC E1), or null for the user's own. */
        fun aiWrittenSubText(
            context: Context,
            reminder: Reminder,
        ): String? = if (reminder.aiWritten) AiWrittenCopy.subText(context.resources, companionName(context)) else null

        private const val SNOOZE_SCHEME = "companion-reminder-snooze"
        private const val DONE_SCHEME = "companion-reminder-done"

        const val CHANNEL_ID = CompanionPermission.REMINDERS_CHANNEL_ID
        const val NOTIFICATION_TAG = "companion_reminder"
    }
}
