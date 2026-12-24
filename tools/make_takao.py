#!/usr/bin/env python3
"""
What the game needs to know of the Takao's shape, measured off the owner's own model (assets/.../geo/entity/takao.geo.json,
which this only reads): written to data/godzillaminusone/takao/shape.bin, read by entity.TakaoShape.

  - how high she's solid, block column by block column (her hull, decks, superstructure, funnels, boats and barbettes; the
    five turrets as the round they turn in), to a 16th of a block: what's walked on, climbed, hit and run into;
  - how wide her hull is, at her waterline and at her deck;
  - turret by turret, every 2 degrees round and 2 degrees up: how far up her barrels must point to clear what's round them
    as she trains, and where they can fire without a shell passing through any of her.

With --icon, her item's icon as well (her outline from the side, from the same model).
"""
import json
import math
import struct
import sys
from pathlib import Path

import numpy as np

RES = Path(__file__).resolve().parent.parent / "src/main/resources"
GEO = RES / "assets/godzillaminusone/geo/entity/takao.geo.json"
OUT = RES / "data/godzillaminusone/takao/shape.bin"
ICON = RES / "assets/godzillaminusone/textures/item/takao.png"

R, RY = 0.25, 1.0 / 16.0
ORIGIN = np.array([-11.0, -9.0, -104.0])            # (model space: x, up, z; her bow is towards -z)
NX, NY, NZ = int(22 / R), int(54 / RY), int(208 / R)
STEP = np.array([R, RY, R])
WALKED = {"hull", "forecastle", "tower", "funnels", "boats", "base0", "base1", "base2", "base3", "base4"}
MOUNT_Z = [-63, -47, -32, 54, 70]
MOUNT_Y = [6, 10, 6, 10, 6]
ROOF = 5.87                                         # (a turret's roof over its pivot)
TURN = 4.7                                          # (and how far out it's solid, however it's turned)
TRUNNION, TRUNNION_UP, BARREL, APART = 4.65, 3.42, 10.0, 2.01


def matrix(r):
    x, y, z = (math.radians(a) for a in (-r[0], -r[1], r[2]))
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return (np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
            @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]))


def voxels(bones, least=0.12):
    v = np.zeros((NX, NY, NZ), bool)
    for bone in json.loads(GEO.read_text())["minecraft:geometry"][0]["bones"]:
        if bone["name"] not in bones:
            continue
        for c in bone.get("cubes", []):
            o, s = np.array(c["origin"], float) / 16, np.array(c["size"], float) / 16
            grow = c.get("inflate", 0) / 16
            o, s = o - grow, s + 2 * grow
            r = c.get("rotation")
            if not (r and any(r)):
                a = np.maximum(np.floor((o - ORIGIN) / STEP + 1e-6).astype(int), 0)
                b = np.maximum(np.ceil((o + s - ORIGIN) / STEP - 1e-6).astype(int), a + 1)
                v[a[0]:b[0], a[1]:b[1], a[2]:b[2]] = True
                continue
            if min(s) < least:
                continue                            # (a rail or a rope)
            n = np.maximum(np.ceil(s / (STEP * 0.8)).astype(int), 1)
            at = [(np.arange(k) + 0.5) / k * size + low for k, size, low in zip(n, s, o)]
            pivot, m = np.array(c.get("pivot", [0, 0, 0]), float) / 16, matrix(r).T
            for x in at[0]:
                p = np.stack(np.meshgrid([x], at[1], at[2], indexing="ij"), -1).reshape(-1, 3)
                i = np.floor(((p - pivot) @ m + pivot - ORIGIN) / STEP).astype(int)
                i = i[((i >= 0) & (i < v.shape)).all(1)]
                v[i[:, 0], i[:, 1], i[:, 2]] = True
    return v


def turret(v, i):
    x = (np.arange(NX) + 0.5) * R + ORIGIN[0]
    z = (np.arange(NZ) + 0.5) * R + ORIGIN[2]
    inside = x[:, None] ** 2 + (z[None, :] - MOUNT_Z[i]) ** 2 <= TURN ** 2
    a = int((MOUNT_Y[i] - 1 - ORIGIN[1]) / RY)
    b = int((MOUNT_Y[i] + ROOF - ORIGIN[1]) / RY)
    v[:, a:b, :] |= inside[:, None, :]


def columns(v):
    """Block columns (x -11..10, z -102..101): the heights between which each is mostly solid, from the bottom up."""
    out = []
    for z in range(-102, 102):
        for x in range(-11, 11):
            i, k = int((x - ORIGIN[0]) / R), int((z - ORIGIN[2]) / R)
            full = v[i:i + 4, :, k:k + 4].sum((0, 2)) >= 8
            d = np.diff(np.concatenate([[0], full.astype(int), [0]]))
            spans = [[a, b] for a, b in zip(np.where(d == 1)[0], np.where(d == -1)[0])]
            merged = []
            for a, b in spans:
                if merged and (a - merged[-1][1]) * RY < 1.9:
                    merged[-1][1] = b               # (nobody could stand in between)
                else:
                    merged.append([a, b])
            out.append([(a - int(-ORIGIN[1] / RY), b - int(-ORIGIN[1] / RY)) for a, b in merged if (b - a) * RY > 0.2])
    return out


