package com.kokannadian.companion.chat.m2

import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolAccuracyScorerTest {
    @Test
    fun `text matching is tolerant and token-based`() {
        assertTrue(ToolAccuracyScorer.textMatches("call mom", "please call your mom"))
        assertTrue(ToolAccuracyScorer.textMatches("Call Mom", "call mom!"))
        assertFalse(ToolAccuracyScorer.textMatches("call mom", "call dad"))
        assertEquals("spotify", ToolAccuracyScorer.canonicalizeApp("Spoitfy"))
        assertEquals("maps", ToolAccuracyScorer.canonicalizeApp("Google Maps"))
    }

    @Test
    fun `label at the start of a reminder and a mid-field typo alias still pass`() {
        val r =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "stretch", "in_minutes" to 20),
                ToolNames.SET_REMINDER,
                """{"text":"Stretch","in_minutes":20}""",
            )
        assertTrue(r.reason, r.pass)
    }

    @Test
    fun `duration reminder must use in_minutes not a bare at`() {
        val r =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "stretch", "in_minutes" to 20),
                ToolNames.SET_REMINDER,
                """{"text":"stretch","at":"2026-11-16T12:20"}""",
            )
        assertFalse(r.reason, r.pass)
        assertTrue(r.reason, r.reason.contains("in_minutes"))
    }

    @Test
    fun `relative at is resolved against the eval clock`() {
        // Bare weekday names still score as "that weekday" (any week). today/tomorrow stay exact
        // against the eval clock. "next Friday" / "in two weeks" are tested separately and are exact.
        val ok =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "dentist", "at_time" to "14:00", "at_day" to "friday"),
                ToolNames.SET_REMINDER,
                """{"text":"the dentist appointment","at":"2026-11-20T14:00"}""",
            )
        assertTrue(ok.reason, ok.pass)
        val nextWeekFriday =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "dentist", "at_time" to "14:00", "at_day" to "friday"),
                ToolNames.SET_REMINDER,
                """{"text":"dentist","at":"2026-11-27T14:00"}""",
            )
        assertTrue(nextWeekFriday.reason, nextWeekFriday.pass)
        val anotherFriday =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "dentist", "at_time" to "14:00", "at_day" to "friday"),
                ToolNames.SET_REMINDER,
                """{"text":"dentist","at":"2024-03-08T14:00"}""",
            )
        assertTrue(anotherFriday.reason, anotherFriday.pass)
        val badDay =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "dentist", "at_time" to "14:00", "at_day" to "friday"),
                ToolNames.SET_REMINDER,
                """{"text":"dentist","at":"2026-11-16T14:00"}""",
            )
        assertFalse(badDay.reason, badDay.pass)
        val todayOk =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "lock the back door", "at_time" to "21:00", "at_day" to "today"),
                ToolNames.SET_REMINDER,
                """{"text":"lock the back door","at":"2026-11-16T21:00:00-06:00"}""",
            )
        assertTrue(todayOk.reason, todayOk.pass)
        val todayWrongYear =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "lock the back door", "at_time" to "21:00", "at_day" to "today"),
                ToolNames.SET_REMINDER,
                """{"text":"lock the back door","at":"1999-01-02T21:00:00-06:00"}""",
            )
        assertFalse(todayWrongYear.reason, todayWrongYear.pass)
        val tomorrow =
            ToolAccuracyScorer.score(
                ToolNames.ADD_CALENDAR_EVENT,
                mapOf("title" to "lunch with Sam", "at_time" to "12:00", "at_day" to "tomorrow"),
                ToolNames.ADD_CALENDAR_EVENT,
                """{"title":"lunch with Sam","start":"2026-11-17T12:00"}""",
            )
        assertTrue(tomorrow.reason, tomorrow.pass)
        assertEquals(
            java.time.LocalDate.of(2026, 11, 20),
            ToolAccuracyScorer.resolveDate("friday", java.time.LocalTime.of(15, 0)),
        )
        assertEquals(
            java.time.LocalDate.of(2026, 11, 16),
            ToolAccuracyScorer.resolveDate("monday", java.time.LocalTime.of(18, 0)),
        )
    }

    @Test
    fun `next weekday and in two weeks must land in the expected week`() {
        // Actions' contract: next Friday from Monday 2026-11-16 is 2026-11-27, not this Friday.
        assertEquals(
            java.time.LocalDate.of(2026, 11, 27),
            ToolAccuracyScorer.resolveDate("next friday", java.time.LocalTime.of(14, 0)),
        )
        assertEquals(
            java.time.LocalDate.of(2026, 11, 30),
            ToolAccuracyScorer.resolveDate("in two weeks", java.time.LocalTime.of(18, 0)),
        )
        assertEquals(
            java.time.LocalDate.of(2026, 11, 30),
            ToolAccuracyScorer.resolveDate("monday in two weeks", java.time.LocalTime.of(18, 0)),
        )
        val nextOk =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "cake", "at_time" to "14:00", "at_day" to "next friday"),
                ToolNames.SET_REMINDER,
                """{"text":"pick up the cake","at":"2026-11-27T14:00"}""",
            )
        assertTrue(nextOk.reason, nextOk.pass)
        val thisWeekFriday =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "cake", "at_time" to "14:00", "at_day" to "next friday"),
                ToolNames.SET_REMINDER,
                """{"text":"pick up the cake","at":"2026-11-20T14:00"}""",
            )
        assertFalse("this week's Friday must fail for next friday: ${thisWeekFriday.reason}", thisWeekFriday.pass)
        assertTrue(thisWeekFriday.reason, thisWeekFriday.reason.contains("2026-11-27"))
        val laterFriday =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "cake", "at_time" to "14:00", "at_day" to "next friday"),
                ToolNames.SET_REMINDER,
                """{"text":"cake","at":"2026-12-04T14:00"}""",
            )
        assertFalse("a Friday two weeks out must fail: ${laterFriday.reason}", laterFriday.pass)
        val flagOk =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "cake", "at_time" to "14:00", "at_day" to "friday", "at_week" to "next"),
                ToolNames.SET_REMINDER,
                """{"text":"cake","at":"2026-11-27T14:00"}""",
            )
        assertTrue(flagOk.reason, flagOk.pass)
        val twoWeeksOk =
            ToolAccuracyScorer.score(
                ToolNames.ADD_CALENDAR_EVENT,
                mapOf("title" to "job interview", "at_time" to "11:00", "at_day" to "in two weeks"),
                ToolNames.ADD_CALENDAR_EVENT,
                """{"title":"job interview","start":"2026-11-30T11:00"}""",
            )
        assertTrue(twoWeeksOk.reason, twoWeeksOk.pass)
        val twoWeeksWrong =
            ToolAccuracyScorer.score(
                ToolNames.ADD_CALENDAR_EVENT,
                mapOf("title" to "job interview", "at_time" to "11:00", "at_day" to "in two weeks"),
                ToolNames.ADD_CALENDAR_EVENT,
                """{"title":"job interview","start":"2026-11-16T11:00"}""",
            )
        assertFalse("today must fail for in two weeks: ${twoWeeksWrong.reason}", twoWeeksWrong.pass)
        val twoWeeksFlag =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "vet", "at_time" to "18:00", "at_day" to "monday", "at_week" to 2),
                ToolNames.SET_REMINDER,
                """{"text":"book the vet","at":"2026-11-23T18:00"}""",
            )
        assertFalse("in one week must fail for at_week=2: ${twoWeeksFlag.reason}", twoWeeksFlag.pass)
    }

    @Test
    fun `repeat freq and days are compared as a set`() {
        val ok =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "laundry", "at_time" to "18:00", "repeat" to mapOf("freq" to "weekly", "days" to listOf("MON"))),
                ToolNames.SET_REMINDER,
                """{"text":"laundry","at":"2026-11-16T18:00","repeat":{"freq":"weekly","days":["MON"]}}""",
            )
        assertTrue(ok.reason, ok.pass)
        val bare =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "vitamins", "at_time" to "07:00", "repeat" to mapOf("freq" to "daily")),
                ToolNames.SET_REMINDER,
                """{"text":"take my vitamins","at":"2026-11-17T07:00","repeat":"daily"}""",
            )
        assertTrue(bare.reason, bare.pass)
    }

    @Test
    fun `repeat interval missing equals 1`() {
        val expected = mapOf("text" to "vitamins", "at_time" to "07:00", "repeat" to mapOf("freq" to "daily"))
        val omitted =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                expected,
                ToolNames.SET_REMINDER,
                """{"text":"take my vitamins","at":"2026-11-17T07:00","repeat":{"freq":"daily"}}""",
            )
        assertTrue(omitted.reason, omitted.pass)
        val explicitOne =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                expected,
                ToolNames.SET_REMINDER,
                """{"text":"take my vitamins","at":"2026-11-17T07:00","repeat":{"freq":"daily","interval":1}}""",
            )
        assertTrue(explicitOne.reason, explicitOne.pass)
        val everyOther =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                expected,
                ToolNames.SET_REMINDER,
                """{"text":"take my vitamins","at":"2026-11-17T07:00","repeat":{"freq":"daily","interval":2}}""",
            )
        assertFalse(everyOther.reason, everyOther.pass)
        val wantEveryOther =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "vitamins", "at_time" to "07:00", "repeat" to mapOf("freq" to "daily", "interval" to 2)),
                ToolNames.SET_REMINDER,
                """{"text":"take my vitamins","at":"2026-11-17T07:00","repeat":{"freq":"daily"}}""",
            )
        assertFalse(wantEveryOther.reason, wantEveryOther.pass)
        val everyOtherOk =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "vitamins", "at_time" to "07:00", "repeat" to mapOf("freq" to "daily", "interval" to 2)),
                ToolNames.SET_REMINDER,
                """{"text":"take my vitamins","at":"2026-11-17T07:00","repeat":{"freq":"daily","interval":2}}""",
            )
        assertTrue(everyOtherOk.reason, everyOtherOk.pass)
    }

    @Test
    fun `timer accepts minutes as an alias for seconds`() {
        val r =
            ToolAccuracyScorer.score(
                ToolNames.START_TIMER,
                mapOf("seconds" to 600),
                ToolNames.START_TIMER,
                """{"minutes":10}""",
            )
        assertTrue(r.reason, r.pass)
    }

    @Test
    fun `alarm hour and minute are exact`() {
        val ok =
            ToolAccuracyScorer.score(
                ToolNames.SET_ALARM,
                mapOf("hour" to 6, "minute" to 30),
                ToolNames.SET_ALARM,
                """{"hour":"6","minute":30,"label":"morning"}""",
            )
        assertTrue(ok.reason, ok.pass)
        val bad =
            ToolAccuracyScorer.score(
                ToolNames.SET_ALARM,
                mapOf("hour" to 6, "minute" to 30),
                ToolNames.SET_ALARM,
                """{"hour":18,"minute":30}""",
            )
        assertFalse(bad.reason, bad.pass)
    }

    @Test
    fun `note add matches grocery items across title and body`() {
        val add =
            ToolAccuracyScorer.score(
                ToolNames.CREATE_NOTE,
                mapOf("body" to "grocery list is milk, eggs and bread"),
                ToolNames.CREATE_NOTE,
                """{"title":"Grocery List","body":"Milk, Eggs, Bread"}""",
            )
        assertTrue(add.reason, add.pass)
    }

    @Test
    fun `note add accepts text as body and delete is tolerant`() {
        val add =
            ToolAccuracyScorer.score(
                ToolNames.CREATE_NOTE,
                mapOf("body" to "Priya's birthday is in June"),
                ToolNames.CREATE_NOTE,
                """{"text":"Keep this: Priya's birthday is in June"}""",
            )
        assertTrue(add.reason, add.pass)
        val del =
            ToolAccuracyScorer.score(
                ToolNames.DELETE_NOTE,
                mapOf("text" to "groceries"),
                ToolNames.DELETE_NOTE,
                """{"text":"the groceries list"}""",
            )
        assertTrue(del.reason, del.pass)
    }

    @Test
    fun `open_app aliases typo names and ordinary text is left alone`() {
        val typo =
            ToolAccuracyScorer.score(
                ToolNames.OPEN_APP,
                mapOf("app_name" to "Spotify"),
                ToolNames.OPEN_APP,
                """{"app_name":"spoitfy"}""",
            )
        assertTrue(typo.reason, typo.pass)
        val wrong =
            ToolAccuracyScorer.score(
                ToolNames.OPEN_APP,
                mapOf("app_name" to "Spotify"),
                ToolNames.OPEN_APP,
                """{"app_name":"Chrome"}""",
            )
        assertFalse(wrong.reason, wrong.pass)
    }

    @Test
    fun `wrong tool or missing call fails`() {
        val none = ToolAccuracyScorer.score(ToolNames.SET_ALARM, mapOf("hour" to 6, "minute" to 0), null, null)
        assertFalse(none.pass)
        assertEquals("no tool call", none.reason)
        val wrong =
            ToolAccuracyScorer.score(
                ToolNames.SET_ALARM,
                mapOf("hour" to 6, "minute" to 0),
                ToolNames.SET_REMINDER,
                """{"text":"wake up","at":"2026-11-17T06:00"}""",
            )
        assertFalse(wrong.pass)
        assertTrue(wrong.reason, wrong.reason.contains("wrong tool"))
    }

    @Test
    fun `normal 6 00 PM style text is not required for a reminder time`() {
        // The scorer must not treat ordinary "6:00 PM" prose as a template label; this is a time.
        val r =
            ToolAccuracyScorer.score(
                ToolNames.SET_REMINDER,
                mapOf("text" to "call mom", "at_time" to "18:00", "at_day" to "today"),
                ToolNames.SET_REMINDER,
                """{"text":"call mom at 6:00 PM","at":"2026-11-16T18:00"}""",
            )
        assertTrue(r.reason, r.pass)
    }

    @Test
    fun `no-tool expected passes only when nothing was dispatched`() {
        val none = ToolAccuracyScorer.score(ToolAccuracyCases.NO_TOOL, emptyMap(), null, null)
        assertTrue(none.reason, none.pass)
        val falseAction =
            ToolAccuracyScorer.score(
                ToolAccuracyCases.NO_TOOL,
                emptyMap(),
                ToolNames.SET_REMINDER,
                """{"text":"call mom","in_minutes":10}""",
            )
        assertFalse(falseAction.pass)
        assertTrue(falseAction.reason, falseAction.reason.contains("false action"))
        // Existing missing-call contract is unchanged when a real tool was expected.
        val missing = ToolAccuracyScorer.score(ToolNames.SET_ALARM, mapOf("hour" to 6, "minute" to 0), null, null)
        assertFalse(missing.pass)
        assertEquals("no tool call", missing.reason)
    }

    @Test
    fun `redditt typo aliases to Reddit without changing other app scores`() {
        val typo =
            ToolAccuracyScorer.score(
                ToolNames.OPEN_APP,
                mapOf("app_name" to "Reddit"),
                ToolNames.OPEN_APP,
                """{"app_name":"redditt"}""",
            )
        assertTrue(typo.reason, typo.pass)
        val spotify =
            ToolAccuracyScorer.score(
                ToolNames.OPEN_APP,
                mapOf("app_name" to "Spotify"),
                ToolNames.OPEN_APP,
                """{"app_name":"Spotify"}""",
            )
        assertTrue(spotify.reason, spotify.pass)
    }
}
