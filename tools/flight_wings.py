"""
How Ghidorah (tools/make_wyvern.py) and King Ghidorah (tools/make_ghidorah.py) hold and beat their wings flying.

Both wings are built standing up, in a plane facing forward (the fingers hanging down from the wrist), which is how
they're held on the ground and spread to roar. Flying, a wing is turned a quarter turn about its own length at the
shoulder so that its fingers trail back behind the arm and the membranes lie flat across the air; from there it's
raised and lowered as a whole (its elevation: 0 flat out to the side, +90 straight up, -90 straight down, measured in
the air, whatever the body's pitch) and swept forward and back, the joints further out each a beat behind the one
before (the shoulder leads, the arm, the forearm, the hand, the fingers follow), so a beat ripples out along the wing:
going up, the tips trail below the shoulder; coming down, above it.

The shoulder's turn is worked out in the air's frame (the body's pitch and breathing taken off: the chain of bones it
hangs from), so a wing at elevation 0 is level whether the body is pitched 10 degrees or 70. The membranes between
the bones are fitted to them afterwards (solve_webs, and client.render.WingWebs in the game), whatever they do.
"""
import math

import numpy as np

TAU = 2 * math.pi

# A beat (fractions of it: elevation, degrees, at the reference top +70 and bottom -38): neutral, the upstroke rising
# (elbows bending), the top (slowing to turn over), the downstroke, flat out (its most powerful), the bottom, the
# recovery, and neutral again.
FLAP_KEYS = [(0.00, 5.0), (0.15, 35.0), (0.30, 70.0), (0.45, 20.0), (0.55, 0.0), (0.70, -38.0), (0.85, -15.0)]
FLAP_TOP, FLAP_BOTTOM = 70.0, -38.0


def periodic_curve(keys, u):
    """A smooth loop through keys [(u, value)] (u in [0, 1)): cubic between them, level at every peak and trough so it
    slows into each and doesn't overshoot (Fritsch-Carlson slopes)."""
    u %= 1.0
    n = len(keys)
    xs = [k[0] for k in keys] + [1.0]
    ys = [k[1] for k in keys] + [keys[0][1]]
    # secant slopes round the loop
    hs = [xs[i + 1] - xs[i] for i in range(n)]
    d = [(ys[i + 1] - ys[i]) / hs[i] for i in range(n)]
    m = []
    for i in range(n):
        a, b = d[i - 1], d[i]
        if a * b <= 0:
            m.append(0.0)
        else:
            w1, w2 = 2 * hs[i] + hs[i - 1], hs[i] + 2 * hs[i - 1]
            m.append((w1 + w2) / (w1 / a + w2 / b))
    m.append(m[0])
    for i in range(n):
        if xs[i] <= u <= xs[i + 1]:
            h = xs[i + 1] - xs[i]
            s = (u - xs[i]) / h
            h00, h10 = 2 * s ** 3 - 3 * s ** 2 + 1, s ** 3 - 2 * s ** 2 + s
            h01, h11 = -2 * s ** 3 + 3 * s ** 2, s ** 3 - s ** 2
            return h00 * ys[i] + h10 * h * m[i] + h01 * ys[i + 1] + h11 * h * m[i + 1]
    return ys[0]


def beat(u, top=FLAP_TOP, bottom=FLAP_BOTTOM):
    """A wing's elevation u of the way through a beat, its top and bottom set (the rest of the beat scaled to them)."""
    e = periodic_curve(FLAP_KEYS, u)
    return e * top / FLAP_TOP if e > 0 else e * bottom / FLAP_BOTTOM


def fold(u):
    """How folded the wing is (0 out straight, 1 as far as it goes in a beat): bending as it rises, out again for the
    downstroke."""
    u %= 1.0
    return math.sin(math.pi * u / 0.45) ** 2 if u < 0.45 else 0.0


def down(u):
    """How hard it's pressing down (0 to 1): the downstroke, most of all as it passes flat out."""
    u %= 1.0
    return math.sin(math.pi * (u - 0.32) / 0.42) ** 2 if 0.32 < u < 0.74 else 0.0


