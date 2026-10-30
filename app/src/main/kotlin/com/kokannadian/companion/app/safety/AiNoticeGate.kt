package com.kokannadian.companion.app.safety

import com.kokannadian.companion.chat.compliance.AiNoticeSchedule

/**
 * R2/R3 banner timing around the first-run screens. While the R6 age screen (or the under-18 block), the R5 AI notice
 * screen or onboarding is showing, nothing is checked or queued, so an overlay tap (`onNewIntent` -> `greet()`) can't
 * stack banners behind them or use up the session-start banner. Once [screensDone], the chat's own `greet()` (when
 * ChatScreen first appears) checks the schedule, and the session-start banner is shown once.
 */
class AiNoticeGate(
    private val schedule: AiNoticeSchedule,
    private val screensDone: () -> Boolean,
) {
    /** True once the age gate, the AI notice and onboarding are all done (the chat is on screen). */
    val ready: Boolean get() = screensDone()

    /** [AiNoticeSchedule.check], or NONE (recording nothing) while a first-run screen is showing. */
    fun check(): AiNoticeSchedule.Due = if (screensDone()) schedule.check() else AiNoticeSchedule.Due.NONE

    /** [AiNoticeSchedule.checkReminderOnly], or NONE while a first-run screen is showing. */
    fun checkReminderOnly(): AiNoticeSchedule.Due = if (screensDone()) schedule.checkReminderOnly() else AiNoticeSchedule.Due.NONE
}
