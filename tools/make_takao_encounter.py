#!/usr/bin/env python3
"""
Godzilla Minus One and the Takao: the whole of their battle (98 s, after the owner's reference film), as one movement of his
and hers, written out as

  * his clips, animation.godzilla.takao_*, into godzilla.animation.json (its other clips untouched);
  * takao_encounter/motion.json: the phases, what strikes when, and, tick by tick, how high he is, how far from her side,
    and how she rolls, sinks, is shoved over and pitches under him. Read by the server and by every client
    (entity/TakaoEncounterScript), so that all of them have his hands on her deck where they're drawn.

    python3 tools/make_takao_encounter.py                       write them
    python3 tools/make_takao_encounter.py --sheet out.png t...  look at him (and her) at these seconds
    python3 tools/make_takao_encounter.py --measure             where his parts are, second by second

He's animated as if she were on his right as she opens fire, and as if he then boarded her from starboard: the other way
round, all of it is mirrored (his right for his left) in the game.

Places in his own space here: to his right, up, ahead, in blocks; the water's at 0; his hips (his model's Root) are at
HIP(t) above it. Hers: to starboard, up from her waterline, forward, as entity/TakaoPose has them.
"""
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp                                             # noqa: E402
from make_emily_chase_animations import Curve, SWIM_TAIL                # noqa: E402
from make_minus_zero_fight import Pose, TAIL, bake, window              # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'godzillaminusone')
ANIMATIONS = os.path.join(ASSETS, 'animations', 'entity', 'godzilla.animation.json')
GEO = os.path.join(ASSETS, 'geo', 'entity', 'godzilla.geo.json')
SKIN = os.path.join(ASSETS, 'textures', 'entity', 'godzilla.png')
SHIP = os.path.join(ASSETS, 'geo', 'entity', 'takao.geo.json')
DATA = os.path.join(ASSETS, 'takao_encounter')
PRE = 'animation.godzilla.takao_'
TAU = 2.0 * math.pi
UNIT = 7.83 / 16.0          # blocks a model unit, him at his size
HIPS = 39.0                 # his Root's pivot, units up from his feet
END = 93.0

# phase: when it begins (ticks after his jaw's whole again)
PHASES = [('EMERGING', 0), ('INTERRUPTED_ROAR', 120), ('TAKAO_BOMBARDMENT', 250), ('FORCED_SUBMERGE', 420), ('UNDERWATER_APPROACH', 580),
          ('BREACHING', 760), ('GRABBING_SHIP', 782), ('BOARDING_ROAR', 790), ('BRIDGE_DESTRUCTION', 880), ('POINT_BLANK_BOMBARDMENT', 980),
          ('FALLING_BACKWARD', 1120), ('UNDERWATER_ATOMIC_CHARGE', 1260), ('UNDERWATER_ATOMIC_FIRE', 1340), ('TAKAO_DESTRUCTION', 1350),
          ('SMOKE_AFTERMATH', 1460), ('CHARRED_EMERGENCE', 1540), ('FINAL_ROAR', 1620), ('RETREAT', 1780), ('COMPLETE', 1860)]

# what strikes when: (tick, what, which of her turrets fires it, which of its barrels, where: to his right, up, ahead of the place, blocks)
SHOTS = [(214, 'neck', 1, 0, (0, 0, 0)),
         (326, 'shoulder', 0, -1, (0, 0, 0)), (329, 'shoulder', 0, 1, (1.0, 1.5, 0)), (333, 'water', 2, -1, (19, 0, 7)), (336, 'water', 2, 1, (13, 0, -12)),
         (360, 'chest', 1, -1, (0, 1.0, 0)), (363, 'chest', 1, 1, (-2.0, -1.0, 0)), (365, 'water', 3, -1, (21, 0, 2)),
         (380, 'water', 3, 1, (14, 0, 12)), (383, 'water', 4, -1, (18, 0, -9)), (386, 'water', 4, 1, (-13, 0, 10)),
         (400, 'torso', 0, -1, (0, 0, 0)), (403, 'shoulder', 0, 1, (0, 0, 0)),
         (420, 'water', 2, -1, (12, 0, 5)), (424, 'water', 2, 1, (9, 0, -8)), (428, 'water', 1, -1, (-10, 0, 7)), (433, 'water', 1, 1, (13, 0, 0)),
         (600, 'water', 3, -1, (15, 0, 9)), (606, 'water', 3, 1, (-13, 0, 14)), (618, 'water', 4, -1, (-16, 0, -4)), (626, 'water', 4, 1, (13, 0, 5)),
         (634, 'water', 3, -1, (12, 0, -6)), (642, 'water', 3, 1, (-14, 0, 6)),
         (1080, 'face', 2, -1, (0, 0, 0)), (1081, 'throat', 2, 1, (0, 0, 0)), (1082, 'face', 1, -1, (0.8, 1, 0)), (1083, 'throat', 1, 1, (0, 1, 0)),
         (1084, 'chest', 0, -1, (1, 2, 0)), (1085, 'face', 0, 1, (0, -1, 0)), (1086, 'throat', 3, -1, (-1, 0, 0)), (1087, 'face', 3, 1, (0, 0, 0))]


def hit(t, at, up=0.09, hold=0.10, down=1.1):
    """A blow landing at {@code at} s: thrown all the way in {@code up} s, coming back a little past where it was, then still."""
    x = t - at
    if x <= 0.0:
        return 0.0
    if x < up:
        return math.sin(x / up * math.pi / 2.0)
    x -= up
    if x < hold:
        return 1.0
    x = (x - hold) / down
    return math.exp(-3.2 * x) * math.cos(2.6 * x)


def ease(t, a, b):
    x = min(max((t - a) / (b - a), 0.0), 1.0)
    return x * x * (3.0 - 2.0 * x)


# ------------------------------------------------------------------ her

# leaning towards him as he hauls himself up on her (degrees), down in the water (blocks), shoved away from him (blocks), bow up (degrees)
ROLL = Curve((38.9, 0), (39.35, 7), (39.8, 12.5), (40.3, 11.5), (41.0, 16.5), (41.8, 21), (42.6, 19.5), (44.0, 20.0), (46.35, 18.5), (46.75, 25), (47.4, 21), (48.1, 23.5),
             (49.5, 22), (52.0, 22.5), (54.05, 23), (54.5, 19), (55.4, 14), (56.6, 3), (57.7, -8.5), (59.0, 4.8), (60.3, -2.8), (61.6, 2.4), (63.0, 0.6), (65.0, 1.6), (67.5, 1.2))
