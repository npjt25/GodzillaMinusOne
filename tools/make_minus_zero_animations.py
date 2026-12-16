#!/usr/bin/env python3
"""
Builds Godzilla Minus Zero's animation file from Minus One's.

    python3 tools/make_minus_zero_animations.py

Writes animations/entity/godzilla_minus_zero.animation.json: every one of Minus One's animations as it is (he moves as
Minus One does), plus two that are his alone:

animation.gojira.charge_zero -- his atomic breath with a second blast in it. Minus One's charge up to the end of his
    beam, where it holds for 6 s more (the beam goes on flickering as it does). His first charge is his middle row of
    plates' (down the middle of his back from his shoulders, and all his tail's, the plates either side of each
    of its own with it, T12_side ... T22_side, tools/make_minus_zero.py): they punch up and light as Minus One's do, and
    slam down as he fires. The two rows either side of it on his back (SIDE_ROWS: from his hips up to his neck, in a V
    seen from above) stay down and dark through it; they're his second charge: in those 6 s, as their glow comes up
    (the renderer: the middle row's dimmed out 2 s after the first explosion; these lit over the 2 s after that), they
    punch up a pair at a time from his hips up to his neck (SIDE_STEP apart) and slam down as he fires his second laser
    (GodzillaEntity.SURGE_TICK), with the jolt of his first, while the middle row stays down. His sounds: charged again
    as they light up, then his second beam firing. All that came after the beam in Minus One's (the beam dying out, the
    roar) comes 6 s later.

animation.gojira.tail_strike -- the tail strike: the tip of his tail's plate (T22) punches up and glows (the renderer's
    tail-tip glow, GodzillaEntity's DATA_TAIL_GLOW) for 1 s, then spin_whip as Minus One does it, 1 s later; the plate
    goes back down once the whip is over. His sounds: the plate punching up, then his tail swinging round.

animation.gojira.tail_strike_glow -- the tail strike's start when it ends in the add-on's tail swipe (Config
    minusZeroTailSwipe): only T22, punched up (as in tail_strike) and held for STRIKE_GLOW s (GodzillaEntity.
    STRIKE_GLOW_TICKS), his body as it was; then the tail swipe (TailWhip) comes round, the plate held up and lit through
    it (GodzillaMinusZeroModel, while DATA_TAIL_GLOW is on). Its sound: the plate punching up.

animation.gojira.lifted -- held up off the ground by King Ghidorah (seized in his talons, or hauled up by his lift's
    beams): a suspended, backward-arched struggle. His upper body is what's held up: his torso tilted back, chest and
    belly pushed up and bared; his head tipped back, jaws open; his arms flung out from his chest, elbows bent, claws
    open; his legs loose, knees bent, spread unevenly, kicking; his tail trailing below and behind him, its weight
    dragging. It loops (STRUGGLE_LENGTH s), everything off balance and thrashing out of step (his tail a beat behind his
    hips: the lag of the weight hanging off him).

The game reads the times in GodzillaEntity (BEAM_START_TICK, CHARGE_BLAST_TICK, SURGE_TICK, SECOND_BEAM_END_TICK,
Attack.TAIL_STRIKE) and GodzillaRenderer (FIRE, FIRST_BLAST, DIMMED, SURGE): they have to agree with the ones here.
"""
import copy
import math
import json
import os
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets',
                    'godzillaminusone', 'animations', 'entity')
SOURCE = os.path.join(ROOT, 'godzilla.animation.json')
TARGET = os.path.join(ROOT, 'godzilla_minus_zero.animation.json')

PLATES = ['T'] + ['T%d' % i for i in range(2, 23)]

