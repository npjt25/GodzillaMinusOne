#!/usr/bin/env python3
"""
Moves animations from GojiDraw and Wan Mine's Bedrock "Godzilla -0.0" add-on (v0.1.0; the reference the owner supplied)
onto this mod's own Godzilla skeletons (Minus One's and Minus Zero's, which share one: Root, Allleg, Leg..., Body,
bone11..bone18, Metalbody, Chest, Neck, neck2, Head, Jew, the arms), keeping their models, proportions and textures.

    python3 tools/retarget_bedrock.py <Gojidraw_gmz_RP dir> [--only NAME,...] [--preview DIR] [--report FILE]

Nothing from the add-on is copied into the mod: its animations are only read, posed on its own skeleton, and the motion
is measured and put onto ours. How:

  * Each frame (20 a second) the reference is posed on its own skeleton, every clip its controller state plays at once
    added together, as Bedrock does (the tail swipe is tail_swinng with tail_swing_g on top; a roar is roarN with the idle
    it's played over; a scratch is attackN over the idle).
  * Each of our bones is given the change in world orientation of the reference bone it stands for (its "delta" from
    the reference's rest pose: D = R_ref(t) R_ref_rest^-1), on top of our own rest pose; turned back into a rotation
    in its parent's frame, then into Bedrock/GeckoLib Euler angles (z y x), each kept continuous with the frame before.
    That keeps how each part of him moves in the world (how far his hips turn, his chest leans, his head drops) though
    his bones are built differently (the reference's legs and tail are modelled hanging and turned into place; ours
    aren't). Bones in between (his belly: half his hips' and half his chest's) are blended; his tail (8 bones in the
    reference, 6 here) is matched by how far along it each bone is.
  * Where he is: his hips' movement (and the reference's own bone translations, its legs' and arms') scaled down to his
    size (k: the ratio of their hip heights), about the point on the ground between his feet.
  * The tail swipe's whole-body spin (tail_swing_g's Root3: a full turn, 1.5-4.5 s, about his right foot) is taken out
    of the animation and written as his turn (TailWhip turns the entity through it, about that foot), with the path his
    tail's joints take each tick for its blows; the left swipe is its mirror image.
  * Minus Zero's charge is fitted to the timeline the game already runs his breath on (its beam starting, ending, its
    surge), the reference's own phases stretched onto it, and his beam (bone B) and its timing kept as they were.

Writes the animations into animations/entity/godzilla.animation.json and godzilla_minus_zero.animation.json (and the
tail swipe's paths into tail_whip/), and with --preview, sheets of the reference and ours side by side at 0%, 10% ...
100% of each, from several angles.
"""
import json
import math
import os
import re
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402
import make_tail_whip as mtw  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'godzillaminusone')
FPS = 20
PREFIX = 'animation.gojidraw_g_minus_zero.'

# ------------------------------------------------------------------ the bones: ours <- the reference's
# (a list: their world deltas blended equally; a dict: weighted)
MAP = {
    'Root': 'root',
    'Body': 'Body2',
    'Metalbody': {'Body2': 0.5, 'Body': 0.5},
    'Chest': 'Body',
    'Neck': 'neck',
    'neck2': 'neck2',
    'Head': 'jaw2',
    'Jew': 'Jaw',
    'Right_arm': 'arm', 'bone': 'elbow', 'bone2': 'Hand', 'Finger': 'Finger5', 'bone3': 'Finger2',
    'Left_arm': 'arm2', 'bone4': 'elbow2', 'bone5': 'Hand2', 'Finger2': 'Finger16', 'bone6': 'Finger13',
    'Leg': 'leg_2', 'Leg_bone': 'knee2', 'Foot': 'foot2',
    'Leg2': 'leg_1', 'Leg_bone2': 'knee', 'Foot2': 'foot',
}
SRC_TAIL = ['tail', 'tail2', 'tail3', 'tail4', 'tail5', 'tail6', 'tail7', 'tail8']
SRC_TAIL_TIP = np.array([-0.33, -460.0, 6.75])      # the end of its tail (tail8's last cubes), its own (unposed) space
TGT_TAIL = mtw.TAIL
TGT_TAIL_TIP = mtw.TIP
# bones whose translation in the reference is carried over (scaled), ours <- theirs
MOVES = {'Leg': ['leg2', 'leg_2'], 'Leg2': ['leg', 'leg_1'], 'Foot': ['foot2', 'Real_feet2'], 'Foot2': ['foot', 'Real_feet'],
         'Leg_bone': ['knee2'], 'Leg_bone2': ['knee'], 'Right_arm': ['arm'], 'Left_arm': ['arm2'],
         'Head': ['Head', 'jaw2'], 'Jew': ['Jaw'], 'neck2': ['neck2']}

# ------------------------------------------------------------------ what to make
# clips: the reference clips played together (name, offset seconds); length; which of our files; what it's called here
CLIPS = {
    'tail_swipe': dict(src=[('tail_swinng', 0.0), ('tail_swing_g', 0.0)], length=5.5, models=('godzilla', 'godzilla_minus_zero'),
                       out='animation.gojira.tail_whip_{side}', spin=True),
    'stomp_1': dict(src=[('stomp', 0.0)], length=4.1667, models=('godzilla', 'godzilla_minus_zero'), out='animation.gojira.stomp_1'),
    'stomp_2': dict(src=[('stomp2', 0.0)], length=4.1667, models=('godzilla', 'godzilla_minus_zero'), out='animation.gojira.stomp_2'),
    'scratch_1': dict(src=[('attack1', 0.0), ('idle', 0.0)], length=2.875, models=('godzilla', 'godzilla_minus_zero'),
                      out='animation.gojira.scratch_1'),
    'scratch_2': dict(src=[('attack2', 0.0), ('idle', 0.0)], length=2.875, models=('godzilla', 'godzilla_minus_zero'),
                      out='animation.gojira.scratch_2'),
    'roar_1': dict(src=[('roar2', 0.0), ('idle', 0.0)], length=15.6667, models=('godzilla_minus_zero',), out='animation.gojira.roar_1'),
    'roar_2': dict(src=[('roar3', 0.0), ('idle2', 0.0)], length=17.625, models=('godzilla_minus_zero',), out='animation.gojira.roar_2'),
    'roar_3': dict(src=[('roar4', 0.0), ('idle2', 0.0)], length=10.375, models=('godzilla_minus_zero',), out='animation.gojira.roar_3'),
    'charge_zero': dict(src=[('heat_ray', 0.0), ('heat_ray_st', 0.0)], length=31.6667, models=('godzilla_minus_zero',),
                        out='animation.gojira.charge_zero', warp='surge'),
    'charge_zero_full': dict(src=[('heat_ray', 0.0), ('heat_ray_st', 0.0)], length=25.6667, models=('godzilla_minus_zero',),
                             out='animation.gojira.charge_zero_full', warp='single'),
    # claw_up: a held pose of the reference's hands (its three long fingers raised from the knuckle, the lowest one's
    # tip curled under, the thumb barely moved), a 1.96 s loop of one pose that nothing in the add-on plays; here over
    # its idle, one idle long (6.25 s, so it loops cleanly). Only here are its fingertips matched to our claws as well
    # (each claw to the last joint of the finger at its height; the thumb's to the thumb's).
    'claw_up': dict(src=[('claw_up', 0.0), ('idle', 0.0)], length=6.25, models=('godzilla', 'godzilla_minus_zero'),
                    out='animation.gojira.claw_up',
                    map={'o4': 'Finger7', 'o5': 'Finger10', 'o6': 'Finger25', 'o7': 'Finger4',
                         'o': 'Finger18', 'o2': 'Finger21', 'o3': 'Finger24', 'o8': 'Finger15'}),
}

