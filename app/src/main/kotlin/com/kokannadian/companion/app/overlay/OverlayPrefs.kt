package com.kokannadian.companion.app.overlay

import android.content.Context
import androidx.core.content.edit

/** "Show Maya on your home screen". Off by default; only ever turned on by the user. */
class OverlayPrefs(
    context: Context,
) {
    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) {
            prefs.edit { putBoolean(KEY_ENABLED, value) }
        }

    /** The user tapped "turn on" and was sent to the permission page; finished (or dropped) on the next resume. */
    var pendingGrant: Boolean
        get() = prefs.getBoolean(KEY_PENDING, false)
        set(value) {
            prefs.edit { putBoolean(KEY_PENDING, value) }
        }

    internal companion object {
        const val KEY_PENDING = "pending_grant"

        const val NAME = "overlay"
        const val KEY_ENABLED = "enabled_v1"
    }
}
