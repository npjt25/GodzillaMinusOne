#!/usr/bin/env python3
"""Synthesises the sounds of Godzilla Minus Zero's chase after an Emily (entity/EmilyChaseController.java plays each on the
tick its clip has it happen) as mono Ogg Vorbis, assets/godzillaminusone/sounds/emily_chase_*.ogg. Water and what's in it
only: there's no roar in the chase.

  * rumble   - 3.4 s: something enormous going by under the water, more felt than heard
  * surface  - 3.0 s: the water parting as his dorsal fins come up through it, one after another
  * breach   - 4.2 s: him coming up out of the sea: a deep burst, the roar of it going up, the first of it coming down
  * cascade  - 3.6 s: the water running off him in sheets
  * chest    - 4.2 s: his chest coming down on the sea: the boom, the slap, the wall of water falling back
  * swim     - 2.2 s: one drive of his tail: the rush of his bow wave, the churn behind (played over and over, each over the
               end of the last)
  * lunge    - 1.6 s: his head and neck going up out of the water, fast
  * snap     - 1.3 s: his jaws shutting on nothing: teeth on teeth, and what that does to the air
  * recovery - 3.4 s: his head and shoulders falling back in

    python3 tools/make_emily_chase_sounds.py [name ...]

Needs numpy and ffmpeg (as tools/make_sounds.py).
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_sounds import RATE, band, shaped_noise, smooth, write_ogg  # noqa: E402


def clock(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def wash(rng, seconds, centre, width=1.0, bright=0.0):
    """Moving water: noise about centre(t) Hz (and a share of it bright: droplets), at most 1."""
    n = shaped_noise(seconds, lambda t, f: band(f, centre(t), width) + bright * band(f, 5200, 0.5), rng)
    t = clock(seconds)
    n = np.pad(n, (0, max(0, len(t) - len(n))))[:len(t)]
    return n / np.max(np.abs(n))


def boom(t, at, low, high, fall, die):
    """A drum of a thing: from high Hz down to low, {fall} fast, dying away {die} fast."""
    q = np.clip(t - at, 0, None)
    f = low + (high - low) * np.exp(-q * fall)
    return np.sin(2 * np.pi * np.cumsum(f * (t >= at)) / RATE) * np.exp(-q * die) * smooth(q / 0.012) * (t >= at)


def bubbles(rng, t, rate, start, stop, low=180.0, high=900.0):
    """Air coming up: short chirps, rising."""
    out = np.zeros_like(t)
    for at in rng.uniform(start, stop, int(rate * (stop - start))):
        i = int(at * RATE)
        f0 = np.exp(rng.uniform(np.log(low), np.log(high)))
        n = int(RATE * min(0.12, 14.0 / f0))
        if i + n >= len(t):
            continue
        q = np.arange(n) / RATE
        out[i:i + n] += np.sin(2 * np.pi * f0 * (q + 1.6 * q * q)) * np.hanning(n) * rng.uniform(0.2, 1.0)
    return out / max(1e-6, np.max(np.abs(out)))


def end(t, last=0.4):
    return 1 - smooth((t - (t[-1] - last)) / last)


def rumble(rng):
    t = clock(3.4)
    low = wash(rng, 3.4, lambda q: 46, 0.45)
    swell = np.sin(np.pi * np.clip(t / 3.4, 0, 1)) ** 1.4
    tone = np.sin(2 * np.pi * 34 * t) + 0.5 * np.sin(2 * np.pi * 51.5 * t + 1)
    return swell * (low + 0.35 * tone * (0.7 + 0.3 * np.sin(2 * np.pi * 1.3 * t)) + 0.10 * bubbles(rng, t, 30, 0.4, 3.0, 120, 420))


def surface(rng):
    t = clock(3.0)
    env = smooth(t / 0.5) * (1 - smooth((t - 1.5) / 1.5))
    cut = wash(rng, 3.0, lambda q: 700 + 500 * q, 0.8, 0.5)
    fins = sum(np.exp(-((t - a) / 0.13) ** 2) * g for a, g in ((0.35, 0.7), (0.75, 1.0), (1.15, 0.9), (1.7, 0.6)))
    low = wash(rng, 3.0, lambda q: 70, 0.5)
    return cut * (0.35 * env + 0.6 * fins) + 0.55 * low * env + 0.18 * bubbles(rng, t, 60, 0.0, 2.2) * env


def breach(rng):
    t = clock(4.2)
    up = wash(rng, 4.2, lambda q: 260 + 900 * np.exp(-((q - 0.9) / 0.7) ** 2), 1.0, 0.3)
    down = wash(rng, 4.2, lambda q: 900, 1.1, 0.8)
    a = smooth(t / 0.10) * np.exp(-np.clip(t - 0.9, 0, None) * 1.5)
    b = smooth((t - 1.0) / 0.7) * np.exp(-np.clip(t - 1.9, 0, None) * 1.1)
    low = boom(t, 0.02, 27, 74, 3.0, 1.5) + 0.6 * boom(t, 0.45, 32, 60, 4.0, 2.2)
    return (0.85 * up * a + 0.45 * down * b + 0.95 * low) * end(t, 0.8)


def cascade(rng):
    t = clock(3.6)
    sheet = wash(rng, 3.6, lambda q: 1500 - 220 * q, 0.9, 0.9)
    env = smooth(t / 0.35) * np.exp(-np.clip(t - 0.8, 0, None) * 0.75)
    ripple = 0.75 + 0.25 * np.sin(2 * np.pi * 6.2 * t + 2 * np.sin(2 * np.pi * 0.9 * t))
    patter = np.zeros_like(t)
    for at in rng.uniform(0.2, 3.2, 260):
        i, n = int(at * RATE), int(RATE * 0.012)
        patter[i:i + n] += rng.standard_normal(n) * np.exp(-np.arange(n) / (n / 5)) * rng.uniform(0.2, 1.0)
    patter /= np.max(np.abs(patter))
    return (sheet * env * ripple + 0.35 * patter * env + 0.25 * wash(rng, 3.6, lambda q: 220, 0.7) * env) * end(t, 0.6)


def chest(rng):
    t = clock(4.2)
    low = boom(t, 0.0, 24, 92, 5.0, 1.7) + 0.5 * boom(t, 0.14, 38, 70, 4.0, 2.6)
    slap = wash(rng, 4.2, lambda q: 520 + 1400 * np.exp(-q * 5), 1.2, 0.4) * smooth(t / 0.008) * np.exp(-t * 3.4)
    wall = wash(rng, 4.2, lambda q: 820, 1.0, 0.8) * smooth((t - 0.45) / 0.6) * np.exp(-np.clip(t - 1.2, 0, None) * 1.15)
    return (1.1 * low + 0.8 * slap + 0.62 * wall) * end(t, 0.8)


def swim(rng):
    t = clock(2.2)
    env = np.sin(np.pi * np.clip(t / 2.2, 0, 1)) ** 0.9
    beat = np.exp(-((t - 0.95) / 0.42) ** 2)
    rush = wash(rng, 2.2, lambda q: 480 + 520 * np.exp(-((q - 0.95) / 0.5) ** 2), 1.0, 0.5)
    low = wash(rng, 2.2, lambda q: 66, 0.5)
    return env * (rush * (0.4 + 0.6 * beat) + 0.75 * low * (0.5 + 0.5 * beat)) + 0.10 * env * bubbles(rng, t, 70, 0.1, 2.0)


def lunge(rng):
    t = clock(1.6)
    rush = wash(rng, 1.6, lambda q: 300 + 1500 * smooth(q / 0.7), 0.9, 0.5)
    env = smooth(t / 0.25) * (1 - smooth((t - 0.75) / 0.8))
    return (rush * env + 0.7 * boom(t, 0.05, 36, 60, 3.0, 2.4)) * end(t, 0.3)


def snap(rng):
    t = clock(1.3)
    out = np.zeros_like(t)
    for at, g in ((0.0, 1.0), (0.021, 0.7), (0.047, 0.45)):
        q = np.clip(t - at, 0, None)
        on = t >= at
        for f, a, d in ((410, 1.0, 34), (735, 0.7, 46), (1240, 0.6, 60), (2150, 0.45, 80), (3600, 0.25, 110)):
            out += g * a * np.sin(2 * np.pi * f * q) * np.exp(-q * d) * on
    crack = wash(rng, 1.3, lambda q: 1900, 1.2) * np.exp(-t * 26)
    air = wash(rng, 1.3, lambda q: 240, 0.8) * smooth(t / 0.03) * np.exp(-t * 5.5)
    return (0.5 * out + 0.9 * crack + 0.5 * air + 0.9 * boom(t, 0.0, 44, 120, 14.0, 7.0)) * end(t, 0.3)


def recovery(rng):
    t = clock(3.4)
    low = boom(t, 0.05, 28, 78, 4.0, 2.0)
    fall = wash(rng, 3.4, lambda q: 420 + 900 * np.exp(-q * 2), 1.1, 0.5) * smooth(t / 0.05) * np.exp(-t * 1.6)
    back = wash(rng, 3.4, lambda q: 900, 1.0, 0.8) * smooth((t - 0.4) / 0.5) * np.exp(-np.clip(t - 1.0, 0, None) * 1.4)
    return (0.9 * low + 0.8 * fall + 0.45 * back + 0.14 * bubbles(rng, t, 90, 0.8, 3.0) * smooth((t - 0.8) / 0.5)) * end(t, 0.8)


SOUNDS = {"rumble": rumble, "surface": surface, "breach": breach, "cascade": cascade, "chest": chest, "swim": swim, "lunge": lunge,
          "snap": snap, "recovery": recovery}


def main():
    wanted = set(sys.argv[1:])
    if wanted - set(SOUNDS):
        sys.exit(__doc__)
    for i, (name, make) in enumerate(SOUNDS.items()):
        if not wanted or name in wanted:
            write_ogg(make(np.random.default_rng(3300 + i)), "emily_chase_" + name)


if __name__ == "__main__":
    main()
