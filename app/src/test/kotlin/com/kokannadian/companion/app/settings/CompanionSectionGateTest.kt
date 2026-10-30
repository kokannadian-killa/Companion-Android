package com.kokannadian.companion.app.settings

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.chat.compliance.ChatBackendKind
import com.kokannadian.companion.core.companion.CompanionRoster
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Roster gate: with Maya the only selectable companion, Settings doesn't talk about other companions' styles. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CompanionSectionGateTest {
    @get:Rule val compose = createEmptyComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @After fun tearDown() = scope.cancel()

    // The roster gate is about the release copy; the test-build (placeholder) line is checked separately below.
    private fun show(
        selectableCount: Int? = null,
        backend: ChatBackendKind = ChatBackendKind.ON_DEVICE_MODEL,
    ) {
        val file = tmp.newFile("companion_settings.preferences_pb").also { it.delete() }
        val settings = CompanionSettings(PreferenceDataStoreFactory.create(scope = scope) { file })
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            CompanionTheme(darkTheme = false) {
                Surface {
                    if (selectableCount == null) {
                        CompanionSection(settings, backend = backend)
                    } else {
                        CompanionSection(settings, selectableCount, backend)
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun oneSelectableCompanionHidesTheEachCompanionKeepsItsOwnStyleLine() {
        assertEquals(1, CompanionRoster.selectable.size)
        show()
        compose.onNodeWithTag("style-for", useUnmergedTree = true).assertTextEquals("How Maya chats with you.")
        compose.onNodeWithText("Each companion keeps its own style", substring = true).assertDoesNotExist()
    }

    @Test fun withAChoiceTheLineIsShown() {
        show(selectableCount = 4)
        compose
            .onNodeWithTag("style-for", useUnmergedTree = true)
            .assertTextEquals("How Maya chats with you. Each companion keeps its own style.")
    }

    private val placeholderLine =
        "How Maya will chat with you once the chat model is in. " +
            "This test build's replies are a placeholder, so the style doesn't change them yet."

    @Test fun placeholderBuildShowsTheTestBuildLineWithOneCompanion() {
        show(backend = ChatBackendKind.PLACEHOLDER)
        compose.onNodeWithTag("style-for", useUnmergedTree = true).assertTextEquals(placeholderLine)
    }

    @Test fun placeholderBuildShowsTheTestBuildLineWithAChoice() {
        show(selectableCount = 4, backend = ChatBackendKind.PLACEHOLDER)
        compose.onNodeWithTag("style-for", useUnmergedTree = true).assertTextEquals(placeholderLine)
    }
}
