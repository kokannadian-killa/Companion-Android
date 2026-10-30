package com.kokannadian.companion.app.chat

import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.chat.llm.ChatReadiness

/**
 * What happens to a message the user typed or spoke (Companion Lead, 2026-10-30). Pure, so it is unit-tested.
 *
 * 1. A message the crisis check flags (R9) always goes on to [admit] (which sends it uncounted, R10) and so to the
 *    crisis card, whatever the model's state: the card needs no model.
 * 2. A message the offline tool path handles without the model ([toolIntent], K19: a command the IntentParser
 *    recognises, or a typed yes/no for the approval card) also goes on to [admit] and the tool flow with its normal
 *    approval card, even while the model isn't ready or can't run on this phone. No model call is made for it.
 * 3. Otherwise, in a native build whose model isn't loaded ([ChatReadiness.NOT_READY]), it is held:
 *    [SendGate.Decision.MODEL_NOT_READY], [admit] is not called (not counted), nothing reaches the backend, so Echo
 *    can never answer it. The caller keeps the text (input box / held input) so nothing is silently dropped.
 * 4. Otherwise [admit] decides (SEND counts it, PAYWALL holds it).
 */
object ChatSubmitPolicy {
    suspend fun decide(
        crisis: Boolean,
        readiness: ChatReadiness,
        toolIntent: Boolean = false,
        admit: suspend (crisis: Boolean) -> SendGate.Decision,
    ): SendGate.Decision = if (readiness.admits(crisis, toolIntent)) admit(crisis) else SendGate.Decision.MODEL_NOT_READY
}
