package com.kokannadian.companion.voice

import kotlinx.coroutines.sync.withLock

/** Fake TTS engine: records calls; the test drives the callbacks. */
class FakeTtsEngine(
    override val maxInputLength: Int = TtsEngine.DEFAULT_MAX_INPUT,
) : TtsEngine {
    val spoken = mutableListOf<Pair<String, String>>() // text to utteranceId
    var accept = true
    var stops = 0
    var shutdowns = 0

    /** When true, every accepted utterance immediately starts and finishes. */
    var autoComplete = false
    val listener: TtsEngine.Listener get() = l
    var voices: List<TtsVoice> = emptyList()
    var appliedRate = 1.0f
    var appliedPitch = 1.0f

    /** null = engine default. */
    var appliedVoice: String? = "untouched"

    override fun availableVoices() = voices

    override fun setVoice(name: String?): Boolean {
        if (name != null && voices.none { it.name == name }) return false
        appliedVoice = name
        return true
    }

    override fun setSpeechRate(rate: Float) {
        appliedRate = rate
    }

    override fun setPitch(pitch: Float) {
        appliedPitch = pitch
    }

    private lateinit var l: TtsEngine.Listener

    override fun speak(
        text: String,
        utteranceId: String,
    ): Boolean {
        if (!accept) return false
        spoken += text to utteranceId
        if (autoComplete) {
            listener.onStart(utteranceId)
            listener.onDone(utteranceId)
        }
        return true
    }

    override fun stop() {
        stops++
    }

    override fun shutdown() {
        shutdowns++
    }

    override fun setListener(listener: TtsEngine.Listener) {
        l = listener
    }

    fun lastId() = spoken.last().second
}

/** Fake recognizer engine: the test delivers results through [callback]. */
class FakeRecognizerEngine : RecognizerEngine {
    var starts = 0
    var stopListeningCalls = 0
    var cancels = 0
    var destroyed = false
    var callback: RecognizerEngine.Callback? = null

    override fun start(callback: RecognizerEngine.Callback) {
        starts++
        this.callback = callback
    }

    override fun stopListening() {
        stopListeningCalls++
    }

    override fun cancel() {
        cancels++
    }

    override fun destroy() {
        destroyed = true
    }
}

/** Scripted recognizer for controller tests. */
class FakePushToTalk : PushToTalkRecognizer {
    var listens = 0
    var stops = 0
    var cancels = 0
    var next: kotlinx.coroutines.CompletableDeferred<String?> = kotlinx.coroutines.CompletableDeferred()
    override val partialTranscript = kotlinx.coroutines.flow.MutableStateFlow("")

    override suspend fun listenOnce(): String? {
        listens++
        return next.await()
    }

    override fun stopListening() {
        stops++
    }

    override fun cancel() {
        cancels++
        next.complete(null)
    }
}

/** Synthesizer that records text and stop() calls and reports speaking state. */
class FakeSynth :
    com.kokannadian.companion.core.voice.SpeechSynthesizer,
    UtteranceEvents {
    val said = mutableListOf<String>()
    var stops = 0
    override val utteranceEvents = kotlinx.coroutines.flow.MutableSharedFlow<UtteranceEvent>()
    override val isSpeaking = kotlinx.coroutines.flow.MutableStateFlow(false)

    override suspend fun speak(text: String) {
        said += text
    }

    override fun stop() {
        stops++
        isSpeaking.value = false
    }
}

/** In-memory Preferences DataStore for JVM tests. */
class InMemoryPreferencesDataStore(
    initial: androidx.datastore.preferences.core.Preferences =
        androidx.datastore.preferences.core
            .emptyPreferences(),
) : androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> {
    private val state = kotlinx.coroutines.flow.MutableStateFlow(initial)
    private val mutex = kotlinx.coroutines.sync.Mutex()
    var writes = 0

    override val data: kotlinx.coroutines.flow.Flow<androidx.datastore.preferences.core.Preferences> = state

    override suspend fun updateData(
        transform: suspend (t: androidx.datastore.preferences.core.Preferences) -> androidx.datastore.preferences.core.Preferences,
    ): androidx.datastore.preferences.core.Preferences =
        mutex.withLock {
            transform(state.value).also {
                writes++
                state.value = it
            }
        }
}
