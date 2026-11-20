package com.kokannadian.companion.app.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA item 2 (2026-10-30): text sent while a reply is in progress is held and sends when the reply is done (HeldSend).
 * Send stays enabled, so a crisis message always goes through and stops the reply, and a hint says the rest waits.
 */
class ChatInputHintTest {
    private val screen = File("src/main/kotlin/com/kokannadian/companion/app/chat/ChatScreen.kt").readText()
    private val session = File("src/main/kotlin/com/kokannadian/companion/app/chat/ChatSession.kt").readText()

    @Test fun `the hint shows only while a reply is in progress and the box has text`() {
        assertTrue(ChatInputHint.showHeld(busy = true, input = "how was your day"))
        assertFalse(ChatInputHint.showHeld(busy = true, input = "  "))
        assertFalse(ChatInputHint.showHeld(busy = false, input = "how was your day"))
    }

    @Test fun `the hint reads exactly and promises right away only for what the crisis check matches`() {
        val xml = File("src/main/res/values/strings.xml").readText()
        val line = Regex("<string name=\"chat_held_while_replying\">(.*?)</string>").find(xml)!!.groupValues[1]
        assertEquals(
            "Sends when %1\$s is done. A message about suicide or self-harm still sends right away, with crisis lines.",
            line,
        )
        // Only isCrisis matches skip the hold (ChatSession.submit), so no wider "support right now" promise.
        assertFalse(line.contains("support right now"))
        assertFalse("works for any companion's name", line.contains("'s done"))
    }

    @Test fun `the French hint keeps the name placeholder and the crisis promise and is marked pending review`() {
        val xml = File("src/main/res/values-fr/strings.xml").readText()
        val line = Regex("<string name=\"chat_held_while_replying\">(.*?)</string>").find(xml)!!.groupValues[1]
        assertEquals(
            "S\\'envoie quand %1\$s aura terminé. Un message sur le suicide ou l\\'automutilation part quand même " +
                "tout de suite, avec les lignes d\\'écoute.",
            line,
        )
        assertEquals("one name placeholder, untranslated", 1, Regex("%1\\\$s").findAll(line).count())
        assertTrue(xml.contains("PENDING NATIVE-SPEAKER REVIEW"))
    }

    @Test fun `the chat screen shows the hint and never disables Send`() {
        assertTrue(screen.contains("if (ChatInputHint.showHeld(state.busy, input))"))
        assertTrue(screen.contains("stringResource(R.string.chat_held_while_replying, name)"))
        val send =
            screen
                .substringAfter("Button(\n                onClick = {")
                .substringBefore("{ Text(stringResource(R.string.chat_send)) }")
        assertFalse("Send is never disabled, so a crisis message always goes through", send.contains("enabled"))
    }

    @Test fun `a non-crisis message is held while busy, a crisis message never is`() {
        assertTrue(
            session.contains(
                "if (holdWhileBusy && !crisis && controller.state.value.busy && !heldSend.awaitReplyDone(ticket)) return@launch",
            ),
        )
        // The ticket is taken before anything suspends, so tickets follow tap order.
        assertTrue(session.contains("val ticket = heldSend.ticket()\n        scope.launch {"))
        // A held Send that goes later clears the box only if it still holds that text.
        assertTrue(screen.contains("vm.submit(text) { if (input.trim() == text) input = \"\" }"))
        val vm = File("src/main/kotlin/com/kokannadian/companion/app/chat/ChatViewModel.kt").readText()
        assertTrue(vm.contains("session.submit(text, holdWhileBusy = true)"))
    }
}
