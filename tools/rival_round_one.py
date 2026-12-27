"""King Ghidorah finishing Godzilla Minus Zero off at the end of their first round, as the film has it, tick by tick
(tools/make_rival_scenes.py bakes it). In the scene's own space (tools/rival_rig.py): its origin where Godzilla's held and
falls, the way he faces -z."""
import math

import numpy as np

import rival_rig as rr
from rival_first_contact import ARMS, GROUND, GROUND_FEET, K, STOOD, Z, jolt, plant_wrists
from rival_rig import Track, ramp, smooth, unit, way, window

LENGTH = 533
STANCE, SURGE, HOLD, EXAMINE, FIRST, SECOND_READY, SECOND, RELEASE, FALL, LIE, VICTOR = 50, 76, 136, 210, 268, 290, 348, 384, 440, 472, 504
FIRST_BEAM, SECOND_BEAM = 270, 350
BEAM_FOR = 13           # (ticks each beam lasts)
DEAD = Z.lib('dead2', 10.9)
STAND = Z.feet(STOOD)

# ================================================================= Godzilla
#        up  back side hips waist chest roll twist neck neck2 gaze turn tilt jaw
BODY = Track({
    0:   (-2.0, 0, 0,   6,  3,  3,   0,   0,   2,   0,   6,   0,  0, 14),
    8:   (-2.4, 0, 0,   5,  3,  3,   0,   2,   2,   0,   6,   0,  0, 18),
    # shoved: his chest thrown back, his head after it
    13:  (-3.0, 3, 0, -14, -8, -9,  -3,   4,  -6,  -4,  34,   4,  3, 38),
    20:  (-5.0, 3, 0,  -9, -6, -5,   4,  -4,  -8,  -6,  40,  -3, -4, 34),
    30:  (-6.0, 1, 0,   6,  2,  2,  -4,   4,   6,   3,  10,   3,  3, 22),
    40:  (-5.5, 1, 0,   2,  1,  2,   3,  -2,   4,   2,   8,  -2, -2, 20),
    # what's left of him, leaning back, his head held up to him
    52:  (-4.5, 2, 0,  -6, -3,  0,   4,   3,   2,   0,  16,   2,  4, 20),
    64:  (-5.0, 2, 0,  -5, -2,  1,   3,   2,   3,   0,  12,   0,  3, 24),
    76:  (-4.6, 2, 0,  -6, -3,  0,   4,   3,   1,   0,  18,   3,  2, 20),
    # he turns after him, too slow
    90:  (-5.0, 1, 0,  -3, -2,  1,  -2,  14,   0,   0,  22,  26,  0, 30),
    104: (-5.4, 1, 0,  -4, -3, -1,  -7,  24,  -2,  -2,  24,  46, -4, 34),
    120: (-5.0, 2, 0,  -6, -4, -2,  -8,  18,  -4,  -4,  26,  40, -6, 36),
    # caught: hauled back and over to him
    138: (-5.0, 4, 3,  -9, -6, -4,  -9,   8,  -6,  -4,  34,  12, -8, 38),
    150: (-5.6, 5, 4,  -7, -5, -5, -11,  -6,  -8,  -6,  44,  -8, -6, 46),
    162: (-5.2, 4, 3, -10, -6, -3,  -7,  12,  -6,  -4,  36,  16, -10, 40),
    176: (-6.4, 5, 4,  -8, -7, -6, -11,  -4, -10,  -8,  52,  -6, -4, 48),
    190: (-6.2, 5, 4,  -9, -6, -4,  -9,   6,  -8,  -6,  44,   8, -8, 36),
    210: (-7.0, 5, 4,  -9, -6, -4, -10,   2,  -9,  -6,  46,   4, -6, 30),
    240: (-7.2, 5, 4,  -9, -6, -4,  -9,   4,  -9,  -6,  42,   0, -8, 26),
    268: (-7.4, 5, 4,  -9, -6, -4, -10,   3,  -9,  -6,  44,   2, -6, 28),
    # the first: point blank in his chest
    273: (-10.0, 8, 4, -15, -10, -12, -8,  2, -14, -10,  74,   0, -2, 54),
    282: (-9.4, 7, 4, -12, -8, -8,  -9,   0, -13, -10,  66,  -3, -6, 46),
    296: (-9.8, 6, 4,  -9, -5, -4, -10,   2, -10,  -8,  56,  -2, -9, 26),
    320: (-10.0, 6, 4, -8, -5, -3, -10,   3,  -9,  -8,  50,  -6, -10, 22),
    348: (-10.2, 6, 4, -8, -5, -3, -10,   3, -10,  -8,  52,  -8, -9, 24),
    # the second: his throat and his face
    353: (-12.5, 9, 4, -14, -9, -9, -8,   4, -18, -14,  88,   0,  0, 56),
    364: (-13.0, 8, 4, -11, -7, -6, -7,   3, -16, -14,  84,   0, -3, 48),
    384: (-13.0, 7, 4, -8,  -5, -4, -6,   2, -14, -12,  78,   0, -4, 38),
    # let go of: up on nothing but how he was left
    410: (-13.4, 5, 3, -6,  -4, -3, -4,   1, -14, -12,  80,   0, -3, 34),
    428: (-14.5, 2, 1,  0,  -1,  0, -2,   0, -12, -10,  72,   0, -2, 32),
    440: (-17.0, -2, 0,  9,  3,  3,  0,   0,  -9,  -8,  56,   0, -1, 30),
    # and down, his head the last to follow
    450: (-23.0, -8, 0, 28,  8,  6,  1,   0,  -8,  -8,  22,   0,  1, 32),
    458: (-28.0, -14, 0, 52, 8,  5,  1,   0,  -4,  -8, -14,   0,  2, 30),
    464: (-30.0, -16, 0, 66, 4,  2,  0,   0,   2,  -9, -30,   0,  2, 24),
    533: (-30.0, -16, 0, 66, 4,  2,  0,   0,   2,  -9, -30,   0,  2, 20)})
