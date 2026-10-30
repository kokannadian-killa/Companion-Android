# Art licenses and provenance

Source → derived map and rights status for every GenerateImage image: `docs/ART_PROVENANCE.md`.

Everything here is **original art made for this app**. Nothing is copied, cropped or traced from Lillith-Desktop-Avatar or any other Lillith/DemonOS asset.

**Tool:** GenerateImage (Grok Bot's built-in image generator). Its license and commercial-use terms are **not stated**, so **Ko must confirm commercial rights before a paid release.** Post-processing was done with Pillow, numpy/scipy and pngquant (scripts in `design/scripts/`).

| File | How it was made | Date |
|---|---|---|
| design/raw/style-sheet-v1-raw.jpg, design/style-sheet.png, design/style-sheet-preview.jpg | GenerateImage, text only. Prompt: original cute clearly adult woman, playful mischievous smirk, small rounded coral horns, lavender bob with mint streak, amber eyes, modest oversized mint and cream hoodie with star patch, jeans, sneakers, no cleavage, nothing suggestive; front + 3/4 views, four expressions, palette swatches; bright pastel 2D cel-shaded, family-friendly. | 2026-10-29 |
| design/raw/base-open-raw.jpg | GenerateImage with the style sheet as reference. Prompt: same character, upper body facing viewer, friendly closed-mouth smile, plain white background, fully clothed. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_idle.png (12 frames, 384x512, 8 fps) | Derived from base-open-raw.jpg by `design/scripts/make_sprites.py`: white background keyed out, breathing bob, one blink frame painted with Pillow. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_talk.png (8 frames, 384x512, 10 fps) | Same base; mouth shapes drawn with Pillow by `make_sprites.py`. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_think.png (12 frames, 384x512, 6 fps) | Same base; eyes nudged up-right, small head tilt and three thought dots drawn with Pillow by `make_sprites.py`. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_celebrate.png (10 frames, 384x512, 12 fps) | Same base; closed happy eyes, open smile, hop and sparkles drawn with Pillow by `make_sprites.py`. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_concerned.png (10 frames, 384x512, 8 fps) | Same base; eyes glance down-left, small worried mouth, head tilt and sweat drop drawn with Pillow by `make_sprites.py`. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_sleepy.png (16 frames, 384x512, 6 fps) | Same base; closed eyes, slow breathing bob, drifting z's (Poppins Bold, OFL) by `make_sprites.py`. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_wave.png (12 frames, 384x512, 10 fps) | Same base plus a separately generated waving forearm (`design/raw/wave-arm-raw.jpg`), matted and swung from the elbow by `make_sprites.py`. | 2026-10-29 |
| design/raw/wave-arm-raw.jpg | Original, AI-generated with GenerateImage using the base image as a style reference. Commercial-use terms unconfirmed (same as the base). | 2026-10-29 |
| app/src/main/res/drawable-nodpi/ic_launcher_face_fg.png / _bg.png, design/ic_launcher_play_512.png, design/adaptive-preview.png, docs/store-assets/hi-res-icon-512x512.png | v2 (store assets): base-open-raw.jpg matted in code; head (horns to chin) scaled to sit inside the 66dp safe-zone circle with the hood bleeding off the bottom; bright lavender → periwinkle → mint gradient with a soft glow and stars, by `design/scripts/make_store_assets.py` (`make_icon.py` is now a shim). No new GenerateImage call. Pending Ko's commercial-use confirmation. | 2026-10-29 |
| app/src/main/res/drawable/ic_launcher_monochrome.xml | Themed-icon layer: the hand-written ic_stat_companion path scaled into the safe zone. Not AI-generated. | 2026-10-29 |
| design/previews/avatar.gif | Preview of the two sprite loops (`make_sprites.py`). | 2026-10-29 |
| design/previews/avatar-states.gif | Preview of the think and celebrate loops (`make_sprites.py`). | 2026-10-29 |
| design/previews/avatar-states-2.gif | Preview of the wave, concerned and sleepy loops (`make_sprites.py`). | 2026-10-29 |
| design/play_feature_graphic_1024x500.png, docs/store-assets/feature-graphic-1024x500.png | v2: base-open-raw.jpg upper body over a bright lavender → periwinkle → mint gradient, with code-drawn chat bubbles (dots, bell, check), stars and a soft shadow, by `design/scripts/make_store_assets.py`. No text (name not final). 24-bit RGB, no alpha. Pending Ko's commercial-use confirmation. | 2026-10-29 |
| design/previews/theme-preview.png | Review mock of splash and chat bubbles, light and dark (`make_theme_preview.py`, Poppins font, OFL). Not shipped. | 2026-10-29 |
| app/src/main/res/drawable/splash_face.xml | Splash icon; reuses `ic_launcher_face_fg.png`. | 2026-10-29 |
| design/previews/onboarding-mock.jpg | Review mock of the four onboarding screens from shipped sprite frames (`make_onboarding_mock.py`, Poppins, OFL). Not shipped; the onboarding screens themselves add no new image assets. | 2026-10-29 |
| design/raw/fullbody-side-raw.jpg, design/raw/fullbody-front-raw.jpg, design/raw/sit-front-raw.jpg | Original, AI-generated with GenerateImage using base-open-raw.jpg (side and front) or the front view (sit) as the reference. Outfit unchanged plus full-length dark jeans and white sneakers. Commercial-use terms unconfirmed (same as the base). | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_walk_left.png (10 frames, 192x256, 12 fps) | Cut-out animation of fullbody-side-raw.jpg by `design/scripts/make_walk_sprites.py`: body, near arm, thighs, shins and feet split and posed per frame, far limbs shaded copies, feet locked to the ground line. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_walk_right.png (10 frames, 192x256, 12 fps) | Same puppet as avatar_walk_left.png with the star patch inpainted out of the torso (it is on her far, left side when she faces right), then mirrored. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_turn.png (5 frames, 192x256, 10 fps) | Left side, 3/4 left, front, 3/4 right, right side stills from the side, three-quarter and front references. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_stand.png (12 frames, 192x256, 8 fps) | fullbody-front-raw.jpg with a breathing stretch and one blink frame. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_sit.png (12 frames, 192x256, 6 fps) | sit-front-raw.jpg with a breathing stretch, one blink frame and a small alternating lower-leg swing; seat line at y=155. | 2026-10-29 |
| design/raw/threequarter-left-raw.jpg, design/raw/threequarter-right-raw.jpg | Original, AI-generated with GenerateImage using the front and side views as references. Commercial-use terms unconfirmed (same as the base). | 2026-10-29 |
| design/raw/held-front-raw.jpg | Original, AI-generated with GenerateImage using the front view as the reference (front view, arms loose, as if lifted by the hood; no hand shown). Commercial-use terms unconfirmed. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_tap.png (6 frames, 192x256, 12 fps) | Front view hop: squash, lift, happy closed eyes and Pillow-drawn sparkles at the peak, landing squash. | 2026-10-29 |
| design/raw/held-toes-raw.jpg | Original, AI-generated with GenerateImage using held-front-raw.jpg as the reference (lifted by the hood, legs hanging; no hand shown). Commercial-use terms unconfirmed. | 2026-10-29 |
| design/raw/asking-front-raw.jpg | Original, AI-generated with GenerateImage using the front view as the reference (holding a small blank card at her chest, hopeful smile; no text). Commercial-use terms unconfirmed. | 2026-10-29 |
| design/raw/sleepy-sit-raw.jpg | Original, AI-generated with GenerateImage using sit-front-raw.jpg as the reference (same sitting pose, eyes closed, head tilted). Commercial-use terms unconfirmed. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_held.png (8 frames, 192x256, 8 fps) | held-toes-raw.jpg with the shoes re-drawn toes-down (tapered and turned in code, normal shoe length since the store-assets polish), swaying about the grab point (96,48) with the legs trailing slightly. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_asking.png (8 frames, 192x256, 8 fps) | asking-front-raw.jpg with a big bold Poppins '?' on a lavender-tinted card (no words), a 7° curious head tilt (smooth warp), a '?' thought bubble that bobs beside her head, upper-body breathing bob and one blink. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_sleepy_overlay.png (12 frames, 192x256, 4 fps) | sleepy-sit-raw.jpg aligned to the SIT seat line (y=155), slow breathing and Poppins 'z's rising as in avatar_sleepy.png. | 2026-10-29 |
| design/previews/avatar-walk.gif | Preview of walk, turn, tap, stand, sit, held, asking and sleepy overlay (`make_walk_sprites.py`). | 2026-10-29 |
