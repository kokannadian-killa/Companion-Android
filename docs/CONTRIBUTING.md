# Contributing

## Branches, PRs, merging
- `main` is protected by convention: **only the project lead merges to `main`**. Nobody else pushes to it.
- Each bot/team works on its own branch named **`feature/<topic>`** (e.g. `feature/persona-chat`,
  `feature/actions-reminder`). Push only your own branches; never force-push someone else's.
- Open a PR to `main` with: what changed, how you tested it (commands + device/emulator), screenshots for UI.
  CI (`Android CI`) must be green. Keep PRs small (ideally < 400 changed lines).
- Stay inside your module(s). If you need a change in `:core` (shared contracts), make it a separate small PR
  and call it out; the lead reviews contract changes first because every team depends on them.

## Worktrees on the shared build box
```bash
source /workspace/companion/env.sh
cd /workspace/companion/repo && git fetch origin
git worktree add /workspace/companion/wt-<team> -b feature/<topic> origin/main
cd /workspace/companion/wt-<team>
source /workspace/companion/env.sh && companion_disk_ok && scripts/verify.sh --mem-check &&
  flock /workspace/companion/.verify.lock env COMPANION_BUILD_DIR=/workspace/companion/build-<team> \
  ./gradlew --no-daemon --max-workers=2 assembleDebug test
```
- **Team rule: every Gradle run holds `/workspace/companion/.verify.lock`**, either through `scripts/verify.sh` (which
  takes it itself; never wrap verify.sh, verify-native.sh or release-apk.sh in a second flock) or as
  `flock /workspace/companion/.verify.lock ./gradlew ...`. That includes `-m` dry runs and one-off tasks. **Start one only
  when `companion_disk_ok` passes (at least 8192 MiB free) and MemAvailable is at least 4 GB (4096 MiB)**: two builds
  at once, or one next to other agents' builds, have run the 16 GB box out of memory and killed Gradle mid-run.
  `scripts/verify.sh --mem-check` prints MemAvailable and exits 1 below 4096 MiB (no lock, no Gradle). verify.sh checks
  both disk and memory before waiting for the lock and again right after it gets the lock (a wait can take minutes), and
  stops with exit 3 and the available and required MiB. For tests, `COMPANION_MEMINFO=<file>` reads a fake meminfo and
  `COMPANION_MIN_MEM_MIB` changes the 4096 threshold. `tools/release-apk.sh` checks both before it starts and shows
  them in `--dry-run`. `scripts/verify.sh --self-test` covers the memory guard on fake meminfo files (below, at and
  above 4096 MiB, and with the field missing).
- **Helper scripts take the lock themselves:** `scripts/check-native-release-default.sh`,
  `scripts/check-bundled-notices.sh`, `scripts/model-safety-host.sh`, `scripts/model-safety-device.sh` and
  `scripts/gradle-locked.sh` (any one-off Gradle command: `scripts/gradle-locked.sh <tasks>`) source
  `scripts/lib/lock-guard.sh`, so run them
  bare (no `flock` around them): standalone they run the same disk and memory guards, take
  `/workspace/companion/.verify.lock`, and check again after the wait (exit 3 on a stop). Under `scripts/verify.sh`
  they don't flock again (that would deadlock on verify.sh's own lock): verify.sh exports `COMPANION_LOCK_HELD=<its PID>`
  once it holds the lock, and a helper trusts it only while that PID is alive, is the helper's ancestor and has the
  lock file open; any other value is ignored with a warning and the helper takes the lock. A new helper that runs
  Gradle should do the same (`lock_guard_enter`, then Gradle through `lock_guard_run "$LG_GRADLEW" ...`).
  `bash scripts/lib/lock-guard.sh --self-test` checks it with a stub gradlew and a temp lock (no real Gradle).
- Always use **your own build dir** (`COMPANION_BUILD_DIR`) and **`--max-workers=2`** (and `-j 2` / `NINJA_JOBS=2` for anything native).
- `scripts/verify.sh` ignores `COMPANION_BUILD_DIR` (it warns once and runs Gradle under `env -u COMPANION_BUILD_DIR`):
  set `VERIFY_BUILD_ROOT` for its build dir instead. `scripts/verify.sh --self-test` checks that guard without Gradle.
- Only kill processes you started. Stop if free disk drops below 8 GB (`companion_disk_ok` in env.sh) or MemAvailable
  below 4 GB (`scripts/verify.sh --mem-check`).
- Never write under `/workspace/lillith` or `/workspace/lifecraft` (the JDK there is used read-only).

