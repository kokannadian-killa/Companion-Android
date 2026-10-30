# Screenshot captions (PLACEHOLDER COPY)

All caption copy below is **placeholder**. It follows docs/LISTING.md §1.7 (working limit ~40 characters),
names no app, and must be re-checked once the app name and final UI are settled.
`compose.py --caption` reads the **Caption** column of this table by frame id, so keep one row per frame
and keep the table layout (`| id | file | ... | caption |`).

| Frame | File | Screen to capture | Caption (placeholder) |
|---|---|---|---|
| 01 | 01-chat.png | Home screen: Maya on the bottom edge as the overlay draws her, with a reminder firing as a heads-up notification (not chat) | Your companion, right on your phone |
| 02 | 02-reminder.png | Light theme, chat after "remind me…": the reminder confirmation card | Ask for a reminder in the chat |
| 03 | 03-abilities.png | Onboarding abilities page (reminders, alarms, timers, notes…) | Reminders, alarms, timers, notes and more |
| 04 | 04-onboarding.png | Onboarding hello/welcome page ("Hi, I'm Maya!") with Maya waving; not the companion picker | Meet Maya and say hi |
| 05 | 05-dark.png | Dark theme chat: adding a calendar event, in-chat approval card ("Not now" / "Allow") | A cozy dark theme for late-night chats |
| 06 | 06-roster.png | **PARKED, not in the upload set** (2026-10-30): roster layout, slot 1 = Maya, slots 2-4 empty. Frame moved to `later/06-roster.png`; re-add when more companions are approved | Meet your companions |
| 07 | 07-open-app.png | Light theme chat: "open the Calculator app" with its approval card ("Not now" / "Allow") | Open your apps from the chat |
| 08 | 08-safety.png | Settings > Safety & reports, **re-crop needed (2026-10-30)**: start at the "Age" section and run to the bottom of the page (Privacy and referral counts, reports), not at Detection / Response / Crisis resources (see note below); folded into the post-chat-native retake PR with 02, 03, 04, 05. Upload last | Safety rules, right in Settings |

Notes
- Rows 01, 02 and 04 changed on 2026-10-30 to match LISTING.md §1.7: no AI-chat or "own words" claims while chat uses `EchoLlmBackend` (LISTING §1.4a), and no "little" (STORE.md §6.7). The committed PNGs still show the old captions until `compose.py` is re-run (not done in that docs-only change).
- Row 06 is new copy (not in LISTING §1.7); it is placeholder like the rest, and only makes sense once more than one companion ships. Parked on 2026-10-30 (Lead): the frame is in `later/`, the row stays so `compose.py 06 --caption` still works when it is re-added.
- 2026-10-30 (Lead): row 01's screen is the overlay + reminder home screen (what the upload frame shows); row 04 re-captioned so it doesn't promise a companion picker (the frame is the Hello page); rows 07 (open an app) and 08 (Settings > Safety & reports) added. All captions describe only what today's build does, with no AI-chat claims.
- 2026-10-30 (roster gate): frame 07 retaken as one exchange so the "open the Calculator app" request stays in frame; caption unchanged. Follow-up (Lead, one later PR after Persona's chat-native merge): retake 02, 03, 04, 05 and 08. 02 and 05 were captured before the #101 fix and show the approval ask twice (QA, #122). 03 still reads "Add events to your calendar" (since #119: "Open your calendar with the event filled in"). 03/04 still show 7 page dots; with no picker page the build shows 6 (no other change). 08 is to start at the Age rule and run to the bottom of the page (Lead, 2026-10-30). The step-by-step plan (tests, commands, crop, checks) is in RETAKE-NATIVE.md; not run yet.
- Captures: take them on a 1080-wide phone (9:19-9:20, e.g. 1080x2340/2400) with demo data only, no real names, numbers or notifications.
- 2026-10-30 (Store/Policy review, after Lead set the upload set to 01-05, 07, 08 with 04 = "Meet Maya and say hi"): captions 07 and 08 are **signed off unchanged**. They are true today per docs/IN-APP-COPY-AUDIT.md and docs/LISTING.md §1.7. 07: opening an app from the chat is built, with approval (`OpenAppTool`, `PersonaLines.kt:78`, audit §5 True). 08: Settings > Safety & reports exists (`SettingsPage.SAFETY`).
  - Upload order: 01, 02, 03, 04, 05, 07, 08. **08 goes last** because it is the one text-heavy frame and isn't a feature people install for.
  - **Art redo (08, before upload):** the committed `final/08-safety.png` shows "companions are designed to refuse" (chat-native, audit §2, `SafetyProtocol.kt:22-23`) and a dense block of crisis-line numbers. Those numbers are unreadable at thumbnail size and make the listing read like a crisis service. Re-capture scrolled to the bottom of the page, cropped from the "Age" section (`SafetyProtocol.kt:40-43`, True) to the bottom of the window. That includes "never sent to the companion's memory" (`:47`, Unclear) and the reports intro, which Lead accepted on 2026-10-30. Then run `compose.py 08 --caption` (RETAKE-NATIVE.md, "Frame 08 crop step").
  - Optional Art redo: 03 shows "Just ask in your own words." (`OnboardingContent.kt:66`) and 04 shows "I'm here to chat, keep you company…" (`:58`). Both are chat-native (audit §3, §5).
  - No PNGs were changed and `compose.py` was not re-run in this docs change.
