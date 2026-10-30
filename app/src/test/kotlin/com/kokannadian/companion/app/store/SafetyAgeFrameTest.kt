package com.kokannadian.companion.app.store

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.kokannadian.companion.app.settings.SettingsScreen
import com.kokannadian.companion.app.store.SafetyAgeFrame.safetyScroller
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.chat.compliance.ChatBuild
import com.kokannadian.companion.chat.compliance.SafetyProtocol
import com.kokannadian.companion.chat.report.ReportStore
import com.kokannadian.companion.chat.report.ReportsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/**
 * The frame-08 retake hook (SafetyAgeFrame) on the real Settings › Safety & reports page at the capture size: the
 * page is scrolled so the Age heading is at the top of the viewport, and the crop (Age heading to the bottom of the
 * window) holds the Age rule, the
 * referral-count text and the reports part. It must not hold "designed to refuse" (Detection) or any crisis-line number
 * (Crisis resources), both of which are above Age.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h728dp-xxhdpi")
class SafetyAgeFrameTest {
    @get:Rule val compose = createEmptyComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Before fun releaseCopy() {
        ChatBuild.nativeOverrideForTests = true // frame 08 is taken with the release text (StoreScreenCaptureTest.setUp)
    }

    @After fun tearDown() {
        ChatBuild.nativeOverrideForTests = null
        scope.cancel()
    }

    @Test fun scrolledToAgeTheCropStartsAtTheTopWithNoRefuseOrNumbers() {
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
        val pageTop = SafetyAgeFrame.pageTop(compose)
        val range = compose.safetyScroller().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("scrolled down: ${range.value()}/${range.maxValue()}", range.value() > 0f)
        assertTrue("Age heading at the top of the viewport: Age at ${r.top}, page top $pageTop", abs(r.top - pageTop) <= 2f)
        assertTrue("crop has height: $r", r.height > 100f)

        val texts = SafetyAgeFrame.textsIn(r, compose.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        val age = SafetyProtocol.sections.first { it.title == "Age" }
        val next = SafetyProtocol.sections.first { it.title == SafetyAgeFrame.NEXT }
        assertTrue(texts.toString(), age.title in texts && age.body in texts)
        assertTrue(texts.toString(), next.title in texts)
        val joined = texts.joinToString("\n")
        assertTrue(joined, joined.contains("checks every reply before you see it")) // report_safety_intro
        assertFalse(joined, joined.contains("designed to", ignoreCase = true) || joined.contains("refuse", ignoreCase = true))
        assertFalse(joined, Regex("""988|741741|116 123|9-8-8|findahelpline""").containsMatchIn(joined))
    }
}
