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

class AndroidDevicePermissions(
    context: Context,
) : DevicePermissions {
    private val app = context.applicationContext
    override val sdkInt: Int get() = Build.VERSION.SDK_INT

    override fun canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    override fun notificationsEnabled(): Boolean = NotificationManagerCompat.from(app).areNotificationsEnabled()

    override fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || app.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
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
        val intent = app.packageManager.getLaunchIntentForPackage(packageName) ?: return LaunchOutcome.NO_HANDLER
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
