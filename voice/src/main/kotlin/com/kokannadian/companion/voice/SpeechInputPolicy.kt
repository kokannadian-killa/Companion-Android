package com.kokannadian.companion.voice

/**
 * Which speech recognizers the device offers. [onDevice] is Android's on-device recognizer (API 31+), which keeps
 * audio on the phone. [online] is the default system recognition service, which may send audio to its provider
 * (often Google) under that provider's terms.
 */
data class RecognizerAvailability(
    val onDevice: Boolean,
    val online: Boolean,
) {
    companion object {
        val ON_DEVICE_ONLY = RecognizerAvailability(onDevice = true, online = false)
        val NONE = RecognizerAvailability(onDevice = false, online = false)
    }
}

/** The recognizer a listening session will use. */
enum class SpeechInputRoute {
    ON_DEVICE,

    /** The system recognizer service. Only used after the user turns on "Allow online speech recognition". */
    ONLINE,
}

/** Why the mic is [MicState.UNAVAILABLE]. [userMessage] is what Maya says about it. */
enum class MicUnavailableReason(
    val userMessage: String,
) {
    /**
     * The device has no microphone (PackageManager.FEATURE_MICROPHONE is missing), so voice input can't work at all:
     * no permission is asked and the mic affordances are hidden. Pronoun-free on purpose (K26).
     */
    NO_MICROPHONE("This device has no microphone, so voice input isn't available here. Typing works just as well."),

    /** No on-device recognizer, and online recognition is off (the default). */
    ONLINE_RECOGNITION_OFF(
        "I can only listen with an on-device speech recognizer, and this phone doesn't have one. " +
            "Typing works just as well! Or you can allow online speech recognition in Voice settings.",
    ),

    /** No recognizer of any kind, so the setting wouldn't help. */
    NO_RECOGNIZER("This phone doesn't have a speech recognizer I can use, so I can't hear you. Typing works just as well!"),
}

/**
 * On-device first, always. The online recognizer is used only when [allowOnline] is true (the user opted in) and
 * there is no on-device recognizer. Returns null when nothing may be used.
 */
fun chooseSpeechInputRoute(
    availability: RecognizerAvailability,
    allowOnline: Boolean,
): SpeechInputRoute? =
    when {
        availability.onDevice -> SpeechInputRoute.ON_DEVICE
        allowOnline && availability.online -> SpeechInputRoute.ONLINE
        else -> null
    }

/** null when listening is possible. */
fun micUnavailableReason(
    availability: RecognizerAvailability,
    allowOnline: Boolean,
): MicUnavailableReason? =
    when {
        chooseSpeechInputRoute(availability, allowOnline) != null -> null
        availability.online -> MicUnavailableReason.ONLINE_RECOGNITION_OFF
        else -> MicUnavailableReason.NO_RECOGNIZER
    }
