# King Ghidorah's faces (0.2.0, second round)

The images that have two pictures show the old faces on the left and the new on the right, from the same camera,
light and pose. These are offline renders of the actual model files (`tools/render_preview.py`), not game
screenshots.

| Image | What it shows |
|---|---|
| 01 | All three heads from the front |
| 02, 03, 04 | The middle, left and right heads up close |
| 05, 06 | Three-quarter views (new only) |
| 07, 08 | Left and right profiles (new only) |
| 09, 10 | From below and from above (new only) |
| 11 | His mouth closed |
| 12 | His mouth wide open, in Roar 2 at 2.6 s |
| 13, 14 | His eyes with their glow texture added, and without |
| 15 | Roar 2 at full stretch (2.3 s), from in front |

**What changed, on all three heads (`tools/make_ghidorah.py`, `head()`):**
- **Eyes:** set high, either side of the bridge of the nose, looking 10 degrees out instead of 28. They're a quarter
  wider and a fifth taller, with slit pupils a little toward the nose and heavy upper lids sloping down toward it.
- **Brows:** they come down in a V to the bridge of the nose, rising some 23 degrees out over each eye, with small
  points along their edges.
- **Horns:** the great horns are swept out as well as back, and a fifth longer, so they reach out past his skull.
  The others are turned out too.
- **Chin:** a thick, pointed central spike under the front of the jaw, smaller ones round it, and more along the
  jaw's sides. They're on the jaw bone, so they open with it.
- **Cheeks:** on each side, three big spikes swept out (35-55 degrees), back and down, seven middling ones and ten
  small pointed scales, from under the eye back to the jaw's hinge.

Everything else on him (neck lengths, head size, snout, teeth, body, wings, legs, tails, bone names) is as it was.
He has 2957 cubes, up from 2558.

**Not checked:**
- the faces under the game's own lighting and with shaders;
- the eyes' glow in the game (13 adds the glow texture offline);
- the faces in every animation. Idle, Roar 1 and Roar 2 were rendered; the others weren't.

## Third round: his old eyes back, Roar 2 roared upwards

At the owner's request the eyes from this face rework are gone. His eyes, their sockets and lids, the brows over
them, the bridge of his nose and the pupil are as they were before it: smaller, set further out on the skull and
turned 28 degrees outwards, under the original brows. The horns, chin spikes and layered cheek spikes from the rework
stay. (`tools/make_ghidorah.py`, regenerated; the transformation regenerated with it.)

In Roar 2 his three heads now roar upwards. Through the roar (from 2.05 s, jaws open, to 3.35 s) each skull's
snout is held 35 degrees above the horizontal, where the old clip had them about 60 degrees below it, at the ground.
Each head's pitch is solved on the posed skeleton (`roar2_post`), and the necks' own curls, turns and rolls are left
as they were. From 3.35 s the heads come down smoothly into his stance by 3.8 s.

Measured in the regenerated clip (snout angle above the horizontal: middle, right, left): 2.3 s 35.1/35.0/35.0,
2.8 s 35.0/34.9/35.1, 3.35 s 34.6/34.7/34.6, 3.8 s -24.0/-24.0/-24.0 (his stance).

- 11: three-quarter view, the previous eyes (left) and his eyes now (right).
- 12: from the front, the same.
- 13: Roar 2 at 2.8 s from the side, before (heads at the ground) and now (heads up).

**Not checked:** the eyes and the raised roar in the game itself (these are offline renders).
