# Roster gesture sets (staging, not wired)

Animated gesture sets for the four roster looks from roster sheet v2 (commit `585f3de`, branch
`feature/companions-roster`): Maya, Juno, Kai and Rowan. **Staging only.** Ko hasn't approved roster sheet v2, so
nothing here is wired into the app. The shipped Maya sprites (`avatar/src/main/assets/sprites/`,
`avatar_sprites.json`) are unchanged. Juno, Kai and Rowan are placeholder names and still can't be picked (PR #241).

- Files: `design/roster-gestures/<id>/<gesture>.webp` (animated WebP with alpha, 128x192, 12 fps, looping, in LFS)
  plus `manifest.json` (frames, bytes, status).
- Gestures: idle, talk, wave, think, celebrate, asking, concerned.
- Made by `design/scripts/make_roster_gestures.py` (Python + Pillow). Every pixel is drawn in code from vector shapes
  (ellipses, polygons, stroked limbs on 2-bone IK, 4x supersampled). There is no image input, no GenerateImage output,
  no fonts and no Lillith/DemonOS material. Rebuild: `python3 design/scripts/make_roster_gestures.py`. The output is deterministic.
- Preview (not committed): `python3 design/scripts/make_roster_gestures.py --preview roster-gestures-preview.png`

| Character | Frames per gesture | Set size |
|---|---|---|
| Maya | 12 | 322,586 B (315.0 KiB) |
| Juno | 14 | 332,828 B (325.0 KiB) |
| Kai | 10 | 266,780 B (260.5 KiB) |
| Rowan | 14 | 256,700 B (250.7 KiB) |

Each character has a note on the motion choices and their sources: [maya](maya.md), [juno](juno.md), [kai](kai.md), [rowan](rowan.md).

## Shared sources

- Ekman, P. & Friesen, W. V. (1969). The repertoire of nonverbal behavior: Categories, origins, usage, and coding.
  *Semiotica* 1(1), 49–98. https://doi.org/10.1515/semi.1969.1.1.49. Source for the gesture classes: emblems (wave),
  illustrators (talk beats), affect displays (celebrate, concerned) and adaptors (think: hand to chin).
- McNeill, D. (1992). *Hand and Mind: What Gestures Reveal about Thought*. University of Chicago Press.
  ISBN 978-0-226-56132-0. Talk uses small beat gestures timed to the speech rhythm.
- Kendon, A. (2004). *Gesture: Visible Action as Utterance*. Cambridge University Press.
  https://doi.org/10.1017/CBO9780511807572. Source for the preparation, stroke, hold and retraction phases used for wave and asking.
- Thomas, F. & Johnston, O. (1981). *Disney Animation: The Illusion of Life*. Abbeville Press. ISBN 0-89659-233-2.
  Applied here: squash and stretch, anticipation, slow in/out (cosine easing), overshoot and follow-through.
- Lasseter, J. (1987). Principles of traditional animation applied to 3D computer animation. *ACM SIGGRAPH Computer
  Graphics* 21(4), 35–44. https://doi.org/10.1145/37402.37407. Timing and personality: the same action is
  timed differently per character.
- Pollick, F. E., Paterson, H. M., Bruderlin, A. & Sanford, A. J. (2001). Perceiving affect from arm movement.
  *Cognition* 82(2), B51–B61. https://doi.org/10.1016/S0010-0277(01)00147-0. Faster, larger arm movements read as
  more energetic or excited, and slower, smaller ones as calmer. This is the basis for the per-character speed and amplitude.
- Wallbott, H. G. (1998). Bodily expression of emotion. *European Journal of Social Psychology* 28(6), 879–896.
  https://doi.org/10.1002/(SICI)1099-0992(1998110)28:6<879::AID-EJSP901>3.0.CO;2-W. Joy goes with raised, expansive arms
  (celebrate); worry goes with a drawn-in posture and self-touching hands (concerned).
- Montepare, J. M. & Zebrowitz-McArthur, L. (1988). Impressions of people created by age-related qualities of their
  gaits. *Journal of Personality and Social Psychology* 55(4), 547–556. https://doi.org/10.1037/0022-3514.55.4.547.
  More bounce and sway reads as younger. Bounce is therefore capped for everyone and lowest for the two mid-30s characters.
- Johansson, G. (1973). Visual perception of biological motion and a model for its analysis. *Perception &
  Psychophysics* 14(2), 201–211. https://doi.org/10.3758/BF03212378. Viewers read motion style even from
  sparse figures, so motion has to fit the character on its own, not just the drawing.
- Kozlowski, L. T. & Cutting, J. E. (1977). Recognizing the sex of a walker from a dynamic point-light display.
  *Perception & Psychophysics* 21(6), 575–580. https://doi.org/10.3758/BF03198740. Shoulder-to-hip proportion
  cues; the men are drawn with wider shoulders relative to the hips.

All DOIs were resolved through Crossref, and the ISBNs were checked on Open Library, on 2026-10-31.