# Sound and particle keyframes (the reference's, at its moments, as this mod's own sounds and effects): the stomps' at
# the frame the foot comes down (1.6 s: the reference's hit is at 1.58 s, its dust at 1.625 s) at that foot; the
# scratches' growl as they start (as the reference's); the roars' rings as the jaw opens wide (their roars themselves
# are sent by the server, to carry: GodzillaMinusZeroEntity.ROARS).
EVENTS = {
    'stomp_1': {'sound_effects': {'1.5500': {'effect': 'godzilla.stomp'}},
                'particle_effects': {'1.6000': {'effect': 'stomp_ring', 'locator': 'foot_r'},
                                     '1.6010': {'effect': 'stomp_dust', 'locator': 'foot_r'}}},
    'stomp_2': {'sound_effects': {'1.5500': {'effect': 'godzilla.stomp'}},
                'particle_effects': {'1.6000': {'effect': 'stomp_ring', 'locator': 'foot_l'},
                                     '1.6010': {'effect': 'stomp_dust', 'locator': 'foot_l'}}},
    'scratch_1': {'sound_effects': {'0.0000': {'effect': 'godzilla.attack'}}},
    'scratch_2': {'sound_effects': {'0.0000': {'effect': 'godzilla.attack'}}},
    'roar_1': {'particle_effects': {'1.7500': {'effect': 'roar_ring', 'locator': 'y'}}},
    'roar_2': {'particle_effects': {'1.7500': {'effect': 'roar_ring', 'locator': 'y'}}},
    'roar_3': {'particle_effects': {'2.2500': {'effect': 'roar_ring', 'locator': 'y'}}},
}

# Minus Zero's charge: the game's timeline (seconds into its animation: GodzillaEntity's ticks less ANIM_TRANSITION)
# against the reference's. Its beam: from 14.9167 s (ours) / 22.25 s (theirs).
BEAM_OURS = 14.9167
INHALE_OURS = 9.9
BEAM_END_SINGLE = 19.1667     # the single beam (Full Power, as Minus One's charge) ends
BEAM_END_SURGE = 25.1667      # charge_zero's beam (through its surge) ends
SURGE_CHARGE = 20.3167        # its second charge (the surge's sound)
SURGE_FIRE = 20.9167          # and second blast
THEIRS = dict(inhale=17.75, fire=22.25, fired=26.0, end=30.8333, flare=21.83)


# When each of his plates lights (ours, seconds), from the reference's twenty glow stages (glow1 at the tip of its tail
# ... glow20 at its neck, 0.5 to 16.04 s into heat_ray), each of our plates given the time of the stage as far along
# his back (tail tip 0, head 1) as it is, through the same stretch as his charge (17.75 s of theirs -> 9.9 of ours):
# see GodzillaMinusZeroRenderer.BEDROCK_PLATE_TIMES. A crackle (godzilla.charge) as each row lights.
CHARGE_CRACKLES = [0.32, 2.43, 3.72, 4.73, 5.26, 5.74, 6.5, 7.34, 7.67, 8.0, 8.42, 8.55]

# ...and each plate's own time (GodzillaMinusZeroRenderer.BEDROCK_PLATE_TIMES; the plates either side of one, its own),
# against when it punched up in his old charge (GodzillaRenderer.PLATE_TIMES): each punches up as it lights.
BEDROCK_PLATE_TIMES = {'T22': 0.32, 'T21': 2.43, 'T20': 3.72, 'T19': 4.73, 'T18': 5.26, 'T17': 5.74, 'T16': 6.5,
                       'T15': 7.34, 'T12': 7.65, 'T13': 7.69, 'T14': 7.69, 'T7': 8.0, 'T8': 7.99, 'T9': 7.99,
                       'T4': 8.43, 'T5': 8.42, 'T6': 8.42, 'T': 8.52, 'T2': 8.52, 'T3': 8.51, 'T10': 8.57, 'T11': 8.57}
OLD_PLATE_TIMES = {'T22': 0.08, 'T21': 0.17, 'T20': 0.25, 'T19': 3.29, 'T18': 4.38, 'T17': 5.12, 'T16': 5.58,
                   'T15': 6.0, 'T12': 6.29, 'T13': 6.29, 'T14': 6.29, 'T7': 6.67, 'T8': 6.67, 'T9': 6.67,
                   'T4': 7.21, 'T5': 7.21, 'T6': 7.21, 'T': 7.88, 'T2': 7.88, 'T3': 7.88, 'T10': 8.54, 'T11': 8.54}
# (his first charge's punch-ups are all before this; his second's, and the in-breath's, after)
FIRST_CHARGE_END = 9.5


def retime_plate(bone, ch):
    """A plate's channels from his old charge, its first punch-up moved to when it lights now."""
    base = bone[:-5] if bone.endswith('_side') else bone
    if base not in BEDROCK_PLATE_TIMES:
        return ch
    d = BEDROCK_PLATE_TIMES[base] - OLD_PLATE_TIMES[base]
    out = {}
    for chan, kf in ch.items():
        if not isinstance(kf, dict):
            out[chan] = kf
            continue
        early = [v for k, v in kf.items() if float(k) < FIRST_CHARGE_END]
        moves = any(any(abs(float(x)) > 1e-6 for x in (v if isinstance(v, list) else v.get('vector', v.get('post', [0]))))
                    for v in early)
        if not moves:
            out[chan] = kf
            continue
        keys = {}
        for k, v in kf.items():
            t = float(k)
            keys['%.4f' % (max(0.0, t + d) if t < FIRST_CHARGE_END else t)] = v
        out[chan] = dict(sorted(keys.items(), key=lambda kv: float(kv[0])))
    return out


