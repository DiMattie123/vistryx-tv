# Gemaakt door DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
"""Heeft elke tekst een vertaling? python3 -I test/check_translations.py [ontbrekend]: stopt met een fout als er iets ontbreekt of niet klopt."""
import re, glob, sys, os
os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
LIT = r'"(?:[^"\\\n]|\\.)*"'
def body(m): return ''.join(p[1:-1] for p in re.findall(LIT, m)).replace('\\"', '"')
def keys(files, extra):
    out = []
    for f in sorted(files):
        s = re.sub(r'(?m)^\s*(//|\*|/\*).*$', '', open(f, encoding='utf-8').read())
        for m in re.finditer(r'(?<![\w])t\(\s*(' + LIT + r'(?:\s*\+\s*' + LIT + r')*)\s*[,)]', s): out.append(body(m.group(1)))
        # vaste lijsten worden pas bij het tonen vertaald
        for m in re.finditer(r'static final String\[\] (\w+) = \{(.*?)\};', s, re.S):
            if m.group(1) in LISTS and 'PadView' not in f: out += [x[1:-1] for x in re.findall(LIT, m.group(2))]
    for f in extra:
        for l in open(f, encoding='utf-8'):
            l = l.rstrip('\n')
            if l.count('=') == 2 and not l.startswith('#'): out += [x.strip() for x in l.split('=')[1:]]
    return list(dict.fromkeys(k for k in out if re.search('[A-Za-z]{2}', k)))
LISTS = 'NAMES ABOUT ACTIONS LABELS SHORT SECTIONS CURVES STRENGTHS THEMES  EFFECT_NAMES TILES  TABS ROWS LOOKS APPS'.split()
SHARED = [f for f in glob.glob('shared/dimattie123/vistryx/link/*.java') if not f.endswith('/Language.java')]
SETS = {'assets/translations.txt': (glob.glob('src/dimattie123/vistryx/**/*.java', recursive=True) + SHARED, ['assets/ambient/index.txt', 'assets/controls/index.txt']),
        'phone/assets/translations.txt': (glob.glob('phone/src/dimattie123/vistryx/remote/*.java') + SHARED, []),
        'sim/assets/translations.txt': (glob.glob('sim/src/dimattie123/vistryx/launcher/*.java'), [])}
bad = 0
for target, (files, extra) in SETS.items():
    have = {}
    if os.path.exists(target):
        for n, l in enumerate(open(target, encoding='utf-8'), 1):
            if l.startswith('#') or l == '\n': continue
            p = l.rstrip('\n').split('\t')
            if len(p) != 5: print(f'{target}:{n}: geen vijf talen'); bad += 1; continue
            have[p[0]] = p
            for x in p[1:]:
                if not x.strip() or re.findall(r'\{\d\}', p[0]) != re.findall(r'\{\d\}', x) and sorted(re.findall(r'\{\d\}', p[0])) != sorted(re.findall(r'\{\d\}', x)) or (p[0][:1] == ' ') != (x[:1] == ' ') and x[:1] not in ':,.' or (p[0][-1:] == ' ') != (x[-1:] == ' '):
                    print(f'{target}:{n}: leeg, spatie of {{0}} klopt niet: {x!r}'); bad += 1
    for k in keys(files, extra):
        if k not in have:
            bad += 1; print(k if len(sys.argv) > 1 else f'{target}: geen vertaling voor "{k}"')
sys.exit(bad > 0)
