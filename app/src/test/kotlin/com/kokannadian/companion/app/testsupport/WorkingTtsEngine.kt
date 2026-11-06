package com.kokannadian.companion.app.testsupport

import com.kokannadian.companion.voice.TtsEngine

/** A speech engine that binds fine (what a re-check finds once the user has set one up). Speaks nowhere. */
object WorkingTtsEngine : TtsEngine {
    override fun speak(
        text: String,
        utteranceId: String,
    ) = true

    override fun stop() = Unit

    override fun shutdown() = Unit

    override fun setListener(listener: TtsEngine.Listener) = Unit
}
