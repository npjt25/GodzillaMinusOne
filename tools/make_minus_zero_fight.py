#!/usr/bin/env python3
"""
Godzilla Minus Zero's clips for his fight with King Ghidorah, written into his animation file as it is (his other clips
untouched: run it after tools/make_minus_zero_animations.py and tools/retarget_bedrock.py, or on its own).

    python3 tools/make_minus_zero_fight.py

animation.gojira.knocked_back -- struck for the third time (GodzillaEntity.knockedBack): his chest and head thrown up and
    back, his arms flung out, his feet braced ahead of him and dragging as he's driven back over the ground, his tail
    whipping up behind; then he leans forward onto his feet again, head low, snarling. 1.8 s (KNOCK_TICKS 36).

animation.gojira.mauled -- lying there, brought down, King Ghidorah's jaws clamped on him (GodzillaEntity.mauled): over
    his pose lying there (animation.gojira.dead: it starts and ends exactly on it), his head tossed back, jaws wide, his
    neck wrenched from side to side, his body rolling, arms clawing at the ground, legs kicking, tail thrashing. 1.7 s.

animation.gojira.beam_spent -- his breath spent on G-Ghidorah, he looks down for 5 s to get over it before he roars
    (GodzillaEntity.RECOVER_TICKS 100): head and neck hung low, shoulders sagging, arms slack, his whole body heaving
    with each breath, slower and slower; in its last half second his head starts to come up.
"""
import json
import math
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets',
                    'godzillaminusone', 'animations', 'entity')
TARGET = os.path.join(ROOT, 'godzilla_minus_zero.animation.json')
TAU = 2.0 * math.pi
TAIL = ['bone11', 'bone13', 'bone14', 'bone16', 'bone17', 'bone18']


def smooth(x):
    x = min(1.0, max(0.0, x))
    return x * x * (3.0 - 2.0 * x)


def ramp(t, a, b):
    return smooth((t - a) / (b - a)) if b > a else float(t >= a)


def window(t, a, b, c, d):
    """Up from 0 at a to 1 at b, held to c, back to 0 at d."""
    return ramp(t, a, b) * (1.0 - ramp(t, c, d))


class Pose(dict):
    """{bone: {'rotation': [x, y, z], 'position': [x, y, z]}}, added up."""

    def add(self, bone, channel, v):
        c = self.setdefault(bone, {}).setdefault(channel, [0.0, 0.0, 0.0])
        for i in range(3):
            c[i] += v[i]

    def rot(self, bone, x=0.0, y=0.0, z=0.0):
        self.add(bone, 'rotation', (x, y, z))

    def pos(self, bone, x=0.0, y=0.0, z=0.0):
        self.add(bone, 'position', (x, y, z))

    def arms(self, upper, fore, hand=(0.0, 0.0, 0.0), fingers=0.0):
        """Both arms alike: his right as given, his left its mirror."""
        for m, names in ((1.0, ('Right_arm', 'bone', 'bone2', 'Finger', 'bone3')),
                         (-1.0, ('Left_arm', 'bone4', 'bone5', 'Finger2', 'bone6'))):
            self.rot(names[0], upper[0], m * upper[1], m * upper[2])
            self.rot(names[1], fore[0], m * fore[1], m * fore[2])
            self.rot(names[2], hand[0], m * hand[1], m * hand[2])
            self.rot(names[3], fingers)
            self.rot(names[4], fingers)

    def legs(self, thigh, shin, foot, spread=0.0):
        for m, names in ((1.0, ('Leg', 'Leg_bone', 'Foot')), (-1.0, ('Leg2', 'Leg_bone2', 'Foot2'))):
            self.rot(names[0], thigh, 0.0, m * spread)
            self.rot(names[1], shin)
            self.rot(names[2], foot)


