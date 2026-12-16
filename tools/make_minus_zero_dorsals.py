"""Godzilla Minus Zero's dorsal fins, remodelled (0.2.0): taller, sharper, more branching than Minus One's, so his
silhouette alone tells him apart, and a three-pronged crown near the end of his tail.

    python3 tools/make_minus_zero_dorsals.py

It starts from his model and textures as they were before (backups/models-0.2.0-minus-zero/: what
tools/make_minus_zero.py made, with the owner's own Blockbench edits laid over it), so running it again gives the same
result. Only his plate bones' cubes are replaced (T, T2 ... T22 and the rows either side, T12_side ... T22_side): their
names, parents, pivots and rotations stay, so every animation, his charge's plate-by-plate glow (by bone:
client.render.GodzillaMinusZeroRenderer), his tail strike and his underwater display work on them as before, and each
tail formation follows the tail segment it's on. Minus One's model and textures are not touched.

Each formation, in its plate bone's own frame (its plate's up, and back along his body: towards his tail):
  - a broad armoured root, sunk into his back, with smaller growths round it;
  - a central spike, thick at its foot and tapering in steps to a narrow point, bent a little and leaning back (on top
    of the lean back its plate bone already has: some 20-30 degrees in all on his back, more on his tail);
  - three to five branches off it, forward and back (and a little out), 35-75% of its height, each tapering to a point,
    with deep gaps between them;
  - a few small points round the junctions and the root.
The rows either side are smaller (40-65% of the middle one beside them) and lean out. Heights fall from the upper back
(the tallest: 100%) down to the tail, as in the brief (Minus One's plates as they were for comparison); the tail's are
narrower and lean further back. Near the end of his tail (T22), on one shared armoured foundation, three prongs: one
reaching back along the tail (28 degrees up from it), the tallest (62 degrees), and one nearly upright (85 degrees), with
smaller spikes and deep V-shaped gaps between, the rounded end of the tail left beyond it; its lateral points are on
T22_side (the plates either side of T22 before), so they light with his side rows.

Its texture: three swatches painted where his sheets have room (per-face UVs on the new cubes): its roots near-black
volcanic charcoal, its middles dark graphite with a cold blue-grey cast and vertical ridges, its points a lighter
graphite with sharp cold highlights; dark at rest. In his charge glow sheet the same swatches glow (brightest at the
points), so every new part lights with its bone. His corpse's sheet gets scorched swatches.
"""
import json
import math
import os
import shutil
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402
import make_ghidorah as mg   # noqa: E402  (its box/rod/spike builders and Bedrock rotations)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "godzillaminusone")
BACKUP = os.path.join(ROOT, "backups", "models-0.2.0-minus-zero")
GEO = os.path.join(ASSETS, "geo", "entity", "godzilla_minus_zero.geo.json")
TEX = os.path.join(ASSETS, "textures", "entity")
SKIN, DEAD, GLOW = "godzilla_minus_zero.png", "godzilla_minus_zero_dead.png", "godzilla_minus_zero_charged_glow.png"
PX = 2               # texture pixels per unit
SWATCH = 16          # units square
SWATCHES = {"root": (158, 236), "mid": (174, 236), "tip": (190, 236)}

# each middle-row formation's height (units; Minus One's plate beside it, for comparison, in the comment), and the
# rows either side of the middle one as a share of it. The upper back's (T) is the tallest: 100%.
HEIGHT = {
    "T10": 26, "T11": 26,           # the base of his neck (Minus One's 27.6)
    "T": 55,                        # his upper back, the tallest (36)
    "T2": 35, "T3": 35,             # either side of it, over the shoulders (32.4)
    "T4": 50,                       # the middle of his back (32.4)
    "T5": 31, "T6": 31,             # either side of it (32.4)
    "T7": 37,                       # his lower back (32.4)
    "T8": 23, "T9": 23,             # either side of it (32.4)
    "T12": 33, "T13": 21, "T14": 21,    # the base of his tail, and either side (32.7, 32.7)
    "T15": 30, "T16": 27, "T17": 25, "T18": 22, "T19": 18, "T20": 15, "T21": 13,   # down his tail (24.5 .. 14.7)
}
SIDE_SHARE = 0.55     # the flanking plates' (T12_side ...) of their middle one
CROWN = "T22"
CROWN_HEIGHT = 26.0   # its tallest prong (twice the last of his tail's plates before it)
# (0.2.0, third round) every formation and the crown 15% smaller than the sizes above (heights, widths and depths all,
# about its foot, where it stays)
SCALE = 0.85