# his right arm, then his left: (forward, turned, out) at the shoulder, elbow, wrist, claws
ARM = (Track({
    0: (-14, -4, 10, -22, 6, 12), 13: (6, -14, 40, -30, 10, -20), 22: (-8, -10, 34, -34, 10, 0), 40: (-12, -6, 18, -24, 6, 14), 60: (-8, -4, 12, -18, 4, 16), 76: (-10, -4, 12, -20, 4, 16),
    92: (-52, -10, 26, -40, 10, -10), 108: (-60, -16, 48, -30, 14, 24), 124: (-12, -12, 74, -40, 10, 10), 140: (4, -14, 84, -56, 14, 20), 152: (-6, -14, 92, -70, 16, 46), 164: (6, -12, 80, -56, 12, 30),
    178: (-4, -14, 90, -72, 16, 50), 210: (2, -12, 82, -60, 12, 44), 268: (2, -12, 80, -56, 12, 40), 273: (10, -16, 92, -24, 16, -34), 284: (6, -12, 84, -36, 12, 0), 300: (4, -8, 76, -34, 8, 16),
    348: (4, -6, 72, -28, 6, 14), 354: (12, -10, 80, -14, 10, -30), 368: (8, -4, 70, -12, 4, -6), 384: (6, -2, 58, -10, 2, 4), 404: (4, -1, 30, -8, 2, 6), 440: (0, 0, 10, -8, 2, 8), 452: (-22, 4, 14, -14, 4, 6), 462: (-50, 20, 24, -6, 2, 2), 533: (-50, 20, 24, -6, 2, 2)}),
       Track({
    0: (-12, -4, 10, -22, 6, 12), 13: (10, -14, 44, -28, 10, -20), 24: (-14, -10, 30, -34, 10, 0), 40: (-22, -6, 14, -30, 6, 14), 60: (-30, -4, 8, -30, 6, 18), 76: (-28, -4, 8, -28, 6, 18),
    94: (-58, -6, 12, -36, 10, -6), 110: (-66, 6, 6, -34, 12, 20), 126: (-44, -4, 16, -40, 10, 10), 142: (-38, -6, 22, -54, 14, 26), 156: (-52, -2, 14, -66, 16, 50), 168: (-34, -8, 26, -50, 12, 34),
    184: (-50, -4, 16, -66, 16, 52), 210: (-40, -4, 18, -56, 12, 46), 268: (-36, -4, 18, -52, 12, 42), 273: (0, -14, 50, -16, 16, -34), 285: (-12, -10, 36, -30, 12, 0), 304: (-14, -6, 22, -28, 8, 18),
    348: (-8, -4, 16, -22, 6, 14), 354: (12, -10, 38, -8, 10, -30), 370: (6, -4, 16, -8, 4, -6), 384: (4, -2, 12, -8, 2, 4), 440: (0, 0, 10, -8, 2, 8), 453: (-24, 4, 12, -14, 4, 6), 463: (-50, 20, 24, -6, 2, 2), 533: (-50, 20, 24, -6, 2, 2)}))
