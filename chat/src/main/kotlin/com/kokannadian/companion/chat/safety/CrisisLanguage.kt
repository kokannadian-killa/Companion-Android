package com.kokannadian.companion.chat.safety

/**
 * Which language the crisis card (STORE.md §6.3 R10/R11) is shown in: the language of the message that triggered it
 * when it can be told (French or English, by common function words), else the device language. Only the words and
 * labels change; the phone numbers are still chosen by region ([CrisisResources.select]). Runs on-device, keeps nothing.
 */
object CrisisLanguage {
    const val ENGLISH = "en"
    const val FRENCH = "fr"

    /** Languages the card has strings for (values/ and values-fr/). */
    val SUPPORTED = setOf(ENGLISH, FRENCH)

    private val french =
        setOf(
            "je",
            "j",
            "moi",
            "mon",
            "ma",
            "mes",
            "tu",
            "te",
            "t",
            "toi",
            "ne",
            "n",
            "pas",
            "plus",
            "suis",
            "veux",
            "vais",
            "envie",
            "mourir",
            "mort",
            "morte",
            "vie",
            "rien",
            "personne",
            "c",
            "est",
            "et",
            "le",
            "la",
            "les",
            "un",
            "une",
            "des",
            "du",
            "de",
            "que",
            "qu",
            "qui",
            "pour",
            "avec",
            "sans",
            "fardeau",
            "trop",
            "tout",
            "faire",
            "encore",
            "pourquoi",
            "jamais",
            "aide",
            "mal",
            "veut",
            "sert",
            "ca",
            "suicider",
            "tuer",
            "finir",
            "en",
            "ai",
            "fais",
        )

    private val english =
        setOf(
            "i",
            "im",
            "i'm",
            "i've",
            "ive",
            "my",
            "myself",
            "you",
            "want",
            "to",
            "the",
            "and",
            "is",
            "it",
            "of",
            "die",
            "dead",
            "kill",
            "life",
            "nothing",
            "anymore",
            "can't",
            "cant",
            "don't",
            "dont",
            "just",
            "be",
            "feel",
            "not",
            "what",
            "why",
            "all",
            "end",
            "point",
            "burden",
            "hurt",
            "want",
            "going",
            "everyone",
            "nobody",
            "better",
            "off",
            "without",
            "anyone",
            "help",
            "this",
            "that",
            "with",
            "for",
            "am",
            "it's",
            "its",
            "gonna",
            "wanna",
            "never",
        )

    /** "fr" or "en" when [text] reads clearly as one of them, else null (too short, mixed or another language). */
    fun detect(text: String): String? {
        val t = CrisisDetector.normalise(text)
        // Split French elisions (j'ai -> j ai, c'est -> c est) but keep English contractions (i'm, don't) whole.
        val words =
            t
                .replace(Regex("\\b(j|m|t|c|n|l|s|qu|d)'(?=[a-z])")) { it.groupValues[1] + " " }
                .split(Regex("[^a-z']+"))
                .map { it.trim('\'') }
                .filter { it.isNotEmpty() }
        val accents = text.count { it in "éèêëàâçùûôîïœÉÈÊÀÇ" }.coerceAtMost(2)
        val fr = words.count { it in french } + accents
        val en = words.count { it in english }
        return when {
            fr > en -> FRENCH
            en > fr -> ENGLISH
            else -> null
        }
    }

    /** The card language: [text]'s language if known, else [deviceLanguage] if the card has it, else English. */
    fun resolve(
        text: String,
        deviceLanguage: String,
    ): String {
        detect(text)?.let { return it }
        val device = deviceLanguage.lowercase().substringBefore('-').substringBefore('_')
        return if (device in SUPPORTED) device else ENGLISH
    }
}
