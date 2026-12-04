#!/usr/bin/env python3
"""
Godzilla Minus Zero and King Ghidorah in one Blockbench model, posed as the grapple statue
(godzillaminusone:minus_zero_pose_grapple), for looking at and working on the pose in Blockbench:

    python3 tools/make_grapple_blockbench.py [out_dir]       (default docs/blockbench)

writes three files there:

    godzilla_vs_king_ghidorah.geo.json        both models in one (Bedrock geometry)
    godzilla_vs_king_ghidorah.png             both textures side by side on one sheet (1024 x 512)
    godzilla_vs_king_ghidorah.animation.json  the grapple: Minus Zero's pose and King Ghidorah's, in one animation

In the game the two are drawn at different scales (Minus Zero 0.98 blocks to a model unit, King Ghidorah 0.86), so
King Ghidorah's cubes here are scaled to Minus Zero's units, and he stands where the grapple statue sets him (behind
Minus Zero, turned: tools/grapple_pose.py's GHIDORAH_AT and GHIDORAH_YAW), under a bone of his own, king_ghidorah.
His bones are named kg_<his own name> (both models have a root and a chest). Minus Zero's box UV is turned into per
face UV on the doubled-up sheet (his texture is 256 square, King Ghidorah's 512), so one texture covers both.

This model is for Blockbench only: the mod draws each from its own files (geo/entity/godzilla_minus_zero.geo.json and
king_ghidorah.geo.json, and their animations' pose_grapple), and their poses are made by tools/grapple_pose.py.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import grapple_pose as gp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'godzillaminusone')
NAME = 'godzilla_vs_king_ghidorah'
ANIMATION = 'animation.%s.grapple' % NAME
PREFIX = 'kg_'


def load(kind, name):
    folder, ext = {'geo': ('geo', '.geo.json'), 'anim': ('animations', '.animation.json')}[kind]
    with open(os.path.join(ASSETS, folder, 'entity', name + ext)) as f:
        return json.load(f)


def box_faces(cube, scale):
    """A box-UV cube's faces as per-face UV (texels, times scale): laid out as Bedrock and GeckoLib lay box UV."""
    u, v = cube['uv']
    w, h, d = (math.floor(s) for s in cube['size'])
    rects = {
        'west': (u + d + w, v + d, d, h),
        'east': (u, v + d, d, h),
        'north': (u + d, v + d, w, h),
        'south': (u + d + w + d, v + d, w, h),
        'up': (u + d, v, w, d),
        'down': (u + d + w, v + d, w, -d),
    }
    if cube.get('mirror'):
        rects['east'], rects['west'] = rects['west'], rects['east']
        rects = {k: (ru + rw, rv, -rw, rh) for k, (ru, rv, rw, rh) in rects.items()}
    return {k: {'uv': [ru * scale, rv * scale], 'uv_size': [rw * scale, rh * scale]} for k, (ru, rv, rw, rh) in rects.items()}


def zero_bones():
    """Minus Zero's bones as they are, his box UV turned into per-face UV on the doubled sheet."""
    out = []
    for b in load('geo', 'godzilla_minus_zero')['minecraft:geometry'][0]['bones']:
        b = json.loads(json.dumps(b))
        for c in b.get('cubes', []):
            c['uv'] = box_faces(c, 2)
            c.pop('mirror', None)
        out.append(b)
    return out


def ghidorah_bones():
    """King Ghidorah's bones, renamed, scaled to Minus Zero's units, set where the grapple statue stands him, his UV
    moved over to his half of the sheet; under one bone that turns him as the statue is turned."""
    k = gp.GHIDORAH_UNIT / gp.ZERO_UNIT
    at = np.array([gp.GHIDORAH_AT[0], gp.GHIDORAH_AT[1], -gp.GHIDORAH_AT[2]]) / gp.ZERO_UNIT

    def place(p):
        return [round(float(x), 4) for x in np.asarray(p, float) * k + at]

    out = [{'name': 'king_ghidorah', 'pivot': place([0, 0, 0]), 'rotation': [0, round(YAW_SIGN * gp.GHIDORAH_YAW, 4), 0]}]
    for b in load('geo', 'king_ghidorah')['minecraft:geometry'][0]['bones']:
        b = json.loads(json.dumps(b))
        b['name'] = PREFIX + b['name']
        b['parent'] = PREFIX + b['parent'] if b.get('parent') else 'king_ghidorah'
        if 'pivot' in b:
            b['pivot'] = place(b['pivot'])
        for c in b.get('cubes', []):
            c['origin'] = place(c['origin'])
            c['size'] = [round(float(s) * k, 4) for s in c['size']]
            if 'pivot' in c:
                c['pivot'] = place(c['pivot'])
            if 'inflate' in c:
                c['inflate'] = round(c['inflate'] * k, 4)
            for face in c['uv'].values():
                face['uv'] = [face['uv'][0] + 512, face['uv'][1]]
        out.append(b)
    return out


