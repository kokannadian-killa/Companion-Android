package com.kokannadian.companion.core.intent

import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        assertNone("set an alarm for 30 minutes") // a duration with no "in" / "from now" (bare hours: FallbackAlarmNoAmPmDevTest)
        assertNone("remind me monday at 3 to pay rent") // today is Monday: today or next week?
        assertNone("remind me tomorrow to call the bank") // no time of day
        assertNone("remind me in 10 minutes") // nothing to remind about
        assertNone("remind me every other week at 9am to water the plants") // every other week on which day?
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

    private fun parserAt(
        y: Int,
        mo: Int,
        d: Int,
        h: Int = 12,
    ) = FallbackIntentParser(Clock.fixed(LocalDateTime.of(y, mo, d, h, 0).atZone(zone).toInstant(), zone), zone)

    private fun argsAt(
        p: FallbackIntentParser,
        text: String,
    ) = p.parse(text)?.argsJson

    @Test fun `in N days and weeks are dates that still need a time`() {
        assertCall(
            "remind me in 3 days at 9am to renew my library card",
            ToolNames.SET_REMINDER,
            """{"text":"renew my library card","at":"2026-11-19T09:00"}""",
        )
        assertCall(
            "in two weeks at 6pm, nudge me to book the vet",
            ToolNames.SET_REMINDER,
            """{"text":"book the vet","at":"2026-11-30T18:00"}""",
        )
        assertCall(
            "I've got a job interview in 2 weeks at 11am, can you add that",
            ToolNames.ADD_CALENDAR_EVENT,
            """{"title":"job interview","start":"2026-11-30T11:00"}""",
        )
        assertNone("remind me in 2 weeks to renew the passport") // a day with no time
        assertNone("remind me in a week or two at 9 to call the bank") // vague
        assertNone("remind me in a couple of days at 9 to call the bank")
        assertNone("remind me in 3 months at 9 to renew the passport") // months/years: not resolved
        assertNone("remind me in 400 days at 9 to renew the passport") // over a year
        assertNone("set an alarm for 7am in 3 days") // set_alarm has no date
    }

    @Test fun `next weekday is that day in the next Monday-to-Sunday week`() {
        // Monday 2026-11-16: next week is Mon 23 .. Sun 29.
        assertCall(
            "next friday at 2, remind me to pick up the cake",
            ToolNames.SET_REMINDER,
            """{"text":"pick up the cake","at":"2026-11-27T14:00"}""",
        )
        assertCall(
            "next monday at 9am remind me to call the bank",
            ToolNames.SET_REMINDER,
            """{"text":"call the bank","at":"2026-11-23T09:00"}""",
        )
        // Thursday 2026-11-19: "next tuesday" is the 24th, "next friday" the 27th (not tomorrow).
        val thu = parserAt(2026, 11, 19)
        assertEquals("""{"text":"call the bank","at":"2026-11-24T16:00"}""", argsAt(thu, "next tuesday at 4pm remind me to call the bank"))
        assertEquals("""{"text":"call the bank","at":"2026-11-27T16:00"}""", argsAt(thu, "next friday at 4pm remind me to call the bank"))
        // Sunday-start calendars disagree whenever today or the named day is a Sunday.
        assertNone("next sunday at 10am remind me to call grandma")
        assertNull(argsAt(parserAt(2026, 11, 22), "next monday at 10am remind me to call grandma"))
        assertNull(argsAt(parserAt(2026, 11, 22), "next friday at 10am remind me to call grandma"))
        assertNone("next week at 9am remind me to call mom") // which day?
    }

    @Test fun `this weekday is the one in the current week on or after today`() {
        assertCall(
            "this thursday at 7pm remind me to bring snacks",
            ToolNames.SET_REMINDER,
            """{"text":"bring snacks","at":"2026-11-19T19:00"}""",
        )
        // Today's own name with "this": today, if the time is still ahead.
        assertCall(
            "this monday at 5pm remind me to call grandma",
            ToolNames.SET_REMINDER,
            """{"text":"call grandma","at":"2026-11-16T17:00"}""",
        )
        assertNone("this monday at 9am remind me to call grandma") // 9 am today has passed
        assertNone("remind me monday at 5pm to call grandma") // bare name of today: today or next week?
        // Wednesday 2026-11-18: Monday of this week is past.
        assertNull(argsAt(parserAt(2026, 11, 18), "this monday at 5pm remind me to call grandma"))
        assertEquals(
            """{"text":"call grandma","at":"2026-11-22T17:00"}""",
            argsAt(parserAt(2026, 11, 18), "this sunday at 5pm remind me to call grandma"),
        )
    }

    @Test fun `weekends repeat weekly on saturday and sunday, one weekend stays null`() {
        assertCall(
            "every weekend at 10am remind me to call my sister",
            ToolNames.SET_REMINDER,
            """{"text":"call my sister","at":"2026-11-21T10:00","repeat":{"freq":"weekly","days":["SAT","SUN"]}}""",
        )
        assertNone("this weekend at 10am remind me to clean the garage") // Saturday or Sunday?
        assertNone("remind me next weekend at 10am to clean the garage")
        assertNone("add yoga to my calendar every weekend at 9am") // add_calendar_event has no recurrence
    }

    @Test fun `monthly on a day number anchors on a real date of that day`() {
        assertCall(
            "on the 1st of every month at 9am remind me to pay rent",
            ToolNames.SET_REMINDER,
            """{"text":"pay rent","at":"2026-12-01T09:00","repeat":{"freq":"monthly"}}""",
        )
        assertCall(
            "monthly on the 20th at 10, remind me to water the cactus",
            ToolNames.SET_REMINDER,
            """{"text":"water the cactus","at":"2026-11-20T10:00","repeat":{"freq":"monthly"}}""",
        )
        // Today is the 16th at noon: 9 am has passed (next month), 6 pm has not (today).
        assertCall(
            "on the 16th of every month at 9am remind me to pay rent",
            ToolNames.SET_REMINDER,
            """{"text":"pay rent","at":"2026-12-16T09:00","repeat":{"freq":"monthly"}}""",
        )
        assertCall(
            "on the 16th of every month at 6pm remind me to pay rent",
            ToolNames.SET_REMINDER,
            """{"text":"pay rent","at":"2026-11-16T18:00","repeat":{"freq":"monthly"}}""",
        )
        // 29th-31st: fine when the first month has that day (the tool clamps later short months to their last day) ...
        assertCall(
            "on the 30th of every month at 9am remind me to pay rent",
            ToolNames.SET_REMINDER,
            """{"text":"pay rent","at":"2026-11-30T09:00","repeat":{"freq":"monthly"}}""",
        )
        assertEquals(
            """{"text":"pay rent","at":"2026-12-31T09:00","repeat":{"freq":"monthly"}}""",
            argsAt(parserAt(2026, 12, 1), "on the 31st of every month at 9am remind me to pay rent"),
        )
        // ... but null when it doesn't: November has no 31st (skip November, or anchor on the 30th?), nor February a 30th.
        assertNone("on the 31st of every month at 9am remind me to pay rent")
        assertNull(argsAt(parserAt(2027, 1, 31), "on the 30th of every month at 9am remind me to pay rent"))
        assertNone("every month at 9am remind me to pay rent") // which day?
        assertNone("remind me on the 15th at 9am to pay rent") // a one-off day number: which month?
        assertNone("on the 32nd of every month at 9am remind me to pay rent")
    }

    @Test fun `every other day and every N days emit a daily interval`() {
        assertCall(
            "remind me every other day at 9am to water the plants",
            ToolNames.SET_REMINDER,
            """{"text":"water the plants","at":"2026-11-17T09:00","repeat":{"freq":"daily","interval":2}}""",
        )
        assertCall(
            "every 3 days at 8pm remind me to change the cat litter",
            ToolNames.SET_REMINDER,
            """{"text":"change the cat litter","at":"2026-11-16T20:00","repeat":{"freq":"daily","interval":3}}""",
        )
        assertCall(
            "remind me every second day at 7am to stretch",
            ToolNames.SET_REMINDER,
            """{"text":"stretch","at":"2026-11-17T07:00","repeat":{"freq":"daily","interval":2}}""",
        )
        assertCall(
            "remind me every third day at 6pm to check the tomatoes",
            ToolNames.SET_REMINDER,
            """{"text":"check the tomatoes","at":"2026-11-16T18:00","repeat":{"freq":"daily","interval":3}}""",
        )
        assertCall(
            "remind me every two days at 9am to water the ferns",
            ToolNames.SET_REMINDER,
            """{"text":"water the ferns","at":"2026-11-17T09:00","repeat":{"freq":"daily","interval":2}}""",
        )
        assertCall(
            "remind me every other day in the morning at 8 to take my vitamins",
            ToolNames.SET_REMINDER,
            """{"text":"take my vitamins","at":"2026-11-17T08:00","repeat":{"freq":"daily","interval":2}}""",
        )
    }

    @Test fun `every N weeks needs named days and emits a weekly interval`() {
        assertCall(
            "remind me every 2 weeks on monday at 9am to take out the recycling",
            ToolNames.SET_REMINDER,
            """{"text":"take out the recycling","at":"2026-11-23T09:00","repeat":{"freq":"weekly","interval":2,"days":["MON"]}}""",
        )
        assertCall(
            "every other week on tuesday at 6pm remind me to call grandma",
            ToolNames.SET_REMINDER,
            """{"text":"call grandma","at":"2026-11-17T18:00","repeat":{"freq":"weekly","interval":2,"days":["TUE"]}}""",
        )
        assertCall(
            "remind me every other friday at 5pm to submit my timesheet",
            ToolNames.SET_REMINDER,
            """{"text":"submit my timesheet","at":"2026-11-20T17:00","repeat":{"freq":"weekly","interval":2,"days":["FRI"]}}""",
        )
        assertCall(
            "remind me on mondays every other week at 8am to back up the laptop",
            ToolNames.SET_REMINDER,
            """{"text":"back up the laptop","at":"2026-11-23T08:00","repeat":{"freq":"weekly","interval":2,"days":["MON"]}}""",
        )
        assertCall(
            "remind me fortnightly on thursdays at 7pm to clean the fridge",
            ToolNames.SET_REMINDER,
            """{"text":"clean the fridge","at":"2026-11-19T19:00","repeat":{"freq":"weekly","interval":2,"days":["THU"]}}""",
        )
        assertCall(
            "remind me every 2 weeks on monday and thursday at 9am to water the garden",
            ToolNames.SET_REMINDER,
            """{"text":"water the garden","at":"2026-11-19T09:00","repeat":{"freq":"weekly","interval":2,"days":["MON","THU"]}}""",
        )
    }

    @Test fun `ambiguous or out of range intervals stay null`() {
        assertNone("remind me every other week at 9am to call grandma") // which weekday?
        assertNone("remind me every 2 weeks at 9am to pay the sitter")
        assertNone("remind me every second monday at 9am to book the meeting room") // or the 2nd Monday of the month?
        assertNone("remind me biweekly on friday at 5pm to pay the sitter") // twice a week or every two weeks?
        assertNone("remind me every couple of days at 9am to water the plants")
        assertNone("every other month on the 1st at 9am remind me to change the filter") // not emitted (yet)
        assertNone("remind me every 1 day at 9am to drink water")
        assertNone("remind me every 400 days at 9am to renew it") // over 365
        assertNone("remind me every 60 weeks on monday at 9am to renew it") // over 52
        assertNone("remind me every 3 day at 9am to stretch")
        assertNone("remind me every other day and every sunday at 9am to water the plants") // two repeats
        assertNone("remind me every other day to water the plants") // no time
        assertNone("set an alarm every other day at 7am") // alarms don't repeat here
        assertNone("add yoga to my calendar every other monday at 6pm") // calendar has no recurrence
        assertNone("every other day I feel tired")
        assertNone("I go running every 2 days at 7am")
    }

    @Test
    fun `negation guard declines a request but keeps real reminder phrasing`() {
        listOf(
            "don't remind me to water the cactus tonight",
            "do not remind me about the oil change",
            "dont remind me to email the landlord",
            "never remind me to check the attic",
            "no need to remind me about the potluck",
            "stop reminding me about the library fine",
            "quit reminding me to stretch at lunch",
            "never mind",
            "please don't set a reminder for the meeting",
            "do not set an alarm for 5 am",
        ).forEach(::assertNone)

        fun assertReminderMentions(
            text: String,
            token: String,
        ) {
            val call = parser.parse(text)
            assertEquals(text, ToolNames.SET_REMINDER, call?.name)
            assertTrue(text + " " + call?.argsJson, call?.argsJson?.contains(token, ignoreCase = true) == true)
        }
        assertReminderMentions("remind me not to forget the casserole at 6pm", "casserole")
        // CommandNegation must leave this undeclined, but this parser has no reminder cue
        // for "don't forget to remind me …" (it does for "I don't want to forget" and
        // "don't let me forget"). Do not invent a new cue just for this test.
        assertFalse(
            "don't forget to remind me to submit the timesheet at 4pm",
            CommandNegation.isDeclined("don't forget to remind me to submit the timesheet at 4pm"),
        )
        assertReminderMentions("I don't want to forget to call the clinic at 3pm", "clinic")
        assertReminderMentions("don't let me forget to put the bins out at 7pm", "bins")
    }
}
