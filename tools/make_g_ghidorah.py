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
atomic_death (8 s), atomic_clash_charge (15.1 s).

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
G_STRIKES = os.path.join(ASSETS, 'g_ghidorah', 'strikes.json')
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
# (its top low behind the nose: his eyes sit on the front of the cranium, over it, in the open)
G_SKULL = [(-12.6, -8.4, 4.35, 3.55), (-16.2, -12.6, 3.95, 3.5), (-19.0, -16.2, 3.55, 3.45)]
G_JAW = [(-18.8, -16.0, 3.1), (-16.0, -12.4, 3.55), (-12.4, -8.4, 3.85), (-8.4, -4.0, 4.05)]
G_EYE = (3.3, 4.62, -10.7)
G_EYE_OUT = 30.0            # (degrees out of straight ahead, as King Ghidorah's 28)
G_EYE_SIZE = (1.42, 0.8)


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
    B((-3.2 * wk, lip + 0.45, -19.45), (6.4 * wk, 2.9, 0.55), 'face')                 # its flat front
    B((-2.6 * wk, lip, -19.5), (5.2 * wk, 0.9, 0.6), 'lip')
    # inside his cheeks, dark walls down to his jaw
    for sgn in (-1.0, 1.0):
        for z0, z1 in ((-15.6, -12.0), (-12.0, -5.4)):
            hw = min(g_skull_half(z0 + 0.1), g_skull_half(z1 - 0.1)) * wk - 1.0
            B((sgn * hw - 0.1, jaw_top + 0.05, z0), (0.2, lip - jaw_top - 0.05, z1 - z0), 'mouth')
    # the nose: broad, flat nostrils at the top of its front, under a heavy bridge; bony bumps up the bridge
    for sgn in (-1.0, 1.0):
        C((sgn * 1.55, 2.75, -19.25), (1.3, 0.7, 0.9), 'nostril', (0, sgn * 14, 0))
        C((sgn * 1.55, 3.35, -19.05), (1.8, 0.5, 1.4), 'brow', (-6, sgn * 14, 0))
    R((0.0, 3.65, -18.8), (0.0, 5.1, -11.2), 2.4 * wk, 0.95, 'brow')
    for k, z in enumerate((-17.6, -15.8, -14.0, -12.4)):
        B((-0.7, 4.1 + 0.3 * k, z), (1.4, 0.55, 1.2), 'armor')
    for k in range(6):
        sgn = 1.0 if k % 2 else -1.0
        z = -18.0 + 1.3 * k + rng.uniform(-0.2, 0.2)
        x = g_skull_half(z) * wk - 0.9
        B((sgn * x - 0.4, 3.45, z), (0.8, 0.5, 0.9), 'armor', (0, sgn * 10, 0))
    # the eyes: as much of them to be seen as of King Ghidorah's (his are half hidden under his brows; these are in the
    # open, on the front corners of the cranium over the muzzle, so the eyes themselves are smaller); dark sockets round
    # them, a heavy lid over, a lighter one under
    for sgn in (-1.0, 1.0):
        e = np.array((sgn * G_EYE[0] * wk, G_EYE[1], G_EYE[2]))
        out = math.radians(G_EYE_OUT)
        look = np.array((sgn * math.sin(out), 0.0, -math.cos(out)))
        R(e - look * 0.15, e - look * 2.6, 2.0, 1.25, 'socket')
        eye = R(e, e - look * 0.6, *G_EYE_SIZE, 'eye')
        eye['head_x'] = float(P[0])
        R(e + (0, 0.62, 0) + look * 0.2, e + (0, 0.62, 0) - look * 1.6, 2.5, 0.5, 'brow')       # the heavy upper lid
        R(e + (0, -0.6, 0) + look * 0.08, e + (0, -0.6, 0) - look * 1.4, 2.2, 0.36, 'face')     # the lower
    # the brows: thick, low ridges over the eyes (a frown: low at the bridge, up and back outwards), meeting in a bulge
    bw = v['brow']
    for sgn in (-1.0, 1.0):
        R((sgn * 0.8, 5.75, -11.9), (sgn * 4.9 * wk, 6.75, -8.6), 2.1 * bw, 1.25 * bw, 'brow', across=(0, 0, 1))
        R((sgn * 4.7 * wk, 6.5, -9.0), (sgn * 4.8 * wk, 5.9, -4.6), 2.2 * bw, 1.6 * bw, 'brow')
        R((sgn * 4.6 * wk, 5.6, -5.0), (sgn * 4.3 * wk, 5.7, -0.8), 2.4 * bw, 1.9 * bw, 'brow')
    C((0.0, 5.7, -11.3), (2.5 * bw, 1.5 * bw, 2.4), 'brow', (-8, 0, 0))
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


# his dorsal plates: (where along his back: degrees round SPINE from straight up, towards his tails; height); the middle
# row's largest from his shoulders to the middle of his back, the rows either side smaller and leaning out
PLATES_MIDDLE = [(-6.0, 15.6), (5.0, 26.4), (17.0, 31.2), (31.0, 28.8), (52.0, 22.8), (78.0, 16.8), (104.0, 12.0)]
PLATES_SIDE = [(0.0, 12.0), (12.0, 18.0), (26.0, 19.2), (42.0, 15.6), (64.0, 12.0), (88.0, 9.0)]
SPINE = (40.0, 4.0)     # (y, z in the middle of him: his back's an arc round it from his neck to his tails)
SIDE_X = 4.6
TAIL_PLATES = [8.0, 7.0, 6.0, 5.0, 4.2, 3.4]
PLATE_ORDER = []       # (in the order they erupt)
PLATE_UP = {}          # (which way each points: it punches up out of him that way)


