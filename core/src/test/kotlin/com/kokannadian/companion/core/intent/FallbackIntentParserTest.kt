package com.kokannadian.companion.core.intent

import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

/** Exact args (resolved dates included) and the conservative nulls. Eval clock: Monday 2026-11-16 12:00 America/Regina. */
class FallbackIntentParserTest {
    private val zone = ZoneId.of("America/Regina")
    private val clock = Clock.fixed(LocalDateTime.of(2026, 11, 16, 12, 0).atZone(zone).toInstant(), zone)
    private val parser = FallbackIntentParser(clock, zone)

    private fun assertCall(
        text: String,
        tool: String,
        argsJson: String,
    ) {
        val call = parser.parse(text)
        assertEquals(text, tool, call?.name)
        assertEquals(text, argsJson, call?.argsJson)
    }

    private fun assertNone(text: String) = assertNull(text, parser.parse(text))

    @Test fun `reminders resolve against the supplied clock`() {
        assertCall(
            "can you ping me in 10 minutes to take the lasagna out",
            ToolNames.SET_REMINDER,
            """{"text":"take the lasagna out","in_minutes":10}""",
        )
        assertCall(
            "in half an hour can you let me know the cookies are done",
            ToolNames.SET_REMINDER,
            """{"text":"the cookies are done","in_minutes":30}""",
        )
        assertCall(
            "I don't want to forget to call mom at 6 tonight",
            ToolNames.SET_REMINDER,
            """{"text":"call mom","at":"2026-11-16T18:00"}""",
        )
        assertCall(
            "nudge me tomorrow morning at 8 to take the bins out",
            ToolNames.SET_REMINDER,
            """{"text":"take the bins out","at":"2026-11-17T08:00"}""",
        )
        // Friday after Monday 2026-11-16; a bare 2 on another day is 2 pm.
        assertCall(
            "this friday at 2, just a heads up about the dentist",
            ToolNames.SET_REMINDER,
            """{"text":"the dentist","at":"2026-11-20T14:00"}""",
        )
        // "at 9" with no day at noon: 9 am has passed, so the next one is 9 pm today.
        assertCall("remind me at 9 to lock up", ToolNames.SET_REMINDER, """{"text":"lock up","at":"2026-11-16T21:00"}""")
    }

    @Test fun `repeating reminders emit typed repeat and the first upcoming occurrence`() {
        assertCall(
            "every morning at 7 I need a nudge to take my vitamins",
            ToolNames.SET_REMINDER,
            """{"text":"take my vitamins","at":"2026-11-17T07:00","repeat":{"freq":"daily"}}""",
        )
        assertCall(
            "weekdays at 8:30 can you ping me to leave for the bus",
            ToolNames.SET_REMINDER,
            """{"text":"leave for the bus","at":"2026-11-17T08:30","repeat":{"freq":"weekdays"}}""",
        )
        // Today is Monday and 6 pm is still ahead: the first one is today.
        assertCall(
            "every Monday at 6pm, I need a heads up about laundry",
            ToolNames.SET_REMINDER,
            """{"text":"laundry","at":"2026-11-16T18:00","repeat":{"freq":"weekly","days":["MON"]}}""",
        )
        assertCall(
            "once a week on sunday at 10, check in about meal prep",
            ToolNames.SET_REMINDER,
            """{"text":"meal prep","at":"2026-11-22T10:00","repeat":{"freq":"weekly","days":["SUN"]}}""",
        )
        assertCall(
            "every tuesday and thursday at 5pm remind me to stretch",
            ToolNames.SET_REMINDER,
            """{"text":"stretch","at":"2026-11-17T17:00","repeat":{"freq":"weekly","days":["TUE","THU"]}}""",
        )
    }

