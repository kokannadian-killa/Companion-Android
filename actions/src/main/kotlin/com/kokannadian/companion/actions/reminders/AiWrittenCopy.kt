package com.kokannadian.companion.actions.reminders

import android.content.res.Resources
import com.kokannadian.companion.actions.R

/**
 * The "written by your AI companion" copy for reminders and notes the model wrote (docs/EU-AI-OUTPUT-MARKING-SPEC.md,
 * option E1; Persona's final English). [companionName] is the active companion's display name, passed as a format
 * argument; when it is blank, the `*_no_name` strings are used instead.
 */
object AiWrittenCopy {
    /** Visible label in the Reminders & Notes list: "Written by Maya (AI)". */
    fun label(
        res: Resources,
        companionName: String,
    ): String = pick(res, companionName, R.string.actions_ai_written_label, R.string.actions_ai_written_label_no_name)

    /** Screen-reader text for that label: "Written by Maya, your AI companion". */
    fun a11y(
        res: Resources,
        companionName: String,
    ): String = pick(res, companionName, R.string.actions_ai_written_a11y, R.string.actions_ai_written_a11y_no_name)

    /** The reminder notification's subText: "Maya · AI companion". */
    fun subText(
        res: Resources,
        companionName: String,
    ): String = pick(res, companionName, R.string.actions_ai_written_subtext, R.string.actions_ai_written_subtext_no_name)

    private fun pick(
        res: Resources,
        name: String,
        withName: Int,
        noName: Int,
    ): String = if (name.isBlank()) res.getString(noName) else res.getString(withName, name)
}
