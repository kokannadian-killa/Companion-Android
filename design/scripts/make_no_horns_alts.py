"""Horn-free ALTERNATES of Maya's shipped listing/launcher art, for Ko to compare. Not shipping.

Deterministic: Pillow + numpy/scipy (cairosvg for the vector renders), no AI generation. Inputs are the shipped files on main; nothing
shipped is modified. Outputs go to design/alt-no-horns/.

  raster (hi-res icon, feature graphic):
    1. horn mask  = coral pixels (R well above G and B) in a box above the face, grown a few px to
                    take the horn's dark outline and anti-aliasing.
    2. hair edge  = in polar coordinates around the head centre, the outer edge of the hair (purple or
                    line-art pixels) per angle. Angles whose ray crosses a horn get an edge radius
                    interpolated (cubic Hermite) from the clean angles either side, so the bob's
                    outline closes as one smooth curve.
    3. fill       = each masked pixel is cloned from the clean angles either side at the SAME
                    distance from the hair edge (so hair texture, the hair outline and its
                    anti-aliasing continue across the gap), blended by angle. Pixels more than a few px
                    outside the edge get the background gradient (smoothly interpolated from the nearby clean
                    background, normalised Gaussian interpolation), so sparkles never get copied in.
  vectors (monochrome launcher layer, notification icon): the two horn <path>s are dropped; the
    head-and-bob path is kept as is (its top was already a closed smooth dome under the horns).
    A second '-notch' variant also cuts a small hair parting into the top of the dome (see notch_path).

usage: python3 design/scripts/make_no_horns_alts.py [repo_root]
"""
import os, re, sys
import numpy as np
from scipy import ndimage as ndi
from PIL import Image

R = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(R, 'design', 'alt-no-horns')

RASTERS = [
    # src, out, horn search box (x0,y0,x1,y1), head centre (x,y), max ray radius
    ('docs/store-assets/hi-res-icon-512x512.png', 'hi-res-icon-512x512-no-horns.png', (60, 30, 460, 260), (256, 300), 250),
    ('docs/store-assets/feature-graphic-1024x500.png', 'feature-graphic-1024x500-no-horns.png', (620, 0, 930, 170), (780, 235), 200),
]
BAND = 7          # px either side of the hair edge rebuilt on horn angles
FEATHER_HAIR = 7  # px seam blend on the hair side
BG_SIGMA = 10     # px, background interpolation
GROW = 6          # px the coral horn mask is grown (outline + soft anti-aliased edge)

VECTORS = [
    ('app/src/main/res/drawable/ic_launcher_monochrome.xml', 'ic_launcher_monochrome-no-horns.xml'),
    ('actions/src/main/res/drawable/ic_stat_companion.xml', 'ic_stat_companion-no-horns.xml'),
]


def dilate(m, n):
    m = m.copy()
    for _ in range(n):
        p = np.pad(m, 1)
        m = p[1:-1, 1:-1] | p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:] \
            | p[:-2, :-2] | p[:-2, 2:] | p[2:, :-2] | p[2:, 2:]
    return m


def bilinear(img, x, y):
    h, w = img.shape[:2]
    x = np.clip(x, 0, w - 1.001); y = np.clip(y, 0, h - 1.001)
    x0 = np.floor(x).astype(int); y0 = np.floor(y).astype(int)
    fx = (x - x0)[..., None]; fy = (y - y0)[..., None]
    a = img[y0, x0]; b = img[y0, x0 + 1]; c = img[y0 + 1, x0]; d = img[y0 + 1, x0 + 1]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def hermite(t, p0, p1, m0, m1):
    t2, t3 = t * t, t * t * t
    return (2 * t3 - 3 * t2 + 1) * p0 + (t3 - 2 * t2 + t) * m0 + (-2 * t3 + 3 * t2) * p1 + (t3 - t2) * m1


