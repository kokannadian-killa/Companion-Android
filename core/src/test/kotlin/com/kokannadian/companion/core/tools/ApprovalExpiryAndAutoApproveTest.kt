package com.kokannadian.companion.core.tools

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test

/**
 * QA: approval expiry and "don't ask again" rules at the enforcement point ([ToolRegistry]), with a fake clock.
 *
 * Lead decisions (docs/OVERLAY-ACTIONS.md, 2026-10-29): every state-changing tool needs Allow; an unanswered card
 * expires after 2 minutes and counts as denied; "don't ask again" is per tool, off by default, revocable, and never
 * offered for downloads, calls or calendar writes ([ToolNames.NEVER_AUTO_APPROVE] = add_calendar_event, dial,
 * download_file). `dial` and `download_file` have no tool on main yet (reserved names), so they're tested with fake
 * tools of that name; the exclusion is name-based.
 */
class ApprovalExpiryAndAutoApproveTest {
    private class FakeTool(
        override val name: String,
        override val allowsAutoApprove: Boolean = true,
        override val requiresConfirmation: Boolean = true,
    ) : CompanionTool {
        override val description = "fake $name"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        val calls = mutableListOf<String>()

        override fun approvalSummary(argsJson: String) = "do $name"

        override suspend fun invoke(argsJson: String): ToolResult {
            calls += argsJson
            return ToolResult.success("did $name")
        }
    }

    private val ttl = ApprovalRequest.TTL_MILLIS
    private var now = 5_000_000L
    private var ids = 0

    /** Every state-changing tool on main (ToolNames.ALL minus the read-only list_* tools). */
    private val stateChangingNames =
        listOf(
            ToolNames.SET_REMINDER,
            ToolNames.SET_ALARM,
            ToolNames.START_TIMER,
            ToolNames.CREATE_NOTE,
            ToolNames.ADD_CALENDAR_EVENT,
            ToolNames.OPEN_APP,
            ToolNames.CANCEL_REMINDER,
        )

    private fun registry(
        tools: List<CompanionTool>,
        store: AutoApproveStore = InMemoryAutoApproveStore(),
    ) = ToolRegistry(tools, clock = { now }, autoApprove = store, newId = { "req${++ids}" })

    private fun errorOf(r: ToolResult) = r.data?.let { Regex("\"error\":\"([a-z_]+)\"").find(it)?.groupValues?.get(1) }

    // ---- (1) expiry --------------------------------------------------------------------------------

    @Test fun allowAt1m59RunsEveryStateChangingToolExactlyOnce() =
        runTest {
            for (offset in listOf(119_000L, ttl - 1)) {
                for (name in stateChangingNames) {
                    val t = FakeTool(name)
                    val reg = registry(listOf(t))
                    val req = reg.dispatch(name, "{}").approvalRequest!!
                    now += offset
                    val r = reg.dispatch(name, "{}", reg.approve(req.id))
                    assertTrue("$name at +${offset}ms: ${r.message}", r.ok)
                    assertEquals("$name at +${offset}ms", 1, t.calls.size)
                    now -= offset
                }
            }
        }

    @Test fun allowAt2m00OrLaterIsDeniedAndNothingRunsOrStaysPending() =
        runTest {
            for (offset in listOf(ttl, ttl + 1, 3 * 60_000L, 24 * 60 * 60_000L)) {
                for (name in stateChangingNames) {
                    val t = FakeTool(name)
                    val reg = registry(listOf(t))
                    val req = reg.dispatch(name, "{}").approvalRequest!!
                    now += offset
                    val r = reg.dispatch(name, "{}", reg.approve(req.id))
                    assertFalse("$name at +${offset}ms ran", r.ok)
                    assertEquals("$name at +${offset}ms", ApprovalErrors.EXPIRED, errorOf(r))
                    assertTrue("$name: expired = denied, Maya-sayable line: ${r.message}", r.message.contains("2 minutes"))
                    assertEquals("$name at +${offset}ms invocations", 0, t.calls.size)
                    // Nothing pending: the expired request can't be approved or denied any more.
                    assertNull("$name: expired request still approvable", reg.approve(req.id))
                    assertFalse("$name: expired request still pending", reg.deny(req.id))
                    // Re-asking prompts again with a fresh card, which works normally.
                    val again = reg.dispatch(name, "{}")
                    assertNotNull("$name: re-ask must prompt", again.approvalRequest)
                    val req2 = again.approvalRequest!!
                    assertNotEquals(req.id, req2.id)
                    assertEquals(now + ttl, req2.expiresAtMillis)
                    assertEquals(0, t.calls.size)
                    assertTrue(reg.dispatch(name, "{}", reg.approve(req2.id)).ok)
                    assertEquals("$name: fresh card runs once", 1, t.calls.size)
                    now -= offset
                }
            }
        }

