"""Refines the Odo Island Monster's walk, run and two bites, and adds his grab and his start at a searchlight, all from
the add-on's own clips (as they were at BEFORE in this repository's history, so running it again changes nothing):

    python3 tools/make_odo_moves.py && python3 tools/make_odo_roar_stride.py

  * walk, run: each foot planted while it's down (going back under him at one steady pace: WALK_STEP and RUN_STEP blocks
    a step, which OdoIslandMonsterEntity's stride clock goes by) and carried through as it was; his legs worked out from
    his feet. His weight over the foot he's on, his shoulders, arms, claws and tail against his legs.
  * bite (1.2 s): a precise snap; bite2 (1.5 s): a sweep of his head across, an arm with it. Their jaws shut at SHUT and
    SHUT2: OdoPose reads these very clips on the server, so what's drawn is what bites.
  * grab (3.5 s): down, his jaws round someone, up, shaken, thrown.
  * light_reaction (2 s): the beam finds him: whips round to it, rears up roaring, then his head down and at it (his run).
"""
import json
import math
import os
import subprocess
import sys

import numpy as np
from scipy.optimize import least_squares

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ANIM = "src/main/resources/assets/godzillaminusone/animations/entity/odo_island_monster.animation.json"
GEO = os.path.join(ROOT, "src/main/resources/assets/godzillaminusone/geo/entity/odo_island_monster.geo.json")
BEFORE = "339587f56949128b360583c1046c3e63fe55c444"
UNIT = 1.0 / 8.0            # blocks a model unit (drawn at twice its size)
FPS = 20
WALK_STEP, RUN_STEP = 4.4, 7.2
SHUT, SHUT2 = 0.75, 0.80

BONES = rp.load_geo(GEO)[0]
NAMES = [b["name"] for b in BONES]
INDEX = {n: i for i, n in enumerate(NAMES)}
PARENT = [INDEX.get(b.get("parent"), -1) for b in BONES]
PIVOT = np.array([[-b["pivot"][0], b["pivot"][1], b["pivot"][2]] for b in BONES], float)
REST = np.array([b.get("rotation") or [0, 0, 0] for b in BONES], float)
# (his right leg and his left: thigh, shin, ankle, foot, the ball of the foot, its toes)
LEGS = {"r": ("bone7", "bone8", "bone9", "bone13", (17.2, -4.0, -22.0), ("bone14", "bone16", "bone18", "bone20")),
        "l": ("bone23", "bone24", "bone25", "bone26", (-17.2, -4.0, -22.0), ("bone27", "bone29", "bone31", "bone33"))}
TAIL = ("bone56", "bone44", "bone45", "bone46", "bone47", "bone48", "bone93")


def smooth(t, a, b):
    x = min(1.0, max(0.0, (t - a) / (b - a)))
    return x * x * (3.0 - 2.0 * x)


def keyed(t, *keys):
    """Through (time, value) keys, at rest at each."""
    if t <= keys[0][0]:
        return keys[0][1]
    for (t0, v0), (t1, v1) in zip(keys, keys[1:]):
        if t <= t1:
            return v0 + (v1 - v0) * smooth(t, t0, t1)
    return keys[-1][1]