# --- the second blast (GodzillaEntity: BEAM_START_TICK 304 = renderer FIRE 14.92 s)
HOLD_AT = 18.9583           # Minus One's beam at its last full flicker (it dies out from 19.125 s)
EXTRA = 6.0                 # SECOND_BEAM_END_TICK - BEAM_END_TICK = 120 ticks
FIRE = 14.9167              # his first laser (and the plates' first slam: 14.9167 -> 15.0 -> 15.125)
SURGE = FIRE + EXTRA        # his second (SURGE_TICK 424: 120 ticks after the first)
DIMMED = 18.92              # renderer DIMMED: his plates' glow at its lowest, coming back from here
PLATE_UP = [0.0, 3.0, 4.0]  # the plates up, as in Minus One's charge
# his tail's plates with plates either side of them on bones of their own (T12_side ...): they go with their plate
FLANKED = ['T12', 'T15', 'T16', 'T17', 'T18', 'T19', 'T20', 'T21', 'T22']
# his second charge's plates, the two rows either side of his middle one on his back, a pair at a time in the order
# they punch up, from his hips to his neck (GodzillaMinusZeroRenderer's SIDE_ROWS and SIDE_STEP, for their glow, have
# to agree)
SIDE_ROWS = [('T8', 'T9'), ('T5', 'T6'), ('T2', 'T3'), ('T10', 'T11')]
SIDE_STEP = 0.3             # seconds between one pair and the next
SIDE_RISE = 0.25            # seconds each takes to punch up
FLICKER = 0.041667          # the beam's flicker (its bone B alternates every 1/24 s)

# his own sounds (registry.ModSounds; the mod author's): charged again as his plates light up the second time, ending
# as he fires (the sound is 0.54 s long); his second beam firing
CHARGED_AGAIN = SURGE - 0.6
CHARGED_AGAIN_SOUND = 'godzilla_minus_zero.charged_2nd_time'
SECOND_FIRE_SOUND = 'godzilla_minus_zero.2nd_fire_beam'

# --- the tail strike
WINDUP = 1.0                # T22 up and glowing before the spin (Attack.TAIL_STRIKE: 20 ticks more than SPIN)
TIP_UP_SOUND = 'godzilla_minus_zero.dorsal_fin_punch_up'   # as T22 punches up and lights
SWING = 0.8                 # the tail whip's sound (godzilla_tail_whip.ogg): its crack 1.05 s in, on the blow (1.85 s)
SWING_SOUND = 'godzilla.tail_whip'
TIP_UP = [0.0, 5.25, 7.0]   # T22's punch: higher than the charge's
TIP_OVERSHOOT = [0.0, 6.3, 8.4]


def t(x):
    return '%.4f' % x


def vec(value):
    """A keyframe's value as a vector (the one it leaves at: 'post', else 'pre')."""
    if isinstance(value, dict):
        return list(value.get('post', value.get('pre')))
    return list(value)


def vec_in(value):
    """A keyframe's value as a vector (the one it arrives at: 'pre', else 'post')."""
    if isinstance(value, dict):
        return list(value.get('pre', value.get('post')))
    return list(value)


def keys(channel):
    return sorted(channel.keys(), key=float)


def sample(channel, time):
    """A channel's value at a time (linear between its keyframes, which is what a hold needs)."""
    if not isinstance(channel, dict):
        return list(channel)
    ks = keys(channel)
    if time <= float(ks[0]):
        return vec_in(channel[ks[0]])
    for a, b in zip(ks, ks[1:]):
        if float(a) <= time <= float(b):
            va, vb = vec(channel[a]), vec_in(channel[b])
            f = (time - float(a)) / (float(b) - float(a)) if float(b) > float(a) else 0.0
            return [round(x + (y - x) * f, 4) for x, y in zip(va, vb)]
    return vec(channel[ks[-1]])


def sort_channel(channel):
    return {k: channel[k] for k in keys(channel)}


def shift(events, after, by):
    """Keyframed events (sounds, particles) after a time, later."""
    out = {}
    for k in keys(events):
        out[t(float(k) + by) if float(k) > after else k] = events[k]
    return out