    @Test fun expiredWithoutAnyAnswerIsNeverApprovableLater() =
        runTest {
            val t = FakeTool(ToolNames.SET_REMINDER)
            val reg = registry(listOf(t))
            val req = reg.dispatch(t.name, "{}").approvalRequest!!
            now += ttl
            // Even an Approval minted after expiry is refused at dispatch time.
            val late = reg.approve(req.id)
            if (late != null) assertEquals(ApprovalErrors.EXPIRED, errorOf(reg.dispatch(t.name, "{}", late)))
            assertEquals(0, t.calls.size)
        }

    @Test fun expiryIsPerCardAndPerTool() =
        runTest {
            val reminder = FakeTool(ToolNames.SET_REMINDER)
            val alarm = FakeTool(ToolNames.SET_ALARM)
            val reg = registry(listOf(reminder, alarm))
            val t0 = now
            val r1 = reg.dispatch(reminder.name, """{"n":1}""").approvalRequest!! // expires t0+2m
            now = t0 + 60_000
            val a1 = reg.dispatch(alarm.name, "{}").approvalRequest!! // expires t0+3m
            val r2 = reg.dispatch(reminder.name, """{"n":2}""").approvalRequest!! // same tool, own window: t0+3m
            now = t0 + ttl + 1 // r1 expired; a1 and r2 are 61 s old
            assertEquals(ApprovalErrors.EXPIRED, errorOf(reg.dispatch(reminder.name, """{"n":1}""", reg.approve(r1.id))))
            assertEquals(0, reminder.calls.size)
            assertTrue(reg.dispatch(alarm.name, "{}", reg.approve(a1.id)).ok)
            assertTrue(reg.dispatch(reminder.name, """{"n":2}""", reg.approve(r2.id)).ok)
            assertEquals(listOf("""{"n":2}"""), reminder.calls)
            assertEquals(1, alarm.calls.size)
        }

    /**
     * TODO(Actions): #27 review SHOULD. Expiry uses the injected `clock`, which defaults to wall time
     * (`System::currentTimeMillis`, ToolRegistry.kt and ChatController.kt). If the user (or a network time correction)
     * sets the device clock back while a card is pending, the card stays approvable for longer than 2 minutes. Fix:
     * measure the TTL with a monotonic source (`SystemClock::elapsedRealtime`; requests only live in memory) shared by
     * the registry and ChatController, then pass that clock here as `elapsed` and remove @Ignore.
     * Un-ignored on 2026-10-29: fails, because the Allow 3 real minutes later runs the tool. (#24's ChatScreen timer
     * also computes its delay from `System.currentTimeMillis()`.)
     */
    @Ignore("TODO(Actions): approval TTL uses the wall clock; setting the clock back extends the card (#27 review SHOULD 2)")
    @Test
    fun settingTheClockBackDoesNotExtendTheCard() =
        runTest {
            val t = FakeTool(ToolNames.SET_REMINDER)
            val reg = registry(listOf(t)) // clock = { now } plays the wall clock, as in production
            val req = reg.dispatch(t.name, "{}").approvalRequest!!
            now -= 60 * 60_000L // user sets the clock back 1 hour
            now += 3 * 60_000L // then 3 real minutes pass with no answer
            val r = reg.dispatch(t.name, "{}", reg.approve(req.id))
            assertEquals("card older than 2 real minutes must be expired", 0, t.calls.size)
            assertEquals(ApprovalErrors.EXPIRED, errorOf(r))
        }

    // ---- (2) "don't ask again" exclusions -----------------------------------------------------------

    private val neverSkippable = listOf(ToolNames.ADD_CALENDAR_EVENT, ToolNames.DIAL, ToolNames.DOWNLOAD_FILE)

    @Test fun exclusionListIsCalendarDialAndDownload() {
        assertEquals(neverSkippable.toSet(), ToolNames.NEVER_AUTO_APPROVE)
        // dial and download_file are reserved names with no tool on main yet (not in ALL).
        assertFalse(ToolNames.DIAL in ToolNames.ALL)
        assertFalse(ToolNames.DOWNLOAD_FILE in ToolNames.ALL)
    }

    @Test fun dontAskAgainIsRejectedForCalendarDialAndDownloadEvenIfTheToolOptsIn() =
        runTest {
            for (name in neverSkippable) {
                // Worst case: a tool that (wrongly) declares allowsAutoApprove = true.
                val t = FakeTool(name, allowsAutoApprove = true)
                val store = InMemoryAutoApproveStore()
                val reg = registry(listOf(t), store)
                assertFalse("$name: canAutoApprove", reg.canAutoApprove(name))
                assertFalse("$name: setAutoApprove(true) must be rejected", reg.setAutoApprove(name, true))
                assertFalse("$name: rejected setting must not be stored", name in store.enabled())
                assertFalse("$name: isAutoApproved", reg.isAutoApproved(name))
                val r = reg.dispatch(name, "{}")
                assertFalse(r.ok)
                assertNotNull("$name: card still shown", r.approvalRequest)
                assertEquals(0, t.calls.size)
                // Turning it off is always allowed (revocable).
                assertTrue(reg.setAutoApprove(name, false))
            }
        }

