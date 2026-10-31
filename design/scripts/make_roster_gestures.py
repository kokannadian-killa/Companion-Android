#!/usr/bin/env python3
"""Roster gesture sets (staging, not wired into the app).

Draws idle / talk / wave / think / celebrate / asking / concerned animations for the four roster looks
(Maya, Juno, Kai, Rowan; roster sheet v2, commit 585f3de) entirely in code with Pillow: vector shapes
(ellipses, polygons, stroked limbs with 2-bone IK), rendered at 4x and downsampled. No image input, no
AI-generated pixels, no fonts. Output: design/roster-gestures/<id>/<gesture>.webp (animated WebP, alpha)
and design/roster-gestures/<id>/manifest.json.

Usage: python3 design/scripts/make_roster_gestures.py [OUT_DIR] [--preview PNG]
"""
import json, math, os, sys
from PIL import Image, ImageDraw

W, H, SS = 128, 192, 4          # final frame size and supersampling
FPS = 12
OUTLINE = (59, 43, 58, 255)
QUALITY = 80
HEAD_SCALE = 1.16      # cute house style: a slightly larger head on adult (~6-head) proportions

# ---------------------------------------------------------------- characters (roster sheet v2 looks)
CHARS = {
    "maya": dict(
        name="Maya", sex="f", skin=(251, 227, 210), hair=(185, 163, 232), streak=(127, 214, 208), hair_style="bob",
        horns=(244, 163, 181), horn_style="small", iris=(120, 84, 52), top=(168, 230, 217), top_style="hoodie",
        inner=(250, 243, 232), accent=(244, 150, 140), legs=(43, 58, 103), leg_style="slim",
        shoes=(248, 248, 244), laces=(127, 214, 208), glasses=False, facial=None,
        # bouncy, warm: medium-large amplitude, overshoot, quick
        motion=dict(amp=1.0, bounce=7, wave=28, tilt=7, frames=12, overshoot=True)),
    "juno": dict(
        name="Juno", sex="f", skin=(246, 215, 195), hair=(107, 70, 50), streak=None, hair_style="updo",
        horns=(142, 107, 176), horn_style="small", iris=(84, 60, 44), top=(227, 199, 163), top_style="cardigan",
        inner=(143, 165, 136), accent=(120, 86, 60), legs=(192, 101, 74), leg_style="wide",
        shoes=(107, 42, 54), laces=None, glasses=True, facial=None,
        # calm, considered: small amplitude, slow, no overshoot
        motion=dict(amp=0.6, bounce=2, wave=16, tilt=5, frames=14, overshoot=False)),
    "kai": dict(
        name="Kai", sex="m", skin=(201, 142, 99), hair=(106, 68, 41), streak=None, hair_style="tousled",
        horns=(237, 226, 200), horn_style="up", iris=(70, 46, 30), top=(229, 138, 43), top_style="varsity",
        inner=(250, 248, 242), accent=(243, 234, 216), legs=(46, 63, 110), leg_style="cuffed",
        shoes=(248, 248, 244), laces=None, glasses=False, facial="stubble",
        # energetic young adult: largest amplitude, fast, overshoot
        motion=dict(amp=1.2, bounce=9, wave=34, tilt=8, frames=10, overshoot=True)),
    "rowan": dict(
        name="Rowan", sex="m", skin=(122, 78, 51), hair=(30, 26, 26), streak=None, hair_style="short",
        horns=(58, 58, 64), horn_style="low", iris=(40, 28, 22), top=(36, 48, 79), top_style="sweater",
        inner=(36, 48, 79), accent=(58, 72, 108), legs=(90, 94, 102), leg_style="straight",
        shoes=(176, 122, 69), laces=None, glasses=False, facial="beard",
        # steady, restrained: smallest amplitude, slow, nods instead of hops
        motion=dict(amp=0.5, bounce=0, wave=14, tilt=4, frames=14, overshoot=False)),
}
GESTURES = ["idle", "talk", "wave", "think", "celebrate", "asking", "concerned"]


def S(v):
    return v * SS


def shade(c, f):
    return tuple(max(0, min(255, int(x * f))) for x in c[:3]) + (255,)


def rgba(c, a=255):
    return tuple(c[:3]) + (a,)


# ---------------------------------------------------------------- primitives (coordinates in final px)
def ell(d, cx, cy, rx, ry, fill, ow=1.1):
    if ow:
        d.ellipse([S(cx - rx - ow), S(cy - ry - ow), S(cx + rx + ow), S(cy + ry + ow)], fill=OUTLINE)
    d.ellipse([S(cx - rx), S(cy - ry), S(cx + rx), S(cy + ry)], fill=rgba(fill))


def poly(d, pts, fill, ow=1.1):
    sp = [(S(x), S(y)) for x, y in pts]
    if ow:
        d.polygon(sp, fill=rgba(fill), outline=OUTLINE, width=int(S(ow)))
    else:
        d.polygon(sp, fill=rgba(fill))


