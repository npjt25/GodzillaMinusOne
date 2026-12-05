#!/usr/bin/env python3
"""
The raw burns and scar tissue Godzilla Minus Zero's Full Power Atomic Breath leaves on him (drawn over him after he
fires it: client.render.GodzillaRenderer's burns pass, on his head, jaw, neck and chest bones): his mouth and lips torn
raw, the hide round his eyes and over his brow and head blistered and seared, and his throat and chest burnt; raw red
flesh and charred hide at their worst, and round them ridged, glossy, pale scar tissue.

    python3 tools/make_full_power_burns.py [--preview out.png]

writes

    textures/entity/godzilla_minus_zero_full_power_burns.png       the wounds; their alpha is the order they heal in
                                                                    (the scar tissue round the edges first, the raw
                                                                    flesh in the middle of them last)
    textures/entity/godzilla_minus_zero_full_power_burns_glow.png  the flesh still glowing hot in the cracks just after

on his texture's layout (256 x 256 texture units, 2 pixels each), on the texels of the bones the burns pass draws.
"""
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import noise  # noqa: E402
import render_preview as rp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "godzillaminusone")
GEO = os.path.join(ASSETS, "geo", "entity", "godzilla_minus_zero.geo.json")
TEX = os.path.join(ASSETS, "textures", "entity")
PX = 2
BURN_BONES = ("Head", "Jew", "neck2", "Neck", "Chest", "Metalbody")

# Where it's burnt worst (GeckoLib space, his model as it stands: x to his left, y up, his face towards -z), how far
# out round each (model pixels), and whether a face looking sideways there is burnt as much as one looking forward.
CENTRES = [
    ((0.0, 81.0, -30.5), 5.0, False),     # his mouth: lips and the jaws round it, torn raw
    ((0.0, 78.5, -27.0), 3.8, False),     # his lower jaw and chin
    ((4.4, 86.0, -24.5), 3.2, True),      # round his left eye
    ((-4.4, 86.0, -24.5), 3.2, True),     # round his right eye
    ((0.0, 89.0, -23.0), 3.8, False),     # his brow and the top of his head
    ((0.0, 76.0, -22.0), 4.5, False),     # his throat
    ((0.0, 71.0, -25.0), 7.5, False),     # his upper chest
    ((0.0, 63.0, -25.0), 7.0, False),     # his lower chest
]


def cube_matrix(m, bone, c):
    C = m[bone["name"]]
    if "rotation" in c:
        px, py, pz = c.get("pivot", [0, 0, 0])
        rx, ry, rz = c["rotation"]
        C = C @ rp.about_pivot([-px, py, pz], rp.rot_matrix(math.radians(-rx), math.radians(-ry), math.radians(rz)))
    return C


def weights(bones, tw, th):
    """How burnt each texel is (0 to 1): near the centres, on faces looking the way the blast came (forward)."""
    size = 256 * PX
    weight = np.zeros((size, size))
    m = rp.bone_matrices(bones)
    for b in bones:
        if b["name"] not in BURN_BONES:
            continue
        for c in b.get("cubes", []):
            C = cube_matrix(m, b, c)
            faces = [(name, (C @ np.c_[corners, np.ones(4)].T).T[:, :3], uvs) for name, corners, uvs in rp.face_list(c, tw, th)]
            centre = np.mean([p.mean(0) for _, p, _ in faces], axis=0)
            for _, p4, uvs in faces:
                n = np.cross(p4[1] - p4[0], p4[3] - p4[0])
                if np.dot(n, p4.mean(0) - centre) < 0:
                    n = -n
                n = n / (np.linalg.norm(n) + 1e-9)
                px = uvs * size
                u0, v0 = np.floor(px.min(0)).astype(int)
                u1, v1 = np.ceil(px.max(0)).astype(int)
                u0, v0, u1, v1 = max(u0, 0), max(v0, 0), min(u1, size), min(v1, size)
                if u1 <= u0 or v1 <= v0:
                    continue
                uu, vv = np.meshgrid(np.linspace(0, 1, u1 - u0), np.linspace(0, 1, v1 - v0))
                p = (p4[0] * ((1 - uu) * (1 - vv))[..., None] + p4[1] * (uu * (1 - vv))[..., None]
                     + p4[2] * (uu * vv)[..., None] + p4[3] * ((1 - uu) * vv)[..., None])
                w = np.zeros(p.shape[:2])
                for at, r, sideways in CENTRES:
                    facing = np.clip(-n[2] * 1.1 + (0.55 + 0.4 * abs(n[0]) if sideways else 0.2), 0.0, 1.0)
                    d = np.linalg.norm((p - np.array(at)) * np.array([1.0, 0.85, 0.9]), axis=-1)
                    w = np.maximum(w, np.exp(-(d / r) ** 2) * facing)
                weight[v0:v1, u0:u1] = np.maximum(weight[v0:v1, u0:u1], w)
    return weight