class Skin:
    """The outside of some of his bones' cubes in his bind pose: where a ray first meets them."""

    def __init__(self, m, bones):
        mats = rp.bone_matrices(m.bones)
        self.cubes = []
        for bn in bones:
            for c in m.by_name[bn]['cubes']:
                if c['kind'] in ('dorsal', 'spike', 'horn', 'membrane'):
                    continue
                C = mats[bn]
                if 'rotation' in c:
                    px, py, pz = c['pivot']
                    rx, ry, rz = c['rotation']
                    C = C @ rp.about_pivot([-px, py, pz], rp.rot_matrix(math.radians(-rx), math.radians(-ry), math.radians(rz)))
                o, s = np.asarray(c['origin'], float), np.asarray(c['size'], float)
                lo = np.array([-(o[0] + s[0]), o[1], o[2]])
                self.cubes.append((bn, np.linalg.inv(C), lo, lo + s))

    def cast(self, origin, d):
        """(the point, the bone) a ray from origin towards d first meets, or None."""
        flip = np.array([-1.0, 1.0, 1.0])
        o, d = np.asarray(origin, float) * flip, mg.unit(np.asarray(d, float)) * flip
        best = None
        for bn, inv, lo, hi in self.cubes:
            oo, dd = (inv @ np.append(o, 1.0))[:3], inv[:3, :3] @ d
            dd = np.where(np.abs(dd) < 1e-9, 1e-9, dd)
            a, b = (lo - oo) / dd, (hi - oo) / dd
            t0, t1 = np.minimum(a, b).max(), np.maximum(a, b).min()
            if 0.0 < t0 <= t1 and (best is None or t0 < best[0]):
                best = (t0, bn)
        return None if best is None else ((o + d * best[0]) * flip, best[1])


def seat(skin, x, deg, W, D):
    """Where a plate W across, D deep stands on his back at `deg` round SPINE: (its foot, its frame, the bone it's on).
    Its foot is sunk to the lowest of what's under its corners, so no edge of it stands clear of him."""
    r = math.radians(deg)
    n = np.array([0.0, math.cos(r), math.sin(r)])
    along = np.array([0.0, -math.sin(r), math.cos(r)])
    out = np.array([x, SPINE[0], SPINE[1]]) + n * 80.0
    top, bone = skin.cast(out, -n)
    lowest = 0.0
    for dx in (-0.6, 0.0, 0.6):
        for dz in (-0.45, 0.0, 0.45):
            hit = skin.cast(out + np.array([dx * W, 0.0, 0.0]) + along * dz * D, -n)
            if hit is not None:
                lowest = max(lowest, float(np.dot(top - hit[0], n)))
    base = top - n * (min(lowest, 4.0) + 0.6)
    # (more upright than his back is, where it slopes away; leaning out, off the middle)
    u = math.radians(12.0 + 0.8 * deg)
    lean = math.radians(20.0) * (0.0 if x == 0.0 else math.copysign(1.0, x))
    fr = Frame((math.sin(lean), math.cos(lean) * math.cos(u), math.cos(lean) * math.sin(u)), (0.0, -math.sin(u), math.cos(u)))
    return base, fr, bone


def rise_of(name):
    """How far a plate punches up."""
    return 1.6 if name.startswith('gplate_t') else 4.0 if name.startswith('gplate_m_') else 3.0


ROOTS = {}


def check_rooted():
    """Every plate on his back in him, all four corners of its foot, punched all the way up as well as at rest."""
    for name, (skin, base, fr, hw, hd, deep) in ROOTS.items():
        for k in (0.0, 1.0):
            foot = base - fr.up * (deep - rise_of(name) * k)
            for a in (-1, 1):
                for b in (-1, 1):
                    corner = foot + fr.out * hw * a + fr.back * hd * b
                    n = np.array([0.0, corner[1] - SPINE[0], corner[2] - SPINE[1]])
                    r = float(np.linalg.norm(n))
                    n /= r
                    hit = skin.cast(np.array([corner[0], SPINE[0], SPINE[1]]) + n * 80.0, -n)
                    out = r - float(np.dot(hit[0] - np.array([corner[0], SPINE[0], SPINE[1]]), n)) if hit else 99.0
                    if out > 0.5:
                        raise SystemExit('%s stands %.1f clear of his back (punched %.0f)' % (name, out, k))


