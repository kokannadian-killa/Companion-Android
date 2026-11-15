# Build and install from the shared workspace

One-command build, emulator smoke test and phone install for the shared box (the computer the bots share). Everything
it needs lives under `/workspace/companion/toolchain`; nothing resolves into `/workspace/lillith`.

## 1. Toolchain (once per box)

```bash
scripts/setup-toolchain.sh            # idempotent; prints free disk before and after
source scripts/env-here.sh            # JAVA_HOME, ANDROID_HOME, PATH (adb, emulator, sdkmanager)
```

| Folder under `/workspace/companion/toolchain` | What |
|---|---|
| `jdk/jdk-17.0.21+9/` | JDK 17 (a copy; the Lillith JDK is only read, never written) |
| `qa-sdk/` | the SDK root `env-here.sh` uses (`ANDROID_HOME`) |
| `qa-sdk/ndk/27.3.13750724/` | clean NDK r27d from sdkmanager, with `build/` (the version `chat/build.gradle.kts` pins) |
| `qa-sdk/emulator/` | Android emulator (headless smoke test, step 3) |
| `qa-sdk/{platforms,build-tools,cmdline-tools,platform-tools,cmake}` | relative symlinks to the companion-owned `../android-sdk/` pieces |
| `avd/` | emulator AVDs (`ANDROID_AVD_HOME`), created by `run-emulator.sh` |

`android-sdk/ndk/` (the shared NDK without `build/`, K29) is not used or changed. Toolchain binaries are never committed
(`.gitignore`). `/workspace/companion/env.sh` (other worktrees) is unchanged. Off the shared box `env-here.sh` keeps
your own `JAVA_HOME` and `ANDROID_HOME`.

## 2. Build: `scripts/build-here.sh`

```bash
scripts/build-here.sh                 # git lfs pull (sprites), assembleDebug test, APK paths + sha256
scripts/build-here.sh --all-abis      # also x86_64 + armeabi-v7a native libs (docs/BUILD-ABIS.md)
scripts/build-here.sh --no-tests      # APKs only
```

It follows the team rules in [CONTRIBUTING.md](CONTRIBUTING.md): it pulls the shipped sprites through Git LFS and stops if
any is still a pointer; it waits until disk (>= 8192 MiB free) and memory (MemAvailable >= 4096 MiB) are OK, retrying
5 times a minute apart; it holds the shared lock through `scripts/lib/lock-guard.sh`; and it runs Gradle with
`--no-daemon --max-workers=2` in its own build dir (`.here-build/`, or `HERE_BUILD_DIR`). It never runs `gradlew --stop`.
Output: `.here-build/app/outputs/apk/play/debug/app-play-debug.apk` (and `direct/`), with size, sha256, ABIs and the
unit-test count.

## 3. Emulator smoke test: `scripts/run-emulator.sh`

```bash
scripts/run-emulator.sh --check-only  # is KVM usable here? exit 0 yes, 4 no
scripts/setup-toolchain.sh --system-image && scripts/run-emulator.sh
```

Boots a headless API 35 `google_apis` x86_64 emulator (console port 5584, its own per-process adb server port), installs the
debug APK, launches it, and saves `screenshot.png`, `logcat.txt` and `emulator.log` in
`/workspace/qa-artifacts/emulator-<time>/`. It passes only if the app is still running after launch and logcat has no
`FATAL EXCEPTION`. When it's done it stops only the emulator and adb server it started.

**KVM is required.** x86_64 images only boot with hardware acceleration. Without it the script says so, gives the
reason (`/dev/kvm` missing, or present but not open to this user), and exits 4. It doesn't try a slow fallback that
wouldn't work. On the shared box as of Nov 15, 2026, `/dev/kvm` is `crw-rw---- root:pulse-access`, user `box` isn't in
that group, and `emulator -accel-check` exits 11 ("This user doesn't have permissions to use KVM"). So the emulator
needs a host admin to give `box` access to `/dev/kvm`. Until then, use a phone (step 4). The system image (~6.5 GB
unpacked) is downloaded only when KVM works and at least 12 GiB of disk stays free.

Default APKs are arm64-v8a only. The API 35 x86_64 image runs them through arm64 translation. Use `--all-abis` for
native x86_64.

## 4. Phone: `scripts/install-on-phone.sh`

On the phone, turn on **Settings > About phone > tap Build number 7 times**, then **Developer options > USB debugging**
(and **Wireless debugging** for Wi-Fi).

```bash
# USB: plug in, accept "Allow USB debugging?" on the phone
scripts/install-on-phone.sh --launch

# Wi-Fi (Android 11+, phone and computer on the same network):
#   Wireless debugging > "Pair device with pairing code" shows HOST:PORT and a 6-digit code (pair once)
scripts/install-on-phone.sh --pair 192.168.1.23:37099 123456
#   then use the IP address & port on the main Wireless debugging screen (a different port)
scripts/install-on-phone.sh --connect 192.168.1.23:41235 --launch

# Several devices: list them, then pick one
scripts/install-on-phone.sh --list
scripts/install-on-phone.sh --serial R5CT1234567

# The direct flavor, or a specific APK
scripts/install-on-phone.sh --flavor direct
scripts/install-on-phone.sh --apk /path/to/app-play-debug.apk
```

It installs the newest `app-<flavor>-debug.apk` it finds (in `.here-build`, `$COMPANION_BUILD_DIR`, `.verify-build`
or `app/build`), using `adb install -r`, so app data is kept. Before installing it compares the phone's ABIs with the
APK's. If a release build with another signature is already installed, uninstall it first. A phone on a different
network than the box can't use Wi-Fi adb. Copy the APK to a computer next to the phone and run the script there, or
follow [TEST_APK.md](TEST_APK.md).
