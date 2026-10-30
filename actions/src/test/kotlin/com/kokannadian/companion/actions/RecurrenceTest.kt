package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.Recurrence
import com.kokannadian.companion.actions.reminders.ReminderTime
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.actions.tools.RepeatArg
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Recurrence math (pure java.time) and the typed `repeat` argument. Zone: America/Edmonton (see the DST note). */
class RecurrenceTest {
    private val z: ZoneId = TEST_ZONE

    private fun local(i: Instant) = i.atZone(z).toLocalDateTime()

    /** Walk a series from [anchor]: the first [n] occurrences (including the anchor), as local date-times. */
    private fun series(
        anchor: LocalDateTime,
        rule: Repeat,
        n: Int,
    ): List<LocalDateTime> {
        val out = mutableListOf(anchor)
        var date = anchor.toLocalDate()
        var index = 1
        var at = Recurrence.instantOf(date, anchor.toLocalTime(), z)
        while (out.size < n) {
            val next = Recurrence.advance(date, index, rule, anchor, z, at) ?: break
            out += local(next.at)
            date = next.date
            index = next.index
            at = next.at
        }
        return out
    }

    private fun dt(
        y: Int,
        m: Int,
        d: Int,
        h: Int = 8,
        min: Int = 0,
    ) = LocalDateTime.of(y, m, d, h, min)

    // ---- DST ----

    // Note: tzdata 2026e+ puts Alberta on permanent UTC-6 after the 2026-03-08 spring-forward (no fall-back on
    // 2026-11-01), while phones with older tzdata still fall back. So the Edmonton cases below use transitions that
    // are the same in every tzdata (spring 2026, fall 2025), the Nov 1 2026 case asserts only wall-clock times (true
    // under both rules), and America/Denver covers future transitions.

    @Test fun dailyKeepsWallClockTimeAcrossSpringForward() {
        // 2026-03-08 02:00 MST -> 03:00 MDT in America/Edmonton.
        val s = series(dt(2026, 3, 7), Repeat.DAILY, 3)
        assertEquals(listOf(dt(2026, 3, 7), dt(2026, 3, 8), dt(2026, 3, 9)), s)
        val utc = s.map { it.atZone(z).toInstant().toString() }
        assertEquals(listOf("2026-03-07T15:00:00Z", "2026-03-08T14:00:00Z", "2026-03-09T14:00:00Z"), utc)
    }

    @Test fun occurrenceInsideTheSpringGapMovesForwardThatDayOnly() {
        val s = series(dt(2026, 3, 7, 2, 30), Repeat.DAILY, 3)
        assertEquals(listOf(dt(2026, 3, 7, 2, 30), dt(2026, 3, 8, 3, 30), dt(2026, 3, 9, 2, 30)), s)
    }

    @Test fun dailyKeepsWallClockTimeAcrossFallBack() {
        // 2025-11-02 02:00 MDT -> 01:00 MST.
        val s = series(dt(2025, 11, 1), Repeat.DAILY, 3).map { it.atZone(z).toInstant().toString() }
        assertEquals(listOf("2025-11-01T14:00:00Z", "2025-11-02T15:00:00Z", "2025-11-03T15:00:00Z"), s)
    }

    @Test fun nov2026StaysAtEightLocalWhateverTheTzdata() {
        assertEquals(listOf(dt(2026, 10, 31), dt(2026, 11, 1), dt(2026, 11, 2)), series(dt(2026, 10, 31), Repeat.DAILY, 3))
    }

