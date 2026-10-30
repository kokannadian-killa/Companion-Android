package com.kokannadian.companion.voice

import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.voice.SpeechRecognizer
import com.kokannadian.companion.core.voice.SpeechSynthesizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Mic button state for the chat screen. */
enum class MicState {
    /** Ready; tapping starts listening. */
    IDLE,

    /** Listening; tapping again ends the utterance (push-to-talk release). */
    LISTENING,

    /** RECORD_AUDIO is missing; the screen should request it and call [VoiceController.onMicPermissionResult]. */
    NEEDS_PERMISSION,

    /** No speech recognizer on this device; hide or disable the mic button. */
    UNAVAILABLE,
}

/**
 * What the chat screen talks to: a mic toggle (state + action), finished transcripts,
 * speech output, and the avatar state voice wants to show.
 *
 * Usage from Compose:
 * ```
 * val mic by voice.micState.collectAsState()
 * IconButton(onClick = voice::toggleMic, enabled = mic != MicState.UNAVAILABLE) { ... }
 * LaunchedEffect(Unit) { voice.transcripts.collect { chat.send(it) } }
 * ```
 */
class VoiceController(
    private val synthesizer: SpeechSynthesizer,
    private val recognizer: SpeechRecognizer,
    private val scope: CoroutineScope,
    /** Whether speech-to-text is usable at all (false when the recognizer is the no-op fallback). */
    val canListen: Boolean = recognizer !is NoopSpeechRecognizer,
    /** Whether speech output is usable at all (false when the synthesizer is the no-op fallback). */
    val canSpeak: Boolean = synthesizer !is NoopSpeechSynthesizer,
    private val hasMicPermission: () -> Boolean = { true },
) : AutoCloseable {
    private val _micState = MutableStateFlow(initialMicState())
    val micState: StateFlow<MicState> = _micState.asStateFlow()

    private val _transcripts = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** One finished, non-blank transcript per listening session. */
    val transcripts: SharedFlow<String> = _transcripts.asSharedFlow()

    private val events = synthesizer as? UtteranceEvents

    /** Utterance start/done events; empty when speech output is the no-op fallback. */
    val utteranceEvents: SharedFlow<UtteranceEvent> = events?.utteranceEvents ?: MutableSharedFlow()

    val isSpeaking: StateFlow<Boolean> = events?.isSpeaking ?: MutableStateFlow(false)

    /** Live partial transcript while listening ("" otherwise, or if the recognizer has no partials). */
    val partialTranscript: StateFlow<String> =
        (recognizer as? PushToTalkRecognizer)?.partialTranscript ?: MutableStateFlow("")

    /** LISTENING while the mic is open, TALKING while she speaks, otherwise null (the screen decides). */
    val avatarOverride: StateFlow<AvatarState?> =
        combine(micState, isSpeaking) { mic, speaking ->
            avatarStateFor(mic, speaking)
        }.stateIn(scope, SharingStarted.Eagerly, avatarStateFor(_micState.value, isSpeaking.value))

    private var listenJob: Job? = null

    /** The mic button action. */
    fun toggleMic() {
        when (_micState.value) {
            MicState.UNAVAILABLE -> Unit
            MicState.LISTENING -> finishListening()
            MicState.IDLE, MicState.NEEDS_PERMISSION -> startListening()
        }
    }

    /** Call after the RECORD_AUDIO request returns. Granting starts listening right away. */
    fun onMicPermissionResult(granted: Boolean) {
        if (!canListen) return
        if (granted) startListening() else _micState.value = MicState.NEEDS_PERMISSION
    }

    /** Speaks [text] (suspends until done). Starting the mic interrupts it. */
    suspend fun say(text: String) {
        if (canSpeak) synthesizer.speak(text)
    }

    fun stopSpeaking() = synthesizer.stop()

    private fun startListening() {
        if (!canListen) return
        if (!hasMicPermission()) {
            _micState.value = MicState.NEEDS_PERMISSION
            return
        }
        synthesizer.stop() // barge-in: don't record her own voice
        listenJob?.cancel()
        _micState.value = MicState.LISTENING
        listenJob =
            scope.launch {
                val next =
                    try {
                        recognizer
                            .listenOnce()
                            ?.trim()
                            ?.takeIf(String::isNotEmpty)
                            ?.let(_transcripts::tryEmit)
                        MicState.IDLE
                    } catch (e: RecognitionException) {
                        if (e.failure == RecognitionFailure.NO_PERMISSION) MicState.NEEDS_PERMISSION else MicState.IDLE
                    }
                _micState.value = next
            }
    }

    private fun finishListening() {
        val r = recognizer
        if (r is PushToTalkRecognizer) {
            r.stopListening() // the running listenOnce() delivers the final transcript
        } else {
            r.cancel()
            listenJob?.cancel()
            _micState.value = MicState.IDLE
        }
    }

    override fun close() {
        listenJob?.cancel()
        recognizer.cancel()
        synthesizer.stop()
        (recognizer as? AutoCloseable)?.close()
        (synthesizer as? AutoCloseable)?.close()
    }

    private fun initialMicState() =
        when {
            !canListen -> MicState.UNAVAILABLE
            !hasMicPermission() -> MicState.NEEDS_PERMISSION
            else -> MicState.IDLE
        }

    companion object {
        /** A controller that does nothing: both halves are the no-op fallback. */
        fun noop(scope: CoroutineScope) = VoiceController(NoopSpeechSynthesizer(), NoopSpeechRecognizer(), scope)
    }
}

internal fun avatarStateFor(
    mic: MicState,
    speaking: Boolean,
): AvatarState? =
    when {
        mic == MicState.LISTENING -> AvatarState.LISTENING
        speaking -> AvatarState.TALKING
        else -> null
    }
