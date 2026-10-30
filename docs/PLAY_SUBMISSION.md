# PLAY_SUBMISSION.md: Play Console declarations and submission checklist

Owner: Store/Policy. Status: draft for Ko (via Companion Lead). Grounded in `main` @ `63a0020` (PR #24 merged after #32). **Re-checked at `dd752be`:** the §0 permission, exact-alarm and Target SDK rows, §2, and the §5–§7 SDK items (merged release manifest rebuilt). §1.7 adds a cross-check with QA's draft overlay test plan (PR #54, not merged).
Checked against public Play Console Help on 2026-10-29, about 20:40 UTC-6 (America/Edmonton).

How to read this:
- **[FUTURE]**: describes something that isn't in the code yet. Don't file it until it ships.
- **[UNVERIFIED]**: we couldn't confirm it from a public source. **[CONSOLE?]**: Console wording or menu paths we couldn't see, because Console screens aren't public. Read the real screen before you answer.
- **[KO]**: Ko must do this himself (payment, ID, sign-in, legal acceptance). **[DECISION]**: a choice is needed first.
- Other docs are linked instead of copied: [STORE.md](STORE.md) (policy and decisions), [LISTING.md](LISTING.md) (listing copy and IARC), [REPORTING.md](REPORTING.md) (report button), [PRIVACY.md](PRIVACY.md), [DATA_SAFETY.md](DATA_SAFETY.md).
- `PC/<id>` means `https://support.google.com/googleplay/android-developer/answer/<id>?hl=en` (Play Console Help).

## 0. What the build does today (read first)

I built the **merged release manifest** (`./gradlew :app:processReleaseMainManifest`, `main` @ `63a0020`) and searched it. The source manifests are `app/`, `actions/`, `chat/` and `voice/src/main/AndroidManifest.xml`.

| Check | Result |
|---|---|
| **`specialUse` foreground service** | **Doesn't exist.** There's no `<service>` element, no `FOREGROUND_SERVICE*` permission and no `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`. Library manifests don't add one either. The FGS declaration in §1 is **[FUTURE]**. |
| Overlay (`SYSTEM_ALERT_WINDOW`) | **Not declared.** There's no overlay code: `OverlayVoice.kt` is a voice decorator, not a window. |
| Permissions in the merged manifest | `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `com.android.alarm.permission.SET_ALARM`, `INTERNET`, `RECORD_AUDIO`, and AndroidX's own `…DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. |
| `USE_EXACT_ALARM` | **Not declared** (§2). Still true in the merged release manifest rebuilt at `dd752be`, which also has the same permission list as the row above. |
| When notifications and exact alarms are asked | Since PR #43 (`b8eefea`): skippable onboarding pages, **Allow** on the chat card when a reminder needs them, and `PermissionsActivity` (`ActivityPermissionRequester`; PRIVACY.md A.6). |
| Report button (AI policy) | **Not built.** Settings › "Safety & reports" shows a stub: "Reporting a reply from the chat is coming soon." (`SettingsScreen.kt`). It's **required before any public release** (§3). |
| Chat model | Still `EchoLlmBackend` (`ChatSession.kt`). |
| Trial and paywall | Wired into `:app` (feature/licensing-wiring): enforced in release, off in debug (§6). Release has **no working store yet**: Unlock and Restore report "store unavailable" until Play Billing is added. |
| **Target SDK** | ✅ **`targetSdk = 36`, `compileSdk = 36`** (`app/build.gradle.kts`; PR #47, `071faa1`). Every library module's `compileSdk` and the root lint `targetSdk` (`build.gradle.kts`) are 36 too, and the merged release manifest at `dd752be` has `targetSdkVersion="36"`. This meets *"Starting August 31, 2026: New apps and app updates must target Android 16 (API level 36) or higher to be submitted to Google Play"* ([PC/11926878](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en)). |
| `applicationId` | `com.kokannadian.companion`, marked `// PLACEHOLDER`. *"Package names … are unique and permanent … can't be deleted or re-used"* ([PC/9859152](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en)). **[DECISION]** Set the final ID before the first upload, even to internal testing. |

---

## 1. `specialUse` foreground service for Maya's overlay **[FUTURE]**

**Today:** no FGS exists (§0). Everything below is the planned declaration for the opt-in walking overlay ([STORE.md §1.4](STORE.md), decision 2). If Ko picks the in-app-only fallback instead, skip this section.

### 1.1 Rules it has to meet

- **Allowed uses.** Policy allows an FGS only if it *"provides a feature that is beneficial to the user and relevant to the core functionality of the app"*, *"is initiated by the user or is user perceptible"* and *"can be terminated or stopped by the user"* ([Device and Network Abuse › FGS, PC/9888379](https://support.google.com/googleplay/android-developer/answer/9888379?hl=en)).
- **Console declaration.** For each FGS type, the Console asks for:
  - *"a description of the app functionality"*
  - the *"user impact if … the task is deferred by the system … and/or … interrupted by the system"*
  - *"a link to a video demonstrating each foreground service feature"*, which *"should demonstrate the steps the user needs to take in your app in order to trigger the feature"*
  - a use case: *"if you do not see your use case listed, you can enter your use case manually"*

  The declaration lives on **App content** ([PC/13392821](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en)).
- **When `specialUse` applies.** *"In limited scenarios … you may declare the foreground service TYPE_SPECIAL_USE type. All foreground service types are subject to review."* ([PC/13392821](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en))
- **Manifest property.** `specialUse` needs `FOREGROUND_SERVICE_SPECIAL_USE` and a `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" …/>` inside the `<service>`. *"These values … are reviewed when you submit your app in the Google Play Console"* ([FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types)).
- **Review friction.** An overlay that stays on all the time is the weakest fit for "runs only as long as necessary"; expect friction ([STORE.md §1.1](STORE.md)).

### 1.2 Manifest (planned, for a future `:overlay` module or `:app`)

```xml
<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />

<service
    android:name=".overlay.MayaOverlayService"
    android:exported="false"
    android:foregroundServiceType="specialUse">
    <property
        android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
        android:value="Opt-in on-screen companion: keeps the user's animated character in a small, draggable overlay window (SYSTEM_ALERT_WINDOW) over other apps while the user has turned it on. Started only by the user from in-app settings; shows an ongoing notification with a Hide action; stops as soon as the user hides the character." />
</service>
```

- The `FOREGROUND_SERVICE` line follows the base-permission example in [Declare foreground services](https://developer.android.com/develop/background-work/services/fgs/declare).
- The overlay has no microphone. Push-to-talk stays inside the app, so we don't need the `microphone` FGS type or `while-in-use` rules here. Adding voice to the overlay later would need its own FGS type and declaration **[DECISION, later]**.

### 1.3 Console declaration text **[FUTURE]** **[CONSOLE?]**

Field labels are paraphrased from [PC/13392821](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en); the live form may word them differently.

- **Foreground service type:** Special use.
- **Use case:** none of the pre-set use cases fits, so enter it manually: *"On-screen companion overlay (user-enabled)"*.
- **Description of the functionality:**
  > {{app_name}} is an AI companion app. Users can optionally turn on "Show Maya on screen", which displays their animated companion character in a small, draggable bubble over other apps (display-over-other-apps permission, granted by the user in system settings). The foreground service keeps that overlay window alive while the user is in other apps. It starts only when the user turns the feature on inside the app. While it runs, an ongoing notification ("Maya is on your screen") offers Open and Hide. It stops immediately when the user taps Hide, drags Maya onto the close target, turns the setting off, or revokes the overlay permission. It doesn't record audio, read the screen, or act inside other apps.
- **User impact if deferred:**
  > The companion doesn't appear on screen until the service starts. Nothing is lost; the user just doesn't see Maya yet.
- **User impact if interrupted:**
  > The companion disappears from the screen mid-use. The overlay is the feature itself, so the user loses it until they reopen the app and turn it back on. No data is lost.
- **Video link:** the unlisted YouTube URL from §1.6.

### 1.4 What triggers it

1. Settings › **Show Maya on screen** (off by default). The user turns it on.
2. An in-app explainer appears, with the copy below. Tapping **Continue** opens the system "Display over other apps" page (`Settings.ACTION_MANAGE_OVERLAY_PERMISSION`). This follows Play's guidance to *"Direct users to the system settings page for approval of special permissions (for example, SYSTEM_ALERT_WINDOW)"* ([STORE.md §1.1](STORE.md)).

   > "Maya can stay on your screen while you use other apps. She sits in a small bubble you can drag anywhere. Android will ask you to allow 'Display over other apps'. You can hide her any time from the bubble or the notification."
3. The user returns with the permission granted. The app calls `startForegroundService` **while it is in the foreground** (no start from boot, from a background broadcast or from an alarm), and Maya appears.
4. **No auto-start after a reboot.** The user reopens the app to bring her back. This keeps every start user-initiated.

### 1.5 Notification and how the user stops it

- **Channel:** "Maya on screen", low importance, silent, no badge.
- **Notification:**
  - Title "Maya is on your screen".
  - Text "Tap to open chat. Hide to put her away."
  - Actions **Open** and **Hide**.
  - Tapping the body opens the chat.
- **Ways to stop it.** Each one stops the service (`stopSelf`) and removes the window:
  1. **Hide** in the notification.
  2. Long-press Maya, then **Hide**.
  3. Drag Maya onto the ✕ target at the bottom of the screen.
  4. Turn off Settings › Show Maya on screen.
  5. Revoke "Display over other apps" in system settings. The service checks `Settings.canDrawOverlays` and stops.
  6. The system Task Manager's Stop button (Android 13+). Handle it as described in [Handle user-initiated stopping](https://developer.android.com/develop/background-work/services/fgs/handle-user-stopping).
- **Dismissed notification.** On Android 14+, users can dismiss ongoing FGS notifications ([Android 14 behaviour changes](https://developer.android.com/about/versions/14/behavior-changes-all)). Maya stays visible on screen, so the service stays user-perceptible. The other stop paths still work.

### 1.6 Demo video **[FUTURE]**: requirements and shot list

> QA's draft overlay test plan (PR #54, not merged) has its own video order, tied to its test steps. The two differ; see §1.7 before recording.

**What Play says about the video:**
- **Content.** The video *"should demonstrate the steps the user needs to take in your app in order to trigger the feature"* ([PC/13392821](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en)).
- **Format.** *"Supported video formats: YouTube link (preferred), cloud storage link to an mp4 or other common video file format"* ([Declare permissions, PC/9214102](https://support.google.com/googleplay/android-developer/answer/9214102?hl=en)).
- **Length.** We found **no FGS-specific length limit** **[UNVERIFIED]**. The only declaration video length Google states is for background location: *"Aim for a video duration of 30 seconds or less"* ([PC/9799150](https://support.google.com/googleplay/android-developer/answer/9799150)). **Target: about 30–40 s.**
- **Captions.** For declaration videos, Google suggests *"a voice-over or captions to help explain"* when the feature isn't obvious ([AccessibilityService declaration, PC/10964491](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en)). Use burned-in captions; narration is optional.
- **Unlisted is our reading.** Store-listing YouTube videos *"must be public (not private or unlisted)"*, but that rule is for the listing ([PC/15501235](https://support.google.com/googleplay/android-developer/answer/15501235?hl=en)). For a declaration we read **unlisted** as fine **[UNVERIFIED reading]**. The link must open without a sign-in.
- **Recording setup.**
  - Record a real Android 14+ phone with the release candidate build (screen recorder, portrait).
  - Turn on Do Not Disturb, and keep no personal notifications or data on screen.
  - Use the placeholder name until Ko picks one.
- **Upload and filing are [KO].**
  - Upload it to Ko's YouTube channel as unlisted, with monetization off.
  - Don't tick the AI-label box for this video. It's a screen recording, not a store asset, though the character art inside is AI-made.
  - Paste the link in the FGS declaration.

| Time | On screen | Caption / narration |
|---|---|---|
| 0:00–0:03 | The app opens on the chat screen with Maya idle | "Maya on screen is optional and off by default." |
| 0:03–0:07 | Tap **Settings** (top of the chat screen), then scroll to **Show Maya on screen** (off) | "The user turns it on in Settings." |
| 0:07–0:11 | Toggle on; the in-app explainer appears; tap **Continue** | "We explain what it does before asking." |
| 0:11–0:16 | System "Display over other apps" page: allow it, then press Back | "Android's own setting grants the overlay permission." |
| 0:16–0:19 | Back in the app, Maya's bubble appears; the status bar shows the notification icon | "The service starts only now, from the user's action." |
| 0:19–0:24 | Press Home, then open the Clock app; Maya waves in her bubble over it; drag her to a corner | "She stays visible over other apps. That's the feature the service keeps running." |
| 0:24–0:27 | Tap Maya; the chat opens | "Tapping her opens the chat." |
| 0:27–0:31 | Press Home and pull down the notification shade: "Maya is on your screen" with **Open / Hide** | "An ongoing notification shows it's running." |
| 0:31–0:34 | Tap **Hide**; Maya disappears and the notification goes away | "Hide stops the service immediately." |
| 0:34–0:38 | Reopen the app, long-press Maya, then **Hide**; alternatively drag her to ✕ | "She can also be hidden from the bubble or turned off in Settings." |

### 1.7 Cross-check with QA's draft overlay test plan (PR #54, **not merged**)

QA's `docs/qa/overlay-test-plan.md` (PR #54, open on 2026-10-29, branch `feature/qa-overlay-test-plan` @ `a2e5383`) has a "Play `specialUse` evidence" part: a video order and justification points. It follows `docs/OVERLAY-ACTIONS.md` on the unmerged branch `feature/overlay-and-approvals`, not §1.2–§1.6 here. **None of it is on `main`, and `main` has no overlay code (§0).** The table only lists where the drafts disagree; it doesn't make either one fact.

| Topic | This doc (§1.2–§1.6) | QA draft (PR #54) |
|---|---|---|
| In-app switch | "Show Maya on screen" | "Show Maya over other apps" |
| Explainer buttons | **Continue** | **Turn on** / **Not now** |
| Notification actions | **Open**, **Hide** | **Hide**/**Show**, **Stop** |
| What Hide does | Stops the service | Only hides Maya; **Stop** (notification, long-press › **Stop Maya**, drag to ✕) stops it |
| Service and subtype | `.overlay.MayaOverlayService`; a one-sentence `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` | `OverlayService`; subtype `floating_companion_overlay` |
| Extra justification | None | `START_NOT_STICKY`; drawing pauses with the screen off; no wakelock; Battery saver stops the walking; battery numbers from its steps O38–O40 |
| Push-to-talk from the overlay | Not in the overlay; push-to-talk stays in the app, so no `microphone` FGS type (§1.2, **[DECISION, later]**) | "In scope (Lead decision on #54)" per the draft, with an "open the app" fallback; it leaves open whether a `microphone` FGS type and a second declaration are needed. That decision isn't in any merged doc, so it's **[UNVERIFIED]** here. If it holds, §1.2 and §1.3 need a second FGS type and declaration |
| Video | 10 shots, about 38 s; ends with Hide | 8 beats, 30–40 s, each mapped to a test step (O3–O29); ends with Stop plus a second stop path |

QA's plan flags the naming difference itself (its open question 1) and says the video and declaration should use whatever ships.

**When the overlay PR merges:** rewrite §1.2–§1.6 to match the merged code (names, actions, Hide vs Stop, subtype), and use QA's plan as the rehearsal and evidence for each shot, if PR #54 has merged by then. Until then nothing in §1 gets filed.

---

## 2. `SCHEDULE_EXACT_ALARM` justification, in case Play asks

- **Declared:** yes, in `actions/src/main/AndroidManifest.xml` and in the merged manifest.
- **No declaration form found.** We found no Play Console declaration form for `SCHEDULE_EXACT_ALARM` **[UNVERIFIED; the Permissions Declaration Form appears only if the Console asks for it ([PC/9214102](https://support.google.com/googleplay/android-developer/answer/9214102?hl=en))]**.
- **What Play's policy says.** Apps without an alarm or calendar core *"consider using SCHEDULE_EXACT_ALARM … It provides the same functionality but access must be granted by the user"* ([Permissions and APIs policy, PC/13161072](https://support.google.com/googleplay/android-developer/answer/13161072?hl=en)).
- **Not granted by default.** From Android 14 it's *"no longer being pre-granted to most newly installed apps targeting Android 13 and higher"* ([Android 14 change](https://developer.android.com/about/versions/14/changes/schedule-exact-alarms)).
- **What the code does** ([actions-spec.md](actions-spec.md); `SetReminderTool`, `AlarmReminderScheduler`, `ExactAccessWatcher`):
  - Since PR #43 (`b8eefea`), `ActivityPermissionRequester` opens `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` for this package and re-checks `canScheduleExactAlarms()` when the user comes back. It's reached from a skippable onboarding page ("Let reminders fire on time", Android 12+, only if not already allowed), from the chat card the first time a reminder can't be exact (asked **once**: `SetReminderTool`, `ExactAlarmPromptMemory`), and from `PermissionsActivity`. (`AndroidPermissions.kt` is the chat screen's fallback route when no requester is attached.)
  - If access is declined, reminders fall back to inexact `setAndAllowWhileIdle`, and the reply says the reminder "may be up to about an hour late" (`SetReminderTool`; same wording in `PermissionCopy.EXACT_SKIP_NOTE`).
  - `POST_NOTIFICATIONS` (Android 13+) is a normal runtime dialog, asked from the same three places. Without it, `set_reminder` sets nothing.
  - `RECEIVE_BOOT_COMPLETED` re-arms the user's saved reminders after a reboot.

**Justification text, if asked:**
> The app lets the user ask their companion to set a one-time or repeating reminder for a specific time ("remind me at 3 PM to call the pharmacy"). The reminder is a notification the user explicitly asked for at that time, so it needs to fire on time even when the device is idle. We use SCHEDULE_EXACT_ALARM only for these user-created reminders. Access is requested from the user through the system "Alarms & reminders" page: once during setup (the user can skip it) and once when they first set a reminder without it. If the user declines, reminders still work as inexact alarms and the app tells the user they may be late. We don't use exact alarms for any background work, syncing or ads.

**`USE_EXACT_ALARM` is not used.**
- It is absent from every source manifest and from the merged release manifest.
- `AndroidPermissions.kt` only *recognises* the string so it can route a permission request to the same settings page, and `PersonaLines.kt` has wording for it; neither declares it.
- Play limits it to apps whose *"core, user facing functionality requires precisely-timed actions"*, such as alarm clock or calendar apps ([PC/13161072](https://support.google.com/googleplay/android-developer/answer/13161072?hl=en)). This app isn't one ([STORE.md](STORE.md), decision 4).

---

## 3. AI-generated content

### 3.1 How the app complies with the AI policy

- **Coverage.** The policy covers *"Text–to-text conversational generative AI chatbots, in which interacting with the chatbot is a central feature of the app"*.
- **Restricted content.** Such apps must prohibit and prevent *"the generation of Restricted Content"*.
- **Reporting.** Such apps *"must contain in-app user reporting or flagging features that allow users to report or flag offensive content to developers without needing to exit the app"* ([AI-Generated Content, PC/13985936](https://support.google.com/googleplay/android-developer/answer/13985936?hl=en)).

| Requirement | Our answer | Status |
|---|---|---|
| Prevent restricted content | PG-13 [CONTENT_POLICY.md](CONTENT_POLICY.md), persona deflections, the `:chat` safety filter (`KeywordReplySafety`) and the PG-13 test suites (`chat/src/test/.../pg13/`) | Partly built; the real model isn't wired yet (§0) |
| In-app report, without leaving the app | Long-press or ⋮ on any AI reply, then **Report this reply**; also Settings › Safety & reports ([REPORTING.md §4–5](REPORTING.md)) | **Not built.** The Settings entry is a stub. **Blocks public release.** |
| Use reports to inform filtering | The triage loop in [REPORTING.md §7](REPORTING.md) | Process only |
| Whether "report to developers" can be a user-sent email | [REPORTING.md §1 and §10](REPORTING.md) | **[UNVERIFIED reading]** |

**Console AI question.** We found no public Help page for an App content question about AI behaviour. Follow [REPORTING.md §10.2](REPORTING.md), step 1 **[CONSOLE?]**.

### 3.2 Reviewer access instructions **[FUTURE until the report flow and model ship]**

- **Section name.** The Help page now calls this section **"Sign-in details"** (*Policy and programs › App content*). The older name was "App access" **[CONSOLE?]**.
- **What it's for.** It's for restricted parts of the app: *"If your entire app or parts of your app are restricted based on login credentials, sign in details, memberships, location, or other forms of authentication, you must provide all required details"* ([PC/9859455](https://support.google.com/googleplay/android-developer/answer/9859455)).
- **What we answer.** The app has no login. Even so, use the **"Any other instructions"** field for the report path, the model download and the trial **[DECISION: see note]**.

> No account or login. On first launch, complete the short onboarding (Next … "Let's chat", or Skip). The app then downloads its on-device language model once (about 1.1 GB, Wi-Fi recommended). After that, chat works offline.
> To report AI content: in the chat, long-press any reply from Maya (or tap the ⋮ icon on the reply) and choose "Report this reply". Pick a reason and tap Save. Saved reports are under Settings (top of the chat screen) › Safety & reports, where they can also be sent to us by email.
> All features are available during the free trial (3 days or 50 messages); after that, a one-time purchase unlocks the app.

**Note [DECISION].** A reviewer who passes 50 messages hits the paywall.
- **Option A:** answer "All functionality is available without special access", relying on the trial, and say so in the instructions.
- **Option B:** give Google a way to keep testing past the trial. Play's account-based options (for example licence testers) aren't covered here **[UNVERIFIED]**.

**Recommend A**, and make sure the report flow is reachable in the first few messages.

### 3.3 AI label on store images

- **What Play says.** *"You must provide a self-declaration for any submitted assets … Images and videos used in your Store listings, Promotional content, YouTube videos etc."* Each upload flow shows a checkbox: *"Regulations require that AI-generated content be labeled under certain circumstances"* ([Declaring AI-generated content, PC/17262077](https://support.google.com/googleplay/android-developer/answer/17262077?hl=en)).
- **Our assets.** The character and Play art were made with GenerateImage ([design/ART-LICENSES.md](../design/ART-LICENSES.md)).
- **Tick the box [KO]** on each of these in Store listings:
  - the app icon `design/ic_launcher_play_512.png`
  - the feature graphic `design/play_feature_graphic_1024x500.png`
  - every screenshot in `design/store/`, which are composed from the AI-generated character
- **If unsure,** tick it. The label is shown on Play, and that is accurate.
- **Separate issue:** ART-LICENSES.md says commercial-use rights for GenerateImage output are **unconfirmed**. Ko must confirm them before a paid release.

---

## 4. IARC content rating (summary)

The full draft answers and reasoning are in [LISTING.md §2](LISTING.md). In short:
- **Category:** "All Other App Types".
- **Content:** no violence beyond mild or fantasy references, no sexual content or nudity, mild language **Yes**, drug or alcohol references **Yes – references only**, no gambling, no horror.
- **Interaction and sharing:** no user-to-user interaction, no sharing of location or user content, no unrestricted internet.
- **Digital purchases:** **Yes** with the one-time unlock ([STORE.md](STORE.md), decision 7).
- **AI:** disclose AI-generated text if asked.
- **Expected result:** roughly Teen / PEGI 12 **[UNVERIFIED; IARC calculates it]**.
- **Target audience** is a separate form: 13+ only.
- **Answer for the worst plausible AI output** ([REPORTING.md §10.2](REPORTING.md), step 2).

---

## 5. Play Console checklist (in order)

### A. Developer account

1. **[DECISION] [KO] Choose the account type.**
   - **Personal** needs a legal name, contact email and phone, and a developer email. Google *"will display your legal name, your country … and developer email"*, and *"If you decide to monetize … your full address"*.
   - **Organization** needs a **D-U-N-S number**, which *"can take up to 30 days"*. Google displays the legal name, address, email and phone ([PC/13628312](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en)).
   - Recommendation: personal ([STORE.md](STORE.md), decision 10). Note that **a paid app will show Ko's home address** unless he uses an organization account.
2. **[KO] Sign in with Ko's Google account and register.** There's a *"US$25 one-time registration fee"*, paid by credit or debit card. *"You may be asked for a valid government ID and a credit card, both under your legal name"*, and the fee isn't refunded if the information is invalid ([PC/6112435](https://support.google.com/googleplay/android-developer/answer/6112435?hl=en)).
3. **[KO] Verify contact details and identity.**
   - The contact email, phone and developer email are verified by one-time password ([PC/13628312](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en)).
   - If the linked Google Payments profile isn't verified, upload an *"Official government identity document"* ([PC/10841920](https://support.google.com/googleplay/android-developer/answer/10841920?hl=en)).
   - This verification also covers Android developer verification. Play package names are auto-registered when the app is created ([Android developer verification on Play Console](https://developer.android.com/developer-verification/guides/google-play-console)).
4. **Know the testing rule for new personal accounts.** It applies to personal accounts created after Nov 13, 2023: *"must run a closed test for their app with a minimum of 12 testers who have been opted in continuously for at least 14 days"* before applying for production ([PC/14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)). **[KO] Start recruiting 12+ testers now** (Google accounts on Android).
5. **[KO] Create a payments profile** to sell the unlock: *Manage account › Play apps settings › Monetization settings › Payments profile* ([PC/7161426](https://support.google.com/googleplay/android-developer/answer/7161426?hl=en)) **[CONSOLE?]**. It includes tax and bank details.

### B. Before the first upload (code, not Console)

6. **[DECISION]** Ko picks the final name, then sets the **final `applicationId`**, which is permanent ([PC/9859152](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en)).
7. **Code:**
   - ~~Target **API 36**~~ ✅ **Done (code):** PR #47 (`071faa1`), §0.
   - Wire the real model, the report flow ([REPORTING.md](REPORTING.md)) and real Play Billing for the paywall (§6).
   - Add the real Play Billing gateway with product `full_unlock`.
   - ~~Add the privacy-policy link inside the app~~ ✅ **Done (code):** Settings › Privacy policy (`feature/privacy-link`). It's hidden until the release is built with `-PprivacyPolicyUrl=https://…` (https only). **Pending: the real URL** ([LISTING.md §3](LISTING.md)).
8. **[KO] Create an upload key** with Android Studio or `keytool` and keep it off the repo and off this box. For new apps, the app is *"automatically enrolled"* in Play App Signing with Google-generated keys; the upload key must be RSA 2048-bit or more ([PC/9842756](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en)). Build a signed release **AAB** (`bundleRelease`).

### C. Create the app

9. **[KO] Create the app:** *Create app*, then enter the name, default language, app or game, **free or paid**, and the contact email. Accept the *"Developer Program Policies"*, *"US export laws"* and *"Play App Signing Terms of Service"* ([PC/9859152](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en)).
   - **[DECISION] Choose "Free".** The planned model is a free download plus an in-app unlock.
   - Note: *"Once your app has been offered for free, the app can't be changed to paid"* ([PC/6334373](https://support.google.com/googleplay/android-developer/answer/6334373?hl=en)).

### D. App content declarations ([PC/9859455](https://support.google.com/googleplay/android-developer/answer/9859455))

10. **Privacy policy URL.** Host it first ([LISTING.md §3](LISTING.md); **[DECISION]** A, B or C; **[KO]** to publish). Use the same URL in the release build (`-PprivacyPolicyUrl=…`) so the in-app link matches.
11. **Ads:** No.
12. **Sign-in details / App access:** §3.2.
13. **Content rating:** §4 and [LISTING.md §2](LISTING.md).
14. **Target audience and content:** 13+ only ([LISTING.md §2](LISTING.md)).
15. **Data safety:** [DATA_SAFETY.md](DATA_SAFETY.md). **[DECISION]** the emailed-reports entry ([REPORTING.md §10.3](REPORTING.md)).
16. **Advertising ID:** No. The merged manifest has no `AD_ID` permission ([PC/6048248](https://support.google.com/googleplay/android-developer/answer/6048248?hl=en)) **[CONSOLE?]**.
17. **Remaining declarations:** answer the government, financial features, health and news questions as "No" or "Not applicable" **[CONSOLE?]**. Answer any AI question per §3.1.
18. **Foreground service declaration:** only once the overlay ships (§1) **[FUTURE]**.

### E. Store listing

19. **Copy:** use [LISTING.md §1](LISTING.md), and respect its **release gate**: no claims for unbuilt features.
20. **Graphics:** upload the icon, feature graphic and screenshots ([STORE.md §4](STORE.md)). Tick the **AI label** on each (§3.3) **[KO]**.
21. **Category and contact email:** the contact email must match `REPORT_EMAIL` ([REPORTING.md §11](REPORTING.md), decision 1) **[DECISION]**.

### F. Releases

22. **Internal test** (optional but recommended):
    - Up to 100 testers.
    - It *"can start … before completing app setup"* ([PC/9845334](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en)).
    - Upload the AAB; this is where Play App Signing is set up on the first upload ([PC/9842756](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en)).
    - Answer any Permissions Declaration Form that appears ([PC/9214102](https://support.google.com/googleplay/android-developer/answer/9214102?hl=en)).
    - Watch out: a tester opted into internal testing *"is no longer eligible to receive an open or closed test"* until they opt out ([PC/9845334](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en)). Keep the 12 closed testers out of internal testing, or have them opt out first.
23. **Create the in-app product** `full_unlock` at US$9.99 once a billing-enabled AAB has been uploaded **[KO] [DECISION]** for price and trial ([STORE.md](STORE.md), decisions 7–8) **[UNVERIFIED Console order]**.
24. **Closed test:**
    - Add 12+ testers by email list or Google Group, plus a feedback email or URL ([PC/9845334](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en)).
    - *"You can start a closed test after completing your app setup."*
    - Testers must stay opted in **continuously for 14 days**. Someone who opts out and back in restarts the count ([PC/14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)).
    - Keep a record of feedback; the production application asks for a summary.
    - ⛔ **HARD GATE before steps 25–26:** no production release until the **real Play Billing gateway** has landed in `main`. A build wired to `UnavailableBillingGateway` must never ship to production (§6).
25. **[KO] Apply for production** from the Dashboard. The form asks about the closed test, the app and production readiness. *"Review usually takes seven days or less"* ([PC/14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)).
26. **Production release.** After approval, the Production page unlocks. Roll out and send for review ([PC/14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)).

---

## 6. Test builds stay unlocked (licensing flags)

GitHub pre-release APKs and Play internal or closed test builds shouldn't stop testers after 3 days or 50 messages. `:app` reads one BuildConfig flag, set in `app/build.gradle.kts`:

| Build | `LICENSING_ENFORCED` | Entitlements | Billing gateway |
|---|---|---|---|
| `assembleDebug` (default) | `false` | always `Unlocked` (`AlwaysUnlockedEntitlementRepository`) | `FakeBillingGateway` (debug source set) |
| `assembleDebug -PenforceLicensing=true` | `true` | real trial (`TrialEntitlementRepository`, DataStore) | `FakeBillingGateway`: try the paywall and a fake purchase with no money involved |
| `assembleRelease` / `bundleRelease` (default) | `true` | real trial | `UnavailableBillingGateway`: Unlock and Restore show "store unavailable" (TODO: Play Billing) |
| `assembleRelease -PforceUnlocked=true` | `false` (`FORCE_UNLOCKED = true`) | always `Unlocked` | `UnavailableBillingGateway` |

- **Tester APKs:** build release with `-PforceUnlocked=true`. **Production AABs must be built without it.** Guarded: `app/build.gradle.kts` fails any `bundle*Release` task when `-PforceUnlocked=true` ("Refusing to build an app bundle with -PforceUnlocked=true…"); `assembleRelease -PforceUnlocked=true` still works.
- When not enforced, the trial store isn't created, so nothing is counted. The trial chip in the chat header is hidden. Settings › "Unlock {{app_name}}" still opens the paywall, which shows the unlocked state.
- **⚠ Release is not shippable as is.** Once the trial ends, a release build can't be unlocked until a real Play Billing gateway replaces `UnavailableBillingGateway` (§5 step 23; [STORE.md](STORE.md) decisions 7–8).
- ⛔ **HARD GATE: no production release until the real Play Billing gateway lands.** `UnavailableBillingGateway` must not ship to production: paying users would be locked out after the trial with no way to buy. Internal and closed tests are fine. Check this before §5 steps 25–26.
- **[DECISION]** Should Play closed-test builds use `-PforceUnlocked=true`? Then testers never see the paywall. Alternatively, use Play licence testers to make real test purchases **[UNVERIFIED for this flow]**.

---

## 7. Open items for Ko / Lead

0. ⛔ **HARD GATE (code):** no production release until the real Play Billing gateway replaces `UnavailableBillingGateway` (§6, §5 before step 25).
1. ~~**Code:** target API 36 before any upload (§0).~~ ✅ Done in PR #47 (`071faa1`).
2. **Code:** build the report flow; it blocks release (§3).
3. **[DECISION]** Final name and `applicationId` before the first upload (§5.6).
4. **[DECISION]** Personal or organization account. With personal, the address is shown for a paid app (§5.1).
5. **[DECISION]** Whether to ship the overlay. If yes, file §1 and record the §1.6 video.
6. **[DECISION]** Reviewer access past the trial (§3.2) and unlocking tester builds (§6).
7. **[KO]** Confirm commercial rights for the GenerateImage art (§3.3).