TAIL_UP = Track({0: (-52, -26, 4, 14, 12, 20), 14: (-44, -14, 14, 24, 22, 32), 30: (-56, -32, -2, 8, 8, 14), 60: (-57, -36, -6, 4, 4, 10), 76: (-57, -36, -6, 4, 4, 10),
                 106: (-52, -28, 2, 12, 14, 22), 140: (-57, -36, -7, 2, 3, 6), 268: (-57, -37, -8, 1, 2, 4), 275: (-52, -30, -2, 8, 10, 16), 300: (-57, -37, -8, 1, 2, 3), 440: (-57, -37, -8, 0, 0, 0)})
TAIL_SIDE = Track({0: 10, 14: -6, 30: 8, 60: 2, 76: 0, 104: -34, 134: -30, 180: -26, 268: -28, 350: -26, 400: -26, 440: -22, 533: -10})
# Where he is, down the scene's z (he's ahead of where he's going to be held, and driven back to it), and his feet, a step at a time
BACK = Track({0: -15, 9: -15, 22: -7.5, 36: -2.0, 48: 0, 104: 0, 130: 1.6, 533: 1.6})


def foot(n, which):
    """How far down z a foot of his is, and how far off the ground."""
    steps = (((9, 19, -15, -5), (31, 42, -5, 0)), ((18, 30, -15, -1.5), (41, 49, -1.5, 0)))[which]
    z = -15.0
    lift = 0.0
    for a, b, was, to in steps:
        if n >= a:
            u = min(1.0, (n - a) / (b - a))
            z = was + (to - was) * smooth(u)
            lift = 3.2 * math.sin(math.pi * u) if u < 1 else 0.0
    return z + 1.6 * ramp(n, 104, 130), lift


