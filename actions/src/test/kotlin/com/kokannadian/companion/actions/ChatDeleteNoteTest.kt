package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.notes.Note
import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.tools.InMemoryAutoApproveStore
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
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
 * K6 through the real ChatController and the real :actions tools, no chat model: typing "delete my note about …" asks
 * first with a card naming that one note, deletes only it after Allow, and deletes nothing on Not now. Several matches
 * or none are answered without a card.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatDeleteNoteTest {
    private val g = TestGraph()
    private lateinit var registry: ToolRegistry

    private fun TestScope.chat(): ChatController {
        val clock = { testScheduler.currentTime }
        registry = ToolRegistry(g.graph.tools, clock = clock, autoApprove = InMemoryAutoApproveStore(), expiryScope = backgroundScope)
        return ChatController(
            tools = registry,
            parser = IntentParser { LocalDateTime.of(2026, 10, 30, 18, 0) },
            lines = PersonaLines({ LocalDate.of(2026, 10, 30) }, Locale.US),
            systemPrompt = "test persona",
            streamChunkDelayMs = 0,
            reactionMs = 0,
            clock = clock,
            expiryScope = backgroundScope,
        )
    }

    private fun note(
        id: String,
        title: String?,
        body: String,
    ) = g.notes.add(Note(id, title, body, TEST_NOW.toEpochMilli()))

    private fun ChatController.card() = state.value.pending as? PendingAction.Confirm

    @Test fun typedDeleteAsksWithTheNotesNameAndDeletesOnlyItAfterAllow() =
        runTest {
            note("n1", "groceries", "milk, eggs")
            note("n2", "gift ideas", "scarf")
            val c = chat()
            val ask = c.send("delete my note about groceries")
            val card = c.card()!!
            assertEquals(ToolNames.DELETE_NOTE, card.toolName)
            assertEquals("the approval is bound to that note's id", """{"id":"n1"}""", card.request?.argsJson)
            assertEquals("Want me to delete your note \"groceries\"? Tap Allow.", card.prompt)
            assertTrue(ask, ask.contains("groceries"))
            assertEquals("nothing deleted before Allow", 2, g.notes.all().size)

            val done = c.respondToConfirmation(true)
            assertTrue(done, done.contains("Deleted your note \"groceries\""))
            assertEquals(listOf("n2"), g.notes.all().map { it.id })
        }

    @Test fun notNowDeletesNothing() =
        runTest {
            note("n1", "groceries", "milk")
            val c = chat()
            c.send("delete the groceries note")
            assertNotNull(c.card())
            c.respondToConfirmation(false)
            assertNull(c.card())
            assertEquals(1, g.notes.all().size)
        }

    /** The K6 follow-up: "which one?" and "couldn't find" are plain replies, never the "Hmm, I couldn't do that (…)" wrap. */
    private fun assertPlain(reply: String) {
        for (wrap in listOf("Hmm, I couldn't", "That didn't work", "Want to try again?", "Shall we try once more?")) {
            assertFalse(reply, reply.contains(wrap))
        }
    }

    @Test fun severalMatchesAreAPlainWhichOneQuestionWithoutACard() =
        runTest {
            note("n1", "gift ideas for mom", "scarf")
            note("n2", "gift ideas for dad", "book")
            val c = chat()
            val reply = c.send("delete my note about gift ideas")
            assertNull(c.card())
            assertEquals("A few notes match: \"gift ideas for mom\"; \"gift ideas for dad\". Which one?", reply)
            assertPlain(reply)
            assertEquals("nothing deleted", 2, g.notes.all().size)
        }

    @Test fun noMatchIsAPlainCouldntFindReplyWithoutACard() =
        runTest {
            note("n1", "groceries", "milk")
            val c = chat()
            val reply = c.send("delete my note about passports")
            assertNull(c.card())
            assertEquals("I couldn't find that note. It may already be deleted.", reply)
            assertPlain(reply)
            assertEquals("nothing deleted", 1, g.notes.all().size)
        }

    @Test fun aNoteGoneByAllowIsAPlainCouldntFindReply() =
        runTest {
            note("n1", "groceries", "milk")
            val c = chat()
            c.send("delete my note about groceries")
            assertNotNull(c.card())
            g.notes.remove("n1") // deleted from the Notes screen while the card is up
            val reply = c.respondToConfirmation(true)
            assertEquals("I couldn't find that note. It may already be deleted.", reply)
            assertPlain(reply)
        }

    /**
     * Lead's decision on #218: the `answered` flag stays and the registry rule stays (ToolRegistry.dispatch: a
     * bindForApproval Reject is always ok=false). This pins both at once on the typed path: the chat shows the plain
     * answer, and the result the registry handed the chat (recorded in its history as the TOOL message) is still a failure.
     */
    @Test fun typedRejectIsPlainInChatButAFailureInRegistry() =
        runTest {
            note("n1", "gift ideas for mom", "scarf")
            note("n2", "gift ideas for dad", "book")
            val c = chat()
            val cases =
                listOf(
                    "gift ideas" to "A few notes match: \"gift ideas for mom\"; \"gift ideas for dad\". Which one?",
                    "passports" to "I couldn't find that note. It may already be deleted.",
                )
            for ((about, plain) in cases) {
                val typed = "delete my note about $about"
                val reply = c.send(typed)
                assertEquals(typed, plain, reply)
                assertPlain(reply)
                assertNull(typed, c.card())

                val tool = c.history.last { it.role == ChatMessage.Role.TOOL && it.toolName == ToolNames.DELETE_NOTE }
                val recorded = JSONObject(tool.content)
                assertFalse("the registry's result the chat got is a failure: $typed", recorded.getBoolean("ok"))
                assertTrue(typed, dataOf(recorded).getBoolean("answered"))
                assertFalse(typed, dataOf(recorded).getBoolean("deleted"))

                val direct = registry.dispatch(ToolNames.DELETE_NOTE, JSONObject().put("text", about).toString())
                assertFalse("the registry itself still reports a failure: $typed", direct.ok)
                assertNull(typed, direct.approvalRequest)
                assertTrue(typed, JSONObject(direct.data!!).getBoolean("answered"))
            }
            assertTrue("no card left pending", registry.pendingRequests.value.isEmpty())
            assertEquals("nothing deleted", 2, g.notes.all().size)
        }

    private fun dataOf(recorded: JSONObject): JSONObject =
        when (val d = recorded.get("data")) {
            is JSONObject -> d
            else -> JSONObject(d.toString())
        }
}
