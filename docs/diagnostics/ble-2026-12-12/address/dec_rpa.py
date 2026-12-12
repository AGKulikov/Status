"""Read-only comparison of KX11 Android-side BLE diagnostics. No private fields in output."""
import collections, hashlib, re, sys, zipfile
from pathlib import Path
C=collections.Counter
PATTERN=re.compile(r'^(\d{4}-\d\d-\d\d \d\d:\d\d:\d\d\.\d+)  \[s=(\S+) #(\d+) elapsed_ms=(\d+)\]  \[(.*?)\]  (.*)$')
CALLBACK=re.compile(r'detail=connect_gatt callback elapsedMs=(-?\d+), status=(-?\d+), newState=(\d+)')
def load(root):
    paths=sorted(Path(root).rglob('Natro-diagnostics-*.zip'))
    seen=set()
    rows=collections.defaultdict(dict)
    for path in paths:
        sha=hashlib.sha256(path.read_bytes()).digest()
        if sha in seen:continue
        seen.add(sha)
        with zipfile.ZipFile(path) as src:
            for name in ('phone.txt','phone-startup.txt','phone-incidents.txt'):
                if name not in src.namelist():continue
                for line in src.read(name).decode(errors='replace').splitlines():
                    m=PATTERN.match(line)
                    if not m:continue
                    date,session,num,t,c,msg=m.groups()
                    k=int(num),int(t),date,c
                    if len(rows[session].get(k,''))<len(msg):rows[session][k]=msg
    print('archives',len(paths),'unique',len(seen),'sessions',len(rows))
    return [sorted((n,t,d,k,m) for (n,t,d,k),m in lines.items()) for lines in rows.values()]
def is_update(session):
    return any(k=='ancs-startup' and m.startswith('event=PACKAGE_REPLACED_RECEIVED,') for n,t,d,k,m in session)
def version(session):
    return next((v[1] for v in [re.search(r'\bversion=(\d+\.\d+\.\d+)\b',m) for n,t,d,k,m in session] if v),'?')
def val(s,key,unknown='?'):
    m=re.search(r'(?:^|[, ])'+key+r'=(\w+)',s)
    return m[1] if m else unknown

def analyze(rows):
    updates=sorted((z for z in rows if is_update(z)),key=lambda z:z[0][2])
    tally=C()
    first_outcome=C()
    hfp_yes_gatt_no=0
    long_times=[]
    for z in updates:
        ver=version(z)
        origin=next(t for n,t,d,k,m in z if k=='ancs-startup' and m.startswith('event=PACKAGE_REPLACED_RECEIVED,'))
        first=next((m for n,t,d,k,m in z if k=='connection' and 'acl=' in m),'')
        hfp_yes_gatt_no+=int(val(first,'hfp')=='true' and val(first,'gatt')=='false')
        history=[]
        first_seen=False
        selected=prior=attempt=during=None
        for n,t,d,k,m in z:
            if k!='v2-platform':continue
            epoch=val(m,'epoch')
            if 'detail=selected_bond unique=true, matches=1, bonded=true' in m:
                selected=n,epoch
            if 'detail=enrolled_le exact_record=true, pending_recovery=false, direct_locator=true' in m:
                if not selected or not (0<n-selected[0]<=5 and selected[1]==epoch):
                    raise ValueError('no adjacent selected bond')
                prior=('saved',n,t,epoch)
            if 'detail=enrolled_recovery_scan exact_saved_identity=true, bonded=true, unique_selected_classic=true, advertisement_untrusted=true' in m:
                # A scan during an existing request is not a new connection.
                if attempt:
                    during=(n,t)
                else:
                    prior=('scan',n,t,epoch)
            if 'detail=connect_gatt returned=wrapper, autoConnect=false' in m:
                if attempt:raise ValueError('overlapping attempt')
                if prior and not (prior[3]==epoch and 0<=t-prior[2]<=50 and 0<n-prior[1]<=10):
                    raise ValueError('unmatched locator marker')
                attempt=(prior[0] if prior else 'unknown',n,epoch,int(val(m,'attempt_started_elapsed_ms')),prior)
                prior=None
                during=None
            hit=CALLBACK.search(m)
            if not hit:continue
            dt,status,state=map(int,hit.groups())
            if not attempt:
                if state!=0 or status==133: raise ValueError('unexpected orphan callback')
                continue
            method,returned,request_epoch,started,tag=attempt
            if epoch!=request_epoch or not (0<=t-started-dt<=50):
                raise ValueError('callback timing/epoch mismatch')
            if status==0 and state==2:
                outcome='connected'
            elif status==133 and state==0:
                outcome='133_near_30s' if 29000<=dt<=31000 else '133_other'
                if outcome=='133_near_30s':long_times.append(dt)
                if method=='scan' or during:
                    marker=tag[1:3] if method=='scan' else during
                    print('133 near matching scan',ver,'before' if method=='scan' else 'during',
                          'scan line',marker[0],'scan ms from update',marker[1]-origin,
                          'wrapper line',returned,'callback line',n,'callback delay ms',dt)
            else:raise ValueError('unexpected first callback')
            history.append((method,outcome,t-origin))
            if not first_seen:
                first_outcome[method,outcome]+=1
                first_seen=True
            tally[method,outcome]+=1
            attempt=None
            during=None
        if history:
            success=next(((i+1,source,offset) for i,(source,result,offset) in enumerate(history)
                          if result=='connected'), None)
            def marker(event):
                return next((t-origin for n,t,d,k,m in z if k=='ancs-startup'
                             and t>=origin and m.startswith('event='+event+',')),None)
            print(ver,'first',history[0][1],'first connected (attempt, source, ms)',success,
                  'first ROUTE_READY ms',marker('ROUTE_READY'),
                  'first DELIVERY_READY ms',marker('DELIVERY_READY'),
                  'helper wait',any('phase=WAIT_HELPER_REDISCOVERY,' in m
                                     for n,t,d,k,m in z if k=='v2-platform'))
        if attempt:
            tally[attempt[0],'unfinished']+=1
            if not first_seen:first_outcome[attempt[0],'unfinished']+=1
        elif not first_seen:first_outcome['no_observed_attempt','unknown']+=1
    print('update sessions',len(updates),'first observed HFP true, GATT false',hfp_yes_gatt_no)
    print('first observed attempt per session', sorted(first_outcome.items()))
    for method in ('saved','scan','unknown'):
        print(method,{outcome:tally[method,outcome] for outcome in ('connected','133_near_30s','133_other','unfinished')})
    if long_times:print('long 133',len(long_times),'range ms',min(long_times),max(long_times))
    print('Visible first callbacks only. CONNECTED is not ANCS READY. No HCI identity inference.')
    return tally

if __name__=='__main__':
    analyze(load(sys.argv[1]))
