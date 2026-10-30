package com.kokannadian.companion.licensing

/**
 * Time sources for the trial, injected so tests can control them.
 * On Android use [com.kokannadian.companion.licensing.android.AndroidTrialClock].
 */
interface TrialClock {
    /** Wall-clock time (epoch millis). The user can change this, so it is never trusted to go forward. */
    fun wallMillis(): Long

    /** Monotonic time since boot (`SystemClock.elapsedRealtime`). Unaffected by clock changes; resets on reboot. */
    fun elapsedRealtimeMillis(): Long

    /** Boot counter (`Settings.Global.BOOT_COUNT`), or null if unavailable. Used to tell whether [elapsedRealtimeMillis] reset. */
    fun bootCount(): Int?

    fun sample(): TimeSample = TimeSample(wallMillis(), elapsedRealtimeMillis(), bootCount())
}

/** One reading of all three time sources. */
data class TimeSample(
    val wallMillis: Long,
    val elapsedRealtimeMillis: Long,
    val bootCount: Int?,
)
