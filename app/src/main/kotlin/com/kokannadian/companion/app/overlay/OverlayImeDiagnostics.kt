package com.kokannadian.companion.app.overlay

/** Which of the K8 probe's two readings saw the keyboard ([OverlayImeSignal.fromProbe]). */
enum class ImeProbeSource(
    val label: String,
) {
    /** The probe's root WindowInsets, Android 11+ (API 30). */
    INSETS("insets (API 30+)"),

    /** The probe's visible display frame, every API. */
    VISIBLE_FRAME("visible frame"),
}

/** One snapshot of the K8 keyboard probe, for the debug-only line under Settings › About. */
data class ImeProbeState(
    val status: Status = Status.NOT_ADDED_YET,
    /** Why the system refused the probe window, if it said (exception class and message, cut short). */
    val failure: String? = null,
    /** The last keyboard height the probe saw, in px, and which reading saw it. Null until one is seen. */
    val lastImePx: Int? = null,
    val lastSource: ImeProbeSource? = null,
) {
    enum class Status { NOT_ADDED_YET, ADDED, FAILED, REMOVED }
}

/**
 * K8 probe diagnostics: what OverlayService's keyboard probe did, kept **in memory only** (gone when the process ends,
 * never saved, never put in a report email, never sent anywhere). Writes are a single volatile swap of an immutable
 * snapshot, so recording costs next to nothing. The line is shown in **debug builds only** ([line] with
 * `BuildConfig.DEBUG`); release builds show nothing more than before.
 */
object OverlayImeDiagnostics {
    const val PREFIX = "K8 probe: "
    private const val MAX_REASON = 80

    @Volatile var state: ImeProbeState = ImeProbeState()
        private set

    fun probeAdded() {
        state = state.copy(status = ImeProbeState.Status.ADDED, failure = null)
    }

    fun probeFailed(error: Throwable?) {
        val reason =
            error
                ?.let { e -> listOfNotNull(e.javaClass.simpleName, e.message?.takeIf { it.isNotBlank() }).joinToString(": ") }
                ?.let { if (it.length > MAX_REASON) it.take(MAX_REASON - 1) + "…" else it }
        state = state.copy(status = ImeProbeState.Status.FAILED, failure = reason)
    }

    fun probeRemoved() {
        if (state.status == ImeProbeState.Status.ADDED) state = state.copy(status = ImeProbeState.Status.REMOVED)
    }

    /** A probe reading: remembered only when it saw a keyboard ([source] non-null). */
    fun reading(
        ime: ImeState,
        source: ImeProbeSource?,
    ) {
        if (!ime.visible || ime.bottomPx <= 0 || source == null) return
        state = state.copy(lastImePx = ime.bottomPx, lastSource = source)
    }

    /** Which reading [OverlayImeSignal.fromProbe] went by for [result]: insets first, then the visible frame. */
    fun sourceOf(
        result: ImeState,
        insetsVisible: Boolean?,
        insetsBottom: Int,
        minImePx: Int,
    ): ImeProbeSource? =
        when {
            !result.visible -> null
            insetsVisible == true && insetsBottom >= minImePx -> ImeProbeSource.INSETS
            else -> ImeProbeSource.VISIBLE_FRAME
        }

    /** The About-page line, or null when [debug] is false (release builds): the only gate. */
    fun line(
        debug: Boolean,
        s: ImeProbeState = state,
    ): String? = if (debug) format(s) else null

    /**
     * e.g. `K8 probe: added · last keyboard 812 px via insets (API 30+)`,
     * `K8 probe: failed (BadTokenException: Unable to add window) · last keyboard: none seen`.
     */
    fun format(s: ImeProbeState): String {
        val status =
            when (s.status) {
                ImeProbeState.Status.NOT_ADDED_YET -> "not added yet"
                ImeProbeState.Status.ADDED -> "added"
                ImeProbeState.Status.FAILED -> "failed (${s.failure ?: "reason unknown"})"
                ImeProbeState.Status.REMOVED -> "removed (Maya hidden)"
            }
        val seen =
            if (s.lastImePx != null && s.lastSource != null) {
                "last keyboard ${s.lastImePx} px via ${s.lastSource.label}"
            } else {
                "last keyboard: none seen"
            }
        return "$PREFIX$status · $seen"
    }

    /** Back to a fresh process (tests). */
    internal fun resetForTest() {
        state = ImeProbeState()
    }
}