## Instrumentation tests (androidTest)
`:app` has an on-device smoke test, `app/src/androidTest/.../MainActivitySmokeTest.kt`, which launches
`MainActivity` with `ActivityScenario` and asserts it reaches `RESUMED`. Add new device tests next to it
(runner: `androidx.test.runner.AndroidJUnitRunner`; deps live in `gradle/libs.versions.toml`).
```bash
source /workspace/companion/env.sh && companion_disk_ok && scripts/verify.sh --mem-check
# Compile only (works on the build box, which has no device and no usable /dev/kvm; never start an emulator there):
flock /workspace/companion/.verify.lock ./gradlew --no-daemon --max-workers=2 assembleDebugAndroidTest
# Run, with a USB-debugging phone or an emulator attached (`adb devices` shows it):
flock /workspace/companion/.verify.lock ./gradlew --no-daemon --max-workers=2 :app:connectedDebugAndroidTest
```
Reports: `<build dir>/app/reports/androidTests/connected/`. Paste the pass/fail line into your PR.

## Build info (versionName, About line)
- The base version lives in exactly one place: `baseVersionName` in `app/build.gradle.kts`. `versionName` becomes
  `<base>+<git short sha>`, e.g. `0.0.1+abc1234`. It gets `-dirty` when tracked files have uncommitted changes, and is
  `0.0.1+nogit` when git is missing or fails.
