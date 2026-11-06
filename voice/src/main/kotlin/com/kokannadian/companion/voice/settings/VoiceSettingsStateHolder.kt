package com.kokannadian.companion.voice.settings

import com.kokannadian.companion.voice.BuildConfig
import com.kokannadian.companion.voice.CompanionAudition
import com.kokannadian.companion.voice.MicUnavailableReason
import com.kokannadian.companion.voice.SpeechOutputUnavailable
import com.kokannadian.companion.voice.TtsEngineChoice
import com.kokannadian.companion.voice.TtsVoice
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.VoiceSettings
import com.kokannadian.companion.voice.VoiceSettingsRepository
import com.kokannadian.companion.voice.VoiceSetupPrompt
import com.kokannadian.companion.voice.VoiceSetupTarget
import com.kokannadian.companion.voice.piper.DownloadRequest
import com.kokannadian.companion.voice.piper.PartialClearRequest
import com.kokannadian.companion.voice.piper.PiperInstallState
import com.kokannadian.companion.voice.piper.PiperVoice
import com.kokannadian.companion.voice.piper.PiperVoiceManager
import com.kokannadian.companion.voice.piper.RemovalRequest
import com.kokannadian.companion.voice.piper.partialBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Where the mic permission stands, for the explainer card. */
enum class MicPermissionStatus {
    GRANTED,

    /** Never asked, or the system will still show the prompt: show "Allow microphone". */
    CAN_REQUEST,

    /** Denied with "don't ask again" (or denied twice): only App settings can grant it. */
    PERMANENTLY_DENIED,
}

/**
 * Android only tells us "permanently denied" indirectly: we asked before, it isn't granted, and the system no
 * longer wants a rationale shown (shouldShowRequestPermissionRationale == false).
 */
fun micPermissionStatus(
    granted: Boolean,
    requestedBefore: Boolean,
    shouldShowRationale: Boolean,
): MicPermissionStatus =
    when {
        granted -> MicPermissionStatus.GRANTED
        !requestedBefore || shouldShowRationale -> MicPermissionStatus.CAN_REQUEST
        else -> MicPermissionStatus.PERMANENTLY_DENIED
    }

data class VoiceSettingsUiState(
    val settings: VoiceSettings = VoiceSettings(),
    /** Installed system voices; the picker adds a "System default" entry (voiceName == null) on top. */
    val voices: List<TtsVoice> = emptyList(),
    val canSpeak: Boolean = false,
    val canListen: Boolean = false,
    val mic: MicPermissionStatus = MicPermissionStatus.CAN_REQUEST,
    val previewing: Boolean = false,
    /** Why the mic can't listen right now (null when it can). */
    val micUnavailableReason: MicUnavailableReason? = null,
    /** Offered (commercial-licence) Piper voices and their install state. Empty when Piper isn't wired in. */
    val piperVoices: List<PiperVoiceRow> = emptyList(),
    /** Approval dialog to show: nothing is downloaded until the user approves it. */
    val pendingDownload: DownloadRequest? = null,
    /** Removal confirmation to show. */
    val pendingRemoval: RemovalRequest? = null,
    /** "Clear partial download" confirmation to show. */
    val pendingPartialClear: PartialClearRequest? = null,
    /** The active companion's own Piper voice id (RosterVoices), or null when there is no companion hint. */
    val companionPiperVoiceId: String? = null,
    /** Debug builds only: show the "Play all companion voices" row. Always false in release. */
    val playAllAvailable: Boolean = false,
    /** "Play all companion voices" is running (debug only). */
    val playingAll: Boolean = false,
    /** Who it's playing now, e.g. "Kai (John)" or "Kai (system voice)"; null between companions or when stopped. */
    val nowPlaying: CompanionAudition? = null,
    /** Why the phone can't speak (shown with "Set up voice"); null while it can. [canSpeak] is false whenever it's set. */
    val speechUnavailable: SpeechOutputUnavailable? = null,
    /** The "Set up voice?" confirm dialog's selected option while it's open; null when it's closed. */
    val voiceSetup: VoiceSetupTarget? = null,
) {
    /** "Match my companion" is in effect: the companion has its own voice and the user hasn't picked one. */
    val followsCompanion: Boolean get() = settings.piperFollowsCompanion && companionPiperVoiceId != null

    /** The voice Piper speaks with if it is installed (the companion's own, or the user's pick); else null. */
    private val effectivePiperVoiceId: String?
        get() = if (followsCompanion) companionPiperVoiceId else settings.piperVoiceId

    /** The Piper voice in use if it is installed; otherwise Piper falls back to the system voice. */
    val activePiperVoice: PiperVoice?
        get() =
            piperVoices
                .firstOrNull { it.voice.id == effectivePiperVoiceId && it.state == PiperInstallState.Installed }
                ?.voice

    /** The companion's own voice (installed or not), for the "Match my companion" row. */
    val companionPiperVoice: PiperVoice? get() = piperVoices.firstOrNull { it.voice.id == companionPiperVoiceId }?.voice

    /** Label of the selected voice, falling back to default if the saved voice was uninstalled. */
    val selectedVoice: TtsVoice? get() = voices.firstOrNull { it.name == settings.voiceName }
}

