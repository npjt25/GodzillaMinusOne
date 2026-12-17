#!/usr/bin/env python3
"""G-Ghidorah (0.2.0): King Ghidorah mutated by Godzilla Minus Zero's atomic energy, and King Ghidorah's 20-second
transformation into him.

    python3 tools/make_g_ghidorah.py [--preview DIR]

One model holds both of them (the union): King Ghidorah's own (tools/make_ghidorah.py: every bone and cube of his,
under his own bone names, so every animation of his plays on it), with what King Ghidorah has and G-Ghidorah hasn't
moved onto bones of their own, and what G-Ghidorah has and King Ghidorah hasn't on bones of their own:

  King Ghidorah's alone (KG_ONLY)    kghead_c/_r/_l, kgjaw_*: his heads and jaws, horns, crowns, eyes and all (moved
                                     off head_* and jaw_*, which stay, empty, to carry what's on them); back_spikes;
                                     kgd_*: the dark spikes along his hips and tails; kgtip_*: his tails' barbed maces.
  G-Ghidorah's alone (G_ONLY)        ghead_*, gjaw_*: his Godzilla-like heads (broad blunt snouts, small recessed eyes
                                     under heavy brows, short jagged cranial spikes, cheek blades, heavy jaws);
                                     gplate_*: his crystalline dorsal plates, each on a bone of its own, in three rows
                                     down his back (the largest from his shoulders to the middle of his back) and one
                                     down each tail; gneck_*: thicker necks (armour bands, ventral scutes, neck spikes);
                                     gleg_*: heavier thighs and calves; gtip_*: serrated tail tips.

The transformation (KingGhidorahEntity's, 400 ticks) draws the union with King Ghidorah's golden texture (every cube
of it in his palette: textures/entity/king_ghidorah_g_transformation.png) and over it G-Ghidorah's (the same sheet
layout in his: textures/entity/g_ghidorah.png), each part of him greying as the renderer brings the second in over it;
the clip (animations/entity/king_ghidorah_g_transformation.animation.json,
"animation.king_ghidorah.transform_g_ghidorah") grows G-Ghidorah's parts out of him (their bones scaled up from nothing)
as King Ghidorah's shrink away, and ends in the very pose G-Ghidorah's atomic charge starts from.

G-Ghidorah himself is the union without King Ghidorah's parts (geo/entity/g_ghidorah.geo.json: the same sheet, the
same cubes where they're his, so he looks at the end of the transformation exactly as he does after it), his glow
(_glow.png: his dorsal plates and eyes, atomic cyan) and his death's cracks (_cracks.png). His animations
(animations/entity/g_ghidorah.animation.json): every one of King Ghidorah's (he moves as King Ghidorah does) and his
own: animation.g_ghidorah.atomic_charge (8 s), atomic_fire, atomic_fire_unstable (10 s, held), atomic_recovery (4 s),
atomic_death (8 s).

Transformation timeline (seconds; the renderer's greying and glow by KingGhidorahRenderer.GTransform):
  0-3    pain: convulsions, the heads thrashing out of step, wings flailing, crouching lower.
  3-7    the skin greying, spreading from his chest out (the renderer's); writhing.
  7-12   dorsal eruption: his back spikes sink away (7-9 s) as his plates punch up out of his back, the middle row
         front to back, then the rows either side, then down his tails; his back arching at each surge.
  12-17  faces and necks: each head's horns and crown sink into it as its new face swells out (middle 12 s, left
         12.7 s, right 13.4 s), the neck armour and spikes growing with it; legs thickening; tail tips changing.
  17-20  completion: he straightens into his stance, his heads up, wings settling.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp             # noqa: E402
import make_ghidorah as mg              # noqa: E402
import make_minus_zero_dorsals as mzd   # noqa: E402  (its crystalline formations)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'godzillaminusone')
G_GEO = os.path.join(ASSETS, 'geo', 'entity', 'g_ghidorah.geo.json')
T_GEO = os.path.join(ASSETS, 'geo', 'entity', 'king_ghidorah_g_transformation.geo.json')
G_TEX = os.path.join(ASSETS, 'textures', 'entity', 'g_ghidorah.png')
T_TEX = os.path.join(ASSETS, 'textures', 'entity', 'king_ghidorah_g_transformation.png')
G_GLOW = os.path.join(ASSETS, 'textures', 'entity', 'g_ghidorah_glow.png')
G_CRACKS = os.path.join(ASSETS, 'textures', 'entity', 'g_ghidorah_cracks.png')
KG_ANIMS = os.path.join(ASSETS, 'animations', 'entity', 'king_ghidorah.animation.json')
G_ANIMS = os.path.join(ASSETS, 'animations', 'entity', 'g_ghidorah.animation.json')
T_ANIMS = os.path.join(ASSETS, 'animations', 'entity', 'king_ghidorah_g_transformation.animation.json')
TRANSFORM = 'animation.king_ghidorah.transform_g_ghidorah'

TAU = 2 * math.pi
HEADS = mg.HEADS
SIDE = mg.SIDE
TINY = 0.001          # (a bone's scale before it has grown, or after it's gone: never 0, for its normals' sake)


# ---------------------------------------------------------------- his palette (the reference sheets')
def hexc(s):
    return mg.hexc(s)


G_PALETTE = {
    # King Ghidorah's golds and bronzes, darkest to lightest, as charcoal greys
    'RECESS': '#101214', 'SEAM': '#16191B', 'DBRONZE': '#25282B', 'ABRONZE': '#303437', 'WGOLD': '#414649',
    'GOLD': '#53595A', 'RAISED': '#666C6B', 'GOLD_HI': '#77766A', 'PALE': '#8a8a7e', 'IVORY': '#B9B3A0',
    'KERATIN': '#25282B', 'CHAR_TIP': '#17191C',
}
G_LISTS = {
    'DORSAL': ['#2c3236', '#25292c', '#1f2326', '#1a1d20', '#17191C', '#141618'],
    'MEMBRANE': ['#2e1a17', '#4a2a25', '#5e352f', '#75423B', '#8c5549'],
    'TALON': ['#2a2d30', '#202326', '#17191C', '#101113'],
    'HORN': ['#1a1c1e', '#25282B', '#303437', '#414649', '#2c2f31'],
}
G_EYES = {'EYE_DARK': '#00404c', 'EYE_AMBER': '#0098b8', 'EYE_GOLD': '#40e2ff', 'EYE_HI': '#d4fbff',
          'PUPIL': '#021013', 'SOCKET': '#0d0f10'}
ENERGY = np.array([0.0, 217.0, 255.0]) / 255.0         # #00D9FF
ENERGY_HI = np.array([179.0, 249.0, 255.0]) / 255.0     # #B3F9FF


class palette:
    """With G-Ghidorah's palette in make_ghidorah (its painter reads its colours when it paints)."""

    def __enter__(self):
        self.saved = {}
        for k, v in list(G_PALETTE.items()) + list(G_EYES.items()):
            self.saved[k] = getattr(mg, k)
            setattr(mg, k, hexc(v))
        for k, v in G_LISTS.items():
            self.saved[k] = getattr(mg, k)
            setattr(mg, k, [hexc(c) for c in v])
        self.saved['CHAR'] = mg.CHAR
        mg.CHAR = mg.SEAM

    def __exit__(self, *exc):
        for k, v in self.saved.items():
            setattr(mg, k, v)


