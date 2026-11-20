package com.kokannadian.companion.voice

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Why the phone can't speak replies right now. Found when the system TextToSpeech engine is bound
 * (`AndroidTtsEngine.open`, classified by [SpeechOutputCheck.classify]). Piper voices are routed through the same
 * engine ([RoutingTtsEngine] wraps the system engine), so none of these leaves Piper usable either.
 */
enum class SpeechOutputUnavailable {
    /** No text-to-speech engine is installed (`TextToSpeech.getEngines()` is empty). */
    NO_ENGINE,

    /** The engine reported `TextToSpeech.ERROR` from onInit, or didn't start within the init timeout. */
    INIT_FAILED,

    /** `setLanguage` said `LANG_MISSING_DATA` for the device language and for US English. */
    LANGUAGE_MISSING_DATA,

    /** `setLanguage` said `LANG_NOT_SUPPORTED` for the device language and for US English. */
    LANGUAGE_NOT_SUPPORTED,
}

/** What one `TextToSpeech.setLanguage` call returned, without Android's int codes. */
enum class TtsLanguageResult {
    AVAILABLE,
    MISSING_DATA,
    NOT_SUPPORTED,
    ;

    companion object {
        /** `LANG_AVAILABLE` (0), `LANG_COUNTRY_AVAILABLE` (1) and `LANG_COUNTRY_VAR_AVAILABLE` (2) are usable. */
        fun of(code: Int): TtsLanguageResult =
            when {
                code >= LANG_AVAILABLE -> AVAILABLE
                code == LANG_MISSING_DATA -> MISSING_DATA
                else -> NOT_SUPPORTED
            }

        /** The better of two tries (device language, then US English). */
        fun best(
            first: TtsLanguageResult,
            second: TtsLanguageResult?,
        ): TtsLanguageResult = listOfNotNull(first, second).minBy { it.ordinal }

        // android.speech.tts.TextToSpeech values (SpeechOutputCheckTest pins them).
        const val LANG_AVAILABLE = 0
        const val LANG_MISSING_DATA = -1
        const val LANG_NOT_SUPPORTED = -2
    }
}

/** What binding the system engine found. [enginesInstalled] is -1 when the engine list couldn't be read. */
data class TtsProbe(
    val enginesInstalled: Int,
    val initSucceeded: Boolean,
    val language: TtsLanguageResult?,
)

object SpeechOutputCheck {
    /**
     * Null when the engine can speak. A bind that didn't start (or gave no language result) is NO_ENGINE when the engine
     * list is empty, else INIT_FAILED; then the language decides. A bind that started and has the language counts as
     * working even if the engine list reads empty (some builds and test shadows don't list engines).
     */
    fun classify(probe: TtsProbe): SpeechOutputUnavailable? =
        when {
            !probe.initSucceeded || probe.language == null ->
                if (probe.enginesInstalled == 0) SpeechOutputUnavailable.NO_ENGINE else SpeechOutputUnavailable.INIT_FAILED
            probe.language == TtsLanguageResult.MISSING_DATA -> SpeechOutputUnavailable.LANGUAGE_MISSING_DATA
            probe.language == TtsLanguageResult.NOT_SUPPORTED -> SpeechOutputUnavailable.LANGUAGE_NOT_SUPPORTED
            else -> null
        }
}

/** The result of binding the system engine once. */
sealed interface TtsInitResult {
    data class Ready(
        val engine: TtsEngine,
    ) : TtsInitResult

    data class Unavailable(
        val reason: SpeechOutputUnavailable,
    ) : TtsInitResult
}

/** Whether speech output works, and a way to check again (e.g. on resume, back from the phone's settings). */
interface SpeechOutputMonitor {
    /** Null while speech output works. */
    val unavailable: StateFlow<SpeechOutputUnavailable?>

    /** Tries again if speech output is unavailable (does nothing while it works); returns the new state. */
    suspend fun recheck(): SpeechOutputUnavailable?
}

/**
 * A [TtsEngine] whose real engine can arrive later. Until [attach] it refuses everything (speak returns false, no
 * voices). The listener set by [EventedSpeechSynthesizer] is handed to each engine attached later.
 */
