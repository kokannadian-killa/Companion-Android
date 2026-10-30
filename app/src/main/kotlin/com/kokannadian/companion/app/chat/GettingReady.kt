package com.kokannadian.companion.app.chat

import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.ModelState

/**
 * The "getting ready" card's status line (Companion Lead, 2026-10-30): in a native build whose model isn't loaded
 * ([ChatReadiness.NOT_READY]) every model state has one, so the chat never sits blocked without saying why. Pure, so
 * it is unit-tested; [ModelSetupCard] maps it to strings.
 */
enum class GettingReady {
    CHECKING,
    NEEDS_DOWNLOAD,
    DOWNLOADING,
    LOADING,
    FAILED_DOWNLOAD,
    FAILED_CHECKSUM,
    FAILED_LOAD,
    UNAVAILABLE,
    ;

    /** A retry the card offers: the size / Wi-Fi prompt again (download) or loading the file that's already here. */
    val retry: Retry?
        get() =
            when (this) {
                FAILED_DOWNLOAD, FAILED_CHECKSUM -> Retry.DOWNLOAD
                FAILED_LOAD -> Retry.LOAD
                else -> null
            }

    enum class Retry { DOWNLOAD, LOAD }

    companion object {
        /** null = show nothing: the model answers ([ChatReadiness.LOCAL_MODEL]) or there is no model ([ChatReadiness.ECHO]). */
        fun of(
            readiness: ChatReadiness,
            state: ModelState,
        ): GettingReady? {
            if (readiness != ChatReadiness.NOT_READY) return null
            return when (state) {
                ModelState.Checking -> CHECKING
                ModelState.NeedsDownload -> NEEDS_DOWNLOAD
                is ModelState.Downloading -> DOWNLOADING
                // Ready but not yet switched (or just unloaded): the backend is about to change; say it's loading.
                ModelState.Loading, ModelState.Ready -> LOADING
                is ModelState.Failed ->
                    when (state.reason) {
                        ModelState.Reason.DOWNLOAD -> FAILED_DOWNLOAD
                        ModelState.Reason.CHECKSUM -> FAILED_CHECKSUM
                        ModelState.Reason.LOAD -> FAILED_LOAD
                    }
                ModelState.Unavailable -> UNAVAILABLE
            }
        }
    }
}