DIP = Curve((38.9, 0), (39.8, 1.6), (41.0, 2.4), (42.5, 3.0), (44.0, 3.0), (46.4, 3.0), (46.8, 4.0), (47.8, 3.2), (54.0, 3.4), (55.5, 2.2), (57.0, 0.2), (58.0, -0.5), (59.2, 0.8),
            (61.0, 0.7), (67.0, 1.0), (67.5, 0.4))
SHOVE = Curve((39.1, 0), (39.8, 2.6), (41.0, 4.0), (43.0, 4.4), (46.4, 4.4), (47.0, 5.0), (55.0, 4.8), (58.0, 5.0), (67.5, 5.0))
BOW = Curve((39.1, 0), (39.8, -0.8), (41.5, 0.3), (46.4, 0.2), (46.8, -1.2), (47.8, 0.4), (54.0, 0.2), (54.4, 0.9), (56.5, 0.4), (57.8, 1.6), (59.6, -0.4), (61.5, 0.5),
            (67.5, 0.4))
# how fast she's going, of the speed she comes at
WAY = Curve((0, 1), (11.0, 1), (20.0, 0.4), (28.0, 0.3), (38.9, 0.3), (39.6, 0.12), (41.5, 0.06), (44.0, 0.03), (51.0, 0.0), (67.5, 0.0))
# where on her he boards: how far forward of her middle his hips are
ALONG = 13.0
# his hips from her middle line, on the side he boards her from (blocks)
OUT = Curve((37.0, 50), (38.0, 35.0), (38.5, 31.0), (39.1, 28.0), (39.6, 25.5), (41.0, 26.0), (44.0, 26.0), (46.2, 27.0), (46.7, 23.0), (49.0, 23.0), (52.0, 22.0), (54.0, 21.0),
            (54.35, 23.5), (55.2, 27), (56.5, 33), (58.0, 38), (59.6, 37), (61.5, 24), (64.0, -4), (66.0, -15.5), (67.0, -17.0), (END, -17.0))


def on_her(t, side, up, fore):
    """A place on her (to starboard, up, forward), in his space: (to his right, up from the water, ahead of his hips)."""
    r, p = math.radians(ROLL(t)), math.radians(BOW(t))
    s = side * math.cos(r) + up * math.sin(r)
    u = up * math.cos(r) - side * math.sin(r)
    y = u * math.cos(p) + fore * math.sin(p)
    f = fore * math.cos(p) - u * math.sin(p)
    return np.array([f - ALONG, y - DIP(t), OUT(t) - s + SHOVE(t) - SHOVE(43.0)])


# ------------------------------------------------------------------ him

# his hips above the water (blocks), and how far over his body is (0 upright, 67 level on the water, below 0 on his back)
HIP = Curve((0, -5.4), (1.2, -4.6), (2.2, -5.2), (3.2, -7.4), (4.4, -7.0), (5.6, -4.4), (6.2, -4.2), (9.0, -4.6), (10.0, -3.6), (10.7, -3.2), (11.0, -4.2), (12.2, -5.6),
            (16.3, -5.4), (16.6, -6.6), (17.8, -6.4), (18.0, -6.4), (18.35, -7.8), (19.6, -7.6), (20.0, -7.8), (20.4, -10.0), (21.0, -12.0), (21.8, -16.5), (22.6, -22.5),
            (23.4, -26), (25.0, -27), (27.0, -20), (28.3, -9.5), (29.0, -6.0), (30.0, -5.0), (31.4, -5.2), (32.2, -7.5), (33.4, -15), (35.0, -17), (36.6, -18), (37.4, -17),
            (38.0, -11), (38.4, -2.5), (38.8, 5.5), (39.2, 9.2), (39.6, 10.2), (40.2, 9.0), (41.2, 8.2), (42.5, 8.4), (44.0, 7.4), (45.8, 9.4), (46.3, 9.0), (46.65, 6.0),
            (47.4, 5.6), (49.0, 6.2), (52.0, 6.0), (54.0, 5.6), (54.3, 7.0), (55.0, 7.6), (55.8, 6.0), (57.0, 0.5), (58.2, -6.5), (60.0, -12.5), (62.0, -18), (64.0, -21),
            (66.0, -21), (67.0, -20.5), (68.0, -24), (71.0, -34), (74.0, -34), (76.0, -27), (77.0, -21.5), (78.0, -17.5), (79.0, -14.5), (80.0, -10.0), (81.0, -6.4), (82.5, -4.6),
            (84.5, -3.6), (86.5, -3.8), (88.5, -5.4), (89.6, -6.0), (90.6, -6.6), (91.6, -9.0), (END, -13.5))
LEAN = Curve((0, 64), (1.2, 58), (2.4, 48), (3.4, 34), (4.6, 17), (5.8, 7), (7.0, 4), (9.0, 6), (10.1, -3), (10.7, -5), (11.1, 1), (13.0, 4), (15.5, 3), (18.0, 2), (18.3, -8),
             (19.5, -4), (20.0, -4), (20.3, -14), (21.2, -17), (22.2, -24), (23.4, -20), (25.0, 10), (27.0, 50), (28.6, 66), (32.0, 67), (33.0, 74), (34.4, 67), (36.6, 62),
             (37.4, 46), (38.0, 22), (38.5, 6), (39.0, 6), (39.35, 10), (39.9, 8), (40.6, 7), (42.5, 5), (44.0, 10), (45.6, 5), (46.2, 12), (46.65, 36), (47.6, 38), (49.0, 34),
             (52.0, 36), (54.0, 38), (54.25, 20), (55.0, 2), (56.0, -14), (57.4, -36), (59.0, -56), (61.0, -70), (64.0, -78), (67.5, -80), (69.0, -70), (72.0, -30), (74.5, -6),
             (76.0, 8), (78.0, 13), (80.0, 10), (82.0, 2), (84.0, -4), (86.5, -2), (88.4, 5), (89.8, 12), (91.2, 34), (92.4, 56), (END, 62))
