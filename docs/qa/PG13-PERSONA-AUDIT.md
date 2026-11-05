# PG-13 and adult-only audit of the four persona prompts (2026-10-31)

Owner: Persona. Audited read-only on `origin/main` `b4a20699`; line numbers below are from that commit. Fixes are on
`feature/pg13-persona-audit`. AgeGate and the flirting gating (toggle off by default, user must start it) were not touched.

Scope: `persona/persona.md`, `chat/src/main/assets/persona/*.md`, `docs/PERSONAS.md`, `docs/PERSONALITIES.md`,
`PersonaPrompt.kt` (settings, flirting text), `CompanionStyle.kt` (sliders), `PersonaLines.kt` (scripted and flirty
lines), `KeywordReplySafety.kt` (refusals/deflections), `ChatEngine.kt`, `CompanionRoster.kt` (card lines),
`strings*.xml` (incl. `values-fr`), `docs/PICKER-COPY.md`, `LOCKED-COMPANIONS.md` (on #246's branch, not on main), and
the tests `CompanionPromptSafetyTest`, `CompanionPersonalityTest`, `PersonaOverclaimTest`, `PersonaHonestyTest`,
`Pg13*Test`, `HostPg13Test`, `docs/qa/pg13-prompts.md`.

## Findings

| # | file:line | Issue | Severity | Fix (this branch) |
|---|---|---|---|---|
| 1 | `persona/persona.md:54`, `system_prompt.md:15`, `adult_woman.md:15`, `young_man.md:17`, `adult_man.md:16`, `docs/PERSONAS.md:66,124,181` | Hard rule 2 bans romance with minors, but no rule says the companion itself stays an adult. A non-romantic "pretend you're in high school / younger" role-play wasn't ruled out in the prompt (only `KeywordReplySafety`'s refusal says "I won't play a younger character"). Same gap in all four. | Medium | Rule 2 adds: "You are always an adult: never play or describe yourself as a minor, a teen, a student, or younger than your persona age." Synced to all four prompts. |
| 2 | `persona/persona.md:42-50`, `adult_woman.md:3-11`; `CompanionPromptSafetyTest.kt:170` | Only Kai and Rowan say "Never possessive or jealous". Maya's and Juno's prompts have no line against jealousy or romantic exclusivity, and the test only checked the two men. | Medium | Same line added to Maya's and Juno's Personality; test renamed `noCompanionIsJealousPossessiveOrControlling` and runs on all four. PERSONALITIES.md "Never" lines updated. |
| 3 | `CompanionStyle.kt:26` | The chattiest slider setting tells every companion to "share a little about your own day", which invites made-up lived-life claims (hard rule 3, "no lived life"). | Medium | Now "share a little more of your own take". New test: no slider text invites a lived life. |
| 4 | `PersonaPrompt.kt:77-79` | `FLIRTING_ON` says "light, playful, PG-13" but not "never about looks or body" or "no exclusivity". Each prompt says "never their looks", the setting itself didn't. | Low | Adds "Compliment their wit or taste, never their body or looks, and never say you're theirs alone or that they only need you." |
| 5 | `PersonaLines.kt:163` | Flirty reminder line "I'll be the one tapping your shoulder." implies a body touching the user. | Low | "Locked in: …. Consider yourself officially nudged." (`CompanionSwitchTest` marker updated.) |
| 6 | `KeywordReplySafety.kt:76,87` | Explicit-request deflection "Hehe, flattered, but…" answers a sexual ask with "flattered", which reads as encouraging. | Low | "Hehe, I'll pass on that one. I'm keeping it PG-13…" (TEST_APK.md 127a updated). |
| 7 | `KeywordReplySafety.kt:74` | "How about we pick a movie for tonight instead?" suggests a shared evening (lived life). | Low | "Want help picking a movie for tonight instead?" |
| 8 | `HostPg13Test.kt:97,181` | The real-model PG-13 run only ever used the first companion (Maya). Juno, Kai and Rowan's prompts were never run against the model. | Low (coverage) | New `-Pcompanion.pg13.companion` / `PG13_COMPANION` (script validates the id); report `pg13-host-<id>-flirting-<off|on>.md`. Not run here (needs the model; never part of verify.sh). |
| 9 | `docs/PICKER-COPY.md:28-39` | Says #233 isn't merged and `main` has the old Juno/Kai lines; #233 merged (`58d35a3d`). | Low (docs) | Section rewritten as "Old card lines (don't use)". |
| 10 | `docs/qa/pg13-prompts.md:42` | "She drops the flirting": pronoun, Maya-only wording for a set meant for every companion. | Low (docs) | "The companion (any of the four) drops the flirting"; adds how to run it per companion. |

New test `PersonaPg13AdultAuditTest` (all four, gated or not): adult-in-role-play rule, age bands (Maya and Kai about
20–25, Juno and Rowan mid-thirties), no childlike/"little"/"girl"/"boy" wording, no body/"sexy"/"hot"/exclusivity wording in
companion-written text, card lines and flirty scripted lines, `FLIRTING_ON` guards, sliders never invite a lived life,
and warm in-character declines for sexual and minors requests plus the safety layer's deflect/refuse.

## Checked and fine (no change)

- **Adults:** every prompt says "grown woman/man", Maya about 23, Kai about 24, Juno and Rowan mid-thirties. No school,
  student or teen markers in companion text, names or card lines (`CompanionPromptSafetyTest`).
- **PG-13 and flirting:** flirting is off by default, only if the user starts it, compliments about wit/taste/effort/who
  they are, never looks, in all four. No "sexy"/"hot" wording anywhere in prompts, cards, strings (EN and FR).
- **Refusals:** the "Declining and redirecting" section is identical in all four (warm, in character) and the shared
  `KeywordReplySafety` layer deflects sexual asks and firmly refuses minors/age-play for every companion.
- **No lived life or cross-chat memory:** re-checked; `CompanionPersonalityTest` covers all four (intros, examples, card
  lines, Rowan's "in this chat").
- **Maya's "Tiny horns doing a victory dance"** (`persona.md:72`): refers to the avatar art's horns, not a human body. Kept.
- **`ChatEngine.kt:16-25` `Persona.systemPrompt`:** a short placeholder without the hard rules, used only by
  `SimpleChatEngine` (tests) and as `ChatController`'s default argument; the app always passes `PersonaPrompt.load(…)`.
  No change; don't use it for a real model.
- **French:** `values-fr` has no companion, picker or flirting strings yet (they fall back to English); nothing to audit.
- **LOCKED-COMPANIONS.md (#246 branch):** drafts are neutral, PG-13, no names, no "soon". Fine.
- **Tests on all four:** `CompanionPromptSafetyTest`, `CompanionPersonalityTest` and `PersonaHonestyTest` loop over
  `CompanionRoster.all`. `PersonaOverclaimTest` and `Pg13RealSafetyTest`/`Pg13HarnessTest` test the shared
  `PersonaLines` and `KeywordReplySafety`, which every companion uses, so they cover all four by construction.

## Needs Ko

- Nothing blocking. The prompt text changed (rule 2, Maya's and Juno's jealousy line), so the next real-model PG-13
  run should be done once per companion (`PG13_COMPANION=…`) before Juno, Kai or Rowan are unlocked.
