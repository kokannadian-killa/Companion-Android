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
| Speak replies | on | `VoiceController.sayReply()` is silent when off; the preview still plays. Turning it off also stops a reply being read right now |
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

## Voice hints (companion voice style, `VoiceHintStyle`)

Each companion's `CompanionProfile.voiceHint` (agreed with Persona & Chat, `core.companion.VoiceHints`) shapes how
replies sound. Chat (`ChatViewModel`) and the push-to-talk screen call
`voice.bindVoiceHint(ChatSession.active.map { it.profile.voiceHint })`, so switching companions changes the voice at
once. `VoiceHints.resolve` maps the string; null, blank or unknown = the default voice (no change).

| Hint | Who | Pitch × | Rate × | Voice choice (best-effort) |
|---|---|---|---|---|
| `female_bright` | Maya (default) | 1.12 | 1.0 | a female-marked system voice |
| `female_warm` | Juno | 0.95 | 1.0 | a female-marked system voice |
| `male_bright` | Kai | 1.0 | 1.0 | a male-marked system voice |
| `male_deep` | Rowan | 0.8 | 0.9 | a male-marked system voice |
| null / unknown | | 1.0 | 1.0 | engine default |

- **Rate and pitch multiply the user's sliders** (then clamp to 0.5–2.0). Voice settings still show and save the
  user's own values; only what the speaker gets changes (`VoiceController.effectiveSettings()`).
- **A voice the user picked always wins.** Only with "System default" does the hint pick a voice.
- **Voice choice is best-effort.** Android's `Voice` API has no gender field, so `VoiceHintStyle.pickVoice` looks for
  name markers on common engines (Google's en-US codes `sfg/tpc/tpf/iob/iog` = female, `iol/iom/tpd` = male;
  Samsung-style `f00`/`m00`; `female`/`#male`), only among installed offline voices in the device language. No
  match = the engine default with the hint's pitch/rate. Nothing is downloaded and no voice is cloned.
- **Piper:** rate applies (sherpa-onnx `speed`, via `RoutingTtsEngine`); pitch does not, since Piper voices have no
  pitch control and shifting it would need resampling on every utterance. Each Piper voice has one speaker, so the
  hint never changes which Piper voice is used.
- **Settings preview** sounds like the active companion: the Voice settings controller binds the selected companion's
  hint (`VoiceSettingsStateHolder(voiceHints = CompanionSettings.active.map { it.profile.voiceHint })`), the same
  way chat replies do, so switching companions changes the preview. The sliders still show the user's own values; a
  voice the user picked overrides the hint, and a null or unknown hint uses the default.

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
  listening when granted. Refusing shows Maya's line on `micNotices` (`MIC_PERMISSION_DENIED`, or
  `MIC_PERMISSION_BLOCKED` pointing to App info after "Don't ask again", when Android no longer shows its prompt). The finished transcript is sent with `ChatSession.send` (the same path as typing, so tools
  stay gated by the approval card). The live partial transcript shows above the input while listening.
- **Mic unavailable:** the tap shows Maya's line from `micNotices` ("… Typing works just as well!") with an OK button.
- **Spoken replies:** each new, finished assistant bubble goes to `VoiceController.sayReply`, which respects
  "Speak replies". Bubbles already on screen when the chat opens are not read. Opening the mic, sending a new
  message (typed or spoken) or switching companions (`VoiceController.bindCompanion`) stops speech and drops the rest
  of the reply. See "What is read aloud" below.
