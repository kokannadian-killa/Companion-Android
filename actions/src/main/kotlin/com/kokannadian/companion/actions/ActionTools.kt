package com.kokannadian.companion.actions

import android.content.Context
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolRegistry

/**
 * Entry point for :app. Register every on-device action tool in the chat's [ToolRegistry]:
 * ```
 * ToolRegistry(ActionTools.all(context))   // or ActionTools.registry(context)
 * ```
 * Tools: set_reminder, set_alarm, start_timer, add_calendar_event, create_note, open_app, list_notes, list_reminders,
 * cancel_reminder, delete_note (docs/actions-spec.md). Every state-changing one needs the user's Allow ([ToolRegistry.dispatch]).
 */
object ActionTools {
    fun all(context: Context): List<CompanionTool> = ActionsGraph.get(context).tools

    fun registry(context: Context): ToolRegistry = ToolRegistry(all(context))
}
