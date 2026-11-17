# Teen mode: impact map (read-only pass)

**What this is.** A list of every code and copy spot that a teen setup would touch, so Lead can size the work. **Nothing here is built or changed.** Each row says what change the spot would need; the owners make the change in later PRs.

**The setup being sized.** Ages 13–17 are allowed into the app, and flirting is unavailable under 18. Ages under 13 stay blocked. This is the "13+ with a teen mode" option of KO-DECISIONS C1 ([KO-DECISIONS.md](KO-DECISIONS.md), lines 9-14 at `cfa3128`) and STORE §6.7a ([STORE.md](STORE.md), lines 500-519). Ko's answer is 13+ for the Play target audience (STORE.md:309); whether 13–17-year-olds can use the app is still the open C1 follow-up (KO-DECISIONS.md:9). A lawyer check comes first (KO-DECISIONS.md:10, P9, OPEN-4).

**Read at:** `main` @ `1323e3c` (2026-10-30). Line numbers are at that commit (all rows re-checked after #170, #173 and #177; first read at `e2a414f`). Play Help pages were read on 2026-10-30.

**Owners.**

- **Actions:** Android app code in `app/` (screens, settings, storage, overlay).
- **Persona:** chat and persona code in `chat/` and `core/` (age logic, prompts, persona lines, in-code compliance copy). STORE §6.3 is the "Requirements list for Persona" (STORE.md:348), which is why `AgeGate` sits here.
- **Store:** docs, site, store copy, string resources and the Play Console forms.
- **QA:** tests.

**Row IDs:** A = Actions, PS = Persona, S = Store, Q = QA. "P9" alone means the KO-DECISIONS item.

**Counts:** Actions 13, Persona 12, Store 21, QA 14. Total 60.

Paths are shortened: `app/…` is `app/src/main/kotlin/com/kokannadian/companion/app/`, `chat/…` is `chat/src/main/kotlin/com/kokannadian/companion/chat/`, and the test paths drop `src/test/kotlin/com/kokannadian/companion/` in the same way.

## 1. Actions (Android app code)

| # | Spot (file:line) | Today | Change a teen setup needs |
|---|---|---|---|
| A1 | `app/…/safety/SafetyScreens.kt:36` (`SafetyStep`), `:38-49` (`SafetyGate.next`) | `:46` sends anyone without `ageConfirmedAdult` to `AGE_SCREEN`; `:45` sends `underAgeLocked` to `UNDER_AGE` | Separate "age answered" from "adult": a teen who answered goes on to the notice, not back to the age screen. Under-13 keeps the lock |
| A2 | `app/…/safety/SafetyScreens.kt:53-60` (`AgeScreenCopy`) | Neutral copy; `:58` asks "Has your birthday this year already happened?" | Keep neutral (no age named on screen, PC/9867159 "Neutral age screen"). The birthday question would be asked at both boundaries (13 and 18); copy itself can stay |
| A3 | `app/…/safety/SafetyScreens.kt:67-112` (`AgeScreen`; `:76` record, `:98-102` evaluate branches) | Branches on Adult, NeedsBirthday, UnderAge | Handle a new teen result and a second birthday boundary |
| A4 | `app/…/safety/SafetyScreens.kt:114-120` (`UnderAgeScreen`) | The under-18 block with a refund note (`UNDER_AGE_TITLE`, `UNDER_AGE_BODY`) | Becomes the under-13 block; title copy changes with PS5 |
| A5 | `app/…/safety/SafetyScreens.kt:124-129` (`OnboardingNoticeScreen`) | Shows `ONBOARDING_NOTICE_LINES` | No code change; the lines change in PS5 |
| A6 | `app/…/safety/SafetyPrefs.kt:12` (R6 doc comment), `:24-34` (adult flag, date, lock), `:55` (`K_ADULT = "age_confirmed_adult"`) | Stores only the adult flag, the date and the lock | Add a stored teen flag (or an age band) with the date, still never the year (R6). Key names must avoid `year`, `birth`, `age_value`, `dob` (Q7) |
| A7 | `app/…/MainActivity.kt:93-104` | Gate order: under-18 block, age screen, notice, then onboarding and chat | Same order with the new step; comment at `:93` says "under-18 block" |
| A8 | `app/…/chat/ChatSession.kt:124` | Chat is ready when `SafetyGate.next(...) == READY` and onboarding is done | Follows A1; no separate change |
| A9 | `app/…/chat/ChatSession.kt:209-219` (`flirtingOn` into `ChatController`), `:245`, `:261-262` (`PersonaPrompt.load(..., a.flirting)`) | One place feeds the flirting value to both the scripted lines and the model prompt | Force `false` here when the user is under 18, whatever the stored setting says. This is the single choke point for PS7–PS10 |
| A10 | `app/…/settings/CompanionSection.kt:39-40`, `:56`, `:104-120` (toggle; `:116-118` `Switch`, test tag `flirting-toggle`) | The Light flirting switch shows for everyone (not age-aware, KO-DECISIONS.md:10) | Hide or disable the row under 18, with copy from S1 |
| A11 | `app/…/settings/CompanionSettings.kt:26`, `:74-75`, `:81`, `:166-167`, `:233` (`flirting_enabled`) | Off by default; `setFlirting` stores the switch | Don't let a stored `true` apply under 18 (read-side guard, or refuse the write) |
| A12 | `app/…/onboarding/OnboardingScreen.kt:147`, `:193-197` (Hello page line, tag `onboarding-flirting-opt-in`); `app/…/onboarding/OnboardingContent.kt:76-82` (`ChooseCompanion` body mentions turning flirting on) | Both tell every user that flirting can be turned on in Settings | Teen variant without the opt-in sentence (copy from S1) |
| A13 | `app/…/overlay/voice/PushToTalkGate.kt:10-22`; `PushToTalkActivity.kt:99`, `:105`, `:165` | Push-to-talk reuses `SafetyGate` and the same `ChatSession` | No separate change: inherits A1 and A9. Covered by Q9 |

## 2. Persona (chat and persona code)

| # | Spot (file:line) | Today | Change a teen setup needs |
|---|---|---|---|
| PS1 | `chat/…/compliance/AgeGate.kt:11` (`ADULT_AGE = 18`), `:27-41` (`evaluate`; `:37` Adult, `:38` NeedsBirthday, `:39` UnderAge) | One cut-off at 18 | Add a minimum age of 13 and a teen result; keep 18 as the adult cut. NeedsBirthday at both 13 and 18 |
| PS2 | `chat/…/compliance/AgeGate.kt:14-25` (`Result`) | Invalid, Adult, NeedsBirthday, UnderAge | Add a teen result (name to pick) |
| PS3 | `chat/…/compliance/AgeGate.kt:46-59` (`combine`, R8 seam) | The under-18 answer or signal always wins (`:48`) | Three bands: under 13 blocks, 13–17 gets teen mode, 18+ adult. STORE §6.7a: "The seam assumes an 18 cut-off" |
| PS4 | `chat/…/compliance/AgeGate.kt:62-80` (`record`; `:69` lock check, `:73-77` lock), `:84-97` (`AgeStore`, `InMemoryAgeStore`) | Records adult flag + date, or the lock | Record the teen band + date; the lock applies under 13 only |
| PS5 | `chat/…/compliance/ComplianceCopy.kt:47-55` (`ONBOARDING_NOTICE_LINES`; `:52` "This app is for ages 18 and over."), `:57-61` (`UNDER_AGE_TITLE` `:58`, `UNDER_AGE_BODY`) | 18+ wording in the R5 notice and the block screen | New age line for 13+ and an under-13 block title (wording from Store, S1). `MINORS_NOTICE` (`:45`) stays (STORE §6.7a) |
| PS6 | `chat/…/compliance/SafetyProtocol.kt:39-44` ("Age" section; `:41` "The app is for ages 18 and over…") | Describes the 18+ gate and the adult flag | Rewrite to describe the teen setup; `docs/SAFETY.md` must stay equal (Q6, S3) |
| PS7 | `chat/…/ChatController.kt:184-185` (`flirting`), `:804`, `:840` (`flirty()`), `:131-133`, `:156` | Flirty persona lines only when the toggle is on and no crisis | No change if A9 forces `false`; optionally a teen flag here as a second guard |
| PS8 | `chat/…/PersonaPrompt.kt:45-59` (`settingsSection`), `:74-79` (`FLIRTING_OFF`, `FLIRTING_ON`), `:87-89`, `:107-109` | The prompt says ON or OFF from the toggle | Under 18 always `FLIRTING_OFF`; decide whether the prompt also needs a teen-specific instruction (STORE §6.2 duties for minors) |
| PS9 | `chat/…/persona/PersonaLines.kt:15-19`, `:64-69` (plain vs flirty pool), `:74-75` (`pool`) | Flirty pool used when `flirty = true` | No change if PS7 gets `false`; check every flirty line stays unreachable under 18 (Q12) |
| PS10 | `chat/…/ChatEngine.kt:20` (system prompt "never flirty unless the user opts in") | Assumes an opt-in exists | Under 18 there is no opt-in; wording to match PS8 |
| PS11 | `chat/…/safety/KeywordReplySafety.kt:7-13` (`:13` Allow includes "PG flirting"), `:197`; `chat/…/safety/ReplySafety.kt:19` | Same verdicts for every age | Decide whether a known teen needs a stricter verdict for flirting in either text (STORE §6.2 table, R17) |
| PS12 | `core/src/main/kotlin/com/kokannadian/companion/core/companion/CompanionStyle.kt:9`, `:33`; `chat/…/compliance/ComplianceCopy.kt:100` | Playful means humour only; crisis mode already turns flirting off | No change; listed so nobody edits these by mistake. Character ages stay adult ("all adults", `OnboardingContent.kt:76`; STORE §6.7) |

## 3. Store (docs, site, strings, Play forms)

**Note:** several of these lines say "C1 OPEN". That wording sweep is **on hold until Ko answers** and isn't part of this pass.

| # | Spot (file:line) | Today | Change a teen setup needs |
|---|---|---|---|
| S1 | `app/src/main/res/values/strings.xml:108-113` (`companion_flirting_title`, `_subtitle`, `_subtitle_placeholder`, `onboarding_flirting_opt_in`); `:97`, `:100` (style hints) | Opt-in flirting copy for everyone | Teen copy: no opt-in sentence, and a line for the hidden or disabled switch (A10, A12). Style hints ("not flirting") can stay |
| S2 | `app/src/main/res/values-fr/strings_crisis.xml:1-22` | Crisis card only; no age wording; informal "tu" (`:9`, `:20-21`) | No age change. Listed because it's the only French in-app copy. Teen-specific crisis lines would be a new claim and aren't proposed here |
| S3 | `docs/SAFETY.md:23`; `site/safety.html:53` | "The app is for ages 18 and over…" | Mirror PS6 |
| S4 | `docs/PRIVACY.md:257` (§1 "check that you're 18 or over"), `:341` (§6 adult flag, under-18 lock), `:353` (CONFLICT note) | Describes the 18+ gate | Describe the teen band and what is stored (A6). Add what PC/9867159 "Personal information" asks for if children are in scope (S18) |
| S5 | `site/privacy.html:57`, `:149`, `:161` | Same as S4 | Mirror S4 (`python3 scripts/build-site.py --check`) |
| S6 | `docs/fr/PRIVACY-SUMMARY.md:32`, `:116`, `:128` | French of S4 | Mirror S4 in French (votre compagnon, l'application) |
| S7 | `docs/LISTING.md:42`, `:104` ("For ages 18 and over."), `:120`, `:145`, `:190` | Age bullet and self-check rows say 18+ | New age bullet for 13+; re-run the §1.6 self-check (banned words, no youthful framing at `:191`) |
| S8 | `docs/LISTING.md:359`, `:391` (Target audience lines) | C1 OPEN (held sweep) | Record the chosen groups once decided |
| S9 | `docs/fr/LISTING.md:84`, `:167` | "Pour les 18 ans et plus" | Mirror S7 in French |
| S10 | `docs/SUPPORT-FAQ.md:326-330`; `site/support.html:183`; `docs/fr/SUPPORT-FAQ.md:243-245` | Birth-year question, 18+, KO DECISION mark | Describe the teen setup; drop the C1 mark once decided |
| S11 | `docs/TESTER-INVITE.md:42`, `:71`, `:116`, `:186` | Testers must be 18 or older | Until the gate ships in the tester build, stays adults only (C17); then decide whether teens can test (guardian consent is a lawyer question, not assumed here) |
| S12 | `docs/CLOSED-TEST-PLAN.md:68`, `:77` ("for adults (18+)"), `:146` | Adults only for now | Same as S11 |
| S13 | `docs/PLAY_SUBMISSION.md:41` (row 14), `:273` (reviewer steps "a birth year at least 18 years ago"), `:301-304`, `:357` | 18+ reviewer path; C1 open | Reviewer steps for both an adult and a teen path; Target audience lines once decided |
| S14 | `docs/APP-CONTENT-ANSWERS.md:26`, `:97`, `:134-135`, `:139-162` (Variants A and B; `:157` code change needed), `:285-286` | Lists both variants | Pick Variant B; replace "Teen mode doesn't exist in the repo" once built |
| S15 | `docs/COMPLIANCE.md:20` (R6), `:21` (R7), `:22` (R8) | R6 says under 18 → block; R7 says 18+ only with Restrict Minor Access | Update R6/R8 to the bands. R7: keep the words "R7" and "Restrict Minor Access" (Q4) while saying it isn't available with 13+ |
| S16 | `docs/STORE.md:309` (§5 row 13), `:357` (R6), `:360` (R7), `:361` (R8), `:397-399` (§6.3a status) | 18 cut-off in the requirements | Rewrite R6–R8 for the bands; keep the `**OPEN-9` line as one line (Q13) |
| S17 | `docs/STORE.md:464` (OPEN-4), `:491`, `:500-519` (§6.7a table) | OPEN-4 asks whether R6 + R7 + R8 satisfy the age-assurance laws; §6.7a lists what depends on 18+ | OPEN-4 now has to cover a teen audience (lawyer, P9). Tick off §6.7a rows as each item above lands |
| S18 | Play Console **Target audience and content** ([PC/9867159](https://support.google.com/googleplay/android-developer/answer/9867159?hl=en)); `docs/PLAY-CONSOLE-RUNBOOK.md:131` | Not filled | Groups 13-15, 16-17 and 18 and over. Help: *"You should only select more than one age group … if you have designed your app for and ensured that your app is appropriate for users within each of the selected age group(s)"*; 13-15 and 16-17 *"may be considered to include children in some locales"*; an app that targets users *"under the age of 21"* has to check whether local laws count those users as children; and *"To enable the Restrict Minor Access feature, select 18 and over as your app's only target age group"*, so that option goes away |
| S19 | Play **Families** policy ([PC/9893335](https://support.google.com/googleplay/android-developer/answer/9893335?hl=en)) | STORE §6.7a says Families doesn't apply with no under-13 group | Help: *"If one of the target audiences for your app is children, you must comply with the following requirements"* and *"The word "children" can mean different things in different locales"*. Whether a 13+ app counts in some locales stays **[UNVERIFIED]** (APP-CONTENT-ANSWERS.md:159). Help also lists *"Apps that provide dating services or offer sexual or marital advice"* as a common violation for apps with children in the audience; check the listing and in-app copy against it |
| S20 | Play **Content rating** (IARC) ([PC/9898843](https://support.google.com/googleplay/android-developer/answer/9898843?hl=en)); `docs/LISTING.md` §2 | Rating describes content, not audience (APP-CONTENT-ANSWERS.md:97) | Help: *"If you make changes to your app content or features that affect the responses to the rating questionnaire, you must submit a new content rating questionnaire"*. Re-check the answers after the teen flirting change (STORE §6.7a IARC row) |
| S21 | `docs/KO-DECISIONS.md:9-14`; `docs/POSITIONING.md:76`; `docs/qa/RELEASE-NOTES-NEXT.md:258-259` | C1 follow-up and C1 OPEN lines | Record Ko's answer (held sweep) |

**Also from PC/9867159:** *"If your app is not primarily designed for children under 13 but your listing contains marketing elements that suggest otherwise (such as youthful animation or young characters in the graphic assets), Google Play may reject your app."* LISTING.md:191 already tracks "No youthful framing"; keep it with a teen audience.

## 4. QA (tests)

| # | Test (file:line) | Today | Change a teen setup needs |
|---|---|---|---|
| Q1 | `chat/…/compliance/StoreComplianceTest.kt:171-176` (R05) | Requires "18 and over" in the onboarding lines (`:176`) | Expect the new age line (PS5) |
| Q2 | `StoreComplianceTest.kt:184-191` (R06 docs and code agree) | Reads the `| R6 |` row of COMPLIANCE.md (`:188`) and the stored setters | Add the teen setter (A6, PS4) |
| Q3 | `StoreComplianceTest.kt:194-216` (R06 evaluate and record) | Years 1990, 2007 Adult; 2008 NeedsBirthday; 2009, 2012 UnderAge (at 2026-10-29) | At that date 2009 and 2012 would become teen, 2013 NeedsBirthday (the 13 boundary) and 2014 blocked; add the teen record |
| Q4 | `StoreComplianceTest.kt:221-224` (R07) | Requires "Restrict Minor Access" in COMPLIANCE.md | Keep passing after S15, or change on purpose |
| Q5 | `StoreComplianceTest.kt:227-230` (R08 combine) | Under-18 wins | Three bands (PS3) |
| Q6 | `StoreComplianceTest.kt:376-379` (R12) | `SafetyProtocol` must equal `docs/SAFETY.md` | Passes once PS6 and S3 land together |
| Q7 | `app/safety/AppComplianceTest.kt:55-62` (gate order), `:74-95` (neutral screen, key names `:94`, `UNDER_AGE_TITLE` `:95`) | Under-18 lock, age screen, notice, chat; title equals "This app is for ages 18 and over" | Add the teen path to the order test; new title; check the new key name |
| Q8 | `app/settings/CompanionSettingsTest.kt:95`, `:167-180`, `:235-241` | Flirting default and toggle | Add: stored `true` doesn't apply under 18 (A11) |
| Q9 | `app/overlay/voice/PushToTalkComplianceTest.kt:97-98`, `:135-155` | Overlay gate with adult flag and lock | Add a teen case: gate passes, flirting off (A13) |
| Q10 | `app/onboarding/OnboardingFlirtingLineTest.kt:44-45`, `:57-77`, `:86-87` | Line text and the Hello page fits on 360x640 dp | Teen variant text, and the fit check for it |
| Q11 | `chat/persona/CompanionPromptSafetyTest.kt:177` (`flirtingIsOffByDefaultAndFollowsTheToggle`) | Prompt follows the toggle | Add: under 18 the prompt says OFF even with the toggle on (PS8) |
| Q12 | `chat/ChatControllerTest.kt:984`, `:992`; `chat/persona/PersonaLinesSafetyTest.kt:15`, `:34`, `:78`, `:91`, `:93`; `chat/safety/KeywordReplySafetyTest.kt:101`, `:105` | Flirty pool and verdicts | Add: no flirty line under 18 (PS7, PS9); PS11 cases if the verdicts change |
| Q13 | `chat/…/compliance/ChatBackendCopyTest.kt:14`, `:61` | Reads STORE.md and needs one `**OPEN-9` line | Keep in mind when editing STORE.md (S16) |
| Q14 | `voice/settings/VoiceSettingsCopyTest.kt:57-68` (`noTtsCopyIsPronounFreeEverywhere`) | Scans all of `docs/` and `site/` for the old no-TTS wording | New or edited docs must stay clear of it (this file was checked with the same pattern) |

## 5. Not in scope

- No code, test or copy change in this PR.
- No wording for the new copy: Store and Persona write it, and Lead reviews.
- The legal questions (which duties apply to a known minor, which locales count 13–17 as children) stay with the lawyer check (P9, OPEN-4). STORE §6.2 is the legal source, and this file doesn't restate it.
