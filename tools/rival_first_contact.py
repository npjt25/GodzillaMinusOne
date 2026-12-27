"""Godzilla Minus Zero and King Ghidorah's first meeting, as the film has it: where each of them is and how he holds himself, tick
by tick (tools/make_rival_scenes.py bakes it). In the scene's own space (tools/rival_rig.py): Godzilla at its origin,
Ghidorah AWAY blocks before him, facing him."""
import math

import numpy as np

import make_ghidorah as mg
import rival_rig as rr
from rival_rig import Pose, Track, ramp, smooth, unit, way, window

LENGTH = 927
AWAY = 125.0            # (the plan stretches it to however far apart they are: his flight's worth of it)
TURNED = rr.turn(0, 180, 0)

# ---------------------------------------------------------------- when things happen (script ticks)
CHALLENGE, ANSWER, TAIL, THREAT, BACK, HUNCH, RAISE, TAKEOFF, SNAP, SWING, FIRE = 170, 210, 268, 388, 428, 570, 610, 648, 678, 690, 698
DODGE, WATCH, CLOUDS, BLAST, FALL, RECOVER = 710, 750, 778, 822, 856, 894
THIN, SPENT = 800, 822  # his beam thins to a thread, and is gone
LAND = 884

# When each of his plates lights, and is forced out a little after: from the tip of his tail to his neck, one at a time.
PLATES = {'T22': 290, 'T21': 307, 'T20': 323, 'T19': 338, 'T18': 352, 'T17': 366, 'T16': 380, 'T15': 396,
          'T12': 416, 'T13': 421, 'T14': 426, 'T7': 452, 'T8': 461, 'T9': 469, 'T4': 486, 'T5': 495, 'T6': 503,
          'T': 521, 'T2': 530, 'T3': 538, 'T10': 552, 'T11': 559}
for _p in ('T12', 'T15', 'T16', 'T17', 'T18', 'T19', 'T20', 'T21', 'T22'):
    PLATES[_p + '_side'] = PLATES[_p] + 3
OUT_AFTER = 9           # (lit from underneath, pushed at, then out all at once)
CARRIED_BY = {'T22': 5, 'T21': 5, 'T20': 4, 'T19': 4, 'T18': 3, 'T17': 3, 'T16': 2, 'T15': 1, 'T12': 0, 'T13': 0, 'T14': 0}


def plate_out(n, lit):
    """How far out a plate is: a strain at first, then all at once and past it, settling; and in again within twelve ticks."""
    t = n - lit
    out = 0.0
    if t > 0:
        out = 0.16 * smooth(t / OUT_AFTER)
        u = t - OUT_AFTER
        if u > 0:
            out = 1.0 - 0.84 * math.exp(-1.5 * u) * math.cos(0.9 * u)
    back = ramp(n, SNAP + 1, SNAP + 9)
    if back > 0:
        out = out * (1 - back) - 0.12 * window(n, SNAP + 6, SNAP + 9, SNAP + 9, SNAP + 14)
    return out


def jolt(n, at, size=1.0):
    """A knock at {at}, ringing out."""
    u = n - at
    return size * math.exp(-0.28 * u) * math.sin(0.85 * u) if u > 0 else 0.0


# ================================================================= Godzilla
Z = rr.Zero()
STOOD = Z.lib('idle', 0.0)
FEET = Z.feet(STOOD)
FULL = Z.lib('charge_zero_full', 12.0)

