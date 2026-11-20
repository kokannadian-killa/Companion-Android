package com.kokannadian.companion.app.chat

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.licensing.SendGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.Duration

/**
 * Send path: a double tap on Send (the box still holds the text while the first tap is decided: crisis check, trial
 * count write) sends and counts one message. Sending the same words again after that is a new message.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatDoubleSendTest {
    private val session = ChatSession.get(ApplicationProvider.getApplicationContext<Application>())

    private fun userBubbles(text: String) =
        session.controller.state.value.messages
            .count { it.fromUser && it.text == text }

    private fun settle(done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < end && !done()) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            Thread.sleep(5)
        }
        // A little longer, so a second (duplicate) send would have shown up too.
        repeat(40) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            Thread.sleep(5)
        }
    }

    @Test fun `a double tap sends one message, the same words later are a new message`() {
        val text = "double tap check, how are you today"
        val decisions = mutableListOf<SendGate.Decision>()
        session.submit(text, holdWhileBusy = true) { decisions += it }
        session.submit(text, holdWhileBusy = true) { decisions += it }
        settle { decisions.isNotEmpty() && !session.controller.state.value.busy }
        assertEquals(listOf(SendGate.Decision.SEND), decisions)
        assertEquals(1, userBubbles(text))

        session.submit(text, holdWhileBusy = true) { decisions += it }
        settle { decisions.size == 2 && !session.controller.state.value.busy }
        assertEquals(2, decisions.size)
        assertEquals(2, userBubbles(text))
    }

    @Test fun `the chat box draft lives in the ViewModel, so a rotation keeps it`() {
        val screen = File("src/main/kotlin/com/kokannadian/companion/app/chat/ChatScreen.kt").readText()
        assertTrue(screen.contains("var input by vm.draft"))
        val vm = File("src/main/kotlin/com/kokannadian/companion/app/chat/ChatViewModel.kt").readText()
        assertTrue(vm.contains("val draft: MutableState<String> = mutableStateOf(\"\")"))
    }
}
