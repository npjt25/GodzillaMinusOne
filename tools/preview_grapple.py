#!/usr/bin/env python3
"""
Preview of the three grapple statues (tools/grapple_pose.py), as you'd see them in the game from low down in front:
Godzilla Minus Zero's pose on its own (minus_zero_pose_grapple_roar), King Ghidorah's on its own with his three gravity
beams (king_ghidorah_pose_grapple), and the two together (minus_zero_pose_grapple).

    python3 tools/preview_grapple.py [out.png]        (default docs/grapple_poses_preview.png)
    python3 tools/preview_grapple.py --live [out.png]  (posed straight from grapple_pose.py and make_ghidorah.py,
                                                        not from the animation files: for working on the poses)

Run after tools/make_minus_zero_animations.py and tools/make_ghidorah.py (or with --live).
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import grapple_pose as gp  # noqa: E402
import render_preview as rp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'godzillaminusone')
ZERO_GEO = os.path.join(ASSETS, 'geo', 'entity', 'godzilla_minus_zero.geo.json')
ZERO_TEX = os.path.join(ASSETS, 'textures', 'entity', 'godzilla_minus_zero.png')
ZERO_ANIM = os.path.join(ASSETS, 'animations', 'entity', 'godzilla_minus_zero.animation.json')
KG_GEO = os.path.join(ASSETS, 'geo', 'entity', 'king_ghidorah.geo.json')
KG_TEX = os.path.join(ASSETS, 'textures', 'entity', 'king_ghidorah.png')
KG_ANIM = os.path.join(ASSETS, 'animations', 'entity', 'king_ghidorah.animation.json')

W, H = 560, 640
# low down in front of them (Minus Zero's frame, blocks: x to his left / your right, y up, z towards you)
CAMERA = {'eye': (0.0, 10.0, 96.0), 'target': (0.0, 50.0, 0.0), 'fov': 72.0}
BEAM_REACH = 60.0


def model_to_world(at=(0.0, 0.0, 0.0), yaw=0.0, unit=1.0):
    """A model's space (render_preview's: x negated, model units) to Minus Zero's frame (blocks)."""
    a = math.radians(180.0 - yaw)
    R = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
    M = np.eye(4)
    M[:3, :3] = R * unit
    M[:3, 3] = at
    return M


def quads_of(geo, pose, world, tex_id):
    bones, tw, th = rp.load_geo(geo)
    mats = rp.bone_matrices(bones, pose)
    out = []
    for b in bones:
        M = world @ mats[b['name']]
        for c in b.get('cubes', []):
            C = M
            if 'rotation' in c:
                px, py, pz = c.get('pivot', [0, 0, 0])
                rx, ry, rz = c['rotation']
                C = M @ rp.about_pivot([-px, py, pz], rp.rot_matrix(math.radians(-rx), math.radians(-ry), math.radians(rz)))
            for _, corners, uvs in rp.face_list(c, tw, th):
                out.append(((C @ np.c_[corners, np.ones(4)].T).T[:, :3], uvs, tex_id))
    return out, bones, mats


def point(bones, mats, world, name):
    by = {b['name']: b for b in bones}
    px, py, pz = by[name]['pivot']
    return (world @ mats[name] @ np.array([-px, py, pz, 1.0]))[:3]


def rasterise(quads, textures, camera, size=H, width=W, bg=((120, 150, 185), (40, 70, 110))):
    eye = np.asarray(camera['eye'], float)
    cam = rp.look_at(eye, camera['target'])
    focal = (size / 2) / math.tan(math.radians(camera['fov']) / 2)
    img = np.zeros((size, width, 3))
    top, bottom = np.array(bg[0]) / 255.0, np.array(bg[1]) / 255.0
    img[:] = top + (bottom - top) * np.linspace(0, 1, size)[:, None, None]
    zbuf = np.full((size, width), -np.inf)
    light = np.array([0.4, 0.8, 0.45])
    light /= np.linalg.norm(light)
    for pts, uvs, tid in quads:
        n = np.cross(pts[1] - pts[0], pts[3] - pts[0])
        if np.linalg.norm(n) < 1e-9:
            continue
        p = (cam @ (pts - eye).T).T
        if (p[:, 2] < 1.0).any() or n @ (pts[0] - eye) < 0:
            continue
        sx = width / 2 + focal * p[:, 0] / p[:, 2]
        sy = size / 2 - focal * p[:, 1] / p[:, 2]
        xmin, xmax = int(max(0, np.floor(sx.min()))), int(min(width - 1, np.ceil(sx.max())))
        ymin, ymax = int(max(0, np.floor(sy.min()))), int(min(size - 1, np.ceil(sy.max())))
        if xmin > xmax or ymin > ymax:
            continue
        X, Y = np.meshgrid(np.arange(xmin, xmax + 1) + 0.5, np.arange(ymin, ymax + 1) + 0.5)
        e1, e2 = p[1] - p[0], p[3] - p[0]
        pn = np.cross(e1, e2)
        d = np.stack([(X - width / 2) / focal, -(Y - size / 2) / focal, np.ones_like(X)], -1)
        dn = d @ pn
        with np.errstate(divide='ignore', invalid='ignore'):
            t = (pn @ p[0]) / dn
        hit = d * t[..., None] - p[0]
        u1, u2 = np.cross(e2, pn), np.cross(pn, e1)
        a = (hit @ u1) / (e1 @ u1)
        bc = (hit @ u2) / (e2 @ u2)
        inside = (a >= 0) & (a <= 1) & (bc >= 0) & (bc <= 1)
        if not inside.any():
            continue
        tex = textures[tid]
        TH, TW = tex.shape[:2]
        u = uvs[0, 0] + a * (uvs[1, 0] - uvs[0, 0]) + bc * (uvs[3, 0] - uvs[0, 0])
        v = uvs[0, 1] + a * (uvs[1, 1] - uvs[0, 1]) + bc * (uvs[3, 1] - uvs[0, 1])
        col = tex[np.clip(np.nan_to_num(v * TH).astype(int), 0, TH - 1), np.clip(np.nan_to_num(u * TW).astype(int), 0, TW - 1)]
        depth = -t
        sub = zbuf[ymin:ymax + 1, xmin:xmax + 1]
        win = inside & (col[..., 3] > 0.1) & (depth > sub)
        if not win.any():
            continue
        wn = n / np.linalg.norm(n)
        shade = 0.55 + 0.45 * max(0.0, float(-wn @ light))
        sub[win] = depth[win]
        img[ymin:ymax + 1, xmin:xmax + 1][win] = col[..., :3][win] * shade
    return img, cam, eye, focal


