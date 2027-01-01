# Gemaakt door DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
"""Checks the translation keys: python3 -I test/check_translations.py

Stops with an error if the code uses a key that does not exist, or if a line in a translations.txt is incomplete or wrong.
Keys that the code does not use are only listed."""
import re, glob, sys, os
os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
LANGUAGES = 'nl en fr es de'.split()
LIT = r'"(?:[^"\\\n]|\\.)*"'
KEY = re.compile(r'[a-z][A-Za-z0-9]*(\.[a-z][A-Za-z0-9]*)+')
# Fixed lists of keys in the code, looked up only when they are shown.
LISTS = 'NAMES ABOUT ACTIONS LABELS SECTIONS CURVES STRENGTHS THEMES TILES TABS ROWS LOOKS APPS'.split()

def used(files, extra):
    """Every text that the code looks up, with the file it is in."""
    out = {}
    for f in sorted(files):
        s = re.sub(r'(?m)^\s*(//|\*|/\*).*$', '', open(f, encoding='utf-8').read())
        found = [''.join(p[1:-1] for p in re.findall(LIT, m.group(1))) for m in re.finditer(r'(?<!\w)t\(\s*(' + LIT + r'(?:\s*\+\s*' + LIT + r')*)\s*[,)]', s)]
        for m in re.finditer(r'static final String\[\] (\w+) = \{(.*?)\};', s, re.S):
            if m.group(1) in LISTS and not f.endswith('/PadView.java'): found += [x[1:-1] for x in re.findall(LIT, m.group(2))]
        for k in found: out.setdefault(k, f)
    for f in extra: # file=name=explanation
        for l in open(f, encoding='utf-8'):
            l = l.rstrip('\n')
            if l.count('=') == 2 and not l.startswith('#'):
                for x in l.split('=')[1:]: out.setdefault(x.strip(), f)
    # Button names such as "A" are the same in every language and have no key.
    return {k: f for k, f in out.items() if re.search('[A-Za-z]{2}', k)}

SHARED = [f for f in glob.glob('shared/dimattie123/vistryx/link/*.java') if not f.endswith('/Language.java')]
SETS = {'assets/translations.txt': (glob.glob('src/dimattie123/vistryx/**/*.java', recursive=True) + SHARED, ['assets/ambient/index.txt', 'assets/controls/index.txt']),
        'phone/assets/translations.txt': (glob.glob('phone/src/dimattie123/vistryx/remote/*.java') + SHARED, []),
        'sim/assets/translations.txt': (glob.glob('sim/src/dimattie123/vistryx/launcher/*.java'), [])}
errors, everywhere = [], {}
for target, (files, extra) in SETS.items():
    have = set()
    for n, l in enumerate(open(target, encoding='utf-8'), 1):
        if l.startswith('#') or l == '\n': continue
        at, (key, *texts) = f'{target}:{n}', l.rstrip('\n').split('\t')
        if not KEY.fullmatch(key): errors.append(f'{at}: "{key}" is not a key like "battery.full"')
        if key in have: errors.append(f'{at}: {key} is in this file twice')
        have.add(key)
        if len(texts) != len(LANGUAGES): errors.append(f'{at}: {key} needs {len(LANGUAGES)} texts, one per language, and has {len(texts)}'); continue
        # The simulator merges the three files, so a key that is in more than one of them has to mean the same.
        if everywhere.setdefault(key, (at, texts))[1] != texts: errors.append(f'{at}: {key} has other texts than in {everywhere[key][0]}')
        first = texts[0]
        for language, x in zip(LANGUAGES, texts):
            if not x.strip(): errors.append(f'{at}: {key} has no text in {language}')
            elif sorted(re.findall(r'\{\d\}', first)) != sorted(re.findall(r'\{\d\}', x)): errors.append(f'{at}: {key} has other {{0}} or {{1}} in {language} than in {LANGUAGES[0]}')
            elif (first[:1] == ' ') != (x[:1] == ' ') and x[:1] not in ':,.' or (first[-1:] == ' ') != (x[-1:] == ' '): errors.append(f'{at}: {key} has another space at the start or end in {language} than in {LANGUAGES[0]}')
    need = used(files, extra)
    errors += [f'{f}: key "{k}" is not in {target}' for k, f in need.items() if k not in have]
    unused = sorted(have - set(need))
    if unused: print(f'{target}: not used in the code: {", ".join(unused)}')
for e in errors: print(e)
sys.exit(bool(errors))
