#!/usr/bin/env python3
"""
Godzilla's tail whip, Minus One's and Minus Zero's, to his left and to his right: a full-body rotational sweep of his
tail, his whole body making the momentum for it (entity.TailWhip plays it, and works out where the tail is from it).

    python3 tools/make_tail_whip.py [--preview DIR]

writes animation.gojira.tail_whip_left and animation.gojira.tail_whip_right into
animations/entity/godzilla.animation.json (Minus One: 4.5 s) and animations/entity/godzilla_minus_zero.animation.json
(Minus Zero: 5.5 s, heavier: a deeper crouch, a wider stance, a bigger windup, a wider sweep, more follow-through), and
for the server, where his tail is at each tick of each (tail_whip/<model>_<side>.json): its joints (the pivot of each of
its six bones, and its tip) in blocks to his right, up and ahead of him (as GodzillaEntity.locator takes them, measured
on Minus One), each segment's thickness, his turn (degrees, clockwise) and the foot he pivots on.

Five phases, each running into the next (Minus One's times; Minus Zero's in VARIANTS):

  0.0-0.6  preparation: weight onto the foot he'll pivot on, knees bent, chest lowered, head round to what he's after,
           the idle sway of his tail dying away as its thick base lifts;
  0.6-1.4  the windup: hips, belly and shoulders twisted the other way from the sweep (shoulders further than hips),
           the arms counterbalancing, the supporting leg compressed, the other heel up, the base of the tail cocked
           the same way and the rest of it trailing in a broad S;
  1.4-2.0  rotational acceleration: pushing off, hips leading, chest and shoulders following, the tail's sweep a wave
           running down it from its base to its tip;
  2.0-3.1  the sweep: his body round through about 130 degrees (its windup to its end), the tail out flat behind him and
           low, sweeping round through some 200 degrees, its tip fastest of all; his other leg up and round, down again;
  3.1-4.5  follow-through and recovery: the hips slowing first, the tail running on past and curling round, the arms
           out to steady him, then everything back to his idle pose, a last sway down the tail.

His turn is his own (the entity's yaw: TailWhip turns him through it, about the foot he pivots on, on the server and on
every client alike, from the same clock), so the animation here is everything on top of it: the twist from his hips to
his shoulders, his lean, his legs, arms, neck and head, and the tail, whose sweep is worked out as a chain of springs
(each segment pulled after the one before it, stiff at its base and loose at its tip) driven by his hips' turn: that's
what makes the wave run down it, the tip lag and then overtake, and the follow-through overshoot.

The right whip sweeps his tail round through his right side (he turns left, anticlockwise, pivoting on his left foot);
the left whip is its mirror image. Rotations are Bedrock's (degrees; y clockwise from above, x lifting what's behind
a joint), on top of his idle pose at its start (so it starts and ends where his idle does: GeckoLib blends him in and
out of it).
"""
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'godzillaminusone')
FPS = 20
BLOCKS_PER_UNIT = 7.83 / 16.0      # GodzillaRenderer.SCALE: Minus One (Minus Zero: times his bodyScale, in the game)
TAIL = ['bone11', 'bone13', 'bone14', 'bone16', 'bone17', 'bone18']
TIP = np.array([0.0, 8.0, 134.0])  # the end of his tail (bone18's cubes reach z 134.8)
G = np.diag([-1.0, 1.0, 1.0, 1.0])
MIRROR = {'Leg': 'Leg2', 'Leg_bone': 'Leg_bone2', 'Foot': 'Foot2', 'Right_arm': 'Left_arm', 'bone': 'bone4',
          'bone2': 'bone5', 'bone3': 'bone6', 'Finger': 'Finger2'}
MIRROR.update({v: k for k, v in list(MIRROR.items())})

