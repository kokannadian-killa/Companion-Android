package com.kokannadian.companion.app.chat

import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.chat.PendingAction
import com.kokannadian.companion.chat.collectEach
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.voice.AvatarVoiceState
import com.kokannadian.companion.voice.MicState
import com.kokannadian.companion.voice.SpeechOutputUnavailable
import com.kokannadian.companion.voice.VoiceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Connects the chat screen to [VoiceController] (all of this runs in [scope], e.g. the ViewModel's):
 * - **Mic → chat:** each finished transcript is sent as a chat message via [send] (ChatViewModel: licensing gate, then ChatController.send).
 * - **Chat → speech:** each new, finished assistant bubble is read aloud with [VoiceController.sayReply],
 *   which does nothing when "Speak replies" is off. Replies already on screen when the bridge starts are not read.
 *   An approval / permission prompt has no bubble (it is shown only on the card), so a newly shown card's prompt is
 *   read the same way; a spoken "yes" / "no" then answers it through [send] like a typed one.
 * - **Barge-in:** opening the mic or sending a new message (typed or spoken) stops speech at once and drops the rest
 *   of the reply, queued chunks included. Switching companions does the same ([VoiceController.bindCompanion]).
 * - **Streaming:** only finished bubbles are read, once each; the words streaming in are never spoken. What is read
 *   is cleaned by [VoiceController.sayReply] ([com.kokannadian.companion.voice.SpeechText]).
 * - **Never spoken:** system cards (AI notice, crisis card, #66), centred notes, hidden replies and the user's words.
 * - **Avatar:** [avatar] is LISTENING while the mic is open, TALKING while she speaks aloud, otherwise the chat's pose.
 * - **No voice:** when a reply would have been read aloud but the phone can't speak ([VoiceController.speechUnavailable]),
 *   nothing is sent to the engine and [speechNotice] holds the reason, for the "Voice isn't available" line with
 *   **Set up voice**. It clears when voice works again ([VoiceController.refreshSpeechOutput] on resume) or on OK.
 * - **Mic unavailable:** [notice] holds Maya's "typing works" line after a mic tap that can't listen
 *   ([VoiceController.micNotices]); [VoiceController.micUnavailableMessage] has the standing reason.
 */
class ChatVoiceBridge(
    private val voice: VoiceController,
    private val chat: StateFlow<ChatUiState>,
    private val send: (String) -> Unit,
    private val scope: CoroutineScope,
) {
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private val _speechNotice = MutableStateFlow<SpeechOutputUnavailable?>(null)

    /** Why the last reply was shown as text only (no working speech engine); null otherwise. */
    val speechNotice: StateFlow<SpeechOutputUnavailable?> = _speechNotice.asStateFlow()

    val avatar: StateFlow<AvatarState> =
        combine(chat, voice.avatarVoiceState) { c, v -> avatarFor(c.avatar, v) }
            .stateIn(scope, SharingStarted.Eagerly, avatarFor(chat.value.avatar, voice.avatarVoiceState.value))

    private var lastHandledId =
        chat.value.messages
            .lastOrNull { !it.fromUser }
            ?.id ?: 0L
    private var lastUserId =
        chat.value.messages
            .lastOrNull { it.fromUser }
            ?.id ?: 0L
    private var speakJob: Job? = null
    private var lastPending: PendingAction? = chat.value.pending

    init {
        // collectEach where handling a value calls out (send, the voice engine, onChat): one throw skips that value
        // instead of ending the bridge for the rest of the screen. The three plain state copies below can't throw.
        scope.launch { voice.transcripts.collectEach { send(it) } }
        scope.launch { voice.micNotices.collect { _notice.value = it } }
        scope.launch { voice.speechNotices.collect { _speechNotice.value = it } }
        scope.launch { voice.speechUnavailable.collect { if (it == null) _speechNotice.value = null } }
        scope.launch {
            voice.micState.collectEach { mic ->
                if (mic == MicState.LISTENING) {
                    _notice.value = null
                    stopSpeaking()
                }
            }
        }
        scope.launch { chat.collectEach(::onChat) }
    }

    fun dismissNotice() {
        _notice.value = null
    }

    fun dismissSpeechNotice() {
        _speechNotice.value = null
    }

    /** Stop reading the current reply (mic opened, screen closed, or the user tapped stop). */
    fun stopSpeaking() {
        speakJob?.cancel()
        speakJob = null
        voice.stopSpeaking()
    }

    private fun onChat(state: ChatUiState) {
        val user = state.messages.lastOrNull { it.fromUser }
        if (user != null && user.id > lastUserId) {
            lastUserId = user.id
            stopSpeaking() // a new message (typed or spoken): the old reply is no longer the answer
        }
        val pending = state.pending
        if (pending == null) lastPending = null
        // System cards (AI banner, crisis card) are app UI, never read in her voice (STORE.md §6.3 R10).
        val reply =
            state.messages.lastOrNull {
                !it.fromUser && !it.streaming && !it.note && !it.hidden && it.system == null && it.id > lastHandledId
            }
        if (reply != null) {
            lastHandledId = reply.id
            if (pending != null) lastPending = pending // that turn's words were the bubble: don't read the card too
            // The not-ready line (model unloaded mid-send, #126) is status, shown as text only; the card says the rest.
            if (reply.text != ChatReadiness.NOT_READY_REPLY) speak(reply.text)
        } else if (pending != null && pending != lastPending && !state.busy) {
            lastPending = pending
            speak(pending.displayPrompt)
        }
    }

    private fun speak(text: String) {
        if (text.isBlank() || voice.micState.value == MicState.LISTENING) return
        val previous = speakJob
        speakJob =
            scope.launch {
                // Let the previous reply's stop finish first, so it can't cut off this one.
                previous?.cancelAndJoin()
                voice.sayReply(text)
            }
    }

    companion object {
        fun avatarFor(
            chat: AvatarState,
            voice: AvatarVoiceState,
        ): AvatarState =
            when (voice) {
                AvatarVoiceState.LISTENING -> AvatarState.LISTENING
                AvatarVoiceState.TALKING -> AvatarState.TALKING
                AvatarVoiceState.IDLE -> chat
            }
    }
}

/**
 * Whether the chat shows its Mic button: not on a device without a microphone (the manifest marks the microphone
 * optional, K26), where tapping it could never listen. Voice settings explains why (MicUnavailableReason.NO_MICROPHONE).
 */
fun showsMicButton(voice: VoiceController): Boolean = voice.hasMicrophone

/** Content description for the mic button in each [MicState]. */
fun micButtonLabel(mic: MicState): String =
    when (mic) {
        MicState.IDLE -> "Talk"
        MicState.LISTENING -> "Stop listening and send"
        MicState.NEEDS_PERMISSION -> "Allow the microphone to talk"
        MicState.UNAVAILABLE -> "Microphone unavailable. Typing works."
    }
