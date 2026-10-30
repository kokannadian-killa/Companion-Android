package com.kokannadian.companion.voice

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * UNUSED and NOT declared in any manifest since the design change "the overlay never opens the mic" (only the
 * overlay's specialUse FGS remains). Candidate to delete, waiting for Ko's yes.
 *
 * Keeps the app allowed to use the microphone while push-to-talk runs outside an activity (the home-screen overlay).
 * On Android that's [com.kokannadian.companion.voice.android.PushToTalkService], a `microphone` foreground service.
 *
 * Call [start] right before opening the mic and [stop] as soon as it closes. Open the mic only if [start] returned true.
 */
interface MicForeground {
    /** Starts the foreground service; true once it is in the foreground, false if Android refused it (don't listen). */
    suspend fun start(): Boolean

    /** Stops it. Safe to call when it isn't running. */
    fun stop()

    /** Emits when the user taps "Stop" on the listening notification. */
    val stopRequests: Flow<Unit> get() = emptyFlow()
}
