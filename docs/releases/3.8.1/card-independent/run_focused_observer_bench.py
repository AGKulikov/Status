"""Small repeat of the project-owned whole-observer/cancellation harness.

Frozen380 Android/native fixture for both production variants; no production
behavior is patched. Executor worker counters are not KX11 measurements.
"""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess

BASE='a2c9d26edf86c41567a2ff55bb05322569cbb93e'
CLASSES=['PrimaryTurnObserver','PrimaryTurnSample','StockTurnPixelMatcher','ReflectMethods']


def digest(data): return hashlib.sha256(data).hexdigest()


def main():
    p=argparse.ArgumentParser()
    p.add_argument('--repo',type=Path,required=True)
    p.add_argument('--out',type=Path,required=True)
    p.add_argument('--revision')
    p.add_argument('--cancel',choices=['deadline','generation'])
    a=p.parse_args();repo=a.repo.resolve();out=a.out.resolve();out.mkdir(parents=True,exist_ok=True)
    def git(ref,path):return subprocess.check_output(['git','-C',str(repo),'show',ref+':'+path])
    def source(name):
        rel='navigator-mod/src/main/java/ru/natro/navigation/'+name+'.java'
        return git(a.revision,rel) if a.revision else (repo/rel).read_bytes()
    frozen_fixture=git(BASE,'tools/tests/test_primary_turn_observer.py')
    ns={'__name__':'frozen380_fixture','__file__':str(repo/'tools/tests/test_primary_turn_observer.py')}
    exec(compile(frozen_fixture,ns['__file__'],'exec'),ns)
    fixtures=dict(ns['JAVA'])
    if a.cancel:
        fixtures['android/os/SystemClock.java']='''package android.os;public class SystemClock {
public static volatile long now=10000;private static final long START=System.nanoTime();
public static long elapsedRealtime(){return 10000+(System.nanoTime()-START)/1000000L;}}'''
    paths=[]
    for name,body in fixtures.items():
        target=out/name;target.parent.mkdir(parents=True,exist_ok=True);target.write_text(body);paths.append(str(target))
    production={name:source(name) for name in CLASSES}
    for name,body in production.items():
        target=out/'ru/natro/navigation'/(name+'.java');target.write_bytes(body);paths.append(str(target))
    probe='CancellationProbe' if a.cancel else 'ObserverBench'
    probe_body=(repo/'docs/releases/3.7.8/performance'/(probe+'.java')).read_bytes()
    target=out/'ru/natro/navigation'/(probe+'.java');target.write_bytes(probe_body);paths.append(str(target))
    subprocess.run(['java','com.sun.tools.javac.Main','-d',str(out),*paths],check=True)
    results=[]
    cases=[a.cancel] if a.cancel else ['nominal2','coldtwosegmentmedium64','coldlarge8history']
    for case in cases:
        if any(source(name)!=body for name,body in production.items()):raise RuntimeError('source changed')
        command=['java','-XX:-UsePerfData','-cp',str(out),'ru.natro.navigation.'+probe]
        command += [case,'true'] if a.cancel else [case,'10','5']
        row=json.loads(subprocess.check_output(command,text=True,timeout=120).strip())
        results.append(row);print(json.dumps(row),flush=True)
        if any(source(name)!=body for name,body in production.items()):raise RuntimeError('source changed')
    receipt={'source_revision':a.revision,'source_sha256':{n:digest(b) for n,b in production.items()},
        'fixture_revision':BASE,'fixture_sha256':digest(frozen_fixture),
        'effective_fixture_sha256':{n:digest(b.encode()) for n,b in fixtures.items()},
        'probe_sha256':digest(probe_body),'runner_sha256':digest(Path(__file__).read_bytes()),
        'java':subprocess.check_output(['java','-version'],stderr=subprocess.STDOUT,text=True).strip(),
        'source_stable':True,'warmup':0 if a.cancel else 5,'count':1 if a.cancel else 10,
        'real_clock':bool(a.cancel),'results':results,
        'scope':'Selected whole-observer synthetic corpus; worker CPU/allocation on executor only; no KX11 performance or FIELD continuity claim.'}
    (out/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')


if __name__=='__main__':main()
