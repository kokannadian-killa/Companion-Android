package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.reminders.AndroidReminderNotifier
import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.JsonFileReminderStore
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderActions
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/** Recurring reminders end to end on fakes: set, fire → re-arm, missed catch-up, edit, cancel scopes, snooze / done. */
class RecurringRemindersTest {
    @get:Rule val tmp = TemporaryFolder()

    private val g = TestGraph()

    private fun tool(name: String) = g.graph.tools.single { it.name == name }

    private fun at(
        y: Int,
        m: Int,
        d: Int,
        h: Int,
        min: Int = 0,
    ): Instant = LocalDateTime.of(y, m, d, h, min).atZone(TEST_ZONE).toInstant()

    private fun local(ms: Long) = Instant.ofEpochMilli(ms).atZone(TEST_ZONE).toLocalDateTime()

    private fun set(args: String) = runBlocking { tool(ToolNames.SET_REMINDER).invoke(args, CallOrigin.MODEL) }

    private fun only(): Reminder = g.store.all().single()

    private fun fireAt(i: Instant) {
        g.clock.now = i
        g.engine.onFired(only().id)
    }

    // ---- set_reminder with a typed repeat ----

    @Test fun setWithTypedRepeatStoresTheRuleAndArmsOnlyTheFirst() {
        val r = set("""{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"weekdays","count":5}}""")
        assertTrue(r.message, r.ok)
        assertEquals("Reminder set: \"pills\" at 8:00 AM tomorrow, every weekday, 5 times in all.", r.message)
        val data = r.data!!.json()
        assertEquals("weekdays", data.getJSONObject("repeat").getString("freq"))
        assertEquals("every weekday, 5 times in all", data.getString("repeat_label"))
        val s = only()
        assertEquals(Repeat(Freq.WEEKDAYS, count = 5), s.repeat)
        assertEquals(LocalDateTime.of(2026, 10, 30, 8, 0), s.anchor)
        assertEquals(TEST_ZONE.id, s.zoneId)
        assertEquals(mapOf(s.id to at(2026, 10, 30, 8).toEpochMilli()), g.scheduler.scheduled.toMap())
    }

    @Test fun setRejectsBadRepeatsWithoutSavingAnything() {
        for (bad in listOf(
            """{"freq":"hourly"}""",
            """{"freq":"daily","days":["MON"]}""",
            """{"freq":"weekly","days":["XYZ"]}""",
            """{"freq":"daily","until":"2026-10-01"}""",
            """{"freq":"daily","count":0}""",
        )) {
            val r = set("""{"text":"x","at":"2026-10-30T08:00","repeat":$bad}""")
            assertFalse(bad, r.ok)
            assertEquals(bad, "invalid_args", r.data!!.json().getString("error"))
        }
        assertTrue(g.store.all().isEmpty())
        assertTrue(g.scheduler.scheduled.isEmpty())
    }

    @Test fun weeklyOnDaysStartsOnTheFirstChosenDay() {
        // Thu Oct 29 asking for Mon/Wed at 18:00 → Mon Nov 2.
        assertTrue(set("""{"text":"gym","at":"2026-10-29T18:00","repeat":{"freq":"weekly","days":["MON","WED"]}}""").ok)
        assertEquals(LocalDateTime.of(2026, 11, 2, 18, 0), local(only().triggerAtMillis))
    }

    // ---- fire → re-arm ----

    @Test fun firingShowsThenArmsTheNextOccurrence() {
        set("""{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""")
        fireAt(at(2026, 10, 30, 8))
        assertEquals(1, g.notifier.delivered.size)
        assertTrue("on time is not missed", g.notifier.shownMissed.isEmpty())
        val next = only()
        assertEquals(LocalDateTime.of(2026, 10, 31, 8, 0), local(next.triggerAtMillis))
        assertEquals(2, next.occurrence)
        assertEquals(next.triggerAtMillis, g.scheduler.scheduled[next.id])
        // Across fall-back (Nov 1): still 8:00 local.
        fireAt(at(2026, 10, 31, 8))
        assertEquals(LocalDateTime.of(2026, 11, 1, 8, 0), local(only().triggerAtMillis))
    }

