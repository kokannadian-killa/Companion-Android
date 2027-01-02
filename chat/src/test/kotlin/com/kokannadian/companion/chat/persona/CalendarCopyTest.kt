package com.kokannadian.companion.chat.persona

import com.kokannadian.companion.core.text.CalendarText
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/**
 * The calendar tool only opens a pre-filled "new event" screen; nothing is saved until the user taps Save there.
 * Its three surfaces, the card summary, Maya's card prompt and the tool's result line, share one phrasing
 * ([CalendarText]): `… your calendar with "Title" filled in for <when> at <location>`, each part optional.
 * The real tool's summary and result are checked against the same strings in :actions CalendarCopyToolTest.
 */
class CalendarCopyTest {
    private val today = LocalDate.of(2026, 10, 29)
    private val lines = PersonaLines({ today }, Locale.US)
    private val add = Regex("""\badd(ed)?\b""", RegexOption.IGNORE_CASE)
    private val tomorrow3pm = CalendarText.describeWhen(LocalDateTime.of(2026, 10, 30, 15, 0), today, Locale.US)
    private val saved = Locale.getDefault()

    // The three surfaces read the copy's locale (CalendarText.copyLocale()), not the phone's; pin the phone's anyway so
    // these strings don't depend on the host.
    @Before fun pinLocale() = Locale.setDefault(Locale.US)

    @After fun restore() {
        Locale.setDefault(saved)
        CalendarText.is24HourClock = { false }
    }

    private fun prompt(args: String) = lines.confirmPrompt(ToolNames.ADD_CALENDAR_EVENT, args)

    @Test fun expiryLineUsesTheOpenFilledInSummary() {
        val line = lines.approvalExpired("open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow")
        assertEquals(
            "I didn't hear back in time, so I didn't open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow. " +
                "Want me to ask again? Just say yes.",
            line,
        )
        assertFalse(line, add.containsMatchIn(line))
    }

    @Test fun failureLineDoesNotSayAdd() {
        (0..1).forEach { v ->
            val line = lines.failure(ToolNames.ADD_CALENDAR_EVENT, null, v)
            assertFalse(line, add.containsMatchIn(line))
            assertTrue(line, "open your calendar with that event filled in" in line)
        }
    }

    @Test fun allThreeSurfacesWithTitleTimeAndLocation() {
        assertEquals("3:00 PM tomorrow", tomorrow3pm)
        assertEquals(
            "open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow at Riverside Clinic",
            CalendarText.summary("Dentist", tomorrow3pm, "Riverside Clinic"),
        )
        assertEquals(
            "Want me to open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow at Riverside Clinic? Tap Allow, then tap Save there to keep it.",
            prompt("""{"title":"Dentist","start":"2026-10-30T15:00","end":"2026-10-30T16:00","location":"Riverside Clinic"}"""),
        )
        assertEquals(
            "Opened your calendar with \"Dentist\" filled in for 3:00 PM tomorrow at Riverside Clinic. Tap Save to keep it.",
            CalendarText.result("Dentist", tomorrow3pm, "Riverside Clinic"),
        )
    }

    @Test fun allThreeSurfacesWithTitleAndTimeOnly() {
        assertEquals(
            "open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow",
            CalendarText.summary("Dentist", tomorrow3pm, null),
        )
        assertEquals(
            "Want me to open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow? Tap Allow, then tap Save there to keep it.",
            prompt("""{"title":"Dentist","start":"2026-10-30T15:00"}"""),
        )
        assertEquals(
            "Opened your calendar with \"Dentist\" filled in for 3:00 PM tomorrow. Tap Save to keep it.",
            CalendarText.result("Dentist", tomorrow3pm, null),
        )
    }

    @Test fun missingPartsAreLeftOutCleanly() {
        // No time yet (Maya may ask before the start is known): the location still reads naturally.
        assertEquals(
            "Want me to open your calendar with \"Dentist\" filled in at Riverside Clinic? Tap Allow, then tap Save there to keep it.",
            prompt("""{"title":"Dentist","location":"Riverside Clinic"}"""),
        )
        assertEquals("Want me to open your calendar with a new event filled in? Tap Allow, then tap Save there to keep it.", prompt("{}"))
        assertEquals(
            "Want me to open your calendar with a new event filled in for 3:00 PM tomorrow? Tap Allow, then tap Save there to keep it.",
            prompt("""{"start":"2026-10-30T15:00","title":"  "}"""),
        )
        // An unreadable start is dropped rather than echoed back raw.
        assertEquals(
            "Want me to open your calendar with \"Dentist\" filled in? Tap Allow, then tap Save there to keep it.",
            prompt("""{"title":"Dentist","start":"soon"}"""),
        )
        assertEquals("open your calendar with a new event filled in", CalendarText.summary(null, null, null))
        assertEquals("Opened your calendar with a new event filled in. Tap Save to keep it.", CalendarText.result(null, null, ""))
    }

