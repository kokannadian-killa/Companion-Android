package com.kokannadian.companion.app.companion

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.ui.theme.CompanionTheme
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

/** Roster gate (copy audit #100): the picker never shows a companion without its own art, nor Maya's face on one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CompanionPickerGateTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val gated = listOf(CompanionRoster.ADULT_WOMAN, CompanionRoster.YOUNG_MAN, CompanionRoster.ADULT_MAN)

    private fun show(roster: List<CompanionProfile>? = null) {
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            CompanionTheme(darkTheme = false) {
                if (roster == null) {
                    CompanionPicker(CompanionRoster.MAYA, emptyMap(), {})
                } else {
                    CompanionPicker(CompanionRoster.MAYA, emptyMap(), {}, roster = roster)
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun pickerListsOnlyMaya() {
        show()
        compose.onNodeWithTag("companion-${CompanionRoster.MAYA}").assertExists()
        gated.forEach { compose.onNodeWithTag("companion-$it").assertDoesNotExist() }
    }

    @Test fun evenTheFullRosterPassedInShowsNoArtLessCompanion() {
        show(CompanionRoster.all)
        compose
            .onAllNodes(
                SemanticsMatcher("a companion card") {
                    it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("companion-") ==
                        true
                },
            ).assertCountEquals(1)
        gated.forEach { compose.onNodeWithTag("companion-$it").assertDoesNotExist() }
    }

    @Test fun aSingleCompanionReadsAsACardNotAOneOptionRadioGroup() {
        show()
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).assertCountEquals(0)
        compose.onNodeWithTag("companion-${CompanionRoster.MAYA}").assertHasNoClickAction()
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
