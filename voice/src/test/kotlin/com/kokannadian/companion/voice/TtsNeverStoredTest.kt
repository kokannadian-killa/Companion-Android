package com.kokannadian.companion.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Synthesized speech is played and never stored (docs/EU-AI-OUTPUT-MARKING-SPEC.md, option D1; docs/VOICE.md,
 * "TTS audio is never stored"). A static guard over the source: comments are stripped, then
 *
 * 1. no audio sink anywhere in app/, voice/ or core/ main code: `synthesizeToFile`, `MediaRecorder`, `MediaMuxer`,
 *    `AudioRecord`, sherpa-onnx's `GeneratedAudio` (its `save()` writes a WAV), `AudioTrack.MODE_STATIC`;
 * 2. in voice/ main code, no whole-utterance sherpa `generate(` (only the streaming `generateWithCallback`) and no
 *    audio file names (`.wav`, `.pcm`, `.mp3`, ...);
 * 3. file-writing APIs in voice/ main code only in [VOICE_DATA_WRITERS] (downloaded voice data, never audio), and no
 *    file that plays or synthesizes speech, in voice/ or app/core voice hookups, writes files at all;
 * 4. the two engines keep their shape: the system voice calls `TextToSpeech.speak`, Piper streams to an `AudioTrack`.
 *
 * The runtime half (a real speak leaves no new files) is :app's TtsNeverStoredRuntimeTest (Robolectric).
 */
class TtsNeverStoredTest {
    private val repo = File("..").canonicalFile

    private fun sources(dir: String): List<File> =
        File(repo, dir)
            .walkTopDown()
            .filter { it.isFile && it.extension in setOf("kt", "java") && "/build/" !in it.path }
            .toList()

    private fun rel(f: File) = f.relativeTo(repo).path

    private val voiceMain by lazy { sources("voice/src/main") }
    private val allMain by lazy { listOf("app/src/main", "voice/src/main", "core/src/main").flatMap(::sources) }

    @Test fun guardScansTheRealSources() {
        assertTrue("voice/ scanned: ${voiceMain.size}", voiceMain.size > 20)
        val names = voiceMain.map { it.name }.toSet()
        listOf("PiperTtsEngine.kt", "AndroidTtsEngine.kt", "RoutingTtsEngine.kt", "EventedSpeechSynthesizer.kt", "VoiceController.kt")
            .forEach { assertTrue("missing $it", it in names) }
        assertTrue(allMain.any { rel(it).endsWith("app/chat/ChatVoiceBridge.kt") })
    }

    @Test fun noAudioSinkAnywhereInMainCode() {
        val hits = allMain.flatMap { f -> audioSinks(code(f)).map { "${rel(f)}: $it" } }
        assertEquals("synthesized audio must never be written or recorded", emptyList<String>(), hits)
    }

    @Test fun voiceCodeNeverSynthesizesWholeClipsOrNamesAudioFiles() {
        val hits = voiceMain.flatMap { f -> voiceOnlySinks(code(f)).map { "${rel(f)}: $it" } }
        assertEquals(emptyList<String>(), hits)
    }

    @Test fun onlyVoiceDataCodeWritesFilesInVoice() {
        val writers = voiceMain.filter { fileWrites(code(it)).isNotEmpty() }.map(::rel).toSet()
        assertEquals("file writes in voice/ outside the voice-data allowlist", emptySet<String>(), writers - VOICE_DATA_WRITERS.keys)
        // A stale allowlist entry fails too, so the list never grows quietly.
        assertEquals("allowlisted but no longer writing", emptySet<String>(), VOICE_DATA_WRITERS.keys - writers)
        VOICE_DATA_WRITERS.keys.forEach { path ->
            val speech = speechApis(code(File(repo, path)))
            assertEquals("$path writes files and must not touch synthesized audio", emptyList<String>(), speech)
        }
    }

    @Test fun codeThatSpeaksNeverWritesFiles() {
        val speaking = allMain.filter { speechApis(code(it)).isNotEmpty() || voiceHookups(code(it)) }
        assertTrue("speaking code found: ${speaking.map(::rel)}", speaking.size >= 6)
        val hits = speaking.flatMap { f -> fileWrites(code(f)).map { "${rel(f)}: $it" } }
        assertEquals(emptyList<String>(), hits)
    }

    @Test fun enginesKeepTheirPlayOnlyShape() {
        val system = code(File(repo, "voice/src/main/kotlin/com/kokannadian/companion/voice/android/AndroidTtsEngine.kt"))
        assertTrue(system.contains("tts.speak("))
        val piper = code(File(repo, "voice/src/main/kotlin/com/kokannadian/companion/voice/android/PiperTtsEngine.kt"))
        assertTrue(piper.contains("generateWithCallback("))
        assertTrue(piper.contains("AudioTrack.MODE_STREAM"))
        assertTrue(Regex("""\bout\.write\(samples""").containsMatchIn(piper))
    }