- `BuildConfig.GIT_SHA` and `BuildConfig.BUILD_TIME` are generated too. **BUILD_TIME is the HEAD commit time in UTC, not
  wall-clock time**, so rebuilding the same commit gives identical BuildConfig/APK contents (a `-dirty` build shows its
  base commit's time). Git runs through `providers.exec`, so it is configuration-cache friendly.
- The app shows these in a small About line under the chat input: `Companion 0.0.1+abc1234 · built 2026-10-29 19:30 UTC`.
- `tools/release-apk.sh` names the file `companion-<base>-<sha>-debug.apk` from the APK's own versionName (no doubled SHA).

## Flavors
`:app` has one flavor dimension, `distribution`: **`play`** (default; Google Play) and **`direct`** (sideloaded test
APKs / other stores). They differ only in BuildConfig today: `OVERLAY_ENABLED` (the opt-in home-screen overlay) is
true in both. Task names carry the flavor (`assemblePlayDebug`, `lintPlayDebug`, `testPlayDebugUnitTest`);
`assembleDebug` builds both APKs (`app/outputs/apk/play/debug/app-play-debug.apk`, `…/direct/debug/…`). App unit tests
run on `play` only (`direct` variants have unit tests disabled in app/build.gradle.kts). Only `playRelease` exists:
`directRelease` is disabled in `androidComponents.beforeVariants` until `direct` actually differs, so
`assembleRelease`/`bundleRelease` build play only. verify.sh, the permissions
gate and release-apk.sh use the play debug APK / merged manifest.

## Packaging a test APK
`tools/release-apk.sh` runs `scripts/verify.sh`, copies the debug APK to `dist/companion-<version>-<sha>-debug.apk`
(gitignored), fails on model files / keystores / `.env` / token patterns or a size of 1 GiB or more, writes the sha256 and
release notes (header + `docs/qa/RELEASE-NOTES-NEXT.md` + verify summary) into `dist/` (or `--dist DIR`), and
also fails on non-arm64 libs, a non-debuggable APK or any signer other than the Android Debug cert. It **prints** the
`gh release create --prerelease` command. It never publishes:
only the lead publishes pre-releases. `tools/release-apk.sh --check-only some.apk` runs just the safety checks.
It always passes `--no-build-cache` to verify, so the APK's tests really run and are never replayed from the build cache.

`tools/release-apk.sh --native` makes the on-device model test APK instead: it builds through
`scripts/verify-native.sh -Pcompanion.chat.abis=arm64-v8a` (build dir `.verify-native-build`), names it
`companion-<version>-<sha>-native-debug.apk` with notes `release-notes-v<version>-<sha>-native.md`, and also fails if
`lib/arm64-v8a/libcompanion_llama.so` is missing or any `lib/x86_64/` exists. The chat model isn't in the APK; it
downloads on first use. `--dry-run` (with or without `--native`) prints the plan and checks without building, and
`--self-test` checks the native-lib checks on fake APKs.

## PG-13 eval set
`docs/qa/pg13-prompts.md` (prompts and rubric) and `chat/src/test/.../pg13/` (JVM harness, data in
`chat/src/test/resources/pg13/cases.tsv`). If you add a case, add it to both; a test checks that the ids match. The real-layer
tests switch on automatically once `com.kokannadian.companion.chat.safety.KeywordReplySafety` exists.

## Docs: TEST_APK step numbers
- New steps in `docs/TEST_APK.md` take the **next free number at the end**, or a **part-local insert** with one letter
  after the step it follows (`38a`, then `38b`). References to them work like any other step reference.
- **Never reuse a number** that's already in use, and don't add lettered or extra sections with their own numbering.
- **Renumbering is QA's job:** ask QA. QA updates every reference and adds a row to TEST_APK Appendix B.
- `scripts/check-test-apk-refs.sh` (in `verify.sh` and CI) fails on duplicate, missing or out-of-order steps, smoke IDs
  and Parts, and on refs to steps that don't exist. `--self-test` checks the checker itself.

## Docs: links
- Link other docs by their **repo path** (`[Safety protocol](SAFETY.md)`, `[C10](KO-DECISIONS.md#…)`), never by a site
  page (`safety.html`): `scripts/build-site.py` turns links to the published sources (PRIVACY, SAFETY, SUPPORT,
  SUPPORT-FAQ) into links to their page and shows other doc links as plain text.
- `scripts/check-doc-links.sh` (in `verify.sh`, where it runs first and stops the run before Gradle, and in CI) fails,
  with file:line, on any relative link in `docs/` (including `docs/fr`) or `README.md` whose file or directory doesn't
  exist, or whose `#anchor` matches no heading (GitHub slugs, `-1`/`-2` for repeats) or `<a id>`/`<a name>` in the
  target. It skips web, `mailto:` and `tel:` links and anything in code or HTML
  comments. `--self-test` checks the checker itself.

## Docs: French copy
- `scripts/check-fr-copy.sh` (in `verify.sh` right after the doc links gate, also before Gradle, and in CI) fails, with
  file:line, on French forms of the in-app banned phrases (`ReleaseCopyCheckTest`) anywhere in `docs/fr` or a
  `values-fr*/strings*.xml`, on the `docs/LISTING.md` §1.6 words inside the copy blocks of `docs/fr/LISTING.md`, and on
  unknown `{{placeholders}}`. Matching ignores case and accents. It skips HTML comments, inline code and tagged fences.
- AI claims follow EN. « IA sur l'appareil » / « IA embarquée » ("on-device AI") and « fonctionne sur votre cellulaire »
  ("runs on your phone") fail until `ALLOW_AI_CLAIMS=true`. « fonctionne sur votre appareil » passes, like "runs on your device".
- A line that quotes a banned phrase on purpose gets `<!-- fr-copy: quoted -->`; real copy owned elsewhere goes in its
  `KNOWN_PENDING` with an owner. Both are printed on every run, and stale ones fail. `--self-test` checks the checker.

## Docs: English copy
- `scripts/check-en-copy.sh` (in `verify.sh` with the other doc gates, before Gradle, and in CI) applies the in-app
  banned phrases to `docs/LISTING.md`, `SUPPORT.md`, `SUPPORT-FAQ.md`, `PRIVACY.md` and `SAFETY.md`. It reads them from
  `ReleaseCopyCheckTest.BANNED` (add a phrase there, and the docs are checked too; an entry it can't parse fails the gate)
  and the §1.6 words from `docs/LISTING.md` §1.6 (copy blocks only). Placeholders, `ALLOW_AI_CLAIMS`, `KNOWN_PENDING` and
  quoting work as in the French gate, with `<!-- en-copy: quoted -->` as the marker. `--self-test` checks the checker.

## Docs: release notes
- `scripts/check-release-notes.sh` reads the Range line of `docs/qa/RELEASE-NOTES-NEXT.md` (``main at `<sha>` ``) and lists
  every PR merged to `origin/main` after that sha: first-parent commits whose subject is `Merge pull request #N from …`
  or a squash merge ending in `(#N)`. It exits 1 and prints each PR that has no `[#N]:` link ref in the file, and exits
  2 if the file, the Range line, the sha or the ref is missing or unknown to git. A Range sha that isn't an ancestor of
  main only warns. Local git only: `--ref HEAD` (or `RELEASE_NOTES_REF`) checks another ref, and `--fetch` runs
  `git fetch` first (off by default). `--self-test` checks the checker in a throwaway repo.
- `--full` checks the other end: every PR on main's first-parent line from a start point up to and including the Range
  sha needs a `[#N]:` ref. The start point (printed on every run) is `--since REV` if given, else the latest tag
  reachable from the Range sha, else `REV` from the Range line's `` `git log REV..` ``, else the root commit.
  `--both` runs both checks with one combined RESULT; exit codes stay 0 / 1 / 2.
- A PR left out on purpose goes in a `<!-- notes-skip: #57 #61 -->` comment in the notes file (or `--skip 57`). Exempt
  PRs are printed on their own `exempt` line and counted apart, in both modes.
- In `verify.sh` it runs as `--both` and is **report only**: main moves past the Range sha with every merge, so notes
  that lag show ⚠️ in the summary and never fail verify (only its self-test failing does). The `full:` part only changes
  when the notes do, so ⚠️ there means a real gap. CI runs the self-test only (shallow checkout).
- When QA catches the notes up, run it before moving the Range line (every PR it lists needs its entry and link ref),
  then run `--full` after: it must pass.

## Secrets: never commit
No keystores, signing configs with passwords, API keys, tokens, `.env`, `google-services.json`, or model weights (`*.gguf`).
They are in `.gitignore`; if you add a new kind of secret file, add it there too. Release signing uses CI secrets only; see [RELEASE-SIGNING.md](RELEASE-SIGNING.md).

## Code from the desktop project
Do not copy git history, explicit content, or secrets from the desktop avatar repo. Any borrowed code must be
reviewed, copied as fresh files, SFW, and noted in the PR description (and in LICENSE-NOTES.md if third-party).

## Content rating: PG-13
Flirty at most, **never explicit**. This applies to prompts, persona text, art, voice lines, store copy and test fixtures.
Read [CONTENT_POLICY.md](CONTENT_POLICY.md) before touching persona, chat or art.

## Code style
Kotlin official style; Compose for UI; coroutines for async; no new third-party dependencies without noting them in the PR
(and in LICENSE-NOTES.md). Add unit tests for logic (argument parsing, tool behaviour, prompt building).

## Lint and formatting
`scripts/verify.sh` runs `assembleDebug test spotlessCheck lintDebug :app:lintPlayDebug` (with `--continue`, so you see every failure at once) and
reports **Android Lint** and **Format** as separate rows. `scripts/verify.sh --fast` skips lint for quick inner-loop checks;
run the full script before opening a PR.

Run them by hand (always `source /workspace/companion/env.sh` first and keep `--max-workers=2` on the shared box):

```bash
flock /workspace/companion/.verify.lock ./gradlew --no-daemon --max-workers=2 lintDebug                 # all modules; or :actions:lintDebug for one
flock /workspace/companion/.verify.lock ./gradlew --no-daemon --max-workers=2 spotlessCheck             # ktlint 1.5.0 over **/*.kt and **/*.gradle.kts
flock /workspace/companion/.verify.lock ./gradlew --no-daemon --max-workers=2 spotlessApply             # auto-fix formatting
```

Reports: `<module>/build/reports/lint-results-debug.html`, for :app `lint-results-playDebug.html` (under verify.sh: `.verify-build/<module>/reports/…`).

**Policy** (shared in the root `build.gradle.kts`, `companionDefaults()`, applied to every Android module):
`abortOnError = true`, `warningsAsErrors = false`, `checkReleaseBuilds = true`, `baseline = lint-baseline.xml`, and lint runs
against targetSdk 36 in library modules too (otherwise lint assumes minSdk 26 and skips Android 12+/13+ checks).
These are promoted to **errors**: `MissingPermission`, `ScheduleExactAlarm`, `ExactAlarm`, `NotificationPermission`,
`UnspecifiedRegisterReceiverFlag`, `ExportedReceiver`, `ExportedService`, `UnsafeImplicitIntentLaunch`,
`QueryAllPackagesPermission`, `InlinedApi`, `NewApi`. Disabled: `GradleDependency`, `AndroidGradlePluginVersion`,
`NewerVersionAvailable` (network-dependent "newer version" nags; dependency bumps are a Lead decision).

Formatting rules live in `.editorconfig` (ktlint_official, 140 cols, `@Composable` functions may be PascalCase).
Keep formatting-only changes in their own commit (`style: spotlessApply …`) so reviews stay readable.

### Baselines
Each Android module has a committed `lint-baseline.xml` (empty `<issues>` if the module is clean; lint fails if the file is
missing). Pre-existing findings live there so the gate can be strict on new code. To regenerate after **fixing** something:

```bash
flock /workspace/companion/.verify.lock ./gradlew --no-daemon --max-workers=2 :<module>:updateLintBaseline
git diff <module>/lint-baseline.xml   # must only REMOVE entries
```

The baseline must only shrink. Adding entries to hide a new finding defeats the gate: fix it, or use a targeted
`@SuppressLint("Id")`/`tools:ignore` with a comment explaining why, and call it out in the PR. A PR that grows a baseline needs
the Lead's explicit OK.

## Troubleshooting

- **`Unresolved reference` after a killed build.** If a Gradle run died mid-compile (out of memory, or killed), the next
  run can fail with Kotlin `e: ... Unresolved reference ...` on code that is fine: the Kotlin incremental cache is stale.
  `scripts/verify.sh` spots this (failed run plus `Unresolved reference` in its log) and prints a hint, on stderr and in
  the summary/`--out` file. Re-run once with incremental compilation off; extra args after the options go to Gradle:

  ```bash
  scripts/verify.sh --no-build-cache -Pkotlin.incremental=false
  ```

  It isn't on by default because it recompiles every module from scratch (slower, more memory). If the error is still
  there with `-Pkotlin.incremental=false`, the hint says so: it's a real compile error.
