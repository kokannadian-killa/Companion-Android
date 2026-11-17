package com.kokannadian.companion.chat.m2

import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult

/**
 * Dry-run stand-ins for the production tools in [ToolNames.ALL]. Names, descriptions and
 * parameter schemas are copied from the Actions tools at main `e10a1e62` so the model sees the
 * same `<tools>` block as the app. Every tool either asks for Allow or no-ops in [invoke], so
 * nothing real is started (no reminders, alarms, notes, calendar or app launches).
 */
object RecordingTools {
    fun all(): List<CompanionTool> =
        listOf(
            stub(
                ToolNames.SET_REMINDER,
                "Remind the user about something with a phone notification, " +
                    "either at a date/time (`at`, ISO-8601 local) or in N minutes (`in_minutes`). " +
                    "Optional `repeat` makes it recurring (daily, weekdays, weekly on chosen days, monthly; optional interval " +
                    "(2 = every other day/week/month), until / count).",
                SET_REMINDER_SCHEMA,
            ),
            stub(
                ToolNames.SET_ALARM,
                "Set an alarm in the phone's clock app at a time of day (24-hour hour and minute).",
                """{"type":"object","properties":{"hour":{"type":"integer","minimum":0,"maximum":23},""" +
                    """"minute":{"type":"integer","minimum":0,"maximum":59},""" +
                    """"label":{"type":"string","maxLength":100}},"required":["hour","minute"]}""",
            ),
            stub(
                ToolNames.START_TIMER,
                "Start a countdown timer in the phone's clock app.",
                """{"type":"object","properties":{"seconds":{"type":"integer","minimum":1,"maximum":86400},""" +
                    """"label":{"type":"string","maxLength":100}},"required":["seconds"]}""",
            ),
            stub(
                ToolNames.ADD_CALENDAR_EVENT,
                "Add an event to the user's calendar (opens the calendar app pre-filled for them to save).",
                """{"type":"object","properties":{"title":{"type":"string","maxLength":200},""" +
                    """"start":{"type":"string","description":"ISO-8601 local date-time"},""" +
                    """"end":{"type":"string","description":"ISO-8601 local date-time; default start + 1 hour"},""" +
                    """"location":{"type":"string","maxLength":200},""" +
                    """"description":{"type":"string","maxLength":2000}},"required":["title","start"]}""",
            ),
            stub(
                ToolNames.CREATE_NOTE,
                "Save a short note for the user on the phone.",
                """{"type":"object","properties":{"title":{"type":"string","maxLength":200},""" +
                    """"body":{"type":"string","minLength":1,"maxLength":5000}},"required":["body"]}""",
            ),
            stub(
                ToolNames.OPEN_APP,
                "Open an installed app on the phone by its name, e.g. \"Spotify\" or \"camera\".",
                """{"type":"object","properties":{"app_name":{"type":"string","minLength":1,"maxLength":100}},"required":["app_name"]}""",
            ),
            stub(
                ToolNames.LIST_NOTES,
                "List the notes the user saved on the phone (newest first), optionally only ones containing `query`.",
                """{"type":"object","properties":{"query":{"type":"string","maxLength":100},""" +
                    """"limit":{"type":"integer","minimum":1,"maximum":50,"default":10},""" +
                    """"offset":{"type":"integer","minimum":0,"default":0}},"required":[]}""",
                confirm = false,
            ),
            stub(
                ToolNames.LIST_REMINDERS,
                "List the user's upcoming reminders (soonest first): text, next time, repeat rule, " +
                    "and ids for edit_reminder / cancel_reminder.",
                """{"type":"object","properties":{},"required":[]}""",
                confirm = false,
            ),
            stub(
                ToolNames.CANCEL_REMINDER,
                "Cancel one of the user's reminders, by `id` (preferred, from list_reminders) " +
                    "or by matching its `text` and/or time `at`. " +
                    "For a repeating reminder, `scope` \"next\" skips only the next one; \"all\" cancels every future one.",
                """{"type":"object","properties":{"id":{"type":"string"},""" +
                    """"text":{"type":"string","maxLength":500,"description":"Words from the reminder, e.g. \"call mom\""},""" +
                    """"at":{"type":"string","description":"ISO-8601 local date-time of the reminder"},""" +
                    """"scope":{"type":"string","enum":["next","all"],"default":"all",""" +
                    """"description":"Repeating reminders: next = skip just the next one, """ +
                    """all = cancel every future one"}},"required":[]}""",
            ),
            stub(
                ToolNames.DELETE_NOTE,
                "Delete one of the user's saved notes by its `id` (preferred, from list_notes) or by `text` from its title or body. " +
                    "Asks the user first.",
                """{"type":"object","properties":{"id":{"type":"string","minLength":1,"description":"The note's id from list_notes"},""" +
                    """"text":{"type":"string","maxLength":200,""" +
                    """"description":"Words from the note's title or body, e.g. \"groceries\""}},""" +
                    """"required":[]}""",
            ),
            stub(
                ToolNames.GET_APP,
                "Offer to open the Play Store page of an app the user needs but doesn't have installed, e.g. \"WhatsApp\". " +
                    "Nothing is installed automatically; the user installs it in the Play Store.",
                """{"type":"object","properties":{"app_name":{"type":"string","minLength":1,"maxLength":100},""" +
                    """"package":{"type":"string","maxLength":150,""" +
                    """"description":"Android package name, if known"}},"required":["app_name"]}""",
            ),
            stub(
                ToolNames.EDIT_REMINDER,
                "Change one of the user's reminders by `id` (from list_reminders): its `text`, its time (`at` ISO-8601 local, or " +
                    "`in_minutes`) and/or `repeat`. Leave out what stays the same; `repeat: null` stops it repeating.",
                """{"type":"object","properties":{""" +
                    """"id":{"type":"string","description":"The reminder's id from list_reminders"},""" +
                    """"text":{"type":"string","minLength":1,"maxLength":500,"description":"New text; omit to keep it"},""" +
                    """"at":{"type":"string",""" +
                    """"description":"New ISO-8601 local date-time, e.g. 2026-10-31T09:00; omit to keep the time"},""" +
                    """"in_minutes":{"type":"integer","minimum":1,"maximum":525600,""" +
                    """"description":"New time as minutes from now; use instead of at"},""" +
                    """"repeat":{"anyOf":[""" + REPEAT_SCHEMA + """,{"type":"null"}],""" +
                    """"description":"New repeat rule; null stops repeating; omit to keep it"}},""" +
                    """"required":["id"],"additionalProperties":false}""",
            ),
        )

