package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult

/**
 * ok ToolResults worded like the real tools in :actions (ToolResultSamplesTest checks the templates are still there),
 * plus the args the persona tests use for each tool.
 */
object ToolResultSamples {
    val args: Map<String, String> =
        mapOf(
            ToolNames.SET_REMINDER to """{"text":"call mom","at":"2026-10-29T18:00"}""",
            ToolNames.SET_ALARM to """{"hour":7,"minute":30,"label":"gym"}""",
            ToolNames.START_TIMER to """{"seconds":600,"label":"pasta"}""",
            ToolNames.ADD_CALENDAR_EVENT to
                """{"title":"Dentist","start":"2026-10-30T15:00","end":"2026-10-30T16:00","location":"Main St"}""",
            ToolNames.CREATE_NOTE to """{"title":"Gift ideas","body":"scarf"}""",
            ToolNames.OPEN_APP to """{"app_name":"Spotify"}""",
            ToolNames.GET_APP to """{"app_name":"Spotify","for_tool":"open_app"}""",
        )

    val ok: Map<String, ToolResult> =
        mapOf(
            ToolNames.SET_REMINDER to ToolResult.success("Reminder set: \"call mom\" at 6:00 PM today.", """{"exact":true}"""),
            ToolNames.SET_ALARM to ToolResult.success("Alarm set for 7:30 AM (gym)."),
            ToolNames.START_TIMER to ToolResult.success("Timer started for 10 minutes (pasta)."),
            ToolNames.ADD_CALENDAR_EVENT to
                ToolResult.success("Opened your calendar with \"Dentist\" at 3:00 PM tomorrow filled in. Tap Save to keep it."),
            ToolNames.CREATE_NOTE to ToolResult.success("Saved your note \"Gift ideas\"."),
            ToolNames.OPEN_APP to ToolResult.success("Opening Spotify."),
            ToolNames.GET_APP to ToolResult.success("Opened the Play Store page for Spotify."),
        )

    fun ok(tool: String): ToolResult = ok[tool] ?: ToolResult.success("ok")
}