    @Test fun lastOfACountedSeriesIsRemovedAfterShowing() {
        set("""{"text":"x","at":"2026-10-30T08:00","repeat":{"freq":"monthly","count":2}}""")
        fireAt(at(2026, 10, 30, 8))
        assertEquals(LocalDateTime.of(2026, 11, 30, 8, 0), local(only().triggerAtMillis))
        fireAt(at(2026, 11, 30, 8))
        assertTrue(g.store.all().isEmpty())
        assertTrue(g.scheduler.scheduled.isEmpty())
        assertEquals(2, g.notifier.delivered.size)
    }

    @Test fun untilEndsTheSeries() {
        set("""{"text":"x","at":"2026-10-30T08:00","repeat":{"freq":"daily","until":"2026-10-31"}}""")
        fireAt(at(2026, 10, 30, 8))
        fireAt(at(2026, 10, 31, 8))
        assertTrue(g.store.all().isEmpty())
    }

    @Test fun earlyAlarmOnlyReArms() {
        set("""{"text":"x","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""")
        fireAt(at(2026, 10, 30, 7, 50))
        assertTrue(g.notifier.shown.isEmpty())
        assertEquals(at(2026, 10, 30, 8).toEpochMilli(), only().triggerAtMillis)
    }

    // ---- missed occurrences ----

    @Test fun rescheduleAllWithMissedOccurrencesShowsOneMissedThenMovesOn() {
        // A daily 8 AM pills reminder last armed for Oct 20; the phone was off until now (Thu Oct 29 14:00).
        val oct20 = at(2026, 10, 20, 8)
        g.store.upsert(
            Reminder(
                "d",
                "pills",
                oct20.toEpochMilli(),
                Repeat(Freq.DAILY, count = 30),
                oct20.toEpochMilli(),
                TEST_ZONE.id,
                anchor = LocalDateTime.of(2026, 10, 20, 8, 0),
            ),
        )
        g.engine.rescheduleAll()
        assertEquals(TEST_NOW.toEpochMilli() + ReminderEngine.OVERDUE_DELAY_MS, g.scheduler.scheduled["d"])
        fireAt(TEST_NOW.plusMillis(ReminderEngine.OVERDUE_DELAY_MS))
        assertEquals("one notification, not nine", 1, g.notifier.shown.size)
        assertEquals(1, g.notifier.shownMissed.size)
        val next = only()
        assertEquals(LocalDateTime.of(2026, 10, 30, 8, 0), local(next.triggerAtMillis))
        assertEquals("skipped ones count toward count", 11, next.occurrence)
        assertFalse(next.missed)
        // A second reschedule (another boot) doesn't replay anything.
        g.engine.rescheduleAll()
        assertEquals(next.triggerAtMillis, g.scheduler.scheduled["d"])
        assertEquals(1, g.notifier.shown.size)
    }

    @Test fun inexactLatenessIsNotCalledMissed() {
        set("""{"text":"x","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""")
        fireAt(at(2026, 10, 30, 8).plus(Duration.ofMinutes(55)))
        assertTrue(g.notifier.shownMissed.isEmpty())
        fireAt(at(2026, 10, 31, 8).plus(Duration.ofHours(3)))
        assertEquals(1, g.notifier.shownMissed.size)
    }

    @Test fun timeZoneChangeRecomputesTheNextOccurrenceAtTheSameLocalTime() {
        set("""{"text":"x","at":"2026-10-30T08:00","repeat":{"freq":"weekdays"}}""")
        g.clock.zone0 = java.time.ZoneId.of("America/Toronto")
        g.engine.rescheduleAll()
        val r = only()
        assertEquals("America/Toronto", r.zoneId)
        assertEquals(LocalDateTime.of(2026, 10, 30, 8, 0), Instant.ofEpochMilli(r.triggerAtMillis).atZone(g.clock.zone0).toLocalDateTime())
    }