def warp_single(t):
    """Ours -> theirs, for the single beam (25.67 s)."""
    return piecewise(t, [(0.0, 0.0), (INHALE_OURS, THEIRS['inhale']), (BEAM_OURS, THEIRS['fire']),
                         (BEAM_END_SINGLE, THEIRS['fired']), (25.6667, THEIRS['end'])])


def piecewise(t, pts):
    for (a, x), (b, y) in zip(pts, pts[1:]):
        if t <= b:
            return x + (y - x) * (t - a) / max(b - a, 1e-9)
    return pts[-1][1]


# ------------------------------------------------------------------ loading
def load_json(path):
    return json.loads(re.sub(r'//[^\n]*', '', open(path, encoding='utf-8-sig').read()))


class Ref:
    """The reference: its skeleton and its animations."""

    def __init__(self, rp_dir):
        geo = load_json(os.path.join(rp_dir, 'models', 'entity', 'gojidraw_g_minus_zero.geo.json'))
        self.bones = geo['minecraft:geometry'][0]['bones']
        self.by = {b['name']: b for b in self.bones}
        self.anims = load_json(os.path.join(rp_dir, 'animations', 'gojidraw_g_minus_zero.animation.json'))['animations']
        self.anim_path = os.path.join(rp_dir, 'animations', 'gojidraw_g_minus_zero.animation.json')
        self.tex = os.path.join(rp_dir, 'textures', 'gojidraw_minus_zero', 'entity', 'gojidraw_g_minus_zero', 'gojidraw_g_minus_zero.png')
        self.geo_path = os.path.join(rp_dir, 'models', 'entity', 'gojidraw_g_minus_zero.geo.json')

    def clip(self, name):
        return self.anims[PREFIX + name]

    def pose(self, parts, t):
        """Its pose at t: every clip in parts (name, offset) added together, each held at its end (or looped)."""
        out = {}
        for name, off in parts:
            a = self.clip(name)
            length = float(a.get('animation_length', 0.0))
            tt = t - off
            if tt < 0.0:
                continue
            if a.get('loop') is True and length > 0:
                tt = tt % length
            else:
                tt = min(tt, length)
            for bone, ch in a.get('bones', {}).items():
                for c in ('rotation', 'position', 'scale'):
                    if c not in ch:
                        continue
                    v = rp._sample(ch[c], tt)
                    o = out.setdefault(bone, {})
                    if c == 'scale':
                        o[c] = [p * q for p, q in zip(o.get(c, [1.0, 1.0, 1.0]), v)]
                    else:
                        o[c] = [p + q for p, q in zip(o.get(c, [0.0, 0.0, 0.0]), v)]
        return out


# ------------------------------------------------------------------ rotations
def euler_zyx(R):
    """(a, b, c) radians with R = Rz(c) Ry(b) Rx(a), and its other solution."""
    b = math.asin(max(-1.0, min(1.0, -R[2, 0])))
    if abs(math.cos(b)) > 1e-6:
        a = math.atan2(R[2, 1], R[2, 2])
        c = math.atan2(R[1, 0], R[0, 0])
    else:
        a = math.atan2(-R[1, 2], R[1, 1])
        c = 0.0
    return (a, b, c), (a + math.pi, math.pi - b, c + math.pi)


def to_anim(R, rest, prev):
    """Our bone's local rotation matrix -> its animation's rotation (Bedrock degrees, on top of its rest rotation),
    the solution nearest the frame before."""
    rx, ry, rz = rest
    best = None
    for a, b, c in euler_zyx(R):
        v = [-math.degrees(a) - rx, -math.degrees(b) - ry, math.degrees(c) - rz]
        if prev is not None:
            v = [x + 360.0 * round((p - x) / 360.0) for x, p in zip(v, prev)]
            d = sum((x - p) ** 2 for x, p in zip(v, prev))
        else:
            v = [((x + 180.0) % 360.0) - 180.0 for x in v]
            d = sum(x * x for x in v)
        if best is None or d < best[0]:
            best = (d, v)
    return best[1]


def quat(R):
    t = np.trace(R)
    if t > 0:
        s = math.sqrt(t + 1.0) * 2
        q = np.array([0.25 * s, (R[2, 1] - R[1, 2]) / s, (R[0, 2] - R[2, 0]) / s, (R[1, 0] - R[0, 1]) / s])
    else:
        i = int(np.argmax([R[0, 0], R[1, 1], R[2, 2]]))
        if i == 0:
            s = math.sqrt(1.0 + R[0, 0] - R[1, 1] - R[2, 2]) * 2
            q = np.array([(R[2, 1] - R[1, 2]) / s, 0.25 * s, (R[0, 1] + R[1, 0]) / s, (R[0, 2] + R[2, 0]) / s])
        elif i == 1:
            s = math.sqrt(1.0 + R[1, 1] - R[0, 0] - R[2, 2]) * 2
            q = np.array([(R[0, 2] - R[2, 0]) / s, (R[0, 1] + R[1, 0]) / s, 0.25 * s, (R[1, 2] + R[2, 1]) / s])
        else:
            s = math.sqrt(1.0 + R[2, 2] - R[0, 0] - R[1, 1]) * 2
            q = np.array([(R[1, 0] - R[0, 1]) / s, (R[0, 2] + R[2, 0]) / s, (R[1, 2] + R[2, 1]) / s, 0.25 * s])
    return q / np.linalg.norm(q)