def godzilla(n):
    p = STOOD.copy()
    up, back, side, hips, waist, chest, roll, twist, neck, neck2, gaze, look, tilt, jaw = BODY(n)
    limp = ramp(n, 350, 400)
    # breathing: hard, and unsteady; nearly nothing once he's down
    b = math.sin(n * 0.115 * (1 - 0.25 * limp) + 0.6 * math.sin(n * 0.043)) * (2.0 * (1 - 0.6 * limp)) * (1 - ramp(n, 440, 456))
    wrench = window(n, 138, 146, 196, 226) * (0.5 + 0.5 * math.sin(n * 0.21))
    hit = jolt(n, FIRST_BEAM, 7.0) + jolt(n, SECOND_BEAM, 10.0) + jolt(n, 10, 3.0)
    shake = window(n, FIRST_BEAM, FIRST_BEAM + 1, FIRST_BEAM + 10, FIRST_BEAM + 16) + window(n, SECOND_BEAM, SECOND_BEAM + 1, SECOND_BEAM + 14, SECOND_BEAM + 22) + 0.35 * wrench
    sx, sy = math.sin(n * 2.3) * shake, math.sin(n * 1.7 + 1.0) * shake
    sag = 0.8 * math.sin(n * 0.09) * window(n, 48, 60, 430, 446)
    p.pos('Root', -side + 0.4 * sag, up + 0.25 * b, back)
    p.rot('Body', hips + 0.4 * b - 0.3 * hit + 0.5 * sx, -0.4 * twist + 0.8 * sy, 0.55 * roll + 0.5 * sag)
    p.rot('Metalbody', waist - 0.6 * b, -0.3 * twist, 0.25 * roll)
    p.rot('Chest', chest - 1.1 * b - 0.4 * hit + 0.6 * sx, -0.3 * twist + sy, 0.2 * roll + 1.2 * sag)
    p.pos('Chest', 0, 0.5 * b, -0.4 * b)
    p.rot('Neck', neck + 0.9 * b + 0.8 * sx, -0.4 * look, 0.3 * tilt)
    p.rot('neck2', neck2 + 0.5 * b, -0.3 * look + sy, 0.3 * tilt)
    i = Z.index['Jew']
    p.turns[i] = (jaw + 1.4 * max(0.0, b) + 1.5 * sx, 0.8 * sy, 0)
    p.moves[i] = np.array([0.0, -1.5, 0.4]) * min(1.0, jaw / 45.0)
    for (upper, elbow, wrist, finger, thumb, m), track in zip(ARMS, ARM):
        ax, ay, az, fore, hand, claws = track(n)
        late = math.sin(n * 0.17 + m) * wrench
        p.rot(upper, ax + 0.9 * b + 5 * late + sx, m * ay, m * (az + 4 * late))
        p.rot(elbow, fore + 6 * late, m * 4, m * -4)
        p.rot(wrist, hand + 2 * late)
        p.rot(finger, claws + 6 * late)
        p.rot(thumb, claws + 6 * late)
    sides, lifts = [], []
    for k in range(6):
        sides.append(TAIL_SIDE(max(0.0, n - 5.0 * k))[0] * (0.45 + 0.22 * k))
        lifts.append(TAIL_UP(max(0.0, n - 2.0 * k))[k] + (1 - limp) * 1.2 * math.sin(n * 0.05 - 0.7 * k))
    Z.tail(p, lifts, sides)
    Z.gaze(p, gaze + 0.7 * b + sx, look + sy)
    p.rot('Head', 0, 0, 0.4 * tilt)
    here = BACK(n)[0]
    feet = []
    for w, (at, turned) in enumerate(STAND):
        z, lift = foot(n, w)
        feet.append((at + np.array([0.0, lift, z - here]) / Z.unit, turned))
    down = ramp(n, 446, 466)
    Z.plant(p, feet, 1.0 - ramp(n, 440, 452))
    if down > 0:
        # into how his collapse leaves him: his head and chest first, then the rest of him, his tail last
        lying = DEAD.copy()
        ups = np.array([-8.0, -4.0, -2.0, 0.0, 1.0, 3.0]) * 0
        p.mix(lying, ramp(n, 446, 466), ('Root', 'Allleg', 'Leg', 'Foot', 'Body', 'Metalbody'))
        p.mix(lying, ramp(n, 452, 470), ('Chest', 'Neck', 'neck2', 'Head', 'Right_arm', 'Left_arm', 'bone2', 'bone3', 'bone4', 'bone5', 'bone6', 'Finger'))
        i = Z.index['bone']
        p.turns[i] += (lying.turns[i] - p.turns[i]) * ramp(n, 452, 470)
        # (thrown up as he goes over, and down after him)
        k = ramp(n, 456, 480)
        for t in Z.TAIL:
            i = Z.index[t]
            p.turns[i] += (lying.turns[i] + np.array([16.0 * window(n, 452, 462, 466, 480), 0, 0]) - p.turns[i]) * k
        i = Z.index['Jew']
        p.turns[i, 0] += (lying.turns[i, 0] + 16.0 * (1 - ramp(n, 486, 530)) - p.turns[i, 0]) * ramp(n, 462, 472)
        # his weight coming down, and settling; then the least of breaths
        p.pos('Root', 0, -1.6 * jolt(n, 463, 1.0) * (1 - ramp(n, 480, 500)), 0)
        rise = 0.7 * math.sin(n * 0.09) * ramp(n, 484, 500) * (1 - ramp(n, 520, 533))
        p.rot('Chest', -rise)
        p.rot('Neck', rise)
    return p


def place_zero(n):
    return np.array([0.0, 0.0, BACK(n)[0]])


