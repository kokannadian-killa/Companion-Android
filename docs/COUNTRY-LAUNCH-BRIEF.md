# Country launch brief for the lawyer (P7 / OPEN-1, with P8 and OPEN-5)

> **NOT LEGAL ADVICE.** This is a research brief to hand to a lawyer, written by the Store workstream. It collects what official pages said on one afternoon and what the repo says today. A lawyer decides what applies. Items marked **[UNVERIFIED]** were not confirmed from an official source in this pass.

- **Written:** 2026-10-30, sources fetched 13:41 to 13:45 MDT (America/Edmonton, UTC-6). All times are MDT.
- **Repo state:** `main` @ `7188cbe`. File:line references are to that commit.
- **Question it serves:** P7, "US + Canada only, or worldwide" ([KO-DECISIONS](KO-DECISIONS.md) lines 41-42 and 128), which is STORE OPEN-1 ([STORE §6.6](STORE.md#66-open-items-for-ko-lawyer-needed-unless-marked)). Linked: P8, Piper voices outside the US (KO-DECISIONS line 129; STORE.md:304, row 8b), and OPEN-5, EU AI marking and whether to sell in the EU.
- **Age paths:** "adult-only" is the app as built: the gate locks out anyone under 18 (`chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/AgeGate.kt:11`, `ADULT_AGE = 18`). "Teen-yes" is the C1 follow-up option where ages 13 to 17 can use the app with flirting off and under-13s stay blocked ([TEEN-MODE-IMPACT](TEEN-MODE-IMPACT.md) line 5; KO-DECISIONS lines 14-16). Nothing here picks a path.
- **Facts about the app the lawyer will need:** no accounts, no analytics, no ads and no tracking, and chats are not sent to the developer ([PRIVACY.md](PRIVACY.md):246 and :391). The developer is a solo developer in Alberta selling a paid app through Play (STORE OPEN-1). Content is held to PG-13 ([CONTENT_POLICY](CONTENT_POLICY.md); [LISTING](LISTING.md):322).

## 1. Which markets

The repo names these ([PRICING.md](PRICING.md):67): the **US** and **Canada** (OPEN-1), **Quebec** and **France** for French (STORE OPEN-9), the **EU** (AI Act row, STORE.md:341), the **UK** and **Ireland** (crisis lines, STORE.md:443), and **Australia** and **Japan** (fee rollout, PRICING.md:42). The PRICING table uses France, Ireland, Germany and Belgium as euro-area examples (PRICING.md:73-78). **New Zealand** is in this brief because the lead asked for it; no repo doc names it. No other market is named in STORE.

## 2. Play: can a Canadian developer sell a paid app there?

- **Merchant side:** Play's "Supported locations for developer and merchant registration" lists **Canada** as supporting both developer and merchant registration, default currency **CAD**. The same page says: "If your location supports merchant registration, Google Play customers must be in a supported location to purchase apps." ([Play Console Help 9306917](https://support.google.com/googleplay/android-developer/answer/9306917?hl=en), fetched 13:43.)
- **Buyer side:** the buyer-location list (paid apps, currencies, price ranges) is [play.google.com/supported-locations](https://play.google.com/supported-locations?hl=en). PRICING.md:65 records version 2026/01 with price ranges for USD, CAD, EUR (France, Ireland, Germany, Belgium), GBP, AUD and JPY. This pass could not re-read it: the page renders by script and the fetch returned only the header. **NZD and other euro countries: [UNVERIFIED]** in this pass.
- **Fees and tax:** PRICING.md:42-43 (10% + 5% for buyers in the US, EEA and UK from 2026-06-30 and in Australia and Japan from 2026-09-30; the 15% tier elsewhere, including Canada, if enrolled) and PRICING.md:73-78 (tax notes per country).
- **Where countries are set in Play Console:** still **[unverified]** ([PLAY-CONSOLE-RUNBOOK](PLAY-CONSOLE-RUNBOOK.md):203 and :242). STORE OPEN-1 notes Play can restrict countries but not US states.
- **Refunds through Play:** the developer can process refunds "pursuant to its policies and applicable laws". The page links a separate EEA and UK policy ([Play Help 2479637](https://support.google.com/googleplay/answer/2479637?hl=en), fetched 13:44). The EEA and UK page itself timed out: **[UNVERIFIED]**.

## 3. P8: the voice licence limit (applies to every market outside the US)

- **What ships:** three optional downloadable Piper voices, Kristin (US), LJ Speech (US) and Cori (UK) (`app/src/main/assets/licences/index.tsv:31`; [VOICE.md](VOICE.md):29-31).
- **The limit:** LibriVox says its recordings are "public domain in the USA, but not necessarily in other countries"; Kristin and Cori are trained on LibriVox. LJ Speech says "public domain in the US (and most likely other countries as well)". Status **outside the US is [UNVERIFIED]** ([PRIVACY.md](PRIVACY.md):206-210; STORE.md:304).
- **Options already on file** (STORE.md:304): (a) sell US-only at first, (b) legal advice on international use, (c) swap in voices with an explicit worldwide licence (none identified yet).
- **Per market:** the same open question for Canada, the UK, the EU, Australia, New Zealand and Japan. Cori is a UK-accent voice trained on LibriVox, so the UK sale carries the same question. This brief adds no new licence facts.

## 4. Per-market notes

Each row: what an official page said today, then what changes between the two age paths. "Applies" is a question for the lawyer, not a finding.

### 4.1 United States

- **Companion-chatbot laws:** already mapped state by state in [STORE §6.2](STORE.md#62-applicability-table) (STORE.md:332-340). Re-checked today:
  - **California SB 243** (Ch. 677; [leginfo](https://leginfo.legislature.ca.gov/faces/billNavClient.xhtml?bill_id=202520260SB243), fetched in this pass): an "operator" makes a platform available "to a user in the state" (§22601(e)); AI notice if a reasonable person would be misled (§22602(a)); a crisis protocol published on the operator's website (§22602(b)); rules for known minors (§22602(c)); reports from 2027-07-01 (§22603); the "may not be suitable for some minors" notice (§22604); private action, $1,000 per violation (§22605).
  - **New York GBL Art. 47:** §1701 (official, [nysenate.gov GBS/1701](https://www.nysenate.gov/legislation/laws/GBS/1701), read via search): an AI companion needs a protocol for detecting and addressing suicidal ideation and self-harm, with a referral to the 9-8-8 crisis line, a crisis text line or other crisis services (paraphrase). §1702 (official, [GBS/1702](https://www.nysenate.gov/legislation/laws/GBS/1702), fetched 13:43): a notice "at the beginning of any AI companion interaction which need not exceed once per day and at least every three hours …" that "the user is not communicating with a human". The §1700 definitions page timed out twice; the text matching STORE.md:324 was read only on a secondary copy. §1703 enforcement was not re-read: **[UNVERIFIED]**, STORE.md:335 has it.
  - Other states: secondary sources only (STORE.md:340, OPEN-6).
- **COPPA:** "Child means an individual under the age of 13" ([16 CFR 312.2, eCFR](https://www.ecfr.gov/current/title-16/chapter-I/subchapter-C/part-312/section-312.2), fetched 13:43). The same section defines "operator" and "personal information"; personal information includes persistent identifiers and voice files (paraphrase). The amended rule was published 2025-04-22 ([FTC](https://www.ftc.gov/legal-library/browse/federal-register-notices/16-cfr-part-312-coppa-final-rule-amendments)); general compliance falls 365 days after publication, which computes to **2026-04-22**; that date was computed here, not read on a fetched page **[UNVERIFIED]**.
- **Refunds:** no federal statutory refund rule for apps was fetched; Play's policy (§2) applies. **[UNVERIFIED]** for state rules.
- **Adult-only vs teen-yes:** both paths block under-13s, so COPPA's "child" group stays out either way. Teen-yes would mean the app knows some users are minors, which switches on the known-minor duties in SB 243 §22602(c), SB 1119, WA ESHB 2225 Sec. 4 and OR SB 1546 (4) ([STORE §6.7a](STORE.md#67a-what-still-depends-on-18-after-kos-13-answer-2026-10-29), STORE.md:500-519). The NY and CA crisis and AI-notice duties apply on both paths.

### 4.2 Canada (federal and Alberta)

- **Companion-chatbot law:** none in force found; Bill C-34 is a bill only (STORE.md:343, status **[UNVERIFIED]**). Not re-checked today.
- **PIPEDA consent and children:** the OPC, with the Alberta and BC commissioners, says consent must come from a parent or guardian for anyone unable to consent, and "the OPC takes the position that, in all but exceptional circumstances, this means anyone under the age of 13" ([OPC, Guidelines for obtaining meaningful consent](https://www.priv.gc.ca/en/privacy-topics/collecting-personal-information/consent/gl_omc_201805/), fetched 13:43). Whether PIPEDA or Alberta PIPA governs a solo Alberta developer whose app sends no chats to the developer is a lawyer question.
- **Refunds:** no Canadian or Alberta rule for digital goods was fetched. **[UNVERIFIED]**.
- **Adult-only vs teen-yes:** both paths block under-13s, so the OPC under-13 point is met either way. Teen-yes adds a duty to adapt any consent process to the user's maturity (same OPC page), if any personal information is collected at all.

### 4.3 Quebec (inside Canada; French)

- **Law 25 / Act respecting the protection of personal information in the private sector (P-39.1)** ([LégisQuébec](https://www.legisquebec.gouv.qc.ca/en/document/cs/P-39.1), up to date to 2026-10-15, fetched 13:43):
  - s. 4.1: personal information about a minor under 14 may not be collected from the minor without the consent of the person having parental authority or the tutor, unless collecting it is clearly for the minor's benefit (paraphrase).
  - s. 14: consent of a minor under 14 is given by the person having parental authority or the tutor; at 14 or over, by the minor or that person.
  - s. 9.1: a technological product with privacy settings must default to the highest level of confidentiality (paraphrase).
  - s. 8.2: where personal information is collected through technological means, a confidentiality policy must be published on the enterprise's website (paraphrase).
  - s. 90.12 and s. 91: administrative penalties up to $10,000,000 or 2%, and fines up to $25,000,000 or 4% (paraphrase; read the sections for the base).
- **French language:** French copy needs native-speaker review before selling in Quebec or France (STORE OPEN-9). Whether Quebec's Charter of the French language sets duties for app listings or software was **not researched [UNVERIFIED]**.
- **Adult-only vs teen-yes:** adult-only keeps under-14s out. Teen-yes admits 13-year-olds, which falls under s. 4.1 and s. 14 if the app collects any personal information from those users. Whether an on-device app that sends nothing to the developer "collects" anything is a lawyer question.

### 4.4 United Kingdom

- **Online Safety Act:** Ofcom (18 Dec 2025): a chatbot is outside the regime if it only allows interaction with the chatbot itself and no other users, does not search multiple websites or databases for its answers, and cannot generate pornographic content. Ofcom says any change is for the UK Government and Parliament (paraphrase). ([Ofcom](https://www.ofcom.org.uk/online-safety/illegal-and-harmful-content/ai-chatbots-and-online-regulation-what-you-need-to-know), fetched 13:42.) The watch items (OSA s.216A powers, 2027 regulations) are in STORE.md:342 and OPEN-7, not re-checked today.
- **UK GDPR Art. 8:** for information society services offered directly to a child on the basis of consent, processing is lawful for a child aged 13 or over; below 13, parental consent is needed (paraphrase). Since 29 Apr 2026 the Secretary of State may change the age by regulations to between 13 and 16 (Art. 8(2A), inserted by the Children's Wellbeing and Schools Act 2026) ([legislation.gov.uk](https://www.legislation.gov.uk/eur/2016/679/article/8), fetched 13:43).
- **ICO Children's Code (Age appropriate design code):** applies to "information society services likely to be accessed by children", where a child is "a person under 18". For a service meant to be adult-only, the ICO says the focus should be on preventing access, "in which case this code does not apply". "Likely" means more probable than not. A non-UK service is covered if it offers the service to users in the UK ([ICO, Services covered by this code](https://ico.org.uk/for-organisations/uk-gdpr-guidance-and-resources/childrens-information/childrens-code-guidance-and-resources/age-appropriate-design-a-code-of-practice-for-online-services/services-covered-by-this-code/), fetched 13:43).
- **Refunds:** the Consumer Contracts Regulations 2013 reg. 37: digital content not on a tangible medium may not be supplied in the 14-day cancellation period unless the consumer "has given express consent" and "has acknowledged that the right to cancel the contract … will be lost" ([legislation.gov.uk](https://www.legislation.gov.uk/uksi/2013/3134/regulation/37), fetched 13:44). Google is merchant of record for UK VAT (PRICING.md:77); who owes this duty through Play is a lawyer question.
- **Crisis line:** Samaritans 116 123 (STORE.md:443).
- **Adult-only vs teen-yes:** this is the market where the path matters most on paper. Adult-only: the ICO says the focus is preventing access, and the reasons should be documented. Teen-yes: the app would be "likely to be accessed by children", so the code's standards apply. The OSA position does not depend on the path.

### 4.5 EU / EEA (examples: France, Ireland, Germany, Belgium)

- **AI Act Art. 50** (official text on the Commission's [AI Act Service Desk](https://ai-act-service-desk.ec.europa.eu/en/ai-act/article-50), "based on the EUR-Lex consolidated version of the AI Act as at 27 July 2026", fetched 13:42):
  - 50(1): providers must ensure people are told that the other side of the conversation is an AI system, unless that is obvious (paraphrase).
  - 50(2): providers of systems "generating synthetic audio, image, video or text content, shall ensure that the outputs of the AI system are marked in a machine-readable format and detectable as artificially generated or manipulated" (OPEN-5: on-device text and TTS audio).
  - 50(5): information "in a clear and distinguishable manner at the latest at the time of the first interaction or exposure".
  - **Dates:** Art. 111(4), marked "NEW" from the Digital Omnibus on AI: systems "placed on the market before 2 August 2026" must comply with 50(2) "by 2 December 2026" ([Service Desk, Art. 111](https://ai-act-service-desk.ec.europa.eu/en/ai-act/article-111), fetched 13:42). A new app placed on the market now gets no such grace. Art. 113: "It shall apply from 2 August 2026" ([Service Desk, Art. 113](https://ai-act-service-desk.ec.europa.eu/en/ai-act/article-113), re-fetched 13:52 MDT, now loading). The Omnibus is Regulation (EU) 2026/1744 of 8 July 2026 ([Publications Office record](https://op.europa.eu/en/publication-detail/-/publication/b459c07f-86fb-11f1-bf5e-01aa75ed71a1), fetched 13:52 MDT). Full marking analysis, Code of Practice and per-surface plan: [EU-AI-OUTPUT-MARKING-SPEC](EU-AI-OUTPUT-MARKING-SPEC.md).
- **GDPR age of digital consent:** the Commission: "The age threshold for obtaining parental consent varies between 13 and 16 years, depending on the age established in each EU Member State. Check with your National Data Protection Authority." The page cites GDPR Articles 8 and 12 and asks for reasonable efforts to verify consent ([European Commission](https://commission.europa.eu/law/law-topic/data-protection/rules-business-and-organisations/legal-grounds-processing-data/are-there-any-specific-safeguards-data-about-children_en), fetched 13:42). The per-country ages for France, Ireland, Germany and Belgium were **not fetched [UNVERIFIED]**; GDPR on EUR-Lex was blocked as above.
- **Refunds:** Your Europe: a 14-day right of withdrawal for online purchases, which does not apply to "online digital content, such as a song or movie, that you started downloading or streaming after you expressly agreed to lose your right of withdrawal by starting the performance" ([Your Europe](https://europa.eu/youreurope/citizens/consumers/shopping/returns/index_en.htm), fetched 13:44). The directive article itself was not read (EUR-Lex blocked).
- **Adult-only vs teen-yes:** Art. 50 applies the same on both paths. GDPR Art. 8 matters only where consent is the legal basis and the developer processes personal data; teen-yes would admit users below the 16 threshold some states use. Whether the developer is a controller at all for an on-device app is a lawyer question.

### 4.6 Australia

- **Online Safety Codes (Age-Restricted Material Codes):** the codes for designated internet services (the page says this "also covers generative AI services") took effect on **9 March 2026**. eSafety: "AI companion chatbots capable of generating sexually explicit, high-impact violence or self-harm material need to confirm someone is 18 or older before" access to that material. Also: "Services with AI companion chatbot features must also assess and address the risk of children generating sexually explicit material, self-harm material and high-impact violence – either through age-checks or strong safety guardrails, depending on what is appropriate." Penalties "up to $54.6 million per breach". eSafety names AI chatbots as its first 2026 priority ([eSafety FAQ](https://www.esafety.gov.au/industry/codes/faq-access-to-online-porn-and-other-adult-content), last updated 21/09/2026, fetched 13:43; [Industry codes](https://www.esafety.gov.au/industry/codes), fetched 13:43).
- **Privacy:** the same FAQ says the OAIC's Children's Online Privacy Code is "expected by 10 December 2026". Not researched further **[UNVERIFIED]**.
- **Refunds:** ACCC: a major problem gives a right to a refund or replacement (paraphrase; [ACCC, Repair, replace, refund, cancel](https://www.accc.gov.au/consumers/problem-with-a-product-or-service-you-bought/repair-replace-refund-cancel)). In an ACCC case on digital games: "No matter where in the world a company has its headquarters, if it is selling to Australian consumers, the Australian Consumer Law applies" ([ACCC media release](https://www.accc.gov.au/media-release/sony-to-pay-35-million-penalty-for-misrepresenting-playstation-gamers-rights)). Both read from search-result extracts, not full page fetches: **[UNVERIFIED wording]**.
- **Adult-only vs teen-yes:** whether the app is "capable of generating" the listed material (content is held to PG-13 by CONTENT_POLICY, but a local model generates it) decides which branch applies. Whether the current birth-year screen counts as an 18+ check under the codes is **[UNVERIFIED]**. Teen-yes would rest on "strong safety guardrails". Either way, a lawyer should read the Designated Internet Services code itself, which this pass did not open.

### 4.7 New Zealand

- **Privacy Act 2020:** 13 information privacy principles, plus IPP 3A (notice of indirect collection) in force from 1 May 2026 ([Privacy Commissioner](https://www.privacy.org.nz/privacy-act-2020/privacy-principles/), fetched 13:44).
- **AI-companion or online-safety law:** none looked for in depth; **[UNVERIFIED]** that none exists.
- **Refunds:** not researched **[UNVERIFIED]**.
- **Play:** NZ supports merchant registration (Play Help 9306917); buyer-side paid-app availability not re-read (§2).
- **Adult-only vs teen-yes:** no age-specific rule found in this pass.

### 4.8 Japan

- **Not researched in this pass.** The repo names Japan only for the fee rollout and price range (PRICING.md:42, :65). Privacy law, any AI law and consumer refund rules are all **[UNVERIFIED]**. Japanese-language listing and copy do not exist.

## 5. Questions for the lawyer

1. **Reach (OPEN-1).** For an on-device app sold through Play by a solo Alberta developer, which of these regimes reach the developer in practice: California and New York, the EU AI Act, UK GDPR and the Children's Code, Quebec P-39.1, Australia's codes?
2. **Controller or not.** With no accounts, no analytics and chats never sent to the developer (PRIVACY.md:246), is the developer a "controller" (GDPR, UK GDPR), an "operator" that "collects or maintains personal information" (COPPA), or an enterprise that "collects" personal information (Quebec s. 4.1)?
3. **P8 voices.** Can the three LibriVox and LJ Speech voices be offered outside the US (STORE.md:304)? If not, is US-only voices plus worldwide text a workable split?
4. **EU Art. 50(2) (OPEN-5).** Does on-device text and Piper audio need machine-readable marking, and what counts as enough? Does any SME or open-source relief apply? Selling in the EU from day one, or later?
5. **UK Children's Code.** On the adult-only path, is the current birth-year gate plus documentation enough to treat the app as not "likely to be accessed by children"? On teen-yes, which of the code's standards need work?
6. **Australia.** Is the app "capable of generating" sexually explicit, self-harm or high-impact violence material under the Designated Internet Services code? If so, what 18+ check would satisfy the code for an app with no accounts?
7. **Quebec.** On teen-yes, does s. 4.1 or s. 14 need parental consent for 13-year-olds? Does the French-language Charter impose anything on the listing or app?
8. **Refunds.** Through Play, who owes the EU withdrawal and UK reg. 37 duties, the developer or Google? Does the refund note on the under-age block screen ([TEEN-MODE-IMPACT](TEEN-MODE-IMPACT.md) row A4) need country-specific wording?
9. **New York and other states.** Confirm §1700 definitions and §1703 enforcement from the official text, and the secondary-only states (OPEN-6).
10. **Japan and New Zealand.** Anything that blocks a paid companion app in either, before any localisation work?
11. **EU marking details.** Questions Q1–Q7 in [EU-AI-OUTPUT-MARKING-SPEC §8](EU-AI-OUTPUT-MARKING-SPEC.md#8-questions-for-the-lawyer): text watermark for replies over 200 tokens, on-device, live TTS under the ephemeral exception, signing the Code and SME relief, the copy prefix, tool-written reminders and notes, and the disclosure rhythm.

## 6. Suggested first wave (my suggestion, not legal advice)

This is a suggestion for discussion with the lawyer, based only on what is above.

- **Wave 1: Canada (English) and the US.** The app was designed against the US state laws (STORE §6.2-§6.3), Canada has no companion-chatbot law in force (STORE.md:343), and crisis lines exist for both (STORE.md:440-442). Open items: P8 voices for Canada, and Quebec (French copy review, OPEN-9; s. 4.1 on teen-yes). Possible split: Canada and US with French off until OPEN-9 is done, if the lawyer agrees.
- **Wave 2: UK and Ireland.** Ofcom says this kind of chatbot is outside the OSA today, and Samaritans covers both. Depends on the age path (Children's Code), P8 (the UK Cori voice) and, for Ireland, the EU items below.
- **Later: EU, Australia, New Zealand, Japan.** EU waits on OPEN-5 (Art. 50(2) marking, in force for new apps) and per-country consent ages. Australia waits on a read of the Designated Internet Services code, given eSafety's 2026 focus on AI chatbots. New Zealand and Japan were not researched enough to suggest anything.

## 7. What this pass could not verify

- EUR-Lex (GDPR, AI Act, Digital Omnibus, Consumer Rights Directive): every fetch returned HTTP 202 with an empty body (a bot check). Official Commission pages were used instead.
- AI Act Art. 113 on the Service Desk: HTTP 429 at 13:42; it loaded on a re-fetch at 13:52 MDT (see §4.5).
- NY GBL §1700 and §1703 on nysenate.gov: timed out twice (§1701 and §1702 did load).
- Play buyer-location list: script-rendered; not re-read. Play EEA/UK refund page: timed out.
- ACCC wording: from search extracts. FTC COPPA compliance date: computed, not read.
- Not researched: per-country EU consent ages, Quebec French-language duties, NZ online-safety or refund law, all of Japan, Canadian and US refund law.
