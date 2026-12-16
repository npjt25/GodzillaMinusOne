"""Writes docs/v0.2.0/CONFIGURATION.md from Config.java (godzillaminusone-common.toml) and ClientConfig.java
(godzillaminusone-client.toml): every setting, its section, default, range and comment, the ones new since 0.1.0
marked (pass the 0.1.0 Config.java and ClientConfig.java to compare against).

    python3 tools/make_config_docs.py [OLD_Config.java OLD_ClientConfig.java]
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, 'src', 'main', 'java', 'com', 'npjt25', 'godzillaminusone')
OUT = os.path.join(ROOT, 'docs', 'v0.2.0', 'CONFIGURATION.md')
SECTIONS = {}
STRING = re.compile(r'"((?:[^"\\]|\\.)*)"')


def entries(text):
    """[(section path, key, kind, args, comment)] in the order they're defined."""
    out = []
    path = []
    # statements: what lies between semicolons (strings kept whole)
    for stmt in re.split(r';(?=(?:[^"]*"[^"]*")*[^"]*$)', text):
        for m in re.finditer(r'\.\s*(push|pop)\s*\(\s*(?:"([^"]*)")?\s*\)', stmt):
            if m.group(1) == 'push':
                path.append(m.group(2))
                c = re.search(r'\.comment\s*\((.*?)\)\s*\.\s*push', stmt, re.S)
                if c:
                    SECTIONS['.'.join(path)] = ' '.join(s.encode().decode('unicode_escape') for s in STRING.findall(c.group(1)))
            elif path:
                path.pop()
        d = re.search(r'\.\s*(define(?:InRange|Enum|List)?)\s*\(\s*"([^"]+)"\s*,(.*)\)\s*$', stmt, re.S)
        if not d:
            continue
        c = re.search(r'\.comment\s*\((.*?)\)\s*\.\s*(?:translation\s*\(.*?\)\s*\.\s*)?(?:worldRestart\s*\(\s*\)\s*\.\s*)?define',
                      stmt, re.S)
        comment = ' '.join(s.encode().decode('unicode_escape') for s in STRING.findall(c.group(1))) if c else ''
        out.append(('.'.join(path), d.group(2), d.group(1), ' '.join(d.group(3).split()), comment))
    return out


def args_of(kind, args):
    parts = [a.strip() for a in re.split(r',(?![^(]*\))', args)]
    if kind == 'defineInRange' and len(parts) >= 3:
        return parts[0], '%s to %s' % (parts[1], parts[2])
    return parts[0] if parts else '', ''


def table(title, file, toml, old):
    text = open(file).read()
    rows = entries(text)
    old_keys = {(p, k) for p, k, *_ in entries(open(old).read())} if old else None
    SECTIONS.clear()
    rows = entries(text)
    lines = ['## %s (`config/%s`)' % (title, toml), '']
    if SECTIONS:
        lines += ['Sections:', '']
        lines += ['- `%s`: %s' % (k, v) for k, v in SECTIONS.items()]
        lines += ['']
    lines += ['| Section | Setting | Default | Range | New in 0.2.0 | What it does |', '|---|---|---|---|---|---|']
    for path, key, kind, args, comment in rows:
        default, rng = args_of(kind, args)
        new = '' if old_keys is None else ('yes' if (path, key) not in old_keys else '')
        lines.append('| %s | `%s` | `%s` | %s | %s | %s |' % (path or '(top)', key, default.replace('|', '\\|'), rng, new,
                                                          comment.replace('|', '\\|').replace('\n', ' ')))
    return lines, len(rows), (0 if old_keys is None else sum(1 for p, k, *_ in rows if (p, k) not in old_keys))


def main():
    old = sys.argv[1:3] if len(sys.argv) >= 3 else (None, None)
    a, na, nna = table('Gameplay (server and single player)', os.path.join(SRC, 'Config.java'), 'godzillaminusone-common.toml', old[0])
    b, nb, nnb = table('This computer (client)', os.path.join(SRC, 'ClientConfig.java'), 'godzillaminusone-client.toml', old[1])
    head = ['# Godzilla Minus One 0.2.0: configuration', '',
            'Every setting, as written by tools/make_config_docs.py from the mod\'s own Config.java and ClientConfig.java '
            '(%d gameplay settings, %d client settings; %d and %d of them new in 0.2.0). Forge writes them, with these '
            'defaults, to the files named below the first time the game starts; the Mods screen\'s Config button edits '
            'the gameplay ones in game (their Pursuit & Encounters page among them). The /godzilla preset command sets '
            'several at once (see COMMANDS.md).' % (na, nb, nna, nnb), '']
    with open(OUT, 'w') as f:
        f.write('\n'.join(head + a + [''] + b) + '\n')
    print('wrote', OUT, na, nb, nna, nnb)


if __name__ == '__main__':
    main()