class RecoverableTtsEngine(
    initial: TtsEngine? = null,
) : TtsEngine {
    @Volatile private var engine: TtsEngine? = initial
    private var listener: TtsEngine.Listener? = null

    val attached: Boolean get() = engine != null

    fun attach(next: TtsEngine) {
        engine?.shutdown()
        listener?.let(next::setListener)
        engine = next
    }

    override fun speak(
        text: String,
        utteranceId: String,
    ): Boolean = engine?.speak(text, utteranceId) ?: false

    override fun stop() {
        engine?.stop()
    }

    override fun shutdown() {
        engine?.shutdown()
    }

    override val maxInputLength: Int get() = engine?.maxInputLength ?: TtsEngine.DEFAULT_MAX_INPUT

    override fun setListener(listener: TtsEngine.Listener) {
        this.listener = listener
        engine?.setListener(listener)
    }

    override fun availableVoices(): List<TtsVoice> = engine?.availableVoices().orEmpty()

    override fun setVoice(name: String?): Boolean = engine?.setVoice(name) ?: false

    override fun setSpeechRate(rate: Float) {
        engine?.setSpeechRate(rate)
    }

    override fun setPitch(pitch: Float) {
        engine?.setPitch(pitch)
    }

    override fun applyEngineSettings(settings: VoiceSettings) {
        engine?.applyEngineSettings(settings)
    }
}

/**
 * [SpeechOutputMonitor] for the system engine: starts from [initial] and, on [recheck] while unavailable, binds
 * again with [open]. A working engine is attached to [engine], so the same synthesizer speaks from then on.
 */
class SystemSpeechOutput(
    initial: TtsInitResult,
    private val engine: RecoverableTtsEngine,
    private val open: suspend () -> TtsInitResult,
) : SpeechOutputMonitor {
    private val _unavailable = MutableStateFlow((initial as? TtsInitResult.Unavailable)?.reason)
    override val unavailable: StateFlow<SpeechOutputUnavailable?> = _unavailable.asStateFlow()
    private val mutex = Mutex()

    init {
        (initial as? TtsInitResult.Ready)?.let { engine.attach(it.engine) }
    }

    override suspend fun recheck(): SpeechOutputUnavailable? =
        mutex.withLock {
            if (_unavailable.value == null) return@withLock null
            // Runs on resume, outside the start-up guard (#395): a re-bind that throws (an engine service refusing
            // the bind, say) keeps voice off with its current reason instead of crashing the app. Not logged (R14).
            val r =
                try {
                    open()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@withLock _unavailable.value
                }
            when (r) {
                is TtsInitResult.Ready -> {
                    engine.attach(r.engine)
                    _unavailable.value = null
                }
                is TtsInitResult.Unavailable -> _unavailable.value = r.reason
            }
            _unavailable.value
        }
}

/**
 * The no-voice copy (pronoun-free: any companion can be active), shown wherever a reply would have been spoken:
 * Settings › Voice, the debug "Play all companion voices" row, chat and the push-to-talk screen.
 */
object SpeechOutputCopy {
    const val MESSAGE = "Voice isn't available on this phone yet. Replies will show as text."

    fun detail(reason: SpeechOutputUnavailable): String =
        when (reason) {
            SpeechOutputUnavailable.NO_ENGINE -> "No text-to-speech engine is installed."
            SpeechOutputUnavailable.INIT_FAILED -> "The phone's text-to-speech engine didn't start."
            SpeechOutputUnavailable.LANGUAGE_MISSING_DATA -> "The voice data for your language isn't downloaded yet."
            SpeechOutputUnavailable.LANGUAGE_NOT_SUPPORTED -> "The text-to-speech engine doesn't support your language."
        }

    const val ACTION = "Set up voice"
    const val ACTION_LABEL = "Set up voice. Asks first, then opens the phone's speech settings or Google Play."
    const val DIALOG_TITLE = "Set up voice?"
    const val DIALOG_BODY =
        "Pick where to go. Nothing is installed or changed from here: you decide on the next screen, " +
            "then come back and voice turns on by itself."
    const val OPTION_SETTINGS = "Text-to-speech settings on this phone"
    const val OPTION_PLAY = "Speech Services by Google on Google Play"
    const val CONFIRM = "Open"
    const val CANCEL = "Not now"
    const val DISMISS = "OK"
    const val OPEN_FAILED = "That screen couldn't be opened on this phone."

    /** Everything above, for the pronoun and PG-13 checks. */
    val all: List<String>
        get() =
            listOf(
                MESSAGE,
                ACTION,
                ACTION_LABEL,
                DIALOG_TITLE,
                DIALOG_BODY,
                OPTION_SETTINGS,
                OPTION_PLAY,
                CONFIRM,
                CANCEL,
                DISMISS,
                OPEN_FAILED,
            ) +
                SpeechOutputUnavailable.entries.map(::detail)
}
