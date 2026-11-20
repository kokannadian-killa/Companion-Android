package com.kokannadian.companion.app.chat

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The session releases the model on trim memory (ModelSetup.onTrimMemory, tested with a fake engine in the chat module):
 * registered once on the application context, off the main thread, and only for the levels that unload. The session is
 * a process singleton with the whole app behind it, so this checks the wiring in the source.
 */
class ChatSessionTrimMemoryTest {
    private val session = File("src/main/kotlin/com/kokannadian/companion/app/chat/ChatSession.kt").readText()

    @Test fun `the session registers trim-memory callbacks on the application context and forwards to the model`() {
        assertTrue(session.contains("object : ComponentCallbacks2"))
        assertTrue(session.contains("}.also { app.registerComponentCallbacks(it) }"))
        assertTrue(
            session.contains("if (ModelSetup.unloadsOnTrim(level)) scope.launch(Dispatchers.IO) { model.onTrimMemory(level) }"),
        )
        assertTrue(Regex("registerComponentCallbacks").findAll(session).count() == 1)
    }
}
