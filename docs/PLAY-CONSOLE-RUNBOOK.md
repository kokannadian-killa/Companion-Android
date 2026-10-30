# PLAY-CONSOLE-RUNBOOK.md: click-by-click for the day Ko opens the Play developer account

**For Ko. Nothing here has been signed up for, paid or submitted.** **[NOT LEGAL ADVICE]** throughout.

Written 2026-10-30 (America/Edmonton) against `main` @ `4057130`. Every step was re-read live on 2026-10-30 from Play Console Help ("PC/<article>") or Android Developers.

**How to use this**
- Work top to bottom. Each step says where to click, what to type, which doc has the words, and the Help page it comes from.
- **Bold** words are button or field labels quoted from the cited Help page. Anything Help doesn't name, or that we can't see without a Console login, is marked **[unverified]**. Google's pages sometimes disagree on menu paths; both are given and marked.
- **Count (2026-10-30):** every unverified mark is written exactly the same way, one per line, with any detail in brackets after it, so `grep -c '\[unverified\]' docs/PLAY-CONSOLE-RUNBOOK.md` gives **34**. That is 1 in the line above (the legend), 1 in the §9 status note, 3 in §9 items 1, 5 and 7 (repeats of the open points in §5.1, §4 and §3.2) and **29 distinct open items**.
- **C1, C2…** are open items in [KO-DECISIONS.md](KO-DECISIONS.md). Don't guess them on the day; if one is still open, stop at that step.
- This runbook is the click order. The reasons and draft answers stay in [PLAY_SUBMISSION §5](PLAY_SUBMISSION.md#5-play-console-checklist-in-order), [APP-CONTENT-ANSWERS](APP-CONTENT-ANSWERS.md), [LISTING](LISTING.md), [DATA_SAFETY](DATA_SAFETY.md), [CLOSED-TEST-PLAN](CLOSED-TEST-PLAN.md) and [TESTER-INVITE](TESTER-INVITE.md). If this page and one of those disagree, see §9 and ask Lead.

**Have ready before you start**
- The Google account that will own the developer account (the account owner signs in for device verification, §1.4).
- A credit or debit card in your legal name (not prepaid) and a government photo ID.
- A non-rooted physical Android phone on Android 10 or later, for device verification (§1.4).
- A phone that can receive a text or call, and access to the contact and developer email inboxes.
- Answers to C1, C2, C3, C4, C5, C7, C10, C11 and C19 (§10 lists where each one is used).

---

## 1. Account type and identity verification

### 1.1 Pick the account type (C3)

- **Personal** asks for: developer name, legal name, legal address, contact email, contact phone, developer email. Google *"will display your legal name, your country (as per your legal address), and developer email address"*, and *"If you decide to monetize on Google Play then Google will display your full address"* ([PC/13628312](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en)). We sell a one-time unlock, so **a personal account shows Ko's full address**.
- **Organization** needs a **D-U-N-S number**. It's free from Dun & Bradstreet, but *"This process can take up to 30 days"* and *"You will not be able to create a developer account for an organization without one"* (PC/13628312). It also needs an official government ID and an official organization document ([PC/10841920](https://support.google.com/googleplay/android-developer/answer/10841920?hl=en)), plus a developer phone number shown on Play (PC/13628312).
- An organization account is mandatory for financial, health, VPN and government apps ([PC/13634885](https://support.google.com/googleplay/android-developer/answer/13634885?hl=en)). None applies to us ([APP-CONTENT-ANSWERS §7–§9](APP-CONTENT-ANSWERS.md#7-government-apps)).
- Only personal accounts created after 13 Nov 2023 must run the 12-tester, 14-day closed test (§7; [PC/14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)).
- **Suggestion (KO-DECISIONS C3): Personal.** Decide before step 1.2; the account type is picked during sign-up.

### 1.2 Sign up and pay ([PC/6112435](https://support.google.com/googleplay/android-developer/answer/6112435?hl=en))

1. *"You must be at least 18 years of age to sign up."*
2. Signed in to the owner Google account, open the sign-up page: <https://play.google.com/apps/publish/signup> (link taken from PC/6112435).
3. Review and accept the **Google Play Developer Distribution Agreement**.
4. Pay the *"US$25 one-time registration fee"* by Mastercard, Visa, American Express, Discover (US only) or Visa Electron (outside the US only). *"Google Play does not accept prepaid cards."*
5. Choose the account type (C3, §1.1).
6. *"You may be asked for a valid government ID and a credit card, both under your legal name. If this information is determined to be invalid, your registration fee will not be refunded."*

Exact sign-up screen order and labels: **[unverified]** (no Help page shows the screens).

### 1.3 Identity, email and phone ([PC/10841920](https://support.google.com/googleplay/android-developer/answer/10841920?hl=en), [PC/13628312](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en))

1. **Payments profile.** Sign-up links a Google Payments profile (pick an existing one or create one). Your legal name and address come from it. If it isn't already verified, a personal account uploads an *"Official government identity document"* (PC/10841920).
2. **Developer name** (shown on Play; *"can be changed any time"*, PC/13628312). Use the name agreed in **C5**; the privacy policy must name the same developer.
3. **Developer email** (shown on Play): enter it, click **Verify email address**, enter the 6-digit code, click **Verify** (PC/10841920). Use the **C4** address if it's public-facing.
4. **Contact email and contact phone** (Google only, not shown): verified by one-time password (PC/13628312). Phone: international format `+<country><area><number>`, choose text or voice, click **Verify phone number**, enter the 6-digit code, click **Verify** (PC/10841920).
5. **Order matters.** *"Complete the following verifications before you can verify your phone number: Identity verification … Device verification (for individual accounts)"* (PC/10841920). If phone verification won't start, do §1.4 first.
6. Developer account page for later edits: **Developer account › About you** (PC/10841920) **[unverified]** (label in today's Console).

### 1.4 Device verification (personal accounts) ([PC/14316361](https://support.google.com/googleplay/android-developer/answer/14316361?hl=en))

New personal accounts must prove access to a real Android phone *"before they can make their app available on Google Play"*.

1. In the web Console, as the account owner, go to **Home**.
2. Find the task **"Verify that you have access to an Android mobile device"** and click **View details**.
3. Scan the QR code to install or open the **Play Console mobile app** on the phone.
4. Sign in as the account owner, select the developer account, tap **Verify** and follow the screen.
5. The phone must be a *"non-rooted physical Android mobile device that runs at least the Android 10 operating system"*. *"Device verifications … should take less than a minute."* The phone's number isn't collected.

### 1.5 Android developer verification

Android Developers says that when you create an app in Play Console, *"Google Play automatically registers the package name and links it to your account"* ([Android developer verification on Play Console](https://developer.android.com/developer-verification/guides/google-play-console)). Nothing extra to click on the day; check the **Home** page for any pending item **[unverified]** (what the item looks like).

---

## 2. Create the app ([PC/9859152](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en))

**Stop if C2 is open.** The package name entered here is permanent: *"Package names … are unique and permanent … can't be deleted or re-used"* (PC/9859152).

1. Click **Create app**.
2. **App name:** the C2 name (*"You can change this later"*). The store title (≤ 30 characters) is set again in §3.2.
3. **Package name:** the C2 `applicationId`. Today's code still has the placeholder `com.kokannadian.companion` ([PLAY_SUBMISSION §0](PLAY_SUBMISSION.md#0-what-the-build-does-today-read-first)); the release build must use the same ID you type here. See §9 item 2.
4. **Default language:** English (United States) is the default *"When you upload an app"* (PC/9859152). Our copy is English; keep en-US unless Ko wants en-CA **[unverified]** (whether en-CA is offered as a default language).
5. **App or game:** **App**.
6. **Free or paid:** **Free.** The plan is a free download plus a one-time unlock ([PLAY_SUBMISSION step 9](PLAY_SUBMISSION.md#c-create-the-app)). *"Once your app has been offered for free, the app can't be changed to paid"* ([PC/6334373](https://support.google.com/googleplay/android-developer/answer/6334373?hl=en)).
7. **Contact email:** the C4 address (must equal `report_email`, [REPORTING §11](REPORTING.md#11-decisions-for-ko)).
8. **Declarations:** acknowledge **"Developer Program Policies"** and **"US export laws"**, and accept the **Play App Signing Terms of Service** (PC/9859152).
9. Click **Create app**. The app's **Dashboard** then lists the setup tasks (PC/9859152).

---

## 3. Main store listing

Text and art come from [LISTING.md](LISTING.md). **Read its [§1.0 release gate](LISTING.md#10-release-gate-read-first) first:** every claim must be true of the build you upload *today*. Don't paste anything from [§1.4a Coming soon](LISTING.md#14a-coming-soon-not-in-the-copy).

### 3.1 Store settings: category, tags, contact details

1. **Grow users › Store presence › Store settings** ([PC/9859673](https://support.google.com/googleplay/android-developer/answer/9859673?hl=en)).
2. **App category:** select the application type (**App**) and a category. **New: C19.** Help's examples: *Productivity* ("Notepad, to-do list, … calendar"), *Entertainment*, *Lifestyle*, *Communications* ("Messaging, chat/IM") (PC/9859673). Suggestion **[our reading]**: Productivity, because the true-today features are reminders, alarms, timers and notes (LISTING §1.3). Not News or Dating (News would bring the news declaration into scope, [APP-CONTENT-ANSWERS §6](APP-CONTENT-ANSWERS.md#6-news-apps)).
3. **Manage tags:** up to five (PC/9859673). Pick only tags a stranger would see as obviously relevant **[unverified]** (tag list).
4. **Contact details:** support email is required; phone and website are optional (PC/9859152). Email = C4; website = the C7 site once live.
5. **Save** (PC/9859673). Changes can take *"up to 24 hours"* to show.

### 3.2 Main store listing text

1. **Grow users › Store presence › Main store listing** ([PC/9866151](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en)); PC/9859152 calls the same area **Store listings** **[unverified]** (which label today's menu shows).
2. **App name** (≤ 30): C2 title, per [LISTING §1.2](LISTING.md#12-title).
3. **Short description** (≤ 80): [LISTING §1.3](LISTING.md#13-short-description-limit-80), word for word.
4. **Full description** (≤ 4,000): [LISTING §1.4](LISTING.md#14-full-description-limit-4000), after re-checking its feature table against the build.

### 3.3 Graphics ([PC/9866151](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en))

| Asset | Help's requirement | File |
|---|---|---|
| App icon | 32-bit PNG with alpha, 512 × 512, ≤ 1024 KB | `docs/store-assets/hi-res-icon-512x512.png` |
| Feature graphic | JPEG or 24-bit PNG (no alpha), 1024 × 500 | `docs/store-assets/feature-graphic-1024x500.png` |
| Phone screenshots | Min. 2 to publish; up to 8; JPEG or 24-bit PNG; 320–3840 px; long side ≤ 2× short side. For recommendation slots: ≥ 4 at ≥ 1080 px, 9:16 portrait | `docs/store-assets/screenshots/final/` in the order of [LISTING §1.7](LISTING.md#17-screenshot-captions-upload-set-0105-07-08) |

- Screenshot content rule: no *"Best," "#1," "Top," "New," "Discount," "Sale"* or price/promotion text (PC/9866151).
- **C15** (adult-reading Maya) gates the art; don't upload frames C15 hasn't cleared.
- **AI label:** each asset's creation flow shows a checkbox *"Regulations require that AI-generated content be labeled under certain circumstances"* or similar ([PC/17262077](https://support.google.com/googleplay/android-developer/answer/17262077?hl=en)). Tick per [PLAY_SUBMISSION §3.3](PLAY_SUBMISSION.md#33-ai-label-on-store-images) and `design/ART-LICENSES.md`.
- **Save** **[unverified]** (label).

---

## 4. App content

**Where:** **Monitor and improve › Policy and programs › App content** ([PC/9859455](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en)). Two other live pages say **Policy › App content** ([PC/9859655](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en)) and **Policy and programs › App content** (PC/9859455, sign-in section) **[unverified]** (which matches today's menu). The page has **Needs attention** and **Actioned** tabs. Each form opens with **Start declaration** or **Start**, and **Manage** once done.

Fill them in the order of [APP-CONTENT-ANSWERS §16](APP-CONTENT-ANSWERS.md#16-order-to-fill-in-play-console--app-content). The answers live there; this table is only the clicks.

| # | Form | Clicks (Help) | Answer and source | Blocked by |
|---|---|---|---|---|
| 1 | **Privacy Policy** | **Start declaration** → enter URL → save (PC/9859455) | The hosted URL ([LISTING §3](LISTING.md#3-where-to-host-the-privacy-policy-url-repo-is-private)). Must be public, worldwide, https, not a PDF (PC/9859455). Same URL as the build's `-PprivacyPolicyUrl` | C5, C7 |
| 2 | **Ads** | **Start declaration** → **Yes**/**No** → save (PC/9859455) | **No** ([§2](APP-CONTENT-ANSWERS.md#2-ads)) | — |
| 3 | **Sign-in details** | **Start** → **+ Add new instructions** → **Save** (PC/9859455; up to five sets) | **Yes, restricted** (one-time product) ([§4](APP-CONTENT-ANSWERS.md#4-sign-in-details-formerly-app-access)) | C14 |
| 4 | **Content rating** (IARC) | **Start** → email for IARC → select a category → **Next** → answer → **Save draft** or **Submit** on the Summary page (PC/9859655) | [§1](APP-CONTENT-ANSWERS.md#1-content-rating-iarc-questionnaire), [LISTING §2](LISTING.md#2-iarc-content-rating-questionnaire-draft-answers); worst case, flirting on. IARC category name **[unverified]** | C16 |
| 5 | **Target audience and content** | **Start** → **Target age** → … → **Save** ([PC/9867159](https://support.google.com/googleplay/android-developer/answer/9867159?hl=en)) | **C1: Variant B.** Tick 13–15, 16–17 and 18+ ([§5](APP-CONTENT-ANSWERS.md#5-target-audience-and-content-two-c1-variants)). Restrict Minor Access isn't offered for this audience (it needs *"18 and over as your app's only target age group"*, PC/9867159). **[FUTURE – PENDING teen setup]** The merged AgeGate is 18+. **Don't submit until the teen setup ships and the build matches** ([TEEN-MODE-IMPACT.md](TEEN-MODE-IMPACT.md)) | **C1** |
| 6 | **Data safety** | **Start** → read Overview → **Next** → Data types → **Next** → Data usage and handling (**Start** per type) → Store listing preview → **Submit** or **Save as draft**; CSV import/export exists ([PC/10787469](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)) | [DATA_SAFETY.md](DATA_SAFETY.md), incl. §8 (no account, no deletion URL) | C8, C9 |
| 7 | Advertising ID | **[unverified]** (clicks) | **No** ([§3](APP-CONTENT-ANSWERS.md#3-advertising-id)) | — |
| 8 | Government apps | **[unverified]** (clicks) | **No** ([§7](APP-CONTENT-ANSWERS.md#7-government-apps)) | — |
| 9 | Financial features | **[unverified]** (clicks); *"Even developers with apps that do not offer any financial features must complete this form"* ([PC/13849271](https://support.google.com/googleplay/android-developer/answer/13849271?hl=en)) | *"The app does not provide any financial features"* ([§8](APP-CONTENT-ANSWERS.md#8-financial-features)) | — |
| 10 | Health apps | **[unverified]** (clicks) ([PC/14738291](https://support.google.com/googleplay/android-developer/answer/14738291?hl=en)) | *"The app does not have any health features"* (judgement, [§9](APP-CONTENT-ANSWERS.md#9-health-apps)) | — |
| 11 | News and magazine apps | Only for in-scope apps (News category, or calls itself news) ([PC/16189314](https://support.google.com/googleplay/android-developer/answer/16189314?hl=en)) | Not in scope; answer **No** if asked ([§6](APP-CONTENT-ANSWERS.md#6-news-apps)) | C19 (not News) |
| 12 | Foreground service | Appears after an AAB with the service is uploaded **[unverified]** | Only if the overlay ships ([§11](APP-CONTENT-ANSWERS.md#11-foreground-service-specialuse)) | C13 |
| 13 | Permissions Declaration Form | Evaluated *"after you add your Android App Bundle"* (PC/9859455) | Only if prompted ([§12–§13](APP-CONTENT-ANSWERS.md#12-exact-alarms-schedule_exact_alarm)) | C13 |

Other forms the Console may list (AI-generated content, child safety, photo and video, Health Connect) are covered in [APP-CONTENT-ANSWERS §14](APP-CONTENT-ANSWERS.md#14-other-declarations-play-lists). The full current list can only be seen logged in **[unverified]**.

---

## 5. The in-app product (C10, C11)

### 5.1 First: payments profile and bank account

Selling anything needs a payments profile linked to the Console ([PC/1153481](https://support.google.com/googleplay/android-developer/answer/1153481?hl=en): *"set up a payments profile"*).

1. **Create it** ([PC/7161426](https://support.google.com/googleplay/android-developer/answer/7161426?hl=en)): **Manage account › Play apps settings › Monetization settings › Payments profile** → **Create payments profile**. Enter legal name and address (*"We don't allow you to use a PO box address"*), primary contact, business website (C7 site), product category, customer support email (C4) and the **credit card statement name** (use the C2 name). Click **Submit**. *"You can't change your business location country."*
2. **Add the bank account** ([PC/13628312](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en)): **Settings** → under **"Monetization"** select **Payments profile** → **"How you get paid"** → **Add payment method** → bank details → **Save**.
3. **Verify it** (PC/13628312): same section → **Verify** → either a small **deposit challenge** (confirm the amount in the Console) or uploading **official bank documents**. Time for the deposit to arrive: **[unverified]**.
4. The two pages give different menu paths for the same Payments profile page (§9 item 1) **[unverified]** (which is current). If one path isn't there, try the other.
5. Tax info: **[unverified]** where Play asks for it; PC/7161426 doesn't mention it.

### 5.2 Pick the product ID before building (C11)

- *"Product IDs need to be unique for your app, and they can't be changed or reused after they've been created. Product IDs must start with a number or lowercase letter and can contain numbers (0-9), lowercase letters (a-z), underscores (_), and periods (.)"* ([PC/1153481](https://support.google.com/googleplay/android-developer/answer/1153481?hl=en)). Nothing starting with `android.test`.
- The placeholder `TODO_KO_full_unlock` (`app/build.gradle.kts:62`) is **not** a valid ID (uppercase), on purpose: the billing build refuses it (`app/build.gradle.kts:70`) and checks the same pattern (`app/build.gradle.kts:68`). The suggestion in PLAY_SUBMISSION step 23 is `full_unlock`. **Ko picks the final ID (C11).**
- The ID is just a string in the build, so Ko can choose it, build the billing AAB with it, upload that AAB, then create the product with the same ID.

### 5.3 Upload a billing build first

*"To offer an in-app product, you need to declare the `com.android.vending.BILLING` permission in your app's APK manifest file"* (PC/1153481). Upload the billing build (`bundlePlayRelease -PplayBilling=true -PunlockProductId=<C11 ID>`, Lead's rule, [PLAY_SUBMISSION §6](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags)) to **internal testing** or as the closed-test draft (§7) before creating the product. Whether the Console blocks product creation without it: **[unverified]**.

### 5.4 Create the one-time product ([PC/16430488](https://support.google.com/googleplay/android-developer/answer/16430488?hl=en))

1. **Monetize with Play › Products › One-time products** → **Create one-time product**. (Older PC/1153481 still says **In-app products**; §9 item 4.)
2. **Product ID:** the C11 ID. **Name** and **Description**: plain and accurate (*"product metadata … should be accurate, not be misleading"*). Name/description text: **[unverified]** (not drafted yet); keep it to what the unlock really does (PRICING).
3. **Tax, compliance, and programs:** configure **[unverified]** (which options apply). Click **Next**.
4. **Purchase option:** enter a **Purchase Option ID** **[unverified]** (allowed characters) (suggest `buy`), **Purchase type: Buy**. Under advanced options choose **Digital content** **[our reading]**; leave quantities off.
   - Keep **exactly one** purchase option. Our code reads the single `oneTimePurchaseOfferDetails` (`licensing-play/src/main/kotlin/com/kokannadian/companion/licensing/play/PlayStoreBillingClient.kt:81`); which option it returns when there are several is **[unverified]**.
5. **Price (C10):** suggestion US$9.99 ([PRICING §2](PRICING.md#2-price-points-for-our-model)). **Set prices › Bulk edit pricing** → select regions → **Continue** → price and currency → **Apply** → **Continue**. Check the CAD price Play proposes (PRICING §7 item 1).
6. **Activate.** *"Before they can be tested, your one-time products … need to be published"* ([PC/6062777](https://support.google.com/googleplay/android-developer/answer/6062777?hl=en)) **[unverified]** (whether Activate alone counts as published).

---

## 6. Licence testers ([PC/6062777](https://support.google.com/googleplay/android-developer/answer/6062777?hl=en))

Lead's rule: **every closed tester is also a licence tester**, so nobody pays real money ([PLAY_SUBMISSION §6](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags)).

1. **Settings › License testing** (account-level, not per app).
2. Choose **Google Groups** (enter `name@googlegroups.com`; no user limit) or **Email lists** (pick a list or **Create list**; up to 2,000 addresses). Use the **same** group or list as the closed test (C17; [CLOSED-TEST-PLAN §3](CLOSED-TEST-PLAN.md#3-google-group-or-email-list-kos-decision)).
3. **Save changes.**
4. *"Your own publishing account is always considered a licensed tester."*
5. Licence testers get test payment methods such as *"Test instrument, always approves"* and aren't charged ([Android Developers: Test Google Play Billing](https://developer.android.com/google/play/billing/test)). Testing also needs the app published to a track and the product active (PC/6062777).

---

## 7. Closed test (12 testers × 14 days)

Rule: *"must run a closed test for their app with a minimum of 12 testers who have been opted in continuously for at least 14 days"* ([PC/14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)). Plan, schedule and tester text: [CLOSED-TEST-PLAN.md](CLOSED-TEST-PLAN.md) and [TESTER-INVITE.md](TESTER-INVITE.md).

**Before:** recruit (C17). Testers must **not** be internal testers: *"A user who opts into your app's internal test is no longer eligible to receive an open or closed test"* until they opt out ([PC/9845334](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en)).

### 7.1 Testers ([PC/9845334](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en))

1. **Test and release › Testing › Closed testing** → **Manage track** → **Testers** tab.
2. **Email list:** **Create email list** → name, addresses → **Save changes** → **Create**. Or **Google Groups:** enter `yourgroupname@googlegroups.com` (*"users must join the group before opting into your test"*).
3. **Feedback URL or email** (shown on the opt-in page): the C4 address, or the feedback form from [CLOSED-TEST-PLAN §7](CLOSED-TEST-PLAN.md#7-feedback-template).
4. **Save changes.**
5. Countries/regions for the track: *"Changes to distributed countries and regions apply across all tracks"* (PC/9845334). Where to set them on the track: **[unverified]**. Include every country your testers live in; the wider launch list is P7.

### 7.2 Release ([PC/9859348](https://support.google.com/googleplay/android-developer/answer/9859348?hl=en))

1. Same page → **Create new release** (*"If Create new release is disabled, complete any outstanding setup tasks listed on your Dashboard page"*).
2. First release: follow the **Play App Signing** prompt (Google-generated key is the default; [PLAY_SUBMISSION step 8](PLAY_SUBMISSION.md#b-before-the-first-upload-code-not-console)).
3. **Upload** the billing AAB (§5.3), or **Add from library** if already uploaded to internal testing. Never a `forceUnlocked` build.
4. **Release name** (e.g. the versionName) and **release notes** (≤ 500 characters per language; no promotion).
5. **Save as draft** or **Next** → review errors/warnings → **Preview and confirm** → **Start rollout** (exact button text for a closed track: **[unverified]**).
6. Changes that need review collect on **Publishing overview** under *"Changes not yet sent for review"* and are *"not automatically sent for review"* ([PC/9859751](https://support.google.com/googleplay/android-developer/answer/9859751?hl=en)); send them (**Send for review**, wording from PC/9859455 sign-in section **[unverified]** (for this page)).
7. Review: *"For certain developer accounts, we'll take more time … review times of up to seven days or longer in exceptional cases"* (PC/9859751).

### 7.3 Opt-in link and day 0 (C18)

1. The link shows only when the app status is **Published** (*"Apps in 'Draft' or 'Pending publication' status do not display an opt-in link"*), and the first test link *"can take several hours to become available"* (PC/9845334).
2. **Testers** tab → copy the shareable link → it's `{{opt_in_url}}` in [TESTER-INVITE](TESTER-INVITE.md) (C18). Check it with one test account first (CLOSED-TEST-PLAN §3).
3. Send the invite (Ko sends it, not us).
4. Count opted-in testers daily. *"Testers who opt in, test for fewer than 14 days, and then opt out do not count"*; re-joining restarts that person's 14 days (PC/14151465). Day numbering: [CLOSED-TEST-PLAN §6](CLOSED-TEST-PLAN.md#6-the-14-day-schedule).
5. Feedback in the Console: **Monitor and improve › Ratings and reviews › Testing feedback** (PC/14151465). Keep a record; the production form asks for a summary.

---

## 8. Production access, then the production release

### 8.1 Apply ([PC/14151465](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en))

Only after ≥ 12 testers have 14 complete consecutive days (CLOSED-TEST-PLAN §6, day 15+). Prepared answers: [CLOSED-TEST-PLAN §9](CLOSED-TEST-PLAN.md#9-production-access-answers-to-prepare).

1. **Dashboard** → **Apply for production**.
2. **'About your closed test'**: how easy recruiting was; tester engagement (all features used? usage like production?); feedback summary and how it was collected → **Next**.
3. **'About your app/game'**: target audience (must match C1), value proposition, estimated first-year install range → **Next**. *"Your answers are not displayed publicly."*
4. **'About your production readiness'**: what changed after the test; how you decided it was ready → **Apply**.
5. *"If you click Discard or leave the page without clicking Next, your changes are not saved"*: draft answers offline first.
6. *"Review usually takes seven days or less, but can occasionally take longer."* The result is emailed to the account owner. Keep testers opted in meanwhile (Google may ask for more testing).

### 8.2 Production release ([PC/9859348](https://support.google.com/googleplay/android-developer/answer/9859348?hl=en), [PC/6346149](https://support.google.com/googleplay/android-developer/answer/6346149?hl=en))

⛔ PLAY_SUBMISSION's hard gates first: real billing gateway on `main`, copyleft dex check of the actual AAB ([step 24](PLAY_SUBMISSION.md#f-releases)), and P1–P16 in KO-DECISIONS.

1. **Test and release › Production** → set countries (P7) **[unverified]** (where) → **Create new release**.
2. **Add from library** (the tested AAB) or **Upload**; release name; release notes.
3. **Next** → **Preview and confirm**. *"Rollout percentage options are unavailable for a first release"* and *"Staged rollouts can only be used for app updates"*. So the first production release goes to 100% of the chosen countries.
4. **Start rollout** (Help: *"clicking Start rollout to production publishes your app to all Google Play users in your selected countries or regions"*), then send the changes for review on **Publishing overview** (§7.2 step 6).
5. Review time: up to seven days or longer for some accounts (PC/9859751). Later updates can use a staged rollout percentage (PC/6346149) and **managed publishing** to choose when an approved update goes live (PC/9859751).

---

## 9. Contradictions and gaps found

First flagged 2026-10-30 in PR #116 without editing other docs. **Status updated 2026-10-30 (`feature/play-submission-fixes`, from `main` @ `6ec6403`): all seven items are resolved in the other docs.** Where Help pages still disagree with each other (items 1, 5 and 7), the fix states both and keeps the **[unverified]** mark rather than picking one.

1. **Payments-profile path.** ✅ **Resolved.** PLAY_SUBMISSION step 5 used only PC/7161426's *Manage account › Play apps settings › Monetization settings › Payments profile*; PC/13628312 (also live) says *Settings › Monetization › Payments profile*. [PLAY_SUBMISSION step 5](PLAY_SUBMISSION.md#a-developer-account) now gives both, cites both, and marks the Console path **[unverified]** (same as §5.1 here).
2. **Package name is entered at Create app.** ✅ **Resolved.** PC/9859152 lists *"Enter a package name"* in the Create app form. [PLAY_SUBMISSION steps 6 and 9](PLAY_SUBMISSION.md#b-before-the-first-upload-code-not-console) and [KO-DECISIONS C2](KO-DECISIONS.md#1-before-the-closed-test-20-items) now say the package name / `applicationId` must be final **before Create app**.
3. **Device verification missing.** ✅ **Resolved.** [PLAY_SUBMISSION step 3](PLAY_SUBMISSION.md#a-developer-account) now has a device-verification bullet citing [PC/14316361](https://support.google.com/googleplay/android-developer/answer/14316361?hl=en), PC/6112435 Step 6 and PC/10841920 (§1.4 here).
4. **"In-app product" vs "one-time product".** ✅ **Resolved.** [PLAY_SUBMISSION step 23](PLAY_SUBMISSION.md#f-releases) now uses **One-time products** with a **Purchase Option ID** ([PC/16430488](https://support.google.com/googleplay/android-developer/answer/16430488?hl=en)), notes that PC/1153481 still says *In-app products*, and keeps one purchase option (§5.4 step 4).
5. **App content menu path.** ✅ **Resolved (as a stated disagreement).** Three Help pages give three paths (§4). [PLAY_SUBMISSION §5 D](PLAY_SUBMISSION.md#d-app-content-declarations-pc9859455) now lists all three and marks the Console path **[unverified]**.
6. **Store category undecided.** ✅ **Resolved.** [PLAY_SUBMISSION step 21](PLAY_SUBMISSION.md#e-store-listing) now points its [DECISION] to **C19**. (PLAY_SUBMISSION §4's "All Other App Types" is the IARC questionnaire category, not the store category **[unverified]**.)
7. **Store listing page name.** ✅ **Resolved (as a stated disagreement).** PC/9866151 says **Main store listing**, PC/9859152 says **Store listings** (and gives the same path for Store settings, which PC/9859673 puts under **Store settings**). [PLAY_SUBMISSION §5 E](PLAY_SUBMISSION.md#e-store-listing) now states both and marks the page name **[unverified]**.

No contradiction found with: the US$25 fee, D-U-N-S 30 days, 12 × 14 rule, internal-tester exclusion, opt-in link only when Published, "seven days or less" production-access review, Free→Paid one-way rule.

## 10. Ko decisions used here

| Item | Where |
|---|---|
| C1 audience (**13+ with a teen setup; waits for the build**) | §4 row 5, §8.1 step 3 |
| C2 name and `applicationId` | §2 steps 2–3, §3.2, §5.1 |
| C3 account type | §1.1 |
| C4 contact email | §1.3, §2 step 7, §3.1, §5.1, §7.1 |
| C5 developer name | §1.3, §4 row 1 |
| C7 hosting / privacy URL | §3.1, §4 row 1, §5.1 |
| C8, C9 data safety | §4 row 6 |
| C10 price | §5.4 step 5 |
| C11 product ID | §5.2–§5.4 |
| C13 overlay | §4 rows 12–13 |
| C14 reviewer access | §4 row 3 |
| C15 art | §3.3 |
| C16 rating | §4 row 4 |
| C17 recruiting | §6, §7 |
| C18 opt-in link | §7.3 |
| **C19 store category and tags (new)** | §3.1 |
| P7 where to launch | §7.1, §8.2 |

## 11. Sources (all read 2026-10-30)

Play Console Help, `https://support.google.com/googleplay/android-developer/answer/<id>?hl=en`: 6112435 (register), 13634885 (account types), 13628312 (required info, payment method), 10841920 (identity verification), 14316361 (device verification), 9859152 (create app), 6334373 (prices, free/paid), 9859673 (category), 9866151 (preview assets), 17262077 (AI label), 9859455 (App content), 9859655 (content rating), 9867159 (target audience), 10787469 (data safety), 13849271 (financial features), 14738291 (health), 16189314 (news declaration), 7161426 (payments profile), 1153481 (in-app products), 16430488 (one-time products), 6062777 (licence testing), 9845334 (testing tracks), 9859348 (prepare a release), 9859751 (publishing status), 6346149 (staged rollouts), 14151465 (testing requirements, production access). Android Developers: [developer verification on Play Console](https://developer.android.com/developer-verification/guides/google-play-console), [Test Google Play Billing](https://developer.android.com/google/play/billing/test).

**Correction (2026-10-30):** §11 of the first version said the earlier-cited article 15574908 "returns 404". That was our fetch error: it 404s only under the **developer** Help URL (`/googleplay/android-developer/answer/15574908`). The real page is the end-user Google Play Help article [Apps, games, & in-app purchases (including subscriptions) refund policies](https://support.google.com/googleplay/answer/15574908?hl=en), live on 2026-10-30, and it says: *"Within 48 hours: You may be able to get a refund depending on the details of the purchase."* SUPPORT-FAQ (en and fr), and `site/support.html`, cite that working URL. This runbook doesn't rely on it.
