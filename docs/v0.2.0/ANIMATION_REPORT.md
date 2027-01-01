# Bedrock → Forge animation report (0.2.0)

The reference is GojiDraw and Wan Mine's **Godzilla -0.0 Add-On v0.1.0** for Bedrock. Its animations are in
`Gojidraw_gmz_RP/animations/gojidraw_g_minus_zero.animation.json`, which has 42 clips, and its model in
`Gojidraw_gmz_RP/models/entity/gojidraw_g_minus_zero.geo.json`, which has 205 bones. Nothing from the add-on is
packaged in the mod. Its animations are read, posed on its own skeleton, and the movement is measured and put onto
this mod's own Godzilla skeleton by `tools/retarget_bedrock.py`. Minus One and Minus Zero share that skeleton.

The 0.1.0 animation files are kept in `backups/animations-0.1.0/` (`godzilla.animation.json`,
`godzilla_minus_zero.animation.json` and the old tail-whip paths).

## How it's carried over

1. **Posing the reference:** every frame (20 a second), the reference is posed on its own skeleton, with every clip its
   controller plays at once added together, as Bedrock does. For example, the tail swipe is `tail_swinng` with
   `tail_swing_g` on top, and a roar is `roarN` over its idle.
2. **Bone rotations:** each of our bones gets the change in world orientation of the reference bone it stands for
   (its rotation away from the reference's rest pose), applied on top of our own rest pose. That's turned back into a
   rotation in its parent's frame, and then into GeckoLib Euler angles kept continuous from frame to frame.
   - This keeps how much each part of him moves in the world (how far his hips turn, his chest leans, his head drops),
     even though the two skeletons are built differently.
   - For example, the reference's legs and tail are modelled hanging and turned into place, and ours aren't.
3. **Position:** his hip movement, and the reference's own bone translations, are scaled to his size. The scale is
   k = 0.242, the ratio of the two models' hip heights.
4. **Feet:** a planted foot is kept on the ground, easing on and off over 3 frames.
5. **The tail swipe's spin:** its whole-body turn (`Root3` in `tail_swing_g`: a full turn between 1.5 s and 4.5 s,
   about his right foot) is taken out of the animation. It's written as the entity's own turn, so the server turns him
   and his hitbox, with the path his tail joints take each tick for its blows (`tail_whip/*.json`). The left swipe is
   the mirror image of the right.
6. **Minus Zero's charge:** it's fitted to the timeline the game already runs his breath on, with the reference's
   phases stretched onto it. See the timing section below.

Interpolation: the reference uses `catmullrom`, `linear`, `pre/post` and constant keys. Ours is sampled every frame
(20 a second), linear between frames, so its easing is kept in the samples.

Re-running the tool on the add-on reproduces the committed animation files and tail paths byte for byte. This was
checked on 0.2.0, before `claw_up` was added.

## Bone mapping

Ours on the left, the reference's on the right. Where two reference bones are listed, their rotations are blended with
the weights shown.

| Region | Ours | Reference |
|---|---|---|
| Root | `Root` | `root` |
| Pelvis / lower torso | `Body` | `Body2` |
| Abdomen (between) | `Metalbody` | `Body2` 0.5 + `Body` 0.5 |
| Chest / upper torso | `Chest` | `Body` |
| Lower neck | `Neck` | `neck` |
| Upper neck | `neck2` | `neck2` |
| Head (upper jaw) | `Head` | `jaw2` |
| Lower jaw | `Jew` | `Jaw` |
| Right shoulder / upper arm | `Right_arm` | `arm` |
| Right forearm | `bone` | `elbow` |
| Right hand | `bone2` | `Hand` |
| Right fingers / thumb | `Finger` / `bone3` | `Finger5` / `Finger2` |
| Left shoulder / upper arm | `Left_arm` | `arm2` |
| Left forearm | `bone4` | `elbow2` |
| Left hand | `bone5` | `Hand2` |
| Left fingers / thumb | `Finger2` / `bone6` | `Finger16` / `Finger13` |
| Right thigh / shin / foot | `Leg` / `Leg_bone` / `Foot` | `leg_2` / `knee2` / `foot2` |
| Left thigh / shin / foot | `Leg2` / `Leg_bone2` / `Foot2` | `leg_1` / `knee` / `foot` |
| Tail 1 (base) | `bone11` | `tail` 0.66 + `tail2` 0.34 |
| Tail 2 | `bone13` | `tail2` 0.24 + `tail3` 0.76 |
| Tail 3 | `bone14` | `tail4` 0.91 + `tail5` 0.09 |
| Tail 4 | `bone16` | `tail5` 0.5 + `tail6` 0.5 |
| Tail 5 | `bone17` | `tail6` 0.3 + `tail7` 0.7 |
| Tail 6 (tip) | `bone18` | `tail7` 0.16 + `tail8` 0.84 |
| Dorsal plates | `T` … `T22` | not carried over: his own plate movement is kept, re-timed to light when the reference's glow stages light (below) |

**Tail:** the reference has 8 tail bones and ours has 6. Each of ours is matched by how far along the tail it sits.

