package com.kokannadian.companion.app.chat

import com.kokannadian.companion.R
import com.kokannadian.companion.app.chat.GettingReadyCopy.Line
import com.kokannadian.companion.app.chat.GettingReadyCopy.Size
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.ModelState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The card and push-to-talk show the same status lines (strings_model.xml) for each model state. */
class GettingReadyCopyTest {
    private fun line(state: ModelState): Line? =
        GettingReady.of(ChatReadiness.NOT_READY, state)?.let { GettingReadyCopy.status(it, state, "Juno") }

    @Test fun eachStateHasTheCardsLine() {
        assertEquals(Line(R.string.model_ready_checking), line(ModelState.Checking))
        assertEquals(Line(R.string.model_ready_needs_download, listOf("Juno")), line(ModelState.NeedsDownload))
        assertEquals(Line(R.string.model_downloading, listOf(25, Size(25), Size(100))), line(ModelState.Downloading(25, 100, 1)))
        assertEquals(Line(R.string.model_loading), line(ModelState.Loading))
        assertEquals("ready but not switched yet: still loading", Line(R.string.model_loading), line(ModelState.Ready))
        assertEquals(Line(R.string.model_failed_download), line(ModelState.Failed(ModelState.Reason.DOWNLOAD, "")))
        assertEquals(Line(R.string.model_failed_checksum), line(ModelState.Failed(ModelState.Reason.CHECKSUM, "")))
        assertEquals(Line(R.string.model_failed_load), line(ModelState.Failed(ModelState.Reason.LOAD, "")))
        assertEquals(Line(R.string.model_ready_unavailable, listOf("Juno")), line(ModelState.Unavailable))
    }

    @Test fun readyHasNoStatus() {
        assertNull(GettingReady.of(ChatReadiness.LOCAL_MODEL, ModelState.Ready))
        assertNull(GettingReady.of(ChatReadiness.ECHO, ModelState.Unavailable))
    }

    @Test fun downloadProgressAndResuming() {
        assertEquals(0, GettingReadyCopy.progressPercent(ModelState.Downloading(0, 0, 1)))
        assertEquals(100, GettingReadyCopy.progressPercent(ModelState.Downloading(200, 100, 1)))
        assertNull(GettingReadyCopy.progressPercent(ModelState.Loading))
        assertNull(GettingReadyCopy.retrying(ModelState.Downloading(1, 2, 1)))
        assertEquals(Line(R.string.model_retrying, listOf(2, 3)), GettingReadyCopy.retrying(ModelState.Downloading(1, 2, 2)))
        assertEquals(Line(R.string.model_ready_held, listOf("Juno")), GettingReadyCopy.held(GettingReady.LOADING, "Juno"))
    }

    @Test fun storageAndCantRunSteps() {
        val storage = ModelState.Failed(ModelState.Reason.STORAGE, "short", shortBytes = 1_350_000_000L)
        assertEquals(
            Line(R.string.model_failed_storage, listOf("1.4")),
            GettingReadyCopy.status(GettingReady.FAILED_STORAGE, storage, "Juno", java.util.Locale.US),
        )
        assertEquals(
            Line(R.string.model_failed_storage, listOf("1,4")),
            GettingReadyCopy.status(GettingReady.FAILED_STORAGE, storage, "Juno", java.util.Locale.FRANCE),
        )
        val cantRun = ModelState.Loading
        assertEquals(Line(R.string.model_cant_run_ram, listOf("Juno")), GettingReadyCopy.status(GettingReady.CANT_RUN_RAM, cantRun, "Juno"))
        assertEquals(Line(R.string.model_cant_run_memory_now), GettingReadyCopy.status(GettingReady.CANT_RUN_MEMORY_NOW, cantRun, "Juno"))
        assertEquals(
            Line(R.string.model_cant_run_crashed, listOf("Juno")),
            GettingReadyCopy.status(GettingReady.CANT_RUN_CRASHED, cantRun, "Juno"),
        )
        // "Stays in the box until ready" is untrue when the model can't run here; low memory right now can still be fixed.
        assertNull(GettingReadyCopy.held(GettingReady.CANT_RUN_RAM, "Juno"))
        assertNull(GettingReadyCopy.held(GettingReady.CANT_RUN_CRASHED, "Juno"))
        assertEquals(Line(R.string.model_ready_held, listOf("Juno")), GettingReadyCopy.held(GettingReady.CANT_RUN_MEMORY_NOW, "Juno"))
        assertEquals(Line(R.string.model_ready_held, listOf("Juno")), GettingReadyCopy.held(GettingReady.FAILED_STORAGE, "Juno"))
    }

    @Test fun cardAndPushToTalkUseTheSharedCopyAndNoNewStrings() {
        val main = File("src/main/kotlin/com/kokannadian/companion/app")
        val card = File(main, "chat/ModelSetupCard.kt").readText()
        val ptt = File(main, "overlay/voice/PushToTalkActivity.kt").readText()
        listOf(card, ptt).forEach { src ->
            assertTrue(src.contains("GettingReadyCopy.status(step, state, companionName).resolve(context)"))
            assertTrue(src.contains("GettingReadyCopy.held(step, companionName)?.let"))
            assertTrue(src.contains("GettingReadyCopy.progressPercent(state)"))
        }
        assertTrue(ptt.contains("R.string.model_try_again"))
    }
}
