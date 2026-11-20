package com.kokannadian.companion.app.chat

import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.core.voice.SpeechRecognizer
import com.kokannadian.companion.core.voice.SpeechSynthesizer
import com.kokannadian.companion.voice.VoiceController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.io.IOException

/**
 * ChatViewModel's voice start-up (startChatVoice): a voice stack that throws while starting must leave the chat
 * text-only (voice null, so no Mic, no Stop reading, no voice notices) instead of crashing the app on launch.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatVoiceStartTest {
    private class CountingSpeaker : SpeechSynthesizer {
        var stops = 0

        override suspend fun speak(text: String) = Unit

        override fun stop() {
            stops++
        }
    }

    private class SilentMic : SpeechRecognizer {
        override suspend fun listenOnce(): String? = null

        override fun cancel() = Unit
    }

    private val chat = MutableStateFlow(ChatUiState())
    private val sent = mutableListOf<String>()

    @Test fun throwingFactoryGivesTextOnlyChatAndReportsTheCause() =
        runTest(UnconfinedTestDispatcher()) {
            val failures = mutableListOf<Throwable>()
            val boom = IOException("voice marker unreadable")
            val voice =
                startChatVoice(
                    create = { throw boom },
                    setUp = {
                        fail("setUp must not run without a controller")
                        error("unreachable")
                    },
                    onFailure = { failures += it },
                )
            assertNull(voice) // the screen's `voice` stays null: text-only, Mic hidden
            assertEquals(listOf<Throwable>(boom), failures)
        }

    @Test fun anyThrowableFromTheFactoryIsContained() =
        runTest(UnconfinedTestDispatcher()) {
            val failures = mutableListOf<Throwable>()
            listOf(SecurityException("bind refused"), IllegalStateException("tts"), UnsatisfiedLinkError("lib")).forEach { t ->
                assertNull(startChatVoice(create = { throw t }, setUp = { error("unreachable") }, onFailure = { failures += it }))
            }
            assertEquals(3, failures.size)
        }

    @Test fun failureWhileBindingClosesTheBuiltControllerAndStaysTextOnly() =
        runTest(UnconfinedTestDispatcher()) {
            val speaker = CountingSpeaker()
            val failures = mutableListOf<Throwable>()
            val voice =
                startChatVoice(
                    create = { VoiceController(speaker, SilentMic(), backgroundScope) },
                    setUp = { throw IllegalArgumentException("bad settings flow") },
                    onFailure = { failures += it },
                )
            assertNull(voice)
            assertEquals(1, failures.size)
            assertTrue("the half-built controller is closed (stops its synthesizer)", speaker.stops > 0)
        }

    @Test fun cancellationIsRethrownNotSwallowed() =
        runTest(UnconfinedTestDispatcher()) {
            val failures = mutableListOf<Throwable>()
            try {
                startChatVoice(create = { throw CancellationException("screen closed") }, setUp = { error("unreachable") }) {
                    failures += it
                }
                fail("cancellation must propagate")
            } catch (_: CancellationException) {
                // expected
            }
            assertTrue("cancellation is not reported as a voice failure", failures.isEmpty())
        }

    @Test fun fatalVmErrorsStillCrashSoTheCrashRecorderSeesThem() =
        runTest(UnconfinedTestDispatcher()) {
            val failures = mutableListOf<Throwable>()
            val speaker = CountingSpeaker()
            try {
                startChatVoice(
                    create = { VoiceController(speaker, SilentMic(), backgroundScope) },
                    setUp = { throw OutOfMemoryError("test") },
                    onFailure = { failures += it },
                )
                fail("a VirtualMachineError must propagate")
            } catch (_: OutOfMemoryError) {
                // expected: not contained, so LastCrash (#393) records it
            }
            assertTrue("not reported as a voice failure", failures.isEmpty())
            assertTrue("the built controller is still closed", speaker.stops > 0)
        }

    @Test fun workingFactoryStillGivesVoice() =
        runTest(UnconfinedTestDispatcher()) {
            var built: VoiceController? = null
            val voice =
                startChatVoice(
                    create = { VoiceController(CountingSpeaker(), SilentMic(), backgroundScope).also { built = it } },
                    setUp = { c -> ChatVoice(c, ChatVoiceBridge(c, chat, { sent += it }, backgroundScope)) },
                    onFailure = { fail("no failure expected: $it") },
                )
            assertNotNull(voice)
            assertSame(built, voice!!.controller)
        }

    @Test fun `ChatViewModel starts voice only through the guard and the screen runs text-only without it`() {
        val main = File("src/main/kotlin/com/kokannadian/companion/app/chat")
        val vm = File(main, "ChatViewModel.kt").readText()
        val init = vm.substringAfter("init {").substringBefore("override fun onCleared")
        assertTrue(init.contains("startChatVoice("))
        assertTrue(init.contains("create = { VoiceFactory.create(app, viewModelScope) }"))
        // R14: nothing is logged by default (no Log call anywhere on this path).
        assertTrue(vm.contains("onFailure: (Throwable) -> Unit = {},"))
        val factory = File("../voice/src/main/kotlin/com/kokannadian/companion/voice/android/VoiceFactory.kt").readText()
        assertFalse(factory.contains("Log."))
        assertEquals("VoiceFactory.create is called only inside the guard", 1, Regex("VoiceFactory\\.create\\(").findAll(vm).count())
        // With voice null: no Mic, no voice notices, no Stop reading; the avatar falls back to the chat's pose.
        val screen = File(main, "ChatScreen.kt").readText()
        listOf(
            "chatVoice?.let { MicNotice(it) }",
            "chatVoice?.let { SpeechNotice(it) }",
            "chatVoice?.let { StopReading(it) }",
            "chatVoice?.takeIf { showsMicButton(it.controller) }?.let { MicButton(",
            "?.value ?: state.avatar",
        ).forEach { assertTrue(it, screen.contains(it)) }
        assertFalse("no non-null assertion on the screen's voice", screen.contains("chatVoice!!"))
    }

    @Test fun theGuardReturnsWhateverTheScreenBuilds() =
        runTest(UnconfinedTestDispatcher()) {
            // The push-to-talk screen gets its controller and session back as a pair.
            val started =
                startChatVoice(
                    create = { VoiceController(CountingSpeaker(), SilentMic(), backgroundScope) },
                    setUp = { c -> c to "session" },
                )
            assertEquals("session", started?.second)
            val failed: Pair<VoiceController, String>? =
                startChatVoice(create = { throw SecurityException("bind refused") }, setUp = { c -> c to "session" })
            assertNull(failed)
        }

    @Test fun `push-to-talk starts voice only through the guard and falls back to the text chat`() {
        val activity = File("src/main/kotlin/com/kokannadian/companion/app/overlay/voice/PushToTalkActivity.kt").readText()
        assertTrue(activity.contains("startChatVoice("))
        assertTrue(activity.contains("create = { VoiceFactory.create(applicationContext, lifecycleScope) }"))
        assertEquals("VoiceFactory.create is called only inside the guard", 1, Regex("VoiceFactory\\.create\\(").findAll(activity).count())
        // The binds and the session are built inside the guard too, and a failure opens the chat (no blank screen).
        assertTrue(activity.contains("setUp = { v -> v to pushToTalkSession(chat, v) }"))
        val onFailure = activity.substringAfter("if (started == null) {").substringBefore("}")
        assertTrue(onFailure.contains("openOnboarding()"))
        assertTrue(activity.contains("startActivity(OverlayService.openChatIntent(this))"))
        assertFalse(activity.contains("Log."))
    }

    @Test fun aChatSessionThatFailsToStartGivesNullNotACrash() {
        val failures = mutableListOf<Throwable>()
        listOf(IllegalStateException("db locked"), SecurityException("storage"), UnsatisfiedLinkError("lib")).forEach { t ->
            assertNull(startGuarded(onFailure = { failures += it }) { throw t })
        }
        assertEquals(3, failures.size)
        assertEquals("ok", startGuarded { "ok" })
    }

    @Test fun startGuardedRethrowsCancellationAndFatalVmErrors() {
        listOf(CancellationException("screen closed"), OutOfMemoryError("test"), StackOverflowError()).forEach { t ->
            try {
                startGuarded(onFailure = { fail("not reported: $it") }) { throw t }
                fail("must propagate: $t")
            } catch (e: Throwable) {
                assertSame(t, e)
            }
        }
    }

    @Test fun `push-to-talk gets its chat session through the guard and opens the main app if it fails`() {
        val activity = File("src/main/kotlin/com/kokannadian/companion/app/overlay/voice/PushToTalkActivity.kt").readText()
        assertTrue(activity.contains("val chat = startGuarded { ChatSession.get(applicationContext) }"))
        // The only other call is in the composition, which only runs once a session exists (the guarded get succeeded).
        assertEquals(2, Regex("ChatSession\\.get\\(").findAll(activity).count())
        val composed = activity.substringAfter("session?.let { s ->").substringBefore("PushToTalkScreen(")
        assertTrue(composed.contains("val chat = ChatSession.get(applicationContext)"))
        val onFailure = activity.substringAfter("if (chat == null) {").substringBefore("}")
        assertTrue(onFailure.contains("openOnboarding()"))
        assertTrue(onFailure.contains("return@launch"))
    }
}
