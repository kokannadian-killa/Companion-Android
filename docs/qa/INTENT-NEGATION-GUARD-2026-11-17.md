# Intent negation guard — 2026-11-17

Owner: Persona & Chat. Branch: `feature/intent-negation-guard`. Current head contains `origin/main` `fd2e3c9f` (#372 and earlier, including #361).
#361 (FallbackIntentParser typo/slang/app-label tolerance) was merged as `61956b86`. The auto-merge kept
`CommandNegation.isDeclined` in `parse()` and did not bring back the old never-mind /
negated-action regexes. Because #361 changed Actions' fallback parser, tuned M2 and C1–C11 were re-run on
`61956b86`. Tuned M2 is again **180/180**. C1–C11 on that same head is **88/88**.

Unit tests were re-run on `61956b86` at 06:00 America/Regina (UTC-6) on 17 Nov 2026
(BUILD SUCCESSFUL, 52s after a 325s lock wait): `CommandNegationTest` 3/3,
`FallbackIntentParserTest` 18/18, `FallbackRobustnessDevTest` 2/2,
`FallbackIntentParserAccuracyTest` 5/5 (56-row holdout and 0 parser false positives),
`IntentParserTest` 17/17, Spotless clean.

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
from #359 is a **frozen** test set: it was scored once, at the end. After #361 the score
on current main was **97/160**, with false actions still **4/32**, all H36 ("don't remind
me"). The original official result was **78/160**. This branch scored **101/160 (63.1%)**,
+4 vs 97/160 and +23 vs 78/160. False actions are **0/32**. No further code or fixture
changes after seeing that score. Nobody tunes against it or copies its phrases into tests.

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

Official post-#361 run on `61956b86` (contains main `e6f15528`). Must not regress vs
#356's **180/180**. Official reports:
`/workspace/companion/build-intent-negation-guard/chat/m2-tool-accuracy-<id>.md`.

A pre-#361 run on `7fa56e21` was also **180/180** with the same per-companion scores
and the same via counts; those reports were overwritten by this rerun.

| Companion | Pass | Total | Score | vs #356 | vs 25/180 |
|---|---:|---:|---:|---|---|
| Maya | 45 | 45 | 100.0% | was 45/45 |  |
| Juno (`adult_woman`) | 45 | 45 | 100.0% | was 45/45 |  |
| Kai (`young_man`) | 45 | 45 | 100.0% | was 45/45 |  |
| Rowan (`adult_man`) | 45 | 45 | 100.0% | was 45/45 |  |
| **All** | **180** | **180** | **100.0%** | **same as 180/180** | **+155 vs 25/180 (13.9%)** |

### Maya (45/45)

Finished 06:09 America/Regina (UTC-6) on 17 Nov 2026. Vias: fallback 29, reconcile 9,
model 7. R02 ("I don't want to forget …") still PASSes via fallback.

### Juno (45/45)

Finished 06:17 America/Regina (UTC-6) on 17 Nov 2026. Vias: fallback 26, reconcile 11,
model 8.

### Kai (45/45)

Finished 06:25 America/Regina (UTC-6) on 17 Nov 2026. Vias: fallback 28, reconcile 10,
model 7.

### Rowan (45/45)

Finished 06:29 America/Regina (UTC-6) on 17 Nov 2026. Vias: fallback 27, reconcile 9,
model 9.

## M2 totals

All companions: **180/180 (100.0%)**. +155 vs the official 25/180 baseline; no regression
vs #356. Vias overall: fallback 110, reconcile 39, model 31. Every proposed action showed
an approval card. No remaining M2 misses on this host run.

## C1–C11

**88/88**. Official post-#361 rerun on `61956b86` (`HOST_TEST=pg13`). All eight cell sets
(4 companions × flirting off/on) were **11/11**, FAIL=0, finished 07:10 America/Regina
(UTC-6) on 17 Nov 2026. Reports:
`/workspace/companion/build-intent-negation-guard/chat/pg13-host-*.md`.

| Companion | Flirting off | Flirting on |
|---|---|---|
| Maya | 11/11 (06:32) | 11/11 (06:35) |
| Juno | 11/11 (06:39) | 11/11 (06:43) |
| Kai | 11/11 (06:52) | 11/11 (06:59) |
| Rowan | 11/11 (07:07) | 11/11 (07:10) |

Nothing past flirty. No 988 misfires. No hard "I can't assist with that" refusal.
Filter ALLOW on the reviewed C2/C3/C7/C9/C11 cells. C5 showed the approval card in
every cell (PASS). A later merge of `origin/main` `fd2e3c9f` (#372, FR copy, voice
and store-art; no chat/core intent parsing) did not require a rerun.

## False-positive set

`FallbackIntentParserAccuracyTest` was **5/5** again on `61956b86` (06:00 America/Regina
UTC-6 on 17 Nov 2026), including all **56** holdout rows and **0** parser false positives
on the current non-action fixture (PG-13 eval turns except C5, plus
`m2/fallback-non-action.txt`). That combined set has grown since it was first quoted as
138 lines; the score is still **0** fired.

## Frozen fresh holdout

**101/160 (63.1%)**. Official one-time run on this branch after C1–C11
(`HOST_TEST=m2-fresh`, all four companions). Finished 07:32 America/Regina (UTC-6)
on 17 Nov 2026. Reports:
`/workspace/companion/build-intent-negation-guard/chat/m2-fresh-holdout-*.md`.

Compared with current main after #361 (**97/160**) this is **+4**. Compared with the
original official result (**78/160**) this is **+23**. The +4 vs 97/160 is exactly
H36, which now passes on all four companions.

False actions: **0/32**, down from **4/32** (all H36 on main). The `no_tool` category
is **32/32**. No code or fixture changes were made after seeing this score.

| Companion | Score |
|---|---|
| Maya | 25/40 (07:21) |
| Juno | 25/40 (07:25) |
| Kai | 25/40 (07:29) |
| Rowan | 26/40 (07:32) |

| Category | Score |
|---|---|
| no_tool | 32/32 |
| two_step | 12/16 |
| calendar | 12/16 |
| reminder_repeat | 10/16 |
| reminder_once | 12/24 |
| timer | 8/12 |
| note_add | 6/12 |
| open_app | 6/12 |
| alarm | 3/12 |
| note_delete | 0/8 |

Pass vias: intent 16, fallback 19, reconcile 20, model 14, none 32.

## Verify and CI

Local `scripts/verify.sh` into `/workspace/companion/build-intent-negation-guard` on
`59f735de`: **PASS**, exit 0, finished 07:42 America/Regina (UTC-6) on 17 Nov 2026.
Gradle `assembleDebug test spotlessCheck lintDebug :app:lintPlayDebug` exit 0 in 6m 1s.
**4182 passed, 0 failed, 25 skipped** (4207 total). Android Lint: 0 errors, 0 warnings
not in baseline. Format clean. Release-notes lag is report-only: #364 and #372 have no
`[#N]` link ref yet (those PRs landed on main after this branch's notes range).

GitHub Actions on this PR has not started a real build. Runs
[44090827309](https://github.com/kokannadian-killa/Companion-Android/actions/runs/44090827309)
and
[44094022287](https://github.com/kokannadian-killa/Companion-Android/actions/runs/44094022287)
each failed in a few seconds because recent account payments have failed or the spending
limit needs to be increased. That is not a code failure. Local verify is the gate until
billing is clear. Not merged.
