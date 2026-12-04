#!/usr/bin/env python3
"""
The grapple statues: Godzilla Minus Zero and King Ghidorah wrestling, seen from low down in front of them. Three
statues share these two poses: Minus Zero's on its own (godzillaminusone:minus_zero_pose_grapple_roar), King Ghidorah's
on its own (king_ghidorah_pose_grapple), and both together (minus_zero_pose_grapple: Minus Zero's statue, which sets
King Ghidorah's in place behind him).

Minus Zero stands upright in the middle, his legs braced wide and his chest square on to you. He stretches his neck
up between King Ghidorah's two highest heads, chin tipped back and snout turned a little to your left, jaws wide in a
roar: his head rises above all three of King Ghidorah's. His arms are bent at different heights, wrestling against the
coils: on your left his forearm angles up, its claw behind King Ghidorah's leftmost head; on your right his elbow sticks
out and his forearm folds in across his belly, over the neck just behind King Ghidorah's lowest head.

King Ghidorah is wrapped round him from behind and from both sides, his body low behind him on your left, his wings
spread high and wide behind them both (framing them, their tips sweeping down the sides and hooking in towards Minus
Zero's legs), his tails coiled forward round Minus Zero's legs. His three heads make a broad, upside-down triangle, each
attacking from its own side, each firing its gravity beam (client.render.KingGhidorahStatueRenderer):

    upper left   his right neck arches up behind Minus Zero's raised arm and bends in: the head beside Minus Zero's
                 shoulder, snout turned right, jaw dropped; its beam nearly level, to the right across his upper chest
    upper right  his left neck in a high loop on your right: the head reaches in over Minus Zero's other shoulder,
                 snout tilted down and left; its beam diagonally down to the left, crossing the first in front of him
    lower centre his middle neck sweeps in from your right beneath Minus Zero's bent arm: the head across his upper
                 belly, almost in profile, jaws to the left; its beam straight to the left, below the other two

Used by tools/make_minus_zero_animations.py (Minus Zero's pose, animation.gojira.pose_grapple: zero_pose(), its arms
solved here to reach their places) and tools/make_ghidorah.py (King Ghidorah's, animation.king_ghidorah.pose_grapple:
his necks, heads and tails solved here to follow paths round Minus Zero's posed body). Both stand in one frame: Minus
Zero's, in blocks, x to his left (your right), y up, z towards you (the way he faces); King Ghidorah at GHIDORAH_AT in
it, turned GHIDORAH_YAW degrees (Minecraft's yaw: positive turns him to his right, your left; entity.GodzillaStatueEntity
places him so). tools/preview_grapple.py pictures all three.
"""
import json
import math
import os

# blocks per model unit: Minus Zero (GodzillaRenderer.SCALE * GodzillaMinusZeroEntity.SCALE / 16) and King Ghidorah
# (KingGhidorahEntity.UNIT: as tall as Minus Zero)
ZERO_UNIT = 7.83 * 2.0 / 16.0
GHIDORAH_UNIT = 92.7 * 7.83 / 16.0 * 2.0 / 105.5

# where King Ghidorah stands in Minus Zero's frame (blocks): behind him, a little to your left; turned a little towards
# your right (his left side forward), so his body shows low on your left
GHIDORAH_AT = (-3.0, 0.0, -14.0)
GHIDORAH_YAW = -12.0

