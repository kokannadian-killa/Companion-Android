package com.kokannadian.companion.core.avatar

/**
 * High-level avatar mood/animation the chat layer can request. SFW only (see docs/CONTENT_POLICY.md).
 * CELEBRATE plays when something good just happened, such as a reminder being set.
 */
enum class AvatarState { IDLE, LISTENING, THINKING, TALKING, HAPPY, CONFUSED, CELEBRATE }
