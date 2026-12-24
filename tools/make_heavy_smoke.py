#!/usr/bin/env python3
"""The smoke of the Takao battle (client/TakaoEncounterEffects.java), big enough to see its pixels, so finer than smoke.png and with
nothing at its edges: rolling billows lit from above, in greys, for the particle's own colour to be laid on.

  textures/particle/heavy_smoke_0.png to _3.png   64x64

    python3 tools/make_heavy_smoke.py

Needs numpy and Pillow.
"""
import numpy as np

from make_emily_chase_water import save, tiled

SIZE = 64


def billows(rng, which):
    y, x = np.mgrid[0:SIZE, 0:SIZE] + 0.5
    half = SIZE / 2
    light, alpha = np.full((SIZE, SIZE), 0.72), np.zeros((SIZE, SIZE))
    # (three or four clumps of it, not one ball)
    clumps = [(half + rng.normal(0, 0.27) * half, half + rng.normal(0, 0.27) * half) for _ in range(4)]
    for i in range(70):
        turn = rng.random() * 2 * np.pi
        out = (1 - i / 110) * 0.52 * half * rng.random() ** 0.5
        mx, my = clumps[i % 4]
        cx, cy = mx + np.cos(turn) * out, my + np.sin(turn) * out
        r = half * (0.10 + 0.20 * rng.random())
        dx, dy = (x - cx) / r, (y - cy) / r
        ball = np.clip(1 - dx * dx - dy * dy, 0, 1)
        over = np.clip(ball * 1.6, 0, 1)
        lit = 0.74 - 0.26 * dy * np.sqrt(ball) + 0.08 * ball
        light = light * (1 - over * 0.6) + lit * over * 0.6
        alpha = 1 - (1 - alpha) * (1 - over * 0.32)
    r = np.hypot(x - half, y - half) / half
    n = tiled(rng, SIZE, 6) * 0.45 + tiled(rng, SIZE, 13) * 0.3 + tiled(rng, SIZE, 27) * 0.25
    alpha *= np.clip((1.08 - r - 1.0 * (n - 0.42)) * 1.4, 0, 1)
    alpha = np.round(np.clip(alpha, 0, 1) * 12) / 12 * (r < 0.96)
    light = np.round(np.clip(light, 0, 1) * 18) / 18
    save(np.dstack([light * 255] * 3), alpha * 0.92, "particle", f"heavy_smoke_{which}.png")


if __name__ == "__main__":
    for i in range(4):
        billows(np.random.default_rng(6420 + i), i)
