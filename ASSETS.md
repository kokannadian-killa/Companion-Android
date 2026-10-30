# Assets

Where every art, audio and branding asset in this repo came from, and its rights. Add a row for every new asset.

| Area | Files | Source | Rights |
|---|---|---|---|
| Avatar art (M1 placeholder character; M2 adds think and celebrate strips; M3 adds concerned, sleepy and wave; wave v2 polish widens the forearm and adds a soft outline) | `avatar/src/main/assets/sprites/*`, `design/*` | Original, AI-generated with GenerateImage, then processed in-house. Details in `design/ART-LICENSES.md`. | Made for this app. GenerateImage's commercial-use terms are unconfirmed; Ko must confirm before a paid release. |
| Play feature graphic and splash | `design/play_feature_graphic_1024x500.png`, `app/src/main/res/drawable/splash_face.xml` | Built from the avatar base art (see `design/ART-LICENSES.md`). | Same as avatar art. |
| Launcher icon | `app/src/main/res/drawable-nodpi/ic_launcher_face_*.png`, `design/ic_launcher_play_512.png` | Face crop of the avatar base art. | Same as avatar art. |

No Lillith-Desktop-Avatar assets are used (they're CC BY-NC 4.0 and a project decision excludes them).

## Play Store screenshots (design/store/, placeholder)

| Asset | Source | Rights |
|---|---|---|
| design/store/01-chat.png … 05-dark.png (1080x1920) | Composed by design/scripts/make_store_screens.py from our own avatar sprite strips (avatar_talk, avatar_celebrate, avatar_wave, avatar_think) and the app theme colors; mock UI, placeholder copy, no app name | Ours; inherits the avatar base image's GenerateImage terms (commercial use still to be confirmed by Ko). Font: Poppins, SIL Open Font License 1.1 |
| design/previews/store-screens-contact.jpg | Contact sheet of the five frames for review | Same as above |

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
| avatar/src/main/assets/sprites/avatar_walk_left.png, avatar_walk_right.png, avatar_turn.png, avatar_stand.png, avatar_sit.png, avatar_tap.png, avatar_held.png, avatar_asking.png, avatar_sleepy_overlay.png (192x256 frames) | In-house cut-out animation of those references by design/scripts/make_walk_sprites.py (matte, hip/knee/ankle leg rig with feathered knees, arm swing, star patch painted out for the right-facing walk, sit leg swing, hop, dangle sway with toes-down feet, asking bob with a drawn '?' on the card, doze with rising z's, blink, breathing), quantized with pngquant. No Lillith clips used | Same as above |
| design/previews/avatar-walk.gif | Review preview of the overlay loops | Same as above |