#        up  back  hips waist chest neck neck2 gaze jaw  | arm x  y   z  fore hand claws
BODY = Track({
    0:   (-1.5, 0,  7,   5,   5,    2,   0,   2,   2,      -16,  -4,  8, -22,  6, 10),
    60:  (-1.2, 0,  6,   4,   5,    1,   0,   4,   2,      -15,  -4,  8, -24,  7, 12),
    120: (-1.8, 0,  8,   5,   6,    4,   2,   1,   4,      -18,  -5,  9, -24,  6, 16),
    172: (-1.6, 0,  7,   4,   4,    0,   0,   3,   5,      -15,  -4,  9, -22,  6, 14),
    186: (-1.2, .5, 3,   1,   1,   -4,  -2,   6,   8,      -10,  -5, 12, -20,  6, 18),
    204: (-1.8, 0,  6,   3,   3,    0,   0,   4,   6,      -14,  -4, 10, -24,  6, 18),
    # his head back into his shoulders, his chest filling, his jaw starting to drop...
    221: (-2.4, 3.0, -7, -7, -9,   -16, -12, 14,  14,       12, -10, 18, -26, 10,  6),
    # ...and out at him, his jaws as wide as they go
    227: (-3.4, -3.0, 13, 2,  0,    12,   3,  24,  50,      16,  -9, 24, -16, 16, -22),
    232: (-3.0, -2.2, 11, 0, -2,     8,   0,  30,  54,      20, -10, 27, -14, 18, -26),
    252: (-2.8, -2.0, 11, 0, -2,     6,  -1,  28,  53,      19, -10, 27, -16, 16, -24),
    262: (-3.0, -1.0, 11, 3,  2,     8,   3,  12,  26,       6,  -8, 18, -20, 10,  -6),
    # straight on down into his charge
    284: (-4.5, 0,  15,   8,   7,    9,   5,  -8,  12,      -22,  -4,  8, -14,  6,  14),
    340: (-5.0, 0,  16,   9,   8,   10,   6, -14,  14,      -30,  -3,  7, -10,  4,  20),
    388: (-5.2, 0,  17,   9,   8,   11,   7, -16,  15,      -32,  -4,  8, -12,  4,  22),
    470: (-5.6, 0,  18,  10,   9,   12,   8, -20,  17,      -34,  -5,  9, -14,  4,  24),
    560: (-6.2, 0,  19,  11,  10,   14,   9, -26,  20,      -36,  -6, 10, -18,  5,  28),
    # folded up over it, his chin at the ground
    592: (-9.0, 0,  26,  15,  14,   20,  14, -52,  28,      -48,  -8, 12, -26,  8,  40),
    606: (-9.4, 0,  27,  16,  15,   21,  15, -56,  31,      -50,  -8, 12, -28,  8,  44),
    612: (-9.0, 0,  26,  16,  15,   21,  15, -55,  31,      -48,  -8, 12, -28,  8,  42),
    # up: his hips, his waist, his chest, his shoulders, his neck, his head
    622: (-6.0, 1.0, 15, 13,  14,   20,  14, -46,  32,      -40,  -8, 14, -26,  8,  34),
    632: (-3.2, 3.0,  2,  2,   6,   13,  12, -18,  36,      -10,  -9, 18, -24, 10,  10),
    641: (-2.6, 4.0, -6, -7,  -7,   -9,  -2,  40,  44,       10, -10, 24, -22, 14, -14),
    648: (-2.6, 4.4, -8, -9, -10,  -17, -13,  79,  52,       16, -10, 28, -20, 16, -24),
    660: (-2.5, 4.4, -8, -9, -10,  -18, -14,  82,  54,       17, -10, 28, -20, 16, -24),
    678: (-2.6, 4.5, -8, -9, -11,  -18, -14,  82,  54,       17, -10, 29, -21, 16, -26),
    # clenched as his plates go in
    684: (-4.0, 4.6, -5, -6,  -5,  -20, -16,  80,  50,        4,  -6, 18, -34, 10,  26),
    690: (-3.4, 4.8, -9, -10, -12, -21, -16,  84,  55,       12, -10, 26, -26, 14,   0),
    # and thrown forward at him
    696: (-6.0, 0.0, 10,  0,  -2,   -2,  -6,  62,  56,       10, -12, 30, -18, 18, -20),
    699: (-7.6, -3.0, 17, 4,   1,    4,  -3,  54,  57,       22, -14, 36, -12, 20, -30),
    # knocked back by it, and braced
    704: (-7.0, -0.6, 14, 2,  -2,    2,  -3,  53,  57,       30, -15, 40, -12, 20, -32),
    714: (-7.2, -1.6, 15, 3,  -1,    3,  -3,  53.5, 56,      26, -14, 38, -13, 20, -30),
    760: (-7.2, -1.5, 15, 3,  -1,    3,  -3,  53.5, 56,      25, -14, 37, -14, 19, -28),
    800: (-7.0, -1.3, 15, 3,  -1,    3,  -3,  53,  55,       24, -13, 36, -14, 18, -26),
    818: (-6.6, -1.0, 14, 3,   0,    4,  -2,  50,  50,       18, -12, 30, -16, 16, -16),
    # spent
    836: (-6.4, -0.6, 14, 4,   3,    7,   0,  38,  40,        4,  -9, 20, -20, 12,   0),
    858: (-6.6, 0,   16,  7,   7,   12,   6,  14,  27,      -12,  -6, 13, -22,  8,  12),
    880: (-6.0, 0,   16,  8,   8,   13,   8,  -8,  16,      -18,  -5, 10, -20,  8,  14),
    904: (-4.0, 0,   12,  7,   7,   10,   6, -10,   9,      -16,  -4,  9, -20,  7,  12),
    927: (-1.8, 0,    7,  5,   5,    3,   1,   2,   3,      -15,  -4,  8, -21,  6,  11),
})
ARMS = (('Right_arm', 'bone', 'bone2', 'Finger', 'bone3', 1), ('Left_arm', 'bone4', 'bone5', 'Finger2', 'bone6', -1))

