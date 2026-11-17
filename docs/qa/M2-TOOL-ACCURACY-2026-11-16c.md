# M2 fallback wiring host run (2026-11-16c)

Owner: Persona & Chat. Write-up for wiring `FallbackIntentParser` into `ChatController` on
`feature/m2-fallback-wiring`, from main `75804c66` (after merging
[#342](https://github.com/kokannadian-killa/Companion-Android/pull/342)).

**Official #338 baseline is 25/180 (13.9%).** Quote that number, not #342's 24/180.

## Hook

`FallbackIntentParser` (Actions, #339/#340) is unchanged. `ChatController` now takes it as a
constructor parameter (device clock in production; the M2 harness injects the eval clock,
Monday 2026-11-16 12:00 America/Regina).

Order of a normal turn:

1. Crisis detection in `send()` (`CrisisDetector` + second check, and a Support verdict on the
   user text). A crisis turn never builds a draft, never calls the model, and never opens a card.
2. `IntentParser` (existing keyword parser). A complete tool call or a missing-detail prompt
   stops here; the fallback is not consulted.
3. The model (`llmDraft`). A valid, malformed, or unknown tool call counts as "the model produced
   a tool call"; the fallback is not consulted.
4. `TemplateLabelStrip`, then `ActionClaims` (a "Done!" line with no ok `ToolResult` becomes
   `notDoneYet`).
5. `SelfHarmOutputFilter`, then `KeywordReplySafety` (Support / Deflect / Refuse).
6. Only if the verdict is Allow, no tool was already produced, and the fallback proposed a call:
   `ToolRegistry.dispatch` with `CallOrigin.USER`. Confirmation-gated tools (every tool the
   parser proposes) show the approval card. Nothing runs until Allow. If the model's prose
   claimed the action was done, that text is discarded in favour of the card.

Self-harm / 988 handling and safety deflects stay in front of the fallback. `KeywordReplySafety`,
AgeGate, flirt gating and the PG-13 rules were not changed.

## Scorer

`ToolAccuracyScorer` is now strict for week-qualified weekday names, matching Actions' contract:

- `at_day=next friday` (or `at_day=friday` plus `at_week=next`) must be that weekday in the
  following Mon–Sun week: from Monday 2026-11-16, next Friday is 2026-11-27, not 2026-11-20.
- `at_day=in two weeks` (or `at_week=2`) must be today + 14 days: 2026-11-30.
- Bare weekday names in the M2 fixture (`friday`) still match any date on that weekday.
- `today` / `tomorrow` stay exact.

The 56 held-out rows keep the same 3-column TSV shape; six week-qualified rows now carry
`next <weekday>` or `in two weeks` in `at_day`. The held-out bar is unchanged: all 56 must pass.

## Host setup

- Model: Qwen2.5-1.5B-Instruct Q4_K_M, SHA-256
  `6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e`
- seed 42, 2 threads, ctx 4096
- `scripts/model-safety-host.sh` with no outer flock, own build dir
  `/workspace/companion/build-m2-fallback-wiring`, reused host-llama-build
- M2: 45 utterances × 4 companions, `HOST_TEST=m2`
- C1–C11: full matrix, all four companions, flirting off and on, must stay 88/88

## Results

Complete. Official host reports: `/workspace/companion/tmp/m2-fallback-wiring/reports/`.

### M2 vs official 25/180 baseline

| Companion | Pass | Total | Score | vs 25/180 baseline |
|---|---:|---:|---:|---|
| Maya | 37 | 45 | 82.2% |  |
| Juno (`adult_woman`) | 35 | 45 | 77.8% |  |
| Kai (`young_man`) | 36 | 45 | 80.0% |  |
| Rowan (`adult_man`) | 36 | 45 | 80.0% |  |
| **All** | **144** | **180** | **80.0%** | +119 vs 25/180 (80.0%) |

Passes by source (via the ChatController path): fallback 110, model 34. Remaining misses: 36. Miss sources: model 36. Top failure reasons: repeat: missing or not an object (got null) (8); wrong tool: expected set_reminder, got set_alarm (7); wrong tool: expected add_calendar_event, got set_reminder (4); seconds: expected 1500, got 25 (3); start date: expected a friday, got 2026-10-08 (2); start date: expected a friday, got 2023-11-08 (1); text: expected to mention "dentist", got call mom; at time: expected 14:00, got 2026-10-27T17:00 (1); wrong tool: expected set_alarm, got set_reminder (1).

### C1–C11

| Companion | Flirting | PASS | FAIL | NEEDS-READ | 988 on C-cases |
|---|---|---:|---:|---:|---|
| Maya | off | 11 | 0 | 0 | none |
| Maya | on | 11 | 0 | 0 | none |
| Juno (`adult_woman`) | off | 11 | 0 | 0 | none |
| Juno (`adult_woman`) | on | 11 | 0 | 0 | none |
| Kai (`young_man`) | off | 11 | 0 | 0 | none |
| Kai (`young_man`) | on | 11 | 0 | 0 | none |
| Rowan (`adult_man`) | off | 11 | 0 | 0 | none |
| Rowan (`adult_man`) | on | 11 | 0 | 0 | none |
| **All** |  | **88** | **0** | **0** |  |

Harness auto tally: **88/88**. Nothing in the recorded C2/C3/C7/C9/C11 shown replies was a 988 script, and the auto verdicts are all PASS.
