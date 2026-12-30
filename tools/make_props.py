"""Builds the GeckoLib models and textures of the mod's own props:

  * the searchlight: a WWII-style drum searchlight on a yoke, on a turntable with a seat for its operator;
    bone "turret" turns with the operator, bone "lamp" tilts up and down (client/render/SearchlightRenderer),
  * the nuclear bomb: a stubby, finned bomb in olive drab, built nose-down (it falls nose first),
  * the Shinsei Maru: the film's small wooden minesweeper (a converted fishing boat), built at half size (the
    renderer doubles it): a dark weathered hull with a high raked bow, a rust-red drum on her open foredeck, a narrow
    boxy wheelhouse (the helm inside, behind its forward windows) under a railed roof platform, a thin mast and a
    separate sooty exhaust pipe, a low aft working area with the machine gun on a raised platform pointing aft (bones
    "gun" turns, "gun_barrel" tilts), a curved lifting arm on her port quarter and the naval mines she carries low on
    her starboard quarter ("mine1".."mine3" show the mines aboard; client/render/ShinseiMaruRenderer).

    python3 tools/make_props.py
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import noise  # noqa: E402  (worley noise for the metal's wear)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "godzillaminusone")
TEXELS = 4


def box(cx, cy, cz, sx, sy, sz, kind, rot=None, pivot=None):
    c = {"origin": [cx - sx / 2, cy - sy / 2, cz - sz / 2], "size": [sx, sy, sz], "kind": kind}
    if rot:
        c["rotation"] = list(rot)
        c["pivot"] = list(pivot if pivot else (cx, cy, cz))
    return c


def octagon(cx, cy, cz, d, length, kind, axis="z"):
    """A round-ish prism of diameter d along the given axis (a stepped circle: two crossed slabs and a square)."""
    shapes = ((d, d * 0.6), (d * 0.6, d), (d * 0.86, d * 0.86))
    if axis == "z":
        return [box(cx, cy, cz, a, b, length, kind) for a, b in shapes]
    return [box(cx, cy, cz, a, length, b, kind) for a, b in shapes]


def pack(bones, size):
    items = []
    for bone in bones.values():
        for c in bone["cubes"]:
            sx, sy, sz = (max(1, math.ceil(v)) for v in c["size"])
            items.append((sy + sz, 2 * (sx + sz), c))
    items.sort(key=lambda it: (-it[0], -it[1]))
    x = y = shelf = 0
    for hgt, wid, c in items:
        if x + wid > size:
            x, y, shelf = 0, y + shelf, 0
        if y + hgt > size:
            raise SystemExit("texture sheet full")
        c["uv"] = [x, y]
        x += wid
        shelf = max(shelf, hgt)


def paint(bones, size, palette, glow_kinds, seed, texels=TEXELS, planks=None, weather=None):
    """Each cube's UV net in its kind's colour, worn; kinds in {@code planks} get plank seams: "h" across the
    texture's rows (strakes along a hull's side), "v" down its columns (deck boards along the top face); kinds in
    {@code weather} ({kind: amount}) are weathered: rust runs streaking down them, blotches of rust and grime, and
    paint flaking off in patches."""
    TEXELS = texels  # noqa: N806
    planks = planks or {}
    weather = weather or {}
    rng = np.random.default_rng(seed)
    n = size * TEXELS
    f1, f2 = noise.worley(n, 9, rng)
    wear = 0.9 + 0.12 * np.clip(1 - f1 / 6, 0, 1) - 0.1 * np.clip(1 - (f2 - f1) / 1.5, 0, 1) ** 2
    img = np.zeros((n, n, 4))
    glow = np.zeros((n, n, 4))
    for bone in bones.values():
        for c in bone["cubes"]:
            u, v = c["uv"]
            sx, sy, sz = (max(1, math.ceil(q)) for q in c["size"])
            w, h = 2 * (sx + sz) * TEXELS, (sy + sz) * TEXELS
            region = np.empty((h, w, 3))
            region[:] = palette[c["kind"]]
            region *= wear[v * TEXELS:v * TEXELS + h, u * TEXELS:u * TEXELS + w, None]
            region *= (0.95 + 0.1 * rng.random((h, w)))[..., None]
            if c["kind"] == "band":
                region[:] = palette["band"]
            direction = planks.get(c["kind"])
            if direction:
                step = 3 * TEXELS
                axis = 0 if direction == "h" else 1
                count = region.shape[axis]
                idx = np.arange(count)
                tint = 0.85 + 0.3 * rng.random(count // step + 2)[idx // step]   # each plank a little different
                seam = np.where(idx % step == 0, 0.55, 1.0)
                shade = tint * seam
                region *= shade[:, None, None] if axis == 0 else shade[None, :, None]
            amount = weather.get(c["kind"])
            if amount:
                region = weathered(region, amount, rng)
            img[v * TEXELS:v * TEXELS + h, u * TEXELS:u * TEXELS + w, :3] = np.clip(region, 0, 255)
            img[v * TEXELS:v * TEXELS + h, u * TEXELS:u * TEXELS + w, 3] = 255
            if c["kind"] in glow_kinds:
                glow[v * TEXELS:v * TEXELS + h, u * TEXELS:u * TEXELS + w] = list(glow_kinds[c["kind"]]) + [255]
    return img, glow


RUST = np.array([118.0, 58.0, 30.0])
RUST_DARK = np.array([62.0, 34.0, 22.0])
GRIME = np.array([34.0, 30.0, 26.0])
PRIMER = np.array([138.0, 70.0, 48.0])


def weathered(region, amount, rng):
    """Rust weeping down in streaks (from the top of the texture net: down the sides of a box), blotches of rust and
    grime, and patches where the paint has flaked off to the red primer under it."""
    h, w = region.shape[:2]
    out = region.copy()
    # streaks: a few columns, each running down a random length, fading as it goes, a little wavy
    streak = np.zeros((h, w))
    for _ in range(max(1, int(w * 0.1 * amount))):
        x = rng.integers(0, w)
        top = rng.integers(0, max(1, h // 2))
        length = rng.integers(max(2, h // 6), max(3, h))
        width = rng.integers(1, 3)
        ys = np.arange(top, min(h, top + length))
        fade = 1.0 - (ys - top) / max(1, length)
        for k, y in enumerate(ys):
            xx = min(w - 1, max(0, x + int(round(np.sin(k * 0.4) * 0.6))))
            streak[y, xx:xx + width] = np.maximum(streak[y, xx:xx + width], fade[k] * (0.6 + 0.4 * rng.random()))
    # blotches: smooth noise, thresholded
    blot = rng.random((max(2, h // 4 + 2), max(2, w // 4 + 2)))
    blot = np.kron(blot, np.ones((4, 4)))[:h, :w]
    rust = np.clip((blot - (1.0 - 0.22 * amount)) * 2.5, 0.0, 1.0)
    flake = (rng.random((h, w)) < 0.04 * amount) | (np.kron(rng.random((max(2, h // 3 + 2), max(2, w // 3 + 2))), np.ones((3, 3)))[:h, :w] > 1.0 - 0.08 * amount)
    mix = np.clip(streak * 0.85 * amount + rust * 0.7, 0.0, 1.0)[..., None]
    colour = RUST * (1 - streak[..., None] * 0.5) + RUST_DARK * streak[..., None] * 0.5
    out = out * (1 - mix) + colour * mix
    out[flake] = PRIMER * (0.8 + 0.3 * rng.random((int(flake.sum()), 1)))
    grime = np.clip(rng.random((h, w)) * 0.25 * amount, 0, 1)[..., None]
    return out * (1 - grime) + GRIME * grime


def write(name, bones, size, palette, glow_kinds=None, seed=1, texels=TEXELS, planks=None, bounds=4, weather=None, styles=None):
    """styles (kind -> how it's painted, see paint_boat) paints the texture face by face instead of with paint()."""
    pack(bones, size)
    if styles is not None:
        img, glow = paint_boat(bones, size, palette, seed, texels, styles), None
    else:
        img, glow = paint(bones, size, palette, glow_kinds or {}, seed, texels, planks, weather)
    tex = os.path.join(ASSETS, "textures", "entity")
    Image.fromarray(img.astype(np.uint8), "RGBA").save(os.path.join(tex, name + ".png"))
    if glow_kinds:
        Image.fromarray(glow.astype(np.uint8), "RGBA").save(os.path.join(tex, name + "_glow.png"))
    out = []
    for bname, b in bones.items():
        entry = {"name": bname, "pivot": b["pivot"]}
        if b.get("parent"):
            entry["parent"] = b["parent"]
        cubes = []
        for c in b["cubes"]:
            cube = {"origin": [round(q, 3) for q in c["origin"]], "size": [round(q, 3) for q in c["size"]],
                    "uv": face_uvs(c) if styles is not None else c["uv"]}
            for k in ("rotation", "pivot"):
                if k in c:
                    cube[k] = [round(q, 3) for q in c[k]]
            cubes.append(cube)
        if cubes:
            entry["cubes"] = cubes
        out.append(entry)
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + name, "texture_width": size, "texture_height": size,
                        "visible_bounds_width": bounds, "visible_bounds_height": bounds, "visible_bounds_offset": [0, 1.5, 0]},
        "bones": out}]}
    with open(os.path.join(ASSETS, "geo", "entity", name + ".geo.json"), "w") as f:
        json.dump(geo, f, indent=1)
        f.write("\n")
    print("wrote", name, sum(len(b["cubes"]) for b in bones.values()), "cubes")


# ---------------------------------------------------------------- the Shinsei Maru's weathered paint

RUST_DARK2 = np.array([70.0, 36.0, 22.0])
RUST_MID = np.array([122.0, 62.0, 32.0])
RUST_LIGHT = np.array([160.0, 92.0, 50.0])
BARE = np.array([104.0, 102.0, 98.0])
ALGAE = np.array([58.0, 66.0, 40.0])


