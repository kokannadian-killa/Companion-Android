"""Full-body overlay strips for Maya: walk left/right, turn, stand, sit, tap, held, asking, sleepy_overlay.

Cut-out (puppet) animation from three GenerateImage references made from our own
half-body base (design/raw/base-open-raw.jpg):
  design/raw/fullbody-side-raw.jpg   side profile (faces LEFT), source of the walk cycle
  design/raw/fullbody-front-raw.jpg  front view, source of stand + middle turn frame
  design/raw/sit-front-raw.jpg       sitting on an edge, source of sit (with a small alternating leg swing)
  design/raw/threequarter-left-raw.jpg / threequarter-right-raw.jpg  turn in-betweens
  design/raw/held-toes-raw.jpg       lifted by the hood, source of the HELD dangle loop (shoes re-drawn toes-down)
  design/raw/asking-front-raw.jpg    holding a small blank card, source of ASKING (a '?' is drawn on the card)
  design/raw/sleepy-sit-raw.jpg      dozing on the edge (same pose as sit), source of SLEEPY_OVERLAY
The side view is matted, split into body / near arm / thighs / shins / feet, and posed per
frame (legs with hip, knee and ankle joints, arms counter-swinging, ground-locked bob).
WALK_RIGHT uses the same puppet mirrored, but with the star patch painted out first: walking right we see her
right side, and the star sits on her left chest (far side). Everything else on the outfit is symmetric.

usage: python3 make_walk_sprites.py [repo_root] [out_dir] [contact_sheet.png]
Strips are written unquantized; run `pngquant --quality 70-95 --speed 1` on them afterwards.
"""
import math, os, sys, json
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageChops
from scipy import ndimage

ROOT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '..', '..')
OUT = sys.argv[2] if len(sys.argv) > 2 else os.path.join(ROOT, 'avatar/src/main/assets/sprites')
SHEET = sys.argv[3] if len(sys.argv) > 3 else None
RAW = os.path.join(ROOT, 'design/raw')
FW, FH = 192, 256          # frame size in the APK
S = 0.2                    # reference px -> frame px (all three refs share head size)
GROUND = 1250              # feet line in reference px (=250 in the frame)
CW, CH = int(FW / S), int(FH / S)   # 960 x 1280 working canvas


def matte(img, thr=236):
    a = np.asarray(img).astype(int)
    bg = a.min(axis=2) >= thr
    lab, _ = ndimage.label(bg)
    border = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    m = np.isin(lab, list(border))
    for i, sl in enumerate(ndimage.find_objects(lab), 1):   # enclosed background holes
        if i in border or sl is None: continue
        comp = lab[sl] == i
        if comp.sum() > 300 and a[sl][comp].min() >= 246: m[sl] |= comp
    al = Image.fromarray(((~m) * 255).astype('uint8'))
    return al.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(0.8))


def load(name):
    im = Image.open(os.path.join(RAW, name)).convert('RGB')
    rgba = im.copy(); rgba.putalpha(matte(im)); return rgba


def layer_from(rgba, keep):
    """Copy of rgba where alpha is multiplied by the boolean mask keep."""
    a = np.asarray(rgba).copy()
    a[..., 3] = (a[..., 3] * keep).astype('uint8')
    return Image.fromarray(a, 'RGBA')


def darken(im, f=0.80):
    a = np.asarray(im).astype(float).copy(); a[..., :3] *= f
    return Image.fromarray(a.clip(0, 255).astype('uint8'), 'RGBA')


def to_frame(canvas):
    return canvas.resize((FW, FH), Image.LANCZOS)


def place(rgba, cx, bottom, src_cx):
    """Paste a reference on the working canvas so its src_cx lands at cx and its lowest pixel on bottom."""
    c = Image.new('RGBA', (CW, CH), (0, 0, 0, 0))
    ys = np.where(np.asarray(rgba)[..., 3].max(axis=1) > 128)[0]
    c.alpha_composite(rgba, (int(round(cx - src_cx)), int(round(bottom - ys.max()))))
    return c


