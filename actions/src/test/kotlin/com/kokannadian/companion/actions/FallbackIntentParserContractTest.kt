package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.notes.Note
import com.kokannadian.companion.core.intent.FallbackIntentParser
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contract between :core's [FallbackIntentParser] and the real Actions tools: every proposed call uses only schema
 * keys, still stops at the approval card (nothing runs before Allow), and is accepted as-is once approved (including the
 * weekly SAT+SUN and monthly repeats and the next-week / in-N-weeks dates).
 * Clock: Thursday 2026-10-29 14:00 America/Edmonton (TEST_NOW).
 */
class FallbackIntentParserContractTest {
    private val cases =
        listOf(
            "can you ping me in 10 minutes to take the lasagna out" to ToolNames.SET_REMINDER,
            "I don't want to forget to call mom at 6 tonight" to ToolNames.SET_REMINDER,
            "every Monday at 6pm, I need a heads up about laundry" to ToolNames.SET_REMINDER,
            "weekdays at 8:30 can you ping me to leave for the bus" to ToolNames.SET_REMINDER,
            "every weekend at 10am remind me to call my sister" to ToolNames.SET_REMINDER,
            "on the 1st of every month at 9am remind me to pay rent" to ToolNames.SET_REMINDER,
            "next friday at 2, remind me to pick up the cake" to ToolNames.SET_REMINDER,
            "remind me every other day at 9am to water the plants" to ToolNames.SET_REMINDER,
            "remind me every 2 weeks on monday and thursday at 9am to water the garden" to ToolNames.SET_REMINDER,
            "in two weeks at 6pm, nudge me to book the vet" to ToolNames.SET_REMINDER,
            "add a calendar event next wednesday at 3pm called dentist checkup" to ToolNames.ADD_CALENDAR_EVENT,
            "I need the clock to go off at 6:30 in the morning" to ToolNames.SET_ALARM,
            "start counting down 90 seconds for the tea" to ToolNames.START_TIMER,
            "block out Saturday evening from 7 to 9 for the concert at the library" to ToolNames.ADD_CALENDAR_EVENT,
            "I need an hour for tax paperwork tomorrow at 4" to ToolNames.ADD_CALENDAR_EVENT,
            "could you keep this for me, the plant food is under the sink" to ToolNames.CREATE_NOTE,
            "deelte the parking memo when you can" to ToolNames.DELETE_NOTE,
            "can you hop into Spotify for me" to ToolNames.OPEN_APP,
            "switch me over to the camera" to ToolNames.OPEN_APP,
        )

    @Test fun everyProposalUsesSchemaKeysAndNeedsApproval() =
        runBlocking {
            for ((text, tool) in cases) {
                val g = TestGraph()
                g.notes.add(Note("n1", "Parking", "level 3, spot 42", TEST_NOW.toEpochMilli()))
                val call = FallbackIntentParser(g.clock).parse(text)
                assertNotNull(text, call)
                assertEquals(text, tool, call!!.name)
                val reg = ToolRegistry(g.graph.tools)
                val schema = JSONObject(reg.all().single { it.name == tool }.parametersJsonSchema)
                val props = schema.getJSONObject("properties")
                val args = JSONObject(call.argsJson)
                for (k in args.keys()) assertTrue("$text: $k is not in the $tool schema", props.has(k))
                val required = schema.getJSONArray("required")
                for (i in 0 until required.length()) assertTrue("$text: missing ${required[i]}", args.has(required.getString(i)))

                val ask = reg.dispatch(call.name, call.argsJson)
                val req = ask.approvalRequest
                assertFalse("$text ran without approval", ask.ok)
                assertNotNull("$text should show an approval card: ${ask.message}", req)
                assertTrue(g.store.all().isEmpty() && g.catalog.launched.isEmpty())
                val done = reg.dispatch(call.name, req!!.argsJson, reg.approve(req.id))
                assertTrue("$text -> ${done.message} ${done.data}", done.ok)
            }
        }

    @Test fun intervalProposalsMatchTheRepeatSchemaAndShowOnTheCard() =
        runBlocking {
            val expected =
                mapOf(
                    "remind me every other day at 9am to water the plants" to "every 2 days",
                    "every 3 days at 8pm remind me to change the cat litter" to "every 3 days",
                    "remind me every other friday at 5pm to submit my timesheet" to "every 2 weeks on Fri",
                    "remind me every 2 weeks on monday and thursday at 9am to water the garden" to "every 2 weeks on Mon, Thu",
                )
            for ((text, label) in expected) {
                val g = TestGraph()
                val call = FallbackIntentParser(g.clock).parse(text)!!
                val reg = ToolRegistry(g.graph.tools)
                val schema = JSONObject(reg.all().single { it.name == ToolNames.SET_REMINDER }.parametersJsonSchema)
                val repeatProps = schema.getJSONObject("properties").getJSONObject("repeat").getJSONObject("properties")
                val repeat = JSONObject(call.argsJson).getJSONObject("repeat")
                for (k in repeat.keys()) assertTrue("$text: repeat.$k is not in the schema", repeatProps.has(k))
                val ask = reg.dispatch(call.name, call.argsJson)
                val req = ask.approvalRequest
                assertNotNull("$text: ${ask.message}", req)
                assertTrue("$text card: ${req!!.summary}", req.summary.contains(label))
                val done = reg.dispatch(call.name, req.argsJson, reg.approve(req.id))
                assertTrue("$text -> ${done.message}", done.ok)
                assertTrue(
                    g.store
                        .all()
                        .single()
                        .repeat.interval > 1,
                )
            }
        }
}
