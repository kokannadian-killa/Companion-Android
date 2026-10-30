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
        assertEquals(Line(R.string.model_ready_held, listOf("Juno")), GettingReadyCopy.held("Juno"))
    }

    @Test fun cardAndPushToTalkUseTheSharedCopyAndNoNewStrings() {
        val main = File("src/main/kotlin/com/kokannadian/companion/app")
        val card = File(main, "chat/ModelSetupCard.kt").readText()
        val ptt = File(main, "overlay/voice/PushToTalkActivity.kt").readText()
        listOf(card, ptt).forEach { src ->
            assertTrue(src.contains("GettingReadyCopy.status(step, state, companionName).resolve(context)"))
            assertTrue(src.contains("GettingReadyCopy.held(companionName).resolve(context)"))
            assertTrue(src.contains("GettingReadyCopy.progressPercent(state)"))
        }
        assertTrue(ptt.contains("R.string.model_try_again"))
    }
}
