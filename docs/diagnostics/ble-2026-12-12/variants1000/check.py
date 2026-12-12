"""Recompute paired observations from the raw JVM output. Python 3 standard library."""
import csv, sys, itertools, math, hashlib, collections, gzip
from pathlib import Path
out=Path(sys.argv[1])
def read(name):
    with (out/name).open() as f:
        yield from csv.DictReader(f)

def emit(name,rows):
    with (out/name).open('w',newline='') as f:
        w=csv.DictWriter(f, fieldnames=list(rows[0]), delimiter='\t',lineterminator='\n')
        w.writeheader()
        w.writerows(rows)

def success(t,ms=150000):
    return 0<=t<=ms

def summarize(suite,policy,rows,baseline):
    assert len(rows)==len(baseline)
    r=sorted(x['ready150'] for x in rows if x['ready150']>=0)
    def quantile(p):
        return r[math.ceil(p*len(r))-1] if r else None
    def total(k):return sum(x[k] for x in rows)
    def count(k):return sum(x[k]>0 for x in rows)
    v=collections.Counter()
    for a,b in zip(rows,baseline):
        assert a['id']==b['id']
        a,b=a['ready150'],b['ready150']
        if a>=0 and b<0:v['won']+=1
        elif a<0 and b>=0:v['lost']+=1
        elif a>=0 and b>=0:
            if a<b:v['faster']+=1
            if a>b:v['slower']+=1
    assert len(r)-sum(b['ready150']>=0 for b in baseline)==v['won']-v['lost']
    return dict(suite=suite,policy=policy,n=len(rows),ready60=sum(t<=60000 for t in r),ready150=len(r),
        ready300=count('ready300'),packet150=sum(success(x['packet300']) for x in rows),
        cases133=count('e133'),total133=total('e133'),slow_cases=sum(x['e133']>x['fast'] for x in rows),
        slow133=total('e133')-total('fast'),expired=total('expired'),cut_success=total('cut_success'),
        cut_error=total('cut_error'),clients=total('clients'),reassert=total('reassert'),
        calls=total('clients')+total('reassert'),scans=total('scans'),
        median_ms=quantile(.5),p95_ms=quantile(.95),
        mean_capped_ms=round((sum(r)+150000*(len(rows)-len(r)))/len(rows)),
        won=v['won'],lost=v['lost'],faster=v['faster'],slower=v['slower'])
inputs={(r['suite'],int(r['id'])):r for r in read('cases.csv')}
assert len(inputs)==16000
all_rows=[];groups=[];policies=None
seen=set()
for suite,block in itertools.groupby(read('runs.csv'),lambda r:r['suite']):
    assert suite not in seen
    seen.add(suite)
    arms=collections.defaultdict(list)
    for row in block:
        x={k:(v if k in ('group','policy','suite','terminal') else int(v)) for k,v in row.items()}
        a=x['policy'];i=x['id']
        assert i==len(arms[a])
        case=inputs[suite,i]
        assert case['group']==x['group'] and x['overlap']==0 and x['clients']>=x['closes']
        assert x['fast']<=x['e133']<=x['errors300']
        assert x['cut_success']+x['cut_error']<=x['expired']
        if a not in ('natro','preflight','skip'):assert x['reassert']==0
        if a in ('natro','preflight','adaptive','steps8','scan_steps8','scan_mixed','mixed','guard8','guard_step','scan_guard8'):
            assert x['clients300']<=6 and x['cut_success']==x['cut_error']==0
        if x['group']=='absent' and suite!='early':assert x['ready300']==-1
        t=x['ready300']
        assert x['ready150']==(t if success(t) else -1)
        if t>=0 and t<=150000:
            assert x['first_link']>=x['first_open']>=0 and t>=11000+x['first_link']+int(case['setup']),(x,case)
        if t>=0:
            assert int(case['opens'])<=t-11000<=int(case['until'])
        pkt=t+1000 if t>=0 and t+1000<=300000 and t+1000-11000<=int(case['until']) else -1
        assert x['packet300']==pkt
        if a=='skip' and case['system_up']=='true':
            assert x['clients300']==0 and t<0
        if a=='preflight':
            assert all(v==arms['natro'][i][k] for k,v in x.items() if k!='policy')
        arms[a].append(x)
    if policies is None:policies=list(arms)
    assert list(arms)==policies and len(arms)==40
    for a,items in arms.items():
        assert len(items)==1000 and set(collections.Counter(x['group'] for x in items).values())=={100}
        all_rows.append(summarize(suite,a,items,arms['natro']))
        if suite in ('main','verification'):
            for j in range(10):
                g=items[j]['group']
                assert all(x['group']==g for x in items[j::10])
                groups.append(dict(group=g,**summarize(suite,a,items[j::10],arms['natro'][j::10])))
    if suite=='main':
        for a in ('natro','adaptive','scan_steps8','scan_mixed','mixed'):
            assert arms[a][1]['first_link']==14327 and arms[a][11]['first_link']==15520
        assert arms['shuangqiao'][11]['cut_success']==1
        assert arms['natro'][3]['first_close']==30015 and arms['natro'][3]['queued']==2
assert len(seen)==16
emit('summary.tsv',all_rows)
emit('cohorts.tsv',groups)
emit('primary.tsv',[r for r in all_rows if r['suite']=='main'])
paired=[]
for a in policies:
    s={r['suite']:r['ready150'] for r in all_rows if r['policy']==a}
    paired.append(dict(policy=a,**s,worst=min(s.values())))
emit('sensitivity.tsv',paired)
# Store main raw data losslessly. Other matrices can be regenerated and checked against digests.
for name in ['cases','runs']:
    with (out/(name+'.csv')).open('rb') as f,(out/(name+'-main.csv.gz')).open('wb') as dest:
        with gzip.GzipFile(filename='',fileobj=dest,mode='wb',mtime=0) as compressed:
            compressed.write(next(f))
            for line in f:
                if not line.startswith(b'main,'):break
                compressed.write(line)
with (out/'SHA256SUMS').open('w') as f:
    for name in ['cases.csv','runs.csv','summary.tsv','primary.tsv','cohorts.tsv','sensitivity.tsv','source-sha256.txt']:
        f.write(hashlib.sha256((out/name).read_bytes()).hexdigest()+'  '+name+'\n')
print(f'PASS {len(seen)} x {len(policies)} x 1000 = {sum(x["n"] for x in all_rows)}. Paired checks, deadlines, packets and ownership OK.')
