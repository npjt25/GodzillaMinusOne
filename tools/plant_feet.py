#!/usr/bin/env python3
"""Puts Godzilla's feet flat on the ground through the clips retarget_bedrock.py made from the add-on's (it stands on the
toes of tipped-up feet there, which on his square feet leaves them hanging over the ground). Only his legs change: his
body moves as it did. His soles stay where they are as he idles; in a stomp one foot lifts, comes down flat, and steps back.

    python3 tools/plant_feet.py            writes the clips (run it after retarget_bedrock.py)
    python3 tools/plant_feet.py --check    exits 1 if a planted sole is tipped, off the ground or has slid
"""
import json
import math
import sys

import numpy as np

import render_preview as rp
from retarget_bedrock import Target, g, minrot, to_anim, reduce_keys, key

STOMPS = {'stomp_1': 'Foot', 'stomp_2': 'Foot2'}
CLIPS = {'godzilla': list(STOMPS), 'godzilla_minus_zero': list(STOMPS) + ['roar_1', 'roar_2', 'roar_3', 'charge_zero', 'charge_zero_full', 'roar', 'roar2', 'spawn']}
LEGS = {'Foot': ('Leg', 'Leg_bone', 'Foot'), 'Foot2': ('Leg2', 'Leg_bone2', 'Foot2')}
FPS = 20
LIFT, LAND = (0.1, 0.4), (1.45, 1.6)       # a stomp's foot: off the ground, and on it again (GodzillaEntity.STOMP_HIT: 1.6 s)
BACK, STEP_UP = (3.2, 4.0), 5.0            # ...then a step back to where it was, this high (model pixels)
MAX_TIP = 20.0                             # how far a foot in the air is tipped (degrees)


def ease(t, a, b):
    k = min(1.0, max(0.0, (t - a) / (b - a)))
    return k * k * (3.0 - 2.0 * k)


def turned(R, k):
    """The rotation R, k of the way from none."""
    a = math.acos(max(-1.0, min(1.0, (np.trace(R) - 1.0) / 2.0)))
    if a < 1e-6 or k <= 0.0:
        return np.eye(3)
    x, y, z = np.array([R[2, 1] - R[1, 2], R[0, 2] - R[2, 0], R[1, 0] - R[0, 1]]) / (2.0 * math.sin(a))
    K = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]])
    return np.eye(3) + math.sin(a * k) * K + (1.0 - math.cos(a * k)) * K @ K