def unit(v):
    return mg.unit(v)


class Frame:
    """A plate bone's frame: its plate's up, back along his body (towards his tail), and out (to his side)."""

    def __init__(self, bones, mats, name, use_parent=False):
        self.name = name
        b = bones[name]
        self.R = self.rot(mats[name])
        up = np.array([0.0, 1.0, 0.0])
        if use_parent:
            # (the crown: up from the top of the tail segment it's on, and along it)
            P = self.rot(mats[b["parent"]])
            up = self.local(P @ np.array([0.0, 1.0, 0.0]))
            back = self.local(P @ np.array([0.0, 0.0, 1.0]))
        else:
            back = self.local(np.array([0.0, 0.0, 1.0]))
        back = back - up * np.dot(back, up)
        self.up = unit(up)
        self.back = unit(back)
        self.out = unit(np.cross(self.up, self.back))

    @staticmethod
    def rot(M):
        F = np.diag([-1.0, 1.0, 1.0])
        return F @ M[:3, :3] @ F         # (local geo directions to world geo directions)

    def local(self, world):
        return self.R.T @ world


def extents(bone):
    cs = bone.get("cubes", [])
    lo = np.array([min(c["origin"][i] for c in cs) for i in range(3)])
    hi = np.array([max(c["origin"][i] + c["size"][i] for c in cs) for i in range(3)])
    return lo, hi


def spike(m, bone, base, tip, w, d, kind_lo="mid", steps=3):
    """A tapering spike from base to tip, w across (his side to side), d deep (along him), in steps; its last step
    a point."""
    base, tip = np.asarray(base, float), np.asarray(tip, float)
    fr = [(0.0, 0.5, 1.0), (0.42, 0.8, 0.6), (0.74, 1.0, 0.28)][:steps] if steps == 3 else [(0.0, 0.62, 1.0), (0.52, 1.0, 0.42)]
    for k, (f0, f1, s) in enumerate(fr):
        c = m.rod(bone, base + (tip - base) * f0, base + (tip - base) * f1, max(0.3, w * s), max(0.3, d * s), "dorsal",
                  ext=0.12 if f0 > 0 else 0.0, across=ACROSS[0])
        c["swatch"] = "tip" if k == len(fr) - 1 else kind_lo


ACROSS = [np.array([1.0, 0.0, 0.0])]


