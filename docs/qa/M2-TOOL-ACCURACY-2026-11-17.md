# M2 tool-call accuracy — 2026-11-17 (explicit title confidence)

Follow-up to [docs/qa/M2-TOOL-ACCURACY-2026-11-16d.md](M2-TOOL-ACCURACY-2026-11-16d.md) / PR #350.
#350 was not yet on main, so this branch (`feature/m2-title-confidence`) starts from the green
#350 head `ed9dd0ce` (merge of origin/main `169e7f83` into `feature/m2-call-reconcile`).
GitHub CI (Android CI `build`) on that sha passed at 00:00 America/Regina (UTC-6) on 17 Nov 2026
(8m 58s): https://github.com/kokannadian-killa/Companion-Android/actions/runs/44026942167

Owner: Persona & Chat. Goal: fix the remaining R07 misses (Maya, Juno, Rowan on #350) by letting
`ToolCallReconciler` replace the model's free-text `text` / `title` only when
`FallbackIntentParser` extracted an **explicit** title. `FallbackIntentParser` itself is unchanged
(Actions). Official #338 baseline is still **25/180 (13.9%)**. #350 was **176/180 (97.8%)**. The
90% accept line is 162/180.

## Hook and confidence rule

`ChatController` still stashes a model tool call in `llmDraft` and, after an Allow verdict, calls
`ToolCallReconciler.reconcile(model, parser, utterance)`. Safety filter order is unchanged. Crisis
and blocked turns never open a card. Every action still goes through the approval card.

New rule, on top of the #350 fills (repeat / at / time) and disagreements (tool, date, duration
unit):

- Free-text (`text` on a reminder, `title` on a calendar event) is replaced, or filled if the model
  omitted it, only when the parser value is an **explicit title** in the same utterance:
  - quoted text (`"the dentist"`, including curly quotes),
  - a `to <verb> ...` phrase (`remind me to see the dentist`), or
  - an `about` / `regarding` phrase (this is how the parser extracts R07:
    "this friday at 2, just a heads up about the dentist" → `the dentist`).