    @Test fun `alarms timers notes and apps`() {
        assertCall("could you make sure I'm up at quarter past 6", ToolNames.SET_ALARM, """{"hour":6,"minute":15}""")
        assertCall("alaram for 7 am would be great", ToolNames.SET_ALARM, """{"hour":7,"minute":0}""")
        assertCall("give me 10 minutes on the clock for the pasta", ToolNames.START_TIMER, """{"seconds":600,"label":"pasta"}""")
        assertCall("put 1 hour 15 minutes on the clock", ToolNames.START_TIMER, """{"seconds":4500}""")
        assertCall("two minutes and then tell me", ToolNames.START_TIMER, """{"seconds":120}""")
        assertCall("keep this somewhere: Priya's birthday is in June", ToolNames.CREATE_NOTE, """{"body":"Priya's birthday is in June"}""")
        assertCall("the library books note can go", ToolNames.DELETE_NOTE, """{"text":"library books"}""")
        assertCall("could you hop into spoitfy", ToolNames.OPEN_APP, """{"app_name":"Spotify"}""")
        assertCall("open the Libby app", ToolNames.OPEN_APP, """{"app_name":"Libby"}""")
    }

    @Test fun `calendar events resolve weekdays relative dates ranges and durations`() {
        assertCall(
            "block out Thursday evening from 7 to 9 for the concert at the library",
            ToolNames.ADD_CALENDAR_EVENT,
            """{"title":"concert","start":"2026-11-19T19:00","end":"2026-11-19T21:00","location":"the library"}""",
        )
        assertCall(
            "I need an hour for tax paperwork tomorrow at 4",
            ToolNames.ADD_CALENDAR_EVENT,
            """{"title":"tax paperwork","start":"2026-11-17T16:00","end":"2026-11-17T17:00"}""",
        )
        assertCall(
            "can you slot in a dentist visit this coming Tuesday at 2:30",
            ToolNames.ADD_CALENDAR_EVENT,
            """{"title":"dentist visit","start":"2026-11-17T14:30"}""",
        )
        assertCall(
            "can you slot lunch with Sam in for tomorrow at noon",
            ToolNames.ADD_CALENDAR_EVENT,
            """{"title":"lunch with Sam","start":"2026-11-17T12:00"}""",
        )
    }

    @Test fun `ambiguous or incomplete requests return null`() {
        assertNone("set an alarm for 7") // am or pm?
        assertNone("remind me next friday at 2 to call the bank") // this week's or next week's Friday?
        assertNone("remind me monday at 3 to pay rent") // today is Monday: today or next week?
        assertNone("remind me tomorrow to call the bank") // no time of day
        assertNone("remind me in 10 minutes") // nothing to remind about
        assertNone("remind me every other day at 9 to water the plants") // unsupported repeat
        assertNone("remind me in 2 days to renew the passport") // in_minutes only, no guessing
        assertNone("set a timer for 2 days")
        assertNone("open the door")
        assertNone("add lunch to my calendar") // no day or time
        assertNone("remind me in 5 minutes to stand up and set an alarm for 6am") // two tools
    }

    @Test fun `questions narratives and negations return null`() {
        assertNone("I set an alarm yesterday and slept through it")
        assertNone("my alarm goes off at 6 every day and I hate it")
        assertNone("what's on my calendar tomorrow")
        assertNone("do you remember my mom's name")
        assertNone("don't remind me about the dentist in 10 minutes")
        assertNone("never mind, don't set the alarm for 7am")
        assertNone("he told me to remind him at 5")
        assertNone("I want to look at the stars tonight")
        assertNone("save that thought for later")
        assertNone("let me know what you think")
    }

    @Test fun `the supplied zone wins over the clock zone`() {
        val utcClock = Clock.fixed(LocalDateTime.of(2026, 11, 16, 18, 0).atZone(ZoneId.of("UTC")).toInstant(), ZoneId.of("UTC"))
        val p = FallbackIntentParser(utcClock, zone) // 18:00 UTC is 12:00 in Regina
        assertEquals("""{"text":"call mom","at":"2026-11-16T18:00"}""", p.parse("remind me at 6 tonight to call mom")?.argsJson)
    }

    @Test fun `json strings are escaped`() {
        assertEquals(
            """{"body":"the code is \"7\\8\" ok"}""",
            parser.parse("""keep this for me: the code is "7\8" ok""")?.argsJson,
        )
        assertEquals(
            """{"a":[1,"x"],"b":{"c":true}}""",
            FallbackIntentParser.json(linkedMapOf("a" to listOf(1, "x"), "b" to mapOf("c" to true))),
        )
    }

    @Test fun `typo distance allows one swap or edit`() {
        assertEquals(1, FallbackIntentParser.osaDistance("spoitfy", "spotify"))
        assertEquals(3, FallbackIntentParser.osaDistance("spfy", "spotify"))
    }
}