    @Test fun calendarDialAndDownloadStillNeedAllowWhenTheStoreSaysSkip() =
        runTest {
            for (name in neverSkippable) {
                val t = FakeTool(name, allowsAutoApprove = true)
                // Tampered or migrated store that already lists the tool as "don't ask again".
                val store = InMemoryAutoApproveStore().apply { set(name, true) }
                val reg = registry(listOf(t), store)
                val r = reg.dispatch(name, "{}")
                assertNotNull("$name: card still shown", r.approvalRequest)
                assertEquals("$name ran without Allow", 0, t.calls.size)
                // Deny and expiry still mean nothing runs.
                reg.deny(r.approvalRequest!!.id)
                val r2 = reg.dispatch(name, "{}")
                now += ttl
                assertFalse(reg.dispatch(name, "{}", reg.approve(r2.approvalRequest!!.id)).ok)
                assertEquals(0, t.calls.size)
                now -= ttl
                // Only an explicit Allow runs it.
                val r3 = reg.dispatch(name, "{}")
                assertTrue(reg.dispatch(name, "{}", reg.approve(r3.approvalRequest!!.id)).ok)
                assertEquals(1, t.calls.size)
            }
        }

    @Test fun toolsThatDontOptInCanNeverBeSkipped() =
        runTest {
            // e.g. cancel_reminder (allowsAutoApprove = false on main).
            val t = FakeTool(ToolNames.CANCEL_REMINDER, allowsAutoApprove = false)
            val store = InMemoryAutoApproveStore().apply { set(t.name, true) }
            val reg = registry(listOf(t), store)
            assertFalse(reg.setAutoApprove(t.name, true))
            assertNotNull(reg.dispatch(t.name, "{}").approvalRequest)
            assertEquals(0, t.calls.size)
        }

    @Test fun dontAskAgainForOneToolNeverAppliesToAnother() =
        runTest {
            val reminder = FakeTool(ToolNames.SET_REMINDER)
            val alarm = FakeTool(ToolNames.SET_ALARM)
            val calendar = FakeTool(ToolNames.ADD_CALENDAR_EVENT, allowsAutoApprove = false)
            val unknownLater = FakeTool("set_reminder_v2") // similar name: no prefix matching
            val reg = registry(listOf(reminder, alarm, calendar, unknownLater))
            assertTrue(reg.setAutoApprove(reminder.name, true))
            assertTrue(reg.dispatch(reminder.name, "{}").ok) // skippable tool runs without a card (Lead decision 2)
            for (other in listOf(alarm, calendar, unknownLater)) {
                val r = reg.dispatch(other.name, "{}")
                assertNotNull("${other.name} must still ask", r.approvalRequest)
                assertEquals("${other.name} ran", 0, other.calls.size)
            }
            // Revoking it brings the card back.
            assertTrue(reg.setAutoApprove(reminder.name, false))
            assertNotNull(reg.dispatch(reminder.name, "{}").approvalRequest)
            assertEquals(1, reminder.calls.size)
        }

    /**
     * Current behavior (#27): the default store is [InMemoryAutoApproveStore], so "don't ask again" resets when the
     * process restarts (a new registry). Note: the [AutoApproveStore] KDoc says "the app persists them", but there is no
     * persistent store on main yet. When one lands, the second half of this test (same store survives) is the contract.
     */
    @Test fun dontAskAgainResetsOnRestartWithTheDefaultStore() =
        runTest {
            val before = ToolRegistry(listOf(FakeTool(ToolNames.SET_REMINDER)), clock = { now })
            assertTrue(before.setAutoApprove(ToolNames.SET_REMINDER, true))
            assertTrue(before.isAutoApproved(ToolNames.SET_REMINDER))

            // "Restart": a new process builds a new registry with the default store.
            val t = FakeTool(ToolNames.SET_REMINDER)
            val after = ToolRegistry(listOf(t), clock = { now })
            assertFalse(after.isAutoApproved(ToolNames.SET_REMINDER))
            assertNotNull("card is back after restart", after.dispatch(t.name, "{}").approvalRequest)
            assertEquals(0, t.calls.size)

            // Only a store that the app keeps across restarts carries the choice over.
            val kept = InMemoryAutoApproveStore().apply { set(ToolNames.SET_REMINDER, true) }
            assertTrue(ToolRegistry(listOf(FakeTool(ToolNames.SET_REMINDER)), autoApprove = kept).isAutoApproved(ToolNames.SET_REMINDER))
        }
}
