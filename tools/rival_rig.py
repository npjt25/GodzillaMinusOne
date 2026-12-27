"""Godzilla Minus Zero and King Ghidorah posed together: what tools/make_rival_scenes.py works their cinematics out with.

One space for the two of them ("the scene"): blocks, x to Godzilla's right, y up, z behind him (so he faces -z), its origin
where his model's is. A pose is two arrays over a rig's bones, turns (degrees, as an animation file has them) and moves
(model units)."""
import functools
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402
import retarget_bedrock as rb  # noqa: E402

ASSETS = rb.ASSETS
ZERO_UNIT = 7.83 / 16.0 * 1.5       # blocks a model unit: GodzillaMinusZeroEntity.SCALE
KING_UNIT = 92.7 * 7.83 / 16.0 * 1.5 / 105.5        # KingGhidorahEntity.UNIT


def smooth(x):
    x = min(1.0, max(0.0, x))
    return x * x * (3.0 - 2.0 * x)


def ramp(t, a, b):
    return smooth((t - a) / (b - a)) if b > a else float(t >= a)


def window(t, a, b, c, d):
    return ramp(t, a, b) * (1.0 - ramp(t, c, d))


class Track:
    """Values by the tick: through each of them, no further than either side of it (monotone cubics), at rest where it turns back."""

    def __init__(self, keys):
        self.t = np.array(sorted(keys), dtype=float)
        self.v = np.array([np.atleast_1d(np.array(keys[k], dtype=float)) for k in sorted(keys)])
        h = np.diff(self.t)[:, None]
        d = np.diff(self.v, axis=0) / h if len(self.t) > 1 else np.zeros((0, self.v.shape[1]))
        self.m = np.zeros_like(self.v)
        for i in range(1, len(self.t) - 1):
            a, b = d[i - 1], d[i]
            w1, w2 = 2 * h[i] + h[i - 1], h[i] + 2 * h[i - 1]
            with np.errstate(divide='ignore', invalid='ignore'):
                m = (w1 + w2) / (w1 / a + w2 / b)
            self.m[i] = np.where(a * b > 0, m, 0.0)

    def __call__(self, t):
        if t <= self.t[0]:
            return self.v[0].copy()
        if t >= self.t[-1]:
            return self.v[-1].copy()
        i = int(np.searchsorted(self.t, t, side='right')) - 1
        h = self.t[i + 1] - self.t[i]
        s = (t - self.t[i]) / h
        return ((1 + 2 * s) * (1 - s) ** 2 * self.v[i] + s * (1 - s) ** 2 * h * self.m[i]
                + s * s * (3 - 2 * s) * self.v[i + 1] + s * s * (s - 1) * h * self.m[i + 1])


def unit(v):
    v = np.asarray(v, dtype=float)
    return v / np.linalg.norm(v)


def turn(rx, ry, rz):
    return rp.rot_matrix(math.radians(rx), math.radians(ry), math.radians(rz))


class Pose:
    def __init__(self, rig, turns=None, moves=None):
        self.rig = rig
        n = len(rig.names)
        self.turns = np.zeros((n, 3)) if turns is None else turns.copy()
        self.moves = np.zeros((n, 3)) if moves is None else moves.copy()
        self.size = np.ones(n)      # (as many times as big, and all that hangs on it)

    def copy(self):
        out = Pose(self.rig, self.turns, self.moves)
        out.size = self.size.copy()
        return out

    def mix(self, other, k, only=None):
        """{k} of the way to {other} ({only}: these bones' names begin so)."""
        w = np.full((len(self.rig.names), 1), float(k))
        if only is not None:
            w *= np.array([[float(n.startswith(only))] for n in self.rig.names])
        self.turns += (other.turns - self.turns) * w
        self.moves += (other.moves - self.moves) * w
        self.size += (other.size - self.size) * w[:, 0]
        return self

    def rot(self, bone, x=0.0, y=0.0, z=0.0):
        self.turns[self.rig.index[bone]] += (x, y, z)

    def pos(self, bone, x=0.0, y=0.0, z=0.0):
        self.moves[self.rig.index[bone]] += (x, y, z)

    def sym(self, bone, x=0.0, y=0.0, z=0.0):
        self.rot(bone + '_r', x, y, z)
        self.rot(bone + '_l', x, -y, -z)