data class PiperVoiceRow(
    val voice: PiperVoice,
    val state: PiperInstallState,
) {
    /** Bytes of an unfinished download on disk (after a failure, or left from an earlier run). */
    val partialBytes: Long get() = state.partialBytes

    /** Show "Clear partial download (size)" whenever partial files exist and nothing is downloading. */
    val canClearPartial: Boolean get() = partialBytes > 0
}

private data class PiperDialogs(
    val download: DownloadRequest? = null,
    val removal: RemovalRequest? = null,
    val partialClear: PartialClearRequest? = null,
)

/**
 * State holder behind [VoiceSettingsSection]. Writes go to [repository] (DataStore); the [voice] controller
 * follows the repository, so rate, pitch, voice and "speak replies" apply to the live speaker.
 *
 * [hasMicPermission] reads the real permission; the screen passes shouldShowRequestPermissionRationale
 * into [refreshMicPermission] / [onMicPermissionResult], which only an Activity can answer.
 *
 * [voiceHints] is the active companion's `CompanionProfile.voiceHint` (e.g. `CompanionSettings.active.map
 * { it.profile.voiceHint }`), bound the same way chat binds it, so the preview sounds like that companion. The screen
 * still shows and saves the user's own values; a voice the user picked overrides the hint, and null means the default.
 */
