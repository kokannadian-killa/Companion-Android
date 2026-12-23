package com.kokannadian.companion.app.overlay.voice

import com.kokannadian.companion.core.overlay.OverlayAnchor
import com.kokannadian.companion.core.overlay.OverlayHooks
import com.kokannadian.companion.core.overlay.OverlayVoiceHook

import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.voice.MicForeground
import com.kokannadian.companion.voice.MicState
import com.kokannadian.companion.voice.VoiceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where overlay push-to-talk is (docs/VOICE.md, "Overlay push-to-talk"). */
enum class OverlayVoiceState {
    /** Nothing in progress. */
    IDLE,

    /** Long-press seen; the microphone foreground service is starting. LISTENING mood, mic not open yet. */
    STARTING,

    /** Mic open (foreground service running). */
    LISTENING,

    /** Mic closed; waiting for the transcript, the send gate, then Maya's reply. THINKING mood. */
    THINKING,

    /** Reply shown in the bubble and being spoken (TALKING mood while "Speak replies" is on). */
    REPLYING,
}

/** What the session needs from the overlay: Actions' `OverlayHooks` mood, bubble and visibility (see [OverlayHooksSurface]). */
interface OverlaySurface {
    val overlayVisible: StateFlow<Boolean>

    fun setMood(state: AvatarState?)

    fun showBubble(
        text: String,
        durationMs: Long,
    )

    fun hideBubble()
}

/** The real surface: forwards to `OverlayHooks`. */
object OverlayHooksSurface : OverlaySurface {
    override val overlayVisible: StateFlow<Boolean> get() = OverlayHooks.overlayVisible

    override fun setMood(state: AvatarState?) = OverlayHooks.setMood(state)

    override fun showBubble(
        text: String,
        durationMs: Long,
    ) = OverlayHooks.showBubble(text, durationMs)

    override fun hideBubble() = OverlayHooks.hideBubble()
}

/**
 * Push-to-talk from the home-screen overlay, registered as `OverlayHooks.voice`. Actions' overlay owns the window and
 * touch code and only calls [onLongPressStart] / [onLongPressEnd] / [onCancel]. This class decides whether the mic may
 * open, runs the `microphone` foreground service ([foreground]) exactly while it is open, sends the transcript through
 * the shared chat gate ([submit] = `ChatSession.submit`), and shows the reply with the overlay's bubble and mood.
 *
 * Guarantees (OverlayVoiceSessionTest):
 * - The mic opens only from [onLongPressStart] while the overlay reports itself visible; nothing restarts it.
 * - No mic permission: no service, no mic; [openMicPermission] opens MicPermissionActivity (a service can't prompt).
 * - Recognizer unavailable (e.g. no on-device recognizer and online recognition off): no service; Maya explains.
 * - The service starts before the mic opens and stops as soon as the mic closes, for any reason. If Android refuses
 *   it (Android 14+ while-in-use rule), nothing listens and the bubble says to open the app.
 * - Every transcript goes through [submit], so the send gate counts it and PAYWALL sends nothing.
 * - Approval cards stay tap-only. The overlay doesn't call the hook while a card is pending; if it ever did, this is a
 *   silent no-op (no mic, no bubble), and a transcript is never sent while a card is pending.
 * - The mood is handed back with `setMood(null)`, never IDLE.
 *
 * Call from the main thread. [close] when the overlay service goes away.
 */