# Each variant: its length, its phases' ends, and how far it goes (degrees; for the right whip: + is clockwise).
VARIANTS = {
    'godzilla': dict(
        length=4.5, phases=(0.6, 1.4, 2.0, 3.1, 4.5),
        hips=[(0.0, 0.0), (0.6, 7.0), (1.4, 34.0), (2.0, -7.0), (2.55, -73.0), (3.1, -105.0), (3.6, -112.0), (4.5, -110.0)],
        shoulders=[(0.0, 0.0), (0.6, 11.0), (1.4, 48.0), (2.0, 20.0), (2.55, -56.0), (3.1, -99.0), (3.5, -117.0),
                   (4.0, -112.0), (4.5, -110.0)],
        crouch=1.0, stance=0.0, lean=1.0, follow=1.0, tail_drive=1.3),
    'godzilla_minus_zero': dict(
        length=5.5, phases=(0.8, 1.9, 2.6, 3.8, 5.5),
        hips=[(0.0, 0.0), (0.8, 8.0), (1.9, 38.0), (2.6, -8.0), (3.2, -72.0), (3.8, -104.0), (4.4, -111.0),
              (5.5, -108.0)],
        shoulders=[(0.0, 0.0), (0.8, 13.0), (1.9, 55.0), (2.6, 24.0), (3.2, -55.0), (3.8, -96.0), (4.3, -118.0),
                   (4.9, -110.0), (5.5, -108.0)],
        crouch=1.5, stance=4.0, lean=1.3, follow=1.35, tail_drive=1.55),
}


# ---------------------------------------------------------------- curves
def hermite(keys, t):
    """A smooth curve through (time, value) keys: monotone cubic (Fritsch-Carlson), flat at its ends."""
    ts = [k[0] for k in keys]
    vs = [k[1] for k in keys]
    if t <= ts[0]:
        return vs[0]
    if t >= ts[-1]:
        return vs[-1]
    n = len(keys)
    d = [(vs[i + 1] - vs[i]) / (ts[i + 1] - ts[i]) for i in range(n - 1)]
    m = [0.0] * n
    for i in range(1, n - 1):
        if d[i - 1] * d[i] > 0:
            w1 = 2 * (ts[i + 1] - ts[i]) + (ts[i] - ts[i - 1])
            w2 = (ts[i + 1] - ts[i]) + 2 * (ts[i] - ts[i - 1])
            m[i] = (w1 + w2) / (w1 / d[i - 1] + w2 / d[i])
    i = max(j for j in range(n - 1) if ts[j] <= t)
    h = ts[i + 1] - ts[i]
    s = (t - ts[i]) / h
    h00 = 2 * s ** 3 - 3 * s ** 2 + 1
    h10 = s ** 3 - 2 * s ** 2 + s
    h01 = -2 * s ** 3 + 3 * s ** 2
    h11 = s ** 3 - s ** 2
    return h00 * vs[i] + h10 * h * m[i] + h01 * vs[i + 1] + h11 * h * m[i + 1]


def phase_keys(v, values):
    """Keys at the variant's phase boundaries: values[0] at 0, then one per phase end (5)."""
    times = [0.0] + list(v['phases'])
    return list(zip(times, values))


def window(t, a, b, c, d):
    """0 before a, easing up to 1 by b, 1 until c, easing down to 0 by d."""
    if t <= a or t >= d:
        return 0.0
    if t < b:
        x = (t - a) / (b - a)
    elif t > c:
        x = (d - t) / (d - c)
    else:
        return 1.0
    return x * x * (3 - 2 * x)


# ---------------------------------------------------------------- the tail: a chain of springs
TAIL_K = [300.0, 170.0, 105.0, 66.0, 42.0, 30.0]       # (1/s^2: stiff at its base, loose at its tip)
TAIL_ZETA = 0.4
TAIL_LIMIT = 40.0                                       # (most a joint bends, degrees)
# How the droop that lowers it through the sweep is shared out down its bones (bone13 on): most of it in its middle,
# which would otherwise arch up over whatever's beside him, so it comes round low all along its length.
DROOP = [0.4, 0.35, 0.15, -0.05, -0.1]


