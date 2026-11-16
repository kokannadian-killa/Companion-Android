# Privacy policy (draft for Google Play) + build audit

Status: **DRAFT**, not legal advice. First written 2026-10-29 against `main` @ `e75ca0b`. **Re-audited 2026-10-29 against `main` @ `5ded447`, then updated for `a40f76c` (PR #26, voice: on-device-only STT by default; §A.3 and §1)**. `5ded447` adds PR #21 (`:actions`: reminders, alarms, timers, calendar, notes, open app). The merged release manifest was rebuilt for this re-audit; see A.6 for the delta. PR #25 (avatar art) and PR #26 (voice) change no manifest, Gradle file or dependency (`git diff 5ded447 a40f76c -- '*AndroidManifest.xml' '*.gradle.kts' gradle/` is empty), so the merged manifest is unchanged at `a40f76c`. **2026-10-29 addendum (base `a83473e`):** A.7 and Part B §1, §2, §5, §6, §8 now cover PR #37's optional Piper voice downloads, read from its branch @ `747042a`; the rest of Part A was not re-audited for this change. **2026-10-29 addendum 2 (base `dd752be`):** reminders, notes, notifications and exact alarms re-checked against the code after PR #43 (`b8eefea`, onboarding permissions); the merged release manifest was rebuilt at `dd752be` (`./gradlew --max-workers=2 :app:processReleaseMainManifest`): same permissions as before, still no `USE_EXACT_ALARM`, no foreground service, `targetSdkVersion="36"` (PR #47). Updated: A.1, A.4, A.6, Part B §1, §5, §6, Part C items 4–6 and 11.

**2026-10-29 post-merge re-check (`main` @ `b75c47b`; PR #37 merged as `f81fc0f`, PR #40 as `c81c9b4`):** A.2, A.4 and A.7 re-read against #37's code on `main` (URLs, pins, SHA-256 checks, dialog text, storage, removal, User-Agent, licences screen), and A.4, Part B §1–§3, §6 and Part C against #40's report code (storage, 200 cap, 90-day on-device auto-delete, email intent). The `[PENDING #37]` label is retired. Mismatches fixed: the User-Agent is now generic (`CompanionApp/<version>`), saved reports **are** auto-deleted after 90 days on the phone, voice downloads are in `main`, and the licences screen exists. **Voice re-check (same base; PR #26 `a40f76c`, #34 `1387265`, #37):** A.3, Part B §1 (mic and spoken replies), §5 and Part C items 2, 3 and 10 updated. The chat mic is tap-to-start / tap-Done (not press-and-hold), `RECORD_AUDIO` is requested on the first Mic tap, and spoken replies are on by default.

**2026-10-29 addendum (branch `feature/privacy-link`, merged with `main` @ `393f423`):** A.5 now reflects the backup and data-extraction rules in `main` (commit `8c9134c`), and the in-app privacy-policy link exists (Settings › Privacy policy, shown once a real URL is set).

**2026-10-29 overlay re-check (`main` @ `13d319c`; PR #56 merged as `6222ec6`):** A.1 (overlay permissions and service), A.4 (overlay preference, voice settings), new A.8 (overlay and the `play`/`direct` flavors), Part B §1 and §5, and Part C items 5, 11 and 12. Merged `playRelease` and `directRelease` manifests rebuilt.

**2026-10-29 safety re-check (`main` @ `be2f783`; PR #59):** A.4 (the new `safety` preferences and crisis-message handling) and Part B §1, §6 and §7 (age screen; the App is now 18+).

**2026-10-29 flavors/billing re-check (`main` @ `b7672ee`; #62 `9fe75d6`, #69):** A.8 only. `directRelease` is disabled, so release is always `play`; Play Billing (#69) is merged but opt-in. Part B unchanged.

Placeholders to fill before publishing:

| Placeholder | Value |
|---|---|
| `{{app_name}}` | Final app name (STORE.md §2.2) |
| `{{developer_name}}` | The developer name exactly as shown on the Play listing |
| `{{contact_email}}` | Must equal `REPORT_EMAIL` and the Play contact email (REPORTING.md §6) |
| `{{effective_date}}` | Date the policy goes live |

Labels:
- **[FUTURE – not in current build]** marks anything the code on `main` doesn't do yet. Before publishing, remove each label once the feature ships, or remove the paragraph if it doesn't.
- **[UNVERIFIED]** marks anything we couldn't confirm from code or a primary source.

---

## Part A: What the current build actually does (audit, `main` @ 5ded447)

### A.1 Manifests

Source manifests:
- `app/src/main/AndroidManifest.xml`: `allowBackup="false"`. **Since PR #56 (`6222ec6`)** it declares `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` and the overlay service (A.8); before that it had no permissions. **At `dd752be` it has three activities:** the launcher `.app.MainActivity`; `.app.permissions.PermissionsActivity` (PR #43; `exported=true` with `APPLICATION_PREFERENCES` and `NOTIFICATION_PREFERENCES` intent filters, so Android's App info and the app's notification settings can open it; it shows only this app's Notifications and Alarms & reminders state); and `.app.chat.ChatActivity` (`exported=false`). **Re-checked at `32a8ca3`:** it also declares `.app.overlay.voice.PushToTalkActivity` (PR #55; `exported=false`, `singleTop`, own task, excluded from recents, reached only by this package's `com.kokannadian.companion.action.PUSH_TO_TALK` intent from the overlay long-press, #62). The old `PushToTalkService`, `MicForeground` and `MicPermissionActivity` code, never declared, was **deleted in #64** (`54aab2d`; "Deletions approved by Ko").
- `chat/src/main/AndroidManifest.xml`: `INTERNET`. The comment points at LISTING.md's "Every network use" table; ~~its "when it's wired up, ModelDownloader" is out of date since #126 (A.2). Comment only; not changed here.~~ Updated at `bca7e89`: it now says ModelDownloader runs only in native (release) builds after the Download tap (A.2).
- `voice/src/main/AndroidManifest.xml`: `RECORD_AUDIO`, plus `<queries>` for `android.speech.RecognitionService` and `android.intent.action.TTS_SERVICE`.
- `actions/src/main/AndroidManifest.xml` (**new in PR #21**): `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `com.android.alarm.permission.SET_ALARM`, a `<queries>` entry for launcher apps (MAIN/LAUNCHER), and three non-exported receivers (A.6; two until the Snooze / Done receiver was added).
- `:core`, `:avatar`, `:licensing` have no manifest.

**The merged manifest** was first produced with `./gradlew :app:processReleaseMainManifest :app:processDebugMainManifest` (JDK 17, AGP 8.7.3) at `e75ca0b`. It was **rebuilt at `5ded447`** with `./gradlew --max-workers=2 :app:processReleaseMainManifest` (output `app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml`, 2026-10-29 20:22 MDT). Debug and release are identical apart from build-only values, except that debug builds also have `androidx.compose.ui.tooling.PreviewActivity` (row below). **Re-checked 2026-10-31 against `main` @ `f4f0ad1`** with `aapt2 dump xmltree --file AndroidManifest.xml` on the `playDebug` APK from `scripts/verify.sh` and on QA's `66de8ab` candidate APK (same components, permissions and intent filters), and against the `playRelease` merged manifest. That check added the missing components and actions below. It contains:

| Entry | Comes from | Notes |
|---|---|---|
| `uses-permission POST_NOTIFICATIONS` | `:actions` (PR #21) | Runtime permission on Android 13+. Only to show reminder notifications (A.6) |
| `uses-permission SCHEDULE_EXACT_ALARM` | `:actions` (PR #21) | "Alarms & reminders" special access, user-granted. **Not `USE_EXACT_ALARM`**: it isn't declared in any source manifest or in the merged manifest (re-checked at `dd752be`). The string appears only in a manifest comment saying so, in `app/.../chat/AndroidPermissions.kt` (routes it to the same settings page) and in `chat/.../persona/PersonaLines.kt` (wording) (A.6) |
| `uses-permission RECEIVE_BOOT_COMPLETED` | `:actions` (PR #21) | Re-arms saved reminders after a reboot (A.6) |
| `uses-permission com.android.alarm.permission.SET_ALARM` | `:actions` (PR #21) | Normal permission needed to hand an alarm or timer to the clock app (A.6) |
| `queries` for MAIN/LAUNCHER intents | `:actions` (PR #21) | Lets `open_app` see apps that have a home-screen icon, and `get_app` (#71) check whether one app is installed. **Not** `QUERY_ALL_PACKAGES`; #71 added no permission or `<queries>` entry (merged `playRelease` manifest at `32a8ca3`; `NoInstallPermissionsTest` also rules out `REQUEST_INSTALL_PACKAGES`) |
| `activity .app.MainActivity` (`exported=true`; MAIN/LAUNCHER) | `:app` (`app/src/main/AndroidManifest.xml:25-34`) | The launcher screen. Exported only because Android requires it for the home-screen icon |
| `activity .app.permissions.PermissionsActivity` (`exported=true`; APPLICATION_PREFERENCES/DEFAULT, MAIN/NOTIFICATION_PREFERENCES) | `:app` (`app/src/main/AndroidManifest.xml:38-50`) | The app's permissions screen, which Android's app-info and notification settings can open. Shows settings only; returns no data |
| `activity .app.lists.RemindersNotesActivity` (`exported=false`) and `activity .app.chat.ChatActivity` (`exported=false`) | `:app` (`app/src/main/AndroidManifest.xml:53-55`, `:59-61`) | Settings › Reminders & Notes, and the in-app chat the overlay opens. In-app only |
| `activity .app.overlay.voice.PushToTalkActivity` (`exported=false`; `com.kokannadian.companion.action.PUSH_TO_TALK`/DEFAULT) | `:app` (PR #55; `app/src/main/AndroidManifest.xml:79-90`) | The push-to-talk screen the overlay long-press opens (A.8). Uses the existing `RECORD_AUDIO`, only while visible and held; no service records |
| `receiver .reminders.ReminderReceiver` (`exported=false`), `receiver .reminders.ReminderActionReceiver` (`exported=false`, no intent filter) and `receiver .reminders.RescheduleReceiver` (`exported=false`; BOOT_COMPLETED, MY_PACKAGE_REPLACED, SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED, TIME_SET, TIMEZONE_CHANGED) | `:actions` (PR #21; `actions/src/main/AndroidManifest.xml:24-26`, `:29-31`, `:33-44`) | Fire reminders; handle the reminder notification's Snooze 10 min / Done buttons, reached only through the app's own immutable PendingIntents (`actions/.../reminders/Receivers.kt:22-27`); re-arm reminders after reboot, app update, an exact-alarm access change, or a manual clock or time-zone change, so repeating reminders keep their local time (`Receivers.kt:94-96`). No permission is needed for TIME_SET / TIMEZONE_CHANGED |
| `provider .ActionsStartup` (`exported=false`) | `:actions` | Re-arms saved reminders and re-checks exact-alarm access on each process start (`ActionsGraph.ensureStarted`). Serves no data |
| `uses-permission INTERNET` | `:chat` | Used by the optional Piper voice downloads (PR #37, A.7). **#126:** `ModelDownloader` is now called, but only in builds with the native bridge and only after the user taps Download on the chat model prompt (docs/MODELS.md). Every release build has the native bridge (`chat/build.gradle.kts:10-14`, `:30-38`), so every Play build can make this download (re-checked at `a760f76`, A.2) |
| `uses-permission ACCESS_NETWORK_STATE` | `:app` (#126) | Normal (install-time) permission. Only to tell whether the network is metered, so the model download prompt can recommend Wi-Fi. Reads nothing about the user |
| `uses-permission RECORD_AUDIO` | `:voice` | Requested on the first Mic tap or from Settings › Voice (PR #34, A.3) |
| `uses-permission SYSTEM_ALERT_WINDOW` | `:app` (PR #56) | "Display over other apps". Special access the user grants on Android's own page, only after turning on the overlay switch (A.8) |
| `uses-permission FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | `:app` (PR #56) | For the overlay service only (A.8) |
| `service .app.overlay.OverlayService` (`exported=false`, `foregroundServiceType="specialUse"`, subtype `floating_companion_overlay`) | `:app` (PR #56) | Started only from the app, never at boot; `START_NOT_STICKY`. The only foreground service; no `microphone` type (A.8) |
| `queries` for the RecognitionService and TTS_SERVICE intents | `:voice` | Package visibility for the system speech services |
| `permission` + `uses-permission` `…DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (signature) | androidx.core | Internal, signature-level. Not a user-facing permission |
| `provider androidx.startup.InitializationProvider` (emoji2, lifecycle-process, profileinstaller initializers), `exported=false` | androidx | No network code of its own |
| `receiver androidx.profileinstaller.ProfileInstallReceiver` (`exported=true`, guarded by `android.permission.DUMP`; INSTALL_PROFILE, SKIP_FILE, SAVE_PROFILE, BENCHMARK_OPERATION) | androidx.profileinstaller | Only adb or the system can trigger it (DUMP). It handles ART profiles, not user data |
| `activity androidx.compose.ui.tooling.PreviewActivity` (`exported=true`), **debug builds only** | androidx.compose.ui:ui-tooling (`debugImplementation`, `app/build.gradle.kts:471`) | Compose's preview tool. Not in the `playRelease` merged manifest, so not in store builds ([KNOWN-ISSUES K27](qa/KNOWN-ISSUES.md#k27)) |
| `application allowBackup="false"`, `dataExtractionRules="@xml/data_extraction_rules"`, `fullBackupContent="@xml/backup_rules"`, `extractNativeLibs="false"` | `:app` / AGP | Every data domain is excluded from cloud backup and device transfer (A.5; added in `8c9134c`, after this table was first written) |

The `releaseRuntimeClasspath` dependency tree has only AndroidX, Compose, Kotlin/kotlinx, okio (used by DataStore) and Guava `listenablefuture`. That's the default build, without billing. There are **no analytics, crash-reporting, ads or attribution SDKs** in any build. **The production build is the Play Billing build** (`-PplayBilling=true`, required by [PLAY_SUBMISSION §7](PLAY_SUBMISSION.md) item 0), and it **does** contain Google libraries: the Play Billing Library 9.1.0 and, through it, the Play services libraries `play-services-base`, `-basement`, `-tasks`, `-location` and `-places-placereport`, Google Data Transport and `firebase-encoders` ([NOTICES-REVIEW.md](NOTICES-REVIEW.md):136; A.8, Billing). None of them is Firebase Analytics or Crashlytics. What the Billing Library itself sends stays **[UNVERIFIED]** (A.8; [DATA_SAFETY §9.1](DATA_SAFETY.md#91-play-billing-315-licensing-licensing-play)). Re-checked at `5ded447`: still the same groups. PR #21 added only `org.json:json` as a **test-only** dependency (`testImplementation`), plus a `consumer-rules.pro` with no rules.

### A.2 Network

- The repo has two pieces of network code: `chat/.../llm/ModelDownloader.kt` (the chat model) and `voice/.../piper/VoiceDataDownloader.kt` (optional Piper voices, A.7). Both are plain `HttpURLConnection` GETs that follow redirects, send a generic `User-Agent` plus `Range` when resuming, and verify the file's SHA-256.
- Its one URL is `ModelCatalog.QWEN2_5_1_5B_Q4_K_M.url`: `https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/91cad51…/qwen2.5-1.5b-instruct-q4_k_m.gguf` (about 1.1 GB, Apache-2.0).
- On 2026-10-29, and again on 2026-10-30 07:31 UTC-6, a `curl -I` of that URL returned **HTTP 302 to `us.aws.cdn.hf.co`**, Hugging Face's CDN (a signed link with `user_id=public`; details in [DATA_SAFETY.md §5](DATA_SAFETY.md)). The CDN host may vary by region **[UNVERIFIED]**.
- **Who calls `ModelDownloader` (updated at `a760f76`; this replaced "nothing calls it", true up to `b75c47b`):** only `ModelSetup.download`, from the user's **Download** tap on the chat card (`app/.../chat/ChatViewModel.kt:178-181` → `ChatSession.kt:204` → `chat/.../llm/ModelSetup.kt:114-147`; line refs re-checked at `925b3ff`). App start never downloads (`ModelSetup.kt:24`, `:92-101`; `ChatSession.kt:253`). Only builds with the native bridge offer it (`ChatSession.kt:173`), and every release build has it (`chat/build.gradle.kts:10-14`, `:30-38`). Debug "placeholder" builds use `EchoLlmBackend` and never download (`ChatSession.kt:144`; `ModelSetup.kt:96`, `:119-122`). Wi-Fi is recommended, not required (`ModelSetupCard.kt:88-98`). Once the model is loaded, replies come from `LocalLlmBackend` → llama.cpp via JNI, with no network code (`chat/src/main/cpp/llama_bridge.cpp:6-15`; DATA_SAFETY.md §5).
- What a host sees on a download: the device's IP address, the request URL, the `User-Agent` and the TLS handshake. Since PR #37 both downloaders replace Android's default `Dalvik/2.1.0 (Linux; U; Android <version>; <device model> Build/<id>)` with a generic one: `ModelDownloader.userAgent(versionName)` and `DownloadUserAgent.of(versionName)` give `CompanionApp/<versionName>` (sanitised, at most 40 chars; `CompanionApp/unknown` if there is no version). `ModelDownloader`'s default constructor passes no version, but the app's caller passes `BuildConfig.VERSION_NAME` (`ChatSession.kt:174`; `versionName` is `<base>+<git sha>`, `app/build.gradle.kts:127`), so it sends e.g. `CompanionApp/0.0.1+a760f76`, the same for every install of a build. No device model, Android version, cookies, account, chat text or identifiers are sent.
- Hugging Face's own policy: [huggingface.co/privacy](https://huggingface.co/privacy) (effective 2023-03-28) lists an IP address as personal information it may process.
- **Runtime hosts on `main`:** **Hugging Face** (model and voices) and **raw.githubusercontent.com** (GitHub, the CMUdict pronunciation dictionary for Piper voices). Voice downloads happen only after the user approves them (A.7).
- **Not the app's own connections, but they reach the network:** Play Billing via the Play Store app (A.8, `-PplayBilling=true` builds only); `get_app` opening the Play Store or browser (`actions/.../tools/GetAppTool.kt:155-162`); crisis-card and privacy-policy links opening the browser; emailed reports through the user's email app; opt-in online speech recognition by the system recognizer (A.3). Full table with sources: [LISTING.md §2](LISTING.md), "Every network use".

### A.3 Speech-to-text and text-to-speech

`AndroidRecognizerEngine` (`:voice`):
- Prefers `SpeechRecognizer.createOnDeviceSpeechRecognizer` (Android 12+, when `isOnDeviceRecognitionAvailable`).
- **On-device only by default (PR #26, `main` @ `a40f76c`).** The **device's default system recognition service** (`SpeechRecognizer.createSpeechRecognizer`, with `EXTRA_PREFER_OFFLINE = true`) is used only when the user has turned on **"Allow online speech recognition"** in Voice settings. That's `VoiceSettings.allowOnlineRecognition`, stored in the `voice_settings` DataStore under the key `allow_online_recognition`, **default `false`**. The engine takes it as `AndroidRecognizerEngine(context, allowOnline: () -> Boolean = { false })`, and `VoiceFactory` passes the live setting.
- Routing is in `SpeechInputPolicy.kt` (`chooseSpeechInputRoute`): use the on-device recognizer whenever there is one; use the online route only if `allowOnline` is true **and** there's no on-device recognizer. The engine also retries once on the system recognizer when the on-device one lacks the language pack, but **only if `allowOnline()` is true**. If the user turns the setting off, an existing system recognizer is destroyed before the next listen.
- With the setting off and no on-device recognizer, the mic is unavailable and Maya says so (`MicUnavailableReason.ONLINE_RECOGNITION_OFF`: "Typing works just as well! Or you can allow online speech recognition in Voice settings."). Nothing is sent.
- When the setting is on, the system service belongs to the phone's speech provider, often Google's speech services **[UNVERIFIED per device]**. It **may send audio to that provider under its own terms**, even though our code never transmits audio. The switch shows this disclosure when on: "Audio may be sent to your phone's speech provider (e.g. Google) to turn it into text." (`ONLINE_RECOGNITION_DISCLOSURE`); when off: "Off: speech is turned into text only on your phone."
- There's **no cloud STT of our own** and no third-party STT SDK.

`AndroidTtsEngine`:
- Uses the system `TextToSpeech` engine.
- The voice picker excludes voices with `isNetworkConnectionRequired`. But the engine's *default* voice (restored by "default") isn't filtered, so it could be a network voice on some devices **[UNVERIFIED]**.

**Both are wired into the chat UI (PR #34, merged as `1387265`; re-checked at `main` @ `b75c47b`).**
- `ChatViewModel` builds a `VoiceController` with `VoiceFactory.create(…)` and binds it to the saved voice settings (`bindSettings`). `ChatVoiceBridge` sends each finished transcript as a chat message and reads each new, finished reply aloud with `sayReply`. It closes with the screen's ViewModel (`onCleared` → `close()` cancels the recognizer and stops speech).
- **Mic: tap to start, tap Done to finish.** `ChatScreen`'s `MicButton` shows **"Mic"**, or **"Done"** while listening. A tap calls `toggleMic()`. From idle it starts one listening session (`startListening`); while listening it calls `finishListening()` → `SpeechRecognizer.stopListening()`, and the recognizer delivers the final transcript. One transcript per session; blank results send nothing. It isn't press-and-hold in chat; the hold-style `startPushToTalk`/`stopPushToTalk` belong to the overlay's `OverlayVoice`, which isn't wired yet.
- **Auto-stop:** the app adds **no timeout of its own** and sets no silence-length extras (only `LANGUAGE_MODEL_FREE_FORM`, `PARTIAL_RESULTS`, `MAX_RESULTS = 1`, `PREFER_OFFLINE`). The session also ends when the system recognizer returns a result after its own end-of-speech detection, or an error. `ERROR_NO_MATCH`/`ERROR_SPEECH_TIMEOUT` count as "nothing heard", so nothing is sent. How long the recognizer waits is up to it **[UNVERIFIED per device]**. Turning online recognition off mid-session cancels an online session. Opening the mic stops any reply being spoken (barge-in).
- **`RECORD_AUDIO` runtime prompt: now requested, only on demand.** When the permission is missing the mic state is `NEEDS_PERMISSION`, and a **Mic tap** launches the system prompt (`ActivityResultContracts.RequestPermission`); granting starts listening at once. It can also be requested from the mic card in Settings › Voice (`onRequestMic`), which offers the app's Android settings page when it was denied permanently. It isn't requested at start-up or in onboarding (`:app/onboarding` and `permissions` have no mic request).
- **Settings › Voice** shows the mic card and the "Allow online speech recognition" switch only when the phone has a recognizer (`ui.canListen`).
- **Spoken replies: on by default.** `VoiceSettings.speakReplies` defaults to `true` (DataStore key `speak_replies`), so once the TTS engine has started, each new reply is read aloud unless the user turns **Speak replies** off. Replies already on screen when the screen opens aren't read. The engine is `SYSTEM` by default (`TextToSpeech`); a downloaded Piper voice is used only if the user picks it, and `RoutingTtsEngine` falls back to the system engine when Piper can't speak.
- `docs/VOICE.md` says "our app has no INTERNET permission". That holds for `:voice`, but the **merged app does have INTERNET** (from `:chat`).

### A.4 Storage on the device

| What | Where | In current build? |
|---|---|---|
| Onboarding done flag | `SharedPreferences("onboarding")`, `MODE_PRIVATE` | Yes |
| Voice settings (rate, pitch, voice name, etc.) | Preferences DataStore `voice_settings` (`VoiceSettingsDataStore.kt`) | **Yes** (Settings › Voice, PR #34; re-checked at `13d319c`) |
| Chat messages | **In memory only** (`ChatController.messages`, held by the process-wide `ChatSession`). Lost when the app process ends | Yes. **Persistent chat history is [FUTURE – not in current build]** |
| Downloaded model | `ModelDownloader` writes `<dir>/<file>.part`, checks size and SHA-256, then renames it (`ModelDownloader.kt:33-64`) | `<dir>` is `noBackupFilesDir/models` (`ChatSession.kt:170`): app-private, not backed up. Release builds only, after the Download tap (A.2). No in-app delete: `ModelSetup.unload()` keeps the file (`ModelSetup.kt:149-155`); Clear storage or uninstall removes it |
| Saved reports (`ChatReport`, PR #40) | `filesDir/reports/<id>.json` (app-private, excluded from backup), one file per report: id, created time, category, optional note (≤500 chars), the reply, the user's previous message (unless unticked), safety verdict, model id, app version, and when an email or share app was opened. At most **200** (`ReportStore.MAX_REPORTS`): at the cap, saving is refused and nothing old is dropped. **Auto-delete after 90 days** (`ReportStore.RETENTION_DAYS`): `ReportsRepository` deletes reports whose `createdAtMillis` is more than 90 days before now, when the chat session starts (first app use after the process starts) and before each save. It uses the phone's clock; damaged files with no readable date are kept. Also Delete, Delete all, Clear storage, uninstall | **Yes** (REPORTING.md) |
| Reminders (`set_reminder`) | `filesDir/companion_reminders.json` (app-private): id, reminder text, trigger time, repeat (none/daily/weekly), created time. Written atomically (temp file + rename). One-off reminders are removed after they fire; repeating ones are moved to the next time | **Yes.** Typed requests ("remind me in 10 minutes to stretch") go through `IntentParser` (`chat/.../intent/IntentParser.kt`) in `ChatController.draftFor`, before the echo backend (since PR #24). `set_reminder` runs only after **Allow** on a card. "What are my reminders?" runs `list_reminders` (read-only, no card); "cancel the … reminder" runs `cancel_reminder` after Allow |
| Notes (`create_note`) | `filesDir/companion_notes.json` (app-private): id, optional title, body, created time | **Yes**, the same way: `create_note` after Allow; `list_notes` ("show my notes") is read-only. **No delete:** `NoteStore` has only `add` and `all` |
| Exact-alarm bookkeeping | `SharedPreferences("companion_actions")`: two booleans (`exact_alarm_prompted`, `exact_alarm_last_known`) | **Yes** on Android 12+: `ActionsGraph.ensureStarted()` (from `ActionsStartup` at process start) runs `ExactAccessWatcher.check()` and records the access state |
| Overlay switch (PR #56) | `SharedPreferences("overlay")`: `enabled_v1` (the "Show {companion} on your home screen" choice) and `pending_grant` (waiting for "Display over other apps") (`OverlayPrefs`) | **Yes**. Off by default. Nothing about the screen or other apps is stored |
| Permission-prompt bookkeeping (PR #43) | `SharedPreferences("permission_requests")`: one boolean, `notifications_asked` (`ActivityPermissionRequester`), so the app knows whether Android's notification dialog can still appear | **Yes** |
| Safety flags (PR #59, checked at `be2f783`) | `SharedPreferences("safety")` (`app/.../safety/SafetyPrefs.kt`), app-private and excluded from backup and device transfer: `age_confirmed_adult` (boolean) + `age_confirmed_on` (ISO date), or `age_under_18_locked` (boolean). The **birth year typed on the age screen is never stored** (`AgeGate.record`; the field is plain Compose state). Also `onboarding_notice_acknowledged` (boolean), `last_activity_at` and `ai_notice_last_shown_at` (two wall-clock timestamps for the AI-notice timing, no text), and `crisis_referrals_shown` (a number: how many crisis cards were shown, no content or times) | **Yes**. None of it leaves the device: there's no network code in `app/.../safety/` or `chat/.../compliance/`, and none of it goes into reports. Tapping a button on the crisis card hands a phone number or URL to the dialer, messages app or browser (`ACTION_DIAL`/`SENDTO`/`VIEW`), and only when the user taps |
| Flagged crisis messages (PR #59) | **In memory only**, on screen until the app process ends, marked `sensitive`: kept out of the model history, report context and recent-turns window (`ChatController.crisisTurn`) | Yes |
| Alarms and timers (`set_alarm`, `start_timer`) | Not stored by us. Handed to the phone's clock app (`AlarmClock.ACTION_SET_ALARM` / `ACTION_SET_TIMER`), which keeps them | **Yes**, via `IntentParser`, after Allow |
| Calendar events (`add_calendar_event`) | Not stored by us. Opens the calendar app's "new event" screen pre-filled (`ACTION_INSERT`); the user saves it there. No calendar permission is declared | **Yes**, via `IntentParser`, after Allow |
| Get-app remembered request (PR #71, checked at `32a8ca3`) | `SharedPreferences("companion_get_app")`, key `pending_resume` (`actions/.../apps/PendingResume.kt`), app-private and excluded from backup and device transfer: the tool name and arguments of the request that needed a missing app (`open_app`, `set_alarm`, `start_timer` or `add_calendar_event`; e.g. an alarm label or a calendar event's title and details, up to 4,000 characters), the app's name and package, and when it was saved | **Yes**, only after **Allow** on a `get_app` card opened the Play Store. Dropped once Maya offers to finish the request (on a new card), or when found to be older than 30 minutes (`GetApp.RESUME_TTL_MILLIS`; checked when a chat screen opens). Never sent |
| Piper voice data (optional) | `noBackupFilesDir/piper/<voiceId>/{model.onnx, tokens.txt, .installed}` and `noBackupFilesDir/piper/shared/lexicon.txt` (app-private), plus `*.part` files while downloading and `shared/cmudict.dict` until it's converted. Voice data only; no user content (A.7) | **Yes**, once the user downloads a voice (PR #37) |

### A.5 Backup

Checked against `main` @ `393f423` (`app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/data_extraction_rules.xml`, `app/src/main/res/xml/backup_rules.xml`; added in `8c9134c`). Three layers, all saying "nothing":

| Setting | Applies to | What it excludes |
|---|---|---|
| `android:allowBackup="false"` | All versions | Turns off Auto Backup to Google Drive. On Android 11 and lower it also turns off device-to-device (D2D) transfer |
| `android:dataExtractionRules="@xml/data_extraction_rules"` | Android 12+ (API 31+) | **`<cloud-backup>` and `<device-transfer>` both exclude every domain** with `path="."`: `root`, `file`, `database`, `sharedpref`, `external`, and the device-protected `device_root`, `device_file`, `device_database`, `device_sharedpref` |
| `android:fullBackupContent="@xml/backup_rules"` | Android 11 and lower (minSdk 26–30) | The same nine domains, all excluded |

Why D2D needs the second layer: for apps targeting Android 12+, "on devices from some device manufacturers, specifying `android:allowBackup="false"` does disable backups to Google Drive, but doesn't disable D2D transfers", and "To specify rules for D2D transfers, you must use the new configuration" (`<device-transfer>` in `dataExtractionRules`) ([Android 12 behaviour changes › Backup and restore](https://developer.android.com/about/versions/12/behavior-changes-12)). When `dataExtractionRules` is set, `fullBackupContent` is ignored on Android 12+ (same page).

So **nothing the app stores is included in cloud backup or in a system D2D transfer**. That covers chats (when persisted), settings DataStores, onboarding and alarm SharedPreferences, reminder and note files, saved reports (`filesDir/reports`, PR #40) and downloaded model or voice files. `noBackupFilesDir` and the cache are never backed up anyway.

Caveats:
- **[UNVERIFIED]** whether every manufacturer's own transfer tool (one that doesn't use Android's backup framework, e.g. a root or adb-level copy) honours these rules. That's outside what an app can control.
- `adb backup`: for apps targeting Android 12+, app data is already excluded unless the app is debuggable (same page, "ADB backup restriction"). Debug builds are debuggable, so a developer can still pull debug-build data over adb.

The privacy policy can therefore say both "no cloud backup" and "not copied to a new phone by Android's transfer".

### A.6 Re-audit: what PR #21 added (`e75ca0b` → `5ded447`)

`git diff --stat e75ca0b 5ded447` shows 36 files. Apart from PRIVACY.md/DATA_SAFETY.md themselves (PR #22), everything is in `:actions` (manifest, sources, tests, `strings.xml`, `consumer-rules.pro`), `docs/actions-spec.md`, and one test-only library in `gradle/libs.versions.toml`. **No change to `:app`, `:chat`, `:voice`, the network code, or the release dependency tree.**

**Permissions, in plain words:**

| Permission | What it's for | When it's asked | Reachable now? |
|---|---|---|---|
| `POST_NOTIFICATIONS` | Show the reminder as a notification when it's due. The only other notification is the opt-in overlay's foreground-service notice (Show/Hide, Stop) **when notifications are allowed** (if refused, Android shows none: `OverlayService.kt:307`, [K11](qa/KNOWN-ISSUES.md#k11)) | Android 13+: runtime prompt. `SetReminderTool` returns `needsPermission` and schedules nothing until it's granted | **Yes, since PR #43 (`b8eefea`).** `ActivityPermissionRequester` (`app/.../permissions/ActivityPermissionRequester.kt`) shows the system dialog from: the skippable onboarding page "Can I send you notifications?" (Android 13+, only if not already allowed: `OnboardingContent.pagesFor`); **Allow** on the chat card when `set_reminder` returns `needsPermission`; and `PermissionsActivity`. If the dialog can't appear any more (denied twice) or notifications are off for the app, it opens the app's notification settings instead |
| `SCHEDULE_EXACT_ALARM` | Make a reminder go off on the minute. Without it, reminders use an inexact alarm (`setAndAllowWhileIdle`) and may be up to about an hour late, or later while the phone is asleep | Android 12+: special access ("Alarms & reminders"), asked **once**; after that the reminder is set anyway, exact if allowed. On Android 14+ it's **denied by default** for new installs ([Android 14 change](https://developer.android.com/about/versions/14/changes/schedule-exact-alarms)) | **Yes, since PR #43.** `ActivityPermissionRequester` opens `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` for this package (App info as a fallback) and re-checks `canScheduleExactAlarms()` when the user comes back. It's reached from the skippable onboarding page "Let reminders fire on time" (Android 12+, only if not already allowed), from **Allow** on the chat card (first reminder without access, once: `SetReminderTool`, `ExactAlarmPromptMemory`), and from `PermissionsActivity` |
| `RECEIVE_BOOT_COMPLETED` | Android forgets alarms on reboot, so the app re-arms saved reminders from the local file after a restart (and after an app update) | Normal permission, granted at install | **Yes**: `RescheduleReceiver` runs after each boot. It reads the local reminder file and re-arms what's in it, nothing else. No network |
| `com.android.alarm.permission.SET_ALARM` | Required to ask the phone's clock app to set an alarm or start a timer | Normal permission, granted at install | **Yes**, via chat (`set_alarm`, `start_timer`) |

**Exact-alarm policy check.** Play's Exact Alarm policy: "USE_EXACT_ALARM is a restricted permission and apps must only declare this permission if their core functionality supports the need for an exact alarm. Apps that request this restricted permission are subject to review, and those that do not meet the acceptable use case criteria will be disallowed from publishing on Google Play." The acceptable cases are "an alarm or timer app" or "a calendar app that shows event notifications"; otherwise "consider using SCHEDULE_EXACT_ALARM permission instead. It provides the same functionality but access must be granted by the user." ([Permissions and APIs that Access Sensitive Information › Exact Alarm, answer/16558241](https://support.google.com/googleplay/android-developer/answer/16558241?hl=en), fetched 2026-10-29). A companion app isn't an alarm or calendar app, so this matches STORE.md §1.1 and decision 4: **`SCHEDULE_EXACT_ALARM` with an inexact fallback**.
- Result: the merged manifest declares **`SCHEDULE_EXACT_ALARM` only**. `USE_EXACT_ALARM` isn't declared (re-checked in the merged manifest at `dd752be`); in the source it appears only in a manifest comment saying so, in `AndroidPermissions.kt` and in `PersonaLines.kt` (A.1). ✅ **No code issue here.**
- The code follows Android's guidance: it checks `canScheduleExactAlarms()`, falls back to inexact, and listens for `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`.

**Other things the app touches (on-device only):**
- `open_app` lists apps with a home-screen icon (`queryIntentActivities` for MAIN/LAUNCHER) to match a name. The list is used in memory and isn't stored or sent. If no app matches, Maya offers its Play Store page on a card (`get_app`, #71). Only after **Allow** it opens `market://details?id=<package>` (or a Play Store search for the name when the package isn't known), or the same page on `play.google.com` in the browser if there's no Play Store app. That page is then handled by Google under its own terms. Checking whether that one app got installed uses `getLaunchIntentForPackage` through the same launcher `<queries>`. The interrupted request is remembered for up to 30 minutes (A.4).
- Reminder notifications show the reminder text. **Since PR #43** they use `VISIBILITY_PRIVATE` with a public version whose only text is the title "Reminder" (`actions/.../reminders/AndroidReminderNotifier.kt`, `buildNotification`). Android documents that with `VISIBILITY_PRIVATE` *"only basic information, such as the notification's icon and the content title, shows on the lock screen. The notification's full content doesn't show"*, and that *"the user always has ultimate control over whether their notifications are visible on the lock screen"* ([Create a notification › lock screen](https://developer.android.com/develop/ui/views/notifications/build-notification), fetched 2026-10-29). **[UNVERIFIED on a device]**

**Deleting reminders and notes:**
- **Reminders:** listed and cancelled from the chat (`list_reminders`, and `cancel_reminder` after Allow, which calls `ReminderEngine.cancel()`), reached through `IntentParser`. There's no reminders screen.
- **Notes:** listed from the chat (`list_notes`), but **not deletable in the App**: `NoteStore` has no delete and there's no delete tool. **[FUTURE – not in current build]**
- Everything is also removed by **Settings › Apps › {{app_name}} › Storage › Clear storage**, or by uninstalling.
- **Uninstall removes them.** They're in app-specific internal storage: "When the user uninstalls your app, the files saved in app-specific storage are removed." ([App-specific storage](https://developer.android.com/training/data-storage/app-specific)). Cloud backup is off and every domain is excluded from cloud backup and D2D transfer (A.5), so they don't come back on reinstall or move to a new phone through Android's backup or transfer.

### A.7 Piper voice downloads (PR #37, merged as `f81fc0f`)

First read from PR #37's branch @ `747042a`; **re-checked against `main` @ `b75c47b` on 2026-10-29**. URLs, pins, sizes, hashes, the approval dialog text, storage paths and removal match. Changed since the branch read: the downloader now sends a generic User-Agent, and the in-app licences screen exists (both below). If any of this changes, update this section and Part B §1, §2, §6, §8.

**Hosts and URLs** (`voice/.../piper/PiperVoiceCatalog.kt`). Only voices whose licence is clear and commercial-use OK are offered (`offered()` filters out non-commercial and unclear ones). All files are pinned to a commit and a size and SHA-256:

| File | URL (pinned) | Size | SHA-256 |
|---|---|---|---|
| Kristin (US) `model.onnx` | `https://huggingface.co/csukuangfj/vits-piper-en_US-kristin-medium/resolve/6fdc68249ba2b1b41c1c42ec74341d1599e2c96e/en_US-kristin-medium.onnx` | 63,531,507 B | `f9a5c375…` |
| LJSpeech (US) `model.onnx` | `https://huggingface.co/csukuangfj/vits-piper-en_US-ljspeech-high/resolve/6356d891ee71f4bed94a2b44ec29c010c39c0733/en_US-ljspeech-high.onnx` | 114,199,139 B | `fea8faae…` |
| Cori (GB) `model.onnx` | `https://huggingface.co/csukuangfj/vits-piper-en_GB-cori-high/resolve/37f6efb503f5dc22de01bad04c9a118a99111096/en_GB-cori-high.onnx` | 114,219,480 B | `006bb4db…` |
| John (US) `model.onnx` | `https://huggingface.co/csukuangfj/vits-piper-en_US-john-medium/resolve/adfff0e2951b85fafe20b582a8961a956ba926bd/en_US-john-medium.onnx` | 63,531,507 B | `7ab60237…` |
| Norman (US) `model.onnx` | `https://huggingface.co/csukuangfj/vits-piper-en_US-norman-medium/resolve/96632d35050997005e69857cbdf5352ed329bb45/en_US-norman-medium.onnx` | 63,531,507 B | `fa06b6b8…` |
| `tokens.txt` (each voice, same repo and revision) | `https://huggingface.co/csukuangfj/vits-piper-<voice>/resolve/<revision>/tokens.txt` | 940 B | `ef3a7e4a…` |
| CMUdict (shared, once) | `https://raw.githubusercontent.com/cmusphinx/cmudict/74790861f652b15e4ac49015a90074ad62a27690/cmudict.dict` | 3,618,488 B | `81917843c7f44ce2b094ac63873c2c7a4cf802040792c455ba3ca406891c3d22` |

Redirects, checked with `curl -sI` on 2026-10-29:
- The `.onnx` URLs return **302 to `us.aws.cdn.hf.co`** (Hugging Face's CDN, `xet-bridge-us/…`). The CDN host may vary by region **[UNVERIFIED]**.
- `tokens.txt` returns **307 to `huggingface.co/api/resolve-cache/…`** (still Hugging Face).
- `raw.githubusercontent.com` returns **200** directly (GitHub), `content-length: 3618488` (re-checked 2026-10-29 for this update, along with the Kristin `.onnx` 302 to `us.aws.cdn.hf.co`).

So the hosts a phone talks to are **huggingface.co, Hugging Face's CDN (`*.hf.co`), and raw.githubusercontent.com**.

**What is sent** (`VoiceDataDownloader`): a plain `HttpURLConnection` GET with `instanceFollowRedirects = true` (15 s connect and 30 s read timeouts). Headers it sets: **`User-Agent: CompanionApp/<versionName>`** (`DownloadUserAgent.of`, the app's `versionName` from `PackageManager`, sanitised, at most 40 chars, else `CompanionApp/unknown`), replacing Android's default `Dalvik/…` string that names the device model and Android build; and `Range` when resuming. No cookies, account, chat text, settings or identifiers are sent. Whether a redirect hop or the platform adds other headers was not checked on a device **[UNVERIFIED]**. Each host also sees the IP address, the URL, the time and the TLS handshake.
- Hugging Face's policy ([huggingface.co/privacy](https://huggingface.co/privacy)) says it records "your IP address" and "information about your device: type, model, version, operating system, browser".
- GitHub's [General Privacy Statement](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement) lists "Service Usage Information", including "IP address, device information", the "date and time of requests", "device type … operating system and application version", and says GitHub may infer a general location from the IP.

**What the user sees first** (Settings › Voice › "Piper voice": "The same natural voice on every phone, run on your phone. Needs a one-time download."):
- Each voice card has a **Download** (or **Resume download**) button. Nothing downloads until it's tapped.
- Tapping it opens a dialog, **"Download <name>?"**, showing the voice, the size, **"Source:"** (the Hugging Face repo page, plus `github.com/cmusphinx/cmudict` when the dictionary is still needed), **"License:"**, and: "Only voice data is downloaded. Each file is checked against a fixed fingerprint (SHA-256) and deleted if it doesn't match." Buttons: **Download** / **Not now**.
- The approval is enforced in code, not just in the UI: the downloader only accepts a single-use `ApprovedDownload` created by the dialog's Download button.

**Integrity:** each file is written to `<name>.part`, then its size and SHA-256 are checked against the pin. On a mismatch the file is deleted. A file without a pin is refused. On the user's **Cancel**, that voice's partial files are deleted (PR #61, below); after a network or verification failure they're kept so **Try again** can resume (with `Range`).

**Storage** (`PiperVoices.kt`, `PiperVoiceManager.kt`): `noBackupFilesDir/piper/<voiceId>/` (`model.onnx`, `tokens.txt`, `.installed` marker holding the model's SHA-256) and `noBackupFilesDir/piper/shared/lexicon.txt`. `cmudict.dict` is downloaded into `shared/` only while `lexicon.txt` is missing, converted to `lexicon.txt`, and then deleted. `noBackupFilesDir` is app-private and excluded from Auto Backup ([`Context.getNoBackupFilesDir`](https://developer.android.com/reference/android/content/Context#getNoBackupFilesDir())); whether a manufacturer D2D transfer copies it is **[UNVERIFIED]** (A.5). It's voice data only, with no user content.

**Deleting:** each installed voice has **Remove**. It asks first ("This deletes the downloaded voice (X MB) from your phone. Your other settings stay. You can download it again later.", **Remove** / **Keep**), cancels any running download for it, then deletes `piper/<voiceId>/`. The shared `piper/shared/` folder is deleted when no other voice is on disk. **Clear storage** and **uninstall** also remove everything (app-specific storage). Gap: **Remove** shows only for an *installed* voice, so a cancelled or failed partial download (up to ~114 MB of public voice data) has no in-app delete; it goes on resume, Clear storage or uninstall (reported, not fixed here).

**Not runtime downloads:** the sherpa-onnx AAR is fetched from GitHub at **build** time and ships inside the APK. `:voice` declares no `INTERNET` permission of its own; the app already has it from `:chat`.

**Licences** (checked upstream 2026-10-29):
- **Voices: public domain.** The model cards at the pinned csukuangfj revisions and the upstream [rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices) cards say "License: public domain" under "## Dataset". The trainer's page, [brycebeattie.com/files/tts](https://brycebeattie.com/files/tts/), lists "License: public domain" for Kristin, Cori and LJSpeech high, and for John and Norman (male roster voices, added 2026-10-31; John is fine-tuned from Kristin, Norman trained from scratch, both on LibriVox recordings). Kristin and Cori are trained from scratch on LibriVox recordings; LJSpeech on the LJ Speech dataset.
  - [LJ Speech](https://keithito.com/LJ-Speech-Dataset/): "public domain in the US (and most likely other countries as well). There are no restrictions on its use."
  - [LibriVox](https://librivox.org/pages/public-domain/): "all our recordings are public domain in the USA, but not necessarily in other countries". Public-domain status **outside the US is [UNVERIFIED]**.
  - The csukuangfj repos carry no HF licence tag; `rhasspy/piper-voices` is tagged MIT, which covers the repo, not the dataset statement.
  - Minor: the ljspeech-high card says "1000 epochs on medium quality settings" (the csukuangfj card even says "Quality: medium"), while Bryce's page says high was 2000 epochs on high settings. Licence unaffected.
- **CMUdict: BSD-style (2-clause).** [`LICENSE` at the pinned commit](https://github.com/cmusphinx/cmudict/blob/74790861f652b15e4ac49015a90074ad62a27690/LICENSE): "Copyright (C) 1993-2015 Carnegie Mellon University". Redistribution in binary form must reproduce the copyright notice, conditions and disclaimer in the documentation or other materials. The app downloads it, converts it and keeps it, so the notice must be shown in-app. **Done:** Settings › About › Open-source licences lists `cmudict` (`app/src/main/assets/licences/index.tsv`, full text in `texts/cmudict.txt`) and the offered voices (`piper-voices`, five since `feature/roster-voices` added John and Norman, `texts/piper-voices.txt`); `LicenceNoticesTest` fails if an offered voice or CMUdict has no row.
- `LICENSE-NOTES.md` on `main` has the rows from PR #37: sherpa-onnx, ONNX Runtime, Eigen, CMUdict, the offered voices (John and Norman added for the roster), `tokens.txt` and the not-offered voices, with the same pins as `PiperVoiceCatalog`.

### A.8 Floating overlay and distribution flavors (PR #56, `6222ec6`; checked at `13d319c`; flavors and billing re-checked at `b7672ee`)

**Overlay** (`app/src/main/kotlin/com/kokannadian/companion/app/overlay/`):
- **Opt-in, off by default.** The switch "Show {companion} on your home screen" is on an onboarding page and in `PermissionsActivity` (Settings › Permissions). **Stop** (notification, menu or ×) also turns the switch off and saves that, so the companion stays off until the user turns it back on. Turning it on without the permission opens `Settings.ACTION_MANAGE_OVERLAY_PERMISSION` for this package; the choice is finished on the next resume (`OverlayController`).
- **What it does.** `OverlayService` (a `specialUse` foreground service) draws the companion in small `TYPE_APPLICATION_OVERLAY` windows (not focusable) over other apps. When notifications are allowed, an ongoing notification offers Hide/Show and Stop; if they are refused, Android shows none (`OverlayService.kt:307`; [KNOWN-ISSUES K11](qa/KNOWN-ISSUES.md#k11), Ko's decision) — double-tap Hide/Stop (`OverlayService.kt:808`, `:833-834`) or drag onto × still works. It registers non-exported receivers only for screen off/on, unlock and Battery Saver changes, to hide the companion or slow it down. It never starts at boot and holds no wakelock.
- **What it doesn't do.** No network, no screen reading, no accessibility service, and no microphone. A long-press (450 ms, no approval card pending) always starts the app's own push-to-talk activity (`OverlayHooks.ACTION_PUSH_TO_TALK` = `com.kokannadian.companion.action.PUSH_TO_TALK`, this package only, `FLAG_ACTIVITY_NEW_TASK`; the screen is Companion Voice's `PushToTalkActivity`, PR #55), which records only while visible and held. **At `32a8ca3`:** that screen checks the age screen, AI notice and onboarding before any mic use, and shows crisis cards as cards without speaking them (#66); the old never-declared mic service code is deleted (#64). `OverlayHooks.voice`, if set, only gets start/end/cancel for mood and UI. If nothing resolves the companion says "Voice chat isn't ready yet". The service itself never records. No `microphone` FGS type is declared. The switch's explanation says "{companion} never listens from the home screen. Long-press {companion} to open voice chat in the app." (the companion's name, e.g. "Maya never listens…") (Part C item 12, resolved).
- **Stored:** only the `overlay` preferences (A.4).

**Flavors** (`app/build.gradle.kts`): `play` (default) and `direct`.
- **Today they differ only in name.** Both set `OVERLAY_ENABLED = true`; neither has its own manifest (since #69, `playRelease` has its own source directory, only for the billing gateway; see Billing below); runtime dependencies come from `playReleaseRuntimeClasspath` for both. The merged `playRelease` and `directRelease` manifests, rebuilt at `13d319c` with `./gradlew --max-workers=2 :app:processPlayReleaseMainManifest :app:processDirectReleaseMainManifest`, were identical.
- **Only `playRelease` exists now (since #62, `9fe75d6`):** `directRelease` is disabled in `androidComponents.beforeVariants` (`app/build.gradle.kts`) until `direct` actually differs, so `assembleRelease`/`bundleRelease` build `play` only. `directDebug` still builds (its unit tests are switched off; the `play` tests stand for both).
- **Billing:** **by default** `playRelease` (the only release build) uses `UnavailableBillingGateway` and contains no Play Billing Library. **The build that ships to production is the billing build** (`-PplayBilling=true`, PLAY_SUBMISSION §7 item 0), so the Play Billing Library and the Play services libraries it pulls in (:69) are in production; debug builds of both flavors use the in-app `FakeBillingGateway` and contain no Play Billing Library either. **Since #69 (merged as `b7672ee`), opt-in:** a `playRelease` built with `-PplayBilling=true` links `:licensing-play` (Play Billing Library 9.1.0, `com.android.billingclient:billing`) and uses `PlayBillingGateway`. `direct` gets no billing wiring (there's no direct release build). With it, the merged `playRelease` manifest gains `com.android.vending.BILLING`, `<queries>` for Play's billing service, the library's `ProxyBillingActivity`/`ProxyBillingActivityV2` (not exported), and Google Data Transport's scheduler service/receiver (checked with `processPlayReleaseManifest -PplayBilling=true`). `ACCESS_NETWORK_STATE` is no longer billing-only: every build declares it since #126 (`app/src/main/AndroidManifest.xml:13`; A.1).
  - **What the app keeps:** the purchase token and order state are only held in memory while a purchase is checked or acknowledged; two things are stored on the device, in the app-private `licensing` DataStore (not backed up): the "unlocked" flag (`full_unlock_owned`) and the time the store last confirmed the purchase (`full_unlock_verified_at_consumed_ms`, measured on the trial clock) (`licensing/src/main/kotlin/com/kokannadian/companion/licensing/TrialEntitlementRepository.kt:82-83`; A.4). No token, order ID or price is stored. **Lapse without a store check:** if the store hasn't confirmed the purchase for **14 days (proposed, pending Ko**; `OfflineGrace.kt:26`, [KO-OPEN-DECISIONS](KO-OPEN-DECISIONS.md)), the unlock lapses back to the trial rules until the store confirms it again; nothing is deleted. Nothing about the purchase is sent to us; there is no server-side verification.
  - **What the library may send:** the Play Billing Library talks to the Play Store app on the phone, and it pulls in Google Data Transport (`transport-backend-cct`), which is a logging transport. What, if anything, the library itself logs to Google is **[UNVERIFIED]**; check before answering Data safety ([DATA_SAFETY.md](DATA_SAFETY.md) Financial info row) and before keeping Part B §4's "No third-party SDKs that collect data".
- **INTERNET:** no difference. Both declare it (from `:chat`).
- **Install source:** no difference. Nothing checks the installer (no `getInstallSourceInfo` call) **[UNVERIFIED beyond a code search]**.
- **Release is always `play`:** Gradle enforces it since #62, because `directRelease` is disabled (above); `isDefault = true` on `play` only picks the IDE's default variant. CI uploads the debug APKs of both flavors (`.github/workflows/android.yml`: `app/build/outputs/apk/*/debug/*.apk`); README points testers at `apk/play/debug/app-play-debug.apk`.

---

## Part B: Privacy policy (publishable text)

> Host this at a public, non-geofenced HTML URL (no PDF). Link it in Play Console and in the app. **The in-app link is built** (Settings › Privacy policy, `feature/privacy-link`): the row appears once a real https URL is set with `-PprivacyPolicyUrl=…` (BuildConfig `PRIVACY_POLICY_URL`, empty by default, so the row is hidden). **Pending: the real URL** (LISTING.md §3).

# {{app_name}} Privacy Policy

**Effective date:** {{effective_date}}
**Developer:** {{developer_name}}
**Contact:** {{contact_email}}

This Privacy Policy explains how {{app_name}} (the "App"), published on Google Play by {{developer_name}} ("we", "us"), handles your information. In short, the App is built to work on your phone. **We have no accounts, no analytics, no ads and no tracking, and your chats are not sent to us or to any AI server.**

## 1. Information the App handles, and where it stays

**Chats with the character.**
- Replies are generated by an AI model that runs **on your device**. The model is downloaded once, when you tap **Download** (§2). Until then, your companion can't reply to messages. [Note: test copies marked "Test build" have no AI model; their replies come from a placeholder that repeats your message.]
- Your messages and the character's replies aren't sent to us or to any server to produce replies.
- Chat history is stored only in the App's private storage on your device. [FUTURE – not in current build: the current build keeps chats in memory only, and they're cleared when the App closes.]

**Settings.** Small preferences, such as onboarding completed, voice speed or voice choice, whether you've allowed on-time alarms, whether the App has already asked you about notifications, and whether you've turned on the character on your home screen, are stored only on your device.

**Safety and age (on your device only).** Before your first chat the App asks for your birth year. It uses the year once to check that you're 18 or over and **doesn't store it**. It keeps only a yes/no "adult confirmed" flag and the date you answered, or, if you're under 18, a flag that keeps the chat locked. It also keeps when it last showed you the "You're chatting with an AI" notice and when you last chatted (two times, no text), and a count of how many times it has shown you crisis lines (a number, no messages or times). If you mention suicide, self-harm or an eating disorder, that message stays on your screen only until the App closes and isn't used for replies or reports. None of this is sent to us or anyone else. If you tap a crisis line on the card, the App opens your phone, messages or browser app with that number or website filled in.

**Character on your home screen (optional, off by default).** If you turn on the switch to show your companion on your home screen, the App shows the character in a small window over other apps, using Android's "Display over other apps" permission, which you grant on Android's own settings page. When notifications are on, a notification lets you hide or stop it. If notifications are off, Android doesn't show that notification; you can still double-tap your companion to hide or stop it, or drag it onto the ×. It can't see or read your screen or other apps, doesn't use the microphone, and sends nothing anywhere.

**Reminders and notes.**
- You ask in the chat, for example "remind me in 10 minutes to stretch". Nothing is saved until you tap **Allow** on the card that shows what will happen.
- When you ask for a reminder or a note, the App saves it **only on your device**, in its private storage: the text you asked for, the time, whether it repeats, and when you created it.
- They're never sent to us or anyone else.
- A one-off reminder is deleted from the App's storage after it goes off.
- When a reminder is due, the App shows its text in a notification. On the lock screen the App asks Android to show only "Reminder", not your text; the text shows once you unlock. Your phone's lock-screen settings decide whether notifications appear there at all.

**Alarms, timers, calendar events and opening apps.** Each one happens only after you tap **Allow** in the chat.
- Alarms and timers are passed to your phone's **clock app**, which keeps them. The App doesn't store them.
- For a calendar event, the App opens your **calendar app's** "new event" screen, filled in. Nothing is saved until you save it there. The App can't read your calendar.
- To open an app by name, the App looks at the list of apps on your home screen, on your device only. It doesn't store or send that list. If the app isn't installed, the App can offer to open its **Google Play** page, and does so only if you tap Allow; Google handles that page under its own terms. The App never installs apps itself. If you were in the middle of a request (for example setting an alarm), the App keeps that request on your phone for up to 30 minutes so it can offer to finish it once the app is installed. It asks you again first, and doesn't send it anywhere.

**Microphone (tap to talk, only when you ask).**
- The App uses the microphone **only after you tap the Mic button** in the chat. It listens for one message: tap **Done** when you've finished, or your phone's speech recognizer stops by itself when you stop talking or if it hears nothing. What you said is then sent as a chat message. The App doesn't listen in the background.
- The first time you tap **Mic** (or the microphone option in **Settings › Voice**), Android asks you for microphone permission. If you say no, typing still works.
- By default, speech is converted to text **only on your phone**, using its **on-device** speech recognizer. If your phone doesn't have one, push-to-talk is unavailable and you can type instead. Nothing is sent anywhere.
- **Optional: "Allow online speech recognition"** (Voice settings, **off by default**). Only if you turn this on, and your phone has no on-device recognizer (or it doesn't support your language), the App uses your phone's **default system speech recognition service** (on many phones that's Google's speech service). That service is provided by your phone's maker or Google, not by us, and it may send your audio to its own servers under its own privacy policy. You can turn the setting off at any time.
- We don't receive, store or transmit your voice recordings. The App keeps only the resulting text, as part of your chat.

**Spoken replies.** Replies are **read aloud by default**; you can turn this off with **Speak replies** in **Settings › Voice**. They're spoken by your phone's built-in text-to-speech engine, or by a downloaded voice if you choose one. In the voice list the App offers only voices that the engine reports as working without a network connection. If you leave the voice on the default, your phone's text-to-speech settings decide which voice is used, and that engine is provided by your phone's maker or Google under its own terms.
- **Optional downloadable voices ("Piper voice").** You can choose to download a natural-sounding voice that runs **on your device**. Your replies are turned into speech on the device; no text or audio is sent anywhere. The download is described in §2.

**Buying the unlock.** If you buy the full unlock, the purchase is made through **Google Play**: Google shows the payment screen and handles your payment details under its own terms and privacy policy (https://policies.google.com/privacy). We don't receive your card or payment details. The App asks Google Play on your phone whether you've bought the unlock, confirms the purchase with Google Play, and keeps only two things on your device: a yes/no "unlocked" flag and the time Google Play last confirmed your purchase. If the App can't check with Google Play for 14 days [OPEN for Ko: 14 days is proposed, not decided] (for example, because your phone is offline), the unlock pauses and the free-trial limits apply again until Google Play confirms your purchase. Your purchase isn't lost. It doesn't send your purchase to us.

## 2. Downloads (model and voice files)

- **The AI chat model** (Qwen2.5 1.5B Instruct, about 1.1 GB, Apache-2.0 licence) is downloaded once, **only when you tap Download** on the card in the chat, which shows its size and where it comes from. Nothing downloads on its own. Wi-Fi is recommended; on mobile data, the card warns you first. An interrupted download picks up where it stopped. After that, replies are produced on your device and don't need an internet connection.
- **Optional voices** are downloaded **only if you tap Download and then confirm** in a dialog that shows the voice, its size, where it comes from and its licence. Each voice is about 60–115 MB, plus a pronunciation dictionary (about 3.6 MB) the first time.
- **Where files come from:**
  - The AI model and the voices come from **Hugging Face** (huggingface.co and its content delivery network). Privacy policy: https://huggingface.co/privacy.
  - The pronunciation dictionary (CMUdict) comes from **GitHub** (raw.githubusercontent.com). Privacy policy: https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement.
- Like any web server, these hosts receive standard connection information: your **IP address** (from which a general location can be inferred), the requested file (and, when a download resumes, which part of it) and the time. The App identifies itself only with a generic label and its version number (for example "CompanionApp/1.0"), not your device model or Android version. They handle it under their own privacy policies above.
- The App sends **no** chat content, account, advertising ID or other personal information with a download. Only files are fetched; nothing about you is uploaded.
- We don't receive these server logs.
- **Integrity check:** every file is checked against a fixed SHA-256 fingerprint before use. A file that doesn't match is deleted.
- **Storage:** downloaded files are kept in the App's private storage on your device and are not included in cloud backups.
- **Deleting:** remove a downloaded voice at any time in **Settings › Voice** (**Remove**). The chat model has no separate remove button yet. Clear storage or uninstalling the App deletes all downloaded files, including the model (§6).

## 3. Reporting a reply (optional, user-initiated)

- You can report any reply you find offensive using **Report this reply** (long-press or ⋮ on the reply), or report a general problem in **Settings › Safety & reports**. The report (the reply, optionally your previous message, the reason, your note and basic app/model version info) is saved **only on your device**.
- **Saved reports are deleted from your device automatically 90 days after you create them.** The App checks this when it starts and whenever you save a new report. You can delete them sooner at any time (**Settings › Safety & reports**: Delete, or Delete all reports). The App keeps at most 200 saved reports.
- Nothing is sent unless **you** choose **Send**. Then the App opens your own email app with the report pre-filled and addressed to {{report_email}}. You can review or delete the text before sending.
- If you send it, we receive the email: its contents and your email address. We use reports **only** to improve the App's safety filters and fix problems. We delete reports within **90 days** of receipt [OPEN for Ko: mailbox retention, REPORTING.md §11 decision 2] and don't share them with anyone, except where the law requires it.
- Deleting a saved report on your device doesn't delete a copy you already emailed; see §6.

## 4. What we don't do

- No account or sign-in.
- No analytics, crash reporting, advertising, or advertising ID.
- No tracking across apps or websites.
- No sale or sharing of personal information. No third-party SDKs that collect data.
- No access to your contacts, location, photos, files or calendar (calendar events open in your calendar app with the event filled in, and you save them there; you control that app).

## 5. Permissions

| Permission | Why |
|---|---|
| Internet | Only to download the chat model and optional voice files when you ask (§2). The App itself never sends your chats over the internet. A report you choose to email is sent by your email app (§3). Buying the unlock goes through Google Play (§1), and links you tap open in the Play Store or your browser. If you turn on online speech recognition, your phone's speech service handles it (§1). |
| Notifications | Only to show reminders you asked for. On Android 13+ the App asks during setup (you can skip it) or when you first set a reminder. If you say no, the App won't set reminders. You can change it later in Android Settings. |
| Alarms & reminders (exact alarms) | So reminders go off on time. On Android 12+ the App explains this during setup (you can skip it), and once more the first time you set a reminder without it, then opens Android's **Alarms & reminders** page, where you decide. If you don't allow it, reminders still work but may be up to about an hour late, or later while the phone is asleep. You can change it in Android Settings › Apps › Special app access › Alarms & reminders. |
| Run at startup | After your phone restarts, the App quietly re-sets the reminders saved on your device, because Android clears them on restart. It does nothing else at startup and uses no network. |
| Set alarms | Lets the App ask your clock app to set an alarm or a timer for you. |
| Display over other apps | Only if you turn on the switch to show your companion on your home screen. Android's settings page asks you; you can turn it off there or in the App at any time. |
| Run in the foreground (special use) | Keeps the character on your home screen while you use other apps. A notification shows when notifications are on; if they're off, Android shows none (double-tap Hide/Stop or drag onto × still works). Stop it from the notification (when shown), from its menu, or by turning the setting off. |
| Microphone | Only when you tap **Mic** to talk (§1). Android asks the first time you tap Mic or turn on the microphone in Settings › Voice. You can deny or revoke it in Android Settings; typing still works. |
| Google Play billing | Lets the App open Google Play's purchase screen for the unlock and check whether you've bought it (§1). |

## 6. Deleting your information

- **Chats and settings:**
  - Clear them in the App [FUTURE – not in current build: a "Delete chat history" control].
  - Or use Android **Settings › Apps › {{app_name}} › Storage › Clear storage**.
  - Or uninstall the App.
- **Reminders and notes:**
  - In the App: **Settings › Reminders & Notes**, then **Cancel** a reminder or **Delete** a note (you confirm each one).
  - Reminders can also be cancelled in the chat, for example "what are my reminders?", then "cancel the dentist reminder", and tap **Allow**.
  - Or use **Clear storage** (above), which deletes all of them and cancels pending reminders.
  - **Uninstalling the App deletes them.** They're kept in the App's private storage, which Android removes on uninstall, and they aren't in cloud backups, so they don't come back if you reinstall.
  - Alarms, timers and calendar events you created live in your clock and calendar apps. Delete them there.
- **Safety and age answers:** **Clear storage** or uninstalling deletes the adult flag, the under-18 lock, the notice times and the crisis-card count. You'll then be asked your birth year again.
- **Downloaded model and voice files:** remove a downloaded voice in **Settings › Voice › Remove**. The chat model has no separate remove button yet. Clear storage or uninstalling deletes all downloaded files, including the model.
- **Saved reports on your device:** deleted automatically 90 days after you create them. Delete them sooner in **Settings › Safety & reports** (Delete, or Delete all reports), with Clear storage, or by uninstalling.
- **Cloud backup is turned off** for the App, so your chats aren't copied to Google Drive backups. The App also tells Android to leave all of its data out when you move to a new phone with Android's device-to-device transfer.
- **Reports you emailed to us:** they're deleted within 90 days [OPEN for Ko: REPORTING.md §11 decision 2]. Email {{contact_email}} to ask us to delete one sooner.

## 7. Children

- The App is intended for users **13 and older** and is designed for teen-appropriate (PG-13) content. [KO: Ko's decision, 2026-10-29.]
- It's **not directed at children under 13**, and we don't knowingly collect personal information from them.
- If you think a child under 13 has emailed us a report, contact {{contact_email}} and we'll delete it.

> **CONFLICT (open, for Lead and Persona):** Ko's answer is **13+** (his own words, 2026-10-29: "Keep the Play target audience at 13+."). The app's age gate from PR #59 (`chat/.../compliance/AgeGate.kt`, `app/.../safety/SafetyScreens.kt` `UnderAgeScreen`, `ComplianceCopy.UNDER_AGE_TITLE` "This app is for ages 18 and over") **locks out everyone under 18**, so Play's target audience and the in-app gate disagree: a 13–17-year-old could install from Play and then be locked out. Lead and Persona need to decide whether the gate moves to 13 (a code change) or Ko changes his answer. Lead's earlier advice was 18+ (STORE.md §6.7); that was Lead's, not Ko's, and Lead is confirming with Ko. Until that's settled, the docs that still say 18+ are listed in STORE.md §6.7a. This section must match whichever way it's settled. Today the App asks for a birth year and locks the chat for anyone under 18 (§1, "Safety and age"), so the first bullet doesn't describe the current build.

## 8. Security

- Data stored by the App lives in its private app storage, which other apps can't read on a normal (non-rooted) Android device.
- Model and voice downloads use **HTTPS**, and each file's integrity is checked with a SHA-256 fingerprint before use.
- Emailed reports are protected by your email provider's and our email provider's security. Email isn't end-to-end encrypted.

## 9. Changes to this policy

- If we change how the App handles information, we'll update this page and the **Effective date** above.
- If a change adds any new collection or sharing, we'll also tell you in the App before it takes effect.

## 10. Contact

Questions or requests: **{{developer_name}}**, {{contact_email}}.

---

## Part C: Check against Google Play's User Data policy

Source: [User Data policy, Play Console Help (answer/10144311)](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en), fetched 2026-10-29. Quoted requirement:

> "All apps must post a privacy policy link in the designated field within Play Console, and a privacy policy link or text within the app itself. The privacy policy must, together with any in-app disclosures, comprehensively disclose how your app accesses, collects, uses, and shares user data, not limited by the data disclosed in the Data safety section."

| Requirement (quoted or closely paraphrased from the policy) | How it's met | Status |
|---|---|---|
| "Developer information and a privacy point of contact or a mechanism to submit inquiries" | Header and §10: `{{developer_name}}`, `{{contact_email}}` | Fill placeholders |
| "Disclosing the types of personal and sensitive user data your app accesses, collects, uses, and shares; and any parties with which any personal or sensitive user data is shared" | §1 (chats, settings, reminders and notes, hand-offs to the clock/calendar/Play Store apps, microphone/STT incl. the opt-in "Allow online speech recognition" setting), §2 (IP and user-agent seen by Hugging Face and, for the voice dictionary, GitHub), §3 (emailed reports), §4 (none shared) | OK |
| "Secure data handling procedures for personal and sensitive user data" | §8 | OK |
| "The developer's data retention and deletion policy" | §3, §6: saved reports auto-delete on the phone after 90 days (built, PR #40: `ReportStore.RETENTION_DAYS`); emailed reports within 90 days in our mailbox | On-device: OK (as built). **Mailbox retention: OPEN for Ko** (REPORTING.md §11 decision 2) |
| "Clear labeling as a privacy policy (for example, listed as "privacy policy" in title)" | Title "{{app_name}} Privacy Policy" | OK |
| "The entity … named in the app's Google Play store listing must appear in the privacy policy or the app must be named in the privacy policy" | Both `{{developer_name}}` and `{{app_name}}` appear | Fill placeholders |
| "Apps that do not access any personal and sensitive user data must still submit a privacy policy" | Applies regardless | OK |
| "available on an active, publicly accessible and non-geofenced URL (no PDFs) and is non-editable" | Host as static HTML (e.g. GitHub Pages or the developer site) | **TODO (Ko): hosting** |
| "a privacy policy link or text within the app itself" | Settings › Privacy policy (opens `PRIVACY_POLICY_URL` with `ACTION_VIEW`; https only; hidden while empty) | **Done (code); pending a real URL** |
| Data safety must be "consistent with the disclosures made in the app's privacy policy" | Matches docs/DATA_SAFETY.md | OK |
| Prominent disclosure and consent where use "may not be within the reasonable expectation of the user" | Mic use is foreground push-to-talk, online speech recognition is an off-by-default opt-in with an on-screen disclosure (`ONLINE_RECOGNITION_DISCLOSURE`), and the report send is explicit. Neither is unexpected, so no separate consent screen should be needed beyond the runtime permission **[UNVERIFIED reading]** | OK |
| Account deletion requirement | No accounts, so not applicable | N/A |

**Things to fix before publishing (not doc text):**
1. **Done (`8c9134c`):** `dataExtractionRules` and `fullBackupContent` exclude every domain from cloud backup and D2D transfer (A.5). Remaining: the manufacturer-tool caveat in A.5 **[UNVERIFIED]**.
1a. **Done (code, `feature/privacy-link`):** in-app Settings › Privacy policy link. **Pending:** host the policy (LISTING.md §3) and build release with `-PprivacyPolicyUrl=https://…`.
2. **Done (PR #34, `1387265`):** the chat mic is wired (tap Mic to start, Done to finish), and `RECORD_AUDIO` is requested on the first Mic tap or from Settings › Voice (A.3). Keep removing each remaining [FUTURE] label as features land.
3. **Resolved by PR #26:** online speech recognition is now the opt-in setting "Allow online speech recognition" (`VoiceSettings.allowOnlineRecognition`, DataStore key `allow_online_recognition`), off by default. §1 describes it. Since PR #34 the voice settings, mic and spoken replies are reachable in the app: the switch is in Settings › Voice (shown when the phone has a recognizer), and the chat mic follows it (re-checked at `b75c47b`, A.3). If Ko later removes the setting, delete the "Optional" bullet in §1.
4. **Done (PR #43, `b8eefea`):** `ActivityPermissionRequester` requests `POST_NOTIFICATIONS` and opens the `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` screen, from onboarding, the chat card and `PermissionsActivity` (A.6). §5 updated.
5. **Done** (re-checked at `c1bb4d6`, 2026-10-30)**:** reminders can be listed and cancelled from the chat (`list_reminders`, `cancel_reminder`, A.6). Notes can now be deleted too: `delete_note` (`actions/.../tools/DeleteNoteTool.kt`, `NoteStore.remove`), used by **Settings › Reminders & Notes** (`app/.../lists/RemindersNotesScreen.kt` Cancel / Delete, `RemindersNotesViewModel.deleteNote`, each through an approval card), merged with PR #62 (`9fe75d6`). §6 no longer has the [FUTURE] notes bullet.
6. **Done (PR #43):** reminder notifications use `VISIBILITY_PRIVATE` with a public version titled "Reminder" (`AndroidReminderNotifier.buildNotification`). §1 now says so. Check it on a phone with a secure lock screen **[UNVERIFIED on a device]**.
7. **Done (PR #37):** both downloaders send `User-Agent: CompanionApp/<versionName>` instead of `Dalvik/…` (A.2, A.7); §2 now says so. ~~Remaining: whoever wires `ModelDownloader` should pass `BuildConfig.VERSION_NAME`~~ **Done (#126):** `ChatSession.kt:174` passes it (re-checked at `a760f76`). The UA uses the fixed token `CompanionApp`, not the final store name; fine for privacy.
8. **Done (PR #37):** Settings › About › Open-source licences, with CMUdict's notice and the voices' public-domain statements bundled offline (A.7).
9. **Done (this update):** the [PENDING #37] labels are removed and A.2, A.4 and A.7 re-checked against `main` @ `b75c47b`.
10. **(Voice, code issue)** A cancelled or failed partial Piper download can't be deleted in the app. `PiperVoiceSection` shows **Remove** only for an installed voice; a cancelled download keeps its `.part` files on purpose (for resume), so up to ~114 MB of public voice data (plus a partial `shared/cmudict.dict.part`) stays until the user resumes, clears storage or uninstalls (A.7). Suggested fix for Voice: show **Remove** (or "Delete partial download") whenever `partialBytes > 0` or the state is `Failed`. `requestRemoval` already works whenever the voice folder exists. No user data is involved, so this is about storage and honest wording, not privacy. **Status: done. PR #61 merged (`main` @ `d7fe5ad`), checked in the code 2026-10-29.** `voice/.../piper/PiperVoiceManager.kt`: the user's **Cancel** stops the download and deletes that voice's partial and temporary files; a failure keeps them so **Try again** resumes. Whenever partial files exist (`partialBytes > 0`, not installed or downloading), `PiperVoiceSection` shows **Clear partial download**, with a confirmation that shows the size (`requestClearPartial` → `PartialClearRequest`; deletes only after the user's **Clear**). Deletion is limited to regular files and links directly in `<root>/<voiceId>/` (no sub-folders, links never followed, safe ids only) and never touches `shared/` or another voice. **Residual:** a partial `shared/cmudict.dict.part` isn't covered (Clear storage or uninstall removes it).
11. **Resolved (`feature/overlay-followups`): Settings › Permissions opens `PermissionsActivity`, which also hosts the overlay switch.** Previously: **(Actions/app, code issue; handed to Actions, 2026-10-29)** `PermissionsActivity` has no in-app entry point: nothing in the app starts it (`PermissionsActivity.intent` has no callers), so after skipping onboarding the user can only reach it through Android (App info, or the app's notification settings) or, for notifications, through the chat card that appears again when a reminder needs them. Consider a link from Settings. Until then, §5 points to Android Settings only. Since PR #56 this also hides the overlay switch after onboarding (A.8).
12. **Resolved (`feature/overlay-followups`, #62): the copy now reads "{companion} never listens from the home screen. Long-press {companion} to open voice chat in the app."** (named, not "she/her", since `feature/companion-copy`, #108) Previously: **(Overlay copy, code issue)** The overlay switch's explanation (`OverlayCopy.EXPLAIN`) promised listening only while held. The old app string, before #62 (`724b708`, merged as `9fe75d6`), was: "{companion} never reads what's on your screen and only listens while you hold her down to talk." But the overlay never uses the microphone (A.8), and Lead's decision is that a long-press opens the app's own push-to-talk screen. Fix the copy before publishing so it doesn't describe a microphone use that doesn't exist.
