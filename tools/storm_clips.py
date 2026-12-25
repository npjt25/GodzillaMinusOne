"""King Ghidorah's clips in and out of his storm (tools/make_ghidorah.py's STORM bakes them): his way down out of the
clouds to a heavy landing, his three-headed roar and his stance after it; his departure for a village, up into the
clouds again; his flight inside them; and his way down in a hurry, at something to fight.

Each of those is one unbroken movement, down(t), up(t), plunge(t), and the clips are windows on it, so that one runs on
into the next without a seam (KingGhidorahStormScript.Clip has their lengths; it plays them by the plan's clock, so the
pose always fits where he is on his way).

Times are seconds. Out of the cloud at 0, his feet strike the ground at LANDS, he's up at full height at STANDS, his roar
is over at QUIET, and he's in his stance (the first moment of his idle) at SETTLED."""
import math

import numpy as np

import flight_wings as fw
import render_preview as rp

LANDS, STANDS, QUIET, SETTLED = 8.0, 11.0, 16.0, 18.0
TRAVEL_LEN = 4.0
UP_LEN = 13.0
PLUNGE_LANDS, PLUNGE_LEN = 5.0, 7.0
LIES = 74.0             # how far forward he lies, flying in the cloud (degrees from upright)
STREAMING = -20.0       # his tails' first joints turned down, to trail straight out behind him as he lies so
FOLDED = (-12.0, 42.0, -48.0)       # his arm folded as he dives (fly_dive's)


