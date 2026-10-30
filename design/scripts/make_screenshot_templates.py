"""Play phone-screenshot frame TEMPLATES (1080x1920) for docs/store-assets/screenshots/.

Branded background (lavender -> periwinkle -> mint, stars), a phone with an empty screen rectangle (subtle
'screenshot here' pattern, covered by the real capture), and an empty caption slot. No text is baked in
apart from the screen placeholder label. Frames 07 (open an app) and 08 (safety) are light phone frames like 01-04. Frame 06 is a 'meet the companions' roster with 4 empty slots
(Maya's bust in slot 1). Writes templates.json with every rect for compose.py.
usage: python3 make_screenshot_templates.py [repo_root]
"""
import json, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

R = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(R, 'docs/store-assets/screenshots')
FONT = '/usr/share/fonts/truetype/sand-box/google/Poppins/'
W, H = 1080, 1920
CAPTION = [70, 96, 940, 260]                    # x, y, w, h: two lines of ~68 px Poppins Bold
SCREEN = [200, 410, 680, 1428]                  # x, y, w, h: 9:18.9, fits 1080x2268..2400 captures (cover)
SCREEN_R = 56
BEZEL = 20
PURPLE = (107, 79, 168)
LIGHT = [(200, 172, 255), (222, 220, 255), (146, 232, 208)]
DARK = [(58, 40, 112), (52, 52, 120), (28, 92, 84)]


def grad(stops, diag):
    y, x = np.mgrid[0:H, 0:W]
    t = (x / (W - 1)) * (1 - diag) + (y / (H - 1)) * diag
    c0, c1, c2 = (np.array(c, float) for c in stops)
    lo = np.clip(t * 2, 0, 1)[..., None]; hi = np.clip(t * 2 - 1, 0, 1)[..., None]
    out = np.where((t < .5)[..., None], c0 + (c1 - c0) * lo, c1 + (c2 - c1) * hi)
    return Image.fromarray(out.astype('uint8'), 'RGB').convert('RGBA')


def glow(img, cx, cy, r, col, a):
    g = Image.new('RGBA', img.size, (0, 0, 0, 0))
    ImageDraw.Draw(g).ellipse((cx - r, cy - r, cx + r, cy + r), fill=col + (a,))
    img.alpha_composite(g.filter(ImageFilter.GaussianBlur(r / 2.5)))


def star(d, x, y, r, col):
    d.polygon([(x, y - r), (x + r * .28, y - r * .28), (x + r, y), (x + r * .28, y + r * .28),
               (x, y + r), (x - r * .28, y + r * .28), (x - r, y), (x - r * .28, y - r * .28)], fill=col)


def backdrop(dark, diag, stars, glows):
    g = grad(DARK if dark else LIGHT, diag)
    for (x, y, r) in glows: glow(g, x, y, r, (255, 255, 255) if not dark else (150, 120, 230), 70 if not dark else 60)
    d = ImageDraw.Draw(g)
    for (x, y, r, c) in stars: star(d, x, y, r, c)
    return g


