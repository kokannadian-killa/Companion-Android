# Launch smoke gate (required before any pre-release)

QA, 2026-11-19 (America/Edmonton, UTC−6). Written after the published pre-release
[v0.0.1-be0577f](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-be0577f)
(`main` @ `be0577ff`) crashed on launch on Ko's phone ("it asked to clear cache and then closed"). He may have had
[v0.0.1-2e5fd46](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-2e5fd46) installed
first; both are versionCode 1. The crash fix is Lead's (`feature/startup-crash-fix`). This page only adds the gate.

## Why the RC checks missed it

| Gap | Where |
|---|---|
| The only real launch test is **instrumented**. `MainActivitySmokeTest` (`ActivityScenario.launch(MainActivity)`, asserts RESUMED) lives in `app/src/androidTest`, so it runs only with `connectedPlayDebugAndroidTest` on a device. `scripts/verify.sh` runs `assembleDebug test lintDebug :app:lintPlayDebug spotlessCheck`: no `connected*` task. Its last run was the emulator debug pass on `f776b6e6` (2026-11-15), before both published builds. | `app/src/androidTest/kotlin/com/kokannadian/companion/app/MainActivitySmokeTest.kt:17`, [DEBUG-PASS-2026-11-15.md](DEBUG-PASS-2026-11-15.md#instrumented-tests-appsrcandroidtest-run-with-am-instrument-on-the-emulator), `scripts/verify.sh` header |
| **No JVM test launched `MainActivity`.** The 83 `app/src/test` classes build `ChatActivity`, single composables (`createComposeRule`) or the overlay service; none starts the launcher through `AppStartup.prepare` → `setContent { CompanionRoot }`. Most do use the real `CompanionApplication` (only `TtsNeverStoredRuntimeTest` overrides it with `Application`), but they never reach the launcher path. | `app/src/test/.../chat/ChatActivityPermissionsTest.kt:21`, `app/src/test/.../chat/TtsNeverStoredRuntimeTest.kt:40` |
| **No upgrade or returning-user test.** A returning user (age confirmed, notice acknowledged, onboarding done) skips straight to `ChatScreen` (`MainActivity.kt:139-141`); every fresh launch stops at the age screen. Nothing pre-seeds the files an older install leaves. | `app/src/main/kotlin/com/kokannadian/companion/app/MainActivity.kt:126-141` |
| **No device run of the RC APK itself.** The RC checks were verify.sh, an unsigned `:app:assembleRelease`, the doc gates and `apksigner`/checksum checks. KVM on the shared box BUGs the host kernel and GitHub Actions is behind a billing gate, so neither published APK was ever started on a device or emulator before publishing. | [RC-PHONE-TEST.md](RC-PHONE-TEST.md) (phone steps, still pending at publish time) |
| **Native code is never loaded by unit tests.** The candidate APK ships `lib/arm64-v8a/libsherpa-onnx-jni.so` (24 MB), `libdatastore_shared_counter.so` and `libandroidx.graphics.path.so`, arm64 only; Robolectric runs on the host JVM. `libcompanion_llama.so` is not in these APKs (`CHAT_NATIVE` off). | `app/build.gradle.kts:117`, `voice/build.gradle.kts:78`, `chat/src/main/kotlin/com/kokannadian/companion/chat/llm/LlamaNative.kt:11` |
| Not a factor: **R8/minify**. The published APK is the **debug** build, and `release` has `isMinifyEnabled = false` too. Not a factor: **Room/WorkManager** (neither is used; reminders and notes are JSON files, settings are Preferences DataStore and SharedPreferences, and that storage code is identical between `2e5fd462` and `be0577ff`). | `app/build.gradle.kts:215`, `actions/.../reminders/ReminderStore.kt` |

## The gate

Two halves; both must pass before any pre-release is published.

### 1. JVM half (inside verify.sh)

`app/src/test/kotlin/com/kokannadian/companion/app/launch/LaunchSmokeTest.kt`, part of `:app:test`, so
`scripts/verify.sh` runs it on every merge gate with no extra flag. SDK 26, 34 and 35 (Robolectric 4.14.1 has no 36).

- `usesTheRealApplicationClassFromTheMergedManifest`: no `@Config(application = …)`; fails if Robolectric isn't
  running `CompanionApplication`.
- `freshInstall_launcherReachesResumedAndComposes`: `ActivityScenario.launch(MainActivity)`, waits for
  `AppStartup.prepare` and `setContent`, asserts RESUMED, not finishing, no uncaught exception on any thread, and
  **What year were you born?** on screen.
- `upgradeFrom2e5fd46State_launcherReachesResumedAndComposes`: first writes the state a 2e5fd46 user who got past
  setup has (`safety` and `onboarding` SharedPreferences, `overlay` off, `companion_reminders.json` schema v2 with a
  weekly, a monthly and a legacy `"repeat":"daily"` missed reminder, `companion_notes.json` v1, in 2e5fd462's exact
  keys and JSON), then launches and asserts the same plus **Say something** (ChatScreen) and no age screen.

Since [#393](https://github.com/kokannadian-killa/Companion-Android/pull/393) (startup guard) a startup failure no
longer throws: it shows `StartupErrorScreen`. So both launch cases also fail if `StartupErrorTags.SCREEN` is on
screen (the failure message carries the screen's details text, i.e. the stack), if the debug-only LastCrash notice
(**… closed unexpectedly last time**) shows, if `MainActivity.sessionUsable` is false, or if a `last-crash.txt` was
recorded. The test's uncaught-exception handler chains to the app's LastCrash recorder instead of replacing it.

Nothing in the graph is faked. The process singletons (`ChatSession`, `Licensing`, `SafetyPrefs`, `ActionsGraph`)
are cleared between tests, as a new process would. Limits: no native libraries, no ART dex verification, no real
package manager, no OEM ROM, no Android 16. The device half covers those.

### 2. Device half (before any pre-release)

`tools/launch-smoke.sh` (adb only; it never starts an emulator):

```bash
tools/launch-smoke.sh --apk NEW.apk --prev companion-0.0.1-2e5fd46-debug.apk \
  --prev companion-0.0.1-be0577f-debug.apk [--serial SERIAL] [--out DIR] [--wait 15]
```

- **fresh:** `adb uninstall`, install NEW, `am start -W` the launcher, wait 15 s, then the process must be alive and
  logcat (all buffers) must have no `FATAL EXCEPTION` / `Fatal signal` / `ANR in` / `am_crash` / `am_anr` for the
  package.
- **upgrade, per `--prev`:** uninstall, install OLD, launch it, write the same returning-user state with `run-as`
  (debug APKs are debuggable), relaunch OLD, then `adb install -r` NEW over it (data kept) and launch NEW with the same
  checks. Same versionCode is a normal `-r` update. A downgrade is retried once with `-r -d` and reported; a signing
  mismatch is a FAIL and the script never uninstalls to get past it. OLD failing is reported as INFO, not counted.
- It refuses up front (exit 2) when the device ABI can't run the APK: the release APK is arm64-v8a only, so an x86_64
  emulator needs an APK built with `-PallAbis=true`.
- Output: `summary.md` plus per-step logcat, `am start` output, resumed activity and the crash stack, in `--out`.
  `tools/launch-smoke.sh --self-test` checks the logcat classifier without adb.

Required: one **arm64 phone** run (Android 14+; Samsung preferred, since that is where this crash was seen), or,
when no phone is available, an emulator run with an all-ABIs build plus a phone run before the release is
promoted from pre-release. Paste `summary.md` into the release PR.

## Recommendation (not done here): bump versionCode per published build

`versionCode = 1` is hard-coded (`app/build.gradle.kts`, `defaultConfig`), so every published APK is versionCode 1.
Android accepts an equal-versionCode `-r` update, but it isn't a real upgrade signal: nothing can tell builds apart,
Play would reject it, and any future `versionCode`-gated migration can't run. Recommend deriving it per published
build (for example a monotonically increasing number set by `tools/release-apk.sh`, or the commit count of `main`)
so every pre-release is a real upgrade over the last one. This page doesn't change `versionCode`; that's Lead's call.
