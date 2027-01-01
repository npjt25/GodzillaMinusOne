#!/usr/bin/env python3
"""
Godzilla Minus One's atomic breath at the surface of the sea, after the owner's reference film (19.65 s, and 4 s of his
getting over it), written out as

  * his clip, animation.godzilla.sea_breath, into godzilla.animation.json (its other clips untouched);
  * sea_breath/motion.json: when each of his plates is driven out, and where his parts are. Read by the server and by every
    client (entity/SeaBreath), so that the beam leaves the mouth that's drawn.

    python3 tools/make_sea_breath.py                          write them
    python3 tools/make_sea_breath.py --sheet out.png tick...  look at him at these ticks (--view side|front|back|three)
    python3 tools/make_sea_breath.py --measure                where his parts are, tick by tick

All of it by the tick. His own place in the world stays where he swims (SINK under the water): it's the clip that lifts him.
"""
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp                                             # noqa: E402
import make_emily_chase_animations as chase                             # noqa: E402
from make_emily_chase_animations import Curve, SWIM_TAIL                # noqa: E402
from make_minus_zero_fight import Pose, TAIL                            # noqa: E402
from make_takao_encounter import ANIMATIONS, ASSETS, GEO, HIPS, SKIN, TAU, UNIT, ease, evaluate  # noqa: E402

NAME = 'animation.godzilla.sea_breath'
DATA = os.path.join(ASSETS, 'sea_breath')
SINK = 4.3                                      # GodzillaEntity.SWIM_SINK
LIGHTS, FIRE, STOP, END = 46, 322, 367, 447

# when each plate's driven out: the tip of his tail first, his neck last
LIT = {'T22': 46, 'T21': 57, 'T20': 68, 'T19': 79, 'T18': 92, 'T17': 107, 'T16': 122, 'T15': 137,
       'T12': 152, 'T13': 155, 'T14': 158, 'T7': 164, 'T8': 167, 'T9': 170, 'T4': 174, 'T5': 177, 'T6': 180,
       'T': 185, 'T2': 188, 'T3': 191, 'T10': 197, 'T11': 200}
# ...and how far (units: as far as his charge on land has them)
OUT = {'T22': 5.0, 'T21': 5.7, 'T20': 4.2, 'T19': 5.0, 'T18': 4.2, 'T17': 4.2, 'T16': 4.2, 'T15': 4.2, 'T12': 5.1, 'T13': 5.1, 'T14': 5.1,
       'T7': 5.7, 'T8': 5.7, 'T9': 5.7, 'T4': 5.7, 'T5': 5.7, 'T6': 5.7, 'T': 5.0, 'T2': 5.0, 'T3': 5.0, 'T10': 3.0, 'T11': 3.0}

# his hips above the water (blocks), how far over his body is (60 swimming, 0 upright), his whole body ahead (-) or back (+) (units)
HIP = Curve((0, -7.24), (36, -5.2), (150, -5.0), (190, -4.8), (232, -4.8), (252, -5.2), (270, -4.8), (295, -3.4), (310, -2.8), (316, 0.0), (318, 0.2), (322, -0.6),
            (326, -0.9), (340, -0.6), (367, -0.8), (380, -2.4), (410, -5.2), (END, -7.24))
LEAN = Curve((0, 60), (60, 61), (190, 60), (232, 57), (246, 46), (258, 33), (270, 23), (284, 15), (295, 11), (309, 7), (312, 0), (316, -12), (318, -12.5), (320, 2), (322, 25),
             (325, 32), (331, 30), (367, 28), (382, 31), (410, 44), (432, 57), (END, 60))
SURGE = Curve((0, 0), (295, 2), (310, 3), (316, 5), (318, 5), (322, -11), (325, -14), (332, -9), (367, -8), (395, -3), (END, 0))
# his back arched (-) or hunched (+), his chest after his hips
LOW = Curve((0, 12.5), (190, 12), (232, 9), (248, -3), (262, 0), (280, 10), (295, 14), (306, 8), (312, -4), (316, -11), (318, -11), (320, -1), (322, 9), (325, 12), (367, 9),
            (385, 10), (END, 12.5))
