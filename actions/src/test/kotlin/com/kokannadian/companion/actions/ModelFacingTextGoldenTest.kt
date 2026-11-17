package com.kokannadian.companion.actions

import com.kokannadian.companion.actions.notes.Note
import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.core.tools.ApprovalBinding
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/**
 * Golden snapshot of everything the model sees from the tools: every tool's name, description, parameter schema and
 * confirmation flags, plus the English `message`, `data` and approval `summary` of a fixed script of calls (list,
 * cancel, skip next, edit, delete note, list notes, the registry's needs-approval result). The golden file
 * (`golden/model-facing-tool-text.txt`) was recorded from main before the user-facing copy was localised
 * (feature/tool-copy-i18n): this test proves that work changed none of it, byte for byte.
 *
 * Re-record only on purpose (a deliberate model-facing change): run with `-Dgolden.update=true`.
 */
class ModelFacingTextGoldenTest {
    private fun ToolResult.line() =
        "ok=$ok\nmessage=$message\ndata=$data\nneedsPermission=$needsPermission\napprovalSummary=${approvalRequest?.summary}\n" +
            "approvalArgs=${approvalRequest?.argsJson}"

    private fun snapshot(): String {
        val saved = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            return runBlocking { build() }
        } finally {
            Locale.setDefault(saved)
        }
    }

    private suspend fun build(): String {
        val g = TestGraph()
        val out = StringBuilder()

        fun rec(
            title: String,
            body: String,
        ) {
            out
                .append("### ")
                .append(title)
                .append('\n')
                .append(body)
                .append("\n\n")
        }
        for (t in g.graph.tools.sortedBy { it.name }) {
            rec(
                "tool ${t.name}",
                "description=${t.description}\nschema=${t.parametersJsonSchema}\nrequiresConfirmation=${t.requiresConfirmation}\n" +
                    "allowsAutoApprove=${t.allowsAutoApprove}",
            )
        }
        val tools = g.graph.tools.associateBy { it.name }

        fun tool(n: String) = tools.getValue(n)

        suspend fun call(
            n: String,
            args: String,
        ) {
            val t = tool(n)
            rec("summary $n $args", t.approvalSummary(args))
            val bind =
                when (val b = t.bindForApproval(args)) {
                    is ApprovalBinding.Bind -> "bind ${b.argsJson}"
                    is ApprovalBinding.Reject -> "reject\n" + b.result.line()
                }
            rec("bind $n $args", bind)
            rec("invoke $n $args", t.invoke(args, CallOrigin.USER).line())
        }
        val now = TEST_NOW

        fun at(minutes: Long) = now.plusSeconds(minutes * 60).toEpochMilli()
        val anchorDaily = java.time.LocalDateTime.of(2026, 10, 30, 8, 0)
        g.engine.add(Reminder("r1", "call mom", at(240), Repeat.NONE, now.toEpochMilli()))
        g.engine.add(
            Reminder(
                "r2",
                "water plants",
                at(18 * 60),
                Repeat(freq = Freq.WEEKLY, days = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), interval = 2),
                now.toEpochMilli(),
                zoneId = TEST_ZONE.id,
                anchor = anchorDaily,
            ),
        )
        g.engine.add(
            Reminder(
                "r3",
                "pay rent",
                at(3 * 24 * 60),
                Repeat(freq = Freq.MONTHLY, until = LocalDate.of(2027, 6, 1), count = 5),
                now.toEpochMilli(),
                zoneId = TEST_ZONE.id,
                anchor = java.time.LocalDateTime.of(2026, 11, 1, 9, 0),
            ),
        )
        g.engine.add(Reminder("r4", "call mom's doctor", at(300), Repeat(freq = Freq.DAILY), now.toEpochMilli(), zoneId = TEST_ZONE.id))
        g.notes.add(Note("n1", "groceries", "milk, eggs", now.toEpochMilli()))
        g.notes.add(Note("n2", null, "call the plumber\nabout the sink", now.toEpochMilli()))
        g.notes.add(Note("n3", "groceries for the party", "chips", now.toEpochMilli()))

        rec("invoke list_reminders", tool(ToolNames.LIST_REMINDERS).invoke("{}", CallOrigin.USER).line())
        rec("invoke list_notes", tool(ToolNames.LIST_NOTES).invoke("{}", CallOrigin.USER).line())
        val reg = ToolRegistry(g.graph.tools, clock = { 0L }, newId = { "req-1" })
        rec("registry gate delete_note n1", reg.dispatch(ToolNames.DELETE_NOTE, """{"id":"n1"}""", CallOrigin.USER).line())
        rec("registry gate cancel_reminder bad", reg.dispatch(ToolNames.CANCEL_REMINDER, """{"id":"nope"}""", CallOrigin.USER).line())

        call(ToolNames.CANCEL_REMINDER, """{"id":"nope"}""")
        call(ToolNames.CANCEL_REMINDER, """{"text":"call mom"}""")
        call(ToolNames.CANCEL_REMINDER, """{"text":"mom"}""")
        call(ToolNames.CANCEL_REMINDER, """{"text":"zzz"}""")
        call(ToolNames.CANCEL_REMINDER, """{}""")
        call(ToolNames.CANCEL_REMINDER, """{"id":"r2","scope":"sometimes"}""")
        call(ToolNames.EDIT_REMINDER, """{"id":"nope","text":"x"}""")
        call(ToolNames.EDIT_REMINDER, """{"id":"r1"}""")
        call(ToolNames.EDIT_REMINDER, """{"id":"r1","text":"call mom"}""")
        call(ToolNames.EDIT_REMINDER, """{"id":"r1","at":"2020-01-01T08:00"}""")
        call(ToolNames.EDIT_REMINDER, """{"id":"r1","at":"2030-01-01T08:00"}""")
        call(ToolNames.EDIT_REMINDER, """{"id":"r1","at":"soon"}""")
        call(ToolNames.EDIT_REMINDER, """{"id":"r2","repeat":{"freq":"weekly","interval":3,"days":["MON"]}}""")
        call(ToolNames.EDIT_REMINDER, """{"id":"r1","text":"call mom back","at":"2026-10-30T09:15","repeat":"daily"}""")
        call(ToolNames.CANCEL_REMINDER, """{"id":"r2","scope":"next"}""")
        call(ToolNames.CANCEL_REMINDER, """{"id":"r3"}""")
        call(ToolNames.CANCEL_REMINDER, """{"id":"r1"}""")
        call(ToolNames.DELETE_NOTE, """{"id":"nope"}""")
        call(ToolNames.DELETE_NOTE, """{"text":"groc"}""")
        call(ToolNames.DELETE_NOTE, """{"text":"groceries"}""")
        call(ToolNames.DELETE_NOTE, """{"text":"plumber"}""")
        call(ToolNames.DELETE_NOTE, """{}""")
        rec("invoke list_reminders after", tool(ToolNames.LIST_REMINDERS).invoke("{}", CallOrigin.USER).line())
        rec("invoke list_notes after", tool(ToolNames.LIST_NOTES).invoke("""{"limit":1,"offset":1}""", CallOrigin.USER).line())
        rec("invoke list_notes bad", tool(ToolNames.LIST_NOTES).invoke("""{"limit":0}""", CallOrigin.USER).line())
        return out.toString()
    }

    @Test fun modelFacingTextIsUnchanged() {
        val got = snapshot()
        if (System.getProperty("golden.update") == "true" || System.getenv("GOLDEN_UPDATE") == "true") {
            val f = File("src/test/resources/golden/model-facing-tool-text.txt")
            f.parentFile.mkdirs()
            f.writeText(got)
            return
        }
        val want =
            requireNotNull(javaClass.classLoader!!.getResource("golden/model-facing-tool-text.txt")) { "golden file missing" }
                .readText()
        assertEquals("model-facing tool text changed (see the class doc)", want, got)
    }
}
