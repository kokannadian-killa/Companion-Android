package com.kokannadian.companion.app.chat

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.core.voice.SpeechRecognizer
import com.kokannadian.companion.core.voice.SpeechSynthesizer
import com.kokannadian.companion.voice.UtteranceEvent
import com.kokannadian.companion.voice.UtteranceEvents
import com.kokannadian.companion.voice.VoiceController
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import java.io.File

/**
 * The chat's **Stop** for read-aloud ([StopReadingButton], Compose under Robolectric): shown only while she speaks, one
 * TalkBack button with its own label (EN and FR) and a 48dp touch target, and a tap uses the same stop as Send and Mic
 * ([ChatVoiceBridge.stopSpeaking]), so the reading stops and the rest of that reply is dropped.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h728dp")
class StopReadingButtonUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private var activity: ActivityController<ComponentActivity>? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Speaks until stopped and reports isSpeaking, like the real evented synthesizer. */
    private class SpeakingSynth :
        SpeechSynthesizer,
        UtteranceEvents {
        val spoken = mutableListOf<String>()
        var stops = 0
        private var current: CompletableDeferred<Unit>? = null
        override val utteranceEvents = MutableSharedFlow<UtteranceEvent>()
        override val isSpeaking = MutableStateFlow(false)

        override suspend fun speak(text: String) {
            spoken += text
            isSpeaking.value = true
            val done = CompletableDeferred<Unit>().also { current = it }
            try {
                done.await()
            } finally {
                isSpeaking.value = false
            }
        }

        override fun stop() {
            stops++
            current?.complete(Unit)
        }
    }

    private object NoMic : SpeechRecognizer {
        override suspend fun listenOnce(): String? = null

        override fun cancel() = Unit
    }

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        val c = Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity = it }
        c.get().setContent { CompanionTheme(darkTheme = false) { Surface { content() } } }
        compose.waitForIdle()
    }

    @After fun tearDown() {
        scope.cancel()
        activity?.pause()?.stop()?.destroy()
    }

    private fun stop() = compose.onNodeWithTag(STOP_READING_TAG)

    @Test fun hiddenWhileSheIsNotSpeaking() {
        show { StopReadingButton(speaking = false, onStop = {}) }
        stop().assertDoesNotExist()
    }

    @Test fun speakingShowsOneLabelledTalkBackButtonOfAtLeast48dp() {
        var stops = 0
        show { StopReadingButton(speaking = true, onStop = { stops++ }) }
        stop()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHasClickAction()
            .assertContentDescriptionEquals("Stop reading the reply aloud")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, stops)
        assertEquals("Stop", app.getString(R.string.chat_stop_reading))
    }

    @Config(qualifiers = "fr")
    @Test
    fun frenchTalkBackLabel() {
        show { StopReadingButton(speaking = true, onStop = {}) }
        stop().assertContentDescriptionEquals("Arrêter la lecture à voix haute")
        assertEquals(app.getString(R.string.chat_stop_reading_label), "Arrêter la lecture à voix haute")
    }

    @Test fun tapStopsTheReplyBeingReadThroughTheBridgeAndHides() {
        val synth = SpeakingSynth()
        val voice = VoiceController(synth, NoMic, scope)
        val chat = MutableStateFlow(ChatUiState(messages = emptyList()))
        val bridge = ChatVoiceBridge(voice, chat, {}, scope)
        show { StopReading(ChatVoice(voice, bridge)) }
        stop().assertDoesNotExist()

        chat.update { it.copy(messages = listOf(UiMessage(1, false, "A long reply. With a second sentence."))) }
        compose.waitForIdle()
        assertEquals(1, synth.spoken.size)
        stop().assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, synth.stops)
        stop().assertDoesNotExist()
        assertEquals("the rest of that reply isn't read", 1, synth.spoken.size)
    }

    @Test fun chatScreenShowsItAboveTheInput() {
        val screen = File("src/main/kotlin/com/kokannadian/companion/app/chat/ChatScreen.kt").readText()
        assertEquals(1, Regex("""chatVoice\?\.let \{ StopReading\(it\) \}""").findAll(screen).count())
    }
}
