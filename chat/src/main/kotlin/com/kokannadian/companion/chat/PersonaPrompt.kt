package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.companion.CompanionProfile

/**
 * Loads the PG-13 system prompt generated from persona/persona.md (assets/persona/system_prompt.md,
 * regenerate with scripts/sync_persona.sh) and fills in the name placeholders.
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

    /** [profile]'s prompt (its [CompanionProfile.personaPrompt] asset) with [companionName] filled in. */
    fun load(
        context: android.content.Context,
        profile: CompanionProfile,
        companionName: String = profile.defaultName,
        userName: String? = null,
    ): String =
        render(
            context.assets
                .open(profile.personaPrompt)
                .bufferedReader()
                .use { it.readText() },
            companionName,
            userName,
            profile.defaultName,
        )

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
