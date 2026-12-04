#!/usr/bin/env python3
"""
Brings a grapple pose worked on in Blockbench back into the mod: reads the combined model's project
(docs/blockbench/godzilla_vs_king_ghidorah, saved from Blockbench as a .bbmodel) and writes its grapple animation's
pose, split between the two, to tools/grapple_pose_blockbench.json, which tools/grapple_pose.py then uses for both
(Minus Zero's animation.gojira.pose_grapple, King Ghidorah's animation.king_ghidorah.pose_grapple):

    python3 tools/import_grapple_blockbench.py path/to/godzilla_vs_king_ghidorah.bbmodel
    python3 tools/make_minus_zero_animations.py && python3 tools/make_ghidorah.py --grapple-only

What it reads: each bone's rotation, position and scale at the animation's first keyframe. Blockbench keeps a Bedrock
model's keyframes turned to its own view (its x axis is the file's mirrored): rotation (-x, -y, z) and position
(-x, y, z) of what's in the files, so they're turned back. Minus Zero's bones keep their names; King Ghidorah's are
kg_<name> there, and his positions are scaled back to his own units (tools/make_grapple_blockbench.py drew him at
Minus Zero's). Only the pose comes over: the cubes, the texture and where King Ghidorah stands (the king_ghidorah bone,
the grapple statue's place) are the mod's.
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import grapple_pose as gp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'grapple_pose_blockbench.json')
ANIMATION = 'animation.godzilla_vs_king_ghidorah.grapple'
PREFIX = 'kg_'


def first_values(animator):
    """{channel: [x, y, z]} at the animator's first keyframe of each channel."""
    out = {}
    for channel in ('rotation', 'position', 'scale'):
        keys = [k for k in animator.get('keyframes', []) if k.get('channel') == channel]
        if not keys:
            continue
        key = min(keys, key=lambda k: float(k.get('time', 0)))
        point = key['data_points'][0]
        out[channel] = [float(point[axis]) for axis in 'xyz']
    return out


def to_file(channel, v):
    """Blockbench's keyframe values as the animation files have them."""
    if channel == 'rotation':
        return [-v[0], -v[1], v[2]]
    if channel == 'position':
        return [-v[0], v[1], v[2]]
    return list(v)


def read(path):
    with open(path) as f:
        project = json.load(f)
    animations = [a for a in project.get('animations', []) if a.get('name') == ANIMATION] or project.get('animations', [])
    if not animations:
        raise SystemExit('no animation in ' + path)
    zero, ghidorah = {}, {}
    k = gp.GHIDORAH_UNIT / gp.ZERO_UNIT
    for animator in animations[0].get('animators', {}).values():
        name = animator.get('name')
        if not name or animator.get('type', 'bone') != 'bone' or name == 'king_ghidorah':
            continue
        channels = {c: to_file(c, v) for c, v in first_values(animator).items()}
        if name.startswith(PREFIX):
            if 'position' in channels:
                channels['position'] = [p / k for p in channels['position']]
            ghidorah[name[len(PREFIX):]] = channels
        else:
            zero[name] = channels
    return {'zero': clean(zero), 'king_ghidorah': clean(ghidorah)}


def clean(bones):
    """Rounded; channels at rest (no turn, no move, scale 1) left out."""
    out = {}
    for name, channels in sorted(bones.items()):
        kept = {}
        for c, v in channels.items():
            rest = 1.0 if c == 'scale' else 0.0
            if any(abs(x - rest) > 1e-4 for x in v):
                kept[c] = [round(x, 4) for x in v]
        if kept:
            out[name] = kept
    return out


def main(path):
    pose = read(path)
    with open(OUT, 'w') as f:
        json.dump(pose, f, indent=1, sort_keys=True)
        f.write('\n')
    print('wrote', OUT, '(%d of Minus Zero\'s bones, %d of King Ghidorah\'s)' % (len(pose['zero']), len(pose['king_ghidorah'])))


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    main(sys.argv[1])
