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
 * cancel_reminder, delete_note, get_app (docs/actions-spec.md). Every state-changing one needs the user's Allow ([ToolRegistry.dispatch]).
 */
object ActionTools {
    fun all(context: Context): List<CompanionTool> = ActionsGraph.get(context).tools

    fun registry(context: Context): ToolRegistry = ToolRegistry(all(context))

    /**
     * get_app's resume: the request it interrupted, if it may be offered now (under 30 minutes old and the app is
     * installed). The caller asks for a **new** approval card ([ToolRegistry.requestApproval]) and then calls
     * [clearResumeOffer]; nothing here runs the request.
     */
    fun readyResumeOffer(context: Context): ResumeOffer? =
        ActionsGraph
            .get(context)
            .appResume
            .ready()
            ?.let { ResumeOffer(it.tool, it.argsJson, it.appName, it.savedAtEpochMillis) }

    /** Forget the remembered request (the user moved on). */
    fun clearResumeOffer(context: Context) = ActionsGraph.get(context).appResume.clear()

    /** Forget [offer] once it was offered, but keep a newer request remembered meanwhile. @return whether it was cleared. */
    fun clearResumeOffer(
        context: Context,
        offer: ResumeOffer,
    ): Boolean = ActionsGraph.get(context).appResume.clearIfSame(offer.tool, offer.argsJson, offer.savedAtEpochMillis)
}

/**
 * A request get_app interrupted that can be finished now: [tool] with its exact [argsJson], waiting for [appName].
 * [savedAtEpochMillis] identifies the remembered entry (surfaces use it so the same offer is never shown twice).
 */
data class ResumeOffer(
    val tool: String,
    val argsJson: String,
    val appName: String,
    val savedAtEpochMillis: Long = 0L,
)
