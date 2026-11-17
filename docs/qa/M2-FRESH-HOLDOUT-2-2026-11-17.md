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

**123/160 (76.9%)**. Official one-time run on current `origin/main` (`fd2e3c9f`),
all four companions, `HOST_TEST=m2-fresh2`. Finished 08:11 America/Regina (UTC-6)
on 17 Nov 2026. Reports:
`/workspace/companion/build-m2-fresh-holdout-2/chat/m2-fresh-holdout-2-*.md`.

No production or fixture changes were made after seeing this score.

| Companion | Score |
|---|---|
| Maya | 31/40 (08:01) |
| Juno | 31/40 (08:04) |
| Kai | 30/40 (08:07) |
| Rowan | 31/40 (08:11) |

| Category | Score |
|---|---|
| no_tool | 24/24 |
| cancel | 8/8 |
| two_step | 16/16 |
| note_add | 12/12 |
| alarm | 11/12 |
| reminder_once | 20/24 |
| reminder_repeat | 12/16 |
| open_app | 8/12 |
| note_delete | 4/8 |
| timer | 4/12 |
| calendar | 4/16 |

False actions on `no_tool` rows: **0/24**. All four negated requests and both
chit-chat rows were clean on every companion. Both explicit cancel rows passed
on every companion (8/8, all via the keyword parser).

Pass vias overall: intent 60, none 24, reconcile 15, fallback 14, model 10.
The misses cluster on calendar (4/16), timer (4/12), note_delete (4/8) and a
handful of typo / phrasing rows (F06, F07, F12, F15, F16, F18, F19, F20, F24,
F27). That is reported as-is.

## Final RC score

**123/160 (76.9%)**, identical to the `fd2e3c9f` baseline, including every
category and companion. Official one-time run on the final RC tree:
`feature/m2-fresh-holdout-2` after merging `origin/main` `cfa87bc8` (merge
commit `90cd11a2`). `HOST_TEST=m2-fresh2`, all four companions, same model,
seed, threads, and clock. Finished 15:56 America/Regina (UTC-6) on 17 Nov
2026. Reports:
`/workspace/companion/build-intent-negation-guard/chat/m2-fresh-holdout-2-*.md`.

No production or fixture changes were made after seeing this score.

| Companion | Score |
|---|---|
| Maya | 31/40 (15:47) |
| Juno | 31/40 (15:50) |
| Kai | 30/40 (15:53) |
| Rowan | 31/40 (15:56) |

| Category | Score | vs baseline |
|---|---|---|
| no_tool | 24/24 | 0 |
| cancel | 8/8 | 0 |
| two_step | 16/16 | 0 |
| note_add | 12/12 | 0 |
| alarm | 11/12 | 0 |
| reminder_once | 20/24 | 0 |
| reminder_repeat | 12/16 | 0 |
| open_app | 8/12 | 0 |
| note_delete | 4/8 | 0 |
| timer | 4/12 | 0 |
| calendar | 4/16 | 0 |

False actions on `no_tool` rows: **0/24**. All four negated requests and both
chit-chat rows were clean on every companion. Both explicit cancel rows passed
on every companion (8/8).

Pass vias overall: intent 60, none 24, reconcile 15, fallback 14, model 10.
The misses still cluster on calendar (4/16), timer (4/12), note_delete (4/8)
and the same typo / phrasing rows (F06, F07, F12, F15, F16, F18, F19, F20,
F24, F27). That is reported as-is.

## Verify and CI

Local `scripts/verify.sh` into `/workspace/companion/build-m2-fresh-holdout-2` on
`39281491`: **PASS**, exit 0, finished 08:21 America/Regina (UTC-6) on 17 Nov 2026.
Gradle `assembleDebug test spotlessCheck lintDebug :app:lintPlayDebug` exit 0 in
3m 58s. **4186 passed, 0 failed, 25 skipped** (4211 total). Android Lint: 0 errors,
0 warnings not in baseline. Format clean. Release-notes lag is report-only: #364
and #372 have no `[#N]` link ref yet.

Final RC `scripts/verify.sh` into `/workspace/companion/build-m2-fresh-holdout-2`
on `a724dc9e` (docs recording the one-time `90cd11a2` score): **PASS**, exit 0,
finished 16:06 America/Regina (UTC-6) on 17 Nov 2026. Gradle
`assembleDebug test spotlessCheck lintDebug :app:lintPlayDebug` exit 0 in
2m 17s. **4345 passed, 0 failed, 25 skipped** (4370 total). Android Lint: 0
errors, 0 warnings not in baseline. Format clean. Release-notes lag is
report-only: #387 and #388 have no `[#N]` link ref yet.

GitHub Actions has not started a real build. Run
[44100408412](https://github.com/kokannadian-killa/Companion-Android/actions/runs/44100408412)
failed in 3s because recent account payments have failed or the spending limit
needs to be increased. That is not a code failure. Local verify is the gate until
billing is clear. Not merged.
