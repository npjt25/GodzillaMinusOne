# Minus Zero's dorsal fins (0.2.0, second round)

Made by `tools/make_minus_zero_dorsals.py`, from his model and textures as they were (kept in
`backups/models-0.2.0-minus-zero/`: `make_minus_zero.py`'s, with the owner's Blockbench edits over it). These are
offline renders of the actual files (`tools/render_preview.py`), not game screenshots.

| Image | What it shows |
|---|---|
| 01 | Minus Zero before and after, side on |
| 02 | Minus One and the new Minus Zero, side on |
| 03 | The same two as black silhouettes |
| 04, 05 | From behind, and three-quarters behind |
| 06, 07, 08 | His upper, middle and lower back up close, before and after |
| 09, 10 | His whole tail, and the middle of it |
| 11 | His tail crown, before and after |
| 12 | The ends of Minus One's and Minus Zero's tails |
| 13 | His fins at rest |
| 14 | His fins lit (his charge glow texture added offline) |
| 15 | His charge pose (9 s into it), lit |
| 16 | Lit from behind, as in his underwater display |
| 17 | His tail swipe, 3 s in |
| 18 | His whole body |

**What changed:**
- **The plate bones keep their names, parents, pivots and rotations.** Only their cubes are new: 1025 of them on 31
  bones (the crown's lateral points on T22_side, the plates either side of it before, so they light with his side
  rows in his second charge), against 870 cubes before. So every animation, his charge's plate-by-plate glow, his tail strike and his
  underwater display work as they did, and each tail formation moves with its tail segment.
- **Each formation:** a broad armoured root, a central spike tapering in steps to a point, three to five branches
  forward and back, and small points at the junctions. The pairs either side of the middle row are their own, lower
  formations; the flanking rows on his tail (the `_side` bones) are 55% of the middle one beside them and lean out.
- **Heights (model units):** his upper back is 55, up from Minus One's 36. The middle of his back is 50, and his lower
  back 37. Down his tail they go from 30 to 13.
- **The crown:** three prongs on one shared foundation near the end of his tail, with the rounded tail tip left beyond
  it:
  - one reaching back along the tail (28 degrees up from it);
  - the tallest (62 degrees, 26 units);
  - one nearly upright (85 degrees).
- **Textures:** three swatches, painted where his sheets had room (per-face UVs): near-black roots, dark graphite
  middles with a cold blue-grey cast and vertical ridges, and paler graphite points. The same swatches glow in his
  charge sheet and are scorched in his corpse's.
- **Minus One:** his model and textures are unchanged (the model test checks).

**Not checked:**
- the fins and their glow in the game;
- how the formations clip against each other and his body through every animation (14 to 17 are offline poses).