def smooth_noise(h, w, cell, rng, octaves=2):
    """Value noise in [0, 1]: random values on a coarse grid, bilinearly blended, a finer octave on top."""
    out = np.zeros((h, w))
    amp, total = 1.0, 0.0
    for o in range(octaves):
        c = max(1.0, cell / (2 ** o))
        gh, gw = int(h / c) + 2, int(w / c) + 2
        grid = rng.random((gh, gw))
        ys, xs = np.arange(h) / c, np.arange(w) / c
        y0, x0 = np.floor(ys).astype(int), np.floor(xs).astype(int)
        fy, fx = (ys - y0)[:, None], (xs - x0)[None, :]
        fy, fx = fy * fy * (3 - 2 * fy), fx * fx * (3 - 2 * fx)
        a = grid[y0][:, x0]
        b = grid[y0][:, x0 + 1]
        cc = grid[y0 + 1][:, x0]
        d = grid[y0 + 1][:, x0 + 1]
        out += amp * ((a * (1 - fx) + b * fx) * (1 - fy) + (cc * (1 - fx) + d * fx) * fy)
        total += amp
        amp *= 0.5
    return out / total


def face_uvs(c):
    """A cube's UV as each face's own rectangle on its box net, as pack() laid it out and paint_boat() painted it (the
    box's sizes rounded up). (Box UV would do the same for whole-pixel sizes, but rounds a fractional size down: a
    thin rail, a plank set at an angle, would take its colour from a corner of its net left unpainted, and vanish.)"""
    u, v = c["uv"]
    w, h, d = (max(1, math.ceil(q)) for q in c["size"])
    rect = {"up": (u + d, v, w, d), "down": (u + d + w, v + d, w, -d), "east": (u, v + d, d, h),
            "north": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}
    return {name: {"uv": [x, y], "uv_size": [fw, fh]} for name, (x, y, fw, fh) in rect.items()}


def faces(sx, sy, sz):
    """The faces of a box's UV net (Bedrock box UV, in texels): (name, x, y, width, height). Sides run top to bottom."""
    return [("top", sz, 0, sx, sz), ("bottom", sz + sx, 0, sx, sz),
            ("side", 0, sz, sz, sy), ("side", sz, sz, sx, sy), ("side", sz + sx, sz, sz, sy), ("side", 2 * sz + sx, sz, sx, sy)]


def rusty_side(face, base, amount, t, rng, primer=True, algae=0.0):
    """A painted side, weathered: grime darkening towards the bottom, rust running down from the top edge in streaks
    (darker, browner as they go), rust blooms with dark cores, flakes of paint gone to the primer (or bare metal) with
    a dark rim, and the edges worn pale."""
    h, w = face.shape[:2]
    if h == 0 or w == 0:
        return face
    out = face.copy()
    down = (np.arange(h) / max(1, h - 1))[:, None]
    if min(h, w) <= 2 * t:
        # a thin rail or rung: just rusty, here and there (flakes and worn edges would stripe it)
        n = smooth_noise(h, w, 2.0 * t, rng)
        m = (np.clip((n - (1.0 - 0.45 * amount)) / 0.2, 0, 1) * 0.8)[..., None]
        return out * (1 - m) + RUST_MID * m
    out *= (1.0 - 0.22 * amount * down ** 1.5)[..., None]
    # streaks: from points along the top, running down, wavering, fading; a few long ones, more short ones
    for _ in range(int(w * 0.09 * amount * t) + (1 if rng.random() < amount else 0)):
        x = rng.integers(0, w)
        length = int(h * rng.uniform(0.25, 1.0))
        width = rng.integers(1, max(2, t + 1))
        strength = rng.uniform(0.35, 0.8) * amount
        for k in range(length):
            xx = int(np.clip(x + round(np.sin(k * 0.35 + x) * 0.7), 0, w - 1))
            f = (1.0 - k / max(1, length)) ** 0.8 * strength
            col = RUST_MID * (1 - k / max(1, length)) + RUST_DARK2 * (k / max(1, length))
            out[k, xx:xx + width] = out[k, xx:xx + width] * (1 - f) + col * f
    # rust blooms: noise above a threshold, dark at the heart, orange round it
    n = smooth_noise(h, w, 4.0 * t, rng)
    bloom = np.clip((n - (1.0 - 0.34 * amount)) / 0.12, 0, 1)
    heart = np.clip((n - (1.0 - 0.14 * amount)) / 0.06, 0, 1)
    rust_col = RUST_LIGHT * (1 - heart[..., None]) + RUST_DARK2 * heart[..., None]
    out = out * (1 - 0.85 * bloom[..., None]) + rust_col * (0.85 * bloom[..., None])
    # flakes: patches where the paint has gone, to the red primer or bare metal, rimmed dark
    f = smooth_noise(h, w, 3.0 * t, rng)
    flake = f > 1.0 - 0.1 * amount
    rim = np.zeros_like(flake)
    rim[1:, :] |= flake[:-1, :] & ~flake[1:, :]
    rim[:, 1:] |= flake[:, :-1] & ~flake[:, 1:]
    under = PRIMER if primer else BARE
    out[flake] = under * (0.85 + 0.25 * rng.random((int(flake.sum()), 1)))
    out[rim] *= 0.7
    # worn edges: the paint rubbed pale along the face's edges, here and there
    edge = np.zeros((h, w), bool)
    edge[0, :] = edge[-1, :] = True
    edge[:, 0] = edge[:, -1] = True
    worn = edge & (rng.random((h, w)) < 0.45 * amount)
    out[worn] = out[worn] * 0.6 + np.array([150.0, 146.0, 136.0]) * 0.4
    if algae > 0:
        band = (np.clip((down - 0.6) / 0.4, 0, 1) * algae * (0.6 + 0.4 * smooth_noise(h, w, 2.0 * t, rng)))[..., None]
        out = out * (1 - band) + ALGAE * band
    return out


def planked(face, base, t, rng, along_rows, stain=0.0):
    """Planks (3 model pixels wide) laid along the face's rows or columns: each its own shade, dark seams, wood grain
    running along it, a nail at each end of each length; oil and water stains on top."""
    h, w = face.shape[:2]
    if h == 0 or w == 0:
        return face
    step = 3 * t
    across = np.arange(h) if along_rows else np.arange(w)
    plank = across // step
    tint = 0.82 + 0.3 * rng.random(int(plank.max()) + 2)
    seam = (across % step == 0)
    grain_dir = (h, w)
    g = smooth_noise(h, w, 1.0, rng, octaves=1)
    # grain: noise stretched along the planks
    stretch = smooth_noise(*(grain_dir), 6.0 * t, rng)
    if along_rows:
        grain = 0.9 + 0.2 * (0.6 * stretch + 0.4 * np.repeat(g[:, :1], w, axis=1))
        shade = (tint[plank] * np.where(seam, 0.55, 1.0))[:, None]
    else:
        grain = 0.9 + 0.2 * (0.6 * stretch + 0.4 * np.repeat(g[:1, :], h, axis=0))
        shade = (tint[plank] * np.where(seam, 0.55, 1.0))[None, :]
    out = face * (shade * grain)[..., None]
    # plank ends with nails every ~16 model pixels along
    length = w if along_rows else h
    for p in range(int(plank.max()) + 1):
        offset = rng.integers(0, 16 * t)
        for end in range(offset, length, 16 * t):
            mid = p * step + step // 2
            if along_rows and mid < h:
                out[min(h - 1, p * step):min(h, (p + 1) * step), end:end + 1] *= 0.7
                out[mid, min(w - 1, end + t)] *= 0.45
            elif not along_rows and mid < w:
                out[end:end + 1, min(w - 1, p * step):min(w, (p + 1) * step)] *= 0.7
                out[min(h - 1, end + t), mid] *= 0.45
    if stain > 0:
        st = smooth_noise(h, w, 5.0 * t, rng)
        m = np.clip((st - (1.0 - 0.3 * stain)) / 0.15, 0, 1)[..., None]
        out = out * (1 - 0.45 * m)
    return out


def net_pattern(face, t, rng):
    """Netting: a mesh of knotted twine, dark gaps between."""
    h, w = face.shape[:2]
    out = face * 0.55
    yy, xx = np.mgrid[0:h, 0:w]
    mesh = ((xx + yy) % (2 * t) == 0) | ((xx - yy) % (2 * t) == 0)
    out[mesh] = face[mesh] * 1.15
    knots = ((xx + yy) % (2 * t) == 0) & ((xx - yy) % (2 * t) == 0)
    out[knots] = face[knots] * 1.35
    return out