def stroke(d, pts, w, fill, ow=1.1):
    sp = [(S(x), S(y)) for x, y in pts]
    for wid, col in ((w + 2 * ow, OUTLINE), (w, rgba(fill))):
        if wid <= 0:
            continue
        d.line(sp, fill=col, width=int(S(wid)), joint="curve")
        r = wid / 2
        for x, y in pts:
            d.ellipse([S(x - r), S(y - r), S(x + r), S(y + r)], fill=col)


def line(d, pts, w, col):
    d.line([(S(x), S(y)) for x, y in pts], fill=rgba(col), width=max(1, int(S(w))), joint="curve")


def ik(sh, tgt, l1, l2, side):
    """2-bone IK: returns elbow point; elbow bends away from the body (side = +1 right, -1 left)."""
    dx, dy = tgt[0] - sh[0], tgt[1] - sh[1]
    d = max(1e-3, min(math.hypot(dx, dy), l1 + l2 - 0.05))
    base = math.atan2(dy, dx)
    a = math.acos(max(-1, min(1, (l1 * l1 + d * d - l2 * l2) / (2 * l1 * d))))
    cands = [(sh[0] + l1 * math.cos(base + s * a), sh[1] + l1 * math.sin(base + s * a)) for s in (1, -1)]
    return max(cands, key=lambda e: side * e[0] + 1.2 * e[1])


def ease(t):
    return 0.5 - 0.5 * math.cos(math.pi * max(0, min(1, t)))


def back(t, k=1.6):
    t = max(0, min(1, t))
    return 1 + (k + 1) * (t - 1) ** 3 + k * (t - 1) ** 2