def simulate_tail(v, hips_world, idle_rel):
    """Each segment's yaw relative to the one before it, at FPS, for the whole whip. hips_world(t): his hips' world
    yaw (degrees, clockwise); idle_rel: the idle pose's (where the tail rests, start and end)."""
    length = v['length']
    p1, p2, p3, p4, p5 = v['phases']
    dt = 1.0 / 600.0
    n = len(TAIL)
    world = np.array([hips_world(0.0) + sum(idle_rel[:i + 1]) for i in range(n)], float)
    vel = np.zeros(n)
    out = []
    steps = int(round(length / dt))
    every = int(round(600 / FPS))
    for k in range(steps + 1):
        t = k * dt
        if k % every == 0:
            rel = [world[0] - hips_world(t)] + [world[i] - world[i - 1] for i in range(1, n)]
            out.append(rel)
        # the muscles at its base: in the windup they cock it further round with him, and as he lets go they throw it
        # (for the right whip, + is clockwise: the windup's way)
        drive = v['tail_drive'] * (30.0 * window(t, 0.2, p1, p2 - 0.1, p2 + 0.15) - 34.0 * window(t, p2, p2 + 0.2, p3 + 0.2, p4))
        # its idle sway fading out as he gets ready, back in as he settles
        sway = 1.0 - window(t, 0.0, p1, p4 + 0.3, length)
        parent = hips_world(t)
        for i in range(n):
            rest = idle_rel[i] * sway + (drive * (0.6 if i == 0 else 0.4 if i == 1 else 0.15 if i == 2 else 0.0))
            k_i = TAIL_K[i]
            c_i = 2.0 * TAIL_ZETA * math.sqrt(k_i)
            acc = k_i * (parent + rest - world[i]) - c_i * vel[i]
            vel[i] += acc * dt
            world[i] += vel[i] * dt
            parent = world[i]
    out = np.array(out[:int(round(length * FPS)) + 1])
    out = np.clip(out, -TAIL_LIMIT - 10.0, TAIL_LIMIT + 10.0)
    # its last moments eased exactly onto the idle pose (where GeckoLib blends him back into his idle)
    n_frames = len(out)
    for f in range(n_frames):
        t = f / FPS
        w = window(t, 0.0, 0.0001, length - 0.45, length)   # (1 until the last 0.45 s, then down to 0)
        out[f] = np.array(idle_rel) + (out[f] - np.array(idle_rel)) * w
    # bends past TAIL_LIMIT softly clamped
    return np.sign(out) * np.minimum(np.abs(out), TAIL_LIMIT + 4.0 * np.tanh((np.abs(out) - TAIL_LIMIT) / 4.0).clip(0))


