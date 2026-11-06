package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.llm.ToolCall
import com.kokannadian.companion.core.tools.ApprovalRequest
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.GetApp
import com.kokannadian.companion.core.tools.InMemoryAutoApproveStore
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * EU-AI-OUTPUT-MARKING-SPEC E1 through the real ChatController and the real :actions tools: the label marks AI-generated
 * items only. A reminder or note the deterministic intent parser built from the user's own words is USER
 * (aiWritten = false); one the chat model emitted as a tool call is MODEL (aiWritten = true). The origin is stored with
 * the pending card, so Allow, a permission step and "ask again" after an expired card all keep it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatOriginAiWrittenTest {
    /** A chat model that answers every turn with [call] (the parser didn't match the user's text). */
    private class ToolCallingModel(
        var call: ToolCall? = null,
    ) : LlmBackend {
        override val id = "fake-model"

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ) = LlmReply("", listOfNotNull(call))
    }

    private class Session(
        val g: TestGraph,
        val auto: InMemoryAutoApproveStore,
        val model: ToolCallingModel,
        val chat: ChatController,
    )

    private fun TestScope.session(g: TestGraph = TestGraph()): Session {
        val clock = { testScheduler.currentTime }
        val auto = InMemoryAutoApproveStore()
        val registry = ToolRegistry(g.graph.tools, clock = clock, autoApprove = auto, expiryScope = backgroundScope)
        val model = ToolCallingModel()
        val chat =
            ChatController(
                tools = registry,
                backend = model,
                parser = IntentParser { LocalDateTime.of(2026, 10, 29, 14, 0) },
                lines = PersonaLines({ LocalDate.of(2026, 10, 29) }, Locale.US),
                systemPrompt = "test persona",
                streamChunkDelayMs = 0,
                reactionMs = 0,
                clock = clock,
                expiryScope = backgroundScope,
            )
        return Session(g, auto, model, chat)
    }

    private fun Session.card() = chat.state.value.pending as? PendingAction.Confirm

    private fun Session.onlyReminder() = g.store.all().single()

    private fun Session.onlyNote() = g.notes.all().single()

    /** Text the intent parser doesn't match, so the turn goes to the model. */
    private suspend fun Session.modelCalls(
        tool: String,
        args: String,
    ) {
        model.call = ToolCall(tool, args)
        chat.send("could you sort out that thing with mom for me")
    }

    private suspend fun Session.allow() {
        assertNotNull("approval card shown", card())
        chat.respondToConfirmation(true)
        assertNull("card gone after Allow", card())
    }

    @Test fun parserReminderIsNotAiWrittenAcrossTheApprovalCard() =
        runTest {
            val s = session()
            s.chat.send("remind me in 30 minutes to call mom")
            assertEquals(CallOrigin.USER, s.card()?.origin)
            assertTrue(
                s.g.store
                    .all()
                    .isEmpty(),
            ) // nothing saved before Allow
            s.allow()
            assertFalse(s.onlyReminder().aiWritten)
        }

    @Test fun modelReminderIsAiWrittenAcrossTheApprovalCard() =
        runTest {
            val s = session()
            s.modelCalls(ToolNames.SET_REMINDER, """{"text":"call mom","in_minutes":30}""")
            assertEquals(CallOrigin.MODEL, s.card()?.origin)
            s.allow()
            assertTrue(s.onlyReminder().aiWritten)
        }

    @Test fun parserNoteIsNotAiWrittenModelNoteIs() =
        runTest {
            val s = session()
            s.chat.send("take a note: buy milk")
            assertEquals(CallOrigin.USER, s.card()?.origin)
            s.allow()
            assertFalse(s.onlyNote().aiWritten)

            val m = session()
            m.modelCalls(ToolNames.CREATE_NOTE, """{"body":"buy milk"}""")
            assertEquals(CallOrigin.MODEL, m.card()?.origin)
            m.allow()
            assertTrue(m.onlyNote().aiWritten)
        }

    @Test fun dontAskAgainRunsWithTheProducersOriginToo() =
        runTest {
            val s = session()
            s.auto.set(ToolNames.SET_REMINDER, true)
            s.chat.send("remind me in 30 minutes to call mom")
            s.modelCalls(ToolNames.SET_REMINDER, """{"text":"call dad","in_minutes":45}""")
            assertNull(s.card()) // no card: both ran right away
            // all() is sorted by trigger time: the parser's (30 min) first, then the model's (45 min).
            assertEquals(
                listOf(false, true),
                s.g.store
                    .all()
                    .map { it.aiWritten },
            )
        }

    @Test fun permissionStepAfterAllowKeepsTheOrigin() =
        runTest {
            for ((origin, expected) in listOf(CallOrigin.USER to false, CallOrigin.MODEL to true)) {
                val s = session(TestGraph(permissions = FakePermissions(postNotifications = false)))
                if (origin == CallOrigin.USER) {
                    s.chat.send("remind me in 30 minutes to call mom")
                } else {
                    s.modelCalls(ToolNames.SET_REMINDER, """{"text":"call mom","in_minutes":30}""")
                }
                s.chat.respondToConfirmation(true)
                val ask = s.chat.state.value.pending as PendingAction.Permission
                assertEquals(origin, ask.origin)
                s.g.permissions.postNotifications = true
                s.chat.onPermissionResult(granted = true)
                assertEquals("$origin", expected, s.onlyReminder().aiWritten)
            }
        }

    @Test fun askAgainAfterAnExpiredCardKeepsTheOrigin() =
        runTest {
            for ((origin, expected) in listOf(CallOrigin.USER to false, CallOrigin.MODEL to true)) {
                val s = session()
                if (origin == CallOrigin.USER) {
                    s.chat.send("remind me in 30 minutes to call mom")
                } else {
                    s.modelCalls(ToolNames.SET_REMINDER, """{"text":"call mom","in_minutes":30}""")
                }
                advanceTimeBy(ApprovalRequest.TTL_MILLIS + 1)
                runCurrent()
                assertNull(s.card())
                s.model.call = null // "yes" re-offers the stored call; the model is not asked again
                s.chat.send("yes")
                assertEquals(origin, s.card()?.origin)
                s.allow()
                assertEquals("$origin", expected, s.onlyReminder().aiWritten)
            }
        }

    @Test fun modelReminderWithRepeatIsScheduledAsRepeatingAfterAllow() =
        runTest {
            val s = session()
            // Parser doesn't recognise this free-form phrasing; the model emits set_reminder with a typed repeat.
            s.modelCalls(
                ToolNames.SET_REMINDER,
                """{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"weekdays","count":5}}""",
            )
            assertEquals(ToolNames.SET_REMINDER, s.card()?.toolName)
            assertEquals(CallOrigin.MODEL, s.card()?.origin)
            assertTrue(
                "nothing scheduled before Allow",
                s.g.store
                    .all()
                    .isEmpty(),
            )
            assertTrue(
                s.g.scheduler.scheduled
                    .isEmpty(),
            )

            s.allow()
            val r = s.onlyReminder()
            assertEquals(Repeat(Freq.WEEKDAYS, count = 5), r.repeat)
            assertTrue(r.repeat.isRepeating)
            assertTrue(r.aiWritten)
            assertEquals(
                mapOf(r.id to r.triggerAtMillis),
                s.g.scheduler.scheduled
                    .toMap(),
            )
        }

    /**
     * The get_app card ChatController shows for a missing app keeps the origin of the call that needed it: USER when the
     * intent parser built open_app from the user's words, MODEL when the chat model emitted open_app or get_app itself.
     */
    @Test fun getAppCardKeepsTheOriginOfTheCallThatNeededIt() =
        runTest {
            val noApps = { TestGraph(catalog = FakeCatalog(apps = emptyList())) }
            val user = session(noApps())
            user.chat.send("open Spotify")
            assertEquals(ToolNames.GET_APP, user.card()?.toolName)
            assertEquals(CallOrigin.USER, user.card()?.origin)

            val viaOpenApp = session(noApps())
            viaOpenApp.modelCalls(ToolNames.OPEN_APP, """{"app_name":"Spotify"}""")
            assertEquals(ToolNames.GET_APP, viaOpenApp.card()?.toolName)
            assertEquals(CallOrigin.MODEL, viaOpenApp.card()?.origin)

            val direct = session(noApps())
            direct.modelCalls(ToolNames.GET_APP, """{"app_name":"Spotify"}""")
            assertEquals(ToolNames.GET_APP, direct.card()?.toolName)
            assertEquals(CallOrigin.MODEL, direct.card()?.origin)
            assertTrue(
                "nothing opened before Allow",
                direct.g.launcher.launched
                    .isEmpty(),
            )
        }

    /** The get_app resume card is always USER; that is safe only while no resumable tool stores a labelled item. */
    @Test fun resumableToolsStoreNoLabelledItems() {
        val labelled = setOf(ToolNames.SET_REMINDER, ToolNames.CREATE_NOTE, ToolNames.EDIT_REMINDER)
        assertTrue(GetApp.RESUMABLE.intersect(labelled).isEmpty())
    }
}
