#!/usr/bin/env python3
"""
Brings in the mod owner's second sound pack ("update Godzilla mod sounds"), each recording named for the moment it's for.

    python3 -I tools/import_moment_sounds.py path/to/the/unpacked/pack

Each is converted to mono Ogg Vorbis (or it wouldn't fade with distance in game), brought up where it's quiet, otherwise unchanged,
and written to assets/godzillaminusone/sounds/; sounds.json and the English subtitles get their entries (replacing any of the same
name), and the sounds they've taken the place of are taken out.
"""
import json
import os
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'godzillaminusone')
MODID = 'godzillaminusone'

# (file in the pack, sound event, gain in dB, attenuation distance or None, subtitle)
SOUNDS = [
    ('Godzilla minus one and zero idle sound 1', 'godzilla.idle_1', 5, None, 'Godzilla growls'),
    ('Godzilla minus one and zero idle sound 2', 'godzilla.idle_2', 5, None, 'Godzilla growls'),
    ('Godzilla minus one and zero death sound', 'godzilla.death', 5, None, 'Godzilla collapses'),
    ('Godzilla minus one eat naval mine', 'godzilla.eat_mine', 0, None, 'Godzilla bites down on a naval mine'),
    ('Godzilla minus one snarl after naval mine blows up on him', 'godzilla.mine_snarl', 0, None, 'Godzilla snarls'),
    ('Godzilla minus one roar before takao ship fires and cuts him off', 'godzilla.roar_before_takao', 4, 3000, 'Godzilla roars'),
    ('Godzilla minus one roar after destroying takao', 'godzilla.roar_after_takao', 0, 3000, 'Godzilla roars'),
    ('Godzilla atomic breath blast effect variant 2', 'godzilla.atomic_blast_2', 0, None, 'Atomic blast'),
    ('Godzilla minus zero bite attack', 'godzilla_minus_zero.bite', 3, None, 'Godzilla Minus Zero bites'),
    ('Godzilla minus zero scratch attack', 'godzilla_minus_zero.scratch', 2, None, 'Godzilla Minus Zero claws'),
    ('Godzilla minus zero roar variant 2 when he roars looking up', 'godzilla_minus_zero.roar_2', 0, 3000, 'Godzilla Minus Zero roars'),
    ('Godzilla minus zero roar variant 3', 'godzilla_minus_zero.roar_3', 0, 3000, 'Godzilla Minus Zero roars'),
    ('nuclear bomb sound', 'nuke.explode', 2, None, 'Nuclear explosion'),
    ('King Ghidorah 2nd Variant roar', 'king_ghidorah.roar_2', 0, 400, 'King Ghidorah roars'),
    ('King Ghidorah far away roar 250 blocks away', 'king_ghidorah.roar_far', 0, 3000, 'King Ghidorah roars in the distance'),
    ('King Ghidorah anti-gravity beam sound', 'king_ghidorah.anti_gravity_beam', 14, None, "King Ghidorah's anti-gravity beams hum"),
    ('King Ghidorah fly lifting attack', 'king_ghidorah.fly_lift', 1, None, 'King Ghidorah lifts his prey'),
    ('King Ghidorah Knockback hurt', 'king_ghidorah.knockback_hurt', 2, None, 'King Ghidorah is knocked back'),
    ('King Ghidorah landing from flying', 'king_ghidorah.heavy_landing', 4, None, 'King Ghidorah lands'),
    ('King Ghidorah standing up from landing', 'king_ghidorah.stand_up', 6, None, 'King Ghidorah stands up'),
    ('King Ghidorah left head regeneration', 'king_ghidorah.head_regrows', 2, None, "King Ghidorah's head grows back"),
    ('King Ghidorah transform into G ghidorah', 'king_ghidorah.transform_g', 0, None, 'King Ghidorah mutates'),
    ('G ghidorah heads transform', 'g_ghidorah.heads_transform', 0, None, "G-Ghidorah's heads change"),
    ('G ghidorah roar 1', 'g_ghidorah.roar', 0, 400, 'G-Ghidorah roars'),
    ('G ghidorah death sound', 'g_ghidorah.death', 0, None, 'G-Ghidorah dies'),
]
# (what the pack has replaced altogether; its files are the Odo Island Monster's still)
GONE = ['godzilla.ambient']


def main():
    pack = {}
    for folder, _, files in os.walk(sys.argv[1]):
        for f in files:
            pack[os.path.splitext(f)[0]] = os.path.join(folder, f)
    missing = [s[0] for s in SOUNDS if s[0] not in pack]
    unknown = sorted(set(k for k, p in pack.items() if p.lower().endswith('.ogg')) - set(s[0] for s in SOUNDS))
    if missing or unknown:
        sys.exit('not in the pack: %s; in it, and not expected: %s' % (missing, unknown))
    path = os.path.join(ASSETS, 'sounds.json')
    with open(path) as f:
        sounds = json.load(f)
    lang_path = os.path.join(ASSETS, 'lang', 'en_us.json')
    with open(lang_path) as f:
        text = f.read()
    lang = json.loads(text)
    lines = []
    for gone in GONE:
        sounds.pop(gone, None)
        key = 'subtitles.%s.%s' % (MODID, gone)
        text = ''.join(l for l in text.splitlines(True) if not l.lstrip().startswith('"%s"' % key))
    for name, event, gain, reach, subtitle in SOUNDS:
        out = event.replace('.', '_')
        args = ['ffmpeg', '-y', '-loglevel', 'error', '-i', pack[name], '-vn', '-map_metadata', '-1', '-ac', '1', '-ar', '44100']
        if gain:
            args += ['-af', 'volume=%ddB,alimiter=limit=0.95:level=disabled' % gain]
        dst = os.path.join(ASSETS, 'sounds', out + '.ogg')
        subprocess.run(args + ['-c:a', 'libvorbis', '-q:a', '5', dst], check=True)
        seconds = float(subprocess.run(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', dst],
                                       check=True, capture_output=True, text=True).stdout)
        entry = {'name': MODID + ':' + out}
        if seconds > 5.0:
            entry['stream'] = True
        if reach:
            entry['attenuation_distance'] = reach
        key = 'subtitles.%s.%s' % (MODID, event)
        sounds[event] = {'subtitle': key, 'sounds': [entry]}
        if key not in lang:
            lines.append('  %s: %s,\n' % (json.dumps(key), json.dumps(subtitle)))
    first = text.index('  "subtitles.')
    text = text[:first] + ''.join(lines) + text[first:]
    json.loads(text)
    with open(lang_path, 'w') as f:
        f.write(text)
    with open(path, 'w') as f:
        json.dump(sounds, f, indent=1)
        f.write('\n')


main()