def plates(m):
    """His crystalline dorsal plates (Godzilla Minus Zero's formations: make_minus_zero_dorsals), each on its own bone."""
    skin = Skin(m, ('pelvis', 'torso', 'chest'))
    seed = 1200
    for row, x, table in (('m', 0.0, PLATES_MIDDLE), ('r', -SIDE_X, PLATES_SIDE), ('l', SIDE_X, PLATES_SIDE)):
        for i, (deg, H) in enumerate(table):
            W = 2.6 if row == 'm' else 1.8
            D = 5.0 if row == 'm' else 3.6
            base, fr, parent = seat(skin, x, deg, W, D)
            name = m.bone('gplate_%s_%d' % (row, i + 1), parent, base)
            G_ONLY.add(name)
            PLATE_ORDER.append(name)
            PLATE_UP[name] = fr.up
            seed += 7
            mzd.formation(m, name, fr, base, H, W, D, seed, lean=12.0, branches=3 if H >= 14 else 2, smalls=2 if H >= 14 else 1)
            # (its root's foot, deep enough in him that it's still in him with the plate punched all the way up)
            deep = rise_of(name) + 1.6
            c = m.rod(name, base - fr.up * deep, base, W * 1.3, D * 0.8, 'dorsal', across=fr.out)
            c['swatch'] = 'root'
            ROOTS[name] = (skin, base, fr, W * 0.65, D * 0.4, deep)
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
            PLATE_UP[name] = upv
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


def stance_still(wings=1.0):
    """His stance at his idle's start, without its tails (each clip sways them its own way from where they are there), his
    wings planted in front of him (or so much of the way there: the rest is the clip's)."""
    p = Pose()
    mg.stance(p, 0.0, mg.IDLE_LEN, wings)
    return p


CHARGE_LEN = 8.0        # 160 ticks (GGhidorahEntity.CHARGE_TICKS)
FIRE_LEN = 5.0          # (stretched over his beams, however long they fire: gGhidorahAtomicBreathDurationTicks, 100 by default)
RECOVERY_LEN = 4.0      # 80 ticks
DEATH_LEN = 8.0         # 160 ticks
SECOND_AT = 6.0         # ...Minus Zero's second beam on him from here (GGhidorahEntity.SECOND_PUSH_TICKS before the end)
WHIP_DROP = -17.0                          # (degrees his tails drop from their roots as they sweep: a few units over the ground)
LOW_BITE_LEN = 1.3
LOW_BITE_SNAP = 0.62     # (his jaws shut as in his other bites: KingGhidorahEntity.BITE_SNAP_AT)
CLASH_LEN = 15.1        # 302 ticks (GodzillaEntity.BEAM_START_TICK less GGhidorahEntity.FIRES_BEFORE)
INHALE_AT = 11.7        # ...breathing in from here (GGhidorahEntity.INHALE_TICKS, 68, before the end)


# his plates punching up out of him as he charges, as Godzilla's do: each in turn from his tails' ends up his tails and
# his back to his shoulders, thrown up in 0.15 s, settling a little, held out while he fires, slammed back in after
PUNCH_FROM, PUNCH_TAILS, PUNCH_BACK, PUNCH_TO = 0.4, 2.6, 3.0, 6.6      # (GGhidorahRenderer's plates light at these)


def punch_times():
    """When each plate punches up in his charge (seconds)."""
    times = {}
    for name in PLATE_ORDER:
        i = int(name.rsplit('_', 1)[1]) - 1
        if name.startswith('gplate_t'):
            times[name] = PUNCH_TAILS - (PUNCH_TAILS - PUNCH_FROM) * i / (len(TAIL_PLATES) - 1)
        elif name.startswith('gplate_m_'):
            times[name] = PUNCH_TO - (PUNCH_TO - PUNCH_BACK) * i / (len(PLATES_MIDDLE) - 1)
        else:
            times[name] = PUNCH_TO - (PUNCH_TO - PUNCH_BACK) * (i + 0.5) / (len(PLATES_MIDDLE) - 1)
    return times


def punched(p, name, k):
    """A plate k (0-1) of the way punched up out of him."""
    p.add(name, 'position', [float(v) for v in PLATE_UP[name] * rise_of(name) * k])


def punch(u):
    """How far up a plate is u seconds after it's thrown: up in 0.15 s, back a little, held."""
    if u <= 0.0:
        return 0.0
    if u < 0.15:
        return u / 0.15
    return 1.0 - 0.13 * smooth((u - 0.15) / 0.1)


PUNCH_HELD = 0.87


def charge_gape(t, u):
    """How wide his jaws are (degrees) t seconds into a charge, u of it done: open in a second and a half, wider and wider."""
    return smooth((t - 0.2) / 1.5) * (30.0 + 16.0 * smooth(u))


def atomic_charge(t):
    """His triple atomic breath charging (8 s): from his stance, his chest swelling in deeper breaths, his three heads
    drawing back and up out of step, necks coiling under the strain, his wings spreading and quivering, his tails
    thrashing; his jaws hanging wide open from the start of it, wider as it builds (the blue light in them is the
    renderer's); at the end his heads come down level, aimed (the renderer lights his plates through it)."""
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
        mg.head_look(p, h, -24 * back + 8 * aim + 1.5 * tremor, SIDE[h] * 6 * back, 0, jaw=charge_gape(t - 0.25 * k, u) + 2.5 * tremor * back)
    mg.tails(p, t, CHARGE_LEN, 3.0 + 6 * build, 3, low=4.0)       # (at 0: his idle's tails)
    for name, at in punch_times().items():
        punched(p, name, punch(t - at))
        # (each throw of a plate jolting his back)
        p.rot('chest', -0.6 * math.exp(-((t - at - 0.15) / 0.1) ** 2))
    return p


def fire_spread(t):
    """How far his wings are flung open, firing."""
    return smooth(t / 0.35) * (1.0 - 0.15 * smooth((t - 4.75) / 0.25))


