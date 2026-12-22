#!/usr/bin/env python3
"""Ghidorah's transformation into King Ghidorah: one model holding both of them, and its 60-second animation.

When the wyvern Ghidorah dies and its ritual's lightning raises King Ghidorah (GhidorahEntity, ghidorahResurrectsAs
King Ghidorah), its corpse is drawn with this model (client.render.GhidorahTransformationRenderer) through the
ritual's minute, the server's clock saying where in it it is; at its end King Ghidorah stands where it lay, in the
very pose this ends in, and the corpse is gone.

The model is the wyvern's (tools/make_wyvern.py: every bone "w_" + its own name, drawn at King Ghidorah's scale, so the
same size it is) and King Ghidorah's (tools/make_ghidorah.py: his own bone names), on one texture sheet, with a few
bones of their own: the swellings on his shoulders his two new necks push out of (growth_r, growth_l) and his back
spikes each on a bone of its own (back_spike_N, out from his shoulders down his back) so they come up one by one.

How it goes (seconds; GhidorahEntity's transformationSeconds: after its collapse it lies
still 10 s, held there, and goes on from 10 s in):
  0-10   collapse and lightning: the wyvern's collapse and corpse (twitching at each strike: the renderer).
  10-18  stirring: its chest heaving, claws digging in, shoulders twitching, its back arching, its tail and fingers
         curling; a golden glow pulsing up through it (the renderer's).
  18-28  growing: his body inside the wyvern's (his bones fitted to its bones, smaller) grows through its hide in
         surges, chest and shoulders first, then hips, legs, neck; the wyvern's hide, riding on him, sheds piece by
         piece as his golden scales come through (flakes: the renderer's); its head becomes his middle head. He's one
         body throughout (world_at): each part grows out of the one it hangs from, at its joint, and nothing's ever
         drawn apart from him (loose_pieces checks it).
  28-40  two more heads: his left shoulder swells, a neck pushes out of it and lengthens, curling down under its own
         weight, its head small, then growing, horns and jaw; it lifts itself and shakes and snaps; his right one the
         same 1.8 s behind, at its own angles; his middle neck arching back over them at each surge.
  38-45  its tail splits: two tails inside it, thickening and drawing apart, each swinging out to its side.
  43-52  spikes come up along his back, shoulders first; his wings grow out of the wyvern's, lengthening, unfolding,
         trembling, rising.
  52-60  he wakes: feet planted, legs straightening, hips up, chest off the ground; middle head up, then left, then
         right; wings spreading; chest swelling; middle, left, right heads roaring; and at the end exactly his idle
         pose at its start, which is where King Ghidorah takes over.

Writes geo/entity/ghidorah_transformation.geo.json, textures/entity/ghidorah_transformation.png (and _glow.png: the
glow that pulses through him), animations/entity/ghidorah_transformation.animation.json (animation
"animation.ghidorah_transformation.transform", 60 s, 10 frames a second, each channel's keys thinned to those it
needs) and transformation/ghidorah_transformation_hidden.json (when each bone's own cubes aren't drawn: the wyvern's
shed, his not yet come).

    python3 tools/make_transformation.py [--preview DIR]
"""
import json
import math
import os
import re
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp     # noqa: E402
import make_ghidorah as mg      # noqa: E402
K_WEBS = mg.WEBS                # (his own: make_wyvern swaps its in to solve its)
import make_wyvern as mw        # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'godzillaminusone')
W_GEO = os.path.join(ASSETS, 'geo', 'entity', 'ghidorah.geo.json')
K_GEO = os.path.join(ASSETS, 'geo', 'entity', 'king_ghidorah.geo.json')
W_TEX = os.path.join(ASSETS, 'textures', 'entity', 'ghidorah.png')
K_TEX = os.path.join(ASSETS, 'textures', 'entity', 'king_ghidorah.png')
GEO = os.path.join(ASSETS, 'geo', 'entity', 'ghidorah_transformation.geo.json')
TEXTURE = os.path.join(ASSETS, 'textures', 'entity', 'ghidorah_transformation.png')
GLOW = os.path.join(ASSETS, 'textures', 'entity', 'ghidorah_transformation_glow.png')
ANIMS = os.path.join(ASSETS, 'animations', 'entity', 'ghidorah_transformation.animation.json')
HIDDEN = os.path.join(ASSETS, 'transformation', 'ghidorah_transformation_hidden.json')
CLIP = 'animation.ghidorah_transformation.transform'

LENGTH = 60.0
FPS = 10
# Blocks per model unit, each (GhidorahEntity.RENDER_SCALE; KingGhidorahEntity.RENDER_SCALE: as tall as Minus Zero,
# 1.5 x Godzilla Minus One's 92.7 x 7.83 / 16 blocks, over his 105.5-unit model) and the wyvern's units in his.
W_SCALE = 7.4808
K_SCALE = 92.7 * 7.83 / 16.0 * 1.5 * 16.0 / 105.5
KW = W_SCALE / K_SCALE
W = 'w_'


def wname(name):
    return W + name


# ---------------------------------------------------------------- the model
def load_bones(path):
    data = json.load(open(path))['minecraft:geometry'][0]
    return data['bones'], data['description']


def scaled_cube(c, k):
    c = json.loads(json.dumps(c))
    c['origin'] = [v * k for v in c['origin']]
    c['size'] = [v * k for v in c['size']]
    if 'pivot' in c:
        c['pivot'] = [v * k for v in c['pivot']]
    if 'inflate' in c:
        c['inflate'] = c['inflate'] * k
    return c


def shifted_uv(c, dv):
    c = json.loads(json.dumps(c))
    uv = c.get('uv')
    if isinstance(uv, dict):
        for face in uv.values():
            face['uv'] = [face['uv'][0], face['uv'][1] + dv]
    elif isinstance(uv, list):
        c['uv'] = [uv[0], uv[1] + dv]
    return c


# his back spikes, each on a bone of its own (the order they come up in: from his shoulders down his back)
SPIKE_ORDER = []


def build_geo():
    w_bones, w_desc = load_bones(W_GEO)
    k_bones, k_desc = load_bones(K_GEO)
    tw = max(w_desc['texture_width'], k_desc['texture_width'])
    dv = w_desc['texture_height']
    th = dv + k_desc['texture_height']
    bones = []
    for b in w_bones:
        if b['name'].startswith('meteor'):
            continue
        nb = {'name': wname(b['name']), 'pivot': [v * KW for v in b.get('pivot', [0, 0, 0])]}
        if b.get('parent'):
            nb['parent'] = wname(b['parent'])
        if b.get('rotation'):
            nb['rotation'] = b['rotation']
        if b.get('cubes'):
            nb['cubes'] = [scaled_cube(c, KW) for c in b['cubes']]
        bones.append(nb)
    k_by = {b['name']: b for b in k_bones}
    for b in k_bones:
        nb = {k: v for k, v in b.items() if k != 'cubes'}
        cubes = [shifted_uv(c, dv) for c in b.get('cubes', [])]
        if b['name'] == 'back_spikes':
            # one bone a spike, pivoting where it sits on his back
            order = sorted(range(len(cubes)), key=lambda i: (cubes[i]['pivot'][2], abs(cubes[i]['pivot'][0])))
            nb['cubes'] = []
            bones.append(nb)
            for n, i in enumerate(order):
                c = cubes[i]
                name = 'back_spike_%d' % (n + 1)
                SPIKE_ORDER.append(name)
                bones.append({'name': name, 'parent': 'back_spikes', 'pivot': list(c['pivot']), 'cubes': [c]})
            continue
        if cubes:
            nb['cubes'] = cubes
        bones.append(nb)
    # the swellings his new necks push out of: a rounded mass of his own scales on each shoulder (cubes of his chest's,
    # laid round each neck's root)
    chest = [shifted_uv(c, dv) for c in k_by['chest']['cubes']]
    src = max(chest, key=lambda c: c['size'][0] * c['size'][1] * c['size'][2])
    for side in ('r', 'l'):
        at = np.array(k_by['neck_%s_1' % side]['pivot'], float)
        cubes = []
        for (dx, dy, dz, sx, sy, sz) in [(0, 0, 0, 9, 8, 9), (0, 2.5, -1.0, 7, 7, 7), (0, 4.5, -2.0, 5, 5, 5),
                                         (1.5, -1.5, 1.0, 8, 6, 8)]:
            sgn = 1.0 if side == 'l' else -1.0
            centre = at + np.array([dx * sgn, dy, dz])
            c = json.loads(json.dumps(src))
            c['origin'] = list(centre - np.array([sx, sy, sz]) / 2)
            c['size'] = [sx, sy, sz]
            c['pivot'] = list(centre)
            c['rotation'] = [10.0, 0.0, 20.0 * sgn]
            c.pop('inflate', None)
            cubes.append(c)
        bones.append({'name': 'growth_' + side, 'parent': 'chest', 'pivot': list(at), 'cubes': cubes})
    desc = {'identifier': 'geometry.ghidorah_transformation', 'texture_width': tw, 'texture_height': th,
            'visible_bounds_width': 24, 'visible_bounds_height': 14, 'visible_bounds_offset': [0, 5, 0]}
    return {'format_version': '1.12.0', 'minecraft:geometry': [{'description': desc, 'bones': bones}]}, dv


