package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.notes.Note
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.actions.tools.AddCalendarEventTool
import com.kokannadian.companion.actions.tools.CancelReminderTool
import com.kokannadian.companion.actions.tools.CreateNoteTool
import com.kokannadian.companion.actions.tools.ListNotesTool
import com.kokannadian.companion.actions.tools.ListRemindersTool
import com.kokannadian.companion.actions.tools.OpenAppTool
import com.kokannadian.companion.actions.tools.SetAlarmTool
import com.kokannadian.companion.actions.tools.StartTimerTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** list_notes, list_reminders, cancel_reminder, plus every tool's approval-card summary. */
class ListCancelAndSummaryTest {
    private val g = TestGraph()

    private fun tool(name: String) = g.graph.tools.single { it.name == name }

    private fun addReminder(
        id: String,
        text: String,
        minutesFromNow: Long,
        repeat: Repeat = Repeat.NONE,
    ): Reminder {
        val r = Reminder(id, text, TEST_NOW.plusSeconds(minutesFromNow * 60).toEpochMilli(), repeat, TEST_NOW.toEpochMilli())
        g.engine.add(r)
        return r
    }

    private fun error(r: com.kokannadian.companion.core.tools.ToolResult) = r.data!!.json().optString("error")

    // ---- approval summaries ----