    // ---- edit_reminder ----

    @Test fun editNeedsAllowAndShowsOldToNew() =
        runBlocking {
            set("""{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""")
            val id = only().id
            val reg = ToolRegistry(g.graph.tools)
            assertTrue(tool(ToolNames.EDIT_REMINDER).requiresConfirmation)
            assertFalse(reg.canAutoApprove(ToolNames.EDIT_REMINDER))
            assertFalse(reg.setAutoApprove(ToolNames.EDIT_REMINDER, true))
            val ask = reg.dispatch(ToolNames.EDIT_REMINDER, """{"id":"$id","at":"2026-10-30T09:30","repeat":{"freq":"weekdays"}}""")
            assertFalse(ask.ok)
            assertEquals(
                "change your reminder \"pills\" every day, next at 8:00 AM tomorrow → \"pills\" every weekday, next at 9:30 AM tomorrow",
                ask.approvalRequest!!.summary,
            )
            assertEquals("not changed before Allow", Repeat.DAILY, only().repeat)
            val done = reg.dispatch(ToolNames.EDIT_REMINDER, ask.approvalRequest!!.argsJson, reg.approve(ask.approvalRequest!!.id))
            assertTrue(done.message, done.ok)
            assertEquals(Repeat.WEEKDAYS, only().repeat)
            assertEquals(LocalDateTime.of(2026, 10, 30, 9, 30), local(only().triggerAtMillis))
            assertEquals(only().triggerAtMillis, g.scheduler.scheduled[id])
            assertEquals(
                "pills",
                done.data!!
                    .json()
                    .getJSONObject("previous")
                    .getString("text"),
            )
        }

    @Test fun editInMinutesIsBoundToAnAbsoluteTime() {
        set("""{"text":"x","in_minutes":30}""")
        val id = only().id
        val bound = tool(ToolNames.EDIT_REMINDER).bindForApproval("""{"id":"$id","in_minutes":90}""")
        val args = (bound as com.kokannadian.companion.core.tools.ApprovalBinding.Bind).argsJson.json()
        assertEquals("2026-10-29T15:30-06:00", args.getString("at"))
        assertFalse(args.has("in_minutes"))
    }

    @Test fun editTextOnlyKeepsTheSeriesPosition() =
        runBlocking {
            set("""{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"daily","count":5}}""")
            fireAt(at(2026, 10, 30, 8))
            val before = only()
            val r = tool(ToolNames.EDIT_REMINDER).invoke("""{"id":"${before.id}","text":"vitamins"}""", CallOrigin.MODEL)
            assertTrue(r.message, r.ok)
            assertEquals(before.copy(text = "vitamins"), only())
        }

    @Test fun repeatNullStopsRepeating() =
        runBlocking {
            set("""{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""")
            val id = only().id
            val r = tool(ToolNames.EDIT_REMINDER).invoke("""{"id":"$id","repeat":null}""", CallOrigin.MODEL)
            assertTrue(r.message, r.ok)
            assertEquals("Changed your reminder to \"pills\" at 8:00 AM tomorrow.", r.message)
            assertEquals(Repeat.NONE, only().repeat)
            fireAt(at(2026, 10, 30, 8))
            assertTrue("one-time now: gone after showing", g.store.all().isEmpty())
        }

