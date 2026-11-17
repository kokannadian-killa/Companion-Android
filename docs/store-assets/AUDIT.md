# Store assets audit: Google Play listing graphics and app icons

**Checked:** 2026-11-17, on `main` @ `017fa118`, branch `feature/release-art-fixes` (release-day re-audit; first audit
2026-11-15 at `d4221f33`, #314). **Working name:** KOKompanion (not locked; see [Swapping the name](#swapping-the-name)).
**Shipping scope:** Maya only.

Re-run the checks any time (read-only, Pillow only, exit 1 on a failed requirement):

```sh
python3 design/scripts/check_store_assets.py
```

## Spec sources (read 2026-11-15)

| Source | What it sets | Page date |
|---|---|---|
| [Play Console Help: Add preview assets to showcase your app (answer 9866151)](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en) | App icon, feature graphic, screenshot requirements; alt text | live page, read 2026-11-15 |
| [Google Play icon design specifications](https://developer.android.com/distribute/google-play/resources/icon-design-specifications) | 512x512, 32-bit PNG, sRGB, ≤ 1024 KB, full square, no shadow (Play masks at 30% radius) | last updated 2026-10-20 |
| [Adaptive icons](https://developer.android.com/develop/ui/views/launch/icon_design_adaptive) | All layers 108x108 dp, logo inside the inner 66x66 dp, monochrome layer for themed icons | last updated 2026-11-10 |
| [Create a notification](https://developer.android.com/develop/ui/views/notifications/build-notification) | `setSmallIcon()` is the only required user-visible content; the small icon is drawn as a white/alpha silhouette | last updated 2026-11-10 |

## Release-day re-audit (2026-11-17)

Every shipped art asset on `main` @ `017fa118`, checked with `check_store_assets.py` (0 FAIL, 1 WARN, the 24-bit design
copy below), Pillow (sizes, modes, sprite strip width = frames x frame width for all 15 entries in `avatar_sprites.json`)
and `rg` for placeholder / TODO / test markers in `app/src/main/res`, `actions/src/main/res`, `avatar/src/main` and the
art docs (none in shipped art; "placeholder" appears only in caption copy, the report address string and superseded
`design/store/` mocks). No asset is a placeholder or a test frame.

| Asset | Status | Paths |
|---|---|---|
| Launcher icon, adaptive (square + round) | **final** (Maya face fg 432x432 RGBA, gradient bg 432x432; `minSdk = 26`, so no legacy mipmap PNGs are needed or shipped) | `app/src/main/res/mipmap-anydpi-v26/ic_launcher{,_round}.xml`, `drawable/ic_launcher_{foreground,background}.xml`, `drawable-nodpi/ic_launcher_face_{fg,bg}.png` |
| Monochrome (themed) icon | **final** (horns-and-bob vector; horn-free variants wait on Ko in draft #319) | `app/src/main/res/drawable/ic_launcher_monochrome.xml` |
| Splash (Android 12+ and pre-12) | **final**: `Theme.Companion.Starting` (parent `Theme.SplashScreen.IconBackground`) sets `windowSplashScreenBackground`, `windowSplashScreenIconBackgroundColor` (light `#E9DDFF`, night `#523A8E`), `windowSplashScreenAnimatedIcon` = the launcher face, `postSplashScreenTheme`; `installSplashScreen()` in `MainActivity` gives API 26–30 the same splash through androidx core-splashscreen. Face sits inside the 2/3 icon circle in both themes | `app/src/main/res/values/themes.xml`, `values{,-night}/colors.xml`, `drawable/splash_face.xml` |
| Notification small icon | **final** (24 dp vector, white only; all `setSmallIcon()` callers use it) | `actions/src/main/res/drawable/ic_stat_companion.xml` |
| Notification large icon / picker face | **final** (256x256) | `actions/src/main/res/drawable-nodpi/ic_notification_large_face.png` |
| Maya's avatar frames | **final**: 16 strips + `avatar_sprites.json` (15 animations); every strip's width matches frames x frame width (busts 384x512, full-body 192x256) | `avatar/src/main/assets/sprites/` |
| Juno, Kai, Rowan avatar frames | **hidden by design**: no art of their own on `main`; only Maya is selectable (roster gate), and a non-selectable companion falls back to Maya's set (`AvatarDescription.kt`). Their sets stay on draft #253 until Ko says yes to roster sheet v2 | none on `main` |
| Onboarding spots | **final** (480x480 RGBA WebP, shown on the onboarding pages) | `app/src/main/res/drawable-nodpi/onboarding_spot_*.webp` |
| Play hi-res icon 512 | **final** (RGBA 512x512, 272 KB) | `docs/store-assets/hi-res-icon-512x512.png` |
| Feature graphic | **final** (RGB 1024x500); optional redo below | `docs/store-assets/feature-graphic-1024x500.png` |
| Phone screenshots (upload set) | **final, refreshed in this PR**: 7 frames re-rendered from capture commit `a069eda`; 02, 05, 07 updated to the current chat UI (reply ⋮ menu, Mic button, new footer); 01, 03, 04, 08 byte-identical | `docs/store-assets/screenshots/final/0{1,2,3,4,5,7,8}-*.png` |
| Roster frame 06, old AI-chat 01 | **hidden by design** (parked in `later/`, not for upload) | `docs/store-assets/screenshots/later/` |
| Screenshot captions and alt text | **text marked placeholder** (signed off for upload by Store/Policy on 2026-10-30, but the files still say "PLACEHOLDER COPY") | `docs/store-assets/screenshots/CAPTIONS.md`, `docs/store-assets/ALT-TEXT.md` |

Why the screenshots were refreshed: a re-render at `017fa118` showed the chat had changed since the 2026-10-30 frames
(reply-bubble ⋮ menu), and the capture test needed a fix first. See
[RETAKE-NATIVE.md, "2026-11-17 re-render"](screenshots/RETAKE-NATIVE.md#2026-11-17-re-render-release-art-audit).

## Audit (2026-11-15, #314)

| Asset | Play requirement | Status | Repo path |
|---|---|---|---|
| Play hi-res app icon | 32-bit PNG (with alpha), 512x512, ≤ 1024 KB, full square, no rounded corners or drop shadow, no ranking/price text | **present OK** (PNG RGBA 512x512, 272 KB, opaque full square, no text) | `docs/store-assets/hi-res-icon-512x512.png` |
| Design copy of the hi-res icon | Same as above if uploaded | **present but non-compliant** for upload: 24-bit RGB (no alpha channel). Same pixels as the upload copy. Not changed; [PLAY_SUBMISSION §3.3](../PLAY_SUBMISSION.md#33-ai-label-on-store-images) now points at the upload copy instead | `design/ic_launcher_play_512.png` |
| Feature graphic | JPEG or 24-bit PNG (no alpha), 1024x500 | **present OK** (PNG RGB 1024x500, no text, no device art). Recommendations below | `docs/store-assets/feature-graphic-1024x500.png` (design copy `design/play_feature_graphic_1024x500.png`, identical) |
| Phone screenshots (upload set) | 2 to 8; JPEG or 24-bit PNG (no alpha); each side 320–3840 px; long side ≤ 2x short side. Recommendation slots: ≥ 4 shots, 9:16, ≥ 1080x1920 | **present OK**: 7 frames, all PNG RGB 1080x1920 (9:16, ratio 1.78), 266–575 KB. Real `StoreScreenCaptureTest` renders, Maya only, no four-card roster, no "(Test build" / "Test build:" text (checked by eye: headers, AI banner and footers) | `docs/store-assets/screenshots/final/01-chat.png`, `02-reminder.png`, `03-abilities.png`, `04-onboarding.png`, `05-dark.png`, `07-open-app.png`, `08-safety.png` |
| Roster frame (parked) | Not for upload | **flagged**: four-card roster (Maya in slot 1, three empty silhouettes). Already parked, not in `final/`; do not upload | `docs/store-assets/screenshots/later/06-roster.png`, template `docs/store-assets/screenshots/06-roster.png` |
| Old AI-chat mock (set aside) | Not for upload | **flagged**: shows free-form AI replies the build doesn't produce; already set aside | `docs/store-assets/screenshots/later/01-chat-ai-replies.png` |
| Adaptive launcher icon | API 26+ `adaptive-icon` with background + foreground, layers 108x108 dp, logo inside 66 dp | **present OK**: square and round both adaptive; fg/bg are 432x432 px (108 dp at xxxhdpi), face inside the 66 dp safe circle. `minSdk = 26`, so no legacy mipmap PNGs are needed | `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml`; `app/src/main/res/drawable/ic_launcher_{foreground,background}.xml`; `app/src/main/res/drawable-nodpi/ic_launcher_face_{fg,bg}.png` |
| Monochrome (themed icon) layer | `<monochrome>` in the adaptive icon (Android 13+ themed icons), single-colour, alpha only | **present OK**: vector, 108x108 viewport, in both adaptive XMLs | `app/src/main/res/drawable/ic_launcher_monochrome.xml` |
| Notification small icon | White on transparent (alpha only), 24 dp; referenced by every `setSmallIcon()` | **present OK**: vector 24 dp, `#FFFFFFFF` only; used by all 4 `setSmallIcon()` calls (reminders ×2, overlay launcher, overlay service) | `actions/src/main/res/drawable/ic_stat_companion.xml` (via `NotificationIcons.SMALL` / `ActionsR.drawable.ic_stat_companion`) |
| Notification large icon | Optional | **present OK** (Maya's face) | `actions/src/main/res/drawable-nodpi/ic_notification_large_face.png` |
| Alt text for icon, feature graphic and screenshots | Play "highly recommended": alt text for each graphic, ≤ 140 characters, no "image of" | **missing → produced in this PR** (text only, no app name in it) | [`docs/store-assets/ALT-TEXT.md`](ALT-TEXT.md) |
| Spec check script | (tooling) | **missing → produced in this PR**: reads the files above and prints OK/WARN/FAIL; today 0 FAIL, 1 WARN (the 24-bit design copy) | `design/scripts/check_store_assets.py` |

No raster asset was missing or non-compliant for upload, so **no new image was made** in this PR (no AI generation, no
new art, no new binaries, nothing moved or deleted).

## Recommendations for Ko (not done here)

1. **Horns.** Maya's shipped design has small coral horns (Ko's original brief, [STORE.md](../STORE.md)), and they appear on
   the hi-res icon, launcher foreground and feature graphic. The monochrome layer and the notification icon are the
   "horns-and-bob" silhouette. The brief for this audit says to keep the branding apart from Lillith/DemonOS (no demons,
   horns, blood, neon). The current art is cute and bright, not demonic, but if Ko wants no horns at all in the
   branding, the icon, feature graphic, monochrome layer and notification icon all need a horn-free version. That
   changes Maya's look, so it's Ko's call. Nothing was changed.
2. **Art rights.** Every Maya pixel comes from GenerateImage sources ([ART_PROVENANCE](../ART_PROVENANCE.md)), still pending Ko's
   commercial-use confirmation, plus the AI-content checkbox on each upload ([PLAY_SUBMISSION §3.3](../PLAY_SUBMISSION.md#33-ai-label-on-store-images)).
3. **LFS.** `docs/store-assets/**/*.png` are plain git blobs, not LFS (only `design/**` and sprites are LFS in
   `.gitattributes`). Moving them to LFS would rewrite those files in a later commit; left as is so nothing moves.
4. **Feature graphic (Play "highly recommended", not required).** Maya's face sits right of centre and is close to the
   icon. Play suggests a centred focal point and not repeating the icon. Optional redo, from the same shipped art.
5. **Screenshot freshness.** Re-rendered 2026-11-17 at `a069eda` (footer `Maya 0.0.1+a069eda · built 2026-11-17 10:23 UTC`).
   The footer names the capture commit; for a footer that matches the RC, re-run RETAKE-NATIVE.md's commands from the RC commit. 08 is text-heavy; it stays last in the upload order.
6. **Parked frames.** `later/06-roster.png`, the `06-roster.png` template and `later/01-chat-ai-replies.png` are not for upload.
   Keep them parked; delete only if Ko wants (nothing deleted here).
7. **Leftover keep rule (2026-11-17).** `app/src/main/res/raw/keep_onboarding_spots.xml` keeps the onboarding spots "until
   they are referenced"; `OnboardingScreen.kt` uses them now, so the file is redundant but harmless. Remove only if Ko
   says so (nothing deleted here).
8. **Caption and alt-text labels (2026-11-17).** CAPTIONS.md and ALT-TEXT.md still call their copy "placeholder" although
   Store/Policy signed the captions off on 2026-10-30. Final wording is a Store/Ko call; this PR doesn't change copy.

## Swapping the name

KOKompanion isn't locked, and **no listing graphic carries the app name**: the icon, feature graphic and screenshot
frames have no wordmark, the captions in [CAPTIONS.md](screenshots/CAPTIONS.md) name no app, and the alt text in
[ALT-TEXT.md](ALT-TEXT.md) doesn't either. So a rename needs **no re-render**. The name lives only in text:

- the launcher label, `app_name` in `app/src/main/res/values/strings.xml`, which still reads `Companion` (not renamed:
  nobody asked for a code rename);
- the listing copy in [LISTING.md](../LISTING.md) (`{{app_name}}` placeholders).

If a graphic with the name is ever wanted, draw it from a script with the name in one constant (for example
`APP_NAME = "KOKompanion"` at the top of `design/scripts/make_store_assets.py`) and re-run that script, so a new name is a
one-line change.
