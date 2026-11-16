package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.JsonFileReminderStore
import com.kokannadian.companion.actions.reminders.Recurrence
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.reminders.ReminderTime
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.actions.tools.RepeatArg
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.ToolNames
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * `repeat.interval` (every Nth day / week / month): the math, the typed argument, labels, and the reminder end to end
 * (approval card, fire → re-arm, reboot catch-up, storage incl. older files without the field). Now: Thu Oct 29 2026.
 */
class ReminderIntervalTest {
    @get:Rule val tmp = TemporaryFolder()

    private val g = TestGraph()
    private val z: ZoneId = TEST_ZONE

    private fun dt(
        y: Int,
        m: Int,
        d: Int,
        h: Int = 8,
        min: Int = 0,
    ) = LocalDateTime.of(y, m, d, h, min)

    private fun at(
        y: Int,
        m: Int,
        d: Int,
        h: Int,
        min: Int = 0,
    ): Instant = dt(y, m, d, h, min).atZone(z).toInstant()

    private fun local(ms: Long) = Instant.ofEpochMilli(ms).atZone(z).toLocalDateTime()

    /** The first [n] occurrences of a series anchored at [anchor] (including it), as local date-times in [zone]. */
    private fun series(
        anchor: LocalDateTime,
        rule: Repeat,
        n: Int,
        zone: ZoneId = z,
    ): List<LocalDateTime> {
        val out = mutableListOf(anchor)
        var date = anchor.toLocalDate()
        var index = 1
        var instant = Recurrence.instantOf(date, anchor.toLocalTime(), zone)
        while (out.size < n) {
            val next = Recurrence.advance(date, index, rule, anchor, zone, instant) ?: break
            out += next.at.atZone(zone).toLocalDateTime()
            date = next.date
            index = next.index
            instant = next.at
        }
        return out
    }

    private fun dates(
        anchor: LocalDateTime,
        rule: Repeat,
        n: Int,
    ) = series(anchor, rule, n).map { it.toLocalDate().toString() }

    // ---- math ----

    @Test fun everyOtherDayAndEveryThreeDays() {
        assertEquals(
            listOf("2026-10-30", "2026-11-01", "2026-11-03", "2026-11-05"),
            dates(dt(2026, 10, 30), Repeat(Freq.DAILY, interval = 2), 4),
        )
        // Across a leap day and a month end.
        assertEquals(
            listOf("2028-02-26", "2028-02-29", "2028-03-03"),
            dates(dt(2028, 2, 26), Repeat(Freq.DAILY, interval = 3), 3),
        )
    }

