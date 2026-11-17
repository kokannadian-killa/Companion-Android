package com.kokannadian.companion.voice

import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.voice.SpeechRecognizer
import com.kokannadian.companion.core.voice.SpeechSynthesizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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

    /**
     * Listening isn't possible: no recognizer, or only an online one and the user hasn't allowed it.
     * [VoiceController.micUnavailableReason] says which; show its message (typing still works).
     */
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
 * // after a reply: voice.sayReply(reply)   (respects the "Speak replies" setting)
 * ```
 * Settings: `voice.bindSettings(repository.settings)` keeps rate, pitch, voice, "speak replies" and
 * "allow online speech recognition" in sync.
 *
 * Privacy: speech-to-text is on-device only by default. [speechInput] reports which recognizers exist; the online
 * (system) one is used only when [VoiceSettings.allowOnlineRecognition] is on. Otherwise the mic is
 * [MicState.UNAVAILABLE] with [micUnavailableReason], and a mic tap emits Maya's explanation on [micNotices].
 * The floating overlay uses the [OverlayVoice] side of this class.
 */
class VoiceController(
    private val synthesizer: SpeechSynthesizer,
    private val recognizer: SpeechRecognizer,
    private val scope: CoroutineScope,
    /** Whether speech-to-text is usable at all (false when the recognizer is the no-op fallback). */
    val canListen: Boolean = recognizer !is NoopSpeechRecognizer,
    private val hasMicPermission: () -> Boolean = { true },
    /** Recognizers on this device; re-read by [refreshSpeechInput]. The default suits fakes and on-device engines. */
    private val speechInput: () -> RecognizerAvailability = { RecognizerAvailability.ON_DEVICE_ONLY },
    /**
     * Whether the phone can speak ([SpeechOutputMonitor], `VoiceFactory` passes the system engine's). Null: fixed,
     * working unless the synthesizer is the no-op fallback.
     */
    private val speechOutput: SpeechOutputMonitor? = null,
    /**
     * Whether the device has a microphone at all (PackageManager.FEATURE_MICROPHONE; the manifest declares it
     * optional, K26). False: the mic is always [MicState.UNAVAILABLE] with [MicUnavailableReason.NO_MICROPHONE],
     * RECORD_AUDIO is never asked for, and screens hide their mic buttons.
     */
    val hasMicrophone: Boolean = true,
) : OverlayVoice,
    AutoCloseable {
    private val _settings = MutableStateFlow(VoiceSettings())

    /**
     * Why replies can't be spoken (no engine, it didn't start, the language is missing or unsupported); null while
     * speech output works. [refreshSpeechOutput] re-checks (call it on resume, e.g. back from the phone's settings).
     */
    val speechUnavailable: StateFlow<SpeechOutputUnavailable?> =
        speechOutput?.unavailable
            ?: MutableStateFlow(if (synthesizer is NoopSpeechSynthesizer) SpeechOutputUnavailable.NO_ENGINE else null)

    /** Whether speech output is usable right now. */
    val canSpeak: Boolean get() = speechUnavailable.value == null

    private val _speechNotices = MutableSharedFlow<SpeechOutputUnavailable>(extraBufferCapacity = 4)

    /**
     * Emits each time something would have been spoken (a reply with "Speak replies" on, a preview, the debug audition)
     * but speech output is unavailable. Nothing reaches the engine; screens show [SpeechOutputCopy.MESSAGE].
     */
    val speechNotices: SharedFlow<SpeechOutputUnavailable> = _speechNotices.asSharedFlow()

    private var speechCheckJob: Job? = null

    /**
     * Re-checks speech output if it's unavailable (does nothing while it works). When the engine is back, the current
     * settings are applied to it and [speechUnavailable] clears.
     */
    fun refreshSpeechOutput(): Job? {
        val monitor = speechOutput ?: return null
        if (monitor.unavailable.value == null || speechCheckJob?.isActive == true) return speechCheckJob
        return scope.launch { if (monitor.recheck() == null) pushToSpeaker() }.also { speechCheckJob = it }
    }

    /** The settings currently applied to speech output and input. */
    val settings: StateFlow<VoiceSettings> = _settings.asStateFlow()

    private val _micUnavailableReason = MutableStateFlow(currentUnavailableReason())

    /** Why the mic is [MicState.UNAVAILABLE]; null whenever listening is possible. */
    override val micUnavailableReason: StateFlow<MicUnavailableReason?> = _micUnavailableReason.asStateFlow()

    private val _micUnavailableMessage = MutableStateFlow(_micUnavailableReason.value?.userMessage)

    /** Maya's line for [micUnavailableReason] (null when the mic works), for chat or the overlay to show. */
    val micUnavailableMessage: StateFlow<String?> = _micUnavailableMessage.asStateFlow()

    private val _micNotices = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Emits Maya's explanation each time the user tries the mic while it is unavailable. */
    override val micNotices: SharedFlow<String> = _micNotices.asSharedFlow()

    private val _micState = MutableStateFlow(initialMicState())
    override val micState: StateFlow<MicState> = _micState.asStateFlow()

    private val _transcripts = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** One finished, non-blank transcript per listening session. */
    override val transcripts: SharedFlow<String> = _transcripts.asSharedFlow()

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

    override val avatarVoiceState: StateFlow<AvatarVoiceState> =
        combine(micState, isSpeaking) { mic, speaking -> voiceStateFor(mic, speaking) }
            .stateIn(scope, SharingStarted.Eagerly, voiceStateFor(_micState.value, isSpeaking.value))

    private var listenJob: Job? = null
    private var settingsJob: Job? = null

    /** Installed system voices to offer in Voice settings (empty with the no-op synthesizer). */
    fun availableVoices(): List<TtsVoice> = (synthesizer as? ConfigurableSpeaker)?.availableVoices().orEmpty()

    /**
     * Applies rate, pitch and voice to the speaker now (shaped by the companion's [voiceHint]), and remembers
     * "speak replies" and the online opt-in. [settings] keeps the user's own values; the hint is applied on top.
     */
    fun applySettings(settings: VoiceSettings) {
        val onlineChanged = settings.allowOnlineRecognition != _settings.value.allowOnlineRecognition
        // Turning "Speak replies" off is a mute: a reply being read right now stops too (queued chunks included).
        val muted = _settings.value.speakReplies && !settings.speakReplies
        _settings.value = settings
        if (muted) synthesizer.stop()
        pushToSpeaker()
        if (onlineChanged) refreshSpeechInput()
    }

    private val _voiceHint = MutableStateFlow(VoiceHintStyle.DEFAULT)

    /** The active companion's voice style ([VoiceHintStyle.forHint]); DEFAULT until [setVoiceHint] or [bindVoiceHint]. */
    val voiceHint: StateFlow<VoiceHintStyle> = _voiceHint.asStateFlow()

    private var hintJob: Job? = null

    private val _companionPiperVoice = MutableStateFlow<String?>(null)

    /** The active companion's own Piper voice id ([RosterVoices.piperVoiceFor]); null until a known hint is set. */
    val companionPiperVoice: StateFlow<String?> = _companionPiperVoice.asStateFlow()

    private val installedPiperVoices = MutableStateFlow<Set<String>>(emptySet())
    private var installedJob: Job? = null

    /** Uses the companion's `CompanionProfile.voiceHint` (null, blank or unknown = the default voice). */
    fun setVoiceHint(hint: String?) {
        val style = VoiceHintStyle.forHint(hint)
        val piperVoice = RosterVoices.piperVoiceFor(hint)
        if (style == _voiceHint.value && piperVoice == _companionPiperVoice.value) return
        _voiceHint.value = style
        _companionPiperVoice.value = piperVoice
        pushToSpeaker()
    }

    /**
     * Follows which Piper voices are downloaded (e.g. `PiperVoiceManager.states`, installed ids only) until [close],
     * so a companion switches to its own Piper voice as soon as it is installed, and back to the system voice when
     * it is removed.
     */
    fun bindInstalledPiperVoices(installed: Flow<Set<String>>) {
        installedJob?.cancel()
        installedJob =
            scope.launch {
                installed.distinctUntilChanged().collect {
                    installedPiperVoices.value = it
                    pushToSpeaker()
                }
            }
    }

    /** Follows the active companion's hint (e.g. `ChatSession.active.map { it.profile.voiceHint }`) until [close]. */
    fun bindVoiceHint(hints: Flow<String?>) {
        hintJob?.cancel()
        hintJob = scope.launch { hints.collect(::setVoiceHint) }
    }

    private var companionJob: Job? = null

    /**
     * Follows the active companion's id: switching companions stops speech at once (queued chunks included), so the
     * previous companion's reply is never finished in the new companion's voice. The first id only sets the baseline.
     */
    fun bindCompanion(ids: Flow<String>) {
        companionJob?.cancel()
        companionJob =
            scope.launch {
                var last: String? = null
                ids.distinctUntilChanged().collect { id ->
                    if (last != null && id != last) stopSpeaking()
                    last = id
                }
            }
    }

    /**
     * The settings the speaker actually gets: the user's, with the voice hint applied to the system voice and the
     * companion's own Piper voice chosen when the rules in [RosterVoices.applyCompanionVoice] allow it.
     */
    fun effectiveSettings(): VoiceSettings {
        auditionHint?.let { return auditionSettings(it.hint) }
        return RosterVoices.applyCompanionVoice(
            VoiceHintStyle.effectiveSettings(_settings.value, _voiceHint.value, availableVoices()),
            _companionPiperVoice.value,
            installedPiperVoices.value,
        )
    }

    /** The companion being auditioned by [auditionCompanions]; null otherwise. Never saved. */
    private class Audition(
        val hint: String?,
    )

    @Volatile private var auditionHint: Audition? = null

    private val _audition = MutableStateFlow<CompanionAudition?>(null)

    /** Who [auditionCompanions] is playing right now (debug "Play all companion voices"); null when it isn't running. */
    val audition: StateFlow<CompanionAudition?> = _audition.asStateFlow()

    /**
     * What the app would send the speaker if a companion with [hint] were active and the user had chosen the Piper
     * engine with "Match my companion" on: the same [VoiceHintStyle] and [RosterVoices] code as [effectiveSettings].
     * Its own Piper voice when installed; otherwise the system engine with the hint's pitch, rate and gender.
     * The user's saved settings (their picked voice, "Match my companion", the engine) are not changed.
     */
    private fun auditionSettings(hint: String?): VoiceSettings {
        val installed = installedPiperVoices.value
        val own = RosterVoices.piperVoiceFor(hint)
        val engine = if (own != null && own in installed) TtsEngineChoice.PIPER else TtsEngineChoice.SYSTEM
        val asCompanion = _settings.value.copy(engine = engine, piperFollowsCompanion = true)
        return RosterVoices.applyCompanionVoice(
            VoiceHintStyle.effectiveSettings(asCompanion, VoiceHintStyle.forHint(hint), availableVoices()),
            own,
            installed,
        )
    }

    /**
     * Debug-only "Play all companion voices": speaks [text] once per companion in [companions] order, each with that
     * companion's own voice style ([auditionSettings]). Cancelling the calling job (or [stopSpeaking] plus cancel)
     * stops it; afterwards the speaker is back on the user's settings and the active companion's hint.
     */
    suspend fun auditionCompanions(
        companions: List<CompanionProfile> = CompanionRoster.all,
        text: String = PREVIEW_LINE,
    ) {
        if (!canSpeak) {
            say(text) // shows the no-voice notice; nothing is spoken
            return
        }
        synthesizer.stop()
        try {
            for (c in companions) {
                auditionHint = Audition(c.voiceHint)
                pushToSpeaker()
                val applied = effectiveSettings()
                val piperVoice = applied.piperVoiceId?.takeIf { applied.engine == TtsEngineChoice.PIPER }
                _audition.value = CompanionAudition(c.id, c.defaultName, piperVoice, applied)
                say(text)
            }
        } finally {
            synthesizer.stop()
            auditionHint = null
            _audition.value = null
            pushToSpeaker()
        }
    }

    private fun pushToSpeaker() {
        val speaker = synthesizer as? ConfigurableSpeaker ?: return
        speaker.applySettings(effectiveSettings())
    }

    /**
     * Re-checks which recognizer may be used (call when the screen resumes; settings changes call it for you).
     * Turning online recognition off while listening on the online recognizer cancels that session.
     */
    fun refreshSpeechInput() {
        val reason = currentUnavailableReason()
        _micUnavailableReason.value = reason
        _micUnavailableMessage.value = reason?.userMessage
        when {
            reason != null && _micState.value == MicState.LISTENING -> {
                listenJob?.cancel()
                recognizer.cancel()
                _micState.value = MicState.UNAVAILABLE
            }
            reason != null -> _micState.value = MicState.UNAVAILABLE
            _micState.value == MicState.UNAVAILABLE ->
                _micState.value = if (hasMicPermission()) MicState.IDLE else MicState.NEEDS_PERMISSION
        }
    }

    /** Follows [settings] (e.g. VoiceSettingsRepository.settings) until [close] or the next bind. */
    fun bindSettings(settings: Flow<VoiceSettings>) {
        settingsJob?.cancel()
        settingsJob = scope.launch { settings.collect(::applySettings) }
    }

    /**
     * Speaks a finished chat reply or card prompt, unless the user turned "Speak replies" off. The text goes through
     * [SpeechText.clean] first (no markdown, roleplay actions or emoji read aloud), then is spoken in sentence-sized
     * chunks; [stopSpeaking] drops the chunks not yet spoken.
     */
    suspend fun sayReply(text: String) {
        if (!_settings.value.speakReplies) return
        val speech = SpeechText.clean(text)
        if (speech.isNotEmpty()) say(speech)
    }

    /** Plays a short sample with the current settings, even when "Speak replies" is off. */
    suspend fun preview(text: String = PREVIEW_LINE) {
        synthesizer.stop()
        say(text)
    }

    override fun startPushToTalk() {
        if (_micState.value != MicState.LISTENING) startListening()
    }

    override fun stopPushToTalk() {
        if (_micState.value == MicState.LISTENING) finishListening()
    }

    override fun cancelPushToTalk() {
        if (_micState.value != MicState.LISTENING) return
        listenJob?.cancel()
        recognizer.cancel()
        _micState.value = MicState.IDLE
    }

    /** The mic button action. */
    fun toggleMic() {
        when (_micState.value) {
            MicState.UNAVAILABLE -> startListening() // re-checks, and explains if still unavailable
            MicState.LISTENING -> finishListening()
            MicState.IDLE, MicState.NEEDS_PERMISSION -> startListening()
        }
    }

    /**
     * Call after the RECORD_AUDIO request returns. Granting starts listening right away. Refusing emits Maya's line on
     * [micNotices]: [MIC_PERMISSION_DENIED] when Android can still ask ([canAskAgain], i.e.
     * `shouldShowRequestPermissionRationale`), else [MIC_PERMISSION_BLOCKED] (after "Don't ask again" Android refuses
     * without showing anything, so without the line a Mic tap would look dead).
     */
    fun onMicPermissionResult(
        granted: Boolean,
        canAskAgain: Boolean = true,
    ) {
        if (_micUnavailableReason.value != null) return
        if (granted) {
            startListening()
        } else {
            _micState.value = MicState.NEEDS_PERMISSION
            _micNotices.tryEmit(if (canAskAgain) MIC_PERMISSION_DENIED else MIC_PERMISSION_BLOCKED)
        }
    }

    /**
     * Updates [micState] after a permission change made outside a mic tap (e.g. from Voice settings),
     * without opening the mic.
     */
    fun onMicPermissionResultWithoutListening(granted: Boolean) {
        if (_micUnavailableReason.value != null || _micState.value == MicState.LISTENING) return
        _micState.value = if (granted) MicState.IDLE else MicState.NEEDS_PERMISSION
    }

    /** Speaks [text] (suspends until done). Starting the mic interrupts it. */
    suspend fun say(text: String) {
        val unavailable = speechUnavailable.value
        if (unavailable == null) synthesizer.speak(text) else _speechNotices.tryEmit(unavailable)
    }

    fun stopSpeaking() = synthesizer.stop()

    private fun startListening() {
        refreshSpeechInput()
        _micUnavailableReason.value?.let { reason ->
            _micNotices.tryEmit(reason.userMessage)
            return
        }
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
        settingsJob?.cancel()
        speechCheckJob?.cancel()
        hintJob?.cancel()
        installedJob?.cancel()
        companionJob?.cancel()
        listenJob?.cancel()
        recognizer.cancel()
        synthesizer.stop()
        (recognizer as? AutoCloseable)?.close()
        (synthesizer as? AutoCloseable)?.close()
    }

    private fun currentUnavailableReason(): MicUnavailableReason? =
        if (!hasMicrophone) {
            MicUnavailableReason.NO_MICROPHONE
        } else if (!canListen) {
            MicUnavailableReason.NO_RECOGNIZER
        } else {
            micUnavailableReason(speechInput(), _settings.value.allowOnlineRecognition)
        }

    private fun initialMicState() =
        when {
            _micUnavailableReason.value != null -> MicState.UNAVAILABLE
            !hasMicPermission() -> MicState.NEEDS_PERMISSION
            else -> MicState.IDLE
        }

    companion object {
        /** A controller that does nothing: both halves are the no-op fallback. */
        fun noop(scope: CoroutineScope) = VoiceController(NoopSpeechSynthesizer(), NoopSpeechRecognizer(), scope)

        /** After the user refuses the microphone and Android can still ask (chat **Mic**). */
        const val MIC_PERMISSION_DENIED = "I need the microphone to hear you. Tap Mic and choose Allow, or just type."

        /** After "Don't ask again": Android won't show its prompt any more (chat **Mic**). */
        const val MIC_PERMISSION_BLOCKED =
            "The microphone is off for this app. Turn it on in App info › Permissions, or just type."

        /** PG-13 preview line for the settings screen. */
        const val PREVIEW_LINE = "Hi, it's me. This is how I'll sound when I read you my replies."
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

internal fun voiceStateFor(
    mic: MicState,
    speaking: Boolean,
): AvatarVoiceState =
    when {
        mic == MicState.LISTENING -> AvatarVoiceState.LISTENING
        speaking -> AvatarVoiceState.TALKING
        else -> AvatarVoiceState.IDLE
    }
