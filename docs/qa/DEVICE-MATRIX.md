# Device matrix for the closed test (draft)

**Date:** 2026-10-30 (UTC-6). **Main:** `d24c5b0`. **Status:** draft for Lead and Ko. The open questions are at the end.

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

## The matrix: 6 phones

Six API levels need six phones, because a phone runs one Android version at a time. The rows also cover the
**≥1 Samsung**, **≥1 Pixel** and **low-RAM** requirements, so no extra phone is needed for those.

| Row | Android (API) | Example device class (e.g., not verified) | Why this version matters | Runs (after smoke S1–S9) |
|---|---|---|---|---|
| **D1** | 8.0 (API 26) | Any arm64 phone still on Android 8.0, e.g. a Pixel 2 or a Galaxy S8/S9 that was never updated | **minSdk.** The oldest version we ship to. The overlay uses `TYPE_APPLICATION_OVERLAY`, which was added in API 26 ([LayoutParams][lp]). Notification channels start here ([channels][ch]). There's no exact-alarm permission and no notification runtime permission. | Parts 1, 3, 5, 6, 8 and 9: steps 1–5, 8–12, 21–37, 46–54, 58–63, 70–99. Write **skipped – Android 8** for 6, 7, 38–45, 55–57 and 119–127. |
| **D2** | 10 (API 29) | **Samsung**, **low-RAM (3–4 GB)**: e.g. a Galaxy A-series phone on One UI 2.x | **Background activity starts are restricted from Android 10** ([BAL][bal]). The listed exceptions include an app that has a visible window or holds `SYSTEM_ALERT_WINDOW` ([BAL][bal]); taps on Maya (70–79) and the push-to-talk screen (90–93) open screens while another app is in front. The older One UI is covered here, along with low memory: the system kills cached processes when RAM runs low ([memory][mem]). | Parts 1, 3, 5, 6, 8 and 9: steps 1–5, 8–12, 21–37, 46–54, 58–63, 70–99. Low-RAM focus: 30–34 (reminders after swipe-away, force stop, restart, power off), 81, 82, 87 (15 min of normal use) and 88. Write **skipped – Android 10** for 6, 7, 38–45, 55–57 and 119–127. |
| **D3** | 13 (API 33) | Any phone still on Android 13, e.g. a Pixel 7 that hasn't updated, or a Galaxy on One UI 5 | **`POST_NOTIFICATIONS`:** from Android 13 a newly installed app's notifications are off until the user allows them ([notification permission][np]). **Exact alarms:** apps targeting Android 12+ need "Alarms & reminders" ([12 changes][a12]). | Smoke, plus Part 1 (1–12), Part 3 (21–37), **Part 4 (38–45)** and **Part 6 (52–58)** with the 13+ rows 6, 55, 56 and 57. Write **skipped – Android 13** for 119–127. |
| **D4** | 14 (API 34) | **Samsung**, e.g. a Galaxy S- or A-series phone on One UI 6.x | **FGS types:** apps targeting 14+ must declare a foreground-service type, ours is `specialUse` ([FGS types required][fgs14], [specialUse][fgst]). **Full-screen intents** are limited to calling and alarm apps ([14 changes][b14]). The app uses none, and step 76 checks that. **Exact alarms are denied by default** for most new installs ([exact alarms][ea14]), so step 7 asks and Part 4 matters. **Background activity starts:** an app targeting 14+ no longer grants its BAL rights by default when it sends a `PendingIntent` ([BAL][bal]). Where Android blocks the launch, the app falls back to a **Tap to open** notification (TEST_APK Part 8 intro; steps 72–79 and 91). **Samsung battery and overlay quirks:** see the note below. | **Full run, Parts 1–13 (steps 1–129).** 127 only applies on a tablet or unfolded foldable. Samsung focus: 22, 30–37 (37 overnight, please), 39 and 44 (inexact reminders while locked), 70–89 and 90–99. Optional: [overlay-test-plan](overlay-test-plan.md) O40 (battery use). |
| **D5** | 15 (API 35) | e.g. a Galaxy on One UI 7, or a Pixel held on Android 15 | **Background launches tightened again:** `PendingIntent` creators block BAL by default, and non-visible windows don't count ([15 changes][b15]). **Overlay plus FGS:** an app targeting 15+ that holds `SYSTEM_ALERT_WINDOW` may start a foreground service from the background only while its overlay window is **visible** ([15 changes][b15]). **Edge-to-edge** is enforced for apps targeting 15+ ([15 changes][b15]); the app sets no opt-out. Heads-up changes on 15: **[unverified]**, see question 3. | Smoke, plus Part 1 (1–12), Part 3 (21–37), Part 4 (38–45), Part 6 (52–58) and **Part 8 (70–89) in full**, with the 14–15 rows 72, 73, 76, 77, 78 and 79. **Part 9 (90–99)**, including the 91 fallback, and 88 (restart: she must not start by herself). Write **skipped – Android 15** for 119–127; see question 4 about 120–122. |
| **D6** | 16 (API 36) | **Pixel**, e.g. a Pixel 8, 9 or 10 on Android 16 | **targetSdk.** Apps targeting 16 can't opt out of edge-to-edge, and predictive back animations are on by default ([16 changes][b16]). | **Full run, Parts 1–13 (steps 1–129)**, including **Part 12 (119–127)**. 127 only on a tablet or unfolded foldable. |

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
  - **14+** (D4–D6): denied by default for most new installs ([exact alarms][ea14]), but pre-granted when a phone that
    already had it **upgrades** to 14. That's one reason these rows should be **fresh installs on the stated version**,
    not upgraded phones.
