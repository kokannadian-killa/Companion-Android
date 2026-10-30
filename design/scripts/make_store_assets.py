"""Launcher icon layers, Play hi-res icon and Play feature graphic, from our own base art.

Source: design/raw/base-open-raw.jpg (GenerateImage, see docs/ART_PROVENANCE.md), matted here.
Writes (repo-relative, so it works from any checkout or worktree):
  app/src/main/res/drawable-nodpi/ic_launcher_face_fg.png  432x432 adaptive foreground (face inside the 66dp safe zone)
  app/src/main/res/drawable-nodpi/ic_launcher_face_bg.png  432x432 adaptive background (bright lavender -> mint)
  docs/store-assets/hi-res-icon-512x512.png                 512x512 32-bit PNG, no text
  docs/store-assets/feature-graphic-1024x500.png            1024x500 24-bit PNG, no alpha, no text
  design/ic_launcher_play_512.png, design/adaptive-preview.png, design/play_feature_graphic_1024x500.png (kept in sync)
usage: python3 make_store_assets.py [repo_root]
"""
import math, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage

R = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '..', '..'))
LAV, MINT, PINK, GOLD, PURPLE = (200, 172, 255), (146, 232, 208), (255, 182, 200), (255, 206, 110), (107, 79, 168)


def matte(img, thr=236):
    a = np.asarray(img).astype(int)
    bg = a.min(axis=2) >= thr
    lab, _ = ndimage.label(bg)
    border = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    m = np.isin(lab, list(border))
    al = Image.fromarray(((~m) * 255).astype('uint8'))
    return al.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(0.8))


MID = (222, 220, 255)                                     # light periwinkle keeps lavender->mint from going grey


def grad(w, h, c0, c1, diag=0.6):
    y, x = np.mgrid[0:h, 0:w]
    t = (x / max(1, w - 1)) * (1 - diag) + (y / max(1, h - 1)) * diag
    out = np.zeros((h, w, 3))
    lo = np.clip(t * 2, 0, 1); hi = np.clip(t * 2 - 1, 0, 1)
    for i in range(3): out[..., i] = np.where(t < .5, c0[i] + (MID[i] - c0[i]) * lo, MID[i] + (c1[i] - MID[i]) * hi)
    return Image.fromarray(out.clip(0, 255).astype('uint8'), 'RGB').convert('RGBA')


def glow(img, cx, cy, r, col=(255, 255, 255), a=120):
    g = Image.new('RGBA', img.size, (0, 0, 0, 0))
    ImageDraw.Draw(g).ellipse((cx - r, cy - r, cx + r, cy + r), fill=col + (a,))
    img.alpha_composite(g.filter(ImageFilter.GaussianBlur(r / 2.5)))


def star(d, x, y, r, col):
    d.polygon([(x, y - r), (x + r * .28, y - r * .28), (x + r, y), (x + r * .28, y + r * .28),
               (x, y + r), (x - r * .28, y + r * .28), (x - r, y), (x - r * .28, y - r * .28)], fill=col)


base = Image.open(os.path.join(R, 'design/raw/base-open-raw.jpg')).convert('RGB')
body = base.copy(); body.putalpha(matte(base))          # 768x1024 upper body


# ---------------------------------------------------------------- adaptive foreground (432 px = 108dp at 4x)
SAFE_R = 432 * 33 / 108                                   # 66dp safe-zone circle radius = 132 px
HEAD_Y1 = 490                                             # horns..chin and hair ends; the hood below is non-essential
ha = np.asarray(body.getchannel('A'))[:HEAD_Y1] > 128
ys, xs = np.nonzero(ha)
cxh, cyh = (xs.min() + xs.max()) / 2, (ys.min() + ys.max()) / 2
rmax = np.sqrt((xs - cxh) ** 2 + (ys - cyh) ** 2).max()
k = (SAFE_R - 3) / rmax                                   # the whole head stays inside the 66dp safe circle
bs = body.resize((round(body.width * k), round(body.height * k)), Image.LANCZOS)
ox, oy = round(216 - cxh * k), round(216 - cyh * k)
fg = Image.new('RGBA', (432, 432), (0, 0, 0, 0))
fg.alpha_composite(bs.crop((-ox, -oy, -ox + 432, -oy + 432)))   # hood/shoulders bleed off the bottom edge
yy, xx = np.nonzero(np.asarray(fg.getchannel('A'))[:round(oy + HEAD_Y1 * k)] > 128)
print('head max radius', round(np.sqrt((xx - 216) ** 2 + (yy - 216) ** 2).max(), 1), 'safe', SAFE_R, 'k', round(k, 3))

bg = grad(432, 432, LAV, MINT)
glow(bg, 216, 190, 140, a=90)
dbg = ImageDraw.Draw(bg)
for (x, y, r, c) in [(92, 104, 13, (255, 255, 255, 230)), (345, 330, 11, GOLD + (255,)), (330, 95, 8, (255, 255, 255, 200))]:
    star(dbg, x, y, r, c)

res = os.path.join(R, 'app/src/main/res/drawable-nodpi')
fg.save(os.path.join(res, 'ic_launcher_face_fg.png'), optimize=True)
bg.convert('RGB').save(os.path.join(res, 'ic_launcher_face_bg.png'), optimize=True)

