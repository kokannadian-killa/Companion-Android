# Assets

Where every art, audio and branding asset in this repo came from, and its rights. Add a row for every new asset.

**Shipping today:** Maya only. The live avatar strips are `avatar/src/main/assets/sprites/` and `avatar_sprites.json`. Juno, Kai and Rowan have no art of their own on this branch (roster gate: only Maya is selectable). Anything for those three, for Maya v2, for roster sheet v2, or under `design/roster-gestures/` is **staged / not shipping**. The code-drawn Juno stills under `design/roster-juno/` on this branch are staged too; the AI-made roster sets are tracked on unmerged branches — see [Staged art (not shipping)](#staged-art-not-shipping) at the bottom. Do not treat those as live assets.

| Area | Files | Source | Rights |
|---|---|---|---|
| Avatar art — **Maya, shipping** (M1 base; M2 think and celebrate; M3 concerned, sleepy and wave; wave-strip polish widens the forearm and adds a soft outline) | `avatar/src/main/assets/sprites/*` (incl. `avatar_sprites.json`), Maya sources under `design/raw/` and their derived previews listed in `design/ART-LICENSES.md` | Original, AI-generated with GenerateImage, then processed in-house. Details in `design/ART-LICENSES.md`. | Made for this app. GenerateImage's commercial-use terms are unconfirmed; Ko must confirm before a paid release. |
| Play feature graphic and splash | `docs/store-assets/feature-graphic-1024x500.png` (store upload copy), `design/play_feature_graphic_1024x500.png`, `app/src/main/res/drawable/splash_face.xml` | Built from the avatar base art by `design/scripts/make_store_assets.py` (see `design/ART-LICENSES.md`, `docs/ART_PROVENANCE.md`). | Same as avatar art: pending Ko's commercial-use confirmation. |
| Launcher icon (adaptive: fg, bg, monochrome; square and round) | `app/src/main/res/drawable-nodpi/ic_launcher_face_*.png`, `app/src/main/res/drawable/ic_launcher_{foreground,background,monochrome}.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher{,_round}.xml`, `docs/store-assets/hi-res-icon-512x512.png`, `design/ic_launcher_play_512.png` | Face, hair and horns only (no hoodie; bob flare tapered slightly) filling the 66dp safe circle, on a lavender-to-mint gradient, by `make_store_assets.py`; the 512 store icon uses the same layer. Monochrome layer is the hand-written `ic_stat_companion` vector. | Face/bg: same as avatar art, pending Ko. Monochrome vector: ours. |
| Store assets audit and alt text (2026-11-15, text and tooling only) | `docs/store-assets/AUDIT.md`, `docs/store-assets/ALT-TEXT.md`, `design/scripts/check_store_assets.py` | Hand-written; the script only reads the listing graphics and icons and checks them against Play's rules. No image created or modified. | Ours. |

## Onboarding spot illustrations (:app res, shown on the onboarding pages)

| Asset | Source | Rights |
|---|---|---|
| app/src/main/res/drawable-nodpi/onboarding_spot_welcome.webp, onboarding_spot_reminders.webp, onboarding_spot_ask_first.webp (480x480, transparent) | Composed by design/scripts/make_onboarding_spots.py from existing art only (wave strip frame, base bust, asking-front card pose) plus code-drawn bell, clock, check card, disc and stars. No new GenerateImage calls. `res/raw/keep_onboarding_spots.xml` keeps them until onboarding uses them | Inherit the GenerateImage sources' status: pending Ko's commercial-use confirmation |

Full source → derived map: `docs/ART_PROVENANCE.md`.

No Lillith-Desktop-Avatar assets are used (they're CC BY-NC 4.0 and a project decision excludes them).

## Play Store screenshots (design/store/ placeholders are superseded; upload set is docs/store-assets/screenshots/final/)

| Asset | Source | Rights |
|---|---|---|
| design/store/01-chat.png … 05-dark.png (1080x1920) | Composed by design/scripts/make_store_screens.py from our own avatar sprite strips (avatar_talk, avatar_celebrate, avatar_wave, avatar_think) and the app theme colors; mock UI, placeholder copy, no app name | Ours; inherits the avatar base image's GenerateImage terms (commercial use still to be confirmed by Ko). Font: Poppins, SIL Open Font License 1.1 |
| design/previews/store-screens-contact.jpg | Contact sheet of the five frames for review | Same as above |
| docs/store-assets/screenshots/final/01-chat.png … 05-dark.png, 07-open-app.png, 08-safety.png (1080x1920 upload set; 06-roster parked in later/) and screens/01-…05-, 07-, 08-*-screen.png (1080x2268 phone screens) | Real renders of the current build: StoreScreenCaptureTest (Robolectric native graphics) draws the shipped chat, onboarding and Settings > Safety & reports Composables, driven through the real ChatSession / IntentParser / approval cards, and Maya's overlay sprite; design/scripts/make_store_captures.py adds only system chrome (status bar; frame 01's brand-free home screen and the reminder heads-up with AndroidReminderNotifier's words); compose.py frames and captions them (CAPTIONS.md). Maya only; no new image generation. 2026-10-30: 02, 05 and 07 re-rendered from capture commit 4fb441e (07 retake; 02 without the AI-banner sliver); no art changed. 2026-11-17 (release-art audit, `feature/release-art-fixes`): all seven re-rendered from capture commit a069eda; 02, 05 and 07 changed (current chat UI: the reply-bubble ⋮ menu and the Mic button; footer `Maya 0.0.1+a069eda · built 2026-11-17 10:23 UTC`), 01, 03, 04 and 08 came out byte-identical; no art changed, nothing generated | App UI and code-drawn chrome: ours. Maya (sprites, onboarding spots, launcher icon, notification face) inherits the avatar base image's GenerateImage terms (AI art, pending Ko's rights decision). Fonts: Roboto (status bar / home screen) and Poppins (captions), SIL OFL 1.1 |
| 2026-10-30 native retake: final/ and screens/ 02-reminder, 03-abilities, 04-onboarding, 05-dark, 08-safety | Re-rendered by the same pipeline from capture commit `15b90fd` (05 again at `556e9a4` for the #157/#168 calendar wording; release copy and the capture-only release AI banner; RETAKE-NATIVE.md); 01 and 07 unchanged | Unchanged: same shipped Maya assets, no new or edited art, no image generation. AI art still pending Ko's rights decision |
| docs/store-assets/screenshots/later/01-chat-ai-replies.png | Copy of design/store/01-chat.png (AI-chat mock), set aside until chat-native lands; not for upload | Same as design/store/ |
| docs/store-assets/screenshots/01-chat.png … 08-safety.png (1080x1920 empty frame templates; 07/08 added 2026-10-30), templates.json, CAPTIONS.md, compose.py | Templates drawn in code by design/scripts/make_screenshot_templates.py (gradient, stars, phone mock, empty screen pattern, empty caption slot, roster cards); compose.py drops real device captures in. Roster slot 1 carries Maya's bust from the shipped avatar_idle strip; slots 2-4 are empty silhouettes. Caption copy in CAPTIONS.md is placeholder; no app name | Code-drawn parts: ours, not AI-generated. Maya in roster slot 1: inherits the avatar base image's GenerateImage terms (pending Ko's commercial-use confirmation). Font: Poppins, SIL OFL 1.1 |

## Notification art (:actions res)

| Asset | Source | Rights |
|---|---|---|
| actions/src/main/res/drawable/ic_stat_companion.xml (24dp vector small icon) | Hand-drawn vector path (horns-and-bob silhouette), white on transparent | Ours, made for this app |
| actions/src/main/res/drawable-nodpi/ic_notification_large_face.png (256px circle) | Cropped from our matted base character by design/scripts/make_notification_art.py | Ours; inherits the base image's GenerateImage terms (commercial use still to be confirmed by Ko). Also Maya's face on her companion-picker card (`COMPANION_FACES`, Maya only since the 2026-10-30 roster gate; companions without their own art have no face and aren't selectable) |
| design/previews/notification-art.png | Review preview of both | Same as above |

## Full-body overlay avatar — Maya, shipping (walk, turn, stand, sit, tap, held, asking, sleepy overlay)

| Asset | Source | Rights |
|---|---|---|
| design/raw/fullbody-side-raw.jpg, fullbody-front-raw.jpg, sit-front-raw.jpg, threequarter-left-raw.jpg, threequarter-right-raw.jpg, held-front-raw.jpg, held-toes-raw.jpg, asking-front-raw.jpg, sleepy-sit-raw.jpg | GenerateImage with our own base (design/raw/base-open-raw.jpg) as the reference: same outfit plus dark jeans and white sneakers, plain white background, fully clothed | Ours; GenerateImage commercial-use terms still to be confirmed by Ko |
| avatar/src/main/assets/sprites/avatar_walk_left.png, avatar_walk_right.png, avatar_turn.png, avatar_stand.png, avatar_sit.png, avatar_tap.png, avatar_held.png, avatar_asking.png, avatar_sleepy_overlay.png (192x256 frames) | In-house cut-out animation of those references by design/scripts/make_walk_sprites.py (matte, hip/knee/ankle leg rig with feathered knees, arm swing, star patch painted out for the right-facing walk, sit leg swing, hop, dangle sway with toes-down feet, asking bob with a big drawn '?' on the card, a head-layer tilt (hood stays straight) and a '?' thought bubble, doze with rising z's, blink, breathing), quantized with pngquant. No Lillith clips used | Same as above |
| design/previews/avatar-walk.gif | Review preview of the overlay loops | Same as above |

## Staged art (not shipping)

These sets are **not in the shipped app**. The AI-made roster sets live on unmerged branches and are not in this tree. The code-drawn Juno stills below are on this branch (`feature/art-juno`) only, staged and not wired; they are **superseded** by the AI-made Juno v3 stills further down. When one of them lands on `main`, add a normal asset row and move it out of this section.

**Confirmed absent on `main` (tree check):** `design/roster/`, `design/roster-gestures/`, and `docs/roster-gestures/` have no files on `main`. `design/roster/` lives only on `feature/companions-roster`. `design/roster-gestures/` and `docs/roster-gestures/` live only on draft PR #253 (`feature/roster-gestures`). Do not invent asset rows for those paths.

**PR #253 stays staged / not shipping.** It remains a draft. Ko approved roster sheet v2 in his own words on 2026-12-23; whether #253 goes ahead is Companion Lead's call. No new art and no wire PR (`feature/roster-gestures-wire`) until then.

| Topic | Where it lives today | Status |
|---|---|---|
| Roster sheet v1 / v2 designs (Maya v2, Juno, Kai, Rowan full-body and portrait raws; `design/roster/…`, `design/previews/roster-sheet*.jpg`) | Branch `feature/companions-roster` (e.g. commit `585f3de`); **not** on this branch | Staged. Ko approved roster sheet v2 in his own words on 2026-12-23. Not wired; not selectable. |
| Roster gesture WebP sets (`design/roster-gestures/{maya,juno,kai,rowan}/*.webp`, `docs/roster-gestures/`) | Draft PR #253 (`feature/roster-gestures`); **not** on this branch | Staged, not wired into the app. Procedural Pillow art on that branch; looks follow roster sheet v2 (Ko approved roster sheet v2 in his own words on 2026-12-23). Juno, Kai and Rowan are the names Ko confirmed on 2026-12-23. Still a draft, not shipping. |
| Per-companion gesture wiring (`CompanionGestures`, `gesture_assets.properties`) | Branch `feature/roster-gestures-wire` | Staging wiring; no PR until #253 is on main. Does not ship art by itself. |

Maya's shipping sprites above are unchanged by any of those branches. Shipping on `main` remains Maya only. No Lillith/DemonOS assets are used anywhere.

### Code-drawn Juno stills (superseded, staged, not shipping) — `feature/art-juno`, 2026-12-23

| Files | Source | Rights |
|---|---|---|
| `design/scripts/make_juno.py`; base stills `design/roster-juno/juno_portrait_768.png` (768x768 bust), `juno_stand_192x256.png` (overlay frame, feet y=250, centre x=96), `juno_stand_768x1024_master.png` (4x master) | Drawn entirely in code: SVG paths written by hand, rendered with cairosvg, supersampled and downscaled. No AI pixels: roster sheet v2 (AI-made) was used only as a design brief, and only its printed hex colours were reused. Nothing from Lillith. | Ours, code-drawn, not AI-generated. Staged and not shipping; not wired; Juno is not selectable. |
| Optional layers: `design/roster-juno/juno_portrait_768_horn_left.png`, `juno_portrait_768_horn_right.png`, `juno_portrait_768_halo.png`; overlay layers on one shared 208x272 canvas (the 192x256 frame sits at (8, 12)): `juno_layers_canvas_208x272_1x_horn_left.png`, `juno_layers_canvas_208x272_1x_horn_right.png`, `juno_layers_canvas_208x272_1x_halo.png`, and the 4x copies `juno_layers_canvas_832x1088_4x_{horn_left,horn_right,halo}.png` | Same script, same method. Two optional code-drawn layers, both off by default: full-size plum horns (left and right stored separately so each can scale 0-100% about its own base point) and a thin halo (opacity changes). Horn bases hidden by hair are cut inside the horn files, so the base art is the same in every state. No glow is baked in. | Ours, code-drawn, not AI-generated. Staged and not shipping. |

### AI-made Juno v3 layered stills (staged, not shipping) — `feature/art-juno`, 2026-12-24

Ko chose AI-made art for Juno, Kai and Rowan, in the style of roster sheet v2 and Maya, on 2026-12-23. This replaces the code-drawn Juno stills above, which stay in the tree and are superseded.

| Files | Source | Rights |
|---|---|---|
| `design/raw/juno-ai-portrait-raw-v3.jpg`, `design/raw/juno-ai-fullbody-front-raw-v3.jpg`, `design/raw/juno-ai-horn-raw-v3.jpg` | AI-made with GenerateImage on 2026-12-24, using roster sheet v2 Juno references (portrait and full-body front). The horn is one plum piece, used as the viewer-right horn and mirrored for the viewer-left. | Ko's choice of AI-made art, 2026-12-23. Commercial rights await a lawyer's check of the xAI terms. Staged and not shipping. |
| Base stills `design/roster-juno/juno_ai_v3_stand_192x256.png` (overlay frame, feet y=250, centre x=96), `juno_ai_v3_stand_768x1024_master.png` (4x), `juno_ai_v3_portrait_768w.png` (768 wide), plus the base copies on the layer canvases `juno_ai_v3_layers_canvas_240x336_1x_base.png`, `juno_ai_v3_layers_canvas_960x1344_4x_base.png`, `juno_ai_v3_portrait_canvas_768x1324_base.png` | Derived from the AI-made raws by `design/scripts/make_juno_ai_v3.py`: white-background matte (border flood fill, enclosed background gaps, edge alpha, white decontamination), premultiplied resize and placement. No horns and no halo; complete with both off. | As the raws above. Staged and not shipping. |
| Horn layers `design/roster-juno/juno_ai_v3_layers_canvas_240x336_1x_horn_{left,right}.png`, `..._1x_horns.png`, the 4x copies `juno_ai_v3_layers_canvas_960x1344_4x_horn*`, and portrait `juno_ai_v3_portrait_canvas_768x1324_horn*` | Derived from the AI-made horn raw by the same script: matted, scaled, mirrored for the left horn, placed at the crown. Optional, off by default; scales from each horn's root toward the dark end. | As the raws above. Staged and not shipping. |
| Halo layers `design/roster-juno/juno_ai_v3_layers_canvas_240x336_1x_halo.png`, `juno_ai_v3_layers_canvas_960x1344_4x_halo.png`, `juno_ai_v3_portrait_canvas_768x1324_halo.png` | Code-drawn by the same script (Pillow ellipse, outline and soft glow). Optional, off by default; opacity rises toward the good end. | Ours, code-drawn. Staged and not shipping. |


| Review preview `design/previews/juno-ai-v3-preview.png` | Composite made by `design/scripts/make_juno_ai_v3.py` from the v3 layers, code-drawn badge and glow mockups, a read-only copy of shipped Maya's first stand frame, and a crop of roster sheet v2 Juno for comparison. | Same rights limits as the AI-made v3 art and roster sheet v2; commercial rights await a lawyer's check of the xAI terms. Staged review only, not shipping. |
Code-drawn parts of v3: the halo, the matting, resizing and placement code, and the badge and glow mockups used only in the review preview (not committed as assets). The base character and the horns are AI-made pixels. See `design/roster-juno/JUNO-AI-V3.md`.