# Minus Zero: his pose (degrees) apart from his arms, then where his arms reach (elbow, then wrist: blocks, his frame)
ZERO_BASE = {
    # upright, leaning a little back (his stance leans forward), square on
    'Body': [-9.0, 0.0, 0.0],
    'Metalbody': [-3.0, 0.0, 0.0],
    'Chest': [0.0, 0.0, 0.0],
    # his neck stretched up, chin tipped back, snout turned a little to your left, jaws wide
    'Neck': [-26.0, 4.0, 0.0],
    'neck2': [-12.0, 4.0, 0.0],
    'Head': [-12.0, 10.0, 0.0],
    # (the lower jaw dropped below level: from low down in front you see up into his mouth, under his upper jaw)
    'Jew': [50.0, 0.0, 0.0],
    # legs braced wide (his feet turned back level)
    'Leg': [-4.0, 0.0, 13.0],
    'Foot': [0.0, 0.0, -13.0],
    'Leg2': [-4.0, 0.0, -13.0],
    'Foot2': [0.0, 0.0, 13.0],
}
ZERO_ARMS = {
    # his right (your left): elbow out and down, forearm angled up behind King Ghidorah's upper left head
    'r': ((-21.0, 56.0, 13.0), (-24.5, 65.5, 11.0)),
    # his left (your right): elbow sticking out, forearm folded in across his belly
    'l': ((21.0, 54.0, 14.0), (11.0, 51.0, 19.5)),
}
ARM_BONES = {'r': ('Right_arm', 'bone', 'bone2'), 'l': ('Left_arm', 'bone4', 'bone5')}


# The pose as last worked on in Blockbench (tools/import_grapple_blockbench.py brings it over from the combined model,
# docs/blockbench): when it's there, it's the grapple's pose for both of them, and the poses worked out below are not.
BLOCKBENCH_POSE = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'grapple_pose_blockbench.json')


def blockbench_pose():
    """{'zero': {bone: {channel: [x, y, z]}}, 'king_ghidorah': {...}} from Blockbench, or None."""
    if not os.path.exists(BLOCKBENCH_POSE):
        return None
    with open(BLOCKBENCH_POSE) as f:
        return json.load(f)


def zero_channels():
    """Minus Zero's pose: {bone: {channel: [x, y, z]}} (rotations in degrees; positions, as Blockbench's, in his units)."""
    bb = blockbench_pose()
    if bb is not None:
        return {bone: {c: list(v) for c, v in channels.items()} for bone, channels in bb['zero'].items()}
    return {bone: {'rotation': rot} for bone, rot in zero_pose().items()}


def zero_world():
    """Minus Zero's model space (render_preview's: x negated, units) to his frame (blocks)."""
    import numpy as np
    M = np.eye(4)
    M[:3, :3] = np.diag([-1.0, 1.0, -1.0]) * ZERO_UNIT
    return M


def zero_pose():
    """Minus Zero's pose: {bone: [x, y, z] degrees}, his arms turned to reach their places (ZERO_ARMS)."""
    import os
    import numpy as np
    import render_preview as rp
    geo = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'src', 'main', 'resources', 'assets',
                       'godzillaminusone', 'geo', 'entity', 'godzilla_minus_zero.geo.json')
    bones, _, _ = rp.load_geo(geo)
    pose = {k: {'rotation': list(v)} for k, v in ZERO_BASE.items()}
    W = zero_world()
    for side, (elbow, wrist) in ZERO_ARMS.items():
        shoulder, fore, hand = ARM_BONES[side]
        for _ in range(3):
            _solve_at(bones, pose, W, shoulder, fore, elbow, (0, 1, 2), rp, np)
            _solve_at(bones, pose, W, fore, hand, wrist, (0, 1), rp, np)
        if REPORT:
            by = {b['name']: b for b in bones}
            px, py, pz = by[hand]['pivot']
            got = (W @ rp.bone_matrices(bones, pose)[hand] @ np.array([-px, py, pz, 1.0]))[:3]
            print('arm', side, 'wrist off by %.1f blocks' % float(np.linalg.norm(got - np.asarray(wrist))))
    return {k: [round(float(a), 3) for a in v['rotation']] for k, v in pose.items()}


