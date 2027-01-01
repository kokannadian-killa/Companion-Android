package com.kokannadian.companion.chat

import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.LlmBackend
import com.kokannadian.companion.core.llm.LlmReply
import com.kokannadian.companion.core.tools.CallOrigin
import com.kokannadian.companion.core.tools.ToolRegistry

/** Persona + conversation loop. Calls the LLM, runs any tool calls through the registry, returns the reply. */
interface ChatEngine {
    suspend fun send(userText: String): String

    val history: List<ChatMessage>
}

/** PG-13 persona prompt placeholder. Must follow docs/CONTENT_POLICY.md. */
object Persona {
    const val NAME = PersonaPrompt.DEFAULT_COMPANION_NAME // "Maya", picked by Ko; renamable in Settings

    fun systemPrompt(confirmedAdult: Boolean = false): String =
        if (confirmedAdult) {
            """
            You are $NAME, a warm, playful phone companion (an AI). Friendly, never flirty unless the user opts in, never explicit.
            You help with real tasks using the tools provided (reminders, alarms, timers, calendar, notes, opening apps).
            Keep replies short and friendly.
            """.trimIndent()
        } else {
            """
            You are $NAME, a warm, playful phone companion (an AI). Strictly friendly, never flirty, no romantic or partner roleplay, never explicit.
            You help with real tasks using the tools provided (reminders, alarms, timers, calendar, notes, opening apps).
            Keep replies short and friendly.
            """.trimIndent()
        }

    /** Fail-closed default placeholder prompt (not confirmed adult). */
    val systemPrompt: String = systemPrompt(confirmedAdult = false)
}

class SimpleChatEngine(
    private val backend: LlmBackend,
    private val tools: ToolRegistry,
    confirmedAdult: Boolean = false,
) : ChatEngine {
    private val messages = mutableListOf(ChatMessage(ChatMessage.Role.SYSTEM, Persona.systemPrompt(confirmedAdult)))
    override val history: List<ChatMessage> get() = messages.toList()

    override suspend fun send(userText: String): String {
        messages += ChatMessage(ChatMessage.Role.USER, userText)
        val reply = backend.complete(messages, toolsJsonSchema = null)
        val toolNotes =
            reply.toolCalls.map { call ->
                val result = tools.dispatch(call.name, call.argsJson, CallOrigin.MODEL)
                messages += ChatMessage(ChatMessage.Role.TOOL, result.message, toolName = call.name)
                result.message
            }
        val text = (listOf(reply.text) + toolNotes).filter { it.isNotBlank() }.joinToString("\n")
        messages += ChatMessage(ChatMessage.Role.ASSISTANT, text)
        return text
    }
}

/** Offline placeholder backend so the app runs before a real model is wired in. */
class EchoLlmBackend : LlmBackend {
    override val id = ID

    companion object {
        /** [LlmBackend.id] of the placeholder; the controller uses it to keep its fixed copy from claiming a model. */
        const val ID = "echo"
    }

    override suspend fun complete(
        messages: List<ChatMessage>,
        toolsJsonSchema: String?,
    ): LlmReply {
        val last = messages.lastOrNull { it.role == ChatMessage.Role.USER }?.content.orEmpty()
        return LlmReply("You said: \"$last\". (My real brain arrives in M2.)")
    }
}
