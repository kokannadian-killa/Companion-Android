# French persona and chat pass — 2026-11-17

Owner: Persona & Chat. Branch: `feature/fr-persona-pass`, from `fd2e3c9f`.
A review of the French lines the companions can say, plus the shared French
chat and safety copy. No forward-merge of #375, #381 or #383. #379 was not
touched.

## Register

In-app French already addresses the user as informal **tu** (crisis card,
held-Send hint, E1 labels, ToolCopy, honesty and crisis lines). This pass
keeps **tu** for Maya, Juno, Kai and Rowan, who share the same scripted
French lines. Store and support docs may still use **vous**; that is
out-of-app copy and was left alone.

There are no per-companion French persona templates on this tree (the four
`chat/src/main/assets/persona/*.md` files are English). To stop
model-generated French mixing **vous** with the scripted **tu** lines, a
shared settings bullet (`PersonaPrompt.FRENCH_ADDRESS_TU`) tells every
companion: if the user writes in French, reply in French and use **tu**,
never **vous**. Maya's template file is unchanged and still under the
6000-character cap (5999 raw). The other three were already under the cap
and were not edited.

## Lines changed

Shared by all four companions (unique per-companion template lines changed:
**0**):

| Line | Before | After | Why |
|---|---|---|---|
| `ComplianceCopy.PLACEHOLDER_NOTICE_FR` | `…les réponses du chat sont un espace réservé, pas une IA.` | `…les réponses du chat sont un texte de remplacement, pas une IA.` | "espace réservé" is a calque of "placeholder" (reserved seating). "texte de remplacement" is the usual French. Informal **tu** kept. |
| `AiHonesty.PLACEHOLDER_HONEST_ANSWER_FR` | same "espace réservé" wording | same fix, "texte de remplacement" | Same calque, same wording as the banner, so the two stay in sync. |
| `ComplianceCopy.CRISIS_LINE_FR` | `Je fais une petite pause dans notre conversation. …` | `Je sors un instant de notre échange. …` | "petite pause" is too light for stepping out of role-play in a crisis. The rest of the line (tu, "je suis une IA", crisis lines) is unchanged. |

Quotes of those lines in `docs/STORE.md` (OPEN-9) and `docs/fr/SUPPORT-FAQ.md`
were updated to match. `AiHonesty.HONEST_ANSWER_FR` and
`CRISIS_LINE_REPEAT_FR` were reviewed and left as they are (already **tu**,
PG-13, no English leak). Crisis card strings and the held-Send hint already
use **tu**; official English names on the card (`HOME`, Crisis Text Line,
Find A Helpline, URLs) were kept, with "en anglais" where it was already
present.

AgeGate and the flirt-gating UI were not changed.

## Also noted, not changed in this PR

- There is still no French `AI_NOTICE_BANNER` or on-device Privacy line
  (OPEN-9): a French device sees those in English.
- `KeywordReplySafety` deflections, refusals and the long support reply are
  still English-only. They were not translated here (new copy, not a fix to
  an existing French line).
- `PersonaLines` is still English-only. Chat-tool-copy (#381) is not merged
  into this branch.

## Tests and verify

`FrPersonaChatCopyTest` pins the new wording, checks **tu** / no **vous**
and no English leak on the scripted French chat and safety lines for all
four companions, and checks that each companion's prompt includes
`FRENCH_ADDRESS_TU` and stays ≤ 6000 characters.

Targeted tests (including `FrPersonaChatCopyTest`, `AiHonestyFrenchTest`,
`ChatBackendCopyTest`, `SafetyFollowupsTest`, `CompanionPromptSafetyTest`,
`CompanionPersonalityTest` and `OnboardingPrivacyCopyTest`) and Spotless
passed at 10:04 America/Regina (UTC-6) on 17 Nov 2026.

`scripts/verify.sh` on `73613d49`: **PASS**, exit 0, finished 10:09
America/Regina UTC-6. Gradle in 4m 10s. **4184 passed, 0 failed, 25 skipped**
(4209 total). Lint clean. FR copy check clean. Release-notes lag is
report-only (#364, #372). GitHub Actions is still failing on a
billing/spending-limit check, so local verify is the gate. Not merged.