class Pose:
    def __init__(self, clip=None, t=0.0):
        self.turn = np.zeros((len(NAMES), 3))
        self.move = np.zeros((len(NAMES), 3))
        for bone, ch in (clip or {}).get("bones", {}).items():
            if "rotation" in ch:
                self.turn[INDEX[bone]] = rp._sample(ch["rotation"], t)
            if "position" in ch:
                self.move[INDEX[bone]] = rp._sample(ch["position"], t)

    def matrix(self, bone):
        chain, i = [], INDEX[bone] if isinstance(bone, str) else bone
        while i >= 0:
            chain.append(i)
            i = PARENT[i]
        M = np.eye(4)
        for i in reversed(chain):
            a = REST[i] + self.turn[i]
            M = M @ rp.affine(t=np.array([-self.move[i][0], self.move[i][1], self.move[i][2]]) + PIVOT[i]) \
                @ rp.affine(R=rp.rot_matrix(*np.radians([-a[0], -a[1], a[2]]))) @ rp.affine(t=-PIVOT[i])
        return M

    def at(self, bone, p):
        """Blocks to his right, up, ahead."""
        v = self.matrix(bone) @ np.array([*p, 1.0])
        return np.array([v[0], v[1], -v[2]]) * UNIT

    def swing(self, bone, down=0.0, right=0.0, roll=0.0):
        """Turned about its own joint as the world has it: nose down, round to his right, right side down (degrees)."""
        i = INDEX[bone]
        up = self.matrix(PARENT[i])[:3, :3] if PARENT[i] >= 0 else np.eye(3)
        a = REST[i] + self.turn[i]
        W = rp.rot_matrix(0, math.radians(-right), 0) @ rp.rot_matrix(math.radians(-down), 0, 0) @ rp.rot_matrix(0, 0, math.radians(-roll))
        R = up.T @ W @ up @ rp.rot_matrix(*np.radians([-a[0], -a[1], a[2]]))
        y = math.asin(max(-1.0, min(1.0, -R[2, 0])))
        angles = np.degrees([-math.atan2(R[2, 1], R[2, 2]), -y, math.atan2(R[1, 0], R[0, 0])]) - REST[i]
        self.turn[i] += (angles - self.turn[i] + 180.0) % 360.0 - 180.0


def bake(length, pose_at, loop=False, sounds=None, but=()):
    n = int(round(length * FPS))
    step = length / n
    poses = [pose_at(i * step) for i in range(n + 1)]
    if loop:
        poses[-1] = poses[0]
    bones = {}
    for i, name in enumerate(NAMES):
        if name in but:
            continue
        ch = {}
        for key, vals in (("rotation", [p.turn[i] for p in poses]), ("position", [p.move[i] for p in poses])):
            if np.abs(vals).max() > 1e-3:
                ch[key] = {"%.4f" % (k * step): [round(float(x), 3) + 0.0 for x in v] for k, v in enumerate(vals)}
        if ch:
            bones[name] = ch
    clip = {"loop": loop, "animation_length": round(length, 4), "bones": bones}
    if sounds:
        clip["sound_effects"] = {"%.4f" % t: {"effect": e} for t, e in sounds}
    return clip


def below(*roots):
    out = set(roots)
    for i, n in enumerate(NAMES):
        if PARENT[i] >= 0 and NAMES[PARENT[i]] in out:
            out.add(n)
    return out


# ---------------------------------------------------------------- on his feet
def plant(p, side, phase, step, duty, middle, lift):
    """A leg of {p}'s put where its foot goes at {phase} (0: just down) of a stride of two steps."""
    thigh, shin, ankle, foot, ball, toes = LEGS[side]
    rest = Pose().at(foot, ball)
    flat = Pose().matrix(foot)[:3, :3]
    front, back = middle + step * duty, middle - step * duty
    if phase < duty:
        s = phase / duty
        ahead, up, heel = front + (back - front) * s, rest[1], 30.0 * smooth(s, 0.62, 1.0)
    else:
        s = (phase - duty) / (1.0 - duty)
        slope = -2.0 * step * (1.0 - duty)                    # (as fast back as the ground at either end: no scuffing)
        ahead = ((2 * s ** 3 - 3 * s * s + 1) * back + (s ** 3 - 2 * s * s + s) * slope
                 + (3 * s * s - 2 * s ** 3) * front + (s ** 3 - s * s) * slope)
        up, heel = rest[1] + lift * math.sin(math.pi * s) ** 1.3, 30.0 * (1.0 - smooth(s, 0.0, 0.8))
    want = rp.rot_matrix(math.radians(-heel), 0, 0) @ flat
    ids = [INDEX[b] for b in (thigh, shin, ankle, foot)]
    hip = INDEX[thigh]
    first = np.r_[p.turn[ids, 0], p.turn[hip, 2]]
    # (his hip's roll dear: with his leg near straight a hair's breadth sideways would take a great deal of it, and flip it over)
    dear = np.array([0.02, 0.02, 0.02, 0.02, 0.3])

    def off(x):
        p.turn[ids, 0], p.turn[hip, 2] = x[:4], x[4]
        at = p.at(foot, ball)
        R = p.matrix(foot)[:3, :3] @ want.T
        return np.r_[(at[2] - ahead) * 40.0, (at[1] - up) * 40.0, (at[0] - rest[0]) * 20.0, math.degrees(math.atan2(R[2, 1], R[2, 2])) * 0.8, (x - first) * dear]

    off(least_squares(off, first, method="lm").x)
    for toe in toes:
        p.turn[INDEX[toe], 0] = p.turn[INDEX[toe], 0] * (0.0 if phase < duty else 1.0) - heel


