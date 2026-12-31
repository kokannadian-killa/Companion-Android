# Art provenance

One place to see every AI-generated source image **that ships on `main`** and everything built from it.

> **Status: every row below is _pending Ko's decision on AI art rights_.** All source images were made with
> GenerateImage (Grok Bot's built-in image generator), whose commercial-use terms are not stated. Nothing here
> is from Lillith-Desktop-Avatar or any other third-party art. Ko must confirm the rights (or have the art
> redrawn) before a paid release.

**Shipping scope:** the map below is **Maya only**. `avatar/src/main/assets/sprites/` and `avatar_sprites.json`
are her live strips. Juno, Kai, Rowan, Maya v2, roster sheet v2 and `design/roster-gestures/` are **staged /
not on this branch / not shipping** (see [`ASSETS.md` § Staged art](../ASSETS.md#staged-art-not-shipping));
they have no rows here because their files are not in this tree.

Per-file details (prompts, dates, processing) live in [`design/ART-LICENSES.md`](../design/ART-LICENSES.md); the
area-level rights table is [`ASSETS.md`](../ASSETS.md). This file only maps **source → derived** and doesn't repeat them.

## GenerateImage sources (Maya shipping; all in `design/raw/`)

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

## Derived assets — Maya shipping (inherit the source's status)

| Derived | Built by | From |
|---|---|---|
| `avatar/src/main/assets/sprites/avatar_{idle,talk,think,celebrate,concerned,sleepy,wave}.png` | `design/scripts/make_sprites.py` | base (+ wave-arm) |
| `avatar/src/main/assets/sprites/avatar_{walk_left,walk_right,turn,stand,sit,tap,held,asking,sleepy_overlay}.png` | `design/scripts/make_walk_sprites.py` | full-body sources above |
| `app/src/main/res/drawable-nodpi/ic_launcher_face_fg.png`, `ic_launcher_face_bg.png` (wrapped by `drawable/ic_launcher_foreground.xml` / `ic_launcher_background.xml`, used by `mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`) | `design/scripts/make_store_assets.py` | base |
| `app/src/main/res/drawable/splash_face.xml` | (reuses the launcher fg) | base |
| `app/src/main/res/drawable-nodpi/onboarding_spot_{welcome,reminders,ask_first}.webp` (480x480, transparent; kept by `res/raw/keep_onboarding_spots.xml` until onboarding references them) | `design/scripts/make_onboarding_spots.py` | wave strip frame 7 / base / asking-front |
| `docs/store-assets/hi-res-icon-512x512.png` (same face-only layer as the launcher), `docs/store-assets/feature-graphic-1024x500.png`; design copies `design/ic_launcher_play_512.png`, `design/play_feature_graphic_1024x500.png`, `design/adaptive-preview.png` | `design/scripts/make_store_assets.py` | base |
| `actions/src/main/res/drawable-nodpi/ic_notification_large_face.png` (also Maya's picker-card face; not used for any other companion since the 2026-10-30 roster gate) | `design/scripts/make_notification_art.py` | base |
| `design/store/01-…05-*.png`, review previews in `design/previews/` | `make_store_screens.py`, `make_theme_preview.py`, `make_onboarding_mock.py`, sprite scripts | sprite strips / launcher fg |
| `docs/store-assets/screenshots/final/01-…05-, 07-, 08-*.png`, `screens/01-…05-, 07-, 08-*-screen.png`, parked `later/06-roster.png` (Maya via shipped assets: chat avatar strips, overlay `avatar_stand`, onboarding spots, launcher face, notification face, roster bust; 08 has no Maya art) | `StoreScreenCaptureTest` (app renders) → `design/scripts/make_store_captures.py` (chrome) → `compose.py` | sprite strips / onboarding spots / launcher fg / notification face (base); pending Ko's AI-art rights decision. 2026-10-30: 02, 03, 04, 05 and 08 re-rendered (native retake, capture commit `15b90fd`; 05 again at `556e9a4`); 02, 05 and 07 re-rendered at `4fb441e` (07 retake); 2026-11-17: all seven re-rendered at `a069eda` (release-art audit), only 02, 05 and 07 changed (current chat UI); no art changed, nothing generated |
| `docs/store-assets/screenshots/later/01-chat-ai-replies.png` (copy, not for upload) | copy of `design/store/01-chat.png` | sprite strips |
| `docs/store-assets/screenshots/06-roster.png` (Maya's bust in slot 1 only) | `design/scripts/make_screenshot_templates.py` | `avatar_idle` strip (base) |

## Not AI-generated

| Asset | Source |
|---|---|
| `actions/src/main/res/drawable/ic_stat_companion.xml` | Hand-written vector path |
| `app/src/main/res/drawable/ic_launcher_monochrome.xml` (themed-icon layer) | Same vector path as `ic_stat_companion`, scaled into the 66dp safe zone |
| Icons and bubbles on the feature graphic (bell, check, dots, stars) | Drawn in code by `make_store_assets.py` |
| Bell, clock, check card, disc backdrop and stars on the onboarding spots | Drawn in code by `make_onboarding_spots.py` |
| Screenshot frame templates `docs/store-assets/screenshots/01-…05-*.png`, `07-open-app.png`, `08-safety.png` and everything on `06-roster.png` except Maya's bust (gradient, stars, phone mock, screen placeholder pattern, cards, silhouettes, number badges) | Drawn in code by `make_screenshot_templates.py`; composites made with `compose.py` add only the user's own device captures and Poppins captions |
| Status bar, home-screen wallpaper, placeholder dock icons, heads-up notification card and nav pill in the store screenshots (`screens/`, `final/`) | Drawn in code by `make_store_captures.py` (Roboto, SIL OFL 1.1); the app UI inside is a real render, not drawn |
| Poppins font used for drawn '?' / z's / mock text | Google Fonts, SIL Open Font License 1.1 |
| Store assets audit (2026-11-15): `docs/store-assets/AUDIT.md`, `docs/store-assets/ALT-TEXT.md`, `design/scripts/check_store_assets.py` | Text and a read-only Pillow check script, written by hand; no image made or changed, no font used. Every listing graphic and icon was checked against Play's current rules and none needed a new or redrawn file ([AUDIT.md](store-assets/AUDIT.md)) |

## Staged art (not on this branch)

No provenance rows for Juno, Kai, Rowan, Maya v2, roster sheet v2, or the roster gesture sets: those assets
are not present on `main`. **Confirmed absent on `main`:** `design/roster/`, `design/roster-gestures/`, and
`docs/roster-gestures/` (no files under those paths). They remain on unmerged branches only —
`design/roster/` on `feature/companions-roster`; `design/roster-gestures/` and `docs/roster-gestures/` on
draft PR #253 (`feature/roster-gestures`); wiring on `feature/roster-gestures-wire` (no PR until #253 is on
main). **#253 stays a draft / not shipping.** Ko approved roster sheet v2 in his own words on 2026-12-23. See
[`ASSETS.md` § Staged art](../ASSETS.md#staged-art-not-shipping). When they land, add source → derived rows here.

## Code-drawn staged art (not from GenerateImage; superseded Juno stills)

| Source | Feeds | Status |
|---|---|---|
| `design/scripts/make_juno.py` (hand-written SVG paths, no image input) | `design/roster-juno/juno_portrait_768.png`, `design/roster-juno/juno_stand_192x256.png`, `design/roster-juno/juno_stand_768x1024_master.png` (base Juno, complete with layers off) | Code-drawn, no AI pixels; design brief follows roster sheet v2. Staged and not shipping. |
| same script | Optional horn layer, left and right: `design/roster-juno/juno_portrait_768_horn_{left,right}.png`, `juno_layers_canvas_208x272_1x_horn_{left,right}.png`, `juno_layers_canvas_832x1088_4x_horn_{left,right}.png` | Optional code-drawn layer, scales 0-100% about each horn's base point, off by default. No AI pixels. Staged and not shipping. |
| same script | Optional halo layer: `design/roster-juno/juno_portrait_768_halo.png`, `juno_layers_canvas_208x272_1x_halo.png`, `juno_layers_canvas_832x1088_4x_halo.png` | Optional code-drawn layer, opacity changes, off by default. No AI pixels. Staged and not shipping. |

## AI-made staged Juno v3 art (`feature/art-juno`, not shipping)

| Source | Feeds | Status |
|---|---|---|
| GenerateImage, 2026-12-24, from roster sheet v2 Juno references: `design/raw/juno-ai-portrait-raw-v3.jpg`, `design/raw/juno-ai-fullbody-front-raw-v3.jpg`, `design/raw/juno-ai-horn-raw-v3.jpg` | Base stills and horn layers `design/roster-juno/juno_ai_v3_*`, via `design/scripts/make_juno_ai_v3.py` (matte, resize, place) | AI-made, Ko's choice on 2026-12-23. Commercial rights await a lawyer's check of the xAI terms. Staged and not shipping. |
| `design/scripts/make_juno_ai_v3.py` (Pillow drawing, no image input) | Halo layers `design/roster-juno/juno_ai_v3_*_halo.png`; badge and glow mockups in the review preview only | Code-drawn. Staged and not shipping. |
| v3 layers, code-drawn mockups, read-only Maya stand frame and roster sheet v2 Juno crop | `design/previews/juno-ai-v3-preview.png` | Review preview only. Commercial rights await a lawyer's check of the xAI terms. Staged and not shipping. |

The code-drawn Juno rows above (`make_juno.py`) are superseded by these v3 files and kept in the tree.