# ---------------------------------------------------------------- Play hi-res icon 512 (full-bleed; Play masks it)
play = grad(512, 512, LAV, MINT)
glow(play, 256, 230, 190, a=120)
dp = ImageDraw.Draw(play)
for (x, y, r, c) in [(70, 90, 18, (255, 255, 255, 235)), (448, 400, 15, GOLD + (255,)), (440, 96, 10, (255, 255, 255, 210)),
                     (80, 410, 9, PINK + (255,))]:
    star(dp, x, y, r, c)
kp = 330 / (xs.max() - xs.min())                         # head ~330 px wide, bust bleeds off the bottom
bp = body.resize((round(body.width * kp), round(body.height * kp)), Image.LANCZOS)
px0, py0 = round(256 - cxh * kp), round(262 - cyh * kp)
play.alpha_composite(bp.crop((-px0, -py0, -px0 + 512, -py0 + 512)))
store = os.path.join(R, 'docs/store-assets'); os.makedirs(store, exist_ok=True)
play.putalpha(255)
play.save(os.path.join(store, 'hi-res-icon-512x512.png'), optimize=True)        # RGBA = 32-bit, fully opaque
play.convert('RGB').save(os.path.join(R, 'design/ic_launcher_play_512.png'), optimize=True)

# round-mask preview (design/adaptive-preview.png)
comp = bg.copy(); comp.alpha_composite(fg)
r = Image.new('L', (432, 432), 0); ImageDraw.Draw(r).ellipse((36, 36, 396, 396), fill=255)
prev = Image.new('RGBA', (432, 432), (255, 255, 255, 255)); prev.paste(comp, (0, 0), r)
prev.convert('RGB').save(os.path.join(R, 'design/adaptive-preview.png'), optimize=True)

# ---------------------------------------------------------------- feature graphic 1024x500, no text, no alpha
W, H = 1024, 500
fgx = grad(W, H, LAV, MINT, diag=0.35)
glow(fgx, 760, 230, 260, a=95); glow(fgx, 190, 120, 160, (255, 230, 245), 70)
d = ImageDraw.Draw(fgx)
def bubble(x, y, w, h, col, tail_left=True):
    lay = Image.new('RGBA', (W, H), (0, 0, 0, 0)); dl = ImageDraw.Draw(lay)
    dl.rounded_rectangle((x + 4, y + 8, x + w + 4, y + h + 8), radius=h // 2, fill=(70, 40, 120, 45))
    fgx.alpha_composite(lay.filter(ImageFilter.GaussianBlur(6)))
    d.rounded_rectangle((x, y, x + w, y + h), radius=h // 2, fill=col)
    tx = x + 34 if tail_left else x + w - 34
    d.polygon([(tx - 14, y + h - 6), (tx + 14, y + h - 6), (tx - 22 if tail_left else tx + 22, y + h + 22)], fill=col)
# chat bubbles: dots, a bell (reminder), a check (done) - icons only, no words
bubble(70, 70, 230, 92, (255, 255, 255, 255))
for k_ in range(3): d.ellipse((132 + k_ * 40, 104, 156 + k_ * 40, 128), fill=LAV + (255,))
bubble(150, 210, 250, 100, (233, 221, 255, 255), tail_left=False)
bx, by = 200, 236                                                     # bell
d.pieslice((bx, by, bx + 48, by + 56), 180, 360, fill=PURPLE + (255,)); d.rectangle((bx, by + 28, bx + 48, by + 46), fill=PURPLE + (255,))
d.rounded_rectangle((bx - 6, by + 42, bx + 54, by + 52), radius=5, fill=PURPLE + (255,)); d.ellipse((bx + 17, by + 50, bx + 31, by + 64), fill=PURPLE + (255,))
for k_ in range(2): d.rounded_rectangle((268, 246 + k_ * 30, 268 + (100 - k_ * 30), 262 + k_ * 30), radius=8, fill=(180, 160, 230, 255))
bubble(60, 360, 210, 84, (198, 240, 226, 255))                        # check
d.ellipse((88, 374, 144, 430), fill=(31, 140, 110, 255))
d.line([(102, 403), (113, 414), (132, 390)], fill=(255, 255, 255, 255), width=8, joint='curve')
for k_ in range(2): d.rounded_rectangle((160, 388 + k_ * 26, 160 + (84 - k_ * 24), 402 + k_ * 26), radius=7, fill=(120, 200, 175, 255))
for (x, y, r_, c) in [(380, 80, 18, GOLD + (255,)), (470, 160, 11, (255, 255, 255, 255)), (440, 420, 14, PINK + (255,)),
                      (990, 60, 16, (255, 255, 255, 240)), (985, 440, 18, GOLD + (255,)), (540, 330, 9, (255, 255, 255, 230))]:
    star(d, x, y, r_, c)
fig = body.crop((40, 0, 760, 1010))
s_ = 590 / fig.height; fig = fig.resize((round(fig.width * s_), 590), Image.LANCZOS)
fx, fy = 760 - fig.width // 2, H - fig.height + 95
shadow = Image.new('RGBA', (W, H), (0, 0, 0, 0)); sa = fig.getchannel('A').point(lambda v: int(v * 0.28))
blk = Image.new('RGBA', fig.size, (60, 30, 110, 255)); blk.putalpha(sa); shadow.paste(blk, (fx + 12, fy + 10), blk)
fgx.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(12)))
fgx.alpha_composite(fig, (fx, fy))
fgx.convert('RGB').save(os.path.join(store, 'feature-graphic-1024x500.png'), optimize=True)
fgx.convert('RGB').save(os.path.join(R, 'design/play_feature_graphic_1024x500.png'), optimize=True)
print('ok')