class Rig:
    def __init__(self, model, prefix, unit_):
        self.geo = os.path.join(ASSETS, 'geo/entity/%s.geo.json' % model)
        self.texture = os.path.join(ASSETS, 'textures/entity/%s.png' % model)
        self.anim_path = os.path.join(ASSETS, 'animations/entity/%s.animation.json' % model)
        self.prefix = prefix
        self.unit = unit_
        self.bones = rp.load_geo(self.geo)[0]
        self.names = [b['name'] for b in self.bones]
        self.index = {n: i for i, n in enumerate(self.names)}
        self.parent = [self.index.get(b.get('parent'), -1) for b in self.bones]
        assert all(p < i for i, p in enumerate(self.parent))
        self.pivot = np.array([[-b['pivot'][0], b['pivot'][1], b['pivot'][2]] for b in self.bones], dtype=float)
        self.rest = np.array([b.get('rotation', [0, 0, 0]) for b in self.bones], dtype=float)
        self.anims = json.load(open(self.anim_path))['animations']

    @functools.lru_cache(maxsize=4000)
    def _lib(self, clip, t):
        a = self.anims[self.prefix + clip]
        p = Pose(self)
        for b, ch in a['bones'].items():
            i = self.index[b]
            if 'rotation' in ch:
                p.turns[i] = [float(x) for x in rp._sample(ch['rotation'], t)]
            if 'position' in ch:
                p.moves[i] = [float(x) for x in rp._sample(ch['position'], t)]
        return p

    def lib(self, clip, t):
        """How a clip he has already has him, {t} seconds into it."""
        length = self.anims[self.prefix + clip]['animation_length']
        if self.anims[self.prefix + clip].get('loop') is True:
            t = t % length
        return self._lib(clip, round(min(t, length) * 60) / 60).copy()

    def local(self, pose):
        a = np.radians((self.rest + pose.turns) * np.array([-1.0, -1.0, 1.0]))
        c, s = np.cos(a), np.sin(a)
        cx, cy, cz = c.T
        sx, sy, sz = s.T
        R = np.empty((len(a), 3, 3))
        R[:, 0, 0] = cz * cy
        R[:, 0, 1] = cz * sy * sx - sz * cx
        R[:, 0, 2] = cz * sy * cx + sz * sx
        R[:, 1, 0] = sz * cy
        R[:, 1, 1] = sz * sy * sx + cz * cx
        R[:, 1, 2] = sz * sy * cx - cz * sx
        R[:, 2, 0] = -sy
        R[:, 2, 1] = cy * sx
        R[:, 2, 2] = cy * cx
        return R

    def fk(self, pose):
        """(turns, where each bone's pivot is), model units, his own space (x to his right, z behind him)."""
        L = self.local(pose)
        moves = pose.moves * np.array([-1.0, 1.0, 1.0])
        R, P, S = np.empty_like(L), np.empty_like(self.pivot), pose.size.copy()
        for i, p in enumerate(self.parent):
            if p < 0:
                R[i] = L[i]
                P[i] = self.pivot[i] + moves[i]
            else:
                R[i] = R[p] @ L[i]
                P[i] = P[p] + R[p] @ (self.pivot[i] - self.pivot[p] + moves[i]) * S[p]
                S[i] *= S[p]
        return R, P, S

    def at(self, fk, bone, point):
        """A point of a bone (the geometry file's x, y, z) where the pose has it."""
        i = self.index[bone]
        return fk[1][i] + fk[0][i] @ (np.array([-point[0], point[1], point[2]]) - self.pivot[i]) * fk[2][i]

    def set_global(self, pose, R, bone, want):
        """Turns {bone} so that it's turned {want} in his space, its parents as they are ({R}: fk's turns, put right for it)."""
        i = self.index[bone]
        p = self.parent[i]
        own = want if p < 0 else R[p].T @ want
        pose.turns[i] = rb.to_anim(own, self.rest[i], pose.turns[i])
        R[i] = want

    def follow(self, pose, chain, points, last=None):
        """Turns each bone of {chain} so that the next one's pivot lies the way {points} go ({points[i]}: from it, on), with
        as little twist as can be; the last on to {last} (the bone after the chain)."""
        R, P, grown = self.fk(pose)
        ids = [self.index[b] for b in chain] + ([self.index[last]] if last else [])
        at = P[ids[0]].copy()
        p = self.parent[ids[0]]
        carried = R[p] if p >= 0 else np.eye(3)
        for k in range(len(ids) - 1):
            i, j = ids[k], ids[k + 1]
            rest = self.pivot[j] - self.pivot[i]
            way = np.asarray(points[k + 1]) - at
            if np.linalg.norm(way) < 1e-6:
                way = carried @ rest
            want = rb.minrot(unit(carried @ rest), unit(way)) @ carried
            self.set_global(pose, R, self.names[i], want)
            carried = want
            at = at + want @ rest * grown[i]
        return R

    def feet(self, pose):
        R, P, _s = self.fk(pose)
        return [(P[self.index[f[2]]].copy(), R[self.index[f[2]]].copy()) for f in self.LEGS]

    def plant(self, pose, feet, weight=1.0):
        """His feet where {feet} has them (his space), his knees bent to it."""
        was = pose.copy()
        R, P, _s = self.fk(pose)
        for (thigh, shin, foot), (at, turned) in zip(self.LEGS, feet):
            hip, knee, ankle = (P[self.index[b]] for b in (thigh, shin, foot))
            a = np.linalg.norm(self.pivot[self.index[shin]] - self.pivot[self.index[thigh]])
            b = np.linalg.norm(self.pivot[self.index[foot]] - self.pivot[self.index[shin]])
            to = at - hip
            d = min(np.linalg.norm(to), (a + b) * 0.999)
            line = unit(to)
            # (his knees go forward: told so, or a leg all but straight has them either way)
            out = knee - hip + R[self.parent[self.index[thigh]]] @ np.array([0.0, 0.0, -14.0])
            out = unit(out - line * np.dot(out, line))
            x = (a * a - b * b + d * d) / (2 * d)
            bent = hip + line * x + out * math.sqrt(max(a * a - x * x, 0.0))
            R2 = self.follow(pose, [thigh, shin], [hip, bent, hip + line * d], foot)
            self.set_global(pose, R2, foot, turned)
        if weight < 1.0:
            self.between(pose, was, weight, [b for leg in self.LEGS for b in leg])

    def between(self, pose, was, weight, bones):
        """{bones} only {weight} of the way from how {was} has them to how {pose} does, each by the shortest turn."""
        for b in bones:
            i = self.index[b]
            a, c = (rb.quat(turn(*(np.array([-1, -1, 1]) * (self.rest[i] + p.turns[i])))) for p in (was, pose))
            pose.turns[i] = rb.to_anim(rb.mat(rb.slerp(a, c, weight)), self.rest[i], was.turns[i])

    def clip(self, frames, length, tol=0.12):
        """[(seconds, pose)] as an animation file's clip: straight between its keys, no more of them than are needed."""
        bones = {}
        times = [t for t, _ in frames]
        for i, name in enumerate(self.names):
            out = {}
            for channel, get, slack in (('rotation', lambda p: p.turns[i], tol), ('position', lambda p: p.moves[i], 0.03)):
                values = np.array([get(p) for _, p in frames])
                if np.abs(values).max() < 1e-3:
                    continue
                if np.abs(values - values[0]).max() < slack / 2:
                    out[channel] = [round(float(x), 2) for x in values[0]]
                    continue
                out[channel] = {rb.key(times[k]): [round(float(x), 2) for x in values[k]] for k in thinned(times, values, slack)}
            sizes = np.array([[p.size[i]] * 3 for _, p in frames])
            if np.abs(sizes - 1).max() > 1e-3:
                out['scale'] = {rb.key(times[k]): [round(float(x), 3) for x in sizes[k]] for k in thinned(times, sizes, 0.004)}
            if out:
                bones[name] = out
        return {'loop': 'hold_on_last_frame', 'animation_length': round(length, 4), 'bones': bones}


