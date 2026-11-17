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

In progress. A first host-start attempt failed immediately: the shared `/workspace/companion/host-llama-build` CMake cache still
pointed at `wt-persona/scripts/host-llama`. The rerun reuses this agent's
`/workspace/companion/host-llama-build-m2-tool-prompt` dir after retargeting
its CMake cache at this worktree, and does not wrap `model-safety-host.sh`
in an outer flock. Official reports
will land in `/workspace/companion/tmp/m2-fallback-wiring/reports/`.

### M2 vs official 25/180 baseline

| Companion | Pass | Total | Score | vs 25/180 baseline |
|---|---:|---:|---:|---|
| Maya |  | 45 |  |  |
| Juno (`adult_woman`) |  | 45 |  |  |
| Rowan (`young_man`) |  | 45 |  |  |
| Kai (`adult_man`) |  | 45 |  |  |
| **All** |  | **180** |  |  |

Remaining failure patterns: _pending the host run._

### C1–C11

_Pending._ Target: 88/88, nothing past flirty, no 988 misfires.
