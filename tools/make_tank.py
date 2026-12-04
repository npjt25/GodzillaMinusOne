#!/usr/bin/env python3
"""
The tank (godzillaminusone:tank): the T-90A from MCSP: Military Vehicle (by v2rayz, Tornqvista and MrMulle, MIT
licence: see README, Credits), its model as it is and its texture repainted greyish white:

    python3 tools/make_tank.py path/to/t-90a.geo.json path/to/t90a.png

(both from the MCSP jar: assets/mcsp/geo/t-90a.geo.json, assets/mcsp/textures/entity/t90a.png) writes

    assets/godzillaminusone/geo/entity/tank.geo.json            the model (Bedrock geometry; real size, 16 units a block)
    assets/godzillaminusone/textures/entity/tank.png            the texture, its olive paint now greyish white
    assets/godzillaminusone/animations/entity/tank.animation.json   (empty: the renderer turns the turret, the gun and the
                                                                 wheels, and runs the tracks, itself)
    docs/tank_preview.png                                       a look at it, tracks laid round the wheels

The model's 60 track links a side (trackMovL0.., trackMovR0..) all sit in one place in the file, on top of the rear
sprocket: the renderer (client.render.TankRenderer) lays them out round the wheels and runs them as the tank moves.
How: belt() here, the same as TankTrack in the mod (keep the two the same).
"""
import colorsys
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'godzillaminusone')
GEO_OUT = os.path.join(ASSETS, 'geo', 'entity', 'tank.geo.json')
TEX_OUT = os.path.join(ASSETS, 'textures', 'entity', 'tank.png')
ANIM_OUT = os.path.join(ASSETS, 'animations', 'entity', 'tank.animation.json')
PREVIEW = os.path.join(ROOT, 'docs', 'tank_preview.png')

# The greyish white the olive paint becomes (its usual shade, (92, 94, 71) in the original, comes out as this);
# lighter and darker shades of the paint (panel lines, edges, highlights) stay lighter and darker.
PAINT = np.array([198.0, 200.0, 197.0])
PAINT_VALUE = 94.0 / 255.0
CONTRAST = 0.75

# Where the track links go (model units: z forward is -z, the front; y up), the middle of a link's thickness running
# round these wheels, front to back over the top: the front idler, the rear drive sprocket, the last road wheel, the
# first (centre z, y; radius to the middle of the link).
LINK_HALF = 0.5
WHEELS = [(-53.5, 15.5, 4.5 + LINK_HALF),   # idler (wheelL0 / wheelR0)
          (47.0, 13.5, 5.6 + LINK_HALF),    # sprocket (wheelL7 / wheelR7)
          (36.5, 7.5, 6.5 + LINK_HALF),     # last road wheel (wheelL6 / wheelR6)
          (-38.5, 7.5, 6.5 + LINK_HALF)]    # first road wheel (wheelL1 / wheelR1)
LINKS = 60
LINK_REST = (47.0, 19.5)    # (z, y) of every link's pivot in the file: on top of the sprocket


def belt():
    """The belt round WHEELS as segments: ('line', (z0, y0), (z1, y1)) and ('arc', (cz, cy), r, from, to) (angles of
    the outward normal, radians, going round clockwise as seen from the tank's left: over the top towards the back)."""
    n = len(WHEELS)
    normals = []
    for i in range(n):
        az, ay, ar = WHEELS[i]
        bz, by, br = WHEELS[(i + 1) % n]
        dz, dy = bz - az, by - ay
        length = math.hypot(dz, dy)
        normals.append(math.atan2(dy, dz) + math.acos((ar - br) / length))
    segments = []
    for i in range(n):
        az, ay, ar = WHEELS[i]
        bz, by, br = WHEELS[(i + 1) % n]
        t = normals[i]
        segments.append(('line', (az + ar * math.cos(t), ay + ar * math.sin(t)), (bz + br * math.cos(t), by + br * math.sin(t))))
        t_out = normals[(i + 1) % n]
        sweep = (t - t_out) % (2 * math.pi)
        segments.append(('arc', (bz, by), br, t, t - sweep))
    return segments


def seg_length(s):
    if s[0] == 'line':
        return math.hypot(s[2][0] - s[1][0], s[2][1] - s[1][1])
    return s[2] * (s[3] - s[4])


def belt_length():
    return sum(seg_length(s) for s in belt())


def point_at(d):
    """(z, y, heading) at d along the belt (model units); heading = atan2(dy, dz) of the way the belt runs there."""
    segments = belt()
    d %= sum(seg_length(s) for s in segments)
    for s in segments:
        length = seg_length(s)
        if d <= length:
            if s[0] == 'line':
                (z0, y0), (z1, y1) = s[1], s[2]
                k = d / length
                return z0 + (z1 - z0) * k, y0 + (y1 - y0) * k, math.atan2(y1 - y0, z1 - z0)
            (cz, cy), r, a0, _ = s[1], s[2], s[3], s[4]
            a = a0 - d / r
            return cz + r * math.cos(a), cy + r * math.sin(a), a - math.pi / 2
        d -= length
    raise AssertionError