def remove_horns(src, box, centre, rmax):
    im = Image.open(src)
    mode = im.mode
    rgba = np.array(im.convert('RGBA')).astype(np.float64)
    a = rgba[..., :3]
    h, w = a.shape[:2]
    r_, g_, b_ = a[..., 0], a[..., 1], a[..., 2]
    yy, xx = np.mgrid[0:h, 0:w]
    x0, y0, x1, y1 = box
    inbox = (xx >= x0) & (xx < x1) & (yy >= y0) & (yy < y1)

    # 1. horn mask (coral core, then grown over its outline / anti-aliasing)
    core = inbox & (r_ - np.maximum(g_, b_) > 28)
    # keep only the two biggest coral blobs (the horns); skin/blush specks in the box are dropped
    lab, n = ndi.label(core)
    sizes = ndi.sum(core, lab, range(1, n + 1))
    keep = 1 + np.argsort(sizes)[::-1][:2]
    core = np.isin(lab, keep)
    mask = dilate(core, GROW) & inbox

    # 2. hair edge per angle
    hair = ((np.minimum(r_, b_) - g_ > 22) | (a.mean(axis=2) < 125)) & ~mask
    cx, cy = centre
    nth = 2880
    th = np.linspace(-np.pi, np.pi, nth, endpoint=False)
    rs = np.arange(0, rmax, 0.5)
    X = cx + np.cos(th)[:, None] * rs[None, :]
    Y = cy + np.sin(th)[:, None] * rs[None, :]
    valid = (X >= 0) & (X < w - 1) & (Y >= 0) & (Y < h - 1)
    Xi = np.clip(np.round(X).astype(int), 0, w - 1); Yi = np.clip(np.round(Y).astype(int), 0, h - 1)
    hit_hair = hair[Yi, Xi] & valid
    hit_mask = mask[Yi, Xi] & valid
    up = np.sin(th) < 0.35            # only the upper part of the head matters
    edge = np.full(nth, np.nan)
    for i in range(nth):
        if not up[i]:
            continue
        idx = np.nonzero(hit_hair[i])[0]
        if len(idx):
            edge[i] = rs[idx[-1]]
    bad = hit_mask.any(axis=1)
    bad = np.convolve(bad.astype(float), np.ones(9), 'same') > 0   # small angular margin
    # interpolate edge over each run of bad angles
    fixed = edge.copy()
    runs = []
    i = 0
    while i < nth:
        if bad[i]:
            j = i
            while j < nth and bad[j]:
                j += 1
            runs.append((i, j)); i = j
        else:
            i += 1
    span = 12
    for i, j in runs:
        ia, ib = i - 1, j
        pa, pb = edge[ia], edge[ib]
        ma = np.nanmedian(np.diff(edge[ia - span:ia + 1]))
        mb = np.nanmedian(np.diff(edge[ib:ib + span + 1]))
        n = ib - ia
        t = np.arange(1, n) / n
        fixed[i:j] = hermite(t, pa, pb, ma * n, mb * n)
    # 3. region to rebuild: the grown horn mask, plus (on the horn angles) a band straddling the hair
    #    edge, so the whole outline across the gap is regenerated as one curve.
    dxa, dya = xx - cx, yy - cy
    rra = np.hypot(dxa, dya)
    tia = ((np.arctan2(dya, dxa) + np.pi) / (2 * np.pi) * nth).astype(int) % nth
    inrun = np.zeros((h, w), bool)
    for i, j in runs:
        inrun |= (tia >= i) & (tia < j)
    fe = np.where(np.isnan(fixed), 0, fixed)
    deptha = rra - fe[tia]
    region = (mask | (inrun & (deptha > -BAND) & (deptha < BAND))) & inbox
    # fully rebuilt inside `region`; blended with the original over an outer zone (on the horn angles)
    dout = ndi.distance_transform_edt(~region)
    hairish = dilate(hair, 2)
    fw = np.where(hairish, FEATHER_HAIR, 3.0)
    alpha = np.where(region, 1.0, np.clip(1 - dout / fw, 0, 1)) * (region | inrun)
    alpha *= inbox
    fill = alpha > 0
    my, mx = np.nonzero(fill)

    # background model: normalised Gaussian interpolation of the clean background around the horns
    # (follows the local gradient / glow; hair, sparkles and the rebuilt region are excluded)
    bright = a.max(axis=2) > 248     # sparkles
    known = (~dilate(fill, 1) & ~dilate(hair, 3) & ~dilate(bright, 6)).astype(float)
    bg = np.zeros((h, w, 3))
    for sig in (BG_SIGMA,):
        den = ndi.gaussian_filter(known, sig)
        for ch in range(3):
            bg[..., ch] = ndi.gaussian_filter(a[..., ch] * known, sig) / np.maximum(den, 1e-6)
    bgfill = bg[my, mx]

    rr = rra[my, mx]
    ti = tia[my, mx]
    out_px = bgfill.copy()
    for i, j in runs:
        sel = (ti >= i) & (ti < j)
        if not sel.any():
            continue
        ia, ib = i - 1, j
        depth = rr[sel] - fixed[ti[sel]]            # >0 outside the hair edge
        wgt = ((ti[sel] - ia) / (ib - ia))[:, None]
        wgt = wgt * wgt * (3 - 2 * wgt)
        samp = []
        for ref in (ia, ib):
            rref = edge[ref] + depth
            sx = cx + np.cos(th[ref]) * rref
            sy = cy + np.sin(th[ref]) * rref
            samp.append(bilinear(a, sx, sy))
        cl = samp[0] * (1 - wgt) + samp[1] * wgt
        # outside the edge, hand over from the cloned pixels to the smooth background
        tb = np.clip((depth - 2.5) / 3.0, 0, 1)[:, None]
        out_px[sel] = cl * (1 - tb) + bgfill[sel] * tb

    res = a.copy()
    res[my, mx] = out_px
    al = alpha[..., None]
    res = a * (1 - al) + res * al
    res = np.clip(np.round(res), 0, 255).astype(np.uint8)
    if mode == 'RGBA':
        out = np.dstack([res, rgba[..., 3].astype(np.uint8)])
        return Image.fromarray(out, 'RGBA'), region, fixed
    return Image.fromarray(res, 'RGB'), region, fixed


