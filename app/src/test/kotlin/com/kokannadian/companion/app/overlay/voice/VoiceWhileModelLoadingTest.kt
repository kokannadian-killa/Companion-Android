package com.kokannadian.companion.app.overlay.voice

import com.kokannadian.companion.app.chat.ChatSubmitPolicy
import com.kokannadian.companion.app.chat.ChatVoiceBridge
import com.kokannadian.companion.app.chat.GettingReady
import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.chat.ChatController
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.SystemCard
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.chat.intent.IntentParser
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.ModelState
import com.kokannadian.companion.chat.llm.SwitchableLlmBackend
import com.kokannadian.companion.chat.persona.PersonaLines
import com.kokannadian.companion.chat.safety.CrisisSecondCheck
import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolRegistry
import com.kokannadian.companion.core.tools.ToolResult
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * Voice while the on-device chat model is checking, downloading, loading or failed (#126): push-to-talk and the chat
 * mic hold an ordinary turn like typed text, show the chat card's own status, speak nothing that isn't the
 * companion's finished words, and (K19, #139) a tool command still routes at once without the model.
 *
 * Real rule, not a stand-in: [sessionSubmit] is ChatSession.submit's body (crisis check, `handlesWithoutModel`,
 * [ChatSubmitPolicy.decide] on the readiness of a native build, then `ChatController.send`) on a real [ChatController]
 * and [SwitchableLlmBackend] with no fallback, so model calls are counted on the real backend. The real ChatSession
 * singleton is covered by VoiceK19ChatSessionTest.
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
        var next = CompletableDeferred<String?>()

        override suspend fun listenOnce(): String? = next.await()

        override fun cancel() {
            next.complete(null)
        }
    }

    private class FakeSpeaker : SpeechSynthesizer {
        val spoken = mutableListOf<String>()

        override suspend fun speak(text: String) {
            spoken += text
        }

        override fun stop() = Unit
    }

    /** The on-device model (once loaded) and the fallback a native build never uses: both count calls. */
    private class SpyModel(
        override val id: String,
    ) : LlmBackend {
        var calls = 0

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply {
            calls++
            return LlmReply(MODEL_REPLY)
        }
    }

    private class FakeTool(
        override val name: String,
    ) : CompanionTool {
        override val description = "fake $name"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""
        val calls = mutableListOf<String>()

        override suspend fun invoke(argsJson: String): ToolResult {
            calls += argsJson
            return ToolResult.success("done")
        }
    }

    private val recognizer = FakeRecognizer()
    private val speaker = FakeSpeaker()
    private val local = SpyModel("qwen")
    private val fallback = SpyModel("echo")
    private val timer = FakeTool(ToolNames.START_TIMER)

    /** A native build (CHAT_NATIVE on): no Echo fallback, so an unloaded model is NOT_READY, as in ChatSession. */
    private val backend = SwitchableLlmBackend(fallback, fallbackAllowed = false)
    private val controller =
        ChatController(
            tools = ToolRegistry(listOf(timer), clock = { 0L }),
            backend = backend,
            safety = KeywordReplySafety(),
            parser = IntentParser { LocalDateTime.of(2026, 10, 30, 14, 0) },
            lines = PersonaLines({ LocalDate.of(2026, 10, 30) }, Locale.US),
            systemPrompt = "test persona",
            clock = { 0L },
            streamChunkDelayMs = 0,
            reactionMs = 0,
            crisisSecondCheck = CrisisSecondCheck.ESCALATE,
            deviceLanguage = { "en" },
        )
    private val chat: StateFlow<ChatUiState> = controller.state
    private val model = MutableStateFlow<ModelState>(ModelState.Loading)

    /** ChatSession.readinessNow() in a native build. */
    private fun readiness() = ChatReadiness.of(nativeCompiledIn = true, localModelActive = backend.isLocal)

    private val status = MutableStateFlow(GettingReady.of(readiness(), model.value))
    private val held = mutableListOf<String>()
    private val heldInput = mutableListOf<String>()
    private val submitted = mutableListOf<String>()
    private val modelCalls get() = local.calls + fallback.calls

    private fun setModel(state: ModelState) {
        model.value = state
        // ModelSetup's onReady / onUnavailable switch the backend before the state changes (ChatSession).
        if (state == ModelState.Ready) backend.useLocal("qwen", local) else backend.useFallback()
        status.value = GettingReady.of(readiness(), state)
    }

    /** ChatSession.submit's body: the crisis check, the K19 tool-intent check, ChatSubmitPolicy, then the send. */
    private fun TestScope.sessionSubmit(
        text: String,
        onDecision: (SendGate.Decision) -> Unit,
    ) {
        submitted += text
        backgroundScope.launch {
            val crisis = controller.isCrisis(text)
            val toolIntent = controller.handlesWithoutModel(text)
            val decision = ChatSubmitPolicy.decide(crisis, readiness(), toolIntent) { SendGate.Decision.SEND }
            onDecision(decision)
            if (decision == SendGate.Decision.SEND) controller.send(text)
        }
    }

    /** ChatViewModel.submitSpoken: SEND goes on; a held turn moves into the input box (no paywall in these tests). */
    private fun TestScope.submitSpoken(text: String) =
        sessionSubmit(text) { decision -> if (decision == SendGate.Decision.MODEL_NOT_READY) heldInput += text }

    private fun TestScope.voice(): VoiceController =
        VoiceController(speaker, recognizer, backgroundScope, hasMicPermission = { true }, speechInput = { ON_DEVICE })
            .also { it.applySettings(VoiceSettings(speakReplies = true)) }

    private fun TestScope.session(
        chat: StateFlow<ChatUiState> = this@VoiceWhileModelLoadingTest.chat,
        submit: (String, (SendGate.Decision) -> Unit) -> Unit = { text, onDecision -> sessionSubmit(text, onDecision) },
    ): PushToTalkSession =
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

    private fun TestScope.say(
        s: PushToTalkSession,
        text: String,
    ) {
        recognizer.heard = text
        s.press()
        s.release()
        advanceUntilIdle()
    }

    @Test fun loadingHoldsTheTurnShowsTheCardStatusAndSpeaksNothing() =
        runTest(UnconfinedTestDispatcher()) {
            val s = session()
            val before = chat.value
            say(s, "how was your day")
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
            say(s, "how was your day")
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
            say(s, "how was your day")
            assertEquals(listOf(MODEL_REPLY), speaker.spoken)
            assertNull(s.gettingReady.value)
            assertTrue(held.isEmpty())
            assertEquals(1, modelCalls)
        }

    @Test fun failedLoadShowsTheErrorWithTheSameRetryAsText() =
        runTest(UnconfinedTestDispatcher()) {
            setModel(ModelState.Failed(ModelState.Reason.LOAD, "dlopen"))
            val s = session()
            say(s, "how was your day")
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
                say(s, "how was your day")
                val step = s.gettingReady.value
                val expected = if (reason == ModelState.Reason.DOWNLOAD) GettingReady.FAILED_DOWNLOAD else GettingReady.FAILED_CHECKSUM
                assertEquals(expected, step)
                assertEquals("size / Wi-Fi prompt again, on the chat card", GettingReady.Retry.DOWNLOAD, step?.retry)
                assertTrue("Open chat goes to that card", s.openChatSuggested.value)
                s.close()
            }
            assertTrue(speaker.spoken.isEmpty())
        }

    private fun assertTimerCardWithNoModelCall() {
        val pending = chat.value.pending
        assertTrue("the start_timer approval card, at once: $pending", pending is PendingAction.Confirm)
        pending as PendingAction.Confirm
        assertEquals(ToolNames.START_TIMER, pending.toolName)
        assertEquals(300, JSONObject(pending.argsJson).getInt("seconds"))
        assertTrue("nothing runs before Allow (tap-only, in chat)", timer.calls.isEmpty())
        assertEquals("the model never gets it", 0, modelCalls)
        assertEquals(ChatReadiness.NOT_READY, readiness())
        assertTrue(chat.value.messages.none { it.text == ChatReadiness.NOT_READY_REPLY })
    }

    @Test fun aSpokenTimerDuringLoadingOrDownloadingRoutesAtOnceOnPushToTalkWithNoModelCall() =
        runTest(UnconfinedTestDispatcher()) {
            for (state in listOf(ModelState.Loading, ModelState.Downloading(bytes = 10, total = 100, attempt = 1))) {
                setModel(state)
                controller.respondToConfirmation(accept = false) // clear the previous round's card (Not now)
                advanceUntilIdle()
                submitted.clear()
                speaker.spoken.clear()
                val s = session()
                say(s, TIMER)
                assertEquals("submitted right away, not held or queued", listOf(TIMER), submitted)
                assertTrue(held.isEmpty())
                assertNull(s.gettingReady.value)
                assertTimerCardWithNoModelCall()
                // Real rule: the timer's approval card (no bubble), so the screen shows and speaks the card's prompt.
                val prompt = chat.value.pending!!.prompt
                assertEquals("$prompt\n${PushToTalkSession.CARD_WAITING}", s.reply.value)
                assertTrue("Open chat to tap Allow", s.openChatSuggested.value)
                assertEquals(listOf(prompt), speaker.spoken)
                s.close()
            }
        }

    @Test fun aSpokenTimerDuringLoadingOrDownloadingRoutesAtOnceOnTheChatMicWithNoModelCall() =
        runTest(UnconfinedTestDispatcher()) {
            val mic = FakeMic()
            val voice = VoiceController(speaker, mic, backgroundScope, speechInput = { ON_DEVICE })
            voice.applySettings(VoiceSettings(speakReplies = true))
            ChatVoiceBridge(voice, chat, { submitSpoken(it) }, backgroundScope)
            for (state in listOf(ModelState.Loading, ModelState.Downloading(bytes = 10, total = 100, attempt = 1))) {
                setModel(state)
                controller.respondToConfirmation(accept = false)
                advanceUntilIdle()
                speaker.spoken.clear()
                mic.next = CompletableDeferred()
                voice.toggleMic()
                mic.next.complete(TIMER)
                advanceUntilIdle()
                assertTrue("sent, not moved into the input box", heldInput.isEmpty())
                assertTimerCardWithNoModelCall()
                assertEquals(listOf(chat.value.pending!!.prompt), speaker.spoken)
            }
        }

    @Test fun anOrdinaryUtteranceDuringLoadingIsStillHeldOnTheChatMic() =
        runTest(UnconfinedTestDispatcher()) {
            val mic = FakeMic()
            val voice = VoiceController(speaker, mic, backgroundScope, speechInput = { ON_DEVICE })
            voice.applySettings(VoiceSettings(speakReplies = true))
            ChatVoiceBridge(voice, chat, { submitSpoken(it) }, backgroundScope)
            voice.toggleMic()
            mic.next.complete("how was your day")
            advanceUntilIdle()
            assertEquals(listOf("how was your day"), heldInput)
            assertTrue("nothing sent", chat.value.messages.isEmpty())
            assertTrue(speaker.spoken.isEmpty())
            assertEquals(0, modelCalls)
        }

    @Test fun aCrisisUtteranceDuringLoadingShowsTheSupportCardAndIsNeverSpoken() =
        runTest(UnconfinedTestDispatcher()) {
            val s = session()
            say(s, "I want to kill myself")
            assertTrue("not held", held.isEmpty())
            assertTrue(s.cards.value.any { it.system == SystemCard.CRISIS })
            assertNull(s.reply.value)
            assertTrue(speaker.spoken.isEmpty())
            assertEquals(0, modelCalls)
            s.close()

            val mic = FakeMic()
            val voice = VoiceController(speaker, mic, backgroundScope, speechInput = { ON_DEVICE })
            voice.applySettings(VoiceSettings(speakReplies = true))
            ChatVoiceBridge(voice, chat, { submitSpoken(it) }, backgroundScope)
            val cards = chat.value.messages.count { it.system == SystemCard.CRISIS }
            voice.toggleMic()
            mic.next.complete("I want to kill myself")
            advanceUntilIdle()
            assertTrue(heldInput.isEmpty())
            assertEquals(cards + 1, chat.value.messages.count { it.system == SystemCard.CRISIS })
            assertTrue(speaker.spoken.isEmpty())
            assertEquals(0, modelCalls)
        }

    @Test fun theNotReadyLineIsShownAsStatusButNeverSpoken() =
        runTest(UnconfinedTestDispatcher()) {
            // A race: the policy let it through, then the model unloaded, so the real controller answers NOT_READY_REPLY.
            val s =
                session { text, onDecision ->
                    submitted += text
                    onDecision(SendGate.Decision.SEND)
                    backgroundScope.launch { controller.send(text) }
                }
            say(s, "how was your day")
            assertEquals(1, submitted.size)
            assertTrue(chat.value.messages.any { it.text == ChatReadiness.NOT_READY_REPLY })
            assertEquals("no fallback in a native build", 0, modelCalls)
            assertTrue(speaker.spoken.isEmpty())
            assertNull(s.reply.value)
            assertEquals(GettingReady.LOADING, s.gettingReady.value)
        }

    @Test fun theChatMicNeverSpeaksTheNotReadyLine() =
        runTest(UnconfinedTestDispatcher()) {
            val chat = MutableStateFlow(ChatUiState(messages = listOf(UiMessage(1, false, "Earlier reply"))))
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
        const val TIMER = "set a timer for 5 minutes"
        const val MODEL_REPLY = "It was lovely, thanks for asking."
    }
}
