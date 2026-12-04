#!/usr/bin/env python3
"""
Brings sounds supplied by the mod's owner into the mod: Ghidorah's (the one-headed wyvern's) sound pack and the tank's
gunshot.

    python3 tools/import_sounds.py path/to/"Ghidorah sound pack" path/to/tank_firing_sound.ogg

Each is converted to mono Ogg Vorbis (the two channels averaged, so it fades with distance in game), evened out in
loudness where one of a set is much quieter than the rest, otherwise unchanged, and written to
assets/godzillaminusone/sounds/; their entries go into sounds.json (replacing any of the same name).

Where the pack has a folder of sounds for one thing (its idle sounds, its flight idle roars, its steps, its struggle),
each file is a sound event of its own (ghidorah.idle_1, ghidorah.idle_2, ...), and the wyvern takes them in turn, one
after another, each time it does that thing (entity.GhidorahEntity's SoundTurns).
"""
import json
import os
import shutil
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'godzillaminusone')
MODID = 'godzillaminusone'

# (file in the pack, sound event, gain in dB, attenuation distance or None)
GHIDORAH = [
    ('Ghidorah bite sound.ogg', 'ghidorah.bite', 0, None),
    ('Ghidorah entrance roar.ogg', 'ghidorah.entrance_roar', 0, 400),
    ('Ghidorah flight idle sounds/Ghidorah flight idle roar 1.ogg', 'ghidorah.flight_idle_1', 0, 240),
    ('Ghidorah flight idle sounds/Ghidorah flight idle roar 2.ogg', 'ghidorah.flight_idle_2', 0, 240),
    # (idle 1 is some 9 dB quieter than idle 2: brought up to it)
    ('Ghidorah idle sounds/Ghidorah idle 1.ogg', 'ghidorah.idle_1', 9, None),
    ('Ghidorah idle sounds/Ghidorah idle 2.ogg', 'ghidorah.idle_2', 0, None),
    ('Ghidorah lightning fire.ogg', 'ghidorah.lightning_fire', 0, 240),
    ('Ghidorah roar take off.ogg', 'ghidorah.roar_take_off', 0, 400),
    ('Ghidorah roar.ogg', 'ghidorah.roar', 0, 400),
    ('Ghidorah step walking sound/Ghidorah step1.ogg', 'ghidorah.step_1', 0, None),
    ('Ghidorah step walking sound/Ghidorah step2.ogg', 'ghidorah.step_2', 0, None),
    ('Ghidorah step walking sound/Ghidorah step 3.ogg', 'ghidorah.step_3', 0, None),
    ('Ghidorah step walking sound/Ghidorah step 4.ogg', 'ghidorah.step_4', 0, None),
    ('Ghidorah struggle/Ghidorah struggle 1.ogg', 'ghidorah.struggle_1', 0, None),
    ('Ghidorah struggle/Ghidorah struggle 2.ogg', 'ghidorah.struggle_2', 0, None),
]
TANK = ('tank.fire', 0, None)

# subtitles: one per set (the variants of a set share theirs)
SUBTITLES = {
    'ghidorah.bite': 'Ghidorah bites',
    'ghidorah.entrance_roar': 'Ghidorah roars',
    'ghidorah.flight_idle': 'Ghidorah cries overhead',
    'ghidorah.idle': 'Ghidorah growls',
    'ghidorah.lightning_fire': 'Ghidorah calls down lightning',
    'ghidorah.roar_take_off': 'Ghidorah roars, taking off',
    'ghidorah.roar': 'Ghidorah roars',
    'ghidorah.step': 'Ghidorah walks',
    'ghidorah.struggle': 'Ghidorah struggles',
    'tank.fire': 'Tank fires',
}


def ffmpeg():
    return shutil.which('ffmpeg') or sys.exit('ffmpeg not found')


def convert(src, event, gain):
    name = event.replace('.', '_')
    dst = os.path.join(ASSETS, 'sounds', name + '.ogg')
    args = [ffmpeg(), '-y', '-loglevel', 'error', '-i', src, '-vn', '-ac', '1', '-ar', '44100']
    if gain:
        args += ['-af', 'volume=%ddB' % gain]
    subprocess.run(args + ['-c:a', 'libvorbis', '-q:a', '5', dst], check=True)
    return MODID + ':' + name


def subtitle_key(event):
    base = event.rstrip('0123456789').rstrip('_')
    return 'subtitles.%s.%s' % (MODID, base)


def main(pack, tank):
    path = os.path.join(ASSETS, 'sounds.json')
    with open(path) as f:
        sounds = json.load(f)
    for file, event, gain, attenuation in GHIDORAH:
        entry = {'name': convert(os.path.join(pack, file), event, gain)}
        if attenuation:
            entry['attenuation_distance'] = attenuation
        sounds[event] = {'subtitle': subtitle_key(event), 'sounds': [entry]}
    event, gain, attenuation = TANK
    sounds[event] = {'subtitle': subtitle_key(event), 'sounds': [{'name': convert(tank, event, gain)}]}
    with open(path, 'w') as f:
        json.dump(sounds, f, indent=1)
        f.write('\n')
    lang = os.path.join(ASSETS, 'lang', 'en_us.json')
    with open(lang) as f:
        text = json.load(f)
    for key, value in SUBTITLES.items():
        text['subtitles.%s.%s' % (MODID, key)] = value
    with open(lang, 'w') as f:
        json.dump(text, f, indent=2, ensure_ascii=False)
        f.write('\n')
    print('imported', len(GHIDORAH) + 1, 'sounds')


if __name__ == '__main__':
    if len(sys.argv) < 3:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2])
