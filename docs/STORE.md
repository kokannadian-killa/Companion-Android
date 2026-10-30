# STORE.md: store, price and name decision brief

Status: **draft for Ko to decide.** Nothing has been signed up for, paid or published.
Research date: 2026-10-29. Every fee, price and policy line has a source link. **[UNVERIFIED]** marks anything we couldn't confirm from a primary source.
None of this is legal advice. Run a proper trademark clearance before you commit to a name.

**Short version (recommendations)**
- **Name:** **Rascalette** (backups Glintkin, Fizzimp). It's the cleanest of 21 coined names screened in §2.2. Mellowby and Wispwell are dropped (§2.1). This is not legal clearance.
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
| **AccessibilityService for automation** (Maya taps through other apps) | **Likely rejection** for what Ko wants. Any use of the API needs a declaration form. | The policy says the API "cannot be requested for … an app that autonomously initiates, plans, and executes actions or decisions". Deterministic, rule-based automation is still allowed. Only apps whose primary purpose is disability support may set `isAccessibilityTool=true`, and "assistants" and "automation tools" are named as **not** qualifying. A non-tool app must file the Play Console Accessibility declaration (with a video), describe the use in its listing, and show a **separate** in-app prominent disclosure with affirmative consent. An LLM choosing which taps to make is planning, so it falls under the ban. We found nothing saying per-step user approval makes it compliant [UNVERIFIED]. | [AccessibilityService API help](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en), [Permissions & APIs policy](https://support.google.com/googleplay/android-developer/answer/16558241?hl=en) |
| **`REQUEST_INSTALL_PACKAGES`** (installing APKs) | **Likely rejection.** Installing other apps isn't a permitted use for a companion app. | The permission is for apps whose *core* purpose is sending/receiving packages: browsers/search, communication with attachments, file managers, enterprise, backup/restore, device migration and wearable companions. No self-updates or bundled APKs, and installs must be user-initiated. It needs a Permissions Declaration Form. | [REQUEST_INSTALL_PACKAGES help](https://support.google.com/googleplay/android-developer/answer/12085295?hl=en), [Permissions & APIs policy](https://support.google.com/googleplay/android-developer/answer/16558241?hl=en) |
| **Downloading models and assets** (GGUF weights, voices, art) | **Allowed** as data. Native code is **not** allowed. | Device and Network Abuse: an app "may not download executable code (such as dex, JAR, .so files) from a source other than Google Play". GGUF weights are data, so `ModelDownloader` is fine. The llama.cpp `.so` must ship inside the AAB. | [Device and Network Abuse](https://support.google.com/googleplay/android-developer/answer/16559646?hl=en) |
| **Foreground service (Android 14+)** to keep Maya alive | **Needs a declaration form.** Every FGS type is declared on Play Console › App content with a description and a demo video. | From Android 14 each FGS needs a manifest type plus the matching permission. `specialUse` "covers any valid foreground service use cases that aren't covered by the other … types". It needs `FOREGROUND_SERVICE_SPECIAL_USE` and a `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` explanation, which Play reviews. The policy allows an FGS only if it "runs only for as long as necessary", can be stopped by the user, and is user-initiated or user-perceptible. An overlay that stays on permanently pushes against that rule, so expect review friction [risk judgment]. Use the `microphone` type only while push-to-talk is active. | [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types), [Play FGS requirements](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en), [Device and Network Abuse › FGS](https://support.google.com/googleplay/android-developer/answer/9888379?hl=en) |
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
| **Glintkin**: bright ("glint") + small kin | `wordmark:Glintkin` **0**; `*Glintkin*` **0**; `glintk*` + IC 9/42 **0** | `Glintkin` **0**; `glintk*` **0** | **0 results** | glintkin.com **registered 2026-09-12** (status active); glintkin.app **404 (no record)** | **Low–medium.** No identical or stem marks. GLINT is live in 9/42 (GLINT Inc. and VIVA GLINT, Microsoft; CA GLINT 1827016 / 1695908, owners not checked), in HR/analytics software, not companions. The .com is taken, so use the .app or a longer .com |
| **Fizzimp**: bright and fizzy + a tiny horned imp | `wordmark:Fizzimp` **0**; `*Fizzimp*` **0**; `fizzi*` + IC 9/42: 1 live, FIZZIO (SN 99234015, IC 9/41) | `Fizzimp` **0**; `fizzi*`: Nice 9/42 hits are all abandoned/expunged | 29 results, **none** contains the name. Nearest: "Fizzmo", "Flizz" | fizzimp.com **404 (no record)**; fizzimp.app **404 (no record)** | **Medium.** The coined word is clear and both domains look free. But FIZZ is a strong live mark in 9/42 for **Fizz Social Corp** (a social app, US SNs 97175611 / 98353568 / 99925542 / 99174143) and **Vidéotron** (US 88152563 / 88152605; CA FIZZ 1893390 / 2193071 registered), a Canadian telecom brand. That's a real confusion argument in Canada |

**Recommendation:** shortlist **Rascalette**, then **Glintkin**, then **Fizzimp**. Have a trademark agent run a full search on the chosen one in Canada and the US before the `applicationId`, the art re-render and any domain purchase. Not yet checked for any of them: EUIPO/UK/WIPO, common-law use, social handles, and meaning in other languages.

---

## 3. Price model (pick one)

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

- **Play (recommended):** Play Billing one-time product `full_unlock`.
  - The app queries purchases through the Play Billing Library and caches the entitlement locally, so it keeps working offline.
  - Google recommends backend verification of the `purchaseToken` ([Billing security](https://developer.android.com/google/play/billing/security)). We have no backend, so client-side checks are an **accepted piracy risk** for v1.
  - Play Integrity's `appLicensingVerdict` (LICENSED/UNLICENSED) would also need a server to decode tokens ([verdicts](https://developer.android.com/google/play/integrity/verdicts)), so it's not used in v1.
- **Gumroad:** an online check through `POST api.gumroad.com/v2/licenses/verify` with `product_id` + `license_key`. No secret key is needed, which keeps secrets out of the APK. Check the `refunded`/disputed fields ([license keys](https://gumroad.com/help/article/76-license-keys)). Activate once, cache, then run offline. **The licence key leaves the phone**, so the privacy policy must say so.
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
| 6 | **App name** | **Rascalette** (then Glintkin, then Fizzimp), from the §2.2 knockout screen. Mellowby and Wispwell are dropped (§2.1). Next: a professional CA/US clearance, then set the final `applicationId` and re-render the Play art. Buy no domain until it's cleared |
| 7 | **Price model** | **Free + trial → US$9.99 one-time unlock** |
| 8 | **Trial size** | 3 days or ~50 messages, full features |
| 8a | **Trial start (OPEN for Ko)**: when should the 3 days start? | **Open.** Today the trial starts at **first launch**, during onboarding: `MainActivity` registers the licensing `resumeObserver`, and the first `ON_RESUME` calls `checkpoint()`, which sets `startWallMillis` (`TrialAccounting.advance`). It does **not** wait for the first message. Choose: keep first launch, or start at the first message sent. Decide together with row 8 |
| 8b | **Piper voices outside the US (OPEN for Ko)**: Kristin, LJSpeech and Cori (PR #37) are public domain **in the US**, but LibriVox says its recordings are *"public domain in the USA, but not necessarily in other countries"* ([librivox.org/pages/public-domain](https://librivox.org/pages/public-domain/)). Kristin and Cori are trained on LibriVox. LJ Speech says *"public domain in the US (and most likely other countries as well)"* ([keithito.com/LJ-Speech-Dataset](https://keithito.com/LJ-Speech-Dataset/)). The model cards and the trainer's page ([brycebeattie.com/files/tts](https://brycebeattie.com/files/tts/)) say "License: public domain". So status **outside the US is [UNVERIFIED]**, which is a risk if the paid app sells internationally (PRIVACY.md A.7) | **Open.** Options: (a) sell **US-only** at first; (b) get **legal advice** on international use; (c) swap in voices with an explicit **worldwide licence** (e.g. CC0 or CC-BY; none identified yet). Companion Lead will raise this with Ko alongside the narrator-voice question |
| 9 | **Store** | **Google Play** first; Gumroad later if people ask |
| 10 | **Play account type:** personal (12-tester closed test) or organization | Personal is fine. Line up 12 testers now so the 14 days can start early |
| 11 | **Rating target** | Teen / PG-13, as CONTENT_POLICY says. Confirm with the IARC questionnaire |
| 12 | **Accept the client-side piracy risk** (no backend licence server) | **Accept it for v1.** Revisit if piracy shows up |
