package com.kokannadian.companion.app.chat

import android.app.Application
import android.net.ConnectivityManager
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kokannadian.companion.app.licensing.PaywallMessages
import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.app.settings.ActiveCompanion
import com.kokannadian.companion.app.settings.CompanionSettings
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.ModelDownloadPrompt
import com.kokannadian.companion.chat.llm.ModelState
import com.kokannadian.companion.chat.report.ReplyContext
import com.kokannadian.companion.chat.report.ReportsRepository
import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.billing.BillingHost
import com.kokannadian.companion.licensing.billing.PriceResult
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.android.VoiceFactory
import com.kokannadian.companion.voice.android.voiceSettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Paywall overlay state. [message] is a string resource from :licensing (see [PaywallMessages]). */
data class PaywallUi(
    val visible: Boolean = false,
    val busy: Boolean = false,
    val price: String? = null,
    val message: Int? = null,
)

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

    /** The selected companion (profile, name, style, flirting). */
    val active: StateFlow<ActiveCompanion> = session.active

    /** For Settings' companion section (picker, sliders, flirting). */
    val companionSettings: CompanionSettings get() = session.settings

    /**
     * What is typed in the chat box. Kept here, not in the screen, so a rotation (the activity is recreated) keeps an
     * unsent draft, and a Send held during a reply clears the box the user sees when it goes, not a discarded one.
     */
    val draft: MutableState<String> = mutableStateOf("")

    private val _voice = MutableStateFlow<ChatVoice?>(null)

    /** Mic + spoken replies for this screen; null until the TTS engine has started (or forever on failure). */
    val voice: StateFlow<ChatVoice?> = _voice.asStateFlow()

    init {
        session.greet() // WAVE on open, then resting
        viewModelScope.launch {
            // Any voice start-up failure leaves voice off (null): chat stays text-only and the app never crashes.
            _voice.value =
                startChatVoice(
                    create = { VoiceFactory.create(app, viewModelScope) },
                    setUp = { controller ->
                        controller.bindSettings(app.voiceSettingsRepository().settings) // speak replies, rate, voice, online opt-in
                        controller.bindVoiceHint(session.active.map { it.profile.voiceHint }) // companion's pitch/rate/voice style
                        controller.bindCompanion(session.active.map { it.profile.id }) // switching companions stops speech
                        ChatVoice(controller, ChatVoiceBridge(controller, state, ::submitSpoken, viewModelScope))
                    },
                )
        }
    }

    override fun onCleared() {
        _voice.value?.controller?.close()
        super.onCleared()
    }

    private val licensing = session.licensing

    /** Current trial/unlock state; null until first read. Always Unlocked when licensing isn't enforced. */
    val entitlement: StateFlow<Entitlement?> =
        licensing.entitlements.entitlement.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Whether to show the trial chip / unlock row at all (hidden in unenforced debug and tester builds). */
    val licensingEnforced: Boolean get() = licensing.enforced

    private val _paywall = MutableStateFlow(PaywallUi())
    val paywall: StateFlow<PaywallUi> = _paywall.asStateFlow()

    /**
     * Send what the user typed. [onSent] runs only if it was sent (the screen clears the input then). If the trial is
     * over, the paywall opens instead; if the on-device model isn't ready (native build), the "getting ready" card
     * comes back (even after "Not now"). Either way the text stays in the input box: nothing is dropped.
     */
    fun submit(
        text: String,
        onSent: () -> Unit,
    ) = session.submit(text, holdWhileBusy = true) { decision ->
        when (decision) {
            SendGate.Decision.SEND -> onSent()
            SendGate.Decision.PAYWALL -> openPaywall()
            SendGate.Decision.MODEL_NOT_READY -> showModelPrompt()
        }
    }

    private val _heldInput = MutableStateFlow<String?>(null)

    /** A spoken message the paywall or a not-ready model stopped; the screen moves it into the input box so it isn't lost. */
    val heldInput: StateFlow<String?> = _heldInput.asStateFlow()

    fun takeHeldInput(): String? = _heldInput.value.also { _heldInput.value = null }

    init {
        // Held on the push-to-talk screen while the model wasn't ready: into this screen's box too.
        viewModelScope.launch {
            session.heldSpoken.collect { text ->
                if (text != null) {
                    _heldInput.value = text
                    session.heldSpoken.value = null
                }
            }
        }
    }

    /** A finished voice transcript: gated and counted exactly like a typed message. */
    private fun submitSpoken(text: String) =
        session.submit(text) { decision ->
            when (decision) {
                SendGate.Decision.SEND -> Unit
                SendGate.Decision.PAYWALL -> {
                    _heldInput.value = text
                    openPaywall()
                }
                SendGate.Decision.MODEL_NOT_READY -> {
                    _heldInput.value = text
                    showModelPrompt()
                }
            }
        }

    fun openPaywall() {
        _paywall.update { it.copy(visible = true, message = null) }
        viewModelScope.launch {
            val price = (licensing.billing.fullUnlockPrice() as? PriceResult.Available)?.formattedPrice
            _paywall.update { it.copy(price = price) }
        }
    }

    /** "Not now": just closes the paywall. */
    fun closePaywall() = _paywall.update { it.copy(visible = false, busy = false, message = null) }

    fun purchase(host: BillingHost) = billingCall { PaywallMessages.forPurchase(licensing.coordinator.purchase(host)) }

    fun restore() = billingCall { PaywallMessages.forRestore(licensing.coordinator.restore()) }

    private fun billingCall(call: suspend () -> Int?) {
        if (_paywall.value.busy) return
        _paywall.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val message = call()
            _paywall.update { it.copy(busy = false, message = message) }
        }
    }

    val reports: ReportsRepository = session.reports

    /** On-device model setup (download prompt, progress, failures). */
    val model: StateFlow<ModelState> = session.model.state
    val modelPromptDismissed: StateFlow<Boolean> = session.modelPromptDismissed.asStateFlow()

    /** ECHO / LOCAL_MODEL / NOT_READY: NOT_READY (native build, model not loaded) shows the "getting ready" card. */
    val readiness: StateFlow<ChatReadiness> = session.readiness

    /** The size / Wi-Fi prompt to show, or null when there is nothing to ask. */
    fun modelPrompt(): ModelDownloadPrompt? = session.model.prompt(metered = activeNetworkMetered())

    /** Only from the user's Download tap on [prompt]. */
    fun downloadModel(prompt: ModelDownloadPrompt) {
        session.downloadModel(prompt.approve())
    }

    /** Cancel on the download card: back to the Download prompt, the partial file deleted. */
    fun cancelModelDownload() {
        session.cancelModelDownload()
    }

    fun retryModelLoad() {
        session.retryModelLoad()
    }

    fun dismissModelPrompt() {
        session.modelPromptDismissed.value = true
    }

    /** Brings the setup details back after "Not now" (a held send, or the collapsed card's Set up button). */
    fun showModelPrompt() {
        session.modelPromptDismissed.value = false
    }

    /** Unknown counts as metered, so the prompt errs towards the mobile-data warning. */
    private fun activeNetworkMetered(): Boolean =
        try {
            getApplication<Application>().getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered ?: true
        } catch (_: SecurityException) {
            true
        }

    /** Report context for an AI bubble (null for user bubbles). */
    fun replyContext(messageId: Long): ReplyContext? = session.controller.replyContext(messageId)

    fun setReplyHidden(
        messageId: Long,
        hidden: Boolean,
    ) = session.controller.setReplyHidden(messageId, hidden)

    fun confirm(accept: Boolean) = session.confirm(accept)

    fun permissionResult(
        granted: Boolean,
        backFromSettings: Boolean = false,
    ) = session.permissionResult(granted, backFromSettings)

    /** The card's Open settings found no Settings screen on this phone (settings_unavailable). */
    fun settingsUnavailable() = session.settingsUnavailable()

    /** Whether the permission card's Allow should go through the attached PermissionRequester. */
    val usePermissionRequester: Boolean get() = session.permissions.isReal

    fun allowPermission() = session.allowPermission()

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