def project(cam, eye, focal, p, size=H, width=W):
    q = cam @ (np.asarray(p, float) - eye)
    if q[2] < 1.0:
        return None
    return width / 2 + focal * q[0] / q[2], size / 2 - focal * q[1] / q[2]


def draw_beams(img, beams, cam, eye, focal):
    """Gravity beams (a straight golden core in a glow; his own are struck with lightning), drawn over the picture."""
    base = Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8))
    glow = Image.new('RGB', base.size)
    gd = ImageDraw.Draw(glow)
    core = Image.new('RGBA', base.size)
    cd = ImageDraw.Draw(core)
    for a, b in beams:
        pa, pb = project(cam, eye, focal, a), project(cam, eye, focal, b)
        if pa is None or pb is None:
            continue
        gd.line([pa, pb], fill=(255, 190, 40), width=22)
        cd.line([pa, pb], fill=(255, 250, 200, 255), width=6)
        r = 12
        gd.ellipse([pa[0] - r, pa[1] - r, pa[0] + r, pa[1] + r], fill=(255, 220, 120))
    glow = glow.filter(ImageFilter.GaussianBlur(9))
    out = Image.fromarray(np.clip(np.asarray(base, float) + np.asarray(glow, float) * 0.9, 0, 255).astype(np.uint8))
    out.paste(core, (0, 0), core)
    return out


def zero_pose(live):
    if live:
        return {k: {'rotation': v} for k, v in gp.zero_pose().items()}
    return rp.animation_pose(ZERO_ANIM, 'animation.gojira.pose_grapple', 0.0)


def ghidorah_pose(live):
    if not live:
        return rp.animation_pose(KG_ANIM, 'animation.king_ghidorah.pose_grapple', 0.0)
    import make_ghidorah as mg
    m = mg.build()
    pts = mg.world_points(m)
    mg.SHIFT = np.array([0.0, -pts[:, 1].min(), 0.0])
    bones, _, _ = rp.load_geo(KG_GEO)
    pose = mg.statue_grapple(0.0)
    mg.post_grapple(bones, pose, 0.0, {})
    mg.solve_webs(bones, pose, {})
    return pose


def panel(zero, ghidorah, textures, beams_on):
    quads = []
    beams = []
    if zero is not None:
        q, _, _ = quads_of(ZERO_GEO, zero, model_to_world(unit=gp.ZERO_UNIT), 0)
        quads += q
    if ghidorah is not None:
        world = model_to_world(gp.GHIDORAH_AT, gp.GHIDORAH_YAW, gp.GHIDORAH_UNIT)
        q, bones, mats = quads_of(KG_GEO, ghidorah, world, 1)
        quads += q
        if beams_on:
            for h in ('l', 'r', 'c'):
                head, mouth = point(bones, mats, world, 'head_' + h), point(bones, mats, world, 'mouth_' + h)
                d = mouth - head
                beams.append((mouth, mouth + d / np.linalg.norm(d) * BEAM_REACH))
    img, cam, eye, focal = rasterise(quads, textures, CAMERA)
    return draw_beams(img, beams, cam, eye, focal)


def main(out, live):
    textures = [np.array(Image.open(p).convert('RGBA')).astype(float) / 255.0 for p in (ZERO_TEX, KG_TEX)]
    zero, ghidorah = zero_pose(live), ghidorah_pose(live)
    panels = [panel(zero, None, textures, False), panel(None, ghidorah, textures, True), panel(zero, ghidorah, textures, True)]
    labels = ['minus_zero_pose_grapple_roar', 'king_ghidorah_pose_grapple', 'minus_zero_pose_grapple']
    sheet = Image.new('RGB', (W * 3, H))
    for i, p in enumerate(panels):
        ImageDraw.Draw(p).text((8, 8), '/summon godzillaminusone:' + labels[i], fill=(255, 255, 255))
        sheet.paste(p, (W * i, 0))
    os.makedirs(os.path.dirname(out) or '.', exist_ok=True)
    sheet.save(out)
    print('wrote', out)


if __name__ == '__main__':
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    main(args[0] if args else os.path.join(ROOT, 'docs', 'grapple_poses_preview.png'), '--live' in sys.argv)
