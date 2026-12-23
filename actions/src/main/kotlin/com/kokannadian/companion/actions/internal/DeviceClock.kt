package com.kokannadian.companion.actions.internal

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** System clock that follows the device's *current* time zone (Clock.systemDefaultZone() freezes it). */
internal object DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = system(zone)
    override fun instant(): Instant = Instant.now()
    override fun millis(): Long = System.currentTimeMillis()
}