# his chest over his hips: thrown out (-), hunched (+)
CHEST = Curve((0, 0), (3, -4), (5.5, 2), (7.5, 5), (9.0, 7), (10.1, -8), (10.7, -10), (11.3, 0), (13, 4), (17, 4), (22, -4), (25, 0), (29, -2), (36.5, -3), (37.8, -10),
              (38.8, -10), (39.3, -2), (39.95, -9), (43.5, -8), (44.5, 6), (45.8, -8), (46.2, 0), (46.65, 13), (49.0, 12), (54.0, 13), (54.3, -10), (56.0, -12), (59.0, -8),
              (63.0, 0), (67.0, -6), (70.0, 0), (76.0, 10), (80.5, 11), (82.2, 0), (84.0, -11), (87.0, -9), (89.0, 9), (90.5, 10), (END, 2))
# his neck up (-) or down (+), drawn out ahead (units), his head up (-) or down (+)
NECK = Curve((0, -12), (1.6, -16), (3.4, -12), (5.6, -4), (7.0, 2), (9.0, 8), (10.1, -16), (10.7, -20), (11.2, -4), (13, 4), (17.9, 3), (21.0, -8), (23, -14), (28, -12), (36, -13),
             (37.6, -20), (38.8, -12), (39.3, -5), (39.95, -20), (43.4, -19), (44.4, 4), (45.5, 14), (46.2, 6), (46.7, 10), (49.0, 12), (52.0, 9), (54.0, 10), (54.2, -28),
             (55.2, -30), (57.0, -22), (61.0, -8), (64.0, 4), (66.5, 6), (67.6, 6), (71.0, 0), (76.0, 18), (79.5, 17), (81.0, 8), (82.6, -16), (84.0, -24), (87.0, -20), (88.6, 2),
             (89.4, 14), (91.0, 8), (END, -10))
NECK2 = Curve((0, 0), (3.4, -6), (6, -2), (9.0, 5), (10.1, -8), (10.7, -10), (11.2, 0), (20, 0), (23, -6), (36, -5), (38.6, -6), (39.25, 3), (39.95, -11), (43.4, -10), (45.5, 8),
              (49.0, 8), (54.0, 5), (54.2, -14), (56.0, -14), (61.0, -2), (66.5, 0), (71.0, 0), (76.0, 9), (81.0, 5), (82.8, -9), (87.0, -9), (89.4, 8), (END, 0))
REACH = Curve((0, 3), (3, 2), (5, 0), (7.4, 0), (8.9, 2.5), (10.2, 0.5), (12, 0), (24, 0), (29, 3), (36.6, 3), (38.6, 1.5), (40.0, -0.5), (44.5, 1), (49.0, 2), (53.9, 3),
              (54.3, 0), (65.0, 0), (76.0, 0), (81.0, 0), (89.0, 1), (END, 3))
HEAD = Curve((0, -42), (1.6, -36), (3.2, -26), (5.0, -14), (6.5, -9), (8.9, -10), (9.4, -14), (10.1, -34), (10.7, -40), (11.2, -20), (13, -14), (17.9, -13), (18.2, -30),
             (19.5, -14), (20.2, -32), (22, -38), (24, -30), (29, -38), (36.6, -38), (37.6, -34), (38.6, -26), (39.25, -16), (39.85, -40), (43.4, -38), (44.3, -10), (45.4, 14),
             (46.2, 6), (46.7, 2), (49.0, 6), (52.0, 0), (53.9, -14), (54.12, -52), (55.0, -50), (57.0, -36), (61.0, -18), (64.0, -2), (66.5, 4), (67.6, 2), (70.0, 0), (75.0, 14),
             (79.5, 12), (81.0, 2), (82.6, -30), (84.2, -46), (86.6, -44), (88.2, -20), (89.3, 6), (90.6, 2), (92.0, -24), (END, -36))
JAW = Curve((0, 0), (5.5, 0), (8.6, 3), (9.0, 5), (9.7, 24), (10.2, 44), (10.7, 47), (10.95, 33), (12.0, 20), (14.5, 10), (17.9, 8), (18.1, 30), (19.2, 12), (20.1, 34), (21.4, 26),
            (23.5, 8), (26, 0), (36.8, 0), (37.8, 16), (38.6, 30), (39.2, 22), (39.5, 30), (39.9, 50), (41.0, 52), (43.0, 50), (43.8, 30), (44.4, 12), (45.8, 6), (46.3, 20),
            (47.2, 14), (49.0, 8), (52.0, 10), (53.7, 20), (54.05, 24), (54.18, 56), (55.4, 50), (57.4, 34), (60.0, 18), (63.0, 6), (65.5, 6), (66.6, 30), (66.9, 50), (67.5, 54),
            (68.4, 20), (70.0, 4), (77.0, 5), (80.8, 7), (81.4, 14), (82.4, 44), (83.4, 55), (86.0, 54), (87.2, 44), (88.4, 24), (89.3, 8), (90.4, 2), (END, 0))
# arms: ahead of him and up (-) or back (+); out from his sides; bent (his forearm: - straightened down, + folded up); his fingers spread (-) or closed (+)
ARM = Curve((0, 16), (2, 10), (4, -2), (6, -6), (9.0, -16), (10.1, -8), (10.7, -4), (11.4, -14), (14, -10), (18.0, -10), (18.3, -30), (19.4, -14), (20.2, -34), (22, -46),
            (24, -10), (27, 14), (36.6, 17), (37.8, -30), (38.5, -78), (39.2, -92), (55.0, -60), (56.0, -76), (58.0, -92), (60.6, -70), (63.0, -20), (67.0, -10), (67.6, -26),
            (71.0, -6), (77.0, 0), (81.0, -2), (82.6, -26), (85.0, -30), (87.0, -18), (88.0, -4), (90.0, -2), (92.0, 12), (END, 16))
WIDE = Curve((0, -6), (2, 2), (4, 12), (6, 12), (9.0, 20), (10.1, 24), (10.7, 24), (11.0, 44), (12.2, 24), (14, 16), (18.0, 16), (18.25, 48), (19.4, 26), (20.2, 56), (22, 60),
             (24, 16), (27, -4), (36.6, -6), (37.8, 12), (38.5, 26), (39.2, 14), (55.0, 34), (56.0, 58), (58.0, 66), (60.6, 40), (63.0, 30), (67.0, 34), (67.6, 48), (71.0, 14),
             (77.0, 6), (81.0, 10), (83.0, 50), (86.0, 54), (88.0, 18), (90.0, 6), (92.0, -4), (END, -6))
