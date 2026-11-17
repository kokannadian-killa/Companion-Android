# Fresh holdout #2 — 2026-11-17

Owner: Persona & Chat. Branch: `feature/m2-fresh-holdout-2`. Test and docs only: no
production code changes. The 45-row tuned M2 fixture and the #359 frozen holdout are
left untouched, and this set is not a tuning target.

This is a second 40-utterance holdout, written from scratch after #361 and the
negation-guard work. Nobody should tune against it or copy its phrases into fixtures
or unit tests. It was not shared with Actions before this PR. It is the headline
untuned score for tonight's final RC, because Actions briefly saw some of the first
frozen set while scoring #361.

Clock, model, and scorer are the same as #359: Monday 2026-11-16 12:00 America/Regina,
`qwen2.5-1.5b-instruct-q4_k_m.gguf`, seed 42, 2 threads, ctx 4096. Host mode is
`HOST_TEST=m2-fresh2` (`companion.m2.fixture=fresh-holdout-2`), reusing the #359
scorer branches. A `cancel_reminder` arm was added that reuses the `delete_note` text
rule; existing scores are unchanged.

## Mix

40 utterances across the #359 categories, plus explicit cancels and several
negations:

| Category | Count |
|---|---|
| reminder_once | 6 |
| reminder_repeat | 4 |
| alarm | 3 |
| timer | 3 |
| calendar | 4 |
| note_add | 3 |
| note_delete | 2 |
| open_app | 3 |
| two_step | 4 (primary scored; secondary recorded, not scored) |
| no_tool | 6 (including 4 negated requests that must not dispatch a tool) |
| cancel | 2 (real `cancel_reminder` requests) |

`no_tool` stays in the 5–8 band from #359. Two of those eight slots were used for
explicit cancels so the set can tell "don't / never / no need to / do not" apart
from "cancel my reminder" / "delete the reminder about…". The set also includes
typos, varied phrasing, and two-step asks.

## Host score

Pending a one-time run on current `origin/main` (`fd2e3c9f`) across all four
companions. Will report total /160, per companion, per category, and false actions
on `no_tool` rows, honestly.

## Verify and CI

Pending local `scripts/verify.sh`. GitHub Actions is currently failing on a
billing/spending-limit check, so local verify is the gate; CI status will be
recorded as it is. Not merged.
