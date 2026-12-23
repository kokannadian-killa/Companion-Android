#!/usr/bin/env python3
"""Juno staged stills, drawn entirely in code (SVG paths rendered with cairosvg, supersampled).

Deterministic: no randomness, no timestamps, no external images. The AI-made roster sheet v2 was
used only as a design brief (colours, outfit, proportions); none of its pixels are read here.

Outputs (relative to the repo root, or --out DIR), all under design/roster-juno/:
  juno_portrait_768.png                     base bust, all layers off (complete hair)
  juno_portrait_768_horn_left.png           optional full-size horn, left, same canvas
  juno_portrait_768_horn_right.png          optional full-size horn, right, same canvas
  juno_portrait_768_halo.png                optional thin halo, same canvas
  juno_stand_192x256.png                    base overlay frame, feet y=250, centre x=96
  juno_stand_768x1024_master.png            4x master of the base overlay frame
  juno_layers_canvas_208x272_1x_{horn_left,horn_right,halo}.png   layers on the shared 208x272 canvas
  juno_layers_canvas_832x1088_4x_{horn_left,horn_right,halo}.png  the same at 4x
  The 192x256 frame sits at (8, 12) in the 208x272 canvas ((32, 48) at 4x).
  Horns grow by scaling each horn 0..100% about its base point; the halo changes opacity.
Usage: python3 design/scripts/make_juno.py [--out DIR]
"""
import io
import os
import sys

import cairosvg
from PIL import Image

# Sheet v2 printed swatches (hex values only; no pixels sampled).
HAIR = "#593625"
HAIR_DK = "#3E2418"
HAIR_HI = "#7A4E36"
SKIN = "#F7B58A"
SKIN_SH = "#E59A6C"
SKIN_DK = "#C97B50"
BLUSH = "#EE9A7C"
OAT = "#EBC39F"
OAT_SH = "#D6A67E"
OAT_DK = "#B98A63"
SAGE = "#969883"
SAGE_SH = "#7C7E6A"
SAGE_DK = "#666856"
TERRA = "#BB6549"
TERRA_SH = "#9C4F37"
TERRA_DK = "#7E3E2A"
PLUM = "#633942"
PLUM_SH = "#4C2A33"
HORN = "#814E6C"
HORN_SH = "#68405A"
HORN_HI = "#A26A8B"
HORN_DK = "#5E3650"
LINE = "#4A2A22"
GLASS = "#5B3A2C"
GOLD = "#E0B04A"
GOLD_DK = "#A87C22"
IRIS = "#6B4226"
WHITE = "#FFFFFF"

SS = 4  # extra supersampling on top of the output scale


def svg_doc(w, h, body, defs=""):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" '
            f'viewBox="0 0 {w} {h}"><defs>{defs}</defs>{body}</svg>')


def render(svg, w, h):
    png = cairosvg.svg2png(bytestring=svg.encode("utf-8"), output_width=w * SS, output_height=h * SS)
    im = Image.open(io.BytesIO(png)).convert("RGBA")
    return im.resize((w, h), Image.LANCZOS)


def save(im, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path, "PNG", optimize=False, compress_level=9)


def stroke(d, fill, w, extra=""):
    return f'<path d="{d}" fill="{fill}" stroke="{LINE}" stroke-width="{w}" stroke-linejoin="round" stroke-linecap="round" {extra}/>'


def fill(d, col, extra=""):
    return f'<path d="{d}" fill="{col}" {extra}/>'


def line(d, col, w, extra=""):
    return f'<path d="{d}" fill="none" stroke="{col}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round" {extra}/>'


def cut_behind(layer, occluder):
    """Remove the part of a layer that lies behind hair: where occluder alpha is high."""
    import numpy as np
    L = np.asarray(layer).astype(np.float32).copy()
    O = np.asarray(occluder)[..., 3].astype(np.float32) / 255.0
    L[..., 3] *= (1.0 - O)
    return Image.fromarray(L.round().clip(0, 255).astype("uint8"), "RGBA")


# ----------------------------------------------------------------------------------------------
# Portrait (768x768). Bust, holding a terracotta mug. Character centre x = 384.
# ----------------------------------------------------------------------------------------------
P_W = P_H = 768


def portrait_hair_back():
    s = []
    # hair pulled back: a smooth cap that follows the skull, sides tucked behind the ears
    s.append(stroke("M384 120 C312 120 262 170 258 246 C256 286 262 330 272 360 "
                    "C282 330 280 300 286 272 C296 226 334 196 384 194 "
                    "C434 196 472 226 482 272 C488 300 486 330 496 360 "
                    "C506 330 512 286 510 246 C506 170 456 120 384 120 Z", HAIR, 5))
    # low bun at the nape, peeking out on her left (viewer right) below the ear
    s.append(stroke("M470 372 C476 344 512 330 540 346 C568 362 572 402 552 426 "
                    "C532 450 492 448 476 426 C466 412 466 390 470 372 Z", HAIR, 5))
    s.append(line("M492 366 C516 356 542 368 546 392", HAIR_HI, 5, 'opacity="0.6"'))
    s.append(line("M486 420 C506 434 532 430 544 414", HAIR_DK, 4, 'opacity="0.5"'))
    # hair tie
    s.append(stroke("M470 384 C478 380 484 392 480 404 C476 414 466 412 464 402 C462 394 464 388 470 384 Z", PLUM, 3.5))
    return "".join(s)


