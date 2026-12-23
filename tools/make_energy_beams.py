#!/usr/bin/env python3
"""
King Ghidorah's beams' textures (client.render.EnergyBeams).

    python3 tools/make_energy_beams.py

writes, in textures/entity/

    energy_beam_body.png   white, opaque down its middle, clear at its edges (across it): a beam's coloured body, laid over
                           what's behind it (its colour's given where it's drawn)
    energy_beam_gold.png   across his golden beam's solid heart: bright yellow down its middle, then deep gold, then nothing
                           at its edges (no white in it: shader packs brighten it till hardly any colour's left)
    energy_heart_gold.png  across a bolt of lightning round it: nearly white-hot down its middle, then gold
    energy_heart_blue.png  across a blue beam's wisps: white-hot down their middle, then blue
    energy_haze.png        a round puff of haze, white, its opacity what fades
    gravity_flare.png      a round blaze of golden light, white-hot in its middle, on black (it's added to what's behind it):
                           atomic_flare.png's own shape, in gold
"""
import os

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'godzillaminusone', 'textures', 'entity')


def body(w=32, h=16):
    x = (np.arange(w) + 0.5) / w * 2 - 1
    # (flat across its middle third, then falling away to nothing a little inside its edge)
    k = np.clip((0.94 - np.abs(x)) / 0.64, 0, 1)
    a = np.round(255 * 0.92 * k * k * (3 - 2 * k)).astype(np.uint8)
    out = np.full((h, w, 4), 255, np.uint8)
    out[:, :, 3] = a[None, :]
    return Image.fromarray(out, 'RGBA')


def heart(colours, w=64, h=16):
    x = np.abs((np.arange(w) + 0.5) / w * 2 - 1)
    at = [c[0] for c in colours]
    rgb = np.stack([np.interp(x, at, [c[1][i] for c in colours]) for i in range(3)], axis=1)
    k = np.clip((0.985 - x) / 0.2, 0, 1)
    a = 255 * k * k * (3 - 2 * k)
    line = np.round(np.column_stack([rgb, a])).astype(np.uint8)
    return Image.fromarray(np.repeat(line[None], h, axis=0), 'RGBA')


BEAM = [(0.0, (255, 226, 74)), (0.3, (255, 216, 50)), (0.6, (255, 190, 18)), (0.84, (255, 158, 2)), (1.0, (226, 116, 0))]
GOLD = [(0.0, (255, 250, 196)), (0.3, (255, 242, 140)), (0.6, (255, 214, 56)), (0.82, (255, 178, 14)), (1.0, (236, 132, 4))]
BLUE = [(0.0, (244, 252, 255)), (0.24, (214, 243, 255)), (0.5, (108, 204, 255)), (0.8, (30, 128, 255)), (1.0, (16, 84, 226))]


def haze(n=64):
    c = (np.arange(n) + 0.5) / n * 2 - 1
    r = np.hypot(c[None], c[:, None])
    k = np.clip(1 - r / 0.97, 0, 1)
    out = np.full((n, n, 4), 255, np.uint8)
    out[:, :, 3] = np.round(255 * k * k * (3 - 2 * k)).astype(np.uint8)
    return Image.fromarray(out, 'RGBA')


def flare():
    blue = np.asarray(Image.open(os.path.join(OUT, 'atomic_flare.png')).convert('RGB')).astype(float) / 255
    light = blue.max(axis=2)
    hot = blue.min(axis=2)          # (white where all of it is)
    gold = np.stack([light, light * (0.70 + 0.30 * hot) * light ** 0.15, hot * 0.9 + light * 0.06], axis=2)
    out = np.dstack([np.round(255 * np.clip(gold, 0, 1)), np.full(light.shape, 255)]).astype(np.uint8)
    return Image.fromarray(out, 'RGBA')


if __name__ == '__main__':
    heart(BEAM).save(os.path.join(OUT, 'energy_beam_gold.png'))
    heart(GOLD).save(os.path.join(OUT, 'energy_heart_gold.png'))
    heart(BLUE).save(os.path.join(OUT, 'energy_heart_blue.png'))
    haze().save(os.path.join(OUT, 'energy_haze.png'))
    body().save(os.path.join(OUT, 'energy_beam_body.png'))
    flare().save(os.path.join(OUT, 'gravity_flare.png'))