# ---------------------------------------------------------------- the model
def move_cubes(m, src, dst, parent, pivot, keep=lambda c: True):
    """The cubes on bone src that keep() takes, moved onto a new bone dst (a child of parent, at pivot)."""
    m.bone(dst, parent, pivot)
    moved = [c for c in m.by_name[src]['cubes'] if keep(c)]
    m.by_name[src]['cubes'] = [c for c in m.by_name[src]['cubes'] if not keep(c)]
    m.by_name[dst]['cubes'] = moved
    return dst


KG_ONLY = set()
G_ONLY = set()


def kg_only(m):
    """King Ghidorah's own parts onto bones of their own."""
    for h in HEADS:
        hp = m.by_name['head_' + h]['pivot']
        jp = m.by_name['jaw_' + h]['pivot']
        KG_ONLY.add(move_cubes(m, 'head_' + h, 'kghead_' + h, 'head_' + h, hp))
        KG_ONLY.add(move_cubes(m, 'jaw_' + h, 'kgjaw_' + h, 'jaw_' + h, jp))
    KG_ONLY.add('back_spikes')
    dorsal_on = [b['name'] for b in m.bones if any(c['kind'] == 'dorsal' for c in b['cubes']) and b['name'] != 'back_spikes']
    for name in dorsal_on:
        KG_ONLY.add(move_cubes(m, name, 'kgd_' + name, name, m.by_name[name]['pivot'], lambda c: c['kind'] == 'dorsal'))
    for s in ('r', 'l'):
        tip = 'tail_%s_tip' % s
        KG_ONLY.add(move_cubes(m, tip, 'kgtip_' + s, tip, m.by_name[tip]['pivot'], lambda c: c['kind'] == 'barb'))


# each head the same species, each a little its own
G_VARIANT = {'c': {'w': 1.03, 'brow': 1.06, 'blade': 1.0, 'seed': 171},
             'l': {'w': 1.0, 'brow': 1.0, 'blade': 1.08, 'seed': 172},
             'r': {'w': 0.99, 'brow': 1.02, 'blade': 0.94, 'seed': 173}}
# his muzzle: broad and blunt, in steps from the cranium to its flat front (z0, z1, half its width, its top)
G_SKULL = [(-12.6, -8.4, 4.35, 5.5), (-16.2, -12.6, 3.95, 4.75), (-19.0, -16.2, 3.55, 4.05)]
G_JAW = [(-18.8, -16.0, 3.1), (-16.0, -12.4, 3.55), (-12.4, -8.4, 3.85), (-8.4, -4.0, 4.05)]
G_EYE = (3.45, 4.55, -10.9)
G_EYE_OUT = 16.0


def g_skull_half(z):
    for z0, z1, half, _ in G_SKULL:
        if z0 <= z <= z1:
            return half
    return 4.5 if z > -8.4 else 3.55


def g_jaw_half(z):
    for z0, z1, half in G_JAW:
        if z0 <= z <= z1:
            return half
    return 4.05 if z > -4.0 else 3.1