    @Test fun whenTextMatchesTheOtherDayFormats() {
        assertEquals("9:00 AM today", CalendarText.describeWhen(LocalDateTime.of(2026, 10, 29, 9, 0), today))
        assertEquals("3:00 PM on Mon, Nov 2", CalendarText.describeWhen(LocalDateTime.of(2026, 11, 2, 15, 0), today))
        assertEquals("3:00 PM on Tue, Jan 5, 2027", CalendarText.describeWhen(LocalDateTime.of(2027, 1, 5, 15, 0), today))
    }

    @Test fun promptIsTheSummaryAsAQuestion() {
        val cases =
            listOf(
                Triple("Dentist", "2026-10-30T15:00", "Riverside Clinic"),
                Triple("Lunch with Ana", "2026-11-02T12:30", null),
                Triple("Team sync", "2027-01-05T09:00", "Room 4B"),
            )
        for ((title, start, location) in cases) {
            val json =
                """{"title":"$title","start":"$start"""" + (location?.let { ""","location":"$it"""" } ?: "") + "}"
            val whenText = CalendarText.describeWhen(LocalDateTime.parse(start), today)
            val summary = CalendarText.summary(title, whenText, location)
            assertEquals("Want me to $summary? Tap Allow, then tap Save there to keep it.", prompt(json))
            assertEquals(
                "Opened " + summary.removePrefix("open ") + ". Tap Save to keep it.",
                CalendarText.result(title, whenText, location),
            )
            listOf(summary, prompt(json), CalendarText.result(title, whenText, location)).forEach {
                assertFalse(it, add.containsMatchIn(it))
                assertTrue(it, "filled in" in it)
            }
        }
    }

    @Test fun longTitlesAndLocationsAreSingleLineAndCapped() {
        val long = "Quarterly planning\n  with the whole team and also the people from the other office downtown"
        val capped = "Quarterly planning with the whole team and also the people…"
        val details = "your calendar with \"$capped\" filled in for 3:00 PM tomorrow at $capped"
        val s = CalendarText.summary(long, tomorrow3pm, long)
        assertFalse(s, '\n' in s)
        assertEquals("open $details", s)
        val raw = "Quarterly planning\\n  with the whole team and also the people from the other office downtown"
        val json = """{"title":"$raw","start":"2026-10-30T15:00","location":"$raw"}"""
        assertEquals("Want me to open $details? Tap Allow, then tap Save there to keep it.", prompt(json))
        assertEquals("Opened $details. Tap Save to keep it.", CalendarText.result(long, tomorrow3pm, long))
        listOf(s, prompt(json), CalendarText.result(long, tomorrow3pm, long)).forEach { assertFalse(it, '\n' in it) }
    }

    /**
     * Lead decision (revised F1): the date and time match the language of the copy shown (English; values-fr is
     * crisis-only), not the phone's locale, so fr-CA and ko-KR phones read "3:00 PM on Mon, Nov 2" too. The clock follows
     * the phone's 24-hour setting. All three surfaces, from the one helper.
     */
    @Test fun allThreeSurfacesUseTheCopysLocaleOnFrCaAndKoKrPhonesAnd24Hour() {
        assertEquals("en", CalendarText.COPY_LANGUAGE)
        for (tag in listOf("en-US", "fr-CA", "ko-KR")) {
            Locale.setDefault(Locale.forLanguageTag(tag))
            assertEquals(tag, Locale.US, CalendarText.copyLocale())
            for ((h24, time) in listOf(false to "3:00 PM", true to "15:00")) {
                CalendarText.is24HourClock = { h24 }
                for ((start, day) in listOf(
                    "2026-10-30T15:00" to "tomorrow",
                    "2026-10-29T15:00" to "today",
                    "2026-11-02T15:00" to "on Mon, Nov 2",
                    "2027-11-02T15:00" to "on Tue, Nov 2, 2027",
                )) {
                    val label = "$tag 24h=$h24 $start"
                    val whenText = CalendarText.describeWhen(LocalDateTime.parse(start), today)
                    assertEquals(label, "$time $day", whenText)
                    val details = "your calendar with \"dentist\" filled in for $time $day"
                    assertEquals(label, "open $details", CalendarText.summary("dentist", whenText, null))
                    // Maya's prompt is built from the raw args and the same helper, even with PersonaLines given another locale.
                    assertEquals(
                        label,
                        "Want me to open $details? Tap Allow, then tap Save there to keep it.",
                        prompt("""{"title":"dentist","start":"$start"}"""),
                    )
                    assertEquals(label, "Opened $details. Tap Save to keep it.", CalendarText.result("dentist", whenText, null))
                }
            }
        }
    }

    @Test fun explicit24HourArgumentWinsOverTheInstalledSetting() {
        CalendarText.is24HourClock = { true }
        assertEquals("3:00 PM tomorrow", CalendarText.describeWhen(LocalDateTime.of(2026, 10, 30, 15, 0), today, is24Hour = false))
        assertEquals("09:05 tomorrow", CalendarText.describeWhen(LocalDateTime.of(2026, 10, 30, 9, 5), today))
        assertEquals("12:00 AM today", CalendarText.describeWhen(LocalDateTime.of(2026, 10, 29, 0, 0), today, is24Hour = false))
    }

    @Test fun cappingNeverSplitsAnEmoji() {
        val emojis =
            listOf(
                "\uD83D\uDE00", // grinning face (surrogate pair)
                "\uD83C\uDDE8\uD83C\uDDE6", // flag: Canada (two regional indicators)
                "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67", // family (ZWJ sequence)
                "\uD83D\uDC4D\uD83C\uDFFD", // thumbs up, medium skin tone
                "\u2764\uFE0F", // red heart + variation selector
                "1\uFE0F\u20E3", // keycap 1 (digit + variation selector + combining enclosing keycap)
                "#\uFE0F\u20E3", // keycap #
                "\uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC65\uDB40\uDC6E\uDB40\uDC67\uDB40\uDC7F", // tag flag: England
                "\uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC73\uDB40\uDC63\uDB40\uDC74\uDB40\uDC7F", // tag flag: Scotland
            )
        for (e in emojis) {
            for (pad in 52..CalendarText.MAX_PART - 1) {
                val title = "a".repeat(pad) + e + " party tonight"
                val summary = CalendarText.summary(title, null, null)
                val shown = summary.substringAfter("with \"").substringBefore("…\" filled in")
                assertTrue(summary, summary.contains("…\" filled in"))
                assertTrue("$pad: $shown", shown.length <= CalendarText.MAX_PART - 1)
                // Either the whole emoji made it in, or none of it did.
                val rest = shown.removePrefix("a".repeat(pad))
                assertTrue("$pad: ${rest.map { it.code.toString(16) }}", rest.isEmpty() || rest.startsWith(e))
                assertFalse(summary, shown.isNotEmpty() && Character.isHighSurrogate(shown.last()))
                assertFalse(summary, shown.endsWith("\u200D"))
            }
        }
    }

    @Test fun anAlreadyQuotedTitleIsNotQuotedTwice() {
        val want = "open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow"
        for (t in listOf("\"Dentist\"", "\u201CDentist\u201D", "\u00AB Dentist \u00BB", "'Dentist'", " \"\"Dentist\"\" ")) {
            assertEquals(t, want, CalendarText.summary(t, tomorrow3pm, null))
        }
        assertEquals(
            "open your calendar with \"Ana's 'big' party\" filled in",
            CalendarText.summary("Ana's \"big\" party", null, null),
        )
        assertEquals(
            "Want me to open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow? Tap Allow, then tap Save there to keep it.",
            prompt("""{"title":"\"Dentist\"","start":"2026-10-30T15:00"}"""),
        )
        listOf(CalendarText.summary("\"Dentist\"", null, null), CalendarText.result("\u201CDentist\u201D", null, null)).forEach {
            assertFalse(it, it.contains("\"\"") || it.contains("\"\u201C") || it.contains("\u201D\""))
        }
    }

    @Test fun unreadableArgsPromptMatchesTheToolFallbackSummary() {
        val fallback = CalendarText.summary(null, null, null)
        assertEquals("open your calendar with a new event filled in", fallback)
        for (args in listOf("{}", """{"start":"tomorrow-ish"}""", """{"title":"","start":"nope"}""", "not json")) {
            assertEquals(args, "Want me to $fallback? Tap Allow, then tap Save there to keep it.", prompt(args))
        }
    }

    private val opened =
        ToolResult.success("Opened your calendar with \"Dentist\" filled in for 3:00 PM tomorrow at Riverside Clinic. Tap Save to keep it.")
    private val withPlace = """{"title":"Dentist","start":"2026-10-30T15:00","end":"2026-10-30T16:00","location":"Riverside Clinic"}"""

    private fun success(
        args: String,
        v: Int,
        flirty: Boolean,
        l: PersonaLines = lines,
    ) = l.success(ToolNames.ADD_CALENDAR_EVENT, args, opened, v, flirty, confirmedAdult = true)

    @Test fun successLinesUseTheSharedDetailsWithTheLocation() {
        val d = "your calendar with \"Dentist\" filled in for 3:00 PM tomorrow at Riverside Clinic"
        assertEquals(d, CalendarText.details("Dentist", tomorrow3pm, "Riverside Clinic"))
        assertEquals("I opened $d. It's ready for you to save: tap Save to keep it.", success(withPlace, 0, false))
        assertEquals("There you go, I opened $d, ready for you to save. Tap Save to keep it.", success(withPlace, 1, false))
        assertEquals("I opened $d, ready for you to save. Tap Save and look at you, all organised.", success(withPlace, 0, true))
        assertEquals("I opened $d and it's ready for you to save. One tap on Save and it's yours.", success(withPlace, 1, true))
    }

    /**
     * QA: Maya's after-Allow line formats the time with the card's helper (#173: the copy's locale, not the phone's, and the
     * phone's 24-hour setting), with the location and no double quotes, on en-US, en-CA and fr-CA phones.
     */
    @Test fun successLinesMatchTheCardOnEnUsEnCaAndFrCaPhonesAnd24Hour() {
        val json = """{"title":"\"Dentist\"","start":"2026-10-30T15:00","location":"Riverside Clinic"}"""
        for (tag in listOf("en-US", "en-CA", "fr-CA")) {
            Locale.setDefault(Locale.forLanguageTag(tag))
            for ((h24, time) in listOf(false to "3:00 PM", true to "15:00")) {
                CalendarText.is24HourClock = { h24 }
                val label = "$tag 24h=$h24"
                val d = "your calendar with \"Dentist\" filled in for $time tomorrow at Riverside Clinic"
                // Same middle as the card summary and Maya's card prompt.
                val whenText = CalendarText.describeWhen(LocalDateTime.of(2026, 10, 30, 15, 0), today)
                assertEquals(label, "open $d", CalendarText.summary("\"Dentist\"", whenText, "Riverside Clinic"))
                assertEquals(label, "Want me to open $d? Tap Allow, then tap Save there to keep it.", prompt(json))
                assertEquals(label, "I opened $d. It's ready for you to save: tap Save to keep it.", success(json, 0, false))
                assertEquals(label, "There you go, I opened $d, ready for you to save. Tap Save to keep it.", success(json, 1, false))
                assertEquals(label, "I opened $d, ready for you to save. Tap Save and look at you, all organised.", success(json, 0, true))
                assertEquals(label, "I opened $d and it's ready for you to save. One tap on Save and it's yours.", success(json, 1, true))
            }
        }
    }

    @Test fun successLinesLeaveOutMissingPartsCleanly() {
        assertEquals(
            "I opened your calendar with \"Dentist\" filled in for 3:00 PM tomorrow. It's ready for you to save: tap Save to keep it.",
            success("""{"title":"Dentist","start":"2026-10-30T15:00"}""", 0, false),
        )
        assertEquals(
            "I opened your calendar with a new event filled in. It's ready for you to save: tap Save to keep it.",
            success("{}", 0, false),
        )
    }

    /** F3: the card and the success line read every form the tool accepts (ReminderTime.parseIso = IsoTime.parse). */
    @Test fun offsetZuluSpaceAndZonedStartsAreShownInThePhonesTime() {
        val edmonton = PersonaLines({ today }, Locale.US, ZoneId.of("America/Edmonton")) // UTC-6 on Oct 30, 2026
        val want =
            "Want me to open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow? Tap Allow, then tap Save there to keep it."
        for (start in listOf(
            "2026-10-30T15:00",
            "2026-10-30T15:00:00",
            "2026-10-30 15:00",
            "2026-10-30T15:00:00-06:00",
            "2026-10-30T21:00:00Z",
            "2026-10-30T17:00-04:00",
            "2026-10-30T15:00-06:00[America/Edmonton]",
        )) {
            val json = """{"title":"Dentist","start":"$start"}"""
            assertEquals(start, want, edmonton.confirmPrompt(ToolNames.ADD_CALENDAR_EVENT, json))
            val line = success(json, 0, false, edmonton)
            assertTrue("$start: $line", "filled in for 3:00 PM tomorrow." in line)
            assertEquals(start, "at 3:00 PM tomorrow", edmonton.when2(start))
        }
        assertEquals("at the time you asked", edmonton.when2("tomorrow-ish"))
        assertEquals(
            "Want me to open your calendar with \"Dentist\" filled in? Tap Allow, then tap Save there to keep it.",
            edmonton.confirmPrompt(ToolNames.ADD_CALENDAR_EVENT, """{"title":"Dentist","start":"soon"}"""),
        )
    }
}
