#!/usr/bin/env python3
"""
Both Godzillas' clips for being felled by King Ghidorah, written into their animation files as they are (their other
clips untouched: run it after tools/make_minus_zero_fight.py, or on its own).

    python3 tools/make_godzilla_falls.py

animation.gojira.hurled -- slung down out of his lift's beams: his body swings level, belly down, arms and legs flung out,
    in 0.45 s, and stays so till he hits the ground (held on its last frame).

animation.gojira.slammed -- his whole body hits the ground, flat on his belly (it starts on the lying pose, not on his
    feet): he bounces, his neck, arms and tail flung up and dropping after; lies there; and from 2 s on gets up again,
    pushing his chest off the ground with his arms, one foot under him, then the other. 3.6 s (KnockedBack.SLAMMED_TICKS 72).

animation.gojira.knocked_out -- a building flung in his face (KingGhidorahEntity's throw): his head's snapped back, and
    as he's driven back over the ground his knees give and he goes down on his belly, out cold for 4 s, one hind leg
    twitching; then he shakes his head and gets up. 7.1 s (KnockedBack.OUT_TICKS 142).

All three lie as animation.gojira.dead does. Getting up, his body's height is worked out from his skeleton, frame by
frame: his lowest point (his tail apart, which lies along the ground) is on the ground.
"""
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_minus_zero_fight import TAIL, TAU, Pose, bake, ramp, smooth, window  # noqa: E402
import render_preview as rp  # noqa: E402

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'godzillaminusone')
ENTITIES = ('godzilla', 'godzilla_minus_zero')
LYING = 'animation.gojira.dead'
# (what's let sink into the ground a little: soles and claws, and what hangs from him)
NOT_FEELERS = set(TAIL) | {'B', 'Smoke', 'Stomp', 'Y'}

SLAM_LENGTH, SLAM_UP = 3.6, 2.0
OUT_LENGTH, OUT_DOWN, OUT_UP = 7.1, 1.05, 5.05
RISE = 1.55


def pose_of(clip):
    p = Pose()
    for bone, channels in clip['bones'].items():
        for channel, v in channels.items():
            p.add(bone, channel, v)
    return p


def mix(a, b, k):
    """Between two poses: k of the way from a to b, k(bone) if it's a function."""
    out = Pose()
    for bone in set(a) | set(b):
        kk = k(bone) if callable(k) else k
        for channel in ('rotation', 'position'):
            va = a.get(bone, {}).get(channel, (0.0, 0.0, 0.0))
            vb = b.get(bone, {}).get(channel, (0.0, 0.0, 0.0))
            out.add(bone, channel, [x + (y - x) * kk for x, y in zip(va, vb)])
    return out


def crouched():
    """Half way up: his weight on his arms and on one bent leg, his chest off the ground, his head coming up."""
    p = Pose()
    p.rot('Root', 42.0)
    p.pos('Root', 0.0, -15.0, 0.0)
    p.rot('Leg', -72.0, 0.0, 6.0)
    p.rot('Leg_bone', 46.0)
    p.rot('Foot', -16.0)
    p.rot('Leg2', -20.0, 0.0, -6.0)
    p.rot('Leg_bone2', 38.0)
    p.rot('Foot2', -18.0)
    p.rot('Chest', -8.0)
    p.rot('Neck', -8.0)
    p.rot('Head', -16.0)
    p.rot('Jew', 14.0)
    p.arms((-46.0, 6.0, 16.0), (30.0, 0.0, 0.0), (-16.0, 0.0, 0.0), -8.0)
    for bone, x in zip(TAIL, (-27.0, -18.0, -8.0, -4.0, 2.0, 6.0)):
        p.rot(bone, x)
    return p


class Skeleton:
    def __init__(self, entity):
        self.bones, _, _ = rp.load_geo(os.path.join(ASSETS, 'geo', 'entity', entity + '.geo.json'))
        self.points = {}
        for b in self.bones:
            name = b['name']
            if name in NOT_FEELERS or name.startswith('T'):
                continue
            pts = []
            for c in b.get('cubes', []):
                (x, y, z), (w, h, d) = c['origin'], c['size']
                for i in range(8):
                    pts.append((-(x + w * (i & 1)), y + h * (i >> 1 & 1), z + d * (i >> 2 & 1), 1.0))
            if pts:
                self.points[name] = np.array(pts).T
        self.standing = self.lowest(Pose())
        self.lying = 0.0

    def lowest(self, pose):
        mats = rp.bone_matrices(self.bones, pose)
        return min(float((mats[n] @ p)[1].min()) for n, p in self.points.items())


