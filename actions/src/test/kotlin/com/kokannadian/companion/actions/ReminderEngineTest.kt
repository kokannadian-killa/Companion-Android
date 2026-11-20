package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.reminders.JsonFileReminderStore
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.reminders.ReminderTime
import com.kokannadian.companion.actions.reminders.Repeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Duration
import java.time.LocalDateTime

class ReminderEngineTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun reminder(
        id: String,
        inMin: Long,
        repeat: Repeat = Repeat.NONE,
    ) = Reminder(id, "text $id", TEST_NOW.plus(Duration.ofMinutes(inMin)).toEpochMilli(), repeat, TEST_NOW.toEpochMilli())

    @Test fun firedOneShotNotifiesAndIsRemoved() {
        val g = TestGraph()
        g.engine.add(reminder("a", 2))
        g.clock.now = TEST_NOW.plusSeconds(120)
        g.engine.onFired("a")
        assertEquals(listOf("a"), g.notifier.shown.map { it.id })
        assertNull(g.store.get("a"))
    }

    @Test fun firedDailyAdvancesOneDay() {
        val g = TestGraph()
        g.engine.add(reminder("d", 2, Repeat.DAILY))
        g.clock.now = TEST_NOW.plusSeconds(120)
        g.engine.onFired("d")
        val next = g.store.get("d")!!.triggerAtMillis
        assertEquals(TEST_NOW.plusSeconds(120).plus(Duration.ofDays(1)).toEpochMilli(), next)
        assertEquals(next, g.scheduler.scheduled["d"])
    }

    @Test fun earlyDeliveryReArmsWithoutNotifying() {
        val g = TestGraph()
        g.engine.add(reminder("e", 30))
        g.engine.onFired("e")
        assertTrue(g.notifier.shown.isEmpty())
        assertEquals(reminder("e", 30).triggerAtMillis, g.scheduler.scheduled["e"])
    }

    // RC crash audit: onFired runs in a BroadcastReceiver, so AlarmManager refusing the re-arm must not throw.
    @Test fun firedDailyWithRefusedReArmStillNotifiesAndIsArmedOnNextReschedule() {
        val g = TestGraph()
        g.engine.add(reminder("d", 2, Repeat.DAILY))
        g.scheduler.failSchedule = { SecurityException("exact alarm access revoked") }
        g.clock.now = TEST_NOW.plusSeconds(120)
        g.engine.onFired("d") // no throw
        assertEquals(listOf("d"), g.notifier.delivered.map { it.id })
        val next = TEST_NOW.plusSeconds(120).plus(Duration.ofDays(1)).toEpochMilli()
        assertEquals("the store holds the next occurrence", next, g.store.get("d")!!.triggerAtMillis)
        g.scheduler.failSchedule = null
        g.engine.rescheduleAll()
        assertEquals(next, g.scheduler.scheduled["d"])
    }

    @Test fun earlyDeliveryWithRefusedReArmDoesNotThrowOrNotify() {
        val g = TestGraph()
        g.engine.add(reminder("e", 30))
        g.scheduler.failSchedule = { IllegalStateException("Maximum limit of concurrent alarms 500 reached") }
        g.engine.onFired("e") // no throw
        assertTrue(g.notifier.shown.isEmpty())
        assertEquals(reminder("e", 30), g.store.get("e"))
        g.scheduler.failSchedule = null
        g.engine.rescheduleAll()
        assertEquals(reminder("e", 30).triggerAtMillis, g.scheduler.scheduled["e"])
    }

    @Test fun cancelledReminderFiringIsIgnored() {
        val g = TestGraph()
        g.engine.onFired("missing")
        assertTrue(g.notifier.shown.isEmpty())
    }

    @Test fun rescheduleAllAfterBootFiresOverdueSoon() {
        val g = TestGraph()
        g.store.upsert(reminder("past", -10))
        g.store.upsert(reminder("future", 10))
        assertEquals(2, g.engine.rescheduleAll())
        assertEquals(TEST_NOW.toEpochMilli() + ReminderEngine.OVERDUE_DELAY_MS, g.scheduler.scheduled["past"])
        assertEquals(reminder("future", 10).triggerAtMillis, g.scheduler.scheduled["future"])
    }

    @Test fun jsonStoreRoundTripsAndSurvivesNewInstance() {
        val f = File(tmp.root, JsonFileReminderStore.FILE_NAME)
        val s1 = JsonFileReminderStore(f)
        s1.upsert(reminder("a", 5))
        s1.upsert(reminder("b", 1, Repeat.WEEKLY))
        assertTrue(s1.remove("a"))
        val s2 = JsonFileReminderStore(f)
        assertEquals(listOf(reminder("b", 1, Repeat.WEEKLY)), s2.all())
    }

    @Test fun jsonStoreToleratesCorruptFile() {
        val f = File(tmp.root, JsonFileReminderStore.FILE_NAME).apply { writeText("{oops") }
        assertTrue(JsonFileReminderStore(f).all().isEmpty())
    }

    @Test fun describeAndDailyAcrossDst() {
        assertEquals("2:02 PM today", ReminderTime.describe(TEST_NOW.plusSeconds(120), TEST_NOW, TEST_ZONE))
        assertEquals("8:00 AM tomorrow", ReminderTime.describe(at(2026, 10, 30, 8), TEST_NOW, TEST_ZONE))
        assertEquals("9:00 AM on Mon, Nov 2", ReminderTime.describe(at(2026, 11, 2, 9), TEST_NOW, TEST_ZONE))
        // DST ends 2026-11-01 in Edmonton: a daily 8:00 AM stays 8:00 AM wall-clock.
        val next = ReminderTime.nextOccurrence(at(2026, 10, 31, 8), Repeat.DAILY, at(2026, 10, 31, 9), TEST_ZONE)!!
        assertEquals(at(2026, 11, 1, 8), next)
    }

    private fun at(
        y: Int,
        m: Int,
        d: Int,
        h: Int,
    ) = LocalDateTime.of(y, m, d, h, 0).atZone(TEST_ZONE).toInstant()
}
