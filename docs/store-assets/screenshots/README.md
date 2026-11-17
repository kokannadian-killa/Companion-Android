# Play screenshot frame templates

Empty 1080x1920 (9:16) phone-screenshot frames for the Play listing, plus a small compositor that drops
real device captures into them. Built by `design/scripts/make_screenshot_templates.py`; nothing here is
AI-generated except Maya's bust in roster slot 1 (the shipped `avatar_idle` sprite; pending Ko's AI-art
rights decision, see docs/ART_PROVENANCE.md).

| File | Layout | Intended capture (see CAPTIONS.md) |
|---|---|---|
| 01-chat.png | Phone, light backdrop | Main chat |
| 02-reminder.png | Phone, light backdrop | Reminder confirmation card |
| 03-abilities.png | Phone, light backdrop | Onboarding abilities page |
| 04-onboarding.png | Phone, light backdrop | Onboarding hello page |
| 05-dark.png | Phone, dark backdrop | Dark-theme chat with the calendar approval card |
| 06-roster.png | "Meet the companions": 4 numbered cards, Maya in slot 1, slots 2-4 empty | No capture; portraits per slot (frame parked, see `later/`) |
| 07-open-app.png | Phone, light backdrop | Chat opening an app, with the open-app approval card |
| 08-safety.png | Phone, light backdrop | Settings > Safety & reports |

Each template has an **empty caption slot** at the top (no text baked in) and, on phone frames, an
empty screen with a faint "screenshot here" stripe pattern that the capture fully covers. No app name
appears anywhere. All geometry lives in `templates.json` (`[x, y, w, h]` in template pixels):

- caption box: `[70, 96, 940, 260]` (all frames)
- phone screen rect: `[200, 410, 680, 1428]`, corner radius 56 (aspect 1:2.1, matches 1080x2268..2400 captures)
- roster slots: card, circular portrait, name and blurb boxes per slot

## Compose (Pillow only)

```sh
cd docs/store-assets/screenshots
python3 compose.py 01 ~/captures/chat.png -o /tmp/01-chat-final.png --caption
python3 compose.py dark ~/captures/dark.png -o /tmp/05.png --caption-text "Your own caption"
python3 compose.py 06 -o /tmp/06.png --caption --slot-name 1=Maya --slot 2=portrait2.png
```

- Template ids: `01`, `01-chat` or `chat`.
- `--fit cover` (default) scales the capture to fill the rect and crops the overflow; `--align top`
  (default) keeps the status bar and crops the bottom, `--align center` crops evenly. `--fit contain`
  shows the whole capture and pads with its edge colour (use for odd-aspect mocks).
  The script warns when the capture's aspect is far from the rect's.
- Corners are rounded to the screen radius, and the camera pill is redrawn over the capture
  (`--no-camera` to skip).
- `--caption` renders the frame's row from CAPTIONS.md (Poppins Bold, white with a 3 px purple stroke,
  68 px shrinking to 48 px to fit 2 lines). It warns if text still doesn't fit; shorten the copy.
- Fonts: looks in `$POPPINS_DIR`, the sandbox Google Fonts folder, `~/.fonts`, `~/Library/Fonts` and
  `C:/Windows/Fonts`; or pass `--font path/to/Poppins-Bold.ttf`.
- Output is 24-bit RGB PNG (Play accepts PNG/JPEG, no alpha, 320-3840 px per side).

Taking captures: a 1080-wide phone or emulator (e.g. Pixel 6/7, 1080x2400), demo data only, no real
names, numbers or notifications; `adb exec-out screencap -p > chat.png`. Turn on Demo mode
(Developer options > System UI demo mode) for a clean status bar.

Re-render the templates (overwrites the 8 PNGs and templates.json):
`python3 design/scripts/make_screenshot_templates.py` (needs numpy + Pillow and Poppins).

## Upload set: `final/` (shipped features only, 2026-10-30)

`final/01-chat.png` … `final/05-dark.png`, `final/07-open-app.png` and `final/08-safety.png` (7 frames; 06 is
parked in `later/` until more companions are approved) are the upload-ready frames (1080x1920, 24-bit RGB, no
alpha), in CAPTIONS.md order with its captions exactly (`compose.py --caption`). Every in-app pixel is a
real render of the current build; only the status bar and the frame-01 home screen are drawn (system
chrome, not app UI). Chat text comes only from the deterministic intent parser and PersonaLines tool
flows (no AI replies), and only Maya (shipped art) appears.

