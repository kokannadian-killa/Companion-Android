"""Onboarding spot illustrations (480x480, transparent), built only from existing art: no new GenerateImage.

  onboarding_spot_welcome    wave strip frame (avatar_wave.png, from base-open-raw.jpg + wave-arm-raw.jpg)
  onboarding_spot_reminders  base-open-raw.jpg bust with a code-drawn bell and little clock
  onboarding_spot_ask_first  asking-front-raw.jpg holding the card, card redrawn as an approval card with a check
Each sits on a soft lavender->mint disc with a few stars; everything outside the disc and figure is transparent.
Writes app/src/main/res/drawable-nodpi/onboarding_spot_*.webp (lossy WebP with alpha, minSdk 26).
usage: python3 make_onboarding_spots.py [repo_root]
"""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage

R = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(R, 'app/src/main/res/drawable-nodpi')
S = 480
LAV, MID, MINT = (214, 196, 255), (230, 226, 255), (184, 240, 222)
PURPLE, GOLD, PINK, GREEN = (107, 79, 168), (255, 206, 110), (255, 182, 200), (31, 140, 110)


def matte(img, thr=236):
    a = np.asarray(img.convert('RGB')).astype(int)
    lab, _ = ndimage.label(a.min(axis=2) >= thr)
    border = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    al = Image.fromarray(((~np.isin(lab, list(border))) * 255).astype('uint8'))
    out = img.convert('RGBA'); out.putalpha(al.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(0.8)))
    return out


def star(d, x, y, r, col):
    d.polygon([(x, y - r), (x + r * .28, y - r * .28), (x + r, y), (x + r * .28, y + r * .28),
               (x, y + r), (x - r * .28, y + r * .28), (x - r, y), (x - r * .28, y - r * .28)], fill=col)