def paint(weight):
    size = weight.shape[0]
    r = np.random.default_rng(1954)
    from_hide = noise.hide_detail(size, r, cell=5)
    blotch = noise.smooth_noise(size, 20, r) * 0.6 + noise.smooth_noise(size, 48, r) * 0.4
    wound = weight * 1.2 + (blotch - 0.5) * 1.35
    burnt = (wound > 0.42) & (weight > 0.06)
    core = np.clip((wound - 0.42) / 0.65, 0.0, 1.0)

    char = np.array([30.0, 23.0, 21.0])
    raw_dark = np.array([92.0, 22.0, 19.0])
    raw = np.array([172.0, 56.0, 46.0])
    pink = np.array([226.0, 132.0, 116.0])
    scar = np.array([206.0, 160.0, 150.0])      # pale, glossy scar tissue
    scar_dark = np.array([128.0, 84.0, 80.0])   # the furrows between its ridges
    # charred at the edges of the raw flesh, the flesh itself darker and redder deeper in, mottled
    col = (char[None, None] * (1 - np.clip(core * 2.2, 0, 1))[..., None]
           + raw_dark[None, None] * np.clip(core * 2.2, 0, 1)[..., None] * (1 - np.clip(core * 2 - 0.7, 0, 1))[..., None]
           + raw[None, None] * np.clip(core * 2 - 0.7, 0, 1)[..., None])
    col *= np.clip(from_hide, 0.6, 1.35)[..., None]
    col *= (0.8 + 0.4 * noise.smooth_noise(size, 5, r))[..., None]
    # scar tissue round the wounds: ridged (bands of furrows across it), glossy and pale, on the outer part of each burn
    ring = burnt & (core < 0.5)
    ridges = 0.5 + 0.5 * np.sin(noise.smooth_noise(size, 10, r) * 40.0 + np.arange(size)[None, :] * 0.35)
    tint = (scar[None, None] * ridges[..., None] + scar_dark[None, None] * (1 - ridges)[..., None])
    tint *= (0.9 + 0.2 * noise.smooth_noise(size, 6, r))[..., None]
    mix = np.clip((0.5 - core) / 0.3, 0.0, 1.0)[..., None] * 0.95
    col = np.where(ring[..., None], col * (1 - mix) + tint * mix, col)
    # blisters in the raw flesh
    f1, _ = noise.worley(size, 4, r)
    blister = (f1 < 0.9) & (r.random((size, size)) < 0.45) & (core > 0.25) & (core < 0.85)
    col[blister] = pink * (0.9 + 0.2 * r.random((int(blister.sum()), 1)))
    col[blister & (f1 < 0.4)] = [246, 220, 196]

    img = np.zeros((size, size, 4))
    img[..., :3] = np.clip(col, 0, 255)
    # alpha: the order it heals in (its scarred rim first, the deepest of the raw flesh last), never below the cut-out
    img[..., 3] = np.where(burnt, 0.2 + 0.8 * core ** 0.75, 0.0) * 255

    glow = np.zeros((size, size, 4))
    g1, g2 = noise.worley(size, 6, r)
    crack = burnt & (np.abs(g2 - g1) < 0.8) & (core > 0.4)
    glow[crack] = [255, 118, 34, 255]
    glow[crack & (core > 0.75)] = [255, 196, 90, 255]
    return img, glow, int(burnt.sum())


def preview(img, out):
    """His head and chest with the burns on (the burns laid over his texture, as the burns pass draws them)."""
    bones, tw, th = rp.load_geo(GEO)
    base = np.array(Image.open(os.path.join(TEX, "godzilla_minus_zero.png")).convert("RGBA")).astype(float)
    a = img[..., 3:4] / 255.0
    over = base.copy()
    over[..., :3] = base[..., :3] * (1 - a) + img[..., :3] * a
    path = os.path.join(os.path.dirname(out) or ".", "_full_power_burns_tex.png")
    Image.fromarray(over.astype(np.uint8), "RGBA").save(path)
    for i, cam in enumerate(({"eye": (-18.0, 84.0, -80.0), "target": (0.0, 74.0, -20.0), "fov": 50.0},
                             {"eye": (30.0, 88.0, -60.0), "target": (0.0, 78.0, -22.0), "fov": 40.0})):
        rp.render(GEO, path, out.replace(".png", "_%d.png" % i), size=600, camera=cam)
    os.remove(path)


def main(argv):
    bones, tw, th = rp.load_geo(GEO)
    weight = weights(bones, tw, th)
    img, glow, n = paint(weight)
    Image.fromarray(img.astype(np.uint8), "RGBA").save(os.path.join(TEX, "godzilla_minus_zero_full_power_burns.png"))
    Image.fromarray(glow.astype(np.uint8), "RGBA").save(os.path.join(TEX, "godzilla_minus_zero_full_power_burns_glow.png"))
    print("full power burns: %d texels" % n)
    if "--preview" in argv:
        preview(img, argv[argv.index("--preview") + 1])


if __name__ == "__main__":
    main(sys.argv[1:])
