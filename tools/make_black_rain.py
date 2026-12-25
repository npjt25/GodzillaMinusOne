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

# the veil: a sheet of rain a long way off. Hardly any strands to be told apart in it, thicker here and thinner there, and it fades out so
# gradually towards every edge that where one ends and the next begins isn't to be seen
W, H = 128, 128


def smooth(across, down):
    small = Image.fromarray((rng.random((down, across)) * 255).astype('uint8'))
    return np.asarray(small.resize((W, H), Image.BICUBIC).filter(ImageFilter.GaussianBlur(2))).astype(float) / 255


strands = .6 * smooth(34, 3) + .4 * smooth(70, 4)
broad = smooth(5, 3)
x = np.linspace(-1, 1, W)[None, :]
y = np.linspace(-1, 1, H)[:, None]
edge = np.cos(x * np.pi / 2) ** 2 * np.cos(y * np.pi / 2) ** 1.6
save('black_rain_veil.png', edge * (.55 + .45 * strands) * (.55 + .6 * broad), 255)
