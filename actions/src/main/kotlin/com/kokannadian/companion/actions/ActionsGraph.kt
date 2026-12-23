package com.kokannadian.companion.actions

import android.content.Context
import com.kokannadian.companion.actions.internal.DeviceClock
import com.kokannadian.companion.actions.reminders.AlarmReminderScheduler
import com.kokannadian.companion.actions.reminders.AndroidNotificationAccess
import com.kokannadian.companion.actions.reminders.AndroidReminderNotifier
import com.kokannadian.companion.actions.reminders.JsonFileReminderStore
import com.kokannadian.companion.actions.reminders.NotificationAccess
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.tools.CancelReminderTool
import com.kokannadian.companion.actions.tools.ListRemindersTool
import com.kokannadian.companion.actions.tools.SetReminderTool
import com.kokannadian.companion.core.CompanionTool
import com.kokannadian.companion.core.ToolRegistry
import java.io.File
import java.time.Clock

/**
 * Manual DI for the actions module (no Hilt).
 *
 * In `Application.onCreate()`:
 * ```
 * val registry = ToolRegistry()
 * ActionsGraph.get(this).registerTools(registry)
 * ```
 * Receivers resolve the same singleton through [get], so there is one store/scheduler per process.
 */
class ActionsGraph(
    val notificationAccess: NotificationAccess,
    val reminderEngine: ReminderEngine,
) {
    val tools: List<CompanionTool> by lazy {
        listOf(
            SetReminderTool(reminderEngine, notificationAccess),
            ListRemindersTool(reminderEngine),
            CancelReminderTool(reminderEngine),
        )
    }

    fun registerTools(registry: ToolRegistry): ToolRegistry {
        tools.forEach { registry.register(it) }
        return registry
    }

    companion object {
        @Volatile private var instance: ActionsGraph? = null

        fun get(context: Context): ActionsGraph =
            instance ?: synchronized(this) { instance ?: create(context.applicationContext).also { instance = it } }

        fun create(context: Context, clock: Clock = DeviceClock): ActionsGraph {
            val access = AndroidNotificationAccess(context)
            val notifier = AndroidReminderNotifier(context, access).also { it.ensureChannel() }
            val engine = ReminderEngine(
                store = JsonFileReminderStore(File(context.filesDir, JsonFileReminderStore.FILE_NAME)),
                scheduler = AlarmReminderScheduler(context),
                notifier = notifier,
                clock = clock,
            )
            return ActionsGraph(access, engine)
        }

        /** Tests/app can install a custom graph (e.g. fake clock). */
        fun install(graph: ActionsGraph?) { synchronized(this) { instance = graph } }
    }
}
