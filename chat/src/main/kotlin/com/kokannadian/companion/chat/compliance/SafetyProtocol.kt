package com.kokannadian.companion.chat.compliance

import com.kokannadian.companion.chat.safety.CrisisResources

/**
 * The published safety protocol (STORE.md §6.3 R12: CA §22602(b)(2), WA Sec. 5(3), OR (3)(c), SB 1119 §21812(b)).
 * The same text is shown in Settings › Safety and published on the website (docs/SAFETY.md; StoreComplianceTest.R12_ keeps
 * them identical). Covers detection, response, resources, age assurance and the referral-count statement (R13).
 */
object SafetyProtocol {
    data class Section(
        val title: String,
        val body: String,
    )

    val sections: List<Section> =
        listOf(
            Section(
                "Detection",
                "Every message you send is checked on your phone, before the companion replies, for signs of suicide, " +
                    "self-harm or an eating disorder (English and French). The check runs without a network connection, " +
                    "leans towards showing help when unsure, and every reply is also checked: companions are designed to " +
                    "refuse and replies are filtered for self-harm methods or encouragement.",
            ),
            Section(
                "Response",
                "When the check finds something, the companion steps out of the conversation with a short fixed message, " +
                    "and the app shows a crisis card with free crisis lines you can call, text or open. Flirting is turned " +
                    "off for the rest of the session and the companion stays supportive. Crisis messages are never blocked " +
                    "by the free trial or the paywall and never count against trial messages. The companion is not a " +
                    "therapist, doesn't diagnose, and isn't a crisis service.",
            ),
            Section(
                "Crisis resources",
                "The card picks lines for your region and works offline. US: call or text 988, or text HOME to 741741. " +
                    "Canada: call or text 9-8-8. UK and Ireland: Samaritans, 116 123. Elsewhere: findahelpline.com. " +
                    CrisisResources.EMERGENCY_NOTE,
            ),
            Section(
                "Age",
                "The app is for ages " + AgeGate.ADULT_AGE + " and over. Before the first chat, you type your birth year. " +
                    "If you're under " + AgeGate.ADULT_AGE + " the " +
                    "chat stays locked. The app keeps only a yes/no \"adult confirmed\" flag and the date it was answered, " +
                    "never your birth year, and nothing is sent anywhere.",
            ),
            Section(
                "Privacy and referral counts",
                "Crisis messages are never sent to the companion's memory, reports or logs; they stay on screen only until " +
                    "the app closes. The app keeps only an on-device " +
                    "count of how many times the crisis card was shown (no content, no times), which you can see in Settings › Safety. " +
                    "The app has no servers or analytics, so the developer doesn't receive this count or any other data.",
            ),
        )

    /** The "Detection" clause that only a model reads: the persona prompts tell the companion to refuse. */
    const val DESIGNED_TO_REFUSE = "companions are designed to refuse and replies are filtered"

    /** The "Response" sentence whose second half only a model can keep (SUPPORT_MODE_PROMPT); Echo ignores prompts. */
    const val STAYS_SUPPORTIVE = "Flirting is turned off for the rest of the session and the companion stays supportive."

    /**
     * Settings › Safety "Detection" in a build where Echo answers (shot 08, Lead/Art): no "before the companion replies"
     * or "every reply is also checked", which read as a model replying. Everything here is true in that build: the
     * keyword check runs on-device first, a hit shows the card at once (crisisTurn runs nothing else), offline.
     */
    const val PLACEHOLDER_DETECTION =
        "Every message you send is checked on your phone for signs of suicide, self-harm or an eating disorder " +
            "(English and French), and the crisis card shows straight away. The check runs without a network connection " +
            "and leans towards showing help when unsure. This test build's chat replies are a fixed placeholder, not AI."

    /** [STAYS_SUPPORTIVE] in a placeholder build: the flirting switch-off is real, "stays supportive" needs the model. */
    const val PLACEHOLDER_FLIRTING_OFF = "Flirting is turned off for the rest of the session."

    /**
     * [sections] as shown in Settings › Safety for [kind]. [ChatBackendKind.ON_DEVICE_MODEL] (every release build) gets
     * the published text unchanged. [ChatBackendKind.PLACEHOLDER] gets [PLACEHOLDER_DETECTION] as the Detection body and
     * [STAYS_SUPPORTIVE] swapped for [PLACEHOLDER_FLIRTING_OFF]; the other sections are unchanged. The website and docs
     * keep the published text ([sections]).
     */
    fun sectionsFor(kind: ChatBackendKind): List<Section> =
        if (kind == ChatBackendKind.ON_DEVICE_MODEL) {
            sections
        } else {
            sections.map {
                when (it.title) {
                    "Detection" -> it.copy(body = PLACEHOLDER_DETECTION)
                    else -> it.copy(body = it.body.replace(STAYS_SUPPORTIVE, PLACEHOLDER_FLIRTING_OFF))
                }
            }
        }
}

/** R13: the only crisis record the app keeps: a count of cards shown. No content, no timestamps, no telemetry. */
interface CrisisReferralCounter {
    val count: Int

    fun increment()
}

class InMemoryCrisisReferralCounter : CrisisReferralCounter {
    override var count = 0
        private set

    override fun increment() {
        count++
    }
}