def g_head(m, side):
    """His head (G-Ghidorah's: Godzilla Minus Zero's face on a King Ghidorah's neck), on bones of its own over his
    head_ and jaw_ (authored as King Ghidorah's: level, facing forward from the top of its neck; its jaw hinged where
    his is, so his bites and roars open it the same)."""
    v = G_VARIANT[side]
    rng = np.random.default_rng(v['seed'])
    P = np.array(m.by_name['head_' + side]['pivot'], float)
    h = m.bone('ghead_' + side, 'head_' + side, P)
    G_ONLY.add(h)
    lip, jaw_top = mg.LIP, mg.JAW_TOP
    wk = v['w']

    def B(o, s, kind='face', rot=None, **kw):
        o = np.asarray(o, float)
        return m.box(h, P + o, s, kind, rot, P + o + np.asarray(s) / 2 if rot else None, **kw)

    def C(o, s, kind='face', rot=None):
        return m.cbox(h, P + np.asarray(o, float), s, kind, rot)

    def R(a, b, w, hh=None, kind='face', **kw):
        return m.rod(h, P + np.asarray(a, float), P + np.asarray(b, float), w, hh, kind, **kw)

    def S(a, b, w, kind='horn', steps=2):
        m.spike(h, P + np.asarray(a, float), P + np.asarray(b, float), w, kind, steps=steps)

    # the cranium: broad, flat-topped, heavy at the back where the neck's muscles take it
    B((-4.6 * wk, -1.2, -8.6), (9.2 * wk, 7.1, 10.9))
    B((-4.3 * wk, -0.8, 2.1), (8.6 * wk, 6.0, 2.4), 'brow')
    B((-3.6 * wk, 5.7, -7.6), (7.2 * wk, 0.9, 8.4), 'armor')
    for sgn in (-1.0, 1.0):
        C((sgn * 3.9 * wk, 3.4, 1.4), (2.0, 3.2, 3.2), 'osteo', (8, sgn * 12, sgn * 10))
    # the muzzle: broad, deep and blunt, its front flat (a Godzilla's, not a dragon's); the lip, a little proud
    for k, (z0, z1, half, top) in enumerate(G_SKULL):
        half *= wk
        B((-half, lip + 0.55, z0), (2 * half, top - lip - 0.55, z1 - z0), 'face')
        B((-half - 0.12, lip, z0), (2 * half + 0.24, 1.0, z1 - z0), 'lip')
        B((-half + 0.6, lip - 0.12, z0 + 0.1), (2 * half - 1.2, 0.14, z1 - z0 - 0.2), 'mouth')
        for sgn in (-1.0, 1.0):
            B((sgn * (half - 0.36) - 0.3, lip - 0.17, z0 + 0.1), (0.6, 0.2, z1 - z0 - 0.2), 'gum')
            # its rounded upper edges
            B((sgn * (half - 0.6) - 0.65, top - 0.5, z0 + 0.3), (1.3, 0.75, z1 - z0 - 0.5), 'face', (0, 0, sgn * 22))
    B((-3.2 * wk, lip + 0.45, -19.45), (6.4 * wk, 3.4, 0.55), 'face')                 # its flat front
    B((-2.6 * wk, lip, -19.5), (5.2 * wk, 0.9, 0.6), 'lip')
    # inside his cheeks, dark walls down to his jaw
    for sgn in (-1.0, 1.0):
        for z0, z1 in ((-15.6, -12.0), (-12.0, -5.4)):
            hw = min(g_skull_half(z0 + 0.1), g_skull_half(z1 - 0.1)) * wk - 1.0
            B((sgn * hw - 0.1, jaw_top + 0.05, z0), (0.2, lip - jaw_top - 0.05, z1 - z0), 'mouth')
    # the nose: broad, flat nostrils at the top of its front, under a heavy bridge; bony bumps up the bridge
    for sgn in (-1.0, 1.0):
        C((sgn * 1.55, 3.15, -19.25), (1.3, 0.7, 0.9), 'nostril', (0, sgn * 14, 0))
        C((sgn * 1.55, 3.7, -19.05), (1.8, 0.5, 1.4), 'brow', (-6, sgn * 14, 0))
    R((0.0, 4.15, -18.8), (0.0, 5.85, -11.2), 2.6 * wk, 0.85, 'brow')
    for k, z in enumerate((-17.6, -15.8, -14.0, -12.4)):
        B((-0.7, 4.55 + 0.25 * k, z), (1.4, 0.55, 1.2), 'armor')
    for k in range(6):
        sgn = 1.0 if k % 2 else -1.0
        z = -18.0 + 1.3 * k + rng.uniform(-0.2, 0.2)
        x = g_skull_half(z) * wk - 0.9
        B((sgn * x - 0.4, 3.6 + 0.15 * k, z), (0.8, 0.5, 0.9), 'armor', (0, sgn * 10, 0))
    # the eyes: small, set forward, deep in their sockets under the brow (looking ahead, a little out)
    for sgn in (-1.0, 1.0):
        e = np.array((sgn * G_EYE[0] * wk, G_EYE[1], G_EYE[2]))
        out = math.radians(G_EYE_OUT)
        look = np.array((sgn * math.sin(out), 0.0, -math.cos(out)))
        R(e - look * 0.1, e - look * 1.0, 2.1, 1.3, 'socket')
        eye = R(e, e - look * 0.45, 1.55, 0.78, 'eye')
        eye['head_x'] = float(P[0])
        R(e + (0, 0.62, 0) + look * 0.35, e + (0, 0.62, 0) - look * 0.8, 2.4, 0.62, 'brow')     # the heavy upper lid
        R(e + (0, -0.55, 0) + look * 0.2, e + (0, -0.55, 0) - look * 0.7, 2.0, 0.38, 'face')    # the lower
    # the brows: thick, low ridges straight across over the eyes (a frown), meeting in a heavy bulge over the bridge
    bw = v['brow']
    for sgn in (-1.0, 1.0):
        R((sgn * 0.6, 6.05, -12.6), (sgn * 4.95 * wk, 5.85, -9.4), 2.5 * bw, 1.9 * bw, 'brow', across=(0, 0, 1))
        R((sgn * 4.7 * wk, 5.8, -10.0), (sgn * 4.9 * wk, 5.4, -5.0), 2.3 * bw, 1.7 * bw, 'brow')
        R((sgn * 4.6 * wk, 5.3, -5.4), (sgn * 4.3 * wk, 5.6, -0.8), 2.4 * bw, 1.9 * bw, 'brow')
    C((0.0, 6.25, -12.0), (2.6 * bw, 1.5 * bw, 2.6), 'brow', (-8, 0, 0))
    # the cheekbones and jaw muscles: the widest of him
    for sgn in (-1.0, 1.0):
        C((sgn * 4.75 * wk, 0.8, -4.8), (1.9, 4.8, 8.2), 'brow', (0, sgn * 10, 0))
        R((sgn * 4.0 * wk, 1.6, -12.0), (sgn * 5.2 * wk, 1.7, -4.2), 1.8, 1.5, 'brow')
        R((sgn * 4.6 * wk, -0.4, -8.0), (sgn * 5.1 * wk, -0.7, -2.0), 1.3, 1.1, 'armor')
    # cheek blades: flat, swept back and a little down from the cheekbones (three a side, the first the biggest)
    bk = v['blade']
    for sgn in (-1.0, 1.0):
        for (ax, ay, az), (bx, by, bz), w in (((5.0, 1.5, -7.4), (7.9, 0.5, -0.8), 2.5), ((5.0, -0.6, -6.2), (7.4, -2.0, -0.6), 1.9),
                                              ((4.9, 3.0, -6.0), (6.8, 3.6, -1.4), 1.5)):
            a = np.array((sgn * ax * wk, ay, az))
            b_ = np.array((sgn * (ax + (bx - ax) * bk) * wk, by, az + (bz - az) * bk))
            R(a, b_, w, 0.42, 'horn', across=(0, 1, 0))
            tip = b_ + (b_ - a) / np.linalg.norm(b_ - a) * 2.0 * bk
            S(b_ - (b_ - a) * 0.08, tip, w * 0.55, 'horn')
    # the crown: short jagged spikes along the top and back of the skull, leaning back (no horns)
    for k, (x, z, L) in enumerate(((1.1, -7.0, 2.0), (2.5, -5.6, 2.4), (0.0, -4.4, 3.0), (1.6, -3.2, 2.9), (3.3, -2.4, 2.6),
                                   (0.9, -1.0, 3.4), (2.6, 0.2, 3.1), (0.0, 1.0, 3.6), (3.6, 1.2, 2.5), (1.7, 2.4, 3.0))):
        L *= 0.9 + 0.2 * rng.random()
        for sgn in ((1.0,) if x == 0.0 else (-1.0, 1.0)):
            base = np.array((sgn * x * wk, 6.0 if z < 1.5 else 5.0, z))
            S(base, base + (sgn * 0.35, L * 0.85, L * 0.75), 0.95 + 0.1 * (k % 2), 'horn')
    for sgn in (-1.0, 1.0):
        for k, (y, z) in enumerate(((4.4, 3.6), (2.6, 3.8), (0.8, 3.4))):
            base = np.array((sgn * (2.6 + 0.6 * k) * wk, y, z))
            S(base, base + (sgn * 0.9, 0.6, 2.6 - 0.4 * k), 0.85, 'horn')
    # his upper teeth: big, uneven, pointed; outside his lower jaw, lapping over it
    for sgn in (-1.0, 1.0):
        for x, L in ((0.55, 1.0), (1.35, 1.25), (2.1, 1.55)):
            S((sgn * x * wk, lip, -19.1), (sgn * x * wk * 0.97, lip - L, -18.85), 0.55, 'tooth')
        for k in range(10):
            z = -17.8 + k * 1.15
            L = (1.6, 1.2, 1.45, 1.05, 1.3, 0.95, 1.15, 0.9, 0.95, 0.75)[k] * (0.9 + 0.2 * rng.random())
            x = g_skull_half(z) * wk - 0.32
            S((sgn * x, lip, z), (sgn * x * 0.985, lip - L, z + 0.3), 0.6 - 0.02 * k, 'tooth')
    # his lower jaw: heavy and square, as broad as the muzzle, hinged where King Ghidorah's is
    jp = np.array(m.by_name['jaw_' + side]['pivot'], float)
    j = m.bone('gjaw_' + side, 'jaw_' + side, jp)
    G_ONLY.add(j)

    def JB(o, s, kind='face', rot=None):
        o = np.asarray(o, float)
        return m.box(j, P + o, s, kind, rot, P + o + np.asarray(s) / 2 if rot else None)

    deep = [2.3, 2.7, 3.1, 3.6]
    for i, (z0, z1, half) in enumerate(G_JAW):
        half *= wk
        JB((-half, jaw_top - deep[i], z0), (2 * half, deep[i], z1 - z0))
        JB((-half + 0.5, jaw_top - 0.1, z0 + 0.1), (2 * half - 1.0, 0.2, z1 - z0 - 0.2), 'mouth')
        for sgn in (-1.0, 1.0):
            JB((sgn * (half - 0.28) - 0.24, jaw_top - 0.1, z0 + 0.1), (0.48, 0.24, z1 - z0 - 0.2), 'gum')
    JB((-4.3 * wk, -6.0, -6.6), (8.6 * wk, 4.4, 6.6))                 # the jaw muscles
    JB((-3.6 * wk, -3.8, -1.2), (7.2 * wk, 2.8, 2.6))
    JB((-1.3, jaw_top + 0.05, -16.6), (2.6, 0.45, 11.0), 'tongue')
    JB((-0.9, jaw_top + 0.05, -17.8), (1.8, 0.36, 1.3), 'tongue')
    JB((-2.3, jaw_top - 0.12, -6.2), (4.6, 0.3, 3.2), 'mouth')
    for k, (z0, z1, hw, y) in enumerate(((-18.8, -15.2, 2.8, -4.55), (-15.6, -10.6, 3.2, -5.0), (-11.0, -5.2, 3.5, -5.5),
                                        (-5.6, -1.2, 3.6, -6.3))):
        JB((-hw * wk, y - 0.5, z0), (2 * hw * wk, 0.55, z1 - z0), 'plate', (-4, 0, 0))       # the chin's armour
    for sgn in (-1.0, 1.0):
        m.rod(j, P + (sgn * 2.8 * wk, -4.6, -18.4), P + (sgn * 4.1 * wk, -5.6, -4.6), 0.8, 1.0, 'brow')
        # lower teeth, inside the upper ones and between them
        for x, L in ((0.5, 0.7), (1.2, 0.8), (1.9, 0.9)):
            m.spike(j, P + (sgn * x * wk, jaw_top, -18.5), P + (sgn * x * wk, jaw_top + L, -18.7), 0.45, 'tooth')
        for k in range(9):
            z = -17.2 + k * 1.2
            L = (0.85, 0.7, 0.8, 0.65, 0.75, 0.6, 0.65, 0.55, 0.5)[k] * (0.9 + 0.15 * rng.random())
            x = g_jaw_half(z) * wk - 0.36
            m.spike(j, P + (sgn * x, jaw_top, z), P + (sgn * x * 0.97, jaw_top + L, z - 0.2), 0.5 - 0.015 * k, 'tooth')
        # rough armour down the outside of the jaw
        for k, (y, z) in enumerate(((-3.9, -15.0), (-4.5, -11.2), (-5.0, -7.4), (-5.6, -3.6))):
            m.cbox(j, P + (sgn * (g_jaw_half(z) * wk + 0.05), y, z), (0.7, 1.4, 2.2), 'armor', (0, sgn * 8, 0))
        m.spike(j, P + (sgn * 3.9 * wk, -5.8, -3.4), P + (sgn * 5.6 * wk, -7.4, -0.4), 0.9, 'horn')
    return h, j


