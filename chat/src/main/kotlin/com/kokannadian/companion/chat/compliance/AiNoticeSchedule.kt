package com.kokannadian.companion.chat.compliance

import java.time.Instant
import java.time.ZoneId

/** Only the two timers the R2/R3 banner needs (STORE.md §6.3 R3: "Keep only the timer in local preferences"). */
interface AiNoticeStore {
    /** Wall-clock millis of the last message or banner; null = never. */
    var lastActivityAt: Long?

    /** Wall-clock millis the banner was last shown; null = never. */
    var lastNoticeAt: Long?
}

class InMemoryAiNoticeStore : AiNoticeStore {
    override var lastActivityAt: Long? = null
    override var lastNoticeAt: Long? = null
}

/**
 * When to show the "You're chatting with an AI" banner (STORE.md §6.3 R2, R3; NY GBL §1702, WA ESHB 2225 Sec. 3):
 *  - R2: before the first reply of each session. A session starts when the chat opens (or a message is sent) after
 *    [SESSION_GAP_MS] (30 min) with no messages, or on a new calendar day. No once-a-day cap (Washington has none).
 *  - R3: within a session (no 30-minute gap, so interaction is continuous), again every [REMINDER_MS] (2 h 45 min),
 *    resetting the timer each time it's shown.
 * Holds no message content; only the two timestamps in [store].
 */
class AiNoticeSchedule(
    private val store: AiNoticeStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    enum class Due { NONE, SESSION_START, REMINDER }

    /**
     * Call when the chat opens and before each user message is answered. Returns what to show (and records it as
     * shown). [SESSION_START] also means a new session for R10's "rest of the session" rules.
     */
    fun check(): Due {
        val t = now()
        val last = store.lastActivityAt
        val due =
            when {
                last == null || t - last >= SESSION_GAP_MS || t < last || !sameDay(last, t) -> Due.SESSION_START
                store.lastNoticeAt.let { it == null || t - it >= REMINDER_MS || t < it } -> Due.REMINDER
                else -> Due.NONE
            }
        if (due != Due.NONE) store.lastNoticeAt = t
        store.lastActivityAt = t
        return due
    }

    /**
     * For a periodic tick while the chat is on screen: only the R3 reminder inside an ongoing session, never a new
     * session (idle time with the screen open isn't interaction). Doesn't count as activity.
     */
    fun checkReminderOnly(): Due {
        val t = now()
        val last = store.lastActivityAt ?: return Due.NONE
        if (t - last >= SESSION_GAP_MS || !sameDay(last, t)) return Due.NONE
        val shown = store.lastNoticeAt ?: return Due.NONE
        if (t - shown < REMINDER_MS) return Due.NONE
        store.lastNoticeAt = t
        return Due.REMINDER
    }

    private fun sameDay(
        a: Long,
        b: Long,
    ): Boolean {
        val z = zone()
        return Instant.ofEpochMilli(a).atZone(z).toLocalDate() == Instant.ofEpochMilli(b).atZone(z).toLocalDate()
    }

    companion object {
        const val SESSION_GAP_MS = 30L * 60 * 1000
        const val REMINDER_MS = (2L * 60 + 45) * 60 * 1000
    }
}