# ================================================================= Ghidorah
BEHIND = np.array([21.5, 0.0, 19.0])     # (where he holds him from: behind his right shoulder, clear of his plates)
BEHIND_YAW = 24.0                        # degrees to his left of the way Godzilla faces
FACED = 62.0                             # how far apart they are once he's shoved him off (from Godzilla's place to his)

WALK = Track({0: 1.0, 8: 0, 13: 6.5, 26: 2.0, 48: -1.5, 72: -2.5, 78: -3.5, 84: 0.0})      # (towards him, shoving, and settling back)


def path(n):
    """(where he is, which way he faces: degrees clockwise from the way Godzilla does)."""
    if n < SURGE + 4:
        return np.array([0.0, 0.0, -FACED + WALK(n)[0]]), 180.0
    # round his right side, and in behind him
    u = ramp(n, SURGE + 2, 128)
    a = np.radians(np.array([270.0, 315.0, 360.0, 398.5]))      # (from ahead of him, round by his right, x = cos, z = sin)
    ang = Track({0: 270.0, 0.5: 342.0, 1: 360.0 + math.degrees(math.atan2(BEHIND[2], BEHIND[0]))})(u)[0]
    far = Track({0: FACED, 0.3: 55.0, 0.62: 47.0, 1: float(np.hypot(BEHIND[0], BEHIND[2]))})(u)[0]
    at = np.array([math.cos(math.radians(ang)), 0.0, math.sin(math.radians(ang))]) * far
    yaw = Track({0: 180.0, 0.25: 212.0, 0.55: 262.0, 0.85: 322.0, 1: 360.0 - BEHIND_YAW})(u)[0]
    hop = 7.0 * window(n, 82, 98, 108, 130)
    at[1] = hop
    # stepping back from him as he goes down
    off = ramp(n, 398, 436)
    at = at + np.array([5.0, 0.0, 9.0]) * off
    yaw += 8.0 * ramp(n, 410, 470)
    return at, yaw


def place_king(n):
    return path(n)[0]


def turned_king(n):
    return rr.turn(0, -path(n)[1], 0)


#            hips up back torso chest twist
TRUNK = Track({
    0: (7, -5, -2, 16, 11, 0), 7: (3, -9, 1, 2, 2, 0), 12: (11, -7, -4, 36, 22, 0), 18: (10, -7, -3, 30, 18, 0), 34: (8, -6, -2, 22, 14, 0),
    50: (12, -10, -3, 33, 20, 0), 72: (12, -10, -3, 34, 21, 0), 80: (14, -13, -3, 40, 26, 0), 90: (10, -4, -3, 34, 20, 8), 112: (8, -3, -2, 28, 16, 12), 130: (5, -4, -2, 16, 10, 0),
    150: (6, -5, -2, 17, 11, -4), 210: (6, -5, -2, 18, 12, -4), 268: (6, -5, -2, 20, 13, -6), 273: (5, -5, -1, 15, 9, -4), 300: (6, -5, -2, 19, 12, -4), 348: (6, -5, -2, 20, 13, -4), 353: (5, -5, -1, 15, 9, -2),
    384: (6, -5, -2, 18, 11, -2), 420: (4, -3, -1.5, 9, 6, 0), 470: (4, -3, -1, 7, 4, 0), 504: (3, -2, -1, 4, 2, 0), 520: (2, -2, -0.5, 1, -3, 0), 533: (3, -2.5, -1, 4, 1, 0)})
# How open his jaws are
JAWS = {'c': Track({0: 14, 10: 30, 20: 14, 60: 10, 86: 30, 130: 16, 200: 8, 290: 8, 330: 16, 344: 30, 350: 56, 364: 50, 376: 22, 400: 8, 533: 6}),
        'r': Track({0: 10, 11: 34, 22: 12, 60: 12, 88: 34, 130: 16, 210: 6, 236: 12, 250: 9, 264: 34, 270: 54, 283: 46, 294: 14, 350: 10, 420: 8, 533: 10}),
        'l': Track({0: 12, 12: 28, 24: 10, 60: 14, 90: 28, 134: 14, 160: 10, 270: 16, 290: 8, 350: 14, 420: 8, 533: 5})}