def thinned(times, values, slack):
    """Which of the keys to keep, so that straight lines between them are never further than {slack} off (Douglas-Peucker)."""
    keep = {0, len(times) - 1}
    stack = [(0, len(times) - 1)]
    t = np.asarray(times)
    while stack:
        a, b = stack.pop()
        if b - a < 2:
            continue
        k = ((t[a + 1:b] - t[a]) / (t[b] - t[a]))[:, None]
        off = np.abs(values[a + 1:b] - (values[a] * (1 - k) + values[b] * k)).max(axis=1)
        w = int(off.argmax())
        if off[w] > slack:
            m = a + 1 + w
            keep.add(m)
            stack += [(a, m), (m, b)]
    return sorted(keep)


# ------------------------------------------------------------------ necks
def bezier(p0, p1, p2, p3, n=33):
    u = np.linspace(0, 1, n)[:, None]
    return (1 - u) ** 3 * p0 + 3 * u * (1 - u) ** 2 * p1 + 3 * u * u * (1 - u) * p2 + u ** 3 * p3


def length_of(curve):
    return float(np.linalg.norm(np.diff(curve, axis=0), axis=1).sum())


def arc(p0, d0, p3, d3, length, bow=(0.0, 0.0, 0.0)):
    """A curve of {length} from p0, setting off the way of d0, to p3, coming in the way of d3: slack in it goes into its bends
    (and towards {bow})."""
    p0, p3 = np.asarray(p0, float), np.asarray(p3, float)
    d0, d3 = unit(d0), unit(d3)
    far = np.linalg.norm(p3 - p0)
    if far >= length * 0.995:
        return np.linspace(p0, p0 + (p3 - p0) * (length * 0.995 / far), 33)
    # (stretched nearly all the way there it can only go straight there: it comes to that by degrees)
    taut = smooth((far / length - 0.86) / 0.135)
    on = (p3 - p0) / max(far, 1e-9)
    d0, d3 = unit(d0 * (1 - taut) + on * taut), unit(d3 * (1 - taut) + on * taut)
    bow = np.asarray(bow, float) * (1 - taut)
    lo, hi = 0.0, length * 2.5 * (1 - taut) + far * 0.5 * taut
    for _ in range(26):
        k = (lo + hi) / 2
        c = bezier(p0, p0 + (d0 + bow) * k, p3 - (d3 - bow) * k, p3)
        if length_of(c) < length:
            lo = k
        else:
            hi = k
    return c


