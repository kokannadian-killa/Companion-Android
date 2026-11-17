package com.kokannadian.companion.app.lists

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy
import com.kokannadian.companion.app.permissions.PermissionCopy
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import java.time.LocalDateTime

/**
 * EU-AI-OUTPUT-MARKING-SPEC E1 in the Reminders & Notes list: "Written by <active companion>" under a reminder or note
 * only when the model wrote it, and a screen reader hears "Written by <name>, your AI companion".
 * The screen is tall so the LazyColumn composes the notes under the reminders (the default screen stops after them).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h2400dp")
class RemindersNotesAiLabelUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private var activity: ActivityController<ComponentActivity>? = null

    @After fun close() {
        activity?.pause()?.stop()?.destroy()
    }

    private fun show(
        ui: RemindersNotesUi,
        companionName: String,
    ) {
        val c = Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity = it }
        c.get().setContent {
            CompanionTheme {
                Surface {
                    RemindersNotesScreen(
                        ui = ui,
                        onRefresh = {},
                        onCancelReminder = {},
                        onDeleteNote = {},
                        onAllow = {},
                        onNotNow = {},
                        onDismissCard = {},
                        onClose = {},
                        companionName = companionName,
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private val mixed =
        RemindersNotesUi(
            loading = false,
            reminders =
                listOf(
                    ReminderRow(
                        "r1",
                        "call mom",
                        1_000L,
                        RemindersScreenCopy.When(RemindersScreenCopy.Day.TODAY, LocalDateTime.of(2026, 11, 2, 18, 0)),
                        aiWritten = true,
                    ),
                    ReminderRow(
                        "r2",
                        "water plants",
                        2_000L,
                        RemindersScreenCopy.When(RemindersScreenCopy.Day.TODAY, LocalDateTime.of(2026, 11, 2, 19, 0)),
                        aiWritten = false,
                    ),
                ),
            notes =
                listOf(
                    NoteRow("n1", "groceries", "milk, eggs", aiWritten = true),
                    NoteRow("n2", "my own note", "", aiWritten = false),
                ),
        )

    @Test fun labelOnlyOnModelWrittenItemsWithTheScreenReaderText() {
        show(mixed, "Maya")
        val labels = compose.onAllNodesWithTag(ListsTags.AI_WRITTEN, useUnmergedTree = true)
        labels.assertCountEquals(2)
        for (i in 0..1) {
            labels[i].assertContentDescriptionEquals("Written by Maya, your AI companion")
            labels[i].assertTextEquals("Written by Maya (AI)")
        }
        compose.onNodeWithText("call mom").assertExists()
        compose.onNodeWithText("water plants").assertExists()
    }

    @Test fun noLabelWhenNothingIsAiWritten() {
        show(
            mixed.copy(
                reminders = mixed.reminders.map { it.copy(aiWritten = false) },
                notes = mixed.notes.map { it.copy(aiWritten = false) },
            ),
            "Maya",
        )
        compose.onAllNodesWithTag(ListsTags.AI_WRITTEN, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test fun theLabelNamesTheActiveCompanion() {
        show(mixed, "Juno")
        val labels = compose.onAllNodesWithTag(ListsTags.AI_WRITTEN, useUnmergedTree = true)
        labels.assertCountEquals(2)
        labels[0].assertTextEquals("Written by Juno (AI)")
        labels[0].assertContentDescriptionEquals("Written by Juno, your AI companion")
        compose.onAllNodesWithText("Written by Maya (AI)", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test fun aBlankNameFallsBackToYourAiCompanion() {
        show(mixed, "   ")
        val labels = compose.onAllNodesWithTag(ListsTags.AI_WRITTEN, useUnmergedTree = true)
        labels.assertCountEquals(2)
        labels[0].assertTextEquals("Written by your AI companion")
        labels[0].assertContentDescriptionEquals("Written by your AI companion")
    }

    @Test fun inexactChipMatchesPermissionCopy() {
        show(mixed.copy(exactAlarms = false), "Maya")
        compose
            .onAllNodesWithText("Inexact: " + PermissionCopy.INEXACT_DELAY)
            .assertCountEquals(2)
    }
}
