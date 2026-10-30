package com.kokannadian.companion.app.store

import android.app.Application
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.chat.ChatActivity
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.onboarding.OnboardingPrefs
import com.kokannadian.companion.app.safety.SafetyPrefs
import com.kokannadian.companion.app.store.SafetyAgeFrame.safetyScroller
import com.kokannadian.companion.chat.compliance.ChatBuild
import com.kokannadian.companion.chat.compliance.SafetyProtocol
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * The frame-08 retake hook (SafetyAgeFrame) on the real Settings › Safety & reports page at the capture size: the
 * page is scrolled so the Age heading is at the top of the viewport, and the crop (Age heading to the bottom of the
 * window) holds the Age rule, the referral-count text and the reports part. It must not hold "designed to refuse" (Detection) or any crisis-line number
 * (Crisis resources), both of which are above Age. Same size, graphics mode and path as the capture.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h728dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE) // as StoreScreenCaptureTest: legacy graphics measure text as zero-height, so nothing scrolls
class SafetyAgeFrameTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private var activity: ActivityController<ChatActivity>? = null

    @Before fun releaseCopy() {
        ChatBuild.nativeOverrideForTests = true // frame 08 is taken with the release text (StoreScreenCaptureTest.setUp)
    }

    @After fun tearDown() {
        activity?.pause()?.stop()?.destroy()
        ChatSession.nativeOverrideForTests = null
        ChatBuild.nativeOverrideForTests = null
    }

    /**
     * The same path as StoreScreenCaptureTest.settingsSafetyFromAge: the real chat's Settings › Safety & reports (a
     * returning adult, onboarding done), so the page scrolls exactly as in the frame. A bare SettingsScreen in a
     * ComponentActivity, without native graphics, reported no scroll range (0/0), so it couldn't show where Age lands
     * in the capture.
     */
    private fun openSafetyFromTheChat() {
        for (c in listOf(ChatSession::class.java, SafetyPrefs::class.java)) {
            val f = c.getDeclaredField("instance")
            f.isAccessible = true
            f.set(null, null)
        }
        ChatSession.nativeOverrideForTests = false // no model download; the page copy follows ChatBuild (release)
        SafetyPrefs.get(app).apply {
            ageConfirmedAdult = true
            confirmedOn = "2026-10-29"
            noticeAcknowledged = true
        }
        OnboardingPrefs(app).done = true
        activity = Robolectric.buildActivity(ChatActivity::class.java).setup()
        compose.waitForIdle()
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Safety & reports").performScrollTo().performClick()
        compose.waitForIdle()
    }

    @Test fun scrolledToAgeTheCropStartsAtTheTopWithNoRefuseOrNumbers() {
        openSafetyFromTheChat()
        SafetyAgeFrame.scrollAgeToTop(compose)
        val r = SafetyAgeFrame.crop(compose)
        val pageTop = SafetyAgeFrame.pageTop(compose)
        val range = compose.safetyScroller().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("the page scrolls: ${range.value()}/${range.maxValue()}", range.maxValue() > 0f && range.value() > 0f)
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
