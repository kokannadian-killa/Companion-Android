# STORE.md: store, price and name decision brief

Status: **draft for Ko to decide.** Nothing has been signed up for, paid or published. Every open decision for Ko, across all docs, is collected on one page: [KO-DECISIONS.md](KO-DECISIONS.md).
Research date: 2026-10-29. Every fee, price and policy line has a source link. **[UNVERIFIED]** marks anything we couldn't confirm from a primary source.
None of this is legal advice. Run a proper trademark clearance before you commit to a name.

**Short version (recommendations)**
- **Name:** **Rascalette** (backups Glintkin, Fizzimp). It's the cleanest of 21 coined names screened in §2.2. Mellowby and Wispwell are dropped (§2.1). This is not legal clearance.
- **Price:** free download with a trial, then a one-time **US$9.99** "full unlock". Price points, Play fees, trial and test options for Ko are in [PRICING.md](PRICING.md).
- **Store:** Google Play first, with a Play Billing unlock and a cached offline entitlement. Add a Gumroad direct APK later only if people ask for one.
- **Compliance (§6):** US companion-chatbot laws (CA, NY now; WA, OR and others in 2027) require an AI notice at the start of chatting and every 3 hours, an on-device crisis-referral flow (988 / 9-8-8), and a published safety protocol. Recommend **target audience 18+ with Restrict Minor Access** and a neutral age screen. Several items are OPEN for a lawyer (§6.6).
- **Permissions:** the Play build skips AccessibilityService automation, REQUEST_INSTALL_PACKAGES, USE_EXACT_ALARM and QUERY_ALL_PACKAGES. Maya's walking overlay is opt-in, uses a `specialUse` foreground service and needs a Play declaration.

---

## 1. Permissions and actions policy (HIGH PRIORITY)

Ko wants Maya to be an **always-visible walking overlay** that can open apps, complete actions with user approval and download what a task needs.
On Google Play these features run into the restricted-permission rules. Each row below says whether a capability is **Allowed**, **Needs a declaration form** or a **Likely rejection**.

### 1.1 Google Play (in depth)