def atomic_fire_pose(p, t, unstable):
    """Firing (5 s), its recoil more than he can hold: his necks thrown back as the beams burst out, his wings flung open
    and his tails pressed down to brace him; then (0.75) his chest shaking as he fights it; then (2) losing it, forced
    back on his heels, his wings shuddering; at the last (4) all of him strained to the limit; and as they go out he
    lurches forward, the pressure gone. (Where each head points is GGhidorahModel's, by the beams' own recoil. Steady
    beams, he only braces.)"""
    k_ = 1.0 if unstable else 0.25
    kick = window(t, 0.0, 0.12, 0.25, 0.8)
    fight = smooth((t - 0.6) / 1.2) * k_
    loss = smooth((t - 2.0) / 1.4) * k_
    limit = smooth((t - 4.0) / 0.6) * k_
    lurch = smooth((t - 4.75) / 0.25)
    held = 1.0 - lurch
    shake = math.sin(TAU * 6.7 * t) * (0.4 * fight + 0.7 * loss + 0.9 * limit) * held
    slow = math.sin(TAU * 0.55 * t + 0.6) * (0.5 * fight + 1.2 * loss) * held
    mg.crouch(p, 0.12 * kick + 0.15 * fight + 0.13 * loss)
    mg.blend_wings(p, [(mg.SPREAD, fire_spread(t))])
    p.sym('wing_shoulder', -5 * kick - 6 * loss - 4 * limit, 5 * loss, 5 * kick + 3.5 * shake + 3 * slow)
    p.sym('wing_fore', 0, 0, -3 * loss + 2.5 * shake)
    p.rot('torso', -5 * kick - 4 * loss - 3 * limit + 1.2 * slow + 11 * lurch, 1.6 * slow, 0.8 * shake)
    p.rot('chest', -5 * kick - 3 * loss - 2 * limit + 1.5 * shake + 9 * lurch, 1.2 * slow, 1.1 * shake)
    level = 5 * kick + 3.5 * loss + 2.5 * limit         # (what his body's thrown back by, off again up his necks)
    for k, h in enumerate(HEADS):
        own = math.sin(TAU * (0.62 + 0.13 * k) * t + 2.1 * k) * (0.6 * fight + 1.6 * loss + 0.8 * limit) * held
        jolt = math.sin(TAU * (6.3 + 1.1 * k) * t + k) * (0.35 + 0.65 * k_) * held
        whip = window(t, 0.03 * k, 0.12 + 0.03 * k, 0.24 + 0.03 * k, 0.75) if h != 'c' else 0.7 * kick
        out = SIDE[h] * (4 - 9 * loss)
        mg.neck_curl(p, h, [3 + level * 0.5 - 7 * whip + 4 * lurch, 3 + level * 0.5 - 7 * whip + 5 * lurch, 2 - 4 * whip + 2 * own + 4 * lurch,
                            1 + 3 * own, 5 * whip - 2 * own, 2 + 7 * whip - 3 * own, 3 + 6 * whip, 3 + 2 * whip - 3 * lurch],
                     yaw=-out + 7 * own, roll=5 * own)
        mg.head_look(p, h, 6 + 1.2 * jolt + 6 * lurch, 0.6 * jolt * SIDE[h], 2 * own, jaw=62 + 3 * jolt - 20 * lurch)
    # (his tails driven down into the ground behind him, their ends lashing at it, each on its own)
    mg.tails(p, t, FIRE_LEN, 2.5 + 3.5 * loss * held, 4, low=2.0 + 4.0 * smooth(t / 0.3) * (1 - 0.5 * lurch))
    for name in PLATE_ORDER:
        punched(p, name, PUNCH_HELD)


def atomic_fire(t):
    p = stance_still(1.0 - fire_spread(t))
    atomic_fire_pose(p, t, False)
    return p


def atomic_fire_unstable(t):
    p = stance_still(1.0 - fire_spread(t))
    atomic_fire_pose(p, t, True)
    return p


def tail_whip_low(t):
    """King Ghidorah's tail whip, lower: his tails skim the ground, to catch what's on it (they're what strikes: STRIKES)."""
    p = mg.tail_whip(t)
    k = window(t, 0.4, 0.62, 0.95, mg.WHIP_LEN)
    for s_ in ('r', 'l'):
        p.rot('tail_%s_1' % s_, WHIP_DROP * k, 0, 0)
    return p