def formation(m, name, fr, base, H, W, D, seed, lean=22.0, branches=4, smalls=5, tilt=0.0, tail=False):
    """A dorsal formation on bone `name` (see the module's notes): its foot at `base`, H tall, W across, D deep."""
    rng = np.random.default_rng(seed)
    ACROSS[0] = fr.out
    lean = math.radians(lean + rng.uniform(-4.0, 4.0))
    out_tilt = math.radians(tilt)
    axis = unit(fr.up * math.cos(lean) + fr.back * math.sin(lean) + fr.out * math.sin(out_tilt))
    # the root: broad, armoured, sunk into his back; smaller growths overlapping round it
    root_c = base + fr.up * (0.06 * H - 0.8)
    c = m.rod(name, root_c - fr.up * (0.11 * H + 1.0), root_c + fr.up * (0.11 * H + 1.0), W * 1.5, D * 0.9, "dorsal",
              across=fr.out)
    c["swatch"] = "root"
    for k in range(3):
        z = (k - 1) * D * 0.38 + rng.uniform(-1.0, 1.0)
        g = base + fr.back * z + fr.up * (0.05 * H)
        c = m.rod(name, g - fr.up * 1.5, g + fr.up * (0.06 * H + 1.2) + fr.back * rng.uniform(-1.0, 1.0),
                  W * 1.15, D * 0.28, "dorsal", across=fr.out)
        c["swatch"] = "root"
    # the central spike: thick at its foot, tapering straight to a narrow point (its upper half as wide where it starts
    # as the lower half's top: no step out, no kink, at the top)
    foot = base + axis * (0.08 * H)
    bend = axis
    mid = foot + axis * (0.5 * H)
    tip = mid + bend * (0.47 * H)
    spike(m, name, foot, mid + axis * 0.4, W * 1.1, D * (0.68 if not tail else 0.55), "mid", steps=2)
    spike(m, name, mid - axis * 0.6, tip, W * 0.5, D * (0.3 if not tail else 0.24), "mid", steps=3)
    rng.uniform(-0.06, 0.1), rng.uniform(-0.04, 0.04)   # (as many draws as when it bent: the branches as they were)
    # its branches: forward and back off it, a little out, each to its point
    picks = sorted(rng.choice([0.26, 0.36, 0.46, 0.56, 0.66], size=branches, replace=False))
    for k, f in enumerate(picks):
        at = foot + axis * (f * H) if f <= 0.55 else mid + bend * ((f - 0.5) * H)
        fwd = -1.0 if k % 2 == 0 else 1.0
        if tail:
            fwd = 1.0 if k % 3 else -0.6       # (the tail's lean back, most of them)
        ang = math.radians(rng.uniform(35.0, 55.0))
        side = rng.uniform(-0.35, 0.35)
        d = unit(axis * math.cos(ang) + fr.back * (fwd * math.sin(ang)) + fr.out * side)
        L = H * rng.uniform(0.35, 0.72) * (1.0 - 0.45 * f)
        spike(m, name, at, at + d * L, W * 0.7, D * (0.27 if not tail else 0.22), "mid", steps=3)
    # small points at the junctions and round the root
    for k in range(smalls):
        f = rng.uniform(0.05, 0.6)
        at = foot + axis * (f * H) + fr.back * rng.uniform(-0.3, 0.3) * D
        d = unit(fr.up * rng.uniform(0.3, 1.0) + fr.back * rng.uniform(-1.0, 1.0) + fr.out * rng.uniform(-0.8, 0.8))
        spike(m, name, at, at + d * H * rng.uniform(0.08, 0.16), W * 0.45, D * 0.1 + 0.4, "mid", steps=2)


def crown(m, name, fr, base, seed, side=None):
    """The three-pronged crown near the end of his tail, on one foundation (see the module's notes)."""
    rng = np.random.default_rng(seed)
    ACROSS[0] = fr.out
    H = CROWN_HEIGHT
    a = fr.back                  # along the tail, towards its end
    u = fr.up
    # the shared foundation: long along the tail, armoured, sunk into its top; small growths along it
    f0 = base - a * 5.5
    f1 = base + a * 5.5
    c = m.rod(name, f0 - u * 1.0, f1 - u * 1.0, 4.2, 5.0, "dorsal", across=fr.out)
    c["swatch"] = "root"
    for k, z in enumerate((-4.5, -1.5, 1.5, 4.5)):
        g = base + a * z
        c = m.rod(name, g - u * 1.0, g + u * 2.2 + a * 0.6, 2.4, 2.6, "dorsal", across=fr.out)
        c["swatch"] = "root"
    # the three prongs: back along the tail, the tallest, and the nearly upright one nearest his body
    prongs = (("distal", 28.0, 1.25, 3.5), ("central", 62.0, 1.0, 0.0), ("proximal", 85.0, 0.82, -3.5))
    for label, deg, k, z in prongs:
        ang = math.radians(deg + rng.uniform(-3.0, 3.0))
        d = unit(a * math.cos(ang) + u * math.sin(ang))
        foot = base + a * z + u * 0.6
        L = H * k
        mid = foot + d * (0.5 * L)
        bend = d                 # (straight, its upper half no wider than the lower half's top)
        spike(m, name, foot, mid + d * 0.3, 3.4 if label == "central" else 2.8, 4.6 if label == "central" else 3.8, "mid", steps=2)
        spike(m, name, mid - d * 0.4, mid + bend * (0.5 * L), 1.5, 1.9, "mid", steps=3)
    # smaller spikes round it, and lateral points on its foundation
    for k, (z, deg, L) in enumerate(((-1.8, 74.0, 6.0), (1.8, 45.0, 5.5), (5.2, 18.0, 4.5), (-5.5, 95.0, 4.0))):
        ang = math.radians(deg)
        d = unit(a * math.cos(ang) + u * math.sin(ang) + fr.out * rng.uniform(-0.25, 0.25))
        at = base + a * z + u * 1.0
        spike(m, name, at, at + d * L, 1.2, 1.3, "mid", steps=2)
    # (its lateral points: on the bone of the plates either side of it, T22_side, which has its pivot and tilt, so
    # they light with his side rows in his second charge, as those plates did)
    for s in (-1.0, 1.0):
        for z in (-3.0, 0.5, 3.5):
            at = base + a * z + u * 0.2 + fr.out * s * 1.2
            d = unit(fr.out * s + u * 0.5 + a * 0.3)
            spike(m, side or name, at, at + d * 3.2, 0.9, 1.1, "mid", steps=2)


