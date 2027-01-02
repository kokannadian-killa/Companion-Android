# Juno AI-made v3 layered stills (staged, not shipping)

The layered stills and review preview are complete and await Companion Lead's review. Nothing here is wired into the app.

Rebuild: `python3 design/scripts/make_juno_ai_v3.py` writes the files below. Add `--preview PATH` to draw the review sheet, or run `--preview-only PATH` to draw it from the existing layers without writing new layers. The sheet v2 image is read from `JUNO_SHEET_V2` (default `design/previews/roster-preview-v2.png`, which is not in this branch).

Review preview copy: `design/previews/juno-ai-v3-preview.png`.

## Files

- Base: `juno_ai_v3_stand_192x256.png` (feet y=250, centre x=96), `juno_ai_v3_stand_768x1024_master.png`, `juno_ai_v3_portrait_768w.png`.
- Overlay layers share one canvas, 240x336 at 1x and 960x1344 at 4x. The 192x256 frame sits at (24, 48). Files: `*_base.png`, `*_horn_left.png`, `*_horn_right.png`, `*_horns.png`, `*_halo.png`.
- Portrait layers share `juno_ai_v3_portrait_canvas_768x1324_*`: 768 wide, 300 px of top padding for horns and halo.
- The earlier code-drawn files (`juno_portrait_768*.png`, `juno_stand_*.png`, `juno_layers_canvas_208x272_*`, `juno_layers_canvas_832x1088_*`) are superseded and kept.

## Stacking

Back to front: glow (mockup), horn left, horn right, halo, then the base character. The base hair covers the horn roots, so no separate front-hair mask is needed. Horns drawn in front of the base show a flat root on the portrait.

## Measurements (192x256 frame coordinates, 1x)

Measured from the alpha of the committed layers (alpha > 8):

- Full-size horns: top is 27 px above the frame. They stay inside the frame at the sides (x about 70 to 121).
- Halo: top is 6 px above the frame. Inside the frame at the sides.
- Horn roots: viewer-left (84, 20), viewer-right (108, 20). Portrait canvas roots: (316.5, 416.5) and (466.5, 416.5).
- Horn scale about each root: 0.28 dark start, 0.64 halfway, 1.0 full dark.
- Halo opacity: 0.30 good start, 0.65 halfway, 1.0 full.

Glow mockups were measured with `glow_mock` from `design/scripts/make_juno_ai_v3.py`, rendered on a larger canvas so that no edge was clipped. Distances below are in 1x pixels outside the 192x256 frame; 0 means the glow stays inside that side. The first table includes every nonzero alpha pixel (alpha >= 1); the second uses the more visible threshold alpha >= 8.

All nonzero glow pixels (alpha >= 1):

| Glow mockup | Strength | Above | Left | Right | Below |
|---|---|---|---|---|---|
| Good | 0.35 | 23 | 18 | 19 | 27 |
| Good | 0.65 | 25 | 20 | 21 | 29 |
| Good | 1.00 | 26 | 22 | 22 | 31 |
| Dark | 0.35 | 43 | 4 | 5 | 41 |
| Dark | 0.65 | 46 | 6 | 7 | 43 |
| Dark | 1.00 | 48 | 7 | 8 | 44 |

More visible glow pixels (alpha >= 8), full strength:

| Glow mockup | Above | Left | Right | Below |
|---|---|---|---|---|
| Good | 15 | 10 | 11 | 19 |
| Dark | 34 | 0 | 0 | 33 |

The committed horn, halo and base layers remain on the 240x336 canvas (24 px each side, 48 px above, 32 px below; frame at (24, 48)). This holds the horns, the halo and the good glow. It cuts off the faint dark glow: up to 12 px below the canvas, and the dark glow reaches the canvas's top edge. The maximum alpha on the bottom edge is 11/255 at full strength.

The review preview therefore composites existing layers onto a temporary 240x360 canvas: 24 px left and right, 52 px above and 52 px below, with the 192x256 frame at (24, 52). Use at least this overlay window if the final glow includes these mockup extents, with 4x dimensions 960x1440 and the frame offset (96, 208). No existing layer was resized or regenerated, and no glow asset is committed. Final glow assets still need to be made and measured.

## Range cue (proposal, not decided)

A proposed UI badge: a dark symbol on a white rounded label, next to a short text label. Half-disc = Neutral, crescent = Dark, sun = Good. It is a separate UI element, normally placed below the character, and works with horns, halo and glow all off. The preview also shows a 36 px symbol inside exact 192x256 greyscale sprites. The contrast between the dark symbol and white background makes it readable in greyscale. It is steady and does not flash. Neutral is shown with no horns, halo or glow. The neutral gift look remains undecided and is not depicted.
