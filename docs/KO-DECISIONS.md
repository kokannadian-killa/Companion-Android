# Decisions waiting for Ko

One page with every open choice that needs **Ko**, in plain language. Each row says what to decide, what it holds up, what we suggest (with a link to the details) and who suggested it. Nothing here is legal advice.

- **Who's who.**
  - **Lead** is the Companion Lead.
  - **Grok Bot** is Ko's assistant, which wrote PRICING.md and NOTICES-REVIEW.md.
  - Where a doc doesn't say who wrote a suggestion, the "From" column names the doc.
- **How this list was made** (2026-10-29, `main` at `348b84a`):
  - We searched the docs and code for `TODO_KO`, `TODO(Ko)`, `OPEN-`, "Ko decides", "for Ko", `[DECISION]`, `CONFLICT`, "Needs Ko", "Ko to confirm/pick" and "Ko must".
  - We also read every "Decisions for Ko" section.
  - If something here disagrees with the linked doc, the linked doc wins.
- **Groups.** Items are grouped by the first step they hold up:
  1. before the closed test (the first upload and Play app setup);
  2. before production (the public, paid launch);
  3. later.
- **Positioning draft:** [POSITIONING.md](POSITIONING.md) has the draft positioning line, value props and taglines. Its lines marked [KO DECISION] wait on C1, C2, C10, C11 and C12 below.
- **App content answers:** [APP-CONTENT-ANSWERS.md](APP-CONTENT-ANSWERS.md) has draft answers for every Play Console App content declaration. Its [KO DECISION] items wait on C1, C13, C14 and C16 below; §5 shows both C1 variants.

## 1. Before the closed test (16 items)

