package com.kokannadian.companion.app.overlay.voice

import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.voice.MicForeground
import com.kokannadian.companion.voice.MicState
import com.kokannadian.companion.voice.MicUnavailableReason
import com.kokannadian.companion.voice.VoiceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where overlay push-to-talk is (see docs/VOICE.md, "Overlay push-to-talk"). */
enum class OverlayVoiceState {
    /** Nothing in progress. */
    IDLE,

    /** Long-press seen; the microphone foreground service is starting. LISTENING pose, mic not open yet. */
    STARTING,

    /** Mic open (foreground service running). */
    LISTENING,

    /** Mic closed; waiting for the transcript, the send gate, then Maya's reply. */
    THINKING,

    /** Reply shown in the bubble and being spoken (if "Speak replies" is on). */
    REPLYING,
}

/** What tapping the bubble should do. The overlay owner performs it (e.g. `ChatLauncher.openChat`). */
enum class BubbleTap { NONE, OPEN_CHAT, OPEN_VOICE_SETTINGS }

/** The small speech bubble next to Maya: her reply, or a notice explaining why she didn't listen or send. */
data class OverlayBubble(
    val text: String,
    val isReply: Boolean,
    val onTap: BubbleTap,
)

/**
 * Push-to-talk from the home-screen overlay. Actions' overlay owns the window and touch code and only calls the four
 * `on…` hooks; this class decides whether the mic may open, runs the `microphone` foreground service ([foreground])
 * exactly while it is open, and sends the transcript through the shared chat gate ([submit] = `ChatSession.submit`).
 *
 * Guarantees (tested in OverlayVoiceSessionTest):
 * - The mic opens only from [onLongPressStart] while [overlayVisible] is true; nothing restarts it on its own.
 * - No mic permission: no service, no mic; [openMicPermission] runs (the overlay can't show the prompt).
 * - Recognizer unavailable (e.g. no on-device recognizer and online recognition off): no service, Maya explains.
 * - The service starts before the mic opens and stops as soon as the mic closes, for any reason.
 * - Every transcript goes through [submit], so the send gate counts it and PAYWALL sends nothing.
 * - Approval cards stay tap-only: with a card pending, a press doesn't listen and a transcript isn't sent.
 *
 * Call from the main thread. [close] when the overlay service is destroyed (it also closes nothing it doesn't own).
 */