def low_bite(head):
    """A head's bite at something small on the ground (a villager, a tank): reared back over it, struck right down onto
    it, his chest sunk after it, a shake, and up again (GGhidorahEntity.ACTION_G_BITE)."""
    def bite(t):
        p = Pose()
        side = SIDE[head]
        draw = window(t, 0.0, 0.36, 0.36, LOW_BITE_SNAP)
        down = window(t, 0.32, LOW_BITE_SNAP, 0.92, LOW_BITE_LEN - 0.04)
        worry = window(t, LOW_BITE_SNAP + 0.04, 0.78, 0.9, 1.08) * math.sin(TAU * (t - LOW_BITE_SNAP) / 0.24)
        mg.crouch(p, 1.0 + 0.5 * down)
        mg.wing_pose(p, mg.STANCE)
        p.sym('wing_shoulder', 0, 0, 6 * down)
        mg.breathe(p, t, LOW_BITE_LEN, 1, 0.4)
        jaw = window(t, 0.15, 0.45, 0.52, LOW_BITE_SNAP) * 46 + 8 * window(t, 0.7, 0.78, 0.9, 1.1)
        amounts = [23, 22, 17, 12, 6, 0, -7, -11] if head == 'c' else [25, 24, 19, 13, 7, 0, -7, -11]
        mg.neck_curl(p, head, [a * down + d * draw for a, d in zip(amounts, [-9, -8, -5, -2, 3, 6, 7, 5])],
                     yaw=-side * 14 * down + 12 * worry, roll=8 * worry)
        mg.head_look(p, head, 18 * draw - 30 * down, 5 * worry, 12 * worry, jaw)
        p.add('pelvis', 'position', [0, 0, -3.0 * down])
        p.rot('torso', 8 * down)
        p.rot('chest', 8 * down, -side * 5 * down, 0)
        for other in HEADS:
            if other == head:
                continue
            mg.wander(p, other, t + 0.7 * HEADS.index(other), LOW_BITE_LEN * 4, 0.5)
            away = SIDE[other] if other != 'c' else -SIDE[head]
            mg.neck_curl(p, other, [-7 * down] * 3 + [-2 * down] * 3 + [0, 0], yaw=away * 12 * down)
            mg.head_look(p, other, 6 * down, away * -10 * down, 0, jaw=12 * window(t, 0.3, 0.6, 0.9, 1.2))
        mg.tails(p, t, LOW_BITE_LEN, 3.0, 1, lift=7 * down, low=3.0)
        return p
    return bite


def atomic_recovery(t):
    """After firing (4 s): his necks drop forward, jaws hanging; (1 s) his knees give, his wings sag, his tails drag back
    under him, his plates slammed back in; (2 s) his middle head comes up first, the outer two still hanging, all of him
    heaving for breath; (3 s) they steady, his wings come back, and at the end his stance again."""
    spread = 0.85 - 0.45 * smooth((t - 0.5) / 1.4) - 0.4 * smooth((t - 2.6) / 1.3)
    p = Pose()
    mg.stance(p, t, mg.IDLE_LEN, 1.0 - spread)
    mg.tails(p, t, mg.IDLE_LEN, 3.0, 1, low=4.0)     # (his idle's)
    spent = 1.0 - smooth((t - 2.6) / 1.35)
    # (he's lurching forward already as his beams go out: on down from there)
    fall = (0.8 + 0.2 * smooth(t / 0.45)) * (1.0 - smooth((t - 1.1) / 1.1))
    knees = window(t, 0.7, 1.4, 2.0, 3.3)
    pant = math.sin(TAU * 0.85 * t) * window(t, 0.8, 1.6, 2.8, RECOVERY_LEN)
    drag = window(t, 0.9, 1.6, 2.2, 3.4)
    mg.crouch(p, 0.38 * knees)
    mg.blend_wings(p, [(mg.SPREAD, spread)])
    p.sym('wing_shoulder', 0, 0, -9 * knees)
    p.rot('torso', 11 * fall + 1.5 * pant)
    p.rot('chest', 9 * fall + 3 * knees + 3.5 * pant)
    p.add('chest', 'scale', [1 + 0.035 * pant, 1 + 0.02 * pant, 1 + 0.04 * pant])
    for k, h in enumerate(HEADS):
        up = 2.0 if h == 'c' else 2.75 + 0.12 * k          # (when it begins to come up)
        hang = (0.5 + 0.5 * smooth((t - 0.05 * k) / 0.6)) * (1.0 - smooth((t - up) / (RECOVERY_LEN - 0.15 - up)))
        shake = math.sin(TAU * 2.4 * t + k * 1.3) * window(t, up, up + 0.25, up + 0.55, up + 0.9)
        mg.neck_curl(p, h, [6 * hang, 7 * hang, 7 * hang, 5 * hang, 4 * hang, 2 * hang, 1 * hang, 0],
                     yaw=SIDE[h] * 7 * hang + 3 * shake)
        mg.head_look(p, h, -10 * hang + 2.5 * pant, 7 * shake, 4 * shake + 5 * SIDE[h] * hang,
                     jaw=max(0.0, 26 * hang + 16 * (1 - smooth(t / 0.7)) + 5 * pant * (0.4 + 0.6 * spent)))
    for s_ in ('r', 'l'):
        for i in range(mg.TAIL_SEGS):
            p.rot('tail_%s_%d' % (s_, i + 1), (3 if i < 3 else -1.0) * drag, 0, 0)
    # (his plates slammed back in, all of them, a little deeper than they stand, and out to it)
    at = 0.9
    for name in PLATE_ORDER:
        punched(p, name, PUNCH_HELD * (1 - smooth((t - at) / 0.12)) - 0.12 * window(t, at + 0.06, at + 0.12, at + 0.13, at + 0.3))
    return p


