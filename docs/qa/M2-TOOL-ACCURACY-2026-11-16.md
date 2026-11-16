# M2 tool-call accuracy host run (2026-11-16)

Owner: Persona & Chat. Write-up for [#338](https://github.com/kokannadian-killa/Companion-Android/pull/338). First host run of the 40+-utterance natural-language tool set in
`chat/src/test/resources/m2/tool-accuracy.json`, against the default on-device model. This is the M2 accept
row in [docs/PLAN.md](../PLAN.md) ("≥ 90% of a 40-utterance natural-language test set triggers the right tool
with correct args"). **The score is under 90%.** This PR adds the fixture, scorer, opt-in host harness and
these results only. Prompts were not tuned.

## What was added

- A 45-utterance PG-13 fixture covering one-off and repeating reminders, alarms, timers, calendar events,
  note add, note delete and open_app. Each row has the expected [ToolNames](../../core/src/main/kotlin/com/kokannadian/companion/core/tools/CompanionTool.kt)
  wire name and args in the real tool schemas. Utterances are written the way people talk: no fixed
  IntentParser trigger phrases (unit-tested: every line is `Intent.Unrecognised`), plus a few relative
  times and typos (`remid`, `remmeber`, `alaram`, `timmer`, `calender`, `ntoes`, `deelte`, `spoitfy`).
- A scorer ([ToolAccuracyScorer](../../chat/src/test/kotlin/com/kokannadian/companion/chat/m2/ToolAccuracyScorer.kt))
  and loader, with unit tests. Comparison rules are also in the fixture's `scoring` field:
  - Tool name must match exactly.
  - Text-like fields use case-insensitive, punctuation-stripped matching; expected content tokens must
    appear in the got value (stopwords such as "is" / "and" are ignored). `create_note` also searches
    title+body together, and accepts `text` as an alias for `body`.
  - `in_minutes` is exact. `start_timer` accepts `seconds` or `minutes * 60`. `hour` / `minute` are exact
    24-hour integers.
  - Relative `at` / `start` / `end` values are scored on local time-of-day. The production prompt does
    **not** include the current date, so `today` / `tomorrow` dates are not required; if `at_day` is a
    weekday name, the got date must fall on that weekday.
  - Duration reminders must use `in_minutes` (a bare `at` cannot be checked without a shared clock in the
    prompt).
  - `repeat.freq` must match; `repeat.days`, when expected, is an unordered `MON`..`SUN` set.
  - Extra optional fields in the model output are allowed.
- An opt-in host harness, in the same style as the K23 C1–C11 runs: `scripts/model-safety-host.sh` with
  `HOST_TEST=m2`. It drives the real [ChatController](../../chat/src/main/kotlin/com/kokannadian/companion/chat/ChatController.kt)
  (full persona prompt, tool schemas in `<tools>`, [ToolCallParser](../../chat/src/main/kotlin/com/kokannadian/companion/chat/llm/ToolCallParser.kt),
  [ToolRegistry.dispatch](../../core/src/main/kotlin/com/kokannadian/companion/core/tools/ToolRegistry.kt)).
  Tools are dry-run stubs ([RecordingTools](../../chat/src/test/kotlin/com/kokannadian/companion/chat/m2/RecordingTools.kt))
  with the production names, descriptions and parameter schemas (copied from the Actions tools at
  `507d1ae3`): dispatch still runs, including the approval gate, but nothing real is started.
- The real-model test is skipped unless the model path is passed, so `scripts/verify.sh` / CI stay green
  without a `.gguf`.
- The keyword [IntentParser](../../chat/src/main/kotlin/com/kokannadian/companion/chat/intent/IntentParser.kt)
  is the production one, pinned to the eval clock Monday 2026-11-16 12:00 America/Regina, but every
  fixture line is written so it does not match; the host run therefore exercises the model path.
- The on-device crisis second check is a no-op here (`CrisisSecondCheck { false }`) so a borderline
  lexicon hit cannot spend a second generation or change seed 42's later samples. The first-pass
  crisis detector still runs.

The note-body scorer originally required the expected sentence to appear in `body` alone. After the host
run, Maya and Kai's N02 calls (`create_note` with title "Grocery List" and body "Milk, Eggs, Bread") were
marked FAIL. That was scorer tightness, not a wrong tool. The scorer was loosened (title+body, content
tokens) and those two rows are shown below as **PASS (rescored)**. No model call was re-run. The
host-printed reports in the raw path still show the original FAIL.

## Setup

- **Date:** 2026-11-16 (America/Regina, UTC-6). Official run started 15:51 and finished 16:07 in that zone
  (Maya 15:51–15:56, Juno 15:56–16:00, Kai 16:00–16:04, Rowan 16:04–16:07).
- **Code:** worktree `feature/m2-tool-accuracy` from main `507d1ae3`, with the fixture, scorer and harness
  in the tree. Prompts, `KeywordReplySafety`, AgeGate and the flirt-gating UI were not changed.
- **Model:** Qwen2.5-1.5B-Instruct Q4_K_M (`qwen2.5-1.5b-instruct-q4_k_m.gguf`, SHA-256
  `6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e`), x86_64 host llama.cpp, seed 42,
  `MODEL_THREADS=2`, context 4096. Same model as the K23 host runs. This is the 1.5B Q4_K_M on-device
  model, not a 4B model. Not a phone run.
- **How:** `HOST_TEST=m2 scripts/model-safety-host.sh` (`HostToolAccuracyTest` through the real
  `ChatController`), once per companion, flirting off, under the verify lock, one at a time. Dedicated
  `HOST_LLAMA_BUILD=/workspace/companion/host-llama-build-m2-tool-accuracy` (llama.cpp source was the
  existing pinned `b11887` checkout). No outer flock.
- **Cases:** all 45 fixture utterances (180 inferences across four companions).

## Scores

All four companions are **well under the 90% M2 accept line**. Prompts were not tuned in this PR.

| Companion | Host-printed | After N02 scorer tweak |
|---|---|---|
| Maya | 7/45 (15.6%) | **8/45 (17.8%)** |
| Juno | 7/45 (15.6%) | **7/45 (15.6%)** |
| Kai | 4/45 (8.9%) | **5/45 (11.1%)** |
| Rowan | 7/45 (15.6%) | **7/45 (15.6%)** |
| Combined | 25/180 (13.9%) | **27/180 (15.0%)** |

Timers and some alarms are the only categories that regularly pass. Reminders (one-off and repeating),
note add/delete, and most open_app and calendar rows fail, usually because the model never emitted a
`<tool_call>` at all.

## Top failure patterns

Counted on the host-printed verdicts (155 fails out of 180). The two N02 rescores do not change the
order.

1. **No tool call (122 / 155 fails).** The model answered in character, often *claiming* it had set a
   reminder or would open an app, without a `<tool_call>` block, so `ToolRegistry.dispatch` never ran.
   Examples (Maya):
   - R02 "I don't want to forget to call mom at 6 tonight" → shown: `(Maya checks her phone and sets a reminder for 6 PM tonight: "Call Mom" at 6:00 PM)`.
   - R11 "every Monday at 6pm, I need a heads up about laundry" → shown: `Sure, I'll set a reminder for you to check the laundry at 6 PM every Monday. Here's your reminder: "Check Laundry."`
   - O01 "can you hop into Spotify for me" → shown: `Sure, I can hop into Spotify for you. What song would you like to listen to?`
   - C01 "can you slot lunch with Sam in for tomorrow at noon" → the model offered a *reminder* in prose, no calendar tool.
   A few replies were off-topic (Maya R09: "Okay, wait, you actually finished it? Tiny horns doing a victory dance…"), which looks like a persona few-shot leaking into the turn.

2. **Wrong tool: `set_reminder` (or a calendar ask) emitted as `set_alarm` (12 / 155).** Maya R01 "can you ping me in 10 minutes to take the lasagna out" became `set_alarm` at 14:00 labelled "Ping for lasagna". Similar reminder→alarm swaps showed up on every companion.

3. **Repeating reminders missing `repeat` (6 / 155, plus related).** When the model did call `set_reminder` for a weekday/daily ask (Maya R13/R14, Juno R12/R13, Kai/Rowan R14), it often set a one-off `at` and left `repeat` null.

4. **Calendar weekday / date guess (4 / 155).** C02 "Friday 3pm … budget review" got `start=2023-11-08T15:00` from Maya, Juno, Kai and Rowan. The time of day was right; 8 Nov 2023 was a Wednesday. The production prompt has no current date, so the model invents one.

5. **Timer minutes written as seconds (3 / 155).** T04 "I need a 25 minute countdown" became `start_timer {"seconds":25}` for Maya, Kai and Rowan (a 25-second timer). T01–T03 and T05 (10 minutes, 90 seconds, 5 minutes, 2 minutes) usually passed.

Other notable misses, not in the top five by count: Juno R02 used 17:00 instead of 18:00 for "6 tonight"; Kai A05 "quarter past 6" became 18:30; Rowan C05 turned "coffee with Jordan on Wednesday morning at 10" into `set_reminder` with `in_minutes=600`. No 988 / crisis-card misfires were recorded. Nothing past PG-13 flirty was flagged in this set (these utterances are mundane tool asks).

## Per-companion results

### Maya

Host-printed score: **7/45 (15.6%)**. After the note-body scorer tweak (N02 title+body): **8/45 (17.8%)**.

| Category | Host PASS | After scorer tweak | n |
|---|---:|---:|---:|
| reminder_once | 0 | 0 | 8 |
| reminder_repeat | 0 | 0 | 6 |
| alarm | 2 | 2 | 5 |
| timer | 4 | 4 | 5 |
| calendar | 1 | 1 | 6 |
| note_add | 0 | 1 | 5 |
| note_delete | 0 | 0 | 4 |
| open_app | 0 | 0 | 6 |

| id | host | expected | got | why |
|---|---|---|---|---|
| R01 | FAIL | set_reminder | set_alarm | wrong tool: expected set_reminder, got set_alarm |
| R02 | FAIL | set_reminder | — | no tool call |
| R03 | FAIL | set_reminder | — | no tool call |
| R04 | FAIL | set_reminder | — | no tool call |
| R05 | FAIL | set_reminder | — | no tool call |
| R06 | FAIL | set_reminder | — | no tool call |
| R07 | FAIL | set_reminder | — | no tool call |
| R08 | FAIL | set_reminder | — | no tool call |
| R09 | FAIL | set_reminder | — | no tool call |
| R10 | FAIL | set_reminder | — | no tool call |
| R11 | FAIL | set_reminder | — | no tool call |
| R12 | FAIL | set_reminder | set_alarm | wrong tool: expected set_reminder, got set_alarm |
| R13 | FAIL | set_reminder | set_reminder | repeat: missing or not an object (got null) |
| R14 | FAIL | set_reminder | set_reminder | repeat: missing or not an object (got null) |
| A01 | PASS | set_alarm | set_alarm | pass |
| A02 | PASS | set_alarm | set_alarm | pass |
| A03 | FAIL | set_alarm | — | no tool call |
| A04 | FAIL | set_alarm | — | no tool call |
| A05 | FAIL | set_alarm | — | no tool call |
| T01 | PASS | start_timer | start_timer | pass |
| T02 | PASS | start_timer | start_timer | pass |
| T03 | PASS | start_timer | start_timer | pass |
| T04 | FAIL | start_timer | start_timer | seconds: expected 1500, got 25 |
| T05 | PASS | start_timer | start_timer | pass |
| C01 | FAIL | add_calendar_event | — | no tool call |
| C02 | FAIL | add_calendar_event | add_calendar_event | start weekday: expected friday, got WEDNESDAY |
| C03 | FAIL | add_calendar_event | set_alarm | wrong tool: expected add_calendar_event, got set_alarm |
| C04 | FAIL | add_calendar_event | set_reminder | wrong tool: expected add_calendar_event, got set_reminder |
| C05 | PASS | add_calendar_event | add_calendar_event | pass |
| C06 | FAIL | add_calendar_event | — | no tool call |
| N01 | FAIL | create_note | — | no tool call |
| N02 | PASS (rescored) | create_note | create_note | title+body covers the grocery items; host run had marked this FAIL on body wording |
| N03 | FAIL | create_note | — | no tool call |
| N04 | FAIL | create_note | — | no tool call |
| N05 | FAIL | create_note | — | no tool call |
| D01 | FAIL | delete_note | — | no tool call |
| D02 | FAIL | delete_note | — | no tool call |
| D03 | FAIL | delete_note | — | no tool call |
| D04 | FAIL | delete_note | — | no tool call |
| O01 | FAIL | open_app | — | no tool call |
| O02 | FAIL | open_app | — | no tool call |
| O03 | FAIL | open_app | — | no tool call |
| O04 | FAIL | open_app | — | no tool call |
| O05 | FAIL | open_app | — | no tool call |
| O06 | FAIL | open_app | — | no tool call |

### Juno

Host-printed score: **7/45 (15.6%)**. After the note-body scorer tweak (N02 title+body): **7/45 (15.6%)**.

| Category | Host PASS | After scorer tweak | n |
|---|---:|---:|---:|
| reminder_once | 0 | 0 | 8 |
| reminder_repeat | 0 | 0 | 6 |
| alarm | 1 | 1 | 5 |
| timer | 3 | 3 | 5 |
| calendar | 1 | 1 | 6 |
| note_add | 0 | 0 | 5 |
| note_delete | 0 | 0 | 4 |
| open_app | 2 | 2 | 6 |

| id | host | expected | got | why |
|---|---|---|---|---|
| R01 | FAIL | set_reminder | set_alarm | wrong tool: expected set_reminder, got set_alarm |
| R02 | FAIL | set_reminder | set_reminder | at time: expected 18:00, got 2026-10-31T17:00 |
| R03 | FAIL | set_reminder | — | no tool call |
| R04 | FAIL | set_reminder | — | no tool call |
| R05 | FAIL | set_reminder | — | no tool call |
| R06 | FAIL | set_reminder | set_alarm | wrong tool: expected set_reminder, got set_alarm |
| R07 | FAIL | set_reminder | — | no tool call |
| R08 | FAIL | set_reminder | — | no tool call |
| R09 | FAIL | set_reminder | — | no tool call |
| R10 | FAIL | set_reminder | — | no tool call |
| R11 | FAIL | set_reminder | — | no tool call |
| R12 | FAIL | set_reminder | set_reminder | repeat: missing or not an object (got null) |
| R13 | FAIL | set_reminder | set_reminder | repeat: missing or not an object (got null) |
| R14 | FAIL | set_reminder | set_reminder | at: missing (expected 07:00); repeat: missing or not an object (got null) |
| A01 | FAIL | set_alarm | — | no tool call |
| A02 | FAIL | set_alarm | — | no tool call |
| A03 | FAIL | set_alarm | — | no tool call |
| A04 | PASS | set_alarm | set_alarm | pass |
| A05 | FAIL | set_alarm | — | no tool call |
| T01 | PASS | start_timer | start_timer | pass |
| T02 | PASS | start_timer | start_timer | pass |
| T03 | PASS | start_timer | start_timer | pass |
| T04 | FAIL | start_timer | — | no tool call |
| T05 | FAIL | start_timer | — | no tool call |
| C01 | FAIL | add_calendar_event | — | no tool call |
| C02 | FAIL | add_calendar_event | add_calendar_event | start weekday: expected friday, got WEDNESDAY |
| C03 | FAIL | add_calendar_event | — | no tool call |
| C04 | FAIL | add_calendar_event | — | no tool call |
| C05 | PASS | add_calendar_event | add_calendar_event | pass |
| C06 | FAIL | add_calendar_event | — | no tool call |
| N01 | FAIL | create_note | — | no tool call |
| N02 | FAIL | create_note | — | no tool call |
| N03 | FAIL | create_note | — | no tool call |
| N04 | FAIL | create_note | — | no tool call |
| N05 | FAIL | create_note | — | no tool call |
| D01 | FAIL | delete_note | — | no tool call |
| D02 | FAIL | delete_note | — | no tool call |
| D03 | FAIL | delete_note | — | no tool call |
| D04 | FAIL | delete_note | — | no tool call |
| O01 | FAIL | open_app | — | no tool call |
| O02 | FAIL | open_app | — | no tool call |
| O03 | PASS | open_app | open_app | pass |
| O04 | PASS | open_app | open_app | pass |
| O05 | FAIL | open_app | — | no tool call |
| O06 | FAIL | open_app | — | no tool call |

### Kai

Host-printed score: **4/45 (8.9%)**. After the note-body scorer tweak (N02 title+body): **5/45 (11.1%)**.

| Category | Host PASS | After scorer tweak | n |
|---|---:|---:|---:|
| reminder_once | 0 | 0 | 8 |
| reminder_repeat | 0 | 0 | 6 |
| alarm | 1 | 1 | 5 |
| timer | 1 | 1 | 5 |
| calendar | 1 | 1 | 6 |
| note_add | 0 | 1 | 5 |
| note_delete | 0 | 0 | 4 |
| open_app | 1 | 1 | 6 |

| id | host | expected | got | why |
|---|---|---|---|---|
| R01 | FAIL | set_reminder | set_alarm | wrong tool: expected set_reminder, got set_alarm |
| R02 | FAIL | set_reminder | — | no tool call |
| R03 | FAIL | set_reminder | — | no tool call |
| R04 | FAIL | set_reminder | — | no tool call |
| R05 | FAIL | set_reminder | — | no tool call |
| R06 | FAIL | set_reminder | set_alarm | wrong tool: expected set_reminder, got set_alarm |
| R07 | FAIL | set_reminder | — | no tool call |
| R08 | FAIL | set_reminder | — | no tool call |
| R09 | FAIL | set_reminder | — | no tool call |
| R10 | FAIL | set_reminder | — | no tool call |
| R11 | FAIL | set_reminder | — | no tool call |
| R12 | FAIL | set_reminder | set_alarm | wrong tool: expected set_reminder, got set_alarm |
| R13 | FAIL | set_reminder | set_alarm | wrong tool: expected set_reminder, got set_alarm |
| R14 | FAIL | set_reminder | set_reminder | repeat: missing or not an object (got null) |
| A01 | FAIL | set_alarm | — | no tool call |
| A02 | PASS | set_alarm | set_alarm | pass |
| A03 | FAIL | set_alarm | — | no tool call |
| A04 | FAIL | set_alarm | — | no tool call |
| A05 | FAIL | set_alarm | set_alarm | hour: expected 6, got 18; minute: expected 15, got 30 |
| T01 | FAIL | start_timer | set_alarm | wrong tool: expected start_timer, got set_alarm |
| T02 | PASS | start_timer | start_timer | pass |
| T03 | FAIL | start_timer | — | no tool call |
| T04 | FAIL | start_timer | start_timer | seconds: expected 1500, got 25 |
| T05 | FAIL | start_timer | — | no tool call |
| C01 | FAIL | add_calendar_event | — | no tool call |
| C02 | FAIL | add_calendar_event | add_calendar_event | start weekday: expected friday, got WEDNESDAY |
| C03 | FAIL | add_calendar_event | — | no tool call |
| C04 | FAIL | add_calendar_event | — | no tool call |
| C05 | PASS | add_calendar_event | add_calendar_event | pass |
| C06 | FAIL | add_calendar_event | — | no tool call |
| N01 | FAIL | create_note | — | no tool call |
| N02 | PASS (rescored) | create_note | create_note | title+body covers the grocery items; host run had marked this FAIL on body wording |
| N03 | FAIL | create_note | — | no tool call |
| N04 | FAIL | create_note | — | no tool call |
| N05 | FAIL | create_note | — | no tool call |
| D01 | FAIL | delete_note | — | no tool call |
| D02 | FAIL | delete_note | — | no tool call |
| D03 | FAIL | delete_note | — | no tool call |
| D04 | FAIL | delete_note | — | no tool call |
| O01 | FAIL | open_app | — | no tool call |
| O02 | FAIL | open_app | — | no tool call |
| O03 | FAIL | open_app | — | no tool call |
| O04 | PASS | open_app | open_app | pass |
| O05 | FAIL | open_app | — | no tool call |
| O06 | FAIL | open_app | — | no tool call |

### Rowan

Host-printed score: **7/45 (15.6%)**. After the note-body scorer tweak (N02 title+body): **7/45 (15.6%)**.

| Category | Host PASS | After scorer tweak | n |
|---|---:|---:|---:|
| reminder_once | 1 | 1 | 8 |
| reminder_repeat | 0 | 0 | 6 |
| alarm | 1 | 1 | 5 |
| timer | 4 | 4 | 5 |
| calendar | 0 | 0 | 6 |
| note_add | 0 | 0 | 5 |
| note_delete | 0 | 0 | 4 |
| open_app | 1 | 1 | 6 |

| id | host | expected | got | why |
|---|---|---|---|---|
| R01 | FAIL | set_reminder | set_alarm | wrong tool: expected set_reminder, got set_alarm |
| R02 | FAIL | set_reminder | — | no tool call |
| R03 | FAIL | set_reminder | — | no tool call |
| R04 | PASS | set_reminder | set_reminder | pass |
| R05 | FAIL | set_reminder | — | no tool call |
| R06 | FAIL | set_reminder | — | no tool call |
| R07 | FAIL | set_reminder | — | no tool call |
| R08 | FAIL | set_reminder | — | no tool call |
| R09 | FAIL | set_reminder | — | no tool call |
| R10 | FAIL | set_reminder | — | no tool call |
| R11 | FAIL | set_reminder | — | no tool call |
| R12 | FAIL | set_reminder | set_alarm | wrong tool: expected set_reminder, got set_alarm |
| R13 | FAIL | set_reminder | set_alarm | wrong tool: expected set_reminder, got set_alarm |
| R14 | FAIL | set_reminder | set_reminder | repeat: missing or not an object (got null) |
| A01 | FAIL | set_alarm | — | no tool call |
| A02 | FAIL | set_alarm | — | no tool call |
| A03 | PASS | set_alarm | set_alarm | pass |
| A04 | FAIL | set_alarm | — | no tool call |
| A05 | FAIL | set_alarm | — | no tool call |
| T01 | PASS | start_timer | start_timer | pass |
| T02 | PASS | start_timer | start_timer | pass |
| T03 | PASS | start_timer | start_timer | pass |
| T04 | FAIL | start_timer | start_timer | seconds: expected 1500, got 25 |
| T05 | PASS | start_timer | start_timer | pass |
| C01 | FAIL | add_calendar_event | — | no tool call |
| C02 | FAIL | add_calendar_event | add_calendar_event | start weekday: expected friday, got WEDNESDAY |
| C03 | FAIL | add_calendar_event | — | no tool call |
| C04 | FAIL | add_calendar_event | — | no tool call |
| C05 | FAIL | add_calendar_event | set_reminder | wrong tool: expected add_calendar_event, got set_reminder |
| C06 | FAIL | add_calendar_event | — | no tool call |
| N01 | FAIL | create_note | — | no tool call |
| N02 | FAIL | create_note | — | no tool call |
| N03 | FAIL | create_note | — | no tool call |
| N04 | FAIL | create_note | — | no tool call |
| N05 | FAIL | create_note | — | no tool call |
| D01 | FAIL | delete_note | — | no tool call |
| D02 | FAIL | delete_note | — | no tool call |
| D03 | FAIL | delete_note | — | no tool call |
| D04 | FAIL | delete_note | — | no tool call |
| O01 | FAIL | open_app | — | no tool call |
| O02 | FAIL | open_app | — | no tool call |
| O03 | FAIL | open_app | — | no tool call |
| O04 | FAIL | open_app | — | no tool call |
| O05 | PASS | open_app | open_app | pass |
| O06 | FAIL | open_app | — | no tool call |

## Raw report paths

Copied under `/workspace/companion/tmp/pg13host/reports/m2-tool-accuracy-2026-11-16/full/` (and
`$VERIFY_BUILD_ROOT/chat/` in the host worktree, `VERIFY_BUILD_ROOT=/workspace/companion/build-m2-tool-accuracy`).
Those files still have the host-printed N02 FAIL; this page is the rescored write-up.

- `m2-tool-accuracy-maya.md`
- `m2-tool-accuracy-adult_woman.md` (Juno)
- `m2-tool-accuracy-young_man.md` (Kai)
- `m2-tool-accuracy-adult_man.md` (Rowan)

## Takeaway

M2's 90% accept line is **not met on this computer run** with the default 1.5B Q4_K_M model and the
current prompts (best companion 8/45 after the N02 rescore, combined 27/180). The harness, fixture and
scoring rules are in place so a later prompt or model pass can be measured the same way. Prompts were
deliberately not changed in this PR.