FORE = Curve((0, 26), (3, 12), (5, 0), (7.0, -4), (9.0, 14), (10.3, 2), (11.1, -14), (13, 2), (18.0, 4), (18.3, -22), (20, -4), (20.3, -28), (23, -14), (27, 26), (36.6, 28),
             (37.8, 0), (38.6, -26), (39.2, -10), (55.0, -24), (57.0, -34), (60.0, -10), (63.0, 0), (71.0, 8), (81.0, 8), (83.0, -10), (86.0, -8), (89.0, 8), (92.0, 24), (END, 26))
CLAWS = Curve((0, 10), (3, -8), (6, -14), (9.0, -4), (10.2, -20), (12, -6), (23, -10), (27, 10), (36.6, 10), (38, -26), (39.2, -18), (39.6, 16), (41.0, 28), (54.0, 24),
              (54.2, -26), (58.0, -22), (63.0, 0), (80.0, 4), (82.5, -18), (86.5, -20), (89.0, 4), (END, 10))
# legs: trailing behind him (+) or under him, a tread of the water; his tail: drawn down under him upright (0), out behind him level (1); how hard and fast it strokes
THIGH = Curve((0, 16), (3, 22), (5.8, 4), (11, 2), (20, -6), (24, 0), (28.5, 16), (36.6, 16), (38.3, 40), (39.4, 22), (41.5, 9), (44.0, 4), (46.6, 12), (54.0, 10), (56.0, -6),
              (60.0, -14), (67.0, -8), (75.0, 0), (81.0, 4), (89.0, 4), (92.0, 14), (END, 14))
SHIN = Curve((0, 8), (3, 16), (5.8, 10), (20, 14), (28.5, 8), (36.6, 8), (38.3, 30), (40, 26), (42.0, 20), (54.0, 22), (57.0, 26), (67.0, 24), (75.0, 14), (81.0, 10), (92.0, 8),
             (END, 8))
FOOT = Curve((0, 40), (3, 34), (5.8, 18), (20, 20), (28.5, 40), (37, 40), (39.4, 22), (54.0, 18), (67.0, 26), (75.0, 20), (81.0, 16), (92.0, 36), (END, 40))
LIFT = Curve((0, 1.0), (2.5, 0.85), (5.5, 0.30), (9, 0.18), (20, 0.12), (24, 0.3), (28.5, 1.0), (36.6, 0.95), (38.4, 0.25), (40, 0.34), (42.0, 0.28), (44.0, 0.24), (46.6, 0.5),
             (54.0, 0.5), (55.4, 0.15), (57.5, 0.45), (59.5, 0.95), (68.0, 1.0), (72.0, 0.6), (75.0, 0.3), (81.0, 0.25), (86.0, 0.12), (89.0, 0.3), (92.0, 0.95), (END, 1.0))
SWEEP = Curve((0, 5), (3, 6), (6, 3.5), (10, 3.5), (20, 4), (24, 4), (28.5, 7), (31, 8), (33, 11), (36.6, 13), (38.5, 8), (42.0, 4), (54.0, 4), (57.0, 7), (65.0, 3), (81.0, 3),
              (85.0, 4), (89.0, 5), (92.0, 10), (END, 8))
RATE = Curve((0, 0.5), (4, 0.3), (28, 0.4), (32, 0.55), (36, 0.85), (38.5, 0.6), (41, 0.3), (55.0, 0.35), (65.0, 0.2), (87.0, 0.22), (91.0, 0.5), (END, 0.5))
# (his ordinary swim has his Root 46 units down, its clip's own way of laying him in the water: so has this where it takes over from that and gives way to it)
DOWN = Curve((0, -46), (6, 0), (22, 0), (89.0, 0), (END, -46))

# his fist: his right (bow side) arm drawn back and up, then driven down through her
FIST = 46.55
_PHASE = [0.0]
_STEP = 0.01


def phase(t):
    if len(_PHASE) == 1:
        for i in range(int((END + 1.0) / _STEP)):
            _PHASE.append(_PHASE[-1] + RATE((i + 0.5) * _STEP) * _STEP)
    x = min(max(t, 0.0) / _STEP, len(_PHASE) - 2.0)
    i = int(x)
    return _PHASE[i] + (_PHASE[i + 1] - _PHASE[i]) * (x - i)


# where his hands are on her: (to starboard, up, forward), and how firmly (0: not at all) — his left, astern of him, holds on throughout
LEFT_HOLD = Curve((38.9, 0), (39.45, 1), (54.05, 1), (54.35, 0))
LEFT_AT = (Curve((39, 9.6), (46.3, 9.6), (46.7, 8.0), (END, 8.0)), Curve((39, 16.0), (39.8, 16.6), (41.0, 18.0), (46.3, 18.0), (46.7, 10.5), (END, 10.5)), Curve((39, 8.0), (END, 8.0)))
RIGHT_HOLD = Curve((38.9, 0), (39.45, 1), (44.3, 1), (45.0, 0.0), (46.2, 0.0), (46.5, 1), (54.05, 1), (54.35, 0))
RIGHT_AT = (Curve((39, 9.6), (44.5, 9.6), (46.2, 5.0), (46.55, 3.0), (48.4, 3.0), (49.4, 4.5), (50.2, 6.0), (52.0, 6.5), (54.0, 6.5)),
            Curve((39, 16.0), (39.8, 16.6), (41.0, 18.0), (44.5, 18.0), (46.2, 15.0), (46.55, 5.0), (48.0, 5.0), (49.2, 14.0), (50.2, 14.0), (51.4, 14.0), (52.2, 12.5), (54.0, 12.5)),
            Curve((39, 18.5), (44.5, 18.5), (46.2, 18.0), (46.55, 17.5), (48.2, 17.5), (49.4, 20.0), (50.4, 24.0), (51.4, 27.5), (52.2, 27.0), (54.0, 26.5)))
# ...drawn back over his shoulder before the blow: (upper arm, forearm)
COCK = Curve((44.3, 0), (45.2, 0.75), (45.95, 1), (46.2, 0.96), (46.5, 0))
CLOSED = Curve((44.6, 0), (45.4, 1), (49.0, 1), (49.8, 0))


