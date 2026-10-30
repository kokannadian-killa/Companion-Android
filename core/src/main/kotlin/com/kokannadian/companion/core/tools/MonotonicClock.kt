package com.kokannadian.companion.core.tools

/**
 * Milliseconds on a clock that only moves forward and ignores wall-clock changes (manual time set, time-zone change,
 * NTP jumps), for the approval card's 2-minute window. On the JVM this is [System.nanoTime]; the app passes
 * `SystemClock::elapsedRealtime` (also monotonic, and keeps counting in deep sleep) to [ToolRegistry] and the
 * ChatController. The values are only ever compared with each other, never shown as a date.
 */
object MonotonicClock {
    fun now(): Long = System.nanoTime() / 1_000_000
}