def charge_zero(charge):
    anim = copy.deepcopy(charge)
    anim['animation_length'] = round(charge['animation_length'] + EXTRA, 4)
    for name, bone in anim['bones'].items():
        for kind, channel in list(bone.items()):
            if not isinstance(channel, dict):
                continue  # a constant: the same all the way through
            held = sample(channel, HOLD_AT)
            out = {}
            for k in keys(channel):
                time = float(k)
                out[t(time + EXTRA) if time > HOLD_AT + 1e-4 else k] = channel[k]
            if name == 'B':
                # the beam goes on as it was, flickering: its keyframes alternate, every 1/24 s
                flick = [k for k in keys(channel) if float(k) <= HOLD_AT + 1e-4][-2:]
                steps = int(round(EXTRA / FLICKER))
                for i in range(1, steps + 1):
                    out[t(HOLD_AT + i * FLICKER)] = copy.deepcopy(channel[flick[(i + 1) % 2]])
            else:
                if t(HOLD_AT) not in out and not any(abs(float(k) - HOLD_AT) < 1e-3 for k in out):
                    out[t(HOLD_AT)] = held
                out[t(HOLD_AT + EXTRA)] = held
            if name in PLATES and kind == 'position':
                # (the middle row stays down through his second charge: it's the rows either side of it that rise)
                assert held == [0.0, 0.0, 0.0] or held == [0, 0, 0], (name, held)
            if name == 'Body' and kind == 'rotation':
                # the jolt of his second laser
                body = vec(out[t(HOLD_AT + EXTRA)])
                out[t(SURGE)] = body
                out[t(SURGE + 0.0833)] = [body[0] + 5.0, body[1], body[2]]
                out[t(SURGE + 0.375)] = body
            bone[kind] = sort_channel(out)
    # his tail's flanking plates: up and down with their plate in his first charge, his middle row's
    for plate in FLANKED:
        anim['bones'][plate + '_side'] = copy.deepcopy(anim['bones'][plate])
    # the rows either side of his middle one on his back: down through his first charge; punching up a pair at a time as
    # their glow comes up, from his hips to his neck, then down with his second laser (as the middle row with his first)
    for i, pair in enumerate(SIDE_ROWS):
        up = DIMMED + 0.05 + i * SIDE_STEP
        for plate in pair:
            source = charge['bones'][plate]['position']
            raised = sample(source, 10.42)          # (as far as Minus One's go up)
            slam = sample(source, 15.0)             # (and down, as he fires)
            assert raised[1] > 2.0, (plate, raised)
            anim['bones'][plate] = {'position': sort_channel({
                t(0.0): [0.0, 0.0, 0.0],
                t(up): [0.0, 0.0, 0.0],
                t(up + SIDE_RISE * 0.6): [round(v * 1.15, 3) for v in raised],   # (overshooting)
                t(up + SIDE_RISE): list(raised),
                t(SURGE): list(raised),
                t(SURGE + 0.0833): list(slam),
                t(SURGE + 0.2083): [0.0, 0.0, 0.0],
            })}
    for kind in ('sound_effects', 'particle_effects'):
        if kind in anim:
            anim[kind] = shift(anim[kind], HOLD_AT, EXTRA)
    # his sounds: charged again, and his second beam firing
    sounds = anim['sound_effects']
    sounds[t(CHARGED_AGAIN)] = {'effect': CHARGED_AGAIN_SOUND}
    sounds[t(SURGE)] = {'effect': SECOND_FIRE_SOUND}
    anim['sound_effects'] = sort_channel(sounds)
    # the smoke from his mouth as his second laser fires, as with his first
    smoke = anim['particle_effects']
    for k in [k for k in list(smoke) if FIRE - 0.01 < float(k) < FIRE + 0.01]:
        smoke[t(float(k) + EXTRA)] = copy.deepcopy(smoke[k])
    anim['particle_effects'] = sort_channel(smoke)
    return anim