# Which way the king_ghidorah bone turns for the statue's yaw (worked out against grapple_pose: check()).
YAW_SIGN = -1.0


def geometry():
    return {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': 'geometry.' + NAME, 'texture_width': 1024, 'texture_height': 512,
                        'visible_bounds_width': 160, 'visible_bounds_height': 120, 'visible_bounds_offset': [0, 50, 0]},
        'bones': zero_bones() + ghidorah_bones()}]}


def texture():
    sheet = Image.new('RGBA', (1024, 512))
    zero = Image.open(os.path.join(ASSETS, 'textures', 'entity', 'godzilla_minus_zero.png')).convert('RGBA')
    sheet.paste(zero.resize((512, 512), Image.NEAREST), (0, 0))
    sheet.paste(Image.open(os.path.join(ASSETS, 'textures', 'entity', 'king_ghidorah.png')).convert('RGBA'), (512, 0))
    return sheet


def first(channel):
    """A channel's value at its first keyframe (the statues hold still)."""
    if isinstance(channel, list):
        return channel
    key = sorted(channel, key=float)[0]
    value = channel[key]
    return value['post'] if isinstance(value, dict) else value


def animation():
    bones = {}
    zero = load('anim', 'godzilla_minus_zero')['animations']['animation.gojira.pose_grapple']['bones']
    for name, channels in zero.items():
        bones[name] = {c: first(v) for c, v in channels.items()}
    kg = load('anim', 'king_ghidorah')['animations']['animation.king_ghidorah.pose_grapple']['bones']
    k = gp.GHIDORAH_UNIT / gp.ZERO_UNIT
    for name, channels in kg.items():
        # (his bones moved in his own units: here, scaled to Minus Zero's, as his cubes are)
        bones[PREFIX + name] = {c: [round(x * k, 4) for x in first(v)] if c == 'position' else first(v) for c, v in channels.items()}
    return {'format_version': '1.8.0', 'animations': {ANIMATION: {'loop': True, 'animation_length': 1.0, 'bones': bones}}}


def check(geo):
    """King Ghidorah's head pivots in the combined model, posed, against where grapple_pose puts them (blocks)."""
    import render_preview as rp
    import preview_grapple as pg
    bones = geo['minecraft:geometry'][0]['bones']
    pose = {name: {c: list(v) for c, v in ch.items()} for name, ch in animation()['animations'][ANIMATION]['bones'].items()}
    mats = rp.bone_matrices(bones, pose)
    by = {b['name']: b for b in bones}
    kg_bones, _, _ = rp.load_geo(pg.KG_GEO)
    kg_pose = rp.animation_pose(pg.KG_ANIM, 'animation.king_ghidorah.pose_grapple', 0.0)
    kg_mats = rp.bone_matrices(kg_bones, kg_pose)
    world = pg.model_to_world(gp.GHIDORAH_AT, gp.GHIDORAH_YAW, gp.GHIDORAH_UNIT)
    zero_world = pg.model_to_world(unit=gp.ZERO_UNIT)
    worst = 0.0
    for h in ('head_r', 'head_l', 'head_c', 'wing_hand_r', 'wing_hand_l', 'tail_r_tip'):
        want = pg.point(kg_bones, kg_mats, world, h)
        px, py, pz = by[PREFIX + h]['pivot']
        got = (zero_world @ mats[PREFIX + h] @ np.array([-px, py, pz, 1.0]))[:3]
        worst = max(worst, float(np.linalg.norm(got - want)))
    return worst


def main(out):
    global YAW_SIGN
    # (the bone's turn the right way round: whichever puts his heads where grapple_pose has them)
    errors = {}
    for sign in (1.0, -1.0):
        YAW_SIGN = sign
        errors[sign] = check(geometry())
    YAW_SIGN = min(errors, key=errors.get)
    print('King Ghidorah placed within %.3f blocks of the statue' % errors[YAW_SIGN])
    if errors[YAW_SIGN] > 0.05:
        raise SystemExit('King Ghidorah is not where the statue has him: %s' % errors)
    os.makedirs(out, exist_ok=True)
    with open(os.path.join(out, NAME + '.geo.json'), 'w') as f:
        json.dump(geometry(), f, separators=(',', ':'))
        f.write('\n')
    texture().save(os.path.join(out, NAME + '.png'))
    with open(os.path.join(out, NAME + '.animation.json'), 'w') as f:
        json.dump(animation(), f, indent=1)
    print('wrote', out)


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, 'docs', 'blockbench'))