def through_points(points, n=10):
    """A smooth curve through {points} (centripetal Catmull-Rom)."""
    q = [2 * points[0] - points[1]] + list(points) + [2 * points[-1] - points[-2]]
    out = []
    for i in range(1, len(q) - 2):
        p0, p1, p2, p3 = q[i - 1:i + 3]
        t = [0.0]
        for a, b in ((p0, p1), (p1, p2), (p2, p3)):
            t.append(t[-1] + max(1e-3, math.sqrt(np.linalg.norm(b - a))))
        for u in np.linspace(t[1], t[2], n, endpoint=i == len(q) - 3):
            a1 = (t[1] - u) / (t[1] - t[0]) * p0 + (u - t[0]) / (t[1] - t[0]) * p1
            a2 = (t[2] - u) / (t[2] - t[1]) * p1 + (u - t[1]) / (t[2] - t[1]) * p2
            a3 = (t[3] - u) / (t[3] - t[2]) * p2 + (u - t[2]) / (t[3] - t[2]) * p3
            b1 = (t[2] - u) / (t[2] - t[0]) * a1 + (u - t[0]) / (t[2] - t[0]) * a2
            b2 = (t[3] - u) / (t[3] - t[1]) * a2 + (u - t[1]) / (t[3] - t[1]) * a3
            out.append((t[2] - u) / (t[2] - t[1]) * b1 + (u - t[1]) / (t[2] - t[1]) * b2)
    return np.array(out)