def walk_pose(old, t):
    stride, u = 2.0, (t % 2.0) / 2.0
    p = Pose(old, t % 4.0)
    a = 2.0 * math.pi * u
    on_right = math.sin(a)                  # (his right foot's down for the first half of it)
    p.move[INDEX["bone"]] = [-1.6 * on_right, 1.1 - 1.1 * math.cos(2.0 * a), 0.0]
    p.turn[INDEX["bone"]] *= 0.5
    breath = math.sin(math.pi * t / 2.0)
    p.swing("bone2", 2.0 + 0.8 * breath, 2.6 * math.cos(a), 1.6 * on_right)
    p.swing("bone4", 0.6 * breath, 2.0 * math.cos(a - 0.4), 1.2 * on_right)
    p.swing("bone10", 0.8 * math.cos(2.0 * a), -2.2 * math.cos(a - 0.5), -1.4 * on_right)
    p.swing("bone11", 0.0, -1.4 * math.cos(a - 0.6), -0.8 * on_right)
    p.swing("bone12", -1.4 - 0.8 * math.cos(2.0 * a), -1.0 * math.cos(a - 0.6), -0.6 * on_right)
    arms(p, a, 5.0, 4.0)
    for i, joint in enumerate(TAIL):
        p.swing(joint, 0.0, (1.0 + 0.25 * i) * math.cos(a - 0.5 - 0.55 * i), 0.0)
    plant(p, "r", u, WALK_STEP, 0.56, -1.2, 1.0)
    plant(p, "l", (u + 0.5) % 1.0, WALK_STEP, 0.56, -1.2, 1.0)
    return p


def run_pose(old, t, length):
    u = (t % length) / length
    p = Pose(old, t % length)
    a = 2.0 * math.pi * u
    on_right = math.sin(a)
    p.move[INDEX["bone"]] = [-1.2 * on_right, -1.5 - 2.2 * math.cos(2.0 * a - 0.5), 0.0]
    p.turn[INDEX["bone"]] *= 0.5
    p.swing("bone", 3.0, 0.0, 0.0)          # (leaning into it, his neck out ahead and low, his eyes on where he's going)
    p.swing("bone2", 5.0 + 1.2 * math.cos(2.0 * a), 4.0 * math.cos(a), 2.2 * on_right)
    p.swing("bone4", 3.0, 3.0 * math.cos(a - 0.4), 1.5 * on_right)
    p.swing("bone10", 9.0 - 1.5 * math.cos(2.0 * a - 0.6), -3.4 * math.cos(a - 0.4), -1.8 * on_right)
    p.swing("bone11", 6.0, -2.2 * math.cos(a - 0.5), -1.2 * on_right)
    p.swing("bone12", -20.0 + 1.2 * math.cos(2.0 * a - 0.6), -1.4 * math.cos(a - 0.6), -0.7 * on_right)
    arms(p, a, 8.0, 6.0, 7.0)
    p.swing("bone56", -7.0, 0.0, 0.0)       # (his tail up, against his head)
    p.swing("bone44", -5.0, 0.0, 0.0)
    for i, joint in enumerate(TAIL):
        p.swing(joint, 0.9 * math.cos(2.0 * a - 0.5 * i), (1.2 + 0.35 * i) * math.cos(a - 0.4 - 0.5 * i), 0.0)
    plant(p, "r", u, RUN_STEP, 0.44, -1.2, 1.3)
    plant(p, "l", (u + 0.5) % 1.0, RUN_STEP, 0.44, -1.2, 1.3)
    return p


def arms(p, a, swing, claws, tucked=0.0):
    for side, shoulder, elbow, fingers in ((1.0, "bone52", "bone53", ("bone58", "bone60", "bone35", "bone62")),
                                           (-1.0, "bone37", "bone38", ("bone40", "bone42", "bone50", "bone57"))):
        k = side * math.cos(a)                # (against the leg on its own side)
        p.swing(shoulder, -swing * k - tucked, -side * tucked * 0.6, 0.0)
        p.swing(elbow, 0.5 * swing * math.cos(a - 0.5) * side - tucked * 0.8, 0.0, 0.0)
        for f in fingers:
            p.turn[INDEX[f], 0] += claws * (0.5 + 0.5 * math.sin(a - 0.8)) * 0.8