| Frame | Caption | Shows | Grounded in |
|---|---|---|---|
| 01 | Your companion, right on your phone | Home screen: Maya on the bottom edge as the opt-in overlay draws her (72x96 dp window, stand pose), the reminder from 02 firing as a heads-up notification ("Companion · now", "Reminder", "call Mom") | `OverlaySpriteView` + `OverlayStateMachine` start position + `OverlayService.MAYA_W_DP/H_DP`; `AndroidReminderNotifier.buildNotification` (`actions_reminder_title`, reminder text, `ic_notification_large_face`) |
| 02 | Ask for a reminder in the chat. Example conversation. | Light chat: "please set a 10 min timer for the pasta" → approval → Maya confirms "Timer's running: 10 minutes for pasta." (the ask is only on the card since #101; retaken 2026-10-30, again at `4fb441e` so the timer bubble starts flush at the top with no AI-banner sliver; re-rendered at `a069eda` on 2026-11-17), then "Remind me to call Mom tomorrow at 9am" → the reminder approval card (Allow / Not now) | Real `ChatActivity` → `ChatSession` → `IntentParser` → `ToolRegistry` approval, PersonaLines confirm/success lines, `ChatScreen` PendingCard |
| 03 | Reminders, alarms, timers, notes and more | Onboarding "Here's what I can do" (reminders, alarms, timers, calendar, notes, open your apps) | Real `OnboardingScreen`, page 2 (`OnboardingPage.Abilities`). Calendar row "Open your calendar with the event filled in" (#119, `OnboardingContent.kt:75`), 6 page dots (roster gate), native subtitle "Just ask in your own words." Retaken 2026-10-30; see [RETAKE-NATIVE.md](RETAKE-NATIVE.md) |
| 04 | Meet Maya and say hi | Onboarding "Hi, I'm Maya!" with the waving spot art, the AI notice, the report hint and "Flirting is off unless you turn it on in Settings." | Real `OnboardingScreen`, page 1 (`OnboardingPage.Hello`). Since the roster gate (2026-10-30) Maya is the only selectable companion, so onboarding has no picker page: 6 page dots (retaken 2026-10-30) |
| 05 | A cozy dark theme for late-night chats. Example conversation. | Dark chat: "set a 5 min timer for tea" → Allow → "Timer's running: 5 minutes for tea.", then "Put Dentist on my calendar tomorrow at 3pm" → "Want me to open your calendar with "Dentist" filled in for 3:00 PM tomorrow? Tap Allow, then tap Save there to keep it." (Allow / Not now; the frame stops at the card; wording from #157/#168 `CalendarText`) | Same real chat path, `+night` qualifier (retaken 2026-10-30 at `556e9a4`; re-rendered at `4fb441e` and at `a069eda` on 2026-11-17) |
| 07 | Open your apps from the chat. Example conversation. | Light chat: the AI banner, "open the Calculator app", then the open-app approval card "Want me to open Calculator? Tap Allow." (Allow / Not now). The ask is only on the card, and the frame stops there. One exchange, so the request stays in view under the avatar (retaken 2026-10-30 at `4fb441e`, release AI banner; re-rendered at `a069eda` on 2026-11-17) | Same real chat path: `IntentParser.openApp` → `OpenAppTool` (bind checks the app is installed via `AndroidAppCatalog.launchableApps`, MAIN/LAUNCHER) → PersonaLines open_app confirm/success lines. The test installs two plain launcher apps (so the match is a real pick, not the only app), "Calculator" and "Camera", in Robolectric's package manager (as on any phone) |
| 08 | Safety rules, right in Settings | Settings > Safety & reports from the "Age" rule to the bottom of the window: Privacy and referral counts, the crisis-card count, the reports intro, "Report a problem", "Saved reports" (no Detection / Response / Crisis resources, no hotline numbers) | Real `ChatActivity` → "Settings" → "Safety & reports" (`SettingsPage.SAFETY`: `SafetyProtocolSection` + `SafetyReportsPage`), `settingsSafetyFromAge` + the crop step in [RETAKE-NATIVE.md](RETAKE-NATIVE.md) (retaken 2026-10-30). The main Settings page is not captured: since the roster gate its picker shows only Maya, but the page still shows a literal `{{app_name}}` in "Unlock {{app_name}}" and "Loading voice settings…" |

Frame 06 ("Meet your companions", roster) is **parked**: `later/06-roster.png`, re-add when more companions are approved.

Rebuild (no emulator needed; Robolectric native graphics renders the real Composables):

```sh
# Start only when disk and memory allow: companion_disk_ok (>= 8192 MiB free) and MemAvailable >= 4096 MiB (4 GB).
source /workspace/companion/env.sh && companion_disk_ok && scripts/verify.sh --mem-check
# BR = your own build root (verify-init.gradle comes from a VERIFY_BUILD_ROOT=$BR scripts/verify.sh run); see RETAKE-NATIVE.md.
flock /workspace/companion/.verify.lock env STORE_CAPTURES_OUT=/abs/cap ./gradlew --no-daemon --max-workers=2 \
  --init-script "$BR/verify-init.gradle" --project-cache-dir "$BR/.gradle-project" \
  -Pkotlin.compiler.execution.strategy=in-process \
  :app:testPlayDebugUnitTest --tests '*StoreScreenCaptureTest*'
python3 design/scripts/make_store_captures.py /abs/cap docs/store-assets/screenshots/screens
cd docs/store-assets/screenshots
python3 compose.py 01 screens/01-home-overlay-screen.png -o final/01-chat.png --caption
python3 compose.py 02 screens/02-reminder-screen.png -o final/02-reminder.png --caption
python3 compose.py 03 screens/03-abilities-screen.png -o final/03-abilities.png --caption
python3 compose.py 04 screens/04-onboarding-screen.png -o final/04-onboarding.png --caption
python3 compose.py 05 screens/05-dark-screen.png -o final/05-dark.png --caption
python3 compose.py 07 screens/07-open-app-screen.png -o final/07-open-app.png --caption
python3 compose.py 08 screens/08-safety-screen.png -o final/08-safety.png --caption
# parked: python3 compose.py 06 -o later/06-roster.png --caption --slot-name 1=Maya
```

- `app/src/test/.../store/StoreScreenCaptureTest.kt` is opt-in: without `STORE_CAPTURES_OUT` it skips,
  so `verify.sh` never writes files. It renders 1080x2184 app windows (360x728 dp, xxhdpi) and Maya's
  overlay sprite with her window position.
- `design/scripts/make_store_captures.py` adds an 84 px status bar ("9:00", signal, wifi, battery) to
  make 1080x2268 phone screens in `screens/`, and draws the brand-free home screen for frame 01.
- The chat footer is the real `BuildInfo.aboutLine` (version + commit + build time), the same line a
  release build of that commit shows (no build-type suffix). Capture from a clean tree so it doesn't
  read `-dirty`. It is kept on purpose (RETAKE-NATIVE.md, "Chat-frame footer").
- "tomorrow" is relative to the day you run it; the cards print "9:00 AM tomorrow" / "3:00 PM tomorrow"
  so the frames don't date.

`later/` holds frames set aside: the old AI-chat frame 01 (until chat-native lands) and the roster frame 06 (until more companions are approved); see its README.

## Manual fallback (any image editor)

1. Open the template PNG (1080x1920).
2. Paste the capture as a new layer, scale it proportionally until it covers
   680x1428 and position it at x=200, y=410 (crop/mask the overflow).
3. Mask it with a rounded rectangle of the same rect, radius 56 px; optionally redraw the camera
   pill: 120x20 px, radius 10, colour #1E1A28, at x=480, y=424.
4. Caption: Poppins Bold 68 px (smaller if needed, min ~48), white #FFFFFF, 3 px outside stroke
   #6B4FA8, centered in x=70..1010, y=96..356, max 2 lines.
5. Export as PNG or JPEG, RGB, 1080x1920, no transparency.
Roster: paste portraits into the circles listed in `templates.json` (`slots[].portrait`) and type
names in the `name` boxes (Poppins Bold 40, #6B4FA8).

Caption copy is placeholder; see CAPTIONS.md.
