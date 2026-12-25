#!/usr/bin/env python3
"""What flies off the Takao as Godzilla blows her up (client/TakaoEncounterEffects.java): torn plates of her hull, girders, pipes, a length of
railing, broken deck planks. Solid pixels, no soft edges, in her own greys, scorched where they're torn.

  textures/particle/wreckage_0.png to _9.png   32x32

    python3 tools/make_wreckage.py [--sheet out.png]

Needs numpy and Pillow.
"""
import os
import sys

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'godzillaminusone', 'textures', 'particle')
SIZE = 32
GREY, DARK, LIGHT = np.array([104, 110, 117.0]), np.array([58, 62, 67.0]), np.array([142, 148, 154.0])
RED, WOOD, SOOT = np.array([112, 46, 40.0]), np.array([150, 116, 78.0]), np.array([28, 25, 24.0])


def noise(rng, cells):
    n = rng.random((cells + 1, cells + 1))
    at = np.linspace(0, cells, SIZE, endpoint=False)
    i = at.astype(int)
    f = at - i
    f = f * f * (3 - 2 * f)
    fy, fx = f[:, None], f[None, :]
    a, b = n[i][:, i], n[i][:, i + 1]
    c, d = n[i + 1][:, i], n[i + 1][:, i + 1]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def grid():
    y, x = np.mgrid[0:SIZE, 0:SIZE].astype(float)
    return x, y


def finish(rng, rgb, solid, torn=1.0):
    """Scorched and bent bright along its edges, a little uneven all over."""
    inside = solid.copy()
    depth = np.zeros((SIZE, SIZE))
    for _ in range(4):
        p = np.pad(inside, 1)
        inside = inside & p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:]
        depth += inside
    rgb = rgb * (0.86 + 0.28 * noise(rng, 7))[..., None]
    soot = np.clip(1.0 - depth / 3.0, 0, 1) * np.clip(noise(rng, 5) * 1.7 - 0.35, 0, 1) * torn
    rgb = rgb * (1 - soot[..., None]) + SOOT * soot[..., None]
    out = np.zeros((SIZE, SIZE, 4), np.uint8)
    out[..., :3] = np.clip(np.round(rgb / 7) * 7, 0, 255)
    out[..., 3] = np.where(solid, 255, 0)
    return Image.fromarray(out, 'RGBA')


def plate(rng, w, h, waterline=None, porthole=False):
    x, y = grid()
    rag = 5.5 * (noise(rng, 6) - 0.4) + 3.0 * (noise(rng, 13) - 0.5)
    cx, cy = x - 15.5, y - 15.5
    solid = (np.abs(cx + 0.18 * cy) < w + rag) & (np.abs(cy) < h + np.roll(rag, 9, 0))
    rgb = np.broadcast_to(GREY, (SIZE, SIZE, 3)).copy()
    if waterline is not None:
        rgb[y > waterline] = RED
        rgb[(y > waterline - 2) & (y <= waterline)] = DARK
    # (its seams, and the rivets along them)
    for s in (9, 22):
        rgb[(x == s)] *= 0.68
        rgb[(x == s + 1) & (y % 3 == 0)] = LIGHT
    rgb[y == 12] *= 0.74
    if porthole:
        r = np.hypot(x - 16, y - 17)
        rgb[(r < 5)] = LIGHT
        solid &= ~(r < 3.4)
    return finish(rng, rgb, solid)


def girder(rng):
    x, y = grid()
    bent = 2.4 * np.sin((x - 4) / 24 * np.pi) ** 2
    v = y - bent - 14
    in_ = (x > 1) & (x < 30)
    rails = in_ & ((np.abs(v + 6) < 1.2) | (np.abs(v - 6) < 1.2))
    k = (x % 12)
    web = in_ & (np.abs(v) < 6) & (np.abs(np.where(x % 24 < 12, k, 12 - k) - (v + 6)) < 1.1)
    posts = in_ & (np.abs(v) < 6) & (x % 12 < 1.5)
    rgb = np.broadcast_to(DARK * 1.15, (SIZE, SIZE, 3)).copy()
    rgb[(np.abs(v + 6.4) < 0.8)] = LIGHT
    return finish(rng, rgb, rails | web | posts, 0.5)