class OverlayVoiceSession(
    private val voice: VoiceController,
    private val chat: StateFlow<ChatUiState>,
    private val submit: (String, (SendGate.Decision) -> Unit) -> Unit,
    private val foreground: MicForeground,
    private val hasMicPermission: () -> Boolean,
    private val openMicPermission: () -> Unit,
    private val overlayVisible: () -> Boolean,
    private val scope: CoroutineScope,
    private val noTranscriptGraceMillis: Long = NO_TRANSCRIPT_GRACE_MILLIS,
) : AutoCloseable {
    private val _state = MutableStateFlow(OverlayVoiceState.IDLE)
    val state: StateFlow<OverlayVoiceState> = _state.asStateFlow()

    private val _bubble = MutableStateFlow<OverlayBubble?>(null)

    /** The bubble to draw next to Maya, or null for none. Cleared by the next press or [dismissBubble]. */
    val bubble: StateFlow<OverlayBubble?> = _bubble.asStateFlow()

    private val _avatarOverride = MutableStateFlow<AvatarState?>(null)

    /** LISTENING from the long-press until the mic closes, TALKING while the reply is spoken; null = the overlay's pose. */
    val avatarOverride: StateFlow<AvatarState?> = _avatarOverride.asStateFlow()

    private var foregroundHeld = false
    private var releasedWhileStarting = false
    private var heardTranscript = false
    private var lastAssistantId: Long? = null
    private var startJob: Job? = null
    private var replyJob: Job? = null
    private var graceJob: Job? = null
    private val jobs = mutableListOf<Job>()

    init {
        jobs += scope.launch { voice.transcripts.collect(::onTranscript) }
        jobs += scope.launch { voice.micState.collect(::onMicState) }
        jobs += scope.launch { chat.collect(::onChat) }
        jobs += scope.launch { foreground.stopRequests.collect { onLongPressCancel() } }
        jobs += scope.launch { voice.isSpeaking.collect(::onSpeaking) }
    }

    /**
     * The long-press on Maya was recognised. Returns true if push-to-talk is handling this press (listening, or
     * showing why it can't); false if it ignored it (overlay not visible, or already busy).
     */
    fun onLongPressStart(): Boolean {
        if (!overlayVisible()) return false
        if (_state.value != OverlayVoiceState.IDLE && _state.value != OverlayVoiceState.REPLYING) return false
        // Barge-in: a new press stops the reply being spoken.
        replyJob?.cancel()
        voice.stopSpeaking()
        _bubble.value = null
        _state.value = OverlayVoiceState.IDLE
        if (chat.value.pending != null) {
            notice(CARD_PENDING, BubbleTap.OPEN_CHAT)
            return true
        }
        voice.refreshSpeechInput()
        voice.micUnavailableReason.value?.let { reason ->
            val tap = if (reason == MicUnavailableReason.ONLINE_RECOGNITION_OFF) BubbleTap.OPEN_VOICE_SETTINGS else BubbleTap.NONE
            notice(reason.userMessage, tap)
            return true
        }
        if (!hasMicPermission()) {
            needsPermission()
            return true
        }
        releasedWhileStarting = false
        heardTranscript = false
        _state.value = OverlayVoiceState.STARTING
        _avatarOverride.value = AvatarState.LISTENING
        foregroundHeld = true // from here on every exit path stops the service, even if start() is still running
        startJob =
            scope.launch {
                val started = foreground.start()
                when {
                    _state.value != OverlayVoiceState.STARTING -> releaseForeground() // cancelled or hidden meanwhile
                    !started -> {
                        releaseForeground()
                        toIdle()
                        notice(FOREGROUND_REFUSED, BubbleTap.OPEN_CHAT)
                    }
                    releasedWhileStarting -> {
                        // Let go before the mic opened: nothing was recorded.
                        releaseForeground()
                        toIdle()
                    }
                    !overlayVisible() -> {
                        releaseForeground()
                        toIdle()
                    }
                    else -> openMic()
                }
            }
        return true
    }

    /** The finger was lifted after the long-press: finish listening and send what was heard. */
    fun onLongPressEnd() {
        when (_state.value) {
            OverlayVoiceState.STARTING -> releasedWhileStarting = true
            OverlayVoiceState.LISTENING -> {
                _state.value = OverlayVoiceState.THINKING
                voice.stopPushToTalk()
                // Some recognizers close synchronously; don't rely on the collector to see it.
                if (voice.micState.value != MicState.LISTENING) onMicState(voice.micState.value)
            }
            else -> Unit
        }
    }

    /** ACTION_CANCEL, a drag, or the finger slid off: drop the press, send nothing. */
    fun onLongPressCancel() {
        when (_state.value) {
            OverlayVoiceState.STARTING -> {
                startJob?.cancel()
                releaseForeground()
                toIdle()
            }
            OverlayVoiceState.LISTENING -> {
                voice.cancelPushToTalk()
                releaseForeground()
                toIdle()
            }
            else -> Unit
        }
    }

    /** The overlay window was hidden or removed (or the screen went off): stop listening and talking. */
    fun onOverlayHidden() {
        onLongPressCancel()
        replyJob?.cancel()
        voice.stopSpeaking()
        _bubble.value = null
        if (_state.value == OverlayVoiceState.REPLYING) toIdle()
    }

    fun dismissBubble() {
        _bubble.value = null
    }

    override fun close() {
        onOverlayHidden()
        releaseForeground()
        jobs.forEach(Job::cancel)
        startJob?.cancel()
        graceJob?.cancel()
    }

    private fun openMic() {
        voice.startPushToTalk()
        if (voice.micState.value == MicState.LISTENING) {
            _state.value = OverlayVoiceState.LISTENING
            return
        }
        // The controller declined (permission revoked meanwhile, or the recognizer went away).
        releaseForeground()
        toIdle()
        when {
            voice.micState.value == MicState.NEEDS_PERMISSION -> needsPermission()
            else -> voice.micUnavailableReason.value?.let { notice(it.userMessage, BubbleTap.OPEN_VOICE_SETTINGS) }
        }
    }

    private fun onMicState(mic: MicState) {
        // STARTING: the mic isn't open yet (it is IDLE until openMic), so this isn't a close.
        if (mic == MicState.LISTENING || _state.value == OverlayVoiceState.STARTING) return
        // The mic is closed (released, cancelled, an error, or a timeout): the service goes right away.
        releaseForeground()
        when (_state.value) {
            OverlayVoiceState.LISTENING, OverlayVoiceState.THINKING -> {
                if (mic == MicState.NEEDS_PERMISSION) {
                    toIdle()
                    needsPermission()
                    return
                }
                if (_state.value == OverlayVoiceState.LISTENING) _state.value = OverlayVoiceState.THINKING
                if (!heardTranscript) {
                    graceJob?.cancel()
                    graceJob =
                        scope.launch {
                            delay(noTranscriptGraceMillis)
                            if (!heardTranscript && _state.value == OverlayVoiceState.THINKING) {
                                toIdle()
                                notice(DIDNT_CATCH, BubbleTap.NONE)
                            }
                        }
                }
            }
            else -> Unit
        }
    }

    private fun onTranscript(text: String) {
        if (_state.value != OverlayVoiceState.LISTENING && _state.value != OverlayVoiceState.THINKING) return
        heardTranscript = true
        graceJob?.cancel()
        releaseForeground() // a transcript means the mic is closed
        _state.value = OverlayVoiceState.THINKING
        _avatarOverride.value = null
        if (chat.value.pending != null) {
            // Never let a spoken "yes" answer a card the user can't see.
            toIdle()
            notice(CARD_PENDING, BubbleTap.OPEN_CHAT)
            return
        }
        lastAssistantId = chat.value.lastFinishedAssistant()?.id
        submit(text) { decision ->
            if (decision == SendGate.Decision.PAYWALL) {
                toIdle()
                notice(PAYWALL, BubbleTap.OPEN_CHAT)
            }
        }
    }

    private fun onChat(state: ChatUiState) {
        if (_state.value != OverlayVoiceState.THINKING || !heardTranscript) return
        val reply = state.lastFinishedAssistant() ?: return
        if (reply.id == lastAssistantId || state.busy) return
        lastAssistantId = reply.id
        val cardPending = state.pending != null
        val text = if (cardPending) "${reply.text}\n$CARD_PENDING" else reply.text
        _bubble.value = OverlayBubble(text, isReply = true, onTap = BubbleTap.OPEN_CHAT)
        _state.value = OverlayVoiceState.REPLYING
        replyJob =
            scope.launch {
                voice.sayReply(reply.text) // respects "Speak replies"
                if (_state.value == OverlayVoiceState.REPLYING) toIdle()
            }
    }

    private fun onSpeaking(speaking: Boolean) {
        if (_state.value == OverlayVoiceState.REPLYING) _avatarOverride.value = if (speaking) AvatarState.TALKING else null
    }

    private fun needsPermission() {
        notice(NEEDS_PERMISSION, BubbleTap.NONE)
        openMicPermission()
    }

    private fun notice(
        text: String,
        tap: BubbleTap,
    ) {
        _bubble.value = OverlayBubble(text, isReply = false, onTap = tap)
    }

    private fun toIdle() {
        _state.value = OverlayVoiceState.IDLE
        _avatarOverride.value = null
    }

    private fun releaseForeground() {
        if (!foregroundHeld) return
        foregroundHeld = false
        foreground.stop()
    }

    private fun ChatUiState.lastFinishedAssistant() = messages.lastOrNull { !it.fromUser && !it.streaming }

    companion object {
        const val NO_TRANSCRIPT_GRACE_MILLIS = 400L
        const val CARD_PENDING = "There's a card waiting for your OK. Tap me to see it."
        const val NEEDS_PERMISSION = "I need the microphone to hear you. Allow it in the screen I just opened, then hold me again."
        const val FOREGROUND_REFUSED = "I can't listen from here right now. Tap me to open the app and talk to me there."
        const val PAYWALL = "You've used your free messages. Tap me to open the app and unlock more."
        const val DIDNT_CATCH = "I didn't catch that. Hold me and try again?"
    }
}