- **Stop** (`StopReadingButton`, above the input): shown only while a reply is read aloud (`VoiceController.isSpeaking`).
  A tap uses the same stop as sending or tapping Mic (`ChatVoiceBridge.stopSpeaking`): the reading stops, the rest of
  that reply is dropped, and the bubble stays. TalkBack reads "Stop reading the reply aloud" (FR: "Arrêter la lecture
  à voix haute"); the visible word is English, like Mic and Done.
- **Avatar:** LISTENING while the mic is open, TALKING while a reply is spoken, otherwise the chat's own pose.
- Settings already embeds `VoiceSettingsSection` (Persona & Chat's `SettingsScreen.VoiceSection`); unchanged here.

## What is read aloud (`SpeechText`, chunking, stopping)

On-device models (chat-native, #126) reply with markdown, roleplay actions and emoji. The bubble shows the reply as
written; `VoiceController.sayReply` reads `SpeechText.clean(reply)`, a pure function in `:voice`
(`SpeechTextTest`). Chat has no sanitizer of its own, so this is the only one. It applies to the chat screen and the
push-to-talk screen, and to both the system voice and Piper.

| Reply contains | Read as |
|---|---|
| `**bold**`, `*italic*`, `_italic_`, `~~strike~~`, `` `code` ``, code fences | The words, without the markers or fence lines |
| `## Heading`, `- item`, `1. item`, `> quote`, `---` | The words; headings and list items get a "." pause; rules are dropped |
| `[text](url)`, `![alt](url)` / bare or `<…>` URL | The text / "link" |
| Table | "cell, cell." per row; divider rows are dropped |
| `*smiles*`, `*leans in*` standing apart (line start or end, between sentences) | **Skipped** (see below) |
| `I *really* mean it` (between words) | Emphasis: "really" is read |
| Emoji and pictographs, ZWJ sequences, skin tones, flags, keycaps, variation selectors | Skipped; no gap before punctuation |
| French, accents, `'` `’`, `… : ; « » — ?` | Unchanged |

**Roleplay actions are skipped, not read.** A stage direction read aloud ("smiles. Hey you!") sounds like
narration, and the action is already visible in the bubble. Emphasis between two words is
kept, because dropping it would drop meaning. An action in the middle of a sentence ("okay *leans in* so…") can't
be told apart from emphasis, so it is read.

**Long replies** are split at sentence ends (`. ! ? …` or a line break, then a space, then a hard cut) by
`chunkForTts` and spoken in order as separate utterances. Each chunk has its own Started/Done, so TALKING and
lip-sync follow every chunk, and `isSpeaking` stays on between chunks (no avatar flicker). The system voice uses
`TextToSpeech.getMaxSpeechInputLength()`. While Piper speaks, chunks are at most `RoutingTtsEngine.PIPER_MAX_CHUNK`
(400 chars), because Piper synthesizes a whole chunk before it plays. `stop()` drops every queued chunk.

**Streaming:** only finished bubbles (`streaming = false`) are read, once each by id. The partial tokens streaming in
are never spoken. System cards (AI notice, crisis card), centred notes and hidden replies are never spoken (#66,
STORE.md §6.3 R10).

## Overlay push-to-talk (`:app` `app.overlay.voice`)

Long-press Maya on the home screen: the app's push-to-talk screen (`PushToTalkActivity`) opens. Hold its big button,
talk, let go. Maya's reply shows on that screen, and is spoken if "Speak replies" is on.

**The overlay never opens the mic.** The overlay service keeps its single `specialUse` foreground service. There is no
`microphone` foreground-service type and no `FOREGROUND_SERVICE_MICROPHONE` in any manifest (`OverlayVoiceManifestTest`).
The mic opens only inside `PushToTalkActivity`, while the user holds the button and the screen is visible. `onStop`
cancels listening and stops speech.

Actions owns the overlay service, window, touch code, bubble and pose. Voice doesn't touch their gesture or drawing
code and **sets no `OverlayHooks.voice` hook**.

**How the screen opens** (Actions' #62): after the 450 ms long-press ends
normally (no drag or cancel, no approval card pending) and while no voice hook is set, the overlay starts an activity
with `OverlayHooks.ACTION_PUSH_TO_TALK` = `"com.kokannadian.companion.action.PUSH_TO_TALK"`, package-scoped
(`setPackage`), with `FLAG_ACTIVITY_NEW_TASK`. `PushToTalkActivity` handles it with an intent-filter (action +
DEFAULT category) and `exported="false"`, so only this app can start it. If nothing handles the action, the overlay
shows its own fallback bubble (Actions' string, not ours). `PushToTalkActivity.ACTION_PUSH_TO_TALK` is just
`OverlayHooks.ACTION_PUSH_TO_TALK`, so the two can't drift; only the manifest's intent-filter repeats the literal
(checked by `OverlayVoiceManifestTest`).

Voice installs no hook, because a hook would stop the overlay's launch. The overlay's mood and bubble are left alone.
This is the simplest option: the reply is shown on the push-to-talk screen, which the user is looking at anyway.
Nothing in Voice sets `OverlayHooks.voice`, so outside the app `PushToTalkActivity` is the only place that opens the mic
(inside the app, it's the chat's **Mic** button).

**Push-to-talk screen** (`PushToTalkActivity` + `PushToTalkSession`; not exported, excluded from recents, `singleTop`
(a second long-press reuses it), its own task affinity so it doesn't bring the chat task forward):

- **Hold to talk** (big round button): finger down = listen, finger up = send, drag off the button = cancel. With
  TalkBack, a tap starts listening and a second tap sends: the tap action reads "Hold to talk" when idle and "Stop and
  send" while listening. The live partial transcript shows while listening. TalkBack announces "Thinking…", notices and
  the held-while-loading line as they appear (polite live regions), but not the partial transcript (it would talk into
  the open mic) or the reply (the voice already reads it).
- It closes itself 3 s after a reply finishes, unless Open chat is offered or the user presses again.
- **Cancel** cancels and closes the screen. Nothing unsent is sent, and a reply that arrives later isn't shown or spoken
  there (it's still in the chat).
- **Open chat** appears when a card is waiting or the free messages are used up.
- **Open App info** appears after "Don't ask again".

**Store compliance on the push-to-talk screen** (STORE.md §6.3, reusing #59's components):

- **Gate (R5/R6):** `PushToTalkGate` runs the main chat's `SafetyGate` over the same `SafetyPrefs` (under-18 lock, age
  screen, AI notice), plus first-run onboarding. If any step isn't done, the screen opens the main app (whose root shows
  those screens) and closes, with no mic, no permission prompt, no recording and no submit. `PushToTalkSession` checks it
  again on every press and before every submit.
- **System cards (R2/R3, R10/R11):** the AI notice and the crisis card come back in `PushToTalkSession.cards` and are
  drawn with the chat's `SystemCardItem` (the crisis card has tap-to-call and tap-to-text). They're never treated as Maya's
  reply and never spoken. A crisis card ends the turn with no TTS at all, and the screen doesn't auto-close while one is shown.
- **AI label (R1):** the chat's `AiLabel` sits next to the screen's title, always visible.

States (`PushToTalkState`):

```
IDLE --press--> LISTENING --release--> THINKING --transcript, gate SEND--> THINKING --reply--> REPLYING --> IDLE
LISTENING --cancel / drag off / onStop--> IDLE (no transcript)
THINKING --nothing heard (400 ms grace)--> IDLE, "I didn't catch that…"
permission missing / recognizer unavailable / PAYWALL / card pending --> IDLE with a notice
```

**Gesture only.** A press on the button is the only way to open the mic. There is no hotword, no always-listening and
no auto-restart after a reply or a permission grant.

**Permission.** The screen asks for `RECORD_AUDIO` itself (a normal foreground activity, so the system prompt works).
A press without it never listens. It asks, and granting doesn't start listening: the user holds the button again.

**Privacy.** Speech-to-text stays on the device unless the user turned on online recognition in Voice settings
(`VoiceController` picks the route). With it off and no on-device recognizer, the press shows Maya's
`MicUnavailableReason` line. Audio is never stored. The transcript becomes a normal message in the shared chat.

**Gating (no bypass).** The transcript goes through `ChatSession.submit`, the same call as typed and in-app speech, so
`SendGate` decides and counts it once. On PAYWALL nothing is sent and the screen says so. Tools still need the
approval card, and approvals are tap-only in chat. A transcript that arrives while a card is pending is dropped, never
sent. If a reply creates a card, the screen adds "Open chat to see the card." and shows Open chat.

**Speech out.** Replies are read with system TTS via `VoiceController.sayReply` (which respects "Speak replies").
A new press stops her (barge-in).

## No speech engine ("Voice isn't available", `SpeechOutput.kt`, `VoiceSetup.kt`)

Some phones can't speak: no TTS engine installed, the engine's `onInit` reports `ERROR` (or doesn't answer within 5 s),
or `setLanguage` returns `LANG_MISSING_DATA` / `LANG_NOT_SUPPORTED` for both the device language and US English.

**Detection.** `AndroidTtsEngine.open` binds `TextToSpeech` once and fills a `TtsProbe` (engine count from
`getEngines()`, init result, the better of the two language results). `SpeechOutputCheck.classify` turns it into a
`SpeechOutputUnavailable` (`NO_ENGINE`, `INIT_FAILED`, `LANGUAGE_MISSING_DATA`, `LANGUAGE_NOT_SUPPORTED`) or null when it
works. Piper doesn't rescue a missing system engine: `RoutingTtsEngine` keeps the system engine as the fallback and
the voice controller is bound through it, so no working system engine means no voice at all.

**What the user sees.** One pronoun-free line, `SpeechOutputCopy.MESSAGE`: "Voice isn't available on this phone yet.
Replies will show as text.", plus the reason and a **Set up voice** button (`SpeechUnavailableNotice`). It shows in
Settings › Voice (in place of the voice controls, also `VoiceSettingsCopy.NO_TTS`), on the debug **Play all companion
voices** row (status line, Play disabled), under chat after a reply that would have been read aloud, and on the
push-to-talk screen (which then stays open instead of closing 3 s after the reply). Text replies are unchanged.

**Nothing is spoken.** `VoiceController.say` (used by `sayReply`, `preview`, `auditionCompanions`) checks
`speechUnavailable` first and emits `speechNotices` instead of calling the synthesizer.

**Set up voice (confirm first).** The button only opens a dialog ("Set up voice?") with two choices; nothing opens until
**Open** is tapped (`VoiceSetupPrompt.confirm`), and **Not now** closes it. No-engine phones get Google Play suggested,
the rest the speech settings:

| Choice | Intents, in order |
|---|---|
| Text-to-speech settings on this phone | `com.android.settings.TTS_SETTINGS`, then `Settings.ACTION_SETTINGS` |
| Speech Services by Google on Google Play | `ACTION_VIEW market://details?id=com.google.android.tts`, then the `https://play.google.com/store/apps/details?id=…` page |

The app never installs anything: no `REQUEST_INSTALL_PACKAGES`, no `PackageInstaller`, no APK intents, no
`INSTALL_TTS_DATA` (`VoiceSetupTest.thereIsNoInstallPath` scans the sources and manifests). If neither intent opens, the
notice says "That screen couldn't be opened on this phone."

**Recovery.** Settings, chat and push-to-talk call `VoiceController.refreshSpeechOutput()` on resume.
`SystemSpeechOutput.recheck` binds the engine again and, if it works, swaps it into the `RecoverableTtsEngine` that the
synthesizer already uses (listener handed over), re-applies the user's voice settings and clears the message.

## Voice while the chat model gets ready (#126)

While the on-device chat model is checking, downloading, loading or has failed (`ChatReadiness.NOT_READY`), voice
does exactly what typed text does. **Choice: hold, not queue and not disable.** The text UI doesn't send during
loading: the message stays in the box and the "getting ready" card shows. Voice keeps listening, for two reasons:
crisis messages still go through (Send shows crisis lines), and tool commands still work (K19, below). So:

- **Same policy.** Every transcript goes through `ChatSession.submit` (`ChatSubmitPolicy`), like typed text. An
  ordinary turn gets `MODEL_NOT_READY`: not sent, not counted, nothing spoken.
- **Chat mic.** The words go into the input box (`ChatViewModel.submitSpoken`) and the card shows. Nothing is
  sent on its own once the model is ready; the user taps Send.
- **Push-to-talk.** The words go into the chat's box too (`ChatSession.heldSpoken`), and the screen shows the card's
  own lines (`GettingReadyCopy`, shared with `ModelSetupCard`): the title, the status, live download progress and
  the "Retrying" line, the held line, and Open chat. A failed load shows the card's **Try again**
  (`ChatSession.retryModelLoad`). A failed download or checksum points to Open chat, where the card asks about size
  and Wi-Fi again, just like text. The status clears once the model is ready.
- **Never spoken:** status or loading lines, `ChatReadiness.NOT_READY_REPLY` (the bubble from a send that raced an
  unload), partial streams, or a "Thinking" bubble. The bridge and the push-to-talk screen only speak finished
  companion bubbles.
- **K19 (#139, `c4b829e`).** A spoken tool command uses the same `ChatSession.submit` as typing, so
  `ChatSubmitPolicy` sees `controller.handlesWithoutModel(text)` and lets it through while the model isn't ready. Said
  during loading or downloading, on the chat mic or push-to-talk, "set a timer for 5 minutes" goes straight to the
  `start_timer` approval card and the model gets 0 calls. Nothing runs before Allow, which stays tap-only in chat:
  push-to-talk shows and speaks the card's prompt with "Open chat to see the card.", and the chat mic reads the prompt
  out. A crisis message also goes through and shows the support card, never spoken. Anything else is held as above.
  `VoiceWhileModelLoadingTest` runs `ChatSession.submit`'s steps on a real `ChatController`, and
  `VoiceK19ChatSessionTest` runs the real `ChatSession` (native build, no model) through `PushToTalkSession` and
  `ChatViewModel`'s `submitSpoken`.
- **No new strings.** Every line comes from `strings_model.xml`, the card's own copy.

| State | `GettingReady` | Shown (card and push-to-talk) | Retry | Spoken |
|---|---|---|---|---|
| Checking | `CHECKING` | `model_ready_checking` | none | nothing |
| Needs download | `NEEDS_DOWNLOAD` | `model_ready_needs_download` | Open chat (card's prompt) | nothing |
| Downloading | `DOWNLOADING` | `model_downloading` + progress bar, `model_retrying` | none | nothing |
| Loading | `LOADING` | `model_loading` | none | nothing |
| Failed download / checksum | `FAILED_DOWNLOAD` / `FAILED_CHECKSUM` | `model_failed_download` / `model_failed_checksum` | Open chat (card's prompt) | nothing |
| Failed load | `FAILED_LOAD` | `model_failed_load` | `model_try_again` | nothing |
| Unavailable | `UNAVAILABLE` | `model_ready_unavailable` | none | nothing |
| Ready | null | no status | none | the reply, as usual |

All rows also show `model_ready_title` and `model_ready_held`.

## TTS audio is never stored (EU AI Act Art. 50, option D1)

Spoken replies are played and then gone: no synthesized audio is written to the phone's storage, recorded or shared.
This is option D1 in [EU-AI-OUTPUT-MARKING-SPEC.md §4](EU-AI-OUTPUT-MARKING-SPEC.md#4-options-per-surface), the
basis for asking the lawyer whether live TTS fits the ephemeral exception (Q3 in
[§8](EU-AI-OUTPUT-MARKING-SPEC.md#8-questions-for-the-lawyer)). It is not legal advice.

- **System voice:** `AndroidTtsEngine` only calls `TextToSpeech.speak`, never `synthesizeToFile`.
- **Piper:** `PiperTtsEngine` uses `generateWithCallback` and streams each chunk of samples straight to an `AudioTrack`
  in `MODE_STREAM`. It never calls the whole-clip `generate()` or `GeneratedAudio.save()`, which writes a WAV.
- **Files :voice does write** are voice *data*, never audio: the approved Piper download (`VoiceDataDownloader`) and
  the install marker plus the CMUdict lexicon (`PiperVoiceManager`).

**Guard.** `voice/src/test/.../TtsNeverStoredTest.kt` scans app/, voice/ and core/ main code (comments stripped) and
fails on:
- `synthesizeToFile`, `MediaRecorder`, `MediaMuxer`, `AudioRecord`, `GeneratedAudio` or `AudioTrack.MODE_STATIC`
  anywhere;
- a whole-clip `generate(` or an audio file name (`.wav`, `.pcm`, `.mp3`, ...) in :voice;
- a file write in :voice outside its two voice-data files (a stale allowlist entry fails too);
- a file write in any file that plays or drives speech (`AudioTrack`, `TextToSpeech`, `OfflineTts`, `TtsEngine`,
  `VoiceController`, `SpeechSynthesizer`, `sayReply`), including `ChatVoiceBridge` and push-to-talk in :app.

It also checks that its patterns catch planted examples. `app/src/test/.../chat/TtsNeverStoredRuntimeTest.kt`
(Robolectric) speaks a reply on the real system engine, and on the real Piper engine, which fails to load on the JVM
and falls back to the system voice. It checks that `synthesizeToFile` is never called and that no file appears or
changes in the app's data, cache, files or external dirs. A future "save voice" feature would need option D4 (signed
metadata plus a watermark) and a change to this guard.

## Piper voices (`:voice`, `piper/` + `android/PiperTtsEngine`)

**Engine choice.** Voice settings show *System voice* / *Piper voice* when the catalog has voices. Piper uses
sherpa-onnx **2.0.1** (`sherpa-onnx-static-link-onnxruntime`, Apache-2.0). Its native `.so` files for
ship inside the APK, because Play doesn't allow downloading code: **arm64-v8a only** by default, plus armeabi-v7a and
x86_64 with `-PallAbis=true` (docs/BUILD-ABIS.md). `voice/build.gradle.kts` fetches the AAR from the GitHub release,
checks its pinned SHA-256 and unpacks only those ABIs. Devices without a packaged ABI keep the system voice
(`PiperTtsEngine.isSupportedDevice()`, which reads the packaged list from `BuildConfig.SHERPA_ABIS`).

**Only voice data is downloaded**: `model.onnx` + `tokens.txt` per voice, plus CMUdict once (turned into
`shared/lexicon.txt` on the phone by `CmudictLexicon`). Nothing is fetched until the user taps **Download** in the approval
dialog. The dialog shows the voice name, size, source URLs and licences. `PiperVoiceManager.requestDownload` only builds a
`DownloadRequest`. Only `DownloadRequest.approve()`, which is called from the dialog, yields the single-use
`ApprovedDownload` that `download()` accepts. Each file is pinned (immutable HF revision / git commit, size, SHA-256).
It downloads to `.part`, resumes with `Range` from any kept `.part`, and is verified before it's moved
into place. A mismatch deletes it. **Remove** asks first, then deletes only `noBackupFilesDir/piper/<voice>` (and the
shared lexicon when no voice is left).
**Free space.** Before a download, `VoiceStorageGuard` (on IO) asks StorageManager (`getUuidForPath`,
`getAllocatableBytes`) for the voice's size plus the model download's margin (`StorageCheck.marginBytes`, passed in by the app: 10% of the volume, at least
500 MB, at most 2 GB), then calls
`allocateBytes` for it, so the download never fills the phone. If StorageManager throws, it uses the folder's usable
space with the same margin. If space is short, nothing is fetched and the card shows "Download failed: Not enough free
space" with **Try again**. Speech keeps the system voice.
**Partial downloads.** A network or IO interruption (an HTTP error, a dropped connection, a timeout, a body that ends
early) and the user's **Cancel** keep what arrived: the card shows **Download failed** + **Try again** (or, after
Cancel, **Resume download**), and the next download carries on from the `.part` with `Range` (for unreliable
connections; restarting a large voice from zero each time was a regression). Bad data deletes the attempt's partial
and temp files (in `NonCancellable` cleanup): a checksum or size mismatch (`VoiceDataInvalidException`), the
free-space refusal, a full disk (ENOSPC: resuming would only fill it again) or any other non-IO error. A kept `.part`
is never taken for an installed voice: that needs every final file at its pinned size plus the `.installed` marker,
which is written last. `shared/cmudict.dict.part` is kept like a voice's `.part`; `shared/lexicon.txt.tmp` (small,
built on the phone and rebuilt from scratch every time) is always deleted after a failure or cancel. Whenever a
voice that isn't installed has files on disk, its card shows **Clear partial download (X MB)**. It asks first
(**Clear** / **Keep**) and then deletes only regular files directly in `piper/<voice>/` (no links followed, no
sub-folders). It never touches `shared/`, another voice or an installed voice, and it refuses ids that could resolve
outside `piper/`. The downloader is a copy of `:chat`'s `ModelDownloader` pattern, and `:chat`
is unchanged.

**Offered voices** (all public domain; see LICENSE-NOTES.md): `en_US-kristin-medium` (63.5 MB), `en_US-ljspeech-high`
(114.2 MB), `en_GB-cori-high` (114.2 MB), `en_US-john-medium` (63.5 MB) and `en_US-norman-medium` (63.5 MB), each
plus a 3.6 MB dictionary on first use. Voices that are non-commercial or unclear stay in `PiperVoiceCatalog.reviewed`
with their status, and `offered()` filters them out.

### Roster voices (`RosterVoices`, one Piper voice per companion)

Each companion's voice hint maps to its own public-domain Piper voice:

| Companion | Hint | Piper voice | Median pitch of the upstream sample | Licence |
|---|---|---|---|---|
| Maya | `female_bright` | `en_US-ljspeech-high` (LJ, US female) | ~190 Hz | Public domain (LJ Speech) |
| Juno | `female_warm` | `en_US-kristin-medium` (Kristin, US female) | ~157 Hz | Public domain (LibriVox) |
| Kai | `male_bright` | `en_US-john-medium` (John, US male) | ~117 Hz | Public domain (LibriVox; fine-tuned from Kristin) |
| Rowan | `male_deep` | `en_US-norman-medium` (Norman, US male) | ~107 Hz | Public domain (LibriVox) |

Pitch was measured from the rhasspy sample clips to rank the voices, not to prove an age. John and Norman are the only
male English Piper voices whose model and dataset are both clearly commercial-OK; every other male voice is
non-commercial (`ryan`, `l2arctic`) or has an unclear base checkpoint (`bryce`, `joe`, `danny`, `kusal`, `alan`,
`arctic`, `northern_english_male`). John is the lighter of the two, so it goes to Kai, but neither is distinctly young:
Ko should listen before Kai ships.

The Android system voice stays the default (`engine = SYSTEM`). The rules (`RosterVoices.applyCompanionVoice`, applied
by `VoiceController.effectiveSettings` on top of `VoiceHintStyle`):

- **System engine:** nothing changes; the hint shapes the system voice as before.
- **Piper engine, "Match my companion" on** (`VoiceSettings.piperFollowsCompanion`, the default): the active
  companion speaks with its own Piper voice when it is downloaded, else with the system voice shaped by its hint, never
  with another companion's Piper voice. A companion without a known hint uses the user's chosen Piper voice.
- **Piper engine, the user picked a voice** (tapping a voice's radio button calls `pickPiperVoice`, which turns "Match
  my companion" off): that voice speaks for every companion. The **Match my companion** row turns it back on.
- A Piper voice saved before this change counts as the user's pick (DataStore key `piper_follows_companion` missing
  and `piper_voice_id` set reads as off), so nobody's voice changes on update.

`VoiceFactory` binds `PiperVoiceManager.states` (installed ids) into the controller, so a companion switches to its
own voice as soon as its download finishes, and back to the system voice when it is removed.

**Listening to all four (debug builds only).** Settings › Voice has a **Play all companion voices** row in debug builds
(`BuildConfig.DEBUG`, injected into `VoiceSettingsStateHolder` as `debugTools`; release builds have no row). It plays
`VoiceController.PREVIEW_LINE` as Maya, Juno, Kai and Rowan in roster order (`VoiceController.auditionCompanions`).
Each one goes through the same `VoiceHintStyle` + `RosterVoices.applyCompanionVoice` path as the real app, with
"Match my companion" on: its own Piper voice if downloaded, else the system voice with its hint's pitch, rate and
gender. The override is in memory only; the saved settings are never written. Tester steps:
[qa/LISTEN-ROSTER-VOICES.md](qa/LISTEN-ROSTER-VOICES.md).

**No GPL.** sherpa-onnx < 2.0 statically linked espeak-ng (GPL-3.0) via piper-phonemize. That was removed in
k2-fsa/sherpa-onnx PR #4055 (issue #3731), so the `v2.0.1` `cmake/` has no espeak-ng or piper-phonemize. The official
sherpa Piper lexicons come from espeak-ng's `en_list` (GPL), so we build our own from CMUdict (BSD-style) instead and
never download `espeak-ng-data`. Words missing from the dictionary are skipped by sherpa, and `TextNormalizer` spells
out numbers, times, money and percentages first.

**Runtime.** `VoiceFactory` wraps the system engine in `RoutingTtsEngine`. If Piper is chosen, installed and loads, it
speaks. If it refuses or errors before the first audio, the same utterance id is re-spoken by the system voice, so
`EventedSpeechSynthesizer` still emits one Started/Done and `isSpeaking` / the avatar stay correct. Rate applies to
both engines. Pitch and the named system voice apply to the system voice only.

**Wiring.** `SettingsScreen.VoiceSection` passes `piper = PiperVoices.manager(context)` to `VoiceSettingsStateHolder`.
:voice requests no INTERNET permission itself; the app gets it from `:chat`.