def neck_armour(m, h):
    """His necks thicker: bands of armour down their sides, bigger scutes down their throats, spikes down their backs."""
    for i in range(1, 9):
        name = 'neck_%s_%d' % (h, i)
        nxt = m.by_name['neck_%s_%d' % (h, i + 1)]['pivot'] if i < 8 else m.by_name['head_' + h]['pivot']
        a = np.array(m.by_name[name]['pivot'], float)
        b = np.array(nxt, float)
        d = mg.unit(b - a)
        L = float(np.linalg.norm(b - a))
        w = 8.3 - (i - 1) * 0.42
        front = mg.unit(np.cross(d, (1.0, 0.0, 0.0)))       # (towards his throat, as make_ghidorah's neck())
        back = -front
        across = mg.unit(np.cross(d, front))
        g = m.bone('gneck_%s_%d' % (h, i), name, a)
        G_ONLY.add(g)
        for sgn in (1.0, -1.0):
            m.rod(g, a + across * sgn * (w * 0.56) + d * 0.3, b + across * sgn * (w * 0.56) - d * 0.1, w * 0.62, 1.1, 'armor',
                  across=front)
        m.rod(g, a + front * (w * 0.6) - d * 0.2, b + front * (w * 0.6) - d * 0.4, w * 0.95, 1.2, 'plate', grad='plate')
        mid = (a + b) / 2
        hgt = 3.4 - 0.25 * (i - 1)
        m.spike(g, mid + back * (w * 0.5), mid + back * (w * 0.5 + hgt) - d * (1.0 + hgt * 0.4), 1.5 - 0.08 * i, 'horn')
        for sgn in (1.0, -1.0):
            q = a + d * L * 0.6 + across * sgn * (w * 0.6) + back * (w * 0.2)
            m.spike(g, q, q + across * sgn * 1.6 + back * 1.0 - d * 1.2, 0.7, 'horn')


def thick_legs(m):
    """Heavier thighs and calves."""
    for s in ('r', 'l'):
        sgn = -1.0 if s == 'r' else 1.0
        thigh = m.by_name['leg_thigh_' + s]
        shin = m.by_name['leg_shin_' + s]
        a = np.array(thigh['pivot'], float)
        b = np.array(shin['pivot'], float)
        g = m.bone('gleg_thigh_' + s, thigh['name'], a)
        G_ONLY.add(g)
        mid = a + (b - a) * 0.45
        m.cbox(g, mid + (sgn * 2.6, 0.0, 0.6), (3.2, 8.5, 7.2), 'hide', (0, 0, sgn * 8))
        m.cbox(g, mid + (0.0, 0.6, -3.6), (6.0, 7.0, 2.6), 'hide', (-14, 0, 0))
        mg.bumps(m, g, mid + (sgn * 3.6, 0.0, 0.0), (0.6, 3.6, 3.0), ['%sx' % ('+' if sgn > 0 else '-')], 4, 300 + len(s),
                 size=(1.2, 2.0), side=0.0)
        foot = np.array(m.by_name['leg_foot_' + s]['pivot'], float) if 'leg_foot_' + s in m.by_name else b + (0, -12, 0)
        g2 = m.bone('gleg_shin_' + s, shin['name'], b)
        G_ONLY.add(g2)
        mid2 = b + (foot - b) * 0.4
        m.cbox(g2, mid2 + (0.0, 0.0, 2.2), (4.6, 7.0, 3.0), 'hide', (10, 0, 0))
        m.cbox(g2, mid2 + (sgn * 2.2, 0.0, 0.4), (1.6, 6.0, 4.4), 'armor')


