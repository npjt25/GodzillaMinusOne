"""Godzilla Minus Zero's model as the owner made it in Blockbench (tools/owner_edits/godzilla_minus_zero.model.geo.json,
as they sent it), made ready for the game, with the colours they asked for.

    python3 tools/make_minus_zero_owner_model.py

This is what his model and skin come from now: it runs last, over tools/make_minus_zero.py and make_minus_zero_dorsals.py
(it starts from what they left, kept in backups/models-0.2.0-minus-zero-2/, so running it again gives the same result).
Minus One isn't touched. The owner's shapes and places stay exactly as sent. Changed here:

  - His jaw rests shut (it was sent 25 degrees open, and hung open in the game): his moves open it from there.

  - The spikes on his head, jaw, neck, chest, shoulders and arms were in flat blocks of the near-black of the cracks
    between his scales. Each face now has a piece of real scale off the part of him it grows from, at the scale his skin
    is (a unit of skin to a unit of spike), as light as the skin there.
  - His dorsal fins were blue-grey, their points and two whole formations much lighter. All one dark grey now: the same
    three swatches on his sheet, brought to one shade. (Their glow is on a sheet of its own, and is as it was.)
  - Boxes the owner made slimmer or longer (his legs, toes and hips) keep the skin laid out for them: a box's layout goes
    by its size, so it had slid off onto its neighbours'.
  - Plain faces inside his waist, which show with the pieces in front of them gone, have scales.
  - Two small points on his tail's left row that touched nothing are moved a unit, onto it.
"""
import json
import math
import os
import random

import numpy as np
from PIL import Image


ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "godzillaminusone")
BEFORE = os.path.join(ROOT, "backups", "models-0.2.0-minus-zero-2")
OWNER = os.path.join(ROOT, "tools", "owner_edits", "godzilla_minus_zero.model.geo.json")
NAME = "godzilla_minus_zero"
PX = 2                                      # texels to a unit
SWATCHES = ((158, 236), (174, 236), (190, 236))     # (make_minus_zero_dorsals.py's: root, middle, point)
SWATCH = 16
FIN = (34.0, 34.0, 35.5)                    # his fins' dark grey
FIN_DEAD = (33.0, 28.0, 25.0)               # (scorched)
# whose skin each part's spikes wear
SKIN_OF = {"Head": ("Neck", "neck2"), "Jew": ("Neck", "neck2"), "Neck": ("Neck", "neck2"), "neck2": ("Neck", "neck2"),
           "Chest": ("Chest", "Right_arm"), "Right_arm": ("Right_arm", "bone"), "Left_arm": ("Right_arm", "bone"),
           "bone": ("bone", "Right_arm"), "bone4": ("bone", "Right_arm")}


def box_faces(uv, size):
    """A box's layout on the sheet, as faces of their own."""
    (u, v), (w, h, d) = uv, (math.floor(s) for s in size)
    return {"north": (u + d, v + d, w, h), "south": (u + d + w + d, v + d, w, h), "east": (u, v + d, d, h),
            "west": (u + d + w, v + d, d, h), "up": (u + d, v, w, d), "down": (u + d + w, v + d, w, -d)}


def per_face(faces):
    return {n: {"uv": [round(u, 3), round(v, 3)], "uv_size": [round(w, 3), round(h, 3)]} for n, (u, v, w, h) in faces.items()}


def keep_layout(bones, before):
    n = 0
    for name, bone in bones.items():
        for c in bone.get("cubes", []):
            if isinstance(c["uv"], dict):
                continue
            was = [q for q in before[name].get("cubes", []) if q["uv"] == c["uv"]]
            floors = [[math.floor(s) for s in q["size"]] for q in was]
            if was and [math.floor(s) for s in c["size"]] not in floors:
                faces = box_faces(was[0]["uv"], was[0]["size"])
                if c.pop("mirror", False):
                    faces["east"], faces["west"] = faces["west"], faces["east"]
                    faces = {f: (u + w, v, -w, h) for f, (u, v, w, h) in faces.items()}
                c["uv"] = per_face(faces)
                n += 1
    return n