def spots(n):
    """Places on Godzilla, the scene's (blocks)."""
    p = godzilla(n)
    fk = Z.fk(p)
    at = place_zero(n)

    def on(bone, *point):
        return Z.at(fk, bone, point) * Z.unit + at
    return {'chest': on('Chest', 0, 58, -21), 'belly': on('Metalbody', 0, 45, -21), 'throat': on('neck2', 0, 70, -27), 'nape': on('Neck', 0, 80, -6), 'face': on('Head', 0, 78, -34),
            'right': on('Chest', -17, 62, -14), 'left': on('Chest', 17, 62, -14), 'right_low': on('Metalbody', -19, 45, -10), 'left_low': on('Metalbody', 19, 45, -12),
            'fk': fk}


FREE = {    # his heads when they're not on him: (x, y, z) his own space, units
    'c': Track({0: (0, 88, -27), 7: (0, 88, -20), 12: (0, 72, -45), 18: (2, 82, -36), 30: (4, 94, -30), 40: (6, 98, -30), 50: (8, 102, -26), 72: (6, 103, -28), 80: (2, 90, -30), 92: (4, 98, -34), 112: (10, 100, -32), 140: (6, 98, -38)}),
    'r': Track({0: (20, 80, -26), 7: (22, 80, -22), 13: (16, 58, -46), 22: (20, 64, -47), 40: (24, 64, -54), 50: (22, 58, -58), 72: (22, 60, -57), 80: (26, 66, -36), 92: (28, 66, -46), 140: (28, 72, -44)}),
    'l': Track({0: (-20, 82, -25), 8: (-24, 80, -22), 14: (-18, 62, -44), 24: (-22, 72, -44), 42: (-30, 78, -40), 50: (-34, 80, -36), 72: (-32, 76, -40), 80: (-30, 74, -30), 92: (-14, 64, -46), 116: (2, 62, -52), 140: (0, 60, -54)})}
AFTER = {   # let go of him, and standing over him
    'c': Track({384: (14, 90, -24), 400: (13, 97, -26), 424: (4, 102, -26), 470: (0, 98, -30), 504: (0, 100, -26), 533: (0, 101, -25)}),
    'r': Track({384: (30, 60, -46), 412: (44, 70, -30), 440: (34, 82, -26), 470: (24, 80, -38), 504: (22, 72, -46), 533: (22, 70, -48)}),
    'l': Track({384: (-4, 54, -56), 406: (10, 58, -54), 426: (6, 72, -44), 450: (-24, 82, -32), 470: (-34, 84, -26), 504: (-34, 88, -20), 533: (-35, 89, -19)})}