# ---------------------------------------------------------------- the pose
def whip_pose(v, t, tail_rel, idle, droop=0.0):
    """His pose at time t of the right whip (Bedrock rotations, degrees; positions in model units)."""
    p1, p2, p3, p4, p5 = v['phases']
    length = v['length']
    c = v['crouch']
    hips = hermite(v['hips'], t)
    shoulders = hermite(v['shoulders'], t)
    twist = shoulders - hips                          # (the shoulders' lead or lag on his hips)
    pose = {}

    def put(bone, rot=None, pos=None):
        b = pose.setdefault(bone, {})
        base = idle.get(bone, {}).get('rotation', [0.0, 0.0, 0.0])
        if rot is not None:
            b['rotation'] = [base[0] + rot[0], base[1] + rot[1], base[2] + rot[2]]
        if pos is not None:
            b['position'] = list(pos)

    # how low he crouches, how far he leans over, his weight on the foot he pivots on (his left: + to his left)
    crouch = hermite(phase_keys(v, [0.0, 1.0, 1.6, 0.9, 0.6, 0.0]), t) * c
    lean = hermite(phase_keys(v, [0.0, 4.0, 6.0, 9.0, 7.0, 0.0]), t) * v['lean']
    shift = hermite(phase_keys(v, [0.0, 2.0, 3.0, 1.0, 0.5, 0.0]), t)
    put('Root', rot=[0.0, 0.0, -1.5 * shift], pos=[0.0, -0.9 * crouch, 0.0])
    put('Body', rot=[lean, 0.0, 1.0 * shift])
    # the twist up his spine: belly a share, chest the rest; the chest lowered a little, shoulders rolled into it
    put('Metalbody', rot=[1.5 * crouch, 0.4 * twist, -0.08 * twist])
    put('Chest', rot=[2.0 * crouch, 0.6 * twist, -0.12 * twist])
    # his head round on what he's after (to his right) in the preparation and windup, chin down, then leading into the
    # sweep, then back round to it as he settles
    look = hermite(phase_keys(v, [0.0, 38.0, 52.0, 10.0, -22.0, 0.0]), t) - 0.6 * twist
    look = max(-60.0, min(60.0, look))
    chin = hermite(phase_keys(v, [0.0, 7.0, 9.0, 5.0, 3.0, 0.0]), t)
    put('Neck', rot=[0.4 * chin, 0.35 * look, 0.0])
    put('neck2', rot=[0.3 * chin, 0.35 * look, 0.0])
    put('Head', rot=[0.3 * chin, 0.30 * look, -0.05 * look])
    jaw = 6.0 * window(t, p3, p3 + 0.25, p4 - 0.3, p4 + 0.2)
    put('Jew', rot=[jaw, 0.0, 0.0])
    # arms: drawn in as he gets ready; in the windup (turning right) the left forward and the right back, the other way
    # round through the sweep; out to the sides to steady him as he slows
    swing = hermite(phase_keys(v, [0.0, 6.0, 26.0, -10.0, -30.0, 0.0]), t)
    out = 14.0 * window(t, p4 - 0.2, p4 + 0.3, p4 + 0.7, length)
    tuck = 8.0 * window(t, 0.0, p1, p3, p4)
    put('Right_arm', rot=[swing, 0.0, -out + 0.5 * tuck])
    put('Left_arm', rot=[-swing, 0.0, out - 0.5 * tuck])
    for fore, side in (('bone', 1.0), ('bone4', -1.0)):
        put(fore, rot=[-10.0 * window(t, 0.0, p1, p4, length) - 6.0 * window(t, p2, p3, p4, p4 + 0.4), 0.0, 0.0])
    for claw in ('bone3', 'bone6', 'Finger', 'Finger2'):
        put(claw, rot=[14.0 * window(t, 0.0, p1, p4 + 0.4, length), 0.0, 0.0])
    # legs: knees bent with his crouch; his left (the pivot) compressing in the windup and pushing off; his right heel
    # up in the windup, the leg lifted and swung round through the fastest of the sweep and put down again
    lift = window(t, p3 - 0.15, p3 + 0.15, p4 - 0.45, p4 - 0.05)
    bend = crouch * 6.0
    press = hermite(phase_keys(v, [0.0, 2.0, 7.0, 2.0, 1.0, 0.0]), t)
    heel = 10.0 * window(t, p1 - 0.1, p2 - 0.2, p2 + 0.1, p3 + 0.1)
    put('Leg2', rot=[-bend - press, -v['stance'], -1.0 * v['stance']])
    put('Leg_bone2', rot=[2.0 * (bend + press), 0.0, 0.0])
    put('Foot2', rot=[-(bend + press), 0.0, 0.0])
    put('Leg', rot=[-bend - 24.0 * lift, v['stance'], 1.0 * v['stance'] + 6.0 * lift])
    put('Leg_bone', rot=[2.0 * bend + 34.0 * lift, 0.0, 0.0])
    put('Foot', rot=[-bend + heel + 8.0 * lift, 0.0, 0.0])
    # the tail: its sweep (the springs), its thick base lifted off the ground, its outer half kept low
    up = hermite(phase_keys(v, [0.0, 4.0, 7.0, 4.0, 3.0, 0.0]), t)
    pitch = [up, -0.3 * up - DROOP[0] * droop, -DROOP[1] * droop, -DROOP[2] * droop, -DROOP[3] * droop, -DROOP[4] * droop]
    for i, bone in enumerate(TAIL):
        base = idle.get(bone, {}).get('rotation', [0.0, 0.0, 0.0])
        pose[bone] = {'rotation': [base[0] + pitch[i], float(tail_rel[i]), base[2]]}
    return pose, hips


