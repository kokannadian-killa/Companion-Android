package com.kokannadian.companion.actions

import android.content.Context
import android.text.format.DateFormat
import com.kokannadian.companion.actions.apps.AppResume
import com.kokannadian.companion.actions.apps.InMemoryPendingResumeStore
import com.kokannadian.companion.actions.apps.PendingResumeStore
import com.kokannadian.companion.actions.apps.PrefsPendingResumeStore
import com.kokannadian.companion.actions.notes.JsonFileNoteStore
import com.kokannadian.companion.actions.notes.NoteStore
import com.kokannadian.companion.actions.platform.AndroidAppCatalog
import com.kokannadian.companion.actions.platform.AndroidDevicePermissions
import com.kokannadian.companion.actions.platform.AndroidIntentLauncher
import com.kokannadian.companion.actions.platform.AppCatalog
import com.kokannadian.companion.actions.platform.DevicePermissions
import com.kokannadian.companion.actions.platform.ExactAlarmPromptMemory
import com.kokannadian.companion.actions.platform.IntentLauncher
import com.kokannadian.companion.actions.platform.PrefsExactAlarmPromptMemory
import com.kokannadian.companion.actions.reminders.AlarmReminderScheduler
import com.kokannadian.companion.actions.reminders.AndroidReminderNotifier
import com.kokannadian.companion.actions.reminders.ExactAccessWatcher
import com.kokannadian.companion.actions.reminders.JsonFileReminderStore
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.tools.AddCalendarEventTool
import com.kokannadian.companion.actions.tools.CancelReminderTool
import com.kokannadian.companion.actions.tools.CreateNoteTool
import com.kokannadian.companion.actions.tools.DeleteNoteTool
import com.kokannadian.companion.actions.tools.EditReminderTool
import com.kokannadian.companion.actions.tools.GetAppTool
import com.kokannadian.companion.actions.tools.ListNotesTool
import com.kokannadian.companion.actions.tools.ListRemindersTool
import com.kokannadian.companion.actions.tools.OpenAppTool
import com.kokannadian.companion.actions.tools.SetAlarmTool
import com.kokannadian.companion.actions.tools.SetReminderTool
import com.kokannadian.companion.actions.tools.StartTimerTool
import com.kokannadian.companion.core.text.CalendarText
import com.kokannadian.companion.core.tools.CompanionTool
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * Manual DI for :actions (no Hilt). One instance per process via [get], shared by [ActionTools.all] and the
 * reminder receivers, so the tool and the alarm see the same store.
 */
class ActionsGraph(
    val reminderEngine: ReminderEngine,
    val permissions: DevicePermissions,
    val exactAlarmPrompt: ExactAlarmPromptMemory,
    val launcher: IntentLauncher,
    val apps: AppCatalog,
    val notes: NoteStore,
    val clock: Clock = DeviceClock,
    /** The launcher label (:app's @string/app_name), for user-facing text. */
    val appName: () -> String = { "this app" },
    /** get_app's remembered request (30 minutes), finished with a new card once the app is installed. */
    val pendingResume: PendingResumeStore = InMemoryPendingResumeStore(),
) {
    /** When Maya may offer to finish a request get_app interrupted (fresh + app now installed). */
    val appResume = AppResume(pendingResume, apps, clock)

    /** Re-arms reminders when exact-alarm access is granted or (noticed) revoked. */
    val exactAccess = ExactAccessWatcher(permissions, exactAlarmPrompt, reminderEngine)

    /** Order matches [com.kokannadian.companion.core.tools.ToolNames.ALL]. */
    val tools: List<CompanionTool> by lazy {
        listOf(
            SetReminderTool(reminderEngine, permissions, exactAlarmPrompt, watcher = exactAccess, appName = appName),
            SetAlarmTool(launcher, clock),
            StartTimerTool(launcher),
            AddCalendarEventTool(launcher, clock),
            CreateNoteTool(notes, clock),
            OpenAppTool(apps, launcher),
            ListNotesTool(notes),
            ListRemindersTool(reminderEngine),
            CancelReminderTool(reminderEngine),
            DeleteNoteTool(notes),
            GetAppTool(launcher, appResume, clock),
            EditReminderTool(reminderEngine),
        )
    }

    private var started = false

    /**
     * Once per process (from [ActionsStartup] on every process start, and from the boot / package-replaced receiver):
     * record the exact-alarm access state and re-arm every stored reminder. AlarmManager loses alarms on reboot, update,
     * **Force stop** (no broadcast at all; the next launch starts a new process) and an exact-access revoke, so the only
     * reliable moment is process start. Idempotent: same PendingIntents, so nothing is ever armed twice.
     */
    @Synchronized
    fun ensureStarted() {
        if (started) return
        started = true
        runCatching { exactAccess.check(reschedule = false) }
        reminderEngine.rescheduleAll()
    }

    companion object {
        @Volatile private var instance: ActionsGraph? = null

        fun get(context: Context): ActionsGraph =
            instance ?: synchronized(this) {
                instance ?: create(context.applicationContext).also { instance = it }
            }

        /** Robolectric tests only: forget the process-wide instance (each test gets a fresh Application). */
        internal fun resetForTests() {
            synchronized(this) { instance = null }
            CalendarText.is24HourClock = { false } // don't keep a finished test's Application
        }

        private fun create(context: Context): ActionsGraph {
            // The calendar copy's clock follows the phone's 12/24-hour setting (read each time, so a change applies at once).
            CalendarText.is24HourClock = { DateFormat.is24HourFormat(context) }
            val permissions = AndroidDevicePermissions(context)
            val notifier = AndroidReminderNotifier(context, permissions).also { it.ensureChannel() }
            val engine =
                ReminderEngine(
                    store = JsonFileReminderStore(File(context.filesDir, JsonFileReminderStore.FILE_NAME)),
                    scheduler = AlarmReminderScheduler(context),
                    notifier = notifier,
                    clock = DeviceClock,
                    // No log hook: R14, the app writes nothing to logcat (AppComplianceTest scans :actions too).
                )
            return ActionsGraph(
                reminderEngine = engine,
                permissions = permissions,
                exactAlarmPrompt = PrefsExactAlarmPromptMemory(context),
                launcher = AndroidIntentLauncher(context),
                apps = AndroidAppCatalog(context),
                notes = JsonFileNoteStore(File(context.filesDir, JsonFileNoteStore.FILE_NAME)),
                appName = { appLabel(context) },
                pendingResume = PrefsPendingResumeStore(context),
            )
        }
    }
}

/** The installed app's launcher label (from :app's @string/app_name), never a hardcoded name. */
internal fun appLabel(context: Context): String =
    runCatching { context.applicationInfo.loadLabel(context.packageManager).toString() }.getOrNull()?.ifBlank { null } ?: "this app"

/** System clock that follows the device's *current* time zone (Clock.systemDefaultZone() freezes it). */
internal object DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now()

    override fun millis(): Long = System.currentTimeMillis()
}
