package com.kokannadian.companion.app.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Send path: a double tap on Send (the box still holds the text while the first tap is decided: crisis check, the
 * hold during a reply, the trial count write) sends and counts one message. Sending the same words again after that
 * is a new message. And the chat box draft survives a rotation.
 */
class ChatDoubleSendTest {
    private fun src(name: String) = File("src/main/kotlin/com/kokannadian/companion/app/chat/$name").readText()

    @Test fun `a repeat of a text still being decided is dropped, and allowed again once decided`() {
        val sends = InFlightSends()
        assertTrue(sends.start("hi there"))
        assertFalse("the double tap", sends.start("hi there"))
        assertTrue("other words are their own message", sends.start("something else"))
        sends.done("hi there")
        assertTrue("decided: the same words again are a new message", sends.start("hi there"))
    }

    @Test fun `ChatSession submit checks the in-flight sends before taking a ticket and releases them when decided`() {
        val s = src("ChatSession.kt")
        val submit = s.substringAfter("    fun submit(").substringBefore("    val resume =")
        assertTrue(submit.indexOf("if (!inFlight.start(text)) return") in 0 until submit.indexOf("val ticket = heldSend.ticket()"))
        val decide = submit.indexOf("val decision = ChatSubmitPolicy.decide(")
        val done = submit.indexOf("inFlight.done(text) // decided")
        assertTrue(decide in 0 until done)
        assertTrue("released before the decision reaches the screen", done < submit.indexOf("onDecision(decision)"))
        assertTrue("released on every other way out too", submit.contains("if (deciding) inFlight.done(text)"))
    }

    @Test fun `the chat box draft lives in the ViewModel, so a rotation keeps it`() {
        assertTrue(src("ChatScreen.kt").contains("var input by vm.draft"))
        assertTrue(src("ChatViewModel.kt").contains("val draft: MutableState<String> = mutableStateOf(\"\")"))
    }
}
