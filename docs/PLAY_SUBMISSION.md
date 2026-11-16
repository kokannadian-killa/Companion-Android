# PLAY_SUBMISSION.md: Play Console declarations and submission checklist

Owner: Store/Policy. Status: draft for Ko (via Companion Lead). Grounded in `main` @ `63a0020` (PR #24 merged after #32). **Re-checked at `dd752be`:** the §0 permission, exact-alarm and Target SDK rows, §2, and the §5–§7 SDK items (merged release manifest rebuilt). **Re-checked at `13d319c`** (after the overlay PR #56, `6222ec6`): §0, §1 (no longer [FUTURE]; rewritten from the merged code, with the gaps against Lead's decisions marked **GAP**), §3 and §7 (the report flow from PR #40 is built). Merged `playRelease` and `directRelease` manifests rebuilt.
Checked against public Play Console Help on 2026-10-29, about 20:40 UTC-6 (America/Edmonton). **Declarations re-checked at `cc5c809` (2026-10-30, about 11:10 MDT, UTC-6)** after #144 (model download audit), #150 and #164 (notification checks) and #157 (calendar copy): §0 permission, notification and chat-model rows, §2, §3.2 and §4. PC/13161072, PC/9214102, PC/13392821, PC/9859655 and PC/10787469 were re-read with `curl` at that time; the quotes used here are still on those pages. **No new Console declaration is due:** the only new manifest permission since `13d319c` is `ACCESS_NETWORK_STATE`, a normal permission. **Re-checked at `fda17657` (2026-11-15, after Play Billing #315):** the AI-generated content answers (new §3.4) and the Data safety answers ([DATA_SAFETY.md §9](DATA_SAFETY.md#9-re-check-at-fda17657-2026-11-15-play-billing-model-download-voice-sdks-and-internet)) were re-read in the code. The Google pages they cite were re-read on 2026-11-15. No new Console declaration is due, and no Data safety answer changes.

How to read this:
- **[FUTURE]**: describes something that isn't in the code yet. Don't file it until it ships.
- **[UNVERIFIED]**: we couldn't confirm it from a public source. **[CONSOLE?]**: Console wording or menu paths we couldn't see, because Console screens aren't public. Read the real screen before you answer.
- **[KO]**: Ko must do this himself (payment, ID, sign-in, legal acceptance). **[DECISION]**: a choice is needed first.
- Other docs are linked instead of copied: [STORE.md](STORE.md) (policy and decisions), [LISTING.md](LISTING.md) (listing copy and IARC), [REPORTING.md](REPORTING.md) (report button), [PRIVACY.md](PRIVACY.md), [DATA_SAFETY.md](DATA_SAFETY.md).
- In-app copy: [IN-APP-COPY-AUDIT.md](IN-APP-COPY-AUDIT.md) checks every capability claim inside the app against `main` @ `a6ea916`. Fix its **False** strings before the closed test.
- `PC/<id>` means `https://support.google.com/googleplay/android-developer/answer/<id>?hl=en` (Play Console Help).

## Status at a glance

**As of `main` @ `71a0d7f` (PR #86 merge), 2026-10-30; rows 7c, 12, 15, 18, 20, 24 and G3 re-checked at `dc48c03` (2026-10-31, about 08:20 MDT).** Update this table whenever a PR merges or a KO-DECISIONS item is settled. It's only right at the commit above. Sources: `git log`, `gh pr list`, the files cited, and [KO-DECISIONS.md](KO-DECISIONS.md) (C = before the closed test, P = before production).

- **One row per §5 step**, plus one row per condition of the §7 item 0 hard gate (G1–G4; the same gate appears in §5 step 24 and §6). Step 7 has five code items, so it gets five rows (7a–7e).
- **Statuses:** **Done** = merged (PR and merge commit given). **Done in code** = merged, but not yet run on a real arm64 phone. **Blocked** = waits on a named KO-DECISIONS item or another team's work. **To do** = nothing blocks it except its owner. **Unclear** = the repo and GitHub don't settle it (the row says why).
- **Owner** is who acts next. A Console step can't happen before the app exists in Play Console (step 9), which isn't repeated in every row.
- Totals: **Done 4, Done in code 1, Blocked 25, To do 4, Unclear 0** (34 rows). At `dc48c03`, G3 changed from Unclear to Done (local, not CI). 7c, 12, 18 and 24 dropped "#139 pending" (#139 merged as `c4b829e`), 15 gained C20 and 20 was rewritten after #186/#187; none of these changed status. G4 changed to Done on 2026-10-30 (QA, `feature/g4-license-scan`); 7c changed to Done in code at `bca7e89`, and the model part of steps 12, 18 and 24 was updated at `ea894d2` (they stay Blocked on their other items); the other rows are as of `71a0d7f`.

| Step or gate | Status | Evidence | Owner |
|---|---|---|---|
| 1. Choose the account type | Blocked | KO-DECISIONS **C3** is open | Ko |
| 2. Register ($25) | Blocked | Needs step 1 (**C3**). The repo has no record of a Play developer account | Ko |
| 3. Verify contact details and identity | Blocked | Needs the account (step 2, **C3**) and the contact email (**C4**) | Ko |
| 4. Testing rule; recruit 12+ testers | To do | The rule and plan were written in PR #79 (`9528d39`) and #80 (`0a12e42`). "Recruiting … Ko" is still unchecked in [CLOSED-TEST-PLAN §8](CLOSED-TEST-PLAN.md#8-before-day-0-checklist). Recruit adults only until **C1** is settled (§4 there) | Ko |
| 5. Payments profile | Blocked | Needs the account (step 2, **C3**) | Ko |
| 6. Final name and `applicationId` | Blocked | **C2**; `app/build.gradle.kts:123` still has `applicationId = "com.kokannadian.companion" // PLACEHOLDER` | Ko decides; Android sets it |
| 7a. Target API 36 | Done | PR #47 (`071faa1`) | Android |
| 7b. Report flow | Done | PR #40 (`c81c9b4`). Re-test it on the release candidate (§7 item 2) | QA (re-test) |
| 7c. Wire the real model | Done in code (#126, `f599e3f`; #139 merged as `c4b829e`); arm64 phone run pending | **Updated at `bca7e89`, line numbers re-checked at `cc5c809`:** every release build has the native model (`chat/build.gradle.kts:10-14`, `:30-38`); the user's **Download** tap starts `ModelDownloader` (`app/.../chat/ChatViewModel.kt:176-181` → `ChatSession.kt:219` → `chat/.../llm/ModelSetup.kt:174`; lines at `c04b0d8`), and replies then come from `LocalLlmBackend` (`ChatSession.kt:175-178`). ~~`ChatSession.kt:113` `backend = EchoLlmBackend()`; `ModelDownloader` has no caller.~~ [CLOSED-TEST-PLAN §4](CLOSED-TEST-PLAN.md#4-which-build-and-who-can-test): "Wire the model first". Items that wait on 7c below still need Lead to re-check them | Persona |
| 7d. Real Play Billing gateway with the product | Blocked | Code is merged: PR #69 (`b7672ee`) and the ack retry in PR #82 (`f2a3ded`). Still needs **C11** (the build refuses `TODO_KO_full_unlock`, §6), the Console product (step 23) and G2 | Ko (C11), then Android/QA |
| 7e. Privacy-policy link in the app | Blocked | Link built in PR #44 (`73691c9`), hidden until `-PprivacyPolicyUrl` is set. The URL waits on **C7** (hosting) and **C5** (developer name, effective date) | Ko |
| 8. Upload key and signed AAB | Blocked | Ko makes the upload key off the repo and adds the GitHub secrets in [RELEASE-SIGNING.md](RELEASE-SIGNING.md). Release still assembles unsigned when those are absent. The AAB needs the final ID (**C2**); the billing AAB also needs **C11** | Ko |
| 9. Create the app in Play Console | Blocked | Needs the account (**C3**) and the name (**C2**) | Ko |
| 10. Privacy policy URL | Blocked | **C7** hosting; **C5** (`{{developer_name}}` and `{{effective_date}}` are still placeholders in `site/privacy.html`); **C8** retention is marked OPEN. Pages are generated: PR #65 (`8bf47b4`) | Ko |
| 11. Ads: No | To do | Answer ready: no ads SDK ([PRIVACY.md](PRIVACY.md) Part A) | Ko |
| 12. Sign-in details / app access | Blocked | **C14**. ~~§3.2 is [FUTURE until the model ships] (7c, Persona)~~ For §3.2, the model: done in code (#126, #139 merged as `c4b829e`); arm64 phone run pending (7c) | Ko; Store updates §3.2 |
| 13. Content rating | Blocked | **C16** (rating target). Draft answers: [LISTING.md §2](LISTING.md) | Ko |
| 14. Target audience | Blocked | **C1** CONFLICT: Ko chose 13+, but the app's age gate (PR #59, `be2f783`) locks out under-18s | Ko, Lead |
| 15. Data safety | Blocked | **C9** (emailed reports), **C8** (retention) and **C20** (approximate location via the download host's view of the IP, [DATA_SAFETY](DATA_SAFETY.md) §5); [DATA_SAFETY.md](DATA_SAFETY.md); deletion questions answered in DATA_SAFETY §8 (no account-deletion URL needed) | Ko |
| 16. Advertising ID: No | To do | Answer ready: no `AD_ID` in the merged manifest (§0) | Ko |
| 17. Remaining declarations | To do | Answers in step 17 and §3.1; Console wording **[CONSOLE?]** | Ko |
| 18. Foreground-service declaration | Blocked | **C13** (ship the overlay). Then close or accept the §1 GAPs and record the §1.6 video (§7 item 5) | Ko (C13). Video: **QA**, recorded from a real phone run (7c: the model: done in code (#126, #139 merged as `c4b829e`); arm64 phone run pending), with **Art** supplying the title card (per Companion Lead, 2026-10-30) |
| 19. Listing copy | Blocked | Copy now claims only built features: PR #86 (`71a0d7f`). Still has placeholders: **C2** (`{{app_name}}`), **C4** (`{{contact_email}}`), **C7** (`{{privacy_url}}`). A French listing is optional (**P16**) | Ko; Store updates the copy |
| 20. Graphics and AI label | Blocked | Screenshots: Art's native retake of 02–05 and 08 is merged (#186, `5ae7e69`; [RETAKE-NATIVE](store-assets/screenshots/RETAKE-NATIVE.md) "Status: done"). 02 and 05 carry the #187 "Example conversation." captions. The frame 07 retake and its caption are open as PR #231 (not merged at `dc48c03`). The upload set is 01–05, 07, 08, with 06 parked ([LISTING §1.7](LISTING.md)). Still open: **C15** (re-render Maya), **P2** (art for the other three companions; today only Maya can be picked, #110), **P1** (rights to the art) and the AI label (§3.3, §7 item 7) | Art (07, #231); Ko (C15, P1, AI label) |
| 21. Category and contact email | Blocked | **C4** (must match `REPORT_EMAIL`) | Ko |
| 22. Internal test | Blocked | Needs a signed AAB (step 8, **C2**) and the app (step 9) | Ko |
| 23. In-app product | Blocked | **C10** price, **C11** product ID, **C12** trial; a billing AAB must be uploaded first | Ko |
| 24. Closed test | Blocked | ~~The real model (7c, Persona)~~ 7c, the model: done in code (#126, #139 merged as `c4b829e`); arm64 phone run pending ([CLOSED-TEST-PLAN §8](CLOSED-TEST-PLAN.md#8-before-day-0-checklist)); the billing build (**C11**) with licence testers; app setup complete (**C5–C9**); adults only until **C1** | Ko; QA (7c arm64 phone run) |
| 25. Apply for production | Blocked | 14 continuous days of closed testing (step 24) and gates G1–G4 | Ko |
| 26. Production release | Blocked | Production approval (step 25) | Ko |
| G1. Real Play Billing gateway in the uploaded AAB | Blocked | Code is in `main` (PR #69, #82). A default build still uses `UnavailableBillingGateway` (§6 table). Needs `-PplayBilling=true` with the real ID (**C11**) | Ko (C11), Android |
| G2. Licence-tester purchase, restore and refund on a real phone | Blocked | Needs the Console product (step 23: **C10**, **C11**) and the billing AAB on Play | Ko, QA |
| G3. `scripts/check-bundled-notices.sh` passes | Done (local, not CI) | `scripts/verify.sh` runs it on every local verify (`scripts/verify.sh:453`). The latest pass recorded on a merged PR is #194's verify summary: branch commit `cd1ff7c`, merged as `2506457`; "Play Billing build: 7 libraries carry 142 third_party_licenses notices; 142 shipped, 0 missing". CI still doesn't run it (`.github/workflows/android.yml:73`): the run on `dc48c03` (41209086392, 2026-10-31 08:12 MDT) ended "failure" before starting, with *"The job was not started because recent account payments have failed or your spending limit needs to be increased"*. It wasn't re-run here (no Gradle in a docs task). Redo it on the real billing AAB before production | QA (redo on the release AAB); Ko fixes GitHub Actions billing (T3) |
| G4. Copyleft check of the real `playRelease` billing build | Done | QA built `playRelease -PplayBilling=true` from `main` @ `c8d50f5` (placeholder product ID; only that `BuildConfig` string differs from the real **C11** build) and inspected the APK: no GPL, LGPL, EPL, NPL, APSL or CPL code, no Google `.so`, no espeak-ng. Store's §3 answer is confirmed; the only weak copyleft is MPL-2.0 Eigen in sherpa-onnx (already noticed). See [NOTICES-REVIEW §3a](NOTICES-REVIEW.md#3a-release-apk-check-g4-2026-10-30). PR: `feature/g4-license-scan`. Redo after any dependency change. **P12** (Ko or a lawyer) is still open | QA (redo only if dependencies change) |

---

## 0. What the build does today (read first)

I built the **merged release manifest** (`./gradlew :app:processReleaseMainManifest`, `main` @ `63a0020`) and searched it. The source manifests are `app/`, `actions/`, `chat/` and `voice/src/main/AndroidManifest.xml`.

*Note (2026-10-30):* that command is a record of the run then. Today, run Gradle via `scripts/verify.sh` or under the lock (`flock /workspace/companion/.verify.lock`, once `companion_disk_ok` passes and MemAvailable is at least 4 GB); see [CONTRIBUTING](CONTRIBUTING.md#worktrees-on-the-shared-build-box).

| Check | Result |
|---|---|
| **`specialUse` foreground service** | **Exists since PR #56 (`6222ec6`).** `.app.overlay.OverlayService`, `exported="false"`, `foregroundServiceType="specialUse"`, `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` = `floating_companion_overlay`, with `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_SPECIAL_USE` (`app/src/main/AndroidManifest.xml`). It's the only FGS; there's **no `microphone` (or any other) FGS type**. The declaration in §1 is now due if the overlay ships. |
| Overlay (`SYSTEM_ALERT_WINDOW`) | **Declared since PR #56.** Opt-in and off by default; the user grants "Display over other apps" on Android's own page (§1.4). It needs the Console's permission declaration only if Play asks; we found no Console form specific to `SYSTEM_ALERT_WINDOW` **[CONSOLE?]**. |
| Flavors | **`play` (default) and `direct`** (`app/build.gradle.kts`). Today they differ only in name: both set `OVERLAY_ENABLED = true`, and the merged `playRelease` and `directRelease` manifests were identical. Upload `playRelease` (`bundlePlayRelease`). Since `feature/overlay-followups`, `directRelease` is disabled (`androidComponents.beforeVariants`), so `playRelease` is the only release variant. |
| Permissions in the merged manifest | **Re-checked for `cc5c809`:** the merged `playRelease` manifest (`:app:processPlayReleaseManifest`, built 2026-10-30 11:01 MDT from `2b68ea0`, whose only differences from `cc5c809` are three files under `docs/`, with no `*.xml`, `*.kts` or `*.toml` change) declares `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `com.android.alarm.permission.SET_ALARM`, `INTERNET`, `RECORD_AUDIO` and AndroidX's own `…DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. **New since `13d319c`: `ACCESS_NETWORK_STATE` in every build** (`app/src/main/AndroidManifest.xml:13`, added with the model download in #126; comment at `:11-12`). It's a normal permission, used only by `isActiveNetworkMetered` so the download card can recommend Wi-Fi (`app/.../chat/ChatViewModel.kt:197-199` at `c04b0d8`); it needs no Console form and sends nothing. No `READ_CALENDAR`/`WRITE_CALENDAR`, `USE_EXACT_ALARM`, `AD_ID`, location or other FGS type, and no `tools:node` removal in any source manifest. A `playRelease` built with `-PplayBilling=true` also gets `com.android.vending.BILLING` from the Play Billing Library (merged manifest checked on `feature/play-billing` after merging `449a8bd`; no location permission despite `play-services-location`). `SYSTEM_ALERT_WINDOW` and `SCHEDULE_EXACT_ALARM` are special app access, `POST_NOTIFICATIONS` and `RECORD_AUDIO` are runtime permissions, the AndroidX one is the app's own signature permission, and the rest are normal install-time permissions; `scripts/check-permissions.sh --manifest <that merged manifest>` passes (7 sensitive permissions, all named in DATA_SAFETY.md; run 2026-10-30). ~~Rebuilt at `13d319c`: … `ACCESS_NETWORK_STATE` only with `-PplayBilling=true`.~~ |
| `USE_EXACT_ALARM` | **Not declared** (§2). Still true in the merged `playRelease` manifest for `cc5c809` (the only match is a comment, line 28). |
| When notifications and exact alarms are asked | Since PR #43 (`b8eefea`): skippable onboarding pages, **Allow** on the chat card when a reminder needs them, and `PermissionsActivity` (`ActivityPermissionRequester`; PRIVACY.md A.6). **Since #150 and #164 (checked at `cc5c809`):** when notifications, or only the Reminders channel, are switched off in Settings (any Android version), `set_reminder` saves nothing and the card opens the app's notification settings page or that channel's page (`actions/.../tools/SetReminderTool.kt:194-211`; `app/.../chat/AndroidPermissions.kt:83`, `:87`); the onboarding notifications page also shows below Android 13 when they're switched off (`app/.../onboarding/OnboardingContent.kt:203-223`). These are on-device checks (`actions/.../platform/AndroidPlatform.kt:30`, `:36-40`) with no new permission. |
| Report button (AI policy) | **Built (PR #40, `c81c9b4`).** Long-press or ⋮ on a finished AI reply › **Report this reply** (`app/.../report/ReportableBubble.kt`, `BubbleMenu.kt`); reports are saved in app-private `filesDir/reports` and only leave the phone if the user taps **Send to developer…**, which opens their own email app (`ReportSender.kt`, `ACTION_SENDTO`). Settings › **Safety & reports** lists, sends and deletes them (`ReportUi.kt`). See §3. |
| Chat model | **Updated at `cc5c809`:** release builds reply with the on-device model, `LocalLlmBackend` (`app/.../chat/ChatSession.kt:186` at `c04b0d8`), after the user's **Download** tap (§5 step 7c; DATA_SAFETY.md §5). `EchoLlmBackend` is only the fallback in builds without the native bridge (`ChatSession.kt:149` at `c04b0d8`). ~~Still `EchoLlmBackend` (`ChatSession.kt`).~~ |
| Trial and paywall | Wired into `:app` (feature/licensing-wiring): enforced in release, off in debug (§6). Release has **no working store by default**: Unlock and Restore report "store unavailable". **Play Billing** (on `main` since #69; offline grace added by #315, merged as `be7b7063`): `PlayBillingGateway` + `:licensing-play` (Play Billing Library 9.1.0), used only by `playRelease` built with `-PplayBilling=true` (§6). A bought unlock stays valid for **14 days** without a store check (`licensing/.../OfflineGrace.kt:26`; **PENDING Ko**, [KO-OPEN-DECISIONS](KO-OPEN-DECISIONS.md)). |
| **Target SDK** | ✅ **`targetSdk = 36`, `compileSdk = 36`** (`app/build.gradle.kts`; PR #47, `071faa1`). Every library module's `compileSdk` and the root lint `targetSdk` (`build.gradle.kts`) are 36 too, and the merged release manifest at `dd752be` has `targetSdkVersion="36"`. This meets *"Starting August 31, 2026: New apps and app updates must target Android 16 (API level 36) or higher to be submitted to Google Play"* ([PC/11926878](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en)). |
| `applicationId` | `com.kokannadian.companion`, marked `// PLACEHOLDER`. *"Package names … are unique and permanent … can't be deleted or re-used"* ([PC/9859152](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en)). **[DECISION]** Set the final ID before the first upload, even to internal testing. |

---

## 1. `specialUse` foreground service for Maya's overlay

**On `main` since PR #56 (`6222ec6`; re-checked at `13d319c`).** §1.2–§1.6 now describe the merged code: `app/src/main/kotlin/com/kokannadian/companion/app/overlay/` (`OverlayService`, `OverlayController`, `OverlayToggleCard`, `OverlayCopy`, `OverlayPrefs`) and `res/values/strings_overlay.xml`. Lead's decisions (from Lead, not Ko) are labelled; where the code doesn't match them yet it says **GAP**. Whether to ship the overlay at all is still §7 item 5; if Ko picks the in-app-only fallback ([STORE.md §1.4](STORE.md)), skip this section and turn the overlay off in `play`.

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

### 1.2 Manifest (on `main`)

```xml
<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />

<service
    android:name=".app.overlay.OverlayService"
    android:exported="false"
    android:foregroundServiceType="specialUse">
    <property
        android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
        android:value="floating_companion_overlay" />
</service>
```

- Copied from `app/src/main/AndroidManifest.xml` and confirmed in the merged `playRelease` manifest (§0). `OverlayService` passes `FOREGROUND_SERVICE_TYPE_SPECIAL_USE` to `startForeground` on API 34+ and returns `START_NOT_STICKY`.
- The subtype is a short tag, not a sentence. The full explanation goes in the Console text (§1.3).
- **The overlay has no microphone.** Re-checked at `d7fe5ad`, on `feature/overlay-followups` (merged as #62) and again at `32a8ca3` in the merged `playRelease` manifest (`:app:processPlayReleaseMainManifest`): the overlay service never opens the mic. The only `<service>` is `OverlayService` with `foregroundServiceType="specialUse"`; the merged release manifest has `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` and **no `FOREGROUND_SERVICE_MICROPHONE` and no `microphone` type** (`scripts/check-permissions.sh` now enforces `specialUse` only). `RECORD_AUDIO` (from `voice`) is used only by in-app screens.
- **Lead's decision on push-to-talk (from Lead, not Ko):** the overlay service never records audio. Long-pressing Maya opens the app's own push-to-talk screen, so the mic is only used from a foreground activity, and `specialUse` is the only FGS type needed.
  - **PR #55 merged** (`0b5abda`; `main` `d7fe5ad`). It adds `app/.../overlay/voice/PushToTalkActivity.kt` (not exported, `singleTop`, own task, intent action `com.kokannadian.companion.action.PUSH_TO_TALK`). The mic opens only while the user holds its button and the screen is visible: `onStop()` calls `session.cancel()` ("recording only while this screen is visible"); press = listen, release = send, drag off = cancel (`PushToTalkSession`). Mic permission is asked there. **Deleted in #64** (`54aab2d`, commit `f100b66`: "Deletions approved by Ko (2026-10-29)"): `voice/.../android/PushToTalkService.kt`, `voice/.../MicForeground.kt` (and its `ic_voice_listening` icon), `app/.../overlay/voice/MicPermissionActivity.kt`, `OverlayVoiceSession.kt` and `OverlayVoiceInstaller.kt`, with their tests. `OverlayVoiceManifestTest` asserts none of them is declared; the merged `playRelease` manifest at `32a8ca3` has no such service or activity. `PushToTalkActivity` is the only mic path from the overlay; the in-app chat's Mic button is the other, in-app one.
  - **Wired in #62** (`feature/overlay-followups`, merged as `9fe75d6`): a long-press (450 ms, no approval card pending) always starts `OverlayHooks.ACTION_PUSH_TO_TALK` with `setPackage(own package)` and `FLAG_ACTIVITY_NEW_TASK`, which resolves to `PushToTalkActivity`; `OverlayHooks.voice`, if set, only gets start/end/cancel for mood and UI. If nothing resolved she would say "Voice chat isn't ready yet". Previously (on `d7fe5ad`) the long-press did nothing.
  - **Compliance on that screen (#66, `4bb9b2e`; re-checked in the code at `32a8ca3`, [UNVERIFIED on a device]):** `PushToTalkActivity` checks the age screen, AI notice and onboarding (`PushToTalkGate`) in `onCreate`/`onNewIntent` and before recording; if not passed, it opens the app instead and the mic never opens. Crisis cards and the AI banner are drawn as system cards (call/text buttons) and never spoken; only the companion's own finished reply is spoken. The R1 `AiLabel` sits beside its "Talk to Maya" title (`PushToTalkSession.TITLE`). Tests: `PushToTalkComplianceTest`, `PushToTalkSessionTest`. See [STORE.md §6.3a](STORE.md) issue 6.
  - **Fixed (copy):** the card now says *"She never listens from the home screen. Long-press her to open voice chat in the app."* Previously the toggle card's `OverlayCopy.EXPLAIN` said *"{companion} never reads what's on your screen and only listens while you hold her down to talk"*.

### 1.3 Console declaration text **[CONSOLE?]**

Field labels are paraphrased from [PC/13392821](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en); the live form may word them differently.

- **Foreground service type:** Special use.
- **Use case:** none of the pre-set use cases fits, so enter it manually: *"Floating companion overlay (user-enabled)"*.
- **Description of the functionality:**
  > {{app_name}} is an AI companion app. Users can optionally turn on "Show {{companion}} on your home screen" (off by default). That displays their animated companion character in a small window over other apps that they can tap to chat, drag, or drop on a × to stop. It uses the display-over-other-apps permission, which the user grants on Android's own settings page. The foreground service keeps that window alive while the user is in other apps. It starts only from the app while the user is using it, never at boot, and the system doesn't restart it. While it runs and notifications are allowed, a low-priority notification offers Hide (or Show) and Stop, and tapping it opens the chat. Hide removes the character but leaves the service and notification running; Stop, the character's own Stop menu item, dropping it on the ×, or turning the setting off ends the service. The character is hidden while the screen is off or locked and while the app's chat is open; nothing is drawn while hidden, animation is capped at 12 fps (6 in Battery Saver) and no wakelock is held. The service doesn't record audio, read the screen, or act inside other apps.
  - **K11 caveat (today's truth on `main` @ `c8b8f32`; same fix as [APP-CONTENT-ANSWERS §11](APP-CONTENT-ANSWERS.md) and [STORE.md §1.4](STORE.md) in #260):** the overlay notification shows **when notifications are allowed**. If the user has refused notifications, Android doesn't show it — `OverlayService.kt:307` starts the FGS without checking the notification setting ([KNOWN-ISSUES K11](qa/KNOWN-ISSUES.md#k11), still Ko's decision). The user can still double-tap the companion for Hide / Stop (`OverlayService.kt:808`, `:833-834`; `strings_overlay.xml` `overlay_menu_hide`, `overlay_menu_stop`) or drag it onto the ×. If Actions later fixes K11, reword this paragraph and the caveat again.
- **User impact if deferred:**
  > The companion doesn't appear until the service starts. Nothing is lost; the user just doesn't see the character yet.
- **User impact if interrupted:**
  > The companion disappears mid-use. The overlay is the feature itself, so the user loses it until they open the app again, which brings it back if the setting is still on. No data is lost.
- **Video link:** the unlisted YouTube URL from §1.6.

### 1.4 What triggers it

1. **The switch.** "Show {companion} on your home screen" (`OverlayCopy.TOGGLE_LABEL`, `OverlayToggleCard`), off by default (`OverlayPrefs`, SharedPreferences `overlay`, key `enabled_v1`). It appears in two places:
   - an onboarding page, "Want me on your home screen?" (`OverlayCopy.PAGE_TITLE`; shown when `BuildConfig.OVERLAY_ENABLED`), and
   - the Permissions section of `PermissionsActivity`.
   - **Fixed:** Settings › **Permissions** opens `PermissionsActivity`. Previously: it wasn't on the in-app Settings screen, and `PermissionsActivity` had no in-app entry point ([PRIVACY.md](PRIVACY.md) Part C item 11, handed to Actions). After onboarding, the only way back to the switch is Android's App info › app settings **[UNVERIFIED on a device]**.
2. **The explanation is on the card**, under the switch; there's no separate dialog or Continue button. It reads *"Android calls this "Display over other apps". On the next screen, find {app}, turn it on, then come back. …"* plus *"After a restart she stays off the home screen until you open {app} again."* (`OverlayCopy.EXPLAIN`, `NOTE_REBOOT`; see the copy GAP in §1.2).
3. **Permission.** Turning the switch on without the permission opens `Settings.ACTION_MANAGE_OVERLAY_PERMISSION` for this package (`OverlayController.setEnabled`). This follows Play's guidance to *"Direct users to the system settings page for approval of special permissions (for example, SYSTEM_ALERT_WINDOW)"* ([STORE.md §1.1](STORE.md)).
4. **Start.** Back in the app, `OverlayController.onResume` re-checks `Settings.canDrawOverlays`, saves the choice and starts the service from the foreground UI. If the permission is missing the service stops itself at once.
5. **No start at boot.** There's no boot receiver for the overlay. `MainActivity` calls `OverlayController.onAppOpened()`, which starts the service whenever the app is opened with the switch on and the permission granted.

### 1.5 Notification and how the user stops it

- **Channel:** `maya_overlay`, named "On your home screen", low importance, no badge. When Android shows the notification, it is ongoing, silent, `CATEGORY_SERVICE` (`OverlayService`, `strings_overlay.xml`).
- **Notification (only when notifications are allowed):**
  - Title "{companion} is on your home screen".
  - Text "Tap to chat. Hide or stop her any time." When hidden: title "{companion} is hidden", text "{companion} is hidden but still running. Tap Show to bring her back or Stop to end."
  - Actions **Hide** (or **Show** when hidden) and **Stop**. Tapping the body opens the chat (`MainActivity`).
  - **K11:** if the user has refused notifications, Android doesn't show this notification (`OverlayService.kt:307`; [KNOWN-ISSUES K11](qa/KNOWN-ISSUES.md#k11), still Ko's decision). Paths 2–4 below (double-tap menu, ×, switch) still stop or hide the companion; path 1 is unavailable until notifications are allowed. If Actions later fixes K11, reword this.
- **Hide keeps the service; only Stop ends it.** This matches Lead's decision (from Lead, not Ko). `ACTION_HIDE` removes the companion's window and stops drawing, but the service and notification stay (when shown), and the notification switches to Show. Double-tap › **Hide** does the same (`OverlayService.kt:808`, `:833`).
  - **Fixed (copy):** the hidden notification now says she is hidden *and still running* (above).
- **Ways to stop it** (each calls `stopSelf` and removes the windows):
  1. **Stop** in the notification.
  2. Double-tap Maya › **Stop {companion}**.
  3. Drag Maya onto the × target ("Drop here to stop").
  4. Turn the switch off (`OverlayController.setEnabled(false)`).
  5. Revoke "Display over other apps": the app turns the switch off and stops the service the next time it resumes; the service also stops if it starts without the permission. It doesn't watch for a revoke while running **[UNVERIFIED on a device]** what Android does to the window then.
  6. The system Task Manager's Stop button (Android 13+): not handled specially; `START_NOT_STICKY` means no restart **[UNVERIFIED on a device]**. See [Handle user-initiated stopping](https://developer.android.com/develop/background-work/services/fgs/handle-user-stopping).
  - **Fixed (Lead's decision):** paths 1–3 also turn the switch off and save it (`OverlayService.switchOff`), so she stays off until the user turns her back on.
- **Pauses.** She's hidden and nothing is drawn while the screen is off, while locked, or while the app's chat is in front. Drawing is capped at 12 fps, 6 fps with no walking in Battery Saver, and there are no wakelocks (`OverlayService`, `OverlayRunPolicy`).
- **Dismissed notification.** On Android 14+, users can dismiss ongoing FGS notifications ([Android 14 behaviour changes](https://developer.android.com/about/versions/14/behavior-changes-all)) when the notification was shown. The companion stays visible, so the service stays user-perceptible. The other stop paths still work. (Under K11 with notifications refused, there is no notification to dismiss.)

### 1.6 Demo video: requirements and shot list

> The shot list follows the merged code (§1.4–§1.5). QA's draft overlay test plan (PR #54, still open) maps a similar order to its test steps; see §1.7.

**What Play says about the video:**
- **Content.** The video *"should demonstrate the steps the user needs to take in your app in order to trigger the feature"* ([PC/13392821](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en)).
- **Format.** *"Supported video formats: YouTube link (preferred), cloud storage link to an mp4 or other common video file format"* ([Declare permissions, PC/9214102](https://support.google.com/googleplay/android-developer/answer/9214102?hl=en)).
- **Length.** We found **no FGS-specific length limit** **[UNVERIFIED]**. The only declaration video length Google states is for background location: *"Aim for a video duration of 30 seconds or less"* ([PC/9799150](https://support.google.com/googleplay/android-developer/answer/9799150)). **Target: about 30–40 s.**
- **Captions.** For declaration videos, Google suggests *"a voice-over or captions to help explain"* when the feature isn't obvious ([AccessibilityService declaration, PC/10964491](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en)). Use burned-in captions; narration is optional.
- **Unlisted is our reading.** Store-listing YouTube videos *"must be public (not private or unlisted)"*, but that rule is for the listing ([PC/15501235](https://support.google.com/googleplay/android-developer/answer/15501235?hl=en)). For a declaration we read **unlisted** as fine **[UNVERIFIED reading]**. The link must open without a sign-in.
- **Recording setup.**
  - Record a real Android 14+ phone with the release candidate build (screen recorder, portrait).
  - Leave notifications **allowed** for the app so the overlay notification appears in the shot list (K11: if refused, Android shows none; `OverlayService.kt:307`).
  - Turn on Do Not Disturb, and keep no personal notifications or data on screen.
  - Use the placeholder name until Ko picks one.
- **Upload and filing are [KO].**
  - Upload it to Ko's YouTube channel as unlisted, with monetization off.
  - Don't tick the AI-label box for this video. It's a screen recording, not a store asset, though the character art inside is AI-made.
  - Paste the link in the FGS declaration.

| Time | On screen | Caption / narration |
|---|---|---|
| 0:00–0:04 | Fresh install, `playRelease` candidate. Go through onboarding to "Want me on your home screen?"; the switch is **Off** | "Showing her on the home screen is optional and off by default." |
| 0:04–0:08 | Turn the switch on; Android's "Display over other apps" page opens | "Android's own setting grants the overlay permission." |
| 0:08–0:12 | Allow the app, press Back; the card says "On"; the notification icon appears | "The service starts only now, from the user's action." |
| 0:12–0:18 | Finish onboarding, press Home, open the Clock app; Maya walks along the bottom over it; drag her | "She stays visible over other apps. That's what the service keeps running." |
| 0:18–0:21 | Tap Maya; the chat opens and she's hidden while it's open | "Tapping her opens the chat." |
| 0:21–0:25 | Press Home, pull down the shade: "Maya is on your home screen" with **Hide** and **Stop** | "An ongoing notification shows it's running." |
| 0:25–0:29 | Tap **Hide**: Maya disappears; the notification stays, now "{companion} is hidden but still running…" with **Show** and **Stop** | "Hide only puts her away; the service is still running." |
| 0:29–0:32 | Tap **Stop**: Maya and the notification are gone | "Stop ends the service." |
| 0:32–0:40 | Reopen the app (she returns because the switch is still on), press Home, double-tap her › **Stop Maya**; or drag her onto the × | "She can also be stopped from her own menu or by dropping her on the ×." |

### 1.7 Settled against the merged code (was: cross-check with QA's draft, PR #54)

Earlier this section listed where this doc and QA's draft test plan (PR #54, `docs/qa/overlay-test-plan.md`, still **open** at `a2e5383`) disagreed. With PR #56 merged, the code decides. QA's draft isn't on `main`, so it's only cited, not treated as fact.

| Topic | On `main` (`13d319c`; push-to-talk row re-checked at `32a8ca3`) | Old §1 draft | QA draft (PR #54) |
|---|---|---|---|
| In-app switch | "Show {companion} on your home screen", on an onboarding page and in `PermissionsActivity` (§1.4) | Differs ("Show Maya on screen", in Settings) | Differs ("Show Maya over other apps") |
| Explainer | Text on the card; the switch opens the system page directly | Differs (dialog with **Continue**) | Differs (**Turn on** / **Not now**) |
| Notification actions | **Hide**/**Show**, **Stop** | Differs (Open/Hide) | Matches |
| What Hide does | Hides her; the service keeps running; only Stop ends it (Lead's decision) | Differs (Hide stopped it) | Matches |
| Her menu | **Double-tap**: Open chat, Hide, Stop {companion} | Differs (long-press) | Differs (long-press › Stop Maya) |
| Service and subtype | `.app.overlay.OverlayService`, `floating_companion_overlay` | Differs | Matches |
| Extra justification | `START_NOT_STICKY`, no boot start, no wakelock, 12/6 fps, hidden while screen off/locked/chat open | None | Matches; battery figures (its O38–O40) need a device run |
| Push-to-talk | None in the overlay. Long-press opens the app's push-to-talk screen (`PushToTalkActivity`, PR #55; launched via `ACTION_PUSH_TO_TALK` since #62, records only while visible and held; age/notice gate, unspoken crisis cards and R1 label since #66; old mic service code deleted in #64; re-checked at `32a8ca3`); `specialUse` is the only FGS type | Matches the decision ("no microphone") | Differs ("in scope", open on a `microphone` type) |
| After Stop | Stays off: Stop turns the switch off and saves it (#62, §1.5) | Not covered | Not covered **[UNVERIFIED]** |
| Video | §1.6 (rewritten, about 40 s, ends with Stop plus a second stop path) | Ended with Hide | Same shape (8 beats, 30–40 s) |

Before filing: run QA's steps on a device (once PR #54 merges) as the evidence for each shot, and close the GAPs in §1.2 and §1.5 or accept them.

---

## 2. `SCHEDULE_EXACT_ALARM` justification, in case Play asks

- **Declared:** yes, in `actions/src/main/AndroidManifest.xml` and in the merged manifest.
- **No declaration form found** (re-read 2026-10-30, about 11:10 MDT). We found no Play Console declaration form for `SCHEDULE_EXACT_ALARM` **[UNVERIFIED; the Permissions Declaration Form appears only if the Console asks for it ([PC/9214102](https://support.google.com/googleplay/android-developer/answer/9214102?hl=en))]**. PC/9214102 says the form *"is displayed during the release process if the app includes an app bundle that requests permissions for which a Permissions Declaration has not been provided to Google Play"*. In PC/13161072 the *"Complete Play Console declaration to indicate app functionality"* line is in the `USE_EXACT_ALARM` considerations, which this app doesn't declare.
- **What Play's policy says.** Apps without an alarm or calendar core *"consider using SCHEDULE_EXACT_ALARM … It provides the same functionality but access must be granted by the user"* ([Permissions and APIs policy, PC/13161072](https://support.google.com/googleplay/android-developer/answer/13161072?hl=en)).
- **Not granted by default.** From Android 14 it's *"no longer being pre-granted to most newly installed apps targeting Android 13 and higher"* ([Android 14 change](https://developer.android.com/about/versions/14/changes/schedule-exact-alarms)).
- **What the code does** ([actions-spec.md](actions-spec.md); `SetReminderTool`, `AlarmReminderScheduler`, `ExactAccessWatcher`):
  - Since PR #43 (`b8eefea`), `ActivityPermissionRequester` opens `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` for this package and re-checks `canScheduleExactAlarms()` when the user comes back. It's reached from a skippable onboarding page ("Let reminders fire on time", Android 12+, only if not already allowed), from the chat card the first time a reminder can't be exact (asked **once**: `SetReminderTool`, `ExactAlarmPromptMemory`), and from `PermissionsActivity`. (`AndroidPermissions.kt` is the chat screen's fallback route when no requester is attached.)
  - If access is declined, reminders fall back to inexact `setAndAllowWhileIdle`, and the reply says the reminder "may be up to about an hour late, or later while the phone is asleep" (`SetReminderTool` / `InexactReminderCopy.DELAY`; same wording in `PermissionCopy.EXACT_SKIP_NOTE`).
  - `POST_NOTIFICATIONS` (Android 13+) is a normal runtime dialog, asked from the same three places. Without it, `set_reminder` sets nothing.
  - **Since #150 and #164:** if notifications, or only the Reminders channel, are switched off in Settings, `set_reminder` also saves nothing; the reply says so and the card opens the matching Android settings page (`SetReminderTool.kt:194-211`). The exact-alarm ask comes after these checks (`:212-218`). This doesn't change the justification text below.
  - `RECEIVE_BOOT_COMPLETED` re-arms the user's saved reminders after a reboot.

**Repeating reminders (don't put this in the Console text yet):** `SetReminderTool` accepts optional `repeat` (`SetReminderTool.kt:105-106`, `:135`, `:167`), and Settings › Reminders & Notes › Edit can set a repeat (`RemindersNotesScreen.kt:237-261`). Typed chat phrases still can't ask for a repeat ([KNOWN-ISSUES K5](qa/KNOWN-ISSUES.md#k5); [REQUIREMENTS-TRACE R1](REQUIREMENTS-TRACE.md) gap (b)). Phone-untested from the model. So the justification below claims only a user-created reminder at a specific time — not "repeating" and not guaranteed on-the-dot when exact-alarm access is declined (inexact fallback, K15).

**Justification text, if asked:**
> The app lets the user ask their companion to set a reminder for a specific time ("remind me at 3 PM to call the pharmacy"). The reminder is a notification the user explicitly asked for at that time, so it needs to fire on time even when the device is idle. We use SCHEDULE_EXACT_ALARM only for these user-created reminders. Access is requested from the user through the system "Alarms & reminders" page: once during setup (the user can skip it) and once when they first set a reminder without it. If the user declines, reminders still work as inexact alarms and the app tells the user they may be late. We don't use exact alarms for any background work, syncing or ads.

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
| Prevent restricted content | PG-13 [CONTENT_POLICY.md](CONTENT_POLICY.md), persona deflections, the `:chat` safety filter (`KeywordReplySafety`) and the PG-13 test suites (`chat/src/test/.../pg13/`) | Partly built (re-checked at `be2f783`): `KeywordReplySafety`, plus PR #59's `SelfHarmOutputFilter` and `AiHonesty`, review every reply in `ChatController.runTurn`, and none can be switched off. They're keyword-based, and ~~the real model isn't wired yet~~ the real model runs in release builds since #126 (7c; [LISTING.md §1.0](LISTING.md#10-release-gate-read-first)). Crisis handling, the AI notices and the age screen: STORE.md §6.3a |
| In-app report, without leaving the app | Long-press or ⋮ on any AI reply, then **Report this reply**; also Settings › Safety & reports ([REPORTING.md §4–5](REPORTING.md)) | **Built** (PR #40, `c81c9b4`; §0). Re-check it on the release candidate before filing |
| Use reports to inform filtering | The triage loop in [REPORTING.md §7](REPORTING.md) | Process only |
| Whether "report to developers" can be a user-sent email | [REPORTING.md §1 and §10](REPORTING.md) | **[UNVERIFIED reading]** |

**Console AI question.** We found no public Help page for an App content question about AI behaviour. Follow [REPORTING.md §10.2](REPORTING.md), step 1 **[CONSOLE?]**.

### 3.2 Reviewer access instructions

<a id="32-reviewer-access-instructions-future-until-the-model-ships"></a>

**Re-checked at `cc5c809`:** no longer **[FUTURE]**: release builds have the on-device model since #126 (§0 Chat model row). The model is downloaded only after a **Download** tap on the chat card (`app/.../chat/ModelSetupCard.kt:109`), so the text below says so.

- **Section name.** The Help page now calls this section **"Sign-in details"** (*Policy and programs › App content*). The older name was "App access" **[CONSOLE?]**.
- **What it's for.** It's for restricted parts of the app: *"If your entire app or parts of your app are restricted based on login credentials, sign in details, memberships, location, or other forms of authentication, you must provide all required details"* ([PC/9859455](https://support.google.com/googleplay/android-developer/answer/9859455)).
- **What we answer: Yes** (*"Is any part of the app restricted?"*). The app has no login, but after the trial chat is behind a **one-time product** (`licensing-play/.../PlayStoreBillingClient.kt:72` `ProductType.INAPP`; trial `licensing/.../TrialConfig.kt`). Play's helper text puts that under Yes: *"Yes: If the app includes any of the following: … payments, such as one-time products, memberships, subscriptions, and / or access tiers …"* ([policy declarations, Sign-in details](https://developers.google.com/android-publisher/app-store-review/policy-declarations)). This matches [APP-CONTENT-ANSWERS §4](APP-CONTENT-ANSWERS.md#4-sign-in-details-formerly-app-access). Use the instructions below, plus how the reviewer continues past the trial **[KO DECISION] C14**.

> No account or login. On first launch, enter a birth year at least 18 years ago on the age screen, tap "I understand" on the notice screen, then complete the short onboarding (Next … "Let's chat", or Skip). An under-18 answer locks the app until its storage is cleared (Android Settings › Apps › Storage › Clear storage). In the chat, tap "Download" on the card that offers the on-device chat model (a one-time download of about 1.1 GB from Hugging Face; Wi-Fi recommended). After that, replies come from the phone and chat works offline.
> To report AI content: in the chat, long-press any reply from Maya (or tap the ⋮ icon on the reply) and choose "Report this reply". Pick a reason and tap "Save report". Saved reports are under Settings (top of the chat screen) › Safety & reports, where they can also be sent to us by email.
> All features are available during the free trial (3 days or 50 messages); after that, a one-time purchase unlocks the app.

**Note [KO DECISION] C14.** A reviewer who passes 50 messages hits the paywall, so the answer is **Yes**, not "All functionality is available without special access" (that wording is for apps where *"no content requires payment"*, same page). What stays open is **how** the reviewer gets past the trial: Play's account-based options (for example licence testers) aren't confirmed for reviewers **[UNVERIFIED]**. Either way, make sure the report flow is reachable in the first few messages. (This replaces the earlier "Recommend A: no special access" draft, which APP-CONTENT-ANSWERS §15 item 1 flagged.)

### 3.3 AI label on store images

- **What Play says.** *"You must provide a self-declaration for any submitted assets … Images and videos used in your Store listings, Promotional content, YouTube videos etc."* Each upload flow shows a checkbox: *"Regulations require that AI-generated content be labeled under certain circumstances"* ([Declaring AI-generated content, PC/17262077](https://support.google.com/googleplay/android-developer/answer/17262077?hl=en)).
- **Our assets.** The character and Play art were made with GenerateImage ([design/ART-LICENSES.md](../design/ART-LICENSES.md)).
- **Tick the box [KO]** on each of these in Store listings:
  - the app icon `docs/store-assets/hi-res-icon-512x512.png` (the 32-bit upload copy; `design/ic_launcher_play_512.png` is a 24-bit design copy, don't upload it)
  - the feature graphic `docs/store-assets/feature-graphic-1024x500.png`
  - every screenshot in `docs/store-assets/screenshots/final/` (the upload set; `design/store/` holds superseded mocks), which show the AI-generated character
  - Checked against Play's current rules in [store-assets/AUDIT.md](store-assets/AUDIT.md) (2026-11-15).
- **If unsure,** tick it. The label is shown on Play, and that is accurate.
- **Separate issue:** ART-LICENSES.md says commercial-use rights for GenerateImage output are **unconfirmed**. Ko must confirm them before a paid release.

### 3.4 AI-generated content answers (re-checked at `fda17657`, 2026-11-15)

Google pages read on 2026-11-15:
- [AI-Generated Content policy (PC/13985936)](https://support.google.com/googleplay/android-developer/answer/13985936?hl=en)
- [Prepare your app for review (PC/9859455)](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en)
- [Declaring AI-generated content in Play Console (PC/17262077)](https://support.google.com/googleplay/android-developer/answer/17262077?hl=en)

Nothing has been submitted.

| Question or requirement | Answer | Code at `fda17657` |
|---|---|---|
| Is the app covered? The policy lists *"Text–to-text conversational generative AI chatbots, in which interacting with the chatbot is a central feature of the app"* | **Yes.** Release builds reply with an on-device model (llama.cpp running Qwen2.5-1.5B-Instruct, downloaded only after a **Download** tap). Builds without the native library use a placeholder and say so | `app/src/main/kotlin/com/kokannadian/companion/app/chat/ChatSession.kt:187` (`LocalLlmBackend`), `:150` (Echo fallback only when native isn't compiled in); `chat/.../llm/ModelCatalog.kt:27`; `chat/build.gradle.kts:10-14` |
| *"prohibiting and preventing the generation of Restricted Content"* | Every model reply is checked before it's shown. `SelfHarmOutputFilter` replaces self-harm content with the crisis card. `KeywordReplySafety` reviews the reply and deflects or replaces it. `AiHonesty` stops it from claiming to be human. None of them can be switched off. They're keyword-based, and the PG-13 prompt set hasn't yet been run on a phone against the model **[UNVERIFIED]** ([LISTING.md §1.4a](LISTING.md)) | `chat/src/main/kotlin/com/kokannadian/companion/chat/ChatController.kt:178` (default `KeywordReplySafety`), `:710-722` (`runTurn`); `chat/.../safety/CrisisDetector.kt:231`; `chat/.../safety/KeywordReplySafety.kt:17`; `chat/.../compliance/AiHonesty.kt:10` |
| *"must contain in-app user reporting or flagging features that allow users to report or flag offensive content to developers without needing to exit the app"* | **Built.** Long-press or ⋮ on a finished AI reply opens **Report this reply**. The report is saved in the app and listed in Settings › Safety & reports. Reporting happens in the app. Delivery to the developer opens the user's email app after a preview. Whether a user-sent email counts as reporting "to developers" is the open reading in §3.1 **[UNVERIFIED reading]**. The recipient address is still an empty placeholder, so it must be filled before release **[KO]**; `{{contact_email}}` is also used in DATA_SAFETY §2 | `app/src/main/res/values/strings.xml:19`; `app/.../report/BubbleMenu.kt:10`; `app/.../report/ReportableBubble.kt:38`; `ChatSession.kt:106`; `app/.../report/ReportSender.kt:67` (`ACTION_SENDTO`); `strings.xml:15` (`report_email`, empty) |
| *"Developers should utilize user reports to inform content filtering and moderation in their apps."* | Process, not code: the triage loop in [REPORTING.md §7](REPORTING.md) | n/a |
| Is there an App content form for AI? | **None found.** PC/9859455, re-read 2026-11-15, lists no AI declaration on the App content page **[CONSOLE?]**. Read the real screen before you answer. If a question appears, answer it from this table | n/a |
| AI label on store images (PC/17262077: *"You must provide a self-declaration for any submitted assets"*) | **Tick it** on the icon, feature graphic and every screenshot (§3.3) **[KO]** | `docs/store-assets/` (§3.3) |
| Does AI chat change the Data safety answers? | **No.** Chats are processed only on the phone and aren't collected. Only an emailed report reaches the developer ([DATA_SAFETY §3b](DATA_SAFETY.md), [§9](DATA_SAFETY.md#9-re-check-at-fda17657-2026-11-15-play-billing-model-download-voice-sdks-and-internet)) | `chat/src/main/cpp/llama_bridge.cpp:6` (*"No network I/O anywhere"*) |

---

## 4. IARC content rating (summary)

The full draft answers and reasoning are in [LISTING.md §2](LISTING.md). In short:
- **Category:** "All Other App Types".
- **Content:** no violence beyond mild or fantasy references, no sexual content or nudity, mild suggestive themes **Yes** (answered with Light flirting on; it's off by default, `app/.../settings/CompanionSettings.kt:75`; [APP-CONTENT-ANSWERS §1.1](APP-CONTENT-ANSWERS.md#11-the-light-flirting-setting-checked-in-code)), mild language **Yes**, drug or alcohol references **Yes – references only**, no gambling, no horror. **Re-checked at `cc5c809`:** #150, #157 and #164 changed reminder and calendar wording only, so these answers still hold.
- **Interaction and sharing:** no user-to-user interaction, no sharing of location or user content, no unrestricted internet.
- **Digital purchases:** **Yes** with the one-time unlock ([STORE.md](STORE.md), decision 7).
- **AI:** disclose AI-generated text if asked.
- **Expected result:** roughly Teen / PEGI 12 **[UNVERIFIED; IARC calculates it]**.
- **Target audience** is a separate form. **OPEN ([KO DECISION] C1).** Ko said 13+ on 2026-10-29 (tick "Ages 13-15", "Ages 16-17" and "Ages 18 and over"; [Target audience, answer/9867159](https://support.google.com/googleplay/android-developer/answer/9867159)), but that conflicts with the merged under-18 age gate, so C1 now asks Ko to choose **18+ only** or **13+ with a teen mode** ([KO-DECISIONS.md](KO-DECISIONS.md) C1; both variants in [APP-CONTENT-ANSWERS §5](APP-CONTENT-ANSWERS.md#5-target-audience-and-content-two-c1-variants)). Don't fill this form until Ko answers. **[KO]**
  - **Families policy:** with 18+ only, no child group is selected. With 13+, the Families policy **may apply in some locales**: Help says of both "Ages 13-15" and "Ages 16-17" that the group *"may be considered to include children in some locales"*, and *"Any apps that include children in their target audience must comply with Google Play's Families Policy Requirements"* ([PC/9867159](https://support.google.com/googleplay/android-developer/answer/9867159); [Families, PC/9893335](https://support.google.com/googleplay/android-developer/answer/9893335)). Which locales is **[UNVERIFIED]** **[NOT LEGAL ADVICE]**.
  - **Restrict Minor Access** is only offered when 18+ is the only group, so it isn't available with 13+ **[CONSOLE?]**.
  - **CONFLICT (open, for Lead and Persona):** Ko's answer is **13+** (his own words, 2026-10-29: "Keep the Play target audience at 13+."). The app's age gate from PR #59 (`chat/.../compliance/AgeGate.kt`, `app/.../safety/SafetyScreens.kt` `UnderAgeScreen`, `ComplianceCopy.UNDER_AGE_TITLE` "This app is for ages 18 and over") **locks out everyone under 18**, so Play's target audience and the in-app gate disagree: a 13–17-year-old could install from Play and then be locked out. Lead and Persona need to decide whether the gate moves to 13 (a code change) or Ko changes his answer. Lead's earlier advice was 18+ (STORE.md §6.7); that was Lead's, not Ko's, and Lead is confirming with Ko. Until that's settled, the docs that still say 18+ are listed in STORE.md §6.7a.
- **Answer for the worst plausible AI output** ([REPORTING.md §10.2](REPORTING.md), step 2).

---

## 5. Play Console checklist (in order)

**Click-by-click version:** [PLAY-CONSOLE-RUNBOOK.md](PLAY-CONSOLE-RUNBOOK.md), re-checked against live Help on 2026-10-30. Its [§9](PLAY-CONSOLE-RUNBOOK.md#9-contradictions-and-gaps-found) listed where this checklist was out of date. Those items were fixed here on 2026-10-30 (steps 3, 5, 6, 9, 21, 23 and the paths in D and E).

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
   - **[KO] Device verification (personal accounts).** Personal account owners *"must verify access to an Android device using the Play Console mobile app before publishing apps"* ([PC/6112435](https://support.google.com/googleplay/android-developer/answer/6112435?hl=en), Step 6). In the web Console go to **Home**, find *"Verify that you have access to an Android mobile device"*, click **View details**, scan the QR code to open the **Play Console mobile app**, sign in as the account owner, select the account and tap **Verify**. The phone must be a *"non-rooted physical Android mobile device that runs at least the Android 10 operating system"* ([PC/14316361](https://support.google.com/googleplay/android-developer/answer/14316361?hl=en)). Do it early: phone-number verification for individual accounts can't proceed until device verification is done ([PC/10841920](https://support.google.com/googleplay/android-developer/answer/10841920?hl=en)). Click order: [RUNBOOK §1.4](PLAY-CONSOLE-RUNBOOK.md#14-device-verification-personal-accounts-pc14316361).
4. **Know the testing rule for new personal accounts.** It applies to personal accounts created after Nov 13, 2023: *"must run a closed test for their app with a minimum of 12 testers who have been opted in continuously for at least 14 days"* before applying for production ([PC/14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)). **[KO] Start recruiting 12+ testers now** (Google accounts on Android).
5. **[KO] Create a payments profile** to sell the unlock, then add and verify the bank account. Two current Help pages give different paths to the same page **[unverified which one today's Console shows]**:
   - *Manage account › Play apps settings › Monetization settings › Payments profile* → **Create payments profile** → **Submit** ([PC/7161426](https://support.google.com/googleplay/android-developer/answer/7161426?hl=en));
   - *Settings* → under *"Monetization"* select **Payments profile** → *"How you get paid"* → **Add payment method**, then **Verify** (deposit challenge or bank documents) ([PC/13628312](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en)).
   - Where Play asks for tax details isn't stated on either page **[unverified]**. Click order: [RUNBOOK §5.1](PLAY-CONSOLE-RUNBOOK.md#51-first-payments-profile-and-bank-account).

### B. Before the first upload (code, not Console)

6. **[DECISION] (C2)** Ko picks the final name and the **final package name / `applicationId`** **before step 9 (Create app)**, not just before the first upload: the Create app form itself asks you to *"Enter a package name"*, and *"Package names for app files are unique and permanent … can't be deleted or re-used"* ([PC/9859152](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en)). Set the same ID in `app/build.gradle.kts` before building the first AAB.
7. **Code:**
   - ~~Target **API 36**~~ ✅ **Done (code):** PR #47 (`071faa1`), §0.
   - Wire the real model and real Play Billing for the paywall (§6). ~~The report flow~~ ✅ **Done (code):** PR #40 (`c81c9b4`), §0.
   - Add the real Play Billing gateway with product `full_unlock`. **Groundwork in code** (`feature/play-billing`, §6). Still needed: the real product ID (`-PunlockProductId`), the Console product (step 23) and a licence-tester purchase on a device.
   - ~~Add the privacy-policy link inside the app~~ ✅ **Done (code):** Settings › Privacy policy (`feature/privacy-link`). It's hidden until the release is built with `-PprivacyPolicyUrl=https://…` (https only). **Pending: the real URL** ([LISTING.md §3](LISTING.md)).
8. **[KO] Create an upload key** with Android Studio or `keytool` and keep it off the repo and off this box. How to add the GitHub secrets, sign locally, and check the artifact is in [RELEASE-SIGNING.md](RELEASE-SIGNING.md). For new apps, the app is *"automatically enrolled"* in Play App Signing with Google-generated keys; the upload key must be RSA 2048-bit or more ([PC/9842756](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en)). Build a signed release **AAB** (`bundlePlayRelease` or `bundleRelease`; `directRelease` is disabled, so both build the play flavor only).

### C. Create the app

9. **[KO] Create the app:** *Create app*, then enter the name, the **package name** (the C2 `applicationId` from step 6; permanent), default language, app or game, **free or paid**, and the contact email. Accept the *"Developer Program Policies"*, *"US export laws"* and *"Play App Signing Terms of Service"* ([PC/9859152](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en)).
   - **[DECISION] Choose "Free".** The planned model is a free download plus an in-app unlock.
   - Note: *"Once your app has been offered for free, the app can't be changed to paid"* ([PC/6334373](https://support.google.com/googleplay/android-developer/answer/6334373?hl=en)).

### D. App content declarations ([PC/9859455](https://support.google.com/googleplay/android-developer/answer/9859455))

**Where:** current Help pages disagree on the menu path to the App content page: *Monitor and improve › Policy and programs › App content* ([PC/9859455](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en)), *Policy and programs › App content* (same page, sign-in details section) and *Policy › App content* ([PC/9859655](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en)) **[unverified which one today's Console shows]**.

Draft answers for steps 11–18, with live Help quotes, the two C1 variants and the contradictions found: [APP-CONTENT-ANSWERS.md](APP-CONTENT-ANSWERS.md) (DRAFT for Ko, not submitted).

10. **Privacy policy URL.** Host it first ([LISTING.md §3](LISTING.md); **[DECISION]** A, B or C; **[KO]** to publish). Use the same URL in the release build (`-PprivacyPolicyUrl=…`) so the in-app link matches.
11. **Ads:** No. See [APP-CONTENT-ANSWERS §2](APP-CONTENT-ANSWERS.md).
12. **Sign-in details / App access:** **Yes** (one-time product), §3.2; how the reviewer gets past the trial is **C14**. See [APP-CONTENT-ANSWERS §4](APP-CONTENT-ANSWERS.md).
13. **Content rating:** §4 and [LISTING.md §2](LISTING.md). See [APP-CONTENT-ANSWERS §1](APP-CONTENT-ANSWERS.md).
14. **Target audience and content:** **OPEN (C1)**: 18+ only, or 13+ with a teen mode. Ko said 13+ on 2026-10-29, which conflicts with the under-18 age gate (§4, [LISTING.md §2](LISTING.md)). See [APP-CONTENT-ANSWERS §5](APP-CONTENT-ANSWERS.md) for both variants.
15. **Data safety:** [DATA_SAFETY.md](DATA_SAFETY.md). **Re-checked at `fda17657` (2026-11-15):** no answer changes; Play Billing, the model download, voice, SDKs and `INTERNET` are in [DATA_SAFETY §9](DATA_SAFETY.md#9-re-check-at-fda17657-2026-11-15-play-billing-model-download-voice-sdks-and-internet). **Re-checked at `c04b0d8`:** no answer changes after #143. #194 (TTS audio never stored) merged as `2506457`, tests only, no answer changes; #196 (AI-written label) merged as `0c6e261`: only model tool-call items are labelled, on the device only, no answer changes ([APP-CONTENT-ANSWERS §17](APP-CONTENT-ANSWERS.md)). **[DECISION]** the emailed-reports entry ([REPORTING.md §10.3](REPORTING.md)). **Deletion questions** ([DATA_SAFETY.md §8](DATA_SAFETY.md#8-data-deletion-and-account-deletion-checked-live-2026-10-30), checked live 2026-10-30): no account-deletion URL is needed, because the app has no accounts; answer **No** to account creation. *"Do you provide a way for users to request that their data is deleted?"* only appears if the first question is **Yes** (Form B, C9). Then answer **Yes**: email `{{contact_email}}`, with the 90-day mailbox deletion (C8). No separate deletion web page is needed. Privacy policy §6 already lists every way to delete data. **[NOT LEGAL ADVICE]** See [APP-CONTENT-ANSWERS §10](APP-CONTENT-ANSWERS.md).
16. **Advertising ID:** No. The merged manifest has no `AD_ID` permission ([PC/6048248](https://support.google.com/googleplay/android-developer/answer/6048248?hl=en)) **[CONSOLE?]**. See [APP-CONTENT-ANSWERS §3](APP-CONTENT-ANSWERS.md).
17. **Remaining declarations:** answer the government, financial features, health and news questions as "No" or "Not applicable" **[CONSOLE?]**. Answer any AI question per §3.1 and §3.4. See [APP-CONTENT-ANSWERS §6–§9, §14](APP-CONTENT-ANSWERS.md).
18. **Foreground service declaration:** only once the overlay ships (§1) **[FUTURE]**. See [APP-CONTENT-ANSWERS §11](APP-CONTENT-ANSWERS.md).

### E. Store listing

**Where:** Help names the listing page two ways: **Main store listing** (*Grow users › Store presence › Main store listing*, [PC/9866151](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en)) and **Store listings** (*Grow users › Store presence › Store listings*, [PC/9859152](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en)) **[unverified which one today's Console shows]**. Category and tags are on **Store settings** (*Grow users › Store presence › Store settings*, [PC/9859673](https://support.google.com/googleplay/android-developer/answer/9859673?hl=en)).

19. **Copy:** use [LISTING.md §1](LISTING.md), and respect its **release gate**: no claims for unbuilt features.
20. **Graphics:** upload the icon, feature graphic and screenshots ([STORE.md §4](STORE.md)). Tick the **AI label** on each (§3.3) **[KO]**.
21. **Category and contact email:** **[DECISION]** the store category and tags are **C19** ([KO-DECISIONS](KO-DECISIONS.md#1-before-the-closed-test-20-items); suggestion Productivity, [RUNBOOK §3.1](PLAY-CONSOLE-RUNBOOK.md#31-store-settings-category-tags-contact-details); [PC/9859673](https://support.google.com/googleplay/android-developer/answer/9859673?hl=en)). The contact email (C4) must match `REPORT_EMAIL` ([REPORTING.md §11](REPORTING.md), decision 1).

### F. Releases

22. **Internal test** (optional but recommended):
    - Up to 100 testers.
    - It *"can start … before completing app setup"* ([PC/9845334](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en)).
    - Upload the AAB; this is where Play App Signing is set up on the first upload ([PC/9842756](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en)).
    - Answer any Permissions Declaration Form that appears ([PC/9214102](https://support.google.com/googleplay/android-developer/answer/9214102?hl=en)).
    - Watch out: a tester opted into internal testing *"is no longer eligible to receive an open or closed test"* until they opt out ([PC/9845334](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en)). Keep the 12 closed testers out of internal testing, or have them opt out first.
23. **Create the one-time product** (C11 ID, suggested `full_unlock`; price C10, suggested US$9.99) once a billing-enabled AAB has been uploaded **[KO] [DECISION]** for price and trial ([STORE.md](STORE.md), decisions 7–8).
    - Path: *Monetize with Play › Products › One-time products* → **Create one-time product** → Product ID, Name, Description → tax and compliance → **Next** → a **Purchase Option ID** with purchase type **Buy** → regional availability and pricing → **Activate** ([PC/16430488](https://support.google.com/googleplay/android-developer/answer/16430488?hl=en)). The older page still calls it *In-app products* ([PC/1153481](https://support.google.com/googleplay/android-developer/answer/1153481?hl=en)).
    - Product IDs *"must start with a number or lowercase letter"* and *"can't be changed or reused"*; the app needs the `com.android.vending.BILLING` permission (PC/1153481). Whether the Console blocks creation until that AAB is uploaded: **[UNVERIFIED Console order]**.
    - Keep **one** purchase option: the code reads a single `oneTimePurchaseOfferDetails` (`PlayStoreBillingClient.kt:81`). Click order: [RUNBOOK §5.4](PLAY-CONSOLE-RUNBOOK.md#54-create-the-one-time-product-pc16430488).
24. **Closed test:** plan, tester instructions, 14-day schedule and production-access answers in [CLOSED-TEST-PLAN.md](CLOSED-TEST-PLAN.md).
    - Upload the **billing build** (`bundlePlayRelease -PplayBilling=true -PunlockProductId=<real ID>`, never `forceUnlocked`) and add every tester as a **licence tester** too (Lead's rule, §6) **[KO]**.
    - Add 12+ testers by email list or Google Group, plus a feedback email or URL ([PC/9845334](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en)).
    - *"You can start a closed test after completing your app setup."*
    - Testers must stay opted in **continuously for 14 days**. Someone who opts out and back in restarts the count ([PC/14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)).
    - Keep a record of feedback; the production application asks for a summary.
    - ⛔ **HARD GATE before steps 25–26:** no production release until the **real Play Billing gateway** has landed in `main`. A build wired to `UnavailableBillingGateway` must never ship to production (§6).
    - ⛔ **Pre-submission check: the real `playRelease` billing build must be checked for copyleft.** Check the actual AAB/APK that goes to production, not the classpath. List its dex classes by package (`dexdump` or `apkanalyzer`) and confirm there is nothing under `com/google/j2objc`, `gnu/trove`, `org/mozilla`, `org/jetbrains/kotlin/`, `org/objectweb` or `org/eclipse`. Then list its `lib/` folder and confirm it holds only `libandroidx.graphics.path.so`, `libdatastore_shared_counter.so` and `libsherpa-onnx-jni.so`. See [NOTICES-REVIEW.md §3](NOTICES-REVIEW.md#3-does-any-copyleft-code-ship-checked-2026-10-29); the 2026-10-29 check was classpath-only, because no release build existed.
25. **[KO] Apply for production** from the Dashboard. The form asks about the closed test, the app and production readiness. *"Review usually takes seven days or less"* ([PC/14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)).
26. **Production release.** After approval, the Production page unlocks. Roll out and send for review ([PC/14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)).

---

## 6. Test builds and licensing flags

**Lead's decision (Lead's rule, not Ko's; 2026-10-29):** Play closed tests use the **billing build** (`-PplayBilling=true -PunlockProductId=<real ID>`) and every closed tester is a **Play licence tester** (Play Console › Settings › License testing), so testers see the real trial and paywall and unlock with a test card at no cost. `-PforceUnlocked=true` is **only for sideloaded test APKs** (GitHub pre-release APKs), which stay unlocked. This replaces the earlier rule that closed-test builds stay unlocked. Background: [PRICING.md §4](PRICING.md#4-closed-tests-licence-testers-or-forceunlocked).

`:app` reads one BuildConfig flag, set in `app/build.gradle.kts`:

| Build | `LICENSING_ENFORCED` | Entitlements | Billing gateway |
|---|---|---|---|
| `assembleDebug` (default) | `false` | always `Unlocked` (`AlwaysUnlockedEntitlementRepository`) | `FakeBillingGateway` (debug source set) |
| `assembleDebug -PenforceLicensing=true` | `true` | real trial (`TrialEntitlementRepository`, DataStore) | `FakeBillingGateway`: try the paywall and a fake purchase with no money involved |
| `assemblePlayRelease` / `bundlePlayRelease` (default) | `true` | real trial | `UnavailableBillingGateway`: Unlock and Restore show "store unavailable" (TODO: Play Billing) |
| `assembleRelease -PforceUnlocked=true` (sideloaded test APKs only) | `false` (`FORCE_UNLOCKED = true`) | always `Unlocked` | `UnavailableBillingGateway` |
| `assemblePlayRelease -PplayBilling=true -PunlockProductId=<id>` | `true` | real trial | `PlayBillingGateway` (`:licensing-play`, Play Billing Library 9.1.0) with product `<id>` |
| `bundlePlayRelease -PplayBilling=true` **without** `-PunlockProductId` | — | — | **Refused** by `app/build.gradle.kts`: the default ID `TODO_KO_full_unlock` is a placeholder |
| `assembleDirectRelease` | — | — | **No such task:** `directRelease` is disabled since #62 (`androidComponents.beforeVariants`), so `assembleRelease`/`bundleRelease` build `play` only. `assembleDirectDebug` uses `FakeBillingGateway` and never contains the Play Billing Library |

- **Sideloaded tester APKs:** build release with `-PforceUnlocked=true`. **Play closed tests don't use it** (Lead's rule above). **Production AABs must be built without it.** Guarded: `app/build.gradle.kts` fails any `bundle*Release` task when `-PforceUnlocked=true` ("Refusing to build an app bundle with -PforceUnlocked=true…"); `assembleRelease -PforceUnlocked=true` still works.
- When not enforced, the trial store isn't created, so nothing is counted. The trial chip in the chat header is hidden. Settings › "Unlock {{app_name}}" still opens the paywall, which shows the unlocked state.
- **⚠ A default release is not shippable.** Once the trial ends, a release build without `-PplayBilling=true` can't be unlocked (§5 step 23; [STORE.md](STORE.md) decisions 7–8).
- **Play Billing (opt-in at build time; on `main` since #69, offline grace from #315).** `PlayBillingGateway` (`licensing/.../billing/PlayBillingGateway.kt`) talks to Play through the `StoreBillingClient` port; the only code that touches the library is `PlayStoreBillingClient` in the separate `:licensing-play` module, linked into `playRelease` only when `-PplayBilling=true`. It connects with retries, queries the one-time product, launches the purchase sheet, **acknowledges before unlocking** (Play refunds purchases not acknowledged within 3 days), restores purchases on every resume, and treats pending payments as not yet unlocked. Without a store check, a bought unlock stays valid for 14 days (`OfflineGrace.kt:26`, **PENDING Ko**); after that the trial rules apply until the store confirms the purchase again. Verification is **on-device only** (no server; [STORE.md](STORE.md), "Licence-check approach per store", lists the risks).
- ⛔ **HARD GATE: no production release until** the Play Billing gateway is in `main`, the AAB is built with `-PplayBilling=true -PunlockProductId=<real ID>` (never `forceUnlocked`), a licence tester has bought, restored and been refunded on a real device **[KO]**, and `scripts/check-bundled-notices.sh` passes (every `third_party_licenses` notice from the Billing, Play services and transport libraries ships in Settings › About › Open-source licences; it runs in `verify.sh` and CI). `UnavailableBillingGateway` must not ship to production: paying users would be locked out after the trial with no way to buy. Internal tests may use a default build; closed tests use the billing build (Lead's rule above). Check this before §5 steps 25–26.
- ~~**[DECISION]** Should Play closed-test builds use `-PforceUnlocked=true`?~~ **Decided by Lead (not Ko):** no. Closed tests use the billing build with licence testers (above). A closed tester who isn't a licence tester is charged real money ([Test your integration](https://developer.android.com/google/play/billing/test)), so keep the two lists in sync (one Google Group for both) **[KO]**.

---

## 7. Open items for Ko / Lead

0. ⛔ **HARD GATE (code):** no production release until the real Play Billing gateway replaces `UnavailableBillingGateway` in the uploaded AAB (`-PplayBilling=true` with the real product ID) and a licence-tester purchase works, and the bundled-notices check passes (`scripts/check-bundled-notices.sh`), and the real `playRelease` billing build has passed the copyleft check (dex packages and `lib/` folder; §5 step 24, [NOTICES-REVIEW.md §3](NOTICES-REVIEW.md#3-does-any-copyleft-code-ship-checked-2026-10-29)) (§6, §5 before step 25).
1. ~~**Code:** target API 36 before any upload (§0).~~ ✅ Done in PR #47 (`071faa1`).
2. ~~**Code:** build the report flow; it blocks release (§3).~~ ✅ Done in PR #40 (`c81c9b4`); re-test it on the release candidate.
3. **[DECISION]** Final name and `applicationId` before the first upload (§5.6).
4. **[DECISION]** Personal or organization account. With personal, the address is shown for a paid app (§5.1).
5. **[DECISION]** Whether to ship the overlay (it's on `main` since PR #56, in both flavors). If yes, close or accept the §1 GAPs, file §1 and record the §1.6 video; if no, set `OVERLAY_ENABLED` false and remove the service in `play`.
6. **[DECISION]** Reviewer access past the trial (§3.2). Unlocking tester builds is decided (Lead's rule, §6): billing build + licence testers on Play, `forceUnlocked` only for sideloaded APKs.
7. **[KO]** Confirm commercial rights for the GenerateImage art (§3.3).