def portrait_body():
    s = []
    # neck
    s.append(stroke("M346 372 L346 452 C346 474 422 474 422 452 L422 372 Z", SKIN, 5))
    s.append(fill("M346 386 C360 414 408 414 422 386 L422 372 L346 372 Z", SKIN_SH))
    # shoulders + oat cardigan
    s.append(stroke("M384 436 C330 436 262 452 214 486 C176 514 160 566 154 626 "
                    "L146 768 L622 768 L614 626 C608 566 592 514 554 486 "
                    "C506 452 438 436 384 436 Z", OAT, 5))
    # sage high-neck tee, visible in the open cardigan
    s.append(stroke("M322 444 C322 470 446 470 446 444 L452 470 C470 520 470 640 466 768 "
                    "L302 768 C298 640 298 520 316 470 Z", SAGE, 5))
    s.append(fill("M322 446 C340 468 428 468 446 446 L448 458 C420 482 348 482 320 458 Z", SAGE_SH))
    s.append(fill("M302 560 C300 640 300 710 302 768 L322 768 C318 690 318 610 322 560 Z", SAGE_SH, 'opacity="0.6"'))
    # cardigan lapels (open V)
    s.append(stroke("M318 442 C296 470 286 520 292 580 C296 640 300 710 300 768 L236 768 "
                    "C236 660 240 560 262 500 C276 466 296 448 318 442 Z", OAT, 5))
    s.append(stroke("M450 442 C472 470 482 520 476 580 C472 640 468 710 468 768 L532 768 "
                    "C532 660 528 560 506 500 C492 466 472 448 450 442 Z", OAT, 5))
    s.append(line("M300 600 C300 660 302 720 302 766", OAT_SH, 6, 'opacity="0.7"'))
    s.append(line("M470 600 C470 660 468 720 468 766", OAT_SH, 6, 'opacity="0.7"'))
    s.append(line("M206 560 C196 620 192 690 192 760", OAT_SH, 6, 'opacity="0.6"'))
    s.append(line("M566 560 C576 620 580 690 580 760", OAT_SH, 6, 'opacity="0.6"'))
    return "".join(s)


def portrait_face():
    s = []
    # ears
    s.append(stroke("M272 296 C256 292 250 318 258 340 C262 352 274 354 280 346 Z", SKIN, 4))
    s.append(stroke("M496 296 C512 292 518 318 510 340 C506 352 494 354 488 346 Z", SKIN, 4))
    # face: adult, defined cheekbones, softly squared jaw, rounded chin
    s.append(stroke("M384 168 C322 168 284 214 282 282 C280 322 286 352 298 376 "
                    "C310 400 334 420 360 430 C374 436 394 436 408 430 "
                    "C434 420 458 400 470 376 C482 352 488 322 486 282 "
                    "C484 214 446 168 384 168 Z", SKIN, 5))
    s.append(fill("M296 330 C300 360 312 386 330 404 C318 392 306 368 302 340 Z", SKIN_SH, 'opacity="0.55"'))
    s.append(fill("M472 330 C468 360 456 386 438 404 C450 392 462 368 466 340 Z", SKIN_SH, 'opacity="0.55"'))
    s.append(f'<ellipse cx="318" cy="352" rx="22" ry="11" fill="{BLUSH}" opacity="0.45"/>')
    s.append(f'<ellipse cx="450" cy="352" rx="22" ry="11" fill="{BLUSH}" opacity="0.45"/>')
    s.append(line("M312 270 C324 260 346 260 360 268", HAIR_DK, 6))
    s.append(line("M408 268 C422 260 444 260 456 270", HAIR_DK, 6))
    for ex, flip in ((338, 1), (430, -1)):
        s.append(fill(f"M{ex-24} 302 C{ex-14} 286 {ex+14} 286 {ex+24} 302 "
                      f"C{ex+14} 314 {ex-14} 314 {ex-24} 302 Z", WHITE))
        s.append(f'<ellipse cx="{ex + 1*flip}" cy="300" rx="11" ry="12" fill="{IRIS}"/>')
        s.append(f'<ellipse cx="{ex + 1*flip}" cy="300" rx="5.5" ry="7" fill="#2A1810"/>')
        s.append(f'<circle cx="{ex + 1*flip - 4}" cy="295" r="3.6" fill="{WHITE}"/>')
        s.append(line(f"M{ex-25} 302 C{ex-14} 284 {ex+14} 284 {ex+25} 301", LINE, 5))
        s.append(line(f"M{ex-22} 309 C{ex-8} 316 {ex+10} 316 {ex+22} 309", LINE, 2.5, 'opacity="0.45"'))
        s.append(line(f"M{ex + 24*flip} 300 L{ex + 31*flip} 294", LINE, 3.5))
    s.append(line("M384 312 C382 326 378 338 384 342 C390 344 394 340 392 336", SKIN_DK, 4))
    s.append(line("M354 370 C366 384 402 384 414 370", "#9C4A3C", 5))
    s.append(line("M350 368 C352 372 354 373 356 372", "#9C4A3C", 3, 'opacity="0.7"'))
    s.append(line("M418 368 C416 372 414 373 412 372", "#9C4A3C", 3, 'opacity="0.7"'))
    s.append(line("M372 392 C378 395 390 395 396 392", SKIN_DK, 3, 'opacity="0.5"'))
    return "".join(s)