def atomic_clash_charge(t):
    """Charging in answer to Godzilla Minus Zero's breath (15.15 s, CLASH_LEN: GGhidorahEntity.answerBreath): his
    ordinary charge, his plates punching up through it, then braced, glaring, his heads weaving; then (from INHALE_AT)
    one long breath in: heads drawn back and up, chest swelling; his jaws hang wide open all through it, wider as he
    breathes in (the blue light in them is the renderer's); at the very last his heads snap down level at him, jaws as
    wide as they go."""
    build = smooth(t / 6.0)
    inhale = smooth((t - INHALE_AT) / (CLASH_LEN - INHALE_AT - 0.35))
    snap = smooth((t - (CLASH_LEN - 0.3)) / 0.25)
    p = stance_still()
    back = max(smooth(t / 3.0) * (1.0 - smooth((t - 7.0) / 1.5)) * 0.8, inhale) * (1.0 - snap)
    spread = smooth((t - 0.8) / 2.2)
    mg.blend_wings(p, [(mg.SPREAD, spread * (0.7 + 0.2 * inhale))])
    p.sym('wing_shoulder', 0, 0, (2 + 3 * build) * math.sin(TAU * t * 0.8) * spread + 1.5 * math.sin(TAU * t * 5) * inhale)
    p.rot('chest', -4 * build * math.sin(TAU * t * 0.4) * (1 - inhale) - 8 * inhale * (1 - snap) - 2 * build)
    swell = 0.03 * build + 0.07 * inhale * (1 - 0.6 * snap)
    p.add('chest', 'scale', [1 + swell, 1 + swell * 0.6, 1 + swell])
    p.rot('torso', -3 * build - 3 * inhale * (1 - snap) + 4 * snap)
    for k, h in enumerate(HEADS):
        weave = math.sin(TAU * (0.35 + 0.07 * k) * t + 2.1 * k) * build * (1 - inhale)
        tremor = math.sin(TAU * (7 + k) * t + k) * (0.4 * build + 0.6 * inhale)
        mg.neck_curl(p, h, [-5 * back, -6 * back, -6 * back, -4 * back + weave, -2 * back + 2 * weave, 2 * back + 3 * snap,
                            3 * back + 3 * snap, 4 * back + 3 * snap], yaw=SIDE[h] * (12 * back - 4 * snap) + 5 * weave,
                     roll=SIDE[h] * 5 * back)
        gape = charge_gape(t - 0.25 * k, 0.4 * build + 0.6 * inhale)
        jaw = (gape + 2 * abs(weave) + 0.8 * tremor * smooth(t / 1.5)) * (1 - snap) + 62 * snap
        mg.head_look(p, h, -20 * back + 4 * weave + 6 * snap + 1.2 * tremor, SIDE[h] * 5 * back + 4 * weave, 0, jaw=max(0.0, jaw))
    mg.tails(p, t, CLASH_LEN, 3.0 + 5 * build, 5, low=4.0)
    for name, at in punch_times().items():
        punched(p, name, punch(t - at))
        p.rot('chest', -0.6 * math.exp(-((t - at - 0.15) / 0.1) ** 2))
    return p


def atomic_death(t):
    """Killed by Godzilla Minus Zero's atomic breath (8 s: GGhidorahEntity.pushBack): struck in the chest as he fires,
    he's driven back on his feet, dug in and leaning into it, his wings flung forward and shaking, tails streaming out
    ahead of him, his heads thrown back with their beams still tearing out of them (GGhidorahModel turns each to where
    its beam goes, up into the sky: here they're level, whatever his body does). From SECOND_AT the second beam folds
    him up and carries him off, his feet dragging, stiffening, until he blows apart."""
    p = Pose()
    hit = smooth(t / 0.25)
    second = smooth((t - SECOND_AT) / 0.3)
    worse = smooth(t / SECOND_AT)                   # (more than he can stand, more and more)
    limp = smooth((t - (DEATH_LEN - 0.45)) / 0.3)    # (nothing left holding his wings up, just before he goes)
    mg.crouch(p, 1.0 + 0.3 * hit + 0.25 * worse * (1.0 - second) - 0.8 * second)
    heave = math.sin(TAU * 1.1 * t) * (1.0 - second)
    shake = math.sin(TAU * 7.3 * t) * (0.2 * hit + 0.45 * worse + 0.6 * second)
    mg.blend_wings(p, [(mg.STANCE, 1.0 - hit), (mg.SPREAD, hit)])
    p.sym('wing_shoulder', -6 * hit - 9 * worse - 10 * second, 5 * worse + 10 * second, (8 * hit + 3 * heave + 4 * shake) * (1 - limp) - 26 * limp)
    # (forced back at every joint: further than they're made to go)
    p.sym('wing_upper', -6 * worse - 7 * second, 0, 3 * shake - 14 * limp)
    p.sym('wing_fore', -7 * worse - 9 * second, 0, 4 * shake + 24 * limp)
    p.sym('wing_hand', -5 * worse - 8 * second, 0, 0)
    torso = -6 * hit - 5 * worse - 11 * second + 1.5 * heave + 1.2 * shake
    chest = -6 * hit - 4 * worse - 7 * second + 1.5 * heave + 1.6 * shake
    p.rot('torso', torso)
    p.rot('chest', chest)
    p.add('chest', 'scale', [1 + 0.05 * second, 1 + 0.03 * second, 1 + 0.05 * second])
    level = -(torso + chest)       # (what his body's thrown back by, taken off again up his necks)
    for k, h in enumerate(HEADS):
        thrash = math.sin(TAU * (0.9 + 0.2 * k) * t + 1.7 * k) * hit
        strain = math.sin(TAU * (5.1 + 0.7 * k) * t + k) * (0.6 * worse + 0.8 * second)
        mg.neck_curl(p, h, [level * 0.25 + 3 * thrash, level * 0.25 + 3 * thrash, level * 0.2 + 1.5 * strain, level * 0.15 - 2 * strain,
                            level * 0.15 + 2 * strain, -1.5 * strain, 0, 0],
                     yaw=SIDE[h] * 8 * hit + 5 * thrash, roll=SIDE[h] * 5 * thrash)
        mg.head_look(p, h, 4 * shake, 2 * shake, 3 * thrash, jaw=64 + 4 * shake)
    for name in PLATE_ORDER:
        punched(p, name, PUNCH_HELD)
    # (both tails dug in to anchor him, one letting go and then the other; streaming out ahead of him by the second beam)
    mg.tails(p, t, DEATH_LEN, 2.0 + 4.0 * worse * (1.0 - second) + 1.5 * abs(shake), 6, lift=8.0 * second, low=6.5 * hit * (1.0 - second))
    for s_, from_ in (('r', 3.2), ('l', 4.6)):
        slip = window(t, from_, from_ + 0.25, from_ + 0.5, from_ + 1.0) * (1.0 - second)
        for i in range(4):
            p.rot('tail_%s_%d' % (s_, i + 1), 5 * slip, (3 if s_ == 'r' else -3) * slip, 0)
    return p