# ---------------------------------------------------------------- his jaws
def bite_pose(old, t):
    """The add-on's lunge, wound up longer, down faster, its jaws shut at the bottom of it, and gathered in again."""
    w = keyed_line(t, (0.0, 0.0), (0.20, 0.10), (0.40, 0.30), (0.65, 0.54), (SHUT, 0.60), (0.88, 0.70), (1.2, 1.0))
    p = Pose(old, w)
    p.turn[INDEX["bone5"]] = [keyed(t, (0.0, 0.0), (0.18, 6.0), (0.44, 74.0), (0.58, 78.0), (SHUT, -3.0), (0.86, -3.0), (1.2, 0.0)), 0.0, 0.0]
    back = keyed(t, (0.0, 0.0), (0.24, 1.0), (0.5, 0.0))
    thrust = keyed(t, (0.40, 0.0), (0.70, 1.0), (0.84, 0.7), (1.15, 0.0))
    p.swing("bone10", -5.0 * back, 0.0, 0.0)
    p.swing("bone11", 7.0 * back - 9.0 * thrust, 0.0, 0.0)          # (its neck drawn in like a bow, then straight)
    p.swing("bone12", 3.0 * thrust, 0.0, 0.0)
    tense(p, back, thrust)
    settle(p, t, SHUT, 1.2)
    return p


def sweep_pose(old, t):
    """...across, from his left to his right, his left arm with it."""
    w = keyed_line(t, (0.0, 0.0), (0.24, 0.12), (0.46, 0.32), (0.68, 0.52), (SHUT2, 0.60), (0.98, 0.72), (1.5, 1.0))
    p = Pose(old, w)
    p.turn[INDEX["bone5"]] = [keyed(t, (0.0, 0.0), (0.2, 6.0), (0.48, 72.0), (0.64, 78.0), (SHUT2, -3.0), (0.95, -3.0), (1.5, 0.0)), 0.0, 0.0]
    across = keyed(t, (0.0, 0.0), (0.42, -1.3), (0.94, 1.5), (1.5, 0.0))
    back = keyed(t, (0.0, 0.0), (0.28, 1.0), (0.55, 0.0))
    thrust = keyed(t, (0.46, 0.0), (0.74, 1.0), (0.95, 0.7), (1.4, 0.0))
    p.move[INDEX["bone"]][0] -= 3.0 * across        # (his weight from one leg to the other)
    p.swing("bone2", 0.0, 13.0 * across, 5.0 * across)
    p.swing("bone4", 0.0, 9.0 * across, 3.0 * across)
    p.swing("bone10", -4.0 * back, 8.0 * across, 0.0)
    p.swing("bone11", 6.0 * back - 8.0 * thrust, 7.0 * across, 0.0)
    p.swing("bone12", 3.0 * thrust, 6.0 * across, 9.0 * across)
    tense(p, back, thrust * 0.4)
    # his left arm drawn back and out, then raked in across in front of him
    drawn = keyed(t, (0.10, 0.0), (0.44, 1.0), (0.66, 0.0))
    raked = keyed(t, (0.46, 0.0), (0.78, 1.0), (0.98, 0.9), (1.4, 0.0))
    p.swing("bone37", 26.0 * drawn - 34.0 * raked, -30.0 * drawn + 34.0 * raked, 0.0)
    p.swing("bone38", -18.0 * drawn - 30.0 * raked, -14.0 * drawn + 16.0 * raked, 0.0)
    for f in ("bone40", "bone42", "bone50", "bone57"):
        p.turn[INDEX[f], 0] += -14.0 * drawn + 18.0 * raked
    settle(p, t, SHUT2, 1.5)
    return p


def keyed_line(t, *keys):
    """Straight between keys, its corners rounded."""
    ts, vs = zip(*keys)
    return float(np.mean([np.interp(t + d, ts, vs) for d in np.linspace(-0.04, 0.04, 9)])) if keys[0][0] < t < keys[-1][0] else float(np.interp(t, ts, vs))


