package com.kokannadian.companion.actions.reminders

import android.content.Context
import androidx.core.content.edit

/**
 * The active companion's display name, persisted where :actions can read it without the app's settings
 * (EU-AI-OUTPUT-MARKING-SPEC E1). A reminder usually fires in a fresh process where no ChatSession exists, so the
 * notification reads the name from here. The app writes it from the saved selection (CompanionSettings.companionName),
 * never from a default. Nothing saved yet means "": the label falls back to "AI companion" and never names the roster
 * default. Stored in the app's private SharedPreferences, on the device only.
 */
object CompanionNameMirror {
    internal const val PREFS = "ai_written_label"
    internal const val KEY_NAME = "active_companion_name"

    /** The saved active companion name, or "" if none was saved. */
    fun read(context: Context): String =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_NAME, null)
            .orEmpty()

    /** Saves [name] as the active companion's name (a blank name clears it). */
    fun write(
        context: Context,
        name: String,
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (name.isBlank()) prefs.edit { remove(KEY_NAME) } else prefs.edit { putString(KEY_NAME, name) }
    }
}