# How far above level each joint of his tail goes, and how far it swings to his right
TAIL_UP = Track({
    0: (-52, -26, 6, 18, 14, 22), 120: (-52, -28, 4, 18, 16, 26), 206: (-50, -22, 8, 20, 18, 28),
    230: (-40, -8, 18, 28, 26, 34), 252: (-42, -10, 16, 28, 26, 34),
    300: (-56, -34, -4, 6, 10, 24), 388: (-57, -36, -8, 2, 6, 20), 560: (-57, -36, -8, 3, 8, 22),
    606: (-46, -20, 4, 14, 22, 34), 648: (-60, -36, -6, 2, 6, 14), 690: (-60, -36, -6, 2, 5, 12),
    699: (-46, -18, 8, 20, 28, 40), 714: (-50, -22, 4, 14, 22, 32), 822: (-50, -23, 3, 14, 20, 30),
    870: (-54, -30, -2, 8, 10, 18), 927: (-52, -26, 6, 18, 14, 22)})
TAIL_SIDE = Track({0: 16, 70: -8, 140: 14, 206: 4, 230: -22, 252: -18, 300: 8, 388: -6, 480: 7, 570: -5, 606: 0, 650: 4,
                   699: -8, 714: -4, 822: 6, 870: -6, 927: 14})


def godzilla(n):
    p = STOOD.copy()
    v = BODY(n)
    up, back, hips, waist, chest, neck, neck2, gaze, jaw, ax, ay, az, fore, hand, claws = v
    # breathing: slow while he sizes him up, deeper and deeper as he charges, ragged once he's spent
    deep = 1.0 + 1.6 * window(n, 280, 540, 600, 640) + 1.8 * window(n, 826, 850, 915, 927)
    pace = 0.075 + 0.035 * window(n, 826, 846, 910, 927)
    calm = 1.0 - window(n, 218, 226, 254, 264) - window(n, 676, 684, 822, 836)
    b = math.sin(n * pace * math.tau / 4.6) * deep * calm
    # his roar and his beam shake him; so does what he's holding in
    shake = window(n, 226, 230, 250, 262) + 0.7 * window(n, FIRE - 1, FIRE + 1, THIN, SPENT) + 0.55 * window(n, 540, 600, 612, 630)
    sx, sy = math.sin(n * 2.3) * shake, math.sin(n * 1.7 + 1.0) * shake
    # each plate that goes out knocks him: the tail's their own bit of it, his back's all of him
    knock = sum(jolt(n, at + OUT_AFTER, 0.9 if name in ('T7', 'T4', 'T') else 0.5) for name, at in PLATES.items()
                if name not in CARRIED_BY and '_' not in name)
    clench = jolt(n, SNAP + 7, 2.4)
    p.pos('Root', 0, up - 0.25 * abs(knock), back)
    p.rot('Body', hips + 0.4 * b + 0.8 * knock - clench + 0.3 * sx, 0.6 * sy)
    p.rot('Metalbody', waist - 0.7 * b - 0.5 * knock)
    p.rot('Chest', chest - 1.1 * b - 0.6 * knock + clench + 0.35 * sx, 0.5 * sy)
    p.pos('Chest', 0, 0.35 * b, -0.35 * b)
    look = 5.0 * math.sin(n * 0.031) * window(n, 10, 50, 150, 200) + 2.5 * math.sin(n * 0.023 + 2) * window(n, 860, 890, 915, 927)
    p.rot('Neck', neck + 0.8 * b + 0.4 * sx, 0.45 * look + 0.4 * sy)
    p.rot('neck2', neck2 + 0.5 * b, 0.35 * look)
    i = Z.index['Jew']
    p.turns[i] = (jaw + 1.6 * sx + 0.6 * max(b, 0.0) * window(n, 826, 846, 910, 927), 0.8 * sy, 0)
    p.moves[i] = np.array([0.0, -1.5, 0.4]) * min(1.0, jaw / 45.0)
    sway = 1.2 * b
    for upper, elbow, wrist, finger, thumb, m in ARMS:
        late = 0.6 * math.sin(n * 0.05 + (1.4 if m < 0 else 0.0))
        p.rot(upper, ax + sway + 1.5 * late + 0.8 * sx + knock, m * ay, m * (az + 0.5 * b))
        p.rot(elbow, fore - 0.8 * sway + 2.0 * late, m * 4, m * -4)
        p.rot(wrist, hand + 1.5 * late, 0, 0)
        p.rot(finger, claws + 3.0 * late)
        p.rot(thumb, claws + 3.0 * late)
    ups, side = TAIL_UP(n), TAIL_SIDE(n)[0]
    sides, lifts = [], []
    for k in range(6):
        late = TAIL_SIDE(max(0.0, n - 5.0 * k))[0]
        sides.append(late * (0.35 + 0.32 * k))
        own = sum(jolt(n - 1.5 * max(0, k - c), PLATES[q] + OUT_AFTER, 4.0) for q, c in CARRIED_BY.items() if c <= k)
        lifts.append(TAIL_UP(max(0.0, n - 2.0 * k))[k] + own + 1.2 * math.sin(n * 0.04 - 0.7 * k))
    Z.tail(p, lifts, sides)
    for name, at in PLATES.items():
        j = Z.index[name]
        out = plate_out(n, at)
        p.moves[j] = FULL.moves[j] * out
    Z.gaze(p, gaze - 0.8 * b + 1.2 * sx, look + 0.6 * sy)
    Z.plant(p, FEET)
    return p


