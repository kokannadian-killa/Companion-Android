# Assets

Where every art, audio and branding asset in this repo came from, and its rights. Add a row for every new asset.

| Area | Files | Source | Rights |
|---|---|---|---|
| Avatar art (M1 placeholder character; M2 adds think and celebrate strips; M3 adds concerned, sleepy and wave; wave v2 polish widens the forearm and adds a soft outline) | `avatar/src/main/assets/sprites/*`, `design/*` | Original, AI-generated with GenerateImage, then processed in-house. Details in `design/ART-LICENSES.md`. | Made for this app. GenerateImage's commercial-use terms are unconfirmed; Ko must confirm before a paid release. |
| Play feature graphic and splash | `docs/store-assets/feature-graphic-1024x500.png` (store upload copy), `design/play_feature_graphic_1024x500.png`, `app/src/main/res/drawable/splash_face.xml` | Built from the avatar base art by `design/scripts/make_store_assets.py` (see `design/ART-LICENSES.md`, `docs/ART_PROVENANCE.md`). | Same as avatar art: pending Ko's commercial-use confirmation. |
| Launcher icon (adaptive: fg, bg, monochrome; square and round) | `app/src/main/res/drawable-nodpi/ic_launcher_face_*.png`, `app/src/main/res/drawable/ic_launcher_{foreground,background,monochrome}.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher{,_round}.xml`, `docs/store-assets/hi-res-icon-512x512.png`, `design/ic_launcher_play_512.png` | Face, hair and horns only (no hoodie; bob flare tapered slightly) filling the 66dp safe circle, on a lavender-to-mint gradient, by `make_store_assets.py`; the 512 store icon uses the same layer. Monochrome layer is the hand-written `ic_stat_companion` vector. | Face/bg: same as avatar art, pending Ko. Monochrome vector: ours. |

## Onboarding spot illustrations (:app res, not yet wired)

| Asset | Source | Rights |
|---|---|---|
| app/src/main/res/drawable-nodpi/onboarding_spot_welcome.webp, onboarding_spot_reminders.webp, onboarding_spot_ask_first.webp (480x480, transparent) | Composed by design/scripts/make_onboarding_spots.py from existing art only (wave strip frame, base bust, asking-front card pose) plus code-drawn bell, clock, check card, disc and stars. No new GenerateImage calls. `res/raw/keep_onboarding_spots.xml` keeps them until onboarding uses them | Inherit the GenerateImage sources' status: pending Ko's commercial-use confirmation |

Full source → derived map: `docs/ART_PROVENANCE.md`.

No Lillith-Desktop-Avatar assets are used (they're CC BY-NC 4.0 and a project decision excludes them).

## Play Store screenshots (design/store/, placeholder)

| Asset | Source | Rights |
|---|---|---|
| design/store/01-chat.png … 05-dark.png (1080x1920) | Composed by design/scripts/make_store_screens.py from our own avatar sprite strips (avatar_talk, avatar_celebrate, avatar_wave, avatar_think) and the app theme colors; mock UI, placeholder copy, no app name | Ours; inherits the avatar base image's GenerateImage terms (commercial use still to be confirmed by Ko). Font: Poppins, SIL Open Font License 1.1 |
| design/previews/store-screens-contact.jpg | Contact sheet of the five frames for review | Same as above |
| docs/store-assets/screenshots/01-chat.png … 06-roster.png (1080x1920 empty frame templates), templates.json, CAPTIONS.md, compose.py | Templates drawn in code by design/scripts/make_screenshot_templates.py (gradient, stars, phone mock, empty screen pattern, empty caption slot, roster cards); compose.py drops real device captures in. Roster slot 1 carries Maya's bust from the shipped avatar_idle strip; slots 2-4 are empty silhouettes. Caption copy in CAPTIONS.md is placeholder; no app name | Code-drawn parts: ours, not AI-generated. Maya in roster slot 1: inherits the avatar base image's GenerateImage terms (pending Ko's commercial-use confirmation). Font: Poppins, SIL OFL 1.1 |

## Notification art (:actions res)

| Asset | Source | Rights |
|---|---|---|
| actions/src/main/res/drawable/ic_stat_companion.xml (24dp vector small icon) | Hand-drawn vector path (horns-and-bob silhouette), white on transparent | Ours, made for this app |
| actions/src/main/res/drawable-nodpi/ic_notification_large_face.png (256px circle) | Cropped from our matted base character by design/scripts/make_notification_art.py | Ours; inherits the base image's GenerateImage terms (commercial use still to be confirmed by Ko) |
| design/previews/notification-art.png | Review preview of both | Same as above |

## Full-body overlay avatar (walk, turn, stand, sit, tap, held, asking, sleepy overlay)

| Asset | Source | Rights |
|---|---|---|
| design/raw/fullbody-side-raw.jpg, fullbody-front-raw.jpg, sit-front-raw.jpg, threequarter-left-raw.jpg, threequarter-right-raw.jpg, held-front-raw.jpg, held-toes-raw.jpg, asking-front-raw.jpg, sleepy-sit-raw.jpg | GenerateImage with our own base (design/raw/base-open-raw.jpg) as the reference: same outfit plus dark jeans and white sneakers, plain white background, fully clothed | Ours; GenerateImage commercial-use terms still to be confirmed by Ko |
| avatar/src/main/assets/sprites/avatar_walk_left.png, avatar_walk_right.png, avatar_turn.png, avatar_stand.png, avatar_sit.png, avatar_tap.png, avatar_held.png, avatar_asking.png, avatar_sleepy_overlay.png (192x256 frames) | In-house cut-out animation of those references by design/scripts/make_walk_sprites.py (matte, hip/knee/ankle leg rig with feathered knees, arm swing, star patch painted out for the right-facing walk, sit leg swing, hop, dangle sway with toes-down feet, asking bob with a big drawn '?' on the card, a head-layer tilt (hood stays straight) and a '?' thought bubble, doze with rising z's, blink, breathing), quantized with pngquant. No Lillith clips used | Same as above |
| design/previews/avatar-walk.gif | Review preview of the overlay loops | Same as above |

## Companion roster proposal (design/roster/, not shipped)

| Asset | Source | Rights |
|---|---|---|
| design/roster/{maya-v2,juno,kai,rowan}/raw/fullbody-front-raw.jpg, portrait-raw.jpg | GenerateImage (8 images), Maya's base and full-body art as style reference; Juno, Kai and Rowan are new original adult characters (placeholder names); Maya v2 is an adult-read redesign proposal (smaller eyes, fitted jacket). See design/ART-LICENSES.md | Pending Ko's commercial-use decision on GenerateImage art |
| design/roster/{maya-v2,juno,kai,rowan}/raw/fullbody-front-raw-v2.jpg, portrait-raw-v2.jpg (fix pass) | GenerateImage (8 kept of 12 calls), Maya's shipped art as style reference: stronger Maya v2 face change, Juno at ~7.5 heads in Maya's style, Rowan with low back-curling horns and a slimmer build, Kai more mature with tan skin. The v1 raws stay alongside for history. See design/ART-LICENSES.md | Pending Ko's commercial-use decision on GenerateImage art |
| design/roster/{maya-v2,juno,kai,rowan}/<id>-front-192x256.png | Static 192x256 front bodies built by design/scripts/make_roster_sheet.py (now from the -v2 raws). Maya v2 does not replace any shipped sprite until Ko approves | Same as above |
| design/previews/roster-sheet.jpg (v1), roster-sheet-v2.jpg (fix pass, current) | Review sheets by make_roster_sheet.py (Poppins, SIL OFL 1.1) | Same as above |
