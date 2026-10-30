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
| 06-roster.png | "Meet the companions": 4 numbered cards, Maya in slot 1, slots 2-4 empty | No capture; portraits per slot |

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

Re-render the templates (overwrites the 6 PNGs and templates.json):
`python3 design/scripts/make_screenshot_templates.py` (needs numpy + Pillow and Poppins).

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
