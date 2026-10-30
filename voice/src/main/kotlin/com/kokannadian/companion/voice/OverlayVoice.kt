package com.kokannadian.companion.voice

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** What the floating Maya overlay renders for voice. Talking wins over idle; listening wins over talking. */
enum class AvatarVoiceState { IDLE, LISTENING, TALKING }

/**
 * Small voice API for the floating Maya overlay (built by Android Actions; :voice does not own the service).
 * [VoiceController] implements it, so the overlay service can hold the same controller the app uses.
 *
 * Push-to-talk:
 * ```
 * onLongPressStart -> voice.startPushToTalk()
 * onLongPressEnd   -> voice.stopPushToTalk()   // final transcript arrives on [transcripts]
 * ```
 * - [startPushToTalk] stops any speech first (barge-in), then opens the mic. It does nothing if the mic is already
 *   open or the device has no recognizer ([micState] UNAVAILABLE).
 * - Without RECORD_AUDIO it sets [micState] to NEEDS_PERMISSION and does not listen. A service can't show the
 *   permission prompt, so the overlay should open the app (Voice settings has the request button).
 * - [stopPushToTalk] ends capture and keeps what was said. It does nothing unless listening.
 * - [cancelPushToTalk] drops the session with no transcript (e.g. the finger slid off the bubble).
 *
 * - If the mic is [MicState.UNAVAILABLE] (no on-device recognizer and online recognition off, or no recognizer),
 *   [startPushToTalk] does not listen and emits Maya's explanation on [micNotices]; [micUnavailableReason] says why.
 *
 * Render [avatarVoiceState]: LISTENING while the mic is open, TALKING while a reply is spoken, else IDLE.
 * Call from the main thread.
 */
interface OverlayVoice {
    val avatarVoiceState: StateFlow<AvatarVoiceState>

    val micState: StateFlow<MicState>

    /** One finished, non-blank transcript per push-to-talk press. */
    val transcripts: SharedFlow<String>

    /** Why the mic is unavailable, or null when it can listen. */
    val micUnavailableReason: StateFlow<MicUnavailableReason?>

    /** A user-facing line (e.g. "Typing works just as well!") each time a press can't listen. */
    val micNotices: SharedFlow<String>

    fun startPushToTalk()

    fun stopPushToTalk()

    fun cancelPushToTalk()
}
