#!/usr/bin/env python3
"""
Godzilla Minus Zero's double atomic breath, from his first beam's dying down to the end of his second: one firing pose,
held right through (animation.gojira.charge_zero, 17.2 to 25.1667 s; all else in the clip is left as it is).

    python3 tools/make_double_breath.py [--check]

What was wrong with it: tools/retarget_bedrock.py's surge_pose had his second beam played as the add-on's whole flare,
rear-back and fire over again, 19.7 to 21 s. He stood up out of his firing crouch, jaws shut on the beam still pouring out
of them, his head swung through 40 degrees, and dropped back into the crouch as the second beam went off.

Now he never leaves the pose his first beam has him in (as it is at HELD). Everything below is laid on top of it: how far
his head's carried forward and up along his line of fire (CARRY, model units), how his torso and chest lean (LEAN,
degrees), how far his head nods (NOD), his jaw, his arms. His neck's two joints are solved for where his head is to be,
and his head's own turned back by all that the joints under it have been, so it stays on its aim; the beam (bone B) is
turned back by his nod, so that it goes on pointing where the game's own beam does, and is drawn thinner as the first dies.
His hips, legs and feet aren't moved at all.

The times go by GodzillaEntity: CHARGE_BLAST_TICK (his first beam's blast, 17.2 here less the blend), SURGE_TICK (his second beam: SURGE).
"""
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402
import retarget_bedrock as rb  # noqa: E402

ASSETS = rb.ASSETS
FILE = os.path.join(ASSETS, 'animations/entity/godzilla_minus_zero.animation.json')
GEO = os.path.join(ASSETS, 'geo/entity/godzilla_minus_zero.geo.json')
CLIP = 'animation.gojira.charge_zero'
FROM, HELD, SURGE, TO = 17.2, 19.1667, 20.9167, 25.1667
# (he's back in exactly the pose his recovery starts from by TO, and has left his first beam's alone till FROM)

# (seconds: value; smooth between)
WEAK, FINS, BRACED, COMPRESS, THRUST = 18.9, 19.2, 20.55, 20.72, 20.79
CARRY = {FROM: (0, 0), WEAK: (0.5, -0.6), FINS: (0.4, -0.6), BRACED: (-2.2, -0.6), COMPRESS: (-3.4, -0.4), THRUST: (-2.9, -0.4),
         SURGE + 0.01: (6.0, -0.6), SURGE + 0.11: (1.2, 0.5), SURGE + 0.26: (1.8, -0.2), SURGE + 0.6: (0.9, 0.0), 24.7: (0.9, 0.0), TO: (0, 0)}
LEAN = {'Body': {FROM: 0, WEAK: 2.2, FINS: 2.0, BRACED: -2.0, COMPRESS: -3.0, SURGE - 0.05: 5.5, SURGE + 0.05: 5.0, SURGE + 0.14: 1.0, SURGE + 0.4: 2.5,
                 24.6: 2.0, TO: 0},
        'Chest': {FROM: 0, WEAK: 1.5, FINS: 1.0, BRACED: -4.0, COMPRESS: -5.0, THRUST: -4.0, SURGE - 0.02: 5.0, SURGE + 0.05: 5.5, SURGE + 0.16: 0.5,
                  SURGE + 0.4: 2.0, 24.6: 1.5, TO: 0}}
NOD = {FROM: 0, WEAK: 3.0, FINS: 3.0, BRACED: 1.0, COMPRESS: 0.0, SURGE + 0.02: 1.0, SURGE + 0.12: -2.0, SURGE + 0.4: 0.0, TO: 0}
# (his jaw, against HELD's: wide all the way through)
JAW = {WEAK: -4.0, FINS: -4.0, BRACED: -1.0, COMPRESS: -1.0, SURGE - 0.02: 3.0, SURGE + 0.08: 9.0, SURGE + 0.6: 8.0, 24.4: 1.0, TO: 0}
# his arms: {bone: (turn a unit of it, ...)}; ARMS: in as he braces (-1), flung out as it goes off (1)
ARMS = {FROM: 0, WEAK: 0.1, FINS: 0, BRACED: -0.8, COMPRESS: -1.0, THRUST: -0.9, SURGE + 0.1: 1.25, SURGE + 0.5: 0.8, 24.4: 0.6, TO: 0}
ARM = {'Right_arm': (4.0, 0.0, 6.0), 'bone': (-6.0, 0.0, 0.0), 'Finger': (-12.0, 0.0, 0.0), 'bone3': (-12.0, 0.0, 0.0),
       'Left_arm': (4.0, 0.0, -6.0), 'bone4': (-6.0, 0.0, 0.0), 'Finger2': (-12.0, 0.0, 0.0), 'bone6': (-12.0, 0.0, 0.0)}