def strip_horn_paths(text):
    # every <path> after the first (head-and-bob) one is a horn
    paths = list(re.finditer(r'\s*<path\b.*?/>', text, re.S))
    assert len(paths) == 3, f'expected head + 2 horns, got {len(paths)} paths'
    for m in reversed(paths[1:]):
        text = text[:m.start()] + text[m.end():]
    text = text.replace('horns-and-bob silhouette', 'bob silhouette (no-horns alternate)')
    return text


# ---------- hair-part notch variant (vectors) ----------
# The head-and-bob sub-path of the shipped vectors starts and ends at the top of the dome:
#   M12,5.5 C16.4,5.5 19.5,8.7 19.5,13.2 ... C4.5,8.7 7.6,5.5 12,5.5 Z
# The notch variant splits those two cubic segments (de Casteljau, exact) at NOTCH_L / NOTCH_R and
# routes the outline down into a small parting that sweeps to Maya's left like her fringe, so the dome
# reads as a bob. Only alpha changes; the eyes and the rest of the outline are untouched.
HEAD_START = 'M12,5.5 C16.4,5.5 19.5,8.7 19.5,13.2 '
HEAD_END = ' C4.5,8.7 7.6,5.5 12,5.5 Z'
NOTCH_L, NOTCH_R = 10.7, 13.7        # x where the parting leaves the dome (24-unit viewport)
NOTCH_TIP = (11.8, 9.4)              # bottom of the parting
NOTCH_CTRL_L = (11.05, 7.1)          # quadratic controls: left side steep, right side a soft sweep
NOTCH_CTRL_R = (12.75, 7.0)


def _bez(p, t):
    """de Casteljau split of a cubic: returns (point, left half, right half)."""
    a = [p]
    while len(a[-1]) > 1:
        q = a[-1]
        a.append([(q[i][0] * (1 - t) + q[i + 1][0] * t, q[i][1] * (1 - t) + q[i + 1][1] * t) for i in range(len(q) - 1)])
    left = [a[k][0] for k in range(4)]
    right = [a[3 - k][k] for k in range(4)]
    return a[3][0], left, right


def _t_at_x(p, x, increasing):
    lo, hi = 0.0, 1.0
    for _ in range(60):
        mid = (lo + hi) / 2
        if (_bez(p, mid)[0][0] < x) == increasing:
            lo = mid
        else:
            hi = mid
    return (lo + hi) / 2


