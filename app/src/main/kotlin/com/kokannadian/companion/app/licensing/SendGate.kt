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
    }

    suspend fun admit(): Decision =
        when (entitlements.entitlement.first()) {
            is Entitlement.Expired -> Decision.PAYWALL
            is Entitlement.Trial, Entitlement.Unlocked -> {
                entitlements.recordMessage() // no-op once unlocked
                Decision.SEND
            }
        }
}
