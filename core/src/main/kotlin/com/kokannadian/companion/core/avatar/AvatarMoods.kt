package com.kokannadian.companion.core.avatar

/** No input for this long and she gets sleepy. */
const val SLEEPY_AFTER_MS: Long = 2 * 60 * 1000L

/** How long to show WAVE on app open before going back to idle (two loops of the 12-frame, 10 fps strip). */
const val WAVE_GREETING_MS: Long = 2_400L

/** Night hours (local time) when resting means sleepy: 23:00 up to, not including, 06:00. */
fun isNightHour(hourOfDay: Int): Boolean = hourOfDay >= 23 || hourOfDay < 6

/**
 * The state to rest in when nothing else is happening (no turn running, no CELEBRATE/CONCERNED/WAVE reaction).
 *
 * - [approvalPending] (the [com.kokannadian.companion.core.tools.ToolRegistry.pendingRequests] list is not empty):
 *   ASKING, she holds up the card until it is approved, denied ("Not now") or expires. Wins over sleepy.
 * - Sleepy ([SLEEPY_AFTER_MS] without input, or 23:00-06:00): SLEEPY_OVERLAY when the home-screen overlay is
 *   showing her ([overlayVisible]), SLEEPY otherwise
 *   (the app passes `OverlayHooks.isOverlayVisible()`; the overlay itself passes true).
 * - Otherwise IDLE.
 */
fun restingState(
    msSinceLastInput: Long,
    hourOfDay: Int,
    overlayVisible: Boolean = false,
    approvalPending: Boolean = false,
): AvatarState =
    when {
        approvalPending -> AvatarState.ASKING
        msSinceLastInput >= SLEEPY_AFTER_MS || isNightHour(hourOfDay) ->
            if (overlayVisible) AvatarState.SLEEPY_OVERLAY else AvatarState.SLEEPY
        else -> AvatarState.IDLE
    }
