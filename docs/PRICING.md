# PRICING.md: price and trial decision sheet (for Ko)

Checked **2026-10-29** (America/Edmonton). Every price below comes from a page fetched that day; the URL is in the row. **[UNVERIFIED]** marks anything we couldn't confirm from a primary source. Nothing here is decided until Ko ticks it in [Decisions for Ko](#7-decisions-for-ko). Background and the store choice are in [STORE.md](STORE.md) §3 and decisions 7–8.

**Short version:** keep the model (free download, trial, then one `full_unlock` purchase). Price it at **US$9.99** (Play converts it to local prices; Ko checks the CAD price in Play Console). Ko would get about **US$8.49** per sale. For the closed test, use the real billing build and make every tester a Play licence tester; `forceUnlocked` is for sideloaded tester APKs only (Lead's decision, see §4).

## 1. Comparable apps

**How these were read.** Google Play's web listing doesn't print in-app prices as text, but each listing page carries the range Play shows under "In-app purchases" ("$X – $Y per item") and the listing's currency (`priceCurrency`). We fetched every listing twice, with `gl=US` and `gl=CA`, and Play returned USD and CAD respectively. **Play shows prices by region**, so the same app costs different amounts in different countries. Play's range doesn't say which item is the subscription, so where the app is also on Apple's App Store we add Apple's itemised list (US and Canada storefronts). Apple prices are a guide to the plan prices, not proof of the Play price.

### Cloud companion apps (subscriptions)

| App | Model | Google Play in-app range, US (USD) / Canada (CAD) | Plan prices from Apple's App Store, US (USD) / Canada (CAD) | Sources |
|---|---|---|---|---|
| Replika (Luka) | Free + subscriptions (Pro, Ultra, Platinum) + gems | $0.99–$299.99 / $1.29–$384.99 | Monthly $7.99 or $14.99; yearly $49.99 or $69.99; Platinum $89.99. CA: monthly $10.49 or $18.99; annual $62.99, $66.99, $99.99; Ultra annual $114.99; Platinum $123.99. Replika's help centre says prices are shown only in the app and the store | [Play](https://play.google.com/store/apps/details?id=ai.replika.app), [App Store US](https://apps.apple.com/us/app/replika-ai-companion-chat/id1158555867), [App Store CA](https://apps.apple.com/ca/app/replika-ai-companion-chat/id1158555867), [help: Choosing a Subscription](https://help.replika.com/hc/en-us/articles/39551043419149-Choosing-a-Subscription) |
| Character.AI (c.ai+) | Free with ads + subscriptions + "Charms" | $0.99–$99.99 / $1.39–$139.99 | c.ai+ $9.99/mo or $94.99/yr; Lite $4.99 or $2.49. CA: c.ai+ $12.99/mo or $129.99/yr; Lite $6.99 or $2.99 | [Play](https://play.google.com/store/apps/details?id=ai.character.app), [App Store US](https://apps.apple.com/us/app/id1671705818), [App Store CA](https://apps.apple.com/ca/app/id1671705818) |
| Nomi | Free + subscriptions + credits | $4.99–$99.99 / $6.99–$139.99 | Standard $15.99/mo, $39.99/quarter, $99.99/yr; Launch $9.99/mo or $59.99/yr. CA: Standard $19.99/mo, $49.99/quarter, $129.99/yr; Launch $12.99/mo or $79.99/yr | [Play](https://play.google.com/store/apps/details?id=ai.nomi.twa), [App Store US](https://apps.apple.com/us/app/id6450270929), [App Store CA](https://apps.apple.com/ca/app/id6450270929) |
| Kindroid | Free + subscriptions + credits | $3.49–$159.99 / $4.69–$224.99 | $15.99/mo, $42.99/3 mo, $159.99/yr; Ultra $28.99; MAX $68.99. CA: $19.99/mo, $59.99/3 mo, $199.99/yr; Ultra $39.99; MAX $99.99 | [Play](https://play.google.com/store/apps/details?id=com.kindroid.app), [App Store US](https://apps.apple.com/us/app/id6451038161), [App Store CA](https://apps.apple.com/ca/app/id6451038161) |
| Paradot (WithFeeling.AI) | Free + in-app purchases | $0.49–$69.99 / $0.79–$95.99 | Not found on Apple's US search. The plan price isn't shown on paradot.ai (the page we fetched shows only a title) | [Play](https://play.google.com/store/apps/details?id=com.withfeelingai.test) |
| Chai (Chai Research) | Free with ads + Pro subscription (+ "MAX" add-on) | $0.99–$899.99 / $1.29–$1,249.99 | Apple US/CA pages for id1544750895 show no in-app list to our fetcher. Chai's own FAQ: Pro **$159.99/yr or $9.99/week** with a 24-hour free trial; MAX $90/month or $0.66 per 1,000 tokens (currency not stated, likely USD [UNVERIFIED]) | [Play](https://play.google.com/store/apps/details?id=com.Beauchamp.Messenger.external), [Chai FAQ](https://www.chai-ai.com/faq) |
| Talkie (SUBSUP) | Free with ads + in-app purchases | $0.49–$199.99 / $0.79–$289.99 | Not found on Apple's US search. The plan price isn't shown on talkie-ai.com (no prices in the page we fetched) | [Play](https://play.google.com/store/apps/details?id=com.weaver.app.prod) |

### On-device / offline apps on Google Play (one-time purchase)

| App | Model | Google Play price, US (USD) / Canada (CAD) | Source |
|---|---|---|---|
| **Layla** (Layla Network; on-device companion, downloads a ~4 GB model, needs 8 GB+ RAM per its listing) | **Paid app, one-time** + optional in-app items | **$19.99 / $26.99** to buy; in-app $4.99–$249.99 / $6.99–$349.99 | [Play](https://play.google.com/store/apps/details?id=com.layla) |
| Cognivara AI (on-device *task assistant*, not a companion; "Pay once and use forever") | Paid app, one-time | $4.99 / $6.99 | [Play](https://play.google.com/store/apps/details?id=com.cognivara.app) |
| Cortis (on-device chat, not a companion) | Free + in-app "Pro" | Free; in-app $2.99–$49.99 / $4.09–$70.99 | [Play](https://play.google.com/store/apps/details?id=app.neron.cortex) |

In this search we found no other Play companion app that sells a one-time unlock after a free trial, which is our model (not an exhaustive search). That's a gap in the market, but it also means there's no direct price to copy.

**What this says:** cloud companions charge about **US$10–16 a month** (CA$13–20) for the main plan, because every message costs them server time. The one on-device companion we found sells for **US$19.99 once**. We have no per-message cost, so a one-time price below one or two months of a cloud plan is easy to explain.

**Fuller comparison (2026-10-30):** [COMPETITORS.md](COMPETITORS.md) rechecks these US prices (none changed) and adds Play age ratings, minimum ages, phone actions, on-device vs cloud, and regulatory and press issues for eight apps. It's for internal planning only, not listing copy.

## 2. Price points for our model

Our model: free download, a free trial, then one non-consumable in-app product `full_unlock` (product ID still a placeholder, `TODO_KO_full_unlock`). Everything runs on the phone, so a sale costs us nothing after Google's fee.

**Google's fee** ([Service fees](https://support.google.com/googleplay/android-developer/answer/112622?hl=en), fetched 2026-10-29). It changed in 2026, so the old "15% on the first $1M" line is only part of it now:
- **Buyers in the US, EEA and UK** (from 2026-06-30) and **Australia and Japan** (from 2026-09-30): on the developer's first **US$1M a year**, the fee is **10% service + 5% billing fee = 15%**. Above US$1M, a one-time purchase pays 20% + 5% (new installs) or 25% + 5% (existing installs), or less in Google's Apps Experience program.
- **Everywhere else, including Canada**, until the new fees roll out: **15% on the first US$1M a year for developers enrolled in the 15% tier**, 30% above. **Ko has to enrol** in the 15% tier in Play Console, or Canadian sales pay 30%.
- So below US$1M a year, Ko keeps about **85%** everywhere, if enrolled. The table ignores sales tax/VAT: whether the fee is taken before or after tax in each country is **[UNVERIFIED]** here.

| Price (US base) | Ko gets per sale (85%) | Sales to make US$1,000 | Reasoning |
|---|---|---|---|
| **US$4.99** | about **US$4.24** | 236 | Impulse price, close to Cognivara (US$4.99). Easiest yes for people unsure their phone runs the model well. Looks cheap next to Layla (US$19.99) and might read as "toy". Most sales needed. |
| **US$9.99** ⭐ (STORE.md's current pick) | about **US$8.49** | 118 | Less than one month of Nomi Standard (US$15.99) or Kindroid (US$15.99), about one month of c.ai+ (US$9.99). Half of Layla. The trial already shows whether the phone copes, which supports a mid price. |
| **US$14.99** | about **US$12.74** | 79 | Still below Layla and about one month of Nomi or Kindroid. Fits if reviews say Maya is clearly better than other offline apps. Higher refund risk from buyers whose phones are slow. |

Play converts the US price into local prices, which Ko can edit per country in Play Console. Picking the US price doesn't fix the Canadian price. Ko should check the CAD price Play suggests before publishing.

Play also lets a one-time product have a **discount offer**, a **pre-order offer** or a **rent** option ([Multiple purchase options and offers](https://developer.android.com/google/play/billing/one-time-product-multi-purchase-options-offers)). A launch discount (for example US$9.99 shown as US$6.99 for the first weeks) is possible later without a new product.

## 3. Trial options

**Today (code on `main`):** `licensing/src/main/kotlin/com/kokannadian/companion/licensing/TrialConfig.kt` sets `TRIAL_DAYS = 3` and `TRIAL_MESSAGES = 50`, whichever runs out first, with all features on. It starts at **first launch** (the first `checkpoint()` on resume sets `startWallMillis`; STORE.md row 8a). Trial time is counted with the monotonic clock, so moving the phone's clock doesn't help (`TrialAccounting.kt`). Trial state lives in a DataStore with backups off (`android:allowBackup="false"`), so **reinstalling or clearing app data starts a new trial**. That's an accepted gap for an app with no account and no server.

**Play's own free trial doesn't apply to us.** In Play Console a free trial is a phase of a *subscription* offer ("Free trials must be between 3 days and 3 years", [Create and manage subscriptions](https://support.google.com/googleplay/android-developer/answer/140504?hl=en)). One-time products support only buy/rent options with discount and pre-order offers ([same page as above](https://developer.android.com/google/play/billing/one-time-product-multi-purchase-options-offers)). A one-time `full_unlock` therefore needs **our own trial**, which is what `TrialConfig` is.

| Option | How it feels | Notes |
|---|---|---|
| **A. 3 days or 50 messages, from first launch** (current) | Short. Time runs while the 1.1 GB model downloads and during onboarding | No code change |
| B. 3 days or 50 messages, **from the first message** | Fairer: the clock starts when she actually talks | Small change in `TrialAccounting` (STORE.md row 8a) |
| C. Messages only (e.g. 75), no time limit | Light users never feel rushed; heavy users decide in one evening | Change the two constants; the time limit can't be fully removed without a code change, since `TrialLimits` needs a positive duration |
| D. 7 days or 100 messages | Generous; more people see the slow-phone problem before paying | Constants only; more people may never pay |
| E. Paid upfront, no trial (STORE.md option B) | Simplest | STORE.md §3 notes Play buyers can cancel a paid app within 2 hours (not re-checked here); weak phones would mean refunds |

## 4. Closed tests: licence testers or `forceUnlocked`

**Lead's decision (Lead's rule, not Ko's; 2026-10-29):** closed tests use the billing build (`-PplayBilling=true`) plus Play licence testers; `-PforceUnlocked=true` is only for sideloaded test APKs ([PLAY_SUBMISSION.md §6](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags)). That is approach 3 below. It replaces Lead's earlier rule, "closed-test builds stay unlocked". The findings and options below are kept as the background.

What we found:
- **Play needs an app bundle.** New apps must publish with the Android App Bundle ([About app bundles](https://developer.android.com/guide/app-bundle)). We assume this covers testing tracks too **[UNVERIFIED]**. Our Gradle **refuses** `bundle*Release -PforceUnlocked=true` (`app/build.gradle.kts`, the `forceUnlocked` guard). So today a `forceUnlocked` build can go to sideloaded testers (GitHub pre-release APKs) but **not to a Play closed test**.
- **Licence testers don't pay.** Licence testers get test payment methods ("Test instrument, always approves / always declines", delayed and charge-back cards) that don't charge real money, and the purchase sheet shows a test notice ([Test your integration](https://developer.android.com/google/play/billing/test)). Ko adds them in Play Console › Settings › License testing, by email list (up to 2,000 per list) or Google Group ([Application licensing](https://support.google.com/googleplay/android-developer/answer/6062777?hl=en)).
- **Other testers pay real money.** "Users incur actual charges for their test track purchases unless the user is a license tester" ([Test your integration](https://developer.android.com/google/play/billing/test)). A closed tester who isn't on the licence list and taps Unlock is charged for real.
- To buy the same non-consumable again in a test, Ko refunds and revokes it in Play Console (same page).

| Approach | Good | Bad |
|---|---|---|
| **1. Real billing build + every closed tester is a licence tester** ⭐ | The exact AAB that goes to production is the one tested, including the paywall, buy, restore and refund (the PLAY_SUBMISSION §6 hard gate needs this anyway). No money changes hands. No special build to forget about. | Testers see the trial end and the paywall (they tap a test card to unlock). Ko has to keep the licence list and the closed-test list in sync (use one Google Group for both). Broke Lead's old rule (since replaced, above). |
| 2. `forceUnlocked` bundle for the closed test | Testers never see the paywall (Lead's rule) | Needs the bundle guard lifted, and an always-unlocked AAB could be promoted to production by mistake. Play promotes the same bundle between tracks. Billing is then untested by the 12 testers. |
| 3. Mixed: licence testers get the real build; `forceUnlocked` APKs stay for sideloaded testers only | Sideloaded (GitHub) testers stay unlocked; Play testing stays real | Two kinds of tester build to explain |

**Recommendation: 3**, i.e. approach 1 for everything on Play, with `forceUnlocked` kept for sideloaded APKs. **Adopted by Lead** (above).

## 5. Checking purchases only on the phone: risks

Today the app asks Google Play on the phone whether `full_unlock` is owned, acknowledges it, and caches "unlocked" so it works offline (`licensing/.../billing/UnlockCoordinator.kt`). There is no server. Google recommends checking purchases on a server ([Fight fraud and abuse](https://developer.android.com/google/play/billing/security); [Integrate](https://developer.android.com/google/play/billing/integrate), step "Verify the purchase on your server"). In plain words:

- **Patched phones.** Someone with a rooted phone or a patched copy of the app can make it think the purchase happened. The app doesn't check the purchase signature, and even if it did, that check could be patched out too. Expect some piracy; most people won't bother for a US$10 app.
- **Late refunds.** If someone is refunded (by Google, by Ko, or through a card charge-back), Play stops listing the purchase. Our app re-checks every time it comes to the front and then removes the unlock (`restore()` → `setUnlocked(false)`), but only when the phone is online. **A phone that stays offline keeps the unlock.** We also never hear about refunds as they happen: that needs a server listening to Google's notifications or calling the [Voided Purchases API](https://developers.google.com/android-publisher/voided-purchases).
- **Token reuse.** Each purchase has a token. Without a server we can't see that one token is being used on many installs. In practice the unlock follows the Google account that bought it, so a normal user can't share it, but a patched app could replay one.
- **Free trials again.** Reinstalling resets the trial (§3).

**What a server check would cost:**
- **Privacy:** each phone would send its purchase token (and something to identify the install) to our server. That's a new data flow for PRIVACY.md and the Data safety form ("Purchase history"), and it breaks "nothing leaves your phone except the store itself".
- **Money and work:** a small always-on endpoint (serverless is fine) plus a Google Cloud service account allowed to call the Play Developer API. Its key is a secret to store safely. Hosting would likely be a few dollars a month or less at our size **[UNVERIFIED estimate, no quote taken]**. The Play Developer API itself has no listed per-call price that we found **[UNVERIFIED]**. The real cost is upkeep: if the server is down, paying users must not be locked out.
- **Suggestion:** ship v1 phone-only (already the documented choice in [STORE.md](STORE.md#licence-check-approach-per-store)) and revisit if piracy shows up in the numbers.

## 6. Third-party notice for the Play Billing Library

- **Licence:** `com.android.billingclient:billing:9.1.0`'s POM declares the **Android Software Development Kit License** (`https://developer.android.com/studio/terms.html`). We checked the POM in the Gradle cache.
- **Bundled notices:** the AAR contains `third_party_licenses.txt` (744,708 bytes) and an index `third_party_licenses.json` with **65 entries** (AndroidX libraries, Guava, Protocol Buffers, Kotlin, Dagger, JSR 305/330 and others). The AAR's `classes.jar` holds `com/android/billingclient/api` (269 classes) and `com/google/android/gms/internal/play_billing` (337 classes), so some third-party code is likely built into the library itself; we haven't worked out which entries that is. The Play services AARs it pulls in (`base`, `basement`, `tasks`, `location`, `places-placereport`) and `transport-runtime` each ship their own `third_party_licenses.txt/.json` too.
- **Google's guidance:** "you are responsible for displaying open source library notices used in your app"; Google offers the `oss-licenses-plugin` and the `play-services-oss-licenses` library to collect and show them ([Include open source notices](https://developers.google.com/android/guides/opensource)).
- **Done (feature/oss-notices):** the notices now ship in the app.
  - **How:** a Gradle task (`playReleaseBundledNotices` in `app/build.gradle.kts`) reads `third_party_licenses.json/.txt` from every library in the `playRelease` runtime classpath and writes them into generated assets (`licences/bundled/`). Settings › About › Open-source licences shows them under "Notices included in Google Play libraries", one row per library, every notice as supplied. Builds without those libraries (debug, default release, `direct`) have no such section.
  - **Count (Billing 9.1.0 build):** 7 libraries carry 142 notices: Billing 65, `play-services-basement` 17, `-base` 16, `-tasks` 16, `-location` 16, `-places-placereport` 11, `transport-runtime` 1 (`transport-api`, `transport-backend-cct` and `firebase-encoders-json` ship empty indexes). We ship all of them rather than guess which code is compiled in.
  - **Why not Google's `oss-licenses-plugin` (0.13.0):** it adds no runtime dependency (the `play-services-oss-licenses` UI library is separate; dependency reports for debug, default release and billing release are unchanged with it applied). But it keeps one text per notice name, and Billing and Play services ship **different texts under the same name** (Kotlin 28,564 vs 105,133/112,095 bytes, J2ObjC, Dagger), so some notices would be dropped. It would also add generated resources to every variant.
  - **Gate:** `scripts/check-bundled-notices.sh` (in `verify.sh` and CI) runs `:app:checkBundledLicenceNotices -PplayBilling=true`, which re-reads each library and fails if the merged `playRelease` assets miss any notice, byte for byte. `LicenceNoticesTest` checks the generated list in the release unit tests.
- **Still open:** the curated rows `play-billing` (`LicenseRef-Android-SDK-License`, `play-billing.txt`) and `google-datatransport` (Apache-2.0) in `app/src/main/assets/licences/index.tsv` stay; the 142 notices (80 distinct texts) are reviewed in [NOTICES-REVIEW.md](NOTICES-REVIEW.md): families, flagged terms (Android SDK License, copyleft parts of the J2ObjC/Kotlin/STL notices, Apache §4(d)) and open questions for Ko / a lawyer **[NOT LEGAL ADVICE]**. Re-run the gate after any Billing or Play services version bump (it runs on every `verify.sh`).

## 7. Decisions for Ko

1. **Price:** US$4.99, **US$9.99** (recommended) or US$14.99. Then check the CAD and other local prices Play suggests.
2. **Enrol in Play's 15% service-fee tier** (otherwise Canadian sales pay 30%).
3. **Trial:** keep 3 days / 50 messages from first launch (A), start at the first message (B), or another option from §3.
4. ~~**Closed test**~~ **Decided by Lead (not Ko):** billing build with every closed tester a licence tester; `forceUnlocked` only for sideloaded APKs (§4). Ko's part: add the testers to License testing (one Google Group for both lists).
5. **Server check:** stay phone-only for v1 (recommended) or plan a server (privacy and upkeep cost, §5).
6. **Launch discount:** none, or a Play discount offer at launch (§2).
7. **Product ID:** create the one-time product in Play Console and give us the real ID to replace `TODO_KO_full_unlock`.
