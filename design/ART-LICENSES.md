# Art licenses and provenance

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
| app/src/main/res/drawable-nodpi/ic_launcher_face_fg.png / _bg.png, design/ic_launcher_play_512.png, design/adaptive-preview.png | Face crop of the matted base image plus a lavender-to-mint gradient, by `design/scripts/make_icon.py`. | 2026-10-29 |
| design/previews/avatar.gif | Preview of the two sprite loops (`make_sprites.py`). | 2026-10-29 |
| design/previews/avatar-states.gif | Preview of the think and celebrate loops (`make_sprites.py`). | 2026-10-29 |
| design/previews/avatar-states-2.gif | Preview of the wave, concerned and sleepy loops (`make_sprites.py`). | 2026-10-29 |
| design/play_feature_graphic_1024x500.png | Play feature graphic: avatar matte over a lavender-to-mint gradient with stars and thought dots, by `design/scripts/make_feature_graphic.py`. No text (name not final). | 2026-10-29 |
| design/previews/theme-preview.png | Review mock of splash and chat bubbles, light and dark (`make_theme_preview.py`, Poppins font, OFL). Not shipped. | 2026-10-29 |
| app/src/main/res/drawable/splash_face.xml | Splash icon; reuses `ic_launcher_face_fg.png`. | 2026-10-29 |
| design/previews/onboarding-mock.jpg | Review mock of the four onboarding screens from shipped sprite frames (`make_onboarding_mock.py`, Poppins, OFL). Not shipped; the onboarding screens themselves add no new image assets. | 2026-10-29 |
| design/raw/fullbody-side-raw.jpg, design/raw/fullbody-front-raw.jpg, design/raw/sit-front-raw.jpg | Original, AI-generated with GenerateImage using base-open-raw.jpg (side and front) or the front view (sit) as the reference. Outfit unchanged plus full-length dark jeans and white sneakers. Commercial-use terms unconfirmed (same as the base). | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_walk_left.png (10 frames, 192x256, 12 fps) | Cut-out animation of fullbody-side-raw.jpg by `design/scripts/make_walk_sprites.py`: body, near arm, thighs, shins and feet split and posed per frame, far limbs shaded copies, feet locked to the ground line. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_walk_right.png (10 frames, 192x256, 12 fps) | Horizontal mirror of avatar_walk_left.png. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_turn.png (3 frames, 192x256, 8 fps) | Left-facing side, front, right-facing side stills from the same references. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_stand.png (12 frames, 192x256, 8 fps) | fullbody-front-raw.jpg with a breathing stretch and one blink frame. | 2026-10-29 |
| avatar/src/main/assets/sprites/avatar_sit.png (12 frames, 192x256, 6 fps) | sit-front-raw.jpg with a breathing stretch and one blink frame; seat line at y=155. | 2026-10-29 |
| design/previews/avatar-walk.gif | Preview of walk, turn, stand and sit (`make_walk_sprites.py`). | 2026-10-29 |