def _solve_at(bones, pose, W, bone, child, target, axes, rp, np, iters=16):
    """Turn {@code bone} (adding to the rotation axes given) so {@code child}'s pivot, through W, lands on target."""
    by = {b['name']: b for b in bones}
    px, py, pz = by[child]['pivot']
    target = np.asarray(target, float)
    rot = pose.setdefault(bone, {}).setdefault('rotation', [0.0, 0.0, 0.0])

    def at():
        return (W @ rp.bone_matrices(bones, pose)[child] @ np.array([-px, py, pz, 1.0]))[:3]

    for _ in range(iters):
        f0 = at() - target
        if np.linalg.norm(f0) < 0.05:
            break
        J = []
        for k in axes:
            rot[k] += 1.0
            J.append(at() - target - f0)
            rot[k] -= 1.0
        J = np.stack(J, 1)
        # (a little damping keeps it from twisting far for a small gain)
        step = np.linalg.solve(J.T @ J + 0.05 * np.eye(len(axes)), -J.T @ f0)
        step = np.clip(step, -20.0, 20.0)
        for k, s in zip(axes, step):
            rot[k] += float(s)


# ---------------------------------------------------------------- King Ghidorah's necks and tails, round him
# Paths (Minus Zero's frame, blocks) each chain is laid along: from its base (where it is), through these points; each
# segment's far end is put on the path at the segment's own length along it. A head then turns to look at its point
# (and so its beam goes that way: from its mouth, the way its head faces).
NECK_PATHS = {
    # his right neck (upper left): up behind Minus Zero's raised arm on your left, then bending in: the head beside
    # his shoulder, in front of his claw
    'r': [(-20.0, 58.0, 0.0), (-25.5, 65.0, 15.0)],
    # his left neck (upper right): up in a high loop on your right, the head reaching in over Minus Zero's left shoulder
    'l': [(16.0, 64.0, -6.0), (23.0, 75.0, 3.0), (19.0, 74.0, 12.0)],
    # his middle neck (lower centre): round Minus Zero's left side (your right), low, then in under his bent arm, the
    # head across his upper belly
    'c': [(19.0, 48.0, 0.0), (18.0, 51.0, 13.0), (12.0, 53.0, 20.0)],
}
# where each head looks: snout right, nearly level, across his upper chest; down and left over his chest, crossing it;
# straight to the left, across his belly
HEAD_LOOKS = {'r': (40.0, 64.0, 18.0), 'l': (-40.0, 36.0, 34.0), 'c': (-50.0, 53.0, 21.0)}
TAIL_PATHS = {
    # his tails coiled forward round Minus Zero: his right one out round your left and across in front of Minus Zero's
    # waist, his left one round his left leg (your right) and in front of his shins
    'r': [(-27.0, 14.0, -6.0), (-29.0, 13.0, 10.0), (-17.0, 24.0, 20.0), (2.0, 31.0, 20.0)],
    'l': [(18.0, 16.0, -14.0), (26.0, 10.0, 2.0), (18.0, 8.0, 15.0), (4.0, 8.0, 17.0)],
}


def _world():
    """King Ghidorah's model space (render_preview's: x negated, units) to Minus Zero's frame (blocks), and back."""
    import numpy as np
    a = math.radians(180.0 - GHIDORAH_YAW)
    R = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
    M = np.eye(4)
    M[:3, :3] = R * GHIDORAH_UNIT
    M[:3, 3] = GHIDORAH_AT
    return M, np.linalg.inv(M)


def _along(start, points, lengths):
    """Points on the polyline from start through points, at the cumulative lengths given (past its end: carried on)."""
    import numpy as np
    pts = [np.asarray(start, float)] + [np.asarray(p, float) for p in points]
    seg = [np.linalg.norm(b - a) for a, b in zip(pts, pts[1:])]
    out = []
    total = 0.0
    for L in lengths:
        total += L
        d = total
        for i, s in enumerate(seg):
            if d <= s or i == len(seg) - 1:
                f = d / s if s > 1e-9 else 0.0
                out.append(pts[i] + (pts[i + 1] - pts[i]) * f)
                break
            d -= s
    return out


