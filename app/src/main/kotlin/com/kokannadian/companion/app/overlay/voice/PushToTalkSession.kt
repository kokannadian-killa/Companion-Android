package com.kokannadian.companion.app.overlay.voice

import com.kokannadian.companion.app.chat.GettingReady
import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.chat.SystemCard
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.voice.MicState
import com.kokannadian.companion.voice.MicUnavailableReason
import com.kokannadian.companion.voice.SpeechOutputUnavailable
import com.kokannadian.companion.voice.VoiceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Where push-to-talk on [PushToTalkActivity] is (docs/VOICE.md, "Overlay push-to-talk"). */
enum class PushToTalkState {
    /** Nothing in progress. */
    IDLE,

    /** The user is holding the button: mic open. */
    LISTENING,

    /** Released: waiting for the transcript, the send gate, then Maya's reply. */
    THINKING,

    /** Reply shown, and spoken if "Speak replies" is on. */
    REPLYING,
}

/**
 * Hold-to-talk behind [PushToTalkActivity]. The activity calls [press] / [release] from its big button, [cancel]
 * from Cancel, a drag off the button or onStop. That's the only way the mic opens, and only while the activity is
 * visible.
 *
 * Guarantees (PushToTalkSessionTest):
 * - The mic opens only from [press]. Nothing restarts it, including a reply or a permission grant.
 * - No mic permission: the mic doesn't open and [requestMicPermission] asks (the activity's system prompt).
 * - Recognizer unavailable (e.g. no on-device recognizer and online recognition off): nothing listens; [notice] explains.
 * - No microphone on the device ([noMicrophone], K26): nothing listens and RECORD_AUDIO is never requested; [notice]
 *   says so from the start and [openChatSuggested] offers typing in chat instead.
 * - Every transcript goes through [submit] (`ChatSession.submit`), so the send gate counts it and PAYWALL sends nothing.
 * - Model not loaded (native build, #126): listening stays on and the transcript still goes to [submit], exactly like
 *   typed text, so the same policy decides: a crisis transcript is never held (its card shows), a tool command the
 *   offline path handles (K19, #139) routes at once without the model. Anything else comes back MODEL_NOT_READY and is
 *   **held, like typed text**: nothing is sent or spoken, [onHeld] moves it into the chat's input box, and
 *   [gettingReady] gives the chat card's own status (checking, download progress, loading, a failure and its retry)
 *   until the model is ready. It is never sent later on its own (the text box doesn't send itself either).
 * - Only the companion's finished words are spoken: never a partial stream, "Thinking…", a status line or the
 *   not-ready reply ([ChatReadiness.NOT_READY_REPLY], shown as text only).
 * - A transcript is never sent while an approval card is pending; cards stay tap-only in chat.
 * - [cancel] sends nothing that wasn't sent yet, and a later reply isn't shown or spoken here.
 * - STORE.md §6.3 R5/R6: nothing listens or sends unless [gatePassed] (the main chat's age + AI-notice gate, plus
 *   onboarding); otherwise [onGateRequired] sends the user to onboarding.
 * - System cards (the crisis card, the AI notice) appear in [cards], drawn as cards by the activity, and are never
 *   spoken: a crisis card ends the turn with no TTS at all.
 */