    @Test fun summariesNameWhatWillHappen() {
        // QA #168 F5: pin the phone's locale so these strings never depend on the host's; put it back after.
        val saved = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            summariesNameWhatWillHappenInEnUs()
        } finally {
            Locale.setDefault(saved)
        }
    }

    private fun summariesNameWhatWillHappenInEnUs() {
        assertEquals(
            "set a reminder \"call mom\" for 6:00 PM today",
            tool(ToolNames.SET_REMINDER).approvalSummary("""{"text":"call mom","at":"2026-10-29T18:00"}"""),
        )
        assertEquals(
            "set a reminder \"stretch\" in 2 minutes",
            tool(ToolNames.SET_REMINDER).approvalSummary("""{"text":"stretch","in_minutes":2}"""),
        )
        assertEquals(
            "set a reminder \"water plants\" for 8:00 AM tomorrow, every day",
            tool(ToolNames.SET_REMINDER).approvalSummary("""{"text":"water plants","at":"2026-10-30T08:00","repeat":"daily"}"""),
        )
        assertEquals("set an alarm for 6:45 AM", SetAlarmTool(g.launcher).approvalSummary("""{"hour":6,"minute":45}"""))
        assertEquals(
            "set an alarm for 5:30 PM (\"gym\")",
            SetAlarmTool(g.launcher).approvalSummary("""{"hour":17,"minute":30,"label":"gym"}"""),
        )
        assertEquals("set an alarm for 12:00 AM", SetAlarmTool(g.launcher).approvalSummary("""{"hour":0,"minute":0}"""))
        assertEquals("start a 10-minute timer", StartTimerTool(g.launcher).approvalSummary("""{"seconds":600}"""))
        assertEquals(
            "open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow",
            AddCalendarEventTool(g.launcher, g.clock).approvalSummary("""{"title":"Dentist","start":"2026-10-30T15:00"}"""),
        )
        assertEquals("save a note: \"buy oat milk\"", CreateNoteTool(g.notes, g.clock).approvalSummary("""{"body":"buy oat milk"}"""))
        assertEquals(
            "save a note \"Gift ideas\"",
            CreateNoteTool(g.notes, g.clock).approvalSummary("""{"title":"Gift ideas","body":"scarf"}"""),
        )
        assertEquals("open \"Spotify\"", OpenAppTool(g.catalog, g.launcher).approvalSummary("""{"app_name":"Spotify"}"""))
    }

    @Test fun summariesNeverThrowOnBadArgs() {
        for (t in g.graph.tools) {
            for (bad in listOf("not json", "{}", """{"hour":99}""", """{"text":5}""")) {
                assertTrue("${t.name} / $bad", t.approvalSummary(bad).isNotBlank())
            }
        }
    }

    @Test fun longTextIsShortenedOnTheCard() {
        val s = tool(ToolNames.CREATE_NOTE).approvalSummary("""{"body":"${"x".repeat(300)}"}""")
        assertTrue(s, s.length < 80)
        assertTrue(s, s.endsWith("…\""))
    }

    // ---- list_notes ----

    @Test fun listNotesIsReadOnlyNewestFirstAndFilters() =
        runBlocking {
            val t = ListNotesTool(g.notes)
            assertFalse(t.requiresConfirmation)
            assertEquals("You don't have any notes yet.", t.invoke("{}").message)
            g.notes.add(Note("1", null, "buy oat milk", 1))
            g.notes.add(Note("2", "Gift ideas", "scarf, book", 3))
            g.notes.add(Note("3", null, "call the plumber", 2))
            val all = t.invoke("{}")
            assertTrue(all.ok)
            val ids =
                all.data!!
                    .json()
                    .getJSONArray("notes")
                    .let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("id") } }
            assertEquals(listOf("2", "3", "1"), ids)
            assertEquals(3, all.data!!.json().getInt("total"))
            val milk = t.invoke("""{"query":"MILK"}""")
            assertEquals(
                1,
                milk.data!!
                    .json()
                    .getJSONArray("notes")
                    .length(),
            )
            assertTrue(milk.message, milk.message.contains("buy oat milk"))
            val one = t.invoke("""{"limit":1}""")
            assertTrue(one.message, one.message.contains("and 2 more"))
            assertEquals("invalid_args", error(t.invoke("""{"limit":0}""")))
            assertEquals(3, g.notes.notes.size) // nothing changed
        }

    @Test fun listNotesOffsetPagesNewestFirstWithoutOverlap() =
        runBlocking {
            val t = ListNotesTool(g.notes)
            (1..5).forEach { g.notes.add(Note("$it", null, "note $it", it.toLong())) }

            fun ids(r: com.kokannadian.companion.core.tools.ToolResult) =
                r.data!!
                    .json()
                    .getJSONArray("notes")
                    .let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("id") } }
            val first = t.invoke("""{"limit":2}""")
            val second = t.invoke("""{"limit":2,"offset":2}""")
            val last = t.invoke("""{"limit":2,"offset":4}""")
            assertEquals(listOf("5", "4"), ids(first))
            assertEquals(listOf("3", "2"), ids(second))
            assertEquals(listOf("1"), ids(last))
            assertEquals(5, second.data!!.json().getInt("total"))
            assertEquals(2, second.data!!.json().getInt("offset"))
            assertTrue(second.message, second.message.endsWith("; and 1 more."))
            assertTrue(last.message, last.message.endsWith("."))
            assertFalse(last.message, last.message.contains("more"))
            val past = t.invoke("""{"limit":2,"offset":9}""")
            assertTrue(ids(past).isEmpty())
            assertEquals("You have 5 notes; there are none past the first 9.", past.message)
            assertEquals("invalid_args", error(t.invoke("""{"offset":-1}""")))
            assertEquals(5, g.notes.notes.size) // nothing changed
        }

    @Test fun listNotesRunsWithoutApprovalThroughTheRegistry() =
        runBlocking {
            val r = ToolRegistry(g.graph.tools).dispatch(ToolNames.LIST_NOTES, "{}")
            assertTrue(r.message, r.ok)
            assertNull(r.approvalRequest)
        }

    // ---- list_reminders ----

    @Test fun listRemindersIsReadOnlyAndSoonestFirst() =
        runBlocking {
            val t = ListRemindersTool(g.engine)
            assertFalse(t.requiresConfirmation)
            assertEquals("You don't have any reminders set.", t.invoke("{}").message)
            addReminder("b", "pay rent", 24 * 60)
            addReminder("a", "call mom", 240)
            val r = ToolRegistry(g.graph.tools).dispatch(ToolNames.LIST_REMINDERS, "{}")
            assertTrue(r.ok)
            assertNull(r.approvalRequest)
            val arr = r.data!!.json().getJSONArray("reminders")
            assertEquals("a", arr.getJSONObject(0).getString("id"))
            assertEquals("b", arr.getJSONObject(1).getString("id"))
            assertEquals("You have 2 reminders: \"call mom\" at 6:00 PM today; \"pay rent\" at 2:00 PM tomorrow.", r.message)
            assertEquals(2, g.scheduler.scheduled.size)
        }

    // ---- cancel_reminder ----

    @Test fun cancelReminderNeedsAllowAndNamesTheReminder() =
        runBlocking {
            addReminder("r1", "call mom", 240)
            val reg = ToolRegistry(g.graph.tools)
            assertTrue(tool(ToolNames.CANCEL_REMINDER).requiresConfirmation)
            assertFalse(reg.canAutoApprove(ToolNames.CANCEL_REMINDER))
            val ask = reg.dispatch(ToolNames.CANCEL_REMINDER, """{"text":"mom"}""")
            assertFalse(ask.ok)
            assertEquals("cancel your reminder \"call mom\" at 6:00 PM today", ask.approvalRequest!!.summary)
            assertNotNull("not cancelled before Allow", g.store.get("r1"))
            assertTrue(g.scheduler.scheduled.containsKey("r1"))

            val done = reg.dispatch(ToolNames.CANCEL_REMINDER, """{"text":"mom"}""", reg.approve(ask.approvalRequest!!.id))
            assertTrue(done.message, done.ok)
            assertTrue(done.data!!.json().getBoolean("cancelled"))
            assertNull(g.store.get("r1"))
            assertFalse("alarm cancelled", g.scheduler.scheduled.containsKey("r1"))
        }

    @Test fun cancelById() =
        runBlocking {
            addReminder("r1", "call mom", 240)
            addReminder("r2", "call mom", 300)
            val t = CancelReminderTool(g.engine)
            val r = t.invoke("""{"id":"r2"}""")
            assertTrue(r.ok)
            assertEquals(listOf("r1"), g.store.all().map { it.id })
            assertEquals("not_found", error(t.invoke("""{"id":"r2"}""")))
        }

    @Test fun cancelByTimeAndText() =
        runBlocking {
            addReminder("r1", "call mom", 240) // 18:00
            addReminder("r2", "call mom", 300) // 19:00
            val t = CancelReminderTool(g.engine)
            assertEquals("ambiguous", error(t.invoke("""{"text":"call mom"}""")))
            assertEquals(2, g.store.all().size)
            val r = t.invoke("""{"text":"call mom","at":"2026-10-29T19:00"}""")
            assertTrue(r.message, r.ok)
            assertEquals(listOf("r1"), g.store.all().map { it.id })
            assertTrue(t.invoke("""{"at":"2026-10-29T18:00"}""").ok)
            assertTrue(g.store.all().isEmpty())
            assertTrue(g.scheduler.scheduled.isEmpty())
        }

    @Test fun cancelPrefersExactTextOverSubstring() =
        runBlocking {
            addReminder("r1", "call mom", 240)
            addReminder("r2", "call mom's doctor", 300)
            val r = CancelReminderTool(g.engine).invoke("""{"text":"Call Mom"}""")
            assertTrue(r.ok)
            assertEquals(listOf("r2"), g.store.all().map { it.id })
        }

    @Test fun cancelBadArgsChangeNothing() =
        runBlocking {
            addReminder("r1", "call mom", 240)
            val t = CancelReminderTool(g.engine)
            assertEquals("invalid_args", error(t.invoke("{}")))
            assertEquals("invalid_args", error(t.invoke("""{"at":"someday"}""")))
            assertEquals("invalid_args", error(t.invoke("not json")))
            assertEquals("not_found", error(t.invoke("""{"text":"dentist"}""")))
            assertEquals(1, g.store.all().size)
            assertEquals("cancel a reminder", t.approvalSummary("{}"))
            assertEquals("cancel your reminder \"dentist\"", t.approvalSummary("""{"text":"dentist"}"""))
        }

    // ---- cancel_reminder: resolved before the card, bound to the id ----

    @Test fun cancelCardIsBoundToTheResolvedId() =
        runBlocking {
            addReminder("r1", "call mom", 240)
            val reg = ToolRegistry(g.graph.tools)
            val req = reg.dispatch(ToolNames.CANCEL_REMINDER, """{"text":"mom"}""").approvalRequest!!
            assertEquals("r1", req.argsJson.json().getString("id"))
            assertEquals("cancel your reminder \"call mom\" at 6:00 PM today", req.summary)
            // A second "call mom" added after the card appeared must not make Allow cancel the wrong one (or none).
            addReminder("r2", "call mom", 300)
            val done = reg.dispatch(ToolNames.CANCEL_REMINDER, """{"text":"mom"}""", reg.approve(req.id))
            assertTrue(done.message, done.ok)
            assertEquals(listOf("r2"), g.store.all().map { it.id })
        }

    @Test fun cancelFailsCleanlyIfTheBoundReminderIsGone() =
        runBlocking {
            addReminder("r1", "call mom", 240)
            val reg = ToolRegistry(g.graph.tools)
            val req = reg.dispatch(ToolNames.CANCEL_REMINDER, """{"text":"mom"}""").approvalRequest!!
            g.engine.cancel("r1") // went off / removed while the card was up
            addReminder("r3", "call mom later", 360) // a different match now exists; it must not be touched
            val done = reg.dispatch(ToolNames.CANCEL_REMINDER, """{"text":"mom"}""", reg.approve(req.id))
            assertFalse(done.ok)
            assertEquals("not_found", error(done))
            assertEquals(listOf("r3"), g.store.all().map { it.id })
        }

    @Test fun cancelWithNoOrSeveralMatchesAnswersWithoutACard() =
        runBlocking {
            addReminder("r1", "call mom", 240)
            addReminder("r2", "call mom", 300)
            val reg = ToolRegistry(g.graph.tools)
            val none = reg.dispatch(ToolNames.CANCEL_REMINDER, """{"text":"dentist"}""")
            assertNull(none.approvalRequest)
            assertEquals("not_found", error(none))
            val many = reg.dispatch(ToolNames.CANCEL_REMINDER, """{"text":"call mom"}""")
            assertNull(many.approvalRequest)
            assertEquals("ambiguous", error(many))
            val bad = reg.dispatch(ToolNames.CANCEL_REMINDER, "{}")
            assertNull(bad.approvalRequest)
            assertEquals("invalid_args", error(bad))
            assertEquals(2, g.store.all().size)
        }

    /** ACTION_INSERT only opens the calendar app pre-filled; the card (and the expiry line built from it) never says "add". */
    @Test fun calendarCardSaysOpenFilledInNeverAdd() {
        val tool = AddCalendarEventTool(g.launcher, g.clock)
        val good = tool.approvalSummary("""{"title":"Dentist","start":"2026-10-30T15:00"}""")
        val bad = tool.approvalSummary("""{"title":""}""")
        // F4: the same words as Maya's prompt for args it can't read (CalendarText.summary(null, null, null)).
        assertEquals("open your calendar with a new event filled in", bad)
        listOf(good, bad).forEach {
            assertTrue(it, it.startsWith("open your calendar with "))
            assertTrue(it, "filled in" in it)
            assertFalse(it, Regex("""\badd(ed)?\b""", RegexOption.IGNORE_CASE).containsMatchIn(it))
        }
    }
}
