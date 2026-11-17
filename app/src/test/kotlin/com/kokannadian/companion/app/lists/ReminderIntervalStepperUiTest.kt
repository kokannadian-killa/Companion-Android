package com.kokannadian.companion.app.lists

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.Reminder
import com.kokannadian.companion.actions.reminders.ReminderEngine
import com.kokannadian.companion.actions.reminders.ReminderNotifier
import com.kokannadian.companion.actions.reminders.ReminderScheduler
import com.kokannadian.companion.actions.reminders.ReminderStore
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.actions.tools.EditReminderTool
import com.kokannadian.companion.actions.tools.ListRemindersTool
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.Dispatchers
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The edit dialog's interval stepper (its real fields and buttons laid out in place: under Robolectric an
 * OutlinedTextField inside an AlertDialog window never goes idle): what TalkBack hears ("Repeat every 2 weeks", "Fewer / More weeks between
 * reminders" buttons, no "−" / "+" glyphs), 48 dp targets, limits, typing, frequency changes; and the whole edit →
 * approval card (old → new) → Allow flow against the real reminder engine and edit_reminder / list_reminders tools.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h2400dp")
class ReminderIntervalStepperUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private var activity: ActivityController<ComponentActivity>? = null

    @After fun close() {
        activity?.pause()?.stop()?.destroy()
    }

    private fun stateIs(s: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, s)

    private fun valueIs(s: String) = SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(s))

    private val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    private fun field() = compose.onNodeWithTag(ListsTags.INTERVAL_FIELD)

    private fun minus() = compose.onNodeWithTag(ListsTags.INTERVAL_MINUS)

    private fun plus() = compose.onNodeWithTag(ListsTags.INTERVAL_PLUS)

    private fun save() = compose.onNodeWithText("Save")

    /** Choose a frequency row through its selectable OnClick (what TalkBack's double-tap does), not a positioned tap. */
    private fun pick(label: String) {
        compose.onNodeWithText(label).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    /** What the dialog's Save handed over (the real Save button, so its enabled state is the dialog's). */
    private val saved = mutableListOf<ReminderEditValues>()

    /** The edit dialog's real fields and buttons, laid out in place (see [EditReminderDialog] `asDialog`). */
    private fun showStatic(row: ReminderRow) {
        val c = Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity = it }
        c.get().setContent {
            CompanionTheme {
                Surface {
                    EditReminderDialog(row, "2026-11-02 08:00", onSave = { saved += it }, onDismiss = {}, asDialog = false)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun row(
        freq: String,
        interval: Int,
    ) = ReminderRow(
        "r1",
        "water plants",
        1_000L,
        RemindersScreenCopy.When(RemindersScreenCopy.Day.OTHER, LocalDateTime.of(2026, 11, 2, 8, 0)),
        repeatLabel = "every $interval weeks on Mon",
        freq = freq,
        days = if (freq == "weekly") setOf("MON") else emptySet(),
        interval = interval,
    )

    @Test fun stepperSemanticsForTalkBack() {
        showStatic(row("weekly", 2))
        field().assert(valueIs("2")).assert(stateIs("Repeat every 2 weeks"))
        field().assertTextContains("Every").assertTextContains("weeks")
        minus().assertContentDescriptionEquals("Fewer weeks between reminders").assert(isButton).assertIsEnabled()
        plus().assertContentDescriptionEquals("More weeks between reminders").assert(isButton).assertIsEnabled()
        for (b in listOf(minus(), plus())) b.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        // The glyphs are decoration: TalkBack reads the button names, never "minus" / "plus sign".
        compose.onNodeWithText("−", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("+", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("kept unless you pick another option", substring = true).assertDoesNotExist()

        plus().performClick()
        field().assert(valueIs("3")).assert(stateIs("Repeat every 3 weeks"))
        minus().performClick()
        minus().performClick()
        field().assert(valueIs("1")).assert(stateIs("Repeat every week")).assertTextContains("week")
        minus().assertIsNotEnabled()
        plus().assertIsEnabled()
        plus().performClick()
        save().performClick()
        assertEquals("2", saved.single().interval)
        assertEquals("weekly", saved.single().freq)
    }

    @Test fun limitsTypingAndSaveValidation() {
        showStatic(row("weekly", 52))
        plus().assertIsNotEnabled()
        minus().assertIsEnabled()
        field().performTextReplacement("0")
        field().assert(stateIs("Use a whole number from 1 to 52."))
        save().assertIsNotEnabled()
        compose.onNodeWithText("Use a whole number from 1 to 52.").assertExists()
        field().performTextReplacement("5x3")
        field().assert(valueIs("53")).assert(stateIs("Use a whole number from 1 to 52."))
        save().assertIsNotEnabled()
        minus().performClick() // steps back into range
        field().assert(valueIs("51"))
        save().assertIsEnabled()
        field().performTextReplacement("")
        save().assertIsNotEnabled()
        plus().performClick() // empty steps from 1
        field().assert(valueIs("2"))
        save().assertIsEnabled()
        save().performClick()
        assertEquals("2", saved.single().interval)
    }

    @Test fun changingFrequencyClampsAndWeekdaysHidesIt() {
        showStatic(row("weekly", 30))
        pick("Every month")
        field().assert(valueIs("12")).assert(stateIs("Repeat every 12 months"))
        plus().assertIsNotEnabled()
        pick("Every day")
        field().assert(valueIs("12")).assert(stateIs("Repeat every 12 days"))
        pick("Every weekday")
        field().assertDoesNotExist()
        minus().assertDoesNotExist()
        plus().assertDoesNotExist()
        save().assertIsEnabled()
        pick("Doesn't repeat")
        field().assertDoesNotExist()
        pick("Every week")
        field().assert(valueIs("12")).assert(stateIs("Repeat every 12 weeks"))
        pick("Every weekday")
        save().performClick()
        assertEquals("weekdays send no interval", "", saved.single().interval)
    }

    // --- edit → card (old → new) → Allow, with the real engine and tools ---

    private val zone = ZoneId.of("America/Edmonton")
    private val wall = Clock.fixed(Instant.parse("2026-10-29T20:00:00Z"), zone) // Thu 2:00 PM local

    private class MemStore : ReminderStore {
        val map = linkedMapOf<String, Reminder>()

        override fun all() = map.values.toList()

        override fun get(id: String) = map[id]

        override fun upsert(reminder: Reminder) {
            map[reminder.id] = reminder
        }

        override fun remove(id: String) = map.remove(id) != null
    }

    private object NoAlarms : ReminderScheduler {
        override fun schedule(
            reminder: Reminder,
            atMillis: Long,
        ) = true

        override fun cancel(id: String) {}
    }

    private object NoNotifications : ReminderNotifier {
        override fun show(
            reminder: Reminder,
            missed: Boolean,
        ) = true
    }

    private object NoNotes : CompanionTool {
        override val name = ToolNames.LIST_NOTES
        override val description = "list"
        override val parametersJsonSchema = "{}"
        override val requiresConfirmation = false

        override suspend fun invoke(argsJson: String) =
            ToolResult.success(
                "ok",
                JSONObject()
                    .put("notes", JSONArray())
                    .put("total", 0)
                    .put("offset", 0)
                    .toString(),
            )
    }

    @Test fun editIntervalShowsOldToNewOnTheCardAndAllowChangesIt() {
        val store = MemStore()
        val first = LocalDateTime.of(2026, 11, 2, 8, 0) // Mon
        store.upsert(
            Reminder(
                id = "r1",
                text = "water plants",
                triggerAtMillis = first.atZone(zone).toInstant().toEpochMilli(),
                repeat = Repeat(freq = Freq.WEEKLY, days = setOf(DayOfWeek.MONDAY), interval = 2),
                createdAtMillis = wall.millis(),
                zoneId = zone.id,
                anchor = first,
            ),
        )
        val engine = ReminderEngine(store, NoAlarms, NoNotifications, wall)
        val reg =
            ToolRegistry(
                listOf(ListRemindersTool(engine, Dispatchers.Unconfined), EditReminderTool(engine, Dispatchers.Unconfined), NoNotes),
            )
        val vm = RemindersNotesViewModel(reg, exactAlarms = { true }, clock = wall, io = Dispatchers.Unconfined)
        val c = Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity = it }
        c.get().setContent {
            val ui by vm.ui.collectAsState()
            CompanionTheme {
                Surface {
                    Column {
                        // The list's edit dialog, in place (see EditReminderDialog asDialog), wired like the screen wires it.
                        ui.reminders.firstOrNull()?.let { row ->
                            EditReminderDialog(
                                row,
                                vm.editTimeText(row),
                                onSave = { vm.editReminder(row, it) },
                                onDismiss = {},
                                asDialog = false,
                            )
                        }
                        RemindersNotesScreen(
                            ui = ui,
                            onRefresh = vm::refresh,
                            onCancelReminder = vm::cancelReminder,
                            onDeleteNote = vm::deleteNote,
                            onEditReminder = vm::editReminder,
                            editTimeText = vm::editTimeText,
                            onAllow = vm::allow,
                            onNotNow = vm::notNow,
                            onDismissCard = vm::dismissCard,
                            onClose = {},
                        )
                    }
                }
            }
        }
        vm.refresh()
        compose.waitForIdle()
        compose.onNodeWithText("Repeats every 2 weeks on Mon").assertExists()

        compose.onNodeWithContentDescription("Edit reminder water plants").assertExists()
        field().assert(stateIs("Repeat every 2 weeks"))
        plus().performClick()
        field().assert(stateIs("Repeat every 3 weeks"))
        save().performClick()
        compose.waitForIdle()

        // The card's one line reads old → new: "Quick check: change your reminder … every 2 weeks on Mon → … every 3 weeks on Mon?"
        val cardText =
            compose
                .onNode(hasAnyAncestor(hasTestTag(ListsTags.CARD)) and hasText("Quick check: change your reminder", substring = true))
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .joinToString { it.text }
        val arrow = cardText.indexOf(" → ")
        assertTrue(cardText, arrow > 0)
        assertTrue(cardText, cardText.substring(0, arrow).contains("every 2 weeks on Mon"))
        assertTrue(cardText, cardText.substring(arrow).contains("every 3 weeks on Mon"))
        assertEquals("nothing changes before Allow", 2, store.get("r1")!!.repeat.interval)

        compose.onNodeWithText("Allow").performClick()
        compose.waitForIdle()
        assertEquals(3, store.get("r1")!!.repeat.interval)
        assertEquals(setOf(DayOfWeek.MONDAY), store.get("r1")!!.repeat.days)
        compose.onNodeWithText("Repeats every 3 weeks on Mon").assertExists()
    }
}
