#!/usr/bin/env python3
"""
Builds Ghidorah, the one-headed wyvern: GeckoLib model, texture and animations, the mod's own (every cube, texel and
keyframe generated here), and the meteor it arrives in (its shell is part of the same model: meteor_* bones, shown
only in its entrance).

    python3 tools/make_wyvern.py                  (writes geo/entity/ghidorah.geo.json, textures/entity/ghidorah.png
                                                    and ghidorah_glow.png, animations/entity/ghidorah.animation.json)
    python3 tools/make_wyvern.py --preview DIR    (and pictures: side, front three-quarter, ground level, scale)
    python3 tools/make_wyvern.py --docs           (and docs/ghidorah_preview.png and docs/ghidorah_scale.png)
    python3 tools/make_wyvern.py --bbmodel PATH   (and an editable Blockbench project of it)

A wyvern after the owner's reference picture: one head on one long neck, two wing-arms it walks on, two powerful hind
legs and one curling tail. A broad, low-slung body (the belly hangs lowest between the legs, below the wing
shoulders; the ribs widest at the shoulders, narrowing to the hips); a back that runs level and a neck that rises
steeply from it, curving forward at the top; a small wedge of a skull with a heavy brow, short muzzle and long horns
swept back almost level; a hinged jaw with uneven teeth and a tongue; overlapping bronze scutes down the throat; an
irregular ridge of short spines along the back; and a tail that tapers, curls up behind and ends in a hooked cluster
of thorns.

Bedrock geometry, as tools/make_ghidorah.py (whose builder this uses): the front is -z, its right -x (_r; _l is
the mirror image), y up, in model units. Authored in its bind pose with the wings spread (their membranes are pinned
between the wing's bones and stretched to any pose of them by solve_webs); every pose, standing included, is an
animation. Texture: 2 texels a unit, 4 on the face and throat (close-ups), 1024 x 1024.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402
import make_ghidorah as mg  # noqa: E402
import flight_wings as fw  # noqa: E402
from make_ghidorah import Model, unit, euler, chain, scallops, symmetric, vnoise, hexc, mix, cell_hash, \
    polygon_mask, face_corners, NORMALS, F, G4, align_svd, unwrap, Pose, smooth, window  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'godzillaminusone')
GEO = os.path.join(ASSETS, 'geo', 'entity', 'ghidorah.geo.json')
TEXTURE = os.path.join(ASSETS, 'textures', 'entity', 'ghidorah.png')
GLOW = os.path.join(ASSETS, 'textures', 'entity', 'ghidorah_glow.png')
ANIMS = os.path.join(ASSETS, 'animations', 'entity', 'ghidorah.animation.json')

TEX = 1024
DENSITY = 2.0
CLOSE_UP = 4.0          # texels a unit on the face and throat
CLOSE_KINDS = {'face', 'throat', 'brow', 'eye', 'socket', 'tooth', 'tongue', 'mouth', 'horn', 'nostril', 'lip', 'gum'}
EYE_DENSITY = 9.0       # texels a unit on its eyes (an iris and a slit of a pupil)
WEB_Z = -6.0            # the wings' plane, spread

# ---------------------------------------------------------------- body
# (the hips over the hind legs, the shoulders over the wing-arms; the belly hangs between them)
HIP = (-10.0, 30.0, 24.0)
KNEE = (-12.5, 19.0, 13.0)
HOCK = (-12.5, 8.0, 27.0)
BALL = (-12.5, 2.0, 21.0)
BACK_TILT = (-10, 0, 0)     # (its back, sloping down from the shoulders to the hips)


def bumps(m, bone, centre, half, faces, n, seed, size=(1.2, 2.6), kind='osteo', side=-1.0):
    """Raised armoured lumps (osteoderms) scattered over faces of a box (centre, half its size): faces of '+y', '-x'
    ('+x' on its left), '+z', '-z'; half sunk into it, each turned a little its own way, uneven in size. side -1: its
    right half only (the body's bones mirror them onto the left)."""
    rng = np.random.default_rng(seed)
    c, hs = np.asarray(centre, float), np.asarray(half, float)
    size = (size[0] * 1.25, size[1] * 1.3)
    for k in range(n):
        f = faces[k % len(faces)]
        u, v = rng.uniform(-0.85, 0.85, 2)
        p = c.copy()
        axis = {'x': 0, 'y': 1, 'z': 2}[f[1]]
        sgn = 1.0 if f[0] == '+' else -1.0
        others = [i for i in range(3) if i != axis]
        p[others[0]] += u * hs[others[0]]
        p[others[1]] += v * hs[others[1]]
        p[axis] += sgn * hs[axis]
        if side < 0 and p[0] > -0.6:
            p[0] = -abs(p[0]) - 0.6 - rng.uniform(0, hs[0] * 0.5)
        a = rng.uniform(*size)
        dims = np.array([a, a, a]) * rng.uniform(0.7, 1.15, 3)
        dims[axis] = a * rng.uniform(0.35, 0.6)
        m.cbox(bone, p, dims, kind, tuple(rng.uniform(-16, 16, 3).round(1)))


def body(m):
    root = m.bone('root', None, (0, 0, 0))
    pelvis = m.bone('pelvis', root, (0, 31, 22))
    # hips: broad, the thighs' roots; narrowing into the tail
    m.cbox(pelvis, (0, 31.0, 25.0), (19.0, 13.0, 15.0), 'hide')
    m.cbox(pelvis, (0, 33.5, 31.0), (14.0, 10.0, 8.0), 'hide', (-14, 0, 0))
    m.cbox(pelvis, (-7.5, 30.0, 25.0), (7.0, 12.0, 13.0), 'pebble', (0, 0, 6))
    m.cbox(pelvis, (0, 37.6, 24.0), (11.0, 2.4, 13.0), 'armor', (-4, 0, 0))
    # (0.2.0) osteoderms over its hips, and on the outsides of them, over the thighs' roots
    bumps(m, pelvis, (0, 31.0, 25.0), (9.5, 6.5, 7.5), ('+y', '-x', '+y'), 10, 11, (1.4, 2.8))
    symmetric(m, pelvis, 0.0)
    belly = m.bone('belly', pelvis, (0, 32, 14))
    # the belly: low-slung, hanging deepest between the legs (below the wing shoulders)
    m.cbox(belly, (0, 26.0, 10.0), (22.0, 18.0, 24.0), 'hide', (4, 0, 0))
    m.cbox(belly, (0, 19.5, 9.0), (17.0, 6.0, 20.0), 'belly', (4, 0, 0), grad='belly')
    m.cbox(belly, (0, 16.8, 9.0), (12.0, 2.0, 15.0), 'belly', (4, 0, 0), grad='belly')
    m.cbox(belly, (-9.8, 26.0, 10.0), (3.0, 12.0, 20.0), 'hide', (4, 0, -6))
    # its back, from the shoulders down to the hips (level with both: the spines along it stand on it, not over a
    # gap above the belly), and the armour down the middle of it
    m.cbox(belly, (0, 37.0, 9.0), (20.0, 10.0, 24.0), 'hide', BACK_TILT)
    m.cbox(belly, (0, 41.6, 8.5), (13.0, 2.4, 23.0), 'armor', BACK_TILT)
    m.cbox(belly, (-8.6, 38.0, 9.0), (4.0, 7.0, 21.0), 'pebble', (BACK_TILT[0], 0, -10))
    # (0.2.0) lumps of armour along its back either side of the spines, scales down its flanks
    bumps(m, belly, (-5.5, 41.2, 9.0), (4.0, 1.0, 11.0), ('+y',), 9, 12, (1.3, 2.4))
    bumps(m, belly, (-10.2, 30.0, 9.0), (1.0, 6.0, 10.0), ('-x',), 8, 13, (1.2, 2.0), kind='armor')
    symmetric(m, belly, 0.0)
    chest = m.bone('chest', belly, (0, 34, -4))
    # the rib cage: widest at the shoulders, deep; the shoulders' muscle humps above it
    m.cbox(chest, (0, 32.0, -8.4), (30.0, 20.0, 23.8), 'hide', (-4, 0, 0))              # (0.2.0: deeper)
    m.cbox(chest, (0, 25.0, -12.0), (20.0, 8.0, 16.0), 'belly', (-8, 0, 0), grad='belly')
    m.cbox(chest, (-12.0, 39.8, -9.0), (11.0, 10.0, 14.0), 'pebble', (-4, 0, -14))     # shoulder (0.2.0: heavier)
    m.cbox(chest, (-15.2, 35.0, -9.0), (5.6, 11.0, 13.0), 'pebble', (-4, 0, -24))
    # (0.2.0) the shoulders' armour: big plates layered over the muscle, raised bony lumps and small points among
    # them, back towards the wings' roots
    for k, (c, sz, r) in enumerate((((-11.0, 45.0, -12.0), (5.5, 1.6, 5.0), (-8, 10, -18)),
                                     ((-14.6, 43.4, -7.2), (4.8, 1.5, 5.4), (-4, -6, -30)),
                                     ((-9.4, 45.4, -5.6), (4.4, 1.4, 4.6), (6, 12, -12)),
                                     ((-17.2, 39.6, -11.8), (1.6, 5.0, 5.2), (0, 8, -20)),
                                     ((-16.8, 40.2, -4.8), (1.5, 4.4, 4.6), (4, -10, -24)),
                                     ((-13.0, 44.4, -15.0), (4.0, 1.3, 3.6), (-14, 4, -16)))):
        m.cbox(chest, c, sz, 'osteo', r)
    bumps(m, chest, (-13.0, 41.5, -9.0), (4.5, 4.0, 6.5), ('+y', '-x', '+y', '-z'), 14, 21, (0.9, 1.8), kind='armor')
    for k, (c, tip) in enumerate((((-12.4, 45.6, -9.4), (-13.4, 47.8, -6.2)), ((-15.8, 43.2, -12.6), (-17.6, 44.6, -9.6)),
                                   ((-10.2, 45.8, -14.4), (-10.8, 47.6, -11.6)))):
        m.spike(chest, c, tip, 1.1 - 0.1 * k, 'spine', steps=2)
    # a ridge down its breastbone, the chest's muscle either side of it
    m.rod(chest, (0, 27.0, -21.4), (0, 40.0, -23.6), 2.2, 1.4, 'armor')
    m.cbox(chest, (-5.6, 33.0, -21.0), (7.0, 9.0, 2.6), 'hide', (-14, 6, 8))
    m.cbox(chest, (0, 42.0, -6.0), (16.0, 4.0, 18.0), 'armor', (-4, 0, 0))             # the back between them
    m.cbox(chest, (0, 34.0, -19.0), (18.0, 14.0, 6.0), 'hide', (-14, 0, 0))            # the breast
    for k in range(4):                                                                    # ribs, ridged
        m.cbox(chest, (-14.6, 33.0 - k * 1.2, -12.0 + k * 4.6), (1.6, 13.0 - k, 3.0), 'armor', (-4, 0, -6))
    # (0.2.0) round the root of its neck: thick lumps
    bumps(m, chest, (-6.0, 41.0, -16.0), (3.0, 2.0, 3.0), ('+y', '-z', '-x'), 6, 22, (1.4, 2.4))
    symmetric(m, chest, 0.0)
    return root, pelvis, belly, chest


def back_spines(m, pelvis, chest):
    """An irregular ridge of sharp spines down the back, leaning back, on wide roots: the tallest over the shoulder
    blades where the neck rises, middling and uneven along the back, smaller to the tail; a row of smaller ones
    either side of it, uneven too (0.2.0: more of them, taller at the shoulders)."""
    sp = m.bone('back_spines', chest, (0, 44, -8))
    rows = [(-16.0, 45.0, 5.4, -14.0), (-13.4, 44.8, 8.2, 0.0), (-10.6, 44.6, 6.6, 4.0), (-8.0, 44.5, 8.8, -6.0),
            (-5.2, 44.3, 5.6, 8.0), (-2.6, 44.1, 6.8, -3.0), (0.2, 43.8, 4.6, 6.0), (3.0, 43.4, 5.8, 2.0),
            (5.6, 43.0, 3.8, -8.0), (8.2, 42.4, 4.6, 5.0)]
    for z, y, h, lean in rows:
        a = math.radians(lean)
        m.spike(sp, (0.0, y - 0.4, z), (math.sin(a) * h * 0.3, y + h, z + h * 0.6), 2.0 + h * 0.16, 'spine')
    for k, (dx, z, h) in enumerate(((-3.4, -14.2, 2.6), (3.0, -12.0, 2.0), (-3.2, -9.4, 2.4), (3.6, -7.0, 1.8),
                                    (-3.0, -4.4, 2.0), (3.2, -2.0, 1.5), (-3.6, 0.8, 1.7), (3.0, 3.6, 1.3),
                                    (-3.2, 6.2, 1.4), (3.4, 8.6, 1.2))):
        m.spike(sp, (dx, 43.8 - k * 0.15, z), (dx * 1.35, 43.8 - k * 0.15 + h, z + h * 0.6), 1.1, 'spine', steps=2)
        m.spike(sp, (-dx * 0.95, 43.7 - k * 0.15, z + 1.3), (-dx * 1.3, 43.7 - k * 0.15 + h * 0.7, z + 1.3 + h * 0.5), 0.9,
                'spine', steps=2)
    ps = m.bone('hip_spines', pelvis, (0, 38, 24))
    for z, y, h in ((12.0, 39.8, 3.4), (15.0, 39.6, 2.6), (18.5, 39.4, 3.0), (22.0, 39.0, 2.2), (25.4, 38.6, 2.6),
                    (28.6, 38.0, 1.8), (31.0, 37.2, 2.0)):
        m.spike(ps, (0.0, y - 0.3, z), (0.0, y + h, z + h * 0.75), 1.4 + h * 0.14, 'spine')
    for k, (dx, z, h) in enumerate(((-3.0, 16.6, 1.4), (3.2, 20.2, 1.2), (-3.4, 24.0, 1.3), (3.0, 27.4, 1.0))):
        m.spike(ps, (dx, 38.6 - k * 0.3, z), (dx * 1.3, 38.6 - k * 0.3 + h, z + h * 0.7), 0.9, 'spine', steps=2)


# ---------------------------------------------------------------- neck and head
NECK_BASE = (0.0, 38.0, -17.0)
NECK_L = 5.76                                  # (0.2.0: a tenth shorter than it was, 6.4)
NECK_FWD = [34, 26, 16, 8, 2, -2, 6, 22]       # degrees forward of straight up, per segment (its gentle top curve)
NECK_W = [13.8, 12.4, 11.0, 9.9, 9.2, 8.3, 7.6, 6.9]    # (0.2.0: thicker, most of all at its base)
HEAD_PITCH = 6.0
JAW_HINGE = (0.0, -1.6, 1.0)                   # from the head's pivot: near the back of the skull
MOUTH = (0.0, -1.2, -15.6)                     # its lightning comes from here
JAW_TIP = (0.0, -2.6, -14.0)                   # where its bite closes


def neck_points():
    return chain(NECK_BASE, [(NECK_L, mg.angles_dir(f, 0.0)) for f in NECK_FWD])


def neck(m, parent):
    pts = neck_points()
    name = None
    for i in range(len(pts) - 1):
        a, b = pts[i], pts[i + 1]
        name = m.bone('neck_%d' % (i + 1), parent, a)
        d = unit(b - a)
        w = NECK_W[i]
        front = unit(np.cross(d, (1.0, 0.0, 0.0)))     # towards the throat (-z, as it rises)
        back = -front
        # the neck: thick at the chest, tapering; each segment overlapping the next (no gap when it turns)
        m.rod(name, a, b, w, w * 0.92, 'hide', ext=1.6)
        # rougher, darker hide down its sides; a ridge of scales down the back of it
        across = unit(np.cross(d, front))
        for sgn in (1.0, -1.0):
            m.rod(name, a + across * sgn * w * 0.4 + back * w * 0.1, b + across * sgn * w * 0.4 + back * w * 0.1,
                  w * 0.36, w * 0.8, 'pebble', ext=0.6)
        m.rod(name, a + back * w * 0.42, b + back * w * 0.42, w * 0.4, w * 0.3, 'armor', ext=0.2)
        mid = (a + b) / 2
        L = float(np.linalg.norm(b - a))
        # (0.2.0) a ridge of sharp spines down the back of it, bigger towards the shoulders, leaning back; uneven
        tall = 1.3 + (7 - i) * 0.32 + (0.4 if i % 3 == 1 else 0.0)
        m.spike(name, mid + back * w * 0.45, mid + back * (w * 0.5 + tall) - d * tall * 0.45, 1.0 + (7 - i) * 0.09,
                'spine', steps=3 if i < 4 else 2)
        # scales overlapping down its sides, larger at its base; two rows of small spikes pointing back down it
        for sgn in (1.0, -1.0):
            for f, big in ((0.25, 1.0), (0.72, 0.85)):
                q = a + (b - a) * f + across * sgn * w * 0.47 + back * w * 0.05
                m.rod(name, q, q + d * L * 0.42, w * 0.3 * big, 0.6, 'armor', across=front)
            size = 0.55 + (7 - i) * 0.06
            for off, tilt in ((0.28, 0.25), (-0.05, -0.1)):
                q = mid + across * sgn * w * 0.44 + back * w * off
                m.spike(name, q, q + across * sgn * size * 1.1 + back * tilt * size - d * size * 1.6, size * 0.9,
                        'spine', steps=2)
        # the throat: overlapping horizontal bronze scutes from chest to jaw, each a little proud of the one above,
        # their outer edges running into the darker hide
        for k in range(2):
            f0, f1 = k * 0.5, k * 0.5 + 0.62
            p0 = a + (b - a) * f0 + front * (w * 0.46)
            p1 = a + (b - a) * f1 + front * (w * 0.46 + 0.35)
            m.rod(name, p0, p1, w * 0.74, 1.1, 'throat', grad='throat')
            # (0.2.0) each with a raised middle
            m.rod(name, p0 + front * 0.45 + d * 0.15, p1 + front * 0.45 - d * 0.2, w * 0.36, 0.9, 'throat', grad='throat')
        if i == 0:
            for sgn in (1.0, -1.0):
                for k, (f, o) in enumerate(((0.2, 0.3), (0.55, 0.45), (0.3, -0.15))):
                    q = a + (b - a) * f + across * sgn * w * 0.5 + back * w * o
                    m.cbox(name, q, (2.2 - 0.3 * k, 1.8, 2.4), 'osteo', (8 * k, 12 * sgn, 6 * k))
        parent = name
    return name, pts[-1], unit(pts[-1] - pts[-2])


# the skull, from the back of it forwards: (front z, back z, half its width, its top) -- broad across the cranium and
# the jaw muscles, narrowing in steps to a tapered muzzle (0.2.0: before, a box of a cranium on a square muzzle)
SKULL = [(-9.0, -5.0, 3.8, 4.2), (-12.4, -8.8, 3.1, 3.4), (-15.0, -12.2, 2.6, 2.7), (-16.4, -14.8, 2.3, 2.0)]
# the lower jaw, likewise: (front z, back z, half its width); its top a little below the lip, a gap the teeth show in
JAW = [(-15.2, -12.2, 1.85), (-12.6, -8.2, 2.3), (-8.6, -2.2, 2.9)]
JAW_TOP = -2.3
EYE = (3.25, 2.3, -9.3)                        # (its right eye's centre is at -x)
EYE_OUT = 30.0                                 # degrees outwards of straight ahead its eyes look


def skull_half(z):
    """Half the upper jaw's width at z (its lip's edge)."""
    for z0, z1, half, _ in SKULL:
        if z0 <= z <= z1:
            return half
    return 3.8 if z > -5.0 else 2.3


def jaw_half(z):
    for z0, z1, half in JAW:
        if z0 <= z <= z1:
            return half
    return 2.9 if z > -2.2 else 1.85


def head(m, parent, at):
    """A wedge of a skull, authored level and facing forward (-z), pitched down a little by its bone: broad at the
    back across the cranium, cheekbones and jaw muscles, tapering in steps to a muzzle that curves down a little at
    its tip; eyes set forward under heavy brows (both seen from in front), a ridge down the nose, recessed nostrils;
    backswept spikes off the cheeks; uneven, pointed, interlocking teeth, two long fangs over the chin; two long horns
    swept back almost level from thick roots; its jaw hinged near the back of the skull."""
    h = m.bone('head', parent, at, (HEAD_PITCH, 0, 0))
    P = np.array(at, float)

    def B(o, s, kind='face', rot=None, **kw):
        o = np.asarray(o, float)
        return m.box(h, P + o, s, kind, rot, P + o + np.asarray(s) / 2 if rot else None, **kw)

    def R(a, b, w, hh=None, kind='face', **kw):
        return m.rod(h, P + np.asarray(a, float), P + np.asarray(b, float), w, hh, kind, **kw)

    def S(a, b, w, kind='horn', steps=2):
        m.spike(h, P + np.asarray(a, float), P + np.asarray(b, float), w, kind, steps=steps)

    # the skull: the cranium (wider than it was), the back of it into the neck, then narrowing forwards
    B((-4.6, -1.0, -5.4), (9.2, 5.9, 7.6))
    B((-3.9, -0.6, 1.6), (7.8, 4.6, 3.2), 'pebble')
    for z0, z1, half, top in SKULL:
        rot = (6, 0, 0) if z0 < -16.0 else None
        B((-half, -0.9, z0), (2 * half, top + 0.9, z1 - z0), 'face', rot)
        # the lip along it (a little proud, over the lower jaw), and the palate inside, dark, the gums at its edges
        B((-half - 0.1, -1.2, z0), (2 * half + 0.2, 1.0, z1 - z0), 'lip', rot)
        B((-half + 0.55, -1.32, z0 + 0.1), (2 * half - 1.1, 0.14, z1 - z0 - 0.2), 'mouth')
        for sgn in (-1.0, 1.0):
            B((sgn * (half - 0.32) - 0.28, -1.36, z0 + 0.1), (0.56, 0.18, z1 - z0 - 0.2), 'gum')
    # the cheekbones and jaw muscles: the widest of it, under and behind the eyes
    for sgn in (-1.0, 1.0):
        m.cbox(h, P + (sgn * 4.55, 0.5, -3.6), (1.9, 3.8, 6.6), 'brow', (0, sgn * 10, 0))
        R((sgn * 3.4, 0.9, -9.6), (sgn * 5.2, 1.2, -3.0), 1.5, 1.3, 'brow')                  # the ridge of the cheek
        R((sgn * 4.4, -0.6, -6.4), (sgn * 5.0, -0.8, -1.4), 1.1, 0.9, 'armor')               # under it
    # a ridge down the nose, from between the brows to the tip; bony bumps along it
    R((0.0, 2.4, -16.4), (0.0, 4.25, -7.8), 1.25, 0.6, 'brow')
    for k, (z, y) in enumerate(((-15.0, 3.0), (-12.8, 3.7), (-10.6, 4.4))):
        B((-0.5 - (k % 2) * 0.1, y, z), (1.0 + (k % 2) * 0.2, 0.5, 1.1), 'armor')
    # the nostrils: recessed, angled, on the upper outer corners of the muzzle; raised rims round them
    for sgn in (-1.0, 1.0):
        m.cbox(h, P + (sgn * 1.45, 1.45, -16.35), (1.0, 0.6, 0.5), 'nostril', (0, sgn * 22, 0))
        m.cbox(h, P + (sgn * 1.45, 1.95, -16.15), (1.5, 0.45, 1.1), 'brow', (-8, sgn * 22, 0))
        m.cbox(h, P + (sgn * 2.05, 1.2, -15.9), (0.5, 0.8, 1.2), 'brow', (0, sgn * 22, 0))
        for k, (x, y, z) in enumerate(((1.9, 2.3, -13.6), (2.3, 2.6, -11.4), (2.0, 3.1, -10.2), (2.7, 1.6, -12.8))):
            B((sgn * x - 0.35, y - 0.25, z), (0.7 + 0.1 * (k % 2), 0.5, 0.8), 'armor')          # scales up to the eyes
    # the eyes: forward on the skull and turned to look ahead (EYE_OUT outwards), sunk in dark sockets under the brow
    for sgn in (-1.0, 1.0):
        e = np.array((sgn * EYE[0], EYE[1], EYE[2]))
        out = math.radians(EYE_OUT)
        look = np.array((sgn * math.sin(out), 0.0, -math.cos(out)))      # the way it looks
        R(e - look * 0.15, e - look * 1.0, 2.8, 1.75, 'socket')
        R(e, e - look * 0.6, 2.25, 1.2, 'eye')
        # a heavy upper lid over it, a lighter lower one
        R(e + (0, 0.7, 0) + look * 0.14, e + (0, 0.7, 0) - look * 0.9, 2.6, 0.42, 'brow')
        R(e + (0, -0.7, 0) + look * 0.05, e + (0, -0.7, 0) - look * 0.8, 2.3, 0.3, 'face')
    # the brows: heavy armoured ridges from the bridge of the nose, low over the inner eye, rising outwards and back
    # to the horns' roots, thicker as they go: a V down the middle of the face
    for sgn in (-1.0, 1.0):
        R((sgn * 0.7, 3.35, -11.6), (sgn * 3.7, 3.95, -8.2), 1.6, 1.25, 'brow')
        R((sgn * 3.5, 3.85, -8.6), (sgn * 4.2, 4.85, -4.4), 2.0, 1.5, 'brow')
        R((sgn * 4.0, 4.7, -4.8), (sgn * 3.4, 5.5, -0.2), 2.3, 1.8, 'brow')
        # smaller scales along the top of it, a few backward points on the forehead, bony lumps
        for k, (x, y, z) in enumerate(((1.9, 4.15, -10.0), (3.0, 4.45, -8.4), (3.9, 5.25, -6.4), (3.8, 5.9, -3.6))):
            B((sgn * x - 0.4, y, z), (0.8, 0.45, 1.0 + 0.2 * (k % 2)), 'armor', (0, sgn * 14, 0))
        S((sgn * 1.5, 4.8, -6.8), (sgn * 1.9, 5.9, -4.4), 0.7, 'horn')
        S((sgn * 2.6, 5.0, -4.6), (sgn * 3.0, 6.3, -2.0), 0.8, 'horn')
        B((sgn * 1.0 - 0.45, 4.85, -3.4 - (sgn > 0) * 0.6), (0.9, 0.5, 1.1), 'armor')
    m.cbox(h, P + (0.0, 4.05, -9.9), (1.3, 0.8, 2.4), 'brow', (-12, 0, 0))                   # the point of the V
    B((-0.55, 4.9, -6.2), (1.1, 0.5, 1.3), 'armor')
    # spikes off the cheeks, swept back towards the neck: one long, two middling, small ones round them
    for sgn in (-1.0, 1.0):
        S((sgn * 5.0, 0.8, -3.2), (sgn * 7.6, 0.1, 3.8), 1.4, 'horn', steps=3)
        S((sgn * 4.9, -0.5, -4.8), (sgn * 6.8, -1.8, 0.6), 1.0, 'horn')
        S((sgn * 4.8, 1.9, -4.4), (sgn * 6.6, 2.6, 0.8), 0.9, 'horn')
        S((sgn * 4.5, -1.3, -1.6), (sgn * 5.7, -2.6, 1.8), 0.65, 'horn')
        S((sgn * 4.4, 0.3, 0.4), (sgn * 5.4, -0.2, 3.0), 0.6, 'horn')
        for k, (y, z) in enumerate(((-0.8, -6.6), (0.2, -5.4), (-1.6, -3.4))):
            B((sgn * (4.7 + 0.1 * k) - 0.35, y, z), (0.7, 0.6, 0.9), 'armor', (0, sgn * 10, 0))
    # its horns: two long ones from thick roots at the back of the skull, swept back almost level, diverging a
    # little, curving up and out at their tips, ridged where they grew; two shorter above them
    for sgn in (-1.0, 1.0):
        base = P + (sgn * 3.0, 3.6, -0.4)
        mid = base + (sgn * 1.7, 1.2, 8.2)
        tip = mid + (sgn * 1.3, 2.4, 7.0)
        m.cbox(h, base + (0, -0.3, 0.6), (3.2, 3.0, 3.4), 'horn', (0, sgn * 8, 0), grad='spike')   # its root
        m.rod(h, base, mid, 2.6, 2.3, 'horn', ext=0.4, grad='spike')
        m.rod(h, mid - unit(mid - base) * 0.4, mid + (tip - mid) * 0.6, 1.8, 1.6, 'horn', grad='spike')
        m.spike(h, mid + (tip - mid) * 0.5, tip + unit(tip - mid) * 1.6, 1.3, 'horn', steps=2)
        # growth ridges round it (not the same on both)
        for f in ((0.32, 0.64) if sgn < 0 else (0.42, 0.78)):
            q = base + (mid - base) * f
            m.rod(h, q - unit(mid - base) * 0.25, q + unit(mid - base) * 0.25, 2.95 - f, 2.6 - f, 'armor')
        S((sgn * 2.0, 4.8, -2.0), (sgn * 3.1, 7.3, 4.2), 1.25, 'horn')
        # armoured scales where they come out of the skull
        for k, (x, y, z) in enumerate(((2.0, 4.9, -0.6), (4.1, 4.3, 0.2), (3.0, 3.2, 1.6))):
            B((sgn * x - 0.45, y, z), (0.9, 0.55, 1.2), 'armor', (0, sgn * (8 + 6 * k), 0))
    # its upper teeth: two long fangs at the front corners, hanging over the chin; small ones between them; uneven
    # teeth down each side, smaller to the back; outside the lower jaw, which is narrower, so they lap over it
    for sgn in (-1.0, 1.0):
        for x, L in ((0.55, 0.8), (1.35, 0.95)):
            S((sgn * x, -1.2, -16.05), (sgn * x * 0.97, -1.25 - L, -15.85), 0.45, 'tooth')
        S((sgn * 2.0, -1.2, -15.5), (sgn * 1.9, -3.45, -15.1), 0.62, 'tooth')          # the fang
        for k, (z, L) in enumerate(((-14.2, 1.5), (-13.0, 1.15), (-11.8, 1.4), (-10.6, 1.0), (-9.4, 1.2),
                                    (-8.2, 0.95), (-7.0, 0.8), (-5.8, 0.65))):
            x = skull_half(z) - 0.28
            S((sgn * x, -1.25, z), (sgn * x * 0.98, -1.25 - L, z + 0.28), 0.5 - 0.02 * k, 'tooth')
    # the jaw: hinged near the back of the skull, as long as the muzzle, narrowing forwards; heavy muscles at the
    # back of it; an angular jawline, small spikes under the chin
    J = P + np.asarray(JAW_HINGE)
    j = m.bone('jaw', h, J)

    def JB(o, s, kind='face', rot=None):
        o = np.asarray(o, float)
        return m.box(j, P + o, s, kind, rot, P + o + np.asarray(s) / 2 if rot else None)

    def JR(a, b, w, hh=None, kind='face', **kw):
        return m.rod(j, P + np.asarray(a, float), P + np.asarray(b, float), w, hh, kind, **kw)

    deep = {0: 1.6, 1: 1.8, 2: 2.0}
    for i, (z0, z1, half) in enumerate(JAW):
        JB((-half, JAW_TOP - deep[i], z0), (2 * half, deep[i], z1 - z0))
        JB((-half + 0.45, JAW_TOP - 0.1, z0 + 0.1), (2 * half - 0.9, 0.2, z1 - z0 - 0.2), 'mouth')     # its floor
        for sgn in (-1.0, 1.0):
            JB((sgn * (half - 0.25) - 0.22, JAW_TOP - 0.1, z0 + 0.1), (0.44, 0.22, z1 - z0 - 0.2), 'gum')
    JB((-3.7, -4.7, -3.4), (7.4, 3.4, 5.0))                        # the jaw muscles, under the cheeks
    JB((-1.1, JAW_TOP + 0.05, -13.2), (2.2, 0.4, 9.0), 'tongue')   # its tongue
    JB((-0.8, JAW_TOP + 0.05, -14.3), (1.6, 0.32, 1.2), 'tongue')
    JB((-1.5, -4.25, -14.6), (3.0, 0.4, 6.2), 'throat')            # under the chin: the scutes
    JB((-2.2, -4.45, -8.4), (4.4, 0.4, 6.0), 'throat')
    JB((-3.0, -4.9, -3.0), (6.0, 0.4, 4.6), 'throat')
    for sgn in (-1.0, 1.0):
        JR((sgn * 1.75, -3.8, -14.9), (sgn * 3.6, -4.6, -2.4), 0.6, 0.8, 'brow')               # the jawline
        JR((sgn * 3.5, -4.4, -3.6), (sgn * 3.9, -3.2, 0.8), 0.7, 0.9, 'brow')
        m.spike(j, P + (sgn * 0.8, -3.85, -14.0), P + (sgn * 1.0, -4.9, -13.2), 0.5, 'horn', steps=2)
        m.spike(j, P + (sgn * 2.0, -4.2, -9.6), P + (sgn * 2.3, -5.1, -8.6), 0.5, 'horn', steps=2)
        m.spike(j, P + (sgn * 3.2, -4.6, -4.0), P + (sgn * 3.8, -5.6, -2.6), 0.6, 'horn', steps=2)
        # its lower teeth: inside the upper ones, between them (interlocking), short (to the gap when it's shut)
        m.spike(j, P + (sgn * 1.4, JAW_TOP, -14.55), P + (sgn * 1.35, JAW_TOP + 0.92, -14.75), 0.52, 'tooth')   # canine
        for x, L in ((0.45, 0.6), (0.95, 0.7)):
            m.spike(j, P + (sgn * x, JAW_TOP, -14.85), P + (sgn * x, JAW_TOP + L, -15.0), 0.36, 'tooth')
        for k, (z, L) in enumerate(((-13.5, 0.82), (-12.3, 0.68), (-11.1, 0.8), (-9.9, 0.64), (-8.7, 0.74),
                                    (-7.5, 0.6), (-6.3, 0.55))):
            x = jaw_half(z) - 0.32
            m.spike(j, P + (sgn * x, JAW_TOP, z), P + (sgn * x * 0.97, JAW_TOP + L, z - 0.2), 0.42 - 0.015 * k, 'tooth')
    m.bone('mouth', h, P + np.asarray(MOUTH))
    m.bone('jaw_tip', j, P + np.asarray(JAW_TIP))
    return h


# ---------------------------------------------------------------- the wing-arms
SHOULDER = (-14.0, 40.0, -9.0)
ELBOW = (-38.0, 50.0, WEB_Z)
WRIST = (-68.0, 61.0, WEB_Z)
TIPS = [(-112.0, 50.0, WEB_Z), (-100.0, 22.0, WEB_Z), (-78.0, 6.0, WEB_Z)]
FLANK = (-14.0, 22.0, WEB_Z)


def web(m, name, parent, pivot, polygon):
    outer = m.bone(name, parent, pivot)
    skin = m.bone(name.replace('_r', '_skin_r'), outer, pivot)
    xs, ys = [q[0] for q in polygon], [q[1] for q in polygon]
    x0, x1, y0, y1 = min(xs), max(xs), min(ys), max(ys)
    c = m.box(skin, (x0, y0, WEB_Z), (x1 - x0, y1 - y0, 0.0), 'membrane')
    c['polygon'] = [(q[0], q[1]) for q in polygon]
    return outer


def wing(m, parent):
    S, E, W = map(np.array, (SHOULDER, ELBOW, WRIST))
    sh = m.bone('wing_shoulder_r', parent, S)
    m.cbox(sh, S + (-1.0, 1.0, 0.0), (9.2, 9.6, 10.2), 'pebble')                      # a muscular shoulder (0.2.0: more)
    m.cbox(sh, S + (-2.5, 4.4, 0.0), (6.6, 2.8, 8.8), 'armor', (0, 0, -16))
    bumps(m, sh, S + (-1.0, 1.0, 0.0), (4.6, 4.8, 5.1), ('+y', '-x', '-z', '+z'), 8, 31, (1.0, 1.9), side=0.0)
    up = m.bone('wing_upper_r', sh, S)
    m.rod(up, S, E, 6.4, 6.0, 'hide', ext=1.2)                                         # a substantial upper arm
    m.rod(up, S + (0, 2.6, 0), E + (0, 2.4, 0), 4.4, 3.0, 'pebble', ext=0.4)
    # (0.2.0) raised scales along the top of it, the muscle under it; a sharper elbow
    for k in range(5):
        q = S + (E - S) * (0.15 + 0.17 * k) + (0, 3.6 + (k % 2) * 0.3, -0.8 + (k % 3) * 0.8)
        m.cbox(up, q, (2.6 - 0.2 * k, 1.0, 2.0), 'armor', (0, 0, -18 + 6 * (k % 3)))
    m.rod(up, S + (0, -2.4, 0.6), E + (2.0, -2.2, 0.4), 3.6, 3.0, 'hide', ext=0.2)
    fo = m.bone('wing_fore_r', up, E)
    m.cbox(fo, E, (5.6, 5.6, 5.6), 'armor')                                            # the elbow
    m.spike(fo, E + (1.6, 1.2, 1.8), E + (3.8, 2.6, 5.6), 1.4, 'claw', steps=3)        # (0.2.0) a hooked spur on it
    m.cbox(fo, E + (0, -0.6, 0), (4.4, 4.4, 6.4), 'osteo', (8, 10, 0))
    m.rod(fo, E, W, 4.6, 4.2, 'bone', ext=0.6)
    m.rod(fo, E + (0, 2.0, 0), W + (0, 2.0, 0), 2.8, 2.2, 'armor', ext=0.2)
    ha = m.bone('wing_hand_r', fo, W)
    m.cbox(ha, W, (5.6, 5.4, 5.4), 'armor')                                            # a distinct wrist
    m.cbox(ha, W + (0.4, 2.0, 0.6), (3.6, 2.0, 4.0), 'osteo', (0, 12, -10))              # (0.2.0) its knuckles
    m.spike(ha, W + (0.6, 2.4, 2.0), W + (1.6, 3.6, 5.0), 0.9, 'claw', steps=2)
    # its claw (the thumb it walks on): forward and down off the wrist, hooked
    cl = m.bone('wing_claw_r', ha, W + (0, -1.0, -1.5))
    k1 = W + (-1.0, -4.0, -5.0)
    m.rod(cl, W + (0, -1.0, -1.5), k1, 2.4, 2.2, 'hide')
    m.spike(cl, k1, k1 + (-0.8, -2.2, -3.0), 1.8, 'claw', steps=2)
    fingers = []
    for i, T in enumerate(TIPS):
        T = np.array(T)
        f = m.bone('wing_finger%d_r' % (i + 1), ha, W)
        m.rod(f, W, W + (T - W) * 0.45, 2.8, 2.6, 'bone', ext=0.5)                    # long, tapering
        m.rod(f, W + (T - W) * 0.4, W + (T - W) * 0.8, 2.0, 1.9, 'bone')
        m.rod(f, W + (T - W) * 0.76, T, 1.3, 1.2, 'bone')
        m.cbox(f, W + (T - W) * 0.43, (3.2, 3.2, 3.2), 'armor')                       # a knuckle
        m.spike(f, W + (T - W) * 0.43 + (0, 1.2, 0), W + (T - W) * 0.43 + (0.6, 2.6, 1.6), 0.7, 'claw', steps=2)
        m.spike(f, T - unit(T - W) * 1.0, T + unit(T - W) * 2.6, 1.0, 'claw', steps=2)
        fingers.append(f)
    T1, T2, T3 = (np.array(t[:2]) for t in TIPS)
    W2, E2, S2, F2 = W[:2], E[:2], np.array(SHOULDER[:2]), np.array(FLANK[:2])
    web(m, 'wing_web1_r', ha, W, [W2, T1] + scallops(T1, T2, 2, 5.0))
    web(m, 'wing_web2_r', ha, W, [W2, T2] + scallops(T2, T3, 2, 4.4))
    web(m, 'wing_web3_r', ha, W, [W2, T3, E2])
    web(m, 'wing_web5_r', fo, E, [E2, T3] + scallops(T3, F2, 3, 4.0))
    web(m, 'wing_web4_r', parent, np.array([S[0], S[1], WEB_Z]), [S2, E2, F2])
    # where its membranes are pinned (bones of their own, no cubes: as it's drawn, client.render.WingWebs stretches
    # each membrane between them, from wherever the animation has put the wing)
    for i, f in enumerate(fingers):
        m.bone('wing_tip%d_r' % (i + 1), f, TIPS[i])
    m.bone('wing_elbow_r', up, E)
    m.bone('wing_flank_r', parent, FLANK)


# ---------------------------------------------------------------- legs and tail
def leg(m, parent):
    hip, knee, hock, ball = map(np.array, (HIP, KNEE, HOCK, BALL))
    th = m.bone('leg_thigh_r', parent, hip)
    # a thick thigh, tucked close to the belly
    m.rod(th, hip + (0.5, 2.0, 1.0), knee, 11.9, 13.0, 'hide', ext=1.6)                  # (0.2.0: heavier)
    m.rod(th, hip + (-5.0, 0.5, 1.0), knee + (-4.3, 2.4, 0.4), 8.6, 2.8, 'pebble', across=(0, 0, 1))
    # (0.2.0) big scales over the outside of the thigh, lumps among them
    for k in range(4):
        q = hip + (knee - hip) * (0.2 + 0.2 * k) + (-6.4 + 0.3 * k, 0.0, 1.2 - (k % 2) * 2.2)
        m.cbox(th, q, (1.4, 4.0 - 0.4 * k, 4.4 - 0.3 * k), 'armor', (0, 0, -8 - 4 * k))
    bumps(m, th, hip + (knee - hip) * 0.45 + (-5.4, 0, 0), (1.2, 4.0, 4.0), ('-x', '-z', '+y'), 7, 41, (1.1, 2.0),
          side=0.0)
    sh = m.bone('leg_shin_r', th, knee)
    m.cbox(sh, knee, (7.4, 7.0, 7.4), 'armor')                                         # the knee
    m.cbox(sh, knee + (0, 0.6, -3.4), (5.2, 4.6, 1.8), 'osteo', (-12, 0, 0))            # (0.2.0) its kneecap
    for sgn in (-1.0, 1.0):
        m.spike(sh, knee + (sgn * 3.6, 0.6, -0.6), knee + (sgn * 5.4, 1.4, 1.6), 0.8, 'spine', steps=2)
    m.rod(sh, knee, hock, 7.0, 6.4, 'hide', ext=1.0)
    m.rod(sh, knee + (0, 0.5, 2.4), hock + (0, 1.0, 2.6), 4.0, 2.2, 'armor')
    for k in range(3):                                                                  # plates down the shin
        q = knee + (hock - knee) * (0.2 + 0.3 * k)
        m.cbox(sh, q + (0, 0, -3.3), (4.4 - 0.4 * k, 3.0, 1.2), 'armor', (-30, 0, 0))
    ft = m.bone('leg_foot_r', sh, hock)
    m.cbox(ft, hock, (5.6, 5.2, 5.6), 'armor')                                         # the hock
    m.rod(ft, hock, ball, 4.8, 4.6, 'hide', ext=0.8)                                   # a narrower ankle
    m.box(ft, ball + (-3.6, -2.0, -3.0), (7.2, 3.6, 6.0), 'hide')
    m.spike(ft, ball + (0, -0.6, 2.8), ball + (0.2, -1.6, 7.4), 1.6, 'claw', steps=2)  # the back toe
    to = m.bone('leg_toes_r', ft, ball + (0, -0.6, -2.6))
    # long, splayed toes, worn claws
    for dx, spread, L in ((-3.0, -22.0, 7.4), (0.0, -2.0, 8.6), (3.0, 18.0, 7.0)):
        base = ball + (dx, -0.8, -2.6)
        d = np.array([math.sin(math.radians(spread)), 0.0, -math.cos(math.radians(spread))])
        end = base + d * L + (0, -0.4, 0)
        m.rod(to, base, end, 2.7, 2.3, 'hide', ext=0.6)                                # (0.2.0: broader)
        m.rod(to, base + d * 1.8 + (0, 0.9, 0), end + (0, 0.7, 0), 1.8, 0.8, 'armor')
        for f in (0.35, 0.7):                                                           # its knuckles
            m.cbox(to, base + d * L * f + (0, 1.1, 0), (2.2, 1.0, 1.6), 'armor')
        m.spike(to, end - d * 0.6 + (0, 0.2, 0), end + d * 3.4 + (0, -1.8, 0), 1.8, 'claw', steps=3)


TAIL_L = [8.0, 7.8, 7.6, 7.4, 7.0, 6.8, 6.4, 6.0, 5.6, 5.2, 5.0, 4.8]
TAIL_PITCH = [-14, -12, -9, -6, -3, 0, 4, 10, 20, 34, 50, 66]     # level behind it, curling up at its end
TAIL_W = [11.0, 10.0, 9.0, 8.2, 7.4, 6.6, 5.9, 5.3, 4.8, 4.4, 4.0, 3.8]
TAIL_SEGS = len(TAIL_L)


def tail(m, parent):
    pts = chain((0.0, 32.0, 32.0), [(L, mg.flat_dir(p, 0.0)) for L, p in zip(TAIL_L, TAIL_PITCH)])
    name = None
    for i in range(len(pts) - 1):
        a, b = pts[i], pts[i + 1]
        name = m.bone('tail_%d' % (i + 1), parent, a)
        w = TAIL_W[i]
        d = unit(b - a)
        up = unit(np.cross(d, (1.0, 0.0, 0.0)))
        if up[1] < 0:
            up = -up
        m.rod(name, a, b, w, w * 0.9, 'hide', ext=1.0)
        m.rod(name, a + up * w * 0.34, b + up * w * 0.34, w * 0.6, w * 0.4, 'armor', ext=0.2)
        m.rod(name, a - up * w * 0.42, b - up * w * 0.42, w * 0.6, 0.8, 'belly', grad='belly')
        if i < 8 or i % 2 == 0:
            mid = (a + b) / 2
            m.spike(name, mid + up * w * 0.42, mid + up * (w * 0.42 + 2.2 - i * 0.12) + d * 1.6, 1.1, 'spine', steps=2)
        # (0.2.0) scales along its sides, smaller to its end; big lumps at its root
        side = unit(np.cross(up, d))
        for sgn in (1.0, -1.0):
            q = (a + b) / 2 + side * sgn * w * 0.47 + up * w * (0.12 if i % 2 else -0.05)
            m.rod(name, q - d * 1.6, q + d * 1.8, w * 0.34, 0.6, 'armor', across=up)
        if i < 3:
            for sgn in (1.0, -1.0):
                q = (a + b) / 2 + side * sgn * w * 0.4 + up * w * 0.36
                m.cbox(name, q, (2.4 - 0.3 * i, 1.6, 2.8 - 0.4 * i), 'osteo', (10 * i, 14 * sgn, 8 * sgn))
        parent = name
    # the tip: wider, a hooked cluster of uneven thorns, pointing above and below it
    a, b = pts[-2], pts[-1]
    d = unit(b - a)
    tip = m.bone('tail_tip', parent, b)
    up = unit(np.cross(d, (1.0, 0.0, 0.0)))
    if up[1] < 0:
        up = -up
    side = unit(np.cross(up, d))
    m.rod(tip, b - d * 0.6, b + d * 4.6, 5.4, 4.6, 'armor')
    m.rod(tip, b + d * 0.6, b + d * 3.6, 6.6, 2.4, 'hide')
    thorns = [(d * 4.2, d * 9.6 - up * 1.6, 1.9), (d * 3.0 + up * 1.8, d * 5.0 + up * 6.4, 1.6),
              (d * 1.6 + up * 2.0, d * 1.0 + up * 5.0 - d * 2.0, 1.2), (d * 3.2 - up * 1.8, d * 4.4 - up * 6.0, 1.5),
              (d * 1.2 - up * 2.0, d * 0.2 - up * 4.6, 1.1), (d * 2.4 + side * 2.4, d * 3.4 + side * 6.2 + up * 1.0, 1.3),
              (d * 2.0 - side * 2.4, d * 2.6 - side * 5.4 - up * 0.8, 1.2), (d * 4.4 + up * 1.0, d * 7.6 + up * 4.0, 1.2)]
    for base, end, w in thorns:
        m.spike(tip, b + base, b + end, w * 1.1, 'spine', steps=3)
    # (0.2.0) a narrow point out of the end of it, and small barbs round its root, curving back
    m.spike(tip, b + d * 4.0, b + d * 12.0 + up * 0.6, 1.5, 'spine', steps=3)
    for k, (o, e) in enumerate(((up * 1.4 + side * 1.6, up * 3.0 + side * 3.6 - d * 2.4),
                                (-up * 1.4 + side * 1.4, -up * 3.2 + side * 3.0 - d * 2.2),
                                (up * 1.6 - side * 1.6, up * 3.4 - side * 3.4 - d * 2.6),
                                (-up * 1.2 - side * 1.6, -up * 2.8 - side * 3.6 - d * 2.0))):
        m.spike(tip, b + d * 0.8 + o, b + d * 0.8 + e, 0.8, 'spine', steps=2)
    m.rod(tip, b - d * 0.4, b + d * 2.2, 6.2, 5.4, 'osteo')


# ---------------------------------------------------------------- the meteor (its entrance)
METEOR_K = np.array([2.1, 1.4, 2.1])     # (its slabs laid out small, then scaled up round it)


def meteor(m, root):
    """The shell of rock it arrives in: big slabs round it curled up, each a bone of its own so that the breakout can
    push, pull and drop them (meteor_base buried, meteor_front_* broken out, meteor_cap_*, meteor_side_*,
    meteor_back), the glowing seams between them (seam: the glow texture), and its burning leading edge
    (meteor_fire: shown only coming down). Hidden but in its entrance (GhidorahRenderer)."""
    K = METEOR_K
    core = m.bone('meteor', root, (0, 20, 0))
    rng = np.random.default_rng(11)

    def slab(bone, center, size, rot):
        center, size = np.asarray(center, float) * K, np.asarray(size, float) * K
        m.cbox(bone, center, size, 'rock', rot)
        # its jagged face: smaller boulders on it
        for _ in range(3):
            off = (rng.random(3) - 0.5) * size * 0.7
            s = size * (0.25 + rng.random(3) * 0.25)
            m.cbox(bone, center + off, s, 'rock', tuple(float(v) for v in rng.integers(-25, 25, 3)))

    base = m.bone('meteor_base', core, np.array((0, 6, 0)) * K)
    slab(base, (0, 6, 0), (46, 14, 46), (0, 8, 0))
    slab(base, (0, 10, 0), (40, 10, 40), (0, 40, 0))
    m.cbox(base, np.array((0, 12.6, -20.0)) * K, np.array((18, 1.0, 1.2)) * K, 'seam', (0, 0, 0))
    pieces = {
        'meteor_front_l': ((10, 24, -20), (20, 26, 10), (6, -18, 4), (10, 24, -24)),
        'meteor_front_r': ((-10, 22, -20), (20, 24, 10), (4, 16, -6), (-10, 20, -24)),
        'meteor_side_l': ((22, 22, 0), (10, 26, 34), (0, 8, 6), (22, 12, 0)),
        'meteor_side_r': ((-22, 22, 2), (10, 28, 34), (0, -6, -8), (-22, 12, 0)),
        'meteor_back': ((0, 24, 20), (36, 26, 10), (-6, 4, 0), (0, 12, 22)),
        'meteor_cap_a': ((-6, 42, -4), (26, 12, 24), (10, 20, -8), (-6, 36, -4)),
        'meteor_cap_b': ((10, 40, 8), (20, 10, 22), (-12, -30, 10), (10, 34, 8)),
    }
    for name, (center, size, rot, pivot) in pieces.items():
        b = m.bone(name, core, np.asarray(pivot, float) * K)
        slab(b, center, size, rot)
    # the seams: glowing cracks between the slabs (one down the front, where its claw breaks through)
    seams = m.bone('meteor_seams', core, np.array((0, 24, 0)) * K)
    for a, b_, w in (((0, 12, -25), (2, 36, -25.5), 1.4), ((-20, 14, -14), (-12, 38, -22), 1.0),
                     ((20, 14, -12), (12, 36, -22), 1.0), ((-24, 30, 10), (-6, 46, 2), 1.0),
                     ((24, 30, 12), (6, 46, 4), 1.0), ((-14, 46, -14), (16, 44, 10), 1.0)):
        m.rod(seams, np.asarray(a, float) * K, np.asarray(b_, float) * K, w * 2.0, w * 2.0, 'seam')
    # its leading edge, on fire as it comes down (front and underneath: it falls forward and down)
    fire = m.bone('meteor_fire', core, np.array((0, 10, -24)) * K)
    for center, size in (((0, 4, -27), (40, 14, 4)), ((0, -1, -14), (44, 4, 26)), ((-22, 8, -20), (6, 14, 18)),
                         ((22, 8, -20), (6, 14, 18)), ((0, 14, -28), (28, 8, 3))):
        m.cbox(fire, np.asarray(center, float) * K, np.asarray(size, float) * K, 'fire')


def build():
    m = Model()
    root, pelvis, belly, chest = body(m)
    top, at, d = neck(m, chest)
    head(m, top, at)
    back_spines(m, pelvis, chest)
    wing(m, chest)
    leg(m, pelvis)
    m.mirror()
    tail(m, pelvis)
    meteor(m, root)
    return m




# ---------------------------------------------------------------- the membranes, pinned to the wing's bones
# (as tools/make_ghidorah.py's: each membrane spans its pivot and two points on the bones it hangs between; its two
# bones, wing_webN and wing_webN_skin, are turned and stretched each frame so it does, whatever the wing does)
_S, _E, _W = np.array(SHOULDER), np.array(ELBOW), np.array(WRIST)
_T = [np.array(t) for t in TIPS]
WEBS = {
    1: ('wing_hand', _W, ('wing_finger1', _T[0]), ('wing_finger2', _T[1])),
    2: ('wing_hand', _W, ('wing_finger2', _T[1]), ('wing_finger3', _T[2])),
    3: ('wing_hand', _W, ('wing_finger3', _T[2]), ('wing_upper', _E)),
    4: ('chest', np.array([_S[0], _S[1], WEB_Z]), ('wing_upper', _E), ('chest', np.array(FLANK))),
    5: ('wing_fore', _E, ('wing_finger3', _T[2]), ('chest', np.array(FLANK))),
}
SHIFT = np.zeros(3)


def solve_webs(bones, pose, memory):
    mg.WEBS, mg.SHIFT = WEBS, SHIFT
    mg.solve_webs(bones, pose, memory)


# ---------------------------------------------------------------- texture
COARSE = {'rock': 1.0, 'fire': 0.5, 'seam': 1.0, 'membrane': 1.5}     # (big plain faces: fewer texels)


def density(c):
    if c['kind'] == 'eye':
        return EYE_DENSITY
    return CLOSE_UP if c['kind'] in CLOSE_KINDS else COARSE.get(c['kind'], DENSITY)


def texels(n, c):
    return max(1, int(round(n * density(c))))


def face_sizes(c):
    w, h, d = c['size']
    if d == 0:
        return {'north': (texels(w, c), texels(h, c))}
    return {'north': (texels(w, c), texels(h, c)), 'south': (texels(w, c), texels(h, c)),
            'east': (texels(d, c), texels(h, c)), 'west': (texels(d, c), texels(h, c)),
            'up': (texels(w, c), texels(d, c)), 'down': (texels(w, c), texels(d, c))}


def share_key(c):
    if c['kind'] in ('membrane', 'seam'):
        return id(c)
    return (c['kind'], c.get('grad'), tuple(round(v, 2) for v in c['size']))


def layout(m):
    shared, rects = {}, []
    for b in m.bones:
        for c in b['cubes']:
            if 'mirror_of' in c:
                continue
            k = share_key(c)
            if k in shared:
                c['uv_of'] = shared[k]
                continue
            shared[k] = c
            for face, (w, h) in face_sizes(c).items():
                rects.append((h, w, c, face))
    rects.sort(key=lambda r: (-r[0], -r[1]))
    x = y = shelf = 0
    for h, w, c, face in rects:
        if x + w > TEX:
            x, y, shelf = 0, y + shelf, 0
        if y + h > TEX:
            raise SystemExit('the texture is full (at y %d of %d)' % (y, TEX))
        c.setdefault('rects', {})[face] = (x, y, w, h)
        x += w
        shelf = max(shelf, h)
    return y + shelf


def uv_of(c):
    o, flip = mg.original(c)
    o = o.get('uv_of', o)
    out = {}
    for face in face_sizes(c):
        src = face
        if flip and face in ('east', 'west'):
            src = 'west' if face == 'east' else 'east'
        x, y, w, h = o['rects'][src]
        out[face] = {'uv': [x + w, y], 'uv_size': [-w, h]} if flip else {'uv': [x, y], 'uv_size': [w, h]}
    if c['kind'] == 'membrane':
        out['south'] = {'uv': [out['north']['uv'][0] + out['north']['uv_size'][0], out['north']['uv'][1]],
                        'uv_size': [-out['north']['uv_size'][0], out['north']['uv_size'][1]]}
    return out


# (0.2.0: the owner's palette for it: deep recesses, charcoal, its scales and their raised and worn edges; bronze
# under it; horn from dark roots through weathered grey to ivory; membranes ash-beige)
RECESS, CHARCOAL, ASH_DARK, RAISED, WORN = (hexc(c) for c in ('#171718', '#252528', '#353438', '#48474a', '#59585a'))
BROWN, BROWN_WARM, BRONZE, BRONZE_HI = (hexc(c) for c in ('#4a3f35', '#65472f', '#946a43', '#b28b5a'))
MEMBRANE, MEMBRANE_DARK, MEMBRANE_HI = hexc('#c8bca2'), hexc('#9d907b'), hexc('#e2d8bd')
BONE_GRAY, BONE_DARK = hexc('#a39b8c'), hexc('#3e3b36')
HORN_ROOT, IVORY, IVORY_HI = hexc('#706659'), hexc('#c8bda4'), hexc('#e1d8bf')
EYE_RING, EYE_MID, EYE_HI, PUPIL = hexc('#3f4818'), hexc('#a4b04a'), hexc('#dfe48c'), hexc('#0b0d06')
ROCK, ROCK_DARK, MAGMA, MAGMA_HI = hexc('#2a2624'), hexc('#141211'), hexc('#ff7a1a'), hexc('#ffd27a')
# its fire as it comes down: deep red through orange to yellow at its hottest, never white (a black rock on fire)
FLAME_DEEP, FLAME, FLAME_HI = hexc('#a5240a'), hexc('#f2600f'), hexc('#ffb02e')


def hide_colour(wp, seed):
    """Charcoal-grey and weathered brown, in blotches across it (world space)."""
    n1 = vnoise(wp, 13.0, seed)
    n2 = vnoise(wp, 4.0, seed + 1)
    col = mix(CHARCOAL, ASH_DARK, np.clip(n1 * 1.6 - 0.3, 0, 1))
    col = mix(col, BROWN, np.clip(n2 * 1.8 - 0.9, 0, 1) * 0.8)
    return col


def paint_face(c, face, rect, world, normal, img, alpha, glow, rng):
    x, y, w, h = rect
    TL, TR, BR, BL = (np.array(p, float) for p in face_corners(c)[face])
    a = (np.arange(w) + 0.5) / w
    b = (np.arange(h) + 0.5) / h
    A, Bm = np.meshgrid(a, b)
    lp = TL + A[..., None] * (TR - TL) + Bm[..., None] * (BL - TL)
    wp = world(lp)
    (ox, oy, oz), (sw, sh, sd) = c['origin'], c['size']
    rel = (lp - np.array([ox, oy, oz])) / np.maximum(np.array([sw, sh, sd]), 1e-6)
    kind, grad = c['kind'], c.get('grad')
    ny = normal[1]
    light = 0.82 + 0.18 * max(0.0, ny) - 0.22 * max(0.0, -ny)
    jit = rng.random((h, w))
    I, J = np.meshgrid(np.arange(w), np.arange(h))
    if kind == 'membrane':
        # weathered ash-beige: darker towards the bones it hangs from and deep in its folds, fine creases running
        # along the pull between its fingers (out from the wrist), a darker hem
        poly = np.array(c['polygon'])
        piv = poly[0]
        ang = np.arctan2(lp[..., 1] - piv[1], lp[..., 0] - piv[0])
        dist = np.hypot(lp[..., 1] - piv[1], lp[..., 0] - piv[0])
        col = mix(MEMBRANE, MEMBRANE_HI, vnoise(wp, 9.0, 3) * 0.6)
        col = mix(col, MEMBRANE_DARK, np.clip(vnoise(wp, 2.6, 4) - 0.5, 0, 1) * 1.3)
        crease = np.abs(np.sin(ang * 40.0 + np.sin(dist * 0.18) * 1.2))
        col = mix(col, MEMBRANE_DARK, (crease < 0.10) * 0.55)
        col = mix(col, MEMBRANE_HI, (crease > 0.97) * 0.35)
        # (0.2.0) veins out from the wrist, branching as they go, and a little warm tan and grey in it
        wob = vnoise(wp, 6.0, 31) * 1.6
        vein = np.abs(np.sin(ang * 7.0 + wob)) < 0.045
        branch = (np.abs(np.sin(ang * 15.0 + wob * 1.4 + 0.7)) < 0.035) & (dist > 18.0)
        col = mix(col, MEMBRANE_DARK * 0.92, vein * 0.6 + branch * 0.42)
        col = mix(col, hexc('#b5a78a'), np.clip(vnoise(wp, 3.4, 32) - 0.55, 0, 1) * 0.8)
        col = mix(col, hexc('#8f8b84'), np.clip(vnoise(wp, 2.2, 33) - 0.62, 0, 1) * 0.7)
        inside, edge = polygon_mask(poly, lp[..., 0], lp[..., 1])
        col = mix(col, MEMBRANE_DARK * 0.8, np.clip(3.0 - edge, 0, 1) * 0.55)          # along the bones and hem
        col = mix(col, MEMBRANE_HI, np.clip(edge - 9.0, 0, 6.0) / 6.0 * 0.3)           # stretched lighter between
        col = mix(col, hexc('#4a4642'), np.clip(1.4 - edge, 0, 1) * 0.35)              # a charcoal hem
        col = mix(col, MEMBRANE_DARK * 0.7, np.clip(1.0 - dist / 14.0, 0, 1) * 0.5)    # deep at the wrist
        col *= (0.94 + 0.08 * jit)[..., None]
        img[y:y + h, x:x + w] = np.clip(col, 0, 1)
        alpha[y:y + h, x:x + w] = inside
        return
    if kind == 'fire':
        n = vnoise(wp, 2.0, 24)
        tongues = vnoise(wp * (1, 2.5, 1), 1.1, 25)
        col = mix(FLAME_DEEP, FLAME, n)
        col = mix(col, FLAME_HI, np.clip((tongues - 0.62) * 3.0, 0, 1))
        col = mix(col, FLAME_DEEP * 0.55, np.clip((0.3 - tongues) * 3.0, 0, 1))     # (dark gaps between its flames)
        img[y:y + h, x:x + w] = col
        alpha[y:y + h, x:x + w] = 1.0
        glow[y:y + h, x:x + w, :3] = col
        glow[y:y + h, x:x + w, 3] = 1.0
        return
    if kind in ('rock', 'seam'):
        n = vnoise(wp, 3.0, 21)
        col = mix(ROCK_DARK, ROCK, n)
        cracks = np.abs(vnoise(wp * (1, 1.4, 1), 5.0, 22) - 0.5) < 0.04
        col = mix(col, ROCK_DARK * 0.6, cracks * 0.8)
        col *= (0.85 + 0.25 * jit)[..., None] * light
        if kind == 'seam':
            col = mix(MAGMA, MAGMA_HI, vnoise(wp, 1.2, 23))
            glow[y:y + h, x:x + w, :3] = col
            glow[y:y + h, x:x + w, 3] = 1.0
        else:
            hot = cracks * 1.0
            glow[y:y + h, x:x + w, :3] = MAGMA
            glow[y:y + h, x:x + w, 3] = hot * 0.85
            col = mix(col, MAGMA * 0.8, hot * 0.6)
        img[y:y + h, x:x + w] = np.clip(col, 0, 1)
        alpha[y:y + h, x:x + w] = 1.0
        return
    if kind in ('horn', 'claw', 'spine', 'tooth'):
        t = rel[..., 2] if grad in ('spike', 'z') else rel[..., 1]
        streak = vnoise(np.stack([lp[..., 0] * 3, lp[..., 1] * 3, lp[..., 2] * 0.3], -1), 1.0, 11)
        if kind == 'horn':
            # charcoal-brown at the root, weathered grey, aged ivory out to the tip; darker where it's worn
            col = mix(mix(CHARCOAL, HORN_ROOT, 0.5), BONE_GRAY, np.clip(t * 1.7, 0, 1))
            col = mix(col, IVORY, np.clip(t * 1.5 - 0.45, 0, 1))
            col = mix(col, IVORY_HI, np.clip(t * 2.0 - 1.4, 0, 1) * 0.6)
            ring = (np.abs(((t * 7.0) % 1.0) - 0.5) < 0.08) * 0.25                     # its growth rings
            col = mix(col, HORN_ROOT * 0.7, ring)
        elif kind == 'claw':
            col = mix(mix(RECESS, HORN_ROOT, 0.4), IVORY, np.clip(t * 1.4 - 0.1, 0, 1))  # dark roots, ivory points
        elif kind == 'spine':
            col = mix(CHARCOAL, BONE_GRAY * 0.8, np.clip(t * 1.5 - 0.2, 0, 1))
        else:
            col = mix(hexc('#cdbf9a'), hexc('#efe6cc'), np.clip(t * 1.8, 0, 1))      # uneven, yellowing teeth
            col *= (0.9 + 0.12 * cell_hash(I, J, int(x + y)))[..., None]
        col *= (0.86 + 0.24 * streak)[..., None]
        col *= light
    elif kind == 'eye':
        # (its front: the way it looks) an almond of an eye, pointed at its corners: a pale yellow-green iris, darker
        # to its rim, streaked; a narrow black slit of a pupil; the heavy lid's shadow over its top; a small glint
        if face != 'north':
            col = np.broadcast_to(RECESS, (h, w, 3)).copy()
        else:
            u = (A - 0.5) * 2.0
            v = (Bm - 0.5) * 2.0
            lim = np.sqrt(np.clip(1.0 - u ** 2, 0, 1)) ** 0.8 * (0.95 - 0.1 * u)
            inside = np.abs(v) < lim
            r = np.hypot(u, v * 1.35)
            col = mix(EYE_RING, EYE_MID, np.clip((1.05 - r) * 2.2, 0, 1))
            col = mix(col, EYE_HI, np.clip((0.5 - r) * 2.4, 0, 1))
            col *= (0.9 + 0.12 * np.sin(np.arctan2(v, u) * 9.0))[..., None]
            col = mix(col, RECESS, np.clip(-v - 0.35, 0, 1) * 0.9)                          # the lid's shadow
            pupil = (np.abs(u) < 0.12) & (np.abs(v) < 0.86)
            col[pupil] = PUPIL
            col[~inside] = RECESS
            gy, gx = int(h * 0.3), int(w * 0.38)
            col[gy, gx] = hexc('#fbfde6')                                                    # the glint
            glow[y:y + h, x:x + w, :3] = col
            glow[y:y + h, x:x + w, 3] = inside * (~pupil) * 0.5
    elif kind == 'gum':
        col = mix(hexc('#3e1613'), hexc('#5d2520'), vnoise(wp, 1.4, 9)) * (0.85 + 0.25 * (I % 2))[..., None]
    elif kind == 'socket':
        col = np.broadcast_to(hexc('#141210'), (h, w, 3)).copy() * (0.9 + 0.2 * jit[..., None])
    elif kind == 'nostril':
        col = np.broadcast_to(hexc('#1a1411'), (h, w, 3)).copy()
    elif kind == 'mouth':
        # dark, its ridges across it (the palate's), darker deep in it
        col = mix(hexc('#1f0a0a'), hexc('#3d1413'), vnoise(wp, 1.2, 5)) * (0.85 + 0.2 * jit)[..., None]
        col = mix(col, hexc('#4d1a18'), ((J % 3) == 0) * 0.5)
    elif kind == 'tongue':
        col = mix(hexc('#7a2c33'), hexc('#a5444c'), vnoise(wp, 0.8, 6)) * (0.9 + 0.15 * jit)[..., None]
        col = mix(col, hexc('#4f1a1f'), (np.abs(rel[..., 0] - 0.5) < 0.06) * 0.6)        # the groove down it
    else:
        col = hide_colour(wp, 7)
        fid = (x * 7919 + y * 104729) & 0xffff
        if kind in ('hide', 'face', 'lip', 'bone'):
            # small scales, 3 x 2 texels, rows offset, each its own tone, lit along the top
            cy = J // 2
            cx = (I + (cy % 2) * 1) // 3
            tone = cell_hash(cx, cy, fid)
            col *= (0.84 + 0.3 * tone)[..., None]
            col = mix(col, ASH_DARK * 1.4, ((J % 2) == 0) * ((I % 3) == 0) * 0.3)
            col = mix(col, CHARCOAL * 0.6, ((J % 2) == 1) * 0.25)
            if kind == 'bone':
                col = mix(col, BROWN * 0.8, 0.35)
            if kind == 'lip':
                col = mix(col, BROWN_WARM, 0.25)
        if kind == 'pebble':
            # coarse pebbled hide (the shoulders): round bumps, 4 texels, lit on top, dark between
            cy = J // 4
            cx = (I + (cy % 2) * 2) // 4
            tone = cell_hash(cx, cy, fid + 3)
            lx, ly = (I + (cy % 2) * 2) % 4, J % 4
            col = mix(col, mix(ASH_DARK, BROWN, tone), 0.5) * (0.82 + 0.3 * tone)[..., None]
            col = mix(col, ASH_DARK * 1.6, ((ly == 0) & (lx > 0) & (lx < 3)) * 0.45)
            col = mix(col, CHARCOAL * 0.5, ((ly == 3) | (lx == 0)) * 0.5)
        if kind in ('armor', 'brow'):
            # ridged plates: a lighter edge along each one's top, a dark seam at its foot
            cy = J // 3
            cx = (I + (cy % 2) * 3) // 6
            tone = cell_hash(cx, cy, fid + 1)
            col = mix(col, mix(CHARCOAL, BROWN, tone), 0.5) * (0.84 + 0.24 * tone)[..., None]
            col = mix(col, WORN, ((J % 3) == 0) * 0.4)
            col = mix(col, RECESS, ((J % 3) == 2) * 0.5)
        if kind == 'osteo':
            # (0.2.0) a raised lump of armour: rough, lighter on top and worn at its edges, dark round its foot
            tone = cell_hash(I // 2, J // 2, fid + 5)
            col = mix(mix(ASH_DARK, RAISED, tone), BROWN, 0.2) * (0.86 + 0.22 * tone)[..., None]
            col = mix(col, WORN, ((J == 0) | (I == 0)) * 0.5 * (ny > -0.2))
            col = mix(col, RECESS, (J >= h - 1) * 0.55)
        if kind in ('throat', 'belly'):
            # broad overlapping bands across it (horizontal on the throat), muted bronze-brown, a dark seam under
            # each; their outer edges run into the darker hide
            if grad == 'belly':
                t = rel[..., 1] if c['size'][1] > c['size'][2] else rel[..., 2]
                n_seg = max(2, int(round(max(c['size'][1], c['size'][2]) / 2.2)))
                base = mix(BROWN, BRONZE, 0.45)
            else:
                t = rel[..., 2]
                n_seg = max(2, int(round(c['size'][2] / 1.6)))
                base = mix(BRONZE, BROWN_WARM, vnoise(wp, 5.0, 8) * 0.6)
            sband = (t * n_seg) % 1.0
            col = base * (0.8 + 0.35 * (1 - sband))[..., None]
            col = mix(col, BRONZE_HI, (sband < 0.12) * 0.5)
            col = mix(col, CHARCOAL, (sband > 0.82) * 0.7)
            edge = np.clip(np.abs(rel[..., 0] - 0.5) * 2.0 - 0.55, 0, 1) / 0.45
            col = mix(col, hide_colour(wp, 7), edge * 0.85)
            col *= (0.92 + 0.12 * jit)[..., None]
        # hollows darker, top edges lighter
        col = mix(col, CHARCOAL * 0.6, ((J == h - 1) * 0.35 + ((I == 0) | (I == w - 1)) * 0.18) * (h > 2))
        col *= light
        col *= (0.95 + 0.1 * jit)[..., None]
    img[y:y + h, x:x + w] = np.clip(col, 0, 1)
    alpha[y:y + h, x:x + w] = 1.0


def paint(m):
    img = np.zeros((TEX, TEX, 3))
    alpha = np.zeros((TEX, TEX))
    glow = np.zeros((TEX, TEX, 4))
    mats = rp.bone_matrices(m.bones)
    rng = np.random.default_rng(4)
    for b in m.bones:
        M = mats[b['name']]
        for c in b['cubes']:
            if 'rects' not in c:
                continue
            C = M
            if 'rotation' in c:
                px, py, pz = c['pivot']
                rx, ry, rz = c['rotation']
                C = M @ rp.about_pivot([-px, py, pz], rp.rot_matrix(math.radians(-rx), math.radians(-ry),
                                                                      math.radians(rz)))

            def world(lp, C=C):
                q = np.concatenate([lp * (-1, 1, 1), np.ones(lp.shape[:-1] + (1,))], -1)
                return (q @ C.T)[..., :3] * (-1, 1, 1)

            for face, rect in c['rects'].items():
                nrm = (F @ C[:3, :3] @ F) @ np.array(NORMALS[face], float)
                paint_face(c, face, rect, world, nrm, img, alpha, glow, rng)
    out = np.concatenate([np.clip(img, 0, 1), alpha[..., None]], -1)
    # (the glow is added on (RenderType.eyes), its alpha no mask: its colour is premultiplied, black where nothing glows)
    glow = np.clip(glow, 0, 1)
    glow[..., :3] *= glow[..., 3:4]
    return (Image.fromarray((out * 255).round().astype('uint8'), 'RGBA'),
            Image.fromarray((glow * 255).round().astype('uint8'), 'RGBA'))


def geo_json(m):
    bones = []
    for b in m.bones:
        nb = {k: b[k] for k in ('name', 'parent', 'pivot', 'rotation') if k in b}
        cubes = []
        for c in b['cubes']:
            nc = {'origin': c['origin'], 'size': c['size']}
            for k in ('pivot', 'rotation'):
                if k in c:
                    nc[k] = c[k]
            nc['uv'] = uv_of(c)
            cubes.append(nc)
        if cubes:
            nb['cubes'] = cubes
        bones.append(nb)
    return {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': 'geometry.ghidorah', 'texture_width': TEX, 'texture_height': TEX,
                        'visible_bounds_width': 16, 'visible_bounds_height': 12, 'visible_bounds_offset': [0, 5, 0]},
        'bones': bones}]}


