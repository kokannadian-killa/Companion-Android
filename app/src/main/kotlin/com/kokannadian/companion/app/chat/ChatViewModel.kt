package com.kokannadian.companion.app.chat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.chat.report.ReplyContext
import com.kokannadian.companion.chat.report.ReportsRepository
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.android.VoiceFactory
import com.kokannadian.companion.voice.android.voiceSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Screen-side handle on the shared [ChatSession]: the conversation lives in the session (so the
 * overlay and every chat screen see the same Maya), this just greets on open and forwards input.
 */
class ChatViewModel(
    app: Application,
) : AndroidViewModel(app) {
    private val session = ChatSession.get(app)

    val state: StateFlow<ChatUiState> = session.controller.state
    val companionName: StateFlow<String> = session.companionName

    private val _voice = MutableStateFlow<ChatVoice?>(null)

    /** Mic + spoken replies for this screen; null until the TTS engine has started (or forever on failure). */
    val voice: StateFlow<ChatVoice?> = _voice.asStateFlow()

    init {
        session.greet() // WAVE on open, then resting
        viewModelScope.launch {
            val controller = VoiceFactory.create(app, viewModelScope)
            controller.bindSettings(app.voiceSettingsRepository().settings) // speak replies, rate, voice, online opt-in
            _voice.value = ChatVoice(controller, ChatVoiceBridge(controller, state, ::send, viewModelScope))
        }
    }

    override fun onCleared() {
        _voice.value?.controller?.close()
        super.onCleared()
    }

    fun send(text: String) = session.send(text)

    val reports: ReportsRepository = session.reports

    /** Report context for an AI bubble (null for user bubbles). */
    fun replyContext(messageId: Long): ReplyContext? = session.controller.replyContext(messageId)

    fun setReplyHidden(
        messageId: Long,
        hidden: Boolean,
    ) = session.controller.setReplyHidden(messageId, hidden)

    fun confirm(accept: Boolean) = session.confirm(accept)

    fun permissionResult(granted: Boolean) = session.permissionResult(granted)

    /** Whether the permission card's Allow should go through the attached PermissionRequester. */
    val usePermissionRequester: Boolean get() = session.permissions.isReal

    fun allowPermission() = session.allowPermission()

    fun expireStaleApproval() = session.expireStaleApproval()

    /** Rename the companion; [onResult] gets false if the name was rejected. */
    fun rename(
        raw: String,
        onResult: (Boolean) -> Unit,
    ) {
        viewModelScope.launch { onResult(session.settings.setCompanionName(raw) != null) }
    }

    fun resetName() {
        viewModelScope.launch { session.settings.resetCompanionName() }
    }
}

/** The screen's voice pieces: [controller] for the mic button, [bridge] for speech, avatar and notices. */
class ChatVoice(
    val controller: VoiceController,
    val bridge: ChatVoiceBridge,
)
