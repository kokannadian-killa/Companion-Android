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

# Shared overlay layer canvas, 1x. Sized to hold the full-size horns, the halo and the
# glow mockups. The 192x256 frame sits at (OFF_X, OFF_Y).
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


def badge(kind, px=64):
    S = 4
    im = Image.new("RGBA", (px * S, px * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    m = 4 * S
    box = [m, m, px * S - m, px * S - m]
    ink = (40, 36, 48, 255)
    fill = (255, 255, 255, 255)
    d.ellipse(box, fill=fill, outline=ink, width=3 * S)
    cx = cy = px * S / 2
    r = (px * S - 2 * m) / 2 - 7 * S
    if kind == "neutral":
        d.pieslice([cx - r, cy - r, cx + r, cy + r], 90, 270, fill=ink)
        d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=ink, width=2 * S)
    elif kind == "dark":
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=ink)
        d.ellipse([cx - r + r * 0.55, cy - r - r * 0.15, cx + r + r * 0.55, cy + r - r * 0.15], fill=fill)
    else:
        rr = r * 0.55
        for i in range(8):
            a = math.radians(i * 45)
            d.line([cx + math.cos(a) * r * 0.72, cy + math.sin(a) * r * 0.72,
                    cx + math.cos(a) * r, cy + math.sin(a) * r], fill=ink, width=3 * S)
        d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], fill=ink)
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


def on_bg(im, col):
    bg = Image.new("RGBA", im.size, col + (255,))
    bg.alpha_composite(im)
    return bg.convert("RGB")


def wrap(dr, text, fnt, width):
    words = text.split()
    lines, cur = [], ""
    for w in words:
        t = (cur + " " + w).strip()
        if dr.textlength(t, font=fnt) <= width:
            cur = t
        else:
            if cur:
                lines.append(cur)
            cur = w
    if cur:
        lines.append(cur)
    return lines