def mat(q):
    w, x, y, z = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                     [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def slerp(qa, qb, f):
    d = float(np.dot(qa, qb))
    if d < 0:
        qb, d = -qb, -d
    if d > 0.9995:
        q = qa + f * (qb - qa)
        return q / np.linalg.norm(q)
    th = math.acos(d)
    return (math.sin((1 - f) * th) * qa + math.sin(f * th) * qb) / math.sin(th)


def blend(rots, weights):
    """A weighted blend of rotations (by successive slerps)."""
    q = quat(rots[0])
    acc = weights[0]
    for R, w in zip(rots[1:], weights[1:]):
        acc += w
        q = slerp(q, quat(R), w / acc)
    return mat(q)


def yaw_about(point, deg):
    """GeckoLib-space 4x4: a turn of deg (Bedrock degrees, clockwise from above) about a vertical line through point."""
    R = rp.rot_matrix(0.0, math.radians(-deg), 0.0)
    return rp.affine(t=point) @ rp.affine(R=R) @ rp.affine(t=-np.asarray(point))


def minrot(a, b):
    """The smallest rotation taking unit vector a to unit vector b."""
    a = a / np.linalg.norm(a)
    b = b / np.linalg.norm(b)
    v = np.cross(a, b)
    c = float(np.dot(a, b))
    if c < -0.999999:
        axis = np.cross(a, [1.0, 0.0, 0.0])
        if np.linalg.norm(axis) < 1e-6:
            axis = np.cross(a, [0.0, 1.0, 0.0])
        axis /= np.linalg.norm(axis)
        return 2 * np.outer(axis, axis) - np.eye(3)
    vx = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]])
    return np.eye(3) + vx + vx @ vx / (1 + c)


# ------------------------------------------------------------------ the retarget
class Target:
    def __init__(self, model):
        self.model = model
        self.geo_path = os.path.join(ASSETS, 'geo', 'entity', model + '.geo.json')
        self.anim_path = os.path.join(ASSETS, 'animations', 'entity', model + '.animation.json')
        self.bones = json.load(open(self.geo_path))['minecraft:geometry'][0]['bones']
        self.by = {b['name']: b for b in self.bones}
        self.order = []
        seen = set()

        def visit(name):
            if name in seen:
                return
            p = self.by[name].get('parent')
            if p in self.by:
                visit(p)
            seen.add(name)
            self.order.append(name)
        for b in self.bones:
            visit(b['name'])
        self.rest = rp.bone_matrices(self.bones, {})
        tex = os.path.join(ASSETS, 'textures', 'entity', model + '.png')
        self.tex = tex if os.path.exists(tex) else os.path.join(ASSETS, 'textures', 'entity', 'godzilla.png')


def g(v):
    """Bedrock model coordinates <-> GeckoLib's (x negated)."""
    return np.array([-v[0], v[1], v[2]], dtype=float)


def arc(points):
    d = [0.0]
    for a, b in zip(points, points[1:]):
        d.append(d[-1] + float(np.linalg.norm(np.asarray(b) - np.asarray(a))))
    return [x / d[-1] for x in d]