**Translations carried over** (scaled by k):

- leg, knee and foot positions (`leg2`/`leg_2`, `knee2`, `foot2`/`Real_feet2`, and the left side's);
- the shoulders (`arm`, `arm2`);
- the head and jaw (`Head`, `jaw2`, `Jaw`);
- the upper neck (`neck2`).

**For `claw_up` only**, the fingertips are also matched to our claws:

| Ours | Reference |
|---|---|
| `o4` / `o5` / `o6` (right claws, top to bottom) | `Finger7` / `Finger10` / `Finger25` |
| `o7` (right thumb claw) | `Finger4` |
| `o` / `o2` / `o3` (left claws) | `Finger18` / `Finger21` / `Finger24` |
| `o8` (left thumb claw) | `Finger15` |

**Not carried over:** reference bones that have no bone in the map above. These include:

- its tongue, its gums (`left_gam`, `right_gam`) and throat (`left_throat`, `right_throat`);
- its side-of-neck and side-of-body flesh (`left_neck`, `Right_body2` …);
- its dorsal plates' own bones (`dorsal…`, `Back_dorsal`);
- its toes, and its fingers' middle and end joints (except in `claw_up`).

Its scale keys aren't carried over either: their effect on our plates and beam comes from our own charge.

## The requested animations, identified

All of these were found in the add-on. None were missing.

| Requested | Reference clip(s) | Ours | Models |
|---|---|---|---|
| Tail swipe | `tail_swinng` + `tail_swing_g` | `animation.gojira.tail_whip_left` / `_right` | Minus One, Minus Zero |
| Stomp 1 | `stomp` | `animation.gojira.stomp_1` | both |
| Stomp 2 | `stomp2` | `animation.gojira.stomp_2` | both |
| Scratch 1 | `attack1` (over `idle`) | `animation.gojira.scratch_1` | both |
| Scratch 2 | `attack2` (over `idle`) | `animation.gojira.scratch_2` | both |
| Claw-up | `claw_up` (over `idle`) | `animation.gojira.claw_up` | both (preview only: the add-on never plays it either) |
| Roar 1 | `roar2` (over `idle`) | `animation.gojira.roar_1` | Minus Zero |
| Roar 2 | `roar3` (over `idle2`) | `animation.gojira.roar_2` | Minus Zero |
| Roar 3 | `roar4` (over `idle2`) | `animation.gojira.roar_3` | Minus Zero |
| Atomic charge + firing | `heat_ray` + `heat_ray_st` | `animation.gojira.charge_zero` (his breath, with its second blast), `animation.gojira.charge_zero_full` (Full Power) | Minus Zero |

**Claw-up:** this is a held pose, not a movement. It's 1.96 s of one pose, looped, on 15 finger bones:

- the three long fingers raised about 50° at the knuckle;
- the lowest finger's tip curled 30°;
- the thumb moved about 7°.

No animation controller, entity file or script in the add-on plays it. Here it's laid over the idle for 6.25 s.

**Minus One's charge:** it keeps his own 0.1.0 charge (`animation.gojira.charge`). The request asked for the add-on's
charge on Minus Zero only.

## Durations

| Move | Reference | Ours |
|---|---|---|
| Tail swipe | `tail_swinng` 5.5 s (`tail_swing_g` 4.5 s within it) | 5.5 s (both models). The config can stretch it: `tailWhipMinusOneTicks` / `tailWhipMinusZeroTicks`. |
| Stomp 1 / 2 | 4.1667 s each | 4.1667 s each |
| Scratch 1 / 2 | 2.875 s each | 2.875 s each |
| Claw-up | 1.9583 s, looped | 6.25 s (one idle cycle, so it loops cleanly) |
| Roar 1 | 15.6667 s | 7 s: cut where the roar itself ends (`tools/trim_roars.py`) |
| Roar 2 | 17.625 s | 8.25 s, cut the same way |
| Roar 3 | 10.375 s | 8.25 s, cut the same way |
| Charge + fire | `heat_ray` 30.8333 s | `charge_zero` 31.6667 s; `charge_zero_full` 25.6667 s |

## Keyframes (from the files)

| Clip | Reference: bones, rotation / position / scale keys | Ours: bones, rotation / position / scale keys |
|---|---|---|
| Tail swipe | 34 + 11 bones; 298 + 48 / 49 + 16 / 0 | 23 bones; 995 / 47 / 0 (each side) |
| Stomp 1 | 31; 173 / 38 / 0 | 21; 466 / 43 / 0 |
| Stomp 2 | 32; 175 / 38 / 0 | 21; 467 / 43 / 0 |
| Scratch 1 | 22; 116 / 14 / 0 | 26; 442 / 12 / 0 |
| Scratch 2 | 22; 112 / 14 / 0 | 26; 441 / 12 / 0 |
| Claw-up | 15; 15 constant / 0 / 0 | 35 (with the idle and the claws) |
| Roar 1 | 26; 713 / 26 / 0 | 26; 1284 / 38 / 0 |
| Roar 2 | 58; 935 / 28 / 6 | 30; 1244 / 33 / 0 |
| Roar 3 | 39; 579 / 33 / 36 | 25; 759 / 76 / 0 |
| Charge (`charge_zero`) | 93 + 8; 911 + 426 / 269 / 34 | 62; 2862 / 544 / 210 (the scale keys are his plates and beam) |

The reference's clips each have their own idle layered under them; ours is baked into a single clip per move.

## Timing and events

| Move | Reference events | Ours |
|---|---|---|
| Tail swipe | Sounds at 0, 0.42 and 4.38 s. Particles at 0.67, 1.13, 2.71 and 4.42 s, and every 0.25 s from 1.88 to 4.0 s. | Played by the server (`entity.TailWhip`) at its phases: set (0.79 s), spin begins (1.5 s), full speed (2.25 s), spin done (4.5 s), recovered (5.5 s). It growls and shifts its weight at 0.05 s and grinds its foot round at 0.79 s. The whip sound's crack lands at 3.15 s. It finds its feet at about 4.65 s and 5.2 s. Dust comes up at its feet and along the tail's path while it sweeps. |
| Stomp 1 / 2 | Sound at 0. Dust at 1.625, 1.875 and 2.125 s. | The stomp sound at 1.55 s (its hit at the foot's landing). Ring and dust at 1.60 s at that foot. The blow lands at 1.6 s. |
| Scratch 1 / 2 | Sound at 0. Slash particles at 1.0 and 1.04 s. | Growl at 0. The blow lands at 1.0 s, as the claws cross in front of him. No slash-smear particle. |
| Roar 1 / 2 / 3 | Sounds at 0 and 1.17 s / 0 and 1.29 s / 0 and 1.58 s. Particles at 1.63 and 2.29 s / 1.5 and 2.63 s / 1.96 and 4.54 s. | The roar is sent by the server so it carries, at 1.15 s / 1.30 s / 1.60 s (`GodzillaMinusZeroEntity.ROAR_SOUND_AT`). A ring at the jaw at 1.75 s / 1.75 s / 2.25 s. |
| Charge + fire | Inhale at 17.75 s, beam at 22.25 s, beam done at 26.0 s, end at 30.83 s. 20 glow stages, tail tip to neck, at 0.5–16.04 s. | Our game timeline: inhale at 9.9 s, beam at 14.92 s, single beam ends at 19.17 s (Full Power). With the second blast: second charge at 20.32 s, second blast at 20.92 s, beam ends at 25.17 s. The reference's phases are stretched onto this. Each plate lights at its stage's time scaled to 9.9 s (0.32 s at the tail tip to 8.57 s at the neck), with a crackle as each row lights. |

## Godzilla Minus One's breath out of the sea

`animation.godzilla.sea_breath` (447 ticks) and `sea_breath/motion.json`, both by `tools/make_sea_breath.py`, by hand after the owner's film
(nothing of the film is in the repository). By the tick:

| Ticks | What he does |
|---|---|
| 0–46 | Swims low, his jaw under, his plates out |
| 46–200 | His plates out one by one, T22 (the tip of his tail) at 46 to his neck at 200 |
| 232–270 | His hips down and his torso up; his head last |
| 270–295 | Curls over: snout down, shoulders above his skull |
| 295–310 | Throat and mouth alight, his neck straightening |
| 310–322 | Thrown back (furthest at 316), then forward; his plates slam home; the beam at 322 |
| 322–367 | Fires, leaning into it, shaking |
| 372 | The blast, where the beam struck |
| 367–447 | Sinks back to his swimming |

The server works out the same pose from the same files (`entity/SeaBreath.java`), so his beam leaves the mouth that's drawn.
`python3 tools/make_sea_breath.py --sheet out.png 120 252 290 316 322` draws him at any ticks.

## Comparison sheets

`docs/v0.2.0/animations/`:

- **`<move>_<model>_<view>.webp`:** for each move and model, the reference (top row) and ours (bottom row) at 0%, 10%
  … 100% of the clip, from the front three-quarter and left views. These are offline renders from the actual files,
  not game screenshots, and the reference is drawn with its own texture. They show the bones' movement only: the
  plates' glow during the charge isn't drawn. `python3 tools/retarget_bedrock.py <RP folder> --preview <folder>`
  renders them again, with rear three-quarter and high views as well.
- **`claw_up_hands.webp`:** close-ups of the right hand, reference and ours, idle and with claw_up, from three angles.

## Known differences and limits

- **Legs in the tail swipe:** in five of its frames a leg is at full stretch, so the foot can't quite reach where the
  reference's goes.
- **Hands:** our hands have a single finger block with three claws and a thumb, against the reference's four
  three-jointed fingers. Scratches and claw-up are therefore coarser than the reference.
- **Roars:** the reference also moves its tongue, gums, throat and neck flesh in its roars. Those bones aren't
  carried over (see above).
- **Not checked in the game:** these were compared offline only. Feet sliding during the swipe's turn, sound sync over a
  server's latency, and the blend in and out of each move still need checking by eye in the game.
