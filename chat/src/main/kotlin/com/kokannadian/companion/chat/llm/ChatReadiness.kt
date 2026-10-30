package com.kokannadian.companion.chat.llm

/**
 * Who may answer a chat message right now (Companion Lead, 2026-10-30: Echo never answers in a build with native code).
 * Pure, so the rule is unit-testable without Android.
 *
 * - [ECHO]: the build has no native llama.cpp bridge (`BuildConfig.CHAT_NATIVE` = false, debug/test builds only).
 *   [com.kokannadian.companion.chat.EchoLlmBackend] is the only backend and the copy says it's a placeholder.
 * - [LOCAL_MODEL]: native build and the on-device model is loaded ([SwitchableLlmBackend.isLocal]).
 * - [NOT_READY]: native build and the model isn't loaded yet: before the download, while downloading or loading, after
 *   a failed download or load, or when the library can't load on this phone. Ordinary chat is held (not sent,
 *   not counted, the text stays in the box) and the chat shows a "getting ready" card. A message the crisis check
 *   flags still goes through, because the crisis card needs no model, and so does a command the offline IntentParser
 *   recognises (K19): it goes to the tool flow with its normal approval card, with no model call.
 */
enum class ChatReadiness {
    ECHO,
    LOCAL_MODEL,
    NOT_READY,
    ;

    /**
     * Whether a message may go to the controller: always for a crisis message (R9/R10) and for one the offline tool
     * path handles without the model ([toolIntent], K19: reminders, alarms, timers, notes, calendar...), else unless
     * [NOT_READY].
     */
    fun admits(
        crisis: Boolean,
        toolIntent: Boolean = false,
    ): Boolean = crisis || toolIntent || this != NOT_READY

    companion object {
        /**
         * @param nativeCompiledIn the build has the native bridge (`BuildConfig.CHAT_NATIVE`, a compile-time flag: no
         *   library load is needed to read it).
         * @param localModelActive the on-device model is loaded and is the backend ([SwitchableLlmBackend.isLocal]).
         */
        fun of(
            nativeCompiledIn: Boolean,
            localModelActive: Boolean,
        ): ChatReadiness =
            when {
                !nativeCompiledIn -> ECHO
                localModelActive -> LOCAL_MODEL
                else -> NOT_READY
            }

        /**
         * Shown as her reply only if a message reaches the backend while the model isn't loaded (a race with an unload;
         * the app holds messages before that). Never an Echo reply, never a claim the model answered.
         */
        const val NOT_READY_REPLY =
            "I can't reply yet: my chat model isn't loaded on your phone. Please send that again once I'm ready."
    }
}

/** The model isn't loaded and this build may not fall back to Echo ([SwitchableLlmBackend] with fallbackAllowed=false). */
class ModelNotReadyException : IllegalStateException("The on-device chat model isn't loaded yet")