class Wings:
    """One creature's wings: `mg` (make_ghidorah: its geo_rot and euler), the chain of bones a wing hangs from, root
    first (its shoulder bone's parent last), and how much a joint further out lags the one before (seconds)."""

    def __init__(self, mg, chain, lag=0.08, sweep=10.0):
        self.mg = mg
        self.chain = chain
        self.lag = lag
        self.sweep = sweep

    def parent(self, p):
        """The world turn of the bone the wing hangs from, in this pose."""
        R = np.eye(3)
        for b in self.chain:
            r = p.get(b, {}).get('rotation', [0.0, 0.0, 0.0])
            R = R @ self.mg.geo_rot(*r)
        return R

    def put(self, p, side, elev, sweep, twist=0.0, bends=(0.0, 0.0, 0.0, 0.0), folds=(0.0, 0.0, 0.0),
            fingers=(0.0, 0.0, 0.0), spread=(0.0, 0.0, 0.0), parent=None):
        """One wing ('r' or 'l'): its shoulder raised `elev` and swept back `sweep` (degrees, in the air), turned flat
        (and `twist` more: its trailing edge up); each joint further out bent up by `bends` (upper arm, forearm, hand,
        fingers: degrees up from the one before), the arm folded by `folds` (upper arm, forearm, hand: in the wing's
        plane), each finger bent up a little more (`fingers`) and spread (`spread`, forward)."""
        R = self.parent(p) if parent is None else parent
        local = self.mg.euler(R.T @ self.mg.geo_rot(90.0 + twist, sweep, elev))

        def add(bone, x, y, z):
            if side == 'r':
                p.add(bone + '_r', 'rotation', [x, y, z])
            else:
                p.add(bone + '_l', 'rotation', [x, -y, -z])

        add('wing_shoulder', *local)
        add('wing_upper', 0.0, bends[0], folds[0])
        add('wing_fore', 0.0, bends[1], folds[1])
        add('wing_hand', 0.0, bends[2], folds[2])
        for i in range(3):
            add('wing_finger%d' % (i + 1), 0.0, bends[3] + fingers[i], spread[i])

    def flap(self, p, t, period, top=FLAP_TOP, bottom=FLAP_BOTTOM, sweep=None, power=1.0, side=None, offset=0.0,
             fold_k=1.0, tilt=(0.0, 0.0), twist=0.0):
        """Beating, `period` seconds a beat (t seconds in, `offset` beats on): the shoulder leading, each joint out a
        lag behind it; elbows bending on the way up, swept forward and twisted down into the downstroke. tilt: degrees
        added to (right, left) wing's elevation; twist: the whole beat tilted (negative: the membranes up at the front,
        braking). Returns u, how far through its beat the shoulder is."""
        sweep = self.sweep if sweep is None else sweep
        u = t / period + offset
        d = self.lag / period
        e = [beat(u - k * d, top, bottom) for k in range(6)]
        f = [fold(u - k * d) for k in range(4)]
        dn = down(u)
        R = self.parent(p)
        for s, extra in zip(('r', 'l'), tilt):
            if side is not None and s != side:
                continue
            self.put(p, s, 0.55 * e[0] + 0.45 * e[1] + extra, sweep + 10.0 * f[0] - 7.0 * dn * power,
                     twist=twist + 9.0 * dn * power - 10.0 * f[1],
                     bends=(0.0, e[2] - e[1], e[3] - e[2], e[4] - e[3]),
                     folds=(-6.0 * f[1] * fold_k, 18.0 * f[1] * fold_k, -22.0 * f[2] * fold_k),
                     fingers=(2.0 * (e[5] - e[4]), 0.0, -2.0 * (e[5] - e[4])),
                     spread=(3.0 * f[3], 0.0, -4.0 * f[3]), parent=R)
        return u

    def glide(self, p, t, length, elev=6.0, sweep=None, flutter=1.0, tilt=(0.0, 0.0), twist=0.0, curl=8.0):
        """Held out nearly flat and still (elevation about `elev`, drifting a few degrees), the fingertips curled up,
        the membranes trembling in the air, each wing steadying itself on its own (out of step with the other)."""
        sweep = self.sweep if sweep is None else sweep
        R = self.parent(p)
        for k, (s, extra) in enumerate(zip(('r', 'l'), tilt)):
            ph = TAU * t / length + k * 1.7
            e = elev + 4.0 * math.sin(TAU * t / length) + 1.5 * math.sin(2 * ph + 0.4) + extra
            q = TAU * 3 * t / length + k * 2.3       # (the membranes and fingers: quicker, smaller)
            self.put(p, s, e, sweep + 2.0 * math.sin(ph + 1.1), twist=twist + 1.5 * math.sin(ph + 2.0),
                     bends=(0.0, -1.0 + 1.0 * math.sin(ph - 0.6), 2.0, curl + 1.2 * flutter * math.sin(q)),
                     folds=(0.0, 1.5 * math.sin(ph + 0.3), -1.0 * math.sin(ph + 0.9)),
                     fingers=(0.8 * flutter * math.sin(q + 0.5), 0.6 * flutter * math.sin(q + 1.7),
                              -0.8 * flutter * math.sin(q + 2.9)),
                     spread=(1.0 * math.sin(q * 0.5 + 1.0), 0.0, -1.0 * math.sin(q * 0.5 + 2.0)), parent=R)