def tense(p, back, thrust):
    for side, shoulder, elbow in ((1.0, "bone52", "bone53"), (-1.0, "bone37", "bone38")):
        p.swing(shoulder, -8.0 * back + 12.0 * thrust, side * (4.0 * back), side * -5.0 * back)
        p.swing(elbow, -10.0 * back, 0.0, 0.0)


def settle(p, t, shut, length):
    """The jolt of his jaws shutting going up his neck and back along his tail, and dying away."""
    s = t - shut
    if s <= 0.0 or t >= length:
        return
    k = math.sin(min(1.0, s / 0.1) * math.pi / 2.0) * math.exp(-s / 0.14) * (1.0 - smooth(t, length - 0.15, length))
    p.swing("bone12", -5.0 * k * math.cos(s * 22.0), 0.0, 0.0)
    p.swing("bone10", 3.0 * k * math.cos(s * 22.0 - 0.8), 0.0, 0.0)
    for i, joint in enumerate(TAIL[1:]):
        late = max(0.0, s - 0.04 * i)
        p.swing(joint, 3.0 * math.exp(-late / 0.18) * math.sin(late * 16.0) * (1.0 - smooth(t, length - 0.15, length)), 0.0, 0.0)


def grab_pose(old, t):
    """Down (0.35 to 0.75), shut (by 1.0) round whoever's there, up (1.6), shaken (2.3), swung and let go (2.6), and himself again."""
    w = keyed(t, (0.0, 0.0), (0.35, 0.26), (0.75, 0.57), (1.0, 0.60), (1.6, 0.86), (3.5, 1.0))
    p = Pose(old, w)
    shut = keyed(t, (0.0, 0.0), (0.35, 40.0), (0.62, 66.0), (0.92, 17.0), (2.42, 17.0), (2.60, 58.0), (2.95, 20.0), (3.5, 0.0))
    p.turn[INDEX["bone5"]] = [shut, 0.0, 0.0]          # (not quite shut: there's someone in them)
    up = keyed(t, (1.0, 0.0), (1.6, 1.0), (2.3, 1.0), (2.45, 1.15), (2.68, 0.35), (3.4, 0.0))
    p.swing("bone2", -9.0 * up, 0.0, 0.0)
    p.swing("bone4", -6.0 * up, 0.0, 0.0)
    p.swing("bone10", -12.0 * up, 0.0, 0.0)
    p.swing("bone11", -4.0 * up, 0.0, 0.0)
    p.swing("bone12", 16.0 * up, 0.0, 0.0)
    shake = smooth(t, 1.6, 1.72) * (1.0 - smooth(t, 2.2, 2.36)) * math.sin((t - 1.6) * 2.0 * math.pi / 0.28)
    late = smooth(t, 1.66, 1.78) * (1.0 - smooth(t, 2.26, 2.42)) * math.sin((t - 1.66) * 2.0 * math.pi / 0.28)
    # drawn back to one side, then round and out ahead
    fling = keyed(t, (2.2, 0.0), (2.42, -1.0), (2.68, 0.75), (3.3, 0.0))
    p.swing("bone2", 0.0, 3.0 * late + 13.0 * fling, 4.0 * fling)
    p.swing("bone4", 0.0, 4.0 * late + 9.0 * fling, 0.0)
    p.swing("bone10", 0.0, 7.0 * shake + 9.0 * fling, 0.0)
    p.swing("bone11", 0.0, 8.0 * shake + 7.0 * fling, 0.0)
    p.swing("bone12", 0.0, 10.0 * shake + 7.0 * fling, 8.0 * shake)
    tense(p, smooth(t, 0.0, 0.3) * (1.0 - smooth(t, 2.7, 3.3)), 0.0)
    for i, joint in enumerate(TAIL):
        p.swing(joint, 0.0, -(1.4 + 0.5 * i) * late - 3.0 * fling, 0.0)
    return p