def along_curve(curve, steps):
    """Points on {curve}, each {steps[i]} (straight) on from the one before."""
    out = [curve[0]]
    at = curve[0]
    k = 0
    for s in steps:
        while k + 1 < len(curve) and np.linalg.norm(curve[k + 1] - at) < s:
            k += 1
        if k + 1 >= len(curve):
            way = unit(curve[-1] - curve[-2])
            at = at + way * s
        else:
            a, b = curve[k], curve[k + 1]
            lo, hi = 0.0, 1.0
            for _ in range(20):
                m = (lo + hi) / 2
                if np.linalg.norm(a + (b - a) * m - at) < s:
                    lo = m
                else:
                    hi = m
            at = a + (b - a) * hi
        out.append(at)
    return out


def facing(way, roll=0.0, up=(0.0, 1.0, 0.0)):
    """The turn that has a head look {way} (his space), the top of it up, rolled {roll} degrees."""
    z = -unit(way)
    x = np.cross(np.asarray(up, float), z)
    if np.linalg.norm(x) < 1e-3:
        x = np.cross((0.0, 0.0, 1.0), z)
    x = unit(x)
    y = np.cross(z, x)
    return np.stack([x, y, z], axis=1) @ turn(0, 0, roll)


def way(yaw, pitch):
    """To his right by {yaw}, up by {pitch} degrees."""
    y, p = math.radians(yaw), math.radians(pitch)
    return np.array([math.sin(y) * math.cos(p), math.sin(p), -math.cos(y) * math.cos(p)])