def beam(rng):
    x, y = grid()
    v = y - 15.5 - 0.26 * (x - 16)
    end = 1.6 * (noise(rng, 9) - 0.5) * 4
    solid = (np.abs(v) < 4.2) & (x > 2 + end) & (x < 29 + np.roll(end, 5, 0))
    rgb = np.broadcast_to(GREY * 0.9, (SIZE, SIZE, 3)).copy()
    rgb[np.abs(v) < 2.4] = DARK
    rgb[(v < -3.0)] = LIGHT
    return finish(rng, rgb, solid, 0.8)


def pipe(rng):
    x, y = grid()
    v = y - 15.5 + 5 * np.clip((x - 17) / 10, 0, 1) ** 2
    solid = (np.abs(v) < 2.9) & (x > 2) & (x < 29)
    flange = (np.abs(v) < 4.6) & ((np.abs(x - 5) < 1.2) | (np.abs(x - 20) < 1.2))
    shade = 1.35 - 0.16 * (v + 3) - 0.02 * (v + 3) ** 2
    rgb = GREY * 0.95 * shade[..., None]
    return finish(rng, rgb, solid | flange, 0.8)


def railing(rng):
    x, y = grid()
    v = y - 0.35 * np.maximum(0, x - 18)
    solid = (x > 1) & (x < 30) & ((np.abs(v - 9) < 0.9) | (np.abs(v - 15) < 0.7) | (np.abs(v - 21) < 0.7) | (x % 7 < 1.1) & (v > 8) & (v < 23))
    rgb = np.broadcast_to(LIGHT * 0.88, (SIZE, SIZE, 3)).copy()
    return finish(rng, rgb, solid, 0.7)


def planks(rng):
    x, y = grid()
    solid, rgb = np.zeros((SIZE, SIZE), bool), np.broadcast_to(WOOD, (SIZE, SIZE, 3)).copy()
    for i in range(5):
        a, b = rng.integers(1, 9), rng.integers(22, 31)
        row = (y >= 5 + 4.4 * i) & (y < 8.8 + 4.4 * i)
        split = a + 2.2 * noise(rng, 11) * 2
        solid |= row & (x >= split) & (x < b - 2.5 * noise(rng, 15))
        rgb[row] = WOOD * (0.78 + 0.34 * rng.random())
        rgb[row & ((x * 3 + i * 7) % 11 < 1)] *= 0.8
    # (still on the beam they were laid on)
    under = (np.abs(x - 15) < 1.8) & (y > 4) & (y < 28) & ~solid
    rgb[under] = DARK
    solid |= under
    return finish(rng, rgb, solid, 1.0)


def main():
    rng = np.random.default_rng(1953)
    made = [plate(rng, 12.5, 10.5), plate(rng, 11.0, 12.5, waterline=18), plate(rng, 9.5, 8.5, porthole=True), plate(rng, 7.0, 12.0), plate(rng, 12.0, 6.0, waterline=17),
            girder(rng), beam(rng), pipe(rng), railing(rng), planks(rng)]
    if '--sheet' in sys.argv:
        sheet = Image.new('RGBA', (5 * 170, 2 * 170), (120, 150, 175, 255))
        for i, im in enumerate(made):
            big = im.resize((160, 160), Image.NEAREST)
            sheet.paste(big, (i % 5 * 170 + 5, i // 5 * 170 + 5), big)
        sheet.convert('RGB').save(sys.argv[sys.argv.index('--sheet') + 1])
        return
    for i, im in enumerate(made):
        im.save(os.path.join(OUT, 'wreckage_%d.png' % i))
    print('wrote', len(made))


if __name__ == '__main__':
    main()