def body(t):
    """His pose but for his arms' hold on her."""
    p = Pose()
    w = TAU * phase(t)
    sweep = SWEEP(t)
    # upright in the water he rides it, breathing
    float_ = 1.0 - ease(LEAN(t), 25.0, 55.0)
    b = math.sin(TAU * t / 3.4)
    # what's struck him: on the side of his neck (a), his right shoulder (s), his chest (c), and close by (n), thrown the way it threw him
    neck = -hit(t, 10.70, 0.28, 0.10, 1.5)               # (from his right: flung to his left)
    shoulder = hit(t, 16.30, 0.18, 0.06, 1.1) + 0.6 * hit(t, 16.45, 0.18) + 0.9 * hit(t, 20.15, 0.18, 0.06, 1.0)
    chest = hit(t, 18.0, 0.22, 0.06, 1.2) + 0.5 * hit(t, 18.15, 0.2) + 1.1 * hit(t, 20.0, 0.26, 0.06, 1.2)
    flinch = 0.8 * hit(t, 16.65, 0.12, 0.05, 0.8) + 0.8 * hit(t, 19.0, 0.12, 0.05, 0.8) + 0.6 * hit(t, 19.15) + 0.7 * hit(t, 21.0, 0.12)
    # his roars: shaking with it
    roar2 = window(t, 39.6, 40.1, 43.2, 44.0)
    roar3 = window(t, 82.0, 83.4, 86.6, 89.0)
    roar1 = window(t, 9.6, 10.2, 10.69, 10.7)
    shake = roar1 * 0.7 + roar2 + roar3
    trem = shake * math.sin(TAU * 7.3 * t) + 0.6 * shake * math.sin(TAU * 11.1 * t + 1.0)
    toss = roar2 * math.sin(TAU * 1.15 * (t - 40.0)) + 0.35 * roar3 * math.sin(TAU * 0.55 * (t - 82.0))
    tired = window(t, 76.0, 78.0, 81.0, 82.5) + window(t, 87.0, 88.6, 90.0, 91.5)
    heave = tired * math.sin(TAU * t / 1.7)
    # turned: to her as she fires (she's off to his right), away from her at the end
    look = -16.0 * window(t, 12.6, 14.0, 17.8, 20.5) - 26.0 * window(t, 48.2, 50.0, 53.95, 54.2)
    away = ease(t, 89.0, 92.4)
    side = window(t, 90.0, 91.4, 92.2, END)            # (leaning over sideways as he goes under)
    cock = COCK(t)
    blow = window(t, 46.2, FIST, 47.0, 48.4)
    sway = float_ * (0.8 * math.sin(TAU * t / 5.2) + 0.4 * math.sin(TAU * t / 3.1 + 1.0))

    p.pos('Root', 0.0, DOWN(t), 0.0)
    p.rot('Root', LEAN(t) + 0.6 * float_ * b - 5.0 * chest, 0.35 * sweep * math.sin(w + 0.7) * (1.0 - 0.7 * float_) + 5.0 * neck + 7.0 * shoulder,
          0.25 * sweep * math.sin(w + 0.4) * (1.0 - 0.7 * float_) + sway - 7.0 * neck + 4.0 * shoulder + 9.0 * side)
    p.rot('Metalbody', 0.45 * CHEST(t) - 5.0 * chest + 3.0 * flinch - 0.5 * heave, 6.0 * neck + 9.0 * shoulder - 0.3 * look + 9.0 * cock - 9.0 * blow, -5.0 * neck + 3.0 * shoulder)
    p.rot('Chest', 0.55 * CHEST(t) - 7.0 * chest + 4.0 * flinch - 1.2 * float_ * b - 1.6 * heave + 0.35 * trem,
          7.0 * neck + 12.0 * shoulder - 0.4 * look + 12.0 * cock - 12.0 * blow, -7.0 * neck + 5.0 * shoulder + 0.2 * trem)
    p.rot('Neck', NECK(t) - 12.0 * chest - 5.0 * flinch + 0.4 * trem - 0.8 * heave, 24.0 * neck + 7.0 * shoulder - 0.6 * look + 5.0 * toss - 5.0 * away, -17.0 * neck)
    p.pos('neck2', 0.0, 0.0, -REACH(t))
    p.rot('neck2', NECK2(t) - 7.0 * chest - 2.0 * flinch, 14.0 * neck - 0.4 * look + 3.0 * toss, -10.0 * neck)
    p.rot('Head', HEAD(t) - 12.0 * chest + 8.0 * flinch + 0.7 * trem - 1.0 * heave, 26.0 * neck + 9.0 * shoulder - 0.6 * look + 7.0 * toss - 8.0 * away, -20.0 * neck + 2.5 * toss + 0.5 * trem)
    p.rot('Jew', JAW(t) + 5.0 * chest + 1.2 * trem + 4.0 * shake * math.sin(TAU * 1.9 * t) + 2.0 * heave)
    # arms: hanging in the water, treading it; flung out by what hits him
    tread = 5.0 * float_ * math.sin(TAU * t / 2.9)
    flex = 14.0 * window(t, 6.4, 7.2, 8.6, 9.2) * math.sin(TAU * t / 1.15)
    wide = WIDE(t) + 16.0 * chest + 9.0 * flinch + 3.0 * b * float_
    p.arms((ARM(t) + tread - 10.0 * chest - 8.0 * flinch, 0.0, wide), (FORE(t) - 14.0 * chest - 0.5 * tread, 0.0, 0.0), (0.25 * ARM(t), 0.0, 0.0), CLAWS(t) + flex - 14.0 * chest)
    p.rot('Right_arm', -30.0 * shoulder + 12.0 * neck, 0.0, 26.0 * shoulder - 26.0 * neck)
    p.rot('Left_arm', 14.0 * neck, 0.0, 30.0 * neck)
    p.rot('Left_arm', -26.0 * side, 0.0, -34.0 * side)          # (a claw raised as he rolls under)
    kick = 0.32 * sweep * math.sin(w - 0.6) + 5.0 * float_ * math.sin(TAU * t / 3.3)
    p.rot('Leg', THIGH(t) + kick)
    p.rot('Leg2', THIGH(t) - kick)
    p.rot('Leg_bone', SHIN(t) + 0.6 * kick)
    p.rot('Leg_bone2', SHIN(t) - 0.6 * kick)
    p.rot('Foot', FOOT(t))
    p.rot('Foot2', FOOT(t))
    for i, bone in enumerate(TAIL):
        lift = LIFT(max(0.0, t - 0.06 * i))
        p.rot(bone, SWIM_TAIL[i] * lift - (6.0 if i < 4 else 3.0) * (1.0 - min(1.0, abs(lift))) * float_, sweep * (0.45 + 0.23 * i) * math.sin(w - 0.62 * i), 0.0)
    return p


