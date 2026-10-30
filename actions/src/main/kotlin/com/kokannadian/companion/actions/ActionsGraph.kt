package com.kokannadian.companion.actions

import android.content.Context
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
import com.kokannadian.companion.actions.tools.ListNotesTool
import com.kokannadian.companion.actions.tools.ListRemindersTool
import com.kokannadian.companion.actions.tools.OpenAppTool
import com.kokannadian.companion.actions.tools.SetAlarmTool
import com.kokannadian.companion.actions.tools.SetReminderTool
import com.kokannadian.companion.actions.tools.StartTimerTool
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
    /** User-facing app name for tool messages: the app's launcher label (@string/app_name). */
    val appName: () -> String = { "this app" },
) {
    /** Re-arms reminders when exact-alarm access is granted or (noticed) revoked. */
    val exactAccess = ExactAccessWatcher(permissions, exactAlarmPrompt, reminderEngine)

    /** Order matches [com.kokannadian.companion.core.tools.ToolNames.ALL]. */
    val tools: List<CompanionTool> by lazy {
        listOf(
            SetReminderTool(reminderEngine, permissions, exactAlarmPrompt, watcher = exactAccess, appName = appName),
            SetAlarmTool(launcher),
            StartTimerTool(launcher),
            AddCalendarEventTool(launcher, clock),
            CreateNoteTool(notes, clock),
            OpenAppTool(apps, launcher),
            ListNotesTool(notes),
            ListRemindersTool(reminderEngine),
            CancelReminderTool(reminderEngine),
        )
    }

    companion object {
        @Volatile private var instance: ActionsGraph? = null

        fun get(context: Context): ActionsGraph =
            instance ?: synchronized(this) {
                instance ?: create(context.applicationContext).also {
                    instance = it
                    // A revoke kills the process and drops exact alarms silently; notice it on the next start.
                    runCatching { it.exactAccess.check() }
                }
            }

        private fun create(context: Context): ActionsGraph {
            val permissions = AndroidDevicePermissions(context)
            val notifier = AndroidReminderNotifier(context, permissions).also { it.ensureChannel() }
            val engine =
                ReminderEngine(
                    store = JsonFileReminderStore(File(context.filesDir, JsonFileReminderStore.FILE_NAME)),
                    scheduler = AlarmReminderScheduler(context),
                    notifier = notifier,
                    clock = DeviceClock,
                )
            return ActionsGraph(
                reminderEngine = engine,
                permissions = permissions,
                exactAlarmPrompt = PrefsExactAlarmPromptMemory(context),
                launcher = AndroidIntentLauncher(context),
                apps = AndroidAppCatalog(context),
                notes = JsonFileNoteStore(File(context.filesDir, JsonFileNoteStore.FILE_NAME)),
                appName = { appLabel(context) },
            )
        }
    }
}

/** The application label from the manifest, i.e. :app's @string/app_name. */
internal fun appLabel(context: Context): String =
    runCatching { context.applicationInfo.loadLabel(context.packageManager).toString() }
        .getOrNull()
        ?.takeIf { it.isNotBlank() } ?: "this app"

/** System clock that follows the device's *current* time zone (Clock.systemDefaultZone() freezes it). */
internal object DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now()

    override fun millis(): Long = System.currentTimeMillis()
}