    @Test fun everyTwoWeeksOnChosenDaysUsesTheAnchorsWeek() {
        // Anchor Wed Nov 4 (week of Mon Nov 2): Mon/Wed of that week, then of every second week after it.
        val rule = Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), interval = 2)
        assertEquals(
            listOf("2026-11-04", "2026-11-16", "2026-11-18", "2026-11-30", "2026-12-02"),
            dates(dt(2026, 11, 4), rule, 5),
        )
        // Across the new year: weeks are counted Monday to Sunday, the anchor's week is week 0.
        assertEquals(
            listOf("2026-12-28", "2027-01-11", "2027-01-25"),
            dates(dt(2026, 12, 28), Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY), interval = 2), 3),
        )
        // Sunday is the last day of its week, so "every 2 weeks on Sun, Mon" from a Sunday skips the next day.
        assertEquals(
            listOf("2026-11-01", "2026-11-09", "2026-11-15", "2026-11-23"),
            dates(dt(2026, 11, 1), Repeat(Freq.WEEKLY, setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY), interval = 2), 4),
        )
    }

    @Test fun plainWeeklyIntervalKeepsTheAnchorsWeekday() {
        assertEquals(
            listOf("2026-10-30", "2026-11-13", "2026-11-27"),
            dates(dt(2026, 10, 30), Repeat(Freq.WEEKLY, interval = 2), 3),
        )
        assertEquals(
            listOf("2026-10-30", "2026-11-20", "2026-12-11"),
            dates(dt(2026, 10, 30), Repeat(Freq.WEEKLY, interval = 3), 3),
        )
    }

    @Test fun monthlyIntervalKeepsTheAnchorDayAndClampsShortMonths() {
        assertEquals(
            listOf("2027-01-31", "2027-03-31", "2027-05-31", "2027-07-31"),
            dates(dt(2027, 1, 31), Repeat(Freq.MONTHLY, interval = 2), 4),
        )
        assertEquals(
            listOf("2026-12-31", "2027-02-28", "2027-04-30", "2027-06-30"),
            dates(dt(2026, 12, 31), Repeat(Freq.MONTHLY, interval = 2), 4),
        )
        assertEquals(
            listOf("2026-11-15", "2027-02-15", "2027-05-15"),
            dates(dt(2026, 11, 15), Repeat(Freq.MONTHLY, interval = 3), 3),
        )
        assertEquals(listOf("2026-11-15", "2027-11-15"), dates(dt(2026, 11, 15), Repeat(Freq.MONTHLY, interval = 12), 2))
    }

    @Test fun intervalSeriesAreDstSafe() {
        // America/Denver springs forward on Sun Mar 14 2027 and falls back on Sun Nov 7 2027.
        val denver = ZoneId.of("America/Denver")
        val rule = Repeat(Freq.DAILY, interval = 2)
        assertEquals(
            listOf(dt(2027, 3, 12), dt(2027, 3, 14), dt(2027, 3, 16)),
            series(dt(2027, 3, 12), rule, 3, denver),
        )
        // 2:30 AM doesn't exist on Mar 14: that one moves forward by the gap, the next is back at 2:30.
        assertEquals(
            listOf(dt(2027, 3, 12, 2, 30), dt(2027, 3, 14, 3, 30), dt(2027, 3, 16, 2, 30)),
            series(dt(2027, 3, 12, 2, 30), rule, 3, denver),
        )
        // Every 2 weeks on Sun across fall-back: still 8:00 local, and a 1:30 AM in the overlap fires once.
        assertEquals(
            listOf(dt(2027, 10, 24), dt(2027, 11, 7), dt(2027, 11, 21)),
            series(dt(2027, 10, 24), Repeat(Freq.WEEKLY, setOf(DayOfWeek.SUNDAY), interval = 2), 3, denver),
        )
        val overlap = series(dt(2027, 10, 24, 1, 30), Repeat(Freq.WEEKLY, setOf(DayOfWeek.SUNDAY), interval = 2), 2, denver)
        assertEquals(dt(2027, 11, 7, 1, 30), overlap[1])
    }

    @Test fun missedFiresKeepThePhaseFromTheAnchor() {
        // Every 3 days from Tue Oct 20 at 8 AM: Oct 20, 23, 26, 29 (8 AM, already past at 2 PM), Nov 1.
        val anchor = dt(2026, 10, 20)
        val rule = Repeat(Freq.DAILY, interval = 3, count = 10)
        val now = TEST_NOW
        val fromStart = Recurrence.advance(anchor.toLocalDate(), 1, rule, anchor, z, now)!!
        assertEquals(LocalDate.of(2026, 11, 1), fromStart.date)
        assertEquals("skipped ones count toward count", 5, fromStart.index)
        // Same answer from a later pending occurrence (a reboot after Oct 26 was armed): no drift.
        val fromLater = Recurrence.advance(LocalDate.of(2026, 10, 26), 3, rule, anchor, z, now)!!
        assertEquals(fromStart, fromLater)
    }

    @Test fun catchingUpAYearlyStepIntervalIsBounded() {
        val anchor = dt(2020, 1, 1)
        val next = Recurrence.advance(anchor.toLocalDate(), 1, Repeat(Freq.DAILY, interval = 365), anchor, z, TEST_NOW)!!
        assertTrue(next.date.isAfter(LocalDate.of(2026, 10, 29)))
        assertEquals(
            0L,
            java.time.temporal.ChronoUnit.DAYS
                .between(anchor.toLocalDate(), next.date) % 365,
        )
    }

    @Test fun planWithAnIntervalStartsOnTheFirstMatchingDay() {
        // Asked Thu Oct 29 for "every 2 weeks on Mon, Wed": no Mon/Wed left this week → Mon Nov 2 anchors the series.
        val rule = Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), interval = 2)
        val plan = RepeatArg.plan(at(2026, 10, 29, 18), rule, z)
        assertEquals(dt(2026, 11, 2, 18), plan.anchor)
        assertEquals(
            listOf("2026-11-02", "2026-11-04", "2026-11-16", "2026-11-18"),
            dates(plan.anchor!!, rule, 4),
        )
    }

    // ---- the typed argument ----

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

    @Test fun parsesInterval() {
        assertEquals(Repeat(Freq.DAILY, interval = 2), parse("""{"freq":"daily","interval":2}"""))
        assertEquals(Repeat(Freq.DAILY, interval = 3), parse("""{"freq":"daily","interval":"3"}"""))
        assertEquals(Repeat(Freq.DAILY, interval = 3), parse("""{"freq":"daily","interval":3.0}"""))
        assertEquals(Repeat.DAILY, parse("""{"freq":"daily","interval":1}"""))
        assertEquals(Repeat.DAILY, parse("""{"freq":"daily","interval":null}"""))
        assertEquals(Repeat.DAILY, parse("""{"freq":"daily"}"""))
        assertEquals(Repeat.WEEKDAYS, parse("""{"freq":"weekdays","interval":1}"""))
        assertEquals(
            Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY), interval = 2, count = 6),
            parse("""{"freq":"weekly","interval":2,"days":["MON"],"count":6}"""),
        )
        assertEquals(Repeat(Freq.DAILY, interval = 365), parse("""{"freq":"daily","interval":365}"""))
        assertEquals(Repeat(Freq.WEEKLY, interval = 52), parse("""{"freq":"weekly","interval":52}"""))
        assertEquals(Repeat(Freq.MONTHLY, interval = 12), parse("""{"freq":"monthly","interval":12}"""))
    }

    @Test fun badIntervalsAreRejectedClearly() {
        val help = "Use a whole number from 1 to"
        for (bad in listOf("0", "-1", "1.5", "\"abc\"", "true", "[2]", "{}", "\"NaN\"")) {
            invalid("""{"freq":"daily","interval":$bad}""", help)
        }
        invalid("""{"freq":"daily","interval":366}""", "from 1 to 365 days")
        invalid("""{"freq":"weekly","interval":53}""", "from 1 to 52 weeks")
        invalid("""{"freq":"monthly","interval":13}""", "from 1 to 12 months")
        invalid("""{"freq":"weekdays","interval":2}""", "Weekday reminders can't skip weeks")
    }

    @Test fun schemaAdvertisesTheOptionalInterval() {
        val schema = JSONObject(RepeatArg.SCHEMA)
        val p = schema.getJSONObject("properties").getJSONObject("interval")
        assertEquals("integer", p.getString("type"))
        assertEquals(1, p.getInt("minimum"))
        assertEquals(365, p.getInt("maximum"))
        assertEquals(
            listOf("freq"),
            (0 until schema.getJSONArray("required").length()).map { schema.getJSONArray("required").getString(it) },
        )
    }

    @Test fun ruleJsonRoundTripWritesIntervalOnlyAboveOne() {
        val r = Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY), interval = 2)
        val o = r.toJsonOrNull()!!
        assertEquals(2, o.getInt("interval"))
        assertEquals(r, RepeatArg.parse(o))
        assertFalse(Repeat.DAILY.toJsonOrNull()!!.has("interval"))
    }

    // ---- labels ----

    @Test fun labelsShowTheIntervalAndKeepIntervalOneUnchanged() {
        val fri = dt(2026, 10, 30)
        assertEquals("every day", ReminderTime.repeatLabel(Repeat.DAILY, fri))
        assertEquals("every week on Fri", ReminderTime.repeatLabel(Repeat.WEEKLY, fri))
        assertEquals("every 2 days", ReminderTime.repeatLabel(Repeat(Freq.DAILY, interval = 2), fri))
        assertEquals("every 2 weeks on Fri", ReminderTime.repeatLabel(Repeat(Freq.WEEKLY, interval = 2), fri))
        assertEquals("every 2 weeks", ReminderTime.repeatLabel(Repeat(Freq.WEEKLY, interval = 2), null))
        assertEquals(
            "every 2 weeks on Mon, Wed",
            ReminderTime.repeatLabel(Repeat(Freq.WEEKLY, setOf(DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY), interval = 2), fri),
        )
        assertEquals("every 3 months on the 15th", ReminderTime.repeatLabel(Repeat(Freq.MONTHLY, interval = 3), dt(2026, 11, 15)))
        assertEquals(
            "every 2 months on the 31st (or the last day)",
            ReminderTime.repeatLabel(Repeat(Freq.MONTHLY, interval = 2), dt(2026, 12, 31)),
        )
        assertEquals(
            "every 2 days until Dec 31, 2026, 5 times in all",
            ReminderTime.repeatLabel(Repeat(Freq.DAILY, until = LocalDate.of(2026, 12, 31), count = 5, interval = 2), fri),
        )
    }

    // ---- end to end ----

    private fun tool(name: String) = g.graph.tools.single { it.name == name }

    private fun set(args: String) = runBlocking { tool(ToolNames.SET_REMINDER).invoke(args, CallOrigin.MODEL) }

    private fun only(): Reminder = g.store.all().single()

    private fun fireAt(i: Instant) {
        g.clock.now = i
        g.engine.onFired(only().id)
    }

    @Test fun approvalCardShowsTheInterval() {
        val set = tool(ToolNames.SET_REMINDER)
        assertEquals(
            "set a reminder \"water plants\" for 8:00 AM tomorrow, every 2 days",
            set.approvalSummary("""{"text":"water plants","at":"2026-10-30T08:00","repeat":{"freq":"daily","interval":2}}"""),
        )
        assertEquals(
            "set a reminder \"bins\" for 7:00 PM on Mon, Nov 2, every 2 weeks on Mon",
            set.approvalSummary("""{"text":"bins","at":"2026-11-02T19:00","repeat":{"freq":"weekly","interval":2,"days":["MON"]}}"""),
        )
        assertEquals(
            "set a reminder \"water plants\" for 8:00 AM tomorrow, every day",
            set.approvalSummary("""{"text":"water plants","at":"2026-10-30T08:00","repeat":{"freq":"daily","interval":1}}"""),
        )
    }

    @Test fun setStoresTheIntervalAndFiringMovesByIt() {
        val r = set("""{"text":"water plants","at":"2026-10-30T08:00","repeat":{"freq":"daily","interval":2}}""")
        assertTrue(r.message, r.ok)
        assertEquals("Reminder set: \"water plants\" at 8:00 AM tomorrow, every 2 days.", r.message)
        val data = r.data!!.json()
        assertEquals(2, data.getJSONObject("repeat").getInt("interval"))
        assertEquals("every 2 days", data.getString("repeat_label"))
        assertEquals(Repeat(Freq.DAILY, interval = 2), only().repeat)
        assertEquals(dt(2026, 10, 30), only().anchor)
        fireAt(at(2026, 10, 30, 8))
        assertEquals(dt(2026, 11, 1), local(only().triggerAtMillis))
        assertEquals(only().triggerAtMillis, g.scheduler.scheduled[only().id])
        fireAt(at(2026, 11, 1, 8))
        assertEquals(dt(2026, 11, 3), local(only().triggerAtMillis))
        assertEquals(3, only().occurrence)
    }

    @Test fun everyTwoWeeksOnMondayEndToEnd() {
        assertTrue(set("""{"text":"bins","at":"2026-10-29T19:00","repeat":{"freq":"weekly","interval":2,"days":["MON"]}}""").ok)
        assertEquals(dt(2026, 11, 2, 19), local(only().triggerAtMillis))
        fireAt(at(2026, 11, 2, 19))
        assertEquals(dt(2026, 11, 16, 19), local(only().triggerAtMillis))
    }

    @Test fun setRejectsBadIntervalsWithoutSavingAnything() {
        for (bad in listOf(
            """{"freq":"daily","interval":0}""",
            """{"freq":"daily","interval":-3}""",
            """{"freq":"weekly","interval":60}""",
            """{"freq":"weekdays","interval":2}""",
            """{"freq":"daily","interval":"often"}""",
        )) {
            val r = set("""{"text":"x","at":"2026-10-30T08:00","repeat":$bad}""")
            assertFalse(bad, r.ok)
            assertEquals(bad, "invalid_args", r.data!!.json().getString("error"))
        }
        assertTrue(g.store.all().isEmpty())
        assertTrue(g.scheduler.scheduled.isEmpty())
    }

    @Test fun rebootRescheduleCatchesUpOnTheAnchorsPhase() {
        // Every 3 days at 8 AM from Oct 20, last armed for Oct 23; the phone was off until now (Thu Oct 29 2 PM).
        val oct23 = at(2026, 10, 23, 8)
        g.store.upsert(
            Reminder(
                "d",
                "pills",
                oct23.toEpochMilli(),
                Repeat(Freq.DAILY, interval = 3),
                at(2026, 10, 20, 8).toEpochMilli(),
                z.id,
                anchor = dt(2026, 10, 20),
                occurrence = 2,
            ),
        )
        g.engine.rescheduleAll()
        assertEquals(TEST_NOW.toEpochMilli() + ReminderEngine.OVERDUE_DELAY_MS, g.scheduler.scheduled["d"])
        fireAt(TEST_NOW.plusMillis(ReminderEngine.OVERDUE_DELAY_MS))
        assertEquals("one missed showing, not three", 1, g.notifier.shown.size)
        val next = only()
        assertEquals("Oct 26 and 29 were missed; next on the same phase", dt(2026, 11, 1), local(next.triggerAtMillis))
        assertEquals(5, next.occurrence)
        // Another boot replays nothing and keeps the same next occurrence.
        g.engine.rescheduleAll()
        assertEquals(next.triggerAtMillis, g.scheduler.scheduled["d"])
        assertEquals(next, only())
    }

    @Test fun timeZoneChangeKeepsThePhase() {
        set("""{"text":"x","at":"2026-10-30T08:00","repeat":{"freq":"daily","interval":2}}""")
        fireAt(at(2026, 10, 30, 8)) // next: Sun Nov 1
        g.clock.zone0 = ZoneId.of("America/Toronto")
        g.engine.rescheduleAll()
        val r = only()
        assertEquals(dt(2026, 11, 1), Instant.ofEpochMilli(r.triggerAtMillis).atZone(g.clock.zone0).toLocalDateTime())
        assertEquals(2, r.repeat.interval)
    }

    @Test fun editKeepsOrChangesTheInterval() =
        runBlocking {
            set("""{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"daily","interval":2}}""")
            val id = only().id
            assertTrue(tool(ToolNames.EDIT_REMINDER).invoke("""{"id":"$id","text":"vitamins"}""", CallOrigin.MODEL).ok)
            assertEquals(2, only().repeat.interval)
            val r =
                tool(ToolNames.EDIT_REMINDER).invoke(
                    """{"id":"$id","repeat":{"freq":"weekly","interval":3,"days":["TUE"]}}""",
                    CallOrigin.MODEL,
                )
            assertTrue(r.message, r.ok)
            assertEquals(Repeat(Freq.WEEKLY, setOf(DayOfWeek.TUESDAY), interval = 3), only().repeat)
            assertTrue(r.message, r.message.contains("every 3 weeks on Tue"))
            val bad = tool(ToolNames.EDIT_REMINDER).invoke("""{"id":"$id","repeat":{"freq":"daily","interval":0}}""", CallOrigin.MODEL)
            assertFalse(bad.ok)
            assertEquals(3, only().repeat.interval)
        }

    // ---- storage ----

    @Test fun storedRulesWithoutIntervalLoadAsIntervalOne() {
        val f = tmp.newFile("reminders.json")
        val t = at(2026, 10, 30, 8).toEpochMilli()
        f.writeText(
            """{"version":2,"reminders":[
            {"id":"a","text":"pills","at_epoch_ms":$t,"created_at_epoch_ms":1,"repeat":{"freq":"daily"},"zone":"America/Edmonton",
             "anchor":"2026-10-30T08:00"},
            {"id":"b","text":"gym","at_epoch_ms":$t,"created_at_epoch_ms":2,"repeat":{"freq":"weekly","days":["FRI"]},
             "zone":"America/Edmonton","anchor":"2026-10-30T08:00"},
            {"id":"c","text":"rent","at_epoch_ms":$t,"created_at_epoch_ms":3,"repeat":{"freq":"monthly","interval":0}},
            {"id":"d","text":"x","at_epoch_ms":$t,"created_at_epoch_ms":4,"repeat":{"freq":"weekdays","interval":4}},
            {"id":"e","text":"legacy","at_epoch_ms":$t,"created_at_epoch_ms":5,"repeat":"daily"}
            ]}""",
        )
        val store = JsonFileReminderStore(f)
        val byId = store.all().associateBy { it.id }
        assertEquals(Repeat.DAILY, byId.getValue("a").repeat)
        assertEquals(Repeat(Freq.WEEKLY, setOf(DayOfWeek.FRIDAY)), byId.getValue("b").repeat)
        assertEquals("out of range reads as 1", 1, byId.getValue("c").repeat.interval)
        assertEquals("weekdays never skip", 1, byId.getValue("d").repeat.interval)
        assertEquals(Repeat.DAILY, byId.getValue("e").repeat)
        // They still fire and move on by one period.
        val e = ReminderEngine(store, FakeScheduler(), FakeNotifier(), MutableClock(at(2026, 10, 30, 8)))
        e.onFired("a")
        e.onFired("b")
        assertEquals(dt(2026, 10, 31), local(store.get("a")!!.triggerAtMillis))
        assertEquals(dt(2026, 11, 6), local(store.get("b")!!.triggerAtMillis))
    }

    @Test fun intervalSurvivesAStorageRoundTrip() {
        val f = tmp.newFile("r.json")
        val r =
            Reminder(
                "x",
                "bins",
                1_000,
                Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY), interval = 2),
                5,
                "America/Edmonton",
                anchor = dt(2026, 11, 2, 19),
            )
        JsonFileReminderStore(f).upsert(r)
        assertEquals(r, JsonFileReminderStore(f).all().single())
        val stored = JSONObject(f.readText()).getJSONArray("reminders").getJSONObject(0).getJSONObject("repeat")
        assertEquals(2, stored.getInt("interval"))
    }
}
