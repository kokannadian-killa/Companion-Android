"""Check the Play listing graphics and the launcher/notification icons against Google Play's listing rules.

Read-only: opens files, writes nothing. Pillow only. Used to fill docs/store-assets/AUDIT.md.
usage: python3 design/scripts/check_store_assets.py [repo_root]
Exit 0 = every required check passes, 1 = at least one FAIL (WARN lines are recommendations, not failures).

Rules (checked 2026-11-15, sources in docs/store-assets/AUDIT.md):
  hi-res icon      32-bit PNG (with alpha), 512x512, <= 1024 KB; full square, no rounded corners (Play masks it)
  feature graphic  JPEG or 24-bit PNG (no alpha), 1024x500
  phone shots      2..8; JPEG or 24-bit PNG (no alpha); each side 320..3840 px; long side <= 2x short side;
                   for recommendation slots: >= 4 shots, 9:16 portrait, >= 1080x1920
  adaptive icon    mipmap-anydpi-v26 adaptive-icon with <background>, <foreground> and <monochrome> (themed icons, API 33+)
  notification     small icon is white/alpha-only, and setSmallIcon() references it
No app name is checked or drawn here: none of the listing graphics carry text (see AUDIT.md, "Swapping the name").
"""
import glob, os, re, sys
import xml.etree.ElementTree as ET
from PIL import Image

R = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '..', '..'))
A = '{http://schemas.android.com/apk/res/android}'
fails = 0


def out(ok, what, msg):
    global fails
    tag = 'OK' if ok is True else ('WARN' if ok is None else 'FAIL')
    fails += ok is False
    print(f'{tag:4}  {what}: {msg}')


def p(rel):
    return os.path.join(R, rel)


def uses_alpha(im):
    return im.mode in ('RGBA', 'LA', 'PA') and im.getchannel('A').getextrema()[0] < 255


def bit_depth(im):
    return {'RGBA': 32, 'RGB': 24, 'L': 8, 'P': 8, 'LA': 16}.get(im.mode, 0)


# 1. Play hi-res icon
f = 'docs/store-assets/hi-res-icon-512x512.png'
im = Image.open(p(f)); kb = os.path.getsize(p(f)) / 1024
out(im.format == 'PNG' and im.mode == 'RGBA' and im.size == (512, 512) and kb <= 1024, f,
    f'{im.format} {bit_depth(im)}-bit {im.size[0]}x{im.size[1]}, {kb:.0f} KB')
corners = [im.getpixel(c)[3] for c in ((0, 0), (511, 0), (0, 511), (511, 511))]
out(None if min(corners) < 255 else True, f, 'full square, opaque corners' if min(corners) == 255
    else 'transparent corners: Play masks the icon itself, fill the square')
d = 'design/ic_launcher_play_512.png'
if os.path.exists(p(d)):
    dm = Image.open(p(d))
    out(None if dm.mode != 'RGBA' else True, d, f'design copy is {bit_depth(dm)}-bit {dm.mode}; upload the docs/store-assets copy')

# 2. Feature graphic
f = 'docs/store-assets/feature-graphic-1024x500.png'
im = Image.open(p(f))
out(im.format in ('PNG', 'JPEG') and im.mode == 'RGB' and im.size == (1024, 500), f,
    f'{im.format} {bit_depth(im)}-bit {im.size[0]}x{im.size[1]}, no alpha channel' if im.mode == 'RGB' else f'{im.mode}')

# 3. Phone screenshots (upload set)
shots = sorted(glob.glob(p('docs/store-assets/screenshots/final/*.png')) + glob.glob(p('docs/store-assets/screenshots/final/*.jp*g')))
out(2 <= len(shots) <= 8, 'docs/store-assets/screenshots/final/', f'{len(shots)} phone screenshots (Play: 2 to 8)')
rec = 0
for s in shots:
    im = Image.open(s); w, h = im.size; rel = os.path.relpath(s, R)
    ok = im.format in ('PNG', 'JPEG') and not uses_alpha(im) and im.mode in ('RGB', 'L') \
        and 320 <= min(w, h) and max(w, h) <= 3840 and max(w, h) <= 2 * min(w, h) and os.path.getsize(s) <= 8 << 20
    nine16 = abs(w / h - 9 / 16) < 0.01 and w >= 1080
    rec += ok and nine16
    out(ok, rel, f'{im.format} {im.mode} {w}x{h}, long/short {max(w, h) / min(w, h):.2f}, '
        f'{os.path.getsize(s) / 1024:.0f} KB{", 9:16 >= 1080x1920" if nine16 else ""}')
out(True if rec >= 4 else None, 'recommendation slots', f'{rec} shots are 9:16 portrait at >= 1080x1920 (Play wants >= 4)')

# 4. Adaptive + monochrome launcher icon
for f in ('app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml', 'app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml'):
    if not os.path.exists(p(f)):
        out(False, f, 'missing'); continue
    root = ET.parse(p(f)).getroot()
    layers = {c.tag: c.get(A + 'drawable') for c in root}
    out(root.tag == 'adaptive-icon' and {'background', 'foreground'} <= set(layers), f,
        'adaptive-icon, ' + ', '.join(f'{k}={v}' for k, v in layers.items()))
    out('monochrome' in layers, f + ' (themed)', 'monochrome layer ' + ('present' if 'monochrome' in layers else 'MISSING'))
for f in ('app/src/main/res/drawable-nodpi/ic_launcher_face_fg.png', 'app/src/main/res/drawable-nodpi/ic_launcher_face_bg.png'):
    im = Image.open(p(f)); w, h = im.size
    out(w == h and w >= 432, f, f'{im.mode} {w}x{h} (108 dp at xxxhdpi = 432 px)')
mono = 'app/src/main/res/drawable/ic_launcher_monochrome.xml'
vp = ET.parse(p(mono)).getroot()
out(vp.get(A + 'viewportWidth') == '108' and vp.get(A + 'viewportHeight') == '108', mono, 'vector, 108x108 viewport')

# 5. Notification small icon
f = 'actions/src/main/res/drawable/ic_stat_companion.xml'
if not os.path.exists(p(f)):
    out(False, f, 'missing')
else:
    v = ET.parse(p(f)).getroot()
    colors = {e.get(A + "fillColor") for e in v.iter("path")} | {e.get(A + "strokeColor") for e in v.iter("path")}
    colors.discard(None)
    white = all(re.fullmatch(r'#(FF)?FFFFFF', c or '', re.I) for c in colors)
    out(white and v.get(A + 'width') == '24dp', f, f'vector {v.get(A + "width")}, colours {sorted(colors)} (white on transparent)')
    refs = []
    for src in glob.glob(p('*/src/main/**/*.kt'), recursive=True):
        t = open(src, encoding='utf-8').read()
        if re.search(r'setSmallIcon\((\w+R\.drawable\.ic_stat_companion|NotificationIcons\.SMALL)\)', t):
            refs.append(os.path.relpath(src, R))
    small = [l for l in glob.glob(p('*/src/main/**/*.kt'), recursive=True) if 'setSmallIcon(' in open(l, encoding='utf-8').read()]
    out(bool(refs) and len(refs) == len(small), 'setSmallIcon', f'{len(refs)}/{len(small)} files that call setSmallIcon use it: ' + ', '.join(sorted(refs)))

print(f'\n{"FAIL" if fails else "PASS"}: {fails} failing check(s)')
sys.exit(1 if fails else 0)