Play needs the app set up before a closed test can start ("You can start a closed test after completing your app setup", [Play Help 14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)). The closed test uses the real billing build (Lead's rule, [PLAY_SUBMISSION §6](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags)).

| # | Decide | Blocks | Suggestion (details) | From |
|---|---|---|---|---|
| C1 | **Who the app is for.** Ko said 13+, but the app locks out everyone under 18. Lead is asking Ko to choose: **18+ only**, or **13+ with a teen mode** (the teen-mode option comes from Lead's current question to Ko; it isn't written in the repo yet) | Play setup (target audience form); the in-app age screen, listing, privacy policy and safety page all have to match | Lead's earlier advice was 18+ only, with Restrict Minor Access. The reasons are the laws on romantic chat with minors and the young-looking art ([STORE §6.7](STORE.md#67-roster-four-adult-companions-and-what-changes-for-the-store)). Everything that still says 18+ is listed in [STORE §6.7a](STORE.md#67a-what-still-depends-on-18-after-kos-13-answer-2026-10-29) | Lead |
| C2 | **App name and `applicationId`.** The ID can never be changed or re-used ([Play Help 9859152](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en)) | First upload; also the store art, the listing and any domain | **Rascalette**, then Glintkin, then Fizzimp. Have a trademark agent check the chosen name first; this isn't legal clearance ([STORE §2.2](STORE.md#22-new-coined-names-knockout-screen-not-legal-clearance), row 6). Also decide whether the store title is the name alone or e.g. "Rascalette: AI Companion" ([LISTING](LISTING.md) §1.2, §4 item 1) | Store brief; Listing draft |
| C3 | **Personal or organization Play account.** A new personal account must run a closed test with "a minimum of 12 testers who have been opted in continuously for at least 14 days" before it can apply for production. That rule is only for personal accounts made after 13 Nov 2023 ([Play Help 14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en), checked 2026-10-29). An organization account needs a D-U-N-S number ("can take up to 30 days"). For a paid app, a personal account shows Ko's home address ([PLAY_SUBMISSION §5 A](PLAY_SUBMISSION.md#a-developer-account)) | Registering; then 14+ days before production | **Personal.** Start finding 12 testers now (aim for 15–20; recruiting is Ko's call; plan: [CLOSED-TEST-PLAN.md](CLOSED-TEST-PLAN.md)). They also need to be Play licence testers so they don't pay real money ([STORE §5](STORE.md#5-decisions-for-ko) row 10) | Store brief; licence-tester rule from Lead |
| C4 | **Contact email** (Play listing) and **report email** (`report_email` in the app). They **must be the same address** ([REPORTING §11](REPORTING.md#11-decisions-for-ko) decision 1) | Play account and listing; the site; the in-app Report button | Use an address on Ko's own domain (C6), e.g. support@ | Grok Bot (earlier chat; not written in the repo) |
| C5 | **Developer name** as shown on Play, and the privacy policy's **effective date** (`{{developer_name}}`, `{{effective_date}}`; [PRIVACY.md placeholders](PRIVACY.md), [site/README](../site/README.md#placeholders-and-draft-notes)) | Publishing the site; the privacy policy has to name the same developer as the Play listing | The developer name must match the Play account (C3). Use the day the policy goes live as the effective date | Privacy draft |
| C6 | **Domain** for email and, later, the site | C4 (if the email is on it); C7 option B | Earlier advice: a studio-name **.com or .app** with **support@** and **privacy@**. [STORE §5](STORE.md#5-decisions-for-ko) row 6 says "Buy no domain until it's cleared". That is about the *app* name, so a studio name doesn't need to wait for it **[our reading]**. [LISTING §3](LISTING.md#3-where-to-host-the-privacy-policy-url-repo-is-private) suggests adding the domain to the hosted site later | Grok Bot (earlier chat); Listing draft |
| C7 | **Where to host the privacy policy, support and safety pages.** Play needs a public, non-PDF URL | Publishing the site; the Play privacy-policy field; the in-app link (`-PprivacyPolicyUrl`) | **A: GitHub Pages from a separate public repo** (free). Add the domain later ([LISTING §3](LISTING.md#3-where-to-host-the-privacy-policy-url-repo-is-private); safety page: [COMPLIANCE](COMPLIANCE.md#decisions-for-ko--lead) item 5) | Listing draft |
| C8 | **How long emailed reports stay in our mailbox** | Data safety form ("delete" answer); privacy policy (marked OPEN on the site) | **At most 90 days** after we receive them ([REPORTING §11](REPORTING.md#11-decisions-for-ko) decision 2a) | Reporting spec |
| C9 | **Data safety answer for emailed reports** | Data safety form | **Declare them as collected:** optional, not shared, used for app functionality. This is a reading, not legal advice ([REPORTING §11](REPORTING.md#11-decisions-for-ko) decision 4; [DATA_SAFETY §3b](DATA_SAFETY.md)) | Reporting spec |
| C10 | **Price**: US$4.99, 9.99 or 14.99 | The in-app product, which the billing build needs | **US$9.99**; then check the CAD price Play suggests ([PRICING §2](PRICING.md#2-price-points-for-our-model), §7 item 1) | Grok Bot |
| C11 | **The real product ID** to replace `TODO_KO_full_unlock`. Ko creates it in Play Console | Building the billing AAB: the build refuses to run with the placeholder ([PLAY_SUBMISSION §6](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags)) | Create the one-time product, then give us its ID ([PRICING §7](PRICING.md#7-decisions-for-ko) item 7) | Grok Bot |
| C12 | **Trial terms**: size (3 days or 50 messages today) and when it starts (first launch today, or first message) | What closed testers see | Option A (keep today's) or B (start at the first message) ([PRICING §3](PRICING.md#3-trial-options); [STORE §5](STORE.md#5-decisions-for-ko) rows 8, 8a). PRICING lists both without picking one | Grok Bot |
| C13 | **Ship Maya's home-screen overlay?** It needs a foreground-service declaration and a demo video | Upload with the overlay in; the declaration form | **Yes, opt-in and off by default**; fall back to in-app only if Play rejects it ([STORE §5](STORE.md#5-decisions-for-ko) row 2; [PLAY_SUBMISSION §7](PLAY_SUBMISSION.md#7-open-items-for-ko--lead) item 5) | Store brief |
| C14 | **How the Play reviewer gets past the trial** | "Sign-in details" form | **Option A:** say all features are available in the trial, and make sure Report is reachable in the first few messages ([PLAY_SUBMISSION §3.2](PLAY_SUBMISSION.md#32-reviewer-access-instructions-future-until-the-model-ships)) | Play submission doc |
| C15 | **Re-render Maya so she clearly reads as an adult**, and add a "Choose your companion" frame | Store graphics (screenshots, icon, feature graphic) | Adult proportions and settings; no school or childlike cues ([STORE §5](STORE.md#5-decisions-for-ko) row 16, [§6.7](STORE.md#67-roster-four-adult-companions-and-what-changes-for-the-store); [LISTING §4](LISTING.md#4-decisions-for-ko-via-companion-lead) item 8) | Store brief |
| C16 | **Content rating and the built defaults.** Confirm the content rating target, and the Play-safe defaults the code already follows: no Accessibility automation, data-only downloads, `SCHEDULE_EXACT_ALARM`, no `direct` build for v1, Google Play first | IARC questionnaire; what's in the uploaded build | Rating: **Teen / PG-13**, declaring mild suggestive themes. Defaults: keep them all ([STORE §5](STORE.md#5-decisions-for-ko) rows 1–5, 9, 11) | Store brief |

## 2. Before production (16 items)

| # | Decide | Blocks | Suggestion (details) | From |
|---|---|---|---|---|
| P1 | **Rights to the AI-generated art.** The image tool's commercial-use terms aren't stated | Paid release | Confirm the rights or have the art redrawn ([ART_PROVENANCE](ART_PROVENANCE.md); [design/ART-LICENSES](../design/ART-LICENSES.md); [PLAY_SUBMISSION §7](PLAY_SUBMISSION.md#7-open-items-for-ko--lead) item 7) | Art provenance doc |
| P2 | **Art for Juno, Kai and Rowan**: new adult-styled art, starting with Kai. Today they fall back to Maya's art ([PERSONAS](PERSONAS.md)) | Listing claims about four companions; screenshots | Draw them to the same standard as the Maya re-render ([STORE §5](STORE.md#5-decisions-for-ko) row 16) | Store brief |
| P3 | **Names for the other three companions**: Juno, Kai, Rowan (`TODO(Ko)` in `core/.../CompanionRoster.kt`) | Final in-app names and listing copy | Pick one each: Juno / Clara / Nadia; Kai / Theo / Leo; Rowan / Elias / Marcus. The first of each is in the code today ([PERSONAS](PERSONAS.md)) | Persona doc |
| P4 | **Enrol in Play's 15% fee tier.** Without it, Canadian sales pay 30% | The first sale | **Enrol** ([PRICING §2](PRICING.md#2-price-points-for-our-model), §7 item 2) | Grok Bot |
| P5 | **Launch discount** | Production pricing | None, or a Play discount offer later. It doesn't need a new product ([PRICING §2](PRICING.md#2-price-points-for-our-model), §7 item 6) | Grok Bot |
| P6 | **Check purchases on the phone only, or on a server** | Production billing | **Phone-only for v1**, accepting some piracy; revisit if piracy shows up ([PRICING §5](PRICING.md#5-checking-purchases-only-on-the-phone-risks); [STORE §5](STORE.md#5-decisions-for-ko) row 12) | Grok Bot; Store brief |
| P7 | **Where to launch (OPEN-1)**: US + Canada only, or worldwide | Choosing countries in Play | Ask a lawyer ([STORE §6.6](STORE.md#66-open-items-for-ko-lawyer-needed-unless-marked)). Linked to P8, OPEN-5 and OPEN-6 | Store brief |
| P8 | **Piper voices outside the US (8b).** Public domain in the US; outside the US is [UNVERIFIED] | Selling the voices internationally | (a) US-only at first, (b) legal advice, or (c) swap in voices with a worldwide licence ([STORE §5](STORE.md#5-decisions-for-ko) row 8b) | Store brief; Lead to raise it with Ko |
| P9 | **Compliance OPEN-2 to OPEN-6** (lawyer or clinician): <br>OPEN-2: crisis-referral counts vs collecting no data. <br>OPEN-3: clinical sign-off on the crisis word list. <br>OPEN-4: whether the age checks satisfy the 2027 laws, and approving the Age Signals dependency. <br>OPEN-5: EU AI marking and whether to sell in the EU. <br>OPEN-6: check the states we only have secondary sources for | Production (STORE row 15 calls OPEN-1 and OPEN-2 most urgent) | Get a lawyer, plus a clinician for OPEN-3 ([STORE §6.6](STORE.md#66-open-items-for-ko-lawyer-needed-unless-marked); [COMPLIANCE](COMPLIANCE.md#decisions-for-ko--lead) items 3, 6, 7) | Store brief |
| P10 | **Approve the compliance list R1–R18 as v1 release blockers** | Production | Approve ([STORE §5](STORE.md#5-decisions-for-ko) row 14) | Store brief |
| P11 | **NOTICES-REVIEW 1: Android SDK License** for Billing in a paid closed-source app | Paid release | Ask a lawyer ([NOTICES-REVIEW §5](NOTICES-REVIEW.md#5-needs-ko--a-lawyer)) | Grok Bot |
| P12 | **NOTICES-REVIEW 2: copyleft.** No copyleft code was found on the classpath. Can we rely on that, plus one check of the real release build? | Paid release | Do the pre-submission check of the real `playRelease` billing build ([PLAY_SUBMISSION §5](PLAY_SUBMISSION.md#f-releases) step 24; [NOTICES-REVIEW §3](NOTICES-REVIEW.md#3-does-any-copyleft-code-ship-checked-2026-10-29)) | Grok Bot |
| P13 | **NOTICES-REVIEW 3, 4 and 6**: Apache NOTICE files; whether the in-app licences screen is enough; ICOT and export conditions | Paid release | Ask a lawyer ([NOTICES-REVIEW §5](NOTICES-REVIEW.md#5-needs-ko--a-lawyer)) | Grok Bot |
| P14 | **NOTICES-REVIEW 5: patent clauses.** Some licences end if *we* start a patent lawsuit | Nothing now; know this before any patent dispute | Note it ([NOTICES-REVIEW §5](NOTICES-REVIEW.md#5-needs-ko--a-lawyer)) | Grok Bot |
| P15 | **Kokoro voice** (trained partly on other companies' TTS output). Is that OK in a paid app? | Only if we ever ship Kokoro; it's unused until Ko says yes | The doc gives no recommendation; Kokoro stays flagged and unused until Ko says yes ([VOICE](VOICE.md#questions-for-ko) Q1) | Voice doc |
| P16 | **Publish a French (fr-CA) store listing at all?** The app UI is English-only apart from the crisis card (`app/src/main/res/values-fr/strings_crisis.xml`; `ComplianceCopy.CRISIS_LINE_FR`), so French-speaking users would land on English screens and buttons ("Mic", "Done", "Allow", "Report this reply") | Adding French to the Play listing; the native review of `docs/fr/` | The docs agent's suggestion, not Lead's: **English listing only until the app UI is translated**, or ship French with a line saying the app is in English. Whether Play has a rule on a listing language the app doesn't support is **[UNVERIFIED]**; no such rule was found ([fr/LISTING](fr/LISTING.md) "Points à vérifier") | French listing doc (#84) |

## 3. Later (8 items)

| # | Decide | Suggestion (details) | From |
|---|---|---|---|
| L1 | NOTICES-REVIEW 7: redo the notice review after every Billing or Play services update | Yes ([NOTICES-REVIEW §5](NOTICES-REVIEW.md#5-needs-ko--a-lawyer)) | Grok Bot |
| L2 | OPEN-7: watch list (UK rules 2027, Canada Bill C-34, Utah amendment) | No action now ([STORE §6.6](STORE.md#66-open-items-for-ko-lawyer-needed-unless-marked)) | Store brief |
| L3 | OPEN-8: copy the §6.5 research corrections into the research file? | Ko's call ([STORE §6.6](STORE.md#66-open-items-for-ko-lawyer-needed-unless-marked)) | Store brief |
| L4 | Accessibility automation (Maya tapping inside other apps) | Not on Play; only maybe in a separate direct build, which needs Ko's and Lead's sign-off ([STORE §5](STORE.md#5-decisions-for-ko) rows 1, 5; [OVERLAY-ACTIONS Part 4](OVERLAY-ACTIONS.md)) | Store brief |
| L5 | Bundle a Piper voice in the app, or keep it as a download? | Open ([VOICE](VOICE.md#questions-for-ko) Q2) | Voice doc |
| L6 | Age screen for people turning 18 this year: keep the "birthday already happened?" question, block that year, or ask for the full date | Built as the question today ([COMPLIANCE](COMPLIANCE.md#decisions-for-ko--lead) item 2) | Compliance doc |
| L7 | Keep the user's crisis message visible for the session, or hide it? | Open ([COMPLIANCE](COMPLIANCE.md#decisions-for-ko--lead) item 4) | Compliance doc |
| L8 | 32-bit phones: add armeabi-v7a to the Play build? | Not for now. The on-device model is 64-bit only, so it can't run on those phones. The doc gives the build flag "If Ko wants to reach 32-bit phones later" ([BUILD-ABIS](BUILD-ABIS.md)) | Build doc |

## 4. Already decided (for reference)

**Ko's own words**
- Play target audience: "Keep the Play target audience at 13+." (2026-10-29, [STORE §6.7a](STORE.md#67a-what-still-depends-on-18-after-kos-13-answer-2026-10-29)). This is now being re-asked as C1, because it conflicts with the 18+ age gate.
- Ko kept the "slightly flirty" line in CONTENT_POLICY ([LISTING §4](LISTING.md#4-decisions-for-ko-via-companion-lead) item 5). CONTENT_POLICY is unchanged.
- Four selectable adult companions ("Ko wants four selectable companions", [STORE §6.7](STORE.md#67-roster-four-adult-companions-and-what-changes-for-the-store)).

**Ko's decisions as reported by Lead (not in Ko's own words)**
- **CI is not running; keep merging on local builds.** GitHub Actions hasn't run on `main` for at least 30 commits, from `48a93a0` to `71a0d7f`: every Android CI job ended "failure" before its first step. GitHub's annotation says *"The job was not started because recent account payments have failed or your spending limit needs to be increased"* (job 123930116617; [PLAY_SUBMISSION status table](PLAY_SUBMISSION.md#status-at-a-glance) row G3). As reported by Lead, Ko has chosen to keep merging on local builds. Fixing CI billing is Ko's call. Until then, `check-site.sh`, the unit tests and `check-bundled-notices.sh` only run when someone runs them locally.

**Lead's decisions (Lead's, not Ko's)**
- Owners in the [PLAY_SUBMISSION status table](PLAY_SUBMISSION.md#status-at-a-glance) (per Companion Lead, 2026-10-30): **QA** runs the copyleft check on the real `playRelease` billing build (G4), after QA's flaky-test audit. **QA** records the overlay demo video (step 18) from a real phone run once Persona's chat-native work lands, and **Art** supplies the title card.
- Closed tests use the real billing build, and every closed tester is a licence tester. `forceUnlocked` is only for sideloaded APKs ([PLAY_SUBMISSION §6](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags), [PRICING §4](PRICING.md#4-closed-tests-licence-testers-or-forceunlocked)).
- Overlay: `specialUse` foreground service only, no microphone type. Hide keeps the service running and only Stop ends it. A long-press opens the in-app push-to-talk screen ([STORE §1.4](STORE.md#14-recommended-design-stays-approvable-on-play), [PLAY_SUBMISSION §1](PLAY_SUBMISSION.md#1-specialuse-foreground-service-for-mayas-overlay)).
- Saved reports on the phone are deleted after 90 days ([REPORTING §11](REPORTING.md#11-decisions-for-ko) decision 2b).
- Speech recognition stays on the phone unless the user opts in to online recognition ([VOICE](VOICE.md#questions-for-ko) Q3).

**Resolved, but the doc doesn't say who decided**
- The age screen stores only an "adult" flag and the check date, never the birth year ([COMPLIANCE](COMPLIANCE.md#decisions-for-ko--lead) item 1, "resolved").