def on_ground(skeleton, p, lying=0.0, up=0.0):
    """
    His body raised or lowered so that his lowest point is where his soles are, standing; or as far under that as it is
    when he lies there (lying: how much of that; his belly's round), and this much above it (up).
    """
    at = skeleton.standing + (skeleton.lying - skeleton.standing) * lying + up
    p.pos('Root', 0.0, at - skeleton.lowest(p))
    return p


def getting_up(skeleton, lying, t):
    """From lying there (t 0) to on his feet (t RISE)."""
    up = crouched()
    first = ramp(t, 0.0, 0.8)
    # (his head and arms first; his left leg after his right)
    head = ramp(t, 0.0, 0.5)
    late = ramp(t, 0.25, 0.95)

    def k(bone):
        if bone in ('Neck', 'neck2', 'Head', 'Jew'):
            return head
        if bone in ('Leg2', 'Leg_bone2', 'Foot2'):
            return late
        return first
    p = mix(lying, up, k)
    p = mix(p, Pose(), ramp(t, 0.7, RISE))
    shake = window(t, 0.95, 1.05, 1.25, 1.5)
    p.rot('Head', 0.0, 9.0 * shake * math.sin(TAU * t / 0.22), 0.0)
    p.rot('Neck', 0.0, 4.0 * shake * math.sin(TAU * t / 0.22 - 0.6), 0.0)
    return on_ground(skeleton, p, 1.0 - ramp(t, 0.0, 0.7))


def hurled(lying):
    """Slung down: from the lift's struggle, his body level by the time he's down there."""
    def fn(t):
        k = ramp(t, 0.0, 0.45)
        flung = Pose()
        for bone, channels in lying.items():
            for channel, v in channels.items():
                flung.add(bone, channel, v)
        flung.rot('Neck', -24.0)
        flung.rot('Head', -14.0)
        flung.rot('Jew', 26.0)
        flung.arms((-30.0, 0.0, 34.0), (-14.0, 0.0, 0.0))
        flung.rot('Leg', -22.0)
        flung.rot('Leg2', 14.0)
        for i, bone in enumerate(TAIL):
            flung.rot(bone, 9.0 + 2.0 * i)
        start = Pose()
        start.rot('Root', -18.0)
        start.rot('Jew', 22.0)
        return mix(start, flung, k)
    return fn


def thrown_down(skeleton, p, t, lying_k=1.0):
    """The blow of his body on the ground at t 0: up off it a little, twice, the rest of him whipping after."""
    b = lying_k * (abs(math.sin(math.pi * t / 0.34)) * math.exp(-5.5 * t) if t < 0.68 else 0.0)
    p.rot('Root', -5.0 * b, 0.0, 3.0 * b)
    whip = window(t, 0.02, 0.14, 0.2, 0.55) * lying_k
    p.rot('Neck', -20.0 * whip)
    p.rot('Head', -16.0 * whip)
    p.rot('Jew', 28.0 * window(t, 0.0, 0.1, 0.5, 1.1) * lying_k)
    p.arms((-16.0 * whip, 0.0, 18.0 * whip), (-14.0 * whip, 0.0, 0.0))
    p.rot('Leg', 9.0 * whip)
    p.rot('Leg2', 6.0 * whip)
    for i, bone in enumerate(TAIL):
        lag = window(t, 0.03 + 0.04 * i, 0.16 + 0.05 * i, 0.22 + 0.06 * i, 0.55 + 0.08 * i) * lying_k
        p.rot(bone, (7.0 + 1.5 * i) * lag)
    return on_ground(skeleton, p, 1.0, 9.0 * b)


def breathing(p, t, amount):
    b = math.sin(TAU * t / 1.6) * amount
    p.rot('Chest', -1.2 * b)
    p.rot('Neck', 1.0 * b)
    p.rot('Jew', 5.0 * amount + 2.0 * b)
    return p


