# Set aside until chat-native lands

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
