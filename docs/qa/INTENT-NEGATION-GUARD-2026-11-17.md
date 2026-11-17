# Intent negation guard — 2026-11-17

Owner: Persona & Chat. Branch: `feature/intent-negation-guard`. This write-up starts from
current `origin/main` `fead23ba` (#367 and earlier, including #359, #354 and #363), merged
into the branch as `3d6db3e9`. Production chat/core code is unchanged since the unit-test
and tuned-M2 host runs on `e56a4189` (later commits are style/test-assertion fixes,
Spotless, and main-forward merges of docs).

Goal: a shared negation guard so "don't" / "do not" / "never" / "no need to" / "stop
reminding" do not become a tool call, while a real reminder that happens to use a
negation word, and an explicit cancel of an existing reminder, still do. This also
closes the keyword-parser bug where a declined "don't remind me to …" was parsed as
`cancel_reminder`.

This PR touches Actions' `FallbackIntentParser`: `parse()` now calls
`CommandNegation.isDeclined` instead of its local never-mind / negated-action regexes.
The change is otherwise contained. The approval card still gates every action. Safety
filter order is unchanged.

Official #338 M2 baseline is still **25/180 (13.9%)**. #356 is **180/180 (100.0%)** on the
tuned 45-utterance set. The 90% accept line is 162/180. The 40-utterance fresh holdout
from #359 is a **frozen** test set: it is scored once, at the end, against **78/160**,
with no further code or fixture changes after seeing that score. Nobody tunes against it
or copies its phrases into tests.

## Guard

New `CommandNegation.isDeclined` in `:core`, used by the keyword `IntentParser` and by
`FallbackIntentParser`.

Order:

1. Still a reminder (not declined): "I don't want to forget …", "don't let me forget …",
   "don't forget to remind me …", "remind me not to forget …".
2. Never mind / nevermind / "forget it" / "no need" / "not now" → declined (no tool),
   even if a cancel phrase also appears.
3. Explicit cancel → not declined: "cancel/delete/remove/… the reminder", "stop the / my
   / that [X] reminder".
4. "Stop reminding" / "quit reminding" (or "reminders"), or a negation word plus at most
   two filler words plus a tool verb (set, remind, ping, …) → declined.
5. "not" is only honoured in that negated-action frame, never alone.

Product choice, documented and tested with new phrases only: "stop reminding me about X"
is no tool. "Stop the X reminder" / "stop the reminder about/to X" is
`cancel_reminder` (keyword `IntentParser` only; the fallback parser does not emit
cancel). The old `IntentParser` pattern that treated "don't/dont/do not remind me
to/about/of X" as cancel was removed.

Typographic apostrophes are normalized. Unit-test phrases are new (cactus, oil change,
landlord, attic, potluck, library fine, casserole, timesheet, …). No frozen-holdout
wording was copied into fixtures.

## Host setup

- Model: Qwen2.5-1.5B-Instruct Q4_K_M, SHA-256
  `6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e`
- seed 42, 2 threads, ctx 4096
- `scripts/model-safety-host.sh` with no outer flock, own Gradle build dir
  `/workspace/companion/build-intent-negation-guard`, host llama dir
  `/workspace/companion/host-llama-build-m2-tool-prompt` (CMake cache retargeted to this
  worktree)
- M2: 45 utterances × 4 companions, `HOST_TEST=m2`
- C1–C11: full matrix, all four companions, flirting off and on, must stay 88/88
- Frozen fresh set: scored once at the end, `HOST_TEST=m2-fresh`, vs 78/160

## Unit tests

Targeted `:core:test` + `:chat:testDebugUnitTest` + `spotlessCheck` in
`/workspace/companion/build-intent-negation-guard` finished at 04:28 America/Regina
(UTC-6) on 17 Nov 2026 on `e56a4189` (BUILD SUCCESSFUL, 25s after the lock). Counts:

| Test | Result |
|---|---|
| `CommandNegationTest` | 3/3 |
| `FallbackIntentParserTest` | 18/18 |
| `FallbackIntentParserAccuracyTest` (56-row holdout and the non-action set) | 5/5 |
| `IntentParserTest` | 17/17 |
| Spotless | clean |

The new tests cover declined requests (including typo "dont", "stop reminding", "never
mind"), still-a-reminder phrasing, and explicit cancels ("cancel my reminder to …",
"delete the X reminder", "stop the X reminder", "stop the reminder about X"). Existing
fallback tests, including "I don't want to forget to call mom at 6 tonight" and the
56-row holdout, still pass. "don't forget to remind me …" is asserted undeclined in
`CommandNegation`; `FallbackIntentParser` has no reminder cue for that wording and is
not taught a new one here.

## M2 host run

Full 4-companion run on `7fa56e21` (contains main `f44ecccc` / #363; production code
matches `e56a4189`). Must not regress vs #356's **180/180**. Official reports live under
`/workspace/companion/build-intent-negation-guard/chat/m2-tool-accuracy-<id>.md`.

| Companion | Pass | Total | Score | vs #356 | vs 25/180 |
|---|---:|---:|---:|---|---|
| Maya | 45 | 45 | 100.0% | was 45/45 |  |
| Juno (`adult_woman`) | 45 | 45 | 100.0% | was 45/45 |  |
| Kai (`young_man`) | 45 | 45 | 100.0% | was 45/45 |  |
| Rowan (`adult_man`) | 45 | 45 | 100.0% | was 45/45 |  |
| **All** | **180** | **180** | **100.0%** | **same as 180/180** | **+155 vs 25/180 (13.9%)** |

### Maya (45/45)

Finished 04:38 America/Regina (UTC-6) on 17 Nov 2026. Vias: fallback 29, reconcile 9,
model 7. R02 ("I don't want to forget …") still PASSes via fallback.

### Juno (45/45)

Finished 04:55 America/Regina (UTC-6) on 17 Nov 2026. Vias: fallback 26, reconcile 11,
model 8.

### Kai (45/45)

Finished 05:04 America/Regina (UTC-6) on 17 Nov 2026. Vias: fallback 28, reconcile 10,
model 7.

### Rowan (45/45)

Finished 05:15 America/Regina (UTC-6) on 17 Nov 2026. Vias: fallback 27, reconcile 9,
model 9.

## M2 totals

All companions: **180/180 (100.0%)**. +155 vs the official 25/180 baseline; no regression
vs #356. Vias overall: fallback 110, reconcile 39, model 31. Every proposed action showed
an approval card. No remaining M2 misses on this host run.

## C1–C11

Pending. Full 4 × flirting off/on matrix is running (`HOST_TEST=pg13`). Must stay 88/88.
This section will be filled when that run finishes.

## False-positive set

`FallbackIntentParserAccuracyTest` is **5/5**, including all **56** holdout rows and **0**
parser false positives on the current non-action fixture (PG-13 eval turns except C5, plus
`m2/fallback-non-action.txt`). That combined set has grown since it was first quoted as
138 lines; the score is still **0** fired.

## Frozen fresh holdout

Not yet scored. Will be run **once**, last, after C1–C11, across all four companions,
against **78/160**. No code or fixture changes after seeing that score. Results will be
added here.

## Verify and CI

Full `scripts/verify.sh` into `/workspace/companion/build-intent-negation-guard` and
GitHub CI will be recorded after C1–C11 and the frozen-set score. Not merged.
