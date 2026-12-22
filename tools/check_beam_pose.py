#!/usr/bin/env python3
"""Checks where the game has Godzilla's beam (GodzillaEntity's and GodzillaMinusZeroEntity's BeamPose) against where his
charge animations draw it: his head's pivot and the beam's near and far ends, right through each beam. Exits 1 if any's
off by more than TOLERANCE blocks (on Minus One's size).

    python3 tools/check_beam_pose.py
"""
import json
import os
import re
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
ASSETS = os.path.join(ROOT, "src/main/resources/assets/godzillaminusone")
JAVA = os.path.join(ROOT, "src/main/java/com/npjt25/godzillaminusone/entity")
BLOCKS = 0.4894             # a model pixel, in blocks (Minus One)
TOLERANCE = (0.6, 0.6, 2.5)  # head, near, far (the far end sways as he strains)
# (model, animation, the seconds his beam's out and his pose settled)
CLIPS = [("godzilla", "charge", [(15.4, 18.9)]),
         ("godzilla_minus_zero", "charge_zero_legacy", [(15.4, 18.9)]),
         ("godzilla_minus_zero", "charge_zero", [(15.4, 19.0), (21.5, 24.8)]),
         ("godzilla_minus_zero", "charge_zero_full", [(15.4, 18.9)])]


def vec(text):
    return np.array([float(x) for x in re.findall(r"-?\d+\.\d+", text)])


def java_poses():
    one = open(os.path.join(JAVA, "GodzillaEntity.java")).read()
    zero = open(os.path.join(JAVA, "GodzillaMinusZeroEntity.java")).read()
    minus_one = [vec(re.search(r"Vec3 %s = new Vec3\(([^)]*)\)" % n, one).group(1)) for n in ("HEAD", "BEAM_NEAR", "BEAM_FAR")]
    crouched = re.search(r"CROUCHED_POSE = new BeamPose\((.*?)\);", zero, re.S).group(1)
    return minus_one, [vec(v) for v in re.findall(r"new Vec3\(([^)]*)\)", crouched)]


def measure(model, clip, t):
    bones, _, _ = rp.load_geo(os.path.join(ASSETS, "geo/entity/%s.geo.json" % model))
    pose = rp.animation_pose(os.path.join(ASSETS, "animations/entity/%s.animation.json" % model), "animation.gojira." + clip, t)
    matrices = rp.bone_matrices(bones, pose)
    by_name = {b["name"]: b for b in bones}
    px, py, pz = by_name["Head"]["pivot"]
    cube = by_name["B"]["cubes"][0]
    (x, y, z), (w, h, d) = cube["origin"], cube["size"]
    points = [("Head", (-px, py, pz)), ("B", (-(x + w / 2), y + h / 2, z + d)), ("B", (-(x + w / 2), y + h / 2, z))]
    out = []
    for bone, p in points:
        q = matrices[bone] @ np.array([*p, 1.0])
        out.append(np.array([q[0], q[1], -q[2]]) * BLOCKS)
    return out


def main():
    minus_one, crouched = java_poses()
    ok = True
    for model, clip, spans in CLIPS:
        wanted = crouched if clip in ("charge_zero", "charge_zero_full") else minus_one
        worst = [0.0, 0.0, 0.0]
        for a, b in spans:
            for t in np.arange(a, b, 0.1):
                for i, (p, w) in enumerate(zip(measure(model, clip, float(t)), wanted)):
                    worst[i] = max(worst[i], float(np.linalg.norm(p - w)))
        good = all(w <= t for w, t in zip(worst, TOLERANCE))
        ok &= good
        print("%-4s %-20s %-20s off by at most: head %.2f, near %.2f, far %.2f" % ("ok" if good else "BAD", model, clip, *worst))
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
