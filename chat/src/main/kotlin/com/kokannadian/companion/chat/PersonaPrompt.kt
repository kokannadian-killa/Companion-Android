package com.kokannadian.companion.chat

/**
 * Loads the PG-13 system prompt generated from persona/persona.md (assets/persona/system_prompt.md,
 * regenerate with scripts/sync_persona.sh) and fills in the name placeholders.
 */
object PersonaPrompt {
    const val ASSET_PATH = "persona/system_prompt.md"
    const val DEFAULT_COMPANION_NAME = "Companion" // working name until Ko picks one

    fun render(
        template: String,
        companionName: String = DEFAULT_COMPANION_NAME,
        userName: String? = null,
    ): String =
        template
            .replace("{{companion_name}}", companionName)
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
}
