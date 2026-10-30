package com.kokannadian.companion.chat.compliance

import com.kokannadian.companion.chat.BuildConfig

/**
 * The chat backend this build can ever answer with, for copy that must not claim more than the build does
 * (docs/IN-APP-COPY-AUDIT.md, rows "true only after chat-native"). Follows the [ChatBackendKind] decision: a build with
 * the native llama.cpp bridge (`BuildConfig.CHAT_NATIVE`, every release build) only ever answers with the on-device model
 * (Echo never answers there), so it is [ChatBackendKind.ON_DEVICE_MODEL] from the first launch; a build without it can
 * only answer with the Echo placeholder, so it is [ChatBackendKind.PLACEHOLDER]. A compile-time fact, so screens that
 * have no [com.kokannadian.companion.chat.ChatController] at hand (Settings, Licences, the chat greeting) can read it.
 */
object ChatBuild {
    /** Tests only: replaces `BuildConfig.CHAT_NATIVE` for [backendKind] (null = the build's flag). */
    @Volatile
    var nativeOverrideForTests: Boolean? = null

    val nativeCompiledIn: Boolean get() = nativeOverrideForTests ?: BuildConfig.CHAT_NATIVE

    /** Without the bridge no local model can be active, so `localModelActive` is false here. */
    val backendKind: ChatBackendKind get() = ChatBackendKind.of(nativeCompiledIn, localModelActive = false)
}