def portrait_hair_front():
    s = []
    # front hair swept back from a soft side part, hairline showing the forehead
    s.append(stroke("M344 150 C300 156 270 190 264 236 C276 214 296 204 318 200 "
                    "C300 214 290 232 286 252 C304 226 334 212 362 208 "
                    "C398 222 434 236 456 262 C466 274 472 290 476 306 "
                    "C484 282 486 250 478 224 C466 182 428 150 384 148 Z", HAIR, 5))
    s.append(line("M300 186 C322 168 352 160 380 160", HAIR_HI, 7, 'opacity="0.7"'))
    s.append(line("M424 172 C446 182 462 200 470 222", HAIR_HI, 6, 'opacity="0.55"'))
    s.append(line("M344 152 C338 168 334 182 336 196", HAIR_DK, 3.5, 'opacity="0.65"'))
    # face-framing strands, loose in front of the ears, ending at the jaw
    s.append(stroke("M270 262 C260 296 260 334 270 362 C276 378 284 386 290 380 "
                    "C282 362 278 338 278 312 C278 294 280 278 282 266 Z", HAIR, 4))
    s.append(stroke("M498 262 C508 296 508 334 498 362 C492 378 484 386 478 380 "
                    "C486 362 490 338 490 312 C490 294 488 278 486 266 Z", HAIR, 4))
    return "".join(s)


def portrait_glasses_earrings():
    s = []
    for ex in (268, 500):
        s.append(f'<circle cx="{ex}" cy="366" r="13" fill="none" stroke="{GOLD_DK}" stroke-width="7"/>')
        s.append(f'<circle cx="{ex}" cy="366" r="13" fill="none" stroke="{GOLD}" stroke-width="4"/>')
    for ex in (338, 430):
        s.append(f'<circle cx="{ex}" cy="302" r="38" fill="#FFFFFF" fill-opacity="0.10" stroke="{GLASS}" stroke-width="4.5"/>')
        s.append(line(f"M{ex-24} 284 C{ex-16} 276 {ex-6} 274 {ex+2} 276", WHITE, 3.5, 'opacity="0.55"'))
    s.append(line("M376 298 C380 292 388 292 392 298", GLASS, 4.5))
    s.append(line("M300 296 L276 290", GLASS, 4.5))
    s.append(line("M468 296 L492 290", GLASS, 4.5))
    return "".join(s)


def hand_grip(cx, cy, mirror=False):
    """Hand holding the mug: palm at the side, four fingers curled across the front of the mug."""
    m = -1 if mirror else 1
    def X(v):
        return cx + m * v
    s = []
    s.append(stroke(f"M{X(-4)} {cy-44} C{X(-30)} {cy-48} {X(-46)} {cy-26} {X(-46)} {cy+2} "
                    f"C{X(-46)} {cy+32} {X(-30)} {cy+50} {X(-4)} {cy+46} L{X(8)} {cy+40} "
                    f"L{X(8)} {cy-40} Z", SKIN, 4.5))
    fingers = [(-34, 50, 15), (-15, 56, 16), (5, 54, 16), (24, 44, 15)]
    for fy, ln, th in fingers:
        x0 = X(-8)
        x1 = X(ln)
        xa, xb = min(x0, x1), max(x0, x1)
        s.append(f'<rect x="{xa}" y="{cy+fy-th/2}" width="{xb-xa}" height="{th}" rx="{th/2}" '
                 f'fill="{SKIN}" stroke="{LINE}" stroke-width="4"/>')
        tipx = x1 - m * 5
        s.append(f'<circle cx="{tipx}" cy="{cy+fy+2}" r="2.2" fill="{SKIN_DK}" opacity="0.55"/>')
    s.append(stroke(f"M{X(-30)} {cy-40} C{X(-16)} {cy-58} {X(10)} {cy-60} {X(22)} {cy-48} "
                    f"C{X(27)} {cy-40} {X(18)} {cy-32} {X(8)} {cy-34} C{X(-6)} {cy-36} {X(-18)} {cy-32} {X(-28)} {cy-26} Z", SKIN, 4))
    s.append(line(f"M{X(8)} {cy-48} C{X(12)} {cy-46} {X(14)} {cy-42} {X(12)} {cy-38}", SKIN_DK, 2.5, 'opacity="0.6"'))
    return "".join(s)


