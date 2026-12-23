#!/usr/bin/env python3
"""
The scars King Ghidorah's jaws leave on Godzilla Minus Zero, brought down (GodzillaEntity.mauled: a bite, a scar, up to
six; they stay on him when he's up again): each the two curved rows of holes his jaws' teeth made, and the long rips
where they were dragged out of him; dark flesh in the middle of each, torn hide and pale scar tissue at its edges.

    python3 tools/make_bite_scars.py [--preview out.png]

His skin's patches are each used in many places on him, so a scar painted on it would come out all over him. Each is a
decal instead: a picture of its own, laid over whatever of him is there.

writes

    textures/entity/godzilla_minus_zero_scars.png   the six of them, 3 across, 2 down (CELL pixels each)
    models/decals/godzilla_minus_zero_scars.json    for each scar, the pieces of him it lies over (his cubes' faces there,
                                                    cut to its square): {"scars": [{bone: [[x, y, z, u, v, ...], ...]}]},
                                                    in his bones' own space, sixteenths of a block; with its normal first
                                                    (client.render.BiteScars draws them)
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'godzillaminusone')
GEO = os.path.join(ASSETS, 'geo', 'entity', 'godzilla_minus_zero.geo.json')
SKIN = os.path.join(ASSETS, 'textures', 'entity', 'godzilla_minus_zero.png')
SHEET = os.path.join(ASSETS, 'textures', 'entity', 'godzilla_minus_zero_scars.png')
MESH = os.path.join(ASSETS, 'models', 'decals', 'godzilla_minus_zero_scars.json')
CELL = 48
LIFT = 0.07                 # how far off his hide they lie (model units: no flickering with it)
SCAR_BONES = ('Head', 'neck2', 'Neck', 'Chest', 'Metalbody', 'Body', 'Right_arm', 'Left_arm', 'Leg', 'Leg2')

# where (GeckoLib space, his model as it stands: x to his left, y up, his face towards -z), which way out of him, which way
# the rips run (roughly), how big (the jaws' half width, model units), how deep into his hide it reaches
SCARS = [
    ((9.0, 71.0, -14.0), (0.85, 0.35, -0.45), (0.1, -0.75, -0.6), 7.0, 7.0),        # the left of his neck, over his shoulder
    ((-13.0, 62.0, -17.0), (-0.65, 0.1, -0.75), (0.45, -0.85, 0.1), 7.0, 7.0),      # his right shoulder and chest
    ((4.2, 81.5, -29.0), (0.9, 0.35, -0.25), (0.15, -0.55, -0.8), 3.3, 3.5),         # his face: from under his left eye down his snout
    ((13.0, 47.0, -9.0), (0.9, 0.1, -0.45), (-0.15, -0.9, -0.3), 7.5, 8.0),         # his left flank
    ((-14.0, 31.0, -8.0), (-0.85, 0.05, -0.5), (0.2, -0.95, -0.1), 6.5, 8.0),       # his right thigh
    ((3.0, 58.0, -22.0), (0.1, 0.1, -0.99), (-0.65, -0.75, 0.0), 7.0, 7.0),         # across his chest
]
HALF = 1.45                 # half its square's side, as many times its jaws' half width
DOWN = 0.35                 # its middle this much further down the rips than the bite's


def unit(v):
    v = np.array(v, float)
    return v / np.linalg.norm(v)


def frame(scar):
    where, out, along, r, depth = scar
    out = unit(out)
    along = unit(np.array(along, float) - np.dot(along, out) * out)
    return np.array(where, float), out, along, np.cross(out, along), r, depth


def picture(seed):
    """One bite, CELL x CELL: across it (u), down its rips (v)."""
    rng = np.random.default_rng(seed)
    n = CELL
    x = ((np.arange(n) + 0.5) / n * 2 - 1) * HALF
    a, b = np.meshgrid(x, x + DOWN)
    wob = 0.05 * np.sin(b * 9.0 + rng.uniform(0, 6)) + 0.03 * np.sin(b * 21.0 + rng.uniform(0, 6))
    wound = np.full((n, n), -9.0)
    for i in range(-2, 3):
        at = i * 0.42 + rng.uniform(-0.04, 0.04)
        bow = math.sqrt(1.0 - (i / 2.7) ** 2) * 0.66
        for side in (-1.0, 1.0):
            size = rng.uniform(0.1, 0.12) if side < 0 else rng.uniform(0.065, 0.085)
            hole = np.hypot((a - at) / size, (b - side * bow) / (size * 1.35))
            wound = np.maximum(wound, (1.0 - hole) * size / 0.1)
        long = rng.uniform(0.5, 0.9) if i in (-2, 2) else rng.uniform(1.25, 1.95)
        t = (b + bow) / long
        width = rng.uniform(0.075, 0.1) * np.clip(1.0 - np.clip(t, 0.0, 1.0) ** 1.6, 0.0, 1.0)
        rip = np.where((t > 0.0) & (t < 1.0), (width - np.abs(a - at * (1.0 + 0.18 * t) - wob)) / 0.1, -9.0)
        wound = np.maximum(wound, rip)
    grain = rng.uniform(0.82, 1.12, (n, n))
    img = np.zeros((n, n, 4))
    open_ = wound > 0.0
    deep = np.clip(wound / 0.75, 0.0, 1.0)
    flesh = np.array([104.0, 30.0, 25.0]) * (1 - deep)[..., None] + np.array([38.0, 9.0, 9.0]) * deep[..., None]
    k = np.clip((wound + 0.45) / 0.45, 0.0, 1.0)            # the rim: swollen, pale at the wound, ragged further out
    rim = (~open_) & (k > 0.0) & (rng.random((n, n)) < 0.25 + 0.9 * k)
    hide = np.array([58.0, 45.0, 41.0]) * (1 - k)[..., None] + np.array([116.0, 84.0, 74.0]) * k[..., None]
    img[..., :3] = np.where(open_[..., None], flesh, hide) * grain[..., None]
    img[..., 3] = np.where(open_, 255.0, np.where(rim, 120.0 + 120.0 * k, 0.0))
    img[0, :, 3] = img[-1, :, 3] = img[:, 0, 3] = img[:, -1, 3] = 0.0
    return np.clip(img, 0, 255).astype(np.uint8)


def clip(poly):
    """A polygon of (x, y, z, u, v) cut to u and v from 0 to 1."""
    for axis, keep in ((3, 1.0), (3, -1.0), (4, 1.0), (4, -1.0)):
        out = []
        for i, p in enumerate(poly):
            q = poly[(i + 1) % len(poly)]
            dp = p[axis] if keep > 0 else 1.0 - p[axis]
            dq = q[axis] if keep > 0 else 1.0 - q[axis]
            if dp >= 0:
                out.append(p)
            if (dp >= 0) != (dq >= 0):
                out.append(p + (q - p) * (dp / (dp - dq)))
        poly = out
        if len(poly) < 3:
            return []
    return poly


def pieces(bones, tw, th, scar):
    """What of him a scar lies over: (bone, corners[4] in the bone's space, uvs[4] in the scar's square, normal)."""
    where, out, along, across, r, depth = frame(scar)
    mats = rp.bone_matrices(bones)
    half = HALF * r
    for b in bones:
        if b['name'] not in SCAR_BONES:
            continue
        M = mats[b['name']]
        for c in b.get('cubes', []):
            C = np.eye(4)
            if 'rotation' in c:
                px, py, pz = c.get('pivot', [0, 0, 0])
                rx, ry, rz = c['rotation']
                C = rp.about_pivot([-px, py, pz], rp.rot_matrix(math.radians(-rx), math.radians(-ry), math.radians(rz)))
            local = [(C @ np.c_[corners, np.ones(4)].T).T[:, :3] for _, corners, _ in rp.face_list(c, tw, th)]
            if not local:
                continue
            centre = np.mean([p.mean(0) for p in local], axis=0)
            for p4 in local:
                e = np.cross(p4[1] - p4[0], p4[3] - p4[0])
                if np.linalg.norm(e) < 1e-6:
                    continue
                n = unit(e)
                if np.dot(n, p4.mean(0) - centre) < 0:
                    n = -n
                world = (M @ np.c_[p4, np.ones(4)].T).T[:, :3]
                facing = (M[:3, :3] @ n) @ out
                if facing < 0.2:
                    continue
                d = world - where
                h = d @ out
                if h.max() < -depth or h.min() > depth:
                    continue
                uv = np.stack([(d @ across) / (2 * half) + 0.5, (d @ along - DOWN * r) / (2 * half) + 0.5], -1)
                if uv[:, 0].max() < 0 or uv[:, 0].min() > 1 or uv[:, 1].max() < 0 or uv[:, 1].min() > 1:
                    continue
                yield b['name'], p4 + n * LIFT, uv, n


def main(argv):
    bones, tw, th = rp.load_geo(GEO)
    sheet = np.zeros((2 * CELL, 3 * CELL, 4), np.uint8)
    data = {'scars': []}
    drawn = []
    for i, scar in enumerate(SCARS):
        col, row = i % 3, i // 3
        sheet[row * CELL:(row + 1) * CELL, col * CELL:(col + 1) * CELL] = picture(1954 + i)
        mesh = {}
        count = 0
        for bone, p4, uv, n in pieces(bones, tw, th, scar):
            poly = clip([np.concatenate([p, t]) for p, t in zip(p4, uv)])
            if not poly:
                continue
            # (as quads: a triangle's last corner twice; more corners, a fan of them)
            for j in range(1, len(poly) - 1, 2):
                quad = [poly[0], poly[j], poly[j + 1], poly[min(j + 2, len(poly) - 1)]]
                flat = [round(float(x), 4) for x in n]
                for q in quad:
                    flat += [round(float(x), 3) for x in q[:3]]
                    flat += [round(float((q[3] + col) / 3), 5), round(float((q[4] + row) / 2), 5)]
                mesh.setdefault(bone, []).append(flat)
                count += 1
            drawn.append((i, bone, p4, uv))
        data['scars'].append(mesh)
        print('scar %d: %d pieces, on %s' % (i + 1, count, ', '.join(sorted(mesh))))
    Image.fromarray(sheet, 'RGBA').save(SHEET, optimize=True)
    os.makedirs(os.path.dirname(MESH), exist_ok=True)
    with open(MESH, 'w') as f:
        json.dump(data, f, separators=(',', ':'))
        f.write('\n')
    if '--preview' in argv:
        preview(drawn, sheet, argv[argv.index('--preview') + 1])


def preview(drawn, sheet, out):
    """Him with all six on, from three sides (each scar's own picture: outside its square nothing's drawn)."""
    wide = 520
    cams = ({'eye': (-70.0, 80.0, -110.0), 'target': (0.0, 56.0, -10.0), 'fov': 48.0},
            {'eye': (70.0, 70.0, -110.0), 'target': (0.0, 50.0, -10.0), 'fov': 52.0},
            {'eye': (28.0, 90.0, -66.0), 'target': (0.0, 78.0, -20.0), 'fov': 36.0})
    # (a long strip of the six, each with clear space round it, so one texture does for them all)
    strip = np.zeros((CELL, CELL * 6, 4), np.uint8)
    for i in range(6):
        strip[:, i * CELL:(i + 1) * CELL] = sheet[(i // 3) * CELL:(i // 3 + 1) * CELL, (i % 3) * CELL:(i % 3 + 1) * CELL]
    pic = Image.new('RGB', (wide * len(cams), wide))
    for k, cam in enumerate(cams):
        faces = [(bone, p4, uv, i) for i, bone, p4, uv in drawn]
        rp.render(GEO, SKIN, out, size=wide, camera=cam, bg=(150, 156, 164), hide=('B',), decals=(strip, faces, 6))
        pic.paste(Image.open(out).convert('RGB'), (wide * k, 0))
    pic.save(out)


if __name__ == '__main__':
    main(sys.argv[1:])