# --- King Ghidorah's transformation into him (20 s)
TRANSFORM_LEN = 20.0
FACE_AT = {'c': 15.0, 'l': 15.2, 'r': 15.4}
FACE_LEN = 1.6
PLATES_FROM, PLATES_PACE = 9.0, 0.55         # (KingGhidorahEntity.G_PLATE_SURGES, GTransformRenderer.plateTime)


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
        times[n] = PLATES_FROM + PLATES_PACE * 0.42 * i
    for n in sides:
        i = int(n.rsplit('_', 1)[1]) - 1
        times[n] = PLATES_FROM + PLATES_PACE * (1.4 + 0.4 * i + (0.15 if n.startswith('gplate_l_') else 0.0))
    for n in tails_:
        i = int(n.rsplit('_', 1)[1]) - 1
        times[n] = PLATES_FROM + PLATES_PACE * (3.2 + 0.25 * i + (0.1 if '_tl_' in n else 0.0))
    return times


def transform(t):
    """(20 s) His muscles seize, all at once, and he's stopped dead (0-3); each head in pain of its own (3-6), his gold
    going grey (6-9: the renderer's); his plates tearing out of his back (9-12); his wings forced open, his body arched
    back (12-15); his faces changing (15-17); all three heads thrown up in one strained roar (17-19); and he comes down
    out of it into his stance, his charge beginning from there (19-20)."""
    p = Pose()
    end = smooth((t - 18.8) / 1.15)                  # completion: into his stance
    seize = window(t, 0.0, 0.25, 2.2, 3.3)
    pain = window(t, 2.6, 3.4, 5.6, 7.0)
    writhe = window(t, 5.5, 7.0, 11.5, 12.6)
    burst = window(t, 11.8, 13.2, 14.6, 15.6)
    roar_ = window(t, 17.0, 17.5, 18.5, 19.2)
    rest = stance_pose(0.0)
    # (his stance, crouched lower in his pain, writhing; at the end his stance exactly)
    mg.crouch(p, 1.0 + 0.4 * seize + 0.3 * pain - 0.45 * burst - 0.3 * roar_)
    mg.blend_wings(p, [(mg.STANCE, 1.0 - 0.95 * burst - 0.35 * roar_), (mg.SPREAD, 0.95 * burst + 0.35 * roar_)])
    clench = math.sin(TAU * 4.3 * t) * seize * 0.5          # (every muscle trembling, going nowhere)
    spasm = math.sin(TAU * 1.7 * t) * pain + 0.5 * math.sin(TAU * 1.1 * t + 1.0) * writhe + clench
    p.sym('wing_shoulder', 0, 0, -7 * seize + 2 * clench + 4 * writhe * spasm + 4 * burst * math.sin(TAU * 3.1 * t))
    p.sym('wing_fore', 0, 0, 5 * seize)
    # each plate's surge arching his back
    arch = 0.0
    for name, at in plate_times().items():
        arch += math.exp(-((t - at - 0.2) / 0.14) ** 2)
    arch = min(1.0, arch) * window(t, 8.8, 9.1, 12.0, 12.6)
    p.rot('torso', 6 * seize + 5 * spasm - 9 * arch - 17 * burst - 8 * roar_)
    p.rot('chest', 7 * seize + 4 * spasm - 7 * arch - 13 * burst - 7 * roar_)
    p.rot('pelvis', 2 * spasm)
    for k, h in enumerate(HEADS):
        th = math.sin(TAU * (0.75 + 0.22 * k) * t + 2.1 * k)
        face = window(t, FACE_AT[h] - 0.3, FACE_AT[h] + 0.2, FACE_AT[h] + FACE_LEN - 0.3, FACE_AT[h] + FACE_LEN + 0.4)
        shake = math.sin(TAU * 4.6 * t + k) * face
        k_ = pain * 1.25 + writhe * 0.55 + burst * 0.4
        mg.neck_curl(p, h, [7 * seize + 6 * k_ * th - 4 * roar_, 7 * seize + 5 * k_ * th - 5 * roar_, 5 * seize + 3 * k_ - 5 * roar_, 2 * k_ * th - 3 * roar_,
                            -5 * seize - 3 * k_ * th, -7 * seize - 4 * k_ * th + 6 * face, -6 * seize + 4 * face, -3 * seize + 3 * face],
                     yaw=SIDE[h] * (20 * k_ * th - 8 * seize + 10 * roar_) + 10 * (1 if h == 'c' else 0) * k_ * th + 14 * shake, roll=12 * k_ * th)
        mg.head_look(p, h, -8 * seize - 18 * k_ * abs(th) + 14 * face + 4 * shake + 16 * roar_ + 2 * clench,
                     10 * shake, 8 * shake + 2 * roar_ * math.sin(TAU * 4.1 * t + k),
                     jaw=max(0.0, 6 * seize + 40 * pain * abs(th) + 20 * burst + 26 * face * (1 - roar_) + 46 * roar_))
    mg.tails(p, t, TRANSFORM_LEN, 4.0 * (1 - seize) + 8 * (pain + writhe) + 3 * burst, 7, lift=3 * arch + 4 * burst - 3 * seize, low=4.0)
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
    s = shrink(t, 8.8, 10.6)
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
    'tail_whip': (tail_whip_low, mg.WHIP_LEN, False),
    'bite_low_c': (low_bite('c'), LOW_BITE_LEN, False),
    'bite_low_r': (low_bite('r'), LOW_BITE_LEN, False),
    'bite_low_l': (low_bite('l'), LOW_BITE_LEN, False),
    'atomic_charge': (atomic_charge, CHARGE_LEN, False),
    'atomic_clash_charge': (atomic_clash_charge, CLASH_LEN, False),
    'atomic_fire': (atomic_fire, FIRE_LEN, False),
    'atomic_fire_unstable': (atomic_fire_unstable, FIRE_LEN, False),
    'atomic_recovery': (atomic_recovery, RECOVERY_LEN, False),
    'atomic_death': (atomic_death, DEATH_LEN, False),
}


