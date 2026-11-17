package com.kokannadian.companion.app.chat

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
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
import java.util.Locale
import com.kokannadian.companion.actions.R as ActionsR

/**
 * #385 (Companion Lead): the approval / permission card's buttons in French, and the prompt that names them.
 * "Touche Ouvrir les paramètres" in the FR Reminders-channel prompt must be the button's real label, and at 320 dp
 * (a 264 dp button row: 16 dp screen + 12 dp card padding each side) the two French labels sit side by side or Not now
 * wraps under the first ([PendingCardButtons]' FlowRow), never squeezed or clipped. Robolectric under-measures fonts
 * (no real glyph widths), so this checks the layout rules, not the exact line breaks a phone draws.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class PendingCardFrenchUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private var activity: ActivityController<ComponentActivity>? = null

    @After fun close() {
        activity?.pause()?.stop()?.destroy()
    }

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun res(locale: Locale): Resources =
        context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) }).resources

    private val frs = listOf(res(Locale.CANADA_FRENCH), res(Locale.FRANCE))

    @Test fun frenchButtonLabels() {
        for (fr in frs) {
            assertEquals("Ouvrir les paramètres", fr.getString(R.string.approval_open_settings))
            assertEquals("Autoriser", fr.getString(R.string.approval_allow))
            assertEquals("Pas maintenant", fr.getString(R.string.approval_not_now))
            // Same words as the Reminders & Notes approval card.
            assertEquals(fr.getString(ActionsR.string.actions_screen_allow), fr.getString(R.string.approval_allow))
            assertEquals(fr.getString(ActionsR.string.actions_screen_not_now), fr.getString(R.string.approval_not_now))
        }
    }

    @Test fun channelOffPromptNamesTheRealButton() {
        for (fr in frs) {
            val button = fr.getString(R.string.approval_open_settings)
            val prompt = fr.getString(ActionsR.string.actions_tool_reminders_channel_off)
            assertTrue(prompt, prompt.contains("Touche $button "))
        }
        val en = res(Locale.US)
        val button = en.getString(R.string.approval_open_settings)
        assertEquals("Open settings", button)
        val prompt = en.getString(ActionsR.string.actions_tool_reminders_channel_off)
        assertTrue(prompt, prompt.contains("Tap $button "))
    }

    @Test
    @Config(qualifiers = "fr-rFR-w320dp-h891dp")
    fun frenchSettingsButtonsFitA320dpCard() = assertFits("Ouvrir les paramètres")

    @Test
    @Config(qualifiers = "fr-rFR-w320dp-h891dp", fontScale = 1.3f)
    fun frenchSettingsButtonsFitA320dpCardWithLargeText() = assertFits("Ouvrir les paramètres")

    @Test
    @Config(qualifiers = "fr-rFR-w320dp-h891dp", fontScale = 1.3f)
    fun frenchAllowButtonsFitA320dpCardWithLargeText() = assertFits("Autoriser")

    private companion object {
        const val CARD = "test_pending_card"
        const val TEXT = "test_pending_card_text"
    }

    private fun tag(t: String): SemanticsNodeInteraction = compose.onNodeWithTag(t)

    private fun assertFits(primary: String) {
        val c = Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity = it }
        val prompt = c.get().getString(ActionsR.string.actions_tool_reminders_channel_off)
        val label =
            if (primary ==
                "Autoriser"
            ) {
                c.get().getString(R.string.approval_allow)
            } else {
                c.get().getString(R.string.approval_open_settings)
            }
        c.get().setContent {
            CompanionTheme {
                Surface {
                    // As ChatScreen's PendingCard: 16 dp screen padding, a full-width Card with 12 dp padding, the
                    // prompt, then the Row that holds [PendingCardButtons].
                    Column(Modifier.padding(16.dp)) {
                        Card(Modifier.fillMaxWidth().testTag(CARD)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(prompt, Modifier.testTag(TEXT))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PendingCardButtons(label, onPrimary = {}, onNotNow = {})
                                }
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val card = tag(CARD).fetchSemanticsNode().boundsInRoot
        assertTrue("card $card inside the 320 dp screen $root", card.left >= root.left - 0.5f && card.right <= root.right + 0.5f)
        for (t in listOf(TEXT, PendingCardTags.BUTTONS, PendingCardTags.PRIMARY, PendingCardTags.NOT_NOW)) {
            val b = tag(t).fetchSemanticsNode().boundsInRoot
            assertTrue("$t $b inside the card $card", b.left >= card.left - 0.5f && b.right <= card.right + 0.5f)
            assertTrue("$t $b not squeezed to nothing", b.width > 0f && b.height > 0f)
        }
        val first = tag(PendingCardTags.PRIMARY).fetchSemanticsNode().boundsInRoot
        val notNow = tag(PendingCardTags.NOT_NOW).fetchSemanticsNode().boundsInRoot
        assertTrue("same height (no two-line label): $first vs $notNow", kotlin.math.abs(first.height - notNow.height) < 1f)
        assertTrue(
            "side by side or wrapped: $first, $notNow",
            notNow.top >= first.bottom || (notNow.top == first.top && notNow.left > first.right),
        )
        tag(PendingCardTags.PRIMARY).assertTextEquals(primary).assertHeightIsAtLeast(40.dp)
        tag(PendingCardTags.NOT_NOW).assertTextEquals("Pas maintenant").assertHeightIsAtLeast(40.dp)
    }
}