    @Test fun futureDstTransitionsInAZoneThatStillHasThem() {
        val denver = ZoneId.of("America/Denver")

        fun utc(anchor: LocalDateTime): List<String> {
            val out = mutableListOf<String>()
            var date = anchor.toLocalDate()
            var index = 1
            var at = Recurrence.instantOf(date, anchor.toLocalTime(), denver)
            out += at.toString()
            repeat(2) {
                val n = Recurrence.advance(date, index, Repeat.DAILY, anchor, denver, at)!!
                date = n.date
                index = n.index
                at = n.at
                out += at.toString()
            }
            return out
        }
        assertEquals(listOf("2026-10-31T14:00:00Z", "2026-11-01T15:00:00Z", "2026-11-02T15:00:00Z"), utc(dt(2026, 10, 31)))
        assertEquals(listOf("2027-03-13T15:00:00Z", "2027-03-14T14:00:00Z", "2027-03-15T14:00:00Z"), utc(dt(2027, 3, 13)))
    }

    @Test fun occurrenceInTheFallOverlapFiresOnceAtTheEarlierOffset() {
        val first = dt(2025, 11, 1, 1, 30)
        val next = Recurrence.advance(first.toLocalDate(), 1, Repeat.DAILY, first, z, first.atZone(z).toInstant())!!
        assertEquals(Instant.parse("2025-11-02T07:30:00Z"), next.at) // 01:30 MDT (-06:00), not 01:30 MST
        val after = Recurrence.advance(next.date, next.index, Repeat.DAILY, first, z, next.at)!!
        assertEquals(LocalDate.of(2025, 11, 3), after.date) // no second 01:30 on Nov 2
    }

    @Test fun legacyNextOccurrenceIsDstSafe() {
        val last = dt(2027, 3, 13).atZone(z).toInstant()
        assertEquals(dt(2027, 3, 14), local(ReminderTime.nextOccurrence(last, Repeat.DAILY, last, z)!!))
        assertEquals(dt(2027, 3, 20), local(ReminderTime.nextOccurrence(last, Repeat.WEEKLY, last, z)!!))
        assertNull(ReminderTime.nextOccurrence(last, Repeat.NONE, last, z))
    }

    // ---- month ends and leap day ----

