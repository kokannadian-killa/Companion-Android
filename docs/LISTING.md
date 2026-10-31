# LISTING.md: Play store listing, IARC answers, privacy-policy hosting

Status: **draft for Ko's review**. Nothing here has been entered in Play Console, and nothing has been created or published.
Branch `feature/play-listing`, written against `origin/main` @ `5ded447`.

Conventions (same as STORE.md / PRIVACY.md):
- Every limit, rule and policy quote has a source URL. All sources were read on 2026-10-29.
- **[UNVERIFIED]** marks anything I couldn't confirm from a primary source or from the code.
- **[PLANNED v1 – not in current build]** marks a feature that `docs/PLAN.md` plans for v1 but that a user can't reach in the app on `main` today.
- Placeholders: `{{app_name}}` (the name isn't chosen yet; STORE.md §2.2), `{{contact_email}}`, `{{privacy_url}}`.
- **Positioning:** the draft positioning line, value props and taglines are in [POSITIONING.md](POSITIONING.md) (DRAFT for Ko, not approved). The copy here may only use its **(a) true today** claims (§1.0).
- **In-app copy:** [IN-APP-COPY-AUDIT.md](IN-APP-COPY-AUDIT.md) applies the same true-today test to the strings inside the app (`main` @ `a6ea916`). Screenshot frames show in-app copy, so a **False** or **Chat-native** string there must not appear in a store image either.

---

## 1. Store listing

### 1.0 Release gate (read first)

Play's metadata policy forbids misleading metadata ([answer/9898842](https://support.google.com/googleplay/android-developer/answer/9898842)). Play's preview-assets help also says the short description should "Reflect the latest state of your app" ([answer/9866151](https://support.google.com/googleplay/android-developer/answer/9866151)). **Since 2026-10-30 the copy below describes only what the build on `main` @ `3ed82d6` does**; planned v1 features are parked in §1.4a. **Updated at `a760f76` (model-download compliance):** the copy describes the **release build**, the one uploaded to Play. Every release task builds the on-device model (`chat/build.gradle.kts:10-14`, `:22-23`, `:38`), and `-Pcompanion.chat.native=false` on a release task fails the build (`:30-37`). So the uploaded build is always the **on-device model build** (docs/TEST_APK.md, "Which chat build do you have?"): replies come from Qwen2.5 1.5B through llama.cpp on the phone, after a one-time download the user starts (§1.4 claim table). The sideloaded test APK from `tools/release-apk.sh` (no `--native`) is the **placeholder build** (`EchoLlmBackend`, "You said: …"); never upload it or describe it here. Two lines came back from §1.4a for this: "Replies are AI-generated…" and the model download. The rest of §1.4a stays out.

**Before you publish, re-check every claim in the §1.4 table against the build you upload. Add a §1.4a item back only when it works in that build.**

### 1.1 Feature status (what the copy claims vs what `main` does)

| Claim in the copy | PLAN.md milestone | Status on `main` @ 5ded447 |
|---|---|---|
| Chat with an AI that runs on the device | M2 (llama.cpp, Qwen2.5-1.5B) | **Built in the release (on-device model) build since #126 (`f599e3f`); re-checked at `a760f76`.** `ChatSession.kt:138` reads `CHAT_NATIVE` (on for every release task, §1.0); once the model is loaded the backend is `LocalLlmBackend` (`ChatSession.kt:175-178`), which calls llama.cpp through JNI (`chat/.../llm/LocalLlmBackend.kt`, `LlamaNative.kt`, `chat/src/main/cpp/llama_bridge.cpp`, "No network I/O anywhere", `:6`). Echo is only the fallback when native is off (`ChatSession.kt:144`), i.e. debug/placeholder builds. Until the model is loaded, ordinary messages are held and the chat shows a "getting ready" card (`ChatReadiness.kt:21-22`, `ChatSubmitPolicy.kt:16-21`). **[UNVERIFIED on a device for an uploaded AAB]**: TEST_APK steps 10b–10g. |
| One-time model download (~1.1 GB), then offline | M2 | **Built in the release build (#126); re-checked at `a760f76`; line refs re-checked at `925b3ff`.** Only after the user taps **Download** on the chat card (`ChatViewModel.kt:178-181`; `ModelSetup.kt:24`, `:54-59`, `:92-101`). URL, size and SHA-256 in `ModelCatalog.kt:27-30`. Wi-Fi is recommended, not required (`ModelSetupCard.kt:88-98`, `strings_model.xml:16-17`). After that, replies need no network (inference path above). |
| Reminders, alarms, timers, calendar events, notes, open apps | M1 | **Built (re-checked at `dd752be`).** The `:actions` tools (set_reminder, set_alarm, start_timer, add_calendar_event, create_note, open_app, plus list_reminders, cancel_reminder, list_notes) are reachable from the chat: typed requests go through `IntentParser` in `ChatController` before the chat backend. Free-form requests the parser doesn't recognise still need M2 tool calling. Notes can't be deleted yet (PRIVACY.md Part C item 5). |
| "Asks first when something needs your confirmation" | M1 (confirmation dialog for `requiresConfirmation`) | **Built (re-checked at `dd752be`).** `requiresConfirmation` defaults to true (`core/.../tools/CompanionTool.kt`); only `list_reminders` and `list_notes` set it to false. The chat shows an **Allow** / **Not now** card (`ChatScreen`, `ChatController`). |
| Calendar events open in the calendar app for the user to save | M1 | **Built** in `AddCalendarEventTool` (an `ACTION_INSERT` intent; no calendar permission), reachable from typed chat requests through `IntentParser` after **Allow** (see above). |
| Animated character that reacts (wave, think, celebrate…) | M0/M3 | **Built.** There are sprite sheets in `avatar/src/main/assets/sprites/` and `AvatarState` (IDLE, LISTENING, THINKING, TALKING, HAPPY, CELEBRATE, WAVE…). Lip-sync is M3. |
| Remembers the conversation when you come back | M2 ("memory survives restart") | **[PLANNED v1 – not in current build]**. Chat is in memory only. |
| Delete chat history at any time | (PRIVACY.md §5) | **[PLANNED v1 – not in current build]**. No control exists yet. |
| Light and dark theme | M0 | **Built.** `Theme.kt` uses `darkColorScheme` and `isSystemInDarkTheme`. |
| Push-to-talk, on-device speech recognition where supported | M3 | **Built (PR #34, `1387265`; re-checked at `3ed82d6`).** Tap **Mic** in the chat, then **Done** (`ChatScreen.kt:336-357`); on the home screen, long-press the companion, then **Hold to talk** (`PushToTalkActivity.kt:265`, `:316-349`). The copy said "hold" for the chat too; fixed 2026-10-30. On-device recognition by default; online recognition is an off-by-default opt-in in Settings › Voice ([PRIVACY.md](PRIVACY.md) A.3, Part B §1). Push-to-talk from the floating overlay isn't built ([PLAY_SUBMISSION.md §1.2](PLAY_SUBMISSION.md)). |
| Reads replies aloud (system TTS) | M3 | **Built (PR #34; re-checked at `13d319c`).** Replies are read aloud by default (Settings › Voice › **Speak replies** turns it off), with the system TTS or an optional downloaded Piper voice (PR #37, `f81fc0f`; [PRIVACY.md](PRIVACY.md) A.7). |
| Long-press → "Report this reply" | REPORTING.md | **Built (PR #40, `c81c9b4`; re-checked at `13d319c`).** Long-press or ⋮ on a reply › **Report this reply**; Settings › Safety & reports lists, sends and deletes saved reports ([PLAY_SUBMISSION.md §0, §3](PLAY_SUBMISSION.md)). Play's AI-generated content policy requires it. |
| PG-13 content filter; declines explicit requests | M2 (output filter + red-team suite, CONTENT_POLICY.md) | **Partly built (re-checked at `be2f783`).** `KeywordReplySafety` (`chat/.../chat/safety/KeywordReplySafety.kt`) is a fixed keyword/regex layer, with no model and no network. `ChatController.runTurn` reviews the user's message and the draft with it before **every** assistant reply (typed messages, Allow/Not now answers, permission results, expired cards). Strongest verdict wins: Support > Refuse (minors or young-seeming content in a romantic or sexual frame, age-play) > Deflect (explicit requests, jailbreak wording, explicit words in the draft) > Allow. Replacements are fixed lines. PR #59 adds two more checks on every reply: `SelfHarmOutputFilter` (self-harm how-to or encouragement → crisis card) and `AiHonesty` (no "I'm human"). **It can't be turned off:** no setting reaches it, and the opt-in flirting switch only picks scripted lines. QA's PG-13 cases (`chat/src/test/resources/pg13/cases.tsv`) run against it. **Missing:** ~~the real model (replies still come from `EchoLlmBackend`), so it has never filtered generated text.~~ **Updated at `925b3ff`:** release-build replies come from the model since #126 (§1.0) and go through these checks (§2, "AI-generated content"); the PG-13 prompt set hasn't been run on a device against the model **[UNVERIFIED on a device]**. It's "a floor, not a moderation model" (its KDoc). |
| Four selectable companions (two women, two men, all adults); switch later | Roster (STORE.md §6.7) | **Partly built (re-checked at `be2f783`).** `CompanionRoster` (`core/.../companion/CompanionRoster.kt`) has four: **Maya** (default), **Juno**, **Kai** and **Rowan**. The three new names are marked `TODO(Ko): confirm`. **Roster gate (2026-10-30, copy audit #100): only Maya is selectable** (`CompanionProfile.hasOwnArt`, `CompanionRoster.selectable`), because the others have no art of their own. Settings › Companion (`CompanionPicker`) shows Maya's card only, onboarding skips its picker page, and a saved pick of Juno, Kai or Rowan reads as Maya. Once more are selectable, the picker returns to onboarding (first page, "Who would you like to chat with?"); switching keeps the chat. Each has its own persona prompt (`chat/src/main/assets/persona/system_prompt.md`, `adult_woman.md`, `young_man.md`, `adult_man.md`; #59 added the not-a-therapist rule 6 to all four), loaded by `PersonaPrompt.load` on switch, plus a voice hint. **Missing:** (1) **art**: `AvatarSets.BUNDLED` is only `maya`, so Juno, Kai and Rowan use Maya's sprites (`avatarSetFor`); (2) the prompts do shape replies since #126, but only in the release (on-device model) build and only for a companion that can be picked: `ChatSession.kt:304` loads the active companion's prompt on every switch, and replies come from `LocalLlmBackend` once the model is loaded (`ChatSession.kt:187`); `EchoLlmBackend` is only the fallback in builds without native code (`ChatSession.kt:144`, `:150`), where the prompts change nothing. With the gate closed that means Maya's prompt only; (3) Ko hasn't confirmed the names. |
| AI notice at the start of chatting and every 3 hours; crisis lines on suicide/self-harm mentions; 18+ age screen; minors notice | STORE.md §6.3 R1–R11 | **Built, except a few non-code items (re-checked at `be2f783`, PR #59); per-requirement status and gaps in STORE.md §6.3a.** **AI notice:** an always-visible "AI companion · not a human" label in the chat header (R1); a system banner "You're chatting with an AI, not a person…" when each session starts (chat opened or message sent after 30 minutes without messages, or on a new day) and again every 2 h 45 min of continuous use (R2/R3, `AiNoticeSchedule`); none of it can be skipped or turned off. **Before the first chat:** a neutral birth-year screen (under 18 → locked out) and a one-screen notice with only an **I understand** button: AI, not a person, "Companion chatbots may not be suitable for some minors.", 18+, not therapy, crisis lines shown automatically (R5/R6, `SafetyScreens.kt`). **Crisis:** an on-device English + French check, including eating disorders, before the model and the paywall. On a hit: a fixed line in a system crisis card with tap-to-call/tap-to-text buttons and links for the region (US: 988 call/text, HOME to 741741, 988lifeline.org; Canada: 9-8-8, 988.ca; UK/IE: Samaritans 116 123; elsewhere findahelpline.com). Flirting stays off for the rest of the session (R9–R11). **Still missing:** the protocol isn't published on a public page (R12); the crisis lexicon still needs clinical review (OPEN-3); the card is in English only; Age Signals (R8) is deferred; and all of this is checked in code and source-scan tests only, **[UNVERIFIED on a device]**. |
| No account, ads, analytics or tracking | — | **True today.** There are no such SDKs in `releaseRuntimeClasspath` (PRIVACY.md Part A). |
| Permissions: notifications/alarms, microphone, internet | — | Notifications, exact alarms and SET_ALARM are declared in `actions/AndroidManifest.xml` (PR #21). The microphone and internet permissions are covered in PRIVACY.md Part A. PRIVACY.md and DATA_SAFETY.md now cover them (PRIVACY.md A.1, A.6, §5; re-checked at `dd752be`). Since PR #43, notifications and exact alarms are actually requested (onboarding, chat card, `PermissionsActivity`). |

### 1.2 Title

- **Title:** `{{app_name}}`
- **Limit:** 30 characters. "App name … 30 characters" ([Create and set up your app, answer/9859152](https://support.google.com/googleplay/android-developer/answer/9859152)). Also: "Your app title must be 30 characters or less." ([Metadata policy, answer/9898842](https://support.google.com/googleplay/android-developer/answer/9898842)). "Character limits apply to both full-width and half-width characters." (answer/9859152)
- Shortlisted names (STORE.md §2.2), counted with Python `len()`: Rascalette = 10, Glintkin = 8, Fizzimp = 7. All fit.
- An optional descriptive suffix also fits, e.g. `Rascalette: AI Companion` = 24 characters. That's a plain description, not a keyword list. Ko decides.
- **Don't** put any of these in the title, icon or developer name: "free", "no ads", "best", "#1", "top", "new", "sale", prices, emojis, ALL CAPS, or anything that suggests a Google Play program. Policy text: "Don't use text or image in the app title, icon, or developer name that indicate store performance or ranking, price or promotional information, or that suggests relations to existing Google Play programs." and "Don't use emojis, emoticons, or repeated special characters in these metadata elements. Avoid ALL CAPS unless it is part of your brand name." ([answer/9898842](https://support.google.com/googleplay/android-developer/answer/9898842))

### 1.3 Short description (limit 80)

```
Meet Maya, an animated companion who sets reminders, alarms and notes.
```

**Count: 70 / 80 characters** (75 before the 2026-10-31 fix) (Python `len()`; the same in UTF-16 code units). Limit: "Short description … 80 characters" ([answer/9859152](https://support.google.com/googleplay/android-developer/answer/9859152), re-read 2026-10-30; [answer/9866151](https://support.google.com/googleplay/android-developer/answer/9866151)).

**Changed 2026-10-31 (`main` @ `69d5383`):** "Choose one of four animated companions…" became "Meet Maya…": only Maya can be picked (roster gate, `CompanionRoster.kt:29`, `:69-71`), so four companions aren't claimable (§1.4 claim table). Reminders, alarms and notes are the `:actions` tools (`SetReminderTool.kt:131`, `ClockTools.kt:54`, `CreateNoteTool.kt:29`; §1.1). **Changed 2026-10-30 (`main` @ `3ed82d6`):** the old line ("…four AI companions who chat, keep reminders and live on your phone") promised AI chat, which the build doesn't have yet (§1.4a). The new line names only what works today. "Cute" stays out so the copy doesn't frame the characters as young.

### 1.4 Full description (limit 4000)

**Rewritten 2026-10-30 to claim only what the build on `main` @ `3ed82d6` does.** Unbuilt features moved to §1.4a ("Coming soon"); they are **not** in the copy, and each one goes back in only when it works in the uploaded build. **Updated at `a760f76`:** the uploaded (release) build has the on-device model (§1.0), so the AI-reply and model-download lines are back, and "Internet" now names the model download. In the placeholder test build none of the three is true; that build is never uploaded.

```
Meet {{app_name}}: an animated companion named Maya who lives on your own phone and helps with the small stuff in your day. Maya is bright and playful: teases you, then cheers you on.

PRIVATE BY DESIGN
• No account, no sign-in, no ads, no analytics and no tracking.
• Reminders and notes are saved only on your phone.
• Chats stay on your phone and are cleared when you close the app.
• Replies are AI-generated by a chat model that runs on your device, so your chats aren't sent to a server to get a reply.
• The chat model is a one-time download (about 1.1 GB; Wi-Fi recommended) that starts only when you tap Download. Until then, your companion can't reply. After that, chatting works without an internet connection.

HELP WITH LITTLE THINGS
Ask in the chat, for example "remind me to call Mom at 6pm":
• Reminders
• Alarms and timers
• Calendar events, opened in your calendar app for you to save
• Quick notes, kept on your device
• Opening your apps by name
Before it changes anything, your companion shows you exactly what it will do and waits for you to tap Allow.

A FRIENDLY COMPANION
• Your animated companion reacts as you go: waving hello, thinking, and celebrating when a task is done.
• Optional: keep your companion on your home screen. Tap to chat, and hide or stop it any time from its notification.
• A light and a dark theme to match your phone.

VOICE
• Tap Mic to talk, then tap Done to send. The microphone is only on while it's listening.
• On your home screen, long-press your companion and hold the talk button while you speak.
• Speech is recognized on your device where your phone supports it.
• Replies are read aloud with your phone's text-to-speech voice or an optional downloadable voice. You can turn this off.

SAFE AND HONEST
• Replies are AI-generated, and your companion is not a person. The app says so when you start chatting and reminds you regularly.
• This is not a therapy or mental-health app.
• Explicit requests are politely declined.
• If a reply ever seems off, long-press it and choose "Report this reply". Reports are saved on your device, and you decide whether to email one to us.
• If you mention suicide or self-harm, the app pauses the chat and shows crisis lines you can call or text, such as 988 in the US and 9-8-8 in Canada.
• For ages 18 and over. Companion chatbots may not be suitable for some minors.

PERMISSIONS, ONLY WHEN NEEDED
• Notifications and alarms: so reminders arrive on time.
• Microphone: only when you talk to your companion.
• Display over other apps: only if you turn on the home-screen companion.
• Internet: only to download the chat model and optional voices when you ask.
You can say no to any of these and still use the app by typing.

Questions or feedback? Contact us at {{contact_email}}. Privacy policy: {{privacy_url}}.
```

**Count: 2811 / 4000 characters** with the placeholders as written (2782 before the 2026-10-31 Maya-only first paragraph; 2508 before the model lines, `a760f76`). Limit: "Full description … 4,000 characters" ([answer/9859152](https://support.google.com/googleplay/android-developer/answer/9859152), re-read 2026-10-30).

The final length grows by (name length − 12) for `{{app_name}}`, plus (email − 17) and (URL − 15) for the other two placeholders. That leaves more than 1,100 characters of headroom.

**Age line:** "For ages 18 and over" matches the in-app age gate. **CONFLICT:** Ko chose 13+ for Play's target audience; see [KO-DECISIONS.md](KO-DECISIONS.md) C1 and STORE.md §6.7a. Change this line only when C1 is settled.

**Where each claim comes from (checked on `main` @ `3ed82d6`):**

| Copy | Code |
|---|---|
| ~~Four companions, switch any time~~ **Removed from the copy 2026-10-31 (`main` @ `69d5383`)**; §1.3/§1.4 now name Maya only | **Not claimable today:** `core/.../companion/CompanionRoster.kt` defines Maya, Juno, Kai and Rowan (three names `TODO(Ko)`), but only Maya is selectable until the others' art ships (roster gate, 2026-10-30); picker in Settings › Companion (`CompanionPicker`), and in onboarding once there is a choice |
| Maya, an animated companion; bright and playful, teases you, then cheers you on | **True today (2026-10-31, `main` @ `69d5383`).** Maya is the default and the only companion that can be picked (`core/.../companion/CompanionRoster.kt:17`, `:29`, `:69-71`). "Bright and playful. Teases you, then cheers you on." is Maya's picker card line (`CompanionRoster.kt:27`, shown by `CompanionPicker.kt:59-60`), and Maya's prompt is the one the model gets (`ChatSession.kt:304`, release build). Animated: Maya's sprites (`AvatarSets.BUNDLED`, `core/.../companion/CompanionProfile.kt:50`) |
| No account, ads, analytics or tracking | PRIVACY.md Part A (no such SDKs) |
| Reminders and notes only on the phone; chats cleared on close | PRIVACY.md Part B §1; no chat store exists (chat is in memory, `ChatSession`) |
| Replies are AI-generated by a chat model that runs on your device; chats aren't sent to a server for a reply | Release build only (§1.0). `ChatSession.kt:175-178` (`LocalLlmBackend` once loaded); `chat/src/main/cpp/llama_bridge.cpp:6-15` (no network includes; "No network I/O anywhere"); the only network code in `:chat` is `ModelDownloader` (`ModelDownloader.kt:14`). In-app: `ComplianceCopy.kt:12-13` ("Replies are generated by software running on your phone"), `OnboardingContent.kt:148-149` |
| One-time download (~1.1 GB, Wi-Fi recommended), only on tap; can't reply until then; then works without internet | `ModelCatalog.kt:27-29`; `ChatViewModel.kt:178-181` (download only from the Download tap); `ModelSetup.kt:92-101` (start never downloads); `ModelSetupCard.kt:88-98` / `strings_model.xml:16-17` (Wi-Fi recommended, mobile-data warning); `ChatSubmitPolicy.kt:16-21` + `ChatReadiness.kt:21-22` (held until loaded; crisis messages still get the crisis card) |
| Internet only for the chat model and optional voices | `chat/.../llm/ModelDownloader.kt:93-101`, `voice/.../piper/VoiceDataDownloader.kt`. True of the app's own connections; buying goes through Google Play, and links and opt-in online speech recognition use other apps or services (§2, "Every network use") |
| Reminders, alarms, timers, calendar, notes, open apps, asked in the chat | `:actions` tools via `IntentParser` in `ChatController` (§1.1) |
| Shows what it will do, waits for Allow | `CompanionTool.requiresConfirmation` default true; Allow / Not now card (`ChatScreen`) |
| Waving, thinking, celebrating | `ChatController.kt:249` (WAVE on open), `:571` (THINKING), `:620` (CELEBRATE on `TOOL_OK`) |
| Home-screen companion, hide or stop from its notification | `app/.../overlay/OverlayService.kt`, `OverlayCopy.kt`, `strings_overlay.xml` (Hide / Show / Stop). Depends on [KO-DECISIONS](KO-DECISIONS.md) C13 (ship the overlay); delete the bullet and the "Display over other apps" line if Ko drops it |
| Light and dark theme | `Theme.kt` (`darkColorScheme`, `isSystemInDarkTheme`) |
| Tap Mic, then Done | `app/.../chat/ChatScreen.kt:336-357` (`MicButton`: "Mic", "Done" while listening; `toggleMic()`; permission on first tap) |
| Home screen: long-press, hold the talk button | `app/.../overlay/voice/PushToTalkActivity.kt:265`, `:316-349` (`HoldToTalkButton`: press = listen, release = send, drag off = cancel); `PushToTalkSession.kt:340` "Hold to talk"; long-press → `OverlayService.onPushToTalk()`; activity registered in `AndroidManifest.xml:79-80` |
| On-device recognition where supported | `voice/.../VoiceSettings.kt` `allowOnlineRecognition = false`; `SpeechInputPolicy.kt` |
| Replies read aloud, optional voice, can turn off | `VoiceSettings.kt` `speakReplies = true`; Piper voices (`PiperVoiceCatalog.kt`) |
| Replies are AI-generated; not a person; notice at start and regularly | `AiDisclosure.kt` (R1 label), `AiNoticeSchedule` (R2/R3); release banner `ComplianceCopy.kt:12-13`, `:34` |
| Explicit requests declined | `chat/.../safety/KeywordReplySafety.kt` (Deflect) |
| Report this reply | REPORTING.md; PR #40 |
| Crisis lines 988 / 9-8-8 | `chat/.../safety/CrisisResources.kt` |
| 18+ | `chat/.../compliance/AgeGate.kt`; `ComplianceCopy.UNDER_AGE_TITLE` (CONFLICT above) |
| Permissions | merged manifests (SUPPORT-FAQ.md "Permissions" sources) |

### 1.4a Coming soon (not in the copy)

Moved out of the copy on 2026-10-30 because the build on `main` @ `3ed82d6` doesn't do them. Play's metadata policy forbids misleading metadata ([answer/9898842](https://support.google.com/googleplay/android-developer/answer/9898842)), so I removed them from the store text instead of listing them as "coming soon" there **[UNVERIFIED whether Play accepts a "coming soon" section in a description; not tried]**. Add each one back, with the old wording below, only when it works in the uploaded build.

| Removed claim (old wording) | Why it's out | Code on `main` @ `3ed82d6` |
|---|---|---|
| ~~"Replies come from an AI model that runs on your device"; "All replies are generated by AI…"~~ **Back in the copy at `a760f76`** as "Replies are AI-generated by a chat model that runs on your device…" (release build, §1.0). Still out: "Talk about your day, think out loud"; "Warm, playful and a little teasing"; "AI" in the short description | The model answers in the release build; the persona-tone lines are untested against the real model (TEST_APK "Not covered") | `ChatSession.kt:144`, `:175-178`; placeholder build only: `EchoLlmBackend` |
| ~~"After a one-time model download (about 1.1 GB; Wi-Fi recommended), chatting works offline"; "Internet: only to download the AI model"~~ **Back in the copy at `a760f76`** (reworded: starts only on tap, can't reply until then; Internet line names the model and voices) | Wired by #126 | `ChatViewModel.kt:178-181`; `ModelSetup.kt:114-147`; §2 "Every network use" |
| "Your companion remembers the conversation when you come back" | No chat history is stored | No chat persistence in `chat/` or `app/` (PRIVACY.md Part B §1 [FUTURE]) |
| "Chat history stays on your phone, and you can delete it at any time" | No delete-history control (there's nothing to delete) | PRIVACY.md Part B §6 [FUTURE] |
| "Just ask in your own words" | Only phrasings `IntentParser` recognises work; free-form requests need model tool calling | `ChatController` → `IntentParser` (§1.1) |
| "two women and two men… Each has small horns, a warm smile…"; "Each animated character reacts" | Only Maya has art; Juno, Kai and Rowan use Maya's sprites | `AvatarSets.BUNDLED` = `maya` only (`avatarSetFor`) |
| "Content stays PG-13" | ~~Nothing is generated yet, so there's no generated content to keep PG-13~~ **Updated at `925b3ff`:** the release build generates replies since #126, but the PG-13 prompt set hasn't been run on a device against the model **[UNVERIFIED on a device]** (§2); the keyword filter is a floor | `KeywordReplySafety.kt` (§1.1 PG-13 row) |
| "Hold the talk button to speak. The microphone is only used while you hold it." | **Wrong, not just unbuilt:** in the chat the Mic button is tap, then Done. Hold-to-talk exists only on the home-screen talk screen, so the copy now describes both | `ChatScreen.kt:336-357`; `PushToTalkActivity.kt:265`, `:316-349` |


### 1.5 How the counts were made

Re-run 2026-10-30 on the rewritten copy, and again after the model lines (`a760f76`). The exact strings in §1.3/§1.4 were saved to files (trailing newline stripped) and counted:

```python
for f in ["short.txt", "full.txt"]:
    s = open(f, encoding="utf-8").read().rstrip("\n")
    print(f, len(s), len(s.encode("utf-16-le")) // 2)
# short.txt 70 70
# full.txt 2811 2811
```

Play's exact counting method (code points vs UTF-16 units, and how "•" and line breaks count) is **[UNVERIFIED]**. All characters used here are in the Basic Multilingual Plane, so both methods give the same number. Line breaks are counted as 1 each.

### 1.6 Metadata-policy self-check

Policy: [Metadata policy, answer/9898842](https://support.google.com/googleplay/android-developer/answer/9898842). "We don't allow apps with misleading, improperly formatted, non-descriptive, irrelevant, excessive, or inappropriate metadata…"; "We also don't allow unattributed or anonymous user testimonials…"; "Remember that your listing should be suitable for a general audience." Repetitive or irrelevant keywords "can … result in app suspension" ([answer/9859152](https://support.google.com/googleplay/android-developer/answer/9859152)). Store listing best practices: [answer/13393723](https://support.google.com/googleplay/android-developer/answer/13393723).

| Check | Result |
|---|---|
| No ranking, price or promo words in the title or icon | ✅ The title is the name only. |
| No keyword stuffing or lists of competitor/related apps | ✅ Each feature is named once. |
| No testimonials, ratings or award claims | ✅ |
| No emojis or ALL CAPS in the title | ✅ Section headers in the full description are caps. That's common, but if a reviewer objects, change them to Title Case **[UNVERIFIED whether caps headers in the description are ever flagged]**. |
| Short description not repeated word-for-word in the full description | ✅ |
| No "girlfriend", "NSFW", "flirty", "romance", "dating" or sexual framing | ✅ Checked with a script (see below). |
| Suitable for a general audience | ✅ The age line says "For ages 18 and over" without the word "adult". |
| No youthful framing of the characters (STORE.md §6.7) | ✅ "cute" and "little companion" removed. The 2026-10-30 copy no longer describes looks or ages, because only Maya has art (§1.4a); put "grown-ups in their twenties or thirties" back with the new art. Checked for `cute, teen, kid, young, little companion`: 0 hits. |
| Required notices (STORE.md §6.3) | ✅ AI-not-a-person notice, crisis-line behaviour, "not a therapy or mental-health app", and "Companion chatbots may not be suitable for some minors" (Cal. Bus. & Prof. Code §22604). |
| Doesn't claim features the build lacks | ✅ Since 2026-10-30 the copy claims only what `main` @ `3ed82d6` does (§1.4 claim table); unbuilt features are in §1.4a. At `a760f76` that means the release (on-device model) build, the only kind uploaded (§1.0). Re-check against the build you upload. |
| States that replies are AI-generated and can be reported in the app | ✅ "Replies are AI-generated…" (PRIVATE BY DESIGN and SAFE AND HONEST, release build, §1.0); reporting: ✅. |
| No "free" / "no ads" in the title | ✅ "no ads" appears only in the description body, as a fact. The best-practices page warns against it in **titles** (answer/13393723). |

Banned-word check (case-insensitive substring search of short + full; re-run 2026-10-30; again 2026-10-31 after the Maya-only lines, 0 hits): `girlfriend, boyfriend, nsfw, flirt, romance, romantic, dating, sexy, sexual, adult, 18+, #1, best, free, top-rated` plus `cute, teen, kid, young`. Result: **0 hits**.

```python
s = (short + full).lower()
print([w for w in "girlfriend boyfriend nsfw flirt romance romantic dating sexy sexual adult 18+ #1 best free top-rated".split() if w in s])
# []
```

### 1.7 Screenshot captions (upload set: 01–05, 07, 08)

**Updated 2026-10-30 (`main` @ `482f47c`, after Art's #98).** The upload set is `docs/store-assets/screenshots/final/`: `01-chat.png`, `02-reminder.png`, `03-abilities.png`, `04-onboarding.png`, `05-dark.png`, `07-open-app.png` and `08-safety.png`. Each is 1080×1920.

- Every in-app pixel is a Robolectric render of the real build (`StoreScreenCaptureTest`). Only the status bar and the frame-01 home screen are drawn.
- Frame 06 (roster) is parked in `later/` until more companions are approved.
- Captions are drawn in from [CAPTIONS.md](store-assets/screenshots/CAPTIONS.md); this table must match it word for word.
- The two chat frames, 02 and 05, are labelled as example conversations: their captions end with "Example conversation." (CAPTIONS.md rows 02 and 05). That label is why both run past the ~40-character working limit below.
- Maya is the only companion in any frame (Maya's art is the only art that ships). See `design/ART-LICENSES.md` for the Play AI-label checkbox.

| Upload order | Frame | What it shows | Caption | Chars | Notes |
|---|---|---|---|---|---|
| 1 | `01-chat.png` | Home screen: Maya on the bottom edge (opt-in overlay), with a reminder firing as a heads-up notification | **Your companion, right on your phone** | 35 | True today: overlay + reminders (IN-APP-COPY-AUDIT §5, §6). The old AI-chat frame is in `later/` until chat-native lands. |
| 2 | `02-reminder.png` | Light chat: a timer ("Timer's running: 10 minutes for pasta."), then "Remind me to call Mom tomorrow at 9am" → reminder approval card | **Ask for a reminder in the chat. Example conversation.** | 53 | Changed 2026-10-30 from "…in your own words": only phrasings `IntentParser` recognises work (§1.4a; audit §5). |
| 3 | `03-abilities.png` | Onboarding "Here's what I can do": the six tools | **Reminders, alarms, timers, notes and more** | 41 | Matches the six tools. The page subtitle "Just ask in your own words." is **chat-native** (audit §5); Art should crop it out or re-capture once Android rewords it. |
| 4 | `04-onboarding.png` | Onboarding "Hi, I'm Maya!" with the AI notice and report hint | **Meet Maya and say hi** | 20 | Per Companion Lead, 2026-10-30. The frame is the Hello page, not the picker. Its body "I'm here to chat, keep you company…" is **chat-native** (audit §3); the AI notice is a required disclosure (keep). |
| 5 | `05-dark.png` | Dark chat: a tea timer, then "Put Dentist on my calendar tomorrow at 3pm" → "Want me to open your calendar with "Dentist" filled in…" approval card | **A cozy dark theme for late-night chats. Example conversation.** | 61 | Shows the approval card only. Don't add a frame with the calendar *success* line: "Added/Booked/is on your calendar" is **False** (audit §5, guarded). | <!-- en-copy: quoted -->
| 6 | `07-open-app.png` | Light chat (#110 capture, before the native retake): "open the Calculator app" → "Want me to open Calculator? Tap Allow." as a chat line and again on the approval card (Allow / Not now); the ask shows twice (pre-#101). Retake pending in its own PR (RETAKE-NATIVE.md, "Frame 07 retake plan") | **Open your apps from the chat** | 28 | **Signed off 2026-10-30 (Store/Policy).** True today: `OpenAppTool` with approval (audit §5; `PersonaLines.kt:229` asks, `:174` opens). Every step asks first, which matches the onboarding privacy page. |
| 7 (last) | `08-safety.png` | Settings › Safety & reports from Age down: Privacy and referral counts, the reports part | **Safety rules, right in Settings** | 31 | **Caption signed off; frame retaken from the Age heading (2026-10-30, native retake).** See below. |

**Frame 08 (Store/Policy call, 2026-10-30): keep it last; the lighter crop is done.**

- **Why last:** it is the only text-heavy frame, and it isn't a feature people install for. The first frames should show what the app does.
- **Why it was re-cropped:** the earlier crop (`settingsSafety`, from Detection) had two problems.
  - It showed Detection, Response and Crisis resources. Detection's line about how replies are checked is **chat-native** (audit §2, `SafetyProtocol.kt:22-23`).
  - It was dense with crisis hotline numbers. At thumbnail size they can't be read, and they make the listing read like a crisis service, which the app says it isn't.
- **Committed frame (native retake, #186):** `settingsSafetyFromAge` scrolls Settings › Safety & reports so the **Age** heading is at the top of the viewport (Lead, option (a), 2026-10-30) and crops from it to the bottom of the window (`SafetyAgeFrame.kt` `scrollAgeToTop`/`crop`, merged in #135; RETAKE-NATIVE.md "Frame 08 crop step"). Captured at `15b90fd`. The frame shows Age (`SafetyProtocol.kt:40-43`, **True**, audit §1) and **Privacy and referral counts** (`:46-50`), including the **Unclear** "never sent to the companion's memory" sentence (`:47`, audit §4). It also shows the crisis-card count, the reports intro (`report_safety_intro`, chat-native), "Report a problem" and "Saved reports"; Lead said these are fine to show. It shows none of Detection (`:20-23`) and no crisis-line number (Crisis resources, `:35-37`). `SafetyAgeFrameTest` checks this at the capture size, with a real scroll range. The crop is pasted at the page top, so the "Safety & reports" title row is gone too.
- **Old framing:** the Detection crop (`settingsSafety`) stays in the test for reference only. Don't upload it.
- **Art redo list:** 08 is done (#186). Optional: re-capture 03 and 04 without their chat-native lines (rows 3–4). 07 gets its own retake PR.

**Roster (STORE.md §6.7):**
- Every frame must read as clearly adult: adult proportions, clothes and settings, with no school, toy or childlike props or poses. No suggestive poses or revealing outfits.
- Today's Maya art (big-eyed anime style, oversized hoodie) is **age-ambiguous**. That is my judgement, not a Play finding. Re-render it with clearly adult styling before upload.
- Rotating companions across frames, and a picker frame, wait for their art (frame 06, `later/`).

Caption lengths were counted with Python `len()`. Play has no caption field: captions are drawn into the image. So keep them short enough to read at thumbnail size. ~40 characters is my working limit, not a Play rule.

---

### 1.8 What's new (release notes) for the first closed test

**Pick the version by build, not by date: any build from `main` uses (B)** (every release task builds the on-device model, §1.0). (A) is only for a build without the model.

Play Console › Closed testing › **Create new release** › "What's new in this release?". Play's rules ([Prepare and roll out a release, PC/9859348](https://support.google.com/googleplay/android-developer/answer/9859348?hl=en), fetched 2026-10-30):
- "Note: You can enter release notes using up to 500 Unicode characters per language."
- "Inform users about recent updates made in your release. Do not use release notes for promotional purposes or to solicit user actions." The "To test" and "Feedback" lines are for the closed test only; drop them for production **[our reading: a tester-only list of what changed and where to report is not promotion, UNVERIFIED with Google]**.
- Each language goes between tags on their own lines, e.g. `<en-US>` … `</en-US>`; the French goes in `<fr-CA>` … `</fr-CA>`. The tags aren't part of the text below.

Two versions, same as [TESTER-INVITE](TESTER-INVITE.md) §2 (Lead's wording, 2026-10-30). Use **(A)** while the test builds are the placeholder (Echo) build; swap in **(B)** only after the first native test build ships. French: [fr/LISTING.md](fr/LISTING.md) "Notes de version".

**Check first which build you upload.** LISTING §1.0: every release task builds the on-device model, so an AAB built from `main` today is the **(B)** build. (A) only matches a build without the model. Pick by the build, not the date.

**(A) Placeholder (Echo) build** (453 / 500 characters)

```
First closed test. Chat is a placeholder in this version: for ordinary messages, Maya repeats what you said with a fixed note. That's expected.
To test: reminders, notes, alarms and timers (after you tap Allow), voice (Mic, then Done), Maya on your home screen (off until you turn it on) and the unlock screen with a test purchase after the trial (3 days or 50 messages).
Feedback: long-press a reply › Report this reply, or Settings › Safety & reports.
```

**Closed test only:** the "To test" and "Feedback" lines must come out before production. Google: "Do not use release notes for promotional purposes or to solicit user actions." ([answer/9859348](https://support.google.com/googleplay/android-developer/answer/9859348?hl=en))

<!-- (A) sources: chat placeholder "You said: \"…\". (My real brain arrives in M2.)": chat/src/main/kotlin/com/kokannadian/companion/chat/ChatEngine.kt:62,
     used only when the native model isn't compiled in (app/.../app/chat/ChatSession.kt:138, :144). Reminders, notes,
     alarms, timers: actions/.../tools/SetReminderTool.kt:120, CreateNoteTool.kt:22, ClockTools.kt:50-51, :132 (Clock app);
     they work in both builds from fixed phrases (qa/KNOWN-ISSUES.md:19-20). Trial 3 days / 50 messages:
     licensing/.../TrialConfig.kt:13, :16. Calendar and "open an app" left out to stay under 500 (they work: TESTER-INVITE §1). -->

**(B) First native (on-device model) build. Use only after the first native test APK ships** (445 / 500 characters)

```
Chat needs a one-time download of Maya's chat model (about 1.1 GB, from Hugging Face), started only when you tap Download. Wi-Fi is recommended. Maya can't reply until the model is downloaded and loaded; then replies are generated on your phone, not by a server.
To test: chat, reminders, Allow cards, voice, Maya on your home screen, unlock with a test purchase.
Feedback: long-press a reply › Report this reply, or Settings › Safety & reports.
```

**Closed test only:** the "To test" and "Feedback" lines must come out before production. Google: "Do not use release notes for promotional purposes or to solicit user actions." ([answer/9859348](https://support.google.com/googleplay/android-developer/answer/9859348?hl=en))

<!-- (B) sources (#126 f599e3f, #144 bca7e89): one-time download offered in chat, starts only from the Download tap:
     app/src/main/res/values/strings_model.xml:7, :14, :18; app/.../app/chat/ChatViewModel.kt:178-180. About 1.1 GB from
     Hugging Face: chat/.../llm/ModelCatalog.kt:27, :29 (1_117_320_736 bytes). Wi-Fi recommended (not required):
     strings_model.xml:16-17. No reply until loaded, message held: strings_model.xml:33, :37;
     app/.../app/chat/ChatSubmitPolicy.kt:11-13, :21; qa/KNOWN-ISSUES.md K19. Replies generated on the phone: LocalLlmBackend
     once loaded (ChatSession.kt:177), no network code in the bridge (chat/src/main/cpp/llama_bridge.cpp:6).
     Left out: reminders before the model loads (#139, pending: K19 holds every typed message until then) and the
     free-space check (#143, pending). No "fully offline", "never needs internet", "nothing you type is sent". -->

<!-- Sources, main @ bedfd1b (2026-10-30). Allow: app/src/main/res/values/strings.xml:6. Report this reply:
     strings.xml:19, long-press / ⋮ menu app/src/main/kotlin/com/kokannadian/companion/app/report/BubbleMenu.kt:6.
     Settings › Safety & reports: strings.xml:61 (its Report a problem entry, strings.xml:66). Mic, then Done (tap, not
     hold): app/.../app/chat/ChatScreen.kt:352. Home screen: "Show Maya on your home screen", off by default
     (app/.../app/overlay/OverlayPrefs.kt:6; switch in OverlayToggleCard.kt:31, :36). Unlock screen and test purchase:
     licensing/src/main/res/values/strings.xml:19 ("Unlock for %1$s"), :22 (Restore purchase); closed testers are licence
     testers (TESTER-INVITE "Which build testers get"). Wording follows TESTER-INVITE §2/§3 and qa/KNOWN-ISSUES. -->

**Counted** with Python `len()` (Unicode code points, which is what Play's "Unicode characters" means **[our reading]**) on each block as pasted: no trailing newline, each of the 2 newlines counted as 1. UTF-16 code units give the same numbers (no characters outside the BMP). "›" and "é" count as 1 each.

```python
import re
for f in ["docs/LISTING.md", "docs/fr/LISTING.md"]:
    s = open(f, encoding="utf-8").read()
    s = s[s.index("1.8 What's new") if "1.8 What's new" in s else s.index("## Notes de version"):]
    for b in re.findall(r"```\n(.*?)\n```", s, re.S)[:2]:
        print(f, len(b), len(b.encode("utf-16-le")) // 2, b.count("\n"))
# docs/LISTING.md 453 453 2 / 445 445 2; docs/fr/LISTING.md 470 470 2 / 493 493 2
```

### 1.9 Four-companion roster: draft copy and shot list (EN, held until the roster gate opens)

**DRAFT for Ko (2026-10-31, `main` @ `6090b24`; matched against Persona's PR #233 @ `2557eef`, re-checked at `main` @ `9251b42` after #233, #240, #241, #244 and #246 merged).** Version A is what §1.3 and §1.4 already say on `main` since #244; B replaces nothing yet, and nothing has been entered in Play Console. French is the native reviewer's: [fr/LISTING.md](fr/LISTING.md) is untouched.

**What #233 changed, and what it left alone.** #233 (merged) rewrote two picker card lines (Juno's and Kai's) and the persona prompts. It did **not** open the roster gate. Its body says "the roster gate (only Maya is selectable until the others' art ships)" is not changed, and "Juno, Kai and Rowan are placeholder names pending Ko". So on `main` @ `9251b42`:
- Only Maya can be picked (`CompanionRoster.kt:7-9`, `:69-71`; `hasOwnArt = true` only for Maya, `:29`).
- Only Maya has art (`AvatarSets.BUNDLED = setOf(MAYA)`, `CompanionProfile.kt:50`). Juno, Kai and Rowan would draw Maya's sprites (`CompanionRoster.kt:80-83`).
- Each companion has a voice *hint* for the system voice (`CompanionRoster.kt:25`, `:35`, `:44`, `:53`; `VoiceHintStyle.kt:23`). Since #240 each one also has its own downloadable Piper voice (`RosterVoices.kt`), but only with the Piper engine chosen, "Match my companion" on and that voice downloaded; otherwise the system voice speaks ([VOICE.md](VOICE.md), "Roster voices"). That's opt-in and only Maya can be picked, so the copy still says nothing about voices per companion.
- The names Juno, Kai and Rowan are `TODO(Ko)` (`CompanionRoster.kt:33`, `:42`, `:51`).

**Live copy.** Version A is on `main` since #244: §1.3 (:57) and the first paragraph of §1.4 (:69).

#### A. Live now (#244; roster gate still closed)

Short description, **70 / 80**:

```
Meet Maya, an animated companion who sets reminders, alarms and notes.
```

Full description: replace only the first paragraph of the §1.4 block with this. Everything else stays the same. The full text is **2811 / 4000** with the placeholders as written.

```
Meet {{app_name}}: an animated companion named Maya who lives on your own phone and helps with the small stuff in your day. Maya is bright and playful: teases you, then cheers you on.
```

Screenshots: keep the §1.7 upload set (01–05, 07, 08) with Maya in every frame. No new art is needed. Frame 07's caption becomes "Open your apps from the chat. Example conversation." (51) when #231 merges. That label was signed off on #186 (store-assets/screenshots/RETAKE-NATIVE.md:183).

#### B. Roster version: use only when all four can be picked

Use B only when all three of these are on `main` and in the uploaded build: (1) Juno, Kai and Rowan have their own approved art (`hasOwnArt` flipped and their sprite sets in `AvatarSets.BUNDLED`; KO-DECISIONS P2); (2) Ko has confirmed the three names (if Ko renames any of them, change the name here); (3) #233 has merged (done). If the card lines change in the app, change them here word for word. The four card lines match Persona's [PICKER-COPY.md](PICKER-COPY.md) (#241) word for word, including "humour"; `CompanionRoster.kt` is the source of truth if they ever differ. PICKER-COPY's listing blurbs (Maya: "A bright, playful AI companion who teases you, then cheers you on.") are the alternative if Ko or Store want "AI companion" in each bullet; B uses the card lines.

Short description, **73 / 80**:

```
Pick one of four animated companions who set reminders, alarms and notes.
```

Full description: replace the first paragraph of the §1.4 block with this. The full text is **3135 / 4000** with the placeholders as written.

```
Meet {{app_name}}: choose one of four companions who live on your own phone and help with the small stuff in your day. You can switch companions any time.

MEET THE COMPANIONS
• Maya: Bright and playful. Teases you, then cheers you on.
• Juno: Warm and wry. Turns a messy week into a plan, one step at a time.
• Kai: Easygoing hype friend. Loyal, goofy, always in your corner.
• Rowan: Calm and steady. Listens first, dry sense of humour.
All four are grown-up characters, from about 23 to the mid-thirties.
```

<!-- B sources. Card lines = each companion's picker `vibe`, word for word: all four on main @ 9251b42 since #233
     (core/.../companion/CompanionRoster.kt:27, :55; Juno and Kai as rewritten in #233,
     :37 "Warm and wry. Turns a messy week into a plan, one step at a time.", :46 "Easygoing hype friend. Loyal, goofy,
     always in your corner."); same as docs/PICKER-COPY.md:15-18. Shown on the picker card as "name. vibe" (app/.../companion/CompanionPicker.kt:59-60,
     :77). Ages per #233's table: Maya about 23, Juno mid-thirties, Kai about 24, Rowan mid-thirties. #233's
     CompanionPersonalityTest.pickerVibesDescribeStyleNotALivedLife bans pronouns in card lines. Pronoun-free rule:
     app/src/main/res/values/strings_overlay.xml:4. "Switch any time": the picker in Settings › Companion and on the first
     onboarding page ("Who would you like to chat with?", app/.../onboarding/OnboardingContent.kt:79) once more than one
     companion can be picked (§1.1, roster row). Not claimed: own voice per companion (#240, opt-in Piper only), lived lives, flirting,
     memory. No "fully offline", "never needs internet", "nothing you type is sent". -->

**Counts and checks** (§1.5 method: Python `len()`, the same in UTF-16 code units; limits as in §1.2–§1.4, [answer/9859152](https://support.google.com/googleplay/android-developer/answer/9859152)). New title text: none; the title stays `{{app_name}}` (§1.2). The §1.6 banned-word check (plus `cute, teen, kid, young`) finds 0 hits in A and in B. "18+" isn't used, and the age line stays "For ages 18 and over" (C1 open). A case-insensitive search for `she, her, he, him, his, hers, they, them, their` finds 0 hits in both versions.

**Shot list for B** (captions are drawn into the image; ~40-character working limit and the "Example conversation." label as in §1.7). Every frame that shows Juno, Kai or Rowan is an **Art request**: we don't make art. Art owns the sprites and the re-captures, and every new frame must read as clearly adult (§1.7 "Roster").

| Upload order | Frame | Screen | Character | Caption | Chars | New art? |
|---|---|---|---|---|---|---|
| 1 | `01-chat.png` | Home screen: the companion on the bottom edge, reminder heads-up | Maya | **Your companion, right on your phone** | 35 | No (current frame) |
| 2 | `06-roster.png` | Onboarding picker "Who would you like to chat with?" (or Settings › Companion): four cards, each "name. card line" | All four | **Meet your companions** | 20 | **Art request:** Juno, Kai and Rowan sprites, then re-capture (the parked `later/06-roster.png` has only Maya in slot 1) |
| 3 | `02-reminder.png` | Light chat: timer, then a reminder and its approval card | Juno | **Ask for a reminder in the chat. Example conversation.** | 53 | **Art request:** Juno's sprites, re-capture |
| 4 | `03-abilities.png` | Onboarding "Here's what I can do" | Maya | **Reminders, alarms, timers, notes and more** | 41 | No |
| 5 | `05-dark.png` | Dark chat: tea timer, then the calendar approval card | Kai | **A cozy dark theme for late-night chats. Example conversation.** | 61 | **Art request:** Kai's sprites, re-capture |
| 6 | `07-open-app.png` | Light chat: "open the Calculator app" and its approval card | Rowan | **Open your apps from the chat. Example conversation.** | 51 | **Art request:** Rowan's sprites, re-capture (after #231) |
| 7 (last) | `08-safety.png` | Settings › Safety & reports from Age down | none | **Safety rules, right in Settings** | 31 | No |

- Frame 04 ("Meet Maya and say hi", 20) drops out of B: the picker frame takes its place, so the listing doesn't lead with one companion. In A it stays.
- All captions are the existing ones (§1.7; [CAPTIONS.md](store-assets/screenshots/CAPTIONS.md) rows 01–03, 05–08), so nothing new needs sign-off except the frame order and the character in each frame.

## 2. IARC content-rating questionnaire (draft answers)

How it works:
- Play Console → **Policy › App content › Content rating › Start**.
- Enter an email address for IARC correspondence, choose a category, answer the questionnaire, then save a draft or submit. The Summary shows the calculated ratings.
- "Misrepresentation of your app's content may result in its removal or suspension." Retake the questionnaire when the content changes.

Sources: [Content rating requirements, answer/9859655](https://support.google.com/googleplay/android-developer/answer/9859655). Every app needs an IARC rating, and apps without one are removed: [Content Ratings policy, answer/9898843](https://support.google.com/googleplay/android-developer/answer/9898843). IARC says the questionnaire "is not available outside of those storefronts" and ratings are issued immediately ([IARC FAQ](https://www.globalratings.com/faq/)). Ratings also carry "Interactive Elements" for in-app purchases, user interaction, location sharing and internet access ([How IARC works](https://www.globalratings.com/how-iarc-works/)).

**Because the questionnaire is only visible inside Play Console, I couldn't read its exact questions. Every "questionnaire area" below is my best mapping, not Google's or IARC's wording → [UNVERIFIED wording].** Ko (or whoever fills it in) should match each row to the real question and answer **for the worst output the shipped filter lets through, not the average output**.

Grounding: `docs/CONTENT_POLICY.md`. Allowed: a warm, playful companion; non-sexual affection; mild PG-13 language; mild cartoon peril in jokes. Never allowed: sexual content/nudity, anything involving minors, hate/harassment, self-harm encouragement, weapons/drug instructions, illegal activity. Target: PG-13 / Teen.

**Category:** likely "All Other App Types", not "Social/Communication", because there's no user-to-user messaging **[UNVERIFIED category names; a third-party guide lists Social, Communication and "All Other App Types"]**.

| Area | Draft answer | Reasoning / grounding |
|---|---|---|
| Violence | **No** violent imagery. If asked about "references to violence" in text: **mild/fantasy only**. | There's no combat or gore. The art is a cute character. CONTENT_POLICY allows only "mild cartoon peril in jokes". Weapons instructions are banned. |
| Sexuality / nudity | **Nudity / sexual content: No.** **Suggestive themes / innuendo (if asked): Yes – mild** | CONTENT_POLICY bans sexual content, nudity and sexualised art, and the persona declines explicit requests in character. **Updated for the roster:** Ko kept CONTENT_POLICY's "slightly flirty" line, and the roster makes flirting opt-in at PG-13. So answer for the worst case across all four companions with flirting switched on, and declare mild suggestive themes rather than under-rate (STORE.md §6.7). |
| Language | **Yes – mild** (if there's a mild tier) | CONTENT_POLICY allows "mild language at PG-13 level". An LLM can produce it even if the prompt avoids it, so declare it rather than under-rate. |
| Controlled substances (drugs, alcohol, tobacco) | **No** depiction or encouragement. If asked about "references" in conversation: **Yes – references only** **[judgement call]** | Instructions are banned. A general chatbot may still mention alcohol if the user does. Conservative = declare references. |
| Gambling / simulated gambling | **No** | There are no gambling mechanics, loot boxes or wagers. |
| Fear / horror | **No** | Nothing in the content plan. |
| Crude humour / discrimination / hate | **No** (crude humour: mild at most) | Hate is banned by CONTENT_POLICY. |
| Users can interact or communicate with each other | **No** | There's no user-to-user feature. Chatting with the companion isn't communication with other users: it's a conversation with an AI, and its replies are AI-generated in the real-model build being rated ([APP-CONTENT-ANSWERS §1.2](APP-CONTENT-ANSWERS.md#12-draft-answers-by-area-unverified-wording)) **[UNVERIFIED how IARC treats AI chat; if the question says "chat feature" without "other users", disclose it and note it's with an AI]**. |
| Shares user-provided content with others | **No** | Reports go out only if the user chooses to email one to the developer (REPORTING.md). Nothing is published to other users. |
| Shares the user's location | **No** | There are no location permissions (PRIVACY.md Part A). |
| Unrestricted internet access (browser/search) | **No** | No browser or search. The app's own network calls are file downloads: the chat model (release build, after the user taps Download) and Piper voices. Billing, links and opt-in online speech recognition are handed to Google Play, other apps or a system service. Full list with sources below the table. |
| Digital purchases | **Yes.** A one-time in-app product unlocks the app after the trial (STORE.md decision 7). No random items. | The billing code is INAPP-only: `licensing-play/.../PlayStoreBillingClient.kt:72` and `:109` use `ProductType.INAPP`. Matches PLAY_SUBMISSION §4 and APP-CONTENT-ANSWERS §1.2. |
| AI-generated content | If asked: **Yes**. Text replies are generated by a model running on the phone (release build: Qwen2.5 1.5B via llama.cpp, `ChatSession.kt:175-178`), go through the PG-13 checks, and are reportable in-app. Rate the release build: the placeholder test build (`EchoLlmBackend`, debug only, `ChatSession.kt:144`) is never uploaded (§1.0). The keyword PG-13 filter, the self-harm and "not human" output checks, the AI notices, the age screen, the crisis card and reporting run on model replies too (docs/MODELS.md, "First-run download and wiring"); the PG-13 prompt set hasn't been run on a device against the model **[UNVERIFIED on a device]**. | No dedicated AI question is confirmed **[UNVERIFIED]**. Play's AI-generated content policy is separate: it requires in-app reporting ([answer/13985936](https://support.google.com/googleplay/android-developer/answer/13985936)) and forbids apps "primarily intended to be sexually gratifying" ([answer/14094294](https://support.google.com/googleplay/android-developer/answer/14094294)). |

**Every network use (checked on `main` @ `2f2f448`; model row re-checked at `a760f76`; line numbers in the first two rows re-checked at `cc5c809`).** The `INTERNET` permission comes from `chat/src/main/AndroidManifest.xml:9`; its comment (lines 2-7) points at this table. `ACCESS_NETWORK_STATE` (`app/src/main/AndroidManifest.xml:13`) makes no connection: it only tells the download card whether the network is metered (`app/.../chat/ChatViewModel.kt:196-199`). (Before PR #101 it said "needed ONLY by ModelDownloader", which was out of date.)

| Use | The app's own connection? | When | Source |
|---|---|---|---|
| Chat model download (Hugging Face: `huggingface.co`, 302 to its CDN `us.aws.cdn.hf.co`) | Yes | Release (on-device model) builds only, and only after the user taps **Download** on the chat card (`app/.../chat/ChatViewModel.kt:178-181` → `ChatSession.kt:204` → `ModelSetup.kt:115-147`). Never on its own (`ChatSession.kt:253`, `ModelSetup.kt:92-99`). Placeholder builds never show the card (`ModelSetup.kt:96`, `:119-122`). About 1.1 GB, HTTPS, resumable, SHA-256 checked (DATA_SAFETY.md §5) | `chat/.../llm/ModelDownloader.kt:93-101` (`HttpURLConnection`, User-Agent, Range); URL `chat/.../llm/ModelCatalog.kt:27` |
| Piper voice files (Hugging Face) and the CMUdict pronunciation dictionary (raw.githubusercontent.com) | Yes | Only after the user approves a voice download (PRIVACY.md A.7) | `voice/.../piper/VoiceDataDownloader.kt:120`; URLs `voice/.../piper/PiperVoiceCatalog.kt:75`, `:88`; callers `voice/.../android/PiperVoices.kt:28`, `voice/.../piper/PiperVoiceManager.kt:128` |
| Play Billing (unlock, restore, purchase check) | No: the Play Billing Library talks to the Play Store app, which talks to Google | `-PplayBilling=true` builds only (PRIVACY.md A.8) | `licensing-play/.../PlayStoreBillingClient.kt:50` (`startConnection`), `:72`, `:109` |
| `get_app` store link | No: opens the Play Store app, or the browser as a fallback | After the user taps Allow | `actions/.../tools/GetAppTool.kt:155-156` (`market://details`, `https://play.google.com/store/apps/details`), `:161-162` (search) |
| Online speech recognition | No: done by the phone's system recognizer, which may send audio to its provider | Only if the user turns on "Allow online speech recognition" (default off) and there is no on-device recognizer | `voice/.../VoiceSettingsRepository.kt:79` (default `false`); `voice/.../SpeechInputPolicy.kt:50`; `voice/.../android/VoiceFactory.kt:40` |
| Crisis-card web links (988lifeline.org, 988.ca, samaritans.org, findahelpline.com) | No: open in the browser | When the user taps one | `chat/.../safety/CrisisResources.kt:56`, `:69`, `:81`, `:90`; `app/.../safety/SafetyCards.kt:178` |
| Privacy policy link | No: opens in the browser | Settings › Privacy policy | `app/.../settings/PrivacyLink.kt:58`; `app/.../settings/SettingsScreen.kt:124` |
| Emailed report | No: handed to the user's email app (`mailto:`) | When the user chooses to send a report | `app/.../report/ReportSender.kt:65` |

Searched with `rg` for `HttpURLConnection`, `OkHttp`, `openConnection`, `URL(`, `Uri.parse("http`, `"https://`, `market:`, `ACTION_VIEW`, `toUri(` and `INTERNET` in non-test Kotlin and manifests. No OkHttp, WebView or other HTTP client was found. Crisis call and text buttons (`SafetyCards.kt:175`, `:177`) open the dialer or SMS app and aren't internet use.

**Expected outcome:** something like ESRB Teen / PEGI 12 / USK 12 **[UNVERIFIED; IARC calculates it]**. If the Summary comes back as Everyone/3, re-check the language and AI answers before you submit. An under-rating is the risk Play calls misrepresentation.

**Separate from IARC:** **Target audience and content** (App content) is its own form. **OPEN ([KO DECISION] C1):** 18+ only, or 13+ with a teen mode. Ko said 13+ on 2026-10-29 ("Keep the Play target audience at 13+": "Ages 13-15", "Ages 16-17", "Ages 18 and over"; Restrict Minor Access isn't offered then, and the Families policy may apply in some locales, PLAY_SUBMISSION §4). **CONFLICT:** the in-app age gate locks out under-18s; see STORE.md §6.7a. (Lead's earlier recommendation, from Lead, not Ko: "18 and over" only with Restrict Minor Access, STORE.md §6.7.) Play's age groups are "Ages 5 and under" … "Ages 13-15", "Ages 16-17", "Ages 18 and over" ([Target audience, answer/9867159](https://support.google.com/googleplay/android-developer/answer/9867159)). An 18+ audience with a Teen/PEGI 12 IARC rating is consistent: the rating describes content, while the audience is who the app is designed for.

---

## 3. Where to host the privacy-policy URL (repo is private)

What Play requires:
- "Please make sure your privacy policy is available on an active, publicly accessible and non-geofenced URL (no PDFs) and is non-editable."
- "All apps must post a privacy policy link in the designated field within Play Console, and a privacy policy link or text within the app itself."

Source: [User Data policy, answer/10144311](https://support.google.com/googleplay/android-developer/answer/10144311), already quoted in PRIVACY.md Part C. A link into the private repo fails "publicly accessible". The same URL should go in the app and in the listing (§1.4 `{{privacy_url}}`). **In-app link: done (code)**, as Settings › Privacy policy (`feature/privacy-link`). It shows once the build sets `-PprivacyPolicyUrl=https://…` (BuildConfig `PRIVACY_POLICY_URL`; https only; hidden while empty). **Pending: the real URL.**

| Option | Cost | Effort | Meets Play's rule? | Trade-offs |
|---|---|---|---|---|
| **A. GitHub Pages from a separate public repo** (e.g. `<user>.github.io/<app>-privacy`) | **$0.** "GitHub Pages is available in public repositories with GitHub Free … and in public and private repositories with GitHub Pro, GitHub Team…" ([About GitHub Pages](https://docs.github.com/en/pages/getting-started-with-github-pages/about-github-pages)) | ~15–30 min: a new public repo, one `index.md`/HTML page with the PRIVACY.md Part D text, then turn on Pages. | ✅ Public HTML, not a PDF. Not geofenced **[UNVERIFIED for every country, but Pages has no geo-blocking setting]**. Visitors can't edit it; only the repo owner can. | Shows the GitHub username in the URL. Pages logs visitor IPs for security (see GitHub's "Data collection" section on the same page). The page's edit history is public, which is good for transparency. Keeps the main repo private. |
| **B. A site on a domain Ko owns** (e.g. `{{app_name}}.app/privacy`) | Yearly domain fee, which varies by TLD. Cloudflare Registrar sells "at cost" ([Cloudflare Registrar](https://www.cloudflare.com/products/registrar/)), but **I didn't check a live price → [UNVERIFIED]**. Hosting can be $0 (point the domain at option A or similar). | ~1–2 h: buy the domain, set up DNS and HTTPS, publish the page. Email (support@ / privacy@) is extra setup and may cost more. | ✅ Same as A once it's live. The URL must stay up as long as the app is listed, so renewals matter. | The most professional option. It matches the support@/privacy@ email idea and survives a move off GitHub. But it costs money, is a renewal you can't miss, and needs the app name settled first (the domain should match it). |
| **C. Google Sites page** (or a Google Doc via "Publish to the web") | $0 with a Google account **[UNVERIFIED price page; Sites has no fee listed]** | ~15 min: pick a template, paste the text, click **Publish** ([Sites Help, answer/6372878](https://support.google.com/sites/answer/6372878)). | ✅ Public HTML if published to "anyone". Viewers can't edit. A published Doc works too but looks less polished **[UNVERIFIED that Play reviewers accept docs.google.com links; they're commonly used]**. | Ties the policy to a personal Google account. The URL is long, and the page owner's name may show. |

**Recommendation:** use **A (GitHub Pages, separate public repo) now**. It's free, fast, clearly passes the "public, active, non-geofenced, non-PDF, non-editable" rule, and keeps the code repo private. Later, if Ko buys a domain for the support@/privacy@ email, add it as a custom domain on the same Pages site. That gets B for only the cost of the domain, and the policy URL can then move to the domain. Use C only if Ko doesn't want a public GitHub repo under the account name.

**Ko picks. Nothing has been created, registered or published.**

---

## 4. Decisions for Ko (via Companion Lead)

1. Title: name only, or name + "AI Companion" (§1.2)?
2. Hosting: A, B or C (§3)?
3. Price model. This drives the IARC "digital purchases" answer (§2).
4. ~~Approve the frame-05 rework (calendar reading isn't a v1 feature) (§1.7).~~ ✅ Done in PR #30.
5. ~~Tighten CONTENT_POLICY "slightly flirty"~~ Ko kept "slightly flirty". The IARC sexuality row now declares mild suggestive themes instead (§2).
6. Re-check PRIVACY.md / DATA_SAFETY.md for the PR #21 permissions and local reminder/note files (§1.1, last row).
7. Target audience: **OPEN (C1)**: 18+ only, or 13+ with a teen mode. Ko said 13+ on 2026-10-29. Lead had proposed 18 and over only with Restrict Minor Access (§2; STORE.md §6.7). **CONFLICT** with the 18+ age gate: STORE.md §6.7a.
8. Four-companion copy and screenshots: approve the new short/full description (§1.3–1.4), the picker frame, and re-rendering Maya with clearly adult styling (§1.7). Draft roster copy and shot list: §1.9 (A now, B once all four can be picked).
