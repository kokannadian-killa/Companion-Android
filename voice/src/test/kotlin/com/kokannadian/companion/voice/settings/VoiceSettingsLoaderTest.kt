package com.kokannadian.companion.voice.settings

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class VoiceSettingsLoaderTest {
    @Test fun readyWhenCreateReturns() =
        runTest {
            assertEquals(VoiceSettingsLoad.Ready("v"), VoiceSettingsLoader.load { "v" })
        }

    @Test fun slowButWorkingEngineStillLoads() =
        runTest {
            // AndroidTtsEngine gives up after 5 s; the loader's bound is longer, so that path still shows the section.
            assertTrue(VoiceSettingsLoader.TIMEOUT_MS > 5_000L)
            assertEquals(
                VoiceSettingsLoad.Ready("v"),
                VoiceSettingsLoader.load {
                    delay(5_000L)
                    "v"
                },
            )
        }

    @Test fun neverAnsweringEngineResolvesToFailedAfterTheTimeout() =
        runTest {
            var result: VoiceSettingsLoad<String>? = null
            launch { result = VoiceSettingsLoader.load<String> { awaitCancellation() } }
            advanceTimeBy(VoiceSettingsLoader.TIMEOUT_MS - 1)
            runCurrent()
            assertEquals(null, result)
            advanceTimeBy(2)
            runCurrent()
            assertEquals(VoiceSettingsLoad.Failed, result)
        }

    @Test fun throwingCreateResolvesToFailedInsteadOfCrashing() =
        runTest {
            assertEquals(VoiceSettingsLoad.Failed, VoiceSettingsLoader.load<String> { throw IOException("no engine") })
            assertEquals(VoiceSettingsLoad.Failed, VoiceSettingsLoader.load<String> { throw IllegalStateException("binder") })
        }

    @Test(expected = CancellationException::class)
    fun cancellationIsNotSwallowed() =
        runTest {
            VoiceSettingsLoader.load<String> { throw CancellationException("screen left") }
            Unit
        }

    @Test fun copyIsExact() {
        assertEquals("Loading voice settings…", VoiceSettingsLoader.LOADING)
        assertEquals("Voice settings didn't load. Replies are shown as text for now.", VoiceSettingsLoader.FAILED)
        assertEquals("Retry", VoiceSettingsLoader.RETRY)
    }
}