class Legs:
    def __init__(self, model):
        self.t = Target(model)
        names = {'Root', 'Allleg', *LEGS['Foot'], *LEGS['Foot2']}
        self.bones = [b for b in self.t.bones if b['name'] in names]
        self.rest = rp.bone_matrices(self.bones, {})
        self.anims = json.load(open(self.t.anim_path))['animations']
        self.soles = {f: self.sole(f) for f in LEGS}

    def at(self, world, bone):
        return (world[bone] @ np.append(g(self.t.by[bone]['pivot']), 1.0))[:3]

    def sole(self, foot):
        """The corners of his foot, from its ankle."""
        out = []
        for c in self.t.by[foot]['cubes']:
            m = np.eye(4)
            if c.get('rotation'):
                r = c['rotation']
                m = rp.about_pivot(g(c['pivot']), rp.rot_matrix(math.radians(-r[0]), math.radians(-r[1]), math.radians(r[2])))
            for i in range(8):
                p = [c['origin'][k] + c['size'][k] * (i >> k & 1) for k in range(3)]
                out.append((m @ np.append(g(p), 1.0))[:3] - self.at(self.rest, foot))
        return np.array(out)

    def pose(self, clip, t):
        bones = self.anims['animation.gojira.' + clip]['bones']
        return {b: {c: rp._sample(v, t) for c, v in bones[b].items() if c in ('rotation', 'position')}
                for b in bones if b in self.rest}

    def low(self, world, foot):
        return float((self.soles[foot] @ world[foot][:3, :3].T)[:, 1].min() + self.at(world, foot)[1])

    def ankle(self, clip, world, foot, t):
        """Where his ankle goes at t (its x and z, its sole's height) and how his foot's turned."""
        rest = self.at(self.rest, foot)
        if STOMPS.get(clip) != foot:
            return rest[0], rest[2], 0.0, np.eye(3)
        down = self.at(rp.bone_matrices(self.bones, self.pose(clip, LAND[1])), foot)
        now = self.at(world, foot)
        up = ease(t, *LIFT) * (1.0 - ease(t, *LAND))
        if t < LAND[0]:
            x, z = rest[[0, 2]] + (now - rest)[[0, 2]] * ease(t, *LIFT)
        else:
            x, z = now[[0, 2]] + (down - now)[[0, 2]] * ease(t, *LAND)
        back = ease(t, *BACK)
        x, z = x + (rest[0] - x) * back, z + (rest[2] - z) * back
        R = world[foot][:3, :3]
        tip = math.degrees(math.acos(max(-1.0, min(1.0, (np.trace(R) - 1.0) / 2.0))))
        high = max(0.0, self.low(world, foot)) * up + STEP_UP * math.sin(math.pi * back)
        return x, z, high, turned(R, up * min(1.0, MAX_TIP / max(tip, 1e-6)))

    def plant(self, clip, t, prev):
        """His legs' pose at t, and how far short of the ground they came."""
        pose = self.pose(clip, t)
        world = rp.bone_matrices(self.bones, pose)
        # (the add-on moves his joints about too: that's dropped, so his hips are where they are without it)
        body = rp.bone_matrices(self.bones, {b: pose[b] for b in ('Root', 'Allleg') if b in pose})
        out, short = {}, 0.0
        for foot, (leg, knee, _) in LEGS.items():
            x, z, high, Wfoot = self.ankle(clip, world, foot, t)
            want = np.array([x, high - (self.soles[foot] @ Wfoot.T)[:, 1].min(), z])
            H = self.at(body, leg)
            h0, own, a0 = (self.at(self.rest, b) for b in (leg, knee, foot))
            # (his left knee's joint is lower than his right's, which tips that thigh further: both bend at the right's place)
            k0 = self.at(self.rest, 'Leg_bone') * [math.copysign(1.0, own[0]) * math.copysign(1.0, self.at(self.rest, 'Leg_bone')[0]), 1.0, 1.0]
            L1, L2 = np.linalg.norm(k0 - h0), np.linalg.norm(a0 - k0)
            d = want - H
            far = np.linalg.norm(d)
            short = max(short, far - (L1 + L2 - 1e-3))
            u, far = d / far, min(far, L1 + L2 - 1e-3)
            pole = (k0 - h0) - np.dot(k0 - h0, u) * u          # (his knee bends the way it does as he stands)
            along = (L1 * L1 - L2 * L2 + far * far) / (2.0 * far)
            K = H + u * along + pole / np.linalg.norm(pole) * math.sqrt(max(L1 * L1 - along * along, 0.0))
            Wleg = minrot((k0 - h0) / L1, (K - H) / L1)
            Wknee = minrot((a0 - k0) / L2, (H + u * far - K) / L2)
            for bone, R in ((leg, body['Allleg'][:3, :3].T @ Wleg), (knee, Wleg.T @ Wknee), (foot, Wknee.T @ Wfoot)):
                out[bone] = {'rotation': to_anim(R, self.t.by[bone].get('rotation', [0.0, 0.0, 0.0]), prev.get(bone, {}).get('rotation'))}
            off = (np.eye(3) - Wleg.T @ Wknee) @ (k0 - own)
            out[knee]['position'] = [-off[0], off[1], off[2]]
        return out, short

    def make(self, clip):
        anim = self.anims['animation.gojira.' + clip]
        n = round(anim['animation_length'] * FPS)
        times = [min(i / FPS, anim['animation_length']) for i in range(n + 1)]
        frames, prev, short = [], {}, 0.0
        for t in times:
            prev, s = self.plant(clip, t, prev)
            frames.append(prev)
            short = max(short, s)
        for bone in frames[0]:
            anim['bones'][bone] = {}
            for channel, tol in (('rotation', 0.1), ('position', 0.02)):
                vals = [f[bone].get(channel, [0.0, 0.0, 0.0]) for f in frames]
                if np.abs(vals).max() > 1e-3:
                    anim['bones'][bone][channel] = {key(times[i]): [round(float(v), 3) for v in vals[i]] for i in reduce_keys(times, vals, tol)}
        return short

    def check(self, clip):
        """The most a sole that's to be planted is off the ground, tipped, and out of its place."""
        worst = [0.0, 0.0, 0.0]
        length = self.anims['animation.gojira.' + clip]['animation_length']
        for t in np.arange(0.0, length, 0.1):
            world = rp.bone_matrices(self.bones, self.pose(clip, float(t)))
            for foot in LEGS:
                stomping = STOMPS.get(clip) == foot
                if stomping and not LAND[1] <= t <= BACK[0]:
                    continue
                tip = math.degrees(math.acos(max(-1.0, min(1.0, world[foot][1, 1]))))
                slid = 0.0 if stomping else np.linalg.norm((self.at(world, foot) - self.at(self.rest, foot))[[0, 2]])
                worst = [max(a, b) for a, b in zip(worst, (abs(self.low(world, foot)), tip, slid))]
        return worst


def main():
    bad = False
    for model, clips in CLIPS.items():
        legs = Legs(model)
        if '--check' not in sys.argv:
            raw = open(legs.t.anim_path).read()
            for clip in clips:
                short = legs.make(clip)
                name = '"animation.gojira.%s":' % clip
                at = raw.index(name) + len(name)
                at += len(raw[at:]) - len(raw[at:].lstrip())
                _, end = json.JSONDecoder().raw_decode(raw, at)
                raw = raw[:at] + json.dumps(legs.anims['animation.gojira.' + clip], separators=(',', ':')) + raw[end:]
                print('%s %s: legs %.2f short of the ground at most' % (model, clip, max(0.0, short)))
            open(legs.t.anim_path, 'w').write(raw)
        for clip in clips:
            up, tip, slid = legs.check(clip)
            good = up < 0.5 and tip < 2.0 and slid < 0.5
            bad |= not good
            print('%-4s %-20s %-17s off the ground %.2f, tipped %.1f, slid %.2f' % ('ok' if good else 'BAD', model, clip, up, tip, slid))
    return 1 if bad else 0


if __name__ == '__main__':
    sys.exit(main())
