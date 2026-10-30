package com.kokannadian.companion.actions

import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.actions.platform.AndroidPermissionNames
import com.kokannadian.companion.actions.reminders.ACTION_EXACT_ALARM_PERMISSION_CHANGED
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.reminders.ReminderScheduler
import com.kokannadian.companion.actions.reminders.RescheduleBroadcast
import com.kokannadian.companion.actions.tools.SetReminderTool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

/** QA blockers: exact-alarm denied / granted / revoked paths (docs/TEST_APK.md steps 49–52 and 56). */
class ExactAlarmAccessTest {
    /** Scheduler that reports exact only while the fake permission allows it, like AlarmReminderScheduler. */
    private class PermissionAwareScheduler(
        val perms: FakePermissions,
    ) : ReminderScheduler {
        val calls = mutableListOf<Pair<String, Boolean>>()

        override fun schedule(
            reminder: Reminder,
            atMillis: Long,
        ): Boolean = perms.exact.also { calls += reminder.id to it }

        override fun cancel(id: String) {}
    }

    /** A full graph of fakes around [PermissionAwareScheduler]. */
    private class Wired(
        val perms: FakePermissions,
        val prompt: FakePromptMemory,
    ) {
        val t = TestGraph(permissions = perms, prompt = prompt)
        val sch = PermissionAwareScheduler(perms)
        val engine = ReminderEngine(t.store, sch, t.notifier, t.clock)
        val graph = ActionsGraph(engine, perms, prompt, t.launcher, t.catalog, t.notes, t.clock)
        val tool get() = graph.tools.first() as SetReminderTool
    }

    private fun reminder(
        id: String,
        inMin: Long,
    ) = Reminder(id, "t$id", TEST_NOW.plus(Duration.ofMinutes(inMin)).toEpochMilli(), createdAtMillis = TEST_NOW.toEpochMilli())

    @Test fun deniedNeverThrowsEvenIfSchedulerDoes() =
        runBlocking {
            val g = TestGraph(permissions = FakePermissions(sdkInt = 34, exact = false), prompt = FakePromptMemory(asked = true))
            val throwing =
                object : ReminderScheduler {
                    override fun schedule(
                        reminder: Reminder,
                        atMillis: Long,
                    ): Boolean = throw SecurityException("exact alarms denied")

                    override fun cancel(id: String) {}
                }
            val engine = ReminderEngine(g.store, throwing, g.notifier, g.clock)
            val r =
                SetReminderTool(engine, g.permissions, g.prompt, Dispatchers.Unconfined)
                    .invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
            assertFalse(r.ok)
            assertEquals("internal", r.data!!.json().getString("error"))
        }

    @Test fun deniedFirstTimeReturnsNeedsPermissionThenSchedulesInexact() =
        runBlocking {
            val perms = FakePermissions(sdkInt = 34, exact = false)
            val w = Wired(perms, FakePromptMemory())
            val first = w.tool.invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
            assertFalse(first.ok)
            assertEquals(AndroidPermissionNames.SCHEDULE_EXACT_ALARM, first.needsPermission)
            assertTrue(first.message.length < 140)
            val second = w.tool.invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
            assertTrue(second.ok)
            assertNull(second.needsPermission)
            assertFalse(second.data!!.json().getBoolean("exact"))
            assertTrue(second.message.contains("Alarms & reminders"))
        }

    @Test fun grantBroadcastReschedulesEveryReminderExact() {
        val perms = FakePermissions(sdkInt = 34, exact = false)
        val prompt = FakePromptMemory(asked = true, last = false)
        val w = Wired(perms, prompt)
        val sch = w.sch
        w.t.store.upsert(reminder("a", 5))
        w.t.store.upsert(reminder("b", 50))
        perms.exact = true // user turned "Alarms & reminders" on
        assertTrue(RescheduleBroadcast.handle(ACTION_EXACT_ALARM_PERMISSION_CHANGED, w.engine, w.graph.exactAccess))
        assertEquals(listOf("a" to true, "b" to true), sch.calls)
        assertFalse("ask-once flag reset so a later revoke prompts again", prompt.asked)
        assertEquals(true, prompt.last)
    }

    @Test fun revokeNoticedOnNextRunReschedulesInexact() {
        val perms = FakePermissions(sdkInt = 34, exact = true)
        val prompt = FakePromptMemory(last = true)
        val w = Wired(perms, prompt)
        val sch = w.sch
        w.t.store.upsert(reminder("a", 5))
        perms.exact = false // revoked while the app was dead
        assertTrue(w.graph.exactAccess.check())
        assertEquals(listOf("a" to false), sch.calls)
        assertFalse("no change -> no churn", w.graph.exactAccess.check())
    }

    @Test fun revokeAfterGrantPromptsAgain_testApk62() =
        runBlocking {
            val perms = FakePermissions(sdkInt = 34, exact = false)
            val w = Wired(perms, FakePromptMemory())
            val needs = w.tool.invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL).needsPermission
            assertEquals(AndroidPermissionNames.SCHEDULE_EXACT_ALARM, needs)
            perms.exact = true
            assertTrue(w.tool.invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL).ok)
            perms.exact = false // Settings › Special app access › Alarms & reminders: off
            val r = w.tool.invoke("""{"text":"x","in_minutes":2}""", CallOrigin.MODEL)
            assertEquals(AndroidPermissionNames.SCHEDULE_EXACT_ALARM, r.needsPermission)
        }

    @Test fun bootReschedulesAndOtherActionsAreIgnored() {
        val perms = FakePermissions(sdkInt = 30)
        val w = Wired(perms, FakePromptMemory())
        val sch = w.sch
        w.t.store.upsert(reminder("a", -5))
        assertTrue(RescheduleBroadcast.handle(RescheduleBroadcast.ACTION_BOOT_COMPLETED, w.engine, w.graph.exactAccess))
        assertEquals(listOf("a" to true), sch.calls)
        // TIME_SET / TIMEZONE_CHANGED now re-arm too (hardening); unrelated actions are still ignored.
        assertTrue(RescheduleBroadcast.handle("android.intent.action.TIME_SET", w.engine, w.graph.exactAccess))
        assertFalse(RescheduleBroadcast.handle("android.intent.action.SCREEN_ON", w.engine, w.graph.exactAccess))
        assertFalse(RescheduleBroadcast.handle(null, w.engine, w.graph.exactAccess))
    }
}
