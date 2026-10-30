#!/usr/bin/env python3
"""Composite a real device screenshot into a Play screenshot frame template (Pillow only).

  python3 compose.py 01 capture.png -o out.png [--caption | --caption-text "..."] [--fit cover|contain]
                     [--align top|center] [--no-camera]
  python3 compose.py 06 -o roster.png --slot 2=portrait.png --slot-name 2="Name" --caption

Template geometry comes from templates.json (same folder); caption copy from CAPTIONS.md (by frame id).
The capture is scaled into the phone screen rect (cover = fill and crop, default; contain = fit and pad
with the capture's edge colour) and its corners are rounded to the template's screen radius.
"""
import argparse, json, os, re, sys
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
FONT_DIRS = [os.environ.get('POPPINS_DIR', ''), '/usr/share/fonts/truetype/sand-box/google/Poppins',
             '/usr/share/fonts/truetype/poppins', os.path.expanduser('~/.fonts'), os.path.expanduser('~/Library/Fonts'),
             'C:/Windows/Fonts']


def font(name, size, override=None):
    for p in ([override] if override else []) + [os.path.join(d, name + '.ttf') for d in FONT_DIRS if d]:
        if p and os.path.exists(p):
            return ImageFont.truetype(p, size)
    sys.exit(f'font {name}.ttf not found: install Poppins, set POPPINS_DIR, or pass --font')


def load_templates():
    with open(os.path.join(HERE, 'templates.json')) as fh:
        return json.load(fh)


def resolve(doc, tid):
    t = doc['templates']
    if tid in t: return tid
    hits = [k for k in t if k.split('-')[0] == tid.zfill(2) or k.split('-', 1)[-1] == tid]
    if len(hits) != 1: sys.exit(f'unknown template {tid!r}; choose from {", ".join(t)}')
    return hits[0]


def caption_for(tid):
    num = tid.split('-')[0]
    with open(os.path.join(HERE, 'CAPTIONS.md'), encoding='utf-8') as fh:
        for line in fh:
            cells = [c.strip() for c in line.strip().strip('|').split('|')]
            if len(cells) >= 4 and cells[0] == num:
                return cells[-1]
    sys.exit(f'no caption row for {num} in CAPTIONS.md')


def rounded_mask(w, h, r, circle=False):
    s = 4                                        # supersample for smooth edges
    m = Image.new('L', (w * s, h * s), 0); d = ImageDraw.Draw(m)
    if circle: d.ellipse((0, 0, w * s - 1, h * s - 1), fill=255)
    else: d.rounded_rectangle((0, 0, w * s - 1, h * s - 1), radius=r * s, fill=255)
    return m.resize((w, h), Image.LANCZOS)