CHEST = Curve((0, 0), (190, -2), (236, -2), (252, -10), (264, -4), (282, 14), (296, 19), (307, 10), (313, -7), (316.6, -14), (318.4, -14), (320.6, -2), (322.4, 7), (326, 10),
              (367, 7), (385, 11), (420, 5), (END, 0))
# his neck, from its root up: each bit of it a little after the one below it; the head makes up what's left to face as FACE has it (+ down, - up)
NECK = Curve((0, -20), (36, -29), (190, -30), (228, -28), (242, -6), (254, 12), (268, 20), (284, 27), (295, 28), (303, 14), (310, 0), (313, -12), (316, -19), (318, -18), (320, -8),
             (322, -5), (325, -4), (367, -6), (384, 4), (412, -8), (END, -20))
NECK2 = Curve((0, 0), (36, -5), (190, -6), (232, -5), (248, 6), (260, 14), (272, 17), (288, 21), (298, 20), (306, 10), (312, -3), (316.5, -11), (318.5, -10), (320.6, -3), (322.4, -4),
              (326, -6), (367, -6), (388, 3), (416, 0), (END, 0))
FACE = Curve((0, 9), (46, 10), (190, 9), (230, 12), (242, 30), (252, 46), (264, 52), (272, 62), (284, 78), (296, 85), (303, 58), (310, 8), (313, -28), (316, -58), (318, -60), (320, -34),
             (322, 0), (324, 3), (328, 0), (367, 0), (376, 8), (392, 24), (414, 18), (END, 11))
REACH = Curve((0, 0), (150, 1), (295, 0), (310, 2), (316, 2.5), (322, 5), (326, 5), (367, 4), (400, 1), (END, 0))
JAW = Curve((0, 3), (40, 5), (190, 6), (250, 9), (280, 7), (295, 5), (303, 14), (310, 24), (316, 40), (320, 46), (322, 50), (340, 48), (367, 46), (376, 30), (396, 14), (420, 4),
            (END, 0))
# arms: ahead and up (-) or back (+), out from his sides, bent (+), claws spread (-)
ARM = Curve((0, -2), (90, 6), (190, 8), (234, 4), (252, -16), (270, -22), (295, 2), (309, 8), (312, 0), (314, -32), (316, -66), (318, -76), (320, -66), (322, -34), (325, -16),
            (332, -26), (367, -30), (384, -20), (412, -6), (END, -2))
WIDE = Curve((0, 0), (190, -2), (234, 4), (256, 24), (272, 20), (295, 12), (309, 12), (313, 24), (316, 42), (318, 48), (320, 60), (322, 62), (326, 52), (340, 46), (367, 42),
             (390, 20), (420, 6), (END, 0))
FORE = Curve((0, 8), (190, 10), (252, 4), (270, 8), (295, 24), (309, 24), (314, 4), (316, -4), (319, -8), (322, -4), (326, 10), (367, 6), (390, 12), (END, 8))
CLAWS = Curve((0, 4), (190, 0), (252, -10), (295, 12), (309, 10), (314, -14), (316, -28), (322, -24), (330, -18), (367, -18), (392, 0), (END, 4))
# legs trailing behind him, and under him, treading the water, as he stands up in it
THIGH = Curve((0, 10), (232, 12), (262, 18), (295, 12), (316, 4), (322, 20), (367, 18), (410, 12), (END, 10))
SHIN = Curve((0, -4), (232, 4), (270, 20), (316, 14), (322, 22), (367, 20), (END, -4))
FOOT = Curve((0, 20), (232, 24), (270, 26), (367, 26), (END, 20))
LIFT = Curve((0, 1), (232, 1), (256, 0.72), (275, 0.42), (295, 0.34), (316, 0.16), (322, 0.55), (367, 0.55), (395, 0.6), (428, 0.95), (END, 1))
SWEEP = Curve((0, 8), (40, 9), (90, 8), (190, 5), (232, 4), (250, 7), (275, 5), (310, 3), (367, 3), (400, 4), (END, 7))
RATE = Curve((0, 0.52), (90, 0.5), (190, 0.38), (232, 0.32), (256, 0.4), (310, 0.25), (367, 0.25), (400, 0.35), (END, 0.5))

