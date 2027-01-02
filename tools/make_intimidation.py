#!/usr/bin/env python3
"""Godzilla Minus Zero's underwater intimidation display: its sounds and the loudness envelopes its glow follows.

From the owner's two recordings (stereo Ogg Vorbis, 44.1 kHz):

    python3 tools/make_intimidation.py [MAIN.ogg [END.ogg]]

(by default the copies kept in tools/reference/sounds/), this writes:

  - sounds/godzilla_minus_zero_intimidation.ogg: the recording, mono (the two channels averaged, which can't clip),
    otherwise unchanged: its timing, pitch, pauses and quiet stretches as they are, nothing normalized or compressed;
  - sounds/godzilla_minus_zero_intimidation_part_N.ogg: the same cut at its quiet stretches (cut in the middle of
    each, where it's silent), for a player who comes along after the display has begun: Minecraft can't start a sound
    part of the way in, so he hears it from the next quiet stretch on, a part at a time, each on cue;
  - sounds/godzilla_minus_zero_intimidation_end.ogg: the closing recording, mono, likewise;
  - audio_envelopes/godzilla_minus_zero_intimidation.json and ..._end.json: each recording's sample-peak level in
    dBFS for every 10 ms of it (441 samples a channel; the last window partial), measured on the original stereo
    recording before anything is done to it: the loudest sample of either channel in the window,
    20 * log10(max(peak, 1e-7)). The game's glow follows these (entity.IntimidationAudio).

It prints the loudest moment in each stretch the owner listed, to check against. And his glow's textures (only these, after any change to
his skin or his model: --textures; IntimidationGameTests fails till it's done):

  - textures/entity/godzilla_minus_zero_intimidation_plates.png: his plates' own charge glow as a mask (white where
    they glow, as brightly; the game tints it);
  - textures/entity/godzilla_minus_zero_intimidation_eyes.png: his eyes alone (the gold of them on his skin), likewise;
  - textures/effect/intimidation_glow.png: a soft round glow, for the water lit round his back.
"""
import json
import math
import os
import shutil
import subprocess
import sys
import tempfile
import wave

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "godzillaminusone")
SOUNDS = os.path.join(ASSETS, "sounds")
ENVELOPES = os.path.join(ASSETS, "audio_envelopes")
REFERENCE = os.path.join(ROOT, "tools", "reference", "sounds")
MAIN = os.path.join(REFERENCE, "godzilla_minus_zero_intimidation_stereo.ogg")
END = os.path.join(REFERENCE, "godzilla_minus_zero_intimidation_end_stereo.ogg")

RATE = 44100
WINDOW = 441                 # 10 ms
QUIET_DB = -30.0             # a quiet stretch: below this...
QUIET_SECONDS = 0.25         # ...for at least this long
PART_SPACING = 1.5           # parts at least this long
QUALITY = "5"

# The stretches the owner listed, and the loudest moment in each (dBFS), to check against.
REFERENCE_PEAKS = [
    (0.50, 1.23, -8.61), (1.78, 2.62, -4.88), (5.35, 7.13, -1.21), (7.77, 8.86, -5.61), (12.58, 14.25, -0.44),
    (14.79, 15.93, -3.60), (16.63, 19.18, -6.32), (22.96, 23.05, -10.72), (24.90, 25.38, -8.95), (25.74, 27.63, -4.90),
    (33.99, 34.54, -7.49),
]


def ffmpeg():
    return shutil.which("ffmpeg") or sys.exit("ffmpeg not found")


def decode(path):
    """The recording as float samples, (n, 2), exactly as decoded (nothing normalized)."""
    raw = subprocess.run([ffmpeg(), "-v", "error", "-i", path, "-f", "f32le", "-acodec", "pcm_f32le", "-ar", str(RATE), "-"],
                         capture_output=True, check=True).stdout
    samples = np.frombuffer(raw, dtype="<f4")
    channels = 2 if len(samples) % 2 == 0 else 1
    samples = samples.reshape(-1, channels)
    if channels == 1:
        samples = np.repeat(samples, 2, axis=1)
    return samples


def levels(samples):
    """Sample-peak dBFS of each 10 ms window (both channels; the last window partial)."""
    n = len(samples)
    count = (n + WINDOW - 1) // WINDOW
    out = []
    for i in range(count):
        peak = float(np.abs(samples[i * WINDOW:(i + 1) * WINDOW]).max())
        out.append(20.0 * np.log10(max(peak, 1e-7)))
    return out