def portrait_arms_mug():
    s = []
    s.append(stroke("M170 600 C176 560 196 540 226 548 L318 590 C330 612 326 660 312 684 "
                    "L196 700 C170 680 162 640 170 600 Z", OAT, 5))
    s.append(stroke("M598 600 C592 560 572 540 542 548 L450 590 C438 612 442 660 456 684 "
                    "L572 700 C598 680 606 640 598 600 Z", OAT, 5))
    s.append(stroke("M296 584 C312 592 326 626 322 664 C320 678 312 688 302 690 L286 604 Z", OAT_SH, 4))
    s.append(stroke("M472 584 C456 592 442 626 446 664 C448 678 456 688 466 690 L482 604 Z", OAT_SH, 4))
    s.append(stroke("M330 520 L438 520 C444 520 446 524 446 530 L444 676 C444 692 432 700 416 700 "
                    "L352 700 C336 700 324 692 324 676 L322 530 C322 524 324 520 330 520 Z", TERRA, 5))
    s.append(f'<ellipse cx="384" cy="522" rx="62" ry="12" fill="{TERRA_DK}" stroke="{LINE}" stroke-width="4"/>')
    s.append(f'<ellipse cx="384" cy="522" rx="50" ry="7" fill="#5A3426"/>')
    s.append(fill("M330 540 L342 540 L344 690 L334 688 C328 686 326 680 326 672 Z", "#D0805F", 'opacity="0.7"'))
    s.append(fill("M424 540 L440 538 L438 676 C438 686 432 692 424 694 Z", TERRA_SH, 'opacity="0.7"'))
    s.append(f'<path d="M324 552 C292 552 284 604 322 612" fill="none" stroke="{LINE}" stroke-width="16" stroke-linecap="round"/>')
    s.append(f'<path d="M324 552 C292 552 284 604 322 612" fill="none" stroke="{TERRA}" stroke-width="8" stroke-linecap="round"/>')
    s.append(hand_grip(318, 612, mirror=False))
    s.append(hand_grip(452, 612, mirror=True))
    return "".join(s)


def portrait_horns_normal():
    """Small, cute, rounded plum crescents. Bases tucked behind the hair are cut away later."""
    s = []
    s.append(stroke("M318 176 C300 150 292 118 306 92 C312 82 322 80 326 90 "
                    "C330 112 336 136 350 160 C352 172 330 184 318 176 Z", HORN, 5))
    s.append(stroke("M450 176 C468 150 476 118 462 92 C456 82 446 80 442 90 "
                    "C438 112 432 136 418 160 C416 172 438 184 450 176 Z", HORN, 5))
    s.append(line("M312 112 C310 128 314 146 322 160", HORN_HI, 5, 'opacity="0.8"'))
    s.append(line("M456 112 C458 128 454 146 446 160", HORN_HI, 5, 'opacity="0.8"'))
    return "".join(s)


def portrait_hair_mask_svg():
    return portrait_hair_back() + portrait_hair_front()


def build_portrait():
    body = (portrait_hair_back() + portrait_body() + portrait_face() + portrait_hair_front()
            + portrait_glasses_earrings() + portrait_arms_mug())
    return render(svg_doc(P_W, P_H, body), P_W, P_H)


# ----------------------------------------------------------------------------------------------
# Overlay frame 192x256 (feet y=250, centre x=96). Drawn in frame units.
# Proportions: hair crown y=12, chin y=44 -> head 32 px; 238 px tall = ~7.4 heads.
# ----------------------------------------------------------------------------------------------
F_W, F_H = 192, 256


def frame_hair_back():
    s = []
    s.append(stroke("M96 12 C87.5 12 81.5 18 81 27 C80.7 32 81.3 37 82.4 40.5 "
                    "C83.4 37 83.2 33.5 83.9 30 C85 24.5 89.8 21 96 20.8 "
                    "C102.2 21 107 24.5 108.1 30 C108.8 33.5 108.6 37 109.6 40.5 "
                    "C110.7 37 111.3 32 111 27 C110.5 18 104.5 12 96 12 Z", HAIR, 1.0))
    s.append(stroke("M106.5 42 C107.2 38.6 111.4 37 114.6 38.9 C117.8 40.8 118.2 45.4 115.8 48.2 "
                    "C113.4 51 108.8 50.6 107 48 C105.9 46.4 105.9 44 106.5 42 Z", HAIR, 0.9))
    s.append(line("M109 40.8 C111.6 39.8 114.4 41 114.9 43.6", HAIR_HI, 0.7, 'opacity="0.6"'))
    return "".join(s)


