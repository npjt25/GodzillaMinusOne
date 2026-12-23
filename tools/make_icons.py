"""Renders the mod's own item icons from their models (32x32, transparent background).

    python3 tools/make_icons.py
"""
import json
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "godzillaminusone")
KEY = (255, 0, 255)

# item: (model, texture, yaw, pitch, bones to frame (None = all), turn the picture by (degrees)). (The spawn eggs use
# vanilla's spawn egg template, coloured in ModItems.)
ICONS = {
    "searchlight": ("searchlight", "searchlight", 25, 12, None, 0),
    "nuclear_bomb": ("nuclear_bomb", "nuclear_bomb", 30, 10, None, -135),
    "shinsei_maru": ("shinsei_maru", "shinsei_maru", 60, 18, None, 0),
    "emily": ("emily", "emily", 38, 32, None, 0),
}


def icon(item, model, texture, yaw, pitch, fit, turn):
    geo = os.path.join(ASSETS, "geo", "entity", model + ".geo.json")
    tex = os.path.join(ASSETS, "textures", "entity", texture + ".png")
    if not os.path.exists(geo):
        return False
    tmp = os.path.join(ROOT, "build", "icon_tmp.png")
    os.makedirs(os.path.dirname(tmp), exist_ok=True)
    rp.render(geo, tex, tmp, yaw, pitch, 256, bg=KEY, fit_bones=fit)
    a = np.asarray(Image.open(tmp).convert("RGB")).astype(int)
    alpha = (np.abs(a - np.array(KEY)).sum(-1) > 30).astype(np.uint8) * 255
    img = Image.fromarray(np.dstack([a.astype(np.uint8), alpha]), "RGBA")
    if turn:
        img = img.rotate(turn, resample=Image.NEAREST, expand=True)
    box = img.getbbox()
    img = img.crop(box)
    side = max(img.width, img.height)
    square = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    square.paste(img, ((side - img.width) // 2, (side - img.height) // 2))
    small = square.resize((30, 30), Image.LANCZOS)
    padded = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    padded.paste(small, (1, 1))
    arr = np.asarray(padded).copy()
    arr[..., 3] = np.where(arr[..., 3] > 100, 255, 0)
    # a dark outline so it reads on any background
    solid = arr[..., 3] > 0
    edge = np.zeros_like(solid)
    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        edge |= np.roll(np.roll(solid, dy, 0), dx, 1)
    edge &= ~solid
    arr[edge] = [20, 20, 22, 255]
    Image.fromarray(arr, "RGBA").save(os.path.join(ASSETS, "textures", "item", item + ".png"))
    with open(os.path.join(ASSETS, "models", "item", item + ".json"), "w") as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "godzillaminusone:item/" + item}}, f, indent=2)
        f.write("\n")
    os.remove(tmp)
    return True


def save_item(item, arr):
    Image.fromarray(arr, "RGBA").save(os.path.join(ASSETS, "textures", "item", item + ".png"))
    with open(os.path.join(ASSETS, "models", "item", item + ".json"), "w") as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "godzillaminusone:item/" + item}}, f, indent=2)
        f.write("\n")


def remote_detonator():
    """Drawn by hand: an olive-drab radio detonator with a red firing button and a telescopic antenna."""
    a = np.zeros((32, 32, 4), np.uint8)

    def rect(x0, y0, x1, y1, rgb):
        a[y0:y1 + 1, x0:x1 + 1] = list(rgb) + [255]

    # antenna, leaning back to the right, with a red tip
    for i in range(12):
        x, y = 20 + i // 2, 12 - i
        a[y, x] = [196, 200, 204, 255]
        a[y, x + 1] = [120, 124, 128, 255]
    rect(25, 0, 27, 2, (170, 30, 24))
    a[0, 25] = [230, 80, 60, 255]
    # the box
    rect(6, 12, 23, 29, (78, 86, 52))
    rect(6, 12, 23, 13, (104, 112, 70))              # lit top edge
    rect(6, 12, 7, 29, (96, 104, 64))                # lit left edge
    rect(22, 14, 23, 29, (54, 60, 36))               # shaded right edge
    rect(6, 28, 23, 29, (46, 50, 30))                # shaded bottom
    # the firing button in its guard
    rect(10, 9, 17, 11, (40, 40, 38))
    rect(11, 8, 16, 10, (196, 36, 28))
    rect(12, 8, 14, 8, (240, 110, 90))
    # a dial, a lamp and a grille
    rect(9, 16, 14, 21, (30, 32, 26))
    rect(10, 17, 13, 20, (214, 206, 170))
    a[18, 11] = a[19, 12] = [30, 30, 30, 255]
    rect(17, 16, 19, 18, (250, 196, 40))
    for y in (23, 25):
        rect(9, y, 19, y, (40, 44, 28))
    # outline (no wrapping round the edges)
    solid = np.pad(a[..., 3] > 0, 1)
    edge = solid[:-2, 1:-1] | solid[2:, 1:-1] | solid[1:-1, :-2] | solid[1:-1, 2:]
    edge &= ~solid[1:-1, 1:-1]
    a[edge] = [20, 20, 22, 255]
    save_item("remote_detonator", a)