class Retarget:
    def __init__(self, ref, tgt):
        self.ref, self.tgt = ref, tgt
        self.map = dict(MAP)        # (a clip's own extra bones added: its spec's map)
        self.ref_rest = rp.bone_matrices(ref.bones, {})
        # sizes: hip heights above the ground
        self.k = tgt.by['Leg']['pivot'][1] / ref.by['leg2']['pivot'][1]
        # the point on the ground between his feet, in each
        self.c_ref = self.mid_feet(self.ref_rest, ref.by, 'foot', 'foot2')
        self.c_tgt = self.mid_feet(tgt.rest, tgt.by, 'Foot', 'Foot2')
        # the tails, by how far along them
        rp_tail = [self.ref_rest[b] @ np.append(g(ref.by[b]['pivot']), 1.0) for b in SRC_TAIL]
        rp_tail.append(self.ref_rest[SRC_TAIL[-1]] @ np.append(g(SRC_TAIL_TIP), 1.0))
        tp_tail = [tgt.rest[b] @ np.append(g(tgt.by[b]['pivot']), 1.0) for b in TGT_TAIL]
        tp_tail.append(tgt.rest[TGT_TAIL[-1]] @ np.append(g(TGT_TAIL_TIP), 1.0))
        sa = arc([p[:3] for p in rp_tail])
        ta = arc([p[:3] for p in tp_tail])
        self.src_mid = [(a + b) / 2 for a, b in zip(sa, sa[1:])]
        self.tail_weights = {}
        for i, bone in enumerate(TGT_TAIL):
            m = (ta[i] + ta[i + 1]) / 2
            j = 0
            while j + 1 < len(self.src_mid) and self.src_mid[j + 1] < m:
                j += 1
            if m <= self.src_mid[0]:
                self.tail_weights[bone] = {SRC_TAIL[0]: 1.0}
            elif j + 1 >= len(self.src_mid):
                self.tail_weights[bone] = {SRC_TAIL[-1]: 1.0}
            else:
                f = (m - self.src_mid[j]) / (self.src_mid[j + 1] - self.src_mid[j])
                self.tail_weights[bone] = {SRC_TAIL[j]: 1.0 - f, SRC_TAIL[j + 1]: f}

    @staticmethod
    def mid_feet(mats, by, a, b):
        pa = (mats[a] @ np.append(g(by[a]['pivot']), 1.0))[:3]
        pb = (mats[b] @ np.append(g(by[b]['pivot']), 1.0))[:3]
        m = (pa + pb) / 2
        return np.array([m[0], 0.0, m[2]])

    def map_point(self, p):
        """A point in the reference's space -> ours (GeckoLib space)."""
        return self.c_tgt + self.k * (np.asarray(p[:3]) - self.c_ref)

    def deltas(self, src_mats):
        """World rotation change of each reference bone we use, from its rest."""
        D = {}

        def d(name):
            if name not in D:
                D[name] = src_mats[name][:3, :3] @ self.ref_rest[name][:3, :3].T
            return D[name]
        out = {}
        for tb, sb in self.map.items():
            if isinstance(sb, str):
                out[tb] = d(sb)
            else:
                out[tb] = blend([d(n) for n in sb], list(sb.values()))
        for tb, w in self.tail_weights.items():
            out[tb] = blend([d(n) for n in w], list(w.values()))
        return out

    def frame(self, src_pose, prev, pre=None):
        """Our pose for the reference's pose (src_pose); pre: a 4x4 put before every reference world matrix (the
        tail swipe's spin taken out)."""
        ref, tgt = self.ref, self.tgt
        sm = rp.bone_matrices(ref.bones, src_pose)
        if pre is not None:
            sm = {k: pre @ v for k, v in sm.items()}
        D = self.deltas(sm)
        world = {}
        pose = {}
        for name in tgt.order:
            b = tgt.by[name]
            parent = b.get('parent')
            PW = world[parent] if parent in world else np.eye(4)
            rest_local_rot = b.get('rotation', [0.0, 0.0, 0.0])
            if name in D:
                Wr = D[name] @ tgt.rest[name][:3, :3]
                Rl = PW[:3, :3].T @ Wr
                rot = to_anim(Rl, rest_local_rot, (prev or {}).get(name, {}).get('rotation'))
            else:
                rot = [0.0, 0.0, 0.0]
            ch = {'rotation': rot}
            pos = [0.0, 0.0, 0.0]
            if name == 'Root':
                # where his hips go: the reference's root frame carried over about the point between his feet
                F = sm['root'] @ np.linalg.inv(self.ref_rest['root'])
                R = F[:3, :3]
                t = F[:3, 3]
                piv = g(b['pivot'])
                trans = self.c_tgt - R @ self.c_tgt + self.k * (R @ self.c_ref + t - self.c_ref)
                gpos = trans - piv + R @ piv
                pos = [-gpos[0], gpos[1], gpos[2]]
            elif name in MOVES:
                # the reference's own translations of these bones (each in its parent's frame), scaled down
                disp = np.zeros(3)
                for sb in MOVES[name]:
                    p = src_pose.get(sb, {}).get('position')
                    if p and any(abs(x) > 1e-6 for x in p):
                        sp = ref.by[sb].get('parent')
                        disp += sm[sp][:3, :3] @ g(p) if sp in sm else g(p)
                if disp.any():
                    local = PW[:3, :3].T @ (self.k * disp)
                    pos = [-local[0], local[1], local[2]]
            if any(abs(x) > 1e-6 for x in pos):
                ch['position'] = pos
            pose[name] = ch
            # our world matrix with it
            R = rp.rot_matrix(math.radians(-(rest_local_rot[0] + rot[0])), math.radians(-(rest_local_rot[1] + rot[1])),
                              math.radians(rest_local_rot[2] + rot[2]))
            pv = g(b['pivot'])
            world[name] = PW @ rp.affine(t=g(pos)) @ rp.affine(t=pv) @ rp.affine(R=R) @ rp.affine(t=-pv)
        return pose, world, sm

    # -------------------------------------------------------------- his feet on the ground
    def point(self, world, bone):
        return (world[bone] @ np.append(g(self.tgt.by[bone]['pivot']), 1.0))[:3]

    def foot_corners(self, foot):
        """Every cube corner under a foot: (bone, corner in GeckoLib model space)."""
        out = []
        for name, b in self.tgt.by.items():
            p = name
            while p and p != foot:
                p = self.tgt.by[p].get('parent') if p in self.tgt.by else None
            if p != foot:
                continue
            for c in b.get('cubes', []):
                ox, oy, oz = c['origin']
                w, h, d = c['size']
                for cx in (-(ox + w), -ox):
                    for cy in (oy, oy + h):
                        for cz in (oz, oz + d):
                            out.append((name, np.array([cx, cy, cz, 1.0])))
        return out

    def sole(self, world, foot):
        if not hasattr(self, '_corners'):
            self._corners = {f: self.foot_corners(f) for f in ('Foot', 'Foot2')}
        return min((world[n] @ c)[1] for n, c in self._corners[foot])

    def ik(self, pose, world, prev, leg, knee, foot, want):
        """His leg bent (hip and knee) so its ankle is at want, his foot kept turned as it was in the world."""
        H, K, A = self.point(world, leg), self.point(world, knee), self.point(world, foot)
        L1, L2 = np.linalg.norm(K - H), np.linalg.norm(A - K)
        d = want - H
        dist = np.linalg.norm(d)
        reach = False
        if dist > L1 + L2 - 1e-3:
            dist, reach = L1 + L2 - 1e-3, True
        dist = max(dist, abs(L1 - L2) + 1e-3)
        u = d / max(np.linalg.norm(d), 1e-9)
        pole = (K - H) - np.dot(K - H, u) * u
        if np.linalg.norm(pole) < 1e-6:
            pole = world[leg][:3, :3] @ np.array([0.0, 0.0, -1.0])
            pole -= np.dot(pole, u) * u
        n = pole / np.linalg.norm(pole)
        a = (L1 * L1 - L2 * L2 + dist * dist) / (2 * dist)
        h = math.sqrt(max(L1 * L1 - a * a, 0.0))
        Kt = H + u * a + n * h
        At = H + u * dist
        Rth = minrot((K - H) / L1, (Kt - H) / L1)
        Rsh = minrot(Rth @ (A - K) / L2, (At - Kt) / L2)
        Wleg = Rth @ world[leg][:3, :3]
        Wknee = Rsh @ Rth @ world[knee][:3, :3]
        Wfoot = world[foot][:3, :3]
        parent = self.tgt.by[leg].get('parent')
        PW = world[parent][:3, :3] if parent in world else np.eye(3)
        for bone, Rl in ((leg, PW.T @ Wleg), (knee, Wleg.T @ Wknee), (foot, Wknee.T @ Wfoot)):
            rest = self.tgt.by[bone].get('rotation', [0.0, 0.0, 0.0])
            pose[bone]['rotation'] = to_anim(Rl, rest, (prev or {}).get(bone, {}).get('rotation'))
        return reach

    def ground_check(self, pose):
        """How high his feet's soles are (blocks at Minus One's size): the lowest of each foot's cubes."""
        mats = rp.bone_matrices(self.tgt.bones, pose)
        out = []
        for foot in ('Foot', 'Foot2'):
            lo = 1e9
            for name, b in self.tgt.by.items():
                p = name
                while p and p != foot:
                    p = self.tgt.by[p].get('parent') if p in self.tgt.by else None
                if p != foot:
                    continue
                for c in b.get('cubes', []):
                    ox, oy, oz = c['origin']
                    w, h, d = c['size']
                    for cx in (-(ox + w), -ox):
                        for cy in (oy, oy + h):
                            for cz in (oz, oz + d):
                                lo = min(lo, (mats[name] @ np.array([cx, cy, cz, 1.0]))[1])
            out.append(lo * mtw.BLOCKS_PER_UNIT)
        return out


# ------------------------------------------------------------------ keys
def reduce_keys(times, values, tol):
    """Drop keys that linear interpolation between those kept reproduces within tol."""
    keep = [0]
    i = 0
    n = len(times)
    while i < n - 1:
        j = i + 2
        while j < n:
            ok = True
            for m in range(i + 1, j):
                f = (times[m] - times[i]) / (times[j] - times[i])
                for a, b, c in zip(values[i], values[j], values[m]):
                    if abs(a + (b - a) * f - c) > tol:
                        ok = False
                        break
                if not ok:
                    break
            if not ok:
                break
            j += 1
        keep.append(j - 1)
        i = j - 1
    return keep