def fit(img, w, h, mode, align):
    img = img.convert('RGBA')
    if mode == 'cover':
        k = max(w / img.width, h / img.height)
        img = img.resize((max(w, round(img.width * k)), max(h, round(img.height * k))), Image.LANCZOS)
        left = (img.width - w) // 2
        top = 0 if align == 'top' else (img.height - h) // 2
        return img.crop((left, top, left + w, top + h))
    k = min(w / img.width, h / img.height)
    img = img.resize((round(img.width * k), round(img.height * k)), Image.LANCZOS)
    out = Image.new('RGBA', (w, h), img.getpixel((img.width // 2, img.height - 1 if align == 'top' else 0)))
    out.alpha_composite(img, ((w - img.width) // 2, 0 if align == 'top' else (h - img.height) // 2))
    return out


def wrap(d, text, f, width):
    lines, cur = [], ''
    for word in text.split():
        trial = (cur + ' ' + word).strip()
        if d.textlength(trial, font=f) <= width or not cur: cur = trial
        else: lines.append(cur); cur = word
    return lines + ([cur] if cur else [])


def draw_caption(img, box, text, style, font_path=None):
    x, y, w, h = box; d = ImageDraw.Draw(img); sw = style['stroke_width']
    for size in range(style['max_size'], style['min_size'] - 1, -2):
        f = font('Poppins-Bold', size, font_path); lines = wrap(d, text, f, w - 2 * sw)
        lh = round(size * style['line_gap'])
        if len(lines) <= style['max_lines'] and lh * len(lines) <= h and all(d.textlength(l, font=f) <= w for l in lines): break
    else:
        print(f'warning: caption does not fit {w}x{h} at {style["min_size"]}px: {text!r}', file=sys.stderr)
    top = y + (h - lh * len(lines)) / 2
    for i, line in enumerate(lines):
        d.text((x + w / 2, top + lh * i + lh / 2), line, font=f, anchor='mm', fill=tuple(style['fill']),
               stroke_width=sw, stroke_fill=tuple(style['stroke']))


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('template', help='template id: 01, 01-chat or chat')
    ap.add_argument('screenshot', nargs='?', help='device capture (PNG/JPG); required for phone templates')
    ap.add_argument('-o', '--out', required=True)
    ap.add_argument('--fit', choices=['cover', 'contain'], default='cover')
    ap.add_argument('--align', choices=['top', 'center'], default='top', help='which part of the capture to keep when cropping')
    ap.add_argument('--caption', action='store_true', help='render this frame\'s caption from CAPTIONS.md')
    ap.add_argument('--caption-text', help='render this caption text instead')
    ap.add_argument('--font', help='path to a Poppins-Bold.ttf (or substitute)')
    ap.add_argument('--no-camera', action='store_true', help='do not redraw the camera pill over the capture')
    ap.add_argument('--slot', action='append', default=[], metavar='N=IMG', help='roster: portrait for slot N (transparent PNG best)')
    ap.add_argument('--slot-name', action='append', default=[], metavar='N=TEXT', help='roster: name text for slot N')
    a = ap.parse_args()

    doc = load_templates(); tid = resolve(doc, a.template); t = doc['templates'][tid]
    img = Image.open(os.path.join(HERE, t['file'])).convert('RGBA')
    if t['kind'] == 'phone':
        if not a.screenshot: ap.error(f'{tid} needs a screenshot')
        x, y, w, h = t['screen']; r = t['screen_radius']
        if not os.path.exists(a.screenshot): sys.exit(f'screenshot not found: {a.screenshot}')
        cap = Image.open(a.screenshot)
        ratio = (cap.height / cap.width) / (h / w)
        if a.fit == 'cover' and not 0.9 <= ratio <= 1.12:
            print(f'note: capture aspect {cap.width}x{cap.height} differs from screen rect {w}x{h}; cover will crop '
                  f'{"top/bottom" if ratio > 1 else "the sides"} (try --fit contain)', file=sys.stderr)
        img.paste(fit(cap, w, h, a.fit, a.align), (x, y), rounded_mask(w, h, r))
        if not a.no_camera and t.get('camera_pill'):
            cx, cy, cw, ch = t['camera_pill']
            ImageDraw.Draw(img).rounded_rectangle((cx, cy, cx + cw, cy + ch), radius=ch // 2, fill=(30, 26, 40))
    elif a.screenshot:
        print('note: roster template ignores the screenshot argument; use --slot', file=sys.stderr)
    if t['kind'] == 'roster':
        slots = {s['id']: s for s in t['slots']}
        for spec in a.slot:
            n, path = spec.split('=', 1); s = slots[int(n)]
            px, py, pw, ph = s['portrait']
            por = fit(Image.open(path), pw, ph, 'cover', 'top')
            bg = Image.new('RGBA', (pw, ph), (233, 221, 255, 255)); bg.alpha_composite(por)
            img.paste(bg, (px, py), rounded_mask(pw, ph, 0, circle=s.get('portrait_shape') == 'circle'))
        for spec in a.slot_name:
            n, text = spec.split('=', 1); bx, by, bw, bh = slots[int(n)]['name']
            d = ImageDraw.Draw(img); f = font('Poppins-Bold', 40, None)
            d.text((bx + bw / 2, by + bh / 2), text, font=f, anchor='mm', fill=(107, 79, 168))
    if a.caption or a.caption_text:
        draw_caption(img, t['caption'], a.caption_text or caption_for(tid), doc['caption_style'], a.font)
    img.convert('RGB').save(a.out, optimize=True)
    print(f'{tid} -> {a.out} ({os.path.getsize(a.out)} B)')


if __name__ == '__main__':
    main()