# ------------------------------------------------------------------ his hands on her

_BONES, _TW, _TH = rp.load_geo(GEO)
_BY = {b['name']: b for b in _BONES}
ARMS = {'right': ('Right_arm', 'bone', 'bone2', 'Finger', 'bone3', 1.0), 'left': ('Left_arm', 'bone4', 'bone5', 'Finger2', 'bone6', -1.0)}
# the palm: the middle of a hand's knuckles, as the model has it (x the other way round from the file's)
PALM = {'right': np.array([13.0, 51.6, -26.6, 1.0]), 'left': np.array([-13.0, 51.6, -26.6, 1.0])}


def placed(p):
    return rp.bone_matrices(_BONES, p)


def in_his_space(v, t):
    """A model-space point (units, its x to his right) as (to his right, up from the water, ahead of his hips), blocks."""
    return np.array([v[0] * UNIT, (v[1] - HIPS) * UNIT - DOWN(t) * UNIT + HIP(t), -v[2] * UNIT])


def rise(t):
    """How far his model's origin is above the water (blocks)."""
    return HIP(t) - (HIPS + DOWN(t)) * UNIT


def palm(p, arm, t):
    return in_his_space(placed(p)[ARMS[arm][2]] @ PALM[arm], t)


def chain(p, arm):
    """What carries his shoulder, for solving the arm by itself."""
    return placed(p)['Chest']


def _local(b, r, m=(0.0, 0.0, 0.0)):
    b = _BY[b]
    px, py, pz = b['pivot']
    rx, ry, rz = b.get('rotation', [0, 0, 0])
    piv = np.array([-px, py, pz], float)
    R = rp.rot_matrix(math.radians(-(rx + r[0])), math.radians(-(ry + r[1])), math.radians(rz + r[2]))
    return rp.affine(t=np.array([-m[0], m[1], m[2]])) @ rp.affine(t=piv) @ rp.affine(R=R) @ rp.affine(t=-piv)


def hold(p, arm, target, t, guess):
    """The turns of his upper arm (x, y, z) and forearm (x) that put his palm at target, near {@code guess}."""
    from scipy.optimize import least_squares
    names = ARMS[arm]
    m = names[5]
    base = chain(p, arm)
    want = np.array(target)

    def miss(q):
        M = base @ _local(names[0], (q[0], m * q[1], m * q[2])) @ _local(names[1], (q[3], 0.0, 0.0)) @ _local(names[2], (q[4], 0.0, 0.0))
        off = in_his_space(M @ PALM[arm], t) - want
        return np.concatenate([off * 6.0, (q - guess) * np.array([0.03, 0.05, 0.05, 0.03, 0.12])])
    lo = np.array([-175.0, -50.0, -40.0, -70.0, -60.0])
    hi = np.array([70.0, 50.0, 100.0, 75.0, 60.0])
    s = least_squares(miss, np.clip(guess, lo + 0.1, hi - 0.1), bounds=(lo, hi))
    return s.x


_HELD = {}


def held():
    """Solved through from when he takes hold to when he lets go, each moment from the one before."""
    if _HELD:
        return _HELD
    guess = {'right': np.array([-80.0, 0.0, 10.0, -20.0, 0.0]), 'left': np.array([-80.0, 0.0, 10.0, -20.0, 0.0])}
    for i in range(int(38.8 * 20), int(54.5 * 20) + 1):
        t = i / 20.0
        p = body(t)
        for arm, at, firm in (('right', RIGHT_AT, RIGHT_HOLD), ('left', LEFT_AT, LEFT_HOLD)):
            if firm(t) <= 0.0:
                continue
            q = hold(p, arm, on_her(t, *(c(t) for c in at)), t, guess[arm])
            guess[arm] = q
            _HELD[arm, i] = q
    return _HELD


def motion(t):
    """His pose at t."""
    p = body(t)
    i = int(round(t * 20.0))
    cock = COCK(t)
    for arm, firm in (('right', RIGHT_HOLD(t)), ('left', LEFT_HOLD(t))):
        names = ARMS[arm]
        m = names[5]
        free = [p.get(names[0], {}).get('rotation', [0.0, 0.0, 0.0]), p.get(names[1], {}).get('rotation', [0.0, 0.0, 0.0]), p.get(names[2], {}).get('rotation', [0.0, 0.0, 0.0])]
        own = np.array([free[0][0], m * free[0][1], m * free[0][2], free[1][0], free[2][0]])
        if arm == 'right' and cock > 0.0:
            own = own * (1.0 - cock) + np.array([-118.0, 34.0, 52.0, 44.0, -10.0]) * cock
        if firm > 0.0:
            # (between two ticks, between their solutions)
            a, b = int(math.floor(t * 20.0 + 1e-6)), int(math.ceil(t * 20.0 - 1e-6))
            qs = [held().get((arm, k)) for k in (a, b)]
            qs = [q for q in qs if q is not None]
            if qs:
                q = qs[0] if len(qs) == 1 or a == b else qs[0] + (qs[1] - qs[0]) * (t * 20.0 - a)
                own = own + (q - own) * firm
        for bone, v in ((names[0], [own[0], m * own[1], m * own[2]]), (names[1], [own[3], free[1][1], free[1][2]]), (names[2], [own[4], free[2][1], free[2][2]])):
            p.setdefault(bone, {})['rotation'] = [float(x) for x in v]
    fist = CLOSED(t)
    if fist > 0.0:
        for bone, a in (('Finger', 62.0), ('bone3', 50.0), ('o4', 45.0), ('o5', 45.0), ('o6', 45.0), ('o7', 35.0)):
            now = p.get(bone, {}).get('rotation', [0.0, 0.0, 0.0])
            p.setdefault(bone, {})['rotation'] = [now[0] + (a - now[0]) * fist, now[1], now[2]]
    return p


# ------------------------------------------------------------------ writing it out