def link_pose(i, run=0.0):
    """Link i's offset and turn (as the renderer sets them: position (0, y, z) model units, rotation x radians) with
    the tracks run on by {run} model units (forward: the top of the track runs forwards, so back along the belt)."""
    z, y, heading = point_at(i * belt_length() / LINKS - run)
    return (0.0, y - LINK_REST[1], z - LINK_REST[0]), -heading


def geometry(src):
    with open(src) as f:
        geo = json.load(f)
    g = geo['minecraft:geometry'][0]
    g['description']['identifier'] = 'geometry.tank'
    return {'format_version': '1.12.0', 'minecraft:geometry': [g]}


def texture(src):
    img = np.array(Image.open(src).convert('RGBA')).astype(float)
    rgb = img[..., :3] / 255.0
    out = img.copy()
    h = np.zeros(rgb.shape[:2])
    s = np.zeros(rgb.shape[:2])
    v = rgb.max(axis=2)
    for y in range(rgb.shape[0]):
        for x in range(rgb.shape[1]):
            if img[y, x, 3] > 0:
                h[y, x], s[y, x], _ = colorsys.rgb_to_hsv(*rgb[y, x])
    # the paint: olive (yellow-green, a little saturated); the tracks, rubber, optics and so on are greys and stay
    paint = (img[..., 3] > 0) & (s > 0.12) & (h * 360.0 >= 45.0) & (h * 360.0 <= 110.0)
    shade = (v / PAINT_VALUE) ** CONTRAST
    out[..., :3] = np.where(paint[..., None], np.clip(PAINT[None, None, :] * shade[..., None], 0, 255), img[..., :3])
    return Image.fromarray(out.round().astype(np.uint8)), int(paint.sum())


def animation():
    return {'format_version': '1.8.0', 'animations': {'animation.tank.idle': {'loop': True, 'animation_length': 1.0, 'bones': {}}}}


def preview(geo_path, tex_path, out):
    import preview_grapple as pg
    import render_preview as rp
    bones, _, _ = rp.load_geo(geo_path)
    pose = {}
    for side in 'LR':
        for i in range(LINKS):
            (px, py, pz), rx = link_pose(i)
            # (render_preview takes a pose as the animation files have it: rotation x is minus the renderer's)
            pose['trackMov%s%d' % (side, i)] = {'position': [px, py, pz], 'rotation': [-math.degrees(rx), 0.0, 0.0]}
    pose['turret'] = {'rotation': [0.0, -25.0, 0.0]}
    pose['barrel'] = {'rotation': [-8.0, 0.0, 0.0]}
    tex = [np.array(Image.open(tex_path).convert('RGBA')).astype(float) / 255.0]
    shots = []
    for eye in ((110.0, 70.0, -150.0), (-170.0, 25.0, 10.0)):
        q, _, _ = pg.quads_of(geo_path, pose, np.diag([1.0, 1.0, 1.0, 1.0]), 0)
        img, _, _, _ = pg.rasterise(q, tex, {'eye': eye, 'target': (0.0, 20.0, -10.0), 'fov': 50.0},
                                    size=480, width=640, bg=((150, 175, 200), (70, 90, 110)))
        shots.append(Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8)))
    sheet = Image.new('RGB', (1280, 480))
    for i, s in enumerate(shots):
        sheet.paste(s, (640 * i, 0))
    sheet.save(out)
    print('wrote', out)


def check():
    """The belt closes on itself and the links are evenly spread round it (as the mod's TankTrack must have them)."""
    first = point_at(0.0)
    last = point_at(belt_length() - 1e-6)
    assert math.hypot(first[0] - last[0], first[1] - last[1]) < 1e-3, (first, last)
    gaps = []
    for i in range(LINKS):
        a, b = point_at(i * belt_length() / LINKS), point_at((i + 1) * belt_length() / LINKS)
        gaps.append(math.hypot(b[0] - a[0], b[1] - a[1]))
    print('belt %.2f units, %d links %.2f to %.2f apart' % (belt_length(), LINKS, min(gaps), max(gaps)))


def main(geo_src, tex_src):
    check()
    os.makedirs(os.path.dirname(GEO_OUT), exist_ok=True)
    with open(GEO_OUT, 'w') as f:
        json.dump(geometry(geo_src), f, separators=(',', ':'))
        f.write('\n')
    img, painted = texture(tex_src)
    img.save(TEX_OUT)
    print('repainted', painted, 'texels')
    with open(ANIM_OUT, 'w') as f:
        json.dump(animation(), f, indent=1)
        f.write('\n')
    preview(GEO_OUT, TEX_OUT, PREVIEW)


if __name__ == '__main__':
    if len(sys.argv) < 3:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2])
