# Voice: on-device options for a paid app

Short comparison of on-device speech output (TTS) and speech input (STT) for Companion, a **paid, closed-source**
Android app. Every option below works offline once its data is on the phone. Nothing here is legal advice: the
**Questions for Ko** at the bottom need a decision before we ship anything except the Android built-ins.

## Recommendation

**Default: the Android built-ins** (`TextToSpeech` + `SpeechRecognizer`). They add 0 MB to the APK, need no extra
licence, need no INTERNET permission in the `:voice` manifest, and are what `:voice` ships today
(`AndroidTtsEngine` / `AndroidRecognizerEngine` behind `VoiceController`, with `NoopSpeechSynthesizer` /
`NoopSpeechRecognizer` as the fallback when a device has neither).

Optional later upgrade, only after Ko signs off: a bundled or downloadable **Piper voice via sherpa-onnx ≥ 2.0.0**
(warm female: `en_US-kristin-medium`) for a consistent "her" voice on every phone.

## TTS (speech output)

| Option | Code licence | Voice/model licence | Size | Offline | Notes |
|---|---|---|---|---|---|
| **Android `TextToSpeech`** (system engine, e.g. Speech Services by Google) | Platform API | Engine's own terms; normal app use | **0 MB** in APK | Yes, if the voice data is installed (most phones ship it) | Quality and voice vary by device; can't guarantee "her" voice. Utterance start/done callbacks drive `AvatarState.TALKING`. |
| **Piper voice via sherpa-onnx** | sherpa-onnx: Apache-2.0 | Per voice (see below) | 63 MB (medium) to 114 MB (high) per voice, plus a ~6 MB lexicon | Yes | Must be **sherpa-onnx ≥ 2.0.0**: older builds statically link GPL-3.0 espeak-ng (k2-fsa/sherpa-onnx#3731, removed in v2.0.0). Our samples were rendered with 2.0.0 + lexicon. |
| **Kokoro-82M** (int8, via sherpa-onnx) | Apache-2.0 | Weights Apache-2.0 | ~114 MB model + 28 MB voices + lexicons (~180 MB) | Yes | Best-sounding sample, but ~1x real time on 2 desktop threads (≈ 4-5x slower than Piper medium), so likely too slow or hot on a mid-range phone. Licence question below. |

Piper voices we looked at (model cards from the piper-voices release):

| Voice | Dataset licence | Commercial use? | Sample RTF (box, 2 threads) |
|---|---|---|---|
| `en_US-kristin-medium` (warm US female) | LibriVox, public domain | Looks OK | 0.04-0.06 |
| `en_US-ljspeech-high` (US female) | LJ Speech, public domain | Looks OK | ~0.22 |
| `en_GB-cori-high` (UK female) | LibriVox, public domain | Looks OK | ~0.23 |
| `en_GB-alba-medium` | CC BY 4.0 | Yes, with attribution | n/a |
| `en_GB-southern_english_female-low` | CC BY-SA 4.0 | Share-alike: ask | n/a |
| `en_US-hfc_female-medium` | CC BY-NC-SA 4.0 | **No** (non-commercial) | n/a |
| `en_US-lessac-*` and voices fine-tuned from it (amy, alba, jenny_dioco, hfc_*) | Blizzard 2013 Lessac licence (per-licensee, research terms) | **Unclear, avoid** | n/a |

## STT (speech input)

| Option | Licence | Size | Offline | Notes |
|---|---|---|---|---|
| **Android `SpeechRecognizer`** | Platform API | **0 MB** | On-device recognizer on Android 12+ where the device has one (`createOnDeviceSpeechRecognizer`); otherwise the system recognizer with `EXTRA_PREFER_OFFLINE` | What `:voice` uses. Push-to-talk, partial results. Some devices/languages have no on-device pack. |
| **whisper.cpp** (tiny.en / base.en) | MIT (code and Whisper weights) | ~75 MB / ~142 MB (ggml) | Yes | Good accuracy, but batch (not streaming) and a heavy native build; tiny.en is the realistic mid-phone choice. |
| **Vosk** (`vosk-model-small-en-us-0.15`) | Apache-2.0 (code and model) | 40 MB | Yes | Streaming and light; WER ~9.9% (LibriSpeech clean), weaker on casual speech. Good offline fallback for short commands. |
| Moonshine tiny (via sherpa-onnx) | MIT | ~120 MB int8 on disk | Yes | Used in research to round-trip the samples; another option if we add sherpa-onnx anyway. |

## Samples for Ko

Rendered in `/workspace/companion/voice-samples/` on the build box (not committed), three PG-13 lines each
(`morning`, `encourage`, `tease`):

- `piper-en_US-kristin-medium__{morning,encourage,tease}.wav`: recommended bundled voice, warm, fastest
- `piper-en_US-ljspeech-high__*.wav`
- `piper-en_GB-cori-high__*.wav`
- `FLAGGED-kokoro-af_heart__*.wav`: best quality, licence question below

No voice cloning of real people (including the Lillith voice) is used or planned.

**Permissions.** The `:voice` module's own manifest requests only `RECORD_AUDIO`, never INTERNET
(`ManifestPermissionsTest` enforces this). The merged **app** does have INTERNET, though: `:chat` requests it for the
buyer-initiated model download (`ModelDownloader`), and manifest merging gives it to the whole app, `:voice` included.
So "no INTERNET" is a property of `:voice`'s code and manifest, not of the installed app.

**Speech-to-text is on-device only by default.** `AndroidRecognizerEngine` uses the on-device recognizer
(`createOnDeviceSpeechRecognizer`, Android 12+). The system recognizer service, which may send audio to its provider
(e.g. Google), is used only when the user turns on **Allow online speech recognition** in Voice settings (default
off, persisted as `allow_online_recognition`). That covers both phones with no on-device recognizer and the
language-pack retry. With the setting off and no on-device recognizer, `micState` is `UNAVAILABLE`,
`micUnavailableReason` is `ONLINE_RECOGNITION_OFF`, and a mic tap emits Maya's line on `micNotices` ("…Typing works
just as well!"). `NO_RECOGNIZER` means the phone has no recognizer at all. Our code never receives or sends raw audio.

## Questions for Ko

1. **Kokoro training data.** Weights are Apache-2.0, but its card says the data includes "synthetic audio generated
   by closed TTS models from large providers", plus some CC BY audio. Are you OK shipping a voice trained partly on
   another vendor's TTS output in a paid app? Until you say yes it stays flagged and unused.
2. **Bundled voice at all?** A Piper voice adds 63-114 MB. A download needs INTERNET, which `:voice` does not request
   itself; the app already has it via `:chat`. Built-ins are 0 MB but sound different on every phone.
3. **System recognizer fallback.** Decided by the lead: on-device only by default; the system (possibly cloud)
   recognizer only after the user opts in to "Allow online speech recognition", which shows a disclosure. The
   privacy policy wording should match (PRIVACY.md §1 / §A.3, DATA_SAFETY.md audio row).
4. **sherpa-onnx version pin.** If we bundle Piper or Kokoro, we pin sherpa-onnx ≥ 2.0.0 (no GPL espeak-ng) and
   list it in LICENSE-NOTES.md. Any objection?

## Sources

- Piper model cards (`MODEL_CARD` per voice, rhasspy/piper-voices) and the Lessac Blizzard 2013 licence page
- Kokoro-82M `README.md` / `VOICES.md` (hexgrad/Kokoro-82M on Hugging Face)
- sherpa-onnx: https://github.com/k2-fsa/sherpa-onnx/issues/3731 and release v2.0.0
- Vosk model list: https://alphacephei.com/vosk/models
- Android: `android.speech.SpeechRecognizer` (`createOnDeviceSpeechRecognizer`, API 31) and
  `android.speech.tts.TextToSpeech` reference docs

## Voice settings (`:voice`, `com.kokannadian.companion.voice.settings`)

`VoiceSettingsSection(state)` is a Compose section any settings screen can host. `VoiceSettingsStateHolder` sits
behind it, and `VoiceSettingsRepository` persists the values in DataStore Preferences (`voice_settings`).

| Setting | Default | Notes |
|---|---|---|
| Speak replies | on | `VoiceController.sayReply()` is silent when off; the preview still plays |
| Voice | System default (`null`) | Installed, offline-capable `TextToSpeech` voices, current language first. A saved voice that has been uninstalled falls back to the default |
| Speed / pitch | 1.0 | 0.5–2.0, clamped on read and write; saved when the slider is released |
| Allow online speech recognition | **off** | Only matters on phones without an on-device recognizer. When on, shows: "Audio may be sent to your phone's speech provider (e.g. Google) to turn it into text." When off there, the mic is unavailable and the section says typing still works |
| Mic permission | — | Explains why the mic is used and offers an "Allow microphone" button. If the user chose "don't ask again", it links to App settings instead (detected from `micPermissionRequested` + `shouldShowRequestPermissionRationale`) |

Wiring (owner of the settings screen):
```kotlin
val repo = context.voiceSettingsRepository()
val voice = VoiceFactory.create(context, scope)
val settings = VoiceSettingsStateHolder(repo, voice, scope, hasMicPermission = { VoiceFactory.hasMicPermission(context) })
VoiceSettingsSection(settings)
```
The holder calls `voice.bindSettings(repo.settings)`, so changes apply to the live speaker at once. Without the
settings screen, call `voice.bindSettings(context.voiceSettingsRepository().settings)` yourself.

## Floating overlay API (`OverlayVoice`)

The floating Maya overlay belongs to Android Actions, and `:voice` does not build its service.
`VoiceController` implements `OverlayVoice`, so the overlay can share the app's controller:

| Member | Use |
|---|---|
| `startPushToTalk()` | On long-press start. Stops any speech (barge-in) and opens the mic. Ignored if already listening; if the mic is unavailable it emits on `micNotices` instead |
| `stopPushToTalk()` | On long-press end. Ends capture; the final text arrives on `transcripts` |
| `cancelPushToTalk()` | Finger slid off: drop the session, no transcript |
| `avatarVoiceState: StateFlow<AvatarVoiceState>` | `IDLE` / `LISTENING` (mic open) / `TALKING` (reply being spoken). Listening wins over talking |
| `micState` | `NEEDS_PERMISSION`: a service can't show the permission prompt, so open the app's Voice settings instead. `UNAVAILABLE`: dim the mic affordance and show the reason |
| `micUnavailableReason` | `ONLINE_RECOGNITION_OFF` (no on-device recognizer; the user can allow online recognition in Voice settings) or `NO_RECOGNIZER`; null when the mic works. `.userMessage` is Maya's line. `VoiceController.micUnavailableMessage` has the same text as a `StateFlow<String?>` |
| `micNotices` | Emits Maya's explanation ("…Typing works just as well!") each time a press can't listen |
| `transcripts` | One finished, non-blank transcript per press |

Call it from the main thread. Speaking replies still goes through `VoiceController.sayReply()`.

## Chat screen hookup (`:app`, `ChatVoiceBridge`)

`ChatViewModel` builds a `VoiceController` (`VoiceFactory.create`) bound to the saved voice settings, and a
`ChatVoiceBridge` that wires it to the shared `ChatSession`:

- **Mic button** (next to Send): tap to talk, tap "Done" to finish. Needs-permission asks for `RECORD_AUDIO` and starts
  listening when granted. The finished transcript is sent with `ChatSession.send` (the same path as typing, so tools
  stay gated by the approval card). The live partial transcript shows above the input while listening.
- **Mic unavailable:** the tap shows Maya's line from `micNotices` ("… Typing works just as well!") with an OK button.
- **Spoken replies:** each new, finished assistant bubble goes to `VoiceController.sayReply`, which respects
  "Speak replies". Bubbles already on screen when the chat opens are not read. Opening the mic stops speech.
- **Avatar:** LISTENING while the mic is open, TALKING while a reply is spoken, otherwise the chat's own pose.
- Settings already embeds `VoiceSettingsSection` (Persona & Chat's `SettingsScreen.VoiceSection`); unchanged here.

## Overlay push-to-talk (spec; `:app` `OverlayVoiceSession`, `:voice` `PushToTalkService`)

Long-press Maya on the home screen, talk, let go. She answers in a small bubble, and aloud if "Speak replies" is on.
Actions owns the overlay service, window and touch code. Voice provides one adapter, `OverlayVoiceSession`, which
their touch handler calls. It does not touch their gesture code or drawing.

**Hook for Actions** (main thread):

| Overlay event | Call |
|---|---|
| Long-press recognised on Maya (window visible) | `session.onLongPressStart()` |
| Finger lifted after that long-press | `session.onLongPressEnd()` |
| `ACTION_CANCEL`, drag started, or finger slid off | `session.onLongPressCancel()` |
| Window hidden / removed, screen off, service stopping | `session.onOverlayHidden()`, then `session.close()` on destroy |
| Render | `session.avatarOverride` (LISTENING / TALKING or null = your own pose) and `session.bubble` (text + what a tap on it opens) |

**States** (`OverlayVoiceState`):

```
IDLE --long-press--> STARTING (LISTENING pose; FGS starting) --FGS up--> LISTENING (mic open)
STARTING --release/cancel--> IDLE (FGS stopped, mic never opened)
LISTENING --release--> THINKING (mic closed, FGS stopped) --transcript--> gate --SEND--> THINKING --reply--> REPLYING --> IDLE
LISTENING --cancel--> IDLE (no transcript)
THINKING --no transcript--> IDLE ("I didn't catch that")
gate PAYWALL / card pending / mic missing / recognizer unavailable / FGS refused --> IDLE with a NOTICE bubble
```

**Microphone foreground service.** `PushToTalkService` (`:voice`, `exported=false`, `foregroundServiceType="microphone"`,
`FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MICROPHONE`) runs only from the long-press until the mic closes (release,
cancel, overlay hidden, an error, or the "Stop" action on its notification). The notification reads "Maya is listening"
and has a Stop action. The mic opens only after the service reports it is in the foreground. If Android refuses the
start (`ForegroundServiceStartNotAllowedException`, or `SecurityException` for the while-in-use mic on Android 14+),
nothing listens and the bubble says "Open the app to talk to me", and tapping it opens the chat. It is stopped as soon
as `micState` leaves LISTENING, before the reply is generated or spoken.

**Gesture only.** `onLongPressStart` is the only way to open the mic from the overlay. It does nothing unless the
overlay reports itself visible. There is no hotword, no always-listening and no auto-restart after a reply or a grant.

**Permission missing.** A service can't show the RECORD_AUDIO prompt, so the press neither starts the service nor
opens the mic. It opens `MicPermissionActivity` (`:app`, not exported), a small screen with "Allow microphone" and
"Not now". Granting does not start listening; the user long-presses again.

**Privacy.** Speech-to-text stays on-device unless the user turned on "Allow online speech recognition" (the existing
setting; `VoiceController` picks the route). With online off and no on-device recognizer, the press shows Maya's
`MicUnavailableReason` line and taps open Voice settings. Audio is never stored. The transcript becomes a normal chat
message in the shared conversation.

**Gating (no bypass).** The transcript goes through `ChatSession.submit`, the same call typed and in-app spoken
messages use, so `SendGate` decides and counts it once. On PAYWALL nothing is sent and the bubble says to open the app.
Tools still return an approval card, which is tap-only from the overlay (lead decision 2). The overlay never answers a
card by voice: while a card is pending, a press doesn't listen, and the bubble says "Tap me to see the card". If a
reply creates a card, the bubble says the same, and tapping opens the chat where Allow / Not now is shown.

**Speech out.** The reply bubble is read with system TTS through `VoiceController.sayReply`, which respects "Speak
replies". A new long-press stops it (barge-in).
