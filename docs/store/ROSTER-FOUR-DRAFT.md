# Roster-four store draft (2026-11-21)

Status: **draft only**. Nothing in this file has been entered in Play Console, uploaded, published or merged as live listing text. Do not treat character names as final. Read against `origin/main` @ `63adaca8` on 2026-11-21 (America/Edmonton), after #420 (DATA_SAFETY native-log line only). The listing, screenshots and Maya-only cites below were first read at `1e2c0427` and re-checked after the fast-forward.

This draft is for Companion Lead. It prepares store, screenshot and docs updates for a four-companion roster after the GUI matches the selected companion. It does not ship those updates.

**Do not upload or paste any four-companion claim until all of these are true:**

1. All four companions are selectable in the uploaded build, each with approved art of its own (today the roster gate leaves only Maya selectable: `CompanionRoster.kt:7-8`, `:29`, `:69-71`; [K9](../qa/KNOWN-ISSUES.md#k9); [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):18). Four selectable adult companions is already decided ([KO-DECISIONS §4](../KO-DECISIONS.md#4-already-decided-for-reference); [STORE §6.7](../STORE.md#67-roster-four-adult-companions-and-what-changes-for-the-store):475).
2. If the paste names companions, Ko has confirmed those names ([KO-DECISIONS P3](../KO-DECISIONS.md#2-before-production-19-items):138). This draft uses placeholders.
3. Companion Lead has opened the separate ticket for published Play short/full text, after Ko answers, and has okayed the paste.
4. Art has replaced the Maya-only upload graphics listed in [§5](#5-screenshot-and-asset-follow-ups-art-not-implemented). Android / Art own the GUI, sprites and retakes; Store does not implement them.

Claiming four companions before that would repeat the 2026-10-31 overclaim that #244 removed ([LISTING.md](../LISTING.md):62, :126; [STORE.md](../STORE.md):479).

---

## 0. Three buckets

| Bucket | What | This PR |
|---|---|---|
| **(a) In-repo docs** | STORE, PRIVACY, DATA_SAFETY, SUPPORT-FAQ, site, tester invite, captions/alt inventories, this file, and other repo docs. These can change in a later Store docs ticket after Lead okays it. | This PR adds only this draft. It does not edit those files. |
| **(b) Published Play short/full listing text** | [LISTING.md §1.3–1.4](../LISTING.md#13-short-description-limit-80) and [fr/LISTING.md](../fr/LISTING.md) short/full blocks (and closed-test "What's new" if that text is also on Play). Lead's standing order: a **separate ticket** only after Ko answers and Lead okays it. | Proposed wording lives here only. The listing files are unchanged. |
| **(c) GUI / code / Art** | Picker, overlay, onboarding, in-app strings, sprites, icon, feature graphic, screenshot retakes, version footer. | Out of scope. Listed as follow-ups. No application code, no new art, no `compose.py` run. |

Not touched, per standing orders: `docs/REQUIREMENTS-TRACE.md`, `docs/qa/RELEASE-NOTES-NEXT.md` (QA owns it), and application code.

---

## 1. Names on file (all listing names stay pending Ko)

Do not invent names. Do not treat any name as final in paste-ready copy.

| Slot | In-repo default / placeholder | Status in docs and code | Recommendation already on file |
|---|---|---|---|
| Default companion (`maya`) | Maya | [PICKER-COPY.md](../PICKER-COPY.md):20 says "Maya is Ko's pick and the default." `CompanionRoster.kt:5` and `:23` keep Maya as the default; `:5` says default names **other than Maya** are TODO for Ko to confirm. | No separate open P3 row for Maya. This draft still does not treat the listing name as locked. |
| `adult_woman` | Juno | `TODO(Ko): confirm the default name` at `CompanionRoster.kt:33`. Same in [PERSONAS.md](../PERSONAS.md):12 and [PICKER-COPY.md](../PICKER-COPY.md):16 ("placeholder"). | [KO-DECISIONS P3](../KO-DECISIONS.md#2-before-production-19-items):138: pick one of **Juno / Clara / Nadia**. The first is in the code today. **Pending Ko.** |
| `young_man` | Kai | `TODO(Ko)` at `CompanionRoster.kt:42`; [PERSONAS.md](../PERSONAS.md):13. | P3: **Kai / Theo / Leo**. **Pending Ko.** |
| `adult_man` | Rowan | `TODO(Ko)` at `CompanionRoster.kt:51`; [PERSONAS.md](../PERSONAS.md):14. | P3: **Rowan / Elias / Marcus**. **Pending Ko.** |

Roster sheet v2 (art for the other three, and a Maya v2) is **not on this branch**. [ASSETS.md](../../ASSETS.md):5, :57, :61 and [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):18: it stays staged (draft PR #253 / `feature/companions-roster`) until Ko approves roster sheet v2 in Ko's own words. **no recommendation on file** for approving or rejecting that sheet.

Picker card lines and listing blurbs already exist, pronoun-free, in [PICKER-COPY.md](../PICKER-COPY.md):15-18. Those blurbs may be reused once the names are confirmed. Do not bring back the old Juno/Kai lines at :36-37 (one used a pronoun; one was gendered).

---

## 2. Audit hits (today's wording, with file:line)

Hits below are Maya-only or single-character store/docs copy, or screenshot text that shows one character. QA run logs are omitted (they record tests, they are not store copy).

### 2.1 Play listing, English (`docs/LISTING.md`) — bucket (b)

| Location | Today's wording (2026-11-21, `63adaca8`) |
|---|---|
| :57 (short description, 70 / 80) | `Meet Maya, an animated companion who sets reminders, alarms and notes.` |
| :62 (rationale) | `"Choose one of four animated companions…" became "Meet Maya…": only Maya can be picked` |
| :69 (full description, first paragraph) | `Meet {{app_name}}: an animated companion named Maya who lives on your own phone and helps with the small stuff in your day. Maya is bright and playful: teases you, then cheers you on.` |
| :126 (claim table) | Four-companions claim **Removed** 2026-10-31; "§1.3/§1.4 now name Maya only" |
| :127 | "Maya, an animated companion; bright and playful…" marked **True today**; "Maya is the default and the only companion that can be picked" |
| :160 (§1.4a, not in the copy) | `"two women and two men… Each has small horns…"` parked because "Only Maya has art; Juno, Kai and Rowan use Maya's sprites" |
| :192 | "the 2026-10-30 copy no longer describes looks or ages, because only Maya has art" |
| :214 (§1.7) | "Maya is the only companion in any frame (Maya's art is the only art that ships)." |
| :218 frame 01 description | "Home screen: Maya on the bottom edge (opt-in overlay)…" Caption itself is generic: **Your companion, right on your phone** |
| :221 frame 04 | Onboarding `"Hi, I'm Maya!"` … caption **Meet Maya and say hi** |
| :238 | "Today's Maya art (big-eyed anime style, oversized hoodie) is **age-ambiguous**." |
| :239 | "Rotating companions across frames, and a picker frame, wait for their art (frame 06, `later/`)." |
| :261, :262 (What's new, placeholder build) | "Maya repeats what you said…"; "Maya on your home screen" |
| :277, :278 (What's new, native build) | "download of Maya's chat model"; "Maya can't reply until the model is downloaded"; "Maya on your home screen" |
| :394 item 8 | "Four-companion copy and screenshots: approve the new short/full description…" |

The rest of the full description (:71-113) already says "your companion" and does not name Maya. IARC answers at :331 already tell reviewers to rate the worst case across all four.

`docs/LISTING.md`:3 still says this listing is a **draft** and that nothing has been entered in Play Console. Even so, Lead's standing order treats the short/full lines as published-listing text: change them only in the separate ticket (bucket (b)).

### 2.2 Play listing, French (`docs/fr/LISTING.md`) — bucket (b)

| Location | Today's wording |
|---|---|
| :37 (short, 69 / 80) | `Voici Maya, votre compagnon animé qui gère rappels, alarmes et notes.` |
| :43 (variant, 79 / 80) | `Maya, un compagnon animé pour régler vos rappels, alarmes, minuteries et notes.` |
| :49 (full, first paragraph) | `Voici {{app_name}} : Maya, votre compagnon animé, qui vit sur votre cellulaire et vous aide avec les petites choses de la journée. Le style de Maya : de la vivacité et de l'espièglerie. Maya vous taquine, puis vous encourage.` (the file uses typography spaces on this line; see [KO-DECISIONS OPEN-9](../KO-DECISIONS.md):52) |
| :104 | "seule Maya a ses dessins" |
| :142-143, :152-153 (Nouveautés) | Maya named in the placeholder and native "What's new" drafts, including "modèle de Maya" / "Maya ne répond qu'une fois…" |
| :164 | Explains the 2026-10-31 fix: the short, the variant and the first sentence "nomment seulement Maya, le seul compagnon qui peut être choisi tant que Juno, Kai et Rowan n'ont pas leurs propres dessins" |

[fr/LISTING.md](../fr/LISTING.md):1 is still `[NEEDS NATIVE REVIEW]`. Any later change to a French listing line needs typography ([MODEL-SETUP-STRINGS typography](../fr/MODEL-SETUP-STRINGS.md#typographie)) and an OPEN-9 bullet in [KO-DECISIONS](../KO-DECISIONS.md) for each changed FR line. This PR does not change any FR file.

### 2.3 Captions, alt text and screenshot inventories — bucket (a) for the markdown; bucket (c) for the PNGs

| Location | Today's wording / what it shows |
|---|---|
| [CAPTIONS.md](../store-assets/screenshots/CAPTIONS.md):10 | Screen: "Maya on the bottom edge…". Caption (generic): `Your companion, right on your phone` |
| :13 frame 04 | Screen: `"Hi, I'm Maya!"` with Maya waving. Caption: **`Meet Maya and say hi`** |
| :15 frame 06 | **PARKED.** "slot 1 = Maya, slots 2-4 empty." Caption: `Meet your companions` |
| :21 | "only makes sense once more than one companion ships." |
| :26 | Chat-frame footers recorded as `Maya 0.0.1+a069eda · built 2026-11-17 10:23 UTC` |
| [ALT-TEXT.md](../store-assets/ALT-TEXT.md):5-6 | "Maya is the only companion shown." |
| :10 icon | `Maya, a cartoon companion with a lavender bob and small coral horns, smiling on a lavender-to-mint background.` |
| :11 feature graphic | `Maya in a mint hoodie smiles beside chat bubbles with a bell and a checkmark on a soft lavender background.` |
| :12-17 frames 01, 02, 03, 04, 05, 07 | Each alt names Maya. **:15 uses a pronoun:** "a notice that she is an AI companion" (user-facing Play alt text; companion copy should stay pronoun-free). |
| :18 frame 08 | Generic ("Settings page for safety…"); the **pixels** still name Maya (see §5). |
| [screenshots/README.md](../store-assets/screenshots/README.md):5-6, :15, :63, :67-75 | Templates and upload set: Maya only; 06 is "Maya in slot 1, slots 2-4 empty"; "only Maya (shipped art) appears." |
| :70 frame 04 | Caption "Meet Maya and say hi"; "Maya is the only selectable companion, so onboarding has no picker page" |
| :73 frame 08 | "since the roster gate its picker shows only Maya" |
| [later/README.md](../store-assets/screenshots/later/README.md):17-21 | `later/06-roster.png` "shows Maya in slot 1 and three empty silhouettes, so the plural caption overclaims while Maya is the only companion." |
| [LISTING.md §1.7](../LISTING.md#17-screenshot-captions-upload-set-0105-07-08):214-239 | Same upload set and Maya-only rule. |
| [ASSETS.md](../../ASSETS.md):5, :30, :40, :65 | "Shipping today: Maya only."; store screenshots "Maya only"; picker faces "Maya only since the 2026-10-30 roster gate." |
| [store-assets/AUDIT.md](../store-assets/AUDIT.md):72-87 | Horns on the icon and feature graphic; screenshot freshness; 06 parked. |

Visual check of the committed upload PNGs on 2026-11-21 (this tree):

- `docs/store-assets/hi-res-icon-512x512.png` and `feature-graphic-1024x500.png`: one character (lavender bob, coral horns, mint hoodie on the graphic). No other companion, no Lillith/Lily wordmark.
- `screenshots/final/01-chat.png`: that same character as the home-screen overlay and the notification face. Caption is generic.
- `final/02-reminder.png`, `final/05-dark.png`, `final/07-open-app.png`: chat header **Maya**, that character's full-body sprite, footer `Maya 0.0.1+a069eda · built 2026-11-17 10:23 UTC`. Captions are generic. On this tree, `@string/app_name` is `Companion` (`app/src/main/res/values/strings.xml:6`); the committed frames still show the older footer.
- `final/03-abilities.png`: Maya's portrait; caption generic. In-app line "Just ask in your own words." is a separate chat-native issue already noted in CAPTIONS.md:31, not a roster issue.
- `final/04-onboarding.png`: caption **Meet Maya and say hi**; in-app **Hi, I'm Maya!** and "If Maya ever says something off…".
- `final/08-safety.png`: caption generic, but visible settings copy includes "Maya checks every reply…" and "Long-press any of Maya's messages…".
- `screenshots/later/06-roster.png`: Maya in slot 1, empty silhouettes in 2-4, caption **Meet your companions**. Not for upload today.
- `later/01-chat-ai-replies.png`: parked old AI-chat mock; still a single-character frame, not for upload.

### 2.4 Other store and public docs — bucket (a)

| Location | Today's wording | Notes |
|---|---|---|
| [STORE.md](../STORE.md):12, :18, :25, :56-59, :72, :91, :295-297, :312 | Maya used as the overlay / default character throughout the brief. :91: "The character can still be called **Maya** inside any of these app names." :312 row 16: re-render Maya, draw Kai, add a four-companion picker frame. | Internal brief; later docs ticket. :91 is not a final-name decision for the other three. |
| [STORE.md](../STORE.md):475-491 (§6.7) | "The roster research proposes Maya (~21–24), Kai (~22–25), Juno (~32–36) and Rowan (~32–38)." Listing copy "names **Maya only**" since #244. Picker frame "waits for the other three companions' art." | Names here are research proposals, not Ko-confirmed listing names (P3 still open). |
| [SUPPORT-FAQ.md](../SUPPORT-FAQ.md) / [fr/SUPPORT-FAQ.md](../fr/SUPPORT-FAQ.md) | No user-facing Maya / Juno / Kai / Rowan / Lillith. Copy says "your companion". :183 is a code comment (`stopMaya()`), not FAQ answers. | Already roster-neutral. A later ticket can add a "Can I change companions?" answer once four are selectable. No recommendation on file for that FAQ line yet. |
| `site/index.html`, `support.html`, `privacy.html`, `safety.html` | No Maya, Juno, Kai, Rowan, Lillith or Lily. Generic "companion" / "companions". | Already roster-neutral. Re-check after any FAQ change (`build-site.py`). |
| [PRIVACY.md](../PRIVACY.md):88, :123, :164 | "Maya says so"; "Dropped once Maya offers to finish the request"; "Maya offers its Play Store page". | Describe current single-character behaviour. Later ticket: say "the companion" / the selected name. |
| [PRIVACY.md](../PRIVACY.md):227 | Quotes the in-app string `"{companion} never listens…"` and gives "Maya never listens…" as the example. | The pattern is already name-agnostic; the example can stay until more names are confirmed, or become "the selected companion". |
| [DATA_SAFETY.md](../DATA_SAFETY.md):203, :207 | `after they switch on "Show Maya on your home screen". It draws Maya's small window (and her bubble, …)`; :207 also "If nothing resolves she says \"Voice chat isn't ready yet\"" | Quotes today's switch label; uses "her" / "she". Later ticket: match the in-app `"Show {companion} on your home screen"` pattern and drop the pronouns. |
| [DATA_SAFETY.md](../DATA_SAFETY.md):209, :241 | Same "{companion}" example "Maya never listens…"; "so Maya can offer to finish it". | Same later-ticket wording. |
| [TESTER-INVITE.md](../TESTER-INVITE.md):40, :54, :56, :59 and FR :106, :108, :111 | "Show Maya on your home screen"; "You chat with Maya"; "Maya's replies"; "Maya on your home screen"; FR mirrors this. | Tester-facing. Later ticket, once the test build has four selectable companions. |
| [CLOSED-TEST-PLAN.md](../CLOSED-TEST-PLAN.md):77, :85, :111-114, :133 | "You chat with Maya… Her replies are made by software"; "notice that Maya is an AI"; "long-press Maya"; "Show Maya on your home screen". | Tester-facing, and :77 uses a pronoun. Later ticket. |
| [PLAY_SUBMISSION.md](../PLAY_SUBMISSION.md):166, :199-204, :212, :216, :280 | Demo-video script and declaration table: "Drag Maya onto the ×"; "Tapping her opens the chat"; "Stop Maya"; "long-press any reply from Maya". | Play submission docs, not the listing. Later ticket plus a retake of the FGS demo video (Android / Art) when the overlay follows the selected companion. |
| [PICKER-COPY.md](../PICKER-COPY.md):51-59 | "Today that's Maya only, so the picker is one plain card"; "no screenshot may show their cards or a four-card picker, and the listing may not say there are four companions to choose from" until art ships. | Remains correct until the gate opens. |
| [LOCKED-COMPANIONS.md](../LOCKED-COMPANIONS.md):6-7 | "Juno, Kai and Rowan are defined in the roster but locked… names are placeholders (`TODO(Ko)`). The picker went live with Maya only." | Stays accurate until P2 / K9 close. P19 (hidden / neutral line / tease) is a separate open Ko item ([KO-DECISIONS](../KO-DECISIONS.md):65). |
| [LAUNCH-READINESS.md](LAUNCH-READINESS.md):9-12, :63, :65 | Listing short/full marked Done (draft), Maya-only; roster sheet v2 and horns still Pending Ko, "no recommendation on file" for those two. | Update in a later ticket when bucket (b) and Art land. |
| [PRICING.md](../PRICING.md):50 | "Fits if reviews say Maya is clearly better than other offline apps." | Internal pricing brief; later ticket can say "the app" / "the companions". |
| [KO-OPEN-DECISIONS.md](../KO-OPEN-DECISIONS.md):18, :21 and [KO-DECISIONS.md](../KO-DECISIONS.md) P2/P3/P19, C15, C13 | Record the Maya-only gate, P3 names, horns-vs-Lillith question, and art work. | Decision log; do not rewrite Ko's open items in this PR. |

---

## 3. Lillith / Lily / Lilith in store copy

**No store listing, caption, alt text, FAQ or site page names Lillith, Lilith or Lily as this app's brand or as a companion.** Lillith is a separate desktop-avatar project and must not appear that way.

Hits that mention those names are exclusions, toolchain path guards, or test fixtures — not listing branding. Quoted:

- [STORE.md](../STORE.md):159 (app-name knockout screen, **NOT LEGAL CLEARANCE**): excluded stems include "anything that sounds or looks like Lilith/Lillith/Lily". Keep that exclusion when naming companions or the app.
- [store-assets/AUDIT.md](../store-assets/AUDIT.md):74-77: "The brief for this audit says to keep the branding apart from Lillith/DemonOS (no demons, horns, blood, neon)." This is about Maya's small coral horns on the icon, feature graphic, monochrome layer and notification icon, not a Lillith wordmark. [KO-OPEN-DECISIONS](../KO-OPEN-DECISIONS.md):21 (Maya horns, #314): **no recommendation on file** for whether the horns stay. That question stays with Lead / Ko; this draft does not settle it.
- [ASSETS.md](../../ASSETS.md):22, :65: "No Lillith-Desktop-Avatar assets are used"; "No Lillith/DemonOS assets are used anywhere."
- [ART_PROVENANCE.md](../ART_PROVENANCE.md):7 and [design/ART-LICENSES.md](../../design/ART-LICENSES.md):7: shipping art is not from Lillith-Desktop-Avatar.
- [VOICE.md](../VOICE.md):56: "No voice cloning of real people (including the Lillith voice) is used or planned."
- Toolchain scripts and [INSTALL.md](../INSTALL.md) mention `/workspace/lillith` only as a path that must not be used. Not store copy.
- `CompanionCopyTest.kt:81` uses `"Lily avatar"` as a renamed-Maya test string; `CompanionSettingsFirstRunTest.kt:118` uses `"lillith"` as an unknown id. Test fixtures, not store copy. Android / QA can rename those fixtures in a later code ticket if Lead wants zero accidental leaks in tests.

Proposed four-companion copy below uses none of those names and no lookalike coinages.

---

## 4. Proposed replacement copy (draft; not for Play until §0 preconditions)

Counts are `python3` `len()` on 2026-11-21. Limits: short 80, full 4,000 ([answer/9859152](https://support.google.com/googleplay/android-developer/answer/9859152), previously cited in LISTING.md:60, :116; not re-fetched for this draft).

Companion copy is pronoun-free. Named blurbs come from [PICKER-COPY.md](../PICKER-COPY.md):15-18, which already avoid the listing banned-word list (:71-84). Placeholders `{{name1}}`…`{{name4}}` are **not** for upload; replace them only after P3.

### 4.1 English short description — bucket (b)

Nameless option (does not wait on P3; still waits on four selectable companions and Lead's listing ticket):

```
Choose one of four animated companions who set reminders, alarms and notes.
```

**Count: 75 / 80.**

A named short can be written after Ko confirms P3; no named short is proposed here, because any names I filled in would be invented or treated as final.

### 4.2 English full description — bucket (b)

Replace only the first paragraph ([LISTING.md](../LISTING.md):69). Keep PRIVATE BY DESIGN through the contact lines (:71-113) unless the later listing ticket finds a new overclaim.

Nameless opening (same rule as the short):

```
Meet {{app_name}}: four animated companions who live on your own phone and help with the small stuff in your day. Choose one and switch any time. Each companion has its own style.
```

**Count of this opening: 179 characters.** Current opening is 183 characters (`python3` `len()` of LISTING.md:69). Net −4 before any new section. Current full text is 2850 / 4000 (LISTING.md:116, last counted after the 2026-10-31 home-screen line). Re-count the whole block in the listing ticket before paste.

Optional named section, **only after P3**, inserted after that opening (blurbs verbatim from PICKER-COPY.md:15-18):

```
YOUR COMPANIONS
• {{name1}}: A bright, playful AI companion who teases you, then cheers you on.
• {{name2}}: A warm, wry AI companion who helps turn a messy week into a plan.
• {{name3}}: An easygoing AI hype friend: loyal, goofy and in your corner.
• {{name4}}: A calm, steady AI companion who listens first, with a dry sense of humour.
```

In-repo placeholders today, **not final**: {{name1}} = Maya (default; PICKER-COPY.md:20), {{name2}} = Juno, {{name3}} = Kai, {{name4}} = Rowan (`CompanionRoster.kt:23`, `:33`, `:42`, `:51`). If Ko picks Clara, Theo, Elias or the other P3 options, only the name tokens change.

Do not put ages, horns, "two women and two men", or "grown-ups in their twenties or thirties" back into the paste until new approved art actually supports that claim ([LISTING.md](../LISTING.md):160, :192; [STORE.md](../STORE.md):479).

### 4.3 English "What's new" (closed test) — bucket (b) if used on Play

Replace "Maya's chat model" / "Maya can't reply" / "Maya on your home screen" / "Maya repeats" with generic companion wording, for example:

- Placeholder build: `For ordinary messages, the companion repeats what you said with a fixed note.`
- Native build: `Chat needs a one-time download of the chat model (about 1.1 GB, from Hugging Face), started only when you tap Download. … the companion can't reply until the model is downloaded and loaded…`
- Test list: `the home-screen companion (off until you turn it on)` instead of "Maya on your home screen".

Re-count to 500 characters in the listing ticket. Do not use these notes to promise four companions in a build that still gates the roster.

### 4.4 French short and full — bucket (b); OPEN-9 when applied

Typography to apply on the real FR lines, when that ticket edits `docs/fr/LISTING.md`: U+00A0 before `:` and `%`; U+202F before `?`, `!`, `;` and inside `« »` ([MODEL-SETUP-STRINGS typography](../fr/MODEL-SETUP-STRINGS.md#typographie)). Each changed FR line then gets an OPEN-9 bullet in [KO-DECISIONS](../KO-DECISIONS.md). Native review is already required ([fr/LISTING.md](../fr/LISTING.md):1).

Proposed short (68 / 80):

```
Voici quatre compagnons animés qui gèrent rappels, alarmes et notes.
```

Proposed variant (79 / 80):

```
Quatre compagnons animés pour régler vos rappels, alarmes, minuteries et notes.
```

Proposed opening (typography already in the colon after `{{app_name}}`; 215 characters):

```
Voici {{app_name}} : quatre compagnons animés qui vivent sur votre cellulaire et vous aident avec les petites choses de la journée. Choisissez-en un et changez quand vous voulez. Chaque compagnon a son propre style.
```

Named FR blurbs are **not** drafted as paste-ready here: [PICKER-COPY.md](../PICKER-COPY.md):66-67 says there is no French card line yet, and a French blurb "needs Store's draft and the native review". The later listing ticket should translate the four EN blurbs, apply typography, and add OPEN-9 bullets. Until then, a nameless FR opening is enough.

### 4.5 Caption and alt-text proposals — bucket (a) docs, bucket (c) pixels

Captions that can stay once frames are retaken (they do not name Maya): 01, 02, 03, 05, 07, 08.

Proposed caption changes:

| Frame | Current caption | Proposed (placeholder, ~40 character working limit) | Count |
|---|---|---|---|
| 04 | Meet Maya and say hi | Meet your companion and say hi | 30 |
| 04 (if the frame becomes the picker) | Meet Maya and say hi | Choose your companion | 21 |
| 06 (unpark only when all four slots have approved art and confirmed names) | Meet your companions | Meet your companions (unchanged; true only with four filled slots) | 20 |

Proposed alt-text direction (rewrites, still ≤ 140, no "image of", no app name, pronoun-free):

- Icon / feature graphic: describe the **default** companion's approved look, or a four-companion composition if Art makes one. Do not ship horn/age wording that conflicts with Ko's horns decision (#314) or with the age-ambiguous-art warning (STORE.md:490). Fill the name only after P3 / default-name confirmation.
- Frames 01-03, 05, 07: say "the companion" or the confirmed name of the character actually shown in that retake; drop "she".
- Frame 04: "Onboarding welcome page with the companion waving, a notice that this is an AI companion, and how to report a reply." (pronoun removed).
- Frame 06, when unparked: name all four only after P3, or describe "four companion cards" without unconfirmed names.
- Frame 08 can stay generic if Android first changes the visible "Maya checks…" / "Maya's messages" strings (bucket (c)).

---

## 5. Screenshot and asset follow-ups (Art, not implemented)

No new art was generated in this draft. Paths are from this tree @ `63adaca8`.

| Path | What it depicts today | What Art (and Android, where noted) would need |
|---|---|---|
| `docs/store-assets/hi-res-icon-512x512.png` (and `design/ic_launcher_play_512.png`, launcher foreground) | Maya only (lavender bob, coral horns) | Ko's call on whether the icon stays the default companion or becomes a brand mark; horn-free version only if Ko decides that (#314, no recommendation on file); then a retake. |
| `docs/store-assets/feature-graphic-1024x500.png` (and `design/play_feature_graphic_1024x500.png`) | Maya only, mint hoodie, chat/reminder glyphs | Optional four-companion or "selected companion" composition after approved art; same horns/rights caveats (P1, #314). AUDIT.md:82-83 already notes the face sits close to the icon. |
| `docs/store-assets/screenshots/final/01-chat.png` | Maya overlay + Maya notification face | Retake when the overlay sprite is the **selected** companion. Caption can stay. |
| `…/final/02-reminder.png`, `05-dark.png`, `07-open-app.png` | Chat named Maya; Maya sprite; footer `Maya 0.0.1+a069eda` | Retake from the upload build so the header, sprite and footer match the selected companion and the current `@string/app_name`. Consider showing more than one companion across the three chat frames. Captions can stay. |
| `…/final/03-abilities.png` | Maya portrait on the abilities page | Retake if the spot art becomes per-companion; caption can stay. |
| `…/final/04-onboarding.png` | "Hi, I'm Maya!"; caption names Maya | Android: Hello page (and picker page, once there is a choice) must match the selected / chosen companion. Art: retake; apply the caption in §4.5. |
| `…/final/08-safety.png` | Settings copy names Maya twice | Android: make those lines follow the selected companion or say "your companion". Art: retake. Caption can stay. |
| `docs/store-assets/screenshots/later/06-roster.png` (template `screenshots/06-roster.png`) | Maya + three empty silhouettes; plural caption | After P2 art and P3 names: fill slots with approved portraits and confirmed names (`compose.py 06 --slot … --slot-name … --caption`), write `final/06-roster.png`, and only then unpark. Do not upload the empty-silhouette frame. |
| `docs/store-assets/screenshots/later/01-chat-ai-replies.png` | Parked single-character AI-chat mock | Still not for upload; any revival is a real capture of the on-device model, with the selected companion. |
| Notification large face, monochrome layer, onboarding spots, overlay sprites | Maya only (`ASSETS.md`:40, AUDIT.md:63, 72-77) | Per-companion faces and sprites are Android / Art (P2). Store cannot claim a four-person picker until those ship. |
| FGS declaration demo video ([PLAY_SUBMISSION.md](../PLAY_SUBMISSION.md):199-204) | Scripted around Maya / "her" | Retake when the overlay follows the selected companion; update the script in a later docs ticket. |

C15 ([KO-DECISIONS](../KO-DECISIONS.md):125) already asks to re-render Maya as clearly adult and to add a "Choose your companion" frame. That remains Art / Ko, and still applies.

---

## 6. What this PR does not change

- No edits to `docs/LISTING.md` or `docs/fr/LISTING.md` copy blocks (bucket (b)).
- No edits to PRIVACY, DATA_SAFETY, SUPPORT-FAQ, site, STORE, tester docs, captions, alt text, or KO-DECISIONS (those are later tickets; no FR lines changed, so no OPEN-9 bullets added in this PR).
- No application code, no Gradle, no verify, no new or replaced PNGs, no deletions, no merge.

The only new file is this draft.