_PHASE = [0.0]
for _i in range((END + 2) * 4):
    _PHASE.append(_PHASE[-1] + RATE((_i + 0.5) / 4.0) / 80.0)

BONES, MESH = None, None
AXES = {}


def model():
    global BONES, MESH
    if BONES is None:
        chase.GEO = GEO
        BONES, MESH = chase.meshes()
        rest = {b['name']: b for b in BONES}
        for name in LIT:
            # a plate's own way out of him: from its foot to its point, as its bone's turned in the one that carries it
            b = rest[name]
            pts = MESH[name] - np.array([-b['pivot'][0], b['pivot'][1], b['pivot'][2]])
            tip = pts[np.linalg.norm(pts, axis=1).argmax()]
            r = b.get('rotation', [0, 0, 0])
            v = rp.rot_matrix(math.radians(-r[0]), math.radians(-r[1]), math.radians(r[2]))[:3, :3] @ tip
            v /= np.linalg.norm(v)
            AXES[name] = np.array([-v[0], v[1], v[2]])
    return BONES, MESH


def piston(n, at):
    """A plate out, as a ram drives it: out in four ticks, a little too far, and back to where it's held; slammed home as he fires."""
    x = n - at
    if x <= 0.0:
        return 0.0
    out = math.sin(min(x / 4.0, 1.0) * math.pi / 2.0) + 0.14 * math.sin(math.pi * min(max((x - 2.0) / 7.0, 0.0), 1.0))
    if n > FIRE - 2:
        y = n - (FIRE - 2)
        return 1.0 - 1.15 * min(y / 2.0, 1.0) ** 2 if y <= 2.0 else -0.15 * max(0.0, 1.0 - (y - 2.0) / 3.0)
    return out


def motion(n):
    model()
    p = Pose()
    w = TAU * _PHASE[int(round(min(max(n, 0.0), END) * 4))]
    t = n / 20.0
    sweep = SWEEP(n)
    swims = 1.0 - ease(n, 236.0, 270.0) * (1.0 - ease(n, 395.0, 440.0))
    fires = ease(n, FIRE - 1, FIRE + 1) * (1.0 - ease(n, STOP, STOP + 8))
    builds = 0.5 * ease(n, 60.0, 230.0) * (1.0 - ease(n, 236.0, 262.0)) + ease(n, 284.0, 309.0) * (1.0 - ease(n, 309.0, 312.0))
    # all of him shaking with what's building in him, and with what's pouring out of him
    shiver = math.sin(TAU * 5.3 * t) + 0.6 * math.sin(TAU * 7.9 * t + 1.0)
    shake = (0.25 * builds + 0.55 * fires) * shiver
    # driven back by it as it leaves him, and leaning into it again
    recoil = math.exp(-max(n - FIRE, 0.0) / 5.0) * math.sin(min(max(n - FIRE, 0.0) / 3.0, 1.0) * math.pi / 2.0) * (1.0 if n > FIRE else 0.0)
    spent = ease(n, STOP + 4, STOP + 20) * (1.0 - ease(n, 420.0, END))
    heave = spent * math.sin(TAU * (n - STOP) / 34.0)
    bob = math.sin(2.0 * w)
    lean, low, chest, neck, neck2 = LEAN(n), LOW(n), CHEST(n), NECK(n), NECK2(n)

    p.pos('Root', 0.0, (HIP(n) + SINK) / UNIT - HIPS + 0.5 * swims * bob, SURGE(n) + 3.0 * recoil)
    p.rot('Root', lean + 0.6 * swims * bob, 0.35 * sweep * math.sin(w + 0.7) * swims, (0.45 * swims + 0.25) * sweep * math.sin(w + 0.4))
    p.rot('Metalbody', low - 2.0 * recoil + 0.3 * shake, -0.5 * sweep * swims * math.sin(w + 0.5), 0.0)
    p.rot('Chest', chest - 4.0 * recoil + 0.6 * shake - 1.6 * heave, -0.5 * sweep * swims * math.sin(w + 0.3), -0.2 * sweep * math.sin(w) + 0.5 * shake)
    p.rot('Neck', neck - 2.0 * recoil + 0.4 * shake, 0.3 * sweep * swims * math.sin(w + 0.1), 0.0)
    p.pos('neck2', 0.0, 0.0, -REACH(n) + 0.8 * recoil)
    p.rot('neck2', neck2 - 0.3 * shake, 0.2 * sweep * swims * math.sin(w), 0.0)
    # (its beam doesn't shake about with him: what his neck and back do, his head undoes)
    p.rot('Head', FACE(n) - lean - low - chest - neck - neck2 + 8.0 * recoil - 1.3 * shake * fires + 2.5 * heave, 0.1 * sweep * swims * math.sin(w), -0.5 * sweep * swims * math.sin(w + 0.2))
    p.rot('Jew', JAW(n) + 0.8 * shake * fires + 4.0 * max(0.0, heave))
    stroke = 7.0 * swims * math.sin(w)
    p.arms((ARM(n) + 1.5 * shake, 0.0, WIDE(n) + 1.2 * shake), (FORE(n) - 0.8 * shake, 0.0, 0.0), (0.25 * ARM(n), 0.0, 0.0), CLAWS(n))
    p.rot('Right_arm', stroke)
    p.rot('Left_arm', -stroke + 9.0 * math.sin(math.pi * ease(n, 312.0, 324.0)), 0.0, -6.0 * math.sin(math.pi * ease(n, 311.0, 325.0)))       # (not quite the one the other's mirror)
    kick = 0.9 * sweep * math.sin(w - 0.6)
    p.rot('Leg', THIGH(n) + kick)
    p.rot('Leg2', THIGH(n) - kick)
    p.rot('Leg_bone', SHIN(n) + 0.6 * kick)
    p.rot('Leg_bone2', SHIN(n) - 0.6 * kick)
    p.rot('Foot', FOOT(n))
    p.rot('Foot2', FOOT(n))
    for i, bone in enumerate(TAIL):
        lift = LIFT(max(0.0, n - 1.2 * i))
        p.rot(bone, SWIM_TAIL[i] * lift, sweep * (0.45 + 0.23 * i) * math.sin(w - 0.62 * i), 0.0)
    for name, at in LIT.items():
        p.pos(name, *(AXES[name] * OUT[name] * piston(n, at)))
    return p