class VoiceSettingsStateHolder(
    private val repository: VoiceSettingsRepository,
    private val voice: VoiceController,
    private val scope: CoroutineScope,
    private val hasMicPermission: () -> Boolean,
    /** Downloaded Piper voices (`PiperVoices.manager(context)` on Android); null hides the Piper option. */
    private val piper: PiperVoiceManager? = null,
    /** The active companion's voice hint; null (no companion info) keeps the plain settings. */
    voiceHints: Flow<String?>? = null,
    /**
     * Debug tools ("Play all companion voices"). Defaults to this module's `BuildConfig.DEBUG`, so release builds never
     * show or run them; tests inject it.
     */
    private val debugTools: Boolean = DEFAULT_DEBUG_TOOLS,
) {
    private val playingAll = MutableStateFlow(false)
    private var playAllJob: Job? = null
    private val setupPrompt = VoiceSetupPrompt()

    private val dialogs = MutableStateFlow(PiperDialogs())
    private val voices = MutableStateFlow(voice.availableVoices())
    private val granted = MutableStateFlow(hasMicPermission())
    private val rationale = MutableStateFlow(false)
    private val previewing = MutableStateFlow(false)
    private var previewJob: Job? = null

    init {
        voice.bindSettings(repository.settings)
        voiceHints?.let(voice::bindVoiceHint) // same companion voice style as chat replies
        // Voice came back (e.g. an engine was installed): list its voices, and close a setup dialog left open.
        scope.launch {
            voice.speechUnavailable.collect {
                if (it == null) {
                    setupPrompt.dismiss()
                    refreshVoices()
                }
            }
        }
    }

    val uiState: StateFlow<VoiceSettingsUiState> =
        combine(
            combine(
                combine(repository.settings, voices, granted, rationale, previewing) { s, v, g, r, p ->
                    VoiceSettingsUiState(
                        settings = s,
                        voices = v,
                        canSpeak = voice.canSpeak,
                        canListen = voice.canListen,
                        mic = micPermissionStatus(g, s.micPermissionRequested, r),
                        previewing = p,
                    )
                },
                voice.micUnavailableReason,
                piper?.states ?: flowOf(emptyMap()),
                dialogs,
                voice.companionPiperVoice,
            ) { state, reason, piperStates, d, companionVoice ->
                state.copy(
                    micUnavailableReason = reason,
                    companionPiperVoiceId = companionVoice,
                    piperVoices = piper?.voices.orEmpty().map { PiperVoiceRow(it, piperStates[it.id] ?: PiperInstallState.NotInstalled()) },
                    pendingDownload = d.download,
                    pendingRemoval = d.removal,
                    pendingPartialClear = d.partialClear,
                )
            },
            playingAll,
            voice.audition,
            voice.speechUnavailable,
            setupPrompt.choice,
        ) { state, all, now, unavailable, setup ->
            state.copy(
                canSpeak = unavailable == null,
                speechUnavailable = unavailable,
                voiceSetup = setup.takeIf { unavailable != null },
                playAllAvailable = debugTools,
                playingAll = debugTools && all,
                nowPlaying = now.takeIf { debugTools },
            )
        }.stateIn(
            scope,
            SharingStarted.Eagerly,
            VoiceSettingsUiState(
                canSpeak = voice.canSpeak,
                canListen = voice.canListen,
                micUnavailableReason = voice.micUnavailableReason.value,
                playAllAvailable = debugTools,
                speechUnavailable = voice.speechUnavailable.value,
            ),
        )

    fun setSpeakReplies(enabled: Boolean) = write { repository.setSpeakReplies(enabled) }

    /** null = system default voice. */
    fun selectVoice(name: String?) = write { repository.setVoice(name) }

    fun setSpeechRate(rate: Float) = write { repository.setSpeechRate(rate) }

    fun setPitch(pitch: Float) = write { repository.setPitch(pitch) }

    /** "Allow online speech recognition" (off by default). The UI shows the disclosure next to the switch. */
    fun setAllowOnlineRecognition(allowed: Boolean) = write { repository.setAllowOnlineRecognition(allowed) }

    fun setEngine(engine: TtsEngineChoice) = write { repository.setEngine(engine) }

    /**
     * Uses an installed Piper voice for every companion (and switches the engine to Piper): the user's pick
     * overrides each companion's own voice, so "Match my companion" turns off.
     */
    fun selectPiperVoice(id: String) {
        if (piper?.isInstalled(id) != true) return
        write {
            repository.pickPiperVoice(id)
            repository.setEngine(TtsEngineChoice.PIPER)
        }
    }

    /** "Match my companion": each companion uses its own Piper voice once downloaded (system voice until then). */
    fun followCompanionVoice() =
        write {
            repository.setPiperFollowsCompanion(true)
            repository.setEngine(TtsEngineChoice.PIPER)
        }

    /** Opens the approval dialog (name, size, source, licence). Downloads nothing. */
    fun requestPiperDownload(id: String) {
        val request = piper?.requestDownload(id) ?: return
        dialogs.value = dialogs.value.copy(download = request)
    }

    /** The user tapped "Download" in the approval dialog. */
    fun approvePendingDownload() {
        val request = dialogs.value.download ?: return
        dialogs.value = dialogs.value.copy(download = null)
        val job = piper?.download(request.approve()) ?: return
        val id = request.voice.id
        scope.launch {
            job.join()
            if (piper.isInstalled(id) && uiState.value.settings.piperVoiceId == null) repository.setPiperVoice(id)
        }
    }

    fun dismissPendingDownload() {
        dialogs.value = dialogs.value.copy(download = null)
    }

    /** The user's Cancel: stops the download and deletes that voice's partial files. */
    fun cancelPiperDownload(id: String) {
        piper?.cancel(id)
    }

    /** Opens the "Clear partial download" confirmation (shows the size). Deletes nothing. */
    fun requestClearPartial(id: String) {
        val request = piper?.requestClearPartial(id) ?: return
        dialogs.value = dialogs.value.copy(partialClear = request)
    }

    /** The user tapped "Clear" in the confirmation: deletes only that voice's unfinished download files. */
    fun confirmPendingPartialClear() {
        val request = dialogs.value.partialClear ?: return
        dialogs.value = dialogs.value.copy(partialClear = null)
        val manager = piper ?: return
        scope.launch { manager.clearPartial(request.confirm()) }
    }

    fun dismissPendingPartialClear() {
        dialogs.value = dialogs.value.copy(partialClear = null)
    }

    /** Opens the removal confirmation. Deletes nothing. */
    fun requestPiperRemoval(id: String) {
        val request = piper?.requestRemoval(id) ?: return
        dialogs.value = dialogs.value.copy(removal = request)
    }

    /** The user tapped "Remove" in the confirmation: deletes only that voice's downloaded data. */
    fun confirmPendingRemoval() {
        val request = dialogs.value.removal ?: return
        dialogs.value = dialogs.value.copy(removal = null)
        val manager = piper ?: return
        scope.launch {
            manager.remove(request.confirm())
            if (uiState.value.settings.piperVoiceId == request.voice.id) repository.setPiperVoice(null)
        }
    }

    fun dismissPendingRemoval() {
        dialogs.value = dialogs.value.copy(removal = null)
    }

    fun resetToDefaults() = write { repository.resetVoice() }

    /** Re-reads the installed voices (e.g. after the user installs one in system TTS settings). */
    fun refreshVoices() {
        voices.value = voice.availableVoices()
    }

    /**
     * Debug builds only: plays the preview line as each roster companion in turn (Maya, Juno, Kai, Rowan), each with
     * their own voice style and their own Piper voice if downloaded, else the system voice. Tapping again stops it.
     * Saves nothing: the user's voice, engine and "Match my companion" stay as they are. No-op in release builds.
     */
    fun togglePlayAllCompanionVoices() {
        if (!debugTools) return
        if (playAllJob?.isActive == true) {
            stopPlayAll()
            return
        }
        stopPreview()
        playAllJob =
            scope.launch {
                playingAll.value = true
                try {
                    voice.auditionCompanions()
                } finally {
                    playingAll.value = false
                }
            }
    }

    private fun stopPlayAll() {
        if (playAllJob?.isActive != true) return
        playAllJob?.cancel() // cancel first so the next companion doesn't start when speech stops
        voice.stopSpeaking()
        playingAll.value = false
    }

    private fun stopPreview() {
        if (previewJob?.isActive != true) return
        voice.stopSpeaking()
        previewJob?.cancel()
        previewing.value = false
    }

    /** Speaks the preview line with the saved settings, shaped by the active companion's voice hint; tapping again stops it. */
    fun togglePreview() {
        stopPlayAll()
        if (previewJob?.isActive == true) {
            voice.stopSpeaking()
            previewJob?.cancel()
            previewing.value = false
            return
        }
        previewJob =
            scope.launch {
                previewing.value = true
                try {
                    voice.preview()
                } finally {
                    previewing.value = false
                }
            }
    }

    /** "Set up voice": opens the confirm dialog only. Nothing is opened until [confirmVoiceSetup]. */
    fun requestVoiceSetup() {
        val reason = voice.speechUnavailable.value ?: return
        setupPrompt.request(reason)
    }

    fun chooseVoiceSetup(target: VoiceSetupTarget) = setupPrompt.choose(target)

    fun dismissVoiceSetup() = setupPrompt.dismiss()

    /** The dialog's **Open**: the target the screen should open now, or null if no dialog was open. */
    fun confirmVoiceSetup(): VoiceSetupTarget? = setupPrompt.confirm()

    /** Call when the screen resumes (e.g. back from the phone's speech settings): voice turns on if it works now. */
    fun refreshSpeechOutput() {
        voice.refreshSpeechOutput()
    }

    /** Call right before launching the system permission prompt. */
    fun onMicPermissionRequested() = write { repository.markMicPermissionRequested() }

    fun onMicPermissionResult(
        isGranted: Boolean,
        shouldShowRationale: Boolean,
    ) {
        granted.value = isGranted
        rationale.value = shouldShowRationale
        voice.onMicPermissionResultWithoutListening(isGranted)
    }

    /** Call when the screen (re)appears, e.g. back from App settings. */
    fun refreshMicPermission(shouldShowRationale: Boolean) {
        voice.refreshSpeechInput()
        granted.value = hasMicPermission()
        rationale.value = shouldShowRationale
        voice.onMicPermissionResultWithoutListening(granted.value)
    }

    private fun write(block: suspend () -> Unit) {
        scope.launch { block() }
    }
}

/** The holder's default for debug tools: true only in debug builds of `:voice`. */
internal val DEFAULT_DEBUG_TOOLS: Boolean = BuildConfig.DEBUG
