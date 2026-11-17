package com.kokannadian.companion.core.tools

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * [DisplayText] rides next to the model text and never changes it: the registry copies a tool's
 * [CompanionTool.approvalDisplay] onto the [ApprovalRequest], keeps the needs-approval message / data exactly as
 * before, keeps a rejected binding's display, and treats a throwing approvalDisplay as none.
 */
class ToolDisplayTextTest {
    private data class Shown(
        val s: String,
    ) : DisplayText

    private class Tool(
        val display: () -> DisplayText?,
        val reject: ToolResult? = null,
    ) : CompanionTool {
        override val name = "delete_note"
        override val description = "fake"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""

        override fun approvalSummary(argsJson: String) = "delete your note \"x\""

        override fun approvalDisplay(argsJson: String): DisplayText? = display()

        override fun bindForApproval(argsJson: String): ApprovalBinding =
            reject?.let { ApprovalBinding.Reject(it) } ?: ApprovalBinding.Bind(argsJson)

        override suspend fun invoke(argsJson: String) = ToolResult(true, "Deleted your note \"x\".", "{}", display = Shown("deleted"))
    }

    private fun registry(t: CompanionTool) = ToolRegistry(listOf(t), clock = { 0L }, newId = { "req" })

    @Test fun requestCarriesTheDisplayAndTheModelTextIsUnchanged() =
        runTest {
            val shown = Shown("card")
            val r = registry(Tool({ shown })).dispatch("delete_note", "{}", CallOrigin.USER)
            assertSame(shown, r.approvalRequest!!.display)
            assertEquals("delete your note \"x\"", r.approvalRequest!!.summary)
            assertEquals("Waiting for your OK to delete your note \"x\".", r.message)
            assertEquals("""{"error":"needs_approval","request_id":"req","summary":"delete your note \"x\""}""", r.data)
            assertNull(r.display)
        }

    @Test fun throwingOrMissingDisplayIsNone() =
        runTest {
            assertNull(registry(Tool({ error("boom") })).dispatch("delete_note", "{}", CallOrigin.USER).approvalRequest!!.display)
            assertNull(registry(Tool({ null })).dispatch("delete_note", "{}", CallOrigin.USER).approvalRequest!!.display)
            val bare =
                object : CompanionTool {
                    override val name = "x"
                    override val description = "x"
                    override val parametersJsonSchema = "{}"

                    override suspend fun invoke(argsJson: String) = ToolResult.success("ran")
                }
            assertNull(bare.approvalDisplay("{}"))
        }

    @Test fun rejectedBindingKeepsItsDisplayAndApprovedRunReturnsTheTools() =
        runTest {
            val shown = Shown("none")
            val rejected = registry(Tool({ null }, reject = ToolResult(true, "I couldn't find that note.", "{}", display = shown)))
            val r = rejected.dispatch("delete_note", "{}", CallOrigin.USER)
            assertEquals(false, r.ok)
            assertEquals("I couldn't find that note.", r.message)
            assertSame(shown, r.display)

            val reg = registry(Tool({ null }))
            val req = reg.dispatch("delete_note", "{}", CallOrigin.USER).approvalRequest!!
            val ran = reg.dispatch("delete_note", req.argsJson, CallOrigin.USER, reg.approve(req.id))
            assertEquals("Deleted your note \"x\".", ran.message)
            assertEquals(Shown("deleted"), ran.display)
        }
}
