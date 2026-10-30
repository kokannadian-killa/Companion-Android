package com.kokannadian.companion.app.permissions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.kokannadian.companion.actions.permissions.NotificationAsk
import com.kokannadian.companion.actions.permissions.PermissionStatusHelper
import com.kokannadian.companion.actions.platform.AndroidPermissionNames
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionRequester
import com.kokannadian.companion.core.permissions.PermissionStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Optional extra the onboarding/settings UI uses to label its button ("Allow" vs "Open settings"). */
interface PermissionRequestHints {
    /** True if [PermissionRequester.request] will open a Settings screen rather than show a system dialog. */
    fun willOpenSettings(permission: CompanionPermission): Boolean

    /** True if notifications are on for the app but its Reminders channel is switched off (channel-specific copy). */
    fun remindersChannelOnlyOff(): Boolean
}

/**
 * The real [PermissionRequester] for one activity.
 *
 * - NOTIFICATIONS: API 33+ shows the POST_NOTIFICATIONS dialog (ActivityResult API). If the dialog would never appear
 *   (denied twice / "don't ask again", TEST_APK steps 65 and 68) or notifications are switched off for the app, it opens
 *   ACTION_APP_NOTIFICATION_SETTINGS instead. API 32 and below: NOT_REQUIRED unless switched off in Settings.
 * - EXACT_ALARMS: API 31+ opens ACTION_REQUEST_SCHEDULE_EXACT_ALARM for `package:<this app>` and re-checks
 *   AlarmManager.canScheduleExactAlarms() when the user comes back. API 30 and below: NOT_REQUIRED.
 * - CALENDAR: runtime READ/WRITE_CALENDAR only if the merged manifest declares them; otherwise NOT_REQUIRED
 *   (add_calendar_event uses the Calendar app's own insert screen).
 *
 * [request] suspends until the user is back from the dialog or the Settings screen, then returns the real state. If a
 * notification Settings screen was needed and none of the fallbacks opened (each threw ActivityNotFoundException or
 * SecurityException), it returns [PermissionStatus.SETTINGS_UNAVAILABLE] at once instead of waiting.
 * Overlapping calls are safe: a second call for a permission already being asked for waits for, and returns, that
 * same result (no second dialog); calls for different permissions run one after another.
 *
 * Construct it as an activity **field** so the ActivityResult launcher registers before STARTED:
 * ```
 * private val permissions = ActivityPermissionRequester(this)
 * ```
 * Nothing touches the Context until the first call, so field-init time is fine.
 */