# ---------------------------------------------------------------- head
def draw_head(c, pose):
    lay = Image.new("RGBA", (S(W), S(H)), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    hx, hy = 64, 40
    male = c["sex"] == "m"
    rx, ry = (12.6, 14.2) if male else (12.0, 14.2)
    hair, skin = c["hair"], c["skin"]
    # back hair
    if c["hair_style"] == "bob":
        ell(d, hx, hy - 1, 15.2, 15.5, hair)
        poly(d, [(hx - 15.2, hy - 1), (hx - 14.5, hy + 11), (hx - 9, hy + 12), (hx + 9, hy + 12), (hx + 14.5, hy + 11),
                 (hx + 15.2, hy - 1)], hair)
    elif c["hair_style"] == "updo":
        ell(d, hx + 2, hy - 16, 6.5, 5.5, hair)              # bun
        ell(d, hx, hy - 2, 13.6, 14.2, hair)
    elif c["hair_style"] == "tousled":
        ell(d, hx, hy - 3, 13.8, 13.6, hair)
    else:
        ell(d, hx, hy - 3, 13.2, 13.0, hair)
    # horns (behind the top of the head, drawn before the face)
    for sgn in (-1, 1):
        bx = hx + sgn * 7.5
        if c["horn_style"] == "low":
            pts = [(bx - sgn * 2.6, hy - 11.5), (bx + sgn * 2.8, hy - 12.5), (bx + sgn * 7.5, hy - 16.5)]
        elif c["horn_style"] == "up":
            pts = [(bx - sgn * 2.8, hy - 12), (bx + sgn * 3.0, hy - 13), (bx + sgn * 4.4, hy - 23)]
        else:
            pts = [(bx - sgn * 2.7, hy - 12), (bx + sgn * 2.9, hy - 12.6), (bx + sgn * 5.6, hy - 21)]
        poly(d, pts, c["horns"])
    # ears + face
    ell(d, hx - rx + 0.5, hy + 2, 2.4, 3.2, skin)
    ell(d, hx + rx - 0.5, hy + 2, 2.4, 3.2, skin)
    ell(d, hx, hy, rx, ry, skin)
    if male:  # squarer jaw
        d.rounded_rectangle([S(hx - rx + 0.6), S(hy), S(hx + rx - 0.6), S(hy + ry - 0.2)], radius=S(6.5), fill=rgba(skin))
        d.arc([S(hx - rx + 0.6), S(hy + ry - 13.5), S(hx + rx - 0.6), S(hy + ry + 1.1)], 20, 160, fill=OUTLINE, width=int(S(1)))
    if c["facial"] == "beard":
        beard = rgba(c["hair"], 255)
        d.chord([S(hx - rx + 0.8), S(hy + 1), S(hx + rx - 0.8), S(hy + ry + 1.2)], 0, 180, fill=beard)
        d.rounded_rectangle([S(hx - 4.2), S(hy + 7.2), S(hx + 4.2), S(hy + 9.2)], radius=S(1), fill=beard)  # moustache
        d.ellipse([S(hx - 3.0), S(hy + 9.0), S(hx + 3.0), S(hy + 11.8)], fill=rgba(skin))                  # lip patch
    elif c["facial"] == "stubble":
        lay2 = Image.new("RGBA", lay.size, (0, 0, 0, 0))
        ImageDraw.Draw(lay2).chord([S(hx - rx + 1), S(hy + 2), S(hx + rx - 1), S(hy + ry)], 0, 180,
                                   fill=rgba(shade(skin, 0.72), 120))
        lay.alpha_composite(lay2)
    # blush
    bl = Image.new("RGBA", lay.size, (0, 0, 0, 0))
    bd = ImageDraw.Draw(bl)
    ba = 70 if c["facial"] else 110
    for sgn in (-1, 1):
        bd.ellipse([S(hx + sgn * 7.4 - 2.4), S(hy + 5.2), S(hx + sgn * 7.4 + 2.4), S(hy + 7.0)], fill=(245, 140, 150, ba))
    lay.alpha_composite(bl)
    d = ImageDraw.Draw(lay)
    # eyes
    ey, ex = hy + 2.2, 4.9
    erx, ery = (2.1, 2.5) if male else (2.4, 2.9)
    look = pose.get("look", (0, 0))
    for sgn in (-1, 1):
        x = hx + sgn * ex
        st = pose.get("eyes", "open")
        if st == "blink":
            line(d, [(x - erx, ey + 0.5), (x + erx, ey + 0.5)], 0.9, OUTLINE)
        elif st == "happy":
            d.arc([S(x - erx), S(ey - 1.2), S(x + erx), S(ey + 2.8)], 200, 340, fill=OUTLINE, width=int(S(1)))
        else:
            d.ellipse([S(x - erx), S(ey - ery), S(x + erx), S(ey + ery)], fill=OUTLINE)
            ix, iy = x + look[0] * 0.6, ey + look[1] * 0.6
            d.ellipse([S(ix - erx * 0.72), S(iy - ery * 0.6), S(ix + erx * 0.72), S(iy + ery * 0.8)], fill=rgba(c["iris"]))
            d.ellipse([S(ix - 0.5 - 0.6), S(iy - 1.3 - 0.6), S(ix - 0.5 + 0.6), S(iy - 1.3 + 0.6)], fill=(255, 255, 255, 255))
            if c["sex"] == "f":  # lash flick
                line(d, [(x + sgn * erx * 0.7, ey - ery * 0.8), (x + sgn * (erx + 0.9), ey - ery - 0.3)], 0.7, OUTLINE)
    # brows
    br = pose.get("brows", "neutral")
    bcol = shade(c["hair"], 0.8)
    for sgn in (-1, 1):
        x = hx + sgn * ex
        by = ey - 4.6 - (1.0 if br in ("raised",) else 0)
        if br == "worried":
            pts = [(x - sgn * 1.8, by - 0.9), (x + sgn * 2.0, by + 0.7)]
        elif br == "focus":
            pts = [(x - sgn * 1.8, by + (0.6 if sgn > 0 else -0.6)), (x + sgn * 2.0, by)]
        else:
            pts = [(x - sgn * 1.8, by + 0.2), (x + sgn * 2.0, by - 0.3)]
        line(d, pts, 1.0 if c["sex"] == "f" else 1.3, bcol)
    # glasses
    if c["glasses"]:
        for sgn in (-1, 1):
            x = hx + sgn * ex
            d.ellipse([S(x - 3.9), S(ey - 3.6), S(x + 3.9), S(ey + 3.6)], outline=(150, 105, 70, 255), width=int(S(0.6)))
        line(d, [(hx - 1.1, ey - 0.8), (hx + 1.1, ey - 0.8)], 0.6, (150, 105, 70))
    # nose + mouth
    line(d, [(hx + 0.3, hy + 5.6), (hx - 0.4, hy + 6.8)], 0.7, shade(skin, 0.7))
    my = hy + 9.6
    m = pose.get("mouth", "smile")
    mc = (150, 60, 70, 255)
    if m == "smile":
        d.arc([S(hx - 2.6), S(my - 2.2), S(hx + 2.6), S(my + 1.0)], 20, 160, fill=OUTLINE, width=int(S(0.9)))
    elif m == "flat":
        line(d, [(hx - 1.6, my), (hx + 1.6, my)], 0.8, OUTLINE)
    elif m == "worried":
        d.arc([S(hx - 2.2), S(my - 0.2), S(hx + 2.2), S(my + 2.4)], 200, 340, fill=OUTLINE, width=int(S(0.9)))
    else:
        h = {"open": 2.0, "mid": 1.3, "small": 0.9, "o": 1.6, "wide": 2.6, "grin": 2.2}.get(m, 1.2)
        w = {"o": 1.3, "wide": 3.0, "grin": 3.2}.get(m, 2.2)
        d.ellipse([S(hx - w - 0.5), S(my - h / 2 - 0.5), S(hx + w + 0.5), S(my + h / 2 + 0.5)], fill=OUTLINE)
        d.ellipse([S(hx - w), S(my - h / 2), S(hx + w), S(my + h / 2)], fill=mc)
    # front hair / bangs
    if c["hair_style"] == "bob":
        poly(d, [(hx - 13.6, hy - 2), (hx - 13, hy - 11), (hx - 4, hy - 15.6), (hx + 8, hy - 14.6), (hx + 13.6, hy - 8),
                 (hx + 13.8, hy - 1), (hx + 9, hy - 6), (hx + 4, hy - 4.2), (hx - 1, hy - 6.5), (hx - 6, hy - 4),
                 (hx - 10, hy - 6)], hair)
        if c["streak"]:
            poly(d, [(hx - 9.5, hy - 12.5), (hx - 6, hy - 14), (hx - 5.5, hy - 4.6), (hx - 8.5, hy - 5.6)], c["streak"], ow=0)
    elif c["hair_style"] == "updo":
        poly(d, [(hx - 12.8, hy - 1), (hx - 12, hy - 10), (hx - 3, hy - 14.8), (hx + 8, hy - 13.8), (hx + 12.8, hy - 7),
                 (hx + 12.6, hy - 2), (hx + 6, hy - 8.5), (hx - 2, hy - 9.5), (hx - 9, hy - 7)], hair)
        stroke(d, [(hx - 11.8, hy - 4), (hx - 12.6, hy + 4), (hx - 11.4, hy + 9)], 0.9, hair, ow=0.5)  # loose strand
    elif c["hair_style"] == "tousled":
        poly(d, [(hx - 13.2, hy - 1), (hx - 13.4, hy - 10), (hx - 9, hy - 15), (hx - 4, hy - 17.5), (hx + 1, hy - 15.6),
                 (hx + 6, hy - 17.8), (hx + 11, hy - 14), (hx + 13.6, hy - 8), (hx + 13.2, hy - 2), (hx + 9, hy - 8.6),
                 (hx + 3, hy - 7.2), (hx - 3, hy - 9.6), (hx - 9, hy - 7.6)], hair)
    else:
        poly(d, [(hx - 12.6, hy - 2), (hx - 12.4, hy - 10), (hx - 6, hy - 14.6), (hx + 3, hy - 15), (hx + 11, hy - 12),
                 (hx + 12.8, hy - 3), (hx + 9, hy - 9.4), (hx - 2, hy - 10.4), (hx - 9, hy - 9)], hair)
    k = HEAD_SCALE
    cx, cy = S(64), S(56)
    lay = lay.transform(lay.size, Image.AFFINE, (1 / k, 0, cx - cx / k, 0, 1 / k, cy - cy / k), resample=Image.BICUBIC)
    tilt = pose.get("tilt", 0)
    if tilt:
        lay = lay.rotate(tilt, resample=Image.BICUBIC, center=(cx, cy))
    return lay


# ---------------------------------------------------------------- body
def frame(c, pose):
    img = Image.new("RGBA", (S(W), S(H)), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    male = c["sex"] == "m"
    by = pose.get("body_dy", 0)              # whole body (hops)
    uy = by + pose.get("upper_dy", 0)        # upper body (breath, nods)
    lx = pose.get("lean_dx", 0)
    sq = pose.get("squash", 0)               # landing squash: legs shorter
    sw = 18.5 if male else 15.5              # half shoulder width
    hipw = 14.0 if male else 13.5
    waist = 14.0 if male else 11.5
    hip_y = 109 + by + sq * 0.6
    foot_y = 180
    # legs
    lw = 12.5 if male else 11.5
    for sgn in (-1, 1):
        top = (64 + sgn * (hipw - lw / 2 - 0.5) + lx * 0.3, hip_y - 2)
        if c["leg_style"] == "wide":
            pts = [(top[0] - lw / 2, top[1]), (top[0] + lw / 2, top[1]), (top[0] + sgn * 2 + lw / 2 + 1.5, foot_y - 7 + by),
                   (top[0] + sgn * 2 - lw / 2 - 1.5, foot_y - 7 + by)]
        else:
            pts = [(top[0] - lw / 2, top[1]), (top[0] + lw / 2, top[1]), (top[0] + sgn * 1.2 + lw / 2 - 1, foot_y - 7 + by),
                   (top[0] + sgn * 1.2 - lw / 2 + 1, foot_y - 7 + by)]
        poly(d, pts, c["legs"])
        if c["leg_style"] == "cuffed":
            cx0 = top[0] + sgn * 1.2
            poly(d, [(cx0 - lw / 2 + 0.6, foot_y - 11 + by), (cx0 + lw / 2 - 0.6, foot_y - 11 + by),
                     (cx0 + lw / 2 - 0.8, foot_y - 7 + by), (cx0 - lw / 2 + 0.8, foot_y - 7 + by)], shade(c["legs"], 1.3))
        fx = top[0] + sgn * 2.2
        d.rounded_rectangle([S(fx - 6.2 - 1.1), S(foot_y - 7.5 + by - 1.1), S(fx + 6.2 + 1.1), S(foot_y + by + 1.1)],
                            radius=S(3.5), fill=OUTLINE)
        d.rounded_rectangle([S(fx - 6.2), S(foot_y - 7.5 + by), S(fx + 6.2), S(foot_y + by)], radius=S(3), fill=rgba(c["shoes"]))
        if c["laces"]:
            line(d, [(fx - 2, foot_y - 6 + by), (fx + 2, foot_y - 4.5 + by)], 0.9, c["laces"])
        else:
            line(d, [(fx - 5.5, foot_y - 1.6 + by), (fx + 5.5, foot_y - 1.6 + by)], 0.8, shade(c["shoes"], 0.75))
    # neck
    nx = 64 + lx * 0.8
    d.rectangle([S(nx - 3.6), S(50 + uy), S(nx + 3.6), S(64 + uy)], fill=OUTLINE)
    d.rectangle([S(nx - 2.6), S(50 + uy), S(nx + 2.6), S(64 + uy)], fill=rgba(shade(c["skin"], 0.9)))
    # torso
    sy = 62 + uy
    hem = {"cardigan": 120, "hoodie": 110, "varsity": 111, "sweater": 111}[c["top_style"]] + by
    tx = lx * 0.6
    torso = [(64 - sw + tx, sy + 2), (64 - sw + 2 + tx, sy - 1), (64 + sw - 2 + tx, sy - 1), (64 + sw + tx, sy + 2),
             (64 + waist + 0.5 + tx * 0.5, 96 + uy * 0.6), (64 + hipw + 1, hem), (64 - hipw - 1, hem),
             (64 - waist - 0.5 + tx * 0.5, 96 + uy * 0.6)]
    poly(d, torso, c["top"])
    st = c["top_style"]
    if st == "hoodie":
        poly(d, [(nx - 4.5, sy - 1), (nx + 4.5, sy - 1), (64 + 1.4 + tx * 0.5, hem - 2), (64 - 1.4 + tx * 0.5, hem - 2)], c["inner"], ow=0.8)
        line(d, [(64 + tx * 0.55, sy + 3), (64 + tx * 0.5, hem)], 0.8, shade(c["top"], 0.7))
        d.rectangle([S(64 - hipw - 1), S(hem - 3), S(64 + hipw + 1), S(hem)], fill=rgba(shade(c["top"], 0.9)))
        line(d, [(64 - hipw, hem - 1.6), (64 + hipw, hem - 1.6)], 0.7, c["accent"])
        # star patch
        sx, syy = 64 - 8 + tx * 0.7, sy + 12
        star = [(sx + 3.2 * math.cos(math.radians(-90 + i * 36)) * (1 if i % 2 == 0 else 0.45),
                 syy + 3.2 * math.sin(math.radians(-90 + i * 36)) * (1 if i % 2 == 0 else 0.45)) for i in range(10)]
        poly(d, star, (245, 196, 90), ow=0.5)
    elif st == "cardigan":
        poly(d, [(nx - 5, sy - 1), (nx + 5, sy - 1), (64 + 4 + tx * 0.5, hem - 14), (64 - 4 + tx * 0.5, hem - 14)], c["inner"], ow=0.8)
        line(d, [(64 + 4.5 + tx * 0.5, sy + 4), (64 + 4 + tx * 0.5, hem)], 0.8, shade(c["top"], 0.72))
        for k in range(4):
            yy = sy + 16 + k * 11
            d.ellipse([S(64 + 5.8 + tx * 0.5 - 0.9), S(yy - 0.9), S(64 + 5.8 + tx * 0.5 + 0.9), S(yy + 0.9)], fill=rgba(c["accent"]))
        for sgn in (-1, 1):  # pockets
            d.rectangle([S(64 + sgn * 8 - 3.5), S(hem - 13), S(64 + sgn * 8 + 3.5), S(hem - 12.2)], fill=rgba(shade(c["top"], 0.75)))
    elif st == "varsity":
        poly(d, [(nx - 4.5, sy - 1), (nx + 4.5, sy - 1), (64 + 2.4 + tx * 0.5, hem - 3), (64 - 2.4 + tx * 0.5, hem - 3)], c["inner"], ow=0.8)
        d.rectangle([S(64 - hipw - 1), S(hem - 4), S(64 + hipw + 1), S(hem)], fill=rgba(c["accent"]))
        line(d, [(64 - hipw, hem - 2), (64 + hipw, hem - 2)], 0.9, c["top"])
        for k in range(4):
            yy = sy + 10 + k * 10
            d.ellipse([S(64 + 3.6 + tx * 0.5 - 0.8), S(yy - 0.8), S(64 + 3.6 + tx * 0.5 + 0.8), S(yy + 0.8)], fill=rgba(c["accent"]))
    elif st == "sweater":
        d.chord([S(nx - 6), S(sy - 4), S(nx + 6), S(sy + 3.5)], 0, 180, fill=rgba(c["accent"]))
        for k in (-7, 0, 7):
            line(d, [(64 + k + tx * 0.5, sy + 6), (64 + k + 0.5 + tx * 0.3, hem - 4)], 0.8, c["accent"])
        d.rectangle([S(64 - hipw - 1), S(hem - 3.5), S(64 + hipw + 1), S(hem)], fill=rgba(c["accent"]))
    # head
    hl = draw_head(c, pose)
    off = (int(S(lx)), int(S(uy + pose.get("head_dy", 0))))
    img.alpha_composite(shift(hl, off))
    d = ImageDraw.Draw(img)
    # arms (in front of torso and head)
    l1, l2 = (23.5, 21.5) if male else (22, 20)
    aw = 9.4 if male else 8.2
    sleeve = c["accent"] if st == "varsity" else c["top"]
    hands = pose.get("hands", {})
    for sgn in (1, -1):
        shp = (64 + sgn * (sw - 3.2) + tx, sy + 3.5)
        tgt = hands.get(sgn, (shp[0] + sgn * 4, shp[1] + 43.5))
        tgt = (tgt[0] + tx * 0.5, tgt[1])
        el = ik(shp, tgt, l1, l2, sgn)
        # forearm end (wrist) stops a little before the hand centre
        stroke(d, [shp, el, tgt], aw, sleeve)
        if st == "varsity":
            v = (tgt[0] - el[0], tgt[1] - el[1]); n = math.hypot(*v) or 1
            cf = (tgt[0] - v[0] / n * 3.4, tgt[1] - v[1] / n * 3.4)
            stroke(d, [cf, (tgt[0] - v[0] / n * 1.6, tgt[1] - v[1] / n * 1.6)], aw, c["top"], ow=0)
        if st == "hoodie":
            v = (tgt[0] - el[0], tgt[1] - el[1]); n = math.hypot(*v) or 1
            cf = (tgt[0] - v[0] / n * 3.0, tgt[1] - v[1] / n * 3.0)
            stroke(d, [cf, (tgt[0] - v[0] / n * 1.8, tgt[1] - v[1] / n * 1.8)], aw - 0.4, c["accent"], ow=0)
        hr = 3.5 if male else 3.1
        ell(d, tgt[0], tgt[1], hr, hr * (0.8 if pose.get("palm", {}).get(sgn) else 1.0), c["skin"])
        if c["name"] in ("Maya", "Rowan") and sgn == -1:  # smartwatch / watch on the left wrist
            v = (tgt[0] - el[0], tgt[1] - el[1]); n = math.hypot(*v) or 1
            wpt = (tgt[0] - v[0] / n * 4.4, tgt[1] - v[1] / n * 4.4)
            d.ellipse([S(wpt[0] - 1.6), S(wpt[1] - 1.6), S(wpt[0] + 1.6), S(wpt[1] + 1.6)], fill=(60, 64, 72, 255))
    draw_fx(d, c, pose)
    return img.resize((W, H), Image.LANCZOS)


def shift(lay, off):
    out = Image.new("RGBA", lay.size, (0, 0, 0, 0))
    out.alpha_composite(lay.crop((max(0, -off[0]), max(0, -off[1]), lay.size[0], lay.size[1])),
                        dest=(max(0, off[0]), max(0, off[1])))
    return out


def draw_fx(d, c, pose):
    for kind, t in pose.get("fx", []):
        if kind == "bubble":
            pts = [(86, 30, 1.6, 0.15), (92, 22, 2.4, 0.3)]
            for x, y, r, th in pts:
                if t > th:
                    ell(d, x, y, r, r, (255, 255, 255), ow=0.8)
            if t > 0.45:
                ell(d, 107, 12, 13, 8.5, (255, 255, 255), ow=0.9)
                n = 1 + int(((t - 0.45) / 0.55) * 3.2) % 4
                for k in range(min(3, n)):
                    d.ellipse([S(101 + k * 6 - 1.3), S(12 - 1.3), S(101 + k * 6 + 1.3), S(12 + 1.3)], fill=OUTLINE)
        elif kind == "sparkle":
            for (x, y, r, ph) in [(20, 34, 7.0, 0.0), (108, 28, 7.5, 0.33), (16, 82, 5.5, 0.66), (112, 80, 6.0, 0.5)][: pose.get("nspark", 4)]:
                k = 0.5 + 0.5 * math.sin(2 * math.pi * (t + ph))
                rr = r * (0.55 + 0.45 * k)
                col = (255, 206, 84) if ph < 0.5 else (255, 160, 190)
                star = [(x + rr * math.cos(math.radians(i * 45)) * (1 if i % 2 == 0 else 0.3),
                         y + rr * math.sin(math.radians(i * 45)) * (1 if i % 2 == 0 else 0.3)) for i in range(8)]
                poly(d, star, col, ow=0.6)
        elif kind == "question":
            k = back(min(1, t * 2.5)) if c["motion"]["overshoot"] else ease(min(1, t * 2.5))
            x, y, s = 98, 16, 6.5 * max(0.05, k)
            for wid, col in ((3.4, OUTLINE), (2.0, (124, 98, 214, 255))):
                d.arc([S(x - s), S(y - s), S(x + s), S(y + s * 0.9)], 160, 400, fill=col, width=int(S(wid)))
                d.line([(S(x + s * 0.05), S(y + s * 0.85)), (S(x), S(y + s * 1.25))], fill=col, width=int(S(wid)))
                r = wid * 0.55
                d.ellipse([S(x - r), S(y + s * 1.75 - r), S(x + r), S(y + s * 1.75 + r)], fill=col)
        elif kind == "heart":
            k = ease(min(1, t * 2))
            x, y, s = 98, 22 - 4 * t, 4.2 * k
            if s > 0.3:
                pts = [(x + s * 16 * math.sin(a) ** 3 / 16, y - s * (13 * math.cos(a) - 5 * math.cos(2 * a) - 2 * math.cos(3 * a) - math.cos(4 * a)) / 16)
                       for a in [i * 2 * math.pi / 40 for i in range(40)]]
                poly(d, pts, (246, 150, 170), ow=0.7)


# ---------------------------------------------------------------- gestures
def rest(sgn, sw):
    return (64 + sgn * (sw - 3.2) + sgn * 6, 65.5 + 40.5)


def gesture(c, g):
    m = c["motion"]
    male = c["sex"] == "m"
    sw = 18.5 if male else 15.5
    n = m["frames"]
    amp = m["amp"]
    out = []
    for i in range(n):
        t = i / n
        p = dict(mouth="smile", eyes="open", brows="neutral", hands={}, fx=[])
        R = (64 + sw - 3.2, 65.5)
        L = (64 - sw + 3.2, 65.5)
        if g == "idle":
            p["upper_dy"] = -0.9 * amp * math.sin(2 * math.pi * t) - 0.2
            p["lean_dx"] = 0.7 * amp * math.sin(2 * math.pi * t + 1)
            p["tilt"] = 1.5 * amp * math.sin(2 * math.pi * t)
            if i in (int(n * 0.62), int(n * 0.62) + 1):
                p["eyes"] = "blink"
            for s in (1, -1):
                rx, ry = rest(s, sw)
                p["hands"][s] = (rx, ry + p["upper_dy"])
        elif g == "talk":
            seq = ["mid", "open", "small", "open", "wide" if amp > 0.8 else "open", "mid", "small", "smile"]
            p["mouth"] = seq[(i * len(seq)) // n]
            p["tilt"] = 2.5 * amp * math.sin(2 * math.pi * t)
            p["upper_dy"] = -0.6 * amp * abs(math.sin(2 * math.pi * t))
            beat = abs(math.sin(2 * math.pi * t * 2))
            p["hands"][1] = (R[0] + 4 + 3 * amp, R[1] + 30 - (2 + 4 * amp) * beat)
            p["palm"] = {1: True}
            p["hands"][-1] = rest(-1, sw)
            if c["name"] == "Juno":  # small self-contained gesture near the chest
                p["hands"][1] = (64 + 9, 92 - 2.5 * beat)
        elif g == "wave":
            raise_h = {"Maya": -16, "Juno": -10, "Kai": -22, "Rowan": -4}[c["name"]]
            ramp = ease(min(1, t * 4)) if i < n // 4 else 1
            k = math.sin(2 * math.pi * t * 2)
            ang = math.radians(m["wave"] * k)
            base = (R[0] + 15, R[1] + raise_h)
            hx = base[0] + 7 * math.sin(ang)
            hy = base[1] + 3 * (1 - math.cos(ang))
            rr = rest(1, sw)
            p["hands"][1] = (rr[0] + (hx - rr[0]) * ramp, rr[1] + (hy - rr[1]) * ramp)
            p["palm"] = {1: True}
            p["hands"][-1] = rest(-1, sw)
            p["tilt"] = -m["tilt"] * 0.7 * ramp
            p["lean_dx"] = 1.0 * amp * ramp
            p["mouth"] = "grin" if amp > 0.8 else "smile"
            if amp > 0.8 and 0.3 < t < 0.8:
                p["eyes"] = "happy"
            p["upper_dy"] = -0.8 * amp * abs(k)
        elif g == "think":
            ramp = ease(min(1, t * 3))
            chin = (64 + 5, 60) if c["name"] != "Juno" else (64 + 12, 54)
            rr, rl = rest(1, sw), rest(-1, sw)
            p["hands"][1] = (rr[0] + (chin[0] - rr[0]) * ramp, rr[1] + (chin[1] - rr[1]) * ramp)
            fold = (64 + 7, 98)
            p["hands"][-1] = (rl[0] + (fold[0] - rl[0]) * ramp, rl[1] + (fold[1] - rl[1]) * ramp)
            p["look"] = (1.2 * ramp, -1.4 * ramp)
            p["brows"] = "focus"
            p["mouth"] = "flat"
            p["tilt"] = m["tilt"] * 0.6 * ramp + 0.8 * math.sin(2 * math.pi * t)
            p["fx"] = [("bubble", t)]
        elif g == "celebrate":
            ph = (t * 2) % 1 if c["name"] in ("Maya", "Kai") else t
            hop = math.sin(math.pi * ph) if m["bounce"] else 0
            p["body_dy"] = -m["bounce"] * hop
            if m["bounce"] and ph > 0.9:
                p["squash"] = 2
            p["eyes"] = "happy"
            p["mouth"] = "grin"
            p["fx"] = [("sparkle", t)]
            p["nspark"] = 4 if amp >= 0.9 else 2
            if c["name"] == "Maya":
                for s, B in ((1, R), (-1, L)):
                    p["hands"][s] = (B[0] + s * 12, B[1] - 26 - 3 * hop)
                    p["palm"] = {1: True, -1: True}
            elif c["name"] == "Kai":
                p["hands"][1] = (R[0] + 5, R[1] - 34 + 8 * (1 - hop))
                p["hands"][-1] = (64 - 6, 86 - 3 * hop)
            elif c["name"] == "Juno":
                clap = abs(math.sin(2 * math.pi * t * 2))
                for s in (1, -1):
                    p["hands"][s] = (64 + s * (1.8 + 4 * clap), 80)
                p["upper_dy"] = -1.2 * clap
                p["body_dy"] = -m["bounce"] * clap
            else:  # Rowan: a contained fist pump at the chest and a nod
                pump = ease(min(1, t * 3)) if t < 0.5 else 1 - 0.4 * ease((t - 0.5) * 2)
                p["hands"][1] = (64 + 10, 92 - 8 * pump)
                p["hands"][-1] = rest(-1, sw)
                p["upper_dy"] = 1.2 * math.sin(2 * math.pi * t)
                p["eyes"] = "happy" if 0.25 < t < 0.75 else "open"
        elif g == "asking":
            ramp = (back if m["overshoot"] else ease)(min(1, t * 3))
            p["tilt"] = m["tilt"] * ramp
            p["brows"] = "raised"
            p["mouth"] = "o" if 0.2 < t < 0.5 else "smile"
            rr = rest(1, sw)
            palm = (R[0] + 9, R[1] + 30 - 1.5 * math.sin(2 * math.pi * t))
            p["hands"][1] = (rr[0] + (palm[0] - rr[0]) * ramp, rr[1] + (palm[1] - rr[1]) * ramp)
            p["palm"] = {1: True}
            p["hands"][-1] = rest(-1, sw)
            p["look"] = (0.6, -0.4)
            p["fx"] = [("question", t)]
        elif g == "concerned":
            ramp = ease(min(1, t * 3))
            p["brows"] = "worried"
            p["mouth"] = "worried"
            p["head_dy"] = 1.4 * ramp + 0.7 * math.sin(2 * math.pi * t) * amp
            p["tilt"] = -m["tilt"] * 0.5 * ramp
            p["upper_dy"] = 0.6 * ramp
            for s in (1, -1):
                rr = rest(s, sw)
                cl = (64 + s * 2.6, 88)
                p["hands"][s] = (rr[0] + (cl[0] - rr[0]) * ramp, rr[1] + (cl[1] - rr[1]) * ramp)
            p["look"] = (0, 0.6)
            p["fx"] = [("heart", t)] if c["name"] in ("Maya", "Juno") else []
        out.append(p)
    return out


def main():
    args = [a for a in sys.argv[1:]]
    preview = None
    if "--preview" in args:
        preview = args[args.index("--preview") + 1]
        del args[args.index("--preview"):args.index("--preview") + 2]
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    out = args[0] if args else os.path.join(root, "roster-gestures")
    sheet = []
    for cid, c in CHARS.items():
        os.makedirs(os.path.join(out, cid), exist_ok=True)
        man = dict(character=c["name"], id=cid, status="staging, not wired into the app", frame_size=[W, H], fps=FPS,
                   source="design/scripts/make_roster_gestures.py (procedural, no image input)", gestures={})
        rows = []
        for g in GESTURES:
            frames = [frame(c, p) for p in gesture(c, g)]
            path = os.path.join(out, cid, g + ".webp")
            frames[0].save(path, save_all=True, append_images=frames[1:], duration=int(1000 / FPS), loop=0,
                           quality=QUALITY, method=6, alpha_quality=90)
            man["gestures"][g] = dict(file=g + ".webp", frames=len(frames), loop=True,
                                      bytes=os.path.getsize(path))
            rows.append((g, frames))
        man["total_bytes"] = sum(v["bytes"] for v in man["gestures"].values())
        with open(os.path.join(out, cid, "manifest.json"), "w") as f:
            json.dump(man, f, indent=2)
            f.write("\n")
        print(f"{cid}: {man['total_bytes']} B ({man['total_bytes'] / 1024:.1f} KiB)")
        sheet.append((c, rows))
    if preview:
        contact(sheet, preview)


def contact(sheet, path, picks=4):
    cw, ch = W, H
    cols = len(GESTURES) * picks
    img = Image.new("RGB", (70 + cols * cw // 2 + 10, 30 + len(sheet) * (ch // 2 + 26)), (250, 247, 255))
    d = ImageDraw.Draw(img)
    for gi, g in enumerate(GESTURES):
        d.text((70 + gi * picks * cw // 2 + 4, 8), g, fill=(60, 40, 70))
    for r, (c, rows) in enumerate(sheet):
        y = 30 + r * (ch // 2 + 26)
        d.text((6, y + ch // 4), c["name"], fill=(60, 40, 70))
        for gi, (g, frames) in enumerate(rows):
            idx = [int(k * len(frames) / picks) for k in range(picks)]
            for k, fi in enumerate(idx):
                x = 70 + (gi * picks + k) * cw // 2
                bg = Image.new("RGBA", (cw, ch), (236, 232, 250, 255) if gi % 2 == 0 else (226, 244, 238, 255))
                bg.alpha_composite(frames[fi])
                img.paste(bg.convert("RGB").resize((cw // 2, ch // 2), Image.LANCZOS), (x, y))
    img.save(path)
    print("preview:", path, img.size)


if __name__ == "__main__":
    main()
