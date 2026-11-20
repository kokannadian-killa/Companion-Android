package com.kokannadian.companion.chat.llm

import com.kokannadian.companion.core.llm.ChatMessage
import com.kokannadian.companion.core.llm.ChatMessage.Role

/**
 * Keeps the prompt inside the model's context window. Without it, a long chat (or one very long message, 10k+
 * characters) made the native side refuse the prompt ("prompt too long", llama_bridge.cpp rc -2) and, because the
 * history kept growing, every later reply in that process failed the same way ("my brain hiccuped").
 *
 * The system prompt (persona + tools) is always kept whole. The newest turns are kept, oldest dropped first, so the
 * conversation starts at a user turn; if the newest message alone is too long, its start is kept (cut on a code point,
 * never inside a surrogate pair) and [TRUNCATED] marks the cut. Only what the model is sent changes: the chat history,
 * the bubbles and reports keep every word. A prompt that already fits is returned unchanged (same list), so short
 * chats get exactly the prompt they always did and keep the KV-cache prefix.
 */
object PromptFit {
    /** Spare tokens on top of the reply's own room: the native side needs a few (prompt + 8 < n_ctx) and estimates drift. */
    const val MARGIN = 32

    /** Role header and end-of-turn markers per message (ChatML, Llama 3 and Gemma use about 5), rounded up. */
    private const val PER_MESSAGE = 8

    /** Marks a message cut to fit. */
    const val TRUNCATED = " …"

    /** Bounds the final check loop; each pass drops one turn or shortens the last one. */
    private const val MAX_PASSES = 64

    fun fit(
        messages: List<ChatMessage>,
        template: ChatTemplate,
        contextLength: Int?,
        replyTokens: Int,
        count: (String) -> Int?,
    ): List<ChatMessage> {
        val ctx = contextLength ?: return messages
        val budget = ctx - replyTokens - MARGIN
        val whole = count(template.format(messages)) ?: return messages
        if (whole <= budget) return messages
        val head = messages.takeWhile { it.role == Role.SYSTEM }
        val turns = messages.drop(head.size)
        val headTokens = count(template.format(head)) ?: return messages
        var left = budget - headTokens
        // The system prompt alone doesn't fit, or there is nothing to drop: leave it to the native check.
        if (turns.isEmpty() || left <= PER_MESSAGE * 2) return messages
        val kept = ArrayDeque<ChatMessage>()
        for (m in turns.asReversed()) {
            val t = (count(m.content) ?: return messages) + PER_MESSAGE
            if (t <= left) {
                kept.addFirst(m)
                left -= t
                continue
            }
            // The newest message alone is too long: keep its start.
            if (kept.isEmpty()) kept.addFirst(shorten(m, left - PER_MESSAGE, count) ?: return messages)
            break
        }
        dropLeadingNonUser(kept)
        // The per-message estimate can be a few tokens off: check the real prompt and trim again if needed.
        repeat(MAX_PASSES) {
            val n = count(template.format(head + kept)) ?: return head + kept
            if (n <= budget) return head + kept
            if (kept.size > 1) {
                kept.removeFirst()
                dropLeadingNonUser(kept)
            } else {
                val only = kept.first()
                val target = (count(only.content) ?: return head + kept) - (n - budget) - PER_MESSAGE
                kept[0] = shorten(only, target, count) ?: return head + kept
            }
        }
        return head + kept
    }

    /** A conversation that opens with a reply or a tool result reads oddly (and Gemma needs a user turn first). */
    private fun dropLeadingNonUser(kept: ArrayDeque<ChatMessage>) {
        while (kept.size > 1 && kept.first().role != Role.USER) kept.removeFirst()
    }

    /** [m] with only as much of its start as fits in [maxTokens] (plus [TRUNCATED]), or null when nothing fits. */
    internal fun shorten(
        m: ChatMessage,
        maxTokens: Int,
        count: (String) -> Int?,
    ): ChatMessage? {
        if (maxTokens <= 0) return null
        val text = m.content.removeSuffix(TRUNCATED)
        var lo = 0
        var hi = text.length
        // Longest prefix (by chars) whose cut text still fits.
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            val n = count(cut(text, mid) + TRUNCATED) ?: return null
            if (n <= maxTokens) lo = mid else hi = mid - 1
        }
        val kept = cut(text, lo).trimEnd()
        if (kept.isEmpty()) return null
        return m.copy(content = kept + TRUNCATED)
    }

    /** The first [end] chars of [text], one less if that would split a surrogate pair (an emoji, say). */
    internal fun cut(
        text: String,
        end: Int,
    ): String {
        val splitsPair = end in 1 until text.length && Character.isLowSurrogate(text[end]) && Character.isHighSurrogate(text[end - 1])
        return text.substring(0, if (splitsPair) end - 1 else end)
    }
}
