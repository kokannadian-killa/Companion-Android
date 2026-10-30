"""Companion roster design sheet (static; no animation yet).

Builds a 192x256 front full-body sprite for Maya v2, Juno, Kai and Rowan from design/roster/<id>/raw/
fullbody-front-raw.jpg in the overlay convention (feet on y=250, i.e. last opaque row 249; centred on x=96),
writes design/roster/<id>/<id>-front-192x256.png, and renders the review sheet: portrait, sprite at 2x and
1x, palette swatches with hex, horn style, head count and shape language, with shipped Maya alongside.
Shipped Maya sprites are only read, never written.
usage: python3 make_roster_sheet.py [repo_root] [sheet_out.png]
"""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
from scipy import ndimage

R = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '..', '..'))
SHEET = sys.argv[2] if len(sys.argv) > 2 else os.path.join(R, 'design/previews/roster-sheet.jpg')
FONT = '/usr/share/fonts/truetype/sand-box/google/Poppins/'
FW, FH, GROUND, CX = 192, 256, 250, 96

# Palettes: hex values sampled from the raw refs (dominant colour per region), names are the design intent.
CHARS = [
    dict(id='maya', name='Maya (shipped)', age='~21-24', heads='~6.8', shapes='Circles',
         horns='Small cute coral-pink horns, curved up', shipped=True,
         portrait='design/raw/base-open-raw.jpg',
         palette=[('Lavender hair', '#C29BE1'), ('Mint streak', '#B6E0D0'), ('Coral horns', '#F39E99'), ('Hoodie mint', '#BBE4D6'),
                  ('Cream front', '#FFF1E4'), ('Star gold', '#F7BD74'), ('Jeans', '#2C3B59'), ('Amber eyes', '#D99961')]),
    dict(id='maya-v2', name='Maya v2 (proposal)', age='~22-24', heads='~7.25', shapes='Circles',
         horns='Same coral-pink horns as shipped',
         palette=[('Lavender hair', '#BB95DF'), ('Mint streak', '#B9E4D9'), ('Coral horns', '#F79F98'), ('Jacket mint', '#C4E6DD'),
                  ('Tee cream', '#FEEDDE'), ('Coral accent', '#EB9B92'), ('Star gold', '#F8BD73'), ('Jeans', '#2A385A')]),
    dict(id='juno', name='Juno', age='~32-36', heads='~7.9', shapes='Circles + square shoulders',
         horns='Slender crescent horns curving back, glossy plum',
         palette=[('Chestnut hair', '#42281B'), ('Plum horns', '#7F4F6F'), ('Skin', '#F7B88C'), ('Oat cardigan', '#E8C29F'),
                  ('Sage tee', '#9A9D88'), ('Terracotta', '#BC674B'), ('Deep plum', '#5C343F')]),
    dict(id='kai', name='Kai', age='~22-25', heads='~7.1', shapes='Circles + triangles (spiky hair)',
         horns='Short chunky ivory horns, blunt tips, sporty',
         palette=[('Brown hair', '#A06237'), ('Ivory horns', '#FEDFB8'), ('Skin', '#FDC18F'), ('Amber jacket', '#E28734'),
                  ('White sleeve', '#FFEDD9'), ('White tee', '#FEF3EA'), ('Denim', '#516685')]),
    dict(id='rowan', name='Rowan', age='~32-38', heads='~7.3', shapes='Squares + rounded features',
         horns='Small matte charcoal horns, low and back-curved',
         palette=[('Black hair', '#26211F'), ('Charcoal horns', '#595758'), ('Skin', '#BC764B'), ('Navy sweater', '#252B3E'),
                  ('Charcoal trousers', '#3F3F41'), ('Camel boots', '#7D4B2A')]),
]
# sprite height in px incl. horns (shipped Maya stand = 240); men read taller
TARGET_H = {'maya-v2': 240, 'juno': 238, 'kai': 246, 'rowan': 249}


def matte(img, thr=238):
    a = np.asarray(img).astype(int)
    bg = a.min(axis=2) >= thr
    lab, _ = ndimage.label(bg)
    border = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    m = np.isin(lab, list(border))
    for i, sl in enumerate(ndimage.find_objects(lab), 1):           # enclosed background holes (between arm and body)
        if i in border or sl is None: continue
        comp = lab[sl] == i
        if comp.sum() > 300 and a[sl][comp].min() >= 246: m[sl] |= comp
    al = Image.fromarray(((~m) * 255).astype('uint8'))
    return al.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(0.8))