def serrated_tips(m):
    """Each tail ending in a long serrated blade: a flat point, saw teeth down either edge."""
    for s in ('r', 'l'):
        tip = 'tail_%s_tip' % s
        b = np.array(m.by_name[tip]['pivot'], float)
        a = np.array(m.by_name['tail_%s_10' % s]['pivot'], float)
        d = mg.unit(b - a)
        up = np.array([0.0, 1.0, 0.0])
        side = mg.unit(np.cross(up, d))
        g = m.bone('gtip_' + s, tip, b)
        G_ONLY.add(g)
        m.rod(g, b + d * 0.5, b + d * 9.0, 4.6, 1.1, 'horn', across=side)
        m.spike(g, b + d * 8.4, b + d * 14.5, 3.6, 'horn', h=0.9)
        for k in range(5):
            f = 1.4 + 1.6 * k
            for sgn in (1.0, -1.0):
                q = b + d * f + side * sgn * 2.1
                m.spike(g, q, q + side * sgn * (1.9 - 0.2 * k) + d * 1.1, 0.9, 'horn')
        for k in range(3):
            q = b + d * (2.0 + 2.6 * k) + up * 0.5
            m.spike(g, q, q + up * (2.2 - 0.4 * k) + d * 1.4, 0.9, 'horn')


class Frame:
    def __init__(self, up, back):
        self.up = mg.unit(np.asarray(up, float))
        b = np.asarray(back, float) - self.up * np.dot(back, self.up)
        self.back = mg.unit(b)
        self.out = mg.unit(np.cross(self.up, self.back))


# his dorsal plates: (row, z along his back, height); the middle row's largest from his shoulders to the middle of
# his back, the rows either side smaller and leaning out
PLATES_MIDDLE = [(-2.0, 15.6), (2.2, 26.4), (6.4, 31.2), (10.6, 28.8), (14.8, 22.8), (19.0, 16.8), (22.8, 12.0)]
PLATES_SIDE = [(0.2, 12.0), (4.4, 18.0), (8.6, 19.2), (12.8, 15.6), (17.0, 12.0), (21.0, 9.0)]
SIDE_X = 4.6
TAIL_PLATES = [8.0, 7.0, 6.0, 5.0, 4.2, 3.4]
PLATE_ORDER = []       # (in the order they erupt)


def back_top(m, mats, z, x=0.0):
    """How high his back is at z (bind pose): the top of his body bones' cubes there, near x."""
    best = None
    for bn in ('pelvis', 'torso', 'chest'):
        M = mats[bn]
        for c in m.by_name[bn]['cubes']:
            if c['kind'] in ('dorsal', 'spike'):
                continue
            C = M
            if 'rotation' in c:
                px, py, pz = c['pivot']
                rx, ry, rz = c['rotation']
                C = M @ rp.about_pivot([-px, py, pz], rp.rot_matrix(math.radians(-rx), math.radians(-ry), math.radians(rz)))
            (ox, oy, oz), (w, hh, dd) = c['origin'], c['size']
            for cx in (ox, ox + w):
                for cy in (oy, oy + hh):
                    for cz in (oz, oz + dd):
                        r = C @ np.array([-cx, cy, cz, 1.0])
                        wx, wy, wz = -r[0], r[1], r[2]
                        if abs(wx - x) < 3.0 and abs(wz - z) < 2.2:
                            best = wy if best is None else max(best, wy)
    return best


def plates(m):
    """His crystalline dorsal plates (Godzilla Minus Zero's formations: make_minus_zero_dorsals), each on its own bone."""
    mats = rp.bone_matrices(m.bones)
    seed = 1200
    rows = [('m', 0.0, PLATES_MIDDLE, 0.0)] + [(r, sgn * SIDE_X, PLATES_SIDE, sgn * 20.0) for r, sgn in (('r', -1.0), ('l', 1.0))]
    for row, x, table, tilt in rows:
        for i, (z, H) in enumerate(table):
            top = back_top(m, mats, z, x)
            if top is None:
                continue
            parent = 'chest' if z < 8.0 else 'torso' if z < 15.5 else 'pelvis'
            base = np.array([x, top - 1.6, z])
            name = m.bone('gplate_%s_%d' % (row, i + 1), parent, base)
            G_ONLY.add(name)
            PLATE_ORDER.append(name)
            seed += 7
            lean_out = math.radians(abs(tilt))
            fr = Frame((math.sin(lean_out) * (1.0 if x > 0 else -1.0 if x < 0 else 0.0), math.cos(lean_out), 0.0), (0.0, 0.0, 1.0))
            W = 2.6 if row == 'm' else 1.8
            D = 5.0 if row == 'm' else 3.6
            mzd.formation(m, name, fr, base, H, W, D, seed, lean=12.0, branches=3 if H >= 14 else 2, smalls=3 if H >= 14 else 2)
    for s in ('r', 'l'):
        for i, H in enumerate(TAIL_PLATES):
            bone = 'tail_%s_%d' % (s, i + 1)
            a = np.array(m.by_name[bone]['pivot'], float)
            b = np.array(m.by_name['tail_%s_%d' % (s, i + 2)]['pivot'], float)
            d = mg.unit(b - a)
            upv = mg.unit(np.cross(d, (1.0, 0.0, 0.0)))
            if upv[1] < 0:
                upv = -upv
            w = 8.4 - i * 0.55
            base = (a + b) / 2 + upv * (w * 0.4)
            name = m.bone('gplate_t%s_%d' % (s, i + 1), bone, base)
            G_ONLY.add(name)
            PLATE_ORDER.append(name)
            seed += 7
            mzd.formation(m, name, Frame(upv, d), base, H, 1.5, 3.0, seed, lean=18.0, branches=2, smalls=2, tail=True)
    # (each cube of them dorsal: drawn in his dorsal ramp, lit in his glow; their own region, so none shares its
    # place on the sheet with King Ghidorah's back spikes)
    for name in PLATE_ORDER:
        for c in m.by_name[name]['cubes']:
            c.pop('swatch', None)
            c['kind'] = 'dorsal'
            c['grad'] = 'z'
            c['region'] = 'gplate'


def build():
    m = mg.build()
    # (raised to stand on y = 0, as King Ghidorah is: his own bones exactly where his are)
    pts = mg.world_points(m)
    shift = -pts[:, 1].min()
    m.shift(shift)
    mg.SHIFT = np.array([0.0, shift, 0.0])
    kg_only(m)
    for h in HEADS:
        g_head(m, h)
        neck_armour(m, h)
    thick_legs(m)
    serrated_tips(m)
    plates(m)
    for b in m.bones:
        for c in b['cubes']:
            if 'region' not in c:
                c['region'] = region_of(b['name'])
    return m


