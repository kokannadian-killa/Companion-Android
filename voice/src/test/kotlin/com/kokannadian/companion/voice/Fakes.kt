package com.kokannadian.companion.voice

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