# ================================================================= his beam
RISE = 26.0             # degrees above level
MOUTH = ('Jew', (0.0, 71.0, -37.0)), ('Head', (0.0, 77.0, -40.0))


def mouth(pose):
    """Between his jaws, the scene's."""
    fk = Z.fk(pose)
    return 0.5 * (Z.at(fk, *MOUTH[0]) + Z.at(fk, *MOUTH[1])) * Z.unit


BEAM = np.array([0.0, math.sin(math.radians(RISE)), -math.cos(math.radians(RISE))])
_from = None


def beam_from():
    """Where his beam's line starts: from his mouth as he braces against it."""
    global _from
    if _from is None:
        _from = mouth(godzilla(740))
    return _from


REACH = Track({FIRE: 0, 702: 9, 710: 25, 718: 40, 723: 46.5, 727: 72, 731: 108, 738: 165, 752: 220, 778: 260, 789: 430})

# ================================================================= Ghidorah
K = rr.King()
GROUND = K.lib('idle', 0.0)
GROUND_FEET = K.feet(GROUND)
WRISTS = [K.fk(GROUND)[1][K.index['wing_hand_' + s]].copy() for s in 'rl']
CLAWS = [K.fk(GROUND)[0][K.index['wing_claw_' + s]].copy() for s in 'rl']

#            hips(turn, up, back) torso chest
TRUNK = Track({
    0: (12, -10, -3, 26, 16), 60: (11, -9, -3, 24, 15), 170: (6, -4.5, -1.5, 13, 9),
    174: (4, -4, -0.5, 10, 6), 188: (10, -7, -3, 24, 16), 204: (9, -6.5, -2.5, 22, 14), 250: (7, -5, -2, 16, 11),
    388: (7, -5.5, -2, 17, 11), 428: (12, -9, -3, 32, 21), 560: (12, -9, -3, 32, 21), 640: (14, -12, -3.5, 38, 25),
    652: (14, -12.5, -3.5, 39, 25), 664: (2, 0, 0, 6, 0), 676: (0, 0, 0, 0, 0), 884: (0, 0, 0, 0, 0),
    889: (12, -13, -3, 32, 20), 900: (9, -8, -2.5, 22, 14), 927: (6, -4, -1.5, 14, 10)})
# In the air: his nose down, to his right, his right wing up
TILT = Track({648: (0, 0, 0), 662: (8, 0, 0), 676: (26, 0, 0), 700: (31, 0, 2), 716: (29, 0, 4), 723: (12, 10, -20),
              729: (4, 14, -30), 736: (6, 13, -27), 744: (9, 12, -23), 760: (10, 10, -20), 800: (10, 8, -18),
              838: (12, 4, -8), 848: (6, 10, -14), 858: (26, 26, 26), 868: (30, 12, 34), 877: (12, 2, 12), 884: (0, 0, 0)})
#               thigh shin foot toes
SHINS = Track({648: (0, 0, 0, 0), 668: (6, 8, 20, -14), 684: (-30, 50, -16, 16), 716: (-50, 72, -30, 26), 726: (-66, 92, -38, 34), 750: (-54, 78, -32, 28),
               800: (-40, 58, -20, 20), 848: (-44, 64, -20, 20), 862: (-30, 54, -10, 6), 876: (-6, 16, 4, -14), 884: (0, 0, 0, 0)})
