#!/usr/bin/env python3
"""Light for the Takao battle (client/TakaoEncounterEffects.java), in white, so it takes whatever colour it's given (glow.png is
orange to begin with: made blue, and laid over itself, it comes out white with rainbows round it).

  textures/particle/light.png                 64x64: a soft round glow
  textures/particle/blaze.png                 the same, fading to black, for adding only
  textures/particle/sea_light_0.png and _1    128x128: the same as it comes up through water, broken by the waves

    python3 tools/make_battle_light.py

Needs numpy and Pillow.
"""
import numpy as np

from make_emily_chase_water import save, tiled


def disc(size):
    y, x = np.mgrid[0:size, 0:size] + 0.5
    r = np.hypot(x - size / 2, y - size / 2) / (size / 2)
    return np.clip(0.5 + 0.5 * np.cos(np.pi * np.clip(r, 0, 1)), 0, 1)


def light(size=64):
    a = disc(size) ** 1.4
    save(np.full((size, size, 3), 255.0), np.round(a * 40) / 40, "particle", "light.png")
    save(np.repeat(np.round(a * 255)[..., None], 3, 2), np.ones((size, size)), "particle", "blaze.png")


def sea_light(rng, which, size=128):
    # (thin bright lines where the waves gather it, darker between)
    net = np.zeros((size, size))
    for cells, much in ((9, 0.6), (17, 0.4)):
        n = tiled(rng, size, cells)
        net += much * np.clip(1 - np.abs(n - 0.5) / 0.16, 0, 1)
    a = disc(size) ** 0.8 * (0.62 + 0.38 * net)
    save(np.full((size, size, 3), 255.0), np.round(np.clip(a, 0, 1) * 40) / 40, "particle", f"sea_light_{which}.png")


if __name__ == "__main__":
    light()
    for i in range(2):
        sea_light(np.random.default_rng(1360 + i), i)
