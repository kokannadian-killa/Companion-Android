# Device matrix for the closed test (draft)

**Date:** 2026-10-30 (UTC-6). **Main:** `c72c202` (updated with Lead's answers, including the D4b order; step numbers follow TEST_APK after the repeating-reminder steps 38–48 were added). **Status:** draft for Lead and Ko. The open questions are at the end.

This is the **smallest set of real phones** that covers every Android version the app has to behave on. Each phone runs
the [TEST_APK.md](../TEST_APK.md) smoke test **S1–S9** first, then the extra steps listed for its row.

**App facts** (from `app/build.gradle.kts`, the manifests and [BUILD-ABIS.md](../BUILD-ABIS.md)):
- Versions: `minSdk 26`, `targetSdk 36`.
- ABI: **arm64-v8a only**.
- Permissions: `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE_SPECIAL_USE`
  (OverlayService, `foregroundServiceType="specialUse"`) and `RECORD_AUDIO`.
- No `USE_FULL_SCREEN_INTENT`: the overlay never posts a full-screen intent (`OverlayLauncher.kt`, asserted in
  `OverlayLauncherTest`).

**How the claims are sourced:** every Android-behaviour claim below links the developer.android.com page it was checked
against (fetched 2026-10-30). Device names are **examples only** ("e.g."), chosen as well-known phones for that Android
version. None of them has been tested yet. Anything that couldn't be checked against developer.android.com is marked
**[unverified]** and is something this matrix exists to find out.

## The matrix: 6 phones (plus optional D4b)

Six Android versions need six phones, because a phone runs one Android version at a time. The rows also cover the
**≥1 Samsung**, **≥1 Pixel** and **low-RAM** requirements, so no extra phone is needed for those.

| Row | Android (API) | Example device class (e.g., not verified) | Why this version matters | Runs (after smoke S1–S9) |
|---|---|---|---|---|
| **D1** | 8.1 (API 27) | Any **arm64** phone on Android 8.1, e.g. a Pixel 2 held on 8.1 | **Nearest real phone to minSdk 26** (Lead's choice; a 64-bit phone still on 8.0 is hard to find). `TYPE_APPLICATION_OVERLAY` and notification channels were both added in API 26, so they're present here ([LayoutParams][lp], [channels][ch]). There's no exact-alarm permission and no notification runtime permission. API 26 itself: see [API 26 coverage](#api-26-coverage). | Parts 1, 3, 5, 6, 8 and 9: steps 1–5, 8–12, 21–48, 57–65, 69–74, 81–110. Write **skipped – Android 8.1** for 6, 7, 49–56, 66–68 and 130–138. |
| **D2** | 10 (API 29) | **Samsung**, **low-RAM (3–4 GB)**: e.g. a Galaxy A-series phone on One UI 2.x | **Background activity starts are restricted from Android 10** ([BAL][bal]). The listed exceptions include an app that has a visible window or holds `SYSTEM_ALERT_WINDOW` ([BAL][bal]); taps on Maya (81–90) and the push-to-talk screen (101–104) open screens while another app is in front. The older One UI is covered here, along with low memory: the system kills cached processes when RAM runs low ([memory][mem]). | Parts 1, 3, 5, 6, 8 and 9: steps 1–5, 8–12, 21–48, 57–65, 69–74, 81–110. Low-RAM focus: 30–34 (reminders after swipe-away, force stop, restart, power off), 92, 93, 98 (15 min of normal use) and 99. Write **skipped – Android 10** for 6, 7, 49–56, 66–68 and 130–138. |
| **D3** | 13 (API 33) | Any phone still on Android 13, e.g. a Pixel 7 that hasn't updated, or a Galaxy on One UI 5 | **`POST_NOTIFICATIONS`:** from Android 13 a newly installed app's notifications are off until the user allows them ([notification permission][np]). **Exact alarms:** apps targeting Android 12+ need "Alarms & reminders" ([12 changes][a12]). | Smoke, plus Part 1 (1–12), Part 3 (21–48), **Part 4 (49–56)** and **Part 6 (63–69)** with the 13+ rows 6, 66, 67 and 68. Write **skipped – Android 13** for 130–138. |
| **D4** | 14 (API 34) | **Samsung**, e.g. a Galaxy S- or A-series phone on One UI 6.x | **FGS types:** apps targeting 14+ must declare a foreground-service type, ours is `specialUse` ([FGS types required][fgs14], [specialUse][fgst]). **Full-screen intents** are limited to calling and alarm apps ([14 changes][b14]). The app uses none, and step 87 checks that. **Exact alarms are denied by default** for most new installs ([exact alarms][ea14]), so step 7 asks and Part 4 matters. **Background activity launches:** Android 14 adds the `PendingIntent` sender opt-in. This is why the app has the **Tap to open** fallback; see [the 14/15 fallback](#why-the-1415-tap-to-open-fallback-exists). **Samsung battery:** see the note below. | **Full run, Parts 1–13 (steps 1–140).** 138 only applies on a tablet or unfolded foldable. Samsung focus: 22, 30–37 (37 overnight, please), 40–42 (Snooze and Done), 50 and 55 (inexact reminders while locked), 81–100 and 101–110. Optional: [overlay-test-plan](overlay-test-plan.md) O40 (battery use). **Then the [Unrestricted pass](#second-pass-battery-set-to-unrestricted-d2-and-d4), before Part 13.** |
| **D5** | 15 (API 35) | e.g. a Galaxy on One UI 7, or a Pixel held on Android 15 | **Background activity launches** tightened again, and non-visible windows don't count; see [the 14/15 fallback](#why-the-1415-tap-to-open-fallback-exists). **Overlay plus FGS:** the app "now needs to have the `SYSTEM_ALERT_WINDOW` permission and also have a visible overlay window" to start a foreground service from the background ([15: fgs-sysalert][b15sa]). **Edge-to-edge:** "Apps are edge-to-edge by default on devices running Android 15 if the app is targeting Android 15 (API level 35)." ([15: edge-to-edge][b15e]). We target 36 and set no opt-out, so the inset checks apply here too. | Smoke, plus Part 1 (1–12), Part 3 (21–48), Part 4 (49–56), Part 6 (63–69) and **Part 8 (81–100) in full**, with the 14–15 rows 83, 84, 87, 88, 89 and 90. **Part 9 (101–110)**, including the 102 fallback, and 99 (restart: she must not start by herself). **Also 131–133** (insets: chat screen, keyboard, Permissions screen), recorded as e.g. `131 PASS (Android 15)` even though TEST_APK marks them 16+. Write **skipped – Android 15** for 130 and 134–138. |
| **D6** | 16 (API 36) | **Pixel**, e.g. a Pixel 8, 9 or 10 on Android 16 | **targetSdk.** Apps targeting 16 can't opt out of edge-to-edge, and predictive back animations are on by default ([16 changes][b16]). | **Full run, Parts 1–13 (steps 1–140)**, including **Part 12 (130–138)**. 138 only on a tablet or unfolded foldable. |
| *D4b (optional)* | 13 → 14 (API 34), **upgraded** | Any phone that received the Android 14 update while Companion was installed with **Alarms & reminders** allowed. **Lead's order:** D3's phone finishes its full Android 13 pass first, then becomes D4b (see [D4b steps](#d4b-upgraded-to-android-14-optional)). Another phone due for the update also works. | **Exact-alarm pre-grant on upgrade.** On 14, `SCHEDULE_EXACT_ALARM` "is no longer being pre-granted to most newly installed apps targeting Android 13 and higher (will be set to denied by default)", but "If an existing app already has this permission, it'll be pre-granted when the device upgrades to Android 14." ([exact alarms][ea14]). D4 covers the new-install case; D4b covers the upgrade case. | See [D4b steps](#d4b-upgraded-to-android-14-optional). |

**On every row:**
- **arm64 only.** The app ships only `arm64-v8a` native code. At install, the package manager looks for native libraries
  for the phone's primary ABI, then any secondary ABI ([ABIs][abi]). So a 32-bit-only phone has nothing it can use. Don't
  put a 32-bit-only phone in the matrix (see [Not covered](#not-covered)). Google also recommends testing in a strict
  64-bit-only environment, for example a Pixel with a 64-bit-only system image ([64-bit][b64]).
- **Exact alarms, by version.**
  - **8–11** (D1, D2): the permission doesn't exist, so step 7 and Part 4 are skipped.
  - **12–13** (D3): apps targeting 12+ need **Alarms & reminders** ([12 changes][a12]). Per the alarms guide the
    permission is "not pre-granted to fresh installs of apps targeting Android 13 (API level 33) and higher"
    ([alarms][al]), and the checklist notes that step 7 is "usually asked on 14+". **D3 records** whether the switch was
    already on after install.
  - **14+** (D4–D6): denied by default for most new installs ([exact alarms][ea14]). D4–D6 are **fresh installs on the
    stated version**. The upgrade case is the optional D4b.
- **Doze.** All rows: under Doze, standard alarms are deferred to the next maintenance window ([Doze][dz]). Steps 37 and
  50 (an hour locked) and 55 are the ones that show this.

**Samsung note [unverified]:** Samsung's battery management may stop alarms or the overlay service.
developer.android.com doesn't document OEM behaviour, so **this is what D2 and D4 are there to find out, not a known
fact**. Their first pass uses the phone's **default** battery setting for Companion. A second pass uses **Unrestricted**
(below), so that a late reminder or a vanished Maya can be tied to the battery setting.

### API 26 coverage

API 26 (minSdk) has **no real phone** in the matrix. Its unit-test coverage is **partial**:
- **What exists:** one Robolectric test pins SDK 26.
  `actions/src/test/kotlin/com/kokannadian/companion/actions/ToolDenialsRobolectricTest.kt` has
  `@Config(sdk = [26, 33, 34, 35])`, so its 13 tool-denial cases run on API 26: permissions, notifications off, the
  Reminders channel blocked, exact alarms off, missing apps, and platform exceptions.
- **Last local results:** in the 2026-10-30 00:40 (UTC-6) verify results, both variants show **11 passed and 2 skipped**
  on `[26]`. The two `permissionRevoked…` cases are skipped by `assumeTrue`, because they need the 13+ notification
  permission.
- **What doesn't exist:** no other test in the repo runs on SDK 26. `rg '@Config\(sdk'` finds only SDK 30, 33, 34 and 35
  elsewhere.
- **So:** the overlay, chat, onboarding, voice and every other app-module test are **not** covered on API 26. Only the
  actions-module denial matrix is.

### Why the 14/15 Tap-to-open fallback exists

The **Tap to open** notification (TEST_APK Part 8; steps 83–90 and 102) exists because of Android's **background
activity launch (BAL)** restrictions. `OverlayLauncher.kt` says it "Opens the app's own screens (the chat, push-to-talk)
from [OverlayService] under the Android 14 and 15 background-activity-launch (BAL) rules". Quoted word for word from
developer.android.com, checked on 2026-10-30:

- **Background starts page** ([background-starts][bal]). The URL now serves a page titled **"Activity security"**, with a
  "Background activity launch restrictions" section. It used to be called "Restrictions on starting activities from the
  background".
  - "Since Android 10 (API level 29), the platform has placed restrictions on when apps can start activities from the
    background." ([#background-activity][bal-r])
  - Exceptions include: "The app has the SYSTEM_ALERT_WINDOW permission granted by the user." ([#exceptions][bal-x])
  - "When your app targets Android 14 (API level 34) or higher, it no longer grants its BAL privileges by default when
    sending a PendingIntent." ([#senders-must][bal-s])
  - "When your app targets Android 15 (API level 35) or higher, an app that creates a PendingIntent no longer grants its
    background launch privileges by default." ([#creators-must][bal-c])
- **Android 14 behaviour changes**, "Additional restrictions on starting activities from the background"
  ([14: background-activity-restrictions][b14bal]):
  - "For apps targeting Android 14 (API level 34) or higher, the system further restricts when apps are allowed to start
    activities from the background"
  - "When an app sends a `PendingIntent` using `PendingIntent#send()` or similar methods, the app must opt in if it wants
    to grant its own background activity launch privileges to start the pending intent."
- **Android 15 behaviour changes**, "Secured background activity launches" ([15: secured-bal][b15bal]):
  - "Background activity launches have been restricted since Android 10 (API level 29)."
  - "Change `PendingIntent` creators to block background activity launches by default."
  - "Block non-visible windows from being considered for background activity launches."

This doc makes **no claim about heads-up notifications**.

### Second pass: battery set to Unrestricted (D2 and D4)

After the first pass, which uses the default battery setting:
1. Set Companion's battery setting to **Unrestricted**, under **Settings › Apps › Companion › Battery**. If the label is
   different, use the least restrictive option and **write its exact name** in the results header.
2. Run only the reminder, alarm and overlay parts:

| Row | Part 3: reminders | Part 4: inexact reminders | Part 5: alarm and timer | Part 8: overlay |
|---|---|---|---|---|
| **D2** (Android 10) | steps 21–37 | skipped – Android 10 (12+) | steps 57–58 | steps 81–100 |
| **D4** (Android 14) | steps 21–37 | steps 49–56 | steps 57–58 | steps 81–100 |

- Step 37 (overnight) is optional, as in TEST_APK. Steps 38–48 (repeating reminders) don't need repeating in this pass.
- Step 100 turns the overlay off; turn it back on afterwards.
- On D4, do this pass **before Part 13** (139–140 wipe the app's data).
- Record each result with a `(U)` suffix, e.g. `22 PASS (U)`. Where the default pass failed and the Unrestricted pass
  passed, say so in the note.

### D4b: upgraded to Android 14 (optional)

**Order (Lead, 2026-10-30):** D3's phone runs its **full Android 13 pass first** (the D3 row, recorded as `Matrix row: D3`).
Only then does it become D4b: upgrade it to Android 14 over the air, then run the "After the upgrade" steps below. Once
upgraded it can't go back to 13, so don't start the upgrade until the D3 results are sent.

**On D3's phone:** don't reinstall. Part 4 must have ended at step 56 with **Alarms & reminders** back on. Do step 2
below, then skip to the upgrade.

**Before the upgrade, on Android 13 (any other phone):**
1. Install the same APK. Run smoke S1–S2, allowing **Alarms & reminders**.
2. Confirm Companion is allowed in **Settings › Apps › Special app access › Alarms & reminders**, then run S4.

**Upgrade the phone to Android 14 over the air.** Don't reinstall Companion, and don't restore a backup to another phone:
"If the user transfers app data to a device running Android 14 through a backup-and-restore operation, the permission
will still be denied." ([exact alarms][ea14])

**After the upgrade:**
1. Write down whether **Alarms & reminders** is still allowed for Companion. The expected result, from the pre-grant quote
   above, is **allowed**.
2. Run smoke S3–S9.
3. Run steps 21–23 (2-minute reminder: no Alarms & reminders prompt, on time, tap opens the app) and 30–34 (swipe-away,
   force stop, restart, power off).
4. Run Part 4, steps 49–56 (switch off, then back on).

Record the results with `Matrix row: D4b`.

### Coverage check

| Requirement | Row(s) |
|---|---|
| API 27 (for minSdk 26), 29, 33, 34, 35, 36 | D1, D2, D3, D4, D5, D6. API 26 itself: unit tests only, partial ([API 26 coverage](#api-26-coverage)) |
| Exact-alarm pre-grant on upgrade to 14 | D4b (optional) |
| Battery set to Unrestricted | D2 and D4, second pass |
| ≥1 Samsung (One UI) | D2 (One UI 2.x), D4 (One UI 6.x); D5 if a One UI 7 phone is used |
| ≥1 Pixel | D6; D3 or D5 if a Pixel is used |
| Low-RAM (~3–4 GB) | D2. D1 is usually low-RAM too, being old. Write the RAM in the results header. |
| Full run, Parts 1–13 | D4 (Samsung, 14) and D6 (Pixel, 16) |
| Smoke S1–S9 | Every row |

## Who runs what

| Row | Who | Effort |
|---|---|---|
| D6 Pixel 16 | **TODO(Ko):** Ko if his phone is on Android 16 — pending his answer. Otherwise, a tester. | Full run, about 4¼ h plus waits (TEST_APK "Before you start") |
| D4 Samsung 14 | A tester with that phone | Full run, plus the Unrestricted pass |
| D2 Samsung 10 | One tester | Smoke, plus that row's steps, plus the Unrestricted pass |
| D4b (optional) | D3's tester, on the same phone, **after** the full D3 pass on Android 13 (Lead's order). Otherwise, whoever has a phone due for the 13 → 14 update | [D4b steps](#d4b-upgraded-to-android-14-optional) |
| D1, D3, D5 | One tester each, from the closed-test list (tester code, not name, as in [CLOSED-TEST-PLAN](../CLOSED-TEST-PLAN.md)) | Smoke, plus that row's steps |

- **Every phone runs the smoke test S1–S9 first, on a fresh install.** If a smoke step fails, stop and send results (as
  TEST_APK says).
- **Part 13 (139–140) wipes the app's data.** It's always last, and only on D4 and D6.
- Use the same APK on every row: the file name **and SHA-256** from the release notes ([APK-DRY-RUN](APK-DRY-RUN.md)).
- QA collects the results and passes each FAIL to its owning team.

## How to record results

1. Use the TEST_APK **How to send results back** format, with two extra header lines:
   ```
   Matrix row: D_   Phone: ______  Android version: ______  One UI version (Samsung): ______  RAM: __ GB
   APK file name: ______  SHA-256 (first 8): ________  Date: ______  Tester code: ____
   Smoke: S1 PASS, S2 PASS, ...
   1 PASS
   ...
   ```
2. Write **skipped – Android _N_** for every step the row says to skip. Steps not listed for the row may be left out.
3. For every FAIL and [KNOWN] row, add a screenshot or a one-line note. On D2 and D4, add the Companion battery setting
   for any late reminder or vanished overlay.
4. QA keeps one line per row in this table and links the full result:

| Row | Tester | Phone / Android / RAM | APK (SHA-256, first 8) | Smoke | Steps run | FAILs (step: note) | Date |
|---|---|---|---|---|---|---|---|
| D1 | | | | | | | |
| D2 | | | | | | | |
| D3 | | | | | | | |
| D4 | | | | | | | |
| D5 | | | | | | | |
| D6 | | | | | | | |

## Not covered

- **Tablets and foldables.** Step 138 runs only if a row's phone happens to be one. No tablet row.
- **ChromeOS** (Android apps on Chromebooks). Not tested.
- **32-bit-only phones** (armeabi-v7a only, often Android Go). The app has no 32-bit build ([BUILD-ABIS](../BUILD-ABIS.md);
  KO-DECISIONS L8: "Not for now").
- **x86/x86_64 phones and emulators.** Unit tests and emulators aren't part of this real-device matrix.
- **API 26 on a real phone.** It's covered only partly, by unit tests ([API 26 coverage](#api-26-coverage)).
- **API 28, 30, 31, 32.** Anything that matters there is covered by a neighbouring row (for example, Alarms & reminders
  from 12 by D3–D6). No row runs them.
- **Other makers' skins** (Xiaomi, OnePlus, Oppo and so on). Welcome as extra results, but not required.

## Open questions

Answered by Lead on 2026-10-30 and applied above: D1 on 8.1, no heads-up claim, D5 runs 131–133, the Unrestricted
second pass, the optional D4b, and the D4b phone (question 3).

1. **TODO(Ko): Ko's phone.** Which model and Android version? If it's on Android 16, Ko takes D6. Pending his answer.
2. **API 26 unit coverage is partial.** Only `ToolDenialsRobolectricTest` (actions) runs on SDK 26. Should an
   app-module test (overlay start, onboarding permissions) also add `26` to its `@Config(sdk = …)`? That's for the owning
   team; QA can't change tests in a docs-only PR.
3. ~~**D4b phone.** Is it OK to use D3's phone for D4b once D3 is done? It would then leave Android 13 for good.~~
   **Answered (Lead, 2026-10-30): yes.** D3's phone runs its full Android 13 pass first, then becomes D4b (over-the-air
   upgrade to 14, then the D4b steps). Applied in the matrix, [the D4b steps](#d4b-upgraded-to-android-14-optional) and
   [Who runs what](#who-runs-what).

[lp]: https://developer.android.com/reference/android/view/WindowManager.LayoutParams#TYPE_APPLICATION_OVERLAY
[ch]: https://developer.android.com/develop/ui/views/notifications/channels
[bal]: https://developer.android.com/guide/components/activities/background-starts
[mem]: https://developer.android.com/topic/performance/memory-overview
[np]: https://developer.android.com/develop/ui/views/notifications/notification-permission
[a12]: https://developer.android.com/about/versions/12/behavior-changes-12#exact-alarm-permission
[al]: https://developer.android.com/develop/background-work/services/alarms
[fgs14]: https://developer.android.com/about/versions/14/changes/fgs-types-required
[fgst]: https://developer.android.com/develop/background-work/services/fgs/service-types#special-use
[b14]: https://developer.android.com/about/versions/14/behavior-changes-14#secure-fsi
[b14bal]: https://developer.android.com/about/versions/14/behavior-changes-14#background-activity-restrictions
[bal-r]: https://developer.android.com/guide/components/activities/background-starts#background-activity
[bal-x]: https://developer.android.com/guide/components/activities/background-starts#exceptions
[bal-s]: https://developer.android.com/guide/components/activities/background-starts#senders-must
[bal-c]: https://developer.android.com/guide/components/activities/background-starts#creators-must
[b15bal]: https://developer.android.com/about/versions/15/behavior-changes-15#secured-bal
[b15e]: https://developer.android.com/about/versions/15/behavior-changes-15#edge-to-edge
[b15sa]: https://developer.android.com/about/versions/15/behavior-changes-15#fgs-sysalert
[ea14]: https://developer.android.com/about/versions/14/changes/schedule-exact-alarms
[b16]: https://developer.android.com/about/versions/16/behavior-changes-16
[abi]: https://developer.android.com/ndk/guides/abis
[b64]: https://developer.android.com/google/play/requirements/64-bit
[dz]: https://developer.android.com/training/monitoring-device-state/doze-standby
