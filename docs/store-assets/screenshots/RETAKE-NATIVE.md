# Native retake plan: frames 02, 03, 04, 05 and 08

**Status: plan only. Nothing here has been run.** The committed frames in `final/` and `screens/` are unchanged.
Run this in one PR after Persona's chat-native work merges (Lead, 2026-10-30). Frame 07 was retaken in #110 and stays as is,
unless chat-native changes its lines.

**Why each frame is retaken**

| Frame | Reason |
|---|---|
| 02 | Captured before the #101 fix, so it shows the approval ask twice (once in the bubble, once on the card). After #101 the ask is only on the card. QA flagged this in #122 (TEST_APK "Not covered"). |
| 03 | Captured before #119: the calendar row reads "Add events to your calendar". Since #119 (`OnboardingContent.kt:75`) it reads "Open your calendar with the event filled in". It also shows 7 page dots, and with no picker page the roster-gate build has 6. Native body text. |
| 04 | Shows 7 dots and no flirting line. The build has 6 dots and the "Flirting is off…" line on Hello. |
| 05 | Same #101 double ask as 02 (QA, #122). It also needs #119's calendar copy ("open … filled in", never "add"). |
| 08 | Re-frame from the Age rule down: scroll to the bottom of the page and crop from the Age heading to the bottom of the window (Lead, 2026-10-30). |

## Before you start (blockers)

