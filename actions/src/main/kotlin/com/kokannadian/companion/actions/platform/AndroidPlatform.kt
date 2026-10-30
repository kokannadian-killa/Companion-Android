package com.kokannadian.companion.actions.platform

import android.Manifest
import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.kokannadian.companion.core.permissions.CompanionPermission

class AndroidDevicePermissions(
    context: Context,
) : DevicePermissions {
    private val app = context.applicationContext
    override val sdkInt: Int get() = Build.VERSION.SDK_INT

    // Every platform query is wrapped: a system service that throws (OEM bug, service restarting) must never crash a
    // tool. Fallbacks lean toward asking or degrading gracefully, never toward claiming a permission we can't confirm.
    override fun canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            safe(false) {
                ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            }

    override fun notificationsEnabled(): Boolean = safe(true) { NotificationManagerCompat.from(app).areNotificationsEnabled() }

    override fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            safe(false) { app.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: false }

    override fun reminderChannelEnabled(): Boolean =
        safe(true) {
            val channel = NotificationManagerCompat.from(app).getNotificationChannelCompat(REMINDER_CHANNEL_ID)
            channel == null || channel.importance != NotificationManagerCompat.IMPORTANCE_NONE
        }

    private inline fun safe(
        fallback: Boolean,
        block: () -> Boolean,
    ): Boolean =
        try {
            block()
        } catch (_: RuntimeException) {
            fallback
        }

    private companion object {
        /** Same id as AndroidReminderNotifier.CHANNEL_ID (kept here so platform/ doesn't depend on reminders/). */
        const val REMINDER_CHANNEL_ID = CompanionPermission.REMINDERS_CHANNEL_ID
    }
}

class AndroidIntentLauncher(
    context: Context,
) : IntentLauncher {
    private val app = context.applicationContext

    override fun launch(spec: IntentSpec): LaunchOutcome {
        val intent = Intent(spec.action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val uri = spec.data?.let(Uri::parse)
        when {
            uri != null && spec.type != null -> intent.setDataAndType(uri, spec.type)
            uri != null -> intent.data = uri
            spec.type != null -> intent.type = spec.type
        }
        spec.extras.forEach { (k, v) ->
            when (v) {
                is String -> intent.putExtra(k, v)
                is Int -> intent.putExtra(k, v)
                is Long -> intent.putExtra(k, v)
                is Boolean -> intent.putExtra(k, v)
                else -> intent.putExtra(k, v.toString())
            }
        }
        return try {
            app.startActivity(intent)
            LaunchOutcome.LAUNCHED
        } catch (_: ActivityNotFoundException) {
            LaunchOutcome.NO_HANDLER
        } catch (_: SecurityException) {
            LaunchOutcome.FAILED
        } catch (_: RuntimeException) {
            LaunchOutcome.FAILED
        }
    }
}

class AndroidAppCatalog(
    context: Context,
) : AppCatalog {
    private val app = context.applicationContext

    override fun launchableApps(): List<AppEntry> {
        val pm = app.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return try {
            pm
                .queryIntentActivities(query, 0)
                .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
                .filter { it.packageName != app.packageName }
                .distinctBy { it.packageName }
        } catch (_: RuntimeException) {
            emptyList()
        }
    }

    override fun isInstalled(packageName: String): Boolean =
        try {
            app.packageManager.getLaunchIntentForPackage(packageName) != null
        } catch (_: RuntimeException) {
            false
        }

    override fun launch(packageName: String): LaunchOutcome {
        val intent =
            try {
                app.packageManager.getLaunchIntentForPackage(packageName)
            } catch (_: RuntimeException) {
                null
            } ?: return LaunchOutcome.NO_HANDLER
        return try {
            app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            LaunchOutcome.LAUNCHED
        } catch (_: ActivityNotFoundException) {
            LaunchOutcome.NO_HANDLER
        } catch (_: RuntimeException) {
            LaunchOutcome.FAILED
        }
    }
}

class PrefsExactAlarmPromptMemory(
    context: Context,
) : ExactAlarmPromptMemory {
    private val prefs = context.applicationContext.getSharedPreferences("companion_actions", Context.MODE_PRIVATE)

    override fun alreadyAsked(): Boolean = prefs.getBoolean(KEY, false)

    override fun markAsked() {
        prefs.edit { putBoolean(KEY, true) }
    }

    override fun reset() {
        if (prefs.getBoolean(KEY, false)) prefs.edit { putBoolean(KEY, false) }
    }

    override fun lastKnownExact(): Boolean? = if (prefs.contains(KEY_LAST)) prefs.getBoolean(KEY_LAST, false) else null

    override fun setLastKnownExact(exact: Boolean) {
        if (lastKnownExact() != exact) prefs.edit { putBoolean(KEY_LAST, exact) }
    }

    private companion object {
        const val KEY = "exact_alarm_prompted"
        const val KEY_LAST = "exact_alarm_last_known"
    }
}
