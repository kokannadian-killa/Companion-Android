package com.kokannadian.companion.core.avatar

/**
 * High-level avatar mood/animation the chat layer can request. SFW only (see docs/CONTENT_POLICY.md).
 * CELEBRATE plays when something good just happened, such as a reminder being set.
 * CONCERNED is a gentle "oops" when a tool fails or a permission is denied.
 * SLEEPY is the resting idle after a while with no input, or at night (see [restingState]).
 * WAVE is the greeting on app open; it loops until the caller moves on (see [WAVE_GREETING_MS]).
 */
enum class AvatarState { IDLE, LISTENING, THINKING, TALKING, HAPPY, CONFUSED, CELEBRATE, CONCERNED, SLEEPY, WAVE }