1. **Chat-native is on `main`** (#126, merge `f599e3f`). The release-text switch is `ChatBuild.nativeOverrideForTests`
   (`chat/…/compliance/ChatBuild.kt`). `StoreScreenCaptureTest.setUp()` on `main` already sets it to `true` (and
   `ChatSession.nativeOverrideForTests = false`, so the frames don't wait for a model download). Nothing to add here.
   `SafetyAgeFrameTest` and the model-copy cases in `OnboardingFlirtingLineTest` use the same release copy.
2. **Frame 05 needs the calendar copy.** Actions' calendar rewording ("open your calendar with … filled in", never
   "add") landed on `main` with PR #119 (merge `75d05c4`; `CalendarCopyTest`). This branch includes it, so 05 is no
   longer blocked. Retake 05 from a commit at or after `75d05c4`. The post-approval success lines were fixed by #126
   (merge `f599e3f`; [K18](../../qa/KNOWN-ISSUES.md#k18) closed): they're keyed to `ToolOutcome.OPENED_FOR_YOU`
   (`PersonaLines.kt:98-111`) and say "I opened your calendar with "…" … filled in. It's ready for you to save: tap Save
   to keep it.", never "added". **Frame 05 stops at the approval card** (no Allow tap), so those lines aren't in the shot.
   Before a 05 variant goes past Allow, re-check them on `main`.
3. **Clean tree at the commit you'll ship.** The chat footer (frames 02 and 05) is the real
   `BuildInfo.aboutLine(BuildConfig.VERSION_NAME, BuildConfig.BUILD_TIME)`, for example `Companion 0.0.1+abc1234 · built 2026-… UTC`.
   `VERSION_NAME` is `<base>+<sha>` and gains `-dirty` with uncommitted tracked changes (`app/build.gradle.kts:35-39`).
   - **Release-build footer caveat:** the captures come from a unit-test variant. With `testPlayDebugUnitTest`, the footer
     shows the debug build's `BuildConfig` from the capture commit, not the uploaded release AAB's. Either capture from the
     exact release commit with a clean tree (same `<base>+<sha>` and build time, since `BUILD_TIME` is the HEAD commit time),
     or use `:app:testPlayReleaseUnitTest`. Release enforces licensing (`LICENSING_ENFORCED`), so check the trial or paywall
     doesn't change the chat frames. If neither is possible, note in CAPTIONS.md that the footer is from commit X.
4. **Disk and Gradle rules:** at least 8192 MiB free (`df --output=avail -B1M /workspace`) and MemAvailable at least
   4096 MiB (`scripts/verify.sh --mem-check`), under the verify lock,
   `--no-daemon`, in-process Kotlin, with your own build root.

## Commands

```sh
source /workspace/companion/env.sh && companion_disk_ok && scripts/verify.sh --mem-check
BR=/workspace/companion/build-retake        # your own build root; verify.sh writes verify-init.gradle there
CAP=/workspace/companion/retake-cap && mkdir -p "$CAP"
# one frame at a time (or all four test names in one run):
flock /workspace/companion/.verify.lock env STORE_CAPTURES_OUT="$CAP" ./gradlew --no-daemon --max-workers=2 \
  --init-script "$BR/verify-init.gradle" --project-cache-dir "$BR/.gradle-project" \
  -Pkotlin.compiler.execution.strategy=in-process \
  :app:testPlayDebugUnitTest \
  --tests '*StoreScreenCaptureTest.chatReminderLight' \
  --tests '*StoreScreenCaptureTest.onboardingPages' \
  --tests '*StoreScreenCaptureTest.chatCalendarDark' \
  --tests '*StoreScreenCaptureTest.settingsSafetyFromAge'
```

- **Task name:** use `:app:testPlayDebugUnitTest` (or `testPlayReleaseUnitTest`, see the footer caveat). The README's
  `:app:testDebugUnitTest` matches both the `play` and `direct` flavors.
- `verify-init.gradle` comes from a `scripts/verify.sh` run with `VERIFY_BUILD_ROOT=$BR`. Run verify once first.
- **No `--rerun` needed:** `app/build.gradle.kts` declares `STORE_CAPTURES_OUT` as a test input, and while it's set
  the Test task is never up to date and skips the build cache, so the frames are always rendered fresh.

| Frame | Test | Writes (`$CAP`) | `make_store_captures.py` maps to |
|---|---|---|---|
| 02 | `chatReminderLight` | `chat-reminder-light.png` | `screens/02-reminder-screen.png` |
| 03 | `onboardingPages` (2nd snap) | `onboarding-abilities.png` | `screens/03-abilities-screen.png` |
| 04 | `onboardingPages` (1st snap) | `onboarding-hello.png` | `screens/04-onboarding-screen.png` |
| 05 | `chatCalendarDark` (`+night`) | `chat-calendar-dark.png` | `screens/05-dark-screen.png` |
| 08 | `settingsSafetyFromAge` (new, opt-in) | `settings-safety-age.png` + `settings-safety-age.json` | via the crop step below → `settings-safety.png` → `screens/08-safety-screen.png` |

The old `settingsSafety` test (current 08, starting at Detection) stays for reference. Don't use its output for 08.

### Frame 08 crop step

`settingsSafetyFromAge` scrolls Settings › Safety & reports **to the bottom** (`SafetyAgeFrame.scrollToBottom`; Lead,
2026-10-30).
- **Bottoming out alone doesn't keep the numbers out.** At 360x728 dp the page ends with the Age heading
  (`SafetyProtocol.kt:40-43`) about 270 dp down. Crisis resources (`:35-37`: 988, 741741, 9-8-8, 116 123,
  findahelpline) is still on screen above it, so the raw window can't be frame 08. The crop is what the frame uses.
- The test writes the crop (`SafetyAgeFrame.crop`) in capture pixels:
  - top: the Age heading
  - bottom: the bottom of the window (the page's visible end)
  - `pageTop`: where the page's content starts under the Settings padding
- So the crop holds Age, "Privacy and referral counts" (`:47-51`, audit: *Unclear*), the crisis-card count and the reports
  part (`report_safety_intro`, *Chat-native*; it becomes true after chat-native). Lead said both are fine to show.
- It holds no "designed to refuse" (Detection, `:22-23`) and no crisis-line numbers (Crisis resources, `:35-37`).
  `SafetyAgeFrameTest` checks this on every verify, at the capture size.
- The step pastes the crop at `pageTop` on the page background. The pixels are real renders. They are cropped and
  moved up, so the frame no longer shows the "Safety & reports" title row, and the bottom of the frame is plain page
  background:

```sh
python3 - "$CAP" <<'PY'
import json, sys
from PIL import Image
d = sys.argv[1]
c = json.load(open(f'{d}/settings-safety-age.json'))
im = Image.open(f'{d}/settings-safety-age.png').convert('RGB')
out = Image.new('RGB', im.size, im.getpixel((im.width // 2, 4)))
out.paste(im.crop((0, c['top'], im.width, c['bottom'])), (0, c['pageTop']))
out.save(f'{d}/settings-safety.png')   # what make_store_captures.py reads for 08
PY
```

Lead chose this bottom-of-the-window framing over the strict Age-only crop (2026-10-30).

### Compose

```sh
python3 design/scripts/make_store_captures.py "$CAP" docs/store-assets/screenshots/screens
cd docs/store-assets/screenshots
python3 compose.py 02 screens/02-reminder-screen.png -o final/02-reminder.png --caption
python3 compose.py 03 screens/03-abilities-screen.png -o final/03-abilities.png --caption
python3 compose.py 04 screens/04-onboarding-screen.png -o final/04-onboarding.png --caption
python3 compose.py 05 screens/05-dark-screen.png -o final/05-dark.png --caption
python3 compose.py 08 screens/08-safety-screen.png -o final/08-safety.png --caption
```

`make_store_captures.py` rewrites every `screens/` file from `$CAP`, including 01 and 07, so `$CAP` must also hold
`overlay-maya.png`/`.json` and `chat-open-app.png`. Either run `overlayMaya` and `chatOpenApp` too, or `git checkout` the
01 and 07 screens and finals afterwards so they stay as committed.

## What each frame must show (with `ChatBuild.nativeOverrideForTests = true`)

| Frame | Must show | Must not show |
|---|---|---|
| 02 | Light chat. "set a 10 min timer for pasta" → Allow → Maya confirms the "10-minute timer" (ask only on the card, #101), then "Remind me to call Mom tomorrow at 9am" with the reminder approval card (Allow / Not now). Card prints "9:00 AM tomorrow". | The ask twice (bubble + card); "10 minutes timer"; any echo "You said: …"; any reply that the shipped release text doesn't produce |
| 03 | Onboarding page 2, "Here's what I can do", with **6 page dots** (2nd lit). Body is the native text ("Just ask in your own words." becomes true with chat-native; audit §3). Calendar capability reads "Open your calendar with the event filled in" (on `main` since #119) | 7 dots (pre-roster-gate); a companion picker |
| 04 | Onboarding page 1, "Hi, I'm Maya!", waving spot art at full 220 dp, the body with the **AI notice** ("Just so you know: I'm an AI companion, not a person.") and report hint, and the **new flirting line** "Flirting is off unless you turn it on in Settings." (#110) at the bottom, all without scrolling, **6 dots** (1st lit) | 7 dots; Juno/Kai/Rowan; the line cut off. `OnboardingFlirtingLineTest` checks the 728 dp page fits with full-size art. |
| 05 | Dark chat (`+night`): the calendar request and its approval card with **#119's copy** ("Want me to open your calendar with "Dentist" filled in…", card summary "open your calendar with … filled in for 3:00 PM tomorrow") | "add … to your calendar", "Added to your calendar" |
| 08 | Settings › Safety & reports from the **Age** rule (`SafetyProtocol.kt:40-43`) to the bottom of the page: Privacy and referral counts (`:47-51`), the crisis-card count and the reports part, per the crop step | "designed to refuse"; any crisis-line number (988, 741741, 116 123, 9-8-8) or findahelpline; Detection / Response / Crisis resources |

Captions: if a frame's content changes, update its CAPTIONS.md row in the same PR and keep LISTING.md §1.7 in step:
- 05: "adding a calendar event" becomes "opening the calendar with the event filled in"
- 08: drop "re-crop needed"
- 03/04: drop the 7-dot note

## Check steps

1. `git status` is clean before capturing. The 02 and 05 footers read the expected `<base>+<sha>`, without `-dirty`.
2. Open each `$CAP` PNG at 100%:
   - 03 and 04 have 6 dots.
   - 04 shows the AI notice and the flirting line.
   - 05 has no "add".
   - 08 starts at "Age", runs to the reports part, and holds no numbers or "refuse".
3. `compose.py` printed no aspect or caption-fit warnings. Each `final/` frame is 1080x1920, RGB, no alpha:
   `python3 -c "from PIL import Image;import sys;[print(f,Image.open(f).size,Image.open(f).mode) for f in sys.argv[1:]]" final/0[2-58]-*.png`
4. Only the 02, 03, 04, 05 and 08 PNGs (in `screens/` and `final/`) changed: `git status --short docs/store-assets`.
5. Rebuild the contact sheet. Compare it with the previous frames: the same layout, with only the intended copy changed.
6. Update CAPTIONS.md, the README rows and notes (drop "retake pending" / "retake 02 and 05"), LISTING.md §1.7 if
   captions changed, and docs/ART_PROVENANCE.md if any art changed. None should, since these are UI captures.
7. `scripts/verify.sh` passes. `ReleaseCopyCheckTest` checks the shipped copy, and `SafetyAgeFrameTest` the 08 crop.