def key(t):
    s = ('%.4f' % t).rstrip('0').rstrip('.')
    return s if '.' in s else s + '.0'


def to_clip(frames, length, tol_rot=0.25, tol_pos=0.05):
    times = [t for t, _ in frames]
    bones = {}
    names = sorted({b for _, p in frames for b in p})
    for b in names:
        for c, tol in (('rotation', tol_rot), ('position', tol_pos), ('scale', 0.005)):
            vals = []
            for _, p in frames:
                d = [1.0, 1.0, 1.0] if c == 'scale' else [0.0, 0.0, 0.0]
                vals.append(p.get(b, {}).get(c, d))
            rest = [1.0, 1.0, 1.0] if c == 'scale' else [0.0, 0.0, 0.0]
            if all(max(abs(x - r) for x, r in zip(v, rest)) < tol for v in vals):
                continue
            keep = reduce_keys(times, vals, tol)
            bones.setdefault(b, {})[c] = {key(times[i]): [round(float(x), 3) for x in vals[i]] for i in keep}
    return {'animation_length': round(length, 4), 'bones': bones}


# ------------------------------------------------------------------ making each
def spin_of(ref, t):
    """The tail swipe's spin (tail_swing_g's Root3): its turn (degrees, clockwise) and the 4x4 that takes it out: its
    turn about its pivot (by his right foot) undone, and its sideways shift (which moves the whole model in the world,
    feet and all) dropped; its drop (a crouch, his feet kept on the ground below) kept."""
    a = ref.clip('tail_swing_g')['bones']['Root3']
    tt = min(t, 4.5)
    deg = rp._sample(a['rotation'], tt)[1]
    pos = g(rp._sample(a['position'], tt))
    piv = g(ref.by['Root3']['pivot'])
    return deg, yaw_about(piv, -deg) @ rp.affine(t=np.array([-pos[0], 0.0, -pos[2]]))


# our feet <- the reference's
FEET = (('Foot', 'foot2', 'Leg', 'Leg_bone'), ('Foot2', 'foot', 'Leg2', 'Leg_bone2'))
LIFT, PLANT = 14.0, 8.0          # the reference's ankle this far above where it stands (its units): lifted, planted again
EASE = 3                         # frames to ease a foot onto or off the ground


def make(name, spec, ref, rt):
    length = spec['length']
    n = int(round(length * FPS))
    frames = []
    turns = []
    prev = None
    info = []
    rest_ankle = {s: (rt.ref_rest[s] @ np.append(g(ref.by[s]['pivot']), 1.0))[1] for _, s, _, _ in FEET}
    for f in range(n + 1):
        t = min(f / FPS, length)
        if spec.get('warp') == 'single':
            src = ref.pose(spec['src'], warp_single(t))
        elif spec.get('warp') == 'surge':
            src = surge_pose(ref, spec['src'], t)
        else:
            src = ref.pose(spec['src'], t)
        pre = None
        deg = 0.0
        if spec.get('spin'):
            deg, pre = spin_of(ref, t)
        turns.append(deg)
        pose, world, sm = rt.frame(src, prev, pre)
        prev = pose
        rec = {}
        for ours, theirs, _, _ in FEET:
            rise = (sm[theirs] @ np.append(g(ref.by[theirs]['pivot']), 1.0))[1] - rest_ankle[theirs]
            ankle = rt.point(world, ours)
            rec[ours] = (rise, ankle, rt.sole(world, ours) - ankle[1])
        info.append((t, pose, world, rec))
    # where each foot is planted (and for how long), from the reference's
    pivot_foot = 'Foot' if spec.get('spin') else None
    rest_pos = {ours: rt.point(rt.tgt.rest, ours) for ours, _, _, _ in FEET}
    targets = {}
    for ours, _, _, _ in FEET:
        planted = []
        down = True
        for t, _, _, rec in info:
            rise = rec[ours][0]
            if down and rise > LIFT:
                down = False
            elif not down and rise < PLANT:
                down = True
            planted.append(down or ours == pivot_foot)
        # each run on the ground: where it's locked (in the world, which turns with his spin about the pivot foot)
        locks = [None] * len(info)
        i = 0
        while i < len(info):
            if not planted[i]:
                i += 1
                continue
            j = i
            while j + 1 < len(info) and planted[j + 1]:
                j += 1
            at = rest_pos[ours] if (i == 0 or ours == pivot_foot) else info[i][3][ours][1]
            world_lock = turn_point(at, turns[i], rest_pos.get(pivot_foot))
            for m in range(i, j + 1):
                locks[m] = (i, j, world_lock)
            i = j + 1
        want = []
        for f, (t, _, _, rec) in enumerate(info):
            _, ankle, off = rec[ours]
            swing = np.array([ankle[0], max(ankle[1], -off), ankle[2]])
            # the nearest run on the ground, and how far onto it
            best, w = None, 0.0
            for m in range(max(0, f - EASE), min(len(info), f + EASE + 1)):
                if locks[m] is not None:
                    i0, j0, wl = locks[m]
                    if i0 <= f <= j0:
                        best, w = wl, 1.0
                        break
                    gap = (i0 - f) if f < i0 else (f - j0)
                    ww = smooth(1.0 - gap / (EASE + 1.0))
                    if ww > w:
                        best, w = wl, ww
            if best is None:
                want.append(swing)
                continue
            lock = untur_point(best, turns[f], rest_pos.get(pivot_foot))
            ground = np.array([lock[0], -off, lock[2]])
            want.append(swing + (ground - swing) * w)
        targets[ours] = want
    out = []
    prev = None
    far = 0
    for f, (t, pose, world, rec) in enumerate(info):
        for ours, _, leg, knee in FEET:
            if rt.ik(pose, world, prev, leg, knee, ours, targets[ours][f]):
                far += 1
        prev = pose
        out.append((t, pose))
    rt.unreached = far
    return out, turns


def turn_point(p, deg, pivot):
    """A point in his (turned) frame -> the world's, his turn deg about pivot (GeckoLib space)."""
    if pivot is None or not deg:
        return np.array(p, dtype=float)
    return (yaw_about(pivot, deg) @ np.append(p, 1.0))[:3]


def untur_point(p, deg, pivot):
    if pivot is None or not deg:
        return np.array(p, dtype=float)
    return (yaw_about(pivot, -deg) @ np.append(p, 1.0))[:3]