def curve(keys, t):
    """A smooth run through keys [(t, value)] (not a loop: level before the first and after the last), slowing into
    each peak and trough (Fritsch-Carlson slopes)."""
    xs = [k[0] for k in keys]
    ys = [k[1] for k in keys]
    if t <= xs[0]:
        return ys[0]
    if t >= xs[-1]:
        return ys[-1]
    n = len(keys)
    hs = [xs[i + 1] - xs[i] for i in range(n - 1)]
    d = [(ys[i + 1] - ys[i]) / hs[i] for i in range(n - 1)]
    m = [0.0]
    for i in range(1, n - 1):
        a, b = d[i - 1], d[i]
        if a * b <= 0:
            m.append(0.0)
        else:
            w1, w2 = 2 * hs[i] + hs[i - 1], hs[i] + 2 * hs[i - 1]
            m.append((w1 + w2) / (w1 / a + w2 / b))
    m.append(0.0)
    for i in range(n - 1):
        if xs[i] <= t <= xs[i + 1]:
            h = hs[i]
            s = (t - xs[i]) / h
            h00, h10 = 2 * s ** 3 - 3 * s ** 2 + 1, s ** 3 - 2 * s ** 2 + s
            h01, h11 = -2 * s ** 3 + 3 * s ** 2, s ** 3 - s ** 2
            return h00 * ys[i] + h10 * h * m[i] + h01 * ys[i + 1] + h11 * h * m[i + 1]
    return ys[-1]


def mix(a, b, w, pose_class=dict):
    """Pose a turned into pose b by w (0: a, 1: b), channel by channel (rotations and positions in a straight line,
    scales likewise): for poses near one another (wings: slerp_wings)."""
    out = pose_class()
    for bone in set(a) | set(b):
        ca, cb = a.get(bone, {}), b.get(bone, {})
        out[bone] = {}
        for ch in set(ca) | set(cb):
            rest = [1.0, 1.0, 1.0] if ch == 'scale' else [0.0, 0.0, 0.0]
            va, vb = ca.get(ch, rest), cb.get(ch, rest)
            out[bone][ch] = [x + (y - x) * w for x, y in zip(va, vb)]
    return out


def quat(R):
    w = math.sqrt(max(0.0, 1.0 + R[0, 0] + R[1, 1] + R[2, 2])) / 2
    x = math.copysign(math.sqrt(max(0.0, 1.0 + R[0, 0] - R[1, 1] - R[2, 2])) / 2, R[2, 1] - R[1, 2])
    y = math.copysign(math.sqrt(max(0.0, 1.0 - R[0, 0] + R[1, 1] - R[2, 2])) / 2, R[0, 2] - R[2, 0])
    z = math.copysign(math.sqrt(max(0.0, 1.0 - R[0, 0] - R[1, 1] + R[2, 2])) / 2, R[1, 0] - R[0, 1])
    q = np.array([w, x, y, z])
    return q / np.linalg.norm(q)


def rot_of(q):
    w, x, y, z = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                     [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def slerp_euler(mg, a, b, t):
    """Between two rotations (Bedrock degrees) the shortest way round, not angle by angle (a wing flying and a wing
    on the ground are far apart), unwrapped to stay near the straight-line blend (so frames run on smoothly)."""
    if t <= 0.0:
        return list(a)
    if t >= 1.0:
        return list(b)
    qa, qb = quat(mg.geo_rot(*a)), quat(mg.geo_rot(*b))
    d = float(qa @ qb)
    if d < 0:
        qb, d = -qb, -d
    if d > 0.9995:
        q = qa + (qb - qa) * t
    else:
        th = math.acos(d)
        q = (math.sin((1 - t) * th) * qa + math.sin(t * th) * qb) / math.sin(th)
    e = mg.euler(rot_of(q / np.linalg.norm(q)))
    lin = [x + (y - x) * t for x, y in zip(a, b)]
    return [v + 360.0 * round((pv - v) / 360.0) for v, pv in zip(e, lin)]


WING_BONES = ('wing_shoulder', 'wing_upper', 'wing_fore', 'wing_hand', 'wing_finger1', 'wing_finger2', 'wing_finger3',
              'wing_claw')


def slerp_wings(mg, out, a, b, t):
    """Both wings in `out` (a pose) set between their poses in poses a and b, each joint turned the shortest way."""
    for bone in WING_BONES:
        for s in ('r', 'l'):
            name = '%s_%s' % (bone, s)
            ra = a.get(name, {}).get('rotation', [0.0, 0.0, 0.0])
            rb = b.get(name, {}).get('rotation', [0.0, 0.0, 0.0])
            out.setdefault(name, {})['rotation'] = slerp_euler(mg, ra, rb, t)
