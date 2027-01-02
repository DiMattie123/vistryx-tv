# Made by DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
# Downloads what the tests need into test/.cache, from Google's mirror of Maven Central.
# python3 test/get.py                 for the tests on Android 14 and 15 (about 650 MB)
# python3 test/get.py 8 10 12 13      also for these Android versions (94 to 248 MB each); choose from ANDROID below
# Every file has to match test/checksums.txt. Ends with an error if a file is missing or different.
import hashlib,os,re,sys,urllib.request,xml.etree.ElementTree as E
from concurrent.futures import ThreadPoolExecutor
M='https://maven-central.storage-download.googleapis.com/maven2/'
# Android version: its file, and the Robolectric that can imitate it. Each Robolectric only accepts exactly the file it knows.
ANDROID={'8':('8.0.0_r4-robolectric-r1-i7','4.14.1'),'10':('10-robolectric-5803371-i7','4.14.1'),'12':('12-robolectric-7732740-i7','4.14.1'),
         '13':('13-robolectric-9030017-i7','4.14.1'),'14':('14-robolectric-10818077-i7','4.14.1'),'15':('15-robolectric-12650502-i7','4.14.1'),
         '16':('16-robolectric-13921718-i7','4.16'),'17':('17-robolectric-16653203-i7','4.18')}
# Libraries that a Robolectric needs, but names without a version.
ALSO={'4.18':[('org.bouncycastle','bcprov-jdk18on','1.86'),('com.google.guava','failureaccess','1.0.3')]}
HERE=os.path.dirname(os.path.abspath(__file__))
CACHE=os.path.join(HERE,'.cache')
errors=[]

def path(gr,a,v,ext): return f"{gr.replace('.','/')}/{a}/{v}/{a}-{v}.{ext}"

def walk(seen,gr,a,v):
    """Collects a library and everything it needs."""
    # test/stubs takes the place of androidx, which is not on Maven Central.
    if (gr,a) in seen or gr.startswith('androidx'): return
    seen[(gr,a)]=v
    try:
        with urllib.request.urlopen(M+path(gr,a,v,'pom'),timeout=100) as r: pom=r.read()
        root=E.fromstring(re.sub(rb'xmlns="[^"]+"',b'',pom,count=1))
    except Exception as e: errors.append(f'{gr}:{a}:{v}: {e}'); return
    for d in root.findall('dependencies/dependency'):
        if (d.findtext('scope') or 'compile') in ('test','provided','system') or d.findtext('optional')=='true': continue
        dv=d.findtext('version')
        if not dv or '$' in dv: continue # the version is in a parent file: not needed, or in ALSO
        walk(seen,d.findtext('groupId'),d.findtext('artifactId'),dv)

def sha(f):
    h=hashlib.sha256()
    with open(f,'rb') as i:
        for b in iter(lambda:i.read(1<<20),b''): h.update(b)
    return h.hexdigest()

def download(job):
    folder,gr,a,v=job; name=f'{a}-{v}.jar'; out=os.path.join(CACHE,folder,name); part=out+'.part'
    good=SUMS.get(name)
    if os.path.exists(out) and sha(out)==good: return
    try:
        # Only a complete and correct file gets its real name, so stopping halfway does no harm.
        with urllib.request.urlopen(M+path(gr,a,v,'jar'),timeout=100) as r, open(part,'wb') as o:
            for b in iter(lambda:r.read(1<<20),b''): o.write(b)
        got=sha(part)
        if got!=good: raise ValueError(f'wrong checksum {got}' if good else f'not in test/checksums.txt, which needs: {got}  {name}')
        os.replace(part,out)
    except Exception as e:
        errors.append(f'{name}: {e}')
        if os.path.exists(part): os.remove(part)

want=sys.argv[1:]
if set(want)-set(ANDROID): sys.exit('Choose from Android '+', '.join(ANDROID))
want=['14','15']+[w for w in want if w not in ('14','15')]
with open(os.path.join(HERE,'checksums.txt'),encoding='utf-8') as f:
    SUMS={n:s for s,n in (l.split() for l in f if l.strip() and not l.startswith('#'))}

# All Android files are in lib. Robolectric 4.14.1 is there too; the newer ones have a folder of their own.
jobs={('lib','org.robolectric','android-all','14-robolectric-10818077')}
for w in want:
    jobs.add(('lib','org.robolectric','android-all-instrumented',ANDROID[w][0]))
for r in {ANDROID[w][1] for w in want}:
    seen={}
    for lib in [('org.robolectric','robolectric',r),('junit','junit','4.13.2'),('org.hamcrest','hamcrest-core','1.3')]+ALSO.get(r,[]): walk(seen,*lib)
    jobs|={('lib' if r=='4.14.1' else 'lib-'+r,g,a,v) for (g,a),v in seen.items()}
for folder in {j[0] for j in jobs}: os.makedirs(os.path.join(CACHE,folder),exist_ok=True)
with ThreadPoolExecutor(8) as pool: list(pool.map(download,sorted(jobs)))
if errors: sys.exit('Not complete:\n'+'\n'.join(errors))
print('Complete: Android '+', '.join(sorted(want,key=int)))