def quiet_cuts(db):
    """Where to cut it into parts: the middle of each quiet stretch (not the silence it starts or ends with)."""
    cuts = []
    i = 0
    n = len(db)
    while i < n:
        if db[i] < QUIET_DB:
            j = i
            while j < n and db[j] < QUIET_DB:
                j += 1
            if (j - i) * 0.01 >= QUIET_SECONDS and i > 0 and j < n:
                mid = (i + j) / 2 * 0.01
                if (not cuts and mid >= PART_SPACING) or (cuts and mid - cuts[-1] >= PART_SPACING):
                    cuts.append(round(mid, 2))
            i = j
        else:
            i += 1
    return cuts


def write_ogg(mono, path):
    """Mono float samples to Ogg Vorbis (via 16-bit PCM: the samples are all within full scale, so nothing clips)."""
    if np.abs(mono).max() > 1.0:
        sys.exit("%s would clip" % path)
    pcm = np.round(mono * 32767.0).astype("<i2")
    with tempfile.TemporaryDirectory() as tmp:
        wav = os.path.join(tmp, "mono.wav")
        with wave.open(wav, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(pcm.tobytes())
        subprocess.run([ffmpeg(), "-y", "-v", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", QUALITY, path], check=True)


def envelope(path, name, samples, db, extra):
    data = {
        "source": name,
        "sampleRate": RATE,
        "durationSeconds": round(len(samples) / RATE, 5),
        "windowMilliseconds": 10,
        "thresholdDb": -12.0,
        "fullBrightnessDb": -2.0,
        "peakDb": round(max(db), 2),
        "peakSeconds": round(db.index(max(db)) * 0.01, 2),
    }
    data.update(extra)
    data["levelsDb"] = [round(v, 2) for v in db]
    with open(path, "w") as f:
        json.dump(data, f, separators=(",", ":"))
        f.write("\n")


def faces(cube):
    """Where a cube's faces are on the sheet: x0, y0, x1, y1 each."""
    uv = cube["uv"]
    if isinstance(uv, dict):
        for f in uv.values():
            (x, y), (w, h) = f["uv"], f.get("uv_size", (0, 0))
            yield min(x, x + w), min(y, y + h), max(x, x + w), max(y, y + h)
    else:
        w, h, d = (math.floor(s) for s in cube["size"])
        yield uv[0], uv[1] + d, uv[0] + 2 * (w + d), uv[1] + d + h
        yield uv[0] + d, uv[1], uv[0] + d + 2 * w, uv[1] + d


def textures():
    tex = os.path.join(ASSETS, "textures", "entity")
    glow = np.array(Image.open(os.path.join(tex, "godzilla_minus_zero_charged_glow.png")).convert("RGBA")).astype(float)
    lum = glow[..., :3].max(axis=2) * (glow[..., 3] / 255.0)
    lum = np.clip(lum / max(1.0, lum.max()) * 255.0, 0, 255)
    plates = np.zeros_like(glow)
    plates[..., 0] = plates[..., 1] = plates[..., 2] = lum
    plates[..., 3] = np.where(lum > 0, 255, 0)
    Image.fromarray(plates.astype(np.uint8), "RGBA").save(os.path.join(tex, "godzilla_minus_zero_intimidation_plates.png"))

    skin = np.array(Image.open(os.path.join(tex, "godzilla_minus_zero.png")).convert("RGBA")).astype(float)
    eyes = np.zeros_like(skin)
    # his eyes: the gold on his head's own cubes, wherever they are on his sheet; nothing else of his face
    with open(os.path.join(ASSETS, "geo", "entity", "godzilla_minus_zero.geo.json")) as f:
        geometry = json.load(f)["minecraft:geometry"][0]
    k = skin.shape[1] / geometry["description"]["texture_width"]
    gold = np.zeros(skin.shape[:2], bool)
    for cube in next(b for b in geometry["bones"] if b["name"] == "Head")["cubes"]:
        for x0, y0, x1, y1 in faces(cube):
            part = skin[int(y0 * k):math.ceil(y1 * k), int(x0 * k):math.ceil(x1 * k)]
            r, b = part[..., 0], part[..., 2]
            gold[int(y0 * k):math.ceil(y1 * k), int(x0 * k):math.ceil(x1 * k)] |= (r > 110) & (r - b > 70) & (part[..., 3] > 0)
    if not gold.any():
        raise SystemExit("no gold found on his head: where are his eyes?")
    eyes[..., 0] = eyes[..., 1] = eyes[..., 2] = np.where(gold, 255, 0)
    eyes[..., 3] = np.where(gold, 255, 0)
    Image.fromarray(eyes.astype(np.uint8), "RGBA").save(os.path.join(tex, "godzilla_minus_zero_intimidation_eyes.png"))
    print("eye texels:", int(gold.sum()), " plate texels:", int((lum > 0).sum()))

    size = 64
    y, x = np.mgrid[0:size, 0:size]
    r = np.hypot(x - (size - 1) / 2.0, y - (size - 1) / 2.0) / (size / 2.0)
    v = np.clip(1.0 - r, 0.0, 1.0) ** 2.2 * 255.0
    halo = np.zeros((size, size, 4))
    halo[..., 0] = halo[..., 1] = halo[..., 2] = v
    halo[..., 3] = 255
    effect = os.path.join(ASSETS, "textures", "effect")
    os.makedirs(effect, exist_ok=True)
    Image.fromarray(halo.astype(np.uint8), "RGBA").save(os.path.join(effect, "intimidation_glow.png"))


def main():
    if sys.argv[1:] == ["--textures"]:      # his skin or his model's changed: only the pictures
        textures()
        return
    main_in = sys.argv[1] if len(sys.argv) > 1 else MAIN
    end_in = sys.argv[2] if len(sys.argv) > 2 else END
    os.makedirs(ENVELOPES, exist_ok=True)
    os.makedirs(REFERENCE, exist_ok=True)
    for src, keep in ((main_in, MAIN), (end_in, END)):
        if os.path.abspath(src) != os.path.abspath(keep):
            shutil.copyfile(src, keep)

    samples = decode(MAIN)
    db = levels(samples)
    print("main: %d samples, %.5f s, %d windows, loudest %.2f dBFS at %.2f s"
          % (len(samples), len(samples) / RATE, len(db), max(db), db.index(max(db)) * 0.01))
    for lo, hi, want in REFERENCE_PEAKS:
        got = max(db[int(round(lo * 100)):int(round(hi * 100)) + 1])
        print("  %5.2f-%5.2f s: loudest %6.2f dBFS (listed %6.2f)%s" % (lo, hi, got, want, "" if abs(got - want) < 0.06 else "  <-- differs"))
    cuts = quiet_cuts(db)
    print("parts from:", cuts)
    mono = samples.mean(axis=1)
    write_ogg(mono, os.path.join(SOUNDS, "godzilla_minus_zero_intimidation.ogg"))
    # (old parts gone first, in case there are fewer now)
    for f in os.listdir(SOUNDS):
        if f.startswith("godzilla_minus_zero_intimidation_part_"):
            os.remove(os.path.join(SOUNDS, f))
    bounds = cuts + [len(samples) / RATE]
    for k in range(len(cuts)):
        a = int(round(bounds[k] * RATE))
        b = int(round(bounds[k + 1] * RATE))
        write_ogg(mono[a:b], os.path.join(SOUNDS, "godzilla_minus_zero_intimidation_part_%d.ogg" % (k + 1)))
    envelope(os.path.join(ENVELOPES, "godzilla_minus_zero_intimidation.json"), "Godzilla minus zero intimidation sound.ogg",
             samples, db, {"partStartsSeconds": cuts})

    end = decode(END)
    end_db = levels(end)
    print("end: %.5f s, %d windows, loudest %.2f dBFS at %.2f s" % (len(end) / RATE, len(end_db), max(end_db), end_db.index(max(end_db)) * 0.01))
    write_ogg(end.mean(axis=1), os.path.join(SOUNDS, "godzilla_minus_zero_intimidation_end.ogg"))
    envelope(os.path.join(ENVELOPES, "godzilla_minus_zero_intimidation_end.json"), "Godzilla minus zero intimidation sound END.ogg",
             end, end_db, {})
    textures()


if __name__ == "__main__":
    main()