def frame_body():
    s = []
    # trousers, high-waisted wide leg (slightly flared)
    s.append(stroke("M80 121 L112 121 C114.5 146 116.5 172 117.5 196 L118.5 237 L101.5 237 "
                    "C101 214 99.2 190 96 170 C92.8 190 91 214 90.5 237 L73.5 237 "
                    "L74.5 196 C75.5 172 77.5 146 80 121 Z", TERRA, 1.0))
    # shoes: simple closed plum flats, soles at y=250
    s.append(stroke("M74 236 L90.5 236 C91 240 92.2 244 92.8 247.4 C93.2 249.4 92 250 90 250 "
                    "L76.4 250 C74.6 250 73.8 249 73.8 247.4 C73.6 243.5 73.6 239.5 74 236 Z", PLUM, 1.0))
    s.append(stroke("M101.5 236 L118 236 C118.4 239.5 118.4 243.5 118.2 247.4 C118.2 249 117.4 250 115.6 250 "
                    "L102 250 C100 250 98.8 249.4 99.2 247.4 C99.8 244 101 240 101.5 236 Z", PLUM, 1.0))
    s.append(fill("M73.9 247 L93 247 L92.8 248.6 C92.4 249.8 91.4 250 90 250 L76.4 250 C74.6 250 73.8 249 73.8 247.4 Z", PLUM_SH))
    s.append(fill("M99 247 L118.1 247 L118.2 247.4 C118.2 249 117.4 250 115.6 250 L102 250 C100 250 98.8 249.4 99.2 247.4 Z", PLUM_SH))
    s.append(line("M82.5 176 L81.5 232", TERRA_SH, 1.0, 'opacity="0.6"'))
    s.append(line("M109.5 176 L110.5 232", TERRA_SH, 1.0, 'opacity="0.6"'))
    s.append(fill("M96 166 C94 186 92.4 212 91.8 236 L100.2 236 C99.6 212 98 186 96 166 Z", TERRA_SH, 'opacity="0.5"'))
    # neck
    s.append(stroke("M91.5 41 L91.5 50.5 C91.5 52.8 100.5 52.8 100.5 50.5 L100.5 41 Z", SKIN, 0.9))
    s.append(fill("M91.5 42.5 C93 45.5 99 45.5 100.5 42.5 L100.5 41 L91.5 41 Z", SKIN_SH))
    # sleeves first (behind the torso edges), hanging with a small gap from the body
    s.append(stroke("M80 50.5 C74.5 51.5 70.5 55 69 60.5 C67.4 67 66.6 80 66.4 96 L65.8 140 "
                    "C65.6 148 65.8 153 66.4 156.5 L74.6 156.5 C75 152 75.2 146 75.2 140 "
                    "L75.6 100 C75.8 84 76.6 70 78.4 62 Z", OAT, 1.0))
    s.append(stroke("M112 50.5 C117.5 51.5 121.5 55 123 60.5 C124.6 67 125.4 80 125.6 96 L126.2 140 "
                    "C126.4 148 126.2 153 125.6 156.5 L117.4 156.5 C117 152 116.8 146 116.8 140 "
                    "L116.4 100 C116.2 84 115.4 70 113.6 62 Z", OAT, 1.0))
    # torso of the cardigan, with sloping shoulders and a slight waist
    s.append(stroke("M96 48.5 C89 48.5 83 50 79.5 53 C77.5 58 76.8 66 77 76 L77.6 104 "
                    "C77.6 112 77 118 76.6 126 L75.6 166 L116.4 166 L115.4 126 "
                    "C115 118 114.4 112 114.4 104 L115 76 C115.2 66 114.5 58 112.5 53 "
                    "C109 50 103 48.5 96 48.5 Z", OAT, 1.0))
    # sage high-neck tee in the opening
    s.append(stroke("M89.5 50 C89.5 53.4 102.5 53.4 102.5 50 L103.5 54.5 C105 62 105.5 100 105 124 "
                    "L87 124 C86.5 100 87 62 88.5 54.5 Z", SAGE, 0.9))
    s.append(fill("M89.5 50.8 C91 53 101 53 102.5 50.8 L102.8 52.4 C100 54.6 92 54.6 89.2 52.4 Z", SAGE_SH))
    # waistband
    s.append(stroke("M87 121 L105 121 L105.3 126.5 L86.7 126.5 Z", TERRA, 0.8))
    # cardigan fronts, open
    s.append(stroke("M88.5 49.5 C84.5 53 83 59 83.2 68 C83.6 100 83.2 136 82.6 166 L76 166 "
                    "C76.4 136 77 104 77.4 78 C77.6 64 80.5 52.5 88.5 49.5 Z", OAT, 0.9))
    s.append(stroke("M103.5 49.5 C107.5 53 109 59 108.8 68 C108.4 100 108.8 136 109.4 166 L116 166 "
                    "C115.6 136 115 104 114.6 78 C114.4 64 111.5 52.5 103.5 49.5 Z", OAT, 0.9))
    for by in (80, 94, 108, 122, 136, 150):
        s.append(f'<circle cx="112.6" cy="{by}" r="1.05" fill="{PLUM}"/>')
    # sleeve folds and ribbed cuffs
    s.append(line("M70.5 70 C69.6 92 69.4 120 69.6 146", OAT_SH, 0.7, 'opacity="0.7"'))
    s.append(line("M121.5 70 C122.4 92 122.6 120 122.4 146", OAT_SH, 0.7, 'opacity="0.7"'))
    s.append(stroke("M65.8 149.5 L75.1 149.7 L74.9 156.6 L65.9 156.4 Z", OAT_SH, 0.8))
    s.append(stroke("M116.9 149.7 L126.2 149.5 L126.1 156.4 L117.1 156.6 Z", OAT_SH, 0.8))
    # hem ribbing hint
    s.append(line("M77 162.5 L115 162.5", OAT_SH, 0.7, 'opacity="0.6"'))
    # hands, relaxed at the sides
    s.append(stroke("M66.4 157 C65.4 161 65.4 166.5 66.8 170.3 C67.6 172.4 69.4 172.8 70.3 171.4 "
                    "C71.6 172.2 72.6 170.8 72.3 169.2 C73.4 168.6 73.5 166.4 72.7 165.2 "
                    "C73.4 162.8 73.4 159.4 73.2 157 Z", SKIN, 0.8))
    s.append(stroke("M125.6 157 C126.6 161 126.6 166.5 125.2 170.3 C124.4 172.4 122.6 172.8 121.7 171.4 "
                    "C120.4 172.2 119.4 170.8 119.7 169.2 C118.6 168.6 118.5 166.4 119.3 165.2 "
                    "C118.6 162.8 118.6 159.4 118.8 157 Z", SKIN, 0.8))
    s.append(line("M68.6 165.3 L69 169.8", SKIN_DK, 0.5, 'opacity="0.8"'))
    s.append(line("M70.8 165.3 L71 169.4", SKIN_DK, 0.5, 'opacity="0.8"'))
    s.append(line("M123.4 165.3 L123 169.8", SKIN_DK, 0.5, 'opacity="0.8"'))
    s.append(line("M121.2 165.3 L121 169.4", SKIN_DK, 0.5, 'opacity="0.8"'))
    return "".join(s)


