#!/usr/bin/env python3
"""
Godzilla Minus Zero chasing the Emily as she takes off: his twelve clips for it, written into his animation file as it is
(his other clips untouched), and where the parts of him that matter are (emily_chase/points.json).

    python3 tools/make_emily_chase_animations.py             write them
    python3 tools/make_emily_chase_animations.py --measure   how high each part of him is above the water, second by second

The whole chase (33.15 s, after the owner's reference film) is one movement, motion(t): every joint's angle and how deep
he is, each a smooth curve through a few keys, with his tail's strokes on top. The clips are cut from it, so each starts
exactly where the last ended:

    emily_ambush                loop   lying in wait on the sea floor, nose up a little
    emily_underwater_approach   0-4 s  climbing after her, wholly under, arms tucked, tail stroking harder and harder
    emily_dorsal_reveal         4-6    his back comes up: the tallest fin through first, then those round it
    emily_surface_breach        6-8    snout and brow, neck, chest, shoulders, arms coming away; up to his full height
                                       out of it (7.1 s) and, without a stop, his head going down again
    emily_forward_dive          8-10   his whole upper body thrown forward: head, then chest onto the water, hips up
                                       behind, arms flung then swept back, legs out behind, his tail after them
    emily_swim_acceleration     10-13  level, faster and faster
    emily_high_speed_swim       loop   13-29 s: his tail does the work, each joint after the one before; head held still
    emily_bite_prepare          29-30  brow and snout out of the water, neck drawn back, jaws opening
    emily_bite_lunge            30-30.75    head thrown up and forward, jaws wide
    emily_bite_snap             30.75-31.25 shut
    emily_bite_recovery         31.25-33.15 head falling, snout, shoulders under, level again
    emily_submerge              then   down, into his ordinary swim

rise(t), how far his model's origin is above the water (blocks), is in each clip as "timeline"-free data of our own: the
file emily_chase/motion.json, a number a tick, read by the server (entity/EmilyChasePose), which works out where his jaws
are from these same clips and his model's own joints.
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp                                             # noqa: E402
from make_minus_zero_fight import Pose, TAIL, bake, window              # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'godzillaminusone')
ANIMATIONS = os.path.join(ASSETS, 'animations', 'entity', 'godzilla_minus_zero.animation.json')
GEO = os.path.join(ASSETS, 'geo', 'entity', 'godzilla_minus_zero.geo.json')
DATA = os.path.join(ASSETS, 'emily_chase')
TAU = 2.0 * math.pi
# blocks a model unit, him at his size (GodzillaMinusZeroRenderer: 7.83 / 16 x 1.5)
UNIT = 7.83 * 1.5 / 16.0
PRE = 'animation.gojira.emily_'
# the loop he swims her down in: one stroke of his tail each way
STROKE = 1.6
END = 33.15
SUBMERGE = 2.5


class Curve:
    """A smooth curve through (t, value) keys that never overshoots them (monotone cubic: Fritsch-Carlson)."""

    def __init__(self, *keys):
        self.t = [float(k[0]) for k in keys]
        self.v = [float(k[1]) for k in keys]
        n = len(keys)
        d = [(self.v[i + 1] - self.v[i]) / (self.t[i + 1] - self.t[i]) for i in range(n - 1)]
        m = [0.0] * n
        for i in range(1, n - 1):
            if d[i - 1] * d[i] > 0:
                a, b = self.t[i] - self.t[i - 1], self.t[i + 1] - self.t[i]
                m[i] = (a + b) * 3.0 / ((2 * b + a) / d[i - 1] + (b + 2 * a) / d[i])
        self.m = m

    def __call__(self, t):
        ts = self.t
        if t <= ts[0]:
            return self.v[0]
        if t >= ts[-1]:
            return self.v[-1]
        i = max(k for k in range(len(ts) - 1) if ts[k] <= t)
        h = ts[i + 1] - ts[i]
        x = (t - ts[i]) / h
        return ((1 + 2 * x) * (1 - x) ** 2 * self.v[i] + x * (1 - x) ** 2 * h * self.m[i]
                + x * x * (3 - 2 * x) * self.v[i + 1] + x * x * (x - 1) * h * self.m[i + 1])


S0, S1 = 13.0, 29.0         # (swimming her down: the loop, whose pose is the same all through but for its strokes)

# his body's pitch (Root x: 0 standing, 67 level, as animation.gojira.swim)
ROOT = Curve((0, 56), (2, 49), (4, 46), (5, 43), (5.8, 37), (6.5, 22), (7.1, 13), (7.6, 14), (8.1, 22), (8.6, 39),
             (9.1, 60), (9.6, 72.5), (10.4, 71), (11.6, 67), (S0, 66), (S1, 66), (29.6, 64), (30.0, 61), (30.4, 56), (30.75, 53),
             (31.0, 54), (31.25, 58), (31.7, 68), (32.2, 75), (32.8, 72), (END, 69), (END + SUBMERGE, 67.17))
# his back: arched back (-) or thrown forward (+), chest after hips
LOW = Curve((0, 0), (4, -2), (6, -5), (6.8, -8), (7.3, -6), (8.0, 2), (8.7, 10), (9.3, 7), (10.1, 0), (S0, 0), (S1, 0),
            (30.0, -2), (30.6, -7), (31.0, -5), (31.6, 4), (32.4, 4), (END, 0), (END + SUBMERGE, 0))
CHEST = Curve((0, 0), (4, -3), (6, -6), (6.95, -12), (7.45, -8), (8.1, 2), (8.9, 14), (9.5, 7), (10.3, 0), (S0, -2), (S1, -2),
              (30.0, -4), (30.65, -10), (31.0, -7), (31.7, 6), (32.5, 6), (END, 0), (END + SUBMERGE, 0))
# neck: stretched back up (-), tucked (+)
NECK = Curve((0, -10), (4, -12), (5.5, -10), (6.4, -17), (7.0, -20), (7.35, -12), (7.8, 2), (8.4, 14), (8.9, 9), (9.5, -6),
             (10.3, -12), (S0, -13), (S1, -13), (29.5, -15), (30.0, -18), (30.4, -17), (30.75, -15), (31.05, -12), (31.6, 4), (32.2, 6),
             (END, -9), (END + SUBMERGE, -10.33))
NECK2 = Curve((0, -6), (4, -6), (6.4, -10), (7.0, -12), (7.4, -5), (7.9, 6), (8.5, 12), (9.1, 2), (9.7, -8), (S0, -9), (S1, -9),
              (29.7, -10), (30.0, -12), (30.4, -8), (30.75, -6), (31.1, -4), (31.7, 6), (32.3, 4), (END, -4), (END + SUBMERGE, 0))
# ...and drawn out ahead (units: animation.gojira.swim has it out 3), in before he lunges, then as far as it goes
REACH = Curve((0, 3), (6, 3), (7, 2), (7.6, 1), (8.4, 4), (9.4, 3), (S0, 3), (S1, 3), (29.95, 0), (30.45, 4), (30.75, 6), (31.05, 5.5), (31.8, 2),
              (END, 3), (END + SUBMERGE, 3))
# head: up (-), down (+)
HEAD = Curve((0, -34), (4, -34), (5.6, -30), (6.2, -34), (6.9, -32), (7.2, -21), (7.6, 4), (8.0, 8), (8.4, -6), (8.9, -32),
             (9.5, -46), (10.3, -40), (S0, -37), (S1, -37), (29.5, -40), (30.0, -46), (30.4, -48), (30.75, -44), (31.0, -30),
             (31.4, -16), (31.9, -32), (32.6, -44), (END, -40), (END + SUBMERGE, -45.5))
# (his jaws rest shut at 0; the most they open to here, 58 degrees, is within what the hinge takes in his roars and bites)
JAW = Curve((0, 0), (5.8, 0), (6.6, 9), (7.1, 13), (7.6, 8), (8.2, 3), (9.0, 0), (S0, 0), (S1, 0), (29.5, 9), (30.0, 27), (30.4, 50),
            (30.65, 58), (30.75, 58), (30.95, 6), (31.05, 0), (END + SUBMERGE, 0))
# arms: back along him (+) or ahead (-), out from his sides; his left flung out as he goes over, as in the film
ARM = Curve((0, 16), (4, 16), (6, 8), (7.0, -4), (7.7, -14), (8.4, -26), (9.0, -24), (9.7, 4), (10.4, 17), (S0, 18), (S1, 18),
            (30.0, 12), (30.6, -4), (31.2, -6), (32.0, 14), (END, 16), (END + SUBMERGE, 0))
OUT = Curve((0, -6), (4, -6), (6, 2), (7.0, 14), (7.7, 24), (8.4, 42), (9.0, 36), (9.7, 10), (10.5, -4), (S0, -6), (S1, -6),
            (30.1, 0), (30.7, 13), (31.3, 11), (32.2, -2), (END, -4), (END + SUBMERGE, 0))
FORE = Curve((0, 26), (4, 26), (6.5, 18), (7.5, 4), (8.3, -16), (8.9, -6), (9.6, 20), (10.4, 27), (S0, 28), (S1, 28), (30.2, 22),
             (30.7, 4), (31.3, 4), (32.2, 24), (END, 24), (END + SUBMERGE, 0))
FLING = Curve((7.3, 0), (7.9, 26), (8.5, 62), (9.0, 44), (9.8, 0))
# legs: out behind him (+ of what his pitch takes them to)
THIGH = Curve((0, 20), (4, 26), (6, 36), (7.1, 46), (8, 34), (9, 14), (9.5, 6), (10.4, 13), (S0, 16), (S1, 16), (30.0, 24), (30.75, 36),
              (31.4, 28), (32.2, 10), (END, 14), (END + SUBMERGE, 2))
SHIN = Curve((0, 12), (6, 16), (7.1, 22), (8.4, 12), (9.5, 4), (10.5, 8), (S0, 8), (S1, 8), (30.75, 16), (32.2, 6), (END, 6), (END + SUBMERGE, 0))
FOOT = Curve((0, 32), (6, 36), (7.1, 34), (9, 40), (S0, 40), (S1, 40), (END, 36), (END + SUBMERGE, 20))
# his tail: how far it's bent down from the way his hips point it, to trail level behind him (1: his ordinary swim's, at his ordinary swim's pitch), and
# how hard it strokes (degrees at its root, more down it), a stroke's length in seconds
LIFT = Curve((0, 0.82), (2, 0.72), (4, 0.68), (5.8, 0.55), (7.1, 0.26), (7.8, 0.28), (8.3, 0.42), (8.8, 0.70), (9.3, 0.98), (9.8, 1.08), (10.6, 1.03),
             (S0, 0.98), (S1, 0.98), (30.0, 0.93), (30.75, 0.85), (31.2, 0.92), (31.7, 1.07), (32.2, 1.12), (END, 1.03), (END + SUBMERGE, 1.0))
SWEEP = Curve((0, 3.0), (2, 6.0), (4, 8.0), (6, 7.0), (7.1, 4.5), (8.0, 4.0), (8.8, 5.0), (10, 8.0), (S0, 10.0), (S1, 10.0),
              (30.75, 7.0), (31.6, 7.0), (END, 6.0), (END + SUBMERGE, 5.5))
RATE = Curve((0, 0.30), (2, 0.42), (4, 0.50), (6, 0.50), (7.1, 0.42), (8.2, 0.42), (9.0, 0.48), (10, 0.54), (12, 0.61), (S0, 1.0 / STROKE), (S1, 1.0 / STROKE),
             (31.0, 0.56), (END, 0.46), (END + SUBMERGE, 0.5))

# how far his model's origin (its hips are 7 units under it) is above the water, blocks
# ...and how much higher than the film has him he comes up out of it, breaching (the owner's: a bit higher)
BREACH = Curve((6.0, 0.0), (7.15, 9.0), (7.6, 7.6), (8.7, 0.0))
RISE = Curve((0, -41.5), (1, -41.2), (2, -40.7), (3, -40.0), (3.9, -39.4), (4.2, -38.2), (4.8, -34.4), (5.4, -30.8), (5.9, -28.4), (6.3, -21.5), (6.7, -13.6), (7.1, -10.2),
             (7.4, -9.6), (7.9, -8.8), (8.5, -7.8), (9.1, -7.4), (9.5, -7.4), (10.1, -5.8), (11.0, -4.2), (S0, -3.4), (S1, -3.4),
             (29.6, -3.0), (30.0, -2.4), (30.4, -0.6), (30.75, 0.4), (31.0, 0.0), (31.4, -2.6), (31.9, -6.6), (32.4, -9.0), (END, -9.6),
             (END + SUBMERGE, -19.5))

# his whole body thrown ahead of where he's swimming as he lunges, and drawn back after (units; - ahead)
SURGE = Curve((29.0, 0), (29.7, 2.5), (30.05, 1.5), (30.45, -9), (30.75, -15), (31.0, -16.5), (31.5, -14), (END, 0))

_PHASE = [0.0]
_STEP = 0.01


def phase(t):
    """Strokes of his tail so far, shifted so the loop starts at a whole one."""
    n = int(round((END + SUBMERGE + 1.0) / _STEP))
    if len(_PHASE) == 1:
        for i in range(n):
            _PHASE.append(_PHASE[-1] + RATE((i + 0.5) * _STEP) * _STEP)
        at = _PHASE[int(round(S0 / _STEP))]
        for i in range(n + 1):
            _PHASE[i] -= at
    x = min(max(t, 0.0) / _STEP, n - 1.0)
    i = int(x)
    return _PHASE[i] + (_PHASE[i + 1] - _PHASE[i]) * (x - i)


# animation.gojira.swim's tail, joint by joint (its middle)
SWIM_TAIL = (-22.8, -22.8, -22.8, -22.8, 1.6, 15.0)


def motion(t):
    """(his pose, his model's origin above the water in blocks) t seconds in."""
    p = Pose()
    w = TAU * phase(t)
    sweep = SWEEP(t)
    fast = window(t, 9.6, S0, S1, 30.4)
    bob = math.sin(2.0 * w)
    p.pos('Root', 0.0, -46.0, SURGE(t))
    p.rot('Root', ROOT(t) + 0.7 * fast * bob, 0.35 * sweep * math.sin(w + 0.7), 0.25 * sweep * math.sin(w + 0.4))
    # (his chest kept from swinging with his hips: his fins stay up, his head goes straight at her)
    p.rot('Metalbody', LOW(t), -0.12 * sweep * math.sin(w + 0.5), -0.10 * sweep * math.sin(w + 0.3))
    p.rot('Chest', CHEST(t) - 0.4 * fast * bob, -0.10 * sweep * math.sin(w + 0.3), -0.10 * sweep * math.sin(w + 0.1))
    p.rot('Neck', NECK(t) - 0.3 * fast * bob, -0.05 * sweep * math.sin(w + 0.4), 0.0)
    p.pos('neck2', 0.0, 0.0, -REACH(t))
    p.rot('neck2', NECK2(t), -0.04 * sweep * math.sin(w + 0.3), 0.0)
    p.rot('Head', HEAD(t) - 0.2 * fast * bob, -0.04 * sweep * math.sin(w + 0.2), 0.0)
    p.rot('Jew', JAW(t))
    p.arms((ARM(t), 0.0, OUT(t)), (FORE(t), 0.0, 0.0), (0.3 * ARM(t), 0.0, 0.0), 10.0 - 0.8 * max(0.0, OUT(t)))
    p.rot('Left_arm', -0.35 * FLING(t), 0.0, -FLING(t))
    p.rot('bone4', -0.55 * FLING(t), 0.0, -0.35 * FLING(t))
    kick = 0.32 * sweep * math.sin(w - 0.6)
    p.rot('Leg', THIGH(t) + kick)
    p.rot('Leg2', THIGH(t) - kick)
    p.rot('Leg_bone', SHIN(t) + 0.6 * kick)
    p.rot('Leg_bone2', SHIN(t) - 0.6 * kick)
    p.rot('Foot', FOOT(t))
    p.rot('Foot2', FOOT(t))
    for i, bone in enumerate(TAIL):
        # each joint a little after the one before it, and further: the stroke running down his tail
        lift = LIFT(t - 0.06 * i) if t > 0.6 else LIFT(t)
        p.rot(bone, SWIM_TAIL[i] * lift, sweep * (0.45 + 0.23 * i) * math.sin(w - 0.62 * i), 0.0)
    return p, RISE(t) + BREACH(t) + 0.35 * fast * math.sin(2.0 * w + 0.8)


def ambush(t):
    """Lying in wait: as his approach starts, his tail hardly stirring."""
    p, _ = motion(0.0)
    for i, bone in enumerate(TAIL):
        p.rot(bone, 0.0, 1.4 * math.sin(TAU * t / 4.0 - 0.5 * i) + 1.4 * math.sin(0.5 * i), 0.0)
    p.rot('Chest', 0.8 * math.sin(TAU * t / 4.0))
    return p


# clip: from, to (seconds of the chase), keys a second
CLIPS = [('underwater_approach', 0.0, 4.0, 10), ('dorsal_reveal', 4.0, 6.0, 15), ('surface_breach', 6.0, 8.0, 20),
         ('forward_dive', 8.0, 10.0, 20), ('swim_acceleration', 10.0, S0, 10), ('high_speed_swim', S0, S0 + STROKE, 20),
         ('bite_prepare', 29.0, 30.0, 20), ('bite_lunge', 30.0, 30.75, 20), ('bite_snap', 30.75, 31.25, 40),
         ('bite_recovery', 31.25, END, 20), ('submerge', END, END + SUBMERGE, 10)]


def cut(name, a, b, fps):
    loop = name == 'high_speed_swim'
    return bake(lambda t: motion(a + t)[0], b - a, fps=fps, loop=loop, hold=not loop)


# ------------------------------------------------------------------ where things are on him

def meshes():
    bones, tw, th = rp.load_geo(GEO)
    import numpy as np
    out = {}
    for b in bones:
        pts = []
        for c in b.get('cubes', []):
            m = np.eye(4)
            if 'rotation' in c:
                px, py, pz = c.get('pivot', [0, 0, 0])
                rx, ry, rz = c['rotation']
                m = rp.about_pivot([-px, py, pz], rp.rot_matrix(math.radians(-rx), math.radians(-ry), math.radians(rz)))
            for _, corners, _ in rp.face_list(c, tw, th):
                pts.append((m @ np.c_[corners, np.ones(4)].T).T[:, :3])
        if pts:
            out[b['name']] = np.concatenate(pts)
    return bones, out


def points(bones, mesh):
    """Named points on him: {name: [bone, x, y, z]}, in the model's own space (x to his left as the file has it, y up, -z
    ahead), to be carried by the bone. Fins by their tips: the point of each furthest from its root."""
    import numpy as np
    pivots = {b['name']: np.array([-b['pivot'][0], b['pivot'][1], b['pivot'][2]], float) for b in bones}
    rest = rp.bone_matrices(bones, {})
    out = {}

    def put(name, bone, p):
        out[name] = [bone, round(float(-p[0]), 3), round(float(p[1]), 3), round(float(p[2]), 3)]

    head, jaw = mesh['Head'], mesh['Jew']
    turned = {n: (rest[n] @ np.c_[mesh[n], np.ones(len(mesh[n]))].T).T[:, :3] for n in mesh}
    mid = lambda pts, sel: np.array([0.0, pts[sel][:, 1].mean(), pts[sel][:, 2].mean()])
    # his face straight ahead with the jaws shut, as his model has it (its Head is turned 22.5 degrees down by its neck's -22.5)
    front = head[:, 2] < head[:, 2].min() + 1.0
    put('snout', 'Head', np.array([0.0, head[front][:, 1].mean(), head[:, 2].min()]))
    top = turned['Head'][:, 1] > turned['Head'][:, 1].max() - 0.8
    put('crown', 'Head', mid(head, top))
    # the biting edges: along his upper teeth and his lower, from the front of his mouth to its corner
    jf = jaw[:, 2] < jaw[:, 2].min() + 1.0
    lower = np.array([0.0, jaw[jf][:, 1].max(), jaw[:, 2].min() + 0.5])
    put('lower_teeth', 'Jew', lower)
    put('chin', 'Jew', np.array([0.0, jaw[jf][:, 1].min(), jaw[:, 2].min() + 0.5]))
    put('upper_teeth', 'Head', np.array([0.0, head[front][:, 1].min(), head[:, 2].min() + 0.5]))
    muzzle = head[:, 2] < head[:, 2].min() + 4.0
    put('snout_top', 'Head', np.array([0.0, head[muzzle][:, 1].max(), head[:, 2].min() + 2.0]))
    put('hinge', 'Head', pivots['Jew'])
    put('throat', 'neck2', pivots['neck2'])
    put('neck', 'Neck', pivots['Neck'])
    chest = mesh['Chest']
    ahead = turned['Chest'][:, 2] < turned['Chest'][:, 2].min() + 2.0
    put('chest', 'Chest', mid(chest, ahead))
    put('hips', 'Body', pivots['Body'])
    for name, arm in (('shoulder_right', 'Right_arm'), ('shoulder_left', 'Left_arm')):
        put(name, arm, pivots[arm])
    for name, hand in (('hand_right', 'Finger'), ('hand_left', 'Finger2')):
        put(name, hand, mesh[hand].mean(0))
    for i, bone in enumerate(TAIL):
        put('tail_%d' % i, bone, pivots[bone])
    tip = mesh['bone18']
    put('tail_tip', 'bone18', mid(tip, tip[:, 2] > tip[:, 2].max() - 1.0))
    for n in sorted(mesh):
        if n[0] == 'T' and n[1:].isdigit():
            r = np.linalg.norm(mesh[n] - pivots[n], axis=1)
            put('fin_' + n[1:], n, mesh[n][r.argmax()])
            put('root_' + n[1:], n, pivots[n])
        elif n == 'T':
            r = np.linalg.norm(mesh[n] - pivots[n], axis=1)
            put('fin_1', n, mesh[n][r.argmax()])
            put('root_1', n, pivots[n])
    return out


def extents(bones, mesh, pose, rise):
    """{bone: ((side), (up from the water), (ahead)) in blocks}."""
    import numpy as np
    m = rp.bone_matrices(bones, pose)
    out = {}
    for n, pts in mesh.items():
        if n == 'B':
            continue
        q = (m[n] @ np.c_[pts, np.ones(len(pts))].T).T[:, :3] * UNIT
        out[n] = ((q[:, 0].min(), q[:, 0].max()), (q[:, 1].min() + rise, q[:, 1].max() + rise), (-q[:, 2].max(), -q[:, 2].min()))
    return out


def measure():
    bones, mesh = meshes()
    fins = [n for n in mesh if n[0] == 'T' and n[1:2].isdigit() or n == 'T']
    print(' time   rise | crown  snout  chest  shoulders  hips  feet | highest fins              | snout ahead')
    times = [i * 0.25 for i in range(int((END + SUBMERGE) / 0.25) + 1) if not 14.0 < i * 0.25 < 28.9]
    for t in times:
        pose, rise = motion(t)
        e = extents(bones, mesh, pose, rise)
        m = rp.bone_matrices(bones, pose)
        import numpy as np
        at = lambda b, q: (m[b] @ np.array([q[0], q[1], q[2], 1.0]))[:3]
        by = {b['name']: b for b in bones}
        hip, nk = at('Body', by['Body']['pivot']), at('Neck', by['Neck']['pivot'])
        torso = math.degrees(math.atan2(nk[1] - hip[1], -(nk[2] - hip[2])))
        face = m['Head'][:3, :3] @ np.array([0.0, 0.0, -1.0])
        look = math.degrees(math.atan2(face[1], -face[2]))
        order = sorted(fins, key=lambda n: -e[n][1][1])[:4]
        print('%6.2f %6.1f | %5.1f  %5.1f  %5.1f  %5.1f %5.1f  %5.1f %5.1f | %-26s | %5.1f | torso %4.0f face %4.0f jaws %3.0f' % (
            t, rise, e['Head'][1][1], e['Head'][1][0], e['Chest'][1][1], e['Right_arm'][1][1], e['Left_arm'][1][1], e['Body'][1][1],
            min(e['Foot'][1][0], e['Foot2'][1][0]), ' '.join('%s:%.1f' % (n, e[n][1][1]) for n in order), e['Head'][2][1], torso, look, JAW(t)))


def main():
    with open(ANIMATIONS) as f:
        data = json.load(f)
    clips = data['animations']
    clips[PRE + 'ambush'] = bake(ambush, 4.0, fps=5, loop=True)
    rises = {'ambush': [round(RISE(0.0), 3)]}
    for name, a, b, fps in CLIPS:
        clips[PRE + name] = cut(name, a, b, fps)
        n = int(round((b - a) * 20))
        rises[name] = [round(motion(a + (b - a) * i / n)[1], 3) for i in range(n + 1)]
    with open(ANIMATIONS, 'w') as f:
        json.dump(data, f, separators=(',', ':'))
        f.write('\n')
    bones, mesh = meshes()
    os.makedirs(DATA, exist_ok=True)
    with open(os.path.join(DATA, 'motion.json'), 'w') as f:
        json.dump({'made by': 'tools/make_emily_chase_animations.py', 'rise': rises, 'points': points(bones, mesh)}, f, indent=1)
        f.write('\n')
    print('wrote', ', '.join(['ambush'] + [c[0] for c in CLIPS]))


if __name__ == '__main__':
    measure() if '--measure' in sys.argv else main()