/**
 * Starts a screen's voice (chat, and the push-to-talk screen): [create] builds the controller, [setUp] binds it and
 * returns the screen's pieces.
 * Any throw (a TTS service that won't bind, unreadable downloaded voice files, ...) is passed to [onFailure] and gives
 * null, so the screen runs text-only: no Mic, no Stop reading, no voice notices. A controller that was built is closed.
 * Cancellation (the screen closing) is rethrown, never swallowed. So is a [VirtualMachineError] (out of memory, stack
 * overflow): the app is not healthy then, so it still crashes and test builds' crash recorder (LastCrash, #393) sees it.
 */
internal suspend fun <T : Any> startChatVoice(
    create: suspend () -> VoiceController,
    setUp: (VoiceController) -> T,
    // Nothing is logged: the app writes no logs of its own (STORE.md §6.3 R14, AppComplianceTest), as in #390 / #394.
    // The hook is for tests. A fatal VirtualMachineError still crashes, so test builds' LastCrash (#393) records it.
    onFailure: (Throwable) -> Unit = {},
): T? {
    var controller: VoiceController? = null
    return runCatching { setUp(create().also { controller = it }) }
        .onFailure { t ->
            if (t is CancellationException || t is VirtualMachineError) {
                runCatching { controller?.close() }
                throw t
            }
            runCatching { controller?.close() }
            onFailure(t)
        }.getOrNull()
}

/**
 * Runs one start-up step outside voice (the push-to-talk screen's [ChatSession.get]) under the same rules as
 * [startChatVoice]: any throw goes to [onFailure] and gives null, so the caller can fall back (open the text chat or
 * onboarding) instead of the app closing. Cancellation and [VirtualMachineError] are rethrown. Nothing is logged (R14).
 */
internal inline fun <T : Any> startGuarded(
    onFailure: (Throwable) -> Unit = {},
    start: () -> T,
): T? =
    try {
        start()
    } catch (t: Throwable) {
        if (t is CancellationException || t is VirtualMachineError) throw t
        onFailure(t)
        null
    }

/** The screen's voice pieces: [controller] for the mic button, [bridge] for speech, avatar and notices. */
class ChatVoice(
    val controller: VoiceController,
    val bridge: ChatVoiceBridge,
)
