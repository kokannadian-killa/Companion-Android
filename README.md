# KOKompanion (working name)

A paid, **PG-13** Android companion app: a friendly animated avatar you can chat with who also
does real things on your phone: reminders, alarms, timers, calendar events, notes and opening apps.
It is a commercial spin-off of Ko's desktop avatar project, rebuilt from scratch for Android.

> Working name **KOKompanion** (pending a trademark agent's clearance) and package id
> `com.kokannadian.companion` are still **placeholders**. The package id, store listing and price
> remain TBD by Ko; where each decision is set in code (one line each) is in
> [docs/store/KO-DECISION-HOOKS.md](docs/store/KO-DECISION-HOOKS.md). If the agent advises against KOKompanion, the fallbacks are Rascalette, then
> Glintkin, then Fizzimp ([docs/KO-DECISIONS.md](docs/KO-DECISIONS.md) C2;
> [docs/TRADEMARK-AGENT-BRIEF-KOKOMPANION.md](docs/TRADEMARK-AGENT-BRIEF-KOKOMPANION.md)).

Content rating: flirty at most, never explicit. See [docs/CONTENT_POLICY.md](docs/CONTENT_POLICY.md).

## Modules

| Module | What lives there |
|---|---|
| `:app` | Single-activity Compose shell, wiring, UI screens |
| `:core` | Pure-Kotlin shared contracts: `CompanionTool`/`ToolResult`/`ToolRegistry`, `LlmBackend`, voice, licensing, `AvatarState` |
| `:actions` | On-device action tools (AlarmClock intents, AlarmManager + notifications, CalendarContract, notes, app launch) |
| `:chat` | Persona, chat engine, LLM backends (on-device small quantized model planned) |
| `:voice` | TTS / STT implementations |
| `:avatar` | Animated SFW avatar rendering (Compose) |
| `:licensing` | Purchase / licence check |
| `design/assets` | Source art (Git LFS) |

Feature modules depend only on `:core`, never on each other; `:app` wires them together.
The tool contract is documented in [docs/TOOLS.md](docs/TOOLS.md).

## Build

Shared workspace: `scripts/build-here.sh` pulls the shipped sprites, builds and runs unit tests under the team lock,
then prints the APK paths and checksums. See [build and install instructions](docs/INSTALL.md) for the self-contained
toolchain, headless emulator smoke test and USB/Wi-Fi phone install.

Requirements: JDK 17, Android SDK with `platforms;android-36` (`compileSdk = 36`). No `buildToolsVersion` is set, so AGP 8.7.3 uses its own default build tools; CI installs `build-tools;35.0.0` (`.github/workflows/android.yml`).

```bash
# On the shared build box: every Gradle run holds the lock; start only when companion_disk_ok passes and MemAvailable >= 4 GB
# (docs/CONTRIBUTING.md, "Worktrees on the shared build box"). Or run scripts/verify.sh, which takes the lock itself.
source /workspace/companion/env.sh && companion_disk_ok && scripts/verify.sh --mem-check &&
  flock /workspace/companion/.verify.lock env COMPANION_BUILD_DIR=/workspace/companion/build-<you> \
  ./gradlew --no-daemon --max-workers=2 assembleDebug test
# APK: $COMPANION_BUILD_DIR/app/outputs/apk/play/debug/app-play-debug.apk (play flavor; direct: apk/direct/debug/)
# (without COMPANION_BUILD_DIR: app/build/outputs/apk/play/debug/app-play-debug.apk)
```

Install on a device: `adb install -r app-play-debug.apk`. CI builds every PR (see `.github/workflows/android.yml`)
and uploads the debug APK as an artifact.

## Docs

- [docs/PLAN.md](docs/PLAN.md): milestones and owners
- [docs/KO-DECISIONS.md](docs/KO-DECISIONS.md): every open decision waiting for Ko, on one page
- [docs/KO-OPEN-DECISIONS.md](docs/KO-OPEN-DECISIONS.md): short index of decisions only Ko can make, with the current recommendation and a link to the source
- [docs/store/LAUNCH-READINESS.md](docs/store/LAUNCH-READINESS.md): one-page Play submission checklist (done, missing, pending Ko)
- [docs/NAME-TRADEMARK-PRESCREEN-KOKOMPANION.md](docs/NAME-TRADEMARK-PRESCREEN-KOKOMPANION.md): Nov 9 knockout pre-screen for KOKompanion (provisional high)
- [docs/TRADEMARK-AGENT-BRIEF-KOKOMPANION.md](docs/TRADEMARK-AGENT-BRIEF-KOKOMPANION.md): handoff brief for a Canadian trademark agent (nothing filed or contacted)
- [docs/REQUIREMENTS-TRACE.md](docs/REQUIREMENTS-TRACE.md): each of Ko's must-haves traced to its source, code, tests and open gaps
- [docs/PLAY-CONSOLE-RUNBOOK.md](docs/PLAY-CONSOLE-RUNBOOK.md): click-by-click Play Console checklist for the day the developer account is opened
- [docs/RELEASE-SIGNING.md](docs/RELEASE-SIGNING.md): upload key, GitHub secrets, and how to sign a release APK/AAB
- [docs/CONTRIBUTING.md](docs/CONTRIBUTING.md): branches, PRs, build etiquette
- [docs/TOOLS.md](docs/TOOLS.md): the chat → action tool contract
- [docs/CONTENT_POLICY.md](docs/CONTENT_POLICY.md): PG-13 persona rules
- [LICENSE-NOTES.md](LICENSE-NOTES.md): third-party licences
