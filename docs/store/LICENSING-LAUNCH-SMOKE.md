# Licensing launch smoke test (release mode) and Play pre-launch report

An ordered checklist a tester runs on a real phone before a Play upload. It checks the trial and the unlock in a licensing-enforced build, and it checks the Play pre-launch report after the upload. It complements the licence-tester purchase test in [LAUNCH-READINESS](LAUNCH-READINESS.md) steps 6–9; it doesn't replace it.

Code cites are at `main` @ `dd9a02ee` (2026-11-19). **Nothing on this page has been run on a phone or an emulator yet.** No emulator was run: the box user isn't in the group that owns `/dev/kvm`. Every phone step is *to be run by a tester*. Section 1 records the one box build that was done.

**Pass rule for the whole page:** the app never crashes, and a trial is **never unlocked by mistake**. The only ways to reach "Unlocked" are a store-confirmed purchase, or a cached unlock still inside the offline grace window ([OfflineGrace.kt](../../licensing/src/main/kotlin/com/kokannadian/companion/licensing/OfflineGrace.kt):26, 14 days, PENDING Ko).

## 0. What the flags do (read first)

| Build | `LICENSING_ENFORCED` | Billing | Use here |
|---|---|---|---|
| `assemblePlayRelease` / `bundlePlayRelease` (default) | `true` (`!forceUnlocked`, [app/build.gradle.kts](../../app/build.gradle.kts):213) | `UnavailableBillingGateway`: Unlock and Restore show "The store isn't available right now…" | Release smoke, sideloaded |
| same + `-PplayBilling=true -PunlockProductId=<id>` | `true` | `PlayBillingGateway` (`:licensing-play`), [app/build.gradle.kts](../../app/build.gradle.kts):62-80, :235-236, :250 | The Play upload (AAB) and the purchase test |
| `assemblePlayDebug -PenforceLicensing=true` | `true` ([app/build.gradle.kts](../../app/build.gradle.kts):56, :58, :209) | `FakeBillingGateway` (debug source set) | **Debuggable** build for steps 3 and 4 (`run-as` works) |
| any debug build without the flag | `false` (K13: always unlocked) | `FakeBillingGateway` | **Not** a licensing test |
| `assembleRelease -PforceUnlocked=true` | `false` | none | **Never** use here. Bundles refuse it ([app/build.gradle.kts](../../app/build.gradle.kts):93-110) |