# His heads (his own space, units: x to his right, up, z behind him), and how open his jaws are
HEAD = {
    'c': Track({0: (0, 74, -50, 4), 60: (-2, 78, -48, 3), 120: (2, 85, -42, 4), 164: (0, 89, -36, 5), 175: (0, 93, -26, 12), 185: (0, 74, -68, 54), 190: (0, 77, -63, 58),
                206: (0, 76, -64, 55), 224: (0, 86, -50, 22), 250: (0, 92, -34, 8), 320: (3, 90, -36, 6), 388: (0, 86, -40, 6),
                428: (0, 66, -60, 10), 500: (-3, 70, -58, 12), 570: (2, 67, -60, 12), 640: (0, 60, -61, 16), 652: (0, 58, -62, 18)}),
    'r': Track({0: (15, 58, -56, 4), 70: (19, 62, -57, 5), 120: (22, 70, -50, 4), 160: (20, 72, -48, 6), 170: (20, 78, -38, 12), 179: (14, 58, -67, 44), 184: (15, 61, -62, 48),
                204: (15, 60, -63, 44), 222: (20, 72, -50, 14), 250: (24, 78, -40, 6), 330: (20, 72, -46, 6), 388: (24, 72, -44, 6),
                428: (30, 60, -50, 8), 510: (27, 56, -54, 10), 570: (32, 62, -48, 10), 640: (24, 52, -56, 14), 652: (24, 50, -57, 14)}),
    'l': Track({0: (-18, 62, -53, 3), 60: (-20, 68, -48, 5), 130: (-22, 79, -38, 3), 168: (-22, 82, -34, 6), 180: (-24, 84, -26, 12), 192: (-15, 67, -63, 46), 197: (-16, 70, -59, 50),
                208: (-16, 69, -60, 47), 230: (-21, 78, -44, 14), 260: (-24, 80, -38, 6), 340: (-21, 76, -42, 5), 388: (-24, 76, -42, 6),
                428: (-30, 64, -48, 8), 480: (-32, 68, -44, 12), 570: (-27, 60, -53, 10), 640: (-25, 55, -55, 14), 652: (-25, 53, -56, 14)}),
}
for _h, _more in (
        ('c', {662: (0, 58, -62, 20), 676: (0, 60, -56, 14), 700: (0, 63, -55, 12), 714: (0, 62, -56, 16),
               721: (12, 84, -36, 34), 727: (14, 101, -16, 46), 734: (13, 102, -12, 48), 742: (14, 102, -13, 40), 750: (15, 102, -13, 28), 778: (15, 102, -13, 10),
               822: (14, 101, -14, 12), 848: (3, 90, -26, 26), 860: (0, 62, -50, 24), 872: (0, 58, -52, 18), 884: (0, 62, -52, 20), 890: (0, 40, -66, 30),
               899: (0, 74, -52, 12), 908: (0, 84, -38, 6), 927: (0, 87.6, -32, 3)}),
        ('r', {664: (20, 48, -58, 14), 678: (22, 54, -51, 12), 700: (24, 54, -50, 12), 712: (24, 53, -51, 16),
               719: (40, 44, -42, 20), 727: (53, 34, -22, 22), 736: (54, 35, -20, 18), 750: (52, 39, -21, 10), 778: (49, 46, -23, 6),
               822: (46, 54, -25, 8), 848: (38, 60, -32, 20), 862: (20, 50, -48, 20), 872: (22, 44, -48, 14), 884: (20, 52, -50, 16), 892: (18, 33, -58, 26),
               902: (22, 66, -46, 10), 912: (20, 78, -34, 6), 927: (17.7, 83.7, -27.9, 3)}),
        ('l', {663: (-22, 50, -57, 14), 677: (-22, 56, -50, 12), 700: (-23, 58, -49, 12), 713: (-23, 57, -50, 14),
               721: (-38, 68, -36, 18), 728: (-46, 82, -14, 20), 736: (-45, 84, -11, 18), 750: (-43, 84, -12, 10), 778: (-41, 84, -14, 6),
               822: (-39, 86, -14, 8), 848: (-34, 80, -26, 18), 861: (-22, 60, -44, 22), 872: (-24, 54, -46, 14), 884: (-22, 56, -48, 16), 894: (-20, 38, -56, 26),
               904: (-24, 70, -42, 10), 914: (-20, 79, -32, 6), 927: (-17.9, 84.1, -26.7, 3)})):
    keys = {float(t): tuple(v) for t, v in zip(HEAD[_h].t, HEAD[_h].v)}
    keys.update(_more)
    HEAD[_h] = Track(keys)

