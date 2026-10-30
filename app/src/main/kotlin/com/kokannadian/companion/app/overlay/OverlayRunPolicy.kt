package com.kokannadian.companion.app.overlay

/** Everything that decides whether Maya is drawn and how fast she animates. */
data class OverlayConditions(
    val screenOn: Boolean = true,
    /** Keyguard showing (cleared by ACTION_USER_PRESENT). */
    val locked: Boolean = false,
    /** The app's chat (MainActivity / ChatActivity) is started: she's already on screen in there. */
    val chatInForeground: Boolean = false,
    /** "Hide" from the notification or the double-tap menu. */
    val hiddenByUser: Boolean = false,
    /** Battery Saver on. */
    val powerSave: Boolean = false,
)

data class OverlayRunState(
    /** Window shown and the ticker running. When false nothing animates or redraws (no CPU while hidden). */
    val visible: Boolean,
    val fpsCap: Int,
    val walking: Boolean,
)

/** Pause rules: hidden on screen off, lock, chat in front or Hide; Battery Saver = 6 fps and no walking. */
object OverlayRunPolicy {
    const val FPS_CAP = 12
    const val POWER_SAVE_FPS_CAP = 6

    fun runState(c: OverlayConditions): OverlayRunState =
        OverlayRunState(
            visible = c.screenOn && !c.locked && !c.chatInForeground && !c.hiddenByUser,
            fpsCap = if (c.powerSave) POWER_SAVE_FPS_CAP else FPS_CAP,
            walking = !c.powerSave,
        )

    /** Ticker period for a clip drawn at [clipFps] under [fpsCap]. */
    fun frameIntervalMs(
        clipFps: Int,
        fpsCap: Int,
    ): Long = 1000L / minOf(clipFps, fpsCap).coerceAtLeast(1)
}
