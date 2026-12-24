"""Godzilla Minus One burnt black by the Takao blowing up on top of him (entity.TakaoEncounterController): two layers drawn
over his own skin, which stays as it is (client.render.GodzillaRenderer).

    python3 tools/make_charred.py

  * godzilla_charred.png: all of him: blackened, blistered scales, grey ash, raw red wounds, worst on his face, neck,
    shoulders and chest, his dorsal plates scorched and dulled; its alpha is the order it heals in (what's least burnt first),
  * godzilla_charred_glow.png: the cracks still glowing red, on his neck, chest, shoulders and jaw.

It's his own scales that show through: how light or dark each texel of his skin is carries on into the burnt one.
"""
import os
import sys

import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter, map_coordinates
from scipy.spatial import cKDTree

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "godzillaminusone")
GEO = os.path.join(ASSETS, "geo", "entity", "godzilla.geo.json")
TEX = os.path.join(ASSETS, "textures", "entity")
SIZE = 512
# where he's burnt worst (model pixels, x mirrored as the renderer has it): his face, throat, breast, shoulders
WORST = [((0.0, 73.0, -30.0), 11.0, 1.0), ((0.0, 66.0, -20.0), 10.0, 1.0), ((0.0, 52.0, -13.0), 13.0, 0.95),
         ((12.0, 54.0, -8.0), 8.0, 0.8), ((-12.0, 54.0, -8.0), 8.0, 0.8)]


def places():
    """For every texel: how badly burnt that part of him is (0 to 1), whether it's a dorsal plate's, and where on him it is."""
    bones, tw, th = rp.load_geo(GEO)
    near = np.zeros((SIZE, SIZE))
    where = np.zeros((SIZE, SIZE, 3))
    plate = np.zeros((SIZE, SIZE), bool)
    elsewhere = np.zeros((SIZE, SIZE), bool)
    mats = rp.bone_matrices(bones)
    for b in bones:
        if b["name"] == "B":
            continue
        for c in b.get("cubes", []):
            for _, corners, uvs in rp.face_list(c, tw, th):
                px = uvs * SIZE
                u0, v0 = np.maximum(np.floor(px.min(0)).astype(int), 0)
                u1, v1 = np.minimum(np.ceil(px.max(0)).astype(int), SIZE)
                if u1 <= u0 or v1 <= v0:
                    continue
                uu, vv = np.meshgrid(np.linspace(0, 1, u1 - u0), np.linspace(0, 1, v1 - v0))
                p = (corners[0] * ((1 - uu) * (1 - vv))[..., None] + corners[1] * (uu * (1 - vv))[..., None]
                     + corners[2] * (uu * vv)[..., None] + corners[3] * ((1 - uu) * vv)[..., None])
                m = mats[b["name"]] if isinstance(mats, dict) else None
                if m is not None:
                    p = p @ m[:3, :3].T + m[:3, 3]
                w = np.zeros(p.shape[:2])
                for at, wide, much in WORST:
                    w = np.maximum(w, much * np.exp(-(np.linalg.norm(p - np.array(at), axis=-1) / wide) ** 2))
                near[v0:v1, u0:u1] = np.maximum(near[v0:v1, u0:u1], w)
                where[v0:v1, u0:u1] = p
                if w.max() < 0.12:
                    elsewhere[v0:v1, u0:u1] = True      # (his legs or tail have these texels too: no wounds there)
                if b["name"].startswith("T") and b["name"][1:].isdigit() or b["name"] == "T":
                    plate[v0:v1, u0:u1] = True
    near[elsewhere] = np.minimum(near[elsewhere], 0.25)
    return near, plate, where


def blobs(at, size, r):
    """Smooth noise, 0 to 1, through the whole of him: its blobs {size} pixels of his model across."""
    grid = r.random((64, 64, 64))
    return map_coordinates(grid, [(at[..., i] / size) % 63 for i in range(3)], order=1, mode="wrap")


def cracks(at, size, r):
    """How far each place is from the nearest crack, through the whole of him, cracked into lumps {size} pixels across."""
    low, high = at.reshape(-1, 3).min(0) - size, at.reshape(-1, 3).max(0) + size
    points = low + (high - low) * r.random((int(np.prod((high - low) / size)), 3))
    d, _ = cKDTree(points).query(at.reshape(-1, 3), k=2)
    return (d[:, 1] - d[:, 0]).reshape(at.shape[:2])