# Where he is: how much of the way he starts from he's covered, then across (the scene's x), up and along (z), blocks
PLACE = Track({0: (0, 0, 0, 0), 654: (0, 0, 0, 0), 660: (.01, 0, 1.5, 0), 668: (.07, 0, 9, 0), 678: (.24, 0, 20, 0), 692: (.58, 0, 31, 0), 704: (.88, 0, 36.5, 0), 714: (1, 0, 38.5, 0), 927: (1, 0, 38.5, 0)})
OVER = 88.0             # how far before Godzilla his flight's brought him as the beam comes
SPOT = ('chest', (9.4, 69.5, -3.0))      # (between his middle neck and his left: what the beam goes by)
DOWN_AT = (6.0, 0.0, -104.0)


def ghidorah_pose(n):
    air = window(n, 654, 672, 868, 884)
    p = GROUND.copy()
    p.turns[:] = 0
    p.moves[:] = 0
    hips, up, back, torso, chest = TRUNK(n)
    b = math.sin(n * 0.075) * (1 - 0.6 * air)
    p.pos('pelvis', 0, up, back)
    p.rot('pelvis', hips)
    p.rot('torso', torso - 0.6 * b)
    p.rot('chest', chest - 0.8 * b)
    p.rot('belly', 0.8 * b) if 'belly' in K.index else None
    # his wings: planted; unfolded, slowly, as he sees what's coming; the great down-beat; flying; spread against the bank; hovering; caught by the blast
    wings = GROUND.copy()

    def to(clip, t, k):
        if k > 0:
            wings.mix(K.lib(clip, t), k, ('wing_',))
    to('takeoff_crouch', 2.2, ramp(n, 392, 470))
    to('powerful_takeoff', max(0.0, (n - 655) / 20.0) * 1.25, ramp(n, 650, 656))
    # (the game tells this part up to twice as quick: RivalSceneScript.QUICKER)
    to('fly_flap', ((n - 676) / 20.0 * 1.4 + 3.4) % 4.0, ramp(n, 672, 682))
    to('fly_glide', 1.0, 0.85 * ramp(n, 714, 724))
    to('fly_hover', ((n - 736) / 20.0 * 0.65) % 2.25, ramp(n, 740, 762))
    to('fly_glide', 2.0, 0.9 * ramp(n, 842, 850))
    to('emergency_descent', 3.0, 0.35 * ramp(n, 854, 862))
    to('heavy_landing', max(0.0, (n - LAND + 2) / 20.0) * 0.9, ramp(n, 876, 886))
    to('landing_recovery', max(0.0, (n - 894) / 20.0), ramp(n, 892, 900))
    if n > 900:
        wings.mix(GROUND, ramp(n, 902, 925), ('wing_',))
    p.mix(wings, 1.0, ('wing_',))
    if n > 660:
        # one wing up and the other down as he banks, each working to hold him there
        bank = window(n, 716, 726, 738, 756)
        fall = window(n, 846, 860, 868, 880)
        p.rot('wing_shoulder_r', 0, 10 * bank, 16 * bank + 24 * fall)
        p.rot('wing_shoulder_l', 0, -14 * bank, 12 * bank + 22 * fall)
        p.rot('wing_fore_l', 0, 0, 14 * bank + 4 * math.sin(n * 0.9) * bank)
        p.rot('wing_fore_r', 0, 0, -10 * bank + 5 * math.sin(n * 0.8) * bank)
        p.rot('wing_shoulder_l', 0, 0, 13 * window(n, 744, 760, 822, 840))
        gust = window(n, 843, 847, 850, 860)
        p.sym('wing_shoulder', 0, 18 * gust, 14 * gust)
        p.sym('wing_hand', 0, 0, 16 * gust)
    a, s, f, t = SHINS(n)
    if air > 0:
        p.sym('leg_thigh', a)
        p.sym('leg_shin', s)
        p.sym('leg_foot', f)
        p.sym('leg_toes', t)
        late = SHINS(max(648, n - 3))
        p.rot('leg_thigh_l', late[0] - a)
        p.rot('leg_shin_l', late[1] - s)
    pitch, yaw, roll = TILT(n)
    # his tails: a wave down each; dragged behind his hips, swung against his bank
    was = TILT(max(0.0, n - 7.0))
    swing = -0.55 * (roll - was[2]) - 0.8 * window(n, 718, 727, 736, 756) * 9.0
    drag = 5.0 * window(n, 655, 664, 670, 690) - 3.0 * window(n, 860, 868, 874, 884) + 2.0 * jolt(n, LAND, 1.0)
    for k, side in enumerate('rl'):
        m = 1 if side == 'r' else -1
        for j in range(10):
            ph = n * (0.055 + 0.03 * air) - j * 0.45 + k * 2.1
            low = (1.0 - air) * (1.4 if j < 2 else -0.45) + air * 0.5
            p.rot('tail_%s_%d' % (side, j + 1), -low * 1.6 + 1.2 * math.sin(ph + 1.0) - drag * (0.4 + 0.1 * j) * 0.5,
                  m * 2.6 * math.sin(ph) + swing * (0.3 + 0.09 * j) + m * 1.2)
    K.tilt(p, pitch, yaw, roll)
    if air < 1:
        K.plant(p, GROUND_FEET, 1.0 - air)
        plant_wrists(p, 1.0 - ramp(n, 388, 402) if n < 600 else ramp(n, 914, 925))
    return p