def preview(assets, path):
    L = assets["layers"]["1x"]
    info = assets["info"]
    BG = (250, 247, 242)
    PANEL = (36, 34, 44)
    ink = (34, 30, 40)
    sub_ink = (80, 74, 88)
    W = 2200
    sheet = Image.new("RGB", (W, 5200), BG)
    dr = ImageDraw.Draw(sheet)
    dr.text((50, 36), "Juno still preview v3 (staged, not shipping)", fill=ink, font=font(60, True))
    dr.text((50, 116), "AI-made base and horn, matted and layered. Horns and halo are separate options, both off by default.",
            fill=ink, font=font(32))
    dr.text((50, 160), "Glows and badges are code-drawn mockups. Review stills only.", fill=(110, 60, 40), font=font(32))

    states = [
        ("Plain base", "default: horns off, halo off", dict()),
        ("Neutral + cue", "no horns, halo or glow", dict(badge="neutral")),
        ("Dark start", "horns option on, small step", dict(horn_scale=HORN_SCALE_START, glow="dark", glow_strength=0.35, badge="dark")),
        ("Dark halfway", "horns option on", dict(horn_scale=HORN_SCALE_HALF, glow="dark", glow_strength=0.65, badge="dark")),
        ("Full dark", "horns option on, full size", dict(horn_scale=HORN_SCALE_FULL, glow="dark", glow_strength=1.0, badge="dark")),
        ("Good start", "halo option on, barely visible", dict(halo_op=HALO_OPACITY_START, glow="good", glow_strength=0.35, badge="good")),
        ("Good halfway", "halo option on", dict(halo_op=HALO_OPACITY_HALF, glow="good", glow_strength=0.65, badge="good")),
        ("Full good", "halo option on, clearest", dict(halo_op=HALO_OPACITY_FULL, glow="good", glow_strength=1.0, badge="good")),
    ]
    labels = {"neutral": "Neutral", "dark": "Dark", "good": "Good"}

    def state_image(kw, grey=False):
        kw = dict(kw)
        bk = kw.pop("badge", None)
        comp = compose_overlay(L, **kw)
        img = on_bg(comp, PANEL)
        if grey:
            img = img.convert("L").convert("RGB")
        return img, bk, bool(kw.get("glow"))

    def draw_badge(img, bk, size, grey=False):
        if not bk:
            return
        b = badge(bk, size)
        if grey:
            b = b.convert("LA").convert("RGBA")
        x = img.size[0] - size - 10
        img.paste(b, (x, 10), b)
        f = font(max(16, size // 3), True)
        t = labels[bk]
        tw = dr.textlength(t, font=f)
        img_dr = ImageDraw.Draw(img)
        img_dr.text((x + size / 2 - tw / 2, 12 + size), t, fill=(255, 255, 255), font=f)

    # Row 1: eight states
    y = 230
    cell = (W - 100) // 8
    show_h = 440
    for i, (title, sub, kw) in enumerate(states):
        x = 50 + i * cell
        img, bk, has_glow = state_image(kw)
        f = show_h / img.size[1]
        img = img.resize((round(img.size[0] * f), show_h), Image.LANCZOS)
        draw_badge(img, bk, 62)
        if has_glow:
            ImageDraw.Draw(img).text((12, show_h - 34), "glow: mockup", fill=(230, 220, 200), font=font(20))
        sheet.paste(img, (x + (cell - img.size[0]) // 2, y + 96))
        dr.text((x + 6, y), title, fill=ink, font=font(32, True))
        for j, line in enumerate(wrap(dr, sub, font(21), cell - 12)):
            dr.text((x + 6, y + 42 + j * 26), line, fill=sub_ink, font=font(21))
    y = y + 96 + show_h + 60

    # Row 2: actual-size sprites
    dr.text((50, y), "Actual size, 1x: 192x256 overlay frame (green outline) inside the 240x336 layer canvas", fill=ink, font=font(34, True))
    y += 54
    actual = [("Plain (default)", dict()), ("Neutral + cue", dict(badge="neutral")),
              ("Dark start", dict(horn_scale=HORN_SCALE_START, badge="dark")),
              ("Dark halfway", dict(horn_scale=HORN_SCALE_HALF, badge="dark")),
              ("Full dark", dict(horn_scale=1.0, badge="dark")),
              ("Good start", dict(halo_op=HALO_OPACITY_START, badge="good")),
              ("Full good", dict(halo_op=1.0, badge="good"))]
    x = 50
    for title, kw in actual:
        img, bk, _ = state_image(kw)
        draw_badge(img, bk, 40)
        sheet.paste(img, (x, y + 34))
        dr.rectangle([x + OFF_X, y + 34 + OFF_Y, x + OFF_X + F_W - 1, y + 34 + OFF_Y + F_H - 1], outline=(120, 200, 160), width=1)
        dr.text((x, y), title, fill=ink, font=font(24, True))
        x += CAN_W + 40
    y += 34 + CAN_H + 50

    dr.text((50, y), "Same sprites at 2x (nearest)", fill=ink, font=font(34, True))
    y += 54
    x = 50
    for title, kw in actual[:1] + actual[2:3] + actual[4:5] + actual[6:7]:
        img, bk, _ = state_image(kw)
        draw_badge(img, bk, 80)
        big = img.resize((img.size[0] * 2, img.size[1] * 2), Image.NEAREST)
        sheet.paste(big, (x, y + 36))
        dr.rectangle([x + OFF_X * 2, y + 36 + OFF_Y * 2, x + (OFF_X + F_W) * 2 - 1, y + 36 + (OFF_Y + F_H) * 2 - 1], outline=(120, 200, 160), width=2)
        dr.text((x, y), title + ", 2x", fill=ink, font=font(24, True))
        x += CAN_W * 2 + 50
    y += 36 + CAN_H * 2 + 60

    # Row 3: portraits
    dr.text((50, y), "Portrait, 768 wide, on its padded layer canvas (300 px top padding)", fill=ink, font=font(34, True))
    y += 54
    pbase = assets["pbase"]
    PL, PR, PB = assets["phorns"]
    PH = assets["phalo"]
    (plx, ply), (prx, pry) = info["portrait_roots"]

    def portrait_state(horns=0.0, halo=0.0):
        c = Image.new("RGBA", pbase.size, (0, 0, 0, 0))
        if horns > 0:
            c.alpha_composite(scaled_about(PL, horns, (plx, ply)))
            c.alpha_composite(scaled_about(PR, horns, (prx, pry)))
        if halo > 0:
            c.alpha_composite(with_opacity(PH, halo))
        c.alpha_composite(pbase)
        return c

    ports = [("Portrait plain (default)", portrait_state()),
             ("Portrait, small horns", portrait_state(horns=HORN_SCALE_START)),
             ("Portrait, full horns", portrait_state(horns=1.0)),
             ("Portrait, halo start", portrait_state(halo=HALO_OPACITY_START)),
             ("Portrait, full halo", portrait_state(halo=1.0))]
    ph_show = 700
    x = 50
    for title, im in ports:
        img = on_bg(im, PANEL)
        f = ph_show / img.size[1]
        img = img.resize((round(img.size[0] * f), ph_show), Image.LANCZOS)
        sheet.paste(img, (x, y + 40))
        dr.text((x, y), title, fill=ink, font=font(26, True))
        x += img.size[0] + 30
    y += 40 + ph_show + 60

    # Row 4: comparisons
    dr.text((50, y), "Comparison: roster sheet v2 Juno, shipped Maya stand, Juno v3", fill=ink, font=font(34, True))
    y += 54
    sheet_img = Image.open(os.environ.get("JUNO_SHEET_V2", os.path.join(ROOT, "design", "previews", "roster-preview-v2.png"))).convert("RGB")
    juno_sheet = sheet_img.crop((888, 128, 1322, 1286))
    f = 720 / juno_sheet.size[1]
    juno_sheet = juno_sheet.resize((round(juno_sheet.size[0] * f), 720), Image.LANCZOS)
    x = 50
    sheet.paste(juno_sheet, (x, y + 40))
    dr.text((x, y), "Sheet v2 Juno (reference)", fill=ink, font=font(26, True))
    x += juno_sheet.size[0] + 50

    maya = Image.open(os.path.join(ROOT, "avatar/src/main/assets/sprites/avatar_stand.png")).convert("RGBA")
    maya0 = maya.crop((0, 0, 192, 256))
    m2 = on_bg(maya0, PANEL).resize((384, 512), Image.NEAREST)
    sheet.paste(m2, (x, y + 40))
    dr.text((x, y), "Maya stand, 2x", fill=ink, font=font(26, True))
    sheet.paste(on_bg(maya0, PANEL), (x, y + 40 + 512 + 20))
    dr.text((x + 204, y + 40 + 512 + 20), "Maya stand,\nactual 192x256", fill=ink, font=font(22))
    x += 384 + 50

    plain = on_bg(assets["stand"], PANEL).resize((384, 512), Image.NEAREST)
    sheet.paste(plain, (x, y + 40))
    dr.text((x, y), "Juno v3 plain, 2x", fill=ink, font=font(26, True))
    sheet.paste(on_bg(assets["stand"], PANEL), (x, y + 40 + 512 + 20))
    dr.text((x + 204, y + 40 + 512 + 20), "Juno v3 plain,\nactual 192x256", fill=ink, font=font(22))
    x += 384 + 50

    for title, kw in [("Juno v3 full dark, 2x", dict(horn_scale=1.0)), ("Juno v3 full good, 2x", dict(halo_op=1.0))]:
        img, _, _ = state_image(kw)
        big = img.resize((img.size[0] * 2, img.size[1] * 2), Image.NEAREST)
        sheet.paste(big, (x, y + 40 - OFF_Y * 2))
        dr.text((x, y), title, fill=ink, font=font(26, True))
        x += big.size[0] + 40
    y += 40 + 720 + 60

    # Row 5: greyscale
    dr.text((50, y), "Greyscale strip: the range cues must read without colour", fill=ink, font=font(34, True))
    y += 54
    x = 50
    gh = 400
    for title, sub, kw in states:
        img, bk, _ = state_image(kw, grey=True)
        f = gh / img.size[1]
        img = img.resize((round(img.size[0] * f), gh), Image.LANCZOS)
        draw_badge(img, bk, 56, grey=True)
        sheet.paste(img, (x, y + 36))
        dr.text((x, y), title, fill=ink, font=font(24, True))
        x += img.size[0] + 16
    y += 36 + gh + 50

    notes = [
        "Stacking, back to front: glow mockup, horn layers (left, right), halo, then the base character. The base hair covers the horn roots.",
        "Horn scale about each horn's own root: 0.28 at the dark start, 0.64 halfway, 1.0 at full dark. Halo opacity: 0.30 at the good start, 0.65 halfway, 1.0 at full.",
        "Badges are a proposal, not decided: half-disc = Neutral, crescent = Dark, sun = Good, each with a text label. They work with horns and halo off.",
        "The neutral gift look is not decided. Neutral is shown here with no horns, halo or glow, plus the proposed badge.",
    ]
    for i, t in enumerate(notes):
        dr.text((50, y + i * 38), t, fill=ink, font=font(26))
    sheet = sheet.crop((0, 0, W, y + len(notes) * 38 + 40))
    sheet.save(path, optimize=True)
    return sheet.size


def main():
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
