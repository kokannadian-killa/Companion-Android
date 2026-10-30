#!/usr/bin/env python3
"""Turn StoreScreenCaptureTest's real app renders into 1080x2268 phone screens for compose.py.

Only system chrome is drawn here; everything inside the app window comes from the app itself:
  - app frames (02-05): an 84 px status bar ("9:00", signal/wifi/battery glyphs) on top of the
    1080x2184 app-window capture, tinted to the app's own background. Nothing else is touched.
  - frame 01 (home screen): a plain, brand-free launcher (soft wallpaper, a date/time line, neutral
    placeholder icons plus the app's real launcher icon), Maya exactly as the overlay draws her
    (overlay-maya.png at OverlayStateMachine's start position, from the test), and the reminder
    notification heads-up with the words AndroidReminderNotifier posts: app label "Companion",
    title "Reminder" (actions_reminder_title), text = the reminder's text, large icon
    ic_notification_large_face. The reminder is the one frame 02 sets ("call Mom", 9:00 AM).

Usage:
  STORE_CAPTURES_OUT=/abs/cap ./gradlew --max-workers=2 :app:testDebugUnitTest --tests '*StoreScreenCaptureTest*'
  python3 design/scripts/make_store_captures.py /abs/cap docs/store-assets/screenshots/screens
Needs Pillow and the Roboto variable font (sandbox Google Fonts folder, or ROBOTO_TTF=path).
"""
import json
import os
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
W, H, STATUS = 1080, 2268, 84
ROBOTO = os.environ.get('ROBOTO_TTF', '/usr/share/fonts/truetype/sand-box/google/Roboto/Roboto-VariableFont_wdth,wght.ttf')

# (capture from the test, output screen, what it is)
APP_FRAMES = [
    ('chat-reminder-light.png', '02-reminder-screen.png'),
    ('onboarding-abilities.png', '03-abilities-screen.png'),
    ('onboarding-hello.png', '04-onboarding-screen.png'),
    ('chat-calendar-dark.png', '05-dark-screen.png'),
    ('chat-open-app.png', '07-open-app-screen.png'),
    ('settings-safety.png', '08-safety-screen.png'),
]


def font(size, weight=400):
    if not os.path.exists(ROBOTO):
        sys.exit(f'Roboto not found at {ROBOTO}; set ROBOTO_TTF')
    f = ImageFont.truetype(ROBOTO, size)
    try:
        f.set_variation_by_axes([weight, 100])  # wght, wdth (this font's axis order)
    except Exception:
        pass
    return f


