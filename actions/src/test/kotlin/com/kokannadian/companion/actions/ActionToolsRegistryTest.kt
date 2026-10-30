package com.kokannadian.companion.actions

import com.kokannadian.companion.chat.intent.Intent
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** Registry wiring + contract with :chat's IntentParser (the args it emits must be accepted as-is). */
class ActionToolsRegistryTest {
    @Test fun registryHasAllToolsInCanonicalOrder() {
        val reg = ToolRegistry(TestGraph().graph.tools)
        assertEquals(ToolNames.ALL, reg.all().map { it.name })
        for (t in reg.all()) {
            val schema = JSONObject(t.parametersJsonSchema)
            assertEquals(t.name, "object", schema.getString("type"))
            val props = schema.getJSONObject("properties")
            val required = schema.getJSONArray("required")
            for (i in 0 until required.length()) assertTrue("${t.name} requires ${required[i]}", props.has(required.getString(i)))
            assertTrue(t.description.isNotBlank())
        }
        // Every state-changing tool needs Allow; only the read-only list tools don't.
        assertEquals(
            listOf(ToolNames.LIST_NOTES, ToolNames.LIST_REMINDERS),
            reg.all().filter { !it.requiresConfirmation }.map { it.name },
        )
        // "Don't ask again" is never possible for calendar writes or cancelling reminders.
        assertEquals(
            listOf(ToolNames.SET_REMINDER, ToolNames.SET_ALARM, ToolNames.START_TIMER, ToolNames.CREATE_NOTE, ToolNames.OPEN_APP),
            reg.all().filter { reg.canAutoApprove(it.name) }.map { it.name },
        )
    }

    private val parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) }

    private fun dispatch(
        g: TestGraph,
        text: String,
        expectTool: String,
    ) = runBlocking {
        val i = parser.parse(text)
        assertTrue("$text -> $i", i is Intent.Tool)
        i as Intent.Tool
        assertEquals(expectTool, i.toolName)
        val reg = ToolRegistry(g.graph.tools)
        val ask = reg.dispatch(i.toolName, i.argsJson)
        val req = ask.approvalRequest
        assertTrue("$text should ask first: ${ask.message}", req != null && !ask.ok)
        assertTrue("$text: summary \"${req!!.summary}\"", req.summary.isNotBlank() && !req.summary.startsWith("use "))
        // The user taps Allow on the card.
        reg.dispatch(i.toolName, i.argsJson, reg.approve(req.id))
    }

    @Test fun remindMeIn2MinutesEndToEnd() {
        val g = TestGraph()
        val r = dispatch(g, "remind me in 2 minutes to stretch", ToolNames.SET_REMINDER)
        assertTrue(r.message, r.ok)
        val rem = g.store.all().single()
        assertEquals("stretch", rem.text)
        assertEquals(TEST_NOW.plusSeconds(120).toEpochMilli(), g.scheduler.scheduled[rem.id])
        // The alarm goes off two minutes later -> a notification is shown.
        g.clock.now = TEST_NOW.plusSeconds(120)
        g.engine.onFired(rem.id)
        assertEquals(
            "stretch",
            g.notifier.shown
                .single()
                .text,
        )
    }

    @Test fun everyParserIntentIsAcceptedByItsTool() {
        val cases =
            listOf(
                "remind me to call mom at 6 pm" to ToolNames.SET_REMINDER,
                "Remind me to take the bins out tomorrow at 8am" to ToolNames.SET_REMINDER,
                "remind me on Monday at 10 to pay rent" to ToolNames.SET_REMINDER,
                "Set alarm 5:30 pm called gym" to ToolNames.SET_ALARM,
                "wake me up at 6:45" to ToolNames.SET_ALARM,
                "hey, can you set a 10 min timer for pasta please" to ToolNames.START_TIMER,
                "Start a 1 hour 30 minute timer" to ToolNames.START_TIMER,
                "add dentist to my calendar tomorrow at 3pm" to ToolNames.ADD_CALENDAR_EVENT,
                "schedule a meeting with Sam on Friday at 10am for 2 hours" to ToolNames.ADD_CALENDAR_EVENT,
                "take a note: buy oat milk" to ToolNames.CREATE_NOTE,
                "create a note called Gift ideas: scarf, book" to ToolNames.CREATE_NOTE,
                "open Spotify" to ToolNames.OPEN_APP,
            )
        for ((text, tool) in cases) {
            val r = dispatch(TestGraph(), text, tool)
            assertTrue("$text -> ${r.message} ${r.data}", r.ok)
        }
    }

    @Test fun unknownToolAndBadJsonNeverThrow() =
        runBlocking {
            val reg = ToolRegistry(TestGraph().graph.tools)
            assertFalse(reg.dispatch("nope", "{}").ok)
            for (name in ToolNames.ALL) {
                assertFalse(name, reg.dispatch(name, "not json").ok)
                val req = reg.dispatch(name, "not json").approvalRequest ?: continue
                assertFalse(name, reg.dispatch(name, "not json", reg.approve(req.id)).ok)
            }
        }
}