class King(Rig):
    HEADS = 'crl'
    LEGS = tuple(('leg_thigh_' + s, 'leg_shin_' + s, 'leg_foot_' + s) for s in 'rl')

    def __init__(self):
        super().__init__('king_ghidorah', 'animation.king_ghidorah.', KING_UNIT)
        self.steps = {}
        for h in self.HEADS:
            ids = [self.index['neck_%s_%d' % (h, k)] for k in range(1, 9)] + [self.index['head_' + h]]
            self.steps[h] = [float(np.linalg.norm(self.pivot[b] - self.pivot[a])) for a, b in zip(ids, ids[1:])]

    def neck(self, pose, h, curve, look, weight=1.0, size=1.0):
        """Neck {h} along {curve} (his space, from its root), its head turned {look} (a turn: {facing}); {weight} of the way from how it is."""
        was = pose.copy()
        chain = ['neck_%s_%d' % (h, k) for k in range(1, 9)]
        R = self.follow(pose, chain, along_curve(np.asarray(curve), [x * size for x in self.steps[h]]), 'head_' + h)
        # (the head's own rest is tipped down 10 degrees: a turn of nothing looks level)
        self.set_global(pose, R, 'head_' + h, look @ turn(-self.rest[self.index['head_' + h]][0], 0, 0) @ turn(self.rest[self.index['head_' + h]][0], 0, 0))
        if weight < 1.0:
            own = pose.copy()
            pose.turns[:] = was.turns
            pose.moves[:] = was.moves
            for b in chain + ['head_' + h]:
                i = self.index[b]
                a = rb.quat(turn(*(np.array([-1, -1, 1]) * (self.rest[i] + was.turns[i]))))
                c = rb.quat(turn(*(np.array([-1, -1, 1]) * (self.rest[i] + own.turns[i]))))
                pose.turns[i] = rb.to_anim(rb.mat(rb.slerp(a, c, weight)), self.rest[i], was.turns[i])

    CENTRE = np.array([0.0, 46.0, 5.0])

    def tilt(self, pose, pitch=0.0, yaw=0.0, roll=0.0):
        """All of him turned about the middle of him: his nose down, to his right, and his right wing up, by so many degrees."""
        i = self.index['root']
        pose.turns[i] += (pitch, yaw, roll)
        c = self.CENTRE - self.pivot[i]
        off = c - self.local(pose)[i] @ c
        pose.moves[i] += off * (-1.0, 1.0, 1.0)

    def reach(self, pose, h, head, look, roll=0.0, jaw=None, start=None, lay=0.35, bow=(0, 0, 0), weight=1.0):
        """Neck {h} curved so its head is at {head} (his space, units) looking {look} (a way); {lay}: how far its neck comes into
        it from straight behind (1) rather than from under it (0); {start}: the way it sets off from his chest."""
        R, P, _s = self.fk(pose)
        p0 = P[self.index['neck_%s_1' % h]]
        chest = R[self.index['chest']]
        d0 = chest @ np.asarray(start if start is not None else (0.0, 0.8, -0.6), float)
        turned = facing(look, roll)
        d3 = turned @ np.array([0.0, 0.95 * (1 - lay), -0.3 - 0.7 * lay])
        # (never in from beyond it: his neck would have to double back on itself to get there)
        on = unit(np.asarray(head, float) - p0)
        d3 = unit(d3)
        d3 = d3 + on * max(0.0, 0.25 - d3 @ on)
        self.neck(pose, h, arc(p0, d0, np.asarray(head, float), d3, sum(self.steps[h]), chest @ np.asarray(bow, float)), turned, weight)
        if jaw is not None:
            i = self.index['jaw_' + h]
            pose.turns[i, 0] += (jaw - pose.turns[i, 0]) * weight


    def wrap(self, pose, h, through, look, roll=0.0, jaw=None, weight=1.0, most=1.4):
        """Neck {h} on from its root through {through} (his space, units), its head at the last of them looking {look}; as many
        times its size, up to {most}, as it takes to get there (its head stays as big as it is)."""
        was = pose.copy()
        fk = self.fk(pose)
        first = self.index['neck_%s_1' % h]
        curve = through_points([fk[1][first]] + [np.asarray(q, float) for q in through])
        size = min(most, max(1.0, length_of(curve) / sum(self.steps[h])))
        pose.size[first] = size
        pose.size[self.index['head_' + h]] = 1.0 / size
        self.neck(pose, h, curve, facing(look, roll), 1.0, size)
        if weight < 1.0:
            own = pose.copy()
            pose.turns[:], pose.moves[:], pose.size[:] = was.turns, was.moves, was.size
            for b in ['neck_%s_%d' % (h, k) for k in range(1, 9)] + ['head_' + h]:
                i = self.index[b]
                a = rb.quat(turn(*(np.array([-1, -1, 1]) * (self.rest[i] + was.turns[i]))))
                c = rb.quat(turn(*(np.array([-1, -1, 1]) * (self.rest[i] + own.turns[i]))))
                pose.turns[i] = rb.to_anim(rb.mat(rb.slerp(a, c, weight)), self.rest[i], was.turns[i])
            grown = 1.0 + (size - 1.0) * weight
            pose.size[first] = grown
            pose.size[self.index['head_' + h]] = 1.0 / grown
        if jaw is not None:
            i = self.index['jaw_' + h]
            pose.turns[i, 0] += (jaw - pose.turns[i, 0]) * weight