def tail_strike(spin):
    anim = copy.deepcopy(spin)
    anim['animation_length'] = round(spin['animation_length'] + WINDUP, 4)
    for name, bone in anim['bones'].items():
        for kind, channel in list(bone.items()):
            if not isinstance(channel, dict):
                continue
            start = sample(channel, 0.0)
            out = {t(0.0): start}
            for k in keys(channel):
                out[t(float(k) + WINDUP)] = channel[k]
            bone[kind] = sort_channel(out)
    for kind in ('sound_effects', 'particle_effects'):
        if kind in anim:
            anim[kind] = shift(anim[kind], -1.0, WINDUP)
    # the plate at the tip of his tail punching up (and lighting), then the whoosh of his tail swung round
    sounds = anim.setdefault('sound_effects', {})
    sounds[t(0.0)] = {'effect': TIP_UP_SOUND}
    sounds[t(SWING)] = {'effect': SWING_SOUND}
    anim['sound_effects'] = sort_channel(sounds)
    end = anim['animation_length']
    anim['bones']['T22'] = {'position': {
        t(0.0): [0.0, 0.0, 0.0],
        t(0.1667): list(TIP_OVERSHOOT),
        t(0.2917): list(TIP_UP),
        t(end - 0.35): list(TIP_UP),
        t(end - 0.1): [0.0, 0.0, 0.0],
    }}
    return anim


STRIKE_GLOW = 1.0           # GodzillaEntity.STRIKE_GLOW_TICKS / 20


def tail_strike_glow():
    """The plate at the tip of his tail punched up and lit, held, before the tail swipe of his tail strike."""
    return {'animation_length': STRIKE_GLOW, 'bones': {'T22': {'position': {
        t(0.0): [0.0, 0.0, 0.0],
        t(0.1667): list(TIP_OVERSHOOT),
        t(0.2917): list(TIP_UP),
        t(STRIKE_GLOW): list(TIP_UP),
    }}}, 'sound_effects': {t(0.0): {'effect': TIP_UP_SOUND}}}


# --- held up by King Ghidorah: his struggle (a loop)
STRUGGLE_LENGTH = 1.6
# bone: (rest of the pose, its swing either way, how far out of step: a fraction of the loop) -- rotations, degrees
STRUGGLE = {
    # his torso tilted back, chest and belly pushed up and bared (he's held up by it: his hips hang below and behind)
    'Body': ([-30.0, 0.0, 0.0], [4.0, 6.0, 5.0], 0.0),
    'Metalbody': ([-8.0, 0.0, 0.0], [3.0, 0.0, 2.0], 0.1),
    'Chest': ([-10.0, 0.0, 0.0], [4.0, 3.0, 0.0], 0.15),
    # his head tipped back, jaws open (snapping)
    'Neck': ([-14.0, 0.0, 0.0], [4.0, 6.0, 0.0], 0.2),
    'neck2': ([-8.0, 0.0, 0.0], [3.0, 4.0, 0.0], 0.25),
    'Head': ([-24.0, 0.0, 0.0], [6.0, 8.0, 4.0], 0.3),
    'Jew': ([34.0, 0.0, 0.0], [8.0, 0.0, 0.0], 0.55),
    # his arms flung out from his chest, elbows bent, claws open, clawing at the air
    'Right_arm': ([22.0, 0.0, 70.0], [14.0, 6.0, 12.0], 0.05),
    'bone': ([-55.0, 0.0, 0.0], [15.0, 0.0, 0.0], 0.2),
    'bone2': ([-15.0, 0.0, 15.0], [10.0, 0.0, 0.0], 0.3),
    'Finger': ([-30.0, 0.0, 0.0], [10.0, 0.0, 0.0], 0.4),
    'bone3': ([-30.0, 0.0, 0.0], [10.0, 0.0, 0.0], 0.4),
    'Left_arm': ([22.0, 0.0, -70.0], [14.0, 6.0, 12.0], 0.55),
    'bone4': ([-55.0, 0.0, 0.0], [15.0, 0.0, 0.0], 0.7),
    'bone5': ([-15.0, 0.0, -15.0], [10.0, 0.0, 0.0], 0.8),
    'Finger2': ([-30.0, 0.0, 0.0], [10.0, 0.0, 0.0], 0.9),
    'bone6': ([-30.0, 0.0, 0.0], [10.0, 0.0, 0.0], 0.9),
    # his legs loose, hanging below his hips and trailing back, knees bent, spread unevenly, kicking out of step
    'Leg': ([32.0, 0.0, 12.0], [14.0, 0.0, 5.0], 0.0),
    'Leg_bone': ([28.0, 0.0, 0.0], [14.0, 0.0, 0.0], 0.12),
    'Foot': ([28.0, 0.0, 0.0], [10.0, 0.0, 0.0], 0.2),
    'Leg2': ([16.0, 0.0, -22.0], [16.0, 0.0, 6.0], 0.45),
    'Leg_bone2': ([45.0, 0.0, 0.0], [16.0, 0.0, 0.0], 0.57),
    'Foot2': ([30.0, 0.0, 0.0], [10.0, 0.0, 0.0], 0.65),
    # his tail trailing below and behind him, its weight dragging it down: each length a beat behind the one before
    'bone11': ([-6.0, 0.0, 0.0], [3.0, 7.0, 0.0], 0.15),
    'bone13': ([-6.0, 0.0, 0.0], [3.0, 7.0, 0.0], 0.25),
    'bone14': ([-5.0, 0.0, 0.0], [3.0, 7.0, 0.0], 0.35),
    'bone16': ([-4.0, 0.0, 0.0], [3.0, 8.0, 0.0], 0.45),
    'bone17': ([-3.0, 0.0, 0.0], [3.0, 8.0, 0.0], 0.55),
    'bone18': ([-3.0, 0.0, 0.0], [3.0, 9.0, 0.0], 0.65),
}
STRUGGLE_KEYS = 8           # keyframes round the loop


