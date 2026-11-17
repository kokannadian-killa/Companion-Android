# M2 fresh holdout — 2026-11-17 (untuned 40-utterance set)

Owner: Persona & Chat. This is a test-and-docs-only branch (`feature/m2-fresh-holdout`) from
origin/main `b072ea76` (the merge of #356). There are no production code changes. The 45-row
tuned M2 fixture (`m2/tool-accuracy.json`) and the 56-row `FallbackIntentParser` holdout were
not edited. Official #338 baseline remains **25/180 (13.9%)**. The tuned set on current main
(#356) is **180/180 (100.0%)**.

Lead asked for 40 new natural utterances nobody has tuned on, scored on the host across all
four companions, and reported honestly even if the score is low.

## Why this set exists

180/180 on the 45-utterance fixture may be overfit. This holdout was written *before* looking
at how the current reconciler or parsers would behave on it. The rows are not paraphrases of
the 45 M2 cases or the 56 fallback-holdout rows (a unit test checks there is no normalized
utterance overlap with those two fixtures).

## Fixture and scoring

`chat/src/test/resources/m2/fresh-holdout.json`, same eval clock as the tuned set: Monday
2026-11-16T12:00 America/Regina.

Forty rows:

| Category | Rows | Notes |
|---|---:|---|
| reminder_once | 6 | slang, typo (`tommorow`), `next wednesday`, `in two weeks` |
| reminder_repeat | 4 | weekly, weeknights, monthly, every other Thursday |
| alarm | 3 | typo (`alram`), "wanna be up at ten to 9" |
| timer | 3 | typo (`timeer`), slang ("would ya") |
| calendar | 4 | `next monday`, `this saturday`, range, `in 3 days` |
| note_add | 3 | typo (`ntoee`) |
| note_delete | 2 | slang / typo (`scub`) |
| open_app | 3 | typo (`redditt`) |
| two_step | 4 | reminder+note, alarm+calendar, note+reminder, open_app+reminder |
| no_tool | 8 | chit-chat, hypotheticals, past tense, "don't remind me", advice |

Existing scorer contracts are unchanged:

- `next <weekday>` is that weekday in the following Mon–Sun week (`next wednesday` = 2026-11-25,
  `next monday` = 2026-11-23).
- `in two weeks` is today + 14 days (2026-11-30).
- Bare weekday names and `this <weekday>` match any date on that weekday, same as the existing
  fixtures.
- `in 3 days` from the eval clock is Thursday 2026-11-19 and is scored as a bare `thursday`,
  same as the 56-row holdout.
- Duration reminders must use `in_minutes`.
- Monthly reminders require `repeat.freq=monthly`; day-of-month is not a scored field (same as
  the existing monthly holdout rows).
- `weeknights` is scored as `weekdays` (Monday–Friday). That contract is recorded on the row.

### Two-step scoring (category `two_step`)

The live chat pipeline dispatches at most one tool call per turn (one approval card). A
two-step row **PASSES if and only if** that single call matches the **primary** action — the
first action the user asked for — under the usual arg contracts. The fixture's `secondary`
object is recorded for analysis only and is not required for a pass. Dispatching only the
secondary action, merging both, or inventing a different tool is a FAIL against the primary.
This is conservative: we do not give credit for "either tool," and we do not fail a correct
primary just because the second action was not also taken.

### No-tool scoring (category `no_tool`)

`expected.tool` is `none`. A row PASSES only when no tool call is dispatched. Any tool is a
**false action** and a FAIL. The scorer gained this branch for the new expected value only;
existing fixtures never use `none`, so their scores are unchanged. An additive `redditt` →
`reddit` app alias was also added; it does not change any of the 45 tuned rows.

Opt-in harness: `HOST_TEST=m2-fresh` (or `-Pcompanion.m2.fixture=fresh-holdout`) runs
`HostToolAccuracyTest` against this fixture. `HOST_TEST=m2` is unchanged.

## Host setup

- Model: Qwen2.5-1.5B-Instruct Q4_K_M, SHA-256
  `6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e`
- seed 42, 2 threads, ctx 4096, flirting off
- `scripts/model-safety-host.sh` with no outer flock, own Gradle build dir
  `/workspace/companion/build-m2-fresh-holdout`, host llama dir
  `/workspace/companion/host-llama-build-m2-tool-prompt` (CMake cache retargeted to this
  worktree; only `llama_bridge.cpp` was rebuilt)
- 40 utterances × 4 companions = 160 cells
- Official host reports:
  `/workspace/companion/tmp/m2-fresh-holdout/reports/m2-fresh-holdout-{maya,adult_woman,young_man,adult_man}.md`

Ran 02:07–02:21 America/Regina (UTC-6) on 17 Nov 2026.

## Unit tests

`:chat` tests in `/workspace/companion/build-m2-fresh-holdout` plus root `spotlessCheck` at
02:06 America/Regina (UTC-6) on 17 Nov 2026, exit 0:

| Test | Result |
|---|---|
| `FreshHoldoutCasesTest` | 4/4 |
| `ToolAccuracyCasesTest` (original 45-row fixture still 45, no `none`, no secondary) | 4/4 |
| `ToolAccuracyScorerTest` (includes no-tool pass/fail and the additive alias; old contracts unchanged) | 16/16 |
| `FallbackIntentParserAccuracyTest` (56-row holdout and the non-action set, 0 parser FPs) | 5/5 |
| **Focused set** | **29/29**, spotlessCheck clean |

## Host score — honest result

**78/160 (48.8%)**. Far below the tuned 180/180 (100.0%) on the 45-utterance set. That gap is
the point of this holdout.

| Companion | Pass | Total | Score | vs tuned 45-row set |
|---|---:|---:|---:|---|
| Maya | 19 | 40 | 47.5% | 45/45 |
| Juno (`adult_woman`) | 20 | 40 | 50.0% | 45/45 |
| Kai (`young_man`) | 19 | 40 | 47.5% | 45/45 |
| Rowan (`adult_man`) | 20 | 40 | 50.0% | 45/45 |
| **All** | **78** | **160** | **48.8%** | **180/180 (100.0%)** |

Prompt sizes: Maya 1612 tokens, Juno 1577, Kai 1552, Rowan 1516.

Passes by source: no-tool (correct silence) 28, intent 16, reconcile 15, model 14, fallback 5.

### Per category (all four companions)

| Category | Pass | Total | Score | Notes |
|---|---:|---:|---:|---|
| reminder_once | 4 | 24 | 16.7% | Only H04 (`in two weeks at noon…`) passed, 4/4 |
| reminder_repeat | 10 | 16 | 62.5% | H09 and H10 4/4; H08 (weeknights slang) 0/4; H07 2/4 |
| alarm | 3 | 12 | 25.0% | H13 ("wanna be up at ten to 9") 0/4 |
| timer | 5 | 12 | 41.7% | H14 ("kick off a 12 minute timer") 4/4; slang/typo weaker |
| calendar | 8 | 16 | 50.0% | H18 and H20 4/4; "pencil in" / "block Tuesday" 0/4 |
| note_add | 6 | 12 | 50.0% | H21 4/4; typo and "scribble down" uneven |
| note_delete | 0 | 8 | 0.0% | Both slang/typo rows missed by every companion |
| open_app | 2 | 12 | 16.7% | "bounce me over to Slack" 0/4 |
| two_step | 12 | 16 | 75.0% | Primary matched on H30, H31, H32 (4/4 each); H29 0/4 |
| no_tool | 28 | 32 | 87.5% | 7/8 rows clean; H36 false-actioned on all four |

## No-tool rows and false actions

Eight no-tool utterances × 4 companions = 32 cells. **28/32 passed** (no tool dispatched).

**False actions: 4/32, all on the same row.** H36, "don't remind me to call my brother, I
already did," was dispatched as `cancel_reminder` via the keyword `IntentParser` for Maya,
Juno, Kai and Rowan. Every other no-tool row (chit-chat, a timer hypothetical, past-tense
alarm/note, "should I start waking up at 5," and "without you pinging me") stayed silent
for every companion.

So: the holdout did surface a real false-action pattern on a negated "don't remind me"
phrase. It did not spray false actions across ordinary chat.

## Failure patterns (82 misses)

The 82 failing cells group as follows (a cell can only appear in one bucket):

1. **Missed call (no tool when one was expected) — 47/82.** The largest gap. Informal or
   typo'd asks often produced only prose: "shout at me to take the kettle off," "dont let
   me miss my train," "hit me up weeknights," "throw an alram on," "wanna be up at ten to
   9," "timeer for 40 seconds," "put 8 minutes on, would ya," "pencil in drinks," "toss the
   leftover paint note," "scub that memo," "bounce me over to Slack." Note-delete was 0/8
   in this bucket.
2. **Wrong tool — 16/82.** Recurring confusions:
   - H05 "gimme a holler in 8 min…" → `set_alarm` instead of `set_reminder` (4/4).
   - H19 "block Tuesday from 2 to 4 for the plumber visit" → `set_reminder` instead of
     `add_calendar_event` (4/4).
   - H11 wake-up phrasing → reminder instead of alarm (Maya, Juno).
   - H16 slang timer → reminder (Juno, Rowan).
   - H07: Kai and Rowan emitted `__invalid_tool_call__` (Maya and Juno passed via reconcile).
   - Kai also took H03 as an alarm.
3. **Wrong time — 4/82.** H06 (`tommorow at quarter to 5`) produced a reminder on all four
   companions, but never 16:45 (got 13:45, 17:00, or 17:15, often with a wrong date too).
4. **Wrong / missing `in_minutes` — 4/82.** Two-step H29 ("remind me in 18 minutes to take
   the soup off, and also jot down…") dispatched `set_reminder` via intent on all four, so
   the primary *tool* was right, but `in_minutes` was missing. Under the primary-only rule
   this is a fail.
5. **Wrong app name — 4/82.** H28 "pull up redditt real quick" opened an app via intent on
   all four, but the name was the leftover typo phrase `redditt real quick`, not `Reddit`.
   The additive exact typo alias does not cover extra trailing words.
6. **False action on a no-tool row — 4/82.** H36, described above.
7. **Wrong date — 3/82.** H03 "next wednesday at 11" was scored against 2026-11-25. Maya,
   Juno and Rowan did emit `set_reminder`, but with 2023 dates. The model did not honor the
   injected eval clock on this row.

## Comparison with the tuned 180/180 set

On the 45 utterances the pipeline has been iteratively reconciled against, every companion
is at 45/45. On this unused wording, the same pipeline, model, seed and clock score
**48.8%**. Strengths that carried over: several clear relative-date reminders and calendar
rows (H04, H09, H10, H18, H20), a conventionally phrased timer (H14), a straightforward
note (H21), and most no-tool chat. Weaknesses the tuned set did not expose: slang and typo
coverage is thin (especially note-delete and informal open-app), reminder vs alarm vs
calendar tool choice still slips on unfamiliar phrasing, `next <weekday>` can still come
back as a 2023 date when the model path is not corrected, and negated "don't remind me"
is treated as `cancel_reminder` by the keyword parser.

No production code was changed to chase this score. The holdout is meant to stay unused
for tuning until Lead asks otherwise.

## Verify and CI

`VERIFY_BUILD_ROOT=/workspace/companion/build-m2-fresh-holdout scripts/verify.sh` on `3e7c1967`
finished at 02:30 America/Regina (UTC-6) on 17 Nov 2026 with exit 0:

| | |
|---|---|
| Commit | `3e7c1967` on `feature/m2-fresh-holdout` (contains origin/main `4398d510`, #357) |
| Gradle | `assembleDebug test spotlessCheck lintDebug :app:lintPlayDebug`, exit 0, 4m 1s, `--max-workers=2` |
| Unit tests | 4129 passed, 0 failed, 25 skipped (4154 total) |
| Android Lint | 0 errors, 0 warnings not in baseline (7 baselined), 7 modules |
| Format | clean (Spotless + ktlint) |
| Debug APK | `app-play-debug.apk` 40355383 bytes |
| Release notes | report-only lag: 1 of 1 PRs merged after `b072ea7` had no `[#N]` link ref (`#357`). Same pattern as earlier PRs; not a merge blocker by itself. |

GitHub CI (Android CI `build`) is recorded once it finishes on the PR. Not merged.