def mirrored(pose):
    """The left whip from the right: his left and right swapped, every turn and lean the other way."""
    out = {}
    for bone, ch in pose.items():
        m = {}
        if 'rotation' in ch:
            x, y, z = ch['rotation']
            m['rotation'] = [x, -y, -z]
        if 'position' in ch:
            x, y, z = ch['position']
            m['position'] = [-x, y, z]
        out[MIRROR.get(bone, bone)] = m
    return out


# ---------------------------------------------------------------- the clips and the tail's path
# How high the tip of his tail is to be (blocks, on Minus One), through the whip: at its idle height at the ends, a
# little lower in the windup (close to the ground as it's cocked), and down near the ground through the sweep, so it
# goes through what's built, and through whoever's standing there, as it comes round.
def tip_height(v, t, rest):
    return hermite(phase_keys(v, [rest, rest - 1.0, rest - 3.0, 2.4, 2.2, rest]), t)


def frames(v, idle, geo_bones):
    length = v['length']
    hips_world = lambda t: hermite(v['hips'], t)        # noqa: E731
    idle_rel = [idle.get(b, {}).get('rotation', [0, 0, 0])[1] for b in TAIL]
    tail = simulate_tail(v, hips_world, idle_rel)
    n = int(round(length * FPS))
    rest = joints(geo_bones, whip_pose(v, 0.0, tail[0], idle)[0])[-1][1]
    out = []
    for f in range(n + 1):
        t = f / FPS
        rel = tail[min(f, len(tail) - 1)]
        want = tip_height(v, t, rest)
        # the droop of its outer half that puts its tip there (bisection: lower as it droops)
        lo, hi = -30.0, 70.0
        for _ in range(26):
            mid = 0.5 * (lo + hi)
            if joints(geo_bones, whip_pose(v, t, rel, idle, mid)[0])[-1][1] > want:
                lo = mid
            else:
                hi = mid
        pose, hips = whip_pose(v, t, rel, idle, 0.5 * (lo + hi))
        out.append((t, pose, hips))
    return out


def clip(fr, length, mirror):
    bones = {}
    for t, pose, _ in fr:
        p = mirrored(pose) if mirror else pose
        key = ('%.2f' % t).rstrip('0').rstrip('.') if t else '0.0'
        for bone, ch in p.items():
            for c, val in ch.items():
                bones.setdefault(bone, {}).setdefault(c, {})[key] = [round(float(x), 3) for x in val]
    return {'animation_length': length, 'bones': bones}


def joints(geo_bones, pose):
    """The tail's joints (its bones' pivots, then its tip) in blocks right, up and ahead of him (Minus One's size)."""
    mats = rp.bone_matrices(geo_bones, pose)
    by = {b['name']: b for b in geo_bones}
    pts = []
    for b in TAIL:
        pts.append((G @ mats[b] @ G @ np.append(by[b]['pivot'], 1.0))[:3])
    pts.append((G @ mats[TAIL[-1]] @ G @ np.append(TIP, 1.0))[:3])
    k = BLOCKS_PER_UNIT
    return [[round(float(-p[0] * k), 3), round(float(p[1] * k), 3), round(float(-p[2] * k), 3)] for p in pts]


def radii(geo_bones):
    by = {b['name']: b for b in geo_bones}
    out = []
    for b in TAIL:
        cubes = by[b].get('cubes', [])
        w = max((max(c['size'][0], c['size'][1]) for c in cubes), default=4.0)
        out.append(round(w * 0.5 * BLOCKS_PER_UNIT, 3))
    return out


def pivot_foot(geo_bones, mirror):
    """The foot he pivots on (his left in the right whip), blocks right, up and ahead of him."""
    by = {b['name']: b for b in geo_bones}
    p = by['Foot' if mirror else 'Foot2']['pivot']
    k = BLOCKS_PER_UNIT
    return [round(-p[0] * k, 3), 0.0, round(-p[2] * k, 3)]


