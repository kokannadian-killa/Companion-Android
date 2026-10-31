# PICKER-COPY.md: canonical character picker copy (for Art and Store)

One place for the words that describe each companion on the character picker, so Art's screenshots and Store's listing
use the same text as the app. Owner: Persona. Drafted 2026-10-31.

**Source of truth:** the card line strings in code win. Each card line below is `CompanionProfile.vibe` and each name is
`CompanionProfile.defaultName` in [`CompanionRoster.kt`](../core/src/main/kotlin/com/kokannadian/companion/core/companion/CompanionRoster.kt).
If this table and the code ever differ, the code is right and this file is stale: fix this file, never the screenshot
or listing first. The short tagline and the listing blurb aren't in the app; they live only here.

## The copy

| Name (default) | Short tagline | Card line (verbatim) | Listing blurb (≤ 80 chars) |
|---|---|---|---|
| Maya (default) | Bright and playful | Bright and playful. Teases you, then cheers you on. | A bright, playful AI companion who teases you, then cheers you on. (66) |
| Juno (placeholder) | Warm and wry | Warm and wry. Turns a messy week into a plan, one step at a time. | A warm, wry AI companion who helps turn a messy week into a plan. (65) |
| Kai (placeholder) | Easygoing hype friend | Easygoing hype friend. Loyal, goofy, always in your corner. | An easygoing AI hype friend: loyal, goofy and in your corner. (61) |
| Rowan (placeholder) | Calm and steady | Calm and steady. Listens first, dry sense of humour. | A calm, steady AI companion who listens first, with a dry sense of humour. (74) |

- **Names:** Maya is Ko's pick and the default. Juno, Kai and Rowan are placeholders (`TODO(Ko)` in `CompanionRoster.kt`);
  if Ko renames them, only the name column changes. Users can also rename any companion in Settings.
- **Short tagline:** the card line's first sentence, as written. Use it where a full card line won't fit (a caption
  chip, a feature-graphic label).
- **Card line:** copy it exactly, including the British/Canadian "humour".
- **Listing blurb:** one sentence that restates the card line and says "AI companion" (or "AI hype friend"), so the
  listing never reads as a person. Counts in brackets are characters; they aren't part of the copy.

## Old card lines (don't use)

#233 (`feature/companion-personalities`) merged into `main` (`58d35a3d`), so the four card lines in the table above are
the ones in `CompanionRoster.kt` (`:27`, `:37`, `:46`, `:55`) and the ones the app shows. Two older lines from before
#233, for Juno and Kai, are no longer in the app but may still be in old drafts or screenshots:

| Companion | Old line (don't use) | Current line |
|---|---|---|
| Juno | "Warm and wry. Has her life together and helps you sort yours." | "Warm and wry. Turns a messy week into a plan, one step at a time." |
| Kai | "Easygoing hype guy. Loyal, goofy, always in your corner." | "Easygoing hype friend. Loyal, goofy, always in your corner." |

Don't bring them back in screenshots, the listing or anywhere else: one used a pronoun and implied a lived life, the
other was gendered.

## How the picker shows it today

- **Where:** `CompanionPicker` (`app/…/companion/CompanionPicker.kt`), used on onboarding's first page and in
  Settings > Companion. Each card shows the name (title), then the card line (small body text), with the companion's
  own face beside it.
- **TalkBack:** the card reads "name. card line" (`companion_card_label` in `strings.xml`, `%1$s. %2$s`), then
  "Selected" / "Not selected" when there's a choice.
- **Test builds** without the chat model append "(Test build: the personality comes with the chat model.)" to every card
  line (`PlaceholderCopy.vibe`). Screenshots and the listing use the release build's text, without that note.
- **Roster gate:** only companions with their own art can be picked (`CompanionRoster.selectable`). Today that's Maya
  only, so the picker is one plain card, and onboarding skips the "Who would you like to chat with?" page
  ([PERSONAS.md](PERSONAS.md)).

## What Art and Store may use today

- **Maya:** all four columns, now.
- **Juno, Kai and Rowan:** not yet. Their rows are ready for when their art ships and they become selectable. Until
  then, no screenshot may show their cards or a four-card picker, and the listing may not say there are four companions
  to choose from ([LISTING.md § Coming soon](LISTING.md#14a-coming-soon-not-in-the-copy)). How the locked three should
  appear in the picker meanwhile (hidden, a "coming soon" card or one neutral line) is a proposal waiting on Ko and
  Store: [LOCKED-COMPANIONS.md](LOCKED-COMPANIONS.md). None of its copy is in the app.
- **The personalities depend on the chat model:** the copy audit marks the card lines "true only after chat-native"
  ([IN-APP-COPY-AUDIT.md § 3](IN-APP-COPY-AUDIT.md#3-characters-avatars-and-personality)). Use them only for a build
  that ships the on-device model.
- **French:** none yet. The card lines are English Kotlin strings with no French version. A French tagline, card line
  or blurb needs Store's draft and the native review, like the rest of `docs/fr`.

## Rules every line here follows

Checked by hand and with the listing's banned-word search (case-insensitive substrings from
[LISTING.md § 1.6](LISTING.md#16-metadata-policy-self-check), plus `student`, `school` and `remember`): **0 hits** in
the taglines and blurbs. Re-run it if you change a word:

```python
rows = ["Bright and playful", "A bright, playful AI companion who teases you, then cheers you on.",
        "Warm and wry", "A warm, wry AI companion who helps turn a messy week into a plan.",
        "Easygoing hype friend", "An easygoing AI hype friend: loyal, goofy and in your corner.",
        "Calm and steady", "A calm, steady AI companion who listens first, with a dry sense of humour."]
s = " ".join(rows).lower()
print([w for w in "girlfriend boyfriend nsfw flirt romance romantic dating sexy sexual adult 18+ #1 best free "
       "top-rated cute teen kid young student school remember".split() if w in s])
# []
```

- PG-13 and never sexual. Flirting is opt-in in the app, so the picker copy doesn't mention it.
- All companions are adults. Nothing suggests a minor, a student or school, or a young look.
- No lived human life: no job, home, body or past.
- No promise to remember anything across chats.
- No gendered pronouns. Use the companion's name or "you".
- No AI capability overclaims: the copy describes a chat style, not feelings, understanding or a guarantee.