def shrink(cubes, base, s):
    """Cubes made smaller by s about base (each point of them: origins, sizes and pivots; rotations as they are)."""
    base = np.asarray(base, float)
    for c in cubes:
        c["origin"] = list(base + (np.asarray(c["origin"], float) - base) * s)
        c["size"] = list(np.asarray(c["size"], float) * s)
        if "pivot" in c:
            c["pivot"] = list(base + (np.asarray(c["pivot"], float) - base) * s)
        if "inflate" in c:
            c["inflate"] = c["inflate"] * s


class Scaled:
    """Whatever's made on these bones between entering and leaving: SCALE smaller, about base."""

    def __init__(self, m, names, base):
        self.m, self.names, self.base = m, [n for n in names if n in m.by_name], base

    def __enter__(self):
        self.before = {n: len(self.m.by_name[n]["cubes"]) for n in self.names}

    def __exit__(self, *exc):
        for n in self.names:
            shrink(self.m.by_name[n]["cubes"][self.before[n]:], self.base, SCALE)


def per_face_uv(c, rng):
    """Its faces on its swatch: each face as much of the swatch as it's units across (up to all of it), at a place of
    its own in it."""
    sw = SWATCHES[c.pop("swatch", "mid")]
    w, h, d = c["size"]
    dims = {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}
    uv = {}
    for face, (a, b) in dims.items():
        uw, vh = min(SWATCH, max(1.0, a)), min(SWATCH, max(1.0, b))
        u0 = sw[0] + rng.uniform(0.0, SWATCH - uw)
        v0 = sw[1] + rng.uniform(0.0, SWATCH - vh)
        uv[face] = {"uv": [round(u0, 2), round(v0, 2)], "uv_size": [round(uw, 2), round(vh, 2)]}
    c["uv"] = uv


def clean(c):
    return {k: v for k, v in c.items() if k in ("origin", "size", "pivot", "rotation", "uv", "inflate")}


def build(data):
    geo = data["minecraft:geometry"][0]
    bones = {b["name"]: b for b in geo["bones"]}
    mats = rp.bone_matrices(geo["bones"], None)
    m = mg.Model()
    for name in bones:
        m.bone(name, None, bones[name]["pivot"])
    made = {}
    seed = 900
    middle = [n for n in HEIGHT]
    for name in middle + [n + "_side" for n in HEIGHT if n + "_side" in bones] + [CROWN, CROWN + "_side"]:
        if name not in bones or not bones[name].get("cubes"):
            continue
        seed += 7
        lo, hi = extents(bones[name])
        if name == CROWN:
            fr = Frame(bones, mats, name, use_parent=True)
            # (its foot: on the top of the tail where the plate stood, a little forward of the end)
            base = np.array([(lo[0] + hi[0]) / 2.0, lo[1] + 2.0, (lo[2] + hi[2]) / 2.0 - 2.0])
            with Scaled(m, [CROWN, CROWN + "_side"], base):
                crown(m, name, fr, base, seed, CROWN + "_side" if CROWN + "_side" in bones else None)
            if CROWN + "_side" in bones:
                made[CROWN + "_side"] = m.by_name[CROWN + "_side"]["cubes"]
        elif name == CROWN + "_side":
            continue        # (the crown's own lateral points, made with it, take their place)
        elif name.endswith("_side"):
            fr = Frame(bones, mats, name)
            mid_h = HEIGHT[name[:-len("_side")]] * SIDE_SHARE
            for s in (-1.0, 1.0):
                base = np.array([s * 2.6, lo[1] + 1.0, (lo[2] + hi[2]) / 2.0])
                with Scaled(m, [name], base):
                    formation(m, name, fr, base, mid_h, 1.4, (hi[2] - lo[2]) * 0.8, seed + (5 if s > 0 else 0), lean=14.0,
                              branches=2, smalls=2, tilt=s * 25.0, tail=True)
        else:
            fr = Frame(bones, mats, name)
            tail = name in ("T15", "T16", "T17", "T18", "T19", "T20", "T21")
            H = HEIGHT[name]
            W = max(1.6, (hi[0] - lo[0]) * 0.8)
            D = (hi[2] - lo[2]) * 0.85
            base = np.array([(lo[0] + hi[0]) / 2.0, lo[1] + 1.0, (lo[2] + hi[2]) / 2.0])
            big = H >= 30
            with Scaled(m, [name], base):
                formation(m, name, fr, base, H, W, D, seed, lean=(14.0 if tail else 9.0), branches=(5 if big else 4 if H >= 20 else 3),
                          smalls=(7 if big else 4), tail=tail)
        made[name] = m.by_name[name]["cubes"]
    rng = np.random.default_rng(42)
    count = 0
    for name, cubes in made.items():
        out = []
        for c in cubes:
            per_face_uv(c, rng)
            out.append(clean(c))
        bones[name]["cubes"] = out
        count += len(out)
    return count, sorted(made)


