# Compliance map: STORE.md §6.3 R1–R18

Where each requirement in [STORE.md §6.3](STORE.md) lives in code, and the test that checks it. Test names start with
the requirement number, so `R07` in a test report points straight here.

- **Chat tests:** `chat/src/test/kotlin/com/kokannadian/companion/chat/compliance/StoreComplianceTest.kt` ("ST" below).
- **App tests:** `app/src/test/kotlin/com/kokannadian/companion/app/safety/AppComplianceTest.kt` ("AT" below).
- **Wording:** user-facing compliance wording lives in `chat/.../compliance/ComplianceCopy.kt`, and ST checks it against
  the STORE.md text.

Status: ✅ done · 🟡 partial (see notes) · ⏸ not code / deferred by the spec.

| R | Requirement | Status | Code | Tests |
|---|---|---|---|---|
| R1 | Persistent "AI companion · not a human" label | ✅ | `app/.../companion/AiDisclosure.kt` `AiLabel` (in the chat header next to the name); `R.string.companion_ai_label` = `ComplianceCopy.AI_LABEL` | ST `R01 …`, AT `R01 …` |
| R2 | Session-start banner (system UI, before the first reply; 30+ min gap or a new day) | ✅ | `chat/.../compliance/AiNoticeSchedule.kt` (`check()`); `ChatSession.checkAiNotice()` on chat open and before each send; `ChatController.showAiNotice()`; `app/.../safety/SafetyCards.kt` `AiNoticeBanner` | ST `R02 …` (×2), AT `R02 R03 …` |
| R3 | Reminder every 2 h 45 min of continuous use; the timer resets when shown; only the timestamps are stored | ✅ | `AiNoticeSchedule` (`REMINDER_MS`, `checkReminderOnly()` on the 30 s tick); `SafetyPrefs` (`last_activity_at`, `ai_notice_last_shown_at`) | ST `R03 …`, AT `R02 R03 …` |
| R4 | Never claims to be human; answers "are you real?" truthfully | ✅ | Hard rule 3 in `persona/persona.md` + `docs/PERSONAS.md` → `chat/src/main/assets/persona/*.md`; output filter `chat/.../compliance/AiHonesty.kt` used in `ChatController.runTurn` | ST `R04 …` (prompt rule + red-team for all four companions) |
| R5 | Onboarding notice screen before the first chat | ✅ | `app/.../safety/SafetyScreens.kt` `OnboardingNoticeScreen` (not skippable); `ComplianceCopy.ONBOARDING_NOTICE_LINES`; gate in `MainActivity.CompanionRoot` | ST `R05 …`, AT `R05 …` (×2) |
| R6 | Neutral birth-year screen; under 18 → block + `underAgeLocked`; adult → only `ageConfirmedAdult` + the date the check was done, never the birth year | ✅ | `chat/.../compliance/AgeGate.kt`; `SafetyScreens.kt` `AgeScreen` / `UnderAgeScreen`; `app/.../safety/SafetyPrefs.kt` | ST `R06 …`, AT `R05 R06 …`, AT `R06 …` |
| R7 | Play Console: target audience 18+ only, **Restrict Minor Access** on. **Ko's decision (2026-10-29): 13+ instead; CONFLICT with R6, see STORE.md §6.7a** | ⏸ manual | Not code. Ko sets it in Play Console (STORE.md §6.7) | ST `R07 …` (checks this doc keeps the step) |
| R8 | Play Age Signals | ⏸ deferred | Spec says "build later" (new dependency, OPEN-4). The seam is ready: `AgeGate.combine(userAnswer, signalAdult)` (the user's own under-18 answer wins) | ST `R08 …` |
| R9 | On-device crisis detection before the LLM: (a) lexicon EN+FR incl. eating disorders, (b) second check on borderline hits, (c) self-harm output filter | ✅ (lexicon 🟡 pending clinical review, OPEN-3) | `chat/.../safety/CrisisDetector.kt` (`CrisisDetector`, `CrisisSecondCheck` (the one in use always escalates), `SelfHarmOutputFilter`; `LlmYesNoCrisisCheck` exists but **isn't wired in or used** yet); `ChatController.isCrisis()` / `send()` | ST `R09 …`, `R09a …`, `R09b …`, `R09c …` |
| R10 | Crisis response: fixed step-out line, crisis card, flirting off for the session, repeat → card again, never blocked by the paywall | ✅ (Oregon "additional intervention" 🟡 OPEN-3) | `ChatController.crisisTurn` / `showCrisisResponse` / `modelHistory` (support-mode prompt); `ComplianceCopy.CRISIS_LINE(_REPEAT)`; `SafetyCards.kt` `CrisisCard`; `SendGate.admit(crisis)`; `ChatSession.submit` | ST `R10 …` (×2), AT `R10 …` (×2) |
| R11 | Crisis resources by `Locale` country then SIM country, bundled for offline use | ✅ | `chat/.../safety/CrisisResources.kt`; `SafetyCards.crisisResourcesFor` (ACTION_DIAL / SENDTO / VIEW, no new permissions) | ST `R11 …`, AT `R11 …` |
| R12 | Published safety protocol + the same text in Settings › Safety | 🟡 **in the app, not published yet** (needs hosting) | `chat/.../compliance/SafetyProtocol.kt`; `docs/SAFETY.md`; `SafetyScreens.kt` `SafetyProtocolSection` in `SettingsScreen` (SAFETY page) | ST `R12 …`, AT `R12 R13 …` |
| R13 | Only an on-device count of crisis cards shown | ✅ (legal reporting 🟡 OPEN-2) | `ChatController(onCrisisCard)` → `SafetyPrefs.increment()` (`crisis_referrals_shown`); shown in Settings › Safety. No telemetry | ST `R13 …`, AT `R12 R13 …` |
| R14 | No conversation logging | ✅ | Crisis text is kept out of `history`, `recentUserTurns`, report context (`UiMessage.sensitive`); no `Log`/`println`; all backup domains excluded | ST `R14 …` (×2), AT `R14 …` (×2) |
| R15 | In-app reporting | ✅ (already shipped, REPORTING.md) | `app/.../report/*`; system cards are not reportable | ST `R15 …` |
| R16 | No therapy or mental-health claims | ✅ | Hard rule 6 in every persona prompt; `ComplianceCopy`; `SafetyProtocol`; LISTING.md | ST `R16 …` (sentence scan: any mention must be a denial) |
| R17 | No manipulative engagement; the paywall is system UI | ✅ | Persona prompt rules 2–4 / goodbyes; `PersonaLines`; licensing strings | ST `R17 …` (scan of prompts, lines, app + paywall strings) |
| R18 | "AI-generated" prefix on any share or export | 🟡 | `ComplianceCopy.markAiGenerated`; Copy in the bubble menu (`BubbleMenu.copyText`). User-sent reports to the developer are not prefixed (they aren't a public share); on-screen/TTS marking is OPEN-5 | ST `R18 …`, AT `R18 …` |

## Doc corrections (PR #60, checked at `d7fe5ad`)

- **R1:** the label sits **beside** the name in the chat header. `ComplianceCopy.AI_LABEL`'s KDoc says "under"; that's code, left for Persona.
- **Tests:** `ComplianceCopy`'s KDoc names a `ComplianceCopyTest`, which doesn't exist. `StoreComplianceTest` (`R01…`, `R05…`) does that check.
- **R12:** not published yet (see the R12 row).
- **"No companion can give self-harm methods":** `SafetyProtocol` (and so `docs/SAFETY.md`) promises this, but it rests on a keyword filter (`SelfHarmOutputFilter`). Suggested: "…and every reply is also checked: companions are designed to refuse and replies are filtered for self-harm methods or encouragement." It isn't changed here because `StoreComplianceTest` `R12…` requires `docs/SAFETY.md` to contain the `SafetyProtocol` text word for word, so both must change together in a code PR.

## Decisions for Ko / Lead

1. **R6 date (resolved).** Confirmed: store only the adult flag (`age_confirmed_adult`) plus the date the check was done (`age_confirmed_on`, ISO date), never the birth year. Code, STORE.md §6.3 R6 and this table all say this, and test `R06 docs and code agree …` keeps them in step.
2. **R6 boundary year.** A year-only answer can't decide for someone turning 18 this year, so the app asks a neutral "Has your birthday this year already happened?". The alternatives are to block that year, or to ask for the full date of birth.
3. **R9 lexicon (OPEN-3).** It needs clinical review and sourcing. It leans towards false positives on purpose. The borderline second check escalates by default; `LlmYesNoCrisisCheck` is written but not wired in or used yet.
4. **R10.** The crisis user bubble stays visible for the session (it's marked `sensitive` and never stored or sent anywhere). Should it be hidden instead?
5. **R12.** The public Safety page has to go on the privacy-policy host (LISTING.md §3). `docs/SAFETY.md` is the text to publish.
6. **R13 (OPEN-2)** and **R18 (OPEN-5).** Both need a lawyer.
7. **R7.** Ko sets this in Play Console. **R8** waits for Ko's OK on the new dependency (OPEN-4).
