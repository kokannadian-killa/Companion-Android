# LOCKED-COMPANIONS.md: how the three locked companions should appear in the picker (proposal)

Owner: Persona. Status: **proposal for Ko and Store (via Companion Lead). Docs only: nothing here is in the app**, and
no `.kt` or `.xml` was changed for it. Drafted 2026-10-31 against `main` @ `c7492ec9`.

Juno, Kai and Rowan are defined in the roster but locked: they have no art of their own, so they can't be picked, and
their names are placeholders (`TODO(Ko)`). The picker went live with Maya only. This doc compares three ways to treat
the locked three in that picker, recommends one, and drafts the English copy for each so Ko and Store can choose
without another round. **Nothing here unlocks or shows a locked companion;** that still waits on Ko's names
([KO-DECISIONS](KO-DECISIONS.md#2-before-production-19-items) P3) and Art's sprites (P2).

## 0. How the picker works today (`main` @ `c7492ec9`)

- **The gate:** `CompanionRoster.selectable` lists only companions with `hasOwnArt`
  (`core/…/companion/CompanionRoster.kt:69-71`). Only Maya has it (`:29`).
- **The picker** (`app/…/companion/CompanionPicker.kt:55`) filters again, so "never an art-less companion, whatever the
  caller passes". With one companion it draws a single plain card: no radio button, no click action, no selectable
  group (`:57`). TalkBack reads it as "name. card line" (`companion_card_label`, `%1$s. %2$s`).
- **Where it shows:** Settings › Companion only (`app/…/settings/CompanionSection.kt:65`). Onboarding drops its
  "Who would you like to chat with?" page while there is one choice (`OnboardingContent.kt` `introFor`, `:195-199`).
- **Settings text:** "How %1$s chats with you." (`companion_style_for_single`) instead of "…Each companion keeps its
  own style." while only one companion is selectable.
- **A saved pick** of Juno, Kai or Rowan (from before the gate) reads as Maya ([PERSONAS](PERSONAS.md)).
- **Users can rename Maya** (Settings), so any line that names the current companion has to use the shown name
  (`%1$s`), never a hard-coded "Maya". `ReleaseCopyCheckTest` already bans one hard-coded form ("Talk to Maya").

So today the locked three are **hidden**: nothing in the app names, shows or hints at them. That is option A below.

## 1. Options compared

| | **A. Hidden** (today) | **B. "Coming soon" cards** | **C. One line under Maya's card** |
|---|---|---|---|
| What the user sees | Maya's card only | Maya's card plus three greyed, disabled cards | Maya's card, then one short line of plain text |
| Code change | None | New disabled card state, a stand-in face (no art exists), gate-test changes; `CompanionPicker` would have to show art-less profiles, which its own filter forbids today | One string and one `Text` in `CompanionSection`, shown only while some companions are locked |
| Placeholder names in public | No | **Yes, if cards show names.** A shipped name gets into screenshots, reviews and users' heads, so renaming later is a visible change (§1.2) | No, if the line has no names (all drafts in §3 have none) |
| Promises an unreleased feature in a paid app | No | **Yes.** A disabled card is a promise by design | Only the "on the way" version; the neutral version states a fact |
| Store-listing risk | None in-app. The listing must still match (§1.1) | Higher: any Settings screenshot shows features users can't use | Low for the neutral version; the tease version needs Store's call |
| Refund and expectation risk | Lowest | Highest: buyers see three companions they paid for but can't use, with no date | Low (neutral) to medium (tease) |
| Accessibility | Nothing extra to read | Worst: three extra focus stops that do nothing (§1.3) | One plain sentence, read once |
| Persona rules (PG-13, no pronouns, no lived life, no memory or AI claims) | Nothing to check | Card lines would need checks for content nobody can use yet | One sentence, easy to keep clean |
| When the art ships | Flip `hasOwnArt`; nothing to remove | Remove the disabled state, swap stand-ins for real faces | The line hides itself when nothing is locked |

### 1.1 Store policy: promising features with no date in a paid app

- **Play's metadata rule** covers the listing, screenshots and promo images: "We don't allow apps with misleading …
  metadata, including but not limited to the app's description, … screenshots, and promotional images", and "Provide
  screenshots and videos that reflect your app's actual experience" ([Metadata, answer/9898842](https://support.google.com/googleplay/android-developer/answer/9898842), read 2026-10-31).
- **Deceptive Behavior:** "Apps must provide an accurate disclosure, description and images/video of their
  functionality in all parts of the metadata", and "Don't mislead users about your app's functionality"
  ([answer/9888077](https://support.google.com/googleplay/android-developer/answer/9888077), read 2026-10-31).
- **What that means here (my reading, not legal advice):** the rules are about metadata, not in-app text. But a
  "coming soon" card or line in Settings ends up in any Settings screenshot, and Store's own rule moved every unbuilt
  feature out of the listing instead of listing it as "coming soon" ([LISTING § 1.4a](LISTING.md#14a-coming-soon-not-in-the-copy);
  whether Play accepts a "coming soon" section is marked **[UNVERIFIED]** there). An in-app teaser would undo that
  choice inside the app. **[UNVERIFIED whether Play review flags in-app "coming soon" text; Store to confirm.]**
- **Paid app, no date:** the app is a trial then a one-time unlock (KO-DECISIONS C12, C14). A teaser with no date
  invites "I paid for four companions and got one" reviews and refund requests (Google's own window is 48 hours,
  [SUPPORT-FAQ § Refunds](SUPPORT-FAQ.md#refunds)). It also raises a question nobody has answered: are the extra
  companions included in the one-time unlock (§4, Ko-3)?
- **The listing already over-promises (for Store, not changed here):** the short description says "Choose one of four
  animated companions…" ([LISTING § 1.3](LISTING.md#13-short-description-limit-80)) and the full description says
  "choose one of four companions… You can switch companions any time" ([§ 1.4](LISTING.md#14-full-description-limit-4000)),
  while the same file's claim table marks "Four companions, switch any time" **Not claimable today**. Whatever Ko picks
  for the picker, those two lines need Store's fix before upload. Hiding the locked three in the app while the listing
  says "four" is the worst mismatch of all.

### 1.2 Placeholder names

Juno, Kai and Rowan are placeholders; KO-DECISIONS P3 offers Juno / Clara / Nadia, Kai / Theo / Leo and
Rowan / Elias / Marcus. A name shown on a card ships in every screenshot, review and support email. Changing it later
looks like a character was replaced, so showing a placeholder name in public effectively locks it in. That rules out
named cards until Ko confirms the names, and it's why every draft in §3 is nameless.

### 1.3 Accessibility (TalkBack on disabled cards)

- A disabled card is still something TalkBack can focus. With three of them, a screen-reader user moves through three
  extra stops that do nothing. Compose's `disabled()` semantics make TalkBack add "disabled", which says it can't be
  used but not why **[UNVERIFIED on a device; based on Compose semantics, not tried here]**. The reason has to be in
  the content description itself (§3, B3).
- In a radio group, TalkBack may count the disabled cards as items ("1 of 4"), implying a choice that doesn't exist
  **[UNVERIFIED on a device]**.
- Greyed-out "disabled" styling is usually low contrast. WCAG 1.4.3 exempts inactive controls from the contrast
  minimum, so it's allowed, but low-vision users may still not be able to read the reason.
- A single line of plain text (C) is read once, in order, after Maya's card, with no role and no action. Hidden (A)
  adds nothing.

## 2. Recommendation

**A. Hidden, by default. It is what ships today, so it needs no code change.** No placeholder name, no stand-in art and
no promise reaches paying users, screenshots or reviewers. When a companion's art and name are approved, flipping its
`hasOwnArt` makes it appear with the copy already in [PICKER-COPY](PICKER-COPY.md).

**Optionally C, the neutral line, only if Ko wants to say something and Store approves it** (§3, C1). It states a fact
about this version and promises nothing. The "on the way" line (C2) is a promise. Use it only if Ko chooses to tease
and Store confirms the policy and refund risk is acceptable.

**Not B.** Disabled cards promise the most, need stand-in art the gate was built to keep out, would put placeholder
names in public, and are the worst option for TalkBack.

Separately from the picker, Store should fix the listing's "one of four companions" lines (§1.1).

## 3. Draft copy (EN only)

All drafts are **proposed, not in app**. Rules checked by hand and by the script below: PG-13; no dates and no "soon";
no names (they aren't final); no gendered pronouns; no lived life (job, home, body, past); no memory claims; no AI
capability claims. Where the current companion is named, it's `%1$s` (the shown name, since users can rename).
**French:** none. Any FR version needs Store's draft and the native review, like the rest of `docs/fr`.

### Option A: hidden

No new copy. Today's strings stay as they are (`companion_card_label`, `companion_style_for_single`).

### Option B: "coming soon" cards (not recommended)

| ID (proposed) | Where | Draft | Needs |
|---|---|---|---|
| B1 `companion_locked_title` | Card title, one card instead of three nameless ones | More companions | Ko + Store |
| B2 `companion_locked_body` | Card body | Not available in this version. | Ko + Store |
| B3 `companion_locked_description` | Disabled card's content description (TalkBack) | More companions. Not available in this version. | Ko + Store |
| B2-tease | Card body, tease version | More companions are on the way. | **Ko + Store approval required (a promise with no date)** |

- One combined card, never three: three nameless cards would read like a gap in the roster and would cost
  TalkBack users three stops.
- **Named cards are off the table until Ko confirms the names.** Even then they'd need their own art (STORE §6.7 wants
  each companion's name and look on the picker, [STORE § 6.7](STORE.md#67-roster-four-adult-companions-and-what-changes-for-the-store)),
  and at that point the companion can simply be unlocked.

### Option C: one line under Maya's card

| ID (proposed) | Where | Draft | Needs |
|---|---|---|---|
| C1 `companion_more_note` (neutral) | Settings › Companion, under the card | %1$s is the only companion in this version. | Ko + Store (recommended wording if a line is wanted) |
| C2 `companion_more_note_tease` | Same place | More companions are on the way. | **Ko + Store approval required (a promise with no date)** |

- Plain text, `bodySmall` like the other notes, no role, no action, no icon; TalkBack reads the same words.
- Shown only while `CompanionRoster.selectable.size < CompanionRoster.all.size`, so it disappears when every companion
  is unlocked. Settings only; onboarding has no picker page with one companion.
- C1 is a fact about the build ("this version" is the installed version). It doesn't say others will come.
- If C2 ships, Store should add a matching FAQ answer that gives no date and doesn't say whether the extra companions
  will be part of the unlock until Ko has decided (§4, Ko-3).

### Checks run on the drafts

```python
drafts = ["More companions", "Not available in this version.", "More companions. Not available in this version.",
          "More companions are on the way.", "%1$s is the only companion in this version."]
s = " ".join(drafts).lower()
print([w for w in "girlfriend boyfriend nsfw flirt romance romantic dating sexy sexual adult 18+ #1 best free "
       "top-rated cute teen kid young student school remember soon juno kai rowan".split() if w in s])
print([w for w in " she her hers he him his ".split() if f" {w} " in f" {s.replace('.', ' ')} "])
# []
# []
```

The word list is LISTING §1.6's, plus PICKER-COPY's `student`, `school` and `remember`, plus `soon` and the three
placeholder names.

### If a line or card is approved later (not done here)

- Add the approved string(s) to `app/src/main/res/values/strings.xml` and to this doc's audit row
  ([IN-APP-COPY-AUDIT § 3](IN-APP-COPY-AUDIT.md#3-characters-avatars-and-personality)), and get the FR version from Store.
- Consider adding "coming soon" and "on the way" to `ReleaseCopyCheckTest` `BANNED` unless one was approved, so a teaser
  can't slip in without the decision.
- Keep `CompanionPicker`'s filter: a locked companion's card must never be drawn (B would need a separate, nameless card).

## 4. Open questions

**For Ko:**
- **Ko-1. Names (P3):** keep Juno, Kai and Rowan, or pick from the alternatives? Until then, no copy names them.
- **Ko-2. Tease at all?** Hidden (A, recommended), the neutral line (C1), or the "on the way" line (C2)?
- **Ko-3. If you tease:** will the extra companions be included in the one-time unlock, or sold separately? A tease
  without that answer invites refund requests.

**For Store:**
- **Store-1. Policy:** is in-app "on the way" or "coming soon" text acceptable for a paid Play app with no date, given
  that Settings screenshots would show it (metadata and Deceptive Behavior policies, §1.1)?
- **Store-2. Listing:** change the short and full description's "one of four companions… switch any time" to match the
  Maya-only build before upload ([LISTING § 1.3](LISTING.md#13-short-description-limit-80), [§ 1.4](LISTING.md#14-full-description-limit-4000))?
- **Store-3. If C1 or C2 is approved:** FR wording (native review), and a SUPPORT-FAQ answer for "Where are the other
  companions?"
