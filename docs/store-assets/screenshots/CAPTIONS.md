# Screenshot captions (PLACEHOLDER COPY)

All caption copy below is **placeholder**. It follows docs/LISTING.md §1.7 (working limit ~40 characters),
names no app, and must be re-checked once the app name and final UI are settled.
`compose.py --caption` reads the **Caption** column of this table by frame id, so keep one row per frame
and keep the table layout (`| id | file | ... | caption |`).

| Frame | File | Screen to capture | Caption (placeholder) |
|---|---|---|---|
| 01 | 01-chat.png | Light theme, main chat: a short friendly back-and-forth with the companion visible | Your companion, right on your phone |
| 02 | 02-reminder.png | Light theme, chat after "remind me…": the reminder confirmation card | Ask for a reminder in the chat |
| 03 | 03-abilities.png | Onboarding abilities page (reminders, alarms, timers, notes…) | Reminders, alarms, timers, notes and more |
| 04 | 04-onboarding.png | Onboarding hello/welcome page with the companion waving | Choose your companion and say hi |
| 05 | 05-dark.png | Dark theme chat: adding a calendar event, in-chat approval card ("Not now" / "Allow") | A cozy dark theme for late-night chats |
| 06 | 06-roster.png | No capture: roster layout. Slot 1 = Maya; slots 2-4 empty for future companions (portrait PNGs) | Meet your companions |

Notes
- Rows 01, 02 and 04 changed on 2026-10-30 to match LISTING.md §1.7: no AI-chat or "own words" claims while chat uses `EchoLlmBackend` (LISTING §1.4a), and no "little" (STORE.md §6.7). The committed PNGs still show the old captions until `compose.py` is re-run (not done in that docs-only change).
- Row 06 is new copy (not in LISTING §1.7); it is placeholder like the rest, and only makes sense once more than one companion ships.
- Captures: take them on a 1080-wide phone (9:19-9:20, e.g. 1080x2340/2400) with demo data only, no real names, numbers or notifications.