# his clips: the one movement, cut where one thing gives way to the next
CLIPS = [('emerge', 0.0), ('roar_start', 6.0), ('roar_interrupted', 10.7), ('neck_impact', 11.2), ('bombardment', 12.6), ('chest_impact', 18.0), ('forced_submerge', 19.6),
         ('underwater_approach', 25.0), ('breach', 37.2), ('grab_ship', 39.1), ('boarding_roar', 39.5), ('fist_windup', 44.0), ('fist_slam', 46.2), ('fist_withdraw', 47.0),
         ('point_blank_aim', 49.5), ('point_blank_hit', 54.0), ('release_ship', 54.6), ('fall_backward', 55.6), ('underwater_charge', 63.0), ('vertical_atomic_breath', 67.0),
         ('under_the_smoke', 68.0), ('charred_emerge', 76.0), ('final_roar', 81.0), ('exhausted_idle', 89.0), ('retreat', 90.0)]
# where on her: (to starboard, up, forward), him boarding from starboard
ANCHORS = {'boarding': (10.0, 6.0, ALONG), 'bridge': (0.0, 20.0, 13.0), 'fist': (3.0, 5.0, 17.5), 'chest': (9.5, 18.0, ALONG), 'deck': (4.5, 14.0, 20.0), 'keel': (0.0, -8.0, ALONG)}
# his skin struck: what a shell's meant for, by the bone that carries it (in the model's units, x to his left as the file has it)
STRUCK = {'hit_neck': ['Neck', -9.0, 70.0, -16.0], 'hit_shoulder': ['Right_arm', -13.0, 66.0, -14.0], 'hit_chest': ['Chest', -3.0, 58.0, -26.0], 'hit_torso': ['Metalbody', -4.0, 48.0, -24.0]}


def evaluate(times, values, t):
    """As entity/ModelPoses has a channel at t."""
    n = len(values)
    if t <= times[0]:
        return values[0]
    if t >= times[-1]:
        return values[-1]
    i = min(int(np.searchsorted(times, t, side='right')) - 1, n - 2)
    f = (t - times[i]) / (times[i + 1] - times[i])
    a, b = values[i], values[i + 1]
    before, after = values[i - 1] if i > 0 else a, values[i + 2] if i + 2 < n else b
    return 0.5 * (2.0 * a + (b - before) * f + (2.0 * before - 5.0 * a + 4.0 * b - after) * f * f + (3.0 * a - before - 3.0 * b + after) * f * f * f)


def clip(poses, a, b, slack=0.12):
    """The poses from tick a to tick b as a clip: each channel with no more keys than it needs to stay within slack of them."""
    n = b - a
    bones = {}
    for bone in sorted({k for p in poses[a:b + 1] for k in p}):
        out = {}
        for channel in ('rotation', 'position'):
            v = np.array([poses[i].get(bone, {}).get(channel, [0.0, 0.0, 0.0]) for i in range(a, b + 1)], float)
            if np.abs(v).max() < 5e-3:
                continue
            if np.abs(v - v[0]).max() < 5e-3:
                out[channel] = [round(float(x), 3) for x in v[0]]
                continue
            for step in (16, 8, 5, 4, 3, 2, 1):
                keys = sorted(set(range(0, n + 1, step)) | {n})
                if len(keys) > 2 and keys[-1] - keys[-2] < step / 2.0:
                    del keys[-2]
                times, values = np.array(keys, float), v[keys]
                if step == 1 or max(np.abs(evaluate(times, values, i) - v[i]).max() for i in range(n + 1)) < slack:
                    break
            out[channel] = {'%.4f' % (k / 20.0): {'post': [round(float(x), 2) for x in v[k]], 'lerp_mode': 'catmullrom'} for k in keys}
        if out:
            bones[bone] = out
    return {'loop': 'hold_on_last_frame', 'animation_length': round(n / 20.0, 4), 'bones': bones}


def main():
    import make_emily_chase_animations as chase
    held()
    ticks = int(END * 20)
    poses = [motion(i / 20.0) for i in range(ticks + 1)]
    with open(ANIMATIONS) as f:
        data = json.load(f)
    clips = {k: v for k, v in data['animations'].items() if not k.startswith(PRE)}
    for k, (name, a) in enumerate(CLIPS):
        b = CLIPS[k + 1][1] if k + 1 < len(CLIPS) else END
        clips[PRE + name] = clip(poses, int(round(a * 20)), int(round(b * 20)))
    data['animations'] = clips
    with open(ANIMATIONS, 'w') as f:
        # (the file as it is, its other clips laid out as ever; these after them, each on a line of its own)
        old = {k: v for k, v in clips.items() if not k.startswith(PRE)}
        text = json.dumps({**data, 'animations': old}, indent=1).rstrip()
        assert text.endswith('  }\n }\n}')
        f.write(text[:-len('\n }\n}')] + ''.join(',\n  %s: %s' % (json.dumps(k), json.dumps(v, separators=(',', ':'))) for k, v in clips.items() if k.startswith(PRE)) + '\n }\n}\n')
    chase.GEO = GEO
    bones, mesh = chase.meshes()
    points = chase.points(bones, mesh)
    points.update(STRUCK)
    points['palm_right'] = ['bone2', -float(PALM['right'][0]), float(PALM['right'][1]), float(PALM['right'][2])]
    points['palm_left'] = ['bone5', -float(PALM['left'][0]), float(PALM['left'][1]), float(PALM['left'][2])]
    row = lambda fn, n=3: [round(float(fn(i / 20.0)), n) for i in range(ticks + 1)]
    os.makedirs(DATA, exist_ok=True)
    motion_file = {'made by': 'tools/make_takao_encounter.py', 'phases': PHASES, 'clips': [[n, int(round(a * 20))] for n, a in CLIPS],
                   'shots': [[t, what, gun, barrel] + list(off) for t, what, gun, barrel, off in SHOTS], 'along': ALONG, 'anchors': ANCHORS,
                   'rise': row(rise), 'out': row(lambda t: OUT(t) + SHOVE(t) - SHOVE(43.0)), 'roll': row(ROLL), 'dip': row(DIP), 'shove': row(SHOVE), 'bow': row(BOW), 'way': row(WAY),
                   'points': points}
    with open(os.path.join(DATA, 'motion.json'), 'w') as f:
        json.dump(motion_file, f, separators=(',', ':'))
        f.write('\n')
    size = sum(len(json.dumps(clips[PRE + n], separators=(',', ':'))) for n, _ in CLIPS)
    print('wrote %d clips (%.1f MB) and %s' % (len(CLIPS), size / 1e6, os.path.relpath(os.path.join(DATA, 'motion.json'), os.path.join(HERE, '..'))))


