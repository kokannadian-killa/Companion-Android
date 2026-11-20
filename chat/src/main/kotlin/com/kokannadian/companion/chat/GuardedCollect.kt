package com.kokannadian.companion.chat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

/**
 * Collects this flow for a long-lived observer (the session-lifetime expiry and resting-mood collectors) and applies
 * each value; a throw while applying one skips only that value, silently (no logging, STORE.md §6.3 R14), so the
 * observer keeps running. Without this, one throw ended the collector for the rest of the process. Cancellation is
 * rethrown. The same rule as the app's ChatSession.collectActive (#406).
 */
internal suspend fun <T> Flow<T>.collectEach(apply: suspend (T) -> Unit) {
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