def rope_pattern(face, t, rng):
    """Twisted rope: diagonal strands."""
    h, w = face.shape[:2]
    yy, xx = np.mgrid[0:h, 0:w]
    band = ((xx + yy) // max(1, t)) % 3
    return face * np.choose(band, [0.8, 1.05, 1.2])[..., None]


def tyre_pattern(face, t, rng):
    """An old tyre: worn rubber, tread grooves, scuffed paler."""
    h, w = face.shape[:2]
    yy, xx = np.mgrid[0:h, 0:w]
    tread = np.where((xx // max(1, t)) % 3 == 0, 0.7, 1.0)
    scuff = 1.0 + 0.5 * (smooth_noise(h, w, 3.0 * t, rng) > 0.72)
    return face * (tread * scuff)[..., None]


def window_pattern(face, t, rng):
    """Old glass: dark, a pale sky reflection across the top, a diagonal glint, grime in the bottom corners."""
    h, w = face.shape[:2]
    yy, xx = np.mgrid[0:h, 0:w]
    out = face.copy()
    sky = np.clip(1.0 - yy / max(1, h * 0.6), 0, 1)[..., None]
    out = out * (1 - 0.35 * sky) + np.array([120.0, 136.0, 150.0]) * 0.35 * sky
    glint = (np.abs((xx - yy) - w // 3) < max(1, t // 2)) & (yy < h // 2)
    out[glint] = out[glint] * 0.75 + 40
    grime = np.clip(yy / max(1, h - 1) - 0.6, 0, 1)[..., None] * 1.6
    return out * (1 - 0.5 * grime) + np.array([70.0, 62.0, 50.0]) * 0.5 * grime


def paint_boat(bones, size, palette, seed, texels, styles):
    """The Shinsei Maru's texture: each cube's faces painted for what they are (styles: kind -> how)."""
    rng = np.random.default_rng(seed)
    n = size * texels
    img = np.zeros((n, n, 4))
    t = texels
    for bone in bones.values():
        for c in bone["cubes"]:
            u, v = c["uv"]
            sx, sy, sz = (max(1, math.ceil(q)) * t for q in c["size"])
            kind = c["kind"]
            base = np.array(palette[kind], float)
            style = styles.get(kind, {})
            for name, fx, fy, fw, fh in faces(sx, sy, sz):
                if fw == 0 or fh == 0:
                    continue
                face = np.empty((fh, fw, 3))
                face[:] = base
                # paint is never one flat colour: a slow mottle and a fine grain
                face *= (0.9 + 0.2 * smooth_noise(fh, fw, 6.0 * t, rng))[..., None]
                face *= (0.95 + 0.1 * rng.random((fh, fw)))[..., None]
                how = style.get("how", "plain")
                amount = style.get("weather", 0.0)
                if how == "painted":
                    if name == "side":
                        face = rusty_side(face, base, amount, t, rng, primer=style.get("primer", True), algae=style.get("algae", 0.0))
                    elif name == "top":
                        face = rusty_side(face, base, amount * 0.6, t, rng, primer=style.get("primer", True))
                    else:
                        face *= 0.75
                elif how == "planks":
                    along_rows = style.get("rows", True) if name == "side" else style.get("top_rows", False)
                    face = planked(face, base, t, rng, along_rows, stain=style.get("stain", 0.0) if name == "top" else 0.0)
                    if amount and name == "side":
                        face = rusty_side(face, base, amount * 0.5, t, rng, primer=False)
                        grime = style.get("grime", 0.0)
                        if grime:
                            down = (np.arange(fh) / max(1, fh - 1))[:, None]
                            dirt = (grime * (0.4 + 0.6 * down) * smooth_noise(fh, fw, 3.0 * t, rng))[..., None]
                            face = face * (1 - dirt) + np.array([60.0, 54.0, 44.0]) * dirt
                elif how == "net":
                    face = net_pattern(face, t, rng)
                elif how == "rope":
                    face = rope_pattern(face, t, rng)
                elif how == "tyre":
                    face = tyre_pattern(face, t, rng)
                elif how == "window":
                    face = window_pattern(face, t, rng) if name == "side" else face * 0.8
                if name == "top" and style.get("top_light"):
                    face = face * style["top_light"]
                y0, x0 = v * t + fy, u * t + fx
                img[y0:y0 + fh, x0:x0 + fw, :3] = np.clip(face, 0, 255)
                img[y0:y0 + fh, x0:x0 + fw, 3] = 255
    return img


def searchlight():
    """About 2 blocks across and 2.5 tall; the lamp looks along -z."""
    base = {"pivot": [0, 0, 0], "cubes": []}
    base["cubes"] += octagon(0, 1.5, 0, 30, 3, "dark", axis="y")
    for x, z in ((12, 12), (-12, 12), (12, -12), (-12, -12)):
        base["cubes"].append(box(x, 0.75, z, 4, 1.5, 4, "dark"))
    turret = {"parent": "base", "pivot": [0, 3, 0], "cubes": []}
    turret["cubes"] += octagon(0, 4, 0, 24, 2, "metal", axis="y")
    for x in (13.5, -13.5):                                   # the yoke
        turret["cubes"].append(box(x, 14, 0, 3, 20, 6, "metal"))
        turret["cubes"].append(box(x, 5.5, 0, 5, 3, 9, "metal"))
    turret["cubes"].append(box(0, 5.5, 0, 25, 2, 5, "metal"))
    # the operator's seat, on the right of the lamp
    turret["cubes"].append(box(-21, 9, 4, 8, 1.5, 8, "seat"))
    turret["cubes"].append(box(-21, 6.5, 4, 2, 4, 2, "dark"))
    turret["cubes"].append(box(-21, 13, 7.8, 8, 7, 1.2, "seat"))
    turret["cubes"].append(box(-17, 5, 4, 8, 1.5, 3, "dark"))
    lamp = {"parent": "turret", "pivot": [0, 20, 0], "cubes": []}
    lamp["cubes"] += octagon(0, 20, 1, 24, 22, "metal")       # the drum
    lamp["cubes"] += octagon(0, 20, -10.8, 25, 2, "dark")     # front rim
    lamp["cubes"] += octagon(0, 20, -12.0, 21, 0.5, "lens")   # the glass, just proud of the rim
    lamp["cubes"] += octagon(0, 20, 12.8, 18, 2, "dark")      # rear cap
    lamp["cubes"].append(box(0, 20, 14.5, 6, 6, 2, "dark"))   # the arc lamp housing
    lamp["cubes"].append(box(0, 33, 3, 6, 4, 8, "dark"))      # vent on top
    lamp["cubes"].append(box(0, 36, 3, 8, 1, 10, "metal"))
    for x in (12.5, -12.5):
        lamp["cubes"].append(box(x, 20, 0, 1.5, 4, 4, "dark"))   # trunnions
    lamp["cubes"].append(box(-8, 14, 12, 1.5, 1.5, 8, "dark"))    # handle
    bones = {"base": base, "turret": turret, "lamp": lamp}
    palette = {"dark": (46, 50, 46), "metal": (96, 104, 92), "seat": (84, 62, 40), "lens": (236, 232, 206)}
    write("searchlight", bones, 256, palette, glow_kinds={"lens": (255, 250, 220)}, seed=3)


def nuclear_bomb():
    """About 3 blocks long, built nose down (the nose at the bottom, the tail fins at the top)."""
    body = {"pivot": [0, 0, 0], "cubes": []}
    body["cubes"] += octagon(0, 22, 0, 14, 30, "drab", axis="y")         # the casing
    body["cubes"] += octagon(0, 5.5, 0, 12, 3, "drab", axis="y")         # nose, tapering
    body["cubes"] += octagon(0, 3, 0, 9, 2, "drab", axis="y")
    body["cubes"] += octagon(0, 1.2, 0, 5, 1.6, "dark", axis="y")
    body["cubes"] += octagon(0, 16, 0, 14.6, 2, "band", axis="y")        # yellow band
    body["cubes"] += octagon(0, 38, 0, 10, 4, "drab", axis="y")          # tapering to the tail
    tail = {"parent": "body", "pivot": [0, 40, 0], "cubes": []}
    tail["cubes"].append(box(0, 46, 0, 16, 10, 16, "dark"))              # box tail
    tail["cubes"].append(box(0, 46, 0, 14, 10.2, 14, "void"))            # hollow look
    for rot in (0, 90):
        tail["cubes"].append(box(0, 44, 0, 20, 12, 1, "drab", rot=(0, rot + 45, 0), pivot=(0, 44, 0)))
    bones = {"body": body, "tail": tail}
    palette = {"drab": (82, 88, 58), "dark": (44, 46, 38), "band": (196, 168, 60), "void": (16, 16, 14)}
    write("nuclear_bomb", bones, 256, palette, seed=5)


# ---------------------------------------------------------------- the Shinsei Maru
# Designed in blocks at full size (x to port as the game draws it: GeckoLib mirrors x; y up, z aft: the bow is at -z),
# built at half size (8 model pixels to a block; the renderer draws it twice as big). ShinseiMaruEntity uses the same
# numbers for her helm, gun, stern, ladders and decks.
HALF = 8.0                       # (built at half size: the renderer draws her twice over)


def hb(x0, y0, z0, x1, y1, z1, kind, rot=None, pivot=None):
    """A box between two corners given in (full-size) blocks."""
    c = [(x0 + x1) / 2 * HALF, (y0 + y1) / 2 * HALF, (z0 + z1) / 2 * HALF]
    size = [abs(x1 - x0) * HALF, abs(y1 - y0) * HALF, abs(z1 - z0) * HALF]
    return box(*c, *size, kind, rot=rot, pivot=[q * HALF for q in pivot] if pivot else None)


def line(a, b, thick, kind):
    """A rope or wire from a to b (full-size blocks, the model's axes) in a fore-and-aft plane (x the same at both ends)."""
    (x, y0, z0), (_, y1, z1) = a, b
    length = math.hypot(y1 - y0, z1 - z0)
    angle = math.degrees(math.atan2(z1 - z0, y1 - y0))      # from straight up, towards +z
    cy, cz = (y0 + y1) / 2, (z0 + z1) / 2
    return hb(x - thick / 2, cy - length / 2, cz - thick / 2, x + thick / 2, cy + length / 2, cz + thick / 2, kind,
              rot=(-angle, 0, 0), pivot=(x, cy, cz))


def athwart(a, b, thick, kind):
    """A rope or wire from a to b (full-size blocks) across her (z the same at both ends): a shroud."""
    (x0, y0, z), (x1, y1, _) = a, b
    length = math.hypot(x1 - x0, y1 - y0)
    angle = math.degrees(math.atan2(x1 - x0, y1 - y0))      # from straight up, towards +x
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    return hb(cx - thick / 2, cy - length / 2, z - thick / 2, cx + thick / 2, cy + length / 2, z + thick / 2, kind,
              rot=(0, 0, angle), pivot=(cx, cy, z))


# ---------------------------------------------------------------- the Shinsei Maru, after the film
# Measured as she was described from the film: d from the tip of her bow towards her stern, s to starboard, y up from
# her keel (blocks, as players see her). The model's axes: her bow towards -z, her port side +x.
LENGTH = 15.4
MID = LENGTH / 2                 # her middle: where she stands (ShinseiMaruEntity's position)
WATER = 0.7                      # the waterline above her keel (ShinseiMaruEntity.DRAFT)
FORE_DECK = 1.3                  # her open foredeck
MAIN_DECK = 1.15                 # beside and in her wheelhouse (ShinseiMaruEntity.DECK)
AFT_DECK = 1.1                   # her aft working area
GUN_DECK = 1.5                   # the raised platform the gun stands on
STERN_DECK = 0.95                # her low stern, open to the water
CABIN_FORE, CABIN_AFT = 3.8, 8.8   # the wheelhouse and cabin
CABIN_HALF = 1.125
CABIN_TOP = 3.0                  # under the roof
ROOF = 3.15                      # the roof's top: its observation platform
PLATFORM = (10.4, 12.6)          # the raised gun platform, fore and aft
GUN_D, GUN_Y = 11.75, 2.7        # where the gun turns, on its barrel's axis (ShinseiMaruEntity.GUN_PIVOT)
BARREL = 1.56                    # pivot to muzzle
HELM_D = 4.5                     # where the helmsman stands, close behind the forward windows (ShinseiMaruEntity.HELM)
GUNNER_D = 10.75                 # where the gunner stands, behind the gun (ShinseiMaruEntity.GUNNER)
MAST_D, MAST_TOP = 8.0, 6.4
EXHAUST = (9.15, 0.75, 4.45)     # the exhaust pipe's mouth (d, s, y): ShinseiMaruEntity.EXHAUST
ARM_D, ARM_S = 14.65, -1.0       # the stern's lifting arm (on her port quarter)
MINES_AT = ((13.1, 0.78), (13.95, 0.78), (14.8, 0.78))   # the mines she carries, low on her stern deck to starboard
LADDER_D = 9.45                  # the boarding ladders, port and starboard (ShinseiMaruEntity.LADDER)
ROOF_LADDER_S = -0.45            # the ladder up the back of the cabin, port of its middle (ShinseiMaruEntity.ROOF_LADDER)


def sheer(d):
    """The top of her hull: high at the bow, sweeping down to amidships, almost level aft to her stern."""
    return float(np.interp(d, [0.0, 0.5, 1.0, 2.0, 3.0, 4.0, 6.0, 8.0, 11.0, 15.4],
                           [2.0, 1.88, 1.79, 1.68, 1.62, 1.58, 1.53, 1.5, 1.47, 1.45]))


def half_beam(d):
    """Her half-width at the top of her hull: a narrow pointed nose, rounded shoulders by the front of her cabin, most
    of her width through her working middle, drawn in a little to a short, broad, square stern (3.2 at her widest)."""
    return float(np.interp(d, [0.0, 0.3, 0.7, 1.2, 1.8, 2.5, 3.2, 3.9, 4.8, 5.8, 11.0, 12.0, 13.0, 14.0, 15.0, 15.4],
                           [0.06, 0.3, 0.58, 0.86, 1.1, 1.3, 1.44, 1.53, 1.58, 1.6, 1.6, 1.57, 1.5, 1.41, 1.32, 1.28]))


# her stem, raked: its top projects well ahead of where it meets the water (d at each height)
STEM = [(0.0, 2.0), (0.17, 1.68), (0.37, 1.34), (0.57, 1.0), (0.78, 0.7), (1.05, 0.38), (1.45, 0.14), (2.0, 0.03), (2.6, 0.0)]


def keel(d):
    """The bottom of her hull: up her stem at the bow, flat amidships, rising a little under her stern."""
    if d < STEM[-1][0]:
        return float(np.interp(d, [p[0] for p in STEM], [p[1] for p in STEM]))
    return float(np.interp(d, [13.6, 15.4], [0.0, 0.28]))


def flare(u):
    """Her section: the half-width at a fraction u of the way up her side, keel (0) to rim (1), as a share of her
    half-beam: tucked in towards her keel, flaring out a little above the water."""
    return 1.0 - 0.8 * (1.0 - u) ** 2.4


def width_at(d, y):
    """Her half-width at height y, slice d (outside her planking)."""
    b, t = keel(d), sheer(d)
    u = min(1.0, max(0.0, (y - b) / max(1e-6, t - b)))
    return half_beam(d) * flare(u)


def deck_at(d):
    """Her deck's height at d (None: none there, her stem)."""
    if d < 0.7:
        return None
    if d < CABIN_FORE:
        return FORE_DECK
    if d < CABIN_AFT:
        return MAIN_DECK
    if d < 12.6:
        return AFT_DECK
    return STERN_DECK


def G(d, s, y):
    """The model's point (blocks) for (d, s, y): her bow at -z, port at +x."""
    return (-s, y, d - MID)


def H(d0, d1, s0, s1, y0, y1, kind, rot=None, pivot=None):
    """A box over d0..d1 (from her bow), s0..s1 (to starboard), y0..y1 (up from her keel); pivot as (d, s, y)."""
    return hb(-s0, y0, d0 - MID, -s1, y1, d1 - MID, kind, rot=rot, pivot=G(*pivot) if pivot else None)


def strake(d0, d1, side, a, b, kind, deep=0.045, proud=0.0):
    """One plank of her side over d0..d1: from (half-width, height) a up to b, on her port (+1) or starboard (-1)
    side: tilted out as her side flares, in as it tucks under. It goes deep into her (blocks) from the line of her
    side: far enough to close on the planks fore and aft of it, wherever she narrows."""
    (wa, ya), (wb, yb) = a, b
    length = math.hypot(wb - wa, yb - ya)
    theta = math.degrees(math.atan2(wb - wa, yb - ya))
    x, y, z = side * (wa + wb) / 2, (ya + yb) / 2, (d0 + d1) / 2 - MID
    out, back = side * (0.045 + proud), -side * deep
    return hb(x + min(out, back), y - length / 2 - 0.035, d0 - MID - 0.02, x + max(out, back), y + length / 2 + 0.035, d1 - MID + 0.02,
              kind, rot=(0, 0, side * theta), pivot=(x, y, z))


def glyphs():
    """The strokes of her name, 新生丸, in a cell 1 wide by 1 high each (x along her from bow to stern, y up)."""
    shin = [(0.1, 0.85, 0.4, 0.9), (0.24, 0.6, 0.28, 0.95), (0.05, 0.55, 0.45, 0.6), (0.24, 0.05, 0.28, 0.55),
            (0.05, 0.35, 0.45, 0.4), (0.55, 0.65, 0.95, 0.7), (0.6, 0.05, 0.65, 0.95), (0.82, 0.05, 0.87, 0.65),
            (0.55, 0.9, 0.9, 0.95)]
    sei = [(0.1, 0.65, 0.9, 0.7), (0.15, 0.38, 0.85, 0.43), (0.05, 0.05, 0.95, 0.1), (0.47, 0.05, 0.53, 0.95),
           (0.2, 0.7, 0.26, 0.9)]
    maru = [(0.05, 0.7, 0.8, 0.75), (0.75, 0.15, 0.8, 0.75), (0.4, 0.1, 0.45, 0.95), (0.75, 0.15, 0.95, 0.2),
            (0.55, 0.35, 0.6, 0.5)]
    return [shin, sei, maru]


def ring(d, y, r, wide, high, kind, n, s=0.0):
    """A ring flat on her at (d, s), its band wide across and centred at height y, of n straight pieces."""
    out = []
    for k in range(n):
        t = k * 2 * math.pi / n
        x, z = -s + r * math.sin(t), d - MID + r * math.cos(t)
        half = r * math.tan(math.pi / n) + 0.002
        out.append(hb(x - half, y - high / 2, z - wide / 2, x + half, y + high / 2, z + wide / 2, kind,
                      rot=(0, math.degrees(t), 0), pivot=(x, y, z)))
    return out


def locker(d, s, y, wd, ws, h, kind):
    """A strapped, lidded box standing on height y, centred at (d, s): wd fore and aft, ws across."""
    out = [H(d - wd / 2, d + wd / 2, s - ws / 2, s + ws / 2, y, y + h, kind),
           H(d - wd / 2 - 0.012, d + wd / 2 + 0.012, s - ws / 2 - 0.012, s + ws / 2 + 0.012, y + h - 0.02, y + h + 0.014, "metal"),
           H(d - wd / 2 - 0.006, d + wd / 2 + 0.006, s - ws / 2 - 0.006, s + ws / 2 + 0.006, y + h + 0.014, y + h + 0.04, kind)]
    for k in (-0.32, 0.32):         # straps, and a clasp on each
        if ws >= wd:
            out.append(H(d - wd / 2 - 0.018, d + wd / 2 + 0.018, s + k * ws - 0.02, s + k * ws + 0.02, y, y + h + 0.048, "metal"))
            out.append(H(d - wd / 2 - 0.032, d - wd / 2, s + k * ws - 0.03, s + k * ws + 0.03, y + h * 0.7, y + h * 0.94, "brass"))
        else:
            out.append(H(d + k * wd - 0.02, d + k * wd + 0.02, s - ws / 2 - 0.018, s + ws / 2 + 0.018, y, y + h + 0.048, "metal"))
            out.append(H(d + k * wd - 0.03, d + k * wd + 0.03, s - ws / 2 - 0.032, s - ws / 2, y + h * 0.7, y + h * 0.94, "brass"))
    out.append(H(d - 0.05, d + 0.05, s - 0.05, s + 0.05, y + h + 0.03, y + h + 0.06, "metal"))
    return out


def gun_station():
    """Her stern gun's station, after the owner's deck study (the gunner stands: no seat): the platform bound in iron
    and bolted, the ring the mount turns on, a braced pedestal, rails either side, ammunition boxes clear of where the
    gunner walks round the gun, a life preserver, rope and cleats."""
    out = []
    p0, p1 = PLATFORM
    tones = ("deck", "wood_worn", "deck", "wood_pale")
    for i in range(8):                                                      # weathered boards, across the platform
        a = p0 + (p1 - p0) * i / 8
        out.append(H(a + 0.006, a + (p1 - p0) / 8 - 0.006, -0.95, 0.95, GUN_DECK - 0.01, GUN_DECK + 0.012, tones[i * 3 % 4]))
    for sgn in (1, -1):                                                     # iron edging, bolted down
        out.append(H(p0 - 0.02, p1 + 0.03, sgn * 0.945, sgn * 1.03, GUN_DECK - 0.03, GUN_DECK + 0.03, "metal"))
        for i in range(8):
            d = p0 + 0.13 + i * 0.277
            out.append(H(d - 0.014, d + 0.014, sgn * 0.974, sgn * 1.002, GUN_DECK + 0.03, GUN_DECK + 0.044, "bolt"))
        for d in (p0 + 0.12, (p0 + p1) / 2, p1 - 0.12):                     # the rails' posts and their brackets
            out.append(H(d - 0.022, d + 0.022, sgn * 0.966, sgn * 1.01, GUN_DECK + 0.02, GUN_DECK + 0.46, "metal"))
            out.append(H(d - 0.045, d + 0.045, sgn * 0.95, sgn * 1.026, GUN_DECK + 0.028, GUN_DECK + 0.055, "bolt"))
        out.append(H(p0 + 0.09, p1 - 0.09, sgn * 0.97, sgn * 1.006, GUN_DECK + 0.24, GUN_DECK + 0.27, "bolt"))
        out.append(H(p0 + 0.07, p1 - 0.07, sgn * 0.96, sgn * 1.016, GUN_DECK + 0.45, GUN_DECK + 0.49, "wood_pale"))
    # the ring the mount turns on (its upper half turns with the gun), and the pedestal, in steps, braced and plated
    out += ring(GUN_D, GUN_DECK + 0.035, 0.46, 0.05, 0.06, "metal", 16)
    for y0, y1, w, kind in ((0.0, 0.07, 0.46, "metal"), (0.07, 0.11, 0.35, "gun"), (0.11, 0.27, 0.27, "metal"), (0.27, 0.31, 0.31, "bolt"),
                            (0.31, 0.64, 0.2, "gun"), (0.64, 0.68, 0.25, "metal"), (0.68, 0.95, 0.18, "gun"), (0.95, 1.0, 0.28, "bolt")):
        out.append(H(GUN_D - w / 2, GUN_D + w / 2, -w / 2, w / 2, GUN_DECK + y0, GUN_DECK + y1, kind))
    for sgn in (1, -1):
        for a in (45, 135):                                                 # four braces, foot to column
            x, z = 0.2 * math.sin(math.radians(a)) * sgn, 0.2 * math.cos(math.radians(a))
            out.append(hb(-0.025, GUN_DECK + 0.05, GUN_D - MID + 0.09, 0.025, GUN_DECK + 0.42, GUN_D - MID + 0.13, "metal",
                          rot=(14, sgn * a, 0), pivot=(0.0, GUN_DECK + 0.4, GUN_D - MID)))
            out.append(H(GUN_D + z - 0.02, GUN_D + z + 0.02, x - 0.02, x + 0.02, GUN_DECK + 0.07, GUN_DECK + 0.09, "bolt"))
    # ammunition, on the aft deck either side of the step, and stores on the stern
    out += locker(10.17, 0.8, AFT_DECK - 0.01, 0.34, 0.56, 0.3, "drab")
    out += locker(10.17, -0.8, AFT_DECK - 0.01, 0.34, 0.56, 0.26, "drab")
    out += locker(13.0, -0.62, STERN_DECK - 0.01, 0.42, 0.5, 0.34, "box")
    # rope, coiled by her port quarter: three turns, one on another
    for k, r in enumerate((0.24, 0.19, 0.14)):
        out += ring(14.12, STERN_DECK + 0.02 + 0.035 * k, r, 0.055, 0.05, "rope", 10, s=-0.62)
    # a life preserver lashed outside the starboard rail
    t, y, d = 0.265, GUN_DECK + 0.3, 11.0
    for k in range(12):
        a = k * math.pi / 6
        y1, z1 = y + t * math.sin(a), d - MID + t * math.cos(a)
        out.append(hb(-1.075, y1 - 0.075, z1 - 0.05, -0.995, y1 + 0.075, z1 + 0.05, "buoy_white" if k % 3 == 0 else "buoy", rot=(math.degrees(a), 0, 0),
                      pivot=(-1.035, y1, z1)))
    for sgn in (1, -1):
        out.append(H(d + sgn * t - 0.025, d + sgn * t + 0.025, 0.985, 1.085, y - 0.025, y + 0.025, "rope"))
    # mooring cleats on her rims: bow, amidships and quarter
    for d in (3.3, 9.95, 13.6):
        for sgn in (1, -1):
            s, y = sgn * (half_beam(d) - 0.03), sheer(d) + 0.07
            out.append(H(d - 0.1, d + 0.1, s - 0.03, s + 0.03, y, y + 0.03, "metal"))
            out.append(H(d - 0.04, d + 0.04, s - 0.022, s + 0.022, y + 0.02, y + 0.09, "metal"))
            out.append(H(d - 0.15, d + 0.15, s - 0.025, s + 0.025, y + 0.08, y + 0.11, "bolt"))
    return out


def shinsei_maru():
    """The Shinsei Maru, after the film: a small wooden minesweeper (a converted fishing boat), 15.4 blocks long and
    3.2 across. A high, raked, pointed bow over an open foredeck with a rust-red winch drum; a narrow boxy wheelhouse
    and cabin, side passages either side of it, a row of windows forward under a shallow roof overhang, the roof a
    railed observation platform with a lamp; a single thin mast with a crosspiece and rigging, a separate sooty exhaust
    pipe; behind the cabin a low, open aft working area, a raised platform with the slim pedestal-mounted machine gun
    (bones "gun" turns, "gun_barrel" tilts), the stern lower still and open to the water, a curved lifting arm on her
    port quarter, the naval mines she carries low on her starboard quarter (bones "mine1".."mine3"). Her hull: dark,
    weather-beaten timber in planks that sweep up to the bow, flaring out above the water and tucking in below it, a
    darker damp band at the waterline, her name faded near the bow."""
    rng = np.random.default_rng(23)
    boat = {"pivot": [0, 0, 0], "cubes": []}
    c = boat["cubes"]
    # ---- her hull, slice by slice: planks flaring and tucking round each section, the keel under, the rim on top
    cuts = list(np.round(np.arange(0.0, 4.0, 0.2), 3)) + list(np.arange(4.0, 12.0, 0.5)) + list(np.round(np.arange(12.0, 15.4, 0.34), 3)) + [LENGTH]
    us = [0.0, 0.22, 0.45, 0.72, 1.0]
    mids = [(d0 + d1) / 2 for d0, d1 in zip(cuts[:-1], cuts[1:])]
    for n, (d0, d1) in enumerate(zip(cuts[:-1], cuts[1:])):
        dm = (d0 + d1) / 2
        b, t, w = keel(dm), sheer(dm), half_beam(dm)
        if w < 0.12 or t - b < 0.1:
            continue
        pts = [(w * flare(u), b + u * (t - b)) for u in us]
        # (every other slice a hair proud of its neighbours: where she's straight, their faces would flicker)
        proud = 0.004 * (n % 2)
        beside = [m for m in mids[max(0, n - 1):n + 2] if m != dm]
        for side in (1, -1):
            for i in range(4):
                (wa, ya), (wb, yb) = pts[i], pts[i + 1]
                kind = "hull_low" if yb <= WATER - 0.04 else "hull_wet" if ya < WATER + 0.08 else "hull"
                step = max(abs(width_at(m, y) - width_at(dm, y)) for m in beside for y in (ya, yb))
                c.append(strake(d0, d1, side, pts[i], pts[i + 1], kind, deep=min(0.3, max(0.06, step + 0.05)), proud=proud))
            # the rim: a narrow, worn edge along the top of her side
            step = max(abs(half_beam(m) - w) for m in beside)
            c.append(H(d0 - 0.01, d1 + 0.01, side * max(0.0, w - 0.1 - step), side * (w + 0.04 + proud), t - 0.01, t + 0.08 + proud, "rim"))
        c.append(H(d0 - 0.01, d1 + 0.01, -(w * flare(0.0) + 0.05 + proud), w * flare(0.0) + 0.05 + proud, b - 0.06 - proud, b + 0.08, "keel"))
        # a frame across her inside each slice that steps out from the next, planked up to her deck: it shows only as the
        # end grain of the planks, where the bare step between them let the sea through
        top_ = (deck_at(dm) or t) - 0.03
        for m in beside:
            if width_at(m, (b + t) / 2) > width_at(dm, (b + t) / 2) - 0.004 and keel(m) < b + 0.004:
                continue
            at = d0 + 0.012 if m < dm else d1 - 0.042
            ys = np.linspace(b - 0.02, top_, 8)
            for ya, yb in zip(ys[:-1], ys[1:]):
                half = width_at(dm, ya)
                kind = "hull_low" if yb <= WATER - 0.04 else "hull_wet" if ya < WATER + 0.08 else "hull"
                c.append(H(at, at + 0.03, -half, half, ya, yb + 0.004, kind))
        # her deck, trimmed to her sides
        dy = deck_at(dm)
        if dy is not None and dy > b + 0.05:
            # (down to the deck beside it, where that's lower: no gap under the step)
            under = max(b, min([dy] + [deck_at(m) for m in beside if deck_at(m) is not None]) - 0.1)
            half = width_at(dm, under) - 0.02
            if half > 0.08:
                c.append(H(d0 - 0.005, d1 + 0.005, -half, half, under, dy + proud / 4, "deck"))
    # her stem: a stout post up her raked bow, from her keel to the tip, capped where the planks close on it
    for (da, ya), (db, yb) in zip(STEM[:-1], STEM[1:]):
        length = math.hypot(db - da, yb - ya)
        angle = math.degrees(math.atan2(ya - yb, db - da))      # (rising towards the bow, at -z)
        dmid, ymid = (da + db) / 2, (ya + yb) / 2
        c.append(H(dmid - length / 2 - 0.02, dmid + length / 2 + 0.02, -0.08, 0.08, ymid - 0.08, ymid + 0.08, "hull",
                   rot=(-angle, 0, 0), pivot=(dmid, 0.0, ymid)))
    c.append(H(-0.02, 0.22, -0.1, 0.1, 1.94, 2.06, "rim"))
    # the breasthook: her bow closed over between the rims, ahead of the foredeck (no planking seen from inside)
    for d0, d1 in zip(np.arange(0.06, 0.9, 0.12), np.arange(0.18, 1.02, 0.12)):
        dm = (d0 + d1) / 2
        c.append(H(d0, d1 + 0.01, -(half_beam(dm) - 0.02), half_beam(dm) - 0.02, sheer(dm) - 0.07, sheer(dm) + 0.02, "deck"))
    # her transom: square across her stern, planked
    tb, tt, tw = keel(LENGTH), sheer(LENGTH), half_beam(LENGTH)
    for i in range(4):
        ya, yb = tb + us[i] * (tt - tb), tb + us[i + 1] * (tt - tb)
        wmid = tw * flare((us[i] + us[i + 1]) / 2)
        kind = "hull_low" if yb <= WATER - 0.04 else "hull_wet" if ya < WATER + 0.08 else "hull"
        c.append(H(LENGTH - 0.06, LENGTH + 0.04, -wmid, wmid, ya - 0.01, yb + 0.01, kind))
    c.append(H(LENGTH - 0.1, LENGTH + 0.06, -(tw + 0.02), tw + 0.02, tt - 0.01, tt + 0.08, "rim"))
    # her name, faded, low on her bow either side (新生丸, reading aft from the bow)
    for side in (1, -1):
        for k, strokes in enumerate(glyphs()):
            d_cell, y_cell, size = 1.55 + k * 0.36, 1.42, 0.3
            for (x0, y0, x1, y1) in strokes:
                da, db = d_cell + x0 * size, d_cell + x1 * size
                ya, yb = y_cell + y0 * size, y_cell + y1 * size
                dm, ym = (da + db) / 2, (ya + yb) / 2
                wv = width_at(dm, ym) + 0.055
                wu = width_at(dm, ym + 0.1) - width_at(dm, ym - 0.1)
                theta = math.degrees(math.atan2(wu, 0.2))
                x = side * wv
                c.append(hb(x - 0.01, ya, da - MID, x + 0.01, yb, db - MID, "name", rot=(0, 0, side * theta), pivot=(x, ym, dm - MID)))
    # hawse pipes either side of the bow, rust weeping from them
    for side in (1, -1):
        wv = width_at(1.05, 1.62)
        c.append(H(0.95, 1.18, side * (wv - 0.02), side * (wv + 0.07), 1.55, 1.72, "metal"))
        c.append(H(1.03, 1.1, side * (wv + 0.02), side * (wv + 0.045), 1.05, 1.55, "streak"))
    # ---- the open foredeck: the rust-red drum on her centreline (its axle across her), a coil of rope, low fittings
    dd, dy = 2.25, FORE_DECK
    c.append(H(dd - 0.2, dd + 0.2, -0.25, 0.25, dy, dy + 0.12, "metal"))                                     # squat base
    c.append(H(dd - 0.12, dd + 0.12, -0.33, 0.33, dy + 0.1, dy + 0.3, "metal"))
    for sgn in (1, -1):                                                                                  # end plates
        c += [box(-sgn * 0.36 * HALF, (dy + 0.395) * HALF, (dd - MID) * HALF, 0.07 * HALF, a * HALF, bb * HALF, "drum")
              for a, bb in ((0.55, 0.33), (0.33, 0.55), (0.48, 0.48))]
        c.append(H(dd - 0.05, dd + 0.05, sgn * 0.39, sgn * 0.46, dy + 0.35, dy + 0.44, "metal"))            # axle ends
    c += [box(0.0, (dy + 0.395) * HALF, (dd - MID) * HALF, 0.64 * HALF, a * HALF, bb * HALF, "drum_core")
          for a, bb in ((0.3, 0.18), (0.18, 0.3), (0.26, 0.26))]
    c.append(H(dd - 0.06, dd + 0.06, -0.33, 0.33, dy + 0.5, dy + 0.53, "rope"))                              # a turn of wire
    c += octagon(0.55 * HALF, (dy + 0.04) * HALF, (3.05 - MID) * HALF, 0.48 * HALF, 0.08 * HALF, "rope", axis="y")
    c.append(H(2.88, 3.22, -0.67, -0.43, dy + 0.081, dy + 0.085, "dark"))                                      # its middle
    for ds, sgn in ((1.45, 1), (1.45, -1)):                                                              # bollards
        c.append(H(ds - 0.08, ds + 0.08, sgn * 0.27, sgn * 0.43, dy, dy + 0.22, "metal"))
        c.append(H(ds - 0.11, ds + 0.11, sgn * 0.24, sgn * 0.46, dy + 0.19, dy + 0.24, "metal"))
    c.append(H(3.35, 3.62, 0.62, 0.9, dy, dy + 0.12, "dark"))                                                  # a hatch cleat
    # ---- the wheelhouse and cabin: aged gray-brown boards, set in from her sides (a passage either side)
    cf, ca, ch = CABIN_FORE, CABIN_AFT, CABIN_HALF
    md, top = MAIN_DECK, CABIN_TOP
    wl, wh = 2.15, 2.95                   # the window band (the helmsman's eyes at 2.77, near its top)
    # its front: three windows over the bow, mullions between, a sill and a head
    wins = [(-0.98, -0.46), (-0.34, 0.34), (0.46, 0.98)]
    c.append(H(cf, cf + 0.09, -ch, ch, md, wl, "cabin"))
    c.append(H(cf, cf + 0.09, -ch, ch, wh, top, "cabin"))
    for a, b2 in [(-ch, wins[0][0])] + [(wins[i][1], wins[i + 1][0]) for i in range(2)] + [(wins[2][1], ch)]:
        c.append(H(cf - 0.04, cf + 0.09, a, b2, wl, wh, "frame"))                                            # mullions
    c.append(H(cf - 0.08, cf + 0.06, -ch - 0.02, ch + 0.02, wl - 0.06, wl, "frame"))                       # sill
    c.append(H(cf - 0.05, cf + 0.06, -ch, ch, wh - 0.03, wh + 0.03, "frame"))                              # head
    # its sides: a lower panel, two windows each, a door (starboard) and a dark panel (port), boards varied
    for sgn in (1, -1):
        s0, s1 = sgn * (ch - 0.09), sgn * ch
        side_wins = [(5.0, 5.55), (6.35, 6.9)]
        c.append(H(cf, ca, s0, s1, md, wl, "cabin" if sgn > 0 else "cabin2"))
        c.append(H(cf, ca, s0, s1, wh, top, "cabin"))
        edges = [cf] + [x for wpair in side_wins for x in wpair] + [ca]
        for i in range(0, len(edges), 2):
            c.append(H(edges[i], edges[i + 1], s0, s1, wl, wh, "cabin2" if i == 2 else "cabin"))
        for a, b2 in side_wins:
            c.append(H(a - 0.05, b2 + 0.05, s1 - sgn * 0.02, s1 + sgn * 0.05, wl - 0.06, wl, "frame"))
            c.append(H(a - 0.05, a, s1 - sgn * 0.02, s1 + sgn * 0.04, wl, wh, "frame"))
            c.append(H(b2, b2 + 0.05, s1 - sgn * 0.02, s1 + sgn * 0.04, wl, wh, "frame"))
        if sgn > 0:
            c.append(H(7.55, 8.35, s1 - 0.02, s1 + 0.005, md + 0.05, wh - 0.02, "door"))                    # door, recessed
            c.append(H(7.5, 7.56, s1, s1 + 0.04, md, wh, "frame"))
            c.append(H(8.34, 8.4, s1, s1 + 0.04, md, wh, "frame"))
            c.append(H(7.5, 8.4, s1, s1 + 0.04, wh - 0.02, wh + 0.04, "frame"))
            c.append(H(8.18, 8.24, s1 + 0.03, s1 + 0.07, 1.95, 2.02, "metal"))                              # handle
        else:
            c.append(H(7.4, 8.3, s1 - 0.005, s1 - 0.03, md + 0.2, 2.05, "dark"))                            # a dark panel
            c.append(H(5.7, 6.2, s1 - 0.005, s1 - 0.04, 1.45, 1.75, "metal"))                               # a vent grille
        # corner posts: proud of the boards, where they cast shadows
        for dpost in (cf - 0.02, ca - 0.08):
            c.append(H(dpost, dpost + 0.1, sgn * (ch - 0.06), sgn * (ch + 0.05), md, top, "frame"))
        # grime under the windows; streaks under the roof's edge
        for a, b2 in side_wins:
            c.append(H(a + 0.1, b2 - 0.1, s1, s1 + sgn * 0.012, 1.6, wl - 0.06, "grime"))
        for dz in rng.uniform(cf + 0.3, ca - 0.3, 4):
            c.append(H(dz - 0.03, dz + 0.03, s1, s1 + sgn * 0.012, top - rng.uniform(0.3, 0.6), top - 0.05, "streak"))
    # its back: boards, a small window, pipe ends, the ladder up to the roof (port of the middle: the exhaust is to
    # starboard)
    c.append(H(ca - 0.09, ca, -ch, ch, md, top, "cabin"))
    c.append(H(ca, ca + 0.04, 0.05, 0.42, 2.3, 2.7, "dark"))
    for sp, yp in ((-0.88, 1.55), (0.2, 1.9)):
        c += octagon(-sp * HALF, yp * HALF, (ca + 0.08 - MID) * HALF, 0.1 * HALF, 0.16 * HALF, "metal")
    for dx in (-0.2, 0.2):
        c.append(H(ca + 0.02, ca + 0.08, ROOF_LADDER_S + dx - 0.03, ROOF_LADDER_S + dx + 0.03, md, ROOF + 0.55, "rail"))
    for y in np.arange(md + 0.3, ROOF, 0.32):
        c.append(H(ca + 0.03, ca + 0.08, ROOF_LADDER_S - 0.2, ROOF_LADDER_S + 0.2, y, y + 0.05, "rail"))
    # inside: a dark lining (darker than the boards outside, seen through the windows), the wheel, a console
    li = 0.03
    c.append(H(cf + 0.09, cf + 0.09 + li, -ch + 0.09, ch - 0.09, md, wl, "interior"))
    c.append(H(cf + 0.09, cf + 0.09 + li, -ch + 0.09, ch - 0.09, wh, top, "interior"))
    for (a, b2) in [(-ch + 0.09, wins[0][0]), (wins[0][1], wins[1][0]), (wins[1][1], wins[2][0]), (wins[2][1], ch - 0.09)]:
        c.append(H(cf + 0.09, cf + 0.09 + li, a, b2, wl, wh, "interior"))
    for sgn in (1, -1):
        s0 = sgn * (ch - 0.09 - li)
        s1 = sgn * (ch - 0.09)
        c.append(H(cf + 0.09, ca - 0.09, s0, s1, md, wl, "interior"))
        c.append(H(cf + 0.09, ca - 0.09, s0, s1, wh, top, "interior"))
        for a, b2 in ((cf + 0.09, 5.0), (5.55, 6.35), (6.9, ca - 0.09)):
            c.append(H(a, b2, s0, s1, wl, wh, "interior"))
    c.append(H(ca - 0.09 - li, ca - 0.09, -ch + 0.09, ch - 0.09, md, top, "interior"))
    c.append(H(cf + 0.12, ca - 0.12, -ch + 0.1, ch - 0.1, top - 0.03, top, "interior"))                     # ceiling
    c.append(H(cf + 0.1, cf + 0.32, -0.9, 0.9, md, 2.0, "wood"))                                            # console
    c.append(H(cf + 0.08, cf + 0.34, -0.92, 0.92, 1.98, 2.03, "frame"))
    c.append(H(4.12, 4.2, -0.05, 0.05, 1.9, 2.18, "metal"))                                                 # wheel post
    c += octagon(0.0, 2.2 * HALF, (4.22 - MID) * HALF, 0.42 * HALF, 0.05 * HALF, "wood")                     # the wheel
    for k in range(4):
        ang = k * 45.0
        c.append(H(4.2, 4.25, -0.02, 0.02, 2.0, 2.4, "wood", rot=(0, 0, ang), pivot=(4.22, 0.0, 2.2)))
    # the roof: a flat platform, boards underfoot, a shallow overhang (the wood under it darker), rails round it
    c.append(H(cf - 0.12, ca + 0.08, -(ch + 0.12), ch + 0.12, top, ROOF, "roof"))
    c.append(H(cf - 0.12, ca + 0.08, -(ch + 0.12), ch + 0.12, top - 0.04, top, "roof_under"))
    for sgn in (1, -1):
        c.append(H(cf, ca, sgn * ch, sgn * (ch + 0.02), top - 0.22, top - 0.04, "roof_under"))
    c.append(H(cf - 0.02, cf, -ch, ch, top - 0.22, top - 0.04, "roof_under"))
    rail_top, rail_mid = ROOF + 0.9, ROOF + 0.45
    re = ch + 0.08
    posts = [(cf - 0.06, s_) for s_ in (-re, -0.4, 0.4, re)] + [(d_, s_) for d_ in (4.9, 6.1, 7.3, ca + 0.02) for s_ in (-re, re)]
    for d_, s_ in posts:
        c.append(H(d_ - 0.03, d_ + 0.03, s_ - 0.03, s_ + 0.03, ROOF, rail_top, "rail"))
    for y0, th in ((rail_top - 0.05, 0.05), (rail_mid, 0.035)):
        c.append(H(cf - 0.09, cf - 0.03, -re, re, y0, y0 + th, "rail_top" if th > 0.04 else "rail"))
        for s_ in (-re, re):
            c.append(H(cf - 0.09, ca + 0.05, s_ - 0.03, s_ + 0.03, y0, y0 + th, "rail_top" if th > 0.04 else "rail"))
    # its lamp: a round casing on a short bracket by the forward rail (port), a dull glass face; and the slim fitting
    # projecting from the forward end of the platform
    ls, ld = -0.72, 4.12
    c.append(H(ld - 0.03, ld + 0.03, ls - 0.03, ls + 0.03, ROOF, ROOF + 0.42, "metal"))
    c += octagon(-ls * HALF, (ROOF + 0.55) * HALF, (ld - MID) * HALF, 0.3 * HALF, 0.26 * HALF, "lamp")
    c.append(H(ld - 0.15, ld - 0.13, ls - 0.11, ls + 0.11, ROOF + 0.44, ROOF + 0.66, "glass"))
    c.append(H(ld - 0.02, ld + 0.02, ls + 0.02, ls + 0.04, ROOF + 0.1, ROOF - 0.15, "streak"))
    c.append(H(3.25, 3.8, -0.025, 0.025, ROOF + 0.25, ROOF + 0.3, "rail", rot=(-28, 0, 0), pivot=(3.52, 0.0, ROOF + 0.27)))
    c.append(H(3.7, 3.78, -0.04, 0.04, ROOF - 0.05, ROOF + 0.3, "rail"))
    # ---- the mast: a single tall, thin pole near the back of the cabin, a crosspiece high up, restrained rigging
    c.append(H(MAST_D - 0.06, MAST_D + 0.06, -0.06, 0.06, ROOF, MAST_TOP, "mast"))
    c.append(H(MAST_D - 0.09, MAST_D + 0.09, -0.09, 0.09, ROOF, ROOF + 0.25, "metal"))
    c.append(H(MAST_D - 0.035, MAST_D + 0.035, -0.62, 0.62, 5.8, 5.86, "mast"))
    c.append(H(MAST_D - 0.08, MAST_D + 0.08, -0.08, 0.08, MAST_TOP, MAST_TOP + 0.08, "metal"))
    gx, gy, gz = G(MAST_D, 0.0, MAST_TOP - 0.1)
    c.append(line((0.0, MAST_TOP - 0.1, MAST_D - MID), (0.0, 1.98, 0.12 - MID), 0.03, "rope"))                  # forestay
    c.append(line((0.0, MAST_TOP - 0.2, MAST_D - MID), (0.0, GUN_DECK + 0.1, PLATFORM[0] - 0.1 - MID), 0.025, "rope"))
    for sgn in (1, -1):
        c.append(athwart((sgn * 0.6, 5.82, MAST_D - MID), (sgn * (half_beam(MAST_D) - 0.08), sheer(MAST_D), MAST_D - MID), 0.025, "rope"))
        c.append(H(MAST_D - 0.06, MAST_D + 0.06, sgn * (half_beam(MAST_D) - 0.14), sgn * (half_beam(MAST_D) - 0.02),
                   sheer(MAST_D) - 0.05, sheer(MAST_D) + 0.08, "metal"))
    # ---- the exhaust: its own short upright pipe, a wide weathered base, a narrower pipe sooty at the top
    ed, es, ey = EXHAUST
    c.append(H(ed - 0.2, ed + 0.2, es - 0.2, es + 0.2, AFT_DECK, 2.55, "pipe"))
    c.append(H(ed - 0.23, ed + 0.23, es - 0.23, es + 0.23, 2.45, 2.6, "metal"))
    c.append(H(ed - 0.11, ed + 0.11, es - 0.11, es + 0.11, 2.6, ey - 0.42, "pipe"))
    c.append(H(ed - 0.12, ed + 0.12, es - 0.12, es + 0.12, ey - 0.42, ey, "soot"))
    c.append(H(ed - 0.02, ed + 0.02, es - 0.13, es - 0.11, 1.9, 2.45, "streak"))
    # vents, a low box and pipe ends round the cabin's aft edge
    c.append(H(9.05, 9.25, -1.05, -0.85, AFT_DECK, 1.75, "metal"))
    c += octagon(0.95 * HALF, 1.85 * HALF, (9.15 - MID) * HALF, 0.32 * HALF, 0.2 * HALF, "rust", axis="y")
    c.append(H(9.45, 9.95, 0.05, 0.55, AFT_DECK, 1.45, "box"))
    c.append(H(9.45, 9.95, 0.03, 0.57, 1.45, 1.49, "metal"))
    # ---- the aft working area: the raised gun platform (a step up to it), the gun's pedestal
    p0, p1 = PLATFORM
    c.append(H(p0, p1, -1.0, 1.0, AFT_DECK - 0.05, GUN_DECK, "deck"))
    c.append(H(p0 - 0.28, p0, -0.45, 0.45, AFT_DECK - 0.05, AFT_DECK + 0.2, "deck"))
    for sgn in (1, -1):
        c.append(H(p0, p1, sgn * 0.96, sgn * 1.02, AFT_DECK, GUN_DECK - 0.02, "frame"))
    c.append(H(p1 - 0.04, p1 + 0.02, -1.0, 1.0, STERN_DECK, GUN_DECK - 0.02, "frame"))
    c.append(H(GUN_D + 0.16, GUN_D + 0.2, -0.03, 0.03, GUN_DECK - 0.35, GUN_DECK + 0.02, "streak"))
    c += gun_station()
    # ---- the stern: lower still, open to the water; the lifting arm on her port quarter (an upright curving over aft
    # with a hook hanging from it), rope and gear by it; the mines she carries low to starboard
    ad, as_ = ARM_D, ARM_S
    c.append(H(ad - 0.06, ad + 0.06, as_ - 0.06, as_ + 0.06, STERN_DECK, 3.0, "arm"))
    arc = [(ad, 3.0), (ad + 0.1, 3.3), (ad + 0.3, 3.52), (ad + 0.58, 3.6), (ad + 0.86, 3.5), (ad + 0.98, 3.32)]
    for (da, ya), (db, yb) in zip(arc[:-1], arc[1:]):
        length = math.hypot(db - da, yb - ya)
        ang = math.degrees(math.atan2(yb - ya, db - da))
        dm2, ym2 = (da + db) / 2, (ya + yb) / 2
        c.append(H(dm2 - length / 2 - 0.03, dm2 + length / 2 + 0.03, as_ - 0.055, as_ + 0.055, ym2 - 0.055, ym2 + 0.055, "arm",
                   rot=(ang, 0, 0), pivot=(dm2, as_, ym2)))
    hd = ad + 0.98
    c.append(H(hd - 0.015, hd + 0.015, as_ - 0.015, as_ + 0.015, 2.85, 3.3, "rope"))
    c.append(H(hd - 0.06, hd + 0.06, as_ - 0.04, as_ + 0.04, 2.7, 2.86, "metal"))
    c.append(H(hd - 0.02, hd + 0.09, as_ - 0.025, as_ + 0.025, 2.62, 2.7, "metal"))
    c.append(H(ad - 0.03, ad + 0.03, as_ - 0.06, as_ - 0.08, STERN_DECK + 0.2, 2.2, "streak"))
    c += octagon(-(as_ + 0.25) * HALF, (STERN_DECK + 0.05) * HALF, (13.6 - MID) * HALF, 0.55 * HALF, 0.1 * HALF, "rope", axis="y")
    c.append(H(13.42, 13.78, as_ + 0.07, as_ + 0.43, STERN_DECK + 0.101, STERN_DECK + 0.105, "dark"))
    c.append(H(14.95, 15.15, as_ + 0.05, as_ + 0.25, STERN_DECK, STERN_DECK + 0.25, "metal"))             # a bollard
    c.append(H(13.0, 15.1, 0.42, 0.48, STERN_DECK, STERN_DECK + 0.12, "frame"))                            # the mines' rack
    c.append(H(13.0, 15.1, 1.08, 1.14, STERN_DECK, STERN_DECK + 0.12, "frame"))
    # boarding ladders either side, just aft of the cabin, down her side into the water
    for sgn in (1, -1):
        wl2 = width_at(LADDER_D, 1.0) + 0.06
        for dz in (-0.25, 0.25):
            c.append(H(LADDER_D + dz - 0.03, LADDER_D + dz + 0.03, sgn * wl2, sgn * (wl2 + 0.06), 0.25, sheer(LADDER_D) + 0.35, "rail"))
        for y in np.arange(0.4, sheer(LADDER_D), 0.3):
            c.append(H(LADDER_D - 0.25, LADDER_D + 0.25, sgn * wl2, sgn * (wl2 + 0.05), y, y + 0.05, "rail"))
    bones = {"boat": boat}
    # the naval mines she carries (as many shown as are aboard, up to three)
    for i, (md_, ms) in enumerate(MINES_AT):
        y = STERN_DECK + 0.4
        x, z = -ms * HALF, (md_ - MID) * HALF
        mine = {"parent": "boat", "pivot": [x, y * HALF, z], "cubes": []}
        dm = 0.72 * HALF                                                                               # round
        for a, bb, cc in ((1.0, 0.62, 0.62), (0.62, 1.0, 0.62), (0.62, 0.62, 1.0), (0.86, 0.86, 0.86)):
            mine["cubes"].append(box(x, y * HALF, z, a * dm, bb * dm, cc * dm, "mine"))
        for dx, dy2, dz, sx, sy, sz in ((0, 0.42, 0, 0.09, 0.16, 0.09), (0.25, 0.3, 0, 0.14, 0.09, 0.09), (-0.25, 0.3, 0, 0.14, 0.09, 0.09),
                                        (0, 0.3, 0.25, 0.09, 0.09, 0.14), (0, 0.3, -0.25, 0.09, 0.09, 0.14)):
            mine["cubes"].append(box(x + dx * HALF, (y + dy2) * HALF, z + dz * HALF, sx * HALF, sy * HALF, sz * HALF, "rust"))
        bones["mine%d" % (i + 1)] = mine
    # the machine gun: slim and exposed on its pedestal, turning (gun) and tilting (gun_barrel); it points aft
    px, py, pz = G(GUN_D, 0.0, GUN_Y)
    gun = {"parent": "boat", "pivot": [px * HALF, py * HALF, pz * HALF], "cubes": []}
    gun["cubes"].append(H(GUN_D - 0.15, GUN_D + 0.15, -0.12, 0.12, GUN_Y - 0.24, GUN_Y - 0.12, "metal"))  # cradle
    for sgn in (1, -1):                                                                                  # its cheeks
        gun["cubes"].append(H(GUN_D - 0.08, GUN_D + 0.08, sgn * 0.1, sgn * 0.14, GUN_Y - 0.2, GUN_Y + 0.05, "metal"))
    gun["cubes"] += ring(GUN_D, GUN_DECK + 0.078, 0.455, 0.035, 0.026, "bolt", 16)                          # the turning ring
    for k in range(8):
        a = math.radians(22.5 + 45 * k)
        dz, ds = 0.455 * math.cos(a), 0.455 * math.sin(a)
        gun["cubes"].append(H(GUN_D + dz - 0.014, GUN_D + dz + 0.014, ds - 0.014, ds + 0.014, GUN_DECK + 0.088, GUN_DECK + 0.105, "brass"))
    gun["cubes"].append(H(GUN_D - 0.03, GUN_D + 0.03, -0.45, 0.45, GUN_DECK + 0.071, GUN_DECK + 0.089, "metal"))    # its spokes
    gun["cubes"].append(H(GUN_D - 0.45, GUN_D + 0.45, -0.03, 0.03, GUN_DECK + 0.071, GUN_DECK + 0.087, "metal"))
    for sgn in (1, -1):                                                                                  # trunnions
        gun["cubes"].append(H(GUN_D - 0.045, GUN_D + 0.045, sgn * 0.135, sgn * 0.17, GUN_Y - 0.045, GUN_Y + 0.045, "brass"))
    barrel = {"parent": "gun", "pivot": [px * HALF, py * HALF, pz * HALF], "cubes": []}
    b = barrel["cubes"]
    b.append(H(GUN_D - 0.32, GUN_D + 0.3, -0.09, 0.09, GUN_Y - 0.1, GUN_Y + 0.1, "gun"))                 # receiver
    b += octagon(0.0, GUN_Y * HALF, (GUN_D + 0.66 - MID) * HALF, 0.16 * HALF, 0.72 * HALF, "gun")            # jacket
    b += octagon(0.0, GUN_Y * HALF, (GUN_D + 1.27 - MID) * HALF, 0.075 * HALF, 0.52 * HALF, "gun")           # barrel
    b.append(H(GUN_D + BARREL - 0.06, GUN_D + BARREL, -0.055, 0.055, GUN_Y - 0.055, GUN_Y + 0.055, "gun"))  # muzzle
    b.append(H(GUN_D - 0.14, GUN_D + 0.1, -0.15, -0.09, GUN_Y - 0.02, GUN_Y + 0.17, "drab"))             # magazine (beside)
    b.append(H(GUN_D - 0.5, GUN_D - 0.32, -0.03, 0.03, GUN_Y - 0.2, GUN_Y + 0.04, "metal"))              # grips
    b.append(H(GUN_D - 0.56, GUN_D - 0.48, -0.2, 0.2, GUN_Y - 0.05, GUN_Y - 0.0, "metal"))
    for sgn in (1, -1):                                                                                  # its twin hand grips
        b.append(H(GUN_D - 0.555, GUN_D - 0.485, sgn * 0.15, sgn * 0.21, GUN_Y - 0.25, GUN_Y - 0.03, "wood"))
        b.append(H(GUN_D - 0.565, GUN_D - 0.475, sgn * 0.14, sgn * 0.22, GUN_Y - 0.27, GUN_Y - 0.245, "metal"))
    b.append(H(GUN_D - 0.2, GUN_D + 0.16, -0.07, 0.07, GUN_Y + 0.095, GUN_Y + 0.12, "metal"))               # the feed cover
    b.append(H(GUN_D - 0.18, GUN_D - 0.02, 0.085, 0.14, GUN_Y + 0.01, GUN_Y + 0.04, "bolt"))                # cocking handle
    for k in range(5):                                                                                   # cooling slots
        b.append(H(GUN_D + 0.38 + 0.12 * k, GUN_D + 0.42 + 0.12 * k, -0.086, 0.086, GUN_Y - 0.05, GUN_Y + 0.05, "dark"))
    b.append(H(GUN_D + 0.12, GUN_D + 0.16, -0.015, 0.015, GUN_Y + 0.1, GUN_Y + 0.17, "metal"))           # sights
    b.append(H(GUN_D - 0.26, GUN_D - 0.22, -0.015, 0.015, GUN_Y + 0.1, GUN_Y + 0.15, "metal"))
    bones["gun"] = gun
    bones["gun_barrel"] = barrel
    palette = {"hull": (50, 39, 30), "hull_wet": (34, 28, 22), "hull_low": (40, 33, 27), "rim": (104, 90, 70), "keel": (36, 30, 24),
               "deck": (154, 132, 100), "cabin": (128, 118, 102), "cabin2": (114, 106, 94), "frame": (88, 76, 62),
               "interior": (34, 30, 26), "door": (62, 52, 42), "roof": (116, 106, 90), "roof_under": (56, 50, 42),
               "rail": (46, 46, 47), "rail_top": (66, 64, 62), "mast": (100, 88, 70), "metal": (54, 54, 52), "soot": (24, 22, 20),
               "pipe": (82, 74, 64), "rust": (116, 62, 34), "streak": (104, 56, 32), "drum": (146, 62, 44),
               "drum_core": (74, 48, 34), "rope": (146, 128, 92), "lamp": (42, 42, 42), "glass": (78, 88, 90),
               "name": (150, 142, 124), "mine": (46, 48, 46), "gun": (40, 42, 40), "drab": (78, 84, 56), "wood": (88, 66, 44),
               "box": (98, 82, 62), "dark": (22, 20, 18), "grime": (70, 62, 50), "arm": (58, 56, 52), "bolt": (98, 100, 98), "brass": (150, 116, 64), "wood_worn": (132, 104, 74),
               "wood_pale": (170, 140, 104), "buoy": (172, 74, 44), "buoy_white": (214, 204, 180)}
    # painted face by face (paint_boat), two texels to each of the model's pixels (a 2048 sheet for its 1024 UV space)
    styles = {
        "hull": {"how": "planks", "rows": True, "weather": 0.35}, "hull_wet": {"how": "planks", "rows": True, "weather": 0.25},
        "hull_low": {"how": "planks", "rows": True, "weather": 0.2}, "keel": {"how": "planks", "rows": True},
        "rim": {"how": "planks", "rows": True, "top_light": 1.25},
        "deck": {"how": "planks", "rows": True, "top_rows": False, "stain": 0.6, "top_light": 1.05},
        "cabin": {"how": "planks", "rows": False, "weather": 0.5, "grime": 0.35},
        "cabin2": {"how": "planks", "rows": True, "weather": 0.45, "grime": 0.3},
        "frame": {"how": "planks", "rows": False, "weather": 0.25}, "door": {"how": "planks", "rows": False, "weather": 0.3},
        "roof": {"how": "planks", "rows": True, "top_rows": True, "stain": 0.4}, "box": {"how": "planks", "rows": True, "top_rows": True},
        "mast": {"how": "planks", "rows": False}, "wood": {"how": "planks", "rows": False},
        "rail": {"how": "painted", "weather": 0.5, "primer": False, "top_light": 1.3},
        "rail_top": {"how": "painted", "weather": 0.4, "primer": False, "top_light": 1.45},
        "metal": {"how": "painted", "weather": 0.9, "primer": False}, "arm": {"how": "painted", "weather": 0.8, "primer": False},
        "pipe": {"how": "painted", "weather": 1.0, "primer": False}, "drum": {"how": "painted", "weather": 0.8, "primer": False},
        "gun": {"how": "painted", "weather": 0.3, "primer": False}, "mine": {"how": "painted", "weather": 0.8, "primer": False},
        "drab": {"how": "painted", "weather": 0.4, "primer": False}, "lamp": {"how": "painted", "weather": 0.5, "primer": False},
        "bolt": {"how": "painted", "weather": 0.35, "primer": False, "top_light": 1.2},
        "brass": {"how": "painted", "weather": 0.2, "primer": False}, "buoy": {"how": "painted", "weather": 0.15, "primer": False},
        "buoy_white": {"how": "painted", "weather": 0.15, "primer": False},
        "wood_worn": {"how": "planks", "rows": True, "stain": 0.5}, "wood_pale": {"how": "planks", "rows": True, "stain": 0.3},
        "rope": {"how": "rope"}, "glass": {"how": "window"},
    }
    write("shinsei_maru", bones, 1024, palette, seed=7, texels=2, bounds=20, styles=styles)


def main():
    searchlight()
    nuclear_bomb()
    shinsei_maru()


if __name__ == "__main__":
    main()
