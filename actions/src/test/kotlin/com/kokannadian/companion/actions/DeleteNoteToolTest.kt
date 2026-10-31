package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.notes.JsonFileNoteStore
import com.kokannadian.companion.actions.notes.Note
import com.kokannadian.companion.core.tools.ApprovalErrors
import com.kokannadian.companion.core.tools.InMemoryAutoApproveStore
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** delete_note: by id or by text (K6), always behind Allow (never auto-approved), bound to the one note the card names. */
class DeleteNoteToolTest {
    @get:Rule val tmp = TemporaryFolder()

    private var now = 1_000_000L
    private val g = TestGraph()
    private val autoApprove = InMemoryAutoApproveStore()
    private val reg = ToolRegistry(g.graph.tools, clock = { now }, autoApprove = autoApprove)

    private fun note(
        id: String,
        title: String?,
        body: String,
    ) = Note(id, title, body, TEST_NOW.toEpochMilli()).also { g.notes.add(it) }

    private fun error(data: String?) = data?.json()?.optString("error")

    /** A plain "nothing deleted" answer (K6 follow-up): its `match` ("several" / "none"), else null. No `error` code. */
    private fun answer(data: String?): String? =
        data?.json()?.takeIf { it.optBoolean("answered") && !it.optBoolean("deleted", true) && !it.has("error") }?.optString("match")

    @Test fun deleteAsksFirstNamesTheNoteAndOnlyRunsAfterAllow() =
        runBlocking {
            note("n1", "groceries", "milk, eggs")
            note("n2", null, "call the plumber\nabout the sink")
            val ask = reg.dispatch(ToolNames.DELETE_NOTE, """{"id":"n1"}""")
            assertFalse(ask.ok)
            val req = ask.approvalRequest!!
            assertEquals("delete your note \"groceries\"", req.summary)
            assertEquals("""{"id":"n1"}""", req.argsJson)
            assertEquals("nothing deleted before Allow", 2, g.notes.all().size)

            val r = reg.dispatch(ToolNames.DELETE_NOTE, req.argsJson, reg.approve(req.id))
            assertTrue(r.message, r.ok)
            assertEquals("Deleted your note \"groceries\".", r.message)
            assertTrue(r.data!!.json().getBoolean("deleted"))
            assertEquals(listOf("n2"), g.notes.all().map { it.id })
        }

    @Test fun untitledNoteIsNamedByItsFirstLine() {
        note("n2", null, "call the plumber\nabout the sink")
        val t = g.graph.tools.single { it.name == ToolNames.DELETE_NOTE }
        assertEquals("delete your note \"call the plumber\"", t.approvalSummary("""{"id":"n2"}"""))
        assertEquals("delete a note", t.approvalSummary("""{"id":"nope"}"""))
        assertEquals("delete a note", t.approvalSummary("not json"))
    }

    @Test fun notNowDeletesNothing() =
        runBlocking {
            note("n1", "groceries", "milk")
            val req = reg.dispatch(ToolNames.DELETE_NOTE, """{"id":"n1"}""").approvalRequest!!
            assertTrue(reg.deny(req.id))
            assertNull("a denied card can't be approved", reg.approve(req.id))
            assertEquals(1, g.notes.all().size)
        }

    @Test fun expiredCardDeletesNothing() =
        runBlocking {
            note("n1", "groceries", "milk")
            val req = reg.dispatch(ToolNames.DELETE_NOTE, """{"id":"n1"}""").approvalRequest!!
            val approval = reg.approve(req.id)
            now += 2 * 60_000L
            val r = reg.dispatch(ToolNames.DELETE_NOTE, req.argsJson, approval)
            assertFalse(r.ok)
            assertEquals(ApprovalErrors.EXPIRED, error(r.data))
            assertEquals(1, g.notes.all().size)
        }

