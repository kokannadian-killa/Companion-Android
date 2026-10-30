# Privacy policy (draft for Google Play) + build audit

Status: **DRAFT**, not legal advice. Written 2026-10-29 against `main` @ `e75ca0b`.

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

## Part A: What the current build actually does (audit, `main` @ e75ca0b)

### A.1 Manifests

Source manifests:
- `app/src/main/AndroidManifest.xml`: `allowBackup="false"`, one launcher activity, no permissions.
- `chat/src/main/AndroidManifest.xml`: `INTERNET`. The comment says it's "needed ONLY by ModelDownloader".
- `voice/src/main/AndroidManifest.xml`: `RECORD_AUDIO`, plus `<queries>` for `android.speech.RecognitionService` and `android.intent.action.TTS_SERVICE`.
- `:core`, `:actions`, `:avatar`, `:licensing` have no manifest.

**The merged manifest** was produced with `./gradlew :app:processReleaseMainManifest :app:processDebugMainManifest` (JDK 17, AGP 8.7.3). It's identical for debug and release apart from build-only values. It contains:

| Entry | Comes from | Notes |
|---|---|---|
| `uses-permission INTERNET` | `:chat` | Only `ModelDownloader` uses it, and nothing calls `ModelDownloader` yet (A.2) |
| `uses-permission RECORD_AUDIO` | `:voice` | Declared but **never requested** in the current build (A.3) |
| `queries` for the RecognitionService and TTS_SERVICE intents | `:voice` | Package visibility for the system speech services only |
| `permission` + `uses-permission` `…DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (signature) | androidx.core | Internal, signature-level. Not a user-facing permission |
| `provider androidx.startup.InitializationProvider` (emoji2, lifecycle-process, profileinstaller initializers), `exported=false` | androidx | No network code of its own |
| `receiver androidx.profileinstaller.ProfileInstallReceiver`, guarded by `android.permission.DUMP` | androidx.profileinstaller | Only adb or the system can trigger it (DUMP). It handles ART profiles, not user data |
| `application allowBackup="false"`, `extractNativeLibs="false"` | `:app` / AGP | **No `dataExtractionRules`** (see A.5) |

The `releaseRuntimeClasspath` dependency tree has only AndroidX, Compose, Kotlin/kotlinx, okio (used by DataStore) and Guava `listenablefuture`. There are **no analytics, crash-reporting, ads, attribution, Firebase or Play Services SDKs.**

### A.2 Network

- The only network code in the repo is `chat/.../llm/ModelDownloader.kt`. It's a plain `HttpURLConnection` GET that follows redirects, sends only a `Range` header when resuming, and verifies the file's SHA-256.
- Its one URL is `ModelCatalog.QWEN2_5_1_5B_Q4_K_M.url`: `https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/91cad51…/qwen2.5-1.5b-instruct-q4_k_m.gguf` (about 1.1 GB, Apache-2.0).
- On 2026-10-29, a `curl -I` of that URL returned **HTTP 302 to `us.aws.cdn.hf.co`**, Hugging Face's CDN. The CDN host may vary by region **[UNVERIFIED]**.
- **Nothing calls `ModelDownloader` in the current build.** `MainActivity` wires `SimpleChatEngine(EchoLlmBackend(), …)`, a placeholder that echoes the user's text. So today the app **makes no network requests of its own**, even though `INTERNET` is declared.
- What a host sees on a download: the device's IP address, the request URL, a `User-Agent` and the TLS handshake. On Android, `HttpURLConnection`'s default User-Agent is the system `http.agent` string, usually like `Dalvik/2.1.0 (Linux; U; Android <version>; <device model> Build/<id>)`, so it reveals the Android version and device model **[UNVERIFIED on a device; check with a test request]**. No cookies, account, chat text or identifiers are sent.
- Hugging Face's own policy: [huggingface.co/privacy](https://huggingface.co/privacy) (effective 2023-03-28) lists an IP address as personal information it may process.
- **Note:** the host is **Hugging Face, not GitHub.** No GitHub download exists in the code.
- **Voice downloads:** none in code. Piper/Kokoro voices via sherpa-onnx are only proposals in `docs/VOICE.md` → **[FUTURE – not in current build]**, and the host isn't decided.

### A.3 Speech-to-text and text-to-speech

`AndroidRecognizerEngine` (`:voice`):
- Prefers `SpeechRecognizer.createOnDeviceSpeechRecognizer` (Android 12+, when `isOnDeviceRecognitionAvailable`).
- Otherwise it falls back (`allowSystemFallback = true` by default) to `SpeechRecognizer.createSpeechRecognizer`, the **device's default system recognition service**, with `EXTRA_PREFER_OFFLINE = true`.
- The fallback service belongs to the phone's speech provider, often Google's speech services **[UNVERIFIED per device]**. It **may send audio to that provider under its own terms**, even though our code never transmits audio.
- There's **no cloud STT of our own** and no third-party STT SDK.

`AndroidTtsEngine`:
- Uses the system `TextToSpeech` engine.
- The voice picker excludes voices with `isNetworkConnectionRequired`. But the engine's *default* voice (restored by "default") isn't filtered, so it could be a network voice on some devices **[UNVERIFIED]**.

**Neither is wired into the UI in the current build.**
- `MainActivity` doesn't use `VoiceFactory` or anything in `:voice`, so the microphone is never opened and `RECORD_AUDIO` is never requested.
- Push-to-talk and spoken replies are **[FUTURE – not in current build]**, though the engine code exists.
- `docs/VOICE.md` says "our app has no INTERNET permission". That holds for `:voice`, but the **merged app does have INTERNET** (from `:chat`).

### A.4 Storage on the device

| What | Where | In current build? |
|---|---|---|
| Onboarding done flag | `SharedPreferences("onboarding")`, `MODE_PRIVATE` | Yes |
| Voice settings (rate, pitch, voice name, etc.) | Preferences DataStore `voice_settings` | Code exists, but it's not reached from the UI (voice not wired) |
| Chat messages | **In memory only** (`mutableStateListOf` in `ChatScreen`). Lost when the app process ends | Yes. **Persistent chat history is [FUTURE – not in current build]** |
| Downloaded model | `ModelDownloader` writes `<dir>/<file>.part`, then renames it | **[FUTURE]**: not called yet. The target dir is chosen by the caller |
| Saved reports (`ChatReport`) | Designed in REPORTING.md | **[FUTURE – not in current build]**: no code yet |
| Reminders, alarms, calendar, notes (`:actions`) | All tools are stubs returning `ok=false` | **[FUTURE – not in current build]** |

### A.5 Backup

- `allowBackup="false"` turns off cloud backup.
- With `targetSdk 35`, Android 12+ **ignores `allowBackup` for device-to-device (D2D) transfer**. Some manufacturers' devices may still copy app data to a new phone ([Android 12 behaviour changes](https://developer.android.com/about/versions/12/behavior-changes-12); [`<application>` docs](https://developer.android.com/guide/topics/manifest/application-element)).
- **Recommended follow-up (code, not in this PR):** add `android:dataExtractionRules` that excludes every domain under both `<cloud-backup>` and `<device-transfer>` ([backup security guidance](https://developer.android.com/privacy-and-security/risks/backup-best-practices)). Until that lands, the policy says "no cloud backup" rather than "never leaves the device".

---

## Part B: Privacy policy (publishable text)

> Host this at a public, non-geofenced HTML URL (no PDF). Link it in Play Console and in the app (Settings › Privacy policy, **[FUTURE – not in current build]**).

# {{app_name}} Privacy Policy

**Effective date:** {{effective_date}}
**Developer:** {{developer_name}}
**Contact:** {{contact_email}}

This Privacy Policy explains how {{app_name}} (the "App"), published on Google Play by {{developer_name}} ("we", "us"), handles your information. In short, the App is built to work on your phone. **We have no accounts, no analytics, no ads and no tracking, and your chats are not sent to us or to any AI server.**

## 1. Information the App handles, and where it stays

**Chats with the character.**
- Replies are generated by an AI model that runs **on your device**.
- Your messages and the character's replies aren't sent to us or to any server to produce replies.
- Chat history is stored only in the App's private storage on your device. [FUTURE – not in current build: the current build keeps chats in memory only, and they're cleared when the App closes.]

**Settings.** Small preferences, such as onboarding completed and voice speed or voice choice, are stored only on your device.

**Microphone (push-to-talk only).** [FUTURE – not in current build]
- The App uses the microphone **only while you press and hold the talk button**. It never listens in the background.
- Speech is converted to text using your phone's **on-device** speech recognizer when one is available.
- If your phone has no on-device recognizer, the App uses your phone's **default system speech recognition service** (on many phones that's Google's speech service). That service is provided by your phone's maker or Google, not by us. It may process audio on its own servers under its own privacy policy.
- We don't receive, store or transmit your voice recordings. The App keeps only the resulting text, as part of your chat.

**Spoken replies.** [FUTURE – not in current build] Replies are read aloud by your phone's built-in text-to-speech engine. The App offers only voices that the engine reports as working without a network connection.

## 2. Downloads (model files)

[FUTURE – not in current build]
- To work offline, the App downloads its AI model file once, **when you start the download** during setup.
- The file comes from **Hugging Face** (huggingface.co and its content delivery network).
- Like any web server, the host receives standard connection information: your **IP address**, the requested file, the time, and your device's standard **user-agent** string (Android version and device model). Hugging Face handles this under its own privacy policy: https://huggingface.co/privacy.
- The App sends **no** chat content, account, advertising ID or other personal information with the download.
- We don't receive these server logs.
- If optional voice packs are added, they'll be downloaded the same way, and this policy will name the host.

## 3. Reporting a reply (optional, user-initiated)

[FUTURE – not in current build]
- You can report any reply you find offensive using **Report this reply**. The report (the reply, optionally your previous message, your note and basic app/model version info) is saved **only on your device**.
- Nothing is sent unless **you** choose **Send**. Then the App opens your own email app with the report pre-filled and addressed to {{contact_email}}. You can review or delete the text before sending.
- If you send it, we receive the email: its contents and your email address. We use reports **only** to improve the App's safety filters and fix problems. We delete reports within **90 days** of receipt and don't share them with anyone, except where the law requires it.
- Saved reports can be deleted in the App at any time (**Settings › Safety & reports**).

## 4. What we don't do

- No account or sign-in.
- No analytics, crash reporting, advertising, or advertising ID.
- No tracking across apps or websites.
- No sale or sharing of personal information. No third-party SDKs that collect data.
- No access to your contacts, location, photos or files.

## 5. Permissions

| Permission | Why |
|---|---|
| Internet | Only to download model files when you ask (§2). The App itself never sends your chats over the internet. A report you choose to email is sent by your email app (§3). |
| Microphone | Only for push-to-talk, while you hold the button (§1). You can deny or revoke it in Android Settings; typing still works. [FUTURE – not in current build: declared, but not yet requested.] |

## 6. Deleting your information

- **Chats and settings:**
  - Clear them in the App [FUTURE – not in current build: a "Delete chat history" control].
  - Or use Android **Settings › Apps › {{app_name}} › Storage › Clear storage**.
  - Or uninstall the App.
- **Cloud backup is turned off** for the App, so your chats aren't copied to Google Drive backups.
- **Reports you emailed to us:** they're deleted automatically within 90 days. Email {{contact_email}} to ask us to delete one sooner.

## 7. Children

- The App is intended for users **13 and older** and is designed for teen-appropriate (PG-13) content.
- It's **not directed at children under 13**, and we don't knowingly collect personal information from them.
- If you think a child under 13 has emailed us a report, contact {{contact_email}} and we'll delete it.

## 8. Security

- Data stored by the App lives in its private app storage, which other apps can't read on a normal (non-rooted) Android device.
- Model downloads use **HTTPS**, and each file's integrity is checked with a SHA-256 fingerprint before use.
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
| "Disclosing the types of personal and sensitive user data your app accesses, collects, uses, and shares; and any parties with which any personal or sensitive user data is shared" | §1 (chats, settings, microphone/STT incl. the system recognizer fallback), §2 (IP and user-agent seen by Hugging Face), §3 (emailed reports), §4 (none shared) | OK |
| "Secure data handling procedures for personal and sensitive user data" | §8 | OK |
| "The developer's data retention and deletion policy" | §3 (90-day report retention), §6 | OK; Ko to confirm 90 days (REPORTING.md decision 2) |
| "Clear labeling as a privacy policy (for example, listed as "privacy policy" in title)" | Title "{{app_name}} Privacy Policy" | OK |
| "The entity … named in the app's Google Play store listing must appear in the privacy policy or the app must be named in the privacy policy" | Both `{{developer_name}}` and `{{app_name}}` appear | Fill placeholders |
| "Apps that do not access any personal and sensitive user data must still submit a privacy policy" | Applies regardless | OK |
| "available on an active, publicly accessible and non-geofenced URL (no PDFs) and is non-editable" | Host as static HTML (e.g. GitHub Pages or the developer site) | **TODO (Ko): hosting** |
| "a privacy policy link or text within the app itself" | Settings › Privacy policy link | **[FUTURE – not in current build]** |
| Data safety must be "consistent with the disclosures made in the app's privacy policy" | Matches docs/DATA_SAFETY.md | OK |
| Prominent disclosure and consent where use "may not be within the reasonable expectation of the user" | Mic use is foreground push-to-talk, and the report send is explicit. Neither is unexpected, so no separate consent screen should be needed beyond the runtime permission **[UNVERIFIED reading]** | OK |
| Account deletion requirement | No accounts, so not applicable | N/A |

**Things to fix before publishing (not doc text):**
1. Add `dataExtractionRules` so the D2D transfer matches "no backup" (A.5).
2. Either wire push-to-talk or remove `RECORD_AUDIO` from the shipped build. Play asks for permissions to be used, and the policy describes the mic. Also remove each [FUTURE] label as features land.
3. Ko decides on `allowSystemFallback` (VOICE.md Q3). If it's set to `false`, delete the fallback sentence in §1.