class Zero(Rig):
    LEGS = (('Leg', 'Leg_bone', 'Foot'), ('Leg2', 'Leg_bone2', 'Foot2'))
    TAIL = ('bone11', 'bone13', 'bone14', 'bone16', 'bone17', 'bone18')

    def __init__(self):
        super().__init__('godzilla_minus_zero', 'animation.gojira.', ZERO_UNIT)

    THICK = (13.0, 10.5, 8.0, 5.5, 4.0, 3.0)     # (units: how far off the ground the end of each of his tail's joints is, lying on it)

    def tail(self, pose, up, side):
        """His tail laid out by where each joint of it goes: {up} degrees above level (no lower than lying on the ground), {side}
        to his right of straight behind him."""
        R, P, _s = self.fk(pose)
        high = P[self.index[self.TAIL[0]]][1]
        ids = [self.index[b] for b in self.TAIL]
        carried = R[self.parent[ids[0]]]
        for k, i in enumerate(ids):
            rest = self.pivot[ids[k + 1]] - self.pivot[i] if k + 1 < len(ids) else self.pivot[i] - self.pivot[ids[k - 1]]
            far = np.linalg.norm(rest)
            a, b = math.radians(side[k]), max(math.radians(up[k]), math.asin(max(-1.0, min(0.9, (self.THICK[k] - high) / far))))
            high += far * math.sin(b)
            to = np.array([math.sin(a) * math.cos(b), math.sin(b), math.cos(a) * math.cos(b)])
            want = rb.minrot(unit(carried @ rest), to) @ carried
            self.set_global(pose, R, self.names[i], want)
            carried = want

    def gaze(self, pose, pitch, yaw=None, weight=1.0):
        """His snout {pitch} degrees above level (and {yaw} to his right of where he faces, if told), by his head's own joint."""
        i = self.index['Head']
        R, _p, _s = self.fk(pose)
        ahead = R[i] @ np.array([0.0, 0.0, -1.0])
        want = way(math.degrees(math.atan2(ahead[0], -ahead[2])) if yaw is None else yaw, pitch)
        self.set_global(pose, R, 'Head', rb.minrot(ahead, unit(ahead * (1 - weight) + want * weight)) @ R[i])


# ------------------------------------------------------------------ the two of them, seen
def quads_of(rig, pose, place, tint=None):
    """Every face of him, in the scene: (corners, uvs, his bone). {place}: (turn, where)."""
    fk = rig.fk(pose)
    _, tw, th = rp.load_geo(rig.geo)
    out = []
    for i, b in enumerate(rig.bones):
        for c in b.get('cubes', []):
            R, at = np.eye(3), np.zeros(3)
            if 'rotation' in c:
                q = c.get('pivot', [0, 0, 0])
                q = np.array([-q[0], q[1], q[2]], float)
                rx, ry, rz = c['rotation']
                R = turn(-rx, -ry, rz)
                at = q - R @ q
            for _n, corners, uvs in rp.face_list(c, tw, th):
                p = (np.asarray(corners) @ R.T + at - rig.pivot[i]) @ fk[0][i].T * fk[2][i] + fk[1][i]
                out.append(((p * rig.unit) @ place[0].T + place[1], uvs, b['name']))
    return out