    @Test fun neverAutoApproveable() =
        runBlocking {
            note("n1", "groceries", "milk")
            assertFalse(reg.canAutoApprove(ToolNames.DELETE_NOTE))
            assertFalse(reg.setAutoApprove(ToolNames.DELETE_NOTE, true))
            autoApprove.set(ToolNames.DELETE_NOTE, true) // tampered store
            val r = reg.dispatch(ToolNames.DELETE_NOTE, """{"id":"n1"}""")
            assertFalse(r.ok)
            assertNotNull("card still shown", r.approvalRequest)
            assertEquals(1, g.notes.all().size)
        }

    @Test fun unknownIdIsAnsweredWithoutACard() =
        runBlocking {
            val r = reg.dispatch(ToolNames.DELETE_NOTE, """{"id":"ghost"}""")
            assertFalse(r.ok)
            assertNull(r.approvalRequest)
            assertEquals("none", answer(r.data))
            assertEquals("I couldn't find that note. It may already be deleted.", r.message)
            assertTrue(reg.pendingRequests.value.isEmpty())
        }

    @Test fun missingOrBadIdIsInvalidArgsWithoutACard() =
        runBlocking {
            for (args in listOf("{}", """{"id":""}""", """{"id":"  "}""", """{"id":7}""", "not json")) {
                val r = reg.dispatch(ToolNames.DELETE_NOTE, args)
                assertFalse(args, r.ok)
                assertNull(args, r.approvalRequest)
                assertEquals(args, "invalid_args", error(r.data))
            }
        }

    @Test fun noteDeletedWhileTheCardIsUpFailsCleanly() =
        runBlocking {
            note("n1", "groceries", "milk")
            note("n2", "gifts", "scarf")
            val req = reg.dispatch(ToolNames.DELETE_NOTE, """{"id":"n1"}""").approvalRequest!!
            g.notes.remove("n1") // deleted elsewhere (e.g. from chat) before Allow
            val r = reg.dispatch(ToolNames.DELETE_NOTE, req.argsJson, reg.approve(req.id))
            assertTrue("a plain answer, not a failure", r.ok)
            assertEquals("none", answer(r.data))
            assertEquals("I couldn't find that note. It may already be deleted.", r.message)
            assertEquals("the other note is untouched", listOf("n2"), g.notes.all().map { it.id })
        }

    @Test fun approvalIsBoundToThatNoteId() =
        runBlocking {
            note("n1", "groceries", "milk")
            note("n2", "gifts", "scarf")
            val req = reg.dispatch(ToolNames.DELETE_NOTE, """{"id":"n1"}""").approvalRequest!!
            val r = reg.dispatch(ToolNames.DELETE_NOTE, """{"id":"n2"}""", reg.approve(req.id))
            assertFalse(r.ok)
            assertEquals(ApprovalErrors.MISMATCH, error(r.data))
            assertEquals(2, g.notes.all().size)
        }

    @Test fun jsonStoreRemovesOnlyThatNoteAndPersists() {
        val file = File(tmp.root, JsonFileNoteStore.FILE_NAME)
        val store = JsonFileNoteStore(file)
        store.add(Note("a", "one", "1", 1))
        store.add(Note("b", null, "2", 2))
        assertEquals("one", store.remove("a")?.title)
        assertNull(store.remove("a"))
        assertNull(JsonFileNoteStore(File(tmp.root, "missing.json")).remove("a"))
        assertEquals(listOf("b"), JsonFileNoteStore(file).all().map { it.id })
        assertEquals("b", JsonFileNoteStore(file).get("b")?.id)
    }

    // ---- by text (K6: "delete my note about groceries" typed in the chat) ----

    @Test fun byTextFindsTheOneNoteBindsItsIdAndDeletesOnlyIt() =
        runBlocking {
            note("n1", "Groceries", "milk, eggs")
            note("n2", null, "call the plumber\nabout the sink")
            val ask = reg.dispatch(ToolNames.DELETE_NOTE, """{"text":"groceries"}""")
            val req = ask.approvalRequest!!
            assertEquals("delete your note \"Groceries\"", req.summary)
            assertEquals("the card is bound to that note's id", """{"id":"n1"}""", req.argsJson)
            assertEquals("nothing deleted before Allow", 2, g.notes.all().size)
            val r = reg.dispatch(ToolNames.DELETE_NOTE, req.argsJson, reg.approve(req.id))
            assertTrue(r.message, r.ok)
            assertEquals("Deleted your note \"Groceries\".", r.message)
            assertEquals(listOf("n2"), g.notes.all().map { it.id })
        }

