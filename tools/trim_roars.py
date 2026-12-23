#!/usr/bin/env python3
"""
Ends Minus Zero's three roars where he's done roaring. The add-on's clips run on for 2 to 9 seconds of him standing
there breathing once his jaws have shut and he's settled, and he's rooted (and shows no walk) for as long as the clip
lasts: that was the long pause after them. Run after retarget_bedrock.py; running it again changes nothing.
"""
import bisect
import json
import os

PATH = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/godzillaminusone/animations/entity/godzilla_minus_zero.animation.json')
# seconds: GodzillaMinusZeroEntity.ROAR_LENGTHS are these in ticks
ENDS = {'animation.gojira.roar_1': 7.0, 'animation.gojira.roar_2': 8.25, 'animation.gojira.roar_3': 8.25}


def value(v):
    return v.get('post', v.get('vector')) if isinstance(v, dict) else v


def vec(v):
    v = value(v)
    return value(v) if isinstance(v, dict) else v


def trim(channel, end):
    if not isinstance(channel, dict) or 'vector' in channel:
        return channel
    keys = sorted(channel, key=float)
    times = [float(k) for k in keys]
    if times[-1] <= end:
        return channel
    i = bisect.bisect_right(times, end)
    kept = {k: channel[k] for k, t in zip(keys, times) if t <= end}
    if i and times[i - 1] < end:
        u = (end - times[i - 1]) / (times[i] - times[i - 1])
        a, b = vec(channel[keys[i - 1]]), vec(channel[keys[i]])
        kept['%.4f' % end] = [round(x + (y - x) * u, 4) for x, y in zip(a, b)]
    return kept


def main():
    raw = open(PATH).read()
    data = json.loads(raw)
    for name, end in ENDS.items():
        clip = data['animations'][name]
        if clip['animation_length'] <= end:
            continue
        for bone in clip['bones'].values():
            for channel in list(bone):
                bone[channel] = trim(bone[channel], end)
        print(name, clip['animation_length'], '->', end)
        clip['animation_length'] = end
    indent = 1 if raw.startswith('{\n "') else 2 if raw.startswith('{\n  ') else None
    with open(PATH, 'w') as f:
        json.dump(data, f, **({'indent': indent} if indent else {'separators': (',', ':') if '": ' not in raw[:200] else (', ', ': ')}))
        if raw.endswith('\n'):
            f.write('\n')


main()