def phone(img, dark):
    x, y, w, h = SCREEN
    sh = Image.new('RGBA', img.size, (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle((x - BEZEL - 4, y - BEZEL + 20, x + w + BEZEL + 4, y + h + BEZEL + 26),
                                         radius=SCREEN_R + BEZEL, fill=(40, 20, 80, 120 if not dark else 160))
    img.alpha_composite(sh.filter(ImageFilter.GaussianBlur(26)))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((x - BEZEL, y - BEZEL, x + w + BEZEL, y + h + BEZEL), radius=SCREEN_R + BEZEL, fill=(30, 26, 40))
    d.rounded_rectangle((x - BEZEL + 3, y - BEZEL + 3, x + w + BEZEL - 3, y + h + BEZEL - 3), radius=SCREEN_R + BEZEL - 3,
                        outline=(70, 62, 90), width=2)
    # empty screen: soft diagonal stripes and a small label; the real capture covers all of it
    base, stripe, ink = ((246, 243, 252), (236, 230, 250), (150, 136, 196)) if not dark else ((36, 31, 48), (44, 38, 60), (150, 140, 180))
    scr = Image.new('RGBA', (w, h), base + (255,)); ds = ImageDraw.Draw(scr)
    for k in range(-h, w, 56): ds.line([(k, 0), (k + h, h)], fill=stripe + (255,), width=18)
    ds.rounded_rectangle((24, 24, w - 24, h - 24), radius=SCREEN_R - 16, outline=ink + (255,), width=3)
    f1, f2 = ImageFont.truetype(FONT + 'Poppins-SemiBold.ttf', 40), ImageFont.truetype(FONT + 'Poppins-Regular.ttf', 26)
    for (txt, f, dy) in [('screenshot here', f1, -26), (f'{w} x {h} screen rect  ·  9:19-9:20 capture', f2, 30)]:
        tw = ds.textlength(txt, font=f)
        ds.rounded_rectangle(((w - tw) / 2 - 22, h / 2 + dy - 30, (w + tw) / 2 + 22, h / 2 + dy + 30), radius=30, fill=base + (255,))
        ds.text((w / 2, h / 2 + dy), txt, font=f, anchor='mm', fill=ink + (255,))
    m = Image.new('L', (w, h), 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, w - 1, h - 1), radius=SCREEN_R, fill=255)
    img.paste(scr, (x, y), m)
    d.rounded_rectangle((x + w / 2 - 60, y + 14, x + w / 2 + 60, y + 34), radius=10, fill=(30, 26, 40))   # camera pill (drawn over the capture by compose.py too)


WHITE, GOLD, PINK = (255, 255, 255, 220), (255, 206, 110, 255), (255, 182, 200, 255)
FRAMES = [
    ('01-chat', False, 0.6, [(80, 360, 24, WHITE), (1000, 330, 18, WHITE), (70, 1560, 22, GOLD), (1010, 1250, 26, WHITE), (980, 1820, 16, PINK)], [(900, 420, 260)]),
    ('02-reminder', False, 0.45, [(1000, 380, 24, GOLD), (80, 300, 16, WHITE), (60, 1300, 26, WHITE), (1015, 1600, 20, PINK), (110, 1840, 14, WHITE)], [(160, 520, 240)]),
    ('03-abilities', False, 0.75, [(90, 400, 20, PINK), (990, 360, 26, WHITE), (1010, 1480, 18, GOLD), (60, 1200, 22, WHITE), (960, 1850, 14, WHITE)], [(540, 330, 300)]),
    ('04-onboarding', False, 0.5, [(70, 330, 26, WHITE), (1010, 420, 18, PINK), (80, 1700, 20, WHITE), (1000, 1150, 24, GOLD), (520, 1880, 14, WHITE)], [(880, 1500, 260)]),
    ('05-dark', True, 0.6, [(90, 360, 22, GOLD), (1000, 320, 16, (255, 255, 255, 200)), (60, 1500, 18, (255, 255, 255, 180)), (1010, 1260, 24, PINK), (970, 1830, 14, (255, 255, 255, 200))], [(540, 300, 320)]),
    ('07-open-app', False, 0.4, [(1000, 350, 22, WHITE), (70, 420, 18, GOLD), (1010, 1400, 24, PINK), (60, 1650, 20, WHITE), (900, 1860, 14, WHITE)], [(180, 1450, 260)]),
    ('08-safety', False, 0.65, [(80, 380, 22, WHITE), (990, 400, 16, PINK), (70, 1420, 24, GOLD), (1010, 1700, 20, WHITE), (300, 1870, 14, WHITE)], [(860, 380, 280)]),
]


def roster(meta):
    img = backdrop(False, 0.55, [(80, 340, 24, WHITE), (1000, 320, 18, GOLD), (60, 1820, 20, PINK), (1020, 1840, 16, WHITE), (540, 1880, 12, WHITE)],
                   [(540, 1000, 420)])
    d = ImageDraw.Draw(img)
    cw, ch, gx, gy = 440, 690, 60, 50
    x0, y0 = (W - 2 * cw - gx) // 2, 400
    slots = []
    f = ImageFont.truetype(FONT + 'Poppins-Bold.ttf', 40)
    idle = Image.open(os.path.join(R, 'avatar/src/main/assets/sprites/avatar_idle.png')).convert('RGBA').crop((0, 0, 384, 512))
    for i in range(4):
        cx, cy = x0 + (i % 2) * (cw + gx), y0 + (i // 2) * (ch + gy)
        sh = Image.new('RGBA', img.size, (0, 0, 0, 0))
        ImageDraw.Draw(sh).rounded_rectangle((cx, cy + 14, cx + cw, cy + ch + 14), radius=56, fill=(60, 30, 110, 70))
        img.alpha_composite(sh.filter(ImageFilter.GaussianBlur(16))); d = ImageDraw.Draw(img)
        d.rounded_rectangle((cx, cy, cx + cw, cy + ch), radius=56, fill=(255, 255, 255, 235))
        pr = 170; pcx, pcy = cx + cw // 2, cy + 60 + pr
        portrait = [pcx - pr, pcy - pr, 2 * pr, 2 * pr]
        disc = Image.new('RGBA', (2 * pr, 2 * pr), (233, 221, 255, 255))
        if i == 0:                                       # Maya in slot 1 (shipped idle frame), rest stay empty
            bust = idle.resize((round(384 * 1.05), round(512 * 1.05)), Image.LANCZOS)
            disc.alpha_composite(bust, ((2 * pr - bust.width) // 2, 8))
        else:                                            # neutral empty silhouette
            ds = ImageDraw.Draw(disc); col = (208, 194, 245, 255)
            ds.ellipse((pr - 70, 70, pr + 70, 210), fill=col)
            ds.rounded_rectangle((pr - 130, 225, pr + 130, 2 * pr + 60), radius=110, fill=col)
        m = Image.new('L', disc.size, 0); ImageDraw.Draw(m).ellipse((0, 0, 2 * pr - 1, 2 * pr - 1), fill=255)
        img.paste(disc, (pcx - pr, pcy - pr), m); d = ImageDraw.Draw(img)
        d.ellipse((pcx - pr, pcy - pr, pcx + pr, pcy + pr), outline=(200, 184, 240, 255), width=4)
        name = [cx + 40, pcy + pr + 40, cw - 80, 70]
        blurb = [cx + 40, name[1] + 90, cw - 80, 120]
        for (bx, by, bw, bh), col in [(name, (240, 236, 250, 255)), (blurb, (246, 243, 252, 255))]:
            d.rounded_rectangle((bx, by, bx + bw, by + bh), radius=22, fill=col)
        d.ellipse((cx + 22, cy + 22, cx + 92, cy + 92), fill=PURPLE + (255,))
        d.text((cx + 57, cy + 56), str(i + 1), font=f, anchor='mm', fill=(255, 255, 255, 255))
        slots.append({'id': i + 1, 'card': [cx, cy, cw, ch], 'portrait': portrait, 'portrait_shape': 'circle',
                      'name': name, 'blurb': blurb, 'prefilled': 'Maya (avatar_idle frame 0)' if i == 0 else None})
    meta['06-roster'] = {'file': '06-roster.png', 'kind': 'roster', 'theme': 'light', 'caption': CAPTION, 'slots': slots}
    return img


def save(img, name):
    p = os.path.join(OUT, name + '.png')
    img.convert('RGB').save(p, optimize=True)
    print(name, os.path.getsize(p), 'B')


os.makedirs(OUT, exist_ok=True)
meta = {}
for (name, dark, diag, stars, glows) in FRAMES:
    img = backdrop(dark, diag, stars, glows); phone(img, dark); save(img, name)
    meta[name] = {'file': name + '.png', 'kind': 'phone', 'theme': 'dark' if dark else 'light', 'caption': CAPTION,
                  'screen': SCREEN, 'screen_radius': SCREEN_R, 'camera_pill': [SCREEN[0] + SCREEN[2] // 2 - 60, SCREEN[1] + 14, 120, 20]}
save(roster(meta), '06-roster')
doc = {'_doc': 'Rects are [x, y, w, h] in template px (1080x1920). Built by design/scripts/make_screenshot_templates.py; read by compose.py.',
       'size': [W, H], 'caption_style': {'font': 'Poppins-Bold', 'max_size': 68, 'min_size': 48, 'max_lines': 2,
                                          'fill': [255, 255, 255], 'stroke': [107, 79, 168], 'stroke_width': 3, 'line_gap': 1.25},
       'templates': meta}
with open(os.path.join(OUT, 'templates.json'), 'w') as fh: json.dump(doc, fh, indent=2); fh.write('\n')
