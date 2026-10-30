# STORE.md: store, price and name decision brief

Status: **draft for Ko to decide.** Nothing has been signed up for, paid or published.
Research date: 2026-10-29. Every fee, price and policy line has a source link. **[UNVERIFIED]** marks anything we couldn't confirm from a primary source.
None of this is legal advice. Run a proper trademark clearance before you commit to a name.

**Short version (recommendations)**
- **Name:** Mellowby (backup: Wispwell).
- **Price:** free download with a trial, then a one-time **US$9.99** "full unlock".
- **Store:** Google Play first, with a Play Billing unlock and a cached offline entitlement. Add a Gumroad direct APK later only if people ask for one.
- **Permissions:** the Play build skips AccessibilityService automation, REQUEST_INSTALL_PACKAGES, USE_EXACT_ALARM and QUERY_ALL_PACKAGES. Maya's walking overlay is opt-in, uses a `specialUse` foreground service and needs a Play declaration.

---

## 1. Permissions and actions policy (HIGH PRIORITY)

Ko wants Maya to be an **always-visible walking overlay** that can open apps, complete actions with user approval and download what a task needs.
On Google Play these features run into the restricted-permission rules. Each row below says whether a capability is **Allowed**, **Needs a declaration form** or a **Likely rejection**.

### 1.1 Google Play (in depth)

