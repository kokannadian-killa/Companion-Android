package com.kokannadian.companion.app.onboarding

import android.content.Context
import androidx.core.content.edit

/** Remembers whether first-run onboarding has been finished or skipped. */
class OnboardingPrefs(
    context: Context,
) {
    private val prefs = context.getSharedPreferences("onboarding", Context.MODE_PRIVATE)
    var done: Boolean
        get() = prefs.getBoolean(KEY_DONE, false)
        set(value) {
            prefs.edit { putBoolean(KEY_DONE, value) }
        }

    private companion object {
        const val KEY_DONE = "done_v1"
    }
}
