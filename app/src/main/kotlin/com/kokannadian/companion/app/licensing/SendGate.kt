package com.kokannadian.companion.app.licensing

import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.EntitlementRepository
import kotlinx.coroutines.flow.first

/**
 * Decides whether a message the user typed may be sent, and counts it against the trial.
 *
 * Called exactly once per user submission (the Send button, via [com.kokannadian.companion.app.chat.ChatSession.submit]).
 * AI replies, persona/system lines, and the controller's internal re-dispatch after an approval or permission grant
 * never pass through here, so they are never counted.
 */
class SendGate(
    private val entitlements: EntitlementRepository,
) {
    enum class Decision {
        /** Counted; send it. */
        SEND,

        /** Trial is over: show the paywall and keep the text in the input box. Nothing is counted. */
        PAYWALL,

        /**
         * Native build and the on-device model isn't loaded yet ([com.kokannadian.companion.chat.llm.ChatReadiness.NOT_READY]):
         * nothing is sent or counted, the text stays in the input box, and the chat's "getting ready" card shows why.
         * Decided in [com.kokannadian.companion.app.chat.ChatSubmitPolicy] before [admit] is called; never for a crisis message.
         */
        MODEL_NOT_READY,
    }

    /**
     * [crisis] = the on-device crisis check flagged this message (STORE.md §6.3 R10): it is always sent, never blocked by
     * the paywall, and never counted against the trial or any message limit.
     */
    suspend fun admit(crisis: Boolean = false): Decision {
        if (crisis) return Decision.SEND
        return when (entitlements.entitlement.first()) {
            is Entitlement.Expired -> Decision.PAYWALL
            is Entitlement.Trial, Entitlement.Unlocked -> {
                entitlements.recordMessage() // no-op once unlocked
                Decision.SEND
            }
        }
    }
}