    @Test fun editIsAtomicWhenArmingFails() =
        runBlocking {
            set("""{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""")
            val old = only()
            val armedBefore = g.scheduler.scheduled.toMap()
            g.scheduler.failSchedule =
                { r -> if (r.text == "vitamins") IllegalStateException("Maximum limit of concurrent alarms") else null }
            val r =
                tool(ToolNames.EDIT_REMINDER)
                    .invoke("""{"id":"${old.id}","text":"vitamins","at":"2026-10-30T10:00"}""", CallOrigin.MODEL)
            assertFalse(r.ok)
            assertEquals("internal", r.data!!.json().getString("error"))
            assertEquals("old reminder restored", old, only())
            assertEquals("old alarm re-armed", armedBefore, g.scheduler.scheduled.toMap())
        }

    @Test fun editRejectsWithoutACard() {
        set("""{"text":"x","at":"2026-10-30T08:00"}""")
        val id = only().id
        val t = tool(ToolNames.EDIT_REMINDER)

        fun reject(args: String): String {
            val b = t.bindForApproval(args)
            assertTrue(args, b is com.kokannadian.companion.core.tools.ApprovalBinding.Reject)
            return (b as com.kokannadian.companion.core.tools.ApprovalBinding.Reject)
                .result.data!!
                .json()
                .getString("error")
        }
        assertEquals("invalid_args", reject("""{"id":"$id"}"""))
        assertEquals("invalid_args", reject("""{"text":"y"}"""))
        assertEquals("invalid_args", reject("""{"id":"$id","at":"2026-10-01T08:00"}"""))
        assertEquals("invalid_args", reject("""{"id":"$id","repeat":{"freq":"fortnightly"}}"""))
        assertEquals("not_found", reject("""{"id":"nope","text":"y"}"""))
        assertEquals("no_change", reject("""{"id":"$id","text":"x"}"""))
    }

    // ---- cancel_reminder scopes ----

    @Test fun cancelNextSkipsOneAndKeepsTheSeries() =
        runBlocking {
            set("""{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""")
            val id = only().id
            val reg = ToolRegistry(g.graph.tools)
            val ask = reg.dispatch(ToolNames.CANCEL_REMINDER, """{"id":"$id","scope":"next"}""")
            assertEquals(
                "skip the next one of your reminder \"pills\" every day, next at 8:00 AM tomorrow (it keeps repeating)",
                ask.approvalRequest!!.summary,
            )
            assertEquals(at(2026, 10, 30, 8).toEpochMilli(), only().triggerAtMillis)
            val done = reg.dispatch(ToolNames.CANCEL_REMINDER, ask.approvalRequest!!.argsJson, reg.approve(ask.approvalRequest!!.id))
            assertTrue(done.message, done.ok)
            assertEquals(LocalDateTime.of(2026, 10, 31, 8, 0), local(only().triggerAtMillis))
            assertEquals(only().triggerAtMillis, g.scheduler.scheduled[id])
        }

    @Test fun cancelAllIsTheDefaultAndNeedsAllow() =
        runBlocking {
            set("""{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""")
            val reg = ToolRegistry(g.graph.tools)
            val ask = reg.dispatch(ToolNames.CANCEL_REMINDER, """{"text":"pills"}""")
            assertEquals(
                "cancel your repeating reminder \"pills\" every day, next at 8:00 AM tomorrow, all future ones",
                ask.approvalRequest!!.summary,
            )
            assertNotNull(only())
            assertTrue(reg.dispatch(ToolNames.CANCEL_REMINDER, ask.approvalRequest!!.argsJson, reg.approve(ask.approvalRequest!!.id)).ok)
            assertTrue(g.store.all().isEmpty())
            assertTrue(g.scheduler.scheduled.isEmpty())
        }

    @Test fun skippingTheLastOneCancelsAndBadScopeIsRejected() =
        runBlocking {
            set("""{"text":"x","at":"2026-10-30T08:00","repeat":{"freq":"daily","count":1}}""")
            val id = only().id
            val t = tool(ToolNames.CANCEL_REMINDER)
            assertEquals(
                "invalid_args",
                t
                    .invoke("""{"id":"$id","scope":"some"}""", CallOrigin.MODEL)
                    .data!!
                    .json()
                    .getString("error"),
            )
            val r = t.invoke("""{"id":"$id","scope":"next"}""", CallOrigin.MODEL)
            assertTrue(r.message, r.ok)
            assertTrue(g.store.all().isEmpty())
        }

