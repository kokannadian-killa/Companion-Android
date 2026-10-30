package com.kokannadian.companion.core.tools

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolRegistryTest {
    private class FakeTool(
        override val name: String,
        val boom: Boolean = false,
        override val requiresConfirmation: Boolean = true,
        override val allowsAutoApprove: Boolean = false,
        var result: ToolResult? = null,
    ) : CompanionTool {
        override val description = "fake"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        val calls = mutableListOf<String>()

        override fun approvalSummary(argsJson: String) = "do $name with $argsJson"

        override suspend fun invoke(argsJson: String): ToolResult {
            calls += argsJson
            return if (boom) error("kaboom") else result ?: ToolResult.success("did $name", argsJson)
        }
    }

    /** Contract default: no overrides at all. */
    private class BareTool : CompanionTool {
        override val name = "bare"
        override val description = "bare"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""

        override suspend fun invoke(argsJson: String) = ToolResult.success("ran")
    }

    private var now = 1_000_000L
    private var ids = 0

    private fun registry(vararg tools: CompanionTool) = ToolRegistry(tools.toList(), clock = { now }, newId = { "req${++ids}" })

    private suspend fun ToolRegistry.request(
        name: String,
        args: String,
    ): ApprovalRequest = dispatch(name, args).approvalRequest!!

    // ---- basics --------------------------------------------------------------------------------

    @Test fun readOnlyToolDispatchesByName() =
        runTest {
            val r = registry(FakeTool("list_notes", requiresConfirmation = false))
            val res = r.dispatch("list_notes", "{}")
            assertTrue(res.ok)
            assertEquals("{}", res.data)
        }

    @Test fun unknownToolFailsGracefully() =
        runTest {
            assertFalse(ToolRegistry().dispatch("nope", "{}").ok)
        }

    @Test fun exceptionsBecomeFailures() =
        runTest {
            val r = registry(FakeTool("x", boom = true))
            val req = r.request("x", "{}")
            val res = r.dispatch("x", "{}", r.approve(req.id))
            assertFalse(res.ok)
            assertTrue(res.message.contains("kaboom"))
        }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDuplicates() {
        ToolRegistry(listOf(FakeTool("a"), FakeTool("a")))
    }

    @Test fun defaultsAreSafe() {
        val t = BareTool()
        assertTrue("state-changing by default", t.requiresConfirmation)
        assertFalse("no auto-approve by default", t.allowsAutoApprove)
        assertEquals("use bare", t.approvalSummary("{}"))
        assertEquals(null, ToolResult.failure("x").needsPermission)
        assertEquals(null, ToolResult.failure("x").approvalRequest)
        assertEquals("p", ToolResult.permissionRequired("p", "m").needsPermission)
    }

    // ---- the gate ------------------------------------------------------------------------------

    @Test fun dispatchWithoutApprovalIsBlocked() =
        runTest {
            val tool = FakeTool("set_reminder")
            val r = registry(tool)
            val res = r.dispatch("set_reminder", """{"text":"x"}""")
            assertFalse(res.ok)
            assertTrue(tool.calls.isEmpty())
            val req = res.approvalRequest!!
            assertEquals("set_reminder", req.tool)
            assertEquals("""{"text":"x"}""", req.argsJson)
            assertEquals("""do set_reminder with {"text":"x"}""", req.summary)
            assertEquals(now, req.createdAtMillis)
            assertEquals(now + 120_000, req.expiresAtMillis)
            assertTrue(res.data!!.contains(ApprovalErrors.NEEDS_APPROVAL))
        }

    @Test fun bareToolIsGatedByDefault() =
        runTest {
            val res = registry(BareTool()).dispatch("bare", "{}")
            assertFalse(res.ok)
            assertNotNull(res.approvalRequest)
        }

    @Test fun approvalWorksExactlyOnce() =
        runTest {
            val tool = FakeTool("set_alarm")
            val r = registry(tool)
            val req = r.request("set_alarm", "{}")
            val a = r.approve(req.id)!!
            assertTrue(r.dispatch("set_alarm", "{}", a).ok)
            val again = r.dispatch("set_alarm", "{}", a)
            assertFalse(again.ok)
            assertTrue(again.data!!.contains(ApprovalErrors.INVALID))
            assertNull("spent request can't be re-approved", r.approve(req.id))
            assertEquals(1, tool.calls.size)
        }

    @Test fun reapprovingInvalidatesTheEarlierApproval() =
        runTest {
            val tool = FakeTool("t")
            val r = registry(tool)
            val req = r.request("t", "{}")
            val first = r.approve(req.id)!!
            val second = r.approve(req.id)!!
            assertFalse(r.dispatch("t", "{}", first).ok)
            assertTrue(tool.calls.isEmpty())
            // The failed attempt didn't consume the card; the newest approval still works.
            assertTrue(r.dispatch("t", "{}", second).ok)
        }

    @Test fun argsMustMatchExactly() =
        runTest {
            val tool = FakeTool("set_reminder")
            val r = registry(tool, FakeTool("create_note"))
            val req = r.request("set_reminder", """{"text":"call mom","in_minutes":2}""")
            val a = r.approve(req.id)!!
            val swapped = r.dispatch("set_reminder", """{"in_minutes":2,"text":"call mom"}""", a)
            assertFalse(swapped.ok)
            assertTrue(swapped.data!!.contains(ApprovalErrors.MISMATCH))
            assertTrue(tool.calls.isEmpty())
            // A mismatch burns the request: it can't be retried with the right args afterwards.
            assertFalse(r.dispatch("set_reminder", req.argsJson, a).ok)
            assertTrue(tool.calls.isEmpty())
        }

    @Test fun approvalForOneToolDoesNotRunAnother() =
        runTest {
            val note = FakeTool("create_note")
            val r = registry(FakeTool("set_alarm"), note)
            val req = r.request("set_alarm", "{}")
            assertFalse(r.dispatch("create_note", "{}", r.approve(req.id)).ok)
            assertTrue(note.calls.isEmpty())
        }

    @Test fun expiredApprovalIsDenied() =
        runTest {
            val tool = FakeTool("start_timer")
            val r = registry(tool)
            val req = r.request("start_timer", """{"seconds":60}""")
            val a = r.approve(req.id)!!
            now += ApprovalRequest.TTL_MILLIS
            val res = r.dispatch("start_timer", """{"seconds":60}""", a)
            assertFalse(res.ok)
            assertTrue(res.data!!.contains(ApprovalErrors.EXPIRED))
            assertTrue(res.message, res.message.contains("2 minutes"))
            assertTrue(tool.calls.isEmpty())
        }

    @Test fun justBeforeExpiryStillWorks() =
        runTest {
            val r = registry(FakeTool("t"))
            val req = r.request("t", "{}")
            now += ApprovalRequest.TTL_MILLIS - 1
            assertTrue(r.dispatch("t", "{}", r.approve(req.id)).ok)
        }

    @Test fun deniedRequestCannotBeApproved() =
        runTest {
            val tool = FakeTool("t")
            val r = registry(tool)
            val req = r.request("t", "{}")
            assertTrue(r.deny(req.id))
            assertFalse(r.deny(req.id))
            assertNull(r.approve(req.id))
            assertTrue(tool.calls.isEmpty())
        }

    @Test fun permissionStopRearmsTheSameRequestOnce() =
        runTest {
            val tool = FakeTool("set_reminder", result = ToolResult.permissionRequired("p", "need p"))
            val r = registry(tool)
            val req = r.request("set_reminder", "{}")
            val a = r.approve(req.id)!!
            assertEquals("p", r.dispatch("set_reminder", "{}", a).needsPermission)
            assertFalse("spent approval stays spent", r.dispatch("set_reminder", "{}", a).ok)
            assertEquals(1, tool.calls.size)
            tool.result = ToolResult.success("ok")
            val retry = r.approve(req.id)!!
            assertTrue(r.dispatch("set_reminder", "{}", retry).ok)
            assertNull(r.approve(req.id))
        }

    @Test fun permissionRetryOnlyInsideTheOriginalWindow() =
        runTest {
            val tool = FakeTool("set_reminder", result = ToolResult.permissionRequired("p", "need p"))
            val r = registry(tool)
            val req = r.request("set_reminder", "{}")
            now += 90_000 // Allow tapped 90 s after the card appeared
            assertEquals("p", r.dispatch("set_reminder", "{}", r.approve(req.id)!!).needsPermission)
            tool.result = ToolResult.success("ok")
            now += 40_000 // the grant took 40 s: 130 s after the card, past the original 2 minutes
            val late = r.dispatch("set_reminder", "{}", r.approve(req.id)!!)
            assertFalse(late.ok)
            assertTrue(late.data!!.contains(ApprovalErrors.EXPIRED))
            assertEquals(1, tool.calls.size)
        }

    @Test fun permissionRetryNeedsIdenticalArgs() =
        runTest {
            val tool = FakeTool("set_reminder", result = ToolResult.permissionRequired("p", "need p"))
            val r = registry(tool)
            val req = r.request("set_reminder", """{"text":"a"}""")
            r.dispatch("set_reminder", """{"text":"a"}""", r.approve(req.id)!!)
            tool.result = ToolResult.success("ok")
            val other = r.dispatch("set_reminder", """{"text":"b"}""", r.approve(req.id)!!)
            assertTrue(other.data!!.contains(ApprovalErrors.MISMATCH))
            assertEquals(listOf("""{"text":"a"}"""), tool.calls)
        }

    @Test fun permissionRetryIsOnlyOnce() =
        runTest {
            val tool = FakeTool("set_reminder", result = ToolResult.permissionRequired("p", "need p"))
            val r = registry(tool)
            val req = r.request("set_reminder", "{}")
            r.dispatch("set_reminder", "{}", r.approve(req.id)!!)
            assertEquals("p", r.dispatch("set_reminder", "{}", r.approve(req.id)!!).needsPermission)
            assertNull("no third run without a new card", r.approve(req.id))
            assertEquals(2, tool.calls.size)
        }

    // ---- binding before approval ---------------------------------------------------------------

    private class BindingTool(
        val bindTo: (String) -> ApprovalBinding,
    ) : CompanionTool {
        override val name = "cancel_reminder"
        override val description = "x"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        val calls = mutableListOf<String>()

        override fun bindForApproval(argsJson: String) = bindTo(argsJson)

        override fun approvalSummary(argsJson: String) = "summary of $argsJson"

        override suspend fun invoke(argsJson: String): ToolResult {
            calls += argsJson
            return ToolResult.success("ran $argsJson")
        }
    }

    @Test fun boundArgsAreWhatTheCardShowsAndWhatRuns() =
        runTest {
            val tool = BindingTool { ApprovalBinding.Bind("""{"id":"r1"}""") }
            val r = registry(tool)
            val req = r.request("cancel_reminder", """{"text":"mom"}""")
            assertEquals("""{"id":"r1"}""", req.argsJson)
            assertEquals("""summary of {"id":"r1"}""", req.summary)
            assertTrue(tool.calls.isEmpty())
            // The caller may redeem with the args it originally sent; the bound ones run.
            assertTrue(r.dispatch("cancel_reminder", """{"text":"mom"}""", r.approve(req.id)).ok)
            assertEquals(listOf("""{"id":"r1"}"""), tool.calls)
        }

    @Test fun boundRequestCanBeRedeemedWithTheBoundArgsToo() =
        runTest {
            val tool = BindingTool { ApprovalBinding.Bind("""{"id":"r1"}""") }
            val r = registry(tool)
            val req = r.request("cancel_reminder", """{"text":"mom"}""")
            assertTrue(r.dispatch("cancel_reminder", req.argsJson, r.approve(req.id)).ok)
            assertEquals(listOf("""{"id":"r1"}"""), tool.calls)
        }

    @Test fun boundRequestRefusesOtherArgs() =
        runTest {
            val tool = BindingTool { ApprovalBinding.Bind("""{"id":"r1"}""") }
            val r = registry(tool)
            val req = r.request("cancel_reminder", """{"text":"mom"}""")
            val res = r.dispatch("cancel_reminder", """{"id":"r2"}""", r.approve(req.id))
            assertTrue(res.data!!.contains(ApprovalErrors.MISMATCH))
            assertTrue(tool.calls.isEmpty())
        }

    @Test fun rejectedBindingAnswersWithoutACard() =
        runTest {
            val tool = BindingTool { ApprovalBinding.Reject(ToolResult(false, "no such reminder", """{"error":"not_found"}""")) }
            val r = registry(tool)
            val res = r.dispatch("cancel_reminder", """{"text":"dentist"}""")
            assertFalse(res.ok)
            assertNull(res.approvalRequest)
            assertEquals("no such reminder", res.message)
            assertTrue(tool.calls.isEmpty())
        }

    @Test fun throwingBindingFallsBackToTheCallerArgs() =
        runTest {
            val tool = BindingTool { error("boom") }
            val r = registry(tool)
            val req = r.request("cancel_reminder", """{"text":"mom"}""")
            assertEquals("""{"text":"mom"}""", req.argsJson)
        }

    // ---- don't ask again -----------------------------------------------------------------------

    @Test fun allowlistIsOffByDefaultAndRevocable() =
        runTest {
            val tool = FakeTool("set_alarm", allowsAutoApprove = true)
            val r = registry(tool)
            assertTrue(r.canAutoApprove("set_alarm"))
            assertFalse(r.isAutoApproved("set_alarm"))
            assertNotNull(r.dispatch("set_alarm", "{}").approvalRequest)

            assertTrue(r.setAutoApprove("set_alarm", true))
            val res = r.dispatch("set_alarm", "{}")
            assertTrue(res.ok)
            assertEquals(1, tool.calls.size)

            assertTrue(r.setAutoApprove("set_alarm", false))
            assertNotNull(r.dispatch("set_alarm", "{}").approvalRequest)
            assertEquals(1, tool.calls.size)
        }

    @Test fun allowlistRefusedForToolsThatDontOptIn() =
        runTest {
            val r = registry(FakeTool("create_note"))
            assertFalse(r.setAutoApprove("create_note", true))
            assertFalse(r.setAutoApprove("unknown_tool", true))
            assertNotNull(r.dispatch("create_note", "{}").approvalRequest)
        }

    @Test fun allowlistNeverForDownloadsCallsOrCalendarWrites() =
        runTest {
            // Even a tool that (wrongly) claims allowsAutoApprove=true is refused by name.
            val forbidden = listOf(ToolNames.DOWNLOAD_FILE, ToolNames.DIAL, ToolNames.ADD_CALENDAR_EVENT)
            val tools = forbidden.map { FakeTool(it, allowsAutoApprove = true) }
            val store = InMemoryAutoApproveStore()
            val r = ToolRegistry(tools, clock = { now }, autoApprove = store)
            for (name in forbidden) {
                assertFalse(name, r.canAutoApprove(name))
                assertFalse(name, r.setAutoApprove(name, true))
                // A tampered settings store can't switch it on either.
                store.set(name, true)
                assertFalse(name, r.isAutoApproved(name))
                assertNotNull(name, r.dispatch(name, "{}").approvalRequest)
            }
            assertTrue(tools.all { it.calls.isEmpty() })
        }

    @Test fun summaryFallsBackWhenToolThrows() =
        runTest {
            val t =
                object : CompanionTool {
                    override val name = "t"
                    override val description = "t"
                    override val parametersJsonSchema = "{}"

                    override fun approvalSummary(argsJson: String): String = error("bad args")

                    override suspend fun invoke(argsJson: String) = ToolResult.success("x")
                }
            assertEquals("use t", registry(t).dispatch("t", "not json").approvalRequest!!.summary)
        }
}
