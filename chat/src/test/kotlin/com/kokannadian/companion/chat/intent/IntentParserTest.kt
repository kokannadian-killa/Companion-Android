package com.kokannadian.companion.chat.intent

import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDateTime

class IntentParserTest {
    /** Thursday 2026-10-29 14:00 local. */
    private val parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) }

    private fun tool(
        text: String,
        name: String,
    ): Map<String, Any?> {
        val i = parser.parse(text)
        if (i !is Intent.Tool) fail("\"$text\" -> $i, expected $name")
        i as Intent.Tool
        assertEquals("tool for \"$text\"", name, i.toolName)
        return i.args
    }

    private fun reminder(text: String): Intent.Tool {
        val i = parser.parse(text)
        if (i !is Intent.Tool) fail("\"$text\" -> $i, expected ${ToolNames.SET_REMINDER}")
        i as Intent.Tool
        assertEquals("tool for \"$text\"", ToolNames.SET_REMINDER, i.toolName)
        return i
    }

    private fun num(v: Any?) = (v as Number).toLong()

    // ---- positives ----------------------------------------------------------------------------

    @Test fun timers() {
        assertEquals(300L, num(tool("set a timer for 5 minutes", ToolNames.START_TIMER)["seconds"]))
        assertEquals(5400L, num(tool("Start a 1 hour 30 minute timer", ToolNames.START_TIMER)["seconds"]))
        assertEquals(90L, num(tool("timer 90 seconds", ToolNames.START_TIMER)["seconds"]))
        val pasta = tool("hey, can you set a 10 min timer for pasta please", ToolNames.START_TIMER)
        assertEquals(600L, num(pasta["seconds"]))
        assertEquals("pasta", pasta["label"])
    }

    @Test fun alarms() {
        val a = tool("set an alarm for 7am", ToolNames.SET_ALARM)
        assertEquals(7L, num(a["hour"]))
        assertEquals(0L, num(a["minute"]))
        val b = tool("wake me up at 6:45", ToolNames.SET_ALARM)
        assertEquals(6L, num(b["hour"]))
        assertEquals(45L, num(b["minute"]))
        val c = tool("Set alarm 5:30 pm called gym", ToolNames.SET_ALARM)
        assertEquals(17L, num(c["hour"]))
        assertEquals(30L, num(c["minute"]))
        assertEquals("gym", c["label"])
        val d = tool("alarm at 22:15", ToolNames.SET_ALARM)
        assertEquals(22L, num(d["hour"]))
        assertEquals(15L, num(d["minute"]))
    }

    @Test fun reminders() {
        val a = tool("remind me to call mom at 6 pm", ToolNames.SET_REMINDER)
        assertEquals("call mom", a["text"])
        assertEquals("2026-10-29T18:00", a["at"])
        val b = tool("Remind me to take the bins out tomorrow at 8am", ToolNames.SET_REMINDER)
        assertEquals("take the bins out", b["text"])
        assertEquals("2026-10-30T08:00", b["at"])
        val c = tool("remind me in 20 minutes to check the oven", ToolNames.SET_REMINDER)
        assertEquals("check the oven", c["text"])
        assertEquals("2026-10-29T14:20", c["at"])
        // 9am has already passed today -> tomorrow
        val d = tool("please remind me to stretch at 9am", ToolNames.SET_REMINDER)
        assertEquals("2026-10-30T09:00", d["at"])
        val e = tool("remind me on Monday at 10 to pay rent", ToolNames.SET_REMINDER)
        assertEquals("pay rent", e["text"])
        assertEquals("2026-11-02T10:00", e["at"])
        // One-time reminders must not grow a repeat key.
        listOf(a, b, c, d, e).forEach {
            assertEquals("${it["text"]} must not emit repeat", null, it["repeat"])
        }
    }

    @Test fun repeatingReminders() {
        val daily = reminder("remind me every day at 9pm to take my pills")
        assertEquals("take my pills", daily.args["text"])
        assertEquals("2026-10-29T21:00", daily.args["at"])
        assertEquals(mapOf("freq" to "daily"), daily.args["repeat"])
        assertEquals(
            """{"text":"take my pills","at":"2026-10-29T21:00","repeat":{"freq":"daily"}}""",
            daily.argsJson,
        )

        val dailyWord = reminder("remind me daily at 9pm to take my pills")
        assertEquals("take my pills", dailyWord.args["text"])
        assertEquals(mapOf("freq" to "daily"), dailyWord.args["repeat"])

        val everyday = reminder("remind me everyday at 9pm to take my pills")
        assertEquals("take my pills", everyday.args["text"])
        assertEquals(mapOf("freq" to "daily"), everyday.args["repeat"])

        val weekdays = reminder("remind me every weekday at 8am to take the train")
        assertEquals("take the train", weekdays.args["text"])
        assertEquals("2026-10-30T08:00", weekdays.args["at"])
        assertEquals(mapOf("freq" to "weekdays"), weekdays.args["repeat"])
        assertEquals(
            """{"text":"take the train","at":"2026-10-30T08:00","repeat":{"freq":"weekdays"}}""",
            weekdays.argsJson,
        )

        val monday = reminder("remind me every Monday at 10 to pay rent")
        assertEquals("pay rent", monday.args["text"])
        assertEquals("2026-11-02T10:00", monday.args["at"])
        assertEquals(mapOf("freq" to "weekly", "days" to listOf("MON")), monday.args["repeat"])
        assertEquals(
            """{"text":"pay rent","at":"2026-11-02T10:00","repeat":{"freq":"weekly","days":["MON"]}}""",
            monday.argsJson,
        )

        val friday = reminder("remind me every Friday at 4pm to submit hours")
        assertEquals("submit hours", friday.args["text"])
        assertEquals("2026-10-30T16:00", friday.args["at"])
        assertEquals(mapOf("freq" to "weekly", "days" to listOf("FRI")), friday.args["repeat"])

        val weekly = reminder("remind me weekly at 9pm to water the plants")
        assertEquals("water the plants", weekly.args["text"])
        assertEquals("2026-10-29T21:00", weekly.args["at"])
        assertEquals(mapOf("freq" to "weekly"), weekly.args["repeat"])
        assertEquals(
            """{"text":"water the plants","at":"2026-10-29T21:00","repeat":{"freq":"weekly"}}""",
            weekly.argsJson,
        )

        val everyWeek = reminder("remind me every week at 9pm to water the plants")
        assertEquals("water the plants", everyWeek.args["text"])
        assertEquals(mapOf("freq" to "weekly"), everyWeek.args["repeat"])
    }

    @Test fun nonScheduleEveryDoesNotRepeat() {
        val cases =
            listOf(
                "remind me every time I leave the house at 6pm to lock the door",
                "remind me every now and then at 6pm to stretch",
                "remind me every so often at 6pm to stretch",
                "remind me every once in a while at 6pm to stretch",
                "remind me every other day at 9pm to take pills",
                "remind me to review every invoice at 5pm",
                "remind me about the daily briefing at 9am",
                "remind me about the weekly report at 5pm",
            )
        for (text in cases) {
            val args = tool(text, ToolNames.SET_REMINDER)
            assertEquals("\"$text\" must not emit repeat: $args", null, args["repeat"])
        }
    }

    @Test fun calendar() {
        val a = tool("add dentist to my calendar tomorrow at 3pm", ToolNames.ADD_CALENDAR_EVENT)
        assertEquals("dentist", (a["title"] as String).lowercase())
        assertEquals("2026-10-30T15:00", a["start"])
        val b = tool("schedule a meeting with Sam on Friday at 10am for 2 hours", ToolNames.ADD_CALENDAR_EVENT)
        assertTrue(b["title"].toString(), (b["title"] as String).contains("Sam"))
        assertEquals("2026-10-30T10:00", b["start"])
        assertEquals("2026-10-30T12:00", b["end"])
    }

    @Test fun notes() {
        assertEquals("buy oat milk", tool("take a note: buy oat milk", ToolNames.CREATE_NOTE)["body"])
        assertEquals(
            "the wifi password is on the fridge",
            tool("note to self the wifi password is on the fridge", ToolNames.CREATE_NOTE)["body"],
        )
        val t = tool("create a note called Gift ideas: scarf, book", ToolNames.CREATE_NOTE)
        assertEquals("Gift ideas", t["title"])
        assertEquals("scarf, book", t["body"])
    }

    @Test fun openApp() {
        assertEquals("Spotify", tool("open Spotify", ToolNames.OPEN_APP)["app_name"])
        assertEquals(
            "Google Maps",
            tool(
                "could you launch google maps",
                ToolNames.OPEN_APP,
            )["app_name"].toString().split(' ').joinToString(" ") {
                it.replaceFirstChar(Char::uppercase)
            },
        )
    }

    @Test fun listAndCancel() {
        listOf(
            "what are my reminders?",
            "What reminders do I have?",
            "show my reminders",
            "show me my upcoming reminders",
            "list reminders",
            "can you tell me my reminders please",
            "do I have any reminders today?",
            "my reminders",
        ).forEach { tool(it, ToolNames.LIST_REMINDERS) }
        listOf("show my notes", "what are my notes?", "read me my notes", "list notes", "what notes do I have?")
            .forEach { assertEquals(it, null, tool(it, ToolNames.LIST_NOTES)["query"]) }
        assertEquals("groceries", tool("show my notes about groceries", ToolNames.LIST_NOTES)["query"])
        assertEquals("rent", tool("do I have any notes about rent?", ToolNames.LIST_NOTES)["query"])
        assertEquals("dentist", tool("cancel the dentist reminder", ToolNames.CANCEL_REMINDER)["text"])
        assertEquals("call mom", tool("delete my reminder to call mom", ToolNames.CANCEL_REMINDER)["text"])
        assertEquals("dentist", tool("please remove the reminder about the dentist", ToolNames.CANCEL_REMINDER)["text"])
        assertEquals("gym", tool("don't remind me about the gym", ToolNames.CANCEL_REMINDER)["text"])
        val bare = parser.parse("cancel my reminder")
        assertTrue("$bare", bare is Intent.NeedsDetail && bare.toolName == ToolNames.CANCEL_REMINDER)
        // Setting a reminder still parses as set_reminder, and chat about notes/reminders falls through.
        tool("remind me to call mom at 6pm", ToolNames.SET_REMINDER)
        listOf(
            "my notes from class were a mess",
            "I keep forgetting my reminders",
            "what's the point of reminders?",
            "reminders are annoying",
        ).forEach { assertEquals("\"$it\" should fall through", Intent.Unrecognised, parser.parse(it)) }
    }

    // ---- missing details ----------------------------------------------------------------------

    @Test fun needsDetail() {
        assertTrue(parser.parse("set a timer") is Intent.NeedsDetail)
        assertTrue(parser.parse("remind me to call mom") is Intent.NeedsDetail)
        assertTrue(parser.parse("set an alarm") is Intent.NeedsDetail)
    }

    // ---- negatives: must fall through to the LLM ---------------------------------------------

    @Test fun negativesFallThrough() {
        listOf(
            "hi, how was your day?",
            "I set an alarm yesterday and slept through it",
            "what time is it?",
            "remind me what we talked about",
            "When is my dentist appointment?",
            "open the door, please, I'm kidding",
            "the timer on my oven is broken",
            "I need to note how tired I am lately",
            "Do you like opening presents?",
            "my calendar is so full this week",
            "tell me a joke",
            "",
        ).forEach { assertEquals("\"$it\" should fall through", Intent.Unrecognised, parser.parse(it)) }
    }

    // K6: deleting one note by typing (delete_note by `text`; the tool binds the card to that one note).
    @Test fun deleteANoteByTyping() {
        mapOf(
            "delete my note about groceries" to "groceries",
            "please remove the note called gift ideas" to "gift ideas",
            "delete note titled wifi password" to "wifi password",
            "delete the groceries note" to "groceries",
            "get rid of my shopping list note" to "shopping list",
            "throw away the note that says buy milk" to "buy milk",
            "delete the note: plumber" to "plumber",
            "delete the note \"Gift Ideas\"" to "Gift Ideas",
            "can you erase my note about the dentist?" to "dentist",
        ).forEach { (text, query) -> assertEquals(text, mapOf("text" to query), tool(text, ToolNames.DELETE_NOTE)) }
        listOf("delete a note", "remove one of my notes", "delete my notes", "delete that note").forEach {
            val bare = parser.parse(it)
            assertTrue("$it -> $bare", bare is Intent.NeedsDetail && bare.toolName == ToolNames.DELETE_NOTE)
        }
        // Reminders, saving a note and chat about deleting stay what they were.
        assertEquals("dentist", tool("delete the dentist reminder", ToolNames.CANCEL_REMINDER)["text"])
        assertEquals("delete the old photos", tool("take a note: delete the old photos", ToolNames.CREATE_NOTE)["body"])
        listOf("delete all my notes", "how do I delete a note?", "I deleted my note by accident").forEach {
            val i = parser.parse(it)
            assertTrue("\"$it\" must not delete a note: $i", !(i is Intent.Tool && i.toolName == ToolNames.DELETE_NOTE))
        }
    }
}