    @Test fun byTextAlsoMatchesTheBody() =
        runBlocking {
            note("n1", "groceries", "milk, eggs")
            note("n2", null, "call the plumber\nabout the SINK")
            val req = reg.dispatch(ToolNames.DELETE_NOTE, """{"text":"sink"}""").approvalRequest!!
            assertEquals("""{"id":"n2"}""", req.argsJson)
            assertEquals("delete your note \"call the plumber\"", req.summary)
        }

    @Test fun severalMatchesAreListedWithoutACardAndNothingIsGuessed() =
        runBlocking {
            note("n1", "gift ideas for mom", "scarf")
            note("n2", "gift ideas for dad", "book")
            note("n3", "groceries", "milk")
            val r = reg.dispatch(ToolNames.DELETE_NOTE, """{"text":"gift ideas"}""")
            assertFalse(r.ok)
            assertNull(r.approvalRequest)
            assertEquals("several", answer(r.data))
            assertEquals("A few notes match: \"gift ideas for mom\"; \"gift ideas for dad\". Which one?", r.message)
            assertEquals(
                2,
                r.data!!
                    .json()
                    .getJSONArray("candidates")
                    .length(),
            )
            assertTrue(reg.pendingRequests.value.isEmpty())
            assertEquals(3, g.notes.all().size)
        }

    @Test fun anExactTitleWinsOverLongerOnes() =
        runBlocking {
            note("n1", "groceries for the party", "chips")
            note("n2", "Groceries", "milk")
            val req = reg.dispatch(ToolNames.DELETE_NOTE, """{"text":"groceries"}""").approvalRequest!!
            assertEquals("""{"id":"n2"}""", req.argsJson)
        }

    @Test fun noMatchIsAnsweredWithoutACard() =
        runBlocking {
            note("n1", "groceries", "milk")
            val r = reg.dispatch(ToolNames.DELETE_NOTE, """{"text":"passport"}""")
            assertNull(r.approvalRequest)
            assertEquals("none", answer(r.data))
            for (args in listOf("""{"text":""}""", """{"text":"  "}""", """{"text":7}""")) {
                val bad = reg.dispatch(ToolNames.DELETE_NOTE, args)
                assertNull(args, bad.approvalRequest)
                assertEquals(args, "invalid_args", error(bad.data))
            }
            assertEquals(1, g.notes.all().size)
        }

    @Test fun anIdWinsOverText() =
        runBlocking {
            note("n1", "groceries", "milk")
            note("n2", "gifts", "scarf")
            val req = reg.dispatch(ToolNames.DELETE_NOTE, """{"id":"n2","text":"groceries"}""").approvalRequest!!
            assertEquals("""{"id":"n2"}""", req.argsJson)
        }

    @Test fun severalOrNoMatchesAreAnOkAnswerFromTheToolItself() =
        runBlocking {
            note("n1", "gift ideas for mom", "scarf")
            note("n2", "gift ideas for dad", "book")
            val t = g.graph.tools.single { it.name == ToolNames.DELETE_NOTE }
            val many = t.invoke("""{"text":"gift ideas"}""")
            assertTrue(many.message, many.ok)
            assertEquals("several", answer(many.data))
            assertEquals("A few notes match: \"gift ideas for mom\"; \"gift ideas for dad\". Which one?", many.message)
            val none = t.invoke("""{"text":"passports"}""")
            assertTrue(none.message, none.ok)
            assertEquals("none", answer(none.data))
            assertEquals("I couldn't find that note. It may already be deleted.", none.message)
            assertEquals("nothing deleted", 2, g.notes.all().size)
        }
}