# his tail goes down against his thrust, each length after the last (degrees, and seconds late)
TAIL = {FROM: 0, BRACED: 0.5, COMPRESS: 0.8, SURGE + 0.05: -2.6, SURGE + 0.35: 1.0, SURGE + 0.8: 0, TO: 0}
TAIL_LATE = 0.05
# the beam's breadth: his first dying to a thread, his second (GodzillaMinusZeroModel makes it twice as broad again) at once whole
BREADTH = {FROM: 1.0, WEAK: 0.62, 19.9: 0.34, SURGE - 0.09: 0.22, SURGE - 0.02: 0.22, SURGE + 0.05: 1.0, TO: 1.0}
# his strain: small, slow, in step with nothing (degrees; and how much harder his second beam shakes him)
STRAIN = {'Body': (0.35, 1.9), 'Metalbody': (0.25, 2.7), 'Chest': (0.4, 2.3)}
SHAKE = {SURGE - 0.03: 0, SURGE + 0.04: 1.0, SURGE + 0.5: 0.35, 24.6: 0.3, TO: 0}


def along(keys, t):
    ts = sorted(keys)
    if t <= ts[0]:
        return np.array(keys[ts[0]], dtype=float)
    for a, b in zip(ts, ts[1:]):
        if t <= b:
            k = rb.smooth((t - a) / (b - a))
            return np.array(keys[a], dtype=float) * (1 - k) + np.array(keys[b], dtype=float) * k
    return np.array(keys[ts[-1]], dtype=float)


def turned(pose, bone, by):
    ch = pose.setdefault(bone, {})
    ch['rotation'] = [float(x + y) for x, y in zip(ch.get('rotation', [0.0, 0.0, 0.0]), by)]


def copied(pose):
    return {b: {c: list(v) for c, v in ch.items()} for b, ch in pose.items()}


class Head:
    """Where a pose has his head: its pivot, and which way it's turned, in the model's own units."""

    def __init__(self, bones):
        self.bones = bones
        self.pivot = {b['name']: b['pivot'] for b in bones}
        self.rest = {b['name']: b.get('rotation', [0.0, 0.0, 0.0]) for b in bones}

    def at(self, pose, bone='Head'):
        m = rp.bone_matrices(self.bones, pose)
        x, y, z = self.pivot[bone]
        return (m[bone] @ np.array([-x, y, z, 1.0]))[:3], m['Head'][:3, :3]


def held(own, t):
    """The pose his first beam has him in, by {t}: his own sway in it till HELD, over his first beam's, and still there through his second."""
    return copied(own[min(own, key=lambda k: abs(k - min(t, HELD)))])


