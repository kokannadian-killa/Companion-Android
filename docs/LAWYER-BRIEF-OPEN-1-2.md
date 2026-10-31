# Lawyer brief: OPEN-1 and OPEN-2 (one page for Ko)

> **How to use this:** give this page, with [COUNTRY-LAUNCH-BRIEF](COUNTRY-LAUNCH-BRIEF.md), to a lawyer in Canada, and ask whether any US-state or EU question needs a lawyer licensed there. **This is not legal advice.** It collects what the repo says and the sources the repo already cites. The lawyer decides what applies. Written 2026-10-31 against `main` @ `a08a8c4`; file:line references are to that commit.

These are the two most urgent legal items ([STORE.md](STORE.md):311, row 15). Both are defined in [STORE §6.6](STORE.md#66-open-items-for-ko-lawyer-needed-unless-marked) (STORE.md:462-463).

**Facts that apply to both:**
- There are no accounts, no analytics, no ads and no tracking, and chats are not sent to the developer ([PRIVACY.md](PRIVACY.md):246).
- The app does download its chat model and optional voices. Those hosts see the phone's IP address ([PRIVACY.md](PRIVACY.md):73).
- The app is sold on Google Play by a solo developer in Alberta (STORE.md:462).
- The app is 18+ today (`chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/AgeGate.kt:11`). Whether ages 13–17 may use it is still open (C1, [KO-DECISIONS](KO-DECISIONS.md) item 1).

## OPEN-1: Where can we launch, and which laws reach us?

- **The question:** how far US-state and EU laws reach a solo developer in Alberta selling through Play, and how they would be enforced. Do we launch in the US and Canada only, or worldwide (STORE.md:462; Ko decision P7)?
- **Why it matters:**
  - It holds up the country list in Play Console, and with it which local prices matter (KO-DECISIONS item 4, P7).
  - Play can restrict countries but not US states (STORE.md:462). Selling in the US means every state's companion-chatbot law could apply at once.
  - Some of those laws let users sue. California SB 243 allows a private action for "$1,000 per violation" (§22605; STORE.md:332), and Oregon SB 1546 the same (STORE.md:337).
- **What we already know:**
  - The laws are mapped in [STORE §6.2](STORE.md#62-applicability-table) (STORE.md:332-343). The app was built to those requirements, with their status in [STORE §6.3a](STORE.md#63a-status-on-main-be2f783-after-pr-59-re-checked-2026-10-29-at-d7fe5ad-after-55-and-61-then-at-32a8ca3-after-62-64-66-68-and-71).
  - Canada has no companion-chatbot law in force; Bill C-34 is a bill only (STORE.md:343).
  - Country-by-country notes (US, Canada, Quebec, UK, EU, Australia, New Zealand, Japan) are in [COUNTRY-LAUNCH-BRIEF §4](COUNTRY-LAUNCH-BRIEF.md#4-per-market-notes).
  - A suggested first wave (Canada in English and the US, then the UK and Ireland) is in [§6](COUNTRY-LAUNCH-BRIEF.md#6-suggested-first-wave-my-suggestion-not-legal-advice). It is marked "not legal advice".
- **What we ask the lawyer:**
  - (1) [COUNTRY-LAUNCH-BRIEF §5](COUNTRY-LAUNCH-BRIEF.md#5-questions-for-the-lawyer) Q1 (reach) and Q2 (whether the developer is a "controller" or "operator" when chats stay on the phone).
  - (2) If we sell in the US, is the current build enough for the state laws already in force, given that states can't be excluded?
  - (3) Which first-wave country list would you advise?
- **What Ko must decide or provide:**
  - Pick and engage the lawyer.
  - Give the lawyer the facts only Ko knows: how the app is sold (for example as an individual or through a company; the repo doesn't record this), and whether Ko is registered for GST/HST (KO-DECISIONS item 3).
  - After the advice, choose the countries (P7).

## OPEN-2: Crisis-referral counts when we collect no data

- **The question:** three US-state laws expect the operator to report how many crisis-referral notices the app showed. We collect no data, so we don't know that number. Is "we collect no data, so the count isn't known to us" acceptable? Or do we need an opt-in, anonymous yearly count, which would change the privacy promise (STORE.md:463)?
- **Why it matters:** it decides whether the app must start sending something to the developer.
  - That would change the privacy policy ([PRIVACY.md](PRIVACY.md):246) and the Play Data safety form ([DATA_SAFETY.md](DATA_SAFETY.md):232).
  - The current rule is "Don't add telemetry" (STORE.md:375, R13).
  - Getting it wrong could mean a missed state report, or a privacy promise that's no longer true.
- **What we already know:**
  - **California SB 243 §22603:** "Beginning July 1, 2027", an annual report to the Office of Suicide Prevention with the number of crisis-referral notifications and no "identifiers or personal information about users" (STORE.md:332).
  - **Washington ESHB 2225 Sec. 5:** in force 2027-01-01. The protocol must be disclosed "on their website … and within any mobile … application", including "the number of crisis referral notifications issued to users in the preceding calendar year" (STORE.md:336).
  - **Oregon SB 1546 (5):** "Not later than December 31 of each year", a public report with the number of referrals (STORE.md:337). The 2027-01-01 date is from a secondary source.
  - **Built today:** only an on-phone count, shown to the user as "Crisis cards shown on this phone: N" in Settings › Safety (`app/src/main/kotlin/com/kokannadian/companion/app/safety/SafetyScreens.kt:160`).
    - It is stored as `crisis_referrals_shown` (`app/src/main/kotlin/com/kokannadian/companion/app/safety/SafetyPrefs.kt:51`, `:61`) and never leaves the phone (STORE.md:404).
    - The privacy policy discloses it ([PRIVACY.md](PRIVACY.md):257).
- **What we ask the lawyer:**
  - (1) For each of CA §22603, WA Sec. 5 and OR (5): is "count not known to us" an acceptable answer? If not, what's the minimum that complies?
  - (2) If a count must be sent: would an opt-in, anonymous yearly count be enough, and what would the privacy policy and Data safety form have to say?
  - (3) Does the on-phone count help with anything, for example WA's in-app disclosure?
  - (4) Which first report or disclosure date applies to an app launched in 2026 or 2027?
- **What Ko must decide or provide:**
  - Engage the lawyer (the same one as OPEN-1, if possible).
  - After the advice, choose between keeping "no data" or adding an opt-in count. The second option changes the privacy promise, so only Ko can approve it.
  - Confirm whether we sell in California, Washington and Oregon at all. That is the US part of OPEN-1.
