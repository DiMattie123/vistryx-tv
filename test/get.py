# Gemaakt door DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
# minimal resolver: pull poms+jars from Google's Maven Central mirror
import urllib.request,re,sys,os,xml.etree.ElementTree as E
from concurrent.futures import ThreadPoolExecutor
M='https://maven-central.storage-download.googleapis.com/maven2/'
R='4.14.1'
def g(p):
    return urllib.request.urlopen(M+p,timeout=100).read()
seen={}
def pom(g_,a,v): 
    return re.sub(rb'xmlns="[^"]+"',b'',g(f"{g_.replace('.','/')}/{a}/{v}/{a}-{v}.pom"),1)
def walk(gr,a,v):
    if (gr,a) in seen: return
    seen[(gr,a)]=v
    if gr.startswith('androidx') : return
    try: r=E.fromstring(pom(gr,a,v))
    except Exception as e: print('ERR',gr,a,v,e); return
    for d in r.findall('dependencies/dependency'):
        s=d.findtext('scope') or 'compile'
        if s in('test','provided','system') or d.findtext('optional')=='true': continue
        dv=d.findtext('version')
        if not dv or '$' in dv: print('SKIP',d.findtext('groupId'),d.findtext('artifactId'),dv);continue
        walk(d.findtext('groupId'),d.findtext('artifactId'),dv)
walk('org.robolectric','robolectric',R); walk('junit','junit','4.13.2'); walk('org.hamcrest','hamcrest-core','1.3')
fs=[(g_,a,v) for (g_,a),v in seen.items()]
fs+=[('org.robolectric','android-all','14-robolectric-10818077'),('org.robolectric','android-all-instrumented','14-robolectric-10818077-i7'),('org.robolectric','android-all-instrumented','15-robolectric-12650502-i7')]
LIB=os.path.join(os.path.dirname(os.path.abspath(__file__)),'.cache','lib')
os.makedirs(LIB,exist_ok=True)
def dl(t):
    gr,a,v=t; o=os.path.join(LIB,f'{a}-{v}.jar')
    if os.path.exists(o): return
    try: open(o,'wb').write(g(f"{gr.replace('.','/')}/{a}/{v}/{a}-{v}.jar"))
    except Exception as e: os.path.exists(o) and os.remove(o); return f'ERR {t} {e}'
for x in ThreadPoolExecutor(12).map(dl,fs):
    if x: print(x)