def blink(rgba, eyes):
    """Closed eyes: skin patch over each eye plus a lash curve."""
    im = rgba.copy(); d = ImageDraw.Draw(im)
    for x0, y0, x1, y1 in eyes:
        skin = im.getpixel(((x0 + x1) // 2, y1 + 8))[:3] + (255,)
        d.ellipse((x0 - 2, y0 - 2, x1 + 2, y1 + 2), fill=skin)
        cy = y0 + (y1 - y0) * 0.6
        d.arc((x0 - 3, cy - 14, x1 + 3, cy + 10), 20, 160, fill=(74, 44, 40, 255), width=4)
    return im


def breathe(rgba, split_y, amt):
    """Lift everything above split_y by amt px (upper body breathing), rows in between stretch."""
    if abs(amt) < 0.01: return rgba
    w, h = rgba.size
    top = rgba.crop((0, 0, w, split_y)); bot = rgba.crop((0, split_y, w, h))
    out = Image.new('RGBA', rgba.size, (0, 0, 0, 0))
    out.alpha_composite(bot, (0, split_y))
    band = rgba.crop((0, split_y - 30, w, split_y + 2)).resize((w, 32 + int(round(amt))), Image.BICUBIC)
    out.alpha_composite(band, (0, split_y - 30 - int(round(amt))))
    out.alpha_composite(top, (0, -int(round(amt))))
    return out


# ---------------------------------------------------------------- side view puppet
side = load('fullbody-side-raw.jpg')
sa = np.asarray(side).astype(int)
H, W = sa.shape[:2]
alpha = sa[..., 3] > 0
R, G, B = sa[..., 0], sa[..., 1], sa[..., 2]
navy = (R < 120) & (B > R + 15) & alpha
skin = (R > 215) & (G > 170) & (B > 140) & (R > B + 25) & alpha
mint = (G > R + 15) & (G > 180) & alpha
yy, xx = np.mgrid[0:H, 0:W]

# near arm (sleeve below the raglan shoulder + hand); pivot at the shoulder
ARM_BOX = (330, 385, 442, 728)          # x0, y0, x1, y1
inbox = (xx >= ARM_BOX[0]) & (xx < ARM_BOX[2]) & (yy >= ARM_BOX[1]) & (yy < ARM_BOX[3])
arm_core = inbox & (mint | (skin & (yy > 660)))
lab, n = ndimage.label(arm_core)
sizes = ndimage.sum(arm_core, lab, range(1, n + 1))
arm_core = lab == (1 + int(np.argmax(sizes)))
arm_core = ndimage.binary_fill_holes(ndimage.binary_closing(arm_core, iterations=3))
arm_mask = ndimage.binary_dilation(arm_core, iterations=4) & alpha & inbox
SHOULDER = (393, 392)

# hem line per column: first navy row below y=600
hem = np.full(W, 662)
for x in range(W):
    col = np.where(navy[600:760, x])[0]
    if len(col): hem[x] = 600 + col[0]
cols = np.arange(W)
bad = (cols >= 330) & (cols <= 400) | (hem > 680)   # hand covers the hem there
good = ~bad & (hem < 680)
hem[bad] = np.interp(cols[bad], cols[good], hem[good]).astype(int)
hem = np.minimum(hem, 668)
below = yy >= hem[None, :]

# body (torso + head), with the arm area refilled as hoodie body (cream) and an edge line
body_keep = alpha & ~below
ba = np.asarray(side).copy()
fill = arm_mask & body_keep
ba[fill] = (238, 222, 208, 255)
body = Image.fromarray(ba, 'RGBA')
body = layer_from(body, body_keep)
edge = fill & ~ndimage.binary_erosion(alpha & ~below, iterations=4)
eb = np.asarray(body).copy(); eb[edge & fill, :3] = (96, 84, 84); body = Image.fromarray(eb, 'RGBA')
arm = layer_from(side, arm_mask)

# right-side body for WALK_RIGHT: paint the star patch out (it is on her left chest, the far side)
import cv2
STAR_BOX = (302, 348, 345, 398)
_b = np.asarray(body).copy()
sx0, sy0, sx1, sy1 = STAR_BOX
rb = _b[..., :3].astype(int)
inb = (xx >= sx0) & (xx < sx1) & (yy >= sy0) & (yy < sy1)
star = inb & (((rb[..., 0] - rb[..., 2] > 70) & (rb[..., 1] < 225)) | (rb[..., 2] > rb[..., 1] + 8) | (rb.max(axis=2) < 205))
star = ndimage.binary_dilation(star, iterations=3) & inb
_b[..., :3] = cv2.inpaint(np.ascontiguousarray(_b[..., :3]), star.astype('uint8') * 255, 6, cv2.INPAINT_TELEA)
body_right = Image.fromarray(_b, 'RGBA')

# legs: everything below the hem, hand/cuff pixels repainted as denim, top extended under the hem
la = sa.copy().astype('uint8')
cover = arm_mask & below
la[cover, :3] = (44, 60, 88)
leg_keep = alpha & below
legs = layer_from(Image.fromarray(la, 'RGBA'), leg_keep)
lg = np.asarray(legs).copy()
for x in range(W):
    h0 = hem[x]
    if lg[h0 + 4, x, 3] > 0:
        lg[h0 - 50:h0 + 4, x] = lg[h0 + 4, x]
legs = Image.fromarray(lg, 'RGBA')

HIP, KNEE, ANKLE = (362, 690), (369, 905), (390, 1112)
def band(im, y0, y1):
    a = np.asarray(im).copy(); a[:y0, :, 3] = 0; a[y1:, :, 3] = 0
    return Image.fromarray(a, 'RGBA')
thigh = band(legs, 0, 930)
_t = np.asarray(thigh).copy()                       # feather the thigh's lower edge so it melts into the shin
ramp = np.clip((930 - np.arange(H)) / 34.0, 0, 1)[:, None]
_t[..., 3] = (_t[..., 3] * ramp).astype('uint8'); thigh = Image.fromarray(_t, 'RGBA')
shin = band(legs, 885, 1128)
foot = band(legs, 1108, H)
jean = (44, 60, 88, 255)

def rot(v, deg):
    t = math.radians(deg); dx, dy = v
    return (dx * math.cos(t) + dy * math.sin(t), -dx * math.sin(t) + dy * math.cos(t))

def seg(im, pivot, deg, to):
    return im.rotate(deg, resample=Image.BICUBIC, center=pivot, translate=(to[0] - pivot[0], to[1] - pivot[1]))

def leg_pose(thigh_deg, knee_bend, dark):
    """Thigh angle (+ = backwards for this left-facing ref), knee bend >= 0 swings the foot back."""
    c = Image.new('RGBA', (W, H + 200), (0, 0, 0, 0))
    k = rot((KNEE[0] - HIP[0], KNEE[1] - HIP[1]), thigh_deg); kp = (HIP[0] + k[0], HIP[1] + k[1])
    shin_deg = thigh_deg + knee_bend
    a = rot((ANKLE[0] - KNEE[0], ANKLE[1] - KNEE[1]), shin_deg); ap = (kp[0] + a[0], kp[1] + a[1])
    foot_deg = shin_deg * 0.35 if knee_bend > 12 else 0.0
    f = seg(foot, ANKLE, foot_deg, ap)
    s = seg(shin, KNEE, shin_deg, kp)
    t = seg(thigh, HIP, thigh_deg, HIP)
    pad = lambda im: (lambda o: (o.paste(im, (0, 0)), o)[1])(Image.new('RGBA', c.size, (0, 0, 0, 0)))
    c.alpha_composite(pad(f)); c.alpha_composite(pad(s))
    patch = Image.new('RGBA', c.size, (0, 0, 0, 0)); r = 34
    ImageDraw.Draw(patch).ellipse((kp[0] - r, kp[1] - r, kp[0] + r, kp[1] + r), fill=jean)
    pa = np.asarray(patch.filter(ImageFilter.GaussianBlur(5))).copy()
    c.alpha_composite(Image.fromarray(pa, 'RGBA'))
    c.alpha_composite(pad(t))
    return darken(c, 0.78) if dark else c

def figure(phase, arm_amp=13, hip_amp=24, torso=None):
    """One walk pose for the left-facing side view; phase in [0,1)."""
    t = 2 * math.pi * phase
    def leg(tp):
        th = -hip_amp * math.sin(tp)                         # negative = forward (to the left)
        bend = (4 + 40 * ((1 + math.cos(tp)) / 2) ** 2) if hip_amp else 0.0   # smooth knee flex, peak mid-swing
        return th, bend
    near_th, near_b = leg(t); far_th, far_b = leg(t + math.pi)
    c = Image.new('RGBA', (W, H + 200), (0, 0, 0, 0))
    c.alpha_composite(darken(seg(arm, SHOULDER, arm_amp * math.sin(t + math.pi), SHOULDER), 0.78))
    c.alpha_composite(leg_pose(far_th, far_b, True))
    c.alpha_composite(leg_pose(near_th, near_b, False))
    c.alpha_composite(torso or body)
    c.alpha_composite(seg(arm, SHOULDER, arm_amp * math.sin(t), SHOULDER))
    return c

def frame_of(fig, cx_src):
    return to_frame(place(fig, CW / 2, GROUND, cx_src))

N_WALK = 10
walk_left = [frame_of(figure(i / N_WALK), HIP[0]) for i in range(N_WALK)]
walk_right = [frame_of(figure(i / N_WALK, torso=body_right), HIP[0]).transpose(Image.FLIP_LEFT_RIGHT)
              for i in range(N_WALK)]

# ---------------------------------------------------------------- front view: stand, turn, tap
def cx_of(rgba):
    xs = np.where(np.asarray(rgba)[..., 3].max(axis=0) > 128)[0]; return (xs.min() + xs.max()) / 2

def height_of(rgba):
    ys = np.where(np.asarray(rgba)[..., 3].max(axis=1) > 128)[0]; return ys.max() - ys.min()

front = load('fullbody-front-raw.jpg')
REF_H = height_of(front)
def norm(im):
    """Rescale a matted reference so the figure is as tall as the front view."""
    k = REF_H / height_of(im)
    return im if abs(k - 1) < 0.01 else im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS)

def load_norm(name):
    return norm(load(name))

FRONT_EYES = [(308, 150, 342, 175), (378, 148, 415, 173)]
fcx = cx_of(front)
N_STAND = 12
stand = []
for i in range(N_STAND):
    im = blink(front, FRONT_EYES) if i == 7 else front
    im = breathe(im, 640, 5 * (0.5 - 0.5 * math.cos(2 * math.pi * i / N_STAND)))
    stand.append(to_frame(place(im, CW / 2, GROUND, fcx)))

q_left = load_norm('threequarter-left-raw.jpg'); q_right = load_norm('threequarter-right-raw.jpg')
side_left = frame_of(figure(0.0, 0, 0), HIP[0])
side_right = frame_of(figure(0.0, 0, 0, torso=body_right), HIP[0]).transpose(Image.FLIP_LEFT_RIGHT)
turn = [side_left, to_frame(place(q_left, CW / 2, GROUND, cx_of(q_left))), stand[0],
        to_frame(place(q_right, CW / 2, GROUND, cx_of(q_right))), side_right]   # left -> front -> right

def happy_eyes(rgba, eyes):
    """Closed ^ ^ eyes for the hop."""
    im = rgba.copy(); d = ImageDraw.Draw(im)
    for x0, y0, x1, y1 in eyes:
        skin = im.getpixel(((x0 + x1) // 2, y1 + 8))[:3] + (255,)
        d.ellipse((x0 - 2, y0 - 2, x1 + 2, y1 + 2), fill=skin)
        cy = y0 + (y1 - y0) * 0.65
        d.arc((x0 - 1, cy - 6, x1 + 1, cy + 22), 200, 340, fill=(74, 44, 40, 255), width=5)
    return im

def squash(rgba, sy):
    """Scale about the feet: sy < 1 squashes (wider), sy > 1 stretches (narrower)."""
    if abs(sy - 1) < 1e-3: return rgba
    w, h = rgba.size; sx = 1 / math.sqrt(sy)
    big = rgba.resize((round(w * sx), round(h * sy)), Image.LANCZOS)
    out = Image.new('RGBA', (w, h + 200), (0, 0, 0, 0))
    out.alpha_composite(big, (round((w - big.width) / 2), h - big.height + 100))
    return out

def sparkle(c, x, y, r, col):
    d = ImageDraw.Draw(c)
    d.polygon([(x, y - r), (x + r * .28, y - r * .28), (x + r, y), (x + r * .28, y + r * .28),
               (x, y + r), (x - r * .28, y + r * .28), (x - r, y), (x - r * .28, y - r * .28)], fill=col)

# tap: anticipation squash, take-off, peak with happy eyes + sparkles, fall, landing squash, settle
TAP = [(0.93, 0, False), (1.0, 25, True), (1.0, 42, True), (1.0, 28, True), (0.94, 0, False), (1.0, 0, False)]
happy = happy_eyes(front, FRONT_EYES)
tap = []
for k, (sy, lift, hap) in enumerate(TAP):
    im = squash(happy if hap else front, sy)
    c = place(im, CW / 2, GROUND - lift, cx_of(im))
    if k == 2:
        sparkle(c, CW / 2 - 190, 200, 26, (255, 196, 92, 255)); sparkle(c, CW / 2 + 195, 150, 20, (150, 226, 206, 255))
        sparkle(c, CW / 2 + 170, 290, 14, (255, 196, 92, 255))
    tap.append(to_frame(c))

# ---------------------------------------------------------------- sit on an edge (gentle alternating leg swing)
sit = load('sit-front-raw.jpg')
SIT_EYES = [(380, 147, 415, 172), (452, 145, 487, 170)]
scx = cx_of(sit)
sa2 = np.asarray(sit)
SIT_KNEE_Y, SIT_SPLIT_X = 700, 444
def sit_pose(im, a_left, a_right):
    """Swing each lower leg about its knee: a > 0 kicks forward (shin foreshortens, foot rises a little)."""
    base = np.asarray(im).copy(); h = base.shape[0]
    upper = base.copy(); upper[SIT_KNEE_Y + 6:, :, 3] = 0
    out = Image.fromarray(upper, 'RGBA')
    for a, (x0, x1) in ((a_left, (0, SIT_SPLIT_X)), (a_right, (SIT_SPLIT_X, base.shape[1]))):
        shin = base.copy(); shin[:SIT_KNEE_Y - 6, :, 3] = 0; shin[:, :x0, 3] = 0; shin[:, x1:, 3] = 0
        shin_im = Image.fromarray(shin, 'RGBA')
        sy = math.cos(math.radians(abs(a) * 3.2))            # foreshortening of the swung shin
        crop = shin_im.crop((0, SIT_KNEE_Y - 6, shin_im.width, h))
        crop = crop.resize((crop.width, max(1, round(crop.height * sy))), Image.LANCZOS)
        cx = (x0 + min(x1, shin_im.width)) / 2 if x0 else (SIT_SPLIT_X - 50)
        if x0: cx = SIT_SPLIT_X + 45
        crop = crop.rotate(-a * 0.45 if x0 else a * 0.45, resample=Image.BICUBIC, center=(cx, 0))
        layer = Image.new('RGBA', shin_im.size, (0, 0, 0, 0)); layer.alpha_composite(crop, (0, SIT_KNEE_Y - 6))
        out = Image.alpha_composite(layer, out)
    return out
N_SIT = 12
sit_bottom = np.where(sa2[..., 3].max(axis=1) > 128)[0].max()
sitf = []
for i in range(N_SIT):
    ph = 2 * math.pi * i / N_SIT
    im = blink(sit, SIT_EYES) if i == 5 else sit
    im = breathe(im, 560, 4 * (0.5 - 0.5 * math.cos(ph)))
    im = sit_pose(im, 10 * math.sin(ph), -10 * math.sin(ph))
    c = Image.new('RGBA', (CW, CH), (0, 0, 0, 0))   # anchor by the unswung feet so the seat line never moves
    c.alpha_composite(im, (int(round(CW / 2 - scx)), int(round(GROUND - sit_bottom))))
    sitf.append(to_frame(c))
SEAT_Y = int(round((GROUND - (sit_bottom - 625)) * S))   # top of the ledge (hands rest at ~y 625 of the ref)

# ---------------------------------------------------------------- held: lifted by the hood, dangling sway
def point_feet(rgba, shoe_top, split_x, stretch=1.25, taper=0.72, turn_in=5):
    """Toes-down dangling feet, seen from the front: each shoe below shoe_top is stretched downward
    (we now see the top of the foot, laces running down to the toe) and tapers towards the toe."""
    a = np.asarray(rgba).copy(); h, w = a.shape[:2]
    out = a.copy(); out[shoe_top:, :, 3] = 0
    for side, (x0, x1) in enumerate(((0, split_x), (split_x, w))):
        part = a[shoe_top:, x0:x1].copy()
        cols = np.where(part[..., 3].max(axis=0) > 128)[0]
        if not len(cols): continue
        cx = (cols.min() + cols.max()) / 2
        sh = part.shape[0]; nh = int(round(sh * stretch))
        tall = np.asarray(Image.fromarray(part, 'RGBA').resize((part.shape[1], nh), Image.LANCZOS))
        res = np.zeros((nh, part.shape[1], 4), 'uint8')
        for y in range(nh):
            t = y / max(1, nh - 1); k = 1 - (1 - taper) * t * t       # narrows smoothly towards the toe
            row = Image.fromarray(tall[y:y + 1], 'RGBA')
            nw = max(1, int(round(part.shape[1] * k)))
            row = np.asarray(row.resize((nw, 1), Image.LANCZOS))
            off = int(round(cx - cx * k))
            res[y, off:off + nw] = row[0, :min(nw, part.shape[1] - off)]
        y1 = min(h, shoe_top + nh)
        layer = np.zeros_like(a); layer[shoe_top:y1, x0:x1] = res[:y1 - shoe_top]
        lim = Image.fromarray(layer, 'RGBA').rotate(turn_in if side == 0 else -turn_in, resample=Image.BICUBIC,
                                                     center=(x0 + cx, shoe_top))   # toes turn in slightly, relaxed
        layer = np.asarray(lim)
        out = np.asarray(Image.alpha_composite(Image.fromarray(out, 'RGBA'), Image.fromarray(layer, 'RGBA'))).copy()
    return Image.fromarray(out, 'RGBA')

held_raw = load('held-toes-raw.jpg')
held_k = REF_H / height_of(held_raw)                # scale from the flat-footed ref, so longer feet don't shrink her
held_raw = point_feet(held_raw, 1072, int(cx_of(held_raw)), stretch=1.04, taper=0.8)   # normal shoe length, toes down
held = held_raw.resize((round(held_raw.width * held_k), round(held_raw.height * held_k)), Image.LANCZOS)
ha = np.asarray(held).astype(int); hH, hW = ha.shape[:2]
hR, hG, hB, hA = ha[..., 0], ha[..., 1], ha[..., 2], ha[..., 3] > 0
hnavy = (hR < 120) & (hB > hR + 15) & hA
hk = hH / 1280
HEM_Y = int(600 * hk)
jcols = np.where(hnavy[HEM_Y:HEM_Y + 80].any(axis=0))[0]; jx0, jx1 = jcols.min() - 6, jcols.max() + 6
hyy, hxx = np.mgrid[0:hH, 0:hW]
hem_h = np.full(hW, HEM_Y + 20)
for x in range(jx0, jx1):
    col = np.where(hnavy[HEM_Y - 20:HEM_Y + 60, x])[0]
    if len(col): hem_h[x] = HEM_Y - 20 + col[0]
leg_m = hA & (hxx >= jx0) & (hxx < jx1) & (hyy >= hem_h[None, :])
hl = np.asarray(held).copy(); hl[..., 3] = hl[..., 3] * leg_m
for x in range(jx0, jx1):                       # extend leg tops up under the hem
    y0 = hem_h[x]
    if y0 + 4 < hH and hl[y0 + 4, x, 3] > 0: hl[y0 - 40:y0 + 4, x] = hl[y0 + 4, x]
held_legs = Image.fromarray(hl, 'RGBA')
hb = np.asarray(held).copy(); hb[..., 3] = hb[..., 3] * ~leg_m; held_body = Image.fromarray(hb, 'RGBA')
GRAB_REF = (cx_of(held), int(235 * hk))         # back of the hood collar
HIP_REF = ((jx0 + jx1) / 2, HEM_Y + 10)
GRAB_X, GRAB_Y = FW // 2, 48                     # frame px
N_HELD = 8
heldf = []
for i in range(N_HELD):
    ph = 2 * math.pi * i / N_HELD
    sway = 6 * math.sin(ph); lag = -4 * math.sin(ph - 0.9)          # legs trail the body a little
    fig = Image.new('RGBA', (hW, hH), (0, 0, 0, 0))
    fig.alpha_composite(held_legs.rotate(lag, resample=Image.BICUBIC, center=HIP_REF))
    fig.alpha_composite(held_body)
    c = Image.new('RGBA', (CW, CH), (0, 0, 0, 0))
    gx, gy = GRAB_X / S, GRAB_Y / S
    c.alpha_composite(fig, (int(round(gx - GRAB_REF[0])), int(round(gy - GRAB_REF[1]))))
    c = c.rotate(sway, resample=Image.BICUBIC, center=(gx, gy))
    heldf.append(to_frame(c))

# ---------------------------------------------------------------- asking: holds up a small card while an approval is pending
QF = '/usr/share/fonts/truetype/sand-box/google/Poppins/Poppins-Bold.ttf'
from PIL import ImageFont
ask_raw = load('asking-front-raw.jpg')
CARD = (313, 319, 404, 378)                       # blank card on the reference (inside the outline)
dq = ImageDraw.Draw(ask_raw); qf = ImageFont.truetype(QF, 62)
dq.rectangle(CARD, fill=(244, 238, 255, 255))                     # faint lavender so the card pops at 64dp
dq.text(((CARD[0] + CARD[2]) / 2, (CARD[1] + CARD[3]) / 2 + 1), '?', font=qf, anchor='mm',
        fill=(107, 79, 168, 255), stroke_width=2, stroke_fill=(107, 79, 168, 255))   # big bold '?', no words


def tilt_head(rgba, pivot, deg, chin_y, hood_y):
    """Curious head tilt: only the head layer (hair, horns, face above the chin) rotates about the chin;
    the hood stays straight. Hair tips that overlapped the hood are inpainted out of the static layer
    with the surrounding hood colours, so nothing ghosts when the head moves."""
    a = np.asarray(rgba).copy(); h, w = a.shape[:2]
    R_, G_, B_, A_ = (a[..., i].astype(int) for i in range(4))
    yy = np.mgrid[0:h, 0:w][0]
    hair = ndimage.binary_closing((B_ > G_ + 25) & (R_ > G_ - 10) & (A_ > 0), iterations=1)
    head = (A_ > 0) & ((yy < chin_y) | (hair & (yy < chin_y + 40)))
    head &= ~(((G_ - R_) > 25) & (yy >= hood_y) & ~hair)                   # never lift hood pixels
    hm = ndimage.gaussian_filter(head.astype(float), 1.2)
    head_l = a.copy(); head_l[..., 3] = (A_ * hm).astype('uint8')
    static = a.copy()
    static[..., 3] = np.where(yy < hood_y, (A_ * (1 - hm)).astype('uint8'), static[..., 3])
    tips = hair & (yy >= hood_y - 4) & (yy < chin_y + 45)                  # hair over the hood
    hood_cols = ndimage.binary_dilation(((G_ - R_) > 25) & ~hair & (yy >= hood_y), iterations=6)
    fill = ndimage.binary_dilation(tips, iterations=2) & (A_ > 0)
    rgb = cv2.inpaint(np.ascontiguousarray(a[..., :3]), (fill & hood_cols).astype('uint8') * 255, 6, cv2.INPAINT_TELEA)
    static[..., :3] = np.where((fill & hood_cols)[..., None], rgb, static[..., :3])
    static[..., 3] = np.where(fill & ~hood_cols, 0, static[..., 3])        # tips hanging past the hood: background
    out = Image.fromarray(static, 'RGBA')
    out.alpha_composite(Image.fromarray(head_l, 'RGBA').rotate(deg, resample=Image.BICUBIC, center=pivot))
    return out


ask_raw = tilt_head(ask_raw, (360, 228), 7, 229, 222)            # head tips toward the bubble; hood stays put
ask = norm(ask_raw); ak = REF_H / height_of(ask_raw)
ASK_EYES = [tuple(int(v * ak) for v in e) for e in [(306, 146, 344, 176), (375, 144, 412, 173)]]
acx = cx_of(ask)


def q_bubble(c, x, y, r):
    """Thought bubble with a bold '?' (canvas px), trailing dots towards her head."""
    d = ImageDraw.Draw(c); ol = (107, 79, 168, 255)
    for (dx, dy, rr) in [(-r * 1.05, r * 1.25, r * .2), (-r * .7, r * .95, r * .3)]:
        d.ellipse((x + dx - rr, y + dy - rr, x + dx + rr, y + dy + rr), fill=(255, 255, 255, 255), outline=ol, width=9)
    d.ellipse((x - r, y - r, x + r, y + r), fill=(255, 255, 255, 255), outline=ol, width=12)
    d.text((x, y + r * .04), '?', font=ImageFont.truetype(QF, int(r * 1.55)), anchor='mm', fill=ol, stroke_width=4, stroke_fill=ol)


N_ASK = 8
askf = []
for i in range(N_ASK):
    ph = 2 * math.pi * i / N_ASK
    im = blink(ask, ASK_EYES) if i == 5 else ask
    im = breathe(im, int(640 * ak), 7 * (0.5 - 0.5 * math.cos(ph)))         # hopeful little bob of the upper body
    c = place(im, CW / 2, GROUND, acx)
    al = np.asarray(c)[..., 3]; top = np.where(al.max(axis=1) > 128)[0].min()
    q_bubble(c, CW / 2 + 250, top + 110 - 10 * math.sin(ph), 108)
    askf.append(to_frame(c))

# ---------------------------------------------------------------- sleepy on the edge (same seat line as SIT)
slp = load('sleepy-sit-raw.jpg')
def hand_row(rgba):
    a = np.asarray(rgba).astype(int); R_, G_, B_ = a[..., 0], a[..., 1], a[..., 2]
    sk = (R_ > 215) & (G_ > 170) & (B_ > 140) & (R_ > B_ + 25) & (a[..., 3] > 0)
    return np.where(sk[:, :250].any(axis=1))[0].max()
SIT_HAND = hand_row(sit); SLP_HAND = hand_row(slp)
ZF = [ImageFont.truetype(QF, sz) for sz in (60, 80, 104)]
def zzz(c, t, x0, y0):
    d = ImageDraw.Draw(c)
    for k, fnt in enumerate(ZF):
        ph = (t + k / 3) % 1.0
        x = x0 + k * 55 + int(20 * ph); y = y0 - k * 80 - int(60 * ph)
        al = int(255 * min(1, 2 * (1 - ph)))
        d.text((x, y), 'z', font=fnt, fill=(150, 120, 220, al), stroke_width=5, stroke_fill=(255, 255, 255, al))
N_SLP = 12
slpf = []
sit_off_y = GROUND - sit_bottom                                  # SIT places its ref with this offset
for i in range(N_SLP):
    ph = 2 * math.pi * i / N_SLP
    im = breathe(slp, 560, 6 * (0.5 - 0.5 * math.cos(ph)))       # slow, deep breaths
    c = Image.new('RGBA', (CW, CH), (0, 0, 0, 0))
    c.alpha_composite(im, (int(round(CW / 2 - cx_of(slp))), int(round(sit_off_y + SIT_HAND - SLP_HAND))))
    zzz(c, i / N_SLP, CW / 2 + 150, 230)
    slpf.append(to_frame(c))

# ---------------------------------------------------------------- write
def strip(frames, name):
    s = Image.new('RGBA', (FW * len(frames), FH), (0, 0, 0, 0))
    for i, f in enumerate(frames): s.paste(f, (i * FW, 0))
    s.save(os.path.join(OUT, name), optimize=True)

os.makedirs(OUT, exist_ok=True)
STRIPS = {
    'walk_left': (walk_left, 'avatar_walk_left.png', 12),
    'walk_right': (walk_right, 'avatar_walk_right.png', 12),
    'turn': (turn, 'avatar_turn.png', 10),
    'stand': (stand, 'avatar_stand.png', 8),
    'sit': (sitf, 'avatar_sit.png', 6),
    'tap': (tap, 'avatar_tap.png', 12),
    'held': (heldf, 'avatar_held.png', 8),
    'asking': (askf, 'avatar_asking.png', 8),
    'sleepy_overlay': (slpf, 'avatar_sleepy_overlay.png', 4),
}
for key, (fr, name, fps) in STRIPS.items(): strip(fr, name)
print(json.dumps({k: {'file': v[1], 'frames': len(v[0]), 'fps': v[2]} for k, v in STRIPS.items()}))
print('seatY', SEAT_Y, 'grab', GRAB_X, GRAB_Y)

# preview gif (design/previews/avatar-walk.gif): walk, turn, walk back, tap, stand, sit, held, asking, sleepy
prev = os.path.join(ROOT, 'design/previews'); os.makedirs(prev, exist_ok=True)
GW = 480; gif, durs = [], []
def bgf(): return Image.new('RGBA', (GW, FH), (246, 240, 255, 255))
def add(f, x, ms, seat=False):
    g = bgf()
    if seat: ImageDraw.Draw(g).rectangle((0, SEAT_Y, GW, FH), fill=(220, 210, 240, 255))
    g.alpha_composite(f, (int(x), 0)); gif.append(g); durs.append(ms)
x = GW - FW
for k in range(20): add(walk_left[k % N_WALK], x, 83); x -= 9
for f in turn: add(f, x, 100)
for k in range(20): add(walk_right[k % N_WALK], x, 83); x += 9
for f in tap: add(f, x, 83)
for f in stand: add(f, x, 125)
for f in sitf * 2: add(f, x, 166, seat=True)
for f in heldf * 2: add(f, x, 125)
for f in askf: add(f, x, 125)
for f in slpf: add(f, x, 250, seat=True)
pal = [g.convert('RGB').convert('P', palette=Image.ADAPTIVE, colors=64) for g in gif]
pal[0].save(os.path.join(prev, 'avatar-walk.gif'), save_all=True, append_images=pal[1:], duration=durs, loop=0, optimize=True)

if SHEET:   # contact sheet of key frames
    rows = [walk_left, walk_right, turn + tap[:1] + tap[2:3] + tap[4:5] + stand[7:8], sitf[0:12:2] + heldf[0:8:2],
            askf + [slpf[0], slpf[4]], slpf[6:12] + [sitf[0]] + heldf[1:8:2][:3]]
    sh = Image.new('RGB', (FW * N_WALK, FH * len(rows)), (246, 240, 255))
    dr = ImageDraw.Draw(sh)
    seat_cols = {3: range(0, 6), 4: range(8, 10), 5: range(0, 7)}
    for r, fr in enumerate(rows):
        for c in seat_cols.get(r, []):
            dr.rectangle((c * FW, r * FH + SEAT_Y, c * FW + FW - 1, r * FH + FH), fill=(220, 210, 240))
        for c, f in enumerate(fr): sh.paste(f, (c * FW, r * FH), f)
        for c in seat_cols.get(r, []):                           # seat line check
            dr.line((c * FW, r * FH + SEAT_Y, c * FW + FW - 1, r * FH + SEAT_Y), fill=(120, 90, 200), width=1)
    for r, cols in ((3, range(6, 10)), (5, range(7, 10))):
        for c in cols:
            gx = c * FW + GRAB_X; gy = r * FH + GRAB_Y
            dr.ellipse((gx - 4, gy - 4, gx + 4, gy + 4), outline=(220, 60, 120), width=2)
    sh.save(SHEET)
