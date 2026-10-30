# Play Store screenshot frames (placeholder, superseded)

> **Superseded 2026-10-30, do not upload.** These mocks overclaim: 01 shows free-form AI chat replies, 02 a "Reminder set" card and 05 a "Sure, I can add that for you!" reply that the current build (placeholder `EchoLlmBackend`) does not show. The upload set is `docs/store-assets/screenshots/final/` (real renders); 01 is kept for later in `docs/store-assets/screenshots/later/`. Files here are kept as history.

Five 1080x1920 phone frames, built by `design/scripts/make_store_screens.py`.
They are mock UI compositions, not device captures: each one draws the app theme colors
and chat bubble shapes and pastes a frame from the shipped avatar sprite strips.

| File | Shows |
|---|---|
| 01-chat.png | Chat with her (talk pose) |
| 02-reminder.png | Reminder confirmation card (celebrate pose) |
| 03-abilities.png | Onboarding abilities page (celebrate pose) |
| 04-onboarding.png | Onboarding hello page (wave pose) |
| 05-dark.png | Dark theme chat: adding a calendar event with the in-chat approval card, "Not now" / "Allow" (think pose) |

Captions follow docs/LISTING.md §1.7. All captions and chat text are placeholder copy (each frame carries a PLACEHOLDER COPY tag) and no frame shows an app name.
Re-render with final copy and real captures once the name and UI are settled.
