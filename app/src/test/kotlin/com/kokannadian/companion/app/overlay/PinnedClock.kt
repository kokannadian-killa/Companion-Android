package com.kokannadian.companion.app.overlay

import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Pins [AvatarClock] to [hour]:[minute] on a fixed day (UTC) so overlay/avatar tests don't depend on when they run. */
internal fun pinAvatarClock(
    hour: Int,
    minute: Int = 0,
) = AvatarClock.pin(
    Clock.fixed(LocalDateTime.of(2026, 10, 29, hour, minute).toInstant(ZoneOffset.UTC), ZoneOffset.UTC),
)

/** Back to the real clock (call in @After). */
internal fun unpinAvatarClock() = AvatarClock.pin(null)
