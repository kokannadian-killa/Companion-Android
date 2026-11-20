package com.kokannadian.companion.voice.android

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import com.kokannadian.companion.voice.BuildConfig
import com.kokannadian.companion.voice.TtsEngine
import com.kokannadian.companion.voice.piper.PiperVoiceFiles
import com.kokannadian.companion.voice.piper.PiperWorker
import com.kokannadian.companion.voice.piper.TextNormalizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * A downloaded Piper voice run by sherpa-onnx (native code bundled in the APK), streamed to an [AudioTrack].
 * Loading and synthesis happen on one worker thread. If the model fails to load, every utterance reports
 * onError before onStart, so [com.kokannadian.companion.voice.RoutingTtsEngine] re-speaks it on the system voice.
 */
class PiperTtsEngine(
    private val files: PiperVoiceFiles,
    private val numThreads: Int = 2,
) : TtsEngine {
    // speak() racing shutdown() is a safe no-op: PiperWorker refuses work once closed, and the native release is the
    // last task on the thread.
    private val worker = PiperWorker(Executors.newSingleThreadExecutor { r -> Thread(r, "piper-tts").apply { isDaemon = true } })
    private val generation = AtomicInteger()

    @Volatile private var listener: TtsEngine.Listener? = null

    @Volatile private var speed = 1.0f

    @Volatile private var broken = false

    @Volatile private var track: AudioTrack? = null
    private var tts: OfflineTts? = null

    override val maxInputLength: Int = 2000

    override fun speak(
        text: String,
        utteranceId: String,
    ): Boolean {
        if (broken || worker.isClosed) return false
        val gen = generation.get()
        return worker.submit { run(text, utteranceId, gen) }
    }

    override fun stop() {
        generation.incrementAndGet()
        track?.let {
            runCatching {
                it.pause()
                it.flush()
            }
        }
    }

    override fun shutdown() {
        if (worker.isClosed) return
        stop()
        worker.close {
            tts?.release()
            tts = null
        }
    }

    override fun setListener(listener: TtsEngine.Listener) {
        this.listener = listener
    }

    override fun setSpeechRate(rate: Float) {
        speed = rate
    }

    private fun load(): OfflineTts? {
        tts?.let { return it }
        if (worker.isClosed) return null // shutting down: don't load a voice only to release it
        return try {
            OfflineTts(
                config =
                    OfflineTtsConfig(
                        model =
                            OfflineTtsModelConfig(
                                vits =
                                    OfflineTtsVitsModelConfig(
                                        model = files.model.path,
                                        tokens = files.tokens.path,
                                        lexicon = files.lexicon.path,
                                    ),
                                numThreads = numThreads,
                            ),
                    ),
            ).also { tts = it }
        } catch (t: Throwable) {
            // UnsatisfiedLinkError, bad model (IllegalArgumentException), OOM
            Log.w(TAG, "Piper voice failed to load", t)
            broken = true
            null
        }
    }

    private fun run(
        text: String,
        id: String,
        gen: Int,
    ) {
        val l = listener ?: return
        if (gen != generation.get() || worker.isClosed) return l.onStopped(id)
        val engine = load() ?: return l.onError(id)
        val out = newTrack(engine.sampleRate())
        track = out
        var started = false
        var frames = 0L
        try {
            engine.generateWithCallback(TextNormalizer.normalize(text), sid = 0, speed = speed) { samples ->
                if (gen != generation.get()) return@generateWithCallback 0
                if (!started) {
                    started = true
                    out.play()
                    l.onStart(id)
                }
                frames += writeAll(out, samples, gen)
                if (gen == generation.get()) 1 else 0
            }
            if (!started) {
                if (gen != generation.get()) return l.onStopped(id)
                return l.onError(id) // nothing synthesized: let the router fall back
            }
            // Let the queued audio play out, or stop early.
            val deadline = System.currentTimeMillis() + frames * 1000 / engine.sampleRate() + 2000
            while (gen == generation.get() && out.playbackHeadPosition < frames && System.currentTimeMillis() < deadline) {
                Thread.sleep(10)
            }
            if (gen == generation.get()) l.onDone(id) else l.onStopped(id)
        } catch (t: Throwable) {
            Log.w(TAG, "Piper synthesis failed", t)
            l.onError(id)
        } finally {
            track = null
            runCatching {
                out.stop()
                out.release()
            }
        }
    }

    /** Writes without blocking forever, so stop() can always interrupt. Returns frames written. */
    private fun writeAll(
        out: AudioTrack,
        samples: FloatArray,
        gen: Int,
    ): Int {
        var off = 0
        while (off < samples.size && gen == generation.get()) {
            val n = out.write(samples, off, samples.size - off, AudioTrack.WRITE_NON_BLOCKING)
            if (n < 0) return off
            if (n == 0) Thread.sleep(5)
            off += n
        }
        return off
    }

    private fun newTrack(sampleRate: Int): AudioTrack {
        val min = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        return AudioTrack
            .Builder()
            .setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            ).setAudioFormat(
                AudioFormat
                    .Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            ).setBufferSizeInBytes(maxOf(min, sampleRate * 4 / 2)) // ~0.5 s
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    companion object {
        private const val TAG = "PiperTtsEngine"

        /** ABIs whose sherpa-onnx library is in the APK: arm64-v8a by default, more with -PallAbis (docs/BUILD-ABIS.md). */
        val SUPPORTED_ABIS: Set<String> =
            BuildConfig.SHERPA_ABIS
                .split(',')
                .filter(String::isNotBlank)
                .toSet()

        fun isSupportedDevice(): Boolean = Build.SUPPORTED_ABIS.any { it in SUPPORTED_ABIS }
    }
}
