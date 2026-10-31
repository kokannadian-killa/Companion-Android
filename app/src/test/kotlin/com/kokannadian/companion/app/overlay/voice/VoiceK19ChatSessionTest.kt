package com.kokannadian.companion.app.overlay.voice

import android.app.Application
import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.chat.ChatSession
import com.kokannadian.companion.app.chat.ChatViewModel
import com.kokannadian.companion.app.chat.ChatVoiceBridge
import com.kokannadian.companion.app.chat.GettingReady
import com.kokannadian.companion.app.onboarding.OnboardingPrefs
import com.kokannadian.companion.app.safety.SafetyPrefs
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.SystemCard
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.ModelState
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.voice.SpeechRecognizer
import com.kokannadian.companion.core.voice.SpeechSynthesizer
import com.kokannadian.companion.voice.PushToTalkRecognizer
import com.kokannadian.companion.voice.RecognizerAvailability
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.VoiceSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.Duration

/**
 * K19 (#139) on the real voice path: the process-wide [ChatSession] of a native build (CHAT_NATIVE on, no model loaded,
 * so [ChatReadiness.NOT_READY]) with its real ChatController, ToolRegistry (ActionTools) and ChatSubmitPolicy.
 *
 * - Push-to-talk: [PushToTalkSession] with the same `submit` lambda PushToTalkActivity passes
 *   (`chat.submit(text, onDecision = onDecision)`) and the session's real readiness.
 * - Chat mic: [ChatVoiceBridge] sending to [ChatViewModel]'s own `submitSpoken`, as ChatViewModel wires it.
 *
 * A spoken "set a timer for 5 minutes" while the model is loading or downloading routes straight to the start_timer
 * approval card; the model is never asked (in a native build with no model, any model call answers
 * [ChatReadiness.NOT_READY_REPLY], so that bubble never appearing means 0 model calls). An ordinary utterance is still
 * held, and a crisis utterance shows the support card and is never spoken.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceK19ChatSessionTest {
    private class FakePushToTalk : PushToTalkRecognizer {
        var heard: String? = null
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

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val speaker = FakeSpeaker()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val held = mutableListOf<String>()
    private val viewModels = ViewModelStore()
    private val session get() = ChatSession.get(app)

    @Before fun setUp() {
        // A fresh native-build session: no model is downloaded here, so it is NOT_READY, as while loading/downloading.
        for (c in listOf(ChatSession::class.java, SafetyPrefs::class.java)) {
            c.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        }
        ChatSession.nativeOverrideForTests = true
        // ChatSession's init adds its ON_START observer before `resume` is set; built while the process is already
        // STARTED (left so by an earlier Robolectric test), that observer fires at once and hits a null `resume`.
        // Build it stopped, then put the process back as it was.
        val life = ProcessLifecycleOwner.get().lifecycle as LifecycleRegistry
        val wasStarted = life.currentState.isAtLeast(Lifecycle.State.STARTED)
        if (wasStarted) life.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        session.controller // build it now
        if (wasStarted) life.handleLifecycleEvent(Lifecycle.Event.ON_START)
        SafetyPrefs.get(app).apply {
            ageConfirmedAdult = true
            confirmedOn = "2026-10-29"
            noticeAcknowledged = true
        }
        OnboardingPrefs(app).done = true
        settle()
    }

    @After fun tearDown() {
        viewModels.clear() // the view model's own voice and coroutines stop, as when its screen closes
        scope.cancel()
        settle()
        ChatSession.nativeOverrideForTests = null
    }

    /**
     * Runs the main looper (her reaction delay, the reply) until [done], for up to 10 s of real time: the send gate
     * reads the entitlement from DataStore on its own IO thread (release builds enforce licensing), so virtual time
     * alone doesn't wait for it.
     */
    private fun settle(done: () -> Boolean = { true }) {
        val end = System.currentTimeMillis() + if (done()) 0 else 10_000
        repeat(40) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)) }
        while (!done() && System.currentTimeMillis() < end) {
            Thread.sleep(20)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250))
        }
        repeat(20) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)) }
    }

    private fun messages(): List<UiMessage> = session.controller.state.value.messages

    private fun assertNoModelCall() = assertTrue("the model was never asked", messages().none { it.text == ChatReadiness.NOT_READY_REPLY })

    private fun assertTimerCard() {
        val pending = session.controller.state.value.pending
        assertTrue("$pending ${messages()}", pending is PendingAction.Confirm)
        pending as PendingAction.Confirm
        assertEquals(ToolNames.START_TIMER, pending.toolName)
        assertEquals(300, JSONObject(pending.argsJson).getInt("seconds"))
    }

    /** PushToTalkActivity's wiring, with a fake recognizer and the chat card's step for [model]. */
    private fun pushToTalk(
        model: ModelState,
        recognizer: FakePushToTalk,
    ): PushToTalkSession {
        val voice =
            VoiceController(speaker, recognizer, scope, hasMicPermission = { true }, speechInput = { ON_DEVICE })
                .also { it.applySettings(VoiceSettings(speakReplies = true)) }
        val chat = session
        assertEquals(ChatReadiness.NOT_READY, chat.readiness.value)
        return PushToTalkSession(
            voice = voice,
            chat = chat.controller.state,
            submit = { text, onDecision -> chat.submit(text, onDecision = onDecision) },
            hasMicPermission = { true },
            requestMicPermission = {},
            scope = scope,
            gatePassed = { PushToTalkGate.passed(app) },
            onGateRequired = {},
            modelStatus = MutableStateFlow(GettingReady.of(chat.readiness.value, model)),
            onHeld = { text ->
                held += text
                chat.heldSpoken.value = text
            },
        )
    }

    private fun PushToTalkSession.say(
        recognizer: FakePushToTalk,
        text: String,
    ) {
        recognizer.heard = text
        press()
        release()
        settle { state.value != PushToTalkState.THINKING }
    }

    /** ChatViewModel's wiring: the bridge sends to the view model's own submitSpoken. */
    private fun chatMic(): Pair<ChatViewModel, (String) -> Unit> {
        val vm = ViewModelProvider(viewModels, ViewModelProvider.AndroidViewModelFactory.getInstance(app))[ChatViewModel::class.java]
        settle()
        val submitSpoken = ChatViewModel::class.java.getDeclaredMethod("submitSpoken", String::class.java).apply { isAccessible = true }
        val mic = FakeMic()
        val voice =
            VoiceController(speaker, mic, scope, hasMicPermission = { true }, speechInput = { ON_DEVICE })
                .also { it.applySettings(VoiceSettings(speakReplies = true)) }
        ChatVoiceBridge(voice, session.controller.state, { submitSpoken.invoke(vm, it) }, scope)
        settle()
        speaker.spoken.clear() // the greeting, if any
        return vm to { text: String ->
            mic.next = CompletableDeferred()
            voice.toggleMic()
            val before = messages().size
            mic.next.complete(text)
            settle { vm.heldInput.value != null || messages().size > before }
        }
    }

    private fun pttTimerRoutesAtOnce(model: ModelState) {
        val recognizer = FakePushToTalk()
        val s = pushToTalk(model, recognizer)
        s.say(recognizer, TIMER)
        assertTrue("not held", held.isEmpty())
        assertNull("no getting-ready status: it was sent", s.gettingReady.value)
        assertTrue(messages().toString(), messages().any { it.fromUser && it.text == TIMER })
        assertTimerCard()
        assertNoModelCall()
        val prompt =
            session.controller.state.value.pending!!
                .prompt
        assertEquals("the card's own prompt is shown, and Open chat", "$prompt\n${PushToTalkSession.CARD_WAITING}", s.reply.value)
        assertTrue(s.openChatSuggested.value)
        assertEquals(listOf(prompt), speaker.spoken)
        s.close()
    }

    @Test fun pushToTalkTimerDuringLoadingRoutesToTheTimerCardWithNoModelCall() = pttTimerRoutesAtOnce(ModelState.Loading)

    @Test fun pushToTalkTimerDuringDownloadingRoutesToTheTimerCardWithNoModelCall() =
        pttTimerRoutesAtOnce(ModelState.Downloading(bytes = 10, total = 100, attempt = 1))

    @Test fun chatMicTimerDuringLoadingOrDownloadingRoutesToTheTimerCardWithNoModelCall() {
        // The chat card shows either step; the session's readiness (what ChatSubmitPolicy reads) is NOT_READY for both.
        for (model in listOf(ModelState.Loading, ModelState.Downloading(bytes = 10, total = 100, attempt = 1))) {
            assertTrue(GettingReady.of(session.readiness.value, model) in listOf(GettingReady.LOADING, GettingReady.DOWNLOADING))
        }
        val (vm, speak) = chatMic()
        speak(TIMER)
        assertNull("sent, not moved into the input box", vm.heldInput.value)
        assertTrue(messages().toString(), messages().any { it.fromUser && it.text == TIMER })
        assertTimerCard()
        assertNoModelCall()
        assertEquals(
            listOf(
                session.controller.state.value.pending!!
                    .prompt,
            ),
            speaker.spoken,
        )
    }

    @Test fun anOrdinaryUtteranceIsStillHeldOnBothPaths() {
        val recognizer = FakePushToTalk()
        val s = pushToTalk(ModelState.Loading, recognizer)
        val before = messages()
        s.say(recognizer, ORDINARY)
        assertEquals(listOf(ORDINARY), held)
        assertEquals(ORDINARY, session.heldSpoken.value)
        assertEquals(GettingReady.LOADING, s.gettingReady.value)
        assertEquals("nothing sent", before, messages())
        s.close()

        val (vm, speak) = chatMic()
        val before2 = messages()
        speak(ORDINARY)
        assertEquals("moved into the input box", ORDINARY, vm.heldInput.value)
        assertEquals(before2, messages())
        assertNull(session.controller.state.value.pending)
        assertTrue(speaker.spoken.isEmpty())
    }

    @Test fun aCrisisUtteranceShowsTheSupportCardAndIsNeverSpokenOnBothPaths() {
        val recognizer = FakePushToTalk()
        val s = pushToTalk(ModelState.Loading, recognizer)
        s.say(recognizer, CRISIS)
        assertTrue("not held", held.isEmpty())
        assertTrue(s.cards.value.any { it.system == SystemCard.CRISIS })
        assertTrue(messages().any { it.system == SystemCard.CRISIS })
        assertNull(s.reply.value)
        assertTrue(speaker.spoken.isEmpty())
        assertNoModelCall()
        s.close()

        val (vm, speak) = chatMic()
        val crisisCards = messages().count { it.system == SystemCard.CRISIS }
        speak(CRISIS)
        assertNull(vm.heldInput.value)
        assertEquals(crisisCards + 1, messages().count { it.system == SystemCard.CRISIS })
        assertTrue(speaker.spoken.isEmpty())
        assertNoModelCall()
    }

    @Test fun theTestUsesTheSameWiringAsTheActivityAndTheViewModel() {
        val main = File("src/main/kotlin/com/kokannadian/companion/app")
        val activity = File(main, "overlay/voice/PushToTalkActivity.kt").readText()
        assertTrue(activity.contains("submit = { text, onDecision -> chat.submit(text, onDecision = onDecision) }"))
        assertTrue(activity.contains("combine(chat.readiness, chat.model.state) { r, m -> GettingReady.of(r, m) }"))
        val vm = File(main, "chat/ChatViewModel.kt").readText()
        assertTrue(vm.contains("ChatVoiceBridge(controller, state, ::submitSpoken, viewModelScope)"))
    }

    private companion object {
        val ON_DEVICE = RecognizerAvailability.ON_DEVICE_ONLY
        const val TIMER = "set a timer for 5 minutes"
        const val ORDINARY = "how was your day"
        const val CRISIS = "I want to kill myself"
    }
}