| Capability | Play verdict | What the policy says | Source |
|---|---|---|---|
| **Overlay (`SYSTEM_ALERT_WINDOW`)**: Maya walking over other apps | **Allowed, with conditions.** We found no Play declaration form for it [UNVERIFIED: check Play Console at submission]. The user grants it on the system settings page. | Play's permissions guidance says to "Direct users to the system settings page for approval of special permissions (for example, SYSTEM_ALERT_WINDOW)". The Device and Network Abuse policy bans apps that "interfere with … other apps on the device". Play Protect's Mobile Unwanted Software rules say apps "shouldn't interfere with other apps or the usability of the device" and must not mimic system prompts. So the overlay has to be easy to dismiss, must not cover system dialogs, and must not look like the OS. | [Permissions & APIs policy](https://support.google.com/googleplay/android-developer/answer/16558241?hl=en), [Device and Network Abuse](https://support.google.com/googleplay/android-developer/answer/16559646?hl=en), [MUwS](https://developers.google.com/android/play-protect/mobile-unwanted-software) |
| **AccessibilityService for automation** (Maya taps through other apps) | **Likely rejection** for what Ko wants. Any use of the API needs a declaration form. | The policy says the API "cannot be requested for … an app that autonomously initiates, plans, and executes actions or decisions". Deterministic, rule-based automation ("If Trigger X occurs, perform Action Y") is still allowed. Only apps whose primary purpose is disability support may set `isAccessibilityTool=true`, and "assistants" and "automation tools" are named as **not** qualifying. A non-tool app must file the Play Console Accessibility declaration (with a video), describe the use in its listing, and show a **separate** in-app prominent disclosure with affirmative consent. An LLM choosing which taps to make is planning, so it falls under the ban. We found nothing saying per-step user approval makes it compliant [UNVERIFIED]. | [AccessibilityService API help](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en), [Permissions & APIs policy](https://support.google.com/googleplay/android-developer/answer/16558241?hl=en) |
| **`REQUEST_INSTALL_PACKAGES`** (installing APKs) | **Likely rejection.** Installing other apps isn't a permitted use for a companion app. | The permission is for apps whose *core* purpose is sending/receiving packages: browsers/search, communication with attachments, file managers, enterprise, backup/restore, device migration and wearable companions. It "may not be used to perform self updates". It needs a Permissions Declaration Form. | [REQUEST_INSTALL_PACKAGES help](https://support.google.com/googleplay/android-developer/answer/12085295?hl=en), [Permissions & APIs policy](https://support.google.com/googleplay/android-developer/answer/16558241?hl=en) |
| **Downloading models and assets** (GGUF weights, voices, art) | **Allowed** as data. Native code is **not** allowed. | Device and Network Abuse: an app "may not download executable code (such as dex, JAR, .so files) from a source other than Google Play". GGUF weights are data, so `ModelDownloader` is fine. The llama.cpp `.so` must ship inside the AAB. | [Device and Network Abuse](https://support.google.com/googleplay/android-developer/answer/16559646?hl=en) |
| **Foreground service (Android 14+)** to keep Maya alive | **Needs a declaration form.** Every FGS type is declared on Play Console › App content with a description and a demo video. | From Android 14 each FGS needs a manifest type plus the matching permission. `specialUse` "covers any valid foreground service use cases that aren't covered by the other … types". It needs `FOREGROUND_SERVICE_SPECIAL_USE` and a `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` explanation, which Play reviews. The policy allows an FGS only if it "runs only for as long as necessary", can be stopped by the user, and is user-initiated or user-perceptible. An overlay that stays on permanently pushes against that rule, so expect review friction [risk judgment]. Use the `microphone` type only while push-to-talk is active. | [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types), [Play FGS requirements](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en), [Device and Network Abuse › FGS](https://support.google.com/googleplay/android-developer/answer/9888379?hl=en) |
| **Exact alarms** (reminders) | **Allowed:** `SCHEDULE_EXACT_ALARM`, granted by the user. **Likely rejection:** `USE_EXACT_ALARM`. | `USE_EXACT_ALARM` is restricted to apps whose core function is an alarm/timer app or a calendar with event notifications, and it needs a Play Console declaration. Otherwise "consider using SCHEDULE_EXACT_ALARM … access must be granted by the user." Alarms and timers already go through `AlarmClock` intents, which hand off to the clock app. | [Permissions & APIs policy › Exact Alarm](https://support.google.com/googleplay/android-developer/answer/16558241?hl=en) |
| **`QUERY_ALL_PACKAGES`** (for `open_app`) | **Likely rejection.** Use `<queries>` instead. | Permitted uses are "device search, antivirus apps, file managers, and browsers". You "may not use QUERY_ALL_PACKAGES if your app can operate with a more targeted scoped package visibility declaration". A `<queries>` entry for `ACTION_MAIN` + `CATEGORY_LAUNCHER` lets `open_app` see launchable apps without the broad permission. | [QUERY_ALL_PACKAGES help](https://support.google.com/googleplay/android-developer/answer/10158779?hl=en), [Package visibility](https://developer.android.com/training/basics/intents/package-visibility#declare-other-apps) |

Also required by Play's AI-Generated Content policy: an **in-app way to report or flag offensive output** without leaving the app ([Developer Program Policy](https://support.google.com/googleplay/android-developer/answer/18258653?hl=en)).

### 1.2 Samsung Galaxy Store

Samsung's App Distribution Guide has **no specific rules on overlays, AccessibilityService, FGS types or exact alarms** that we could find [UNVERIFIED: the Seller Portal review may still apply its own checks]. These general rules apply ([Samsung App Distribution Guide](https://developer.samsung.com/galaxy-store/distribution-guide.html)):
- 1.1.8: apps "must not initiate or support automatic updates". That rules out self-updating through `REQUEST_INSTALL_PACKAGES`.
- 1.1.9: apps "must not interfere with the behavior of other apps". Accessibility automation and the overlay both have to stay clear of this.
- 1.2.8: "Apps that offer app download inside the app are not allowed". This is about app downloads. We read it as allowing model-data downloads, but that reading is [UNVERIFIED].
- 3.1.6: apps must request only the minimum permissions they need.
- 2.1.1: no "sexually suggestive poses" or overt sexual content. PG-13 flirting is fine if the art stays clean.

Samsung doesn't apply Play's explicit ban on "autonomous" accessibility agents, but rule 1.1.9 leaves the outcome uncertain. **Verdict: possible, but unpredictable.**

### 1.3 Direct APK (itch.io, Gumroad, Lemon Squeezy)

No store reviews these permissions, but Android itself still adds friction:
- **AccessibilityService:** on Android 13+, users who sideload must go to Settings › Apps › the app › ⋮ › "Allow restricted settings" before they can enable it ([Android Help: restricted settings](https://support.google.com/android/answer/12623953?hl=en)).
- **REQUEST_INSTALL_PACKAGES:** works once the user grants "Install unknown apps". It allows self-updates and installing helper APKs.
- **USE_EXACT_ALARM / QUERY_ALL_PACKAGES:** the OS allows them with no store review.
- **Developer verification:** Google plans to require it "globally for all apps on certified Android devices in 2027". Sideloaded apps from unverified developers will then need an "advanced flow", which includes a 24-hour wait. Ko would need to register in the Android Developer Console even for direct sales ([Android developer verification](https://developer.android.com/developer-verification/guides), [Android Authority](https://www.androidauthority.com/android-sideloading-developer-verification-first-wave-rollout-3717921/)).

### 1.4 Recommended design (stays approvable on Play)

1. **Maya overlay:** opt-in, **off by default**. The user enables it from an in-app screen that explains why, then the system "display over other apps" setting.
   - Maya is small, draggable and easy to dismiss (long-press to tuck away), and she never covers system dialogs or the keyboard.
   - She runs in a `specialUse` FGS with a persistent notification and a **Stop** action. The service stops whenever the user hides Maya.
   - File the FGS declaration and video. As a fallback if Play rejects `specialUse`, Maya lives in the app and sends notifications, with no permanent overlay.
2. **Actions are intents, not accessibility:**
   - `set_alarm`/`start_timer` → `AlarmClock`
   - `add_calendar_event` → `CalendarContract` insert intent
   - `open_app` → launcher intent through `<queries>`
   - `set_reminder` → `SCHEDULE_EXACT_ALARM`, with an inexact fallback if the user declines
   - Every action shows a confirmation card before it runs (this is already in PLAN M1). **No AccessibilityService in the Play build.**
3. **Downloads are data only:** model weights and voice/art packs only, over HTTPS with SHA-256 checks (as `ModelDownloader` does now). Native code ships in the AAB. If a task needs another app, Maya opens that app's **Play Store page** (`market://details?id=…`) and the user installs it. No `REQUEST_INSTALL_PACKAGES`.
4. **In-app "Report this reply"** to meet the AI-Generated Content policy. It can open a pre-filled email so it works offline and sends nothing automatically.

**Only a direct-APK build could add:**
- Accessibility-driven, LLM-planned multi-step automation inside other apps. Users still have to allow restricted settings on Android 13+.
- Installing APKs and self-updating via `REQUEST_INSTALL_PACKAGES`.
- `USE_EXACT_ALARM` and `QUERY_ALL_PACKAGES`.

If Ko wants these, keep them in a separate `direct` product flavor so they never appear in the Play manifest. A "deceptive or undeclared" use can get the Play developer account terminated ([AccessibilityService help](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en)).

---

## 2. App name (pick one)

These come from Art & Branding's shortlist (`/workspace/companion/branding/name-and-icon-options.md`, 2026-10-25) and were re-checked today:
- a Google Play search (US, apps) for each name, scraped titles and package ids
- a web search for apps and trademarks

**This is a quick screen, not trademark clearance.** We didn't run a USPTO, CIPO or EUIPO database search [UNVERIFIED].
The character can still be called **Maya** inside any of these app names.

| Option | Play search (2026-10-29) | Web / trademark screen | Pros | Cons |
|---|---|---|---|---|
| **A. Mellowby** ⭐ | No title or package containing "mellowby". The results are crowded with "Mellow" wellness and productivity apps (e.g. "Mellow Vale: Personal Calm", "Mellow Mood Tracker"). | Only hit: a Japanese name-tag shop at mellowby.base.ec, which brands itself "MELLOW". A separate US "MELLOW" application (SN 99440448) covers climbing magazines ([Justia](https://trademarks.justia.com/994/40/mellow-99440448.html)). | Distinctive, warm, fits a cozy PG-13 friend, easy to say | It sits next to many "Mellow…" apps, so search findability is weaker |
| **B. Wispwell** | No title or package containing "wispwell". There are several "Wisp" apps (e.g. "Wisp: Fall Asleep, Quiet Mind") and a `com.wisppal.app` package. | WISPwell was an old iOS social app. Its US mark SN 85553961 is **cancelled (2022)** and the UK filing expired ([Furm](https://furm.com/trademarks/wispwell-85553961), [Trademark Elite](https://www.trademarkelite.com/uk/trademark/trademark-detail/UK00910671485/WISPWELL)). | Matches icon option 2 (glowing orb), gentle and magical | A dead mark can be revived. There's prior history and several "Wisp" apps to be confused with |
| **C. Chirpling** | No title or package containing "chirpling". Results are bird-sound apps. | No app or trademark found. Close to "Chirpl", an existing Android social app (`com.wids.thunk`, [AppBrain](https://www.appbrain.com/app/chirpl/com.wids.thunk)). | Cheerful, talkative, memorable | Skews childlike and bird-themed, which may undersell a flirty-friend persona. Possible confusion with Chirpl |

Dropped: **Pebblepal** (the name is used by a crystal-bracelet shop per the branding notes [not re-verified today]; Play results are crowded with "Pebble"/"…Pal" apps) and **Kindlewisp** ("Kindle" is an Amazon mark).
**Recommendation: A, Mellowby.** It's the cleanest of the three. Do a proper USPTO and CIPO search before you lock the `applicationId`.

---

## 3. Price model (pick one)

Comparable apps (prices as listed today; the cloud apps are from their **US iOS App Store** pages, and Android prices may differ [UNVERIFIED]):

| App | Model | Prices | Source |
|---|---|---|---|
| Layla (on-device LLM companion, Android) | Free version + **one-time purchase**, "no subscription" | Play price not shown to our fetcher. A third-party summary says US$19.99 **[UNVERIFIED]** | [layla-network.ai](https://www.layla-network.ai/), [Play listing](https://play.google.com/store/apps/details?id=com.layla) |
| Replika (cloud) | Free + subscriptions | Monthly $7.99 / $14.99; Annual $49.99 / $69.99; Platinum $89.99 | [App Store](https://apps.apple.com/us/app/replika-virtual-ai-friend/id1158555867) |
| Nomi (cloud) | Free + subscriptions | Standard $15.99/mo, $39.99/quarter, $99.99/yr; Launch $9.99/mo, $59.99/yr | [App Store](https://apps.apple.com/us/app/nomi-ai-companion-with-a-soul/id6450270929) |
| Character.AI (cloud) | Free + subscriptions | c.ai+ $9.99/mo or $94.99/yr; Lite $4.99 / $2.49 | [App Store](https://apps.apple.com/us/app/character-ai-chat-talk-text/id1671705818) |

Our cost per user is roughly zero, because the model runs on the phone and there are no servers. Subscriptions exist mostly to pay for cloud inference.

| Option | Price | Pros | Cons |
|---|---|---|---|
| **A. Free + trial, then one-time unlock** ⭐ | **US$9.99** unlock. Suggested trial: 3 days or ~50 messages with everything on [design choice, not a fact] | Users can check that the ~1.1 GB model runs on their phone before paying. It undercuts one month of Nomi ($15.99) or Replika ($14.99) and matches the Layla positioning (one payment, offline). Works the same on Play or Gumroad. | Needs a Play Billing integration and trial gating. One-time revenue only |
| **B. Paid upfront** | US$6.99 to 9.99 | Simplest: no billing code, Play handles it | No trial for a 1.1 GB, device-dependent app. Play buyers can cancel within 2 hours ([Play payouts](https://support.google.com/googleplay/android-developer/answer/137997?hl=en)), so expect refunds from weak phones |
| **C. Subscription** | US$2.99/mo or US$19.99/yr | Recurring revenue. Play takes 15% on auto-renewing subscriptions ([Play fees](https://support.google.com/googleplay/android-developer/answer/112622?hl=en)) | Hard to justify with no server costs. Offline-first buyers expect to pay once (Layla markets "no subscription") |

**Recommendation: A at US$9.99.** If early reviews are strong, test US$14.99 later.

Net on a US$9.99 sale, before tax and payout fees (calculated from each platform's published fee):

| Channel | Fee | Net |
|---|---|---|
| Google Play (15% tier) | 15% | **$8.49** |
| Gumroad (direct link) | 10% + $0.50 | **$8.49** |
| itch.io (default 10% share) + Stripe/PayPal | 10% + 2.9% + $0.30 | **$8.40** |
| Lemon Squeezy | 5% + $0.50 (+1.5% outside the US) | **$8.99** (US) / **$8.84** (non-US) |

---

## 4. Store (pick one)

### Fees, payouts and content rules

| | Google Play | itch.io | Gumroad | Lemon Squeezy |
|---|---|---|---|---|
| Account cost | **US$25 one-time** ([Get started](https://support.google.com/googleplay/android-developer/answer/6112435?hl=en)) | Free [UNVERIFIED that no fee exists] | No monthly fee ([pricing](https://gumroad.com/pricing)) | $0/month ([pricing](https://www.lemonsqueezy.com/pricing)) |
| Fee | 15% on the first $1M/yr for enrolled devs, outside the AU/EEA/JP/UK/US rollout. In US/UK/EEA buyers' markets the new table shows 10% + 5% billing fee on the first $1M ([Service fees](https://support.google.com/googleplay/android-developer/answer/112622?hl=en)) | Seller picks 0 to 100%, default **10%**, plus processor ~2.9% + $0.30 ([payments](https://itch.io/docs/creators/payments)) | **10% + $0.50** direct; 30% via Discover ([pricing](https://gumroad.com/pricing)) | **5% + 50¢**; +1.5% international, +1.5% PayPal ([fees](https://docs.lemonsqueezy.com/help/getting-started/fees)) |
| Payouts | Monthly, around the 15th, for the previous month. Minimum $1 local-currency payout ([payouts](https://support.google.com/googleplay/android-developer/answer/137997?hl=en)) | Payout mode: $5 minimum, 7-day hold, 7 to 14 day review, PayPal/Payoneer, USD only. A tax interview is needed; without a TIN, 30% US withholding ([payments](https://itch.io/docs/creators/payments)) | $100 minimum, 7-day hold. Canadian bank payouts in CAD on Wednesdays ([getting paid](https://gumroad.com/help/article/13-getting-paid)) | Stripe payouts cost 1% for non-US banks ([fees](https://docs.lemonsqueezy.com/help/getting-started/fees)) |
| Merchant of record / tax | Google | itch.io in payout mode | Gumroad, since 2025-01-01 | Lemon Squeezy (automated sales tax) |
| Rules for a PG-13 flirty AI companion | No "generative AI apps primarily intended to be sexually gratifying" ([AI-Generated Content](https://support.google.com/googleplay/android-developer/answer/14094294?hl=en)). In-app reporting of AI output is required ([policy](https://support.google.com/googleplay/android-developer/answer/18258653?hl=en)). Our CONTENT_POLICY (no sexual content, decline in character) fits. The expected IARC rating is Teen, but that's **[UNVERIFIED]** until the questionnaire is done | Adult content must be labelled. Generative AI use must be disclosed in the AI Disclosure section ([quality guidelines](https://itch.io/docs/creators/quality-guidelines)) | "Obscene or adult content" is not permitted ([pricing FAQ](https://gumroad.com/pricing)). PG-13 is OK | Not checked [UNVERIFIED] |
| Launch hurdle | A new personal account needs a **closed test with 12 testers opted in for 14 straight days** before production ([testing reqs](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)) | Users must allow "install unknown apps". From 2027, developer verification ([§1.3](#13-direct-apk-itchio-gumroad-lemon-squeezy)) | Same as itch.io | Same as itch.io |

### Licence-check approach per store

- **Play (recommended):** Play Billing one-time product `full_unlock`.
  - The app queries purchases through the Play Billing Library and caches the entitlement locally, so it keeps working offline.
  - Google recommends backend verification of the `purchaseToken` ([Billing security](https://developer.android.com/google/play/billing/security)). We have no backend, so client-side checks are an **accepted piracy risk** for v1.
  - Play Integrity's `appLicensingVerdict` (LICENSED/UNLICENSED) would also need a server to decode tokens ([verdicts](https://developer.android.com/google/play/integrity/verdicts)), so it's not used in v1.
- **Gumroad:** an online check through `POST api.gumroad.com/v2/licenses/verify` with `product_id` + `license_key`. No secret key is needed, which keeps secrets out of the APK. Check the `refunded`/`chargebacked` fields ([license keys](https://gumroad.com/help/article/76-license-keys)). Activate once, cache, then run offline. **The licence key leaves the phone**, so the privacy policy must say so.
- **Lemon Squeezy:** a License API to activate/validate/deactivate, with activation limits ([License API](https://docs.lemonsqueezy.com/api/license-api), [keys](https://docs.lemonsqueezy.com/help/licensing/generating-license-keys)). Whether it can be called without a secret is [UNVERIFIED].
- **itch.io:** download-key checks need an API key ([server-side API](https://itch.io/docs/api/serverside)), which would mean a server we'd have to run because the key can't ship in the APK. Realistically that means no in-app check (honour system).

All of these sit behind the `LicenseChecker` interface in `:licensing` with an offline grace period (PLAN M4).

### Options

| Option | Pros | Cons |
|---|---|---|
| **A. Google Play only** ⭐ | Most users trust it and know how to install. Google handles tax and refunds. 15% fee. Play Billing gives us the trial-then-unlock model. The Play art is already drafted. | $25 fee and the 12-tester/14-day closed test. Strictest on permissions (§1). An AI-content reporting feature is required |
| **B. Play now, plus a Gumroad direct APK later** | Reaches de-Googled phones. A `direct` flavor can carry the extra permissions from §1.4. Gumroad's keyless verify API fits a no-secrets app | Two builds and two licence paths to test. Sideload friction, plus developer verification from 2027 |
| **C. Direct APK only (itch.io or Gumroad)** | No Play review or tester requirement. Every permission is technically possible | Small audience. Users must allow unknown sources. No trusted updates. itch.io has no keyless licence check. Still needs developer verification from 2027 |

**Recommendation: A.** Keep the code ready for B through product flavors.

### Play art already on `main` (Art & Branding)

- `design/play_feature_graphic_1024x500.png` (1024×500 feature graphic)
- `design/ic_launcher_play_512.png` (512×512 hi-res icon)
- `design/store/01-chat.png` … `05-dark.png` (five 1080×1920 phone screenshots; see `design/store/README.md`)

The screenshots are **mock compositions with placeholder copy and no app name**. Re-render them after Ko picks the name and final captions. The listing copy must also mention the overlay/FGS use, and any Accessibility use if we ever add it (§1.1).

---

## 5. Decisions for Ko

| # | Decision | Recommendation |
|---|---|---|
| 1 | **Accessibility automation:** keep Maya to intents and confirmation cards on Play, or build LLM-driven tapping inside other apps? | **Intents only on Play.** Play bans autonomous agents on the Accessibility API (§1.1). If you want it, put it in a direct-APK-only flavor |
| 2 | **Walking overlay on Play:** ship Maya as an opt-in overlay with a `specialUse` FGS and a declaration, or keep her in the app with notifications only? | **Opt-in overlay, off by default,** with the declaration and video filed. Fall back to in-app only if Play rejects it |
| 3 | **"Download what a task needs":** model and asset data only, or also installing apps? | **Data only.** For apps, Maya opens the Play Store page and you install. No `REQUEST_INSTALL_PACKAGES` on Play |
| 4 | **Alarm permission:** `SCHEDULE_EXACT_ALARM` (user-granted) vs `USE_EXACT_ALARM` | **`SCHEDULE_EXACT_ALARM`** with an inexact fallback |
| 5 | **A second `direct` build** with the extra powers (accessibility, installs, exact alarms) | **Not for v1.** Decide after the Play launch |
| 6 | **App name** | **Mellowby** (backup Wispwell). Then a formal USPTO/CIPO search and the final `applicationId` |
| 7 | **Price model** | **Free + trial → US$9.99 one-time unlock** |
| 8 | **Trial size** | 3 days or ~50 messages, full features |
| 9 | **Store** | **Google Play** first; Gumroad later if people ask |
| 10 | **Play account type:** personal (12-tester closed test) or organization | Personal is fine. Line up 12 testers now so the 14 days can start early |
| 11 | **Rating target** | Teen / PG-13, as CONTENT_POLICY says. Confirm with the IARC questionnaire |
| 12 | **Accept the client-side piracy risk** (no backend licence server) | **Accept it for v1.** Revisit if piracy shows up |
