package com.kokannadian.companion.app.lists

import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy.Message
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.actions.reminders.ToolText
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/** The view model hands the tools' typed display text to the screen unchanged, next to their English text. */
@OptIn(ExperimentalCoroutinesApi::class)
class RemindersNotesViewModelDisplayTest {
    private val wall = Clock.fixed(Instant.parse("2026-10-29T20:00:00Z"), ZoneId.of("America/Edmonton"))
    private val rule = ToolText.Rule(Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY)), null)
    private val summary = ToolText.DeleteNoteSummary("groceries")
    private val deleted = ToolText.NoteDeleted("groceries")
    private val readFailed = ToolText.Line(ToolText.Fixed.READ_NOTES_FAILED)
    private var notesFail = false

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun tool(
        n: String,
        confirm: Boolean,
        summaryDisplay: ToolText? = null,
        run: () -> ToolResult,
    ) = object : CompanionTool {
        override val name = n
        override val description = n
        override val parametersJsonSchema = "{}"
        override val requiresConfirmation = confirm

        override fun approvalSummary(argsJson: String) = "delete your note \"groceries\""

        override fun approvalDisplay(argsJson: String) = summaryDisplay

        override suspend fun invoke(argsJson: String) = run()
    }

    private fun registry() =
        ToolRegistry(
            listOf(
                tool(ToolNames.LIST_REMINDERS, false) {
                    val rows =
                        JSONArray()
                            .put(
                                JSONObject()
                                    .put(
                                        "id",
                                        "r1",
                                    ).put("text", "a")
                                    .put("at_epoch_ms", 1L)
                                    .put("repeat_label", "every week on Mon"),
                            ).put(JSONObject().put("id", "r2").put("text", "b").put("at_epoch_ms", 2L))
                    ToolResult(
                        true,
                        "You have 2 reminders: …",
                        JSONObject().put("reminders", rows).toString(),
                        itemDisplay =
                            mapOf(
                                "r1" to rule,
                            ),
                    )
                },
                tool(ToolNames.LIST_NOTES, false) {
                    if (notesFail) {
                        ToolResult(false, "I couldn't read your notes.", """{"error":"internal"}""", display = readFailed)
                    } else {
                        ToolResult(true, "You have 0 notes.", """{"total":0,"notes":[],"offset":0}""")
                    }
                },
                tool(
                    ToolNames.DELETE_NOTE,
                    true,
                    summary,
                ) { ToolResult(true, "Deleted your note \"groceries\".", "{}", display = deleted) },
            ),
            clock = { 0L },
        )

    @Test fun displayTextReachesTheScreen() =
        runTest {
            val vm = RemindersNotesViewModel(registry(), exactAlarms = { true }, clock = wall, io = Dispatchers.Main)
            vm.refresh()
            val rows =
                vm.ui.value.reminders
                    .associateBy { it.id }
            assertEquals(rule, rows.getValue("r1").repeatDisplay)
            assertEquals("every week on Mon", rows.getValue("r1").repeatLabel)
            assertNull(rows.getValue("r2").repeatDisplay)

            vm.deleteNote("n1")
            val card = vm.ui.value.card!!
            assertEquals(summary, card.request.display)
            assertEquals("delete your note \"groceries\"", card.request.summary)

            vm.allow()
            assertEquals(Message.Tool("Deleted your note \"groceries\".", deleted), vm.ui.value.message)

            notesFail = true
            vm.refresh()
            assertEquals(Message.Tool("I couldn't read your notes.", readFailed), vm.ui.value.message)
        }
}
