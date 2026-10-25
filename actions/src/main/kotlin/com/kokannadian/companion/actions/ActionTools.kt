package com.kokannadian.companion.actions

import android.content.Context
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult

/**
 * Factory for all on-device action tools. The app registers these in its ToolRegistry.
 *
 * M0: every tool is a compiling stub returning ok=false. The Android Actions team replaces
 * each stub with a real implementation (AlarmClock intents, AlarmManager + notifications,
 * CalendarContract, local notes store, PackageManager launch intents). See docs/TOOLS.md.
 */
object ActionTools {
    @Suppress("UNUSED_PARAMETER") // real tools will need the application context
    fun all(context: Context): List<CompanionTool> {
        return listOf(
            StubTool(
                ToolNames.SET_REMINDER,
                "Remind the user about something at a specific date/time with a notification.",
                """{"type":"object","properties":{"text":{"type":"string"},"at":{"type":"string","description":"ISO-8601 local date-time"}},"required":["text","at"]}""",
            ),
            StubTool(
                ToolNames.SET_ALARM,
                "Set an alarm clock alarm at a time of day.",
                """{"type":"object","properties":{"hour":{"type":"integer","minimum":0,"maximum":23},"minute":{"type":"integer","minimum":0,"maximum":59},"label":{"type":"string"}},"required":["hour","minute"]}""",
            ),
            StubTool(
                ToolNames.START_TIMER,
                "Start a countdown timer.",
                """{"type":"object","properties":{"seconds":{"type":"integer","minimum":1},"label":{"type":"string"}},"required":["seconds"]}""",
            ),
            StubTool(
                ToolNames.ADD_CALENDAR_EVENT,
                "Add an event to the user's calendar.",
                """{"type":"object","properties":{"title":{"type":"string"},"start":{"type":"string","description":"ISO-8601 local date-time"},"end":{"type":"string","description":"ISO-8601 local date-time"},"location":{"type":"string"}},"required":["title","start"]}""",
                requiresConfirmation = true,
            ),
            StubTool(
                ToolNames.CREATE_NOTE,
                "Save a short note for the user.",
                """{"type":"object","properties":{"title":{"type":"string"},"body":{"type":"string"}},"required":["body"]}""",
            ),
            StubTool(
                ToolNames.OPEN_APP,
                "Open an installed app by its name.",
                """{"type":"object","properties":{"app_name":{"type":"string"}},"required":["app_name"]}""",
            ),
        )
    }
}

internal class StubTool(
    override val name: String,
    override val description: String,
    override val parametersJsonSchema: String,
    override val requiresConfirmation: Boolean = false,
) : CompanionTool {
    override suspend fun invoke(argsJson: String): ToolResult =
        ToolResult.failure("$name is not implemented yet")
}