def region_of(name):
    """(make_ghidorah's regions, for his scales) G-Ghidorah's own bones by what they're on."""
    if name.startswith(('ghead_', 'gjaw_')):
        return 'head'
    if name.startswith('gneck_'):
        return 'neck'
    if name.startswith('gleg_thigh'):
        return 'thigh'
    if name.startswith('gleg_'):
        return 'shin'
    if name.startswith('gtip_'):
        return 'tail9'
    if name.startswith('gplate_t'):
        return 'tail2'
    return mg.region(name)


# ---------------------------------------------------------------- his textures
def paint_glow(m, glow, energy):
    """His glow: his dorsal plates (brighter to their points, their edges brightest), on the eyes' glow."""
    a = np.array(glow).astype(float) / 255.0
    rng = np.random.default_rng(9)
    for name in PLATE_ORDER:
        for c in m.by_name[name]['cubes']:
            for face, (x, y, w, hh) in c.get('rects', {}).items():
                J, I = np.mgrid[0:hh, 0:w]
                along = 1.0 - J / max(1, hh - 1) if face not in ('up', 'down') else np.full((hh, w), 0.7)
                edge = ((I == 0) | (I == w - 1) | (J == 0) | (J == hh - 1)) * 0.25
                k = np.clip(0.55 + 0.4 * along + edge + rng.uniform(-0.08, 0.08, (hh, w)), 0, 1)
                col = energy[None, None, :] * (1 - 0.35 * edge[..., None]) + ENERGY_HI[None, None, :] * (0.35 * edge[..., None])
                a[y:y + hh, x:x + w, :3] = col * k[..., None]
                a[y:y + hh, x:x + w, 3] = k
    return Image.fromarray((np.clip(a, 0, 1) * 255).round().astype('uint8'), 'RGBA')


