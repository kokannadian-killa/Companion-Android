package com.kokannadian.companion.chat

import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

class ChatControllerCurrentTimeTest {
    private val clock: Clock =
        Clock.fixed(
            LocalDateTime.of(2026, 11, 16, 12, 0).atZone(ZoneId.of("America/Regina")).toInstant(),
            ZoneId.of("America/Regina"),
        )

    private class FixedBackend : LlmBackend {
        override val id = "test"
        var lastSystem: String? = null

        override suspend fun complete(
            messages: List<ChatMessage>,
            toolsJsonSchema: String?,
        ): LlmReply {
            lastSystem = messages.first { it.role == ChatMessage.Role.SYSTEM }.content
            return LlmReply("Hi.")
        }
    }

    @Test
    fun sendStampsTheSystemPromptFromTheWallClock() =
        runTest {
            val backend = FixedBackend()
            val c =
                ChatController(
                    tools = ToolRegistry(emptyList()),
                    backend = backend,
                    systemPrompt = "test persona",
                    streamChunkDelayMs = 0,
                    reactionMs = 0,
                    wallClock = clock,
                )
            // The stored prompt is unstamped until a turn runs.
            assertEquals("test persona", c.history.first().content)
            c.send("hello there")
            val system = c.history.first().content
            assertTrue(system, system.startsWith("test persona"))
            assertTrue(system, system.contains("Monday, 16 November 2026, 12:00"))
            assertTrue(system, system.contains("America/Regina"))
            assertEquals(system, backend.lastSystem)
            // A later prompt swap replaces the base; the next turn re-stamps it.
            c.updateSystemPrompt("You are Ava")
            assertEquals("You are Ava", c.history.first().content)
            c.send("hello again")
            val after = c.history.first().content
            assertTrue(after, after.startsWith("You are Ava"))
            assertTrue(after, after.contains("Monday, 16 November 2026, 12:00"))
            assertFalse(after, after.contains("test persona"))
        }
}
