package com.kokannadian.companion.app.overlay.voice

import com.kokannadian.companion.app.chat.ChatVoiceBridge
import com.kokannadian.companion.app.chat.GettingReady
import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.ModelState
import com.kokannadian.companion.core.voice.SpeechRecognizer
import com.kokannadian.companion.core.voice.SpeechSynthesizer
import com.kokannadian.companion.voice.PushToTalkRecognizer
import com.kokannadian.companion.voice.RecognizerAvailability
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.VoiceSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Voice while the on-device chat model is checking, downloading, loading or failed (#126): push-to-talk and the chat
 * mic hold an ordinary turn like typed text, show the chat card's own status, speak nothing that isn't the
 * companion's finished words, and (K19, #139) a tool command still routes at once without the model.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class VoiceWhileModelLoadingTest {
    private class FakeRecognizer : PushToTalkRecognizer {
        var heard: String? = "how was your day"
        private var current: CompletableDeferred<String?>? = null
        override val partialTranscript: StateFlow<String> = MutableStateFlow("")

        override suspend fun listenOnce(): String? = CompletableDeferred<String?>().also { current = it }.await()

        override fun stopListening() {
            current?.complete(heard)
        }

        override fun cancel() {
            current?.complete(null)
        }
    }

    private class FakeMic : SpeechRecognizer {
        override suspend fun listenOnce(): String? = CompletableDeferred<String?>().await()

        override fun cancel() = Unit
    }

    private class FakeSpeaker : SpeechSynthesizer {
        val spoken = mutableListOf<String>()

        override suspend fun speak(text: String) {
            spoken += text
        }

        override fun stop() = Unit
    }

    private val recognizer = FakeRecognizer()
    private val speaker = FakeSpeaker()
    private val chat = MutableStateFlow(ChatUiState(messages = listOf(UiMessage(1, false, "Earlier reply"))))
    private val model = MutableStateFlow<ModelState>(ModelState.Loading)
    private var readiness = ChatReadiness.NOT_READY
    private val status = MutableStateFlow(GettingReady.of(readiness, model.value))
    private val held = mutableListOf<String>()
    private val submitted = mutableListOf<String>()
    private var modelCalls = 0

    private fun setModel(state: ModelState) {
        model.value = state
        if (state == ModelState.Ready) readiness = ChatReadiness.LOCAL_MODEL
        status.value = GettingReady.of(readiness, state)
    }

    /** Commands the offline IntentParser handles (K19): reminders, alarms, timers, notes, calendar. */
    private fun isToolCommand(text: String) = Regex("(?i)^(set a timer|remind me|set an alarm|add a note)").containsMatchIn(text)

    /**
     * Stands in for ChatSession.submit with #139's ChatSubmitPolicy: a K19 tool command goes straight to the tool path
     * (no model call), anything else waits for the model (MODEL_NOT_READY) until it is loaded.
     */
    private fun submit(
        text: String,
        onDecision: (SendGate.Decision) -> Unit,
    ) {
        submitted += text
        val tool = isToolCommand(text)
        if (!tool && readiness == ChatReadiness.NOT_READY) {
            onDecision(SendGate.Decision.MODEL_NOT_READY)
            return
        }
        onDecision(SendGate.Decision.SEND)
        chat.update { it.copy(messages = it.messages + UiMessage(it.messages.size + 1L, true, text)) }
        val reply =
            if (tool) {
                "Timer set for ten minutes." // the tool's own result, no model
            } else {
                modelCalls++
                "It was lovely, thanks for asking."
            }
        chat.update { it.copy(messages = it.messages + UiMessage(it.messages.size + 1L, false, reply)) }
    }

    private fun TestScope.voice(): VoiceController =
        VoiceController(speaker, recognizer, backgroundScope, hasMicPermission = { true }, speechInput = { ON_DEVICE })
            .also { it.applySettings(VoiceSettings(speakReplies = true)) }

    private fun TestScope.session(submit: (String, (SendGate.Decision) -> Unit) -> Unit = ::submit): PushToTalkSession =
        PushToTalkSession(
            voice = voice(),
            chat = chat,
            submit = submit,
            hasMicPermission = { true },
            requestMicPermission = {},
            scope = backgroundScope,
            gatePassed = { true },
            onGateRequired = {},
            modelStatus = status,
            onHeld = { held += it },
        )

    private fun PushToTalkSession.say(text: String) {
        recognizer.heard = text
        press()
        release()
    }

    @Test fun loadingHoldsTheTurnShowsTheCardStatusAndSpeaksNothing() =
        runTest(UnconfinedTestDispatcher()) {
            val s = session()
            val before = chat.value
            s.say("how was your day")
            assertEquals("still goes through the same policy as typed text", listOf("how was your day"), submitted)
            assertEquals("held for the chat's input box", listOf("how was your day"), held)
            assertEquals(GettingReady.LOADING, s.gettingReady.value)
            assertNull("the card's copy, not a voice-only line", s.notice.value)
            assertTrue(s.openChatSuggested.value)
            assertEquals(before, chat.value)
            assertTrue(speaker.spoken.isEmpty())
            assertEquals(0, modelCalls)
            assertEquals(PushToTalkState.IDLE, s.state.value)
        }

    @Test fun downloadingShowsProgressLiveThenLoadingThenClearsWhenReady() =
        runTest(UnconfinedTestDispatcher()) {
            setModel(ModelState.Downloading(bytes = 10, total = 100, attempt = 1))
            val s = session()
            s.say("how was your day")
            assertEquals(GettingReady.DOWNLOADING, s.gettingReady.value)
            setModel(ModelState.Downloading(bytes = 60, total = 100, attempt = 2))
            assertEquals(GettingReady.DOWNLOADING, s.gettingReady.value)
            setModel(ModelState.Loading)
            assertEquals(GettingReady.LOADING, s.gettingReady.value)
            setModel(ModelState.Ready)
            assertNull("ready: the status goes away", s.gettingReady.value)
            assertEquals("never sent on its own once ready", 1, submitted.size)
            assertTrue(speaker.spoken.isEmpty())
        }

    @Test fun readyRepliesAndSpeaksNormally() =
        runTest(UnconfinedTestDispatcher()) {
            setModel(ModelState.Ready)
            val s = session()
            s.say("how was your day")
            assertEquals(listOf("It was lovely, thanks for asking."), speaker.spoken)
            assertNull(s.gettingReady.value)
            assertTrue(held.isEmpty())
            assertEquals(1, modelCalls)
        }

    @Test fun failedLoadShowsTheErrorWithTheSameRetryAsText() =
        runTest(UnconfinedTestDispatcher()) {
            setModel(ModelState.Failed(ModelState.Reason.LOAD, "dlopen"))
            val s = session()
            s.say("how was your day")
            assertEquals(GettingReady.FAILED_LOAD, s.gettingReady.value)
            assertEquals(GettingReady.Retry.LOAD, s.gettingReady.value?.retry)
            // The Try again (ChatSession.retryModelLoad) reloads: the status follows.
            setModel(ModelState.Loading)
            assertEquals(GettingReady.LOADING, s.gettingReady.value)
            assertTrue(speaker.spoken.isEmpty())
        }

    @Test fun failedDownloadShowsTheErrorAndPointsToTheCardsRetry() =
        runTest(UnconfinedTestDispatcher()) {
            for (reason in listOf(ModelState.Reason.DOWNLOAD, ModelState.Reason.CHECKSUM)) {
                setModel(ModelState.Failed(reason, "x"))
                val s = session()
                s.say("how was your day")
                val step = s.gettingReady.value
                val expected = if (reason == ModelState.Reason.DOWNLOAD) GettingReady.FAILED_DOWNLOAD else GettingReady.FAILED_CHECKSUM
                assertEquals(expected, step)
                assertEquals("size / Wi-Fi prompt again, on the chat card", GettingReady.Retry.DOWNLOAD, step?.retry)
                assertTrue("Open chat goes to that card", s.openChatSuggested.value)
                s.close()
            }
            assertTrue(speaker.spoken.isEmpty())
        }

    @Test fun aSpokenToolCommandDuringLoadingRoutesAtOnceAndTheModelNeverGetsIt() =
        runTest(UnconfinedTestDispatcher()) {
            val s = session()
            s.say("set a timer for ten minutes")
            assertEquals("submitted right away, not held or queued", listOf("set a timer for ten minutes"), submitted)
            assertTrue(held.isEmpty())
            assertNull(s.gettingReady.value)
            assertEquals("the tool's result is shown and spoken", "Timer set for ten minutes.", s.reply.value)
            assertEquals(listOf("Timer set for ten minutes."), speaker.spoken)
            assertEquals("the model never gets it", 0, modelCalls)
            assertEquals(ChatReadiness.NOT_READY, readiness)
        }

    @Test fun theNotReadyLineIsShownAsStatusButNeverSpoken() =
        runTest(UnconfinedTestDispatcher()) {
            // A race: the policy let it through, then the model unloaded and the controller answered NOT_READY_REPLY.
            val s =
                session { text, onDecision ->
                    submitted += text
                    onDecision(SendGate.Decision.SEND)
                    chat.update {
                        val n = it.messages.size.toLong()
                        val notReady = UiMessage(n + 2, false, ChatReadiness.NOT_READY_REPLY)
                        it.copy(messages = it.messages + UiMessage(n + 1, true, text) + notReady)
                    }
                }
            s.say("how was your day")
            assertEquals(1, submitted.size)
            assertTrue(speaker.spoken.isEmpty())
            assertNull(s.reply.value)
            assertEquals(GettingReady.LOADING, s.gettingReady.value)
        }

    @Test fun theChatMicNeverSpeaksTheNotReadyLine() =
        runTest(UnconfinedTestDispatcher()) {
            val voice = VoiceController(speaker, FakeMic(), backgroundScope, speechInput = { ON_DEVICE })
            voice.applySettings(VoiceSettings(speakReplies = true))
            ChatVoiceBridge(voice, chat, {}, backgroundScope)
            chat.update { it.copy(messages = it.messages + UiMessage(2, false, ChatReadiness.NOT_READY_REPLY)) }
            chat.update { it.copy(messages = it.messages + UiMessage(3, false, "Loading…", streaming = true)) }
            assertTrue(speaker.spoken.isEmpty())
            chat.update { it.copy(messages = it.messages.dropLast(1) + UiMessage(3, false, "Hi there.")) }
            assertEquals(listOf("Hi there."), speaker.spoken)
        }

    private companion object {
        val ON_DEVICE = RecognizerAvailability.ON_DEVICE_ONLY
    }
}
