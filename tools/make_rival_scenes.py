#!/usr/bin/env python3
"""Bakes the two cinematics Godzilla Minus Zero and King Ghidorah have together (tools/rival_first_contact.py and
tools/rival_round_one.py) into what the game plays: their clips (animations/entity/*_rivals.animation.json) and where each of them
is, tick by tick (rival_scenes/*.json).

    python3 tools/make_rival_scenes.py            bake both
    python3 tools/make_rival_scenes.py --check    only check them: the beam misses, his feet stay put, nothing jumps
"""
import json
import os
import sys
from multiprocessing import Pool

import numpy as np

import retarget_bedrock as rb
import rival_first_contact as fc
import rival_rig as rr
import rival_round_one as ro

OUT = os.path.join(rb.ROOT if hasattr(rb, 'ROOT') else os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'), 'src/main/resources')
ZERO = {
    'first_contact': [('first_contact_stance', 0), ('first_contact_response_roar', 210), ('first_contact_tail_ignition', 268), ('first_contact_dorsal_charge', 428),
                      ('first_contact_body_compression', 570), ('first_contact_skyward_raise', 610), ('first_contact_dorsal_retraction', 678), ('first_contact_atomic_discharge', 690),
                      ('first_contact_atomic_recoil', 710), ('first_contact_burn_recovery', 822)],
    'round_one': [('round_one_shove_reaction', 0), ('round_one_backward_stagger', 20), ('round_one_exhausted_stance', 50), ('round_one_capture_reaction', 76), ('round_one_restrained_struggle', 136),
                  ('round_one_chest_beam_reaction', 268), ('round_one_weakened_restraint', 290), ('round_one_throat_beam_reaction', 348), ('round_one_limp_release', 384), ('round_one_loss_of_balance', 428),
                  ('round_one_forward_collapse', 440), ('round_one_ground_impact', 462), ('round_one_downed_transition', 472)]}
KING = {
    'first_contact': [('first_contact_approach', 0), ('first_contact_challenge', 170), ('first_contact_threat_recognition', 388), ('first_contact_wing_unfold', 428), ('first_contact_takeoff', 648),
                      ('first_contact_forward_flight', 678), ('first_contact_atomic_dodge', 710), ('first_contact_beam_observation', 750), ('first_contact_shockwave_reaction', 842),
                      ('first_contact_emergency_descent', 856), ('first_contact_landing', 880), ('first_contact_recovery', 894)],
    'round_one': [('round_one_combat_shove', 0), ('round_one_predatory_stance', 50), ('round_one_forward_surge', 76), ('round_one_capture', 118), ('round_one_neck_restraint', 136), ('round_one_wing_spread', 168),
                  ('round_one_chest_inspection', 210), ('round_one_first_gravity_beam', 268), ('round_one_head_reposition', 290), ('round_one_second_gravity_beam', 348),
                  ('round_one_restraint_release', 384), ('round_one_victory_stance', 504)]}
SCENES = {'first_contact': (fc, fc.godzilla, fc.ghidorah), 'round_one': (ro, ro.godzilla, ro.ghidorah)}


def frame(job):
    scene, who, n = job
    return SCENES[scene][1 + who](n)


def even(rig, frames):
    """The same turns, told so that no joint's numbers leap between one tick and the next."""
    for was, now in zip(frames, frames[1:]):
        for i in np.nonzero(np.abs(now.turns - was.turns).max(axis=1) > 20.0)[0]:
            now.turns[i] = rb.to_anim(rig.local(now)[i], rig.rest[i], was.turns[i])
    return frames


def biggest_jump(rig, frames):
    """How far the most hurried joint of him turns in a tick (degrees), and which, when."""
    best = (0.0, None, None)
    was = rig.local(frames[0])
    for n in range(1, len(frames)):
        now = rig.local(frames[n])
        cos = (np.einsum('nij,nij->n', was, now) - 1.0) / 2.0
        turned = np.degrees(np.arccos(np.clip(cos, -1, 1)))
        i = int(turned.argmax())
        if turned[i] > best[0]:
            best = (round(float(turned[i]), 1), rig.names[i], n)
        was = now
    return best


def clips(rig, frames, names, length):
    out = {}
    for (name, a), b in zip(names, [t for _, t in names[1:]] + [length]):
        out[rig.prefix + name] = rig.clip([((n - a) / 20.0, frames[n]) for n in range(a, b + 1)], (b - a) / 20.0)
    return out


def rows(values, digits=3):
    return [round(float(v), digits) for v in values]


def main():
    check = '--check' in sys.argv
    zero, king = {}, {}
    bad = []
    with Pool(4) as pool:
        for scene, (mod, _g, _k) in SCENES.items():
            length = mod.LENGTH
            jobs = [(scene, w, n) for w in (0, 1) for n in range(length + 1)]
            done = pool.map(frame, jobs, 16)
            his, theirs = even(fc.Z, done[:length + 1]), even(fc.K, done[length + 1:])
            for p in theirs:        # (his wings' membranes are stretched between their bones as he's drawn: client.render.WingWebs)
                for i, name in enumerate(fc.K.names):
                    if name.startswith('wing_web'):
                        p.turns[i] = p.moves[i] = 0
            for who, rig, frames in (('Godzilla', fc.Z, his), ('Ghidorah', fc.K, theirs)):
                jump = biggest_jump(rig, frames)
                print(scene, who, 'fastest joint', jump)
                if jump[0] > 48.0:
                    bad.append((scene, who, jump))
            if scene == 'first_contact':
                misses = pool.map(fc.near_miss, range(719, fc.SPENT, 3), 4)
                near = min((*m, 719 + 3 * k) for k, m in enumerate(misses))
                print('the beam (%.1f blocks from its middle to its edge) misses him by' % 2.1, round(near[0] - 2.1, 2), near[1:])
                if near[0] < 2.1:
                    bad.append(('beam', near))
            feet = [fc.Z.fk(p)[1][[fc.Z.index[f[2]] for f in fc.Z.LEGS]] * fc.Z.unit for p in his]
            held = range(0, length) if scene == 'first_contact' else range(134, 436)
            slid = max(float(np.abs(feet[n] - feet[held[0]]).max()) for n in held)
            print(scene, "his feet move", round(slid, 2), 'blocks')
            if slid > 0.6:
                bad.append(('feet', scene, slid))
            zero.update(clips(fc.Z, his, ZERO[scene], length))
            king.update(clips(fc.K, theirs, KING[scene], length))
            motion = {'length': length, 'zero_clips': ZERO[scene], 'king_clips': KING[scene]}
            ticks = range(length + 1)
            if scene == 'first_contact':
                at = np.array([fc.place(n) for n in ticks])
                motion['king'] = {'x': rows(at[:, 0]), 'y': rows(at[:, 1]), 'z': rows(at[:, 2]), 'away': rows([fc.place(n, fc.AWAY - 1.0)[2] - fc.place(n)[2] for n in ticks], 4)}
                motion['away'] = fc.AWAY
                motion['zero'] = {'z': [0.0] * (length + 1)}
                motion['plates'] = {k: v for k, v in sorted(fc.PLATES.items())}
                motion['beam'] = {'from': rows(fc.beam_from()), 'way': rows(fc.BEAM, 5), 'reach': rows([fc.REACH(n)[0] for n in ticks], 1)}
            else:
                at = np.array([ro.path(n)[0] for n in ticks])
                motion['king'] = {'x': rows(at[:, 0]), 'y': rows(at[:, 1]), 'z': rows(at[:, 2]), 'yaw': rows([ro.path(n)[1] for n in ticks], 2)}
                motion['zero'] = {'z': rows([ro.BACK(n)[0] for n in ticks])}
            motion['points'] = {'zero': {'upper': ['Head', 0, 77, -40], 'lower': ['Jew', 0, 71, -37], 'chest': ['Chest', 0, 58, -21], 'throat': ['neck2', 0, 70, -27], 'head': ['Head', 0, 78, -30],
                                         'tail': ['bone18', 0, 8, 128], 'back': ['Chest', 0, 70, 8], 'hips': ['Body', 0, 40, 0], 'foot_r': ['Foot', -12.5, 0, -6], 'foot_l': ['Foot2', 12.5, 0, -6]},
                                'king': {'mouth_c': ['mouth_c'], 'mouth_r': ['mouth_r'], 'mouth_l': ['mouth_l'], 'chest': ['chest', 0, 50, -8], 'foot_r': ['leg_foot_r', -11.5, 0, 0], 'foot_l': ['leg_foot_l', 11.5, 0, 0]}}
            for point in motion['points']['king'].values():
                if len(point) == 1:
                    point += [round(float(x), 2) for x in fc.K.bones[fc.K.index[point[0]]]['pivot']]
            if not check:
                os.makedirs(os.path.join(rr.ASSETS, 'rival_scenes'), exist_ok=True)
                with open(os.path.join(rr.ASSETS, 'rival_scenes', scene + '.json'), 'w') as f:
                    json.dump(motion, f, separators=(',', ':'))
                    f.write('\n')
    if not check:
        for name, made in (('godzilla_minus_zero', zero), ('king_ghidorah', king)):
            path = os.path.join(rr.ASSETS, 'animations/entity/%s_rivals.animation.json' % name)
            with open(path, 'w') as f:
                json.dump({'format_version': '1.8.0', 'animations': made}, f, separators=(',', ':'))
                f.write('\n')
            print(os.path.relpath(path, OUT), os.path.getsize(path) // 1024, 'KiB', len(made), 'clips')
    print('BAD ' + repr(bad) if bad else 'ok')
    return 1 if bad else 0


if __name__ == '__main__':
    sys.exit(main())