    @Test fun monthlyOnThe31stFallsBackToTheLastDayAndComesBack() {
        val s = series(dt(2027, 1, 31), Repeat.MONTHLY, 5).map { it.toLocalDate() }
        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 31),
                LocalDate.of(2027, 2, 28),
                LocalDate.of(2027, 3, 31),
                LocalDate.of(2027, 4, 30),
                LocalDate.of(2027, 5, 31),
            ),
            s,
        )
    }

    @Test fun monthlyInALeapYearUsesFebruary29() {
        val s = series(dt(2028, 1, 31), Repeat.MONTHLY, 3).map { it.toLocalDate() }
        assertEquals(listOf(LocalDate.of(2028, 1, 31), LocalDate.of(2028, 2, 29), LocalDate.of(2028, 3, 31)), s)
        val on29 = series(dt(2027, 1, 29), Repeat.MONTHLY, 3).map { it.toLocalDate() }
        assertEquals(listOf(LocalDate.of(2027, 1, 29), LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 29)), on29)
    }

    @Test fun dailyAndWeeklyThroughLeapDay() {
        assertEquals(dt(2028, 2, 29), series(dt(2028, 2, 28), Repeat.DAILY, 2)[1])
        assertEquals(dt(2028, 3, 7), series(dt(2028, 2, 29), Repeat.WEEKLY, 2)[1])
    }

    // ---- weekdays / weekly days ----

    @Test fun weekdaysSkipTheWeekend() {
        // 2026-10-30 is a Friday.
        val s = series(dt(2026, 10, 30), Repeat.WEEKDAYS, 3).map { it.toLocalDate().dayOfWeek }
        assertEquals(listOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY), s)
    }

    @Test fun weeklyOnChosenDays() {
        val rule = Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        // Wed 2026-11-04.
        val s = series(dt(2026, 11, 4), rule, 4).map { it.toLocalDate() }
        assertEquals(listOf(LocalDate.of(2026, 11, 4), LocalDate.of(2026, 11, 6), LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 11)), s)
    }

    @Test fun planStartsOnTheFirstMatchingDay() {
        val sat = dt(2026, 10, 31, 9).atZone(z).toInstant()
        val p = RepeatArg.plan(sat, Repeat.WEEKDAYS, z)
        assertEquals(dt(2026, 11, 2, 9), local(p.triggerAt)) // Monday
        assertEquals(dt(2026, 11, 2, 9), p.anchor)
        val tue = dt(2026, 11, 3, 18).atZone(z).toInstant()
        val wed = RepeatArg.plan(tue, Repeat(Freq.WEEKLY, setOf(DayOfWeek.WEDNESDAY)), z)
        assertEquals(dt(2026, 11, 4, 18), local(wed.triggerAt))
        val oneOff = RepeatArg.plan(tue, Repeat.NONE, z)
        assertEquals(tue, oneOff.triggerAt)
        assertNull(oneOff.anchor)
    }

    // ---- until / count ----

    @Test fun untilIsInclusive() {
        val rule = Repeat(Freq.DAILY, until = LocalDate.of(2026, 11, 2))
        assertEquals(listOf(dt(2026, 10, 31), dt(2026, 11, 1), dt(2026, 11, 2)), series(dt(2026, 10, 31), rule, 10))
    }

    @Test fun countIsTheTotalIncludingTheFirst() {
        val rule = Repeat(Freq.WEEKLY, count = 3)
        assertEquals(3, series(dt(2026, 10, 30), rule, 10).size)
        assertEquals(1, series(dt(2026, 10, 30), Repeat(Freq.DAILY, count = 1), 10).size)
    }

    @Test fun skippedOccurrencesCountTowardCount() {
        val anchor = dt(2026, 10, 20)
        val rule = Repeat(Freq.DAILY, count = 15)
        val now = dt(2026, 10, 29, 14).atZone(z).toInstant()
        val next = Recurrence.advance(anchor.toLocalDate(), 1, rule, anchor, z, now)!!
        assertEquals(LocalDate.of(2026, 10, 30), next.date)
        assertEquals(11, next.index)
        assertNull(Recurrence.advance(anchor.toLocalDate(), 1, Repeat(Freq.DAILY, count = 5), anchor, z, now))
    }

    @Test fun catchingUpYearsOfMissedDailiesIsBounded() {
        val anchor = dt(2020, 1, 1)
        val now = dt(2026, 10, 29, 14).atZone(z).toInstant()
        val next = Recurrence.advance(anchor.toLocalDate(), 1, Repeat.DAILY, anchor, z, now)!!
        assertEquals(LocalDate.of(2026, 10, 30), next.date)
    }

    // ---- the repeat argument ----

    private fun parse(json: String): Repeat = RepeatArg.parse(JSONObject("""{"r":$json}""").opt("r"))

    private fun invalid(
        json: String,
        message: String,
    ) {
        try {
            parse(json)
            fail("accepted $json")
        } catch (e: InvalidArgsException) {
            assertTrue("${e.userMessage} for $json", e.userMessage.contains(message))
        }
    }

    @Test fun parsesTheTypedObject() {
        assertEquals(Repeat.DAILY, parse("""{"freq":"daily"}"""))
        assertEquals(Repeat.WEEKDAYS, parse("""{"freq":"WEEKDAYS"}"""))
        assertEquals(
            Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), LocalDate.of(2026, 12, 31), 10),
            parse("""{"freq":"weekly","days":["MON","fri","MON"],"until":"2026-12-31","count":10}"""),
        )
        assertEquals(Repeat(Freq.MONTHLY, count = 3), parse("""{"freq":"monthly","count":"3"}"""))
        assertEquals(Repeat.DAILY, parse(""""{\"freq\":\"daily\"}""""))
    }

    @Test fun legacyStringsStillWork() {
        assertEquals(Repeat.NONE, parse("null"))
        assertEquals(Repeat.NONE, parse("\"none\""))
        assertEquals(Repeat.NONE, parse("\"\""))
        assertEquals(Repeat.DAILY, parse("\"Daily\""))
        assertEquals(Repeat.WEEKLY, parse("\"weekly\""))
        assertEquals(Repeat.MONTHLY, parse("\"monthly\""))
    }

    @Test fun badRepeatsGetFriendlyMessages() {
        invalid("\"hourly\"", "daily, on weekdays, weekly or monthly")
        invalid("""{"days":["MON"]}""", "How often")
        invalid("""{"freq":"yearly"}""", "daily, on weekdays, weekly or monthly")
        invalid("""{"freq":"daily","days":["MON"]}""", "only be picked for a weekly")
        invalid("""{"freq":"weekly","days":[]}""", "Which days")
        invalid("""{"freq":"weekly","days":"MON"}""", "Which days")
        invalid("""{"freq":"weekly","days":["MO"]}""", "didn't recognise the day")
        invalid("""{"freq":"weekly","days":["FUNDAY"]}""", "didn't recognise the day")
        invalid("""{"freq":"daily","until":"next friday"}""", "end date")
        invalid("""{"freq":"daily","count":0}""", "from 1 to 1000")
        invalid("""{"freq":"daily","count":1001}""", "from 1 to 1000")
        invalid("""{"freq":"daily","count":2.5}""", "from 1 to 1000")
        invalid("42", "couldn't understand how it should repeat")
        invalid("\"{oops\"", "couldn't understand how it should repeat")
    }

    @Test fun untilBeforeTheFirstReminderIsRejected() {
        val at = dt(2026, 11, 5).atZone(z).toInstant()
        try {
            RepeatArg.plan(at, Repeat(Freq.DAILY, until = LocalDate.of(2026, 11, 4)), z)
            fail()
        } catch (e: InvalidArgsException) {
            assertEquals("The end date is before the first reminder.", e.userMessage)
        }
        try {
            RepeatArg.plan(at, Repeat(Freq.DAILY, until = LocalDate.of(2040, 1, 1)), z)
            fail()
        } catch (e: InvalidArgsException) {
            assertTrue(e.userMessage.contains("10 years"))
        }
    }

    @Test fun labels() {
        val wed = dt(2026, 11, 4)
        assertEquals("every day", ReminderTime.repeatLabel(Repeat.DAILY, wed))
        assertEquals("every weekday", ReminderTime.repeatLabel(Repeat.WEEKDAYS, wed))
        assertEquals("every week on Wed", ReminderTime.repeatLabel(Repeat.WEEKLY, wed))
        assertEquals(
            "every week on Mon, Fri",
            ReminderTime.repeatLabel(Repeat(Freq.WEEKLY, setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY)), wed),
        )
        assertEquals("every month on the 31st (or the last day)", ReminderTime.repeatLabel(Repeat.MONTHLY, dt(2027, 1, 31)))
        assertEquals("every month on the 2nd", ReminderTime.repeatLabel(Repeat.MONTHLY, dt(2027, 1, 2)))
        assertEquals("every day until Dec 31, 2026", ReminderTime.repeatLabel(Repeat(Freq.DAILY, until = LocalDate.of(2026, 12, 31)), wed))
        assertEquals("every day, 5 times in all", ReminderTime.repeatLabel(Repeat(Freq.DAILY, count = 5), wed))
        assertEquals("", ReminderTime.repeatLabel(Repeat.NONE, wed))
        assertEquals(", every day", ReminderTime.describeRepeat(Repeat.DAILY))
    }

    @Test fun ruleJsonRoundTrip() {
        val r = Repeat(Freq.WEEKLY, setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY), LocalDate.of(2027, 1, 1), 4)
        val o = r.toJsonOrNull()!!
        assertEquals("weekly", o.getString("freq"))
        assertEquals(listOf("MON", "SUN"), (0 until o.getJSONArray("days").length()).map { o.getJSONArray("days").getString(it) })
        assertEquals("2027-01-01", o.getString("until"))
        assertEquals(4, o.getInt("count"))
        assertEquals(r, RepeatArg.parse(o))
        assertNull(Repeat.NONE.toJsonOrNull())
    }
}
