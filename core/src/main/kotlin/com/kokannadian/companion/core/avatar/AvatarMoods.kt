package com.kokannadian.companion.core.avatar

/** No input for this long and she gets sleepy. */
const val SLEEPY_AFTER_MS: Long = 2 * 60 * 1000L

/** How long to show WAVE on app open before going back to idle (two loops of the 12-frame, 10 fps strip). */
const val WAVE_GREETING_MS: Long = 2_400L

/** Night hours (local time) when resting means sleepy: 23:00 up to, not including, 06:00. */
fun isNightHour(hourOfDay: Int): Boolean = hourOfDay >= 23 || hourOfDay < 6

/**
 * The state to rest in when nothing else is happening.
 * SLEEPY after [SLEEPY_AFTER_MS] without input or at night; IDLE otherwise.
 */
fun restingState(
    msSinceLastInput: Long,
    hourOfDay: Int,
): AvatarState = if (msSinceLastInput >= SLEEPY_AFTER_MS || isNightHour(hourOfDay)) AvatarState.SLEEPY else AvatarState.IDLE
