# Play Data safety form: answers

Status: **DRAFT**, 2026-10-29. First based on `main` @ `e75ca0b`; audio row updated for `a40f76c` (PR #26); **re-checked against `main` @ `5ded447` (PR #21 `:actions`) and the rebuilt merged release manifest** (see PRIVACY.md Part A, A.6). **Result of the re-check: no answer changes from "not collected" to "collected".** The new data stays on the device. **Post-merge re-check, `main` @ `b75c47b` (PR #37 `f81fc0f`, PR #40 `c81c9b4`):** §3b and §5b now describe what `main` does; the `[PENDING #37]`/`[PENDING #40]` labels are removed. No form answer changes. Corrected: saved reports **are** auto-deleted on the phone after 90 days, and downloads send a generic User-Agent (`CompanionApp/<version>`), not the device model. **Re-check at `dd752be` (PR #43 `b8eefea`, onboarding permissions):** reminders, notes, alarms, timers, calendar and open-app are reachable from the chat (typed commands through `IntentParser`, each after Allow), and `POST_NOTIFICATIONS` / exact-alarm access are now actually requested. All of it stays on the device, so **no form answer changes** (§5a, §7 item 8).

**Re-checked at `13d319c` (after the overlay PR #56):** §5c (overlay permissions, no microphone FGS type, Lead's push-to-talk decision) and the Financial info row (trial and paywall wired; only Play Billing missing).

**Re-checked at `32a8ca3` (after #64, #66, #68 and #71):** no new permission and no new collected or shared data type. #64 deleted the unused mic service code (§5d); #71 `get_app` adds an on-device remembered request and Play Store hand-offs (§3a, §5f); the merged `playRelease` manifest has the same permissions as before.

**Re-checked at `be2f783` (PR #59, safety features):** §5e and the new Personal info › Other info row. Nothing new leaves the device.

**Deletion questions checked live at `c1bb4d6` (2026-10-30):** §8. No answer changes. No account-deletion URL is needed.

**Model download re-checked at `a760f76` (2026-10-30, after #126 and the release-native default):** §1, §3 (Location and Device IDs rows), §5 (rewritten from the code, a live request and the Play and Hugging Face pages read today), §6, §7 item 5 and §8. **No answer changes**: the download sends no user data, so it is still "not collected, not shared". The one open reading (IP seen by the file host) is now [KO-DECISIONS](KO-DECISIONS.md) **C20**.

**Re-checked at `cc5c809` (2026-10-30, about 11:10 MDT, after #144, #150, #157 and #164):** **no answer changes.** The merged `playRelease` manifest (PLAY_SUBMISSION §0) has one permission this file didn't name before, `ACCESS_NETWORK_STATE` (now in §5a); it has no calendar permission (Calendar row, §3a). #150 and #164 add on-device checks of the notification settings (§5a). #157 changed only the calendar wording (`core/.../text/CalendarText.kt`); the hand-off is still `ACTION_INSERT` (§3a). §5's line numbers were re-checked against the code. DS help was re-read at that time and the §0 quotes are still on the page.

**Re-checked at `c04b0d8` (2026-10-30, about 15:30 MDT, after #143 device guards; #194 and #196 still open):** **no answer changes.** #143 reads free storage and RAM on the device and keeps a loading-crash count in an app-private, no-backup file; nothing is sent (§5g). #194 (TTS audio never stored) and #196 (AI-written label) were then not on `main` (§5g). Per-answer table: [APP-CONTENT-ANSWERS §17.2](APP-CONTENT-ANSWERS.md).

**Update at `2506457` (2026-10-30, about 16:20 MDT):** #194 merged as `2506457`. It adds tests and VOICE.md only, so **no answer changes**; §5g now describes the guard on `main`. #196 was then still pending.

**Update at `0c6e261` (2026-10-30, about 18:00 MDT):** #196 (AI-written label, E1) merged as `0c6e261`. Only model tool-call items are labelled; the `ai_written` flag stays in the app-private reminder and note files, and the name copy stays in app-private prefs excluded from backup. **No answer changes** (§3, Other user-generated content; §5g).

**Re-checked at `fda17657` (2026-11-15, after Play Billing #315):** **no form answer changes.** Play Billing (`:licensing`, `:licensing-play`, the 14-day offline grace that is PENDING Ko), the model download, voice, the absence of analytics and crash SDKs, and the `INTERNET` permission were re-read in the code, and Google's pages were re-read on 2026-11-15. The Financial info row (§3) now describes the merged code. Per-area answers with file:line citations, the PRIVACY.md lines that no longer match the code, and the questions for Ko are in §9.

Sources:
- [Provide information for Google Play's Data safety section (answer/10787469)](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) ("DS help" below)
- [User Data policy (answer/10144311)](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en)
- [Understanding Google Play's app account deletion requirements (answer/13327111)](https://support.google.com/googleplay/android-developer/answer/13327111?hl=en)
- Re-read 2026-11-15 for §9 (DS help and the User Data policy above, plus): [Declare your app's data use (Android Developers)](https://developer.android.com/privacy-and-security/declare-data-use), [Prepare for Google Play's data disclosure requirements (Google Play services)](https://developers.google.com/android/guides/play-data-disclosure), [Google Play SDK Index: Google Play Billing](https://play.google.com/sdks/details/com-android-billingclient-billing). Full list with what each one is used for: §9.0.
- REPORTING.md §10.3

Labels:
- **[FUTURE]** = not in the current build.
- **[UNVERIFIED]** = a reading Google hasn't confirmed publicly.

## 0. The rules these answers rely on (quoted from DS help)

- **Collect:** *"'Collect' means transmitting data from your app off a user's device."*
- **On-device:** *"User data accessed by your app that is only processed locally on the user's device and not sent off device does not need to be disclosed."*
- **Sharing:** *"'Sharing' refers to transferring user data collected from your app to a third party."* It includes *"On-device transfer to another app."*
- **Sharing exemption:** *"Transferring user data to a third party based on a specific user-initiated action, where the user reasonably expects the data to be shared…"* doesn't count as sharing.
- **Permissions:** *"You do not need to declare collection or sharing unless data is actually collected and/or shared."* This answers "Do I need to declare data if my app includes a permission but does not actually collect or share the data?"
- **Ephemeral:** *"accessing and using it while the data is only stored in memory and retained for no longer than necessary to service the specific request in real-time."*
- **Required vs. optional:** *"You should not describe collection as optional if it is required for any of your app's users."*
- **First party:** *"'First party' means the primary organization responsible for processing data collected by the app, which is typically the organization publishing the app on Google Play and appearing on the store listing."* **Third party:** *"any organization other than the first party or its service providers."*
- **Closest FAQ (user sends data via another provider):** *"If the user chooses to upload their data directly to their own external drive or cloud storage account (such as Google Drive, Dropbox, or similar services) and this upload is governed by the external drive or cloud storage provider's terms of service and privacy policy, and your app never collects or accesses the data in question, then your app does not need to declare the collection of this data."*
- **Optional:** *"where a user chooses whether to manually provide that data type."*
- **IP addresses:** IP-inferred location must be disclosed under Location: *"Approximate location that is inferred, such as via IP address … must be disclosed here."*

## 1. Two versions of the form

| | **Form A: current build** (echo chat, no download, no voice, no reports) | **Form B: v1 release** (model download, push-to-talk, emailed reports) |
|---|---|---|
| When | Only if an internal or closed test track ships the current `main` (`5ded447`) as-is. **Update (`a760f76`): no Play build is Form A any more.** Every release task builds the on-device model (`chat/build.gradle.kts:10-14`, `:38`; `-Pcompanion.chat.native=false` fails a release build, `:30-37`), and reports and push-to-talk are merged. Only debug "placeholder" builds (sideloaded test APKs, docs/TEST_APK.md) still have no model download, and they aren't uploaded | Production submission, **and any closed or internal test track** (the release build) |
| Collects or shares required data types? | **No** | **Yes**: one optional type, for emailed reports only (§3) |

Form A is straightforward. The app transmits no user data. **Update (`b75c47b`):** its only network calls of its own are the user-approved Piper voice downloads (§5b, no user data); Play Billing goes through the Play Store app, store and web links open other apps, and opt-in online speech recognition is a system service (§7 item 4). Full list with sources: [LISTING.md §2](LISTING.md), "Every network use", and `RECORD_AUDIO` is now requested when the user taps Mic (PR #34), with speech-to-text on the device by default (audio row below). Re-checked at `5ded447`: PR #21 adds no network code; its only reachable piece is the after-boot re-arm of an empty reminder file and two on-device preference flags. Answer **"No"** to the first question; the encryption and deletion questions are then skipped. The rest of this file is **Form B**.

## 2. Form B: "Data collection and security"

| Console question | Answer | Reasoning |
|---|---|---|
| *"Does your app collect or share any of the required user data types?"* | **Yes** (**recommended**, §3b) | Only because emailed reports reach us (§3). Under the strict reading (§3b, not recommended) the answer would be **No** and the rest of the form wouldn't apply. Ko decides (REPORTING.md decision 4). |
| *"Is all of the user data collected by your app encrypted in transit?"* | **Yes [UNVERIFIED]** | The only "collected" data comes by email. Gmail and most major providers use TLS between servers, but our app doesn't control the user's email provider. If unsure, answer **No**; that's honest and only removes a badge. **Recommend: No** unless Ko confirms the support mailbox's provider enforces TLS. Model downloads use HTTPS but carry no user data. |
| *"Do you provide a way for users to request that their data is deleted?"* | **Yes** | The "collected" data is the **emailed copy in our mailbox**. Users can email `{{contact_email}}` to delete it, and we delete emailed reports within 90 days (REPORTING.md decision 2, **Ko to confirm**). DS help allows the badge if you *"provide users with a mechanism to request data deletion"* or *"automatically initiate deletion or anonymization of collected data within 90 days of collection"*. Note: copies **saved on the phone** are auto-deleted 90 days after they're created (`ReportStore.RETENTION_DAYS`, §3b) and can be deleted sooner; they aren't collected, so they don't affect this answer. The mailbox 90 days is still **OPEN for Ko**. |
| Account creation / login (*"Does your app allow users to create an account?"*, wording **[UNVERIFIED]**, §8) | **No** | There's no sign-in. No account-deletion URL is needed (§8). |

## 3. Form B: data types (each marked Yes or No)

| Category › type | Collected? | Shared? | Reasoning |
|---|---|---|---|
| **Messages › Other in-app messages** (*"instant messages or chat content"*) | **Yes**, *only via emailed reports* (recommended, §3b) | No | A sent report contains the AI reply and optionally the user's prior message. It reaches **us**, the first party. The user-initiated exemption is written for *sharing with third parties*, so we don't rely on it for collection. |
| **App activity › Other user-generated content** | **Yes**, *only via emailed reports* (recommended, §3b) | No | The user's free-text note on a report. You could fold it into "Other in-app messages" instead; pick one and keep it consistent with the privacy policy §3. **[UNVERIFIED which label reviewers expect]** |
| **Personal info › Email address** | **Yes**, *only via emailed reports* **[UNVERIFIED]** | No | The sender's address arrives with the email. Strictly, our app doesn't transmit it (the mail app does), but we do receive and keep it. Cautious answer: Yes, optional. |
| **App info and performance › Diagnostics / Other app performance data** | **Yes**, *only via emailed reports* (if the report includes app and model version) | No | REPORTING.md §3 includes app version, model id and safety outcome. If only version strings are sent, this could be argued as not user data **[UNVERIFIED]**. Cautious: Yes, optional. |
| **Audio › Voice or sound recordings** | **No** | No | **Updated for PR #26 (`a40f76c`).** By default, push-to-talk audio goes **only** to the on-device recognizer and never leaves the device. Only if the user turns on **"Allow online speech recognition"** (`VoiceSettings.allowOnlineRecognition`, DataStore key `allow_online_recognition`, **off by default**) can the system speech service be used, and then only when there's no on-device recognizer or it lacks the language. In that case audio may leave the device, but it's sent by the system speech service (not our app or an SDK in our app) under that provider's terms, after an on-screen disclosure. Our code never receives or sends raw audio. **[UNVERIFIED]** whether Play would treat the opt-in route as collection; the default build sends nothing. **Re-checked at `b75c47b` (PR #34 wired the mic into chat):** tap **Mic** to start and **Done** to finish (or the recognizer's own end-of-speech); `RECORD_AUDIO` is requested on the first Mic tap or from Settings › Voice. The routing and defaults are unchanged, so the answer stays **No**. |
| **Messages › Other in-app messages** (normal chatting) | **No** | No | On-device inference only. Not transmitted. |
| **Location › Approximate** (via IP at the download host) | **No** **[UNVERIFIED]**, Ko decides (**C20**) | No | Our app doesn't collect or use the IP. The download host (Hugging Face and its CDN, for the model and voices; GitHub for CMUdict) sees it as part of any HTTPS connection, and we never infer location. See §5. |
| **Device or other IDs** | **No** | No | No IMEI, Android ID, advertising ID or install ID is read or sent. Downloads send a generic User-Agent, `CompanionApp/<versionName>` (PR #37), with no device model or Android version. The model download passes the app's version (`ChatSession.kt:174`; `versionName` is `<base>+<git sha>`, `app/build.gradle.kts:185`), which is the same for every install of a build, so it identifies the build, not the user (§5). |
| **App info and performance › Crash logs** | **No** | No | No crash reporter SDK. |
| **App activity › App interactions / In-app search history** | **No** | No | No analytics. |
| **App activity › Installed apps** | **No** | No | **Changed reasoning (PR #21):** `open_app` now reads the list of launcher apps (`<queries>` MAIN/LAUNCHER, not `QUERY_ALL_PACKAGES`) to match a name. It's used in memory on the device and never sent, so under "only processed locally … does not need to be disclosed" it isn't collected. **#71 (`get_app`, checked at `32a8ca3`):** also checks whether one named package has a launcher entry (`getLaunchIntentForPackage`, through the same `<queries>`); no new permission, nothing stored about installed apps. |
| **App activity › Other user-generated content** (reminder text, notes) | **No** | No | **New (PR #21).** Stored only in app-private files (`companion_reminders.json`, `companion_notes.json`) and never transmitted. On-device only → not collected. (The "Yes" row above is only for notes inside **emailed reports**.) **#196 (E1, merged as `0c6e261`):** each reminder and note may also store an `ai_written` flag in the same files. Only model tool-call items are labelled: the flag is true only when a tool call the chat model emitted created the item (AI-generated), and false for items the user types and for items the fixed-phrase intent parser (`IntentParser`) built from the user's words (EU-AI-OUTPUT-MARKING-SPEC E1; code in §5g). A copy of the active companion's display name is kept in app-private SharedPreferences (`ai_written_label`) so a reminder notification can name it in a fresh process; shared prefs are excluded from backup and device transfer (`data_extraction_rules.xml`, `backup_rules.xml`). Both stay on the device and are never sent, so no answer changes. |
| **Personal info › Name, User IDs, Phone, Address, etc.** | **No** | No | No account. |
| **Personal info › Other info** (age answer, PR #59) | **No** | No | **New (`be2f783`).** The birth year is used once on the device and never stored. Only an "adult confirmed" flag + date, or an under-18 lock, is kept in app-private `SharedPreferences("safety")`, excluded from backup. Nothing is transmitted (§5e). |
| **Financial info** (incl. **Purchase history**) | **No** (proposed) | No | **Updated at `fda17657` (#315 merged as `be7b7063`):** default release builds have no store (`UnavailableBillingGateway`, `app/src/billingOff/kotlin/com/kokannadian/companion/app/licensing/BillingGateways.kt:13`). The production build is the Play Billing build (`-PplayBilling=true`, PLAY_SUBMISSION §7 item 0), where the purchase goes through **Google Play's billing system** (`PlayBillingGateway` over `:licensing-play`'s `PlayStoreBillingClient`). Play's guidance: for payment services such as *"Google Play's billing system"* you needn't declare what the service collects if *"Your app never accesses this information; and The payment service collects this information directly from the user, and collection is governed by that service's terms"*, but *"You should also consider whether your app collects other financial information, like purchase history, and whether your app receives any relevant data from the payments service"*; *"Purchase history"* is *"Information about purchases or transactions a user has made"* ([Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469), re-read 2026-11-15). Our app reads the purchase (product, token, state) from Play **on the device** and stores only the "unlocked" flag and the time the store last confirmed it (for the 14-day offline grace, PENDING Ko); nothing is sent to us or a server, and *"collect"* means transmitting off the device. So **No** for us. Details and citations: §9.1. **[UNVERIFIED]** whether the Play Billing Library itself (it bundles Google Data Transport) transmits anything that Play expects the app to declare: Google publishes no Data safety page for it that we could find (§9.1) **[KO]**. |
| **Health and fitness, Contacts, Photos and videos, Files and docs, Web browsing** | **No** | No | Not accessed. |
| **Calendar › Calendar events** | **No** | No | **Updated (PR #21):** `add_calendar_event` doesn't read or write the calendar itself; there's no calendar permission. It opens the calendar app's insert screen (`ACTION_INSERT`) pre-filled, and the user saves it. That's an on-device hand-off the user asked for (see §3a). **Re-checked at `cc5c809` (after #157):** still `ACTION_INSERT` with title, times and the optional location and description the user gave (`actions/.../tools/AddCalendarEventTool.kt:141-153`); no `READ_CALENDAR`/`WRITE_CALENDAR` in any source or merged manifest. `app/.../chat/AndroidPermissions.kt:54-55` and `core/.../permissions/PermissionRequester.kt:12` only recognise those names for routing. DS help defines this type as *"Information from a user's calendar such as events, event notes, and attendees"*; the app never reads the user's calendar, so there's nothing to collect. |

### 3b. Do emailed reports count as "collection"? (recommendation; **a reading, not legal advice**)

The report feature is PR #40, merged as `c81c9b4`. What `main` @ `b75c47b` does (`chat/.../report/`, `app/.../report/`):
- **Stored:** one JSON file per report in app-private `filesDir/reports/` (`ChatSession`; excluded from backup): id, created time, category, optional note (≤500 chars), the reply text, the user's previous message (included by default, can be unticked), the safety verdict, the model id (or `persona`/`intent`/`general`), the app version, and when an email or share app was opened. Nothing else from the chat.
- **Cap:** 200 reports. At the cap, saving is refused ("You have 200 saved reports. Delete some to save more."), and nothing is dropped.
- **Auto-delete on the phone: 90 days, as built.** `ReportStore.RETENTION_DAYS = 90`. `ReportsRepository.purgeExpired()` deletes every report whose `createdAtMillis` is more than 90 days before now. It runs when the chat session starts (first app use after the process starts) and before each save, so expired reports also free room under the cap. It uses the phone's wall clock; damaged files with no readable date are kept. There's no background job, so an expired report goes at the next app start or save. Settings › Safety & reports says: "Saved reports are deleted automatically after 90 days. Uninstalling the app or clearing its storage also deletes all reports." Users can also Delete or Delete all. The **mailbox** 90 days for emailed copies is separate and still **OPEN for Ko** (REPORTING.md §11 decision 2).
- **Sending:** only when the user taps **Send to developer… → Open email app** after a preview of the exact text (`ReportSender`). The app fires `ACTION_SENDTO` `mailto:` with `EXTRA_EMAIL` (string resource `report_email`, currently an empty placeholder, so `EXTRA_EMAIL` is omitted and no recipient is filled in), `EXTRA_SUBJECT` (`[<AppName> report] <CATEGORY> <id-8>`) and `EXTRA_TEXT` (the body, ≤8,000 chars). If there's no email app it tries an `ACTION_SEND` chooser, then copies the text to the clipboard. Plain text only, with no attachments.
- **Network:** the report code makes **no network requests**. `ReportingSourceRulesTest` fails the build if report sources use `java.net.`, `HttpURLConnection`, `okhttp`, `Socket`, `WebView`, `FileProvider`, etc. The email leaves the phone only if the user presses Send in their own email app.

**Strict reading: "not collected".** DS help defines collection as *"transmitting data from your app off a user's device."* Our app never transmits a report; the user's email app does, under its own terms, only after the user presses Send. The hand-off to the email app is an on-device transfer, but it's covered by the exemption for *"a specific user-initiated action, where the user reasonably expects the data to be shared"*. On this reading the form answer is "No data collected", like an ordinary "Contact us" mailto link.

**Cautious reading: "collected, optional".**
- The user-initiated exemption is in the **sharing** section and covers transfers *"to a third party"*. The email's destination is **us**, the first party, so that exemption doesn't remove collection.
- The closest FAQ (Google Drive/Dropbox) says "no collection" only when the data goes to the user's **own** account and *"your app never collects or accesses the data in question"*. Neither holds: our app reads the chat, composes the report and addresses it to the developer.
- We then keep and use it (triage, up to 90 days), which is not ephemeral.
- DS help also warns that *"When Google becomes aware of a discrepancy between your app behavior and your declaration, we may take appropriate action, including enforcement action."*

**Recommendation: take the cautious reading and declare it.** The strict reading is arguable on the literal definition, but it depends on the user's email app being the "transmitter", and Google hasn't confirmed that publicly. The facts that matter for a reviewer are that the app builds the message, addresses it to the developer, and the developer keeps it. Getting this wrong is lopsided: under-declaring risks enforcement and a blocked update, while over-declaring optional collection costs one line on the listing. Declare:
- **Messages › Other in-app messages**: collected, **optional** (*"a user chooses whether to manually provide"*), **not shared**, **not ephemeral**, purpose **App functionality** (safety moderation). Optionally also **Fraud prevention, security, and compliance**.
- **App activity › Other user-generated content** (the note): same answers.
- **Personal info › Email address**: same answers, because we receive and keep the sender's address.
- **App info and performance › Other app performance data** (app version, model id, verdict): same answers. It's cautious; dropping it is defensible because these describe the app, not the user.
- Everything else stays **No**. Saved, unsent reports are on-device only and are not declared.

If Ko prefers the strict reading anyway, change §2's first answer to **No**, drop these four rows, and keep the privacy policy's §3 wording (it describes the email either way).

## 3a. On-device hand-offs to other apps (PR #21)

DS help counts *"On-device transfer to another app"* as sharing, but exempts transfers *"based on a specific user-initiated action, where the user reasonably expects the data to be shared"*. Each hand-off below happens only because the user asked for that exact action, and goes only to the app that does it:

| Hand-off | Data passed | Answer |
|---|---|---|
| `set_alarm` / `start_timer` → clock app (`AlarmClock` intents) | Time or duration, optional label | **Not sharing** (user-initiated, expected) |
| `add_calendar_event` → calendar app (`ACTION_INSERT`) | Title, times, optional event location and description, all from the user's request (`AddCalendarEventTool.kt:147-151`). The event location is text the user gave, not the phone's location | **Not sharing** (user-initiated, expected; the user saves it there) |
| `open_app` → the named app | The app's package (launch) | **Not sharing** (user-initiated, expected) |
| `get_app` (#71) → Play Store, after **Allow** on a card (also offered when `open_app`, the clock or the calendar app is missing) | The app's package (`market://details?id=…`), or its name as a search term when the package isn't known; `play.google.com` in the browser if there's no Play Store app | **Not sharing** (user-initiated, expected) **[UNVERIFIED: the browser fallback sends the package or term to play.google.com; it's the user's own request, run by Google]** |

Reminder notifications are posted by the app itself through Android's notification system. That's not a transfer to another app.

## 4. Form B: "Data usage and handling" (for each **Yes** type above)

| Question (Console wording from the DS help CSV guide) | Answer |
|---|---|
| *"Is this data collected, shared, or both?"* | **Collected** |
| *"Is this data processed ephemerally?"* | **No**. Reports are kept up to 90 days. |
| *"Is this data required for your app, or can users choose whether it's collected?"* | **"Users can choose whether this data is collected"**. Nothing is sent unless the user taps Send in their email app. |
| *"Why is this user data collected? Select all that apply."* | **App functionality** (moderation of AI output, as required by the AI-Generated Content policy). Optionally also **Fraud prevention, security, and compliance**. **Not** Analytics, Developer communications, Advertising, Personalization or Account management. |

## 5. Model download requests (how they're treated)

Re-checked at `a760f76` (2026-10-30); line numbers re-checked at `cc5c809`. Code paths are under `chat/src/main/kotlin/com/kokannadian/companion/chat/llm/` unless another path is given.

**What the code does**

| Fact | Code |
|---|---|
| Only release (on-device model) builds can download it. Debug "placeholder" builds report `Unavailable` and never show the prompt | `chat/build.gradle.kts:10-14`, `:38`, `:61` (`BuildConfig.CHAT_NATIVE`); `app/.../chat/ChatSession.kt:173` (`engineAvailable = nativeCompiledIn && …`); `ModelSetup.kt:96`, `:119-122` |
| Opt-in: nothing downloads on its own. App start only loads a file that's already there | `ModelSetup.kt:24`, `:92-99`; `ChatSession.kt:253` ("never downloads by itself") |
| The download starts only from the user's **Download** tap on the chat card, which shows size, model name, licence and "Hugging Face" (`strings_model.xml:14`). The approval is single-use | `app/.../chat/ModelSetupCard.kt:87`, `:109` (Download), `:112` (Not now); `app/.../chat/ChatViewModel.kt:178-181`; `ModelSetup.kt:54-59`, `:115-117` |
| Wi-Fi is **recommended, not required**. On a metered network (or when unknown) the card warns about mobile data (`isActiveNetworkMetered`, the only use of `ACCESS_NETWORK_STATE`, §5a) | `app/.../chat/ChatViewModel.kt:176`, `:196-199`; `ModelSetupCard.kt:88-98`; `app/src/main/res/values/strings_model.xml:16-17` |
| One URL, pinned to a commit: `https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/91cad51170dc346986eccefdc2dd33a9da36ead9/qwen2.5-1.5b-instruct-q4_k_m.gguf`, 1,117,320,736 bytes, SHA-256 `6a1a2eb6…407e` | `ModelCatalog.kt:23`, `:26-29` |
| HTTPS only. Redirects are followed. `targetSdk` 36 with no `networkSecurityConfig` or `usesCleartextTraffic` anywhere, so Android blocks cleartext HTTP by default | `ModelDownloader.kt:93-94`; `app/build.gradle.kts:183`; `rg networkSecurityConfig\|usesCleartextTraffic` finds nothing outside docs |
| Request headers set by the app: `User-Agent: CompanionApp/<versionName>` (letters, digits and `.+-_` only, at most 40 chars, else `unknown`) and, when resuming, `Range: bytes=<n>-`. Nothing else: no cookies (no `CookieHandler` is installed), no query parameters, no body, no IDs. Android's `HttpURLConnection` adds only its standard transport headers (Host, Connection, Accept-Encoding) **[UNVERIFIED: not captured on a device]** | `ModelDownloader.kt:82-86`, `:95`, `:98`; `ChatSession.kt:174` (passes `BuildConfig.VERSION_NAME`) |
| Timeouts 15 s connect, 30 s read; any non-2xx status fails | `ModelDownloader.kt:96-97`, `:100` |
| Resume: writes `<file>.part`; a short read keeps it; the next attempt sends `Range`; if the server ignores `Range` (200 instead of 206) it starts over | `ModelDownloader.kt:33-43`, `:57-58`, `:101` |
| 3 attempts with backoff (2 s × n²). A checksum failure isn't retried | `ModelSetup.kt:78-79`, `:123-145` |
| Checksum: size and SHA-256 must match, else the `.part` is deleted and the file is never loaded; only then is it renamed into place. An existing complete file is re-verified before reuse | `ModelDownloader.kt:32`, `:59-64` |
| Storage: app-private `noBackupFilesDir/models/` (not in cloud backup or device transfer) | `app/.../chat/ChatSession.kt:170`; `ModelSetup.kt:87` |
| Removal: no in-app control. `unload()` frees memory but keeps the file; Clear storage or uninstall deletes it (§8, **L9**) | `ModelSetup.kt:149-155` |
| **Chat content never leaves the phone for a reply.** Once loaded, replies come from `LocalLlmBackend` → `LlamaNative` (JNI) → `llama_bridge.cpp`, which says "No network I/O anywhere" and includes only `jni.h`, the C++ standard library and `llama.h` (no `android/log.h`). LOGI/LOGE are no-op macros, and `log_cb` (installed with `llama_log_set`) discards everything, so native code writes no logs (R14; #405). llama.cpp is built without `common`, server, tools or OpenSSL, and CMake does not link liblog. The only network code in `:chat` is `ModelDownloader`, and it sends only the request above | `ChatSession.kt:157`, `:197`; `LocalLlmBackend.kt:13-34`; `LlamaNative.kt:9-16`; `chat/src/main/cpp/llama_bridge.cpp:6-14`, `:16-23`, `:38-43`, `:104`; `chat/src/main/cpp/CMakeLists.txt:16-28`, `:52-53`; `ModelDownloader.kt:14`. Also: `nm -D --undefined-only` on `libcompanion_llama.so` (arm64, from a native debug build with the same `CMakeLists.txt`) lists no `socket`, `connect`, `getaddrinfo`, `send`/`recv`, curl or SSL symbol |

**What the host sees (live check, 2026-10-30 07:31 UTC-6)**
- `curl -sI` of the pinned URL: `HTTP/2 302` to `https://us.aws.cdn.hf.co/xet-bridge-us/…?…user_id=public&X-Xet-Cas-Uid=public&xip=…` (a signed CDN link generated by Hugging Face; the app adds none of these parameters). Headers include `x-repo-commit: 91cad51170dc346986eccefdc2dd33a9da36ead9`, `x-linked-size: 1117320736`, `x-linked-etag` (the SHA-256) and `accept-ranges: bytes`; a `Range` request to the CDN returned `206`. What `xip` holds is **[UNVERIFIED]** (it may encode the client IP); the CDN host may vary by region **[UNVERIFIED]**.
- So Hugging Face (huggingface.co) and its CDN receive the phone's **IP address**, the file requested, the time, the TLS handshake and the generic User-Agent. No account or cookie: the app never signs in to Hugging Face.
- Hugging Face's privacy policy ([huggingface.co/privacy](https://huggingface.co/privacy), "Effective Date: March 28, 2023", read 2026-10-30): *"The Company automatically records information from your use of the Services such as: information about your Use of the Services, your session (date, location), your IP address, information from cookies, especially your login information, your preferences, information about your device: type, model, version, operating system, browser"*; *"The Company and its servers are located in the United States."*; kept *"as long as necessary to deliver the Services…"*. We don't receive these logs.

**How Play's definitions apply** (DS help, [answer/10787469](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en), re-read 2026-10-30)
- *"'Collect' means transmitting data from your app off a user's device."* The app transmits only the request (URL, User-Agent, `Range`). None of it is user data: the URL and User-Agent are the same for every user of a build. We, the first party, receive nothing.
- *"User data accessed by your app that is only processed locally on the user's device and not sent off device does not need to be disclosed."* That covers the chat: typed text and replies are processed only by the on-device model (table above).
- *"'Sharing' refers to transferring user data collected from your app to a third party."* We collect nothing here, so there's nothing to share. The download also happens only on *"a specific user-initiated action"* (the Download tap, which names Hugging Face), one of the listed sharing exemptions.
- The IP address: DS help says *"Approximate location that is inferred, such as via IP address or Access Point Name, must be disclosed here."* We never infer location. But Hugging Face's policy says it records the IP and "session (date, location)". Play's libraries note says SDK data counts *"irrespective of whether data is transmitted to you or a third-party server"*, but the downloader is our own code, not an SDK, and no FAQ covers "IP seen by a third-party static-file host" **[UNVERIFIED]**.
- **Answer: not declared (recommended), Ko decides: [KO-DECISIONS](KO-DECISIONS.md) C20.** Fallback if Ko or a reviewer reads it the other way: **Location › Approximate location: Shared, optional, App functionality, ephemeral** (the same answer then covers the Piper voice and CMUdict downloads, §5b). Hosting the model ourselves wouldn't change the reading: our host would see the IP too.

## 5b. Piper voice downloads (PR #37, merged as `f81fc0f`)

`main` has optional Piper voices (63–114 MB each) plus a CMUdict pronunciation dictionary (3.6 MB), re-checked against `main` @ `b75c47b`. Details, URLs and pins: PRIVACY.md A.7.
- They're user-approved HTTPS GETs: the user taps **Download**, then confirms a dialog showing size, source and licence. The approval is enforced in code (single-use `ApprovedDownload`).
- Hosts: **Hugging Face** (`huggingface.co`, redirected to its CDN `us.aws.cdn.hf.co` or to `huggingface.co/api/resolve-cache/…`) for the voices, and **GitHub** (`raw.githubusercontent.com`) for CMUdict.
- The request carries no user data: no chat text, settings, account or identifiers. Headers: a generic `User-Agent: CompanionApp/<versionName>` (no device model or Android version) and `Range` when resuming. The hosts see the IP and that User-Agent, inherent to any HTTP request (as in §5).
- The downloaded files are public voice data, checked against a pinned SHA-256 and stored app-private in `noBackupFilesDir`. Nothing about the user is uploaded.
- **Answer: not collection or sharing, so no form change.** The reasoning is the same as §5: the app transmits nothing off the device beyond the request itself, so nothing is "collected"; and since we collect nothing, nothing is "shared" with a third party. Adding a second host (GitHub) doesn't change that. Speech synthesis runs on the device, so reply text never leaves it.
- Same **[UNVERIFIED]** caveat and fallback as §5 (Approximate location: Shared, optional, App functionality, ephemeral) if a reviewer reads host-side IP logging differently.
- Re-checked after #37 merged: nothing else is sent. If the downloader ever starts sending anything else (e.g. an identifier or a custom header with user info), revisit this.

## 5a. Permissions added by PR #21

Per DS help, *"You do not need to declare collection or sharing unless data is actually collected and/or shared."* None of the four new permissions transmits data (a fifth, added later, is at the end of the list):
- `POST_NOTIFICATIONS`: shows reminder text on the device.
- `SCHEDULE_EXACT_ALARM`: timing only. (`USE_EXACT_ALARM` is **not** declared; see PRIVACY.md A.6 for the Play policy check.)
- `RECEIVE_BOOT_COMPLETED`: re-arms local reminders after a reboot.
- `SET_ALARM`: hand-off to the clock app.

- `ACCESS_NETWORK_STATE` (**added with #126, not by PR #21; listed here at `cc5c809`**): `app/src/main/AndroidManifest.xml:13`. A normal permission, used only to ask Android whether the network is metered before the model download (`app/.../chat/ChatViewModel.kt:196-199`). The answer stays on the phone and is shown as the mobile-data warning; nothing is sent.

**Update (`cc5c809`, #150 and #164):** before setting a reminder, the app also checks on the device whether its notifications, or its Reminders channel, are switched off (`actions/.../platform/AndroidPlatform.kt:30`, `:36-40`). If so it saves nothing and offers Android's notification settings page (`actions/.../tools/SetReminderTool.kt:194-211`). No new permission, and nothing leaves the device.

**Update (`dd752be`):** since PR #43 the first two are actually requested (onboarding, the chat card, `PermissionsActivity`; PRIVACY.md A.6), and the tools are reachable from the chat. That changes nothing here: requesting a permission doesn't transmit anything.

So **no Data safety change**. They still have to be justified under Play's permissions policy, and the privacy policy §5 now explains each one.

## 5c. Permissions added by the overlay PR (#56, merged as `6222ec6`; checked at `13d319c`)

The floating home-screen overlay is **opt-in and off by default** (docs/OVERLAY-ACTIONS.md Part 1). None of these permissions collects or transmits data:
- `SYSTEM_ALERT_WINDOW`: "Display over other apps", granted by the user in Settings only after they switch on "Show Maya on your home screen". It draws Maya's small window (and her bubble, the double-tap menu and the "×" stop target). The overlay never reads the screen or other apps' content.
- `FOREGROUND_SERVICE`: keeps `OverlayService` running while the companion is on the home screen, with a low-importance notification (Hide/Show, Stop). If the user has refused notifications, Android doesn't show it ([KNOWN-ISSUES K11](qa/KNOWN-ISSUES.md#k11), Ko's decision; `OverlayService.kt:307`). Wording only; no form answer changes.
- `FOREGROUND_SERVICE_SPECIAL_USE`: the Android 14+ type for that service (`foregroundServiceType="specialUse"`, `PROPERTY_SPECIAL_USE_FGS_SUBTYPE = floating_companion_overlay`). Play Console justification: *"A user-enabled floating companion avatar drawn over other apps. The user turns it on in the app, can hide or stop it from its notification or by dropping it on a stop target, and it never starts at boot. No other foreground service type covers a user-visible overlay companion."*

No microphone or camera FGS type (confirmed in the merged `playRelease` manifest at `13d319c`). The overlay records nothing. A long-press (450 ms, no approval card pending) always starts the app's own push-to-talk activity (`OverlayHooks.ACTION_PUSH_TO_TALK` = `com.kokannadian.companion.action.PUSH_TO_TALK`, this package only, `FLAG_ACTIVITY_NEW_TASK`; the screen is Companion Voice's `PushToTalkActivity`, PR #55), which records only while visible and held; `OverlayHooks.voice`, if set, only gets start/end/cancel for mood and UI. If nothing resolves she says "Voice chat isn't ready yet". The service itself never records, so the microphone is only used from a foreground activity, through the existing in-app path (RECORD_AUDIO, §5a). `scripts/check-permissions.sh` fails if the overlay service's FGS type is anything but `specialUse` or `FOREGROUND_SERVICE_MICROPHONE` is declared. So **no Data safety change**; the Play permissions declaration needs the special-use justification above (full text in PLAY_SUBMISSION.md §1.3). The `play` and `direct` flavors declare the same permissions (PRIVACY.md A.8).

**Resolved (`feature/overlay-followups`):** the overlay switch's explanation now says "{companion} never listens from the home screen. Long-press {companion} to open voice chat in the app." (the companion's name, e.g. "Maya never listens…") (`OverlayCopy.EXPLAIN_LISTENING`; PRIVACY.md Part C item 12).

## 5d. Overlay push-to-talk (feature/overlay-voice): no new permissions

**At `32a8ca3`:** the long-press opens this screen since #62; #66 added the age/notice gate, unspoken crisis cards and the R1 label there; #64 deleted the never-declared `PushToTalkService`, `MicForeground` and `MicPermissionActivity` ("Deletions approved by Ko"). The merged `playRelease` manifest still has no `FOREGROUND_SERVICE_MICROPHONE`. No change to these answers.

A long-press on the overlay opens the app's push-to-talk screen (`PushToTalkActivity`, not exported, reached only by
the app's own package-scoped `ACTION_PUSH_TO_TALK`). The mic is used
only there, while the user holds its button and the screen is visible, with the existing `RECORD_AUDIO`. The overlay
service never opens the mic: no `microphone` foreground-service type and no `FOREGROUND_SERVICE_MICROPHONE`. Only the
overlay's `specialUse` FGS (5c) remains. Audio isn't stored or sent. Speech-to-text runs on the device unless the user
turned on online recognition in Voice settings (then the system recognizer may send audio to its provider, the same as
in-app push-to-talk). The transcript becomes a normal chat message on the device.

**No new Data safety type** and no new Play Console foreground-service declaration.

## 5e. Safety features added by PR #59 (checked at `be2f783`)

- **Stored on the device only** (`app/.../safety/SafetyPrefs.kt`, `SharedPreferences("safety")`, excluded from backup and device transfer):
  - the age result: `age_confirmed_adult` + `age_confirmed_on`, or `age_under_18_locked` (never the birth year);
  - `onboarding_notice_acknowledged`;
  - `last_activity_at` and `ai_notice_last_shown_at` (timestamps, no text);
  - `crisis_referrals_shown` (a count).
- **Not transmitted.** None of it is sent anywhere: there's no network code in `app/.../safety/` or `chat/.../compliance/`, and none of it is in report emails. A message flagged by the crisis check is kept in memory only and kept out of reports. The answers in §3 don't change, apart from the new **No** row for the age answer.
- **Crisis-card buttons** open the dialer (`ACTION_DIAL`), messages app (`SENDTO`) or browser (`VIEW`) with a crisis line's number or URL. Nothing about the user is passed, and it only happens when the user taps, so it's **not sharing** under the §3a reading.
- **No new permissions:** `TelephonyManager.getSimCountryIso()` needs none; `ACTION_DIAL` needs no `CALL_PHONE`, and `SENDTO` needs no `SEND_SMS`. No new SDK.
- **Would change the form:** sending the crisis-card count anywhere (CA/WA/OR reporting, STORE.md OPEN-2), or adding Play Age Signals (R8).

## 5f. Get-app offers (PR #71, merged as `32a8ca3`): no new permissions

- **Permissions:** none added. No `QUERY_ALL_PACKAGES`, no `REQUEST_INSTALL_PACKAGES`, no new `<queries>`: it reuses the MAIN/LAUNCHER `<queries>` from PR #21 (`actions/src/main/AndroidManifest.xml`, unchanged). `NoInstallPermissionsTest` checks the merged manifest and every module manifest for both permissions. The app never installs anything; the user does that in the Play Store.
- **Hand-off:** see §3a. Not sharing.
- **Stored on the device:** when the offer came from another request (`open_app`, `set_alarm`, `start_timer`, `add_calendar_event`), that request's tool name and arguments (for example an alarm label or a calendar event's title and details), the app's name and package, and the time are kept in `SharedPreferences("companion_get_app")`, key `pending_resume` (`actions/.../apps/PendingResume.kt`), so Maya can offer to finish it, on a **new** approval card, when the user comes back and the app is installed. It's dropped once offered, or when found older than 30 minutes (`GetApp.RESUME_TTL_MILLIS`; checked when a chat screen opens). App-private and excluded from backup and device transfer (all domains are excluded). It never leaves the phone, so under "only processed locally" it isn't collected.

## 5g. Device guards (#143, merged as `f7933b7`), checked at `c04b0d8`: on-device only

- **Free storage:** `StorageManager.getAllocatableBytes`, or `StatFs` as a fallback, and the volume size from `StatFs` (`app/.../chat/ModelStorage.kt:21-31`), compared with what's left to download plus clamp(10% of the volume, 500 MB, 2 GB) (`chat/.../llm/DeviceGuards.kt:16-55`; `ModelSetup.kt:184`); `StorageManager.allocateBytes` then asks the system to free that much (`ModelStorage.kt:34-56`). Used in memory; never stored or sent.
- **RAM:** `ActivityManager.getMemoryInfo` and `isLowRamDevice` (`ChatSession.kt:237-240`), judged by `RamPolicy` (`DeviceGuards.kt:79-107`). Used in memory; never stored or sent. Not a device ID.
- **Loading-crash count:** `LoadMarker` writes `"count@versionCode"` to `model-loading.marker` (`DeviceGuards.kt:141-152`) in `noBackupFilesDir/models` (`ChatSession.kt:178`), so it is app-private and not backed up. Cleared by Clear storage, a finished load or an app update (`DeviceGuards.kt:110-119`). It is close to DS help's Crash logs example (*"the number of times your app has crashed"*), but it never leaves the device, so under "only processed locally" (§0) **Crash logs stays No**.
- **Reports:** the report code (`chat/.../report/`) doesn't reference `LoadMarker`, `DeviceMemory`, `totalMem` or `availMem` (`git grep` at `c04b0d8`), so §3b is unchanged.
- **Permissions:** none added. `git diff f7933b7^1 f7933b7 -- '*AndroidManifest.xml' '*.gradle.kts'` is empty.
- **TTS audio (Audio row):** on `main` the system voice only calls `TextToSpeech.speak` (`voice/.../android/AndroidTtsEngine.kt:24`), and Piper streams chunks (`PiperTtsEngine.kt:120`) to an `AudioTrack` in `MODE_STREAM` (`:186`). No `synthesizeToFile`, `MediaRecorder`, `GeneratedAudio` or `MODE_STATIC` in any `src/main` (`git grep` at `c04b0d8`). **Guard on `main` since #194 (`2506457`):** `voice/src/test/kotlin/com/kokannadian/companion/voice/TtsNeverStoredTest.kt` fails if any of those, or another audio sink, appears in `app/`, `voice/` or `core/` main code (`:44`, patterns at `:121-126`), or if code that speaks writes a file (`:65`). `app/src/test/kotlin/com/kokannadian/companion/app/chat/TtsNeverStoredRuntimeTest.kt` checks that a spoken reply calls no `synthesizeToFile` and leaves no new or changed file in the app's data, cache, files or external dirs (`:93`, `:111`). Tests and `docs/VOICE.md:328-356` only; no answer depends on it.
- **Merged (#196, `0c6e261`):** an `ai_written` flag in the same app-private reminder and note files (§3, Other user-generated content). **Only model tool-call items are labelled.** The `ai_written` flag and the visible label mark only reminders and notes created by a tool call the chat model emitted (AI-generated). Items the user types themselves, and items the fixed-phrase intent parser (`IntentParser`) builds from the user's words, count as the user's own words and get no label. Set: `chat/…/ChatController.kt:770` and `chat/…/ChatEngine.kt:39` pass `CallOrigin.MODEL`; the tools store `aiWritten = origin == CallOrigin.MODEL` (`actions/…/tools/SetReminderTool.kt:237`, `CreateNoteTool.kt:61`, `EditReminderTool.kt:202`). Not set: the intent parser's calls (`ChatController.kt:733`, parser at `:178`), the app's own re-offered card (`:893`) and the Reminders & Notes screen (`app/…/lists/RemindersNotesViewModel.kt:181`, `:225`) pass `CallOrigin.USER`. Shown: the list label (`app/…/lists/RemindersNotesScreen.kt:200`, `:290`) and the notification subText (`actions/…/reminders/AndroidReminderNotifier.kt:118`, `:170`). The companion-name copy for a fresh process (`CompanionNameMirror`, prefs `ai_written_label`, `actions/…/reminders/CompanionNameMirror.kt:13`, `MODE_PRIVATE` at `:19`, `:28`) stays on the device: `allowBackup="false"` (`app/src/main/AndroidManifest.xml:16`), and every `sharedpref` domain is excluded from backup and device transfer (`app/src/main/res/xml/backup_rules.xml:10`, `:15`; `data_extraction_rules.xml:13`, `:18`, `:24`, `:29`). Report emails don't include it: `ai_written` doesn't appear in `chat/…/report/`. It stays on the device, so **no answer changes**.

## 6. Things that would change these answers

- Adding any SDK (analytics, crash reporting, ads, Firebase, Play Integrity, etc.), a direct HTTPS report submit (REPORTING.md §1 fallback), cloud STT or TTS of our own, or accounts.
- Changing the "Allow online speech recognition" default (`allow_online_recognition`) to on, or removing the setting: no form change under our reading, but it does change privacy policy §1.
- Making voice or model downloads automatic, or sending anything with them beyond the file request (e.g. an install ID, usage stats or a custom header with user info). A cloud TTS voice would also change the answers. Same for a cloud or "hybrid" chat model, or a model host that needs a sign-in or token.
- Changing report contents (REPORTING.md §3). Keep §3 of this file in sync.
- Sending a purchase token, order ID or anything else about the purchase off the device (server-side verification, Real-time developer notifications tied to a user, or adding it to a report): **Financial info › Purchase history** would then be collected (§9.1).
- Sending any device-guard value off the device (total or free RAM, free storage, the `LoadMarker` loading-crash count, §5g), including in an emailed report: Crash logs or Diagnostics would then need a fresh look.
- Syncing or backing up reminders or notes to any server (including adding cloud backup), sending the installed-apps list to a server, or using a cloud model that receives reminder or note text.

## 7. Uncertain items (summary)

1. **Emailed reports as "collected":** **recommended** (§3b; a reading, not legal advice). The strict reading ("No data collected") is set out there too. Ko decides (REPORTING.md decision 4).
2. **Encryption-in-transit badge** for email: depends on the mail providers. Recommend **No** unless confirmed.
3. **Email address** and **app-version diagnostics** inside reports: declared cautiously.
4. **Opt-in online speech recognition audio** ("Allow online speech recognition", off by default): not declared, because it's sent by a system service rather than our app or its SDKs, and only after the user opts in.
5. **IP and generic User-Agent at the download hosts** (Hugging Face for the model and voices, GitHub for CMUdict, PR #37): not declared (§5, §5b). Re-checked for the model download at `a760f76`; Ko decides (**C20**).
6. `RECORD_AUDIO` and `INTERNET` were declared but unused when this list was written. **Update (`b75c47b`):** `INTERNET` is now used by the optional Piper voice downloads (PR #37). `RECORD_AUDIO` is used too: PR #34 wired the chat Mic button, which requests it on first tap (PRIVACY.md A.3). Both permissions are now used, so the permissions-policy concern is resolved.
7. **On-device hand-offs** (clock, calendar, Play Store): treated as user-initiated, not sharing (§3a).
8. **Resolved (PR #43, `b8eefea`):** `POST_NOTIFICATIONS` and `SCHEDULE_EXACT_ALARM` used to be declared but never requested. `ActivityPermissionRequester` now requests both (PRIVACY.md A.6, Part C item 4).

## 8. Data deletion and account deletion (checked live 2026-10-30)

Read on 2026-10-30 from the three Play Console Help pages under "Sources" (the FAQ answers were read from the page HTML, because they're collapsed on the page). **[NOT LEGAL ADVICE]**: this is our reading of Google's text.

**What Google says (quoted):**
- Account deletion applies only to apps with account creation ([answer/13327111](https://support.google.com/googleplay/android-developer/answer/13327111?hl=en)): *"If your app allows users to create an account from within your app, our User data policy requires that it must also allow users to request for their account to be deleted."* Overview: *"1. All developers must complete new Data deletion questions in the Data safety form on the App content page in Play Console. 2. If your app enables account creation, you must: provide users with an in-app path to delete their app accounts and associated data; and provide a web link resource where users can request app account deletion and associated data deletion."*
- Offline accounts are out of scope (same page): *"An app account is a unique user identity that developers provide as a user-facing feature to serve the user across applications and/or devices (can often include use of usernames, email addresses, and passwords)…"* and *"As a reminder, accounts that are created and operated offline are not app accounts and do not fall within policy scope."*
- The deletion questions are still required (same page, FAQ): *"Yes, all developers will be prompted and required to answer a new set of questions in the Data safety form focused around deletion practices. If your app is within the scope of the policy requirements, you must disclose if your app provides account deletion and provide the web link within your Data safety form in Play Console."*
- Policy text ([answer/10144311](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en), "Account Deletion Requirement › Full Policy"): *"If your app allows users to create an account from within your app, then it must also allow users to request for their account to be deleted. Users must have a readily discoverable option to initiate app account deletion from within your app and outside of your app (for example, by visiting your website). A link to this web resource must be entered in the designated URL form field within Play Console."*
- Data deletion question ([answer/10787469](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en), form steps 4–5): *"If your app collects or shares any of the required user data types, select Yes. If not, select No."* Then *"If you selected Yes, confirm the following by answering Yes or No: … Whether or not you provide a way for users to request that their data is deleted."* FAQ: *"As part of completing the Data safety form, you are required to indicate if you provide such a mechanism."* *"There is no prescribed mechanism… Common examples… in-app features, contact forms, or a dedicated email alias."* Badge: *"provide users with a mechanism to request data deletion; or automatically initiate deletion or anonymization of collected data within 90 days of collection."*

**Our app (checked in code at `c1bb4d6`):** no sign-in or account of any kind. The only user data that leaves the phone is a report the user chooses to email (`ReportSender.kt`, `ACTION_SENDTO`). On the phone the user can delete:
- reminders and notes: **Settings › Reminders & Notes** (Cancel / Delete; `RemindersNotesScreen.kt`, `delete_note`, PR #62);
- saved reports: **Settings › Safety & reports** (Delete / Delete all reports; `ReportStore.deleteAll`), plus the 90-day auto-delete;
- Piper voices: **Settings › Voice** (Remove, Clear partial download; `PiperVoiceManager.remove` / `clearPartial`);
- the downloaded chat model (about 1.1 GB, release builds): **no in-app control** (`ModelSetup.kt:147-153` keeps the file); only Clear storage or uninstall (**L9**). It's public model data, not user data;
- everything: Clear storage or uninstall.

Chats are held only in memory. Alarms, timers and calendar events live in the clock and calendar apps (§3a).

**Answers:**

| Question | Answer |
|---|---|
| Account-deletion web URL | **Not required.** No accounts, so we're out of scope. |
| *"Does your app allow users to create an account?"* (wording from third-party guides, **[UNVERIFIED]**: Google doesn't publish the Console's exact wording) | **No** |
| *"Do you provide a way for users to request that their data is deleted?"* | **Form A** (nothing collected): the question doesn't appear (step 5 is only asked after **Yes**). **Form B** (emailed reports declared, C9): **Yes**, by email to `{{contact_email}}` (a "dedicated email alias" is an accepted mechanism), and the mailbox deletes reports within 90 days (C8, **OPEN for Ko**). This matches §2. |

**Is a separate data-deletion page needed?** Not required, and not recommended now. The published privacy policy §6 ("Deleting your information", `site/privacy.html`) and the support FAQ ("How do I delete my data?", `site/support.html`) already cover:
- uninstalling;
- Clear storage;
- every in-app delete control;
- clock and calendar entries;
- Piper voices;
- emailed reports.

If Ko still wants a deletion link (for example in the listing), use the privacy policy's §6 anchor. Google accepts an anchor link to an existing policy section for the account-deletion URL (13327111: *"the data deletion section should be highlighted and reasonably prominent (for example, through an anchor link)"*). Revisit this if accounts, sync or a server-side report store are added (§6).

**Fixed in this check:** privacy policy §6 (and the French summary) said notes couldn't be deleted in the app. They can, since PR #62. Part C item 5 is updated too.

## 9. Re-check at `fda17657` (2026-11-15): Play Billing, model download, voice, SDKs and `INTERNET`

**Result: no form answer changes.** Form B (§1–§4) stands as written. Every claim below was re-read in the code at `fda17657`, and line numbers are at that commit; §5's line numbers are from `cc5c809`, and 9.2 gives the current ones. Nothing was submitted to Play.

### 9.0 Google pages read on 2026-11-15

Each page was fetched with `curl` or WebFetch on 2026-11-15. The quotes used in this file are on these pages as of that date.

| Page | URL | Used for |
|---|---|---|
| Provide information for Google Play's Data safety section ("DS help") | https://support.google.com/googleplay/android-developer/answer/10787469?hl=en | §0 definitions (all still on the page), the payment-service FAQ (9.1), and SDK data (9.1, 9.4) |
| User Data policy | https://support.google.com/googleplay/android-developer/answer/10144311?hl=en | 9.5 and the privacy-policy rule (9.7) |
| AI-Generated Content policy | https://support.google.com/googleplay/android-developer/answer/13985936?hl=en | [PLAY_SUBMISSION §3.4](PLAY_SUBMISSION.md#34-ai-generated-content-answers-re-checked-at-fda17657-2026-11-15) |
| Prepare your app for review (the App content page) | https://support.google.com/googleplay/android-developer/answer/9859455?hl=en | PLAY_SUBMISSION §3.4 |
| Declaring AI-generated content in Play Console | https://support.google.com/googleplay/android-developer/answer/17262077?hl=en | PLAY_SUBMISSION §3.3 and §3.4 |
| Declare your app's data use (Android Developers; "Last updated 2026-03-06 UTC") | https://developer.android.com/privacy-and-security/declare-data-use | 9.1: lists *"Uses Google Play's Billing Library"* as an example of how an app *"may access user data related to financial information"* |
| Prepare for Google Play's data disclosure requirements (Google Play services; "Last updated 2025-08-07 UTC") | https://developers.google.com/android/guides/play-data-disclosure | 9.1: covers `play-services-base`, `-basement`, `-oss-licenses` and `-tasks` only |
| Google Play SDK Index: Google Play Billing | https://play.google.com/sdks/details/com-android-billingclient-billing | 9.1: shows 9.1.0 as the latest version, and no link to Data safety guidance |

### 9.1 Play Billing (#315; `:licensing`, `:licensing-play`)

**What the code does**

| Fact | Code |
|---|---|
| Billing is opt-in at build time. `-PplayBilling=true` adds `:licensing-play` to `playReleaseImplementation` only. Without the flag, `BillingGateways.create` returns `UnavailableBillingGateway`, and debug and test builds never contain the library | `app/build.gradle.kts:62`, `:515-519`; `app/src/billingPlay/kotlin/com/kokannadian/companion/app/licensing/BillingGateways.kt:11`; `app/src/billingOff/kotlin/com/kokannadian/companion/app/licensing/BillingGateways.kt:13`; `licensing-play/build.gradle.kts:2` |
| The product ID comes from `-PunlockProductId`. The placeholder is `TODO_KO_full_unlock`, and a billing build refuses to run with it. It's passed to the app as `BuildConfig.UNLOCK_PRODUCT_ID` | `app/build.gradle.kts:63-75`, `:232` |
| The library is `com.android.billingclient:billing` 9.1.0 | `gradle/libs.versions.toml:25`, `:60`; `licensing-play/build.gradle.kts:22` |
| One-time product (`INAPP`) only | `licensing-play/src/main/kotlin/com/kokannadian/companion/licensing/play/PlayStoreBillingClient.kt:72`, `:109` |
| The payment sheet is Google's (`launchBillingFlow`). The app never sees card or payment details | `PlayStoreBillingClient.kt:87-105` |
| What the app reads from Play, in memory only: the product's formatted price, and for each purchase its products, purchase token, state and whether it's acknowledged. It acknowledges with the token | `PlayStoreBillingClient.kt:66-85`, `:107-119`, `:129-140` |
| What the app stores: the trial counters, `full_unlock_owned`, and `full_unlock_verified_at_consumed_ms` (when the store last confirmed the unlock, measured on the trial clock). It stores no token, order ID or price. They're kept in the `licensing` DataStore, which is excluded from backup and device transfer | `licensing/src/main/kotlin/com/kokannadian/companion/licensing/TrialEntitlementRepository.kt:76-83`; `licensing/.../android/TrialDataStore.kt:13`; `app/src/main/AndroidManifest.xml:16` (`allowBackup="false"`); `app/src/main/res/xml/backup_rules.xml:8`; `data_extraction_rules.xml:11`, `:22` |
| No server. The code says *"On-device only: there is no server-side verification of the purchase token"*. There's no network code in `licensing/` or `licensing-play/`: a `git grep` of main Kotlin sources for `java.net.`, `HttpURLConnection`, `okhttp`, `Socket(`, `WebView` and `URL(` finds only four files, none in licensing (9.5) | `licensing/.../billing/PlayBillingGateway.kt:21` |
| Restore runs on every resume, and a refund removes the unlock | `app/src/main/kotlin/com/kokannadian/companion/app/licensing/Licensing.kt:73-81` (`ResumeSync`); `licensing/.../billing/UnlockCoordinator.kt:53-57`, `:72` |
| **Offline grace: 14 days, PENDING Ko.** A cached unlock stays valid for 14 days after the store last confirmed it. After that the trial rules apply until the store confirms it again. This is a time stamp on the phone, and nothing is sent. Changing the number changes no form answer ([KO-OPEN-DECISIONS](KO-OPEN-DECISIONS.md)) | `licensing/.../OfflineGrace.kt:22`, `:26`; `TrialAccounting.kt:99-103` |
| Debug and tester builds are always unlocked (K13), so none of this runs there | `OfflineGrace.kt:19-20`; `app/build.gradle.kts:205-210` |

**Google's processing and ours (DS help, re-read 2026-11-15)**
- **Google's processing:** *"If your app uses a payment service such as PayPal, Google Pay, Google Play's billing system, or similar services to complete payment transactions, you don't need to declare collection of the data that the payment service collects in connection with its processing of financial transactions, such as a credit card number, if the following conditions are met: Your app never accesses this information; and The payment service collects this information directly from the user, and collection is governed by that service's terms."*
- **What to check on our side:** *"You should also consider whether your app collects other financial information, like purchase history, and whether your app receives any relevant data from the payments service, for example for risk and anti-fraud purposes."*
- **SDKs count:** collection *"includes user data transmitted off device from your app by libraries and/or SDKs used in your app, irrespective of whether data is transmitted to you or a third-party server."*

**Answers**

| Data type | Collected | Shared | Why |
|---|---|---|---|
| Financial info › **User payment info** | **No** | No | Both conditions hold. Google's sheet collects payment details directly under Google Play's terms (`PlayStoreBillingClient.kt:104`), and the app never accesses them. This is Google's processing, not ours |
| Financial info › **Purchase history** | **No** (proposed) | No | The app does receive data from the payment service (product, token, state), but it uses it only on the phone and keeps only the unlock flag and its time (table above). Nothing leaves the device through our code, so it isn't "collected". Google Play's own record of the purchase is Google's, as the payment service |
| Financial info › Credit score, Other financial info | **No** | No | Not accessed |

**[UNVERIFIED], question for Ko:** what the Play Billing Library itself sends. Billing 9.1.0 pulls in `play-services-base`, `-basement`, `-tasks`, `-location` and `-places-placereport`, plus Google Data Transport (`transport-api`, `-backend-cct`, `-runtime`) and `firebase-encoders` ([NOTICES-REVIEW.md:136](NOTICES-REVIEW.md)). Google's Play services page says only that *"The Google Play services SDKs listed in the preceding sections don't collect any end-user data"*, and it lists base, basement, OSS licenses and tasks. It doesn't cover the Billing Library, `-location`, `-places-placereport` or Data Transport. The SDK Index page for Billing shows no Data safety guidance link. We found no Google page saying what, if anything, the library sends. Until that's settled, the answer stays **No**. If Ko wants it checked first, capture the network traffic of a `-PplayBilling=true` build on a licence-tester phone, or ask Play developer support. If the library turns out to send purchase or diagnostic data, declare **Purchase history** (and **Diagnostics**, if relevant) as collected, purpose **App functionality**.

### 9.2 Model download (current line numbers; §5 has the full analysis)

| Fact | Code at `fda17657` |
|---|---|
| Where it comes from: one Hugging Face URL, pinned to a commit, with its size and SHA-256 | `chat/src/main/kotlin/com/kokannadian/companion/chat/llm/ModelCatalog.kt:27`, `:29`, `:30` |
| What's sent: an HTTPS GET with a generic `User-Agent: CompanionApp/<versionName>` and, when resuming, `Range`. Redirects are followed. Timeouts are 15 s to connect and 30 s to read. No cookies, query parameters, body or IDs | `chat/.../llm/ModelDownloader.kt:83-86`, `:93-98`; the version comes from `app/src/main/kotlin/com/kokannadian/companion/app/chat/ChatSession.kt:183` |
| Only after the user taps **Download** on a card that names Hugging Face. The approval is single-use, and the app never downloads on its own | `app/src/main/res/values/strings_model.xml:14`; `chat/.../llm/ModelSetup.kt:63-73`, `:187-189`; `ChatSession.kt:295` |
| The metered-network check stays on the phone | `app/.../chat/ChatViewModel.kt:204` |
| Stored app-private in `noBackupFilesDir/models` | `ChatSession.kt:179` |
| Replies are made on the phone: `LocalLlmBackend` over llama.cpp, and the bridge says *"No network I/O anywhere"* | `ChatSession.kt:187`; `chat/src/main/cpp/llama_bridge.cpp:6` |

**What leaves the phone:** only the file request. Nothing about the user is in it, and chats never leave the phone. Hugging Face and its CDN see the phone's IP address as part of the connection. **Answers unchanged:** not collected and not shared. Whether the IP the host sees counts as Approximate location is still [KO-DECISIONS](KO-DECISIONS.md) **C20** (§5).

### 9.3 Voice (speech-to-text, text-to-speech, microphone)

- **Speech-to-text is on the phone by default.** The app uses `createOnDeviceSpeechRecognizer` when `isOnDeviceRecognitionAvailable` is true. It uses the system recognizer, which may be online, only if `allowOnline()` is true, and that setting is off by default. Every request sets `EXTRA_PREFER_OFFLINE` (`voice/src/main/kotlin/com/kokannadian/companion/voice/android/AndroidRecognizerEngine.kt:66-82`, `:90`; `VoiceSettings.kt:17`; key `allow_online_recognition`, default false, `VoiceSettingsRepository.kt:94`, `:113`). If the user opts in, the audio goes to the system speech service under its provider's terms, and our code never receives or sends raw audio (§3 Audio row, §7 item 4).
- **Microphone:** `RECORD_AUDIO` (`voice/src/main/AndroidManifest.xml:5`), with the microphone feature marked optional (`:9-11`). The app checks the permission at runtime (`voice/.../android/VoiceFactory.kt:69`) and asks for it only when the mic is used (`VoiceController.kt:31`, `:390`). There's no microphone foreground-service type, and the overlay never records (§5c, §5d).
- **Text-to-speech:** the system engine (`voice/.../android/AndroidTtsEngine.kt:29`, `:129`). The voice list offers only voices that don't need a network connection (`:45`). **[UNVERIFIED]:** when no voice is picked, the engine's own default voice is used (`:38`, `:55`), and the app doesn't control whether the engine runs it on the phone (PRIVACY.md:286 already says this). Piper voices run on the phone through sherpa-onnx `OfflineTts` (`voice/.../android/PiperTtsEngine.kt:8-11`). Their downloads are covered in §5b (`voice/.../piper/VoiceDataDownloader.kt:120-125`; `PiperVoiceCatalog.kt:78`, `:91`). Spoken audio is played, not stored (§5g).
- **Answers unchanged:** Audio › Voice or sound recordings: **No**, and Audio › Other audio files: **No**.

### 9.4 No analytics, crash-reporting or ad SDK

- **Dependencies:** `gradle/libs.versions.toml:30-60` declares AndroidX, Compose, coroutines, DataStore, sherpa-onnx, test libraries and `play-billing`, and nothing else. The module dependency blocks (`app/build.gradle.kts:505-532`, `chat/build.gradle.kts:128-130`, `voice/build.gradle.kts:83-100`, `licensing/build.gradle.kts:20-30`, `licensing-play/build.gradle.kts:20-23`, and those of `actions`, `avatar` and `core`) use only these.
- **Grep:** `git grep -i -E 'firebase|crashlytics|sentry|analytics|bugsnag|acra|appcenter|amplitude|mixpanel|segment\.io|play-services-ads|gms:|com\.google\.android\.gms|adjust|appsflyer|datadog|posthog'` over `*.kts`, `*.toml`, `*.xml`, `*.properties` and `*.pro` outside `docs/` finds only `android:windowSoftInputMode="adjustResize"` (`app/src/main/AndroidManifest.xml:29`, `:64`), which isn't an SDK.
- **Manifests:** the source manifests declare no `AD_ID`, location or other data permission (permission list in 9.5).
- **Billing build only:** Google Data Transport and `firebase-encoders` come in through the Billing Library (9.1). They're a Google logging transport, not Firebase Analytics or Crashlytics. What they send is part of the 9.1 question.
- **Answers unchanged:** Crash logs **No**; Diagnostics **No**, except in emailed reports (§3b); App interactions **No**; Device or other IDs **No**.

### 9.5 `INTERNET`

- **Declared once:** `chat/src/main/AndroidManifest.xml:9`. Its comment (`:2-7`) lists every network use. `:voice` doesn't ask for it (`voice/src/main/AndroidManifest.xml:2-3`, comment).
- **The app's own connections:** two user-approved HTTPS GETs that carry no user data, the model (`ModelDownloader.kt:93`) and the Piper voices with CMUdict (`VoiceDataDownloader.kt:120`). The network `git grep` (9.1) also matches `actions/.../tools/GetAppTool.kt:21` (`URLEncoder`) and `app/.../settings/PrivacyLink.kt:11` (`URI`). Both only build links that another app opens, and neither opens a connection.
- **Through other apps or services:** Play Billing (the Play Store app), store and web links, emailed reports (the user's email app), and opt-in online speech recognition (a system service).
- **Cleartext:** there's no `usesCleartextTraffic` or `networkSecurityConfig` in any manifest, and `targetSdk` is 36, so cleartext HTTP is blocked (§5).
- **Policy:** `INTERNET` is a normal permission with no Console form. On security in transit, the User Data policy says: *"Protect all user data with appropriate security measures, including modern cryptography for data in transit."* Both downloads use HTTPS only. The form's encryption question is §2.
- **Source manifest permissions at `fda17657`:** `app`: `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `ACCESS_NETWORK_STATE` (`app/src/main/AndroidManifest.xml:8-13`); `actions`: `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `SET_ALARM` (`actions/src/main/AndroidManifest.xml:5-12`); `chat`: `INTERNET`; `voice`: `RECORD_AUDIO`. With `-PplayBilling=true`, the library adds `com.android.vending.BILLING` (PLAY_SUBMISSION §0).

### 9.6 Form answers at `fda17657` (summary)

| Question or type | Answer | Section |
|---|---|---|
| Collects or shares required data types? | **Yes**, for emailed reports only (recommended; Ko decides, C9) | §2, §3b |
| Messages, Other user-generated content, Email address, Other app performance data | Collected, optional, only through emailed reports | §3b |
| Financial info (User payment info, Purchase history) | **No** (Library question open) | 9.1 |
| Audio | **No** | 9.3 |
| Location › Approximate | **No** (C20 open) | §5, 9.2 |
| Crash logs, App interactions, Device or other IDs | **No** | 9.4 |
| Shared with third parties | **No** | §3a |
| Encrypted in transit | **No** recommended, unless Ko confirms the mailbox provider uses TLS | §2 |
| Deletion | **Yes**, by email; no account | §2, §8 |

### 9.7 PRIVACY.md lines that no longer matched the code (all fixed; re-checked 2026-11-17 at `232b031e`)

At `fda17657` these PRIVACY.md lines didn't match the billing build. Each one has since been fixed, so nothing is open here:

1. **Dependency list** (PRIVACY.md:69) said there were no Play services SDKs. **Fixed by #324 and #326:** it now lists the Play Billing Library, the Play services libraries, Google Data Transport and `firebase-encoders`, and points to the full table in A.9.
2. **`ACCESS_NETWORK_STATE`** (PRIVACY.md:233) was listed as something the billing build gains. **Fixed by #324:** the line now says it's in every build.
3. **What the app keeps** (PRIVACY.md:234 in Part A; Part B's "Buying the unlock", now :323) said "only" the unlocked flag. **Fixed by #324:** both name the flag and the last-confirmed time (`full_unlock_verified_at_consumed_ms`), plus the 14-day lapse marked proposed / pending Ko.
4. **`[FUTURE – not in current build]` on Google Play billing** (Part B "Buying the unlock", now :323, and the permissions-table row, now :368). **Fixed by #324:** the labels are gone.
5. Also **Part B §4** (now :352-353) said "No third-party SDKs that collect data". **Fixed by #329:** it now names Google Data Transport, with an `[UNVERIFIED]` marker until the billing traffic capture ([KO-OPEN-DECISIONS](KO-OPEN-DECISIONS.md), Financial info row).

### 9.8 Questions for Ko

1. **Play Billing Library traffic (9.1):** keep Financial info at **No** on Google's payment-service guidance, or check the billing build's traffic on a licence-tester phone first?
2. **C20 (IP at the download hosts):** still open, and the answer is unchanged (§5).
3. **Offline grace:** 14 days is PENDING ([KO-OPEN-DECISIONS](KO-OPEN-DECISIONS.md)). Any value leaves these answers the same.
4. **C9 (emailed reports as collection):** still open (§3b).
