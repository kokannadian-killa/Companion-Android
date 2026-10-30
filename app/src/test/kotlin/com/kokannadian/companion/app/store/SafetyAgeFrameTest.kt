package com.kokannadian.companion.app.store

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.kokannadian.companion.app.settings.SettingsScreen
import com.kokannadian.companion.app.store.SafetyAgeFrame.safetyScroller
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.chat.compliance.SafetyProtocol
import com.kokannadian.companion.chat.report.ReportStore
import com.kokannadian.companion.chat.report.ReportsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The frame-08 retake hook (SafetyAgeFrame) on the real Settings › Safety & reports page at the capture size: the
 * Age heading lands at the top, and the crop holds only the Age rule: no "designed to refuse", no crisis-line
 * numbers, nothing from SafetyProtocol.kt:47 on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h728dp-xxhdpi")
class SafetyAgeFrameTest {
    @get:Rule val compose = createEmptyComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @After fun tearDown() = scope.cancel()

    @Test fun ageRuleAtTheTopAndTheCropHoldsOnlyTheAgeRule() {
        val reports = ReportsRepository(ReportStore(tmp.newFolder()), "0.0.1", scope)
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            CompanionTheme(darkTheme = false) {
                Surface { SettingsScreen("Maya", reports, onRename = { _, _ -> }, onResetName = {}, onClose = {}) }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Safety & reports").performScrollTo().performClick()
        compose.waitForIdle()

        SafetyAgeFrame.scrollAgeToTop(compose)
        val r = SafetyAgeFrame.crop(compose)
        val pageTop = compose.safetyScroller().fetchSemanticsNode().boundsInRoot.top
        assertEquals("Age heading at the top of the page", pageTop, r.top, 2f)
        assertTrue("crop has height: $r", r.height > 100f)

        val texts = SafetyAgeFrame.textsIn(r, compose.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        val age = SafetyProtocol.sections.first { it.title == "Age" }
        assertTrue(texts.toString(), age.title in texts && age.body in texts)
        val joined = texts.joinToString("\n")
        assertFalse(joined, joined.contains("designed to", ignoreCase = true) || joined.contains("refuse", ignoreCase = true))
        assertFalse(joined, Regex("""988|741741|116 123|9-8-8|findahelpline""").containsMatchIn(joined))
        assertFalse(joined, joined.contains("never sent to the companion's memory"))
    }
}