class OverlayVoiceSession(
    private val voice: VoiceController,
    private val chat: StateFlow<ChatUiState>,
    private val submit: (String, (SendGate.Decision) -> Unit) -> Unit,
    private val foreground: MicForeground,
    private val surface: OverlaySurface,
    private val hasMicPermission: () -> Boolean,
    private val openMicPermission: () -> Unit,
    private val scope: CoroutineScope,
    private val noTranscriptGraceMillis: Long = NO_TRANSCRIPT_GRACE_MILLIS,
) : OverlayVoiceHook,
    AutoCloseable {
    private val _state = MutableStateFlow(OverlayVoiceState.IDLE)
    val state: StateFlow<OverlayVoiceState> = _state.asStateFlow()

    private var foregroundHeld = false
    private var moodOwned = false
    private var currentMood: AvatarState? = null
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
        jobs += scope.launch { foreground.stopRequests.collect { onCancel() } } // "Stop" on the notification
        jobs += scope.launch { surface.overlayVisible.collect { visible -> if (!visible) onHidden() } }
    }

    override fun onLongPressStart(anchor: OverlayAnchor) {
        if (!surface.overlayVisible.value) return
        if (chat.value.pending != null) return // defensive: Actions doesn't call us with a card pending; no bubble
        when (_state.value) {
            OverlayVoiceState.IDLE -> Unit
            OverlayVoiceState.REPLYING -> stopReply() // barge-in: a new press stops her talking
            else -> return // already listening or thinking
        }
        surface.hideBubble()
        voice.refreshSpeechInput()
        voice.micUnavailableReason.value?.let { reason ->
            notice(reason.userMessage)
            return
        }
        if (!hasMicPermission()) {
            needsPermission()
            return
        }
        releasedWhileStarting = false
        heardTranscript = false
        _state.value = OverlayVoiceState.STARTING
        mood(AvatarState.LISTENING)
        foregroundHeld = true // from here every exit path stops the service, even while start() is still running
        startJob =
            scope.launch {
                val started = foreground.start()
                when {
                    _state.value != OverlayVoiceState.STARTING -> releaseForeground() // cancelled meanwhile
                    !started -> {
                        releaseForeground()
                        toIdle()
                        notice(FOREGROUND_REFUSED)
                    }
                    releasedWhileStarting || !surface.overlayVisible.value -> {
                        releaseForeground() // let go before the mic opened: nothing was recorded
                        toIdle()
                    }
                    else -> openMic()
                }
            }
    }

    override fun onLongPressEnd() {
        when (_state.value) {
            OverlayVoiceState.STARTING -> releasedWhileStarting = true
            OverlayVoiceState.LISTENING -> {
                _state.value = OverlayVoiceState.THINKING
                mood(AvatarState.THINKING)
                voice.stopPushToTalk()
                // Some recognizers close synchronously; don't rely on the collector to see it.
                if (voice.micState.value != MicState.LISTENING) onMicState(voice.micState.value)
            }
            else -> Unit
        }
    }

    /** Drag after the long-press, ACTION_CANCEL, hide, stop, removal or screen off: drop the press, send nothing. */
    override fun onCancel() {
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

    override fun close() {
        onHidden()
        releaseForeground()
        jobs.forEach(Job::cancel)
        startJob?.cancel()
        graceJob?.cancel()
        handBackMood()
    }

    /** The overlay stopped being drawn: stop listening and talking. */
    private fun onHidden() {
        onCancel()
        if (_state.value == OverlayVoiceState.REPLYING) stopReply()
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
        if (voice.micState.value == MicState.NEEDS_PERMISSION) {
            needsPermission()
        } else {
            voice.micUnavailableReason.value?.let { notice(it.userMessage) }
        }
    }

    private fun onMicState(mic: MicState) {
        // STARTING: the mic isn't open yet (IDLE until openMic), so this isn't a close.
        if (mic == MicState.LISTENING || _state.value == OverlayVoiceState.STARTING) return
        releaseForeground() // the mic is closed (release, cancel, error, timeout): the service goes now
        val s = _state.value
        if (s != OverlayVoiceState.LISTENING && s != OverlayVoiceState.THINKING) return
        if (mic == MicState.NEEDS_PERMISSION) {
            toIdle()
            needsPermission()
            return
        }
        if (s == OverlayVoiceState.LISTENING) {
            _state.value = OverlayVoiceState.THINKING
            mood(AvatarState.THINKING)
        }
        if (heardTranscript) return
        graceJob?.cancel()
        graceJob =
            scope.launch {
                delay(noTranscriptGraceMillis) // the transcript is emitted just before the mic state changes
                if (!heardTranscript && _state.value == OverlayVoiceState.THINKING) {
                    toIdle()
                    notice(DIDNT_CATCH)
                }
            }
    }

    private fun onTranscript(text: String) {
        val s = _state.value
        if (s != OverlayVoiceState.LISTENING && s != OverlayVoiceState.THINKING) return
        heardTranscript = true
        graceJob?.cancel()
        releaseForeground() // a transcript means the mic is closed
        if (chat.value.pending != null) {
            toIdle() // never let speech answer a card the user can't see; silent, Actions owns that UX
            return
        }
        _state.value = OverlayVoiceState.THINKING
        mood(AvatarState.THINKING)
        lastAssistantId = chat.value.lastFinishedAssistant()?.id
        submit(text) { decision ->
            if (decision == SendGate.Decision.PAYWALL) {
                toIdle()
                notice(PAYWALL)
            }
        }
    }

    private fun onChat(state: ChatUiState) {
        if (_state.value != OverlayVoiceState.THINKING || !heardTranscript || state.busy) return
        val reply = state.lastFinishedAssistant() ?: return
        if (reply.id == lastAssistantId) return
        lastAssistantId = reply.id
        _state.value = OverlayVoiceState.REPLYING
        val bubble = if (state.pending != null) "${reply.text}\n$CARD_WAITING" else reply.text
        surface.showBubble(bubble, replyBubbleMillis(bubble))
        val speaking = voice.settings.value.speakReplies && voice.canSpeak
        if (speaking) mood(AvatarState.TALKING) else handBackMood()
        replyJob =
            scope.launch {
                voice.sayReply(reply.text) // respects "Speak replies"
                if (_state.value == OverlayVoiceState.REPLYING) toIdle()
            }
    }

    private fun stopReply() {
        replyJob?.cancel()
        voice.stopSpeaking()
        surface.hideBubble()
        toIdle()
    }

    private fun needsPermission() {
        notice(NEEDS_PERMISSION)
        openMicPermission()
    }

    private fun notice(text: String) = surface.showBubble(text, NOTICE_MILLIS)

    private fun mood(state: AvatarState) {
        if (moodOwned && currentMood == state) return
        moodOwned = true
        currentMood = state
        surface.setMood(state)
    }

    private fun handBackMood() {
        if (!moodOwned) return
        moodOwned = false
        currentMood = null
        surface.setMood(null)
    }

    private fun toIdle() {
        _state.value = OverlayVoiceState.IDLE
        handBackMood()
    }

    private fun releaseForeground() {
        if (!foregroundHeld) return
        foregroundHeld = false
        foreground.stop()
    }

    private fun ChatUiState.lastFinishedAssistant() = messages.lastOrNull { !it.fromUser && !it.streaming }

    companion object {
        const val NO_TRANSCRIPT_GRACE_MILLIS = 400L
        const val NOTICE_MILLIS = 5_000L

        /** Long enough to read: 4 s plus 60 ms a character, at most 15 s. */
        fun replyBubbleMillis(text: String): Long = (4_000L + 60L * text.length).coerceAtMost(15_000L)

        const val NEEDS_PERMISSION = "I need the microphone to hear you. Allow it on the screen I just opened, then hold me again."
        const val FOREGROUND_REFUSED = "I can't listen from here right now. Open the app and talk to me there."
        const val PAYWALL = "You've used your free messages. Open the app to unlock more."
        const val DIDNT_CATCH = "I didn't catch that. Hold me and try again?"
        const val CARD_WAITING = "Tap me to see the card."
    }
}