def build_texture(dv):
    wt = Image.open(W_TEX).convert('RGBA')
    kt = Image.open(K_TEX).convert('RGBA')
    sheet = Image.new('RGBA', (max(wt.width, kt.width), dv + kt.height), (0, 0, 0, 0))
    sheet.paste(wt, (0, 0))
    sheet.paste(kt, (0, dv))
    return sheet


# ---------------------------------------------------------------- matrices (render_preview's space: x negated)
def rp_pivot(b):
    px, py, pz = b.get('pivot', [0, 0, 0])
    return np.array([-px, py, pz], float)


def local_matrix(b, ch):
    """A bone's matrix in its parent's, from its channels (as GeckoLib draws it)."""
    rx, ry, rz = b.get('rotation', [0, 0, 0])
    ax, ay, az = ch.get('rotation', [0, 0, 0])
    tx, ty, tz = ch.get('position', [0, 0, 0])
    s = ch.get('scale', [1, 1, 1])
    R = rp.rot_matrix(math.radians(-(rx + ax)), math.radians(-(ry + ay)), math.radians(rz + az))
    piv = rp_pivot(b)
    return rp.affine(t=np.array([-tx, ty, tz])) @ rp.affine(t=piv) @ rp.affine(R=R) @ np.diag([s[0], s[1], s[2], 1.0]) \
        @ rp.affine(t=-piv)


def euler_of(R):
    """(a, b, c) radians with R = Rz(c) Ry(b) Rx(a)."""
    b = math.asin(max(-1.0, min(1.0, -R[2, 0])))
    if abs(R[2, 0]) < 0.999999:
        a = math.atan2(R[2, 1], R[2, 2])
        c = math.atan2(R[1, 0], R[0, 0])
    else:
        a = math.atan2(-R[1, 2], R[1, 1])
        c = 0.0
    return a, b, c


def near(v, ref):
    return v + 2 * math.pi * round((ref - v) / (2 * math.pi))


def channels_of(b, M, prev=None):
    """The channels that draw a bone with matrix M in its parent's (a turn, then a scale along the bone's own axes, then
    a shift: the turn by polar decomposition, so a matrix a little off that is drawn as nearly as can be); its turn's
    angles the nearer of their two equivalents to `prev`'s, and each within a half turn of it."""
    L = M[:3, :3]
    U, sv, Vt = np.linalg.svd(L)
    R = U @ Vt
    if np.linalg.det(R) < 0:
        U[:, -1] *= -1
        R = U @ Vt
    S = np.diag(R.T @ L)
    a, bb, c = euler_of(R)
    cands = [(a, bb, c), (a + math.pi, math.pi - bb, c + math.pi)]
    rx0, ry0, rz0 = b.get('rotation', [0, 0, 0])
    if prev is not None:
        pa, pb, pc = (math.radians(-(rx0 + prev[0])), math.radians(-(ry0 + prev[1])), math.radians(rz0 + prev[2]))
        cands = [(near(x, pa), near(y, pb), near(z, pc)) for x, y, z in cands]
        a, bb, c = min(cands, key=lambda e: abs(e[0] - pa) + abs(e[1] - pb) + abs(e[2] - pc))
    rot = [-math.degrees(a) - rx0, -math.degrees(bb) - ry0, math.degrees(c) - rz0]
    piv = rp_pivot(b)
    t = M[:3, 3] - piv + L @ piv
    return {'rotation': rot, 'position': [-t[0], t[1], t[2]], 'scale': [float(x) for x in S]}


def similarity(R, s, t):
    M = np.eye(4)
    M[:3, :3] = R * s
    M[:3, 3] = t
    return M


def split(M):
    """A matrix's turn (the nearest: polar), size (its volume's cube root) and shift."""
    L = M[:3, :3]
    U, _, Vt = np.linalg.svd(L)
    R = U @ Vt
    if np.linalg.det(R) < 0:
        U[:, -1] *= -1
        R = U @ Vt
    return R, np.cbrt(abs(np.linalg.det(L))), M[:3, 3]


def quat(R):
    return mg_quat(R)


def mg_quat(R):
    w = math.sqrt(max(0.0, 1.0 + R[0, 0] + R[1, 1] + R[2, 2])) / 2
    x = math.copysign(math.sqrt(max(0.0, 1.0 + R[0, 0] - R[1, 1] - R[2, 2])) / 2, R[2, 1] - R[1, 2])
    y = math.copysign(math.sqrt(max(0.0, 1.0 - R[0, 0] + R[1, 1] - R[2, 2])) / 2, R[0, 2] - R[2, 0])
    z = math.copysign(math.sqrt(max(0.0, 1.0 - R[0, 0] - R[1, 1] + R[2, 2])) / 2, R[1, 0] - R[0, 1])
    q = np.array([w, x, y, z])
    return q / np.linalg.norm(q)


