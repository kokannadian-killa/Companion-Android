package com.kokannadian.companion.core.tools

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** [ToolRegistry.requestApproval]: get_app's resume always gets a NEW card, even for a "don't ask again" tool. */
class RequestApprovalTest {
    private class T(
        override val name: String,
        override val requiresConfirmation: Boolean = true,
        override val allowsAutoApprove: Boolean = true,
        val reject: Boolean = false,
    ) : CompanionTool {
        override val description = "t"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        val calls = mutableListOf<String>()

        override fun bindForApproval(argsJson: String): ApprovalBinding =
            if (reject) ApprovalBinding.Reject(ToolResult.failure("no")) else ApprovalBinding.Bind("""{"bound":true}""")

        override suspend fun invoke(argsJson: String): ToolResult {
            calls += argsJson
            return ToolResult.success("ran")
        }
    }

    @Test fun alwaysACardEvenWithDontAskAgainOn() =
        runBlocking {
            val t = T(ToolNames.OPEN_APP)
            val reg = ToolRegistry(listOf(t))
            assertTrue(reg.setAutoApprove(t.name, true))
            assertTrue("dispatch would run it", reg.dispatch(t.name, "{}").ok)
            t.calls.clear()
            val r = reg.requestApproval(t.name, "{}")
            assertFalse(r.ok)
            val req = r.approvalRequest!!
            assertEquals("""{"bound":true}""", req.argsJson)
            assertTrue("nothing ran", t.calls.isEmpty())
            assertEquals(listOf(req), reg.pendingRequests.value)
            assertTrue(reg.dispatch(t.name, "{}", reg.approve(req.id)).ok) // only the fresh Allow runs it
            assertEquals(listOf("""{"bound":true}"""), t.calls)
        }

    @Test fun deniedCardRunsNothing() =
        runBlocking {
            val t = T(ToolNames.SET_ALARM)
            val reg = ToolRegistry(listOf(t))
            val req = reg.requestApproval(t.name, "{}").approvalRequest!!
            assertTrue(reg.deny(req.id))
            assertNull(reg.approve(req.id))
            assertTrue(t.calls.isEmpty())
        }

    @Test fun noCardForUnknownReadOnlyOrRejectedTools() {
        val reg = ToolRegistry(listOf(T("read_only", requiresConfirmation = false), T("rejects", reject = true)))
        assertNull(reg.requestApproval("nope", "{}").approvalRequest)
        assertNull(reg.requestApproval("read_only", "{}").approvalRequest)
        assertNull(reg.requestApproval("rejects", "{}").approvalRequest)
        assertTrue(reg.pendingRequests.value.isEmpty())
    }

    @Test fun getAppIsNeverAutoApprovable() {
        val reg = ToolRegistry(listOf(T(ToolNames.GET_APP, allowsAutoApprove = true)))
        assertFalse(reg.canAutoApprove(ToolNames.GET_APP))
        assertFalse(reg.setAutoApprove(ToolNames.GET_APP, true))
        assertTrue(ToolNames.GET_APP in ToolNames.ALL)
    }
}