class PushToTalkSession(
    private val voice: VoiceController,
    private val chat: StateFlow<ChatUiState>,
    private val submit: (String, (SendGate.Decision) -> Unit) -> Unit,
    private val hasMicPermission: () -> Boolean,
    private val requestMicPermission: () -> Unit,
    private val scope: CoroutineScope,
    /** The main chat's gate (PushToTalkGate): age confirmed, AI notice acknowledged, onboarding done. */
    private val gatePassed: () -> Boolean,
    /** Not passed: the activity opens onboarding and closes. */
    private val onGateRequired: () -> Unit,
    private val noTranscriptGraceMillis: Long = NO_TRANSCRIPT_GRACE_MILLIS,
    /** The chat card's step ([GettingReady.of] of the chat's readiness and model state); null once the model answers. */
    private val modelStatus: StateFlow<GettingReady?> = MutableStateFlow(null),
    /** A held transcript: the activity puts it in the chat's input box (ChatSession.heldSpoken) and opens the card. */
    private val onHeld: (String) -> Unit = {},
) : AutoCloseable {
    private val _state = MutableStateFlow(PushToTalkState.IDLE)
    val state: StateFlow<PushToTalkState> = _state.asStateFlow()

    /**
     * The device has no microphone (K26). The screen hides the hold button and offers Open chat instead; [notice]
     * starts on [MicUnavailableReason.NO_MICROPHONE]'s line and [press] never opens the mic or asks for RECORD_AUDIO.
     */
    val noMicrophone: Boolean = !voice.hasMicrophone

    private val _notice = MutableStateFlow(if (noMicrophone) MicUnavailableReason.NO_MICROPHONE.userMessage else null)

    /** One of the companion-object lines (or a `MicUnavailableReason` message) to show, or null. */
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private val _speechNotice = MutableStateFlow<SpeechOutputUnavailable?>(null)

    /**
     * Why the reply is shown as text only: it would have been read aloud but the phone has no working speech engine
     * ([VoiceController.speechNotices]). Cleared on the next press and once voice works again.
     */
    val speechNotice: StateFlow<SpeechOutputUnavailable?> = _speechNotice.asStateFlow()

    private val _reply = MutableStateFlow<String?>(null)

    /** Maya's last reply (plus [CARD_WAITING] if it made a card), or null. */
    val reply: StateFlow<String?> = _reply.asStateFlow()

    private val _permissionBlocked = MutableStateFlow(false)

    /** The user chose "Don't ask again": only App info can turn the mic on (the activity shows that button). */
    val permissionBlocked: StateFlow<Boolean> = _permissionBlocked.asStateFlow()

    private val _openChatSuggested = MutableStateFlow(noMicrophone)

    /** A card is waiting or the free messages are used up: the activity offers "Open chat". */
    val openChatSuggested: StateFlow<Boolean> = _openChatSuggested.asStateFlow()

    private val _cards = MutableStateFlow<List<UiMessage>>(emptyList())

    /**
     * System cards ([UiMessage.system]) from this screen's turns: the AI notice and the crisis card. Shown as cards with
     * their buttons, never as Maya's reply and never spoken. Crisis cards stay until the screen closes.
     */
    val cards: StateFlow<List<UiMessage>> = _cards.asStateFlow()

    val partialTranscript: StateFlow<String> get() = voice.partialTranscript

    private val _gettingReady = MutableStateFlow<GettingReady?>(null)

    /**
     * After a held turn: the chat card's current step, shown with its own copy (GettingReadyCopy) and, for a failed
     * load, its Try again. Follows the model live (download progress) and clears once the model is ready.
     */
    val gettingReady: StateFlow<GettingReady?> = _gettingReady.asStateFlow()

    private var heardTranscript = false

    /** The newest chat message id when this turn was sent; replies and cards come after it. */
    private var sentAfterId = Long.MIN_VALUE
    private var replyJob: Job? = null
    private var graceJob: Job? = null
    private val jobs = mutableListOf<Job>()

    init {
        jobs += scope.launch { voice.transcripts.collect(::onTranscript) }
        jobs += scope.launch { voice.micState.collect(::onMicState) }
        jobs += scope.launch { voice.speechNotices.collect { _speechNotice.value = it } }
        jobs += scope.launch { voice.speechUnavailable.collect { if (it == null) _speechNotice.value = null } }
        jobs += scope.launch { chat.collect(::onChat) }
        jobs += scope.launch { modelStatus.collect { step -> _gettingReady.update { held -> if (held == null) null else step } } }
    }

    /** Finger down on the button. */
    fun press() {
        if (!gatePassed()) {
            onGateRequired() // R5/R6: no mic, no recording, no submit before the gate
            return
        }
        if (noMicrophone) {
            _notice.value = MicUnavailableReason.NO_MICROPHONE.userMessage // nothing to listen with: no mic, no prompt
            _openChatSuggested.value = true
            return
        }
        when (_state.value) {
            PushToTalkState.IDLE -> Unit
            PushToTalkState.REPLYING -> stopReply() // barge-in
            else -> return
        }
        _notice.value = null
        _speechNotice.value = null
        _reply.value = null
        _gettingReady.value = null
        _openChatSuggested.value = false
        voice.refreshSpeechInput()
        voice.micUnavailableReason.value?.let { reason ->
            _notice.value = reason.userMessage
            return
        }
        if (!hasMicPermission()) {
            askForPermission()
            return
        }
        heardTranscript = false
        voice.startPushToTalk()
        when (voice.micState.value) {
            MicState.LISTENING -> _state.value = PushToTalkState.LISTENING
            MicState.NEEDS_PERMISSION -> askForPermission()
            else -> _notice.value = voice.micUnavailableReason.value?.userMessage
        }
    }

    /** Finger up on the button: stop listening and send what was heard. */
    fun release() {
        if (_state.value != PushToTalkState.LISTENING) return
        _state.value = PushToTalkState.THINKING
        voice.stopPushToTalk()
        if (voice.micState.value != MicState.LISTENING) onMicState(voice.micState.value)
    }

    /** Cancel, a drag off the button, or the activity going away: drop it and send nothing. */
    fun cancel() {
        when (_state.value) {
            PushToTalkState.LISTENING -> {
                voice.cancelPushToTalk()
                toIdle()
            }
            PushToTalkState.THINKING -> {
                // Not sent yet: dropped. Already sent: it stays in chat, but the reply isn't shown or spoken here.
                graceJob?.cancel()
                toIdle()
            }
            PushToTalkState.REPLYING -> stopReply()
            PushToTalkState.IDLE -> Unit
        }
    }

    /** From the activity's RECORD_AUDIO request. Granting never starts listening: the user holds the button again. */
    fun onMicPermissionResult(
        granted: Boolean,
        canAskAgain: Boolean,
    ) {
        voice.onMicPermissionResultWithoutListening(granted)
        _permissionBlocked.value = !granted && !canAskAgain
        _notice.value =
            when {
                granted -> PERMISSION_GRANTED
                canAskAgain -> NEEDS_PERMISSION
                else -> PERMISSION_BLOCKED
            }
    }

    override fun close() {
        cancel()
        jobs.forEach(Job::cancel)
        graceJob?.cancel()
        replyJob?.cancel()
    }

    private fun askForPermission() {
        _notice.value = NEEDS_PERMISSION
        requestMicPermission()
    }

    private fun onMicState(mic: MicState) {
        if (mic == MicState.LISTENING) return
        val s = _state.value
        if (s != PushToTalkState.LISTENING && s != PushToTalkState.THINKING) return
        if (mic == MicState.NEEDS_PERMISSION) {
            toIdle()
            askForPermission()
            return
        }
        if (s == PushToTalkState.LISTENING) _state.value = PushToTalkState.THINKING // closed by itself (timeout, error)
        if (heardTranscript) return
        graceJob?.cancel()
        graceJob =
            scope.launch {
                delay(noTranscriptGraceMillis) // the transcript is emitted just before the mic state changes
                if (!heardTranscript && _state.value == PushToTalkState.THINKING) {
                    toIdle()
                    _notice.value = DIDNT_CATCH
                }
            }
    }

    private fun onTranscript(text: String) {
        val s = _state.value
        if (s != PushToTalkState.LISTENING && s != PushToTalkState.THINKING) return
        heardTranscript = true
        graceJob?.cancel()
        if (!gatePassed()) {
            toIdle()
            onGateRequired()
            return
        }
        if (chat.value.pending != null) {
            // Never let speech answer a card: it stays tap-only in chat.
            toIdle()
            _notice.value = CARD_WAITING
            _openChatSuggested.value = true
            return
        }
        _state.value = PushToTalkState.THINKING
        sentAfterId = chat.value.messages.maxOfOrNull { it.id } ?: Long.MIN_VALUE
        _cards.value = _cards.value.filter { it.system == SystemCard.CRISIS }
        submit(text) { decision ->
            when (decision) {
                SendGate.Decision.SEND -> Unit
                SendGate.Decision.PAYWALL -> {
                    toIdle()
                    _notice.value = PAYWALL
                    _openChatSuggested.value = true
                }
                // Native build, model not loaded: nothing was sent (Echo never answers). Held like typed text.
                SendGate.Decision.MODEL_NOT_READY -> hold(text)
            }
        }
    }

    private fun onChat(state: ChatUiState) {
        if (_state.value != PushToTalkState.THINKING || !heardTranscript) return
        val turn = state.messages.filter { it.id > sentAfterId }
        val newCards = turn.filter { it.system != null && _cards.value.none { c -> c.id == it.id } }
        if (newCards.isNotEmpty()) _cards.value += newCards
        if (state.busy) return
        if (turn.any { it.system == SystemCard.CRISIS }) {
            // R10: the crisis card replaces the reply. Shown as a card with its call/text buttons; nothing is spoken.
            sentAfterId = turn.maxOf { it.id }
            _reply.value = null
            toIdle()
            return
        }
        // An approval / permission prompt has no bubble (it is shown only on the chat's card): use the card's prompt.
        val bubble = turn.lastOrNull { it.isCompanionReply() }
        if (bubble?.text == ChatReadiness.NOT_READY_REPLY) {
            // The model unloaded between the check and the reply: show the card's status, never speak the not-ready line.
            sentAfterId = bubble.id
            showGettingReady()
            return
        }
        val text = bubble?.text ?: state.pending?.displayPrompt ?: return
        bubble?.let { sentAfterId = it.id }
        _state.value = PushToTalkState.REPLYING
        _reply.value = if (state.pending != null) "$text\n$CARD_WAITING" else text
        _openChatSuggested.value = state.pending != null
        replyJob =
            scope.launch {
                voice.sayReply(text) // respects "Speak replies"
                if (_state.value == PushToTalkState.REPLYING) toIdle()
            }
    }

    private fun hold(text: String) {
        onHeld(text)
        showGettingReady()
    }

    private fun showGettingReady() {
        toIdle()
        val step = modelStatus.value
        _gettingReady.value = step
        // No step (shouldn't happen: NOT_READY always has one): the plain line, so it never sits silent.
        _notice.value = if (step == null) MODEL_NOT_READY else null
        _openChatSuggested.value = true
    }

    private fun stopReply() {
        replyJob?.cancel()
        voice.stopSpeaking()
        toIdle()
    }

    private fun toIdle() {
        _state.value = PushToTalkState.IDLE
    }

    /** Maya's own finished words: not a system card, a centred note or a hidden line. */
    private fun UiMessage.isCompanionReply() = !fromUser && !streaming && system == null && !note && !hidden

    companion object {
        const val NO_TRANSCRIPT_GRACE_MILLIS = 400L

        /** The screen title for the active companion (their chosen name), e.g. "Talk to Juno". */
        fun title(companionName: String): String = "Talk to ${companionName.trim().ifEmpty { "your companion" }}"

        const val HOLD_TO_TALK = "Hold to talk"

        /** TalkBack's tap action on the hold button while listening: a double tap there stops and sends. */
        const val STOP_AND_SEND = "Stop and send"
        const val LISTENING = "Listening… let go when you're done."
        const val THINKING = "Thinking…"
        const val CANCEL = "Cancel"
        const val OPEN_CHAT = "Open chat"
        const val OPEN_APP_INFO = "Open App info"
        const val NEEDS_PERMISSION = "I need the microphone to hear you. Tap Allow, then hold the button and talk."
        const val PERMISSION_GRANTED = "Thanks! Now hold the button and talk."
        const val PERMISSION_BLOCKED = "The microphone is off for this app. Turn it on in App info › Permissions, then come back."
        const val PAYWALL = "You've used your free messages. Open the app to unlock more."
        const val DIDNT_CATCH = "I didn't catch that. Hold the button and try again?"
        const val CARD_WAITING = "Open chat to see the card."
        const val MODEL_NOT_READY = "I can't reply yet: my chat model isn't ready on your phone. Nothing was sent. Open chat to set it up."
    }
}