DISC = (S // 2, 268, 200)                                  # cx, cy, r


def backdrop():
    cx, cy, r = DISC
    y, x = np.mgrid[0:S, 0:S]
    t = np.clip((x / S) * 0.5 + (y / S) * 0.5, 0, 1)
    g = np.zeros((S, S, 4))
    for i in range(3):
        g[..., i] = np.where(t < .5, LAV[i] + (MID[i] - LAV[i]) * t * 2, MID[i] + (MINT[i] - MID[i]) * (t * 2 - 1))
    g[..., 3] = ((x - cx) ** 2 + (y - cy) ** 2 <= r * r) * 255
    im = Image.fromarray(g.astype('uint8'), 'RGBA').filter(ImageFilter.GaussianBlur(0.6))
    return im


def disc_clip(fig):
    """Figure keeps everything above the disc centre; below it, only what is inside the disc (clean bottom)."""
    cx, cy, r = DISC
    y, x = np.mgrid[0:S, 0:S]
    m = ((y < cy) | ((x - cx) ** 2 + (y - cy) ** 2 <= (r - 1) ** 2)).astype('uint8') * 255
    m = Image.fromarray(m).filter(ImageFilter.GaussianBlur(0.8))
    a = np.asarray(fig.getchannel('A')).astype(float) * np.asarray(m) / 255
    fig = fig.copy(); fig.putalpha(Image.fromarray(a.astype('uint8'))); return fig


def place(fig, width=None, height=None, cx=S // 2, top=20):
    if width: k = width / fig.width
    else: k = height / fig.height
    f = fig.resize((round(fig.width * k), round(fig.height * k)), Image.LANCZOS)
    c = Image.new('RGBA', (S, S), (0, 0, 0, 0)); c.alpha_composite(f, (round(cx - f.width / 2), top)); return c


def sparkles(im, pts):
    d = ImageDraw.Draw(im)
    for (x, y, r, c) in pts: star(d, x, y, r, c + (255,))


def save(im, name):
    p = os.path.join(OUT, name + '.webp')
    im.save(p, 'WEBP', quality=86, method=6, alpha_quality=90)
    print(name, im.size, os.path.getsize(p), 'B')


# ---------------------------------------------------------------- welcome: wave strip frame
wave = Image.open(os.path.join(R, 'avatar/src/main/assets/sprites/avatar_wave.png')).convert('RGBA')
wf = wave.crop((7 * 384, 0, 8 * 384, 512))
im = backdrop()
im.alpha_composite(disc_clip(place(wf, height=470, cx=S // 2 + 8, top=14)))
sparkles(im, [(70, 120, 16, GOLD), (418, 96, 12, (255, 255, 255)), (430, 330, 14, PINK), (54, 330, 9, (255, 255, 255))])
save(im, 'onboarding_spot_welcome')

# ---------------------------------------------------------------- reminders: bust + bell and little clock
base = matte(Image.open(os.path.join(R, 'design/raw/base-open-raw.jpg')))
bust = base.crop((60, 0, 804, 900))
im = backdrop()
im.alpha_composite(disc_clip(place(bust, width=360, cx=S // 2 - 44, top=46)))
d = ImageDraw.Draw(im)
bx, by = 352, 118                                           # bell centre; drawn on its own layer and tilted
bell = Image.new('RGBA', (160, 170), (0, 0, 0, 0)); db = ImageDraw.Draw(bell)
db.ellipse((70, 2, 90, 22), fill=GOLD + (255,), outline=PURPLE + (255,), width=4)
db.pieslice((28, 14, 132, 120), 180, 360, fill=GOLD + (255,), outline=PURPLE + (255,), width=5)
db.polygon([(28, 66), (132, 66), (146, 122), (14, 122)], fill=GOLD + (255,))
db.line([(28, 66), (14, 122)], fill=PURPLE + (255,), width=5); db.line([(132, 66), (146, 122)], fill=PURPLE + (255,), width=5)
db.rounded_rectangle((6, 116, 154, 136), radius=10, fill=GOLD + (255,), outline=PURPLE + (255,), width=5)
db.ellipse((66, 128, 94, 156), fill=PURPLE + (255,))
db.arc((40, 34, 80, 90), 200, 260, fill=(255, 245, 210, 255), width=6)    # shine
bell = bell.rotate(-14, resample=Image.BICUBIC, expand=True)
bell = bell.resize((round(bell.width * .8), round(bell.height * .8)), Image.LANCZOS)
im.alpha_composite(bell, (bx - bell.width // 2, by - bell.height // 2))
for rr in (78, 96):                                          # ringing arcs either side
    d.arc((bx - rr, by - rr, bx + rr, by + rr), 200, 232, fill=PURPLE + (255,), width=6)
    d.arc((bx - rr, by - rr, bx + rr, by + rr), 308, 340, fill=PURPLE + (255,), width=6)
cx_, cy_, cr = 404, 364, 44                                  # little clock
d.ellipse((cx_ - cr, cy_ - cr, cx_ + cr, cy_ + cr), fill=(255, 255, 255, 255), outline=PURPLE + (255,), width=7)
for k_ in range(12):
    ang = np.radians(k_ * 30); r0 = cr - 12 if k_ % 3 == 0 else cr - 9
    d.line([(cx_ + r0 * np.sin(ang), cy_ - r0 * np.cos(ang)), (cx_ + (cr - 6) * np.sin(ang), cy_ - (cr - 6) * np.cos(ang))],
           fill=(180, 160, 230, 255), width=3)
d.line([(cx_, cy_), (cx_, cy_ - 27)], fill=PURPLE + (255,), width=6)
d.line([(cx_, cy_), (cx_ + 19, cy_ + 8)], fill=PURPLE + (255,), width=6)
d.ellipse((cx_ - 6, cy_ - 6, cx_ + 6, cy_ + 6), fill=PINK + (255,))
sparkles(im, [(60, 110, 15, GOLD), (52, 330, 10, (255, 255, 255)), (300, 250, 9, (255, 255, 255)), (452, 250, 12, PINK)])
save(im, 'onboarding_spot_reminders')

# ---------------------------------------------------------------- ask first: holding an approval card with a check
ask = matte(Image.open(os.path.join(R, 'design/raw/asking-front-raw.jpg')))
CARD = (313, 319, 404, 378)                                 # blank card on the reference (inside its outline)
da = ImageDraw.Draw(ask)
da.rectangle(CARD, fill=(240, 252, 247, 255))
ccx, ccy = (CARD[0] + CARD[2]) / 2, (CARD[1] + CARD[3]) / 2
da.ellipse((ccx - 22, ccy - 22, ccx + 22, ccy + 22), fill=GREEN + (255,))
da.line([(ccx - 11, ccy + 1), (ccx - 3, ccy + 10), (ccx + 13, ccy - 9)], fill=(255, 255, 255, 255), width=6, joint='curve')
up = ask.crop((140, 20, 580, 560))
im = backdrop()
im.alpha_composite(disc_clip(place(up, width=420, cx=S // 2, top=12)))
d = ImageDraw.Draw(im)                                      # shield-ish sparkle badge: "safe, asks first"
sparkles(im, [(64, 120, 16, GOLD), (420, 110, 13, (255, 255, 255)), (424, 360, 15, PINK), (60, 360, 10, (255, 255, 255))])
save(im, 'onboarding_spot_ask_first')
