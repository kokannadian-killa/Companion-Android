package com.kokannadian.companion.app.onboarding

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * With the picker page skipped (roster gate), onboarding still says flirting is opt-in: one line on the Hello page,
 * worded to match the real default (CompanionSettings.flirting is false until the user turns it on; see
 * CompanionSettingsTest.styleAndFlirtingDefaultAndPersist).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnboardingFlirtingLineTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test fun theLineMatchesTheOffByDefaultSetting() =
        assertEquals("Flirting is off unless you turn it on in Settings.", app.getString(R.string.onboarding_flirting_opt_in))

    /** A common phone size (the store-frame size): the line must be on screen without scrolling. */
    @Config(qualifiers = "w360dp-h728dp")
    @Test
    fun helloPageShowsTheFlirtingOptInLine() {
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent { CompanionTheme(darkTheme = false) { Surface { OnboardingScreen(StubPermissionRequester(), sdkInt = 34) {} } } }
        compose.waitForIdle()
        compose.onNodeWithText("Hi, I'm Maya!").assertIsDisplayed() // the first page now that there's no picker page
        compose
            .onNodeWithTag("onboarding-flirting-opt-in", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals(app.getString(R.string.onboarding_flirting_opt_in))
    }
}