def clip(poses, slack=(0.15, 0.06)):
    """Every channel with keys where it takes them to stay within slack (degrees, units) of the poses: close together through the snap, far apart elsewhere."""
    n = len(poses) - 1
    bones = {}
    for bone in sorted({k for p in poses for k in p}):
        out = {}
        for channel, near in zip(('rotation', 'position'), slack):
            v = np.array([p.get(bone, {}).get(channel, [0.0, 0.0, 0.0]) for p in poses], float)
            if np.abs(v).max() < 5e-3:
                continue
            keys = [0, n]
            while True:
                times, values = np.array(keys, float), v[keys]
                off = np.array([np.abs(evaluate(times, values, i) - v[i]).max() for i in range(n + 1)])
                worst = int(off.argmax())
                if off[worst] < near or worst in keys:
                    break
                # (the worst of every stretch at once: one at a time is slow)
                new = {a + 1 + int(off[a + 1:b].argmax()) for a, b in zip(keys, keys[1:]) if b - a > 1 and off[a + 1:b].max() >= near}
                keys = sorted(set(keys) | new)
            out[channel] = {'%.4f' % (k / 20.0): {'post': [round(float(x), 2) for x in v[k]], 'lerp_mode': 'catmullrom'} for k in keys}
        if out:
            bones[bone] = out
    return {'loop': 'hold_on_last_frame', 'animation_length': n / 20.0, 'bones': bones}


def main():
    bones, mesh = model()
    made = clip([motion(i) for i in range(END + 1)])
    with open(ANIMATIONS) as f:
        text = f.read()
    # (one line of its own, first of them all: the rest of the file isn't touched)
    lines = [x for x in text.split('\n') if not x.startswith('  "%s": ' % NAME)]
    at = lines.index(' "animations": {')
    lines.insert(at + 1, '  "%s": %s,' % (NAME, json.dumps(made, separators=(',', ':'))))
    json.loads('\n'.join(lines))
    with open(ANIMATIONS, 'w') as f:
        f.write('\n'.join(lines))
    os.makedirs(DATA, exist_ok=True)
    with open(os.path.join(DATA, 'motion.json'), 'w') as f:
        json.dump({'made by': 'tools/make_sea_breath.py', 'lit': LIT, 'points': chase.points(bones, mesh)}, f, separators=(',', ':'))
        f.write('\n')
    print('wrote %s, %d ticks, %.0f kB' % (NAME, END, len(lines[at + 1]) / 1e3))