def sprite(cid):
    im = Image.open(os.path.join(R, f'design/roster/{cid}/raw/fullbody-front-raw.jpg')).convert('RGB')
    rgba = im.copy(); rgba.putalpha(matte(im))
    al = np.asarray(rgba)[..., 3]
    ys = np.where(al.max(1) > 128)[0]; xs = np.where(al.max(0) > 128)[0]
    fig = rgba.crop((xs.min() - 4, ys.min(), xs.max() + 5, ys.max() + 1))
    k = TARGET_H[cid] / fig.height
    fig = fig.convert('RGBa').resize((round(fig.width * k), TARGET_H[cid]), Image.LANCZOS).convert('RGBA')
    fa = np.asarray(fig)[..., 3]; fx = np.where(fa.max(0) > 128)[0]
    out = Image.new('RGBA', (FW, FH), (0, 0, 0, 0))
    out.alpha_composite(fig, (round(CX - (fx.min() + fx.max()) / 2), GROUND - fig.height))
    return out


def shipped_stand():
    return Image.open(os.path.join(R, 'avatar/src/main/assets/sprites/avatar_stand.png')).convert('RGBA').crop((0, 0, FW, FH))


def f(w, s): return ImageFont.truetype(FONT + f'Poppins-{w}.ttf', s)


