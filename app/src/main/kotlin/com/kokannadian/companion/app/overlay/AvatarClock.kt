package com.kokannadian.companion.app.overlay

import androidx.annotation.VisibleForTesting
import java.time.Clock
import java.time.LocalTime

/**
 * The wall clock behind Maya's night-time sleepy state (23:00-06:00, `isNightHour`) on the home-screen overlay and
 * in the chat. The real clock in the phone's current zone by default (read on every call, so a zone change applies
 * at once); tests pin it so they don't depend on when they run.
 */
object AvatarClock {
    @Volatile private var pinned: Clock? = null

    /** Hour of day 0-23 in the pinned clock, else the system clock's default zone. */
    fun hourOfDay(): Int = LocalTime.now(pinned ?: Clock.systemDefaultZone()).hour

    /** Tests: pin the clock (null = back to the real one). */
    @VisibleForTesting
    fun pin(clock: Clock?) {
        pinned = clock
    }
}
