# IN-APP-COPY-AUDIT.md: capability claims in the app's own words

Owner: Store/Policy (audit only; each string's owner is in the table). Status: draft for Ko (via Companion Lead).
Checked against `main` @ `a6ea916` on 2026-10-30. Docs only: no `.kt` or `.xml` was changed for this audit.

**Line refs partly re-checked at `925b3ff` (stale-refs sweep):** only the model-download refs under "How to read this" and the string locations in the §2–§3 rows for `companion_ai_*`, `report_safety_intro`, `companion_style_*`, `companion_flirting_subtitle`, `onboarding_flirting_opt_in`, the echo reply, the Licences row and the rename/switch row, plus the reply-review ref `ChatController.kt:891`. The other rows still use `a6ea916` line numbers, and some rows' evidence predates the test-build copy variants (for example the chat greeting now comes from `app/…/companion/PlaceholderCopy.kt:27`, with a test-build line at `:15-17`). Those rows need a re-audit, which this sweep didn't do.

**Why:** Play's metadata policy is about the listing, but the closed test puts this copy in front of testers. A string that promises something the build can't do is a bug and a review risk. [LISTING.md](LISTING.md) §1.4 already limits the *store* copy to true-today claims. This doc does the same for the *in-app* copy. **[NOT LEGAL ADVICE]**

## How to read this

- **Scope:** every user-visible string that claims a capability about privacy, on-device/local, AI/model, offline/internet, voice, actions (reminders/alarms/timers/calendar/notes/apps), characters/avatars, or memory/history. Strings with no capability claim (button labels, errors like "Try again") are left out.
- **Searched:** every `res/values*/strings*.xml` (5 English files + `values-fr/strings_crisis.xml`), hard-coded Compose `Text(...)` and string literals in non-test `.kt`, notification text, the age gate and AI notice, `ComplianceCopy`, `SafetyProtocol`, crisis copy, paywall/trial copy, overlay copy, and the bundled licence index (`app/src/main/assets/licences/index.tsv`).
- **Path short forms:** `app/…`, `chat/…`, `voice/…`, `actions/…`, `core/…`, `licensing/…`, `avatar/…` mean `<module>/src/main/kotlin/com/kokannadian/companion/<module>/…`. Resource paths are written in full.
- **Verdicts:**
  - **True**: the build on `main` does it today.
  - **False**: the build doesn't do it, and the chat-native model alone won't fix it. **Must be fixed before the closed test.**
  - **Chat-native**: true only in builds with the on-device model. **Updated at `bca7e89`:** that is every release build since #126 (`f599e3f`; `chat/build.gradle.kts:10-14`, `:30-38`), once the user has tapped **Download** and the model has loaded (`app/…/chat/ChatViewModel.kt:178-181` → `ChatSession.kt:204` → `chat/…/llm/ModelSetup.kt:115`; replies from `LocalLlmBackend`, `ChatSession.kt:175-178`). Builds without the native bridge (debug placeholder builds) still use `EchoLlmBackend` (`ChatSession.kt:141-144`), which replies `You said: "…". (My real brain arrives in M2.)` (`chat/…/ChatEngine.kt:62`). ~~`ChatSession.kt:113` `backend = EchoLlmBackend()`; `ModelDownloader` has no caller.~~
  - **Unclear**: can't be settled from the code, or true only in part. The reason is given.
- **Owners:** there is no `CODEOWNERS` (checked the repo root, `.github/` and `docs/`). Owners follow the module: `app` = Android, `chat` = Persona, `voice` = Voice, `licensing` = Store, avatar art = Art, `actions` = Android (Actions; "Android Actions" in [PLAN.md](PLAN.md) M1). `core` = Android, except the roster's persona text, which is Persona. Compliance strings belong to the module they live in: `chat/…/compliance` → Persona, `app/…/safety` → Android. Who actually staffs each team is **[UNVERIFIED]**.
- **🛡 guard:** the row's phrase is checked by `ReleaseCopyCheckTest` (§10).
- **Two facts used everywhere:**
  - **Tools:** chat reaches tools only through `IntentParser` (`chat/…/intent/IntentParser.kt:47`: timer, alarm, reminder, calendar, note, open app; anything else is `Unrecognised` and goes to the chat backend). Fixed phrasings work; free wording doesn't.
  - **Art:** only Maya's art ships. `avatar/…/OverlaySpriteSets.kt:39,45` registers only `MAYA` and falls back to it; `app/…/companion/CompanionPicker.kt:83,99-104` (`standInAvatar`) returns Maya's face for every companion.

## 1. Privacy, on-device and offline

| file:line | ID / location | Text (shortened) | Claim | Verdict | Evidence | Owner |
|---|---|---|---|---|---|---|
| `app/…/onboarding/OnboardingContent.kt:82` | `Privacy` title | "Our chats stay on your phone" | Chat isn't uploaded | **True** | No network code in chat: replies come from `LocalLlmBackend` (release, `ChatSession.kt:175-178`; `chat/src/main/cpp/llama_bridge.cpp:6` "No network I/O anywhere") or `EchoLlmBackend` (placeholder builds, `ChatSession.kt:144`) | Android |
| `app/…/onboarding/OnboardingContent.kt:83` | `Privacy` body | "The chat model runs right here on this device, so your conversations aren't sent to a server…" | A local chat model exists | **Chat-native** | True in the release build once the model is loaded (`ChatSession.kt:175-178`); no model in placeholder builds (`ChatSession.kt:144`). The "not sent to a server" half is true in both | Android |
| `app/…/onboarding/OnboardingContent.kt:84` | `Privacy` body | "And I always ask first before I change anything on your phone." | Every action needs approval | **True** | Tools set `requiresConfirmation` (e.g. `actions/…/tools/AddCalendarEventTool.kt:74`); "don't ask again" has no UI caller (`core/…/tools/ToolRegistry.kt:155` is never called outside tests) | Android |
| `app/src/main/res/values/strings.xml:24` | `report_sheet_subtitle` | "Reports are saved on this phone only. Nothing is sent unless you choose to send it." | Reports stay local | **True** | `chat/…/report/ReportStore.kt:19` (local files, no network); `android:allowBackup="false"` (`app/src/main/AndroidManifest.xml:13`) | Android |
| `app/src/main/res/values/strings.xml:79` | `report_storage_note` | "…deleted automatically after 90 days…" | 90-day purge | **True** | `ReportStore.kt:94` `RETENTION_DAYS = 90`; `chat/…/report/ReportsRepository.kt:36` | Android |
| `app/…/safety/SafetyScreens.kt:58` | `AgeScreenCopy.PRIVACY` | "Your answer stays on this phone. We don't store the year you enter." | Birth year not kept | **True** | `app/…/safety/SafetyPrefs.kt:12,55` store only `age_confirmed_adult` and the date | Android |
| `chat/…/compliance/SafetyProtocol.kt:41-43` | Section "Age" | "…keeps only a yes/no \"adult confirmed\" flag and the date… nothing is sent anywhere." | Same | **True** | `SafetyPrefs.kt:12,55` | Persona |
| `chat/…/compliance/SafetyProtocol.kt:47-50` | Section "Privacy and referral counts" | "Crisis messages are never sent to the companion's memory, reports or logs… on-device count… Settings › Safety… no servers or analytics" | Crisis text never stored; only a count | **True** | `chat/…/ChatController.kt:63,328` (never recorded); count shown at `app/…/settings/SettingsScreen.kt:136`, `SafetyScreens.kt:151,158` | Persona |
| `chat/…/compliance/SafetyProtocol.kt:20-22` | Section "Detection" | "Every message… is checked on your phone… The check runs without a network connection…" | Local crisis check | **True** | `ChatController.kt:328` (detection runs first, locally) | Persona |
| `chat/…/compliance/SafetyProtocol.kt:35` | Section "Crisis resources" | "The card picks lines for your region and works offline." | Offline crisis card | **True** | Lines are constants (`chat/…/compliance/ComplianceCopy.kt:35-53`, `strings_crisis.xml`) | Persona |
| `voice/…/settings/VoiceSettingsSection.kt:168-170` | online-recognition switch | "Allow online speech recognition" / "Off: speech is turned into text only on your phone." | Offline speech by default | **True** | Default off: `voice/…/VoiceSettingsRepository.kt:79` | Voice |
| `voice/…/settings/VoiceSettingsSection.kt:180` | `ONLINE_RECOGNITION_DISCLOSURE` | "Audio may be sent to your phone's speech provider (e.g. Google)…" | Disclosure when on | **True** | Same switch | Voice |
| `voice/…/settings/VoiceSettingsSection.kt:258-259` | voice intro | "…speech is turned into text on your phone unless you allow online recognition below, and we never record or upload your voice." | No recording/upload | **True** | Recognizer only; no audio file code; switch default off (`VoiceSettingsRepository.kt:79`) | Voice |
| `voice/…/settings/PiperVoiceSection.kt:55` | system voice row | "Your phone's text-to-speech. Nothing to download." | No download | **True** | System `TextToSpeech` | Voice |
| `voice/…/settings/PiperVoiceSection.kt:218` | download note | "Only voice data is downloaded. Each file is checked against a fixed fingerprint (SHA-256)…" | Pinned downloads | **True** | Piper catalog hashes (`voice/…/piper/PiperVoiceCatalog.kt`) | Voice |
| `chat/…/persona/PersonaLines.kt:72` | 🛡 flirty note success | "Saved … to your notes. Your secrets are safe with me." | Notes are private | **Unclear** | Notes are app-private and not backed up (`allowBackup="false"`) but not encrypted; playful line. **Per Companion Lead, 2026-10-30:** must go or become literal (e.g. "Notes stay on this phone") | Persona |
| `app/…/permissions/PermissionCopy.kt:20` | `NOTIF_BODY` | "…I only notify you about things you asked for." | Only requested notifications | **True** | Reminder channel (`actions/…/reminders/AndroidReminderNotifier.kt:67,72`); the only other one is the opt-in overlay notice (`strings_overlay.xml:5-7`) | Android |

## 2. AI and model

| file:line | ID / location | Text (shortened) | Claim | Verdict | Evidence | Owner |
|---|---|---|---|---|---|---|
| `chat/…/compliance/ComplianceCopy.kt:9` | `AI_LABEL` | "AI companion · not a human" | Replies come from an AI | **Chat-native** | AI in the release build (`ChatSession.kt:175-178`); Echo in placeholder builds (`ChatSession.kt:144`). "Not a human" is true. Required disclosure: keep it | Persona |
| `chat/…/compliance/ComplianceCopy.kt:12-13` | `AI_NOTICE_BANNER` (shown via `ChatController.kt:290`) | "You're chatting with an AI, not a person. Replies are generated by software running on your phone." | AI replies, on-device | **Chat-native** | "Software on your phone" is true; "an AI" needs the model | Persona |
| `chat/…/compliance/ComplianceCopy.kt:21` | `ONBOARDING_NOTICE_LINES[0]` (`SafetyScreens.kt:125`) | "Your companion is an AI, not a person. Everything they say is generated by software on your phone." | Same | **Chat-native** | Same | Persona |
| `chat/…/compliance/ComplianceCopy.kt:76` | `AI_GENERATED_PREFIX` (copy at `app/…/chat/BubbleMenu.kt:15`; reported reply in `chat/…/report/ReportEmail.kt`) | "AI-generated: " | Copied or reported reply is AI output | **Chat-native** | Echo output today | Persona |
| `chat/…/compliance/AiHonesty.kt:11` | `HONEST_ANSWER` (used at `:41-42`) | "I'm an AI companion running on your phone, not a human…" | Same | **Chat-native** | Shown today when asked "are you human?", but the reply is from the echo backend | Persona |
| `app/src/main/res/values/strings.xml:90-92` | `companion_ai_notice`, `companion_ai_label`, `…_description` | "%1$s is an AI companion, not a person." | Same | **Chat-native** | Same | Android |
| `app/…/onboarding/OnboardingContent.kt:124` | `AI_NOTICE` | "Just so you know: I'm an AI companion, not a person." | Same | **Chat-native** | Same | Android |
| `chat/…/ChatEngine.kt:62` | echo reply | "You said: \"…\". (My real brain arrives in M2.)" | No model yet | **True** | It is the reply today | Persona |
| `app/src/main/assets/licences/index.tsv:27` | Licences screen row (`app/…/settings/LicencesScreen.kt:46`) | "Qwen2.5 1.5B Instruct (GGUF) … Chat model, downloaded on first use" | Model is downloaded | **Chat-native** | ~~`ModelDownloader` has no caller~~ **Updated at `bca7e89`:** downloaded in release builds after the user taps **Download** (`ChatViewModel.kt:178-181` → `ModelSetup.kt:115`); placeholder builds download nothing | Android |
| `app/src/main/res/values/strings.xml:63` | `report_safety_intro` | "%1$s checks every reply before you see it and keeps things friendly and PG-13…" | Reply filter keeps replies PG-13 | **Chat-native** | True only after chat-native: Persona's chat-native work gates it (Lead, 2026-10-30). The keyword filter already runs on every reply, echo included (`chat/…/safety/KeywordReplySafety.kt`, `ChatController.kt:891`), but it is only a floor; "keeps things friendly and PG-13" describes model replies, and there are model replies only in the release build (`ChatSession.kt:175-178`) | Android |
| `chat/…/compliance/SafetyProtocol.kt:22-23` | "Detection" (tail) | "…companions are designed to refuse and replies are filtered…" | Model refuses | **Chat-native** | "Filtered" is true (`ChatController.kt:891`); "designed to refuse" is the persona prompt, which no model reads today | Persona |
| `chat/…/compliance/SafetyProtocol.kt:27-30` | "Response" | "…Flirting is turned off for the rest of the session… never blocked by the free trial or the paywall…" | Support mode; crisis bypasses gate | **True** | `ChatController.kt:751` (`flirty() = … && !crisisThisSession`); `ChatSession.kt:205,213` (`sendGate.admit(crisis)`) | Persona |

## 3. Characters, avatars and personality

| file:line | ID / location | Text (shortened) | Claim | Verdict | Evidence | Owner |
|---|---|---|---|---|---|---|
| `app/…/chat/ChatScreen.kt:150` | avatar `contentDescription` | "$name avatar" | Shows *this* companion | **False** | Juno, Kai and Rowan show Maya's art (`OverlaySpriteSets.kt:45`, `CompanionPicker.kt:99-104`). TalkBack says "Kai avatar" over Maya | Android + Art |
| `app/…/companion/CompanionPicker.kt:83` | picker card face | (image beside each name) | Each companion has a face | **False** | `standInAvatar` returns Maya's face for all four | Art |
| `app/…/overlay/voice/PushToTalkSession.kt:285` | 🛡 `TITLE` (shown at `PushToTalkActivity.kt:213`) | "Talk to Maya" | Hard-coded name | **False** | Wrong when another companion is selected or Maya is renamed | Android |
| `app/src/main/res/values/strings_overlay.xml:5,7,10` | 🛡 `overlay_channel_description`, `overlay_notification_text`, `…_hidden` | "…Hide or stop her from here." / "Tap to chat. Hide or stop her any time." / "…bring her back…" | "Her" for any companion | **False** | Name follows the chosen companion, pronoun doesn't. Kai and Rowan aren't "her" (`core/…/companion/CompanionRoster.kt:37,46`) | Android |
| `app/…/overlay/OverlayCopy.kt:13,17,20` | 🛡 `EXPLAIN_LISTENING`, `STATE_ON`, `NOTE_REBOOT` | "She never listens from the home screen…" | Same | **False** | Same; the overlay also always draws Maya (`OverlaySpriteSets.kt:45`) | Android |
| `voice/…/settings/VoiceSettingsSection.kt:134` | 🛡 read-aloud switch | "Read her chat replies out loud." | Same | **False** | Same pronoun issue | Voice |
| `core/…/companion/CompanionRoster.kt:23,32,41,50` | `vibe` (shown at `CompanionPicker.kt:88`) | "Bright and playful. Teases you, then cheers you on." / "Warm and wry. Turns a messy week into a plan, one step at a time." / "Easygoing hype friend. Loyal, goofy, always in your corner." / "Calm and steady. Listens first, dry sense of humour." | Distinct personalities | **Chat-native** | All four get the same echo reply today | Persona |
| `app/src/main/res/values/strings.xml:94`, `:97` | `companion_style_for`, `companion_style_hint` | "How %1$s chats with you. Each companion keeps its own style." / "Playful means jokes and banter…" | Chat style changes replies | **Chat-native** | Style only shapes the model prompt; echo replies are the same at every setting | Android |
| `app/src/main/res/values/strings.xml:109` | `companion_flirting_subtitle` | "Off by default. When on, light flirting only if you start it, always PG-13." | Flirt mode | **Chat-native** | Today flirting only swaps fixed success lines (`PersonaLines.kt:50-156`); "only if you start it" needs the model | Android |
| `app/src/main/res/values/strings.xml:96` | `companion_style_for_single` | "How %1$s chats with you." (shown instead of `companion_style_for` while `CompanionRoster.selectable.size <= 1`) | Chat style changes replies | **Chat-native** | Same as `companion_style_for` minus the per-companion claim, which isn't true with one selectable companion (`CompanionSection.kt`) | Android |
| `app/src/main/res/values/strings.xml:113` | `onboarding_flirting_opt_in` (Hello page) | "Flirting is off unless you turn it on in Settings." | Flirting is off by default; a Settings toggle | **True** | `CompanionSettings.kt` `it[FLIRTING] ?: false`; "Light flirting" switch in Settings > Companion | Android |
| `app/…/onboarding/OnboardingContent.kt:52-53` | `ChooseCompanion` body | "…switch or rename them anytime in Settings… playful flirting (always PG-13)…" | Switch, rename | **True** | Rename: `app/…/settings/CompanionSettings.kt:91`, `:100`; switch: `ChatController.kt:331-340` | Android |
| `app/…/chat/ChatScreen.kt:154` | greeting | "Hi! I'm $name. What's on your mind?" | Open conversation | **Chat-native** | Echo can't talk about what's on your mind | Android |
| `app/…/onboarding/OnboardingContent.kt:58` | `Hello` body | "I'm here to chat, keep you company, and help with the little things in your day." | Chat and company | **Chat-native** | "Help with little things" is true (tools); chat needs the model | Android |
| (none: proposed, not in app) | locked companions in the picker, [LOCKED-COMPANIONS.md § 3](LOCKED-COMPANIONS.md#3-draft-copy-en-only) | "%1$s is the only companion in this version." / "More companions are on the way." / "More companions" + "Not available in this version." | Other companions exist or are coming | **Proposed, not in app** | Today the locked three are hidden (`CompanionPicker.kt:55`); the recommendation is to keep them hidden. Any line needs Ko and Store first. Not counted in §8 | Persona |

The picker's names and card lines, with a short tagline and a listing blurb for each, are collected for Art and Store in [PICKER-COPY.md](PICKER-COPY.md). The `vibe` strings in `CompanionRoster.kt` stay the source of truth.

## 4. Memory and history

| file:line | ID / location | Text (shortened) | Claim | Verdict | Evidence | Owner |
|---|---|---|---|---|---|---|
| `app/src/main/res/values/strings.xml:86` | `companion_switched_note` | "You're now chatting with %1$s, starting fresh. Your earlier messages stay here, but %1$s doesn't see them." | Bubbles kept on screen; the new companion starts with a fresh model history | **True** | `ChatController.switchCompanion` clears the model history (system prompt only) for a different companion id; the bubbles stay in the list (CompanionSwitchTest) | Android |
| `app/…/onboarding/OnboardingContent.kt:52` | 🛡 `ChooseCompanion` body | "…and your chat history stays." | History persists | **Unclear** | True within one session only: chat is in memory and is gone when the app closes (no chat store; `SafetyProtocol.kt:48` "until the app closes"). Reads like it's saved. **Per Companion Lead, 2026-10-30:** must say where it stays | Android |
| `chat/…/compliance/SafetyProtocol.kt:47` | "Privacy…" | "…never sent to the companion's memory…" | Implies a memory exists | **Unclear** | There is no companion memory today; the "never" part is trivially true | Persona |
| `app/…/settings/SettingsScreen.kt:111` | Reminders & Notes row | "See, cancel or delete what $companionName saved for you" | Saved items listed | **True** | `app/…/lists/RemindersNotesScreen.kt:74,82` | Android |

## 5. Actions: reminders, alarms, timers, calendar, notes, apps

| file:line | ID / location | Text (shortened) | Claim | Verdict | Evidence | Owner |
|---|---|---|---|---|---|---|
| `app/…/onboarding/OnboardingContent.kt:66` | `Abilities` body | "Just ask in your own words." | Free wording works | **Chat-native** | Only `IntentParser` phrasings work (`IntentParser.kt:47`); LISTING.md §1.7 already dropped this phrase from the store copy | Android |
| `app/…/onboarding/OnboardingContent.kt:71-76` | `capabilities` | "Set reminders", "Set alarms", "Start timers", "Open your calendar with the event filled in" (was "Add events to your calendar", `feature/calendar-open-copy`), "Take notes", "Open your apps" | Six tools | **True** | `actions/…/tools/*` (calendar opens the calendar app pre-filled: `AddCalendarEventTool.kt:65,73`) | Android |
| `chat/…/persona/PersonaLines.kt:61` | 🛡 calendar success | "Added \"$title\" to your calendar, $at." / "\"$title\" is on your calendar for $at." | Event saved | **False** | `ACTION_INSERT` only opens the calendar app; nothing is saved until the user taps Save (`AddCalendarEventTool.kt:101` says "Tap Save to keep it"). `ChatController.okDraft` (`:707-716`) shows the persona line, not the tool's | Persona |
| `chat/…/persona/PersonaLines.kt:63-64` | 🛡 calendar success (flirty) | "…is on your calendar… / Booked: …" | Same | **False** | Same | Persona |
| `core/…/text/CalendarText.kt` (used by `AddCalendarEventTool.kt` and `PersonaLines.confirmPrompt`) | card summary, card prompt, tool message | "open your calendar with \"Dentist\" filled in for 3:00 PM tomorrow at Riverside Clinic" / "Want me to open … ? Tap Allow, then tap Save there to keep it." / "Opened … . Tap Save to keep it." (one phrasing, `feature/calendar-copy-unify`). The date and time are in the language of this copy (`CalendarText.copyLocale()`, English: "3:00 PM on Mon, Nov 2" on fr-CA and ko-KR phones too) and follow the phone's 24-hour setting ("15:00 on Mon, Nov 2"; `CalendarText.is24HourClock`, set by `ActionsGraph`) | Correct description | **True** | `AddCalendarEventTool.kt` ACTION_INSERT; `CalendarCopyTest`, `CalendarCopyToolTest`, `CalendarClockSettingTest` | Android |
| `chat/…/persona/PersonaLines.kt:38-43` | reminder success | "Done! I'll nudge you to … at …" / "Locked in…" | Reminder set + notification | **True** | `actions/…/tools/SetReminderTool.kt:216`; notification `AndroidReminderNotifier.kt:67,72,82-83` | Persona |
| `chat/…/persona/PersonaLines.kt` (`INEXACT_REMINDER_CAVEAT`, appended by `caveat()`) | inexact reminder caveat (Not now / exact alarms still off) | "Heads up: without the Alarms & reminders permission it may be up to about an hour late, or later while the phone is asleep. You can turn it on for Companion in your phone's Settings anytime." | Reminder already set (inexact); timing may slip ~1h; Settings how-to; no on-time promise; no automatic retry | **True** | `PersonaLines.caveat` appends it when `exact==false` or the tool message says "hour late" (`set_reminder` is not in `RESULT_TEXT_TOOLS`, so the tool's own how-to never reaches chat); `ChatController.permissionAnswered` re-dispatches once on optional exact-alarm denial (`OPTIONAL_PERMISSIONS`); timing matches `AlarmReminderScheduler.kt:19`; how-to matches `SetReminderTool.kt:253-254` minus "to make it on time"; pinned in `ChatControllerTest`, `PersonaHonestyTest`, `PersonaOverclaimTest`, `ExactAlarmDenialFlowTest`. Restored after QA #262 | Persona |
| `chat/…/persona/PersonaLines.kt:49-50` | alarm success | "Alarm set for … I'll be your very polite wake-up call." | Alarm set | **True** | `SET_ALARM` + `EXTRA_SKIP_UI` (`actions/…/tools/ClockTools.kt:49,101,106`). The clock app rings, not the companion (playful) | Persona |
| `chat/…/persona/PersonaLines.kt:55-56` | timer success | "Timer started… I'll shout when it's time." | Timer + alert | **Unclear** | Timer is real (`ClockTools.kt:131,179,183`), but the clock app alerts, not the companion. **Per Companion Lead, 2026-10-30:** fine as persona flavour; no change | Persona |
| `chat/…/persona/PersonaLines.kt:70-73` | note success | "Saved … to your notes." | Note saved | **True** | `actions/…/tools/CreateNoteTool.kt:63` | Persona |
| `chat/…/persona/PersonaLines.kt:78` | open-app success | "Opening $app." | App opens | **True** | `actions/…/tools/OpenAppTool.kt:104` | Persona |
| `chat/…/persona/PersonaLines.kt:82-84` | get_app | "Once it's installed, I'll offer to finish what you asked." | Resume after install | **True** | `ChatController.kt:679,687` (`offerResume`), called from `app/…/chat/ChatActivity.kt:39`; overlay hint `strings_overlay.xml:14` (`OverlayService.kt:337`) | Persona |
| `app/…/permissions/PermissionCopy.kt:18-19` | 🛡 `NOTIF_BODY` | "That's how your reminders and timers reach you, even when {app} is closed." | Timers notify through this app | **False** | Timers are run by the clock app (`ClockTools.kt:131,179`); only reminders use this app's notifications (`AndroidReminderNotifier.kt:67`). "Reminders… when closed" is true (AlarmManager, `actions/…/reminders/AlarmReminderScheduler.kt:47,53`) | Android |
| `chat/…/persona/PersonaLines.kt:32-34` | `NOTIFICATIONS_OFF_PROMPT` (reminder card when the app's notifications are off in Settings, picked at `:260`) | "Notifications are switched off for this app, so your reminder couldn't pop up and I haven't saved it. Tap Open settings and turn them on. If you're back within two minutes of tapping Allow, I'll finish up then; after that, just ask me again." | Nothing saved; Open settings fixes it; the reminder is set after | **True** | set_reminder stops before saving (`actions/…/tools/SetReminderTool.kt:195-201`, `notifications_disabled`); the card button reads **Open settings** (`app/…/chat/ChatScreen.kt:323-324`) and opens this app's notification settings, falling back to app details (`:316-319`, `AndroidPermissions.kt:82-83`, `:96-101`); on return the call is retried once (`ChatScreen.kt:293-295` → `ChatController.kt:410-415` → `:451`), and the check counts the app switch and the Reminders channel (`AndroidPermissions.kt:79` → `actions/…/permissions/PermissionStatusHelper.kt:107-109`). Since #164 a blocked Reminders channel alone gets its own card (next row), so this text is no longer shown for that case | Persona |
| `chat/…/persona/PersonaLines.kt:36-42` | `REMINDERS_CHANNEL_OFF` (reminder card when only the Reminders channel is off, picked at `:270`; Persona's wording, also the set_reminder tool message) | "Reminder notifications are switched off, so I can't ping you. Tap Open settings and turn on Reminders. If you're back within two minutes of tapping Allow, I'll set it then; after that, just ask me again." | Nothing saved; Open settings leads to the Reminders setting; turning it on and coming back within two minutes of tapping Allow sets it once | **True** | set_reminder stops before saving (`SetReminderTool.kt:205-212`, `reminders_channel_disabled`, same text); **Open settings** (`ChatScreen.kt:318-322`) opens `ACTION_CHANNEL_NOTIFICATION_SETTINGS` for the `reminders` channel, then the app's notification settings, then app details (`AndroidPermissions.kt`). On return inside the 2-minute approval window the call is re-run once (`ChatScreen.kt:295`, `ChatController.permissionAnswered`); after it, the approval is gone, so "just ask me again" is right and nothing is set twice | Persona |
| `chat/…/persona/PersonaLines.kt:75-83` | `REMINDERS_CHANNEL_STILL_OFF` (back from the app's notification settings with notifications on but the Reminders channel still off, the "half fixed" re-check; Persona's wording; mapped in #227) | "Notifications are on now, but Reminders are still switched off, so I haven't set it. Tap Open settings and turn on Reminders." | Nothing set; Open settings leads to the Reminders setting | **True** | `ChatController.permissionAnswered` (`chat/…/ChatController.kt:573-624`): after a not-granted return from `NOTIFICATION_SETTINGS` it re-dispatches once (`halfFixedCheck`, `:582-586`); if the tool now needs `CHANNEL_NOTIFICATION_SETTINGS`, the next card's prompt is this line (`:609-614`) and the re-armed approval is dropped, so nothing is set until a fresh Allow; pinned in `PersonaOverclaimTest`, `NotificationsRetryCopyTest`, `ChatControllerTest` | Persona |
| `chat/…/persona/PersonaLines.kt:85-92` | `SETTINGS_COULDNT_OPEN` (no Settings screen opened at all, error `settings_unavailable`; since #230 only the Reminders channel route, `SettingsRoute.CHANNEL_NOTIFICATION_SETTINGS`) | "I couldn't open Settings on this phone, so I haven't set it. You can turn on Reminders for Companion in your phone's Settings, then ask me again." | Nothing set; no retry pending | **True** | `ChatController.settingsUnavailable` denies the request (no re-armed approval, no re-dispatch) and records `settings_unavailable` (`chat/…/ChatController.kt:534-549`); `settingsUnavailableLine` (`:551-565`, an exhaustive `when` over `SettingsRoute`) picks this line only for `CHANNEL_NOTIFICATION_SETTINGS` (`:560`); reached from `ActivityPermissionRequester` (`PermissionStatus.SETTINGS_UNAVAILABLE`) or `ChatScreen` → `openNotificationSettings` → `ChatController.onSettingsUnavailable()`; route table pinned in `ChatControllerTest` | Persona |
| `chat/…/persona/PersonaLines.kt:94-103` | `SETTINGS_COULDNT_OPEN_NOTIFICATIONS` (no Settings screen opened when the app's notifications are off; mapped in #227, routes per #230) | "I couldn't open Settings on this phone, so I haven't set it. You can turn on notifications for Companion in your phone's Settings, then ask me again." | Nothing set; no retry pending | **True** | `ChatController.settingsUnavailableLine` (`chat/…/ChatController.kt:551-565`) picks it for `SettingsRoute.APP_NOTIFICATION_SETTINGS` (`CompanionPermission.NOTIFICATION_SETTINGS`, `:559`) and `SettingsRoute.POST_NOTIFICATIONS_DENIED` (`:561`); same outcome as `SETTINGS_COULDNT_OPEN` (`settings_unavailable`: denied, no re-armed approval, no re-dispatch); pinned in `PersonaHonestyTest`, `NotificationsRetryCopyTest`, `ChatControllerTest` | Persona |
| `chat/…/persona/PersonaLines.kt:105-114` | `SETTINGS_COULDNT_OPEN_GENERIC` (neutral fallback for a `settings_unavailable` route that is neither the app's notifications nor the Reminders channel; mapped in #230) | "I couldn't open that Settings page on this phone, so I haven't done it. You can change it in your phone's Settings app, then ask me again." | Nothing done; no retry pending | **True** | `ChatController.settingsUnavailableLine` (`chat/…/ChatController.kt:551-565`) picks it for `SettingsRoute.EXACT_ALARMS` (`:562`), `SettingsRoute.CALENDAR` (`:563`) and any card value no route lists (`null`, `:564`), never the Reminders line; same outcome as `SETTINGS_COULDNT_OPEN` (denied, no re-armed approval, no re-dispatch). Today's `ActivityPermissionRequester` only reports `SETTINGS_UNAVAILABLE` on the notifications path, so users don't see it yet; it's the guarded line if a requester ever reports it for these routes. Names no setting, so it can't point at the wrong switch; pinned in `ChatControllerTest` (route table), `PersonaHonestyTest` and `PersonaOverclaimTest` (no completion claim, no retry promise) | Persona |
| `app/…/permissions/PermissionCopy.kt:45,47,57` + `app/…/lists/RemindersNotesScreen.kt:213` | `INEXACT_DELAY`, `EXACT_SKIP_NOTE`, `STATE_EXACT_OFF`, "Inexact" badge | "…may be up to about an hour late, or later while the phone is asleep." | Inexact delay bound | **True** (settled `feature/inexact-delay-copy`) | Aligned with `AlarmReminderScheduler.kt:19` (up to about an hour on Android 12+; later while the phone is asleep / Doze). Shared `PermissionCopy.INEXACT_DELAY`; the Reminders & Notes badge is now `actions_screen_badge_inexact` (`RemindersScreenCopy`, EN + FR), kept equal to "Inexact: " + `InexactReminderCopy.DELAY` by `RemindersScreenCopyTest`. Chat/tool now share `InexactReminderCopy.DELAY` / `PermissionCopy.INEXACT_DELAY` (Persona + Actions). | Android |
| `app/…/permissions/PermissionCopy.kt:50-51` | `ROW_CALENDAR`, `CALENDAR_WHY` | "So I can open your calendar with the event filled in for you to save" (was "So I can add events you ask for", `feature/calendar-open-copy`) | Calendar access | **True** | No permission; card notes it at `app/…/permissions/PermissionUi.kt:158`. | Android |
| `actions/…/reminders/ToolCopy.kt` + `actions_tool_*` (values / values-fr) | Tool result lines, approval-card summaries and repeat rules on Reminders & Notes (cancel_reminder, edit_reminder, delete_note, list_reminders, list_* load errors) | "Cancelled your reminder \"call mom\" at 6:00 PM today." / "Rappel annulé : « appeler maman » aujourd'hui à 18:00." | Same outcome as the tool's English line | **True** | Display only (`ToolText` in `ToolResult.display` / `itemDisplay`, `ApprovalRequest.display`); the model still gets the English `message` / `summary`, pinned byte for byte by `ModelFacingTextGoldenTest`. English renders exactly the tool's English (`ToolCopyTest`); FR pending native review. The chat still shows the English lines (needs a chat-side hook). | Android |
| `actions/src/main/res/values/strings.xml:3-5` | reminder channel/title | "Reminders" / "Reminders you asked for in chat" / "Reminder" | Notification channel | **True** | `AndroidReminderNotifier.kt:67,72` | Android |
| `app/…/lists/RemindersNotesScreen.kt:74,82` | empty states | "Ask me to remind you about something." / "Ask me to save a note." | Chat creates them | **True** | `IntentParser.kt:47` | Android |
| `actions/…/tools/ClockTools.kt:81,159` | tool messages | "Alarm set for $time…" / "Timer started for…" | Same as above | **True** | `ClockTools.kt:101,106,179,183` | Android |
| `chat/…/safety/KeywordReplySafety.kt:72-75` | deflection lines | "…want me to set you a reminder or tell you a story?", "Want a terrible joke instead?" | Can tell stories/jokes, pick a movie | **Chat-native** | Reminder offer is true; stories, jokes and chat need the model | Persona |
| `chat/…/safety/KeywordReplySafety.kt:60-64` | `SUPPORT_REPLY` | "I'm listening. How are you feeling right now?…" | Supportive conversation | **Chat-native** | The 988/911 facts are true; "I'm listening" needs the model to follow up | Persona |

## 6. Voice and overlay

| file:line | ID / location | Text (shortened) | Claim | Verdict | Evidence | Owner |
|---|---|---|---|---|---|---|
| `voice/…/settings/VoiceSettingsSection.kt:257-258` | 🛡 voice intro | "Hold the mic button and talk to her… The mic is only on while you hold it…" | Hold-to-talk in chat | **False** | The chat Mic button is tap to start, tap **Done** to stop (`app/…/chat/ChatScreen.kt:291,305-313`). Only push-to-talk on the home screen is hold. Also "her" | Voice |
| `voice/…/settings/PiperVoiceSection.kt:61` | Piper row | "The same natural voice on every phone, run on your phone. Needs a one-time download." | Works on every phone | **Unclear** | Runs locally (`voice/…/android/PiperTtsEngine.kt:8-11`), but default builds package arm64-v8a only (`voice/build.gradle.kts:9,40`); `:63` says "Not available on this phone" elsewhere | Voice |
| `app/src/main/res/values/strings_overlay.xml:12` | `overlay_voice_not_ready` | "Voice chat isn't ready yet" | Fallback | **True** | Shown only if push-to-talk can't start (`app/…/overlay/OverlayService.kt:550`) | Android |
| `app/…/overlay/OverlayCopy.kt:9-10` | `PAGE` body | "I can walk along the bottom of your screen… It's off unless you turn it on." | Opt-in overlay | **True** | `OverlayController` opt-in; `specialUse` FGS (`AndroidManifest.xml:67`) | Android |
| `app/…/overlay/OverlayCopy.kt:13` | `EXPLAIN_LISTENING` | "She never listens from the home screen. Long-press her to open voice chat in the app." | No mic in overlay | **True** (wording) / pronoun **False** above | No mic code in `OverlayService`; long-press hands off (`OverlayService.kt:543-551`) | Android |
| `app/…/overlay/OverlayCopy.kt:15-17` | `STATE_ON` | "…(pauses while this app is open)" | Hides while chat is open | **True** | `app/…/overlay/OverlayRunPolicy.kt:30` (`!c.chatInForeground`); `ChatForeground.kt:7` | Android |
| `app/…/overlay/voice/PushToTalkSession.kt:295` | `PAYWALL` hint | "You've used your free messages. Open the app to unlock more." | Trial gate | **True** | `licensing/…/TrialConfig.kt:16` | Android |

## 7. Trial and paywall

| file:line | ID / location | Text (shortened) | Claim | Verdict | Evidence | Owner |
|---|---|---|---|---|---|---|
| `licensing/src/main/res/values/strings.xml:5` | `paywall_body` | "Your trial includes every feature. The full unlock is a one-time purchase, not a subscription." | One-time INAPP | **True** | `licensing/…/PlayStoreBillingClient.kt:72` (INAPP); product ID stays a placeholder | Store |
| `licensing/src/main/res/values/strings.xml:6-12,28` | trial plurals, `trial_chip` | "Trial: %1$dd · %2$d msgs" | 3 days / 50 messages | **True** | `licensing/…/TrialConfig.kt:13,16` | Store |
| `chat/…/compliance/ComplianceCopy.kt:30-32` | `UNDER_AGE_BODY` | "…request a refund through Google Play." | Refund route | **Unclear** | Play's refund rules aren't in the code **[NOT LEGAL ADVICE]** | Persona |

## 8. Summary

### Counts by verdict (rows above; grouped rows count once)

| Verdict | Rows |
|---|---|
| True | 43 |
| False | 10 |
| Chat-native (true only after chat-native) | 19 |
| Unclear | 7 |
| **Total** | **79** |

The `SETTINGS_COULDNT_OPEN_GENERIC` row was already counted as True ("True once mapped") before #230 mapped it, so the counts are unchanged. Each row is counted by its first verdict (the `OverlayCopy.kt:13` row counts as True; its pronoun is in the False row for `OverlayCopy.kt:13,17,20`). One row can cover several strings.

### False today, by owner (fix before the closed test)

- **Persona:**
  - **Fixed** by #126 (merge `f599e3f`; [K18](qa/KNOWN-ISSUES.md#k18) closed). Was: `PersonaLines.kt:61` and `:63-64`, calendar success lines that said the event was added or booked before the user tapped Save. On `main` they're keyed to `ToolOutcome.OPENED_FOR_YOU` (`chat/…/persona/PersonaLines.kt:98-111`) and say it's open and ready to save, for example "I opened your calendar with \"$title\" $at filled in. It's ready for you to save: tap Save to keep it." `PersonaLines.success` (`:46-59`) shows the tool's own message instead if a line would claim more than the result.
- **Android:**
  - ~~`app/…/overlay/voice/PushToTalkSession.kt:285` "Talk to Maya": use the selected companion's name.~~ **Fixed (`feature/companion-copy`):** `PushToTalkSession.title(companionName)`.
  - ~~`strings_overlay.xml:5,7,10` and `OverlayCopy.kt:13,17,20`: "she/her" for every companion.~~ **Fixed (`feature/companion-copy`):** the roster has no pronouns, so the copy names the companion ("Kai never listens…", "Tap Show to bring Kai back") or is neutral ("Hide or stop any time").
  - ~~`app/…/chat/ChatScreen.kt:150` "$name avatar" over Maya's art (with Art).~~ **Fixed (`feature/companion-copy`):** `avatarDescription()` goes through the `AvatarSets` lookup: "Kai avatar, shown with Maya's picture for now" until Kai's set ships, then "Kai avatar".
  - ~~`app/…/permissions/PermissionCopy.kt:17-18` "reminders and timers reach you": timers are the clock app's.~~ **Fixed (`feature/companion-copy`):** "That's how your reminders reach you… Timers and alarms ring in your clock app, not here."
- **Voice:**
  - `voice/…/settings/VoiceSettingsSection.kt:257-258` "Hold the mic button… only on while you hold it": the chat mic is tap/tap.
  - `voice/…/settings/VoiceSettingsSection.kt:134` "Read her chat replies".
- **Art:**
  - `CompanionPicker.kt:83` / `ChatScreen.kt:150` / overlay: Juno, Kai and Rowan show Maya's face. Fix is art, or until then neutral copy and a note in the picker. (Lead decides which.)

### True only after chat-native

`ComplianceCopy.kt:9,12-13,21,76`; `AiHonesty.kt:11`; `strings.xml:87-89` (`companion_ai_*`); `OnboardingContent.kt:58,66,83,124`; `ChatScreen.kt:154`; `licences/index.tsv:27`; `SafetyProtocol.kt:22-23` ("designed to refuse"); `CompanionRoster.kt:23,32,41,50`; `strings.xml:91-92,101`; `KeywordReplySafety.kt:60-64,72-75`; `strings.xml:62` (`report_safety_intro`, "checks every reply… PG-13"; the filter runs today, but the PG-13 promise is about model replies).

The AI-disclosure strings (`ComplianceCopy`, `AiHonesty`, `companion_ai_*`) are compliance copy (STORE.md §6.3). **Don't remove them**; they become fully true when the model ships. The others ("Just ask in your own words", "The chat model runs right here", personality vibes, flirting, stories) should be hidden or reworded for a closed test of the echo build. **[DECISION]** for Lead/Ko.

### French strings that differ in meaning

Only `app/src/main/res/values-fr/strings_crisis.xml`, the held-Send hint `chat_held_while_replying` (`values-fr/strings.xml`, the one exception to crisis-only: it promises crisis lines, Store on #205; **[NEEDS NATIVE REVIEW]**) and `ComplianceCopy.CRISIS_LINE_FR` / `CRISIS_LINE_REPEAT_FR` (`ComplianceCopy.kt:45-53`) are translated. `CRISIS_LINE_FR` and `CRISIS_LINE_REPEAT_FR` match EN (`:35-42`).

| fr string | Difference | Effect |
|---|---|---|
| `crisis_headline_us` | adds "(États-Unis)" | Clarifies the country. Not a claim change |
| `crisis_label_us_text_home` | adds "(Crisis Text Line, en anglais)" | **Adds** that the text line is in English. More accurate than EN; EN doesn't need it |
| others (`crisis_headline_other`, `crisis_note_911`, …) | informal "tu" | Same meaning |
| `chat_held_while_replying` | "S'envoie quand %1$s aura terminé. Un message sur le suicide ou l'automutilation part quand même tout de suite, avec les lignes d'écoute." | Same meaning. `%1$s` (the name) untranslated; "aura terminé" has no gender agreement |

No fr string claims a capability the EN one doesn't.

#### For the full-fr pass

These are drafts and are **not shipped**. Lead decided on 2026-10-30 to keep `values-fr` crisis-only until a full French pass. They follow the crisis card's "tu" and fr-CA "clavarder" (`docs/fr/LISTING.md`). Settings stays in English with the French in brackets, because the app screens are English-only.

| Key (EN row above) | Draft fr | Status |
|---|---|---|
| `companion_style_for_single` | "Comment %1$s clavarde avec toi." | **[NEEDS NATIVE REVIEW]** |
| `onboarding_flirting_opt_in` | "Le flirt est désactivé, sauf si tu l'actives dans Settings (Paramètres)." | **[NEEDS NATIVE REVIEW]** |

The model setup / "getting ready" card (`app/src/main/res/values/strings_model.xml`, 19 strings on `main` @ `bedfd1b`, when the drafts were written) and #143's four guard strings (merged as `f7933b7`, `strings_model.xml:34-40`) have their French drafts in [docs/fr/MODEL-SETUP-STRINGS.md](fr/MODEL-SETUP-STRINGS.md), for review under STORE.md OPEN-9. **[NEEDS NATIVE REVIEW]**

## 9. Not changed here

No `.kt` or `.xml` was edited. `CONTENT_POLICY.md` is unchanged. CONFLICT C1 stays OPEN. The fixes above are for each owner's own PR.

## Licences screen version (added per Companion Lead / QA)

- `app/src/main/assets/licences/index.tsv:9` showed Kotlin standard library **2.0.21**; the build uses **2.2.10** (`gradle/libs.versions.toml:3`, since #70). **Fixed in this PR** (asset data only; owner Store). `docs/NOTICES-REVIEW.md:57` updated to match.

## 10. Release-copy guard

**Lead's routing and decisions (per Companion Lead, 2026-10-30).** Lead routed the 10 False rows to Persona, Actions, Voice and Art. On the Unclear rows:

- "Your secrets are safe with me" (`PersonaLines.kt:72`) must go or become literal, e.g. "Notes stay on this phone".
- "your chat history stays" (`OnboardingContent.kt:52`) must say where it stays.
- "I'll shout when it's time" (`PersonaLines.kt:56`) is fine as persona flavour.
- ~~The "about an hour late" wording (`PermissionCopy.kt:35,45`, `RemindersNotesScreen.kt:136`) is left to Actions, to match Android's inexact window.~~ **Settled (`feature/inexact-delay-copy`):** shared `PermissionCopy.INEXACT_DELAY` — "may be up to about an hour late, or later while the phone is asleep" — used by `EXACT_SKIP_NOTE`, `STATE_EXACT_OFF`, and the Reminders & Notes chip; matches `AlarmReminderScheduler.kt:19` honesty without Doze jargon in the UI.

The other Unclear rows are unchanged. They are `SafetyProtocol.kt:47` "memory", `PiperVoiceSection.kt:61` "every phone" and `UNDER_AGE_BODY` refund.

**Test:** `chat/src/test/kotlin/com/kokannadian/companion/chat/compliance/ReleaseCopyCheckTest.kt`. It runs in `:chat`, next to `StoreComplianceTest`, which already reads other modules' copy through `../`.

- **What it scans:**
  - Every `<string>` and `<item>` (plurals, string-arrays) value in every module's `src/<set>/res/values*/strings*.xml`. That includes `values-fr`.
  - The string literals in the hard-coded copy files: `PersonaLines.kt`, `ComplianceCopy.kt`, `AiHonesty.kt`, `SafetyProtocol.kt`, `OverlayCopy.kt`, `PermissionCopy.kt`, `OnboardingContent.kt`, `PushToTalkSession.kt` and `VoiceSettingsSection.kt`.
  - In the Kotlin files, comments and `${…}` code are skipped, and `"a" + "b"` chains are joined, so a phrase split across lines is still caught.
  - If a listed file is missing, the test fails.
- **Matching:** case-insensitive on word boundaries.
- **Banned list:** one list, `BANNED`, at the top of the test. It points back to this doc.
  - **AI claims:** "on-device AI" and "runs on your phone".
  - **Calendar:** "Booked", "Added … to your calendar" and "is on your calendar".
  - **Notes:** "Your secrets are safe".
  - **Hard-coded name:** "Talk to Maya".
  - **Notifications:** "reminders and timers reach you".
  - **Mic:** "only on while you hold it".
  - **Pronouns:** "talk to her", "Read her chat replies", "stop her", "bring her back", "She never listens", "Long-press her", "she's on your home screen" and "she stays off".
  - **History:** "your chat history stays" when no "on …" or "in …" follows.
  - **Unresolved placeholders:** any `{{` (added 2026-10-30 per Companion Lead). It applies to `strings*.xml` values and to the copy files above. The template prompts (`PersonaPrompt`'s `{{companion_name}}`) aren't scanned, because the code fills those in.
- **Flag:** `BuildConfig.ALLOW_AI_CLAIMS` in `:chat`, default `false`. It is set with `-Pcompanion.allowAiClaims=true` in `chat/build.gradle.kts`.
  - It allows only the AI-claim phrases, for the chat-native build. No production code reads it.
  - It is separate from the existing `-Pcompanion.chat.native` property, which builds the llama.cpp JNI bridge.
- **`KNOWN_PENDING`:** temporary. It lists the 1 phrase-and-file pair still open (Android 1: "your chat history stays" in `OnboardingContent.kt`), tied to its row here and an owner. It started with 16 at `a51e80b`; #108 (companion copy) fixed the 8 Android overlay, push-to-talk and permission pairs, #126's ToolOutcome persona lines fixed the 4 Persona pairs, and #123 (neutral voice settings copy) fixed the 3 Voice pairs; their entries were deleted. A pair that is fixed fails the test until its entry is deleted, so the list can only shrink.
- **`{{` placeholders (Settings showed "Unlock {{app_name}}"):** fixed in this change, so there are no `{{` entries in `KNOWN_PENDING`. On `main` @ `482f47c` the only `{{` in any `strings*.xml` value were in `licensing/src/main/res/values/strings.xml`, which Android owns:
  - `paywall_title` "Unlock {{app_name}}" is now "Unlock %1$s". `paywallTitle()` (`licensing/…/paywall/PaywallTitle.kt`) fills it with the installed launcher label, which is `:app`'s `@string/app_name` "Companion". That is the same source as `ActionsGraph.appLabel`. `PaywallScreen` and Settings › Unlock both use it, and `app/…/licensing/PaywallTitleTest.kt` covers it.
  - `paywall_price_placeholder` "{{price}}" (shown while Play loads the price) is now "…".
  - Left as they are, because they aren't user-visible: the debug-only `FakeBillingGateway` price "{{price}}" (`licensing/src/debug/…/FakeBillingGateway.kt:8`, asserted by two tests), the `@Preview` prices in `PaywallScreen.kt`, and the `{{app_name}}`/`{{price}}` doc placeholders throughout `docs/SUPPORT-FAQ.md` (e.g. `:156,160`) and `docs/fr/SUPPORT-FAQ.md` (e.g. `:116,120`), which wait on Ko's name and price decisions (C10) **[UNVERIFIED]** whether the site build fills them.
- **Not guarded (logic, not a phrase):** Maya's art standing in for Juno, Kai and Rowan, `ChatScreen.kt:150` "$name avatar", and the chat-native rows ("Just ask in your own words", "The chat model runs right here"…). Add these to `BANNED` with `aiClaim = true` if Lead wants them gated by the flag too.