- **Doze.** All rows: under Doze, standard alarms are deferred to the next maintenance window ([Doze][dz]). Steps 37 and
  39 (an hour locked) and 44 are the ones that show this.

**Samsung note [unverified]:** Samsung's battery management may stop alarms or the overlay service. One UI may also
handle overlays and heads-up notifications differently from stock Android. developer.android.com doesn't document OEM
behaviour, so **this is what D2 and D4 are there to find out, not a known fact**. Run those rows with the phone's default
battery settings, not "Unrestricted". If a reminder is late or Maya disappears, write the **Settings › Battery** setting
for Companion in the note.

### Coverage check

| Requirement | Row(s) |
|---|---|
| API 26, 29, 33, 34, 35, 36 | D1, D2, D3, D4, D5, D6 |
| ≥1 Samsung (One UI) | D2 (One UI 2.x), D4 (One UI 6.x); D5 if a One UI 7 phone is used |
| ≥1 Pixel | D6; D3 or D5 if a Pixel is used |
| Low-RAM (~3–4 GB) | D2. D1 is usually low-RAM too, being old. Write the RAM in the results header. |
| Full run, Parts 1–13 | D4 (Samsung, 14) and D6 (Pixel, 16) |
| Smoke S1–S9 | Every row |

## Who runs what

| Row | Who | Effort |
|---|---|---|
| D6 Pixel 16 | **Ko**, if his own phone is a Pixel on 16 (question 1); otherwise a tester | Full run, about 3¾ h plus waits (TEST_APK "Before you start") |
| D4 Samsung 14 | A tester with that phone | Full run |
| D1, D2, D3, D5 | One tester each, from the closed-test list (tester code, not name, as in [CLOSED-TEST-PLAN](../CLOSED-TEST-PLAN.md)) | Smoke, plus that row's steps |

- **Every phone runs the smoke test S1–S9 first, on a fresh install.** If a smoke step fails, stop and send results (as
  TEST_APK says).
- **Part 13 (128–129) wipes the app's data.** It's always last, and only on D4 and D6.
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

- **Tablets and foldables.** Step 127 runs only if a row's phone happens to be one. No tablet row.
- **ChromeOS** (Android apps on Chromebooks). Not tested.
- **32-bit-only phones** (armeabi-v7a only, often Android Go). The app has no 32-bit build ([BUILD-ABIS](../BUILD-ABIS.md);
  KO-DECISIONS L8: "Not for now").
- **x86/x86_64 phones and emulators.** Unit tests and emulators aren't part of this real-device matrix.
- **API 27, 28, 30, 31, 32.** Anything that matters there is covered by a neighbouring row (for example, Alarms &
  reminders from 12 by D3–D6). No row runs them.
- **Other makers' skins** (Xiaomi, OnePlus, Oppo and so on). Welcome as extra results, but not required.

## Open questions

1. **Ko's phone:** which model and Android version? If it's a Pixel on 16, Ko takes D6. Otherwise, which row is it?
2. **D1 on Android 8.0:** an arm64 phone still on 8.0 is hard to find. Is **8.1 (API 27)** acceptable instead? minSdk
   stays 26 either way; 8.1 is the nearest real phone.
3. **Android 15 heads-up changes.** The brief lists them, but I couldn't find a heads-up or notification change on
   developer.android.com's Android 15 behaviour-change pages ([15 changes][b15], [15 all-apps][b15a]). I didn't state
   one. If Lead has a source, I'll add it to D5.
4. **Edge-to-edge on 15.** Android 15 already enforces edge-to-edge for apps targeting 15+, and the app sets no opt-out.
   Should D5 also run **120–122** (insets: top bar, message box, Permissions screen)? TEST_APK marks them 16+ only.
5. **Samsung battery behaviour** is unverified. Should D2 and D4 also do a second pass with Companion set to
   **Unrestricted**, so that a late reminder can be pinned on Samsung's battery setting?
6. **Fresh install versus upgrade.** Exact-alarm grants differ when a phone upgrades to 14 ([exact alarms][ea14]).
   Should one row also test an update over an older Companion build on an upgraded phone, or is that out of scope for
   the closed test?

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
[ea14]: https://developer.android.com/about/versions/14/changes/schedule-exact-alarms
[b15]: https://developer.android.com/about/versions/15/behavior-changes-15
[b15a]: https://developer.android.com/about/versions/15/behavior-changes-all
[b16]: https://developer.android.com/about/versions/16/behavior-changes-16
[abi]: https://developer.android.com/ndk/guides/abis
[b64]: https://developer.android.com/google/play/requirements/64-bit
[dz]: https://developer.android.com/training/monitoring-device-state/doze-standby
