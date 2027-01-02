# Made by DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
# Downloads what the tests need into test/.cache/lib, from Google's mirror of Maven Central, or from Maven Central itself if the mirror doesn't have a file (yet).
# python3 test/download_libraries.py                   for the tests on Android 14 and 17 (about 750 MB)
# python3 test/download_libraries.py 8 10 12 13 15 16  also for these Android versions (94 to 220 MB each); choose from ANDROID below
# Every file has to match test/checksums.txt. Ends with an error if a file is missing or different.
import hashlib,os,re,sys,urllib.request,xml.etree.ElementTree as E
from concurrent.futures import ThreadPoolExecutor
PLACES=['https://maven-central.storage-download.googleapis.com/maven2/','https://repo1.maven.org/maven2/']
# Android version: its file. Robolectric only accepts exactly the files it knows, so a newer Robolectric can need other ones.
ANDROID={'8':'8.0.0_r4-robolectric-r1-i7','10':'10-robolectric-5803371-i7','12':'12-robolectric-7732740-i7','13':'13-robolectric-9030017-i7',
         '14':'14-robolectric-10818077-i7','15':'15-robolectric-14663667-2-i7','16':'16-robolectric-13921718-2-i7','17':'17-robolectric-16653203-i7'}
# Robolectric, and the libraries that it needs but names without a version.
LIBRARIES=[('org.robolectric','robolectric','4.19'),('junit','junit','4.13.2'),('org.hamcrest','hamcrest-core','1.3'),
           ('org.bouncycastle','bcprov-jdk18on','1.87'),('com.google.guava','failureaccess','1.0.3')]
HERE=os.path.dirname(os.path.abspath(__file__))
CACHE=os.path.join(HERE,'.cache','lib')
errors=[]

def path(gr,a,v,ext): return f"{gr.replace('.','/')}/{a}/{v}/{a}-{v}.{ext}"

def fetch(p,use):
    """Opens a file at the first place that can give it, and passes it to use."""
    for m in PLACES:
        try:
            with urllib.request.urlopen(m+p,timeout=100) as r: return use(r)
        except Exception:
            if m==PLACES[-1]: raise

def walk(seen,gr,a,v):
    """Collects a library and everything it needs."""
    # test/helpers/stubs takes the place of androidx, which is not on Maven Central.
    if (gr,a) in seen or gr.startswith('androidx'): return
    seen[(gr,a)]=v
    try:
        pom=fetch(path(gr,a,v,'pom'),lambda r:r.read())
        root=E.fromstring(re.sub(rb'xmlns="[^"]+"',b'',pom,count=1))
    except Exception as e: errors.append(f'{gr}:{a}:{v}: {e}'); return
    for d in root.findall('dependencies/dependency'):
        if (d.findtext('scope') or 'compile') in ('test','provided','system') or d.findtext('optional')=='true': continue
        dv=d.findtext('version')
        if not dv or '$' in dv: continue # the version is in a parent file: not needed, or in LIBRARIES
        walk(seen,d.findtext('groupId'),d.findtext('artifactId'),dv)

def sha(f):
    h=hashlib.sha256()
    with open(f,'rb') as i:
        for b in iter(lambda:i.read(1<<20),b''): h.update(b)
    return h.hexdigest()

def download(job):
    gr,a,v=job; name=f'{a}-{v}.jar'; out=os.path.join(CACHE,name); part=out+'.part'
    good=SUMS.get(name)
    def save(r):
        with open(part,'wb') as o:
            for b in iter(lambda:r.read(1<<20),b''): o.write(b)
    if os.path.exists(out) and sha(out)==good: return
    try:
        # Only a complete and correct file gets its real name, so stopping halfway does no harm.
        fetch(path(gr,a,v,'jar'),save)
        got=sha(part)
        if got!=good: raise ValueError(f'wrong checksum {got}' if good else f'not in test/checksums.txt, which needs: {got}  {name}')
        os.replace(part,out)
    except Exception as e:
        errors.append(f'{name}: {e}')
        if os.path.exists(part): os.remove(part)

want=sys.argv[1:]
if set(want)-set(ANDROID): sys.exit('Choose from Android '+', '.join(ANDROID))
# 17 is the newest, which TvTest and PhoneTest run on; 14 is the version the apps are made for (target 34).
want=['14','17']+[w for w in want if w not in ('14','17')]
with open(os.path.join(HERE,'checksums.txt'),encoding='utf-8') as f:
    SUMS={n:s for s,n in (l.split() for l in f if l.strip() and not l.startswith('#'))}

jobs={('org.robolectric','android-all','14-robolectric-10818077')}|{('org.robolectric','android-all-instrumented',ANDROID[w]) for w in want}
seen={}
for lib in LIBRARIES: walk(seen,*lib)
jobs|={(g,a,v) for (g,a),v in seen.items()}
os.makedirs(CACHE,exist_ok=True)
with ThreadPoolExecutor(8) as pool: list(pool.map(download,sorted(jobs)))
if errors: sys.exit('Not complete:\n'+'\n'.join(errors))
# run_tests.sh uses every library in this folder, so an older version may not stay next to the new one.
for name in os.listdir(CACHE):
    if name.endswith('.jar') and name not in SUMS: os.remove(os.path.join(CACHE,name))
print('Complete: Android '+', '.join(sorted(want,key=int)))