def main():
    r = np.random.default_rng(1954)
    skin = np.array(Image.open(os.path.join(TEX, "godzilla.png")).convert("RGBA")).astype(float)
    solid = skin[..., 3] > 25
    light = skin[..., :3] @ np.array([0.3, 0.59, 0.11])
    # his own scales, whatever their own shade: each texel against those round it
    mask = solid.astype(float)
    mean = gaussian_filter(light * mask, 6) / np.maximum(gaussian_filter(mask, 6), 1e-3)
    relief = np.clip(light / np.maximum(mean, 6.0), 0.35, 1.9)
    near, plate, where = places()

    broad = blobs(where, 9.0, r)
    fine = blobs(where, 2.6, r)
    grain = r.random((SIZE, SIZE))
    crack = np.clip(1.0 - cracks(where, 7.5, r) / 0.55, 0.0, 1.0)
    split = np.clip(1.0 - cracks(where, 3.4, r) / 0.45, 0.0, 1.0)

    char = np.array([21.0, 19.0, 19.0])
    ash = np.array([88.0, 84.0, 80.0])
    flesh = np.array([74.0, 16.0, 13.0])
    raw = np.array([132.0, 38.0, 27.0])
    col = char * (0.75 + 0.75 * (relief - 0.35) / 1.55)[..., None]
    # ash: where it's flaked, on the tops of his scales
    ashen = np.clip((broad - 0.5) * 3.2, 0, 1) * np.clip((relief - 0.95) * 2.2, 0, 1) * (0.55 + 0.45 * grain)
    col = col * (1 - ashen[..., None] * 0.7) + ash * (ashen[..., None] * 0.7)
    # wounds: raw flesh where he's burnt through, torn along the cracks
    wound = np.clip((near * 0.55 + (fine - 0.5) * 1.3 + (broad - 0.5) * 1.5 - 0.42) * 3.4, 0, 1)
    wound *= ~plate
    deep = wound * (0.55 + 0.45 * np.clip(relief - 0.5, 0, 1))
    col = col * (1 - deep[..., None] * 0.86) + (flesh * (1 - fine[..., None]) + raw * fine[..., None]) * (deep[..., None] * 0.86)
    # cracks: black, through everything
    col *= (1 - 0.75 * np.maximum(crack * 0.8, split * (0.35 + 0.65 * near)))[..., None]
    col[plate] = col[plate] * 0.8 + np.array([20.0, 20.0, 22.0]) * 0.2

    # (what's least burnt is healed first; and there's his own skin still, here and there, on his back and legs)
    burnt = np.clip(0.48 + 0.42 * near + 0.5 * (broad - 0.5) + 0.35 * (fine - 0.5), 0.3, 1.0)
    out = np.zeros((SIZE, SIZE, 4))
    out[..., :3] = np.clip(col, 0, 255)
    out[..., 3] = np.where(solid, np.clip(0.62 + 0.38 * burnt, 0, 1) * 255, 0)
    Image.fromarray(out.astype(np.uint8), "RGBA").save(os.path.join(TEX, "godzilla_charred.png"))

    glow = np.zeros((SIZE, SIZE, 4))
    alive = np.clip((blobs(where, 6.0, r) - 0.36) * 4.0, 0, 1)      # (gone out, here and there along them)
    hot = np.clip(crack * 1.2 - 0.2, 0, 1) * np.clip((near - 0.22) * 2.4, 0, 1) * alive * ~plate * solid
    edge = np.clip(split * 1.2 - 0.4, 0, 1) * wound * np.clip((near - 0.4) * 2.0, 0, 1) * ~plate * solid
    k = np.clip(hot + 0.45 * edge, 0, 1)
    glow[..., 0] = 205 * np.clip(k * 1.1, 0, 1)
    glow[..., 1] = 52 * k ** 2.0
    glow[..., 2] = 10 * k ** 2.5
    glow[..., 3] = np.where(k > 0.06, 255, 0)
    Image.fromarray(glow.astype(np.uint8), "RGBA").save(os.path.join(TEX, "godzilla_charred_glow.png"))
    print("charred: %d texels, %d glowing" % (solid.sum(), (k > 0.06).sum()))


if __name__ == "__main__":
    main()