def status_bar(img, y0, fg):
    """Clean demo-mode style status bar: time left, signal / wifi / battery right."""
    d = ImageDraw.Draw(img)
    d.text((56, y0 + STATUS // 2), '9:00', font=font(38, 500), fill=fg, anchor='lm')
    cy = y0 + STATUS // 2
    # signal: 4 rising bars
    x = 820
    for i in range(4):
        h = 10 + i * 7
        d.rounded_rectangle((x + i * 11, cy + 14 - h, x + i * 11 + 7, cy + 14), radius=2, fill=fg)
    # wifi: three arcs and a dot
    wx, wy = 905, cy + 14
    for r in (30, 21, 12):
        d.arc((wx - r, wy - r, wx + r, wy + r), 225, 315, fill=fg, width=5)
    d.ellipse((wx - 4, wy - 7, wx + 4, wy + 1), fill=fg)
    # battery
    bx, by = 960, cy - 12
    d.rounded_rectangle((bx, by, bx + 46, by + 24), radius=5, outline=fg, width=3)
    d.rectangle((bx + 46, by + 7, bx + 50, by + 17), fill=fg)
    d.rounded_rectangle((bx + 5, by + 5, bx + 34, by + 19), radius=2, fill=fg)


def app_screen(src, dst):
    cap = Image.open(src).convert('RGB')
    assert cap.size == (W, H - STATUS), f'{src}: expected {W}x{H - STATUS}, got {cap.size}'
    bg = cap.getpixel((W // 2, 4))
    lum = 0.299 * bg[0] + 0.587 * bg[1] + 0.114 * bg[2]
    fg = (30, 26, 36) if lum > 128 else (241, 232, 255)
    img = Image.new('RGB', (W, H), bg)
    img.paste(cap, (0, STATUS))
    status_bar(img, 0, fg)
    img.save(dst, optimize=True)


def rounded(im, r):
    m = Image.new('L', im.size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, im.width - 1, im.height - 1), radius=r, fill=255)
    out = Image.new('RGBA', im.size, (0, 0, 0, 0))
    out.paste(im, (0, 0), m)
    return out


def circle(im, size):
    im = im.convert('RGBA').resize((size, size), Image.LANCZOS)
    m = Image.new('L', (size * 4, size * 4), 0)
    ImageDraw.Draw(m).ellipse((0, 0, size * 4 - 1, size * 4 - 1), fill=255)
    m = m.resize((size, size), Image.LANCZOS)
    out = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    out.paste(im, (0, 0), m)
    return out


def launcher_icon(size):
    res = os.path.join(ROOT, 'app/src/main/res/drawable-nodpi')
    bg = Image.open(os.path.join(res, 'ic_launcher_face_bg.png')).convert('RGBA')
    fg = Image.open(os.path.join(res, 'ic_launcher_face_fg.png')).convert('RGBA').resize(bg.size, Image.LANCZOS)
    bg.alpha_composite(fg)
    # adaptive icon: the middle 72/108 is the visible circle
    s = bg.width
    crop = bg.crop((s * 18 // 108, s * 18 // 108, s * 90 // 108, s * 90 // 108))
    return circle(crop, size)


def home_screen(capdir, dst):
    # Wallpaper: a soft vertical blend of the app's light container colours (#E9DDFF -> #C6F0E2).
    top, bot = (233, 221, 255), (198, 240, 226)
    img = Image.new('RGBA', (W, H))
    d = ImageDraw.Draw(img)
    for y in range(H):
        t = y / (H - 1)
        d.line((0, y, W, y), fill=tuple(int(a + (b - a) * t) for a, b in zip(top, bot)) + (255,))
    ink = (43, 34, 51)
    status_bar(img, 0, ink)
    d.text((W // 2, 700), '9:00', font=font(200, 300), fill=ink, anchor='mm')
    d.text((W // 2, 840), 'Saturday, October 31', font=font(44, 400), fill=ink, anchor='mm')

    # Dock: neutral placeholder icons (no real brands) and the app's own launcher icon; she stands in the gap.
    icon = 150
    dock_y = 1660
    plain = [(107, 79, 168), (82, 140, 120), (196, 120, 96)]
    xs = [130, 300, 780, 950]
    for i, cx in enumerate(xs):
        if i == 2:
            img.alpha_composite(launcher_icon(icon), (cx - icon // 2, dock_y))
            continue
        c = plain[min(i, 2) if i < 2 else 2]
        tile = Image.new('RGBA', (icon, icon), (255, 255, 255, 235))
        tile = circle(tile, icon)
        img.alpha_composite(tile, (cx - icon // 2, dock_y))
        dd = ImageDraw.Draw(img)
        dd.ellipse((cx - 30, dock_y + icon // 2 - 30, cx + 30, dock_y + icon // 2 + 30), fill=c + (255,))

    # Gesture navigation pill.
    d.rounded_rectangle((W // 2 - 108, H - 36 - 8, W // 2 + 108, H - 36 + 8), radius=8, fill=(43, 34, 51, 200))

    # Maya, exactly where and how the overlay draws her (from StoreScreenCaptureTest.overlayMaya).
    meta = json.load(open(os.path.join(capdir, 'overlay-maya.json')))
    assert (meta['screenW'], meta['screenH']) == (W, H), meta
    maya = Image.open(os.path.join(capdir, 'overlay-maya.png')).convert('RGBA')
    img.alpha_composite(maya, (meta['x'], meta['y']))

    # Heads-up reminder notification (system UI), AndroidReminderNotifier's content.
    nx, ny, nw, nh = 32, 112, W - 64, 236
    shadow = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((nx, ny + 8, nx + nw, ny + nh + 8), radius=48, fill=(40, 20, 70, 70))
    img.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(18)))
    card = rounded(Image.new('RGBA', (nw, nh), (255, 251, 255, 255)), 48)
    img.alpha_composite(card, (nx, ny))
    small = launcher_icon(44)
    img.alpha_composite(small, (nx + 44, ny + 40))
    d = ImageDraw.Draw(img)
    d.text((nx + 104, ny + 62), 'Companion  ·  now', font=font(32, 400), fill=(90, 82, 100), anchor='lm')
    d.text((nx + 44, ny + 128), 'Reminder', font=font(42, 600), fill=(30, 26, 36), anchor='lm')
    d.text((nx + 44, ny + 184), 'call Mom', font=font(38, 400), fill=(60, 54, 70), anchor='lm')
    large = circle(Image.open(os.path.join(ROOT, 'actions/src/main/res/drawable-nodpi/ic_notification_large_face.png')), 120)
    img.alpha_composite(large, (nx + nw - 44 - 120, ny + 58))
    img.convert('RGB').save(dst, optimize=True)


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    capdir, out = sys.argv[1], sys.argv[2]
    os.makedirs(out, exist_ok=True)
    home_screen(capdir, os.path.join(out, '01-home-overlay-screen.png'))
    for src, dst in APP_FRAMES:
        app_screen(os.path.join(capdir, src), os.path.join(out, dst))
    for f in sorted(os.listdir(out)):
        print(os.path.join(out, f))


if __name__ == '__main__':
    main()