def bake(fn, length, fps=12, loop=False, hold=False):
    """fn(t) -> Pose, as a clip: a keyframe every 1/fps s, smooth between them (a channel that never moves, once)."""
    n = int(round(length * fps))
    times = [length * i / n for i in range(n + 1)]
    frames = [fn(t) for t in times]
    bones = {}
    for bone in sorted({b for f in frames for b in f}):
        out = {}
        for channel in ('rotation', 'position'):
            values = [f.get(bone, {}).get(channel, [0.0, 0.0, 0.0]) for f in frames]
            if not any(abs(x) > 5e-3 for v in values for x in v):
                continue
            if all(abs(a - b) < 5e-3 for v in values for a, b in zip(v, values[0])):
                out[channel] = [round(x, 3) for x in values[0]]
                continue
            out[channel] = {'%.4f' % t: {'post': [round(x, 3) for x in v], 'lerp_mode': 'catmullrom'}
                            for t, v in zip(times, values)}
        if out:
            bones[bone] = out
    clip = {'animation_length': round(length, 4), 'bones': bones}
    if loop:
        clip = {'loop': True, **clip}
    elif hold:
        clip = {'loop': 'hold_on_last_frame', **clip}
    return clip


KNOCK_LENGTH = 1.8


def knocked_back(t):
    p = Pose()
    hit = window(t, 0.0, 0.14, 0.5, 1.15)
    drag = window(t, 0.04, 0.25, 0.95, 1.5)
    back = window(t, 0.95, 1.3, 1.45, KNOCK_LENGTH)
    shake = math.sin(TAU * t / 0.16) * window(t, 0.1, 0.2, 0.7, 1.1)     # (his feet juddering over the ground)
    p.rot('Body', -24 * hit + 13 * back, 6 * hit + 0.8 * shake, 4 * hit)
    p.rot('Metalbody', -8 * hit + 4 * back)
    p.rot('Chest', -10 * hit + 4 * back, 5 * hit)
    whip = window(t, 0.02, 0.2, 0.38, 0.95)
    p.rot('Neck', -16 * whip + 6 * back, 10 * whip)
    p.rot('neck2', -10 * whip)
    p.rot('Head', -26 * whip - 10 * back, 14 * whip, 6 * whip)
    p.rot('Jew', 30 * window(t, 0.05, 0.2, 0.5, 0.95) + 17 * back)
    p.arms((-34 * hit + 10 * back, 14 * hit, 48 * hit + 8 * back), (-22 * hit - 10 * back, 0, 0), (-6 * hit, 0, 0), -18 * hit)
    # his feet braced ahead of his hips, which sink back behind them (a hip 38.5 units up: 20 degrees is 2.3 lower)
    p.legs(-20 * drag, 10 * drag, 10 * drag, 5 * drag)
    p.pos('Root', 0.0, -2.2 * drag + 0.2 * shake, 5.0 * drag)
    p.rot('bone11', 24 * hit)          # (his tail kept off the ground as his body's thrown back)
    for i, b in enumerate(TAIL):
        lag = window(t, 0.05 + 0.05 * i, 0.3 + 0.05 * i, 0.55 + 0.05 * i, 1.45)
        p.rot(b, (9 - i) * lag * (1 if i < 3 else 1.4), 5 * lag * math.sin(1.0 + 0.8 * i), 0.0)
    return p


MAUL_LENGTH = 1.7