    private fun stub(
        name: String,
        description: String,
        schema: String,
        confirm: Boolean = true,
    ): CompanionTool =
        object : CompanionTool {
            override val name = name
            override val description = description
            override val parametersJsonSchema = schema
            override val requiresConfirmation = confirm

            override suspend fun invoke(argsJson: String): ToolResult = ToolResult.success("dry-run: $name was not started")
        }

    private const val REPEAT_SCHEMA =
        """{"type":"object","description":"Optional: makes the reminder repeat. Omit for a one-time reminder.",""" +
            """"properties":{""" +
            """"freq":{"type":"string","enum":["daily","weekdays","weekly","monthly"],""" +
            """"description":"weekdays = Monday to Friday; monthly = same day each month (31st -> last day of shorter months)"},""" +
            """"interval":{"type":"integer","minimum":1,"maximum":365,""" +
            """"description":"Optional, default 1: every N days/weeks/months, e.g. 2 = every other day; """ +
            """max 365 daily, 52 weekly, 12 monthly; weekdays only 1"},""" +
            """"days":{"type":"array","items":{"type":"string","enum":["MON","TUE","WED","THU","FRI","SAT","SUN"]},""" +
            """"minItems":1,"uniqueItems":true,"description":"weekly only; default: the weekday of the first reminder"},""" +
            """"until":{"type":"string","format":"date","description":"Optional last date (inclusive), YYYY-MM-DD"},""" +
            """"count":{"type":"integer","minimum":1,"maximum":1000,""" +
            """"description":"Optional total number of reminders, including the first"}""" +
            """},"required":["freq"],"additionalProperties":false}"""

    private val SET_REMINDER_SCHEMA =
        """{"type":"object","properties":{""" +
            """"text":{"type":"string","minLength":1,"maxLength":500,"description":"What to remind the user about, e.g. \"call mom\""},""" +
            """"at":{"type":"string","description":"ISO-8601 local date-time, e.g. 2026-10-25T17:00 """ +
            """(device time zone); offsets also accepted"},""" +
            """"in_minutes":{"type":"integer","minimum":1,"maximum":525600,"description":"Minutes from now; use instead of at"},""" +
            """"repeat":""" + REPEAT_SCHEMA +
            """},"required":["text"]}"""
}
