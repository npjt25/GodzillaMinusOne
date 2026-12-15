"""The mod's blocks' resources: the air-raid siren and the rock of Ghidorah's meteor (its plain rock and its veins,
dark, glowing gold as he wakes inside: block.MeteoriteVeinBlock's GLOW 0-3). Textures painted here (16 by 16, seeded,
so the same every run), with their block states, block and item models, loot tables and the pickaxe tag.

    python3 tools/make_blocks.py
"""
import json
import os

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'godzillaminusone')
DATA = os.path.join(ROOT, 'src', 'main', 'resources', 'data')
MOD = 'godzillaminusone'


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def save(img, name):
    path = os.path.join(ASSETS, 'textures', 'block', name + '.png')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGBA').save(path)


def hexc(h):
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)


def noise(rng, size=16, octaves=((4, 0.6), (8, 0.3), (16, 0.15))):
    """Smooth value noise, tiling (its edges meet), 0..1."""
    out = np.zeros((size, size))
    for cells, weight in octaves:
        grid = rng.random((cells, cells))
        ys, xs = np.mgrid[0:size, 0:size] * cells / size
        x0, y0 = np.floor(xs).astype(int), np.floor(ys).astype(int)
        fx, fy = xs - x0, ys - y0
        fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
        a = grid[y0 % cells, x0 % cells]
        b = grid[y0 % cells, (x0 + 1) % cells]
        c = grid[(y0 + 1) % cells, x0 % cells]
        d = grid[(y0 + 1) % cells, (x0 + 1) % cells]
        out += weight * ((a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy)
    return (out - out.min()) / (out.max() - out.min())


def rock(seed):
    """The meteor's rock: charred, near black, pitted, a few dull bronze flecks of metal in it."""
    rng = np.random.default_rng(seed)
    n = noise(rng)
    dark, mid, light = hexc('17161a'), hexc('2a2729'), hexc('403a38')
    img = np.zeros((16, 16, 4))
    for y in range(16):
        for x in range(16):
            v = n[y, x]
            c = dark + (mid - dark) * min(1, v * 1.6) if v < 0.62 else mid + (light - mid) * (v - 0.62) / 0.38
            img[y, x, :3] = c * (0.92 + 0.16 * rng.random())
            img[y, x, 3] = 255
    pits = rng.choice(256, 10, replace=False)
    for p in pits:
        img[p // 16, p % 16, :3] = hexc('0d0c0e')
    for p in rng.choice(256, 4, replace=False):
        img[p // 16, p % 16, :3] = hexc('6b5230') * (0.85 + 0.3 * rng.random())
    return img


def cracks(seed):
    """Where its veins run: a few branching cracks across the face (a mask, 0..1)."""
    rng = np.random.default_rng(seed)
    mask = np.zeros((16, 16))
    for _ in range(2):
        x, y = rng.integers(0, 16), 0 if rng.random() < 0.5 else rng.integers(0, 16)
        dx, dy = rng.choice([-1, 0, 1]), 1
        for _ in range(15):
            mask[y % 16, x % 16] = 1.0
            if rng.random() < 0.35:
                dx = int(np.clip(dx + rng.choice([-1, 1]), -1, 1))
            if rng.random() < 0.15:
                dy = int(np.clip(dy + rng.choice([-1, 1]), -1, 1)) or 1
            x, y = x + dx, y + dy
    # (a soft edge round each crack, where it glows through)
    edge = np.zeros_like(mask)
    for oy, ox in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        edge = np.maximum(edge, np.roll(np.roll(mask, oy, 0), ox, 1) * 0.3)
    return mask, np.maximum(edge - mask, 0)


def vein(glow):
    """Its veins: the rock, cracked; the cracks dark at first (glow 0), then gold, then white-hot gold (3)."""
    img = rock(7)
    mask, edge = cracks(11)
    hot = [hexc('2b2014'), hexc('8a6420'), hexc('e0a92e'), hexc('fff0a0')][glow]
    rim = [hexc('211b16'), hexc('4a3818'), hexc('9a7024'), hexc('e8b84a')][glow]
    for y in range(16):
        for x in range(16):
            if mask[y, x] > 0:
                img[y, x, :3] = hot
            elif edge[y, x] > 0:
                img[y, x, :3] = img[y, x, :3] * (1 - edge[y, x]) + rim * edge[y, x]
    return img


def metal(base, seed, rust=0.0):
    """Painted steel, worn: its colour, flecked, a little rust."""
    rng = np.random.default_rng(seed)
    n = noise(rng, octaves=((4, 0.5), (16, 0.5)))
    img = np.zeros((16, 16, 4))
    img[..., 3] = 255
    for y in range(16):
        for x in range(16):
            c = base * (0.86 + 0.22 * n[y, x])
            if rng.random() < rust:
                c = hexc('6e3b22') * (0.8 + 0.4 * rng.random())
            img[y, x, :3] = c
    return img


def siren_textures():
    body = metal(hexc('5d6b55'), 21, 0.04)          # army green
    for x in range(16):                             # (its seams)
        body[0, x, :3] *= 0.7
        body[15, x, :3] *= 0.7
        body[7, x, :3] *= 0.8
    save(body, 'air_raid_siren_body')
    grille = metal(hexc('3a3f3a'), 22, 0.02)
    for y in range(16):
        for x in range(16):
            r = np.hypot(x - 7.5, y - 7.5)
            if r > 7.2:
                continue
            if (int(r) % 3 == 0) or (x % 4 == 1 and r < 6):
                grille[y, x, :3] = hexc('15171a')    # the slots it wails through
    save(grille, 'air_raid_siren_grille')
    base = metal(hexc('4a4d50'), 23, 0.06)
    save(base, 'air_raid_siren_base')
    for name, colour in (('air_raid_siren_lamp', hexc('5a1a16')), ('air_raid_siren_lamp_on', hexc('ff4a2a'))):
        lamp = metal(colour, 24)
        if name.endswith('_on'):
            lamp[5:11, 5:11, :3] = hexc('ffd0a0')
        save(lamp, name)


def block_model(name, obj):
    write_json(os.path.join(ASSETS, 'models', 'block', name + '.json'), obj)


def siren_model(active):
    t = 'godzillaminusone:block/'
    lamp = t + ('air_raid_siren_lamp_on' if active else 'air_raid_siren_lamp')
    faces = lambda tex, front=None: {d: {'texture': '#' + (front if (front and d == 'north') else tex)}
                                     for d in ('north', 'south', 'east', 'west', 'up', 'down')}
    return {
        'parent': 'block/block',
        'ambientocclusion': False,
        'textures': {'particle': t + 'air_raid_siren_body', 'body': t + 'air_raid_siren_body',
                     'grille': t + 'air_raid_siren_grille', 'base': t + 'air_raid_siren_base', 'lamp': lamp},
        'elements': [
            {'from': [2, 0, 2], 'to': [14, 2, 14], 'faces': faces('base')},
            {'from': [6, 2, 6], 'to': [10, 8, 10], 'faces': faces('base')},
            # its horn's housing: the grille (where it wails from) to the front, its motor's casing behind
            {'from': [2, 8, 1], 'to': [14, 15, 12], 'faces': faces('body', 'grille')},
            {'from': [4, 9, 12], 'to': [12, 14, 15], 'faces': faces('body')},
            {'from': [6, 15, 6], 'to': [10, 17, 10], 'faces': faces('lamp')},
        ],
    }


def main():
    write_json(os.path.join(ASSETS, 'blockstates', 'meteorite.json'), {'variants': {'': {'model': MOD + ':block/meteorite'}}})
    save(rock(5), 'meteorite')
    block_model('meteorite', {'parent': 'block/cube_all', 'textures': {'all': MOD + ':block/meteorite'}})

    variants = {}
    for g in range(4):
        save(vein(g), 'meteorite_vein_%d' % g)
        block_model('meteorite_vein_%d' % g, {'parent': 'block/cube_all', 'textures': {'all': MOD + ':block/meteorite_vein_%d' % g}})
        variants['glow=%d' % g] = {'model': MOD + ':block/meteorite_vein_%d' % g}
    write_json(os.path.join(ASSETS, 'blockstates', 'meteorite_vein.json'), {'variants': variants})

    siren_textures()
    block_model('air_raid_siren', siren_model(False))
    block_model('air_raid_siren_active', siren_model(True))
    variants = {}
    for active in (False, True):
        for facing, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
            v = {'model': MOD + ':block/air_raid_siren' + ('_active' if active else '')}
            if y:
                v['y'] = y
            variants['active=%s,facing=%s' % (str(active).lower(), facing)] = v
    write_json(os.path.join(ASSETS, 'blockstates', 'air_raid_siren.json'), {'variants': variants})

    write_json(os.path.join(ASSETS, 'models', 'item', 'air_raid_siren.json'), {'parent': MOD + ':block/air_raid_siren'})
    write_json(os.path.join(ASSETS, 'models', 'item', 'meteorite.json'), {'parent': MOD + ':block/meteorite'})
    write_json(os.path.join(ASSETS, 'models', 'item', 'meteorite_vein.json'), {'parent': MOD + ':block/meteorite_vein_1'})

    for name in ('air_raid_siren', 'meteorite', 'meteorite_vein'):
        write_json(os.path.join(DATA, MOD, 'loot_tables', 'blocks', name + '.json'), {
            'type': 'minecraft:block',
            'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [{'type': 'minecraft:item', 'name': MOD + ':' + name}],
                       'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    write_json(os.path.join(DATA, 'minecraft', 'tags', 'blocks', 'mineable', 'pickaxe.json'),
               {'replace': False, 'values': [MOD + ':air_raid_siren', MOD + ':meteorite', MOD + ':meteorite_vein']})


if __name__ == '__main__':
    main()
