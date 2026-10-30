package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.safety.KeywordReplySafety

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
    ): String =
        template
            .replace("{{companion_name}}", sanitizeName(companionName))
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

    /** [validateName], falling back to [DEFAULT_COMPANION_NAME]. */
    fun sanitizeName(raw: String?): String = validateName(raw) ?: DEFAULT_COMPANION_NAME
}