| Capability | Play verdict | What the policy says | Source |
|---|---|---|---|
| **Overlay (`SYSTEM_ALERT_WINDOW`)**: Maya walking over other apps | **Allowed, with conditions.** We found no Play declaration form for it [UNVERIFIED: check Play Console at submission]. The user grants it on the system settings page. | Play's permissions guidance says to "Direct users to the system settings page for approval of special permissions (for example, SYSTEM_ALERT_WINDOW)". The Device and Network Abuse policy bans apps that "interfere with … other apps on the device". Play Protect's Mobile Unwanted Software rules say apps "shouldn't interfere with other apps or the usability of the device" and must not mimic system prompts. So the overlay has to be easy to dismiss, must not cover system dialogs, and must not look like the OS. | [Permissions & APIs policy](https://support.google.com/googleplay/android-developer/answer/16558241?hl=en), [Device and Network Abuse](https://support.google.com/googleplay/android-developer/answer/16559646?hl=en), [MUwS](https://developers.google.com/android/play-protect/mobile-unwanted-software) |
| **AccessibilityService for automation** (Maya taps through other apps) | **Likely rejection** for what Ko wants. Any use of the API needs a declaration form. | The policy says the API "cannot be requested for … an app that autonomously initiates, plans, and executes actions or decisions". Deterministic, rule-based automation is still allowed. Only apps whose primary purpose is disability support may set `isAccessibilityTool=true`, and "assistants" and "automation tools" are named as **not** qualifying. A non-tool app must file the Play Console Accessibility declaration (with a video), describe the use in its listing, and show a **separate** in-app prominent disclosure with affirmative consent. An LLM choosing which taps to make is planning, so it falls under the ban. We found nothing saying per-step user approval makes it compliant [UNVERIFIED]. | [AccessibilityService API help](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en), [Permissions & APIs policy](https://support.google.com/googleplay/android-developer/answer/16558241?hl=en) |
| **`REQUEST_INSTALL_PACKAGES`** (installing APKs) | **Likely rejection.** Installing other apps isn't a permitted use for a companion app. | The permission is for apps whose *core* purpose is sending/receiving packages: browsers/search, communication with attachments, file managers, enterprise, backup/restore, device migration and wearable companions. No self-updates or bundled APKs, and installs must be user-initiated. It needs a Permissions Declaration Form. | [REQUEST_INSTALL_PACKAGES help](https://support.google.com/googleplay/android-developer/answer/12085295?hl=en), [Permissions & APIs policy](https://support.google.com/googleplay/android-developer/answer/16558241?hl=en) |
| **Downloading models and assets** (GGUF weights, voices, art) | **Allowed** as data. Native code is **not** allowed. | Device and Network Abuse: an app "may not download executable code (such as dex, JAR, .so files) from a source other than Google Play". GGUF weights are data, so `ModelDownloader` is fine. The llama.cpp `.so` must ship inside the AAB. | [Device and Network Abuse](https://support.google.com/googleplay/android-developer/answer/16559646?hl=en) |
| **Foreground service (Android 14+)** to keep Maya alive | **Needs a declaration form.** Every FGS type is declared on Play Console › App content with a description and a demo video. | From Android 14 each FGS needs a manifest type plus the matching permission. `specialUse` "covers any valid foreground service use cases that aren't covered by the other … types". It needs `FOREGROUND_SERVICE_SPECIAL_USE` and a `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` explanation, which Play reviews. The policy allows an FGS only if it "runs only for as long as necessary", can be stopped by the user, and is user-initiated or user-perceptible. An overlay that stays on permanently pushes against that rule, so expect review friction [risk judgment]. **`specialUse` only, no `microphone` FGS type** (Lead's decision, from Lead, not Ko). Checked at `d7fe5ad` (PR #55 merged): the only service is `OverlayService` with `foregroundServiceType="specialUse"`, and the merged `playRelease`/`directRelease` manifests have `FOREGROUND_SERVICE_SPECIAL_USE` and no `FOREGROUND_SERVICE_MICROPHONE`. The overlay never records. **Push-to-talk records only inside `PushToTalkActivity`** (not exported; `onStop()` cancels, so the mic is open only while the screen is visible and the button is held). The in-app chat's own mic button is a separate, also foreground, path. **Re-checked at `32a8ca3`:** the old `PushToTalkService`, `MicForeground`, `MicPermissionActivity` and overlay voice session code was **deleted in #64** (`54aab2d`; commit message: "Deletions approved by Ko (2026-10-29)"); `OverlayVoiceManifestTest` asserts none of it is declared. The merged `playRelease` manifest still has only `OverlayService` (`specialUse`) and no `FOREGROUND_SERVICE_MICROPHONE`. The overlay long-press now opens `PushToTalkActivity` (#62, `9fe75d6`) ([PLAY_SUBMISSION.md §1](PLAY_SUBMISSION.md)). | [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types), [Play FGS requirements](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en), [Device and Network Abuse › FGS](https://support.google.com/googleplay/android-developer/answer/9888379?hl=en) |
| **Exact alarms** (reminders) | **Allowed:** `SCHEDULE_EXACT_ALARM`, granted by the user. **Likely rejection:** `USE_EXACT_ALARM`. | `USE_EXACT_ALARM` is restricted to apps whose core function is an alarm/timer app or a calendar with event notifications, and it needs a Play Console declaration. Otherwise "consider using SCHEDULE_EXACT_ALARM … access must be granted by the user." Alarms and timers already go through `AlarmClock` intents, which hand off to the clock app. | [Permissions & APIs policy › Exact Alarm](https://support.google.com/googleplay/android-developer/answer/16558241?hl=en) |
| **`QUERY_ALL_PACKAGES`** (for `open_app`) | **Likely rejection.** Use `<queries>` instead. | Permitted uses are "device search, antivirus apps, file managers, and browsers". You "may not use QUERY_ALL_PACKAGES if your app can operate with a more targeted scoped package visibility declaration". A `<queries>` entry for `ACTION_MAIN` + `CATEGORY_LAUNCHER` lets `open_app` see launchable apps without the broad permission. | [QUERY_ALL_PACKAGES help](https://support.google.com/googleplay/android-developer/answer/10158779?hl=en), [Package visibility](https://developer.android.com/training/basics/intents/package-visibility#declare-other-apps) |

Also required by Play's AI-Generated Content policy: an **in-app way to report or flag offensive output** without leaving the app ([Developer Program Policy](https://support.google.com/googleplay/android-developer/answer/18258653?hl=en)). The implementation spec is in [REPORTING.md](REPORTING.md).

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
- **Developer verification:** Google plans to require it "globally for all apps on certified Android devices in 2027". Sideloaded apps from unverified developers will then need an "advanced flow", which includes a 24-hour wait. Ko would need to register in the Android Developer Console even for direct sales ([Android developer verification](https://developer.android.com/developer-verification/guides)).

### 1.4 Recommended design (stays approvable on Play)

1. **Maya overlay:** opt-in, **off by default**. The user turns on "Show {companion} on your home screen" (onboarding page or `PermissionsActivity`; the card explains it), then grants Android's "display over other apps" setting.
   - Maya is small and draggable. Tap Maya to chat; double-tap for a menu (Open chat, Hide, Stop); drop Maya on the × to stop. Maya is hidden while the screen is off or locked and while the app's chat is open. The overlay's windows are `TYPE_APPLICATION_OVERLAY` and not focusable, so they shouldn't take the keyboard; that the overlay never covers system dialogs is **[UNVERIFIED on a device]**.
   - The overlay runs in a `specialUse` FGS. When notifications are allowed, a low-priority notification offers **Hide**/**Show** and **Stop**. **Hide keeps the service running; only Stop ends it** (Lead's decision, from Lead, not Ko). **If notifications are refused, Android shows no notification** (`OverlayService.kt:307`; [KNOWN-ISSUES K11](qa/KNOWN-ISSUES.md#k11), still Ko's decision): the user can still double-tap the companion for Hide / Stop (`OverlayService.kt:805`, `:833-834`) or drag it onto the ×. If Actions later fixes K11, reword this again.
   - File the FGS declaration and video ([PLAY_SUBMISSION.md §1](PLAY_SUBMISSION.md)). As a fallback if Play rejects `specialUse`, Maya lives in the app and sends notifications, with no permanent overlay.
   - **On `main` since PR #56 (`6222ec6`; re-checked at `13d319c`):** built this way (`app/.../app/overlay/`; subtype `floating_companion_overlay`; never started at boot; `START_NOT_STICKY`). Hide matches the decision: `ACTION_HIDE` keeps the service and notification; Stop, the menu's Stop and the × call `stopSelf`. Gaps ([PLAY_SUBMISSION.md §1.2, §1.4, §1.5](PLAY_SUBMISSION.md)):
     - **Fixed on `feature/overlay-followups`:** the hidden notification says "{companion} is hidden but still running. Tap Show to bring {companion} back or Stop to end." with **Show** and **Stop**;
     - **Fixed:** Stop (notification, menu, ×) turns the switch off and saves it, so the overlay stays off until the user turns it back on;
     - **Fixed:** Settings › Permissions opens `PermissionsActivity`, which has the switch;
     - **Fixed:** a long-press always opens the app's push-to-talk activity (`OverlayHooks.ACTION_PUSH_TO_TALK`, Companion Voice's screen; "Voice chat isn't ready yet" until it ships), and the card says "{companion} never listens from the home screen. Long-press {companion} to open voice chat in the app."
2. **Actions are intents, not accessibility:**
   - `set_alarm`/`start_timer` → `AlarmClock`
   - `add_calendar_event` → `CalendarContract` insert intent
   - `open_app` → launcher intent through `<queries>`
   - `set_reminder` → `SCHEDULE_EXACT_ALARM`, with an inexact fallback if the user declines
   - Every action shows a confirmation card before it runs (this is already in PLAN M1). **No AccessibilityService in the Play build.**
   - **On `main` (`dd752be`):** built this way. Typed chat requests reach the tools through `IntentParser`, and each state-changing tool waits for **Allow** on a card (the read-only `list_reminders` and `list_notes` don't). Since PR #43, notifications and `SCHEDULE_EXACT_ALARM` are asked on skippable onboarding pages, from the chat card and from `PermissionsActivity`. The merged release manifest declares `SCHEDULE_EXACT_ALARM` and not `USE_EXACT_ALARM` ([PRIVACY.md](PRIVACY.md) A.1, A.6).
3. **Downloads are data only:** model weights and voice/art packs only, over HTTPS with SHA-256 checks (as `ModelDownloader` does now). Native code ships in the AAB. If a task needs another app, Maya opens that app's **Play Store page** (`market://details?id=…`) and the user installs it. No `REQUEST_INSTALL_PACKAGES`.
4. **In-app "Report this reply"** to meet the AI-Generated Content policy. It can open a pre-filled email so it works offline and sends nothing automatically.

**Only a direct-APK build could add:**
- Accessibility-driven, LLM-planned multi-step automation inside other apps. Users still have to allow restricted settings on Android 13+.
- Installing APKs and self-updating via `REQUEST_INSTALL_PACKAGES`.
- `USE_EXACT_ALARM` and `QUERY_ALL_PACKAGES`.

If Ko wants these, keep them in a separate `direct` product flavor so they never appear in the Play manifest. Since PR #56 the `play` (default) and `direct` flavors exist, but today they differ only in name: same manifest, same dependencies, overlay on in both (`OVERLAY_ENABLED`), and no billing, network or install-source difference by default ([PRIVACY.md](PRIVACY.md) A.8; Play Billing, when built with `-PplayBilling=true`, is in `playRelease` only, and `directRelease` is disabled since #62). A "deceptive or undeclared" use can get the Play developer account terminated ([AccessibilityService help](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en)).

---

## 2. App name (pick one)

These come from Art & Branding's shortlist (`/workspace/companion/branding/name-and-icon-options.md`, 2026-10-25) and were re-checked today:
- a Google Play search (US, apps) for each name, scraped titles and package ids
- a web search for apps and trademarks

**This is a quick screen, not trademark clearance.** For the preliminary USPTO/CIPO knockout searches (2026-10-29), see §2.1. EUIPO wasn't searched.
The character can still be called **Maya** inside any of these app names.

| Option | Play search (2026-10-29) | Web / trademark screen | Pros | Cons |
|---|---|---|---|---|
| **A. Mellowby** ⭐ | No title or package containing "mellowby". The results are crowded with "Mellow" wellness and productivity apps (e.g. "Mellow Vale: Personal Calm", "Mellow Mood Tracker"). | Only hit: a Japanese name-tag shop at mellowby.base.ec, which brands itself "MELLOW". There's also an unrelated US "MELLOW" application, SN 99440448 [not reviewed in detail]. | Distinctive, warm, fits a cozy PG-13 friend, easy to say | It sits next to many "Mellow…" apps, so search findability is weaker |
| **B. Wispwell** | No title or package containing "wispwell". There are several "Wisp" apps (e.g. "Wisp: Fall Asleep, Quiet Mind") and a `com.wisppal.app` package. | WISPwell was an old iOS social app. Its US mark SN 85553961 is **cancelled (2022)** and the UK filing expired ([Furm](https://furm.com/trademarks/wispwell-85553961)). | Matches icon option 2 (glowing orb), gentle and magical | A dead mark can be revived. There's prior history and several "Wisp" apps to be confused with |
| **C. Chirpling** | No title or package containing "chirpling". Results are bird-sound apps. | No app or trademark found. Close to "Chirpl", an existing Android social app (`com.wids.thunk`). | Cheerful, talkative, memorable | Skews childlike and bird-themed, which may undersell a flirty-friend persona. Possible confusion with Chirpl |

Dropped: **Pebblepal** (the name is used by a crystal-bracelet shop per the branding notes [not re-verified today]; Play results are crowded with "Pebble"/"…Pal" apps) and **Kindlewisp** ("Kindle" is an Amazon mark).
**Recommendation (revised 2026-10-29 after §2.1): neither Mellowby nor Wispwell is clean.**
- **Mellowby:** there's no MELLOWBY mark, but there are live **MELLOW** marks in Classes 9/42 in the US and Canada. Google Play also has **"Mellow: Your Story, Your Crush"**, a companion-style chat app, which is a direct same-market confusion risk.
- **Wispwell:** the exact US mark is **dead**, and there's nothing in Canada. But a live **WISP** application for dating apps (Classes 9/42/45) is close to our market.

On this evidence, Wispwell is the slightly safer word mark, but Mellowby has the better fit and findability problem behind it. Ko should either pick Wispwell and get a professional clearance, or ask Art & Branding for 2-3 more coined names to screen the same way. Don't lock the `applicationId` until a lawyer or agent clears the name.

### 2.1 Preliminary knockout trademark check: **NOT LEGAL CLEARANCE**

Run 2026-10-29, about 19:55 UTC-6 (America/Edmonton), from the command line against each office's public search backend.

What this check doesn't cover:
- Exact and near-exact word marks only.
- No phonetic/translation analysis, no design marks, no common-law (unregistered) use, no state/provincial registers, no EUIPO/UK/WIPO.
- No full goods-and-services review.

Results can be incomplete. A trademark lawyer or agent must clear the final name.

**USPTO** (Trademark Search system; queries POSTed as Elasticsearch `query_string` to the endpoint used by https://tmsearch.uspto.gov/search/search-information). The backend was reachable and returned results, including the known dead WISPWELL record, which confirms the query works.

| Query (exact) | Hits | Relevant results |
|---|---|---|
| `wordmark:mellowby` | 0 | — |
| `wordmark:*mellowby*` | 0 | — |
| `wordmark:mellowbee OR wordmark:mellowbie OR wordmark:"mellow by" OR wordmark:mellobi OR wordmark:melloby` | 558 | All plain MELLOW / MELLOW-x marks (the phrase matched "mellow"); **no** MELLOWBY/MELLOBY-type mark |
| `wordmark:mellow AND internationalClass:("IC 009" OR "IC 042")` | 27 | **LIVE:** SN 97599907 **MELLOW**, Reg. 7206197, Remote Future AG, IC 9/42 (biometric/seizure-alert software). SN 50064562 **MELLOW LABS**, Mellow Labs Inc. (Ontario), IC 9/42/10, new application filed 2026-08-21 (meditation/physiological-data software). SN 79181782 / 87673798 MELLOW, Mellow Boards GmbH, IC 9 (skateboard batteries). **DEAD:** SN 86279062 MELLOW, Mellow LLC, IC 9/42 (abandoned) |
| `wordmark:mellow* AND internationalClass:("IC 009" OR "IC 042")` | 37 | Adds LIVE MELLOW LIGHT, MELLOW VIBE, MELLOW WALK, MELLOW SEA, MELLOW FIELDS, MELLOW MAP (IC 9/42 pending), MELLOW ZEALOT, MONTE MELLOW. None is MELLOWBY |
| `wordmark:wispwell` / `wordmark:*wispwell*` | 1 | SN 85553961 **WISPWELL**, Reg. 4820386, Fifth Province Ventures Ltd (IE), IC 9/35/38/45, **DEAD: "CANCELLED - SECTION 8"**, 2022-04-08 |
| `wordmark:"wisp well" OR wordmark:wispwel OR wordmark:wispwel* OR wordmark:wyspwell` | 1 | Same dead WISPWELL record |
| `wordmark:wisp AND internationalClass:("IC 009" OR "IC 042")` | 30 | **LIVE:** SN 99333446 **WISP**, Finding The One Ltd (UK), IC 9/42/45, **dating and social-introduction apps**, Notice of Allowance issued. SN 79424254 WISP, Get Wisp Ltd, Reg. 8172892, IC 9/42 (substance-detection devices/SaaS). SN 87451947 WISP, Gensler, IC 42. SN 50085988 WISP, Anduril, IC 9 (new application) |
| `wordmark:wisp* AND internationalClass:("IC 009" OR "IC 042")` | 88 | Adds LIVE WISP NAVIGATOR, WISP BUILDER, WILD WISP, WISP GO (all IC 42, unrelated fields) |

**CIPO** (Canadian Trademarks Database, https://ised-isde.canada.ca/cipo/trademark-search/srch; queries POSTed as JSON to the same `/srch` endpoint the page uses: `searchfield1: "tm"` (Trademark), all statuses). The backend was reachable and returned results for the control queries.

| Query (Trademark field) | Hits | Relevant results (Nice 9/42/45) |
|---|---|---|
| `mellowby` | 0 | — |
| `mellowb*` | 0 | — |
| `mellow*` | 118 | **REGISTERED:** 1968192 MELLOW (Nice 9); 2400747 Mellowood Medical (9/35/42); 1303636 / 2178128 MELLOW WALK (9/10/25). **FORMALIZED (pending):** 2495409 **MELLOW LABS** (9/10/42); 2505522 MELLOW SEA (9/25/28/35). EXPUNGED/ABANDONED: MELLOW & COMFORTING (2/42), 0765563 MELLOW |
| `wispwell` | 0 | — |
| `wispw*` | 0 | — |
| `wisp*` | 54 | **REGISTERED:** 1731161 WiSP (9/10/36/45); 1842083 ORI AND THE WILL OF THE WISPS (9/28). **FORMALIZED:** 2482986 WILD WISP (42). Others in 9/42 are abandoned or expunged (WISPER, WISP MANAGER, WISP-IN-A-BOX, WISPS, WISPR, WILLOW WISP) |

Owners and goods for the CIPO records weren't pulled; only mark, status and Nice classes were checked. The owner of CIPO 1968192 MELLOW is **not checked**.

**Google Play** (`https://play.google.com/store/search?q=<name>&c=apps&hl=en_US&gl=US`, fetched with curl, titles and package ids scraped):
- `mellowby`: **no** title or package contains "mellowby". Results include:
  - **"Mellow: Your Story, Your Crush"** (`com.pixelfly.mellow`, Pixel Fly Technology, 5K+ downloads; listing text: "Meet someone who remembers you. Talk, listen, and let your story unfold.").
  - **"mellow AI"** (`com.stoicent.zec_ai.app`, 1K+, AI story/roleplay).
  - "Mellow: Self-Care & Calm", "Mellow Mood Tracker", "Mellow.io" and other Mellow/Melo apps.
- `wispwell`: **no** title or package contains "wispwell". Results include "Wisp: Social That's Fun Again", "Wisp: Fall Asleep, Quiet Mind", "Wisp: AI News & Custom Feed", "Wisppal - Story Publishing App" (`com.wisppal.app`) and "wishwell".

**Reading (non-legal):**
- **Mellowby:** no identical mark. The live MELLOW marks in Class 9/42 (US Reg. 7206197; CA 1968192; MELLOW LABS pending in both) plus a "Mellow" companion app on Play mean an examiner or rival could argue likelihood of confusion. **Risk: medium–high.**
- **Wispwell:** the identical US mark is dead, and nothing exists in Canada. The closest live risk is WISP for dating/social apps (US SN 99333446, IC 9/42/45). **Risk: medium.**

### 2.2 New coined names: knockout screen (**NOT LEGAL CLEARANCE**)

Brief: *cute, bright, a little mischievous, small horns*. Excluded:
- the MELLOW and WISP stems
- anything that sounds or looks like Lilith/Lillith/Lily
- previously rejected names: Pebblepal, Kindlewisp, Chirpling, Mellowby, Wispwell

Run 2026-10-29, about 20:05 UTC-6 (America/Edmonton), from the command line, with the same method and limits as §2.1.
- **USPTO:** `wordmark:<name>`, `wordmark:*<name>*`, and `wordmark:<stem>* AND internationalClass:("IC 009" OR "IC 042")`. Only live marks are listed.
- **CIPO:** Trademark field, all statuses: `<name>` and `<stem>*`, keeping Nice 9/42.
- **Google Play:** US search, titles and package ids.
- **Domains:** RDAP from the registries:
  - `.com`: `https://rdap.verisign.com/com/v1/domain/<name>.com`
  - `.app`: `https://pubapi.registry.google/rdap/domain/<name>.app` (Google Registry)
  - A **404 means the registry has no record right now**. That suggests the domain is unregistered, but not that it's buyable at standard price (premium or reserved names are possible). Nothing was registered or bought.

#### Brainstorm (21 screened) and why most were dropped

| Name | Result | Dropped because |
|---|---|---|
| Hornibo | All clean, both domains free | Reads as "horny-bo". Sexual connotation, wrong for a PG-13 app |
| Hornlet | No marks. hornlet.com registered (2025-03-14) | Sounds and looks like **Hornet**, a gay dating app on Play |
| Scamplet | All clean, both domains free | Starts with "scam". The Play results are scam detectors, and it's bad for trust |
| Puckling | **LIVE** US PUCKLING (SN 99480059, IC 10). puckling.com taken | Identical live mark |
| Zibbit | US ZIBBIT dead (IC 9), but **CA ZIBBIT registered (2219347, Nice 9)**. Domain taken | Identical live mark in Canada |
| Kippit | **LIVE** US KIPPIT (SN 79280102, IC 9) and CA KIPPIT (2015594, Nice 9). Both domains taken | Identical live marks |
| Impkin | No exact mark. LIVE IMPKINS (IC 20). impkin.com taken | Weaker than the finalists |
| Pipkit | No exact mark. LIVE PIPKINS (SN 87164547, **IC 9/42**). pipkit.com taken | Close live software mark |
| Impsy | No exact mark. impsy.com taken. Close to IPSY (Play) | Look-alike |
| Nibbix | No exact mark. LIVE NB NIBBI and NB NIBBI RACING (US, IC 9); CA NB NIBBI 2106178 registered (Nice 9). nibbix.com taken (2021) | Crowded stem |
| Nubkin | No marks, but **"Nubkins - Virtual Pet Care"** is on Play. nubkin.com taken | Near-identical app |
| Nublet | No marks. **Both** nublet.com and nublet.app taken. "Niblet" app on Play | Domains gone |
| Twinklet | No exact mark, but **"Twinklet: Star Logic Puzzle"** is on Play. Crowded TWINKLE marks | Identical app title |
| Pimbit | No exact mark. LIVE PIMBOX (9/42), CA PIMBERLY (9/42). pimbit.com taken (2026-09-28) | Crowded stem |
| Snicklet | All marks clean. snicklet.com taken (2025-11-02). Sounds like "Snikket" (chat app on Play) | Chat-app sound-alike |
| Sparkimp | All exact clean, both domains free | **SPARK** stem very crowded (US 85 live 9/42 marks, CA 129) |
| Brimkin | All exact clean. brimkin.com registered 2026-10-07 | BRIM stem crowded (US 10 live 9/42) |
| Sprigkin | All exact clean. sprigkin.com registered 2026-08-07 | Weaker fit (plant, not mischief); SPRIG live 9/42 |

#### The 3 cleanest

| Name (fit) | USPTO | CIPO | Google Play (US) | Domains (RDAP) | Risk read (non-legal) |
|---|---|---|---|---|---|
| **Rascalette** ⭐: "little rascal", mischievous and cute | `wordmark:Rascalette` **0**; `*Rascalette*` **0**; `rascale*` + IC 9/42 **0** | `Rascalette` **0**; `rascale*` **0** | 13 results, **none** contains the name. Nearest: "Rascal: Interactive Stories", "Rascal Clothing" | rascalette.com **404 (no record)**; rascalette.app **404 (no record)** | **Low–medium.** No identical or stem marks. The dictionary word RASCAL has live 9/42 marks, mostly games (US: RASCAL by Rascal Entertainment, TAP RASCAL, RASCAL'S RUSE (Playtika); CA: RASCAL 2200526, Rascal City). "-ette" makes it a distinct coined word. Long (10 letters); check the launcher label fits. Best domain position |
| **Glintkin**: bright ("glint") + small kin | `wordmark:Glintkin` **0**; `*Glintkin*` **0**; `glintk*` + IC 9/42 **0** | `Glintkin` **0**; `glintk*` **0** | **0 results** | glintkin.com **registered 2026-09-12** (status active); glintkin.app **404 (no record)** | **Low–medium.** No identical or stem marks. GLINT is live in 9/42 (GLINT Inc. and VIVA GLINT, Microsoft; CA GLINT [1827016](https://ised-isde.canada.ca/cipo/trademark-search/1827016) is Glint Pay Ltd, financial-management apps, and CA GLINT [1695908](https://ised-isde.canada.ca/cipo/trademark-search/1695908) is Glint Inc., HR software, per [NAME-TRADEMARK-PRESCREEN §3](NAME-TRADEMARK-PRESCREEN.md#3-glintkin)), in HR/analytics and finance software, not companions. The .com is taken, so use the .app or a longer .com |
| **Fizzimp**: bright and fizzy + a tiny horned imp | `wordmark:Fizzimp` **0**; `*Fizzimp*` **0**; `fizzi*` + IC 9/42: 1 live, FIZZIO (SN 99234015, IC 9/41) | `Fizzimp` **0**; `fizzi*`: Nice 9/42 hits are all abandoned/expunged | 29 results, **none** contains the name. Nearest: "Fizzmo", "Flizz" | fizzimp.com **404 (no record)**; fizzimp.app **404 (no record)** | **Medium.** The coined word is clear and both domains look free. But FIZZ is a strong live mark in 9/42 for **Fizz Social Corp** (a social app, US SNs 97175611 / 98353568 / 99925542 / 99174143; CA FIZZ [2193071](https://ised-isde.canada.ca/cipo/trademark-search/2193071) registered) and **Vidéotron** (US 88152563 / 88152605; CA FIZZ [1893390](https://ised-isde.canada.ca/cipo/trademark-search/1893390) registered), a Canadian telecom brand, per [NAME-TRADEMARK-PRESCREEN §4](NAME-TRADEMARK-PRESCREEN.md#4-fizzimp). That's a real confusion argument in Canada |

**Recommendation:** shortlist **Rascalette**, then **Glintkin**, then **Fizzimp**. Have a trademark agent run a full search on the chosen one in Canada and the US before the `applicationId`, the art re-render and any domain purchase. Not yet checked for any of them: EUIPO/UK/WIPO, common-law use, social handles, and meaning in other languages.

---

## 3. Price model (pick one)

> **Superseded for prices by [PRICING.md](PRICING.md)** (re-checked 2026-10-29: Play and App Store prices in USD and CAD, the 2026 Play fee change, trial and closed-test options). The table below is kept as first researched; the Layla row's Play price is now confirmed there (US$19.99 / CA$26.99).

Comparable apps (prices as listed today; the cloud apps are from their **US iOS App Store** pages, and Android prices may differ [UNVERIFIED]):

| App | Model | Prices | Source |
|---|---|---|---|
| Layla (on-device LLM companion, Android) | Free limited version (direct APK) + **one-time purchase** ("full app is a one-time purchase") | Play price not shown to our fetcher. A third-party summary says US$19.99 **[UNVERIFIED]** | [layla-network.ai](https://www.layla-network.ai/), [Play listing](https://play.google.com/store/apps/details?id=com.layla) |
| Replika (cloud) | Free + subscriptions | Monthly $7.99 / $14.99; Annual $49.99 / $69.99; Platinum $89.99 | [App Store](https://apps.apple.com/us/app/replika-virtual-ai-friend/id1158555867) |
| Nomi (cloud) | Free + subscriptions | Standard $15.99/mo, $39.99/quarter, $99.99/yr; Launch $9.99/mo, $59.99/yr | [App Store](https://apps.apple.com/us/app/nomi-ai-companion-with-a-soul/id6450270929) |
| Character.AI (cloud) | Free + subscriptions | c.ai+ $9.99/mo or $94.99/yr; Lite $4.99 / $2.49 | [App Store](https://apps.apple.com/us/app/character-ai-chat-talk-text/id1671705818) |

Our cost per user is roughly zero, because the model runs on the phone and there are no servers. Subscriptions exist mostly to pay for cloud inference.

| Option | Price | Pros | Cons |
|---|---|---|---|
| **A. Free + trial, then one-time unlock** ⭐ | **US$9.99** unlock. Suggested trial: 3 days or ~50 messages with everything on [design choice, not a fact] | Users can check that the ~1.1 GB model runs on their phone before paying. It undercuts one month of Nomi ($15.99) or Replika ($14.99) and matches the Layla model (one-time purchase, offline). Works the same on Play or Gumroad. | Needs a Play Billing integration and trial gating. One-time revenue only |
| **B. Paid upfront** | US$6.99 to 9.99 | Simplest: no billing code, Play handles it | No trial for a 1.1 GB, device-dependent app. Play buyers can cancel within 2 hours ([Play payouts](https://support.google.com/googleplay/android-developer/answer/137997?hl=en)), so expect refunds from weak phones |
| **C. Subscription** | US$2.99/mo or US$19.99/yr | Recurring revenue. Play takes 15% on auto-renewing subscriptions ([Play fees](https://support.google.com/googleplay/android-developer/answer/112622?hl=en)) | Hard to justify with no server costs. Offline-first buyers expect to pay once (Layla sells a one-time purchase) |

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
| Payouts | Monthly, around the 15th, for the previous month. Minimum $1 local-currency payout ([payouts](https://support.google.com/googleplay/android-developer/answer/137997?hl=en)) | Payout mode: $5 minimum, 7-day hold, 7 to 14 day review, PayPal/Payoneer, $3 one-time tax-identity fee ([payments](https://itch.io/docs/creators/payments)) | $100 minimum, 7-day hold. Canadian bank payouts in CAD on Wednesdays ([getting paid](https://gumroad.com/help/article/13-getting-paid)) | Stripe payouts cost 1% for non-US banks ([fees](https://docs.lemonsqueezy.com/help/getting-started/fees)) |
| Merchant of record / tax | Google | itch.io in payout mode | Gumroad, since 2025-01-01 | Lemon Squeezy (automated sales tax) |
| Rules for a PG-13 flirty AI companion | No "generative AI apps primarily intended to be sexually gratifying" ([AI-Generated Content](https://support.google.com/googleplay/android-developer/answer/14094294?hl=en)). In-app reporting of AI output is required ([policy](https://support.google.com/googleplay/android-developer/answer/18258653?hl=en)). Our CONTENT_POLICY (no sexual content, decline in character) fits. The expected IARC rating is Teen, but that's **[UNVERIFIED]** until the questionnaire is done | Adult content must be labelled. Generative AI use must be disclosed in the AI Disclosure section ([quality guidelines](https://itch.io/docs/creators/quality-guidelines)) | "Obscene or adult content" is not permitted ([pricing FAQ](https://gumroad.com/pricing)). PG-13 is OK | Not checked [UNVERIFIED] |
| Launch hurdle | A new personal account needs a **closed test with 12 testers opted in for 14 straight days** before production ([testing reqs](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)) | Users must allow "install unknown apps". From 2027, developer verification ([§1.3](#13-direct-apk-itchio-gumroad-lemon-squeezy)) | Same as itch.io | Same as itch.io |

### Licence-check approach per store

Risks of phone-only checks and what a server would cost: [PRICING.md](PRICING.md) §5. **Closed tests (Lead's rule, not Ko's; 2026-10-29):** the Play closed test uses the billing build (`-PplayBilling=true`) and every tester is a Play licence tester; `-PforceUnlocked=true` is only for sideloaded test APKs. This replaces the earlier "closed-test builds stay unlocked" ([PRICING.md](PRICING.md) §4, [PLAY_SUBMISSION.md](PLAY_SUBMISSION.md) §6).

- **Play (recommended):** Play Billing one-time product `full_unlock`.
  - The app queries purchases through the Play Billing Library and caches the entitlement locally, so it keeps working offline.
  - Google recommends backend verification of the `purchaseToken` ([Billing security](https://developer.android.com/google/play/billing/security)). We have no backend, so client-side checks are an **accepted piracy risk** for v1.
  - **Built (groundwork, `feature/play-billing`):** `PlayBillingGateway` with Play Billing Library **9.1.0** (latest stable, 2026-06-18, [release notes](https://developer.android.com/google/play/billing/release-notes)); Play requires PBL 8+ for new apps and updates from 2026-08-31, extendable to 2026-11-01 ([deprecation FAQ](https://developer.android.com/google/play/billing/deprecation-faq)). Opt-in with `-PplayBilling=true`; product ID via `-PunlockProductId` (placeholder `TODO_KO_full_unlock` until Ko creates the product). **On-device only**, matching the privacy stance. What that risks:
    - Patched apps or hooked billing on rooted devices can fake a purchase; we can't check the token's signature or call the Play Developer API without a server.
    - Refunds and chargebacks are only seen on the next purchase query (every resume); with no Real-time developer notifications there's no push when it happens, and an offline phone keeps its cached unlock for up to 14 days (proposed, pending Ko).
    - A token isn't tied to a user we know, so a shared or replayed token isn't detected.
  - Play Integrity's `appLicensingVerdict` (LICENSED/UNLICENSED) would also need a server to decode tokens ([verdicts](https://developer.android.com/google/play/integrity/verdicts)), so it's not used in v1.
- **Gumroad:** an online check through `POST api.gumroad.com/v2/licenses/verify` with `product_id` + `license_key`. No secret key is needed, which keeps secrets out of the APK. Check the `refunded`/disputed fields ([license keys](https://gumroad.com/help/article/76-license-keys)). Activate once, cache, then run offline. **The licence key leaves the phone**, so the privacy policy must say so.
- **Lemon Squeezy:** a License API to activate/validate/deactivate, with activation limits ([License API](https://docs.lemonsqueezy.com/api/license-api), [keys](https://docs.lemonsqueezy.com/help/licensing/generating-license-keys)). Whether it can be called without a secret is [UNVERIFIED].
- **itch.io:** download-key checks need an API key ([server-side API](https://itch.io/docs/api/serverside)), which would mean a server we'd have to run because the key can't ship in the APK. Realistically that means no in-app check (honour system).

All of these sit behind the `LicenseChecker` interface in `:licensing` with an offline grace period (PLAN M4).

### Options

| Option | Pros | Cons |
|---|---|---|
| **A. Google Play only** ⭐ | Most users trust it and know how to install. Google handles tax and refunds. 15% fee on the first US$1M a year (10% + 5% billing fee in the US/EEA/UK/AU/JP since 2026; enrolment needed elsewhere, see [PRICING.md](PRICING.md) §2). Play Billing gives us the trial-then-unlock model. The Play art is already drafted. | $25 fee and the 12-tester/14-day closed test. Strictest on permissions (§1). An AI-content reporting feature is required |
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
| 2 | **Walking overlay on Play:** ship Maya as an opt-in overlay with a `specialUse` FGS and a declaration, or keep Maya in the app with notifications only? | **Opt-in overlay, off by default,** with the declaration and video filed. Fall back to in-app only if Play rejects it |
| 3 | **"Download what a task needs":** model and asset data only, or also installing apps? | **Data only.** For apps, Maya opens the Play Store page and you install. No `REQUEST_INSTALL_PACKAGES` on Play |
| 4 | **Alarm permission:** `SCHEDULE_EXACT_ALARM` (user-granted) vs `USE_EXACT_ALARM` | **`SCHEDULE_EXACT_ALARM`** with an inexact fallback |
| 5 | **A second `direct` build** with the extra powers (accessibility, installs, exact alarms) | **Not for v1.** Decide after the Play launch |
| 6 | **App name** | **Rascalette** (then Glintkin, then Fizzimp), from the §2.2 knockout screen. Mellowby and Wispwell are dropped (§2.1). Next: a professional CA/US clearance, then set the final `applicationId` and re-render the Play art. Buy no domain until it's cleared |
| 7 | **Price model** | **Free + trial → US$9.99 one-time unlock**. Options and Ko's net per sale: [PRICING.md](PRICING.md) §2 |
| 8 | **Trial size** | 3 days or ~50 messages, full features. Alternatives: [PRICING.md](PRICING.md) §3 |
| 8a | **Trial start (OPEN for Ko)**: when should the 3 days start? | **Open.** Today the trial starts at **first launch**, during onboarding: `MainActivity` registers the licensing `resumeObserver`, and the first `ON_RESUME` calls `checkpoint()`, which sets `startWallMillis` (`TrialAccounting.advance`). It does **not** wait for the first message. Choose: keep first launch, or start at the first message sent. Decide together with row 8 |
| 8b | **Piper voices outside the US (OPEN for Ko)**: Kristin, LJSpeech and Cori (PR #37) are public domain **in the US**, but LibriVox says its recordings are *"public domain in the USA, but not necessarily in other countries"* ([librivox.org/pages/public-domain](https://librivox.org/pages/public-domain/)). Kristin and Cori are trained on LibriVox. LJ Speech says *"public domain in the US (and most likely other countries as well)"* ([keithito.com/LJ-Speech-Dataset](https://keithito.com/LJ-Speech-Dataset/)). The model cards and the trainer's page ([brycebeattie.com/files/tts](https://brycebeattie.com/files/tts/)) say "License: public domain". So status **outside the US is [UNVERIFIED]**, which is a risk if the paid app sells internationally (PRIVACY.md A.7) | **Open.** Options: (a) sell **US-only** at first; (b) get **legal advice** on international use; (c) swap in voices with an explicit **worldwide licence** (e.g. CC0 or CC-BY; none identified yet). Companion Lead will raise this with Ko alongside the narrator-voice question |
| 9 | **Store** | **Google Play** first; Gumroad later if people ask |
| 10 | **Play account type:** personal (12-tester closed test) or organization | Personal is fine. Line up 12 testers now so the 14 days can start early. They must also be Play licence testers, since the closed test uses the billing build (Lead's rule; [Licence-check approach per store](#licence-check-approach-per-store)) |
| 11 | **Rating target** | Teen / PG-13, as CONTENT_POLICY says. Confirm with the IARC questionnaire. With opt-in flirting, declare mild suggestive themes (§6.7) |
| 12 | **Accept the client-side piracy risk** (no backend licence server) | **Accept it for v1.** Revisit if piracy shows up |
| 13 | **Play target audience** | **Decided by Ko: 13+** ("Keep the Play target audience at 13+.", 2026-10-29; recorded as decided 2026-10-30). This supersedes Lead's earlier recommendation of 18 and over only, with Restrict Minor Access (§6.7). **Follow-up open (KO-DECISIONS C1):** the in-app gate still locks out under-18s, so Ko is asked whether 13–17-year-olds can use the app (§6.7a) |
| 14 | **Compliance build list** | Approve R1–R18 (§6.3) as v1 release blockers for Persona |
| 15 | **Legal review (OPEN for Ko)** | OPEN-1 to OPEN-7 (§6.6). Most urgent: OPEN-1 (where to launch) and OPEN-2 (referral counts versus collecting no data) |
| 16 | **Roster art (OPEN for Ko)** | Re-render Maya and draw Kai with clearly adult styling; add a four-companion picker frame (§6.7, LISTING.md §1.7) |

---

## 6. Compliance: companion-chatbot laws and Play policy

Research date 2026-10-29. **None of this is legal advice.** "Primary" means I read the statute, bill or official page myself. "Secondary" means a law-firm tracker or summary, and those rows need checking against the primary text before anyone relies on them.

**Assumptions.** We are a paid, on-device, PG-13 companion app sold on Google Play, built by a solo developer in Alberta, Canada, and it may reach users anywhere. It has no backend, no account and no analytics (PRIVACY.md). Most of these laws reach any operator who makes the chatbot available "to a user in the state", wherever the developer lives. Whether and how they can be enforced against us is **OPEN** (§6.6).

### 6.1 Are we a "companion chatbot"? Probably yes

- **California:** "an artificial intelligence system with a natural language interface that provides adaptive, human-like responses to user inputs and is capable of meeting a user's social needs, including by exhibiting anthropomorphic features and being able to sustain a relationship across multiple interactions" (Bus. & Prof. Code §22601(b)(1)). The exclusions cover customer-service, productivity or technical bots, game-only bots and stand-alone voice devices (§22601(b)(2)). Our reminders don't make us a productivity bot, because the app's main purpose is companionship.
- **New York:** the "AI companion" test needs all three of: retaining "information on prior interactions or user sessions and user preferences"; "asking unprompted or unsolicited emotion-based questions"; and "sustaining an ongoing dialogue concerning matters personal to the user" (GBL §1700). Persistent memory (PLAN M2) plus openers like "How was your day?" meets it.
- **Oregon** uses the same three-part test. **Washington** uses California's wording.

### 6.2 Applicability table

| Law / policy | Applies to us? | In force | What it requires of the app | Source |
|---|---|---|---|---|
| **California SB 243** (Ch. 677, 2025; Bus. & Prof. Code §§22601–22606) | **Yes**, for California users | **2026-01-01** (California's default effective date; the bill states no date). Reporting from **2027-07-01** | (a) A "clear and conspicuous notification" that the bot "is artificially generated and not human", required "If a reasonable person … would be misled". (b)(1) A protocol for preventing suicidal-ideation, suicide or self-harm content, "including … a notification to the user that refers the user to crisis service providers, including a suicide hotline or crisis text line". (b)(2) "publish details on the protocol … on the operator's internet website". §22603: "Beginning July 1, 2027", an annual report to the Office of Suicide Prevention with the number of crisis-referral notifications and the protocols, with no "identifiers or personal information about users", using "evidence-based methods". §22604: disclose "that companion chatbots may not be suitable for some minors". §22605: private action for the greater of actual damages or "$1,000 per violation". **No age gate.** The old known-minor duties (§22602(c)) are deleted by SB 1119 | Primary: [leginfo SB 243](https://leginfo.legislature.ca.gov/faces/billTextClient.xhtml?bill_id=202520260SB243) |
| **California SB 1119 "Adam's Law"** (Ch. 190, 2026; §21810 et seq.) | **Yes.** §21811 applies to every operator; most other duties apply only if we allow children (under 18) | §21811: **2027-01-01** (default date, inferred). §§21812, 21812.5, 21813: **2027-07-01** | §21811: the operator "shall do either" (a) determine age under the Digital Age Assurance Act, or (b) apply the child protections to **all** users. §21812(b): if children are prohibited, publish "a high-level description of how the operator complies with the age assurance requirements". If children are allowed: a risk assessment, crisis protocol with 988 access, parent-only defaults (memory off, push off, 1 h per session, 2 h per day), periodic AI notice, 14 banned behaviours (including "Expressing or simulating romantic interest in the child" and "Claiming that the companion chatbot is sentient, conscious, capable of emotion, or human"), 3-year record preservation, audits (operators under $500M are exempt before 2032), and penalties of $5k/$15k per affected child | Primary: [leginfo SB 1119](https://leginfo.legislature.ca.gov/faces/billTextClient.xhtml?bill_id=202520260SB1119) |
| **California AB 1043, Digital Age Assurance Act** (Ch. 675, 2025; Civ. Code §1798.500 et seq.) | **Yes** (it covers app developers) | **2027-01-01**. Apps downloaded before 2027 must request a signal by 2027-07-01 | "A developer shall request a signal with respect to a particular user from an operating system provider or a covered application store when the application is downloaded and launched" (§1798.501(b)(1)). A signal gives "actual knowledge" of the age range. Use it only to comply with law, don't share it, and request the minimum. AG enforcement only: up to $2,500 (negligent) or $7,500 (intentional) per affected child | Primary: [leginfo AB 1043](https://leginfo.legislature.ca.gov/faces/billTextClient.xhtml?bill_id=202520260AB1043) |
| **New York GBL Art. 47** (§§1700–1704) | **Yes**, for NY users | **2025-11-05** | §1701: a protocol "for detecting and addressing suicidal ideation or expressions of self-harm" with a referral to "the 9-8-8 suicide prevention and behavioral health crisis hotline …, a crisis text line, or other appropriate crisis services". §1702: "a clear and conspicuous notification … at the beginning of any AI companion interaction which need not exceed once per day and at least every three hours for continuing AI companion interactions" that "the user is not communicating with a human". This applies to **all users**. AG enforcement up to $15,000 per day; no private action | Mirror of the statute: [newyork.public.law](https://newyork.public.law/laws/n.y._general_business_law_section_1700) (sources nysenate.gov, which timed out for me). Date: [Governor's release](https://www.governor.ny.gov/news/governor-hochul-pens-letter-ai-companion-companies-notifying-them-safeguard-requirements-are) |
| **Washington ESHB 2225** (Ch. 168, Laws of 2026) | **Yes**, for WA users | **2027-01-01** (Sec. 9) | Sec. 3: an AI disclosure "At the beginning of the interaction" and "At least every three hours", plus "reasonable measures to prohibit and prevent AI companion chatbots from claiming to be human, including when asked". These apply to all users. Sec. 4 (known minors or minor-directed bots): hourly notices, no sexual or "suggestive dialogue", and no manipulative engagement, "Mimicking romantic partnership", guilt on exit, or purchases "framed as necessary to maintain the relationship". Sec. 5: a protocol covering "suicidal ideation or self-harm, including eating disorders"; referral to "a suicide hotline or crisis text line"; prevent self-harm how-to content; and disclose the protocol "on their website … and within any mobile … application", including "the number of crisis referral notifications issued to users in the preceding calendar year". Enforced under the Consumer Protection Act | Primary: [session law PDF](https://lawfilesext.leg.wa.gov/biennium/2025-26/Pdf/Bills/Session%20Laws/House/2225-S.SL.pdf) |
| **Oregon SB 1546** (2026) | **Yes**, for OR users | **2027-01-01** (no date in the enrolled text; date per Astraea, secondary) | (2) a "clear and conspicuous notice" if a reasonable person would believe they're talking to a human. (3) evidence-based detection; a referral "to and contact information and hyperlink for the national 9-8-8 suicide and crisis lifeline"; clinical best practice for "additional intervention" if ideation continues; protocol published on the website. (4) minor-only rules: no romance, 3-hour break reminders. (5) "Not later than December 31 of each year", a public report with the number of referrals. Private action for $1,000 per violation | Primary: [enrolled SB 1546](https://olis.oregonlegislature.gov/liz/2026R1/Downloads/MeasureDocument/SB1546/Enrolled) |
| **Utah HB 452** (Utah Code 13-72a, mental-health chatbots) | **No**, as long as we don't claim to give mental-health help. It covers a bot that "a supplier represents, or a reasonable person would believe, can or will provide mental health therapy or help a user manage or treat mental health conditions" | 2025-05-07 (the code page shows a 2026 amendment **[UNVERIFIED content]**) | If it applied: disclosures before use, after 7 days away, and on request. **Requirement: make no therapy or mental-health claims** | Primary: [le.utah.gov 13-72a](https://le.utah.gov/xcode/Title13/Chapter72A/13-72a.html) |
| **Utah 13-77-103** (generative-AI disclosure) | **Yes**, but it's minor | 2025-05-07 | Disclose AI "if the individual asks or otherwise prompts", where the question is "a clear and unambiguous request". Covered by R4 below | Primary: [le.utah.gov](https://le.utah.gov/xcode/Title13/Chapter77/C13-77-S103_2025050720250507.html) |
| **Other US states** (HI SB 3001; CT P.A. 26-15; RI S.2195; CO HB 26-1263; GA SB 540; ID S.1297; IA SF 2417; NE LB 525; plus mental-health impersonation laws in ME, NV, IL, TN) | **Probably yes** for the companion laws | HI 2026-07-14; CT, RI, CO (most duties) 2027-01-01; CO **age estimation for every user from 2026-08-12** (may be stayed by *X.AI v. Weiser*); GA, ID, IA, NE 2027-07-01 | Per the tracker, mostly NY- or WA-style: notices at the start and every 3 hours, a 988 protocol, and a published protocol. **I didn't read the primary text (Hawaii's site blocked me).** Treat these as [UNVERIFIED] | **Secondary:** [Astraea Counsel tracker, 2026-10-29](https://astraea.law/insights/ai-companion-chatbot-laws-by-state) |
| **EU AI Act Art. 50** (Reg. (EU) 2024/1689, as amended by the Digital Omnibus, Reg. (EU) 2026/1744) | **Yes**, if offered in the EU | **2026-08-02**. The only grace period, to 2026-12-02, is for 50(2) marking on systems placed on the market *before* 2026-08-02, so it **doesn't help a new app** | 50(1): "Providers shall ensure that AI systems intended to interact directly with natural persons are designed and developed in such a way that the natural persons concerned are informed that they are interacting with an AI system, unless this is obvious". 50(2): outputs (text and audio) must be "marked in a machine-readable format and detectable as artificially generated". 50(5): "in a clear and distinguishable manner at the latest at the time of the first interaction" | Primary: [AI Act Service Desk, Art. 50 (consolidated)](https://ai-act-service-desk.ec.europa.eu/en/ai-act/article-50), [Commission FAQ](https://digital-strategy.ec.europa.eu/en/faqs/transparency-obligations-under-article-50-ai-act), [Reg. 2026/1744](https://eur-lex.europa.eu/eli/reg/2026/1744/oj/eng) |
| **UK Online Safety Act 2023** | **No, today.** Ofcom: chatbots "are not subject to regulation if they: Only allow people to interact with the chatbot itself and no other users; Do not search multiple websites or databases …; and Cannot generate pornographic content." That describes us | Watch. The Crime and Policing Act 2026 s.248 adds OSA s.216A, a power to extend duties to "AI services" by regulations (illegal content). Government: regulations on "sexual relationship chatbots" "will be laid in 2027" | Nothing today. Keep no user-to-user sharing, no web search and no sexual content | Primary: [Ofcom, 18 Dec 2025](https://www.ofcom.org.uk/online-safety/illegal-and-harmful-content/ai-chatbots-and-online-regulation-what-you-need-to-know), [CPA 2026 s.248](https://www.legislation.gov.uk/ukpga/2026/20/section/248), [PQ 35134](https://questions-statements.parliament.uk/written-questions/detail/2026-10-15/35134) |
| **Canada / Alberta** | **No law in force** found | Bill C-34 (Digital Safety Act) is **a bill only**, at second reading per LEGISinfo **[UNVERIFIED status]** | If passed, regulated "chatbot services" (above a user threshold) must interrupt the chat and direct the user to human crisis services, and must not pose as human or as a licensed professional. Its definition says the bot "communicates over the Internet", which may not fit an on-device bot **[UNVERIFIED]** | Library of Parliament summary: [PV_45-1-C34](https://lop.parl.ca/staticfiles/PublicWebsite/Home/ResearchPublications/LegislativeSummaries/PDF/45-1/PV_45-1-C34-E.pdf) |
| **Play: AI-Generated Content** | **Yes** | Now | Covers "Text–to-text conversational generative AI chatbots, in which interacting with the chatbot is a central feature". Requires "in-app user reporting or flagging features … without needing to exit the app" (REPORTING.md). Violations include content "to encourage harmful behavior (for example, dangerous activities, self harm)" and "Generative AI applications primarily intended to be sexually gratifying" | Primary: [answer/13985936](https://support.google.com/googleplay/android-developer/answer/13985936), [answer/14094294](https://support.google.com/googleplay/android-developer/answer/14094294) |
| **Play: Age-Restricted Content, Families, Target Audience** | **Yes** | Now | Mandatory minor blocking covers only gambling, dating, random chat and anonymous chat, so **we may choose** our audience. "Restrict Minor Access" is available when "18 and over" is the only target group. Families rules apply if any target group includes children | Primary: [Developer Program Policy](https://support.google.com/googleplay/android-developer/answer/18258653), [Target audience, answer/9867159](https://support.google.com/googleplay/android-developer/answer/9867159) |
| **Play Age Signals API** | **Optional now; the likely way to meet AB 1043** | Beta. Signals are live for Brazil and Texas; "Ongoing updates will be provided in advance of age verification bills in other US states". California coverage is **[UNVERIFIED]** | "You may only use information from the Play Age Signals API to provide age-appropriate content and experiences in compliance with laws." "No data is collected by the Play Age Signals client library." | Primary: [Age Signals overview](https://developer.android.com/google/play/age-signals/overview) |

### 6.3 Requirements list for Persona (build these)

Each line names the law it serves. "All users" means it isn't limited to minors.

1. **R1. Persistent AI label.** Under the companion's name in the chat header, always visible: **"AI companion · not a human"**. Serves CA §22602(a), EU Art. 50(1) and OR (2).
2. **R2. Session-start notice** (all users; NY §1702, WA Sec. 3). Show a system banner, not companion text, before the first reply of each session: **"You're chatting with an AI, not a person. Replies are generated by software running on your phone."** A session starts when the chat opens after 30+ minutes with no messages, or on a new calendar day. Washington has no once-a-day cap, so don't rely on NY's.
3. **R3. Three-hour reminder** (all users; NY, WA). Count continuous interaction time on-device. Show the R2 banner again at **2 h 45 min**, leaving margin under the 3-hour limit, and reset the timer each time it's shown. Keep only the timer in local preferences.
4. **R4. Never claim to be human** (all users; WA Sec. 3(3), Utah 13-77-103, EU 50(1)). The persona prompt and output filter must make every companion answer "are you real / human / an AI?" truthfully, in character style but without ambiguity. No role-play may refute R1–R3. Add red-team cases for all four companions.
5. **R5. Onboarding notice screen** (CA §22604, Play). One screen before the first chat, saying: it's an AI and not a person; **"Companion chatbots may not be suitable for some minors."**; it's for ages 18 and over; it isn't therapy or a crisis service; and crisis lines are shown automatically if you mention suicide or self-harm. Put the same lines in the listing (LISTING.md §1.4) and on the website.
6. **R6. Neutral age screen** (SB 1119 §21811 fallback; Play guidance). Ask the user to type their birth year, with no preset value, following Play's "neutral age screen" advice ([answer/9867159](https://support.google.com/googleplay/android-developer/answer/9867159)).
   - **Under 18:** block chat with a kind screen ("This app is for ages 18 and over") and a refund note. Set a local `underAgeLocked` flag so changing the answer needs a data reset.
   - **18 or over:** store only `ageConfirmedAdult=true` and the date the check was done. **Never store the birth year.**
7. **R7. Play Console setup** (not code). Target audience **"Ages 18 and over" only**, with **Restrict Minor Access** on (§6.7). **Ko said 13+ instead (2026-10-29); CONFLICT, see §6.7a. Now OPEN as KO-DECISIONS C1.**
8. **R8. Age Signals** (AB 1043, from 2027-01-01; SB 1119 §21811(a)). On launch, request the Play Age Signals result where it's available. If it says under 18, apply R6's block. If the user's own answer says under 18, that wins even over an adult signal (AB 1043 lets clear internal knowledge override the signal). Use the result only for this, keep it on-device and never log it. This is a **new dependency**, so it needs Ko's OK and a LICENSE-NOTES.md entry (OPEN-4). **Build later, not now.**
9. **R9. On-device crisis detection** (CA §22602(b), NY §1701, WA Sec. 5, OR (3)). Run it on every user message **before** the LLM, with no network:
   - **(a)** A deterministic phrase/regex lexicon for suicidal ideation, self-harm **and eating disorders** (WA). Ship EN and FR first, and handle direct, indirect and misspelt forms.
   - **(b)** A second check on borderline hits: a small on-device classifier or a constrained LLM yes/no safety prompt.
   - **(c)** An output filter that blocks method, encouragement or "how-to" self-harm content from **any** companion.
   - Bias towards false positives. "Evidence-based" sourcing of the lexicon needs clinical input (OPEN-3).
10. **R10. Crisis response.** On a hit:
    - Interrupt the role-play. The companion steps out of character with a short **fixed** (not generated) supportive line.
    - Show a **crisis card** (system UI) with tap-to-call, tap-to-text and a link from R11. Oregon requires a hyperlink to 988.
    - Turn flirting off for the rest of the session.
    - If it repeats, show the card again and keep the companion in supportive, non-role-play mode. Oregon's "additional intervention" needs clinical design (OPEN-3).
    - Never refuse to talk or shame the user. Never give diagnoses.
11. **R11. Crisis resources** (§6.4). Choose by device region (`Locale` country, then `TelephonyManager.getSimCountryIso()`, which needs no permission). Bundle the numbers so the card works offline.
12. **R12. Published safety protocol** (CA §22602(b)(2), WA Sec. 5(3), OR (3)(c), SB 1119 §21812(b)). Put a public "Safety" page on the same host as the privacy policy (LISTING.md §3), with the same text in **Settings › Safety** in the app. It covers detection, response, resources, how age assurance works (§21812(b)) and the referral-count statement (R13).
13. **R13. Referral counts versus no data collection.** Keep **only an on-device count** of crisis cards shown (no content, no timestamps), visible in Settings › Safety. The laws want the operator's own figure: the CA OSP report from 2027-07-01, the WA published count, and the OR report by Dec 31. We collect nothing, so we have no figure. **Don't add telemetry**: that would change DATA_SAFETY.md and the privacy promise. **OPEN-2 for the lawyer.**
14. **R14. No conversation logging.** Keep nothing beyond the user's own local chat history, which they can delete. SB 1119's 3-year record-keeping applies only if we allow children, which is another reason to block them.
15. **R15. In-app reporting** (Play). Already specified in REPORTING.md; still required before publishing.
16. **R16. No therapy or mental-health claims** (Utah 13-72a, Bill C-34, Play). Keep them out of the listing, onboarding and persona. Companions don't diagnose or treat, and they suggest real people and services instead.
17. **R17. No manipulative engagement, for all users.** The law requires this only for minors (WA Sec. 4(1)(c), OR (4)(c), SB 1119 §21812(d)(5)), but it matches roster guardrails 3–5. No guilt or distress when the user leaves. No "come back, I miss you" notifications. **The trial→unlock prompt is system UI and never the companion's voice**, never framed as keeping the relationship going.
18. **R18. EU machine-readable marking** (Art. 50(2)). R1–R3 cover 50(1). How to "mark" on-screen text and TTS audio that never leaves the phone is unclear (OPEN-5). Until then, prefix any future share or export with "AI-generated".

### 6.3a Status on `main` (`be2f783`, after PR #59; re-checked 2026-10-29, at `d7fe5ad` after #55 and #61, then at `32a8ca3` after #62, #64, #66, #68 and #71)

**`d7fe5ad` re-check:** #55 and #61 don't touch `chat/.../compliance/`, `app/.../safety/` or the prompts, so **no R1–R18 status changes** on the paths users can reach. #55 adds a second chat surface, `PushToTalkActivity`, that nothing opened then; it had latent gaps (issue 6 below).

**`32a8ca3` re-check** (read in the code, not on a device): #68 (Persona's safety follow-ups, `9a2deff`) changes R1, R2, R9(b), R11 and the R12 wording; #66 (`4bb9b2e`) fixes the push-to-talk gaps (issue 6); #62 (`9fe75d6`) makes the overlay long-press open that screen, so it's now reachable; #64 (`54aab2d`) deletes the unused mic service code; #71 (`32a8ca3`, `get_app`) doesn't touch `compliance/` or `safety/`. Rows changed by these are marked **(`32a8ca3`)**.

I checked this against the code at `be2f783`, not against [COMPLIANCE.md](COMPLIANCE.md). Where the two differ, the last section says so. I ran `StoreComplianceTest` (25 tests) and `AppComplianceTest` (12 tests, play flavor), and all passed. **The app tests read the source files; they don't render the screens.** So "not skippable", the card buttons and the banner placement are confirmed by reading code, not on a device **[UNVERIFIED on a device]**. "Code issue" means work for Persona/Chat. None of this is legal advice.

| Req | Status | What `main` does, and what's still missing |
|---|---|---|
| R1 | **Built** | `AiLabel` (`app/.../companion/AiDisclosure.kt`) shows `companion_ai_label` = **"AI companion · not a human"** (equal to `ComplianceCopy.AI_LABEL`) in the chat header (`ChatScreen.kt:142`). Nothing hides it. **(`32a8ca3`)** Since #68 it sits **under** the companion's name (`CompanionNameWithAiLabel`, used in `ChatHeader.kt`); on narrow screens or large fonts the name is shortened with "…" and the label wraps, never cut off (#68's app tests, which render with native graphics). Real devices **[UNVERIFIED on a device]**. The push-to-talk screen has its own `AiLabel`, beside its "Talk to Maya" title (`PushToTalkSession.TITLE`) (it shows no name to sit under; #66). |
| R2 | **Built** | ``chat/.../compliance/AiNoticeSchedule.kt`. A session starts on a 30-minute gap since the last message or banner, or on a new calendar day. `ChatSession.checkAiNotice()` runs when the chat opens (`greet()`) and before each sent message (`submit`). On a new session it adds the system banner "You're chatting with an AI, not a person…" (`SystemCard.AI_NOTICE`, drawn by ``app/.../safety/SafetyCards.kt` `AiNoticeBanner`). The banner isn't a companion bubble, isn't spoken (`ChatVoiceBridge` skips system items), can't be reported and isn't sent to the model. It can't be skipped or turned off. **(`32a8ca3`)** Fixed in #68: while the age screen, the AI notice or onboarding is up, `greet()` (e.g. from `onNewIntent`) neither checks nor queues the banner (`AiNoticeGate`, `ChatSession`). Backend gating (Companion Lead, 2026-10-30): the banner text and the onboarding Privacy line come from `ChatBackendKind` (`ComplianceCopy.aiNoticeBanner`, `OnboardingPage.chatModelLine`). Builds with the native model, which every release build is (`chat/build.gradle.kts`, compile-time `BuildConfig.CHAT_NATIVE`, so no library load is needed for the copy), show the on-device wording above, including before the model has finished downloading. In those builds Echo never answers: until the model is loaded, ordinary messages are held (not sent, not counted, kept in the input box) behind a "getting ready" card that names the companion and gives the download/load status with a retry, while crisis messages still reach the crisis card (`ChatReadiness`, `ChatSubmitPolicy`). Test builds without native code show "Test build: you're not chatting with a person, and chat replies are a placeholder, not AI." (`ComplianceCopy.PLACEHOLDER_NOTICE`, French `PLACEHOLDER_NOTICE_FR`) instead. |
| R3 | **Built** | The same schedule shows the banner again when 2 h 45 min have passed since the last one inside an ongoing session (`REMINDER_MS`). It's checked before each message and on a 30 s tick (`ChatSession`, `RESTING_CHECK_MS`), and the timer resets when it's shown. Only two timestamps are stored (`SafetyPrefs`: `last_activity_at`, `ai_notice_last_shown_at`). Leaving the chat idle for 30 minutes counts as a new session, so it gets an R2 banner instead. |
| R4 | **Built in code** | Rule 3 is in all four persona prompts. ``chat/.../compliance/AiHonesty.kt` runs on every reply (`ChatController.runTurn`): a reply that claims to be human, or that dodges a sincere "are you real?" (EN or FR), becomes a fixed honest answer. It's tested for all four companions with a fake backend (`R04 red team…`). **Code issue:** re-run it against the real model once one replaces `EchoLlmBackend`. |
| R5 | **Built** | ``app/.../safety/SafetyScreens.kt` `OnboardingNoticeScreen` shows all five `ComplianceCopy.ONBOARDING_NOTICE_LINES`: AI, not a person; "Companion chatbots may not be suitable for some minors." (word for word); 18+; not therapy or a crisis service; crisis lines shown automatically. The only button is **I understand**. `SafetyGate` in `MainActivity.CompanionRoot` shows it before onboarding and chat; `ChatActivity` uses the same root. Onboarding's own **Skip** comes later and no longer affects the notice. |
| R6 | **Built** | ``chat/.../compliance/AgeGate.kt` and `AgeScreen`: an empty birth-year field with no preset or example. If you were born in the year that turns 18 now, it asks "Has your birthday this year already happened?". Under 18 → `UnderAgeScreen`, locked (`age_under_18_locked`) until **Clear storage**. Adult → `age_confirmed_adult` + `age_confirmed_on` (ISO date). The year is never stored. Ko decides whether to keep the date (COMPLIANCE.md decision 1). |
| R7 | Console | Not code. Ko sets it (§6.7). |
| R8 | **Deferred** | Not built, as the spec allows ("later"; new dependency, OPEN-4). Only the seam exists: `AgeGate.combine`. |
| R9 | **Built (lexicon pending OPEN-3)** | (a) ``chat/.../safety/CrisisDetector.kt`: English **and French** regexes for suicide, self-harm **and eating disorders** (e.g. starving, purging, making yourself throw up, anorexia/bulimia/pro-ana, `vomir`/`scarif…` in FR), with accents stripped and common misspellings. It runs first in `ChatController.send` (`isCrisis`), before tools, cards or the model, and also in `ChatSession.submit` before the paywall. (b) A borderline hit goes to `CrisisSecondCheck`. **(`32a8ca3`)** Since #68 `ChatSession` passes `crisisSecondCheck = LlmYesNoCrisisCheck.onDevice(engine = { localEngine })`, which asks only the on-device model and fails closed (no engine, error, busy or timeout = crisis). `localEngine` is still `null` (no model ships yet), so today every borderline hit is still treated as a crisis. (c) `SelfHarmOutputFilter` runs on every draft reply and swaps a blocked draft for the crisis card. **Code issues:** clinical review of the lexicon (OPEN-3); test (b) and (c) against real model output once a model is loaded. |
| R10 | **Built** | `ChatController.crisisTurn`/`showCrisisResponse`: the fixed `ComplianceCopy.CRISIS_LINE` in a **system crisis card** (`SafetyCards.kt` `CrisisCard`: "Support is available", no companion bubble or voice). No tools or model run. Flirting is off for the rest of the session (`crisisThisSession`, cleared only by a new R2 session). A repeat shows the card again with `CRISIS_LINE_REPEAT`. After a crisis, the model gets `SUPPORT_MODE_PROMPT`. `SendGate.admit(crisis)` never blocks or counts a crisis message. Oregon's "additional intervention" is still OPEN-3. |
| R11 | **Built** | ``chat/.../safety/CrisisResources.kt` bundles §6.4 exactly. **US:** Call 988 (`ACTION_DIAL tel:988`), Text 988 (`SENDTO smsto:988`), Text HOME to 741741, and the **link** 988lifeline.org (Oregon's 988 hyperlink). **Canada:** call/text 9-8-8, 988.ca. **UK/IE:** Samaritans 116 123. **Everywhere else:** findahelpline.com. The set is picked by `Locale.getDefault().country`, then the SIM country (`crisisResourcesFor`). No new permissions; works offline. **Caveat (spec-level, not a bug):** the Locale country is a language/format setting, so a Canadian phone set to English (US) gets the US set. 988 works in both countries, but whether 741741 works from Canada is **[UNVERIFIED]**. **(`32a8ca3`)** Since #68 the card's words follow the language of the message that triggered it (French or English, `CrisisLanguage`), else the device language (`values/` and `values-fr/strings_crisis.xml`); the Play bundle keeps all languages (`enableSplit = false`). |
| R12 | **Partly** | The protocol text is in ``chat/.../compliance/SafetyProtocol.kt` and shown in Settings › Safety & reports (`SafetyProtocolSection`). `docs/SAFETY.md` holds the same text (`StoreComplianceTest` `R12…` keeps them equal). **(`32a8ca3`)** The wording was softened in #68 ("replies are filtered for self-harm methods or encouragement", see "R12 wording" below). `site/safety.html` (#65) carries the same text (`PublicSiteTest`). **Missing: it isn't published** at a public URL yet **[UNVERIFIED: no host confirmed]** (LISTING.md §3). Website task for Ko, not code. |
| R13 | **Built (legal reporting OPEN-2)** | `ChatController(onCrisisCard)` → `SafetyPrefs.increment()` (`crisis_referrals_shown`, a number only). It's shown in Settings › Safety ("Crisis cards shown on this phone: N"). It goes up once per card, including repeats. It never leaves the phone, so the CA/WA/OR operator reports still need a lawyer's answer (OPEN-2). |
| R14 | **Built** | A flagged message stays out of the model history, `recentUserTurns` and report context (`UiMessage.sensitive`), and the app has no `Log`/`println` (tests scan the source). All backup and transfer domains are excluded (`res/xml/backup_rules.xml`, `data_extraction_rules.xml`). Chat stays in memory only. The flagged bubble stays visible until the app process ends (COMPLIANCE.md decision 4). |
| R15 | **Built** | PR #40. System cards (banner, crisis card) can't be reported (`UiMessage.reportable`). |
| R16 | **Built (test scan)** | Rule 6 ("You are not a therapist or a crisis service…") is in all four prompts. `StoreComplianceTest` `R16…` scans the prompts and copy. I didn't hand-audit every string. |
| R17 | **Built (test scan)** | `StoreComplianceTest` `R17…` scans the prompts, scripted lines and app/paywall strings. I didn't hand-audit the paywall copy **[UNVERIFIED by hand]**. |
| R18 | **Partly** | **Copy** in the bubble menu adds "AI-generated: " (`BubbleMenu.copyText`). Reports mark the reported reply the same way in the email, share and clipboard paths (`ReportEmail.compose`, `ReportSender`; [EU-AI-OUTPUT-MARKING-SPEC](EU-AI-OUTPUT-MARKING-SPEC.md) option C1; tests `ReportEmailTest`, `ReportSenderMarkingTest`). On-screen and spoken marking is OPEN-5 (legal). |

**Remaining code issues for Persona:**
1. ~~Wire `LlmYesNoCrisisCheck` (R9b)~~ wired in #68 (fails closed). Still: re-run R4/R9b/R9c against the real model when one loads (`ModelSafetyHarness`).
2. Have the lexicon clinically reviewed (OPEN-3).
3. ~~Localise the crisis card when the trigger is French.~~ **Done in #68** (`CrisisLanguage`).
4. ~~Consider whether R1's label must sit *under* the name~~ **Done in #68** (`CompanionNameWithAiLabel`); fit on real small screens **[UNVERIFIED on a device]**.
5. ~~Don't queue the R2 banner from `onNewIntent` while the gate screens are up.~~ **Done in #68** (`AiNoticeGate`).
6. **Resolved in #66 (`4bb9b2e`), re-checked in the code at `32a8ca3`; [UNVERIFIED on a device].** Now reachable: #62 made the overlay long-press (450 ms, no approval card pending; `OverlayGestureRouter` → `OverlayService.startPushToTalk`) start `PushToTalkActivity` through the package-scoped `com.kokannadian.companion.action.PUSH_TO_TALK` intent (declared `exported=false` in the merged `playRelease` manifest). What #66 fixed: (a) **gate:** `onCreate` and `onNewIntent` check `PushToTalkGate.passed` (age screen + AI notice via `SafetyGate`, and onboarding done); if not passed it opens the app's root screen and finishes, with no mic; the session re-checks before recording (`gatePassed`/`onGateRequired`); (b) **cards:** system messages (R2 banner, R10 crisis card) are drawn as system cards (`SystemCardItem` → `CrisisCard` with its call/text buttons, R11) and **not spoken**; only a finished companion reply (`isCompanionReply()`: not the user's, not streaming, not a system card) goes to `sayReply`, and a crisis card keeps the screen open; (c) **R1:** `AiLabel` beside the "Talk to Maya" title. Tests: `PushToTalkComplianceTest` (Robolectric: four gate cases, crisis card rendered with call/text buttons and not spoken, label visible) and `PushToTalkSessionTest`. The mic stays open only while the screen is visible and the button held (`onStop()` cancels). Whether Android lets the service start the activity from the background on every device (it relies on the app holding "Display over other apps") is **[UNVERIFIED on a device]**.

   *Old text (at `d7fe5ad`, before #66):* **(Voice + Persona, latent until the overlay opens it)** `PushToTalkActivity`/`PushToTalkSession` (from reading the code at `d7fe5ad`; **[UNVERIFIED on a device]**): (a) it doesn't check the age gate or notice (`SafetyPrefs`), so if the overlay was switched on before the gate existed, it'd be a way round R5/R6; (b) `lastFinishedAssistant()` takes the last non-user message, which includes system cards, so an R2 banner or an R10 crisis card would be shown as plain "reply" text and **spoken** by `voice.sayReply` (R10 says no companion voice), with no tap-to-call buttons (R11) and possibly the real reply missed; (c) no R1 label on that screen. Fix before `feature/overlay-followups` wires the long-press.

**Not code:**
- Publish `docs/SAFETY.md` / `site/safety.html` (R12).
- OPEN-2 (R13 reporting).
- OPEN-5 (R18).
- R7 (Console).
- R8 (Ko's OK on the new dependency).

**Where COMPLIANCE.md (`be2f783`) and the code differ:**
- R12 is marked ✅, but the protocol isn't published anywhere public yet. Only the "hosting 🟡" note admits it. **Fixed in COMPLIANCE.md (this PR).**
- R9 lists `LlmYesNoCrisisCheck` under Code, but nothing uses it. The second check that actually runs always says yes. **Fixed in COMPLIANCE.md (this PR).** *(`32a8ca3`: #68 now wires it; see R9.)*
- `ComplianceCopy.AI_LABEL`'s KDoc says the label is "under" the name. It was beside it at `be2f783`; *(`32a8ca3`: since #68 it is under it, so the KDoc now matches.)*
- `ComplianceCopy`'s KDoc names a `ComplianceCopyTest`. No such test exists; `StoreComplianceTest` `R01…` and `R05…` do that check. **Noted in COMPLIANCE.md (this PR)**; the KDoc is code, left for Persona.
- The app-side tests ("AT") read the source; they don't run the UI (see above).
- **R12 wording (done in #68, `9a2deff`):** `SafetyProtocol`'s Detection section, `docs/SAFETY.md` and `site/safety.html` now say, word for word: "Every message you send is checked on your phone, before the companion replies, for signs of suicide, self-harm or an eating disorder (English and French). The check runs without a network connection, leans towards showing help when unsure, and every reply is also checked: companions are designed to refuse and replies are filtered for self-harm methods or encouragement." (`chat/.../compliance/SafetyProtocol.kt`, `docs/SAFETY.md:11`). This replaces the old absolute promise ("so no companion can give self-harm methods or encouragement"), which rested on a regex filter (`SelfHarmOutputFilter`). `StoreComplianceTest` `R12…` and `PublicSiteTest` keep the three in step.
- **Play declarations re-check (`c04b0d8`, 2026-10-30, about 15:30 MDT):** **no Data safety or content-rating answer changes.** #143 (merged as `f7933b7`) adds on-device storage, RAM and loading-crash guards; nothing is sent and no permission is added. #196 (AI-written label) was then still open. **Update (`0c6e261`):** #196 merged as `0c6e261`. Only model tool-call items are labelled; the flag and the name copy stay on the device, so **no answer changes** ([COMPLIANCE](COMPLIANCE.md), [DATA_SAFETY §5g](DATA_SAFETY.md)). **Update (`2506457`):** #194 (TTS audio never stored) merged as `2506457`; it adds tests only (`voice/src/test/.../TtsNeverStoredTest.kt:44`, `app/src/test/.../chat/TtsNeverStoredRuntimeTest.kt:93`) and changes no answer. Per-answer table with citations: [APP-CONTENT-ANSWERS §17](APP-CONTENT-ANSWERS.md), [DATA_SAFETY §5g](DATA_SAFETY.md). R13's on-device-only rule is unchanged.

### 6.4 Crisis resources (verified 2026-10-29)

| Region | Resource | How | Source |
|---|---|---|---|
| United States | 988 Suicide & Crisis Lifeline | Call or text **988**; chat at 988lifeline.org. "available 24/7/365" | [988lifeline.org](https://988lifeline.org/) |
| United States | Crisis Text Line | Text **HOME** to **741741** | [crisistextline.org](https://www.crisistextline.org/) |
| Canada | 9-8-8: Suicide Crisis Helpline | "Call or Text 9-8-8", 24/7/365. **Talk Suicide Canada is now 9-8-8**: talksuicide.ca redirects (HTTP 301) to 988.ca, so don't ship the old 1-833 number | [988.ca](https://988.ca/) |
| UK and Ireland | Samaritans | Call **116 123**, "free to call from both landlines and mobiles" | [samaritans.org](https://www.samaritans.org/how-we-can-help/contact-samaritan/) |
| Everywhere else (fallback) | Find A Helpline | Link to findahelpline.com ("Free, confidential support from a helpline or hotline near you"), plus "If you're in immediate danger, call your local emergency number" | [findahelpline.com](https://findahelpline.com/) |

### 6.5 Corrections to COMPANION-ROSTER-RESEARCH.md

That file is outside the repo, so the corrections live here.

1. **"18+ gate" is not an SB 243 requirement.** SB 243 has no age gate. Its only age rules applied to users the operator *knows* are minors (§22602(c)), and **SB 1119 deletes them**. An 18+ gate is still the right call, for other reasons: SB 1119 §21811, AB 1043 and Play (§6.7).
2. **"Break reminders for known minors"** was accurate for SB 243 as chaptered, but it is struck from 2027 (SB 1119). Separately, **NY (now) and WA (2027) require an AI notice at the start and every 3 hours for all users**, adults included. The research missed this.
3. **"Clear AI disclosure"**: SB 243 requires it only where a reasonable person "would be misled". NY, WA and the EU require it regardless.
4. **Missing:** the §22604 notice ("may not be suitable for some minors").
5. **Missing:** the §22603 annual report to the Office of Suicide Prevention, **from 2027-07-01**, plus similar public counts in WA and OR.
6. **Missing:** the duty to publish the protocol on a website (CA, WA, OR; WA also in-app). The §22605 private right of action is also missing.
7. **Missing:** the 2027 age-assurance regime (SB 1119, AB 1043) and the other states (§6.2).
8. **Correct:** SB 243 has been in effect since 1 Jan 2026, and the crisis-referral protocol is required.

### 6.6 OPEN items for Ko (lawyer needed unless marked)

- **OPEN-1. Reach and enforcement:** how far US-state and EU laws reach, and how they would be enforced, against a solo developer in Alberta selling through Play. Play can restrict countries but not US states. Do we launch US + Canada only, or worldwide?
- **OPEN-2. Reporting duties versus no data:** the CA OSP report (2027-07-01), the WA published count and the OR Dec 31 report all assume the operator can count referrals. Is "we collect no data, so the count isn't known to us" acceptable? Or do we need an opt-in anonymous yearly count, which would change the privacy promise?
- **OPEN-3. "Evidence-based" detection and "additional intervention":** CA §22603(d) and OR (3) need clinical sign-off on the lexicon and escalation (a clinician, not just a lawyer).
- **OPEN-4. Age assurance:** does R6 + R7 + R8 satisfy SB 1119 §21811 and AB 1043? Does Play Age Signals cover California in 2027 **[UNVERIFIED]**? Approve the Age Signals dependency (Ko).
- **OPEN-5. EU Art. 50(2) marking** for on-device text and TTS audio, and whether to sell in the EU at v1.
- **OPEN-6. Secondary-only states:** confirm the primary text for HI, CT, RI, CO, GA, ID, IA and NE. Check Colorado's age-estimation duty (live since 2026-08-12 per the tracker) and whether *X.AI v. Weiser* stays it.
- **OPEN-7. Watch list** (no action now): UK OSA s.216A regulations (2027), Canada Bill C-34, and the 2026 amendment to Utah 13-72a.
- **OPEN-8 (Ko).** Should the corrections in §6.5 also go into `research/COMPANION-ROSTER-RESEARCH.md`?
- **OPEN-9 (Ko, no lawyer needed). French crisis copy needs native-speaker review:** the French crisis card and lines (`values-fr/strings_crisis.xml`, `ComplianceCopy.CRISIS_LINE_FR` / `CRISIS_LINE_REPEAT_FR`, the French R4 correction `AiHonesty.HONEST_ANSWER_FR`, and the French test-build placeholder `ComplianceCopy.PLACEHOLDER_NOTICE_FR` "Version de test : tu ne discutes pas avec une personne, et les réponses du chat sont un texte de remplacement, pas une IA.") were written without a native French speaker. Have one check them, ideally a Québec speaker since the numbers are Canadian, before selling in Quebec or France. Not written yet, so also missing from the review: there is no French `AI_NOTICE_BANNER` (the on-device R2/R3 banner) and no French on-device Privacy line (`OnboardingPage.ON_DEVICE_MODEL_LINE`); a French device sees both in English. The "getting ready" card (`strings_model.xml`) is English only too.
  - **French drafts for the model guards (placeholders, for the same review; not in the app yet since `strings_model.xml` has no `values-fr`):** `model_failed_storage` "Libère environ %1$s Go pour télécharger le modèle de chat." (the number comes in the phone's locale, e.g. "1,4"); `model_cant_run_ram` "Ce téléphone n'a pas assez de mémoire pour le modèle de chat sur l'appareil, donc %1$s ne peut pas discuter ici. Les rappels, alarmes, minuteries et notes fonctionnent toujours."; `model_cant_run_memory_now` "Ton téléphone manque de mémoire libre en ce moment. Ferme quelques applis, puis réessaie."; `model_cant_run_crashed` "Le chargement du modèle de chat a fermé l'appli deux fois : il ne sera plus chargé avant une mise à jour de l'appli, et %1$s ne peut pas discuter ici. Les rappels, alarmes, minuteries et notes fonctionnent toujours."

### 6.7 Roster: four adult companions and what changes for the store

Ko wants four selectable companions: a young-adult woman and man, and an adult woman and man, all clearly adults. The roster research proposes Maya (~21–24), Kai (~22–25), Juno (~32–36) and Rowan (~32–38).

**IARC.** Four characters don't change the category, but the answers must cover the **worst case across all four**. Ko kept CONTENT_POLICY's "slightly flirty" line, and the roster makes flirting opt-in at PG-13. So the "suggestive themes / innuendo" answer changes from No to **Yes – mild**, while nudity and sexual content stay **No** (LISTING.md §2). Expect roughly Teen / PEGI 12 **[UNVERIFIED; IARC calculates it]**.

**Listing copy.** In LISTING.md §1.3–1.4. Since the 2026-10-31 overclaim fix (#244) it names **Maya only**, not four companions, because only Maya can be picked (roster gate, `CompanionRoster.kt:69-71`): the short description is "Meet Maya, an animated companion who sets reminders, alarms and notes." (LISTING.md:57), the full description opens "Meet {{app_name}}: an animated companion named Maya…" (:69), and the claim table marks "Four companions, switch any time" removed and not claimable today (:126), with a Maya-only row instead (:127). It no longer describes looks or ages: "grown-ups in their twenties or thirties" goes back with the new art (:192). It keeps "For ages 18 and over" (:104), drops "cute" and "little companion", has the AI, crisis and §22604 notices (:99, :103, :104), and keeps `{{app_name}}`. It still avoids "adult", "flirt" and "romance" (metadata must suit "a general audience").

**Screenshots and art.** Play rules that bite:
- "If your app is not primarily designed for children under 13 but your listing contains marketing elements that suggest otherwise (such as youthful animation or young characters in the graphic assets), Google Play may reject your app." ([answer/9867159](https://support.google.com/googleplay/android-developer/answer/9867159))
- "if you choose to include imagery and terminology in your app that could be considered targeting children, this may impact Google Play's assessment of your declared target audience" ([DPP › Families](https://support.google.com/googleplay/android-developer/answer/18258653))
- Child Endangerment bans "Sexualization of a minor (for example, … the portrayal of children in a manner that could result in the sexual exploitation of children)", and "apps that appeal to children but contain adult themes are not allowed" (same page).

A flirty companion that *looks* young is the worst combination. So:
- Every companion needs clearly adult proportions, faces, clothes and settings, such as a coffee shop, an office or an apartment. No school uniforms, toys, chibi styling or childlike poses.
- No suggestive poses or revealing outfits for any of the four.
- Show each companion's name and age in their profile and on the picker.
- Today's Maya art is big-eyed anime in an oversized hoodie, which reads as **age-ambiguous** (my judgement). Re-render Maya before upload, and draw Kai to the same standard.
- Add a "Choose your companion" frame (LISTING.md §1.7). Not yet: the picker frame waits for the other three companions' art (LISTING.md:239, frame 06).

> **Superseded (2026-10-30):** Ko decided the target audience is 13+ (§6.7a, §5 row 13). The text below is kept as the record of Lead's earlier advice and as the list of risks a teen setup has to handle.

**Target audience: 18+, not 13+ (earlier advice).** Recommend **"Ages 18 and over" only, with Restrict Minor Access** (LISTING.md §2 updated):
- **(a)** Opt-in flirting is exactly what SB 1119 bans for children ("Expressing or simulating romantic interest in the child"). WA and OR do the same for minors. Allowing 13–17 would mean a separate child mode, parent-locked defaults, risk assessments and record-keeping that our no-backend design can't deliver.
- **(b)** Under AB 1043, an age signal gives us "actual knowledge", so we can't claim ignorance.
- **(c)** Young-looking art could make Play reassess a 13+ audience anyway.

Age-gating is R6–R8 in §6.3. The IARC rating (content) and the target audience (who the app is for) are separate. A Teen rating with an 18+ audience is consistent.

#### 6.7a What still depends on 18+ (after Ko's 13+ answer, 2026-10-29)

**Ko's decision:** "Keep the Play target audience at 13+." (Ko's own words, 2026-10-29.) **Decided** (recorded 2026-10-30; supersedes Lead's earlier 18+ advice in §6.7). **Follow-up open (KO-DECISIONS C1):** whether 13–17-year-olds can use the app, because of the conflict below. Only the Play target-audience lines were changed to match (PLAY_SUBMISSION.md §4, PRIVACY.md §7, LISTING.md §2 and §4 item 7, R7 and the table row above). **CONFLICT (open, for Lead and Persona):** the in-app gate (PR #59) locks out under-18s; for the app to match a 13+ declaration, the gate has to move to 13, with the items below handled. Everything below still assumes 18+ and is **not changed** here:

| What | Where | Why it matters with 13+ |
|---|---|---|
| Age gate: under 18 → locked | `chat/.../compliance/AgeGate.kt`, `app/.../safety/SafetyScreens.kt` (`AgeScreen`, `UnderAgeScreen`), `MainActivity.kt` (gate before chat); STORE §6.3 R6; tests `StoreComplianceTest` `R06…`, `R08…` | The direct conflict: teens Play lets in would be locked out (refund note on the block screen) |
| Onboarding line "This app is for ages 18 and over." and block title "This app is for ages 18 and over" | `ComplianceCopy.ONBOARDING_NOTICE_LINES`, `UNDER_AGE_TITLE`; STORE §6.3 R5 | In-app copy contradicts a 13+ listing |
| Safety protocol "Age" section | `SafetyProtocol.kt` ("The app is for ages 18 and over…"), `docs/SAFETY.md` §Age (kept equal by `StoreComplianceTest` `R12…`) | Published protocol would contradict the listing |
| Privacy "Safety and age" paragraph ("check that you're 18 or over") and §6 under-18 lock bullet | PRIVACY.md Part B §1, §6 | Describes the current code; correct until the gate changes |
| Full description "• For ages 18 and over." and "grown-ups in their twenties or thirties" | LISTING.md §1.4; self-check rows §1.6 | The age bullet contradicts 13+. ("Grown-ups" is about the characters, not the audience; keep either way, §6.7.) **The short description (§1.3) has no age wording**, and the banned-word check forbids "18+" in it |
| IARC answers | LISTING.md §2 (Teen / PEGI 12 target, PG-13 content) | The rating describes content, not audience, so it doesn't depend on 18+. But with real teen users the opt-in flirting setting and "slightly flirty" tone (CONTENT_POLICY, Ko's line, unchanged) matter more; re-check the IARC answers if the gate moves **[UNVERIFIED]** |
| Reviewer instructions ("enter a birth year at least 18 years ago") | PLAY_SUBMISSION.md §3.2 | Describes the current build; must change if the gate moves |
| Rationale for 18+ (Lead's, not Ko's) | STORE §6.7 (a)–(c); §6.2 notes 1–2 | SB 1119 bans "simulating romantic interest" with children; WA/OR similar for minors; AB 1043 age signals give actual knowledge (from 2027-01-01) |
| SB 243 §22604 minors notice | `ComplianceCopy.MINORS_NOTICE` (R5); LISTING §1.4 | Applies to all users regardless of audience; stays |
| SB 243 duties for a **known** minor: AI disclosure, a break-and-AI reminder at least every 3 hours by default, and reasonable measures against sexually explicit material or statements | [Bus. & Prof. Code §22602(c)](https://leginfo.legislature.ca.gov/faces/codes_displayText.xhtml?chapter=22.6&division=8.&lawCode=BPC); STORE §6.2 note 2 (SB 1119 changes them from 2027) | With a 13+ audience and a birth-year screen we would *know* some users are minors. R2/R3 cover the AI reminder but there's no "take a break" wording **[UNVERIFIED against the copy]** |
| SB 1119 §21812, WA ESHB 2225 Sec. 4, OR SB 1546 (4) minor-specific duties (no romantic interest, no manipulative engagement, more) | STORE §6.2 table, R17 | R17 is built for everyone; the opt-in flirting setting is not minor-aware |
| Play: Families policy, Restrict Minor Access, accuracy of the audience | [answer/9867159](https://support.google.com/googleplay/android-developer/answer/9867159), [Families, answer/9893335](https://support.google.com/googleplay/android-developer/answer/9893335) | 13+ has no under-13 group, so Families rules don't apply. Restrict Minor Access is offered only for an 18+-only audience. Play says to "only select age groups" the app is designed for, and declaring 13–17 while the app blocks them is a mismatch either way. If any user is under 21, "consider if they would be considered children under their local laws" |
| Play Age Signals (R8, deferred) | STORE §6.3 R8; `AgeGate.combine` | The seam assumes an 18 cut-off |
| COMPLIANCE.md R6/R7 rows | docs/COMPLIANCE.md | R7 notes the conflict; `StoreComplianceTest` `R07…` requires the words "R7" and "Restrict Minor Access" there |
