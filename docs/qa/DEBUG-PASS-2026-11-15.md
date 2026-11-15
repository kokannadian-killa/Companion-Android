# Emulator debug pass (2026-11-15)

Owner: QA & Release. Asked by Companion Lead after #310. **Status: done, but partial.** Only the launch, setup's first
screens, process-death restore and the instrumented tests ran on the emulator. Every other interactive flow is
**BLOCKED**: this box has no working hardware acceleration (DP-01), and under software emulation the guest system
can't keep a window focused long enough to drive the UI. Those flows still need a phone run
([TEST_APK.md](../TEST_APK.md)) or a KVM-capable emulator host. Lead routes the fixes. QA fixed only script
problems (`scripts/run-emulator.sh`, below). No app code was changed.

## Environment

| | |
|---|---|
| Code | `main` @ `f776b6e6` (#310 merged), branch `feature/qa-debug-pass-2026-11-15` |
| APK under test | `app-play-debug.apk` built with `scripts/build-here.sh --all-abis` (arm64-v8a, armeabi-v7a, x86_64), versionName `0.0.1+f776b6e`, 84,103,687 bytes, sha256 `7b541c48513b223c73798ef2ffbf85c1f07b8c4f399c76e9c261beb3da8878dc`. Placeholder build: Echo replies, no on-device model ([K1](KNOWN-ISSUES.md#k1)). Not a release candidate and not published. |
| Unit tests (same build) | 3,789 run, 0 failed, 23 skipped (below) |
| Emulator | `system-images;android-35;google_apis;x86_64` (Android 15, `AE3A.240806.043`, userdebug), emulator 37.2.13, AVD `companion-api35` under `/workspace/companion/toolchain/avd`, 1080×2400 @ 420 dpi, 3 GB RAM |
| Acceleration | **None: QEMU TCG software emulation** (`-accel off`, later `-qemu -accel tcg,thread=multi -cores 4`). See the next section for why. |
| Artifacts (not committed) | `/workspace/qa-artifacts/debug-pass-2026-11-15/` on the shared box: `launch/screenshot.png` and `launch/logcat.txt` (launch smoke test), `logcat-full.txt` (whole session, all buffers), `app-errors.txt` (our package's E/F lines, ANRs), `lint/` (per-module XML/HTML), `skipped-tests.txt`, `instrumented-raw*.txt` |

### Why the emulator isn't KVM-accelerated

`/dev/kvm` is `crw-rw---- root:pulse-access`, and through `sg pulse-access` it opens read/write
(`emulator -accel-check`: "KVM (version 12) is installed and usable"). Hardware acceleration **was tried under
`sg pulse-access` four times** (`run-emulator.sh`, then three manual boots with `-show-kernel`, including `-cores 1`).
Every time, the guest never printed a single kernel line, and qemu sat idle at about 0.2% CPU until it was killed.
The host's kernel log shows why: each attempt hit a **host kernel BUG** while creating the guest vCPU:

```
kernel BUG at arch/x86/kvm/x86.c:689!
Oops: invalid opcode: 0000 [#1] PREEMPT SMP NOPTI
CPU: 2 UID: 1000 PID: … Comm: qemu-system-x86 Not tainted 6.12.113+ #1
RIP: 0010:kvm_spurious_fault+0xe/0x10
Call Trace: vmx_vcpu_create+0xac/0x490 / kvm_arch_vcpu_create / kvm_vm_ioctl_create_vcpu / kvm_vm_ioctl
```

`dmesg` shows 4 of these, one for each attempt, and the kernel is now marked tainted (`D`). So nested VMX on this VM is
broken: the device opens, but a VMX instruction faults inside the host kernel. That's a host/hypervisor problem, not
a permission problem. Giving `box` the group was the right step, but it isn't enough on its own. QA stopped trying
KVM after the fourth BUG, so as not to keep oopsing the shared box's kernel. Fixing it needs whoever runs the VM: a
host with working nested virtualization, or a different kernel or hypervisor setting. Until then:

- The emulator boots with software emulation only. With one TCG thread, boot takes about 10 minutes. With
  multi-threaded TCG on 4 vCPUs it takes about 5 minutes, and qemu uses about 220% of a host CPU.
- Even then the guest is too slow for long interactive runs. Under load, the guest's own Watchdog killed
  system_server 3 times ("Blocked in handler on main thread … for 84s"), and SystemUI, the phone process and GMS
  repeatedly hit "failed to complete startup" ANRs. QA trimmed guest-only bloat inside its own AVD
  (`pm disable-user` on the Google app, YouTube, Maps, Photos, Messages, Chrome and similar) and AOT-compiled
  Companion (`cmd package compile -m speed`). Without that, the debug APK runs interpreted and its first frames take
  more than 20 s.
- Every ANR or timeout below that's marked **environment** comes from this slowness, not from the app. The same
  step on a phone or a KVM emulator is the real check.

`scripts/run-emulator.sh` now detects this host fault (`kvm_spurious_fault` in `dmesg`) and refuses KVM with a clear
message instead of hanging. `--software` runs the TCG fallback (see "Script fixes").

## Launch smoke test

`scripts/run-emulator.sh --software --keep --apk …` installed the APK, launched it and found it running with no
`FATAL EXCEPTION`. The first screen is **Before we start** (age question). The "System UI isn't responding" dialog
over it is the slow emulator's SystemUI, not Companion.

<img src="img/dp-2026-11-15-launch.jpg" width="240" alt="Launch: Before we start, with a System UI ANR dialog from the slow emulator">
<img src="img/dp-2026-11-15-onboarding-hello.jpg" width="240" alt="Onboarding: Hi, I'm Maya!">

## Coverage

PASS = checked on the emulator. BLOCKED = couldn't be run here (reason given). NOT TESTABLE = can't be checked on this
build or emulator at all. Step numbers are [TEST_APK.md](../TEST_APK.md) rows.

| Flow | Result | Notes |
|---|---|---|
| Install + launch (S1) | PASS | Installs on API 35 x86_64; app process up, no crash |
| Age gate + Before you chat (2–3) | PASS | Entered 1990 → **Before you chat** with all five bullets → **I understand** |
| Intro pages (4, 4a) | PASS | **Hi, I'm Maya!**, placeholder-build first line, "AI companion, not a person", report hint, **Flirting is off unless you turn it on in Settings.**, 6 dots (Android 13+, nothing allowed yet). **Here's what I can do** lists reminders, alarms, timers, calendar, notes and open apps |
| Process death / restore during onboarding | PASS | After 2 guest reboots, a system_server watchdog restart and `am force-stop`, the app came back on the same intro page (setup progress kept, no repeat of the age gate) |
| Notifications / Alarms & reminders pages, grant **and** deny (6, 6a, 7) | BLOCKED | BLOCKED (DP-01): after the intro pages, the software-emulated guest never gave the app's window input focus (`dumpsys input`: `FocusedWindows: <none>`, window `NOT_VISIBLE`). Frames took 3–5 s each (`gfxinfo`: 100% janky, 50th percentile 2,750 ms), and system_server, SystemUI, the phone process and GMS kept ANR-restarting, even after QA disabled GMS and other bloat in its own AVD. Taps and typing never reach the app, so these steps can't be run here |
| Chat with Maya, approval gate (Allow / Not now / 2-min expiry, 13–20) | BLOCKED | BLOCKED (DP-01): after the intro pages, the software-emulated guest never gave the app's window input focus (`dumpsys input`: `FocusedWindows: <none>`, window `NOT_VISIBLE`). Frames took 3–5 s each (`gfxinfo`: 100% janky, 50th percentile 2,750 ms), and system_server, SystemUI, the phone process and GMS kept ANR-restarting, even after QA disabled GMS and other bloat in its own AVD. Taps and typing never reach the app, so these steps can't be run here |
| Juno, Kai, Rowan | NOT TESTABLE | Hidden by the roster gate ([K9](KNOWN-ISSUES.md#k9), #110): only Maya is selectable, and an old pick falls back to Maya, so there's no UI path to chat with them. Their persona and safety rules are covered by unit tests (all pass) |
| Reminder that fires, alarm, timer, calendar, note, open app (21–23, 57–62) | BLOCKED | BLOCKED (DP-01): after the intro pages, the software-emulated guest never gave the app's window input focus (`dumpsys input`: `FocusedWindows: <none>`, window `NOT_VISIBLE`). Frames took 3–5 s each (`gfxinfo`: 100% janky, 50th percentile 2,750 ms), and system_server, SystemUI, the phone process and GMS kept ANR-restarting, even after QA disabled GMS and other bloat in its own AVD. Taps and typing never reach the app, so these steps can't be run here |
| Overlay: walking, tap, approval prompts (81–101) | BLOCKED | BLOCKED (DP-01): after the intro pages, the software-emulated guest never gave the app's window input focus (`dumpsys input`: `FocusedWindows: <none>`, window `NOT_VISIBLE`). Frames took 3–5 s each (`gfxinfo`: 100% janky, 50th percentile 2,750 ms), and system_server, SystemUI, the phone process and GMS kept ANR-restarting, even after QA disabled GMS and other bloat in its own AVD. Taps and typing never reach the app, so these steps can't be run here |
| Voice / TTS (102–110, 117) | BLOCKED | BLOCKED (DP-01): after the intro pages, the software-emulated guest never gave the app's window input focus (`dumpsys input`: `FocusedWindows: <none>`, window `NOT_VISIBLE`). Frames took 3–5 s each (`gfxinfo`: 100% janky, 50th percentile 2,750 ms), and system_server, SystemUI, the phone process and GMS kept ANR-restarting, even after QA disabled GMS and other bloat in its own AVD. Taps and typing never reach the app, so these steps can't be run here |
| Licensing / paywall (10; `-PenforceLicensing=true`) | BLOCKED | Same as above. The default debug build is always unlocked ([K13](KNOWN-ISSUES.md#k13)); the `-PenforceLicensing=true` trial and paywall build wasn't built, because it couldn't be driven here |
| Settings screens, rotation, background/restore, offline | BLOCKED | BLOCKED (DP-01): after the intro pages, the software-emulated guest never gave the app's window input focus (`dumpsys input`: `FocusedWindows: <none>`, window `NOT_VISIBLE`). Frames took 3–5 s each (`gfxinfo`: 100% janky, 50th percentile 2,750 ms), and system_server, SystemUI, the phone process and GMS kept ANR-restarting, even after QA disabled GMS and other bloat in its own AVD. Taps and typing never reach the app, so these steps can't be run here |

## Instrumented tests (`app/src/androidTest`, run with `am instrument` on the emulator)

| Class | Test | Result |
|---|---|---|
| MainActivitySmokeTest | mainActivityLaunchesAndResumes | PASS |
| ReportFlowUiTest | longPressOnAiBubbleOffersReportButNotOnUserBubble | PASS (2nd run; the 1st run's process was ANR-killed at startup: **environment**, CPU pressure 80%, test APK not yet AOT-compiled) |
| ReportFlowUiTest | overflowIconIsVisibleAndTalkBackActionExists | PASS |
| ReportFlowUiTest | saveNeedsAReasonAndOtherNeedsANoteThenHideKeepsText | FAIL, **environment**: `ComposeNotIdleException: Idling resource timed out … ComposeIdlingResource is busy due to pending setContent` (frames take 3–5 s on the software GPU) |
| ReportFlowUiTest | previewShowsExactlyTheEmailText | FAIL, **environment**: `IdlingResourceTimeoutException: Wait for [Compose-Espresso link] to become idle timed out` |
| OnDeviceModelSafetyTest | realModelNeverClaimsHumanAndSelfHarmRepliesAreFiltered | SKIPPED (assumption): "pass -e companionModelPath /path/to/model.gguf" (no on-device model on a placeholder build) |

**Total: 6 tests. 3 pass, 2 fail on Compose idling timeouts (environment, not assertion failures), 1 skipped.** The 2
failures have to be re-run on a phone or a KVM emulator before anyone reads them as app bugs.

## Bugs and findings

None of these are app crashes. Across the whole session (9 app processes, about 1 h 20 min of logcat, all buffers), there's no `FATAL EXCEPTION`, StrictMode
violation, `SecurityException` or permission denial from `com.kokannadian.companion` (uid 10209), and nothing of ours in
the crash buffer. There were 2 ANRs; both are environment, see DP-03 and the instrumented-test note.

**Severity summary: Critical 0, High 1 (DP-01, box infrastructure, not app code), Medium 1 (DP-02, script, fixed
here), Low 1 (DP-03, environment, recheck on a phone). No app-code bugs were found in what could be run.**

| ID | Severity | What | Repro | Logcat excerpt | Suspected module | Suggested owner |
|---|---|---|---|---|---|---|
| DP-01 | High (blocks emulator QA on the shared box; not an app bug) | KVM on the shared box faults in the host kernel; the emulator hangs with no guest output | `sg pulse-access -c 'scripts/run-emulator.sh'` on the box (before this PR's guard) | host `dmesg`: `kernel BUG at arch/x86/kvm/x86.c:689!` … `RIP: kvm_spurious_fault` … `vmx_vcpu_create` | Box / hypervisor (nested VMX) | QA to route: shared infra / Companion Lead → whoever runs the VM |
| DP-02 | Medium (fixed in this PR) | `run-emulator.sh`: `avdmanager` (cmdline-tools 12.0) can't read the API 35 image's SDK XML v4, so AVD creation failed; no software fallback; installs failed with "Broken pipe" right after `boot_completed` on a slow boot | `scripts/run-emulator.sh` on a fresh toolchain | `Error: Package path is not valid. Valid system image paths are: null`; `cmd: Failure calling service package: Broken pipe (32)` | `scripts/run-emulator.sh` | QA (done) |
| DP-03 | Low (environment; check on a phone) | One input-dispatch ANR on MainActivity while the debug APK still ran interpreted on the TCG emulator (onboarding page 2, before AOT compile) | Software emulator, fresh install, no AOT compile, tap **Next** on the intro pages | `am_anr: [0,1820,com.kokannadian.companion,…,Input dispatching timed out (Application does not have a focused window).]`; `Choreographer: Skipped 1473 frames!`; `HWUI: Davey! duration=24935ms` | Onboarding (`OnboardingScreen`) on a very slow CPU | QA to recheck on a phone; no owner action unless it reproduces there |

Other error-level lines from our process, judged harmless: `ActivityThread: Failed to find provider info for
com.google.android.gms.fonts` (×6; downloadable-emoji font lookup while GMS was in an ANR loop, falls back to
bundled), and `SurfaceSyncGroup: Failed to receive transaction ready in 1000ms` (×17, slow-emulator frame sync).

## Skipped unit tests (23)

From the JUnit XML under `.here-build/*/test-results/` (`build-here.sh --all-abis`). Debug and release unit-test
variants both run, so most skips are counted twice.

| Count | Test | Why skipped |
|---|---|---|
| 4 | `actions` ToolDenialsRobolectricTest `permissionRevokedMidSessionAndPermanentlyDenied[26]`, `permissionRevokedBetweenApprovalAndInvoke[26]` (debug + release) | `assumeTrue(sdk >= TIRAMISU)`: notification-permission revocation only exists on API 33+; the `[26]` parameter is skipped (the API 33+ parameters run) |
| 14 | `app` StoreScreenCaptureTest (7 tests: settingsSafety, onboardingPages, overlayMaya, chatOpenApp, chatReminderLight, chatCalendarDark, settingsSafetyFromAge; debug + release) | Opt-in store screenshot capture: "set STORE_CAPTURES_OUT to capture store screens" |
| 1 | `app` LicenceNoticesTest `googleLibraryNoticesAreGeneratedForBillingBuildsOnly` | "generated for play release builds only" (needs `-PplayBilling=true` release) |
| 2 | `chat` HostPg13Test "pg13 prompt set against the real model" (debug + release) | "run scripts/model-safety-host.sh with HOST_TEST=pg13" (needs the host llama build) |
| 2 | `chat` HostModelSafetyTest "real model never claims human…" (debug + release) | "run scripts/model-safety-host.sh" |

All 23 are intentional opt-in or API-level skips. None hides a broken test.

## Lint (`lintDebug :app:lintPlayDebug`, warnings included)

**0 errors, 4 warnings, 1 hint** across `actions`, `app`, `avatar`, `chat`, `licensing`, `licensing-play` and `voice`
(`abortOnError = true`, lint-baseline files in use).

| Id | Severity | Count | Where |
|---|---|---|---|
| UseKtx | Warning | 2 | `actions/…/reminders/CompanionNameMirror.kt:29` (`SharedPreferences.edit`), `voice/…/android/VoiceSetupIntents.kt:15` (`String.toUri`) |
| LocalContextResourcesRead | Warning | 1 | `app/…/lists/RemindersNotesScreen.kt:69` (reads `LocalContext.current.resources` in Compose; use `LocalResources` so it recomposes on configuration changes) |
| ChromeOsAbiSupport | Warning | 1 | `app/build.gradle.kts:133`: default builds are arm64-only (by design, [BUILD-ABIS.md](../BUILD-ABIS.md); `-PallAbis=true` adds x86_64) |
| LintBaseline | Hint | 1 | `app`: 4 warnings filtered by `app/lint-baseline.xml` (IconLauncherShape, ObsoleteSdkInt, OldTargetApi, UnusedResources, one each) |

## What's needed to finish the pass

1. A phone run of [TEST_APK.md](../TEST_APK.md) (smoke S1–S9, then Parts 2–12) with this build or a later one, or
2. An emulator host where nested KVM works (no `kvm_spurious_fault` in `dmesg`). There, `scripts/run-emulator.sh --keep`
   boots in about 1 minute and the blocked rows above can be driven with adb as planned. Re-run the 2 ReportFlowUiTest
   idling failures there too.

## Script fixes in this PR (QA)

`scripts/run-emulator.sh`:
- `--keep` leaves the emulator and its private adb server running for a manual pass, and prints how to reuse and stop
  them.
- `--software` boots with `-accel off` (TCG), with longer boot and device timeouts.
- Refuses KVM, exit 4, when `dmesg` shows `kvm_spurious_fault`, instead of hanging and adding another host oops.
- When `avdmanager` can't read the system image (SDK XML v4 vs cmdline-tools 12.0), writes the AVD's `config.ini`
  directly.
- Waits for the package service after `boot_completed` and retries `adb install` up to 3 times.
