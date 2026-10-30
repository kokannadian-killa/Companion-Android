package com.kokannadian.companion.app.companion

import com.kokannadian.companion.chat.compliance.ChatBackendKind

/**
 * App copy that docs/IN-APP-COPY-AUDIT.md marks "true only after chat-native", chosen by [ChatBackendKind] (the same
 * honest-placeholder pattern as the R2/R3 banner and the onboarding Privacy line): the model wording for
 * [ChatBackendKind.ON_DEVICE_MODEL] (every release build: the native model is the only backend that may answer), and a
 * placeholder that claims no model for [ChatBackendKind.PLACEHOLDER] (a test build without the native bridge, where
 * Echo answers). Pure, so the choice is unit-tested (PlaceholderCopyTest). The Settings strings live in strings.xml
 * (`*_placeholder`).
 */
object PlaceholderCopy {
    /** The chat's opening line in a test build: no "what's on your mind?" chat the placeholder can't hold. */
    const val GREETING_PLACEHOLDER_TAIL =
        "This is a test build, so my chat replies are only a placeholder for now, " +
            "but I can still help with reminders, alarms, timers and notes."

    /** Added after each companion's vibe on the picker cards in a test build: the personalities need the model. */
    const val VIBE_PLACEHOLDER_NOTE = "(Test build: the personality comes with the chat model.)"

    /** ChatScreen's opening line (shown while the chat is empty). */
    fun greeting(
        name: String,
        kind: ChatBackendKind,
    ): String =
        if (kind == ChatBackendKind.ON_DEVICE_MODEL) "Hi! I'm $name. What's on your mind?" else "Hi! I'm $name. $GREETING_PLACEHOLDER_TAIL"

    /** The picker card's vibe line (CompanionPicker). */
    fun vibe(
        vibe: String,
        kind: ChatBackendKind,
    ): String = if (kind == ChatBackendKind.ON_DEVICE_MODEL) vibe else "$vibe $VIBE_PLACEHOLDER_NOTE"
}
