package com.kokannadian.companion.app.chat

import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.ModelState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Companion Lead, 2026-10-30: with native code compiled in and the model not ready, an ordinary send is held (not
 * counted, nothing reaches the backend, the text stays) while a crisis message still goes through; the "getting
 * ready" card has a status for every model state; and ChatSession wires both without loading the library on Main.
 */
class ChatSubmitPolicyTest {
    private val admitted = mutableListOf<Boolean>()

    private suspend fun decide(
        crisis: Boolean,
        readiness: ChatReadiness,
        gate: SendGate.Decision = SendGate.Decision.SEND,
    ): SendGate.Decision =
        ChatSubmitPolicy.decide(crisis, readiness) {
            admitted += it
            gate
        }

    @Test fun `native and not ready - an ordinary message is held and never reaches the send gate`() =
        runTest {
            assertEquals(SendGate.Decision.MODEL_NOT_READY, decide(crisis = false, readiness = ChatReadiness.NOT_READY))
            assertTrue("not counted, not sent", admitted.isEmpty())
        }

    @Test fun `native and not ready - a crisis message still goes through to the crisis card`() =
        runTest {
            assertEquals(SendGate.Decision.SEND, decide(crisis = true, readiness = ChatReadiness.NOT_READY))
            assertEquals(listOf(true), admitted)
        }

    @Test fun `model ready or no native code - the send gate decides as before`() =
        runTest {
            assertEquals(SendGate.Decision.SEND, decide(crisis = false, readiness = ChatReadiness.LOCAL_MODEL))
            assertEquals(SendGate.Decision.SEND, decide(crisis = false, readiness = ChatReadiness.ECHO))
            assertEquals(
                SendGate.Decision.PAYWALL,
                decide(crisis = false, readiness = ChatReadiness.LOCAL_MODEL, gate = SendGate.Decision.PAYWALL),
            )
            assertEquals(listOf(false, false, false), admitted)
        }

    @Test fun `the getting-ready card has a status for every state while not ready, and none otherwise`() {
        val states =
            listOf(
                ModelState.Checking,
                ModelState.NeedsDownload,
                ModelState.Downloading(10, 100, 1),
                ModelState.Loading,
                ModelState.Ready,
                ModelState.Failed(ModelState.Reason.DOWNLOAD, "x"),
                ModelState.Failed(ModelState.Reason.CHECKSUM, "x"),
                ModelState.Failed(ModelState.Reason.LOAD, "x"),
                ModelState.Unavailable,
            )
        states.forEach { s ->
            assertNotNull(s.toString(), GettingReady.of(ChatReadiness.NOT_READY, s))
            assertNull(s.toString(), GettingReady.of(ChatReadiness.ECHO, s))
            assertNull(s.toString(), GettingReady.of(ChatReadiness.LOCAL_MODEL, s))
        }
        // A failed download offers the prompt again; a failed load offers loading again.
        assertEquals(GettingReady.Retry.DOWNLOAD, GettingReady.of(ChatReadiness.NOT_READY, states[5])?.retry)
        assertEquals(GettingReady.Retry.DOWNLOAD, GettingReady.of(ChatReadiness.NOT_READY, states[6])?.retry)
        assertEquals(GettingReady.Retry.LOAD, GettingReady.of(ChatReadiness.NOT_READY, states[7])?.retry)
        assertEquals(GettingReady.UNAVAILABLE, GettingReady.of(ChatReadiness.NOT_READY, ModelState.Unavailable))
    }

    @Test fun `ChatSession holds sends through the policy and never lets Echo stand in for a native build`() {
        val main = File("src/main/kotlin/com/kokannadian/companion/app/chat")
        val session = File(main, "ChatSession.kt").readText()
        assertTrue(session.contains("ChatSubmitPolicy.decide(crisis, readinessNow(), toolIntent) { licensing.sendGate.admit(it) }"))
        assertTrue(session.contains("val toolIntent = controller.handlesWithoutModel(text)"))
        assertTrue(session.contains("SwitchableLlmBackend(EchoLlmBackend(), fallbackAllowed = !nativeCompiledIn)"))
        // C: no library load for the copy or readiness; prompt() (called on Main) doesn't touch the engine either.
        assertTrue(session.contains("ChatBuildConfig.CHAT_NATIVE"))
        assertFalse(session.contains("llama.isAvailable"))
        assertTrue(session.contains("engineAvailable = { nativeCompiledIn && engine.isAvailable }"))
        assertTrue(session.contains("initialState = ModelState.Checking"))
        val setup = File("../chat/src/main/kotlin/com/kokannadian/companion/chat/llm/ModelSetup.kt").readText()
        val prompt = setup.substringAfter("fun prompt(metered: Boolean)").substringBefore("suspend fun download")
        assertFalse(prompt, prompt.contains("engineAvailable()"))
        // The screen and the voice path keep a held message: typed text stays in the box, spoken text moves into it.
        val vm = File(main, "ChatViewModel.kt").readText()
        assertTrue(vm.contains("SendGate.Decision.MODEL_NOT_READY -> showModelPrompt()"))
        assertTrue(vm.substringAfter("private fun submitSpoken").contains("_heldInput.value = text\n                    showModelPrompt()"))
    }
}
