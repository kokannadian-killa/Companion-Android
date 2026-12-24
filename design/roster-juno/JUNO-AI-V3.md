# Juno AI-made v3 layered stills (staged, not shipping)

WIP. The layered stills and the script are committed. The review preview for Companion Lead is not finished: the first layout had overlapping labels, and the revised layout was not rendered before the wrap-up. Nothing here is wired into the app.

Rebuild: `python3 design/scripts/make_juno_ai_v3.py` writes the files below. Add `--preview PATH` to draw the review sheet; the sheet v2 image is read from `JUNO_SHEET_V2` (default `design/previews/roster-preview-v2.png`, which is not in this branch).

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

Estimated, from an earlier scratch version of the glow mockup, not re-measured on this script:

- Good glow (soft, round): about 23 px above, 19 px left, 18 px right, 27 px below the frame.
- Dark glow (taller, pointed): about 44 px above, 4 px each side, 40 px below.

The 240x336 canvas (24 px each side, 48 px above, 32 px below) covers the horns, the halo and these estimated glows.

## Range cue (proposal, not decided)

A small badge with a text label: half-disc for Neutral, crescent for Dark, sun for Good. Badges work with horns and halo off, read in greyscale, and stay steady. The neutral gift look is not decided; neutral is shown with no horns, halo or glow.
