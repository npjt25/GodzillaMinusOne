"""Makes what the owner's Emily V2 model came without: her sounds and her propellers' blur.

    python3 tools/make_emily_assets.py [name ...]     (only those sounds, e.g. idle; "blur" for the texture; all without)

The model, its texture and its clip (emily.geo.json, emily.png, emily.animation.json) are the owner's, byte for byte: not
made or touched here.

The sounds are synthesised (no recording of anything): four 14-cylinder radials, each running a hair apart from the
others so they beat together, as four real ones do. To use recordings instead, put mono .ogg files of the same names over
them in assets/godzillaminusone/sounds:

  * emily_engine_start.ogg - 5 s: starters whine, the engines cough, catch one after another and settle
  * emily_idle.ogg, emily_acceleration.ogg, emily_takeoff.ogg, emily_flight.ogg - loops (4 s, seamless), at 360, 620,
    820 and 880 rpm: client.EmilySounds crosses them over and bends their pitch by the rpm
  * emily_shutdown.ogg - 4 s: running down
  * emily_water_splash.ogg - a loop (4 s): spray along the hull;  emily_wind.ogg - a loop (4 s): the air going by
  * emily_water_landing.ogg - 4 s: coming down on the water
"""
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_sounds import RATE, ROOT, band, shaped_noise, smooth, write_ogg  # noqa: E402

LOOP = 4.0