def slammed(skeleton, lying):
    def fn(t):
        if t >= SLAM_UP:
            return getting_up(skeleton, breathing(mix(lying, lying, 0.0), SLAM_UP, 1.0), t - SLAM_UP)
        p = mix(lying, lying, 0.0)
        thrown_down(skeleton, p, t)
        return breathing(p, t, ramp(t, 0.7, 1.1))
    return fn


def knocked_out(skeleton, lying):
    down = OUT_DOWN

    def fn(t):
        if t >= OUT_UP:
            return getting_up(skeleton, breathing(mix(lying, lying, 0.0), OUT_UP, 0.8), t - OUT_UP)
        if t >= down:
            p = mix(lying, lying, 0.0)
            thrown_down(skeleton, p, t - down, 0.75)
            twitch = window(t, 2.6, 2.7, 2.75, 3.0) + 0.7 * window(t, 3.9, 4.0, 4.05, 4.3)
            p.rot('Leg2', -7.0 * twitch)
            p.rot('Leg_bone2', 12.0 * twitch)
            p.rot(TAIL[-1], 0.0, 8.0 * twitch)
            p.rot(TAIL[-2], 0.0, 5.0 * twitch)
            return breathing(p, t, 0.8 * ramp(t, 1.8, 2.3))
        # his head snapped back, his body after it, his arms flung up; then his knees go and he falls on his face
        hit = ramp(t, 0.0, 0.12)
        struck = Pose()
        struck.rot('Body', -22.0, 7.0, 5.0)
        struck.rot('Metalbody', -8.0)
        struck.rot('Chest', -10.0, 6.0)
        struck.rot('Neck', -22.0, 12.0)
        struck.rot('neck2', -12.0)
        struck.rot('Head', -34.0, 16.0, 8.0)
        struck.rot('Jew', 34.0)
        struck.arms((-38.0, 14.0, 52.0), (-24.0, 0.0, 0.0), (-8.0, 0.0, 0.0), -18.0)
        struck.legs(-18.0, 12.0, 6.0, 5.0)
        struck.rot('bone11', 22.0)
        kneeling = Pose()
        kneeling.rot('Root', 24.0)
        kneeling.rot('Body', 8.0)
        kneeling.rot('Chest', 10.0)
        kneeling.rot('Neck', 14.0)
        kneeling.rot('Head', 20.0, 8.0, 10.0)
        kneeling.rot('Jew', 14.0)
        kneeling.legs(-34.0, 78.0, 2.0, 4.0)
        kneeling.arms((-8.0, 0.0, 20.0), (12.0, 0.0, 0.0))
        kneeling.rot('bone11', -4.0)
        p = mix(Pose(), struck, hit)
        p = mix(p, kneeling, ramp(t, 0.36, 0.78))
        fall = ramp(t, 0.66, down) ** 1.6
        return on_ground(skeleton, mix(p, lying, fall), fall)
    return fn


def main():
    for entity in ENTITIES:
        path = os.path.join(ASSETS, 'animations', 'entity', entity + '.animation.json')
        with open(path) as f:
            text = f.read()
        data = json.loads(text)
        clips = data['animations']
        skeleton = Skeleton(entity)
        lying = pose_of(clips[LYING])
        skeleton.lying = skeleton.lowest(lying)
        clips['animation.gojira.hurled'] = bake(hurled(lying), 0.45, fps=20, hold=True)
        clips['animation.gojira.slammed'] = bake(slammed(skeleton, lying), SLAM_LENGTH, fps=15)
        clips['animation.gojira.knocked_out'] = bake(knocked_out(skeleton, lying), OUT_LENGTH, fps=15)
        if entity == 'godzilla':        # (Minus One's driven back too, by King Ghidorah's third blow)
            with open(os.path.join(ASSETS, 'animations', 'entity', 'godzilla_minus_zero.animation.json')) as f:
                clips['animation.gojira.knocked_back'] = json.load(f)['animations']['animation.gojira.knocked_back']
        with open(path, 'w') as f:
            if '\n' in text.strip():
                json.dump(data, f, indent=1)
            else:
                json.dump(data, f, separators=(',', ':'))
            f.write('\n' if text.endswith('\n') else '')
        print('wrote hurled, slammed, knocked_out into', os.path.relpath(path), 'lying lowest %.1f standing %.1f' % (skeleton.lowest(lying), skeleton.standing))


if __name__ == '__main__':
    main()
