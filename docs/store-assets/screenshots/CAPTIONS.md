# Screenshot captions (Final draft, pending Ko sign-off)

**Status: final draft, pending Ko's sign-off (2026-11-17, `feature/store-captions`).** Not final until Ko approves it in
his own words. The English captions below replace the earlier placeholder copy; French (Canada) captions follow in
their own table. Each caption names no app (so a rename needs no re-render) and claims only what the release
candidate does, step by step in [RC-PHONE-TEST.md](../../qa/RC-PHONE-TEST.md): Maya only, no other companions, no
billing, and every action behind an **Allow** tap. No caption claims free-form AI chat, so each one holds for both a
placeholder and an on-device-model build.

`compose.py --caption` reads the **last column** of the English table by frame id, so keep one row per frame and keep
the table layout (`| id | file | ... | caption |`). The French table uses `fr 01`-style ids so `compose.py` never picks it
up; to draw a French frame, pass the text with `--caption-text`. Every caption below was test-drawn with `compose.py`
(no fit warning, English and French). **The committed PNGs still show the earlier captions** until frames are
re-composed (tonight's RETAKE from the RC commit runs `compose.py --caption`; no image changes in this docs PR).

## English (upload set)

| Frame | File | Screen to capture | RC-PHONE-TEST | Caption |
|---|---|---|---|---|
| 01 | 01-chat.png | Home screen: Maya on the bottom edge as the opt-in overlay draws her, with a reminder firing as a heads-up notification (not chat) | RC6 (overlay off by default), RC16 (reminder notification), RC22 (overlay on) | Maya on your home screen, if you like |
| 02 | 02-reminder.png | Light theme, chat: a running pasta timer ("please set a 10 min timer for the pasta" → "Timer's running: 10 minutes for pasta."), then "remind me…" with the reminder approval card (ask once, on the card) | RC16 (reminder after Allow), RC18 (timer after Allow) | Timers and reminders from the chat. Example conversation. |
| 03 | 03-abilities.png | Onboarding abilities page (reminders, alarms, timers, calendar, notes, open your apps) | RC3 ("Here's what I can do"), RC11–RC20 | Reminders, alarms, timers, notes and more |
| 04 | 04-onboarding.png | Onboarding hello/welcome page ("Hi, I'm Maya!") with Maya waving; not the companion picker | RC3 ("Hi, I'm Maya!", no picker), RC10 (Maya only) | Meet Maya and say hi |
| 05 | 05-dark.png | Dark theme chat: a tea timer, then asking to open the calendar with the event filled in ("Put Dentist on my calendar tomorrow at 3pm"), in-chat approval card ("Not now" / "Allow") | RC19 (calendar card: Allow / Not now; nothing opens before Allow), RC18 | Dark theme, and she asks first. Example conversation. |
| 06 | 06-roster.png | **PARKED, not in the upload set** (2026-10-30): roster layout, slot 1 = Maya, slots 2-4 empty. Frame moved to `later/06-roster.png`; re-add when more companions are approved | RC10 (only Maya selectable) | Meet your companions |
| 07 | 07-open-app.png | Light theme chat: "open the Calculator app" with its approval card ("Not now" / "Allow"); the ask is only on the card | RC20 (Calculator opens only after Allow) | Open your apps from the chat. Example conversation. |
| 08 | 08-safety.png | Settings > Safety & reports from the "Age" section (at the top) to the bottom of the window: Privacy and referral counts, the crisis-card count, the reports intro, "Report a problem", "Saved reports"; not Detection / Response / Crisis resources (see note below). Upload last | RC2 (age and Before you chat rules) | Safety rules, right in Settings |

Upload order: 01, 02, 03, 04, 05, 07, 08 (08 last). Row 06 is parked and not part of this sign-off.

## Français (Canada)

Store copy uses **vous** (docs/fr/LISTING.md). "Exemple de conversation." labels the same three chat frames (02, 05,
07). "Clavardage" follows docs/fr/LISTING.md. The screenshots themselves show the English app UI. A French listing would
use these captions on English-UI frames unless French captures are made later. Needs native review, like docs/fr.

| Frame | File | Caption (fr-CA) |
|---|---|---|
| fr 01 | 01-chat.png | Maya sur votre écran d'accueil, si vous voulez |
| fr 02 | 02-reminder.png | Minuteries et rappels par clavardage. Exemple de conversation. |
| fr 03 | 03-abilities.png | Rappels, alarmes, minuteries, notes et plus |
| fr 04 | 04-onboarding.png | Dites bonjour à Maya |
| fr 05 | 05-dark.png | Thème sombre, et elle demande d'abord. Exemple de conversation. |
| fr 07 | 07-open-app.png | Ouvrez vos applis par clavardage. Exemple de conversation. |
| fr 08 | 08-safety.png | Les règles de sécurité, dans les Paramètres |

## What changed from the placeholder copy (2026-11-17)

- 01: "Your companion, right on your phone" → "Maya on your home screen, if you like". The frame shows the home-screen
  overlay, which is off until you turn it on (RC6, RC22), so the caption names Maya and says it's optional.
- 02: "Ask for a reminder in the chat." → "Timers and reminders from the chat." The frame shows both a timer and a
  reminder card (RC16, RC18).
- 05: "A cozy dark theme for late-night chats." → "Dark theme, and she asks first." The frame shows an approval card,
  not a chat, and "late-night chats" leaned on free-form chat. "Asks first" means the Allow / Not now card before any
  action (RC11–RC21 FAIL if anything runs before Allow); read-only answers such as "what notes do I have?" need no card.
- 03, 04, 07, 08: unchanged (still true per RC3, RC10, RC20 and RC2; 07 and 08 were signed off by Store/Policy 2026-10-30).

Notes
- Rows 01, 02 and 04 changed on 2026-10-30 to match LISTING.md §1.7: no AI-chat or "own words" claims while chat uses `EchoLlmBackend` (LISTING §1.4a), and no "little" (STORE.md §6.7). The committed PNGs still show the old captions until `compose.py` is re-run (not done in that docs-only change).
- Row 06 is new copy (not in LISTING §1.7); it is placeholder like the rest, and only makes sense once more than one companion ships. Parked on 2026-10-30 (Lead): the frame is in `later/`, the row stays so `compose.py 06 --caption` still works when it is re-added.
- 2026-10-30 (Lead): row 01's screen is the overlay + reminder home screen (what the upload frame shows); row 04 re-captioned so it doesn't promise a companion picker (the frame is the Hello page); rows 07 (open an app) and 08 (Settings > Safety & reports) added. All captions describe only what today's build does, with no AI-chat claims.
- 2026-10-30 (roster gate): frame 07 retaken as one exchange so the "open the Calculator app" request stays in frame; caption unchanged. Follow-up (Lead, one later PR after Persona's chat-native merge): retake 02, 03, 04, 05 and 08. 02 and 05 were captured before the #101 fix and show the approval ask twice (QA, #122). 03 still reads "Add events to your calendar" (since #119: "Open your calendar with the event filled in"). 03/04 still show 7 page dots; with no picker page the build shows 6 (no other change). 08 is to start at the Age rule and run to the bottom of the page (Lead, 2026-10-30). The step-by-step plan (tests, commands, crop, checks) is in RETAKE-NATIVE.md.
- 2026-10-30 (native retake, done): 02, 03, 04, 05 and 08 retaken from capture commit `15b90fd` with the release copy (`ChatBuild.nativeOverrideForTests = true`, plus the capture-only release AI banner). Captions unchanged. The chat footers are dev (`testPlayDebugUnitTest`) builds, not the release AAB: 02 reads `Maya 0.0.1+15b90fd · built 2026-10-30 13:45 UTC`; 05 was retaken at `556e9a4` for the #157/#168 calendar wording ("…filled in for 3:00 PM tomorrow?") and reads `Maya 0.0.1+556e9a4 · built 2026-10-30 17:26 UTC`. 02 and 05 ask once (on the card, #101). 03 reads "Open your calendar with the event filled in" (#119); 03 and 04 show 6 page dots; 04 has the flirting line. 05's request is "Put Dentist on my calendar tomorrow at 3pm" (no "add") after a tea timer, and stops at the card. 08 starts at the Age heading (Lead, option (a)). 01 and 07 unchanged; 07 still shows the open-app ask twice (bubble and card, pre-#101) and is not in this retake; it gets its own retake PR.
- 2026-10-30 (07 retake; 02/05 clean-up, done): 02, 05 and 07 re-captured from capture commit `4fb441e` (clean tree, release AI banner, `ChatBuild.nativeOverrideForTests = true`). 07: one exchange, "open the Calculator app", then the open-app approval card ("Want me to open Calculator? Tap Allow.", Allow / Not now), fully in view. The ask shows once, on the card (`checkSingleAsk`), the full AI banner is above the request, and the frame stops at the card. Caption: "Open your apps from the chat. Example conversation." (2 lines at 62 px, no fit warning). 02: the first request is now "please set a 10 min timer for the pasta" (two lines), so the timer bubble starts flush at the top of the list and no sliver of the scrolled-off AI banner shows (`checkNoClippedTopItem`). The reply, the reminder request and the card are unchanged. 05: same exchange, re-rendered at the new commit. Footers on all three read `Maya 0.0.1+4fb441e · built 2026-10-30 23:02 UTC`. That line is the same in release builds (`versionName = <base>+<sha>` for every build type), so it is kept; see RETAKE-NATIVE.md, "Chat-frame footer".
- Captures: take them on a 1080-wide phone (9:19-9:20, e.g. 1080x2340/2400) with demo data only, no real names, numbers or notifications.
- 2026-10-30 (Store/Policy review, after Lead set the upload set to 01-05, 07, 08 with 04 = "Meet Maya and say hi"): captions 07 and 08 are **signed off unchanged**. They are true today per docs/IN-APP-COPY-AUDIT.md and docs/LISTING.md §1.7. 07: opening an app from the chat is built, with approval (`OpenAppTool`; `PersonaLines.kt:229` asks, `:174` is the "Opening $app." line; audit §5 True). 08: Settings > Safety & reports exists (`SettingsPage.SAFETY`).
  - Upload order: 01, 02, 03, 04, 05, 07, 08. **08 goes last** because it is the one text-heavy frame and isn't a feature people install for.
  - **Art redo (08, done in the native retake, #186):** the earlier `final/08-safety.png` was cropped from Detection, so it showed Detection's line about how replies are checked (chat-native, audit §2, `SafetyProtocol.kt:22-23`) and a dense block of crisis-line numbers. Those numbers are unreadable at thumbnail size and make the listing read like a crisis service. The committed frame is re-captured (2026-10-30) scrolled so the "Age" heading is at the top, cropped from it (`SafetyProtocol.kt:40-43`, True) to the bottom of the window, and composed with `compose.py 08 --caption` (RETAKE-NATIVE.md, "Frame 08 crop step"). It shows neither the Detection section nor any crisis-line number. It does include "never sent to the companion's memory" (`:47`, Unclear) and the reports intro, which Lead accepted on 2026-10-30.
  - Optional Art redo: 03 shows "Just ask in your own words." (`OnboardingContent.kt:169`) and 04 shows "I'm here to chat, keep you company…" (`:162`). Both are chat-native (audit §3, §5).
  - No PNGs were changed and `compose.py` was not re-run in this docs change.
- 2026-10-30 (Store/Policy): the two chat frames, 02 and 05, end their caption with "Example conversation." so the scripted demo exchange isn't read as a real user's chat (demo data only, see "Captures" above). Frame 07 is also a chat frame and now carries the label too: "Open your apps from the chat. Example conversation." (Store/Policy sign-off, 2026-10-30; applied in the 07 retake PR). `compose.py --caption` draws each as one caption on two lines with no overflow warning (02 and 07 at 62 px, 05 at 56 px, against 68 px for the others); the label shares line 2 with the end of the caption rather than getting a line of its own. This file has no French captions (docs/fr/LISTING.md); if the listing is published in French, the matching label is "Exemple de conversation." 02 and 05 were re-rendered with the label in #186, and 07 in its retake PR.