RADAR_LIGHTS = {"": ((60, 220, 70), (170, 255, 170)), "_yellow": ((240, 200, 30), (255, 245, 170)),
                "_red": ((230, 40, 30), (255, 170, 150)), "_orange": ((245, 120, 20), (255, 205, 150)),
                "_purple": ((150, 60, 220), (220, 180, 255)), "_white": ((235, 238, 242), (255, 255, 255))}
# the "radar" property: its light (item.MonsterRadarItem: 0 green, 1 yellow, 2 red, 3 orange, 4 purple, 5 white) / 5
RADAR_ORDER = ["", "_yellow", "_red", "_orange", "_purple", "_white"]


def monster_radar():
    """Drawn by hand: a hand-held radar in gunmetal, its round scope with a sweep and a blip, a stub antenna, and its
    light on top: green, yellow or red (item.MonsterRadarItem; three textures, picked by its model's overrides)."""
    for suffix, (lamp, glint) in RADAR_LIGHTS.items():
        a = np.zeros((32, 32, 4), np.uint8)

        def rect(x0, y0, x1, y1, rgb):
            a[y0:y1 + 1, x0:x1 + 1] = list(rgb) + [255]

        # stub antenna, up from its top left
        for y in range(2, 9):
            a[y, 9] = [170, 174, 178, 255]
            a[y, 10] = [98, 102, 106, 255]
        rect(8, 1, 11, 2, (60, 62, 66))
        # the case
        rect(5, 8, 26, 29, (62, 68, 72))
        rect(5, 8, 26, 9, (92, 98, 104))                # lit top edge
        rect(5, 8, 6, 29, (84, 90, 96))                 # lit left edge
        rect(25, 10, 26, 29, (40, 44, 48))              # shaded right edge
        rect(5, 28, 26, 29, (32, 34, 38))               # shaded bottom
        # its light, on top to the right, in its bezel
        rect(19, 4, 24, 8, (34, 36, 40))
        rect(20, 5, 23, 7, lamp)
        a[5, 20] = list(glint) + [255]
        # the scope: a dark green disc ringed in grey, range rings, the sweep and a blip
        cx, cy, r = 15.5, 17.5, 7.6
        yy, xx = np.mgrid[0:32, 0:32]
        d = np.hypot(xx - cx, yy - cy)
        a[(d <= r + 1.0) & (d > r)] = [26, 28, 30, 255]
        a[d <= r] = [16, 46, 24, 255]
        for ring in (3.0, 5.6):
            a[(np.abs(d - ring) < 0.45) & (d <= r)] = [40, 96, 52, 255]
        ang = np.arctan2(yy - cy, xx - cx)
        sweep = (d <= r) & (np.abs(((ang + 0.9 + np.pi) % (2 * np.pi)) - np.pi) < 0.32)
        a[sweep] = [70, 190, 96, 255]
        a[int(cy) - 4, int(cx) + 3] = list(lamp) + [255]
        a[int(cy) - 4, int(cx) + 4] = list(lamp) + [255]
        # three buttons under the scope
        for x in (9, 14, 19):
            rect(x, 26, x + 2, 26, (24, 26, 28))
            a[26, x] = [120, 124, 128, 255]
        # outline (no wrapping round the edges)
        solid = np.pad(a[..., 3] > 0, 1)
        edge = solid[:-2, 1:-1] | solid[2:, 1:-1] | solid[1:-1, :-2] | solid[1:-1, 2:]
        edge &= ~solid[1:-1, 1:-1]
        a[edge] = [18, 18, 20, 255]
        Image.fromarray(a, "RGBA").save(os.path.join(ASSETS, "textures", "item", "monster_radar" + suffix + ".png"))
    for suffix in RADAR_ORDER[1:]:
        with open(os.path.join(ASSETS, "models", "item", "monster_radar" + suffix + ".json"), "w") as f:
            json.dump({"parent": "minecraft:item/generated",
                       "textures": {"layer0": "godzillaminusone:item/monster_radar" + suffix}}, f, indent=2)
            f.write("\n")
    # its light: the "radar" property (its light / 5)
    with open(os.path.join(ASSETS, "models", "item", "monster_radar.json"), "w") as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "godzillaminusone:item/monster_radar"},
                   "overrides": [{"predicate": {"godzillaminusone:radar": round(i / 5.0, 1)},
                                  "model": "godzillaminusone:item/monster_radar" + suffix}
                                 for i, suffix in enumerate(RADAR_ORDER) if i > 0]},
                  f, indent=2)
        f.write("\n")


def main():
    for item, args in ICONS.items():
        print(item, "ok" if icon(item, *args) else "skipped (no model yet)")
    remote_detonator()
    print("remote_detonator ok")
    monster_radar()
    print("monster_radar ok")


if __name__ == "__main__":
    main()
