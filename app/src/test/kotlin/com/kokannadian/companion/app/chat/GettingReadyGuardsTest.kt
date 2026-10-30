package com.kokannadian.companion.app.chat

import com.kokannadian.companion.chat.llm.CantRunReason
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.ModelState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The getting-ready card's free-space and can't-run steps (QA follow-ups to #126). */
class GettingReadyGuardsTest {
    private fun of(s: ModelState) = GettingReady.of(ChatReadiness.NOT_READY, s)

    @Test fun `not enough storage offers the download again, never a load retry`() {
        val step = of(ModelState.Failed(ModelState.Reason.STORAGE, "need 5 more bytes free", 5))
        assertEquals(GettingReady.FAILED_STORAGE, step)
        assertEquals(GettingReady.Retry.DOWNLOAD, step!!.retry)
        assertFalse(step.cantRun)
    }

    @Test fun `can't-run steps - only low free memory offers Try again`() {
        assertEquals(GettingReady.CANT_RUN_RAM, of(ModelState.CantRun(CantRunReason.LOW_RAM_DEVICE)))
        assertEquals(GettingReady.CANT_RUN_RAM, of(ModelState.CantRun(CantRunReason.TOO_LITTLE_RAM)))
        assertEquals(GettingReady.CANT_RUN_CRASHED, of(ModelState.CantRun(CantRunReason.CRASHED_WHILE_LOADING)))
        assertNull(GettingReady.CANT_RUN_RAM.retry)
        assertNull(GettingReady.CANT_RUN_CRASHED.retry)
        assertEquals(GettingReady.Retry.LOAD, of(ModelState.CantRun(CantRunReason.LOW_MEMORY_NOW))!!.retry)
        assertTrue(GettingReady.CANT_RUN_RAM.cantRun)
        assertNull(GettingReady.of(ChatReadiness.ECHO, ModelState.CantRun(CantRunReason.TOO_LITTLE_RAM)))
    }

    @Test fun `the storage string is the agreed wording with a GB placeholder`() {
        val xml = File("src/main/res/values/strings_model.xml").readText()
        assertTrue(xml.contains("<string name=\"model_failed_storage\">Free up about %1\$s GB to download the chat model.</string>"))
        for (name in listOf("model_cant_run_ram", "model_cant_run_memory_now", "model_cant_run_crashed")) {
            assertTrue(name, xml.contains("<string name=\"$name\">"))
        }
    }
}
