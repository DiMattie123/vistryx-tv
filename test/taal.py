# Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
"""Heeft elke tekst een vertaling? python3 -I test/taal.py [ontbrekend]: stopt met een fout als er iets ontbreekt of niet klopt."""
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
            if f.endswith('updatelog.txt'):
                if l[:2] in ('+ ', '* '): out.append(l[2:])
            elif l.count('=') == 2 and not l.startswith('#'): out += [x.strip() for x in l.split('=')[1:]]
    return list(dict.fromkeys(k for k in out if re.search('[A-Za-z]{2}', k)))
LISTS = 'NAMES ABOUT ACTIONS LABELS SHORT SECTIONS CURVES STRENGTHS THEMES VOLUMES VOLUMES_ABOUT EFFECT_NAMES TILES CHARGES CHARGES_ABOUT TABS ROWS KINDS LOOKS'.split()
SHARED = [f for f in glob.glob('gedeeld/be/dextv/link/*.java') if not f.endswith('Taal.java')]
SETS = {'assets/taal.txt': (glob.glob('src/be/dextv/**/*.java', recursive=True) + SHARED, ['assets/updatelog.txt', 'assets/geluid/index.txt', 'assets/bediening/index.txt']),
        'gsm/assets/taal.txt': (glob.glob('gsm/src/be/dextv/remote/*.java') + SHARED, ['gsm/assets/updatelog.txt'])}
bad = 0
for target, (files, extra) in SETS.items():
    have = {}
    if os.path.exists(target):
        for n, l in enumerate(open(target, encoding='utf-8'), 1):
            if l.startswith('#') or l == '\n': continue
            p = l.rstrip('\n').split('\t')
            if len(p) != 4: print(f'{target}:{n}: geen vier talen'); bad += 1; continue
            have[p[0]] = p
            for x in p[1:]:
                if not x.strip() or re.findall(r'\{\d\}', p[0]) != re.findall(r'\{\d\}', x) and sorted(re.findall(r'\{\d\}', p[0])) != sorted(re.findall(r'\{\d\}', x)) or (p[0][:1] == ' ') != (x[:1] == ' ') and x[:1] not in ':,.' or (p[0][-1:] == ' ') != (x[-1:] == ' '):
                    print(f'{target}:{n}: leeg, spatie of {{0}} klopt niet: {x!r}'); bad += 1
    for k in keys(files, extra):
        if k not in have:
            bad += 1; print(k if len(sys.argv) > 1 else f'{target}: geen vertaling voor "{k}"')
sys.exit(bad > 0)
