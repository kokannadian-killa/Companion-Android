package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.reminders.ReminderNotifier
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.actions.reminders.RescheduleBroadcast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId

/** JVM tests for the hardening rules in ReminderEngine (QA review of #21). Android-side: AlarmSchedulerRobolectricTest. */
class ReminderReliabilityTest {
    private fun reminder(
        id: String,
        inMin: Long,
        repeat: Repeat = Repeat.NONE,
        zone: String? = null,
    ) = Reminder(id, "text $id", TEST_NOW.plus(Duration.ofMinutes(inMin)).toEpochMilli(), repeat, TEST_NOW.toEpochMilli(), zone)

    // ---- notify failure -------------------------------------------------------------------------------------------

    @Test fun failedNotifyKeepsTheReminderAsMissedAndLogs() {
        val g = TestGraph(notifier = FakeNotifier(result = false))
        g.engine.add(reminder("a", 2))
        g.clock.now = TEST_NOW.plusSeconds(120)
        g.engine.onFired("a")
        val kept = g.store.get("a")
        assertTrue("kept, not deleted", kept != null && kept.missed)
        assertNull("no retry loop until the next re-arm", g.scheduler.scheduled["a"])
        assertEquals(1, g.log.size)
    }

    @Test fun missedReminderIsRetriedOnTheNextRescheduleAndThenRemoved() {
        val g = TestGraph(notifier = FakeNotifier(result = false))
        g.engine.add(reminder("a", 2))
        g.clock.now = TEST_NOW.plusSeconds(120)
        g.engine.onFired("a")
        // Notifications turned back on, app reopened.
        g.notifier.result = true
        g.engine.rescheduleAll()
        assertEquals(g.clock.millis() + ReminderEngine.OVERDUE_DELAY_MS, g.scheduler.scheduled["a"])
        g.clock.now = g.clock.now.plusSeconds(5)
        g.engine.onFired("a")
        assertEquals(listOf("a"), g.notifier.delivered.map { it.id })
        assertNull(g.store.get("a"))
    }

    @Test fun throwingNotifierCountsAsAFailedNotify() {
        val g = TestGraph()
        val engine =
            ReminderEngine(
                g.store,
                g.scheduler,
                object : ReminderNotifier {
                    override fun show(
                        reminder: Reminder,
                        missed: Boolean,
                    ): Boolean = throw SecurityException("revoked")
                },
                g.clock,
            )
        engine.add(reminder("a", 2))
        g.clock.now = TEST_NOW.plusSeconds(120)
        engine.onFired("a")
        assertTrue(g.store.get("a")!!.missed)
    }

    @Test fun failedNotifyOnARepeatStillAdvancesAndFlagsMissed() {
        val g = TestGraph(notifier = FakeNotifier(result = false))
        g.engine.add(reminder("d", 2, Repeat.DAILY))
        g.clock.now = TEST_NOW.plusSeconds(120)
        g.engine.onFired("d")
        val r = g.store.get("d")!!
        assertTrue(r.missed)
        assertEquals(TEST_NOW.plusSeconds(120).plus(Duration.ofDays(1)).toEpochMilli(), r.triggerAtMillis)
        // Next successful delivery clears the flag.
        g.notifier.result = true
        g.clock.now = java.time.Instant.ofEpochMilli(r.triggerAtMillis)
        g.engine.onFired("d")
        assertFalse(g.store.get("d")!!.missed)
    }

    // ---- safety-net dedupe (primary + backup alarm both deliver) ---------------------------------------------------

    @Test fun secondAlarmForAOneShotDoesNotNotifyAgain() {
        val g = TestGraph()
        g.engine.add(reminder("a", 2))
        g.clock.now = TEST_NOW.plusSeconds(120)
        g.engine.onFired("a") // exact primary
        g.clock.now = TEST_NOW.plusSeconds(600)
        g.engine.onFired("a") // inexact safety net, already in flight
        assertEquals(1, g.notifier.shown.size)
        assertNull(g.scheduler.scheduled["a"])
    }

    @Test fun lateSafetyNetForARepeatOnlyReArms() {
        val g = TestGraph()
        g.engine.add(reminder("d", 2, Repeat.DAILY))
        g.clock.now = TEST_NOW.plusSeconds(120)
        g.engine.onFired("d")
        g.clock.now = TEST_NOW.plusSeconds(1_800) // backup 28 min later
        g.engine.onFired("d")
        assertEquals(1, g.notifier.shown.size)
        assertEquals(g.store.get("d")!!.triggerAtMillis, g.scheduler.scheduled["d"])
    }

    @Test fun safetyNetFiresWhenThePrimaryWasLost() {
        // Exact access revoked: the system deleted the exact alarm, only the inexact backup is delivered, late.
        val g = TestGraph()
        g.engine.add(reminder("a", 2))
        g.clock.now = TEST_NOW.plus(Duration.ofMinutes(40))
        g.engine.onFired("a")
        assertEquals(listOf("a"), g.notifier.shown.map { it.id })
    }

