package com.kokannadian.companion.app.settings

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.android.VoiceFactory
import com.kokannadian.companion.voice.settings.VoiceSettingsLoader
import com.kokannadian.companion.voice.settings.VoiceSettingsLoaderSection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

/**
 * "Loading voice settings…" must resolve without a real TTS engine or Piper install. Under Robolectric the system TTS
 * never calls onInit, there is no `piper/` voices dir and no network; the section still leaves the loading state once
 * the (virtual) clock passes the engine's 5 s init timeout, and a throwing or stuck build ends in an error with Retry.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceSettingsLoadingTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun show(
        autoAdvance: Boolean = false,
        create: suspend (ComponentActivity, CoroutineScope) -> VoiceController,
    ): ComponentActivity {
        compose.mainClock.autoAdvance = autoAdvance
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            val scope = rememberCoroutineScope()
            VoiceSettingsLoaderSection(create = { create(activity, scope) }) { Text("voice section ready") }
        }
        return activity
    }

    @Test fun realFactoryResolvesWithoutTtsOrPiperFiles() {
        var built: Any? = null
        val activity = show { a, scope -> VoiceFactory.create(a, scope).also { built = it } }
        assertFalse(File(activity.noBackupFilesDir, "piper/voices").exists())
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText(VoiceSettingsLoader.LOADING).assertExists()
        compose.mainClock.advanceTimeBy(VoiceSettingsLoader.TIMEOUT_MS)
        compose.onNodeWithText("voice section ready").assertExists()
        compose.onNodeWithText(VoiceSettingsLoader.LOADING).assertDoesNotExist()
        assertNotNull(built)
    }

    @Test fun stuckBuildEndsInErrorWithRetry() {
        show { _, _ -> awaitCancellation() }
        compose.mainClock.advanceTimeBy(VoiceSettingsLoader.TIMEOUT_MS + 100)
        compose.onNodeWithText(VoiceSettingsLoader.FAILED).assertExists()
        compose.onNodeWithText(VoiceSettingsLoader.RETRY).assertExists()
    }

    @Test fun retryAfterAnErrorLoadsTheSection() {
        var calls = 0
        show(autoAdvance = true) { _, scope ->
            calls++
            if (calls == 1) throw IOException("engine crashed")
            VoiceController.noop(scope)
        }
        compose.waitForIdle()
        compose.onNodeWithText(VoiceSettingsLoader.FAILED).assertExists()
        compose.onNodeWithText(VoiceSettingsLoader.RETRY).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("voice section ready").assertExists()
        compose.onNodeWithText(VoiceSettingsLoader.FAILED).assertDoesNotExist()
        assertEquals(2, calls)
    }
}