# ---------------------------------------------------------------- animations
# Every pose is an animation (the model is authored with its wings spread flat, as it glides). Signs, as the rig has
# them: +x pitches a neck or body segment forward and down (nose down), opens the jaw, swings a thigh's foot back and
# lifts the tail; +z on its right shoulder raises that wing, +y sweeps it back; -z is forward.
TAU = 2 * math.pi
FPS = mg.FPS
NECK_SEGS = len(NECK_FWD)

# its wings folded and walked on, after the reference picture: each wrist's claw planted on the ground out by its
# shoulder and a little ahead, the forearm rising from it to the elbow, the fingers folded back up along the arm into
# pleats, the membranes gathered between them (found by a search over the wing's joints: tools/make_wyvern.py's
# history; the claw's tip on the ground, the elbow out at its shoulder, the fingers folded together, clear of its body)
STANCE = {'wing_shoulder': (-28.0, -115.4, 57.3), 'wing_upper': (0.0, 56.1, -137.2), 'wing_fore': (0.0, 0.0, 81.7),
          'wing_hand': (0.0, 0.0, -114.0), 'wing_finger1': (0.0, 0.0, -20.8), 'wing_finger2': (0.0, 0.0, 14.7),
          'wing_finger3': (0.0, 0.0, 40.0), 'wing_claw': (0.0, 0.0, -120.0)}
