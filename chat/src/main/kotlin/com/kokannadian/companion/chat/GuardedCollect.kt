package com.kokannadian.companion.chat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

/**
 * Collects this flow for a long-lived observer and applies each value; a throw while applying one skips only that
 * value, silently (no logging, STORE.md §6.3 R14), so the observer keeps running. Without this, one throw ended the
 * collector for the rest of its scope. Cancellation is rethrown, and a value that applies normally behaves exactly as
 * with plain `collect`. The one helper for every such observer: ChatController's registry observers, ChatSession's
 * settings collectors, ChatVoiceBridge and RemindersNotesViewModel (public so :app can use it).
 */
suspend fun <T> Flow<T>.collectEach(apply: suspend (T) -> Unit) {
    collect { value ->
        try {
            apply(value)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // dropped: the next value is applied as usual
        }
    }
}
