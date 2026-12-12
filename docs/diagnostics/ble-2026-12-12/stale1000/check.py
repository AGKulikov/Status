"""Independent comparison of the native registry table and every paired JVM run."""
import csv, sys, gzip, hashlib, collections
from pathlib import Path
base=Path(__file__).resolve().parent
out=Path(sys.argv[1])
def read(name):
    with (out/name).open() as f:
        yield from csv.DictReader(f)

def emit(name,data):
    with (out/name).open('w',newline='') as f:
        w=csv.DictWriter(f,delimiter='\t',fieldnames=list(data[0]),lineterminator='\n')
        w.writeheader()
        w.writerows(data)

def compress(name):
    with (out/name).open('rb') as src,(out/(name+'.gz')).open('wb') as dest:
        with gzip.GzipFile(filename='',fileobj=dest,mode='wb',mtime=0) as g:
            g.write(src.read())

def count(a,k):
    return sum(int(z[k]) for z in a)
def packet(x):
    return 0<=int(x['packet300'])<=150000
def initial(x):
    t=int(x['first_error'])
    return t>=0 and t-int(x['first_open'])>20000 and (int(x['first_link'])==-1 or t<int(x['first_link']))
def ready(x,n):
    return 0<=int(x['ready150'])<=n
def summarize(table):
    ng=collections.defaultdict(list)
    for x in table:ng[int(x['gap_ms'])].append(x)
    rows=[]
    for gap,a in sorted(ng.items()):
        assert sorted(int(x['id']) for x in a)==list(range(1000))
        rows.append(dict(gap_ms=gap,n=len(a),issued=count(a,'attempted'),old=count(a,'old_removed'),
                         foreign=count(a,'foreign_removed'),same_app_new=count(a,'current_removed'),
                         wrong=count(a,'foreign_removed')+count(a,'current_removed')))
    return rows

sweep=summarize(read('sweep.csv'))
emit('sensitivity.tsv',sweep)
assert len(sweep)==12
registry={}
for name in ['registry','ceiling']:
    a=registry[name]={}
    for r in read(name+'.csv'):
        key=r['policy'],r['id'];assert key not in a
        a[key]=r
        who=int(r['at_action'])
        for label,owner in [('old',101),('current',303),('foreign',202)]:
            assert int(r[label+'_removed'])==(who==owner and int(r['attempted'])==1)
    assert len(a)==12000
with gzip.open(base.parent/'variants1000/results/runs-main.csv.gz','rt') as f:
    control={(r['policy'],r['id']):r for r in csv.DictReader(f) if r['policy'] in ('natro','scan_mixed')}
assert len(control)==2000
tables=collections.defaultdict(list)
for r in read('runs.csv'):
    w=r['world'];k=r['method'];i=r['id']
    records=tables[w,k];assert len(records)==int(i)
    reg=registry['ceiling' if w=='all_old' else 'registry'][k,i]
    assert reg['profile']==r['profile']
    assert reg['old_removed']==r['removed_old']
    assert int(r['wrong'])==int(reg['foreign_removed'])+int(reg['current_removed'])
    assert int(r['overlap'])==0 and int(r['clients300'])<=6
    assert int(r['first_open'])>=int(r['extra_ms'])
    if k in ('stock','scan'):
        src=control[r['policy'],i]
        assert all(r[j]==v for j,v in src.items()),(w,k,i)
    if k in ('stock','wait','delay','atomic','scan','scan_atomic','scan_wait','scan_delay'):assert r['wrong']=='0'
    if w=='independent' or r['removed_old']=='0':assert r['lock']==r['original_lock']
    if r['lock']!=r['original_lock']:assert r['profile']=='old_visible' and r['group'] in ('frozen','busy')
    if packet(r):assert int(r['packet300'])==int(r['ready150'])+1000
    records.append(r)
assert len(tables)==48
allrows=[]
for (w,k),a in tables.items():
    assert len(a)==1000
    b=tables[w,'scan' if k.startswith('scan') else 'stock']
    nat=[registry['ceiling' if w=='all_old' else 'registry'][k,r['id']] for r in a]
    if k in ('twice','scan_twice','atomic','scan_atomic'):
        # Match the entire trajectory of the delay placebo when registration cannot affect the link.
        ctrl=tables[w,'scan_delay' if k.startswith('scan') else 'delay']
        for u,v in zip(a,ctrl):
            if u['original_lock']==u['lock']:
                assert all(u[j]==v[j] for j in control[u['policy'],u['id']])
    if w!='all_old':
        assert set(collections.Counter(r['profile'] for r in a).values())=={100}
    ok=sum(packet(x) for x in a)
    gain=sum(packet(x) and not packet(y) for x,y in zip(a,b))
    lost=sum(not packet(x) and packet(y) for x,y in zip(a,b))
    assert ok-sum(map(packet,b))==gain-lost
    allrows.append(dict(world=w,method=k,n=len(a),issued=count(nat,'attempted'),old_removed=count(a,'removed_old'),
        other_app=count(nat,'foreign_removed'),new_same_app=count(nat,'current_removed'),wrong=count(a,'wrong'),
        shortened=sum(int(r['lock'])<int(r['original_lock']) for r in a),
        initial_slow133=sum(map(initial,a)),any133=sum(int(r['e133'])>0 for r in a),total133=count(a,'e133'),
        ready60=sum(ready(x,60000) for x in a),ready150=sum(ready(x,150000) for x in a),
        packet150=ok,packet60=sum(0<=int(x['packet300'])<=60000 for x in a),
        packet_no_wrong=sum(packet(x) and x['wrong']=='0' for x in a),gain=gain,lost=lost,
        packet300=sum(int(x['packet300'])>=0 for x in a),
        earlier=sum(packet(x) and packet(y) and int(x['packet300'])<int(y['packet300']) for x,y in zip(a,b)),
        later=sum(packet(x) and packet(y) and int(x['packet300'])>int(y['packet300']) for x,y in zip(a,b))))
twice=next(r for r in allrows if r['world']=='coupled' and r['method']=='twice')
assert twice['wrong']==next(r['wrong'] for r in sweep if r['gap_ms']==1500)
emit('summary.tsv',allrows)
for f in ['runs.csv','registry.csv','ceiling.csv','sweep.csv']:compress(f)
with (out/'SHA256SUMS').open('w') as f:
    for name in ['registry.csv','ceiling.csv','sweep.csv','runs.csv','pie_control.tsv','summary.tsv','sensitivity.tsv','source-sha256.txt']:
        f.write(hashlib.sha256((out/name).read_bytes()).hexdigest()+'  '+name+'\n')
print('PASS: 4 worlds x 12 policies x 1000, full stock and scan rows match prior dataset, 12 x 1000 native timing checks.')