def _solve(bones, pose, chain, nxt, targets, rp, np, iters=12):
    """Turn each bone of a chain (adding to its x and y rotations) so the next one's pivot lands on its target."""
    by = {b['name']: b for b in bones}

    def pivot(M, name):
        px, py, pz = by[name]['pivot']
        return (M[name] @ np.array([-px, py, pz, 1.0]))[:3]

    for i, bone in enumerate(chain):
        child = chain[i + 1] if i + 1 < len(chain) else nxt
        target = targets[i]
        rot = pose.setdefault(bone, {}).setdefault('rotation', [0.0, 0.0, 0.0])
        for _ in range(iters):
            f0 = pivot(rp.bone_matrices(bones, pose), child) - target
            if np.linalg.norm(f0) < 0.05:
                break
            J = []
            for k in (0, 1):
                rot[k] += 1.0
                J.append(pivot(rp.bone_matrices(bones, pose), child) - target - f0)
                rot[k] -= 1.0
            J = np.stack(J, 1)
            step = np.clip(np.linalg.lstsq(J, -f0, rcond=None)[0], -25.0, 25.0)
            rot[0] += float(step[0])
            rot[1] += float(step[1])


def ghidorah_channels():
    """King Ghidorah's pose from Blockbench ({bone: {channel: [x, y, z]}}), or None: then it's worked out (statue_grapple
    in tools/make_ghidorah.py, and solve_ghidorah)."""
    bb = blockbench_pose()
    return None if bb is None else {bone: {c: list(v) for c, v in channels.items()} for bone, channels in bb['king_ghidorah'].items()}


def solve_ghidorah(bones, pose):
    """King Ghidorah's necks, heads and tails in the grapple: laid along their paths round Minus Zero (in place)."""
    import numpy as np
    import render_preview as rp
    W, Winv = _world()
    by = {b['name']: b for b in bones}

    def rest_len(a, b):
        pa, pb = np.array(by[a]['pivot'], float), np.array(by[b]['pivot'], float)
        return float(np.linalg.norm(pb - pa)) * GHIDORAH_UNIT

    def to_model(p):
        return (Winv @ np.append(np.asarray(p, float), 1.0))[:3]

    def world_pivot(name):
        M = rp.bone_matrices(bones, pose)
        px, py, pz = by[name]['pivot']
        return (W @ M[name] @ np.array([-px, py, pz, 1.0]))[:3]

    for h, path in NECK_PATHS.items():
        chain = ['neck_%s_%d' % (h, i) for i in range(1, 9)]
        nodes = chain + ['head_' + h]
        lengths = [rest_len(a, b) for a, b in zip(nodes, nodes[1:])]
        targets = [to_model(p) for p in _along(world_pivot(chain[0]), path, lengths)]
        _solve(bones, pose, chain, 'head_' + h, targets, rp, np)
        if REPORT:
            print('neck', h, 'end off by %.1f blocks' % float(np.linalg.norm(world_pivot('head_' + h) - (W @ np.append(targets[-1], 1.0))[:3])))
        # the head turned to look at its point (its mouth on the line to it)
        head = world_pivot('head_' + h)
        look = np.asarray(HEAD_LOOKS[h], float)
        reach = rest_len('head_' + h, 'mouth_' + h)
        aim = head + (look - head) / np.linalg.norm(look - head) * reach
        _solve(bones, pose, ['head_' + h], 'mouth_' + h, [to_model(aim)], rp, np)
    for s, path in TAIL_PATHS.items():
        chain = ['tail_%s_%d' % (s, i) for i in range(1, 11)]
        nodes = chain + ['tail_%s_tip' % s]
        lengths = [rest_len(a, b) for a, b in zip(nodes, nodes[1:])]
        targets = [to_model(p) for p in _along(world_pivot(chain[0]), path, lengths)]
        _solve(bones, pose, chain, nodes[-1], targets, rp, np)
        if REPORT:
            print('tail', s, 'tip off by %.1f blocks' % float(np.linalg.norm(world_pivot(nodes[-1]) - (W @ np.append(targets[-1], 1.0))[:3])))
    return pose


REPORT = False
