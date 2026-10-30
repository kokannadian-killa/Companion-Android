# Test APK dry run (tools/release-apk.sh)

QA dry run of the test APK packaging, 2026-10-30. **Nothing was published:** no `gh release`, no tag, no upload, no
push of the APK. The script only *prints* the `gh release create` command, and that command was not run. The APK
and its notes stay in QA's own build dir (gitignored). Nothing was deleted.

What has to merge before the next candidate, and which steps cover what changed: [NEXT-APK-READINESS](NEXT-APK-READINESS.md).

## Commit

- Based on `main` @ `482f47c` (merge of #102).
- Built from `feature/apk-dry-run` @ `8307b0e`. That is `482f47c` plus two commits that touch only
  `tools/release-apk.sh` (see [Script fixes](#script-fixes)). So the app code is the same as `482f47c`; only the SHA in
  versionName differs.
- First run (before the notes/ABI/signing fixes): `3599de0`, same app code, APK
  `companion-0.0.1-3599de0-debug.apk`, sha256 `d277ef002ac21698674d09448d3c3bd206b5025ca28b3cac3096663ed02abb20`.

## Command

```bash
cd /workspace/companion/wt-qa
source /workspace/companion/env.sh
export VERIFY_BUILD_ROOT=/workspace/companion/wt-qa/.verify-build
tools/release-apk.sh --dist .verify-build/apk-dry-run/run2
```

`release-apk.sh` checks `companion_disk_ok` (8 GB free) first, then runs `scripts/verify.sh`. verify.sh takes the
machine-wide flock on `/workspace/companion/.verify.lock` itself and runs Gradle with `--no-daemon --max-workers=2`.
Nothing wraps it in a second flock. Lock wait: 0 s on both runs. (A first attempt at run 2 stopped at the disk check
with 7 GB free, before any build; the run went ahead once the box was back above 8 GB.)

## Checks

| Check | Result | Detail |
|---|---|---|
| Publishes nothing | ✅ PASS | Read before running: no `gh release`, `git tag`, `git push`, upload or network call; it only `echo`s the publish command |
| verify.sh (full) | ✅ PASS | 2102 tests passed, 0 failed, 17 skipped; Lint 0 errors; Permissions, Public pages, Bundled notices, Step refs, Format all ✅ |
| File name | ✅ PASS | `companion-0.0.1-8307b0e-debug.apk` = `companion-<base>-<sha>-debug.apk` (docs/CONTRIBUTING.md) |
| versionName / versionCode | ✅ PASS | `0.0.1+8307b0e` / `1`; the SHA matches the commit built (`git rev-parse --short=7 HEAD`) |
| SDK levels | ✅ info | minSdk 26, targetSdk 36, compileSdk 36 |
| Permissions vs DATA_SAFETY.md | ✅ PASS | All 7 sensitive permissions present and named; `FOREGROUND_SERVICE_MICROPHONE` absent; see the table below |
| ABIs | ✅ PASS | `lib/arm64-v8a/` only (3 libs: sherpa-onnx JNI, androidx graphics path, datastore counter); badging `native-code: 'arm64-v8a'` |
| Size | ✅ PASS | 39,830,685 bytes (38.0 MB), far under the 900 MB warning and 1 GiB limit |
| Debuggable | ✅ PASS (expected) | `application-debuggable`. Expected for this test APK: it's the play **debug** build (TEST_APK.md "debug build … always unlocked"; RELEASE-NOTES-NEXT Known gaps 6 "a debug build and not for the store") |
| Signing | ✅ PASS | `apksigner verify`: verifies, v2 only, 1 signer `C=US, O=Android, CN=Android Debug` (cert SHA-256 `96cb9dd9…161898`). Debug cert only; no real keystore |
| Forbidden files / secrets | ✅ PASS | No `*.gguf`, `*.jks`, `*.keystore`, `*.p12`, `keystore.properties`, `local.properties`, `.env`, or token patterns |
| SHA-256 | ✅ PASS | `.sha256` file matches `sha256sum` |
| Release notes from RELEASE-NOTES-NEXT.md | ✅ PASS after fix | Run 1: ❌, the notes were just a header plus the verify summary. Run 2: header, then docs/qa/RELEASE-NOTES-NEXT.md (links pinned to the commit), then the verify summary |

## Permissions

From `aapt2 dump permissions` (build-tools 36.0.0). The source is from the merged-manifest blame report.

| Permission | From | Sensitive (gate) | DATA_SAFETY.md |
|---|---|---|---|
| `SYSTEM_ALERT_WINDOW` | `:app` manifest | yes | §5c (overlay) |
| `FOREGROUND_SERVICE` | `:app` manifest | yes | §5c (`OverlayService`) |
| `FOREGROUND_SERVICE_SPECIAL_USE` | `:app` manifest | yes | §5c (`specialUse`, `floating_companion_overlay`) |
| `POST_NOTIFICATIONS` | `:actions` | yes | §5a (reminder text) |
| `SCHEDULE_EXACT_ALARM` | `:actions` | yes | §5a (timing only; no `USE_EXACT_ALARM`) |
| `RECEIVE_BOOT_COMPLETED` | `:actions` | no (normal) | §5a (re-arm reminders) |
| `com.android.alarm.permission.SET_ALARM` | `:actions` | no (normal) | §5a (hand-off to the clock app) |
| `INTERNET` | `:chat` | yes | Form A notes + item 6 (Piper voice downloads only) |
| `RECORD_AUDIO` | `:voice` | yes | Audio row + item 6 (push-to-talk, on-device) |
| `com.kokannadian.companion.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (declared + used) | `androidx.core:core:1.15.0` | no (signature-level, app-internal) | not named; it's AndroidX's guard for non-exported runtime receivers and moves no data |
| `FOREGROUND_SERVICE_MICROPHONE` | — | — | **absent** ✅ (§5c: no microphone or camera FGS type) |

Mismatches: none. The one library-merged permission is AndroidX's own signature permission, which no gate counts as
sensitive.

## SHA-256 and size (kept, not deleted)

- APK: `/workspace/companion/wt-qa/.verify-build/apk-dry-run/run2/companion-0.0.1-8307b0e-debug.apk`
- SHA-256: `0f4543fa8db4d2a8c849ac33b6da7836cd93d467a17b813c2efd188657c49c56`
- Size: 39,830,685 bytes (38.0 MB)
- Next to it: `.sha256`, `release-notes-v0.0.1-8307b0e.md`, `verify-summary.md`.
- Run 1 is in `.verify-build/apk-dry-run/run1/`. It's kept as well, since nothing is deleted without Ko's yes.

## Script fixes

All are in `tools/release-apk.sh`; no publishing was added.

1. **`--dist DIR` / `RELEASE_APK_DIST`.** The output was hard-wired to `<repo>/dist/`. It can now go into a build dir.
   The default is unchanged. The printed `gh release create` command uses the real path.
2. **Release notes come from `docs/qa/RELEASE-NOTES-NEXT.md`.** Before, the notes were only a header plus the verify
   summary. Now they are: the header, then the draft with its own H1 dropped and its `../X.md` links pinned to
   `https://github.com/<repo>/blob/<commit>/docs/X.md`, then `## Build check` with the verify summary. The script fails
   if the draft is missing.
3. **New APK checks** (also run by `--check-only`):
   - `lib/` must hold arm64-v8a only;
   - the APK must be debuggable;
   - `apksigner verify` must pass, with the Android Debug cert as the only signer. This blocks a real keystore.

   If aapt2, apksigner or java is missing, the run warns instead of failing. Tested on a copy with an added
   `lib/x86_64/` entry: it failed both the ABI and the signature check.
4. **Disk check without env.sh.** `companion_disk_ok` used to be skipped silently when `JAVA_HOME` was already set and
   env.sh wasn't sourced. The same 8 GB rule now runs inline in that case.
5. A small fix found while testing: the debuggable check is written so that `pipefail` and `grep -q` can't give a
   false FAIL.

## How to repeat

```bash
cd <your worktree>   # clean tree on the commit you want
source /workspace/companion/env.sh
export VERIFY_BUILD_ROOT="$PWD/.verify-build"
tools/release-apk.sh --dist .verify-build/apk-dry-run/<name>   # waits for the verify lock; stops below 8 GB free
B=$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)
A=.verify-build/apk-dry-run/<name>/companion-*-debug.apk
"$B/aapt2" dump badging $A | grep -E '^(package|application-debuggable|native-code)'
"$B/aapt2" dump permissions $A
"$B/apksigner" verify --verbose --print-certs $A
sha256sum $A
```

Don't run the printed `gh release create` line. Only Companion Lead publishes. The release notes start with QA's
"Draft … Nothing here is published" paragraph. The Lead should trim it before publishing.
