# Set aside (not for upload)

Frames here **must not be uploaded** while the chat uses the placeholder `EchoLlmBackend`
(`You said: "…". (My real brain arrives in M2.)`). They show free-form AI replies the current build
does not produce (store review found the Play screenshots overclaimed; Store #86).

| File | What it is | Copied from |
|---|---|---|
| 01-chat-ai-replies.png | Old frame 01 mock: a free-form back-and-forth ("Hey! How was your day?" / "Sounds busy! Want me to keep track of anything for tomorrow?"), caption "Chat about your day, right on your phone", PLACEHOLDER COPY tag | `design/store/01-chat.png` (copied 2026-10-30; the original stays where it is) |

When on-device chat ships: re-take this frame as a real capture (StoreScreenCaptureTest can drive it
once the real backend answers), give it a caption row in `../CAPTIONS.md`, and only then put it back in
the upload set. The old `design/store/` mocks 02 and 05 are superseded too (they draw a "Reminder set"
card and a "Sure, I can add that for you!" reply the app doesn't show); they stay in `design/store/`
as history, see its README.

## 06-roster.png: parked (2026-10-30, Lead)

**Re-add when more companions are approved.** `06-roster.png` (caption "Meet your companions") was in the
upload set as `final/06-roster.png` and was moved here with `git mv` (nothing deleted). It shows Maya in
slot 1 and three empty silhouettes, so the plural caption overclaims while Maya is the only companion.
Its template (`../06-roster.png`), `templates.json` entry and CAPTIONS.md row (marked parked) stay in
place, so re-adding it is: approve the other companions' art, put their portraits in with
`compose.py 06 --slot N=portrait.png --slot-name N=Name --caption`, write it to `../final/06-roster.png`,
and remove the parked mark in `../CAPTIONS.md`.