def main():
    sprites = {}
    for c in CHARS:
        if c.get('shipped'):
            sprites[c['id']] = shipped_stand(); continue
        sp = sprite(c['id']); sprites[c['id']] = sp
        sp.save(os.path.join(R, f'design/roster/{c["id"]}/{c["id"]}-front-192x256.png'), optimize=True)
        a = np.asarray(sp)[..., 3]; ys = np.where(a.max(1) > 128)[0]; xs = np.where(a.max(0) > 128)[0]
        print(c['id'], 'bbox y', ys.min(), ys.max(), 'x', xs.min(), xs.max(), 'cx', (xs.min() + xs.max()) / 2)

    CW, M = 420, 40
    W = M * 2 + CW * len(CHARS); H = 2390; CARD_B = 1715
    sheet = Image.new('RGB', (W, H), (250, 248, 255)); d = ImageDraw.Draw(sheet)
    d.text((M, 30), 'Companion roster: design sheet (static, placeholder names)', font=f('Bold', 44), fill=(70, 50, 120))
    d.text((M, 88), 'All characters are adults. Portraits and 192x256 front sprites at the same scale (sprites 2x nearest, 1x lineup below). '
                    'Feet on y=250, centred on x=96. All AI art pending Ko\'s commercial-use decision.', font=f('Regular', 22), fill=(90, 80, 120))
    for i, c in enumerate(CHARS):
        x = M + i * CW; y = 150
        card = (230, 222, 250) if c.get('shipped') else (255, 255, 255)
        d.rounded_rectangle((x + 8, y, x + CW - 8, CARD_B), radius=28, fill=card, outline=(214, 204, 240), width=2)
        d.text((x + 28, y + 18), c['name'], font=f('Bold', 32), fill=(70, 50, 120))
        d.text((x + 28, y + 62), f'Age {c["age"]}  ·  {c["heads"]} heads', font=f('Medium', 20), fill=(110, 90, 150))
        por = Image.open(os.path.join(R, c.get('portrait') or f'design/roster/{c["id"]}/raw/portrait-raw.jpg')).convert('RGB')
        por = por.resize((372, 496), Image.LANCZOS)
        m = Image.new('L', por.size, 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, 371, 495), radius=22, fill=255)
        sheet.paste(por, (x + 24, y + 100), m)
        # sprite 2x with ground line and centre guide
        sy = y + 616
        box = Image.new('RGB', (384, 512), (244, 240, 252)); bd = ImageDraw.Draw(box)
        for gx in range(0, 384, 32): bd.line((gx, 0, gx, 511), fill=(236, 231, 248))
        bd.line((0, 500, 383, 500), fill=(200, 120, 160), width=2); bd.line((192, 0, 192, 511), fill=(214, 204, 240))
        sp = sprites[c['id']]
        box.paste(sp.resize((384, 512), Image.NEAREST), (0, 0), sp.resize((384, 512), Image.NEAREST))
        sheet.paste(box, (x + 18, sy))
        d.text((x + 28, sy + 518), 'y=250 ground · x=96 centre', font=f('Regular', 16), fill=(150, 120, 170))
        # palette
        py = sy + 548
        for j, (n, hx) in enumerate(c['palette']):
            cx_, cy_ = x + 28 + (j % 2) * 190, py + (j // 2) * 58
            d.rounded_rectangle((cx_, cy_, cx_ + 44, cy_ + 44), radius=10, fill=hx, outline=(200, 190, 220))
            d.text((cx_ + 52, cy_ + 2), n, font=f('Medium', 17), fill=(60, 50, 90))
            d.text((cx_ + 52, cy_ + 22), hx, font=f('Regular', 17), fill=(110, 100, 140))
        ty = py + 4 * 58 + 8
        for lbl, val in [('Horns', c['horns']), ('Shapes', c['shapes'])]:
            d.text((x + 28, ty), lbl, font=f('Bold', 18), fill=(70, 50, 120))
            words, line, yy = val.split(), '', ty + 24
            for w_ in words:
                t = (line + ' ' + w_).strip()
                if d.textlength(t, font=f('Regular', 18)) > CW - 60: d.text((x + 28, yy), line, font=f('Regular', 18), fill=(60, 50, 90)); yy += 24; line = w_
                else: line = t
            d.text((x + 28, yy), line, font=f('Regular', 18), fill=(60, 50, 90)); ty = yy + 34
    # 1x lineup on one ground line
    ly = CARD_B + 24
    d.rounded_rectangle((M + 8, ly, W - M - 8, ly + 330), radius=28, fill=(255, 255, 255), outline=(214, 204, 240), width=2)
    d.text((M + 28, ly + 14), 'Same-scale lineup, 1x (actual 192x256 frames)', font=f('Bold', 22), fill=(70, 50, 120))
    step = (W - 2 * M - 80) / len(CHARS)
    for i, c in enumerate(CHARS):
        fx0 = round(M + 40 + i * step + (step - FW) / 2)
        fr = Image.new('RGB', (FW, FH), (244, 240, 252)); fr.paste(sprites[c['id']], (0, 0), sprites[c['id']])
        sheet.paste(fr, (fx0, ly + 50))
        d.text((fx0 + FW / 2, ly + 50 + FH + 14), c['name'], font=f('Medium', 18), fill=(60, 50, 90), anchor='mm')
    d.line((M + 40, ly + 50 + GROUND, W - M - 40, ly + 50 + GROUND), fill=(200, 120, 160), width=1)
    # notes
    ny = ly + 360
    notes = [
        ('Maya 6.1 check (shipped):', 'proportions are already adult (~6.8 heads), but the face reads young: large round eyes, soft round jaw, '
         'oversized hoodie hiding shoulders, no adult accessories (research asks for small earrings + smartwatch), coral accent only in the horns.'),
        ('Maya v2 changes:', 'smaller eyes relative to the face, longer oval face with defined jaw and cheekbones, slimmer neck, fitted half-zip '
         'mint track jacket over a cream tee (shoulder/waist read), stud earrings, smartwatch, coral cuff stripes. Same hair, streak, horns, star, jeans, sneakers.'),
        ('Not yet:', 'no animation; v2 does not replace shipped sprites (needs Ko). Juno/Rowan render a little more semi-real than Maya; '
         'Kai\'s horn nick did not render; Rowan\'s horns curve up more than "swept back".'),
    ]
    for lbl, txt in notes:
        d.text((M, ny), lbl, font=f('Bold', 22), fill=(70, 50, 120))
        x0 = M + d.textlength(lbl, font=f('Bold', 22)) + 12; line, yy, xx = '', ny, x0
        for w_ in txt.split():
            t = (line + ' ' + w_).strip()
            if xx + d.textlength(t, font=f('Regular', 21)) > W - M: d.text((xx, yy), line, font=f('Regular', 21), fill=(60, 50, 90)); yy += 30; line, xx = w_, M
            else: line = t
        d.text((xx, yy), line, font=f('Regular', 21), fill=(60, 50, 90)); ny = yy + 44
    sheet.save(SHEET, quality=88, optimize=True) if SHEET.lower().endswith('.jpg') else sheet.save(SHEET, optimize=True); print('sheet', SHEET, sheet.size, os.path.getsize(SHEET))


if __name__ == '__main__':
    main()