def frame_face():
    s = []
    s.append(stroke("M82.6 31.5 C80.8 31.2 80.4 34 81.1 36.4 C81.5 37.6 82.7 38 83.4 37.2 Z", SKIN, 0.7))
    s.append(stroke("M109.4 31.5 C111.2 31.2 111.6 34 110.9 36.4 C110.5 37.6 109.3 38 108.6 37.2 Z", SKIN, 0.7))
    s.append(stroke("M96 17.5 C88.6 17.5 84 22.6 83.6 30 C83.4 34.6 84 38.2 85.4 41 "
                    "C86.8 43.6 89.6 45.6 92.6 46.6 C94.6 47.3 97.4 47.3 99.4 46.6 "
                    "C102.4 45.6 105.2 43.6 106.6 41 C108 38.2 108.6 34.6 108.4 30 "
                    "C108 22.6 103.4 17.5 96 17.5 Z", SKIN, 0.9))
    s.append(f'<ellipse cx="88" cy="37.6" rx="2.4" ry="1.2" fill="{BLUSH}" opacity="0.45"/>')
    s.append(f'<ellipse cx="104" cy="37.6" rx="2.4" ry="1.2" fill="{BLUSH}" opacity="0.45"/>')
    s.append(line("M87.4 28.6 C88.8 27.7 91.2 27.7 92.6 28.5", HAIR_DK, 0.8))
    s.append(line("M99.4 28.5 C100.8 27.7 103.2 27.7 104.6 28.6", HAIR_DK, 0.8))
    for ex in (90, 102):
        s.append(fill(f"M{ex-2.8} 32.4 C{ex-1.5} 30.6 {ex+1.5} 30.6 {ex+2.8} 32.4 "
                      f"C{ex+1.5} 33.8 {ex-1.5} 33.8 {ex-2.8} 32.4 Z", WHITE))
        s.append(f'<ellipse cx="{ex}" cy="32.2" rx="1.35" ry="1.5" fill="{IRIS}"/>')
        s.append(f'<circle cx="{ex}" cy="32.2" r="0.7" fill="#2A1810"/>')
        s.append(line(f"M{ex-3} 32.3 C{ex-1.6} 30.2 {ex+1.6} 30.2 {ex+3} 32.2", LINE, 0.75))
    s.append(line("M96 34 C95.8 35.4 95.5 36.4 96.2 36.7", SKIN_DK, 0.6))
    s.append(line("M92.6 40.2 C94 41.6 98 41.6 99.4 40.2", "#9C4A3C", 0.75))
    return "".join(s)


def frame_hair_front():
    s = []
    s.append(stroke("M91.5 15.4 C85.8 15.8 81.8 19.6 81.1 24.6 C82 22.2 83.8 21 85.6 20.6 "
                    "C84 22.2 83.2 24 82.8 26 C84.4 23.4 87.2 21.8 90 21.4 "
                    "C93.6 22.8 97.4 24.4 99.8 27.2 C100.9 28.6 101.5 30.4 101.9 32.2 "
                    "C102.8 29.6 103 26.2 102.2 23.4 C100.9 18.6 96.8 15.4 93.5 15.3 Z", HAIR, 0.9))
    s.append(line("M85.6 20 C88 18.2 90.8 17.4 93.2 17.4", HAIR_HI, 0.8, 'opacity="0.7"'))
    s.append(stroke("M82.2 27.5 C81.3 31.4 81.3 35.6 82.4 38.8 C82.9 40.4 83.8 41.1 84.4 40.5 "
                    "C83.6 38.6 83.2 36 83.2 33.2 C83.2 31.2 83.4 29.4 83.6 28 Z", HAIR, 0.7))
    s.append(stroke("M109.8 27.5 C110.7 31.4 110.7 35.6 109.6 38.8 C109.1 40.4 108.2 41.1 107.6 40.5 "
                    "C108.4 38.6 108.8 36 108.8 33.2 C108.8 31.2 108.6 29.4 108.4 28 Z", HAIR, 0.7))
    return "".join(s)


def frame_glasses_earrings():
    s = []
    for ex in (82.2, 109.8):
        s.append(f'<circle cx="{ex}" cy="39.6" r="1.5" fill="none" stroke="{GOLD}" stroke-width="0.65"/>')
    for ex in (90, 102):
        s.append(f'<circle cx="{ex}" cy="32.4" r="4.3" fill="#FFFFFF" fill-opacity="0.10" stroke="{GLASS}" stroke-width="0.65"/>')
    s.append(line("M94.3 31.9 C94.9 31.2 95.1 31.2 95.7 31.9", GLASS, 0.65))
    s.append(line("M85.7 31.7 L83.2 31.1", GLASS, 0.65))
    s.append(line("M106.3 31.7 L108.8 31.1", GLASS, 0.65))
    return "".join(s)


