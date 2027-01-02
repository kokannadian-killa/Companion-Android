#!/usr/bin/env python3
"""Juno AI-made layered stills (v3), staged and not shipping.

Inputs (GenerateImage, 2026-12-24, references from roster sheet v2), committed under design/raw/:
  juno-ai-portrait-raw-v3.jpg        bust portrait, no horns, white background
  juno-ai-fullbody-front-raw-v3.jpg  full-body front, no horns, white background
  juno-ai-horn-raw-v3.jpg            one plum horn (viewer-right; mirrored for viewer-left)

The script mattes the white backgrounds (border flood fill plus enclosed background gaps,
edge alpha and white decontamination), places the full body in the 192x256 overlay frame
(feet y=250, centre x=96) and builds the separate horn and halo layers. Horns, halo,
badges and glows are optional; horns and halo are off by default.
The halo is drawn in code. Badges and glow mockups are drawn in code and appear only in
the review preview, not as shipped assets.

Usage:
  python3 design/scripts/make_juno_ai_v3.py [--out DIR] [--preview PATH]
  python3 design/scripts/make_juno_ai_v3.py --preview-only PATH   (uses existing layers)
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
from scipy import ndimage

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

# ---------------------------------------------------------------- matting

def matte(path, keep_boxes=(), t_bg=226, sat_bg=24):
    """White-background matte. keep_boxes: (x0, y0, x1, y1) regions of enclosed near-white
    pixels that belong to the character (eye highlights) and must stay opaque."""
    rgb = np.asarray(Image.open(path).convert("RGB")).astype(np.float32)
    mn = rgb.min(2)
    mx = rgb.max(2)
    nearwhite = (mn >= t_bg) & ((mx - mn) <= sat_bg)
    lab, n = ndimage.label(nearwhite, structure=np.ones((3, 3)))
    border = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    bg_ids = set(border)
    for i in range(1, n + 1):
        if i in border:
            continue
        ys, xs = np.where(lab == i)
        if len(ys) < 6:
            continue
        cx, cy = xs.mean(), ys.mean()
        if any(x0 <= cx <= x1 and y0 <= cy <= y1 for x0, y0, x1, y1 in keep_boxes):
            continue
        bg_ids.add(i)
    bg = np.isin(lab, list(bg_ids))
    fg = ~bg
    dist_bg = ndimage.distance_transform_edt(~bg)
    band = fg & (dist_bg <= 3.0)
    core = fg & (dist_bg > 3.0)
    _, (iy, ix) = ndimage.distance_transform_edt(~core, return_indices=True)
    F = rgb[iy, ix]
    w = np.clip(255.0 - F, 0, None)
    num = ((255.0 - rgb) * w).sum(2)
    den = (w * w).sum(2) + 1e-6
    a_est = np.clip(num / den, 0, 1)
    alpha = np.ones(rgb.shape[:2], np.float32)
    alpha[bg] = 0
    alpha[band] = a_est[band]
    out = rgb.copy()
    ab = alpha[..., None]
    dec = np.clip((rgb - (1 - ab) * 255.0) / np.maximum(ab, 1e-3), 0, 255)
    out[band] = dec[band]
    rgba = np.dstack([out, alpha * 255]).round().clip(0, 255).astype(np.uint8)
    return Image.fromarray(rgba, "RGBA")


def resize_rgba(im, size):
    """Resize with premultiplied alpha so transparent pixels do not darken the edges."""
    a = np.asarray(im).astype(np.float32)
    al = a[..., 3:4] / 255.0
    pm = np.concatenate([a[..., :3] * al, a[..., 3:4]], axis=2)
    pim = Image.fromarray(pm.round().clip(0, 255).astype(np.uint8), "RGBA").resize(size, Image.LANCZOS)
    p = np.asarray(pim).astype(np.float32)
    al2 = p[..., 3:4] / 255.0
    rgb = np.where(al2 > 0.002, p[..., :3] / np.maximum(al2, 1e-4), 0)
    out = np.concatenate([rgb, p[..., 3:4]], axis=2).round().clip(0, 255).astype(np.uint8)
    return Image.fromarray(out, "RGBA")


def alpha_bbox(im, t=20):
    a = np.asarray(im)[..., 3]
    ys, xs = np.where(a > t)
    return int(xs.min()), int(ys.min()), int(xs.max()), int(ys.max())


# ---------------------------------------------------------------- horns

HORN_BASE_SRC = (491.5, 866.0)  # centre of the horn root in the horn raw, source px


def place_horn(horn, canvas_size, root, height_px, src_h, mirror=False, angle=0.0):
    """Draw the horn so its root point lands on root. mirror makes the viewer-left horn."""
    src = horn.transpose(Image.FLIP_LEFT_RIGHT) if mirror else horn
    bx = (src.size[0] - 1 - HORN_BASE_SRC[0]) if mirror else HORN_BASE_SRC[0]
    by = HORN_BASE_SRC[1]
    s = height_px / src_h
    th = math.radians(angle)
    c, sn = math.cos(th), math.sin(th)
    inv = 1.0 / s
    a, b = inv * c, inv * sn
    d, e = -inv * sn, inv * c
    rx, ry = root
    c0 = bx - (a * rx + b * ry)
    f0 = by - (d * rx + e * ry)
    arr = np.asarray(src).astype(np.float32)
    al = arr[..., 3:4] / 255.0
    pm = np.concatenate([arr[..., :3] * al, arr[..., 3:4]], axis=2)
    chans = []
    for k in range(4):
        ch = Image.fromarray(pm[..., k].astype(np.float32), "F")
        out = ch.transform(canvas_size, Image.AFFINE, (a, b, c0, d, e, f0), resample=Image.BICUBIC)
        chans.append(np.asarray(out).astype(np.float32))
    pm_out = np.stack(chans, axis=2)
    al2 = np.clip(pm_out[..., 3:4] / 255.0, 0, 1)
    rgb = np.where(al2 > 0.004, pm_out[..., :3] / np.maximum(al2, 1e-4), 0)
    rgba = np.concatenate([rgb, al2 * 255.0], axis=2).round().clip(0, 255).astype(np.uint8)
    return Image.fromarray(rgba, "RGBA")


def halo_layer(size, cx, cy, rx, ry, stroke):
    ss = 4
    W, H = size
    im = Image.new("RGBA", (W * ss, H * ss), (0, 0, 0, 0))
    box = [(cx - rx) * ss, (cy - ry) * ss, (cx + rx) * ss, (cy + ry) * ss]
    glow = Image.new("RGBA", im.size, (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse(box, outline=(255, 220, 120, 170), width=int(stroke * ss * 2.4))
    glow = glow.filter(ImageFilter.GaussianBlur(ss * 1.4))
    im.alpha_composite(glow)
    d = ImageDraw.Draw(im)
    d.ellipse(box, outline=(214, 168, 72, 220), width=max(1, int(round(stroke * ss * 1.15))))
    inset = stroke * ss * 0.35
    d.ellipse([box[0] + inset, box[1] + inset * 0.6, box[2] - inset, box[3] - inset * 0.6],
              outline=(255, 246, 205, 245), width=max(1, int(round(stroke * ss * 0.55))))
    return im.resize(size, Image.LANCZOS)


def with_opacity(im, k):
    a = np.asarray(im).astype(np.float32).copy()
    a[..., 3] *= k
    return Image.fromarray(a.round().clip(0, 255).astype("uint8"), "RGBA")


def scaled_about(im, k, pivot):
    if k <= 0:
        return Image.new("RGBA", im.size, (0, 0, 0, 0))
    px, py = pivot
    inv = 1.0 / k
    arr = np.asarray(im).astype(np.float32)
    al = arr[..., 3:4] / 255.0
    pm = np.concatenate([arr[..., :3] * al, arr[..., 3:4]], axis=2)
    chans = []
    for i in range(4):
        ch = Image.fromarray(pm[..., i].astype(np.float32), "F")
        out = ch.transform(im.size, Image.AFFINE, (inv, 0, px - px * inv, 0, inv, py - py * inv), resample=Image.BICUBIC)
        chans.append(np.asarray(out).astype(np.float32))
    pm_out = np.stack(chans, axis=2)
    al2 = np.clip(pm_out[..., 3:4] / 255.0, 0, 1)
    rgb = np.where(al2 > 0.004, pm_out[..., :3] / np.maximum(al2, 1e-4), 0)
    rgba = np.concatenate([rgb, al2 * 255.0], axis=2).round().clip(0, 255).astype(np.uint8)
    return Image.fromarray(rgba, "RGBA")


# ---------------------------------------------------------------- layout constants

F_W, F_H = 192, 256
FEET_Y, CENTRE_X = 250, 96
HEAD_TOP_Y = 10  # full-body hair top in the 192x256 frame

# Shared overlay layer canvas, 1x. Holds the full-size horns and the halo.
# The review preview uses a slightly larger canvas for the uncut glow mockups. The 192x256 frame sits at (OFF_X, OFF_Y).
OFF_X, OFF_Y = 24, 48
CAN_W, CAN_H = F_W + 2 * OFF_X, F_H + OFF_Y + 32  # 240 x 336

# Horn roots in 192x256 frame coordinates (centre of each root where it meets the hair).
ROOT_L = (84.0, 20.0)
ROOT_R = (108.0, 20.0)
HORN_H_1X = 47.5          # full-size horn height, 1x frame px
HORN_SCALE_START = 0.28   # first visible step on the dark side
HORN_SCALE_HALF = 0.64
HORN_SCALE_FULL = 1.0

HALO_OPACITY_START = 0.30
HALO_OPACITY_HALF = 0.65
HALO_OPACITY_FULL = 1.0

# Portrait: 768 wide. Layers live on a canvas with top padding for horns and halo.
PORT_W = 768
PORT_PAD_TOP = 300


def save(im, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path, optimize=True)


def build(out_root):
    raw = os.path.join(ROOT, "design", "raw")
    portrait = matte(os.path.join(raw, "juno-ai-portrait-raw-v3.jpg"),
                     keep_boxes=[(500, 308, 514, 322), (366, 320, 378, 334),
                                 (349, 342, 362, 356), (515, 331, 527, 344)])
    full = matte(os.path.join(raw, "juno-ai-fullbody-front-raw-v3.jpg"),
                 keep_boxes=[(372, 138, 380, 150), (424, 148, 436, 165), (208, 666, 214, 678)])
    horn = matte(os.path.join(raw, "juno-ai-horn-raw-v3.jpg"))
    hb = alpha_bbox(horn)
    horn_src_h = hb[3] - hb[1] + 1

    # full body placement
    fb = alpha_bbox(full)
    src_top, src_bot = fb[1], fb[3]
    cx_src = (fb[0] + fb[2]) / 2.0
    scale = (FEET_Y - HEAD_TOP_Y) / (src_bot - src_top)

    def place_body(canvas, scale_mul, off):
        W, H = full.size
        s = scale * scale_mul
        sm = resize_rgba(full, (round(W * s), round(H * s)))
        sx, sy = sm.size[0] / W, sm.size[1] / H
        px = CENTRE_X * scale_mul + off[0] - cx_src * sx
        py = FEET_Y * scale_mul + off[1] - src_bot * sy
        canvas.alpha_composite(sm, (round(px), round(py)))

    stand = Image.new("RGBA", (F_W, F_H), (0, 0, 0, 0))
    place_body(stand, 1, (0, 0))
    master = Image.new("RGBA", (F_W * 4, F_H * 4), (0, 0, 0, 0))
    place_body(master, 4, (0, 0))

    d = os.path.join(out_root, "design", "roster-juno")
    save(stand, os.path.join(d, "juno_ai_v3_stand_192x256.png"))
    save(master, os.path.join(d, "juno_ai_v3_stand_768x1024_master.png"))

    # overlay layers
    layers = {}
    for mul, tag in ((1, "1x"), (4, "4x")):
        size = (CAN_W * mul, CAN_H * mul)
        off = (OFF_X * mul, OFF_Y * mul)
        hh = HORN_H_1X * mul
        L = place_horn(horn, size, (ROOT_L[0] * mul + off[0], ROOT_L[1] * mul + off[1]), hh, horn_src_h, mirror=True)
        R = place_horn(horn, size, (ROOT_R[0] * mul + off[0], ROOT_R[1] * mul + off[1]), hh, horn_src_h, mirror=False)
        both = Image.new("RGBA", size, (0, 0, 0, 0))
        both.alpha_composite(L)
        both.alpha_composite(R)
        halo = halo_layer(size, CENTRE_X * mul + off[0], 1.5 * mul + off[1], 23 * mul, 5.2 * mul, 1.4 * mul)
        base_on_canvas = Image.new("RGBA", size, (0, 0, 0, 0))
        base_on_canvas.alpha_composite(stand if mul == 1 else master, off)
        prefix = f"juno_ai_v3_layers_canvas_{CAN_W * mul}x{CAN_H * mul}_{tag}"
        save(base_on_canvas, os.path.join(d, f"{prefix}_base.png"))
        save(L, os.path.join(d, f"{prefix}_horn_left.png"))
        save(R, os.path.join(d, f"{prefix}_horn_right.png"))
        save(both, os.path.join(d, f"{prefix}_horns.png"))
        save(halo, os.path.join(d, f"{prefix}_halo.png"))
        layers[tag] = {"base": base_on_canvas, "left": L, "right": R, "horns": both, "halo": halo}

    # portrait
    pw, ph = portrait.size
    ps = PORT_W / pw
    por = resize_rgba(portrait, (PORT_W, round(ph * ps)))
    save(por, os.path.join(d, "juno_ai_v3_portrait_768w.png"))

    # portrait proportions relative to the 1x frame, matched by hair width
    fa = np.asarray(stand)[..., 3]
    best = 0
    for y in range(F_H):
        xs = np.where(fa[y] > 20)[0]
        if len(xs) and xs.max() - xs.min() > best and y < 80:
            best = xs.max() - xs.min()
    hair_1x = best
    pa = np.asarray(por)[..., 3]
    pbest = 0
    ptop = alpha_bbox(por)[1]
    for y in range(ptop, min(por.size[1], ptop + 450)):
        xs = np.where(pa[y] > 20)[0]
        if len(xs) and xs.max() - xs.min() > pbest:
            pbest = xs.max() - xs.min()
            pcx = (xs.min() + xs.max()) / 2.0
    k = pbest / hair_1x  # portrait px per 1x frame px

    psize = (PORT_W, por.size[1] + PORT_PAD_TOP)
    pbase = Image.new("RGBA", psize, (0, 0, 0, 0))
    pbase.alpha_composite(por, (0, PORT_PAD_TOP))
    # map frame root to portrait: x relative to centre, y relative to head top
    def pmap(pt):
        x = pcx + (pt[0] - CENTRE_X) * k
        y = PORT_PAD_TOP + ptop + (pt[1] - HEAD_TOP_Y) * k
        return (x, y)
    pl = pmap(ROOT_L)
    pr = pmap(ROOT_R)
    phh = HORN_H_1X * k
    PL = place_horn(horn, psize, pl, phh, horn_src_h, mirror=True)
    PR = place_horn(horn, psize, pr, phh, horn_src_h, mirror=False)
    PB = Image.new("RGBA", psize, (0, 0, 0, 0))
    PB.alpha_composite(PL)
    PB.alpha_composite(PR)
    halo_cy = PORT_PAD_TOP + ptop + (1.5 - HEAD_TOP_Y) * k
    PH = halo_layer(psize, pcx, halo_cy, 23 * k, 5.2 * k, 1.4 * k)
    tag = f"juno_ai_v3_portrait_canvas_{psize[0]}x{psize[1]}"
    save(pbase, os.path.join(d, f"{tag}_base.png"))
    save(PL, os.path.join(d, f"{tag}_horn_left.png"))
    save(PR, os.path.join(d, f"{tag}_horn_right.png"))
    save(PB, os.path.join(d, f"{tag}_horns.png"))
    save(PH, os.path.join(d, f"{tag}_halo.png"))

    info = {
        "scale": scale, "hair_1x": hair_1x, "portrait_hair": pbest, "portrait_k": k,
        "portrait_top": ptop, "portrait_centre": pcx, "portrait_roots": (pl, pr),
        "portrait_size": psize, "portrait_horn_h": phh,
    }
    return {"stand": stand, "master": master, "layers": layers, "portrait": por,
            "pbase": pbase, "phorns": (PL, PR, PB), "phalo": PH, "info": info}


# ---------------------------------------------------------------- preview helpers

FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
FONT_B = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"


def font(size, bold=False):
    return ImageFont.truetype(FONT_B if bold else FONT, size)


def glow_mock(size, cx, cy, kind, strength, unit=1.0):
    """Mockup glow, code-drawn, preview only. kind 'good': soft round warm glow.
    kind 'dark': taller purple glow with a pointed top and a red centre."""
    if strength <= 0:
        return Image.new("RGBA", size, (0, 0, 0, 0))
    W, H = size
    ss = 2
    im = Image.new("RGBA", (W * ss, H * ss), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    u = unit * ss
    if kind == "good":
        rx, ry = 78 * u, 118 * u
        d.ellipse([cx * ss - rx, cy * ss - ry, cx * ss + rx, cy * ss + ry], fill=(255, 214, 140, int(200 * strength)))
        im = im.filter(ImageFilter.GaussianBlur(16 * u))
        core = Image.new("RGBA", im.size, (0, 0, 0, 0))
        dc = ImageDraw.Draw(core)
        dc.ellipse([cx * ss - rx * 0.62, cy * ss - ry * 0.7, cx * ss + rx * 0.62, cy * ss + ry * 0.7],
                   fill=(255, 236, 190, int(150 * strength)))
        core = core.filter(ImageFilter.GaussianBlur(10 * u))
        im.alpha_composite(core)
    else:
        rx, ry = 70 * u, 140 * u
        top = cy * ss - ry
        pts = [(cx * ss, top - 10 * u), (cx * ss + rx * 0.55, top + ry * 0.35), (cx * ss + rx, cy * ss),
               (cx * ss + rx * 0.7, cy * ss + ry * 0.75), (cx * ss, cy * ss + ry),
               (cx * ss - rx * 0.7, cy * ss + ry * 0.75), (cx * ss - rx, cy * ss),
               (cx * ss - rx * 0.55, top + ry * 0.35)]
        d.polygon(pts, fill=(120, 40, 170, int(190 * strength)))
        im = im.filter(ImageFilter.GaussianBlur(14 * u))
        core = Image.new("RGBA", im.size, (0, 0, 0, 0))
        dc = ImageDraw.Draw(core)
        dc.ellipse([cx * ss - rx * 0.55, cy * ss - ry * 0.55, cx * ss + rx * 0.55, cy * ss + ry * 0.6],
                   fill=(200, 40, 70, int(150 * strength)))
        core = core.filter(ImageFilter.GaussianBlur(9 * u))
        im.alpha_composite(core)
    return im.resize((W, H), Image.LANCZOS)


def badge(kind, px=64, border=True):
    """Steady black-and-white range symbol: crescent, half-disc or sun."""
    S = 4
    N = px * S
    ink = (32, 29, 38, 255)
    fill = (255, 255, 255, 255)
    im = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([0, 0, N - 1, N - 1], radius=N * 0.22, fill=fill, outline=ink if border else None, width=max(1, round(N * 0.035)))
    symbol = Image.new("L", (N, N), 0)
    m = ImageDraw.Draw(symbol)
    c = N / 2
    r = N * 0.36
    box = [c - r, c - r, c + r, c + r]
    if kind == "neutral":
        m.ellipse(box, fill=255)
        inner = r - N * 0.055
        m.ellipse([c - inner, c - inner, c + inner, c + inner], fill=0)
        m.pieslice(box, 90, 270, fill=255)
    elif kind == "dark":
        m.ellipse(box, fill=255)
        m.ellipse([c - r * 0.42, c - r * 1.12, c + r * 1.30, c + r * 0.60], fill=0)
    elif kind == "good":
        pts = []
        for i in range(16):
            a = math.radians(-90 + i * 22.5)
            rr = r * (1.10 if i % 2 == 0 else 0.62)
            pts.append((c + math.cos(a) * rr, c + math.sin(a) * rr))
        m.polygon(pts, fill=255)
    else:
        raise ValueError(kind)
    im.paste(Image.new("RGBA", (N, N), ink), (0, 0), symbol)
    return im.resize((px, px), Image.LANCZOS)


def compose_overlay(L, horn_scale=0.0, halo_op=0.0, glow=None, glow_strength=0.0):
    """Compose one overlay state on the shared canvas. Stacking, back to front:
    glow mockup, horns (left, right), halo, base character (hair covers the horn roots)."""
    base = L["base"]
    size = base.size
    mul = size[0] // CAN_W
    c = Image.new("RGBA", size, (0, 0, 0, 0))
    if glow and glow_strength > 0:
        c.alpha_composite(glow_mock(size, (CENTRE_X + OFF_X) * mul, (130 + OFF_Y) * mul, glow, glow_strength, unit=mul))
    if horn_scale > 0:
        off = (OFF_X * mul, OFF_Y * mul)
        c.alpha_composite(scaled_about(L["left"], horn_scale, (ROOT_L[0] * mul + off[0], ROOT_L[1] * mul + off[1])))
        c.alpha_composite(scaled_about(L["right"], horn_scale, (ROOT_R[0] * mul + off[0], ROOT_R[1] * mul + off[1])))
    if halo_op > 0:
        c.alpha_composite(with_opacity(L["halo"], halo_op))
    c.alpha_composite(base)
    return c


# Review-preview canvas only. It adds room around the existing 240x336 layers so the
# faint ends of the dark glow mockup are not cut off. Existing layer files are unchanged.
PV_X, PV_Y = 24, 52
PV_SIZE = (240, 360)  # 52 px above and 52 px below the 192x256 frame


def compose_preview(L, horn_scale=0.0, halo_op=0.0, glow=None, glow_strength=0.0):
    c = Image.new("RGBA", PV_SIZE, (0, 0, 0, 0))
    if glow and glow_strength > 0:
        c.alpha_composite(glow_mock(PV_SIZE, PV_X + CENTRE_X, PV_Y + 130, glow, glow_strength))
    c.alpha_composite(compose_overlay(L, horn_scale=horn_scale, halo_op=halo_op), (PV_X - OFF_X, PV_Y - OFF_Y))
    return c


def on_bg(im, col):
    bg = Image.new("RGBA", im.size, col + (255,))
    bg.alpha_composite(im)
    return bg.convert("RGB")


def load_existing():
    """Load the committed v3 layers without rebuilding or writing any of them."""
    d = os.path.join(ROOT, "design", "roster-juno")

    def get(name):
        return Image.open(os.path.join(d, name)).convert("RGBA")

    p = f"juno_ai_v3_layers_canvas_{CAN_W}x{CAN_H}_1x_"
    L = {key: get(p + name + ".png") for key, name in
         (("base", "base"), ("left", "horn_left"), ("right", "horn_right"), ("horns", "horns"), ("halo", "halo"))}
    por = get("juno_ai_v3_portrait_768w.png")
    psize = (PORT_W, por.size[1] + PORT_PAD_TOP)
    pp = f"juno_ai_v3_portrait_canvas_{psize[0]}x{psize[1]}_"
    stand = get("juno_ai_v3_stand_192x256.png")
    fa = np.asarray(stand)[..., 3]
    hair = 0
    for y in range(80):
        xs = np.where(fa[y] > 20)[0]
        if len(xs):
            hair = max(hair, int(xs.max() - xs.min()))
    pa = np.asarray(por)[..., 3]
    ptop = alpha_bbox(por)[1]
    pbest, pcx = 0, PORT_W / 2
    for y in range(ptop, min(por.size[1], ptop + 450)):
        xs = np.where(pa[y] > 20)[0]
        if len(xs) and int(xs.max() - xs.min()) > pbest:
            pbest = int(xs.max() - xs.min())
            pcx = (int(xs.min()) + int(xs.max())) / 2
    k = pbest / hair

    def pmap(pt):
        return (pcx + (pt[0] - CENTRE_X) * k, PORT_PAD_TOP + ptop + (pt[1] - HEAD_TOP_Y) * k)

    PL, PR = get(pp + "horn_left.png"), get(pp + "horn_right.png")
    return {"stand": stand, "layers": {"1x": L}, "portrait": por, "pbase": get(pp + "base.png"),
            "phorns": (PL, PR, get(pp + "horns.png")), "phalo": get(pp + "halo.png"),
            "info": {"portrait_roots": (pmap(ROOT_L), pmap(ROOT_R))}}


def preview(assets, path):
    """One tall review sheet, laid out in a few wide columns so it reads on a phone."""
    L = assets["layers"]["1x"]
    BG = (250, 247, 242)
    PANEL = (39, 37, 47)
    LIGHT = (232, 230, 224)
    ink = (34, 30, 40)
    sub = (79, 73, 87)
    W, M, GAP = 1200, 28, 16
    sheet = Image.new("RGB", (W, 10000), BG)
    dr = ImageDraw.Draw(sheet)
    inner = W - 2 * M
    names = {"neutral": "Neutral", "dark": "Dark", "good": "Good"}

    def text(x, y, t, size=28, bold=False, fill=ink, center=False):
        f = font(size, bold)
        if center:
            x = x - dr.textlength(t, font=f) / 2
        dr.text((x, y), t, font=f, fill=fill)

    def cue(target, cx, y, kind, icon=48, size=28):
        td = ImageDraw.Draw(target)
        f = font(size, True)
        label = names[kind]
        tw = td.textlength(label, font=f)
        w = round(8 + icon + 10 + tw + 16)
        h = icon + 12
        x = round(cx - w / 2)
        td.rounded_rectangle([x, y, x + w, y + h], radius=14, fill=(255, 255, 255), outline=(32, 29, 38), width=2)
        b = badge(kind, icon, border=False)
        target.paste(b, (x + 8, y + 6), b)
        td.text((x + 8 + icon + 10, y + h / 2), label, font=f, fill=ink, anchor="lm")
        return w

    states = [
        ("Plain base", "Default: both options off", dict()),
        ("Neutral + cue", "Proposed cue; no glow", dict(badge="neutral")),
        ("Dark start", "Horn scale 0.28", dict(horn_scale=HORN_SCALE_START, glow="dark", glow_strength=.35, badge="dark")),
        ("Dark halfway", "Horn scale 0.64", dict(horn_scale=HORN_SCALE_HALF, glow="dark", glow_strength=.65, badge="dark")),
        ("Dark full", "Horn scale 1.00", dict(horn_scale=HORN_SCALE_FULL, glow="dark", glow_strength=1, badge="dark")),
        ("Good start", "Halo opacity 0.30", dict(halo_op=HALO_OPACITY_START, glow="good", glow_strength=.35, badge="good")),
        ("Good halfway", "Halo opacity 0.65", dict(halo_op=HALO_OPACITY_HALF, glow="good", glow_strength=.65, badge="good")),
        ("Good full", "Halo opacity 1.00", dict(halo_op=HALO_OPACITY_FULL, glow="good", glow_strength=1, badge="good")),
    ]
    cache = {}

    def state(i):
        if i not in cache:
            kw = dict(states[i][2])
            kw.pop("badge", None)
            cache[i] = compose_preview(L, **kw)
        return cache[i]

    text(M, 26, "Juno still preview v3", 54, True)
    text(M, 96, "AI-made art, staged for review. Not shipping.", 30)
    text(M, 138, "Horns and halo are separate options, both off by default.", 30)
    text(M, 180, "Glows and range badges are code-drawn mockups.", 30, fill=(128, 65, 38))

    def heading(y, title, subtitle=None):
        dr.line([M, y, W - M, y], fill=(207, 201, 193), width=2)
        text(M, y + 20, title, 38, True)
        if subtitle:
            text(M, y + 70, subtitle, 26, fill=sub)
            return y + 116
        return y + 76

    # Three wide columns, with the badge proposal beside the first two states.
    cols = 3
    cw = (inner - GAP * (cols - 1)) // cols
    ch = round(cw * PV_SIZE[1] / PV_SIZE[0])

    def card(x, y, i, width=cw, grey=False):
        title, subtitle, kw = states[i]
        height = round(width * PV_SIZE[1] / PV_SIZE[0])
        text(x + width / 2, y, title, 34, True, center=True)
        text(x + width / 2, y + 44, subtitle, 26, fill=sub, center=True)
        bg = PANEL
        img = on_bg(state(i), bg)
        img = img.resize((width, height), Image.LANCZOS)
        if grey:
            img = img.convert("L").convert("RGB")
        sheet.paste(img, (x, y + 84))
        foot = y + 84 + height
        bk = kw.get("badge")
        if bk:
            # Cue is a separate UI strip, clear of the character.
            cue(sheet, x + width / 2, foot + 10, bk)
        else:
            text(x + width / 2, foot + 24, "No horns / no halo", 26, fill=sub, center=True)
        if kw.get("glow"):
            text(x + width / 2, foot + 78, "Glow: mockup", 25, fill=sub, center=True)

    y = heading(236, "Default and neutral", "Neutral has no horns, no halo and no glow. Badges below are a proposal.")
    card(M, y, 0)
    card(M + cw + GAP, y, 1)
    lx = M + 2 * (cw + GAP)
    text(lx + cw / 2, y, "Range cues", 34, True, center=True)
    text(lx + cw / 2, y + 44, "Proposal, not decided", 26, fill=sub, center=True)
    dr.rectangle([lx, y + 84, lx + cw - 1, y + 84 + ch - 1], fill=LIGHT)
    for j, (kind, shape) in enumerate((("dark", "Crescent"), ("neutral", "Half-disc"), ("good", "Sun"))):
        yy = y + 112 + j * 172
        b = badge(kind, 88)
        sheet.paste(b, (lx + 24, yy), b)
        text(lx + 128, yy + 4, names[kind], 32, True)
        text(lx + 128, yy + 46, shape, 26, fill=sub)

    # The first row holds plain, neutral and the legend; then dark and good states.
    row_h = 84 + ch + 126
    y += row_h
    for row in ((2, 3, 4), (5, 6, 7)):
        for j, i in enumerate(row):
            card(M + j * (cw + GAP), y, i)
        y += row_h

    # Exact 192x256 frames and unscaled expanded overlay canvases.
    y = heading(y + 4, "Actual size (1x)", "Exact 192x256 frames. Green outline marks that frame on expanded canvases.")
    maya_strip = Image.open(os.path.join(ROOT, "avatar/src/main/assets/sprites/avatar_stand.png")).convert("RGBA")
    maya = maya_strip.crop((0, 0, F_W, F_H))
    exact = [
        ("Maya", maya, None, PANEL),
        ("Juno plain", assets["stand"], None, PANEL),
        ("Juno neutral", assets["stand"], "neutral", LIGHT),
        ("Juno dark", assets["stand"], "dark", LIGHT),
        ("Juno good", assets["stand"], "good", LIGHT),
    ]
    ew = inner // len(exact)
    for j, (title, im, bk, bg) in enumerate(exact):
        x = M + j * ew
        xx = x + (ew - F_W) // 2
        text(x + ew / 2, y, title, 28, True, center=True)
        img = on_bg(im, bg)
        sheet.paste(img, (xx, y + 44))
        if bk:
            cue(sheet, x + ew / 2, y + 44 + F_H + 12, bk, icon=34, size=22)
        else:
            text(x + ew / 2, y + 44 + F_H + 12, "192 x 256", 23, fill=sub, center=True)
    y += 44 + F_H + 80
    text(M, y, "Light panels: proposed cues with horns, halo and glow all off.", 26, fill=sub)
    y += 58

    expanded = [(2, "Dark start"), (4, "Dark full"), (5, "Good start"), (7, "Good full")]
    ew = inner // 4
    for j, (i, title) in enumerate(expanded):
        x = M + j * ew
        xx = x + (ew - PV_SIZE[0]) // 2
        text(x + ew / 2, y, title + ", 1x", 28, True, center=True)
        img = on_bg(state(i), PANEL)
        idr = ImageDraw.Draw(img)
        idr.rectangle([PV_X, PV_Y, PV_X + F_W - 1, PV_Y + F_H - 1], outline=(120, 200, 160), width=1)
        sheet.paste(img, (xx, y + 42))
        text(x + ew / 2, y + 42 + PV_SIZE[1] + 10, "Glow: mockup", 24, fill=sub, center=True)
    y += 42 + PV_SIZE[1] + 70

    # Portraits, cropped identically at the top to remove unused padding.
    y = heading(y, "Portrait", "Same framing for all portraits. Portrait assets are 768 px wide.")
    (pl, pr) = assets["info"]["portrait_roots"]
    PL, PR, _ = assets["phorns"]

    def portrait_state(horns=0.0, halo=0.0):
        c = Image.new("RGBA", assets["pbase"].size, (0, 0, 0, 0))
        if horns:
            c.alpha_composite(scaled_about(PL, horns, pl))
            c.alpha_composite(scaled_about(PR, horns, pr))
        if halo:
            c.alpha_composite(with_opacity(assets["phalo"], halo))
        c.alpha_composite(assets["pbase"])
        return c.crop((0, 100, PORT_W, c.size[1]))

    ports = [
        ("Plain portrait", portrait_state(), None),
        ("Small horns", portrait_state(horns=HORN_SCALE_START), "dark"),
        ("Full horns", portrait_state(horns=1), "dark"),
        ("Halo start", portrait_state(halo=HALO_OPACITY_START), "good"),
        ("Full halo", portrait_state(halo=1), "good"),
        ("Neutral portrait", portrait_state(), "neutral"),
    ]
    for j, (title, im, bk) in enumerate(ports):
        x = M + (j % 3) * (cw + GAP)
        yy = y + (j // 3) * (50 + round(cw * im.size[1] / im.size[0]) + 108)
        ph = round(cw * im.size[1] / im.size[0])
        text(x + cw / 2, yy, title, 32, True, center=True)
        sheet.paste(on_bg(im, PANEL).resize((cw, ph), Image.LANCZOS), (x, yy + 46))
        if bk:
            cue(sheet, x + cw / 2, yy + 56 + ph, bk)
        else:
            text(x + cw / 2, yy + 68 + ph, "Default: both options off", 25, fill=sub, center=True)
    portraits_h = round(cw * (assets["pbase"].size[1] - 100) / PORT_W)
    y += 2 * (50 + portraits_h + 108)

    # Comparison.
    y = heading(y, "Compare with earlier art")
    sheet_path = os.environ.get("JUNO_SHEET_V2", os.path.join(ROOT, "design", "previews", "roster-preview-v2.png"))
    ref = Image.open(sheet_path).convert("RGB")
    # Roster sheet v2: Juno is the middle column (portrait above, full body below).
    sx, sy = ref.size[0] / 2180, ref.size[1] / 2430
    ref = ref.crop((round(892 * sx), round(130 * sy), round(1318 * sx), round(1280 * sy)))
    comp_h = 760
    ref = ref.resize((round(ref.size[0] * comp_h / ref.size[1]), comp_h), Image.LANCZOS)
    x = M
    text(x + ref.size[0] / 2, y, "Sheet v2 Juno", 28, True, center=True)
    sheet.paste(ref, (x, y + 46))
    x += ref.size[0] + GAP
    rest = W - M - x
    cw2 = (rest - 2 * GAP) // 3
    # Trim only empty side space, using the same crop and scale for all three figures.
    crop = (PV_X + 30, PV_Y - 36, PV_X + 162, PV_Y + 256)
    f = min(cw2 / (crop[2] - crop[0]), comp_h / (crop[3] - crop[1]))
    for j, (title, mode) in enumerate((("Maya shipped", "maya"), ("Juno v3 plain", "plain"), ("Juno v3 dark", "dark"))):
        xx = x + j * (cw2 + GAP)
        text(xx + cw2 / 2, y, title, 28, True, center=True)
        if mode == "dark":
            fig = compose_preview(L, horn_scale=1)
        else:
            fig = Image.new("RGBA", PV_SIZE, (0, 0, 0, 0))
            fig.alpha_composite(maya if mode == "maya" else assets["stand"], (PV_X, PV_Y))
        im = on_bg(fig.crop(crop), PANEL)
        im = im.resize((round(im.width * f), round(im.height * f)), Image.LANCZOS)
        panel = Image.new("RGB", (cw2, comp_h), PANEL)
        panel.paste(im, ((cw2 - im.width) // 2, (comp_h - im.height) // 2))
        sheet.paste(panel, (xx, y + 46))
    y += 46 + comp_h + 50

    # Greyscale strip of every state.
    y = heading(y, "Greyscale", "All eight states without colour. Shapes and text still identify each range.")
    gw = (inner - 3 * GAP) // 4
    gh = round(gw * PV_SIZE[1] / PV_SIZE[0])
    for i, (title, _, kw) in enumerate(states):
        x = M + (i % 4) * (gw + GAP)
        yy = y + (i // 4) * (48 + gh + 78)
        text(x + gw / 2, yy, title, 27, True, center=True)
        img = on_bg(state(i), PANEL).convert("L").convert("RGB").resize((gw, gh), Image.LANCZOS)
        sheet.paste(img, (x, yy + 40))
        bk = kw.get("badge")
        if bk:
            cue(sheet, x + gw / 2, yy + 48 + gh, bk, icon=36, size=24)
        else:
            text(x + gw / 2, yy + 56 + gh, "Default", 24, fill=sub, center=True)
    y += 2 * (48 + gh + 78)

    y = heading(y + 8, "Greyscale cues with both options off", "Proposed steady badges; no horns, no halo and no glow in these three panels.")
    for j, kind in enumerate(("dark", "neutral", "good")):
        x = M + j * (cw + GAP)
        # Native sprite size, with the symbol inside the frame and a readable label below.
        img = on_bg(assets["stand"], LIGHT)
        b = badge(kind, 36)
        img.paste(b, (12, 110), b)
        img = img.convert("L").convert("RGB")
        sheet.paste(img, (x + (cw - F_W) // 2, y))
        cue(sheet, x + cw / 2, y + F_H + 12, kind)
        text(x + cw / 2, y + F_H + 80, "192 x 256", 23, fill=sub, center=True)
    y += F_H + 140

    notes = [
        "Stacking, back to front: glow mockup, horns, halo, then Juno.",
        "Juno's hair covers the horn roots.",
        "The neutral gift is undecided and is not shown here.",
        "All range badges are proposed, steady UI cues.",
    ]
    dr.line([M, y, W - M, y], fill=(207, 201, 193), width=2)
    y += 24
    for n in notes:
        text(M, y, n, 27, fill=sub)
        y += 40
    sheet = sheet.crop((0, 0, W, y + 24))
    sheet.save(path, optimize=True)
    return sheet.size


def main():
    if "--preview-only" in sys.argv:
        p = sys.argv[sys.argv.index("--preview-only") + 1]
        print("preview", preview(load_existing(), p))
        return
    out = ROOT
    if "--out" in sys.argv:
        out = sys.argv[sys.argv.index("--out") + 1]
    assets = build(out)
    if "--preview" in sys.argv:
        p = sys.argv[sys.argv.index("--preview") + 1]
        print("preview", preview(assets, p))
    info = assets["info"]
    for k, v in info.items():
        print(k, v)


if __name__ == "__main__":
    main()