FLAT = {}                                                       # spread right out, gliding
DISPLAY = {'wing_shoulder': (0.0, -14.0, 36.0), 'wing_upper': (0.0, 0.0, 8.0), 'wing_fore': (0.0, 0.0, -8.0),
           'wing_hand': (0.0, 0.0, 6.0), 'wing_finger1': (0.0, 0.0, 12.0), 'wing_finger3': (0.0, 0.0, -12.0)}
FLARE = {'wing_shoulder': (0.0, -34.0, 26.0), 'wing_upper': (0.0, -8.0, 0.0), 'wing_fore': (0.0, 0.0, -14.0),
         'wing_hand': (0.0, 0.0, -6.0), 'wing_finger1': (0.0, 0.0, 6.0), 'wing_finger3': (0.0, 0.0, -6.0)}
# (down on its belly: its wings spread out flat to its sides on the ground, wrists a little up as if to push itself
# up; found as STANCE was: the fingertips on the ground, the wrist out by its side, the elbow up)
SPRAWL = {'wing_shoulder': (90.0, 33.3, -20.0), 'wing_upper': (0.0, -1.5, -27.0), 'wing_fore': (0.0, 0.0, 78.9),
          'wing_hand': (0.0, 0.0, -20.1), 'wing_finger1': (0.0, 0.0, 1.2), 'wing_finger2': (0.0, 0.0, 6.8),
          'wing_finger3': (0.0, 0.0, 3.4), 'wing_claw': (0.0, 0.0, 0.0)}