class Storm:
    def __init__(self, mg):
        self.mg = mg

    # ------------------------------------------------------------ in the air
    def soar(self, t, length, pitch, reach=0.0, legs=None, sway=1.0, tail=0.0, look=0.0, chest=0.0, spread=6.0, drag=0.0):
        """His body flying, as make_ghidorah's flight_body, but everything it takes may lie between two of its poses.
        legs: [(name in LEGS or a tuple, weight)]; tail: his tails' first joints lifted; drag: a wave through them."""
        mg = self.mg
        p = mg.Pose()
        p.rot('root', pitch)
        p.rot('chest', chest)
        extra = pitch - 28.0
        for h in mg.HEADS:
            side = mg.SIDE[h]
            c = -extra / 8.0 * (1.0 - reach)
            free = [-5 + c, -5 + c, -4 + c, -2 + c, c, 2 + c, 3 + c, 3 + c]
            curl = [v * (1.0 - reach) - extra / 8.0 * reach * 0.6 for v in free]
            mg.neck_curl(p, h, curl, yaw=side * spread * (1.0 - 0.4 * reach))
            mg.head_look(p, h, -10 - extra * 0.3 * (1.0 - reach) + look, side * 8)
            mg.wander(p, h, t, length, 0.4 * sway)
        joints = [0.0] * 4
        for pose, w in legs:
            pose = mg.LEGS[pose] if isinstance(pose, str) else pose
            joints = [a + b * w for a, b in zip(joints, pose)]
        for bone, v in zip(('leg_thigh', 'leg_shin', 'leg_foot', 'leg_toes'), joints):
            mg_sway = 2.0 * sway * math.sin(mg.TAU * t / length)
            p.sym(bone, v + (mg_sway if bone == 'leg_thigh' else 0.0))
        for k, s in enumerate(mg.SIDES):
            sign = 1 if s == 'r' else -1
            for i in range(mg.TAIL_SEGS):
                wave = math.sin(mg.TAU * t / length - i * 0.5 + k * 1.3)
                p.rot('tail_%s_%d' % (s, i + 1), (14 if i == 0 else 1.5) + tail * (1 if i < 3 else 0.25) + 2.5 * wave * sway
                      + drag * math.sin(1.1 * i - 2.0), sign * (-3 + 2 * wave * sway), 0)
        return p

    def wings(self, p, t, elev, sweep, folded, twist, curl=5.0, flutter=0.0):
        """His wings by curves of the time: raised `elev`, swept back, folded (0 to 1) and tilted, each joint further out
        a little behind the one before; bent at the elbows as they rise."""
        mg = self.mg
        W = mg.WINGS
        lag = W.lag
        e = [elev(t - k * lag) for k in range(6)]
        rising = [max(0.0, min(1.0, (elev(t - k * lag + 0.05) - elev(t - k * lag - 0.05)) / 0.1 / 190.0)) for k in range(4)]
        f = [folded(t - k * lag) for k in range(4)]
        R = W.parent(p)
        for k, s in enumerate(mg.SIDES):
            q = mg.TAU * 1.5 * t + k * 1.9          # (the rush of air in his membranes)
            shake = flutter * math.sin(q)
            W.put(p, s, 0.55 * e[0] + 0.45 * e[1] + 0.8 * shake, sweep(t) + 10.0 * rising[0] + 28.0 * f[0], twist=twist(t),
                  bends=(0.0, e[2] - e[1], e[3] - e[2], e[4] - e[3] + curl * (1.0 - 0.5 * f[2]) + shake),
                  folds=(FOLDED[0] * f[1] - 6.0 * rising[1], FOLDED[1] * f[1] + 18.0 * rising[1],
                         FOLDED[2] * f[2] - 22.0 * rising[2]),
                  fingers=(2.0 * (e[5] - e[4]) * 0.5 + shake, 0.0, -(e[5] - e[4]) - shake),
                  spread=(3.0 * rising[3] - 6.0 * f[3], 0.0, -4.0 * rising[3] + 6.0 * f[3]), parent=R)

    def hands(self, p, poses):
        mg = self.mg
        for pose, w in poses:
            if w > 0.0:
                curl, fan, each = pose
                mg.hand_pose(p, curl, fan, each, w)

    # ------------------------------------------------------------ inside the clouds
    def travel_elev(self, t):
        u = self.mg.TAU * t / TRAVEL_LEN
        return 5.0 + 11.0 * math.sin(u) + 2.0 * math.sin(2 * u + 0.6)

    def travel(self, t):
        """(A loop) lying along the storm inside it, a slow shallow beat, the long bodies of him streaming behind."""
        p = self.soar(t, TRAVEL_LEN, LIES + 1.5 * math.sin(self.mg.TAU * t / TRAVEL_LEN), 0.35, [('tucked', 0.3), ('stream', 0.7)],
                      sway=1.0, tail=STREAMING)
        self.wings(p, t, self.travel_elev, lambda t: 14.0, lambda t: 0.0, lambda t: 0.0)
        self.hands(p, [(self.mg.HAND_FLY, 1.0)])
        return p

    # ------------------------------------------------------------ down out of them
    PITCH = [(0.0, LIES), (0.35, LIES + 1.0), (1.6, 128.0), (2.7, 122.0), (4.0, 90.0), (5.0, 58.0), (6.0, 24.0), (6.75, 1.0), (7.4, 6.0),
             (LANDS, 13.0)]
    ELEV = [(-1.0, 5.0), (0.0, 7.0), (1.3, 13.0), (2.4, 8.0), (3.4, 14.0), (4.3, 9.0), (5.1, 24.0), (6.05, 74.0), (6.2, 74.0), (6.85, -40.0),
            (7.55, 46.0), (LANDS + 0.1, 62.0), (LANDS + 0.6, -6.0), (LANDS + 1.2, 2.0)]
    FOLD = [(0.0, 0.0), (0.5, 0.05), (1.7, 0.95), (2.6, 0.8), (4.2, 0.1), (5.0, 0.0)]
    TWIST = [(0.0, 0.0), (1.6, -6.0), (4.0, 0.0), (5.4, -16.0), (6.1, -28.0), (6.8, -8.0), (7.6, -18.0), (LANDS, -16.0)]
    TAILS = [(0.0, STREAMING), (1.6, STREAMING - 1.0), (4.0, STREAMING), (6.0, -11.0), (7.4, -9.0), (LANDS, -5.0)]
    REACH = [(0.0, 0.35), (1.4, 0.85), (3.0, 0.7), (5.0, 0.3), (6.4, 0.0)]

    def fall(self, t):
        """Him in the air on his way down (0 to LANDS)."""
        mg = self.mg
        stream = fw.curve([(0.0, 0.0), (1.4, 1.0), (3.2, 1.0), (4.8, 0.0)], t)
        reaching = fw.curve([(4.4, 0.0), (6.0, 1.0)], t)
        bent = fw.curve([(6.7, 0.0), (7.7, 1.0)], t)
        rest = max(0.0, 1.0 - stream - reaching)
        # (reaching for the ground: his legs down and forward, talons out; then bent to take his weight)
        legs = [('tucked', 0.3 * rest), ('stream', stream + 0.7 * rest), ((-10, 14, 2, -16), reaching * (1.0 - bent)),
                ((-34, 40, -6, -14), reaching * bent)]
        beat = fw.curve([(6.1, 0.0), (6.6, 1.0), (7.3, 0.0)], t)
        p = self.soar(t, TRAVEL_LEN, fw.curve(self.PITCH, t), fw.curve(self.REACH, t), legs, sway=1.0 - 0.6 * stream,
                      tail=fw.curve(self.TAILS, t) - 10.0 * beat, chest=-9.0 * reaching + 14.0 * beat,
                      spread=6.0 + 6.0 * reaching, drag=5.0 * beat)
        self.wings(p, t, lambda s: fw.curve(self.ELEV, s), lambda s: 14.0 - 14.0 * reaching, lambda s: fw.curve(self.FOLD, s),
                   lambda s: fw.curve(self.TWIST, s), curl=5.0 + 4.0 * reaching, flutter=1.0 + 1.5 * stream)
        self.hands(p, [(mg.HAND_FLY, 1.0 - reaching), (mg.HAND_LAND, reaching)])
        return p

    CROUCH = [(LANDS, 0.9), (LANDS + 0.42, 1.7), (LANDS + 0.7, 1.6), (LANDS + 1.0, 1.55), (LANDS + 2.0, 0.75), (STANDS, 0.25),
              (STANDS + 0.45, 0.55), (STANDS + 1.1, 0.3), (15.0, 0.35), (QUIET, 0.75), (17.6, 1.0)]

    def on_the_ground(self, t):
        """Him standing on it (LANDS to SETTLED), his wings aside: struck down onto bent legs, his chest thrown forward and his
        necks after it; up out of that, slowly, to all his height; roaring; and settling into his stance."""
        mg = self.mg
        p = mg.Pose()
        mg.crouch(p, fw.curve(self.CROUCH, t))
        dip = fw.curve([(LANDS, 0.0), (LANDS + 0.5, 1.0), (LANDS + 1.0, 0.85), (LANDS + 2.1, 0.0)], t)
        tall = fw.curve([(LANDS + 1.4, 0.0), (STANDS - 0.1, 1.0), (15.2, 1.0), (QUIET + 0.6, 0.0)], t)
        roar = fw.curve([(STANDS - 0.2, 0.0), (STANDS + 0.7, 1.0), (14.9, 1.0), (QUIET, 0.0)], t)
        drawn = fw.curve([(STANDS - 0.55, 0.0), (STANDS - 0.05, 1.0), (STANDS + 0.35, 0.0)], t)       # (his breath before it)
        p.sym('leg_thigh', -17.0 * dip)          # (deeper on his legs than he's bowed forward)
        p.sym('leg_shin', 27.0 * dip)
        p.sym('leg_foot', -10.0 * dip)
        p.rot('torso', 4.0 * dip - 7.0 * tall - 5.0 * drawn - 2.0 * roar)
        p.rot('chest', 3.0 * dip - 8.0 * tall - 6.0 * drawn - 2.0 * roar)
        big = 1.0 + 0.045 * drawn + 0.02 * roar
        p.add('chest', 'scale', [big, 1.0 + 0.3 * (big - 1.0), big])
        mg.breathe(p, t - LANDS, 10.0, 3, 1.6 * (1.0 - roar))
        for h in mg.HEADS:
            side = mg.SIDE[h]
            lag = {'c': 0.0, 'l': 0.07, 'r': 0.13}[h]
            drop = fw.curve([(LANDS + lag, 0.0), (LANDS + 0.55 + lag, 1.0), (LANDS + 0.95 + lag, 0.75), (LANDS + 2.1 + lag, 0.0)], t)
            high = tall * (1.0 if h == 'c' else 0.55)
            mg.neck_curl(p, h, [(9 * drop) - 4 * high, 9 * drop - 3.5 * high, 8 * drop - 2 * high, 6 * drop - high, 4 * drop + high,
                                2 * drop + 2 * high, 2 * high, -3 * drop + 2 * high], yaw=side * (8.0 * tall + 10.0 * drop))
            mg.wander(p, h, t, 9.0, 0.35 * (1.0 - roar))
            t0 = STANDS + {'c': 0.12, 'l': 0.32, 'r': 0.52}[h]
            if t > t0 - 0.4:
                mg.roar_head(p, h, t, t0, hold=QUIET - 0.75 - t0 + {'c': 0.12, 'l': 0.0, 'r': 0.2}[h] - 0.25)
            # (each roaring its own way: the necks never still, never together)
            q = mg.TAU * {'c': 0.42, 'l': 0.55, 'r': 0.48}[h] * (t - STANDS) + ord(h)
            for i in range(mg.NECK_SEGS):
                p.rot('neck_%s_%d' % (h, i + 1), 1.6 * roar * math.sin(q - i * 0.35), 2.2 * roar * math.sin(q * 0.8 + 1.0 - i * 0.3))
        swing = fw.curve([(LANDS, -0.2), (LANDS + 0.55, 1.0), (LANDS + 1.3, 0.35), (LANDS + 2.6, 0.0)], t)
        mg.tails(p, t - SETTLED, 6.0, 3.0 + 5.0 * roar, 1, low=3.0)
        for k, s in enumerate(mg.SIDES):
            sign = 1 if s == 'r' else -1
            for i in range(mg.TAIL_SEGS):
                # (his tails coming on after the rest of him has stopped, thrown down and forward past his legs)
                late = max(0.0, swing - 0.05 * i)
                p.rot('tail_%s_%d' % (s, i + 1), (7.0 if i < 2 else -2.2) * late, sign * 5.0 * late, 0)
        return p

    def raised(self, t):
        """His wings held high over him, at full height and roaring."""
        mg = self.mg
        q = mg.Pose()
        roar = fw.curve([(STANDS - 0.1, 0.0), (STANDS + 0.8, 1.0), (15.0, 1.0), (QUIET + 0.4, 0.3)], t)
        mg.blend_wings(q, [(mg.SPREAD, 1.0), (mg.RAISED_V, 1.0 - 0.45 * roar)])
        q.sym('wing_shoulder', 0, 0, 3.0 * roar * math.sin(mg.TAU * 1.9 * t) * 0.6 + 2.0 * math.sin(mg.TAU * 0.35 * t))
        q.sym('wing_hand', 0, 0, 3.0 * math.sin(mg.TAU * 0.35 * t - 0.9))
        return q

    def down(self, t):
        """All of it, from inside the clouds to his stance (0 to SETTLED)."""
        mg = self.mg
        if t <= LANDS:
            w = mg.smooth(t / 1.0)
            p = self.fall(t)
            if w < 1.0:
                a = self.travel(t)
                out = fw.mix(a, p, w, mg.Pose)
                fw.slerp_wings(mg, out, a, p, w)
                p = out
            return p
        air = self.fall(LANDS)
        p = fw.mix(air, self.on_the_ground(t), mg.smooth((t - LANDS) / 0.4), mg.Pose)
        # his wings: beaten down as he strikes, slowly raised over him, and planted again
        struck = mg.copy_pose(p)
        for bone in list(struck):
            if bone.startswith('wing_'):
                del struck[bone]
        beaten = mg.copy_pose(struck)
        self.wings(beaten, t, lambda s: fw.curve(self.ELEV, s), lambda s: 4.0 - 10.0 * mg.smooth((s - LANDS) / 0.6), lambda s: 0.0,
                   lambda s: fw.curve([(LANDS, -16.0), (LANDS + 0.7, -22.0)], s), curl=9.0)
        self.hands(beaten, [(mg.HAND_LAND, 1.0)])
        high = self.raised(t)
        up = mg.smooth((t - LANDS - 0.75) / 2.0)
        for bone in set(beaten) | set(high):
            if bone.startswith('wing_') and not bone.startswith(WINGS_TURN):
                a = beaten.get(bone, {}).get('rotation', [0.0] * 3)
                b = high.get(bone, {}).get('rotation', [0.0] * 3)
                p[bone] = {'rotation': [x + (y - x) * up for x, y in zip(a, b)]}
        fw.slerp_wings(mg, p, beaten, high, up)
        if t > QUIET - 0.5:
            w = mg.smooth((t - QUIET + 0.5) / (SETTLED - QUIET + 0.5))
            rest = mg.idle((t - SETTLED) % mg.IDLE_LEN)
            out = fw.mix(p, rest, w, mg.Pose)
            fw.slerp_wings(mg, out, p, rest, w)
            p = out
        return p

    # ------------------------------------------------------------ up into them
    UP_CROUCH = [(0.0, 1.0), (1.6, 0.25), (2.2, 0.3), (3.6, 2.15), (3.95, 2.2), (4.68, -0.15), (5.6, 0.0)]
    UP_ELEV = [(3.0, 30.0), (3.85, 84.0), (4.15, 86.0), (4.68, -46.0), (5.45, 74.0), (6.1, -44.0), (6.95, 72.0), (7.6, -42.0), (8.45, 70.0),
               (9.1, -40.0), (9.95, 66.0), (10.6, -34.0), (11.4, 48.0), (12.05, -18.0), (12.7, 12.0), (UP_LEN, 6.0)]
    UP_PITCH = [(4.15, 0.0), (4.9, 22.0), (6.0, 26.0), (9.6, 30.0), (12.6, LIES), (UP_LEN, LIES)]

    def leave(self, t):
        """Him still on the ground, his wings aside: he turns to look where he's going, draws himself up, and gathers himself."""
        mg = self.mg
        p = mg.Pose()
        c = fw.curve(self.UP_CROUCH, t)
        mg.crouch(p, max(0.0, c))
        if c < 0:
            p.sym('leg_thigh', 10 * c)
            p.sym('leg_shin', 18 * c)
        tall = fw.curve([(0.0, 0.0), (1.6, 1.0), (2.3, 1.0), (3.4, 0.0)], t)
        gather = fw.curve([(2.4, 0.0), (3.7, 1.0), (3.95, 1.0), (4.7, 0.0)], t)
        p.rot('torso', -7.0 * tall + 8.0 * gather)
        p.rot('chest', -8.0 * tall + 5.0 * gather)
        for h in mg.HEADS:
            side = mg.SIDE[h]
            mg.neck_curl(p, h, [-4 * tall + 5 * gather, -4 * tall + 5 * gather, -2 * tall + 4 * gather, 2 * gather, tall - gather,
                                2 * tall - 3 * gather, 2 * tall - 4 * gather, 2 * tall - 4 * gather], yaw=side * 8.0 * tall)
            mg.wander(p, h, t, 6.0, 1.0 - 0.6 * gather)
        mg.breathe(p, t, 6.0, 2, 1.0 + 1.2 * gather)
        mg.tails(p, t, 6.0, 3.0 + 3.0 * gather, 1, low=3.0 - 5.0 * gather)
        return p

    def climb(self, t):
        """Him off the ground and climbing (from 4.15), and lying down along the storm as he goes into it."""
        mg = self.mg
        level = fw.curve([(10.0, 0.0), (12.7, 1.0)], t)
        off = fw.curve([(4.2, 0.0), (5.3, 1.0)], t)
        slope = (fw.curve(self.UP_ELEV, t + 0.05) - fw.curve(self.UP_ELEV, t - 0.05)) / 0.1
        beat = max(-1.0, min(1.0, -slope / 260.0)) * (1.0 - level)      # (+1: pressing down hard)
        legs = [('down', 1.0 - off), ('trail', off * (1.0 - level)), ('tucked', off * 0.3 * level), ('stream', off * 0.7 * level)]
        p = self.soar(t - UP_LEN, TRAVEL_LEN, fw.curve(self.UP_PITCH, t) + 3.0 * beat, 0.35 * level, legs, sway=1.0,
                      tail=(-9.0 * (1.0 - level) + STREAMING * level) * off, chest=3.0 * beat, drag=2.5 * beat)
        self.hands(p, [(mg.HAND_FLY, 1.0)])
        return p

    def up(self, t):
        """All of it, from his stance to inside the clouds (0 to UP_LEN)."""
        mg = self.mg
        w = mg.smooth((t - 4.2) / 0.75)
        if w <= 0.0:
            p = self.leave(t)
        elif w >= 1.0:
            p = self.climb(t)
        else:
            a, b = self.leave(t), self.climb(t)
            for q in (a, b):
                for bone in [x for x in q if x.startswith('wing_')]:
                    del q[bone]
            p = fw.mix(a, b, w, mg.Pose)
        if t < 4.95:
            for bone in [x for x in p if x.startswith('wing_')]:
                del p[bone]
        else:
            for bone in [x for x in p if x.startswith(WINGS_TURN)]:
                del p[bone]
        beating = mg.copy_pose(p)
        level = fw.curve([(10.0, 0.0), (12.7, 1.0)], t)
        self.wings(beating, t, lambda s: fw.curve(self.UP_ELEV, s), lambda s: 8.0 + 6.0 * level, lambda s: 0.0,
                   lambda s: 8.0 * max(0.0, min(1.0, -(fw.curve(self.UP_ELEV, s + 0.05) - fw.curve(self.UP_ELEV, s - 0.05)) / 26.0)) * (1.0 - level),
                   curl=5.0)
        if t >= 4.95:
            p = beating
        else:
            # on the ground: planted, then opened out over him, then drawn up for the stroke that takes him off it
            planted = mg.idle(t % mg.IDLE_LEN)
            opened = mg.Pose()
            mg.blend_wings(opened, [(mg.SPREAD, 1.0), (mg.RAISED_V, 0.5)])
            a = mg.smooth(t / 1.7)
            b = mg.smooth((t - 2.3) / 1.5)
            first = mg.Pose()
            fw.slerp_wings(mg, first, planted, opened, a)
            fw.slerp_wings(mg, p, first, beating, b)
            fists = mg.Pose()
            self.hands(fists, [(mg.HAND_REST, 1.0 - a), (mg.HAND_SPREAD, a * (1.0 - b)), (mg.HAND_FLY, b)])
            for bone, ch in fists.items():
                p[bone] = ch
        if t > UP_LEN - 1.2:
            w = mg.smooth((t - UP_LEN + 1.2) / 1.2)
            rest = self.travel((t - UP_LEN) % TRAVEL_LEN)
            out = fw.mix(p, rest, w, mg.Pose)
            fw.slerp_wings(mg, out, p, rest, w)
            p = out
        return p

    # ------------------------------------------------------------ down in a hurry
    HURRY = [(0.0, 0.0), (1.0, 1.5), (2.5, 3.6), (3.7, 6.0), (4.2, 6.8), (PLUNGE_LANDS, LANDS)]

    def warp(self, t):
        if t >= PLUNGE_LANDS:
            return LANDS + (t - PLUNGE_LANDS)
        keys = self.HURRY
        for (a, x), (b, y) in zip(keys, keys[1:]):
            if t <= b:
                break
        # (a smooth run through them: the wingbeat that checks him no slower than it looks)
        xs, ys = [k[0] for k in keys], [k[1] for k in keys]
        return float(np.interp(t, np.linspace(0, PLUNGE_LANDS, 201),
                               np.convolve(np.pad(np.interp(np.linspace(0, PLUNGE_LANDS, 201), xs, ys), 8, 'reflect', reflect_type='odd'),
                                           np.ones(17) / 17.0, 'valid')))

    def plunge(self, t):
        mg = self.mg
        p = self.down(self.warp(t))
        if t > PLUNGE_LANDS + 0.45:
            w = mg.smooth((t - PLUNGE_LANDS - 0.45) / (PLUNGE_LEN - PLUNGE_LANDS - 0.45))
            rest = mg.idle((t - PLUNGE_LEN) % mg.IDLE_LEN)
            out = fw.mix(p, rest, w, mg.Pose)
            fw.slerp_wings(mg, out, p, rest, w)
            p = out
        return p

    # ------------------------------------------------------------ where he is on his feet, and where he looks
    # How high his chest rides over where his feet would be, in the air (units), and how much of that he's held to
    HIGH = 34.0

    def settle(self, bones, pose, memory, air):
        """air 1: his body held HIGH over the point he's flying by, however he's pitched; 0: his feet on the ground there."""
        mg = self.mg
        if 'by' not in memory:
            by = {b['name']: b for b in bones}
            memory['by'] = by
            memory['feet'] = [b for b in by if b.startswith(('leg_foot_', 'leg_toes_'))]
            memory['stands'] = mg.lowest(by, rp.bone_matrices(bones, mg.idle(0.0)), memory['feet'])     # (as he stands idle)
        by = memory['by']
        pose.setdefault('root', {})['position'] = [0.0, 0.0, 0.0]
        mats = rp.bone_matrices(bones, pose)
        low = mg.lowest(by, mats, memory['feet'])
        x, y, z = by['torso']['pivot']
        body = (mats['torso'] @ np.array([-x, y, z, 1.0]))[:3]
        flying = np.array([0.0, self.HIGH - body[1], -body[2]])
        standing = np.array([0.0, memory['stands'] - low, 0.0])
        pose['root']['position'] = [float(v) for v in standing + (flying - standing) * air]

    def look(self, bones, pose, t, w, want):
        """Each head turned up or down to where it's looking: `want(h)` degrees above the horizontal, as far as his neck lets it."""
        mg = self.mg
        if w <= 0.0:
            return
        for h in mg.HEADS:
            start = mg.snout_elevation(rp.bone_matrices(bones, pose), h)
            aim = start + w * (want(h) - start)
            x0, e0, x1 = 0.0, start, max(-55.0, min(55.0, -(aim - start)))
            for _ in range(4):
                pose.rot('head_' + h, x1 - x0)
                e1 = mg.snout_elevation(rp.bone_matrices(bones, pose), h)
                if abs(e1 - aim) < 0.3 or abs(e1 - e0) < 1e-6:
                    break
                x2 = max(-55.0, min(55.0, x1 + (aim - e1) * (x1 - x0) / (e1 - e0)))
                x0, e0, x1 = x1, e1, x2

    LOOK_DOWN = [(0.0, -8.0), (1.3, -52.0), (3.0, -48.0), (5.0, -36.0), (7.0, -34.0), (LANDS, -30.0), (LANDS + 0.55, -46.0), (LANDS + 1.1, -34.0),
                 (LANDS + 2.2, -6.0), (STANDS - 0.25, 2.0), (STANDS + 0.45, 38.0), (15.0, 36.0), (QUIET, 4.0)]

    def down_look(self, h, t):
        side = self.mg.SIDE[h]
        lag = {'c': 0.0, 'l': 0.18, 'r': 0.32}[h]
        v = fw.curve(self.LOOK_DOWN, t - lag if t > 0.4 else t)
        # (the outer two search about, higher and lower than the one that has his landing in its eye)
        seek = fw.curve([(0.6, 0.0), (1.6, 1.0), (6.4, 1.0), (7.4, 0.0)], t)
        return v + side * 14.0 * seek * math.sin(1.7 * t + 0.6) + (9.0 * abs(side)) * seek - 7.0 * abs(side) * fw.curve(
            [(STANDS, 0.0), (STANDS + 0.6, 1.0), (15.0, 1.0), (QUIET, 0.0)], t)

    def down_scan(self, pose, t):
        """The outer heads turning about as he comes down, looking for something alive."""
        seek = fw.curve([(0.8, 0.0), (1.8, 1.0), (6.4, 1.0), (7.6, 0.0)], t)
        for h, rate, ph in (('l', 1.25, 0.3), ('r', 1.05, 2.1)):
            turn = seek * (self.mg.SIDE[h] * 10.0 + 22.0 * math.sin(rate * t + ph))
            for i in range(4, self.mg.NECK_SEGS):
                pose.rot('neck_%s_%d' % (h, i + 1), 0.0, turn * 0.12, 0.0)
            pose.rot('head_' + h, 0.0, turn * 0.5, 0.0)

    def growl(self, pose, t):
        """His jaws, a little open as he comes out of the clouds, wider as he strikes."""
        for h, lag in (('c', 0.0), ('l', 0.15), ('r', 0.3)):
            j = fw.curve([(1.2, 0.0), (2.2, 9.0), (5.0, 5.0), (LANDS, 6.0), (LANDS + 0.35, 19.0), (LANDS + 1.2, 4.0), (STANDS - 0.6, 0.0)], t - lag)
            if j > 0.01:
                pose.rot('jaw_' + h, j)

    def after_down(self, bones, pose, t, memory):
        self.down_scan(pose, t)
        self.growl(pose, t)
        self.settle(bones, pose, memory, 1.0 - fw.curve([(5.6, 0.0), (LANDS - 0.4, 1.0)], t))
        self.look(bones, pose, t, 1.0 - fw.curve([(QUIET - 0.3, 0.0), (SETTLED - 0.4, 1.0)], t), lambda h: self.down_look(h, t))

    def after_plunge(self, bones, pose, t, memory):
        s = self.warp(t)
        self.down_scan(pose, min(s, LANDS))
        self.growl(pose, s)
        self.settle(bones, pose, memory, 1.0 - fw.curve([(5.6, 0.0), (LANDS - 0.4, 1.0)], s))
        self.look(bones, pose, t, 1.0 - fw.curve([(PLUNGE_LANDS + 0.3, 0.0), (PLUNGE_LEN - 0.4, 1.0)], t), lambda h: self.down_look(h, s))

    LOOK_UP = [(0.0, 0.0), (1.4, 10.0), (2.3, 12.0), (3.6, -4.0), (4.8, 28.0), (6.2, 38.0), (10.2, 36.0), (12.6, -8.0), (UP_LEN, -8.0)]

    def after_up(self, bones, pose, t, memory):
        self.settle(bones, pose, memory, fw.curve([(4.25, 0.0), (6.6, 1.0)], t))
        w = fw.curve([(0.2, 0.0), (1.4, 1.0)], t)
        self.look(bones, pose, t, w, lambda h: fw.curve(self.LOOK_UP, t - 0.12 * abs(self.mg.SIDE[h]) if t < 12.0 else t)
                  + 8.0 * self.mg.SIDE[h] * math.sin(1.3 * t) * (1.0 - fw.curve([(11.0, 0.0), (12.6, 1.0)], t)))

    def after_travel(self, bones, pose, t, memory):
        self.settle(bones, pose, memory, 1.0)
        self.look(bones, pose, t, 1.0, lambda h: -8.0)

    # ------------------------------------------------------------ the clips
    def clips(self):
        """{name: (fn, length, loop)}, {name: what's done to each frame after}, {name: frames a second}."""
        out, post, fast = {}, {}, {}

        def cut(name, fn, after, a, b, fps=None):
            out[name] = (lambda t: fn(a + t), round(b - a, 3), False)
            post[name] = lambda bones, pose, t, memory: after(bones, pose, a + t, memory)
            if fps:
                fast[name] = fps

        out['storm_travel'] = (self.travel, TRAVEL_LEN, True)
        post['storm_travel'] = self.after_travel
        d, ad = self.down, self.after_down
        cut('storm_descent', d, ad, 0.0, 2.5)
        cut('cloud_emergence', d, ad, 2.5, 5.0)
        cut('village_descent', d, ad, 0.0, 5.0)
        cut('landing_prepare', d, ad, 5.0, 6.0)
        cut('landing_brake', d, ad, 6.0, LANDS)
        cut('heavy_landing', d, ad, LANDS, 9.0, 20)
        cut('landing_recovery', d, ad, 9.0, STANDS)
        cut('entrance_roar', d, ad, STANDS, QUIET)
        cut('battle_stance', d, ad, QUIET, SETTLED)
        u, au = self.up, self.after_up
        cut('village_departure', u, au, 0.0, 2.0)
        cut('takeoff_crouch', u, au, 2.0, 4.2)
        cut('powerful_takeoff', u, au, 4.2, 5.5, 20)
        cut('storm_ascent', u, au, 5.5, 10.0)
        cut('enter_clouds', u, au, 10.0, UP_LEN)
        cut('emergency_descent', self.plunge, self.after_plunge, 0.0, PLUNGE_LEN)
        return out, post, fast


# (the bones slerp_wings turns the shortest way; the rest of his wings, his hands, go in a straight line)
WINGS_TURN = ('wing_shoulder', 'wing_upper', 'wing_fore', 'wing_hand', 'wing_finger', 'wing_claw')
