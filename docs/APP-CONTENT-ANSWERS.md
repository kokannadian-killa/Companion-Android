# APP-CONTENT-ANSWERS.md: draft answers for every Play Console "App content" declaration

**DRAFT for Ko — not submitted.** Nothing here has been entered in Play Console. **[NOT LEGAL ADVICE]** throughout.

Written 2026-10-30 (America/Edmonton) against `main` @ `c8d50f5`. **Re-checked at `cc5c809`** (2026-10-30, about 11:10 MDT, after #144, #150, #157 and #164): §1.1 and §1.2 line numbers, §11, §12 and §14.4. No answer changes; the one new permission, `ACCESS_NETWORK_STATE`, is normal and needs no form (§14.4). PC/13161072, PC/9214102, PC/13392821 and PC/9859655 were re-read with `curl` then, and the quotes below are still on them. Every Help page was read live on 2026-10-30 with `curl` (copies are in `/tmp/app-content/`).

**Re-checked at `c04b0d8`** (2026-10-30, about 15:30 MDT, after #143 device guards; #194 and #196 still **open** on GitHub): see §17. **No answer changes.** Line numbers in §1.2 ("Unrestricted internet", "Which build to rate") and §14.4 refreshed for `c04b0d8`. #194 (TTS audio never stored) and #196 (AI-written label) were then described only as pending, never as live.

**Update at `2506457`** (2026-10-30, about 16:20 MDT): #194 **merged** as `2506457`, so its marker is flipped in §17 (tests and VOICE.md only; **no answer changes**). #196 was then still pending.

**Update at `0c6e261`** (2026-10-30, about 18:00 MDT): #196 **merged** as `0c6e261`, so its markers are flipped in §17. Only model tool-call items are labelled. **No answer changes.**

**Conventions**
- **[UNVERIFIED]**: anything we can't see without a Console login, including the IARC questions themselves, or anything Google doesn't state publicly.
- **[KO DECISION]** marks open items in [KO-DECISIONS.md](KO-DECISIONS.md): C1 audience, C2 name, C10/C11 price and product, C12 trial, C13 overlay, C14 reviewer access, C16 rating target.
- **Lead's** decisions are labelled as Lead's, not Ko's.
- **Exact question wording.** Where we quote a Console question exactly, it comes from Google's [Policy Declarations in the App Store Review API](https://developers.google.com/android-publisher/app-store-review/policy-declarations) ("API decl." below; page "Last updated 2026-10-21 UTC"). That page lists the question text for Health, Advertising ID, Government apps, Finance, Sign-in details, Privacy policy, Target audience, Ads, Child safety and News. That it matches the Console form word for word is **[UNVERIFIED]**.
- **Where things live.** The App content page is *"Monitor and improve > Policy and programs > App content"* ([Prepare your app for review, PC/9859455](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en)).
- **Not repeated here:**
  - the privacy policy URL: [LISTING.md §3](LISTING.md), C5/C7;
  - Data safety: [DATA_SAFETY.md](DATA_SAFETY.md) (§9 below only cross-references it);
  - the AI label on store images: [PLAY_SUBMISSION §3.3](PLAY_SUBMISSION.md).

## Summary: key answers

| Declaration | Draft answer | Blocked by | § |
|---|---|---|---|
| Content rating (IARC) | Answer for the worst case, with Light flirting **on** and the real model. Likely result: ESRB Teen, PEGI 12, USK 12, ClassInd 12, IARC 12+ | C16; retake when the model ships (7c) | 1 |
| Ads | **No, the app does not contain ads** | — | 2 |
| Advertising ID | **No** | — | 3 |
| Sign-in details | **Yes, part of the app is restricted** (a one-time product). This **contradicts** PLAY_SUBMISSION §3.2 Option A | C14 | 4 |
| Target audience | **A:** 18 and over only, with Restrict Minor Access. **B:** 13–15, 16–17 and 18+, with a teen mode | **C1** | 5 |
| News | Not a news app (the form shouldn't be shown) | — | 6 |
| Government apps | **No** | — | 7 |
| Financial features | **The app does not provide any financial features** | — | 8 |
| Health apps | **The app does not have any health features** (a judgement call) | — | 9 |
| Data safety | See [DATA_SAFETY.md](DATA_SAFETY.md) | C8, C9 | 10 |
| Foreground service | Special use, `floating_companion_overlay`, plus the text and video | **C13** | 11 |
| `SCHEDULE_EXACT_ALARM` | No Console form found; text ready in case Play asks | — | 12 |
| `SYSTEM_ALERT_WINDOW` | No Console form found; granted on Android's own settings page | C13 | 13 |
| Other (AI content, photo/video, Health Connect, child safety, permissions form) | AI policy: comply plus in-app report; everything else doesn't apply | — | 14 |

---

## 1. Content rating (IARC questionnaire)

**What Play says.**
- *"Your app's content ratings are assigned by separate rating authorities and determined by your questionnaire responses."*
- *"Misrepresentation of your app's content may result in its removal or suspension."*
- You must retake the questionnaire for *"All app updates where there has been a change to your content or features that would affect the responses to the questionnaire"*.

Source for all three: [Content rating requirements, PC/9859655](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en).

**The questions are behind the login.** *"Developers can only access the questionnaire through a participating digital storefront's ingestion portal. The questionnaire is not available outside of those storefronts."* ([IARC FAQ](https://www.globalratings.com/faq/)). So every **area** name below is our mapping, not IARC's wording, and is **[UNVERIFIED wording]**. The **category** is likely "All Other App Types" **[UNVERIFIED]**. This extends the earlier drafts in [LISTING.md §2](LISTING.md#2-iarc-content-rating-questionnaire-draft-answers) and [PLAY_SUBMISSION §4](PLAY_SUBMISSION.md#4-iarc-content-rating-summary). Where they disagree, this doc gives the newer answer and says why.

### 1.1 The Light flirting setting (checked in code)

- **It exists, and it's off by default.**
  - The default comes from `app/src/main/kotlin/com/kokannadian/companion/app/settings/CompanionSettings.kt:75` (`it[FLIRTING] ?: false`).
  - The toggle is in Settings › Companion (`CompanionSection.kt:104-118`).
  - Its label is `strings.xml:108-109`: "Light flirting" / *"Off by default. When on, light flirting only if you start it, always PG-13."*
- **What turning it on changes:**
  - The model prompt switches to `PersonaPrompt.FLIRTING_ON` (`chat/.../PersonaPrompt.kt:77-78`): *"Light, playful flirting is okay only if the user starts it. Never explicit, always PG-13"*. When it's off, the prompt uses `FLIRTING_OFF` (line 74).
  - It also switches the scripted tool lines to their flirty pool (`chat/.../persona/PersonaLines.kt:61`; `app/.../chat/ChatSession.kt:209-219`, `:261-262`).
- **What it can never turn on:** explicit content. The safety filter still applies, and flirting is off for the rest of the session after a crisis (`ChatController.kt:133`, `:789`, `:812`).
- **The rule this implies.** It's a user toggle, so flirting content is reachable by anyone who installs the app. IARC asks about the content in the product (IARC terms: responses must *"take into account all content in your product"*, [IARC Terms](https://web.iarcservices.com/Terms)). So **answer with flirting ON**, as [STORE.md §6.7](STORE.md) and LISTING §2 already say.
- **Not a contradiction.** CONTENT_POLICY.md describes a *"slightly flirty friend"* (line 3), while the code is stricter: flirting is opt-in and off by default. CONTENT_POLICY stays unchanged.

### 1.2 Draft answers by area **[UNVERIFIED wording]**

| Area | With flirting ON (**submit this**) | Flirting OFF only (for comparison) | Grounding |
|---|---|---|---|
| Violence | No violent imagery. Text references: **mild or fantasy only** | Same | CONTENT_POLICY: "mild cartoon peril in jokes"; weapons instructions are banned |
| Sexuality / nudity | Nudity and sexual content: **No**. Suggestive themes or sexual references in dialogue: **Yes, mild** | Suggestive: **No** | `PersonaPrompt.FLIRTING_ON` vs `FLIRTING_OFF`; CONTENT_POLICY bans sexual content and nudity |
| Language | **Mild** | **Mild** | CONTENT_POLICY: "Mild language at PG-13 level". An LLM can produce it, so declare it |
| Controlled substances | Depiction or encouragement: **No**. References in conversation: **Yes, references only** | Same | A chatbot may mention alcohol if the user does; instructions are banned (CONTENT_POLICY) |
| Gambling / simulated gambling | **No** | **No** | There are no wagers, loot boxes or random items |
| Users interact or communicate | **No** (it's chat with an on-device AI, not with other users) | Same | No user-to-user feature. **[UNVERIFIED]** how IARC treats AI chat: if a question just says "chat", disclose it and say it's with an AI |
| User-generated content shared with others | **No** | Same | Reports leave the phone only by the user's own email ([REPORTING.md](REPORTING.md)); nothing is published |
| Location sharing | **No** | Same | No location permission in any manifest (§14.4) |
| Digital purchases | **Yes** (one-time unlock) | Same | `PlayStoreBillingClient.kt:72,109` uses `ProductType.INAPP` only. **[KO DECISION]** C10/C11 decide the price and product, not whether a purchase exists |
| Unrestricted internet | **No** | Same | No browser or search. `INTERNET` (`chat/src/main/AndroidManifest.xml:9`) is used for optional downloads only: Piper voices (`voice/.../piper/VoiceDataDownloader.kt`) and the chat model (release builds, only after the user taps Download: `app/.../chat/ChatViewModel.kt:176-181` → `chat/.../llm/ModelSetup.kt:166-174` (prompt, then the download behind the approval; lines at `c04b0d8`); re-checked at `cc5c809`, DATA_SAFETY.md §5) |
| Generative AI (if asked) | **Yes**: conversational AI text, on-device, filtered, reportable | Same | No IARC AI question confirmed **[UNVERIFIED]**; the Play AI policy is §14.1 |

**Which build to rate.** ~~Today's chat is `EchoLlmBackend` (`ChatSession.kt:113`), so generated content doesn't exist yet.~~ **Updated at `a760f76`:** every release build has the on-device model (`chat/build.gradle.kts:10-14`, `:30-38`), and its replies come from `LocalLlmBackend` (`ChatSession.kt:186` at `c04b0d8`); `EchoLlmBackend` is only the debug placeholder (`ChatSession.kt:149`, `fallbackAllowed = !nativeCompiledIn`; LISTING.md §1.0). Rate the real-model build, because that's what the closed test needs ([PLAY_SUBMISSION](PLAY_SUBMISSION.md) step 7c). If an echo build is ever uploaded first, **retake** the questionnaire when the model lands (PC/9859655, above).

### 1.3 Likely rating by region **[UNVERIFIED: IARC calculates it; these are our reading of the published descriptions]**

The descriptions are quoted from [PC/9859655](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en), section "Exploring rating authorities and descriptions".

| Authority (where) | Flirting ON (submitted) | Flirting OFF only | Why (quoted) |
|---|---|---|---|
| **ESRB** (Americas) | **Teen** (E10+ possible) | **E10+** | E10+: *"mild language and/or minimal suggestive themes"*. Teen: *"suggestive themes, crude humor … infrequent use of strong language"* |
| **PEGI** (Europe, Middle East) | **PEGI 12** | **PEGI 12** (7 possible) | PEGI 12: *"Any bad language in this category must be mild"* |
| **USK** (Germany) | **USK 12** (6 possible) | **USK 6** | 6+: *"a low accumulation of mild cursing or subtle erotic innuendo"*. 12+: *"some explicit language, sexual contents"* |
| **ClassInd** (Brazil) | **12+** | **10+** | 10+: *"mildly offensive swearing … tobacco/alcohol references"*. 12+: *"sexual dialogs or references"* |
| **ACB** (Australia) | **Not issued**; Australia gets the IARC Generic rating | Same | *"Australian Classification Board ratings are only issued for games … For other apps, we'll assign ratings described in the 'Other countries' category."* (Only true if the category is a non-game one **[UNVERIFIED]**) |
| **IARC Generic** (everywhere else) | **12+** | **12+** | 3+: *"Bad language is not permitted."* 12+: *"mild language and simulated gambling are also permitted"* |
| Google Play Rating (South Korea and Russia apps) | Likely 12+ **[UNVERIFIED]** | Same | Same page; Google maps it |

- **Interactive Elements** expected: "In-App Purchases" only. IARC adds them for *"in-game purchases …, interact with other users, share users' location, and access the Internet"* ([How IARC works](https://www.globalratings.com/how-iarc-works/)).
- **Matches the target.** This matches **C16**'s target (Teen / PG-13, declaring mild suggestive themes) and CONTENT_POLICY's "Target rating: Teen / PG-13". If the Summary page shows Everyone/3, re-check the language and suggestive answers before submitting: an under-rating is misrepresentation.
- **The rating doesn't depend on C1.** It describes content, not audience ([STORE.md §6.7](STORE.md)). Under C1 option B, teens would get teen mode, but the app's single rating still has to cover the adult setting (§5.2).

---

## 2. Ads

- **Question** (API decl. §8): *"Does the app contain ads? Check the Ads policy to make sure the app is compliant."*
- **Answer: "No, the app does not contain ads".**
- **Grounding.**
  - There's no ads SDK in `releaseRuntimeClasspath` ([PRIVACY.md](PRIVACY.md) Part A).
  - The get-app offers (PR #71, `GetAppTool`) open the Play Store page of an app **the user asked for**. That isn't paid placement or house ads.
  - Help: *"The 'Contains ads' label isn't meant to cover … offers to make in-app purchases or upgrades"* ([PC/9859455](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en)). So the paywall isn't an ad.

## 3. Advertising ID

- **Question** (API decl. §2): *"Does the app use advertising ID? This includes any SDKs that the app imports that use advertising ID."*
- **Answer: No.**
- **Grounding.**
  - No source manifest declares `com.google.android.gms.permission.AD_ID` (`rg` over `*/src/main/AndroidManifest.xml`).
  - The merged release manifest has none either ([PLAY_SUBMISSION §0](PLAY_SUBMISSION.md#0-what-the-build-does-today-read-first)). Re-check the `-PplayBilling=true` AAB, because Help says SDK manifests can merge `AD_ID` in *"by default, even if you don't explicitly declare the permission"* ([PC/6048248](https://support.google.com/googleplay/android-developer/answer/6048248?hl=en)).
  - The follow-up purpose question only appears after a Yes.

## 4. Sign-in details (formerly "App access")

- **Question** (API decl. §5): *"Is any part of the app restricted?"*
- **Helper text:**
  - *"Yes: If the app includes any of the following: … payments, such as one-time products, memberships, subscriptions, and / or access tiers …"*
  - *"No: If … no part of the app is restricted; no account sign in required …; no account sign in required and no content requires payment."*
- **Draft answer: Yes.** After the trial (3 days or 50 messages, `licensing/.../TrialConfig.kt:6-19`; C12), chat is behind the one-time product (§1.2).
- **What to enter.** Use PLAY_SUBMISSION §3.2's instructions text. It covers the age screen, the report path and the trial. Add how a reviewer continues past the trial.
  - Play's account-based option (licence testers) is **[UNVERIFIED]** for reviewers.
  - **[KO DECISION] C14.**
- **⚠ CONTRADICTION.** [PLAY_SUBMISSION §3.2](PLAY_SUBMISSION.md) recommends Option A (*"All functionality is available without special access"*, relying on the trial). The current helper text puts one-time products under **Yes**. **Recommend changing to Yes**; this is flagged, not edited in PLAY_SUBMISSION.

## 5. Target audience and content (two C1 variants)

- **Questions** (API decl. §7):
  - *"What are the target age groups of the app?"* The choices are 5 and under, 6-8, 9-12, 13-15, 16-17 and 18 and over, and *"A consecutive set of age bands must be selected."*
  - *"Restrict users that Google has determined to be minors from the app (optional)"*, which is *"Shown if only … 18 and over … is selected"*.
  - The COPPA/GDPR certification and the Teacher Approved questions are *"Required if any age group 12 and under is selected"*. Neither variant selects one.
- **Prerequisites.** Help: *"Before filling out the 'Target audience and content' section, you must have declared whether or not your app contains ads and provided instructions for app access"* ([PC/9859655](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en)). So do §2 and §4 first.

**[KO DECISION] C1 (CONFLICT kept).** Ko said 13+ (2026-10-29), but the built age gate locks out under-18s:
- `chat/.../compliance/AgeGate.kt:11` sets `ADULT_AGE = 18`;
- `ComplianceCopy.UNDER_AGE_TITLE` says *"This app is for ages 18 and over"*;
- [SAFETY.md](SAFETY.md) "Age" says the same.

Lead is asking Ko to pick A or B. Lead's earlier advice (Lead's, not Ko's) was 18+.

### 5.1 Variant A: 18+ only (matches today's build)

- **Tick:** "18 and over" only, and **tick Restrict Minor Access**.
  - Help: *"users determined to be under 18 will not be able to search for, download or purchase the app"* ([Target audience, PC/9867159](https://support.google.com/googleplay/android-developer/answer/9867159?hl=en)).
  - It isn't mandatory for us. The [Age-Restricted Content and Functionality policy, PC/16302250](https://support.google.com/googleplay/android-developer/answer/16302250?hl=en) requires it only for real-money gambling, dating or matchmaking as *"core functionality"*, random stranger chat and anonymous communication. It's voluntary and matches R7 ([COMPLIANCE.md](COMPLIANCE.md)).
- **Families policy:** doesn't apply, because no child age group is selected.
- **Code change:** none. Docs already say 18+ (STORE.md §6.7a list).

### 5.2 Variant B: 13+ with a teen mode (Lead's option; not in the repo)

- **Tick:** 13-15, 16-17 and 18 and over. Restrict Minor Access isn't offered.
- **Code change needed:** `AgeGate` would have to let 13–17 in. Teen mode doesn't exist in the repo. It would at least force Light flirting off and hide the toggle for under-18s **[KO DECISION; Lead to spec]**.
- **Families policy.** Help says 13-15 and 16-17 *"may be considered to include children in some locales"* (PC/9867159). The Families policy says *"Apps in the Google Play Families program must protect children's privacy and comply with all applicable laws"* ([PC/9893335](https://support.google.com/googleplay/android-developer/answer/9893335?hl=en)).
  - Which locales, and whether Play then applies Families requirements to a 13+ app, is **[UNVERIFIED]**.
  - We have no ads, so the Families ads-SDK rules don't bite. Privacy laws for teens (e.g. GDPR age of consent) would still apply **[NOT LEGAL ADVICE]**.
- **⚠ CONTRADICTION.** PLAY_SUBMISSION §4 says *"No under-13 group, so Play's Families policy doesn't apply"*. That's too strong given the quoted "in some locales" note.
- **Suitability.** Help lists apps that *"Glamorize … highly sexualized representations of characters or relationships"* as unsuitable for 13-15 (PC/9867159). Flirting must therefore be off for teens.
- **Store art risk, both variants.** *"If your app is not primarily designed for children under 13 but your listing contains marketing elements that suggest otherwise (such as youthful animation or young characters in the graphic assets), Google Play may reject your app"* (PC/9867159). Our companions are animated, so Art should keep them clearly adult (CONTENT_POLICY.md:14: *"the character is an adult and never presented as a minor"*) **[UNVERIFIED review risk]**.

## 6. News apps

- **Scope** ([Requirements for news and magazine apps, PC/9949730](https://support.google.com/googleplay/android-developer/answer/9949730?hl=en)): the declaration is for apps that *"are currently listed under the 'News and Magazine' category"* or *"describe themselves as 'news' or 'magazines' in their app titles, icons, developer names or descriptions"*, and *"All other apps are out of scope."*
- **API decl. §10:** *"Required for news and magazines apps."*
- **Answer:** not a news app. If the Console asks, answer **No**. Pick a non-News category (step 21; C2/C4).

## 7. Government apps

- **Question** (API decl. §3): *"Is the app developed by or on behalf of a government? For example, a national health, city parking, or state licensing app."*
- **Answer: No.** Ko is a private developer (C3/C5).

## 8. Financial features

- **Question** (API decl. §4): *"Select all of the financial features the app provides."*
- **Answer: "The app does not provide any financial features".**
- **Grounding.**
  - Help: *"Even developers with apps that do not offer any financial features must complete this form"* ([PC/13849271](https://support.google.com/googleplay/android-developer/answer/13849271?hl=en)).
  - The one-time unlock goes through Play Billing. It isn't one of the listed features (banking, loans, payments or wallets, and so on) **[UNVERIFIED reading]**.

## 9. Health apps

- **Question** (API decl. §1): *"Tell us about the health features in the app (select all that apply)."*
- **Draft answer: "The app does not have any health features"** **[judgement; NOT LEGAL ADVICE]**.
- **Why.** The closest choices, per [PC/14738291](https://support.google.com/googleplay/android-developer/answer/14738291?hl=en), are:
  - *"Mental and Behavioral Health: Tools for mental health support, counseling services and addiction recovery programs"*;
  - "Stress Management, Relaxation, Mental Acuity".

  The app is neither. It tells users *"It isn't therapy, medical care or a crisis service"* (`ComplianceCopy` onboarding lines). The crisis-line card is a safety feature (R9–R11 in [COMPLIANCE.md](COMPLIANCE.md); [SAFETY.md](SAFETY.md)), not a health service, and reminders are generic.
- **Contradictions.** None in our docs. If Ko markets it as emotional support, revisit.
- **Health Connect:** not used. There's no `android.permission.health.*` in any manifest.

## 10. Data safety

Use [DATA_SAFETY.md](DATA_SAFETY.md) as the source of truth, including §8 on deletion: no account, so no deletion URL is needed. Open items are C8 (retention) and C9 (emailed reports). This doc adds nothing to it. One cross-check: everything in §14.4 (permissions) is already covered in DATA_SAFETY §5a–§5f.

## 11. Foreground service: `specialUse`

- **The overlay ships only if [KO DECISION] C13 says so.** If not, skip this.
- **What Play asks for.** Since targeting Android 14+, *"you'll need to declare any foreground service types that you use in a new declaration on the App content page"*. For each type:
  - *"a description of the app functionality"*;
  - the user impact if *"deferred"* or *"interrupted"*;
  - *"a link to a video demonstrating each foreground service feature. The video should demonstrate the steps the user needs to take in your app in order to trigger the feature"*;
  - a use case: *"if you do not see your use case listed, you can enter your use case manually"*.

  It also says *"In limited scenarios … you may declare the foreground service TYPE_SPECIAL_USE type. All foreground service types are subject to review."* Source for both: [PC/13392821](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en).
- **Manifest** (`app/src/main/AndroidManifest.xml:67-74`): `.app.overlay.OverlayService`, `foregroundServiceType="specialUse"`, `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` = **`floating_companion_overlay`**. It's the only FGS, and there's no microphone type ([PLAY_SUBMISSION §1.2](PLAY_SUBMISSION.md)).
- **Declaration text.** The source of truth is [PLAY_SUBMISSION §1.3](PLAY_SUBMISSION.md#13-console-declaration-text-console). Form labels are **[UNVERIFIED]**.
  - **Type:** Special use.
  - **Use case (manual):** "Floating companion overlay (user-enabled)".
  - **Description:** the §1.3 paragraph, with one K11 caveat for today's truth on `main` @ `f4f0ad1`. It covers: off by default; started only from the app; never at boot; `START_NOT_STICKY`; a low-priority notification with Hide/Show and Stop **when notifications are allowed**; hidden while the screen is locked; and no audio, screen reading or acting in other apps. **If the user has refused notifications, Android doesn't show that notification** (`OverlayService.kt:307` starts the FGS without checking the notification setting; [KNOWN-ISSUES K11](qa/KNOWN-ISSUES.md#k11), still Ko's decision). The user can still double-tap the companion for the Hide / Stop menu (`OverlayService.kt:805`, `:833-834`; `strings_overlay.xml` `overlay_menu_hide`, `overlay_menu_stop`) or drag it onto the ×. If Actions later fixes K11, reword this and [PLAY_SUBMISSION §1.3](PLAY_SUBMISSION.md#13-console-declaration-text-console) again. **Flag:** this bullet is the FGS Console declaration summary, not a Data safety form answer; Data safety answers are unchanged.
  - **Deferred:** *"The companion doesn't appear until the service starts. Nothing is lost; the user just doesn't see the character yet."*
  - **Interrupted:** *"The companion disappears mid-use. The overlay is the feature itself, so the user loses it until they open the app again, which brings it back if the setting is still on. No data is lost."*
- **Video.** Required. Play prefers *"YouTube link (preferred)"* ([PC/9214102](https://support.google.com/googleplay/android-developer/answer/9214102?hl=en)). No FGS length limit is published **[UNVERIFIED]**; aim for about 30–40 s. Use the shot list in [PLAY_SUBMISSION §1.6](PLAY_SUBMISSION.md).
  - Owner: **QA** records it from a real phone run once Persona's chat-native work lands (7c), with **Art** supplying the title card (per Companion Lead, 2026-10-30).
  - Also close or accept the §1 GAPs first (PLAY_SUBMISSION §7 item 5).

## 12. Exact alarms: `SCHEDULE_EXACT_ALARM`

- **Declared:** `actions/src/main/AndroidManifest.xml:8`. `USE_EXACT_ALARM` is **not** declared.
- **Policy** ([Permissions and APIs, PC/13161072](https://support.google.com/googleplay/android-developer/answer/13161072?hl=en)): *"USE_EXACT_ALARM … is a highly restricted permission used only for apps whose core, user-facing functionality genuinely requires precise timing … If your app does not have this specific core need, consider using SCHEDULE_EXACT_ALARM permission instead. It provides the same functionality but access must be granted by the user."*
- **Console form:** none found for `SCHEDULE_EXACT_ALARM`. The Permissions Declaration Form *"is displayed during the release process if the app includes an app bundle that requests permissions for which a Permissions Declaration has not been provided"* (PC/9214102). If it appears, use the text below **[UNVERIFIED]**.
- **Justification.** Use the text in [PLAY_SUBMISSION §2](PLAY_SUBMISSION.md#2-schedule_exact_alarm-justification-in-case-play-asks), unchanged. In short:
  - it's only for reminders the user asks for (`SetReminderTool`);
  - access is requested on the system "Alarms & reminders" page (`ActivityPermissionRequester`), and the user can skip it;
  - if declined, reminders fall back to inexact alarms and the user is told they "may be up to about an hour late, or later while the phone is asleep" (`PermissionCopy.EXACT_SKIP_NOTE` / `InexactReminderCopy.DELAY`).
  - since #150 and #164, if notifications or the Reminders channel are switched off, nothing is saved and the card opens Android's notification settings (`SetReminderTool.kt:194-211`); no new permission.
- **Re-read 2026-10-30, about 11:10 MDT:** PC/13161072's *"Complete Play Console declaration to indicate app functionality"* sits under `USE_EXACT_ALARM`, which isn't declared.

## 13. Overlay: `SYSTEM_ALERT_WINDOW`

- **Declared:** `app/src/main/AndroidManifest.xml:8`. It only matters if C13 ships the overlay.
- **Policy:** *"Direct users to the system settings page for approval of special permissions (for example, SYSTEM_ALERT_WINDOW)."* (PC/13161072). We found no Console declaration form for it **[UNVERIFIED]**.
- **How the code does it.** `OverlayToggleCard.kt:32` explains the overlay, then opens `ACTION_MANAGE_OVERLAY_PERMISSION` for this package. `Settings.canDrawOverlays` is checked in `OverlayLauncher.kt:48` and `OverlayController.kt:18`. The setting is off by default (`OverlayPrefs.kt:13`).
- **Justification text, if asked:**
  > {{app_name}} lets the user optionally show their companion character in a small floating window over other apps ("Show {{companion}} on your home screen", off by default). The user turns it on in the app; the app explains it and opens Android's "Display over other apps" page, where the user grants it. The window only shows the character, which the user can tap to open the chat or drag to dismiss. It doesn't read or draw over other apps' content, record audio, or act inside other apps. Turning the setting off, or tapping Stop, removes it.

## 14. Other declarations Play lists

### 14.1 AI-generated content

- **Policy** ([PC/13985936](https://support.google.com/googleplay/android-developer/answer/13985936?hl=en)): it covers *"Text–to-text conversational generative AI chatbots, in which interacting with the chatbot is a central feature of the app"*. Such apps *"must contain in-app user reporting or flagging features that allow users to report or flag offensive content to developers without needing to exit the app."*
- **Our answer:**
  - **Report:** built (PR #40): long-press or ⋮ › **Report this reply** ([REPORTING.md](REPORTING.md)).
  - **Filters:** `KeywordReplySafety`, `SelfHarmOutputFilter` and `AiHonesty`.
  - Full details: [PLAY_SUBMISSION §3.1](PLAY_SUBMISSION.md).
- **No App content form found.** We found no AI-specific App content declaration; the API decl. list has none **[UNVERIFIED in the Console]**.
- **Store images:** the separate store-asset AI label is in [PLAY_SUBMISSION §3.3](PLAY_SUBMISSION.md) ([PC/17262077](https://support.google.com/googleplay/android-developer/answer/17262077?hl=en): *"Regulations require that AI-generated content be labeled under certain circumstances"*).

### 14.2 Child Safety Standards

- **API decl. §9:** *"Required for social and dating apps."* It asks for published CSAE standards and a contact.
- **Answer:** not applicable. There's no user-to-user feature, and flirting with an AI isn't dating or matchmaking (§5.1). If the Console shows it anyway, **[KO DECISION]** whether to publish a CSAE standards page **[UNVERIFIED trigger]**.

### 14.3 Photo and video permissions, and Health Connect

- **Not applicable.** No `READ_MEDIA_*`, storage or `health.*` permission is in any manifest.
- Policy context: *"All user Photos are personal and sensitive data subject to the User Data policy"* ([PC/14115180](https://support.google.com/googleplay/android-developer/answer/14115180?hl=en)).

### 14.4 Every permission in the source manifests, checked 2026-10-30

| Permission | Where | Declaration? |
|---|---|---|
| `POST_NOTIFICATIONS` | `actions/…/AndroidManifest.xml:5` | None; it's a runtime dialog |
| `SCHEDULE_EXACT_ALARM` | `actions/…:8` | §12 |
| `RECEIVE_BOOT_COMPLETED`, `com.android.alarm.permission.SET_ALARM` | `actions/…:10,12` | None (normal permissions) |
| `INTERNET` | `chat/…:9` | None (normal); Data safety covers downloads |
| `ACCESS_NETWORK_STATE` | `app/…:13` (since #126; listed here at `cc5c809`) | None (normal). Only the metered check before the model download (`ChatViewModel.kt:197-199` at `c04b0d8`); sends nothing (DATA_SAFETY §5a) |
| `RECORD_AUDIO` | `voice/…:5` | No form found **[UNVERIFIED]**. It's a runtime permission used only on in-app screens; Data safety covers audio (DATA_SAFETY §3, §5d) |
| `SYSTEM_ALERT_WINDOW` | `app/…:8` | §13 |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | `app/…:9-10` | §11 |
| `com.android.vending.BILLING` | Merged from Play Billing (`-PplayBilling=true` only; PLAY_SUBMISSION §0) | None |
| Package visibility | `actions/…:16` `<queries>` launcher intent only; *"Never QUERY_ALL_PACKAGES"* (line 14) | None; `QUERY_ALL_PACKAGES` would need a declaration |

No location, contacts, calendar, SMS, call log, accessibility, `QUERY_ALL_PACKAGES`, `AD_ID`, `USE_EXACT_ALARM` or `USE_FULL_SCREEN_INTENT` permission is declared (source manifests and the merged `playRelease` manifest for `cc5c809`, PLAY_SUBMISSION §0). `add_calendar_event` opens the calendar app instead (DATA_SAFETY §3a). Play asks for *"dangerous permissions (for example, READ_CALENDAR)"* to be requested *"with a runtime request and a clear explanation"* (PC/13161072); that doesn't apply while none is declared.

## 15. Contradictions found (flagged; other docs not edited beyond links)

**Status (2026-10-30, `feature/doc-consistency`):** items 1-5 are fixed in PLAY_SUBMISSION §3.2, §4 and step 14, LISTING §2, KO-DECISIONS C14 and the docs that repeated them. C1 stays **OPEN** with its CONFLICT notes. Item 6 needs no change.

1. **Sign-in details.** PLAY_SUBMISSION §3.2 recommends "no special access", but the helper text puts one-time products under **Yes** (§4). Recommend Yes (C14).
2. **Families.** PLAY_SUBMISSION §4 says Families "doesn't apply" with no under-13 group. Help says 13-15 and 16-17 "may be considered to include children in some locales" (§5.2). This matters only under C1 variant B.
3. **C1 wording.** PLAY_SUBMISSION §4 and step 14 still say "13+ only" as Ko's decision, while KO-DECISIONS C1 is now an open A/B choice. The CONFLICT stands until Ko answers.
4. **Internet.** LISTING §2 says "The only network use is the model download". Since #126 the model download has a caller (the user's Download tap, release builds), and Piper voice downloads also use the network (re-checked at `a760f76`). The answer (No unrestricted internet) doesn't change.
5. **Digital purchases.** LISTING §2 says "Depends on the price model", while PLAY_SUBMISSION §4 says Yes. The code is INAPP-only, so the answer is **Yes** (§1.2).
6. **Flirting.** CONTENT_POLICY calls the companion "slightly flirty", while the code is opt-in and off by default. The code is stricter, so this isn't a conflict, and the rating uses the ON state (§1.1).

## 16. Order to fill in (Play Console › App content)

1. Privacy policy (C5, C7).
2. Ads (§2).
3. Sign-in details (§4, C14).
4. Content rating (§1, C16).
5. Target audience (§5, **C1**).
6. Data safety (§10).
7. Advertising ID (§3).
8. Government (§7).
9. Financial (§8).
10. Health (§9).
11. News, only if prompted (§6).
12. FGS (§11, **C13**).
13. Permissions Declaration Form, only if prompted (§12, §13).

## 17. Re-check at `c04b0d8` (2026-10-30), updated at `2506457` and `0c6e261`: #143, #194 and #196 merged

**State on GitHub (`gh pr view`, 2026-10-30, about 15:25 MDT):** #143 (device guards) **merged** as `f7933b7`. #194 (TTS audio never stored) **OPEN**. #196 (AI-written label on reminders and notes) **OPEN**. Only what is on `main` @ `c04b0d8` is described as built. Everything from #194 and #196 was then marked pending. **Update (`gh pr view`, 2026-10-30, about 16:20 MDT):** #194 **merged** as `2506457`; its rows below now describe the guard on `main`. #196 was then still **OPEN**. **Update (`gh pr view`, 2026-10-30, about 18:00 MDT):** #196 **merged** as `0c6e261`; its rows below now describe the label on `main`.

**What #143 put on `main`** (all in `chat/src/main/kotlin/com/kokannadian/companion/chat/llm/DeviceGuards.kt` unless noted):
- `StorageCheck` (`:16-55`): what's left to download plus `marginBytes` (`:30-31`, clamp(10% of the volume, 500 MB, 2 GB)) must be free before every download attempt (`ModelSetup.kt:184`, checked in `fetchLocked`, `ModelSetup.kt:276`), and `StorageManager.allocateBytes` must then make that room on IO (`ModelSetup.kt:194`, `app/.../chat/ModelStorage.kt:34-56`); a refusal or error shows the same free-space card. Free space comes from `StorageManager.getAllocatableBytes`, or `StatFs` as a fallback, and the volume size from `StatFs` (`app/.../chat/ModelStorage.kt:21-31`).
- `RamPolicy` (`:79-107`): a low-RAM device, under 3 GiB total RAM (`:80`) or under 1 GiB free right now (`:81`) gets a can't-run message instead of the download prompt (`ModelSetup.kt:146`). The values come from `ActivityManager.getMemoryInfo` (`ChatSession.kt:237-240`).
- `LoadMarker` (`:110-155`): a file `model-loading.marker` (`:152`) holding `"count@versionCode"` (`:141-149`), in the model folder `noBackupFilesDir/models` (`ChatSession.kt:178`, `ModelSetup.kt:109`). After 2 deaths while loading (`:153`) the model isn't loaded again until an app update.
- New copy only for those states (`app/src/main/res/values/strings_model.xml`: `model_failed_storage`, `model_cant_run_ram`, `model_cant_run_memory_now`, `model_cant_run_crashed`).
- **No manifest or Gradle change:** `git diff f7933b7^1 f7933b7 -- '*AndroidManifest.xml' '*.gradle.kts'` is empty.
- **Nothing is sent:** the values are used in memory for the decision. The report code (`chat/.../report/`) doesn't reference `LoadMarker`, `DeviceMemory`, `totalMem` or `availMem` (`git grep` at `c04b0d8`).

**What `main` does with TTS audio today (no #194 needed for this):** the system voice calls `TextToSpeech.speak` (`voice/.../android/AndroidTtsEngine.kt:24`). Piper streams `generateWithCallback` chunks (`voice/.../android/PiperTtsEngine.kt:120`) to an `AudioTrack` in `MODE_STREAM` (`:186`). `git grep` over every `src/main` at `c04b0d8` finds no `synthesizeToFile`, `MediaRecorder`, `GeneratedAudio` or `MODE_STATIC`. **#194 (merged as `2506457`): the guard is on `main`.** `voice/src/test/kotlin/com/kokannadian/companion/voice/TtsNeverStoredTest.kt` scans `app/src/main`, `voice/src/main` and `core/src/main` with comments stripped (`:34`) and fails on `synthesizeToFile`, `MediaRecorder`, `GeneratedAudio`, `MODE_STATIC` and the other audio sinks (`:44`, patterns at `:121-126`). It also fails on a file write in code that speaks (`:65`), or if either engine changes its play-only shape (`:72`), and it checks its patterns against planted examples (`:82`). `app/src/test/kotlin/com/kokannadian/companion/app/chat/TtsNeverStoredRuntimeTest.kt` (Robolectric) speaks a reply on the system voice and on the Piper path (which falls back to the system voice on the JVM) and asserts that `synthesizeToFile` is never called and no app file appears or changes (`:93`, `:105`, `:111`, `:131`). Described in `docs/VOICE.md:328-356`. It is tests and docs only (`git diff 2506457^1 2506457 --stat`), so **no answer changes**.

**#196 (merged as `0c6e261`):** a stored `ai_written` flag on reminders and notes, and a visible label in the list and the reminder notification. **Only model tool-call items are labelled.** The `ai_written` flag and the visible label mark only reminders and notes created by a tool call the chat model emitted (AI-generated). Items the user types themselves, and items the fixed-phrase intent parser (`IntentParser`) builds from the user's words, count as the user's own words and get no label. Set: `chat/…/ChatController.kt:770` and `chat/…/ChatEngine.kt:39` pass `CallOrigin.MODEL`; the tools store `aiWritten = origin == CallOrigin.MODEL` (`actions/…/tools/SetReminderTool.kt:237`, `CreateNoteTool.kt:61`, `EditReminderTool.kt:202`). Not set: the intent parser's calls (`ChatController.kt:733`, parser at `:178`), the app's own re-offered card (`:893`) and the Reminders & Notes screen (`app/…/lists/RemindersNotesViewModel.kt:181`, `:225`) pass `CallOrigin.USER`. Shown: the list label (`app/…/lists/RemindersNotesScreen.kt:200`, `:290`) and the notification subText (`actions/…/reminders/AndroidReminderNotifier.kt:118`, `:170`). The flag sits in the same app-private JSON files as the reminder and note text, which are already "not collected" (DATA_SAFETY §3, Other user-generated content). The companion-name copy for a fresh process (`CompanionNameMirror`, prefs `ai_written_label`, `actions/…/reminders/CompanionNameMirror.kt:13`, `MODE_PRIVATE` at `:19`, `:28`) stays on the device: `allowBackup="false"` (`app/src/main/AndroidManifest.xml:16`), and every `sharedpref` domain is excluded from backup and device transfer (`app/src/main/res/xml/backup_rules.xml:10`, `:15`; `data_extraction_rules.xml:13`, `:18`, `:24`, `:29`).

**Rules relied on (re-read 2026-10-30, about 15:24 MDT):**
- Content rating ([PC/9859655](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en)): retake for *"All app updates where there has been a change to your content or features that would affect the responses to the questionnaire"*.
- Data safety ([DS help, answer/10787469](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)): *"'Collect' means transmitting data from your app off a user's device."* and *"User data accessed by your app that is only processed locally on the user's device and not sent off device does not need to be disclosed."* Data type definitions from the same page: **Crash logs**, *"Crash log data from your app. For example, the number of times your app has crashed, stack traces, or other information directly related to a crash."*; **Diagnostics**, *"Information about the performance of your app. For example battery life, loading time, latency, framerate, or any technical diagnostics."*; **Other audio files**, *"Any other user-created or user-provided audio files."*

### 17.1 Content rating (IARC) and the other App content answers

| Answer | Changes? | Why (citations at `c04b0d8`) |
|---|---|---|
| IARC: Violence, Sexuality, Language, Controlled substances, Gambling (§1.2) | **No** | #143 adds only storage, memory and loading-failure messages (`strings_model.xml`, above). No new character, chat or flirting content. PC/9859655's retake trigger isn't met |
| IARC: Users interact, User-generated content shared, Location sharing (§1.2) | **No** | No user-to-user feature, upload or location code added; no manifest change in #143 |
| IARC: Digital purchases (§1.2) | **No** | Billing untouched by #143 |
| IARC: Unrestricted internet (§1.2) | **No** | Still only the user-approved downloads. #143 adds checks *before* the download (`ModelSetup.kt:159`, `:174`), not a new network call. Line numbers refreshed |
| IARC: Generative AI, if asked (§1.2) | **No** | Still on-device conversational text. On a phone that fails `RamPolicy` or `LoadMarker` there is no chat at all, which removes features rather than adding content. #196 (`0c6e261`) labels output the model already writes (only model tool-call items are labelled); it adds no new kind of content. Re-read at `0c6e261` |
| Which build to rate (§1) | **No** | Still the real-model release build (`ChatSession.kt:186`, `:149`) |
| Target audience (§5) | **No, and still OPEN** | **C1** is not touched here. Ko chose a 13+ target audience; whether 13–17-year-olds can use the app is still open |
| Ads, Advertising ID, Sign-in, News, Government, Financial, Health (§2–§9) | **No** | Nothing in #143 touches ads, IDs, billing access, news, finance or health; no manifest change |
| FGS, exact alarms, overlay (§11–§13) | **No** | No manifest change; the overlay's push-to-talk only hides a line on the new can't-run steps (`PushToTalkActivity.kt`, `GettingReadyCopy.held`) |
| AI content policy (§14.1) | **No** | In-app reporting and filters unchanged. #196 (`0c6e261`) adds an extra in-app disclosure: only model tool-call items are labelled. It changes no answer |
| Permissions table (§14.4) | **No** | No permission added (diff above) |

### 17.2 Data safety ([DATA_SAFETY.md](DATA_SAFETY.md), the source of truth)

| Answer | Changes? | Why (citations at `c04b0d8`) |
|---|---|---|
| *"Does your app collect or share any of the required user data types?"* | **No** (still **Yes**, for emailed reports only; C9) | Nothing new leaves the device (above) |
| App info and performance › **Crash logs** | **No** (still **No**) | `LoadMarker` counts app deaths while loading, which is close to DS help's *"number of times your app has crashed"*. It stays in an app-private, no-backup file (`ChatSession.kt:178`, `DeviceGuards.kt:141-152`) and is never sent, so under "only processed locally" it isn't collected. DATA_SAFETY §5g |
| App info and performance › **Diagnostics** | **No** (still **Yes**, only via emailed reports) | Total and free RAM and free storage are read on the device (`ChatSession.kt:234-240`) and used in memory only. Reports don't include them (above) |
| **Device or other IDs** | **No** (still **No**) | The guards read no identifier; `isLowRamDevice` is a device class, not an ID |
| **Audio** (voice recordings, other audio files) | **No** (still **No**) | TTS output is played, not stored or sent (`AndroidTtsEngine.kt:24`, `PiperTtsEngine.kt:120`, `:186`). It isn't user-created or user-provided audio either. Guarded on `main` since #194 (`2506457`): `TtsNeverStoredTest.kt:44`, `TtsNeverStoredRuntimeTest.kt:93`, `:111` |
| App activity › **Other user-generated content** | **No** (still **No**) | #196 (`0c6e261`): the `ai_written` flag (only model tool-call items are labelled) stays in the app-private reminder and note files, which are never transmitted; the name copy stays in app-private prefs excluded from backup |
| Encryption in transit, deletion, account | **No** | No new collected data, no account (DATA_SAFETY §2, §8) |

**Would change these answers:** sending any guard value (RAM, free storage, the loading-crash count) off the device, including in an emailed report. Added to DATA_SAFETY §6.