WING_BONES = ('wing_shoulder', 'wing_upper', 'wing_fore', 'wing_hand', 'wing_finger1', 'wing_finger2', 'wing_finger3',
              'wing_claw')


def quat(R):
    w = math.sqrt(max(0.0, 1.0 + R[0, 0] + R[1, 1] + R[2, 2])) / 2
    x = math.copysign(math.sqrt(max(0.0, 1.0 + R[0, 0] - R[1, 1] - R[2, 2])) / 2, R[2, 1] - R[1, 2])
    y = math.copysign(math.sqrt(max(0.0, 1.0 - R[0, 0] + R[1, 1] - R[2, 2])) / 2, R[0, 2] - R[2, 0])
    z = math.copysign(math.sqrt(max(0.0, 1.0 - R[0, 0] - R[1, 1] + R[2, 2])) / 2, R[1, 0] - R[0, 1])
    q = np.array([w, x, y, z])
    return q / np.linalg.norm(q)


def rot_of(q):
    w, x, y, z = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                     [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def slerp_euler(a, b, t):
    """Between two rotations (Bedrock degrees) the shortest way round, not angle by angle (its wing's poses are far
    apart: folded and spread)."""
    if t <= 0.0:
        return list(a)
    if t >= 1.0:
        return list(b)
    qa, qb = quat(mg.geo_rot(*a)), quat(mg.geo_rot(*b))
    d = float(qa @ qb)
    if d < 0:
        qb, d = -qb, -d
    if d > 0.9995:
        q = qa + (qb - qa) * t
    else:
        th = math.acos(d)
        q = (math.sin((1 - t) * th) * qa + math.sin(t * th) * qb) / math.sin(th)
    e = euler(rot_of(q / np.linalg.norm(q)))
    return unwrap(e, [x + (y - x) * t for x, y in zip(a, b)])


def wings(p, a, b=None, t=0.0, side=None, weight=1.0):
    """Its wings (or one: side 'r' or 'l') posed between wing poses a and b (dicts of the right wing's bones)."""
    b = a if b is None else b
    for bone in WING_BONES:
        e = slerp_euler(a.get(bone, (0.0, 0.0, 0.0)), b.get(bone, (0.0, 0.0, 0.0)), t)
        e = [v * weight for v in e]
        for s in ('r', 'l') if side is None else (side,):
            p.add('%s_%s' % (bone, s), 'rotation', e if s == 'r' else [e[0], -e[1], -e[2]])


def neck_to(p, dirs, head=0.0, yaw=0.0, roll=0.0, jaw=0.0, head_yaw=0.0):
    """Its neck laid along `dirs` (each segment's angle forward of straight up, degrees, as NECK_FWD), turned by yaw
    and rolled by roll along its length; its head pitched `head` degrees down from level, its jaw open `jaw`."""
    cum = 0.0
    for i, (d, b) in enumerate(zip(dirs, NECK_FWD)):
        r = (d - b) - cum
        p.rot('neck_%d' % (i + 1), r, yaw / NECK_SEGS, roll / NECK_SEGS)
        cum += r
    p.rot('head', head - cum, head_yaw, 0.0)
    if jaw:
        p.rot('jaw', jaw)


def lerp_list(a, b, t):
    return [x + (y - x) * t for x, y in zip(a, b)]


STAND_NECK = list(NECK_FWD)
REAR_NECK = [20, 12, 4, -2, -6, -8, -4, 10]                     # reared up and back, roaring
FLY_NECK = [62, 66, 70, 74, 78, 82, 86, 88]                     # out ahead of it, flying
LOW_NECK = [80, 92, 100, 104, 104, 100, 96, 92]                 # down along the ground (struggling)
DEAD_NECK = [96, 104, 108, 104, 100, 96, 94, 92]
BITE_NECK = [60, 86, 107, 121, 129, 131, 127, 119]            # driven down to the ground ahead of it
CURL_NECK = [70, 100, 130, 150, 165, 175, 178, 175]             # curled down inside its meteor


def neck_pose(p, a, b, t, head=0.0, yaw=0.0, roll=0.0, jaw=0.0, head_yaw=0.0):
    neck_to(p, lerp_list(a, b, smooth(t)), head, yaw, roll, jaw, head_yaw)


def tail_to(p, pitches, yaw=None):
    """Its tail laid along `pitches` (each segment's pitch, as TAIL_PITCH: up positive), each turned yaw[i]."""
    cum = 0.0
    for i, (d, b) in enumerate(zip(pitches, TAIL_PITCH)):
        r = (d - b) - cum
        p.rot('tail_%d' % (i + 1), r, yaw[i] if yaw else 0.0, 0.0)
        cum += r


def tail_sway(p, t, length, amp=3.0, cycles=1, lift=0.0, wave=0.5):
    for i in range(TAIL_SEGS):
        ph = TAU * cycles * t / length - i * wave
        p.rot('tail_%d' % (i + 1), (lift if i < 3 else 0.0) + 1.0 * math.sin(ph + 1.0), amp * math.sin(ph), 0.0)


FLY_TAIL = [-8, -8, -7, -6, -5, -4, -3, -2, 0, 4, 10, 18]        # out straight behind, flying
LOW_TAIL = [-22, -18, -12, -6, -2, 0, 0, 0, 2, 6, 14, 24]         # down along the ground


def breathe(p, t, length, cycles=2, depth=1.0):
    b = math.sin(TAU * cycles * t / length)
    p.add('belly', 'scale', [1 + 0.012 * b * depth, 1 + 0.008 * b * depth, 1 + 0.01 * b * depth])
    p.rot('chest', -0.6 * b * depth)


def legs_tucked(p, amount=1.0):
    """Its hind legs drawn up and back under it, flying."""
    p.sym('leg_thigh', 48 * amount, 0, 0)
    p.sym('leg_shin', 26 * amount)
    p.sym('leg_foot', 34 * amount)
    p.sym('leg_toes', 30 * amount)


def legs_down(p, amount=1.0):
    """Its hind legs folded under it, lying on its belly."""
    p.sym('leg_thigh', -34 * amount, 0, -10 * amount)
    p.sym('leg_shin', 62 * amount)
    p.sym('leg_foot', -26 * amount)


def rear(p, a):
    """Its body pitched nose-up a degrees about its hips, its hind legs still under it."""
    p.rot('pelvis', -a)
    p.sym('leg_thigh', a)


def look_about(p, t, length, amount=1.0):
    u = t / length
    pitch = 4 * math.sin(TAU * (2 * u + 0.2)) * amount
    yaw = 14 * math.sin(TAU * (u + 0.1)) * amount + 4 * math.sin(TAU * (3 * u)) * amount
    for i in range(NECK_SEGS):
        f = (i + 1) / NECK_SEGS
        p.rot('neck_%d' % (i + 1), pitch * 0.2 * f, yaw * 0.06 * f, 0.0)
    p.rot('head', -pitch * 0.5, yaw * 0.5, yaw * 0.1)


# ---- its planted claws stepping: how the shoulder's turns move the claw's tip, from the stance (arm_jacobian)
CLAW_TIP = np.array(WRIST) + (-1.8, -6.2, -8.0)
ARM_J = None


def arm_jacobian(bones):
    """d(claw tip)/d(shoulder x, y, z) at the stance (numerically), and the shoulder turns that move it back 1 unit
    and lift it 1 unit (the least turning that does)."""
    global ARM_J

    def tip(dx):
        p = mg.Pose()
        wings(p, STANCE)
        p.add('wing_shoulder_r', 'rotation', list(dx))
        mats = {k: G4 @ M @ G4 for k, M in rp.bone_matrices(bones, p).items()}
        return (mats['wing_claw_r'] @ np.append(CLAW_TIP + SHIFT, 1.0))[:3]

    base = tip((0.0, 0.0, 0.0))
    J = np.stack([(tip(np.eye(3)[i]) - base) for i in range(3)], 1)      # units per degree
    want = np.array([[0.0, 0.0], [0.0, 1.0], [1.0, 0.0]])                 # columns: back (+z), up (+y)
    # (a turn of the shoulder moves the claw only across its arm, never along it: J has rank 2, its third singular
    # value nothing but rounding. Left in, the pseudo-inverse divides by it, and the turns come out in tens of
    # thousands of degrees, the wing whirling round as it walks. So it's left out: of the claw's step, what a turn of
    # the shoulder can do, with the least turning.)
    sol = np.linalg.pinv(J, rcond=1e-2) @ want
    ARM_J = (sol[:, 0], sol[:, 1])


def arm_step(p, side, back, lift):
    """A planted wing-arm stepping: its claw `back` units back (negative: forward), `lift` up."""
    d = ARM_J[0] * back + ARM_J[1] * lift
    e = [float(v) for v in d]
    p.add('wing_shoulder_' + side, 'rotation', e if side == 'r' else [e[0], -e[1], -e[2]])


def stand(p, t=0.0, length=1.0):
    wings(p, STANCE)
    breathe(p, t, length)


# ---------------------------------------------------------------- the clips
IDLE_LEN = 5.0


def idle(t):
    p = mg.Pose()
    stand(p, t, IDLE_LEN)
    neck_to(p, STAND_NECK)
    look_about(p, t, IDLE_LEN)
    b = math.sin(TAU * 2 * t / IDLE_LEN)
    p.sym('wing_finger1', 0, 0, 1.2 * b)
    p.sym('wing_finger3', 0, 0, -1.2 * b)
    tail_sway(p, t, IDLE_LEN, 4.0, 1, lift=0.0)
    return p


UNIT_BLOCKS = 7.4808 / 16.0     # (Ghidorah's blocks per unit: GhidorahEntity.UNIT; measure() prints it)
WALK_LEN = 2.4
LEG_DROP = 19.4         # units its foot goes back for a turn of 1 at its hip, its ankle turning to keep it flat (measured)
WALK_STRIDE = 0.26 * 24 / UNIT_BLOCKS      # how far each foot goes back while planted (units): as far as it goes in half a
                                            # stride (GhidorahEntity.WALK_SPEED, WALK_STEP_TICKS), so no foot slides


def gait(a):
    """A foot's way through a stride (a: radians): how far ahead it is (1 to -1), going back evenly while it's down, and
    how high it's lifted (0 to 1) as it swings forward again. Down from a quarter of the way round."""
    u = (a / TAU - 0.25) % 1.0
    if u < 0.5:
        return 1.0 - 4.0 * u, 0.0
    k = (u - 0.5) * 2.0
    return -1.0 + 2.0 * smooth(k), math.sin(math.pi * k)


def walk(t):
    p = mg.Pose()
    wings(p, STANCE)
    ph = TAU * t / WALK_LEN
    # hind legs: each planted half the stride and pushed back, then lifted and swung forward; a diagonal gait, each
    # with the wing-arm on its other side
    for s, off in (('r', 0.0), ('l', math.pi)):
        a = ph + off
        swing, lift = gait(a)
        reach = math.degrees(math.asin(WALK_STRIDE * 0.5 * swing / LEG_DROP))
        p.rot('leg_thigh_' + s, -reach - 12 * lift, 0, 0)
        p.rot('leg_shin_' + s, 22 * lift)
        p.rot('leg_foot_' + s, -10 * lift + reach * (1.0 - lift))
        p.rot('leg_toes_' + s, -14 * lift)
        o = 'l' if s == 'r' else 'r'
        arm_step(p, o, -WALK_STRIDE * 0.5 * swing, 5.0 * lift)
    p.add('pelvis', 'position', [0.0, -1.0 * abs(math.sin(ph)) + 0.5, 0.0])
    p.rot('pelvis', 0.0, 3.0 * math.sin(ph), 2.5 * math.cos(ph))
    p.rot('chest', 0.8 * math.cos(2 * ph), -2.0 * math.sin(ph), -2.0 * math.cos(ph))
    bob = math.sin(2 * ph - 1.0)
    neck_to(p, [d + 1.5 * bob for d in STAND_NECK], -1.5 * bob, yaw=5 * math.sin(ph))
    tail_sway(p, t, WALK_LEN, 6.0, 1, lift=0.5)
    return p


ROAR_LEN = 3.2


def roar(t):
    """Its wing display: rearing up on its hind legs, wings thrown up and spread wide, roaring."""
    p = mg.Pose()
    up = window(t, 0.2, 0.8, 2.4, 3.1)
    wings(p, STANCE, DISPLAY, up)
    p.sym('wing_shoulder', 0, 0, 4 * up * math.sin(TAU * t * 2.0))
    rear(p, 18 * up)
    p.add('root', 'position', [0.0, 0.0, 6.0 * up])
    breathe(p, t, ROAR_LEN, 1, 0.8)
    jaw = 34 * window(t, 0.6, 0.9, 2.3, 2.7)
    shake = 3 * math.sin(TAU * t * 7) * window(t, 0.9, 1.1, 2.1, 2.3)
    neck_pose(p, STAND_NECK, REAR_NECK, up, head=-18 * up, jaw=jaw, head_yaw=shake)
    tail_sway(p, t, ROAR_LEN, 4 + 6 * up, 2, lift=-3 * up)
    return p


# ---------------------------------------------------------------- flying (tools/flight_wings.py: how a wing flies)
# Its wings in the air turn about the air's level whatever its body does (flight_wings.Wings), each beat rippling out
# from the shoulder (a joint 0.08 s behind the one before), quicker and lighter than King Ghidorah's (2.5-3.5 s a
# beat to his 3.5-4.5). GhidorahEntity picks among these as it flies (GhidorahEntity.flightClip: a few beats and a long
# glide, banking through turns, climbing, gliding down, diving, braking to land); its whole body is banked into its
# turns and pitched as it climbs and dives by the renderer (GhidorahRenderer), on top of these.
WINGS = fw.Wings(mg, ['root', 'pelvis', 'belly', 'chest'], lag=0.08, sweep=10.0)
FLY_LEN = 3.0           # a beat, cruising
GLIDE_LEN = 6.0         # (a loop: the wings held out, drifting)
HOVER_LEN = 2.0
ASCEND_LEN = 2.6
DESCEND_LEN = 5.0
DIVE_LEN = 2.0
BANK_LEN = 4.0
BRAKE_LEN = 1.4         # a braking beat, coming down to land


def flight_body(p, t, length, u=None, pitch=0.0, legs=1.0, neck=None, tail=None, heave=2.0, sway=1.0, look=0.0,
                turn=0.0, hang=0.0, own_neck=True):
    """Its body flying: pitched `pitch` (nose down), riding up with each downstroke (u: the beat; None gliding), its chest
    lifting at the top of the upstroke and driven forward by the downstroke, its hips a moment behind; its neck out
    ahead (neck: FLY_NECK) soaking that up so its head stays steady (look: head down, degrees); its legs drawn up
    (legs) or hanging (hang); its tail streaming behind and following it a beat late; turn: neck into a turn
    (degrees, to its left), tail swung out. own_neck False: its neck left to the caller (its lightning)."""
    lb = math.sin(TAU * (u - 0.45)) if u is not None else 0.0
    lu = -math.cos(TAU * (u - 0.30)) if u is not None else 0.0
    lag_lu = -math.cos(TAU * (u - 0.38)) if u is not None else 0.0
    p.rot('root', pitch + 2.0 * lu)
    p.add('root', 'position', [0.0, heave * lb, 0.0])
    p.rot('pelvis', 1.5 * lag_lu)
    if legs:
        legs_tucked(p, legs)
    if hang:
        p.sym('leg_thigh', -30 * hang)
        p.sym('leg_shin', -10 * hang)
        p.sym('leg_foot', 12 * hang)
        p.sym('leg_toes', -10 * hang)
    base = FLY_NECK if neck is None else neck
    steady = 2.0 * lu + pitch
    if own_neck:
        neck_to(p, [d - 0.4 * steady * (i + 1) / NECK_SEGS for i, d in enumerate(base)],
                4.0 + look - 0.5 * steady - 1.0 * lb, roll=turn * 1.4, head_yaw=turn * 0.4)
    ph0 = TAU * u if u is not None else TAU * t / length
    tail_to(p, tail if tail is not None else FLY_TAIL,
            [2.0 * sway * math.sin(ph0 - i * 0.4) - turn * 0.25 * (i + 1) / TAIL_SEGS * 3 for i in range(TAIL_SEGS)])
    return lb


def fly(t):
    """Cruising: a beat every FLY_LEN, the wings up near upright, down through flat, well below it."""
    p = mg.Pose()
    flight_body(p, t, FLY_LEN, t / FLY_LEN)
    WINGS.flap(p, t, FLY_LEN)
    return p


def glide(t, tilt=(0.0, 0.0), turn=0.0, length=GLIDE_LEN, pitch=0.0, elev=6.0, sweep=None):
    """Gliding: wings held out nearly flat and still, drifting, the fingertips curled up, the membranes trembling; its
    body rising and falling gently on the air."""
    p = mg.Pose()
    flight_body(p, t, length, None, pitch=pitch + 1.0 * math.sin(TAU * t / length - 0.8), sway=0.6, turn=turn)
    p.add('root', 'position', [0.0, 1.2 * math.sin(TAU * t / length), 0.0])
    WINGS.glide(p, t, length, elev=elev, sweep=sweep, tilt=tilt)
    return p


def fly_hover(t):
    """Hovering: deep quick beats (+75 to -50), its body reared up and heaving with them, legs hanging, tail low."""
    p = mg.Pose()
    flight_body(p, t, HOVER_LEN, t / HOVER_LEN, pitch=-28.0, legs=0.3, hang=0.8, heave=3.5, sway=1.6,
                tail=lerp_list(FLY_TAIL, LOW_TAIL, 0.5), look=18.0)
    WINGS.flap(p, t, HOVER_LEN, top=75.0, bottom=-50.0, sweep=4.0, power=1.3)
    return p


def fly_ascend(t):
    """Climbing: harder beats (+75 to -45), its chest tilted up, legs trailing back."""
    p = mg.Pose()
    flight_body(p, t, ASCEND_LEN, t / ASCEND_LEN, pitch=-12.0, heave=2.5, look=8.0)
    p.sym('leg_thigh', 14)
    WINGS.flap(p, t, ASCEND_LEN, top=75.0, bottom=-45.0, power=1.4)
    return p


def fly_descend(t):
    """Gliding down: wings out flat, angled back, its chest tilted down, one small steadying beat in each loop."""
    p = mg.Pose()
    flight_body(p, t, DESCEND_LEN, None, pitch=10.0, sway=0.7, look=-6.0)
    p.add('root', 'position', [0.0, 0.8 * math.sin(TAU * t / DESCEND_LEN), 0.0])
    held = copy_pose(p)
    WINGS.glide(held, t, DESCEND_LEN, elev=3.0, sweep=WINGS.sweep + 12.0)
    w = window(t, 2.5, 2.75, 3.5, 3.75)
    if w <= 0:
        return held
    beating = copy_pose(p)
    WINGS.flap(beating, t - 2.5, 1.25, top=28.0, bottom=-16.0, sweep=WINGS.sweep + 6.0)
    return fw.mix(held, beating, w, mg.Pose)


def copy_pose(p):
    return mg.Pose({bone: {c: list(v) for c, v in ch.items()} for bone, ch in p.items()})


def fly_dive(t):
    """Diving: wings half folded back along it, quivering in the rush of air, neck out straight ahead, tail straight."""
    p = mg.Pose()
    flight_body(p, t, DIVE_LEN, None, pitch=22.0, sway=0.3, neck=[74, 78, 82, 86, 88, 90, 92, 92],
                tail=[-12, -10, -8, -6, -4, -2, -1, 0, 0, 2, 4, 8], look=-10.0)
    R = WINGS.parent(p)
    for k, s in enumerate(('r', 'l')):
        q = TAU * 3 * t / DIVE_LEN + k * 1.9
        WINGS.put(p, s, -4.0 + 1.5 * math.sin(q), 40.0, twist=-6.0, bends=(0.0, -4.0, 6.0, 4.0 + 1.5 * math.sin(q + 1.0)),
                  folds=(-12.0, 42.0, -48.0), spread=(-6.0, 0.0, 6.0), parent=R)
    return p


def fly_bank(side):
    """Banking through a turn to its `side`: gliding, the wing on the inside of the turn down, the outer one up, its
    neck and head into the turn ahead of it, its tail swung out behind it, coming round after it (its body's roll: the
    renderer's, as much as it's turning)."""
    sign = 1.0 if side == 'l' else -1.0

    def clip(t):
        return glide(t, tilt=(10.0 * sign, -10.0 * sign), turn=14.0 * sign, length=BANK_LEN, elev=5.0)
    return clip


def fly_land(t):
    """Coming down to land: reared up, wings out and tilted up against the air to brake, beating short and steady,
    legs reaching down for the ground, its head looking down at it."""
    p = mg.Pose()
    flight_body(p, t, BRAKE_LEN, t / BRAKE_LEN, pitch=-26.0, legs=0.0, hang=1.0, heave=1.5, sway=1.2, look=16.0,
                tail=lerp_list(FLY_TAIL, LOW_TAIL, 0.6))
    WINGS.flap(p, t, BRAKE_LEN, top=48.0, bottom=-24.0, sweep=-2.0, power=0.8, fold_k=0.6, twist=-22.0)
    return p


TAKEOFF_LEN = 2.0
TAKEOFF_ELEV = [(0.0, 0.0), (0.45, 4.0), (0.72, 80.0), (1.0, -45.0)]


def takeoff(t):
    """Up off the ground (GhidorahEntity.TAKEOFF_LIFT, 0.7 s in): a crouch, its wings thrown open out flat and raised near
    upright, one enormous downstroke as it springs up, and on into its beat."""
    p = mg.Pose()
    crouch = window(t, 0.0, 0.45, 0.6, 0.85)
    air = smooth((t - 0.7) / 0.6)
    p.add('root', 'position', [0.0, -5.0 * crouch + 4.0 * window(t, 0.7, 1.0, 1.4, 2.0), 0.0])
    p.sym('leg_thigh', -14 * crouch)
    p.sym('leg_shin', 24 * crouch)
    legs_tucked(p, air)
    rear(p, 10 * window(t, 0.4, 0.8, 1.0, 1.6))
    neck_pose(p, STAND_NECK, FLY_NECK, air, head=4.0 * air)
    tail_to(p, lerp_list(TAIL_PITCH, FLY_TAIL, air))
    flying = copy_pose(p)
    R = WINGS.parent(flying)
    if t < 1.0:
        e = [fw.curve(TAKEOFF_ELEV, t - k * WINGS.lag) for k in range(6)]
        dn = window(t, 0.72, 0.8, 0.92, 1.0)
        for s in ('r', 'l'):
            WINGS.put(flying, s, 0.55 * e[0] + 0.45 * e[1], WINGS.sweep - 8.0 * dn, twist=12.0 * dn,
                      bends=(0.0, e[2] - e[1], e[3] - e[2], e[4] - e[3]), parent=R)
    else:
        # (on from the bottom of that stroke, rising into its beat: at the end where fly() starts)
        u = 0.70 + 0.30 * (t - 1.0)
        WINGS.flap(flying, u * FLY_LEN, FLY_LEN)
    if t < 0.55:
        # (out of its stance on the ground, its wings opened out the shortest way round into the air's)
        folded = copy_pose(p)
        wings(folded, STANCE)
        fw.slerp_wings(mg, flying, folded, flying, smooth(t / 0.5))
    if t > 1.5:
        flying = fw.mix(flying, fly(0.0), smooth((t - 1.5) / 0.5), mg.Pose)
    return flying


LAND_LEN = 1.8


def land(t):
    """Down on the ground (after coming down braking: fly_land): its legs taking its weight, a last braking beat, its
    wings coming down from the air and folding to stand on them (the shortest way round), its neck up, into its idle."""
    start = fly_land(0.0)
    end = idle(0.0)
    p = fw.mix(start, end, smooth((t - 0.2) / 1.4), mg.Pose)
    touch = window(t, 0.0, 0.15, 0.3, 0.8)
    p.add('root', 'position', [0.0, -4.0 * touch, 0.0])
    p.sym('leg_shin', 20 * touch)
    p.sym('leg_thigh', -10 * touch)
    beat = mg.Pose({bone: {c: list(v) for c, v in ch.items()} for bone, ch in p.items() if not bone.startswith('wing_')})
    WINGS.flap(beat, t, 0.9, top=40.0, bottom=-20.0, sweep=0.0, twist=-18.0)
    fw.slerp_wings(mg, p, beat, end, smooth((t - 0.45) / 1.2))
    return p


LIGHTNING_LEN = 2.2
LIGHTNING_FIRE = (0.75, 1.65)       # its mouth open, the bolt going (GhidorahEntity.LIGHTNING_FIRE_TICK: 4 ticks on, the client's blend)


def lightning_head(p, t, base, fwd):
    draw = window(t, 0.0, 0.55, 0.6, 0.8)
    thrust = window(t, 0.6, 0.8, 1.6, 2.0)
    jaw = 18 * draw + 42 * window(t, 0.65, 0.75, 1.6, 1.85)
    jitter = 2.0 * math.sin(TAU * t * 9) * window(t, 0.75, 0.8, 1.6, 1.65)
    dirs = [b - 10 * draw + fwd * thrust for b in base]
    kick = -9.0 * window(t, 0.75, 0.82, 0.84, 1.25)       # (thrown back as it goes, its neck shaken by what's going up it)
    dirs = [d + kick * (0.4 + 0.08 * i) + 1.6 * thrust * math.sin(TAU * (t * 4.0 - i * 0.12)) for i, d in enumerate(dirs)]
    neck_to(p, dirs, -22 * draw + 6 * thrust + jitter, jaw=jaw)


def lightning(t):
    """Head drawn back, then thrust forward, jaws wide: the lightning from its mouth."""
    p = mg.Pose()
    stand(p, t, LIGHTNING_LEN)
    lightning_head(p, t, STAND_NECK, 14)
    rear(p, 6 * window(t, 0.0, 0.55, 0.6, 0.8) - 4 * window(t, 0.6, 0.8, 1.6, 2.0))
    tail_sway(p, t, LIGHTNING_LEN, 5.0, 1)
    return p


def fly_lightning(t):
    """Lightning from the air: its head drawn back and thrust out, jaws wide, over one slow beat of its wings (from
    level, through the top, down, and level again, as its beat goes on after)."""
    p = mg.Pose()
    u = t / LIGHTNING_LEN
    flight_body(p, t, LIGHTNING_LEN, u, heave=1.2, own_neck=False)
    lightning_head(p, t, FLY_NECK, 8)
    p.rot('head', 4.0)
    WINGS.flap(p, t, LIGHTNING_LEN, top=60.0, bottom=-34.0, power=0.8)
    return p


FLY_BITE_LEN = 1.7
FLY_BITE_SHUT = 0.95        # its jaws close (GhidorahEntity.AIR_BITE_TICK)
LUNGE_NECK = [76, 78, 80, 82, 84, 86, 88, 90]                   # thrown straight out ahead


def fly_bite(t):
    """Snapping at a plane as it flies: its head drawn back, its neck gathered (to 0.3 s), its jaws opening (0.6) as it
    throws its neck out, shut at the end of it (FLY_BITE_SHUT), the shock of it taken up (1.5), and on; a beat of its
    wings all the while, the downstroke driving the lunge."""
    p = mg.Pose()
    flight_body(p, t, FLY_BITE_LEN, t / FLY_BITE_LEN, heave=1.2, own_neck=False)
    draw = window(t, 0.0, 0.28, 0.42, 0.72)
    lunge = smooth((t - 0.48) / (FLY_BITE_SHUT - 0.05 - 0.48)) * (1.0 - smooth((t - 1.08) / 0.5))
    give = window(t, 0.94, 1.04, 1.1, 1.45)
    jaw = 42 * window(t, 0.26, 0.58, 0.84, FLY_BITE_SHUT) + 3 * give
    dirs = [b + (-40 if i < 4 else 24) * draw + (c - b) * lunge - 8 * give * math.sin(math.pi * (i + 1) / 8)
            for i, (b, c) in enumerate(zip(FLY_NECK, LUNGE_NECK))]
    neck_to(p, dirs, 4.0 - 14 * draw + 6 * lunge - 7 * give, jaw=jaw)
    p.add('root', 'position', [0.0, 0.0, 4 * draw - 9 * lunge])
    WINGS.flap(p, t, FLY_BITE_LEN, top=60.0, bottom=-38.0, power=0.9)
    return p


BITE_LEN = 1.65
BITE_SHUT = 0.85            # its jaws close (GhidorahEntity.BITE_TICK)


def bite(t):
    """Its head drawn back (to 0.3 s), its neck gathered and its jaws opening (0.55); held on what it's after (0.65); a
    lunge down and forward, its jaws shut at the end of it (BITE_SHUT); its neck taking up its weight (1.2); and up again."""
    p = mg.Pose()
    stand(p, t, BITE_LEN)
    draw = window(t, 0.0, 0.3, 0.6, 0.75)
    gather = window(t, 0.28, 0.55, 0.62, 0.78)
    lunge = smooth((t - 0.63) / (BITE_SHUT - 0.63)) * (1.0 - smooth((t - 1.05) / 0.6))
    give = window(t, 0.86, 0.98, 1.02, 1.25)
    jaw = 42 * window(t, 0.26, 0.55, 0.78, 0.88) + 4 * give
    dirs = [b - 8 * draw - 5 * gather * (1 if i < 4 else -1.6) + (c - b) * lunge - 7 * give * math.sin(math.pi * (i + 1) / 8)
            for i, (b, c) in enumerate(zip(STAND_NECK, BITE_NECK))]
    neck_to(p, dirs, -14 * draw - 6 * gather + 22 * lunge - 8 * give, jaw=jaw)
    rear(p, 5 * draw - 9 * lunge)
    p.rot('chest', 3 * give)
    p.add('root', 'position', [0.0, -1.2 * give, 3 * draw - 6 * lunge])
    p.sym('wing_finger1', 0, 0, 2 * draw + 3 * give)
    p.sym('wing_finger3', 0, 0, -2 * draw - 3 * give)
    tail_sway(p, t, BITE_LEN, 4.0, 1, lift=4 * lunge)
    return p


THREAT_LEN = 1.6


def threat(t):
    """Riled: its wings half opened, its neck reared, its jaws snapped twice at whoever's there."""
    p = mg.Pose()
    up = window(t, 0.0, 0.35, 1.1, 1.6)
    wings(p, STANCE, DISPLAY, 0.6 * up)
    rear(p, 7 * up)
    jaw = 26 * (window(t, 0.25, 0.42, 0.44, 0.52) + window(t, 0.62, 0.82, 0.86, 0.94)) + 5 * up
    jab = window(t, 0.4, 0.5, 0.52, 0.72) + window(t, 0.8, 0.92, 0.94, 1.2)
    neck_to(p, [a + (b - a) * 0.55 * up + 9 * jab for a, b in zip(STAND_NECK, REAR_NECK)], -8 * up + 10 * jab, yaw=7 * up * math.sin(TAU * t * 0.9),
            jaw=jaw)
    tail_sway(p, t, THREAT_LEN, 4 + 5 * up, 2, lift=-2 * up)
    return p


STOMP_LEN = 1.7
STOMP_DOWN = 1.0            # its foot comes down (GhidorahEntity.STOMP_TICK: 4 ticks on, the client's blend)


def stomp(t):
    """Its weight onto its wings and left foot, its right foot raised high and stamped down."""
    p = mg.Pose()
    up = window(t, 0.1, 0.75, 0.8, STOMP_DOWN)
    after = window(t, STOMP_DOWN, STOMP_DOWN + 0.05, 1.15, 1.6)
    over = window(t, 0.0, 0.35, 0.85, 1.2)          # (its weight over its left leg first, then its right foot up)
    wings(p, STANCE, DISPLAY, 0.55 * up)             # (half opened, to balance)
    p.sym('wing_finger1', 0, 0, 3 * after)
    p.sym('wing_finger3', 0, 0, -3 * after)
    p.rot('leg_thigh_r', -46 * up, 0, 0)
    p.rot('leg_shin_r', 58 * up)
    p.rot('leg_foot_r', -18 * up)
    p.rot('leg_toes_r', -20 * up)
    p.rot('pelvis', 0, 0, -6 * over)              # (onto its left)
    p.rot('chest', 4 * after, 0, 3 * over)
    p.rot('leg_shin_l', 7 * over + 10 * after)
    p.rot('leg_thigh_l', -4 * over - 5 * after)
    rear(p, 8 * up - 3 * after)
    p.add('root', 'position', [2.0 * over, -3.4 * after, 0.0])
    neck_to(p, [b - 6 * up + (8 + i) * after for i, b in enumerate(STAND_NECK)], -10 * up + 10 * after, jaw=20 * after)
    arm_step(p, 'r', 0.0, 2.0 * up)
    tail_sway(p, t, STOMP_LEN, 5.0, 1, lift=-4 * up + 7 * after)
    return p


DESCENT_LEN = 1.6


def descent(t):
    """Forced down out of the sky: wings beating wildly, out of time, body tumbling, neck and tail lashing."""
    p = mg.Pose()
    ph = TAU * t / DESCENT_LEN
    mg.flap(p, ph * 2, 1.2, row=1.6)
    p.sym('wing_fore', 0, 0, 18 * math.sin(ph * 3))
    p.rot('wing_shoulder_r', 0, 10 * math.sin(ph), 12 * math.sin(ph * 2 + 1.0))
    legs_tucked(p, 0.4)
    p.sym('leg_thigh', -20 * math.sin(ph * 2))
    p.rot('root', -14 + 8 * math.sin(ph), 6 * math.sin(ph * 0.5), 10 * math.sin(ph + 0.7))
    yaw = 18 * math.sin(ph * 2 + 0.3)
    neck_to(p, [d - 20 + 10 * math.sin(ph * 2 + i * 0.4) for i, d in enumerate(FLY_NECK)], -14, yaw=yaw,
            jaw=30 + 10 * math.sin(ph * 4))
    tail_to(p, [x + 10 * math.sin(ph * 2 - i * 0.5) for i, x in enumerate(FLY_TAIL)],
            [12 * math.sin(ph * 2 - i * 0.5) for i in range(TAIL_SEGS)])
    return p


DOWN_DROP = -13.0           # its belly on the ground


def downed(p, t, length, amount=1.0):
    wings(p, STANCE, SPRAWL, amount)
    legs_down(p, amount)
    p.add('root', 'position', [0.0, DOWN_DROP * amount, 0.0])


STRUGGLE_LEN = 2.4


def struggle(t):
    """Down on its belly, held to the ground: wings dragging and heaving, trying to push up; neck and head thrashing,
    jaws working; tail lashing."""
    p = mg.Pose()
    ph = TAU * t / STRUGGLE_LEN
    downed(p, t, STRUGGLE_LEN)
    heave = max(0.0, math.sin(ph)) ** 2
    p.sym('wing_shoulder', 0, 6 * math.sin(ph * 2), 10 * heave + 4 * math.sin(ph * 3))
    p.sym('wing_fore', 0, 0, -12 * heave)
    p.add('root', 'position', [0.0, 3.0 * heave, 0.0])
    p.rot('pelvis', -3 * heave, 0, 3 * math.sin(ph))
    yaw = 26 * math.sin(ph + 0.4) + 8 * math.sin(ph * 3)
    neck_to(p, [d - 30 * heave - 6 * math.sin(ph * 2 + i * 0.5) for i, d in enumerate(LOW_NECK)], -10 - 12 * heave,
            yaw=yaw, jaw=14 + 18 * max(0.0, math.sin(ph * 2)))
    tail_to(p, LOW_TAIL, [16 * math.sin(ph * 2 - i * 0.55) for i in range(TAIL_SEGS)])
    return p


# (its 40 s down: GhidorahEntity.struggleStage picks among these by its clock. All but the last two lie on its belly.)
WINGS_LEN = 3.6


def struggle_wings(t):
    """Trying to get its wings out from under it: one dragged half open, slipping back, then the other."""
    p = mg.Pose()
    downed(p, t, WINGS_LEN)
    ph = TAU * t / WINGS_LEN
    for s, sgn, off in (('r', 1, 0.0), ('l', -1, 0.5)):
        u = (t / WINGS_LEN + off) % 1.0
        k = window(u, 0.05, 0.4, 0.5, 0.62)
        shake = math.sin(TAU * t * 5.0) * k
        p.rot('wing_shoulder_' + s, 0, sgn * 10 * k, sgn * (20 * k + 1.5 * shake))
        p.rot('wing_fore_' + s, 0, 0, sgn * -22 * k)
        p.rot('wing_finger1_' + s, 0, 0, sgn * 10 * k)
        p.rot('wing_finger3_' + s, 0, 0, sgn * -12 * k)
        p.rot('pelvis', 0, 0, sgn * -3 * k)
    neck_to(p, [d - 10 - 8 * math.sin(ph * 2 + i * 0.4) for i, d in enumerate(LOW_NECK)], -8, yaw=16 * math.sin(ph), jaw=12 + 8 * math.sin(ph * 2) ** 2)
    breathe(p, t, WINGS_LEN, 3, 2.2)
    tail_to(p, LOW_TAIL, [9 * math.sin(ph - i * 0.5) for i in range(TAIL_SEGS)])
    return p


SNAP_LEN = 3.0


def struggle_snap(t):
    """Its head up off the ground, snapping at whatever's near (which way, GhidorahModel's: its neck turned to it)."""
    p = mg.Pose()
    downed(p, t, SNAP_LEN)
    ph = TAU * t / SNAP_LEN
    snap = window(t, 0.7, 0.86, 0.9, 1.3) + window(t, 1.8, 1.96, 2.0, 2.4)
    coil = window(t, 0.2, 0.6, 0.68, 0.84) + window(t, 1.4, 1.7, 1.78, 1.94)
    jaw = 8 + 30 * (window(t, 0.35, 0.65, 0.8, 0.88) + window(t, 1.5, 1.74, 1.9, 1.98))
    neck_to(p, [b - 34 - 10 * coil + 26 * snap for b in LOW_NECK], -14 * coil + 6 * snap, jaw=jaw)
    p.rot('chest', -4 - 3 * coil)
    breathe(p, t, SNAP_LEN, 2, 1.8)
    p.sym('wing_shoulder', 0, 0, 3 * coil)
    tail_to(p, LOW_TAIL, [12 * math.sin(ph * 2 - i * 0.5) for i in range(TAIL_SEGS)])
    return p


GATHER_LEN = 4.0


def struggle_gather(t):
    """Getting its strength back: long breaths, its chest pushed up off the ground on its wrists and let down again."""
    p = mg.Pose()
    push = math.sin(math.pi * t / GATHER_LEN) ** 2
    downed(p, t, GATHER_LEN, 1.0 - 0.24 * push)
    ph = TAU * t / GATHER_LEN
    neck_to(p, lerp_list(LOW_NECK, STAND_NECK, 0.35 + 0.25 * push), -4, yaw=10 * math.sin(ph), jaw=10 + 6 * push)
    breathe(p, t, GATHER_LEN, 2, 3.0)
    p.rot('root', 1.2 * push * math.sin(TAU * t * 3.0), 0, 2 * math.sin(ph))
    tail_to(p, LOW_TAIL, [7 * math.sin(ph - i * 0.45) for i in range(TAIL_SEGS)])
    return p


RISE_LEN = 5.0


def struggle_rise(t):
    """Trying to stand: more than halfway up, its left side giving; down again; then up onto its feet, unsteady."""
    p = mg.Pose()
    first = window(t, 0.2, 1.4, 1.7, 2.3)
    up = max(0.62 * first, smooth((t - 2.7) / 1.7))
    slip = window(t, 1.5, 1.9, 2.1, 2.6)
    downed(p, t, RISE_LEN, 1.0 - up)
    wob = math.sin(TAU * t * 1.1) * (0.4 + 0.6 * up)
    p.rot('root', 0, 0, -9 * slip + 2.0 * wob)
    p.rot('leg_shin_l', 22 * slip)
    neck_to(p, [d + 10 * slip for d in lerp_list(LOW_NECK, STAND_NECK, max(0.4, up))], 6 * slip, yaw=8 * wob, jaw=10 + 14 * slip)
    breathe(p, t, RISE_LEN, 3, 2.4 - up)
    tail_to(p, lerp_list(LOW_TAIL, TAIL_PITCH, up), [8 * wob * (i + 1) / TAIL_SEGS for i in range(TAIL_SEGS)])
    return p


SPREAD_LEN = 3.0


def struggle_spread(t):
    """On its feet again: its wings opened out, shaken, and held, ready to be off."""
    p = mg.Pose()
    up = smooth((t - 0.2) / 1.6)
    wings(p, STANCE, DISPLAY, up)
    p.sym('wing_shoulder', 0, 0, 5 * up * math.sin(TAU * t * 1.6) * (1.0 - smooth((t - 2.0) / 0.9)))
    rear(p, 8 * up)
    neck_to(p, lerp_list(STAND_NECK, REAR_NECK, 0.45 * up), -6 * up, jaw=8 * up)
    breathe(p, t, SPREAD_LEN, 2, 1.6)
    tail_sway(p, t, SPREAD_LEN, 5.0, 1)
    return p


RECOVER_LEN = 2.6


def recover(t):
    """Up again, its wings held out: a roar, and they're folded to stand on."""
    p = mg.Pose()
    out = 1.0 - smooth((t - 1.7) / 0.8)
    roar_ = window(t, 0.9, 1.3, 1.9, 2.4)
    wings(p, STANCE, DISPLAY, out)
    p.sym('wing_shoulder', 0, 0, 4 * roar_ * math.sin(TAU * t * 2.0))
    rear(p, 8 * out + 6 * roar_)
    neck_to(p, lerp_list(STAND_NECK, REAR_NECK, max(0.45 * out, 0.9 * roar_)), -6 * out - 14 * roar_, jaw=8 * out + 28 * roar_)
    breathe(p, t, RECOVER_LEN, 2, 1.4)
    tail_sway(p, t, RECOVER_LEN, 5.0, 1)
    return p


COLLAPSE_LEN = 2.6


def collapse_pose(p, k):
    """k (0 to 1) of the way from standing to lying dead: down on its belly, its
    wings spread out limp on the ground, its neck laid out along the ground, its head on its side, jaws slack."""
    wings(p, STANCE, SPRAWL, smooth(k * 1.4))
    legs_down(p, smooth(k * 1.6))
    side = smooth((k - 0.4) / 0.6)
    p.add('root', 'position', [0.0, DOWN_DROP * smooth(k * 1.5) - 1.0 * side, 0.0])
    p.sym('wing_finger1', 0, 0, -6 * side)
    neck_to(p, lerp_list(STAND_NECK, DEAD_NECK, smooth(k * 1.2)), 12 * k, yaw=-26 * side, roll=-30 * side,
            jaw=20 * smooth((k - 0.4) / 0.6))
    p.rot('head', 0, 0, -40 * side)
    tail_to(p, lerp_list(TAIL_PITCH, LOW_TAIL, smooth(k * 1.3)), [-7 * side] * TAIL_SEGS)


def collapse(t):
    p = mg.Pose()
    stagger = window(t, 0.0, 0.3, 0.5, 0.8)
    collapse_pose(p, smooth(t / 2.2))
    p.rot('pelvis', 0, 6 * stagger, -6 * stagger)
    return p


def corpse(t):
    p = mg.Pose()
    collapse_pose(p, 1.0)
    return p


# ---- its entrance: the meteor, then breaking out of it
ENTRANCE_LEN = 14.0
DESCENT_END = 4.0           # the meteor strikes (GhidorahEntity.ENTRANCE_IMPACT)
IMPACT_END = 6.0            # it starts to break out (ENTRANCE_BREAKOUT)
BREAKOUT_END = 11.0         # it's free (ENTRANCE_REVEAL)
# where the meteor comes from (units, from where it strikes: 150 blocks up and 100 behind, within sight in the game's
# fog at the usual view distances all the way down)
FALL_FROM = np.array([0.0, 320.0, 214.0])
SUNK = -12.0                # how deep it's embedded


def ease(t, a, b):
    return smooth((t - a) / (b - a))


def entrance(t):
    p = mg.Pose()
    crouched = 1.0 - ease(t, 9.0, 10.8)
    if t < BREAKOUT_END:
        # ---- inside it: curled up tight, then breaking out
        wings(p, STANCE)
        if t > 6.0:
            reach = window(t, 6.0, 6.8, 7.6, 9.6)          # its right claw punches out through the front
            p.rot('wing_shoulder_r', -16 * reach, -30 * reach, 10 * reach)
            p.rot('wing_fore_r', 0, 0, -30 * reach)
            p.rot('wing_claw_r', 0, 0, 60 * reach)
        curl = 1.0 - ease(t, 7.8, 9.2)                     # its head pushes out, then its throat
        neck_to(p, lerp_list(STAND_NECK, CURL_NECK, curl), 30 * curl - 10 * window(t, 8.6, 9.0, 9.6, 10.2),
                yaw=20 * curl, jaw=24 * window(t, 8.8, 9.1, 9.6, 10.0))
        p.sym('leg_thigh', -30 * crouched)
        p.sym('leg_shin', 56 * crouched)
        p.sym('leg_foot', -20 * crouched)
        step = window(t, 9.0, 9.5, 9.9, 10.6)              # its right foot out
        p.rot('leg_thigh_r', -24 * step)
        p.rot('leg_shin_r', -10 * step)
        wrap = 1.0 - ease(t, 10.0, 11.0)                   # its tail last
        tail_to(p, lerp_list(TAIL_PITCH, LOW_TAIL, wrap), [22 * wrap] * TAIL_SEGS)
    else:
        # ---- the reveal: it stands, throws its wings open, roars, lightning flickering in its jaws
        up = window(t, 11.4, 12.0, 13.4, 14.0)
        wings(p, STANCE, DISPLAY, up)
        rear(p, 14 * up)
        roar_ = window(t, 11.8, 12.2, 13.3, 13.8)
        neck_to(p, lerp_list(STAND_NECK, REAR_NECK, up), -16 * up, jaw=36 * roar_,
                head_yaw=2 * math.sin(TAU * t * 6) * roar_)
        tail_sway(p, t, 3.0, 5.0, 1)
        breathe(p, t, 3.0, 1)
    # ---- the meteor: down from the sky at a slant, struck, embedded; it's dragged free of it (the shell stays
    # where it struck, its pieces falling away), and at last the shell crumbles into the ground
    if t < DESCENT_END:
        k = (t / DESCENT_END) ** 1.6
        at = FALL_FROM * (1 - k) + np.array([0.0, SUNK, 0.0]) * k
    else:
        at = np.array([0.0, SUNK, 0.0])
        if t < 4.3:
            at = at + np.array([0.0, -2.0 * math.sin((t - 4.0) / 0.3 * math.pi), 0.0])
    free = ease(t, 9.6, 10.8)
    body = at + np.array([0.0, -SUNK * ease(t, 8.6, 10.4) - 10.0 * crouched * (1 - free), -30.0 * free])
    if t >= BREAKOUT_END:
        body = np.array([0.0, 0.0, -30.0])
    p.add('root', 'position', list(body))
    p.add('meteor', 'position', list(at - body))        # (the shell where it struck, whatever the body does)
    p.add('meteor_fire', 'scale', [1.0 if t < DESCENT_END + 0.15 else 0.0] * 3)

    def piece(name, start, end, move, turn):
        k = ease(t, start, end)
        p.add(name, 'position', [v * k for v in move])
        p.rot(name, *[v * k for v in turn])

    # the front right pushed out by its claw, the front left pulled away, the cap thrown off by its head, a side by
    # its foot, the rest falling as it drags itself free
    piece('meteor_front_r', 6.2, 7.0, (-24.0, -16.0, -40.0), (-40.0, 10.0, 30.0))
    piece('meteor_front_l', 7.0, 8.0, (30.0, -20.0, -36.0), (-50.0, -20.0, -40.0))
    piece('meteor_cap_a', 8.0, 8.8, (-16.0, 8.0, -30.0), (-60.0, 0.0, 30.0))
    piece('meteor_cap_b', 8.4, 9.4, (26.0, -30.0, 20.0), (40.0, 0.0, -50.0))
    piece('meteor_side_r', 9.1, 10.0, (-30.0, -22.0, 0.0), (0.0, 0.0, 70.0))
    piece('meteor_side_l', 10.0, 10.9, (28.0, -24.0, 6.0), (0.0, 0.0, -60.0))
    piece('meteor_back', 10.3, 11.2, (0.0, -20.0, 28.0), (50.0, 0.0, 0.0))
    sink = ease(t, 12.6, 14.0)
    p.add('meteor', 'position', [0.0, -50.0 * sink, 0.0])
    if sink > 0:
        p.add('meteor', 'scale', [1.0 - 0.7 * sink] * 3)
    return p


# ---- breaking out of its meteor (GhidorahEntity.Phase.BREAKOUT; entity.GhidorahMeteor takes the meteor's own rock
# away round it as it goes, in time with this: its shell's blocks, not this model's). Curled up tight in the hollow
# inside it (COCOON: its wings wrapped round it and under it, its neck curled down round its chest, its legs drawn up,
# its tail round its side; within MeteorShape's hollow, 38 by 34 by 50 blocks), its lowest point on the hollow's floor.
# Its times are GhidorahMeteor's: FRACTURE_END 1.5 s, CLAW_END 3.1 s, HEAD_END 4.6 s, EMERGED 7.0 s, the end 9.5 s.
BREAKOUT_LEN = 9.5
COCOON = {'wing_shoulder': (-28.0, -29.2, -41.7), 'wing_upper': (45.1, 56.1, -111.2), 'wing_fore': (0.0, 0.0, 42.4),
          'wing_hand': (0.0, 0.0, -95.1), 'wing_finger1': (0.0, 0.0, -20.8), 'wing_finger2': (0.0, 0.0, -58.6),
          'wing_finger3': (0.0, 0.0, 84.5), 'wing_claw': (0.0, 0.0, -238.0)}
COCOON_LIFT = 19.87         # units: its wings under it, the rest of it held up off the floor on them
# its left wing (crossed over its chest to its right, curled up) driving its claw out through the shell's front
# (fitted, keeping the rest of the wing inside: its claw's tip ends 26 blocks ahead, 17 up, 4 to its right)
# (its wings unwrapping: up and out of the way first, before it's down on its feet, so they never sweep the floor)
UNWRAP = {b: tuple(slerp_euler(COCOON[b], DISPLAY.get(b, (0.0, 0.0, 0.0)), 0.75)) for b in WING_BONES}
REACH_L = {'wing_shoulder_l': (-14.1, 0.4, -23.1), 'wing_upper_l': (-0.7, 36.9, -3.4), 'wing_fore_l': (0.0, 0.0, -7.7),
           'wing_hand_l': (0.0, 0.0, -6.9)}


def meteor_breakout(t):
    p = mg.Pose()
    rise = ease(t, 5.0, 7.0)                    # up onto its feet, its wings unwrapping
    if t < 6.0:
        wings(p, COCOON, UNWRAP, ease(t, 4.6, 6.0))
    elif t < 7.0:
        wings(p, UNWRAP, STANCE, ease(t, 6.0, 7.0))
    else:
        spread = window(t, 7.2, 8.0, 8.8, 9.5)  # the reveal: its wings opened out, then held ready
        wings(p, STANCE, DISPLAY, 0.85 * spread)
        rear(p, 8 * spread)
    # its claw driven out the front, wrenched about to break the rock, drawn back as it stands
    reach = window(t, 1.5, 2.3, 3.6, 5.2)
    wrench = math.sin(TAU * t * 3.0) * window(t, 2.3, 2.5, 2.9, 3.1)
    for bone, (x, y, z) in REACH_L.items():
        p.rot(bone, x * reach, y * reach + 4 * wrench, z * reach)
    # its head: curled down inside, then pushed up out through the top, jaws open, then raised high
    head_up = ease(t, 3.1, 4.4)
    curl = 1.0 - head_up
    look = window(t, 7.0, 7.6, 9.0, 9.5)
    neck = lerp_list(CURL_NECK, STAND_NECK, head_up)
    neck_to(p, lerp_list(neck, REAR_NECK, 0.5 * look), 30 * curl - 14 * window(t, 3.6, 4.2, 4.8, 5.6) - 10 * look,
            yaw=20 * curl, jaw=26 * window(t, 3.7, 4.0, 4.6, 5.2),
            head_yaw=(6 * math.sin(TAU * t * 0.7) + 2 * math.sin(TAU * t * 5)) * window(t, 4.4, 5.0, 9.0, 9.5))
    # its legs drawn up, then reaching down to the floor and straightening
    crouch = 1.0 - rise
    p.sym('leg_thigh', -30 * crouch)
    p.sym('leg_shin', 56 * crouch)
    p.sym('leg_foot', -20 * crouch)
    step = window(t, 5.0, 5.6, 6.2, 7.0)        # its right foot first
    p.rot('leg_thigh_r', -14 * step)
    p.rot('leg_shin_r', -8 * step)
    # its tail round its side, swinging out behind it last
    wrap = 1.0 - ease(t, 5.8, 7.6)
    tail_to(p, lerp_list(TAIL_PITCH, LOW_TAIL, wrap), [30 * wrap] * TAIL_SEGS)
    if t > 6.0:
        tail_sway(p, t, 3.0, 4.0 * ease(t, 6.0, 7.5), 1)
    # trembling inside it as it wakes, then heaving at the rock
    shudder = window(t, 0.0, 0.3, 1.2, 1.6) + 0.6 * window(t, 3.0, 3.2, 3.6, 4.0)
    jolt = math.sin(TAU * t * 9.0) * shudder
    p.rot('chest', 2.5 * jolt, 0, 1.5 * jolt)
    p.rot('pelvis', -1.5 * jolt)
    heave = window(t, 0.5, 0.7, 0.9, 1.2) + window(t, 2.6, 2.8, 3.0, 3.3)
    p.rot('chest', -6 * heave)
    breathe(p, t, BREAKOUT_LEN, 6, 1.0 + 1.5 * window(t, 4.6, 5.2, 8.0, 9.5))
    p.add('root', 'position', [0.6 * jolt, COCOON_LIFT * (1.0 - rise), 0.0])
    p.add('meteor', 'scale', [0.0, 0.0, 0.0])
    return p


CLIPS = {
    'idle': (idle, IDLE_LEN, True),
    'walk': (walk, WALK_LEN, True),
    'roar': (roar, ROAR_LEN, False),
    'takeoff': (takeoff, TAKEOFF_LEN, False),
    'fly': (fly, FLY_LEN, True),
    'fly_flap': (fly, FLY_LEN, True),
    'glide': (glide, GLIDE_LEN, True),
    'fly_glide': (glide, GLIDE_LEN, True),
    'fly_hover': (fly_hover, HOVER_LEN, True),
    'fly_ascend': (fly_ascend, ASCEND_LEN, True),
    'fly_descend': (fly_descend, DESCEND_LEN, True),
    'fly_dive': (fly_dive, DIVE_LEN, True),
    'fly_bank_left': (fly_bank('l'), BANK_LEN, True),
    'fly_bank_right': (fly_bank('r'), BANK_LEN, True),
    'fly_land': (fly_land, BRAKE_LEN, True),
    'land': (land, LAND_LEN, False),
    'lightning': (lightning, LIGHTNING_LEN, False),
    'fly_lightning': (fly_lightning, LIGHTNING_LEN, False),
    'fly_bite': (fly_bite, FLY_BITE_LEN, False),
    'bite': (bite, BITE_LEN, False),
    'stomp': (stomp, STOMP_LEN, False),
    'descent': (descent, DESCENT_LEN, True),
    'threat': (threat, THREAT_LEN, False),
    'struggle': (struggle, STRUGGLE_LEN, True),
    'struggle_wings': (struggle_wings, WINGS_LEN, True),
    'struggle_snap': (struggle_snap, SNAP_LEN, True),
    'struggle_gather': (struggle_gather, GATHER_LEN, True),
    'struggle_rise': (struggle_rise, RISE_LEN, False),
    'struggle_spread': (struggle_spread, SPREAD_LEN, False),
    'recover': (recover, RECOVER_LEN, False),
    'collapse': (collapse, COLLAPSE_LEN, False),
    'corpse': (corpse, 1.0, True),
    'entrance': (entrance, ENTRANCE_LEN, False),
    'meteor_breakout': (meteor_breakout, BREAKOUT_LEN, False),
}


# ---------------------------------------------------------------- measuring it, writing it
TARGET_HEIGHT = 45.5        # blocks: Godzilla Minus One's rendered standing height (GodzillaRenderer, measured)
NOT_STANDING = ('wing_', 'tail', 'meteor')    # (its standing height: to the top of its head, not wings or tail)


def posed_points(m, pose, keep=lambda name: True):
    mats = rp.bone_matrices(m.bones, pose)
    pts = []
    for b in m.bones:
        if not keep(b['name']):
            continue
        M = mats[b['name']]
        for c in b['cubes']:
            C = M
            if 'rotation' in c:
                px, py, pz = c['pivot']
                rx, ry, rz = c['rotation']
                C = M @ rp.about_pivot([-px, py, pz], rp.rot_matrix(math.radians(-rx), math.radians(-ry),
                                                                      math.radians(rz)))
            (ox, oy, oz), (w, h, d) = c['origin'], c['size']
            for cx in (ox, ox + w):
                for cy in (oy, oy + h):
                    for cz in (oz, oz + d):
                        q = C @ np.array([-cx, cy, cz, 1.0])
                        pts.append((-q[0], q[1], q[2]))
    return np.array(pts)


def bone_point(bones, pose, bone, point):
    """Where a point of a bone (as built, before the shift) is in a pose (model units)."""
    mats = {k: G4 @ M @ G4 for k, M in rp.bone_matrices(bones, pose).items()}
    return (mats[bone] @ np.append(np.asarray(point, float) + SHIFT, 1.0))[:3]


def creature(name):
    return not name.startswith('meteor')


def eyes_apart(m):
    """Its eyes made a bone of their own on its head, so it can blink (GhidorahModel: squashed shut into their dark
    sockets). After everything's laid out and painted: not a cube nor a pixel of it changed. No turn of its own: it
    has the head's already, and the same again sinks its eyes behind its lower lids."""
    head = next(b for b in m.bones if b['name'] == 'head')
    eyes = [c for c in head['cubes'] if c['kind'] == 'eye']
    head['cubes'] = [c for c in head['cubes'] if c['kind'] != 'eye']
    y = sum(c['origin'][1] + c['size'][1] / 2 for c in eyes) / len(eyes)
    m.bones.append({**{k: v for k, v in head.items() if k not in ('cubes', 'rotation')}, 'name': 'eyes', 'parent': 'head',
                    'pivot': [head['pivot'][0], y, head['pivot'][2]], 'cubes': eyes})


def main():
    global SHIFT
    m = build()
    low = posed_points(m, None, creature)[:, 1].min()
    m.shift(-low)
    for b in m.bones:
        for c in b['cubes']:
            if 'polygon' in c:
                c['polygon'] = [(x, y - low) for x, y in c['polygon']]
    SHIFT = np.array([0.0, -low, 0.0])
    mg.WEBS, mg.SHIFT = WEBS, SHIFT
    used = layout(m)
    tex, glow = paint(m)
    eyes_apart(m)
    geo = geo_json(m)
    os.makedirs(os.path.dirname(GEO), exist_ok=True)
    with open(GEO, 'w') as f:
        json.dump(geo, f, separators=(',', ':'))
        f.write('\n')
    tex.save(TEXTURE)
    glow.save(GLOW)
    bones = geo['minecraft:geometry'][0]['bones']
    arm_jacobian(bones)
    anims = {'format_version': '1.8.0', 'animations': {
        'animation.ghidorah.' + name: mg.bake(fn, length, loop, bones) for name, (fn, length, loop) in CLIPS.items()}}
    with open(ANIMS, 'w') as f:
        json.dump(anims, f, separators=(',', ':'))
        f.write('\n')
    print(len(m.bones), 'bones', sum(len(b['cubes']) for b in m.bones), 'cubes; texture rows used', used, 'of', TEX)
    measure(m, bones)
    return m


def measure(m, bones):
    """What GhidorahEntity and GhidorahRenderer are built on, measured on it."""
    def baked(name, t):
        return rp.animation_pose(ANIMS, 'animation.ghidorah.' + name, t)

    stand = baked('idle', 0.0)
    pts = posed_points(m, stand, lambda n: not n.startswith(NOT_STANDING))
    allp = posed_points(m, stand, creature)
    height = pts[:, 1].max()
    # Its scale was set (0.1.0) to bring the top of its head to TARGET_HEIGHT; 0.2.0's redesign shortened its neck
    # and kept its body, so it keeps that scale (its footprint and wingspan the same; its head lower).
    scale = UNIT_BLOCKS * 16.0
    unit = scale / 16.0
    print('standing: top of its head %.2f units, feet %.2f; everything %.2f..%.2f' % (
        height, allp[:, 1].min(), allp[:, 1].min(), allp[:, 1].max()))
    print('RENDER_SCALE %.4f (blocks per unit %.4f): %.2f blocks to the top of its head' % (scale, unit, height * unit))
    print('standing footprint x %.1f..%.1f z %.1f..%.1f blocks' % (allp[:, 0].min() * unit, allp[:, 0].max() * unit,
                                                                  allp[:, 2].min() * unit, allp[:, 2].max() * unit))
    flat = posed_points(m, baked('glide', 0.0), creature)
    print('flying: span %.1f blocks, length %.1f' % ((flat[:, 0].max() - flat[:, 0].min()) * unit,
                                                     (flat[:, 2].max() - flat[:, 2].min()) * unit))
    head = np.array(neck_points()[-1])
    for name, clip, t, bone, point in (('mouth (lightning)', 'lightning', sum(LIGHTNING_FIRE) / 2, 'mouth', head + MOUTH),
                                       ('mouth (flying)', 'fly_lightning', sum(LIGHTNING_FIRE) / 2, 'mouth', head + MOUTH),
                                       ('jaw tip (bite shut)', 'bite', BITE_SHUT, 'jaw_tip', head + JAW_TIP),
                                       ('right foot (stomp)', 'stomp', STOMP_DOWN, 'leg_foot_r', BALL)):
        q = bone_point(bones, baked(clip, t), bone, point)
        print('%s: %.2f %.2f %.2f units -> left %.2f up %.2f ahead %.2f blocks' % (name, q[0], q[1], q[2], q[0] * unit,
                                                                                q[1] * unit, -q[2] * unit))
    claws = [bone_point(bones, stand, 'wing_claw_' + s, CLAW_TIP * ((1, 1, 1) if s == 'r' else (-1, 1, 1)))
             for s in ('r', 'l')]
    print('planted claws at y %.2f %.2f' % (claws[0][1], claws[1][1]))


def previews(out):
    """Pictures of it: standing (side, front three-quarter, ground level), flying, a frame sheet per clip, and the
    scale against Godzilla Minus One's height (and the 50.1 m he is said to be)."""
    os.makedirs(out, exist_ok=True)

    def cam(eye, target, fov=55):
        return {'eye': (-eye[0], eye[1], eye[2]), 'target': (-target[0], target[1], target[2]), 'fov': fov}

    def pose(name, t):
        p = rp.animation_pose(ANIMS, 'animation.ghidorah.' + name, t)
        if name != 'entrance':
            for b in json.load(open(GEO))['minecraft:geometry'][0]['bones']:
                if b['name'].startswith('meteor'):
                    p[b['name']] = {'scale': [0.0, 0.0, 0.0]}
        return p

    tmp = os.path.join(out, '_frame.png')
    views = [('side', (-230, 70, 10), (0, 45, 10), 50), ('front_three_quarter', (150, 80, -190), (0, 45, 0), 52),
             ('ground_level', (60, 6, -150), (0, 50, 0), 70), ('above', (140, 200, 160), (0, 30, 10), 55)]
    for name, eye, target, fov in views:
        rp.render(GEO, TEXTURE, tmp, size=900, pose=pose('idle', 0.0), camera=cam(eye, target, fov))
        Image.open(tmp).save(os.path.join(out, 'ghidorah_%s.png' % name))
    rp.render(GEO, TEXTURE, tmp, size=900, pose=pose('glide', 0.0), camera=cam((160, 140, -220), (0, 40, 0), 60))
    Image.open(tmp).save(os.path.join(out, 'ghidorah_flying.png'))
    for name, (_, length, _) in CLIPS.items():
        frames = []
        n = 8 if name == 'entrance' else 6
        for k in range(n):
            t = length * k / n
            far = name == 'entrance' and t < DESCENT_END
            rp.render(GEO, TEXTURE, tmp, size=380, pose=pose(name, t),
                      camera=cam((200, 120 if not far else 300, -230), (0, 50 if not far else 200, 0), 62))
            frames.append(Image.open(tmp).copy())
        mg.sheet(frames, os.path.join(out, 'ghidorah_anim_%s.png' % name))
    os.remove(tmp)



GODZILLA_BLOCKS_PER_UNIT = 7.83 / 16.0      # (GodzillaRenderer.SCALE: Godzilla Minus One, 45.49 blocks standing)


def _keyed(path, bg=(34, 38, 46)):
    """A render with its background made transparent."""
    im = Image.open(path).convert('RGBA')
    a = np.asarray(im).copy()
    mask = (np.abs(a[..., :3].astype(int) - np.array(bg)).sum(-1) <= 6)
    a[mask, 3] = 0
    return Image.fromarray(a, 'RGBA')


def docs_pictures(out_dir):
    """docs/ghidorah_preview.png (side, front three-quarter, ground level, flying) and docs/ghidorah_scale.png (from
    the side beside Godzilla Minus One, both drawn at their in-game scales, with a 45.5-block and a 50.1-block mark)."""
    from PIL import ImageDraw
    os.makedirs(out_dir, exist_ok=True)
    tmp = os.path.join(out_dir, '_frame.png')
    bones = json.load(open(GEO))['minecraft:geometry'][0]['bones']

    def cam(eye, target, fov=55):
        return {'eye': (-eye[0], eye[1], eye[2]), 'target': (-target[0], target[1], target[2]), 'fov': fov}

    def pose(name, t, anims=ANIMS, key='animation.ghidorah.'):
        p = rp.animation_pose(anims, key + name, t)
        for b in bones:
            if b['name'].startswith('meteor'):
                p[b['name']] = {'scale': [0.0, 0.0, 0.0]}
        return p

    frames = []
    for name, eye, target, fov, clip in (('side', (-230, 70, 10), (0, 45, 10), 50, 'idle'),
                                         ('front three-quarter', (150, 80, -190), (0, 45, 0), 52, 'idle'),
                                         ('ground level', (60, 6, -150), (0, 50, 0), 70, 'idle'),
                                         ('flying', (160, 140, -220), (0, 40, 0), 60, 'glide')):
        rp.render(GEO, TEXTURE, tmp, size=600, pose=pose(clip, 0.0), camera=cam(eye, target, fov))
        im = Image.open(tmp).convert('RGB')
        ImageDraw.Draw(im).text((12, 10), name, fill=(230, 230, 230))
        frames.append(im)
    sheet = Image.new('RGB', (1200, 1200))
    for i, f in enumerate(frames):
        sheet.paste(f, ((i % 2) * 600, (i // 2) * 600))
    sheet.save(os.path.join(out_dir, 'ghidorah_preview.png'))

    # the scale: both seen from their right side, far off and narrow (all but flat), the same pixels to a block
    far, fov, size, mid = 420.0, 14.0, 1000, 24.0      # (blocks; mid: the height looked at)
    px = size / (2 * far * math.tan(math.radians(fov / 2)))     # pixels a block
    shots = []
    for geo, tex, anims, key, clip, upb in ((os.path.join(ASSETS, 'geo', 'entity', 'godzilla.geo.json'),
                                             os.path.join(ASSETS, 'textures', 'entity', 'godzilla.png'),
                                             os.path.join(ASSETS, 'animations', 'entity', 'godzilla.animation.json'),
                                             'animation.gojira.', 'idle', GODZILLA_BLOCKS_PER_UNIT),
                                            (GEO, TEXTURE, ANIMS, 'animation.ghidorah.', 'idle', UNIT_BLOCKS)):
        d, m = far / upb, mid / upb
        p = rp.animation_pose(anims, key + clip, 0.0)
        if geo == GEO:
            p = pose('idle', 0.0)
        rp.render(geo, tex, tmp, size=size, pose=p, camera=cam((-d, m, 0.0), (0.0, m, 0.0), fov), bg=(34, 38, 46))
        shots.append(_keyed(tmp))
    ground = size / 2 + mid * px
    out = Image.new('RGBA', (1500, size), (34, 38, 46, 255))
    out.alpha_composite(shots[0], (-120, 0))
    out.alpha_composite(shots[1], (480, 0))
    d = ImageDraw.Draw(out)
    d.line([(0, ground), (1500, ground)], fill=(120, 120, 120), width=2)
    for h, colour, label in ((45.5, (240, 200, 80), '45.5 blocks: Godzilla Minus One as drawn; Ghidorah to the top of its head'),
                             (50.1, (230, 90, 80), '50.1 blocks')):
        y = ground - h * px
        d.line([(0, y), (1500, y)], fill=colour, width=2)
        d.text((10, y - 16), label, fill=colour)
    d.text((10, ground + 8), 'Godzilla Minus One (left) and Ghidorah (right), side by side, the same scale: %.1f pixels a block' % px,
           fill=(220, 220, 220))
    out.convert('RGB').save(os.path.join(out_dir, 'ghidorah_scale.png'))
    os.remove(tmp)
    print('wrote', os.path.join(out_dir, 'ghidorah_preview.png'), os.path.join(out_dir, 'ghidorah_scale.png'))



if __name__ == '__main__':
    main()
    if '--preview' in sys.argv:
        previews(sys.argv[sys.argv.index('--preview') + 1])
    if '--docs' in sys.argv:
        docs_pictures(os.path.join(ROOT, 'docs'))
