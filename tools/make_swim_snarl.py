#!/usr/bin/env python3
"""
Godzilla Minus One's snarl at a naval mine that's gone off on him (not in his mouth) as he swims, and how he swims on
after it, written into his animation file (his other clips untouched):

    python3 tools/make_swim_snarl.py

animation.gojira.swim_snarl -- the blast knocks his head aside; he lifts it high out of the water (as high as
    swim_mine_hold's: his jaws clear of the surface) by 0.55 s, and snarls, his jaw working, his lips never closing,
    throwing his head to one side and the other; and from 3 s on he looks ahead again, his head still up, his jaws shut.
    4 s (GodzillaEntity.SNARL_TICKS 80). Only his neck, head and jaw: the rest of him swims on (swim2) under it.
animation.gojira.swim_head_up (looping) -- that head kept up, with his strokes, for as long as he's after them.
animation.gojira.swim_snap -- from there, a little snap of his jaws at the air ahead.
"""
import json
import math
import os
import re

NAME = 'animation.gojira.swim_snarl'
PATH = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets',
                    'godzillaminusone', 'animations', 'entity', 'godzilla.animation.json')
LENGTH, UP, DOWN = 4.0, 0.55, 3.05
FPS = 20


def smooth(x):
    x = max(0.0, min(1.0, x))
    return x * x * (3.0 - 2.0 * x)


def first(channel):
    """A channel's value at the start of its clip."""
    if isinstance(channel, dict):
        channel = channel[min(channel, key=float)]
        channel = channel.get('post', channel.get('vector')) if isinstance(channel, dict) else channel
    return [float(v) for v in channel]


def main():
    with open(PATH) as f:
        text = f.read()
    data = json.loads(text)
    clips = data['animations']
    swim = clips['animation.gojira.swim2']['bones']
    head0, neck0 = first(swim['Head']['rotation']), first(swim['Neck']['rotation'])
    neck, neck2, head, jaw = {}, {}, {}, {}
    for i in range(int(LENGTH * FPS) + 1):
        t = i / FPS
        key = '%.4f' % t
        # up out of the water, a touch too far and back; still again at the end
        up = smooth((t - 0.1) / (UP - 0.1))
        settled = 1.0 - smooth((t - DOWN) / (LENGTH - DOWN))
        over = math.sin(math.pi * max(0.0, min(1.0, (t - UP) / 0.35))) * 6.0
        # the blast: knocked down and aside at once, gone as he lifts it
        knock = math.sin(math.pi * min(1.0, t / 0.32))
        # his head thrown to one side, the other, and shaken; the snarl's own tremble in it
        side = up * settled * (15.0 * math.sin((t - UP) * 2.7) + 4.0 * math.sin(t * 9.1))
        shake = up * settled * math.sin(t * 47.0) * 1.1
        neck[key] = [neck0[0] - 75.0 * up - over + 7.0 * knock, neck0[1] + side * 0.45 + 9.0 * knock, neck0[2]]
        neck2[key] = [-25.0 * up, side * 0.35, 0.0]
        head[key] = [head0[0] + 64.0 * up + 5.0 * up * settled * math.sin((t - UP) * 3.6) + shake,
                     head0[1] * (1.0 - up) + side * 0.6 + 6.0 * knock,
                     head0[2] * (1.0 - up) - side * 0.5 + 8.0 * knock]
        # two long snarls, his jaw never shut between them, trembling with them
        snarl = max(smooth((t - 0.35) / 0.3) * (1.0 - smooth((t - 1.55) / 0.3)),
                    smooth((t - 1.95) / 0.25) * (1.0 - smooth((t - 3.0) / 0.45)))
        jaw[key] = [up * settled * 9.0 + snarl * (19.0 + 2.6 * math.sin(t * 41.0)), 0.0, 0.0]

    def channel(frames):
        return {'rotation': {k: [round(v, 3) for v in q] for k, q in frames.items()}}

    clip = {
        'animation_length': LENGTH,
        'bones': {'Neck': channel(neck), 'neck2': channel(neck2), 'Head': channel(head), 'Jew': channel(jaw)},
        'sound_effects': {'0.3500': {'effect': 'godzilla.mine_snarl'}},
        'particle_effects': {'0.3000': {'effect': 'splash', 'locator': 'y'}},
    }

    def up(neck=0.0, head=0.0, jaw=0.0):
        """His head up, as the snarl leaves it, and this much further round."""
        return {'Neck': [neck0[0] - 75.0 + neck, neck0[1], neck0[2]], 'neck2': [-25.0 + neck * 0.5, 0.0, 0.0],
                'Head': [head0[0] + 64.0 + head, 0.0, 0.0], 'Jew': [jaw, 0.0, 0.0]}

    def over(length, pose):
        frames = {i / FPS: pose(i / FPS) for i in range(int(length * FPS) + 1)}
        return {b: channel({'%.4f' % t: p[b] for t, p in frames.items()}) for b in ('Neck', 'neck2', 'Head', 'Jew')}

    def swimming(t):
        k = math.sin(t * math.pi)       # (2 s: as his strokes are)
        return up(-1.5 * k, 1.5 * k)

    def snapping(t):
        back = smooth(t / 0.3) * (1.0 - smooth((t - 0.34) / 0.14))
        out = smooth((t - 0.34) / 0.14) * (1.0 - smooth((t - 0.56) / 0.44))
        # (no further down than this: his mouth stays clear of the water)
        return up(-5.0 * back + 12.0 * out, -4.0 * back - 8.0 * out, 27.0 * smooth(t / 0.28) * (1.0 - smooth((t - 0.38) / 0.1)))

    made = {NAME: clip, 'animation.gojira.swim_head_up': {'loop': True, 'animation_length': 2.0, 'bones': over(2.0, swimming)},
            'animation.gojira.swim_snap': {'animation_length': 1.0, 'bones': over(1.0, snapping),
                                           'sound_effects': {'0.4500': {'effect': 'godzilla.bite'}}}}
    # (a line each, first of them all: the rest of the file isn't touched)
    for name in made:
        text = re.sub(r'  "%s": .*\n' % re.escape(name), '', text)
    head, rest = text.split(' "animations": {\n', 1)
    with open(PATH, 'w') as f:
        f.write(head + ' "animations": {\n' + ''.join('  "%s": %s,\n' % (name, json.dumps(c, separators=(',', ':')))
                                                     for name, c in made.items()) + rest)
    json.load(open(PATH))
    print('wrote ' + ', '.join(made))


if __name__ == '__main__':
    main()