def surge_pose(ref, parts, t):
    """charge_zero (31.67 s, a beam through its surge): the reference's charge and fire, then its firing pose held,
    its rear-back-and-fire played again for the surge, and its recovery."""
    surge_a = SURGE_CHARGE - 0.6
    if t <= BEAM_END_SINGLE:
        return ref.pose(parts, warp_single(t))
    if t <= surge_a:
        # holding the beam: the end of its firing, slowly
        f = (t - BEAM_END_SINGLE) / (surge_a - BEAM_END_SINGLE)
        return ref.pose(parts, THEIRS['fired'] - 1.2 + 1.2 * f)
    if t <= SURGE_FIRE + 0.8:
        # the surge: its flare, rear back and fire, onto ours
        ts = piecewise(t, [(surge_a, THEIRS['flare'] - 0.9), (SURGE_FIRE, THEIRS['fire']), (SURGE_FIRE + 0.8, THEIRS['fire'] + 0.8)])
        a = ref.pose(parts, ts)
        b = ref.pose(parts, THEIRS['fired'])
        w = smooth((t - surge_a) / 0.4) * smooth((SURGE_FIRE + 0.8 - t) / 0.4)
        return mix_pose(b, a, w)
    if t <= BEAM_END_SURGE:
        f = (t - SURGE_FIRE - 0.8) / (BEAM_END_SURGE - SURGE_FIRE - 0.8)
        return ref.pose(parts, THEIRS['fire'] + 0.8 + (THEIRS['fired'] - THEIRS['fire'] - 0.8) * f)
    return ref.pose(parts, piecewise(t, [(BEAM_END_SURGE, THEIRS['fired']), (31.6667, THEIRS['end'])]))


def smooth(x):
    x = max(0.0, min(1.0, x))
    return x * x * (3 - 2 * x)


def mix_pose(a, b, w):
    """Channel-wise blend of two reference poses (w: how much of b)."""
    out = {}
    for bone in set(a) | set(b):
        o = {}
        for c in ('rotation', 'position', 'scale'):
            d = [1.0, 1.0, 1.0] if c == 'scale' else [0.0, 0.0, 0.0]
            va = a.get(bone, {}).get(c)
            vb = b.get(bone, {}).get(c)
            if va is None and vb is None:
                continue
            va = va or d
            vb = vb or d
            o[c] = [x + (y - x) * w for x, y in zip(va, vb)]
        out[bone] = o
    return out


def mirrored(pose):
    out = {}
    for bone, ch in pose.items():
        m = {}
        if 'rotation' in ch:
            x, y, z = ch['rotation']
            m['rotation'] = [x, -y, -z]
        if 'position' in ch:
            x, y, z = ch['position']
            m['position'] = [-x, y, z]
        if 'scale' in ch:
            m['scale'] = list(ch['scale'])
        out[mtw.MIRROR.get(bone, bone)] = m
    return out


# ------------------------------------------------------------------ the beam (Minus Zero's charge): kept as it was
def keep_beam(clip, old, tgt, frames):
    """Bone B (the beam: stretched out of his mouth by the old charge animation): its scale as before, and turned and
    pushed out so it points (in the world) where it did before, whatever his head's doing now."""
    if old is None or 'B' not in old['bones']:
        return
    by = tgt.by
    B = old['bones']['B']
    out = {'rotation': {}, 'position': {}, 'scale': {}}
    old_name = '__old'
    for t, pose in frames:
        po = {}
        for bone, ch in old['bones'].items():
            po[bone] = {c: rp._sample(v, t) for c, v in ch.items() if c in ('rotation', 'position', 'scale')}
        sc = po.get('B', {}).get('scale', [1.0, 1.0, 1.0])
        out['scale'][key(t)] = [round(float(x), 3) for x in sc]
        mo = rp.bone_matrices(tgt.bones, po)
        mn = rp.bone_matrices(tgt.bones, pose)
        Ho, Hn = mo['Head'][:3, :3], mn['Head'][:3, :3]
        bo = po.get('B', {}).get('rotation', [0.0, 0.0, 0.0])
        rest = by['B'].get('rotation', [0.0, 0.0, 0.0])
        Ro = rp.rot_matrix(math.radians(-(rest[0] + bo[0])), math.radians(-(rest[1] + bo[1])), math.radians(rest[2] + bo[2]))
        Rn = Hn.T @ Ho @ Ro
        prev = out['rotation'][list(out['rotation'])[-1]] if out['rotation'] else None
        out['rotation'][key(t)] = [round(float(x), 3) for x in to_anim(Rn, rest, prev)]
        p = g(po.get('B', {}).get('position', [0.0, 0.0, 0.0]))
        pn = Hn.T @ Ho @ p
        out['position'][key(t)] = [round(float(x), 3) for x in (-pn[0], pn[1], pn[2])]
    del old_name
    # only where it changes
    for c in list(out):
        times = [float(k) for k in out[c]]
        vals = list(out[c].values())
        keep = reduce_keys(times, vals, 0.05 if c != 'rotation' else 0.2)
        out[c] = {key(times[i]): vals[i] for i in keep}
    clip['bones']['B'] = out