    @Test fun skipNextIsAtomic() {
        set("""{"text":"x","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""")
        val old = only()
        g.scheduler.failSchedule = { r -> if (r.triggerAtMillis != old.triggerAtMillis) IllegalStateException("refused") else null }
        val r = runBlocking { tool(ToolNames.CANCEL_REMINDER).invoke("""{"id":"${old.id}","scope":"next"}""", CallOrigin.MODEL) }
        assertFalse(r.ok)
        assertEquals(old, only())
        assertEquals(old.triggerAtMillis, g.scheduler.scheduled[old.id])
    }

    // ---- snooze / done ----

    @Test fun snoozeBringsBackAOneTimeReminderTenMinutesLaterSameId() {
        set("""{"text":"call mom","at":"2026-10-29T15:00"}""")
        val id = only().id
        fireAt(at(2026, 10, 29, 15))
        assertTrue(g.store.all().isEmpty())
        assertTrue(ReminderActions.handle(AndroidReminderNotifier.ACTION_SNOOZE, id, "call mom", g.engine))
        val s = only()
        assertEquals(id, s.id)
        assertEquals("call mom", s.text)
        assertEquals(at(2026, 10, 29, 15, 10).toEpochMilli(), s.triggerAtMillis)
        assertEquals(s.triggerAtMillis, g.scheduler.scheduled[id])
        assertEquals(listOf(id), g.notifier.dismissed)
        fireAt(at(2026, 10, 29, 15, 10))
        assertEquals(2, g.notifier.delivered.size)
        assertTrue(g.store.all().isEmpty())
    }

    @Test fun snoozeOnARepeatingReminderIsOneOffAndTheSeriesContinues() {
        set("""{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""")
        fireAt(at(2026, 10, 30, 8))
        val id = only().id
        val series = only().triggerAtMillis // Oct 31 08:00
        g.engine.snooze(id, "pills")
        assertEquals(at(2026, 10, 30, 8, 10).toEpochMilli(), only().snoozeAtMillis)
        assertEquals("alarm at the snooze", at(2026, 10, 30, 8, 10).toEpochMilli(), g.scheduler.scheduled[id])
        assertEquals(series, only().triggerAtMillis)
        fireAt(at(2026, 10, 30, 8, 10))
        assertEquals(2, g.notifier.delivered.size)
        assertNull(only().snoozeAtMillis)
        assertEquals(series, only().triggerAtMillis)
        assertEquals("back to the series", series, g.scheduler.scheduled[id])
    }

    @Test fun doneDismissesAndDropsAPendingSnooze() {
        set("""{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""")
        fireAt(at(2026, 10, 30, 8))
        val id = only().id
        g.engine.snooze(id, "pills")
        assertTrue(ReminderActions.handle(AndroidReminderNotifier.ACTION_DONE, id, "pills", g.engine))
        assertNull(only().snoozeAtMillis)
        assertEquals(only().triggerAtMillis, g.scheduler.scheduled[id])
        assertEquals(listOf(id, id), g.notifier.dismissed)
        // Done on a one-time reminder that is already gone: just dismisses.
        assertTrue(ReminderActions.handle(AndroidReminderNotifier.ACTION_DONE, "gone", "", g.engine))
        assertFalse(ReminderActions.handle("other", id, "", g.engine))
    }

    @Test fun snoozeFailureLeavesTheOldState() {
        set("""{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""")
        val old = only()
        g.scheduler.failSchedule = { r -> if (r.snoozeAtMillis != null) IllegalStateException("refused") else null }
        assertFalse(ReminderActions.handle(AndroidReminderNotifier.ACTION_SNOOZE, old.id, "pills", g.engine))
        assertEquals(old, only())
    }