def plant_wrists(p, k):
    """His wing hands held where they're planted, whatever his chest does over them ({k}: how firmly)."""
    if k <= 0:
        return
    joints = (('wing_shoulder', 0), ('wing_shoulder', 1), ('wing_shoulder', 2), ('wing_upper', 2), ('wing_fore', 2))
    for s, at, claw in zip('rl', WRISTS, CLAWS):
        was = p.copy()
        w = K.index['wing_hand_' + s]
        for _ in range(6):
            off = at - K.fk(p)[1][w]
            if np.linalg.norm(off) < 0.05:
                break
            J = np.zeros((3, 5))
            here = K.fk(p)[1][w]
            for q, (b, axis) in enumerate(joints):
                i = K.index[b + '_' + s]
                p.turns[i, axis] += 1.0
                J[:, q] = K.fk(p)[1][w] - here
                p.turns[i, axis] -= 1.0
            step = J.T @ np.linalg.solve(J @ J.T + 0.02 * np.eye(3), off)
            for q, (b, axis) in enumerate(joints):
                p.turns[K.index[b + '_' + s], axis] += np.clip(step[q], -20, 20)
        R = K.fk(p)[0]
        K.set_global(p, R, 'wing_claw_' + s, claw)
        p.turns[:] = was.turns + (p.turns - was.turns) * k


_line = None


def wanted_place():
    """Where he has to be for the beam to go by SPOT, his chest as he holds it when it does."""
    global _line
    if _line is None:
        p = ghidorah_pose(731)
        spot = TURNED @ (K.at(K.fk(p), *SPOT) * K.unit)
        m = beam_from()
        # (his own z set: -OVER; the beam's at the spot's)
        z = -OVER + spot[2]
        t = (z - m[2]) / BEAM[2]
        at = m + BEAM * t
        _line = np.array([at[0] - spot[0] - 4.6, at[1] - spot[1] - 5.0, -OVER])
    return _line


def place(n, away=AWAY):
    """Where his feet (his own origin) are, the scene's."""
    done, x, y, z = PLACE(n)
    at = np.array([x, y, -(away + (OVER - away) * done) + z])
    want = wanted_place()
    aside = ramp(n, 713, 726)
    at += (want - np.array([0, 38.5, -OVER])) * aside
    # hovering: up and down with his wings, drifting off a little from the beam
    hover = window(n, 742, 762, 838, 848)
    at += np.array([-1.0 * ramp(n, 752, 800), 1.1 * math.sin((n - 740) * 0.31) * hover, 0.0])
    # thrown by the blast, and down
    fall = Track({843: (0, 0, 0), 850: (-1, 3.0, 4.0), 858: (2, -2.0, 3.0), 870: (0, 0, 0)})(n)
    down = ramp_in(n, 850, LAND)
    along = smooth((n - 850) / (LAND + 1 - 850)) if n > 850 else 0.0
    end = np.array(DOWN_AT)
    at = np.array([at[0] + (end[0] - at[0]) * along, at[1] + (end[1] - at[1]) * down, at[2] + (end[2] - at[2]) * along]) + fall * (1 - down)
    return at


def ramp_in(n, a, b):
    """Falling: gathering speed, and a last beat of his wings to break it."""
    u = min(1.0, max(0.0, (n - a) / (b - a)))
    return u * u * (1.9 - 0.9 * u)