# ------------------------------------------------------------------ main
def main(argv):
    rp_dir = argv[0]
    only = None
    if '--only' in argv:
        only = set(argv[argv.index('--only') + 1].split(','))
    preview_dir = argv[argv.index('--preview') + 1] if '--preview' in argv else None
    report = argv[argv.index('--report') + 1] if '--report' in argv else None
    ref = Ref(rp_dir)
    targets = {m: Target(m) for m in ('godzilla', 'godzilla_minus_zero')}
    data = {}
    raws = {}
    for m, tgt in targets.items():
        raws[m] = open(tgt.anim_path).read()
        data[m] = json.loads(raws[m])
    notes = []
    made = {}
    for name, spec in CLIPS.items():
        if only and name not in only:
            continue
        for m in spec['models']:
            tgt = targets[m]
            rt = Retarget(ref, tgt)
            rt.map.update(spec.get('map', {}))
            frames, turns = make(name, spec, ref, rt)
            made[(name, m)] = (frames, turns, rt)
            feet = [rt.ground_check(p) for _, p in frames]
            notes.append('%s on %s: %d frames, k %.3f, soles %.2f..%.2f / %.2f..%.2f blocks, %d leg(s) at full stretch' % (
                name, m, len(frames), rt.k, min(f[0] for f in feet), max(f[0] for f in feet),
                min(f[1] for f in feet), max(f[1] for f in feet), rt.unreached))
            if spec.get('spin'):
                write_tail_swipe(data[m], tgt, frames, turns, rt, spec)
            else:
                clip = to_clip(frames, spec['length'])
                if spec.get('warp'):
                    # (the charge it replaces: kept as it was under _legacy, its beam and its sound and particle
                    # keyframes, which the game's timeline is built round, carried over)
                    anims = data[m]['animations']
                    if spec['warp'] == 'surge':
                        anims.setdefault('animation.gojira.charge_zero_legacy', anims.get('animation.gojira.charge_zero'))
                        old = anims['animation.gojira.charge_zero_legacy']
                    else:
                        old = anims['animation.gojira.charge']
                    keep_beam(clip, old, tgt, frames)
                    for ev in ('sound_effects', 'particle_effects'):
                        if ev in old:
                            clip[ev] = json.loads(json.dumps(old[ev]))
                    # his plates' own movement as it was (the rows either side punching up for his second blast), each first
                    # punched up as it lights
                    for bone, ch in old['bones'].items():
                        if re.match(r'^T\d*(_side)?$', bone):
                            clip['bones'][bone] = retime_plate(bone, json.loads(json.dumps(ch)))
                    # the crackle of each plate lighting, as it lights (GodzillaMinusZeroRenderer.BEDROCK_PLATE_TIMES)
                    sounds = {k: v for k, v in clip.get('sound_effects', {}).items()
                              if not (isinstance(v, dict) and v.get('effect') == 'godzilla.charge')}
                    for t in CHARGE_CRACKLES:
                        sounds['%.4f' % t] = {'effect': 'godzilla.charge'}
                    clip['sound_effects'] = dict(sorted(sounds.items(), key=lambda kv: float(kv[0])))
                    clip['loop'] = old.get('loop', 'hold_on_last_frame')
                clip.update(json.loads(json.dumps(EVENTS.get(name, {}))))
                data[m]['animations'][spec['out']] = clip
    for m, tgt in targets.items():
        with open(tgt.anim_path, 'w') as f:
            if '\n' in raws[m].strip():
                json.dump(data[m], f, indent=1)
            else:
                json.dump(data[m], f, separators=(',', ':'))
            f.write('\n')
    for line in notes:
        print(line)
    if report:
        with open(report, 'w') as f:
            f.write('\n'.join(notes) + '\n')
    if preview_dir:
        previews(preview_dir, ref, targets, made)


def write_tail_swipe(data, tgt, frames, turns, rt, spec):
    """The tail swipe: its animation both ways, and for the server, its turn and its tail's path."""
    model = tgt.model
    length = spec['length']
    # the phases (seconds): set, crouched and cocked (0.79), the spin begins (1.5), the tail's at full speed (2.25: the
    # reference's terrain strike), the spin's done (4.5), back to his stance (5.5)
    phases = [0.7917, 1.5, 2.25, 4.5, 5.5]
    pv = rt.point(tgt.rest, 'Foot')        # he pivots on his right foot, where it stands
    pivot = [round(float(pv[0] * mtw.BLOCKS_PER_UNIT), 3), 0.0, round(float(-pv[2] * mtw.BLOCKS_PER_UNIT), 3)]
    # (GeckoLib x = -Bedrock x; his right is -Bedrock x, so +GeckoLib x; ahead is -z)
    geo_bones = tgt.bones
    # the reference turns clockwise: his tail round through his left first. That's our left swipe; the right its mirror.
    for side, mirror in (('left', False), ('right', True)):
        fr = [(t, mirrored(p) if mirror else p) for t, p in frames]
        data['animations'][spec['out'].format(side=side)] = to_clip(fr, length)
        table = {'model': model, 'side': side, 'ticks': len(fr) - 1, 'seconds': length, 'phases': phases,
                 'turn': [round(-d if mirror else d, 3) for d in turns],
                 'pivot': [-pivot[0], 0.0, pivot[2]] if mirror else pivot,
                 'radius': mtw.radii(geo_bones), 'joints': [mtw.joints(geo_bones, p) for _, p in fr]}
        with open(os.path.join(ASSETS, 'tail_whip', model + '_' + side + '.json'), 'w') as f:
            json.dump(table, f, separators=(',', ':'))
            f.write('\n')


# ------------------------------------------------------------------ previews
VIEWS = {
    'front': (180.0, 8.0), 'rear': (0.0, 8.0), 'left': (90.0, 8.0), 'right': (270.0, 8.0),
    'front34': (145.0, 12.0), 'rear34': (35.0, 12.0), 'low': (160.0, -12.0), 'high': (150.0, 45.0),
}


def previews(out, ref, targets, made, views=None):
    views = views or tuple(os.environ.get('RETARGET_VIEWS', 'front34,left,rear34,high').split(','))
    from PIL import Image
    os.makedirs(out, exist_ok=True)
    tmp = os.path.join(out, '_f.png')
    for (name, m), (frames, turns, rt) in made.items():
        spec = CLIPS[name]
        length = spec['length']
        cols = []
        for pct in range(0, 101, 10):
            t = length * pct / 100.0
            f = min(int(round(t * FPS)), len(frames) - 1)
            cols.append((pct, t, f))
        for view in views:
            yaw, pitch = VIEWS[view]
            sheet = Image.new('RGB', (180 * len(cols), 360), (34, 38, 46))
            for i, (pct, t, f) in enumerate(cols):
                # the reference
                if spec.get('warp') == 'single':
                    sp = ref.pose(spec['src'], warp_single(t))
                elif spec.get('warp') == 'surge':
                    sp = surge_pose(ref, spec['src'], t)
                else:
                    sp = ref.pose(spec['src'], t)
                if spec.get('spin'):
                    r3 = sp.setdefault('Root3', {})                    # the spin out, as ours is drawn
                    r3['rotation'] = [0.0, 0.0, 0.0]
                    r3['position'] = [0.0, r3.get('position', [0.0, 0.0, 0.0])[1], 0.0]
                rp.render(ref.geo_path, ref.tex, tmp, yaw=yaw, pitch=pitch, size=180, pose=sp)
                sheet.paste(Image.open(tmp).convert('RGB'), (180 * i, 0))
                pose = frames[f][1]
                rp.render(targets[m].geo_path, targets[m].tex, tmp, yaw=yaw, pitch=pitch, size=180, pose=pose)
                sheet.paste(Image.open(tmp).convert('RGB'), (180 * i, 180))
            sheet.save(os.path.join(out, '%s_%s_%s.png' % (name, m, view)))
    if os.path.exists(tmp):
        os.remove(tmp)
    print('previews in', out)


if __name__ == '__main__':
    main(sys.argv[1:])
