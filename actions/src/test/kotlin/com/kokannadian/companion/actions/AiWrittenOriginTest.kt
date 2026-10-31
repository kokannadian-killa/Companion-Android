package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.notes.Note
import com.kokannadian.companion.actions.reminders.AndroidReminderNotifier
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderActions
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.InMemoryAutoApproveStore
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * EU-AI-OUTPUT-MARKING-SPEC E1: who asked (CallOrigin) decides `aiWritten` on reminders and notes; it is stored as
 * `ai_written`, older files read as false, an app-UI edit clears it, and snooze / the next occurrence keep it.
 */
class AiWrittenOriginTest {
    private val g = TestGraph()
    private val reg = ToolRegistry(g.graph.tools, autoApprove = InMemoryAutoApproveStore())

    /** Through the registry exactly as the app does it: ask (card), then the approved call, both with [origin]. */
    private fun call(
        tool: String,
        args: String,
        origin: CallOrigin,
    ): ToolResult =
        runBlocking {
            val ask = reg.dispatch(tool, args, origin)
            val req = ask.approvalRequest ?: return@runBlocking ask
            reg.dispatch(tool, req.argsJson, origin, reg.approve(req.id))
        }

    private fun setReminder(
        origin: CallOrigin,
        args: String = """{"text":"call mom","in_minutes":30}""",
    ): Reminder {
        val r = call(ToolNames.SET_REMINDER, args, origin)
        assertTrue(r.message, r.ok)
        return g.store.get(r.data!!.json().getString("id"))!!
    }

    @Test fun modelCallsAreAiWrittenUserCallsAreNot() {
        assertTrue(setReminder(CallOrigin.MODEL).aiWritten)
        assertFalse(setReminder(CallOrigin.USER).aiWritten)

        assertTrue(call(ToolNames.CREATE_NOTE, """{"title":"a","body":"milk"}""", CallOrigin.MODEL).ok)
        assertTrue(call(ToolNames.CREATE_NOTE, """{"title":"b","body":"eggs"}""", CallOrigin.USER).ok)
        assertEquals(mapOf("a" to true, "b" to false), g.notes.all().associate { it.title to it.aiWritten })
    }

    @Test fun theListToolsReportTheFlagForTheApp() {
        setReminder(CallOrigin.MODEL)
        call(ToolNames.CREATE_NOTE, """{"body":"milk"}""", CallOrigin.MODEL)
        val rem = runBlocking { reg.dispatch(ToolNames.LIST_REMINDERS, "{}", CallOrigin.USER) }
        assertTrue(
            rem.data!!
                .json()
                .getJSONArray("reminders")
                .getJSONObject(0)
                .getBoolean("ai_written"),
        )
        val notes = runBlocking { reg.dispatch(ToolNames.LIST_NOTES, "{}", CallOrigin.USER) }
        assertTrue(
            notes.data!!
                .json()
                .getJSONArray("notes")
                .getJSONObject(0)
                .getBoolean("ai_written"),
        )
    }

    @Test fun writerToolsRefuseACallWithoutAnOrigin() =
        runBlocking {
            for (name in listOf(ToolNames.SET_REMINDER, ToolNames.CREATE_NOTE, ToolNames.EDIT_REMINDER)) {
                val t = g.graph.tools.single { it.name == name }
                assertFalse(name, t.invoke("""{"text":"x","body":"x","in_minutes":5}""").ok)
            }
            assertTrue("nothing saved", g.store.all().isEmpty() && g.notes.all().isEmpty())
        }

    @Test fun reminderJsonRoundTripsTheFlagAndOldJsonReadsFalse() {
        val r = Reminder("r1", "x", 1_000L, createdAtMillis = 0L, aiWritten = true)
        val stored = r.toStorageJson()
        assertTrue(stored.getBoolean("ai_written"))
        assertTrue(Reminder.fromStorageJson(stored).aiWritten)
        assertFalse("a user's reminder isn't marked in the file", r.copy(aiWritten = false).toStorageJson().has("ai_written"))
        val old = JSONObject("""{"id":"r0","text":"old","at_epoch_ms":5}""")
        assertFalse(Reminder.fromStorageJson(old).aiWritten)
    }

    @Test fun noteJsonRoundTripsTheFlagAndOldJsonReadsFalse() {
        val n = Note("n1", null, "milk", 0L, aiWritten = true)
        assertTrue(Note.fromJson(n.toJson()).aiWritten)
        assertFalse(Note.fromJson(n.copy(aiWritten = false).toJson()).aiWritten)
        assertFalse(Note.fromJson(JSONObject("""{"id":"n0","title":null,"body":"old"}""")).aiWritten)
    }

    @Test fun aUserEditInTheAppClearsItAModelEditSetsIt() {
        val r = setReminder(CallOrigin.MODEL)
        assertTrue(call(ToolNames.EDIT_REMINDER, """{"id":"${r.id}","text":"call dad"}""", CallOrigin.USER).ok)
        assertFalse(g.store.get(r.id)!!.aiWritten)
        assertTrue(call(ToolNames.EDIT_REMINDER, """{"id":"${r.id}","text":"call mom"}""", CallOrigin.MODEL).ok)
        assertTrue(g.store.get(r.id)!!.aiWritten)
    }

    @Test fun snoozeAndTheNextOccurrenceKeepIt() {
        val daily = setReminder(CallOrigin.MODEL, """{"text":"pills","at":"2026-10-30T08:00","repeat":{"freq":"daily"}}""")
        g.engine.skipNext(daily.id)
        val next = g.store.get(daily.id)!!
        assertTrue(next.triggerAtMillis > daily.triggerAtMillis)
        assertTrue("next occurrence keeps it", next.aiWritten)
        assertTrue(ReminderActions.handle(AndroidReminderNotifier.ACTION_SNOOZE, daily.id, "pills", g.engine))
        assertTrue("snoozed series keeps it", g.store.get(daily.id)!!.aiWritten)

        // A shown one-time reminder is already gone; Snooze re-creates it from the notification's extras.
        assertTrue(ReminderActions.handle(AndroidReminderNotifier.ACTION_SNOOZE, "gone1", "stretch", g.engine, aiWritten = true))
        assertTrue(g.store.get("gone1")!!.aiWritten)
        assertTrue(ReminderActions.handle(AndroidReminderNotifier.ACTION_SNOOZE, "gone2", "stretch", g.engine, aiWritten = false))
        assertFalse(g.store.get("gone2")!!.aiWritten)
    }
}