def notch_path(d):
    assert d.startswith(HEAD_START) and HEAD_END in d, 'shipped head path changed; re-check the notch'
    head_end = d.index(HEAD_END) + len(HEAD_END)
    middle = d[len(HEAD_START):d.index(HEAD_END)]
    rest = d[head_end:]
    first = [(12, 5.5), (16.4, 5.5), (19.5, 8.7), (19.5, 13.2)]
    last = [(4.5, 13.2), (4.5, 8.7), (7.6, 5.5), (12, 5.5)]
    tr = _t_at_x(first, NOTCH_R, True)
    _, _, first_r = _bez(first, tr)            # NOTCH_R -> (19.5,13.2)
    tl = _t_at_x(last, NOTCH_L, True)
    _, last_l, _ = _bez(last, tl)              # (4.5,13.2) -> NOTCH_L
    f = lambda pt: f'{pt[0]:.3f},{pt[1]:.3f}'
    out = (f'M{f(first_r[0])} C{f(first_r[1])} {f(first_r[2])} {f(first_r[3])} ' + middle
           + f' C{f(last_l[1])} {f(last_l[2])} {f(last_l[3])}'
           + f' Q{f(NOTCH_CTRL_L)} {f(NOTCH_TIP)} Q{f(NOTCH_CTRL_R)} {f(first_r[0])} Z' + rest)
    return out


def notch_variant(no_horns_xml, src):
    m = re.search(r'android:pathData="([^"]+)"', no_horns_xml)
    t = no_horns_xml[:m.start(1)] + notch_path(m.group(1)) + no_horns_xml[m.end(1):]
    t = t.replace('horn-free copy of ' + src, 'horn-free copy of ' + src + ' with a hair-part notch', 1)
    t = t.replace('bob silhouette (no-horns alternate)', 'bob silhouette with a hair-part notch (no-horns + notch alternate)')
    return t


# ---------- vector renders + side-by-side preview ----------
A_NS = '{http://schemas.android.com/apk/res/android}'


def vector_to_svg(xml_text, colour):
    import xml.etree.ElementTree as ET
    root = ET.fromstring(xml_text)
    vw, vh = root.get(A_NS + 'viewportWidth'), root.get(A_NS + 'viewportHeight')

    def walk(el):
        out = []
        for c in el:
            if c.tag == 'group':
                tx, ty = c.get(A_NS + 'translateX', '0'), c.get(A_NS + 'translateY', '0')
                sx, sy = c.get(A_NS + 'scaleX', '1'), c.get(A_NS + 'scaleY', '1')
                out.append(f'<g transform="translate({tx} {ty}) scale({sx} {sy})">' + walk(c) + '</g>')
            elif c.tag == 'path':
                rule = 'evenodd' if c.get(A_NS + 'fillType') == 'evenOdd' else 'nonzero'
                out.append(f'<path d="{c.get(A_NS + "pathData")}" fill="{colour}" fill-rule="{rule}"/>')
        return ''.join(out)
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {vw} {vh}">' + walk(root) + '</svg>'


def render_vector(xml_text, size, kind):
    """Silhouette as the system shows it: themed launcher icon (dark tint on a pale circle) or a
    status-bar icon (white on a dark bar)."""
    import cairosvg, io
    fg = '#3B2A5C' if kind == 'mono' else '#FFFFFF'
    png = cairosvg.svg2png(bytestring=vector_to_svg(xml_text, fg).encode(), output_width=size, output_height=size)
    sil = Image.open(io.BytesIO(png)).convert('RGBA')
    if kind == 'mono':
        base = Image.new('RGBA', (size, size), (0, 0, 0, 0))
        from PIL import ImageDraw
        ImageDraw.Draw(base).ellipse((0, 0, size - 1, size - 1), fill=(232, 222, 248, 255))
    else:
        base = Image.new('RGBA', (size, size), (48, 48, 48, 255))
    base.alpha_composite(sil)
    return base