def over(v):
    """A model-space point as (to his right, up from the water, ahead), blocks."""
    return np.array([v[0] * UNIT, v[1] * UNIT - SINK, -v[2] * UNIT])


def measure():
    bones, mesh = model()
    pts = chase.points(bones, mesh)
    print(' tick   hips  crown  snout  chin  shoulder  lowest | mouth ahead, up | face | highest fin')
    for n in list(range(0, 300, 20)) + list(range(300, 330, 2)) + list(range(330, END + 1, 15)):
        m = rp.bone_matrices(bones, motion(n))
        at = lambda k: over(m[pts[k][0]] @ np.array([-pts[k][1], pts[k][2], pts[k][3], 1.0]))
        face = m['Head'][:3, :3] @ np.array([0.0, 0.0, -1.0])
        low = min(over(m[k] @ np.r_[q[q[:, 1].argmin()], 1.0])[1] for k, q in mesh.items() if k != 'B')
        mouth = (at('upper_teeth') + at('lower_teeth')) / 2.0
        print('%5d %6.1f %6.1f %6.1f %6.1f %6.1f %6.1f | %6.1f %6.1f | %4.0f | %5.1f' % (n, HIP(n), at('crown')[1], at('snout')[1], at('chin')[1], at('shoulder_right')[1], low,
              mouth[2], mouth[1], math.degrees(math.asin(np.clip(face[1], -1, 1))), max(at(k)[1] for k in pts if k.startswith('fin_'))))


def look(n, out, view='side', size=380):
    y0 = SINK / UNIT
    eye = {'side': (150.0, y0 + 22, -40.0), 'front': (38.0, y0 + 12, -175.0), 'back': (-50.0, y0 + 50, 190.0), 'three': (105.0, y0 + 18, -120.0)}[view]
    aim = (0.0, y0 + (16 if view != 'back' else 0), 10.0 if view == 'side' else 0.0)
    sea = [(np.array([[x, y0, z], [x + 24, y0, z], [x + 24, y0, z + 1.2], [x, y0, z + 1.2]], float), (0.20, 0.55, 0.70)) for z in range(-160, 170, 8) for x in range(-168, 168, 24)]
    sea += [(q[::-1], c) for q, c in sea]
    return rp.render(GEO, SKIN, out, pose=motion(n), size=size, width=int(size * 1.5), camera={'eye': eye, 'target': aim, 'fov': 52.0}, props=sea, bg=((120, 140, 160), (40, 60, 75)))


def sheet(out, ticks, view='side', cols=4):
    from concurrent.futures import ProcessPoolExecutor
    from PIL import Image, ImageDraw
    files = [out + '.%d.png' % i for i in range(len(ticks))]
    with ProcessPoolExecutor(4) as pool:
        list(pool.map(look, ticks, files, [view] * len(ticks)))
    ims = [Image.open(f).convert('RGB') for f in files]
    w, h = ims[0].size
    big = Image.new('RGB', (w * cols, h * ((len(ims) + cols - 1) // cols)))
    for i, im in enumerate(ims):
        ImageDraw.Draw(im).text((6, 6), 'tick %d' % ticks[i], fill=(255, 255, 0))
        big.paste(im, (i % cols * w, i // cols * h))
        os.remove(files[i])
    big.save(out)


if __name__ == '__main__':
    if '--measure' in sys.argv:
        measure()
    elif '--sheet' in sys.argv:
        i = sys.argv.index('--sheet')
        sheet(sys.argv[i + 1], [int(x) for x in sys.argv[i + 2:] if x.isdigit()], sys.argv[sys.argv.index('--view') + 1] if '--view' in sys.argv else 'side')
    else:
        main()
