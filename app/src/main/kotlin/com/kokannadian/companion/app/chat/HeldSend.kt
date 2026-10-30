package com.kokannadian.companion.app.chat

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicLong

/**
 * QA item 2 (2026-10-30): a non-crisis Send tapped while a reply is in progress is held, and it sends by itself once
 * the reply is done ("Sends when Maya is done", with the active companion's name). Only the newest Send counts: every Send takes a [ticket], in tap order,
 * before anything suspends, so a later Send (a crisis message included) replaces one still waiting. A crisis message is
 * never held (ChatSession.submit checks that first), so it always goes through and stops the reply.
 */
class HeldSend(
    private val busy: Flow<Boolean>,
) {
    private val latest = AtomicLong()

    /** Taken on each Send, synchronously, so tickets follow tap order. */
    fun ticket(): Long = latest.incrementAndGet()

    /** Waits until no reply is in progress; true if [ticket] is still the newest Send, false if a later one replaced it. */
    suspend fun awaitReplyDone(ticket: Long): Boolean {
        busy.first { !it }
        return latest.get() == ticket
    }
}
