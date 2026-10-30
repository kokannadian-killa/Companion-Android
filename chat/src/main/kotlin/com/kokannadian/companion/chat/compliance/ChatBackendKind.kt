package com.kokannadian.companion.chat.compliance

/**
 * Which chat backend the user-facing copy may describe: the R2/R3 AI notice banner and the onboarding Privacy page.
 * Pure (no Android), so the copy choice is unit-testable.
 *
 * Decision (Companion Lead, 2026-10-30), including before the model has finished downloading:
 * - [ON_DEVICE_MODEL] when the on-device model is the backend that answers now (`ChatSession.localEngine` loaded,
 *   `SwitchableLlmBackend.isLocal`) **or** the only one that may answer: the native llama.cpp bridge is compiled in
 *   (`BuildConfig.CHAT_NATIVE`, a compile-time flag, so no `System.loadLibrary` is needed for the copy). So a release
 *   build (native on by default) shows the on-device wording and the legally required R2 text ("You're chatting with
 *   an AI, not a person...") from the first launch, also while the model is not downloaded yet, downloading, loading,
 *   or after a failed download. In those states nothing answers ordinary messages: Echo never answers in a native
 *   build ([com.kokannadian.companion.chat.llm.ChatReadiness]), and the chat shows a "getting ready" card instead.
 * - [PLACEHOLDER] only when the native bridge is not in the build: a test / debug build where Echo is the only
 *   backend and can never be replaced. Only then does the copy say it's a test build, not a person, and the replies
 *   are a placeholder, not AI.
 */
enum class ChatBackendKind {
    ON_DEVICE_MODEL,
    PLACEHOLDER,
    ;

    companion object {
        /**
         * @param nativeCompiledIn the llama.cpp JNI bridge is compiled into this build (`BuildConfig.CHAT_NATIVE`).
         * @param localModelActive the on-device model is the active backend right now (`SwitchableLlmBackend.isLocal`).
         */
        fun of(
            nativeCompiledIn: Boolean,
            localModelActive: Boolean,
        ): ChatBackendKind = if (localModelActive || nativeCompiledIn) ON_DEVICE_MODEL else PLACEHOLDER
    }
}

/** True when the copy may say the chat model runs on this device (see [ChatBackendKind] for the pre-download rule). */
fun isOnDeviceModelActive(
    nativeCompiledIn: Boolean,
    localModelActive: Boolean,
): Boolean = ChatBackendKind.of(nativeCompiledIn, localModelActive) == ChatBackendKind.ON_DEVICE_MODEL
