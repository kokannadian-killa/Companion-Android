package com.kokannadian.companion.app.onboarding

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.chat.compliance.ChatBackendKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * With the picker page skipped (roster gate), onboarding still says flirting is opt-in: one line on the Hello page,
 * worded to match the real default (CompanionSettings.flirting is false until the user turns it on; see
 * CompanionSettingsTest.styleAndFlirtingDefaultAndPersist). On a short phone (360x640 dp) the art shrinks so the AI
 * notice and this line are on screen without scrolling; on the store-frame size (360x728 dp) the art keeps its size.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnboardingFlirtingLineTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test fun theLineMatchesTheOffByDefaultSetting() =
        assertEquals("Flirting is off unless you turn it on in Settings.", app.getString(R.string.onboarding_flirting_opt_in))

    private fun showHello(backend: ChatBackendKind = ChatBackendKind.PLACEHOLDER) {
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            CompanionTheme(darkTheme = false) {
                Surface { OnboardingScreen(StubPermissionRequester(), sdkInt = 34, chatBackend = backend) {} }
            }
        }
        compose.waitForIdle()
    }

    /** The Hello page fits: its scroll range is empty, and the line ends inside the window. Returns the art width in dp. */
    private fun assertHelloFitsWithoutScroll(): Float {
        compose.onNodeWithText("Hi, I'm Maya!").assertIsDisplayed() // the first page now that there's no picker page
        compose.onNodeWithText("I'm an AI companion, not a person.", substring = true).assertIsDisplayed() // the AI notice
        val line = app.getString(R.string.onboarding_flirting_opt_in)
        val node =
            compose
                .onNodeWithTag("onboarding-flirting-opt-in", useUnmergedTree = true)
                .assertIsDisplayed()
                .assertTextEquals(line)
                .fetchSemanticsNode()
        val page =
            compose
                .onNode(
                    SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
                        hasAnyDescendant(hasTestTag("onboarding-flirting-opt-in")),
                    useUnmergedTree = true,
                ).fetchSemanticsNode()
        val range = page.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)!!
        assertEquals("Hello page needs scrolling", 0f, range.maxValue(), 0.5f)
        assertTrue("line ends below the page", node.boundsInRoot.bottom <= page.boundsInRoot.bottom + 0.5f)
        val root = compose.onRoot().fetchSemanticsNode()
        assertTrue("line ends below the window", node.boundsInRoot.bottom <= root.boundsInRoot.bottom)
        val art = compose.onNodeWithTag("onboarding-art", useUnmergedTree = true).fetchSemanticsNode()
        return art.size.width / app.resources.displayMetrics.density
    }

    /** A common phone size (the store-frame size): no scroll, and the art keeps its full 220 dp (frame 04 unchanged). */
    @Config(qualifiers = "w360dp-h728dp")
    @Test
    fun helloPageShowsTheFlirtingOptInLine() {
        showHello()
        assertEquals(220f, assertHelloFitsWithoutScroll(), 1f)
    }

    @Config(qualifiers = "w360dp-h640dp")
    @Test
    fun onA640dpScreenTheLineIsAboveTheFold() {
        showHello()
        val art = assertHelloFitsWithoutScroll()
        assertTrue("art $art dp", art in 96f..220f)
    }

    /** Frame 04 is taken with the release (model) copy: at the store-frame size that page fits with full-size art too. */
    @Config(qualifiers = "w360dp-h728dp")
    @Test
    fun withTheModelCopyTheStoreFrameSizeKeepsFullArt() {
        showHello(ChatBackendKind.ON_DEVICE_MODEL)
        assertEquals(220f, assertHelloFitsWithoutScroll(), 1f)
    }

    @Config(qualifiers = "w360dp-h640dp")
    @Test
    fun withTheModelCopyA640dpScreenStillFits() {
        showHello(ChatBackendKind.ON_DEVICE_MODEL)
        val art = assertHelloFitsWithoutScroll()
        assertTrue("art $art dp", art in 96f..220f)
    }
}