class ActivityPermissionRequester internal constructor(
    private val activity: ComponentActivity,
    /** Starts one Settings screen; tests swap in one that throws. */
    private val startSettings: (Intent) -> Unit,
) : PermissionRequester,
    PermissionRequestHints {
    constructor(activity: ComponentActivity) : this(activity, { activity.startActivity(it) })

    private val helper by lazy { PermissionStatusHelper.from(activity) }
    private val prefs by lazy { activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    private val mutex = Mutex()
    private val inFlight = HashMap<CompanionPermission, CompletableDeferred<PermissionStatus>>()

    private var dialogResult: CompletableDeferred<Unit>? = null
    private var awayResult: CompletableDeferred<Unit>? = null
    private var leftForSettings = false

    private val launcher =
        activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            dialogResult?.complete(Unit)
        }

    init {
        activity.lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> if (awayResult != null) leftForSettings = true
                    // "Re-check on resume": we only finish waiting once the user is back in the app.
                    Lifecycle.Event.ON_RESUME ->
                        if (leftForSettings) {
                            leftForSettings = false
                            awayResult?.complete(Unit)
                        }
                    // Rotation/finish while waiting: release the caller; it gets the state as of now.
                    Lifecycle.Event.ON_DESTROY -> {
                        dialogResult?.complete(Unit)
                        awayResult?.complete(Unit)
                    }
                    else -> Unit
                }
            },
        )
    }

    override fun status(permission: CompanionPermission): PermissionStatus =
        when (permission) {
            CompanionPermission.CALENDAR -> calendarStatus()
            else -> helper.status(permission)
        }

    override fun willOpenSettings(permission: CompanionPermission): Boolean =
        when (permission) {
            CompanionPermission.NOTIFICATIONS -> notificationAsk() == NotificationAsk.OPEN_SETTINGS
            CompanionPermission.EXACT_ALARMS -> true
            CompanionPermission.CALENDAR -> false
        }

    override suspend fun request(permission: CompanionPermission): PermissionStatus =
        withContext(Dispatchers.Main.immediate) {
            inFlight[permission]?.let { return@withContext it.await() }
            val result = CompletableDeferred<PermissionStatus>()
            inFlight[permission] = result
            try {
                val status = mutex.withLock { requestNow(permission) }
                result.complete(status)
                status
            } finally {
                inFlight.remove(permission)
                // Cancelled caller: anyone who joined still gets an answer.
                if (!result.isCompleted) result.complete(status(permission))
            }
        }

    private suspend fun requestNow(permission: CompanionPermission): PermissionStatus {
        when (permission) {
            CompanionPermission.NOTIFICATIONS ->
                when (notificationAsk()) {
                    NotificationAsk.NOT_REQUIRED, NotificationAsk.ALREADY_GRANTED -> Unit
                    NotificationAsk.SHOW_PROMPT -> {
                        prefs.edit { putBoolean(KEY_NOTIF_ASKED, true) }
                        awaitDialog(arrayOf(AndroidPermissionNames.POST_NOTIFICATIONS))
                    }
                    NotificationAsk.OPEN_SETTINGS ->
                        if (!openSettings(notificationSettingsIntent())) return PermissionStatus.SETTINGS_UNAVAILABLE
                }
            CompanionPermission.EXACT_ALARMS ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && status(permission) == PermissionStatus.DENIED) {
                    openSettings(exactAlarmSettingsIntent())
                }
            CompanionPermission.CALENDAR -> {
                val missing = declared(permission).filter { !granted(it) }
                if (missing.isNotEmpty()) awaitDialog(missing.toTypedArray())
            }
        }
        return status(permission)
    }

    private fun notificationAsk(): NotificationAsk {
        val rationale =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                activity.shouldShowRequestPermissionRationale(AndroidPermissionNames.POST_NOTIFICATIONS)
        return helper.notificationAsk(prefs.getBoolean(KEY_NOTIF_ASKED, false), rationale)
    }

    private suspend fun awaitDialog(permissions: Array<String>) {
        val done = CompletableDeferred<Unit>()
        dialogResult = done
        try {
            launcher.launch(permissions)
            done.await()
        } finally {
            dialogResult = null
        }
    }

    /**
     * Opens the first of [intents] that starts and waits until the user comes back. False, without waiting, if none
     * started (every one threw ActivityNotFoundException or SecurityException).
     */
    internal suspend fun openSettings(intents: List<Intent>): Boolean {
        val back = CompletableDeferred<Unit>()
        awayResult = back
        leftForSettings = false
        try {
            val opened =
                intents.any { intent ->
                    try {
                        startSettings(intent)
                        true
                    } catch (_: ActivityNotFoundException) {
                        false
                    } catch (_: SecurityException) {
                        false
                    }
                }
            if (opened) back.await()
            return opened
        } finally {
            awayResult = null
            leftForSettings = false
        }
    }

    private fun packageUri(): Uri = Uri.fromParts("package", activity.packageName, null)

    private fun appDetailsIntent() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri())

    override fun remindersChannelOnlyOff(): Boolean = helper.remindersChannelOnlyOff()

    /** Only the Reminders channel off: that channel's page first. Then the app's notification settings, then app details. */
    internal fun notificationSettingsIntent(): List<Intent> =
        listOfNotNull(
            if (remindersChannelOnlyOff()) {
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, CompanionPermission.REMINDERS_CHANNEL_ID)
            } else {
                null
            },
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName),
            appDetailsIntent(),
        )

    private fun exactAlarmSettingsIntent(): List<Intent> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri()), appDetailsIntent())
        } else {
            listOf(appDetailsIntent())
        }

    private fun granted(name: String) = ContextCompat.checkSelfPermission(activity, name) == PackageManager.PERMISSION_GRANTED

    /** The subset of [permission]'s Android names this app's merged manifest actually declares. */
    private fun declared(permission: CompanionPermission): List<String> {
        val requested =
            try {
                @Suppress("DEPRECATION")
                activity.packageManager
                    .getPackageInfo(activity.packageName, PackageManager.GET_PERMISSIONS)
                    .requestedPermissions
                    ?.toSet()
                    .orEmpty()
            } catch (_: PackageManager.NameNotFoundException) {
                emptySet()
            }
        return permission.androidNames.filter { it in requested }
    }

    private fun calendarStatus(): PermissionStatus {
        val names = declared(CompanionPermission.CALENDAR)
        return when {
            names.isEmpty() -> PermissionStatus.NOT_REQUIRED
            names.all(::granted) -> PermissionStatus.GRANTED
            else -> PermissionStatus.DENIED
        }
    }

    private companion object {
        const val PREFS = "permission_requests"
        const val KEY_NOTIF_ASKED = "notifications_asked"
    }
}
