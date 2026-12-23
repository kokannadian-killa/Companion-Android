# Light/dark meter and horns option (planned, not built)

Status: **planned, not built.** Nothing in this doc is in the app yet. Written 2026-12-23 against `main` @ `d6612ec3`.

## What Ko decided (2026-12-23, Ko's words)

> "Yes but make the horns on each visual a option toggle for the good and dark meter for every personal Ai and make the good questions and chats lvl up towards a bright charector and a bright dopamine glow for the avatars and the opposite with awesome red and purple dopamine glows for the dark questions and chat ect but play down the feature with almost immediate results and for the Grey area players that are nuteral give them the greatest gift"

> "And horns are bigger and more awesome while darker side and a barley visible halo above the ai's head on the light or good range"

> "Make sure it is everywhere in details on maps ect"

Asked whether horns should start on or off for new users:

> "Off by default and same with the halo"

> "Switch u locked with morality geared convos ect" (read as "unlocked")

> "They start of and slowly become bigger and more visible as the meter gets more close to pure good or evil either way"

Ko also chose 13+ for the app on the same day.

Requirements from these words:
- **Horns on/off option** on every visual, for every companion (Maya, Juno, Kai, Rowan). **Off by default.**
- **Halo on/off option**, separate from the horns. **Off by default.**
- **The switches are unlocked by chatting:** they start locked, and morality-geared conversations unlock them.
- **Gradual growth:** horns and halo start off, then slowly get bigger and more visible as the meter nears pure evil (horns) or pure good (halo). This replaces fixed sizes: the halo starts barely visible and becomes clearer.
- **One good/dark meter per companion.** Good questions and chats move it toward the bright side; dark questions and chats move it toward the dark side.
- **Good side:** a brighter character, a bright glow, and a barely visible halo above the head.
- **Dark side:** red and purple glows, with horns that are bigger and more dramatic.
- **Low-key:** "play down the feature", but with "almost immediate results".
- **Neutral users** ("grey area players") get the greatest gift.

## Project lead defaults, pending Ko

These are the project lead's suggestions, not Ko's words. Ko can change any of them.

| Range | Horns (when the horns option is on) | Halo (when the halo option is on) | Glow |
|---|---|---|---|
| Good | None | Barely visible at first, clearer and larger toward pure good | Soft bright glow |
| Neutral | None | None | None (plus the neutral gift below) |
| Dark | Small at first, bigger and more dramatic toward pure evil | None | Red and purple glow |

- **Horns option:** turning horns off hides them at every size. It does not change the halo option or hide the glow.
- **Who gets the automatic meter:** adults get the automatic meter. Under-18 users, and users whose age is unknown, pick the same looks by hand, with no scoring.
- **Unlocking (Actions team suggestion):** dark-side chats unlock the horns switch and good-side chats unlock the halo switch, per companion, after only a few messages. The locked switch says plainly how to unlock it. Once unlocked, it stays unlocked. Under-18 users and users whose age is unknown have no scoring, so their switches are available from the start.
- **Pace (Actions team suggestion):** the first small change shows after a few messages, and full size takes longer. Growth moves in a few small steps, so it looks smooth without new art for every value.
- **Neutral gift:** a mixed-glow look ("twilight" is a placeholder name), reached predictably by staying balanced, never by chance.

## Where the character appears (brief)

- **Chat avatar** (`avatar/.../AvatarView.kt`, used by `app/.../chat/ChatScreen.kt`): shows the meter's horns, halo and glow.
- **Floating overlay avatar** (`app/.../overlay/OverlayService.kt`, `avatar/.../OverlaySpriteView.kt`): same look as chat, in every overlay state.
- **Companion picker** (`app/.../companion/CompanionPicker.kt`, onboarding and Settings): each companion's card shows that companion's own look.
- **Launcher icon and splash:** stay fixed. There is one launcher alias per companion (`app/src/main/AndroidManifest.xml`, `app/.../launcher/LauncherIcons.kt`), and the alias icon is a packaged resource. On Android 12+ the splash draws the launched alias's icon (`app/src/main/res/values-v31/themes.xml`). The meter changes often, so the icon must not.
- **Notifications and store images:** stay fixed, for the same reason: they are packaged art and should not show a user's meter.

Maya's shipped sprites have her horns drawn in, so her horns must become a separate layer too, like the other three. With horns off by default, Maya shows no horns until the user unlocks the switch and turns them on. Roster sheet v2 (`design/previews/roster-sheet-v2.jpg` on branch commit `585f3de`) gives each companion's horn shape: Maya, small cute coral-pink horns; Juno, slender plum horns; Kai, short chunky ivory horns; Rowan, small charcoal horns.

## Guardrails (team rules, not Ko's words)

- "Dark" means spooky, villain or mischievous talk within [CONTENT_POLICY](CONTENT_POLICY.md). It never unlocks blocked content.
- Crisis or self-harm detections, and sad or upset messages, never move the meter. Flirting never moves it.
- The meter stays on the phone.
- No streaks, countdowns, comeback notifications or loss for staying away.
- Glows must not flash. The meter is never shown by colour alone.

## Open items

- **Lawyer:** whether the meter and its unlocks count as a rewards system for minors under Oregon SB 1546.
- **Headroom:** the halo and the horns at full size may need a taller sprite canvas and overlay window. Art to give the number.
- **Accessibility:** never colour alone, steady or slow glows, no flashing, and respect reduced motion. With horns and halo both off, only the glow colour would differ, so each range also needs another cue, such as expression or a text label.

## Owners and order

Order: after the companion picker and the under-18 protections are merged.

- **Persona:** scoring and the stored meter per companion.
- **Art:** horn layer (drawn to grow in steps up to full size), halo layer and glows for all four companions, and the headroom number.
- **Actions:** the horns and halo toggles, the manual look picker for under-18 and unknown age, and rendering on each surface.
- **QA:** tests for scoring, the toggles and their defaults, the age rule and the guardrails.
- **Store:** privacy and data-safety wording, saying the meter stays on the phone.
