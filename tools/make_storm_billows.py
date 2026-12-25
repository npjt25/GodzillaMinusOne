"""The storm's four puffs (textures/effect/storm_billows.png), from the grey ones of the mushroom cloud's own sprites
(nuclear_cloud.png's first row): the same smoke, its colour taken out (the storm's program puts it in), four times as fine and its
edge softened. And the same with a hard edge, for drawing it as the game draws its own things (with a shader pack on)."""
import os
import numpy as np
from PIL import Image, ImageFilter

HERE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/godzillaminusone/textures/effect/')
N = 256
src = Image.open(HERE + 'nuclear_cloud.png').convert('RGBA')
out = Image.new('RGBA', (N * 2, N * 2))
solid = Image.new('RGBA', (N * 2, N * 2))
y, x = np.mgrid[0:N, 0:N]
r = np.hypot(x - (N - 1) / 2, y - (N - 1) / 2) / (N / 2)
rng = np.random.default_rng(4)
for i in range(4):
    c = np.asarray(src.crop((i * 64, 0, i * 64 + 64, 64))).astype(float)
    grey = c[..., :3] @ [.3, .59, .11]
    there = c[..., 3] > 100
    lo, hi = np.percentile(grey[there], [3, 98])
    grey = np.clip((grey - lo) / (hi - lo), 0, 1)
    grey[~there] = grey[there].mean()
    big = np.asarray(Image.fromarray((grey * 255).astype('uint8')).resize((N, N), Image.BICUBIC).filter(ImageFilter.GaussianBlur(1.6))).astype(float)
    ash = np.asarray(Image.fromarray(rng.integers(0, 255, (N, N), 'uint8')).filter(ImageFilter.GaussianBlur(1.1))).astype(float) - 127
    big = np.clip(30 + big * .84 + ash * .55, 0, 255)
    mask = np.asarray(Image.fromarray((there * 255).astype('uint8')).resize((N, N), Image.BICUBIC).filter(ImageFilter.GaussianBlur(9))).astype(float)
    alpha = np.clip((mask / 255 - .06) / .80, 0, 1) * np.clip((1 - r) / .12, 0, 1) * 255
    at = (i % 2 * N, i // 2 * N)
    g = big.round().astype('uint8')
    out.paste(Image.fromarray(np.dstack([g, g, g, alpha.round().astype('uint8')]), 'RGBA'), at)
    solid.paste(Image.fromarray(np.dstack([g, g, g, np.where(alpha > 115, 255, 0).astype('uint8')]), 'RGBA'), at)
out.save(HERE + 'storm_billows.png', optimize=True)
solid.resize((N, N), Image.NEAREST).save(HERE + 'storm_billows_solid.png', optimize=True)