def lifted():
    """His struggle held up by King Ghidorah: each bone's pose, swinging round it (a sine, out of step), looping."""
    bones = {}
    for name, (rest, swing, phase) in STRUGGLE.items():
        channel = {}
        for i in range(STRUGGLE_KEYS + 1):
            time = STRUGGLE_LENGTH * i / STRUGGLE_KEYS
            w = math.sin(2.0 * math.pi * (i / STRUGGLE_KEYS - phase))
            # (side to side and twisting a half-step behind the up and down: thrashing, not just nodding)
            w2 = math.sin(2.0 * math.pi * (i / STRUGGLE_KEYS - phase - 0.25))
            value = [round(rest[0] + swing[0] * w, 3), round(rest[1] + swing[1] * w2, 3), round(rest[2] + swing[2] * w2, 3)]
            channel[t(time)] = {'post': value, 'lerp_mode': 'catmullrom'}
        bones[name] = {'rotation': channel}
    return {'loop': True, 'animation_length': STRUGGLE_LENGTH, 'bones': bones}


def pose_grapple():
    """His pose in the grapple statues with King Ghidorah (entity.GodzillaStatueEntity.Stance.GRAPPLE and GRAPPLE_ROAR):
    from tools/grapple_pose.py (as last worked on in Blockbench, if it has been)."""
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import grapple_pose
    bones = {name: {c: [round(v, 3) for v in values] for c, values in channels.items()}
             for name, channels in grapple_pose.zero_channels().items()}
    return {'loop': True, 'animation_length': 1.0, 'bones': bones}


def main():
    with open(SOURCE) as f:
        data = json.load(f)
    animations = data['animations']
    animations['animation.gojira.charge_zero'] = charge_zero(animations['animation.gojira.charge'])
    animations['animation.gojira.tail_strike'] = tail_strike(animations['animation.gojira.spin_whip'])
    animations['animation.gojira.tail_strike_glow'] = tail_strike_glow()
    animations['animation.gojira.lifted'] = lifted()
    animations['animation.gojira.pose_grapple'] = pose_grapple()
    with open(TARGET, 'w') as f:
        json.dump(data, f, separators=(',', ':'))
        f.write('\n')
    print('wrote', TARGET, len(animations), 'animations')


if __name__ == '__main__':
    main()
