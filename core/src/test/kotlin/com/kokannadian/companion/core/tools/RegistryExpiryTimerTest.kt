package com.kokannadian.companion.core.tools

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lead decision: the registry owns approval expiry (timer per card on the injected monotonic clock) and publishes it. */
@OptIn(ExperimentalCoroutinesApi::class)
class RegistryExpiryTimerTest {
    private class Gated : CompanionTool {
        override val name = ToolNames.SET_REMINDER
        override val description = "gated"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        var calls = 0

        override suspend fun invoke(argsJson: String): ToolResult {
            calls++
            return ToolResult.success("ok")
        }
    }

    @Test fun unansweredRequestExpiresOnItsOwnAndIsPublished() =
        runTest {
            val t = Gated()
            val reg = ToolRegistry(listOf(t), clock = { testScheduler.currentTime }, expiryScope = backgroundScope)
            val seen = mutableListOf<ApprovalRequest>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { reg.expired.toList(seen) }
            val req = reg.dispatch(t.name, "{}").approvalRequest!!
            assertEquals(listOf(req), reg.pendingRequests.value)
            advanceTimeBy(ApprovalRequest.TTL_MILLIS - 1)
            runCurrent()
            assertTrue(seen.isEmpty())
            advanceTimeBy(2)
            runCurrent()
            assertEquals(listOf(req), seen)
            assertTrue(reg.pendingRequests.value.isEmpty())
            assertNull("expired = denied", reg.approve(req.id))
            assertEquals(0, t.calls)
        }

    @Test fun answeredRequestIsNotPublishedAsExpired() =
        runTest {
            val t = Gated()
            val reg = ToolRegistry(listOf(t), clock = { testScheduler.currentTime }, expiryScope = backgroundScope)
            val seen = mutableListOf<ApprovalRequest>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { reg.expired.toList(seen) }
            val a = reg.dispatch(t.name, "{}").approvalRequest!!
            val b = reg.dispatch(t.name, "{}").approvalRequest!!
            assertTrue(reg.dispatch(t.name, "{}", reg.approve(a.id)).ok)
            reg.deny(b.id)
            advanceTimeBy(10 * 60_000L)
            runCurrent()
            assertTrue(seen.isEmpty())
            assertEquals(1, t.calls)
        }
}
