package com.kokannadian.companion.licensing

/** Test clock: move wall and monotonic time independently, and simulate reboots. */
class FakeTrialClock(
    var wall: Long = 1_700_000_000_000,
    var elapsed: Long = 10_000,
    var boot: Int? = 1,
) : TrialClock {
    override fun wallMillis() = wall

    override fun elapsedRealtimeMillis() = elapsed

    override fun bootCount() = boot

    /** Real time passes: both clocks move together. */
    fun pass(millis: Long) {
        wall += millis
        elapsed += millis
    }

    /** Device is off for [offMillis], then boots: monotonic clock restarts. */
    fun reboot(offMillis: Long) {
        wall += offMillis
        elapsed = 5_000
        boot = boot?.plus(1)
    }
}