def g_animations(bones):
    with open(KG_ANIMS) as f:
        out = json.load(f)
    for name, (fn, length, loop) in G_CLIPS.items():
        out['animations']['animation.g_ghidorah.' + name] = mg.bake(fn, length, loop, bones, None, 20 if 'fire' in name or 'bite' in name or 'death' in name else mg.FPS)
    return out


WHIP_FROM, WHIP_TO = 11, 19                 # (ticks of his whip his tails are sweeping round: GGhidorahStrikes)
TAIL_JOINTS = ('2', '4', '6', '8', '10', 'tip')


def strikes(bones):
    """Where his jaws and his tails are in his bites and his whip, for the server to strike there (GGhidorahStrikes):
    {right, up, ahead} units from his feet; his jaws a tick before they snap shut, as they do, and a tick after; every
    TAIL_JOINTS of his right tail and his left, each tick from WHIP_FROM to WHIP_TO."""
    pivot = {b['name']: b['pivot'] for b in bones}

    def at(fn, seconds, joints):
        pose = fn(seconds)
        mg.solve_webs(bones, pose, {})
        mats = rp.bone_matrices(bones, pose)
        out = []
        for j in joints:
            x, y, z = pivot[j]
            v = mats[j] @ np.array([-x, y, z, 1.0])
            out.append(np.array([v[0], v[1], -v[2]]))
        return out

    def rounded(v):
        return [round(float(c), 1) for c in v]
    jaws = {}
    for h in HEADS:
        for name, fn in (('bite_', mg.CLIPS['bite_' + h][0]), ('bite_low_', G_CLIPS['bite_low_' + h][0])):
            track = []
            for tick in (11, 12, 13):
                # (midway between the end of his snout and that of his lower jaw)
                pose = fn(tick / 20.0)
                mats = rp.bone_matrices(bones, pose)
                x, y, z = pivot['mouth_' + h]
                up, down = (mats[b] @ np.array([-x, y + d, z, 1.0]) for b, d in (('head_' + h, 0.0), ('jaw_' + h, -1.0)))
                v = (up + down) / 2
                track.append(rounded((v[0], v[1], -v[2])))
            jaws[name + h] = track
    tails = [[[rounded(v) for v in at(tail_whip_low, tick / 20.0, ['tail_%s_%s' % (s_, j) for j in TAIL_JOINTS])] for s_ in ('r', 'l')]
             for tick in range(WHIP_FROM, WHIP_TO + 1)]
    # (and where his necks end as he fires, every quarter of a second of it: his beams come from there)
    necks = [[[rounded(v) for v in at(fn, 0.25 * i, ['head_' + h for h in HEADS])] for i in range(int(FIRE_LEN * 4) + 1)]
             for fn in (atomic_fire, atomic_fire_unstable)]
    return {'jaws': jaws, 'tails_from': WHIP_FROM, 'tails': tails, 'fire_necks': necks}


def t_animations(bones):
    clip = mg.bake(transform, TRANSFORM_LEN, False, bones, None, mg.FPS)
    return {'format_version': '1.8.0', 'animations': {TRANSFORM: clip}}


# ---------------------------------------------------------------- it all
def main():
    m = build()
    check_rooted()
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
    if '--models-only' not in sys.argv[1:]:         # (his clips take a minute: they only change if his bones do)
        with open(G_ANIMS, 'w') as f:
            json.dump(g_animations(g_geo['minecraft:geometry'][0]['bones']), f, separators=(',', ':'))
            f.write('\n')
        with open(G_STRIKES, 'w') as f:
            json.dump(strikes(g_geo['minecraft:geometry'][0]['bones']), f, separators=(',', ':'))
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