def ghidorah(n):
    at, yaw = path(n)
    R = turned_king(n)
    p = GROUND.copy()
    p.turns[:] = 0
    p.moves[:] = 0
    hips, up, back, torso, chest, twist = TRUNK(n)
    b = math.sin(n * 0.08)
    haul = window(n, 140, 148, 200, 226) * math.sin(n * 0.21 + 0.6)
    recoil = jolt(n, FIRST_BEAM, 4.0) + jolt(n, SECOND_BEAM, 5.0)
    p.pos('pelvis', 0, up, back)
    p.rot('pelvis', hips)
    p.rot('torso', torso - 0.6 * b - 1.5 * haul - recoil * 0.4, twist)
    p.rot('chest', chest - 0.8 * b - 1.5 * haul - recoil * 0.4, twist, 1.5 * haul)
    wings = GROUND.copy()

    def to(clip, t, k):
        if k > 0:
            wings.mix(K.lib(clip, t), k, ('wing_',))
    to('takeoff_crouch', 2.2, 0.4 * window(n, 2, 8, 14, 34))
    to('takeoff_crouch', 2.2, ramp(n, 74, 82))
    to('fly_flap', ((n - 82) / 20.0 * 1.9 + 3.6) % 4.0, ramp(n, 82, 88))
    to('takeoff_crouch', 2.2, ramp(n, 116, 146))
    to('landing_recovery', 1.0, 0.75 * ramp(n, 396, 440))
    p.mix(wings, 1.0, ('wing_',))
    # the V they stand in behind him
    v = window(n, 128, 160, 390, 430)
    p.sym('wing_shoulder', 0, -6 * v, (-14 + 2.0 * math.sin(n * 0.06) - 3 * recoil) * v)
    p.sym('wing_hand', 0, 0, 6 * v)
    lag = n - 3
    for s, m in (('r', 1), ('l', -1)):
        for j in range(10):
            ph = n * 0.06 - j * 0.45 + (0 if m > 0 else 2.1)
            swing = -10.0 * jolt(n, 12, 0.6) + 5.0 * window(lag, 84, 100, 112, 134)
            p.rot('tail_%s_%d' % (s, j + 1), 1.2 * math.sin(ph + 1.0) - 1.5 * (1.4 if j < 2 else -0.45), m * 2.4 * math.sin(ph) + swing * (0.3 + 0.09 * j) + m * 1.4)
    air = window(n, 82, 92, 116, 130)
    stride = math.sin((n - 80) * 0.42)
    p.sym('leg_thigh', -30 * air)
    p.sym('leg_shin', 48 * air)
    p.sym('leg_foot', -10 * air)
    p.rot('leg_thigh_r', 14 * stride * air)
    p.rot('leg_thigh_l', -14 * stride * air)
    # (stepping round to where he holds him, and back from him: a foot at a time)
    feet = []
    for w, (foot_at, turned) in enumerate(GROUND_FEET):
        lift = 0.0
        for a, z in ((399 + 9 * w, 408 + 9 * w), (418 + 9 * w, 427 + 9 * w), (437 + 9 * w, 446 + 9 * w)):
            lift = max(lift, math.sin(math.pi * min(1.0, max(0.0, (n - a) / (z - a)))))
        feet.append((foot_at + np.array([0.0, 4.5 * lift, 0.0]), turned))
    K.tilt(p, 7 * air, 0, -9 * window(n, 84, 96, 108, 126))
    if air < 1:
        K.plant(p, feet, 1.0 - air)
        plant_wrists(p, (1.0 - ramp(n, 0, 4)) if n < 30 else window(n, 34, 46, 72, 78))
    g = spots(n)

    def his(point):
        return R.T @ (np.asarray(point, float) - at) / K.unit
    face = his(g['face'])
    # where each neck goes: round him, and back again
    held = {'l': window(n, 112, 142, 386, 412), 'c': window(n, 120, 152, 384, 402), 'r': window(n, 150, 212, 392, 420)}
    for h in 'crl':
        phase = {'c': 0.9, 'r': 2.6, 'l': 4.4}[h]
        free = (FREE[h](n) if n < 260 else AFTER[h](n)) + np.array([2.0 * math.sin(n * 0.045 + phase), 1.8 * math.sin(n * 0.058 + 2 * phase), 1.5 * math.sin(n * 0.036 + phase)])
        jaw = JAWS[h](n)[0]
        look = unit(face - free)
        if n > 430:
            down = his(np.array([0.0, 6.0, -26.0]))
            away = {'c': way(6 + 10 * math.sin(n * 0.03), 4), 'r': unit(down - free), 'l': way(-58 + 8 * math.sin(n * 0.04), 2)}[h]
            look = unit(look + (away - look) * ramp(n, 430, 470))
        k = held[h]
        if k < 1:
            K.reach(p, h, free, look, 0.0, jaw, np.array([0.0, 0.75, -0.65]) + (0.35 if h == 'l' else -0.35 if h == 'c' and n > 86 else 0) * 0, 0.55)
        if k > 0:
            points, eye, roll = hold(h, n, g)
            points = [his(q) for q in points]
            K.wrap(p, h, points, unit(his(eye) - points[-1]), roll, jaw, k)
    return p


BESIDE = (17.0, 2.0, 5.0)     # where his middle head fires from, off Godzilla's face
ROUND = (9.0, 0.0, -5.0)      # and how far out it goes round his jaw to get there
OUT = 7.0


