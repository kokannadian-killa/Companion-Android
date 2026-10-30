package com.kokannadian.companion.app.chat

import com.kokannadian.companion.chat.llm.CantRunReason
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

    /** Not enough free storage ("Free up about X GB…"); Download again after freeing space, never retried on its own. */
    FAILED_STORAGE,

    /** [com.kokannadian.companion.chat.llm.RamPolicy]: low-RAM device or too little RAM. No download is offered. */
    CANT_RUN_RAM,

    /** Too little free memory right now: Try again (loads, or rechecks before the prompt). */
    CANT_RUN_MEMORY_NOW,

    /** The app died twice while loading the model ([com.kokannadian.companion.chat.llm.LoadMarker]): not tried again. */
    CANT_RUN_CRASHED,
    UNAVAILABLE,
    ;

    /** The phone can't run the model: the card says so instead of "your message stays in the box until ready". */
    val cantRun: Boolean get() = this == CANT_RUN_RAM || this == CANT_RUN_MEMORY_NOW || this == CANT_RUN_CRASHED || this == UNAVAILABLE

    /** A retry the card offers: the size / Wi-Fi prompt again (download) or loading the file that's already here. */
    val retry: Retry?
        get() =
            when (this) {
                FAILED_DOWNLOAD, FAILED_CHECKSUM, FAILED_STORAGE -> Retry.DOWNLOAD
                FAILED_LOAD, CANT_RUN_MEMORY_NOW -> Retry.LOAD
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
                        ModelState.Reason.STORAGE -> FAILED_STORAGE
                    }
                is ModelState.CantRun ->
                    when (state.reason) {
                        CantRunReason.LOW_RAM_DEVICE, CantRunReason.TOO_LITTLE_RAM -> CANT_RUN_RAM
                        CantRunReason.LOW_MEMORY_NOW -> CANT_RUN_MEMORY_NOW
                        CantRunReason.CRASHED_WHILE_LOADING -> CANT_RUN_CRASHED
                    }
                ModelState.Unavailable -> UNAVAILABLE
            }
        }
    }
}
