"""Offline renders of the Shinsei Maru (tools/make_props.py) for the README: docs/shinsei_maru_preview.png, broadside at
the waterline from either side (as the film's stills have her: her bow to the right from starboard, to the left from
port), from her starboard quarter, and from overhead.

    python3 tools/preview_boat.py
"""
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "godzillaminusone")
GEO = os.path.join(ASSETS, "geo", "entity", "shinsei_maru.geo.json")
TEX = os.path.join(ASSETS, "textures", "entity", "shinsei_maru.png")
B = 8.0          # model pixels to a block (she's built at half size)
WATER = 0.7      # her waterline above her keel (ShinseiMaruEntity.DRAFT)


def water(ext=16.0):
    e = ext * B
    return [(np.array([(-e, WATER * B, e), (e, WATER * B, e), (e, WATER * B, -e), (-e, WATER * B, -e)], float), (0.2, 0.27, 0.3))]


def cam(eye, target, fov):
    """In the renderer's space (blocks here): x to starboard, y up from her keel, z aft (her bow at -z)."""
    return {"eye": tuple(v * B for v in eye), "target": tuple(v * B for v in target), "fov": fov}


VIEWS = [
    cam((21.0, 1.35, -0.4), (0.0, 2.15, -0.4), 30),    # from starboard: her bow to the right
    cam((-21.0, 1.35, -0.4), (0.0, 2.15, -0.4), 30),   # from port: her bow to the left
    cam((12.0, 6.5, 13.0), (0.0, 2.0, 0.5), 30),       # her starboard quarter
    cam((0.01, 30.0, 0.0), (0.0, 0.0, 0.0), 17),       # overhead
]


def main():
    tmp = os.path.join(ROOT, "build", "boat_preview")
    os.makedirs(tmp, exist_ok=True)
    tiles = []
    for i, view in enumerate(VIEWS):
        path = os.path.join(tmp, "view%d.png" % i)
        rp.render(GEO, TEX, path, camera=view, props=water(), size=310, width=625, bg=((150, 170, 188), (196, 206, 212)))
        tiles.append(Image.open(path).convert("RGB"))
    sheet = Image.new("RGB", (1250, 620))
    for i, tile in enumerate(tiles):
        sheet.paste(tile, ((i % 2) * 625, (i // 2) * 310))
    sheet.save(os.path.join(ROOT, "docs", "shinsei_maru_preview.png"))
    print("wrote docs/shinsei_maru_preview.png")


if __name__ == "__main__":
    main()
