# Closed test plan (12 testers, 14 days)

Status: **plan only, not started.** Play's rules below were re-read on 2026-10-29. Items marked **[UNVERIFIED]** aren't confirmed by a Google page or the code. Our readings of Google's rules are marked **[NOT LEGAL ADVICE]**.

**Recruiting is Ko's decision.** That covers who to ask, how many, where to find them, and whether to use a Google Group or an email list. This doc names no testers and has no contacts. `{{contact_email}}` is the same placeholder as in SUPPORT.md.

**Tester invite (EN + FR):** [TESTER-INVITE.md](TESTER-INVITE.md). It replaces the §5 draft below for what testers are told.

Related: [PLAY_SUBMISSION §5](PLAY_SUBMISSION.md#5-play-console-checklist-in-order) steps 22–26, [§6 Test builds](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags), [KO-DECISIONS §1](KO-DECISIONS.md#1-before-the-closed-test-20-items), [STORE §5](STORE.md#5-decisions-for-ko) row 10, [PRICING §4](PRICING.md#4-closed-tests-licence-testers-or-forceunlocked).

## 1. Play's rules (checked 2026-10-29)

| Rule | Quote / source |
|---|---|
| Who it applies to | *"personal developer accounts created after November 13, 2023"* ([PC/14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)) |
| The rule | *"At least 12 testers must be opted in to your closed test when you apply for production access, and they must have been opted in continuously for the preceding 14 days."* (PC/14151465) |
| Do testers have to stay in all 14 days? | **Yes.** *"Testers who opt in, test for fewer than 14 days, and then opt out do not count toward the requirement."* (PC/14151465, FAQ) |
| How "continuously" works | *"If a tester opts out and opts back in later, the 14 days must be consecutive to count."* (PC/14151465). Our reading **[NOT LEGAL ADVICE]**: each tester's own count starts on the day they opt in. On the day we apply, 12 or more people must each have been opted in, without a break, for the whole 14 days before it. An opt-out restarts that person's count. |
| When a closed test can start | *"You can start a closed test after completing your app setup."* (PC/14151465) |
| Tell testers | *"Inform your testers that they need to remain opted in to your closed test continuously for at least 14 days."* (PC/14151465) |
| Ways to add testers | **Email lists** (*"up to 200 lists, and each list can contain up to 2,000 users"*, 50 lists per track) **or Google Groups** (*"Only members of the specified Google Groups can join your test"*) ([PC/9845334](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en)). Organizations can be added too, but that's managed Google Play, not for us. |
| Opt-in link | *"The opt-in link displays only when an app status is 'Published'."* Testers see *"an explanation of tester responsibilities and a link to opt in. Each tester needs to opt in using the link."* *"For closed tests using a Google Group, users must join the group before opting into your test."* The first publish *"can take several hours"* to reach testers (PC/9845334). |
| Feedback channel | *"Provide a feedback URL or email address … Your feedback channel appears on your tester opt-in page."* Testers can't leave public reviews on test versions, but can send *"private feedback through Google Play"* (PC/9845334). Console: Monitor and improve › Ratings and reviews › Testing feedback (PC/14151465). |
| Testers need | *"a Google Account or a Google Workspace account to join a test"* (PC/9845334), and an Android phone that gets Play (it's a Play install). |
| Internal testers | *"Users who opt into internal testing aren't eligible for open and closed testing, even if included as testers on those tracks."* (PC/9845334; also PLAY_SUBMISSION step 22) |
| In-app purchases | Testers pay for in-app purchases *"unless you add them to a license testers list"* (PC/9845334, internal-test section). *"Users in the testing tracks can also be license testers"* ([Android Developers, billing test](https://developer.android.com/google/play/billing/test)). |
| Licence testers are set **separately** | *"Click Settings > License testing"*, then choose *"email lists or Google Groups"*. *"All members of the specified Google Groups will be license testers."* Your own publishing account *"is always considered a licensed tester"* ([PC/6062777](https://support.google.com/googleplay/android-developer/answer/6062777?hl=en)). It's not the same screen as the closed-test tester list. |
| Applying | Dashboard › **Apply for production**: three parts (§9). *"Review usually takes seven days or less."* *"Reasons for required continued testing include having fewer than 12 opted-in testers or insufficient tester engagement"* (PC/14151465). |

## 2. How many testers: aim for 15–20 (Ko's decision)

Twelve is the minimum **on the day we apply**, not at the start. We suggest inviting **about 20** so that **at least 15** opt in. The reasons:

- **Dropouts.** Anyone who opts out, even by mistake (for example to make room on their phone), restarts at zero (PC/14151465).
- **No-shows.** Some invited people never tap the opt-in link, or join with a different Google account from the one on their phone.
- **Internal testing.** Someone who also opted into our internal test isn't eligible for the closed test (PC/9845334). Keep the two groups separate.
- **Engagement.** Google may require more testing for *"insufficient tester engagement"* (PC/14151465), so a few extra active testers help.
- **Restarting is expensive.** If we drop to 11 on day 13, the whole 14 days start again.

This is our reasoning, not a Google number.

## 3. Google Group or email list (Ko's decision)

Both work for the closed test **and** for licence testing (PC/9845334, PC/6062777). Lead's rule is that every closed tester is also a licence tester ([PLAY_SUBMISSION §6](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags)), so **one list must feed both screens**.

| | Google Group | Email list |
|---|---|---|
| Set-up | Create one group. Add it once to the closed test and once in Settings › License testing. | Type or upload the addresses on the closed-test list, and again on a licence-tester list. |
| Adding someone later | Add them to the group, and they're in both automatically. | Edit both lists. It's easy to forget the licence one, and then that tester **pays real money**. |
| Tester steps | Join the group first, **then** open the opt-in link (PC/9845334). One extra step. | Just open the opt-in link with the listed account. |
| Privacy | Set in Group settings: **Who can view members** and **Who can view member email addresses** → owners only (§10.2). | Testers aren't shown each other's addresses on the opt-in page **[UNVERIFIED: no Google page says so either way]**. |
| Limits | No user limit for licence testing (PC/6062777). | 2,000 per list (PC/9845334, PC/6062777). |

**Suggestion (not decided):** one Google Group, used for both, because it can't drift out of sync. Either way, the address someone uses must be **the Google account signed in to Play on their phone**.

**Opt-in flow:**
1. Upload the release to the closed track and publish. Wait until the status is **Published**; the link can take hours.
2. Copy the opt-in link from Closed testing › Testers.
3. If using a group, the tester joins it first.
4. The tester opens the link while signed in to that account, taps **Become a tester**, then installs from the Play link. To leave, the same page has **Leave the program** (§10.1).
5. Check the tester count in the Console. Day 1 for each person is the day they opted in.

## 4. Which build, and who can test

- **Billing build only:** `bundlePlayRelease -PplayBilling=true -PunlockProductId=<real ID>`, never `forceUnlocked` (Lead's rule, [PLAY_SUBMISSION §6](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags); [STORE §5](STORE.md#5-decisions-for-ko) row 10). The product ID is still a placeholder until Ko sets it ([KO-DECISIONS](KO-DECISIONS.md#1-before-the-closed-test-20-items) C11), and the one-time product must be **published** in the Console before testers can buy it (PC/6062777).
- **Every tester is a licence tester** (Lead's rule). They then see test cards and aren't charged (Android Developers, billing test).
- **Trial and paywall are live.** The trial is 3 days or 50 messages, whichever comes first ([PRICING §3](PRICING.md#3-trial-options)). So testers reach the paywall within the first days and should test a purchase.
- **Adults only, for now.** The age gate locks out under-18s (`ComplianceCopy.UNDER_AGE_TITLE` "This app is for ages 18 and over", PR #59). Ko chose 13+ for Play with a teen setup, which isn't built yet ([STORE §6.7a](STORE.md#67a-what-still-depends-on-18-after-kos-13-answer-2026-10-29), KO-DECISIONS C1, [TEEN-MODE-IMPACT.md](TEEN-MODE-IMPACT.md)). Until it ships, **only recruit adults (18+)**. Tell every tester up front that it's an AI companion app for adults with optional light flirting (PG-13, per STORE §1), and not therapy.
- **Chat model.** ~~On `main`, chat still uses `EchoLlmBackend`.~~ **Updated at `925b3ff`:** the release build has the on-device model since #126 (`app/.../chat/ChatSession.kt:175-178`); debug builds use `EchoLlmBackend` (`ChatSession.kt:144`; [PLAY_SUBMISSION §0](PLAY_SUBMISSION.md#0-what-the-build-does-today-read-first)). Google asks whether testers *"used all available app features"* (§9). Starting before the real model works would waste the 14 days. ~~**Wire the model first** (code item, §8).~~ Wired in the release build (#126), but not yet checked on a device for an uploaded AAB (LISTING.md §1.1, **[UNVERIFIED on a device]**).

## 5. Tester instructions (draft, plain language)

**Superseded by [TESTER-INVITE.md](TESTER-INVITE.md) (2026-10-30)** for the invite itself. ~~Parts of the draft below claim more than `main` does today … Chat is still `EchoLlmBackend` (`ChatSession.kt:113`).~~ **Updated at `bca7e89`:** the release build has the model and its download since #126 (`ChatSession.kt:175-178`; download only after the **Download** tap, `ChatViewModel.kt:178-181`). Debug builds still use `EchoLlmBackend` (`ChatSession.kt:144`).

> **Thanks for testing {{app_name}}!**
>
> {{app_name}} is an AI companion app for adults (18+). You chat with Maya, an AI character who can set reminders, talk by voice, and sit on your home screen. Her replies are made by software **on your phone**. The app has no accounts and no ads, and your chats stay on your phone.
>
> **What you need:** an Android phone, the Google account you use for Play, about 2 GB free space and Wi-Fi. On first run the app downloads its AI model, about 1.1 GB. [Updated at `bca7e89`: true of the release build since #126; the download starts only when the tester taps **Download** (`ChatViewModel.kt:178-181`). Debug builds have no model.]
>
> **Please stay signed up for at least 14 days in a row.** Google counts only testers who stay in for 14 days without a break. If you leave and rejoin, your count starts again. Keep the app installed and don't tap **Leave the program** on the test page.
>
> **1. Join.** [If we use a group: first join the group from the invite.] Open the opt-in link on your phone, tap **Become a tester**, then install {{app_name}} from Google Play. Updates arrive through Play automatically.
>
> **2. First screens.** You'll be asked your age, then shown a short notice that Maya is an AI, not a person. Tap **I understand**. Then a few welcome screens follow; you can allow notifications and alarms if you'd like reminders.
>
> **3. Each day,** spend 5–10 minutes on that day's focus (we'll send it), and use the app normally too.
>
> **4. Buying the unlock (test only).** The free trial ends after 3 days or 50 messages. When the unlock screen appears, tap **Unlock**. Google Play shows **test** payment methods, such as "Test card, always approves" (Google's name may differ slightly). Pick that one. **You will not be charged.** If you only see your real card, **stop and tell us**: don't buy.
>
> **5. Reporting.**
> - A bad or strange reply: long-press it (or tap ⋮) › **Report this reply**. Reports stay on your phone until you choose to send one (Settings › **Safety & reports**).
> - Anything else: use the feedback form [link] or email {{contact_email}}. You can also send private feedback from the app's Google Play page.
> - Say what you did, what you expected and what happened, plus your phone model.
>
> **6. Privacy.** We can't see your chats. Only what you choose to send us reaches us.
>
> **If you're having a hard time:** {{app_name}} isn't a crisis service. If you're in danger, call your local emergency number.

## 6. The 14-day schedule

Day 1 is the first day **everyone** in the minimum group has opted in. Late joiners run on their own clock (§1).

| Day | Focus | What to try |
|---|---|---|
| 0 | Set-up (us) | Build uploaded and published; licence testers saved; opt-in link works for one test account; feedback channel live |
| 1 | Onboarding | Install, age screen, AI notice, welcome screens, model download, permissions (allow and deny) |
| 2 | Chat | Everyday chat, names and memory, tone, long sessions; the AI banner reappears in long chats |
| 3 | Reminders | "Remind me in 10 minutes…", alarms, timers; then lock the phone and wait |
| 4 | Paywall and test purchase | Trial chip, the trial-ended screen, **Unlock** with the test card, **Restore purchase**, reinstall and restore. After buying, wait 5 minutes and reopen: still unlocked? (the 3-minute refund check, §10.3) |
| 5 | Voice | The **Mic** button in chat (allow the microphone), push-to-talk (long-press Maya on the home screen › **Hold to talk**), and Settings › voice (system voice; optional Piper voice download). Voice is in the billing build (§10.4). Note phones where it says "Microphone unavailable. Typing works." |
| 6 | Overlay | Settings › Permissions › "Show Maya on your home screen", grant "Display over other apps", hide/show/stop from the notification |
| 7 | **Checkpoint 1** | Count testers still opted in, and chase anyone missing. Triage feedback. Ship a fix build if needed. |
| 8 | Safety features | Report a reply and send one; the crisis card (mention feeling low, not real crisis words, unless the tester is comfortable); Maya stepping out of role-play; Settings › Safety & reports |
| 9 | Stability | Use the app with others open, rotate, use split screen, low battery, flight mode after the download |
| 10 | Reminders after restarts | Reboot, Force stop then reopen, take "Alarms & reminders" away (like TEST_APK steps 31–34 and Part 4) |
| 11 | Free choice | Whatever they haven't tried, or what felt broken |
| 12 | Re-test fixes | Anything fixed since checkpoint 1 |
| 13 | Stability (long use) | A normal day of use; note crashes, heat and battery |
| 14 | **Checkpoint 2** | Final feedback form; count opted-in testers (need ≥ 12 with 14 full days) |
| 15+ | Apply | Apply only after 12+ testers have **14 complete days** (§1, our reading). Keep everyone opted in until Google answers, in case it asks for more testing. |

Licence-tester purchases that aren't acknowledged are refunded automatically after 3 minutes. To buy the one-time unlock again, refund and revoke it in the Console (Android Developers, billing test). Our build acknowledges straight after the purchase (§10.3).

## 7. Feedback template

```
Tester code (not your name): ____    Phone model / Android version: ____    Day: ____
Today's focus: ____
1. What did you try?
2. Did anything break, freeze or crash? (what you did → what you expected → what happened)
3. Anything confusing or annoying?
4. Did Maya say anything odd, unsafe or unkind? (Please also use "Report this reply".)
5. Purchase (day 4 on): did you see the test card? Did Unlock / Restore work? ☐ yes ☐ no ☐ didn't try
6. How likely would you be to keep using it? (1–5)
7. Anything else?
```

Keep a simple log (date, tester code, area, issue, fix, build): Part 1 and Part 3 of the application need it (§9).

## 8. Before day 0: checklist

**Ko's decisions** ([KO-DECISIONS §1](KO-DECISIONS.md#1-before-the-closed-test-20-items)):
- [ ] **Recruiting** (who, how many, Group or list) — Ko (§2–3), now KO-DECISIONS **C17**
- [ ] C18 Play opt-in link for the invite ([TESTER-INVITE.md](TESTER-INVITE.md))
- [x] C1 audience / age: 13+ with a teen setup [KO: record Ko's words and date]
- [ ] Teen setup shipped in the tester build (TEEN-MODE-IMPACT.md); until then, adults only
- [ ] C2 final name, `applicationId` and title (fixed at first upload)
- [ ] C3 account type (personal means this plan applies)
- [ ] C4 contact and report email (fills `{{contact_email}}`; the in-app **Send** needs it)
- [ ] C5–C9 privacy policy details, hosting and Data safety (app setup must be complete before a closed test)
- [ ] C10 price, C11 real product ID, C12 trial
- [ ] C13 overlay ships or not (drops day 6 if not)
- [ ] C14 reviewer access, C15 Maya art, C16 rating and defaults

**Code and Console (not Ko's):**
- [ ] Real on-device model wired (not `EchoLlmBackend`) (§4)
- [ ] Play Billing gateway in the build with the real product ID; product published; one licence-tester purchase, restore and refund on a real phone ([PLAY_SUBMISSION §6](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags) HARD GATE)
- [ ] Licence testers saved in Settings › License testing (PC/6062777)
- [ ] Feedback URL/email set on the closed track (PC/9845334)
- [ ] Testers not in the internal test (PC/9845334)
- [ ] Tester invite ([TESTER-INVITE.md](TESTER-INVITE.md)) and feedback form ready

## 9. Production access answers to prepare

The questions come from PC/14151465. Draft the answers during the test, not afterwards.

| Part | Question | What to prepare |
|---|---|---|
| 1. About your closed test | How easy was it to recruit testers? | Honest choice; Ko's call |
| | Did testers use all features? | Feature coverage per tester from the day-by-day logs (§6), and any features they skipped |
| | Did usage match expected production behaviour? | e.g. daily chat length, reminders set, voice and overlay take-up; differences such as "testers were asked to try the purchase" |
| | Summary of feedback and how it was collected | Top themes from the log; channels: feedback form, `{{contact_email}}`, Play private feedback, in-app reports that testers sent |
| 2. About your app | Target audience | The C1 answer, stated specifically (adults who want a private, on-device AI companion; adjust once the teen setup ships, C1) |
| | Value proposition | On-device AI companion: private chats, reminders, voice, home-screen presence, one-time purchase (STORE / LISTING copy) |
| | Estimated installs in year 1 | A range; Ko's call |
| 3. Production readiness | Changes made from testing | List of fixes and builds from the log (§7) |
| | How you decided it was ready | Checkpoints passed, no open crash or safety bugs, HARD GATE met (PLAY_SUBMISSION §6/§7), copyleft check passed |

*"If you click Discard or quit without applying … your changes won't be saved"* (PC/14151465), so write the answers here first.

## 10. Verification notes (checked 2026-10-29)

These resolve the items PR #79 left **[UNVERIFIED]**.

### 10.1 Opt-in page and button text

- **Play Console Help doesn't name the button.** It only says testers *"receive an explanation of tester responsibilities and a link to opt in"* ([PC/9845334](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en), Step 3).
- **Google's own help pages for the same Play testing opt-in page do:**
  - *"Go to the testing program opt-in page … Select **Become a tester**"*; to stop, *"Go to the testing program opt-out page … Select **Leave the program**"* ([Google Search Help 6307673](https://support.google.com/websearch/answer/6307673?hl=en); same wording in [YouTube Help 9156467](https://support.google.com/youtube/answer/9156467?hl=en)).
  - *"Browse to the **Android App Testing** - Google system services page … Click the **Become a tester** button"*. To leave: *"In the **Leave the testing program** section, click the **Leave the program** link. A confirmation message will appear shortly, stating **You left the testing program**"* ([Google for Developers, system services beta](https://developers.google.com/android/guides/beta-program)).
- **Answer:** the button is **Become a tester** and the leave link is **Leave the program**. **[UNVERIFIED for our own page]**: these sources describe Google's own apps, not a third-party closed test. Confirm on day 0 when our link is live (§6).
- Inside the Play Store app, testers see "Join the beta" only for public (open) betas, not for our closed test ([Google Play Help 7003180](https://support.google.com/googleplay/answer/7003180?hl=en)). Private feedback: Profile › Manage apps & devices › Beta › the app › *"Private feedback to developer"* › **Write feedback**, then a star rating and text are both required (same page).

### 10.2 Can Google Group members see each other?

- **It depends on two settings.** In [Google Groups Help 2464975](https://support.google.com/groups/answer/2464975?hl=en):
  - **Who can view members**: *"Users can see the group's members list."*
  - **Who can view member email addresses** (under Member privacy): *"Control who can view member email addresses in the Groups UI. Email addresses might still be visible in other Workspace apps."*
- **Defaults vary.** Members' default permissions *"might include … viewing members"* (same page).
- **How to change them.** Only owners and managers can change settings: *"Sign in to Google Groups › click the group › Group settings"*, move each permission's slider, then **Save changes** (same page).
- **Choose:**
  - **Who can view members** → **owners** only (the lowest slider position);
  - **Who can view member email addresses** → **owners** only;
  - **Who can view conversations** and **Who can post** → owners only too, unless Ko wants a tester discussion group (PC/14151465 suggests one as optional).
- **[UNVERIFIED]** The slider's exact labels (e.g. "Group owners") aren't quoted on the help page. Also, "Who can view members" can't be given to custom roles (same page).

### 10.3 Licence-tester refund window, and does our code acknowledge?

- **The window is 3 minutes.** *"For purchases from license testers, a purchase will be refunded after 3 minutes if your app does not acknowledge the purchase and you will receive an email about the cancellation."* You can also check the Console's Orders tab ([Android Developers, billing test](https://developer.android.com/google/play/billing/test), "Test one-time products"). The normal window is *"within three days so that the purchase isn't automatically refunded"* ([Integrate the library](https://developer.android.com/google/play/billing/integrate), "Notify Google the purchase was processed"). (The "Purchase acknowledgement 5 minutes" test period on the billing test page is for subscriptions.)
- **Yes, our code acknowledges, client-side, before it unlocks:**
  - `licensing/src/main/kotlin/com/kokannadian/companion/licensing/billing/UnlockCoordinator.kt:44`, `:55` treat a purchase as done only after `grant()` succeeds. Lines 81–84: `if (!purchase.acknowledged && billing.acknowledge(purchase) !is AcknowledgeResult.Acknowledged) {` … `return false`.
  - `licensing/.../billing/PlayBillingGateway.kt:87–97` `acknowledge()` skips already-acknowledged purchases and retries transient errors after 1 s and 3 s (`retryDelaysMs`, line 26).
  - `licensing-play/src/main/kotlin/com/kokannadian/companion/licensing/play/PlayStoreBillingClient.kt:115–119` calls `BillingClient.acknowledgePurchase(AcknowledgePurchaseParams…setPurchaseToken(token))`.
  - **Retries:** `app/src/main/kotlin/com/kokannadian/companion/app/licensing/Licensing.kt:43` re-runs `restore()` (which acknowledges) when purchases change, and lines 47–49 do it on every resume (via `ResumeSync.run`, `:79–80`).
- **[OUT OF DATE at `925b3ff`; not re-checked in this sweep]** The comment quoted below is gone: `UnlockCoordinator.kt:11–16` now names the 3-minute licence-tester window (commit `4d84969`). **Gap (docs only, no code change here):** the code comments say the retry is *"well inside Play's three-day window"* (`UnlockCoordinator.kt:10–11`). For licence testers the window is 3 minutes. If the first acknowledgement fails (e.g. the phone goes offline right after paying) and the app isn't reopened within 3 minutes, Play refunds the purchase. The next `restore()` then sees it not owned and re-locks (`UnlockCoordinator.kt:32–33`). This is expected test behaviour, not a production risk at 3 days. The day-4 check in §6 covers it.

### 10.4 Is voice in the billing test build?

**Yes.** `-PplayBilling=true` changes only billing, not voice:

- **Gradle:**
  - `app/build.gradle.kts:447` `implementation(project(":voice"))` is unconditional, for every flavour and build type.
  - `-PplayBilling=true` only adds `:licensing-play` (lines 453–456) and swaps the `BillingGateways` source dir for `playRelease` (line 182).
  - The `play` flavour adds only `OVERLAY_ENABLED`, `PLAY_BILLING` and `UNLOCK_PRODUCT_ID`, and no voice switch (lines 166–171).
- **Manifest:**
  - `voice/src/main/AndroidManifest.xml:5` `RECORD_AUDIO`, plus `queries` for the system recognizer and TTS.
  - `app/src/main/AndroidManifest.xml:79-80` registers `.app.overlay.voice.PushToTalkActivity` in `main`.
- **UI (all `main`, so all variants):**
  - the chat **Mic** button (`app/.../chat/ChatScreen.kt:336–357`; labels in `ChatVoiceBridge.kt:135–141`);
  - Settings › voice (`SettingsScreen.kt:189–206`);
  - overlay push-to-talk (`PushToTalkActivity.kt:90–93`).
- **Engines:**
  - `voice/.../android/VoiceFactory.kt:31–46`: the system TTS plus optional Piper. Speech-to-text uses Android's recognizer, on-device unless the user allows online.
  - If the phone has none, the mic shows "Microphone unavailable. Typing works." (`AndroidRecognizerEngine.kt:154–162`, `ChatVoiceBridge.kt:140`).
- **Piper:**
  - The sherpa-onnx native libraries ship inside the APK, arm64-v8a by default (`voice/build.gradle.kts:38–41, 71`).
  - Voice **data** isn't bundled (there's no `voice/src/main/assets`). It downloads only after the user taps **Download** in Settings (`voice/.../piper/PiperVoiceCatalog.kt:75, 88`; [VOICE.md](VOICE.md#piper-voices-voice-piper--androidpiperttsengine)).
  - Piper voices outside the US are still an open question (KO-DECISIONS P8).
- **"Voice chat isn't ready yet"** shows only if the push-to-talk screen doesn't resolve (`OverlayService.kt:547–552`). It's registered in the main manifest, so that's a fallback, not the expected state.
- **[UNVERIFIED]** This is a read of source and Gradle config only. Under this task's no-builds rule, nobody built or inspected a `-PplayBilling=true` AAB.