class Skin:
    """Pieces of his own skin."""

    def __init__(self, sheet, bones):
        self.a = np.array(sheet.convert("RGBA")).astype(float)
        self.bones = bones
        self.cache = {}

    def light(self, u0, v0, w, h):
        p = self.a[int(v0 * PX):int((v0 + h) * PX), int(u0 * PX):int((u0 + w) * PX)].reshape(-1, 4)
        if len(p) < int(w * PX) * int(h * PX) or (p[:, 3] < 250).any():
            return None
        return p[:, :3] @ (0.3, 0.59, 0.11), p[:, 0].mean() - p[:, 2].mean()

    def rects(self, names):
        if names not in self.cache:
            out = []
            for n in names:
                for c in self.bones[n].get("cubes", []):
                    if isinstance(c["uv"], dict):
                        continue
                    for f, (u, v, w, h) in box_faces(c["uv"], c["size"]).items():
                        if h < 0:
                            v, h = v + h, -h
                        if f in ("north", "south", "east", "west") and min(w, h) >= 5:
                            out.append((u, v, w, h))
            whole = [self.light(*r) for r in out]
            lit = np.concatenate([x[0] for x in whole if x is not None])
            self.cache[names] = out, lit.mean(), lit.std()
        return self.cache[names]

    def piece(self, names, w, h, rng):
        """A piece w x h units (in whole texels), as light as that skin is, and as scaly; none of his yellow highlights."""
        rects, mean, sd = self.rects(names)
        w, h = (max(1.0, round(x * PX) / PX) for x in (w, h))
        best = None
        for _ in range(260):
            u, v, rw, rh = rng.choice(rects)
            fw, fh = min(w, rw), min(h, rh)
            u0 = u + rng.randint(0, int((rw - fw) * PX)) / PX
            v0 = v + rng.randint(0, int((rh - fh) * PX)) / PX
            got = self.light(u0, v0, fw, fh)
            if got is None or got[1] > 4.0:
                continue
            off = abs(got[0].mean() - mean) + 0.5 * abs(got[0].std() - sd)
            if best is None or off < best[0]:
                best = off, (u0, v0, fw, fh)
            if off < 2.0:
                break
        return best[1]


def reskin(bones, skin):
    n = 0
    for name, names in SKIN_OF.items():
        for i, c in enumerate(bones[name]["cubes"]):
            if not isinstance(c["uv"], dict) or min(c["uv"]["north"]["uv_size"]) < 1.0:       # (his small teeth: as they are)
                continue
            rng = random.Random("%s %d" % (name.replace("Left_arm", "Right_arm").replace("bone4", "bone"), i))
            w, h, d = c["size"]
            sides = {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}
            c["uv"] = per_face({f: skin.piece(names, a, b, rng) for f, (a, b) in sides.items() if f in c["uv"]})
            n += 1
    return n


def cover(bones, skin):
    """The boxes inside his waist: plain faces, never meant to be seen, that show now."""
    n = 0
    for i, c in enumerate(bones["Body"]["cubes"]):
        for f, q in c["uv"].items():
            (u, v), (w, h) = q["uv"], q["uv_size"]
            u, w, v, h = min(u, u + w), abs(w), min(v, v + h), abs(h)
            got = skin.light(u, v, w, h)
            if got is not None and got[0].std() < 9.0:
                c["uv"][f] = per_face({f: skin.piece(("Metalbody",), w, h, random.Random("waist %d %s" % (i, f)))})[f]
                n += 1
    return n


def seat(bones):
    """The two loose points: a unit forward along his tail, onto the next of the row (the shortest way to touch it)."""
    for i in (34, 35):
        c = bones["T16_side"]["cubes"][i]
        for at in ("origin", "pivot"):
            if at in c:
                c[at][2] = round(c[at][2] - 1.0, 5)


def one_grey(sheet, colour):
    """His fins' three swatches in one shade: their ridges and cracks still there, but faint."""
    a = np.array(sheet.convert("RGBA")).astype(float)
    n = SWATCH * PX
    for u, v in SWATCHES:
        y, x = v * PX, u * PX
        lum = a[y:y + n, x:x + n, :3] @ (0.3, 0.59, 0.11)
        grain = np.clip((lum - lum.mean()) / (lum.std() + 1e-6), -2.0, 1.6) * 0.09
        a[y:y + n, x:x + n, :3] = np.array(colour) * (1.0 + grain[..., None])
    return Image.fromarray(np.clip(np.round(a), 0, 255).astype(np.uint8), "RGBA")


def main():
    data = json.load(open(OWNER))
    old = json.load(open(os.path.join(BEFORE, NAME + ".geo.json")))
    geo, was = data["minecraft:geometry"][0], old["minecraft:geometry"][0]
    geo["description"] = was["description"]         # (his bounds: the owner's file has Blockbench's, which cut his tail off)
    bones, before = ({b["name"]: b for b in g["bones"]} for g in (geo, was))
    assert list(bones) and set(bones) == set(before), "every bone his animations move"
    laid = keep_layout(bones, before)
    skin = Image.open(os.path.join(BEFORE, NAME + ".png"))
    his = Skin(skin, before)
    spikes = reskin(bones, his)
    covered = cover(bones, his)
    seat(bones)
    bones["Jew"].pop("rotation", None)
    with open(os.path.join(ASSETS, "geo", "entity", NAME + ".geo.json"), "w") as f:
        json.dump(data, f, indent=1)
        f.write("\n")
    tex = os.path.join(ASSETS, "textures", "entity")
    one_grey(skin, FIN).save(os.path.join(tex, NAME + ".png"))
    one_grey(Image.open(os.path.join(BEFORE, NAME + "_dead.png")), FIN_DEAD).save(os.path.join(tex, NAME + "_dead.png"))
    print("%d cubes; %d boxes kept to their skin; %d spikes in his own scales; %d plain faces covered"
          % (sum(len(b.get("cubes", [])) for b in bones.values()), laid, spikes, covered))


if __name__ == "__main__":
    main()