def guns(solid):
    """For each turret: how far up its barrels have to point to clear her, and where a shot passes clear of her."""
    least, fire = [], []
    ups = np.arange(-8, 63, 2)
    for i in range(5):
        v = solid.copy()
        for j in range(5):
            if j != i:
                turret(v, j)
        lows, masks = [], []
        for a in range(-180, 180, 2):
            body, shot = [], []
            for p in ups:
                near = blocked(v, i, a, p, 0.6, BARREL)
                body.append(not near)
                shot.append(not near and not blocked(v, i, a, p, BARREL, 150.0))
            clear = [int(p) for p, ok in zip(ups, body) if ok]
            # (the lowest from which it's clear all the way up, so it can come down as far as that)
            low = 99
            for p in reversed([int(u) for u in ups]):
                if p not in clear:
                    break
                low = p
            lows.append(low)
            masks.append(shot)
        least.append(lows)
        # (clear of her a step either way as well: she fires as she trains and rolls)
        m = np.array(masks)
        m = m & np.roll(m, 1, 0) & np.roll(m, -1, 0)
        fire.append(m)
        print("turret", i + 1, "fires over", int(m[:, 4].sum()) * 2, "degrees level;", "must lift its barrels over",
              sum(2 for low in lows if low > 0), "degrees, by up to", max(lows))
    return least, fire


def blocked(v, i, a, p, start, end):
    a, p = math.radians(a), math.radians(p)
    f, s = np.array([math.sin(a), 0, -math.cos(a)]), np.array([math.cos(a), 0, math.sin(a)])
    out = f * math.cos(p) + np.array([0, math.sin(p), 0])
    up = np.array([0, math.cos(p), 0]) - f * math.sin(p)
    at = np.array([0, MOUNT_Y[i] + TRUNNION_UP, MOUNT_Z[i]]) + f * TRUNNION
    t = np.arange(start, end, 0.2)[:, None]
    for side in (-APART, APART):
        for ds, du in ((0, 0), (0.42, 0), (-0.42, 0), (0, 0.42), (0, -0.42)):
            q = np.floor((at + s * (side + ds) + up * du + out * t - ORIGIN) / STEP).astype(int)
            q = q[((q >= 0) & (q < v.shape)).all(1)]
            if v[q[:, 0], q[:, 1], q[:, 2]].any():
                return True
    return False


def widths(v, y):
    """Half her width, block by block from her bow, at height {y}."""
    j = int((y - ORIGIN[1]) / RY)
    out = []
    for z in range(-102, 102):
        k = int((z - ORIGIN[2]) / R)
        x = np.where(v[:, j, k:k + 4].any(1))[0]
        out.append(0 if len(x) == 0 else round(max(abs(x[0] * R + ORIGIN[0]), abs((x[-1] + 1) * R + ORIGIN[0])) * 16))
    return out


def icon():
    from PIL import Image, ImageDraw
    v = voxels(WALKED | {f"mount{i}" for i in range(5)} | {f"guns{i}" for i in range(5)}).any(0)
    im = Image.new("RGBA", (32, 32))
    px = im.load()
    for x in range(32):
        if not 1 <= x <= 30:
            continue
        k = slice(int((x - 1) / 30 * NZ), int(x / 30 * NZ))
        for y in range(32):
            # (stretched upwards: she's five times as long as she's high)
            low, high = (31 - y - 7) * 2.0 - 0.0, (32 - y - 7) * 2.0
            a, b = int((low - ORIGIN[1]) / RY), int((high - ORIGIN[1]) / RY)
            if b <= 0 or a >= NY:
                continue
            fill = v[max(a, 0):b, k].mean()
            if fill > 0.3:
                h = (low + high) / 2
                px[x, y] = (108, 34, 30, 255) if h < -1 else (92, 98, 104, 255) if h < 5 else (150, 118, 76, 255) if h < 6.4 else (118, 124, 130, 255)
    # her outline, and the sea at her waterline
    out = im.copy()
    q = out.load()
    for x in range(32):
        for y in range(32):
            if px[x, y][3] == 0 and any(0 <= x + dx < 32 and 0 <= y + dy < 32 and px[x + dx, y + dy][3] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                q[x, y] = (28, 32, 38, 255)
    d = ImageDraw.Draw(out)
    for x in range(0, 32):
        if x % 5 != 2:
            d.point((x, 25), (176, 208, 226, 255))
    out.save(ICON)
    print("wrote", ICON)


def main():
    solid = voxels(WALKED)
    walked = solid.copy()
    for i in range(5):
        turret(walked, i)
    cols = columns(walked)
    # (the shots clear of her masts as well)
    least, fire = guns(solid | voxels({"standing_rigging", "foremast_foundation"}, 0.5))
    data = bytearray(struct.pack(">i", 1))
    for spans in cols:
        data += struct.pack(">b", len(spans))
        for a, b in spans:
            data += struct.pack(">hh", int(a), int(b))
    for y in (0.0, 4.0):
        data += struct.pack(">204h", *widths(solid, y))
    for i in range(5):
        data += struct.pack(">180b", *least[i])
        for row in fire[i]:
            bits = sum(1 << n for n, ok in enumerate(row) if ok)
            data += struct.pack(">q", bits)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_bytes(bytes(data))
    print("wrote", OUT, len(data), "bytes;", sum(1 for c in cols if c), "columns,", max(len(c) for c in cols), "levels at most")
    if "--icon" in sys.argv:
        icon()


if __name__ == "__main__":
    main()