def main(argv):
    for model, v in VARIANTS.items():
        anim_path = os.path.join(ASSETS, 'animations', 'entity', model + '.animation.json')
        geo_path = os.path.join(ASSETS, 'geo', 'entity', model + '.geo.json')
        geo_bones = json.load(open(geo_path))['minecraft:geometry'][0]['bones']
        raw = open(anim_path).read()
        data = json.loads(raw)
        idle = rp.animation_pose(anim_path, 'animation.gojira.idle', 0.0)
        fr = frames(v, idle, geo_bones)
        os.makedirs(os.path.join(ASSETS, 'tail_whip'), exist_ok=True)
        for side, mirror in (('right', False), ('left', True)):
            data['animations']['animation.gojira.tail_whip_' + side] = clip(fr, v['length'], mirror)
            turn = [round((-h if mirror else h), 3) for _, _, h in fr]
            path = []
            for _, pose, _ in fr:
                path.append(joints(geo_bones, mirrored(pose) if mirror else pose))
            table = {'model': model, 'side': side, 'ticks': len(fr) - 1, 'seconds': v['length'],
                     'phases': list(v['phases']), 'turn': turn, 'pivot': pivot_foot(geo_bones, mirror),
                     'radius': radii(geo_bones), 'joints': path}
            with open(os.path.join(ASSETS, 'tail_whip', model + '_' + side + '.json'), 'w') as f:
                json.dump(table, f, separators=(',', ':'))
                f.write('\n')
        with open(anim_path, 'w') as f:
            if '\n' in raw.strip():
                json.dump(data, f, indent=1)
            else:
                json.dump(data, f, separators=(',', ':'))
            f.write('\n')
        print(model, 'tail whip:', len(fr), 'frames each side')
    if '--preview' in argv:
        preview(argv[argv.index('--preview') + 1])


def preview(out):
    """Frame sheets of each (from above and from his side), the tail's path drawn from above."""
    from PIL import Image
    os.makedirs(out, exist_ok=True)
    for model, v in VARIANTS.items():
        anim_path = os.path.join(ASSETS, 'animations', 'entity', model + '.animation.json')
        geo_path = os.path.join(ASSETS, 'geo', 'entity', model + '.geo.json')
        tex = os.path.join(ASSETS, 'textures', 'entity', model + '.png')
        if not os.path.exists(tex):
            tex = os.path.join(ASSETS, 'textures', 'entity', 'godzilla.png')
        for side in ('right',):
            table = json.load(open(os.path.join(ASSETS, 'tail_whip', model + '_' + side + '.json')))
            ts = [0.0] + list(v['phases'])
            ts = sorted(set([round(x, 2) for x in ts] + [round((a + b) / 2, 2) for a, b in zip(ts, ts[1:])]))
            for view, cam in (('above', {'eye': (0.0, 260.0, 1.0), 'target': (0.0, 0.0, 0.0), 'fov': 70}),
                              ('side', {'eye': (-230.0, 60.0, 30.0), 'target': (0.0, 40.0, 30.0), 'fov': 60})):
                frames_ = []
                for t in ts:
                    pose = rp.animation_pose(anim_path, 'animation.gojira.tail_whip_' + side, t)
                    turn = table['turn'][min(int(round(t * FPS)), len(table['turn']) - 1)]
                    pose.setdefault('Root', {})
                    r = pose['Root'].get('rotation', [0, 0, 0])
                    pose['Root']['rotation'] = [r[0], r[1] + turn, r[2]]
                    tmp = os.path.join(out, '_f.png')
                    rp.render(geo_path, tex, tmp, size=300, pose=pose, camera=cam)
                    frames_.append(Image.open(tmp).convert('RGB'))
                    os.remove(tmp)
                sheet = Image.new('RGB', (300 * len(frames_), 300))
                for i, f in enumerate(frames_):
                    sheet.paste(f, (300 * i, 0))
                sheet.save(os.path.join(out, '%s_tail_whip_%s_%s.png' % (model, side, view)))
    print('previews in', out)


if __name__ == '__main__':
    main(sys.argv[1:])