def frame_horns_normal():
    s = []
    # small rounded plum crescents; sized so they still read at 1x on the 192x256 frame
    s.append(stroke("M88.2 18.6 C85.6 15.4 84.8 11.2 86.6 7.8 C87.2 6.6 88.6 6.5 89.1 7.7 "
                    "C89.6 10.4 90.4 13.4 92.4 16.4 C92.7 17.9 90.0 19.4 88.2 18.6 Z", HORN, 0.8))
    s.append(stroke("M103.8 18.6 C106.4 15.4 107.2 11.2 105.4 7.8 C104.8 6.6 103.4 6.5 102.9 7.7 "
                    "C102.4 10.4 101.6 13.4 99.6 16.4 C99.3 17.9 102.0 19.4 103.8 18.6 Z", HORN, 0.8))
    s.append(line("M86.9 10.4 C86.8 12.2 87.3 14.2 88.3 15.7", HORN_HI, 0.6, 'opacity="0.8"'))
    s.append(line("M105.1 10.4 C105.2 12.2 104.7 14.2 103.7 15.7", HORN_HI, 0.6, 'opacity="0.8"'))
    return "".join(s)


def build_frame(scale):
    w, h = F_W * scale, F_H * scale
    def doc(body):
        return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {F_W} {F_H}">'
                f'{body}</svg>')
    body = (frame_hair_back() + frame_body() + frame_face() + frame_hair_front() + frame_glasses_earrings())
    return render(doc(body), w, h)





# ----------------------------------------------------------------------------------------------
# Optional layers. Each is drawn in the same coordinates as its base and cut where hair covers it.
# ----------------------------------------------------------------------------------------------
def portrait_horns_full():
    """Full-size swept plum horns: rise from the same spots, sweep outward and back inward."""
    s = []
    s.append(stroke("M314 182 C286 160 262 124 262 86 C262 56 278 30 304 18 C312 14 318 20 314 28 "
                    "C300 50 296 76 304 100 C312 124 330 146 352 160 C356 172 330 190 314 182 Z", HORN, 5))
    s.append(stroke("M454 182 C482 160 506 124 506 86 C506 56 490 30 464 18 C456 14 450 20 454 28 "
                    "C468 50 472 76 464 100 C456 124 438 146 416 160 C412 172 438 190 454 182 Z", HORN, 5))
    s.append(line("M276 92 C274 70 284 46 302 32", HORN_HI, 6, 'opacity="0.75"'))
    s.append(line("M492 92 C494 70 484 46 466 32", HORN_HI, 6, 'opacity="0.75"'))
    s.append(fill("M312 30 C300 52 298 78 306 102 C314 126 330 146 348 160 C338 160 322 142 314 118 "
                  "C306 94 306 66 312 30 Z", HORN_DK, 'opacity="0.45"'))
    s.append(fill("M456 30 C468 52 470 78 462 102 C454 126 438 146 420 160 C430 160 446 142 454 118 "
                  "C462 94 462 66 456 30 Z", HORN_DK, 'opacity="0.45"'))
    # subtle ridges
    for (a, b) in (("M282 118 C290 112 300 110 308 112", "M282 118"), ("M272 92 C282 86 292 84 302 88", "")):
        s.append(line(a, HORN_DK, 3.5, 'opacity="0.5"'))
    for a in ("M486 118 C478 112 468 110 460 112", "M496 92 C486 86 476 84 466 88"):
        s.append(line(a, HORN_DK, 3.5, 'opacity="0.5"'))
    return "".join(s)


