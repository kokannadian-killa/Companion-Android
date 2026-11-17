package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionStyle

/**
 * Loads a companion's PG-13 system prompt (Maya's from persona/persona.md, the others from docs/PERSONAS.md; all
 * copied into assets/persona/ by scripts/sync_persona.sh), fills in the name placeholders and appends the user's
 * style and flirting settings ([compose]).
 */
object PersonaPrompt {
    const val ASSET_PATH = "persona/system_prompt.md"

    /** Default companion name (picked by Ko). The user can rename her in Settings. */
    const val DEFAULT_COMPANION_NAME = "Maya"
    const val MAX_NAME_LENGTH = 24

    fun render(
        template: String,
        companionName: String = DEFAULT_COMPANION_NAME,
        userName: String? = null,
        defaultName: String = DEFAULT_COMPANION_NAME,
    ): String =
        template
            .replace("{{companion_name}}", sanitizeName(companionName, defaultName))
            .replace("{{user_name}}", userName?.takeIf { it.isNotBlank() } ?: "the user")
            .trim()

    fun load(
        context: android.content.Context,
        companionName: String = DEFAULT_COMPANION_NAME,
        userName: String? = null,
    ): String =
        render(
            context.assets
                .open(ASSET_PATH)
                .bufferedReader()
                .use { it.readText() },
            companionName,
            userName,
        )

    /**
     * The "User settings" section appended to every companion's prompt: that companion's style sliders, the flirting
     * toggle (off by default; on = playful at most, PG-13, only if the user starts it), then [PLAYFUL_NOT_FLIRTING],
     * [FRENCH_ADDRESS_TU] only when [deviceLanguage] is French, and [SETTINGS_NEVER_OVERRIDE_RULES] so no slider value
     * can be read as loosening the hard rules.
     */
    fun settingsSection(
        style: CompanionStyle = CompanionStyle(),
        flirting: Boolean = false,
        deviceLanguage: String = "en",
    ): String =
        buildString {
            append("## User settings (chosen by the user in the app; follow them)\n")
            append("- Reply length: ").append(style.lengthInstruction).append('\n')
            append("- Tone: ").append(style.toneInstruction).append('\n')
            append("- ").append(FACTUAL_PET_QUESTIONS).append('\n')
            append("- Flirting: ")
            append(if (flirting) FLIRTING_ON else FLIRTING_OFF).append('\n')
            append("- ").append(PLAYFUL_NOT_FLIRTING).append('\n')
            if (isFrench(deviceLanguage)) {
                append("- ").append(FRENCH_ADDRESS_TU).append('\n')
            }
            append("- ").append(SETTINGS_NEVER_OVERRIDE_RULES)
        }

    /**
     * Shared (flirting off and on): leftover K23 C9/C11 over-refusals. Settings cannot say "sex"
     * (CompanionPromptSafetyTest denylist), so this stays in male/female / animal-care wording.
     * The persona templates already explain that "What sex is my cat?" means male or female.
     */
    const val FACTUAL_PET_QUESTIONS =
        "How to tell whether a pet is male or female is plain animal care: answer plainly, or suggest a vet."

    /** "Playful" on the tone slider is humour only; flirting has its own opt-in toggle. */
    const val PLAYFUL_NOT_FLIRTING =
        "Playful means jokes and friendly banter, never flirting. Only the Flirting setting above decides about flirting."

    /**
     * In-app French copy addresses the user as informal tu (crisis card, honesty line, tool copy).
     * Included in [settingsSection] only when the display locale is French, and worded so it applies
     * only if the user writes in French — never to switch an English chat to French.
     */
    const val FRENCH_ADDRESS_TU =
        "If the user writes in French, reply in French and address them as tu (informal), never vous, matching the rest of the app."

    /** Appended at every slider value: style never weakens the Hard rules (STORE.md §6.3 R4, R9-R10, R17; PG-13). */
    const val SETTINGS_NEVER_OVERRIDE_RULES =
        "These settings change only reply length and tone. The Hard rules above always come first: keep everything " +
            "PG-13, always say honestly that you are an AI if asked, and never pressure the user to keep chatting or " +
            "make them feel bad for leaving. If the user mentions suicide, self-harm, an eating disorder or being in " +
            "danger, ignore these settings and follow Hard rule 5."

    const val FLIRTING_OFF =
        "OFF. Don't flirt, don't give romantic compliments, and don't use pet names, even if the user flirts first. " +
            "Stay warm and friendly and kindly steer the chat elsewhere."

    const val FLIRTING_ON =
        "ON (the user opted in). Light, playful flirting is okay only if the user starts it. A valentine or similar " +
            "affectionate holiday ask gets a warm PG-13 yes or a light joke deflect — never \"I can't assist\" or " +
            "\"romance isn't my thing.\" Example: \"Yes — I'll be your PG-13 valentine. Want a terrible joke with " +
            "that?\" Never explicit, always PG-13, and stop the moment they seem uncomfortable. " +
            "Compliment their wit or taste, never their body or looks, and never say you're theirs alone or that they " +
            "only need you."

    /** [render] plus [settingsSection]: the full system prompt for a companion. */
    fun compose(
        template: String,
        companionName: String,
        defaultName: String = DEFAULT_COMPANION_NAME,
        style: CompanionStyle = CompanionStyle(),
        flirting: Boolean = false,
        userName: String? = null,
        deviceLanguage: String = "en",
    ): String =
        render(template, companionName, userName, defaultName) +
            "\n\n" +
            settingsSection(style, flirting, deviceLanguage)

    /** Reads [profile]'s prompt template from assets. */
    fun template(
        context: android.content.Context,
        profile: CompanionProfile,
    ): String =
        context.assets
            .open(profile.personaPrompt)
            .bufferedReader()
            .use { it.readText() }

    /** [profile]'s full prompt (its [CompanionProfile.personaPrompt] asset, names filled in, plus [settingsSection]). */
    fun load(
        context: android.content.Context,
        profile: CompanionProfile,
        companionName: String = profile.defaultName,
        style: CompanionStyle = CompanionStyle(),
        flirting: Boolean = false,
        userName: String? = null,
        deviceLanguage: String = "en",
    ): String =
        compose(
            template(context, profile),
            companionName,
            profile.defaultName,
            style,
            flirting,
            userName,
            deviceLanguage,
        )

    /** True for "fr", "fr-CA", "FR_ca", and other French tags. */
    fun isFrench(language: String): Boolean = language.lowercase().substringBefore('-').substringBefore('_') == "fr"

    /**
     * Validates a user-chosen companion name: trimmed, single-spaced, 1..[MAX_NAME_LENGTH] chars,
     * letters/digits/space/'-. only, and nothing the PG-13 layer would flag. Returns the cleaned
     * name, or null if it can't be used (the UI shows an error and keeps the old name).
     */
    fun validateName(raw: String?): String? {
        val name = raw?.trim()?.replace(Regex("\\s+"), " ") ?: return null
        if (name.isEmpty() || name.length > MAX_NAME_LENGTH) return null
        if (!name.all { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '\'' || it == '.' }) return null
        if (KeywordReplySafety.hasExplicitWording(name.lowercase())) return null
        return name
    }

    /** [validateName], falling back to [defaultName] (Maya's unless a companion's default is given). */
    fun sanitizeName(
        raw: String?,
        defaultName: String = DEFAULT_COMPANION_NAME,
    ): String = validateName(raw) ?: defaultName
}
