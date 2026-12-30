"""Is the Shinsei Maru's hull closed? Floods the space round her model (from under water, and over her decks) and says
where it gets in under her decks: anywhere it does, the sea shows through her planks.

    python3 tools/check_hull.py
"""
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import make_props as mp  # noqa: E402

CELL = 0.03     # blocks: finer than her thinnest plank


def solid():
    geo = json.load(open(os.path.join(mp.ASSETS, "geo", "entity", "shinsei_maru.geo.json")))["minecraft:geometry"][0]
    lo = np.array([-2.0, -0.4, -8.1])
    n = np.ceil((np.array([2.0, 2.4, 8.1]) - lo) / CELL).astype(int)
    grid = np.zeros(n, bool)
    for cube in geo["bones"][0]["cubes"]:
        o, s = np.array(cube["origin"]) / mp.HALF, np.array(cube["size"]) / mp.HALF
        o[0] = -o[0] - s[0]             # (as she's drawn: x the other way round, and so two of the rotations)
        p = np.array(cube.get("pivot", [0, 0, 0])) / mp.HALF
        p[0] = -p[0]
        a, b, c = np.radians(np.array(cube.get("rotation", [0, 0, 0]), float) * (-1, -1, 1))
        rx = np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])
        ry = np.array([[np.cos(b), 0, np.sin(b)], [0, 1, 0], [-np.sin(b), 0, np.cos(b)]])
        rz = np.array([[np.cos(c), -np.sin(c), 0], [np.sin(c), np.cos(c), 0], [0, 0, 1]])
        r = rz @ ry @ rx
        corners = np.array([[i, j, k] for i in (0, 1) for j in (0, 1) for k in (0, 1)]) * s + o - p
        corners = corners @ r.T + p
        i0 = np.maximum(np.floor((corners.min(0) - lo) / CELL).astype(int) - 1, 0)
        i1 = np.minimum(np.ceil((corners.max(0) - lo) / CELL).astype(int) + 1, n)
        if (i1 <= i0).any():
            continue
        axes = [lo[k] + (np.arange(i0[k], i1[k]) + 0.5) * CELL for k in range(3)]
        at = np.stack(np.meshgrid(*axes, indexing="ij"), -1) - p
        at = at @ r + p                 # (back into the cube's own axes)
        grid[tuple(slice(i0[k], i1[k]) for k in range(3))] |= ((at >= o - 1e-6) & (at <= o + s + 1e-6)).all(-1)
    return grid, lo


def leaks():
    grid, lo = solid()
    air = ~grid
    wet = np.zeros_like(air)
    for axis in range(3):
        for end in (0, -1):
            face = [slice(None)] * 3
            face[axis] = end
            wet[tuple(face)] = air[tuple(face)]
    while True:
        # sweeps along each axis, both ways: far fewer passes than a cell at a time
        before = wet.sum()
        for axis in range(3):
            w, a = np.moveaxis(wet, axis, 0), np.moveaxis(air, axis, 0)
            for i in range(1, len(w)):
                w[i] |= w[i - 1] & a[i]
            for i in range(len(w) - 2, -1, -1):
                w[i] |= w[i + 1] & a[i]
        if wet.sum() == before:
            break
    found = []
    for d in np.arange(0.75, mp.LENGTH - 0.15, 0.1):          # (from where her foredeck starts, behind her stem)
        deck = mp.deck_at(d)
        k = int((d - mp.MID - lo[2]) / CELL)
        for y in np.arange(mp.keel(d) + 0.14, deck - 0.14, 0.06):
            half = mp.width_at(d, y) - 0.1
            for x in np.arange(-half, half, 0.08) if half > 0 else ():
                if wet[int((x - lo[0]) / CELL), int((y - lo[1]) / CELL), k]:
                    found.append((round(float(d), 1), round(float(x), 2), round(float(y), 2)))
    return found


if __name__ == "__main__":
    found = leaks()
    ds = sorted({d for d, _, _ in found})
    print("closed" if not found else "%d places under her decks are open to the sea, %s to %s from her bow" % (len(found), ds[0], ds[-1]))
    sys.exit(bool(found))
