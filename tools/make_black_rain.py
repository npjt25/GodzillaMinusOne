"""The black rain's two pictures (client.render.BlackRain): a drop's streak, soft all round, and a veil of it falling further off."""
import os
import numpy as np
from PIL import Image, ImageFilter

HERE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/godzillaminusone/textures/effect/')
rng = np.random.default_rng(9)


def save(name, alpha, grey):
    a = np.clip(alpha, 0, 1) * 255
    g = np.clip(grey, 0, 255) * np.ones_like(a)
    Image.fromarray(np.dstack([g, g, g, a]).round().astype('uint8'), 'RGBA').save(HERE + name, optimize=True)


# four streaks side by side, 16 wide each: a thin core that thickens and darkens towards its foot, and beads off here and there
W, H = 64, 128
alpha = np.zeros((H, W))
y = np.linspace(0, 1, H)[:, None]
for i in range(4):
    x = np.arange(16)[None, :] - 7.5 - .7 * np.sin(y * 5 + i * 2)
    wide = .8 + 1.5 * y ** 1.6
    along = np.sin(np.pi * y ** (.55 + .12 * i)) ** 1.3 * (.72 + .28 * np.sin(y * (17 + 5 * i) + i))
    alpha[:, i * 16:i * 16 + 16] = np.exp(-(x / wide) ** 2) * along
save('black_rain_streaks.png', alpha, 255)

# the veil: a great many fine strands of uneven weight, gone at every edge
W, H = 128, 128
strands = rng.random((H * 4, W)) ** 3
strands = np.asarray(Image.fromarray((strands * 255).astype('uint8')).resize((W, H * 4)).filter(ImageFilter.GaussianBlur(.8))).astype(float)
k = 61
strands = np.apply_along_axis(lambda c: np.convolve(np.concatenate([c, c[:k - 1]]), np.hanning(k) / np.hanning(k).sum(), 'valid'), 0, strands)[::4]
strands = (strands - strands.min()) / (strands.max() - strands.min())
broad = np.asarray(Image.fromarray((rng.random((6, 7)) * 255).astype('uint8')).resize((W, H), Image.BICUBIC)).astype(float) / 255
x = np.linspace(-1, 1, W)[None, :]
y = np.linspace(-1, 1, H)[:, None]
edge = np.clip(1 - x ** 2, 0, 1) ** 1.5 * np.clip(1 - y ** 2, 0, 1) ** 1.2
save('black_rain_veil.png', edge * (.25 + .75 * strands) * (.45 + .75 * broad), 255)
