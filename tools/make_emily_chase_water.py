#!/usr/bin/env python3
"""The water Godzilla Minus Zero throws up chasing an Emily (client/EmilyChaseEffects.java): its textures, drawn here.

  textures/entity/emily_chase_water.png  64x64, tiles both ways: broken foam, for the sheets, walls and wakes
  textures/particle/water_spray.png      32x32: a clump of flung spray
  textures/particle/water_mist.png       32x32: a soft puff of mist
  textures/particle/water_bank_0.png to _2.png   48x48: billows of it, thick enough to hide him, lit from above
  textures/particle/water_drop.png       16x16: a drop, falling

    python3 tools/make_emily_chase_water.py

Needs numpy and Pillow.
"""
import os

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEXTURES = os.path.join(ROOT, "src", "main", "resources", "assets", "godzillaminusone", "textures")


def tiled(rng, size, cells):
    """Smooth noise 0 to 1 that tiles: {cells} to a side."""
    grid = rng.random((cells, cells))
    at = np.arange(size) * cells / size
    i = at.astype(int)
    f = at - i
    f = f * f * (3 - 2 * f)
    a, b = grid[i % cells], grid[(i + 1) % cells]
    rows = a * (1 - f[:, None]) + b * f[:, None]
    return rows[:, i % cells] * (1 - f[None]) + rows[:, (i + 1) % cells] * f[None]


def save(rgb, alpha, *path):
    img = np.dstack([np.clip(rgb, 0, 255), np.clip(alpha, 0, 1) * 255]).round().astype(np.uint8)
    dst = os.path.join(TEXTURES, *path)
    Image.fromarray(img, "RGBA").save(dst)
    print("wrote", dst)


def shade(k):
    """From sea-blue (0) to foam (1)."""
    k = np.clip(k, 0, 1)[..., None]
    return np.array([150, 196, 214]) * (1 - k) + np.array([250, 253, 255]) * k


def foam(rng, size=64):
    n = 0.5 * tiled(rng, size, 8) + 0.3 * tiled(rng, size, 16) + 0.2 * tiled(rng, size, 32)
    n = (n - n.min()) / (n.max() - n.min())
    # (cells: thin bright walls round darker water, as foam breaks up)
    pts = rng.random((26, 2)) * size
    y, x = np.mgrid[0:size, 0:size]
    d = np.stack([np.hypot((x - px + size / 2) % size - size / 2, (y - py + size / 2) % size - size / 2) for px, py in pts])
    d.sort(axis=0)
    wall = np.clip(1 - (d[1] - d[0]) / 3.2, 0, 1)
    k = np.round(np.clip(0.62 * n + 0.55 * wall, 0, 1) * 6) / 6
    save(shade(k), 0.30 + 0.70 * k, "entity", "emily_chase_water.png")


def spray(rng, size=32):
    y, x = np.mgrid[0:size, 0:size] + 0.5
    a = np.zeros((size, size))
    for _ in range(60):
        r = abs(rng.normal(0, 0.27)) * size
        t = rng.random() * 2 * np.pi
        cx, cy = size / 2 + r * np.cos(t), size / 2 + r * np.sin(t)
        big = rng.uniform(0.7, 2.9) * (1.15 - r / size)
        a = np.maximum(a, (np.hypot(x - cx, y - cy) < big) * rng.uniform(0.55, 1.0))
    core = np.clip(1 - np.hypot(x - size / 2, y - size / 2) / (size * 0.23), 0, 1)
    a = np.maximum(a, np.round(core * 4) / 4 * 0.9)
    a[[0, -1]] = 0
    a[:, [0, -1]] = 0
    save(shade(a * 0.9 + 0.15 * rng.random((size, size))), a, "particle", "water_spray.png")


def mist(rng, size=32):
    y, x = np.mgrid[0:size, 0:size] + 0.5
    r = np.hypot(x - size / 2, y - size / 2) / (size / 2)
    n = tiled(rng, size, 5) * 0.6 + tiled(rng, size, 11) * 0.4
    a = np.clip(1.05 - r - 0.55 * (n - 0.35), 0, 1) ** 1.2
    a = np.round(a * 10) / 10 * (r < 0.97)
    save(shade(0.75 + 0.25 * n), a * 0.72, "particle", "water_mist.png")


def bank(rng, which, size=48):
    """Billows of it, each lit a little from above, the near ones over the far: ragged and thinning at the edge, thick in the middle."""
    y, x = np.mgrid[0:size, 0:size] + 0.5
    half = size / 2
    light, alpha = np.full((size, size), 0.9), np.zeros((size, size))
    for i in range(70):
        turn = rng.random() * 2 * np.pi
        out = (1 - i / 110) * 0.74 * half * rng.random() ** 0.5
        cx, cy = half + np.cos(turn) * out, half + np.sin(turn) * out
        r = half * (0.13 + 0.20 * rng.random())
        dx, dy = (x - cx) / r, (y - cy) / r
        round_ = np.clip(1 - dx * dx - dy * dy, 0, 1)
        over = np.clip(round_ * 1.7, 0, 1)
        lit = 0.90 - 0.10 * dy * np.sqrt(round_) + 0.05 * round_ + 0.05 * (half - cy) / half
        light = light * (1 - over * 0.6) + lit * over * 0.6
        alpha = 1 - (1 - alpha) * (1 - over * 0.42)
    r = np.hypot(x - half, y - half) / half
    n = tiled(rng, size, 6) * 0.5 + tiled(rng, size, 12) * 0.3 + tiled(rng, size, 24) * 0.2
    alpha = alpha * np.clip((1.06 - r - 0.5 * (n - 0.35)) * 1.9, 0, 1)
    alpha = np.round(np.clip(alpha, 0, 1) * 14) / 14 * (r < 0.985)
    light = np.round(np.clip(light, 0, 1) * 26) / 26
    save(np.dstack([light * 248, light * 252, light * 255]), alpha * 0.9, "particle", f"water_bank_{which}.png")


def drop(size=16):
    y, x = np.mgrid[0:size, 0:size] + 0.5
    w = np.where(y < 10, 0.5 + 1.5 * np.clip((y - 2) / 8, 0, 1), np.sqrt(np.clip(2.4 ** 2 - (y - 10) ** 2, 0, None)))
    a = (np.abs(x - size / 2) <= w) * (y > 2) * np.clip(0.45 + 0.055 * y, 0, 1)
    save(shade(0.35 + 0.65 * (x < size / 2)), a, "particle", "water_drop.png")


def main():
    rng = np.random.default_rng(3315)
    foam(rng)
    spray(rng)
    mist(rng)
    drop()
    for which in range(3):
        bank(np.random.default_rng(910 + which), which)


if __name__ == "__main__":
    main()
