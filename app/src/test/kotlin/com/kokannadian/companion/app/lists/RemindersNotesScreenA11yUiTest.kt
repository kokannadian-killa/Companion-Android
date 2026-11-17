package com.kokannadian.companion.app.lists

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.actions.reminders.Freq
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy.Day
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy.Message
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy.Msg
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy.When
import com.kokannadian.companion.actions.reminders.Repeat
import com.kokannadian.companion.actions.reminders.ToolText
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.core.text.InexactReminderCopy
import com.kokannadian.companion.core.tools.ApprovalRequest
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
import java.time.DayOfWeek
import java.time.LocalDateTime

/**
 * The Reminders & Notes screen (not the edit dialog: [ReminderEditDialogA11yUiTest]) in English, fr-CA and fr-FR:
 * the copy each control shows, and what TalkBack gets: headings, button roles, names that start with the visible word,
 * 48 dp button heights, badges that are text and not buttons, and the card / message line as polite live regions.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h2400dp")
class RemindersNotesScreenA11yUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private var activity: ActivityController<ComponentActivity>? = null

    @After fun close() {
        activity?.pause()?.stop()?.destroy()
    }

    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
    private val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    private val noRole = SemanticsMatcher.keyNotDefined(SemanticsProperties.Role)
    private val noClick = SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick)
    private val polite = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    private fun tag(t: String): SemanticsNodeInteraction = compose.onNodeWithTag(t)

    private val clicks = mutableListOf<String>()

    private fun show(ui: RemindersNotesUi) {
        val c = Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity = it }
        c.get().setContent {
            CompanionTheme {
                Surface {
                    RemindersNotesScreen(
                        ui = ui,
                        onRefresh = { clicks += "refresh" },
                        onCancelReminder = { clicks += "cancel:$it" },
                        onDeleteNote = { clicks += "delete:$it" },
                        onSkipNextReminder = { clicks += "skip:$it" },
                        onAllow = { clicks += "allow" },
                        onNotNow = { clicks += "notnow" },
                        onDismissCard = { clicks += "dismiss" },
                        onClose = { clicks += "done" },
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun request(summary: String) = ApprovalRequest("q1", "delete_note", "{}", summary, 0L, 120_000L)

    private fun full(
        card: ListApprovalCard? = ListApprovalCard(request("delete your note \"groceries\"")),
        exact: Boolean = false,
    ) = RemindersNotesUi(
        loading = false,
        reminders =
            listOf(
                ReminderRow("r1", "call mom", 1_000L, When(Day.TODAY, LocalDateTime.of(2026, 10, 29, 18, 0))),
                ReminderRow(
                    "r2",
                    "water plants",
                    2_000L,
                    When(Day.TOMORROW, LocalDateTime.of(2026, 10, 30, 8, 0)),
                    missed = true,
                    repeatLabel = "",
                    freq = "daily",
                ),
            ),
        notes = listOf(NoteRow("n1", "groceries", "milk, eggs")),
        moreNotes = 3,
        exactAlarms = exact,
        card = card,
        message = Message.Copy(Msg.NOTHING_TO_CHANGE),
    )

    private data class Copy(
        val title: String,
        val refresh: String,
        val refreshA11y: String,
        val done: String,
        val doneA11y: String,
        val reminders: String,
        val notes: String,
        val message: String,
        val quickCheck: String,
        val allow: String,
        val notNow: String,
        val r1When: String,
        val r2When: String,
        val r2Repeats: String,
        val inexact: String,
        val missed: String,
        val edit: String,
        val editA11y: String,
        val skip: String,
        val skipA11y: String,
        val cancel: String,
        val cancelA11y: String,
        val deleteAll: String,
        val deleteAllA11y: String,
        val deleteNote: String,
        val deleteNoteA11y: String,
        val moreNotesStart: String,
    )

    private val en =
        Copy(
            title = "Reminders & Notes",
            refresh = "Refresh",
            refreshA11y = "Refresh reminders and notes",
            done = "Done",
            doneA11y = "Done, close Reminders & Notes",
            reminders = "Upcoming reminders",
            notes = "Notes",
            message = "Nothing to change.",
            quickCheck = "Quick check: delete your note \"groceries\"?",
            allow = "Allow",
            notNow = "Not now",
            r1When = "Today, 6:00 PM",
            r2When = "Tomorrow, 8:00 AM, every day",
            r2Repeats = "Repeats every day",
            inexact = "Inexact: " + InexactReminderCopy.DELAY,
            missed = "Missed: notifications were off",
            edit = "Edit",
            editA11y = "Edit reminder call mom",
            skip = "Skip next",
            skipA11y = "Skip next: reminder water plants",
            cancel = "Cancel",
            cancelA11y = "Cancel reminder call mom",
            deleteAll = "Delete all",
            deleteAllA11y = "Delete all of the repeating reminder water plants",
            deleteNote = "Delete",
            deleteNoteA11y = "Delete note groceries",
            moreNotesStart = "Showing the 2,000 most recent notes. 3 older notes",
        )

    private val fr =
        Copy(
            title = "Rappels et notes",
            refresh = "Actualiser",
            refreshA11y = "Actualiser les rappels et les notes",
            done = "Terminé",
            doneA11y = "Terminé, fermer Rappels et notes",
            reminders = "Rappels à venir",
            notes = "Notes",
            message = "Rien à changer.",
            // The summary is the tool's English until the tools' own text is localised.
            quickCheck = "Petite vérification\u00A0: delete your note \"groceries\"\u202F?",
            allow = "Autoriser",
            notNow = "Pas maintenant",
            r1When = "Aujourd'hui, 18:00",
            r2When = "Demain, 08:00, chaque jour",
            r2Repeats = "Se répète\u00A0: chaque jour",
            inexact = "Approximatif\u00A0: peut avoir jusqu'à environ une heure de retard, ou plus quand le téléphone est en veille",
            missed = "Manqué\u00A0: les notifications étaient désactivées",
            edit = "Modifier",
            editA11y = "Modifier le rappel call mom",
            skip = "Sauter le prochain",
            skipA11y = "Sauter le prochain rappel water plants",
            cancel = "Annuler",
            cancelA11y = "Annuler le rappel call mom",
            deleteAll = "Tout supprimer",
            deleteAllA11y = "Tout supprimer\u00A0: rappel répétitif water plants",
            deleteNote = "Supprimer",
            deleteNoteA11y = "Supprimer la note groceries",
            moreNotesStart = "Affichage des 2",
        )

    private fun button(
        t: String,
        text: String,
        a11y: String? = null,
    ) {
        val n = tag(t).assertTextEquals(text).assert(isButton).assertHeightIsAtLeast(48.dp)
        if (a11y != null) {
            assertEquals("TalkBack name starts with the visible word", true, a11y.startsWith(text))
            n.assertContentDescriptionEquals(a11y)
        }
    }

    private fun assertScreen(c: Copy) {
        tag(ListsTags.TITLE).assertTextEquals(c.title).assert(isHeading)
        button(ListsTags.REFRESH, c.refresh, c.refreshA11y)
        button(ListsTags.DONE, c.done, c.doneA11y)
        tag(ListsTags.MESSAGE).assertTextEquals(c.message).assert(polite)
        tag(ListsTags.CARD).assert(polite)
        tag(ListsTags.CARD_TEXT).assertTextEquals(c.quickCheck)
        button(ListsTags.CARD_ALLOW, c.allow)
        button(ListsTags.CARD_NOT_NOW, c.notNow)
        tag(ListsTags.REMINDERS_HEADING).assertTextEquals(c.reminders).assert(isHeading)
        tag(ListsTags.NOTES_HEADING).assertTextEquals(c.notes).assert(isHeading)
        tag(ListsTags.WHEN_PREFIX + "r1").assertTextEquals(c.r1When)
        tag(ListsTags.WHEN_PREFIX + "r2").assertTextEquals(c.r2When)
        tag(ListsTags.REPEAT_LABEL).assertTextEquals(c.r2Repeats)
        compose.onAllNodesWithTagCount(ListsTags.BADGE_ALARM, 2)
        tag(ListsTags.BADGE_MISSED).assertTextEquals(c.missed).assert(noRole).assert(noClick)
        button(ListsTags.EDIT_PREFIX + "r1", c.edit, c.editA11y)
        button(ListsTags.CANCEL_PREFIX + "r1", c.cancel, c.cancelA11y)
        tag(ListsTags.SKIP_PREFIX + "r1").assertDoesNotExist()
        button(ListsTags.SKIP_PREFIX + "r2", c.skip, c.skipA11y)
        button(ListsTags.CANCEL_PREFIX + "r2", c.deleteAll, c.deleteAllA11y)
        button(ListsTags.DELETE_NOTE_PREFIX + "n1", c.deleteNote, c.deleteNoteA11y)
        tag(ListsTags.MORE_NOTES).assertTextContains(c.moreNotesStart, substring = true)
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTagCount(
        t: String,
        n: Int,
    ) {
        val nodes =
            onAllNodes(
                androidx.compose.ui.test
                    .hasTestTag(t),
            ).fetchSemanticsNodes()
        assertEquals(n, nodes.size)
        for (node in nodes) {
            assertEquals("badge is text, not a button", false, node.config.contains(SemanticsProperties.Role))
            assertEquals("badge has no click action", false, node.config.contains(SemanticsActions.OnClick))
        }
    }

    @Test fun english() {
        show(full())
        assertScreen(en)
        compose.onAllNodes(hasText(en.inexact)).assertCountEquals(2)
    }

    @Test
    @Config(qualifiers = "fr-rCA-w411dp-h2400dp")
    fun frenchCanada() {
        show(full())
        assertScreen(fr)
        compose.onAllNodes(hasText(fr.inexact)).assertCountEquals(2)
        for (s in listOf(en.title, en.refresh, en.reminders, en.allow, en.notNow, en.edit, en.missed, en.inexact)) {
            compose.onNodeWithText(s, useUnmergedTree = true).assertDoesNotExist()
        }
    }

    @Test
    @Config(qualifiers = "fr-rFR-w411dp-h2400dp")
    fun frenchFrance() {
        show(full())
        assertScreen(fr)
    }

    @Test fun exactBadgeEmptyStatesAndExpiredCard() {
        show(
            RemindersNotesUi(
                loading = false,
                exactAlarms = true,
                card = ListApprovalCard(request("delete your note \"x\""), ListApprovalCard.Status.EXPIRED),
            ),
        )
        tag(ListsTags.REMINDERS_EMPTY).assertTextEquals("No reminders set. Ask me to remind you about something.")
        tag(ListsTags.NOTES_EMPTY).assertTextEquals("No notes yet. Ask me to save a note.")
        tag(
            ListsTags.CARD_TEXT,
        ).assertTextEquals("That request expired after 2 minutes, so I didn't delete your note \"x\". Nothing changed.")
        button(ListsTags.CARD_DISMISS, "Dismiss")
        tag(ListsTags.CARD_DISMISS).performClick()
        assertEquals(listOf("dismiss"), clicks)
        tag(ListsTags.MESSAGE).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "fr-rFR-w411dp-h2400dp")
    fun frenchEmptyStatesExpiredCardAndExactBadge() {
        show(
            full(card = ListApprovalCard(request("delete your note \"x\""), ListApprovalCard.Status.EXPIRED), exact = true)
                .copy(reminders = emptyList(), notes = emptyList(), moreNotes = 0),
        )
        tag(ListsTags.REMINDERS_EMPTY).assertTextEquals("Aucun rappel. Demande-moi de te rappeler quelque chose.")
        tag(ListsTags.NOTES_EMPTY).assertTextEquals("Pas encore de notes. Demande-moi d'enregistrer une note.")
        tag(ListsTags.CARD_TEXT).assertTextEquals(
            "Cette demande a expiré après 2 minutes, donc je ne l'ai pas fait\u00A0: delete your note \"x\". Rien n'a changé.",
        )
        button(ListsTags.CARD_DISMISS, "Fermer")
    }

    @Test fun exactBadgeReadsExact() {
        show(full(exact = true))
        compose.onAllNodes(hasText("Exact")).assertCountEquals(2)
        compose.onAllNodesWithTagCount(ListsTags.BADGE_ALARM, 2)
    }

    @Test fun buttonsCallTheirActions() {
        show(full(card = null))
        for (t in listOf(
            ListsTags.REFRESH,
            ListsTags.DONE,
            ListsTags.SKIP_PREFIX + "r2",
            ListsTags.CANCEL_PREFIX + "r1",
            ListsTags.DELETE_NOTE_PREFIX + "n1",
        )) {
            tag(t).performClick()
        }
        assertEquals(listOf("refresh", "done", "skip:r2", "cancel:r1", "delete:n1"), clicks)
    }

    @Test fun toolMessagesShowAsTheToolWroteThem() {
        show(full(card = null).copy(message = Message.Tool("Deleted your note \"groceries\".")))
        tag(ListsTags.MESSAGE).assertTextEquals("Deleted your note \"groceries\".")
        // and the screen's own copy resolves through RemindersScreenCopy
        assertEquals(
            "Okay, nothing changed.",
            RemindersScreenCopy.message(activity!!.get().resources, Message.Copy(Msg.NOTHING_CHANGED)),
        )
    }

    // ---- tool display text (feature/tool-copy-i18n): the card, the result line and the repeat rule ----

    /** As the tools send it: English model text plus typed display text the screen writes in the device language. */
    private fun withToolDisplay(): RemindersNotesUi {
        val req =
            ApprovalRequest(
                "q1",
                "delete_note",
                "{}",
                "delete your note \"groceries\"",
                0L,
                120_000L,
                ToolText.DeleteNoteSummary("groceries"),
            )
        val rule = ToolText.Rule(Repeat(Freq.WEEKLY, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), interval = 2), null)
        val base = full(card = ListApprovalCard(req))
        return base.copy(
            reminders =
                base.reminders.map {
                    if (it.id == "r2") it.copy(repeatLabel = "every 2 weeks on Mon, Fri", freq = "weekly", repeatDisplay = rule) else it
                },
            message = Message.Tool("Deleted your note \"milk\".", ToolText.NoteDeleted("milk")),
        )
    }

    private fun assertToolDisplay(
        card: String,
        message: String,
        repeats: String,
    ) {
        tag(ListsTags.CARD_TEXT).assertTextEquals(card)
        tag(ListsTags.MESSAGE).assertTextEquals(message)
        tag(ListsTags.REPEAT_LABEL).assertTextEquals(repeats)
    }

    @Test fun englishToolDisplayMatchesTheToolsEnglish() {
        show(withToolDisplay())
        assertToolDisplay(
            "Quick check: delete your note \"groceries\"?",
            "Deleted your note \"milk\".",
            "Repeats every 2 weeks on Mon, Fri",
        )
    }

    @Test
    @Config(qualifiers = "fr-rCA-w411dp-h2400dp")
    fun frenchCanadaToolDisplay() {
        show(withToolDisplay())
        assertToolDisplay(
            "Petite vérification\u00A0: supprimer ta note «\u202Fgroceries\u202F»\u202F?",
            "Note supprimée\u00A0: «\u202Fmilk\u202F».",
            "Se répète\u00A0: toutes les 2 semaines (lun., ven.)",
        )
    }

    @Test
    @Config(qualifiers = "fr-rFR-w411dp-h2400dp")
    fun frenchFranceToolDisplay() {
        show(withToolDisplay())
        assertToolDisplay(
            "Petite vérification\u00A0: supprimer ta note «\u202Fgroceries\u202F»\u202F?",
            "Note supprimée\u00A0: «\u202Fmilk\u202F».",
            "Se répète\u00A0: toutes les 2 semaines (lun., ven.)",
        )
    }

    @Test
    @Config(qualifiers = "fr-rFR-w411dp-h2400dp")
    fun frenchFranceExpiredCardUsesToolDisplay() {
        show(withToolDisplay().let { it.copy(card = it.card!!.copy(status = ListApprovalCard.Status.EXPIRED)) })
        tag(ListsTags.CARD_TEXT).assertTextEquals(
            "Cette demande a expiré après 2 minutes, donc je ne l'ai pas fait\u00A0: supprimer ta note «\u202Fgroceries\u202F». Rien n'a changé.",
        )
    }

    @Test
    @Config(qualifiers = "fr-rFR-w411dp-h2400dp")
    fun withoutDisplayTheToolsEnglishStillShows() {
        // Older data / a line ToolCopy doesn't cover: the tool's English, never a blank.
        show(full(card = null).copy(message = Message.Tool("Deleted your note \"groceries\".")))
        tag(ListsTags.MESSAGE).assertTextEquals("Deleted your note \"groceries\".")
    }

    /** A long edit summary: two quoted titles with times on both sides of the arrow. */
    private fun withLongChangeCard(): RemindersNotesUi {
        val zone = "America/Regina"
        val now = 1_763_316_000_000L // 2025-11-16T12:00 America/Regina
        val old = ToolText.Reminder("rapporter les livres à la bibliothèque municipale", now + 3 * 3_600_000L, null, null, now, zone)
        val new = old.copy(atMillis = now + 3 * 86_400_000L + 5 * 3_600_000L)
        val req =
            ApprovalRequest(
                "q9",
                "edit_reminder",
                "{}",
                "change your reminder",
                0L,
                120_000L,
                ToolText.ChangeSummary(old, new),
            )
        return full(card = ListApprovalCard(req))
    }

    @Test
    @Config(qualifiers = "fr-rFR-w320dp-h2400dp")
    fun frenchLongChangeSummaryFitsA320dpCard() = assertLongChangeCardFits()

    /** Large text (1.3×, a common accessibility setting) on the same small phone. */
    @Test
    @Config(qualifiers = "fr-rFR-w320dp-h2400dp", fontScale = 1.3f)
    fun frenchLongChangeSummaryFitsA320dpCardWithLargeText() = assertLongChangeCardFits()

    private fun assertLongChangeCardFits() {
        show(withLongChangeCard())
        val text = tag(ListsTags.CARD_TEXT)
        text.assertTextContains("modifier ton rappel", substring = true)
        text.assertTextContains("\n→ ", substring = true)
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val card = tag(ListsTags.CARD).fetchSemanticsNode().boundsInRoot
        assertTrue("card $card inside the 320 dp screen $root", card.left >= root.left - 0.5f && card.right <= root.right + 0.5f)
        for (t in listOf(ListsTags.CARD_TEXT, ListsTags.CARD_BUTTONS, ListsTags.CARD_ALLOW, ListsTags.CARD_NOT_NOW)) {
            val b = tag(t).fetchSemanticsNode().boundsInRoot
            assertTrue("$t $b inside the card $card", b.left >= card.left - 0.5f && b.right <= card.right + 0.5f)
            assertTrue("$t $b not squeezed to nothing", b.width > 0f && b.height > 0f)
        }
        // Neither button is squeezed into a two-line label: same height. If they don't fit side by side, Not now
        // goes on its own line under Allow (FlowRow) instead.
        val allow = tag(ListsTags.CARD_ALLOW).fetchSemanticsNode().boundsInRoot
        val notNow = tag(ListsTags.CARD_NOT_NOW).fetchSemanticsNode().boundsInRoot
        assertTrue("same height: $allow vs $notNow", kotlin.math.abs(allow.height - notNow.height) < 1f)
        assertTrue(
            "side by side or wrapped: $allow, $notNow",
            notNow.top >= allow.bottom || (notNow.top == allow.top && notNow.left > allow.right),
        )
        // Both buttons keep their full labels and 48 dp touch targets, on one line or two.
        tag(ListsTags.CARD_ALLOW).assertTextEquals("Autoriser").assertHeightIsAtLeast(48.dp)
        tag(ListsTags.CARD_NOT_NOW).assertTextEquals("Pas maintenant").assertHeightIsAtLeast(48.dp)
    }
}
