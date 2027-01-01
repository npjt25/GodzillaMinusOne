#!/usr/bin/env python3
"""The water of Godzilla Minus One's breath out of the sea (client/SeaBreathEffects): soft all round, no two alike.

  textures/particle/sea_spray_0.png to _3   96x96: water flung up: a torn veil of it, and drops
  textures/particle/sea_foam_0.png to _2    128x128: foam lying on the sea, all holes and threads
  textures/particle/sea_mist_0.png to _2    96x96: a billow of fine mist

python3 tools/make_sea_breath_water.py
"""
import pathlib

import numpy as np
from PIL import Image

OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/godzillaminusone/textures/particle"


def noise(rng, size, cells):
    """Smooth noise, 0 to 1, going round its edges."""
    grid = rng.random((cells, cells))
    at = np.arange(size) * cells / size
    i = at.astype(int)
    f = at - i
    f = f * f * (3 - 2 * f)
    a, b = grid[i], grid[(i + 1) % cells]
    rows = a + (b - a) * f[:, None]
    return rows[:, i] + (rows[:, (i + 1) % cells] - rows[:, i]) * f[None, :]


def cloudy(rng, size, first=3, octaves=4):
    total = sum(0.55 ** o * noise(rng, size, first * 2 ** o) for o in range(octaves))
    return (total - total.min()) / (total.max() - total.min())


def round_off(rng, size, ragged):
    """1 in the middle to nothing well before the edge, unevenly."""
    y, x = (np.mgrid[0:size, 0:size] + 0.5) / size * 2 - 1
    r = np.hypot(x, y) + ragged * (cloudy(rng, size, 3, 3) - 0.5)
    k = np.clip((0.95 - r) / 0.8, 0, 1) * np.clip((0.99 - np.maximum(abs(x), abs(y))) / 0.35, 0, 1)
    return k * k * (3 - 2 * k)


def save(alpha, light, name):
    a = np.clip(alpha, 0, 1)
    rgb = np.dstack([light * 246, light * 251, light * 255])
    Image.fromarray(np.dstack([np.clip(rgb, 0, 255), a * 255]).astype(np.uint8), "RGBA").save(OUT / name)


def spray(rng, which, size=96):
    y, x = np.mgrid[0:size, 0:size] + 0.5
    edge = round_off(rng, size, 0.9)
    torn = np.clip((1 - np.abs(cloudy(rng, size, 7, 4) * 2 - 1) - 0.5) / 0.4, 0, 1)
    drops = np.zeros((size, size))
    for _ in range(46):
        px, py = size / 2 + rng.normal(0, size * 0.19, 2)
        w = rng.uniform(0.8, 2.1)
        drops = np.maximum(drops, rng.uniform(0.3, 0.9) * np.exp(-((x - px) ** 2 + (y - py) ** 2) / (w * w)))
    a = edge * (0.3 * cloudy(rng, size) + 0.75 * torn)
    save(np.maximum(a, drops * np.clip(edge * 4 + 0.25, 0, 1)), np.full((size, size), 1.0), f"sea_spray_{which}.png")


def foam(rng, which, size=128):
    threads = 1 - np.abs(cloudy(rng, size, 4, 4) * 2 - 1)        # (bright along where the noise crosses its middle)
    threads = np.clip((threads - 0.55) / 0.4, 0, 1)
    fine = np.clip((1 - np.abs(cloudy(rng, size, 9, 3) * 2 - 1) - 0.6) / 0.35, 0, 1)
    edge = round_off(rng, size, 0.8)
    save(edge * (0.16 + 0.65 * threads + 0.3 * fine), np.full((size, size), 1.0), f"sea_foam_{which}.png")


def mist(rng, which, size=96):
    billow = cloudy(rng, size, 3, 5)
    save(round_off(rng, size, 0.7) * (0.3 + 0.7 * billow), 0.88 + 0.12 * billow, f"sea_mist_{which}.png")


if __name__ == "__main__":
    for i in range(4):
        spray(np.random.default_rng(3500 + i), i)
    for i in range(3):
        foam(np.random.default_rng(3510 + i), i)
        mist(np.random.default_rng(3520 + i), i)
