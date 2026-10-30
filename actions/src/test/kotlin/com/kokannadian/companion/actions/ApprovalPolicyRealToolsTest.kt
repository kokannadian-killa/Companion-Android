package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.core.tools.ApprovalRequest
import com.kokannadian.companion.core.tools.InMemoryAutoApproveStore
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** QA: the approval policy holds for the real :actions tools (fake Android seams from Fakes.kt), not only fakes. */
class ApprovalPolicyRealToolsTest {
    private var now = 2_000_000L

    private val calendarArgs = """{"title":"Dentist","start":"2026-10-30T15:00"}"""

    @Test fun realCalendarAndCancelCanNeverSkipTheCard() =
        runBlocking {
            val g = TestGraph()
            val t0 = g.clock.instant().toEpochMilli()
            g.engine.add(Reminder("r1", "call mom", t0 + 3_600_000, createdAtMillis = t0))
            val store = InMemoryAutoApproveStore()
            val reg = ToolRegistry(g.graph.tools, clock = { now }, autoApprove = store)
            for (
            (name, args) in listOf(
                ToolNames.ADD_CALENDAR_EVENT to calendarArgs,
                ToolNames.CANCEL_REMINDER to """{"id":"r1"}""",
                ToolNames.EDIT_REMINDER to """{"id":"r1","text":"call dad"}""",
            )
            ) {
                assertFalse("$name: setAutoApprove(true) must be rejected", reg.setAutoApprove(name, true))
                store.set(name, true) // tampered store
                val r = reg.dispatch(name, args)
                assertFalse(r.ok)
                assertNotNull("$name: card still shown", r.approvalRequest)
            }
            assertTrue("calendar editor opened without Allow", g.launcher.launched.isEmpty())
            assertNotNull("reminder cancelled without Allow", g.store.get("r1"))
            assertEquals("reminder edited without Allow", "call mom", g.store.get("r1")!!.text)
        }

    @Test fun realToolsExpireAtTwoMinutesAndRunAt1m59() =
        runBlocking {
            val g = TestGraph()
            val reg = ToolRegistry(g.graph.tools, clock = { now })
            val late = reg.dispatch(ToolNames.ADD_CALENDAR_EVENT, calendarArgs).approvalRequest!!
            now += ApprovalRequest.TTL_MILLIS
            assertFalse(reg.dispatch(ToolNames.ADD_CALENDAR_EVENT, calendarArgs, reg.approve(late.id)).ok)
            assertTrue("expired calendar card opened the editor", g.launcher.launched.isEmpty())

            val inTime = reg.dispatch(ToolNames.ADD_CALENDAR_EVENT, calendarArgs).approvalRequest!!
            now += ApprovalRequest.TTL_MILLIS - 1_000
            val r = reg.dispatch(ToolNames.ADD_CALENDAR_EVENT, calendarArgs, reg.approve(inTime.id))
            assertTrue(r.message, r.ok)
            assertEquals(1, g.launcher.launched.size)
        }
}