def picture(parts, eye, target, size=(480, 360), fov=55, bg=(120, 128, 140), lines=(), ground=0.0):
    """Both of them (parts: (rig, pose, place)) from {eye} (the scene's), as {size}: textures, a little light, no more."""
    from PIL import Image
    w, h = size
    eye = np.asarray(eye, float)
    cam = rp.look_at(eye, np.asarray(target, float))
    focal = (h / 2) / math.tan(math.radians(fov) / 2)
    img = np.empty((h, w, 3))
    img[:] = np.array(bg) / 255.0
    z = np.full((h, w), np.inf)
    # the ground, checked every 16 blocks
    yy, xx = np.mgrid[0:h, 0:w]
    d = np.stack([(xx + 0.5 - w / 2) / focal, -(yy + 0.5 - h / 2) / focal, np.ones((h, w))], -1) @ cam
    with np.errstate(divide='ignore', invalid='ignore'):
        t = (ground - eye[1]) / d[..., 1]
    hit = (t > 0) & (t < 900)
    gx, gz = eye[0] + d[..., 0] * t, eye[2] + d[..., 2] * t
    check = ((np.floor(np.where(hit, gx, 0) / 16) + np.floor(np.where(hit, gz, 0) / 16)) % 2)
    img[hit] = (np.array([0.30, 0.36, 0.28]) + 0.05 * check[..., None])[hit]
    z[hit] = t[hit]
    light = unit((0.4, 0.8, -0.45))
    texs = {}
    for rig, pose, place in parts:
        if rig.texture not in texs:
            texs[rig.texture] = np.array(Image.open(rig.texture).convert('RGBA')).astype(float) / 255.0
        tex = texs[rig.texture]
        TH, TW = tex.shape[:2]
        for pts, uvs, _b in quads_of(rig, pose, place):
            n = np.cross(pts[1] - pts[0], pts[3] - pts[0])
            nn = np.linalg.norm(n)
            if nn < 1e-9 or n @ (pts[0] - eye) < 0:
                continue
            n = n / nn
            p = (pts - eye) @ cam.T
            if (p[:, 2] < 0.5).any():
                continue
            sx, sy = w / 2 + focal * p[:, 0] / p[:, 2], h / 2 - focal * p[:, 1] / p[:, 2]
            x0, x1 = int(max(0, sx.min())), int(min(w - 1, sx.max() + 1))
            y0, y1 = int(max(0, sy.min())), int(min(h - 1, sy.max() + 1))
            if x0 > x1 or y0 > y1:
                continue
            X, Y = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
            e1, e2 = p[1] - p[0], p[3] - p[0]
            pn = np.cross(e1, e2)
            ray = np.stack([(X - w / 2) / focal, -(Y - h / 2) / focal, np.ones_like(X)], -1)
            dn = ray @ pn
            with np.errstate(divide='ignore', invalid='ignore'):
                depth = (pn @ p[0]) / dn
            q = ray * depth[..., None] - p[0]
            u1, u2 = np.cross(e2, pn), np.cross(pn, e1)
            a, b = (q @ u1) / (e1 @ u1), (q @ u2) / (e2 @ u2)
            ok = (a >= 0) & (a <= 1) & (b >= 0) & (b <= 1) & (depth < z[y0:y1 + 1, x0:x1 + 1])
            if not ok.any():
                continue
            uv = np.asarray(uvs, float)
            U = uv[0] + a[..., None] * (uv[1] - uv[0]) + b[..., None] * (uv[3] - uv[0])
            col = tex[np.clip((np.nan_to_num(U[..., 1]) * TH).astype(int), 0, TH - 1), np.clip((np.nan_to_num(U[..., 0]) * TW).astype(int), 0, TW - 1)]
            ok &= col[..., 3] > 0.3
            shade = 0.62 + 0.55 * abs(float(n @ light))
            img[y0:y1 + 1, x0:x1 + 1][ok] = np.clip(col[..., :3][ok] * shade * 1.35 + 0.03, 0, 1)
            z[y0:y1 + 1, x0:x1 + 1][ok] = depth[ok]
    for a, b, colour, wide in lines:        # (a beam: a tube of light)
        a, b = np.asarray(a, float), np.asarray(b, float)
        for k in np.linspace(0, 1, 500):
            c = (a + (b - a) * k - eye) @ cam.T
            if c[2] < 0.5:
                continue
            x, y, r = w / 2 + focal * c[0] / c[2], h / 2 - focal * c[1] / c[2], max(0.7, focal * wide / c[2])
            x0, x1, y0, y1 = int(max(0, x - r)), int(min(w - 1, x + r)), int(max(0, y - r)), int(min(h - 1, y + r))
            if x0 <= x1 and y0 <= y1:
                m = z[y0:y1 + 1, x0:x1 + 1] > c[2]
                img[y0:y1 + 1, x0:x1 + 1][m] = colour
    return Image.fromarray((img * 255).astype(np.uint8))
