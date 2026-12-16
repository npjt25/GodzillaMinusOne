"""Adds animation.odo.roar_stride to the Odo Island Monster's animations: his roar (animation.odo.roar) from
{@code CUT} seconds in (its wind-up left out: his jaws open at once), with his legs walking (animation.odo.walk's leg
bones, its 4 s cycle carried on to the roar's end), for the searchlight jumpscare (caught in the beam, he roars and
strides at the light at once). Run after tools/make_odo_model.py (which writes the rest):

    python3 tools/make_odo_roar_stride.py

Only the two leg chains are taken from the walk (each leg's thigh down to its toes: bone7-bone21 and
bone23-bone34, by the model's hierarchy); everything else, its sounds included, is the roar's.
"""
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PATH = os.path.join(ROOT, "src", "main", "resources", "assets", "godzillaminusone", "animations", "entity",
                    "odo_island_monster.animation.json")
GEO = os.path.join(ROOT, "src", "main", "resources", "assets", "godzillaminusone", "geo", "entity",
                   "odo_island_monster.geo.json")
LEG_ROOTS = ("bone7", "bone23")
CUT = 1.2  # (seconds of the roar's wind-up left out: its jaws are opening by then)


def leg_bones():
    bones = json.load(open(GEO))["minecraft:geometry"][0]["bones"]
    kids = {}
    for b in bones:
        kids.setdefault(b.get("parent"), []).append(b["name"])
    out = set()
    stack = list(LEG_ROOTS)
    while stack:
        n = stack.pop()
        out.add(n)
        stack.extend(kids.get(n, []))
    return out


def looped(channel, cycle, length):
    """A channel of the walk carried on, cycle after cycle, to {@code length} seconds."""
    if not isinstance(channel, dict):
        return channel
    out = {}
    keys = sorted(channel.items(), key=lambda kv: float(kv[0]))
    start = 0.0
    while start < length + 1e-6:
        for t, v in keys:
            at = start + float(t)
            if float(t) >= cycle - 1e-6 and start + cycle < length + 1e-6:
                continue  # (the cycle's last key is the next one's first)
            if at <= length + 1e-6:
                out["%.4f" % at] = v
        start += cycle
    return out


def cut(channel):
    """A channel of the roar from CUT on, its times moved back by CUT (its pose at CUT kept as its first key)."""
    if not isinstance(channel, dict):
        return channel
    keys = sorted(channel.items(), key=lambda kv: float(kv[0]))
    out = {}
    before = None
    for t, v in keys:
        if float(t) < CUT - 1e-6:
            before = v
            continue
        out["%.4f" % (float(t) - CUT)] = v
    if "0.0000" not in out and before is not None:
        out["0.0000"] = before
    return dict(sorted(out.items(), key=lambda kv: float(kv[0])))


def main():
    data = json.load(open(PATH))
    anims = data["animations"]
    roar = anims["animation.odo.roar"]
    walk = anims["animation.odo.walk"]
    length = float(roar["animation_length"]) - CUT
    cycle = float(walk["animation_length"])
    legs = leg_bones()
    bones = {}
    for name, channels in roar["bones"].items():
        if name not in legs:
            bones[name] = {k: cut(v) for k, v in channels.items()}
    for name, channels in walk["bones"].items():
        if name in legs:
            bones[name] = {k: looped(v, cycle, length) for k, v in channels.items()}
    clip = {k: v for k, v in roar.items() if k not in ("bones", "sound_effects", "particle_effects", "animation_length")}
    clip["animation_length"] = round(length, 4)
    for key in ("sound_effects", "particle_effects"):
        if key in roar:
            clip[key] = cut(roar[key])
    clip["bones"] = bones
    anims["animation.odo.roar_stride"] = clip
    with open(PATH, "w") as f:
        json.dump(data, f, indent=1)
    print("animation.odo.roar_stride: %.2f s, %d bones (%d legs walking)" % (length, len(bones), len(legs & set(walk["bones"]))))


if __name__ == "__main__":
    main()
