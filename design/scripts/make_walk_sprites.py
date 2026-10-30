"""Full-body overlay strips for Maya: walk left/right, turn, stand, sit.

Cut-out (puppet) animation from three GenerateImage references made from our own
half-body base (design/raw/base-open-raw.jpg):
  design/raw/fullbody-side-raw.jpg   side profile (faces LEFT), source of the walk cycle
  design/raw/fullbody-front-raw.jpg  front view, source of stand + middle turn frame
  design/raw/sit-front-raw.jpg       sitting on an edge, source of sit
The side view is matted, split into body / near arm / thighs / shins / feet, and posed per
frame (legs with hip, knee and ankle joints, arms counter-swinging, ground-locked bob).
WALK_RIGHT is the exact mirror of WALK_LEFT, so the outfit is identical in every frame.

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
thigh = band(legs, 0, 925)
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
    d = ImageDraw.Draw(c); r = 33
    d.ellipse((kp[0] - r, kp[1] - r, kp[0] + r, kp[1] + r), fill=jean)
    c.alpha_composite(pad(t))
    return darken(c, 0.78) if dark else c

def figure(phase, arm_amp=13, hip_amp=24):
    """One walk pose for the left-facing side view; phase in [0,1)."""
    t = 2 * math.pi * phase
    def leg(tp):
        th = -hip_amp * math.sin(tp)                         # negative = forward (to the left)
        bend = (4 + 40 * max(0.0, math.cos(tp)) ** 1.3) if hip_amp else 0.0   # swing phase: knee flexes
        return th, bend
    near_th, near_b = leg(t); far_th, far_b = leg(t + math.pi)
    c = Image.new('RGBA', (W, H + 200), (0, 0, 0, 0))
    farm = darken(seg(arm, SHOULDER, arm_amp * math.sin(t + math.pi), SHOULDER), 0.78)
    c.alpha_composite(farm)
    c.alpha_composite(leg_pose(far_th, far_b, True))
    c.alpha_composite(leg_pose(near_th, near_b, False))
    c.alpha_composite(body)
    c.alpha_composite(seg(arm, SHOULDER, arm_amp * math.sin(t), SHOULDER))
    return c

def frame_of(fig, cx_src):
    return to_frame(place(fig, CW / 2, GROUND, cx_src))

N_WALK = 10
walk_left = [frame_of(figure(i / N_WALK), HIP[0]) for i in range(N_WALK)]
walk_right = [f.transpose(Image.FLIP_LEFT_RIGHT) for f in walk_left]

# ---------------------------------------------------------------- front view: stand + turn
front = load('fullbody-front-raw.jpg')
FRONT_EYES = [(308, 150, 342, 175), (378, 148, 415, 173)]
fa = np.asarray(front)[..., 3]; fxs = np.where(fa.max(axis=0) > 128)[0]; fcx = (fxs.min() + fxs.max()) / 2
N_STAND = 12
stand = []
for i in range(N_STAND):
    im = blink(front, FRONT_EYES) if i == 7 else front
    im = breathe(im, 640, 5 * (0.5 - 0.5 * math.cos(2 * math.pi * i / N_STAND)))
    stand.append(to_frame(place(im, CW / 2, GROUND, fcx)))
side_still = frame_of(figure(0.0, 0, 0), HIP[0])
turn = [side_still, stand[0], side_still.transpose(Image.FLIP_LEFT_RIGHT)]   # left -> front -> right

# ---------------------------------------------------------------- sit on an edge
sit = load('sit-front-raw.jpg')
SIT_EYES = [(380, 147, 415, 172), (452, 145, 487, 170)]
sa2 = np.asarray(sit)[..., 3]; sxs = np.where(sa2.max(axis=0) > 128)[0]; scx = (sxs.min() + sxs.max()) / 2
N_SIT = 12
sitf = []
for i in range(N_SIT):
    im = blink(sit, SIT_EYES) if i in (5,) else sit
    im = breathe(im, 560, 4 * (0.5 - 0.5 * math.cos(2 * math.pi * i / N_SIT)))
    sitf.append(to_frame(place(im, CW / 2, GROUND, scx)))
# seat line (top of the ledge she sits on), frame px: hands rest at ~y 625 of the ref
SEAT_Y = int(round((GROUND - (np.where(sa2.max(axis=1) > 128)[0].max() - 625)) * S))

# ---------------------------------------------------------------- write
def strip(frames, name):
    s = Image.new('RGBA', (FW * len(frames), FH), (0, 0, 0, 0))
    for i, f in enumerate(frames): s.paste(f, (i * FW, 0))
    s.save(os.path.join(OUT, name), optimize=True)

os.makedirs(OUT, exist_ok=True)
STRIPS = {
    'walk_left': (walk_left, 'avatar_walk_left.png', 12),
    'walk_right': (walk_right, 'avatar_walk_right.png', 12),
    'turn': (turn, 'avatar_turn.png', 8),
    'stand': (stand, 'avatar_stand.png', 8),
    'sit': (sitf, 'avatar_sit.png', 6),
}
for key, (fr, name, fps) in STRIPS.items(): strip(fr, name)
print(json.dumps({k: {'file': v[1], 'frames': len(v[0]), 'fps': v[2], 'frameWidth': FW, 'frameHeight': FH}
                  for k, v in STRIPS.items()}, indent=2))
print('seatY', SEAT_Y)

# preview gif (design/previews/avatar-walk.gif): walk across, turn, walk back, stand, sit
prev = os.path.join(ROOT, 'design/previews'); os.makedirs(prev, exist_ok=True)
GW = 480; gif, durs = [], []
def bgf(): return Image.new('RGBA', (GW, FH), (246, 240, 255, 255))
x = GW - FW
for k in range(20):
    g = bgf(); g.alpha_composite(walk_left[k % N_WALK], (int(x), 0)); gif.append(g); durs.append(83); x -= 9
for f in turn:
    g = bgf(); g.alpha_composite(f, (int(x), 0)); gif.append(g); durs.append(125)
for k in range(20):
    g = bgf(); g.alpha_composite(walk_right[k % N_WALK], (int(x), 0)); gif.append(g); durs.append(83); x += 9
for f in stand:
    g = bgf(); g.alpha_composite(f, (int(x), 0)); gif.append(g); durs.append(125)
for f in sitf * 2:
    g = bgf(); d = ImageDraw.Draw(g); d.rectangle((0, SEAT_Y, GW, FH), fill=(220, 210, 240, 255))
    g.alpha_composite(f, (int(x), 0)); gif.append(g); durs.append(166)
pal = [g.convert('RGB').convert('P', palette=Image.ADAPTIVE, colors=96) for g in gif]
pal[0].save(os.path.join(prev, 'avatar-walk.gif'), save_all=True, append_images=pal[1:], duration=durs, loop=0, optimize=True)

if SHEET:   # contact sheet of key frames at 2x
    rows = [walk_left, walk_right, turn + stand[:1] + [stand[7]], sitf[:1] + [sitf[5]]]
    sh = Image.new('RGB', (FW * N_WALK, FH * len(rows)), (246, 240, 255))
    for r, fr in enumerate(rows):
        for c, f in enumerate(fr): sh.paste(f, (c * FW, r * FH), f)
    sh.save(SHEET)
