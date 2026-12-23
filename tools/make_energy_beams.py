#!/usr/bin/env python3
"""
King Ghidorah's beams' textures (client.render.EnergyBeams).

    python3 tools/make_energy_beams.py

writes, in textures/entity/

    energy_beam_body.png   white, opaque down its middle, clear at its edges (across it): a beam's coloured body, laid over
                           what's behind it (its colour's given where it's drawn)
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


def flare():
    blue = np.asarray(Image.open(os.path.join(OUT, 'atomic_flare.png')).convert('RGB')).astype(float) / 255
    light = blue.max(axis=2)
    hot = blue.min(axis=2)          # (white where all of it is)
    gold = np.stack([light, light * (0.70 + 0.30 * hot) * light ** 0.15, hot * 0.9 + light * 0.06], axis=2)
    out = np.dstack([np.round(255 * np.clip(gold, 0, 1)), np.full(light.shape, 255)]).astype(np.uint8)
    return Image.fromarray(out, 'RGBA')


if __name__ == '__main__':
    body().save(os.path.join(OUT, 'energy_beam_body.png'))
    flare().save(os.path.join(OUT, 'gravity_flare.png'))