def periodic(rng, gain, seconds=LOOP):
    """Noise with the given gain by frequency, repeating exactly every `seconds`."""
    n = int(seconds * RATE)
    spec = rng.standard_normal(n // 2 + 1) + 1j * rng.standard_normal(n // 2 + 1)
    out = np.fft.irfft(spec * gain(np.fft.rfftfreq(n, 1.0 / RATE)), n)
    return out / np.max(np.abs(out))


def lump(centre, width):
    return lambda f: np.exp(-((f - centre) / width) ** 2)


def engines(rng, rpm, load, seconds=LOOP):
    """Four engines at `rpm`: whole cycles of everything in the loop, so there's no seam. Each fires 7 times a turn of its
    crank (14 cylinders, 4-stroke; the crank turns about twice for the propeller's once), and each blade thumps the air."""
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    out = np.zeros(n)
    for e in range(4):
        crank = round(rpm * 1.85 / 60.0 * seconds + (e - 1.5) * 0.75)      # turns in the loop: a beat of a second or so
        blades = round(rpm / 60.0 * 4 * seconds + (e - 1.5))
        fire = crank * 7 / seconds
        wobble = 0.12 * np.sin(2 * np.pi * (crank / seconds) * 0.5 * t * 2 + rng.uniform(0, 6.28))
        voice = np.zeros(n)
        for k in range(1, 13):
            amp = (0.9 if k == 1 else 1.0 / k ** (1.25 - 0.45 * load)) * rng.uniform(0.75, 1.15)
            voice += amp * np.sin(2 * np.pi * fire * k * t + k * wobble + rng.uniform(0, 6.28))
        # half the firing's rate and its odd multiples: the lumpiness of a radial
        for k in (1, 3, 5):
            voice += (0.7 - 0.3 * load) / k * np.sin(2 * np.pi * (crank * 3.5 / seconds if crank % 2 == 0 else (crank * 7 // 2) / seconds) * k * t + rng.uniform(0, 6.28))
        phase = (t * fire) % 1.0
        voice *= 0.72 + 0.5 * (1 - np.exp(-phase * 40)) * np.exp(-phase * 3.5)
        blade = (0.5 + 0.5 * np.cos(2 * np.pi * blades / seconds * t + rng.uniform(0, 6.28))) ** 3
        chop = periodic(rng, lambda f: lump(160, 160)(f) + 0.4 * lump(700, 500)(f), seconds)
        out += voice / np.max(np.abs(voice)) + (0.45 + 0.5 * load) * chop * (0.25 + blade)
    out /= np.max(np.abs(out))
    out += 0.28 * periodic(rng, lump(55, 45), seconds) + (0.05 + 0.1 * load) * periodic(rng, lump(1900, 1100), seconds)
    return np.tanh(out * (1.0 + 0.9 * load))


def run(rng, seconds, rpm_at, gain_at, load):
    """The engines through a change of speed: rpm_at(t), gain_at(t)."""
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    out = np.zeros(n)
    for e in range(4):
        rpm = rpm_at(t, e)
        turned = np.cumsum(rpm * 1.85 / 60.0) / RATE * (1 + 0.004 * (e - 1.5))
        voice = np.zeros(n)
        for k in range(1, 10):
            voice += 1.0 / k ** (1.2 - 0.3 * load) * np.sin(2 * np.pi * 7 * k * turned + rng.uniform(0, 6.28))
        voice += 0.8 * np.sin(2 * np.pi * 3.5 * turned)
        phase = (turned * 7) % 1.0
        voice *= 0.5 + 0.9 * (1 - np.exp(-phase * 40)) * np.exp(-phase * 4)
        out += voice * gain_at(t, e)
    return out / np.max(np.abs(out))


def start(rng):
    catch = [1.0, 1.7, 2.2, 2.8]
    s = 5.0
    t = np.arange(int(s * RATE)) / RATE

    def rpm(t, e):
        return 40 + 320 * smooth((t - catch[e]) / 1.1) + 60 * np.exp(-((t - catch[e] - 0.7) / 0.35) ** 2)

    def gain(t, e):
        cough = 0.6 * (np.sin(2 * np.pi * (3.1 + 0.4 * e) * t + e) > 0.55) * (t > catch[e] - 0.8)
        return np.where(t < catch[e], cough, 0.35 + 0.65 * smooth((t - catch[e]) / 0.5)) * (1 - smooth((t - 4.0) / 1.0))

    out = run(rng, s, rpm, gain, 0.3)
    whine = np.sin(2 * np.pi * np.cumsum(180 + 420 * smooth(t / 1.4)) / RATE)
    out += 0.16 * (whine + 0.4 * whine ** 3) * smooth(t / 0.3) * (1 - smooth((t - 2.4) / 0.6))
    puff = shaped_noise(s, lambda time, f: band(f, 220, 0.8), rng)[:len(t)]
    puff = np.pad(puff, (0, len(t) - len(puff)))
    for at in catch:
        out += 0.7 * puff / np.max(np.abs(puff)) * np.exp(-np.clip(t - at, 0, None) * 6) * (t > at)
    return out


def shutdown(rng):
    s = 4.0
    out = run(rng, s, lambda t, e: 300 * (1 - smooth(t / (3.0 + 0.2 * e))) + 12,
              lambda t, e: (1 - smooth((t - 1.6) / (1.6 + 0.15 * e))) * (1 - 0.5 * (np.sin(2 * np.pi * (2.3 + 0.3 * e) * t) > 0.6) * (t > 1.2)), 0.1)
    t = np.arange(len(out)) / RATE
    return out * smooth(t / 0.08) * (1 - smooth((t - 3.4) / 0.6))


def spray(rng):
    t = np.arange(int(LOOP * RATE)) / RATE
    hiss = periodic(rng, lambda f: 1.0 / (1 + (f / 2600) ** 2) * (f > 250) + 0.6 * lump(4200, 1800)(f))
    slap = periodic(rng, lump(140, 110))
    swell = 0.75 + 0.25 * np.sin(2 * np.pi * 3 / LOOP * t) * np.sin(2 * np.pi * 5 / LOOP * t + 1)
    return hiss * swell + 0.7 * slap * (0.5 + 0.5 * np.cos(2 * np.pi * 7 / LOOP * t)) ** 2


def landing(rng):
    s = 4.0
    t = np.arange(int(s * RATE)) / RATE
    wash = shaped_noise(s, lambda time, f: band(f, 500 + 1300 * np.exp(-time * 1.2), 1.1), rng)
    wash = np.pad(wash, (0, max(0, len(t) - len(wash))))[:len(t)]
    wash /= np.max(np.abs(wash))
    thump = np.sin(2 * np.pi * np.cumsum(38 + 50 * np.exp(-t * 9)) / RATE) * np.exp(-t * 5) * smooth(t / 0.01)
    env = smooth(t / 0.05) * (0.9 * np.exp(-t * 1.1) + 0.3 * np.exp(-((t - 0.8) / 0.35) ** 2)) * (1 - smooth((t - 3.2) / 0.8))
    return wash * env + 0.9 * thump


def wind(rng):
    t = np.arange(int(LOOP * RATE)) / RATE
    low = periodic(rng, lambda f: lump(260, 220)(f))
    high = periodic(rng, lambda f: 0.7 * lump(900, 500)(f))
    return low * (0.8 + 0.2 * np.sin(2 * np.pi * 2 / LOOP * t)) + high * (0.6 + 0.4 * np.sin(2 * np.pi * 3 / LOOP * t + 2))


SOUNDS = {
    "engine_start": (start, 1942),
    "idle": (lambda r: engines(r, 360, 0.1), 1943),
    "acceleration": (lambda r: engines(r, 620, 0.6), 1944),
    "takeoff": (lambda r: engines(r, 820, 1.0), 1945),
    "flight": (lambda r: engines(r, 880, 0.45), 1946),
    "shutdown": (shutdown, 1947),
    "water_splash": (spray, 1948),
    "water_landing": (landing, 1949),
    "wind": (wind, 1950),
}


def blur(size=128):
    """A propeller too fast to see: faint arcs of its four blades smeared round, thinner at the hub, a yellow edge."""
    c = (size - 1) / 2.0
    y, x = np.mgrid[0:size, 0:size]
    r = np.hypot(x - c, y - c) / (size / 2.0)
    a = np.arctan2(y - c, x - c)
    smear = 0.62 + 0.38 * (0.5 + 0.5 * np.cos(4 * a + 1.6 * r)) ** 2
    ring = 0.9 + 0.1 * np.sin(r * 44)
    alpha = smear * ring * smooth((r - 0.12) / 0.2) * (1 - smooth((r - 0.94) / 0.05))
    rgb = np.zeros((size, size, 3)) + np.array([104, 106, 104])
    tip = (r > 0.885) & (r < 0.95)
    rgb[tip] = [176, 150, 62]
    img = np.dstack([rgb, np.clip(alpha, 0, 1) * 255]).astype(np.uint8)
    dst = os.path.join(ROOT, "src", "main", "resources", "assets", "godzillaminusone", "textures", "entity", "emily_prop_blur.png")
    Image.fromarray(img, "RGBA").save(dst)
    print("wrote", dst)


def main():
    wanted = set(sys.argv[1:])
    if wanted - set(SOUNDS) - {"blur"}:
        sys.exit(__doc__)
    for name, (make, seed) in SOUNDS.items():
        if not wanted or name in wanted:
            write_ogg(make(np.random.default_rng(seed)), "emily_" + name)
    if not wanted or "blur" in wanted:
        blur()


if __name__ == "__main__":
    main()