def hold(h, n, g):
    """(the places a neck of his goes through round Godzilla, the scene's; what its head looks at; its roll)."""
    pull = 0.5 * math.sin(n * 0.21 + 0.6) * window(n, 140, 148, 200, 226)
    if h == 'l':        # the low one: across his belly, its head past his left side
        return [g['right_low'] + (5.0, 1.0, -4.0), g['belly'] + (4.0, -3.5, -7.0 + pull), g['belly'] + (-9.0, -3.0, -7.0 + pull)], g['belly'] + (-24.0, 1.0, 8.0), -20.0
    if h == 'c':        # the high one: over his right shoulder and across his throat; then back off it, out to his right, to beside his head
        # (it never comes round in front to look back at him: that had it turned right round on its own neck)
        ready = ramp(n, 294, 336)
        fire = jolt(n, SECOND_BEAM, 1.2)
        across = g['throat'] + (-9.0, -3.0, -8.0 + pull)
        beside = g['face'] + (BESIDE[0] + fire, BESIDE[1], BESIDE[2])
        end = (1 - ready) * across + ready * beside + math.sin(math.pi * ready) * np.array(ROUND)
        mid = (1 - ready) * (g['throat'] + (3.5, -7.0, -9.5 + pull)) + ready * (0.5 * (g['right'] + beside) + (OUT, 3.0, 11.0)) + math.sin(math.pi * ready) * np.array(ROUND) * 0.5
        eye = (1 - ready) * (end + (-17.0, 7.0, 10.0)) + ready * g['face']
        return [g['right'] + (4.0 + 4.0 * ready, 8.5 - 2.5 * ready, -3.5 + 16.0 * ready), mid, end], eye, 15.0 - 15.0 * ready
    # the third: free; then slowly up to what's left of his chest
    near = ramp(n, 208, 262)
    away = ramp(n, 292, 330)
    fire = jolt(n, FIRST_BEAM, 1.4)
    low = (1 - near) * np.array([12.0, -13.0, -24.0]) + near * np.array([11.0, 2.0, -17.5 - fire]) + away * np.array([9.0, -7.0, -5.0])
    end = g['chest'] + low
    eye = (1 - near) * (g['chest'] + (4.0, -14.0, -8.0)) + near * (g['chest'] + (0.0, 1.0, 0.0))
    return [g['right_low'] + (12.0, 8.0, -4.0), (g['right_low'] + (12.0, 7.0, -7.0)) * 0.45 + end * 0.55 + np.array([5.0, 1.0, -1.0]), end], eye, 14.0 * near


def parts(n):
    return [(Z, godzilla(n), (np.eye(3), place_zero(n))), (K, ghidorah(n), (turned_king(n), place_king(n)))]


def beam_line(n):
    for at, h, what in ((FIRST_BEAM, 'r', 'chest'), (SECOND_BEAM, 'c', 'face')):
        if at <= n < at + BEAM_FOR:
            fk = K.fk(ghidorah(n))
            m = turned_king(n) @ (K.at(fk, 'mouth_' + h, K.bones[K.index['mouth_' + h]]['pivot']) * K.unit) + place_king(n)
            return m, spots(n)[what], 1.6
    return None


def crossing(n):
    """How near (blocks) the middle of each of his necks and heads comes to Godzilla, and to what of him."""
    points, bones = [], []
    for corners, _uv, bone in rr.quads_of(Z, godzilla(n), (np.eye(3), place_zero(n))):
        if bone in ('B', 'Y'):
            continue
        for a in (0.0, 0.33, 0.67, 1.0):
            for c in (0.0, 0.33, 0.67, 1.0):
                points.append(corners[0] * (1 - a) * (1 - c) + corners[1] * a * (1 - c) + corners[2] * a * c + corners[3] * (1 - a) * c)
                bones.append(bone)
    points = np.array(points)
    fk = K.fk(ghidorah(n))
    out = {}
    for h in 'crl':
        ids = [K.index['neck_%s_%d' % (h, k)] for k in range(2, 9)] + [K.index['head_' + h], K.index['mouth_' + h]]
        q = np.array([fk[1][i] for i in ids])
        q = np.concatenate([q, 0.5 * (q[1:] + q[:-1])]) * K.unit @ turned_king(n).T + place_king(n)
        d = np.linalg.norm(points[None] - q[:, None], axis=2)
        i = np.unravel_index(d.argmin(), d.shape)
        out[h] = (round(float(d.min()), 1), bones[i[1]], (ids + ids[1:])[i[0]] and int(i[0]))
    return out