- `-PenforceLicensing=true` only affects **debug** builds. Release builds are always enforced unless `-PforceUnlocked=true` ([app/build.gradle.kts](../../app/build.gradle.kts):52-58, :207-215).
- `-PplayBilling=true` with the placeholder product ID `TODO_KO_full_unlock` still assembles an APK, but any `bundle*Release` task refuses it ([app/build.gradle.kts](../../app/build.gradle.kts):67, :75-80). The real ID is Ko's (C11; [LAUNCH-READINESS](LAUNCH-READINESS.md) step 4).
- Default ABI is arm64-v8a only. An x86_64 emulator needs `-PallAbis=true` ([app/build.gradle.kts](../../app/build.gradle.kts):116-117).
- In the debuggable enforced build, `FakeBillingGateway` **succeeds** when Unlock is tapped (`nextPurchase = SUCCEED`, [FakeBillingGateway.kt](../../licensing/src/debug/kotlin/com/kokannadian/companion/licensing/billing/FakeBillingGateway.kt):9). So don't tap **Unlock** in steps 2–4 of that build; a fake unlock after a tap is expected and isn't a failure.
- The application ID is still the placeholder `com.kokannadian.companion` ([app/build.gradle.kts](../../app/build.gradle.kts):15). Replace it in the commands below once Ko decides (decision #4).

## 1. Build

Prerequisites:
- [ ] `source /workspace/companion/env.sh` (or your own Android SDK + JDK 17).
- [ ] On the shared box: `companion_disk_ok` passes, `MemAvailable` is at least 4 GB, and the build uses your own build dir.
- [ ] **Signing.** A release APK or AAB is signed only when all four `KOKOMPANION_KEYSTORE_PATH`, `KOKOMPANION_KEYSTORE_PASSWORD`, `KOKOMPANION_KEY_ALIAS` and `KOKOMPANION_KEY_PASSWORD` are set and the keystore file exists. Otherwise Gradle builds an **unsigned** release ([app/build.gradle.kts](../../app/build.gradle.kts):136-163, :216-220; [RELEASE-SIGNING](../RELEASE-SIGNING.md):44-70). An unsigned APK can't be installed on a phone. The upload key is Ko's (created off the repo and off this box; [RELEASE-SIGNING](../RELEASE-SIGNING.md):90-101, [LAUNCH-READINESS](LAUNCH-READINESS.md) step 2). **None exists yet.** Never commit a keystore or password.

Commands (from a worktree root):

```bash
# a) Release, enforced, no Play Billing (sideload smoke; Unlock/Restore say "store isn't available")
COMPANION_BUILD_DIR=/workspace/companion/build-<you> ./gradlew --no-daemon --max-workers=2 :app:assemblePlayRelease

# b) Release, enforced, Play Billing (the APK that matches the Play upload; product ID placeholder is fine for an APK)
COMPANION_BUILD_DIR=/workspace/companion/build-<you> ./gradlew --no-daemon --max-workers=2 :app:assemblePlayRelease -PplayBilling=true

# c) Play upload AAB (needs Ko's product ID and signing; LAUNCH-READINESS step 6)
COMPANION_BUILD_DIR=/workspace/companion/build-<you> ./gradlew --no-daemon --max-workers=2 :app:bundlePlayRelease -PplayBilling=true -PunlockProductId=<ID>

# d) Debuggable build with the trial enforced (steps 3 and 4; signed with the debug key, installable)
COMPANION_BUILD_DIR=/workspace/companion/build-<you> ./gradlew --no-daemon --max-workers=2 :app:assemblePlayDebug -PenforceLicensing=true
```

- [ ] Check that the signed release APK isn't using the debug certificate: `apksigner verify --print-certs <apk>` ([RELEASE-SIGNING](../RELEASE-SIGNING.md):72-88).

**Box build record:** command b was run once on the shared box on 2026-11-19, from 23:22 to 23:29 UTC-6 (`dd9a02ee`, own build dir, `--no-daemon --max-workers=2`, under the verify lock once `MemAvailable` reached 4.7 GB). Gradle accepted the flags. It printed "Release signing is not configured … Assembling an UNSIGNED release", compiled every module and the native libraries in Release, then **failed** at `:app:writePlayReleaseSigningConfigVersions` with "Gradle build daemon disappeared unexpectedly". Other builds were running on the box at the same time, so a memory kill is the likely cause **[UNVERIFIED]**. No APK was produced, and nothing was installed or run. Commands a, c and d were not run.

## 2. Fresh install and first launch (release APK a or b, or Play internal testing) — to be run by a tester

1. [ ] Uninstall any earlier build: `adb uninstall com.kokannadian.companion`. Backup is off, so nothing comes back from a restore (`android:allowBackup="false"`, [AndroidManifest.xml](../../app/src/main/AndroidManifest.xml):17).
2. [ ] Install and launch: `adb install -r <apk>`, then open the app from the launcher.
3. [ ] **Expect no crash.** The age screen and the AI notice come first, then onboarding.
4. [ ] Open **Settings** and find the **Unlock** row. Expect the subtitle **"Free trial: 3 days, 50 messages left"** ([SettingsScreen.kt](../../app/src/main/kotlin/com/kokannadian/companion/app/settings/SettingsScreen.kt):223; [TrialConfig.kt](../../licensing/src/main/kotlin/com/kokannadian/companion/licensing/TrialConfig.kt):15, :18; days are rounded up, [Entitlement.kt](../../licensing/src/main/kotlin/com/kokannadian/companion/licensing/Entitlement.kt):13-18). It must **not** say "Unlocked. Thank you!" (:222).
5. [ ] The trial clock starts at the first resume ([MainActivity.kt](../../app/src/main/kotlin/com/kokannadian/companion/app/MainActivity.kt):62; [Licensing.kt](../../app/src/main/kotlin/com/kokannadian/companion/app/licensing/Licensing.kt):85-92). If chat works on this phone, send 2 messages. Expect "48 messages left".
6. [ ] Force-stop and relaunch (`adb shell am force-stop com.kokannadian.companion`). Expect the same counts (they're stored), with no crash and no unlock.

## 3. Corrupt `licensing.preferences_pb` — to be run by a tester

The trial file is `files/datastore/licensing.preferences_pb` in the app's private storage (DataStore name `licensing`, [TrialDataStore.kt](../../licensing/src/main/kotlin/com/kokannadian/companion/licensing/android/TrialDataStore.kt):13-19; the `datastore/` folder under `filesDir` is DataStore's documented location, [preferencesDataStore](https://developer.android.com/reference/kotlin/androidx/datastore/preferences/package-summary), read 2026-11-19).

**A release build can't be used for this on a normal phone.** It isn't debuggable, so `adb shell run-as` is refused and its private files can't be reached without root. Use **build d** (`assemblePlayDebug -PenforceLicensing=true`). It runs the same `TrialDataStore` and `TrialEntitlementRepository` code with the trial enforced, and it is debuggable. Only the billing gateway differs (fake), so don't tap Unlock. An x86_64 emulator image built with `-PallAbis=true` also works with `run-as`.

1. [ ] Install build d on a clean phone (`adb uninstall …` first), launch it, finish the age screen, and send 2 messages if chat works. Settings shows "Free trial: 3 days, 48 messages left".
2. [ ] Stop the app, so DataStore isn't holding the file in memory: `adb shell am force-stop com.kokannadian.companion`.
3. [ ] Check the file exists: `adb shell run-as com.kokannadian.companion ls -l files/datastore/`.
4. [ ] Overwrite it with bytes that aren't a valid protobuf: `adb shell run-as com.kokannadian.companion sh -c 'echo garbage-not-a-protobuf > files/datastore/licensing.preferences_pb'`. The first byte `g` (0x67) has wire type 7, which protobuf rejects.
5. [ ] Launch the app. **Expect no crash.** The file is replaced by an empty one ([TrialEntitlementRepository.kt](../../licensing/src/main/kotlin/com/kokannadian/companion/licensing/TrialEntitlementRepository.kt):86-90), so Settings shows a **fresh trial, "3 days, 50 messages left"**, and **never "Unlocked"**. A purchase, if there was one, comes back from the store on the next restore.
6. [ ] Relaunch twice more. Expect no crash, and the counts keep going from the fresh trial.

On a release build, this case is covered only by the unit tests in section 7.

## 4. Disk full — to be run by a tester

Use a release APK (a or b) for the no-crash check, or build d to also read the file. App storage and shared storage usually sit on the same `/data` partition, so filling shared storage fills app storage too. That's typical for phones with emulated storage, but **[UNVERIFIED] per device**.

1. [ ] Install, launch, and note the Settings counts.
2. [ ] Check free space: `adb shell df -h /data`.
3. [ ] Fill it with a file to delete later: `adb shell dd if=/dev/zero of=/sdcard/Download/fill.bin bs=1048576 count=<free MB minus about 50>`. Repeat with smaller counts until `dd` reports "No space left on device". Android may keep a reserve for the system, so app writes might still succeed; record what `df` shows.
   - Emulator alternative: an AVD started with a small data partition (`emulator -avd <name> -partition-size <MB>`) **[UNVERIFIED]**, not tried on this box.
4. [ ] Launch the app, open Settings, send a message if chat works, then force-stop and relaunch. **Expect no crash from licensing** and **no unlock**. A failed trial write is skipped and the stored state stays as it was ([TrialEntitlementRepository.kt](../../licensing/src/main/kotlin/com/kokannadian/companion/licensing/TrialEntitlementRepository.kt):73-83). The app logs nothing, so there's no message to look for. Other features (model or voice downloads, notes) may fail on a full disk; record those separately, since they aren't licensing failures.
5. [ ] Free the space (`adb shell rm /sdcard/Download/fill.bin`), relaunch, and check that the counts carry on and the state is still not Unlocked.

## 5. Billing unavailable or offline, Restore, and the purchase test — to be run by a tester

1. [ ] **Build a, online:** open Settings › Unlock. Unlock and **Restore purchase** both show "The store isn't available right now. Please try again later." ([licensing strings](../../licensing/src/main/res/values/strings.xml):24; [UnavailableBillingGateway.kt](../../licensing/src/main/kotlin/com/kokannadian/companion/licensing/billing/UnavailableBillingGateway.kt):15-21). The trial counts don't change and nothing unlocks.
2. [ ] **Build b or the Play internal-test install, airplane mode on:** launch, open Settings › Unlock, then tap Restore. Expect no crash, the cached trial unchanged, and "store isn't available" or a similar store error. Failures keep the cached entitlement ([Licensing.kt](../../app/src/main/kotlin/com/kokannadian/companion/app/licensing/Licensing.kt):91; [UnlockCoordinator.kt](../../licensing/src/main/kotlin/com/kokannadian/companion/licensing/billing/UnlockCoordinator.kt):53-61).
3. [ ] **Build b sideloaded (not installed from Play), online:** how Play Billing answers an app it didn't install is **[UNVERIFIED]**. Record what Unlock and Restore show. Pass means no crash and no unlock.
4. [ ] **Restore with nothing bought** (Play install, licence-tester account): expect "No previous purchase was found for this account." (strings.xml:26), still on the trial.
5. [ ] **Purchase, restore and refund** with a licence tester on the Play internal-test build. This is the hard gate G2, done in the same session as the billing traffic capture. Follow [LAUNCH-READINESS](LAUNCH-READINESS.md) steps 6–9 and [PLAY_SUBMISSION §6](../PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags). After the refund, expect the lock to come back on the next online resume ([PlayLicenceCheckTest.kt](../../licensing/src/test/kotlin/com/kokannadian/companion/licensing/billing/PlayLicenceCheckTest.kt):174).
6. [ ] **Offline after a real purchase:** stays unlocked inside the 14-day grace window, then the trial rules apply again ("Trial ended" plus Restore). That's by design ([OfflineGrace.kt](../../licensing/src/main/kotlin/com/kokannadian/companion/licensing/OfflineGrace.kt):12, :26). The full 14 days isn't practical on a phone; the unit tests cover it.

## 6. What to capture

The app writes **no logs of its own** (STORE §6.3 R14, [STORE](../STORE.md):405; enforced by `AppComplianceTest` "R14 no logging calls in app or voice sources"). Don't expect licensing messages in logcat; any crash shows up only as a system entry.

- [ ] Before each step: `adb logcat -c`.
- [ ] After any crash or close: `adb logcat -d -b crash > crash-<step>.txt`. That's the Java crash buffer, with the stack trace.
- [ ] Also `adb logcat -d -b main,system > system-<step>.txt` for ActivityManager or low-memory-killer lines ("Process … has died"), which a native crash or memory kill leaves.
- [ ] For a native crash (no Java stack in the crash buffer): `adb bugreport bugreport-<step>.zip`, which includes tombstones.
- [ ] Record: phone model, Android version, the build (a, b, c or d, plus the commit SHA from Settings › About), the step, and the Settings Unlock subtitle before and after.

## 7. Pass criteria and the unit tests that already cover them

A step passes only if: **no crash, no ANR, and never "Unlocked" without a store-confirmed purchase** (or a cached unlock inside the offline grace window).

| Case | Phone step | Unit tests (`main` @ `dd9a02ee`) |
|---|---|---|
| Fresh trial counts, state survives a restart | 2 | [TrialEntitlementRepositoryTest.kt](../../licensing/src/test/kotlin/com/kokannadian/companion/licensing/TrialEntitlementRepositoryTest.kt):33 |
| Corrupt file → fresh trial, no crash, no unlock | 3 | [TrialStoreHardeningTest.kt](../../licensing/src/test/kotlin/com/kokannadian/companion/licensing/TrialStoreHardeningTest.kt):50 |
| Store write errors (disk full, unreadable) are caught and never unlock | 4 | [TrialStoreHardeningTest.kt](../../licensing/src/test/kotlin/com/kokannadian/companion/licensing/TrialStoreHardeningTest.kt):62. Simulated with an unreadable file, not a full disk. |
| Old or mistyped stored values read safely, no unlock | 2, 3 | [TrialStoreHardeningTest.kt](../../licensing/src/test/kotlin/com/kokannadian/companion/licensing/TrialStoreHardeningTest.kt):77 |
| A throwing licensing job never crashes the app | 3, 4, 5 | [LicensingScopeTest.kt](../../app/src/test/kotlin/com/kokannadian/companion/app/licensing/LicensingScopeTest.kt):20 |
| Billing throws on resume → cache kept, nothing granted | 5 | [LicensingScopeTest.kt](../../app/src/test/kotlin/com/kokannadian/companion/app/licensing/LicensingScopeTest.kt):33 |
| Billing unavailable → cache kept | 5 | [LicensingScopeTest.kt](../../app/src/test/kotlin/com/kokannadian/companion/app/licensing/LicensingScopeTest.kt):49; [PlayLicenceCheckTest.kt](../../licensing/src/test/kotlin/com/kokannadian/companion/licensing/billing/PlayLicenceCheckTest.kt):156 |
| Debug and test builds always unlocked (K13) | 0 | [PlayLicenceCheckTest.kt](../../licensing/src/test/kotlin/com/kokannadian/companion/licensing/billing/PlayLicenceCheckTest.kt):70 |
| Pending purchase stays locked; nothing owned stays locked | 5 | [PlayLicenceCheckTest.kt](../../licensing/src/test/kotlin/com/kokannadian/companion/licensing/billing/PlayLicenceCheckTest.kt):99, :118 |
| Offline grace: unlocked inside, locked after, clock-back can't stretch it | 5.6 | [PlayLicenceCheckTest.kt](../../licensing/src/test/kotlin/com/kokannadian/companion/licensing/billing/PlayLicenceCheckTest.kt):125, :135; [OfflineGraceTest.kt](../../licensing/src/test/kotlin/com/kokannadian/companion/licensing/OfflineGraceTest.kt):44, :51, :75 |
| Refund seen online locks at once | 5.5 | [PlayLicenceCheckTest.kt](../../licensing/src/test/kotlin/com/kokannadian/companion/licensing/billing/PlayLicenceCheckTest.kt):174 |

Run them with: `./gradlew --no-daemon --max-workers=2 :licensing:testDebugUnitTest :app:testPlayDebugUnitTest` (or `scripts/verify.sh`, which runs every unit test).

## 8. Play pre-launch report (after the AAB upload) — to be checked by Ko or QA

Play builds this report automatically when a build is uploaded to a testing track. It runs an automated crawl on several devices and lists **errors** (crashes, ANRs, defective libraries, restricted APIs), **warnings** (slow startup, memory issues) and **minor issues** (accessibility) ([Understand your pre-launch report](https://support.google.com/googleplay/android-developer/answer/9844487?hl=en), read 2026-11-19).

- [ ] **Stability:** 0 crashes and 0 ANRs. Open any crash's stack trace. Anything in `com.kokannadian.companion.licensing` or `app.licensing` fails this checklist.
- [ ] **Performance:** no "slow startup" warning. If there is one, compare it with the model and voice startup work, which isn't licensing.
- [ ] **Screenshots:** the crawler starts on a fresh install, so it should show the age screen and not a paywall or "Unlocked". Whether the crawler gets past the age screen and onboarding is **[UNVERIFIED]**.
- [ ] **Accessibility:** record content-label, contrast and touch-target findings for the paywall and Settings › Unlock (QA follow-up, not a licensing pass/fail).
- [ ] Pre-launch crashes come from test devices and don't count in the app's crash statistics (same page). Still treat any crash as a blocker.

## [UNVERIFIED] items on this page

- Whether filling shared storage fills the app's storage on a given phone (section 4).
- The emulator `-partition-size` route (section 4).
- How Play Billing answers a sideloaded build b (section 5.3).
- Whether the pre-launch crawler gets past the age screen (section 8).
- Why the one box build (section 1) failed: the Gradle daemon disappeared, likely a memory kill.