    /** The detectors catch each pattern they promise to, so a green run is not a vacuous one. */
    @Test fun detectorsCatchPlantedWrites() {
        listOf(
            "tts.synthesizeToFile(text, Bundle(), file, id)",
            "val r = MediaRecorder(context)",
            "val m = MediaMuxer(path, 0)",
            "val rec = AudioRecord(src, 16000, ch, enc, n)",
            "val a: GeneratedAudio = x",
            ".setTransferMode(AudioTrack.MODE_STATIC)",
        ).forEach { assertTrue(it, audioSinks(it).isNotEmpty()) }
        listOf("val a = engine.generate(text, sid = 0)", "File(dir, \"reply.wav\")", "\"out.pcm\"", "\"x.mp3\"")
            .forEach { assertTrue(it, voiceOnlySinks(it).isNotEmpty()) }
        assertTrue(voiceOnlySinks("engine.generateWithCallback(text) { 1 }").isEmpty())
        listOf(
            "FileOutputStream(f).use { it.write(bytes) }",
            "f.writeBytes(pcm)",
            "f.outputStream().use { }",
            "f.appendBytes(b)",
            "Files.write(p, b)",
            "RandomAccessFile(f, \"rw\")",
            "context.openFileOutput(\"a\", 0)",
            "File.createTempFile(\"a\", \"b\")",
            "f.bufferedWriter().use { }",
        ).forEach { assertTrue(it, fileWrites(it).isNotEmpty()) }
        assertTrue(fileWrites("out.write(samples, off, n, AudioTrack.WRITE_NON_BLOCKING)").isEmpty())
        assertTrue(audioSinks("// tts.synthesizeToFile(...) is never used\n".let(::stripComments)).isEmpty())
    }

    companion object {
        /** voice/ files allowed to write files, and what they write. None of them may touch synthesized audio. */
        val VOICE_DATA_WRITERS: Map<String, String> =
            mapOf(
                "voice/src/main/kotlin/com/kokannadian/companion/voice/piper/VoiceDataDownloader.kt" to
                    "downloaded Piper voice data (.part, then renamed into place)",
                "voice/src/main/kotlin/com/kokannadian/companion/voice/piper/PiperVoiceManager.kt" to
                    "the install marker and the on-device pronunciation lexicon",
            )

        private val AUDIO_SINKS =
            listOf(
                Regex("""\bsynthesizeToFile\b"""),
                Regex("""\bMediaRecorder\b"""),
                Regex("""\bMediaMuxer\b"""),
                Regex("""\bAudioRecord\b"""),
                Regex("""\bGeneratedAudio\b"""),
                Regex("""\bMODE_STATIC\b"""),
            )
        private val VOICE_ONLY_SINKS =
            listOf(
                Regex("""\.generate\("""),
                Regex("""\.(wav|pcm|mp3|ogg|opus|m4a|aac|flac|amr|3gp)\b"""),
            )
        private val FILE_WRITES =
            listOf(
                Regex("""\bFileOutputStream\b"""),
                Regex("""\bFileWriter\b"""),
                Regex("""\bRandomAccessFile\b"""),
                Regex("""\bopenFileOutput\b"""),
                Regex("""\bcreateTempFile\b"""),
                Regex("""\.(writeBytes|writeText|appendBytes|appendText|outputStream|bufferedWriter|printWriter|writer|sink)\("""),
                Regex("""\bFiles\.(write|writeString|newOutputStream|newBufferedWriter|copy|createTempFile)\b"""),
                Regex("""\bokio\b"""),
            )
        private val SPEECH_APIS =
            listOf(
                Regex("""\bAudioTrack\b"""),
                Regex("""\bTextToSpeech\b"""),
                Regex("""\bOfflineTts\b"""),
                Regex("""\bgenerateWithCallback\b"""),
                Regex("""\bTtsEngine\b"""),
            )

        /** app/ and core/ voice hookups: anything that drives speaking through the voice seam. */
        private val HOOKUPS = Regex("""\b(VoiceController|SpeechSynthesizer|EventedSpeechSynthesizer|sayReply)\b""")

        fun audioSinks(code: String) = AUDIO_SINKS.flatMap { r -> r.findAll(code).map { it.value } }

        fun voiceOnlySinks(code: String) = VOICE_ONLY_SINKS.flatMap { r -> r.findAll(code).map { it.value } }

        fun fileWrites(code: String) = FILE_WRITES.flatMap { r -> r.findAll(code).map { it.value } }

        fun speechApis(code: String) = SPEECH_APIS.flatMap { r -> r.findAll(code).map { it.value } }

        fun voiceHookups(code: String) = HOOKUPS.containsMatchIn(code)

        fun code(f: File) = stripComments(f.readText())

        /** Drops block and line comments (KDoc may name the banned APIs to explain why they are banned). */
        fun stripComments(src: String): String =
            src
                .replace(Regex("""/\*[\s\S]*?\*/"""), " ")
                .lines()
                .joinToString("\n") { line -> line.replace(Regex("""(^|\s)//.*$"""), "") }
    }
}