def paint_cracks(m, keep):
    """His death's cracks: a glowing web over all of him (cyan-white), jagged, branching, wider and brighter where
    they meet; clear elsewhere."""
    a = np.zeros((mg.TEX, mg.TEX, 4))
    rng = np.random.default_rng(31)
    for b in m.bones:
        for c in b['cubes']:
            if c['kind'] in ('membrane', 'eye', 'mouth', 'gum', 'tongue', 'tooth'):
                continue
            for face, (x, y, w, hh) in c.get('rects', {}).items():
                if w < 2 or hh < 2:
                    continue
                J, I = np.mgrid[0:hh, 0:w]
                lines = np.zeros((hh, w))
                for _ in range(max(1, (w * hh) // 60)):
                    # a jagged crack across the face, a branch off it
                    x0, y0 = rng.uniform(0, w), rng.uniform(0, hh)
                    ang = rng.uniform(0, math.pi)
                    for step in range(int(max(w, hh) * 1.2)):
                        ang += rng.uniform(-0.5, 0.5)
                        x0 += math.cos(ang)
                        y0 += math.sin(ang)
                        ix, iy = int(x0), int(y0)
                        if 0 <= ix < w and 0 <= iy < hh:
                            lines[iy, ix] = 1.0
                k = np.clip(lines, 0, 1)
                col = ENERGY_HI[None, None, :] * k[..., None] * 0.6 + ENERGY[None, None, :] * k[..., None] * 0.6
                a[y:y + hh, x:x + w, :3] = np.maximum(a[y:y + hh, x:x + w, :3], np.clip(col, 0, 1))
                a[y:y + hh, x:x + w, 3] = np.maximum(a[y:y + hh, x:x + w, 3], k)
    return Image.fromarray((np.clip(a, 0, 1) * 255).round().astype('uint8'), 'RGBA')


def geo_of(m, identifier, keep):
    geo = mg.geo_json(m)
    g = geo['minecraft:geometry'][0]
    g['description']['identifier'] = identifier
    g['description']['visible_bounds_width'] = 20
    g['description']['visible_bounds_height'] = 12
    for b in g['bones']:
        if not keep(b['name']):
            b.pop('cubes', None)        # (the bone kept, empty: what animates it, harmlessly)
    return geo


def is_g(name):
    """Whether a bone is in G-Ghidorah's own model (King Ghidorah's alone are not)."""
    return name not in KG_ONLY


# ---------------------------------------------------------------- his animations
Pose = mg.Pose
window = mg.window
smooth = mg.smooth


def stance_pose(t=0.0, length=mg.IDLE_LEN):
    """His stance, as his idle has it at t (the pose his atomic charge starts from, and the transformation ends in)."""
    return mg.idle(t)


def stance_still():
    """His stance at his idle's start, without its tails (each clip sways them its own way from where they are there)."""
    p = Pose()
    mg.stance(p, 0.0, mg.IDLE_LEN)
    return p


CHARGE_LEN = 8.0        # 160 ticks (GGhidorahEntity.CHARGE_TICKS)
FIRE_LEN = 10.0         # (held at its end if his beams fire longer: gGhidorahAtomicBreathDurationTicks, 100 by default)
RECOVERY_LEN = 4.0      # 80 ticks
DEATH_LEN = 8.0         # 160 ticks


def atomic_charge(t):
    """His triple atomic breath charging (8 s): from his stance, his chest swelling in deeper breaths, his three heads
    drawing back and up out of step, necks coiling under the strain, his wings spreading and quivering, his tails
    thrashing; at the end his heads come down level, jaws parting, aimed (the renderer lights his plates through it)."""
    p = stance_still()
    u = t / CHARGE_LEN
    build = smooth(u / 0.85)
    aim = window(t, 6.6, 7.6, 9.0, 9.5)
    spread = window(t, 0.8, 3.0, 9.0, 9.5)
    mg.blend_wings(p, [(mg.SPREAD, spread * 0.8)])
    p.sym('wing_shoulder', 0, 0, (3 + 4 * build) * math.sin(TAU * t * (1.5 + 2.5 * build)) * spread)
    p.rot('chest', -6 * build * math.sin(TAU * t * 0.6) - 3 * build)
    p.add('chest', 'scale', [1 + 0.04 * build, 1 + 0.02 * build, 1 + 0.04 * build])
    p.rot('torso', -3 * build)
    for k, h in enumerate(HEADS):
        lag = 0.5 * k
        back = smooth((t - lag) / 3.0) * (1.0 - aim)
        tremor = math.sin(TAU * (7 + k) * t + k) * build
        mg.neck_curl(p, h, [-5 * back, -6 * back, -6 * back, -4 * back, -2 * back, 2 * back + 4 * aim, 3 * back + 4 * aim,
                            4 * back + 3 * aim], yaw=SIDE[h] * (14 * back - 6 * aim), roll=SIDE[h] * 6 * back)
        mg.head_look(p, h, -24 * back + 8 * aim + 1.5 * tremor, SIDE[h] * 6 * back, 0, jaw=6 * back + 10 * aim + 3 * tremor * back)
    mg.tails(p, t, CHARGE_LEN, 3.0 + 6 * build, 3, low=4.0)       # (at 0: his idle's tails)
    return p


def atomic_fire_pose(p, t, length, unstable):
    """Firing: his heads level and thrust forward, jaws wide, necks braced against the beams; his wings spread out
    behind him, his chest heaving. (Its unstable kind: the heads jolting harder; the recoil itself is GGhidorahModel's.)"""
    mg.blend_wings(p, [(mg.SPREAD, 0.9)])
    k_ = 2.2 if unstable else 1.0
    p.rot('chest', -3 + 2 * math.sin(TAU * t * 0.8))
    for k, h in enumerate(HEADS):
        jolt = math.sin(TAU * (9 + 2 * k) * t + k) * k_
        mg.neck_curl(p, h, [3, 3, 2, 1, 0, 2, 3, 3], yaw=-SIDE[h] * 4)
        mg.head_look(p, h, 6 + 1.2 * jolt, 0.6 * jolt * SIDE[h], 0, jaw=62 + 3 * jolt)
    mg.tails(p, t, 1.2, 5.0 * k_, 1, low=2.0)


def atomic_fire(t):
    p = stance_still()
    atomic_fire_pose(p, t, FIRE_LEN, False)
    return p


def atomic_fire_unstable(t):
    p = stance_still()
    atomic_fire_pose(p, t, FIRE_LEN, True)
    return p


def atomic_recovery(t):
    """After firing (4 s): his jaws closing, heads sinking and shaking, chest heaving for breath, wings folding back
    to his stance, his tails settling; at the end his stance again."""
    p = stance_pose(t)
    left = 1.0 - smooth(t / RECOVERY_LEN)
    pant = math.sin(TAU * 1.6 * t) * (0.4 + 0.6 * left)
    mg.blend_wings(p, [(mg.SPREAD, 0.9 * left)])
    p.rot('chest', 3 * pant)
    for k, h in enumerate(HEADS):
        sag = window(t, 0.2 + 0.2 * k, 1.0 + 0.2 * k, 2.4, 3.8)
        shake = math.sin(TAU * 3.0 * t + k * 1.3) * sag
        mg.neck_curl(p, h, [2 * sag, 3 * sag, 3 * sag, 3 * sag, 2 * sag, 1, 0, 0], yaw=SIDE[h] * 6 * sag)
        mg.head_look(p, h, 14 * sag + 2 * pant, 8 * shake, 4 * shake, jaw=40 * left * (1 - smooth(t / 1.2)) + 14 * sag * max(0, pant))
    return p


def atomic_death(t):
    """Killed by Godzilla Minus Zero's atomic breath (8 s): struck in the chest, he rears back, his chest arched, wings
    flung out and shaking, heads thrashing and shrieking out of step; then stiffening, the cracks spreading through
    him (the renderer's), held, rigid and trembling, until he blows apart."""
    p = Pose()
    mg.crouch(p, 1.0 - 0.6 * smooth(t / 1.2))
    rear = smooth(t / 1.0)
    stiff = smooth((t - 4.5) / 1.5)
    shake = math.sin(TAU * 11 * t) * (0.3 + 0.7 * stiff)
    mg.blend_wings(p, [(mg.STANCE, 1.0 - rear), (mg.SPREAD, rear)])
    p.sym('wing_shoulder', -6 * rear, 0, 10 * rear + 4 * shake)
    p.rot('torso', -12 * rear + 1.5 * shake)
    p.rot('chest', -14 * rear + 2 * shake)
    p.add('chest', 'scale', [1 + 0.05 * stiff, 1 + 0.03 * stiff, 1 + 0.05 * stiff])
    for k, h in enumerate(HEADS):
        thrash = math.sin(TAU * (1.4 + 0.3 * k) * t + 1.7 * k) * (1.0 - stiff)
        mg.neck_curl(p, h, [-6 * rear, -5 * rear, -4 * rear, -3 * rear, -2 * rear + 4 * thrash, 3 * thrash, 3 * thrash, 2],
                     yaw=SIDE[h] * (18 * rear + 12 * thrash) + 14 * thrash * (1 if k == 0 else 0), roll=SIDE[h] * 10 * thrash)
        mg.head_look(p, h, -30 * rear + 10 * thrash + 2 * shake, 8 * thrash, 6 * thrash, jaw=50 * rear + 12 * abs(thrash))
    mg.tails(p, t, DEATH_LEN, 8.0 * (1.0 - stiff) + 1.5 * abs(shake), 4, lift=4.0 * rear, low=2.0)
    return p


# --- King Ghidorah's transformation into him (20 s)
TRANSFORM_LEN = 20.0
FACE_AT = {'c': 12.0, 'l': 12.7, 'r': 13.4}
FACE_LEN = 3.0


def growth(t, a, b, over=1.12):
    """A part growing out of him: nothing before a, surging past its size, settling to it by b."""
    if t <= a:
        return TINY
    if t >= b:
        return 1.0
    u = (t - a) / (b - a)
    if u < 0.7:
        return max(TINY, over * smooth(u / 0.7))
    return over + (1.0 - over) * smooth((u - 0.7) / 0.3)


def shrink(t, a, b):
    """A part of King Ghidorah's sinking into him: whole before a, gone by b."""
    if t <= a:
        return 1.0
    if t >= b:
        return TINY
    return max(TINY, 1.0 - smooth((t - a) / (b - a)))


def plate_times():
    """When each plate erupts (the middle row front to back, the rows either side, then down his tails)."""
    times = {}
    mid = [n for n in PLATE_ORDER if n.startswith('gplate_m_')]
    sides = [n for n in PLATE_ORDER if n.startswith(('gplate_r_', 'gplate_l_'))]
    tails_ = [n for n in PLATE_ORDER if n.startswith('gplate_t')]
    for i, n in enumerate(mid):
        times[n] = 7.2 + 0.42 * i
    for n in sides:
        i = int(n.rsplit('_', 1)[1]) - 1
        times[n] = 8.6 + 0.4 * i + (0.15 if n.startswith('gplate_l_') else 0.0)
    for n in tails_:
        i = int(n.rsplit('_', 1)[1]) - 1
        times[n] = 10.4 + 0.25 * i + (0.1 if '_tl_' in n else 0.0)
    return times


def transform(t):
    p = Pose()
    end = smooth((t - 17.0) / 2.6)                  # completion: into his stance
    pain = window(t, 0.0, 0.6, 5.5, 8.0)
    writhe = window(t, 2.5, 4.0, 15.0, 17.5)
    rest = stance_pose(0.0)
    # (his stance, crouched lower in his pain, writhing; at the end his stance exactly)
    mg.crouch(p, 1.0 + 0.35 * pain * (1 - end))
    mg.blend_wings(p, [(mg.STANCE, 1.0)])
    spasm = math.sin(TAU * 2.3 * t) * pain + 0.5 * math.sin(TAU * 1.1 * t + 1.0) * writhe
    flail = window(t, 0.2, 0.8, 2.6, 3.6)
    p.sym('wing_shoulder', 8 * flail * math.sin(TAU * 1.7 * t), 0, 18 * flail * math.sin(TAU * 1.3 * t) + 4 * writhe * spasm)
    p.sym('wing_fore', 0, 0, -10 * flail * math.sin(TAU * 1.9 * t + 0.6))
    # each plate's surge arching his back
    arch = 0.0
    for name, at in plate_times().items():
        arch += math.exp(-((t - at - 0.25) / 0.18) ** 2)
    arch = min(1.0, arch) * window(t, 7.0, 7.3, 12.0, 12.6)
    p.rot('torso', 6 * spasm * (1 - end) - 10 * arch)
    p.rot('chest', 5 * spasm * (1 - end) - 8 * arch)
    p.rot('pelvis', 2 * spasm * (1 - end))
    for k, h in enumerate(HEADS):
        th = math.sin(TAU * (1.6 + 0.35 * k) * t + 2.1 * k)
        face = window(t, FACE_AT[h] - 0.3, FACE_AT[h] + 0.3, FACE_AT[h] + FACE_LEN - 0.4, FACE_AT[h] + FACE_LEN + 0.6)
        shake = math.sin(TAU * 6.5 * t + k) * face
        k_ = (pain * 1.0 + writhe * 0.6) * (1 - end)
        mg.neck_curl(p, h, [6 * k_ * th, 5 * k_ * th, 3 * k_, 2 * k_ * th, -3 * k_ * th, -4 * k_ * th + 6 * face, 4 * face,
                            3 * face], yaw=SIDE[h] * 20 * k_ * th + 16 * shake, roll=12 * k_ * th)
        mg.head_look(p, h, -18 * k_ * abs(th) + 14 * face + 4 * shake, 10 * shake, 8 * shake,
                     jaw=(40 * pain * abs(th) + 30 * face) * (1 - end))
    mg.tails(p, t, TRANSFORM_LEN, 4.0 + 8 * (pain + writhe) * (1 - end), 7, lift=3 * arch, low=4.0)
    # (blend the whole of it into his stance as it ends: exactly his stance at 20 s)
    if end > 0.0:
        for b in set(p) | set(rest):
            for ch in ('rotation', 'position', 'scale'):
                base = [1.0, 1.0, 1.0] if ch == 'scale' else [0.0, 0.0, 0.0]
                a = p.get(b, {}).get(ch, base)
                r = rest.get(b, {}).get(ch, base)
                p.setdefault(b, {})[ch] = [x * (1 - end) + y * end for x, y in zip(a, r)]
    # what grows and what goes
    for name, at in plate_times().items():
        s = growth(t, at, at + 1.1)
        p.setdefault(name, {})['scale'] = [s, s, s]
    s = shrink(t, 7.0, 9.4)
    for name in KG_ONLY:
        if name.startswith('kgd_') or name == 'back_spikes':
            p.setdefault(name, {})['scale'] = [s, s, s]
    for h in HEADS:
        a = FACE_AT[h]
        kg = shrink(t, a + 0.2, a + FACE_LEN)
        g = growth(t, a, a + FACE_LEN, 1.06)
        gs = 0.55 + 0.45 * g if g > TINY else TINY       # (the new face swelling out from inside the old)
        for name in ('kghead_' + h, 'kgjaw_' + h):
            p.setdefault(name, {})['scale'] = [kg, kg, kg]
        for name in ('ghead_' + h, 'gjaw_' + h):
            p.setdefault(name, {})['scale'] = [gs, gs, gs]
        for i in range(1, 9):
            n = growth(t, a - 0.6 + 0.12 * i, a + 1.6 + 0.12 * i)
            p.setdefault('gneck_%s_%d' % (h, i), {})['scale'] = [n, n, n]
    for s_ in ('r', 'l'):
        lg = growth(t, 14.6, 16.4, 1.05)
        for name in ('gleg_thigh_' + s_, 'gleg_shin_' + s_):
            p.setdefault(name, {})['scale'] = [lg, lg, lg]
        tk = shrink(t, 14.2, 15.6)
        tg = growth(t, 14.6, 16.6)
        p.setdefault('kgtip_' + s_, {})['scale'] = [tk, tk, tk]
        p.setdefault('gtip_' + s_, {})['scale'] = [tg, tg, tg]
    return p


G_CLIPS = {
    'atomic_charge': (atomic_charge, CHARGE_LEN, False),
    'atomic_fire': (atomic_fire, FIRE_LEN, False),
    'atomic_fire_unstable': (atomic_fire_unstable, FIRE_LEN, False),
    'atomic_recovery': (atomic_recovery, RECOVERY_LEN, False),
    'atomic_death': (atomic_death, DEATH_LEN, False),
}


def g_animations(bones):
    with open(KG_ANIMS) as f:
        out = json.load(f)
    for name, (fn, length, loop) in G_CLIPS.items():
        out['animations']['animation.g_ghidorah.' + name] = mg.bake(fn, length, loop, bones, None, mg.FPS)
    return out


def t_animations(bones):
    clip = mg.bake(transform, TRANSFORM_LEN, False, bones, None, mg.FPS)
    return {'format_version': '1.8.0', 'animations': {TRANSFORM: clip}}


# ---------------------------------------------------------------- it all
def main():
    m = build()
    used = mg.layout(m)
    kg_tex, _ = mg.paint(m)
    with palette():
        g_tex, g_eyes = mg.paint(m)
    glow = paint_glow(m, g_eyes, ENERGY)
    cracks = paint_cracks(m, None)
    union = geo_of(m, 'geometry.king_ghidorah_g_transformation', lambda n: True)
    g_geo = geo_of(m, 'geometry.g_ghidorah', is_g)
    for path, geo in ((T_GEO, union), (G_GEO, g_geo)):
        with open(path, 'w') as f:
            json.dump(geo, f, separators=(',', ':'))
            f.write('\n')
    kg_tex.save(T_TEX)
    g_tex.save(G_TEX)
    glow.save(G_GLOW)
    cracks.save(G_CRACKS)
    ub = union['minecraft:geometry'][0]['bones']
    with open(G_ANIMS, 'w') as f:
        json.dump(g_animations(g_geo['minecraft:geometry'][0]['bones']), f, separators=(',', ':'))
        f.write('\n')
    with open(T_ANIMS, 'w') as f:
        json.dump(t_animations(ub), f, separators=(',', ':'))
        f.write('\n')
    n_union = sum(len(b.get('cubes', [])) for b in ub)
    n_g = sum(len(b.get('cubes', [])) for b in g_geo['minecraft:geometry'][0]['bones'])
    print('union %d bones %d cubes; G-Ghidorah %d bones %d cubes; texture rows used %d of %d'
          % (len(ub), n_union, len(g_geo['minecraft:geometry'][0]['bones']), n_g, used, mg.TEX))
    print('King Ghidorah only:', len(KG_ONLY), 'bones; G-Ghidorah only:', len(G_ONLY), 'bones;', len(PLATE_ORDER), 'plates')
    return m


if __name__ == '__main__':
    main()
