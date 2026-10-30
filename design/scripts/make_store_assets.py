"""Launcher icon layers, Play hi-res icon and Play feature graphic, from our own base art.

Source: design/raw/base-open-raw.jpg (GenerateImage, see docs/ART_PROVENANCE.md), matted here.
Writes (repo-relative, so it works from any checkout or worktree):
  app/src/main/res/drawable-nodpi/ic_launcher_face_fg.png  432x432 adaptive foreground (face, hair, horns only; fills the 66dp safe circle)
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
import cv2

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


# ---------------------------------------------------------------- face-only layer (no hoodie) for the launcher and 512 icon
def face_only(img, squeeze=0.6):
    """Face, hair and horns only: hood removed, neck faded just below the chin (~y525), hair kept to its tips,
    and the bob's outer flare tapered in a little so the face can be scaled up inside the safe circle."""
    a = np.asarray(img).astype(float); h, w = a.shape[:2]
    R_, G_, B_, A_ = (a[..., i] for i in range(4))
    yy, xx = np.mgrid[0:h, 0:w].astype(float)
    hair = ndimage.binary_closing((B_ > G_ + 25) & (R_ > G_ - 10), iterations=2)   # purple hair + dark outline
    mint = ndimage.binary_dilation((G_ - R_ > 25) & (B_ - R_ > 5) & (yy > 440), iterations=3) & ~hair   # hood
    keep = np.where(hair & (yy < 575), 1.0, np.where(mint, 0.0, np.clip((550 - yy) / 24, 0, 1)))
    a[..., 3] = A_ * ndimage.gaussian_filter(keep, 1.0)
    near_edge = ndimage.distance_transform_edt(a[..., 3] > 128) < 28        # white bg caught between hair strands
    whiteish = (np.minimum(np.minimum(R_, G_), B_) > 226) & (np.maximum(np.maximum(R_, G_), B_) - np.minimum(np.minimum(R_, G_), B_) < 22)
    a[..., 3] *= ~ndimage.binary_dilation(whiteish & near_edge, iterations=1)
    cx, d0 = 432, 150                                     # face centre column, cheek half-width (ref px)
    t = np.clip((yy - 250) / 150, 0, 1); t = t * t * (3 - 2 * t)
    f = 1 - (1 - squeeze) * t
    dx = xx - cx; ad = np.abs(dx)
    src = np.where(ad > d0, np.sign(dx) * (d0 + (ad - d0) / f), dx) + cx
    out = np.stack([ndimage.map_coordinates(a[..., c], [yy, src], order=1, mode='constant') for c in range(4)], -1)
    return Image.fromarray(out.clip(0, 255).astype('uint8'), 'RGBA')


def fit_face(face, size, radius, margin=1.5):
    """Scale and centre the face so its minimum enclosing circle (alpha > 110) has the given radius."""
    pts = np.column_stack(np.nonzero(np.asarray(face)[..., 3] > 110)[::-1]).astype(np.float32)
    (cx, cy), r = cv2.minEnclosingCircle(pts)
    k = (radius - margin) / r
    fs = face.resize((round(face.width * k), round(face.height * k)), Image.LANCZOS)
    x0, y0 = round(cx * k - size / 2), round(cy * k - size / 2)
    out = Image.new('RGBA', (size, size), (0, 0, 0, 0)); out.alpha_composite(fs.crop((x0, y0, x0 + size, y0 + size)))
    return out, k


face = face_only(body)

# ---------------------------------------------------------------- adaptive foreground (432 px = 108dp at 4x)
SAFE_R = 432 * 33 / 108                                   # 66dp safe-zone circle radius = 132 px
fg, k = fit_face(face, 432, SAFE_R)                       # fills the safe circle; horn tips touch its edge
yy, xx = np.nonzero(np.asarray(fg.getchannel('A')) > 110)
print('face max radius', round(np.sqrt((xx - 215.5) ** 2 + (yy - 215.5) ** 2).max(), 1), 'safe', SAFE_R, 'k', round(k, 3))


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
glow(play, 256, 240, 200, a=110)
dp = ImageDraw.Draw(play)
for (x, y, r, c) in [(70, 90, 18, (255, 255, 255, 235)), (448, 400, 15, GOLD + (255,)), (440, 96, 10, (255, 255, 255, 210)),
                     (80, 410, 9, PINK + (255,))]:
    star(dp, x, y, r, c)
pf, _ = fit_face(face, 512, 512 * 33 / 72)                # same framing as the launcher's visible 72dp area
play.alpha_composite(pf)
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