def paint_swatches(img, mode):
    """The three swatches: at rest (mode 'skin'), scorched (his corpse's), or glowing (his charge's)."""
    a = np.array(img).astype(float)
    rng = np.random.default_rng({"skin": 3, "dead": 4, "glow": 5}[mode])
    n = SWATCH * PX
    ys, xs = np.mgrid[0:n, 0:n] / float(n - 1)
    glow_colour = None
    if mode == "glow":
        lit = a[a[..., 3] > 0][:, :3]
        glow_colour = np.median(lit, axis=0) if len(lit) else np.array([120.0, 200.0, 255.0])
    for name, (u, v) in SWATCHES.items():
        x0, y0 = u * PX, v * PX
        noise = rng.random((n, n))
        if mode == "glow":
            k = {"root": 0.55, "mid": 0.82, "tip": 1.0}[name] * (0.85 + 0.15 * noise)
            if name != "root":
                k = k * (0.8 + 0.25 * (1.0 - ys))          # (brighter to its point)
            region = glow_colour[None, None, :] * k[..., None]
        else:
            base = {"root": (17, 17, 18), "mid": (33, 36, 42), "tip": (52, 56, 63)}[name]
            region = np.array(base, float)[None, None, :] * (0.82 + 0.3 * noise)[..., None]
            # vertical armoured ridges and fractured, stepped lines
            ridges = (np.sin(xs * math.pi * 2 * (5 if name != "root" else 3) + noise * 0.6) > 0.82)
            region[ridges] *= 1.22 if name != "root" else 1.1
            cracks = rng.random((n, n)) < (0.015 if name == "root" else 0.008)
            region[cracks] *= 0.45
            if name == "tip":
                region[(rng.random((n, n)) < 0.04)] = np.array([84.0, 90.0, 102.0])     # cold glints
            if mode == "dead":
                region = region * np.array([0.72, 0.62, 0.55]) + np.array([10.0, 4.0, 0.0])
        a[y0:y0 + n, x0:x0 + n, :3] = np.clip(region, 0, 255)
        a[y0:y0 + n, x0:x0 + n, 3] = 255
    return Image.fromarray(a.astype(np.uint8), "RGBA")


def main():
    data = json.load(open(os.path.join(BACKUP, "godzilla_minus_zero.geo.json")))
    count, names = build(data)
    with open(GEO, "w") as f:
        json.dump(data, f, indent=1)
        f.write("\n")
    for fname, mode in ((SKIN, "skin"), (DEAD, "dead"), (GLOW, "glow")):
        img = Image.open(os.path.join(BACKUP, fname)).convert("RGBA")
        paint_swatches(img, mode).save(os.path.join(TEX, fname))
    print("%d cubes on %d plate bones: %s" % (count, len(names), " ".join(names)))


if __name__ == "__main__":
    main()
