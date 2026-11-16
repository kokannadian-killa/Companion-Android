# Plan

Teams: **Android Actions**, **Persona & Chat**, **Art & Branding**, **Voice**, **Store & Licensing**, **QA & Release**.
The project lead is the only one who merges to `main`.

Target device: Ko's Android phone (sideloaded debug/test APKs until M4). On-device models must be small
(1.5B to 3B parameters, quantized, e.g. Qwen2.5-1.5B/3B-Instruct Q4).

## M0: Skeleton (lead) ✅
- Multi-module Kotlin + Compose project (`:app :core :actions :chat :voice :avatar :licensing`), minSdk 26, target/compile 35.
- `:core` tool contract (`CompanionTool`, `ToolResult`, `ToolRegistry`) + docs.
- CI builds `assembleDebug` and runs unit tests on PRs and `main`.
- **Accept:** `./gradlew assembleDebug test` passes locally and in CI; the APK launches to a chat screen with a placeholder avatar.

## M1: Actions MVP + first sideloadable test APK
Owner: **Android Actions** (lead integrates; Persona & Chat and Art & Branding contribute the minimum below).
- Real implementations of all six tools: `set_reminder` (AlarmManager exact alarm + notification channel,
  survives reboot via BOOT_COMPLETED), `set_alarm` and `start_timer` (AlarmClock intents), `add_calendar_event`
  (CalendarContract insert intent, or direct insert with permission), `create_note` (local Room/file store),
  `open_app` (PackageManager launcher lookup by label, fuzzy).
- Runtime permission flow driven by `ToolResult.needsPermission` (POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM, calendar).
- Confirmation dialog for tools with `requiresConfirmation = true` (now the default; enforced by `ToolRegistry`, see docs/TOOLS.md).
- Chat: a deterministic/keyword "intent parser" backend so typed requests like "remind me to call mum at 5pm" reach the tools before the LLM lands.
- Avatar: animated SFW placeholder sprite (idle + talking loop).
- **Accept (first test APK):** on Ko's phone, the sideloaded APK (1) chats, (2) sets a reminder from chat that **actually fires**
  as a notification at the right time (also with the app swiped away), (3) shows an animated SFW avatar. Each tool has unit tests
  for argument parsing; `docs/TEST_APK.md` lists the manual test steps. QA signs off on a checklist run.

## M2: Chat + persona wired to actions (intent → action tool layer)
Owner: **Persona & Chat**
- `LlmBackend` implementation on llama.cpp (JNI, arm64-v8a) running a 1.5B to 3B quantized instruct model; model downloaded on first run
  (never in the APK or repo), with checksum verification and a fallback to the keyword parser.
- Tool calling: tools' JSON schemas go into the prompt; model emits tool calls; `ToolRegistry.dispatch`; result fed back so the persona confirms in-voice.
- Persona prompt + guardrails per CONTENT_POLICY; a red-team prompt suite (≥ 50 cases) passes with zero explicit outputs.
- **Accept:** ≥ 90% of a 40-utterance natural-language test set triggers the right tool with correct args; first token < 2 s and
  ≥ 8 tok/s on Ko's phone with the default model; conversation memory survives app restart.

## M3: Voice + art/branding
Owners: **Voice**, **Art & Branding**
- Voice: push-to-talk STT (Android SpeechRecognizer, on-device where available) and TTS (Android TextToSpeech first; optional
  bundled voice later); avatar lip-sync driven by TTS events (`AvatarState.TALKING`).
- Art: final SFW character sprite sheets/rig (idle, listening, thinking, talking, happy, confused), app icon, splash, colour theme, typography.
- **Accept:** a full voice round trip ("set a timer for 10 minutes", spoken) works hands-free with the screen on; all states animate at ≥ 30 fps
  on Ko's phone; APK size increase from art ≤ 25 MB; all art reviewed against CONTENT_POLICY.

## M4: Licensing / store readiness + QA
Owners: **Store & Licensing**, **QA & Release**
- Store chosen by Ko; working name KOKompanion pending trademark clearance; final name, applicationId and price still to be locked. Licence check implementation (e.g. Play Billing one-time purchase / Play Integrity)
  behind `LicenseChecker`, with an offline grace period.
- Release signing via CI secrets or local env / `~/.gradle/gradle.properties` only (never committed); see [RELEASE-SIGNING.md](RELEASE-SIGNING.md). R8 minify on; privacy policy; data-safety form; content rating questionnaire (PG-13 / Teen).
- QA: test matrix (Android 8 to 15, at least 3 devices/emulators), permission-denied paths, Doze/battery-saver reminder delivery, crash-free smoke run.
- **Accept:** signed release AAB builds in CI; licence gate works for purchased/unpurchased/offline; all P0/P1 bugs closed; store listing drafted for Ko's approval.

## M5: Release candidate
Owner: **QA & Release** (lead merges and tags)
- Feature freeze; RC builds from a tagged `main`; changelog; final art/copy sign-off by Ko.
- **Accept:** RC passes the full regression checklist on Ko's phone plus the test matrix with no P0/P1; Ko approves submission.
  (The lead creates the GitHub release / store upload only after Ko's go-ahead.)