    // ---- list ----

    @Test fun listShowsTheRuleAndTheNextTime() =
        runBlocking {
            set("""{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"weekly","days":["FRI","MON"]}}""")
            set("""{"text":"call mom","at":"2026-10-29T18:00"}""")
            val r = tool(ToolNames.LIST_REMINDERS).invoke("{}", CallOrigin.MODEL)
            assertEquals(
                "You have 2 reminders: \"call mom\" at 6:00 PM today; \"pills\" every week on Mon, Fri, next at 8:00 AM tomorrow.",
                r.message,
            )
            val arr = r.data!!.json().getJSONArray("reminders")
            assertTrue(arr.getJSONObject(0).isNull("repeat"))
            assertEquals("", arr.getJSONObject(0).getString("repeat_label"))
            assertEquals("every week on Mon, Fri", arr.getJSONObject(1).getString("repeat_label"))
        }

    // ---- store schema v1 → v2 ----

    @Test fun v1FileLoadsAndIsRewrittenAsV2() {
        val f = tmp.newFile("companion_reminders.json")
        val t = at(2026, 10, 30, 8).toEpochMilli()
        f.writeText(
            """{"version":1,"reminders":[
            {"id":"a","text":"pills","at_epoch_ms":$t,"repeat":"daily","created_at_epoch_ms":1,"zone":"America/Edmonton"},
            {"id":"b","text":"call","at_epoch_ms":$t,"repeat":"none","created_at_epoch_ms":2},
            {"id":"c","text":"bins","at_epoch_ms":$t,"created_at_epoch_ms":3,"missed":true},
            {"id":"d","text":"gym","at_epoch_ms":$t,"repeat":"weekly","created_at_epoch_ms":4}
            ]}""",
        )
        val s1 = JsonFileReminderStore(f)
        val loaded = s1.all().associateBy { it.id }
        assertEquals(Repeat.DAILY, loaded.getValue("a").repeat)
        assertEquals(Repeat.NONE, loaded.getValue("b").repeat)
        assertEquals(Repeat.NONE, loaded.getValue("c").repeat)
        assertTrue(loaded.getValue("c").missed)
        assertEquals(Repeat.WEEKLY, loaded.getValue("d").repeat)
        assertNull(loaded.getValue("a").anchor)
        assertEquals(1, loaded.getValue("a").occurrence)
        // A legacy weekly fires and moves a week on, at the same local time.
        val e = ReminderEngine(s1, FakeScheduler(), FakeNotifier(), MutableClock(at(2026, 10, 30, 8)))
        e.onFired("d")
        assertEquals(LocalDateTime.of(2026, 11, 6, 8, 0), local(s1.get("d")!!.triggerAtMillis))

        val doc = JSONObject(f.readText())
        assertEquals(JsonFileReminderStore.SCHEMA_VERSION, doc.getInt("version"))
        val byId =
            (0 until doc.getJSONArray("reminders").length())
                .map {
                    doc.getJSONArray("reminders").getJSONObject(it)
                }.associateBy { it.getString("id") }
        assertEquals("daily", byId.getValue("a").getJSONObject("repeat").getString("freq"))
        assertFalse("one-time: no repeat key", byId.getValue("b").has("repeat"))
        assertEquals(s1.all(), JsonFileReminderStore(f).all())
    }

    @Test fun v2RoundTripKeepsEveryField() {
        val f = tmp.newFile("r.json")
        val r =
            Reminder(
                "x",
                "gym",
                1_000,
                Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY), LocalDate.of(2027, 1, 1), 9),
                5,
                "America/Edmonton",
                missed = true,
                anchor = LocalDateTime.of(2026, 11, 2, 18, 0),
                occurrence = 3,
                snoozeAtMillis = 900,
            )
        JsonFileReminderStore(f).upsert(r)
        assertEquals(listOf(r), JsonFileReminderStore(f).all())
    }
}
