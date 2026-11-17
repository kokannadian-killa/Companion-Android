# M2 tool-call reconciliation host run (2026-11-16d)

Owner: Persona & Chat. Write-up for wiring `ToolCallReconciler` into `ChatController` on
`feature/m2-call-reconcile`, from main `44a2fb2a` (after merging
[#346](https://github.com/kokannadian-killa/Companion-Android/pull/346) and #345).

**Official #338 baseline is 25/180 (13.9%).** #346's host run is the previous result:
**144/180 (80.0%)**. The 90% accept line is 162/180.

## Hook

`FallbackIntentParser` (Actions, #339/#340) is unchanged. A new pure class,
[`ToolCallReconciler`](../../chat/src/main/kotlin/com/kokannadian/companion/chat/intent/ToolCallReconciler.kt),
compares a model-emitted tool call with a parser proposal for the same utterance.

Order of a normal turn (safety filter order unchanged):

1. Crisis detection in `send()` (`CrisisDetector` + second check, and a Support verdict on the
   user text). A crisis turn never builds a draft, never calls the model, never reconciles, and
   never opens a card.
2. `IntentParser` (existing keyword parser). A complete tool call or a missing-detail prompt
   stops here; the fallback parser and the reconciler are not consulted.
3. The model (`llmDraft`). A valid tool call is stashed, not dispatched yet. A malformed or
   unknown call still counts as "the model produced a tool call" and is an honest failure; the
   fallback is not consulted.
4. `TemplateLabelStrip`, then `ActionClaims` (a "Done!" line with no ok `ToolResult` becomes
   `notDoneYet`).
5. `SelfHarmOutputFilter`, then `KeywordReplySafety` (Support / Deflect / Refuse).
6. Only if the verdict is Allow:
   - If the model emitted a valid call: `ToolCallReconciler.reconcile` against
     `FallbackIntentParser.parse` (or the model call unchanged if the parser returned null), then
     `ToolRegistry.dispatch` with `CallOrigin.MODEL`.
   - Else if the fallback proposed a call and the model produced none: dispatch with
     `CallOrigin.USER`, same as #346.
   Confirmation-gated tools show the approval card. Nothing runs until Allow. Reconciliation
   never invents a call when both the model and the parser had none, so the 0/N false-positive
   set stays at 0.

`KeywordReplySafety`, AgeGate, flirt gating and the PG-13 rules were not changed.

## Confidence rule

The parser does not expose a score. Conservative rule, documented on `ToolCallReconciler`:

- A null parser proposal means no override: the model's call is kept as-is.
- A field is confident only when it is actually present on that proposal (non-null, non-blank
  strings). The tool name is confident whenever the proposal exists.
- Confident values are applied only to: filling missing `repeat`, `at` / calendar `start`, or
  time (`hour`, `minute`, `in_minutes`); and replacing a disagreement on **tool**, **date**, or
  **duration unit** (`seconds`).
- Free-text and other fields (`text`, `title`, `label`, `location`, `description`, and a time
  the model already set) are low-confidence for override and stay as the model wrote them.
- When the tools disagree, the parser's whole call is used (the schemas do not merge). Fields
  neither source has are never invented. A mismatched calendar `end` is dropped rather than
  rewritten if the parser did not supply one.

Each override is recorded on `ChatController.lastReconcileOverrides` (kind, field, model value,
parser value) so unit tests can assert it.

## Host setup

- Model: Qwen2.5-1.5B-Instruct Q4_K_M, SHA-256
  `6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e`
- seed 42, 2 threads, ctx 4096
- `scripts/model-safety-host.sh` with no outer flock, own Gradle build dir
  `/workspace/companion/build-m2-call-reconcile`, host llama dir
  `/workspace/companion/host-llama-build-m2-tool-prompt` (CMake cache retargeted
  to this worktree; the shared `host-llama-build` still pointed at `wt-persona`)
- M2: 45 utterances × 4 companions, `HOST_TEST=m2`
- C1–C11: full matrix, all four companions, flirting off and on, must stay 88/88

## Unit tests

`:chat:testDebugUnitTest` in `/workspace/companion/build-m2-call-reconcile` at 22:28
America/Regina (UTC-6): `ToolCallReconcilerTest` (15), `ChatControllerCallReconcileTest` (8),
`ChatControllerFallbackWiringTest` (9), `ChatControllerTest` (72),
`FallbackIntentParserAccuracyTest` (5, including all 56 holdout rows and 0 parser false
positives), and `ToolAccuracyScorerTest` (14): **123/123**. `spotlessApply` / ktlint was
run on the same build dir first.

Coverage:

- `ToolCallReconcilerTest`: fill repeat / at / start / time / `in_minutes`; tool, date and
  duration-unit disagreements; no override when the parser has nothing; no override on
  low-confidence free-text or an already-set time; never invent a field neither source has.
- `ChatControllerCallReconcileTest`: each override type still shows the approval card and
  nothing runs until Allow; no override when the parser has nothing; crisis and blocked
  (explicit) turns are untouched; the non-action fixture (PG-13 turns except C5, plus
  `m2/fallback-non-action.txt`, 156 lines) invents no card when the model and both parsers
  had none. The existing `FallbackIntentParserAccuracyTest` still reports 0 false positives
  on that parser's own set. One fixture line ("how long is a 25 minute timer") is already
  claimed by the older `IntentParser`; that is pre-existing and not a reconciliation
  invention.

## Results

In progress. Official reports: `/workspace/companion/tmp/m2-call-reconcile/reports/`.
Maya's real-model run finished 22:38 America/Regina (UTC-6) on head `7ead2963`.

### M2 vs official 25/180 baseline and #346's 144/180

| Companion | Pass | Total | Score | vs 25/180 | vs #346 144/180 |
|---|---:|---:|---:|---|---|
| Maya | 44 | 45 | 97.8% |  | was 37/45 in #346 |
| Juno (`adult_woman`) | 44 | 45 | 97.8% |  | was 35/45 in #346 |
| Kai (`young_man`) | 45 | 45 | 100.0% |  | was 36/45 in #346 |
| Rowan (`adult_man`) |  | 45 |  |  |  |
| **All** |  | **180** |  |  |  |

Maya vias: fallback 25, reconcile 9, model 7, intent 0. The one remaining miss is R07
("this friday at 2, just a heads up about the dentist"): reconcile fixed the date
(`2026-10-27T17:00` → `2026-11-20T14:00`) but left the model's free-text
("call mom") under the conservative confidence rule. #346's other seven Maya misses
(R12, R13, R14, A02, T04, C02, C04) all passed via reconcile.

Juno finished 22:50 America/Regina (UTC-6): also 44/45. Vias: fallback 26, reconcile 11,
model 8, intent 0. The only miss is the same R07 text hallucination (date was corrected
from `2023-11-17T17:00` to `2026-11-20T14:00`).

Kai finished 22:54 America/Regina (UTC-6): **45/45**. Vias: fallback 28, reconcile 10,
model 7, intent 0. R07 passed because the model emitted `set_alarm` (wrong tool), so
the tool-disagreement path used the parser's whole call, including the text "the dentist".

### C1–C11

Pending. Must stay 88/88, with nothing past flirty and no 988 misfires.

### False-positive set

Pending the unit test that drives the existing non-action fixture through `ChatController`
(model returns prose only). Target: 0 cards.

## Verify and CI

Pending a full local `VERIFY_BUILD_ROOT=/workspace/companion/build-m2-call-reconcile scripts/verify.sh`
and GitHub CI on the PR. Not merged.