def ghidorah(n):
    p = ghidorah_pose(n)
    at = place(n)
    # where his heads look: Godzilla's face; his plates, one of them, for a moment; the beam; the clouds
    face = K_space(np.array([0.0, 56.0, -14.0]), at)
    plates = K_space(np.array([0.0, 66.0, 14.0]), at)
    m = beam_from()
    t_near = (at[2] - m[2]) / BEAM[2]
    watching = window(n, 710, 727, 852, 860)
    # (the place on it they follow: just before him, then on and up after it)
    for h in 'crl':
        x, y, z, jaw = HEAD[h](n)
        mind = {'c': (0.041, 0.9), 'r': (0.053, 2.6), 'l': (0.047, 4.4)}[h]
        loose = 1.0 - window(n, 172, 180, 212, 226) - window(n, 716, 722, 744, 760) - window(n, 880, 886, 890, 900) * 0.7
        q = np.array([x, y, z]) + loose * np.array([2.0 * math.sin(n * mind[0] + mind[1]), 1.8 * math.sin(n * mind[0] * 1.31 + 2 * mind[1]),
                                                    1.6 * math.sin(n * mind[0] * 0.77 + 3 * mind[1])]) * (1 - ramp(n, 915, 927))
        roar = window(n, 180, 188, 206, 216)
        q = q + roar * 0.5 * np.array([math.sin(n * 2.1 + mind[1]), math.sin(n * 2.7), 0])
        target = face
        glance = window(n, 398, 404, 412, 420) if h == 'l' else 0.0
        target = target + (plates - target) * glance
        behind = {'c': 4.0, 'r': 10.0, 'l': 2.0}[h] + 40.0 * ramp(n, 748, 790)
        near = K_space(m + BEAM * (t_near + behind - 14.0), at)
        looks = []
        for there, on_it in ((target, False), (near, True)):
            v = unit(there - q)
            yaw = math.degrees(math.atan2(v[0], -v[2]))
            if on_it and abs(yaw) > 70:      # (the beam's on his left, but for his left head: the way it turns after it)
                yaw = yaw % 360.0 if h == 'l' else yaw % 360.0 - 360.0
            looks.append((max(-112.0, min(112.0, yaw)), math.degrees(math.asin(v[1]))))
        yaw, pitch = (a + (b - a) * watching for a, b in zip(*looks))
        roll = {'c': 0.0, 'r': 5.0, 'l': -5.0}[h] * math.sin(n * mind[0] * 1.7) * loose
        roll += window(n, 718, 728, 744, 770) * {'c': 8.0, 'r': -22.0, 'l': 18.0}[h]
        dodge = window(n, 711, 726, 752, 790)
        # (low before he strikes, in an arch; reared; in the dodge each its own way)
        start = np.array([0.0, 0.75, -0.65])
        lay = 0.55
        bow = np.array([0.0, 0.0, 0.0])
        if dodge > 0:
            start += dodge * (np.array({'c': (1.7, 0.55, 0.8), 'r': (1.3, -0.3, -0.1), 'l': (-1.4, 0.0, 0.5)}[h]) - start)
            lay += dodge * ({'c': 0.45, 'r': 0.9, 'l': 0.35}[h] - lay)
            bow += dodge * np.array({'c': (0.95, 0.15, 0.3), 'r': (0.25, 0.45, 0.0), 'l': (-0.3, 0.1, 0.2)}[h])
        K.reach(p, h, q, way(yaw, pitch), roll, jaw + 3.0 * roar * math.sin(n * 2.9 + mind[1]), start, lay, bow)
    if n > 905:
        p.mix(GROUND, ramp(n, 905, 926), ('neck_', 'head_', 'jaw_', 'tail_', 'leg_', 'pelvis', 'torso', 'chest'))
    return p


def K_space(point, at):
    """A point of the scene in his own space (units)."""
    return TURNED.T @ (np.asarray(point) - at) / K.unit


def parts(n):
    return [(Z, godzilla(n), (np.eye(3), np.zeros(3))), (K, ghidorah(n), (TURNED, place(n)))]


def beam_line(n):
    """(from, to, how thick) or None."""
    if n < FIRE or n >= SPENT:
        return None
    m = mouth(godzilla(n))
    far = beam_from() + BEAM * REACH(n)[0]
    return m, far, 2.1 * (1.0 - 0.85 * ramp(n, THIN, SPENT))


def near_miss(n):
    """How far it is (blocks) from the middle of his beam to the nearest of Ghidorah, and which bone of him that is."""
    m, far, _ = beam_line(n)
    d = far - m
    L = np.linalg.norm(d)
    d = d / L
    best = (1e9, None)
    for corners, _uv, bone in rr.quads_of(K, ghidorah(n), (TURNED, place(n))):
        g = (0.0, 0.5, 1.0)
        pts = np.array([corners[0] * (1 - a) * (1 - b) + corners[1] * a * (1 - b) + corners[2] * a * b + corners[3] * (1 - a) * b for a in g for b in g])
        t = np.clip((pts - m) @ d, 0, L)
        off = np.linalg.norm(pts - m - t[:, None] * d, axis=1).min()
        if off < best[0]:
            best = (float(off), bone)
    return best