def startled_pose(old_angry, stride, run, t):
    """The beam finds him: his head whips up and round to it, his jaws flung wide by half a second; reared right up over it,
    his arms out, roaring, his head shaking (to 1.55); then his head and his chest dropped low and forward, on into his run."""
    p = Pose(old_angry, t)
    roar = Pose(stride, 0.6 + 0.5 * t)
    k = smooth(t, 0.05, 0.42)
    p.turn += (roar.turn - p.turn) * k
    p.move += (roar.move - p.move) * k
    p.turn[INDEX["bone12"]][2] = 0.0
    p.turn[INDEX["bone5"]] = [keyed(t, (0.0, 6.0), (0.12, 14.0), (0.42, 74.0), (1.55, 70.0), (2.0, 26.0)), 0.0, 0.0]
    up = keyed(t, (0.08, 0.0), (0.5, 1.0), (1.45, 0.85), (1.75, 0.0))
    whip = keyed(t, (0.0, 0.0), (0.14, 1.0), (0.42, 0.0))
    p.swing("bone2", -25.0 * up + 5.0 * whip, 7.0 * whip, 0.0)
    p.swing("bone4", -7.0 * up, 5.0 * whip, 0.0)
    p.swing("bone10", -9.0 * up + 8.0 * whip, 12.0 * whip, 0.0)
    p.swing("bone11", -7.0 * up + 6.0 * whip, 12.0 * whip, 0.0)
    shake = up * math.sin(t * 34.0)
    p.swing("bone12", 22.0 * up, 14.0 * whip + 2.2 * shake, 8.0 * whip + 3.0 * math.sin(t * 27.0) * up)
    for side, shoulder, elbow in ((1.0, "bone52", "bone53"), (-1.0, "bone37", "bone38")):
        p.swing(shoulder, -18.0 * up, side * 14.0 * up, side * -20.0 * up)
        p.swing(elbow, -10.0 * up, 0.0, 0.0)
    for i, joint in enumerate(TAIL):
        p.swing(joint, -3.5 * up, -(5.0 + 1.0 * i) * whip + (1.5 + 0.5 * i) * math.sin(t * 5.0 - 0.6 * i) * up, 0.0)
    k = smooth(t, 1.5, 2.0)
    then = Pose(run, 0.0)
    p.turn += (then.turn - p.turn) * k
    p.move += (then.move - p.move) * k
    low = keyed(t, (1.45, 0.0), (1.8, 1.0), (2.0, 0.6))
    p.swing("bone2", 9.0 * low, 0.0, 0.0)
    p.swing("bone10", 10.0 * low, 0.0, 0.0)
    return p


def main():
    clips = json.loads(subprocess.check_output(["git", "show", BEFORE + ":" + ANIM], cwd=ROOT))["animations"]
    old = {n: clips["animation.odo." + n] for n in ("walk", "run", "bite", "bite2", "idle_angry", "roar_stride")}
    path = os.path.join(ROOT, ANIM)
    data = json.load(open(path))
    out = data["animations"]
    run = float(old["run"]["animation_length"])
    legs = below("bone7", "bone23")
    out["animation.odo.walk"] = bake(4.0, lambda t: walk_pose(old["walk"], t), True, [(1.0, "odo.step"), (1.9583, "odo.step"),
                                                                                       (3.0, "odo.step"), (3.9583, "odo.step")])
    out["animation.odo.run"] = bake(run, lambda t: run_pose(old["run"], t, run), True, [(run / 2.0, "odo.step"), (1.2239, "odo.step")])
    out["animation.odo.bite"] = bake(1.2, lambda t: bite_pose(old["bite"], t), sounds=[(SHUT, "odo.bite")])
    out["animation.odo.bite2"] = bake(1.5, lambda t: sweep_pose(old["bite2"], t), sounds=[(SHUT2, "odo.bite")])
    out["animation.odo.grab"] = bake(3.5, lambda t: grab_pose(old["bite"], t), sounds=[(0.9, "odo.bite")])
    out["animation.odo.light_reaction"] = bake(2.0, lambda t: startled_pose(old["idle_angry"], old["roar_stride"], out["animation.odo.run"], t), but=legs)
    for name in ("walk", "run"):            # (a leg flipped over from one frame to the next: his solver's gone wrong)
        for bone in LEGS["r"][:4] + LEGS["l"][:4]:
            turns = np.array(list(out["animation.odo." + name]["bones"][bone]["rotation"].values()))
            assert np.abs(np.diff(turns, axis=0)).max() < 15.0, (name, bone)
    with open(path, "w") as f:
        json.dump(data, f, indent=1)
    print("wrote", path)


if __name__ == "__main__":
    main()
