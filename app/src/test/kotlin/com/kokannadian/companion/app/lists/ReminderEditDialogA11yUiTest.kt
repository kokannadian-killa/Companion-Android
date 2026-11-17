package com.kokannadian.companion.app.lists

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.actions.reminders.RemindersScreenCopy
import com.kokannadian.companion.app.ui.theme.CompanionTheme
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
import java.time.LocalDateTime

/**
 * The reminder edit dialog's copy and what TalkBack hears for every control, in English and French (values-fr in
 * :actions, pending native review): title heading, field labels, frequency radio rows (role, selected, state), the
 * weekly day chips in a FlowRow (full day names, selected state, 48 dp targets, toggling), Save / Cancel. Laid out in
 * place (asDialog = false) like [ReminderIntervalStepperUiTest]: under Robolectric an OutlinedTextField inside an
 * AlertDialog window never goes idle. The interval stepper itself is covered there.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h2400dp")
class ReminderEditDialogA11yUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private var activity: ActivityController<ComponentActivity>? = null

    @After fun close() {
        activity?.pause()?.stop()?.destroy()
    }

    private fun stateIs(s: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, s)

    private fun roleIs(r: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, r)

    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private val saved = mutableListOf<ReminderEditValues>()

    private fun show(freq: String = "weekly") {
        val row =
            ReminderRow(
                "r1",
                "water plants",
                1_000L,
                RemindersScreenCopy.When(RemindersScreenCopy.Day.OTHER, LocalDateTime.of(2026, 11, 2, 8, 0)),
                repeatLabel = "every week on Mon",
                freq = freq,
                days = if (freq == "weekly") setOf("MON") else emptySet(),
                interval = 1,
            )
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

    private fun tag(t: String): SemanticsNodeInteraction = compose.onNodeWithTag(t)

    private fun day(wire: String) = tag(ListsTags.EDIT_DAY_PREFIX + wire)

    private fun freq(wire: String) = tag(ListsTags.EDIT_FREQ_PREFIX + wire)

    private data class Copy(
        val title: String,
        val text: String,
        val time: String,
        val repeat: String,
        val freqs: Map<String, String>,
        val daysHeading: String,
        val days: Map<String, Pair<String, String>>,
        val hint: String,
        val until: String,
        val count: String,
        val save: String,
        val cancel: String,
        val selected: String,
        val notSelected: String,
    )

    private val en =
        Copy(
            title = "Edit reminder",
            text = "Remind me to",
            time = "Next time (YYYY-MM-DD HH:MM)",
            repeat = "Repeat",
            freqs =
                mapOf(
                    "none" to "Doesn't repeat",
                    "daily" to "Every day",
                    "weekdays" to "Every weekday",
                    "weekly" to "Every week",
                    "monthly" to "Every month",
                ),
            daysHeading = "On these days",
            days =
                mapOf(
                    "MON" to ("Mon" to "Monday"),
                    "TUE" to ("Tue" to "Tuesday"),
                    "WED" to ("Wed" to "Wednesday"),
                    "THU" to ("Thu" to "Thursday"),
                    "FRI" to ("Fri" to "Friday"),
                    "SAT" to ("Sat" to "Saturday"),
                    "SUN" to ("Sun" to "Sunday"),
                ),
            hint = "Leave days empty to use the weekday of the next time.",
            until = "Ends on (YYYY-MM-DD, optional)",
            count = "Number of times (optional)",
            save = "Save",
            cancel = "Cancel",
            selected = "Selected",
            notSelected = "Not selected",
        )

    private val fr =
        Copy(
            title = "Modifier le rappel",
            text = "Rappelle-moi de",
            time = "Prochaine fois (AAAA-MM-JJ HH:MM)",
            repeat = "Répétition",
            freqs =
                mapOf(
                    "none" to "Ne se répète pas",
                    "daily" to "Chaque jour",
                    "weekdays" to "Chaque jour de semaine",
                    "weekly" to "Chaque semaine",
                    "monthly" to "Chaque mois",
                ),
            daysHeading = "Ces jours-là",
            days =
                mapOf(
                    "MON" to ("lun." to "lundi"),
                    "TUE" to ("mar." to "mardi"),
                    "WED" to ("mer." to "mercredi"),
                    "THU" to ("jeu." to "jeudi"),
                    "FRI" to ("ven." to "vendredi"),
                    "SAT" to ("sam." to "samedi"),
                    "SUN" to ("dim." to "dimanche"),
                ),
            hint = "Laisse les jours vides pour garder le jour de semaine de la prochaine fois.",
            until = "Se termine le (AAAA-MM-JJ, facultatif)",
            count = "Nombre de fois (facultatif)",
            save = "Enregistrer",
            cancel = "Annuler",
            selected = "Sélectionné",
            notSelected = "Non sélectionné",
        )

    /** Every control in the weekly layout has its label, role and state; the visible copy is [c]'s. */
    private fun assertEveryControlLabelled(c: Copy) {
        tag(ListsTags.EDIT_TITLE).assertTextEquals(c.title).assert(isHeading)
        tag(ListsTags.EDIT_TEXT).assertTextContains(c.text)
        tag(ListsTags.EDIT_TIME).assertTextContains(c.time)
        compose.onNodeWithText(c.repeat).assert(isHeading)
        for ((wire, label) in c.freqs) {
            val on = wire == "weekly"
            freq(wire)
                .assertTextContains(label)
                .assert(roleIs(Role.RadioButton))
                .assert(stateIs(if (on) c.selected else c.notSelected))
                .assertHeightIsAtLeast(48.dp)
            if (on) freq(wire).assertIsSelected() else freq(wire).assertIsNotSelected()
        }
        compose.onNodeWithText(c.daysHeading).assert(isHeading)
        for ((wire, names) in c.days) {
            val on = wire == "MON"
            day(wire)
                .assertTextContains(names.first)
                .assertContentDescriptionEquals(names.second)
                .assert(stateIs(if (on) c.selected else c.notSelected))
            if (on) day(wire).assertIsSelected() else day(wire).assertIsNotSelected()
        }
        compose.onNodeWithText(c.hint).assertExists()
        tag(ListsTags.EDIT_UNTIL).assertTextContains(c.until)
        tag(ListsTags.EDIT_COUNT).assertTextContains(c.count)
        tag(ListsTags.EDIT_SAVE).assertTextEquals(c.save).assert(roleIs(Role.Button))
        tag(ListsTags.EDIT_CANCEL).assertTextEquals(c.cancel).assert(roleIs(Role.Button))
    }

    @Test fun englishCopyAndTalkBackLabels() {
        show()
        assertEveryControlLabelled(en)
    }

    @Test
    @Config(qualifiers = "fr-w411dp-h2400dp")
    fun frenchCopyAndTalkBackLabels() {
        show()
        assertEveryControlLabelled(fr)
        // No English left in the dialog: every EN-only string is gone in French.
        for (s in listOf(en.title, en.repeat, en.daysHeading, en.hint, en.save, en.cancel) + en.freqs.values) {
            compose.onNodeWithText(s, useUnmergedTree = true).assertDoesNotExist()
        }
    }

    @Test fun dayChipsToggleSelectedStateAndSave() {
        show()
        day("WED").performClick()
        compose.waitForIdle()
        day("WED").assertIsSelected().assert(stateIs("Selected"))
        day("MON").performClick()
        compose.waitForIdle()
        day("MON").assertIsNotSelected().assert(stateIs("Not selected"))
        // TalkBack's double-tap is the chip's OnClick action.
        day("SUN").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        day("SUN").assertIsSelected()
        tag(ListsTags.EDIT_SAVE).performClick()
        assertEquals(setOf("WED", "SUN"), saved.single().days)
    }

    /**
     * The chips are drawn smaller than 48 dp (about 36 x 36 dp for "Mon" here), so their semantics
     * bounds are too; M3's minimumInteractiveComponentSize makes the touch target 48 x 48 around them. Taps just
     * outside the drawn chip (4 dp left, 4 dp above) still toggle it, i.e. the target is wider and taller than drawn.
     */
    @Test fun dayChipsKeep48dpTouchTargets() {
        show()
        val b = day("MON").fetchSemanticsNode().boundsInRoot
        with(compose.density) {
            val outside = 4.dp.toPx()
            val above = 4.dp.toPx()
            assertTrue("chip drawn below 48 dp, so this checks the expanded target: $b", b.width < 48.dp.toPx() || b.height < 48.dp.toPx())
            day("MON").performTouchInput { click(Offset(-outside, height / 2f)) }
            compose.waitForIdle()
            day("MON").assertIsNotSelected()
            day("MON").performTouchInput { click(Offset(width / 2f, -above)) }
            compose.waitForIdle()
            day("MON").assertIsSelected()
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h2400dp")
    fun dayChipsWrapInsideANarrowWidth() {
        show()
        // FlowRow wraps: on a 320 dp screen all seven chips stay inside the row's bounds, on more than one line,
        // in Monday-to-Sunday reading order.
        val box = tag(ListsTags.EDIT_DAYS).fetchSemanticsNode().boundsInRoot
        val chips = RemindersNotesViewModel.WEEK_DAYS.map { day(it).fetchSemanticsNode().boundsInRoot }
        for (b in chips) assertTrue("chip $b outside $box", b.left >= box.left - 0.5f && b.right <= box.right + 0.5f)
        assertTrue("chips wrap: $chips", chips.map { it.top }.distinct().size >= 2)
        for ((prev, next) in chips.zipWithNext()) {
            assertTrue("order $prev then $next", next.top > prev.top || (next.top == prev.top && next.left > prev.left))
        }
    }

    @Test fun frequencyRowsUpdateSelectedState() {
        show()
        freq("monthly").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        freq("monthly").assertIsSelected().assert(stateIs("Selected"))
        freq("weekly").assertIsNotSelected().assert(stateIs("Not selected"))
        day("MON").assertDoesNotExist()
        compose.onNodeWithText("On these days").assertDoesNotExist()
        freq("none").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        tag(ListsTags.EDIT_UNTIL).assertDoesNotExist()
        tag(ListsTags.EDIT_COUNT).assertDoesNotExist()
    }
}