def mauled(lying):
    def fn(t):
        p = Pose()
        for bone, channels in lying.items():
            for channel, v in channels.items():
                p.add(bone, channel, v)
        on = window(t, 0.0, 0.16, 1.05, MAUL_LENGTH)
        w = TAU * t / 0.52
        toss = window(t, 0.0, 0.18, 0.45, 1.0)
        p.rot('Root', 0.0, 2.0 * on * math.sin(w), 4.5 * on * math.sin(w - 0.4))
        p.rot('Chest', -6 * toss, 7 * on * math.sin(w - 0.5), 4 * on * math.sin(w - 0.9))
        p.rot('Neck', -20 * toss - 6 * on, 13 * on * math.sin(w - 0.8), 0.0)
        p.rot('neck2', -10 * toss, 8 * on * math.sin(w - 1.1), 0.0)
        p.rot('Head', -16 * toss, 14 * on * math.sin(w - 1.4), 10 * on * math.sin(w - 1.0))
        p.rot('Jew', 30 * toss + 14 * on + 5 * on * math.sin(2 * w))
        # clawing at the ground, one arm and then the other
        a = math.sin(w)
        p.rot('Right_arm', 18 * on * max(0.0, a), 0.0, 10 * on * a)
        p.rot('bone', -20 * on * max(0.0, a))
        p.rot('Left_arm', 18 * on * max(0.0, -a), 0.0, 10 * on * a)
        p.rot('bone4', -20 * on * max(0.0, -a))
        for f in ('Finger', 'bone3', 'Finger2', 'bone6'):
            p.rot(f, -16 * on * (0.5 + 0.5 * math.sin(2 * w)))
        p.rot('Leg', 15 * on * math.sin(w + 0.6))
        p.rot('Leg_bone', 20 * on * max(0.0, math.sin(w + 0.2)))
        p.rot('Leg2', -15 * on * math.sin(w + 0.6))
        p.rot('Leg_bone2', 20 * on * max(0.0, -math.sin(w + 0.2)))
        for i, b in enumerate(TAIL):
            p.rot(b, 2.5 * on * abs(math.sin(w - 0.5 * i)), (5 + 1.8 * i) * on * math.sin(w - 0.55 * i), 0.0)
        return p
    return fn


SPENT_LENGTH = 5.0


def beam_spent(t):
    p = Pose()
    down = window(t, 0.0, 0.7, 4.35, SPENT_LENGTH)
    # his breath: quick and deep at first, slowing (phase: its rate falling from 0.95 to 0.55 a second)
    phase = TAU * (0.95 * t - 0.04 * t * t)
    heave = down * (1.0 - 0.45 * t / SPENT_LENGTH)
    b = math.sin(phase)
    p.rot('Body', 9 * down - 1.6 * heave * b)
    p.rot('Metalbody', 5 * down - 1.8 * heave * b)
    p.rot('Chest', 7 * down - 2.6 * heave * b, 0.0, 1.0 * heave * math.sin(0.5 * phase))
    p.pos('Body', 0.0, -0.8 * down + 0.45 * heave * b, 0.0)
    p.rot('Neck', 17 * down - 2.0 * heave * math.sin(phase - 0.5), 1.5 * down * math.sin(0.35 * phase))
    p.rot('neck2', 9 * down - 1.0 * heave * math.sin(phase - 0.7))
    p.rot('Head', 20 * down - 3.0 * heave * math.sin(phase - 0.9), 3.0 * down * math.sin(0.35 * phase - 0.6))
    p.rot('Jew', 9 * down + 4.5 * heave * math.sin(phase - 0.4))
    p.arms((6 * down + 1.5 * heave * b, 0, 3 * down + 1.5 * heave * b), (20 * down - 2 * heave * b, 0, 0), (6 * down, 0, 0), 8 * down)
    p.legs(-4 * down, 7 * down, -3 * down)
    for i, bone in enumerate(TAIL):
        p.rot(bone, -1.2 * down, 2.4 * math.sin(TAU * t / SPENT_LENGTH * 2 - 0.5 * i) * down, 0.0)
    return p


def main():
    with open(TARGET) as f:
        data = json.load(f)
    clips = data['animations']
    lying = {b: {c: v for c, v in ch.items()} for b, ch in clips['animation.gojira.dead']['bones'].items()}
    clips['animation.gojira.knocked_back'] = bake(knocked_back, KNOCK_LENGTH)
    clips['animation.gojira.mauled'] = bake(mauled(lying), MAUL_LENGTH, fps=15)
    clips['animation.gojira.beam_spent'] = bake(beam_spent, SPENT_LENGTH, fps=8)
    with open(TARGET, 'w') as f:
        json.dump(data, f, separators=(',', ':'))
        f.write('\n')
    print('wrote knocked_back, mauled, beam_spent into', os.path.relpath(TARGET))


if __name__ == '__main__':
    main()
