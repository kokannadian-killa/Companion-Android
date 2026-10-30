package com.kokannadian.companion.core.avatar

/**
 * High-level avatar mood/animation the chat layer can request. SFW only (see docs/CONTENT_POLICY.md).
 * CELEBRATE plays when something good just happened, such as a reminder being set.
 * CONCERNED is a gentle "oops" when a tool fails or a permission is denied.
 * SLEEPY is the resting idle after a while with no input, or at night (see [restingState]).
 * WAVE is the greeting on app open; it loops until the caller moves on (see [WAVE_GREETING_MS]).
 * WALK_LEFT, WALK_RIGHT, STAND and SIT are full-body poses for the floating home-screen overlay:
 * walking in place facing left or right (the overlay moves the window), standing idle, and sitting
 * on the bottom edge of the screen. HELD is the dangling loop while the user drags her on the overlay.
 * ASKING is the overlay pose while an approval card is pending (she holds up a small card, hopeful).
 * SLEEPY_OVERLAY is the overlay's resting doze, sitting on the same edge as SIT; it is the overlay
 * counterpart of SLEEPY. They use smaller 192x256 frames.
 */
enum class AvatarState {
    IDLE,
    LISTENING,
    THINKING,
    TALKING,
    HAPPY,
    CONFUSED,
    CELEBRATE,
    CONCERNED,
    SLEEPY,
    WAVE,
    WALK_LEFT,
    WALK_RIGHT,
    SIT,
    STAND,
    HELD,
    ASKING,
    SLEEPY_OVERLAY,
}