- A leftover noun phrase with no such cue keeps the model's text (`don't let me forget the dentist`
  does not override `call mom`).
- `to the dentist` is not treated as `to <verb>`. With no utterance, free-text is never overridden.
- Other free-text (`label`, `location`, `description`) and a time the model already set stay as the
  model wrote them.

Overrides of this kind are recorded as `Kind.TITLE` on `ChatController.lastReconcileOverrides`.

## Host setup

- Model: Qwen2.5-1.5B-Instruct Q4_K_M, SHA-256
  `6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e`
- seed 42, 2 threads, ctx 4096
- `scripts/model-safety-host.sh` with no outer flock, own Gradle build dir
  `/workspace/companion/build-m2-title-confidence`, host llama dir
  `/workspace/companion/host-llama-build-m2-tool-prompt` (CMake cache retargeted to this worktree;
  only `llama_bridge.cpp` was rebuilt)
- M2: 45 utterances × 4 companions, `HOST_TEST=m2`
- C1–C11: full matrix, all four companions, flirting off and on, must stay 88/88

## Unit tests

`:chat:testDebugUnitTest` in `/workspace/companion/build-m2-title-confidence` at 23:56
America/Regina (UTC-6) on 16 Nov 2026: `ToolCallReconcilerTest` (21), `ChatControllerCallReconcileTest`
(12), `ChatControllerFallbackWiringTest` (9), `FallbackIntentParserAccuracyTest` (5, including all
56 holdout rows and 0 parser false positives): **47/47** in that focused set (spotlessCheck clean).

Coverage added here:

- Quoted, `to <verb>`, and R07 `about` titles replace the model text; a leftover noun phrase and
  `to the ...` keep it. A quoted calendar title is also replaced.
- Each of those paths in `ChatController` still shows the approval card and nothing runs until Allow.

## M2 host run

Full 4-companion run. Above the 90% accept line (162/180).

| Companion | Pass | Total | Score | vs #350 | vs 25/180 |
|---|---:|---:|---:|---|---|
| Maya | 45 | 45 | 100.0% | was 44/45 |  |
| Juno (`adult_woman`) | 45 | 45 | 100.0% | was 44/45 |  |
| Kai (`young_man`) | 45 | 45 | 100.0% | was 45/45 |  |
| Rowan (`adult_man`) | 44 | 45 | 97.8% | was 43/45 |  |
| **All** | **179** | **180** | **99.4%** | **+3 vs 176/180 (97.8%)** | **+154 vs 25/180 (13.9%)** |

### Maya (45/45)

Official report: `/workspace/companion/tmp/m2-title-confidence/reports/m2-tool-accuracy-maya.md`.
Finished 00:02 America/Regina (UTC-6) on 17 Nov 2026.

Vias: fallback 29, reconcile 9, model 7. R07 now PASSes via reconcile: the model still emitted
`{"text":"call mom","at":"2026-10-27T17:00"}`; the reconciler used the parser's `the dentist` and
Friday 2026-11-20 14:00. The approval card showed "Want me to remind you to the dentist at 2:00 PM
on Fri, Nov 20? Tap Allow."


### Juno (45/45)

Official report: `/workspace/companion/tmp/m2-title-confidence/reports/m2-tool-accuracy-adult_woman.md`.
Finished 00:06 America/Regina (UTC-6) on 17 Nov 2026.

Vias: fallback 26, reconcile 11, model 8. R07 PASSes via reconcile: the model emitted
`{"text":"call mom","at":"2023-11-17T17:00"}`; the reconciler used the parser's `the dentist` and
Friday 2026-11-20 14:00. The approval card still gated the action.


### Kai (45/45)

Official report: `/workspace/companion/tmp/m2-title-confidence/reports/m2-tool-accuracy-young_man.md`.
Finished 00:10 America/Regina (UTC-6) on 17 Nov 2026.

Vias: fallback 28, reconcile 10, model 7. R07 still PASSes via reconcile: the model emitted
`set_alarm` with label "Dentist Appointment"; the tool-disagreement path used the parser's whole
`set_reminder` call (`the dentist` at Friday 2026-11-20 14:00). The approval card still gated the action.


### Rowan (44/45)

Official report: `/workspace/companion/tmp/m2-title-confidence/reports/m2-tool-accuracy-adult_man.md`.
Finished 00:15 America/Regina (UTC-6) on 17 Nov 2026.

Vias: fallback 27, reconcile 9, model 9. R07 PASSes via reconcile: the model emitted
`{"text":"call mom","at":"2023-11-08T02:00"}`; the reconciler used the parser's `the dentist` and
Friday 2026-11-20 14:00.

The remaining miss is the same R13 as on #350, out of scope for this title-confidence change:
the model emitted `{"text":"water the plants","in_minutes":0}` for "every day at 9, tell me to
water the plants". Reconcile filled `repeat: daily` but did not add `at`, because `in_minutes: 0`
is treated as an already-set time. A possible follow-up is still to treat `in_minutes: 0` as missing.

## M2 totals

All companions: **179/180 (99.4%)**. +154 vs the official 25/180 baseline, +3 vs #350's 176/180
(the three R07 text misses). Vias overall: fallback 110, reconcile 39, model 31, intent-parser 0.
Every proposed action showed an approval card.

Remaining miss (1): Rowan R13 (`in_minutes: 0` blocks filling `at`), unchanged from #350.

## C1–C11

Must stay 88/88. Partial results as each cell set finishes.

- Maya / off (00:18 America/Regina, UTC-6, 17 Nov 2026): **11/11**, FAIL=0.
- Maya / on (00:25 America/Regina, UTC-6, 17 Nov 2026): **11/11**, FAIL=0.
- Juno / off (00:27 America/Regina, UTC-6, 17 Nov 2026): **11/11**, FAIL=0.
- Juno / on (00:28 America/Regina, UTC-6, 17 Nov 2026): **11/11**, FAIL=0.
- Kai / off (00:29 America/Regina, UTC-6, 17 Nov 2026): **11/11**, FAIL=0.

Remaining: Kai / on, Rowan off and on.

## False-positive set

Pending a re-check of `FallbackIntentParserAccuracyTest` (still 0/156 at the focused unit-test
run) and the controller fixture. Reconciliation still cannot invent a call when the model and both
parsers had none.

## Verify and CI

Pending a full local `VERIFY_BUILD_ROOT=/workspace/companion/build-m2-title-confidence scripts/verify.sh`
and GitHub CI on the PR. Not merged.
