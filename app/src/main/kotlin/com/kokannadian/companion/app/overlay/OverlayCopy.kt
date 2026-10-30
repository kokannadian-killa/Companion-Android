package com.kokannadian.companion.app.overlay

/**
 * Toggle copy (onboarding page + Permissions screen). `{companion}` = the companion's chosen name, `{app}` =
 * @string/app_name. No she/her: [CompanionRoster][com.kokannadian.companion.core.companion.CompanionRoster] has no
 * pronouns, so the copy names the companion instead (Juno, Kai and Rowan use it too).
 */
object OverlayCopy {
    const val COMPANION_TOKEN = "{companion}"
    const val TOGGLE_LABEL = "Show {companion} on your home screen"
    const val PAGE_TITLE = "Want me on your home screen?"
    const val PAGE_BODY =
        "I can walk along the bottom of your screen while you use your phone. Tap me to chat, double-tap for options, " +
            "drag me anywhere, or drop me on the × to stop. It's off unless you turn it on."

    /** The listening promise (Lead's wording): the overlay never records; a long-press opens the app's voice chat. */
    const val EXPLAIN_LISTENING = "{companion} never listens from the home screen. Long-press {companion} to open voice chat in the app."
    const val EXPLAIN =
        "Android calls this \"Display over other apps\". On the next screen, find {app}, turn it on, then come back. " +
            EXPLAIN_LISTENING
    const val STATE_ON = "On: {companion} is on your home screen (pauses while this app is open)"
    const val STATE_OFF = "Off"
    const val STATE_WAITING = "Waiting for \"Display over other apps\""
    const val NOTE_REBOOT = "After a restart {companion} stays off the home screen until you open {app} again."

    fun fill(
        text: String,
        appName: String,
        companionName: String,
    ): String = text.replace("{app}", appName).replace(COMPANION_TOKEN, companionName)
}
