#!/usr/bin/env python3
"""
Builds King Ghidorah: his GeckoLib model, texture and animations, all the mod's own.

    python3 tools/make_ghidorah.py                 (writes the three files)
    python3 tools/make_ghidorah.py --preview DIR   (and pictures of him there: idle all round, and each animation)

An enormous, ancient three-headed dragon in angular pixel style: a broad armoured chest with massive shoulders and
three long segmented necks, a narrower waist, powerful hindquarters on two muscular hind legs with three-taloned feet,
two huge bat wings for forelimbs (hooked claws at the wrists, no arms), and two long tails ending in spiked maces.
His proportions follow "King Ghidorah" by I HATE YOU WINDOWS XP (Sketchfab, CC-BY 4.0), studied for its skeleton
and silhouette (nothing of it is copied: every cube, pixel and keyframe here is generated below).

Bedrock geometry: the front is -z, his right -x (named _r; _l is its mirror image), y up, in model units
(1/16 of a block before the renderer's scale). Nearly every bone is authored in place, in his bind pose (wings
spread, necks curved), with no bind rotation, so an animation's rotations turn about the world axes at each joint;
the heads, jaws and the wing membranes' bones are the exceptions (see head() and web()).

Texture: per-face UV, 2 texels per model unit on every face (512 x 512): the same density as Godzilla's skins
(256-unit sheets at 512 px), so the two read alike side by side. Cubes of the same shape and kind share their
texels, and the left side's are the right side's, mirrored.

Animations (animation.king_ghidorah.*): idle, walk, roar, bite_c / bite_r / bite_l (one head lunges, the others
stay busy), gravity_beam (necks brace, heads aim, staggered anticipation and recoil). mouth_c / mouth_r / mouth_l
are empty bones at the tips of his snouts, where his gravity beams come from.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402
import flight_wings as fw  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'godzillaminusone')
GEO = os.path.join(ASSETS, 'geo', 'entity', 'king_ghidorah.geo.json')
TEXTURE = os.path.join(ASSETS, 'textures', 'entity', 'king_ghidorah.png')
ANIMS = os.path.join(ASSETS, 'animations', 'entity', 'king_ghidorah.animation.json')
G_ANIMS = os.path.join(ASSETS, 'animations', 'entity', 'g_ghidorah.animation.json')

TEX = 1024         # the texture, square (0.2.0: was 512, for his finer detail)
DENSITY = 3.0      # texels per model unit
CLOSE_UP = 5.0     # on his faces, teeth, horns, talons
CLOSE_KINDS = {'face', 'brow', 'lip', 'gum', 'mouth', 'tongue', 'tooth', 'horn', 'socket', 'nostril', 'talon'}
EYE_DENSITY = 9.0
COARSE = {'membrane': 1.5}
GLOW = os.path.join(ASSETS, 'textures', 'entity', 'king_ghidorah_glow.png')
WEB_Z = 9.0        # the wings' plane (spread)

F = np.diag([-1.0, 1.0, 1.0])


def geo_rot(rx, ry, rz):
    """A Bedrock rotation (degrees) as a matrix in geo space (GeckoLib's: Rz Ry Rx, with x mirrored)."""
    return F @ rp.rot_matrix(math.radians(-rx), math.radians(-ry), math.radians(rz)) @ F


def euler(R):
    """The Bedrock rotation (degrees) of a rotation matrix in geo space."""
    G = F @ R @ F
    b = -math.asin(max(-1.0, min(1.0, G[2, 0])))
    a = math.atan2(G[2, 1], G[2, 2])
    c = math.atan2(G[1, 0], G[0, 0])
    return [round(-math.degrees(a), 3), round(-math.degrees(b), 3), round(math.degrees(c), 3)]


def unit(v):
    v = np.asarray(v, float)
    return v / np.linalg.norm(v)


# ---------------------------------------------------------------- the model
class Model:
    def __init__(self):
        self.bones = []
        self.by_name = {}

    def bone(self, name, parent, pivot, rotation=None):
        b = {'name': name, 'pivot': [round(float(v), 3) for v in pivot], 'cubes': []}
        if parent:
            b['parent'] = parent
        if rotation and any(abs(r) > 1e-6 for r in rotation):
            b['rotation'] = [round(float(r), 3) for r in rotation]
        self.bones.append(b)
        self.by_name[name] = b
        return name

    def box(self, bone, origin, size, kind, rotation=None, pivot=None, grad=None, flat=None):
        """An axis-aligned box (origin = its least corner), or turned by rotation about pivot (its centre)."""
        c = {'origin': [round(float(v), 3) for v in origin], 'size': [round(float(v), 3) for v in size], 'kind': kind}
        if rotation and any(abs(r) > 1e-6 for r in rotation):
            c['rotation'] = [round(float(r), 3) for r in rotation]
            c['pivot'] = [round(float(v), 3) for v in (pivot if pivot is not None else
                                                     np.asarray(origin) + np.asarray(size) / 2)]
        if grad:
            c['grad'] = grad
        if flat:
            c['flat'] = flat
        self.by_name[bone]['cubes'].append(c)
        return c

    def cbox(self, bone, center, size, kind, rotation=None, **kw):
        center, size = np.asarray(center, float), np.asarray(size, float)
        return self.box(bone, center - size / 2, size, kind, rotation, center, **kw)

    def rod(self, bone, a, b, w, h=None, kind='hide', ext=0.0, across=(1.0, 0.0, 0.0), grad='z'):
        """A box from point a to point b (w wide along `across`, h thick), its length along its own z."""
        h = w if h is None else h
        a, b = np.asarray(a, float), np.asarray(b, float)
        d = unit(b - a)
        a, b = a - d * ext, b + d * ext
        x = np.asarray(across, float) - np.dot(across, d) * d
        if np.linalg.norm(x) < 1e-6:
            x = np.array([0.0, 0.0, 1.0]) - d[2] * d
        x = unit(x)
        y = np.cross(d, x)
        R = np.stack([x, y, d], 1)
        length = float(np.linalg.norm(b - a))
        return self.box(bone, a + np.array([-w / 2, -h / 2, 0.0]), (w, h, length), kind, euler(R), a, grad=grad)

    def spike(self, bone, base, tip, w, kind='spike', steps=3, h=None):
        """A tapering spike, stepped: a few rods from the base, each thinner and reaching further."""
        base, tip = np.asarray(base, float), np.asarray(tip, float)
        h = w if h is None else h
        fr = [(0.0, 0.62, 1.0), (0.3, 0.86, 0.62), (0.58, 1.0, 0.3)][:steps] if steps == 3 else \
            [(0.0, 0.7, 1.0), (0.4, 1.0, 0.5)]
        if steps == 1:
            fr = [(0.0, 1.0, 1.0)]
        for f0, f1, s in fr:
            c = self.rod(bone, base + (tip - base) * f0, base + (tip - base) * f1, w * s, h * s, kind,
                         ext=0.15 if f0 > 0 else 0.0, grad='spike')
            c['span'] = (round(f0, 2), round(f1, 2))      # (how far along the whole spike it runs: its colouring)

    def hook(self, bone, base, points, w, kind='talon', h=None):
        """A hooked claw or horn: rods from base through each of points, each thinner (to a point at the last)."""
        h = w if h is None else h
        pts = [np.asarray(base, float)] + [np.asarray(q, float) for q in points]
        n = len(pts) - 1
        for k in range(n):
            s = 1.0 - 0.72 * k / max(1, n - 1) if n > 1 else 1.0
            c = self.rod(bone, pts[k], pts[k + 1], w * s, h * s, kind, ext=0.12 if k else 0.0, grad='spike')
            c['span'] = (round(k / n, 2), round((k + 1) / n, 2))

    def mirror(self):
        """Every bone of his right side (_r) again on his left (_l), mirrored."""
        out = []
        for b in list(self.bones):
            n = b['name']
            if not (n.endswith('_r') or '_r_' in n):
                continue
            m = {'name': swap(n), 'pivot': [-b['pivot'][0], b['pivot'][1], b['pivot'][2]],
                 'cubes': [mirror_cube(c) for c in b['cubes']]}
            if 'parent' in b:
                m['parent'] = swap(b['parent'])
            if 'rotation' in b:
                rx, ry, rz = b['rotation']
                m['rotation'] = [rx, -ry, -rz]
            out.append(m)
        for m in out:
            self.bones.append(m)
            self.by_name[m['name']] = m

    def shift(self, dy):
        for b in self.bones:
            b['pivot'][1] = round(b['pivot'][1] + dy, 3)
            for c in b['cubes']:
                c['origin'][1] = round(c['origin'][1] + dy, 3)
                if 'pivot' in c:
                    c['pivot'] = [c['pivot'][0], round(c['pivot'][1] + dy, 3), c['pivot'][2]]


def swap(name):
    parts = name.split('_')
    return '_'.join('l' if p == 'r' else 'r' if p == 'l' else p for p in parts)


def chain(start, steps):
    """Points along a chain: steps = [(length, direction)]."""
    pts = [np.asarray(start, float)]
    for length, d in steps:
        pts.append(pts[-1] + unit(d) * length)
    return pts


def angles_dir(fwd, side=0.0, out=-1.0):
    """A direction tilted fwd degrees forward (-z) from straight up, and side degrees outwards (out: -x for _r)."""
    a, b = math.radians(fwd), math.radians(side)
    return unit((out * math.sin(b), math.cos(a) * math.cos(b), -math.sin(a) * math.cos(b)))


def flat_dir(pitch, yaw, back=1.0, out=-1.0):
    """A direction pitch degrees above level, yaw degrees outwards from straight back (+z)."""
    p, y = math.radians(pitch), math.radians(yaw)
    return unit((out * math.cos(p) * math.sin(y), math.sin(p), back * math.cos(p) * math.cos(y)))


# ---------------------------------------------------------------- his parts
NECKS = {
    # base, segment length, forward tilt per segment (degrees from upright), outward lean, segment widths
    'c': ((0.0, 57.0, -3.0), 5.9, [38, 31, 21, 9, -3, -8, 2, 24], [0] * 8),
    'r': ((-9.5, 55.0, -1.0), 5.7, [42, 33, 22, 10, -2, -7, 5, 26], [30, 25, 19, 12, 6, 2, -2, -6]),
}
HEAD_PITCH = 10.0
JAW_HINGE = (0.0, -1.0, -5.5)
MOUTH = (0.0, -1.0, -19.6)


def neck_points(side):
    base, length, fwd, lean = NECKS[side]
    return chain(base, [(length, angles_dir(f, s)) for f, s in zip(fwd, lean)])


# (0.2.0) each neck's dorsal spines: tallest towards his shoulders, uneven
NECK_DORSAL = [3.5, 3.0, 3.3, 2.6, 2.4, 2.5, 2.0, 1.7]


def bumps(m, bone, centre, half, faces, n, seed, size=(1.2, 2.6), kind='osteo', side=-1.0):
    """Raised armoured lumps (osteoderms) scattered over faces of a box (centre, half its size): faces of '+y', '-x'
    ('+x'), '+z', '-z'; half sunk into it, each turned a little its own way, uneven in size. side -1: on his right half
    only (the body's bones mirror them onto his left); 0: anywhere."""
    rng = np.random.default_rng(seed)
    c, hs = np.asarray(centre, float), np.asarray(half, float)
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


def neck(m, side, parent):
    """A neck (its length as it was): thick and muscular at its base, narrowing; overlapping scutes down its throat,
    each with a raised middle, wider towards his chest; dense scales down its sides, bigger near its base; a jagged
    row of backward spines down its back, smaller ridges beside them; armoured lumps where it bends most."""
    pts = neck_points(side)
    rng = np.random.default_rng({'c': 51, 'r': 52}[side])
    name = None
    for i in range(len(pts) - 1):
        name = m.bone('neck_%s_%d' % (side, i + 1), parent, pts[i])
        a, b = pts[i], pts[i + 1]
        d = unit(b - a)
        L = float(np.linalg.norm(b - a))
        w = 8.3 - i * 0.42                                  # (0.2.0: its base thicker)
        m.rod(name, a, b, w, w * 0.94, 'hide', ext=0.7)
        front = unit(np.cross(d, (1.0, 0.0, 0.0)))          # towards his throat
        back = -front
        across = unit(np.cross(d, front))
        mid = (a + b) / 2
        # the throat's scutes: two a segment, overlapping, each with a raised middle
        for k, f in enumerate((0.0, 0.5)):
            p0 = a + d * (L * f - 0.3) + front * (w * 0.47 - 0.1)
            p1 = p0 + d * (L * 0.56 + 0.3)
            m.rod(name, p0, p1, w * (0.84 - 0.03 * k), 1.0, 'plate', grad='plate')
            m.rod(name, p0 + front * 0.42 + d * 0.3, p1 + front * 0.42 - d * 0.5, w * 0.32, 0.5, 'plate', grad='plate')
        # a ridge of armour round its back; its dorsal spine (leaning back), smaller ridges either side of it
        m.rod(name, a + back * (w * 0.3), a + back * (w * 0.3) + d * L * 0.55, w * 0.7, w * 0.72, 'armor')
        hgt = NECK_DORSAL[i]
        m.spike(name, mid + back * (w * 0.46) - d * 0.6, mid + back * (w * 0.46 + hgt) + d * (1.2 + hgt * 0.5),
                1.55 - i * 0.06, 'spike', steps=3 if i < 4 else 2)
        for sgn in (1.0, -1.0):
            q = a + d * L * 0.22 + back * (w * 0.4) + across * sgn * (w * 0.24)
            m.spike(name, q, q + back * (0.8 + 0.5 * (i < 3)) + d * 1.2 + across * sgn * 0.35, 0.65, 'spike', steps=2)
        # its sides: a band of armour, and scales lying along it, overlapping, smaller up towards the head
        s = 1.0 - 0.06 * i
        for sgn in (1.0, -1.0):
            m.rod(name, a + across * sgn * (w * 0.44) + d * 0.4, b + across * sgn * (w * 0.44) - d * 0.2,
                  w * 0.5, 0.9, 'armor')
            for k in range(3):
                q = a + d * L * (0.08 + 0.3 * k) + across * sgn * (w * 0.47) + front * (w * (0.2 - 0.22 * k))
                m.rod(name, q, q + d * 2.4 * s, 2.0 * s, 0.6, 'armor', across=front)
        # lumps on its back and sides near its base (where it bends most)
        if i < 3:
            for k in range(3 - i):
                q = mid + back * (w * 0.4) + across * rng.uniform(-0.45, 0.45) * w + d * rng.uniform(-0.4, 0.4) * L
                m.cbox(name, q, np.array([1.6, 1.0, 1.8]) * rng.uniform(0.8, 1.2, 3), 'osteo',
                       tuple(rng.uniform(-14, 14, 3).round(1)))
        parent = name
    return name, pts[-1], unit(pts[-1] - pts[-2])


# (0.2.0) his heads (each authored level, facing forward from the top of its neck, x across it): the upper skull in
# steps from the cranium to the tip of the muzzle (z0, z1, half its width, its top), the lower jaw likewise
SKULL = [(-11.4, -7.4, 4.0, 4.7), (-14.8, -11.2, 3.3, 4.0), (-17.9, -14.6, 2.65, 3.3), (-20.2, -17.7, 2.0, 2.7)]
JAW = [(-19.4, -17.0, 1.4), (-17.0, -14.4, 1.95), (-14.4, -10.8, 2.45), (-10.8, -4.6, 3.15)]
LIP = -1.35            # the bottom of his upper lip
JAW_TOP = -2.15        # the top of his lower jaw (the gap between: his teeth, interlocking)
EYE = (3.45, 2.55, -11.55)   # (his right eye is at -x)
EYE_OUT = 28.0               # degrees outwards of straight ahead his eyes look
# each head the same species, each a little its own (within a few per cent): the middle one's brows heavier, its rear
# skull broader, its crown symmetrical; the left one's cheek spikes longer and its jaw sharper; the right one's horns
# ridged differently and its cheek spikes shorter
HEAD_VARIANT = {'c': {'brow': 1.05, 'skull': 1.03, 'cheek': 1.0, 'jaw': 1.0, 'ridges': (0.35, 0.7), 'seed': 71},
                'l': {'brow': 1.0, 'skull': 1.0, 'cheek': 1.05, 'jaw': 1.04, 'ridges': (0.4, 0.74), 'seed': 72},
                'r': {'brow': 0.98, 'skull': 1.0, 'cheek': 0.96, 'jaw': 1.0, 'ridges': (0.28, 0.55, 0.8), 'seed': 73}}


def skull_half(z):
    for z0, z1, half, _ in SKULL:
        if z0 <= z <= z1:
            return half
    return 4.2 if z > -7.4 else 2.0


def jaw_half(z):
    for z0, z1, half in JAW:
        if z0 <= z <= z1:
            return half
    return 3.15 if z > -4.6 else 1.4


def head(m, side, parent, at):
    """A head at the top of a neck, authored level and facing forward, then pitched by its bone; its jaw hinges
    open below it. (0.2.0) A broad reinforced skull behind the eyes, widest across the cheekbones and jaw muscles,
    tapering in steps to a muzzle hooked a little at its tip (a triangle from above); recessed eyes set forward under
    heavy V-shaped brows (both seen from in front); a raised nasal bridge, recessed nostrils with rims; backswept
    cheek spikes; uneven interlocking pointed teeth; layered chin armour; a crown of horns."""
    v = HEAD_VARIANT[side]
    rng = np.random.default_rng(v['seed'])
    h = m.bone('head_%s' % side, parent, at, (HEAD_PITCH, 0, 0))
    P = np.array(at, float)

    def B(o, s, kind='face', rot=None, **kw):
        o = np.asarray(o, float)
        return m.box(h, P + o, s, kind, rot, P + o + np.asarray(s) / 2 if rot else None, **kw)

    def C(o, s, kind='face', rot=None):
        return m.cbox(h, P + np.asarray(o, float), s, kind, rot)

    def R(a, b, w, hh=None, kind='face', **kw):
        return m.rod(h, P + np.asarray(a, float), P + np.asarray(b, float), w, hh, kind, **kw)

    def S(a, b, w, kind='horn', steps=2):
        m.spike(h, P + np.asarray(a, float), P + np.asarray(b, float), w, kind, steps=steps)

    sk = v['skull']
    # the cranium and the back of the skull (broad, reinforced, into the neck)
    B((-4.2 * sk, -1.0, -7.6), (8.4 * sk, 6.6, 7.8))
    B((-3.9 * sk, -0.6, -0.2), (7.8 * sk, 5.6, 3.2), 'brow')
    B((-3.0 * sk, 4.6, -1.0), (6.0 * sk, 1.0, 3.6), 'brow')
    for sgn in (-1.0, 1.0):
        C((sgn * 3.4 * sk, 3.2, 1.8), (1.8, 3.0, 2.8), 'osteo', (8, sgn * 12, sgn * 10))
    # the muzzle, narrowing in steps; the lip along it, a little proud; the palate and gums inside
    for k, (z0, z1, half, top) in enumerate(SKULL):
        rot = (6, 0, 0) if k == 3 else None
        B((-half, LIP + 0.55, z0), (2 * half, top - LIP - 0.55, z1 - z0), 'face', rot)
        B((-half - 0.1, LIP, z0), (2 * half + 0.2, 1.0, z1 - z0), 'lip', rot)
        B((-half + 0.55, LIP - 0.12, z0 + 0.1), (2 * half - 1.1, 0.14, z1 - z0 - 0.2), 'mouth')
        for sgn in (-1.0, 1.0):
            B((sgn * (half - 0.34) - 0.28, LIP - 0.17, z0 + 0.1), (0.56, 0.2, z1 - z0 - 0.2), 'gum')
        # the angled upper faces of the muzzle (stepped contours along it)
        if k < 3:
            for sgn in (-1.0, 1.0):
                B((sgn * (half - 0.55) - 0.6, top - 0.45, z0 + 0.3), (1.2, 0.7, z1 - z0 - 0.5), 'face', (0, 0, sgn * 24))
    B((-1.3, LIP - 0.5, -20.45), (2.6, 0.75, 1.2), 'lip', (14, 0, 0))            # the hook of the upper lip
    # inside his cheeks: dark walls down to his lower jaw (so his closed mouth's gap shows its inside, not through it)
    for sgn in (-1.0, 1.0):
        for z0, z1 in ((-14.0, -11.4), (-11.2, -5.2)):
            hw = min(skull_half(z0 + 0.1), skull_half(z1 - 0.1)) - 0.95
            B((sgn * hw - 0.1, JAW_TOP + 0.05, z0), (0.2, LIP - JAW_TOP - 0.05, z1 - z0), 'mouth')
    # the cheekbones and the jaw muscles behind them: the widest of him (a tenth wider than he was)
    ck = v['cheek']
    for sgn in (-1.0, 1.0):
        C((sgn * 4.25, 0.7, -4.6), (1.5, 4.4, 7.6), 'brow', (0, sgn * 10, 0))
        R((sgn * 3.6, 1.2, -11.0), (sgn * 4.95, 1.5, -3.6), 1.6, 1.4, 'brow')          # the ridge of the cheek
        R((sgn * 4.4, -0.5, -7.8), (sgn * 4.9, -0.8, -1.8), 1.2, 1.0, 'armor')         # under it
    # the nasal bridge: raised, from between the brows to the tip; bony bumps along it; ridges from the nostrils up
    R((0.0, 3.15, -19.4), (0.0, 5.05, -11.4), 1.35, 0.7, 'brow')
    for k, (z, y) in enumerate(((-18.0, 3.45), (-16.2, 3.95), (-14.4, 4.4), (-12.6, 4.85))):
        B((-0.5 - (k % 2) * 0.1, y, z), (1.0 + (k % 2) * 0.2, 0.5, 1.1), 'armor')
    for sgn in (-1.0, 1.0):
        # the nostrils: recessed, elongated, angled on the upper corners of the tip; raised rims round them
        C((sgn * 1.25, 2.05, -19.95), (1.0, 0.55, 0.7), 'nostril', (0, sgn * 24, 0))
        C((sgn * 1.25, 2.55, -19.75), (1.5, 0.42, 1.2), 'brow', (-8, sgn * 24, 0))
        C((sgn * 1.9, 1.8, -19.5), (0.45, 0.8, 1.3), 'brow', (0, sgn * 24, 0))
        R((sgn * 1.45, 2.8, -19.0), (sgn * 2.55, 4.25, -12.8), 0.5, 0.45, 'brow')
        for k, (x, y, z) in enumerate(((2.1, 2.8, -16.6), (2.6, 3.4, -14.4), (2.4, 3.9, -12.6), (3.0, 2.3, -15.4),
                                       (1.6, 3.4, -17.6))):
            B((sgn * x - 0.35, y - 0.25, z), (0.7 + 0.1 * (k % 2), 0.5, 0.8), 'armor', (0, sgn * 10, 0))
    # the eyes: forward on the skull, turned to look ahead (EYE_OUT outwards), sunk in dark sockets under the brow;
    # heavy upper lids, lighter lower ones
    for sgn in (-1.0, 1.0):
        e = np.array((sgn * EYE[0], EYE[1], EYE[2]))
        out = math.radians(EYE_OUT)
        look = np.array((sgn * math.sin(out), 0.0, -math.cos(out)))
        R(e - look * 0.15, e - look * 1.1, 3.1, 1.95, 'socket')
        eye = R(e, e - look * 0.6, 2.5, 1.25, 'eye')
        eye['head_x'] = float(P[0])
        R(e + (0, 0.78, 0) + look * 0.16, e + (0, 0.78, 0) - look * 0.95, 2.9, 0.5, 'brow')
        R(e + (0, -0.74, 0) + look * 0.06, e + (0, -0.74, 0) - look * 0.8, 2.5, 0.3, 'face')
    # the brows: heavy armoured ridges, from the bridge of the nose low over the inner eye, rising outwards and
    # sweeping back to the horns' roots, thicker at the temples: a V across the face; lesser ridges above them
    bw = v['brow']
    for sgn in (-1.0, 1.0):
        R((sgn * 0.75, 4.35, -14.4), (sgn * 3.85, 4.95, -10.6), 1.8 * bw, 1.4 * bw, 'brow')
        R((sgn * 3.65, 4.85, -11.0), (sgn * 4.45, 6.0, -6.4), 2.2 * bw, 1.65 * bw, 'brow')
        R((sgn * 4.25, 5.85, -6.8), (sgn * 3.6, 6.7, -1.4), 2.5 * bw, 1.95 * bw, 'brow')
        R((sgn * 1.7, 5.35, -11.2), (sgn * 3.3, 6.35, -7.0), 1.2, 0.8, 'armor')            # the lesser ridge
        for k, (x, y, z) in enumerate(((2.0, 5.15, -12.4), (3.2, 5.55, -9.6), (4.2, 6.5, -6.0), (4.0, 7.1, -3.4))):
            B((sgn * x - 0.4, y, z), (0.8, 0.5, 1.0 + 0.2 * (k % 2)), 'armor', (0, sgn * 14, 0))
        S((sgn * 1.6, 5.75, -9.2), (sgn * 2.0, 7.0, -6.6), 0.75, 'horn')                 # small forehead spikes
        S((sgn * 2.8, 6.1, -6.2), (sgn * 3.2, 7.5, -3.4), 0.85, 'horn')
    C((0.0, 4.95, -12.6), (1.6 * bw, 0.95 * bw, 2.8), 'brow', (-12, 0, 0))               # the point of the V
    R((0.0, 5.65, -10.8), (0.0, 6.45, -3.6), 1.5 * bw, 0.85 * bw, 'brow')                # the forehead's armour
    for k, (z, w_) in enumerate(((-9.0, 1.3), (-6.6, 1.5), (-4.2, 1.2))):
        B((-w_ / 2, 6.35 + 0.12 * k, z), (w_, 0.45, 1.3), 'armor', (-8, 0, 0))
    # cheek spikes, swept back and a little out: one big one, two middling, small barbs round them, scales between
    for sgn in (-1.0, 1.0):
        S((sgn * 4.9, 0.9, -3.8), (sgn * (5.0 + 3.2 * ck), 0.2, -3.8 + 8.4 * ck), 1.6, 'horn', steps=3)
        S((sgn * 4.8, -0.5, -5.6), (sgn * (4.8 + 2.4 * ck), -2.0, -5.6 + 6.0 * ck), 1.1, 'horn')
        S((sgn * 4.7, 2.3, -5.2), (sgn * (4.7 + 2.3 * ck), 3.1, -5.2 + 5.8 * ck), 1.0, 'horn')
        S((sgn * 4.4, -1.5, -2.2), (sgn * (4.4 + 1.4 * ck), -2.9, -2.2 + 3.6 * ck), 0.7, 'horn')
        S((sgn * 4.3, 0.4, 0.0), (sgn * (4.3 + 1.4 * ck), -0.1, 3.0 * ck), 0.65, 'horn')
        S((sgn * 4.5, 3.4, -2.8), (sgn * (4.5 + 1.4 * ck), 4.4, -2.8 + 3.4 * ck), 0.6, 'horn')
        for k, (y, z) in enumerate(((-0.8, -7.0), (0.3, -5.8), (-1.7, -3.8), (1.6, -3.2))):
            B((sgn * (4.75 + 0.1 * k) - 0.35, y, z), (0.7, 0.6, 0.9), 'armor', (0, sgn * 10, 0))
        # (0.2.0 face) the lower cheek, layered with spikes from under the eye back to the hinge of the jaw and on down
        # towards the neck: big ones swept out (35-55 degrees), back and down, middling ones between them, small
        # pointed scales round their roots
        for x, y, z, out_, down, back, w in ((4.5, -1.3, -8.6, 3.6, 2.2, 3.0, 1.15), (4.7, -1.9, -5.0, 4.2, 2.8, 3.6, 1.25),
                                            (4.6, -2.4, -1.6, 3.4, 3.0, 3.4, 1.1)):
            S((sgn * x, y, z), (sgn * (x + out_ * ck), y - down, z + back * ck), w, 'horn', steps=3)
        for k, (x, y, z) in enumerate(((4.1, -0.4, -10.4), (4.6, -0.9, -6.8), (4.6, -2.1, -3.4), (4.4, -0.9, -2.6),
                                       (4.2, -2.9, -0.2), (4.0, -1.6, 1.0), (4.5, 1.2, -9.2))):
            L = 2.2 + 0.25 * (k % 3)
            S((sgn * x, y, z), (sgn * (x + L * 0.75 * ck), y - L * 0.45, z + L * 0.6 * ck), 0.72, 'horn', steps=2)
        for k, (x, y, z) in enumerate(((4.3, -0.1, -9.6), (4.5, -1.5, -7.6), (4.7, -0.3, -5.4), (4.6, -2.6, -5.8),
                                       (4.7, -1.1, -4.2), (4.5, -2.8, -2.6), (4.4, -0.2, -1.4), (4.2, -2.2, 0.4),
                                       (4.1, -3.2, -1.2), (4.3, 0.8, -7.6))):
            S((sgn * x, y, z), (sgn * (x + 0.9), y - 0.55, z + 0.7), 0.46, 'horn', steps=2)
    # the crown: two great horns from thick roots, swept back and diverging a little, curving up at their tips,
    # ridged where they grew; two more above them; spikes round their roots and along the back of the skull
    ridges = v['ridges']
    for sgn in (-1.0, 1.0):
        # (0.2.0 face) swept out as well as back (some 30 degrees out of the upright), a fifth longer: a broad crown
        # reaching out beyond his skull
        base = P + (sgn * 2.6, 4.8, -3.0)
        mid = base + (sgn * 3.3, 3.6, 8.6)
        tip = mid + (sgn * 3.0, 2.8, 7.4)
        m.cbox(h, base + (0, -0.4, 0.4), (3.4, 3.2, 3.6), 'horn', (0, sgn * 8, 0), grad='spike')
        m.rod(h, base, mid, 2.7, 2.4, 'horn', ext=0.4, grad='spike')
        m.rod(h, mid - unit(mid - base) * 0.4, mid + (tip - mid) * 0.6, 1.9, 1.7, 'horn', grad='spike')
        m.spike(h, mid + (tip - mid) * 0.5, tip + unit(tip - mid) * 1.6, 1.4, 'horn', steps=2)
        for f in ridges:
            q = base + (mid - base) * f
            m.rod(h, q - unit(mid - base) * 0.25, q + unit(mid - base) * 0.25, 3.05 - f, 2.7 - f, 'armor')
        m.spike(h, P + (sgn * 3.1, 6.9, 3.0), P + (sgn * 6.9, 12.8, 14.4), 1.55, 'horn', steps=3)
        for k, (x, y, z) in enumerate(((1.9, 5.5, -1.2), (4.1, 4.6, -0.6), (3.1, 3.4, 1.4))):
            B((sgn * x - 0.45, y, z), (0.9, 0.55, 1.2), 'armor', (0, sgn * (8 + 6 * k), 0))
        S((sgn * 1.4, 5.6, -1.0), (sgn * 2.6, 8.9, 3.6), 1.2, 'horn')
        S((sgn * 3.3, 5.0, -6.5), (sgn * 6.4, 7.7, -3.1), 1.0, 'horn')
        S((sgn * 0.8, 5.8, -2.6), (sgn * 1.6, 10.3, 1.8), 1.0, 'horn')
        S((sgn * 2.6, 6.4, 1.6), (sgn * 5.2, 10.8, 6.6), 1.05, 'horn')
    S((0.0, 5.7, -5.0), (0.0, 9.6, -0.5), 1.5, 'horn', 3)
    # his upper teeth: small pointed incisors at the front, a long canine at each corner hanging over the chin,
    # uneven teeth down each side (smaller to the back), outside his narrower lower jaw, so they lap over it
    for sgn in (-1.0, 1.0):
        for x, L in ((0.45, 0.8), (1.1, 1.0)):
            S((sgn * x, LIP, -19.8), (sgn * x * 0.97, LIP - L, -19.55), 0.42, 'tooth')
        S((sgn * 1.68, LIP, -19.0), (sgn * 1.6, LIP - 2.3, -18.5), 0.62, 'tooth')        # the canine
        for k in range(11):
            z = -17.6 + k * 1.1
            L = (1.5, 1.05, 1.35, 0.95, 1.25, 0.9, 1.1, 0.85, 0.95, 0.75, 0.7)[k] * (0.92 + 0.16 * rng.random())
            x = skull_half(z) - 0.3
            S((sgn * x, LIP, z), (sgn * x * 0.985, LIP - L, z + 0.3), 0.52 - 0.02 * k, 'tooth')
    # his lower jaw: hinged near the back of the skull, as long as the muzzle, narrowing forwards in steps; heavy
    # muscles at its back; an angular jawline; layered armour under the chin, and a jagged beard of spikes
    J = P + np.asarray(JAW_HINGE)
    j = m.bone('jaw_%s' % side, h, J)

    def JB(o, s, kind='face', rot=None):
        o = np.asarray(o, float)
        return m.box(j, P + o, s, kind, rot, P + o + np.asarray(s) / 2 if rot else None)

    def JR(a, b, w, hh=None, kind='face', **kw):
        return m.rod(j, P + np.asarray(a, float), P + np.asarray(b, float), w, hh, kind, **kw)

    jk = v['jaw']
    deep = [1.8, 2.1, 2.4, 2.7]
    for i, (z0, z1, half) in enumerate(JAW):
        JB((-half, JAW_TOP - deep[i], z0), (2 * half, deep[i], z1 - z0))
        JB((-half + 0.45, JAW_TOP - 0.1, z0 + 0.1), (2 * half - 0.9, 0.2, z1 - z0 - 0.2), 'mouth')     # its floor
        for sgn in (-1.0, 1.0):
            JB((sgn * (half - 0.25) - 0.22, JAW_TOP - 0.1, z0 + 0.1), (0.44, 0.24, z1 - z0 - 0.2), 'gum')
    JB((-4.0, -5.4, -6.4), (8.0, 3.9, 6.2))                       # the jaw muscles (an eighth heavier)
    JB((-3.4, -3.6, -1.0), (6.8, 2.6, 2.4), 'face')
    JB((-1.15, JAW_TOP + 0.05, -16.2), (2.3, 0.42, 10.6), 'tongue')
    JB((-0.75, JAW_TOP + 0.05, -17.3), (1.5, 0.34, 1.2), 'tongue')
    JB((-2.1, JAW_TOP - 0.12, -6.0), (4.2, 0.3, 3.0), 'mouth')    # the throat, dark, behind the tongue
    for k, (z0, z1, hw, y) in enumerate(((-19.0, -15.2, 1.35, -4.0), (-15.6, -10.4, 1.95, -4.35),
                                        (-10.8, -5.0, 2.7, -4.75), (-5.4, -1.0, 3.2, -5.6))):
        JB((-hw, y - 0.45, z0), (2 * hw, 0.5, z1 - z0), 'plate', (-4, 0, 0))            # chin armour, layered
    for sgn in (-1.0, 1.0):
        JR((sgn * 1.4, -3.8, -19.0), (sgn * 3.4 * jk, -4.75 - 0.2 * (jk - 1) * 10, -4.4), 0.62, 0.85, 'brow')
        JR((sgn * 3.3, -4.6, -5.2), (sgn * 4.0, -3.3, -0.6), 0.75, 0.95, 'brow')
        # the jagged beard (as it always had), and small spikes down along the jaw
        m.spike(j, P + (sgn * 1.0, -4.2, -16.0), P + (sgn * 1.3, -7.0, -13.2), 1.2)
        m.spike(j, P + (sgn * 1.9, -4.5, -11.5), P + (sgn * 2.6, -8.4, -8.0), 1.4)
        m.spike(j, P + (sgn * 2.9, -5.0, -7.0), P + (sgn * 3.8, -8.8, -2.6), 1.5)
        m.spike(j, P + (sgn * 1.0, -4.7, -8.0), P + (sgn * 1.1, -9.6, -4.4), 1.3)
        m.spike(j, P + (sgn * 1.3, -3.9, -18.0), P + (sgn * 1.5, -5.0, -17.0), 0.55, 'horn', steps=2)
        m.spike(j, P + (sgn * 2.4, -4.5, -12.6), P + (sgn * 2.8, -5.5, -11.4), 0.55, 'horn', steps=2)
        # his lower teeth: inside the upper ones and between them (interlocking), short (to the gap when shut)
        m.spike(j, P + (sgn * 1.05, JAW_TOP, -18.6), P + (sgn * 1.0, JAW_TOP + 0.75, -18.8), 0.5, 'tooth')
        for x, L in ((0.38, 0.5), (0.72, 0.6)):
            m.spike(j, P + (sgn * x, JAW_TOP, -19.1), P + (sgn * x, JAW_TOP + L, -19.25), 0.34, 'tooth')
        for k in range(10):
            z = -17.5 + k * 1.15 - 0.5
            L = (0.72, 0.6, 0.7, 0.55, 0.68, 0.52, 0.62, 0.5, 0.55, 0.45)[k] * (0.92 + 0.12 * rng.random())
            x = jaw_half(z) - 0.34
            m.spike(j, P + (sgn * x, JAW_TOP, z), P + (sgn * x * 0.97, JAW_TOP + L, z - 0.2), 0.44 - 0.012 * k, 'tooth')
    m.spike(j, P + (0.0, -4.6, -13.6), P + (0.0, -7.6, -10.6), 1.2)
    # (0.2.0 face) his chin: a thick, pointed central spike under the front of his jaw, angled a little forward, and
    # smaller ones round it, shorter and turned out the further from it (an armoured beard: no hair)
    m.spike(j, P + (0.0, -3.9, -17.6), P + (0.0, -7.2, -19.2), 1.25, 'horn', steps=3)
    for sgn in (-1.0, 1.0):
        for x, y, z, dx, dy, dz, w in ((0.85, -3.9, -17.2, 0.5, -2.4, -0.9, 0.7), (1.3, -4.0, -15.6, 0.9, -2.2, -0.2, 0.68),
                                       (1.85, -4.3, -13.4, 1.2, -1.8, 0.4, 0.6), (2.4, -4.5, -10.4, 1.3, -1.5, 0.7, 0.55)):
            m.spike(j, P + (sgn * x, y, z), P + (sgn * (x + dx), y + dy, z + dz), w, 'horn', steps=2)
        # and along the outside of his lower jaw (opening with it, clear of his mouth)
        for x, y, z, w in ((3.0, -3.6, -9.0, 0.55), (3.3, -4.3, -6.4, 0.6), (3.5, -4.9, -3.6, 0.62)):
            m.spike(j, P + (sgn * x, y, z), P + (sgn * (x + 1.3), y - 1.0, z + 0.9), w, 'horn', steps=2)
    m.bone('mouth_%s' % side, h, P + np.asarray(MOUTH))
    return h


def mirror_cube(c, cx=0.0):
    """A cube mirrored about x = cx (its texels: the original's, mirrored)."""
    ox, oy, oz = c['origin']
    mc = dict(c)
    mc['origin'] = [round(2 * cx - (ox + c['size'][0]), 3), oy, oz]
    if 'rotation' in c:
        rx, ry, rz = c['rotation']
        mc['rotation'] = [rx, round(-ry, 3), round(-rz, 3)]
        px, py, pz = c['pivot']
        mc['pivot'] = [round(2 * cx - px, 3), py, pz]
    mc['mirror_of'] = c
    return mc


def symmetric(m, bone, cx):
    """Mirror a bone's right-hand cubes (those right of x = cx) onto its left."""
    b = m.by_name[bone]
    extra = []
    for c in b['cubes']:
        mid = c['pivot'][0] if 'rotation' in c else c['origin'][0] + c['size'][0] / 2
        if mid < cx - 0.3:
            extra.append(mirror_cube(c, cx))
    b['cubes'] += extra


# the wings, spread (points in the wings' plane, z = WEB_Z)
SHOULDER = (-13.0, 56.0, 7.0)
ELBOW = (-38.0, 66.0, WEB_Z)
WRIST = (-66.0, 77.0, WEB_Z)
TIPS = [(-110.0, 63.0, WEB_Z), (-98.0, 37.0, WEB_Z), (-74.0, 27.0, WEB_Z)]
TRAIL = (-42.0, 28.0, WEB_Z)        # the trailing edge below his elbow
FLANK = (-15.0, 33.0, WEB_Z)        # where the membrane meets his side


def scallops(a, b, n, depth):
    """A scalloped edge from a to b (2-D): n arcs bowing in by depth (towards +y, the wing's inside)."""
    a, b = np.asarray(a, float), np.asarray(b, float)
    d = b - a
    normal = unit((-d[1], d[0]))
    pts = []
    for i in range(n):
        for k in range(1, 7):
            f = (i + k / 7) / n
            s = math.sin(math.pi * k / 7)
            pts.append(a + d * f + normal * depth * s)
        pts.append(a + d * (i + 1) / n)
    return pts


def web(m, name, parent, pivot, polygon):
    """A membrane panel: a flat, double-sided sheet, authored where it lies with the wing spread, on two bones
    pivoting at `pivot`: wing_webN (turned and scaled) holding wing_webN_skin (turned), so that any wing pose can
    stretch it, exactly, between the bones it hangs from (solve_webs)."""
    outer = m.bone(name, parent, pivot)
    skin = m.bone(name.replace('_r', '_skin_r'), outer, pivot)
    xs, ys = [q[0] for q in polygon], [q[1] for q in polygon]
    x0, x1, y0, y1 = min(xs), max(xs), min(ys), max(ys)
    c = m.box(skin, (x0, y0, WEB_Z), (x1 - x0, y1 - y0, 0.0), 'membrane')
    c['polygon'] = [(q[0], q[1]) for q in polygon]
    return outer


# (0.2.0) his wing hands: at each wrist, where his one great claw was, a compact palm (wing_claw: the bone the claw
# was on) and three clawed fingers of three joints each (wing_digit_<finger>_<1-3>), each ending in a talon
# (wing_talon_<finger>): the inner one shorter and turned in (a gripping finger), the middle the longest, the outer
# turned out. Authored straight, fanned a little at their roots; the poses curl them (hand_pose).
HAND_AXIS = unit((-1.0, 4.0, -2.0))       # the way the palm points from the wrist (up and forward, the wing spread)
HAND_ROOT = (0.0, 2.0, -1.5)              # off the wrist (WRIST)
PALM = 3.4                                # the palm's length
FINGERS = {                               # its offset across the palm, its fan (degrees inwards), its joints' lengths
    'inner': (1.25, 20.0, (2.3, 1.85, 1.45)),
    'middle': (0.0, 0.0, (2.8, 2.25, 1.75)),
    'outer': (-1.2, -17.0, (2.45, 1.95, 1.55)),
}
FINGER_W = {'inner': 1.5, 'middle': 1.45, 'outer': 1.3}


def hand_frame():
    """The palm's axis, the way across it (inwards, towards his body), and the way his fingers curl (back, towards
    the membrane: the palm's underside, which faces the ground when he stands on his wings), the wing spread."""
    a = HAND_AXIS
    u = unit(np.array([1.0, 0.0, 0.0]) - a[0] * a)
    c = np.array([0.0, 0.0, 1.0])
    c = unit(c - np.dot(c, a) * a - np.dot(c, u) * u)
    return a, u, c


def rodrigues(axis, deg):
    k = unit(axis)
    th = math.radians(deg)
    K = np.array([[0, -k[2], k[1]], [k[2], 0, -k[0]], [-k[1], k[0], 0]])
    return np.eye(3) + math.sin(th) * K + (1 - math.cos(th)) * K @ K


def finger_dir(name):
    a, u, c = hand_frame()
    return rodrigues(c, FINGERS[name][1]) @ a       # fanned in the palm's plane


def finger_points(name):
    """Its root (on the palm's end) and each joint after it, the wing spread (right wing)."""
    a, u, c = hand_frame()
    W = np.array(WRIST)
    root = W + np.array(HAND_ROOT) + a * PALM + u * FINGERS[name][0]
    d = finger_dir(name)
    pts = [root]
    for L in FINGERS[name][2]:
        pts.append(pts[-1] + d * L)
    return pts


def hand(m, ha):
    """The palm (on wing_claw_r) and its three fingers."""
    a, u, c = hand_frame()
    W = np.array(WRIST)
    C0 = W + np.array(HAND_ROOT)
    cl = m.bone('wing_claw_r', ha, C0)
    C1 = C0 + a * PALM
    # a broad upper surface, narrower beneath; knuckle armour; scales; a darker fold at the wrist
    m.rod(cl, C0 - a * 0.6, C1 + a * 0.2, 4.4, 2.6, 'armor', across=u)
    m.rod(cl, C0 - c * 0.5, C1 - c * 0.6, 3.4, 1.6, 'hide', across=u)
    m.rod(cl, C0 - a * 1.2, C0 + a * 1.0, 5.0, 3.0, 'hide', across=u)            # the wrist, thickened
    m.rod(cl, C0 - a * 0.9 + c * 0.9, C0 + a * 0.3 + c * 1.2, 3.6, 0.6, 'recess', across=u)
    for k, f in enumerate((0.25, 0.6)):
        q = C0 + a * (PALM * f) - c * 1.25
        m.rod(cl, q, q + a * 1.4, 3.6 - 0.6 * k, 0.5, 'armor', across=u)
    for name in FINGERS:
        root = finger_points(name)[0]
        m.cbox(cl, root - c * 0.35, (1.9, 1.7, 1.9), 'osteo', (12, 0, 8 * FINGERS[name][0]))
    for name, (off, fan, lengths) in FINGERS.items():
        pts = finger_points(name)
        d = finger_dir(name)
        w = FINGER_W[name]
        parent = cl
        for k in range(3):
            b = m.bone('wing_digit_%s_%d_r' % (name, k + 1), parent, pts[k])
            ww = w * (1.0 - 0.14 * k)
            m.rod(b, pts[k] - d * 0.25, pts[k + 1] + d * 0.15, ww, ww * 0.9, 'hide', across=u)
            m.rod(b, pts[k] - c * (ww * 0.42) + d * 0.15, pts[k + 1] - c * (ww * 0.42) - d * 0.25, ww * 0.82, 0.4,
                  'armor', across=u)                                               # scales along its back
            m.cbox(b, pts[k] - c * 0.1, np.array([1.0, 1.0, 1.0]) * ww * 1.12, 'osteo',
                   (8 * k, 0, 6 * off))                                            # its knuckle
            parent = b
        # its talon: broad at the root, narrowing, curving down (towards c) and a little in
        t = m.bone('wing_talon_%s_r' % name, parent, pts[3])
        r0 = pts[3] - d * 0.2
        L = {'inner': 2.4, 'middle': 2.8, 'outer': 2.4}[name]
        inward = u * (0.25 if name != 'outer' else -0.15)
        m.hook(t, r0, [r0 + d * L * 0.45 + c * L * 0.08 + inward * 0.4,
                       r0 + d * L * 0.85 + c * L * 0.34 + inward * 0.8,
                       r0 + d * L * 1.0 + c * L * 0.78 + inward], w * 0.95, 'talon')
    return cl


def wing(m, parent):
    S, E, W = map(np.array, (SHOULDER, ELBOW, WRIST))
    sh = m.bone('wing_shoulder_r', parent, S)
    m.cbox(sh, S + (-1.0, 0.5, 0.5), (8.8, 8.8, 9.8), 'armor')                        # (0.2.0: heavier)
    m.cbox(sh, S + (-2.0, 3.4, 0.0), (7.6, 3.2, 10.6), 'armor', (0, 0, -10))
    bumps(m, sh, S + (-1.0, 0.5, 0.5), (4.4, 4.4, 4.9), ('+y', '-x', '-z', '+z'), 7, 81, (1.0, 1.9), side=0.0)
    up = m.bone('wing_upper_r', sh, S)
    Se = np.array([S[0], S[1], WEB_Z])
    m.rod(up, S, E, 5.6, 5.0, 'bone', ext=1.0)
    m.rod(up, S + (0, 2.4, 0), E + (0, 2.6, 0), 3.4, 3.0, 'armor', ext=0.5)            # armoured leading edge
    m.rod(up, S + (0, 4.2, 0), E + (0, 4.3, 0), 1.2, 1.0, 'armor', ext=0.2)            # (0.2.0) its sharp crest
    m.rod(up, S + (0.6, -2.4, 0.8), E + (2.0, -2.0, 0.6), 3.8, 3.2, 'hide', ext=0.2)   # the muscle under it
    for f in (0.25, 0.55, 0.85):                                                      # its plates
        p = S + (E - S) * f + (0, 3.6, 0)
        m.rod(up, p, p + unit(E - S) * 6.0 + (0, 0.6, 0), 2.6, 1.6, 'armor')
    for k in range(6):                                                                 # scales along it
        q = S + (E - S) * (0.1 + 0.15 * k) + (0, 1.2 - (k % 2) * 2.0, -2.6 - 0.2 * (k % 3))
        m.rod(up, q, q + unit(E - S) * 3.2, 2.0, 0.6, 'armor', across=(0, 1, 0))
    bumps(m, up, (S + E) / 2 + (0, 2.6, 0), (6.0, 1.2, 2.4), ('+y', '-z'), 5, 82, (0.9, 1.6), side=0.0)
    fo = m.bone('wing_fore_r', up, E)
    m.cbox(fo, E, (5.6, 5.6, 5.6), 'armor')
    m.cbox(fo, E + (0.2, 1.0, 0.4), (4.4, 3.4, 4.8), 'osteo', (10, 14, -8))             # (0.2.0) the elbow armoured
    m.rod(fo, E, W, 4.0, 3.8, 'bone', ext=0.6)
    m.rod(fo, E + (0, 2.2, 0), W + (0, 2.2, 0), 2.6, 2.4, 'armor', ext=0.3)
    m.rod(fo, E + (0, 3.5, 0), W + (0, 3.4, 0), 1.0, 0.8, 'armor')                     # its crest
    m.spike(fo, E + (0, 1.0, 1.2), E + (4.0, 2.0, 5.5), 1.3, 'claw', steps=2)          # a spur at the elbow
    for k in range(5):
        q = E + (W - E) * (0.1 + 0.18 * k) + (0, -0.6 + (k % 2) * 0.8, -2.0)
        m.rod(fo, q, q + unit(W - E) * 3.0, 1.8, 0.55, 'armor', across=(0, 1, 0))
    ha = m.bone('wing_hand_r', fo, W)
    m.cbox(ha, W, (6.1, 5.6, 5.6), 'armor')                                           # (0.2.0) a thicker wrist
    m.cbox(ha, W + (0.4, 2.2, 0.6), (3.8, 2.0, 4.0), 'osteo', (0, 12, -10))
    hand(m, ha)
    fingers = []
    for i, T in enumerate(TIPS):
        T = np.array(T)
        f = m.bone('wing_finger%d_r' % (i + 1), ha, W)
        m.rod(f, W, W + (T - W) * 0.5, 2.8, 2.6, 'bone', ext=0.5)
        m.rod(f, W + (T - W) * 0.45, W + (T - W) * 0.85, 2.0, 1.9, 'bone')
        m.rod(f, W + (T - W) * 0.8, T, 1.3, 1.2, 'bone')
        m.cbox(f, W + (T - W) * 0.5, (2.9, 2.9, 2.9), 'armor')                        # a knuckle
        m.cbox(f, W + (T - W) * 0.82, (2.1, 2.1, 2.1), 'osteo', (10, 8, 0))             # (0.2.0) and the next joint
        m.rod(f, W + (T - W) * 0.08 + (0, 1.3, 0), W + (T - W) * 0.42 + (0, 1.2, 0), 1.0, 0.6, 'armor')   # a ridge
        m.spike(f, T - unit(T - W) * 1.5, T + unit(T - W) * 3.0, 1.3, 'claw', steps=2)
        fingers.append(f)
    # the membrane, one sheet from his fingertips to his flank, in panels: finger to finger; the last finger to the
    # elbow; from there its trailing edge to his flank; and the arm to his side. Every edge two panels share runs
    # between two of the points they're pinned at (solve_webs), so however the wing moves they meet all along it:
    # it never tears into separate pieces.
    T1, T2, T3 = (np.array(t[:2]) for t in TIPS)
    W2, E2, S2, F2 = W[:2], E[:2], np.array(SHOULDER[:2]), np.array(FLANK[:2])
    web(m, 'wing_web1_r', ha, W, [W2, T1] + scallops(T1, T2, 2, 5.0))
    web(m, 'wing_web2_r', ha, W, [W2, T2] + scallops(T2, T3, 2, 4.5))
    web(m, 'wing_web3_r', ha, W, [W2, T3, E2])
    web(m, 'wing_web5_r', fo, E, [E2, T3] + scallops(T3, F2, 3, 4.2))
    web(m, 'wing_web4_r', parent, Se, [S2, E2, F2])
    # where its membranes are pinned (bones of their own, no cubes: as it's drawn, client.render.WingWebs stretches
    # each membrane between them, from wherever the animation has put the wing)
    for i, f in enumerate(fingers):
        m.bone('wing_tip%d_r' % (i + 1), f, TIPS[i])
    m.bone('wing_elbow_r', up, E)
    m.bone('wing_flank_r', parent, FLANK)
    # more of him: spurs along the upper arm's leading edge, plates down the forearm, a spike on each knuckle
    for f in (0.2, 0.5, 0.8):
        p = S + (E - S) * f + (0, 5.2, 0)
        m.spike(up, p, p + unit(E - S) * 2.6 + (0, 3.4, 0), 1.2, 'claw', steps=2)
    for f in (0.2, 0.5, 0.8):
        p = E + (W - E) * f + (0, 3.4, 0)
        m.rod(fo, p, p + unit(W - E) * 5.0 + (0, 0.4, 0), 2.2, 1.4, 'armor')
    for f in (0.35, 0.65):                                                            # (0.2.0) small keratin points
        p = E + (W - E) * f + (0, 4.0, 0)
        m.spike(fo, p, p + unit(W - E) * 1.6 + (0, 2.0, 0.4), 0.7, 'claw', steps=2)
    for f in fingers:
        i = fingers.index(f)
        T = np.array(TIPS[i])
        k = W + (T - W) * 0.5
        m.spike(f, k + (0, 1.2, 0), k + unit(T - W) * 1.6 + (0, 3.6, 0), 0.9, 'claw', steps=2)


def leg(m, parent):
    hip, knee, ankle, ball = map(np.array, ((-9.5, 30.0, 8.0), (-11.5, 17.0, 0.5), (-11.5, 8.0, 7.5),
                                           (-11.5, 2.6, 2.0)))
    th = m.bone('leg_thigh_r', parent, hip)
    m.rod(th, hip + (0, 2.5, 0), knee, 11.0, 12.1, 'hide', ext=1.5)                     # (0.2.0: a tenth heavier)
    m.rod(th, hip + (-5.0, 1.0, 0.0), knee + (-4.6, 3.0, 0.5), 9.4, 2.4, 'armor', across=(0, 0, 1))  # outer plate
    m.rod(th, hip + (-1.0, 0.5, -5.0), knee + (0, 1.5, -2.9), 7.4, 3.0, 'armor')       # its front
    m.rod(th, hip + (4.6, 1.0, 1.0), knee + (4.4, 2.5, 0.8), 6.0, 1.4, 'hide', across=(0, 0, 1))   # inner, smaller scales
    sh = m.bone('leg_shin_r', th, knee)
    m.cbox(sh, knee, (7.0, 6.5, 7.0), 'armor')
    m.cbox(sh, knee + (0, 0.6, -3.5), (5.0, 4.6, 1.8), 'osteo', (-12, 0, 0))             # (0.2.0) a kneecap
    # (no spur at the knee, nor spikes off it: the owner took his knee spurs off in Blockbench)
    m.rod(sh, knee + (0, -2.6, 0.4), knee + (0, -3.4, 0.4), 6.4, 6.6, 'recess')          # the joint's fold
    m.rod(sh, knee, ankle, 6.6, 6.2, 'hide', ext=1.0)
    m.rod(sh, knee + (0, 0, -2.4), ankle + (0, 0.5, -2.0), 4.0, 2.0, 'armor')
    m.rod(sh, knee + (0, -1.0, 2.6), ankle + (0, 1.6, 2.2), 4.6, 2.6, 'hide')            # (0.2.0) his calf
    for k in range(3):                                                                  # long shin plates
        q = knee + (ankle - knee) * (0.15 + 0.28 * k)
        m.cbox(sh, q + (0, 0, -3.2), (4.2 - 0.4 * k, 3.4, 1.1), 'armor', (-30, 0, 0))
    for f in (0.3, 0.65):                                                               # scales down the thigh
        p = hip + (knee - hip) * f + (-6.1, 0.0, 1.0)
        m.rod(th, p, p + unit(knee - hip) * 4.0 + (0.0, 0.0, 1.0), 4.4, 1.2, 'armor')
    bumps(m, th, hip + (knee - hip) * 0.45 + (-5.6, 0, 0), (1.2, 4.0, 4.0), ('-x', '-z', '+y'), 7, 91, (1.1, 2.0),
          side=0.0)
    ft = m.bone('leg_foot_r', sh, ankle)
    m.rod(ft, ankle, ball, 5.2, 5.0, 'hide', ext=1.0)
    m.rod(ft, ankle + (0, 0.6, -1.0), ankle + (0, -0.4, -2.6), 6.0, 5.2, 'armor')        # (0.2.0) a stronger ankle
    m.box(ft, ball + (-3.8, -2.6, -3.5), (7.6, 3.8, 9.0), 'hide')
    m.spike(ft, ball + (0, -1.4, 3.8), ball + (0, -2.2, 8.4), 1.6, 'talon', steps=2)    # the spur behind
    to = m.bone('leg_toes_r', ft, ball + (0, -1.0, -3.0))
    for dx, spread in ((-2.6, -14.0), (0.0, 0.0), (2.6, 14.0)):
        base = ball + (dx, -1.2, -3.0)
        d = np.array([math.sin(math.radians(spread)), 0.0, -math.cos(math.radians(spread))])
        end = base + d * 6.2 + (0, -0.2, 0)
        m.rod(to, base, end, 2.5, 2.3, 'hide', ext=0.6)
        m.rod(to, base + d * 2.0 + (0, 0.9, 0), end + (0, 0.7, 0), 2.0, 0.9, 'armor')
        m.rod(to, base + d * 0.4 + (0, 1.0, 0), base + d * 2.4 + (0, 1.1, 0), 2.2, 0.8, 'armor')   # layered scales
        m.cbox(to, base + d * 3.2 + (0, 0.6, 0), (2.2, 1.6, 2.2), 'osteo', (0, spread, 0))           # its knuckle
        # its claw, hooked down (as the wing talons are)
        r0 = end - d * 0.8 + (0, 0.2, 0)
        m.hook(to, r0, [r0 + d * 1.8 + (0, 0.1, 0), r0 + d * 3.4 + (0, -0.6, 0), r0 + d * 4.2 + (0, -1.8, 0)], 1.7,
               'talon')


TAIL_L = [8.0, 8.0, 7.5, 7.5, 7.0, 7.0, 6.5, 6.0, 6.0, 5.5]
TAIL_PITCH = [-40, -32, -24, -16, -10, -6, -3, -1, 1, 3]
TAIL_YAW = [8, 10, 12, 13, 14, 15, 15, 14, 12, 10]


def tail(m, parent):
    pts = chain((-3.6, 27.0, 13.0), [(L, flat_dir(p, y)) for L, p, y in zip(TAIL_L, TAIL_PITCH, TAIL_YAW)])
    rng = np.random.default_rng(97)
    for i in range(len(pts) - 1):
        a, b = pts[i], pts[i + 1]
        name = m.bone('tail_r_%d' % (i + 1), parent, a)
        w = 8.4 - i * 0.55
        d = unit(b - a)
        up = unit(np.cross(d, (1.0, 0.0, 0.0)))
        out = unit(np.cross(up, d))
        m.rod(name, a, b, w, w * 0.88, 'hide', ext=0.8)
        m.rod(name, a + up * (w * 0.3), a + up * (w * 0.3) + d * TAIL_L[i] * 0.6, w * 0.74, w * 0.6, 'armor')
        m.rod(name, a - up * (w * 0.42), b - up * (w * 0.42), w * 0.66, 0.9, 'plate', grad='plate')
        mid = (a + b) / 2
        m.spike(name, mid + up * (w * 0.42), mid + up * (w * 0.42 + 2.6 - i * 0.12) + d * 2.0, 1.5 - i * 0.05,
                'dorsal' if i < 3 else 'spike', steps=2)
        if i % 2 == 1:
            for sgn in (1.0, -1.0):
                m.spike(name, mid + out * sgn * (w * 0.4), mid + out * sgn * (w * 0.4 + 2.0) + d * 1.4 + up * 0.5,
                        0.9, steps=2)
        # (0.2.0) scales down its sides, lying back along it (smaller towards the tip); lumps near its root
        s = 1.0 - 0.055 * i
        for sgn in (1.0, -1.0):
            for k in range(2):
                q = a + d * TAIL_L[i] * (0.15 + 0.45 * k) + out * sgn * (w * 0.46) + up * (w * (0.12 - 0.24 * k))
                m.rod(name, q, q + d * 2.8 * s, 2.2 * s, 0.6, 'armor', across=up)
        if i < 3:
            for k in range(3 - i):
                q = mid + up * (w * 0.36) + out * rng.uniform(-0.4, 0.4) * w + d * rng.uniform(-0.35, 0.35) * TAIL_L[i]
                m.cbox(name, q, np.array([1.8, 1.0, 2.0]) * rng.uniform(0.8, 1.2, 3), 'osteo',
                       tuple(rng.uniform(-14, 14, 3).round(1)))
        parent = name
    # the mace at its tip: an armoured end, backward-curved spikes, small barbs round them, a sharp point
    a, b = pts[-2], pts[-1]
    d = unit(b - a)
    tip = m.bone('tail_r_tip', parent, b)
    up = np.array([0.0, 1.0, 0.0])
    side = unit(np.cross(up, d))
    m.rod(tip, b - d * 0.5, b + d * 5.4, 5.0, 4.2, 'armor')
    m.rod(tip, b + d * 0.5, b + d * 4.4, 6.0, 2.6, 'hide')
    m.cbox(tip, b + d * 2.4 + up * 1.6, (3.0, 1.4, 3.4), 'osteo', (10, 0, 0))
    m.spike(tip, b + d * 2.6 + up * 1.8, b + d * 4.6 + up * 6.8, 1.9, 'barb')
    m.spike(tip, b + d * 2.4 + side * 2.6, b + d * 4.0 + side * 7.2 + up * 0.6, 1.8, 'barb')
    m.spike(tip, b + d * 2.4 - side * 2.6, b + d * 4.0 - side * 7.2 + up * 0.6, 1.8, 'barb')
    m.spike(tip, b + d * 5.0, b + d * 10.4 + up * 0.8, 2.0, 'barb')
    m.spike(tip, b + d * 1.6 - up * 1.6, b + d * 3.6 - up * 5.2, 1.4, 'barb', steps=2)
    # (0.2.0) curving back towards the root, and barbs among them
    m.hook(tip, b + d * 1.2 + up * 1.4 + side * 1.6, [b + d * 1.0 + up * 3.4 + side * 3.6, b - d * 0.6 + up * 4.8 + side * 4.6],
           1.2, 'barb')
    m.hook(tip, b + d * 1.2 + up * 1.4 - side * 1.6, [b + d * 1.0 + up * 3.4 - side * 3.6, b - d * 0.6 + up * 4.8 - side * 4.6],
           1.2, 'barb')
    for sgn in (1.0, -1.0):
        m.spike(tip, b + d * 3.6 + side * sgn * 2.0 + up * 1.2, b + d * 4.8 + side * sgn * 3.6 + up * 2.6, 0.8, 'barb', steps=2)
        m.spike(tip, b + d * 4.2 + side * sgn * 1.8 - up * 1.0, b + d * 5.4 + side * sgn * 3.4 - up * 2.4, 0.7, 'barb', steps=2)


def body(m):
    root = m.bone('root', None, (0, 0, 0))
    pelvis = m.bone('pelvis', root, (0, 30, 7))
    m.box(pelvis, (-9.5, 23.0, -1.0), (19.0, 13.0, 16.0), 'hide')
    m.box(pelvis, (-11.0, 26.0, 2.0), (22.0, 9.0, 11.0), 'armor')                      # haunches
    m.cbox(pelvis, (0, 31.0, 14.5), (14.0, 9.0, 6.0), 'armor', (-20, 0, 0))            # over the tails' roots
    m.cbox(pelvis, (-5.5, 28.0, 15.5), (6.0, 7.0, 7.0), 'hide', (-30, 0, 0))
    # (0.2.0) osteoderms over his hips and both tails' roots
    bumps(m, pelvis, (0, 30.5, 7.5), (11.0, 4.6, 6.0), ('+y', '-x', '+y'), 10, 61, (1.4, 2.6))
    bumps(m, pelvis, (-5.0, 30.5, 16.5), (3.2, 3.4, 2.6), ('+y', '-x', '+z'), 6, 62, (1.1, 2.0))
    symmetric(m, pelvis, 0.0)
    for k in range(3):                                                                  # plates down his back
        m.cbox(pelvis, (0, 36.0 - k * 0.6, 3.0 + k * 4.2), (12.0 - k, 2.2, 5.2), 'armor', (-12 - k * 4, 0, 0))
    # (0.2.0) dark spines down his back to his tails' roots, smaller as they go
    for k, (y, z, hgt) in enumerate(((36.9, 4.2, 3.6), (36.3, 8.4, 3.0), (35.5, 12.4, 2.5), (33.6, 16.2, 2.0))):
        m.spike(pelvis, (0.0, y, z), (0.0, y + hgt, z + 2.8 + 0.2 * k), 1.5 - 0.15 * k, 'dorsal', steps=2)
    torso = m.bone('torso', pelvis, (0, 34, 6))
    m.cbox(torso, (0, 39.5, 4.5), (19.0, 12.0, 15.0), 'hide', (10, 0, 0))
    m.cbox(torso, (0, 38.5, -3.3), (14.0, 11.0, 2.0), 'plate', (10, 0, 0), grad='belly')  # belly plates
    for k in range(3):
        m.cbox(torso, (0, 45.0 - k * 4.0, 11.2 + k * 0.5), (14.0, 2.4, 6.0), 'armor', (-28, 0, 0))
    for k in range(4):                                                                  # belly scutes
        m.cbox(torso, (0, 34.6 + k * 2.6, -4.5 + k * 0.45), (13.0 - k * 0.4, 1.2, 1.6), 'plate', (10, 0, 0), grad='belly')
    m.cbox(torso, (-9.4, 40.0, 6.0), (2.2, 3.0, 12.0), 'armor', (10, 0, -8))             # a ridge along each flank
    # (0.2.0) scales flowing diagonally down his flanks towards his hips; lumps along his back
    for k in range(5):
        for r in range(2):
            m.cbox(torso, (-9.55 - 0.15 * r, 44.0 - k * 1.9 - r * 1.1, 0.2 + k * 2.1 + r * 1.5), (1.1, 2.0, 3.6),
                   'armor', (10, -6, -24 + 6 * r))
    bumps(m, torso, (0, 45.2, 9.0), (7.0, 0.8, 4.4), ('+y', '-x'), 6, 63, (1.2, 2.2))
    symmetric(m, torso, 0.0)
    for k, (y, z, hgt) in enumerate(((46.0, 8.6, 3.2), (44.6, 12.2, 2.8))):
        m.spike(torso, (0.0, y, z), (0.0, y + hgt, z + 2.8), 1.6 - 0.1 * k, 'dorsal', steps=2)
    chest = m.bone('chest', torso, (0, 44, 4))
    # (0.2.0) a deeper chest, heavier shoulders under the wings' roots, a sternum and pectorals
    m.cbox(chest, (0, 50.0, 2.0), (31.0, 16.0, 20.8), 'hide', (14, 0, 0))
    m.cbox(chest, (0, 47.5, -9.0), (20.0, 13.5, 5.6), 'hide', (14, 0, 0))                # the breast
    m.cbox(chest, (0, 47.0, -11.9), (16.0, 12.0, 1.2), 'plate', (14, 0, 0), grad='belly')
    m.cbox(chest, (0, 54.5, 9.0), (22.0, 6.0, 14.0), 'armor', (8, 0, 0))                # the hump of his back
    m.cbox(chest, (-17.0, 52.8, 2.5), (11.3, 13.6, 17.0), 'hide', (14, 0, -6))          # shoulders
    m.cbox(chest, (-18.6, 57.6, 2.5), (9.6, 4.4, 17.0), 'armor', (14, 0, -16))         # their plates
    m.cbox(chest, (-21.4, 53.0, 2.5), (5.4, 6.6, 15.0), 'armor', (14, 0, -32))
    m.cbox(chest, (-11.0, 44.0, -3.6), (6.0, 8.0, 9.0), 'armor', (14, 0, 8))           # the pectorals' edge
    m.cbox(chest, (-6.0, 46.4, -11.6), (8.4, 9.6, 2.4), 'hide', (14, 12, 0))           # a pectoral
    m.cbox(chest, (-9.0, 52.2, -3.6), (8.0, 7.0, 8.0), 'hide', (24, 0, 14))            # muscle into the side neck
    # the shoulders' armour: eight great plates of it each side, irregular, lumps round them, backward points
    for c, sz, r in (((-15.5, 59.6, -1.0), (5.0, 2.2, 6.0), (20, 10, -12)),
                     ((-20.0, 59.0, 4.0), (5.6, 2.4, 6.4), (8, -6, -22)),
                     ((-23.6, 55.6, 0.0), (2.4, 5.4, 6.0), (10, 4, -34)),
                     ((-23.0, 51.0, 6.0), (2.4, 5.0, 5.4), (14, -8, -40)),
                     ((-18.0, 56.4, 10.4), (5.0, 3.4, 2.2), (-10, 6, -18)),
                     ((-13.0, 60.0, 6.0), (4.4, 2.0, 5.0), (-6, -10, -8)),
                     ((-21.8, 49.0, -3.0), (2.2, 4.4, 4.6), (18, 12, -38)),
                     ((-17.0, 52.0, -6.6), (4.6, 4.2, 2.0), (22, 18, -10))):
        m.cbox(chest, c, sz, 'osteo', r)
    bumps(m, chest, (-17.0, 52.8, 2.5), (5.8, 7.0, 8.6), ('+y', '-x', '-z', '+z'), 10, 64, (1.0, 2.0))
    for b0, t0 in (((-19.0, 60.4, 6.0), (-21.0, 62.0, 11.4)), ((-23.9, 56.0, 4.0), (-27.2, 56.6, 8.8)),
                   ((-16.0, 61.2, 2.0), (-17.2, 63.6, 6.8))):
        m.spike(chest, b0, t0, 1.25, 'spike', steps=2)
    for k in range(4):                                                                  # overlapping back plates
        m.cbox(chest, (-6.0, 56.5 - k * 3.4, 12.0 + k * 1.6), (8.0, 2.4, 8.0), 'armor', (-36, 0, -10))
    for k in range(4):                                                                  # scutes across his breast
        m.cbox(chest, (0, 43.4 + k * 3.0, -12.9 + k * 0.75), (15.0 - k * 0.6, 1.2, 1.4), 'plate', (14, 0, 0), grad='belly')
    for k in range(3):                                                                  # ribs of armour down his sides
        m.cbox(chest, (-15.6, 46.0 - k * 3.6, 6.0 + k * 0.8), (2.0, 2.2, 13.0), 'armor', (14, 0, -4))
    bumps(m, chest, (-6.0, 57.0, 8.0), (5.0, 1.0, 5.0), ('+y',), 6, 65, (1.2, 2.2))         # over his upper back
    bumps(m, chest, (-9.0, 55.0, -2.0), (3.4, 1.6, 3.4), ('+y', '-z'), 5, 66, (0.9, 1.7))   # round the necks' roots
    symmetric(m, chest, 0.0)
    m.rod(chest, (0, 40.6, -12.9), (0, 53.4, -9.6), 2.0, 1.2, 'armor')                  # the sternum's ridge
    # collars where his necks meet him
    m.cbox(chest, (0, 56.0, -2.4), (10.0, 5.0, 10.0), 'armor', (24, 0, 0))
    m.cbox(chest, (-9.0, 54.0, -0.8), (9.6, 5.0, 9.6), 'armor', (24, 0, 12))
    m.cbox(chest, (9.0, 54.0, -0.8), (9.6, 5.0, 9.6), 'armor', (24, 0, -12))
    # the cluster of spear spikes on his upper back, between and behind his necks (not quite symmetrical): (0.2.0)
    # darker, on broad roots, lesser spines among them
    sp = m.bone('back_spikes', chest, (0, 56, 6))
    for base, tip, w in (((0.0, 57.5, 4.0), (0.6, 75.0, 14.5), 3.0),
                         ((-4.2, 57.0, 5.5), (-8.0, 72.5, 15.0), 2.7),
                         ((4.4, 57.0, 5.0), (8.6, 74.0, 13.5), 2.8),
                         ((-1.8, 56.5, 8.6), (-3.6, 69.0, 21.0), 2.5),
                         ((2.2, 56.2, 9.2), (4.4, 67.5, 22.0), 2.4),
                         ((-7.4, 55.6, 8.0), (-14.0, 64.5, 17.6), 2.2),
                         ((7.6, 55.4, 8.6), (13.4, 63.0, 18.6), 2.1),
                         ((0.0, 55.2, 12.0), (-0.8, 63.0, 23.5), 2.2),
                         ((-3.0, 54.0, 13.4), (-5.4, 59.6, 23.0), 1.7),
                         ((3.4, 53.6, 13.0), (6.6, 59.0, 22.4), 1.6)):
        base, tip = np.array(base), np.array(tip)
        m.cbox(sp, base - unit(tip - base) * 0.6, (w * 1.5, w * 0.9, w * 1.5), 'dorsal', (-20, 0, 0), grad='spike')
        m.spike(sp, base, tip, w, 'dorsal')
    for base, tip, w in (((-2.2, 56.8, 6.6), (-3.4, 63.6, 12.2), 1.3), ((2.6, 56.6, 7.2), (3.6, 62.8, 13.0), 1.2),
                         ((-5.6, 55.8, 10.6), (-8.4, 60.6, 15.6), 1.1), ((5.8, 55.4, 11.0), (8.8, 60.0, 16.2), 1.0),
                         ((-1.4, 54.6, 14.8), (-2.2, 58.8, 19.6), 1.0), ((1.6, 54.2, 15.0), (2.6, 58.0, 19.8), 0.9)):
        m.spike(sp, base, tip, w, 'dorsal', steps=2)
    return pelvis, torso, chest


def region(name):
    """Which of him a bone is (the scales painted on it follow it)."""
    if name.startswith(('head_', 'jaw_')):
        return 'head'
    if name.startswith('neck_'):
        return 'neck'
    if name.startswith('tail_'):
        i = name.rsplit('_', 1)[1]
        return 'tail%d' % (10 if i == 'tip' else int(i) - 1) if name[5] in 'rl' else 'tail0'
    if name.startswith(('wing_claw', 'wing_digit', 'wing_talon')):
        return 'hand'
    if name.startswith('wing_'):
        return 'wing'
    if name.startswith('leg_thigh'):
        return 'thigh'
    if name.startswith('leg_'):
        return 'shin'
    if name == 'torso':
        return 'belly'
    if name == 'pelvis':
        return 'hips'
    return 'chest'


def build():
    m = Model()
    pelvis, torso, chest = body(m)
    for side in ('c', 'r'):
        top, at, d = neck(m, side, chest)
        head(m, side, top, at)
    wing(m, chest)
    leg(m, pelvis)
    tail(m, pelvis)
    m.mirror()
    # (0.2.0) his left head its own (not his right one's mirror image): built where it is, with its own variant
    other = Model()
    head(other, 'l', None, m.by_name['head_l']['pivot'])
    for name in ('head_l', 'jaw_l'):
        m.by_name[name]['cubes'] = other.by_name[name]['cubes']
    for b in m.bones:
        for c in b['cubes']:
            c['region'] = region(b['name'])
    return m


def world_points(m, pose=None):
    """Every cube corner, posed, in geo space (for bounds)."""
    mats = rp.bone_matrices(m.bones, pose)
    pts = []
    for b in m.bones:
        M = mats[b['name']]
        for c in b['cubes']:
            C = M
            if 'rotation' in c:
                px, py, pz = c['pivot']
                rx, ry, rz = c['rotation']
                C = M @ rp.about_pivot([-px, py, pz], rp.rot_matrix(math.radians(-rx), math.radians(-ry),
                                                                      math.radians(rz)))
            ox, oy, oz = c['origin']
            w, h, d = c['size']
            for cx in (ox, ox + w):
                for cy in (oy, oy + h):
                    for cz in (oz, oz + d):
                        p = C @ np.array([-cx, cy, cz, 1.0])
                        pts.append((-p[0], p[1], p[2]))
    return np.array(pts)


# ---------------------------------------------------------------- texture
# (geo space) the corners of each face: top-left, top-right, bottom-right, bottom-left, as GeckoLib maps its UVs
def face_corners(c):
    (ox, oy, oz), (w, h, d) = c['origin'], c['size']
    X0, X1, Y0, Y1, Z0, Z1 = ox, ox + w, oy, oy + h, oz, oz + d
    return {
        'north': [(X0, Y1, Z0), (X1, Y1, Z0), (X1, Y0, Z0), (X0, Y0, Z0)],
        'south': [(X1, Y1, Z1), (X0, Y1, Z1), (X0, Y0, Z1), (X1, Y0, Z1)],
        'east': [(X0, Y1, Z1), (X0, Y1, Z0), (X0, Y0, Z0), (X0, Y0, Z1)],
        'west': [(X1, Y1, Z0), (X1, Y1, Z1), (X1, Y0, Z1), (X1, Y0, Z0)],
        'up': [(X0, Y1, Z1), (X1, Y1, Z1), (X1, Y1, Z0), (X0, Y1, Z0)],
        'down': [(X0, Y0, Z0), (X1, Y0, Z0), (X1, Y0, Z1), (X0, Y0, Z1)],
    }


NORMALS = {'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (-1, 0, 0), 'west': (1, 0, 0), 'up': (0, 1, 0),
           'down': (0, -1, 0)}


def density(c):
    """Texels a unit: (0.2.0) more on his faces and talons, most on his eyes (an iris and a slit of a pupil), fewer on
    his membranes' broad sheets."""
    if c['kind'] == 'eye':
        return EYE_DENSITY
    if c['kind'] in CLOSE_KINDS:
        return CLOSE_UP
    return COARSE.get(c['kind'], DENSITY)


def texels(n, dens=None):
    return max(1, int(round(n * (DENSITY if dens is None else dens))))


def face_sizes(c):
    w, h, d = c['size']
    k = density(c)
    if d == 0:
        return {'north': (texels(w, k), texels(h, k))}
    return {'north': (texels(w, k), texels(h, k)), 'south': (texels(w, k), texels(h, k)),
            'east': (texels(d, k), texels(h, k)), 'west': (texels(d, k), texels(h, k)),
            'up': (texels(w, k), texels(d, k)), 'down': (texels(w, k), texels(d, k))}


def original(c):
    """The cube whose texels a cube uses, and whether they're mirrored."""
    flip = False
    while 'mirror_of' in c:
        c, flip = c['mirror_of'], not flip
    return c, flip


def share_key(c):
    if c['kind'] == 'membrane':
        return id(c)
    return (c['kind'], c.get('grad'), c.get('region'), c.get('span'), tuple(round(v, 2) for v in c['size']))


def layout(m):
    """Give every original cube's faces a place on the sheet (shelves, tallest first); shapes repeat share."""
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
    """A cube's per-face UV (its texels, or its original's, mirrored for a mirrored cube)."""
    o, flip = original(c)
    o = o.get('uv_of', o)
    out = {}
    for face in face_sizes(c):
        src = face
        if flip and face in ('east', 'west'):
            src = 'west' if face == 'east' else 'east'
        if src == 'south' and 'south' not in o['rects']:          # a membrane's back: its front, mirrored
            x, y, w, h = o['rects']['north']
            out[face] = {'uv': [x + w, y], 'uv_size': [-w, h]}
            continue
        x, y, w, h = o['rects'][src]
        if flip:
            out[face] = {'uv': [x + w, y], 'uv_size': [-w, h]}
        else:
            out[face] = {'uv': [x, y], 'uv_size': [w, h]}
    if c['kind'] == 'membrane':
        out['south'] = {'uv': [out['north']['uv'][0] + out['north']['uv_size'][0], out['north']['uv'][1]],
                        'uv_size': [-out['north']['uv_size'][0], out['north']['uv_size'][1]]}
    return out


def vnoise(p, scale, seed):
    """Smooth value noise in [0, 1] at points p (..., 3), features about `scale` units apart."""
    q = np.asarray(p, float) / scale
    i = np.floor(q).astype(np.int64)
    f = q - i
    f = f * f * (3 - 2 * f)

    def h(ix, iy, iz):
        n = (ix * 73856093) ^ (iy * 19349663) ^ (iz * 83492791) ^ (seed * 2654435761)
        n = (n ^ (n >> 13)) * 1274126177
        return ((n ^ (n >> 16)) & 0xffff) / 65535.0

    out = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                wgt = (f[..., 0] if dx else 1 - f[..., 0]) * (f[..., 1] if dy else 1 - f[..., 1]) * \
                      (f[..., 2] if dz else 1 - f[..., 2])
                out = out + wgt * h(i[..., 0] + dx, i[..., 1] + dy, i[..., 2] + dz)
    return out


def hexc(s):
    return np.array([int(s[i:i + 2], 16) for i in (1, 3, 5)], float) / 255.0


# (0.2.0) his palette: golds, bronzes and ochres, weathered, organic (not a statue of gold blocks)
RECESS, SEAM, DBRONZE, ABRONZE, WGOLD, GOLD, RAISED, GOLD_HI, PALE, IVORY, KERATIN, CHAR_TIP = (
    hexc(c) for c in ('#302211', '#493218', '#654721', '#7b5728', '#957035', '#b18a3e', '#c7a14e', '#d9b460',
                      '#e5cb83', '#d7c59a', '#302820', '#1d1d1b'))
CHAR = SEAM
DORSAL = [hexc(c) for c in ('#987235', '#70502a', '#50391f', '#35291f', '#252321', '#171819')]
MEMBRANE = [hexc(c) for c in ('#2c1516', '#472123', '#632e2e', '#793d38', '#95534a')]
EYE_DARK, EYE_AMBER, EYE_GOLD, EYE_HI, PUPIL, SOCKET = (hexc(c) for c in ('#804207', '#e69a16', '#ffd456', '#fff0a4',
                                                                          '#100a04', '#281708'))
TALON = [hexc(c) for c in ('#5e3f1a', '#463624', '#2d2620', '#1d1c1b')]    # dark amber bronze, horn, charcoal
HORN = [hexc(c) for c in ('#5b4220', '#8c6a3a', '#b59a68', '#cdbb8e', '#8f7f5e')]  # bronze root .. ivory, a stained tip


def mix(a, b, t):
    t = np.asarray(t, float)[..., None]
    return a * (1 - t) + b * t


def ramp(stops, t):
    """Colours along t in [0, 1], evenly spaced stops."""
    t = np.clip(np.asarray(t, float), 0, 1) * (len(stops) - 1)
    i = np.minimum(np.floor(t).astype(int), len(stops) - 2)
    f = t - i
    a = np.stack(stops)[i]
    b = np.stack(stops)[i + 1]
    return a * (1 - f[..., None]) + b * f[..., None]


def palette_skin(wp, seed):
    """Weathered gold and antique bronze in blotches over him (world space), darker patches, pale flecks."""
    n1 = vnoise(wp, 11.0, seed)
    n2 = vnoise(wp, 3.5, seed + 1)
    n3 = vnoise(wp, 6.0, seed + 2)
    col = mix(ABRONZE, WGOLD, np.clip(n1 * 1.6 - 0.25, 0, 1))
    col = mix(col, GOLD, np.clip(n2 * 1.6 - 0.65, 0, 1) * 0.8)
    col = mix(col, DBRONZE, np.clip(0.55 - n3, 0, 1) * 1.1)
    col = mix(col, SEAM, np.clip(0.26 - n2, 0, 1) * 0.9)
    col = mix(col, RAISED, np.clip(n3 - 0.78, 0, 1) * 1.6)
    return col


# each region's scales (texels): small and tight on his heads, long along his necks, wing-arms and fingers, broad and
# diamond-set on his chest and shoulders, smaller on his belly, big on his thighs, smaller down his shins and tails
SCALES = {'head': (4, 3, 'rows'), 'neck': (5, 3, 'rows'), 'chest': (6, 6, 'diamond'), 'belly': (5, 3, 'rows'),
          'hips': (6, 4, 'rows'), 'wing': (5, 3, 'rows'), 'hand': (4, 3, 'rows'), 'thigh': (6, 4, 'rows'),
          'shin': (5, 4, 'rows')}


def scale_shape(region, face, rotated):
    if region.startswith('tail'):
        i = int(region[4:])
        cw, ch, kind = max(4, 7 - i // 2), max(3, 4 - i // 4), 'rows'
    else:
        cw, ch, kind = SCALES.get(region, (4, 3, 'rows'))
    if rotated and face in ('up', 'down') and kind == 'rows':
        cw, ch = ch, cw                     # (a rod's length runs down these faces: the scales lie along it)
    return cw, ch, kind


def scale_cells(I, J, cw, ch, kind):
    """Each texel's scale (cx, cy) and where in it (lx, ly: 0 at its lit top-left, cw-1 / ch-1 at its foot)."""
    if kind == 'diamond':
        u, v = I + J, I - J + 4096
        s = cw
        return u // s, v // s, u % s, v % s, s, s
    cy = J // ch
    sh = (cy % 2) * (cw // 2)
    return (I + sh) // cw, cy, (I + sh) % cw, J % ch, cw, ch


def paint_face(c, face, rect, world, normal, img, alpha, glow, rng):
    x, y, w, h = rect
    TL, TR, BR, BL = (np.array(p, float) for p in face_corners(c)[face])
    a = (np.arange(w) + 0.5) / w
    b = (np.arange(h) + 0.5) / h
    A, Bm = np.meshgrid(a, b)
    lp = TL + A[..., None] * (TR - TL) + Bm[..., None] * (BL - TL)      # local points (geo, unturned)
    wp = world(lp)                                                    # in the bind pose
    (ox, oy, oz), (sw, sh, sd) = c['origin'], c['size']
    rel = (lp - np.array([ox, oy, oz])) / np.maximum(np.array([sw, sh, sd]), 1e-6)
    kind, grad = c['kind'], c.get('grad')
    region = c.get('region', 'chest')
    seed = 7
    ny = normal[1]
    light = 0.8 + 0.2 * max(0.0, ny) - 0.25 * max(0.0, -ny)
    if region == 'wing' and ny < -0.3:
        light *= 0.88                                                 # (darker beneath his wings)
    jit = rng.random((h, w))
    I, J = np.meshgrid(np.arange(w), np.arange(h))
    fid = (x * 7919 + y * 104729) & 0xffff
    if kind == 'membrane':
        n = vnoise(wp, 7.0, 3)
        col = mix(MEMBRANE[1], MEMBRANE[2], n)
        col = mix(col, MEMBRANE[3], np.clip(vnoise(wp, 3.0, 5) - 0.55, 0, 1) * 1.4)
        col = mix(col, MEMBRANE[0], np.clip(vnoise(wp, 2.2, 4) - 0.5, 0, 1) * 1.1)     # thinner and thicker
        poly = np.array(c['polygon'])
        piv = poly[0]
        ang = np.arctan2(lp[..., 1] - piv[1], lp[..., 0] - piv[0])
        dist = np.hypot(lp[..., 1] - piv[1], lp[..., 0] - piv[0])
        inside, edge = polygon_mask(poly, lp[..., 0], lp[..., 1])
        # stretched lighter in the middle of each panel, darker towards its edges
        col = mix(col, MEMBRANE[4], np.clip((edge - 6.0) / 14.0, 0, 1) * 0.45)
        col = mix(col, MEMBRANE[0], np.clip(1.0 - edge / 5.0, 0, 1) * 0.4)
        # veins: radiating from the wing's bones, branching, raised a little (a light side, a dark side)
        wav = np.sin(ang * 26 + np.sin(dist * 0.25) * 0.8)
        branch = np.sin(ang * 61 + dist * 0.42 + np.sin(dist * 0.11) * 2.0)
        vein = (np.abs(wav) < 0.11) | ((np.abs(branch) < 0.07) & (vnoise(wp, 9.0, 6) > 0.45))
        col = mix(col, MEMBRANE[0] * 0.85, vein * 0.75)
        col = mix(col, MEMBRANE[3], ((np.abs(wav - 0.2) < 0.06) & ~vein) * 0.45)
        # fine wrinkles along the stretch, a ripple of rings out from the pivot
        wrinkle = np.sin(dist * 2.6 + vnoise(wp, 4.0, 8) * 6.0)
        col *= (0.93 + 0.07 * wrinkle)[..., None]
        ring = np.sin(dist * 0.7) * 0.5 + 0.5
        col *= (0.92 + 0.1 * ring)[..., None]
        col = mix(col, MEMBRANE[0] * 0.7, np.clip(1.6 - edge, 0, 1) * 0.85)           # a dark hem
        img[y:y + h, x:x + w] = np.clip(col, 0, 1)
        alpha[y:y + h, x:x + w] = inside
        return
    if kind in ('spike', 'horn', 'claw', 'tooth', 'talon', 'dorsal', 'barb'):
        tl = rel[..., 2] if grad in ('spike', 'z') else rel[..., 1]
        f0, f1 = c.get('span', (0.0, 1.0))
        t = f0 + (f1 - f0) * tl                                     # along the whole spike, root to tip
        streak = vnoise(np.stack([lp[..., 0] * 3, lp[..., 1] * 3, lp[..., 2] * 0.3], -1), 1.0, 11)
        edge_hi = ((I == 0) | (J == 0)) * 1.0
        if kind == 'dorsal':
            col = ramp(DORSAL, t ** 0.85)
            col = mix(col, GOLD, edge_hi * 0.22 * (1.0 - t))       # gold weathering on its edges
            col = mix(col, PALE, edge_hi * 0.08)
        elif kind == 'spike':
            col = mix(mix(SEAM, ABRONZE, np.clip(t * 2.0, 0, 1)), GOLD, np.clip(t * 1.6 - 0.6, 0, 1))
            col = mix(col, RAISED, edge_hi * 0.2)
        elif kind == 'horn':
            col = ramp(HORN, np.clip(t * 1.05, 0, 1))
            ring = (np.sin(t * 38.0 + streak * 2.0) > 0.75) * 1.0
            col = mix(col, HORN[0], ring * 0.35 * (1.0 - t))       # keratin growth rings
        elif kind in ('talon', 'claw'):
            col = ramp(TALON, np.clip(t * 1.1, 0, 1))
            col = mix(col, IVORY * 0.85, ((I == 0) & (t < 0.8)) * 0.3)                    # a pale outer edge
        elif kind == 'barb':
            col = ramp([DBRONZE, DORSAL[2], DORSAL[4], CHAR_TIP], t)
            col = mix(col, GOLD_HI, edge_hi * 0.18 * (1.0 - t))
        else:
            col = mix(hexc('#a88f5e'), IVORY, np.clip(t * 2.0, 0, 1))
            col = mix(col, hexc('#efe4c4'), np.clip(t * 2.0 - 1.2, 0, 1))
            col = mix(col, hexc('#8a7448'), (streak < 0.3) * 0.25)                         # stains
        col *= (0.88 + 0.22 * streak)[..., None]
        col *= light
    elif kind == 'eye':
        col = np.broadcast_to(SOCKET, (h, w, 3)).copy()
        if face == 'north':
            # an almond opening: its inner corner sharp and low, its outer corner raised; a golden-amber iris, a
            # narrow black slit of a pupil, a bright glint; a heavy lid's shadow along its top
            u = (A - 0.5) * 2.0
            v = (Bm - 0.5) * 2.0
            hx = c.get('head_x', 0.0)
            x0 = world(np.array([TL + 0.5 * (BL - TL)]))[0][0]
            x1 = world(np.array([TR + 0.5 * (BR - TR)]))[0][0]
            out = u if abs(x1 - hx) > abs(x0 - hx) else -u          # towards its outer corner
            v2 = v + 0.32 * out                                     # (its outer corner raised)
            lim = np.sqrt(np.clip(1.0 - out ** 2, 0, 1)) ** 0.75 * (0.9 - 0.25 * np.clip(-out, 0, 1))
            inside = np.abs(v2) < lim
            r = np.hypot(u * 0.9, v2 * 1.5)
            col = mix(EYE_DARK, EYE_AMBER, np.clip((1.1 - r) * 2.0, 0, 1))
            col = mix(col, EYE_GOLD, np.clip((0.62 - r) * 2.6, 0, 1))
            col *= (0.9 + 0.12 * np.sin(np.arctan2(v2, u) * 9.0))[..., None]
            col = mix(col, SOCKET, np.clip(-v2 - 0.35, 0, 1) * 0.9)          # the lid's shadow (over its top)
            pupil = (np.abs(u) < 0.11) & (np.abs(v2) < 0.9)
            col[pupil] = PUPIL
            col[~inside] = SOCKET
            gy, gx = int(h * 0.3), int(w * (0.4 if out[0, 0] < 0 else 0.6))
            col[gy, gx] = EYE_HI
            glow[y:y + h, x:x + w, :3] = col
            glow[y:y + h, x:x + w, 3] = inside * (~pupil) * 0.6
        light = 1.0
    elif kind == 'nostril':
        col = mix(hexc('#140d07'), hexc('#2a1a0c'), np.clip(1.0 - np.abs(A - 0.5) * 2, 0, 1) * 0.0 + 0.2)
    elif kind == 'socket':
        col = np.broadcast_to(SOCKET, (h, w, 3)).copy() * (0.85 + 0.25 * jit[..., None])
    elif kind in ('mouth', 'gum', 'tongue'):
        if kind == 'gum':
            col = mix(hexc('#3c1311'), hexc('#5e201b'), vnoise(wp, 1.4, 9)) * (0.85 + 0.25 * (I % 2))[..., None]
        elif kind == 'tongue':
            col = mix(hexc('#5c2124'), hexc('#7a3333'), vnoise(wp, 0.8, 10)) * (0.85 + 0.2 * jit)[..., None]
            col = mix(col, hexc('#3d1416'), (np.abs(A - 0.5) < 0.06) * 0.6)        # its groove
        else:
            col = mix(hexc('#2a0c0b'), hexc('#4e1715'), vnoise(wp, 1.5, 5))
            col = mix(col, hexc('#3a100f'), ((J % 3) == 0) * 0.4)                 # ridges in the palate
            col *= (0.85 + 0.2 * jit)[..., None]
    else:
        col = palette_skin(wp, seed)
        rotated = 'rotation' in c and grad == 'z'
        if kind == 'lip':
            col = mix(col, DBRONZE, 0.35)
        if kind in ('hide', 'bone', 'face', 'lip'):
            reg = 'head' if kind in ('face', 'lip') else region
            cw, ch, sk = scale_shape(reg, face, rotated)
            cx, cy, lx, ly, cw, ch = scale_cells(I, J, cw, ch, sk)
            tone = cell_hash(cx, cy, fid)
            col *= (0.82 + 0.3 * tone)[..., None]
            if sk == 'rows':
                # (0.2.0) each a rounded scale overlapping the row below: lit across its crown, its rounded foot a
                # dark rim (a cup: lower at its middle), the next row's scales in its shadow under the rim's ends
                su = (lx + 0.5) / cw * 2.0 - 1.0
                sv = (ly + 0.5) / ch
                foot = 0.55 + 0.45 * np.sqrt(np.clip(1.0 - su * su, 0, 1))
                col = mix(col, GOLD_HI, np.clip(0.5 - np.hypot(su * 0.7, sv - 0.15) * 1.4, 0, 1) * 0.8)
                col = mix(col, SEAM, (np.abs(sv - foot) < 1.0 / ch) * 0.5)
                col = mix(col, RECESS, (sv > foot + 0.5 / ch) * 0.3)
            else:
                # diamond scales: lit at the top corner, dark along the two lower edges
                col = mix(col, GOLD_HI, ((lx <= 1) & (ly >= ch - 2)) * 0.45)
                col = mix(col, SEAM, ((lx == cw - 1) | (ly == 0)) * 0.45)
            if kind == 'bone':
                col = mix(col, DBRONZE, 0.25)
        if kind in ('armor', 'brow'):
            # overlapping plates: a raised lighter edge along each one's top, a dark seam at its foot
            cw, ch = (5, 3) if kind == 'brow' or region in ('head', 'hand') else (7, 4) if region == 'chest' else (6, 4)
            cy = J // ch
            sh = (cy % 2) * (cw // 2)
            cx = (I + sh) // cw
            tone = cell_hash(cx, cy, fid + 1)
            col = mix(col, mix(WGOLD, RAISED, tone), 0.5) * (0.86 + 0.22 * tone)[..., None]
            lx, ly = (I + sh) % cw, J % ch
            col = mix(col, GOLD_HI, (ly == 0) * 0.5)
            col = mix(col, SEAM, (ly == ch - 1) * 0.6 + ((lx == cw - 1) & (ly > 0)) * 0.3)
            col = mix(col, RECESS, (jit > 0.96) * 0.4)
            if kind == 'brow':
                col = mix(col, DBRONZE, 0.18)
        if kind == 'osteo':
            # a raised lump: pale and lit at its crown, darker round it, pitted
            r = np.hypot(A - 0.42, Bm - 0.4) * 2.0
            col = mix(col, RAISED, np.clip(1.0 - r, 0, 1) * 0.6)
            col = mix(col, PALE, np.clip(0.45 - r, 0, 1) * 1.2)
            col = mix(col, SEAM, np.clip(r - 0.9, 0, 1) * 0.9)
            col = mix(col, RECESS, (jit > 0.93) * 0.35)
        if kind == 'recess':
            col = mix(col, RECESS, 0.65)
        if kind == 'plate':
            # throat and belly plates: brighter gold bands, dark seams between, darker at their sides
            if grad == 'belly':
                t = rel[..., 1]
                n_seg = max(2, int(round(c['size'][1] / 2.0)))
            else:
                t = rel[..., 2]
                n_seg = max(2, int(round(c['size'][2] / 2.0)))
            s = (t * n_seg) % 1.0
            col = mix(col, mix(GOLD, GOLD_HI, 0.45), 0.55)
            col *= (0.82 + 0.3 * (1 - s))[..., None]
            col = mix(col, SEAM, (s > 0.8) * 0.65)
            col = mix(col, ABRONZE, np.clip(np.abs(rel[..., 0] - 0.5) * 2 - 0.5, 0, 1) * 0.6)
        # dark in the hollows: along each face's foot and sides; light on its top edge
        col = mix(col, SEAM, ((J == h - 1) * 0.4 + ((I == 0) | (I == w - 1)) * 0.22) * (h > 2))
        if kind in ('armor', 'plate', 'brow'):
            col = mix(col, GOLD_HI, (J == 0) * 0.25)
        if region == 'head' and kind in ('face', 'lip') and ny < -0.3:
            col = col * 0.82                                                         # darker beneath his jaws
        col *= light
        col *= (0.95 + 0.1 * jit)[..., None]
    img[y:y + h, x:x + w] = np.clip(col, 0, 1)
    alpha[y:y + h, x:x + w] = 1.0


def cell_hash(cx, cy, seed):
    n = (np.asarray(cx, np.int64) * 374761393 + np.asarray(cy, np.int64) * 668265263 + seed * 2246822519) & 0xffffffff
    n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
    return ((n ^ (n >> 16)) & 0xffff) / 65535.0


def polygon_mask(poly, X, Y):
    """Inside a polygon (even-odd), and each point's distance to its edge (units)."""
    inside = np.zeros(X.shape, bool)
    dist = np.full(X.shape, 1e9)
    n = len(poly)
    for i in range(n):
        (x1, y1), (x2, y2) = poly[i], poly[(i + 1) % n]
        cond = ((y1 > Y) != (y2 > Y)) & (X < (x2 - x1) * (Y - y1) / ((y2 - y1) if y2 != y1 else 1e-9) + x1)
        inside ^= cond
        dx, dy = x2 - x1, y2 - y1
        L2 = dx * dx + dy * dy or 1e-9
        t = np.clip(((X - x1) * dx + (Y - y1) * dy) / L2, 0, 1)
        dist = np.minimum(dist, np.hypot(X - (x1 + t * dx), Y - (y1 + t * dy)))
    return inside.astype(float), dist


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
                r = q @ C.T
                return r[..., :3] * (-1, 1, 1)

            for face, rect in c['rects'].items():
                nrm = (F @ C[:3, :3] @ F) @ np.array(NORMALS[face], float)
                paint_face(c, face, rect, world, nrm, img, alpha, glow, rng)
    out = np.concatenate([np.clip(img, 0, 1), alpha[..., None]], -1)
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
        'description': {'identifier': 'geometry.king_ghidorah', 'texture_width': TEX, 'texture_height': TEX,
                        'visible_bounds_width': 16, 'visible_bounds_height': 9, 'visible_bounds_offset': [0, 4, 0]},
        'bones': bones}]}


# ---------------------------------------------------------------- animations
SIDES = ('r', 'l')
HEADS = ('c', 'r', 'l')
NECK_SEGS = 8
TAIL_SEGS = 10
TAU = 2 * math.pi


class Pose(dict):
    """{bone: {channel: [x, y, z]}}; add() sums into it, sym() sets a right-hand bone and its mirror."""

    def add(self, bone, channel, v):
        cur = self.setdefault(bone, {}).get(channel)
        if channel == 'scale':
            self[bone][channel] = [a * b for a, b in zip(cur, v)] if cur else list(v)
        else:
            self[bone][channel] = [a + b for a, b in zip(cur, v)] if cur else list(v)

    def rot(self, bone, x=0.0, y=0.0, z=0.0):
        self.add(bone, 'rotation', [x, y, z])

    def sym(self, bone, x=0.0, y=0.0, z=0.0, channel='rotation'):
        """bone (no side) on his right, and mirrored on his left."""
        if channel == 'rotation':
            self.add(bone + '_r', channel, [x, y, z])
            self.add(bone + '_l', channel, [x, -y, -z])
        elif channel == 'position':
            self.add(bone + '_r', channel, [x, y, z])
            self.add(bone + '_l', channel, [-x, y, z])
        else:
            self.add(bone + '_r', channel, [x, y, z])
            self.add(bone + '_l', channel, [x, y, z])


def smooth(t):
    t = min(1.0, max(0.0, t))
    return t * t * (3 - 2 * t)


def window(t, a, b, c, d):
    """0 before a, easing up to 1 by b, 1 until c, easing down to 0 by d."""
    if t <= a or t >= d:
        return 0.0
    if t < b:
        return smooth((t - a) / (b - a))
    if t <= c:
        return 1.0
    return 1.0 - smooth((t - c) / (d - c))


# ---------------------------------------------------------------- wings and their membranes
# The wing's poses, each a rotation per bone of his right wing (the left mirrors it). His wings are never folded but
# while he digs himself out of the ground (TUCK, the entrance only): he stands with them raised and half spread
# (STANCE, after the first reference picture), spreads them right out for a roar or a beam, and beats them flying.
TUCK = {'wing_shoulder': (-8, 66, 4), 'wing_upper': (0, 0, -40), 'wing_fore': (0, 0, 128), 'wing_hand': (0, 0, -170),
        'wing_finger1': (0, 0, -4), 'wing_finger2': (0, 0, 27), 'wing_finger3': (0, 0, 55), 'wing_claw': (0, 0, 85)}
# (STANCE: his wings planted like front legs, as in the first reference picture: each wrist claw on the ground out to
# his side and ahead of his feet, the forearm rising from it to the elbow, the fingers swept up and back from the wrist
# into a sail; found by a search over the wing's joints for the claw's tip on the ground)
STANCE = {'wing_shoulder': (-61, -2, -33), 'wing_upper': (0, 0, -42), 'wing_fore': (0, 0, -43), 'wing_hand': (0, 0, -144),
          'wing_finger1': (0, 0, 8), 'wing_finger2': (0, 0, 0), 'wing_finger3': (0, 0, -8), 'wing_claw': (0, 0, 66)}
SPREAD = {'wing_shoulder': (0, 6, 10), 'wing_upper': (0, 0, 4), 'wing_fore': (0, 0, 2), 'wing_hand': (0, 0, 2),
          'wing_finger1': (0, 0, 4), 'wing_finger2': (0, 0, 0), 'wing_finger3': (0, 0, -4)}


# (0.2.0) his wing hands' poses: each finger's three joints and its talon curled (degrees, towards the palm's
# underside), the fingers fanned apart (degrees, at their roots), one finger more or less than the others
def hand_rots(curl=(0.0, 0.0, 0.0, 0.0), fan=0.0, each=None):
    """{bone (no side): Bedrock rotation} for his right hand (the left mirrors it)."""
    a, u, c = hand_frame()
    out = {}
    for name in FINGERS:
        d = finger_dir(name)
        axis = np.cross(d, c)
        extra = (each or {}).get(name, 0.0)
        side = {'inner': 1.0, 'middle': 0.0, 'outer': -1.0}[name]
        for k in range(3):
            R = rodrigues(axis, curl[k] + extra * (1.0 - 0.3 * k))
            if k == 0 and fan:
                R = rodrigues(c, fan * side) @ R
            out['wing_digit_%s_%d' % (name, k + 1)] = tuple(euler(R))
        out['wing_talon_%s' % name] = tuple(euler(rodrigues(axis, curl[3])))
    return out


def hand_pose(p, curl=(0.0, 0.0, 0.0, 0.0), fan=0.0, each=None, weight=1.0):
    for bone, (x, y, z) in hand_rots(curl, fan, each).items():
        p.sym(bone, x * weight, y * weight, z * weight)


# (planted, as he stands on his wings: the palm turned forward and out, its underside down, the fingers held off the
# ground, each talon's point on it; found by turning the palm and solving each finger's curl for its talon to just touch)
HAND_REST = ((4.0, 10.0, 16.0, 12.0), 6.0, {'inner': -26.7, 'middle': -29.3, 'outer': -26.9})
HAND_REST_PALM = (14.85, 8.54, 83.54)                                              # (wing_claw: the old claw's 66)
HAND_TUCK = ((58.0, 66.0, 54.0, 24.0), -6.0, {'inner': 6.0})                     # retracted (wings folded)
HAND_FLY = ((30.0, 40.0, 45.0, 18.0), -4.0, {'inner': 8.0})                      # curled up out of the way, flying
HAND_LAND = ((6.0, 8.0, 10.0, 6.0), 10.0, None)                                   # stretched out, reaching to land
HAND_SPREAD = ((-12.0, -10.0, -6.0, -4.0), 10.0, None)                            # (added) splayed, tensed
for _pose, _hand in ((TUCK, HAND_TUCK), (SPREAD, HAND_SPREAD), (STANCE, HAND_REST)):
    _pose.update(hand_rots(*_hand))
STANCE['wing_claw'] = HAND_REST_PALM


def wing_pose(p, pose, weight=1.0):
    for bone, (x, y, z) in pose.items():
        p.sym(bone, x * weight, y * weight, z * weight)


def blend_wings(p, poses):
    """[(pose, weight)]: the wings somewhere between poses."""
    for pose, weight in poses:
        if weight:
            wing_pose(p, pose, weight)


def flap(p, phase, amp=1.0, row=1.0):
    """A wingbeat (phase in radians, 0 at the top of the upstroke): the shoulder drives it, each joint further out a
    beat behind the one before, so the wing ripples down and up rather than swinging stiffly."""
    s = math.sin(phase)
    p.sym('wing_shoulder', 0, -9 * row * math.sin(phase + 0.6) * amp, 32 * s * amp)
    p.sym('wing_upper', 0, 0, 8 * math.sin(phase - 0.5) * amp)
    p.sym('wing_fore', 0, 0, -14 * math.sin(phase - 0.9) * amp)
    p.sym('wing_hand', 0, 0, -10 * math.sin(phase - 1.3) * amp)
    for i, lag in enumerate((1.6, 1.8, 2.0)):
        p.sym('wing_finger%d' % (i + 1), 0, 0, -5 * math.sin(phase - lag) * amp)


# Each membrane is pinned between three points: its pivot, and two points on the bones it spans; the bones it hangs
# on (wing_webN, wing_webN_skin) are turned and scaled so that it reaches all three, whatever the wing does.
_S, _E, _W = np.array(SHOULDER), np.array(ELBOW), np.array(WRIST)
_T = [np.array(t) for t in TIPS]
WEBS = {
    1: ('wing_hand', _W, ('wing_finger1', _T[0]), ('wing_finger2', _T[1])),
    2: ('wing_hand', _W, ('wing_finger2', _T[1]), ('wing_finger3', _T[2])),
    3: ('wing_hand', _W, ('wing_finger3', _T[2]), ('wing_upper', _E)),
    4: ('chest', np.array([_S[0], _S[1], WEB_Z]), ('wing_upper', _E), ('chest', np.array(FLANK))),
    5: ('wing_fore', _E, ('wing_finger3', _T[2]), ('chest', np.array(FLANK))),
}
G4 = np.diag([-1.0, 1.0, 1.0, 1.0])
SHIFT = np.zeros(3)     # (how far the built model was raised to stand on y = 0: main())


def sided(bone, side):
    return bone if bone == 'chest' else '%s_%s' % (bone, side)


def solve_webs(bones, pose, memory):
    """Set every membrane's two bones in `pose` so the membrane spans its anchors (memory keeps the last frame's
    decomposition per membrane, so that it changes smoothly from frame to frame)."""
    mats = {k: G4 @ M @ G4 for k, M in rp.bone_matrices(bones, pose).items()}

    def at(bone, point):
        return (mats[bone] @ np.append(point, 1.0))[:3]

    for side in SIDES:
        flip = np.array([1.0 if side == 'r' else -1.0, 1.0, 1.0])
        for k, (parent, pivot, (bone_a, point_a), (bone_b, point_b)) in WEBS.items():
            P, A, B = pivot * flip + SHIFT, point_a * flip + SHIFT, point_b * flip + SHIFT
            Q = mats[sided(parent, side)]
            Pw = at(sided(parent, side), P)
            Aw, Bw = at(sided(bone_a, side), A), at(sided(bone_b, side), B)
            Ql = Q[:3, :3]
            a = np.linalg.solve(Ql, Aw - Pw)
            b = np.linalg.solve(Ql, Bw - Pw)
            dA, dB = A - P, B - P
            n0 = unit(np.cross(dA, dB))
            n = unit(np.cross(a, b))
            L = np.stack([a, b, n], 1) @ np.linalg.inv(np.stack([dA, dB, n0], 1))
            U, sv, Vt = np.linalg.svd(L)
            key = (side, k)
            Up, prev_euler = memory.get(key, (np.eye(3), None))
            U, sv, Vt = align_svd(U, sv, Vt, Up)
            outer, inner = '%s_web%d_%s' % ('wing', k, side), 'wing_web%d_skin_%s' % (k, side)
            e1, e2 = euler(U), euler(Vt)
            if prev_euler is not None:
                e1 = unwrap(e1, prev_euler[0])
                e2 = unwrap(e2, prev_euler[1])
            memory[key] = (U, (e1, e2))
            pose.setdefault(outer, {})['rotation'] = list(e1)
            pose[outer]['scale'] = [float(v) for v in sv]
            pose.setdefault(inner, {})['rotation'] = list(e2)


def align_svd(U, sv, Vt, Up):
    import itertools
    best = None
    for perm in itertools.permutations(range(3)):
        Uq = U[:, perm]
        score = sum(abs(Uq[:, i] @ Up[:, i]) for i in range(3))
        if best is None or score > best[0]:
            best = (score, perm)
    perm = list(best[1])
    U, sv, Vt = U[:, perm].copy(), sv[perm].copy(), Vt[perm, :].copy()
    for i in range(3):
        if U[:, i] @ Up[:, i] < 0:
            U[:, i] *= -1
            Vt[i, :] *= -1
    if np.linalg.det(U) < 0:
        i = int(np.argmin([abs(U[:, j] @ Up[:, j]) for j in range(3)]))
        U[:, i] *= -1
        Vt[i, :] *= -1
    return U, sv, Vt


def unwrap(e, prev):
    return [v + 360.0 * round((pv - v) / 360.0) for v, pv in zip(e, prev)]


# ---------------------------------------------------------------- his body's poses
def neck_curl(p, head, amounts, yaw=0.0, roll=0.0):
    """Pitch a neck's segments (degrees each, from its base), and turn it (spread along it)."""
    for i, a in enumerate(amounts):
        p.rot('neck_%s_%d' % (head, i + 1), a, yaw / NECK_SEGS, roll / NECK_SEGS)


def head_look(p, head, pitch=0.0, yaw=0.0, roll=0.0, jaw=0.0):
    p.rot('head_' + head, pitch, yaw, roll)
    if jaw:
        p.rot('jaw_' + head, jaw)


# each head's own rhythm: (pitch, yaw) frequencies in cycles per loop, phases, and how far it wanders
MINDS = {'c': (1, 2, 0.0, 0.35, 1.0), 'r': (2, 1, 0.55, 0.1, 1.15), 'l': (1, 3, 0.8, 0.7, 1.1)}
SIDE = {'c': 0.0, 'r': -1.0, 'l': 1.0}


def wander(p, head, t, length, amount=1.0):
    """A head minding its own business: looking about, now and then up, at its own pace."""
    fp, fy, php, phy, k = MINDS[head]
    a = amount * k
    u = t / length
    pitch = 5 * math.sin(TAU * (fp * u + php)) * a
    yaw = 12 * math.sin(TAU * (fy * u + phy)) * a + 4 * math.sin(TAU * (3 * u + php)) * a
    spread = SIDE[head] * 10.0 * a      # the outer heads look outwards
    for i in range(NECK_SEGS):
        f = (i + 1) / NECK_SEGS
        p.rot('neck_%s_%d' % (head, i + 1), pitch * 0.25 * f, (yaw + spread) * 0.07 * f, 0)
    head_look(p, head, -pitch * 0.6, yaw * 0.5 + spread * 0.5, yaw * 0.12)


def tails(p, t, length, amp=3.0, cycles=1, lift=0.0, low=0.0):
    """Both tails swaying, a wave running down each, the two out of step; low: lowered along the ground."""
    for k, s in enumerate(SIDES):
        sign = 1 if s == 'r' else -1
        for i in range(TAIL_SEGS):
            ph = TAU * (cycles * t / length) - i * 0.45 + k * 2.1
            p.rot('tail_%s_%d' % (s, i + 1), lift * (1 if i < 3 else 0) - low * (1.0 if i < 2 else -0.25)
                  + 1.2 * math.sin(ph + 1.0), sign * amp * math.sin(ph), 0)


def breathe(p, t, length, cycles=2, depth=1.0):
    b = math.sin(TAU * cycles * t / length)
    p.add('chest', 'scale', [1 + 0.018 * b * depth, 1 + 0.01 * b * depth, 1 + 0.022 * b * depth])
    p.rot('chest', -0.8 * b * depth)
    p.add('torso', 'position', [0, 0.25 * b * depth, 0])


CROUCH_DROP = -4.0      # (set so his feet stay on the ground: main() checks)


def crouch(p, amount=1.0):
    """The stance of the first reference picture: hunched low and forward on bent legs, necks reared up from it."""
    # (a thigh's positive pitch swings its knee back, a shin's its foot back: knees forward, feet back under him)
    p.add('pelvis', 'position', [0, CROUCH_DROP * amount, -1.5 * amount])
    p.sym('leg_thigh', -26 * amount)
    p.sym('leg_shin', 40 * amount)
    p.sym('leg_foot', -14 * amount)
    p.rot('pelvis', 6 * amount)
    p.rot('torso', 14 * amount)
    p.rot('chest', 10 * amount)
    for h in HEADS:
        neck_curl(p, h, [-10 * amount, -8 * amount, -5 * amount, -2 * amount, 0, 2 * amount, 3 * amount, 4 * amount])


# How the planted wrist (and its claw) is moved by the wing's joints, from the stance: offsets (degrees) to the
# shoulder's x, y, z and the upper arm's and forearm's z that move it 12 units back, or lift it 6 units (worked out
# from how each joint moves it there: the smallest turns that do it)
ARM_BACK = (7.9, 8.7, -2.7, 6.0, -9.3)
ARM_LIFT = (0.4, 5.6, 7.9, 8.5, -28.9)


def arm_step(p, side, back, lift):
    """A planted wing-arm stepping: its wrist `back` units back (negative: forward), `lift` units up."""
    k1, k2 = back / 12.0, lift / 6.0
    d = [k1 * a + k2 * b for a, b in zip(ARM_BACK, ARM_LIFT)]
    m = 1 if side == 'r' else -1
    p.rot('wing_shoulder_' + side, d[0], m * d[1], m * d[2])
    p.rot('wing_upper_' + side, 0, 0, m * d[3])
    p.rot('wing_fore_' + side, 0, 0, m * d[4])


def stance(p, t, length, wings=1.0, heads=1.0):
    crouch(p)
    wing_pose(p, STANCE, wings)
    # (his sails breathe with him; his claws stay where they're planted)
    b = math.sin(TAU * 2 * t / length)
    p.sym('wing_finger1', 0, 0, 1.5 * b)
    p.sym('wing_finger3', 0, 0, -1.5 * b)
    hand_pose(p, (0.0, 1.5 * b, 2.0 * b, -1.0 * b), 0.0, None, wings)   # (his fingers flexing; talons stay put)
    breathe(p, t, length, 2)
    for h in HEADS:
        wander(p, h, t, length, heads)


IDLE_LEN = 6.0


def idle(t):
    p = Pose()
    stance(p, t, IDLE_LEN)
    tails(p, t, IDLE_LEN, 3.0, 1, low=4.0)
    return p


WALK_LEN = 2.4


# His walk's footwork (plant_walk: the legs solved frame by frame for where each foot must be): each hind foot is down
# for WALK_STANCE of the stride, flat on the ground where it landed (so it doesn't slide or float), going back under him
# as fast as he walks (WALK_BLOCKS_PER_TICK, 0.35 blocks a tick at the walk's own pace: KingGhidorahEntity's), then
# lifted WALK_LIFT units and swung forward. It comes down WALK_CONTACT of the way through the stride: his left foot 3
# ticks in, his right 27 (KingGhidorahEntity.WALK_FOOTFALLS sounds his footsteps and presses his footprints then).
WALK_STANCE = 0.6
WALK_CONTACT = {'l': 3.0 / 48.0, 'r': 27.0 / 48.0}
WALK_BLOCKS_PER_TICK = 0.35
REAL_UNIT = 90.74 / 105.5          # blocks per model unit (KingGhidorahEntity.UNIT)
WALK_STRIDE = WALK_BLOCKS_PER_TICK / REAL_UNIT * WALK_STANCE * WALK_LEN * 20   # how far a planted foot goes back (units)
WALK_LIFT = 5.0


def walk(t):
    # (the legs: plant_walk, after the rest of him is posed)
    p = Pose()
    crouch(p)
    wing_pose(p, STANCE)
    ph = TAU * t / WALK_LEN
    # his weight going from foot to foot: the hips drop at each footfall, roll and turn with the stride
    p.add('pelvis', 'position', [1.4 * math.sin(ph), -1.6 * abs(math.sin(ph)) + 0.4, 0])
    p.rot('pelvis', 0, 5 * math.sin(ph), 3.5 * math.cos(ph))
    p.rot('torso', 2 + 1.5 * math.cos(2 * ph), -3.5 * math.sin(ph), -2.5 * math.cos(ph))
    p.rot('chest', 1.0 * math.cos(2 * ph - 0.6), -2 * math.sin(ph), -1.5 * math.cos(ph))
    # his planted wings walk like front legs, each with the hind leg on the other side (a diagonal gait): planted and
    # pushed back while that hind foot is down, lifted and swung forward while it swings
    for s, off in (('r', math.pi), ('l', 0.0)):
        a = ph + off
        arm_step(p, s, -10.0 * math.sin(a), 1.8 + 6.0 * max(0.0, math.cos(a)))     # (1.8: over his hips' dip)
    for k, h in enumerate(HEADS):
        bob = math.sin(2 * ph - 1.2 - 0.4 * k)
        neck_curl(p, h, [1.2 * bob] * 4 + [-1.0 * bob] * 4, yaw=4 * math.sin(ph + k), roll=0)
        head_look(p, h, -1.5 * bob, -3 * math.sin(ph + k * 2.0))
        wander(p, h, t, WALK_LEN, 0.4)
    tails(p, t, WALK_LEN, 5.0, 1, lift=1.0, low=3.0)
    return p


ROAR_LEN = 3.2
ROAR_AT = {'c': 0.35, 'r': 0.55, 'l': 0.75}


def roar(t):
    p = Pose()
    crouch(p, 1.0 - 0.5 * window(t, 0.2, 0.8, 2.3, 3.0))
    spread = window(t, 0.25, 0.85, 2.3, 3.0)
    blend_wings(p, [(STANCE, 1.0 - spread), (SPREAD, spread)])
    p.sym('wing_shoulder', 0, 0, 5 * spread * math.sin(TAU * t * 2.2))
    breathe(p, t, ROAR_LEN, 1, 0.6)
    p.rot('torso', -4 * spread)
    p.rot('chest', -5 * spread)
    for h in HEADS:
        roar_head(p, h, t, ROAR_AT[h])
    tails(p, t, ROAR_LEN, 4.0 + 4 * spread, 2, low=3.0)
    return p


def roar_head(p, h, t, t0, hold=1.6):
    rear = window(t, t0 - 0.35, t0, t0, t0 + 0.35)              # draws back
    up = window(t, t0, t0 + 0.3, t0 + hold, t0 + hold + 0.5)    # throws its head up and roars
    tremble = math.sin(TAU * 9 * t + ord(h)) * up
    side = SIDE[h]
    neck_curl(p, h, [-6 * rear - 4 * up, -5 * rear - 3 * up, -3 * rear, 0, 2 * rear + 3 * up,
                     3 * rear + 5 * up, 4 * rear + 6 * up, 2 * rear + 4 * up],
              yaw=side * 16 * up, roll=side * 10 * up)
    head_look(p, h, 14 * rear - 34 * up + 1.5 * tremble, side * 10 * up, 0, jaw=8 * rear + 42 * up + 2 * tremble)
    return up


# Roar 2 (0.2.0, alternating with his roar: KingGhidorahEntity.ACTION_ROAR_2), 3.8 s, grounded, his feet planted
# throughout: his torso pitched violently forward and his three necks collapsing into hanging arches (0-0.8 s, each its
# own curve and timing), the middle neck whipping up first (1.1 s) and the other two after it (1.4 s), his wings swept
# down behind him as his chest rises (1.6 s), all three heads thrown back into a trident (1.8 s), then the lunge, jaws
# wide, wings up again (1.95-2.3 s: his roar at 1.95 s), the three roaring each its own way (2.3-3.4 s), and back to
# his stance (3.8 s). Rotations are spread down each chain (no joint takes the whole of a pose).
ROAR2_LEN = 3.8
ROAR2_SOUND = 1.95
# per head: how deep its collapse (x), its neck turned (yaw: + outward) and its skull rolled, when it rises, and how
# far it lags (s)
ROAR2_HEADS = {'c': (0.85, 0.0, 0.0, 1.1, 0.06), 'l': (1.08, -8.0, 6.0, 1.4, 0.0), 'r': (0.98, 14.0, 20.0, 1.4, 0.12)}
ROAR2_JAW = {'c': 75.0, 'l': 80.0, 'r': 75.0}
# the wings raised in a V over him (on top of his spread), for the collapse and the lunge
RAISED_V = {'wing_shoulder': (0, 0, 22), 'wing_upper': (0, 0, 6), 'wing_fore': (0, 0, -4)}
# swept down and back behind him as his chest comes up
SWEPT = {'wing_shoulder': (14, 18, -18), 'wing_upper': (0, 0, -10), 'wing_fore': (0, 0, 8)}


def roar2(t):
    p = Pose()
    L = ROAR2_LEN
    body = window(t, 0.0, 0.8, 0.9, 1.5)            # the forward collapse
    arch = window(t, 1.2, 1.75, 1.9, 2.1)           # chest up, spine arched back
    lunge_b = window(t, 1.95, 2.3, 3.35, 3.78)      # pressed forward into the roar
    crouch(p, 1.0 + 0.32 * body - 0.35 * arch + 0.12 * lunge_b)
    p.rot('pelvis', 4 * body - 3 * arch)
    p.rot('torso', 13 * body - 9 * arch + 5 * lunge_b)
    p.rot('chest', 9 * body - 11 * arch + 4 * lunge_b)
    up = window(t, 0.0, 0.55, 0.95, 1.35)
    down = window(t, 1.2, 1.6, 1.8, 2.05)
    again = window(t, 1.95, 2.3, 3.4, 3.8)
    blend_wings(p, [(STANCE, max(0.0, 1.0 - up - down - again)), (SPREAD, up + again), (RAISED_V, up + again),
                    (SWEPT, down), (SPREAD, 0.4 * down)])
    # (their tips settling after each sweep)
    p.sym('wing_hand', 0, 0, 6 * math.sin(TAU * 1.4 * t) * (up + again) * 0.4)
    p.sym('wing_shoulder', 0, 0, 3 * math.sin(TAU * 1.1 * t) * again)
    breathe(p, t, L, 1, 0.5)
    sustain = window(t, 2.3, 2.5, 3.3, 3.45)
    jaw = window(t, 1.88, 2.05, 3.35, 3.62)
    for h in HEADS:
        k, yaw0, roll0, rise, lag = ROAR2_HEADS[h]
        side = SIDE[h]
        coll = window(t, lag, 0.8 + lag / 2, rise, rise + 0.38)
        coll_head = window(t - 0.08, lag, 0.8 + lag / 2, rise, rise + 0.38)     # (the skull lags its neck)
        back = window(t, rise + 0.12, 1.8, 1.9, 2.05)
        hold_up = 1.25 if h == 'c' else 0.95
        lunge = window(t, 1.95 + (0.06 if h == 'l' else 0.0), 2.3 - (0.04 if h == 'r' else 0.0), 3.35, 3.78)
        # the collapse: base a touch up, middle arching forward, the top bending right down, the skull hanging
        c = [-4, -1, 8, 14, 19, 22, 22, 18]
        # thrown back: the whole neck straightening and leaning back (the middle near upright, the outer two out)
        b = [-6, -6, -5, -5, -4, -3, -3, -2]
        # the lunge: driven from its base, curving forward
        g = [9, 8, 7, 6, 5, 4, 3, 2]
        amounts = [k * coll * ci + hold_up * back * bi + lunge * gi for ci, bi, gi in zip(c, b, g)]
        # roaring: each its own way (the left out and lowering, the right up from low and in, the middle between forward
        # and up), never still, never together
        osc = sustain * math.sin(TAU * (1.3 + 0.37 * (ord(h) % 3)) * t + ord(h))
        if h == 'l':
            amounts = [a + sustain * (1.2 + 3.0 * max(0.0, t - 2.3)) for a in amounts]
            yaw = side * (28 * lunge + 10 * sustain * min(1.0, (t - 2.3) / 0.9) + 30 * back) + yaw0 * coll
            pitch = 38 * k * coll_head - 44 * back - 26 * lunge + 6 * osc
            roll = side * (14 * lunge + 34 * back) + roll0 * coll
        elif h == 'r':
            dip = window(t, 1.95, 2.15, 2.15, 2.45)
            rise_r = sustain * min(1.0, max(0.0, (t - 2.3) / 0.9))
            amounts = [a + 2.5 * dip - 2.0 * rise_r for a in amounts]
            yaw = side * (22 * lunge + 30 * back - 12 * rise_r) + side * yaw0 * coll
            pitch = 38 * k * coll_head - 44 * back - 18 * lunge + 14 * dip - 16 * rise_r + 5 * osc
            roll = side * (12 * lunge + 30 * back) + side * roll0 * coll
        else:
            amounts = [a + 1.5 * osc for a in amounts]
            yaw = 8 * osc
            pitch = 38 * k * coll_head - 52 * back - 20 * lunge - 8 * sustain * (0.5 + 0.5 * math.sin(TAU * 0.9 * t))
            roll = 3 * osc
        neck_curl(p, h, amounts, yaw=yaw, roll=roll)
        tremble = math.sin(TAU * 9 * t + ord(h)) * jaw
        head_look(p, h, pitch + 1.2 * tremble, 0.4 * yaw / NECK_SEGS, 0.0,
                  jaw=ROAR2_JAW[h] * jaw + 3 * tremble * sustain)
    # the tails: swept out behind him against his lunge forward, each a beat behind its root
    tails(p, t, L, 4.0 + 6 * body + 4 * lunge_b, 2, lift=5 * body - 2 * arch, low=3.0)
    return p


def ground_feet(bones, pose, t, memory):
    """(Roar 2) his feet kept on the ground as he crouches deeper and rises: his hips moved down or up to keep them so."""
    bones_by = {b['name']: b for b in bones}
    feet = [b for b in bones_by if b.startswith(('leg_foot_', 'leg_toes_'))]
    if 'rest' not in memory:
        rest = Pose()
        stance(rest, 0.0, IDLE_LEN)
        memory['rest'] = lowest(bones_by, rp.bone_matrices(bones, rest), feet)
    low = lowest(bones_by, rp.bone_matrices(bones, pose), feet)
    pose.add('pelvis', 'position', [0.0, memory['rest'] - low, 0.0])


# (Roar 2) as he roars, each skull raised to this far above the horizontal (degrees: the snout's line), not at the ground
ROAR2_SNOUT_UP = 35.0


def snout_elevation(mats, head):
    """How far above the horizontal (degrees) a head's snout points, posed."""
    d = mats['head_' + head][:3, :3] @ np.array([0.0, 0.0, -1.0])
    return math.degrees(math.atan2(d[1], math.hypot(d[0], d[2])))


def roar2_post(bones, pose, t, memory):
    """(Roar 2) his feet kept on the ground (ground_feet); and through his roar, each of his three heads raised to look
    ROAR2_SNOUT_UP above the horizontal (its skull's pitch found by a few steps of the secant method on the posed
    skeleton: each neck's own curl, turn and roll left as they are)."""
    ground_feet(bones, pose, t, memory)
    w = window(t, 1.88, 2.05, 3.35, 3.8)        # (the roar: Roar 2's jaw open; then down into his stance as it ends)
    if w <= 0.0:
        return
    for h in HEADS:
        start = snout_elevation(rp.bone_matrices(bones, pose), h)
        want = start + w * (ROAR2_SNOUT_UP - start)
        x0, e0 = 0.0, start
        x1 = -(want - start)                    # (a negative pitch raises the head)
        for _ in range(4):
            pose.rot('head_' + h, x1 - x0)
            e1 = snout_elevation(rp.bone_matrices(bones, pose), h)
            if abs(e1 - want) < 0.2 or abs(e1 - e0) < 1e-6:
                break
            x2 = x1 + (want - e1) * (x1 - x0) / (e1 - e0)
            x0, e0, x1 = x1, e1, x2


BITE_LEN = 1.3
BITE_SNAP = 0.62


def bite_of(head):
    def bite(t):
        p = Pose()
        crouch(p)
        wing_pose(p, STANCE)
        p.sym('wing_shoulder', 0, 0, 5 * window(t, 0.3, 0.55, 0.7, 1.1))
        breathe(p, t, BITE_LEN, 1, 0.4)
        draw = window(t, 0.0, 0.35, 0.35, BITE_SNAP)                  # draws back
        lunge = window(t, 0.35, BITE_SNAP, BITE_SNAP + 0.12, 1.25)   # strikes, and comes back
        jaw = window(t, 0.2, 0.5, 0.5, BITE_SNAP) * 38               # gapes, and snaps shut
        side = SIDE[head]
        # (struck down in an S: his jaws shut 12.4 units, 8 blocks, nearer him than with his neck stretched out at it,
        # as he once bit: Godzilla couldn't get at him. As high up as then, his snout as far down)
        neck_curl(p, head, [-15 * draw + 41 * lunge, -12 * draw + 13 * lunge, -8 * draw - 10 * lunge,
                            -3 * draw - 21 * lunge, 4 * draw - 28 * lunge, 9 * draw - 15 * lunge,
                            10 * draw + 16 * lunge, 7 * draw + 33 * lunge],
                  yaw=-side * 10 * lunge)
        head_look(p, head, 20 * draw - 3 * lunge, 0, 0, jaw)
        p.rot('chest', 4 * lunge, -side * 4 * lunge)
        p.rot('torso', 3 * lunge)
        for other in HEADS:
            if other == head:
                continue
            # the others keep busy: rear away from the strike, snarl, and look on
            wander(p, other, t + 0.7 * HEADS.index(other), BITE_LEN * 4, 0.6)
            away = SIDE[other] if other != 'c' else -SIDE[head]
            neck_curl(p, other, [-2 * lunge] * 3 + [2 * lunge] * 5, yaw=away * 8 * lunge)
            head_look(p, other, -6 * lunge, away * -10 * lunge, 0, jaw=10 * window(t, 0.3, 0.6, 0.8, 1.2))
        tails(p, t, BITE_LEN, 3.0, 1, low=3.0)
        return p
    return bite


MAUL_LEN = 1.9
MAUL_SNAP = 0.7


def maul_of(head):
    """A head's bite at something big lying on the ground in front of him (Godzilla, knocked down): reared back, then
    down low onto it, jaws clamping shut; worried from side to side, and torn away upwards."""
    def maul(t):
        p = Pose()
        crouch(p)
        wing_pose(p, STANCE)
        breathe(p, t, MAUL_LEN, 1, 0.4)
        draw = window(t, 0.0, 0.38, 0.38, MAUL_SNAP)
        down = window(t, 0.34, MAUL_SNAP, 1.38, MAUL_LEN)            # down on it, held, and up again
        rip = window(t, 1.3, 1.52, 1.56, MAUL_LEN)                   # torn away
        worry = window(t, MAUL_SNAP + 0.04, 0.86, 1.2, 1.4) * math.sin(TAU * (t - MAUL_SNAP) / 0.27)
        jaw = window(t, 0.2, 0.5, 0.54, MAUL_SNAP) * 44 + 9 * window(t, 0.68, 0.74, 1.42, 1.6)
        side = SIDE[head]
        amounts = [19, 21, 19, 13, 7, 1, -4, -6]
        neck_curl(p, head, [a * down + d * draw + x * rip for a, d, x in zip(amounts, [-9, -8, -5, -2, 3, 6, 7, 5],
                                                                             [-7, -6, -4, 0, 2, 3, 3, 2])],
                  yaw=-side * 20 * down + 16 * worry, roll=10 * worry)
        head_look(p, head, 18 * draw - 26 * down - 10 * rip, 6 * worry, 16 * worry, jaw)
        # his weight over it: his chest sunk, his hips up, and heaving back as he tears
        p.add('pelvis', 'position', [0, -1.4 * down + 0.8 * rip, -3.0 * down + 3.5 * rip])
        p.rot('torso', 8 * down - 7 * rip, 0, 1.2 * worry)
        p.rot('chest', 9 * down - 6 * rip, -side * 6 * down + 2 * worry, 0)
        for other in HEADS:
            if other == head:
                continue
            # the others look on over it, jaws open, snarling, waiting their turn
            wander(p, other, t + 0.7 * HEADS.index(other), MAUL_LEN * 4, 0.5)
            away = SIDE[other] if other != 'c' else -SIDE[head]
            neck_curl(p, other, [4 * down] * 3 + [3 * down] * 3 + [0, 0], yaw=away * 12 * down)
            head_look(p, other, 8 * down, away * -14 * down, 0, jaw=13 * window(t, 0.3, 0.7, 1.4, 1.8))
        tails(p, t, MAUL_LEN, 4.0, 1, lift=3 * down, low=3.0)
        return p
    return maul


KNOCKED_LEN = 1.8


def knocked_back(t):
    """Struck so hard he's driven back over the ground (KingGhidorahEntity.ACTION_KNOCKED: 25 blocks in 1.3 s): his
    chest and necks thrown up and back, his wings flung open, his legs braced out in front of him, dragging; then he
    comes forward onto them again, heads low, snarling."""
    p = Pose()
    hit = window(t, 0.0, 0.12, 0.5, 1.2)
    drag = window(t, 0.05, 0.25, 0.95, 1.5)
    back = window(t, 1.0, 1.35, 1.45, KNOCKED_LEN)
    crouch(p)
    wing_pose(p, STANCE)
    p.sym('wing_shoulder', -6 * hit, -12 * hit, 26 * hit)
    p.sym('wing_fore', 0, 0, 12 * hit)
    # (his feet braced ahead of him, his hips sunk behind them)
    p.sym('leg_thigh', -20 * drag)
    p.sym('leg_shin', 12 * drag)
    p.sym('leg_foot', 8 * drag)
    p.add('pelvis', 'position', [0, -1.6 * drag, 5.0 * drag])
    p.rot('torso', -20 * hit + 7 * back)
    p.rot('chest', -14 * hit + 5 * back)
    for k, h in enumerate(HEADS):
        whip = window(t, 0.02 + 0.03 * k, 0.2 + 0.03 * k, 0.4, 1.15)
        neck_curl(p, h, [-9 * whip + 5 * back] * 4 + [-11 * whip + 2 * back] * 4, yaw=SIDE[h] * -14 * whip)
        head_look(p, h, 20 * whip - 8 * back, SIDE[h] * 10 * whip, SIDE[h] * 12 * whip,
                  jaw=30 * window(t, 0.05, 0.22, 0.5, 1.1) + 16 * back)
        wander(p, h, t + k, KNOCKED_LEN * 3, 0.3)
    tails(p, t, KNOCKED_LEN, 5.0, 1, lift=9 * drag, low=3.0)
    return p


STOMP_LEN = 1.6
STOMP_HIT = 0.85


def stomp(t):
    """His right foot raised high, and brought down."""
    p = Pose()
    crouch(p)
    wing_pose(p, STANCE)
    raise_ = window(t, 0.0, 0.6, 0.6, STOMP_HIT)
    down = window(t, 0.6, STOMP_HIT, STOMP_HIT + 0.1, STOMP_LEN)
    p.rot('leg_thigh_r', -52 * raise_ + 6 * down)
    p.rot('leg_shin_r', 70 * raise_ - 6 * down)
    p.rot('leg_foot_r', -18 * raise_)
    p.rot('leg_toes_r', -16 * raise_)
    p.add('pelvis', 'position', [2.2 * raise_, 1.5 * raise_ - 1.2 * down, 0])
    p.rot('pelvis', 0, 0, -4 * raise_)
    p.rot('torso', -6 * raise_ + 10 * down)
    p.rot('chest', -3 * raise_ + 5 * down)
    p.sym('wing_shoulder', 0, -6 * raise_, 8 * raise_ + 6 * down)
    p.sym('wing_fore', 0, 0, 8 * raise_)
    for k, h in enumerate(HEADS):
        neck_curl(p, h, [-4 * raise_ + 5 * down] * 4 + [2 * raise_ + 3 * down] * 4)
        head_look(p, h, -8 * raise_ + 12 * down, SIDE[h] * 8 * raise_, 0, jaw=18 * window(t, 0.5, 0.75, 1.0, 1.4))
        wander(p, h, t + k, STOMP_LEN * 3, 0.3)
    tails(p, t, STOMP_LEN, 4.0, 1, lift=6 * raise_, low=3.0)
    return p


WHIP_LEN = 1.8
WHIP_HIT = 0.75


def tail_whip(t):
    """Both tails swung round behind him, his hips and body twisting into it."""
    p = Pose()
    crouch(p)
    wing_pose(p, STANCE)
    wind = window(t, 0.0, 0.5, 0.5, 0.85)
    whip = window(t, 0.5, 0.85, 0.95, WHIP_LEN)
    p.rot('pelvis', 0, 22 * wind - 34 * whip, 0)
    p.rot('torso', 0, -10 * wind + 14 * whip, 0)
    p.rot('chest', 0, -8 * wind + 12 * whip, 0)
    p.sym('wing_shoulder', 0, 0, 6 * wind + 10 * whip)
    for s in SIDES:
        for i in range(TAIL_SEGS):
            lag = min(1.0, max(0.0, (t - 0.5 - i * 0.025) / 0.3))
            sweep = smooth(lag) * window(t, 0.5, 0.6, 1.0, WHIP_LEN)
            p.rot('tail_%s_%d' % (s, i + 1), 2 * wind + (3 if i < 3 else -1) * whip, 9 * wind - 16 * sweep, 0)
    for k, h in enumerate(HEADS):
        neck_curl(p, h, [0, 0, 0, 0, 2 * whip, 2 * whip, 0, 0], yaw=-20 * wind + 26 * whip)
        head_look(p, h, -4 * whip, -10 * wind + 18 * whip, 0, jaw=14 * whip)
        wander(p, h, t + k, WHIP_LEN * 3, 0.3)
    return p


# (his beams fire as long as his gravity beam sound roars, about 5.6 s, and stop as it fades; his gravity beams, not
# his lift, blaze BEAM_EXTRA longer: KingGhidorahEntity.BEAM_EXTRA_TICKS)
BEAM_LEN = 7.8
BEAM_FIRE = {'c': 1.2, 'r': 1.35, 'l': 1.5}
BEAM_END = 6.8
BEAM_EXTRA = 4.0


def gravity_beam(t, lift=False, end=BEAM_END, length=BEAM_LEN):
    p = Pose()
    brace = window(t, 0.0, 0.9, end, length)
    crouch(p, 1.0 + 0.3 * brace)
    blend_wings(p, [(STANCE, 1.0 - 0.6 * brace), (SPREAD, 0.6 * brace)])
    p.sym('wing_shoulder', 0, 0, 6 * brace * math.sin(TAU * t * 1.4))
    p.add('pelvis', 'position', [0, -1.0 * brace, 0])
    p.rot('torso', 4 * brace)
    breathe(p, t, length, 1, 0.5)
    for k, h in enumerate(HEADS):
        t0 = BEAM_FIRE[h]
        coil = window(t, 0.1 + 0.12 * k, t0 - 0.1, t0 - 0.1, t0 + 0.1)        # draws back, aiming
        fire = window(t, t0 - 0.05, t0 + 0.08, end - 0.1 * k, end + 0.5)
        kick = math.exp(-((t - t0) / 0.09) ** 2) if t > t0 - 0.3 else 0.0      # the recoil
        shake = math.sin(TAU * 11 * t + k * 1.7) * fire
        side = SIDE[h]
        raise_ = window(t, 1.7, 3.1, end, end + 0.5) if lift else 0.0  # lifting what it holds
        neck_curl(p, h, [-8 * coil - 4 * fire, -5 * coil - 3 * fire, -2 * coil - 3 * raise_, 2 * coil + 1 * fire,
                         4 * coil + 3 * fire - 4 * raise_, 4 * coil + 4 * fire - 4 * raise_, 2 * coil + 2 * fire - 6 * kick,
                         -2 * coil - 4 * kick],
                  yaw=-side * 8 * (coil + fire))
        head_look(p, h, -10 * (coil + fire) * 0.8 - 12 * kick + 0.8 * shake - 30 * raise_, side * 4 * fire, 0,
                  jaw=20 * coil + 34 * fire + 8 * kick + 1.5 * shake)
    tails(p, t, length, 3.0 + 3 * brace, 2, lift=4 * brace, low=3.0)
    return p


def gravity_beam_long(t):
    return gravity_beam(t, end=BEAM_END + BEAM_EXTRA, length=BEAM_LEN + BEAM_EXTRA)


def gravity_lift(t):
    return gravity_beam(t, lift=True)


# ---------------------------------------------------------------- flying (tools/flight_wings.py: how a wing flies)
# His wings in the air turn about the air's level (flight_wings.Wings: the chain they hang from taken off), each beat
# rippling out from the shoulder (FLIGHT_LAG seconds a joint): slower and heavier than Ghidorah's (3.5-4.5 s a beat to
# its 2.5-3.5), his body pitched forward into the air (more or less as he climbs, cruises, glides down or dives),
# legs drawn up, tails streaming. KingGhidorahEntity picks among these as he flies (KingGhidorahEntity.flightClip: a
# few beats, a long glide, banking through turns, hovering, climbing, gliding down, diving, braking to land).
WINGS = fw.Wings(sys.modules[__name__], ['root', 'pelvis', 'torso', 'chest'], lag=0.1, sweep=12.0)
FLAP_LEN = 4.0          # a beat, cruising
GLIDE_LEN = 8.0         # (a loop: the wings held out, drifting)
HOVER_LEN = 2.25        # a beat, hovering: deeper and quicker
ASCEND_LEN = 3.4
DESCEND_LEN = 6.0
DIVE_LEN = 2.0
BANK_LEN = 4.0
LAND_LEN = 1.6          # a braking beat, coming down to land
TAKEOFF_LEN = 0.9       # (18 ticks: KingGhidorahEntity's takeoff, up off the ground)
TOUCHDOWN_LEN = 0.8
CRUISE_PITCH = 42.0


def bob(u):
    """How high his body rides through a beat (-1 to 1): lifted most at the bottom of the downstroke."""
    return math.sin(TAU * (u - 0.45))


def lurch(u):
    """His chest's pitch through a beat: up at the top of the upstroke (-1), driven forward by the downstroke (+1)."""
    return -math.cos(TAU * (u - 0.30))


# his legs flying: drawn up under him; hanging (hovering); trailing back (climbing); streamlined (diving); reaching
# down (landing, carrying)
LEGS = {'tucked': (-48, 70, -40, 25), 'hang': (-14, 26, 8, 6), 'trail': (-62, 84, -30, 30), 'stream': (-74, 96, -26, 34),
        'down': (2, 12, 6, -12), 'carry': (-12, 10, -28, 45)}


def flight_body(p, t, length, pitch, u=None, legs='tucked', sway=1.0, reach=0.0, heave=2.5, tail_lift=0.0,
                look=0.0, turn=0.0):
    """His body flying: pitched `pitch` forward (its chest rising and driven forward through a beat: u, the beat, or
    None gliding), riding up with each downstroke (heave), his necks out ahead of him (reach: straighter, for a dive)
    soaking up his body's movement so his heads stay steady, each in its own way; his legs (LEGS), his tails
    streaming behind and following him a beat late. look: his heads down (degrees: to the ground); turn: necks and
    heads into a turn (degrees, positive to his left)."""
    lu = lurch(u) if u is not None else 0.0
    lb = bob(u) if u is not None else 0.0
    lag_lu = lurch(u - 0.08) if u is not None else 0.0
    lag_lb = bob(u - 0.12) if u is not None else 0.0
    p.rot('root', pitch + 2.5 * lu)
    p.add('root', 'position', [0, heave * lb, 0])
    p.rot('pelvis', 1.5 * lag_lu)
    extra = pitch - 28.0
    for k, h in enumerate(HEADS):
        fp, fy, php, phy, kk = MINDS[h]
        # (each neck its own: a little behind or ahead of the others in steadying, its own small wander)
        delay = (0.03, 0.07, 0.11)[k]
        su = lurch(u - delay) if u is not None else 0.0
        c = -extra / 8.0 * (1.0 - reach) - 2.5 * su / 8.0
        curl = [-5 + c, -5 + c, -4 + c, -2 + c, c, 2 + c, 3 + c, 3 + c]
        if reach:
            curl = [v * (1.0 - reach) - extra / 8.0 * reach * 0.6 for v in curl]
        neck_curl(p, h, curl, yaw=SIDE[h] * 6, roll=turn * 1.4)     # (a neck's roll about his front: bent sideways)
        head_look(p, h, -10 - extra * 0.3 * (1.0 - reach) + look - 1.2 * (lb if u is not None else 0.0) * kk,
                  SIDE[h] * 8 + turn * 0.5)
        wander(p, h, t, length, 0.4 * sway)
    a, b, c_, d = LEGS[legs]
    if legs in ('down', 'hang'):
        hand_pose(p, *HAND_LAND)                    # (his hands reaching for the ground)
    else:
        flex = 6.0 * math.sin(TAU * ((u if u is not None else t / length) - 0.15))
        curl, fan, each = HAND_FLY
        hand_pose(p, tuple(v + flex * k for v, k in zip(curl, (0.4, 0.7, 1.0, 0.5))), fan, each)
    p.sym('leg_thigh', a - 3 * lag_lb)
    p.sym('leg_shin', b + 2 * lag_lb)
    p.sym('leg_foot', c_)
    p.sym('leg_toes', d)
    for k, s in enumerate(SIDES):
        sign = 1 if s == 'r' else -1
        for i in range(TAIL_SEGS):
            ph = (TAU * u if u is not None else TAU * t / length) - i * 0.5 + k * 1.3
            wave = math.sin(ph)
            p.rot('tail_%s_%d' % (s, i + 1), (14 if i == 0 else 1.5) + tail_lift * (1 if i < 3 else 0) + 2.5 * wave * sway,
                  sign * (-3 + 2 * wave * sway) - turn * 0.12 * (i + 1) / TAIL_SEGS * 3, 0)


def fly(t):
    """Cruising: his great slow beat (FLAP_LEN), the wings up near upright, down through flat, well below him."""
    p = Pose()
    u = t / FLAP_LEN
    flight_body(p, t, FLAP_LEN, CRUISE_PITCH, u)
    WINGS.flap(p, t, FLAP_LEN)
    return p


def fly_glide(t, tilt=(0.0, 0.0), turn=0.0, pitch=None, elev=6.0, sweep=None, heave=1.5):
    """Gliding: his wings held out nearly flat and still, drifting, the fingers curled up at their tips, the
    membranes trembling; his body rising and falling gently on the air."""
    p = Pose()
    flight_body(p, t, GLIDE_LEN if not turn else BANK_LEN, CRUISE_PITCH + 3 if pitch is None else pitch, None,
                sway=0.6, turn=turn)
    length = GLIDE_LEN if not turn else BANK_LEN
    p.add('root', 'position', [0, heave * math.sin(TAU * t / length), 0])
    p.rot('root', 1.5 * math.sin(TAU * t / length - 0.8))
    WINGS.glide(p, t, length, elev=elev, sweep=sweep, tilt=tilt)
    return p


def fly_hover(t):
    """Hovering in one place: deep quick beats (+75 to -50), his body nearly upright and heaving with them, legs
    hanging, tails swaying under him, each neck steadying its head on its own."""
    p = Pose()
    u = t / HOVER_LEN
    flight_body(p, t, HOVER_LEN, 16.0, u, legs='hang', sway=1.6, heave=4.0, tail_lift=-10.0)
    WINGS.flap(p, t, HOVER_LEN, top=75.0, bottom=-50.0, sweep=4.0, power=1.3)
    return p


def fly_ascend(t):
    """Climbing: harder beats (+75 to -45), his chest tilted up, his legs trailing back."""
    p = Pose()
    u = t / ASCEND_LEN
    flight_body(p, t, ASCEND_LEN, 26.0, u, legs='trail', heave=3.0, tail_lift=-6.0)
    WINGS.flap(p, t, ASCEND_LEN, top=75.0, bottom=-45.0, power=1.4)
    return p


def fly_descend(t):
    """Gliding down: wings out flat, angled back, his chest tilted down, one small steadying beat in each loop."""
    p = Pose()
    flight_body(p, t, DESCEND_LEN, 56.0, None, sway=0.7)
    p.add('root', 'position', [0, 1.0 * math.sin(TAU * t / DESCEND_LEN), 0])
    held = copy_pose(p)
    WINGS.glide(held, t, DESCEND_LEN, elev=3.0, sweep=WINGS.sweep + 12.0)
    w = window(t, 3.0, 3.3, 4.2, 4.5)
    if w <= 0:
        return held
    beating = copy_pose(p)
    WINGS.flap(beating, t - 3.0, 1.5, top=28.0, bottom=-16.0, sweep=WINGS.sweep + 6.0)
    return fw.mix(held, beating, w, Pose)


def copy_pose(p):
    return Pose({bone: {c: list(v) for c, v in ch.items()} for bone, ch in p.items()})


def fly_dive(t):
    """Diving: wings half folded back along him, the span cut down, quivering in the rush of air; his necks out
    straight ahead, legs and tails streamlined behind."""
    p = Pose()
    flight_body(p, t, DIVE_LEN, 72.0, None, legs='stream', sway=0.3, reach=0.85, tail_lift=-12.0)
    R = WINGS.parent(p)
    for k, s in enumerate(SIDES):
        q = TAU * 3 * t / DIVE_LEN + k * 1.9
        WINGS.put(p, s, -4.0 + 1.5 * math.sin(q), 40.0, twist=-6.0, bends=(0.0, -4.0, 6.0, 4.0 + 1.5 * math.sin(q + 1.0)),
                  folds=(-12.0, 42.0, -48.0), fingers=(0.0, 0.0, 0.0), spread=(-6.0, 0.0, 6.0), parent=R)
    return p


def fly_bank(side):
    """Banking through a turn to his `side`: gliding, the wing on the inside of the turn down, the outer one up, his
    necks and heads into the turn ahead of him, his tails swung out behind him, coming round after him (his body's
    roll: the renderer's, as much as he's turning)."""
    sign = 1.0 if side == 'l' else -1.0

    def clip(t):
        # (his right wing ('r') rises turning left, and falls turning right)
        return fly_glide(t, tilt=(10.0 * sign, -10.0 * sign), turn=14.0 * sign, elev=5.0)
    return clip


def fly_land(t):
    """Coming down to land: upright, wings out and tilted up against the air to brake, beating short and steady, his
    legs reaching down for the ground, his heads looking down at it."""
    p = Pose()
    u = t / LAND_LEN
    flight_body(p, t, LAND_LEN, 8.0, u, legs='down', sway=1.2, heave=2.0, tail_lift=-14.0, look=14.0)
    WINGS.flap(p, t, LAND_LEN, top=48.0, bottom=-24.0, sweep=-2.0, power=0.8, fold_k=0.6, twist=-22.0)
    return p


def fly_carry(t):
    """Carrying something in his talons: heavy beats, his legs reaching down, gripping."""
    p = Pose()
    u = t / FLAP_LEN
    flight_body(p, t, FLAP_LEN, 30.0, u, legs='carry', heave=2.0)
    WINGS.flap(p, t, FLAP_LEN, top=72.0, bottom=-45.0, power=1.3)
    return p


TAKEOFF_ELEV = [(0.0, 0.0), (0.12, 8.0), (0.32, 85.0), (0.58, -45.0), (0.9, 14.0)]


def takeoff(t):
    """Up off the ground: crouching, his wings thrown out flat and up near upright, one enormous downstroke as his legs
    drive him up, and on into his climb."""
    p = Pose()
    sink = fw.curve([(0.0, 1.0), (0.14, 1.45), (0.42, -0.2), (0.9, 0.0)], t)
    air = smooth((t - 0.35) / 0.55)
    crouch(p, max(0.0, sink))
    p.rot('root', 26.0 * air)
    if sink < 0:
        p.sym('leg_thigh', 10 * sink)
        p.sym('leg_shin', 18 * sink)
    p.sym('leg_thigh', -62 * air)
    p.sym('leg_shin', 84 * air)
    p.sym('leg_foot', -30 * air)
    for h in HEADS:
        neck_curl(p, h, [-4 * (1 - air)] * 4 + [2 * air] * 4)
        head_look(p, h, -8 * air, SIDE[h] * 8)
    tails(p, t, TAKEOFF_LEN, 3.0, 1, lift=-6.0 * air)
    p.sym('wing_claw', *[v * (1.0 - air) for v in HAND_REST_PALM])
    hand_pose(p, *HAND_REST, weight=1.0 - air)
    hand_pose(p, *HAND_FLY, weight=air)
    R = WINGS.parent(p)
    lag = WINGS.lag
    e = [fw.curve(TAKEOFF_ELEV, t - k * lag) for k in range(6)]
    dn = max(0.0, min(1.0, (0.58 - t) / 0.26)) if 0.32 <= t <= 0.58 else 0.0
    for s in SIDES:
        WINGS.put(p, s, 0.55 * e[0] + 0.45 * e[1], WINGS.sweep - 8.0 * dn, twist=12.0 * dn,
                  bends=(0.0, e[2] - e[1], e[3] - e[2], e[4] - e[3]), parent=R)
    return p


def touchdown(t):
    """Down on the ground: his legs taking his weight (a deep give, then up into his stance), his wings coming down from
    the air and folding to plant themselves as they stand (the shortest way round), his heads up."""
    w = smooth(t / TOUCHDOWN_LEN)
    start = fly_land(0.0)
    end = idle(0.0)
    p = fw.mix(start, end, w, Pose)
    give = math.sin(math.pi * min(1.0, t / 0.5)) * (1.0 - smooth((t - 0.3) / 0.5))
    crouch(p, 0.5 * give)
    fw.slerp_wings(sys.modules[__name__], p, start, end, smooth((t - 0.05) / (TOUCHDOWN_LEN - 0.05)))
    return p


DEATH_LEN = 3.6


def death(t):
    """Brought down: he staggers, his heads sag one after another, and he crashes forward onto his chest."""
    p = Pose()
    fall = smooth(t / 2.6)
    crouch(p, 1.0 + fall)
    blend_wings(p, [(STANCE, 1.0 - fall), (SPREAD, fall)])
    p.sym('wing_shoulder', 6 * fall, 0, -38 * fall)
    p.sym('wing_fore', 0, 0, -12 * fall)
    p.add('root', 'position', [0, -14 * fall, -6 * fall])
    p.rot('root', 34 * fall, 0, 6 * fall)
    for k, h in enumerate(HEADS):
        sag = smooth((t - 0.3 * k) / 1.6)
        neck_curl(p, h, [6 * sag, 7 * sag, 7 * sag, 8 * sag, 8 * sag, 6 * sag, 4 * sag, 2 * sag], yaw=SIDE[h] * 20 * sag)
        head_look(p, h, 20 * sag, SIDE[h] * 15 * sag, SIDE[h] * 20 * sag, jaw=18 * sag)
    tails(p, t, DEATH_LEN, 4.0 * (1 - fall), 1, low=4.0 + 4 * fall)
    return p


# ---------------------------------------------------------------- his entrance, out of the ground
ENTRANCE_LEN = 14.6
DEEP = -128.0          # all of him below the surface (his model's tops are 117 units up)
BURIED = -90.0         # his chest, back spikes and tucked wings still below it, his necks long enough to reach out
FIRST_HEAD = 'l'
HEAD_RISE = {'l': (3.0, 5.6), 'r': (5.4, 7.2), 'c': (6.0, 7.8)}
CLIMB = [(8.0, 8.7, BURIED, -60.0), (8.95, 9.65, -60.0, -29.0), (9.85, 10.6, -29.0, 0.0)]
WINGS_OPEN = (10.8, 12.4)
ROAR_FROM = 12.5
ENTRANCE_ROAR = {'c': 12.6, 'r': 12.75, 'l': 12.9}


def ease(t, a, b):
    return smooth((t - a) / (b - a))


def entrance(t):
    """Fourteen and a half seconds: the ground cracks (only the effects are seen), one head rises through it and
    looks about, the other two follow, uncoiling, each its own way; his body hauls itself out after them, lurch by
    lurch, wings tucked; he pauses, then spreads his wings to their full span; and all three heads throw themselves up
    and roar. It ends in his stance, as his idle and walk begin."""
    p = Pose()
    # where his body is: deep below the surface, then just below it, then hauled up and out in three lurches
    y = DEEP if t < 2.9 else BURIED
    if 2.6 <= t < 3.0:
        y = DEEP + (BURIED - DEEP) * ease(t, 2.6, 3.0)
    for a, b, y0, y1 in CLIMB:
        if t >= a:
            y = y0 + (y1 - y0) * ease(t, a, b)
    climbing = window(t, 7.8, 8.2, 10.4, 10.9)
    heave = sum(math.exp(-((t - b) / 0.14) ** 2) for a, b, _, _ in CLIMB)      # the jolt at the end of each lurch
    p.add('root', 'position', [0, y - 1.5 * heave, 0])
    p.rot('root', 16 * climbing - 4 * heave, 0, 3 * math.sin(t * 2.3) * climbing)
    # his legs push and claw at the earth as he climbs
    for s, off in (('r', 0.0), ('l', math.pi)):
        push = math.sin(t * 4.2 + off) * climbing
        p.rot('leg_thigh_' + s, -30 * climbing - 18 * push)
        p.rot('leg_shin_' + s, 40 * climbing + 15 * max(0.0, push))
        p.rot('leg_foot_' + s, -20 * climbing)
    after = ease(t, 10.4, 11.4)
    crouch(p, after)
    # wings: tucked until he's out, a pause, then spread slowly to their full span, then settled into his stance
    spread = ease(t, *WINGS_OPEN)
    settle = ease(t, 13.4, ENTRANCE_LEN)
    blend_wings(p, [(TUCK, 1.0 - spread), (SPREAD, spread * (1.0 - settle)), (STANCE, settle)])
    p.sym('wing_shoulder', 0, 0, 18 * math.sin(math.pi * spread) * (1.0 - settle))   # (the last of the push)
    p.sym('wing_hand', 0, 0, -10 * math.sin(math.pi * spread))
    # his necks: curled down out of sight, then each uncoiling and rising, base first, in its own time
    for h in HEADS:
        t0, t1 = HEAD_RISE[h]
        segs = []
        for i in range(NECK_SEGS):
            u = ease(t, t0 + (t1 - t0) * 0.55 * i / NECK_SEGS, t0 + (t1 - t0) * (0.45 + 0.55 * i / NECK_SEGS))
            curl = 34.0 * (1.0 - u)                                         # curled forward and down, hidden
            snake = 9.0 * math.sin(TAU * (t * 0.45 + i * 0.13) + ord(h)) * u * (1.0 - u) * 4.0   # serpentine
            segs.append(curl + snake)
        live = ease(t, t0, t1)
        neck_curl(p, h, segs, yaw=SIDE[h] * 14 * live)
        # looking about: the first slowly, deliberately, one way then the other; the outer heads off their own ways,
        # the middle one settling to stare straight ahead
        if h == FIRST_HEAD:
            look = 38 * math.sin(math.pi * ease(t, 5.0, 7.6)) - 22 * math.sin(math.pi * ease(t, 7.4, 9.4))
            head_look(p, h, -12 * live + 8 * math.sin(math.pi * ease(t, 4.6, 6.0)), look, 6 * math.sin(math.pi * ease(t, 5.0, 7.6)))
        elif h == 'r':
            head_look(p, h, -10 * live, -30 * math.sin(math.pi * ease(t, 6.6, 9.8)) - 8 * live, -5 * live)
        else:
            head_look(p, h, -16 * live + 10 * ease(t, 7.6, 9.0), 6 * (1.0 - ease(t, 7.6, 9.0)) * live)
        # the roar
        up = roar_head(p, h, t, ENTRANCE_ROAR[h], hold=0.9) if t >= ROAR_FROM - 0.4 else 0.0
    breathe(p, t, ENTRANCE_LEN, 4, 0.8)
    tails(p, t, ENTRANCE_LEN, 4.0 * after, 3, low=3.0 * after)
    # the idle's first moment at the end, so it carries straight on into it
    if t > 13.6:
        k = ease(t, 13.6, ENTRANCE_LEN)
        q = Pose()
        for h in HEADS:
            wander(q, h, 0.0, IDLE_LEN)
        for bone, ch in q.items():
            for c, v in ch.items():
                p.add(bone, c, [x * k for x in v])
    return p



# ---------------------------------------------------------------- statues (/summon only: entity.KingGhidorahStatueEntity)
STATUE_LEN = 0.1


def statue_air_attack(t):
    """Hovering in an aggressive aerial attack (the statue faces you, so "on your left" is his right): his chest pitched
    forward, his wings raised high in a broad V; his necks each their own way: the middle one rearing up and curling
    over and down, his right (on your left) stretched low and out, firing a gravity beam (the statue's renderer draws
    it from its mouth), his left (on your right) in a high arch with its head hooked down; every mouth open; his legs
    bent and spread, talons hanging; both tails trailing below him in sweeping curves."""
    p = Pose()
    p.rot('root', 30)
    # hovering: up off the ground, his tails' tips well clear of it (they hang 17 units below his feet)
    p.add('root', 'position', [0, 23, 0])
    # wings raised high and wide: a broad V above him
    wing_pose(p, SPREAD)
    p.sym('wing_shoulder', -4, 8, 30)
    p.sym('wing_upper', 0, 0, 6)
    p.sym('wing_fore', 0, 0, 8)
    p.sym('wing_hand', 0, 0, 10)
    for i, a in enumerate((6, 2, -4)):
        p.sym('wing_finger%d' % (i + 1), 0, 0, a)
    # the middle neck rearing up, then curling over and down: its head looking down, jaws wide
    neck_curl(p, 'c', [-26, -16, -6, 2, 12, 30, 40, 38], yaw=-8)
    head_look(p, 'c', 48, -6, 0, jaw=36)
    # his right (on your left): stretched low and out, firing
    neck_curl(p, 'r', [40, 22, 8, 0, -6, -10, -10, -8], yaw=-60, roll=-60)
    head_look(p, 'r', -14, -20, -8, jaw=42)
    # his left (on your right): a high arch, the head hooked down
    neck_curl(p, 'l', [-38, -30, -16, 2, 22, 34, 40, 38], yaw=20, roll=48)
    head_look(p, 'l', 56, 10, 10, jaw=34)
    # legs bent and spread, talons hanging open
    p.sym('leg_thigh', -30, 0, 24)
    p.sym('leg_shin', 56)
    p.sym('leg_foot', -6)
    p.sym('leg_toes', -10)
    # both tails trailing below, each sweeping its own way
    for k, s in enumerate(SIDES):
        sign = 1 if s == 'r' else -1
        for i in range(TAIL_SEGS):
            pitch = (-48 if i == 0 else -10 if i < 3 else 6 * math.sin(math.pi * (i - 2) / 7.0) * (1.0 if k == 0 else -0.6))
            yaw = sign * (10 - 4.0 * i) if k == 0 else sign * (-2 + 3.2 * i)
            p.rot('tail_%s_%d' % (s, i + 1), pitch, yaw, 0)
    return p


def statue_grapple(t):
    """The grapple with Godzilla Minus Zero (tools/grapple_pose.py; entity.KingGhidorahStatueEntity.Stance.GRAPPLE):
    behind him, his wings spread high and wide behind them both (raised in a U, leaned out, their trailing edges
    sweeping down his sides), his right leg braced out to that side; jaws open. His necks, heads and tails are laid
    round Minus Zero afterwards (POST: grapple_pose.solve_ghidorah). Or, once it's been worked on in Blockbench
    (tools/import_grapple_blockbench.py), the pose from there, whole (his membranes still fitted to his wings: bake)."""
    import grapple_pose
    from_blockbench = grapple_pose.ghidorah_channels()
    if from_blockbench is not None:
        p = Pose()
        for bone, channels in from_blockbench.items():
            for channel, v in channels.items():
                p.add(bone, channel, v)
        return p
    p = Pose()
    p.rot('root', 8)
    wing_pose(p, SPREAD)
    p.sym('wing_shoulder', 0, -4, -30)
    p.sym('wing_upper', 0, 0, -14)
    p.sym('wing_fore', 0, 0, 80)
    p.sym('wing_hand', 0, 0, 34)
    for i, a in enumerate((24, 12, 0)):
        p.sym('wing_finger%d' % (i + 1), 0, 0, a)
    p.sym('leg_thigh', -10, 0, 6)
    p.sym('leg_shin', 18)
    p.sym('leg_foot', -8)
    # (his right leg, on your left, braced out ahead of him to that side: his body low there)
    p.rot('leg_thigh_r', -24, 0, 18)
    p.rot('leg_shin_r', 14)
    p.rot('leg_foot_r', 4, 0, -18)
    for h in HEADS:
        head_look(p, h, 0, 0, 0, jaw=36 if h != 'c' else 40)
    return p


def post_grapple(bones, pose, t, memory):
    import grapple_pose
    if grapple_pose.ghidorah_channels() is None:
        grapple_pose.solve_ghidorah(bones, pose)

CLIPS = {
    'idle': (idle, IDLE_LEN, True),
    'walk': (walk, WALK_LEN, True),
    'roar': (roar, ROAR_LEN, False),
    'roar_2': (roar2, ROAR2_LEN, False),
    'bite_c': (bite_of('c'), BITE_LEN, False),
    'bite_r': (bite_of('r'), BITE_LEN, False),
    'bite_l': (bite_of('l'), BITE_LEN, False),
    'maul_c': (maul_of('c'), MAUL_LEN, False),
    'maul_r': (maul_of('r'), MAUL_LEN, False),
    'maul_l': (maul_of('l'), MAUL_LEN, False),
    'knocked_back': (knocked_back, KNOCKED_LEN, False),
    'stomp': (stomp, STOMP_LEN, False),
    'tail_whip': (tail_whip, WHIP_LEN, False),
    'gravity_beam': (gravity_beam_long, BEAM_LEN + BEAM_EXTRA, False),
    'gravity_lift': (gravity_lift, BEAM_LEN, False),
    'fly': (fly, FLAP_LEN, True),
    'fly_flap': (fly, FLAP_LEN, True),
    'fly_glide': (fly_glide, GLIDE_LEN, True),
    'fly_hover': (fly_hover, HOVER_LEN, True),
    'fly_ascend': (fly_ascend, ASCEND_LEN, True),
    'fly_descend': (fly_descend, DESCEND_LEN, True),
    'fly_dive': (fly_dive, DIVE_LEN, True),
    'fly_bank_left': (fly_bank('l'), BANK_LEN, True),
    'fly_bank_right': (fly_bank('r'), BANK_LEN, True),
    'fly_land': (fly_land, LAND_LEN, True),
    'fly_carry': (fly_carry, FLAP_LEN, True),
    'takeoff': (takeoff, TAKEOFF_LEN, False),
    'touchdown': (touchdown, TOUCHDOWN_LEN, False),
    'death': (death, DEATH_LEN, False),
    'entrance': (entrance, ENTRANCE_LEN, False),
    'pose_air_attack': (statue_air_attack, STATUE_LEN, True),
    'pose_grapple': (statue_grapple, STATUE_LEN, True),
}
FPS = 10


def foot_target(side, t, rest):
    """Where his ankle (leg_foot's pivot) is to be at time t in his walk (model space): `rest` where it is standing."""
    u = (t / WALK_LEN - WALK_CONTACT[side]) % 1.0
    x, y, z = rest
    if u < WALK_STANCE:
        # down, going back under him (his front is -z)
        return np.array([x, y, z - WALK_STRIDE / 2 + WALK_STRIDE * u / WALK_STANCE]), 0.0
    s = (u - WALK_STANCE) / (1.0 - WALK_STANCE)
    return np.array([x, y + WALK_LIFT * math.sin(math.pi * s), z + WALK_STRIDE / 2 - WALK_STRIDE * smooth(s)]), s


def plant_walk(bones, pose, t, memory):
    """His legs in his walk: for each, the thigh and shin turned so the ankle is where foot_target puts it (Newton's
    method on the two angles, from the last frame's), the foot turned back as much (so its sole stays as it stands:
    flat on the ground), the toes curled as it swings."""
    if 'rest' not in memory:
        rest_pose = Pose()
        crouch(rest_pose)
        mats = {k: G4 @ M @ G4 for k, M in rp.bone_matrices(bones, rest_pose).items()}
        by = {b['name']: b for b in bones}
        memory['rest'] = {s: (mats['leg_foot_' + s] @ np.append(by['leg_foot_' + s]['pivot'], 1.0))[:3] for s in SIDES}
        memory['by'] = by
    by = memory['by']
    for s in SIDES:
        target, swing = foot_target(s, t, memory['rest'][s])
        pivot = np.append(by['leg_foot_' + s]['pivot'], 1.0)

        def ankle(a, b):
            q = Pose({k: {c: list(v) for c, v in ch.items()} for k, ch in pose.items()})
            q.rot('leg_thigh_' + s, a)
            q.rot('leg_shin_' + s, b)
            m = rp.bone_matrices(bones, q)
            return (G4 @ m['leg_foot_' + s] @ G4 @ pivot)[1:3]

        a, b = memory.get('legs_' + s, (0.0, 0.0))
        want = target[1:3]
        for _ in range(8):
            f = ankle(a, b) - want
            if np.abs(f).max() < 0.02:
                break
            h = 0.5
            J = np.column_stack([(ankle(a + h, b) - ankle(a, b)) / h, (ankle(a, b + h) - ankle(a, b)) / h])
            step = np.linalg.lstsq(J, -f, rcond=None)[0]
            step = np.clip(step, -15.0, 15.0)
            a, b = a + step[0], b + step[1]
        memory['legs_' + s] = (a, b)
        pose.rot('leg_thigh_' + s, a)
        pose.rot('leg_shin_' + s, b)
        pose.rot('leg_foot_' + s, -(a + b))
        pose.rot('leg_toes_' + s, -16.0 * math.sin(math.pi * swing) if swing > 0 else 0.0)


POST = {'walk': plant_walk, 'pose_grapple': post_grapple, 'roar_2': roar2_post}


SLOW = {'fly_glide': 5}      # (frames a second, for clips that change slowly; the rest FPS)

# What of each of his moves is still his own in the air (KingGhidorahEntity: the "_air" clip of a move played while he
# flies, over his wings' beat: his necks, heads and jaws, and for a stomp or a whip his legs or tails, not his wings).
AIR_MOVES = {'roar': ('neck_', 'head_', 'jaw_'), 'roar_2': ('neck_', 'head_', 'jaw_'), 'bite_c': ('neck_', 'head_', 'jaw_'), 'bite_r': ('neck_', 'head_', 'jaw_'),
             'bite_l': ('neck_', 'head_', 'jaw_'), 'gravity_beam': ('neck_', 'head_', 'jaw_'),
             'gravity_lift': ('neck_', 'head_', 'jaw_'), 'stomp': ('neck_', 'head_', 'jaw_', 'leg_'),
             'tail_whip': ('neck_', 'head_', 'jaw_', 'tail_')}


# (0.2.0) his wing hands kept out of the ground: wherever a move takes a finger's talon into it (his wrists low as he
# crouches, bites, stomps or lands), that finger lifted at its root, straightening back, just far enough (HAND_FLOOR)
HAND_FLOOR = 0.05
HAND_LIFT_MAX = 70.0
NOT_PLANTED = ('entrance',)        # (dug out of the ground: below it on purpose)


def lowest(bones_by, mats, names):
    """The lowest point (geo y) of these bones' cubes, posed."""
    low = 1e9
    for n in names:
        M = mats[n]
        for c in bones_by[n].get('cubes', []):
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
                        low = min(low, (C @ np.array([-cx, cy, cz, 1.0]))[1])
    return low


def plant_hands(bones, pose):
    bones_by = {b['name']: b for b in bones}
    if 'wing_talon_middle_r' not in bones_by:
        return
    a, u, c = hand_frame()
    mats = rp.bone_matrices(bones, pose)
    for s in SIDES:
        for f in FINGERS:
            parts = ['wing_digit_%s_%d_%s' % (f, k, s) for k in (1, 2, 3)] + ['wing_talon_%s_%s' % (f, s)]
            if lowest(bones_by, mats, parts) >= HAND_FLOOR:
                continue
            root = parts[0]
            base = list(pose.get(root, {}).get('rotation', [0.0, 0.0, 0.0]))
            lift = euler(rodrigues(np.cross(finger_dir(f), c), -1.0))     # (a degree of it, his right hand)
            m = 1 if s == 'r' else -1

            def at(deg):
                pose.setdefault(root, {})['rotation'] = [base[0] + lift[0] * deg, base[1] + m * lift[1] * deg,
                                                         base[2] + m * lift[2] * deg]
                return lowest(bones_by, rp.bone_matrices(bones, pose), parts)

            lo, hi = 0.0, HAND_LIFT_MAX
            if at(hi) < HAND_FLOOR:
                continue                 # (as far as it goes: his wrist itself is down there)
            for _ in range(8):
                mid = 0.5 * (lo + hi)
                if at(mid) >= HAND_FLOOR:
                    hi = mid
                else:
                    lo = mid
            at(hi)
        mats = rp.bone_matrices(bones, pose)


def bake(fn, length, loop, bones, post=None, fps=FPS, plant=True):
    n = int(round(length * fps))
    memory = {}
    frames = []
    for i in range(n + 1):
        t = i / fps
        pose = fn(t)
        if post is not None:
            post(bones, pose, t, memory)
        if plant:
            plant_hands(bones, pose)
        solve_webs(bones, pose, memory)
        frames.append((t, pose))
    clip_bones = {}
    names = sorted({b for _, p in frames for b in p})
    for b in names:
        out = {}
        for ch in ('rotation', 'position', 'scale'):
            rest = [1.0, 1.0, 1.0] if ch == 'scale' else [0.0, 0.0, 0.0]
            vals = [(t, p.get(b, {}).get(ch, rest)) for t, p in frames]
            if all(max(abs(a - r) for a, r in zip(v, rest)) < 1e-3 for _, v in vals):
                continue
            if all(max(abs(a - b) for a, b in zip(v, vals[0][1])) < 1e-3 for _, v in vals):
                vals = vals[:1]         # (held all through: once)
            out[ch] = {('%.2f' % t).rstrip('0').rstrip('.') if t else '0.0':
                       {'post': [round(x, 2 if ch != 'scale' else 3) for x in v], 'lerp_mode': 'catmullrom'} for t, v in vals}
        if out:
            clip_bones[b] = out
    clip = {'animation_length': length, 'bones': clip_bones}
    if loop:
        clip['loop'] = True
    return clip


def in_the_air(clips, name):
    """A move of his as he plays it in the air (AIR_MOVES)."""
    clip = clips['animation.king_ghidorah.' + name]
    air = {'animation_length': clip['animation_length'],
           'bones': {b: v for b, v in clip['bones'].items() if b.startswith(AIR_MOVES[name])}}
    if clip.get('loop'):
        air['loop'] = True
    return air


def animations(bones):
    clips = {}
    for name, (fn, length, loop) in CLIPS.items():
        clips['animation.king_ghidorah.' + name] = bake(fn, length, loop, bones, POST.get(name), SLOW.get(name, FPS),
                                                        name not in NOT_PLANTED)
    for name in AIR_MOVES:
        clips['animation.king_ghidorah.%s_air' % name] = in_the_air(clips, name)
    return {'format_version': '1.8.0', 'animations': clips}


def main():
    global SHIFT
    m = build()
    pts = world_points(m)
    m.shift(-pts[:, 1].min())
    SHIFT = np.array([0.0, -pts[:, 1].min(), 0.0])
    used = layout(m)
    tex, glow = paint(m)
    os.makedirs(os.path.dirname(GEO), exist_ok=True)
    glow.save(GLOW)
    with open(GEO, 'w') as f:
        json.dump(geo_json(m), f, separators=(',', ':'))
        f.write('\n')
    tex.save(TEXTURE)
    with open(ANIMS, 'w') as f:
        json.dump(animations(geo_json(m)['minecraft:geometry'][0]['bones']), f, separators=(',', ':'))
        f.write('\n')
    pts = world_points(m)
    print(len(m.bones), 'bones', sum(len(b['cubes']) for b in m.bones), 'cubes; texture rows used', used, 'of', TEX)
    print('bounds', pts.min(0).round(1), pts.max(0).round(1))
    return m


def bake_only(names):
    """Just these clips, baked afresh into his animation file as it is (his model and skin untouched)."""
    global SHIFT
    m = build()
    pts = world_points(m)
    m.shift(-pts[:, 1].min())
    SHIFT = np.array([0.0, -pts[:, 1].min(), 0.0])
    with open(GEO) as f:
        bones = json.load(f)['minecraft:geometry'][0]['bones']
    with open(ANIMS) as f:
        data = json.load(f)
    for name in names:
        fn, length, loop = CLIPS[name]
        data['animations']['animation.king_ghidorah.' + name] = bake(fn, length, loop, bones, POST.get(name), SLOW.get(name, FPS),
                                                                     name not in NOT_PLANTED)
        if name in AIR_MOVES:
            data['animations']['animation.king_ghidorah.%s_air' % name] = in_the_air(data['animations'], name)
    with open(ANIMS, 'w') as f:
        json.dump(data, f, separators=(',', ':'))
        f.write('\n')
    # (G-Ghidorah's file has all of King Ghidorah's clips in it: the same ones there)
    with open(G_ANIMS) as f:
        g = json.load(f)
    for name in names:
        for clip in ('animation.king_ghidorah.' + name, 'animation.king_ghidorah.%s_air' % name):
            if clip in data['animations'] and clip in g['animations']:
                g['animations'][clip] = data['animations'][clip]
    with open(G_ANIMS, 'w') as f:
        json.dump(g, f, separators=(',', ':'))
        f.write('\n')
    print('baked', ', '.join(names))


def previews(out):
    """Pictures of him: idle from the front, side, behind and three-quarters, then each animation in six frames."""
    os.makedirs(out, exist_ok=True)

    def cam(eye, target, fov=55):
        return {'eye': (-eye[0], eye[1], eye[2]), 'target': (-target[0], target[1], target[2]), 'fov': fov}

    def pose(name, t):
        return rp.animation_pose(ANIMS, 'animation.king_ghidorah.' + name, t)

    tmp = os.path.join(out, '_frame.png')
    views = [((0, 70, -190), (0, 55, 10)), ((-190, 70, 10), (0, 55, 10)), ((0, 90, 200), (0, 50, 20)),
             ((120, 85, -130), (0, 55, 5))]
    frames = []
    for eye, target in views:
        rp.render(GEO, TEXTURE, tmp, size=520, pose=pose('idle', 0.0), camera=cam(eye, target))
        frames.append(Image.open(tmp).copy())
    sheet(frames, os.path.join(out, 'king_ghidorah_all_round.png'))
    for name, (_, length, _) in CLIPS.items():
        frames = []
        for k in range(6):
            rp.render(GEO, TEXTURE, tmp, size=420, pose=pose(name, length * k / 6), camera=cam((130, 85, -125), (0, 58, 5), 60))
            frames.append(Image.open(tmp).copy())
        sheet(frames, os.path.join(out, 'king_ghidorah_%s.png' % name))
    os.remove(tmp)


def sheet(frames, path):
    w = sum(f.width for f in frames)
    out = Image.new('RGB', (w, max(f.height for f in frames)))
    x = 0
    for f in frames:
        out.paste(f, (x, 0))
        x += f.width
    out.save(path)
    print('wrote', path)


if __name__ == '__main__':
    if '--only' in sys.argv:                # (--only maul_c,knocked_back: a minute's work saved)
        bake_only(sys.argv[sys.argv.index('--only') + 1].split(','))
    else:
        main()
    if '--preview' in sys.argv:
        previews(sys.argv[sys.argv.index('--preview') + 1])