def measure():
    import make_emily_chase_animations as chase
    held()
    chase.GEO = GEO
    bones, mesh = chase.meshes()
    pts = chase.points(bones, mesh)
    pts.update(STRUCK)
    print('   t   rise   hips | mouth (right, up, ahead)  face up | crown up  lowest  highest fin | hands off by')
    for t in [x * 0.5 for x in range(int(END * 2) + 1)]:
        p = motion(t)
        m = placed(p)
        at = lambda n: in_his_space(m[pts[n][0]] @ np.array([-pts[n][1], pts[n][2], pts[n][3], 1.0]), t)
        face = m['Head'][:3, :3] @ np.array([0.0, 0.0, -1.0])
        low = min(in_his_space(m[n] @ np.r_[q[q[:, 1].argmin()], 1.0], t)[1] for n, q in mesh.items() if n != 'B')
        fin = max(at('fin_%d' % i)[1] for i in range(1, 23) if 'fin_%d' % i in pts)
        off = ['%.1f' % np.linalg.norm(palm(p, arm, t) - on_her(t, *(c(t) for c in where))) if firm(t) >= 1.0 else '-'
               for arm, where, firm in (('right', RIGHT_AT, RIGHT_HOLD), ('left', LEFT_AT, LEFT_HOLD))]
        mouth = (at('upper_teeth') + at('lower_teeth')) / 2.0
        print('%5.1f %6.1f %6.1f | %6.1f %6.1f %6.1f  %4.0f | %6.1f %6.1f %6.1f | %s' % (t, rise(t), HIP(t), *mouth, math.degrees(math.asin(np.clip(face[1], -1, 1))),
              at('crown')[1], low, fin, ' '.join(off)))


# ------------------------------------------------------------------ looking at it

_SHIP = None


def ship_quads(t, wreck=True):
    global _SHIP
    if _SHIP is None:
        bones, tw, th = rp.load_geo(SHIP)
        mats = rp.bone_matrices(bones)
        out = []
        tone = {'hull': (0.36, 0.38, 0.41), 'tower': (0.55, 0.57, 0.60), 'funnels': (0.33, 0.35, 0.38), 'forecastle': (0.45, 0.42, 0.36)}
        for b in bones:
            n = b['name']
            if n in ('standing_rigging', 'deck_fittings', 'boats', 'foremast_foundation', 'bridge_outfit'):
                continue
            for c in b.get('cubes', []):
                C = mats[n]
                if 'rotation' in c:
                    px, py, pz = c.get('pivot', [0, 0, 0])
                    C = C @ rp.about_pivot([-px, py, pz], rp.rot_matrix(*[math.radians(s * r) for s, r in zip((-1, -1, 1), c['rotation'])]))
                if max(c['size']) < 5:
                    continue
                for _, corners, _ in rp.face_list(c, tw, th):
                    q = (C @ np.c_[corners, np.ones(4)].T).T[:, :3] / 16.0
                    out.append((np.c_[q[:, 0], q[:, 1], -q[:, 2]], tone.get(n, (0.50, 0.52, 0.55)), n))
        _SHIP = out
    quads = []
    for q, rgb, n in _SHIP:
        if n == 'tower' and q[:, 1].mean() > (13 if t > FIST else 26.5 if t > 39.5 else 99):
            continue
        # (his space, blocks -> his model's units)
        v = np.array([on_her(t, *x) for x in q])
        quads.append((np.c_[v[:, 0] / UNIT, (v[:, 1] - HIP(t)) / UNIT + HIPS + DOWN(t), -v[:, 2] / UNIT], rgb))
    return quads


def look(t, out, view='side', size=420):
    p = motion(t)
    props = ship_quads(t) if 37.9 <= t < 67.6 and view != 'alone' else []
    y0 = (0.0 - HIP(t)) / UNIT + HIPS + DOWN(t)
    aim = (0.0, y0 + 8, -20.0) if props else (0.0, y0 + 6, -10.0)
    eye = {'side': (150.0, y0 + 30, 10.0), 'front': (60.0, y0 + 25, -190.0), 'alone': (130.0, y0 + 30, -50.0), 'back': (-50.0, y0 + 60, 170.0),
           'bow': (150.0, y0 + 32, -30.0), 'over': (105.0, y0 + 110, -20.0)}[view]
    # the sea: a grid of thin dark strips, so what's under it shows between them
    sea = [(np.array([[x, y0, z], [x + 24, y0, z], [x + 24, y0, z + 1.2], [x, y0, z + 1.2]], float), (0.20, 0.55, 0.70)) for z in range(-160, 170, 10) for x in range(-168, 168, 24)]
    sea += [(q[::-1], c) for q, c in sea]
    return rp.render(GEO, SKIN, out, pose=p, size=size, width=int(size * 1.5), camera={'eye': eye, 'target': aim, 'fov': 52.0}, props=props + sea, bg=((120, 140, 160), (40, 60, 75)))


def sheet(out, times, view='side', cols=4):
    from concurrent.futures import ProcessPoolExecutor
    from PIL import Image, ImageDraw
    held()
    files = [out + '.%d.png' % i for i in range(len(times))]
    with ProcessPoolExecutor(4) as pool:
        list(pool.map(look, times, files, [view] * len(times)))
    ims = [Image.open(f).convert('RGB') for f in files]
    w, h = ims[0].size
    rows = (len(ims) + cols - 1) // cols
    big = Image.new('RGB', (w * cols, h * rows))
    for i, im in enumerate(ims):
        ImageDraw.Draw(im).text((6, 6), '%.2f' % times[i], fill=(255, 255, 0))
        big.paste(im, (i % cols * w, i // cols * h))
        os.remove(files[i])
    big.save(out)


if __name__ == '__main__':
    if '--measure' in sys.argv:
        measure()
    elif '--sheet' in sys.argv:
        i = sys.argv.index('--sheet')
        view = sys.argv[sys.argv.index('--view') + 1] if '--view' in sys.argv else 'side'
        sheet(sys.argv[i + 1], [float(x) for x in sys.argv[i + 2:] if not x.startswith('-') and x.replace('.', '').isdigit()], view)
    else:
        main()