def size_strip(xml_text, kind):
    """192 px, 48 px and 24 px renders side by side (the small ones at true pixel size)."""
    tiles = [render_vector(xml_text, s, kind) for s in (192, 48, 24)]
    W = sum(t.width for t in tiles) + 24 * 2
    strip = Image.new('RGBA', (W, 192), (255, 255, 255, 0))
    x = 0
    for t in tiles:
        strip.alpha_composite(t, (x, (192 - t.height) // 2))
        x += t.width + 24
    return strip


def font(sz):
    from PIL import ImageFont
    for f in ('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'):
        if os.path.exists(f):
            return ImageFont.truetype(f, sz)
    return ImageFont.load_default()


def make_preview(rows, headers):
    """rows: [(row label, [RGBA or None per column])] -> labelled sheet; None cells read 'n/a'."""
    from PIL import ImageDraw
    colw, labw, pad, head = 540, 210, 20, 64
    n = len(headers)
    rows_h = [max(im.height for im in cells if im is not None) + 2 * pad for _, cells in rows]
    W = labw + n * colw
    H = head + sum(rows_h)
    sheet = Image.new('RGBA', (W, H), (250, 248, 253, 255))
    d = ImageDraw.Draw(sheet)
    fh, fr = font(24), font(18)
    for i, t in enumerate(headers):
        d.text((labw + i * colw + colw // 2, head // 2), t, fill=(40, 30, 60), font=fh, anchor='mm')
    y = head
    for (label, cells), rh in zip(rows, rows_h):
        d.line((0, y, W, y), fill=(220, 214, 232), width=2)
        d.multiline_text((pad, y + rh // 2), label, fill=(70, 60, 90), font=fr, anchor='lm', spacing=4)
        for i, im in enumerate(cells):
            if im is None:
                d.text((labw + i * colw + colw // 2, y + rh // 2), 'n/a', fill=(170, 160, 190), font=fr, anchor='mm')
                continue
            x = labw + i * colw + (colw - im.width) // 2
            sheet.alpha_composite(im, (x, y + (rh - im.height) // 2))
        y += rh
    for i in range(1, n):
        d.line((labw + i * colw, 0, labw + i * colw, H), fill=(220, 214, 232), width=2)
    return sheet.convert('RGB')


def main():
    os.makedirs(OUT, exist_ok=True)
    rows = []
    for (src, dst, box, centre, rmax), label, scale in zip(RASTERS, ('Play icon\n512 x 512', 'Feature graphic\n1024 x 500'), (0.7, 0.5)):
        cur = Image.open(os.path.join(R, src)).convert('RGBA')
        im, _, _ = remove_horns(os.path.join(R, src), box, centre, rmax)
        p = os.path.join(OUT, dst)
        im.save(p, 'PNG', optimize=True)
        print('wrote', os.path.relpath(p, R), im.mode, im.size)
        sz = (round(cur.width * scale), round(cur.height * scale))
        rows.append((label, [cur.resize(sz, Image.LANCZOS), im.convert('RGBA').resize(sz, Image.LANCZOS), None]))
    for (src, dst), label, kind in zip(VECTORS, ('Monochrome\nlauncher layer\n(192/48/24 px)', 'Notification\nicon\n(192/48/24 px)'), ('mono', 'stat')):
        with open(os.path.join(R, src)) as f:
            orig = f.read()
        t = strip_horn_paths(orig)
        t = t.replace('<?xml version="1.0" encoding="utf-8"?>\n',
                      '<?xml version="1.0" encoding="utf-8"?>\n<!-- ALTERNATE, not shipping: horn-free copy of ' + src
                      + ', made by design/scripts/make_no_horns_alts.py. Awaiting Ko\'s choice. -->\n', 1)
        p = os.path.join(OUT, dst)
        with open(p, 'w') as f:
            f.write(t)
        print('wrote', os.path.relpath(p, R))
        alt_strip = size_strip(t, kind)
        rp = p[:-4] + '-render.png'
        alt_strip.save(rp, 'PNG', optimize=True)
        print('wrote', os.path.relpath(rp, R))
        tn = notch_variant(t, src)
        pn = p[:-4] + '-notch.xml'
        with open(pn, 'w') as f:
            f.write(tn)
        print('wrote', os.path.relpath(pn, R))
        notch_strip = size_strip(tn, kind)
        rpn = pn[:-4] + '-render.png'
        notch_strip.save(rpn, 'PNG', optimize=True)
        print('wrote', os.path.relpath(rpn, R))
        rows.append((label, [size_strip(orig, kind), alt_strip, notch_strip]))
    sheet = make_preview(rows, ('Current (horns)', 'Alternate (no horns)', 'Alternate (no horns + notch)'))
    pp = os.path.join(OUT, 'preview-horns-vs-no-horns.png')
    sheet.save(pp, 'PNG', optimize=True)
    print('wrote', os.path.relpath(pp, R), sheet.size)


if __name__ == '__main__':
    main()
