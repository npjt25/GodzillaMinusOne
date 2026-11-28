#!/usr/bin/env python3
"""
The coiled grapple statue (entity.GrappleStatue): Godzilla Minus Zero and King Ghidorah posed together, as on the
1991 poster's composition: Minus Zero upright at the middle, square on to you, leaning a little back, his head up and
jaws wide in a roar, his bent arms braced against King Ghidorah's necks; King Ghidorah pressed against his lower
left (as you look at them), his three necks winding round Minus Zero's body -- two heads either side of his shoulders,
the third across his belly, facing left -- his wings raised behind them both in a towering U, his tails curled round
their legs.

Used by tools/make_minus_zero_animations.py (Minus Zero's pose, animation.gojira.pose_grapple) and
tools/make_ghidorah.py (King Ghidorah's, animation.king_ghidorah.pose_grapple: his necks and tails solved here to
follow paths round Minus Zero's posed body). Both statues stand in one frame: Minus Zero's, in blocks, x to his left
(your right), y up, z towards you (the way he faces); King Ghidorah at GHIDORAH_AT in it, turned GHIDORAH_YAW degrees
(Minecraft's yaw: positive turns him to his right, your left... see entity.GrappleStatue, which places him so).
"""
import math

# blocks per model unit: Minus Zero (GodzillaRenderer.SCALE * GodzillaMinusZeroEntity.SCALE / 16) and King Ghidorah
# (KingGhidorahEntity.UNIT: as tall as Minus Zero)
ZERO_UNIT = 7.83 * 2.0 / 16.0
GHIDORAH_UNIT = 92.7 * 7.83 / 16.0 * 2.0 / 105.5

# where King Ghidorah stands in Minus Zero's frame (blocks), and how he's turned from Minus Zero's facing (yaw, degrees)
GHIDORAH_AT = (19.0, 0.0, -20.0)
GHIDORAH_YAW = 25.0


def zero_pose():
    """Minus Zero's pose: {bone: [x, y, z] degrees}."""
    return {
        # upright, leaning a little back (his stance leans forward), square on
        'Body': [-14.0, 0.0, 0.0],
        'Metalbody': [-6.0, 0.0, 0.0],
        'Chest': [-6.0, 0.0, 0.0],
        # head up, jaws wide: roaring
        'Neck': [-12.0, 0.0, 0.0],
        'neck2': [-10.0, 0.0, 0.0],
        'Head': [-26.0, 0.0, 0.0],
        'Jew': [38.0, 0.0, 0.0],
        # arms bent, braced against the necks: his right (your left) out and down onto the neck by his side, his left
        # (your right) across onto the one round his belly
        'Right_arm': [-20.0, 0.0, 38.0],
        'bone': [-55.0, 0.0, 0.0],
        'bone2': [-10.0, 0.0, 0.0],
        'Left_arm': [-35.0, 0.0, -30.0],
        'bone4': [-60.0, 0.0, 0.0],
        'bone5': [-10.0, 0.0, 0.0],
        # standing his ground, feet apart
        'Leg': [-6.0, 0.0, 6.0],
        'Leg2': [4.0, 0.0, -6.0],
    }


# ---------------------------------------------------------------- King Ghidorah's necks and tails, round him
# Paths (Minus Zero's frame, blocks) each chain is laid along: from its base (where it is), through these points; each
# segment's far end is put on the path at the segment's own length along it. A head then turns to look at its point.
NECK_PATHS = {
    # his right neck: up behind Minus Zero's right shoulder (your left), round it, the head beside it looking out ahead
    'r': [(-8.0, 62.0, -20.0), (-21.0, 70.0, -12.0), (-27.0, 76.0, 0.0), (-28.0, 78.0, 10.0)],
    # his left neck: up by Minus Zero's left shoulder (your right), the head beside it
    'l': [(26.0, 64.0, -14.0), (26.0, 72.0, -2.0), (24.0, 76.0, 8.0)],
    # his middle neck: down round Minus Zero's left side, low, out in front of his belly, the head across it
    'c': [(22.0, 48.0, -8.0), (22.0, 44.0, 10.0), (12.0, 43.0, 26.0)],
}
HEAD_LOOKS = {'r': (-42.0, 82.0, 30.0), 'l': (32.0, 78.0, 28.0), 'c': (-30.0, 44.0, 30.0)}
TAIL_PATHS = {
    # his tails curled round their legs: his right one round in front of Minus Zero's shins, his left one round the
    # back and out by his left foot
    'r': [(4.0, 18.0, -22.0), (-14.0, 12.0, -12.0), (-20.0, 8.0, 6.0), (-8.0, 6.0, 18.0), (8.0, 6.0, 20.0)],
    'l': [(30.0, 18.0, -26.0), (36.0, 12.0, -10.0), (32.0, 8.0, 8.0), (20.0, 6.0, 18.0)],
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
