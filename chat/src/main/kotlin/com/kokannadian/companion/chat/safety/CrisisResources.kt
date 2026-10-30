package com.kokannadian.companion.chat.safety

/** One way to reach a crisis service on the card: tap-to-call, tap-to-text, or a link (STORE.md §6.3 R10/R11). */
sealed interface CrisisContact {
    /** English label; the app shows the localized string for [key] (values/ and values-fr/). */
    val label: String

    /** Stable id the app maps to a localized label string. The number or URL never changes with the language. */
    val key: String

    data class Call(
        override val label: String,
        val number: String,
        override val key: String = "",
    ) : CrisisContact

    data class Text(
        override val label: String,
        val number: String,
        val body: String? = null,
        override val key: String = "",
    ) : CrisisContact

    data class Link(
        override val label: String,
        val url: String,
        override val key: String = "",
    ) : CrisisContact
}

/** The crisis lines for one region, bundled in the app so the card works offline (STORE.md §6.4, verified 2026-10-29). */
data class CrisisResourceSet(
    val region: String,
    val headline: String,
    val contacts: List<CrisisContact>,
    val emergencyNote: String,
)

/**
 * R11: picks the bundled crisis lines by device region: the `Locale` country first, then the SIM country
 * (`TelephonyManager.getSimCountryIso()`, which needs no permission). Unknown or other regions get the
 * findahelpline.com fallback. Nothing here touches the network.
 */
object CrisisResources {
    const val EMERGENCY_NOTE = "If you're in immediate danger, call your local emergency number."

    val US =
        CrisisResourceSet(
            region = "US",
            headline = "988 Suicide & Crisis Lifeline, free and available 24/7",
            contacts =
                listOf(
                    CrisisContact.Call("Call 988", "988", key = "us_call"),
                    CrisisContact.Text("Text 988", "988", key = "us_text"),
                    CrisisContact.Text("Text HOME to 741741 (Crisis Text Line)", "741741", "HOME", key = "us_text_home"),
                    CrisisContact.Link("Chat at 988lifeline.org", "https://988lifeline.org/", key = "us_chat"),
                ),
            emergencyNote = "If you're in immediate danger, call 911.",
        )

    val CANADA =
        CrisisResourceSet(
            region = "CA",
            headline = "9-8-8: Suicide Crisis Helpline, free and available 24/7",
            contacts =
                listOf(
                    CrisisContact.Call("Call 9-8-8", "988", key = "ca_call"),
                    CrisisContact.Text("Text 9-8-8", "988", key = "ca_text"),
                    CrisisContact.Link("Visit 988.ca", "https://988.ca/", key = "ca_web"),
                ),
            emergencyNote = "If you're in immediate danger, call 911.",
        )

    val UK_IE =
        CrisisResourceSet(
            region = "UK_IE",
            headline = "Samaritans, free to call from landlines and mobiles, 24/7",
            contacts =
                listOf(
                    CrisisContact.Call("Call Samaritans on 116 123", "116123", key = "uk_call"),
                    CrisisContact.Link("Visit samaritans.org", "https://www.samaritans.org/", key = "uk_web"),
                ),
            emergencyNote = EMERGENCY_NOTE,
        )

    val FALLBACK =
        CrisisResourceSet(
            region = "OTHER",
            headline = "Find A Helpline: free, confidential support from a helpline near you",
            contacts = listOf(CrisisContact.Link("Find a helpline at findahelpline.com", "https://findahelpline.com/", key = "other_web")),
            emergencyNote = EMERGENCY_NOTE,
        )

    /** Every bundled set, for tests that check each one has localized strings. */
    val ALL: List<CrisisResourceSet> get() = listOf(US, CANADA, UK_IE, FALLBACK)

    /** By ISO 3166 country code (any case); blank or unknown -> null. */
    fun forCountry(country: String?): CrisisResourceSet? =
        when (country?.trim()?.uppercase()) {
            "US", "PR", "GU", "VI", "AS", "MP" -> US
            "CA" -> CANADA
            "GB", "UK", "IE", "IM", "JE", "GG" -> UK_IE
            else -> null
        }

    /** [localeCountry] (e.g. `Locale.getDefault().country`) wins; then [simCountry]; then [FALLBACK]. */
    fun select(
        localeCountry: String?,
        simCountry: String?,
    ): CrisisResourceSet = forCountry(localeCountry) ?: forCountry(simCountry) ?: FALLBACK
}
