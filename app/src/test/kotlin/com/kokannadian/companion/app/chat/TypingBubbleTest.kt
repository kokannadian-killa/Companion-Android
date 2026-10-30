package com.kokannadian.companion.app.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The typing bubble shown while the model generates and the filters check the whole reply (feature/chat-native). */
class TypingBubbleTest {
    @Test fun `TalkBack hears who is typing`() {
        assertEquals("Juno is typing", TypingDots.label("Juno"))
    }

    @Test fun `each dot glows in turn and never disappears`() {
        for (i in 0 until TypingDots.COUNT) {
            assertEquals(1f, TypingDots.alpha(i.toFloat(), i), 0.001f)
            assertEquals(TypingDots.MIN_ALPHA, TypingDots.alpha(i + 1f, i), 0.001f)
        }
        var phase = 0f
        while (phase < TypingDots.COUNT) {
            for (i in 0 until TypingDots.COUNT) {
                val a = TypingDots.alpha(phase, i)
                assertTrue("phase $phase dot $i alpha $a", a >= TypingDots.MIN_ALPHA && a <= 1f)
            }
            phase += 0.1f
        }
    }

    @Test fun `the chat list shows the bubble only while the controller says typing`() {
        val screen = File("src/main/kotlin/com/kokannadian/companion/app/chat/ChatScreen.kt").readText()
        assertTrue(screen.contains("if (state.typing) item(key = TypingDots.TEST_TAG) { TypingBubble(name) }"))
        // It scrolls into view like a new message.
        assertTrue(screen.contains("state.messages.lastIndex + if (state.typing) 1 else 0"))
    }
}
