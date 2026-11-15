# Native ABIs and APK size

**Default: arm64-v8a only**, for debug APKs, release APKs and the Play AAB. Set in `app/build.gradle.kts`
(`defaultConfig.ndk.abiFilters`), which filters the native libraries of every module: sherpa-onnx (`:voice`, about
24 MB per ABI uncompressed), androidx.datastore and androidx.graphics.

| Build | ABIs |
|---|---|
| default (`./gradlew assembleDebug`, `bundleRelease`, `tools/release-apk.sh`) | `arm64-v8a` |
| `-PallAbis=true` | `arm64-v8a`, `armeabi-v7a` (32-bit-only phones), `x86_64` (emulators, ChromeOS) |

`:voice` reads the same property, so sherpa-onnx unpacks exactly those ABIs from its AAR, and
`PiperTtsEngine.isSupportedDevice()` checks the phone against `BuildConfig.SHERPA_ABIS`. With the default, an x86_64
emulator can still install the APK only if its image translates arm64 (Android 11+ images do). For emulator work, build with
`-PallAbis=true`.

**Why not ship armeabi-v7a in release (yet).** Play requires a 64-bit build anyway; v7a only helps phones whose OS is
32-bit only (old or Android Go devices, typically 1–2 GB RAM). On those phones the on-device LLM can't run: `:chat`'s
llama.cpp build is 64-bit only (arm64-v8a + x86_64). The M1 test APKs are arm64-only (lead). If Ko wants to reach 32-bit
phones later, build the AAB with `-PallAbis=true`: thanks to ABI splits a phone downloads only its own ABI, so this costs
arm64 users nothing.

**AAB splits.** `android.bundle.abi.enableSplit = true` is set explicitly (AGP's default, stated so nobody turns it off).
Checked at this commit: the default `bundleRelease` AAB has `base/lib/arm64-v8a/` only, and its `BundleConfig.pb` has
the ABI split dimension enabled. With `-PallAbis=true` it has `arm64-v8a`, `armeabi-v7a` and `x86_64`.

**ChromeOS.** Lint's `ChromeOsAbiSupport` warns that x86_64 is missing by default. That's deliberate for M1 (ignored in `app/lint.xml`). ChromeOS
runs arm64 apps through translation; add x86_64 to release (or ship `-PallAbis`) if Ko targets Chromebooks.

**Sizes** (debug APK, measured on the box):

| | Bytes | MB |
|---|---|---|
| Before (main `f81fc0f`, arm64-v8a + armeabi-v7a) | 54,850,639 | 52.3 |
| After (default, arm64-v8a) | 38,257,908 | 36.5 |
| `-PallAbis=true` | 82,213,395 | 78.4 |

What's left in the debug APK is mostly unminified debug dex (about 25 MB) and the arm64 sherpa-onnx library (24 MB,
stored uncompressed so Android can map it without extracting). `verify.sh` now prints the debug APK size in bytes and
MB in its summary.