def rot_of_quat(q):
    w, x, y, z = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                     [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def slerp(qa, qb, f):
    d = float(np.dot(qa, qb))
    if d < 0:
        qb, d = -qb, -d
    if d > 0.9995:
        q = qa + (qb - qa) * f
        return q / np.linalg.norm(q)
    th = math.acos(d)
    return (math.sin((1 - f) * th) * qa + math.sin(f * th) * qb) / math.sin(th)


def blend(Ma, Mb, f):
    """Between two similarities: f = 0 Ma, 1 Mb (the turn by slerp, the scale geometrically, the shift straight)."""
    Ra, sa, ta = split(Ma)
    Rb, sb, tb = split(Mb)
    R = rot_of_quat(slerp(mg_quat(Ra), mg_quat(Rb), f))
    return similarity(R, sa * (sb / sa) ** f, ta + (tb - ta) * f)


def turn_between(u, v):
    """The least turn taking direction u to v."""
    u = u / np.linalg.norm(u)
    v = v / np.linalg.norm(v)
    axis = np.cross(u, v)
    s = np.linalg.norm(axis)
    c = float(np.dot(u, v))
    if s < 1e-9:
        return np.eye(3)
    axis /= s
    K = np.array([[0, -axis[2], axis[1]], [axis[2], 0, -axis[0]], [-axis[1], axis[0], 0]])
    return np.eye(3) + K * s + K @ K * (1 - c)


def resized(M, piv, size):
    """M, its size made `size` about the bone's own pivot (which stays where M puts it)."""
    R, _, _ = split(M)
    at = (M @ np.r_[piv, 1.0])[:3]
    out = np.eye(4)
    out[:3, :3] = R * size
    out[:3, 3] = at - (R * size) @ piv
    return out


def about(piv, M3):
    return rp.affine(t=piv) @ rp.affine(R=M3) @ rp.affine(t=-piv)


def scale_about(piv, s):
    return rp.affine(t=piv) @ np.diag([s, s, s, 1.0]) @ rp.affine(t=-piv)


# ---------------------------------------------------------------- his bones on the wyvern's
SIDES = ('r', 'l')
MAP = {'root': 'root', 'pelvis': 'pelvis', 'torso': 'belly', 'chest': 'chest', 'head_c': 'head', 'jaw_c': 'jaw',
       'mouth_c': 'mouth'}
CHILD = {'head_c': 'mouth_c'}
for _i in range(1, 9):
    MAP['neck_c_%d' % _i] = 'neck_%d' % _i
    CHILD['neck_c_%d' % _i] = 'neck_c_%d' % (_i + 1) if _i < 8 else 'head_c'
for _s in SIDES:
    for _n in ('wing_shoulder', 'wing_upper', 'wing_fore', 'wing_hand', 'wing_claw', 'wing_finger1', 'wing_finger2',
               'wing_finger3', 'wing_tip1', 'wing_tip2', 'wing_tip3', 'wing_elbow', 'wing_flank', 'leg_thigh', 'leg_shin',
               'leg_foot', 'leg_toes'):
        MAP['%s_%s' % (_n, _s)] = '%s_%s' % (_n, _s)
    CHILD.update({'wing_shoulder_' + _s: 'wing_fore_' + _s, 'wing_upper_' + _s: 'wing_fore_' + _s,
                  'wing_fore_' + _s: 'wing_hand_' + _s, 'wing_hand_' + _s: 'wing_tip1_' + _s,
                  'wing_finger1_' + _s: 'wing_tip1_' + _s, 'wing_finger2_' + _s: 'wing_tip2_' + _s,
                  'wing_finger3_' + _s: 'wing_tip3_' + _s, 'leg_thigh_' + _s: 'leg_shin_' + _s,
                  'leg_shin_' + _s: 'leg_foot_' + _s, 'leg_foot_' + _s: 'leg_toes_' + _s})
    # (his two tails both in its one: each of his ten segments on one of its first ten, his tip on its eleventh)
    for _i in range(1, 11):
        MAP['tail_%s_%d' % (_s, _i)] = 'tail_%d' % _i
        CHILD['tail_%s_%d' % (_s, _i)] = 'tail_%s_%d' % (_s, _i + 1) if _i < 10 else 'tail_%s_tip' % _s
    MAP['tail_%s_tip' % _s] = 'tail_11'
# How much of the room inside the wyvern's part each of his fitted parts takes (his cubes, turned its way, against its
# cubes, across each way: the narrowest); and never longer than its segment
MARGIN = 0.9
# (his wings' sheets kept off the wyvern's, so the two never lie in one plane: units, along the wing's own z)
WING_OFF = 1.2
# (his two tails, inside its one, kept a little apart: units)
TAIL_OFF = 0.9


def group(name):
    if name.startswith(('neck_', 'growth')):
        return 'neck'
    if name.startswith(('head_', 'jaw_', 'mouth_')):
        return 'head'
    if name.startswith('wing_'):
        return 'wing'
    if name.startswith('leg_'):
        return 'leg'
    if name.startswith('tail_'):
        return 'tail'
    return 'body'


class Rig:
    """The combined model's bones, and how his are fitted on the wyvern's (each of his mapped bones: the turn taking
    its own segment's way to the wyvern's, and the size of the wyvern's segment against his)."""

    def __init__(self, geo):
        self.bones = geo['minecraft:geometry'][0]['bones']
        self.by = {b['name']: b for b in self.bones}
        self.order = [b['name'] for b in self.bones]        # (parents first: as built)
        self.k_names = [n for n in self.order if not n.startswith(W)]
        self.w_names = [n for n in self.order if n.startswith(W)]
        lie_at(self)
        self.fit = {}
        # the body: his upright trunk (hips to chest) laid along its level one
        dk = rp_pivot(self.by['chest']) - rp_pivot(self.by['pelvis'])
        dw = rp_pivot(self.by[wname('chest')]) - rp_pivot(self.by[wname('pelvis')])
        Qb = turn_between(dk, dw)
        for k, w in MAP.items():
            kb, wb = self.by[k], self.by[wname(w)]
            pk, pw = rp_pivot(kb), rp_pivot(wb)
            Q, length = Qb, None
            child = CHILD.get(k)
            if child is not None and MAP.get(child) is not None:
                ek = rp_pivot(self.by[child]) - pk
                ew = rp_pivot(self.by[wname(MAP[child])]) - pw
                if np.linalg.norm(ek) > 1e-6 and np.linalg.norm(ew) > 1e-6:
                    Q = turn_between(ek, ew)
                    length = np.linalg.norm(ew) / np.linalg.norm(ek)
            self.fit[k] = (Q, self.room(kb, wb, Q, pk, length))
        # bones with no cubes of their own: their parents' size (only where they are matters)
        for k in MAP:
            if self.fit[k][1] is None:
                p = self.by[k].get('parent')
                while p is not None and (p not in self.fit or self.fit[p][1] is None):
                    p = self.by[p].get('parent')
                self.fit[k] = (self.fit[k][0], self.fit[p][1] if p is not None else 0.5)

    @staticmethod
    def corners(b):
        pts = []
        for c in b.get('cubes', []):
            o = np.array(c['origin'], float)
            sz = np.array(c['size'], float)
            for dx in (0, 1):
                for dy in (0, 1):
                    for dz in (0, 1):
                        x, y, z = o + sz * (dx, dy, dz)
                        pts.append((-x, y, z))
        return np.array(pts)

    def room(self, kb, wb, Q, pk, length):
        """How much smaller his bone must be to lie inside the wyvern's (its cubes' extents, his turned its way)."""
        kp, wp = self.corners(kb), self.corners(wb)
        if len(kp) == 0 or len(wp) == 0:
            return None
        kq = (kp - pk) @ Q.T
        ke = kq.max(0) - kq.min(0)
        we = wp.max(0) - wp.min(0)
        c = min(we[i] / ke[i] for i in range(3) if ke[i] > 0.5)
        if length is not None:
            c = min(c, length)
        return c * MARGIN

    def fk(self, locals_, names=None):
        """World matrices of the given bones (all) from their channels."""
        mats = {}
        for n in (names or self.order):
            b = self.by[n]
            M = local_matrix(b, locals_.get(n, {}))
            p = b.get('parent')
            mats[n] = (mats[p] @ M) if p else M
        return mats

    def fitted(self, k, w_world, off=None, scale=None):
        """His bone k's matrix fitted on the wyvern's (its world matrix as posed); at his own size if scale is 1."""
        Q, c = self.fit[k]
        if scale is not None:
            c = scale
        pk = rp_pivot(self.by[k])
        pw = rp_pivot(self.by[wname(MAP[k])])
        M = w_world[wname(MAP[k])] @ rp.affine(t=pw)
        if off is not None:
            M = M @ rp.affine(t=off)
        return M @ rp.affine(R=Q) @ np.diag([c, c, c, 1.0]) @ rp.affine(t=-pk)


def prefixed(pose, k=KW):
    """A wyvern pose (make_wyvern's: its own bone names, its units) for the combined model."""
    out = {}
    for b, ch in pose.items():
        if b.startswith('meteor'):
            continue
        c = {}
        for name, v in ch.items():
            c[name] = [x * k for x in v] if name == 'position' else list(v)
        out[wname(b)] = c
    return out


# ---------------------------------------------------------------- the minute, second by second
smooth = mg.smooth
window = mg.window
TAU = 2 * math.pi
# The ritual's strikes (seconds after it died: GhidorahEntity.TRANSFORMATION_STRIKES), each one a growth's start
STRIKES = [1.5, 10.0, 14.0, 20.0, 28.0, 30.0, 38.0, 43.0, 48.0, 60.0]


def ramp(t, a, b):
    return smooth((t - a) / (b - a))


def surges(t, a, b, n=3, seed=0.0):
    """0 to 1 between a and b, in n uneven surges (each a quick push, then a hold): not a steady growth."""
    if t <= a:
        return 0.0
    if t >= b:
        return 1.0
    edges = [a]
    for i in range(1, n):
        edges.append(a + (b - a) * (i + 0.18 * math.sin(seed + 2.3 * i)) / n)
    edges.append(b)
    sizes = [1.0 + 0.35 * math.sin(seed * 1.7 + i * 1.9) for i in range(n)]
    total = sum(sizes)
    done = 0.0
    for i in range(n):
        lo, hi = edges[i], edges[i + 1]
        if t < hi:
            push = smooth(min(1.0, (t - lo) / ((hi - lo) * 0.55)))   # (the push, then still till the next)
            return (done + sizes[i] * push) / total
        done += sizes[i]
    return 1.0


def jolt(t, at, rise=0.07, fall=0.55):
    """A strike's jolt through the muscles: up at once, dying away."""
    d = t - at
    if d < 0 or d > rise + fall * 4:
        return 0.0
    if d < rise:
        return smooth(d / rise)
    return math.exp(-(d - rise) / fall) * (1.0 + 0.25 * math.sin(TAU * 7.0 * (d - rise)))


def jolts(t):
    """Each strike's jolt (its number, how strong now), the ones still going."""
    out = []
    for k, s in enumerate(STRIKES):
        j = jolt(t, s)
        if j > 1e-3:
            out.append((k, j))
    return out


def noise(t, seed, rate=1.0):
    """Smooth unrepeating wobble, -1 to 1."""
    return (math.sin(TAU * rate * 0.37 * t + seed) * 0.5 + math.sin(TAU * rate * 0.83 * t + seed * 2.1) * 0.3
            + math.sin(TAU * rate * 1.91 * t + seed * 3.7) * 0.2)


# ---- the wyvern
def wyvern(t):
    """The wyvern's own pose (its bones, its units): its collapse; lying dead, jerking at each strike; stirring; its
    tail thrashing as it splits."""
    p = mw.collapse(t) if t < mw.COLLAPSE_LEN else mw.corpse(t)
    # its eyes dark, its body still: but each strike jerks it (no two alike)
    for k, j in jolts(t):
        if t > 47.0:
            break
        v = [(1.0, 0.4, -0.6), (-0.7, 1.0, 0.5), (0.5, -0.8, 1.0), (-1.0, -0.5, -0.4)][k % 4]
        p.sym('wing_shoulder', -8 * j * v[0], 4 * j * v[1], 14 * j)           # its shoulders clench, wings jump
        p.sym('wing_fore', 0, 0, -10 * j * v[2])
        n = j * (1.0 - 0.7 * ramp(t, 22.0, 27.0))       # (less as his longer neck grows along it: he's not whipped about)
        for i in range(1, 9):
            p.rot('neck_%d' % i, -3.0 * n * v[0], 2.5 * n * v[1], 0)         # its neck tightens
        p.rot('head', -6 * n, 14 * n * v[1], 8 * n * v[2])                   # its head jerks aside
        p.rot('chest', -7 * j)                                                # its chest arches up
        p.rot('belly', -4 * j)
        for f in ('wing_finger1', 'wing_finger2', 'wing_finger3'):
            p.sym(f, 0, 0, -9 * j)                                            # its claws curl
        p.sym('leg_toes', 25 * j)
        for i in range(1, 13):
            p.rot('tail_%d' % i, 0, 6 * j * v[2] * math.sin(i * 0.7 + k), 0)
    # stirring, from 10 s: breathing again, unevenly; claws digging in; shoulders twitching; its back arching; its tail
    # and fingers moving of themselves
    stir = ramp(t, 10.0, 14.0) * (1.0 - ramp(t, 44.0, 47.0))
    if stir > 0:
        rate = 0.35 + 0.5 * ramp(t, 10.0, 18.0)
        b = math.sin(TAU * rate * t + 0.6 * math.sin(TAU * 0.13 * t))
        p.add('chest', 'scale', [1 + 0.03 * b * stir, 1 + 0.02 * b * stir, 1 + 0.025 * b * stir])
        p.add('belly', 'scale', [1 + 0.02 * b * stir, 1 + 0.015 * b * stir, 1 + 0.02 * b * stir])
        arch = ramp(t, 12.0, 18.0) * stir
        p.rot('chest', -6 * arch - 2 * b * stir)
        p.rot('belly', -4 * arch)
        dig = ramp(t, 11.0, 15.0) * stir
        for f in ('wing_finger1', 'wing_finger2', 'wing_finger3'):
            p.sym(f, 0, 0, -14 * dig)
        p.sym('wing_claw', 0, 0, -18 * dig)
        p.sym('leg_toes', 30 * dig + 6 * noise(t, 2.0, 1.5) * stir)
        p.sym('leg_shin', 3 * noise(t, 5.0, 1.2) * stir)
        for s, seed in (('r', 1.0), ('l', 4.0)):
            tw = max(0.0, noise(t, seed, 2.2)) ** 3 * stir
            p.rot('wing_shoulder_' + s, -6 * tw, 0, (12 if s == 'r' else -12) * tw)
        for i in range(1, 13):
            p.rot('tail_%d' % i, 2 * noise(t - i * 0.12, 3.0, 0.8) * stir, 3 * noise(t - i * 0.1, 7.0, 0.7) * stir, 0)
    # its tail thrashing as it splits (38-42 s)
    thrash = window(t, 37.6, 38.4, 41.0, 43.0)
    if thrash > 0:
        for i in range(1, 13):
            ph = TAU * 1.6 * t - i * 0.55
            p.rot('tail_%d' % i, 3 * thrash * math.sin(ph * 0.7), 14 * thrash * math.sin(ph), 0)
    return p


# ---- King Ghidorah
def blend_poses(a, b, f):
    """Two poses' channels mixed (f = 0: a, 1: b)."""
    out = mg.Pose()
    for bone in set(a) | set(b):
        for ch in set(a.get(bone, {})) | set(b.get(bone, {})):
            rest = [1.0, 1.0, 1.0] if ch == 'scale' else [0.0, 0.0, 0.0]
            va = a.get(bone, {}).get(ch, rest)
            vb = b.get(bone, {}).get(ch, rest)
            out.setdefault(bone, {})[ch] = [x + (y - x) * f for x, y in zip(va, vb)]
    return out


# his body lying: pitched down onto his chest this far (degrees; his death's end is 34), his hips where the wyvern's
# are, his belly on the ground (LIE_AT: worked out by lie_at)
LIE_PITCH = 16.0
LIE_SINK = -1.0
LIE_AT = None


def lie_at(rig):
    """Where his root goes lying (its position channel): his hips over the wyvern's, the lowest of his body and legs
    LIE_SINK units from the ground."""
    global LIE_AT
    LIE_AT = np.zeros(3)
    wmats = rig.fk(prefixed(mw.corpse(0.0)), rig.w_names)
    kmats = rig.fk(lying(), rig.k_names)
    w_hips = (wmats[wname('pelvis')] @ np.r_[rp_pivot(rig.by[wname('pelvis')]), 1.0])[:3]
    k_hips = (kmats['pelvis'] @ np.r_[rp_pivot(rig.by['pelvis']), 1.0])[:3]
    low = min(((kmats[n] @ np.c_[c, np.ones(len(c))].T).T[:, 1]).min()
              for n in rig.k_names if group(n) in ('body', 'leg') and not n.startswith('back_spike')
              for c in [rig.corners(rig.by[n])] if len(c))
    # (channels: x negated against the model's space)
    LIE_AT = np.array([-(w_hips[0] - k_hips[0]), LIE_SINK - low, w_hips[2] - k_hips[2]])


def lying():
    """Lying where the wyvern lay, on his chest and belly (his death's end, less steeply), his heads down."""
    p = mg.death(mg.DEATH_LEN)
    p['root'] = {'rotation': [LIE_PITCH, 0.0, 0.0], 'position': list(LIE_AT) if LIE_AT is not None else [0.0, 0.0, 0.0]}
    return p


# his middle neck lying along the ground (each segment's pitch: its neck laid as the wyvern's dead one), then arching
LIE_NECK = [16, 14, 10, 8, 6, 4, 3, 2]
ARCH_NECK = [-14, -10, -6, -2, 2, 6, 8, 8]


def middle_neck(p, t):
    """His middle neck and head: down along the ground, jerking up at each surge (28-40 s, the others growing), up
    over them, his jaw open in pain."""
    lift = ramp(t, 31.0, 40.0)
    surge = sum(jolt(t, s, 0.25, 0.9) for s in (28.0, 30.0, 33.5, 36.0, 38.0)) * (1.0 - ramp(t, 44.0, 50.0))
    curl = [l * (1 - lift) + a * lift - 3.0 * surge for l, a in zip(LIE_NECK, ARCH_NECK)]
    mg.neck_curl(p, 'c', curl, yaw=-20 * (1 - lift), roll=-14 * (1 - lift))
    pain = window(t, 27.5, 29.0, 40.0, 43.0)
    mg.head_look(p, 'c', -10 * surge - 8 * lift, 6 * noise(t, 9.0, 0.6) * pain, -30 * (1 - lift),
                 jaw=(26 + 10 * noise(t, 1.5, 1.3)) * pain + 10 * surge)


SIDE_START = {'l': 28.0, 'r': 29.8}


def side_neck(p, h, t):
    """A new neck (h 'r' or 'l'), growing out of his shoulder: a swelling (2 s), a neck pushing out of it and
    lengthening (4 s: its segments one after another, curling down under their own weight, its head small), its head
    growing, horned, jawed (3 s: the neck lifting itself), then its head shaking, snapping, looking about (3 s).
    Each neck's own angles: his right one bends out first, then curls up."""
    t0 = SIDE_START[h]
    side = mg.SIDE[h]
    u = t - t0
    # its segments' sizes (each relative to the last: a uniform scale, the length and thickness together)
    sizes = []
    for i in range(mg.NECK_SEGS):
        sizes.append(0.02 + 0.98 * ramp(u, 1.6 + 0.42 * i, 4.0 + 0.55 * i))
    head = 0.02 + 0.98 * (0.25 * ramp(u, 3.8, 5.0) + 0.75 * ramp(u, 6.0, 9.0))
    prev = 1.0
    for i, s in enumerate(sizes):
        p.add('neck_%s_%d' % (h, i + 1), 'scale', [s / prev] * 3)
        prev = s
    p.add('head_' + h, 'scale', [head / prev] * 3)
    # its shape: drooping as it comes out, then lifting itself
    droop = ramp(u, 2.0, 5.0) * (1.0 - ramp(u, 6.5, 9.0))
    up = ramp(u, 6.5, 9.5)
    out = (1.0 if h == 'r' else 0.45) * ramp(u, 1.5, 4.0) * (1.0 - 0.6 * up)
    curl = [12 * droop - 6 * up, 10 * droop - 4 * up, 9 * droop - 2 * up, 8 * droop, 8 * droop + 2 * up,
            6 * droop + 4 * up, 4 * droop + 5 * up, 2 * droop + 4 * up]
    mg.neck_curl(p, h, curl, yaw=side * (34 * out + 10 * up), roll=side * 12 * out)
    # its head: a lump at first, horns and jaw coming as it grows; shaking itself, snapping, looking about
    shake = window(u, 8.8, 9.2, 10.6, 11.2)
    look = ramp(u, 10.6, 12.0)
    snap = max(0.0, math.sin(TAU * 1.4 * (u - 9.0))) * window(u, 9.0, 9.4, 11.4, 12.0)
    mg.head_look(p, h, 24 * droop - 10 * up + 4 * shake * math.sin(TAU * 4.3 * u),
                 side * (16 * shake * math.sin(TAU * 3.1 * u + 0.5) + 22 * look * math.sin(TAU * 0.25 * (u - 10.6))),
                 side * 10 * shake * math.sin(TAU * 2.6 * u), jaw=34 * snap + 6 * ramp(u, 5.0, 8.0))


def swelling(p, h, t):
    """The swelling on his shoulder its neck pushes out of: up (2 s), then down into the neck as it thickens."""
    u = t - SIDE_START[h]
    s = 0.02 + 0.98 * ramp(u, 0.0, 2.0) * (1.0 - 0.7 * ramp(u, 4.0, 7.0))
    wob = 1.0 + 0.06 * math.sin(TAU * 1.3 * u) * window(u, 0.5, 1.0, 4.0, 6.0)
    p.add('growth_' + h, 'scale', [s * wob, s, s * wob])


def spikes(p, t):
    """His back spikes coming up, his shoulders first, down his back: each from nothing to its full height."""
    n = len(SPIKE_ORDER)
    for i, name in enumerate(SPIKE_ORDER):
        a = 43.0 + 6.0 * i / max(1, n - 1)
        s = 0.02 + 0.98 * ramp(t, a, a + 2.2)
        p.add(name, 'scale', [0.7 + 0.3 * s, s, 0.7 + 0.3 * s] if s < 1.0 else [1.0, 1.0, 1.0])


RISE = (52.0, 55.0)
NECKS_UP = {'c': (54.0, 55.4), 'l': (54.5, 55.9), 'r': (55.0, 56.4)}
FINAL_ROAR = {'c': 57.3, 'l': 57.7, 'r': 58.1}
SPREAD = (55.6, 57.2, 58.8, 59.8)


def standing(t):
    """His rising (52-60 s), whole: up on his legs; his heads up, his middle one first; his wings spreading; his chest
    swelling, his necks drawn back; his three roars; and at 60 s exactly his idle at its start."""
    p = mg.idle(0.0)
    neck_low = {h: 1.0 - ramp(t, *NECKS_UP[h]) for h in mg.HEADS}
    for h in mg.HEADS:
        lo = neck_low[h]
        mg.neck_curl(p, h, [10 * lo, 9 * lo, 8 * lo, 7 * lo, 6 * lo, 5 * lo, 4 * lo, 3 * lo],
                     yaw=mg.SIDE[h] * 20 * lo)
        mg.head_look(p, h, 14 * lo, 0, 0)
        # looking about as each comes up
        look = window(t, NECKS_UP[h][1] - 0.4, NECKS_UP[h][1] + 0.2, FINAL_ROAR[h] - 0.9, FINAL_ROAR[h] - 0.4)
        mg.head_look(p, h, 4 * look * math.sin(TAU * 0.7 * t + ord(h)), mg.SIDE[h] * 6 * look
                     + 18 * look * math.sin(TAU * 0.4 * t + ord(h) * 0.7), 0)
        mg.roar_head(p, h, t, FINAL_ROAR[h], hold=1.0)
    swell = window(t, 55.8, 56.8, 58.0, 59.6)
    p.add('chest', 'scale', [1 + 0.05 * swell, 1 + 0.03 * swell, 1 + 0.05 * swell])
    p.rot('chest', -5 * swell)
    p.rot('torso', -3 * swell)
    spread = window(t, *SPREAD)
    mg.blend_wings(p, [(mg.STANCE, -spread), (mg.SPREAD, spread)])
    p.sym('wing_shoulder', 0, 0, 4 * spread * math.sin(TAU * 2.0 * t))
    lash = window(t, 57.6, 58.0, 59.0, 59.9)
    sweep = window(t, 54.5, 55.5, 57.0, 58.0)
    for k, s in enumerate(mg.SIDES):
        sign = -1 if s == 'r' else 1        # (out to its own side)
        for i in range(mg.TAIL_SEGS):
            p.rot('tail_%s_%d' % (s, i + 1), 0, sign * (5 * sweep + 9 * lash * math.sin(TAU * 1.5 * t - i * 0.5 + k)), 0)
    return p


def king(t):
    """His own pose (his bones, his units): lying where the wyvern lay as he grows; his new necks; his tails apart; his
    spikes up, his wings out; then up on his feet, roaring, into his idle."""
    p = lying()
    # (his new necks' swellings and the necks themselves; his spikes)
    for h in ('l', 'r'):
        swelling(p, h, t)
        side_neck(p, h, t)
    middle_neck(p, t)
    spikes(p, t)
    # breathing, heaving, his body jerking at each strike once he's there
    b = math.sin(TAU * 0.5 * t) * ramp(t, 20.0, 26.0)
    p.add('chest', 'scale', [1 + 0.025 * b, 1 + 0.015 * b, 1 + 0.025 * b])
    for k, j in jolts(t):
        if t < 19.0:
            continue
        p.rot('chest', -6 * j)
        p.rot('torso', -3 * j)
        p.sym('wing_shoulder', 0, 0, 10 * j)
        p.sym('leg_toes', 20 * j)
    # his wings coming out of the wyvern's (43-52 s): unfolding, trembling, struggling, rising a little
    unfold = ramp(t, 44.0, 50.0)
    tremble = window(t, 45.0, 46.0, 50.5, 52.0)
    p.sym('wing_shoulder', 0, 0, 14 * unfold + 3 * tremble * math.sin(TAU * 5.3 * t))
    p.sym('wing_fore', 0, 0, 4 * tremble * math.sin(TAU * 4.1 * t + 1.0))
    p.sym('wing_hand', 0, 0, 3 * tremble * math.sin(TAU * 4.7 * t + 2.0))
    # his tails: apart, each out to its side, a wave running down it
    apart = ramp(t, 39.0, 45.0)
    for k, s in enumerate(mg.SIDES):
        sign = -1 if s == 'r' else 1        # (out to its own side)
        for i in range(mg.TAIL_SEGS):
            ph = TAU * 0.9 * t - i * 0.5 + k * 1.7
            p.rot('tail_%s_%d' % (s, i + 1), 0, sign * (10 * apart if i < 3 else 0)
                  + 8 * window(t, 39.0, 40.0, 46.0, 49.0) * math.sin(ph), 0)
    rise = ramp(t, *RISE)
    if t >= RISE[0] - 0.05:
        p = blend_poses(p, standing(t), rise)
    if t >= LENGTH:
        p = mg.idle(0.0)
    return p


# ---- how far each of his parts has grown out of the wyvern's (0: fitted inside it, 1: his own), and when each part's
# own cubes are drawn: his from when they come through its hide, its until they're shed
def weight(name, t):
    g = group(name)
    if g == 'body':
        a = {'chest': 18.0, 'torso': 19.0, 'root': 18.0, 'pelvis': 20.0}.get(name, 18.0)
        return surges(t, a, a + 7.0, 3, seed=len(name))
    if g == 'leg':
        k = ['leg_thigh', 'leg_shin', 'leg_foot', 'leg_toes'].index(name[:-2])
        return surges(t, 20.0 + 0.7 * k, 26.0 + 0.7 * k, 2, seed=k + 3.0)
    if name.startswith('neck_c_'):
        i = int(name[-1])
        return surges(t, 22.0 + 0.5 * i, 26.0 + 0.5 * i, 2, seed=i)
    if g == 'head':
        return surges(t, 24.5, 29.3, 3, seed=7.0)
    if g == 'tail':
        if name.endswith('tip'):
            return ramp(t, 43.5, 46.5)
        i = int(name.rsplit('_', 1)[1])
        return ramp(t, 38.5 + 0.45 * i, 41.0 + 0.5 * i)
    if g == 'wing':
        order = ['wing_shoulder', 'wing_upper', 'wing_elbow', 'wing_fore', 'wing_hand', 'wing_claw', 'wing_finger1',
                 'wing_finger2', 'wing_finger3', 'wing_tip1', 'wing_tip2', 'wing_tip3', 'wing_flank']
        base = name[:-2]
        k = {'wing_elbow': 2, 'wing_claw': 4, 'wing_tip1': 6, 'wing_tip2': 7, 'wing_tip3': 8, 'wing_flank': 0}.get(
            base, order.index(base) if base in order else 3)
        k = min(k, 6)
        return surges(t, 43.0 + 0.55 * k, 47.0 + 0.6 * k, 2, seed=k + 11.0)
    return 1.0


# his middle neck and head: grown along the wyvern's neck (its head in the wyvern's), and lifted off it once that's shed
ALONG = {'neck_c_%d' % i for i in range(1, 9)} | {'head_c', 'jaw_c', 'mouth_c'}


def released(name, t):
    """How far his middle neck (and head) has been lifted off the wyvern's: from its base up, 31-39 s."""
    i = int(name[-1]) if name.startswith('neck_c_') else 9
    return ramp(t, 31.0 + 0.45 * i, 35.0 + 0.45 * i)


def web_turns(name):
    """When a wing's membrane turns from the wyvern's to his: a panel at a time, out from its leading finger."""
    return 43.6 + 0.45 * (int(re.search(r'wing_web(\d)', name).group(1)) - 1)


def emerges(name):
    """When his part's own cubes are first drawn (seconds)."""
    g = group(name)
    if name.startswith('back_spike_'):
        i = SPIKE_ORDER.index(name)
        return 43.0 + 6.0 * i / max(1, len(SPIKE_ORDER) - 1) + 0.15
    if name.startswith('growth_'):
        return SIDE_START[name[-1]] + 0.15
    for h in ('r', 'l'):
        if name.startswith(('neck_%s_' % h, 'head_%s' % h, 'jaw_%s' % h, 'mouth_%s' % h)):
            u0 = SIDE_START[h]
            if name.startswith('neck_'):
                i = int(name[-1]) - 1
                return u0 + 1.6 + 0.42 * i + 0.25
            return u0 + 3.9
    if g == 'body' or name == 'back_spikes':
        return 18.0
    if g == 'leg':
        return 20.0
    if name.startswith('neck_c_'):
        return 21.5 + 0.3 * int(name[-1])
    if g == 'head':
        return 24.5
    if g == 'tail':
        return 37.5
    if g == 'wing':
        return web_turns(name) if 'wing_web' in name else 43.0
    return 18.0


def shed(name):
    """When the wyvern's part (its own name) is shed: its own cubes no longer drawn (seconds)."""
    if name in ('chest',):
        return 23.0
    if name in ('belly',):
        return 24.0
    if name in ('pelvis', 'root', 'back_spines'):
        return 25.0
    if name == 'hip_spines':
        return 26.0
    if name.startswith('leg_'):
        return {'leg_thigh': 26.0, 'leg_shin': 26.5, 'leg_foot': 27.0, 'leg_toes': 27.0}[name[:-2]]
    if name.startswith('neck_'):
        return 25.0 + 0.4 * int(name.split('_')[1])
    if name in ('head', 'jaw', 'mouth', 'jaw_tip'):
        return 29.5
    if name.startswith('tail_'):
        # (all of it before the two inside it are far apart: it's on both of them)
        if name == 'tail_tip':
            return 42.2
        return 39.6 + 0.2 * int(name.split('_')[1])
    if name.startswith('wing_'):
        base = name[:-2]
        if base.startswith('wing_web'):
            return web_turns(base) + 0.1
        return {'wing_shoulder': 46.0, 'wing_upper': 46.5, 'wing_fore': 47.0}.get(base, 47.5)
    return 30.0


def shrink(name, t):
    """The wyvern's part, shrinking into him as it's shed (its own cubes: what hangs off it as it was)."""
    h = shed(name[len(W):])
    return 1.0 - 0.4 * ramp(t, h - 2.0, h)


def hidden_spans(rig):
    """Each bone whose own cubes aren't drawn some of the time: [[from, to], ...] (seconds; to past LENGTH: on to the
    end)."""
    out = {}
    end = LENGTH + 1.0
    for n in rig.order:
        if n.startswith(W):
            out[n] = [[round(shed(n[len(W):]), 2), end]]
        else:
            spans = [[0.0, round(emerges(n), 2)]]
            if n.startswith('growth_'):
                spans.append([round(SIDE_START[n[-1]] + 9.5, 2), end])
            out[n] = spans
    return out


def offset(name):
    """His fitted part's shift off the wyvern's (its own frame): his wings out of its wings' plane, his two tails apart."""
    if group(name) == 'wing':
        return np.array([0.0, 0.0, WING_OFF])
    if group(name) == 'tail':
        return np.array([TAIL_OFF if '_r_' in name or name.endswith('_r_tip') else -TAIL_OFF, 0.0, 0.0])
    return None


def turning(name, t):
    """How far his part has turned from the way the wyvern's lay to its own (0 to 1): as it grows, but his middle neck
    and head, which lie along the ground as the wyvern's did till they're lifted (released)."""
    return released(name, t) if name in ALONG else weight(name, t)


def joint(M, piv):
    return (M @ np.r_[piv, 1.0])[:3]


def world_at(rig, t):
    """Every bone's matrix in the model at time t (seconds). One body throughout, never parts coming together: each of
    his parts hangs from its joint on the part it grows out of (that joint moving out from where the wyvern's was to
    his own as what it's on grows), growing and turning there; and the wyvern's parts, its hide, ride on his (each on
    the one inside it, its own size, at the same joint) till they're shed."""
    wmats = rig.fk(prefixed(wyvern(t)), rig.w_names)
    kp = king(t)
    world, his, grown = {}, {}, {}
    # his
    for n in rig.k_names:
        b = rig.by[n]
        parent = b.get('parent')
        nat = (his[parent] if parent else np.eye(4)) @ local_matrix(b, kp.get(n, {}))
        if n in MAP:
            w, turn = weight(n, t), turning(n, t)
            up = grown.get(parent, w)           # (how far grown what it hangs from is: where its joint is)
            grown[n] = w
            if min(w, turn, up) < 1.0:
                piv = rp_pivot(b)
                F = rig.fitted(n, wmats, offset(n))
                Rf, sf, _ = split(F)
                Rn, _, _ = split(nat)
                R = rot_of_quat(slerp(mg_quat(Rf), mg_quat(Rn), turn))
                if parent in MAP:
                    Fp = rig.fitted(parent, wmats, offset(parent))
                    was = joint(np.linalg.inv(Fp) @ F, piv)
                    now = joint(np.linalg.inv(his[parent]) @ nat, piv)
                    at = joint(his[parent], was + (now - was) * up)
                else:
                    f, g = joint(F, piv), joint(nat, piv)
                    at = f + (g - f) * w
                nat = np.eye(4)
                nat[:3, :3] = R * sf ** (1.0 - w)
                nat[:3, 3] = at - nat[:3, :3] @ piv
        his[n] = nat
    # the wyvern's, on his
    ride = {}
    for k, w in MAP.items():
        ride.setdefault(w, []).append(k)
    its = {}
    for n in rig.w_names:
        b = rig.by[n]
        parent = b.get('parent')
        ks = ride.get(n[len(W):])
        if ks:
            piv = rp_pivot(b)
            Rs, ats = [], []
            for k in ks:
                Q, _ = rig.fit[k]
                R, _, _ = split(his[k])
                Rs.append(mg_quat(R @ Q.T))
                off = offset(k)
                ats.append(joint(his[k], rp_pivot(rig.by[k])) - (R @ Q.T @ off if off is not None else 0.0))
            R = rot_of_quat(slerp(Rs[0], Rs[1], 0.5) if len(Rs) > 1 else Rs[0])
            Rw, _, _ = split(wmats[n])
            M = np.eye(4)
            M[:3, :3] = R @ Rw.T @ wmats[n][:3, :3]
            M[:3, 3] = np.mean(ats, axis=0) - M[:3, :3] @ piv
            its[n] = M
        else:
            its[n] = its[parent] @ np.linalg.inv(wmats[parent]) @ wmats[n] if parent else wmats[n]
        s = shrink(n, t)
        world[n] = its[n] @ scale_about(rp_pivot(b), s) if s < 1.0 else its[n]
    world.update(his)
    return world


def is_web(name):
    return 'wing_web' in name


def channels_at(rig, t, prev):
    """Every bone's channels at time t (but the membranes': WingWebs stretches them each frame)."""
    world = world_at(rig, t)
    out = {}
    for n in rig.order:
        if is_web(n):
            continue
        b = rig.by[n]
        parent = b.get('parent')
        L = np.linalg.inv(world[parent]) @ world[n] if parent else world[n]
        out[n] = channels_of(b, L, prev.get(n, {}).get('rotation'))
    return out


# ---- the membranes, as WingWebs stretches them (for the pictures)
PANELS = [('1', 'wing_tip1', 'wing_tip2'), ('2', 'wing_tip2', 'wing_tip3'), ('3', 'wing_tip3', 'wing_elbow'),
          ('4', 'wing_elbow', 'wing_flank'), ('5', 'wing_tip3', 'wing_flank')]


def stretch_webs(rig, chans):
    """WingWebs.solve, both sets of wings: their membranes' channels, from the bones' as posed."""
    mats = rig.fk(chans)
    for prefix in ('', W):
        for side in ('r', 'l'):
            for num, pa, pb in PANELS:
                outer = prefix + 'wing_web%s_%s' % (num, side)
                skin = prefix + 'wing_web%s_skin_%s' % (num, side)
                a = prefix + '%s_%s' % (pa, side)
                bb = prefix + '%s_%s' % (pb, side)
                if outer not in rig.by:
                    continue
                ob = rig.by[outer]
                frame = mats[ob['parent']]
                piv = rp_pivot(ob)
                pa_, pb_ = rp_pivot(rig.by[a]), rp_pivot(rig.by[bb])
                at = (frame @ np.r_[piv, 1.0])[:3]
                toA = (mats[a] @ np.r_[pa_, 1.0])[:3] - at
                toB = (mats[bb] @ np.r_[pb_, 1.0])[:3] - at
                back = np.linalg.inv(frame[:3, :3])
                toA, toB = back @ toA, back @ toB
                ax, ay = pa_[0] - piv[0], pa_[1] - piv[1]
                bx, by_ = pb_[0] - piv[0], pb_[1] - piv[1]
                det = ax * by_ - bx * ay
                lx = toA * (by_ / det) + toB * (-ay / det)
                ly = toA * (-bx / det) + toB * (ax / det)
                nrm = np.cross(lx, ly)
                nrm /= np.linalg.norm(nrm)
                u = lx / np.linalg.norm(lx)
                v = np.cross(nrm, u)
                m00, m01, m10, m11 = u @ lx, u @ ly, v @ lx, v @ ly
                e, f, g, h = (m00 + m11) / 2, (m00 - m11) / 2, (m10 + m01) / 2, (m10 - m01) / 2
                q, r = math.hypot(e, h), math.hypot(f, g)
                a1, a2 = math.atan2(g, f), math.atan2(h, e)
                theta, phi = (a2 - a1) / 2, (a2 + a1) / 2
                c0 = u * math.cos(phi) + v * math.sin(phi)
                c1 = -u * math.sin(phi) + v * math.cos(phi)
                ry = math.asin(max(-1.0, min(1.0, -c0[2])))
                if abs(c0[2]) < 0.99999:
                    rx, rz = math.atan2(c1[2], nrm[2]), math.atan2(c0[1], c0[0])
                else:
                    rx, rz = 0.0, math.atan2(-c1[0], c1[1])
                r0 = ob.get('rotation', [0, 0, 0])
                chans[outer] = {'rotation': [-math.degrees(rx) - r0[0], -math.degrees(ry) - r0[1], math.degrees(rz) - r0[2]],
                                'scale': [q + r, q - r, 1.0]}
                s0 = rig.by[skin].get('rotation', [0, 0, 0])
                chans[skin] = {'rotation': [-s0[0], -s0[1], math.degrees(theta) - s0[2]]}
                mats = rig.fk(chans)
    return chans


def hidden_at(spans, t):
    return tuple(n for n, ss in spans.items() if any(a <= t < b for a, b in ss))


PREVIEW_TIMES = [0, 10, 18, 22, 25, 28, 31, 34, 37, 40, 43, 45, 48, 52, 55, 58, 60]


def previews(out, times=PREVIEW_TIMES, size=420, fov=40):
    """Pictures of it at those times (seconds), from its left and from in front and above, on a sheet."""
    os.makedirs(out, exist_ok=True)
    geo, dv = build_geo()
    gp = os.path.join(out, 'transformation.geo.json')
    json.dump(geo, open(gp, 'w'))
    tp = os.path.join(out, 'transformation.png')
    build_texture(dv).save(tp)
    rig = Rig(geo)
    spans = hidden_spans(rig)
    cams = {'left': ((175.0, 60.0, 40.0), (0.0, 22.0, 0.0)), 'front': ((-60.0, 95.0, -150.0), (0.0, 22.0, 0.0))}
    frames = []
    prev = {}
    for t in times:
        ch = channels_at(rig, float(t), prev)
        prev = ch
        ch = stretch_webs(rig, dict(ch))
        row = []
        for name, (eye, target) in cams.items():
            path = os.path.join(out, 't%04.1f_%s.png' % (t, name))
            rp.render(gp, tp, path, size=size, pose=ch, hide=hidden_at(spans, float(t)),
                      camera={'eye': eye, 'target': target, 'fov': fov})
            row.append(path)
        frames.append((t, row))
    sheet = Image.new('RGB', (size * 2, size * len(frames)), (20, 20, 20))
    from PIL import ImageDraw
    d = ImageDraw.Draw(sheet)
    for k, (t, row) in enumerate(frames):
        for j, path in enumerate(row):
            sheet.paste(Image.open(path).convert('RGB'), (size * j, size * k))
        d.text((8, size * k + 6), '%.1f s' % t, fill=(255, 255, 255))
    sheet.save(os.path.join(out, 'sheet.png'))
    return os.path.join(out, 'sheet.png')


def loose_pieces(rig, t, spans, prev=None, gap=1.2):
    """What's drawn apart from him at time t: the bones of every piece of it but the largest (the cubes' faces, in boxes
    `gap` units a side, those touching joined). None, always."""
    from scipy import ndimage
    if not hasattr(rig, 'faces'):
        rig.faces = {}
        for b in rig.bones:
            pts = []
            for c in b.get('cubes', []):
                o, sz = np.array(c['origin'], float), np.array(c['size'], float)
                g = np.stack(np.meshgrid(*[np.linspace(0, 1, max(2, int(v / 0.9) + 2)) for v in sz], indexing='ij'), -1)
                g = g.reshape(-1, 3)
                p = o + g[((g < 1e-9) | (g > 1 - 1e-9)).any(1)] * sz
                p[:, 0] *= -1
                if c.get('rotation'):
                    pv = np.array(c.get('pivot', [0, 0, 0]), float) * [-1, 1, 1]
                    r = np.radians(c['rotation'])
                    p = (p - pv) @ rp.rot_matrix(-r[0], -r[1], r[2]).T + pv
                pts.append(p)
            if pts:
                pts = np.concatenate(pts)
                rig.faces[b['name']] = pts[np.unique(np.floor(pts / 0.45).astype(int), axis=0, return_index=True)[1]]
    mats = rig.fk(stretch_webs(rig, dict(channels_at(rig, t, prev or {}))))
    gone = set(hidden_at(spans, t))
    names = [n for n in rig.faces if n not in gone]
    pts = np.concatenate([rig.faces[n] @ mats[n][:3, :3].T + mats[n][:3, 3] for n in names])
    own = np.concatenate([np.full(len(rig.faces[n]), i) for i, n in enumerate(names)])
    q = np.floor(pts / gap).astype(int)
    q -= q.min(0)
    grid = np.zeros(q.max(0) + 1, bool)
    grid[tuple(q.T)] = True
    at = ndimage.label(grid, np.ones((3, 3, 3)))[0][tuple(q.T)]
    main_piece = np.argmax(np.bincount(at))
    return sorted({names[i] for i in np.unique(own[at != main_piece])})


def check_one_body(rig):
    """Nothing's drawn apart from him, all through it (twice a second as he grows). (Needs scipy: skipped without it.)"""
    try:
        import scipy    # noqa: F401
    except ImportError:
        print('one body: not checked (no scipy)')
        return
    spans = hidden_spans(rig)
    apart = {t: p for t in np.arange(0.0, LENGTH + 0.1, 0.5) for p in [loose_pieces(rig, float(t), spans)] if p}
    if apart:
        sys.exit('drawn apart from him: %s' % {t: p[:5] for t, p in apart.items()})
    print('one body: ok')


# ---------------------------------------------------------------- baking it
BAKE_FPS = 20                   # (a frame a tick: its jolts are quick)
TOLERANCE = {'rotation': 0.12, 'position': 0.015, 'scale': 0.0015}
DIGITS = {'rotation': 2, 'position': 3, 'scale': 4}
# The points its effects come from (seconds apart: where they are, in the model): his chest, his three heads, his back,
# his hips, his tails' middles, his wings' wrists
POINTS = {'chest': 'chest', 'head_c': 'head_c', 'head_l': 'head_l', 'head_r': 'head_r', 'back': 'back_spikes',
          'hips': 'pelvis', 'tail_r': 'tail_r_5', 'tail_l': 'tail_l_5', 'wing_r': 'wing_hand_r',
          'wing_l': 'wing_hand_l', 'foot_r': 'leg_foot_r', 'foot_l': 'leg_foot_l'}
POINT_STEP = 0.5


def thin(keys, tol):
    """Ramer-Douglas-Peucker on [(t, [x, y, z])]: the fewest keys that, taken straight between, stay within tol."""
    if len(keys) <= 2:
        return keys
    keep = [0, len(keys) - 1]
    stack = [(0, len(keys) - 1)]
    while stack:
        a, b = stack.pop()
        ta, va = keys[a]
        tb, vb = keys[b]
        worst, at = 0.0, None
        for i in range(a + 1, b):
            t, v = keys[i]
            f = (t - ta) / (tb - ta)
            err = max(abs(v[k] - (va[k] + (vb[k] - va[k]) * f)) for k in range(3))
            if err > worst:
                worst, at = err, i
        if worst > tol and at is not None:
            keep.append(at)
            stack.append((a, at))
            stack.append((at, b))
    return [keys[i] for i in sorted(keep)]


def stamp(t):
    return ('%.2f' % t).rstrip('0').rstrip('.') if t else '0.0'


def bake(rig):
    """The clip (GeckoLib's animation JSON), and where its effects' points are over it."""
    n = int(round(LENGTH * BAKE_FPS))
    tracks = {}
    points = {k: [] for k in POINTS}
    prev = {}
    for i in range(n + 1):
        t = i / BAKE_FPS
        ch = channels_at(rig, t, prev)
        prev = ch
        for b, c in ch.items():
            for name in ('rotation', 'position', 'scale'):
                tracks.setdefault(b, {}).setdefault(name, []).append((t, c[name]))
        if i % int(POINT_STEP * BAKE_FPS) == 0:
            world = rig.fk(ch)
            for k, bone in POINTS.items():
                p = (world[bone] @ np.r_[rp_pivot(rig.by[bone]), 1.0])[:3]
                points[k].append([round(t, 2)] + [round(float(x), 2) for x in p])
    bones = {}
    for b, chans in tracks.items():
        out = {}
        for name, keys in chans.items():
            rest = [1.0, 1.0, 1.0] if name == 'scale' else [0.0, 0.0, 0.0]
            if all(max(abs(x - r) for x, r in zip(v, rest)) < TOLERANCE[name] for _, v in keys):
                continue
            kept = thin(keys, TOLERANCE[name])
            out[name] = {stamp(t): [round(float(x), DIGITS[name]) for x in v] for t, v in kept}
        if out:
            bones[b] = out
    clip = {'animation_length': LENGTH, 'bones': bones}
    return {'format_version': '1.8.0', 'animations': {CLIP: clip}}, points


def sheds(rig):
    """Where each of the wyvern's parts is as it's shed (seconds, model units: its flakes come off it there)."""
    out = []
    by_time = {}
    for n in rig.w_names:
        if not rig.by[n].get('cubes'):
            continue
        h = shed(n[len(W):])
        by_time.setdefault(h, []).append(n)
    for h, names in sorted(by_time.items()):
        ch = channels_at(rig, h - 0.05, {})
        world = rig.fk(ch)
        for n in names:
            c = rig.corners(rig.by[n])
            pts = (world[n] @ np.c_[c, np.ones(len(c))].T).T[:, :3]
            lo, hi = pts.min(0), pts.max(0)
            out.append([round(h, 2)] + [round(float(x), 2) for x in (lo + hi) / 2]
                       + [round(float(x), 2) for x in (hi - lo) / 2])
    return out


def glow_texture(sheet):
    """The glow that pulses through him (GhidorahTransformationRenderer: golden, brighter as it goes): along the
    seams between the wyvern's scales (its darker texels), and over his own golden scales' brightest."""
    a = np.asarray(sheet).astype(float) / 255.0
    rgb, alpha = a[..., :3], a[..., 3]
    lum = rgb @ np.array([0.299, 0.587, 0.114])
    from PIL import ImageFilter
    blur = np.asarray(Image.fromarray((lum * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(3))).astype(float) / 255
    seam = np.clip((blur - lum) * 7.0, 0.0, 1.0)            # (darker than round it: the cracks)
    bright = np.clip((lum - blur) * 5.0, 0.0, 1.0)
    rows = np.arange(a.shape[0])[:, None]
    wyv = rows < a.shape[0] * 2 // 3
    g = np.clip(np.where(wyv, 0.1 + 0.9 * seam, 0.08 + 0.6 * bright) * (alpha > 0.5), 0.0, 1.0)
    # (drawn added on to what's under it, the glow's alpha not counted: how bright each texel glows is in its colour)
    out = np.zeros(a.shape)
    out[..., 0], out[..., 1], out[..., 2] = g * 1.0, g * 0.78, g * 0.32
    out[..., 3] = (alpha > 0.5).astype(float)
    return Image.fromarray((out * 255).astype(np.uint8), 'RGBA')


def main():
    geo, dv = build_geo()
    rig = Rig(geo)
    check_one_body(rig)
    json.dump(geo, open(GEO, 'w'), separators=(',', ':'))
    sheet = build_texture(dv)
    sheet.save(TEXTURE)
    glow_texture(sheet).save(GLOW)
    anims, points = bake(rig)
    json.dump(anims, open(ANIMS, 'w'), separators=(',', ':'))
    os.makedirs(os.path.dirname(HIDDEN), exist_ok=True)
    spans = {n: ss for n, ss in hidden_spans(rig).items() if ss}
    json.dump({'length': LENGTH, 'strikes': STRIKES, 'hidden': spans, 'points': points, 'sheds': sheds(rig),
               'spikes': SPIKE_ORDER, 'side_start': SIDE_START, 'final_roar': FINAL_ROAR},
              open(HIDDEN, 'w'), separators=(',', ':'))
    keys = sum(len(v) for b in anims['animations'][CLIP]['bones'].values() for v in b.values())
    print('bones %d, keys %d, %s %.0f KB' % (len(rig.order), keys, os.path.basename(ANIMS), os.path.getsize(ANIMS) / 1024))
    if len(sys.argv) > 2 and sys.argv[1] == '--preview':
        print(previews(sys.argv[2]))


if __name__ == '__main__':
    main()