    // ---- start-up reschedule ----------------------------------------------------------------------------------------

    @Test fun rescheduleAllIsIdempotent() {
        val g = TestGraph()
        g.store.upsert(reminder("past", -10))
        g.store.upsert(reminder("future", 10, Repeat.DAILY, TEST_ZONE.id))
        g.engine.rescheduleAll()
        val first = g.scheduler.scheduled.toMap()
        val stored = g.store.all()
        g.engine.rescheduleAll()
        assertEquals(first, g.scheduler.scheduled)
        assertEquals(stored, g.store.all())
        assertTrue(g.notifier.shown.isEmpty())
    }

    @Test fun ensureStartedRunsOncePerProcess() {
        val g = TestGraph(permissions = FakePermissions(exact = false), prompt = FakePromptMemory(last = true))
        g.store.upsert(reminder("a", 10))
        g.graph.ensureStarted()
        assertEquals(false, g.prompt.last) // access state recorded
        g.scheduler.scheduled.clear()
        g.graph.ensureStarted()
        assertTrue("second call is a no-op", g.scheduler.scheduled.isEmpty())
        // Boot in the same process: no second re-arm either.
        RescheduleBroadcast.handle(RescheduleBroadcast.ACTION_BOOT_COMPLETED, g.engine, g.graph.exactAccess, g.graph::ensureStarted)
        assertTrue(g.scheduler.scheduled.isEmpty())
    }

    @Test fun overdueRepeatFiresOnceThenMovesToTheNextFutureTime() {
        val g = TestGraph()
        // Daily 8 AM, last armed three days ago; the phone was off / force-stopped since.
        val eightAm = LocalDateTime.of(2026, 10, 26, 8, 0).atZone(TEST_ZONE).toInstant()
        g.store.upsert(Reminder("d", "pills", eightAm.toEpochMilli(), Repeat.DAILY, eightAm.toEpochMilli(), TEST_ZONE.id))
        g.engine.rescheduleAll()
        g.clock.now = TEST_NOW.plusSeconds(5)
        g.engine.onFired("d")
        assertEquals(1, g.notifier.shown.size)
        val next = LocalDateTime.of(2026, 10, 30, 8, 0).atZone(TEST_ZONE).toInstant()
        assertEquals(next.toEpochMilli(), g.store.get("d")!!.triggerAtMillis)
    }

    // ---- time / time-zone changes -----------------------------------------------------------------------------------

    @Test fun timeZoneChangeKeepsTheLocalTimeOfRepeatsAndTheInstantOfOneShots() {
        val g = TestGraph()
        val eightAm = LocalDateTime.of(2026, 10, 30, 8, 0).atZone(TEST_ZONE).toInstant()
        g.store.upsert(Reminder("d", "pills", eightAm.toEpochMilli(), Repeat.DAILY, TEST_NOW.toEpochMilli(), TEST_ZONE.id))
        g.store.upsert(reminder("once", 60))
        val toronto = ZoneId.of("America/Toronto")
        g.clock.zone0 = toronto
        assertTrue(RescheduleBroadcast.handle(RescheduleBroadcast.ACTION_TIMEZONE_CHANGED, g.engine, g.graph.exactAccess))
        val d = g.store.get("d")!!
        assertEquals(
            LocalDateTime
                .of(2026, 10, 30, 8, 0)
                .atZone(toronto)
                .toInstant()
                .toEpochMilli(),
            d.triggerAtMillis,
        )
        assertEquals(toronto.id, d.zoneId)
        assertEquals(d.triggerAtMillis, g.scheduler.scheduled["d"])
        assertEquals(reminder("once", 60).triggerAtMillis, g.scheduler.scheduled["once"])
    }

    @Test fun timeSetReArmsEverything() {
        val g = TestGraph()
        g.store.upsert(reminder("a", 30))
        // User set the clock 2 h forward: "a" is now past due and fires once, soon.
        g.clock.now = TEST_NOW.plus(Duration.ofHours(2))
        assertTrue(RescheduleBroadcast.handle(RescheduleBroadcast.ACTION_TIME_SET, g.engine, g.graph.exactAccess))
        assertEquals(g.clock.millis() + ReminderEngine.OVERDUE_DELAY_MS, g.scheduler.scheduled["a"])
    }

    @Test fun legacyRepeatWithoutZoneAdoptsTheCurrentZone() {
        val g = TestGraph()
        g.store.upsert(reminder("d", 30, Repeat.WEEKLY))
        g.engine.rescheduleAll()
        assertEquals(TEST_ZONE.id, g.store.get("d")!!.zoneId)
        assertEquals(reminder("d", 30).triggerAtMillis, g.store.get("d")!!.triggerAtMillis)
    }
}
