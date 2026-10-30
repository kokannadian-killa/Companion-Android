package com.kokannadian.companion.app.chat

import android.content.Context
import android.text.format.Formatter
import androidx.annotation.StringRes
import com.kokannadian.companion.R
import com.kokannadian.companion.chat.llm.ModelState
import com.kokannadian.companion.chat.llm.StorageCheck
import java.util.Locale

/**
 * The "getting ready" status copy for a [GettingReady] step, shared by the chat's [ModelSetupCard] and the push-to-talk
 * screen so voice gives exactly the status text shows (same strings_model.xml lines, no voice-only wording). Pure:
 * [Line] is a string resource and its arguments; [Size] arguments are formatted with the phone's file-size format.
 */
object GettingReadyCopy {
    /** A file size argument, formatted by [resolve] (Formatter.formatShortFileSize). */
    data class Size(
        val bytes: Long,
    )

    data class Line(
        @StringRes val id: Int,
        val args: List<Any> = emptyList(),
    ) {
        fun resolve(context: Context): String =
            context.getString(
                id,
                *args.map { if (it is Size) Formatter.formatShortFileSize(context, it.bytes) else it }.toTypedArray(),
            )
    }

    /** The status line for [step] ([state] gives the download numbers, [companionName] the name). */
    fun status(
        step: GettingReady,
        state: ModelState,
        companionName: String,
        locale: Locale = Locale.getDefault(),
    ): Line =
        when (step) {
            GettingReady.CHECKING -> Line(R.string.model_ready_checking)
            GettingReady.NEEDS_DOWNLOAD -> Line(R.string.model_ready_needs_download, listOf(companionName))
            GettingReady.DOWNLOADING -> {
                val d = state as? ModelState.Downloading ?: ModelState.Downloading(0, 0, 1)
                Line(R.string.model_downloading, listOf(percent(d), Size(d.bytes), Size(d.total)))
            }
            GettingReady.LOADING -> Line(R.string.model_loading)
            GettingReady.FAILED_DOWNLOAD -> Line(R.string.model_failed_download)
            GettingReady.FAILED_CHECKSUM -> Line(R.string.model_failed_checksum)
            GettingReady.FAILED_LOAD -> Line(R.string.model_failed_load)
            GettingReady.FAILED_STORAGE -> {
                val short = (state as? ModelState.Failed)?.shortBytes ?: 0L
                Line(R.string.model_failed_storage, listOf(StorageCheck.freeUpGbText(short, locale)))
            }
            GettingReady.CANT_RUN_RAM -> Line(R.string.model_cant_run_ram, listOf(companionName))
            GettingReady.CANT_RUN_MEMORY_NOW -> Line(R.string.model_cant_run_memory_now)
            GettingReady.CANT_RUN_CRASHED -> Line(R.string.model_cant_run_crashed, listOf(companionName))
            GettingReady.UNAVAILABLE -> Line(R.string.model_ready_unavailable, listOf(companionName))
        }

    /** "Connection dropped, resuming (try 2 of 3)" while a download retries, else null. */
    fun retrying(state: ModelState): Line? =
        (state as? ModelState.Downloading)
            ?.takeIf { it.attempt > 1 }
            ?.let { Line(R.string.model_retrying, listOf(it.attempt, MAX_ATTEMPTS)) }

    /** Download progress 0..100 for [ModelState.Downloading], else null (no bar). */
    fun progressPercent(state: ModelState): Int? = (state as? ModelState.Downloading)?.let(::percent)

    /**
     * The card's "your message stays in the box" line, or null when the model can't run on this phone: "until ready"
     * would be untrue there (low free memory right now is the exception, since Try again can fix it).
     */
    fun held(
        step: GettingReady,
        companionName: String,
    ): Line? =
        if (step.cantRun && step != GettingReady.CANT_RUN_MEMORY_NOW) null else Line(R.string.model_ready_held, listOf(companionName))

    private fun percent(d: ModelState.Downloading): Int = if (d.total > 0) (d.bytes * 100 / d.total).toInt().coerceIn(0, 100) else 0

    /** Same as ModelSetup's default attempts. */
    const val MAX_ATTEMPTS = 3
}
