# Art provenance

One place to see every AI-generated source image in this repo and everything built from it.

> **Status: every row below is _pending Ko's decision on AI art rights_.** All source images were made with
> GenerateImage (Grok Bot's built-in image generator), whose commercial-use terms are not stated. Nothing here
> is from Lillith-Desktop-Avatar or any other third-party art. Ko must confirm the rights (or have the art
> redrawn) before a paid release.

Per-file details (prompts, dates, processing) live in [`design/ART-LICENSES.md`](../design/ART-LICENSES.md); the
area-level rights table is [`ASSETS.md`](../ASSETS.md). This file only maps **source → derived** and doesn't repeat them.

## GenerateImage sources (in `design/raw/`, and `design/roster/<id>/raw/` for the roster proposal)

| Source image | Reference used | Feeds | Rights |
|---|---|---|---|
| `style-sheet-v1-raw.jpg` | text only | `design/style-sheet.png`, `design/style-sheet-preview.jpg`; reference for `base-open-raw.jpg` | Pending Ko |
| `base-open-raw.jpg` | style sheet | Bust sprites (`avatar_idle/talk/think/celebrate/concerned/sleepy/wave.png`); launcher icon (`ic_launcher_face_fg.png` face-only layer, `_bg.png`); onboarding spots `onboarding_spot_reminders` (bust) and `onboarding_spot_welcome` (via the wave strip); splash (`splash_face.xml` reuses the fg); Play hi-res icon and feature graphic (`docs/store-assets/*`, `design/ic_launcher_play_512.png`, `design/play_feature_graphic_1024x500.png`, `design/adaptive-preview.png`); `ic_notification_large_face.png`; reference for every full-body source below | Pending Ko |
| `wave-arm-raw.jpg` | base | `avatar_wave.png` forearm, so also `onboarding_spot_welcome` | Pending Ko |
| `fullbody-side-raw.jpg` | base | `avatar_walk_left.png`, `avatar_walk_right.png`, `avatar_turn.png` | Pending Ko |
| `fullbody-front-raw.jpg` | base | `avatar_stand.png`, `avatar_tap.png`, `avatar_turn.png` | Pending Ko |
| `threequarter-left-raw.jpg`, `threequarter-right-raw.jpg` | front + side | `avatar_turn.png` | Pending Ko |
| `sit-front-raw.jpg` | front | `avatar_sit.png`; reference for `sleepy-sit-raw.jpg` | Pending Ko |
| `held-front-raw.jpg` | front | reference for `held-toes-raw.jpg` | Pending Ko |
| `held-toes-raw.jpg` | held-front | `avatar_held.png` (shoes re-drawn toes-down in code) | Pending Ko |
| `asking-front-raw.jpg` | front | `avatar_asking.png` ('?' card, head-layer tilt and '?' bubble drawn in code); `onboarding_spot_ask_first` (card redrawn with a check) | Pending Ko |
| `sleepy-sit-raw.jpg` | sit | `avatar_sleepy_overlay.png` | Pending Ko |
| `design/roster/maya-v2/raw/fullbody-front-raw.jpg` | `fullbody-front-raw.jpg` + base | `design/roster/maya-v2/maya-v2-front-192x256.png`; reference for the v2 portrait. Proposal only, replaces nothing shipped | Superseded by the `-v2` raw (kept for history); pending Ko |
| `design/roster/maya-v2/raw/portrait-raw.jpg` | v2 full body + base | roster sheet only | Superseded by the `-v2` raw (kept for history); pending Ko |
| `design/roster/juno/raw/fullbody-front-raw.jpg` | `fullbody-front-raw.jpg` + base (style only) | `design/roster/juno/juno-front-192x256.png`; reference for her portrait | Superseded by the `-v2` raw (kept for history); pending Ko |
| `design/roster/juno/raw/portrait-raw.jpg` | Juno full body + base | roster sheet only | Superseded by the `-v2` raw (kept for history); pending Ko |
| `design/roster/kai/raw/fullbody-front-raw.jpg` | `fullbody-front-raw.jpg` + base (style only) | `design/roster/kai/kai-front-192x256.png`; reference for his portrait | Superseded by the `-v2` raw (kept for history); pending Ko |
| `design/roster/kai/raw/portrait-raw.jpg` | Kai full body + base | roster sheet only | Superseded by the `-v2` raw (kept for history); pending Ko |
| `design/roster/rowan/raw/fullbody-front-raw.jpg` | `fullbody-front-raw.jpg` + base (style only) | `design/roster/rowan/rowan-front-192x256.png`; reference for his portrait | Superseded by the `-v2` raw (kept for history); pending Ko |
| `design/roster/rowan/raw/portrait-raw.jpg` | Rowan full body + base | roster sheet only | Superseded by the `-v2` raw (kept for history); pending Ko |
| `design/roster/maya-v2/raw/portrait-raw-v2.jpg` (fix pass) | an unkept first try (smaller eyes, studs, collar) + base | roster sheet v2; reference for the v2 full body | Pending Ko |
| `design/roster/maya-v2/raw/fullbody-front-raw-v2.jpg` (fix pass) | `portrait-raw-v2.jpg` + v1 v2 full body (pose) | `design/roster/maya-v2/maya-v2-front-192x256.png`. Proposal only, replaces nothing shipped | Pending Ko |
| `design/roster/juno/raw/fullbody-front-raw-v2.jpg` (fix pass) | `fullbody-front-raw.jpg` (style) + Juno v1 full body | `design/roster/juno/juno-front-192x256.png`; reference for her v2 portrait | Pending Ko |
| `design/roster/juno/raw/portrait-raw-v2.jpg` (fix pass) | Juno v2 full body + base | roster sheet v2 | Pending Ko |
| `design/roster/kai/raw/fullbody-front-raw-v2.jpg` (fix pass) | `fullbody-front-raw.jpg` + base (style only; one unkept earlier try) | `design/roster/kai/kai-front-192x256.png`; reference for his v2 portrait | Pending Ko |
| `design/roster/kai/raw/portrait-raw-v2.jpg` (fix pass) | Kai v2 full body + base | roster sheet v2 | Pending Ko |
| `design/roster/rowan/raw/fullbody-front-raw-v2.jpg` (fix pass) | horn-only edit of an unkept try made from `fullbody-front-raw.jpg` + base (style only; two unkept tries in all) | `design/roster/rowan/rowan-front-192x256.png`; reference for his v2 portrait | Pending Ko |
| `design/roster/rowan/raw/portrait-raw-v2.jpg` (fix pass) | Rowan v2 full body + base | roster sheet v2 | Pending Ko |

## Derived assets (inherit the source's status)

| Derived | Built by | From |
|---|---|---|
| `design/roster/{maya-v2,juno,kai,rowan}/<id>-front-192x256.png` (static front bodies, not shipped; rebuilt in the fix pass from the `-v2` raws), `design/previews/roster-sheet.jpg` (v1 sheet, from the v1 raws) and `design/previews/roster-sheet-v2.jpg` (fix-pass sheet); both sheets also show shipped Maya art | `design/scripts/make_roster_sheet.py` | the roster raws above (+ shipped Maya art on the sheets) |
| `avatar/src/main/assets/sprites/avatar_{idle,talk,think,celebrate,concerned,sleepy,wave}.png` | `design/scripts/make_sprites.py` | base (+ wave-arm) |
| `avatar/src/main/assets/sprites/avatar_{walk_left,walk_right,turn,stand,sit,tap,held,asking,sleepy_overlay}.png` | `design/scripts/make_walk_sprites.py` | full-body sources above |
| `app/src/main/res/drawable-nodpi/ic_launcher_face_fg.png`, `ic_launcher_face_bg.png` (wrapped by `drawable/ic_launcher_foreground.xml` / `ic_launcher_background.xml`, used by `mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`) | `design/scripts/make_store_assets.py` | base |
| `app/src/main/res/drawable/splash_face.xml` | (reuses the launcher fg) | base |
| `app/src/main/res/drawable-nodpi/onboarding_spot_{welcome,reminders,ask_first}.webp` (480x480, transparent; kept by `res/raw/keep_onboarding_spots.xml` until onboarding references them) | `design/scripts/make_onboarding_spots.py` | wave strip frame 7 / base / asking-front |
| `docs/store-assets/hi-res-icon-512x512.png` (same face-only layer as the launcher), `docs/store-assets/feature-graphic-1024x500.png`; design copies `design/ic_launcher_play_512.png`, `design/play_feature_graphic_1024x500.png`, `design/adaptive-preview.png` | `design/scripts/make_store_assets.py` | base |
| `actions/src/main/res/drawable-nodpi/ic_notification_large_face.png` | `design/scripts/make_notification_art.py` | base |
| `design/store/01-…05-*.png`, review previews in `design/previews/` | `make_store_screens.py`, `make_theme_preview.py`, `make_onboarding_mock.py`, sprite scripts | sprite strips / launcher fg |
| `docs/store-assets/screenshots/06-roster.png` (Maya's bust in slot 1 only) | `design/scripts/make_screenshot_templates.py` | `avatar_idle` strip (base) |

## Not AI-generated

| Asset | Source |
|---|---|
| `actions/src/main/res/drawable/ic_stat_companion.xml` | Hand-written vector path |
| `app/src/main/res/drawable/ic_launcher_monochrome.xml` (themed-icon layer) | Same vector path as `ic_stat_companion`, scaled into the 66dp safe zone |
| Icons and bubbles on the feature graphic (bell, check, dots, stars) | Drawn in code by `make_store_assets.py` |
| Bell, clock, check card, disc backdrop and stars on the onboarding spots | Drawn in code by `make_onboarding_spots.py` |
| Screenshot frame templates `docs/store-assets/screenshots/01-…05-*.png` and everything on `06-roster.png` except Maya's bust (gradient, stars, phone mock, screen placeholder pattern, cards, silhouettes, number badges) | Drawn in code by `make_screenshot_templates.py`; composites made with `compose.py` add only the user's own device captures and Poppins captions |
| Poppins font used for drawn '?' / z's / mock text | Google Fonts, SIL Open Font License 1.1 |
