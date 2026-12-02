package com.kokannadian.companion.app.companion

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.chat.compliance.ChatBackendKind
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Roster gate (copy audit #100) and the coming-soon cards (Companion Lead for Ko, 2026-11-21): a companion without its
 * own art is shown, marked coming soon, and can never be picked or drawn with Maya's face. TalkBack hears each card as
 * "name. vibe" plus its state, in English and French.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CompanionPickerGateTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val gated = listOf(CompanionRoster.ADULT_WOMAN, CompanionRoster.YOUNG_MAN, CompanionRoster.ADULT_MAN)
    private val picked = mutableListOf<String>()

    private fun show(
        roster: List<CompanionProfile> = CompanionRoster.all,
        selected: String = CompanionRoster.MAYA,
        showComingSoon: Boolean = SHOW_COMING_SOON,
    ) {
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            CompanionTheme(darkTheme = false) {
                CompanionPicker(
                    selected,
                    emptyMap(),
                    { picked += it },
                    roster = roster,
                    backend = ChatBackendKind.ON_DEVICE_MODEL,
                    showComingSoon = showComingSoon,
                )
            }
        }
        compose.waitForIdle()
    }

    private fun cards() =
        compose.onAllNodes(
            SemanticsMatcher("a companion card") {
                it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("companion-") == true
            },
        )

    private fun radios() = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))

    private fun stateOf(id: String) =
        compose
            .onNodeWithTag("companion-$id")
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.StateDescription)

    private fun tags() = cards().fetchSemanticsNodes().map { it.config[SemanticsProperties.TestTag].removePrefix("companion-") }

    @Test fun theDefaultPickerShowsEveryCompanionPickableOnesFirst() {
        assertTrue("the coming-soon cards are on (Ko's call, P19 can turn them off)", SHOW_COMING_SOON)
        show()
        cards().assertCountEquals(CompanionRoster.all.size)
        assertEquals(listOf(CompanionRoster.MAYA) + gated, tags())
        compose.onNodeWithTag("companion-${CompanionRoster.MAYA}").assertIsEnabled()
    }

    @Test fun comingSoonCardsAreVisibleButNeverPickable() {
        show()
        gated.forEach { id ->
            val card = compose.onNodeWithTag("companion-$id")
            card.assertIsDisplayed().assertHasNoClickAction().assertIsNotEnabled()
            card.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))
            card.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
            compose.onNodeWithTag("coming-soon-$id", useUnmergedTree = true).assertIsDisplayed().assertTextEquals("Coming soon")
            assertEquals("Coming soon. Can't be picked yet.", stateOf(id))
        }
        assertTrue(picked.isEmpty())
    }

    @Test fun comingSoonCardsReadAsNameAndVibe() {
        show()
        gated.forEach { id ->
            val p = CompanionRoster.byId(id)
            compose.onNodeWithTag("companion-$id").assertContentDescriptionEquals("${p.defaultName}. ${p.vibe}")
        }
        compose
            .onNodeWithTag("companion-${CompanionRoster.MAYA}")
            .assertContentDescriptionEquals("Maya. ${CompanionRoster.byId(CompanionRoster.MAYA).vibe}")
    }

    @Test fun withComingSoonOffTheyAreHiddenAsBefore() {
        show(showComingSoon = false)
        cards().assertCountEquals(1)
        gated.forEach { compose.onNodeWithTag("companion-$it").assertDoesNotExist() }
    }

    @Test fun aSingleCompanionReadsAsACardNotAOneOptionRadioGroup() {
        show()
        radios().assertCountEquals(0)
        compose.onNodeWithTag("companion-${CompanionRoster.MAYA}").assertHasNoClickAction()
        assertNull("no Selected / Not selected with nothing to choose", stateOf(CompanionRoster.MAYA))
    }

    @Test fun twoPickableCompanionsFormARadioGroupAndTheRestStayComingSoon() {
        // As after one art flip: Juno has her art, Kai and Rowan still don't.
        val roster = CompanionRoster.all.map { if (it.id == CompanionRoster.ADULT_WOMAN) it.copy(hasOwnArt = true) else it }
        show(roster)
        radios().assertCountEquals(2)
        assertEquals(listOf(CompanionRoster.MAYA) + gated, tags()) // Juno moves into the group, still in roster order
        compose.onNodeWithTag("companion-${CompanionRoster.MAYA}").assertIsSelected()
        compose.onNodeWithTag("companion-${CompanionRoster.ADULT_WOMAN}").assertIsNotSelected().assertHasClickAction()
        assertEquals("Selected", stateOf(CompanionRoster.MAYA))
        assertEquals("Not selected", stateOf(CompanionRoster.ADULT_WOMAN))
        listOf(CompanionRoster.YOUNG_MAN, CompanionRoster.ADULT_MAN).forEach {
            compose.onNodeWithTag("companion-$it").assertHasNoClickAction().assertIsNotEnabled()
        }
        compose.onNodeWithTag("companion-${CompanionRoster.ADULT_WOMAN}").performClick()
        assertEquals(listOf(CompanionRoster.ADULT_WOMAN), picked)
    }

    @Test
    @Config(qualifiers = "fr")
    fun frenchTalkBackHearsFrenchVibesAndStates() {
        val roster = CompanionRoster.all.map { if (it.id == CompanionRoster.ADULT_MAN) it.copy(hasOwnArt = true) else it }
        show(roster)
        compose
            .onNodeWithTag("companion-${CompanionRoster.ADULT_MAN}")
            .assertContentDescriptionEquals("Rowan. Calme et posé. Il écoute d'abord, avec un humour pince-sans-rire.")
        assertEquals("Sélectionné", stateOf(CompanionRoster.MAYA))
        assertEquals("Non sélectionné", stateOf(CompanionRoster.ADULT_MAN))
        assertEquals("Bientôt disponible. Pas encore au choix.", stateOf(CompanionRoster.YOUNG_MAN))
        compose
            .onNodeWithTag("coming-soon-${CompanionRoster.ADULT_WOMAN}", useUnmergedTree = true)
            .assertTextEquals("Bientôt disponible")
    }

    @Test fun englishVibeStringsMatchTheRoster() {
        assertEquals(CompanionRoster.all.map { it.id }.toSet(), COMPANION_VIBES.keys)
        CompanionRoster.all.forEach { assertEquals(it.id, it.vibe, app.getString(COMPANION_VIBES.getValue(it.id))) }
        assertEquals("Coming soon", app.getString(R.string.companion_coming_soon))
    }

    @Test fun everySelectableCompanionHasItsOwnFaceDrawable() {
        val faces =
            CompanionRoster.selectable.map { p ->
                assertNotNull(p.id, companionFace(p))
                companionFace(p)!!
            }
        assertEquals("a face reused for another id", faces.size, faces.toSet().size)
        assertEquals("one face per id", COMPANION_FACES.size, COMPANION_FACES.values.toSet().size)
        faces.forEach { res ->
            assertEquals("drawable", app.resources.getResourceTypeName(res))
            assertNotNull(app.getDrawable(res))
        }
    }

    @Test fun artLessCompanionsHaveNoFace() {
        gated.forEach { assertNull(it, companionFace(CompanionRoster.byId(it))) }
        assertTrue(COMPANION_FACES.keys.all { CompanionRoster.byId(it).hasOwnArt })
    }
}