def portrait_halo():
    """Thin soft ring floating above the head; a light core with a faint darker rim so it reads on light and dark."""
    cx, cy, rx, ry = 384, 70, 118, 26
    s = []
    s.append(f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="none" stroke="#8C6A3A" stroke-width="9" opacity="0.28"/>')
    s.append(f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="none" stroke="#FFE7A8" stroke-width="6" opacity="0.62"/>')
    s.append(f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="none" stroke="#FFFBEA" stroke-width="2.5" opacity="0.7"/>')
    return "".join(s)


def frame_horns_full():
    s = []
    s.append(stroke("M88.2 19.2 C84.4 16.2 81.2 11.4 81.2 6.4 C81.2 2.4 83.3 -1 86.7 -2.6 C87.7 -3.1 88.5 -2.3 88 1.3 "
                    "C86.2 2.6 85.7 6 86.7 9.1 C87.7 12.2 90 15.1 92.9 16.9 C93.4 18.5 90.2 20.3 88.2 19.2 Z", HORN, 0.8))
    s.append(stroke("M103.8 19.2 C107.6 16.2 110.8 11.4 110.8 6.4 C110.8 2.4 108.7 -1 105.3 -2.6 C104.3 -3.1 103.5 -2.3 104 -1.3 "
                    "C105.8 2.6 106.3 6 105.3 9.1 C104.3 12.2 102 15.1 99.1 16.9 C98.6 18.5 101.8 20.3 103.8 19.2 Z", HORN, 0.8))
    s.append(line("M83 7.2 C82.8 4.4 84 1.4 86.3 -0.4", HORN_HI, 0.7, 'opacity="0.75"'))
    s.append(line("M109 7.2 C109.2 4.4 108 1.4 105.7 -0.4", HORN_HI, 0.7, 'opacity="0.75"'))
    return "".join(s)


def frame_halo():
    cx, cy, rx, ry = 96, 3.2, 15.5, 3.4
    s = []
    s.append(f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="none" stroke="#8C6A3A" stroke-width="1.3" opacity="0.28"/>')
    s.append(f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="none" stroke="#FFE7A8" stroke-width="0.9" opacity="0.62"/>')
    s.append(f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="none" stroke="#FFFBEA" stroke-width="0.4" opacity="0.7"/>')
    return "".join(s)


# Shared larger canvas for the overlay layers, in 1x frame units. The 192x256 frame sits at
# (LAYER_OFF_X, LAYER_OFF_Y) in it; feet stay at y=250+LAYER_OFF_Y and centre at x=96+LAYER_OFF_X.
LAYER_OFF_X, LAYER_OFF_Y = 8, 12
LAYER_W, LAYER_H = F_W + 2 * LAYER_OFF_X, F_H + LAYER_OFF_Y + 4


def _padded_doc(body, scale, ox, oy, w, h, vw, vh):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" '
            f'viewBox="{-ox} {-oy} {vw} {vh}">{body}</svg>')


def _split_lr(im, split_x):
    """Split a horn layer into left and right horns at split_x (same canvas, transparent elsewhere)."""
    import numpy as np
    a = np.asarray(im).copy()
    left = a.copy(); left[:, split_x:] = 0
    right = a.copy(); right[:, :split_x] = 0
    return Image.fromarray(left, "RGBA"), Image.fromarray(right, "RGBA")


def portrait_layers():
    """Portrait layers on the 768x768 portrait canvas: full-size horns (left, right) and halo."""
    hair = render(svg_doc(P_W, P_H, portrait_hair_mask_svg()), P_W, P_H)
    horns = cut_behind(render(svg_doc(P_W, P_H, portrait_horns_full()), P_W, P_H), hair)
    left, right = _split_lr(horns, P_W // 2)
    halo = render(svg_doc(P_W, P_H, portrait_halo()), P_W, P_H)
    return {"horn_left": left, "horn_right": right, "halo": halo}


def frame_layers(scale):
    """Overlay layers on the shared larger canvas at the given scale (1 or 4)."""
    w, h = LAYER_W * scale, LAYER_H * scale
    ox, oy = LAYER_OFF_X, LAYER_OFF_Y
    hair = render(_padded_doc(frame_hair_back() + frame_hair_front(), scale, ox, oy, w, h, LAYER_W, LAYER_H), w, h)
    horns = cut_behind(render(_padded_doc(frame_horns_full(), scale, ox, oy, w, h, LAYER_W, LAYER_H), w, h), hair)
    left, right = _split_lr(horns, (F_W // 2 + ox) * scale)
    halo = render(_padded_doc(frame_halo(), scale, ox, oy, w, h, LAYER_W, LAYER_H), w, h)
    return {"horn_left": left, "horn_right": right, "halo": halo}


# Horn base points (pivot for scaling 0..100%), in 192x256 frame coordinates: centre of each
# horn's root where it meets the hair. Portrait pivots are the same points in portrait pixels.
HORN_BASE_LEFT = (85.0, 16.0)
HORN_BASE_RIGHT = (107.0, 16.0)
PORTRAIT_HORN_BASE_LEFT = (287.5, 159.0)
PORTRAIT_HORN_BASE_RIGHT = (480.5, 159.0)
# Halo opacity (multiplier on the halo layer as stored): barely visible at the start of the good
# range, full but still soft at the good end.
HALO_OPACITY_START = 0.35
HALO_OPACITY_FULL = 1.0


def with_opacity(im, k):
    import numpy as np
    a = np.asarray(im).astype(np.float32).copy()
    a[..., 3] *= k
    return Image.fromarray(a.round().clip(0, 255).astype("uint8"), "RGBA")


def scaled_about(im, k, pivot):
    """Scale a layer by k around pivot (canvas px), keeping the canvas size."""
    if k <= 0:
        return Image.new("RGBA", im.size, (0, 0, 0, 0))
    px, py = pivot
    inv = 1.0 / k
    return im.transform(im.size, Image.AFFINE, (inv, 0, px - px * inv, 0, inv, py - py * inv), resample=Image.BICUBIC)


def main():
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    out = root
    if "--out" in sys.argv:
        out = sys.argv[sys.argv.index("--out") + 1]
    d = os.path.join(out, "design", "roster-juno")
    save(build_portrait(), os.path.join(d, "juno_portrait_768.png"))
    for name, im in portrait_layers().items():
        save(im, os.path.join(d, f"juno_portrait_768_{name}.png"))
    save(build_frame(1), os.path.join(d, "juno_stand_192x256.png"))
    save(build_frame(4), os.path.join(d, "juno_stand_768x1024_master.png"))
    for scale, tag in ((1, "1x"), (4, "4x")):
        for name, im in frame_layers(scale).items():
            save(im, os.path.join(d, f"juno_layers_canvas_{LAYER_W * scale}x{LAYER_H * scale}_{tag}_{name}.png"))
    print("wrote", d)


if __name__ == "__main__":
    main()