def main(argv):
    raw = open(FILE).read()
    data = json.loads(raw)
    clip = data['animations'][CLIP]
    body = [b for b in clip['bones'] if b != 'B' and not (b[0] == 'T' and b[1:].replace('_side', '').isdigit() or b == 'T')]
    bones = rp.load_geo(GEO)[0]
    head = Head(bones)

    def sampled(t, of=clip):
        return {b: {c: [float(x) for x in rp._sample(v, t)] for c, v in of['bones'].get(b, {}).items()} for b in body + ['B']}

    times = [round(FROM + i * 0.05, 4) for i in range(int((TO - FROM) / 0.05) + 1)]
    times = sorted(set(t for t in times if not 20.6 < t < 21.6) | {round(20.6 + i * 0.025, 4) for i in range(41)} | {TO})
    # (his first beam from his Full Power breath's clip, the same one: so this can be run again on its own work)
    first = data['animations'][CLIP + '_full']
    own = {t: sampled(t, first) for t in times if t <= HELD} | {HELD: sampled(HELD, first)}
    base = own[HELD]
    end = sampled(TO)
    beams = []
    for i in range(12):         # (its beam, as it flickers before any of this)
        p = sampled(16.2 + i * 0.05)
        beams.append((p['B'], head.at(p)[1]))
    if '--check' in argv:
        return check(clip, head, sampled)
    frames = []
    for t in times:
        pose = held(own, t)
        if t > TO - 0.5:        # (into exactly what his recovery starts from)
            pose = rb.mix_pose(pose, end, rb.smooth((t - TO + 0.5) / 0.5))
        at, facing = head.at(pose)
        want = at + np.array([0.0, along(CARRY, t)[1], -along(CARRY, t)[0]])
        shake = float(along(SHAKE, t))
        for b, keys in LEAN.items():
            turned(pose, b, (float(along(keys, t)), 0.0, 0.0))
        fade = rb.smooth((t - FROM) / 0.6) * rb.smooth((TO - t) / 0.6)
        for i, (b, (deg, hz)) in enumerate(STRAIN.items()):
            turned(pose, b, (fade * deg * math.sin(2 * math.pi * hz * t + i) + shake * 0.9 * math.sin(2 * math.pi * 9.5 * t + 2 * i), 0.0, 0.0))
        for b, by in ARM.items():
            turned(pose, b, [float(along(ARMS, t)) * x for x in by])
        for i, b in enumerate(rb.TGT_TAIL):
            turned(pose, b, (float(along(TAIL, t - i * TAIL_LATE)), 0.0, 0.0))
        j = pose['Jew']['rotation']
        if t >= HELD:
            j[0] = base['Jew']['rotation'][0] * (1 - rb.smooth((t - TO + 0.5) / 0.5)) + end['Jew']['rotation'][0] * rb.smooth((t - TO + 0.5) / 0.5)
        j[0] += float(along(JAW, t)) if t >= WEAK else float(along(JAW, WEAK)) * rb.smooth((t - FROM) / (WEAK - FROM))
        # his neck, for where his head's to be (up, and along his line of fire)
        for _ in range(12):
            p, _r = head.at(pose)
            off = (want - p)[1:]
            if np.linalg.norm(off) < 0.01:
                break
            J = np.zeros((2, 2))
            for k, b in enumerate(('Neck', 'neck2')):
                bent = copied(pose)
                turned(bent, b, (0.5, 0.0, 0.0))
                J[:, k] = (head.at(bent)[0] - p)[1:] / 0.5
            step = np.linalg.solve(J.T @ J + np.eye(2) * 1e-3, J.T @ off)
            for k, b in enumerate(('Neck', 'neck2')):
                turned(pose, b, (float(np.clip(step[k], -8, 8)), 0.0, 0.0))
        # his head back on its aim, and his nod
        for _ in range(4):
            now = head.at(pose)[1]
            turned(pose, 'Head', (pitch(now) - pitch(facing) + float(along(NOD, t)), 0.0, 0.0))
            facing2 = head.at(pose)[1]
            if abs(pitch(facing2) - pitch(facing) + float(along(NOD, t))) < 0.05:
                break
        # the beam: pointing where it did, out of his mouth wherever that is
        now = head.at(pose)[1]
        b, was = beams[len(frames) % 12]
        turn = now.T @ was
        rest = head.rest['B']
        back = rp.rot_matrix(*[math.radians(s * (x + y)) for s, x, y in zip((-1, -1, 1), rest, b['rotation'])])
        prev = frames[-1][1]['B']['rotation'] if frames else b['rotation']
        pose['B']['rotation'] = [float(x) for x in rb.to_anim(turn @ back, rest, prev)]
        wide = float(along(BREADTH, t))
        pose['B']['scale'] = [b['scale'][0] * wide, b['scale'][1] * wide, b['scale'][2]]
        out = b['position']
        q = turn @ np.array([-out[0], out[1], out[2]])
        pose['B']['position'] = [float(-q[0]), float(q[1]), float(q[2])]
        if t > TO - 0.2:        # (his second beam dying out, as it did)
            pose['B'] = sampled(t)['B']
        frames.append((t, pose))

    made = rb.to_clip(frames, clip['animation_length'], 0.08, 0.03)['bones']
    for b in body + ['B']:
        for c in ('rotation', 'position', 'scale'):
            old = clip['bones'][b].get(c)
            new = made.get(b, {}).get(c)
            if old is None and new is None:
                continue
            rest = [1.0] * 3 if c == 'scale' else [0.0] * 3
            if new is None:
                new = {rb.key(FROM): rest, rb.key(TO): rest}
            keys = {} if old is None else dict(old) if isinstance(old, dict) else {rb.key(0): old}
            # (what was there before and after it, held where it meets this)
            keys = {k: v for k, v in keys.items() if not FROM - 1e-4 < float(k) < TO + 1e-4}
            clip['bones'][b][c] = dict(sorted({**keys, **new}.items(), key=lambda kv: float(kv[0])))
    with open(FILE, 'w') as f:
        json.dump(data, f, indent=1) if '\n' in raw.strip() else json.dump(data, f, separators=(',', ':'))
        f.write('\n')
    return check(clip, head, sampled)


def pitch(r):
    """How far up a turn has his snout (degrees)."""
    v = r @ np.array([0.0, 0.0, -1.0])
    return math.degrees(math.atan2(v[1], -v[2]))


def check(clip, head, sampled):
    """His jaws never shut, his head never off his aim, never standing up out of it, his feet never moved, from his first beam to the end of his second."""
    at0, r0 = head.at(sampled(HELD))
    feet0 = [head.at(sampled(HELD), f)[0] for f in ('Foot', 'Foot2')]
    worst = {'jaw': 99.0, 'aim': 0.0, 'carried': 0.0, 'feet': 0.0, 'jump': 0.0}
    last = None
    for t in np.arange(FROM, TO, 0.025):
        p = sampled(float(t))
        at, r = head.at(p)
        worst['jaw'] = min(worst['jaw'], p['Jew']['rotation'][0])
        worst['aim'] = max(worst['aim'], abs(pitch(r) - pitch(r0)))
        worst['carried'] = max(worst['carried'], float(np.linalg.norm(at - at0)))
        worst['feet'] = max([worst['feet']] + [float(np.linalg.norm(head.at(p, f)[0] - q)) for f, q in zip(('Foot', 'Foot2'), feet0)])
        if last is not None:
            worst['jump'] = max(worst['jump'], float(np.linalg.norm(at - last)))
        last = at
    good = worst['jaw'] > 35 and worst['aim'] < 6 and worst['carried'] < 8 and worst['feet'] < 0.6 and worst['jump'] < 2.5
    print('ok ' if good else 'BAD', {k: round(v, 2) for k, v in worst.items()})
    return 0 if good else 1


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
