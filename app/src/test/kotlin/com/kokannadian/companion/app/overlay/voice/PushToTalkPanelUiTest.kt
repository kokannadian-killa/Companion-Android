package com.kokannadian.companion.app.overlay.voice

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
import com.kokannadian.companion.app.chat.GettingReady
import com.kokannadian.companion.app.chat.GettingReadyCopy
import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.chat.llm.ModelState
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
import kotlinx.coroutines.flow.update
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/**
 * The push-to-talk panel on screen (PushToTalkActivity's [PushToTalkScreen]), drawn by Compose under Robolectric and
 * driven through the real [PushToTalkSession] and [VoiceController] with a fake recognizer, speaker and submit.
 * Covers the idle, listening, held-while-loading and stopped-on-new-send states, the TalkBack semantics of the controls
 * (role, label, tap action) and a touch target of at least 48dp for hold-to-talk, Try again, Open chat and Cancel.
 * The session's rules themselves are in PushToTalkSessionTest and VoiceWhileModelLoadingTest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h728dp")
class PushToTalkPanelUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Listens until let go ([stopListening]) or cancelled, then hears [heard]. */
    private class FakeRecognizer : PushToTalkRecognizer {
        var heard: String = "how was your day"
        var listens = 0
        private var current: CompletableDeferred<String?>? = null
        override val partialTranscript: StateFlow<String> = MutableStateFlow("")
        val open get() = current?.isActive == true

        override suspend fun listenOnce(): String? {
            listens++
            return CompletableDeferred<String?>().also { current = it }.await()
        }

        override fun stopListening() {
            current?.complete(heard)
        }

        override fun cancel() {
            current?.complete(null)
        }
    }

    /** Keeps talking until [stop] (or [finish]), like a long reply being read out. */
    private class FakeSpeaker : SpeechSynthesizer {
        val spoken = mutableListOf<String>()
        var stops = 0
        private var current: CompletableDeferred<Unit>? = null
        val talking get() = current?.isActive == true

        override suspend fun speak(text: String) {
            spoken += text
            CompletableDeferred<Unit>().also { current = it }.await()
        }

        override fun stop() {
            stops++
            current?.complete(Unit)
        }
    }

    private val recognizer = FakeRecognizer()
    private val speaker = FakeSpeaker()
    private val chat = MutableStateFlow(ChatUiState(messages = listOf(UiMessage(1, false, "Earlier reply"))))
    private val model = MutableStateFlow<ModelState>(ModelState.Ready)
    private val status = MutableStateFlow<GettingReady?>(null)
    private var decision = SendGate.Decision.SEND
    private val sent = mutableListOf<String>()
    private val held = mutableListOf<String>()
    private var retries = 0
    private var openChats = 0
    private var cancels = 0
    private var session: PushToTalkSession? = null
    private var activity: ActivityController<ComponentActivity>? = null

    private fun reply(text: String) = "Reply to: $text"

    /** Stands in for ChatSession.submit: the decision first, then (on SEND) the user line and the companion's reply. */
    private fun submit(
        text: String,
        onDecision: (SendGate.Decision) -> Unit,
    ) {
        sent += text
        onDecision(decision)
        if (decision != SendGate.Decision.SEND) return
        chat.update { it.copy(messages = it.messages + UiMessage(it.messages.size + 1L, true, text)) }
        chat.update { it.copy(messages = it.messages + UiMessage(it.messages.size + 1L, false, reply(text))) }
    }

    private fun show(): PushToTalkSession {
        val voice =
            VoiceController(
                speaker,
                recognizer,
                scope,
                hasMicPermission = { true },
                speechInput = { RecognizerAvailability.ON_DEVICE_ONLY },
            ).also { it.applySettings(VoiceSettings(speakReplies = true)) }
        val s =
            PushToTalkSession(
                voice = voice,
                chat = chat,
                submit = ::submit,
                hasMicPermission = { true },
                requestMicPermission = {},
                scope = scope,
                gatePassed = { true },
                onGateRequired = {},
                modelStatus = status,
                onHeld = { held += it },
            ).also { session = it }
        val c = Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity = it }
        c.get().setContent {
            CompanionTheme(darkTheme = false) {
                Surface {
                    PushToTalkScreen(
                        s,
                        companionName = NAME,
                        model = model,
                        onRetryLoad = { retries++ },
                        onCancel = { cancels++ },
                        onOpenChat = { openChats++ },
                        onOpenAppInfo = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        return s
    }

    @After fun tearDown() {
        session?.close()
        scope.cancel()
        activity?.pause()?.stop()?.destroy()
    }

    private fun hold() = compose.onNodeWithTag(HOLD_TO_TALK_TAG)

    private fun pressHold() {
        hold().performTouchInput { down(center) }
        compose.waitForIdle()
    }

    private fun letGo() {
        hold().performTouchInput { up() }
        compose.waitForIdle()
    }

    private fun text(
        id: Int,
        vararg args: Any,
    ) = app.getString(id, *args)

    /** A TalkBack-usable control: one focusable node with the button role, a click action and at least 48x48dp. */
    private fun SemanticsNodeInteraction.assertAccessibleButton(): SemanticsNodeInteraction =
        assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHasClickAction()
            .assertWidthIsAtLeast(MIN_TOUCH)
            .assertHeightIsAtLeast(MIN_TOUCH)

    private fun clickLabel(node: SemanticsNodeInteraction): String? =
        node
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.OnClick)
            ?.label

    private fun liveRegion(node: SemanticsNodeInteraction): LiveRegionMode? =
        node.fetchSemanticsNode().config.getOrNull(SemanticsProperties.LiveRegion)

    @Test fun idleShowsTheTitleTheAiLabelAndALabelledHoldButton() {
        val s = show()
        assertEquals(PushToTalkState.IDLE, s.state.value)
        compose.onNodeWithText(PushToTalkSession.title(NAME)).assertIsDisplayed()
        compose
            .onNodeWithTag("ai-label")
            .assertIsDisplayed()
            .assertContentDescriptionEquals(text(R.string.companion_ai_label_description, NAME))
        // TalkBack reads one node: "Hold to talk, button", and a double tap starts listening.
        hold().assertIsDisplayed().assertTextEquals(PushToTalkSession.HOLD_TO_TALK).assertAccessibleButton()
        assertEquals(PushToTalkSession.HOLD_TO_TALK, clickLabel(hold()))
        compose.onNodeWithText(PushToTalkSession.CANCEL).assertAccessibleButton().performClick()
        assertEquals(1, cancels)
        compose.onNodeWithTag("ptt-getting-ready").assertDoesNotExist()
        compose.onNodeWithText(PushToTalkSession.OPEN_CHAT).assertDoesNotExist()
        compose.onNodeWithText(PushToTalkSession.LISTENING).assertDoesNotExist()
        assertEquals("nothing listens until the button is held", 0, recognizer.listens)
        assertTrue(speaker.spoken.isEmpty())
    }

    @Test fun holdingTheButtonListensAndLettingGoSendsAndShowsTheReply() {
        val s = show()
        pressHold()
        assertEquals(PushToTalkState.LISTENING, s.state.value)
        assertTrue("mic open only while held", recognizer.open)
        hold().assertTextEquals(PushToTalkSession.LISTENING).assertAccessibleButton()
        assertEquals("a double tap now sends", PushToTalkSession.STOP_AND_SEND, clickLabel(hold()))
        assertEquals("the partial transcript isn't announced into the open mic", null, liveRegion(compose.onNodeWithTag(PTT_STATUS_TAG)))
        // The status line under the title says it too (no partial transcript yet).
        compose.onAllNodesWithText(PushToTalkSession.LISTENING).assertCountEquals(2)
        assertTrue("nothing sent while still held", sent.isEmpty())

        letGo()
        assertEquals(listOf("how was your day"), sent)
        assertEquals(PushToTalkState.REPLYING, s.state.value)
        compose.onNodeWithText(reply("how was your day")).assertIsDisplayed()
        assertEquals(listOf(reply("how was your day")), speaker.spoken)
        hold().assertTextEquals(PushToTalkSession.HOLD_TO_TALK)
        assertEquals(PushToTalkSession.HOLD_TO_TALK, clickLabel(hold()))
        compose.onNodeWithText(PushToTalkSession.LISTENING).assertDoesNotExist()
        assertEquals("the reply is read by the voice, not announced twice", null, liveRegion(compose.onNodeWithTag(PTT_STATUS_TAG)))
    }

    @Test fun talkBackDoubleTapStartsListeningAndASecondOneSends() {
        val s = show()
        hold().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(PushToTalkState.LISTENING, s.state.value)
        hold().assertTextEquals(PushToTalkSession.LISTENING)
        // TalkBack says "Double-tap to stop and send", not "to hold to talk", since that's what the tap does now.
        assertEquals(PushToTalkSession.STOP_AND_SEND, clickLabel(hold()))
        hold().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("how was your day"), sent)
        compose.onNodeWithText(reply("how was your day")).assertIsDisplayed()
    }

    @Test fun heldWhileTheModelLoadsShowsTheCardStatusAndSpeaksNothing() {
        model.value = ModelState.Loading
        status.value = GettingReady.LOADING
        decision = SendGate.Decision.MODEL_NOT_READY
        val s = show()
        pressHold()
        letGo()
        assertEquals("still goes through the same policy as typed text", listOf("how was your day"), sent)
        assertEquals("held for the chat's input box", listOf("how was your day"), held)
        assertEquals(PushToTalkState.IDLE, s.state.value)

        compose.onNodeWithTag("ptt-getting-ready").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.model_ready_title, NAME)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.model_loading)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.model_ready_held, NAME)).assertIsDisplayed()
        assertEquals("TalkBack announces the held line", LiveRegionMode.Polite, liveRegion(compose.onNodeWithTag(PTT_HELD_TAG)))
        compose.onNodeWithText(PushToTalkSession.MODEL_NOT_READY).assertDoesNotExist()
        compose.onNodeWithTag("ptt-model-retry").assertDoesNotExist() // loading: nothing to retry
        compose.onNodeWithText(PushToTalkSession.OPEN_CHAT).assertAccessibleButton().performClick()
        assertEquals(1, openChats)
        hold().assertTextEquals(PushToTalkSession.HOLD_TO_TALK).assertAccessibleButton() // can still talk again
        assertTrue("no status or loading line is ever spoken", speaker.spoken.isEmpty())
    }

    @Test fun aFailedLoadShowsTryAgainAsAnAccessibleButtonAndReadyClearsTheStatus() {
        model.value = ModelState.Failed(ModelState.Reason.LOAD, "dlopen")
        status.value = GettingReady.FAILED_LOAD
        decision = SendGate.Decision.MODEL_NOT_READY
        show()
        pressHold()
        letGo()
        val failed = GettingReadyCopy.status(GettingReady.FAILED_LOAD, model.value, NAME).resolve(app)
        compose.onNodeWithText(failed).assertIsDisplayed()
        val retry = compose.onNodeWithTag("ptt-model-retry")
        retry.assertIsDisplayed().assertTextEquals(text(R.string.model_try_again)).assertAccessibleButton()
        retry.performClick()
        assertEquals(1, retries)

        // Try again reloads: the panel follows the model live, then the status goes away once it answers.
        model.value = ModelState.Loading
        status.value = GettingReady.LOADING
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.model_loading)).assertIsDisplayed()
        compose.onNodeWithTag("ptt-model-retry").assertDoesNotExist()
        model.value = ModelState.Ready
        status.value = null
        compose.waitForIdle()
        compose.onNodeWithTag("ptt-getting-ready").assertDoesNotExist()
        assertEquals("never sent later on its own", 1, sent.size)
        assertTrue(speaker.spoken.isEmpty())
    }

    @Test fun aNewSendStopsTheReplyBeingSpokenAndClearsItFromThePanel() {
        val s = show()
        pressHold()
        letGo()
        val first = reply("how was your day")
        compose.onNodeWithText(first).assertIsDisplayed()
        assertTrue("the first reply is still being read out", speaker.talking)

        // Holding again (barge-in) stops the voice at once and the old reply leaves the screen.
        recognizer.heard = "tell me a story"
        pressHold()
        assertEquals(PushToTalkState.LISTENING, s.state.value)
        assertTrue(speaker.stops >= 1)
        assertTrue(!speaker.talking)
        compose.onNodeWithText(first).assertDoesNotExist()
        hold().assertTextEquals(PushToTalkSession.LISTENING)

        letGo()
        val second = reply("tell me a story")
        assertEquals(listOf("how was your day", "tell me a story"), sent)
        compose.onNodeWithText(second).assertIsDisplayed()
        compose.onNodeWithText(first).assertDoesNotExist()
        assertEquals("the first reply isn't resumed", listOf(first, second), speaker.spoken)
        assertEquals(2, recognizer.listens)
    }

    @Test fun aNoticeIsAnnouncedByTalkBackAndTheButtonGoesBackToHoldToTalk() {
        decision = SendGate.Decision.PAYWALL
        val s = show()
        pressHold()
        letGo()
        assertEquals(PushToTalkState.IDLE, s.state.value)
        val status = compose.onNodeWithTag(PTT_STATUS_TAG)
        status.assertTextEquals(PushToTalkSession.PAYWALL)
        assertEquals(LiveRegionMode.Polite, liveRegion(status))
        assertEquals(PushToTalkSession.HOLD_TO_TALK, clickLabel(hold()))
        assertTrue("a notice is never spoken by the voice", speaker.spoken.isEmpty())
    }

    @Test fun everyClickableControlOnThePanelIsAtLeast48dp() {
        model.value = ModelState.Failed(ModelState.Reason.LOAD, "x")
        status.value = GettingReady.FAILED_LOAD
        decision = SendGate.Decision.MODEL_NOT_READY
        show()
        pressHold()
        letGo() // the busiest idle panel: hold, Try again, Open chat and Cancel all on screen
        val nodes = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertTrue("hold, Try again, Open chat, Cancel", nodes.size >= 4)
        val density = app.resources.displayMetrics.density
        for (n in nodes) {
            val w = n.boundsInRoot.width / density
            val h = n.boundsInRoot.height / density
            val label = n.config.getOrNull(SemanticsProperties.Text)?.joinToString() ?: n.config.toString()
            assertTrue("$label is ${w}x${h}dp", w >= MIN_TOUCH.value && h >= MIN_TOUCH.value)
        }
    }

    private companion object {
        const val NAME = "Maya"
        val MIN_TOUCH = 48.dp
    }
}
