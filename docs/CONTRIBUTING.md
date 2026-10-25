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
COMPANION_BUILD_DIR=/workspace/companion/build-<team> ./gradlew --max-workers=2 assembleDebug test
```
- Always use **your own build dir** (`COMPANION_BUILD_DIR`) and **`--max-workers=2`** (and `-j 2` / `NINJA_JOBS=2` for anything native).
- Only kill processes you started. Stop if free disk drops below 8 GB (`companion_disk_ok` in env.sh).
- Never write under `/workspace/lillith` or `/workspace/lifecraft` (the JDK there is used read-only).

## Secrets: never commit
No keystores, signing configs with passwords, API keys, tokens, `.env`, `google-services.json`, or model weights (`*.gguf`).
They are in `.gitignore`; if you add a new kind of secret file, add it there too. Release signing uses CI secrets only.

## Code from the desktop project
Do not copy git history, explicit content, or secrets from the desktop avatar repo. Any borrowed code must be
reviewed, copied as fresh files, SFW, and noted in the PR description (and in LICENSE-NOTES.md if third-party).

## Content rating: PG-13
Flirty at most, **never explicit**. This applies to prompts, persona text, art, voice lines, store copy and test fixtures.
Read [CONTENT_POLICY.md](CONTENT_POLICY.md) before touching persona, chat or art.

## Code style
Kotlin official style; Compose for UI; coroutines for async; no new third-party dependencies without noting them in the PR
(and in LICENSE-NOTES.md). Add unit tests for logic (argument parsing, tool behaviour, prompt building).
